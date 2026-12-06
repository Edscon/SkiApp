package com.skiapp.engine

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Test de ritmo. Un bot ([PacingBot]) juega con el motor real y comprueba los hitos del diseño.
 * Para ajustar el ritmo se tocan los números de Balance.kt; `-PshowTestOutput` imprime la partida.
 */
class PacingTest {

    /**
     * Primera temporada:
     * - primera automatización (primer generador) antes de 1 min;
     * - primera mejora de remonte antes de 5 min;
     * - Zona media entre 20 y 40 min;
     * - Cumbre entre 1,5 y 3 h;
     * - y, para que no se haga pesado, ningún rato de más de 25 min sin nada que merezca la pena comprar.
     */
    @Test
    fun `los hitos de la primera temporada llegan a su tiempo`() {
        val bot = PacingBot()
        bot.run(maxSeconds = 4 * 3600.0)
        println(bot.report())

        val automation = bot.firstGenerator
        val lift = bot.firstLiftUpgrade
        val zone2 = bot.zoneReached[2]
        val zone3 = bot.zoneReached[3]
        assertTrue("primera automatización: $automation s", automation != null && automation < 60.0)
        assertTrue("primera mejora de remonte: $lift s", lift != null && lift < 5 * 60.0)
        assertTrue("Zona media: ${zone2?.div(60)} min", zone2 != null && zone2 in 20 * 60.0..40 * 60.0)
        assertTrue("Cumbre: ${zone3?.div(3600)} h", zone3 != null && zone3 in 1.5 * 3600.0..3 * 3600.0)
        // Fluidez: ahorrar para algo grande está bien, pero sin parones de más de 25 min.
        assertTrue("pausa más larga sin compras: ${bot.longestWait / 60} min", bot.longestWait < 25 * 60.0)
    }

    /**
     * Temporadas en la primera estación: cerrar la primera compensa entre las 2 y las 3 h, y cada
     * temporada llega a la última zona antes que la anterior, sin bajar de unos 30 min.
     */
    @Test
    fun `cada temporada va mas deprisa que la anterior`() {
        val bot = PacingBot()
        bot.run(maxSeconds = 12 * 3600.0, dt = 0.2, stopAtLastZone = false, closeSeasons = true) {
            it.seasons.size >= SEASONS
        }
        println(bot.seasonTable())
        println("Pausa más larga sin compras: %.1f min (desde el min %.1f)".format(bot.longestWait / 60, bot.longestWaitFrom / 60))

        val first = bot.seasons.first()
        assertTrue("cierre de la primera temporada: ${first.length / 3600} h", first.length in 2 * 3600.0..3 * 3600.0)
        for (i in 1 until bot.seasons.size) {
            val prev = bot.seasons[i - 1].lastZone!!
            val cur = bot.seasons[i].lastZone!!
            assertTrue("temporada ${i + 1}: última zona en ${cur / 60} min (antes ${prev / 60})", cur < prev)
            assertTrue("temporada ${i + 1}: última zona en ${cur / 60} min, por debajo de ~30", cur >= 25 * 60.0)
        }
        assertTrue("pausa más larga sin compras: ${bot.longestWait / 60} min", bot.longestWait < 25 * 60.0)
    }

    private companion object {
        /** Temporadas que se juegan en la primera estación antes de poder ir a la Gran Estación. */
        const val SEASONS = 4
    }
}
