package com.skiapp.engine

import com.skiapp.data.Balance
import com.skiapp.data.Goal
import com.skiapp.data.Stations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementsTest {
    private val fresh = GameEngine.newGame()

    private fun progress(s: GameState, goal: Goal) = Achievements.progress(s, Economy.of(s), goal)

    @Test
    fun `hay unos 30 logros con ids unicos`() {
        val ids = Balance.achievements.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.size in 25..35)
    }

    @Test
    fun `una partida nueva no tiene ninguno y el primer Taquillero da el primero`() {
        assertSame(fresh, Achievements.update(fresh, Economy.of(fresh)))
        val one = fresh.copy(generators = mapOf("taquillero" to 1))
        assertEquals(setOf("taquillero"), Achievements.update(one, Economy.of(one)).progress.achievements)
    }

    @Test
    fun `cada logro da +1 % de ingresos que se suma al de los Cristales`() {
        val base = fresh.copy(generators = mapOf("taquillero" to 5))
        val with = base.copy(
            progress = base.progress.copy(crystalsEarned = 10, achievements = setOf("taquillero", "servicio", "mejora")),
        )
        val bonus = 10 * Balance.CRYSTAL_BONUS + 3 * Balance.ACHIEVEMENT_BONUS
        assertEquals(bonus, with.progress.incomeBonus, 1e-12)
        assertEquals(1.0 + bonus, Economy.of(with).incomeMult, 1e-12)
        assertEquals(Economy.of(base).incomePerSecond * (1.0 + bonus), Economy.of(with).incomePerSecond, 1e-9)
    }

    @Test
    fun `el tick apunta los logros una sola vez`() {
        var s = fresh.copy(generators = mapOf("taquillero" to 1), services = mapOf("cafeteria" to 1))
        s = GameEngine.tick(s, 0.1)
        assertTrue("taquillero" in s.progress.achievements)
        assertTrue("servicio" in s.progress.achievements)
        // Sin nada nuevo, ni se copia el conjunto.
        assertSame(s.progress.achievements, GameEngine.tick(s, 0.1).progress.achievements)
    }

    @Test
    fun `remontes, colores, zonas y estaciones`() {
        // Telesilla 2 es el tipo 2: la Cinta a nivel 2 (Telesquí) va por la mitad.
        assertEquals(0.5, progress(fresh.copy(lifts = mapOf("debutantes" to 2)), Goal.LiftType("telesilla2")), 1e-12)
        assertEquals(1.0, progress(fresh.copy(lifts = mapOf("debutantes" to 3)), Goal.LiftType("telesilla2")), 0.0)
        // «Telecabina +3» cuenta como telecabina, pero en la primera estación no hay teleférico.
        val cabin = fresh.copy(lifts = mapOf("debutantes" to 9))
        assertEquals(1.0, progress(cabin, Goal.LiftType("telecabina")), 0.0)
        assertEquals(0.0, progress(cabin, Goal.LiftType("teleferico")), 0.0)
        // Los cuatro colores de la primera estación.
        val colors = fresh.copy(zone = 3, slopes = mapOf("conejo" to 1, "prado" to 1, "collado" to 1, "aguila" to 1))
        assertEquals(1.0, progress(colors, Goal.Colors(4)), 0.0)
        assertEquals(0.75, progress(colors.copy(slopes = colors.slopes - "aguila"), Goal.Colors(4)), 1e-12)
        // La zona siguiente se llena con lo ahorrado; las anteriores a la siguiente, no.
        assertEquals(0.5, progress(fresh.copy(money = Stations.first.zone(2).unlockCost / 2), Goal.Zone(1, 2)), 1e-12)
        assertEquals(0.0, progress(fresh.copy(money = 1e12), Goal.Zone(1, 3)), 0.0)
        assertEquals(1.0, progress(fresh.copy(zone = 2), Goal.Zone(1, 2)), 0.0)
        // Poder pagarla no basta: hay que abrirla.
        val rich = fresh.copy(money = 1e6)
        assertTrue(progress(rich, Goal.Zone(1, 2)) < 1.0)
        assertFalse("zona_media" in Achievements.update(rich, Economy.of(rich)).progress.achievements)
        // En la Gran Estación, las zonas de la primera ya están; las suyas, aún no.
        val great = fresh.copy(progress = Progress(station = 2))
        assertEquals(1.0, progress(great, Goal.Zone(1, 3)), 0.0)
        assertEquals(0.0, progress(fresh, Goal.Zone(2, 3)), 0.0)
        // Estrenar la Gran Estación se acerca con los Cristales ganados.
        val half = fresh.copy(progress = Progress(crystalsEarned = Stations.great.unlockCrystals / 2))
        assertEquals(0.5, progress(half, Goal.Station(2)), 1e-12)
        assertEquals(1.0, progress(great, Goal.Station(2)), 0.0)
        // Con los Cristales de sobra pero sin mudarse, aún no.
        assertTrue(progress(fresh.copy(progress = Progress(crystalsEarned = 500)), Goal.Station(2)) < 1.0)
        // Los toques cuentan los de temporadas pasadas.
        assertEquals(1.0, progress(fresh.copy(taps = 100, progress = Progress(pastTaps = 900)), Goal.Taps(1_000)), 0.0)
    }

    @Test
    fun `los tres mas cercanos van primero y sin los ya conseguidos`() {
        val s = fresh.copy(
            generators = mapOf("taquillero" to 1), taps = 900, reputation = 4.0,
            progress = Progress(achievements = setOf("taquillero")),
        )
        val top = Achievements.closest(s, Economy.of(s), 3)
        assertEquals(3, top.size)
        assertFalse(top.any { it.first.id == "taquillero" })
        // 900 de 1.000 toques y 4,0 de 4,95 estrellas.
        assertEquals(listOf("forfaits", "estrellas"), top.take(2).map { it.first.id })
        assertTrue(top.zipWithNext().all { (a, b) -> a.second >= b.second })
    }

    @Test
    fun `se conservan al cerrar la temporada y al estrenar la Gran Estacion`() {
        val summit = fresh.copy(
            zone = 3, totalEarned = 4e13, playSeconds = 9_000.0,
            progress = Progress(seasons = 3, crystalsEarned = Balance.GREAT_STATION_CRYSTALS, achievements = setOf("taquillero", "cumbre")),
        )
        assertEquals(setOf("taquillero", "cumbre"), GameEngine.closeSeason(summit, 0L)!!.progress.achievements)
        val moved = GameEngine.closeSeason(summit, 0L, moveOn = true)!!
        assertEquals(setOf("taquillero", "cumbre"), moved.progress.achievements)
        // Y nada más llegar, el tick apunta los de la mudanza.
        val after = GameEngine.tick(moved, 0.1).progress.achievements
        assertTrue("gran_estacion" in after && "temporada" in after)
    }
}
