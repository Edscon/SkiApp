package com.skiapp.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Iconos propios que no existen en Material: un telesilla visto de lado y el Cristal. */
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
}
