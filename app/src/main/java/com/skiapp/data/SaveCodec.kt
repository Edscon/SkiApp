package com.skiapp.data

import com.skiapp.engine.GameState
import com.skiapp.engine.Progress
import com.skiapp.engine.Weather
import kotlinx.serialization.json.Json

/**
 * Convierte la partida a JSON y de vuelta. Es tolerante: ignora campos desconocidos (partidas de
 * versiones futuras) y rellena con valores por defecto los que falten (partidas antiguas).
 */
object SaveCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
        allowSpecialFloatingPointValues = true
    }

    fun encode(state: GameState): String = json.encodeToString(GameState.serializer(), state)

    /** Devuelve null si el texto no es una partida válida. */
    fun decode(text: String): GameState? = tryDecode(text).getOrNull()

    /** Como [decode], pero si el texto no es una partida válida dice por qué (para el registro). */
    fun tryDecode(text: String): Result<GameState> = try {
        Result.success(migrate(json.decodeFromString(GameState.serializer(), text)))
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Punto único para migrar partidas de versiones anteriores del formato. */
    private fun migrate(s: GameState): GameState {
        var state = s
        if (state.version < 2) {
            // v1 → v2: la partida de la v0.1 pasa a ser la temporada en curso de la primera estación.
            // Sus campos ya son los de la temporada y `progress` llega vacío (sin Cristales ni
            // temporadas cerradas), que es justo lo que le corresponde: no hay nada que mover.
            state = state.copy(progress = Progress())
        }
        // if (state.version < 3) state = …  ← futuras migraciones aquí.
        if (state.version != GameState.CURRENT_VERSION) state = state.copy(version = GameState.CURRENT_VERSION)
        // Saneado: valores imposibles que podrían venir de una partida corrupta.
        if (!state.money.isFinite()) state = state.copy(money = 0.0)
        if (!state.reputation.isFinite()) state = state.copy(reputation = Balance.REP_START)
        // Nunca hay más Cristales por gastar que los ganados más los comprados.
        val bought = maxOf(0L, state.purchases.crystalsBought)
        if (bought != state.purchases.crystalsBought) state = state.copy(purchases = state.purchases.copy(crystalsBought = bought))
        val p = state.progress
        if (p.crystals < 0 || p.crystalsEarned < 0 || p.crystals > p.crystalsEarned + bought) {
            val earned = maxOf(0L, p.crystalsEarned)
            state = state.copy(progress = p.copy(crystalsEarned = earned, crystals = p.crystals.coerceIn(0L, earned + bought)))
        }
        if (p.station !in 1..Stations.all.size) {
            state = state.copy(progress = state.progress.copy(station = p.station.coerceIn(1, Stations.all.size)))
        }
        // Un Turbo imposible se ajusta al tope (o se pierde, si no es un número).
        val turbo = state.progress.turboSeconds
        if (turbo !in 0.0..Balance.TURBO_MAX_SECONDS) {
            state = state.copy(progress = state.progress.copy(turboSeconds = if (turbo > 0.0) Balance.TURBO_MAX_SECONDS else 0.0))
        }
        // Una nevada o una nube imposibles (×3 para siempre, o nunca más nubes) vuelven a la calma.
        val w = state.weather
        if (w.nextCloudIn !in 0.0..Balance.CLOUD_MAX_SECONDS || w.cloudLeft !in 0.0..Balance.CLOUD_SECONDS ||
            w.snowLeft !in 0.0..Balance.SNOW_SECONDS
        ) {
            state = state.copy(weather = Weather())
        }
        return state.copy(zone = state.zone.coerceIn(1, state.station.lastZone))
    }
}
