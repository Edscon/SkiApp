package com.skiapp.ui

import android.Manifest
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skiapp.BuildConfig
import com.skiapp.R
import com.skiapp.ads.AdService
import com.skiapp.ads.NoAds
import com.skiapp.billing.FakeStore
import com.skiapp.billing.NoStore
import com.skiapp.billing.Store
import com.skiapp.data.Balance
import com.skiapp.data.Products
import com.skiapp.data.StationDef
import com.skiapp.engine.Bottleneck
import com.skiapp.engine.BuyMode
import com.skiapp.engine.CapacityOffer
import com.skiapp.engine.Economy
import com.skiapp.engine.Fmt
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
import com.skiapp.engine.OfflineReport
import com.skiapp.engine.Unlocks
import com.skiapp.notify.FullReminder
import com.skiapp.render.Palette
import com.skiapp.render.Selection
import com.skiapp.render.SkierSim
import com.skiapp.sound.Moment
import com.skiapp.sound.NoAudio
import com.skiapp.sound.Sound
import com.skiapp.ui.theme.Tabular
import kotlinx.coroutines.delay

/**
 * Pantalla conectada al ViewModel. Hasta que se lee la partida guardada solo se ve el cielo (y no
 * suena nada: la música espera a saber si está encendida).
 */
@Composable
fun GameRoute(
    vm: GameViewModel,
    ads: AdService = NoAds,
    store: Store = NoStore,
    sound: Sound = remember { Sound(NoAudio) },
) {
    val ready by vm.ready.collectAsStateWithLifecycle()
    if (!ready) {
        Box(Modifier.fillMaxSize().background(Palette.Background))
        return
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val eco by vm.economy.collectAsStateWithLifecycle()
    val offline by vm.offline.collectAsStateWithLifecycle()
    val notices by vm.notices.collectAsStateWithLifecycle()
    val generation by vm.generation.collectAsStateWithLifecycle()
    val products by store.products.collectAsStateWithLifecycle()
    val shopStatus by vm.shopStatus.collectAsStateWithLifecycle()
    val shop = ShopUi(products, shopStatus, vm.today())
    // Los ajustes de sonido, al leer la partida y cada vez que cambian.
    LaunchedEffect(sound, state.effects, state.music) { sound.settings(state.effects, state.music) }
    // Al reiniciar o cerrar la temporada, la pantalla se crea de nuevo: simulación, cámara y
    // pestañas desde cero.
    key(generation) {
        GameScreen(state, eco, vm, offline = offline, notice = notices.firstOrNull(), ads = ads, shop = shop, sound = sound)
    }
    // La tienda de pruebas (solo en la versión de pruebas) pregunta qué pasa con cada compra.
    if (store is FakeStore) FakeStoreDialog(store)
}

/**
 * Pantalla del juego, sin estado propio del juego: arriba el HUD, en medio la montaña (con el
 * aviso de cuello de botella) y abajo el panel de compras plegable. Tocar un remonte, una pista,
 * un edificio o el cartel de la zona siguiente abre su ficha.
 *
 * Los anuncios, siempre recompensados y opcionales, salen en tres sitios: el Turbo del HUD,
 * «Doblar» en «Mientras no estabas…» y +25 % de Cristales al cerrar la temporada. Sus botones solo
 * se ven con un anuncio cargado en [ads].
 *
 * La tienda con dinero real está en Progreso («Comprar»), con los precios de [shop]. La oferta del
 * día sale como un aviso más, con «Ver» y ✕, y nunca encima de una hoja o un diálogo.
 *
 * [testBuild] es la versión de pruebas (la de depuración): sus Ajustes dejan encender el dinero
 * infinito. Los de la tienda solo dejan apagarlo.
 *
 * Lo que hace el jugador y lo que le pasa a la estación suena y vibra con [Feedback]: la Taquilla y
 * las compras al tocar; los avisos y el resumen al volver, cuando salen en pantalla.
 */
@Composable
fun GameScreen(
    state: GameState,
    eco: Economy,
    actions: GameActions,
    prewarmSeconds: Float = 150f,
    initialTab: ShopTab = ShopTab.FLOW,
    initialSelection: Selection? = null,
    offline: OfflineReport? = null,
    notice: Notice? = null,
    ads: AdService = NoAds,
    shop: ShopUi = ShopUi(),
    testBuild: Boolean = BuildConfig.DEBUG,
    sound: Sound = remember { Sound(NoAudio) },
) {
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    var expanded by rememberSaveable { mutableStateOf(true) }
    var mode by rememberSaveable { mutableStateOf(BuyMode.ONE) }
    var selection by remember { mutableStateOf(initialSelection) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showProgress by rememberSaveable { mutableStateOf(false) }
    // Progreso abierto desde el «Ver» de la oferta: empieza en «Comprar».
    var focusShop by rememberSaveable { mutableStateOf(false) }
    var showTurbo by rememberSaveable { mutableStateOf(false) }
    // El pop-up del HUD abierto (dinero, esquiadores o estrella), si hay uno.
    var info by rememberSaveable { mutableStateOf<HudInfo?>(null) }
    // «Ingresos ahora» de las tarjetas y la estrella: se recalculan al comprar, no en cada tick.
    val previews = remember { PreviewCache() }
    // La mejor opción para la capacidad (la de la estrella) y la tarjeta a la que bajar la lista.
    val best = previews.bestCapacityOffer(state, eco, mode)
    var focus by remember { mutableStateOf<CapacityOffer?>(null) }
    val sim = remember { SkierSim(state.station) }
    val feedback = rememberFeedback(sound, state.vibration)
    // Cada compra dice qué ha sido: suena con su matiz y vibra.
    val onBought: (Moment) -> Unit = feedback::moment
    // Los hitos ×2 de Afluencia (10, 25, 50 y 100): un brillo cuando se llega a uno.
    val milestones = remember(state.generators) {
        state.generators.values.sumOf { n -> Balance.MILESTONES.count { n >= it } }
    }
    val lastMilestones = remember { intArrayOf(milestones) }
    LaunchedEffect(milestones) {
        if (milestones > lastMilestones[0]) feedback.moment(Moment.MILESTONE)
        lastMilestones[0] = milestones
    }
    // Una compra con dinero real hecha ahora en «Comprar».
    LaunchedEffect(shop.status) {
        if (shop.status is ShopStatus.Granted) feedback.moment(Moment.PURCHASE)
    }

    val activity = LocalActivity.current
    val adReady by ads.ready.collectAsStateWithLifecycle()
    val privacy by ads.privacyOptions.collectAsStateWithLifecycle()
    // Primero, que juegue: los anuncios (y el consentimiento) no llegan hasta la primera Zona media.
    // Después se arrancan cada vez que se vuelve a la app, por si antes no había conexión. Mientras
    // tanto (también tras reiniciar) solo se mira si hay que ofrecer «Privacidad de anuncios».
    val adsOn = state.isRevealed(Unlocks.ADS)
    LifecycleStartEffect(adsOn, activity) {
        if (activity != null) {
            if (adsOn) ads.start(activity) else ads.refreshPrivacy(activity)
        }
        onStopOrDispose { }
    }
    val canWatch = adsOn && adReady && activity != null
    // El premio solo llega si el SDK confirma la recompensa (AdService.show).
    val watch: (() -> Unit) -> Unit = { onReward -> if (activity != null) ads.show(activity, onReward) }

    // El aviso de estación a tope necesita permiso desde Android 13. Se pide tras la primera vuelta
    // (al cerrar el primer «Mientras no estabas…») o al activarlo en Ajustes, nunca al abrir la app.
    val context = LocalContext.current
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        actions.setNotify(granted)
    }

    // La oferta nunca sale encima de una hoja o un diálogo: si llega su turno con uno abierto, se
    // salta (sigue en «Comprar» hasta medianoche) sin llegar a verse ni a sonar.
    val summitTip = GameEngine.showsSummitTip(state) && notice == null && offline == null
    val overlay = showSettings || showProgress || showTurbo || info != null || offline != null || summitTip ||
        (selection.let { it != null && it != Selection.TicketOffice })
    val skipOffer = notice == Notice.Offer && overlay
    if (skipOffer) {
        LaunchedEffect(notice) { actions.dismissNotice() }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Palette.Background)) {
        val contentHeight = shopListHeight(maxHeight)
        // Dónde está el chip de cuello de botella: la leyenda de los puntos no lo pisa.
        var chipRect by remember { mutableStateOf(Rect.Zero) }
        Column(Modifier.fillMaxSize()) {
            // El HUD no tiene sitio para crecer: su letra llega como mucho a 1,15×.
            CappedFontScale {
                Hud(state, eco, Modifier.statusBarsPadding(), onInfo = { info = it }) {
                    if (adsOn && (adReady || state.progress.turbo)) {
                        TurboButton(state.progress.turboSeconds, onClick = { showTurbo = true })
                    }
                    ProgressButton(
                        news = progressHasNews(state),
                        onClick = {
                            focusShop = false
                            showProgress = true
                        },
                    )
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings), tint = Palette.Muted)
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                MountainView(
                    state = state,
                    eco = eco,
                    selection = selection,
                    onTicketTap = { actions.tapTicket().also { feedback.moment(Moment.TAP) } },
                    onSelect = { selection = it },
                    modifier = Modifier.fillMaxSize(),
                    prewarmSeconds = prewarmSeconds,
                    sim = sim,
                    // La pantalla se recrea al estrenar estación: si empieza con ese aviso, hay llegada.
                    intro = notice is Notice.StationOpened,
                    legendAvoid = if (eco.bottleneck != Bottleneck.NONE) chipRect else Rect.Zero,
                    panelRoom = panelRoom(contentHeight),
                )
                SnowLayer(snowing = state.weather.snowing)
                CloudLayer(
                    cloudLeft = state.weather.cloudLeft,
                    onCatch = { if (actions.catchCloud()) onBought(Moment.OPEN) },
                )
                BottleneckChip(
                    bottleneck = eco.bottleneck,
                    // Abre la pestaña de la mejor opción y baja hasta ella (si no hay, la del cuello).
                    onOpen = {
                        tab = best?.kind?.tab ?: it
                        expanded = true
                        focus = best
                    },
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 8.dp)
                        .onPlaced { chipRect = it.boundsInParent() },
                )
                // El mensaje de inicio, en el sitio de los avisos: se aparta mientras sale uno.
                IntroCard(
                    visible = GameEngine.showsIntro(state) && notice == null,
                    onDone = actions::dismissIntro,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 44.dp, start = 16.dp, end = 16.dp),
                )
                NoticeBanner(
                    notice = if (skipOffer) null else notice,
                    station = state.station,
                    onDone = actions::dismissNotice,
                    onShow = { n -> n.moment()?.let(feedback::moment) },
                    offerPrice = shop.products[Products.OFFER]?.price,
                    onView = {
                        actions.dismissNotice()
                        focusShop = true
                        showProgress = true
                    },
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 44.dp, start = 16.dp, end = 16.dp),
                )
            }
            ShopPanel(
                state = state,
                eco = eco,
                tab = tab,
                onTab = { tab = it },
                expanded = expanded,
                onExpandedChange = { expanded = it },
                mode = mode,
                onMode = { mode = it },
                contentHeight = contentHeight,
                actions = actions,
                onBought = onBought,
                modifier = Modifier.fillMaxWidth(),
                best = best,
                focus = focus,
                onFocused = { focus = null },
                previews = previews,
            )
        }
    }

    val shown = selection
    if (shown != null && shown != Selection.TicketOffice) {
        DetailSheet(shown, state, eco, sim, actions, onBought, onDismiss = { selection = null })
    }
    if (showTurbo) {
        TurboDialog(
            state = state,
            adReady = canWatch,
            // Con el premio, el diálogo se cierra: la cuenta atrás del HUD ya lo enseña.
            onWatch = {
                watch {
                    if (actions.grantTurbo()) {
                        showTurbo = false
                        onBought(Moment.REWARD)
                    }
                }
            },
            onDismiss = { showTurbo = false },
        )
    }
    info?.let { HudInfoDialog(it, state, eco, onDismiss = { info = null }) }
    // El mensaje de la Cumbre, cuando ya ha pasado el aviso de la zona abierta.
    if (summitTip) {
        SummitTipDialog(crystals = GameEngine.seasonCrystals(state), onDismiss = actions::dismissSummitTip)
    }
    if (showSettings) {
        // El dinero infinito es para probar el juego. En la versión de pruebas, el interruptor sale
        // siempre. En la de la tienda, solo si estaba encendido al abrir los Ajustes (una partida que
        // viene de la de pruebas): así se puede apagar, pero no encender. Se decide al abrirlos, para
        // que no desaparezca de las manos al apagarlo.
        val infiniteSwitch = remember { testBuild || state.infiniteMoney }
        SettingsDialog(
            state = state,
            onMusic = actions::setMusic,
            onEffects = actions::setEffects,
            onVibration = actions::setVibration,
            notify = state.notifyFull && !FullReminder.needsPermission(context),
            onNotify = { on ->
                if (on && FullReminder.needsPermission(context)) {
                    askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    actions.setNotify(on)
                }
            },
            onPrivacy = if (privacy && activity != null) ({ ads.showPrivacyOptions(activity) }) else null,
            onInfiniteMoney = if (infiniteSwitch) actions::setInfiniteMoney else null,
            onReset = {
                showSettings = false
                actions.resetGame()
            },
            onDismiss = { showSettings = false },
        )
    }
    if (showProgress) {
        ProgressSheet(
            state, eco, actions, onBought,
            onDismiss = {
                showProgress = false
                actions.clearShopStatus()
            },
            adReady = canWatch,
            watch = watch,
            shop = shop,
            focusShop = focusShop,
            onBuyProduct = { id -> if (activity != null) actions.buyProduct(activity, id) },
        )
    }
    if (offline != null) {
        // Un acorde de bienvenida al salir el resumen (una vez, aunque luego se doble).
        LaunchedEffect(Unit) { feedback.moment(Moment.OFFLINE) }
        OfflineDialog(
            report = offline,
            onDouble = if (canWatch && !offline.doubled) ({ watch { if (actions.doubleOffline()) onBought(Moment.REWARD) } }) else null,
            onDismiss = {
                actions.dismissOffline()
                if (!state.notifyAsked) {
                    actions.markNotifyAsked()
                    if (state.notifyFull && FullReminder.needsPermission(context)) {
                        askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            },
        )
    }
}

/** Botón «Progreso» del HUD: el Cristal, con un punto naranja cuando hay algo que hacer. */
@Composable
private fun ProgressButton(news: Boolean, onClick: () -> Unit) {
    val label = stringResource(R.string.progress)
    val newLabel = stringResource(R.string.progress_new)
    IconButton(
        onClick = onClick,
        modifier = Modifier.semantics {
            contentDescription = label
            if (news) stateDescription = newLabel
        },
    ) {
        Box {
            Icon(SkiIcons.Crystal, contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size(24.dp))
            if (news) {
                Box(
                    Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-3).dp)
                        .size(9.dp).clip(CircleShape).background(Palette.Accent),
                )
            }
        }
    }
}

/**
 * Aviso breve sobre la montaña (récord de zona, temporada nueva…). Suena al salir ([onShow]) y se va
 * solo a los pocos segundos; mientras se desvanece conserva el texto. La oferta del día lleva además
 * «Ver» ([onView]) y ✕, y se queda 10 s.
 */
@Composable
private fun NoticeBanner(
    notice: Notice?,
    station: StationDef,
    onDone: () -> Unit,
    onShow: (Notice) -> Unit,
    modifier: Modifier = Modifier,
    offerPrice: String? = null,
    onView: () -> Unit = {},
) {
    val last = remember { arrayOf(notice) }
    if (notice != null) last[0] = notice
    LaunchedEffect(notice) {
        if (notice != null) {
            onShow(notice)
            delay(
                when (notice) {
                    Notice.SaveUnreadable -> LONG_NOTICE_MILLIS
                    Notice.Offer -> Products.OFFER_BANNER_MILLIS
                    else -> NOTICE_MILLIS
                },
            )
            onDone()
        }
    }
    AnimatedVisibility(
        visible = notice != null,
        enter = fadeIn(tween(250)) + slideInVertically(tween(250)) { -it / 2 },
        exit = fadeOut(tween(250)),
        modifier = modifier,
    ) {
        val n = last[0] ?: return@AnimatedVisibility
        if (n == Notice.Offer) {
            OfferBanner(offerPrice, onView = onView, onClose = onDone)
            return@AnimatedVisibility
        }
        val (icon, text) = when (n) {
            is Notice.ZoneOpened -> {
                val zone = stringResource(ContentNames.zone(station, n.zone))
                val time = Fmt.duration(n.seconds)
                Icons.Filled.Flag to stringResource(if (n.record) R.string.notice_zone_record else R.string.notice_zone, zone, time)
            }
            is Notice.SeasonStarted ->
                SkiIcons.Crystal to stringResource(R.string.notice_season, n.season, Fmt.percent(n.bonus))
            is Notice.StationOpened -> SkiIcons.Crystal to
                stringResource(R.string.notice_station, stringResource(ContentNames.station(n.station)), Fmt.percent(n.bonus))
            is Notice.AchievementsEarned -> Icons.Filled.EmojiEvents to (
                if (n.ids.size == 1) {
                    stringResource(
                        R.string.notice_achievement,
                        stringResource(ContentNames.achievement(n.ids[0]).first),
                        Fmt.percent(Balance.ACHIEVEMENT_BONUS),
                    )
                } else {
                    pluralStringResource(
                        R.plurals.notice_achievements, n.ids.size, n.ids.size, Fmt.percent(Balance.ACHIEVEMENT_BONUS * n.ids.size),
                    )
                }
            )
            Notice.SnowStarted -> Icons.Filled.AcUnit to
                stringResource(R.string.notice_snow, Fmt.compact(Balance.SNOW_MULT), Fmt.duration(Balance.SNOW_SECONDS))
            Notice.SaveUnreadable -> Icons.Filled.Warning to stringResource(R.string.notice_save_unreadable)
            is Notice.Purchased -> SkiIcons.Crystal to stringResource(R.string.notice_purchased, grantText(n.grant))
            Notice.Offer -> error("la oferta tiene su propio aviso")
        }
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Palette.Card,
            shadowElevation = 3.dp,
            border = BorderStroke(1.dp, Palette.Blue.copy(alpha = 0.35f)),
        ) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    icon, contentDescription = null, modifier = Modifier.size(20.dp),
                    tint = when (icon) {
                        SkiIcons.Crystal -> Color.Unspecified
                        Icons.Filled.EmojiEvents -> Palette.AccentText
                        Icons.Filled.Warning -> Palette.Alert
                        else -> Palette.Blue
                    },
                )
                Spacer(Modifier.width(8.dp))
                Text(text, style = MaterialTheme.typography.bodyMedium.merge(Tabular), fontWeight = FontWeight.SemiBold, color = Palette.Ink)
            }
        }
    }
}

/**
 * La oferta del día, como los avisos de zona: qué da y por cuánto, «Ver» (abre «Comprar» en
 * Progreso) y ✕. Los dos botones miden 48 dp y el lector de pantalla dice qué hacen.
 */
@Composable
private fun OfferBanner(price: String?, onView: () -> Unit, onClose: () -> Unit) {
    val crystals = Fmt.whole(Products.offer.crystals.toDouble())
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Palette.Card,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, Palette.Accent.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 14.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.LocalOffer, contentDescription = null, tint = Palette.AccentText, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                Text(
                    if (price != null) stringResource(R.string.offer_banner, crystals, price) else stringResource(R.string.buy_pack_title, crystals),
                    style = MaterialTheme.typography.bodyMedium.merge(Tabular),
                    fontWeight = FontWeight.SemiBold,
                    color = Palette.Ink,
                )
                Text(stringResource(R.string.offer_banner_sub, offerMore()), style = MaterialTheme.typography.bodySmall, color = Palette.Muted)
            }
            val viewCd = stringResource(R.string.offer_view_cd)
            TextButton(onClick = onView, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = viewCd }) {
                Text(stringResource(R.string.offer_view), fontWeight = FontWeight.Bold, color = Palette.AccentText)
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.offer_close_cd), tint = Palette.Muted)
            }
        }
    }
}

/** El sonido de cada aviso, al salir en pantalla. La partida ilegible no suena. */
private fun Notice.moment(): Moment? = when (this) {
    is Notice.ZoneOpened -> Moment.ZONE
    is Notice.SeasonStarted -> Moment.SEASON
    is Notice.StationOpened -> Moment.STATION
    is Notice.AchievementsEarned -> Moment.ACHIEVEMENT
    Notice.SnowStarted -> Moment.SNOW
    Notice.Offer -> Moment.OFFER
    is Notice.Purchased -> Moment.PURCHASE
    Notice.SaveUnreadable -> null
}

private const val NOTICE_MILLIS = 3_500L
/** El aviso de partida ilegible es más largo y no se repite: más tiempo para leerlo. */
private const val LONG_NOTICE_MILLIS = 8_000L

/**
 * Aviso «Cuello de botella: Remontes / Pistas» sobre la montaña, con icono y texto (no solo
 * color), con la letra como mucho a 1,15×. Al tocarlo, [onOpen] recibe la pestaña del cuello; la
 * pantalla abre la de la mejor opción para la capacidad, si la hay, y baja la lista hasta ella.
 */
@Composable
private fun BottleneckChip(bottleneck: Bottleneck, onOpen: (ShopTab) -> Unit, modifier: Modifier = Modifier) {
    // Último aviso mostrado: mientras se desvanece, el texto no cambia.
    val last = remember { arrayOf(Bottleneck.LIFTS) }
    if (bottleneck != Bottleneck.NONE) last[0] = bottleneck
    val lifts = last[0] == Bottleneck.LIFTS
    AnimatedVisibility(
        visible = bottleneck != Bottleneck.NONE,
        enter = fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.9f),
        exit = fadeOut(tween(200)),
        modifier = modifier,
    ) {
        CappedFontScale {
            AssistChip(
                onClick = { onOpen(if (lifts) ShopTab.LIFTS else ShopTab.SLOPES) },
                label = {
                    Text(
                        stringResource(if (lifts) R.string.bottleneck_lifts else R.string.bottleneck_slopes),
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Filled.Warning,
                        contentDescription = null,
                        tint = Palette.Alert,
                        modifier = Modifier.size(AssistChipDefaults.IconSize),
                    )
                },
                shape = CircleShape,
                colors = AssistChipDefaults.assistChipColors(containerColor = Palette.Card, labelColor = Palette.Ink),
                border = BorderStroke(1.dp, Palette.Alert.copy(alpha = 0.55f)),
                elevation = AssistChipDefaults.assistChipElevation(elevation = 2.dp),
            )
        }
    }
}
