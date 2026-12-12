package com.skiapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DownhillSkiing
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.skiapp.R
import com.skiapp.engine.Availability
import com.skiapp.engine.BuyMode
import com.skiapp.engine.Bottleneck
import com.skiapp.engine.CapacityKind
import com.skiapp.engine.CapacityOffer
import com.skiapp.engine.Economy
import com.skiapp.engine.Fmt
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
import com.skiapp.engine.Lifts
import com.skiapp.engine.Preview
import com.skiapp.engine.Services
import com.skiapp.render.Geo
import com.skiapp.render.Palette
import com.skiapp.render.Selection
import com.skiapp.render.SkierSim
import com.skiapp.sound.Moment
import com.skiapp.ui.theme.Tabular

/**
 * Ficha de un elemento tocado en la montaña: qué es, cómo va y el botón para mejorarlo.
 * Se queda abierta tras comprar, para ver el cambio (salvo al abrir una zona: ahí la cámara manda).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailSheet(
    selection: Selection,
    state: GameState,
    eco: Economy,
    sim: SkierSim?,
    actions: GameActions,
    onBought: (Moment) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = Palette.Card) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
        ) {
            when (selection) {
                is Selection.Lift -> LiftDetail(selection.id, state, eco, sim, actions, onBought)
                is Selection.Slope -> SlopeDetail(selection.id, state, eco, actions, onBought)
                is Selection.Service -> ServiceDetail(selection.id, state, eco, actions, onBought)
                is Selection.Zone -> ZoneDetail(selection.zone, state, eco, actions, onBought, onDismiss)
                // La Taquilla no tiene ficha: tocarla siempre vende.
                Selection.TicketOffice -> Unit
            }
        }
    }
}

// ---------------------------------------------------------------------------------- Fichas

@Composable
private fun LiftDetail(id: String, state: GameState, eco: Economy, sim: SkierSim?, actions: GameActions, onBought: (Moment) -> Unit) {
    val st = state.station
    val slot = st.map.lift(id)
    val level = state.liftLevel(id)
    val availability = GameEngine.liftAvailability(state, id)
    val q = GameEngine.quoteLift(state, id)
    val (capNow, capNext) = Preview.liftCapacity(state, eco, id)
    val subtitle = if (level > 0) {
        stringResource(R.string.note_join, liftTypeName(st, Lifts.typeIndex(slot, level)), stringResource(R.string.card_level, level))
    } else {
        stringResource(R.string.not_built)
    }
    Header(SkiIcons.Lift, Palette.Cable, stringResource(ContentNames.lift(id)), subtitle)
    Description(stringResource(R.string.detail_lift_desc))
    if (level > 0) {
        InfoRow(stringResource(R.string.detail_capacity), stringResource(R.string.skiers_per_min, Fmt.compact(capNow)))
        val busy = eco.bottleneck == Bottleneck.LIFTS
        InfoRow(
            stringResource(R.string.detail_status),
            stringResource(if (busy) R.string.lift_status_busy else R.string.lift_status_ok),
            if (busy) Palette.Alert else Palette.Green,
        )
        if (sim != null) {
            val i = Geo.of(st.map).lifts.indexOfFirst { it.slot.id == id }
            if (i >= 0) {
                // Se relee en cada recomposición (el estado cambia en cada tick).
                val waiting = sim.queueLen[i] * sim.scale
                InfoRow(
                    stringResource(R.string.detail_queue),
                    pluralStringResource(R.plurals.detail_queue_value, waiting.toInt(), Fmt.whole(waiting)),
                )
            }
        }
    }
    var next = stringResource(
        R.string.note_join, liftTypeName(st, Lifts.typeIndex(slot, level + 1)),
        stringResource(R.string.skiers_per_min, Fmt.compact(capNext)),
    )
    if (level == 0 && state.slopeLevel(slot.mainSlope) == 0) {
        next = stringResource(R.string.note_join, next, stringResource(R.string.includes_slope, stringResource(ContentNames.slope(slot.mainSlope))))
    }
    InfoRow(stringResource(R.string.detail_next), next)
    StationCapacityRow(Preview.capacityOffer(state, eco, CapacityKind.LIFT, id))
    val blocked = when (availability) {
        Availability.ZONE_LOCKED -> stringResource(R.string.requires_zone, stringResource(ContentNames.zone(st, slot.zone)))
        Availability.NEEDS_LIFT -> stringResource(R.string.requires_lift, stringResource(ContentNames.lift(slot.requiresLift ?: id)))
        Availability.OK -> null
    }
    SheetAction(
        label = stringResource(if (level > 0) R.string.action_upgrade else R.string.action_build),
        cost = q.cost,
        money = state.money,
        enabled = q.affordable && blocked == null,
        blockedReason = blocked,
        onClick = { if (actions.buyLift(id)) onBought(Moment.LIFT) },
    )
}

@Composable
private fun SlopeDetail(id: String, state: GameState, eco: Economy, actions: GameActions, onBought: (Moment) -> Unit) {
    val st = state.station
    val slot = st.map.slope(id)
    val level = state.slopeLevel(id)
    val availability = GameEngine.slopeAvailability(state, id)
    val q = GameEngine.quoteSlope(state, id, BuyMode.ONE)
    val (capNow, capNext) = Preview.slopeCapacity(state, eco, id, 1)
    val difficulty = stringResource(ContentNames.difficulty(slot.difficulty))
    val subtitle = if (level > 0) {
        stringResource(R.string.note_join, difficulty, stringResource(R.string.card_level, level))
    } else {
        stringResource(R.string.note_join, difficulty, stringResource(R.string.closed))
    }
    Header(Icons.Filled.DownhillSkiing, Palette.difficulty(slot.difficulty), stringResource(ContentNames.slope(id)), subtitle)
    Description(stringResource(R.string.detail_slope_desc))
    if (level > 0) {
        InfoRow(stringResource(R.string.detail_capacity), stringResource(R.string.skiers_per_min, Fmt.compact(capNow)))
        val busy = eco.bottleneck == Bottleneck.SLOPES
        InfoRow(
            stringResource(R.string.detail_status),
            stringResource(if (busy) R.string.detail_saturated else R.string.detail_fluid),
            if (busy) Palette.Alert else Palette.Green,
        )
    }
    var next = stringResource(
        R.string.note_join, stringResource(R.string.card_level, level + 1),
        stringResource(R.string.skiers_per_min, Fmt.compact(capNext)),
    )
    val variety = Preview.varietyGain(state, slot)
    if (variety > 0) next = stringResource(R.string.note_join, next, stringResource(R.string.variety_new, Fmt.percent(variety)))
    InfoRow(stringResource(R.string.detail_next), next)
    StationCapacityRow(Preview.capacityOffer(state, eco, CapacityKind.SLOPE, id, BuyMode.ONE))
    val blocked = when (availability) {
        Availability.ZONE_LOCKED -> stringResource(R.string.requires_zone, stringResource(ContentNames.zone(st, slot.zone)))
        Availability.NEEDS_LIFT -> {
            val lift = st.map.liftReaching(slot.fromNode)
            stringResource(R.string.requires_lift, if (lift != null) stringResource(ContentNames.lift(lift.id)) else "")
        }
        Availability.OK -> null
    }
    SheetAction(
        label = stringResource(if (level > 0) R.string.action_upgrade else R.string.action_open),
        cost = q.cost,
        money = state.money,
        enabled = q.affordable && blocked == null,
        blockedReason = blocked,
        onClick = { if (actions.buySlope(id, BuyMode.ONE)) onBought(Moment.BUY_SLOPES) },
    )
}

@Composable
private fun ServiceDetail(id: String, state: GameState, eco: Economy, actions: GameActions, onBought: (Moment) -> Unit) {
    val def = state.station.service(id)
    val count = state.serviceCount(id)
    val q = GameEngine.quoteService(state, id, BuyMode.ONE)
    Header(
        ContentNames.serviceIcon(id), Palette.AccentText, stringResource(ContentNames.service(id)),
        stringResource(R.string.card_count, count),
    )
    Description(stringResource(ContentNames.serviceDesc(id)))
    InfoRow(stringResource(R.string.detail_spend), stringResource(R.string.per_skier, Fmt.compact(Services.spend(def, count, eco.modifiers) * eco.priceMult)))
    InfoRow(stringResource(R.string.detail_next), stringResource(R.string.effect_spend, Fmt.compact(Preview.serviceGain(state, eco, id, 1))))
    SheetAction(
        label = stringResource(R.string.action_buy),
        cost = q.cost,
        money = state.money,
        enabled = q.affordable && GameEngine.serviceAvailable(state, id),
        blockedReason = null,
        onClick = { if (actions.buyService(id, BuyMode.ONE)) onBought(Moment.BUY_SERVICES) },
    )
}

@Composable
private fun ZoneDetail(zone: Int, state: GameState, eco: Economy, actions: GameActions, onBought: (Moment) -> Unit, onDismiss: () -> Unit) {
    val st = state.station
    val def = st.zone(zone)
    val current = st.zone(state.zone)
    val newTicket = eco.ticketPrice / current.priceMult * def.priceMult
    Header(Icons.Filled.Landscape, Palette.Blue, stringResource(ContentNames.zone(st, zone)), null)
    Description(stringResource(R.string.zone_card_desc, Fmt.compact(def.priceMult / current.priceMult)))
    InfoRow(stringResource(R.string.detail_zone_cost), Fmt.money(def.unlockCost))
    InfoRow(stringResource(R.string.detail_zone_ticket), stringResource(R.string.detail_change, Fmt.money(eco.ticketPrice), Fmt.money(newTicket)))
    InfoRow(stringResource(R.string.detail_zone_new), st.map.lifts.count { it.zone == zone }.toString())
    val reachable = zone == state.zone + 1
    SheetAction(
        label = stringResource(R.string.action_unlock_zone),
        cost = def.unlockCost,
        money = state.money,
        enabled = reachable && state.money >= def.unlockCost,
        blockedReason = if (reachable) null else stringResource(R.string.requires_zone, stringResource(ContentNames.zone(st, zone - 1))),
        onClick = {
            if (actions.unlockZone()) {
                onBought(Moment.OPEN)
                onDismiss()
            }
        },
    )
}

// ---------------------------------------------------------------------------------- Piezas

@Composable
private fun Header(icon: ImageVector, tint: Color, title: String, subtitle: String?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Palette.Ink)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
        }
    }
}

@Composable
private fun Description(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = Palette.Muted,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
}

/** Fila «etiqueta … valor» con separador; también la usan los ajustes. */
@Composable
internal fun InfoRow(label: String, value: String, valueColor: Color = Palette.Ink) {
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 40.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // La cifra se mide primero y la etiqueta se queda el resto: con la letra grande, la que pasa a dos
            // líneas es la etiqueta, no la cifra.
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.Muted, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(16.dp))
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium.merge(Tabular),
                fontWeight = FontWeight.SemiBold,
                color = valueColor,
                textAlign = TextAlign.End,
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    }
}

/**
 * Cuánto sube la capacidad de la estación la compra de la ficha, como en las tarjetas: en verde si
 * la sube, en gris si sobra ese lado. Nada si ahora no se puede comprar.
 */
@Composable
private fun StationCapacityRow(offer: CapacityOffer?) {
    if (offer == null) return
    val up = offer.gain > Preview.MIN_GAIN
    InfoRow(stringResource(R.string.detail_station_capacity), Fmt.gain(offer.gain), if (up) Palette.GreenText else Palette.Muted)
}

/** Barra de progreso hasta poder pagarlo y botón ancho «Mejorar · 120 €». */
@Composable
private fun SheetAction(label: String, cost: Double, money: Double, enabled: Boolean, blockedReason: String?, onClick: () -> Unit) {
    Column(Modifier.padding(top = 16.dp)) {
        if (blockedReason != null) {
            Text(blockedReason, style = MaterialTheme.typography.bodyMedium, color = Palette.Alert, modifier = Modifier.padding(bottom = 8.dp))
        } else {
            LinearProgressIndicator(
                progress = { if (cost <= 0.0) 1f else (money / cost).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = Palette.Accent,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            Spacer(Modifier.height(10.dp))
        }
        Button(
            onClick = onClick,
            enabled = enabled,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Palette.Accent,
                contentColor = Palette.Ink,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                disabledContentColor = Palette.Muted,
            ),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(
                stringResource(R.string.detail_button, label, Fmt.money(cost)),
                style = MaterialTheme.typography.titleSmall.merge(Tabular),
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
