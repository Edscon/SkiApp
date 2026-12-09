package com.skiapp.render

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.skiapp.data.Difficulty
import com.skiapp.data.Stations
import com.skiapp.ui.VEIL_ALPHA
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.math.max

/**
 * Cómo se ven las pistas, en cualquier estación y con cualquier zoom: la señal de salida con el
 * símbolo de la dificultad se ve entera (fuera de los cuadrados de los nodos y sin pisar otra
 * señal), la cinta se estrecha en los extremos sin pasarse de su tope, su sombra cae cerca y suave
 * y los esquiadores se ven sobre cada pista.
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
    fun `los esquiadores se ven sobre cada pista`() {
        // La cinta es de su color, casi opaca, sobre la nieve: al sol (de las cimas a la plaza) o en
        // sombra. Cada esquiador es un punto azul noche con un aro blanco cálido: basta con que uno de
        // los dos se separe de la cinta con el contraste WCAG de los objetos gráficos (≥ 3:1). En la
        // negra se ve el aro; en la verde, el punto.
        val snows = listOf(
            "las cimas" to Palette.SnowTop, "la nieve al sol" to Palette.SnowLit, "el pie" to Palette.SnowLow,
            "la sombra" to Palette.MountainShadow, "el pie de la sombra" to Palette.ShadowLow, "la plaza" to Palette.Plaza,
        )
        for ((name, snow) in snows) for (d in Difficulty.entries) {
            val ribbon = Palette.difficulty(d).copy(alpha = MountainRenderer.SLOPE_ALPHA).compositeOver(snow)
            // Tal cual; con la sombra de otra pista que la cruza por encima; y con la nevada, cuyo velo
            // cubre también el punto y su aro.
            val shaded = over(ribbon, Palette.CastShadow, MountainRenderer.SLOPE_SHADOW_ALPHA)
            fun veiled(c: Color) = over(c, Palette.Veil, VEIL_ALPHA)
            val cases = listOf(
                Triple("", ribbon, Palette.Ink to Palette.Snow),
                Triple(" con la sombra de otra pista", shaded, Palette.Ink to Palette.Snow),
                Triple(" con la nevada", veiled(ribbon), veiled(Palette.Ink) to veiled(Palette.Snow)),
            )
            for ((how, under, colors) in cases) {
                val dot = contrast(colors.first, under)
                val ring = contrast(colors.second, under)
                assertTrue(
                    "$d sobre $name$how: punto a ${"%.2f".format(dot)}:1 y aro a ${"%.2f".format(ring)}:1 sobre la cinta",
                    max(dot, ring) >= 3f,
                )
            }
        }
        // El punto se distingue de su aro, y el aro tiene grosor.
        assertTrue(contrast(Palette.Ink, Palette.Snow) >= 3f)
        assertTrue(MountainRenderer.DOT_RING_DP >= 0.5f)
    }

    @Test
    fun `la sombra de una pista cae del lado contrario al sol, cerca y suave`() {
        // Abajo a la derecha, como la de los pinos y los edificios: el sol está arriba a la izquierda.
        assertTrue(MountainRenderer.SLOPE_SHADOW_DX_DP * Backdrop.LIGHT_X < 0f)
        assertTrue(MountainRenderer.SLOPE_SHADOW_DY_DP * Backdrop.LIGHT_Y < 0f)
        // Pegada a la pista: no se aleja más de dos veces su borde blanco.
        val away = hypot(MountainRenderer.SLOPE_SHADOW_DX_DP, MountainRenderer.SLOPE_SHADOW_DY_DP)
        assertTrue("se aleja $away dp", away <= 2f * MountainRenderer.CASING_DP)
        // Se ve en la nieve (≥ 1,2:1), pero es suave: más clara que la ladera en sombra.
        val snows = listOf(
            "las cimas" to Palette.SnowTop, "la nieve al sol" to Palette.SnowLit, "el pie" to Palette.SnowLow,
            "la plaza" to Palette.Plaza,
        )
        for ((name, snow) in snows) {
            val shade = over(snow, Palette.CastShadow, MountainRenderer.SLOPE_SHADOW_ALPHA)
            val c = contrast(shade, snow)
            assertTrue("sobre $name, a ${"%.2f".format(c)}:1", c >= 1.2f)
            assertTrue("sobre $name, más oscura que la ladera en sombra", shade.luminance() > Palette.MountainShadow.luminance())
        }
    }
}
