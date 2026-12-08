package com.skiapp.engine

import com.skiapp.data.Balance
import com.skiapp.data.Products
import com.skiapp.data.Stations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** La tienda con dinero real en el motor: dar lo pagado una sola vez, lo pendiente, el ×2 y la oferta. */
class ShopTest {
    private val start = 1_000_000_000_000L
    private val hour = 3600.0

    /** Una estación que ya gana algo. */
    private val running = GameEngine.newGame(start).copy(generators = mapOf("taquillero" to 5), reputation = 4.0)

    private fun paid(token: String, product: String, acknowledged: Boolean = false) =
        StorePurchase(token, listOf(product), PurchaseState.PURCHASED, acknowledged)

    private fun pending(token: String, product: String) = StorePurchase(token, listOf(product), PurchaseState.PENDING)

    private fun withTurbo(s: GameState, seconds: Double) = s.copy(progress = s.progress.copy(turboSeconds = seconds))

    private fun bought(s: GameState): GameState = Shop.settle(s, listOf(paid("x2", Products.DOUBLE))).state

    @Test
    fun `un pack pagado da sus Cristales una sola vez y se consume`() {
        val first = Shop.settle(running, listOf(paid("t1", Products.SACK)))
        assertEquals(Grant(crystals = 80), first.granted)
        assertEquals(80L, first.state.progress.crystals)
        assertEquals(80L, first.state.purchases.crystalsBought)
        assertEquals(listOf("t1"), first.consume)
        assertTrue(first.acknowledge.isEmpty())
        // Play vuelve a mandarla (la app se cerró antes de consumir): no se da otra vez, pero se consume.
        val again = Shop.settle(first.state, listOf(paid("t1", Products.SACK)))
        assertTrue(again.granted.isEmpty)
        assertEquals(80L, again.state.progress.crystals)
        assertEquals(listOf("t1"), again.consume)
        // Otra compra del mismo pack es otra compra.
        val second = Shop.settle(again.state, listOf(paid("t2", Products.SACK)))
        assertEquals(160L, second.state.progress.crystals)
        assertEquals(setOf("t1", "t2"), second.state.purchases.tokens)
    }

    @Test
    fun `cada producto da lo suyo`() {
        val all = Shop.settle(
            running,
            listOf(
                paid("a", Products.HANDFUL), paid("b", Products.SACK), paid("c", Products.CHEST),
                paid("d", Products.OFFER), paid("e", Products.DOUBLE),
            ),
        )
        assertEquals(Grant(crystals = 25 + 80 + 200 + 120, doubleIncome = true), all.granted)
        assertEquals(listOf("a", "b", "c", "d"), all.consume)
        assertEquals(listOf("e"), all.acknowledge)
        // Varias unidades de un pack (si se activara en Play Console) dan varias veces lo suyo.
        val two = Shop.settle(running, listOf(StorePurchase("q", listOf(Products.HANDFUL), PurchaseState.PURCHASED, quantity = 2)))
        assertEquals(50L, two.state.progress.crystals)
    }

    @Test
    fun `los Cristales comprados son para las ventajas, sin bonus ni Gran Estacion`() {
        val s = running.copy(zone = 3, totalEarned = 1e9)
        val after = Shop.settle(s, listOf(paid("t", Products.CHEST))).state
        assertEquals(200L, after.progress.crystals)
        assertEquals(0L, after.progress.crystalsEarned)
        assertEquals(s.progress.incomeBonus, after.progress.incomeBonus, 0.0)
        assertEquals(Economy.of(s).incomePerSecond, Economy.of(after).incomePerSecond, 0.0)
        assertEquals(GameEngine.nextStation(s), GameEngine.nextStation(after))
        // Y sirven para las ventajas.
        val perk = Balance.perks.last()
        assertNotNull(GameEngine.buyPerk(after, perk.id))
    }

    @Test
    fun `una compra pendiente no da nada hasta que se paga`() {
        val wait = Shop.settle(running, listOf(pending("p", Products.SACK)))
        assertTrue(wait.pending)
        assertTrue(wait.granted.isEmpty)
        assertTrue(wait.consume.isEmpty() && wait.acknowledge.isEmpty())
        assertEquals(running, wait.state)
        val paid = Shop.settle(wait.state, listOf(paid("p", Products.SACK)))
        assertFalse(paid.pending)
        assertEquals(80L, paid.state.progress.crystals)
        assertEquals(listOf("p"), paid.consume)
    }

    @Test
    fun `lo que esta version no conoce, o no esta pagado, no se toca`() {
        val r = Shop.settle(
            running,
            listOf(
                paid("raro", "cristales_mil"),
                StorePurchase("u", listOf(Products.SACK), PurchaseState.UNKNOWN),
            ),
        )
        assertEquals(running, r.state)
        assertTrue(r.consume.isEmpty() && r.acknowledge.isEmpty())
    }

    @Test
    fun `el x2 se confirma una vez y se restaura al reinstalar`() {
        val first = Shop.settle(running, listOf(paid("x2", Products.DOUBLE)))
        assertEquals(Grant(doubleIncome = true), first.granted)
        assertTrue(first.state.purchases.doubleIncome)
        assertEquals(listOf("x2"), first.acknowledge)
        assertTrue(first.consume.isEmpty())
        // Ya confirmado, Play lo sigue mandando: ni se da otra vez ni se vuelve a confirmar.
        val confirmed = Shop.settle(first.state, listOf(paid("x2", Products.DOUBLE, acknowledged = true)))
        assertTrue(confirmed.granted.isEmpty)
        assertTrue(confirmed.acknowledge.isEmpty())
        // Reinstalada (partida nueva sin copia): al preguntar a Play, vuelve.
        val reinstalled = Shop.settle(GameEngine.newGame(start), listOf(paid("x2", Products.DOUBLE, acknowledged = true)))
        assertTrue(reinstalled.state.purchases.doubleIncome)
        // Aunque el token ya estuviera apuntado, si Play dice que es suyo, lo es.
        val odd = running.copy(purchases = Purchases(tokens = setOf("x2")))
        assertTrue(Shop.settle(odd, listOf(paid("x2", Products.DOUBLE, acknowledged = true))).state.purchases.doubleIncome)
    }

    @Test
    fun `el x2 dobla ingresos y toques y se suma al Turbo y a la nevada`() {
        val base = Economy.of(running)
        val x2 = Economy.of(bought(running))
        assertEquals(base.incomePerSecond * 2, x2.incomePerSecond, 1e-9 * x2.incomePerSecond)
        assertEquals(base.clickValue * 2, x2.clickValue, 1e-9 * x2.clickValue)
        // ×4 con el Turbo y ×12 con el Turbo y la nevada.
        val turbo = Economy.of(withTurbo(bought(running), hour))
        assertEquals(base.incomePerSecond * 4, turbo.incomePerSecond, 1e-9 * turbo.incomePerSecond)
        val all = Economy.of(withTurbo(bought(running), hour).copy(weather = Weather(snowLeft = 30.0)))
        assertEquals(base.incomePerSecond * 12, all.incomePerSecond, 1e-9 * all.incomePerSecond)
        assertEquals(12.0, all.incomeMult / (1.0 + running.progress.incomeBonus), 1e-12)
    }

    @Test
    fun `con la app cerrada tambien cuenta el x2`() {
        val plain = GameEngine.applyOffline(running, start + 3_600_000L)
        val x2 = GameEngine.applyOffline(bought(running), start + 3_600_000L)
        assertEquals(plain.earned * 2, x2.earned, 1e-9 * x2.earned)
        // Con 1 h de Turbo de 3 h fuera: 1 h a ×4 y 2 h a ×2.
        val perSecond = Economy.of(running).incomePerSecond
        val mixed = GameEngine.applyOffline(withTurbo(bought(running), hour), start + 3 * 3_600_000L)
        assertEquals(perSecond * (4 * hour + 2 * 2 * hour), mixed.earned, 1e-9 * mixed.earned)
    }

    @Test
    fun `lo comprado sobrevive al cierre de temporada y a la mudanza`() {
        val rich = running.copy(zone = 3, totalEarned = 1e13, progress = Progress(crystalsEarned = 85))
        val s = Shop.settle(rich, listOf(paid("x2", Products.DOUBLE), paid("t", Products.HANDFUL))).state
        val closed = GameEngine.closeSeason(s, start)!!
        assertEquals(s.purchases, closed.purchases)
        assertEquals(s.progress.crystals + GameEngine.seasonCrystals(s), closed.progress.crystals)
        assertTrue(Economy.of(closed).incomeMult >= 2.0)
        val moved = GameEngine.closeSeason(s, start, moveOn = true)!!
        assertEquals(Stations.great.id, moved.progress.station)
        assertEquals(s.purchases, moved.purchases)
    }

    @Test
    fun `al reiniciar se quedan el x2 y vuelven todos los Cristales comprados`() {
        var s = Shop.settle(running, listOf(paid("x2", Products.DOUBLE), paid("t", Products.SACK))).state
        s = s.copy(progress = s.progress.copy(crystals = s.progress.crystals + 30, crystalsEarned = 30))
        // Gasta 65 en las cuatro primeras ventajas.
        for (perk in Balance.perks.take(4)) s = GameEngine.buyPerk(s, perk.id)!!
        assertEquals(110L - 65L, s.progress.crystals)
        val fresh = GameEngine.reset(s, start)
        assertTrue(fresh.purchases.doubleIncome)
        assertEquals(s.purchases, fresh.purchases)
        // Los 80 comprados vuelven enteros; los 30 ganados y las ventajas se pierden.
        assertEquals(80L, fresh.progress.crystals)
        assertEquals(0L, fresh.progress.crystalsEarned)
        assertTrue(fresh.progress.perks.isEmpty())
        // Y la tienda sigue sin dar dos veces lo mismo.
        assertTrue(Shop.settle(fresh, listOf(paid("t", Products.SACK))).granted.isEmpty)
    }

    @Test
    fun `la oferta sale con media hora de juego, la Cumbre abierta y ventajas por comprar, una vez al dia`() {
        val today = 20_000L
        val ready = running.copy(
            playSeconds = Products.OFFER_MIN_PLAY_SECONDS,
            progress = Progress(achievements = setOf("cumbre")),
        )
        assertTrue(Shop.offerDue(ready, today))
        assertFalse("sin media hora de juego", Shop.offerDue(ready.copy(playSeconds = Products.OFFER_MIN_PLAY_SECONDS - 1), today))
        // La media hora cuenta toda la partida, también las temporadas cerradas.
        val past = ready.copy(playSeconds = 0.0, progress = ready.progress.copy(pastSeconds = Products.OFFER_MIN_PLAY_SECONDS))
        assertTrue(Shop.offerDue(past, today))
        assertFalse("sin la Cumbre", Shop.offerDue(ready.copy(progress = Progress()), today))
        val allPerks = ready.copy(progress = ready.progress.copy(perks = Balance.perks.map { it.id }.toSet()))
        assertFalse("sin ventajas por comprar", Shop.offerDue(allPerks, today))
        assertFalse(Shop.sellsCrystals(allPerks))
        // Una al día: hoy ya no, mañana otra vez.
        val shown = Shop.markOffer(ready, today)
        assertFalse(Shop.offerDue(shown, today))
        assertTrue(Shop.offerDue(shown, today + 1))
        // La tarjeta sigue en «Comprar» hasta medianoche (y no si ya no hay ventajas).
        assertTrue(Shop.offerActive(shown, today))
        assertFalse(Shop.offerActive(shown, today + 1))
        assertFalse(Shop.offerActive(Shop.markOffer(allPerks, today), today))
        // Se acuerda tras reiniciar: no sale dos veces el mismo día.
        assertEquals(today, GameEngine.reset(shown, start).purchases.offerDay)
    }

    @Test
    fun `una partida nueva no ha comprado nada`() {
        val s = GameEngine.newGame(start)
        assertEquals(Purchases(), s.purchases)
        assertEquals(1.0, Modifiers.of(s).purchaseMult, 0.0)
        assertNull(s.purchases.tokens.firstOrNull())
    }
}
