package com.skiapp.engine

import com.skiapp.data.Balance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt
import kotlin.random.Random

/** Nevadas: cuándo pasa la nube, qué da tocarla y que solo cuentan jugando. */
class WeatherTest {

    private fun play(start: GameState, seconds: Double, random: Random = Random(1)): GameState {
        var s = start
        repeat((seconds / 0.1).roundToInt()) { s = GameEngine.tick(s, 0.1, random) }
        return s
    }

    /** Una estación que ya gana algo, para medir el ×3. */
    private fun running() = GameEngine.newGame().copy(generators = mapOf("taquillero" to 5), reputation = 4.0)

    private fun withCloud(s: GameState = running()) = s.copy(weather = Weather(nextCloudIn = 0.0, cloudLeft = 10.0))

    @Test
    fun `la primera nube sale a los 8 min de juego y cruza durante 20 s`() {
        val before = play(running(), Balance.CLOUD_MIN_SECONDS - 1.0)
        assertFalse(before.weather.cloud)
        val cloud = play(before, 2.0)
        assertTrue(cloud.weather.cloud)
        assertEquals(Balance.CLOUD_SECONDS - 1.0, cloud.weather.cloudLeft, 0.11)
        // Si nadie la toca, se va sin dar nada.
        val gone = play(cloud, Balance.CLOUD_SECONDS)
        assertFalse(gone.weather.cloud)
        assertFalse(gone.weather.snowing)
    }

    @Test
    fun `entre nube y nube pasan de 8 a 15 min, la mitad con el Meteorologo`() {
        val s = GameEngine.newGame()
        val delays = (1..200).map { GameEngine.nextCloudDelay(s, Random(it)) }
        assertTrue(delays.all { it in Balance.CLOUD_MIN_SECONDS..Balance.CLOUD_MAX_SECONDS })
        assertTrue("al azar de verdad", delays.max() - delays.min() > 5 * 60.0)
        val fast = s.copy(progress = s.progress.copy(perks = setOf("nevadas")))
        val fastDelays = (1..200).map { GameEngine.nextCloudDelay(fast, Random(it)) }
        assertTrue(fastDelays.all { it in Balance.CLOUD_MIN_SECONDS / 2..Balance.CLOUD_MAX_SECONDS / 2 })
        // La nube que se escapa también deja la siguiente para dentro de 8–15 min.
        val missed = play(s.copy(weather = Weather(nextCloudIn = 0.0, cloudLeft = 0.05)), 0.1)
        assertTrue(missed.weather.nextCloudIn in Balance.CLOUD_MIN_SECONDS..Balance.CLOUD_MAX_SECONDS)
    }

    @Test
    fun `tocar la nube triplica los ingresos y los toques durante 1 min`() {
        val s = withCloud()
        val base = Economy.of(s)
        val caught = GameEngine.catchCloud(s, Random(3))!!
        assertFalse(caught.weather.cloud)
        assertEquals(Balance.SNOW_SECONDS, caught.weather.snowLeft, 1e-9)
        assertTrue(caught.weather.nextCloudIn >= Balance.CLOUD_MIN_SECONDS)

        val snowy = Economy.of(caught)
        assertEquals(base.incomePerSecond * Balance.SNOW_MULT, snowy.incomePerSecond, 1e-9 * snowy.incomePerSecond)
        assertEquals(base.clickValue * Balance.SNOW_MULT, snowy.clickValue, 1e-9 * snowy.clickValue)
        // El tick cobra al ritmo de la nevada.
        val calm = caught.copy(weather = caught.weather.copy(snowLeft = 0.0))
        val snowGain = GameEngine.tick(caught, 0.1).money - caught.money
        val calmGain = GameEngine.tick(calm, 0.1).money - calm.money
        assertEquals(calmGain * Balance.SNOW_MULT, snowGain, 1e-9 * snowGain)

        assertTrue(play(caught, Balance.SNOW_SECONDS - 1.0).weather.snowing)
        val after = play(caught, Balance.SNOW_SECONDS + 1.0)
        assertFalse(after.weather.snowing)
        assertEquals(1.0, Modifiers.of(after).snowMult, 0.0)
    }

    @Test
    fun `sin nube tocar no hace nada`() {
        assertNull(GameEngine.catchCloud(running()))
    }

    @Test
    fun `fuera de la app no nieva ni pasan nubes`() {
        val snowing = running().copy(lastSeenEpochMs = 1_000L, weather = Weather(nextCloudIn = 300.0, snowLeft = 30.0))
        val calm = snowing.copy(weather = Weather(nextCloudIn = 300.0))
        val later = 1_000L + 2 * 3600_000L
        val r = GameEngine.applyOffline(snowing, later)
        assertEquals(GameEngine.applyOffline(calm, later).earned, r.earned, 1e-9 * r.earned)
        // Al volver, la nube y la nevada siguen donde estaban: solo cuentan los segundos jugados.
        assertEquals(snowing.weather, r.state.weather)
        // Ni un reloj que va hacia atrás las mueve.
        assertEquals(snowing.weather, GameEngine.applyOffline(snowing, 500L).state.weather)
    }

    @Test
    fun `cada temporada empieza en calma`() {
        val summit = running().copy(
            zone = 3, totalEarned = 1e12, playSeconds = 7_200.0,
            weather = Weather(nextCloudIn = 100.0, snowLeft = 20.0),
        )
        val next = GameEngine.closeSeason(summit, 0L)!!
        assertEquals(Weather(), next.weather)
        assertEquals(Balance.CLOUD_MIN_SECONDS, next.weather.nextCloudIn, 0.0)
    }
}
