package com.skiapp.engine

import com.skiapp.data.Balance
import com.skiapp.data.Stations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Test de ritmo. Un bot ([PacingBot]) juega con el motor real (tocando todas las nubes de las
 * nevadas) y comprueba los hitos del diseño. Para ajustar el ritmo se tocan los números de
 * Balance.kt; `-PshowTestOutput` imprime la partida.
 */
class PacingTest {

    private companion object {
        /** La partida entera sin anuncios. Se juega una vez y la usan dos tests. */
        val fullGame: PacingBot by lazy { playFullGame(PacingBot()) }

        fun playFullGame(bot: PacingBot) = bot.apply {
            run(maxSeconds = 30 * 3600.0, dt = 0.2, stopAtLastZone = false, closeSeasons = true) { it.finished }
        }
    }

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
     * La partida entera, sin anuncios: el bot cierra temporadas cuando sus Cristales por hora dejan
     * de subir, compra ventajas y estrena la Gran Estación en cuanto puede, hasta tener toda la tienda
     * y la Gran Estación jugada hasta su última zona.
     * - Cerrar la primera temporada compensa entre las 2 y las 3 h.
     * - Dentro de cada estación, cada temporada llega a la última zona antes que la anterior, sin
     *   bajar de unos 30 min.
     * - La Gran Estación se puede estrenar entre las 5 y las 8 h, y su primera temporada llega a la
     *   última zona en 2–4 h.
     * - Todo completo (tienda, logros y las dos estaciones) entre las 15 y las 25 h, sin ningún rato
     *   de más de 25 min sin nada que comprar.
     * - Varios logros en la primera hora, para que siempre haya un objetivo cerca.
     */
    @Test
    fun `la partida entera llega a todo a su tiempo`() {
        val bot = fullGame
        println(bot.seasonTable())
        println(bot.achievementTable())
        println("Pausa más larga sin compras: %.1f min (desde el min %.1f)".format(bot.longestWait / 60, bot.longestWaitFrom / 60))
        println("Nevadas: ${bot.snowfalls}")
        println("Todo completo a las %.2f h".format(bot.time / 3600))

        val first = bot.seasons.first()
        assertTrue("cierre de la primera temporada: ${first.length / 3600} h", first.length in 2 * 3600.0..3 * 3600.0)
        for (station in Stations.all) {
            val played = bot.seasons.filter { it.station == station.id }
            assertTrue("estación ${station.id} sin temporadas", played.isNotEmpty())
            for (i in 1 until played.size) {
                val prev = played[i - 1].lastZone!!
                val cur = played[i].lastZone!!
                val n = played[i].number
                assertTrue("temporada $n: última zona en ${cur / 60} min (antes ${prev / 60})", cur < prev)
                assertTrue("temporada $n: última zona en ${cur / 60} min, por debajo de ~30", cur >= 25 * 60.0)
            }
        }
        val opened = bot.stationOpenedAt[Stations.great.id]
        assertTrue("Gran Estación estrenada a las ${opened?.div(3600)} h", opened != null && opened in 5 * 3600.0..8 * 3600.0)
        val great = bot.seasons.first { it.station == Stations.great.id }.lastZone
        assertTrue("Gran Estación, primera temporada: ${great?.div(3600)} h", great != null && great in 2 * 3600.0..4 * 3600.0)
        assertEquals("logros conseguidos", Balance.achievements.size, bot.achievementAt.size)
        val firstHour = bot.achievementAt.values.count { it <= 3600.0 }
        assertTrue("logros en la primera hora: $firstHour", firstHour >= 6)
        assertTrue("todo completo a las ${bot.time / 3600} h", bot.finished && bot.time in 15 * 3600.0..25 * 3600.0)
        assertTrue("pausa más larga sin compras: ${bot.longestWait / 60} min", bot.longestWait < 25 * 60.0)
    }

    /**
     * La afluencia no se dispara. En toda la partida (una foto por minuto), gastar 10 s de ingresos
     * en Máx de cualquier generador a la vista sube la demanda como mucho un 200 % de la capacidad.
     * Con los precios de antes, 10 s de ingresos llegaban a subirla 190 veces la capacidad: un
     * jugador compró 13 Autobuses de golpe y la puso al 1.000 %.
     */
    @Test
    fun `el Max de un generador no dispara la demanda`() {
        val jumps = listOf(1.0, 10.0, 60.0).associateWith { maxJumps(fullGame, it) }
        for ((seconds, j) in jumps) {
            println("Máx con %.0f s de ingresos: la demanda sube como mucho un %.0f %% de la capacidad (%s); más de un 100 %% en %d de %d minutos".format(
                seconds, j.worst * 100, j.where, j.over, fullGame.snapshots.size,
            ))
        }
        val j = jumps.getValue(10.0)
        assertTrue("Máx con 10 s de ingresos: la demanda sube un ${j.worst * 100} % de la capacidad (${j.where})", j.worst <= 2.0)
    }

    /** La mayor subida de demanda (en veces la capacidad), dónde fue y en cuántas fotos pasó de 1. */
    private class Jumps(val worst: Double, val where: String, val over: Int)

    /** Repasa la partida de [bot] gastando [seconds] de ingresos en Máx de cada generador a la vista. */
    private fun maxJumps(bot: PacingBot, seconds: Double): Jumps {
        var worst = 0.0
        var where = "-"
        var over = 0
        for ((time, s) in bot.snapshots) {
            val e = Economy.of(s)
            if (e.capacity <= 0.0 || e.incomePerSecond <= 0.0) continue
            var here = 0.0
            for (g in s.station.generators) {
                if (!s.isRevealed(Unlocks.generatorKey(g.id))) continue
                val after = GameEngine.buyGenerator(s.copy(money = e.incomePerSecond * seconds), g.id, BuyMode.MAX) ?: continue
                val jump = (Economy.of(after).demand - e.demand) / e.capacity
                here = maxOf(here, jump)
                if (jump > worst) {
                    worst = jump
                    val bought = after.generatorCount(g.id) - s.generatorCount(g.id)
                    where = "%d × %s en el min %.0f".format(bought, g.id, time / 60)
                }
            }
            if (here > 1.0) over++
        }
        return Jumps(worst, where, over)
    }

    /**
     * Perfil «Turbo siempre activo»: el mismo bot, pero viendo un anuncio cada vez que cabe otra hora
     * de Turbo. Llega a todo al menos un 20 % antes que sin anuncios. Que el Turbo no sea
     * imprescindible lo comprueba el test de la partida entera, que cumple todos los hitos sin anuncios.
     */
    @Test
    fun `con el Turbo siempre activo la partida va al menos un 20 % mas rapida`() {
        val plain = fullGame
        val turbo = playFullGame(PacingBot(turbo = true))
        println(turbo.seasonTable())
        println("Con Turbo: todo completo a las %.2f h (sin anuncios, %.2f h), %d anuncios de Turbo".format(
            turbo.time / 3600, plain.time / 3600, turbo.turboAds,
        ))
        assertTrue("con Turbo no llega a todo", turbo.finished)
        assertTrue("con Turbo: ${turbo.time / 3600} h frente a ${plain.time / 3600} h", turbo.time <= 0.8 * plain.time)
    }
}
