package com.skiapp.render

import com.skiapp.data.Difficulty
import com.skiapp.data.Fill
import com.skiapp.data.StationDef
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max

/**
 * Dónde puede ir un pino (o un edificio) de una estación sin pisar nada, con cualquier zoom: un
 * pino, dentro de la montaña (no en el glaciar ni en el lago) y por encima de la plaza; y los dos,
 * fuera de las pistas (con su borde, su señal y los saltos del snowpark), de los remontes (con lo
 * que cuelga del cable, sus torres y el pie del cable en la plaza), de los cuadrados de los nodos
 * (con la insignia «+k» a un lado), de la fila de las colas de la montaña y de los edificios de la
 * montaña.
 *
 * Todo se mide con lo más grande que puede llegar a haber: la pista más ancha y cada tipo de
 * remonte que puede tener cada uno. Y se mira en cada encuadre (todas las zonas, en las dos
 * pantallas de los tests): lo que mide en dp ocupa más mapa cuanto más lejos está la cámara.
 */
internal class PineRules(private val st: StationDef) {
    private val map = st.map
    private val geo = Geo.of(map)

    /** Unidades de mapa por dp de cada encuadre, de más lejos a más cerca (así se descarta antes). */
    val wpds: List<Float> = (1..st.lastZone).flatMap { zone ->
        SCREENS.map { (w, h) -> 1f / Camera(map, zone).apply { fit(w, h) }.scale }
    }.sortedDescending()

    private val water = map.onMountain.filter { it.fill == Fill.ICE || it.fill == Fill.LAKE }

    /** A cada lado del eje de cada pista (dp): la cinta más ancha con su borde; en el snowpark, los saltos. */
    private val slopeReach = FloatArray(geo.slopes.size) { j ->
        if (geo.slopes[j].slot.difficulty == Difficulty.PARK) PARK_REACH_DP else SLOPE_REACH_DP
    }

    /** Los aspectos que puede tener cada remonte. */
    private val liftVisuals: List<List<Int>> = geo.lifts.indices.map { visuals(it).toList() }

    /**
     * Alrededor del cable de cada remonte (dp), una caja por cada tipo que puede tener: medio ancho,
     * por encima y por debajo (la silla de 6 es ancha; la cabina del teleférico cuelga más).
     */
    private val liftReach: List<List<FloatArray>> = geo.lifts.indices.map { i ->
        val seats = (geo.lifts[i].slot.minType..st.maxLiftType).maxOf { st.liftTypes[it].seats }
        liftVisuals[i].map { v ->
            when (v) {
                SkierSim.VISUAL_CONVEYOR -> floatArrayOf(2.5f, 2.5f, 2.5f)
                SkierSim.VISUAL_TBAR -> floatArrayOf(
                    MountainRenderer.TOWER_ARM_DP, 1f, max(SkierSim.TBAR_HANG_DP + 0.7f, MountainRenderer.TBAR_TOWER_DP),
                )
                SkierSim.VISUAL_CHAIR -> floatArrayOf(
                    minOf(seats, 6) * SkierSim.CHAIR_SEAT_DP / 2f + 1.7f, 2f,
                    max(SkierSim.CHAIR_HANG_DP + 0.9f, MountainRenderer.CHAIR_TOWER_DP),
                )
                SkierSim.VISUAL_CABIN -> floatArrayOf(
                    SkierSim.CABIN_W_DP / 2f + 0.55f, 1.1f,
                    max(SkierSim.CABIN_HANG_DP + SkierSim.CABIN_H_DP + 0.55f, MountainRenderer.CABIN_TOWER_DP),
                )
                else -> floatArrayOf(
                    SkierSim.TRAM_W_DP / 2f + 0.55f, 2.1f,
                    max(SkierSim.TRAM_HANG_DP + SkierSim.TRAM_H_DP + 0.55f, MountainRenderer.CABIN_TOWER_DP),
                )
            }
        }
    }

    /**
     * El pie de cada remonte del pueblo con su cuadrado (dp): medio ancho y alto sobre la plaza, el
     * del tipo que lo sube más. Por ahí suben los de la cola a esperar.
     */
    private val footReach = Array(geo.lifts.size) { i ->
        STATION_HALF to liftVisuals[i].maxOf { Layout.footDp(it) } + STATION_HALF
    }

    /**
     * La insignia «+k» sale cuando un remonte ya tiene el mejor tipo de la estación, al lado de su
     * punta de arriba: a la derecha o (si no cabe en la pantalla) a la izquierda. Su hueco, en dp
     * desde el nodo: de dónde a dónde en horizontal (a cada lado) y en vertical.
     */
    private val badgeNear = MountainRenderer.BADGE_SIDE_DP + MountainRenderer.BADGE_GAP_DP
    private val badgeFar = badgeNear + BADGE_W_DP
    private val badgeTop = -MountainRenderer.BADGE_UP_DP
    private val badgeBottom = badgeTop + BADGE_H_DP

    /** Los aspectos que puede tener el remonte [i], de su tipo mínimo al máximo de su estación. */
    private fun visuals(i: Int): Set<Int> =
        (geo.lifts[i].slot.minType..st.maxLiftType).map { SkierSim.visualOf(st.liftTypes[it]) }.toSet()

    /** Qué pisaría un pino con el pie en (x, y) y de tamaño [scale], o null si no pisa nada. */
    fun problem(x: Float, y: Float, scale: Float): String? {
        for (wpd in wpds) return problemAt(x, y, scale, wpd) ?: continue
        return null
    }

    private fun problemAt(x: Float, y: Float, scale: Float, wpd: Float): String? {
        val hw = Layout.PINE_W_DP / 2f * scale * wpd
        val l = x - hw
        val r = x + hw
        val t = y - Layout.PINE_H_DP * scale * wpd
        val b = y
        if (b + PLAZA_GAP_DP * wpd > map.plazaTop) return "en la plaza"
        if (!Geo.inPolygon(map.mountain, l, b) || !Geo.inPolygon(map.mountain, r, b) || !Geo.inPolygon(map.mountain, x, t)) {
            return "fuera de la montaña"
        }
        val m = WATER_GAP_DP * wpd
        for (s in water) {
            val hit = Geo.inPolygon(s.points, l - m, b + m) || Geo.inPolygon(s.points, r + m, b + m) ||
                Geo.inPolygon(s.points, l - m, t - m) || Geo.inPolygon(s.points, r + m, t - m) ||
                Geo.inPolygon(s.points, x, (t + b) / 2f)
            if (hit) return "en el glaciar o el lago"
        }
        return obstacle(l, t, r, b, wpd, skipService = null, gapDp = PINE_GAP_DP)
    }

    /**
     * Qué pisa el rectángulo (l, t, r, b) (unidades de mapa) con este zoom y [gapDp] de margen: una
     * pista, un remonte o su pie, el cuadrado de un nodo o su insignia, la fila de una cola de la
     * montaña o un edificio de la montaña (menos [skipService]); null si nada.
     */
    fun obstacle(l: Float, t: Float, r: Float, b: Float, wpd: Float, skipService: String?, gapDp: Float): String? {
        for (j in geo.slopes.indices) {
            val g = geo.slopes[j]
            val reach = (slopeReach[j] + gapDp) * wpd
            val n = ceil(g.length / wpd).toInt()
            for (i in 0..n) {
                val s = i / n.toFloat()
                if (boxDist(g.x(s), g.y(s), l, t, r, b) < reach) return "sobre la pista ${g.slot.id}"
            }
        }
        for (k in geo.lifts.indices) {
            val g = geo.lifts[k]
            val base = geo.liftBottomNode[k] < 0
            val n = ceil(g.length / wpd).toInt()
            for ((vi, reach) in liftReach[k].withIndex()) {
                val half = (reach[0] + gapDp) * wpd
                val up = (reach[1] + gapDp) * wpd
                val down = (reach[2] + gapDp) * wpd
                // El cable como se dibuja: en el pueblo arranca en su pie, más alto según el tipo.
                val by = if (base) Layout.cableBottomY(liftVisuals[k][vi], map.plazaTop, wpd) else g.by
                for (i in 0..n) {
                    val f = i / n.toFloat()
                    val px = g.bx + (g.tx - g.bx) * f
                    val py = by + (g.ty - by) * f
                    if (overlap(l, t, r, b, px - half, py - up, px + half, py + down)) return "bajo el remonte ${g.slot.id}"
                }
            }
            if (base) {
                val bh = (footReach[k].first + gapDp) * wpd
                val top = map.plazaTop - (footReach[k].second + gapDp) * wpd
                if (overlap(l, t, r, b, g.bx - bh, top, g.bx + bh, map.plazaTop)) return "en el pie de ${g.slot.id}"
            } else {
                // La fila de su cola, que sale del nodo.
                val node = geo.nodes[geo.liftBottomNode[k]]
                val end = node.x + g.slot.queueDir * NODE_LINE_DP * wpd
                val dot = (MountainRenderer.DOT_RADIUS_DP + gapDp) * wpd
                val hit = overlap(l, t, r, b, minOf(node.x, end) - dot, node.y - dot, maxOf(node.x, end) + dot, node.y + dot)
                if (hit) return "en la cola de ${g.slot.id}"
            }
        }
        val near = (badgeNear - gapDp) * wpd
        val far = (badgeFar + gapDp) * wpd
        val top = (badgeTop - gapDp) * wpd
        val bottom = (badgeBottom + gapDp) * wpd
        val sq = (STATION_HALF + gapDp) * wpd
        for (n in geo.nodes.indices) {
            val node = geo.nodes[n]
            if (overlap(l, t, r, b, node.x - sq, node.y - sq, node.x + sq, node.y + sq)) return "en el cuadrado de ${node.id}"
            val right = overlap(l, t, r, b, node.x + near, node.y + top, node.x + far, node.y + bottom)
            val left = overlap(l, t, r, b, node.x - far, node.y + top, node.x - near, node.y + bottom)
            if (right || left) return "en la insignia «+k» de ${node.id}"
        }
        for ((id, p) in map.serviceSpots) {
            if (p.y >= map.plazaTop || id == skipService) continue
            val hw = (Layout.BUILDING_W_DP / 2f + gapDp) * wpd
            val hh = (Layout.BUILDING_H_DP / 2f + gapDp) * wpd
            if (overlap(l, t, r, b, p.x - hw, p.y - hh, p.x + hw, p.y + hh)) return "en el edificio $id"
        }
        return null
    }

    companion object {
        /** Pantallas de móvil en vertical (dp): la más estrecha y una grande. */
        val SCREENS = listOf(360f to 640f, 411f to 860f)

        /** Margen de un pino con lo demás (dp), para que respire; el de los edificios, justo. */
        const val PINE_GAP_DP = 3f
        const val BUILDING_GAP_DP = 1f
        /** Por encima de la plaza (dp). */
        const val PLAZA_GAP_DP = 2f
        /** Del glaciar y del lago (dp). */
        const val WATER_GAP_DP = 1.5f
        /** A cada lado del eje (dp): la cinta más ancha (5,5) con su borde; en el snowpark, los saltos (8,8). */
        const val SLOPE_REACH_DP = 6.5f
        const val PARK_REACH_DP = 8.8f
        /** La insignia «+k» más ancha («+99») y su alto (dp). */
        const val BADGE_W_DP = 20f
        const val BADGE_H_DP = 11f
        /** Medio lado del cuadrado de cada punta de un remonte (dp). */
        const val STATION_HALF = MountainRenderer.STATION_DP / 2f
        /** Largo de la fila de una cola en la montaña, desde el nodo (dp). */
        const val NODE_LINE_DP = DotRules.NODE_LINE_DP

        /** Distancia del punto (px, py) al rectángulo (l, t, r, b). */
        fun boxDist(px: Float, py: Float, l: Float, t: Float, r: Float, b: Float): Float =
            hypot(max(max(l - px, px - r), 0f), max(max(t - py, py - b), 0f))

        fun overlap(l: Float, t: Float, r: Float, b: Float, l2: Float, t2: Float, r2: Float, b2: Float): Boolean =
            l < r2 && l2 < r && t < b2 && t2 < b
    }
}
