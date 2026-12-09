package com.skiapp.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.skiapp.render.Palette

/**
 * Los colores de la interfaz, pintados como la montaña: el fondo crema, las tarjetas en blanco
 * cálido y los grises, ese blanco mezclado (en Oklab) con el rosado del paseo de la plaza, cada vez
 * más: del 12 % de `surfaceContainerLow` al 62 % de `outlineVariant`. El borde (`outline`) es el
 * blanco con un 38 % del gris lavanda del texto secundario, y `primaryContainer`, con un 16 % del azul.
 */
internal val SkiColors = lightColorScheme(
    primary = Palette.Blue,
    onPrimary = Palette.Card,
    primaryContainer = Color(0xFFDDE4F3),
    onPrimaryContainer = Palette.Ink,
    secondary = Palette.Accent,
    onSecondary = Palette.Ink,
    secondaryContainer = Palette.AccentSoft,
    onSecondaryContainer = Palette.Ink,
    background = Palette.Background,
    onBackground = Palette.Ink,
    surface = Palette.Card,
    onSurface = Palette.Ink,
    surfaceVariant = Color(0xFFF6EDE9),
    onSurfaceVariant = Palette.Muted,
    surfaceContainerLowest = Palette.Card,
    surfaceContainerLow = Color(0xFFFCF6F1),
    surfaceContainer = Color(0xFFF9F2EE),
    surfaceContainerHigh = Color(0xFFF7EEEA),
    surfaceContainerHighest = Color(0xFFF3E9E5),
    outline = Color(0xFFBEBAC5),
    outlineVariant = Color(0xFFEFE3DE),
    error = Palette.Alert,
    onError = Color.White,
)

/** Cifras tabulares: los números no bailan al cambiar. */
val Tabular = TextStyle(fontFeatureSettings = "tnum")

/** Tema único y claro: el blanco cálido de la tarde, como la montaña. */
@Composable
fun SkiTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = SkiColors, content = content)
}
