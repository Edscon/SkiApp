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
import com.skiapp.data.Stations
import com.skiapp.engine.Economy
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
 * medio tapado por el aviso. Se mira en las situaciones de las capturas, en el lienzo que tiene la
 * montaña en un móvil pequeño y en uno grande, sin aviso y con uno normal o muy ancho (letra
 * grande). Solo con `./gradlew test -PuiTests`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ZoneLabelTest {

    @Test
    fun `el cartel de la zona no sale cortado ni pisa el aviso ni la leyenda`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val painter = ColorPainter(Color.Black)
        val icons = SceneIcons(
            painter, painter, painter,
            Stations.all.flatMap { it.services }.associate { it.id to painter },
        )
        val situations = with(MountainSituations) {
            listOf(inicio, cola, zonaMedia, cumbre, granValle, granLagos, granPicos, pistasLlenas, granGlaciar)
        }
        var labels = 0
        var withChip = 0
        var withLegend = 0
        for (sit in situations) for (density in listOf(2f, 2.75f)) for ((wDp, hDp) in CANVASES) for (chipDp in CHIPS) {
            val s = sit.state
            if (s.zone >= s.station.lastZone) continue
            val w = wDp * density
            val h = hDp * density
            val eco = Economy.of(s)
            // El aviso, arriba a la derecha, como en GameScreen: 4 dp abajo y 8 dp a la izquierda del borde.
            val chip = if (chipDp > 0f) Rect(w - (8f + chipDp) * density, 4f * density, w - 8f * density, 52f * density) else Rect.Zero
            val ui = SceneUi().apply {
                state = s
                this.eco = eco
                zoneLabel = "Zona media · 100 K €"
                legend = { "● = ${it.toLong()} esquiadores" }
                avoid = chip
            }
            val renderer = MountainRenderer(density)
            val sim = SkierSim(s.station).apply { sync(s, eco) }
            val bitmap = Bitmap.createBitmap(w.toInt(), h.toInt(), Bitmap.Config.ARGB_8888)
            val text = TextMeasurer(createFontFamilyResolver(context), Density(density), LayoutDirection.Ltr)
            CanvasDrawScope().draw(Density(density), LayoutDirection.Ltr, Canvas(android.graphics.Canvas(bitmap)), Size(w, h)) {
                renderer.draw(this, Camera(s.station.map, s.zone), sim, ui, icons, text, Array(4) { Floater() })
            }
            val where = "${sit.name}, $wDp×$hDp dp a ${density}x, aviso de $chipDp dp"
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

    private companion object {
        /** El lienzo de la montaña en un móvil de 360 × 640 y en uno de 392 × 850 (dp). */
        val CANVASES = listOf(360f to 278f, 392f to 425f)
        /** Sin aviso, el de «Cuello de botella: Remontes» y uno muy ancho, con letra grande (dp). */
        val CHIPS = listOf(0f, 228f, 300f)
    }
}
