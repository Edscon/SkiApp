package com.skiapp.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.skiapp.R
import com.skiapp.data.Balance
import com.skiapp.engine.Bottleneck
import com.skiapp.engine.Economy
import com.skiapp.engine.Fmt
import com.skiapp.engine.GameState
import com.skiapp.render.Palette
import com.skiapp.ui.theme.Tabular

/** Las cifras del HUD que explican su pop-up al tocarlas. */
enum class HudInfo { MONEY, SKIERS, REPUTATION }

/**
 * Pop-up de una cifra del HUD (el dinero, los esquiadores o la estrella): qué es, su valor exacto
 * y de dónde sale, con los números del momento. Son las cuentas de [Economy], factor a factor;
 * `EconomyTest` comprueba que dan justo lo que enseña el HUD.
 */
@Composable
fun HudInfoDialog(info: HudInfo, state: GameState, eco: Economy, onDismiss: () -> Unit) {
    val (icon, title) = when (info) {
        HudInfo.MONEY -> Icons.Filled.Payments to R.string.info_money_title
        HudInfo.SKIERS -> Icons.Filled.Groups to R.string.info_skiers_title
        HudInfo.REPUTATION -> Icons.Filled.Star to R.string.info_rep_title
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        icon = { Icon(icon, contentDescription = null, tint = if (info == HudInfo.REPUTATION) Palette.Accent else Palette.Muted) },
        title = { Text(stringResource(title), color = Palette.Ink) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                when (info) {
                    HudInfo.MONEY -> MoneyInfo(state, eco)
                    HudInfo.SKIERS -> SkiersInfo(state, eco)
                    HudInfo.REPUTATION -> ReputationInfo(state, eco)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.close), color = Palette.Blue)
            }
        },
    )
}

/** Dinero: la cifra exacta y los ingresos por segundo, factor a factor; y lo que da un toque. */
@Composable
private fun MoneyInfo(state: GameState, eco: Economy) {
    val m = eco.modifiers
    Headline(stringResource(R.string.info_money_value, Fmt.exact(state.money)))
    Body(stringResource(R.string.info_money_body))
    InfoRow(stringResource(R.string.info_served), skiers(eco.served))
    InfoRow(stringResource(R.string.info_ticket), euros(eco.ticketPrice))
    InfoRow(
        stringResource(R.string.info_services),
        stringResource(R.string.info_services_value, Fmt.exact(eco.serviceSpend), Fmt.percent(eco.satisfaction)),
    )
    if (m.permanentBonus != 1.0) InfoRow(stringResource(R.string.info_permanent), Fmt.factor(m.permanentBonus))
    if (m.snowMult != 1.0) InfoRow(stringResource(R.string.info_snow), Fmt.factor(m.snowMult))
    if (m.turboMult != 1.0) InfoRow(stringResource(R.string.info_turbo), Fmt.factor(m.turboMult))
    if (m.purchaseMult != 1.0) InfoRow(stringResource(R.string.info_double), Fmt.factor(m.purchaseMult))
    InfoRow(
        stringResource(R.string.info_income),
        stringResource(R.string.info_income_value, Fmt.exact(eco.incomePerSecond)),
        Palette.AccentText,
    )
    Note(stringResource(R.string.info_income_formula))
    InfoRow(stringResource(R.string.info_tap), euros(eco.clickValue))
}

/** Esquiadores: la demanda, factor a factor, y la capacidad; se quedan con la menor. */
@Composable
private fun SkiersInfo(state: GameState, eco: Economy) {
    Headline(skiers(eco.served))
    Body(stringResource(R.string.info_skiers_body))
    InfoRow(stringResource(R.string.info_inflow), skiers(eco.baseDemand))
    InfoRow(stringResource(R.string.info_rep_mult, Fmt.oneDecimal(state.reputation)), Fmt.factor(eco.reputationMult))
    InfoRow(pluralStringResource(R.plurals.info_variety, eco.varietyColors, eco.varietyColors), Fmt.factor(eco.varietyMult))
    if (eco.demandMult != 1.0) InfoRow(stringResource(R.string.info_demand_upgrades), Fmt.factor(eco.demandMult))
    InfoRow(stringResource(R.string.info_demand), skiers(eco.demand))
    InfoRow(stringResource(R.string.info_lifts), skiers(eco.liftCapacity))
    InfoRow(stringResource(R.string.info_slopes), skiers(eco.slopeCapacity))
    InfoRow(stringResource(R.string.info_capacity), skiers(eco.capacity), Palette.AccentText)
    Note(stringResource(R.string.info_skiers_formula))
    val tip = when (eco.bottleneck) {
        Bottleneck.NONE -> R.string.info_skiers_room
        Bottleneck.LIFTS -> R.string.info_skiers_lifts
        Bottleneck.SLOPES -> R.string.info_skiers_slopes
    }
    Body(stringResource(tip))
}

/** Reputación: cuánto multiplica ahora, la satisfacción que la mueve y hacia dónde va. */
@Composable
private fun ReputationInfo(state: GameState, eco: Economy) {
    val m = eco.modifiers
    Headline(stringResource(R.string.info_rep_value, Fmt.fixed(state.reputation, 2)))
    Body(
        stringResource(
            R.string.info_rep_body,
            Fmt.factor(Balance.REP_MULT_MIN),
            Fmt.factor((Balance.REP_MULT_MIN + Balance.REP_MULT_MAX) / 2.0),
            Fmt.oneDecimal(Balance.REP_MAX / 2.0),
            Fmt.factor(Balance.REP_MULT_MAX),
            Fmt.compact(Balance.REP_MAX),
        ),
    )
    val tolerance = m.queueTolerance
    InfoRow(stringResource(R.string.info_rep_now), Fmt.factor(eco.reputationMult))
    InfoRow(stringResource(R.string.info_load), Fmt.percent(eco.occupancy))
    if (tolerance != 1.0) {
        InfoRow(stringResource(R.string.info_tolerance), stringResource(R.string.info_tolerance_value, Fmt.percent(tolerance - 1.0)))
    }
    if (m.satisfactionFloor > 0.0) InfoRow(stringResource(R.string.info_floor), Fmt.percent(m.satisfactionFloor))
    InfoRow(stringResource(R.string.info_satisfaction), Fmt.percent(eco.satisfaction))
    InfoRow(
        stringResource(R.string.info_rep_target),
        stringResource(R.string.info_rep_target_value, Fmt.fixed(eco.satisfaction * Balance.REP_MAX, 2)),
        Palette.AccentText,
    )
    // Con la Megafonía (o las Colas VIP) aguantan más cola antes de quejarse: la nota lo dice.
    Note(
        if (tolerance == 1.0) stringResource(R.string.info_rep_formula)
        else stringResource(R.string.info_rep_formula_tolerance, Fmt.percent(tolerance), Fmt.exact(tolerance)),
    )
    Body(stringResource(R.string.info_rep_tip))
}

@Composable
private fun skiers(perMinute: Double): String = stringResource(R.string.info_skiers_value, Fmt.exact(perMinute))

@Composable
private fun euros(value: Double): String = stringResource(R.string.info_money_value, Fmt.exact(value))

/** La cifra exacta, en grande. */
@Composable
private fun Headline(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.headlineSmall.merge(Tabular),
        fontWeight = FontWeight.Bold,
        color = Palette.Ink,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun Body(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = Palette.Ink,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
    )
}

/** La cuenta, en pequeño, bajo las filas de las que sale. */
@Composable
private fun Note(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = Palette.Muted,
        modifier = Modifier.padding(top = 6.dp, bottom = 6.dp),
    )
}
