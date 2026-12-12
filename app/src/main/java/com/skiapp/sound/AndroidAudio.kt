package com.skiapp.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.RawRes
import androidx.annotation.VisibleForTesting

/**
 * El sonido de verdad, para una pantalla: se crea con ella y se suelta con ella ([release]).
 *
 * - **Efectos con SoundPool.** Se cargan todos al crearlo (SoundPool los descodifica en su propio
 *   hilo) y al tocar solo se reproducen. Hasta que uno está cargado, no suena.
 * - **Música con dos MediaPlayer encadenados** ([MusicLoop]), con los fundidos y la bajada de
 *   [MusicLevel]. MediaPlayer lee el archivo poco a poco: no se descodifica entero.
 * - **Foco de audio** solo para la música; los efectos no lo piden.
 *
 * Todo pasa en el hilo principal.
 */
class AndroidAudio(context: Context) : AudioOut {
    private val app = context.applicationContext
    private val manager: AudioManager = app.getSystemService(AudioManager::class.java)
    private val main = Handler(Looper.getMainLooper())

    @VisibleForTesting
    internal val pool: SoundPool = SoundPool.Builder().setMaxStreams(MAX_STREAMS).setAudioAttributes(EFFECTS).build()

    /** El id de SoundPool de cada efecto (0, sin archivo) y si ya se ha cargado. */
    private val samples = IntArray(Sfx.entries.size)
    private val loaded = BooleanArray(Sfx.entries.size)

    private val loop: MusicLoop? = SoundFiles.MUSIC.takeIf { it != 0 }?.let { MusicLoop(app, it) }
    private val level = MusicLevel()
    private var wanted = false
    private var focusRequest: AudioFocusRequest? = null
    private var released = false

    /** Ajusta el volumen de la música mientras cambia, y la pausa al acabar el fundido de salida. */
    private val step = object : Runnable {
        override fun run() {
            val loop = loop ?: return
            val now = SystemClock.uptimeMillis()
            loop.volume(MUSIC_VOLUME * level.at(now))
            if (!wanted && level.silent(now)) loop.pause()
            if (!level.settled(now)) main.postDelayed(this, STEP_MILLIS)
        }
    }

    init {
        pool.setOnLoadCompleteListener { _, sample, status ->
            val i = samples.indexOf(sample)
            if (status == 0 && i >= 0) loaded[i] = true
        }
        for (sfx in Sfx.entries) {
            val res = SoundFiles.effect(sfx)
            if (res != 0) samples[sfx.ordinal] = pool.load(app, res, 1)
        }
    }

    override fun play(sfx: Sfx, rate: Float) {
        if (released || !loaded[sfx.ordinal]) return
        pool.play(samples[sfx.ordinal], 1f, 1f, sfx.priority, 0, rate.coerceIn(0.5f, 2f))
    }

    override fun pauseEffects(paused: Boolean) {
        if (released) return
        if (paused) pool.autoPause() else pool.autoResume()
    }

    override fun music(playing: Boolean) {
        val loop = loop ?: return
        if (released) return
        wanted = playing
        val now = SystemClock.uptimeMillis()
        level.fade(if (playing) 1f else 0f, now, if (playing) FADE_IN_MILLIS else FADE_OUT_MILLIS)
        if (playing) loop.play(MUSIC_VOLUME * level.at(now))
        restartSteps()
    }

    override fun duck(millis: Long) {
        if (loop == null || released) return
        level.duck(SystemClock.uptimeMillis(), millis)
        restartSteps()
    }

    private fun restartSteps() {
        main.removeCallbacks(step)
        main.post(step)
    }

    override fun requestFocus(onChange: (FocusChange) -> Unit): Boolean {
        // Sin música que poner no se pide: la de otra app seguiría sin motivo.
        if (released || loop == null) return false
        abandonFocus()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(MUSIC)
            .setOnAudioFocusChangeListener(
                { change ->
                    when (change) {
                        AudioManager.AUDIOFOCUS_GAIN -> onChange(FocusChange.GAIN)
                        AudioManager.AUDIOFOCUS_LOSS -> onChange(FocusChange.LOSS)
                        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> onChange(FocusChange.LOSS_TRANSIENT)
                        // Si basta con bajar el volumen, desde Android 8 lo baja el sistema solo.
                        else -> Unit
                    }
                },
                main,
            )
            .build()
        focusRequest = request
        return manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    override fun abandonFocus() {
        focusRequest?.let { manager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    override fun otherMusicActive(): Boolean = manager.isMusicActive && loop?.playing != true

    override fun release() {
        if (released) return
        released = true
        main.removeCallbacks(step)
        abandonFocus()
        pool.release()
        loop?.release()
    }

    private companion object {
        /** Efectos a la vez: con más, SoundPool corta el de menos prioridad. */
        const val MAX_STREAMS = 8

        /** El volumen de la música: el archivo ya va a su nivel (−23 LUFS). */
        const val MUSIC_VOLUME = 1f
        const val FADE_IN_MILLIS = 1_200L
        const val FADE_OUT_MILLIS = 400L

        /** Cada cuánto se ajusta el volumen mientras cambia (el sistema suaviza cada paso). */
        const val STEP_MILLIS = 25L
    }
}

private val EFFECTS: AudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_GAME)
    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
    .build()

private val MUSIC: AudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_GAME)
    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
    .build()

/**
 * La música en bucle, sin hueco al dar la vuelta: dos MediaPlayer encadenados con
 * [MediaPlayer.setNextMediaPlayer]. Cuando uno acaba, el siguiente empieza en el mismo instante;
 * mientras suena, se prepara el de después. (Con `setLooping`, al acabar vuelve a buscar el
 * principio, y en algunos móviles se oye un hueco.)
 */
private class MusicLoop(private val context: Context, @RawRes private val res: Int) {
    private var current: MediaPlayer? = null
    private var next: MediaPlayer? = null

    /** [next] ya está preparado y encadenado detrás de [current]. */
    private var linked = false
    private var volume = 0f

    var playing = false
        private set

    fun play(volume: Float) {
        volume(volume)
        val player = current ?: (create()?.also { prepared(it) } ?: return)
        if (!player.isPlaying) player.start()
        playing = true
    }

    fun pause() {
        current?.takeIf { it.isPlaying }?.pause()
        playing = false
    }

    fun volume(v: Float) {
        volume = v
        current?.setVolume(v, v)
        next?.setVolume(v, v)
    }

    fun release() {
        current?.release()
        next?.release()
        current = null
        next = null
        linked = false
        playing = false
    }

    /** Lo crea y lo prepara ya (el primero, al empezar la música). */
    private fun create(): MediaPlayer? = player()?.let {
        try {
            it.prepare()
            it
        } catch (e: Exception) {
            it.release()
            null
        }
    }

    /** [player] pasa a ser el que suena: se prepara el siguiente, sin parar el hilo principal. */
    private fun prepared(player: MediaPlayer) {
        current = player
        linked = false
        val n = player() ?: return
        next = n
        n.setOnPreparedListener {
            if (current === player && next === n) {
                player.setNextMediaPlayer(n)
                linked = true
            }
        }
        n.prepareAsync()
    }

    private fun onCompletion(done: MediaPlayer) {
        if (done !== current) return
        val n = next
        if (n != null && linked) {
            // El siguiente ya ha empezado solo: pasa a ser el actual y se prepara otro.
            next = null
            done.release()
            prepared(n)
        } else {
            // No llegó a encadenarse: vuelve a empezar este (con un pequeño hueco).
            done.seekTo(0)
            if (playing) done.start()
        }
    }

    /** Un MediaPlayer con el archivo, sin preparar. Si algo falla, null: no hay música. */
    private fun player(): MediaPlayer? {
        val player = MediaPlayer()
        return try {
            player.setAudioAttributes(MUSIC)
            context.resources.openRawResourceFd(res).use { player.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            player.setVolume(volume, volume)
            player.setOnCompletionListener { onCompletion(it) }
            // Un error deja la música en silencio, sin cerrar la app.
            player.setOnErrorListener { _, _, _ ->
                release()
                true
            }
            player
        } catch (e: Exception) {
            player.release()
            null
        }
    }
}
