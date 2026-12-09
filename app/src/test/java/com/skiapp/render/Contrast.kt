package com.skiapp.render

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sqrt

/** Contraste WCAG entre dos colores lisos: de 1 (iguales) a 21 (negro sobre blanco). */
fun contrast(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

/** [top] con opacidad [alpha] sobre [base], como lo mezcla el lienzo (en sRGB). */
fun over(base: Color, top: Color, alpha: Float): Color = Color(
    red = base.red + (top.red - base.red) * alpha,
    green = base.green + (top.green - base.green) * alpha,
    blue = base.blue + (top.blue - base.blue) * alpha,
)

private fun linear(v: Float): Double = if (v <= 0.04045f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)

/** El color en Oklab: luminosidad L (0–1) y los dos ejes de color a y b. */
fun oklab(c: Color): DoubleArray {
    val r = linear(c.red)
    val g = linear(c.green)
    val b = linear(c.blue)
    val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
    val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
    val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
    return doubleArrayOf(
        0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
        1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
        0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s,
    )
}

/** Cuánto se parecen dos colores (ΔE en Oklab): con 0,09 o menos, a 360 dp se confunden. */
fun deltaE(a: Color, b: Color): Double {
    val p = oklab(a)
    val q = oklab(b)
    return sqrt((p[0] - q[0]).pow(2) + (p[1] - q[1]).pow(2) + (p[2] - q[2]).pow(2))
}

/** Cuánto color tiene (croma en Oklab): 0 es un gris neutro. */
fun chroma(c: Color): Double = oklab(c).let { hypot(it[1], it[2]) }

/** Su tono en Oklab, en grados (0–360): unos 30–100 los cálidos, unos 250–320 los fríos. */
fun hue(c: Color): Double = oklab(c).let { (Math.toDegrees(atan2(it[2], it[1])) + 360.0) % 360.0 }
