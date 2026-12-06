package com.skiapp.engine

import com.skiapp.data.Balance
import com.skiapp.data.Stations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EconomyTest {
    private val fresh = GameEngine.newGame()

    @Test
    fun `al empezar la capacidad es la de la cinta y no hay demanda`() {
        val eco = Economy.of(fresh)
        assertEquals(10.0, eco.liftCapacity, 1e-9) // Cinta
        assertEquals(12.0, eco.slopeCapacity, 1e-9) // pista verde nivel 1
        assertEquals(10.0, eco.capacity, 1e-9)
        assertEquals(0.0, eco.demand, 1e-9)
        assertEquals(0.0, eco.incomePerSecond, 1e-9)
        assertEquals(Bottleneck.NONE, eco.bottleneck)
        assertEquals(5.0, eco.clickValue, 1e-9)
    }

    @Test
    fun `la capacidad es el minimo de remontes y pistas`() {
        // Telesquí (24) con pista verde nivel 1 (12): mandan las pistas.
        val s = fresh.copy(lifts = mapOf("debutantes" to 2))
        val eco = Economy.of(s)
        assertEquals(24.0, eco.liftCapacity, 1e-9)
        assertEquals(12.0, eco.capacity, 1e-9)
    }

    @Test
    fun `el cuello de botella senala el recurso que limita`() {
        // Mucha demanda: 20 taquilleros con hitos = 20·2·2 = 80 esq/min (reputación neutra).
        val crowded = fresh.copy(generators = mapOf("taquillero" to 20))
        val ecoLifts = Economy.of(crowded)
        assertTrue(ecoLifts.occupancy > 1.0)
        assertEquals(Bottleneck.LIFTS, ecoLifts.bottleneck)

        val ecoSlopes = Economy.of(crowded.copy(lifts = mapOf("debutantes" to 3)))
        assertEquals(Bottleneck.SLOPES, ecoSlopes.bottleneck)
    }

    @Test
    fun `solo pagan los atendidos`() {
        val s = fresh.copy(generators = mapOf("taquillero" to 20))
        val eco = Economy.of(s)
        assertEquals(eco.capacity, eco.served, 1e-9)
        assertEquals(eco.served / 60.0 * eco.ticketPrice, eco.incomePerSecond, 1e-9)
    }

    @Test
    fun `satisfaccion completa sin saturacion y 1 entre ocupacion al cuadrado con ella`() {
        val mods = Modifiers()
        assertEquals(1.0, Economy.satisfaction(0.5, mods), 1e-12)
        assertEquals(1.0, Economy.satisfaction(1.0, mods), 1e-12)
        assertEquals(0.25, Economy.satisfaction(2.0, mods), 1e-12)
        // Cañones de nieve: suelo del 60 %.
        assertEquals(0.6, Economy.satisfaction(3.0, mods.copy(satisfactionFloor = 0.6)), 1e-12)
        // Megafonía: tolera un 10 % más de saturación.
        assertEquals(1.0, Economy.satisfaction(1.1, mods.copy(queueTolerance = 1.1)), 1e-12)
    }

    @Test
    fun `la reputacion multiplica la afluencia de x0,5 a x1,5`() {
        val s = fresh.copy(generators = mapOf("taquillero" to 1))
        assertEquals(1.0, Economy.of(s.copy(reputation = 0.0)).demand, 1e-9)
        assertEquals(2.0, Economy.of(s.copy(reputation = 2.5)).demand, 1e-9)
        assertEquals(3.0, Economy.of(s.copy(reputation = 5.0)).demand, 1e-9)
    }

    @Test
    fun `bonus de variedad por colores de pista`() {
        val two = fresh.copy(lifts = mapOf("debutantes" to 1, "prado" to 1), slopes = mapOf("conejo" to 1, "prado" to 1))
        assertEquals(2, Economy.of(two).varietyColors)
        assertEquals(1.10, Economy.of(two).varietyMult, 1e-12)
        val four = two.copy(zone = 3, slopes = two.slopes + mapOf("collado" to 1, "aguila" to 1))
        assertEquals(1.50, Economy.of(four).varietyMult, 1e-12)
    }

    @Test
    fun `la reputacion tarda en torno a un minuto en adaptarse`() {
        var s = fresh // satisfacción 100 % → objetivo 5 ★
        repeat(600) { s = GameEngine.tick(s, Balance.TICK_SECONDS) } // 60 s
        assertTrue("reputación ${s.reputation}", s.reputation > 4.8 && s.reputation < 5.0)
    }

    @Test
    fun `los hitos duplican la produccion`() {
        assertEquals(1.0, Generators.milestoneMult(9), 0.0)
        assertEquals(2.0, Generators.milestoneMult(10), 0.0)
        assertEquals(16.0, Generators.milestoneMult(100), 0.0)
    }

    @Test
    fun `los tipos de remonte suben capacidad y la telecabina admite niveles extra`() {
        val st = Stations.first
        val slot = st.map.lift("debutantes")
        val caps = (1..8).map { Lifts.capacity(st, slot, it, Modifiers()) }
        assertTrue(caps.zipWithNext().all { (a, b) -> b > a })
        assertEquals(Balance.liftTypes[5].capacity * Balance.LIFT_EXTRA_CAPACITY_GROWTH, caps[6], 1e-9) // Telecabina +1
    }
}
