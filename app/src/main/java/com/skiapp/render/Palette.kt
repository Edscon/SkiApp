package com.skiapp.render

import androidx.compose.ui.graphics.Color
import com.skiapp.data.Difficulty

/** Paleta plana del juego. */
object Palette {
    val Sky = Color(0xFFEAF2FB)
    val Snow = Color(0xFFFFFFFF)
    val Shadow = Color(0xFFD9E3EE)
    val BackMountain = Color(0xFFDCE6F1)
    val Plaza = Color(0xFFF2F5F9)
    val PlazaEdge = Color(0xFFE1E7EF)
    /** El paseo de la plaza, por donde se anda. */
    val Walkway = Color(0xFFE3E9F0)
    /** Vallas del zigzag de las colas. */
    val Fence = Color(0xFFAAB7C7)
    /** Estaciones de los remontes y sus tejados. */
    val Station = Color(0xFF6B7A90)
    val StationRoof = Color(0xFF4A5568)
    /** Ventanas de estaciones y cabinas, la polea de la telesilla y la entrada (oscura) de una estación. */
    val Window = Color(0xFFDCE8F5)
    val Doorway = Color(0xFF2D3748)
    /** Postes: los de las vallas de las colas y las torres de los remontes. */
    val Post = Color(0xFF8C9AAE)
    /** Puntos y texto. */
    val Ink = Color(0xFF1F2A44)
    /** Texto secundario: contraste ≥ 4,5:1 sobre blanco, cielo y gris claro. */
    val Muted = Color(0xFF56647A)
    val Green = Color(0xFF2E9E5B)
    val Blue = Color(0xFF2F6FDB)
    val Red = Color(0xFFD64545)
    val Black = Color(0xFF1F1F1F)
    /** Botones y dinero. */
    val Accent = Color(0xFFFF8A00)
    /** Acento oscurecido para texto sobre fondo claro (contraste suficiente). */
    val AccentText = Color(0xFFB45309)
    /** Fondo naranja suave (lo que ya se puede pagar). */
    val AccentSoft = Color(0xFFFFE6C7)
    val Alert = Color(0xFFE53935)
    val Cable = Color(0xFF4A5568)
    val Conveyor = Color(0xFFC9D3DF)
    val Dashed = Color(0xFFAFBCCC)
    val DashedFaint = Color(0xFFC9D3DF)
    val Building = Color(0xFF5B6B82)
    /** Tejado de las casitas de los servicios (el de la Taquilla es [AccentText]). */
    val HouseRoof = Color(0xFF8A4A3C)
    /** Pinos: copa y tronco. */
    val Pine = Color(0xFF3D6B58)
    val Trunk = Color(0xFF6B5444)
    /** Snowpark: morado. */
    val Park = Color(0xFF8E44AD)
    val ParkShadow = Color(0xFF5E2B74)
    /** Cabinas del teleférico. */
    val Tram = Color(0xFFD64545)
    /** Glaciar y lago helado (solo decorativos). */
    val Ice = Color(0xFFE3F0FB)
    val Lake = Color(0xFFC3DDF3)
    val LakeEdge = Color(0xFFA7C8E6)

    fun difficulty(d: Difficulty): Color = when (d) {
        Difficulty.GREEN -> Green
        Difficulty.BLUE -> Blue
        Difficulty.RED -> Red
        Difficulty.BLACK -> Black
        Difficulty.PARK -> Park
    }
}
