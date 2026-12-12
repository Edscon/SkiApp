package com.skiapp.sound

/**
 * Lo que suena de verdad. La real usa SoundPool para los efectos y MediaPlayer para la música
 * ([AndroidAudio]); la de los tests apunta lo que se le pide. Qué suena y cuándo lo decide [Sound]:
 * aquí solo se obedece.
 */
interface AudioOut {
    /** Suena [sfx] a la velocidad [rate] (1, tal cual; más alta, más agudo y más corto). Sin cargar aún, nada. */
    fun play(sfx: Sfx, rate: Float = 1f)

    /** Pausa (true) o reanuda (false) los efectos que estén sonando. */
    fun pauseEffects(paused: Boolean)

    /** La música en bucle: suena con un fundido de entrada (true) o se pausa tras uno de salida (false). */
    fun music(playing: Boolean)

    /** Baja la música 6 dB durante [millis] y la vuelve a subir: mientras suena un efecto largo. */
    fun duck(millis: Long)

    /**
     * Pide el foco de audio para la música. Devuelve si se ha concedido; después, sus cambios llegan
     * a [onChange] (en el hilo principal) hasta [abandonFocus].
     */
    fun requestFocus(onChange: (FocusChange) -> Unit): Boolean

    fun abandonFocus()

    /** Ya suena música de otra app (la del juego no cuenta). */
    fun otherMusicActive(): Boolean

    /** Lo suelta todo: no vuelve a sonar. */
    fun release()
}

/** Cambios del foco de audio, desde que se pide hasta que se suelta. */
enum class FocusChange {
    /** Vuelve tras una pérdida breve. */
    GAIN,

    /** Otra app lo ha pedido para siempre (otra música): la del juego no vuelve sola. */
    LOSS,

    /** Una pérdida breve (una llamada, un aviso de voz): se pausa y sigue al volver. */
    LOSS_TRANSIENT,
}

/** Sin sonido: lo que usan la pantalla de los tests y las capturas. */
object NoAudio : AudioOut {
    override fun play(sfx: Sfx, rate: Float) = Unit
    override fun pauseEffects(paused: Boolean) = Unit
    override fun music(playing: Boolean) = Unit
    override fun duck(millis: Long) = Unit
    override fun requestFocus(onChange: (FocusChange) -> Unit) = true
    override fun abandonFocus() = Unit
    override fun otherMusicActive() = false
    override fun release() = Unit
}
