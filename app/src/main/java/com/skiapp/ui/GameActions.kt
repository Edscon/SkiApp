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

    /** Acciones que no hacen nada (vistas previas y capturas). */
    object None : GameActions {
        override fun tapTicket() = 0.0
        override fun buyGenerator(id: String, mode: BuyMode) = false
        override fun buyService(id: String, mode: BuyMode) = false
        override fun buyLift(id: String) = false
        override fun buySlope(id: String, mode: BuyMode) = false
        override fun buyUpgrade(id: String) = false
        override fun unlockZone() = false
    }
}
