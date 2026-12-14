package com.skiapp.sound

import android.app.Application
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.skiapp.R
import java.time.Duration
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowMediaPlayer

/**
 * Prueba de humo del sonido de verdad ([AndroidAudio]) con los archivos de la app, en el Android de
 * Robolectric: SoundPool y MediaPlayer son de mentira (no suena nada), pero se ve qué se les pide.
 * Solo con `./gradlew test -PuiTests`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AndroidAudioTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val main = shadowOf(Looper.getMainLooper())

    /** Los MediaPlayer que se crean, por orden. */
    private val players = ArrayList<Pair<MediaPlayer, ShadowMediaPlayer>>()

    @Before
    fun media() {
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(80_000, 0) }
        ShadowMediaPlayer.setCreateListener { player, shadow -> players += player to shadow }
    }

    @After
    fun reset() = ShadowMediaPlayer.resetStaticState()

    @Test
    fun `los efectos suenan cuando ya estan cargados, con su prioridad, y no tras soltarlo`() {
        val audio = AndroidAudio(app)
        val pool = shadowOf(audio.pool)
        audio.play(Sfx.TAP_1, 1f)
        assertFalse("aún sin cargar", pool.wasResourcePlayed(R.raw.sfx_tap_1))

        for (sfx in Sfx.entries) pool.notifyResourceLoaded(SoundFiles.effect(sfx), true)
        audio.play(Sfx.TAP_1, 3f)
        val tap = pool.getResourcePlaybacks(R.raw.sfx_tap_1).single()
        assertEquals("la velocidad, como mucho ×2", 2f, tap.rate)
        assertEquals(0, tap.priority)
        assertEquals(0, tap.loop)
        audio.play(Sfx.ZONE, 1f)
        assertEquals(3, pool.getResourcePlaybacks(R.raw.sfx_zone).single().priority)

        audio.release()
        audio.play(Sfx.TAP_2, 1f)
        assertFalse(pool.wasResourcePlayed(R.raw.sfx_tap_2))
    }

    @Test
    fun `la musica entra con un fundido, con el siguiente reproductor ya preparado, y sale con otro`() {
        val audio = AndroidAudio(app)
        val manager = shadowOf(app.getSystemService(AudioManager::class.java))
        assertTrue(audio.requestFocus {})
        assertNotNull(manager.lastAudioFocusRequest)

        audio.music(true)
        main.idle()
        val (first, firstShadow) = players[0]
        assertTrue(first.isPlaying)
        // El de después se prepara sin parar el hilo principal, para encadenarlo detrás.
        assertEquals(2, players.size)
        assertEquals(ShadowMediaPlayer.State.PREPARED, players[1].second.state)
        assertTrue("empieza bajito", firstShadow.leftVolume < 0.1f)
        main.idleFor(Duration.ofMillis(1_500))
        assertEquals(1f, firstShadow.leftVolume, 1e-3f)
        assertEquals(1f, players[1].second.leftVolume, 1e-3f)

        // Un aviso grande la baja 6 dB y luego vuelve.
        audio.duck(2_000)
        main.idleFor(Duration.ofMillis(500))
        assertEquals(0.5f, firstShadow.leftVolume, 1e-3f)
        main.idleFor(Duration.ofMillis(2_500))
        assertEquals(1f, firstShadow.leftVolume, 1e-3f)

        audio.music(false)
        main.idleFor(Duration.ofMillis(600))
        assertFalse("se pausa al acabar el fundido", first.isPlaying)
        assertEquals(0f, firstShadow.leftVolume, 1e-3f)

        audio.release()
        assertEquals(ShadowMediaPlayer.State.END, firstShadow.state)
        assertNotNull(manager.lastAbandonedAudioFocusRequest)
    }

    @Test
    fun `al acabar una vuelta, el siguiente pasa a ser el que suena y se prepara otro`() {
        val audio = AndroidAudio(app)
        audio.music(true)
        main.idle()
        val (first, firstShadow) = players[0]
        val second = players[1].first

        // El primero acaba: el segundo ya había empezado solo (encadenado) y se prepara un tercero.
        firstShadow.invokeCompletionListener()
        main.idle()
        assertEquals(ShadowMediaPlayer.State.END, firstShadow.state)
        assertEquals(3, players.size)
        assertEquals(ShadowMediaPlayer.State.PREPARED, players[2].second.state)
        assertFalse(first === second)

        audio.release()
        assertEquals(ShadowMediaPlayer.State.END, players[1].second.state)
        assertEquals(ShadowMediaPlayer.State.END, players[2].second.state)
    }
}
