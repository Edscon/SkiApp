package com.skiapp.ui

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.skiapp.data.Balance
import com.skiapp.data.LoadResult
import com.skiapp.data.SaveRepository
import com.skiapp.data.SaveStore
import com.skiapp.engine.BuyMode
import com.skiapp.engine.Economy
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
import com.skiapp.engine.OfflineReport
import com.skiapp.engine.Progress
import com.skiapp.engine.Unlocks
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Flujo unidireccional: la interfaz llama a acciones, el motor devuelve un estado nuevo y
 * este se publica en [state]. La lógica avanza a tick fijo (10 Hz) mientras la app está visible.
 *
 * Ciclo de vida de la partida: se carga al crear el ViewModel; al volver a primer plano se suma
 * el progreso offline; se guarda cada [Balance.AUTOSAVE_SECONDS] y al pasar a segundo plano.
 *
 * @param wallClock hora del reloj en ms (progreso offline: sobrevive a que se cierre el proceso).
 * @param monoClock reloj monótono en ns (ticks: no salta con los cambios de hora).
 */
class GameViewModel(
    private val store: SaveStore,
    private val wallClock: () -> Long = System::currentTimeMillis,
    private val monoClock: () -> Long = SystemClock::elapsedRealtimeNanos,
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

    private val loading: Job = viewModelScope.launch {
        when (val saved = store.load()) {
            is LoadResult.Saved -> publish(Unlocks.update(saved.state, Economy.of(saved.state)))
            // La copia ya está guardada aparte: se empieza una partida nueva y se avisa.
            LoadResult.Unreadable -> push(Notice.SaveUnreadable)
            LoadResult.Empty -> Unit
        }
        _ready.value = true
    }

    private var loop: Job? = null

    /** La app pasa a primer plano: suma lo ganado fuera y arranca el bucle de ticks. */
    fun onStart() {
        if (loop?.isActive == true) return
        loop = viewModelScope.launch {
            loading.join()
            applyOffline()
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
    }

    override fun tapTicket(): Double {
        val r = GameEngine.tap(_state.value)
        publish(r.state)
        return r.value
    }

    override fun buyGenerator(id: String, mode: BuyMode) = act { GameEngine.buyGenerator(it, id, mode) }
    override fun buyService(id: String, mode: BuyMode) = act { GameEngine.buyService(it, id, mode) }
    override fun buyLift(id: String) = act { GameEngine.buyLift(it, id) }
    override fun buySlope(id: String, mode: BuyMode) = act { GameEngine.buySlope(it, id, mode) }
    override fun buyUpgrade(id: String) = act { GameEngine.buyUpgrade(it, id) }
    override fun buyPerk(id: String) = act { GameEngine.buyPerk(it, id) }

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
                GameViewModel(SaveRepository.get(app))
            }
        }
    }
}
