package com.skiapp.ui

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.skiapp.data.Balance
import com.skiapp.engine.BuyMode
import com.skiapp.engine.Economy
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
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
 */
class GameViewModel : ViewModel(), GameActions {

    private val _state = MutableStateFlow(GameEngine.newGame(System.currentTimeMillis()))
    val state: StateFlow<GameState> = _state.asStateFlow()

    private val _economy = MutableStateFlow(Economy.of(_state.value))
    /** Tasas derivadas del estado actual (se recalculan en cada cambio). */
    val economy: StateFlow<Economy> = _economy.asStateFlow()

    private var loop: Job? = null

    /** La app pasa a primer plano: arranca el bucle de ticks. */
    fun onStart() {
        if (loop?.isActive == true) return
        loop = viewModelScope.launch {
            var last = SystemClock.elapsedRealtimeNanos()
            var acc = 0.0
            while (isActive) {
                delay(TICK_MS)
                val now = SystemClock.elapsedRealtimeNanos()
                // Si el hilo principal se atasca, no se recupera más de un segundo de golpe.
                acc = (acc + (now - last) / 1e9).coerceAtMost(MAX_CATCH_UP_SECONDS)
                last = now
                if (acc < Balance.TICK_SECONDS) continue
                var s = _state.value
                while (acc >= Balance.TICK_SECONDS) {
                    s = GameEngine.tick(s, Balance.TICK_SECONDS)
                    acc -= Balance.TICK_SECONDS
                }
                publish(s)
            }
        }
    }

    /** La app pasa a segundo plano: se detiene el bucle (el tiempo fuera cuenta como offline). */
    fun onStop() {
        loop?.cancel()
        loop = null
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
    override fun unlockZone() = act { GameEngine.unlockZone(it) }

    /** Aplica una acción del motor; si es válida, publica el estado y desvela lo que toque al momento. */
    private inline fun act(action: (GameState) -> GameState?): Boolean {
        val next = action(_state.value) ?: return false
        val eco = Economy.of(next)
        publish(Unlocks.update(next, eco), eco)
        return true
    }

    private fun publish(s: GameState, eco: Economy = Economy.of(s)) {
        _state.value = s
        _economy.value = eco
    }

    private companion object {
        const val TICK_MS = 100L
        const val MAX_CATCH_UP_SECONDS = 1.0
    }
}
