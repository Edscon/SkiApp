package com.skiapp.render

import com.skiapp.data.Stations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

/**
 * Cómo se ven las pistas, en cualquier estación y con cualquier zoom: la señal de salida con el
 * símbolo de la dificultad se ve entera (fuera de las estaciones y sin pisar otra señal) y la cinta
 * se estrecha en los extremos sin pasarse de su tope.
 */
class SlopeLookTest {

    /** Pantallas de móvil en vertical (dp): la más estrecha y una grande. */
    private val screens = listOf(360f to 640f, 411f to 860f)

    @Test
    fun `la senal de salida se ve entera`() {
        // Se apuntan todos los fallos para verlos de una vez.
        val fails = ArrayList<String>()
        fun check(msg: String, ok: Boolean) {
            if (!ok) fails += msg
        }
        for (st in Stations.all) {
            val map = st.map
            val geos = Geo.of(map)
            for (zone in 1..st.lastZone) for ((w, h) in screens) {
                val cam = Camera(map, zone).apply { fit(w, h) }
                val wpd = 1f / cam.scale
                val r = Layout.SIGN_DP / 2f * wpd
                val where = "${st.id}, zona $zone, $w×$h dp"
                // Las señales de las pistas que se ven con esta zona.
                val signs = geos.slopes.filter { it.slot.zone <= zone }.map { g ->
                    val t = g.tAt(Layout.signAtDp(g.length / wpd) * wpd)
                    Triple(g.slot.id, g.x(t), g.y(t))
                }
                for ((id, x, y) in signs) {
                    check("$where: la señal de $id cae en la plaza", y + r < map.plazaTop)
                    for (node in geos.nodes) {
                        // La estación más grande que puede haber en un nodo: la del teleférico.
                        Layout.nodeStationRect(node.x, node.y, SkierSim.VISUAL_TRAM, wpd, rect)
                        val cx = x.coerceIn(rect[0], rect[2])
                        val cy = y.coerceIn(rect[1], rect[3])
                        check(
                            "$where: la señal de $id queda bajo la estación de ${node.id}",
                            hypot(x - cx, y - cy) > r,
                        )
                    }
                    // Ni bajo los edificios de la montaña (los de la plaza quedan abajo).
                    for ((service, p) in map.serviceSpots) {
                        if (p.y >= map.plazaTop) continue
                        val hw = Layout.BUILDING_W_DP / 2f * wpd
                        val hh = Layout.BUILDING_H_DP / 2f * wpd
                        val cx = x.coerceIn(p.x - hw, p.x + hw)
                        val cy = y.coerceIn(p.y - hh, p.y + hh)
                        check("$where: la señal de $id queda bajo el edificio $service", hypot(x - cx, y - cy) > r)
                    }
                }
                for (a in signs.indices) for (b in a + 1 until signs.size) {
                    val (ia, xa, ya) = signs[a]
                    val (ib, xb, yb) = signs[b]
                    check("$where: las señales de $ia y $ib se pisan", hypot(xa - xb, ya - yb) > 2f * r)
                }
            }
        }
        assertTrue(fails.joinToString("\n"), fails.isEmpty())
    }

    @Test
    fun `la cinta se estrecha en los extremos y tiene tope`() {
        val len = 300f
        assertEquals(Layout.TAPER_MIN, Layout.slopeTaper(0f, len), 0f)
        assertEquals(Layout.TAPER_MIN, Layout.slopeTaper(len, len), 0f)
        assertEquals(1f, Layout.slopeTaper(len / 2f, len), 0f)
        // Crece con el nivel hasta un tope: más allá del nivel 9 no engorda.
        assertTrue(Layout.slopeHalfWidthDp(2) > Layout.slopeHalfWidthDp(1))
        assertEquals(Layout.slopeHalfWidthDp(9), Layout.slopeHalfWidthDp(50), 0f)
        assertTrue(2f * Layout.slopeHalfWidthDp(50) <= 11f)
    }

    private val rect = FloatArray(4)
}
