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
 * que cuelga del cable y sus torres), de las estaciones (con la insignia «+k» a un lado) y de los
 * edificios de la montaña.
 *
 * Todo se mide con lo más grande que puede llegar a haber: la pista más ancha, el tipo de remonte
 * más grande que puede tener cada uno, la estación de ese tipo. Y se mira en cada encuadre (todas
 * las zonas, en las dos pantallas de los tests): lo que mide en dp ocupa más mapa cuanto más lejos
 * está la cámara.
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

    /**
     * Alrededor del cable de cada remonte (dp), una caja por cada tipo que puede tener: medio ancho,
     * por encima y por debajo (la silla de 6 es ancha; la cabina del teleférico cuelga más).
     */
    private val liftReach: List<List<FloatArray>> = geo.lifts.indices.map { i ->
        val seats = (geo.lifts[i].slot.minType..st.maxLiftType).maxOf { st.liftTypes[it].seats }
        visuals(i).map { v ->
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

    /** La estación más grande que puede haber en cada nodo: medio ancho, por encima y por debajo (dp). */
    private val nodeReach = Array(geo.nodes.size) { n ->
        val half = MountainRenderer.STATION_DP / 2f
        val r = floatArrayOf(half, half, half)
        for (i in geo.lifts.indices) {
            if (geo.liftTopNode[i] != n && geo.liftBottomNode[i] != n) continue
            for (v in visuals(i)) {
                r[0] = max(r[0], Layout.stationHalfW(v))
                r[1] = max(r[1], Layout.stationH(v) / 2f)
                r[2] = max(r[2], Layout.stationH(v) / 2f)
                // La caseta del telesquí va encima del nodo de arriba.
                if (v == SkierSim.VISUAL_TBAR && geo.liftTopNode[i] == n) {
                    r[0] = max(r[0], Layout.HUT_W_DP / 2f)
                    r[1] = max(r[1], Layout.HUT_GAP_DP + Layout.HUT_H_DP)
                }
            }
        }
        r
    }

    /** La estación más grande que puede haber en el pueblo para cada remonte: medio ancho y alto (dp). */
    private val baseReach = Array(geo.lifts.size) { i ->
        val r = FloatArray(2)
        for (v in visuals(i)) {
            val (half, up) = when (v) {
                SkierSim.VISUAL_CONVEYOR -> MountainRenderer.ARCH_HALF_DP + 1f to MountainRenderer.ARCH_H_DP + 1.5f
                SkierSim.VISUAL_TBAR -> Layout.HUT_GAP_DP + Layout.HUT_W_DP to Layout.HUT_H_DP
                else -> Layout.stationHalfW(v) to Layout.stationH(v)
            }
            r[0] = max(r[0], half)
            r[1] = max(r[1], up)
        }
        r
    }

    /**
     * La insignia «+k» sale cuando un remonte ya tiene el mejor tipo de la estación, al lado de su
     * estación de arriba: a la derecha o (si no cabe en la pantalla) a la izquierda. Su hueco, en dp
     * desde el nodo: de dónde a dónde en horizontal (a cada lado) y en vertical.
     */
    private val badgeStation = SkierSim.visualOf(st.liftTypes[st.maxLiftType])
    private val badgeNear = max(Layout.stationHalfW(badgeStation), MountainRenderer.STATION_DP / 2f) + MountainRenderer.BADGE_GAP_DP
    private val badgeFar = badgeNear + BADGE_W_DP
    private val badgeTop = -max(Layout.stationH(badgeStation), MountainRenderer.STATION_DP) / 2f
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
     * pista, un remonte, una estación o su insignia, o un edificio de la montaña (menos
     * [skipService]); null si nada.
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
            val n = ceil(g.length / wpd).toInt()
            for (reach in liftReach[k]) {
                val half = (reach[0] + gapDp) * wpd
                val up = (reach[1] + gapDp) * wpd
                val down = (reach[2] + gapDp) * wpd
                for (i in 0..n) {
                    val px = g.x(i / n.toFloat())
                    val py = g.y(i / n.toFloat())
                    if (overlap(l, t, r, b, px - half, py - up, px + half, py + down)) return "bajo el remonte ${g.slot.id}"
                }
            }
            if (geo.liftBottomNode[k] < 0) {
                val bh = (baseReach[k][0] + gapDp) * wpd
                val top = map.plazaTop - (baseReach[k][1] + gapDp) * wpd
                if (overlap(l, t, r, b, g.bx - bh, top, g.bx + bh, map.plazaTop)) return "en la estación de ${g.slot.id}"
            }
        }
        val near = (badgeNear - gapDp) * wpd
        val far = (badgeFar + gapDp) * wpd
        val top = (badgeTop - gapDp) * wpd
        val bottom = (badgeBottom + gapDp) * wpd
        for (n in geo.nodes.indices) {
            val node = geo.nodes[n]
            val rr = nodeReach[n]
            val station = overlap(
                l, t, r, b,
                node.x - (rr[0] + gapDp) * wpd, node.y - (rr[1] + gapDp) * wpd,
                node.x + (rr[0] + gapDp) * wpd, node.y + (rr[2] + gapDp) * wpd,
            )
            if (station) return "en la estación ${node.id}"
            val right = overlap(l, t, r, b, node.x + near, node.y + top, node.x + far, node.y + bottom)
            val left = overlap(l, t, r, b, node.x - far, node.y + top, node.x - near, node.y + bottom)
            if (right || left) return "en la insignia «+k» de la estación ${node.id}"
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

        /** Distancia del punto (px, py) al rectángulo (l, t, r, b). */
        fun boxDist(px: Float, py: Float, l: Float, t: Float, r: Float, b: Float): Float =
            hypot(max(max(l - px, px - r), 0f), max(max(t - py, py - b), 0f))

        fun overlap(l: Float, t: Float, r: Float, b: Float, l2: Float, t2: Float, r2: Float, b2: Float): Boolean =
            l < r2 && l2 < r && t < b2 && t2 < b
    }
}
