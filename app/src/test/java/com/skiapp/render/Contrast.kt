package com.skiapp.render

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Contraste WCAG entre dos colores lisos: de 1 (iguales) a 21 (negro sobre blanco). */
fun contrast(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}
