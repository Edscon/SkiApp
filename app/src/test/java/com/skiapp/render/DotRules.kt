package com.skiapp.render

import com.skiapp.data.MountainMap
import com.skiapp.data.StationDef
import com.skiapp.engine.GameState
import com.skiapp.engine.Lifts
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Las reglas de «Esquiadores sin bugs», comprobadas en cada paso de la simulación con la geometría
 * exacta que se dibuja ([Layout]):
 *
 * - **Sin saltos**: entre dos pasos, ningún punto visible se mueve más de lo que permite la velocidad
 *   más alta de la simulación (más lo que mueve el zoom a lo que va anclado en dp). Solo aparecer y
 *   desaparecer, con su fundido, no cuentan. Al desvanecerse no se mueve.
 * - **Siempre en un sitio con sentido**: bajando dentro de su pista (en fila junto a sus extremos), en
 *   su silla o percha, en el recorrido de la cola de su remonte o andando por los caminos de la plaza
 *   (el paseo, la bajada desde el final de una pista y la puerta de la Taquilla). Nunca por la
 *   montaña, dentro de un edificio, de una estación o del zigzag de otro remonte, ni fuera de la vista.
 *   Los pasajeros de las cabinas cerradas no se ven.
 * - **Pool sin desbordar**: ninguna cola pasa de su tope.
 *
 * Las medidas van en dp de pantalla con el zoom de la cámara en cada paso (lienzo en dp).
 */
class DotRules(private val station: StationDef) {
    private val map: MountainMap = station.map
    private val geo = Geo.of(map)
    private val n = SkierSim.N
    private val prevState = IntArray(n)
    private val prevX = FloatArray(n)
    private val prevY = FloatArray(n)
    private val prevAlpha = FloatArray(n)
    /** Tiempo que lleva cada pasajero en un remonte de cabinas cerradas. */
    private val closedTime = FloatArray(n)
    private var started = false
    private var prevWpd = 0f

    private val counts = LinkedHashMap<String, Int>()
    private val examples = ArrayList<String>()
    var steps = 0
        private set

    /** Puntos de cada pista (polilínea fina) para medir la distancia al eje. */
    private val slopePts: List<FloatArray> = geo.slopes.map { g ->
        FloatArray((SAMPLES + 1) * 2).also { a ->
            for (k in 0..SAMPLES) {
                val t = k / SAMPLES.toFloat()
                a[2 * k] = g.x(t)
                a[2 * k + 1] = g.y(t)
            }
        }
    }

    /** Zoom (unidades de mapa por dp) y lo que enseña la cámara en el paso que se comprueba. */
    private var wpd = 1f
    private var left = 0f
    private var right = 0f
    private var top = 0f
    private var bottom = 0f
    private var walkY = 0f

    /** Lo que tapa en este paso (izq., arriba, der., abajo): estaciones y casetas, y después los edificios. */
    private val solids = ArrayList<FloatArray>()
    private val solidNames = ArrayList<String>()
    private var stationCount = 0
    /** El zigzag de cada remonte del pueblo construido (o null). */
    private val mazes = arrayOfNulls<FloatArray>(geo.lifts.size)

    private fun dp(v: Float) = v * wpd

    private fun fail(rule: String, detail: () -> String) {
        counts[rule] = (counts[rule] ?: 0) + 1
        if (examples.size < MAX_EXAMPLES && examples.none { it.startsWith("[$rule]") }) {
            examples += "[$rule] paso $steps: ${detail()}"
        }
    }

    /**
     * Comprueba el paso que se acaba de dar ([dt] segundos) con el estado [s], visto con [cam] en un
     * lienzo de [w] × [h] dp.
     */
    fun check(sim: SkierSim, s: GameState, dt: Float, cam: Camera, w: Float, h: Float) {
        steps++
        wpd = 1f / cam.scale
        left = cam.wx(0f)
        right = cam.wx(w)
        top = cam.wy(0f)
        bottom = cam.wy(h)
        walkY = Layout.walkY(map.plazaTop, wpd)
        buildSolids(sim, s)
        for (i in geo.lifts.indices) {
            if (sim.queueLen[i] > sim.queueCap(i) || sim.queueLen[i] > QUEUE_ARRAY) {
                fail("cola desbordada") { "${geo.lifts[i].slot.id}: ${sim.queueLen[i]} de ${sim.queueCap(i)}" }
            }
        }
        if (sim.activeDots > n) fail("pool desbordado") { "${sim.activeDots} puntos" }
        val zoomMove = if (prevWpd > 0f) abs(wpd - prevWpd) * MAX_ANCHOR_DP else 0f
        for (d in 0 until n) {
            val st = sim.state[d]
            val x = sim.x[d]
            val y = sim.y[d]
            val visible = st != SkierSim.FREE && sim.alpha[d] > 0f
            if (st == SkierSim.RIDE && sim.liftVisual[sim.liftOf[d]] >= SkierSim.VISUAL_CABIN) closedTime[d] += dt else closedTime[d] = 0f
            if (started && visible && prevState[d] != SkierSim.FREE && prevAlpha[d] > 0f) {
                val moved = dist(x, y, prevX[d], prevY[d])
                val limit = V_MAX * dt * 1.5f + zoomMove + dp(JUMP_TOL_DP)
                if (moved > limit) {
                    fail("salto") {
                        "punto $d ${name(prevState[d])}→${name(st)} (${where(sim, d)}) se mueve ${fmt(moved / wpd)} dp " +
                            "(máx. ${fmt(limit / wpd)}) de (${fmt(prevX[d])}, ${fmt(prevY[d])}) a (${fmt(x)}, ${fmt(y)})"
                    }
                }
                if (st == SkierSim.LEAVE && prevState[d] == SkierSim.LEAVE && moved > 1e-6f) {
                    fail("se mueve al desvanecerse") { "punto $d ${if (sim.angry[d]) "enfadado " else ""}se mueve ${fmt(moved / wpd)} dp" }
                }
            }
            if (visible) place(sim, s, d, st, x, y)
            prevState[d] = st
            prevX[d] = x
            prevY[d] = y
            prevAlpha[d] = if (st == SkierSim.FREE) 0f else sim.alpha[d]
        }
        prevWpd = wpd
        started = true
    }

    private fun where(sim: SkierSim, d: Int): String = when (sim.state[d]) {
        SkierSim.QUEUE, SkierSim.RIDE -> geo.lifts[sim.liftOf[d]].slot.id + " (aspecto ${sim.liftVisual[sim.liftOf[d]]})"
        SkierSim.SKI -> geo.slopes[sim.slopeOf[d]].slot.id
        else -> ""
    }

    /** Estaciones, casetas, edificios y zigzags tal y como se dibujan con el zoom de este paso. */
    private fun buildSolids(sim: SkierSim, s: GameState) {
        solids.clear()
        solidNames.clear()
        val nodeVisual = IntArray(geo.nodes.size) { -1 }
        for ((i, g) in geo.lifts.withIndex()) {
            mazes[i] = null
            val level = s.liftLevel(g.slot.id)
            if (level <= 0) continue
            val v = SkierSim.visualOf(Lifts.typeDef(station, Lifts.typeIndex(g.slot, level)))
            val topNode = geo.liftTopNode[i]
            nodeVisual[topNode] = max(nodeVisual[topNode], v)
            val bottomNode = geo.liftBottomNode[i]
            if (bottomNode >= 0) {
                nodeVisual[bottomNode] = max(nodeVisual[bottomNode], v)
                continue
            }
            mazes[i] = floatArrayOf(
                g.bx - dp(Layout.FENCE_HALF_DP), map.plazaTop + dp(Layout.FENCE_TOP_DP),
                g.bx + dp(Layout.FENCE_HALF_DP), map.plazaTop + dp(Layout.FENCE_BOTTOM_DP),
            )
            val r = FloatArray(4)
            when {
                Layout.hides(v) -> Layout.baseStationRect(g.bx, v, map.plazaTop, wpd, r)
                v == SkierSim.VISUAL_TBAR -> Layout.tbarBaseHut(g.bx, sim.hutSide[i], map.plazaTop, wpd, r)
                else -> continue
            }
            solids += r
            solidNames += "la estación de ${g.slot.id}"
        }
        for ((k, node) in geo.nodes.withIndex()) {
            val v = nodeVisual[k]
            val r = FloatArray(4)
            when {
                v < 0 -> continue
                Layout.hides(v) -> Layout.nodeStationRect(node.x, node.y, v, wpd, r)
                v == SkierSim.VISUAL_TBAR -> Layout.tbarTopHut(node.x, node.y, wpd, r)
                else -> continue
            }
            solids += r
            solidNames += "la estación ${node.id}"
        }
        stationCount = solids.size
        val row = Layout.rowY(map.plazaTop, wpd)
        solids += box(map.ticketOffice.x, row, Layout.TICKET_W_DP, Layout.TICKET_H_DP)
        solidNames += "la Taquilla"
        for (def in station.services) {
            if (s.serviceCount(def.id) <= 0) continue
            val p = map.serviceSpots[def.id] ?: continue
            solids += box(p.x, Layout.serviceY(p.y, map.plazaTop, wpd), Layout.BUILDING_W_DP, Layout.BUILDING_H_DP)
            solidNames += def.id
        }
    }

    private fun box(cx: Float, cy: Float, wDp: Float, hDp: Float) =
        floatArrayOf(cx - dp(wDp / 2f), cy - dp(hDp / 2f), cx + dp(wDp / 2f), cy + dp(hDp / 2f))

    private fun place(sim: SkierSim, s: GameState, d: Int, st: Int, x: Float, y: Float) {
        if (x < left - dp(EDGE_DP) || x > right + dp(EDGE_DP) || y < top - dp(EDGE_DP) || y > bottom) {
            fail("fuera de la vista") { "punto $d ${name(st)} en (${fmt(x)}, ${fmt(y)})" }
        }
        // Nadie visible dentro de un edificio o de una estación (en su borde se funde: 1 dp).
        for ((k, r) in solids.withIndex()) {
            // Quien se desvanece no se mueve: si su estación crece con una mejora, puede quedar dentro.
            if (st == SkierSim.LEAVE && k < stationCount) continue
            if (depthInside(x, y, r) > dp(INSIDE_TOL_DP)) {
                fail("dentro de un edificio") { "punto $d ${name(st)} dentro de ${solidNames[k]} (${fmt(depthInside(x, y, r) / wpd)} dp)" }
            }
        }
        when (st) {
            SkierSim.SKI -> ski(sim, s, d, x, y)
            SkierSim.RIDE -> ride(sim, d, x, y)
            SkierSim.QUEUE -> queue(sim, d, x, y)
            SkierSim.WALK -> walk(s, d, x, y)
        }
    }

    private fun ski(sim: SkierSim, s: GameState, d: Int, x: Float, y: Float) {
        val j = sim.slopeOf[d]
        val g = geo.slopes[j]
        val (off, k) = nearestOnSlope(j, x, y)
        val lenDp = g.length / wpd
        val sDp = k / SAMPLES.toFloat() * lenDp
        val half = Layout.slopeHalfWidthDp(s.slopeLevel(g.slot.id)) * Layout.slopeTaper(sDp, lenDp)
        if (off > dp(half + PLACE_TOL_DP)) {
            fail("fuera de pista") { "punto $d a ${fmt(off / wpd)} dp del eje de ${g.slot.id} (medio ancho ${fmt(half)} dp)" }
        }
        val nearEnd = dist(x, y, g.x(0f), g.y(0f)) < dp(END_DP) || dist(x, y, g.x(1f), g.y(1f)) < dp(END_DP)
        if (nearEnd && off > dp(FILE_DP)) {
            fail("sin fila al empezar o acabar") { "punto $d a ${fmt(off / wpd)} dp del eje junto a un extremo de ${g.slot.id}" }
        }
    }

    private fun ride(sim: SkierSim, d: Int, x: Float, y: Float) {
        val i = sim.liftOf[d]
        val g = geo.lifts[i]
        val visual = sim.liftVisual[i]
        if (visual >= SkierSim.VISUAL_CABIN) {
            if (closedTime[d] > SkierSim.HIDE_SECONDS + CLOSED_TOL_S) {
                fail("pasajero sobre cabina cerrada") { "punto $d en ${g.slot.id} tras ${fmt(closedTime[d])} s" }
            }
            return
        }
        val by = sim.cableBottomY(i, wpd)
        val off = segDist(x, y, g.bx, by, g.tx, g.ty)
        if (off > dp(SEAT_MAX_DP)) fail("fuera del remonte") { "punto $d a ${fmt(off / wpd)} dp de ${g.slot.id}" }
        if (visual == SkierSim.VISUAL_CONVEYOR) return
        // En su silla o percha: alguna pasa a la distancia de un asiento.
        var best = Float.MAX_VALUE
        for (k in 0 until sim.chairCount[i]) {
            val t = sim.chairT(i, k)
            best = min(best, dist(x, y, g.bx + (g.tx - g.bx) * t, by + (g.ty - by) * t))
        }
        if (best > dp(SEAT_MAX_DP)) fail("sin silla") { "punto $d a ${fmt(best / wpd)} dp de la silla más cercana de ${g.slot.id}" }
    }

    /** En el recorrido de la cola de su remonte: el zigzag y el paseo en el pueblo, la fila en la montaña. */
    private fun queue(sim: SkierSim, d: Int, x: Float, y: Float) {
        val i = sim.liftOf[d]
        val g = geo.lifts[i]
        val dir = g.slot.queueDir
        val off = if (geo.liftBottomNode[i] < 0) {
            var best = Float.MAX_VALUE
            for (k in 0 until BASE_PATH.size / 2 - 1) {
                best = min(
                    best,
                    segDist(
                        x, y,
                        g.bx + dir * dp(BASE_PATH[2 * k]), map.plazaTop + dp(BASE_PATH[2 * k + 1]),
                        g.bx + dir * dp(BASE_PATH[2 * k + 2]), map.plazaTop + dp(BASE_PATH[2 * k + 3]),
                    ),
                )
            }
            best
        } else {
            val node = geo.nodes[geo.liftBottomNode[i]]
            val v = sim.stationVisual(i)
            val hw = Layout.stationHalfW(v)
            val ly = node.y + dp(Layout.nodeLineDp(v))
            segDist(x, y, node.x + dir * dp(hw - 1f), ly, node.x + dir * dp(hw + NODE_LINE_DP), ly)
        }
        if (off > dp(PLACE_TOL_DP)) fail("cola fuera de su sitio") { "punto $d a ${fmt(off / wpd)} dp del recorrido de la cola de ${g.slot.id}" }
        for ((k, m) in mazes.withIndex()) {
            if (k != i && m != null && x > m[0] && x < m[2] && y > m[1] && y < m[3]) {
                fail("en el zigzag de otro") { "punto $d de la cola de ${g.slot.id} en el de ${geo.lifts[k].slot.id}" }
            }
        }
    }

    /** Por la plaza solo se anda por sus caminos, y nunca cruzando un zigzag. */
    private fun walk(s: GameState, d: Int, x: Float, y: Float) {
        val tol = dp(PLACE_TOL_DP)
        var onPath = abs(y - walkY) <= tol
        val ticket = map.ticketOffice
        val door = Layout.ticketDoorY(map.plazaTop, wpd)
        if (!onPath) onPath = abs(x - ticket.x) <= dp(SkierSim.DOOR_DP) + tol && y >= walkY - tol && y <= door + tol
        if (!onPath) {
            for (g in geo.slopes) {
                if (g.slot.toNode != MountainMap.BASE || s.slopeLevel(g.slot.id) <= 0) continue
                if (abs(x - g.x(1f)) <= tol && y >= g.y(1f) - tol && y <= walkY + tol) {
                    onPath = true
                    break
                }
            }
        }
        if (!onPath) {
            fail("andando fuera de los caminos") {
                val where = if (y < map.plazaTop) "por la montaña" else "por la plaza"
                "punto $d $where en (${fmt(x)}, ${fmt(y)}), a ${fmt((y - walkY) / wpd)} dp del paseo"
            }
        }
        for ((k, m) in mazes.withIndex()) {
            if (m != null && x > m[0] && x < m[2] && y > m[1] && y < m[3]) {
                fail("cruza un zigzag") { "punto $d andando por el de ${geo.lifts[k].slot.id}" }
            }
        }
    }

    /** Cuánto está (x, y) dentro del rectángulo [r]: positivo dentro, negativo o 0 fuera. */
    private fun depthInside(x: Float, y: Float, r: FloatArray): Float =
        min(min(x - r[0], r[2] - x), min(y - r[1], r[3] - y))

    /** Distancia al eje de la pista [j] y la muestra más cercana. */
    private fun nearestOnSlope(j: Int, x: Float, y: Float): Pair<Float, Int> {
        val a = slopePts[j]
        var best = Float.MAX_VALUE
        var bestK = 0
        for (k in 0 until SAMPLES) {
            val dd = segDist(x, y, a[2 * k], a[2 * k + 1], a[2 * k + 2], a[2 * k + 3])
            if (dd < best) {
                best = dd
                bestK = k
            }
        }
        return best to bestK
    }

    /** Lo que ha fallado (regla → veces) y un ejemplo de cada regla. */
    fun report(): String = if (counts.isEmpty()) "sin fallos en $steps pasos" else
        counts.entries.joinToString("\n", prefix = "en $steps pasos:\n") { "  ${it.key}: ${it.value}" } +
            examples.joinToString("\n", prefix = "\n") { "  $it" }

    val failures: Map<String, Int> get() = counts

    companion object {
        /** Velocidad más alta de la simulación (andar, unidades de mapa por segundo), con margen aparte. */
        const val V_MAX = 0.09f
        const val JUMP_TOL_DP = 0.75f
        /** Lo más lejos que va algo anclado en dp de su punto del mapa (el final de una cola en el paseo). */
        const val MAX_ANCHOR_DP = 60f
        /** Hasta dónde sigue por el paseo la cola de un remonte del pueblo (dp desde su eje), con margen. */
        const val WALKWAY_END_DP = 120f
        const val PLACE_TOL_DP = 0.6f
        /** Cuánto puede meterse en una estación un punto que aún se ve (el borde del fundido). */
        const val INSIDE_TOL_DP = 1.05f
        /** Junto a los extremos de una pista los puntos van en fila: a menos de [FILE_DP] del eje. */
        const val END_DP = 3.5f
        const val FILE_DP = 0.5f
        /** Lo más lejos que va un pasajero de su silla (el extremo de una de 6), con margen. */
        const val SEAT_MAX_DP = 8.6f
        /** Margen para que un pasajero se funda en una cabina cerrada. */
        const val CLOSED_TOL_S = 0.05f
        /** Largo de la fila de una cola en la montaña (dp desde la puerta). */
        const val NODE_LINE_DP = 3f + Layout.SLOT_DP * Layout.NODE_SLOTS
        const val EDGE_DP = 4f
        private const val QUEUE_ARRAY = 32
        private const val SAMPLES = 96
        private const val MAX_EXAMPLES = 20

        /**
         * Recorrido de la cola en el pueblo (dp desde la puerta, x hacia el lado de la cola): un poco
         * dentro de la estación, la puerta, los tres carriles del zigzag y el paseo hasta su final.
         */
        private val BASE_PATH: FloatArray = run {
            val lane = Layout.LANE_Y_DP
            val half = Layout.LANE_HALF_DP
            floatArrayOf(
                0f, -1f, 0f, 0f, 0f, lane[0], half, lane[0], half, lane[1], -half, lane[1],
                -half, lane[2], half, lane[2], half, Layout.WALK_DP, WALKWAY_END_DP, Layout.WALK_DP,
            )
        }

        fun name(st: Int) = when (st) {
            SkierSim.FREE -> "libre"
            SkierSim.WALK -> "andando"
            SkierSim.QUEUE -> "en cola"
            SkierSim.RIDE -> "en remonte"
            SkierSim.SKI -> "esquiando"
            SkierSim.LEAVE -> "yéndose"
            else -> "estado $st"
        }

        private fun fmt(v: Float) = "%.3f".format(v)

        fun dist(x0: Float, y0: Float, x1: Float, y1: Float): Float {
            val dx = x1 - x0
            val dy = y1 - y0
            return sqrt(dx * dx + dy * dy)
        }

        fun segDist(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
            val vx = bx - ax
            val vy = by - ay
            val len2 = vx * vx + vy * vy
            if (len2 < 1e-12f) return dist(px, py, ax, ay)
            val t = max(0f, min(1f, ((px - ax) * vx + (py - ay) * vy) / len2))
            return dist(px, py, ax + vx * t, ay + vy * t)
        }
    }
}
