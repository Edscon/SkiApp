package com.skiapp.render

import com.skiapp.data.Stations
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Cómo se ven la base y sus detalles, en cualquier estación y con cualquier zoom: los pinos nunca
 * pisan pistas, remontes, estaciones, edificios ni la plaza; los caminos que bajan del final de las
 * pistas no cruzan colas ni estaciones; las casitas del pueblo caben en su fila sin tocarse; y los
 * edificios de la montaña quedan lejos de pistas, remontes y estaciones.
 */
class BaseLookTest {

    @Test
    fun `los pinos no pisan pistas, remontes, estaciones, edificios ni la plaza`() {
        val fails = ArrayList<String>()
        for (st in Stations.all) {
            val rules = PineRules(st)
            for ((k, p) in st.map.pines.withIndex()) {
                val why = rules.problem(p.x, p.y, Layout.pineScale(k))
                if (why != null) fails += "${st.id}: el pino $k (${p.x}, ${p.y}) está $why"
            }
        }
        assertTrue(fails.joinToString("\n"), fails.isEmpty())
    }

    @Test
    fun `los caminos de la plaza no cruzan colas ni estaciones`() {
        // Del final de cada pista que acaba en el pueblo se baja en vertical al paseo. Ese camino no
        // pasa por el zigzag ni por la estación de ningún remonte del pueblo, sea del tipo que sea.
        val fails = ArrayList<String>()
        for (st in Stations.all) {
            val map = st.map
            val geo = Geo.of(map)
            val rules = PineRules(st)
            for (wpd in rules.wpds) {
                val path = MountainRenderer.PATH_DP / 2f * wpd
                val keep = maxOf(Layout.FENCE_HALF_DP, Layout.stationHalfW(SkierSim.VISUAL_TRAM), Layout.HUT_GAP_DP + Layout.HUT_W_DP) * wpd
                for (j in geo.slopes.indices) {
                    if (geo.slopeToNode[j] >= 0) continue
                    val x = geo.slopes[j].x(1f)
                    for (i in geo.lifts.indices) {
                        if (geo.liftBottomNode[i] >= 0) continue
                        val lift = geo.lifts[i]
                        if (abs(x - lift.bx) < keep + path) {
                            fails += "${st.id}: el camino de ${geo.slopes[j].slot.id} pasa por la cola de ${lift.slot.id}"
                        }
                    }
                }
            }
        }
        assertTrue(fails.distinct().joinToString("\n"), fails.isEmpty())
    }

    @Test
    fun `las casitas del pueblo caben en su fila sin tocarse`() {
        val fails = ArrayList<String>()
        for (st in Stations.all) {
            val map = st.map
            for (wpd in PineRules(st).wpds) {
                val boxes = ArrayList<Pair<String, FloatArray>>()
                boxes += "la Taquilla" to box(map.ticketOffice.x, Layout.rowY(map.plazaTop, wpd), Layout.TICKET_W_DP, Layout.TICKET_H_DP, wpd)
                for ((id, p) in map.serviceSpots) {
                    if (p.y < map.plazaTop) continue
                    boxes += id to box(p.x, Layout.rowY(map.plazaTop, wpd), Layout.BUILDING_W_DP, Layout.BUILDING_H_DP, wpd)
                }
                // Debajo de quien anda por el paseo y dentro de la plaza.
                val walkDots = Layout.walkY(map.plazaTop, wpd) + MountainRenderer.DOT_RADIUS_DP * wpd
                val bottom = map.plazaTop + Layout.PLAZA_DP * wpd
                for ((id, r) in boxes) {
                    if (r[1] < walkDots) fails += "${st.id}: $id toca a los que andan por el paseo"
                    if (r[3] > bottom) fails += "${st.id}: $id se sale de la plaza por abajo"
                }
                for (a in boxes.indices) for (b in a + 1 until boxes.size) {
                    val (ia, ra) = boxes[a]
                    val (ib, rb) = boxes[b]
                    val gap = HOUSE_GAP_DP * wpd
                    if (PineRules.overlap(ra[0] - gap, ra[1], ra[2] + gap, ra[3], rb[0], rb[1], rb[2], rb[3])) {
                        fails += "${st.id}: $ia y $ib se tocan"
                    }
                }
            }
        }
        assertTrue(fails.distinct().joinToString("\n"), fails.isEmpty())
    }

    @Test
    fun `los edificios de la montana quedan lejos de pistas, remontes y estaciones`() {
        val fails = ArrayList<String>()
        for (st in Stations.all) {
            val map = st.map
            val rules = PineRules(st)
            for (wpd in rules.wpds) for ((id, p) in map.serviceSpots) {
                if (p.y >= map.plazaTop) continue
                val r = box(p.x, p.y, Layout.BUILDING_W_DP, Layout.BUILDING_H_DP, wpd)
                val why = rules.obstacle(r[0], r[1], r[2], r[3], wpd, skipService = id, gapDp = PineRules.BUILDING_GAP_DP)
                if (why != null) fails += "${st.id}: el edificio $id está $why"
            }
        }
        assertTrue(fails.distinct().joinToString("\n"), fails.isEmpty())
    }

    private fun box(cx: Float, cy: Float, wDp: Float, hDp: Float, wpd: Float) = floatArrayOf(
        cx - wDp / 2f * wpd, cy - hDp / 2f * wpd, cx + wDp / 2f * wpd, cy + hDp / 2f * wpd,
    )

    private companion object {
        /** Hueco mínimo entre dos casitas de la fila (dp). */
        const val HOUSE_GAP_DP = 3f
    }
}
