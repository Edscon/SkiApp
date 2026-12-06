package com.skiapp.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Iconos propios que no existen en Material: un telesilla visto de lado, un helicóptero y el Cristal. */
object SkiIcons {
    /** Cristal de hielo plano: un rombo con una cara clara y otra azul. Se dibuja sin tinte. */
    val Crystal: ImageVector by lazy {
        ImageVector.Builder(name = "Crystal", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .path(fill = SolidColor(CrystalLight)) {
                moveTo(12f, 2f)
                lineTo(12f, 22f)
                lineTo(4.5f, 12f)
                close()
            }
            .path(fill = SolidColor(CrystalDark)) {
                moveTo(12f, 2f)
                lineTo(19.5f, 12f)
                lineTo(12f, 22f)
                close()
            }
            .build()
    }

    private val CrystalLight = Color(0xFF9CC3FA)
    private val CrystalDark = Color(0xFF2F6FDB)

    val Lift: ImageVector by lazy {
        val ink = SolidColor(Color.Black)
        ImageVector.Builder(name = "Lift", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .path(stroke = ink, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round) {
                // Cable.
                moveTo(2.5f, 9f)
                lineTo(21.5f, 3.5f)
            }
            .path(stroke = ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                // Percha, respaldo y asiento.
                moveTo(13f, 6.2f)
                lineTo(13f, 11f)
                lineTo(8f, 11f)
                lineTo(8f, 18f)
                lineTo(17f, 18f)
                lineTo(17f, 20f)
            }
            .build()
    }

    /** Helicóptero de lado (Helisquí): rotor, cabina, cola y patines. */
    val Helicopter: ImageVector by lazy {
        val ink = SolidColor(Color.Black)
        ImageVector.Builder(name = "Helicopter", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .path(stroke = ink, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round) {
                // Rotor y su eje.
                moveTo(2.5f, 4.5f)
                lineTo(17.5f, 4.5f)
                moveTo(10f, 4.5f)
                lineTo(10f, 7.5f)
                // Cola y rotor de cola.
                moveTo(15f, 11f)
                lineTo(21.5f, 10f)
                moveTo(21.5f, 7.5f)
                lineTo(21.5f, 12.5f)
                // Patines.
                moveTo(4f, 19f)
                lineTo(15.5f, 19f)
                moveTo(7f, 16f)
                lineTo(7f, 19f)
                moveTo(12.5f, 16f)
                lineTo(12.5f, 19f)
            }
            .path(fill = ink) {
                // Cabina.
                moveTo(9f, 7.5f)
                lineTo(13f, 7.5f)
                curveTo(15.2f, 7.5f, 16.5f, 9.6f, 16.5f, 11.8f)
                curveTo(16.5f, 14.4f, 14.8f, 16.5f, 12f, 16.5f)
                lineTo(7.5f, 16.5f)
                curveTo(5.2f, 16.5f, 3.5f, 14.6f, 3.5f, 12.2f)
                curveTo(3.5f, 9.6f, 5.8f, 7.5f, 9f, 7.5f)
                close()
            }
            .build()
    }
}
