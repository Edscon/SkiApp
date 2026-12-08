package com.skiapp.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * Tope de la letra en las piezas que no tienen sitio para crecer: el HUD, las pestañas, el selector
 * ×1 / ×10 / Máx y el aviso de cuello de botella. El resto de la app sigue la letra del sistema.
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
