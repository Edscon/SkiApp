package com.skiapp.render

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.skiapp.R
import com.skiapp.data.Stations
import com.skiapp.engine.Economy
import com.skiapp.engine.Fmt
import com.skiapp.engine.GameState
import com.skiapp.ui.MAX_FONT_SCALE
import com.skiapp.ui.MountainSituations
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * El cartel de la zona siguiente (fase 4 de la mejora visual 2): nunca sale cortado por arriba ni
 * debajo del aviso de cuello de botella o de la leyenda de los puntos. A 360 × 640 salía cortado y
 * medio tapado por el aviso. Y ni la leyenda, ni el aviso, ni el cartel tapan ninguna insignia «+k»
 * de los remontes. Se mira en las situaciones de las capturas, en el lienzo que tiene la montaña en
 * un móvil pequeño y en uno grande, sin aviso y con uno normal o muy ancho (letra grande), y con la
 * letra de la montaña normal y en su tope (1,15×). Solo con `./gradlew test -PuiTests`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ZoneLabelTest {

    @Test
    fun `el cartel de la zona no sale cortado ni pisa el aviso ni la leyenda`() {
        val situations = with(MountainSituations) {
            listOf(inicio, cola, zonaMedia, cumbre, granValle, granLagos, granPicos, pistasLlenas, granGlaciar)
        }
        var labels = 0
        var withChip = 0
        var withLegend = 0
        for (sit in situations) for (density in DENSITIES) for ((wDp, hDp) in CANVASES) for (chipDp in CHIPS) for (font in FONT_SCALES) {
            val s = sit.state
            if (s.zone >= s.station.lastZone) continue
            val h = hDp * density
            val (renderer, chip) = render(s, density, wDp, hDp, chipDp, font)
            val where = "${sit.name}, $wDp×$hDp dp a ${density}x, aviso de $chipDp dp, letra a ${font}x"
            val label = renderer.zoneLabelBounds()
            assertNotNull("sin cartel ($where)", label)
            label!!
            labels++
            assertTrue("cortado por arriba ($where): $label", label.top >= 0f)
            assertTrue("se sale por abajo ($where): $label", label.bottom <= h)
            if (chipDp > 0f) {
                withChip++
                assertFalse("pisa el aviso ($where): $label, $chip", label.overlaps(chip))
            }
            renderer.legendBounds()?.let {
                withLegend++
                assertFalse("pisa la leyenda ($where): $label, $it", label.overlaps(it))
                if (chipDp > 0f) assertFalse("la leyenda pisa el aviso ($where)", it.overlaps(chip))
            }
        }
        // Que de verdad se haya mirado con aviso y con leyenda.
        assertTrue(labels > 0 && withChip > 0 && withLegend > 0)
    }

    /**
     * Ni la leyenda de los puntos (con su texto de verdad), ni el aviso de cuello de botella tal y
     * como se ve, ni el cartel de la zona tapan ninguna insignia «+k» de los remontes. A 360 dp, la
     * leyenda tapaba en parte la «+11» de los Picos; el aviso, más de media «+1» de la Cumbre y dos
     * «+7» del Glaciar, y rozaba la «+11»; y el cartel, sin aviso, casi entera otra «+7» del
     * Glaciar. Ahora pasan al otro lado, o justo encima o debajo de lo que las tapaba. Y, donde
     * queden, no tapan cables, colas ni señales, como pide `LiftLookTest` en el lado que elige
     * `Geo.badgeSide`.
     */
    @Test
    fun `ni la leyenda ni el aviso ni el cartel tapan ninguna insignia`() {
        val situations = with(MountainSituations) {
            listOf(inicio, cola, zonaMedia, cumbre, granValle, granLagos, granPicos, pistasLlenas, granGlaciar)
                .map { it.name to it.state } + (mejoraAMitad.name to mejoraAMitad.then!!)
        }
        val covered = ArrayList<String>()
        var withLegend = 0
        var withNotice = 0
        var withLabel = 0
        for ((name, s) in situations) for (density in DENSITIES) for ((wDp, hDp) in CANVASES) for (chipDp in CHIPS) for (font in FONT_SCALES) {
            val (renderer, chip, cam) = render(s, density, wDp, hDp, chipDp, font, ::legendText)
            val legend = renderer.legendBounds()
            // El aviso tal y como se ve: una pastilla de 32 dp de alto en medio de su zona de toque de 48.
            val notice = if (chip.isEmpty) null else Rect(chip.left, chip.top + 8f * density, chip.right, chip.bottom - 8f * density)
            val label = renderer.zoneLabelBounds()
            val where = "$name, $wDp×$hDp dp a ${density}x, aviso de $chipDp dp, letra a ${font}x"
            for (badge in renderer.badgeBounds()) {
                if (legend != null) withLegend++
                if (notice != null) withNotice++
                if (label != null) withLabel++
                if (legend != null && badge.overlaps(legend)) covered += "$where: $badge bajo la leyenda $legend"
                if (notice != null && badge.overlaps(notice)) covered += "$where: $badge bajo el aviso $notice"
                if (label != null && badge.overlaps(label)) covered += "$where: $badge bajo el cartel $label"
                under(badge, s, cam, density)?.let { covered += "$where: $badge tapa $it" }
            }
        }
        // Que de verdad se hayan mirado insignias con la leyenda, con el aviso y con el cartel puestos.
        assertTrue(withLegend > 0 && withNotice > 0 && withLabel > 0)
        assertTrue("${covered.size} insignias mal puestas:\n" + covered.joinToString("\n"), covered.isEmpty())
    }

    /**
     * Qué tapa la insignia [b] (px): el cable de un remonte, la fila de una cola en la montaña o la
     * señal de salida de una pista (lo mismo que mira `LiftLookTest`); o null si nada.
     */
    private fun under(b: Rect, s: GameState, cam: Camera, density: Float): String? {
        val geos = Geo.of(s.station.map)
        val wpd = density / cam.scale
        fun hit(x: Float, y: Float, r: Float): Boolean {
            val px = cam.sx(x)
            val py = cam.sy(y)
            return px + r > b.left && px - r < b.right && py + r > b.top && py - r < b.bottom
        }
        for (lift in geos.lifts) {
            val k = (lift.length / wpd).toInt() + 1
            if ((0..k).any { hit(lift.x(it / k.toFloat()), lift.y(it / k.toFloat()), CABLE_DP * density) }) {
                return "el cable de ${lift.slot.id}"
            }
        }
        for ((i, lift) in geos.lifts.withIndex()) {
            val n = geos.liftBottomNode[i]
            if (n < 0) continue
            val node = geos.nodes[n]
            val dot = MountainRenderer.DOT_RADIUS_DP * density
            if ((0..DotRules.NODE_LINE_DP.toInt()).any { hit(node.x + lift.slot.queueDir * it * wpd, node.y, dot) }) {
                return "la cola de ${lift.slot.id}"
            }
        }
        for (g in geos.slopes) {
            val t = g.tAt(Layout.signAtDp(g.length / wpd) * wpd)
            if (hit(g.x(t), g.y(t), Layout.SIGN_DP / 2f * density)) return "la señal de ${g.slot.id}"
        }
        return null
    }

    /** El texto de la leyenda como en la app (`MountainView`): «= 5 M esquiadores». */
    private fun legendText(scale: Double): String {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val n = if (scale > Int.MAX_VALUE) Int.MAX_VALUE else scale.toInt()
        return context.resources.getQuantityString(R.plurals.legend_dot, n, Fmt.whole(scale))
    }

    /** Un frame dibujado: el renderer, dónde va el aviso (px) y la cámara con la que se dibujó. */
    private data class Frame(val renderer: MountainRenderer, val chip: Rect, val cam: Camera)

    /**
     * Dibuja un frame de [s] en el lienzo de la montaña ([wDp] × [hDp] dp a [density]x), con el
     * aviso de cuello de botella de [chipDp] dp de ancho (0, sin aviso) y la letra a [fontScale]×. La
     * leyenda, por defecto, con un texto más ancho que el de verdad.
     */
    private fun render(
        s: GameState,
        density: Float,
        wDp: Float,
        hDp: Float,
        chipDp: Float,
        fontScale: Float,
        legend: (Double) -> String = { "● = ${it.toLong()} esquiadores" },
    ): Frame {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val painter = ColorPainter(Color.Black)
        val icons = SceneIcons(
            painter, painter, painter,
            Stations.all.flatMap { it.services }.associate { it.id to painter },
        )
        val w = wDp * density
        val h = hDp * density
        val eco = Economy.of(s)
        // El aviso, arriba a la derecha, como en GameScreen: 4 dp abajo y 8 dp a la izquierda del borde.
        val chip = if (chipDp > 0f) Rect(w - (8f + chipDp) * density, 4f * density, w - 8f * density, 52f * density) else Rect.Zero
        val ui = SceneUi().apply {
            state = s
            this.eco = eco
            zoneLabel = "Zona media · 100 K €"
            this.legend = legend
            avoid = chip
        }
        val renderer = MountainRenderer(density)
        val sim = SkierSim(s.station).apply { sync(s, eco) }
        val bitmap = Bitmap.createBitmap(w.toInt(), h.toInt(), Bitmap.Config.ARGB_8888)
        val text = TextMeasurer(createFontFamilyResolver(context), Density(density, fontScale), LayoutDirection.Ltr)
        val cam = Camera(s.station.map, s.zone)
        CanvasDrawScope().draw(Density(density, fontScale), LayoutDirection.Ltr, Canvas(android.graphics.Canvas(bitmap)), Size(w, h)) {
            renderer.draw(this, cam, sim, ui, icons, text, Array(4) { Floater() })
        }
        return Frame(renderer, chip, cam)
    }

    private companion object {
        val DENSITIES = listOf(2f, 2.75f)
        /** La letra de la montaña: normal y en su tope, el de `MountainView` (1,15×). */
        val FONT_SCALES = listOf(1f, MAX_FONT_SCALE)
        /** Medio grueso del cable más grueso (el doble del teleférico, dp), como en `LiftLookTest`. */
        const val CABLE_DP = 2.1f
        /** El lienzo de la montaña en un móvil de 360 × 640 y en uno de 392 × 850 (dp). */
        val CANVASES = listOf(360f to 278f, 392f to 425f)
        /** Sin aviso, el de «Cuello de botella: Remontes» y uno muy ancho, con letra grande (dp). */
        val CHIPS = listOf(0f, 228f, 300f)
    }
}
