package com.skiapp.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.Density

/**
 * Tope de la letra en las piezas que no tienen sitio para crecer: el HUD, las pestañas, el selector
 * ×1 / ×10 / Máx y el aviso de cuello de botella; y en los textos que se dibujan sobre la montaña,
 * que al crecer tapan la escena. El resto de la app sigue la letra del sistema.
 */
const val MAX_FONT_SCALE = 1.15f

/** [content] con la letra del sistema, pero como mucho a [max] (1,15× por defecto). */
@Composable
fun CappedFontScale(max: Float = MAX_FONT_SCALE, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    if (density.fontScale <= max) {
        content()
    } else {
        CompositionLocalProvider(LocalDensity provides Density(density.density, max), content = content)
    }
}

/**
 * Un [TextMeasurer] con la letra del sistema, pero como mucho a [MAX_FONT_SCALE]: lo mismo que
 * [CappedFontScale], para el texto que se dibuja en un lienzo (el de la montaña).
 */
@Composable
fun rememberCappedTextMeasurer(cacheSize: Int): TextMeasurer {
    val density = LocalDensity.current
    val fonts = LocalFontFamilyResolver.current
    val direction = LocalLayoutDirection.current
    return remember(density, fonts, direction, cacheSize) {
        val capped = if (density.fontScale <= MAX_FONT_SCALE) density else Density(density.density, MAX_FONT_SCALE)
        TextMeasurer(fonts, capped, direction, cacheSize)
    }
}
