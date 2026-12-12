package com.skiapp.ui

import android.app.Activity
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.skiapp.SkiApp
import com.skiapp.billing.BuyStart
import com.skiapp.billing.NoStore
import com.skiapp.billing.Store
import com.skiapp.billing.StoreUpdate
import com.skiapp.data.Balance
import com.skiapp.data.LoadResult
import com.skiapp.data.Products
import com.skiapp.data.SaveRepository
import com.skiapp.data.SaveStore
import com.skiapp.engine.BuyMode
import com.skiapp.engine.Economy
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
import com.skiapp.engine.OfflineReport
import com.skiapp.engine.Progress
import com.skiapp.engine.Settlement
import com.skiapp.engine.Shop
import com.skiapp.engine.StorePurchase
import com.skiapp.engine.Unlocks
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/**
 * Flujo unidireccional: la interfaz llama a acciones, el motor devuelve un estado nuevo y
 * este se publica en [state]. La lógica avanza a tick fijo (10 Hz) mientras la app está visible.
 *
 * Ciclo de vida de la partida: se carga al crear el ViewModel; al volver a primer plano se suma
 * el progreso offline; se guarda cada [Balance.AUTOSAVE_SECONDS] y al pasar a segundo plano.
 *
 * La tienda con dinero real ([shop]): al volver a primer plano y con «Restaurar compras» se le
 * pregunta a Play por lo comprado. Cada compra pagada se da con el motor ([Shop.settle]), la partida
 * se guarda y solo entonces se consumen los packs y se confirma el ×2.
 *
 * @param wallClock hora del reloj en ms (progreso offline: sobrevive a que se cierre el proceso).
 * @param monoClock reloj monótono en ns (ticks: no salta con los cambios de hora).
 * @param zone zona horaria del móvil: la oferta es «de hoy» según su calendario.
 */
class GameViewModel(
    private val store: SaveStore,
    private val shop: Store = NoStore,
    private val wallClock: () -> Long = System::currentTimeMillis,
    private val monoClock: () -> Long = SystemClock::elapsedRealtimeNanos,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
) : ViewModel(), GameActions {

    private val _state = MutableStateFlow(GameEngine.newGame(wallClock()))
    val state: StateFlow<GameState> = _state.asStateFlow()

    private val _economy = MutableStateFlow(Economy.of(_state.value))
    /** Tasas derivadas del estado actual (se recalculan en cada cambio). */
    val economy: StateFlow<Economy> = _economy.asStateFlow()

    private val _ready = MutableStateFlow(false)
    /** La partida guardada ya se ha leído (hasta entonces no se dibuja ni se guarda nada). */
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val _offline = MutableStateFlow<OfflineReport?>(null)
    /** Lo ganado mientras la app estaba cerrada, hasta que se cierra el aviso. */
    val offline: StateFlow<OfflineReport?> = _offline.asStateFlow()

    private val _notices = MutableStateFlow<List<Notice>>(emptyList())
    /** Avisos breves pendientes (récords, temporada nueva…): la pantalla enseña el primero. */
    val notices: StateFlow<List<Notice>> = _notices.asStateFlow()

    private val _generation = MutableStateFlow(0)
    /** Sube con cada reinicio: la pantalla se recrea entera (simulación y cámara incluidas). */
    val generation: StateFlow<Int> = _generation.asStateFlow()

    private val _shopStatus = MutableStateFlow<ShopStatus?>(null)
    /** Cómo ha ido lo último que se ha hecho en «Comprar» (una línea en la sección), o null. */
    val shopStatus: StateFlow<ShopStatus?> = _shopStatus.asStateFlow()

    /** La ventana de pago de Play está abierta: mientras tanto no sale la oferta. */
    private var paying = false

    /** Cuándo fue la última compra (reloj monótono, ns): la oferta no sale en los 10 s siguientes. */
    private var lastPurchaseNs = Long.MIN_VALUE / 2

    private val loading: Job = viewModelScope.launch {
        when (val saved = store.load()) {
            is LoadResult.Saved -> publish(Unlocks.update(saved.state, Economy.of(saved.state)))
            // La copia ya está guardada aparte: se empieza una partida nueva y se avisa.
            LoadResult.Unreadable -> push(Notice.SaveUnreadable)
            LoadResult.Empty -> Unit
        }
        _ready.value = true
    }

    init {
        // Lo que llega de Play al acabar cada compra (también las pendientes cuando se pagan).
        viewModelScope.launch {
            loading.join()
            shop.updates.collect { onStoreUpdate(it) }
        }
    }

    private var loop: Job? = null

    /** La app pasa a primer plano: suma lo ganado fuera y arranca el bucle de ticks. */
    fun onStart() {
        if (loop?.isActive == true) return
        loop = viewModelScope.launch {
            loading.join()
            applyOffline()
            // Lo comprado fuera de la app, en otro móvil o al reinstalar, y los pagos pendientes ya hechos.
            launch {
                restore(report = false)
                // Al volver a la app sin «Mientras no estabas…» ya es un momento tranquilo.
                if (_offline.value == null) offerIfCalm()
            }
            var last = monoClock()
            var acc = 0.0
            var sinceSave = 0.0
            while (isActive) {
                delay(TICK_MS)
                val now = monoClock()
                // Si el hilo principal se atasca, no se recupera más de un segundo de golpe.
                acc = (acc + (now - last) / 1e9).coerceAtMost(MAX_CATCH_UP_SECONDS)
                last = now
                if (acc < Balance.TICK_SECONDS) continue
                var s = _state.value
                val achievements = s.progress.achievements
                while (acc >= Balance.TICK_SECONDS) {
                    s = GameEngine.tick(s, Balance.TICK_SECONDS)
                    acc -= Balance.TICK_SECONDS
                    sinceSave += Balance.TICK_SECONDS
                }
                if (sinceSave >= Balance.AUTOSAVE_SECONDS) {
                    sinceSave = 0.0
                    s = s.copy(lastSeenEpochMs = wallClock())
                    store.persist(s)
                }
                publish(s)
                // El motor apunta los logros en el tick; aquí solo se avisa de los nuevos.
                val earned = s.progress.achievements
                if (earned !== achievements && earned.size > achievements.size) {
                    push(Notice.AchievementsEarned(Balance.achievements.map { it.id }.filter { it in earned && it !in achievements }))
                }
            }
        }
    }

    /** La app pasa a segundo plano: se detiene el bucle y se guarda (el tiempo fuera cuenta como offline). */
    fun onStop() {
        loop?.cancel()
        loop = null
        // Sin la partida cargada no se guarda nada: se machacaría la buena con una nueva.
        if (!_ready.value) return
        val s = _state.value.copy(lastSeenEpochMs = wallClock())
        _state.value = s
        store.persist(s)
    }

    private fun applyOffline() {
        val r = GameEngine.applyOffline(_state.value, wallClock())
        publish(Unlocks.update(r.state, Economy.of(r.state)))
        val report = r.report() ?: return
        _offline.value = _offline.value?.plus(report) ?: report
    }

    override fun dismissOffline() {
        _offline.value = null
        offerIfCalm()
    }

    override fun tapTicket(): Double {
        val r = GameEngine.tap(_state.value)
        publish(r.state)
        return r.value
    }

    override fun buyGenerator(id: String, mode: BuyMode) = bought(act { GameEngine.buyGenerator(it, id, mode) })
    override fun buyService(id: String, mode: BuyMode) = bought(act { GameEngine.buyService(it, id, mode) })
    override fun buyLift(id: String) = bought(act { GameEngine.buyLift(it, id) })
    override fun buySlope(id: String, mode: BuyMode) = bought(act { GameEngine.buySlope(it, id, mode) })
    override fun buyUpgrade(id: String) = bought(act { GameEngine.buyUpgrade(it, id) })
    override fun buyPerk(id: String) = bought(act { GameEngine.buyPerk(it, id) })

    /** Apunta cuándo se ha comprado algo: la oferta no interrumpe una racha de compras. */
    private fun bought(done: Boolean): Boolean {
        if (done) lastPurchaseNs = monoClock()
        return done
    }

    override fun unlockZone(): Boolean {
        val before = _state.value
        if (!act { GameEngine.unlockZone(it) }) return false
        val after = _state.value
        val key = Progress.recordKey(after.progress.station, after.zone)
        val old = before.progress.records[key]
        push(Notice.ZoneOpened(after.zone, before.playSeconds, record = old != null && before.playSeconds < old))
        return true
    }

    override fun closeSeason(adBonus: Boolean): Boolean = close(moveOn = false, adBonus)

    override fun moveToNextStation(adBonus: Boolean): Boolean = close(moveOn = true, adBonus)

    private fun close(moveOn: Boolean, adBonus: Boolean): Boolean {
        val next = GameEngine.closeSeason(_state.value, wallClock(), moveOn, adBonus) ?: return false
        publish(Unlocks.update(next, Economy.of(next)))
        // La montaña vuelve a empezar: simulación y cámara desde cero.
        _generation.value++
        val p = next.progress
        val bonus = p.incomeBonus
        if (moveOn) {
            // La llegada a la estación nueva va sola: los avisos pendientes ya no vienen al caso.
            _notices.value = listOf(Notice.StationOpened(p.station, bonus))
        } else {
            push(Notice.SeasonStarted(p.seasons + 1, bonus))
        }
        store.persist(_state.value)
        // Empezar una temporada es un momento tranquilo: la oferta, si toca, sale tras el aviso.
        offerIfCalm()
        return true
    }

    override fun catchCloud(): Boolean {
        if (!act { GameEngine.catchCloud(it) }) return false
        push(Notice.SnowStarted)
        return true
    }

    override fun grantTurbo(): Boolean = act { GameEngine.grantTurbo(it) }

    override fun doubleOffline(): Boolean {
        val report = _offline.value ?: return false
        if (report.doubled) return false
        if (!act { GameEngine.doubleOffline(it, report.earned) }) return false
        _offline.value = report.copy(earned = report.earned * 2, doubled = true)
        return true
    }

    override fun markAchievementsSeen() {
        val s = _state.value
        val p = s.progress
        if (p.achievementsSeen != p.achievements.size) publish(s.copy(progress = p.copy(achievementsSeen = p.achievements.size)))
    }

    override fun dismissNotice() {
        _notices.value = _notices.value.drop(1)
    }

    private fun push(n: Notice) {
        _notices.value = _notices.value + n
    }

    override fun setMusic(enabled: Boolean) = setting { it.copy(music = enabled) }

    override fun setEffects(enabled: Boolean) = setting { it.copy(effects = enabled) }

    override fun setVibration(enabled: Boolean) = setting { it.copy(vibration = enabled) }

    override fun setNotify(enabled: Boolean) = setting { it.copy(notifyFull = enabled) }

    override fun markNotifyAsked() = setting { it.copy(notifyAsked = true) }

    override fun setInfiniteMoney(enabled: Boolean) = setting { GameEngine.setInfiniteMoney(it, enabled) }

    override fun dismissIntro() = setting { it.copy(introSeen = true) }

    override fun dismissSummitTip() = setting { it.copy(summitTipSeen = true) }

    /** Cambia un ajuste y lo guarda al momento. */
    private inline fun setting(change: (GameState) -> GameState) {
        val s = change(_state.value)
        publish(s)
        if (_ready.value) store.persist(s)
    }

    // ------------------------------------------------------------------ Tienda con dinero real

    /** Día del calendario del móvil (días desde 1970): la oferta es de hoy hasta medianoche. */
    fun today(): Long = Instant.ofEpochMilli(wallClock()).atZone(zone()).toLocalDate().toEpochDay()

    override fun buyProduct(activity: Activity, productId: String) {
        _shopStatus.value = null
        // Antes de abrirla: si Play contesta al momento, la respuesta ya sabe que venía de aquí.
        paying = true
        when (shop.buy(activity, productId)) {
            BuyStart.STARTED -> Unit
            BuyStart.ALREADY_OWNED -> {
                paying = false
                viewModelScope.launch { restore(report = true) }
            }
            BuyStart.UNAVAILABLE -> {
                paying = false
                _shopStatus.value = ShopStatus.Failed
            }
        }
    }

    override fun restorePurchases() {
        _shopStatus.value = null
        viewModelScope.launch { restore(report = true) }
    }

    override fun clearShopStatus() {
        _shopStatus.value = null
    }

    /**
     * Pregunta a Play por lo comprado y da lo que falte. Con [report] («Restaurar compras») lo dice en
     * «Comprar»; si no (al volver a la app), lo nuevo sale en un aviso.
     */
    private suspend fun restore(report: Boolean) {
        shop.loadProducts()
        val purchases = shop.purchases()
        if (purchases == null) {
            if (report) _shopStatus.value = ShopStatus.Offline
            return
        }
        val r = settle(purchases)
        if (report) {
            _shopStatus.value = ShopStatus.Restored(r.granted, r.pending)
        } else if (!r.granted.isEmpty) {
            push(Notice.Purchased(r.granted))
        }
    }

    private suspend fun onStoreUpdate(u: StoreUpdate) {
        // Lo que contesta a una compra hecha ahora en «Comprar» se dice allí; lo demás, en un aviso.
        val buying = paying
        paying = false
        when (u) {
            is StoreUpdate.Purchases -> {
                val r = settle(u.purchases)
                when {
                    !r.granted.isEmpty && buying -> _shopStatus.value = ShopStatus.Granted(r.granted)
                    !r.granted.isEmpty -> push(Notice.Purchased(r.granted))
                    r.pending && buying -> _shopStatus.value = ShopStatus.Pending
                }
            }
            StoreUpdate.Cancelled -> Unit
            StoreUpdate.AlreadyOwned -> restore(report = buying)
            StoreUpdate.Failed -> if (buying) _shopStatus.value = ShopStatus.Failed
        }
    }

    /**
     * Da lo pagado que aún no se había dado y, con la partida ya guardada, consume los packs y
     * confirma el ×2. Si no se puede guardar, no se consume nada: Play lo volverá a mandar.
     */
    private suspend fun settle(purchases: List<StorePurchase>): Settlement {
        val r = Shop.settle(_state.value, purchases)
        if (r.state !== _state.value) {
            val eco = Economy.of(r.state)
            publish(Unlocks.update(r.state, eco), eco)
        }
        if (!r.granted.isEmpty) lastPurchaseNs = monoClock()
        if (r.consume.isEmpty() && r.acknowledge.isEmpty()) return r
        val s = _state.value.copy(lastSeenEpochMs = wallClock())
        _state.value = s
        if (!store.persistNow(s)) return r
        for (token in r.consume) shop.consume(token)
        for (token in r.acknowledge) shop.acknowledge(token)
        return r
    }

    /**
     * Un momento tranquilo (al volver a la app o al empezar una temporada): si toca, sale la oferta
     * del día. Nunca mientras se paga en Play, ni en los 10 s siguientes a una compra, ni sin precio
     * de Play. Que no haya una hoja o un diálogo abiertos lo mira la pantalla.
     */
    private fun offerIfCalm() {
        val s = _state.value
        val today = today()
        if (paying || monoClock() - lastPurchaseNs < Products.QUIET_AFTER_PURCHASE_MILLIS * 1_000_000L) return
        if (Products.OFFER !in shop.products.value || !Shop.offerDue(s, today)) return
        if (_notices.value.any { it == Notice.Offer }) return
        val next = Shop.markOffer(s, today)
        publish(next)
        if (_ready.value) store.persist(next)
        push(Notice.Offer)
    }

    override fun resetGame() {
        val fresh = GameEngine.reset(_state.value, wallClock())
        publish(Unlocks.update(fresh, Economy.of(fresh)))
        _offline.value = null
        _notices.value = emptyList()
        _generation.value++
        store.persist(_state.value)
    }

    /** Aplica una acción del motor; si es válida, publica el estado y desvela lo que toque al momento. */
    private inline fun act(action: (GameState) -> GameState?): Boolean {
        val next = action(_state.value) ?: return false
        val eco = Economy.of(next)
        publish(Unlocks.update(next, eco), eco)
        return true
    }

    /** Publica [s]; con el dinero infinito encendido, con la cartera llena (lo que acaba de gastar vuelve). */
    private fun publish(s: GameState, eco: Economy = Economy.of(s)) {
        _state.value = GameEngine.refill(s)
        _economy.value = eco
    }

    companion object {
        private const val TICK_MS = 100L
        private const val MAX_CATCH_UP_SECONDS = 1.0

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY])
                GameViewModel(SaveRepository.get(app), (app as SkiApp).store)
            }
        }
    }
}
