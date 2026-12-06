package com.skiapp.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.skiapp.render.Palette

private val SkiColors = lightColorScheme(
    primary = Palette.Blue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE8FB),
    onPrimaryContainer = Palette.Ink,
    secondary = Palette.Accent,
    onSecondary = Palette.Ink,
    secondaryContainer = Palette.AccentSoft,
    onSecondaryContainer = Palette.Ink,
    background = Palette.Sky,
    onBackground = Palette.Ink,
    surface = Color.White,
    onSurface = Palette.Ink,
    surfaceVariant = Color(0xFFF1F5FA),
    onSurfaceVariant = Palette.Muted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFD),
    surfaceContainer = Color(0xFFF3F6FA),
    surfaceContainerHigh = Color(0xFFEDF2F8),
    surfaceContainerHighest = Color(0xFFE6ECF4),
    outline = Color(0xFFB7C3D3),
    outlineVariant = Palette.Shadow,
    error = Palette.Alert,
    onError = Color.White,
)

/** Cifras tabulares: los números no bailan al cambiar. */
val Tabular = TextStyle(fontFeatureSettings = "tnum")

/** Tema único y claro: la montaña siempre se ve sobre cielo pálido. */
@Composable
fun SkiTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = SkiColors, content = content)
}
