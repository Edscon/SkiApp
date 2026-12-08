package com.skiapp.engine

import com.skiapp.data.Balance
import com.skiapp.data.Effect
import com.skiapp.data.Products
import com.skiapp.data.Stations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Test de ritmo con la partida entera: el mismo bot que [PacingTest] juega hasta tener toda la
 * tienda y las dos estaciones, de seguido y por sesiones. Tarda unos cuatro minutos, así que solo se
 * ejecuta con `./gradlew test -Ppacing`; `-PshowTestOutput` imprime la partida.
 */
class PacingFullGameTest {

    private companion object {
        /** La partida entera sin anuncios. Se juega una vez y la usan dos tests. */
        val fullGame: PacingBot by lazy { playFullGame(PacingBot()) }

        fun playFullGame(bot: PacingBot) = bot.apply {
            run(maxSeconds = 30 * 3600.0, dt = 0.2, stopAtLastZone = false, closeSeasons = true) { it.finished }
        }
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
     * Pasarse de demanda no es fácil (una foto por minuto de la partida entera):
     * - En la primera temporada, gastar 1 min de ingresos en Máx de cualquier generador a la vista
     *   sube la demanda como mucho un 150 % de la capacidad, y de mediana, menos de un 50 %.
     * - En la primera temporada, cada mejora ×2 de un generador cuesta al menos 1 min de ingresos
     *   cuando sale.
     * - En toda la partida, 10 s de ingresos en Máx no la suben más de un 120 %.
     * Con los precios de antes, 1 min de ingresos la subía hasta un 233 % (de mediana, un 59 %), las
     * mejoras ×2 salían por menos de 1 s de ingresos y 10 s de ingresos la subían hasta un 171 %: un
     * jugador compró 13 Autobuses de golpe y la puso al 1.000 %.
     */
    @Test
    fun `no es facil pasarse de demanda`() {
        val first = fullGame.seasons.first()
        val firstSeason = 0.0..first.length
        val minute = maxJumps(fullGame, 60.0, firstSeason)
        val tenSeconds = maxJumps(fullGame, 10.0)
        val boost = cheapestBoost(fullGame, firstSeason)
        println("Primera temporada, Máx con 1 min de ingresos: la demanda sube de mediana un %.0f %% de la capacidad y como mucho un %.0f %% (%s)".format(
            minute.median * 100, minute.worst * 100, minute.where,
        ))
        println("Primera temporada, la mejora ×2 más barata al salir: %.0f s de ingresos (%s)".format(boost.first, boost.second))
        println("Partida entera, Máx con 10 s de ingresos: como mucho un %.0f %% (%s); de mediana, un %.0f %%".format(
            tenSeconds.worst * 100, tenSeconds.where, tenSeconds.median * 100,
        ))
        assertTrue("Máx con 1 min de ingresos: la demanda sube un ${minute.worst * 100} % (${minute.where})", minute.worst <= 1.5)
        assertTrue("Máx con 1 min de ingresos: de mediana, un ${minute.median * 100} %", minute.median < 0.5)
        assertTrue("mejora ×2 por ${boost.first} s de ingresos (${boost.second})", boost.first >= 60.0)
        assertTrue("Máx con 10 s de ingresos: la demanda sube un ${tenSeconds.worst * 100} % (${tenSeconds.where})", tenSeconds.worst <= 1.2)
    }

    /** La mayor subida de demanda (en veces la capacidad), dónde fue y la mediana. */
    private class Jumps(val worst: Double, val where: String, val median: Double)

    /**
     * Repasa las fotos de [bot] tomadas en [window] (segundos de juego) gastando [seconds] de
     * ingresos en Máx de cada generador a la vista: en cada foto, la mayor subida.
     */
    private fun maxJumps(bot: PacingBot, seconds: Double, window: ClosedFloatingPointRange<Double> = 0.0..Double.MAX_VALUE): Jumps {
        var worst = 0.0
        var where = "-"
        val all = ArrayList<Double>()
        for ((time, s) in bot.snapshots) {
            if (time !in window) continue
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
            all += here
        }
        all.sort()
        return Jumps(worst, where, if (all.isEmpty()) 0.0 else all[all.size / 2])
    }

    /** La mejora ×2 de un generador más barata, en segundos de ingresos, en la foto en que sale (dentro de [window]). */
    private fun cheapestBoost(bot: PacingBot, window: ClosedFloatingPointRange<Double>): Pair<Double, String> {
        var cheapest = Double.MAX_VALUE
        var what = "-"
        val seen = HashSet<String>()
        for ((time, s) in bot.snapshots) {
            if (time !in window) continue
            val e = Economy.of(s)
            if (e.incomePerSecond <= 0.0) continue
            for (u in s.station.upgrades) {
                if (u.effect !is Effect.GeneratorMult || u.id in seen || !GameEngine.upgradeVisible(s, u)) continue
                seen += u.id
                val seconds = GameEngine.upgradeCost(s, u) / e.incomePerSecond
                if (seconds < cheapest) {
                    cheapest = seconds
                    what = "%s en el min %.0f".format(u.id, time / 60)
                }
            }
        }
        return cheapest to what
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

    /**
     * El jugador que paga, frente al que no (docs/tienda.md): el mismo bot, que al cerrar la primera
     * temporada compra en la tienda con dinero real.
     * - Con el ×2 llega a todo antes, pero no antes que quien ve todos los anuncios de Turbo: entre
     *   un 30 % y un 50 % antes que sin pagar.
     * - Con un Saco de Cristales solo adelanta las ventajas: la partida acaba como mucho un 20 % antes.
     * - Con el ×2 y el Turbo siempre activo (se suman: ×4) llega antes que nadie, pero sin saltarse
     *   nada: llega a todo, también a las diez temporadas del logro.
     * El que no paga es el de los otros tests, con el balance de siempre.
     */
    @Test
    fun `el que paga va mas rapido sin saltarse el juego`() {
        val plain = fullGame
        val x2 = playFullGame(PacingBot(buys = listOf(Products.DOUBLE)))
        val sack = playFullGame(PacingBot(buys = listOf(Products.SACK)))
        val turbo = playFullGame(PacingBot(turbo = true))
        val x2Turbo = playFullGame(PacingBot(turbo = true, buys = listOf(Products.DOUBLE)))
        for ((name, bot) in listOf("sin pagar" to plain, "×2" to x2, "Saco" to sack, "Turbo" to turbo, "×2 y Turbo" to x2Turbo)) {
            val great = bot.stationOpenedAt[Stations.great.id]
            val greatFirst = bot.seasons.first { it.station == Stations.great.id }.lastZone
            println(
                "%-11s primer cierre %s, Gran Estación %s, sus Picos %s, todo completo %s (%d temporadas)".format(
                    name, Fmt.duration(bot.seasons.first().length), Fmt.duration(great ?: Double.NaN),
                    Fmt.duration(greatFirst ?: Double.NaN), Fmt.duration(bot.time), bot.seasons.size,
                ),
            )
        }
        for (bot in listOf(x2, sack, turbo, x2Turbo)) assertTrue("no llega a todo", bot.finished)
        assertTrue("×2: ${x2.time / 3600} h frente a ${plain.time / 3600} h", x2.time in plain.time * 0.5..plain.time * 0.7)
        assertTrue("×2: ${x2.time / 3600} h, más rápido que con Turbo (${turbo.time / 3600} h)", x2.time >= turbo.time)
        assertTrue("Saco: ${sack.time / 3600} h frente a ${plain.time / 3600} h", sack.time in plain.time * 0.8..plain.time)
        assertTrue("×2 y Turbo: ${x2Turbo.time / 3600} h", x2Turbo.time < turbo.time)
    }

    /**
     * Por sesiones, sin anuncios: el mismo bot juega unos minutos al día y entre medias cierra la app
     * (cobra el progreso offline, con su tope de horas, y antes de irse compra la mejora de horas
     * offline). Cierra cada temporada cuando sus Cristales por hora de reloj dejan de subir. Tiene
     * que tenerlo todo en los días medidos con este balance, ±20 % (ver docs/balance.md):
     * - 4 × 10 min al día (a las 8, 13, 18 y 22 h): 11 días.
     */
    @Test
    fun `por sesiones de 4 x 10 min al dia lo tiene todo en unos 11 dias`() =
        sessions(listOf(8.0, 13.0, 18.0, 22.0), 10.0, expectedDays = 11.0)

    /** Lo mismo con 2 × 5 min al día (a las 8 y a las 21 h): 27,5 días, ±20 %. */
    @Test
    fun `por sesiones de 2 x 5 min al dia lo tiene todo en unos 27 dias y medio`() =
        sessions(listOf(8.0, 21.0), 5.0, expectedDays = 27.5)

    private fun sessions(starts: List<Double>, minutes: Double, expectedDays: Double) {
        val bot = PacingBot(wallRate = true).apply { playSessions(starts, minutes, maxDays = 200) }
        val days = bot.wall / 86_400.0
        val great = bot.stationOpenedAtWall[Stations.great.id]
        println(bot.seasonTable())
        println(
            "Sesiones de %.0f min a las %s h: todo completo en %.1f días (%d sesiones, %s de juego); Gran Estación el día %.1f; %d temporadas".format(
                minutes, starts.joinToString(", ") { "%.0f".format(it) }, days, bot.sessions, Fmt.duration(bot.time),
                (great ?: Double.NaN) / 86_400.0, bot.seasons.size,
            ),
        )
        assertTrue("no llega a todo en 200 días", bot.finished)
        assertTrue("todo completo en $days días; se esperaban $expectedDays ±20 %", days in expectedDays * 0.8..expectedDays * 1.2)
    }
}
