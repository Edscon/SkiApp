package com.skiapp.render

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.skiapp.data.Difficulty
import com.skiapp.data.Stations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

/**
 * Cómo se ven las pistas, en cualquier estación y con cualquier zoom: la señal de salida con el
 * símbolo de la dificultad se ve entera (fuera de los cuadrados de los nodos y sin pisar otra
 * señal), la cinta se estrecha en los extremos sin pasarse de su tope y los puntos se leen sobre el
 * interior de cada pista.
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
                        // El cuadrado del nodo.
                        val half = MountainRenderer.STATION_DP / 2f * wpd
                        val cx = x.coerceIn(node.x - half, node.x + half)
                        val cy = y.coerceIn(node.y - half, node.y + half)
                        check(
                            "$where: la señal de $id queda bajo el cuadrado de ${node.id}",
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

    @Test
    fun `los puntos se leen sobre el interior de cada pista y el borde se distingue`() {
        // Contraste WCAG: ≥ 3:1 para objetos gráficos (los puntos sobre el interior teñido) y algo
        // menos para separar el borde de color del interior (es un dibujo, no un texto).
        for (d in Difficulty.entries) {
            val inside = Palette.slopeInside(d)
            val dots = contrast(Palette.Ink, inside)
            assertTrue("$d: puntos sobre el interior a ${"%.2f".format(dots)}:1", dots >= 3f)
            val edge = contrast(Palette.difficulty(d), inside)
            assertTrue("$d: borde sobre el interior a ${"%.2f".format(edge)}:1", edge >= 1.5f)
        }
        // El borde de color deja interior incluso en el centro de la pista más estrecha (≥ 3 dp).
        assertTrue(2f * (Layout.slopeHalfWidthDp(1) - MountainRenderer.SLOPE_EDGE_DP) >= 3f)
    }

    private fun contrast(a: Color, b: Color): Float {
        val la = a.luminance()
        val lb = b.luminance()
        return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
    }
}
