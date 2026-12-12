package com.skiapp.engine

import com.skiapp.data.Balance
import com.skiapp.data.FirstMountain
import com.skiapp.data.Stations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.floor
import kotlin.math.pow

class SeasonTest {
    private val fresh = GameEngine.newGame(1_000L)

    /** Una temporada avanzada en la Cumbre, con de todo comprado. */
    private val summit = fresh.copy(
        money = 5e9, totalEarned = 4e13, totalSkiers = 9e6, taps = 3_000, playSeconds = 9_000.0, reputation = 4.6,
        zone = 3,
        generators = mapOf("taquillero" to 80, "cartel" to 40),
        services = mapOf("cafeteria" to 50),
        lifts = mapOf("debutantes" to 12, "prado" to 9, "cumbre" to 3),
        slopes = mapOf("conejo" to 20, "prado" to 10, "cumbre" to 4),
        upgrades = setOf("tpv", "marca"),
        revealed = setOf("gen:taquillero", "gen:cartel", "tab:lifts", "zone:2", "zone:3"),
        progress = Progress(seasons = 2, crystals = 7, crystalsEarned = 40, perks = setOf("capital"), records = mapOf("1:2" to 1500.0)),
        music = false,
        effects = false,
        vibration = false,
        notifyFull = false,
        notifyAsked = true,
    )

    @Test
    fun `los Cristales son una raiz de lo ganado, redondeada hacia abajo`() {
        assertEquals(0.0, GameEngine.crystalsFor(Stations.first, 0.0), 0.0)
        val e = 4e13
        val exact = Balance.CRYSTAL_K * (e / Balance.CRYSTAL_BASE).pow(Balance.CRYSTAL_P)
        assertEquals(exact, GameEngine.crystalsFor(Stations.first, e), 1e-9)
        assertEquals(floor(exact).toLong(), GameEngine.seasonCrystals(summit.copy(progress = Progress())))
        // Una raíz: ganar mil veces más da bastantes menos de mil veces más Cristales.
        val ratio = GameEngine.crystalsFor(Stations.first, 1e15) / GameEngine.crystalsFor(Stations.first, 1e12)
        assertTrue("x1000 de ganancias da x$ratio de Cristales", ratio in 1.5..4.0)
    }

    @Test
    fun `cada Cristal ganado da un 2 por ciento de ingresos aunque se gaste`() {
        val base = Economy.of(summit.copy(progress = Progress()))
        val withCrystals = Economy.of(summit.copy(progress = Progress(crystals = 0, crystalsEarned = 50)))
        assertEquals(1.0 + 50 * Balance.CRYSTAL_BONUS, withCrystals.incomeMult, 1e-12)
        assertEquals(base.incomePerSecond * 2.0, withCrystals.incomePerSecond, base.incomePerSecond * 1e-9)
        assertTrue(withCrystals.clickValue > base.clickValue)
    }

    @Test
    fun `solo se puede cerrar la temporada con la ultima zona abierta`() {
        assertFalse(GameEngine.canCloseSeason(summit.copy(zone = 2)))
        assertNull(GameEngine.closeSeason(summit.copy(zone = 2), 0L))
        assertTrue(GameEngine.canCloseSeason(summit))
    }

    @Test
    fun `cerrar la temporada reinicia la estacion y conserva lo permanente`() {
        val gained = GameEngine.seasonCrystals(summit)
        val s = GameEngine.closeSeason(summit, 99_000L)!!
        // Lo de la temporada, desde cero (con la ventaja «capital»: empieza con dinero).
        assertEquals(50_000.0, s.money, 0.0)
        assertEquals(0.0, s.totalEarned, 0.0)
        assertEquals(0.0, s.playSeconds, 0.0)
        assertEquals(1, s.zone)
        assertTrue(s.generators.isEmpty())
        assertTrue(s.services.isEmpty())
        assertTrue(s.upgrades.isEmpty())
        assertEquals(mapOf(FirstMountain.map.startLift to 1), s.lifts)
        assertEquals(mapOf(FirstMountain.map.startSlope to 1), s.slopes)
        assertEquals(Balance.REP_START, s.reputation, 0.0)
        // Lo permanente se conserva.
        val p = s.progress
        assertEquals(3, p.seasons)
        assertEquals(7 + gained, p.crystals)
        assertEquals(40 + gained, p.crystalsEarned)
        assertEquals(setOf("capital"), p.perks)
        assertEquals(1500.0, p.records["1:2"]!!, 0.0)
        assertEquals(summit.revealed, s.revealed)
        // Los ajustes, también.
        assertFalse(s.music)
        assertFalse(s.effects)
        assertFalse(s.vibration)
        assertFalse(s.notifyFull)
        assertTrue(s.notifyAsked)
        assertEquals(99_000L, s.lastSeenEpochMs)
        // Y las estadísticas de toda la partida siguen sumando.
        assertEquals(summit.lifetimeEarned, s.lifetimeEarned, 0.0)
        assertEquals(summit.lifetimeSkiers, s.lifetimeSkiers, 0.0)
        assertEquals(summit.lifetimeTaps, s.lifetimeTaps)
        assertEquals(summit.lifetimeSeconds, s.lifetimeSeconds, 0.0)
    }

    @Test
    fun `las ventajas cuestan Cristales, se compran una vez y no quitan el bonus`() {
        val s = summit.copy(progress = summit.progress.copy(crystals = 25, crystalsEarned = 60))
        assertNull(GameEngine.buyPerk(s, "ofertas")) // cuesta 60
        val bought = GameEngine.buyPerk(s, "plantilla")!!
        assertEquals(15L, bought.progress.crystals)
        assertEquals(60L, bought.progress.crystalsEarned)
        assertTrue(bought.progress.hasPerk("plantilla"))
        assertNull(GameEngine.buyPerk(bought, "plantilla"))
        assertEquals(Economy.of(s).incomeMult, Economy.of(bought).incomeMult, 0.0)
    }

    @Test
    fun `las ventajas de inicio actuan al empezar la temporada`() {
        val all = Progress(perks = Balance.perks.map { it.id }.toSet())
        val s = GameEngine.newSeason(all, setOf("gen:taquillero"), nowMs = 0L)
        assertEquals(50_000.0, s.money, 0.0)
        assertEquals(10, s.generatorCount("taquillero"))
        assertEquals(3, s.liftLevel(FirstMountain.map.startLift)) // dos tipos más: Telesilla 2
        assertEquals(2, s.zone)
        assertTrue(s.isRevealed(Unlocks.zoneKey(2)))
        // Las demás son permanentes y se notan al momento.
        val mods = Modifiers.of(s)
        assertEquals(Balance.OFFLINE_CAP_HOURS + 4.0, mods.offlineHours, 0.0)
        assertEquals(0.5, mods.upgradeCostMult, 0.0)
        val u = Balance.upgrades.first { it.id == "tpv" }
        assertEquals(u.cost / 2, GameEngine.upgradeCost(s, u), 1e-9)
        assertEquals(floor(GameEngine.crystalsFor(Stations.first, 4e13) * 1.1).toLong(), GameEngine.seasonCrystals(s.copy(totalEarned = 4e13)))
    }

    @Test
    fun `abrir una zona apunta el record si es el mejor tiempo`() {
        val ready = fresh.copy(money = 1e6, playSeconds = 1_800.0)
        val first = GameEngine.unlockZone(ready)!!
        assertEquals(1_800.0, first.progress.records["1:2"]!!, 0.0)
        // Más lento no lo cambia; más rápido sí.
        val slower = GameEngine.unlockZone(ready.copy(playSeconds = 2_400.0, progress = first.progress))!!
        assertEquals(1_800.0, slower.progress.records["1:2"]!!, 0.0)
        val faster = GameEngine.unlockZone(ready.copy(playSeconds = 900.0, progress = first.progress))!!
        assertEquals(900.0, faster.progress.records["1:2"]!!, 0.0)
    }

    @Test
    fun `reiniciar la partida lo borra todo menos los ajustes`() {
        val r = GameEngine.reset(summit, 5L)
        assertEquals(Progress(), r.progress)
        assertFalse(r.music)
        assertFalse(r.effects)
        assertFalse(r.vibration)
        assertFalse(r.notifyFull)
        assertTrue(r.notifyAsked)
        assertNotNull(r.lifts[FirstMountain.map.startLift])
    }
}
