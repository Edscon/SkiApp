package com.skiapp.engine

import com.skiapp.data.Balance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.floor
import kotlin.math.roundToInt

/** Premios de anuncio en el motor: Turbo, «Doblar» y +25 % de Cristales. */
class AdRewardsTest {
    private val start = 1_000_000_000_000L
    private val hour = 3600.0

    /** Una estación que ya gana algo y que ya ha abierto la Zona media (los anuncios están). */
    private val running = GameEngine.newGame(start).copy(
        generators = mapOf("taquillero" to 5), reputation = 4.0,
        revealed = GameEngine.newGame().revealed + Unlocks.ADS,
    )

    private fun withTurbo(s: GameState, seconds: Double) = s.copy(progress = s.progress.copy(turboSeconds = seconds))

    private fun play(start: GameState, seconds: Double): GameState {
        var s = start
        repeat((seconds / 0.1).roundToInt()) { s = GameEngine.tick(s, 0.1) }
        return s
    }

    @Test
    fun `los anuncios salen al abrir la Zona media por primera vez`() {
        val fresh = GameEngine.newGame().copy(money = 1e9, totalEarned = 1e9)
        assertFalse(Unlocks.update(fresh, Economy.of(fresh)).isRevealed(Unlocks.ADS))
        assertNull("sin anuncios todavía no hay Turbo", GameEngine.grantTurbo(fresh))
        val opened = GameEngine.unlockZone(fresh)!!
        assertTrue(Unlocks.update(opened, Economy.of(opened)).isRevealed(Unlocks.ADS))
    }

    @Test
    fun `cada anuncio suma 1 h de Turbo hasta 4 h`() {
        var s = running
        repeat(4) { i ->
            s = GameEngine.grantTurbo(s)!!
            assertEquals((i + 1) * hour, s.progress.turboSeconds, 1e-9)
        }
        assertEquals(Balance.TURBO_MAX_SECONDS, s.progress.turboSeconds, 0.0)
        assertFalse(GameEngine.canGrantTurbo(s))
        assertNull("con 4 h no cabe otra hora", GameEngine.grantTurbo(s))
        // Con algo más de 3 h tampoco; en cuanto quedan 3 h, otra vez sí.
        assertNull(GameEngine.grantTurbo(withTurbo(s, 3 * hour + 1.0)))
        assertEquals(Balance.TURBO_MAX_SECONDS, GameEngine.grantTurbo(withTurbo(s, 3 * hour))!!.progress.turboSeconds, 0.0)
    }

    @Test
    fun `el Turbo dobla ingresos y toques mientras dura`() {
        val base = Economy.of(running)
        val turbo = Economy.of(withTurbo(running, hour))
        assertEquals(base.incomePerSecond * Balance.TURBO_MULT, turbo.incomePerSecond, 1e-9 * turbo.incomePerSecond)
        assertEquals(base.clickValue * Balance.TURBO_MULT, turbo.clickValue, 1e-9 * turbo.clickValue)
        // Con nevada, se multiplican: ×6.
        val both = Economy.of(withTurbo(running, hour).copy(weather = Weather(snowLeft = 30.0)))
        assertEquals(base.incomePerSecond * Balance.TURBO_MULT * Balance.SNOW_MULT, both.incomePerSecond, 1e-9 * both.incomePerSecond)
    }

    @Test
    fun `jugando, el Turbo se gasta y al acabar se vuelve al ritmo normal`() {
        val s = play(withTurbo(running, 10.0), 9.0)
        assertEquals(1.0, s.progress.turboSeconds, 0.11)
        val after = play(s, 2.0)
        assertEquals(0.0, after.progress.turboSeconds, 0.0)
        assertEquals(1.0, Modifiers.of(after).turboMult, 0.0)
    }

    @Test
    fun `fuera de la app el Turbo corre y la ausencia se parte donde acaba`() {
        val plain = Economy.of(running).incomePerSecond
        // 1 h de Turbo y 3 h fuera: 1 h a ×2 y 2 h al ritmo normal.
        val r = GameEngine.applyOffline(withTurbo(running, hour), start + 3 * 3_600_000L)
        assertEquals(plain * (2 * hour + 2 * hour), r.earned, 1e-6 * r.earned)
        assertEquals(0.0, r.state.progress.turboSeconds, 0.0)
        // 4 h de Turbo y 1 h fuera: todo a ×2 y quedan 3 h.
        val short = GameEngine.applyOffline(withTurbo(running, 4 * hour), start + 3_600_000L)
        assertEquals(plain * 2 * hour, short.earned, 1e-6 * short.earned)
        assertEquals(3 * hour, short.state.progress.turboSeconds, 1e-6)
    }

    @Test
    fun `una ausencia larga gasta el Turbo aunque pase del tope offline`() {
        val plain = Economy.of(running).incomePerSecond
        val r = GameEngine.applyOffline(withTurbo(running, 4 * hour), start + 10 * 3_600_000L)
        assertTrue(r.capped)
        assertEquals(plain * 2 * Balance.OFFLINE_CAP_HOURS * hour, r.earned, 1e-6 * r.earned)
        assertEquals(0.0, r.state.progress.turboSeconds, 0.0)
    }

    @Test
    fun `un reloj que va hacia atras no toca el Turbo`() {
        val s = withTurbo(running, 2 * hour)
        val r = GameEngine.applyOffline(s, start - 3_600_000L)
        assertEquals(0.0, r.earned, 0.0)
        assertEquals(2 * hour, r.state.progress.turboSeconds, 0.0)
    }

    @Test
    fun `fuera de la app no nieva pero el Turbo si cuenta`() {
        val plain = Economy.of(running).incomePerSecond
        val s = withTurbo(running, hour).copy(weather = Weather(snowLeft = 30.0))
        val r = GameEngine.applyOffline(s, start + 3_600_000L)
        assertEquals(plain * Balance.TURBO_MULT * hour, r.earned, 1e-6 * r.earned)
    }

    @Test
    fun `el Turbo sigue al cerrar la temporada`() {
        val summit = withTurbo(running, 2 * hour).copy(zone = 3, totalEarned = 1e12, playSeconds = 7_200.0)
        val next = GameEngine.closeSeason(summit, start)!!
        assertEquals(2 * hour, next.progress.turboSeconds, 0.0)
    }

    @Test
    fun `cerrar viendo el anuncio da un 25 % mas de Cristales`() {
        val summit = running.copy(zone = 3, totalEarned = 4e13, playSeconds = 9_000.0)
        val plain = GameEngine.seasonCrystals(summit)
        val withAd = GameEngine.seasonCrystals(summit, adBonus = true)
        val raw = GameEngine.crystalsFor(summit.station, summit.totalEarned)
        assertEquals(floor(raw * Balance.AD_CRYSTAL_MULT).toLong(), withAd)
        assertTrue(withAd > plain)
        assertEquals(withAd, GameEngine.closeSeason(summit, start, adBonus = true)!!.progress.crystalsEarned)
        assertEquals(plain, GameEngine.closeSeason(summit, start)!!.progress.crystalsEarned)
    }

    @Test
    fun `doblar suma otra vez lo ganado fuera`() {
        val r = GameEngine.applyOffline(running, start + 2 * 3_600_000L)
        val doubled = GameEngine.doubleOffline(r.state, r.earned)
        assertNotNull(doubled)
        assertEquals(r.state.money + r.earned, doubled!!.money, 1e-6)
        assertEquals(r.state.totalEarned + r.earned, doubled.totalEarned, 1e-6)
        assertNull("sin nada que doblar no hace nada", GameEngine.doubleOffline(running, 0.0))
    }
}
