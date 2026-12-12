package com.skiapp.ui

import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DownhillSkiing
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skiapp.R
import com.skiapp.data.GeneratorDef
import com.skiapp.data.LiftSlot
import com.skiapp.data.ServiceDef
import com.skiapp.data.SlopeSlot
import com.skiapp.data.UpgradeDef
import com.skiapp.data.ZoneDef
import com.skiapp.engine.Availability
import com.skiapp.engine.BuyMode
import com.skiapp.engine.CapacityKind
import com.skiapp.engine.CapacityOffer
import com.skiapp.engine.Economy
import com.skiapp.engine.Fmt
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
import com.skiapp.engine.Lifts
import com.skiapp.engine.Preview
import com.skiapp.engine.Purchase
import com.skiapp.engine.Unlocks
import com.skiapp.render.Palette
import com.skiapp.sound.Moment
import com.skiapp.ui.theme.Tabular

/** Pestañas del panel de compras. Las que tienen [key] aparecen cuando el juego las desvela. */
enum class ShopTab(val key: String?, @StringRes val label: Int, val icon: ImageVector, val hasModes: Boolean) {
    FLOW(null, R.string.tab_flow, Icons.Filled.Groups, true),
    LIFTS(Unlocks.TAB_LIFTS, R.string.tab_lifts, SkiIcons.Lift, false),
    SLOPES(Unlocks.TAB_SLOPES, R.string.tab_slopes, Icons.Filled.DownhillSkiing, true),
    SERVICES(Unlocks.TAB_SERVICES, R.string.tab_services, Icons.Filled.Storefront, true),
    UPGRADES(Unlocks.TAB_UPGRADES, R.string.tab_upgrades, Icons.Filled.AutoAwesome, false);

    fun isRevealed(s: GameState): Boolean = key == null || s.isRevealed(key)
}

/** La pestaña con la tarjeta de una compra de capacidad. */
val CapacityKind.tab: ShopTab
    get() = when (this) {
        CapacityKind.LIFT -> ShopTab.LIFTS
        CapacityKind.SLOPE -> ShopTab.SLOPES
        CapacityKind.UPGRADE -> ShopTab.UPGRADES
    }

/**
 * El alto de la lista del panel en una pantalla de [maxHeight]: fijo, para que cambiar de pestaña no
 * mueva la montaña. Un 30 % de la pantalla: se ven dos o tres tarjetas y la montaña se queda con la
 * mitad.
 */
fun shopListHeight(maxHeight: Dp): Dp = (maxHeight * 0.30f).coerceIn(170.dp, 280.dp)

/**
 * Lo que gana la montaña al plegar el panel (y pierde al desplegarlo): la lista, de [contentHeight],
 * y la raya de encima.
 */
fun panelRoom(contentHeight: Dp): Dp = contentHeight + DividerDefaults.Thickness

/**
 * Panel inferior plegable. Plegado solo muestra las pestañas (la montaña gana sitio);
 * desplegado, una línea de resumen con el selector ×1 / ×10 / Máx y la lista de tarjetas.
 * La tarjeta de [best] (la mejor opción para la capacidad) lleva la estrella. Con [focus], la lista
 * de su pestaña baja hasta esa tarjeta y avisa con [onFocused]. «Ingresos ahora» sale de
 * [previews], que no lo recalcula en cada tick.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopPanel(
    state: GameState,
    eco: Economy,
    tab: ShopTab,
    onTab: (ShopTab) -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    mode: BuyMode,
    onMode: (BuyMode) -> Unit,
    contentHeight: Dp,
    actions: GameActions,
    onBought: (Moment) -> Unit,
    modifier: Modifier = Modifier,
    best: CapacityOffer? = null,
    focus: CapacityOffer? = null,
    onFocused: () -> Unit = {},
    previews: PreviewCache = remember { PreviewCache() },
) {
    val tabs = ShopTab.entries.filter { it.isRevealed(state) }
    val current = if (tab in tabs) tab else ShopTab.FLOW
    // Pestañas ya vistas: las que aparezcan durante la partida llevan un punto de «nuevo».
    var seen by rememberSaveable { mutableStateOf(tabs.joinToString(",") { it.name }) }
    fun isNew(t: ShopTab) = t.name !in seen.split(',')

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = Palette.Card,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.navigationBarsPadding().animateContentSize(tween(250))) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShopTabs(
                    tabs = tabs,
                    current = current,
                    isNew = ::isNew,
                    onSelect = { t ->
                        if (isNew(t)) seen = "$seen,${t.name}"
                        onTab(t)
                        if (!expanded) onExpandedChange(true)
                    },
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onExpandedChange(!expanded) }) {
                    Icon(
                        if (expanded) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                        contentDescription = stringResource(if (expanded) R.string.panel_collapse else R.string.panel_expand),
                        tint = Palette.Muted,
                    )
                }
            }
            if (expanded) {
                // Lo que ocupan la raya y la lista es lo que dice [panelRoom].
                HorizontalDivider(thickness = DividerDefaults.Thickness, color = MaterialTheme.colorScheme.outlineVariant)
                Column(Modifier.fillMaxWidth().height(contentHeight)) {
                    TabHeader(current, state, eco, mode, onMode)
                    key(current) {
                        val list = rememberLazyListState()
                        val target = focus?.takeIf { it.kind.tab == current }
                        LaunchedEffect(target) {
                            if (target == null) return@LaunchedEffect
                            val i = itemIndex(current, state, target.id)
                            if (i >= 0) list.animateScrollToItem(i)
                            onFocused()
                        }
                        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(bottom = 8.dp)) {
                            when (current) {
                                ShopTab.FLOW -> flowItems(state, eco, mode, previews, actions, onBought)
                                ShopTab.LIFTS -> liftItems(state, eco, best, previews, actions, onBought)
                                ShopTab.SLOPES -> slopeItems(state, eco, mode, best, previews, actions, onBought)
                                ShopTab.SERVICES -> serviceItems(state, eco, mode, previews, actions, onBought)
                                ShopTab.UPGRADES -> upgradeItems(state, eco, best, previews, actions, onBought)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Pestañas con icono y nombre, cada una de un quinto del ancho: caben las cinco sin desplazarse
 * y no cambian de sitio al ir apareciendo. Las nuevas llevan un punto naranja hasta abrirlas.
 */
@Composable
private fun ShopTabs(
    tabs: List<ShopTab>,
    current: ShopTab,
    isNew: (ShopTab) -> Boolean,
    onSelect: (ShopTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val newLabel = stringResource(R.string.tab_new)
    BoxWithConstraints(modifier) {
        val width = maxWidth / ShopTab.entries.size
        // Cada pestaña tiene un quinto del ancho: la letra llega como mucho a 1,15×.
        CappedFontScale {
            Row(Modifier.selectableGroup()) {
                for (t in tabs) {
                    val selected = t == current
                    val fresh = isNew(t)
                    val color = if (selected) Palette.Ink else Palette.Muted
                    Column(
                        Modifier
                            .width(width)
                            .height(58.dp)
                            .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(t) })
                            .then(if (fresh) Modifier.semantics { stateDescription = newLabel } else Modifier),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box {
                            Icon(t.icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
                            if (fresh) {
                                Box(
                                    Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-2).dp)
                                        .size(9.dp).clip(CircleShape).background(Palette.Accent),
                                )
                            }
                        }
                        // En 360 dp, con el tope de 1,15×, «Remontes» no cabe: la etiqueta encoge lo justo.
                        val label = MaterialTheme.typography.labelMedium
                        Text(
                            stringResource(t.label),
                            style = label,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = color,
                            maxLines = 1,
                            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = label.fontSize, stepSize = 0.25.sp),
                        )
                        Box(
                            Modifier.padding(top = 3.dp).width(22.dp).height(3.dp).clip(RoundedCornerShape(2.dp))
                                .background(if (selected) Palette.Blue else Color.Transparent),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Resumen de la pestaña (lo que está en juego) y selector de cantidad si aplica. El selector tiene
 * un ancho fijo y el resumen va a su lado: los dos llegan como mucho a 1,15× de letra.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabHeader(tab: ShopTab, state: GameState, eco: Economy, mode: BuyMode, onMode: (BuyMode) -> Unit) =
    CappedFontScale { TabHeaderRow(tab, state, eco, mode, onMode) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabHeaderRow(tab: ShopTab, state: GameState, eco: Economy, mode: BuyMode, onMode: (BuyMode) -> Unit) {
    val summary = when (tab) {
        ShopTab.FLOW -> stringResource(R.string.summary_flow, Fmt.compact(eco.demand))
        ShopTab.LIFTS -> stringResource(R.string.summary_capacity, Fmt.compact(eco.liftCapacity))
        ShopTab.SLOPES -> stringResource(R.string.summary_capacity, Fmt.compact(eco.slopeCapacity))
        ShopTab.SERVICES -> stringResource(R.string.summary_services, Fmt.compact(eco.serviceSpend))
        ShopTab.UPGRADES -> stringResource(R.string.upgrades_bought, state.upgrades.size, state.station.upgrades.size)
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            summary,
            style = MaterialTheme.typography.labelMedium.merge(Tabular),
            color = Palette.Muted,
            maxLines = 2,
            modifier = Modifier.weight(1f),
        )
        if (tab.hasModes) {
            SingleChoiceSegmentedButtonRow(Modifier.width(168.dp)) {
                val labels = listOf(R.string.buy_x1, R.string.buy_x10, R.string.buy_max)
                BuyMode.entries.forEachIndexed { i, m ->
                    SegmentedButton(
                        selected = m == mode,
                        onClick = { onMode(m) },
                        shape = SegmentedButtonDefaults.itemShape(i, BuyMode.entries.size),
                        icon = {},
                        label = { Text(stringResource(labels[i]), style = MaterialTheme.typography.labelMedium) },
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------- Afluencia

private fun LazyListScope.flowItems(
    state: GameState,
    eco: Economy,
    mode: BuyMode,
    previews: PreviewCache,
    actions: GameActions,
    onBought: (Moment) -> Unit,
) {
    val defs = state.station.generators.filter { state.isRevealed(Unlocks.generatorKey(it.id)) }
    items(defs, key = { it.id }) { def -> GeneratorCard(state, eco, def, mode, previews, actions, onBought) }
    // Al principio solo hay una tarjeta: el hueco sirve para explicar cómo empezar.
    if (defs.size == 1) {
        item(key = "hint") {
            val hint = if (state.generatorCount(defs[0].id) == 0) {
                stringResource(R.string.hint_start, Fmt.money(defs[0].baseCost))
            } else {
                stringResource(R.string.hint_grow)
            }
            Text(
                hint,
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.Muted,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun GeneratorCard(
    state: GameState,
    eco: Economy,
    def: GeneratorDef,
    mode: BuyMode,
    previews: PreviewCache,
    actions: GameActions,
    onBought: (Moment) -> Unit,
) {
    val count = state.generatorCount(def.id)
    val q = GameEngine.quoteGenerator(state, def.id, mode)
    val gain = Preview.generatorGain(state, eco, def.id, q.quantity)
    val milestone = Preview.nextMilestone(count)
    OfferCard(
        icon = ContentNames.generatorIcon(def.id),
        tint = Palette.Blue,
        title = stringResource(ContentNames.generator(def.id)),
        badge = if (count > 0) stringResource(R.string.card_count, count) else null,
        effect = stringResource(R.string.effect_skiers, Fmt.compact(gain)),
        note = if (count == 0 || milestone == null) {
            stringResource(ContentNames.generatorDesc(def.id))
        } else {
            stringResource(R.string.milestone_next, milestone)
        },
        action = stringResource(R.string.action_buy),
        cost = q.cost,
        quantity = q.quantity,
        money = state.money,
        affordable = q.affordable,
        onBuy = { if (actions.buyGenerator(def.id, mode)) onBought(Moment.BUY_FLOW) },
        income = previews.incomeChange(state, eco, Purchase.Generator(def.id, mode)),
    )
}

// ---------------------------------------------------------------------------------- Remontes

/** La zona siguiente, si encabeza la lista de remontes (en cuanto se acerca su precio). */
private fun zoneCard(s: GameState): ZoneDef? = GameEngine.nextZone(s)?.takeIf { s.isRevealed(Unlocks.zoneKey(it.zone)) }

/** Los remontes de la lista: los de las zonas abiertas y, bloqueados, los de la siguiente. */
private fun liftSlots(s: GameState): List<LiftSlot> = s.station.map.lifts.filter { it.zone <= s.zone + 1 }

/** Las pistas de la lista, igual que los remontes. */
private fun slopeSlots(s: GameState): List<SlopeSlot> = s.station.map.slopes.filter { it.zone <= s.zone + 1 }

/** Las mejoras a la venta, de la más barata a la más cara. */
private fun visibleUpgrades(s: GameState): List<UpgradeDef> =
    s.station.upgrades.filter { GameEngine.upgradeVisible(s, it) }.sortedBy { it.cost }

/** Si [this] es la compra [id] de la clase [kind] (la de la estrella). */
private fun CapacityOffer?.isFor(kind: CapacityKind, id: String): Boolean = this != null && this.kind == kind && this.id == id

/** Posición de la tarjeta [id] en la lista de [tab]; -1 si no está. */
private fun itemIndex(tab: ShopTab, s: GameState, id: String): Int = when (tab) {
    ShopTab.LIFTS -> liftSlots(s).indexOfFirst { it.id == id }.let { if (it < 0) -1 else it + (if (zoneCard(s) != null) 1 else 0) }
    ShopTab.SLOPES -> slopeSlots(s).indexOfFirst { it.id == id }
    ShopTab.UPGRADES -> visibleUpgrades(s).indexOfFirst { it.id == id }
    ShopTab.FLOW, ShopTab.SERVICES -> -1
}

private fun LazyListScope.liftItems(
    state: GameState,
    eco: Economy,
    best: CapacityOffer?,
    previews: PreviewCache,
    actions: GameActions,
    onBought: (Moment) -> Unit,
) {
    zoneCard(state)?.let { next -> item(key = "zone") { ZoneCard(state, eco, next, previews, actions, onBought) } }
    items(liftSlots(state), key = { it.id }) { slot ->
        LiftCard(state, eco, slot, best.isFor(CapacityKind.LIFT, slot.id), previews, actions, onBought)
    }
}

@Composable
private fun LiftCard(
    state: GameState,
    eco: Economy,
    slot: LiftSlot,
    best: Boolean,
    previews: PreviewCache,
    actions: GameActions,
    onBought: (Moment) -> Unit,
) {
    val level = state.liftLevel(slot.id)
    val availability = GameEngine.liftAvailability(state, slot.id)
    val q = GameEngine.quoteLift(state, slot.id)
    val (capNow, capNext) = Preview.liftCapacity(state, eco, slot.id)
    val name = stringResource(ContentNames.lift(slot.id))
    val st = state.station
    val nextType = liftTypeName(st, Lifts.typeIndex(slot, level + 1))
    val note = when (availability) {
        Availability.ZONE_LOCKED -> stringResource(R.string.requires_zone, stringResource(ContentNames.zone(st, slot.zone)))
        Availability.NEEDS_LIFT ->
            stringResource(R.string.requires_lift, stringResource(ContentNames.lift(slot.requiresLift ?: slot.id)))
        Availability.OK -> if (level > 0) {
            stringResource(R.string.effect_upgrade_to, nextType)
        } else {
            var n = nextType
            if (state.slopeLevel(slot.mainSlope) == 0) {
                n = stringResource(R.string.note_join, n, stringResource(R.string.includes_slope, stringResource(ContentNames.slope(slot.mainSlope))))
            }
            val variety = Preview.liftVarietyGain(state, slot.id)
            if (variety > 0) n = stringResource(R.string.note_join, n, stringResource(R.string.variety_new, Fmt.percent(variety)))
            n
        }
    }
    OfferCard(
        icon = SkiIcons.Lift,
        tint = Palette.Cable,
        title = if (level > 0) stringResource(R.string.lift_title, name, liftTypeName(st, Lifts.typeIndex(slot, level))) else name,
        badge = if (level > 0) stringResource(R.string.card_level, level) else stringResource(R.string.not_built),
        effect = if (level > 0) {
            stringResource(R.string.effect_capacity, Fmt.compact(capNow), Fmt.compact(capNext))
        } else {
            stringResource(R.string.effect_capacity_new, Fmt.compact(capNext))
        },
        note = note,
        action = stringResource(if (level > 0) R.string.action_upgrade else R.string.action_build),
        cost = q.cost,
        quantity = 1,
        money = state.money,
        affordable = q.affordable,
        locked = availability != Availability.OK,
        onBuy = { if (actions.buyLift(slot.id)) onBought(Moment.LIFT) },
        best = best,
        income = if (availability == Availability.OK) previews.incomeChange(state, eco, Purchase.Lift(slot.id)) else null,
    )
}

@Composable
private fun ZoneCard(state: GameState, eco: Economy, next: ZoneDef, previews: PreviewCache, actions: GameActions, onBought: (Moment) -> Unit) {
    val current = state.station.zone(state.zone)
    OfferCard(
        icon = Icons.Filled.Landscape,
        tint = Palette.Blue,
        title = stringResource(R.string.zone_card_title, stringResource(ContentNames.zone(state.station, next.zone))),
        badge = null,
        effect = stringResource(R.string.zone_card_desc, Fmt.compact(next.priceMult / current.priceMult)),
        note = stringResource(
            R.string.zone_card_ticket,
            Fmt.money(eco.ticketPrice),
            Fmt.money(eco.ticketPrice / current.priceMult * next.priceMult),
        ),
        action = stringResource(R.string.action_unlock_zone),
        cost = next.unlockCost,
        quantity = 1,
        money = state.money,
        affordable = state.money >= next.unlockCost,
        onBuy = { if (actions.unlockZone()) onBought(Moment.OPEN) },
        income = previews.incomeChange(state, eco, Purchase.Zone),
    )
}

// ---------------------------------------------------------------------------------- Pistas

private fun LazyListScope.slopeItems(
    state: GameState,
    eco: Economy,
    mode: BuyMode,
    best: CapacityOffer?,
    previews: PreviewCache,
    actions: GameActions,
    onBought: (Moment) -> Unit,
) {
    items(slopeSlots(state), key = { it.id }) { slot ->
        SlopeCard(state, eco, slot, mode, best.isFor(CapacityKind.SLOPE, slot.id), previews, actions, onBought)
    }
}

@Composable
private fun SlopeCard(
    state: GameState,
    eco: Economy,
    slot: SlopeSlot,
    mode: BuyMode,
    best: Boolean,
    previews: PreviewCache,
    actions: GameActions,
    onBought: (Moment) -> Unit,
) {
    val level = state.slopeLevel(slot.id)
    val availability = GameEngine.slopeAvailability(state, slot.id)
    val q = GameEngine.quoteSlope(state, slot.id, mode)
    val (capNow, capNext) = Preview.slopeCapacity(state, eco, slot.id, q.quantity)
    val difficulty = stringResource(ContentNames.difficulty(slot.difficulty))
    val note = when (availability) {
        Availability.ZONE_LOCKED -> stringResource(
            R.string.note_join, difficulty,
            stringResource(R.string.requires_zone, stringResource(ContentNames.zone(state.station, slot.zone))),
        )
        Availability.NEEDS_LIFT -> {
            val lift = state.station.map.liftReaching(slot.fromNode)
            val liftName = if (lift != null) stringResource(ContentNames.lift(lift.id)) else ""
            stringResource(R.string.note_join, difficulty, stringResource(R.string.requires_lift, liftName))
        }
        Availability.OK -> {
            val variety = Preview.varietyGain(state, slot)
            if (variety > 0) stringResource(R.string.note_join, difficulty, stringResource(R.string.variety_new, Fmt.percent(variety))) else difficulty
        }
    }
    OfferCard(
        icon = Icons.Filled.DownhillSkiing,
        tint = Palette.difficulty(slot.difficulty),
        title = stringResource(ContentNames.slope(slot.id)),
        badge = if (level > 0) stringResource(R.string.card_level, level) else stringResource(R.string.closed),
        effect = if (level > 0) {
            stringResource(R.string.effect_capacity, Fmt.compact(capNow), Fmt.compact(capNext))
        } else {
            stringResource(R.string.effect_capacity_new, Fmt.compact(capNext))
        },
        note = note,
        action = stringResource(if (level > 0) R.string.action_upgrade else R.string.action_open),
        cost = q.cost,
        quantity = q.quantity,
        money = state.money,
        affordable = q.affordable,
        locked = availability != Availability.OK,
        onBuy = { if (actions.buySlope(slot.id, mode)) onBought(Moment.BUY_SLOPES) },
        best = best,
        income = if (availability == Availability.OK) previews.incomeChange(state, eco, Purchase.Slope(slot.id, mode)) else null,
    )
}

// ---------------------------------------------------------------------------------- Servicios

private fun LazyListScope.serviceItems(
    state: GameState,
    eco: Economy,
    mode: BuyMode,
    previews: PreviewCache,
    actions: GameActions,
    onBought: (Moment) -> Unit,
) {
    val defs = state.station.services.filter { state.isRevealed(Unlocks.serviceKey(it.id)) }
    items(defs, key = { it.id }) { def -> ServiceCard(state, eco, def, mode, previews, actions, onBought) }
}

@Composable
private fun ServiceCard(
    state: GameState,
    eco: Economy,
    def: ServiceDef,
    mode: BuyMode,
    previews: PreviewCache,
    actions: GameActions,
    onBought: (Moment) -> Unit,
) {
    val count = state.serviceCount(def.id)
    val q = GameEngine.quoteService(state, def.id, mode)
    val available = GameEngine.serviceAvailable(state, def.id)
    OfferCard(
        icon = ContentNames.serviceIcon(def.id),
        tint = Palette.AccentText,
        title = stringResource(ContentNames.service(def.id)),
        badge = if (count > 0) stringResource(R.string.card_count, count) else null,
        effect = stringResource(R.string.effect_spend, Fmt.compact(Preview.serviceGain(state, eco, def.id, q.quantity))),
        note = if (available) {
            stringResource(ContentNames.serviceDesc(def.id))
        } else {
            stringResource(R.string.requires_zone, stringResource(ContentNames.zone(state.station, def.zone)))
        },
        action = stringResource(R.string.action_buy),
        cost = q.cost,
        quantity = q.quantity,
        money = state.money,
        affordable = q.affordable,
        locked = !available,
        onBuy = { if (actions.buyService(def.id, mode)) onBought(Moment.BUY_SERVICES) },
        income = if (available) previews.incomeChange(state, eco, Purchase.Service(def.id, mode)) else null,
    )
}

// ---------------------------------------------------------------------------------- Mejoras

private fun LazyListScope.upgradeItems(
    state: GameState,
    eco: Economy,
    best: CapacityOffer?,
    previews: PreviewCache,
    actions: GameActions,
    onBought: (Moment) -> Unit,
) {
    val visible = visibleUpgrades(state)
    if (visible.isEmpty()) {
        item {
            Text(
                stringResource(R.string.upgrades_none),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.Muted,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
    items(visible, key = { it.id }) { def ->
        UpgradeCard(state, eco, def, best.isFor(CapacityKind.UPGRADE, def.id), previews, actions, onBought)
    }
}

@Composable
private fun UpgradeCard(
    state: GameState,
    eco: Economy,
    def: UpgradeDef,
    best: Boolean,
    previews: PreviewCache,
    actions: GameActions,
    onBought: (Moment) -> Unit,
) {
    val cost = GameEngine.upgradeCost(state, def)
    OfferCard(
        icon = upgradeIcon(def),
        tint = Palette.AccentText,
        title = stringResource(ContentNames.upgrade(def.id)),
        badge = null,
        effect = upgradeEffect(def),
        note = null,
        action = stringResource(R.string.action_buy),
        cost = cost,
        quantity = 1,
        money = state.money,
        affordable = state.money >= cost,
        onBuy = { if (actions.buyUpgrade(def.id)) onBought(Moment.BUY_UPGRADES) },
        best = best,
        income = previews.incomeChange(state, eco, Purchase.Upgrade(def.id)),
    )
}
