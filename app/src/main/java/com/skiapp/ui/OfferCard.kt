package com.skiapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.skiapp.R
import com.skiapp.engine.Fmt
import com.skiapp.engine.Preview
import com.skiapp.render.Palette
import com.skiapp.ui.theme.Tabular

/**
 * Tarjeta de compra: icono, nombre y nivel (hasta en dos líneas), efecto, «Ingresos ahora» ([income],
 * lo que cambian los ingresos al comprarla), nota, barra de progreso hasta poder pagarla y botón
 * con el coste. Las bloqueadas se ven atenuadas, con candado y el motivo en la nota. La mejor
 * opción para la capacidad ([best]) lleva una estrella en la esquina del icono.
 */
@Composable
fun OfferCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    badge: String?,
    effect: String?,
    note: String?,
    action: String,
    cost: Double,
    quantity: Int,
    money: Double,
    affordable: Boolean,
    onBuy: () -> Unit,
    modifier: Modifier = Modifier,
    locked: Boolean = false,
    best: Boolean = false,
    income: Double? = null,
) {
    val alpha = if (locked) 0.55f else 1f
    val enabled = affordable && !locked
    // Con la letra muy grande, el botón (que crece con ella) se queda sin sitio al lado: va debajo.
    if (LocalDensity.current.fontScale >= STACKED_FONT_SCALE) {
        Column(modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row {
                CardIcon(icon, tint, alpha, locked, best)
                Spacer(Modifier.width(12.dp))
                CardTexts(title, badge, effect, income, note, alpha, locked, cost, money, Modifier.weight(1f))
            }
            Box(Modifier.align(Alignment.End).padding(top = 8.dp)) {
                BuyButton(action, cost, quantity, enabled = enabled, onClick = onBuy)
            }
        }
        return
    }
    Row(
        modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CardIcon(icon, tint, alpha, locked, best)
        Spacer(Modifier.width(12.dp))
        CardTexts(title, badge, effect, income, note, alpha, locked, cost, money, Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        BuyButton(action, cost, quantity, enabled = enabled, onClick = onBuy)
    }
}

/** Desde esta letra (150 %), el botón de las tarjetas va debajo del texto. */
private const val STACKED_FONT_SCALE = 1.5f

/** El icono de la tarjeta (un candado si está bloqueada), con la estrella si es la mejor opción. */
@Composable
private fun CardIcon(icon: ImageVector, tint: Color, alpha: Float, locked: Boolean, best: Boolean) {
    Box {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.12f * alpha)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (locked) Icons.Filled.Lock else icon, contentDescription = null,
                tint = tint.copy(alpha = alpha), modifier = Modifier.size(22.dp),
            )
        }
        if (best) BestStar(Modifier.align(Alignment.TopStart).offset(x = (-6).dp, y = (-6).dp))
    }
}

/** Nombre y nivel, efecto, «Ingresos ahora», nota y la barra hasta poder pagarla. */
@Composable
private fun CardTexts(
    title: String,
    badge: String?,
    effect: String?,
    income: Double?,
    note: String?,
    alpha: Float,
    locked: Boolean,
    cost: Double,
    money: Double,
    modifier: Modifier = Modifier,
) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Palette.Ink.copy(alpha = alpha),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (badge != null) {
                Spacer(Modifier.width(6.dp))
                Text(badge, style = MaterialTheme.typography.labelMedium.merge(Tabular), color = Palette.Muted, maxLines = 1)
            }
        }
        if (effect != null) {
            Text(
                effect,
                style = MaterialTheme.typography.bodySmall.merge(Tabular),
                color = Palette.Ink.copy(alpha = alpha),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (income != null && !locked) IncomeLine(income)
        if (note != null) {
            Text(note, style = MaterialTheme.typography.labelSmall, color = Palette.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (!locked) {
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { if (cost <= 0.0) 1f else (money / cost).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(4.dp),
                color = Palette.Accent,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
    }
}

/**
 * «Ingresos ahora: +12 %», lo que cambian los ingresos al comprarla. La cifra va en verde si suben
 * y en rojo si bajan, y siempre con su signo (+ o −): se entiende también sin el color.
 */
@Composable
private fun IncomeLine(change: Double) {
    val value = Fmt.change(change)
    val text = stringResource(R.string.income_now, value)
    val color = when {
        change > Preview.MIN_GAIN -> Palette.GreenText
        change < -Preview.MIN_GAIN -> Palette.RedText
        else -> Palette.Muted
    }
    val start = text.lastIndexOf(value)
    Text(
        buildAnnotatedString {
            append(text)
            if (start >= 0) addStyle(SpanStyle(color = color, fontWeight = FontWeight.SemiBold), start, start + value.length)
        },
        style = MaterialTheme.typography.labelSmall.merge(Tabular),
        color = Palette.Muted,
    )
}

/** La estrella de la mejor opción, sobre un círculo blanco cálido que la despega del icono. */
@Composable
private fun BestStar(modifier: Modifier = Modifier) {
    Box(modifier.size(20.dp).clip(CircleShape).background(Palette.Card), contentAlignment = Alignment.Center) {
        Icon(
            Icons.Filled.Star, contentDescription = stringResource(R.string.card_best),
            tint = Palette.Star, modifier = Modifier.size(17.dp),
        )
    }
}

/** Botón naranja con la acción arriba y el coste debajo; gris si aún no se puede pagar. */
@Composable
fun BuyButton(action: String, cost: Double, quantity: Int, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Palette.Accent,
            contentColor = Palette.Ink,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = Palette.Muted,
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        modifier = Modifier.widthIn(min = 96.dp).heightIn(min = 48.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (quantity > 1) stringResource(R.string.buy_quantity, action, quantity) else action,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
            Text(Fmt.money(cost), style = MaterialTheme.typography.labelLarge.merge(Tabular), fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}
