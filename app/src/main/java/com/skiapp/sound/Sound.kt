package com.skiapp.sound

import kotlin.random.Random

/**
 * Qué suena y cuándo. Junta lo que pasa en el juego ([moment]) con los ajustes, el ciclo de vida de
 * la app, los anuncios y el foco de audio, y se lo pide a [out]. Sin Android: se prueba en la JVM.
 *
 * Efectos:
 * - Solo con «Efectos» encendido, la app delante y sin anuncio en pantalla.
 * - La Taquilla y las compras llevan tope: como mucho 8 por segundo y 3 a la vez.
 * - Las compras seguidas (menos de 1,5 s entre una y otra) suben por la escala: do, re, mi y sol, y
 *   vuelta a empezar.
 * - Los avisos grandes bajan la música mientras suenan, y no se repiten si el mismo vuelve a salir
 *   enseguida (al volver a crearse la pantalla).
 *
 * Música: suena con «Música» encendido, la app delante, sin anuncio y con el foco de audio.
 * - Si otra app se queda el foco (otra música), la del juego se para hasta la próxima vez que se
 *   vuelva a la app. Si lo pierde un momento (una llamada), sigue al recuperarlo.
 * - Si al volver a la app ya suena música de otra, la del juego no arranca: espera a la próxima
 *   vuelta, o a que se encienda a mano en Ajustes.
 * - No arranca hasta saber si está encendida ([settings], al leer la partida).
 *
 * Todo pasa en el hilo principal.
 *
 * @param clock reloj monótono en ms.
 * @param random el tono de la Taquilla (un poco al azar).
 */
class Sound(
    private val out: AudioOut,
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 },
    private val random: Random = Random.Default,
) {
    private enum class Focus {
        /** No se tiene (o se ha soltado). */
        NONE,

        /** Se tiene: la música puede sonar. */
        HELD,

        /** Perdido un momento: vuelve solo. */
        PAUSED,

        /** Perdido para siempre: hasta la próxima vuelta a la app. */
        LOST,
    }

    private var effects = true
    private var musicSetting: Boolean? = null
    private var foreground = false
    private var adShowing = false
    private var otherMusic = false
    private var focus = Focus.NONE
    private var released = false

    /** La música está sonando (o entrando con su fundido). */
    var musicPlaying = false
        private set

    private val taps = Limiter(PER_SECOND, AT_ONCE, TAP_MILLIS)
    private val buys = Limiter(PER_SECOND, AT_ONCE, BUY_MILLIS)
    private var tapVariant = -1
    private var step = 0
    private var lastBuy = NEVER
    private var lastMilestone = NEVER
    private var lastBig: Sfx? = null
    private var lastBigAt = NEVER

    /** Los ajustes «Efectos» y «Música», al leer la partida y cada vez que cambian. */
    fun settings(effects: Boolean, music: Boolean) {
        this.effects = effects
        if (music && musicSetting == false) {
            // Encendida a mano: suena aunque antes sonara otra música.
            otherMusic = false
            if (focus == Focus.LOST) focus = Focus.NONE
        }
        musicSetting = music
        update()
    }

    /** La app pasa a primer plano (true) o a segundo (false). */
    fun foreground(on: Boolean) {
        if (on == foreground || released) return
        foreground = on
        if (on) {
            // Cada vuelta es una oportunidad nueva, salvo que ya suene música de otra app.
            if (focus == Focus.LOST) focus = Focus.NONE
            otherMusic = !musicPlaying && out.otherMusicActive()
        }
        out.pauseEffects(!on || adShowing)
        update()
    }

    /** Empieza (true) o acaba (false) un anuncio a pantalla completa. */
    fun ad(showing: Boolean) {
        if (showing == adShowing || released) return
        adShowing = showing
        if (foreground) out.pauseEffects(showing)
        update()
    }

    /** Ha pasado [m]: suena lo que toque. */
    fun moment(m: Moment) {
        if (!effects || !foreground || adShowing || released) return
        val now = clock()
        when (m) {
            Moment.TAP -> if (taps.allow(now)) {
                tapVariant = (tapVariant + 1) % Sfx.TAPS.size
                out.play(Sfx.TAPS[tapVariant], 1f + (random.nextFloat() * 2f - 1f) * TAP_JITTER)
            }
            Moment.BUY_FLOW -> buy(Sfx.BUY_FLOW, now)
            Moment.BUY_SLOPES -> buy(Sfx.BUY_SLOPES, now)
            Moment.BUY_SERVICES -> buy(Sfx.BUY_SERVICES, now)
            Moment.BUY_UPGRADES -> buy(Sfx.BUY_UPGRADES, now)
            Moment.BUY_PERK -> buy(Sfx.BUY_PERK, now)
            Moment.LIFT -> buy(Sfx.LIFT, now)
            Moment.MILESTONE -> if (now - lastMilestone >= MILESTONE_MILLIS) {
                lastMilestone = now
                out.play(Sfx.MILESTONE)
            }
            Moment.OPEN -> Unit
            Moment.REWARD -> out.play(Sfx.REWARD)
            Moment.ZONE -> big(Sfx.ZONE, now)
            Moment.SEASON -> big(Sfx.SEASON, now)
            Moment.STATION -> big(Sfx.STATION, now)
            Moment.ACHIEVEMENT, Moment.PURCHASE -> big(Sfx.ACHIEVEMENT, now)
            Moment.SNOW -> big(Sfx.SNOW, now)
            Moment.OFFER -> big(Sfx.OFFER, now)
            Moment.OFFLINE -> big(Sfx.OFFLINE, now)
        }
    }

    /** Se cierra la pantalla: se suelta todo. */
    fun release() {
        if (released) return
        released = true
        musicPlaying = false
        if (focus == Focus.HELD || focus == Focus.PAUSED) out.abandonFocus()
        focus = Focus.NONE
        out.release()
    }

    private fun buy(sfx: Sfx, now: Long) {
        if (!buys.allow(now)) return
        step = if (now - lastBuy < STREAK_MILLIS) (step + 1) % STEPS.size else 0
        lastBuy = now
        out.play(sfx, STEPS[step])
    }

    private fun big(sfx: Sfx, now: Long) {
        if (sfx == lastBig && now - lastBigAt < SAME_MILLIS) return
        lastBig = sfx
        lastBigAt = now
        out.play(sfx)
        if (sfx.duckMillis > 0 && musicPlaying) out.duck(sfx.duckMillis)
    }

    private fun update() {
        if (released) return
        val wanted = musicSetting == true && foreground && !adShowing && !otherMusic && focus != Focus.LOST
        if (wanted) {
            if (focus == Focus.NONE) {
                // Sin foco no suena; se vuelve a pedir con el próximo cambio.
                if (!out.requestFocus(::onFocus)) return
                focus = Focus.HELD
            }
            if (focus == Focus.HELD && !musicPlaying) {
                musicPlaying = true
                out.music(true)
            }
        } else {
            stopMusic()
            if (focus == Focus.HELD || focus == Focus.PAUSED) {
                out.abandonFocus()
                focus = Focus.NONE
            }
        }
    }

    private fun stopMusic() {
        if (!musicPlaying) return
        musicPlaying = false
        out.music(false)
    }

    private fun onFocus(change: FocusChange) {
        // Un aviso que llega tarde, cuando ya se ha soltado, no cambia nada.
        if (released || (focus != Focus.HELD && focus != Focus.PAUSED)) return
        when (change) {
            FocusChange.GAIN -> focus = Focus.HELD
            FocusChange.LOSS_TRANSIENT -> {
                focus = Focus.PAUSED
                stopMusic()
            }
            FocusChange.LOSS -> {
                out.abandonFocus()
                focus = Focus.LOST
                stopMusic()
            }
        }
        update()
    }

    internal companion object {
        const val PER_SECOND = 8
        const val AT_ONCE = 3

        /** Lo que dura un toque de la Taquilla con su cola, y una compra. */
        const val TAP_MILLIS = 400L
        const val BUY_MILLIS = 800L

        /** Compras más seguidas que esto suben un grado. */
        const val STREAK_MILLIS = 1_500L

        /** Do, re, mi y sol: las velocidades (semitonos 0, 2, 4 y 7) de cada compra seguida. */
        val STEPS = floatArrayOf(1f, 1.122462f, 1.259921f, 1.498307f)

        /** La Taquilla varía su tono ±0,5 % (unos 9 cents): no desafina con la música. */
        const val TAP_JITTER = 0.005f

        const val MILESTONE_MILLIS = 300L

        /** El mismo aviso grande otra vez antes de esto ya ha sonado. */
        const val SAME_MILLIS = 3_000L

        const val NEVER = Long.MIN_VALUE / 4
    }
}

/**
 * Tope de un tipo de sonido: como mucho [perSecond] en un segundo y [atOnce] a la vez (los que
 * empezaron hace menos de [lengthMillis], lo que dura con su cola). No crea nada al llamarlo.
 */
internal class Limiter(perSecond: Int, private val atOnce: Int, private val lengthMillis: Long) {
    /** Los últimos que han sonado; [next] apunta al más viejo. */
    private val starts = LongArray(perSecond) { Sound.NEVER }
    private var next = 0

    fun allow(now: Long): Boolean {
        if (now - starts[next] < 1_000) return false
        var sounding = 0
        for (t in starts) if (now - t < lengthMillis) sounding++
        if (sounding >= atOnce) return false
        starts[next] = now
        next = (next + 1) % starts.size
        return true
    }
}
