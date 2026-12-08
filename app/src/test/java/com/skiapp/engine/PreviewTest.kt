package com.skiapp.engine

import com.skiapp.data.FirstMountain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.min

class PreviewTest {
    private val start = GameEngine.newGame()

    @Test
    fun `la ganancia de un generador es la que luego da la economia`() {
        val s = start.copy(generators = mapOf("taquillero" to 9))
        val eco = Economy.of(s)
        // La décima unidad cruza el hito de 10: los esquiadores del generador se duplican.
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

    /** Pestañas de remontes, pistas y mejoras ya desveladas. */
    private fun withTabs(s: GameState) =
        s.copy(revealed = s.revealed + setOf(Unlocks.TAB_LIFTS, Unlocks.TAB_SLOPES, Unlocks.TAB_UPGRADES))

    /** Zona media con más demanda de la que caben en las pistas (las de la captura de Pistas). */
    private val slopesShort = withTabs(
        start.copy(
            zone = 2, money = 42_000.0, totalEarned = 260_000.0, reputation = 3.8,
            generators = mapOf("taquillero" to 25, "cartel" to 12, "web" to 2),
            lifts = mapOf("debutantes" to 3, "prado" to 2, "collado" to 2, "bosque" to 1),
            slopes = mapOf("conejo" to 4, "ardilla" to 2, "prado" to 3, "mirador" to 1, "pinar" to 2, "collado" to 1, "bosque" to 1),
        ),
    )

    @Test
    fun `cuanto sube la capacidad cada compra cuando faltan pistas`() {
        val s = slopesShort
        val eco = Economy.of(s)
        assertTrue("faltan pistas", eco.slopeCapacity < eco.liftCapacity && eco.demand > eco.capacity)
        val offers = Preview.capacityOffers(s, eco, BuyMode.ONE)
        for (o in offers) {
            when (o.kind) {
                // Mejorar un remonte ya construido no sube nada: mandan las pistas.
                CapacityKind.LIFT -> if (s.liftLevel(o.id) > 0) assertEquals(o.id, 0.0, o.gain, 0.0)
                // Una pista sube su parte, hasta donde dejan los remontes.
                CapacityKind.SLOPE -> {
                    val (now, next) = Preview.slopeCapacity(s, eco, o.id, 1)
                    val expected = min(eco.liftCapacity, eco.slopeCapacity + next - now) / eco.capacity - 1.0
                    assertEquals(o.id, expected, o.gain, 1e-9)
                    assertEquals(o.id, GameEngine.quoteSlope(s, o.id, BuyMode.ONE).cost, o.cost, 0.0)
                }
                CapacityKind.UPGRADE -> Unit
            }
        }
        assertTrue(offers.count { it.kind == CapacityKind.SLOPE } >= 7)
        // Las mejoras de capacidad: las de remontes no suben nada; las de pistas, su parte (si caben).
        val upgrades = offers.filter { it.kind == CapacityKind.UPGRADE }.associateBy { it.id }
        assertEquals(setOf("engrase", "pisapistas", "torniquetes", "patrulla"), upgrades.keys)
        assertEquals(0.0, upgrades.getValue("engrase").gain, 0.0)
        assertEquals(0.0, upgrades.getValue("torniquetes").gain, 0.0)
        for ((id, mult) in listOf("pisapistas" to 1.2, "patrulla" to 1.25)) {
            val expected = min(eco.liftCapacity, eco.slopeCapacity * mult) / eco.capacity - 1.0
            assertEquals(id, expected, upgrades.getValue(id).gain, 1e-9)
        }
        // Lo que no está a la venta (zona sin abrir) no sale.
        assertTrue(offers.none { it.id == "cumbre" || it.id == "glaciar" })
    }

    @Test
    fun `lo que promete es lo que da al comprarlo`() {
        // Con ×10 y con Máx, las pistas compran lo que dice su tarjeta: se compra de verdad y se mide.
        for (mode in BuyMode.entries) {
            val s = slopesShort
            val eco = Economy.of(s)
            for (o in Preview.capacityOffers(s, eco, mode)) {
                val rich = s.copy(money = o.cost)
                val after = when (o.kind) {
                    CapacityKind.LIFT -> GameEngine.buyLift(rich, o.id)
                    CapacityKind.SLOPE -> GameEngine.buySlope(rich, o.id, mode)
                    CapacityKind.UPGRADE -> GameEngine.buyUpgrade(rich, o.id)
                }!!
                assertEquals("$mode ${o.id}", 0.0, after.money, 1e-6 * o.cost)
                assertEquals("$mode ${o.id}", Economy.of(after).capacity / eco.capacity - 1.0, o.gain, 1e-9)
            }
        }
    }

    @Test
    fun `construir un remonte cuenta la pista que abre`() {
        // Al empezar mandan los remontes (Cinta 10 frente a pista verde 12). El Prado trae su pista.
        val s = withTabs(start.copy(generators = mapOf("taquillero" to 9, "cartel" to 1)))
        val eco = Economy.of(s)
        val offers = Preview.capacityOffers(s, eco, BuyMode.ONE).associateBy { it.kind to it.id }
        // Cinta → Telesquí: 24 de remontes, pero la pista verde solo deja 12: +20 %.
        assertEquals(0.2, offers.getValue(CapacityKind.LIFT to "debutantes").gain, 1e-9)
        val prado = offers.getValue(CapacityKind.LIFT to "prado")
        val opened = GameEngine.buyLift(s.copy(money = prado.cost), "prado")!!
        assertEquals(1, opened.slopeLevel(FirstMountain.map.lift("prado").mainSlope))
        assertEquals(Economy.of(opened).capacity / eco.capacity - 1.0, prado.gain, 1e-9)
        assertTrue(prado.gain > 0.2)
        // Mejorar la pista verde no sube nada: mandan los remontes.
        assertEquals(0.0, offers.getValue(CapacityKind.SLOPE to "conejo").gain, 0.0)
        // Sin la pestaña de Pistas desvelada, sus tarjetas no cuentan.
        val hidden = s.copy(revealed = s.revealed - Unlocks.TAB_SLOPES)
        assertTrue(Preview.capacityOffers(hidden, eco, BuyMode.ONE).none { it.kind == CapacityKind.SLOPE })
    }

    @Test
    fun `la mejor opcion es la que mas capacidad da por cada euro`() {
        val s = slopesShort
        val eco = Economy.of(s)
        val offers = Preview.capacityOffers(s, eco, BuyMode.ONE)
        val best = Preview.bestCapacityOffer(offers)!!
        for (o in offers) assertTrue(o.id, o.gain / o.cost <= best.gain / best.cost)
        assertTrue(best.gain > 0.0)
        assertEquals(best, Preview.bestCapacityOffer(s, eco, BuyMode.ONE))
        // Cuenta el precio: Conejo sube más (+6,8 % frente a +2,7 %), pero Ardilla cuesta 165 € en
        // vez de 799 € y por cada € da casi el doble.
        val conejo = offers.single { it.kind == CapacityKind.SLOPE && it.id == "conejo" }
        assertEquals("ardilla", best.id)
        assertTrue(conejo.gain > best.gain && conejo.cost > best.cost)
        // También cuando aún caben todos: la estrella no desaparece.
        val calm = s.copy(generators = mapOf("taquillero" to 1))
        val calmEco = Economy.of(calm)
        assertTrue(calmEco.demand <= calmEco.capacity)
        assertEquals(best, Preview.bestCapacityOffer(calm, calmEco, BuyMode.ONE))
        // Solo si nada la sube no hay mejor opción.
        val flat = offers.map { it.copy(gain = 0.0) }
        assertNull(Preview.bestCapacityOffer(flat))
        assertFalse(offers.isEmpty())
    }

    @Test
    fun hitos() {
        assertEquals(10, Preview.nextMilestone(0))
        assertEquals(25, Preview.nextMilestone(10))
        assertNull(Preview.nextMilestone(100))
    }

    // ------------------------------------------------------------------ «Ingresos ahora»

    @Test
    fun `mas afluencia de la que cabe baja los ingresos`() {
        val s = slopesShort.copy(services = mapOf("cafeteria" to 12, "alquiler" to 3))
        val eco = Economy.of(s)
        assertTrue("faltan pistas", eco.demand > eco.capacity)
        // Los que no caben no pagan, y los que esperan gastan menos en servicios: los ingresos bajan.
        val change = Preview.incomeChange(s, eco, Purchase.Generator("taquillero", BuyMode.ONE))!!
        assertTrue("$change", change < 0.0)
        assertTrue(Preview.incomeChange(s, eco, Purchase.Generator("taquillero", BuyMode.TEN))!! < change)
    }

    @Test
    fun `sin servicios, la afluencia que no cabe no cambia nada`() {
        // Solo pagan el forfait los que caben, y eso no depende de cuántos esperan.
        val s = slopesShort
        assertEquals(0.0, Preview.incomeChange(s, Economy.of(s), Purchase.Generator("taquillero", BuyMode.ONE))!!, 1e-12)
    }

    @Test
    fun `la capacidad que falta sube los ingresos`() {
        val s = slopesShort
        val eco = Economy.of(s)
        assertTrue(Preview.incomeChange(s, eco, Purchase.Slope("ardilla", BuyMode.ONE))!! > 0.0)
        // Subir un remonte cuando lo que falta son pistas no cambia nada.
        assertEquals(0.0, Preview.incomeChange(s, eco, Purchase.Lift("prado"))!!, 1e-12)
    }

    @Test
    fun `con sitio de sobra, mas afluencia sube los ingresos`() {
        val s = start.copy(generators = mapOf("taquillero" to 2), lifts = mapOf("debutantes" to 3), slopes = mapOf("conejo" to 3))
        val eco = Economy.of(s)
        assertTrue(eco.demand < eco.capacity)
        val one = Preview.incomeChange(s, eco, Purchase.Generator("taquillero", BuyMode.ONE))!!
        assertEquals(0.5, one, 1e-9)
        assertTrue(Preview.incomeChange(s, eco, Purchase.Generator("taquillero", BuyMode.TEN))!! > one)
    }

    @Test
    fun `lo que dice Ingresos ahora es lo que se gana al comprarlo`() {
        val s = slopesShort.copy(money = 1e11)
        val eco = Economy.of(s)
        val cases = listOf(
            Purchase.Generator("cartel", BuyMode.TEN) to GameEngine.buyGenerator(s, "cartel", BuyMode.TEN),
            Purchase.Service("cafeteria", BuyMode.ONE) to GameEngine.buyService(s, "cafeteria", BuyMode.ONE),
            Purchase.Slope("mirador", BuyMode.MAX) to GameEngine.buySlope(s, "mirador", BuyMode.MAX),
            Purchase.Lift("bosque") to GameEngine.buyLift(s, "bosque"),
            Purchase.Zone to GameEngine.unlockZone(s),
        )
        for ((p, bought) in cases) {
            val real = Economy.of(bought!!).incomePerSecond / eco.incomePerSecond - 1.0
            assertEquals("$p", real, Preview.incomeChange(s, eco, p)!!, 1e-9)
        }
        // Abrir la zona siguiente sube los precios: los ingresos también.
        assertTrue(Preview.incomeChange(s, eco, Purchase.Zone)!! > 0.0)
    }

    @Test
    fun `sin ingresos o sin poder comprarlo no hay Ingresos ahora`() {
        // Al empezar no hay ingresos con los que comparar.
        assertNull(Preview.incomeChange(start, Economy.of(start), Purchase.Generator("taquillero", BuyMode.ONE)))
        val s = slopesShort
        val eco = Economy.of(s)
        // Un remonte de una zona cerrada, una mejora que no se ofrece y un servicio de otra zona.
        assertNull(Preview.incomeChange(s, eco, Purchase.Lift("cumbre")))
        assertNull(Preview.incomeChange(s, eco, Purchase.Upgrade("no-existe")))
        assertNull(Preview.incomeChange(s, eco, Purchase.Service("restaurante", BuyMode.ONE)))
    }
}
