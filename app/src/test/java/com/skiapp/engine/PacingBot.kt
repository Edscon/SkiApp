package com.skiapp.engine

import com.skiapp.data.Balance
import com.skiapp.data.MountainMap

/**
 * Jugador automático «codicioso» para medir el ritmo. Toca la Taquilla [tapsPerSecond] veces por
 * segundo y compra siempre lo que antes se amortiza (espera hasta poder pagarlo + coste / ganancia),
 * viendo solo lo que la interfaz enseñaría.
 *
 * Con `closeSeasons`, además juega varias temporadas: cierra cada una cuando sus Cristales por hora
 * dejan de subir y gasta los Cristales en la tienda (siempre la ventaja más barata que pueda pagar).
 */
class PacingBot(private val tapsPerSecond: Double = 2.0) {

    var state: GameState = GameEngine.newGame()
        private set
    /** Tiempo de juego activo total, sumando todas las temporadas (s). */
    var time = 0.0
        private set
    var firstGenerator: Double? = null
        private set
    var firstLiftUpgrade: Double? = null
        private set
    /** Cuándo se abrió cada zona en la primera temporada (s). */
    val zoneReached = HashMap<Int, Double>()
    /** Rato más largo sin comprar nada (s) y cuándo empezó. */
    var longestWait = 0.0
        private set
    var longestWaitFrom = 0.0
        private set
    /** Temporadas ya cerradas. */
    val seasons = ArrayList<Season>()

    /** Resumen de una temporada cerrada. Los tiempos de zona son de la temporada (s). */
    class Season(
        val number: Int,
        val station: Int,
        val startedAt: Double,
        val zoneTimes: Map<Int, Double>,
        val length: Double,
        val crystals: Long,
        val crystalsTotal: Long,
        val perks: List<String>,
    ) {
        val lastZone: Double? get() = zoneTimes[Balance.zones.size]
    }

    private var lastPurchase = 0.0
    private val log = ArrayList<String>()
    private val counts = LinkedHashMap<String, Int>()
    private var seasonZones = HashMap<Int, Double>()
    private var seasonStart = 0.0
    private var bestRate = 0.0

    private class Option(val label: String, val cost: Double, val apply: (GameState) -> GameState?)

    /**
     * Juega hasta [maxSeconds] de tiempo total. Con [stopAtLastZone], para al abrir la última zona en
     * la primera temporada; con [closeSeasons], cierra temporadas hasta que [stopWhen] diga basta.
     */
    fun run(
        maxSeconds: Double,
        dt: Double = 0.1,
        decideEvery: Double = 1.0,
        stopAtLastZone: Boolean = true,
        closeSeasons: Boolean = false,
        stopWhen: (PacingBot) -> Boolean = { false },
    ) {
        var taps = 0.0
        var sinceDecision = decideEvery
        var nextCheckpoint = (time / CHECKPOINT_SECONDS).toInt() * CHECKPOINT_SECONDS + CHECKPOINT_SECONDS
        while (time < maxSeconds && !(stopAtLastZone && Balance.zones.size in zoneReached) && !stopWhen(this)) {
            if (time >= nextCheckpoint && seasons.isEmpty()) {
                nextCheckpoint += CHECKPOINT_SECONDS
                val e = Economy.of(state)
                log += "%7.1f min  ··· zona %d, %s, demanda %s, capacidad %s (remontes %s, pistas %s), gasto %s/esq, ★ %s".format(
                    time / 60, state.zone, Fmt.perSecond(e.incomePerSecond), Fmt.compact(e.demand), Fmt.compact(e.capacity),
                    Fmt.compact(e.liftCapacity), Fmt.compact(e.slopeCapacity), Fmt.money(e.serviceSpend),
                    Fmt.oneDecimal(state.reputation),
                )
            }
            state = GameEngine.tick(state, dt)
            time += dt
            taps += dt * tapsPerSecond
            while (taps >= 1.0) {
                state = GameEngine.tap(state).state
                taps -= 1.0
            }
            sinceDecision += dt
            if (sinceDecision >= decideEvery) {
                sinceDecision = 0.0
                shop()
                if (closeSeasons) maybeCloseSeason()
            }
        }
    }

    /**
     * Cierra la temporada cuando sus Cristales por hora dejan de subir. La tasa usa la fórmula sin
     * redondear, para que los saltos de un Cristal no la confundan.
     */
    private fun maybeCloseSeason() {
        if (!GameEngine.canCloseSeason(state)) return
        val rate = GameEngine.crystalsFor(state.totalEarned) / state.playSeconds.coerceAtLeast(1.0)
        if (rate > bestRate) bestRate = rate
        if (rate >= bestRate * (1.0 - RATE_DROP) && state.playSeconds < MAX_SEASON_SECONDS) return
        val gained = GameEngine.seasonCrystals(state)
        val number = state.progress.seasons + 1
        val station = state.progress.station
        val length = state.playSeconds
        state = GameEngine.closeSeason(state, 0L) ?: return
        val perks = ArrayList<String>()
        while (true) {
            val p = Balance.perks.filter { !state.progress.hasPerk(it.id) && it.cost <= state.progress.crystals }
                .minByOrNull { it.cost } ?: break
            state = GameEngine.buyPerk(state, p.id) ?: break
            perks += p.id
        }
        state = Unlocks.update(state, Economy.of(state))
        seasons += Season(number, station, seasonStart, seasonZones, length, gained, state.progress.crystalsEarned, perks)
        seasonZones = HashMap()
        seasonStart = time
        bestRate = 0.0
        markPurchase()
    }

    /** Compra mientras lo mejor sea asequible; si no, espera a poder pagarlo. */
    private fun shop() {
        repeat(50) {
            val best = bestOption() ?: return
            if (state.money < best.cost) return
            val next = best.apply(state) ?: return
            state = Unlocks.update(next, Economy.of(next))
            record(best.label)
        }
    }

    private fun bestOption(): Option? {
        val now = Economy.of(state)
        val income = now.incomePerSecond + tapsPerSecond * now.clickValue
        val base = value(state)
        var best: Option? = null
        var bestScore = Double.MAX_VALUE
        for (o in options()) {
            // Se valora como si ya se pudiera pagar: lo que interesa es la ganancia.
            val after = o.apply(state.copy(money = maxOf(state.money, o.cost))) ?: continue
            val gain = value(after) - base
            if (gain <= 1e-9) continue
            val wait = if (state.money >= o.cost) 0.0 else (o.cost - state.money) / income
            val score = wait + o.cost / gain
            if (score < bestScore) {
                bestScore = score
                best = o
            }
        }
        return best
    }

    /** Lo que la interfaz ofrece ahora mismo (pestañas y tarjetas desveladas), más parejas remonte + pista. */
    private fun options(): List<Option> {
        val s = state
        val out = ArrayList<Option>()
        for (g in Balance.generators) {
            if (!s.isRevealed(Unlocks.generatorKey(g.id))) continue
            out += Option("gen:${g.id}", GameEngine.quoteGenerator(s, g.id, BuyMode.ONE).cost) {
                GameEngine.buyGenerator(it, g.id, BuyMode.ONE)
            }
        }
        if (s.isRevealed(Unlocks.TAB_SERVICES)) {
            for (sv in Balance.services) {
                if (!s.isRevealed(Unlocks.serviceKey(sv.id)) || !GameEngine.serviceAvailable(s, sv.id)) continue
                out += Option("svc:${sv.id}", GameEngine.quoteService(s, sv.id, BuyMode.ONE).cost) {
                    GameEngine.buyService(it, sv.id, BuyMode.ONE)
                }
            }
        }
        val lifts = ArrayList<Option>()
        if (s.isRevealed(Unlocks.TAB_LIFTS)) {
            for (l in MountainMap.lifts) {
                if (GameEngine.liftAvailability(s, l.id) != Availability.OK) continue
                lifts += Option("lift:${l.id}", GameEngine.quoteLift(s, l.id).cost) { GameEngine.buyLift(it, l.id) }
            }
        }
        val slopes = ArrayList<Option>()
        if (s.isRevealed(Unlocks.TAB_SLOPES)) {
            for (sl in MountainMap.slopes) {
                if (GameEngine.slopeAvailability(s, sl.id) != Availability.OK) continue
                slopes += Option("slope:${sl.id}", GameEngine.quoteSlope(s, sl.id, BuyMode.ONE).cost) {
                    GameEngine.buySlope(it, sl.id, BuyMode.ONE)
                }
            }
        }
        // Remontes y pistas se complementan (capacidad = mínimo de los dos): a veces solo sirve subir ambos.
        val capacity = ArrayList<Option>(lifts.size + slopes.size + lifts.size * slopes.size)
        capacity += lifts
        capacity += slopes
        for (l in lifts) for (sl in slopes) {
            capacity += Option("${l.label}+${sl.label}", l.cost + sl.cost) { st -> l.apply(st)?.let { sl.apply(it) } }
        }
        out += capacity
        // Ampliar: capacidad nueva más los generadores que hacen falta para llenarla (lo que haría
        // un jugador al ver la barra de demanda/capacidad).
        val fill = fillPlan(s)
        if (fill.ids.isNotEmpty()) {
            for (c in capacity) {
                val after = c.apply(s.copy(money = Double.MAX_VALUE / 4)) ?: continue
                val e = Economy.of(after.copy(reputation = Balance.REP_MAX))
                val missing = e.capacity - e.demand
                if (missing <= 0.0) continue
                val k = e.reputationMult * e.varietyMult * e.demandMult
                var n = fill.cumDemand.indexOfFirst { it * k >= missing }
                if (n < 0) n = fill.ids.size - 1
                val ids = fill.ids.subList(0, n + 1)
                out += Option("${c.label}+gens", c.cost + fill.cumCost[n]) { st ->
                    var x = c.apply(st)
                    for (id in ids) x = x?.let { GameEngine.buyGenerator(it, id, BuyMode.ONE) }
                    x
                }
            }
        }
        if (s.isRevealed(Unlocks.TAB_UPGRADES)) {
            for (u in Balance.upgrades) {
                if (!GameEngine.upgradeVisible(s, u)) continue
                out += Option("upg:${u.id}", GameEngine.upgradeCost(s, u)) { GameEngine.buyUpgrade(it, u.id) }
            }
        }
        // El cartel de la zona siguiente está siempre en el mapa.
        GameEngine.nextZone(s)?.let { z ->
            out += Option("zone:${z.zone}", z.unlockCost) { GameEngine.unlockZone(it) }
        }
        return out
    }

    private class FillPlan(val ids: List<String>, val cumCost: DoubleArray, val cumDemand: DoubleArray)

    /** Generadores a comprar, uno a uno, eligiendo siempre el que más afluencia da por euro. */
    private fun fillPlan(s: GameState, maxUnits: Int = 150): FillPlan {
        val mods = Modifiers.of(s)
        val gens = Balance.generators.filter { s.isRevealed(Unlocks.generatorKey(it.id)) }
        val owned = HashMap<String, Int>()
        gens.forEach { owned[it.id] = s.generatorCount(it.id) }
        val ids = ArrayList<String>()
        val cost = DoubleArray(maxUnits)
        val demand = DoubleArray(maxUnits)
        var c = 0.0
        var d = 0.0
        val budget = (s.money + 1.0) * 2_000.0
        while (ids.size < maxUnits && gens.isNotEmpty()) {
            var best: String? = null
            var bestRatio = -1.0
            var bestCost = 0.0
            var bestGain = 0.0
            for (g in gens) {
                val n = owned.getValue(g.id)
                val gain = Generators.rate(g, n + 1, mods) - Generators.rate(g, n, mods)
                val price = Generators.nextCost(g, n)
                if (gain / price > bestRatio) {
                    bestRatio = gain / price
                    best = g.id
                    bestCost = price
                    bestGain = gain
                }
            }
            if (best == null || c + bestCost > budget) break
            owned[best] = owned.getValue(best) + 1
            c += bestCost
            d += bestGain
            cost[ids.size] = c
            demand[ids.size] = d
            ids += best
        }
        return FillPlan(ids, cost.copyOf(ids.size), demand.copyOf(ids.size))
    }

    /**
     * Valor de un estado: ingresos por segundo (más los toques) con la reputación a la que tiende,
     * para no despreciar la capacidad que solo se nota cuando la reputación se recupera.
     */
    private fun value(s: GameState): Double {
        val e = steady(s)
        return e.incomePerSecond + tapsPerSecond * e.clickValue
    }

    private fun steady(s: GameState): Economy {
        val mods = Modifiers.of(s)
        val top = Economy.of(s.copy(reputation = Balance.REP_MAX), mods)
        if (top.capacity <= 0.0) return top
        val repMultTop = Balance.REP_MULT_MAX
        fun repMult(r: Double) = Balance.REP_MULT_MIN + (Balance.REP_MULT_MAX - Balance.REP_MULT_MIN) * r / Balance.REP_MAX
        // Punto fijo r = 5·satisfacción(r); la satisfacción baja al subir r: bisección.
        var lo = 0.0
        var hi = Balance.REP_MAX
        repeat(30) {
            val mid = (lo + hi) / 2
            val occ = top.demand * repMult(mid) / repMultTop / top.capacity
            if (Economy.satisfaction(occ, mods) * Balance.REP_MAX > mid) lo = mid else hi = mid
        }
        return Economy.of(s.copy(reputation = lo), mods)
    }

    private fun markPurchase() {
        val t = time
        if (t - lastPurchase > longestWait) {
            longestWait = t - lastPurchase
            longestWaitFrom = lastPurchase
        }
        lastPurchase = t
    }

    private fun record(label: String) {
        val t = time
        markPurchase()
        when {
            label.startsWith("gen:") && firstGenerator == null -> firstGenerator = t
            label.startsWith("lift:") && firstLiftUpgrade == null && state.lifts.values.sum() > 1 -> firstLiftUpgrade = t
        }
        if (label.startsWith("zone:")) {
            seasonZones[state.zone] = state.playSeconds
            if (seasons.isEmpty()) zoneReached[state.zone] = t
        }
        if (seasons.isEmpty()) {
            counts[label] = (counts[label] ?: 0) + 1
            if (label.startsWith("zone:") || label.startsWith("upg:") || counts[label] == 1) {
                log += "%7.1f min  %-22s  dinero %s  ingresos %s".format(
                    t / 60, label, Fmt.money(state.money), Fmt.perSecond(Economy.of(state).incomePerSecond),
                )
            }
        }
    }

    /** Informe de la primera temporada (compras y resúmenes) y tabla de temporadas. */
    fun report(): String = buildString {
        appendLine("--- Partida del bot (${Fmt.duration(time)}) ---")
        log.forEach { appendLine(it) }
        val e = Economy.of(state)
        appendLine(
            "Final: zona ${state.zone}, ${Fmt.perSecond(e.incomePerSecond)}, demanda ${Fmt.compact(e.demand)}, " +
                "capacidad ${Fmt.compact(e.capacity)}, ★ ${Fmt.oneDecimal(state.reputation)}",
        )
        appendLine(
            "Hitos: primer generador %.1f s · primera compra de remonte %.1f min · Zona media %.1f min · Cumbre %.1f min".format(
                firstGenerator ?: Double.NaN, (firstLiftUpgrade ?: Double.NaN) / 60,
                (zoneReached[2] ?: Double.NaN) / 60, (zoneReached[3] ?: Double.NaN) / 60,
            ),
        )
        appendLine("Pausa más larga sin compras: %.1f min (desde el min %.1f)".format(longestWait / 60, longestWaitFrom / 60))
        appendLine("Compras de la primera temporada: $counts")
        if (seasons.isNotEmpty()) append(seasonTable())
    }

    fun seasonTable(): String = buildString {
        appendLine("Temporada | Estación | Empieza | Zona 2 | Última zona | Cierre | Cristales | Total | Bonus | Ventajas")
        for (x in seasons) {
            appendLine(
                "%9d | %8d | %5.2f h | %4.1f min | %7.1f min | %4.1f min | %9d | %5d | %+4.0f %% | %s".format(
                    x.number, x.station, x.startedAt / 3600, (x.zoneTimes[2] ?: Double.NaN) / 60,
                    (x.lastZone ?: Double.NaN) / 60, x.length / 60, x.crystals, x.crystalsTotal,
                    GameEngine.crystalBonus(x.crystalsTotal) * 100, x.perks.joinToString(","),
                ),
            )
        }
    }

    companion object {
        private const val CHECKPOINT_SECONDS = 600.0
        /** Se cierra cuando la tasa de Cristales/h baja un 0,5 % desde su máximo. */
        private const val RATE_DROP = 0.005
        private const val MAX_SEASON_SECONDS = 8 * 3600.0
    }
}
