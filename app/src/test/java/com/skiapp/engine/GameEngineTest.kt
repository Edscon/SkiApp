package com.skiapp.engine

import com.skiapp.data.Balance
import com.skiapp.data.Stations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineTest {
    private val fresh = GameEngine.newGame()

    @Test
    fun `tocar la taquilla da el precio del forfait`() {
        val r = GameEngine.tap(fresh)
        assertEquals(5.0, r.value, 1e-9)
        assertEquals(5.0, r.state.money, 1e-9)
        assertEquals(1L, r.state.taps)
    }

    @Test
    fun `comprar un taquillero cuesta 15 y trae esquiadores`() {
        val rich = fresh.copy(money = 100.0)
        val s = GameEngine.buyGenerator(rich, "taquillero", BuyMode.ONE)!!
        assertEquals(85.0, s.money, 1e-9)
        assertEquals(1, s.generatorCount("taquillero"))
        assertTrue(Economy.of(s).demand > 0)
        assertNull(GameEngine.buyGenerator(fresh, "taquillero", BuyMode.ONE)) // sin dinero
    }

    @Test
    fun `comprar x10 y maximo`() {
        val base = Stations.first.generator("taquillero").baseCost
        val ten = Costs.bulk(base, Balance.GENERATOR_GROWTH, 0, 10)
        val s = GameEngine.buyGenerator(fresh.copy(money = ten), "taquillero", BuyMode.TEN)!!
        assertEquals(10, s.generatorCount("taquillero"))
        assertEquals(0.0, s.money, 1e-6)

        val max = GameEngine.buyGenerator(fresh.copy(money = 1_000.0), "taquillero", BuyMode.MAX)!!
        assertEquals(Costs.maxAffordable(base, Balance.GENERATOR_GROWTH, 0, 1_000.0), max.generatorCount("taquillero"))
        assertTrue(max.money >= 0)
    }

    @Test
    fun `mejorar un remonte sube un tipo y construir abre su pista`() {
        val up = GameEngine.buyLift(fresh.copy(money = 1e6), "debutantes")!!
        assertEquals(2, up.liftLevel("debutantes"))

        val built = GameEngine.buyLift(fresh.copy(money = 1e6), "prado")!!
        assertEquals(1, built.liftLevel("prado"))
        assertEquals(1, built.slopeLevel("prado"))
    }

    @Test
    fun `no se construye en zonas cerradas ni sin el remonte previo`() {
        val rich = fresh.copy(money = 1e12)
        assertEquals(Availability.ZONE_LOCKED, GameEngine.liftAvailability(rich, "collado"))
        assertNull(GameEngine.buyLift(rich, "collado"))
        val z3 = rich.copy(zone = 3)
        assertEquals(Availability.NEEDS_LIFT, GameEngine.liftAvailability(z3, "cumbre"))
        assertEquals(Availability.NEEDS_LIFT, GameEngine.slopeAvailability(z3, "aguila"))
        val withCollado = GameEngine.buyLift(z3, "collado")!!
        assertNotNull(GameEngine.buyLift(withCollado, "cumbre"))
    }

    @Test
    fun `abrir y mejorar pistas`() {
        val s = GameEngine.buySlope(fresh.copy(money = 1e6), "ardilla", BuyMode.ONE)!!
        assertEquals(1, s.slopeLevel("ardilla"))
        val s2 = GameEngine.buySlope(s, "ardilla", BuyMode.TEN)!!
        assertEquals(11, s2.slopeLevel("ardilla"))
    }

    @Test
    fun `abrir zona cuesta lo indicado y sube los precios`() {
        val cost = Stations.first.zone(2).unlockCost
        assertNull(GameEngine.unlockZone(fresh.copy(money = cost - 1)))
        val s = GameEngine.unlockZone(fresh.copy(money = cost))!!
        assertEquals(2, s.zone)
        assertEquals(0.0, s.money, 1e-9)
        val price = Stations.first.zone(2).priceMult
        assertEquals(Balance.BASE_TICKET_PRICE * price, Economy.of(s).ticketPrice, 1e-9)
        // El multiplicador de la zona también se aplica al gasto en servicios.
        val withCafe = s.copy(services = mapOf("cafeteria" to 2))
        assertEquals(Balance.services[0].spend * 2 * price, Economy.of(withCafe).serviceSpend, 1e-9)
    }

    @Test
    fun `las mejoras exigen requisitos y aplican su efecto`() {
        assertNull(GameEngine.buyUpgrade(fresh.copy(money = 1e6), "tpv")) // requiere 25 toques
        val ready = fresh.copy(money = 1e6, taps = 25)
        val s = GameEngine.buyUpgrade(ready, "tpv")!!
        assertEquals(10.0, Economy.of(s).clickValue, 1e-9)
        assertNull(GameEngine.buyUpgrade(s, "tpv")) // no se compra dos veces
    }

    @Test
    fun `al empezar solo se ofrece el taquillero`() {
        val s = GameEngine.tick(fresh, 0.1)
        assertTrue(s.isRevealed(Unlocks.generatorKey("taquillero")))
        assertFalse(s.isRevealed(Unlocks.generatorKey("cartel")))
        assertFalse(s.isRevealed(Unlocks.TAB_LIFTS))
        assertFalse(s.isRevealed(Unlocks.TAB_SERVICES))
        assertFalse(s.isRevealed(Unlocks.TAB_UPGRADES))
    }

    @Test
    fun `la pestana de remontes aparece con el cuello de botella`() {
        val crowded = fresh.copy(generators = mapOf("taquillero" to 20))
        assertTrue(GameEngine.tick(crowded, 0.1).isRevealed(Unlocks.TAB_LIFTS))
    }

    @Test
    fun `el tick acumula ingresos`() {
        val s = fresh.copy(generators = mapOf("taquillero" to 3)) // 6 esq/min a reputación neutra
        val after = GameEngine.tick(s, 1.0)
        assertTrue(after.money > 0)
        assertEquals(after.money, after.totalEarned, 1e-12)
    }

    @Test
    fun `reiniciar conserva los ajustes`() {
        val s = fresh.copy(money = 1e9, vibration = false, notifyFull = false, notifyAsked = true)
        val r = GameEngine.reset(s, 1234L)
        assertEquals(0.0, r.money, 0.0)
        assertFalse(r.vibration)
        assertFalse(r.notifyFull)
        assertTrue(r.notifyAsked)
        assertEquals(1234L, r.lastSeenEpochMs)
    }
}
