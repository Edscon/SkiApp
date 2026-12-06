package com.skiapp.ui

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.skiapp.data.Balance
import com.skiapp.engine.Economy
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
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
class GameViewModel : ViewModel() {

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

    /** Toque en la Taquilla. Devuelve lo ganado para el texto flotante. */
    fun tapTicket(): Double {
        val r = GameEngine.tap(_state.value)
        publish(r.state)
        return r.value
    }

    private fun publish(s: GameState) {
        _state.value = s
        _economy.value = Economy.of(s)
    }

    private companion object {
        const val TICK_MS = 100L
        const val MAX_CATCH_UP_SECONDS = 1.0
    }
}
