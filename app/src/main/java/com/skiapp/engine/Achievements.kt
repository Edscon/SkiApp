package com.skiapp.engine

import com.skiapp.data.AchievementDef
import com.skiapp.data.Balance
import com.skiapp.data.Goal
import com.skiapp.data.Stations
import kotlin.math.max
import kotlin.math.min

/**
 * Logros: objetivos sencillos que, una vez cumplidos, se guardan para siempre y dan +1 % de
 * ingresos cada uno ([Progress.incomeBonus], que suma [Modifiers.of]). Se comprueban en cada tick.
 */
object Achievements {

    /** Añade a la partida los logros que se acaban de cumplir (la misma partida si no hay ninguno). */
    fun update(s: GameState, eco: Economy): GameState {
        val have = s.progress.achievements
        var add: ArrayList<String>? = null
        for (def in Balance.achievements) {
            if (def.id in have || progress(s, eco, def.goal) < 1.0) continue
            add = (add ?: ArrayList(2)).apply { this += def.id }
        }
        if (add == null) return s
        return s.copy(progress = s.progress.copy(achievements = have + add))
    }

    /** Cuánto se ha avanzado hacia el objetivo, de 0 a 1 (1 = cumplido). */
    fun progress(s: GameState, eco: Economy, goal: Goal): Double {
        val st = s.station
        val p = s.progress
        val x = when (goal) {
            is Goal.Generator -> s.generatorCount(goal.id).toDouble() / goal.count
            is Goal.Services -> s.services.values.sum().toDouble() / goal.count
            Goal.AllServices -> st.services.count { s.serviceCount(it.id) > 0 }.toDouble() / st.services.size
            is Goal.Service -> if (s.serviceCount(goal.id) > 0) 1.0 else 0.0
            is Goal.LiftType -> {
                // El índice del tipo en la escalera de la estación: «Telecabina +k» ya pasa de la Telecabina.
                val target = st.liftTypes.indexOfFirst { it.id == goal.id }
                if (target <= 0) 0.0 else bestLiftType(s).toDouble() / target
            }
            is Goal.Colors -> eco.varietyColors.toDouble() / goal.count
            is Goal.SlopeColor ->
                if (st.map.slopes.any { it.difficulty == goal.difficulty && s.slopeLevel(it.id) > 0 }) 1.0 else 0.0
            is Goal.Upgrades -> s.upgrades.size.toDouble() / goal.count
            is Goal.Zone -> when {
                // Para mudarse hubo que abrir la última zona de la estación anterior.
                p.station > goal.station -> 1.0
                p.station < goal.station -> 0.0
                s.zone >= goal.zone -> 1.0
                // La zona siguiente se llena como su cartel: lo ahorrado frente a su precio. Hasta
                // abrirla no llega al 100 %, aunque ya se pueda pagar.
                s.zone == goal.zone - 1 -> min(ALMOST, s.money / st.zone(goal.zone).unlockCost)
                else -> 0.0
            }
            is Goal.Served -> eco.served / goal.perMinute
            is Goal.Income -> eco.incomePerSecond / goal.perSecond
            is Goal.Taps -> s.lifetimeTaps.toDouble() / goal.count
            is Goal.Stars -> s.reputation / goal.stars
            is Goal.Seasons -> p.seasons.toDouble() / goal.count
            is Goal.Perks -> p.perks.size.toDouble() / goal.count
            is Goal.Crystals -> p.crystalsEarned.toDouble() / goal.count
            is Goal.Station ->
                if (p.station >= goal.id) 1.0 else min(ALMOST, p.crystalsEarned.toDouble() / Stations.get(goal.id).unlockCrystals)
        }
        return if (x.isNaN()) 0.0 else x.coerceIn(0.0, 1.0)
    }

    /** Los [n] logros pendientes más avanzados (a igualdad, el que va antes en la lista). */
    fun closest(s: GameState, eco: Economy, n: Int): List<Pair<AchievementDef, Double>> =
        Balance.achievements.asSequence()
            .filter { it.id !in s.progress.achievements }
            .map { it to progress(s, eco, it.goal) }
            .sortedByDescending { it.second }
            .take(n)
            .toList()

    /** Tope del avance de lo que aún hay que hacer a mano (abrir la zona, mudarse): 99 %. */
    private const val ALMOST = 0.99

    /** El tipo más alto (índice en la escalera de la estación) de los remontes construidos; -1 si ninguno. */
    private fun bestLiftType(s: GameState): Int {
        var best = -1
        for (slot in s.station.map.lifts) {
            val level = s.liftLevel(slot.id)
            if (level > 0) best = max(best, Lifts.typeIndex(slot, level))
        }
        return best
    }
}
