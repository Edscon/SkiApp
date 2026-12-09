package com.skiapp.ui.theme

import androidx.compose.ui.graphics.Color
import com.skiapp.render.Palette
import com.skiapp.render.contrast
import com.skiapp.render.oklab
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * La interfaz pintada (mejora visual 3, fase 5): el fondo crema y las tarjetas en blanco cálido,
 * como la montaña, y el texto en AA (≥ 4,5:1) sobre todo lo que puede tener debajo.
 */
class ThemeTest {

    private val scheme = SkiColors

    private fun check(fails: MutableList<String>, name: String, text: Color, back: Color, min: Float) {
        val c = contrast(text, back)
        if (c < min) fails += "$name a ${"%.2f".format(c)}:1"
    }

    @Test
    fun `el texto del tema se lee sobre su fondo`() {
        val fails = ArrayList<String>()
        check(fails, "la tinta sobre el fondo", scheme.onBackground, scheme.background, 4.5f)
        check(fails, "el texto de los botones azules", scheme.onPrimary, scheme.primary, 4.5f)
        check(fails, "el texto de los botones naranja", scheme.onSecondary, scheme.secondary, 4.5f)
        check(fails, "primaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer, 4.5f)
        check(fails, "secondaryContainer", scheme.onSecondaryContainer, scheme.secondaryContainer, 4.5f)
        // La tinta y el secundario sobre las tarjetas y cada uno de sus grises (pestañas, chips,
        // botones apagados y el fondo de las barras), y sobre el fondo.
        val surfaces = listOf(
            "surface" to scheme.surface, "surfaceVariant" to scheme.surfaceVariant,
            "surfaceContainerLowest" to scheme.surfaceContainerLowest, "surfaceContainerLow" to scheme.surfaceContainerLow,
            "surfaceContainer" to scheme.surfaceContainer, "surfaceContainerHigh" to scheme.surfaceContainerHigh,
            "surfaceContainerHighest" to scheme.surfaceContainerHighest, "background" to scheme.background,
        )
        for ((name, back) in surfaces) {
            check(fails, "la tinta sobre $name", scheme.onSurface, back, 4.5f)
            check(fails, "el secundario sobre $name", scheme.onSurfaceVariant, back, 4.5f)
        }
        // El borde se nota sobre las tarjetas, como antes (1,8:1), y los separadores, apenas.
        check(fails, "el borde sobre las tarjetas", scheme.outline, scheme.surface, 1.5f)
        assertTrue("Se leen mal: " + fails.joinToString(), fails.isEmpty())
        assertTrue(contrast(scheme.outlineVariant, scheme.surface) > 1.1f)
    }

    @Test
    fun `el texto de color se lee sobre las tarjetas, el fondo y el naranja suave`() {
        val fails = ArrayList<String>()
        val texts = listOf(
            "la tinta" to Palette.Ink, "el secundario" to Palette.Muted, "el naranja oscuro" to Palette.AccentText,
            "el verde" to Palette.GreenText, "el rojo" to Palette.RedText, "el azul" to Palette.Blue,
        )
        for ((name, text) in texts) {
            check(fails, "$name sobre las tarjetas", text, Palette.Card, 4.5f)
            check(fails, "$name sobre el fondo", text, Palette.Background, 4.5f)
        }
        // El naranja oscuro va también sobre el naranja suave: el ×2, el turbo y lo que ya se puede
        // pagar.
        check(fails, "el naranja oscuro sobre el naranja suave", Palette.AccentText, Palette.AccentSoft, 4.5f)
        // La estrella de la mejor opción, sobre su círculo de blanco cálido (≥ 3:1, es un icono).
        check(fails, "la estrella sobre su círculo", Palette.Star, Palette.Card, 3f)
        assertTrue("Se leen mal: " + fails.joinToString(), fails.isEmpty())
    }

    @Test
    fun `la interfaz es calida, como la montana`() {
        // Ni el blanco puro ni el azul pálido de antes: el fondo, las tarjetas y sus grises tiran al
        // amarillo (b > 0 en Oklab), como la nieve al sol.
        val warm = listOf(
            "el fondo" to scheme.background, "las tarjetas" to scheme.surface, "surfaceVariant" to scheme.surfaceVariant,
            "surfaceContainer" to scheme.surfaceContainer, "surfaceContainerHighest" to scheme.surfaceContainerHighest,
            "outlineVariant" to scheme.outlineVariant,
        )
        for ((name, c) in warm) {
            assertFalse("$name es blanco puro", c == Color.White)
            assertTrue("$name no es cálido", oklab(c)[2] > 0.0)
        }
        // Las tarjetas, más claras que el fondo: se despegan de él.
        assertTrue(contrast(scheme.surface, scheme.background) > 1.05f)
    }

    @Test
    fun `el texto del principio habla de la taquilla dorada`() {
        // La Taquilla es dorada desde la fase 1 de la mejora visual 3; el naranja es solo de la cola.
        val strings = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/values/strings.xml")).getElementsByTagName("string")
        val hint = (0 until strings.length).map { strings.item(it) }
            .first { it.attributes.getNamedItem("name").nodeValue == "hint_start" }.textContent
        assertTrue(hint, "taquilla dorada" in hint)
        assertFalse(hint, "naranja" in hint)
    }
}
