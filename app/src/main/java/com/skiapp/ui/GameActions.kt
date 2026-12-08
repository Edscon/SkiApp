package com.skiapp.ui

import com.skiapp.engine.BuyMode

/**
 * Lo que la interfaz puede pedirle al juego. Cada compra devuelve si se ha hecho.
 * La pantalla solo conoce esta interfaz: así se puede dibujar con un estado de prueba.
 */
interface GameActions {
    /** Toque en la Taquilla. Devuelve lo ganado (para el texto flotante). */
    fun tapTicket(): Double
    fun buyGenerator(id: String, mode: BuyMode): Boolean
    fun buyService(id: String, mode: BuyMode): Boolean
    fun buyLift(id: String): Boolean
    fun buySlope(id: String, mode: BuyMode): Boolean
    fun buyUpgrade(id: String): Boolean
    fun unlockZone(): Boolean

    /**
     * Cierra la temporada a cambio de Cristales (solo con la última zona abierta). [adBonus]: se ha
     * visto el anuncio entero, +25 % de Cristales.
     */
    fun closeSeason(adBonus: Boolean = false): Boolean
    /** Cierra la temporada y estrena la estación siguiente, para siempre (con Cristales suficientes). */
    fun moveToNextStation(adBonus: Boolean = false): Boolean
    /** Compra una ventaja de la tienda con Cristales. */
    fun buyPerk(id: String): Boolean
    /** Se ha abierto Progreso: los logros conseguidos ya no son novedad. */
    fun markAchievementsSeen()
    /** Toque en la nube: empieza una nevada (×3 ingresos durante 1 min). */
    fun catchCloud(): Boolean

    // Premios de anuncio: la pantalla solo los pide cuando el SDK confirma la recompensa.
    /** +1 h de Turbo (×2 ingresos), hasta 4 h. */
    fun grantTurbo(): Boolean
    /** Dobla lo ganado fuera del aviso «Mientras no estabas…» (una sola vez). */
    fun doubleOffline(): Boolean

    /** Ajuste: vibrar al tocar y al comprar. */
    fun setVibration(enabled: Boolean)
    /** Ajuste: avisar cuando, con la app cerrada, la estación llegue al tope offline. */
    fun setNotify(enabled: Boolean)
    /** Ya se ha pedido el permiso de los avisos (tras la primera vuelta): no se vuelve a pedir solo. */
    fun markNotifyAsked()
    /** Ajuste de la versión de pruebas: dinero infinito; al apagarlo vuelve el dinero de antes. */
    fun setInfiniteMoney(enabled: Boolean)
    /** Borra la partida (conserva los ajustes). */
    fun resetGame()
    /** Cierra el aviso «Mientras no estabas…». */
    fun dismissOffline()
    /** Quita el aviso breve que se está enseñando sobre la montaña. */
    fun dismissNotice()
    /** Cierra el mensaje de inicio: no vuelve a salir en esta partida. */
    fun dismissIntro()
    /** Cierra el mensaje de la Cumbre: no vuelve a salir en esta partida. */
    fun dismissSummitTip()
}

/** Aviso breve que aparece unos segundos sobre la montaña. */
sealed interface Notice {
    /** Se ha abierto una zona: en cuánto tiempo de temporada y si mejora el récord anterior. */
    data class ZoneOpened(val zone: Int, val seconds: Double, val record: Boolean) : Notice
    /** Empieza la temporada [season] con este bonus de ingresos (0,5 = +50 %). */
    data class SeasonStarted(val season: Int, val bonus: Double) : Notice
    /** Se estrena la estación [station] con este bonus de ingresos. */
    data class StationOpened(val station: Int, val bonus: Double) : Notice
    /** Logros recién conseguidos (varios a la vez van en un solo aviso). */
    data class AchievementsEarned(val ids: List<String>) : Notice
    /** Empieza una nevada. */
    data object SnowStarted : Notice
    /** La partida guardada no se ha podido leer: hay una copia aparte y se empieza una nueva. */
    data object SaveUnreadable : Notice
}
