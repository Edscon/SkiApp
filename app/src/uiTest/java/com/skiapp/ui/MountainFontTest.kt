package com.skiapp.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.skiapp.R
import com.skiapp.engine.Economy
import com.skiapp.ui.theme.SkiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * La letra de los textos de la montaña (la leyenda de los puntos, el cartel de la zona siguiente,
 * las insignias «+k» y el «+5 €» de la Taquilla) llega como mucho a 1,15×, como la del HUD. Con la
 * letra del sistema al 200 %, la leyenda salía al doble y tapaba la punta de una pista y cabinas.
 * Solo con `./gradlew test -PuiTests`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w392dp-h850dp-xhdpi")
class MountainFontTest {

    @get:Rule
    val compose = createComposeRule()

    /**
     * La misma montaña (los Picos: con leyenda, cartel de la zona e insignias) con la letra del
     * sistema al 100, 115, 130 y 200 %, una debajo de otra, y un toque en la Taquilla en cada una.
     * Los puntos se mueven igual en las cuatro. Al 130 y al 200 % se ve igual que al 115 % (salvo el
     * suavizado de algún borde). Y al 100 %, distinta: si no, la letra del sistema no llegaría a la
     * montaña y el test no miraría nada.
     */
    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `con la letra al 130 o al 200 % la montana se ve igual que al 115 %`() {
        val s = MountainSituations.granPicos.state
        val scales = listOf(1f, MAX_FONT_SCALE, 1.3f, 2f)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val density = LocalDensity.current.density
            SkiTheme {
                Column {
                    for (scale in scales) {
                        CompositionLocalProvider(LocalDensity provides Density(density, scale)) {
                            MountainView(s, Economy.of(s), null, { 0.0 }, {}, Modifier.size(360.dp, 200.dp).testTag("$scale"))
                        }
                    }
                }
            }
        }
        repeat(20) { compose.mainClock.advanceTimeByFrame() }
        val sell = ApplicationProvider.getApplicationContext<android.content.Context>().getString(R.string.a11y_sell)
        for (scale in scales) compose.onNodeWithTag("$scale").performCustomAccessibilityActionWithLabel(sell)
        // El «+5 €» ya ha subido un poco y aún no se apaga.
        repeat(10) { compose.mainClock.advanceTimeByFrame() }
        val (normal, capped, bigger, biggest) = scales.map { compose.onNodeWithTag("$it").captureToImage().asAndroidBitmap() }
        assertEquals("píxeles distintos al 130 % que al 115 %", 0, bigger.differentPixels(capped))
        assertEquals("píxeles distintos al 200 % que al 115 %", 0, biggest.differentPixels(capped))
        assertNotEquals("al 100 % se ve igual que al 115 %", 0, normal.differentPixels(capped))
    }

    /**
     * Cuántos píxeles cambian en más de [TOLERANCE] niveles en algún canal. El suavizado de los
     * bordes varía un poco según dónde cae cada montaña en la ventana (unos pocos píxeles, hasta 3
     * niveles); una letra de otro tamaño cambia miles.
     */
    private fun Bitmap.differentPixels(other: Bitmap): Int {
        assertEquals(width to height, other.width to other.height)
        val a = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }
        val b = IntArray(width * height).also { other.getPixels(it, 0, width, 0, 0, width, height) }
        return a.indices.count { i -> (0..16 step 8).any { abs((a[i] shr it and 0xFF) - (b[i] shr it and 0xFF)) > TOLERANCE } }
    }

    private companion object {
        const val TOLERANCE = 16
    }
}
