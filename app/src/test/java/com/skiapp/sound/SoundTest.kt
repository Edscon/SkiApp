package com.skiapp.sound

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Qué suena y cuándo: los topes, la escala de las compras, la música con el ciclo de vida, los anuncios y el foco. */
class SoundTest {
    private var now = 1_000_000L
    private val out = FakeAudio()
    private val sound = Sound(out, clock = { now }, random = Random(7))

    /** La app delante y la partida leída. */
    private fun ready(effects: Boolean = true, music: Boolean = true) {
        sound.foreground(true)
        sound.settings(effects, music)
    }

    /** Toca [m] [count] veces, cada [every] ms, y devuelve cuándo sonó cada una. */
    private fun hits(m: Moment, count: Int, every: Long): List<Long> {
        val at = ArrayList<Long>()
        repeat(count) {
            val before = out.played.size
            sound.moment(m)
            if (out.played.size > before) at += now
            now += every
        }
        return at
    }

    @Test
    fun `la musica no arranca hasta leer los ajustes`() {
        sound.foreground(true)
        assertFalse(out.music)
        assertEquals(0, out.focusRequests)
        sound.settings(effects = true, music = true)
        assertTrue(out.music)
        assertTrue(out.focusHeld)
    }

    @Test
    fun `con la musica apagada no suena ni pide el foco`() {
        ready(music = false)
        assertFalse(out.music)
        assertEquals(0, out.focusRequests)
        sound.settings(effects = true, music = true)
        assertTrue(out.music)
        sound.settings(effects = true, music = false)
        assertFalse(out.music)
        assertFalse("se suelta el foco", out.focusHeld)
    }

    @Test
    fun `en segundo plano se pausa todo y al volver sigue`() {
        ready()
        sound.foreground(false)
        assertFalse(out.music)
        assertTrue(out.effectsPaused)
        assertFalse(out.focusHeld)
        sound.moment(Moment.TAP)
        assertTrue(out.played.isEmpty())

        sound.foreground(true)
        assertTrue(out.music)
        assertFalse(out.effectsPaused)
        assertEquals(2, out.musicStarts)
    }

    @Test
    fun `si al volver ya suena musica de otra app la del juego espera a la proxima vuelta`() {
        ready()
        sound.foreground(false)
        out.otherMusic = true
        sound.foreground(true)
        assertFalse(out.music)
        assertFalse("no se le quita el foco a la otra", out.focusHeld)
        // Los efectos sí suenan.
        sound.moment(Moment.BUY_FLOW)
        assertEquals(listOf(Sfx.BUY_FLOW), out.sfx)

        sound.foreground(false)
        out.otherMusic = false
        sound.foreground(true)
        assertTrue(out.music)
    }

    @Test
    fun `encender la musica a mano suena aunque haya otra`() {
        out.otherMusic = true
        ready(music = false)
        sound.settings(effects = true, music = true)
        assertTrue(out.music)
    }

    @Test
    fun `al abrir con otra musica sonando la del juego no arranca`() {
        out.otherMusic = true
        ready()
        assertFalse(out.music)
        assertEquals(0, out.focusRequests)
    }

    @Test
    fun `un anuncio pausa la musica y los efectos`() {
        ready()
        sound.ad(true)
        assertFalse(out.music)
        assertTrue(out.effectsPaused)
        sound.moment(Moment.BUY_FLOW)
        assertTrue(out.played.isEmpty())

        sound.ad(false)
        assertTrue(out.music)
        assertFalse(out.effectsPaused)
    }

    @Test
    fun `un anuncio en segundo plano no reanuda los efectos al acabar`() {
        ready()
        sound.ad(true)
        sound.foreground(false)
        sound.ad(false)
        assertTrue(out.effectsPaused)
        assertFalse(out.music)
    }

    @Test
    fun `perder el foco un momento pausa la musica y al recuperarlo sigue`() {
        ready()
        out.focus(FocusChange.LOSS_TRANSIENT)
        assertFalse(out.music)
        assertTrue("se sigue esperando el foco", out.focusHeld)
        out.focus(FocusChange.GAIN)
        assertTrue(out.music)
        assertEquals(1, out.focusRequests)
    }

    @Test
    fun `perderlo para siempre la para hasta la proxima vuelta a la app`() {
        ready()
        out.focus(FocusChange.LOSS)
        assertFalse(out.music)
        assertFalse(out.focusHeld)
        sound.ad(true)
        sound.ad(false)
        assertFalse("un anuncio no la trae de vuelta", out.music)

        sound.foreground(false)
        sound.foreground(true)
        assertTrue(out.music)
    }

    @Test
    fun `un aviso del foco que llega tarde no cambia nada`() {
        ready()
        sound.foreground(false)
        out.focus(FocusChange.LOSS)
        sound.foreground(true)
        assertTrue(out.music)
    }

    @Test
    fun `sin el foco no suena y se vuelve a pedir con el siguiente cambio`() {
        out.focusGranted = false
        ready()
        assertFalse(out.music)
        out.focusGranted = true
        sound.ad(true)
        sound.ad(false)
        assertTrue(out.music)
    }

    @Test
    fun `la Taquilla rota sus cuatro variantes con el tono casi igual`() {
        ready()
        hits(Moment.TAP, 8, every = 300)
        assertEquals(Sfx.TAPS + Sfx.TAPS, out.sfx)
        for ((_, rate) in out.played) assertEquals(1f, rate, Sound.TAP_JITTER)
        assertTrue("el tono varía", out.played.map { it.second }.distinct().size > 1)
    }

    @Test
    fun `la Taquilla lleva tope de 8 por segundo y 3 a la vez`() {
        ready()
        // 20 toques por segundo durante 3 s.
        val at = hits(Moment.TAP, 60, every = 50)
        assertTrue("suena a menudo: ${at.size}", at.size >= 15)
        for (t in at) {
            assertTrue("3 a la vez como mucho", at.count { it in (t - Sound.TAP_MILLIS + 1)..t } <= Sound.AT_ONCE)
            assertTrue("8 por segundo como mucho", at.count { it in (t - 999)..t } <= Sound.PER_SECOND)
        }
    }

    @Test
    fun `a un ritmo normal suenan todos los toques`() {
        ready()
        // Una persona: 6 por segundo.
        val at = hits(Moment.TAP, 30, every = 167)
        assertEquals(30, at.size)
    }

    @Test
    fun `las compras seguidas suben por la escala y vuelven a empezar`() {
        ready()
        hits(Moment.BUY_FLOW, 5, every = 1_000)
        // Do, re, mi, sol (semitonos 0, 2, 4 y 7) y otra vez do.
        val rates = listOf(0, 2, 4, 7, 0).map { Math.pow(2.0, it / 12.0).toFloat() }
        assertEquals(rates.size, out.played.size)
        for ((i, r) in rates.withIndex()) assertEquals(r, out.played[i].second, 1e-4f)
        now += 2_000
        sound.moment(Moment.BUY_SLOPES)
        assertEquals("tras una pausa, desde abajo", 1f, out.played.last().second)
    }

    @Test
    fun `las compras rapidas llevan el mismo tope`() {
        ready()
        val at = hits(Moment.BUY_SERVICES, 40, every = 50)
        for (t in at) assertTrue(at.count { it in (t - Sound.BUY_MILLIS + 1)..t } <= Sound.AT_ONCE)
    }

    @Test
    fun `cada momento suena con su archivo`() {
        ready()
        val expected = mapOf(
            Moment.BUY_FLOW to Sfx.BUY_FLOW,
            Moment.BUY_SLOPES to Sfx.BUY_SLOPES,
            Moment.BUY_SERVICES to Sfx.BUY_SERVICES,
            Moment.BUY_UPGRADES to Sfx.BUY_UPGRADES,
            Moment.BUY_PERK to Sfx.BUY_PERK,
            Moment.LIFT to Sfx.LIFT,
            Moment.MILESTONE to Sfx.MILESTONE,
            Moment.REWARD to Sfx.REWARD,
            Moment.ZONE to Sfx.ZONE,
            Moment.SEASON to Sfx.SEASON,
            Moment.STATION to Sfx.STATION,
            Moment.ACHIEVEMENT to Sfx.ACHIEVEMENT,
            Moment.PURCHASE to Sfx.ACHIEVEMENT,
            Moment.SNOW to Sfx.SNOW,
            Moment.OFFER to Sfx.OFFER,
            Moment.OFFLINE to Sfx.OFFLINE,
        )
        for ((m, sfx) in expected) {
            out.played.clear()
            now += 10_000
            sound.moment(m)
            assertEquals(m.name, listOf(sfx), out.sfx)
        }
        // Lo que no está en la lista: la Taquilla (sus variantes) y abrir, que solo vibra.
        assertEquals(Moment.entries.toSet() - expected.keys, setOf(Moment.TAP, Moment.OPEN))
        out.played.clear()
        sound.moment(Moment.OPEN)
        assertTrue(out.played.isEmpty())
    }

    @Test
    fun `los avisos grandes bajan la musica y no se repiten enseguida`() {
        ready()
        sound.moment(Moment.ZONE)
        // La pantalla se vuelve a crear con el mismo aviso: ya ha sonado.
        sound.moment(Moment.ZONE)
        assertEquals(listOf(Sfx.ZONE), out.sfx)
        assertEquals(listOf(Sfx.ZONE.duckMillis), out.ducks)
        // Dos logros seguidos (cada aviso dura 3,5 s): suenan los dos.
        now += 1_000
        sound.moment(Moment.ACHIEVEMENT)
        now += 3_750
        sound.moment(Moment.ACHIEVEMENT)
        assertEquals(listOf(Sfx.ZONE, Sfx.ACHIEVEMENT, Sfx.ACHIEVEMENT), out.sfx)
    }

    @Test
    fun `sin musica los avisos no la bajan y los cortos nunca`() {
        ready(music = false)
        sound.moment(Moment.ACHIEVEMENT)
        ready()
        sound.moment(Moment.BUY_FLOW)
        sound.moment(Moment.REWARD)
        assertTrue(out.ducks.isEmpty())
    }

    @Test
    fun `con los efectos apagados no suena ninguno pero la musica si`() {
        ready(effects = false)
        for (m in Moment.entries) sound.moment(m)
        assertTrue(out.played.isEmpty())
        assertTrue(out.music)
    }

    @Test
    fun `al cerrar se suelta todo y ya no suena nada`() {
        ready()
        sound.release()
        assertTrue(out.released)
        assertFalse(out.focusHeld)
        sound.moment(Moment.TAP)
        sound.foreground(false)
        sound.foreground(true)
        sound.settings(effects = true, music = true)
        assertTrue(out.played.isEmpty())
        assertEquals(1, out.musicStarts)
    }

    @Test
    fun `el tope cuenta los que suenan a la vez y los de cada segundo`() {
        val limit = Limiter(perSecond = 8, atOnce = 3, lengthMillis = 400)
        // Tres seguidos: el cuarto, no; pasada la cola, sí.
        assertTrue(limit.allow(0))
        assertTrue(limit.allow(10))
        assertTrue(limit.allow(20))
        assertFalse(limit.allow(30))
        assertTrue(limit.allow(400))
    }
}
