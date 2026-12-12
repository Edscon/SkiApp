package com.skiapp.sound

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** El volumen de la música: los fundidos y la bajada de 6 dB con los efectos largos. */
class MusicLevelTest {
    private val level = MusicLevel()

    @Test
    fun `entra con un fundido suave y se queda arriba`() {
        level.fade(1f, now = 0, millis = 1_200)
        assertEquals(0f, level.at(0), 1e-6f)
        // A mitad, un cuarto: entra suave.
        assertEquals(0.25f, level.at(600), 1e-4f)
        assertEquals(1f, level.at(1_200), 1e-6f)
        assertFalse(level.settled(1_199))
        assertTrue(level.settled(1_200))
        assertFalse(level.silent(5_000))
    }

    @Test
    fun `sale desde donde este y dice cuando ya se puede pausar`() {
        level.fade(1f, now = 0, millis = 1_200)
        level.fade(0f, now = 600, millis = 400)
        assertEquals("sin saltos", 0.25f, level.at(600), 1e-4f)
        assertFalse(level.silent(999))
        assertTrue(level.silent(1_000))
        assertEquals(0f, level.at(1_000), 1e-6f)
    }

    @Test
    fun `baja 6 dB mientras suena un efecto largo y vuelve a subir`() {
        level.fade(1f, now = 0, millis = 1)
        level.duck(now = 1_000, millis = 2_000)
        assertEquals(1f, level.at(1_000), 1e-4f)
        assertEquals(MusicLevel.DUCKED, level.at(1_000 + MusicLevel.DUCK_ATTACK), 1e-4f)
        assertEquals(MusicLevel.DUCKED, level.at(3_000), 1e-4f)
        // A mitad de la subida.
        assertEquals(0.75f, level.at(3_000 + MusicLevel.DUCK_RELEASE / 2), 1e-4f)
        assertEquals(1f, level.at(3_000 + MusicLevel.DUCK_RELEASE), 1e-4f)
        assertFalse(level.settled(3_000 + MusicLevel.DUCK_RELEASE - 1))
        assertTrue(level.settled(3_000 + MusicLevel.DUCK_RELEASE))
    }

    @Test
    fun `otra bajada mientras sube sigue desde donde esta`() {
        level.fade(1f, now = 0, millis = 1)
        level.duck(now = 1_000, millis = 500)
        val t = 1_500 + MusicLevel.DUCK_RELEASE / 2
        val before = level.at(t)
        level.duck(now = t, millis = 1_000)
        assertEquals("sin saltos", before, level.at(t), 1e-4f)
        assertEquals(MusicLevel.DUCKED, level.at(t + MusicLevel.DUCK_ATTACK / 2), 1e-4f)
        assertEquals(MusicLevel.DUCKED, level.at(t + 1_000), 1e-4f)
    }

    @Test
    fun `la bajada va encima del fundido`() {
        level.fade(1f, now = 0, millis = 1_000)
        level.duck(now = 0, millis = 5_000)
        assertEquals(0.25f * MusicLevel.DUCKED, level.at(500), 1e-4f)
    }
}
