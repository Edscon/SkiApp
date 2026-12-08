package com.skiapp.ui

import com.skiapp.engine.BuyMode
import com.skiapp.engine.CapacityKind
import com.skiapp.engine.Economy
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
import com.skiapp.engine.Preview
import com.skiapp.engine.Purchase
import com.skiapp.engine.Unlocks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** «Ingresos ahora» no se calcula en cada tick: solo al comprar o cambiar de modo, y como mucho 1 vez/s. */
class PreviewCacheTest {
    /**
     * Zona media con más demanda de la que cabe en las pistas. Con todo lo de la temporada ya
     * desvelado: desvelar también renueva los valores (la estrella depende de las pestañas).
     */
    private val start = GameEngine.newGame().copy(
        zone = 2, money = 42_000.0, totalEarned = 1e12, reputation = 3.8,
        generators = mapOf("taquillero" to 25, "cartel" to 12, "web" to 2),
        lifts = mapOf("debutantes" to 3, "prado" to 2, "collado" to 2, "bosque" to 1),
        slopes = mapOf("conejo" to 4, "ardilla" to 2, "prado" to 3, "mirador" to 1, "pinar" to 2, "collado" to 1, "bosque" to 1),
        services = mapOf("cafeteria" to 12, "alquiler" to 3),
    ).let { Unlocks.update(it, Economy.of(it)) }
    private val cards = listOf(
        Purchase.Generator("taquillero", BuyMode.ONE),
        Purchase.Generator("cartel", BuyMode.ONE),
        Purchase.Slope("ardilla", BuyMode.ONE),
        Purchase.Lift("prado"),
    )
    private val random = Random(7)

    /** Lo que hace la pantalla en cada recomposición: pedir el valor de cada tarjeta. */
    private fun PreviewCache.show(s: GameState, purchases: List<Purchase> = cards) {
        val eco = Economy.of(s)
        for (p in purchases) assertEquals("$p", Preview.incomeChange(s, eco, p), incomeChange(s, eco, p))
    }

    private fun tick(s: GameState) = GameEngine.tick(s, 0.1, random)

    @Test
    fun `sin comprar nada no se recalcula en cada tick`() {
        val cache = PreviewCache()
        var s = start
        cache.show(s)
        assertEquals(cards.size, cache.computations)
        // Un minuto de ticks (600) sin comprar: ni un cálculo más.
        repeat(600) {
            s = tick(s)
            val eco = Economy.of(s)
            for (p in cards) cache.incomeChange(s, eco, p)
        }
        assertEquals(cards.size, cache.computations)
    }

    @Test
    fun `al comprar se recalcula, como mucho una vez por segundo`() {
        val cache = PreviewCache()
        var s = start
        cache.show(s)
        repeat(20) { s = tick(s) }
        // Una compra tras 2 s sin comprar: se recalcula al momento.
        s = GameEngine.buyGenerator(s, "taquillero", BuyMode.ONE)!!
        cache.show(s)
        assertEquals(2 * cards.size, cache.computations)
        // Otra en el mismo segundo: espera a que pase el segundo.
        s = tick(GameEngine.buyGenerator(tick(s), "taquillero", BuyMode.ONE)!!)
        val eco = Economy.of(s)
        for (p in cards) cache.incomeChange(s, eco, p)
        assertEquals(2 * cards.size, cache.computations)
        repeat(10) {
            s = tick(s)
            val e = Economy.of(s)
            for (p in cards) cache.incomeChange(s, e, p)
        }
        assertEquals(3 * cards.size, cache.computations)
    }

    @Test
    fun `la estrella tampoco se calcula en cada tick`() {
        val cache = PreviewCache()
        var s = start.copy(money = 1e12)
        val star = cache.bestCapacityOffer(s, Economy.of(s), BuyMode.ONE)!!
        assertEquals(Preview.bestCapacityOffer(s, Economy.of(s), BuyMode.ONE), star)
        repeat(600) {
            s = tick(s)
            cache.bestCapacityOffer(s, Economy.of(s), BuyMode.ONE)
        }
        assertEquals(1, cache.computations)
        // Comprar la de la estrella la recalcula al momento, sin esperar al segundo: el aviso de
        // cuello de botella lleva a ella.
        s = when (star.kind) {
            CapacityKind.LIFT -> GameEngine.buyLift(s, star.id)
            CapacityKind.SLOPE -> GameEngine.buySlope(s, star.id, BuyMode.ONE)
            CapacityKind.UPGRADE -> GameEngine.buyUpgrade(s, star.id)
        }!!
        val now = cache.bestCapacityOffer(s, Economy.of(s), BuyMode.ONE)
        assertEquals(2, cache.computations)
        assertEquals(Preview.bestCapacityOffer(s, Economy.of(s), BuyMode.ONE), now)
        // En Máx depende del dinero: una vez por segundo (10 s de ticks, 10 u 11 cálculos).
        val before = cache.computations
        repeat(100) {
            s = tick(s)
            cache.bestCapacityOffer(s, Economy.of(s), BuyMode.MAX)
        }
        assertTrue("${cache.computations - before}", cache.computations - before in 10..11)
    }

    @Test
    fun `cambiar el modo calcula los valores del modo nuevo`() {
        val cache = PreviewCache()
        cache.show(start)
        val ten = listOf(Purchase.Generator("taquillero", BuyMode.TEN), Purchase.Slope("ardilla", BuyMode.TEN))
        cache.show(start, ten)
        assertEquals(cards.size + ten.size, cache.computations)
        // Volver a ×1 no recalcula: sigue guardado.
        cache.show(start)
        assertEquals(cards.size + ten.size, cache.computations)
    }

    @Test
    fun `en Max sigue al dinero, como mucho una vez por segundo`() {
        val cache = PreviewCache()
        var s = start
        val max = listOf(Purchase.Generator("taquillero", BuyMode.MAX))
        cache.show(s, max)
        // Diez segundos de ticks: el dinero sube y la cantidad de Máx con él.
        repeat(100) {
            s = tick(s)
            val eco = Economy.of(s)
            cache.incomeChange(s, eco, max[0])
        }
        assertTrue("${cache.computations}", cache.computations in 10..11)
    }

    /**
     * Lo que cuesta, medido: se imprime (con -PshowTestOutput) y se apunta en el README. No compara
     * tiempos, que en una máquina cargada varían; sí que con la caché los ticks no calculan nada.
     */
    @Test
    fun `lo que cuesta Ingresos ahora, con y sin cache`() {
        val s = start.copy(money = 1e15)
        val eco = Economy.of(s)
        val st = s.station
        val all = (
            st.generators.map { Purchase.Generator(it.id, BuyMode.ONE) } +
                st.map.lifts.map { Purchase.Lift(it.id) } +
                st.map.slopes.map { Purchase.Slope(it.id, BuyMode.ONE) } +
                st.services.map { Purchase.Service(it.id, BuyMode.ONE) } +
                st.upgrades.map { Purchase.Upgrade(it.id) } + Purchase.Zone
            ).filter { Preview.incomeChange(s, eco, it) != null }
        assertTrue("${all.size}", all.size >= 20)
        repeat(100) { for (p in all) Preview.incomeChange(s, eco, p) }
        val rounds = 300
        val t0 = System.nanoTime()
        repeat(rounds) { for (p in all) Preview.incomeChange(s, eco, p) }
        val fresh = (System.nanoTime() - t0) / 1000.0 / rounds / all.size
        val cache = PreviewCache()
        for (p in all) cache.incomeChange(s, eco, p)
        repeat(100) { for (p in all) cache.incomeChange(s, eco, p) }
        val t1 = System.nanoTime()
        repeat(rounds) { for (p in all) cache.incomeChange(s, eco, p) }
        val cached = (System.nanoTime() - t1) / 1000.0 / rounds / all.size
        println(
            "Ingresos ahora (${all.size} compras): calcular una = %.1f µs; leerla de la caché = %.2f µs"
                .format(java.util.Locale.ROOT, fresh, cached),
        )
        assertEquals(all.size, cache.computations)
    }
}
