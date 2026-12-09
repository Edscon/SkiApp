package com.skiapp.render

import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * El fondo de la montaña (fase 4 de la mejora visual 2, pintado en la 3): el cielo en degradado,
 * la cordillera lejana, los pinos nevados y el borde de la plaza. Es fondo y no toca los puntos; estos tests
 * guardan que se siga leyendo como se pensó.
 */
class SceneryLookTest {

    @Test
    fun `la montana se separa del cielo y lo lejano queda mas palido`() {
        // La nieve de las cimas sobre el cielo de arriba: antes, sobre el cielo liso, 1,13:1.
        val snowOnSky = contrast(Palette.SnowTop, Palette.SkyTop)
        assertTrue("la nieve sobre el cielo, $snowOnSky:1", snowOnSky >= 1.35f)
        // El cielo va del más azul al más claro, sin saltos atrás, pasando por el tono de en medio.
        assertEquals(Palette.SkyTop, Palette.skyAt(0f))
        assertEquals(Palette.SkyLow, Palette.skyAt(1f))
        for (k in 1 until Palette.SKY_STOPS) {
            val t = k / (Palette.SKY_STOPS - 1f)
            val before = (k - 1) / (Palette.SKY_STOPS - 1f)
            assertTrue("cielo a $t", Palette.skyAt(t).luminance() > Palette.skyAt(before).luminance())
        }
        // Lo de más lejos, más claro: la cordillera, las montañas del fondo y la nieve.
        assertTrue(Palette.FarRange.luminance() > Palette.BackMountain.luminance())
        assertTrue(Palette.SnowLit.luminance() > Palette.FarRange.luminance())
        assertEquals(Palette.SkyMid, Palette.skyAt(Palette.SKY_MID_AT))
        // La ladera en sombra y el glaciar se distinguen de la nieve al sol.
        assertTrue(contrast(Palette.SnowLit, Palette.MountainShadow) >= 1.3f)
        assertTrue(contrast(Palette.SnowLit, Palette.Ice) >= 1.2f)
    }

    @Test
    fun `la nieve de los pinos queda dentro de su copa`() {
        // Un pino de alto 1 y medio ancho 1, con el pie en (0, 0) y la y hacia arriba.
        fun inCrown(x: Float, y: Float): Boolean {
            val eps = 1e-4f
            // El piso de abajo: base en lo alto del tronco, punta en PINE_LOW_TOP.
            val low = y in Layout.PINE_TRUNK - eps..Layout.PINE_LOW_TOP + eps &&
                kotlin.math.abs(x) <= (Layout.PINE_LOW_TOP - y) / (Layout.PINE_LOW_TOP - Layout.PINE_TRUNK) + eps
            // El de arriba: base en PINE_UP_BASE, punta arriba del todo.
            val up = y in Layout.PINE_UP_BASE - eps..1f + eps &&
                kotlin.math.abs(x) <= Layout.PINE_UP_W * (1f - y) / (1f - Layout.PINE_UP_BASE) + eps
            return low || up
        }
        for (c in 0..1) {
            val top = Layout.pineSnowTop(c)
            val base = top - Layout.pineSnowHeight(c)
            val half = Layout.pineSnowHalf(c)
            assertTrue("nieve $c: algo de alto", base < top && half > 0f)
            for ((x, y) in listOf(0f to top, -half to base, half to base, 0f to base)) {
                assertTrue("nieve $c: ($x, $y) fuera de la copa", inCrown(x, y))
            }
        }
    }

    @Test
    fun `la sombra de un pino no sale de lo que ocupa ni llega a la plaza`() {
        // Hacia la izquierda, dentro de su ancho; hacia abajo, menos que el margen con la plaza.
        assertTrue(Layout.PINE_SHADOW_LEFT in 0f..1f)
        val below = Layout.PINE_SHADOW_DOWN * Layout.PINE_H_DP * Layout.PINE_MAX_SCALE
        assertTrue("la sombra baja $below dp", below < PineRules.PLAZA_GAP_DP)
        // Y el lado al sol de la copa queda dentro de la copa.
        assertTrue(Backdrop.PINE_LIT_SPLIT in -1f..1f)
    }

    @Test
    fun `el borde de nieve y el paseo se ven en la plaza`() {
        // El borde de nieve, sobre la sombra que deja en la plaza; y el paseo, más oscuro que ella.
        assertTrue(contrast(Palette.SnowLow, Palette.BankShadow) >= 1.4f)
        assertTrue(Palette.BankShadow.luminance() < Palette.BankShade.luminance())
        assertTrue(Palette.BankShade.luminance() < Palette.Plaza.luminance())
        assertTrue(contrast(Palette.Plaza, Palette.Walkway) >= 1.15f)
    }
}
