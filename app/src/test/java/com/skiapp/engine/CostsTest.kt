package com.skiapp.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class CostsTest {
    private val base = 15.0
    private val r = 1.15

    private fun loopSum(owned: Int, qty: Int): Double = (0 until qty).sumOf { base * r.pow(owned + it) }

    @Test
    fun `la compra multiple es la suma de la serie geometrica`() {
        for (owned in listOf(0, 1, 7, 42, 120)) {
            for (qty in listOf(1, 2, 10, 33)) {
                val expected = loopSum(owned, qty)
                assertEquals(expected, Costs.bulk(base, r, owned, qty), expected * 1e-9)
            }
        }
    }

    @Test
    fun `comprar cero unidades no cuesta nada`() {
        assertEquals(0.0, Costs.bulk(base, r, 5, 0), 0.0)
    }

    @Test
    fun `el siguiente coste crece un 15 por ciento`() {
        assertEquals(15.0, Costs.next(base, r, 0), 1e-12)
        assertEquals(17.25, Costs.next(base, r, 1), 1e-12)
    }

    @Test
    fun `maximo asequible es exacto en los bordes`() {
        for (owned in listOf(0, 3, 50)) {
            for (money in listOf(0.0, 14.99, 15.0, 100.0, 1_234.5, 9.9e9)) {
                val k = Costs.maxAffordable(base, r, owned, money)
                if (k > 0) assertTrue(Costs.bulk(base, r, owned, k) <= money)
                assertTrue(Costs.bulk(base, r, owned, k + 1) > money)
            }
        }
        // Justo el precio de 10 unidades: se pueden comprar exactamente 10.
        val ten = Costs.bulk(base, r, 4, 10)
        assertEquals(10, Costs.maxAffordable(base, r, 4, ten))
    }
}
