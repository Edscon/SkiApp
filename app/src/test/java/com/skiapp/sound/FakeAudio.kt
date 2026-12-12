package com.skiapp.sound

/**
 * Sonido de mentira para los tests: apunta lo que se le pide. El foco se concede o no según
 * [focusGranted], y [focus] manda un cambio como lo haría Android.
 */
class FakeAudio(var focusGranted: Boolean = true, var otherMusic: Boolean = false) : AudioOut {
    /** Los efectos que han sonado, con su velocidad. */
    val played = ArrayList<Pair<Sfx, Float>>()
    val sfx: List<Sfx> get() = played.map { it.first }

    /** La música está sonando. */
    var music = false
        private set

    /** Veces que se ha pedido que empiece. */
    var musicStarts = 0
        private set
    var effectsPaused = false
        private set

    /** Las bajadas de la música (ms). */
    val ducks = ArrayList<Long>()
    var focusHeld = false
        private set
    var focusRequests = 0
        private set
    var released = false
        private set

    /** El último a quien avisar del foco (aunque ya se haya soltado: un aviso puede llegar tarde). */
    private var listener: ((FocusChange) -> Unit)? = null

    fun focus(change: FocusChange) = checkNotNull(listener)(change)

    override fun play(sfx: Sfx, rate: Float) {
        played += sfx to rate
    }

    override fun pauseEffects(paused: Boolean) {
        effectsPaused = paused
    }

    override fun music(playing: Boolean) {
        if (playing) musicStarts++
        music = playing
    }

    override fun duck(millis: Long) {
        ducks += millis
    }

    override fun requestFocus(onChange: (FocusChange) -> Unit): Boolean {
        focusRequests++
        if (!focusGranted) return false
        focusHeld = true
        listener = onChange
        return true
    }

    override fun abandonFocus() {
        focusHeld = false
    }

    override fun otherMusicActive() = otherMusic

    override fun release() {
        released = true
    }
}
