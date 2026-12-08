package com.skiapp.engine

import com.skiapp.data.Balance
import com.skiapp.data.Effect
import com.skiapp.data.SlopeSlot
import com.skiapp.data.UpgradeDef
import kotlin.math.max

/** Compras que pueden subir la capacidad: remontes, pistas y mejoras de capacidad. */
enum class CapacityKind { LIFT, SLOPE, UPGRADE }

/**
 * Una compra que se puede hacer ya, con lo que cuesta y cuánto sube la capacidad de la estación
 * ([gain]: 0,16 = +16 %). Como la capacidad es la menor de remontes y pistas, mejorar el lado que
 * sobra no la sube: da 0.
 */
data class CapacityOffer(val kind: CapacityKind, val id: String, val cost: Double, val gain: Double)

/** Lo que hay detrás de cada tarjeta del panel de compras, con su modo ×1 / ×10 / Máx si lo tiene. */
sealed interface Purchase {
    val mode: BuyMode get() = BuyMode.ONE

    data class Generator(val id: String, override val mode: BuyMode) : Purchase
    data class Service(val id: String, override val mode: BuyMode) : Purchase
    data class Lift(val id: String) : Purchase
    data class Slope(val id: String, override val mode: BuyMode) : Purchase
    data class Upgrade(val id: String) : Purchase
    /** Abrir la zona siguiente. */
    data object Zone : Purchase
}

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

    /**
     * Lo que sube la capacidad de la estación comprar [id] tal y como lo ofrece su tarjeta (una
     * pista, en el modo [mode]); null si ahora no se puede comprar (bloqueado, ya comprado o no es
     * una mejora de capacidad). Se compra de verdad sobre una copia con el dinero justo: un remonte
     * nuevo abre también su pista principal, igual que al comprarlo.
     */
    fun capacityOffer(s: GameState, eco: Economy, kind: CapacityKind, id: String, mode: BuyMode = BuyMode.ONE): CapacityOffer? {
        val now = eco.capacity
        if (now <= 0.0) return null
        val cost: Double
        val after: GameState?
        when (kind) {
            CapacityKind.LIFT -> {
                cost = GameEngine.quoteLift(s, id).cost
                after = GameEngine.buyLift(s.copy(money = cost), id)
            }
            CapacityKind.SLOPE -> {
                cost = GameEngine.quoteSlope(s, id, mode).cost
                after = GameEngine.buySlope(s.copy(money = cost), id, mode)
            }
            CapacityKind.UPGRADE -> {
                val u = s.station.upgrade(id)
                if (u == null || !raisesCapacity(u)) return null
                cost = GameEngine.upgradeCost(s, u)
                after = GameEngine.buyUpgrade(s.copy(money = cost), id)
            }
        }
        if (after == null) return null
        return CapacityOffer(kind, id, cost, max(0.0, Economy.of(after).capacity / now - 1.0))
    }

    /**
     * [capacityOffer] de cada tarjeta que hoy sube capacidad: remontes, pistas (en el modo [mode]) y
     * mejoras de capacidad, de las pestañas ya desveladas.
     */
    fun capacityOffers(s: GameState, eco: Economy, mode: BuyMode): List<CapacityOffer> {
        val st = s.station
        val out = ArrayList<CapacityOffer>()
        if (s.isRevealed(Unlocks.TAB_LIFTS)) {
            for (slot in st.map.lifts) capacityOffer(s, eco, CapacityKind.LIFT, slot.id)?.let { out += it }
        }
        if (s.isRevealed(Unlocks.TAB_SLOPES)) {
            for (slot in st.map.slopes) capacityOffer(s, eco, CapacityKind.SLOPE, slot.id, mode)?.let { out += it }
        }
        if (s.isRevealed(Unlocks.TAB_UPGRADES)) {
            for (u in st.upgrades) if (raisesCapacity(u)) capacityOffer(s, eco, CapacityKind.UPGRADE, u.id)?.let { out += it }
        }
        return out
    }

    /**
     * La mejor opción para la capacidad: la que más la sube por cada €. Siempre que alguna la suba,
     * también cuando aún caben todos: así se ve qué conviene comprar antes de que falten plazas.
     */
    fun bestCapacityOffer(offers: List<CapacityOffer>): CapacityOffer? =
        offers.filter { it.gain > MIN_GAIN && it.cost > 0.0 }.maxByOrNull { it.gain / it.cost }

    /** La mejor opción de [s] con el modo de compra [mode]. */
    fun bestCapacityOffer(s: GameState, eco: Economy, mode: BuyMode): CapacityOffer? =
        bestCapacityOffer(capacityOffers(s, eco, mode))

    /** Por debajo de esto, la compra no sube la capacidad (ruido de redondeo). */
    const val MIN_GAIN = 1e-9

    /**
     * Cuánto cambian los ingresos al hacer la compra [p] tal y como la ofrece su tarjeta (0,12 =
     * +12 %), con la reputación de ahora. Más afluencia de la que cabe los baja (los esquiadores
     * descontentos gastan menos en servicios) y la capacidad que falta los sube. Null si ahora no se
     * puede comprar (bloqueada, ya comprada…) o si aún no hay ingresos con los que comparar.
     */
    fun incomeChange(s: GameState, eco: Economy, p: Purchase): Double? {
        val now = eco.incomePerSecond
        if (now <= 0.0) return null
        val after = afterPurchase(s, p) ?: return null
        return Economy.of(after).incomePerSecond / now - 1.0
    }

    /**
     * La partida justo después de la compra [p], se pueda pagar ya o no: lo que promete su tarjeta.
     * En Máx, con la cantidad del presupuesto de ahora. Null si no se puede comprar.
     */
    fun afterPurchase(s: GameState, p: Purchase): GameState? = when (p) {
        is Purchase.Generator -> if (!s.station.hasGenerator(p.id)) {
            null
        } else {
            val q = GameEngine.quoteGenerator(s, p.id, p.mode)
            s.copy(generators = s.generators + (p.id to s.generatorCount(p.id) + q.quantity))
        }
        is Purchase.Service -> if (!GameEngine.serviceAvailable(s, p.id)) {
            null
        } else {
            val q = GameEngine.quoteService(s, p.id, p.mode)
            s.copy(services = s.services + (p.id to s.serviceCount(p.id) + q.quantity))
        }
        // Con el dinero justo, la compra es la de verdad: un remonte nuevo abre también su pista.
        is Purchase.Lift -> GameEngine.buyLift(s.copy(money = GameEngine.quoteLift(s, p.id).cost), p.id)
        is Purchase.Slope -> GameEngine.buySlope(s.copy(money = GameEngine.quoteSlope(s, p.id, p.mode).cost), p.id, p.mode)
        is Purchase.Upgrade -> s.station.upgrade(p.id)?.let { GameEngine.buyUpgrade(s.copy(money = GameEngine.upgradeCost(s, it)), p.id) }
        Purchase.Zone -> GameEngine.nextZone(s)?.let { GameEngine.unlockZone(s.copy(money = it.unlockCost)) }
    }

    private fun raisesCapacity(u: UpgradeDef) = u.effect is Effect.LiftCapacityMult || u.effect is Effect.SlopeCapacityMult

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
