package com.skiapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.skiapp.R
import com.skiapp.data.AchievementDef
import com.skiapp.data.Balance
import com.skiapp.data.PerkDef
import com.skiapp.data.StationDef
import com.skiapp.data.Stations
import com.skiapp.engine.Achievements
import com.skiapp.engine.Economy
import com.skiapp.engine.Fmt
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
import com.skiapp.engine.Progress
import com.skiapp.render.Palette
import com.skiapp.sound.Moment
import com.skiapp.ui.theme.Tabular
import kotlin.math.floor
import kotlin.math.roundToInt

/** ¿Hay algo nuevo en la hoja Progreso? (cerrar la temporada, una ventaja que se puede comprar o logros sin ver). */
fun progressHasNews(s: GameState): Boolean {
    val p = s.progress
    return GameEngine.canCloseSeason(s) || p.achievements.size > p.achievementsSeen ||
        Balance.perks.any { !p.hasPerk(it.id) && it.cost <= p.crystals }
}

/**
 * Hoja «Progreso»: los Cristales y su bonus, cerrar la temporada, estrenar la Gran Estación, los
 * logros, la tienda de ventajas, «Comprar» (la tienda con dinero real) y los récords. Todo lo que se
 * conserva entre temporadas vive aquí. Con [focusShop] (el «Ver» de la oferta) se abre en «Comprar».
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressSheet(
    state: GameState,
    eco: Economy,
    actions: GameActions,
    onBought: (Moment) -> Unit,
    onDismiss: () -> Unit,
    adReady: Boolean = false,
    watch: (onReward: () -> Unit) -> Unit = {},
    shop: ShopUi = ShopUi(),
    focusShop: Boolean = false,
    onBuyProduct: (String) -> Unit = {},
) {
    // Mientras la hoja está abierta, los logros (también los que lleguen) ya están vistos.
    LaunchedEffect(state.progress.achievements.size) { actions.markAchievementsSeen() }
    var confirmClose by rememberSaveable { mutableStateOf(false) }
    var confirmMove by rememberSaveable { mutableStateOf(false) }
    val next = Stations.next(state.progress.station)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scroll = rememberScrollState()
    // Dónde empieza «Comprar» en la lista; con [focusShop], se baja hasta ahí una vez.
    var shopTop by remember { mutableIntStateOf(-1) }
    var focused by rememberSaveable { mutableStateOf(!focusShop) }
    LaunchedEffect(shopTop) {
        if (!focused && shopTop >= 0) {
            scroll.scrollTo(shopTop)
            focused = true
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = Palette.Card) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(scroll)
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
        ) {
            CrystalHeader(state.progress)
            SectionTitle(stringResource(R.string.season_title, state.progress.seasons + 1))
            SeasonSection(state, onClose = { confirmClose = true })
            if (next != null) {
                SectionTitle(stringResource(R.string.great_title))
                NextStationSection(state, next, onMove = { confirmMove = true })
            }
            SectionTitle(stringResource(R.string.achievements_title, state.progress.achievements.size, Balance.achievements.size))
            AchievementsSection(state, eco)
            SectionTitle(stringResource(R.string.shop_title))
            Text(stringResource(R.string.shop_desc), style = MaterialTheme.typography.bodySmall, color = Palette.Muted)
            for (def in Balance.perks) PerkRow(def, state, onBuy = { if (actions.buyPerk(def.id)) onBought(Moment.BUY_PERK) })
            Column(Modifier.onPlaced { shopTop = it.positionInParent().y.roundToInt() }) {
                SectionTitle(stringResource(R.string.buy_title))
                BuySection(state, shop, onBuy = onBuyProduct, onRestore = actions::restorePurchases)
            }
            SectionTitle(stringResource(R.string.records_title))
            Records(state.progress)
        }
    }
    if (confirmMove) {
        MoveDialog(
            crystals = GameEngine.seasonCrystals(state),
            adCrystals = if (adReady) GameEngine.seasonCrystals(state, adBonus = true) else null,
            onConfirm = {
                confirmMove = false
                if (actions.moveToNextStation()) onBought(Moment.OPEN)
            },
            onAd = {
                watch {
                    if (actions.moveToNextStation(adBonus = true)) {
                        confirmMove = false
                        onBought(Moment.OPEN)
                    }
                }
            },
            onDismiss = { confirmMove = false },
        )
    }
    if (confirmClose) {
        CloseSeasonDialog(
            crystals = GameEngine.seasonCrystals(state),
            adCrystals = if (adReady) GameEngine.seasonCrystals(state, adBonus = true) else null,
            onConfirm = {
                confirmClose = false
                if (actions.closeSeason()) onBought(Moment.OPEN)
            },
            onAd = {
                watch {
                    if (actions.closeSeason(adBonus = true)) {
                        confirmClose = false
                        onBought(Moment.OPEN)
                    }
                }
            },
            onDismiss = { confirmClose = false },
        )
    }
}

@Composable
private fun CrystalHeader(p: Progress) {
    val count = pluralStringResource(R.plurals.crystals, p.crystals.toQuantity(), Fmt.whole(p.crystals.toDouble()))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(Palette.Blue.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(SkiIcons.Crystal, contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(count, style = MaterialTheme.typography.headlineSmall.merge(Tabular), fontWeight = FontWeight.Bold, color = Palette.Ink)
            Text(
                stringResource(R.string.crystal_bonus, Fmt.percent(p.incomeBonus)),
                style = MaterialTheme.typography.bodyMedium.merge(Tabular),
                color = Palette.Ink,
            )
        }
    }
    Text(
        stringResource(R.string.crystal_bonus_desc, Fmt.percent(Balance.CRYSTAL_BONUS), Fmt.percent(Balance.ACHIEVEMENT_BONUS)),
        style = MaterialTheme.typography.bodySmall,
        color = Palette.Muted,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun SectionTitle(text: String) {
    Column(Modifier.padding(top = 18.dp, bottom = 6.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Palette.Ink,
            modifier = Modifier.padding(top = 14.dp),
        )
    }
}

@Composable
private fun SeasonSection(state: GameState, onClose: () -> Unit) {
    if (!GameEngine.canCloseSeason(state)) {
        val st = state.station
        Text(
            stringResource(R.string.season_locked, stringResource(ContentNames.zone(st, st.lastZone))),
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.Muted,
        )
        return
    }
    val crystals = GameEngine.seasonCrystals(state)
    Text(
        pluralStringResource(
            R.plurals.season_close_preview, crystals.toQuantity(),
            Fmt.whole(crystals.toDouble()), Fmt.percent(GameEngine.crystalBonus(crystals)),
        ),
        style = MaterialTheme.typography.bodyLarge.merge(Tabular),
        fontWeight = FontWeight.SemiBold,
        color = Palette.Ink,
    )
    Text(
        stringResource(R.string.season_close_hint),
        style = MaterialTheme.typography.bodySmall,
        color = Palette.Muted,
        modifier = Modifier.padding(top = 4.dp),
    )
    Button(
        onClick = onClose,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.Ink),
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 52.dp),
    ) {
        Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.season_close), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

/**
 * La estación siguiente: qué es, cuánto falta y, cuando ya se puede, el botón para estrenarla
 * (cierra la temporada como el botón de arriba, pero además se muda).
 */
@Composable
private fun NextStationSection(state: GameState, next: StationDef, onMove: () -> Unit) {
    val needed = Fmt.whole(next.unlockCrystals.toDouble())
    Text(stringResource(R.string.great_desc, needed), style = MaterialTheme.typography.bodyMedium, color = Palette.Ink)
    val earned = state.progress.crystalsEarned
    val ready = GameEngine.nextStation(state) != null
    Text(
        if (ready) stringResource(R.string.great_ready) else stringResource(R.string.great_progress, Fmt.whole(earned.toDouble()), needed),
        style = MaterialTheme.typography.bodyMedium.merge(Tabular),
        fontWeight = FontWeight.SemiBold,
        color = Palette.Ink,
        modifier = Modifier.padding(top = 6.dp),
    )
    if (ready) {
        Button(
            onClick = onMove,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Palette.Blue, contentColor = Palette.Card),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 52.dp),
        ) {
            Icon(Icons.Filled.Landscape, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.great_open), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * Logros: primero los 3 más cercanos con su barra, para que siempre haya un objetivo a la vista, y
 * al desplegar la lista entera.
 */
@Composable
private fun AchievementsSection(state: GameState, eco: Economy) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    Text(
        stringResource(R.string.achievements_desc, Fmt.percent(Balance.ACHIEVEMENT_BONUS)),
        style = MaterialTheme.typography.bodySmall,
        color = Palette.Muted,
    )
    val next = Achievements.closest(state, eco, CLOSEST_ACHIEVEMENTS)
    if (next.isEmpty()) {
        Text(
            stringResource(R.string.achievements_all_done),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = Palette.Ink,
            modifier = Modifier.padding(top = 8.dp),
        )
    } else {
        for ((def, fraction) in next) AchievementRow(def, fraction, done = false)
    }
    TextButton(onClick = { showAll = !showAll }, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(
            stringResource(if (showAll) R.string.achievements_hide_all else R.string.achievements_show_all),
            color = Palette.Blue,
        )
    }
    if (showAll) {
        for (def in Balance.achievements) {
            val done = def.id in state.progress.achievements
            AchievementRow(def, if (done) 1.0 else Achievements.progress(state, eco, def.goal), done, compact = true)
        }
    }
}

/**
 * Un logro: nombre, qué pide y cuánto falta (barra y porcentaje) o, si ya está, «Conseguido» con
 * una marca. En la lista completa ([compact]) va sin barra.
 */
@Composable
private fun AchievementRow(def: AchievementDef, fraction: Double, done: Boolean, compact: Boolean = false) {
    val (name, desc) = ContentNames.achievement(def.id)
    // Sin redondear hacia arriba: un 99,6 % no debe leerse «100 %» si aún no está.
    val percent = Fmt.percent(floor(fraction * 100.0) / 100.0)
    Row(
        Modifier.fillMaxWidth().padding(vertical = if (compact) 4.dp else 6.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(if (compact) 32.dp else 40.dp).clip(RoundedCornerShape(10.dp))
                .background(if (done) Palette.Green.copy(alpha = 0.12f) else Palette.AccentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (done) Icons.Filled.Check else Icons.Filled.EmojiEvents,
                contentDescription = null,
                tint = if (done) Palette.Green else Palette.AccentText,
                modifier = Modifier.size(if (compact) 18.dp else 22.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(name), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = Palette.Ink)
            Text(stringResource(desc), style = MaterialTheme.typography.bodySmall, color = Palette.Ink)
            if (!compact && !done) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    LinearProgressIndicator(
                        progress = { fraction.toFloat() },
                        modifier = Modifier.weight(1f).height(6.dp),
                        color = Palette.Accent,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Round,
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.achievement_progress, percent),
                        style = MaterialTheme.typography.labelMedium.merge(Tabular),
                        color = Palette.Muted,
                    )
                }
            }
        }
        if (compact) {
            Spacer(Modifier.width(8.dp))
            Text(
                if (done) stringResource(R.string.achievement_done) else percent,
                style = MaterialTheme.typography.labelMedium.merge(Tabular),
                color = if (done) Palette.Green else Palette.Muted,
            )
        }
    }
}

private const val CLOSEST_ACHIEVEMENTS = 3

/** Ventaja de la tienda: qué hace y el botón con su precio en Cristales. */
@Composable
private fun PerkRow(def: PerkDef, state: GameState, onBuy: () -> Unit) {
    val p = state.progress
    val owned = p.hasPerk(def.id)
    val affordable = !owned && p.crystals >= def.cost
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Palette.Blue.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(ContentNames.perkIcon(def.id), contentDescription = null, tint = Palette.Blue, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            Text(
                stringResource(ContentNames.perk(def.id)),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Palette.Ink,
            )
            Text(perkEffect(def, state.station), style = MaterialTheme.typography.bodySmall, color = Palette.Ink)
            if (!owned && GameEngine.perkStartsNextSeason(def)) {
                Text(stringResource(R.string.perk_next_season), style = MaterialTheme.typography.labelSmall, color = Palette.Muted)
            }
        }
        Spacer(Modifier.width(12.dp))
        if (owned) {
            Row(Modifier.widthIn(min = 96.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = Palette.Green, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.perk_owned), style = MaterialTheme.typography.labelLarge, color = Palette.Green)
            }
        } else {
            CrystalButton(def.cost, enabled = affordable, onClick = onBuy)
        }
    }
}

/** Botón naranja «Comprar» con el precio en Cristales debajo; gris si no llega. */
@Composable
private fun CrystalButton(cost: Long, enabled: Boolean, onClick: () -> Unit) {
    val price = Fmt.whole(cost.toDouble())
    val cd = stringResource(R.string.crystals_cd, price)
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
            Text(stringResource(R.string.action_buy), style = MaterialTheme.typography.labelSmall, maxLines = 1)
            // Se funde con el botón: el lector lee «Comprar, 20 Cristales» en una sola parada.
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clearAndSetSemantics { contentDescription = cd }) {
                Icon(SkiIcons.Crystal, contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text(price, style = MaterialTheme.typography.labelLarge.merge(Tabular), fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

/** Récords de cada estación jugada (la primera sigue aquí tras la mudanza). */
@Composable
private fun Records(p: Progress) {
    val played = Stations.all.filter { it.id <= p.station }
    val byStation = played.map { st ->
        st to (2..st.lastZone).mapNotNull { z -> p.records[Progress.recordKey(st.id, z)]?.let { z to it } }
    }
    if (byStation.all { it.second.isEmpty() }) {
        Text(stringResource(R.string.records_none), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
        return
    }
    for ((st, rows) in byStation) {
        if (rows.isEmpty()) continue
        if (played.size > 1) {
            Text(
                stringResource(ContentNames.station(st.id)),
                style = MaterialTheme.typography.labelLarge,
                color = Palette.Muted,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        for ((zone, seconds) in rows) {
            InfoRow(stringResource(ContentNames.zone(st, zone)), Fmt.duration(seconds))
        }
    }
    Spacer(Modifier.height(4.dp))
}

/** Confirmación del cierre. Con [adCrystals] (hay anuncio cargado), cerrar viéndolo da +25 %. */
@Composable
private fun CloseSeasonDialog(crystals: Long, adCrystals: Long?, onConfirm: () -> Unit, onAd: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Card,
        icon = { Icon(SkiIcons.Crystal, contentDescription = null, tint = Color.Unspecified) },
        title = { Text(stringResource(R.string.season_close_title), color = Palette.Ink) },
        text = { DialogBodyWithAd(stringResource(R.string.season_close_body), adCrystals, onAd) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.Ink),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    pluralStringResource(R.plurals.season_close_confirm, crystals.toQuantity(), Fmt.whole(crystals.toDouble())),
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.season_keep_playing), color = Palette.Blue)
            }
        },
    )
}

@Composable
private fun MoveDialog(crystals: Long, adCrystals: Long?, onConfirm: () -> Unit, onAd: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Card,
        icon = { Icon(Icons.Filled.Landscape, contentDescription = null, tint = Palette.Blue) },
        title = { Text(stringResource(R.string.great_open_title), color = Palette.Ink) },
        text = { DialogBodyWithAd(stringResource(R.string.great_open_body), adCrystals, onAd) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = Palette.Blue, contentColor = Palette.Card),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    pluralStringResource(R.plurals.great_open_confirm, crystals.toQuantity(), Fmt.whole(crystals.toDouble())),
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.season_keep_playing), color = Palette.Blue)
            }
        },
    )
}

/** Texto de un diálogo de cierre y, si hay anuncio cargado, el botón «Ver anuncio: +N Cristales». */
@Composable
private fun DialogBodyWithAd(body: String, adCrystals: Long?, onAd: () -> Unit) {
    Column {
        Text(body, color = Palette.Ink)
        if (adCrystals != null) {
            WideAdButton(
                pluralStringResource(R.plurals.season_ad, adCrystals.toQuantity(), Fmt.whole(adCrystals.toDouble())),
                onAd,
            )
        }
    }
}

/** Cantidad para elegir el plural (los plurales de Android van con Int). */
private fun Long.toQuantity(): Int = coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
