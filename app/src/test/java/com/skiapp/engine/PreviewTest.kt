package com.skiapp.engine

import com.skiapp.data.FirstMountain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreviewTest {
    private val start = GameEngine.newGame()

    @Test
    fun `la ganancia de un generador es la que luego da la economia`() {
        val s = start.copy(generators = mapOf("taquillero" to 9))
        val eco = Economy.of(s)
        // La décima unidad cruza el hito de 10: la producción del generador se duplica.
        val gain = Preview.generatorGain(s, eco, "taquillero", 1)
        val after = Economy.of(GameEngine.buyGenerator(s.copy(money = 1e9), "taquillero", BuyMode.ONE)!!)
        assertEquals(after.demand - eco.demand, gain, 1e-9)
        assertEquals(2.0 * 10 * 2 - 2.0 * 9, gain, 1e-9)
    }

    @Test
    fun `capacidades antes y despues`() {
        val eco = Economy.of(start)
        val (now, next) = Preview.liftCapacity(start, eco, FirstMountain.map.startLift)
        assertEquals(10.0, now, 1e-9)
        assertEquals(24.0, next, 1e-9)
        val (closed, open) = Preview.slopeCapacity(start, eco, "ardilla", 1)
        assertEquals(0.0, closed, 1e-9)
        assertEquals(12.0, open, 1e-9)
    }

    @Test
    fun `variedad al abrir un color nuevo`() {
        // Solo hay verde: abrir otra verde no suma; abrir el remonte del Prado estrena el azul (+10 %).
        assertEquals(0.0, Preview.varietyGain(start, FirstMountain.map.slope("ardilla")), 1e-9)
        assertEquals(0.10, Preview.liftVarietyGain(start, "prado"), 1e-9)
    }

    @Test
    fun hitos() {
        assertEquals(10, Preview.nextMilestone(0))
        assertEquals(25, Preview.nextMilestone(10))
        assertNull(Preview.nextMilestone(100))
    }
}
