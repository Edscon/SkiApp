package com.skiapp.sound

/**
 * El volumen de la música en cada momento, de 0 a 1: el fundido de entrada al empezar o al volver a
 * la app, el de salida antes de pausar, y 6 dB menos (×0,5) mientras suena un efecto largo. Sin
 * Android: [AndroidAudio] lo lee cada pocos milisegundos mientras cambia.
 */
internal class MusicLevel {
    private var from = 0f
    private var to = 0f
    private var start = 0L
    private var length = 1L

    private var duckStart = Sound.NEVER
    private var duckEnd = Sound.NEVER

    /** Empieza un fundido de [millis] desde el volumen de ahora hasta [target] (0 o 1). */
    fun fade(target: Float, now: Long, millis: Long) {
        from = fadeAt(now)
        to = target
        start = now
        length = millis.coerceAtLeast(1)
    }

    /** Baja la música durante [millis]. Si ya estaba bajando o subiendo, sigue desde donde está. */
    fun duck(now: Long, millis: Long) {
        val depth = depthAt(now)
        duckStart = now - (depth * DUCK_ATTACK).toLong()
        duckEnd = maxOf(duckEnd, now + millis)
    }

    /** El volumen en [now]. El fundido va al cuadrado: entra suave y sale deprisa. */
    fun at(now: Long): Float {
        val f = fadeAt(now)
        return f * f * (1f - (1f - DUCKED) * depthAt(now))
    }

    /** Ya no cambia: no hace falta seguir ajustándolo. */
    fun settled(now: Long): Boolean = now - start >= length && now >= duckEnd + DUCK_RELEASE

    /** Ha acabado un fundido de salida: ya se puede pausar. */
    fun silent(now: Long): Boolean = to == 0f && now - start >= length

    private fun fadeAt(now: Long): Float {
        val p = ((now - start).toFloat() / length).coerceIn(0f, 1f)
        return from + (to - from) * p
    }

    /** Cuánto está bajada, de 0 (nada) a 1 (los 6 dB). */
    private fun depthAt(now: Long): Float {
        if (now < duckStart) return 0f
        val down = ((now - duckStart).toFloat() / DUCK_ATTACK).coerceIn(0f, 1f)
        val up = ((now - duckEnd).toFloat() / DUCK_RELEASE).coerceIn(0f, 1f)
        return down * (1f - up)
    }

    companion object {
        /** −6 dB. */
        const val DUCKED = 0.5f
        const val DUCK_ATTACK = 120L
        const val DUCK_RELEASE = 600L
    }
}
