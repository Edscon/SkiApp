package com.skiapp.render

import com.skiapp.data.Balance
import com.skiapp.data.Difficulty
import com.skiapp.data.LiftTypeDef
import com.skiapp.data.StationDef
import com.skiapp.engine.Bottleneck
import com.skiapp.engine.Economy
import com.skiapp.engine.GameState
import com.skiapp.engine.Lifts
import com.skiapp.engine.Slopes
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Simulación visual de los esquiadores (los puntos). No decide nada de la economía: la representa.
 *
 * - Llegan al ritmo de la demanda dividida por la escala (1 punto = [scale] esquiadores). La escala
 *   se elige con los puntos que se verán, sin contar a los que van tapados en una cabina cerrada,
 *   medidos con lo que dura de verdad cada esquiador.
 * - Cada punto va siempre por un camino ([Layout]): sale por la puerta de la Taquilla, anda por el
 *   paseo de la plaza, hace la cola en el zigzag de su remonte, espera en el pie del cable, sube,
 *   baja por una pista (en fila al empezar y al acabar) y repite. Al final se desvanece en el paseo.
 *   Nunca se mueve más rápido que su velocidad, y aparece y desaparece con un fundido.
 * - Eligen remonte y pista al azar, sin comparar nunca la capacidad de un remonte con la de una pista:
 *   en la plaza, cada remonte según su capacidad; en una estación de montaña, cada pista según la
 *   suya y cada remonte que sigue subiendo según la de las pistas a las que lleva ([reach]).
 * - Las sillas y cabinas salen al ritmo que pide su remonte y se guardan una a una, así que sus
 *   pasajeros van siempre en ellas aunque cambie el ritmo.
 * - Si la economía dice que los remontes son el cuello de botella, cada remonte embarca solo la parte
 *   atendida (1 / ocupación) de los que llegan a su cola: las colas crecen en todos a la vez y los
 *   que esperan demasiado se van.
 * - Todo vive en arrays de tamaño fijo (pool): no se crean objetos en cada frame.
 */
class SkierSim(private val station: StationDef, seed: Int = 7) {

    private val rnd = Random(seed)
    private val map = station.map
    private val geo = Geo.of(map)
    private val lifts = geo.lifts
    private val slopes = geo.slopes
    private val nodes = geo.nodes
    private val nLifts = lifts.size
    private val nSlopes = slopes.size

    // ------------------------------------------------------------------ Pool de puntos
    val state = IntArray(N)
    val x = FloatArray(N)
    val y = FloatArray(N)
    val wait = FloatArray(N)
    /** Cuánto se ve cada punto: 0 dentro de una cabina cerrada. */
    val alpha = FloatArray(N)
    val angry = BooleanArray(N)
    internal val liftOf = IntArray(N)
    internal val slopeOf = IntArray(N)
    /** En la cola: por dónde va de su recorrido (dp desde su arranque; < 0, subiendo al pie del cable). */
    internal val pathS = FloatArray(N)
    private val t = FloatArray(N)
    private val speedMul = FloatArray(N)
    private val lane = FloatArray(N)
    private val phase = FloatArray(N)
    /** Ritmo de las eses de cada uno, respecto al de su pista (±15 %). */
    private val turnMul = FloatArray(N)
    private val laps = IntArray(N)
    private val seat = IntArray(N)
    private val seats = IntArray(N)
    /**
     * En el remonte: dónde va respecto del cable (dp) y a qué altura arranca el cable en el pueblo.
     * Si el remonte cambia de tipo con gente subiendo, se acercan poco a poco a los nuevos.
     */
    private val seatX = FloatArray(N)
    private val seatY = FloatArray(N)
    private val anchorDp = FloatArray(N)
    /** Fundido propio: de 0 a 1 al salir de la Taquilla o de una cabina cerrada; de 1 a 0 al subir a ella. */
    private val shown = FloatArray(N)
    /** Al irse: lo que le queda del fundido (de 1 a 0) y cómo se veía al empezar a irse. */
    private val fade = FloatArray(N)
    private val fadeFrom = FloatArray(N)
    /** Andando: el remonte al que va (-1: se va) y si ya ha llegado al paseo. */
    private val route = IntArray(N)
    private val onWalk = BooleanArray(N)
    /** Para elegir la escala: cuándo llegó cada uno, cuánto tiempo se ha visto y cuántos esquiadores es. */
    private val born = FloatArray(N)
    private val seen = FloatArray(N)
    private val weight = DoubleArray(N)
    private var allocCursor = 0

    // ------------------------------------------------------------------ Remontes
    private val queue = Array(nLifts) { IntArray(QUEUE_ARRAY) }
    val queueLen = IntArray(nLifts)
    private val liftLevel = IntArray(nLifts)
    private val liftCap = DoubleArray(nLifts)
    private val liftSpeed = FloatArray(nLifts)
    /** Plazas por silla o cabina, tal y como se dibujan (las cabinas, como mucho [CABIN_SEATS]). */
    val liftSeats = IntArray(nLifts)
    /** Aspecto de cada remonte ([VISUAL_CONVEYOR] … [VISUAL_TRAM]). */
    val liftVisual = IntArray(nLifts)
    /** ¿Sale de la plaza? Si no, de un nodo de montaña. */
    val fromBase = BooleanArray(nLifts) { geo.liftBottomNode[it] < 0 }
    private val queueDir = IntArray(nLifts) { lifts[it].slot.queueDir }
    private val credit = FloatArray(nLifts)
    /**
     * Llegadas a cada cola (medias móviles): en esquiadores por segundo, para elegir la escala (no
     * cambian al cambiarla), y en puntos por segundo, para el ritmo de las sillas.
     */
    private val arrivals = DoubleArray(nLifts)
    private val arrivalRate = DoubleArray(nLifts)
    private val dotArrivals = IntArray(nLifts)
    private val dotRate = FloatArray(nLifts)
    /** Avance de la próxima silla en el pie del cable, en fracción de recorrido. */
    val chairPhase = FloatArray(nLifts)
    /** Separación entre las sillas que salen, en fracción de recorrido (0 = sin construir). */
    val chairSpacing = FloatArray(nLifts)
    /** Las sillas o cabinas que hay en el cable (un anillo por remonte): dónde va y cuántos lleva. */
    private val chairTs = Array(nLifts) { FloatArray(MAX_CHAIRS) }
    private val chairLoads = Array(nLifts) { IntArray(MAX_CHAIRS) }
    private val chairFirst = IntArray(nLifts)
    val chairCount = IntArray(nLifts)

    /**
     * Capacidad de las pistas a las que lleva cada remonte (esq/min): las que salen de su punta y, por
     * los remontes que siguen subiendo desde allí, las de más arriba. 0 si no está construido.
     */
    private val reach = DoubleArray(nLifts)

    /** Los remontes de arriba abajo: cada uno va después de los que salen de su punta. */
    private val topDown: IntArray = run {
        val depth = IntArray(nLifts) { i ->
            var d = 0
            var n = geo.liftBottomNode[i]
            while (n >= 0) {
                d++
                val below = (0 until nLifts).firstOrNull { geo.liftTopNode[it] == n } ?: break
                n = geo.liftBottomNode[below]
            }
            d
        }
        (0 until nLifts).sortedByDescending { depth[it] }.toIntArray()
    }

    // ------------------------------------------------------------------ Pistas
    private val slopeLevel = IntArray(nSlopes)
    private val slopeCap = DoubleArray(nSlopes)
    private val entries = IntArray(nSlopes)
    private val entryRate = FloatArray(nSlopes)
    val slopeSaturated = BooleanArray(nSlopes)
    /**
     * Medio ancho por el que se reparten los esquiadores en cada pista (dp): el de su nivel, algo
     * menos si está saturada. Cambia poco a poco, para que nadie salte de lado al mejorarla.
     */
    private val slopeHalf = FloatArray(nSlopes) { -1f }

    // ------------------------------------------------------------------ Economía (entrada)
    private var demand = 0.0
    private var occupancy = 0.0
    private var bottleneck = Bottleneck.NONE
    private var spawnAcc = 0.0

    /** Esquiadores que representa cada punto (1, 2, 3, 5, 10, 20, 30, 50…). */
    var scale: Double = 1.0
        private set
    var time = 0f
        private set

    /** Cuánto dura un esquiador y cuánto se le ve (medias móviles): con ellas se elige la escala. */
    private var lifeAvg = LIFE_START
    private var seenAvg = SEEN_START

    // ------------------------------------------------------------------ Geometría del frame
    /** Unidades de mapa por dp con el zoom actual (0 hasta el primer paso). */
    private var wpd = 0f
    private var walkY = 0f
    private val pt = FloatArray(2)

    // Para elegir rutas sin crear objetos.
    private val candKind = IntArray(16)
    private val candIndex = IntArray(16)
    private val candWeight = DoubleArray(16)

    /** Copia del estado lo que necesita la simulación. Barato: se llama en cada frame. */
    fun sync(s: GameState, eco: Economy) {
        demand = eco.demand
        occupancy = eco.occupancy
        bottleneck = eco.bottleneck
        val mods = eco.modifiers
        for (i in 0 until nLifts) {
            val slot = lifts[i].slot
            liftLevel[i] = s.liftLevel(slot.id)
            liftCap[i] = Lifts.capacity(station, slot, liftLevel[i], mods)
            if (liftLevel[i] > 0) {
                val type = Lifts.typeDef(station, Lifts.typeIndex(slot, liftLevel[i]))
                liftVisual[i] = visualOf(type)
                liftSeats[i] = visualSeats(liftVisual[i], type.seats)
                liftSpeed[i] = type.speed
            }
        }
        for (j in 0 until nSlopes) {
            val slot = slopes[j].slot
            slopeLevel[j] = s.slopeLevel(slot.id)
            slopeCap[j] = Slopes.capacity(station, slot, slopeLevel[j], mods)
        }
        // De arriba abajo: cada remonte suma lo de los que siguen subiendo desde su punta.
        for (i in topDown) {
            var r = 0.0
            if (liftLevel[i] > 0) {
                val n = geo.liftTopNode[i]
                for (j in 0 until nSlopes) if (geo.slopeFromNode[j] == n) r += slopeCap[j]
                for (k in 0 until nLifts) if (geo.liftBottomNode[k] == n) r += reach[k]
            }
            reach[i] = r
        }
        updateScale()
    }

    // ------------------------------------------------------------------ Escala de puntos

    /**
     * La escala más pequeña que cabe (la que enseña más esquiadores): sube en cuanto no cabe y baja
     * cuando la anterior cabe con margen, para no cambiar cada poco.
     */
    private fun updateScale() {
        var idx = SCALES.indexOfFirst { it >= scale }.coerceAtLeast(0)
        while (idx < SCALES.size - 1 && !fits(SCALES[idx], 1.0)) idx++
        while (idx > 0 && fits(SCALES[idx - 1], SCALE_MARGIN)) idx--
        scale = SCALES[idx]
    }

    /** Puntos que se verán a la vez con la escala [sc] (ley de Little con lo que se ve cada uno). */
    private fun expectedSeen(sc: Double) = demand / 60.0 / sc * seenAvg

    private fun expectedTotal(sc: Double) = demand / 60.0 / sc * lifeAvg

    /**
     * Una escala vale si no llena la montaña ni el pool, y si cada remonte puede subir a los que le
     * llegan sin juntar sus sillas más de lo que caben a la vista y sin que su cola tenga que avanzar
     * más deprisa de lo que anda: así la cola solo crece cuando la economía dice que los remontes no
     * dan abasto.
     */
    private fun fits(sc: Double, margin: Double): Boolean {
        if (expectedSeen(sc) > SEEN_DOTS * margin || expectedTotal(sc) > TOTAL_DOTS * margin) return false
        if (wpd <= 0f) return true
        for (i in 0 until nLifts) {
            if (liftLevel[i] <= 0) continue
            val rides = boardRate(i) / sc * CHAIR_HEADROOM
            if (rides > maxRides(i) * margin || rides > QUEUE_RIDES * margin) return false
        }
        return true
    }

    /**
     * Esquiadores por segundo que suben al remonte [i]: los que llegan a su cola (medidos) o, si los
     * remontes son el cuello de botella, la parte que atienden.
     */
    private fun boardRate(i: Int): Double = arrivalRate[i] / if (liftsLimited()) occupancy else 1.0

    /**
     * Viajes por segundo (en puntos) para los que salen sillas en el remonte [i] con la escala [sc]:
     * su capacidad (como un remonte de verdad, a ritmo fijo) o lo que le llega, si es más.
     */
    private fun neededRides(i: Int, sc: Double): Double =
        max(liftCap[i] / 60.0 * LAPS_AVG, arrivalRate[i]) / sc * CHAIR_HEADROOM

    private fun maxRides(i: Int): Double =
        liftSpeed[i] / (minSpacingDp(liftVisual[i]) * wpd).toDouble() * liftSeats[i]

    // ------------------------------------------------------------------ Paso

    /** Avanza la simulación [dt] segundos. [worldPerDp] convierte dp a unidades de mapa. */
    fun step(dt: Float, worldPerDp: Float) {
        if (dt <= 0f || worldPerDp <= 0f) return
        if (worldPerDp != wpd) {
            wpd = worldPerDp
            updateScale()
        }
        time += dt
        walkY = Layout.walkY(map.plazaTop, wpd)
        spawnAcc += dt * demand / 60.0 / scale
        var budget = 4
        while (spawnAcc >= 1.0 && budget-- > 0) {
            spawnAcc -= 1.0
            spawn(fromTap = false)
        }
        if (spawnAcc > 3.0) spawnAcc = 3.0

        // Primero avanzan los puntos (los pasajeros, a la vez que sus sillas) y después salen las
        // sillas nuevas con los que embarcan y se mueven las colas.
        for (d in 0 until N) {
            when (state[d]) {
                WALK -> stepWalk(d, dt)
                RIDE -> stepRide(d, dt)
                SKI -> stepSki(d, dt)
                LEAVE -> stepLeave(d, dt)
            }
        }
        for (i in 0 until nLifts) stepLift(i, dt)
        for (i in 0 until nLifts) stepQueue(i, dt)

        val k = 1f - exp(-dt / RATE_TAU)
        for (i in 0 until nLifts) {
            arrivalRate[i] += (arrivals[i] / dt - arrivalRate[i]) * k
            arrivals[i] = 0.0
            dotRate[i] += (dotArrivals[i] / dt - dotRate[i]) * k
            dotArrivals[i] = 0
        }
        for (j in 0 until nSlopes) {
            entryRate[j] += (entries[j] / dt - entryRate[j]) * k
            entries[j] = 0
        }
        updateSlopeSaturation(dt)
        for (d in 0 until N) if (state[d] != FREE && alpha[d] >= 0.5f) seen[d] += dt
    }

    /** Simula unos segundos de golpe para que la estación ya tenga vida al abrir la app. */
    fun prewarm(seconds: Float, worldPerDp: Float) {
        var left = seconds
        while (left > 0f) {
            step(PREWARM_DT, worldPerDp)
            left -= PREWARM_DT
        }
    }

    /** Un toque en la Taquilla: aparece un punto solo si hay hueco en la cola. */
    fun spawnFromTap(): Boolean = spawn(fromTap = true)

    val activeDots: Int
        get() {
            var n = 0
            for (st in state) if (st != FREE) n++
            return n
        }

    // ------------------------------------------------------------------ Colas

    /** Los que esperan juntos en el pie del cable del remonte [i] para subir a la misma silla o cabina. */
    fun boardSlots(i: Int): Int = Layout.boardSlots(liftVisual[i], max(1, liftSeats[i]))

    /** Huecos de la cola del remonte [i]: si está llena, el que llega se va. */
    fun queueCap(i: Int): Int = Layout.queueCap(fromBase[i], boardSlots(i))

    /** Punto del recorrido de la cola del remonte [i] a [s] dp de su arranque, con el zoom [worldPerDp]. */
    fun queuePoint(i: Int, s: Float, worldPerDp: Float, out: FloatArray) {
        val g = lifts[i]
        Layout.queuePoint(fromBase[i], g.bx, g.bx, g.by, queueDir[i], map.plazaTop, worldPerDp, s, out)
    }

    /** Donde arranca el cable del remonte [i]: en la plaza, en su pie; en la montaña, en el nodo. */
    fun cableBottomY(i: Int, worldPerDp: Float): Float =
        if (fromBase[i]) Layout.cableBottomY(liftVisual[i], map.plazaTop, worldPerDp) else lifts[i].by

    /** Cuánto sube el pie del cable del remonte [i] sobre la plaza (dp); 0 en la montaña. */
    private fun footDp(i: Int): Float = if (fromBase[i]) Layout.footDp(liftVisual[i]) else 0f

    private fun tailS(i: Int): Float = Layout.slotS(queueLen[i], boardSlots(i), footDp(i), fromBase[i])

    // ------------------------------------------------------------------ Llegadas

    private fun spawn(fromTap: Boolean): Boolean {
        if (wpd <= 0f) return false
        var lift = chooseBaseLift()
        if (lift < 0) return false
        if (fromTap && queueLen[lift] >= TAP_ROOM) {
            lift = shortestBaseQueue()
            if (lift < 0 || queueLen[lift] >= TAP_ROOM) return false
        }
        val d = alloc()
        if (d < 0) return false
        state[d] = WALK
        x[d] = map.ticketOffice.x + (rnd.nextFloat() * 2f - 1f) * DOOR_DP * wpd
        y[d] = Layout.ticketDoorY(map.plazaTop, wpd)
        route[d] = lift
        onWalk[d] = false
        liftOf[d] = lift
        slopeOf[d] = -1
        laps[d] = rnd.nextInt(Balance.LAPS_MIN, Balance.LAPS_MAX + 1)
        speedMul[d] = 0.8f + rnd.nextFloat() * 0.4f
        lane[d] = rnd.nextFloat() * 2f - 1f
        phase[d] = rnd.nextFloat() * 6.283f
        turnMul[d] = 0.85f + rnd.nextFloat() * 0.3f
        wait[d] = 0f
        angry[d] = false
        shown[d] = 0f
        alpha[d] = 0f
        born[d] = time
        seen[d] = 0f
        weight[d] = scale
        return true
    }

    private fun alloc(): Int {
        for (n in 0 until N) {
            val d = (allocCursor + n) % N
            if (state[d] == FREE) {
                allocCursor = (d + 1) % N
                return d
            }
        }
        return -1
    }

    private fun free(d: Int) {
        lifeAvg += (time - born[d] - lifeAvg) * STATS_WEIGHT
        seenAvg += (seen[d] - seenAvg) * STATS_WEIGHT
        state[d] = FREE
        alpha[d] = 0f
    }

    private fun shortestBaseQueue(): Int {
        var best = -1
        for (i in 0 until nLifts) {
            if (plazaLift(i) && (best < 0 || queueLen[i] < queueLen[best])) best = i
        }
        return best
    }

    // ------------------------------------------------------------------ Elección de ruta

    /** ¿Sale de la plaza y lleva a alguna pista abierta? (Así, además, está construido.) */
    private fun plazaLift(i: Int) = fromBase[i] && reach[i] > 0.0

    /**
     * Remonte de la plaza, elegido al azar ponderando por su capacidad: allí solo hay remontes, así
     * que se comparan remontes con remontes.
     */
    private fun chooseBaseLift(): Int {
        var total = 0.0
        for (i in 0 until nLifts) if (plazaLift(i)) total += liftCap[i]
        if (total <= 0.0) return -1
        var r = rnd.nextDouble() * total
        var last = -1
        for (i in 0 until nLifts) {
            if (plazaLift(i)) {
                last = i
                r -= liftCap[i]
                if (r <= 0.0) return i
            }
        }
        return last
    }

    /**
     * En el nodo de montaña [n]: bajar por una pista o coger otro remonte, al azar. Cada pista cuenta
     * con su capacidad y cada remonte, con la de las pistas a las que lleva ([reach]): se comparan
     * pistas con pistas. Con la del remonte, que crece de otra forma, la balanza se iba a un lado:
     * con todo mejorado casi nadie subía, y con un remonte grande encima casi nadie bajaba por las
     * pistas del nodo. Sin pista ni remonte, se desvanece en el nodo: nunca cruza la montaña andando.
     */
    private fun continueFrom(d: Int, n: Int) {
        var c = 0
        val mustDescend = laps[d] <= 0
        val toBase = hasSlopeToBase(n)
        for (j in 0 until nSlopes) {
            if (slopeLevel[j] > 0 && geo.slopeFromNode[j] == n && c < candKind.size) {
                if (mustDescend && toBase && geo.slopeToNode[j] >= 0) continue
                candKind[c] = SKI
                candIndex[c] = j
                candWeight[c] = slopeCap[j]
                c++
            }
        }
        if (!mustDescend) {
            for (i in 0 until nLifts) {
                if (reach[i] > 0.0 && geo.liftBottomNode[i] == n && queueLen[i] < queueCap(i) && c < candKind.size) {
                    candKind[c] = QUEUE
                    candIndex[c] = i
                    candWeight[c] = reach[i]
                    c++
                }
            }
        }
        if (c == 0) {
            startLeave(d, angry = false)
            return
        }
        var total = 0.0
        for (k in 0 until c) total += candWeight[k]
        var r = rnd.nextDouble() * total
        var pick = c - 1
        for (k in 0 until c) {
            r -= candWeight[k]
            if (r <= 0.0) {
                pick = k
                break
            }
        }
        if (candKind[pick] == SKI) {
            startSki(d, candIndex[pick])
        } else {
            // Desde el nodo, a su sitio en la fila.
            enqueue(d, candIndex[pick], 0f)
        }
    }

    private fun hasSlopeToBase(n: Int): Boolean {
        for (j in 0 until nSlopes) {
            if (slopeLevel[j] > 0 && geo.slopeFromNode[j] == n && geo.slopeToNode[j] < 0) return true
        }
        return false
    }

    // ------------------------------------------------------------------ Andando por la plaza

    /**
     * Por la plaza solo se anda por caminos: en vertical hasta el paseo (desde la puerta de la
     * Taquilla o desde el final de una pista), por el paseo hasta la cola, y a la cola.
     */
    private fun stepWalk(d: Int, dt: Float) {
        shown[d] = min(1f, shown[d] + dt / APPEAR_SECONDS)
        alpha[d] = shown[d]
        val step = WALK_SPEED * dt
        if (!onWalk[d]) {
            val dy = walkY - y[d]
            if (abs(dy) > step) {
                y[d] += if (dy > 0f) step else -step
                return
            }
            y[d] = walkY
            onWalk[d] = true
            if (route[d] < 0) startLeave(d, angry = false)
            return
        }
        y[d] = walkY
        val i = route[d]
        if (i < 0 || liftLevel[i] <= 0) {
            startLeave(d, angry = false)
            return
        }
        // Va al final de la cola si ya sale al paseo; si no, a la salida del zigzag.
        val sIn = max(Layout.BASE_ENTRY_S, tailS(i))
        queuePoint(i, sIn, wpd, pt)
        val dx = pt[0] - x[d]
        if (abs(dx) > step) {
            x[d] += if (dx > 0f) step else -step
            return
        }
        x[d] = pt[0]
        if (queueLen[i] >= queueCap(i)) startLeave(d, angry = true) else enqueue(d, i, sIn)
    }

    private fun enqueue(d: Int, i: Int, s: Float) {
        queue[i][queueLen[i]++] = d
        state[d] = QUEUE
        liftOf[d] = i
        wait[d] = 0f
        pathS[d] = s
        arrivals[i] += weight[d]
        dotArrivals[i]++
        if (liftsLimited()) credit[i] = min(credit[i] + (1.0 / occupancy).toFloat(), max(2f, liftSeats[i] * 2f))
    }

    /** Los de la cola avanzan por su recorrido hacia su hueco; los que esperan demasiado se van. */
    private fun stepQueue(i: Int, dt: Float) {
        if (queueLen[i] == 0) return
        val q = queue[i]
        val board = boardSlots(i)
        val foot = footDp(i)
        val base = fromBase[i]
        val move = QUEUE_SPEED_DP * dt
        var k = 0
        while (k < queueLen[i]) {
            val d = q[k]
            wait[d] += dt
            if (wait[d] >= PATIENCE_LEAVE) {
                System.arraycopy(q, k + 1, q, k, queueLen[i] - k - 1)
                queueLen[i]--
                startLeave(d, angry = true)
                continue
            }
            val ds = Layout.slotS(k, board, foot, base) - pathS[d]
            pathS[d] += if (abs(ds) <= move) ds else if (ds > 0f) move else -move
            queuePoint(i, pathS[d], wpd, pt)
            x[d] = pt[0]
            y[d] = pt[1]
            // Quien sale de una cabina cerrada aparece poco a poco.
            shown[d] = min(1f, shown[d] + dt / APPEAR_SECONDS)
            alpha[d] = shown[d]
            k++
        }
    }

    private fun dequeue(i: Int): Int {
        val q = queue[i]
        val d = q[0]
        System.arraycopy(q, 1, q, 0, queueLen[i] - 1)
        queueLen[i]--
        return d
    }

    private fun liftsLimited() = bottleneck == Bottleneck.LIFTS && occupancy > 1.0

    // ------------------------------------------------------------------ Remontes

    private fun stepLift(i: Int, dt: Float) {
        if (liftLevel[i] <= 0) {
            chairCount[i] = 0
            chairSpacing[i] = 0f
            return
        }
        val g = lifts[i]
        updateSpacing(i)
        val adv = dt * liftSpeed[i] / g.length
        val ts = chairTs[i]
        for (c in 0 until chairCount[i]) ts[(chairFirst[i] + c) % MAX_CHAIRS] += adv
        while (chairCount[i] > 0 && ts[chairFirst[i]] >= 1f) {
            chairFirst[i] = (chairFirst[i] + 1) % MAX_CHAIRS
            chairCount[i]--
        }
        if (chairCount[i] == 0) prefill(i)
        // Sale una silla cuando toca, siempre desde el embarque (nunca ya subida: si el ritmo cambia
        // de golpe, la siguiente sale ahora). Así el que sube no salta.
        chairPhase[i] += adv
        if (chairPhase[i] >= chairSpacing[i]) {
            chairPhase[i] = min(chairPhase[i] - chairSpacing[i], adv)
            depart(i, chairPhase[i])
        }
    }

    /**
     * Ritmo de salida de las sillas: el que piden los que llegan (o la capacidad nominal) con un
     * margen, al menos [MIN_CHAIRS_ON_LINE] en el cable y nunca más juntas que su tamaño en pantalla.
     */
    private fun updateSpacing(i: Int) {
        val g = lifts[i]
        // Al cambiar de escala aún llegan puntos de la anterior: cuenta lo que llega de verdad.
        var rate = max(neededRides(i, scale), dotRate[i] * CHAIR_HEADROOM) / liftSeats[i]
        rate = max(rate, (MIN_CHAIRS_ON_LINE * liftSpeed[i] / g.length).toDouble())
        rate = min(rate, (liftSpeed[i] / (minSpacingDp(liftVisual[i]) * wpd)).toDouble())
        chairSpacing[i] = (liftSpeed[i] / (rate * g.length)).toFloat()
    }

    /** Un remonte recién construido ya tiene sus sillas repartidas por el cable (vacías). */
    private fun prefill(i: Int) {
        val sp = chairSpacing[i]
        var k = floor((1f - chairPhase[i]) / sp).toInt()
        while (k >= 0) {
            val tt = chairPhase[i] + k * sp
            if (tt < 1f) pushChair(i, tt, 0)
            k--
        }
    }

    private fun pushChair(i: Int, tt: Float, load: Int): Boolean {
        if (chairCount[i] >= MAX_CHAIRS) return false
        val idx = (chairFirst[i] + chairCount[i]) % MAX_CHAIRS
        chairTs[i][idx] = tt
        chairLoads[i][idx] = load
        chairCount[i]++
        return true
    }

    /** Silla o cabina [k] del remonte [i], de la más alta a la más baja: por dónde va (0 abajo, 1 arriba). */
    fun chairT(i: Int, k: Int): Float = chairTs[i][(chairFirst[i] + k) % MAX_CHAIRS]

    /** Cuántos van en la silla o cabina [k] del remonte [i]. */
    fun chairLoad(i: Int, k: Int): Int = chairLoads[i][(chairFirst[i] + k) % MAX_CHAIRS]

    /**
     * Sale una silla: suben los primeros de la cola que ya esperan en el pie del cable. Con los
     * remontes como cuello de botella, solo los que permite su crédito.
     */
    private fun depart(i: Int, tStart: Float) {
        val q = queue[i]
        val board = boardSlots(i)
        val foot = footDp(i)
        val limited = liftsLimited()
        var limit = min(liftSeats[i], board)
        if (limited) limit = min(limit, floor(credit[i]).toInt())
        var n = 0
        while (n < limit && n < queueLen[i]) {
            if (pathS[q[n]] > Layout.slotS(n, board, foot, fromBase[i]) + BOARD_DP) break
            n++
        }
        if (!pushChair(i, tStart, n)) return
        if (limited) credit[i] -= n
        for (k in 0 until n) {
            val d = dequeue(i)
            state[d] = RIDE
            t[d] = tStart
            seat[d] = k
            seats[d] = liftSeats[i]
            seatOffset(i, k, liftSeats[i])
            seatX[d] = pt[0]
            seatY[d] = pt[1]
            anchorDp[d] = anchorTargetDp(i)
            placeRider(d, i)
        }
    }

    /**
     * El sitio de cada pasajero respecto del cable (dp): sentado en su silla, agarrado a la percha del
     * telesquí, sobre la cinta o dentro de su cabina.
     */
    private fun seatOffset(i: Int, k: Int, n: Int) {
        pt[0] = 0f
        pt[1] = when (liftVisual[i]) {
            VISUAL_CHAIR -> {
                pt[0] = (k - (n - 1) / 2f) * CHAIR_SEAT_DP
                CHAIR_HANG_DP - DOT_LIFT_DP
            }
            VISUAL_TBAR -> TBAR_HANG_DP - DOT_LIFT_DP
            VISUAL_CABIN -> CABIN_HANG_DP + CABIN_H_DP / 2f
            VISUAL_TRAM -> TRAM_HANG_DP + TRAM_H_DP / 2f
            else -> 0f
        }
    }

    /** Altura del arranque del cable respecto de la línea de la plaza (dp); 0 en la montaña. */
    private fun anchorTargetDp(i: Int): Float =
        if (fromBase[i]) (Layout.cableBottomY(liftVisual[i], map.plazaTop, wpd) - map.plazaTop) / wpd else 0f

    private fun stepRide(d: Int, dt: Float) {
        val i = liftOf[d]
        val g = lifts[i]
        t[d] += dt * liftSpeed[i] / g.length
        if (t[d] >= 1f) {
            arriveTop(d, i)
            return
        }
        val m = SEAT_SPEED_DP * dt
        seatOffset(i, seat[d], seats[d])
        seatX[d] += (pt[0] - seatX[d]).coerceIn(-m, m)
        seatY[d] += (pt[1] - seatY[d]).coerceIn(-m, m)
        anchorDp[d] += (anchorTargetDp(i) - anchorDp[d]).coerceIn(-m, m)
        shown[d] = if (liftVisual[i] >= VISUAL_CABIN) {
            max(0f, shown[d] - dt / HIDE_SECONDS)
        } else {
            min(1f, shown[d] + dt / HIDE_SECONDS)
        }
        placeRider(d, i)
    }

    /**
     * En los extremos del cable el pasajero va en su pie, donde espera para subir o llega; en
     * [BOARD_RAMP_DP] de recorrido pasa a su sitio y al acabar vuelve. Así ni sube ni baja de un salto.
     */
    private fun placeRider(d: Int, i: Int) {
        val g = lifts[i]
        val by = if (fromBase[i]) map.plazaTop + anchorDp[d] * wpd else g.by
        val tt = t[d]
        val share = Layout.smoothstep(min(tt, 1f - tt) * g.length / wpd / BOARD_RAMP_DP)
        x[d] = g.bx + (g.tx - g.bx) * tt + seatX[d] * share * wpd
        y[d] = by + (g.ty - by) * tt + seatY[d] * share * wpd
        alpha[d] = shown[d]
    }

    private fun arriveTop(d: Int, i: Int) {
        val n = geo.liftTopNode[i]
        x[d] = nodes[n].x
        y[d] = nodes[n].y
        alpha[d] = shown[d]
        continueFrom(d, n)
    }

    // ------------------------------------------------------------------ Pistas

    private fun startSki(d: Int, j: Int) {
        state[d] = SKI
        slopeOf[d] = j
        t[d] = 0f
        entries[j]++
        val g = slopes[j]
        x[d] = g.x(0f)
        y[d] = g.y(0f)
        alpha[d] = shown[d]
    }

    /**
     * Baja por el centro al salir del nodo, se abre poco a poco por su carril haciendo eses (anchas
     * y lentas en las verdes, cortas en las negras: [swing]) y se vuelve a juntar al acabar. Nunca
     * se sale de la pista, que también se estrecha en los extremos.
     */
    private fun stepSki(d: Int, dt: Float) {
        val j = slopeOf[d]
        val g = slopes[j]
        val sat = if (slopeSaturated[j]) 0.7f else 1f
        val speed = Balance.slopeSkiSpeed.getValue(g.slot.difficulty)
        t[d] += dt * speed * speedMul[d] * sat / g.length
        if (t[d] >= 1f) {
            endSki(d, j)
            return
        }
        val tt = t[d]
        val lenDp = g.length / wpd
        val sDp = tt * lenDp
        val half = if (slopeHalf[j] < 0f) Layout.slopeHalfWidthDp(slopeLevel[j]) else slopeHalf[j]
        val swing = swing(g.slot.difficulty, lane[d], phase[d], sDp, turnMul[d])
        val off = half * Layout.slopeTaper(sDp, lenDp) * Layout.skiSpread(sDp, lenDp) * swing * wpd
        val ddx = g.dx(tt)
        val ddy = g.dy(tt)
        val len = sqrt(ddx * ddx + ddy * ddy).coerceAtLeast(1e-5f)
        x[d] = g.x(tt) - ddy / len * off
        y[d] = g.y(tt) + ddx / len * off
        // Quien sale de una cabina cerrada aparece poco a poco.
        shown[d] = min(1f, shown[d] + dt / APPEAR_SECONDS)
        alpha[d] = shown[d]
    }

    private fun endSki(d: Int, j: Int) {
        laps[d]--
        val g = slopes[j]
        x[d] = g.x(1f)
        y[d] = g.y(1f)
        val n = geo.slopeToNode[j]
        if (n >= 0) {
            continueFrom(d, n)
            return
        }
        // En la plaza: baja al paseo y va a otro remonte, o se va.
        state[d] = WALK
        onWalk[d] = false
        shown[d] = 1f
        route[d] = if (laps[d] > 0) chooseBaseLift() else -1
        if (route[d] >= 0) liftOf[d] = route[d]
    }

    private fun updateSlopeSaturation(dt: Float) {
        updateSaturationFlags()
        val m = HALF_SPEED_DP * dt
        for (j in 0 until nSlopes) {
            val target = Layout.slopeHalfWidthDp(slopeLevel[j]) * if (slopeSaturated[j]) SATURATED_SPREAD else 1f
            slopeHalf[j] = if (slopeHalf[j] < 0f) target else slopeHalf[j] + (target - slopeHalf[j]).coerceIn(-m, m)
        }
    }

    private fun updateSaturationFlags() {
        if (bottleneck != Bottleneck.SLOPES) {
            for (j in 0 until nSlopes) slopeSaturated[j] = false
            return
        }
        var maxRatio = 0f
        for (j in 0 until nSlopes) {
            if (slopeLevel[j] <= 0) continue
            val nominal = (slopeCap[j] / 60.0 / scale * LAPS_AVG).toFloat().coerceAtLeast(1e-4f)
            maxRatio = max(maxRatio, entryRate[j] / nominal)
        }
        for (j in 0 until nSlopes) {
            if (slopeLevel[j] <= 0) {
                slopeSaturated[j] = false
                continue
            }
            val nominal = (slopeCap[j] / 60.0 / scale * LAPS_AVG).toFloat().coerceAtLeast(1e-4f)
            slopeSaturated[j] = maxRatio <= 0f || entryRate[j] / nominal >= 0.8f * maxRatio
        }
    }

    // ------------------------------------------------------------------ Irse

    /** Se desvanece donde está, sin moverse. Si ya no se le ve (en una cabina cerrada), se va sin más. */
    private fun startLeave(d: Int, angry: Boolean) {
        this.angry[d] = angry
        if (alpha[d] <= 0f) {
            free(d)
            return
        }
        state[d] = LEAVE
        fade[d] = 1f
        fadeFrom[d] = alpha[d]
    }

    private fun stepLeave(d: Int, dt: Float) {
        fade[d] -= dt / FADE_SECONDS
        if (fade[d] <= 0f) {
            free(d)
            return
        }
        alpha[d] = fadeFrom[d] * fade[d]
    }

    companion object {
        const val FREE = 0
        const val WALK = 1
        const val QUEUE = 2
        const val RIDE = 3
        const val SKI = 4
        const val LEAVE = 5

        val N = Balance.MAX_DOTS
        /** Andando por la plaza (unidades de mapa por segundo). */
        const val WALK_SPEED = 0.07f
        /** Avanzando por el recorrido de la cola (dp por segundo). */
        const val QUEUE_SPEED_DP = 30f
        /**
         * Lo que puede embarcar una cola por segundo (puntos): avanza un hueco por cada uno que sube,
         * con margen. La escala se elige para no pedir más.
         */
        val QUEUE_RIDES = QUEUE_SPEED_DP / Layout.SLOT_DP * 0.8
        const val PATIENCE_ORANGE = 8f
        const val PATIENCE_RED = 14f
        const val PATIENCE_LEAVE = 20f
        const val TAP_ROOM = 8
        const val FADE_SECONDS = 0.7f
        /** Fundido al salir de la Taquilla o de una cabina cerrada, y al subir a ella. */
        const val APPEAR_SECONDS = 0.3f
        const val HIDE_SECONDS = 0.25f
        /** Medio ancho de la puerta de la Taquilla (dp). */
        const val DOOR_DP = 3f
        /** Un pasajero se acerca a su sitio en la silla a esta velocidad (dp/s) si el remonte cambia de tipo. */
        const val SEAT_SPEED_DP = 12f
        /**
         * Al subir y al bajar: en estos dp de cada extremo del cable el pasajero pasa del pie del
         * cable a su sitio (la silla, la percha o la cabina) y vuelve.
         */
        const val BOARD_RAMP_DP = 8f
        /** Una pista saturada reparte a sus esquiadores en menos ancho; el ancho cambia a esta velocidad (dp/s). */
        const val SATURATED_SPREAD = 0.75f
        const val HALF_SPEED_DP = 2f
        /** Para subir hay que estar en el pie del cable (con este margen, en dp). */
        const val BOARD_DP = 0.5f
        /** Su carril y sus eses nunca pasan de esta parte del medio ancho de la pista. */
        const val SWING_SHARE = 0.9f

        /** Parte del medio ancho que ocupan las eses; el resto, hasta [SWING_SHARE], es su carril. */
        fun turnShare(d: Difficulty): Float = when (d) {
            Difficulty.GREEN -> 0.6f
            Difficulty.BLUE -> 0.55f
            Difficulty.RED -> 0.5f
            Difficulty.BLACK -> 0.45f
            Difficulty.PARK -> 0.5f
        }

        /** Lo que se baja en una ese entera (dp): anchas y lentas en las verdes, cortas en las negras. */
        fun turnDp(d: Difficulty): Float = when (d) {
            Difficulty.GREEN -> 30f
            Difficulty.BLUE -> 24f
            Difficulty.RED -> 18f
            Difficulty.BLACK -> 13f
            Difficulty.PARK -> 22f
        }

        /**
         * Dónde va de lado un esquiador, en partes del medio ancho que le deja la pista (de −1 a 1):
         * su carril ([lane], de −1 a 1) y las eses de su dificultad, a [sDp] dp de la salida, con su
         * [phase] y su ritmo ([turnMul]). Nunca pasa de [SWING_SHARE].
         */
        fun swing(d: Difficulty, lane: Float, phase: Float, sDp: Float, turnMul: Float): Float {
            val share = turnShare(d)
            return (SWING_SHARE - share) * lane + share * sin(phase + sDp / (turnDp(d) * turnMul) * 6.283f)
        }
        private const val QUEUE_ARRAY = 32
        const val MAX_CHAIRS = 64
        /** Al menos estas sillas en el cable, aunque vayan vacías. */
        const val MIN_CHAIRS_ON_LINE = 4f
        /** Plazas que se dibujan por cabina: los pasajeros no se ven, solo marcan el ritmo de embarque. */
        const val CABIN_SEATS = 8

        // Geometría de los remontes (dp). La comparten la simulación y el render.
        const val VISUAL_CONVEYOR = 0
        const val VISUAL_TBAR = 1
        const val VISUAL_CHAIR = 2
        const val VISUAL_CABIN = 3
        const val VISUAL_TRAM = 4
        const val TBAR_HANG_DP = 3.5f
        const val CHAIR_HANG_DP = 4.5f
        const val CHAIR_SEAT_DP = 3f
        const val CABIN_HANG_DP = 2f
        const val CABIN_W_DP = 8.5f
        const val CABIN_H_DP = 6.5f
        /** Cuánto sube el centro del punto sobre el asiento para quedar «sentado». */
        const val DOT_LIFT_DP = 1.6f
        const val TRAM_HANG_DP = 3f
        const val TRAM_W_DP = 13f
        const val TRAM_H_DP = 9.5f

        /** Aspecto de cada tipo de remonte: cinta, telesquí, telesillas, telecabina o teleférico. */
        fun visualOf(type: LiftTypeDef): Int = when {
            type.id == "cinta" -> VISUAL_CONVEYOR
            type.id == "telesqui" -> VISUAL_TBAR
            type.id.startsWith("telesilla") -> VISUAL_CHAIR
            type.id == "teleferico" -> VISUAL_TRAM
            else -> VISUAL_CABIN
        }

        fun visualSeats(visual: Int, seats: Int): Int = when (visual) {
            VISUAL_CONVEYOR, VISUAL_TBAR -> 1
            VISUAL_CHAIR -> seats
            else -> min(seats, CABIN_SEATS)
        }

        /** Separación mínima entre sillas en pantalla (dp), según su tamaño. */
        fun minSpacingDp(visual: Int): Float = when (visual) {
            VISUAL_CONVEYOR -> 4f
            VISUAL_TBAR -> 6f
            VISUAL_CHAIR -> 7f
            VISUAL_CABIN -> 13f
            else -> 19f
        }

        const val RATE_TAU = 4f
        const val PREWARM_DT = 0.1f
        /** Las sillas pasan un 20 % más a menudo de lo justo, para que sin cuello de botella no haya cola. */
        const val CHAIR_HEADROOM = 1.2
        /**
         * Tope de puntos a la vista (de media) y de puntos en total (con los que van tapados) para
         * elegir la escala. Se baja de escala si la anterior cabe con este margen.
         */
        const val SEEN_DOTS = 200.0
        val TOTAL_DOTS = N - 40.0
        const val SCALE_MARGIN = 0.85
        /** Lo que dura un esquiador y lo que se le ve, hasta medirlo (s). */
        const val LIFE_START = 60.0
        const val SEEN_START = 40.0
        const val STATS_WEIGHT = 0.02
        val LAPS_AVG = (Balance.LAPS_MIN + Balance.LAPS_MAX) / 2.0

        /** Escalas de punto: 1, 2, 3, 5, 10, 20, 30, 50… (de una a la siguiente, como mucho ×2). */
        private val STEPS = doubleArrayOf(1.0, 2.0, 3.0, 5.0)
        val SCALES: DoubleArray = DoubleArray(64) { i -> STEPS[i % 4] * Math.pow(10.0, (i / 4).toDouble()) }
    }
}
