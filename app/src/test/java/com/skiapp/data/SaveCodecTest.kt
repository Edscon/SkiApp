package com.skiapp.data

import com.skiapp.engine.BuyMode
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
import com.skiapp.engine.Progress
import com.skiapp.engine.Purchases
import com.skiapp.engine.Weather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SaveCodecTest {
    @Test
    fun `guardar y cargar devuelve la misma partida`() {
        var s = GameEngine.newGame(123L).copy(money = 1e6, taps = 77, reputation = 3.7)
        s = GameEngine.buyGenerator(s, "taquillero", BuyMode.TEN)!!
        s = GameEngine.buyLift(s, "prado")!!
        s = s.copy(upgrades = setOf("tpv"), revealed = s.revealed + "tab:lifts")
        assertEquals(s, SaveCodec.decode(SaveCodec.encode(s)))
    }

    @Test
    fun `ignora campos desconocidos y rellena los que faltan`() {
        val s = SaveCodec.decode("""{"version":1,"money":42.0,"campoDelFuturo":true}""")!!
        assertEquals(42.0, s.money, 0.0)
        assertEquals(1, s.liftLevel("debutantes"))
        assertEquals(GameState.CURRENT_VERSION, s.version)
    }

    @Test
    fun `una partida de la version 1 se carga entera en la primera estacion`() {
        // Guardado real de la v0.1 (formato 1): sin «progress».
        val v1 = """{"version":1,"money":64000.0,"totalEarned":150000.0,"totalSkiers":21000.5,"taps":700,""" +
            """"playSeconds":1500.0,"reputation":4.4,"zone":2,"generators":{"taquillero":20,"cartel":10},""" +
            """"services":{"cafeteria":10,"alquiler":2},"lifts":{"debutantes":4,"prado":4},""" +
            """"slopes":{"conejo":6,"ardilla":5,"prado":5,"mirador":4},"upgrades":["tpv","engrase"],""" +
            """"revealed":["gen:taquillero","gen:cartel","tab:lifts","tab:slopes","zone:2"],""" +
            """"lastSeenEpochMs":1700000000000,"vibration":false}"""
        val s = SaveCodec.decode(v1)!!
        assertEquals(GameState.CURRENT_VERSION, s.version)
        assertEquals(64_000.0, s.money, 0.0)
        assertEquals(150_000.0, s.totalEarned, 0.0)
        assertEquals(700L, s.taps)
        assertEquals(2, s.zone)
        assertEquals(mapOf("taquillero" to 20, "cartel" to 10), s.generators)
        assertEquals(mapOf("debutantes" to 4, "prado" to 4), s.lifts)
        assertEquals(setOf("tpv", "engrase"), s.upgrades)
        assertEquals(1_700_000_000_000L, s.lastSeenEpochMs)
        assertEquals(false, s.vibration)
        // Los ajustes nuevos llegan con su valor por defecto: aviso encendido y permiso sin pedir,
        // y la música y los efectos encendidos.
        assertEquals(true, s.notifyFull)
        assertEquals(false, s.notifyAsked)
        assertEquals(true, s.music)
        assertEquals(true, s.effects)
        // Sigue en la primera estación, en su primera temporada y sin Cristales.
        assertEquals(1, s.progress.station)
        assertEquals(0, s.progress.seasons)
        assertEquals(0L, s.progress.crystalsEarned)
        // Las estadísticas de toda la partida son las de esa temporada.
        assertEquals(150_000.0, s.lifetimeEarned, 0.0)
        // Y al volver a guardar ya es una partida v2 idéntica.
        assertEquals(s, SaveCodec.decode(SaveCodec.encode(s)))
    }

    @Test
    fun `guarda y carga los ajustes de sonido`() {
        val s = GameEngine.newGame(5L).copy(music = false, effects = false)
        val back = SaveCodec.decode(SaveCodec.encode(s))!!
        assertEquals(false, back.music)
        assertEquals(false, back.effects)
        // Una partida guardada antes del sonido, ya en el formato actual, los trae encendidos.
        val old = SaveCodec.decode("""{"version":${GameState.CURRENT_VERSION},"money":1.0,"vibration":false}""")!!
        assertEquals(true, old.music)
        assertEquals(true, old.effects)
        assertEquals(false, old.vibration)
    }

    @Test
    fun `guarda y carga el progreso entre temporadas`() {
        val s = GameEngine.newGame(5L).copy(
            progress = Progress(station = 1, seasons = 3, crystals = 12, crystalsEarned = 75, perks = setOf("capital", "plantilla"),
                records = mapOf("1:2" to 600.0, "1:3" to 2400.0), achievements = setOf("taquillero", "cumbre"),
                achievementsSeen = 1, pastEarned = 1e14, pastTaps = 9_000, turboSeconds = 5_400.5),
            weather = Weather(nextCloudIn = 321.5, cloudLeft = 0.0, snowLeft = 42.0),
        )
        assertEquals(s, SaveCodec.decode(SaveCodec.encode(s)))
    }

    @Test
    fun `guarda y carga una partida en la Gran Estacion`() {
        val s = GameEngine.newGame(5L).copy(
            zone = 4, money = 3e15, lifts = mapOf("valle" to 9, "teleferico" to 2), slopes = mapOf("corzo" to 7, "parque" to 3),
            generators = mapOf("ave" to 4), services = mapOf("helisqui" to 1), upgrades = setOf("forfait_picos"),
            progress = Progress(station = 2, seasons = 6, crystals = 40, crystalsEarned = 200, perks = setOf("capital"),
                records = mapOf("1:3" to 2_400.0, "2:4" to 8_000.0)),
        )
        val back = SaveCodec.decode(SaveCodec.encode(s))!!
        assertEquals(s, back)
        assertEquals(Stations.great, back.station)
    }

    @Test
    fun `una estacion que no existe se corrige y la zona se ajusta a la estacion`() {
        val s = SaveCodec.decode("""{"zone":9,"progress":{"station":7,"crystals":5,"crystalsEarned":5}}""")!!
        assertEquals(Stations.all.last().id, s.progress.station)
        assertEquals(Stations.all.last().lastZone, s.zone)
        val first = SaveCodec.decode("""{"zone":4,"progress":{"station":0}}""")!!
        assertEquals(1, first.progress.station)
        assertEquals(3, first.zone)
    }

    @Test
    fun `texto corrupto no rompe nada`() {
        assertNull(SaveCodec.decode("no es json"))
    }

    @Test
    fun `sanea valores imposibles`() {
        val s = SaveCodec.decode("""{"money":NaN,"zone":9,"progress":{"crystals":50,"crystalsEarned":20}}""")!!
        assertEquals(0.0, s.money, 0.0)
        assertEquals(3, s.zone)
        assertEquals(20L, s.progress.crystals)
        // Una nevada eterna o una nube que no llega nunca vuelven a la calma.
        assertEquals(Weather(), SaveCodec.decode("""{"weather":{"snowLeft":1e9}}""")!!.weather)
        assertEquals(Weather(), SaveCodec.decode("""{"weather":{"nextCloudIn":NaN}}""")!!.weather)
        assertEquals(Weather(), SaveCodec.decode("""{"weather":{"cloudLeft":-5}}""")!!.weather)
        val fine = Weather(nextCloudIn = 0.0, cloudLeft = 12.0, snowLeft = 30.0)
        assertEquals(fine, SaveCodec.decode(SaveCodec.encode(GameEngine.newGame().copy(weather = fine)))!!.weather)
    }

    @Test
    fun `guarda y carga lo comprado sin recortar los Cristales comprados`() {
        val s = GameEngine.newGame().copy(
            progress = Progress(crystals = 230, crystalsEarned = 30),
            purchases = Purchases(doubleIncome = true, crystalsBought = 200, tokens = setOf("a", "b"), offerDay = 20_000),
        )
        assertEquals(s, SaveCodec.decode(SaveCodec.encode(s)))
        // Más de lo ganado y lo comprado juntos sí es imposible: se recorta a la suma.
        val odd = SaveCodec.decode("""{"progress":{"crystals":500,"crystalsEarned":30},"purchases":{"crystalsBought":200}}""")!!
        assertEquals(230L, odd.progress.crystals)
        val negative = SaveCodec.decode("""{"purchases":{"crystalsBought":-5}}""")!!
        assertEquals(0L, negative.purchases.crystalsBought)
        // Una partida de antes de la tienda no ha comprado nada.
        assertEquals(Purchases(), SaveCodec.decode("""{"money":5.0}""")!!.purchases)
    }

    @Test
    fun `un Turbo imposible se recorta al tope o se quita`() {
        fun turbo(value: String) = SaveCodec.decode("""{"progress":{"turboSeconds":$value}}""")!!.progress.turboSeconds
        assertEquals(0.0, turbo("NaN"), 0.0)
        assertEquals(0.0, turbo("-5"), 0.0)
        assertEquals(Balance.TURBO_MAX_SECONDS, turbo("1e9"), 0.0)
        assertEquals(Balance.TURBO_MAX_SECONDS, turbo("Infinity"), 0.0)
        assertEquals(2_000.0, turbo("2000.0"), 0.0)
    }
}
