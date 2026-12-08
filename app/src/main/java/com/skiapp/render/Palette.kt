package com.skiapp.render

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.skiapp.data.Difficulty

/** Paleta plana del juego. */
object Palette {
    val Sky = Color(0xFFEAF2FB)
    val Snow = Color(0xFFFFFFFF)
    val Shadow = Color(0xFFD9E3EE)
    /** El cielo de la montaña, en [SKY_BANDS] franjas lisas: más azul arriba y casi blanco abajo. */
    val SkyTop = Color(0xFFC7DCF3)
    val SkyLow = Color(0xFFEFF5FC)
    /** La cordillera lejana, muy pálida, detrás de las montañas del fondo. */
    val FarRange = Color(0xFFDCE6F2)
    /** Las montañas del fondo y la ladera en sombra, algo marcadas para que la nieve se separe. */
    val BackMountain = Color(0xFFC5D3E3)
    val MountainShadow = Color(0xFFCBD8E7)
    val Plaza = Color(0xFFF2F5F9)
    /** La sombra del borde de nieve entre la montaña y la plaza, en dos tonos. */
    val BankShadow = Color(0xFFC9D5E3)
    val BankShade = Color(0xFFDDE5EE)
    /** El paseo de la plaza, por donde se anda, y los caminos que bajan a él. */
    val Walkway = Color(0xFFD9E2EC)
    /** Ventanas de las cabinas. */
    val Window = Color(0xFFDCE8F5)
    /** Puntos y texto. */
    val Ink = Color(0xFF1F2A44)
    /** Texto secundario: contraste ≥ 4,5:1 sobre blanco, cielo y gris claro. */
    val Muted = Color(0xFF56647A)
    val Green = Color(0xFF2E9E5B)
    /** Verde oscurecido para texto pequeño: contraste ≥ 4,5:1 sobre blanco. */
    val GreenText = Color(0xFF1E7A44)
    val Blue = Color(0xFF2F6FDB)
    val Red = Color(0xFFD64545)
    /** Rojo para texto sobre blanco (contraste 6,5:1, AA): las bajadas de «Ingresos ahora». */
    val RedText = Color(0xFFB3261E)
    val Black = Color(0xFF1F1F1F)
    /** Botones y dinero. */
    val Accent = Color(0xFFFF8A00)
    /** Acento oscurecido para texto sobre fondo claro (contraste suficiente). */
    val AccentText = Color(0xFFB45309)
    /** Fondo naranja suave (lo que ya se puede pagar). */
    val AccentSoft = Color(0xFFFFE6C7)
    /** La estrella de la mejor opción: algo más oscura que [Accent], contraste ≥ 3:1 sobre blanco. */
    val Star = Color(0xFFDE7300)
    val Alert = Color(0xFFE53935)
    val Cable = Color(0xFF4A5568)
    /** Cinta transportadora: gris medio, se ve construida sobre la nieve y la plaza (≥ 2,5:1). */
    val Conveyor = Color(0xFF8C9AAE)
    /** Sillas de los telesillas: más claras que el cable, para que se vean sus pasajeros (≥ 3:1). */
    val Chair = Color(0xFF6B7A90)
    val Dashed = Color(0xFFAFBCCC)
    val DashedFaint = Color(0xFFC9D3DF)
    val Building = Color(0xFF5B6B82)
    /** Pinos: copa y tronco. */
    val Pine = Color(0xFF3D6B58)
    val Trunk = Color(0xFF6B5444)
    /** Snowpark: morado. */
    val Park = Color(0xFF8E44AD)
    val ParkShadow = Color(0xFF5E2B74)
    /** La franja de abajo de las cabinas del teleférico, que son blancas. */
    val Tram = Color(0xFFD64545)
    /** Glaciar y lago helado (solo decorativos). */
    val Ice = Color(0xFFCFE6FA)
    val Lake = Color(0xFFC3DDF3)
    val LakeEdge = Color(0xFFA7C8E6)

    fun difficulty(d: Difficulty): Color = when (d) {
        Difficulty.GREEN -> Green
        Difficulty.BLUE -> Blue
        Difficulty.RED -> Red
        Difficulty.BLACK -> Black
        Difficulty.PARK -> Park
    }

    /**
     * El interior de una pista construida: nieve con la mitad de su color (mezcla en Oklab), por
     * dentro de un borde de su color. Los puntos (tinta) se leen encima con contraste ≥ 3:1.
     */
    private val slopeInsides = Array(Difficulty.entries.size) { lerp(Snow, difficulty(Difficulty.entries[it]), 0.5f) }

    fun slopeInside(d: Difficulty): Color = slopeInsides[d.ordinal]

    /** Franjas del cielo de la montaña: parece un degradado y cuesta casi lo mismo que un color liso. */
    const val SKY_BANDS = 14
    private val skyBands = Array(SKY_BANDS) { lerp(SkyTop, SkyLow, it / (SKY_BANDS - 1f)) }

    /** La franja [k] del cielo, de arriba abajo (mezcla en Oklab de [SkyTop] a [SkyLow]). */
    fun skyBand(k: Int): Color = skyBands[k]
}
