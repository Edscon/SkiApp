package com.skiapp.ui

import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
import com.skiapp.engine.Progress

/**
 * Partidas de la Gran Estación sacadas de la partida del bot del test de ritmo (su primera temporada
 * allí), para que las capturas enseñen una estación equilibrada y no una inventada.
 */
object GreatFixtures {
    private val progress = Progress(
        station = 2, seasons = 4, crystals = 25, crystalsEarned = 90,
        perks = setOf("capital", "plantilla", "telesilla", "vigilantes"),
        records = mapOf("1:2" to 221.0, "1:3" to 2_103.0),
    )

    /** A los 6 min de estrenarla, en el Valle. */
    val valle: GameState = GameEngine.newGame().copy(
        money = 17_600.0, totalEarned = 411_577.0, taps = 720, playSeconds = 360.0, reputation = 5.0,
        generators = mapOf("taquillero" to 20, "cartel" to 16, "web" to 5),
        lifts = mapOf("valle" to 5, "solana" to 4, "abedul" to 3),
        slopes = mapOf("corzo" to 9, "liebre" to 7, "solana" to 5, "arroyo" to 5, "abedul" to 2),
        services = mapOf("cafeteria" to 18, "alquiler" to 11),
        upgrades = setOf("engrase", "menu", "tpv", "pisapistas", "fidelidad", "premium"),
        progress = progress,
    )

    /** A los 45 min, con los Lagos abiertos y el snowpark recién estrenado. */
    val lagos: GameState = GameEngine.newGame().copy(
        zone = 2, money = 7.5e9, totalEarned = 9.13e10, taps = 5_400, playSeconds = 2_700.0, reputation = 5.0,
        generators = mapOf("taquillero" to 47, "cartel" to 44, "web" to 39, "autobus" to 29, "agencia" to 18, "hotel" to 7, "tren" to 2),
        lifts = mapOf("valle" to 17, "solana" to 16, "abedul" to 16, "ibon" to 10, "laguna" to 10),
        slopes = mapOf(
            "corzo" to 22, "liebre" to 21, "solana" to 16, "arroyo" to 16, "abedul" to 12,
            "ibon" to 11, "laguna" to 11, "parque" to 4, "nutria" to 6, "garza" to 5,
        ),
        services = mapOf("cafeteria" to 59, "alquiler" to 53, "escuela" to 47, "tienda" to 40),
        upgrades = setOf(
            "engrase", "menu", "tpv", "pisapistas", "fidelidad", "premium", "uniformes", "megafonia", "monitores",
            "torniquetes", "luminosos", "escaparate", "app", "patrulla", "temporada", "forfait_lagos", "web_idiomas",
            "autobuses_e", "app_gran",
        ),
        progress = progress.copy(records = progress.records + ("2:2" to 634.0)),
    )

    /** A las 2 h 22 min, recién abiertos los Picos, con el teleférico de pico a pico. */
    val picos: GameState = GameEngine.newGame().copy(
        zone = 4, money = 7.25e14, totalEarned = 1.42e16, taps = 17_040, playSeconds = 8_520.0, reputation = 5.0,
        generators = mapOf(
            "taquillero" to 77, "cartel" to 74, "web" to 69, "autobus" to 63, "agencia" to 58,
            "hotel" to 47, "tren" to 37, "aeropuerto" to 30, "ave" to 20, "internacional" to 10,
        ),
        lifts = mapOf(
            "valle" to 27, "solana" to 26, "abedul" to 26, "ibon" to 21, "laguna" to 21,
            "morrena" to 19, "hielo" to 19, "seracs" to 19, "pico_norte" to 15, "teleferico" to 12,
        ),
        slopes = mapOf(
            "corzo" to 35, "liebre" to 35, "solana" to 30, "arroyo" to 30, "abedul" to 25,
            "ibon" to 22, "laguna" to 22, "parque" to 17, "nutria" to 18, "garza" to 18,
            "morrena" to 17, "hielo" to 17, "seracs" to 13, "cornisa" to 14, "grieta" to 13,
            "norte" to 11, "vertigo" to 11, "helada" to 16, "corredor" to 11, "gran_bajada" to 11,
        ),
        services = mapOf(
            "cafeteria" to 97, "alquiler" to 91, "escuela" to 84, "tienda" to 77,
            "restaurante" to 52, "apres" to 46, "balneario" to 39, "helisqui" to 32,
        ),
        upgrades = setOf(
            "engrase", "menu", "tpv", "pisapistas", "fidelidad", "premium", "uniformes", "megafonia", "monitores",
            "torniquetes", "luminosos", "escaparate", "app", "patrulla", "temporada", "forfait_lagos", "web_idiomas",
            "autobuses_e", "app_gran", "marca", "terraza", "rampas", "cabinas_xl", "paquetes", "dj", "spa", "termas",
            "colas_vip", "pisapistas_gps", "forfait_glaciar", "forfait_digital", "heli_doble",
        ),
        progress = progress.copy(records = progress.records + mapOf("2:2" to 634.0, "2:3" to 4_785.0, "2:4" to 8_423.0)),
    )
}
