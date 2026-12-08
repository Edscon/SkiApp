package com.skiapp.engine

import com.skiapp.data.Balance
import com.skiapp.data.Difficulty
import com.skiapp.data.Effect
import com.skiapp.data.GeneratorDef
import com.skiapp.data.LiftSlot
import com.skiapp.data.LiftTypeDef
import com.skiapp.data.PerkEffect
import com.skiapp.data.Products
import com.skiapp.data.ServiceDef
import com.skiapp.data.SlopeSlot
import com.skiapp.data.StationDef
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Multiplicadores acumulados: los de las mejoras de la temporada, los permanentes (Cristales,
 * logros, ventajas y el ×2 comprado) y los de un rato (nevada y Turbo). Es el único sitio que los suma.
 */
data class Modifiers(
    val clickMult: Double = 1.0,
    val clickShare: Double = Balance.BASE_CLICK_INCOME_SHARE,
    val demandMult: Double = 1.0,
    val generatorMult: Map<String, Double> = emptyMap(),
    val serviceMult: Map<String, Double> = emptyMap(),
    val liftMult: Double = 1.0,
    val slopeMult: Double = 1.0,
    val ticketMult: Double = 1.0,
    val satisfactionFloor: Double = 0.0,
    val queueTolerance: Double = 1.0,
    val offlineHours: Double = Balance.OFFLINE_CAP_HOURS,
    /** Bonus permanente de ingresos: +2 % por Cristal ganado y +1 % por logro ([Progress.incomeBonus]). */
    val permanentBonus: Double = 1.0,
    /** Fracción del precio que cuestan las mejoras únicas (ventaja «Ofertas»). */
    val upgradeCostMult: Double = 1.0,
    /** Múltiplo de Cristales al cerrar la temporada (ventaja «Prensa»). */
    val crystalMult: Double = 1.0,
    /** Nevada en curso: ×3 ingresos mientras nieva. */
    val snowMult: Double = 1.0,
    /** Las nubes pasan este múltiplo de veces más a menudo (ventaja «Meteorólogo»). */
    val cloudFrequency: Double = 1.0,
    /** Turbo de anuncio: ×2 ingresos mientras dure. */
    val turboMult: Double = 1.0,
    /** Ingresos ×2 comprado: para siempre, encima del Turbo y de la nevada. */
    val purchaseMult: Double = 1.0,
) {
    fun generator(id: String): Double = generatorMult[id] ?: 1.0
    fun service(id: String): Double = serviceMult[id] ?: 1.0

    /** Todo lo que multiplica los ingresos (y el valor de cada toque). */
    val incomeMult: Double get() = permanentBonus * snowMult * turboMult * purchaseMult

    companion object {
        fun of(s: GameState): Modifiers {
            val p = s.progress
            val snowing = s.weather.snowing
            val bought = s.purchases.doubleIncome
            if (s.upgrades.isEmpty() && p.crystalsEarned == 0L && p.perks.isEmpty() && p.achievements.isEmpty() &&
                !snowing && !p.turbo && !bought
            ) {
                return NONE
            }
            var m = Modifiers(
                permanentBonus = 1.0 + p.incomeBonus,
                snowMult = if (snowing) Balance.SNOW_MULT else 1.0,
                turboMult = if (p.turbo) Balance.TURBO_MULT else 1.0,
                purchaseMult = if (bought) Products.DOUBLE_MULT else 1.0,
            )
            for (u in s.station.upgrades) {
                if (u.id !in s.upgrades) continue
                m = when (val e = u.effect) {
                    is Effect.ClickMult -> m.copy(clickMult = m.clickMult * e.mult)
                    is Effect.ClickIncomeShare -> m.copy(clickShare = m.clickShare + e.add)
                    is Effect.DemandMult -> m.copy(demandMult = m.demandMult * e.mult)
                    is Effect.GeneratorMult -> m.copy(generatorMult = m.generatorMult + (e.id to m.generator(e.id) * e.mult))
                    is Effect.ServiceMult -> m.copy(serviceMult = m.serviceMult + (e.id to m.service(e.id) * e.mult))
                    is Effect.LiftCapacityMult -> m.copy(liftMult = m.liftMult * e.mult)
                    is Effect.SlopeCapacityMult -> m.copy(slopeMult = m.slopeMult * e.mult)
                    is Effect.TicketMult -> m.copy(ticketMult = m.ticketMult * e.mult)
                    is Effect.SatisfactionFloor -> m.copy(satisfactionFloor = max(m.satisfactionFloor, e.min))
                    is Effect.QueueTolerance -> m.copy(queueTolerance = m.queueTolerance * e.mult)
                    is Effect.OfflineHours -> m.copy(offlineHours = m.offlineHours + e.add)
                }
            }
            for (perk in Balance.perks) {
                if (perk.id !in p.perks) continue
                m = when (val e = perk.effect) {
                    is PerkEffect.OfflineHours -> m.copy(offlineHours = m.offlineHours + e.add)
                    is PerkEffect.UpgradeDiscount -> m.copy(upgradeCostMult = m.upgradeCostMult * e.mult)
                    is PerkEffect.CrystalMult -> m.copy(crystalMult = m.crystalMult * e.mult)
                    is PerkEffect.CloudFrequency -> m.copy(cloudFrequency = m.cloudFrequency * e.mult)
                    // El resto actúa al empezar la temporada (GameEngine.newSeason).
                    is PerkEffect.StartMoney, is PerkEffect.StartGenerators, is PerkEffect.StartLiftLevels,
                    is PerkEffect.StartZone -> m
                }
            }
            return m
        }

        private val NONE = Modifiers()
    }
}

/** Fórmulas de los generadores de afluencia. */
object Generators {

    /** Multiplicador por hitos: ×2 por cada hito (10, 25, 50, 100) alcanzado. */
    fun milestoneMult(count: Int): Double {
        var m = 1.0
        for (h in Balance.MILESTONES) if (count >= h) m *= 2.0
        return m
    }

    /** Esquiadores/min que aporta un generador con [count] unidades (antes de multiplicadores globales). */
    fun rate(def: GeneratorDef, count: Int, mods: Modifiers): Double =
        if (count <= 0) 0.0 else def.rate * count * milestoneMult(count) * mods.generator(def.id)

    fun nextCost(def: GeneratorDef, owned: Int): Double = Costs.next(def.baseCost, Balance.GENERATOR_GROWTH, owned)
}

/** Fórmulas de los servicios. */
object Services {
    /** Gasto por esquiador de [count] unidades, sin el multiplicador de precios de la zona. */
    fun spend(def: ServiceDef, count: Int, mods: Modifiers): Double = def.spend * count * mods.service(def.id)
}

/**
 * Fórmulas de los remontes. Cada nivel es el tipo siguiente de la estación; más allá del último
 * («Telecabina» en la primera estación, «Teleférico» en la Gran Estación) siguen los «+k».
 */
object Lifts {
    /** Índice de tipo (0 = Cinta, 1 = Telesquí…); -1 si no está construido. */
    fun typeIndex(slot: LiftSlot, level: Int): Int = if (level <= 0) -1 else slot.minType + level - 1

    fun typeDef(st: StationDef, typeIndex: Int): LiftTypeDef = st.liftTypes[typeIndex.coerceIn(0, st.maxLiftType)]

    /** Niveles extra por encima del último tipo. */
    fun extra(st: StationDef, typeIndex: Int): Int = max(0, typeIndex - st.maxLiftType)

    fun typeCapacity(st: StationDef, typeIndex: Int): Double =
        typeDef(st, typeIndex).capacity * Balance.LIFT_EXTRA_CAPACITY_GROWTH.pow(extra(st, typeIndex))

    fun typeCost(st: StationDef, typeIndex: Int): Double =
        typeDef(st, typeIndex).cost * Balance.LIFT_EXTRA_COST_GROWTH.pow(extra(st, typeIndex))

    fun capacity(st: StationDef, slot: LiftSlot, level: Int, mods: Modifiers): Double {
        if (level <= 0) return 0.0
        return typeCapacity(st, typeIndex(slot, level)) * st.zone(slot.zone).capacityMult * mods.liftMult
    }

    /** Coste de subir de [level] a level + 1. Construir (nivel 0 → 1) incluye abrir su pista principal. */
    fun nextCost(st: StationDef, slot: LiftSlot, level: Int): Double {
        val typeAfter = slot.minType + level
        var cost = typeCost(st, typeAfter) * st.zone(slot.zone).costMult
        if (level == 0) cost += Slopes.openCost(st, st.map.slope(slot.mainSlope))
        return cost
    }
}

/** Fórmulas de las pistas. */
object Slopes {
    fun capacity(st: StationDef, slot: SlopeSlot, level: Int, mods: Modifiers): Double {
        if (level <= 0) return 0.0
        return Balance.slopeBaseCapacity.getValue(slot.difficulty) * st.zone(slot.zone).capacityMult *
            Balance.SLOPE_LEVEL_CAPACITY_GROWTH.pow(level - 1) * mods.slopeMult
    }

    fun openCost(st: StationDef, slot: SlopeSlot): Double =
        Balance.slopeOpenCost.getValue(slot.difficulty) * st.zone(slot.zone).costMult

    /** Coste de subir de [level] a level + 1 (nivel 0 → 1 es abrirla). */
    fun nextCost(st: StationDef, slot: SlopeSlot, level: Int): Double =
        if (level <= 0) openCost(st, slot)
        else openCost(st, slot) * Balance.SLOPE_FIRST_UPGRADE_FACTOR * Balance.SLOPE_LEVEL_COST_GROWTH.pow(level - 1)
}

/** Foto de la economía en un instante: todo lo que se deriva del estado. */
data class Economy(
    /** Multiplicador de precios de la zona abierta (forfait y servicios). */
    val priceMult: Double,
    val ticketPrice: Double,
    /** € que gasta en servicios cada esquiador satisfecho (ya con el multiplicador de la zona). */
    val serviceSpend: Double,
    val baseDemand: Double,
    val reputationMult: Double,
    val varietyColors: Int,
    val varietyMult: Double,
    val demandMult: Double,
    /** Esquiadores/min que querrían venir. */
    val demand: Double,
    val liftCapacity: Double,
    val slopeCapacity: Double,
    /** Esquiadores/min que la estación puede absorber: mín(remontes, pistas). */
    val capacity: Double,
    /** Esquiadores/min atendidos: mín(demanda, capacidad). Solo estos pagan. */
    val served: Double,
    val occupancy: Double,
    val satisfaction: Double,
    val incomePerSecond: Double,
    /** Multiplicador de ingresos permanente y temporal (Cristales…); ya incluido en [incomePerSecond]. */
    val incomeMult: Double,
    val clickValue: Double,
    val bottleneck: Bottleneck,
    val offlineCapHours: Double,
    val modifiers: Modifiers,
) {
    companion object {
        fun of(s: GameState, mods: Modifiers = Modifiers.of(s)): Economy {
            val st = s.station
            val price = st.zone(s.zone).priceMult
            val ticket = Balance.BASE_TICKET_PRICE * price * mods.ticketMult

            var spend = 0.0
            for (def in st.services) spend += Services.spend(def, s.serviceCount(def.id), mods)
            spend *= price

            var baseDemand = 0.0
            for (def in st.generators) baseDemand += Generators.rate(def, s.generatorCount(def.id), mods)

            val rep = s.reputation.coerceIn(0.0, Balance.REP_MAX)
            val repMult = Balance.REP_MULT_MIN + (Balance.REP_MULT_MAX - Balance.REP_MULT_MIN) * (rep / Balance.REP_MAX)

            var colors = 0
            for (d in Difficulty.entries) {
                if (st.map.slopes.any { it.difficulty == d && s.slopeLevel(it.id) > 0 }) colors++
            }
            val varietyMult = 1.0 + Balance.VARIETY_BONUS[colors.coerceIn(0, Balance.VARIETY_BONUS.size - 1)]

            val demand = baseDemand * repMult * varietyMult * mods.demandMult

            var liftCap = 0.0
            for (slot in st.map.lifts) liftCap += Lifts.capacity(st, slot, s.liftLevel(slot.id), mods)
            var slopeCap = 0.0
            for (slot in st.map.slopes) slopeCap += Slopes.capacity(st, slot, s.slopeLevel(slot.id), mods)
            val capacity = min(liftCap, slopeCap)

            val served = min(demand, capacity)
            val occupancy = if (capacity > 0) demand / capacity else 0.0
            val satisfaction = satisfaction(occupancy, mods)
            // Los esquiadores descontentos gastan menos en servicios (ver docs/balance.md).
            val incomeMult = mods.incomeMult
            val income = served / 60.0 * (ticket + spend * satisfaction) * incomeMult
            val click = ticket * mods.clickMult * incomeMult + mods.clickShare * income
            val bottleneck = when {
                occupancy <= 1.0 -> Bottleneck.NONE
                liftCap <= slopeCap -> Bottleneck.LIFTS
                else -> Bottleneck.SLOPES
            }
            return Economy(
                priceMult = price,
                ticketPrice = ticket,
                serviceSpend = spend,
                baseDemand = baseDemand,
                reputationMult = repMult,
                varietyColors = colors,
                varietyMult = varietyMult,
                demandMult = mods.demandMult,
                demand = demand,
                liftCapacity = liftCap,
                slopeCapacity = slopeCap,
                capacity = capacity,
                served = served,
                occupancy = occupancy,
                satisfaction = satisfaction,
                incomePerSecond = income,
                incomeMult = incomeMult,
                clickValue = click,
                bottleneck = bottleneck,
                offlineCapHours = mods.offlineHours,
                modifiers = mods,
            )
        }

        /** 100 % mientras no haya saturación; por encima, 1/ocupación². */
        fun satisfaction(occupancy: Double, mods: Modifiers): Double {
            val occ = occupancy / mods.queueTolerance
            val raw = if (occ <= 1.0) 1.0 else 1.0 / (occ * occ)
            return max(raw, mods.satisfactionFloor)
        }
    }
}
