package com.skiapp.engine

import com.skiapp.data.Balance
import com.skiapp.data.MountainMap
import kotlinx.serialization.Serializable

/**
 * Estado completo y serializable de una partida. Es inmutable: el motor devuelve copias.
 * Los mapas usan ids de texto para que añadir contenido no rompa partidas guardadas.
 */
@Serializable
data class GameState(
    val version: Int = CURRENT_VERSION,
    val money: Double = 0.0,
    /** Dinero ganado en total (no baja al gastar). */
    val totalEarned: Double = 0.0,
    val totalSkiers: Double = 0.0,
    val taps: Long = 0,
    val playSeconds: Double = 0.0,
    val reputation: Double = Balance.REP_START,
    /** Zona más alta abierta (1–3). */
    val zone: Int = 1,
    /** Unidades compradas de cada generador de afluencia. */
    val generators: Map<String, Int> = emptyMap(),
    /** Unidades compradas de cada servicio. */
    val services: Map<String, Int> = emptyMap(),
    /** Nivel de cada remonte (0 = sin construir; 1 = su tipo mínimo; cada nivel sube un tipo). */
    val lifts: Map<String, Int> = mapOf(MountainMap.START_LIFT to 1),
    /** Nivel de cada pista (0 = cerrada). */
    val slopes: Map<String, Int> = mapOf(MountainMap.START_SLOPE to 1),
    val upgrades: Set<String> = emptySet(),
    /** Elementos de interfaz ya desvelados (pestañas, tarjetas): una vez vistos, no desaparecen. */
    val revealed: Set<String> = setOf("gen:taquillero"),
    /** Hora del reloj (ms) en la que se vio la partida por última vez, para el progreso offline. */
    val lastSeenEpochMs: Long = 0L,
    val vibration: Boolean = true,
) {
    fun generatorCount(id: String): Int = generators[id] ?: 0
    fun serviceCount(id: String): Int = services[id] ?: 0
    fun liftLevel(id: String): Int = lifts[id] ?: 0
    fun slopeLevel(id: String): Int = slopes[id] ?: 0
    fun hasUpgrade(id: String): Boolean = id in upgrades
    fun isRevealed(key: String): Boolean = key in revealed

    companion object {
        const val CURRENT_VERSION = 1
    }
}

/** Cuántas unidades se compran de una vez en las tarjetas que lo admiten. */
enum class BuyMode(val quantity: Int) {
    ONE(1), TEN(10), MAX(Int.MAX_VALUE)
}

enum class Bottleneck { NONE, LIFTS, SLOPES }
