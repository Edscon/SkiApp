package com.skiapp.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineTest {
    private val start = 1_000_000_000_000L
    private val running = GameEngine.newGame(start).copy(generators = mapOf("taquillero" to 3))
    private val income = Economy.of(running).incomePerSecond

    @Test
    fun `gana al ritmo del cierre`() {
        val r = GameEngine.applyOffline(running, start + 600_000) // 10 min
        assertEquals(600.0, r.countedSeconds, 1e-9)
        assertEquals(income * 600.0, r.earned, 1e-9)
        assertEquals(running.money + r.earned, r.state.money, 1e-9)
        assertFalse(r.capped)
        assertEquals(start + 600_000, r.state.lastSeenEpochMs)
    }

    @Test
    fun `tiene tope de 4 horas`() {
        val r = GameEngine.applyOffline(running, start + 10L * 3600_000)
        assertEquals(4 * 3600.0, r.countedSeconds, 1e-9)
        assertTrue(r.capped)
    }

    @Test
    fun `la mejora amplia el tope`() {
        val s = running.copy(upgrades = setOf("vigilancia"))
        val r = GameEngine.applyOffline(s, start + 10L * 3600_000)
        assertEquals(8 * 3600.0, r.countedSeconds, 1e-9)
    }

    @Test
    fun `el aviso de estacion a tope llega cuando se llena el tope`() {
        assertEquals(start + 4L * 3600_000, GameEngine.offlineFullAt(running, start))
        // Con la mejora, el tope tarda el doble en llenarse.
        assertEquals(start + 8L * 3600_000, GameEngine.offlineFullAt(running.copy(upgrades = setOf("vigilancia")), start))
    }

    @Test
    fun `no avisa con el aviso apagado ni sin nada que ganar`() {
        assertNull(GameEngine.offlineFullAt(running.copy(notifyFull = false), start))
        assertNull(GameEngine.offlineFullAt(GameEngine.newGame(start), start))
    }

    @Test
    fun `ignora tiempos negativos`() {
        val r = GameEngine.applyOffline(running, start - 3600_000)
        assertEquals(0.0, r.earned, 0.0)
        assertEquals(running.money, r.state.money, 0.0)
        assertEquals(start - 3600_000, r.state.lastSeenEpochMs)
    }

    @Test
    fun `solo avisa de ausencias largas en las que se ha ganado algo`() {
        assertNull(GameEngine.applyOffline(running, start + 30_000).report())
        val r = GameEngine.applyOffline(running, start + 3_600_000).report()
        assertNotNull(r)
        assertEquals(3600.0, r!!.elapsedSeconds, 1e-9)
        assertEquals(income * 3600.0, r.earned, 1e-9)
        // Sin afluencia no se gana nada: no hay nada que contar.
        assertNull(GameEngine.applyOffline(GameEngine.newGame(start), start + 3_600_000).report())
    }

    @Test
    fun `dos ausencias sin cerrar el aviso se suman`() {
        val a = GameEngine.applyOffline(running, start + 600_000).report()!!
        val b = GameEngine.applyOffline(running, start + 10L * 3600_000).report()!!
        val sum = a + b
        assertEquals(a.earned + b.earned, sum.earned, 1e-9)
        assertEquals(a.elapsedSeconds + b.elapsedSeconds, sum.elapsedSeconds, 1e-9)
        assertTrue(sum.capped)
        assertEquals(4 * 3600.0, sum.capSeconds, 1e-9)
    }

    @Test
    fun `sin hora previa no hay progreso offline`() {
        val r = GameEngine.applyOffline(running.copy(lastSeenEpochMs = 0L), start)
        assertEquals(0.0, r.earned, 0.0)
    }
}
