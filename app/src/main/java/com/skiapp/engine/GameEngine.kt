package com.skiapp.engine

import com.skiapp.data.Balance
import com.skiapp.data.PerkDef
import com.skiapp.data.PerkEffect
import com.skiapp.data.Req
import com.skiapp.data.StationDef
import com.skiapp.data.Stations
import com.skiapp.data.UpgradeDef
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

/** Precio de una compra: cuántas unidades/niveles y cuánto cuestan en total. */
data class Quote(val quantity: Int, val cost: Double, val affordable: Boolean)

/** Por qué no se puede construir/abrir algo todavía. */
enum class Availability { OK, ZONE_LOCKED, NEEDS_LIFT }

data class TapResult(val state: GameState, val value: Double)

data class OfflineResult(
    val state: GameState,
    /** Segundos realmente ausente. */
    val elapsedSeconds: Double,
    /** Segundos que se han contado (con el tope aplicado). */
    val countedSeconds: Double,
    val earned: Double,
    val skiers: Double,
    val capped: Boolean,
    /** Tope aplicado, en segundos. */
    val capSeconds: Double = 0.0,
) {
    /** Resumen para el aviso «Mientras no estabas…», o null si la ausencia no merece aviso. */
    fun report(): OfflineReport? =
        if (elapsedSeconds >= Balance.OFFLINE_REPORT_MIN_SECONDS && earned > 0.0) {
            OfflineReport(elapsedSeconds, earned, skiers, capped, capSeconds)
        } else null
}

/** Lo ganado fuera, para enseñarlo al volver. Dos ausencias seguidas sin cerrar el aviso se suman. */
data class OfflineReport(
    val elapsedSeconds: Double,
    val earned: Double,
    val skiers: Double,
    val capped: Boolean,
    val capSeconds: Double,
    /** Ya se ha doblado con un anuncio (solo se puede una vez). */
    val doubled: Boolean = false,
) {
    operator fun plus(o: OfflineReport) = OfflineReport(
        elapsedSeconds + o.elapsedSeconds, earned + o.earned, skiers + o.skiers,
        capped || o.capped, maxOf(capSeconds, o.capSeconds), doubled || o.doubled,
    )
}

/**
 * Motor del juego en Kotlin puro: sin dependencias de Android. Todas las funciones son puras:
 * reciben un estado y devuelven otro (o null si la acción no es posible).
 */
object GameEngine {

    fun newGame(nowMs: Long = 0L): GameState = GameState(lastSeenEpochMs = nowMs, introSeen = false, summitTipSeen = false)

    /**
     * Borra la partida entera (Cristales y ventajas incluidos) conservando los ajustes y lo comprado
     * con dinero real. Los Cristales comprados vuelven todos, también los gastados, porque las
     * ventajas que pagaron se pierden.
     */
    fun reset(s: GameState, nowMs: Long): GameState {
        val fresh = newGame(nowMs).withSettingsOf(s)
        return fresh.copy(progress = fresh.progress.copy(crystals = s.purchases.crystalsBought))
    }

    /**
     * Los ajustes (sonido, vibración, avisos y dinero infinito) y lo comprado con dinero real
     * sobreviven a todo: al cierre de temporada y al reinicio. Con el dinero infinito encendido, al
     * apagarlo vuelve el dinero de la partida nueva.
     */
    private fun GameState.withSettingsOf(old: GameState): GameState = refill(
        copy(
            music = old.music, effects = old.effects,
            vibration = old.vibration, notifyFull = old.notifyFull, notifyAsked = old.notifyAsked,
            infiniteMoney = old.infiniteMoney, moneyBeforeInfinite = if (old.infiniteMoney) money else 0.0,
            purchases = old.purchases,
        ),
    )

    // ------------------------------------------------------------------ Dinero infinito

    /**
     * Enciende o apaga el dinero infinito (Ajustes, para probar el juego). Al encenderlo se apunta el
     * dinero de ahora, y al apagarlo vuelve ese dinero; lo comprado mientras tanto se queda.
     */
    fun setInfiniteMoney(s: GameState, on: Boolean): GameState = when {
        on == s.infiniteMoney -> s
        on -> refill(s.copy(infiniteMoney = true, moneyBeforeInfinite = s.money))
        else -> s.copy(infiniteMoney = false, money = s.moneyBeforeInfinite, moneyBeforeInfinite = 0.0)
    }

    /** Con el dinero infinito encendido, vuelve a llenar la cartera hasta [Balance.INFINITE_MONEY]. */
    fun refill(s: GameState): GameState =
        if (s.infiniteMoney && s.money < Balance.INFINITE_MONEY) s.copy(money = Balance.INFINITE_MONEY) else s

    // ------------------------------------------------------------------ Tiempo

    /**
     * Avanza la simulación [dt] segundos: dinero, reputación, la nube y la nevada, el Turbo, lo que
     * se desvela y los logros. [random] decide cuándo sale la próxima nube.
     */
    fun tick(s: GameState, dt: Double, random: Random = Random.Default): GameState {
        val eco = Economy.of(s)
        val earned = eco.incomePerSecond * dt
        val k = 1.0 - exp(-dt / Balance.REP_TAU_SECONDS)
        val target = eco.satisfaction * Balance.REP_MAX
        val next = s.copy(
            money = s.money + earned,
            totalEarned = s.totalEarned + earned,
            totalSkiers = s.totalSkiers + eco.served / 60.0 * dt,
            playSeconds = s.playSeconds + dt,
            reputation = (s.reputation + (target - s.reputation) * k).coerceIn(0.0, Balance.REP_MAX),
            weather = weather(s, dt, random),
            progress = if (s.progress.turbo) s.progress.copy(turboSeconds = max(0.0, s.progress.turboSeconds - dt)) else s.progress,
        )
        // Si la nevada o el Turbo acaban de terminar, sus multiplicadores ya no valen.
        val same = next.weather.snowing == s.weather.snowing && next.progress.turbo == s.progress.turbo
        val mods = if (same) eco.modifiers else Modifiers.of(next)
        val nextEco = Economy.of(next, mods)
        return Achievements.update(Unlocks.update(next, nextEco), nextEco)
    }

    // ------------------------------------------------------------------ Nevadas

    /** La nube cruza el cielo; si nadie la toca, se va y la siguiente sale 8–15 min después. */
    private fun weather(s: GameState, dt: Double, random: Random): Weather {
        val w = s.weather
        val snow = max(0.0, w.snowLeft - dt)
        return when {
            w.cloud && w.cloudLeft > dt -> w.copy(cloudLeft = w.cloudLeft - dt, snowLeft = snow)
            w.cloud -> Weather(nextCloudIn = nextCloudDelay(s, random), snowLeft = snow)
            w.nextCloudIn > dt -> w.copy(nextCloudIn = w.nextCloudIn - dt, snowLeft = snow)
            else -> Weather(nextCloudIn = 0.0, cloudLeft = Balance.CLOUD_SECONDS, snowLeft = snow)
        }
    }

    /** Segundos de juego hasta la próxima nube: 8–15 min al azar (la mitad con «Meteorólogo»). */
    fun nextCloudDelay(s: GameState, random: Random = Random.Default): Double {
        val delay = Balance.CLOUD_MIN_SECONDS + random.nextDouble() * (Balance.CLOUD_MAX_SECONDS - Balance.CLOUD_MIN_SECONDS)
        return delay / Modifiers.of(s).cloudFrequency
    }

    /** Toque en la nube: empieza una nevada de 1 min con ×3 ingresos. Sin nube, no hace nada. */
    fun catchCloud(s: GameState, random: Random = Random.Default): GameState? {
        if (!s.weather.cloud) return null
        return s.copy(weather = Weather(nextCloudIn = nextCloudDelay(s, random), snowLeft = Balance.SNOW_SECONDS))
    }

    /**
     * Cuándo se llenará el tope offline si la app se cierra en [nowMs], para el aviso «Tu estación está
     * a tope». Null si no hay que avisar: aviso apagado o nada que ganar todavía.
     */
    fun offlineFullAt(s: GameState, nowMs: Long): Long? {
        if (!s.notifyFull) return null
        val eco = Economy.of(s)
        if (eco.incomePerSecond <= 0.0) return null
        return nowMs + (eco.offlineCapHours * 3_600_000.0).toLong()
    }

    /**
     * Progreso mientras la app estaba cerrada: se gana al ritmo del momento del cierre,
     * con tope de horas. Los tiempos negativos (cambios de hora) se ignoran. La nevada no cuenta
     * (solo nieva jugando) y la nube y la nevada siguen donde estaban al volver. El Turbo sí corre:
     * la ausencia se cobra ×2 hasta que se acaba y al ritmo normal desde ahí.
     */
    fun applyOffline(s: GameState, nowMs: Long): OfflineResult {
        val last = s.lastSeenEpochMs
        val elapsed = if (last <= 0L) 0.0 else (nowMs - last) / 1000.0
        if (elapsed <= 0.0) {
            return OfflineResult(s.copy(lastSeenEpochMs = nowMs), 0.0, 0.0, 0.0, 0.0, capped = false)
        }
        val calm = if (s.weather.snowing) s.copy(weather = s.weather.copy(snowLeft = 0.0)) else s
        val eco = Economy.of(calm)
        val cap = eco.offlineCapHours * 3600.0
        val counted = min(elapsed, cap)
        val p = s.progress
        val turbo = min(p.turboSeconds, counted)
        val plain = if (turbo > 0.0) Economy.of(calm.copy(progress = p.copy(turboSeconds = 0.0))) else eco
        val earned = eco.incomePerSecond * turbo + plain.incomePerSecond * (counted - turbo)
        val skiers = eco.served / 60.0 * counted
        val next = s.copy(
            money = s.money + earned,
            totalEarned = s.totalEarned + earned,
            totalSkiers = s.totalSkiers + skiers,
            lastSeenEpochMs = nowMs,
            progress = if (p.turbo) p.copy(turboSeconds = max(0.0, p.turboSeconds - elapsed)) else p,
        )
        return OfflineResult(next, elapsed, counted, earned, skiers, capped = elapsed > cap, capSeconds = cap)
    }

    // ------------------------------------------------------------------ Premios de anuncio

    /** Se puede pedir otra hora de Turbo: los anuncios ya están y cabe entera bajo el tope de 4 h. */
    fun canGrantTurbo(s: GameState): Boolean =
        s.isRevealed(Unlocks.ADS) && s.progress.turboSeconds + Balance.TURBO_SECONDS <= Balance.TURBO_MAX_SECONDS + 1e-6

    /** Premio del anuncio del Turbo: +1 h de ingresos ×2 (null si no cabe). */
    fun grantTurbo(s: GameState): GameState? {
        if (!canGrantTurbo(s)) return null
        val p = s.progress
        return s.copy(progress = p.copy(turboSeconds = min(p.turboSeconds + Balance.TURBO_SECONDS, Balance.TURBO_MAX_SECONDS)))
    }

    /** Premio de «Doblar» en «Mientras no estabas…»: otra vez lo ganado fuera. */
    fun doubleOffline(s: GameState, earned: Double): GameState? {
        if (!(earned > 0.0)) return null
        return s.copy(money = s.money + earned, totalEarned = s.totalEarned + earned)
    }

    // ------------------------------------------------------------------ Taquilla

    /** Un toque en la Taquilla: vende un forfait. */
    fun tap(s: GameState): TapResult {
        val value = Economy.of(s).clickValue
        return TapResult(
            s.copy(money = s.money + value, totalEarned = s.totalEarned + value, taps = s.taps + 1),
            value,
        )
    }

    // ------------------------------------------------------------------ Presupuestos

    fun quoteGenerator(s: GameState, id: String, mode: BuyMode): Quote {
        val def = s.station.generator(id)
        return geometricQuote(def.baseCost, Balance.GENERATOR_GROWTH, s.generatorCount(id), s.money, mode)
    }

    fun quoteService(s: GameState, id: String, mode: BuyMode): Quote {
        val def = s.station.service(id)
        return geometricQuote(def.baseCost, Balance.SERVICE_GROWTH, s.serviceCount(id), s.money, mode)
    }

    /** Los remontes suben de nivel de uno en uno: cada nivel es un tipo nuevo. */
    fun quoteLift(s: GameState, id: String): Quote {
        val st = s.station
        val cost = Lifts.nextCost(st, st.map.lift(id), s.liftLevel(id))
        return Quote(1, cost, s.money >= cost)
    }

    fun quoteSlope(s: GameState, id: String, mode: BuyMode): Quote {
        val st = s.station
        val slot = st.map.slope(id)
        val level = s.slopeLevel(id)
        if (mode == BuyMode.ONE) {
            val c = Slopes.nextCost(st, slot, level)
            return Quote(1, c, s.money >= c)
        }
        val limit = if (mode == BuyMode.TEN) 10 else 500
        var qty = 0
        var total = 0.0
        while (qty < limit) {
            val c = Slopes.nextCost(st, slot, level + qty)
            if (mode == BuyMode.MAX && total + c > s.money) break
            total += c
            qty++
        }
        if (qty == 0) {
            val c = Slopes.nextCost(st, slot, level)
            return Quote(1, c, false)
        }
        return Quote(qty, total, s.money >= total)
    }

    private fun geometricQuote(base: Double, growth: Double, owned: Int, money: Double, mode: BuyMode): Quote {
        val qty = when (mode) {
            BuyMode.ONE -> 1
            BuyMode.TEN -> 10
            BuyMode.MAX -> Costs.maxAffordable(base, growth, owned, money).coerceAtLeast(1)
        }
        val cost = Costs.bulk(base, growth, owned, qty)
        return Quote(qty, cost, money >= cost)
    }

    // ------------------------------------------------------------------ Disponibilidad

    fun liftAvailability(s: GameState, id: String): Availability {
        val slot = s.station.map.lift(id)
        if (slot.zone > s.zone) return Availability.ZONE_LOCKED
        val req = slot.requiresLift
        if (req != null && s.liftLevel(req) <= 0) return Availability.NEEDS_LIFT
        return Availability.OK
    }

    fun slopeAvailability(s: GameState, id: String): Availability {
        val map = s.station.map
        val slot = map.slope(id)
        if (slot.zone > s.zone) return Availability.ZONE_LOCKED
        val lift = map.liftReaching(slot.fromNode)
        if (lift != null && s.liftLevel(lift.id) <= 0) return Availability.NEEDS_LIFT
        return Availability.OK
    }

    fun serviceAvailable(s: GameState, id: String): Boolean =
        s.station.hasService(id) && s.station.service(id).zone <= s.zone

    fun upgradeVisible(s: GameState, u: UpgradeDef): Boolean =
        u.id !in s.upgrades && u.reqs.all { isMet(s, it) }

    fun isMet(s: GameState, r: Req): Boolean = when (r) {
        // Con el dinero infinito, lo que pide dinero ganado ya se cumple.
        is Req.Earned -> s.infiniteMoney || s.totalEarned >= r.amount
        is Req.Generator -> s.generatorCount(r.id) >= r.count
        is Req.Service -> s.serviceCount(r.id) >= r.count
        is Req.Zone -> s.zone >= r.zone
        is Req.SlopesOpen -> s.slopes.values.count { it > 0 } >= r.count
        is Req.LiftLevels -> s.lifts.values.sum() >= r.total
        is Req.Taps -> s.taps >= r.count
    }

    fun nextZone(s: GameState) = s.station.zones.firstOrNull { it.zone == s.zone + 1 }

    // ------------------------------------------------------------------ Compras

    fun buyGenerator(s: GameState, id: String, mode: BuyMode): GameState? {
        if (!s.station.hasGenerator(id)) return null
        val q = quoteGenerator(s, id, mode)
        if (!q.affordable) return null
        return s.copy(money = s.money - q.cost, generators = s.generators + (id to s.generatorCount(id) + q.quantity))
    }

    fun buyService(s: GameState, id: String, mode: BuyMode): GameState? {
        if (!serviceAvailable(s, id)) return null
        val q = quoteService(s, id, mode)
        if (!q.affordable) return null
        return s.copy(money = s.money - q.cost, services = s.services + (id to s.serviceCount(id) + q.quantity))
    }

    /** Construye el remonte (y abre su pista principal) o lo sube un tipo. */
    fun buyLift(s: GameState, id: String): GameState? {
        if (!s.station.map.hasLift(id) || liftAvailability(s, id) != Availability.OK) return null
        val q = quoteLift(s, id)
        if (!q.affordable) return null
        val slot = s.station.map.lift(id)
        val level = s.liftLevel(id)
        var slopes = s.slopes
        if (level == 0 && s.slopeLevel(slot.mainSlope) == 0) slopes = slopes + (slot.mainSlope to 1)
        return s.copy(money = s.money - q.cost, lifts = s.lifts + (id to level + 1), slopes = slopes)
    }

    /** Abre la pista o la sube de nivel. */
    fun buySlope(s: GameState, id: String, mode: BuyMode): GameState? {
        if (!s.station.map.hasSlope(id) || slopeAvailability(s, id) != Availability.OK) return null
        val q = quoteSlope(s, id, mode)
        if (!q.affordable) return null
        return s.copy(money = s.money - q.cost, slopes = s.slopes + (id to s.slopeLevel(id) + q.quantity))
    }

    /** Precio de una mejora única (la ventaja «Ofertas» lo rebaja). */
    fun upgradeCost(s: GameState, u: UpgradeDef): Double = u.cost * Modifiers.of(s).upgradeCostMult

    fun buyUpgrade(s: GameState, id: String): GameState? {
        val u = s.station.upgrade(id) ?: return null
        val cost = upgradeCost(s, u)
        if (!upgradeVisible(s, u) || s.money < cost) return null
        return s.copy(money = s.money - cost, upgrades = s.upgrades + id)
    }

    /** Abre la zona siguiente y apunta el récord si se ha llegado antes que nunca. */
    fun unlockZone(s: GameState): GameState? {
        val z = nextZone(s) ?: return null
        if (s.money < z.unlockCost) return null
        val p = s.progress
        val key = Progress.recordKey(p.station, z.zone)
        val best = p.records[key]
        val records = if (best == null || s.playSeconds < best) p.records + (key to s.playSeconds) else p.records
        return s.copy(
            money = s.money - z.unlockCost,
            zone = z.zone,
            revealed = s.revealed + Unlocks.zoneKey(z.zone),
            progress = p.copy(records = records),
        )
    }

    // ------------------------------------------------------------------ Temporadas y Cristales

    /** Cristales (sin redondear) que da haber ganado [earned] en una temporada en la estación [st]. */
    fun crystalsFor(st: StationDef, earned: Double): Double =
        if (earned <= 0.0) 0.0 else Balance.CRYSTAL_K * (earned / st.crystalBase).pow(Balance.CRYSTAL_P)

    /** Cristales que daría cerrar la temporada ahora mismo ([adBonus]: viendo un anuncio, +25 %). */
    fun seasonCrystals(s: GameState, adBonus: Boolean = false): Long {
        val ad = if (adBonus) Balance.AD_CRYSTAL_MULT else 1.0
        return floor(crystalsFor(s.station, s.totalEarned) * Modifiers.of(s).crystalMult * ad).toLong()
    }

    /** «Cerrar temporada» aparece al abrir la última zona de la estación. */
    fun canCloseSeason(s: GameState): Boolean = s.zone >= s.station.lastZone

    /**
     * El mensaje de inicio («tu objetivo es llegar a la Gran Estación») sale en cada partida nueva,
     * también tras reiniciar, hasta que se cierra. Nunca en una partida ya empezada.
     */
    fun showsIntro(s: GameState): Boolean = !s.introSeen

    /**
     * El mensaje de la Cumbre sale la primera vez que se puede cerrar la temporada, una sola vez por
     * partida, y no si ya se ha cerrado alguna.
     */
    fun showsSummitTip(s: GameState): Boolean = !s.summitTipSeen && s.progress.seasons == 0 && canCloseSeason(s)

    /** La estación que se podría estrenar al cerrar esta temporada (null si aún no o si no hay más). */
    fun nextStation(s: GameState): StationDef? {
        val next = Stations.next(s.progress.station) ?: return null
        if (!canCloseSeason(s)) return null
        return if (s.progress.crystalsEarned + seasonCrystals(s) >= next.unlockCrystals) next else null
    }

    /**
     * Cierra la temporada: cobra sus Cristales y empieza otra desde cero (dinero, generadores,
     * remontes, pistas, servicios, mejoras y zonas). Se conservan los Cristales, las ventajas,
     * los récords, las estadísticas, lo desvelado, el Turbo, lo comprado y los ajustes. Con [moveOn], la
     * temporada nueva empieza en la estación siguiente, para siempre. Con [adBonus] (se ha visto el
     * anuncio entero), +25 % de Cristales.
     */
    fun closeSeason(s: GameState, nowMs: Long, moveOn: Boolean = false, adBonus: Boolean = false): GameState? {
        if (!canCloseSeason(s)) return null
        val next = if (moveOn) nextStation(s) ?: return null else null
        val gained = seasonCrystals(s, adBonus)
        val p = s.progress
        val progress = p.copy(
            station = next?.id ?: p.station,
            seasons = p.seasons + 1,
            crystals = p.crystals + gained,
            crystalsEarned = p.crystalsEarned + gained,
            pastEarned = p.pastEarned + s.totalEarned,
            pastSkiers = p.pastSkiers + s.totalSkiers,
            pastTaps = p.pastTaps + s.taps,
            pastSeconds = p.pastSeconds + s.playSeconds,
        )
        // En una estación nueva, sus zonas se descubren de nuevo.
        val revealed = if (next == null) s.revealed else s.revealed.filterNot { it.startsWith(Unlocks.ZONE_PREFIX) }.toSet()
        return newSeason(progress, revealed, nowMs).withSettingsOf(s)
    }

    /** Una temporada recién empezada en la estación de [progress], con lo que dan las ventajas. */
    fun newSeason(progress: Progress, revealed: Set<String>, nowMs: Long): GameState {
        val map = Stations.get(progress.station).map
        var s = GameState(
            progress = progress,
            revealed = revealed,
            lifts = mapOf(map.startLift to 1),
            slopes = mapOf(map.startSlope to 1),
            lastSeenEpochMs = nowMs,
        )
        for (perk in Balance.perks) {
            if (!progress.hasPerk(perk.id)) continue
            s = when (val e = perk.effect) {
                is PerkEffect.StartMoney -> s.copy(money = s.money + e.amount)
                is PerkEffect.StartGenerators -> s.copy(generators = s.generators + (e.id to s.generatorCount(e.id) + e.count))
                is PerkEffect.StartLiftLevels -> s.copy(lifts = s.lifts + (map.startLift to s.liftLevel(map.startLift) + e.levels))
                is PerkEffect.StartZone ->
                    if (e.zone > s.zone) s.copy(zone = e.zone, revealed = s.revealed + Unlocks.zoneKey(e.zone)) else s
                is PerkEffect.OfflineHours, is PerkEffect.UpgradeDiscount, is PerkEffect.CrystalMult,
                is PerkEffect.CloudFrequency -> s
            }
        }
        return s
    }

    fun perk(id: String): PerkDef? = Balance.perks.firstOrNull { it.id == id }

    /** Las ventajas que actúan al empezar cada temporada se notan a partir de la siguiente. */
    fun perkStartsNextSeason(def: PerkDef): Boolean = when (def.effect) {
        is PerkEffect.StartMoney, is PerkEffect.StartGenerators, is PerkEffect.StartLiftLevels, is PerkEffect.StartZone -> true
        is PerkEffect.OfflineHours, is PerkEffect.UpgradeDiscount, is PerkEffect.CrystalMult, is PerkEffect.CloudFrequency -> false
    }

    /** Compra una ventaja con Cristales. Gastarlos no quita su bonus de ingresos. */
    fun buyPerk(s: GameState, id: String): GameState? {
        val def = perk(id) ?: return null
        val p = s.progress
        if (p.hasPerk(id) || p.crystals < def.cost) return null
        return s.copy(progress = p.copy(crystals = p.crystals - def.cost, perks = p.perks + id))
    }

    /** Bonus de ingresos de los Cristales ganados (0,74 = +74 %). */
    fun crystalBonus(crystals: Long): Double = Balance.CRYSTAL_BONUS * crystals
}
