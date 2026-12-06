package com.skiapp.engine

import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow

/** Fórmulas de coste. Los generadores y servicios crecen de forma geométrica: coste = base × rⁿ. */
object Costs {
    /** Coste de la siguiente unidad teniendo ya [owned]. */
    fun next(base: Double, growth: Double, owned: Int): Double = base * growth.pow(owned)

    /**
     * Coste de comprar [quantity] unidades seguidas teniendo ya [owned]: suma de una serie geométrica,
     * base·rⁿ·(rᵏ − 1)/(r − 1).
     */
    fun bulk(base: Double, growth: Double, owned: Int, quantity: Int): Double {
        if (quantity <= 0) return 0.0
        return base * growth.pow(owned) * (growth.pow(quantity) - 1.0) / (growth - 1.0)
    }

    /** Máximo de unidades que se pueden pagar con [money] (0 si no llega ni para una). */
    fun maxAffordable(base: Double, growth: Double, owned: Int, money: Double): Int {
        val first = next(base, growth, owned)
        if (money < first) return 0
        val estimate = floor(ln(money * (growth - 1.0) / first + 1.0) / ln(growth)).toInt().coerceAtLeast(1)
        var k = estimate
        // Corrige posibles errores de redondeo en los bordes.
        while (k > 1 && bulk(base, growth, owned, k) > money) k--
        while (bulk(base, growth, owned, k + 1) <= money) k++
        return k
    }
}
