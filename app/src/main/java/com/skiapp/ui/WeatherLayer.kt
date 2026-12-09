package com.skiapp.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.skiapp.R
import com.skiapp.data.Balance
import com.skiapp.engine.Fmt
import com.skiapp.render.Palette
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * La nube de las nevadas: cruza el cielo de izquierda a derecha mientras le quedan
 * [cloudLeft] segundos. Toda ella es la zona táctil (92 × 52 dp) y TalkBack la anuncia como botón.
 * Al tocarla desaparece en 200 ms.
 */
@Composable
fun CloudLayer(cloudLeft: Double, onCatch: () -> Unit, modifier: Modifier = Modifier) {
    val visible = cloudLeft > 0.0
    // Avance de la nube (0 = entra por la izquierda, 1 = sale por la derecha). El motor la mueve a
    // 10 Hz; aquí se interpola entre ticks para que se deslice sin saltos.
    val progress = remember { mutableFloatStateOf(1f - (cloudLeft / Balance.CLOUD_SECONDS).toFloat()) }
    val engineLeft by rememberUpdatedState(cloudLeft)
    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        var lastLeft = -1.0
        var lastAt = 0L
        while (true) {
            withInfiniteAnimationFrameNanos { now ->
                val left = engineLeft
                if (left != lastLeft) {
                    lastLeft = left
                    lastAt = now
                }
                val since = ((now - lastAt) / 1e9).coerceAtMost(MAX_INTERPOLATION_SECONDS)
                val shown = (left - since).coerceAtLeast(0.0)
                progress.floatValue = (1.0 - shown / Balance.CLOUD_SECONDS).toFloat().coerceIn(0f, 1f)
            }
        }
    }
    val description = stringResource(R.string.a11y_cloud, Fmt.compact(Balance.SNOW_MULT), Fmt.duration(Balance.SNOW_SECONDS))
    val label = stringResource(R.string.cloud_label, Fmt.compact(Balance.SNOW_MULT))
    BoxWithConstraints(modifier.fillMaxSize()) {
        val travel = maxWidth + CLOUD_WIDTH
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200)) + scaleOut(tween(200), targetScale = 1.25f),
            modifier = Modifier.offset {
                val p = progress.floatValue
                // Un ligero vaivén vertical para que se vea viva (±3 dp, cada 3 s).
                val bob = sin(p * Balance.CLOUD_SECONDS / 3.0 * 2 * PI).toFloat() * 3.dp.toPx()
                IntOffset(
                    x = (-CLOUD_WIDTH.toPx() + p * travel.toPx()).roundToInt(),
                    y = (CLOUD_TOP.toPx() + bob).roundToInt(),
                )
            },
        ) {
            Box(
                Modifier
                    .size(CLOUD_WIDTH, CLOUD_HEIGHT)
                    .semantics { contentDescription = description }
                    .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onCatch),
            ) {
                Canvas(Modifier.fillMaxSize()) { drawCloud() }
                Row(
                    Modifier.align(Alignment.Center).padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.AcUnit, contentDescription = null, tint = Palette.Blue, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Palette.Blue)
                }
            }
        }
    }
}

/**
 * Nube pintada: tres círculos sobre una base redondeada, crema, con la panza lavanda debajo. El
 * borde, lavanda y marcado, porque se toca; dentro, la luz dorada del sol arriba a la izquierda.
 */
private fun DrawScope.drawCloud() {
    val u = size.width / 92f
    fun shape(color: Color, grow: Float, dx: Float, dy: Float) {
        drawCircle(color, 17f * u + grow, Offset(28f * u + dx, 30f * u + dy))
        drawCircle(color, 21f * u + grow, Offset(47f * u + dx, 22f * u + dy))
        drawCircle(color, 16f * u + grow, Offset(66f * u + dx, 30f * u + dy))
        drawRoundRect(
            color,
            topLeft = Offset(11f * u - grow + dx, 26f * u - grow + dy),
            size = Size(70f * u + 2 * grow, 22f * u + 2 * grow),
            cornerRadius = CornerRadius(11f * u + grow),
        )
    }
    shape(Palette.CloudUnder, 1.4f * u, 0.8f * u, 2.4f * u)
    shape(Palette.FlakeHalo, 1.2f * u, 0f, 0f)
    shape(Palette.CloudRim, 0f, 0f, 0f)
    // La crema, algo más pequeña y movida hacia abajo a la derecha: deja ver el dorado arriba a la izquierda.
    shape(Palette.Cloud, -1.2f * u, 1.2f * u, 1.2f * u)
}

/**
 * Nevada: un velo azul violeta muy suave y copos blanco cálido, con su borde lavanda, cayendo sobre
 * la montaña. Entra y sale en 300 ms.
 * Los copos se calculan con el tiempo, sin estado ni objetos nuevos por frame.
 */
@Composable
fun SnowLayer(snowing: Boolean, modifier: Modifier = Modifier) {
    val alpha by animateFloatAsState(if (snowing) 1f else 0f, tween(300), label = "snow")
    if (!snowing && alpha == 0f) return
    val flakes = remember { Flakes() }
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var start = -1L
        while (true) {
            withInfiniteAnimationFrameNanos { now ->
                if (start < 0) start = now
                time.floatValue = (now - start) / 1e9f
            }
        }
    }
    Canvas(modifier.fillMaxSize()) {
        val a = alpha
        drawRect(Palette.Veil.copy(alpha = VEIL_ALPHA * a))
        val t = time.floatValue
        val dp = density
        val w = size.width
        val h = size.height + 8f * dp
        val edge = Palette.FlakeHalo.copy(alpha = FLAKE_HALO_ALPHA * a)
        val white = Palette.Flake.copy(alpha = a)
        for (i in 0 until FLAKES) {
            val y = (flakes.y0[i] * h + t * flakes.speed[i] * dp) % h - 4f * dp
            val sway = sin(t * flakes.sway[i] + flakes.phase[i]) * flakes.amp[i] * dp
            val x = ((flakes.x0[i] * w + t * WIND * dp + sway) % w + w) % w
            val r = flakes.radius[i] * dp
            drawCircle(edge, r + 0.8f * dp, Offset(x, y))
            drawCircle(white, r, Offset(x, y))
        }
    }
}

/** Copos fijos con valores al azar (siempre los mismos): posición inicial, velocidad y vaivén. */
private class Flakes {
    private val rnd = java.util.Random(7)
    private fun next(min: Float, max: Float) = min + rnd.nextFloat() * (max - min)
    val x0 = FloatArray(FLAKES) { next(0f, 1f) }
    val y0 = FloatArray(FLAKES) { next(0f, 1f) }
    /** dp/s hacia abajo. */
    val speed = FloatArray(FLAKES) { next(35f, 80f) }
    val sway = FloatArray(FLAKES) { next(0.8f, 2f) }
    val phase = FloatArray(FLAKES) { next(0f, 6.28f) }
    /** dp de vaivén a cada lado. */
    val amp = FloatArray(FLAKES) { next(4f, 12f) }
    val radius = FloatArray(FLAKES) { next(1.6f, 3.2f) }
}

private val CLOUD_WIDTH = 92.dp
private val CLOUD_HEIGHT = 52.dp
/** Altura de la nube sobre la montaña: por debajo de los avisos y por encima de las pistas. */
private val CLOUD_TOP = 100.dp
private const val MAX_INTERPOLATION_SECONDS = 0.15
private const val FLAKES = 70
/** Lo que se ve el velo de la nevada y el borde lavanda de los copos. */
internal const val VEIL_ALPHA = 0.1f
internal const val FLAKE_HALO_ALPHA = 0.6f
/** Deriva lateral de los copos (dp/s). */
private const val WIND = 8f
