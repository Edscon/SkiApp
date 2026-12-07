package com.skiapp.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.skiapp.R
import com.skiapp.data.Balance
import com.skiapp.engine.Economy
import com.skiapp.engine.Fmt
import com.skiapp.engine.GameState
import com.skiapp.render.Palette
import com.skiapp.ui.theme.Tabular

/**
 * Barra superior: dinero en grande; debajo, €/s (con «×3» mientras nieva), esquiadores/min y
 * reputación; y una barra compacta de demanda frente a capacidad que se pone roja al pasar del 100 %.
 * Al tocar el dinero (o los €/s y la nevada), los esquiadores (o la barra) o la estrella, [onInfo]
 * abre su pop-up: de dónde sale la cifra.
 */
@Composable
fun Hud(
    state: GameState,
    eco: Economy,
    modifier: Modifier = Modifier,
    onInfo: (HudInfo) -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val money = Fmt.money(state.money)
    val moneyCd = stringResource(R.string.hud_money_cd, money)
    val rep = Fmt.oneDecimal(state.reputation)
    val income = Fmt.compact(eco.incomePerSecond)
    val served = Fmt.compact(eco.served)
    Column(modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Solo la cifra se toca; la caja empuja los botones a la derecha.
            Box(Modifier.weight(1f)) {
                Text(
                    text = money,
                    style = MaterialTheme.typography.headlineLarge.merge(Tabular),
                    fontWeight = FontWeight.Bold,
                    color = Palette.Ink,
                    maxLines = 1,
                    modifier = Modifier
                        .infoClick { onInfo(HudInfo.MONEY) }
                        .semantics { contentDescription = moneyCd },
                )
            }
            trailing()
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            HudStat(
                Icons.Filled.Payments, stringResource(R.string.hud_income, income),
                description = stringResource(R.string.hud_income_cd, income),
                onClick = { onInfo(HudInfo.MONEY) },
            )
            if (state.weather.snowing) {
                val mult = Fmt.compact(Balance.SNOW_MULT)
                HudStat(
                    Icons.Filled.AcUnit, stringResource(R.string.hud_snow, mult), tint = Palette.Blue,
                    description = stringResource(R.string.hud_snow_cd, mult),
                    onClick = { onInfo(HudInfo.MONEY) },
                )
            }
            // Si no cabe todo (pantalla estrecha, letra grande o nevada), se recorta esta cifra, que
            // también sale en la barra de abajo; así el HUD nunca cambia de altura.
            HudStat(
                Icons.Filled.Groups, stringResource(R.string.hud_skiers, served),
                Modifier.weight(1f, fill = false),
                description = stringResource(R.string.hud_skiers_cd, served),
                onClick = { onInfo(HudInfo.SKIERS) },
            )
            HudStat(
                Icons.Filled.Star, rep, tint = Palette.Accent,
                description = stringResource(R.string.hud_reputation_cd, rep),
                onClick = { onInfo(HudInfo.REPUTATION) },
            )
        }
        LoadBar(eco, Modifier.padding(top = 6.dp, end = 12.dp).infoClick { onInfo(HudInfo.SKIERS) })
    }
}

/**
 * Se toca para abrir un pop-up del HUD. Mide lo que su contenido, para que el HUD no crezca: la zona
 * de toque llega a los 48 dp sola, como la de todo lo que se toca en Compose.
 */
@Composable
private fun Modifier.infoClick(onClick: () -> Unit): Modifier =
    clickable(onClickLabel = stringResource(R.string.info_more), role = Role.Button, onClick = onClick)

/**
 * Demanda / capacidad. La barra llega hasta el 150 % con una marca en el 100 %: así se ve cuánto
 * sobra (o falta). Verde hasta el 80 %, naranja hasta el 100 % y roja por encima; el porcentaje
 * se escribe siempre, para no depender solo del color.
 */
@Composable
private fun LoadBar(eco: Economy, modifier: Modifier = Modifier) {
    val occ = eco.occupancy
    val over = occ > 1.0
    val color = when {
        over -> Palette.Alert
        occ >= 0.8 -> Palette.Accent
        else -> Palette.Green
    }
    val fill by animateFloatAsState((occ / LOAD_FULL).toFloat().coerceIn(0f, 1f), tween(300), label = "load")
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val mark = Palette.Ink.copy(alpha = 0.45f)
    val caption = stringResource(R.string.hud_demand_capacity, Fmt.compact(eco.demand), Fmt.compact(eco.capacity))
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                caption,
                style = MaterialTheme.typography.labelSmall.merge(Tabular),
                color = Palette.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                Fmt.percent(occ),
                style = MaterialTheme.typography.labelMedium.merge(Tabular),
                fontWeight = FontWeight.Bold,
                color = if (over) Palette.Alert else Palette.Ink,
            )
        }
        Canvas(Modifier.fillMaxWidth().padding(top = 3.dp).height(8.dp)) {
            val r = CornerRadius(size.height / 2f)
            drawRoundRect(track, cornerRadius = r)
            if (fill > 0f) drawRoundRect(color, size = Size(size.width * fill, size.height), cornerRadius = r)
            val x = size.width / LOAD_FULL.toFloat()
            drawLine(mark, Offset(x, -2.dp.toPx()), Offset(x, size.height + 2.dp.toPx()), 2.dp.toPx())
        }
    }
}

/** La barra de carga llega hasta este múltiplo de la capacidad. */
private const val LOAD_FULL = 1.5

@Composable
private fun HudStat(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    tint: Color = Palette.Muted,
    description: String? = null,
    onClick: (() -> Unit)? = null,
) {
    // Al tocarla abre su pop-up; si no se toca, su descripción junta icono y texto igualmente.
    val base = if (onClick != null) modifier.infoClick(onClick) else modifier
    val m = if (description != null) base.semantics(mergeDescendants = onClick == null) { contentDescription = description } else base
    Row(m, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            text,
            style = MaterialTheme.typography.labelLarge.merge(Tabular),
            color = Palette.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
