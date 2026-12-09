package com.skiapp.render

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.skiapp.data.Difficulty
import com.skiapp.ui.FLAKE_HALO_ALPHA
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max

/**
 * La paleta pintada de la mejora visual 3: la luz es cálida y la sombra fría, sin gris neutro, y lo
 * que hay que leer se sigue leyendo. El naranja y el rojo de la cola no los usa nada más en la
 * montaña.
 */
class PaletteTest {

    @Test
    fun `oklab da lo esperado`() {
        val white = oklab(Color.White)
        assertEquals(1.0, white[0], 1e-3)
        assertEquals(0.0, chroma(Color.White), 1e-3)
        assertEquals(0.0, deltaE(Palette.Ink, Palette.Ink), 1e-9)
    }

    @Test
    fun `la cola tiene su naranja y su rojo para ella sola`() {
        // Con ΔE de 0,09 o menos, a 360 dp dos colores se confunden. El halo de una pista saturada
        // late en el rojo de la cola a propósito: también es un atasco ([Palette.Alert]).
        val near = ArrayList<String>()
        for ((name, c) in Palette.scene) {
            for ((queue, q) in listOf("naranja" to Palette.QueueWait, "rojo" to Palette.QueueAngry)) {
                val d = deltaE(c, q)
                if (d <= MIN_DELTA_E) near += "$name a ΔE ${"%.3f".format(d)} del $queue"
            }
        }
        assertTrue("Se confunden con la cola: " + near.joinToString(), near.isEmpty())
        assertEquals(Palette.QueueAngry, Palette.Alert)
    }

    @Test
    fun `la luz es calida, la sombra fria y no hay gris neutro`() {
        // Lo que da el sol: tono de crema, melocotón u oro (en Oklab, entre 20° y 100°).
        val lit = listOf(
            "SnowTop" to Palette.SnowTop, "SnowLit" to Palette.SnowLit, "SnowLow" to Palette.SnowLow,
            "SkyLow" to Palette.SkyLow, "SunGlow" to Palette.SunGlow, "Rim" to Palette.Rim, "Plaza" to Palette.Plaza,
            "Walkway" to Palette.Walkway, "PineSnow" to Palette.PineSnow, "BuildingTop" to Palette.BuildingTop,
            "TaquillaTop" to Palette.TaquillaTop, "CableLight" to Palette.CableLight, "Window" to Palette.Window,
            "Cloud" to Palette.Cloud, "CloudRim" to Palette.CloudRim, "Terminator" to Palette.Terminator,
        )
        for ((name, c) in lit) {
            val h = hue(c)
            assertTrue("$name: tono ${"%.0f".format(h)}°, no es cálido", h in 20.0..100.0)
            assertTrue("$name: casi sin color", chroma(c) >= 0.012)
        }
        // Lo que queda en sombra y lo lejano: lavanda o azul violeta (entre 250° y 320°).
        val shade = listOf(
            "MountainShadow" to Palette.MountainShadow, "ShadowLow" to Palette.ShadowLow,
            "ShadowDeep" to Palette.ShadowDeep, "ShadowCool" to Palette.ShadowCool,
            "BankShadow" to Palette.BankShadow, "BankShade" to Palette.BankShade, "BackMountain" to Palette.BackMountain,
            "FarRange" to Palette.FarRange, "SkyTop" to Palette.SkyTop, "SkyMid" to Palette.SkyMid,
            "CloudUnder" to Palette.CloudUnder, "PineSnowShade" to Palette.PineSnowShade,
            "CastShadow" to Palette.CastShadow, "FlakeHalo" to Palette.FlakeHalo,
        )
        for ((name, c) in shade) {
            val h = hue(c)
            assertTrue("$name: tono ${"%.0f".format(h)}°, no es frío", h in 250.0..320.0)
        }
        // Ningún gris neutro, ni en las sombras ni en lo oscuro: todos con algo de color.
        val greys = shade + listOf(
            "Cable" to Palette.Cable, "Chair" to Palette.Chair, "Conveyor" to Palette.Conveyor,
            "Dashed" to Palette.Dashed, "DashedFaint" to Palette.DashedFaint, "Ink" to Palette.Ink,
            "Muted" to Palette.Muted, "Black" to Palette.Black,
        )
        for ((name, c) in greys) {
            assertTrue("$name: gris neutro (croma ${"%.3f".format(chroma(c))})", chroma(c) >= 0.03)
        }
    }

    @Test
    fun `lo pequeno tiene volumen, con su lado al sol mas claro que el de la sombra`() {
        val pairs = listOf(
            Triple("los pinos", Palette.Pine, Palette.PineShade),
            Triple("la nieve de los pinos y de los tejados", Palette.PineSnow, Palette.PineSnowShade),
            Triple("los edificios", Palette.Building, Palette.BuildingShade),
            Triple("el borde al sol de los edificios", Palette.BuildingTop, Palette.Building),
            Triple("la Taquilla", Palette.Taquilla, Palette.TaquillaShade),
            Triple("el borde al sol de la Taquilla", Palette.TaquillaTop, Palette.Taquilla),
            Triple("el brillo del cable", Palette.CableLight, Palette.Cable),
        )
        for ((name, lit, shade) in pairs) {
            val c = contrast(lit, shade)
            assertTrue("$name: el lado al sol, a ${"%.2f".format(c)}:1 del de la sombra", lit.luminance() > shade.luminance() && c >= 1.3f)
        }
    }

    @Test
    fun `las dificultades se distinguen entre si`() {
        // Además van con su símbolo (● ■ ▲ ◆ ★).
        val all = Difficulty.entries
        for (i in all.indices) for (j in i + 1 until all.size) {
            val d = deltaE(Palette.difficulty(all[i]), Palette.difficulty(all[j]))
            assertTrue("${all[i]} y ${all[j]} a ΔE ${"%.3f".format(d)}", d > 0.12)
        }
    }

    @Test
    fun `los iconos y el texto de la montana se leen`() {
        // Iconos (≥ 3:1): blanco cálido sobre la madera; tinta sobre el dorado de la Taquilla y del
        // cartel de la zona que ya se puede pagar (que lleva también texto: ≥ 4,5:1).
        assertTrue(contrast(Palette.Snow, Palette.Building) >= 3f)
        assertTrue(contrast(Palette.Ink, Palette.Taquilla) >= 4.5f)
        // El icono pisa también el lado en sombra del edificio y de la Taquilla.
        assertTrue(contrast(Palette.Snow, Palette.BuildingShade) >= 3f)
        assertTrue(contrast(Palette.Ink, Palette.TaquillaShade) >= 3f)
        // El texto de los carteles, las insignias y la leyenda, sobre su pastilla de blanco cálido.
        assertTrue(contrast(Palette.Ink, Palette.Snow) >= 4.5f)
        assertTrue(contrast(Palette.Muted, Palette.Snow) >= 4.5f)
        // El «+5 €» lleva un contorno de blanco cálido: se lee igual sobre la plaza, la nieve o una
        // pista. El contorno sale de 1 a 2 dp de cada letra (el trazo va mitad dentro, mitad fuera).
        assertTrue(contrast(Palette.AccentText, Palette.Snow) >= 4.5f)
        assertTrue(MountainRenderer.FLOATER_OUTLINE_DP / 2f in 1f..2f)
    }

    @Test
    fun `la nube y la nevada se ven sobre el cielo y la montana`() {
        // Lo que puede quedar detrás de la nube o de un copo.
        val behind = listOf(
            "el cielo de arriba" to Palette.SkyTop, "el cielo de en medio" to Palette.SkyMid,
            "el horizonte" to Palette.SkyLow, "el resplandor del sol" to Palette.SunGlow,
            "la cordillera" to Palette.FarRange, "las montañas del fondo" to Palette.BackMountain,
            "su pie" to Palette.BackMountainLow, "las cimas" to Palette.SnowTop, "la nieve al sol" to Palette.SnowLit,
            "la nieve" to Palette.Snow, "el pie" to Palette.SnowLow, "la sombra" to Palette.MountainShadow,
            "el pie de la sombra" to Palette.ShadowLow, "la plaza" to Palette.Plaza,
        )
        for ((name, bg) in behind) {
            // La nube se toca: se separa de lo que tiene detrás por su crema o por su borde lavanda.
            val cloud = max(contrast(Palette.Cloud, bg), contrast(Palette.FlakeHalo, bg))
            assertTrue("la nube sobre $name, a ${"%.2f".format(cloud)}:1", cloud >= 1.5f)
            // Un copo, blanco cálido, se ve por su borde lavanda, también sobre lo más claro.
            val flake = contrast(Palette.Flake, over(bg, Palette.FlakeHalo, FLAKE_HALO_ALPHA))
            assertTrue("un copo sobre $name, a ${"%.2f".format(flake)}:1 de su borde", flake >= 1.5f)
        }
        // La etiqueta de la nube (el copo y «×3», en azul) sobre su crema: texto AA.
        assertTrue(contrast(Palette.Blue, Palette.Cloud) >= 4.5f)
        // La panza, más oscura que la crema, y la luz dorada, que se ve sobre ella.
        assertTrue(Palette.CloudUnder.luminance() < Palette.Cloud.luminance())
        assertTrue(contrast(Palette.CloudUnder, Palette.Cloud) >= 1.3f)
        assertTrue(contrast(Palette.CloudRim, Palette.Cloud) >= 1.2f)
    }

    companion object {
        const val MIN_DELTA_E = 0.09
    }
}
