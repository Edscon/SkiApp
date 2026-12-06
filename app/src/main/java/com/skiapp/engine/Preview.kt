package com.skiapp.engine

import com.skiapp.data.Balance
import com.skiapp.data.SlopeSlot

/**
 * Lo que cambiaría una compra, para enseñarlo en las tarjetas antes de comprar.
 * Usa las mismas fórmulas que la economía: lo que promete la tarjeta es lo que se obtiene.
 */
object Preview {

    /** Esquiadores/min de demanda que añade comprar [qty] unidades del generador [id]. */
    fun generatorGain(s: GameState, eco: Economy, id: String, qty: Int): Double {
        val def = s.station.generator(id)
        val count = s.generatorCount(id)
        val mods = eco.modifiers
        val delta = Generators.rate(def, count + qty, mods) - Generators.rate(def, count, mods)
        return delta * eco.reputationMult * eco.varietyMult * eco.demandMult
    }

    /** € de gasto por esquiador que añade comprar [qty] unidades del servicio [id]. */
    fun serviceGain(s: GameState, eco: Economy, id: String, qty: Int): Double =
        s.station.service(id).spend * qty * eco.modifiers.service(id) * eco.priceMult

    /** Capacidad del remonte [id] ahora y con un nivel más (esq/min). */
    fun liftCapacity(s: GameState, eco: Economy, id: String): Pair<Double, Double> {
        val st = s.station
        val slot = st.map.lift(id)
        val level = s.liftLevel(id)
        return Lifts.capacity(st, slot, level, eco.modifiers) to Lifts.capacity(st, slot, level + 1, eco.modifiers)
    }

    /** Capacidad de la pista [id] ahora y con [qty] niveles más (esq/min). */
    fun slopeCapacity(s: GameState, eco: Economy, id: String, qty: Int): Pair<Double, Double> {
        val st = s.station
        val slot = st.map.slope(id)
        val level = s.slopeLevel(id)
        return Slopes.capacity(st, slot, level, eco.modifiers) to Slopes.capacity(st, slot, level + qty, eco.modifiers)
    }

    /** Próximo hito (×2) de un generador con [count] unidades; null si ya los tiene todos. */
    fun nextMilestone(count: Int): Int? = Balance.MILESTONES.firstOrNull { it > count }

    /**
     * Si abrir [slot] estrena un color de pista, cuánto sube el bonus de variedad (0,10 = +10 %).
     * Devuelve 0 si la pista ya está abierta o su color ya existe.
     */
    fun varietyGain(s: GameState, slot: SlopeSlot): Double {
        if (s.slopeLevel(slot.id) > 0) return 0.0
        val open = s.station.map.slopes.filter { s.slopeLevel(it.id) > 0 }.map { it.difficulty }.toSet()
        if (slot.difficulty in open) return 0.0
        val bonus = Balance.VARIETY_BONUS
        val before = bonus[open.size.coerceIn(0, bonus.size - 1)]
        val after = bonus[(open.size + 1).coerceIn(0, bonus.size - 1)]
        return after - before
    }

    /** Variedad que gana construir el remonte [id] (abre su pista principal si estaba cerrada). */
    fun liftVarietyGain(s: GameState, id: String): Double {
        val map = s.station.map
        return if (s.liftLevel(id) > 0) 0.0 else varietyGain(s, map.slope(map.lift(id).mainSlope))
    }
}
