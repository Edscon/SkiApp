package com.skiapp.render

import com.skiapp.data.MountainMap
import com.skiapp.data.StationDef
import com.skiapp.engine.GameState
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Las reglas de «Esquiadores sin bugs», comprobadas en cada paso de la simulación:
 *
 * - **Sin saltos**: entre dos pasos, ningún punto visible se mueve más de lo que permite la velocidad
 *   más alta de la simulación (con margen). Solo aparecer y desaparecer, con su fundido, no cuentan.
 * - **Siempre en un sitio con sentido**: bajando dentro de su pista, en su silla, en la cola de su
 *   remonte o andando por la plaza; nunca por la montaña, dentro de un edificio ni fuera de la vista.
 *   Los pasajeros de las cabinas cerradas no se pintan.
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
    private var started = false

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
    private var bottom = 0f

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
        bottom = cam.wy(h)
        for (i in geo.lifts.indices) {
            if (sim.queueLen[i] > SkierSim.QUEUE_MAX) fail("cola desbordada") { "${geo.lifts[i].slot.id}: ${sim.queueLen[i]}" }
        }
        for (d in 0 until n) {
            val st = sim.state[d]
            val x = sim.x[d]
            val y = sim.y[d]
            val visible = st != SkierSim.FREE && sim.alpha[d] > 0f
            if (started && visible && prevState[d] != SkierSim.FREE && prevAlpha[d] > 0f) {
                val moved = dist(x, y, prevX[d], prevY[d])
                val limit = V_MAX * dt * 1.5f + dp(JUMP_TOL_DP)
                if (moved > limit) {
                    fail("salto") { "punto $d ${name(prevState[d])}→${name(st)} se mueve ${fmt(moved / wpd)} dp (máx. ${fmt(limit / wpd)})" }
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
        started = true
    }

    private fun place(sim: SkierSim, s: GameState, d: Int, st: Int, x: Float, y: Float) {
        if (x < left - dp(EDGE_DP) || x > right + dp(EDGE_DP) || y > bottom) {
            fail("fuera de la vista") { "punto $d ${name(st)} en (${fmt(x)}, ${fmt(y)})" }
        }
        when (st) {
            SkierSim.SKI -> {
                val j = sim.slopeOf[d]
                val off = distToSlope(j, x, y)
                val half = SkierSim.slopeHalfWidthDp(s.slopeLevel(geo.slopes[j].slot.id))
                if (off > dp(half + PLACE_TOL_DP)) {
                    fail("fuera de pista") { "punto $d a ${fmt(off / wpd)} dp del eje de ${geo.slopes[j].slot.id} (medio ancho ${fmt(half)} dp)" }
                }
                val g = geo.slopes[j]
                val nearEnd = dist(x, y, g.x(0f), g.y(0f)) < dp(END_DP) || dist(x, y, g.x(1f), g.y(1f)) < dp(END_DP)
                if (nearEnd && off > dp(FILE_DP)) {
                    fail("sin fila al empezar o acabar") { "punto $d a ${fmt(off / wpd)} dp del eje junto a un extremo de ${g.slot.id}" }
                }
            }
            SkierSim.RIDE -> {
                val i = sim.liftOf[d]
                val visual = sim.liftVisual[i]
                if (visual == SkierSim.VISUAL_CABIN || visual == SkierSim.VISUAL_TRAM) {
                    fail("pasajero sobre cabina cerrada") { "punto $d en ${geo.lifts[i].slot.id}" }
                } else {
                    val g = geo.lifts[i]
                    val off = segDist(x, y, g.bx, g.by, g.tx, g.ty)
                    if (off > dp(RIDE_DP)) fail("fuera del remonte") { "punto $d a ${fmt(off / wpd)} dp de ${g.slot.id}" }
                }
            }
            SkierSim.QUEUE -> {
                val g = geo.lifts[sim.liftOf[d]]
                val off = dist(x, y, g.bx, g.by)
                if (off > dp(QUEUE_DP)) fail("cola fuera de su sitio") { "punto $d a ${fmt(off / wpd)} dp de la estación de ${g.slot.id}" }
                building(s, d, st, x, y)
            }
            SkierSim.WALK -> {
                if (y < map.plazaTop - dp(PLAZA_TOL_DP) && nearestStationDp(x, y) > STATION_DP) {
                    fail("andando por la montaña") { "punto $d en (${fmt(x)}, ${fmt(y)}), a ${fmt(nearestStationDp(x, y))} dp de la estación más cercana" }
                }
                building(s, d, st, x, y)
            }
        }
    }

    /** Nadie anda ni hace cola dentro de un edificio de la plaza. */
    private fun building(s: GameState, d: Int, st: Int, x: Float, y: Float) {
        val t = map.ticketOffice
        if (inside(x, y, t.x, t.y, TICKET_W_DP, TICKET_H_DP)) fail("dentro de un edificio") { "punto $d ${name(st)} en la Taquilla" }
        for (def in station.services) {
            if (s.serviceCount(def.id) <= 0) continue
            val p = map.serviceSpots[def.id] ?: continue
            if (inside(x, y, p.x, p.y, BUILDING_W_DP, BUILDING_H_DP)) fail("dentro de un edificio") { "punto $d ${name(st)} en ${def.id}" }
        }
    }

    private fun inside(x: Float, y: Float, cx: Float, cy: Float, wDp: Float, hDp: Float): Boolean =
        x > cx - dp(wDp / 2f) && x < cx + dp(wDp / 2f) && y > cy - dp(hDp / 2f) && y < cy + dp(hDp / 2f)

    private fun nearestStationDp(x: Float, y: Float): Float {
        var best = Float.MAX_VALUE
        for (g in geo.lifts) best = min(best, min(dist(x, y, g.bx, g.by), dist(x, y, g.tx, g.ty)))
        return best / wpd
    }

    private fun distToSlope(j: Int, x: Float, y: Float): Float {
        val a = slopePts[j]
        var best = Float.MAX_VALUE
        for (k in 0 until SAMPLES) {
            best = min(best, segDist(x, y, a[2 * k], a[2 * k + 1], a[2 * k + 2], a[2 * k + 3]))
        }
        return best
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
        const val PLACE_TOL_DP = 0.6f
        /** Junto a los extremos de una pista los puntos van en fila: a menos de [FILE_DP] del eje. */
        const val END_DP = 8f
        const val FILE_DP = 1.2f
        const val RIDE_DP = 10f
        const val QUEUE_DP = 45f
        const val STATION_DP = 25f
        const val PLAZA_TOL_DP = 1f
        const val EDGE_DP = 4f
        // Edificios tal y como se dibujan hoy (dp).
        const val BUILDING_W_DP = 18f
        const val BUILDING_H_DP = 14f
        const val TICKET_W_DP = 26f
        const val TICKET_H_DP = 20f
        private const val SAMPLES = 96
        private const val MAX_EXAMPLES = 20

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
