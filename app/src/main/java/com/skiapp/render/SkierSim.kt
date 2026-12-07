package com.skiapp.render

import com.skiapp.data.Balance
import com.skiapp.data.LiftTypeDef
import com.skiapp.data.MountainMap
import com.skiapp.data.StationDef
import com.skiapp.engine.Bottleneck
import com.skiapp.engine.Economy
import com.skiapp.engine.GameState
import com.skiapp.engine.Lifts
import com.skiapp.engine.Slopes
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
 * - Los puntos llegan al ritmo de la demanda dividida por la escala (1 punto = [scale] esquiadores).
 *   La escala se elige con los esquiadores atendidos, para que la montaña nunca pase de ~300 puntos.
 * - Los remontes llevan sillas al ritmo de su capacidad; si la economía dice que los remontes son
 *   el cuello de botella, cada uno embarca solo su capacidad nominal y la cola crece sola.
 * - Todo vive en arrays de tamaño fijo (pool): no se crean objetos en cada frame.
 */
class SkierSim(private val station: StationDef, seed: Int = 7) {

    private val rnd = Random(seed)
    private val map = station.map
    private val lifts = Geo.of(map).lifts
    private val slopes = Geo.of(map).slopes
    private val nLifts = lifts.size
    private val nSlopes = slopes.size

    // ------------------------------------------------------------------ Pool de puntos
    val state = IntArray(N)
    val x = FloatArray(N)
    val y = FloatArray(N)
    val wait = FloatArray(N)
    val alpha = FloatArray(N)
    val angry = BooleanArray(N)
    internal val liftOf = IntArray(N)
    internal val slopeOf = IntArray(N)
    private val t = FloatArray(N)
    private val speedMul = FloatArray(N)
    private val lane = FloatArray(N)
    private val phase = FloatArray(N)
    private val wobbleFreq = FloatArray(N)
    private val laps = IntArray(N)
    private val seat = IntArray(N)
    private val seats = IntArray(N)
    private val leaving = BooleanArray(N)
    private var allocCursor = 0

    // ------------------------------------------------------------------ Remontes
    private val queue = Array(nLifts) { IntArray(QUEUE_MAX) }
    val queueLen = IntArray(nLifts)
    private val liftLevel = IntArray(nLifts)
    private val liftCap = DoubleArray(nLifts)
    /** Avance de la silla que está en la estación inferior, en fracción de recorrido. */
    val chairPhase = FloatArray(nLifts)
    /** Separación entre sillas, en fracción de recorrido (0 = sin construir). */
    val chairSpacing = FloatArray(nLifts)
    private val liftSpeed = FloatArray(nLifts)
    /** Plazas por silla o cabina de cada remonte. */
    val liftSeats = IntArray(nLifts)
    /** Aspecto de cada remonte ([VISUAL_CONVEYOR] … [VISUAL_TRAM]). */
    val liftVisual = IntArray(nLifts)
    private val credit = FloatArray(nLifts)

    // ------------------------------------------------------------------ Pistas
    private val slopeLevel = IntArray(nSlopes)
    private val slopeCap = DoubleArray(nSlopes)
    private val entries = IntArray(nSlopes)
    private val entryRate = FloatArray(nSlopes)
    val slopeSaturated = BooleanArray(nSlopes)

    // ------------------------------------------------------------------ Economía (entrada)
    private var demand = 0.0
    private var served = 0.0
    private var occupancy = 0.0
    private var bottleneck = Bottleneck.NONE
    private var spawnAcc = 0.0

    /** Esquiadores que representa cada punto (1, 2, 5, 10, 20, 50…). */
    var scale: Double = 1.0
        private set
    var time = 0f
        private set
    /** Último factor mundo/dp conocido (para separar las sillas en dp de pantalla). */
    private var lastWpd = 0f

    // Buffers para elegir rutas sin crear objetos.
    private val candKind = IntArray(16)
    private val candIndex = IntArray(16)
    private val candWeight = DoubleArray(16)

    /** Copia del estado lo que necesita la simulación. Barato: se llama en cada frame. */
    fun sync(s: GameState, eco: Economy) {
        demand = eco.demand
        served = eco.served
        occupancy = eco.occupancy
        bottleneck = eco.bottleneck
        val mods = eco.modifiers
        for (i in 0 until nLifts) {
            val slot = lifts[i].slot
            liftLevel[i] = s.liftLevel(slot.id)
            liftCap[i] = Lifts.capacity(station, slot, liftLevel[i], mods)
        }
        for (j in 0 until nSlopes) {
            val slot = slopes[j].slot
            slopeLevel[j] = s.slopeLevel(slot.id)
            slopeCap[j] = Slopes.capacity(station, slot, slopeLevel[j], mods)
        }
        updateScale()
        updateChairs()
    }

    private fun updateScale() {
        var idx = SCALES.indexOfFirst { it >= scale }.coerceAtLeast(0)
        while (idx < SCALES.size - 1 && !fits(SCALES[idx])) idx++
        while (idx > 0 && expected(SCALES[idx - 1]) < SCALE_DOWN_DOTS && fits(SCALES[idx - 1])) idx--
        scale = SCALES[idx]
    }

    /** Puntos que habrá en la montaña con la escala [sc]: los atendidos por el tiempo que se quedan. */
    private fun expected(sc: Double) = served / 60.0 / sc * STAY_SECONDS

    /**
     * Una escala vale si no llena la montaña y si cada remonte puede llevar a la vista su capacidad
     * nominal sin juntar las sillas más de [MIN_CHAIR_SPACING_DP]: así la cola solo crece cuando la
     * economía dice que el remonte no da abasto.
     */
    private fun fits(sc: Double): Boolean {
        if (expected(sc) > SCALE_UP_DOTS) return false
        if (lastWpd <= 0f) return true
        val minSpacing = MIN_CHAIR_SPACING_DP * lastWpd
        for (i in 0 until nLifts) {
            if (liftLevel[i] <= 0) continue
            val type = Lifts.typeDef(station, Lifts.typeIndex(lifts[i].slot, liftLevel[i]))
            val maxRides = type.speed / minSpacing * type.seats
            if (liftCap[i] / 60.0 / sc * LAPS_AVG * CHAIR_HEADROOM > maxRides) return false
        }
        return true
    }

    private fun updateChairs() {
        for (i in 0 until nLifts) {
            if (liftLevel[i] <= 0) {
                chairSpacing[i] = 0f
                continue
            }
            val geo = lifts[i]
            val type = Lifts.typeDef(station, Lifts.typeIndex(geo.slot, liftLevel[i]))
            liftVisual[i] = visualOf(type)
            liftSeats[i] = type.seats
            liftSpeed[i] = type.speed
            // Viajes por segundo que debe poder dar el remonte (con un 20 % de holgura).
            val nominal = nominalRides(i) * CHAIR_HEADROOM
            var chairRate = nominal / type.seats
            val minSpacing = if (lastWpd > 0f) MIN_CHAIR_SPACING_DP * lastWpd else MIN_CHAIR_SPACING_FALLBACK
            chairRate = min(chairRate, (type.speed / minSpacing).toDouble())
            chairRate = max(chairRate, (2f * type.speed / geo.length).toDouble())
            chairSpacing[i] = (type.speed / (chairRate * geo.length)).toFloat()
        }
    }

    /** Viajes por segundo (en puntos) que da el remonte [i] a su capacidad nominal. */
    private fun nominalRides(i: Int): Double = liftCap[i] / 60.0 / scale * LAPS_AVG

    /** Avanza la simulación [dt] segundos. [worldPerDp] convierte dp a unidades de mapa. */
    fun step(dt: Float, worldPerDp: Float) {
        if (dt <= 0f) return
        if (worldPerDp != lastWpd) {
            lastWpd = worldPerDp
            updateScale()
            updateChairs()
        }
        time += dt
        spawnAcc += dt * demand / 60.0 / scale
        var budget = 4
        while (spawnAcc >= 1.0 && budget-- > 0) {
            spawnAcc -= 1.0
            spawn(fromTap = false)
        }
        if (spawnAcc > 3.0) spawnAcc = 3.0

        val k = 1f - exp(-dt / RATE_TAU)
        for (i in 0 until nLifts) stepLift(i, dt)
        for (j in 0 until nSlopes) {
            entryRate[j] += (entries[j] / dt - entryRate[j]) * k
            entries[j] = 0
        }
        updateSlopeSaturation()

        for (d in 0 until N) {
            when (state[d]) {
                WALK -> stepWalk(d, dt)
                RIDE -> stepRide(d, dt, worldPerDp)
                SKI -> stepSki(d, dt, worldPerDp)
                LEAVE -> stepLeave(d, dt)
            }
        }
        for (i in 0 until nLifts) stepQueue(i, dt, worldPerDp)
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

    val activeDots: Int get() = state.count { it != FREE }

    // ------------------------------------------------------------------ Llegadas

    private fun spawn(fromTap: Boolean): Boolean {
        var lift = chooseLiftFrom(MountainMap.BASE)
        if (lift < 0) return false
        if (fromTap && queueLen[lift] >= TAP_ROOM) {
            lift = shortestBaseQueue()
            if (lift < 0 || queueLen[lift] >= TAP_ROOM) return false
        }
        val d = alloc()
        if (d < 0) return false
        state[d] = WALK
        x[d] = map.spawnPoint.x + (rnd.nextFloat() - 0.5f) * 0.02f
        y[d] = map.spawnPoint.y
        liftOf[d] = lift
        slopeOf[d] = -1
        laps[d] = rnd.nextInt(Balance.LAPS_MIN, Balance.LAPS_MAX + 1)
        speedMul[d] = 0.8f + rnd.nextFloat() * 0.4f
        lane[d] = rnd.nextFloat() * 2f - 1f
        phase[d] = rnd.nextFloat() * 6.283f
        wobbleFreq[d] = 3f + rnd.nextFloat() * 3f
        wait[d] = 0f
        alpha[d] = 1f
        angry[d] = false
        leaving[d] = false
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

    private fun shortestBaseQueue(): Int {
        var best = -1
        for (i in 0 until nLifts) {
            if (liftLevel[i] > 0 && lifts[i].slot.fromNode == MountainMap.BASE) {
                if (best < 0 || queueLen[i] < queueLen[best]) best = i
            }
        }
        return best
    }

    // ------------------------------------------------------------------ Elección de ruta

    /** Remonte que sale de [node], elegido al azar ponderando por capacidad. */
    private fun chooseLiftFrom(node: String): Int {
        var total = 0.0
        for (i in 0 until nLifts) if (liftLevel[i] > 0 && lifts[i].slot.fromNode == node) total += liftCap[i]
        if (total <= 0.0) return -1
        var r = rnd.nextDouble() * total
        for (i in 0 until nLifts) {
            if (liftLevel[i] > 0 && lifts[i].slot.fromNode == node) {
                r -= liftCap[i]
                if (r <= 0.0) return i
            }
        }
        return -1
    }

    /** En un nodo de montaña: bajar por una pista o coger otro remonte (ponderado por capacidad). */
    private fun continueFrom(d: Int, node: String) {
        var n = 0
        val mustDescend = laps[d] <= 0
        for (j in 0 until nSlopes) {
            val slot = slopes[j].slot
            if (slopeLevel[j] > 0 && slot.fromNode == node && n < candKind.size) {
                if (mustDescend && slot.toNode != MountainMap.BASE && hasSlopeToBase(node)) continue
                candKind[n] = SKI
                candIndex[n] = j
                candWeight[n] = slopeCap[j]
                n++
            }
        }
        if (!mustDescend) {
            for (i in 0 until nLifts) {
                if (liftLevel[i] > 0 && lifts[i].slot.fromNode == node && n < candKind.size) {
                    candKind[n] = QUEUE
                    candIndex[n] = i
                    candWeight[n] = liftCap[i]
                    n++
                }
            }
        }
        if (n == 0) {
            startLeave(d, angry = false)
            return
        }
        var total = 0.0
        for (c in 0 until n) total += candWeight[c]
        var r = rnd.nextDouble() * total
        var pick = n - 1
        for (c in 0 until n) {
            r -= candWeight[c]
            if (r <= 0.0) {
                pick = c
                break
            }
        }
        if (candKind[pick] == SKI) startSki(d, candIndex[pick]) else enqueue(d, candIndex[pick])
    }

    private fun hasSlopeToBase(node: String): Boolean {
        for (j in 0 until nSlopes) {
            val slot = slopes[j].slot
            if (slopeLevel[j] > 0 && slot.fromNode == node && slot.toNode == MountainMap.BASE) return true
        }
        return false
    }

    // ------------------------------------------------------------------ Estados

    private fun stepWalk(d: Int, dt: Float) {
        val tx: Float
        val ty: Float
        if (leaving[d]) {
            tx = map.exitPoint.x
            ty = map.exitPoint.y
        } else {
            val geo = lifts[liftOf[d]]
            tx = geo.bx
            ty = geo.by + 0.004f
        }
        if (moveTowards(d, tx, ty, WALK_SPEED * dt)) {
            if (leaving[d]) {
                state[d] = LEAVE
            } else {
                enqueue(d, liftOf[d])
            }
        }
    }

    private fun enqueue(d: Int, lift: Int) {
        if (liftLevel[lift] <= 0) {
            startLeave(d, angry = false)
            return
        }
        if (queueLen[lift] >= QUEUE_MAX) {
            startLeave(d, angry = true)
            return
        }
        queue[lift][queueLen[lift]++] = d
        state[d] = QUEUE
        liftOf[d] = lift
        wait[d] = 0f
    }

    private fun stepLift(i: Int, dt: Float) {
        val spacing = chairSpacing[i]
        if (spacing <= 0f) return
        val geo = lifts[i]
        if (liftsLimited()) {
            // Cuello de botella en los remontes: cada uno embarca exactamente su capacidad nominal.
            credit[i] = min(credit[i] + dt * nominalRides(i).toFloat(), liftSeats[i] * 2f)
        }
        chairPhase[i] += dt * liftSpeed[i] / geo.length
        var guard = 8
        while (chairPhase[i] >= spacing && guard-- > 0) {
            chairPhase[i] -= spacing
            boardChair(i, chairPhase[i])
        }
        if (chairPhase[i] >= spacing) chairPhase[i] %= spacing
    }

    private fun boardChair(i: Int, tStart: Float) {
        var n = min(liftSeats[i], queueLen[i])
        if (liftsLimited()) {
            n = min(n, floor(credit[i]).toInt())
            credit[i] -= n
        }
        for (s in 0 until n) {
            val d = dequeue(i)
            state[d] = RIDE
            t[d] = tStart
            seat[d] = s
            seats[d] = liftSeats[i]
        }
    }

    private fun liftsLimited() = bottleneck == Bottleneck.LIFTS && occupancy > 1.0

    private fun dequeue(i: Int): Int {
        val q = queue[i]
        val d = q[0]
        System.arraycopy(q, 1, q, 0, queueLen[i] - 1)
        queueLen[i]--
        return d
    }

    private fun stepRide(d: Int, dt: Float, wpd: Float) {
        val i = liftOf[d]
        val geo = lifts[i]
        t[d] += dt * liftSpeed[i] / geo.length
        if (t[d] >= 1f) {
            x[d] = geo.tx
            y[d] = geo.ty
            continueFrom(d, geo.slot.toNode)
            return
        }
        // Cada tipo coloca a sus pasajeros a su manera: sobre la cinta, colgados de la percha,
        // sentados en la silla (en horizontal) o dentro de la cabina.
        val centered = seat[d] - (seats[d] - 1) / 2f
        val ox: Float
        val oy: Float
        when (liftVisual[i]) {
            VISUAL_CONVEYOR -> { ox = 0f; oy = 0f }
            VISUAL_TBAR -> { ox = 0f; oy = TBAR_HANG_DP }
            VISUAL_CHAIR -> { ox = centered * CHAIR_SEAT_DP; oy = CHAIR_HANG_DP - DOT_LIFT_DP }
            VISUAL_CABIN -> { ox = centered * CABIN_SEAT_DP; oy = CABIN_HANG_DP + CABIN_H_DP / 2f }
            else -> { ox = centered * TRAM_SEAT_DP; oy = TRAM_HANG_DP + TRAM_H_DP / 2f }
        }
        x[d] = geo.x(t[d]) + ox * wpd
        y[d] = geo.y(t[d]) + oy * wpd
    }

    private fun startSki(d: Int, j: Int) {
        state[d] = SKI
        slopeOf[d] = j
        t[d] = 0f
        entries[j]++
    }

    private fun stepSki(d: Int, dt: Float, wpd: Float) {
        val j = slopeOf[d]
        val geo = slopes[j]
        val sat = if (slopeSaturated[j]) 0.7f else 1f
        val speed = Balance.slopeSkiSpeed.getValue(geo.slot.difficulty)
        t[d] += dt * speed * speedMul[d] * sat / geo.length
        if (t[d] >= 1f) {
            laps[d]--
            val node = geo.slot.toNode
            x[d] = geo.x(1f)
            y[d] = geo.y(1f)
            if (node == MountainMap.BASE) {
                if (laps[d] <= 0) {
                    startLeave(d, angry = false)
                } else {
                    val lift = chooseLiftFrom(MountainMap.BASE)
                    if (lift < 0) startLeave(d, angry = false) else {
                        state[d] = WALK
                        liftOf[d] = lift
                    }
                }
            } else {
                continueFrom(d, node)
            }
            return
        }
        val tt = t[d]
        val ddx = geo.dx(tt)
        val ddy = geo.dy(tt)
        val len = sqrt(ddx * ddx + ddy * ddy).coerceAtLeast(1e-5f)
        val nx = -ddy / len
        val ny = ddx / len
        val halfWidth = slopeHalfWidthDp(slopeLevel[j]) * (if (slopeSaturated[j]) 0.6f else 0.8f)
        val off = (lane[d] * halfWidth + sin(phase[d] + tt * wobbleFreq[d] * 6.283f) * WOBBLE_DP) * wpd
        x[d] = geo.x(tt) + nx * off
        y[d] = geo.y(tt) + ny * off
    }

    private fun startLeave(d: Int, angry: Boolean) {
        this.angry[d] = angry
        if (angry) {
            state[d] = LEAVE
        } else {
            state[d] = WALK
            leaving[d] = true
        }
    }

    private fun stepLeave(d: Int, dt: Float) {
        alpha[d] -= dt / FADE_SECONDS
        if (angry[d]) y[d] += 0.01f * dt
        if (alpha[d] <= 0f) {
            state[d] = FREE
            alpha[d] = 0f
        }
    }

    private fun stepQueue(i: Int, dt: Float, wpd: Float) {
        val geo = lifts[i]
        val q = queue[i]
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
            var col = k / QUEUE_ROWS
            var row = k % QUEUE_ROWS
            if (col % 2 == 1) row = QUEUE_ROWS - 1 - row
            col += 1
            val tx = geo.bx + geo.slot.queueDir * col * SLOT_DP * wpd
            val ty = geo.by + (row - 1) * SLOT_DP * wpd
            moveTowards(d, tx, ty, QUEUE_SPEED * dt)
            k++
        }
    }

    private fun updateSlopeSaturation() {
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

    /** Mueve el punto hacia (tx, ty); devuelve true si ha llegado. */
    private fun moveTowards(d: Int, tx: Float, ty: Float, maxStep: Float): Boolean {
        val dx = tx - x[d]
        val dy = ty - y[d]
        val dist = sqrt(dx * dx + dy * dy)
        if (dist <= maxStep || dist < 1e-4f) {
            x[d] = tx
            y[d] = ty
            return true
        }
        x[d] += dx / dist * maxStep
        y[d] += dy / dist * maxStep
        return false
    }

    companion object {
        const val FREE = 0
        const val WALK = 1
        const val QUEUE = 2
        const val RIDE = 3
        const val SKI = 4
        const val LEAVE = 5

        val N = Balance.MAX_DOTS
        const val WALK_SPEED = 0.07f
        const val QUEUE_SPEED = 0.05f
        const val PATIENCE_ORANGE = 8f
        const val PATIENCE_RED = 14f
        const val PATIENCE_LEAVE = 20f
        const val QUEUE_ROWS = 4
        const val QUEUE_MAX = 48
        const val TAP_ROOM = 8
        const val FADE_SECONDS = 0.7f
        const val SLOT_DP = 5.5f
        const val WOBBLE_DP = 2.2f
        /** Separación mínima entre sillas, en dp de pantalla. */
        const val MIN_CHAIR_SPACING_DP = 6f
        const val MIN_CHAIR_SPACING_FALLBACK = 0.012f

        // Geometría de los remontes (dp). La comparten la simulación y el render.
        const val VISUAL_CONVEYOR = 0
        const val VISUAL_TBAR = 1
        const val VISUAL_CHAIR = 2
        const val VISUAL_CABIN = 3
        const val TBAR_HANG_DP = 3.5f
        const val CHAIR_HANG_DP = 4.5f
        const val CHAIR_SEAT_DP = 3f
        const val CABIN_HANG_DP = 2f
        const val CABIN_W_DP = 11f
        const val CABIN_H_DP = 8f
        const val CABIN_SEAT_DP = 0.9f
        /** Cuánto sube el centro del punto sobre el asiento para quedar «sentado». */
        const val DOT_LIFT_DP = 1.6f

        const val VISUAL_TRAM = 4
        const val TRAM_HANG_DP = 3f
        const val TRAM_W_DP = 17f
        const val TRAM_H_DP = 12f
        const val TRAM_SEAT_DP = 0.35f

        /** Aspecto de cada tipo de remonte: cinta, telesquí, telesillas, telecabina o teleférico. */
        fun visualOf(type: LiftTypeDef): Int = when {
            type.id == "cinta" -> VISUAL_CONVEYOR
            type.id == "telesqui" -> VISUAL_TBAR
            type.id.startsWith("telesilla") -> VISUAL_CHAIR
            type.id == "teleferico" -> VISUAL_TRAM
            else -> VISUAL_CABIN
        }
        const val RATE_TAU = 4f
        const val PREWARM_DT = 0.1f
        /** Las sillas pasan un 20 % más a menudo de lo justo, para que sin cuello de botella no haya cola. */
        const val CHAIR_HEADROOM = 1.2
        const val STAY_SECONDS = 140.0
        // Esquiando caben ~200 puntos; el resto del pool queda para colas y llegadas.
        const val SCALE_UP_DOTS = 200.0
        const val SCALE_DOWN_DOTS = 80.0
        val LAPS_AVG = (Balance.LAPS_MIN + Balance.LAPS_MAX) / 2.0

        /** Escalas de punto: 1, 2, 5, 10, 20, 50… */
        val SCALES: DoubleArray = DoubleArray(48) { i ->
            val pow = Math.pow(10.0, (i / 3).toDouble())
            when (i % 3) {
                0 -> pow
                1 -> 2 * pow
                else -> 5 * pow
            }
        }

        /** Medio ancho visual de una pista (dp) según su nivel. */
        fun slopeHalfWidthDp(level: Int): Float = slopeWidthDp(level) / 2f

        fun slopeWidthDp(level: Int): Float = 4f + 0.7f * (level - 1).coerceIn(0, 10)
    }
}
