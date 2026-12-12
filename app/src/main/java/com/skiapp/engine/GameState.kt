package com.skiapp.engine

import com.skiapp.data.Balance
import com.skiapp.data.FirstMountain
import com.skiapp.data.StationDef
import com.skiapp.data.Stations
import kotlinx.serialization.Serializable

/**
 * Estado completo y serializable de una partida. Es inmutable: el motor devuelve copias.
 * Los mapas usan ids de texto para que añadir contenido no rompa partidas guardadas.
 *
 * Arriba está la temporada en curso, que empieza de cero al cerrarla; en [progress] y en los
 * últimos campos, lo que se conserva para siempre.
 */
@Serializable
data class GameState(
    val version: Int = CURRENT_VERSION,
    // ------------------------------------------------------------------ Temporada en curso
    val money: Double = 0.0,
    /** Dinero ganado en la temporada (no baja al gastar): de él salen los Cristales. */
    val totalEarned: Double = 0.0,
    val totalSkiers: Double = 0.0,
    val taps: Long = 0,
    /** Tiempo de juego activo de la temporada (los récords se miden con él). */
    val playSeconds: Double = 0.0,
    val reputation: Double = Balance.REP_START,
    /** Zona más alta abierta (1–3). */
    val zone: Int = 1,
    /** Unidades compradas de cada generador de afluencia. */
    val generators: Map<String, Int> = emptyMap(),
    /** Unidades compradas de cada servicio. */
    val services: Map<String, Int> = emptyMap(),
    /** Nivel de cada remonte (0 = sin construir; 1 = su tipo mínimo; cada nivel sube un tipo). */
    val lifts: Map<String, Int> = mapOf(FirstMountain.map.startLift to 1),
    /** Nivel de cada pista (0 = cerrada). */
    val slopes: Map<String, Int> = mapOf(FirstMountain.map.startSlope to 1),
    val upgrades: Set<String> = emptySet(),
    /** La nube y la nevada (también vuelven a empezar con cada temporada). */
    val weather: Weather = Weather(),
    // ------------------------------------------------------------------ Para siempre
    /** Elementos de interfaz ya desvelados (pestañas, tarjetas): una vez vistos, no desaparecen. */
    val revealed: Set<String> = setOf("gen:taquillero"),
    /** Cristales, ventajas, récords y totales: lo que sobrevive al cierre de temporada. */
    val progress: Progress = Progress(),
    /** Lo comprado con dinero real: sobrevive a todo, también al reinicio. */
    val purchases: Purchases = Purchases(),
    /** Hora del reloj (ms) en la que se vio la partida por última vez, para el progreso offline. */
    val lastSeenEpochMs: Long = 0L,
    // ------------------------------------------------------------------ Mensajes, uno por partida
    /**
     * Ya se ha cerrado el mensaje de inicio. Una partida nueva empieza sin verlo
     * ([GameEngine.newGame]); las guardadas antes de que existiera, sin el campo, no lo enseñan.
     */
    val introSeen: Boolean = true,
    /** Ya se ha cerrado el mensaje de la Cumbre ([GameEngine.showsSummitTip]). Igual que [introSeen]. */
    val summitTipSeen: Boolean = true,
    // ------------------------------------------------------------------ Ajustes
    /** Música de fondo. Encendida por defecto: las partidas guardadas sin el campo la tienen. */
    val music: Boolean = true,
    /** Efectos de sonido: la Taquilla, las compras y los avisos. */
    val effects: Boolean = true,
    val vibration: Boolean = true,
    /** Avisar cuando, con la app cerrada, se llene el tope offline. */
    val notifyFull: Boolean = true,
    /** Ya se pidió el permiso de los avisos (tras la primera vuelta): no se vuelve a pedir solo. */
    val notifyAsked: Boolean = false,
    /** Dinero infinito, para probar el juego (se enciende solo en la versión de pruebas). */
    val infiniteMoney: Boolean = false,
    /** El dinero que había al encender el dinero infinito: vuelve al apagarlo. */
    val moneyBeforeInfinite: Double = 0.0,
) {
    fun generatorCount(id: String): Int = generators[id] ?: 0
    fun serviceCount(id: String): Int = services[id] ?: 0
    fun liftLevel(id: String): Int = lifts[id] ?: 0
    fun slopeLevel(id: String): Int = slopes[id] ?: 0
    fun hasUpgrade(id: String): Boolean = id in upgrades
    fun isRevealed(key: String): Boolean = key in revealed

    /** Estación en la que se juega: su mapa y sus tablas. */
    val station: StationDef get() = Stations.get(progress.station)

    /** Estadísticas de toda la partida: las temporadas cerradas más la actual. */
    val lifetimeEarned: Double get() = progress.pastEarned + totalEarned
    val lifetimeSkiers: Double get() = progress.pastSkiers + totalSkiers
    val lifetimeTaps: Long get() = progress.pastTaps + taps
    val lifetimeSeconds: Double get() = progress.pastSeconds + playSeconds

    companion object {
        /** 1: v0.1 (una sola temporada). 2: temporadas y Cristales ([progress]). */
        const val CURRENT_VERSION = 2
    }
}

/**
 * Nube y nevada, contadas en segundos de juego activo: solo avanzan con la app abierta (en el tick)
 * y no dependen de la hora del reloj, así que los cambios de hora no les afectan.
 */
@Serializable
data class Weather(
    /** Segundos de juego hasta que salga la próxima nube. */
    val nextCloudIn: Double = Balance.CLOUD_MIN_SECONDS,
    /** Segundos que le quedan a la nube cruzando el cielo (0 = no hay nube). */
    val cloudLeft: Double = 0.0,
    /** Segundos que le quedan a la nevada (0 = no nieva). */
    val snowLeft: Double = 0.0,
) {
    val cloud: Boolean get() = cloudLeft > 0.0
    val snowing: Boolean get() = snowLeft > 0.0
}

/** Lo que se conserva al cerrar una temporada. */
@Serializable
data class Progress(
    /** Estación activa (1 = la primera). */
    val station: Int = 1,
    /** Temporadas cerradas en total. */
    val seasons: Int = 0,
    /** Cristales por gastar en la tienda. */
    val crystals: Long = 0,
    /** Cristales ganados en total: cada uno da +2 % de ingresos aunque se haya gastado. */
    val crystalsEarned: Long = 0,
    /** Ventajas compradas en la tienda. */
    val perks: Set<String> = emptySet(),
    /** Mejor tiempo (s de juego de la temporada) en abrir cada zona, con clave «estación:zona». */
    val records: Map<String, Double> = emptyMap(),
    /** Logros conseguidos: cada uno da +1 % de ingresos para siempre. */
    val achievements: Set<String> = emptySet(),
    /** Cuántos logros había la última vez que se abrió Progreso (el punto del HUD avisa de los nuevos). */
    val achievementsSeen: Int = 0,
    /**
     * Segundos de Turbo que quedan (×2 ingresos). Bajan jugando y con la app cerrada, y siguen al
     * cerrar la temporada.
     */
    val turboSeconds: Double = 0.0,
    // Totales de las temporadas ya cerradas (las estadísticas les suman la temporada actual).
    val pastEarned: Double = 0.0,
    val pastSkiers: Double = 0.0,
    val pastTaps: Long = 0,
    val pastSeconds: Double = 0.0,
) {
    fun hasPerk(id: String): Boolean = id in perks

    val turbo: Boolean get() = turboSeconds > 0.0

    /** Bonus de ingresos permanente: +2 % por Cristal ganado y +1 % por logro (0,5 = +50 %). */
    val incomeBonus: Double
        get() = Balance.CRYSTAL_BONUS * crystalsEarned + Balance.ACHIEVEMENT_BONUS * achievements.size

    companion object {
        fun recordKey(station: Int, zone: Int) = "$station:$zone"
    }
}

/**
 * Lo comprado con dinero real ([com.skiapp.data.Products]). Nunca se pierde: ni al cerrar la
 * temporada, ni al mudarse, ni al reiniciar la partida ([GameEngine.reset] devuelve los Cristales).
 */
@Serializable
data class Purchases(
    /** Ingresos ×2 para siempre. */
    val doubleIncome: Boolean = false,
    /** Cristales comprados en total, también los ya gastados: al reiniciar vuelven todos. */
    val crystalsBought: Long = 0,
    /**
     * Las compras ya dadas, por su token de Google Play. Play vuelve a mandar una compra hasta que se
     * consume o se confirma: con el token no se da dos veces.
     */
    val tokens: Set<String> = emptySet(),
    /** Día del calendario del móvil (días desde 1970) en que salió la última oferta; -1, nunca. */
    val offerDay: Long = -1,
)

/** Cuántas unidades se compran de una vez en las tarjetas que lo admiten. */
enum class BuyMode(val quantity: Int) {
    ONE(1), TEN(10), MAX(Int.MAX_VALUE)
}

enum class Bottleneck { NONE, LIFTS, SLOPES }
