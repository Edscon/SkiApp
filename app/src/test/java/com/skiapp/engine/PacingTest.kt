package com.skiapp.engine

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Test de ritmo. Un bot ([PacingBot]) juega con el motor real (tocando todas las nubes de las
 * nevadas) y comprueba los hitos del diseño. Para ajustar el ritmo se tocan los números de
 * Balance.kt; `-PshowTestOutput` imprime la partida. Aquí solo va la primera temporada (unos
 * segundos); la partida entera, el Turbo y la demanda están en [PacingFullGameTest], que solo se
 * ejecuta con `./gradlew test -Ppacing`.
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
}
