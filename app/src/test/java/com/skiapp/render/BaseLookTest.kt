package com.skiapp.render

import com.skiapp.data.Stations
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Cómo se ven la base y sus detalles, en cualquier estación y con cualquier zoom: los pinos nunca
 * pisan pistas, remontes, colas, edificios ni la plaza; los caminos que bajan del final de las
 * pistas no cruzan colas ni el pie de un remonte; los edificios del pueblo caben en su fila con
 * margen, la Taquilla en medio, y se ven desde la zona en que se compran; y los edificios de la
 * montaña quedan lejos de pistas, remontes y colas.
 */
class BaseLookTest {

    @Test
    fun `los pinos no pisan pistas, remontes, colas, edificios ni la plaza`() {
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
    fun `los caminos de la plaza no cruzan colas ni el pie de un remonte`() {
        // Del final de cada pista que acaba en el pueblo se baja en vertical al paseo. Ese camino no
        // pasa por el zigzag ni por el cuadrado del pie de ningún remonte del pueblo.
        val fails = ArrayList<String>()
        for (st in Stations.all) {
            val map = st.map
            val geo = Geo.of(map)
            val rules = PineRules(st)
            for (wpd in rules.wpds) {
                val path = MountainRenderer.PATH_DP / 2f * wpd
                val keep = maxOf(Layout.ZIGZAG_HALF_DP, MountainRenderer.STATION_DP / 2f) * wpd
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
    fun `los edificios del pueblo caben en su fila con margen y la Taquilla en medio`() {
        val fails = ArrayList<String>()
        for (st in Stations.all) {
            val map = st.map
            for (wpd in PineRules(st).wpds) {
                val row = Layout.rowY(map.plazaTop, wpd)
                // La Taquilla, también cuando crece al tocarla.
                val grow = 1f + MountainRenderer.TICKET_BOUNCE
                val boxes = ArrayList<Pair<String, FloatArray>>()
                boxes += "la Taquilla" to box(map.ticketOffice.x, row, Layout.TICKET_W_DP * grow, Layout.TICKET_H_DP * grow, wpd)
                for ((id, p) in map.serviceSpots) {
                    if (p.y < map.plazaTop) continue
                    boxes += id to box(p.x, Layout.serviceY(p.y, map.plazaTop, wpd), Layout.BUILDING_W_DP, Layout.BUILDING_H_DP, wpd)
                }
                // Con margen bajo el paseo (la franja que se dibuja) y sobre el borde de la plaza.
                val walk = Layout.walkY(map.plazaTop, wpd) + MountainRenderer.WALKWAY_DP / 2f * wpd
                val bottom = map.plazaTop + Layout.PLAZA_DP * wpd
                for ((id, r) in boxes) {
                    if (r[1] < walk + WALK_GAP_DP * wpd) fails += "${st.id}: $id no deja margen con el paseo"
                    if (r[3] > bottom - BOTTOM_GAP_DP * wpd) fails += "${st.id}: $id no deja margen con el borde de la plaza"
                    // Su sombra cae algo más abajo, pero en la plaza.
                    if (r[3] + MountainRenderer.SHADOW_DY_DP * wpd > bottom) fails += "${st.id}: la sombra de $id se sale de la plaza"
                }
                for (a in boxes.indices) for (b in a + 1 until boxes.size) {
                    val (ia, ra) = boxes[a]
                    val (ib, rb) = boxes[b]
                    val gap = HOUSE_GAP_DP * wpd
                    if (PineRules.overlap(ra[0] - gap, ra[1], ra[2] + gap, ra[3], rb[0], rb[1], rb[2], rb[3])) {
                        fails += "${st.id}: $ia y $ib quedan muy juntos"
                    }
                }
            }
            // La Taquilla en medio: a cada lado, el servicio más cercano a la misma distancia.
            val dx = map.serviceSpots.values.filter { it.y >= map.plazaTop }.map { it.x - map.ticketOffice.x }
            val left = dx.filter { it < 0f }.maxOrNull()
            val right = dx.filter { it > 0f }.minOrNull()
            if (left == null || right == null || abs(left + right) > 0.001f) {
                fails += "${st.id}: la Taquilla no queda en medio de sus vecinos"
            }
        }
        assertTrue(fails.distinct().joinToString("\n"), fails.isEmpty())
    }

    @Test
    fun `el icono de cada edificio cabe en su pared, bajo la nieve del tejado`() {
        val r = MountainRenderer
        // Lo que se ve de la pared: bajo la nieve y entre sus lados (la nieve sobresale un poco).
        val houses = listOf(
            Triple("un servicio", Layout.BUILDING_W_DP to Layout.BUILDING_H_DP, r.SERVICE_ICON_DP),
            Triple("la Taquilla", Layout.TICKET_W_DP to Layout.TICKET_H_DP, r.TICKET_ICON_DP),
        )
        for ((name, size, icon) in houses) {
            val (w, h) = size
            assertTrue("$name: el icono no cabe de alto", icon <= h - r.ROOF_SNOW_DP)
            assertTrue("$name: el icono no cabe de ancho", icon <= w - 2f * r.ROOF_OVER_DP)
        }
    }

    @Test
    fun `cada servicio del pueblo se ve entero desde la zona en que se compra`() {
        val fails = ArrayList<String>()
        for (st in Stations.all) {
            val map = st.map
            for (def in st.services) {
                val p = map.serviceSpots[def.id] ?: continue
                if (p.y < map.plazaTop) continue
                for (zone in def.zone..st.lastZone) for ((w, h) in PineRules.SCREENS) {
                    val cam = Camera(map, zone).apply { fit(w, h) }
                    val half = Layout.BUILDING_W_DP / 2f / cam.scale
                    if (p.x - half < cam.wx(0f) || p.x + half > cam.wx(w)) {
                        fails += "${st.id}: ${def.id} no se ve entero en la zona $zone a $w×$h dp"
                    }
                }
            }
        }
        assertTrue(fails.joinToString("\n"), fails.isEmpty())
    }

    @Test
    fun `los edificios de la montana quedan lejos de pistas, remontes y colas`() {
        val fails = ArrayList<String>()
        for (st in Stations.all) {
            val map = st.map
            val rules = PineRules(st)
            for (wpd in rules.wpds) for ((id, p) in map.serviceSpots) {
                if (p.y >= map.plazaTop) continue
                val r = box(p.x, Layout.serviceY(p.y, map.plazaTop, wpd), Layout.BUILDING_W_DP, Layout.BUILDING_H_DP, wpd)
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
        /** Hueco mínimo entre dos edificios de la fila (dp), con cualquier zoom. */
        const val HOUSE_GAP_DP = 15f
        /** Margen mínimo entre el paseo y los edificios, y entre estos y el borde de abajo de la plaza (dp). */
        const val WALK_GAP_DP = 4f
        const val BOTTOM_GAP_DP = 2f
    }
}
