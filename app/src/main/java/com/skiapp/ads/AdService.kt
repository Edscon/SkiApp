package com.skiapp.ads

import android.app.Activity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Anuncios recompensados, siempre opcionales. La pantalla solo enseña un botón de anuncio mientras
 * [ready] (hay uno cargado), y el premio llega por [show] solo cuando el SDK confirma que se ha
 * visto entero. Los premios en sí son funciones del motor (`GameEngine.grantTurbo`…).
 */
interface AdService {
    /** Hay un anuncio cargado. Sin conexión, o sin consentimiento, se queda en false. */
    val ready: StateFlow<Boolean>

    /**
     * Hay que ofrecer «Privacidad de anuncios» en Ajustes (lo decide UMP: en la UE, sí). Se ofrece
     * siempre que haga falta, también tras reiniciar la partida, aunque los anuncios aún no hayan
     * vuelto a salir.
     */
    val privacyOptions: StateFlow<Boolean>

    /**
     * Hay un anuncio a pantalla completa (desde que sale hasta que se cierra o falla): mientras tanto,
     * la música y los efectos del juego se pausan. Su volumen no se toca.
     */
    val showing: StateFlow<Boolean>

    /**
     * Pide el consentimiento si hace falta y empieza a cargar anuncios. La pantalla lo llama cuando
     * se desbloquean (nunca al abrir la app por primera vez) y cada vez que se vuelve a la app.
     * Llamarlo otra vez no repite lo que ya está en marcha.
     */
    fun start(activity: Activity)

    /**
     * Mira si hay que ofrecer «Privacidad de anuncios» ([privacyOptions]) sin enseñar ningún
     * formulario ni cargar anuncios. Solo pregunta a UMP si el jugador ya pasó por el consentimiento
     * en este móvil (p. ej. antes de reiniciar la partida): a quien aún no ha llegado a la Zona media
     * no se le pide nada. La pantalla lo llama mientras los anuncios no están desbloqueados.
     */
    fun refreshPrivacy(activity: Activity)

    /** Enseña el anuncio cargado. [onReward] se llama una sola vez, y solo si el SDK da la recompensa. */
    fun show(activity: Activity, onReward: () -> Unit)

    /** Formulario de privacidad, para cambiar el consentimiento. */
    fun showPrivacyOptions(activity: Activity)
}

/** Sin anuncios: nunca hay uno listo, así que no sale ningún botón de anuncio. */
object NoAds : AdService {
    private val never = MutableStateFlow(false).asStateFlow()
    override val ready: StateFlow<Boolean> = never
    override val privacyOptions: StateFlow<Boolean> = never
    override val showing: StateFlow<Boolean> = never
    override fun start(activity: Activity) = Unit
    override fun refreshPrivacy(activity: Activity) = Unit
    override fun show(activity: Activity, onReward: () -> Unit) = Unit
    override fun showPrivacyOptions(activity: Activity) = Unit
}

/**
 * El premio de un anuncio: llega solo cuando el SDK confirma la recompensa, y nunca dos veces. Si
 * el anuncio falla o se cierra antes de tiempo, [earned] no se llama y no pasa nada.
 */
class RewardGate(private val onReward: () -> Unit) {
    private var given = false

    /** El SDK confirma que se ha ganado la recompensa. */
    fun earned() {
        if (given) return
        given = true
        onReward()
    }
}
