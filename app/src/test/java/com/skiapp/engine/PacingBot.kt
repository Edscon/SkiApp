package com.skiapp.engine

import com.skiapp.data.Balance
import com.skiapp.data.Effect
import com.skiapp.data.Stations
import kotlin.math.min
import kotlin.random.Random

/**
 * Jugador automático «codicioso» para medir el ritmo. Toca la Taquilla [tapsPerSecond] veces por
 * segundo, toca cada nube en cuanto sale y compra siempre lo que antes se amortiza (espera hasta
 * poder pagarlo + coste / ganancia), viendo solo lo que la interfaz enseñaría.
 *
 * Con `closeSeasons`, además juega varias temporadas: cierra cada una cuando sus Cristales por hora
 * dejan de subir, gasta los Cristales en la tienda (siempre la ventaja más barata que pueda pagar) y
 * estrena la estación siguiente en cuanto puede.
 *
 * Con [turbo] es el perfil «Turbo siempre activo»: en cuanto salen los anuncios ve uno cada vez que
 * cabe otra hora de Turbo, así que nunca se le acaba.
 *
 * Con [playSessions] juega unos minutos al día y entre medias cierra la app ([goOffline]). Entonces
 * conviene [wallRate]: cerrar la temporada mirando los Cristales por hora de reloj, no de juego.
 *
 * Con [buys] es el jugador que paga: al cerrar la primera temporada compra esos productos de la
 * tienda con dinero real (`data/Products`), que le llegan como le llegarían de Play ([Shop.settle]).
 */
class PacingBot(
    private val tapsPerSecond: Double = 2.0,
    private val turbo: Boolean = false,
    private val wallRate: Boolean = false,
    private val buys: List<String> = emptyList(),
) {

    var state: GameState = GameEngine.newGame()
        private set
    /** Tiempo de juego activo total, sumando todas las temporadas (s). */
    var time = 0.0
        private set
    /** Tiempo de reloj (s): el de juego más las ausencias de [goOffline]. */
    var wall = 0.0
        private set
    /** Cuándo se estrenó cada estación, en tiempo de reloj (s). */
    val stationOpenedAtWall = HashMap<Int, Double>()
    /** Sesiones jugadas con [playSessions]. */
    var sessions = 0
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
    /** Cuándo se estrenó cada estación (tiempo total, s). */
    val stationOpenedAt = HashMap<Int, Double>()
    /** Cuándo quedó comprada toda la tienda de ventajas (tiempo total, s). */
    var shopCompleteAt: Double? = null
        private set
    /** Cuándo se consiguió cada logro (tiempo total, s), por orden de llegada. */
    val achievementAt = LinkedHashMap<String, Double>()
    /** Nevadas desatadas (nubes tocadas). */
    var snowfalls = 0
        private set
    /** Anuncios de Turbo vistos (solo con [turbo]). */
    var turboAds = 0
        private set
    /** Una foto de la partida por minuto de juego: (tiempo total en s, estado). */
    val snapshots = ArrayList<Pair<Double, GameState>>()
    private var nextSnapshot = SNAPSHOT_SECONDS
    /** Las nubes salen al azar, pero con semilla fija: cada ejecución del test es igual. */
    private val random = Random(SEED)

    /** La tienda, todos los logros y la última estación jugada hasta su última zona: el juego, completo. */
    val finished: Boolean
        get() = shopCompleteAt != null && achievementAt.size == Balance.achievements.size &&
            seasons.any { it.station == Stations.all.last().id && it.lastZone != null }

    /** Resumen de una temporada cerrada. Los tiempos de zona son de la temporada (s). */
    class Season(
        val number: Int,
        val station: Int,
        val startedAt: Double,
        val zoneTimes: Map<Int, Double>,
        val length: Double,
        val crystals: Long,
        val crystalsTotal: Long,
        /** Bonus de ingresos con el que empieza la temporada siguiente (Cristales y logros). */
        val bonus: Double,
        val perks: List<String>,
    ) {
        val lastZone: Double? get() = zoneTimes[Stations.get(station).lastZone]
    }

    private var lastPurchase = 0.0
    private val log = ArrayList<String>()
    private val counts = LinkedHashMap<String, Int>()
    private var seasonZones = HashMap<Int, Double>()
    private var seasonStart = 0.0
    private var seasonWallStart = 0.0
    private var bestRate = 0.0

    /** Una compra posible. [capacity]: esq/min que añade (solo remontes y pistas, para emparejarlos). */
    private class Option(val label: String, val cost: Double, val capacity: Double = 0.0, val apply: (GameState) -> GameState?)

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
        while (time < maxSeconds && !(stopAtLastZone && Stations.first.lastZone in zoneReached) && !stopWhen(this)) {
            if (time >= nextCheckpoint && seasons.isEmpty()) {
                nextCheckpoint += CHECKPOINT_SECONDS
                val e = Economy.of(state)
                log += "%7.1f min  ··· zona %d, %s, demanda %s, capacidad %s (remontes %s, pistas %s), gasto %s/esq, ★ %s%s".format(
                    time / 60, state.zone, Fmt.perSecond(e.incomePerSecond), Fmt.compact(e.demand), Fmt.compact(e.capacity),
                    Fmt.compact(e.liftCapacity), Fmt.compact(e.slopeCapacity), Fmt.money(e.serviceSpend),
                    Fmt.oneDecimal(state.reputation), snowNote(),
                )
            }
            state = GameEngine.tick(state, dt, random)
            time += dt
            wall += dt
            if (time >= nextSnapshot) {
                snapshots += time to state
                nextSnapshot += SNAPSHOT_SECONDS
            }
            if (turbo && GameEngine.canGrantTurbo(state)) {
                state = GameEngine.grantTurbo(state) ?: state
                turboAds++
            }
            if (state.weather.cloud) {
                state = GameEngine.catchCloud(state, random) ?: state
                snowfalls++
            }
            val got = state.progress.achievements
            if (got.size != achievementAt.size) for (id in got) if (id !in achievementAt) achievementAt[id] = time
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
     * Cierra la temporada cuando sus Cristales por hora dejan de subir, o en cuanto pueda estrenar la
     * estación siguiente. La tasa usa la fórmula sin redondear, para que los saltos de un Cristal no
     * la confundan.
     */
    private fun maybeCloseSeason() {
        if (!GameEngine.canCloseSeason(state)) return
        val moveOn = GameEngine.nextStation(state) != null
        if (!moveOn) {
            val elapsed = if (wallRate) wall - seasonWallStart else state.playSeconds
            val rate = GameEngine.crystalsFor(state.station, state.totalEarned) / elapsed.coerceAtLeast(1.0)
            if (rate > bestRate) bestRate = rate
            if (rate >= bestRate * (1.0 - RATE_DROP) && state.playSeconds < MAX_SEASON_SECONDS) return
        }
        val gained = GameEngine.seasonCrystals(state)
        val number = state.progress.seasons + 1
        val station = state.progress.station
        val length = state.playSeconds
        state = GameEngine.closeSeason(state, 0L, moveOn) ?: return
        if (moveOn) {
            stationOpenedAt[state.progress.station] = time
            stationOpenedAtWall[state.progress.station] = wall
        }
        if (number == 1 && buys.isNotEmpty()) {
            val paid = buys.mapIndexed { i, id -> StorePurchase("bot-$i", listOf(id), PurchaseState.PURCHASED) }
            state = Shop.settle(state, paid).state
        }
        val perks = ArrayList<String>()
        while (true) {
            val p = Balance.perks.filter { !state.progress.hasPerk(it.id) && it.cost <= state.progress.crystals }
                .minByOrNull { it.cost } ?: break
            state = GameEngine.buyPerk(state, p.id) ?: break
            perks += p.id
        }
        if (shopCompleteAt == null && Balance.perks.all { state.progress.hasPerk(it.id) }) shopCompleteAt = time
        // Los logros de cerrar la temporada y de comprar ventajas cuentan ya para el bonus nuevo.
        val eco = Economy.of(state)
        state = Achievements.update(Unlocks.update(state, eco), eco)
        val progress = state.progress
        seasons += Season(number, station, seasonStart, seasonZones, length, gained, progress.crystalsEarned, progress.incomeBonus, perks)
        seasonZones = HashMap()
        seasonStart = time
        seasonWallStart = wall
        bestRate = 0.0
        markPurchase()
    }

    /**
     * Juega por sesiones: cada día, [minutes] min a cada hora de [starts] (0–24), con la app cerrada
     * entre una y otra. Empieza el primer día a la primera hora y para al tenerlo todo o a los
     * [maxDays] días. El reloj ([wall]) cuenta desde que empieza la primera sesión.
     */
    fun playSessions(starts: List<Double>, minutes: Double, maxDays: Int) {
        var clock = starts.first() * 3600.0
        for (day in 0 until maxDays) {
            for (hour in starts) {
                val start = day * 86_400.0 + hour * 3600.0
                if (start > clock) goOffline(start - clock)
                clock = start
                val played = time
                sessions++
                run(maxSeconds = time + minutes * 60.0, dt = 0.2, stopAtLastZone = false, closeSeasons = true) { it.finished }
                clock += time - played
                if (finished) return
            }
        }
    }

    /**
     * La app cerrada [seconds] s de reloj: antes de irse compra la mejora de horas offline si ya
     * puede, y al volver cobra el progreso offline como la app (al ritmo del cierre y con tope).
     */
    fun goOffline(seconds: Double) {
        for (u in state.station.upgrades) {
            if (u.effect is Effect.OfflineHours && !state.hasUpgrade(u.id) && GameEngine.upgradeVisible(state, u) &&
                state.money >= GameEngine.upgradeCost(state, u)
            ) {
                state = GameEngine.buyUpgrade(state, u.id) ?: state
            }
        }
        val leftAt = OFFLINE_EPOCH_MS + (wall * 1000.0).toLong()
        state = GameEngine.applyOffline(state.copy(lastSeenEpochMs = leftAt), leftAt + (seconds * 1000.0).toLong()).state
        wall += seconds
        val eco = Economy.of(state)
        state = Achievements.update(Unlocks.update(state, eco), eco)
        // La espera más larga sin comprar se mide jugando, no con la app cerrada.
        lastPurchase = time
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
        val st = s.station
        val out = ArrayList<Option>()
        for (g in st.generators) {
            if (!s.isRevealed(Unlocks.generatorKey(g.id))) continue
            out += Option("gen:${g.id}", GameEngine.quoteGenerator(s, g.id, BuyMode.ONE).cost) {
                GameEngine.buyGenerator(it, g.id, BuyMode.ONE)
            }
        }
        if (s.isRevealed(Unlocks.TAB_SERVICES)) {
            for (sv in st.services) {
                if (!s.isRevealed(Unlocks.serviceKey(sv.id)) || !GameEngine.serviceAvailable(s, sv.id)) continue
                out += Option("svc:${sv.id}", GameEngine.quoteService(s, sv.id, BuyMode.ONE).cost) {
                    GameEngine.buyService(it, sv.id, BuyMode.ONE)
                }
            }
        }
        val mods = Modifiers.of(s)
        val lifts = ArrayList<Option>()
        if (s.isRevealed(Unlocks.TAB_LIFTS)) {
            for (l in st.map.lifts) {
                if (GameEngine.liftAvailability(s, l.id) != Availability.OK) continue
                val level = s.liftLevel(l.id)
                val more = Lifts.capacity(st, l, level + 1, mods) - Lifts.capacity(st, l, level, mods)
                lifts += Option("lift:${l.id}", GameEngine.quoteLift(s, l.id).cost, more) { GameEngine.buyLift(it, l.id) }
            }
        }
        val slopes = ArrayList<Option>()
        if (s.isRevealed(Unlocks.TAB_SLOPES)) {
            for (sl in st.map.slopes) {
                if (GameEngine.slopeAvailability(s, sl.id) != Availability.OK) continue
                val level = s.slopeLevel(sl.id)
                val more = Slopes.capacity(st, sl, level + 1, mods) - Slopes.capacity(st, sl, level, mods)
                slopes += Option("slope:${sl.id}", GameEngine.quoteSlope(s, sl.id, BuyMode.ONE).cost, more) {
                    GameEngine.buySlope(it, sl.id, BuyMode.ONE)
                }
            }
        }
        // Remontes y pistas se complementan (capacidad = mínimo de los dos): a veces solo sirve subir ambos.
        // En mapas grandes se emparejan solo los que más capacidad dan por euro, para no eternizar al bot.
        val big = lifts.size * slopes.size > MAX_PAIRS
        val pairLifts = if (big) lifts.sortedByDescending { it.capacity / it.cost }.take(PAIR_LIFTS) else lifts
        val pairSlopes = if (big) slopes.sortedByDescending { it.capacity / it.cost }.take(PAIR_SLOPES) else slopes
        val capacity = ArrayList<Option>(lifts.size + slopes.size + pairLifts.size * pairSlopes.size)
        capacity += lifts
        capacity += slopes
        for (l in pairLifts) for (sl in pairSlopes) {
            capacity += Option("${l.label}+${sl.label}", l.cost + sl.cost) { x -> l.apply(x)?.let { sl.apply(it) } }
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
            for (u in st.upgrades) {
                if (!GameEngine.upgradeVisible(s, u)) continue
                out += Option("upg:${u.id}", GameEngine.upgradeCost(s, u)) { GameEngine.buyUpgrade(it, u.id) }
            }
        }
        growOption(s)?.let { out += it }
        // El cartel de la zona siguiente está siempre en el mapa.
        GameEngine.nextZone(s)?.let { z ->
            out += Option("zone:${z.zone}", z.unlockCost) { GameEngine.unlockZone(it) }
        }
        return out
    }

    /**
     * Crecer en equilibrio. Cuando remontes, pistas y afluencia van a la par, ninguna compra suelta
     * sirve de nada: un jugador sube lo que limita en cada momento (lo que dice el aviso de cuello de
     * botella) hasta crecer un poco. Esta opción es eso, como un único paquete: un 25 % más de
     * esquiadores atendidos.
     */
    private fun growOption(s: GameState): Option? {
        val start = Economy.of(s.copy(reputation = Balance.REP_MAX))
        val target = min(start.capacity, start.demand) * GROW
        if (target <= 0.0) return null
        val steps = ArrayList<(GameState) -> GameState?>()
        var x = s
        var cost = 0.0
        repeat(GROW_MAX_STEPS) {
            val e = Economy.of(x.copy(reputation = Balance.REP_MAX))
            if (min(e.capacity, e.demand) >= target) {
                val plan = steps.toList()
                return Option("grow", cost) { y -> plan.fold<(GameState) -> GameState?, GameState?>(y) { acc, f -> acc?.let(f) } }
            }
            val step = when {
                e.demand <= e.capacity -> cheapestDemand(x, e.modifiers)
                e.liftCapacity <= e.slopeCapacity -> cheapestLift(x, e.modifiers)
                else -> cheapestSlope(x, e.modifiers)
            } ?: return null
            x = step.second(x.copy(money = step.first)) ?: return null
            cost += step.first
            steps += step.second
        }
        return null
    }

    /** La compra de afluencia que más esquiadores trae por euro: (coste, compra). */
    private fun cheapestDemand(s: GameState, mods: Modifiers): Pair<Double, (GameState) -> GameState?>? =
        s.station.generators.filter { s.isRevealed(Unlocks.generatorKey(it.id)) }.map { g ->
            val n = s.generatorCount(g.id)
            val cost = GameEngine.quoteGenerator(s, g.id, BuyMode.ONE).cost
            Triple(g.id, cost, (Generators.rate(g, n + 1, mods) - Generators.rate(g, n, mods)) / cost)
        }.maxByOrNull { it.third }?.let { (id, cost) -> cost to { y: GameState -> GameEngine.buyGenerator(y, id, BuyMode.ONE) } }

    /** El remonte que más capacidad da por euro. */
    private fun cheapestLift(s: GameState, mods: Modifiers): Pair<Double, (GameState) -> GameState?>? {
        if (!s.isRevealed(Unlocks.TAB_LIFTS)) return null
        val st = s.station
        return st.map.lifts.filter { GameEngine.liftAvailability(s, it.id) == Availability.OK }.map { l ->
            val level = s.liftLevel(l.id)
            val cost = GameEngine.quoteLift(s, l.id).cost
            Triple(l.id, cost, (Lifts.capacity(st, l, level + 1, mods) - Lifts.capacity(st, l, level, mods)) / cost)
        }.maxByOrNull { it.third }?.let { (id, cost) -> cost to { y: GameState -> GameEngine.buyLift(y, id) } }
    }

    /** La pista que más capacidad da por euro. */
    private fun cheapestSlope(s: GameState, mods: Modifiers): Pair<Double, (GameState) -> GameState?>? {
        if (!s.isRevealed(Unlocks.TAB_SLOPES)) return null
        val st = s.station
        return st.map.slopes.filter { GameEngine.slopeAvailability(s, it.id) == Availability.OK }.map { sl ->
            val level = s.slopeLevel(sl.id)
            val cost = GameEngine.quoteSlope(s, sl.id, BuyMode.ONE).cost
            Triple(sl.id, cost, (Slopes.capacity(st, sl, level + 1, mods) - Slopes.capacity(st, sl, level, mods)) / cost)
        }.maxByOrNull { it.third }?.let { (id, cost) -> cost to { y: GameState -> GameEngine.buySlope(y, id, BuyMode.ONE) } }
    }

    private class FillPlan(val ids: List<String>, val cumCost: DoubleArray, val cumDemand: DoubleArray)

    /** Generadores a comprar, uno a uno, eligiendo siempre el que más afluencia da por euro. */
    private fun fillPlan(s: GameState, maxUnits: Int = 150): FillPlan {
        val mods = Modifiers.of(s)
        val gens = s.station.generators.filter { s.isRevealed(Unlocks.generatorKey(it.id)) }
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

    /** En el registro, los ingresos de mientras nieva llevan la marca: son ×3. */
    private fun snowNote() = if (state.weather.snowing) "  (nevada)" else ""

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
                log += "%7.1f min  %-22s  dinero %s  ingresos %s%s".format(
                    t / 60, label, Fmt.money(state.money), Fmt.perSecond(Economy.of(state).incomePerSecond), snowNote(),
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
        appendLine("Nevadas: $snowfalls")
        appendLine("Compras de la primera temporada: $counts")
        if (seasons.isNotEmpty()) append(seasonTable())
    }

    /** Cuándo llegó cada logro, en el orden de la lista. */
    fun achievementTable(): String = buildString {
        appendLine("Logro             | Llega a las")
        for (def in Balance.achievements) {
            val t = achievementAt[def.id]
            appendLine("%-17s | %s".format(def.id, if (t == null) "—" else "%d h %02d min".format((t / 3600).toInt(), ((t % 3600) / 60).toInt())))
        }
    }

    fun seasonTable(): String = buildString {
        appendLine("Temporada | Estación | Empieza | Zona 2 | Zona 3 | Zona 4 | Cierre | Cristales | Total | Bonus | Ventajas")
        fun minutes(t: Double?) = if (t == null) "        —" else "%5.1f min".format(t / 60)
        for (x in seasons) {
            appendLine(
                "%9d | %8d | %5.2f h | %s | %s | %s | %5.1f min | %9d | %5d | %+5.0f %% | %s".format(
                    x.number, x.station, x.startedAt / 3600,
                    minutes(x.zoneTimes[2]), minutes(x.zoneTimes[3]), minutes(x.zoneTimes[4]),
                    x.length / 60, x.crystals, x.crystalsTotal,
                    x.bonus * 100, x.perks.joinToString(","),
                ),
            )
        }
        for ((station, t) in stationOpenedAt.toSortedMap()) appendLine("Estación $station estrenada a las %.2f h".format(t / 3600))
        shopCompleteAt?.let { appendLine("Tienda completa a las %.2f h".format(it / 3600)) }
    }

    companion object {
        private const val SEED = 2026
        /** Un momento cualquiera del reloj real, para el progreso offline. */
        private const val OFFLINE_EPOCH_MS = 1_800_000_000_000L
        private const val CHECKPOINT_SECONDS = 600.0
        private const val SNAPSHOT_SECONDS = 60.0
        /** Se cierra cuando la tasa de Cristales/h baja un 0,5 % desde su máximo. */
        private const val RATE_DROP = 0.005
        private const val MAX_SEASON_SECONDS = 8 * 3600.0
        /** Con más parejas remonte + pista que esto, solo se emparejan los más baratos. */
        private const val MAX_PAIRS = 80
        private const val PAIR_LIFTS = 4
        private const val PAIR_SLOPES = 6
        /** «Crecer en equilibrio»: cuánto (25 %) y en cuántas compras como mucho. */
        private const val GROW = 1.25
        private const val GROW_MAX_STEPS = 80
    }
}
