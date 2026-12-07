package com.skiapp.engine

import com.skiapp.data.Balance
import com.skiapp.data.Difficulty
import com.skiapp.data.GreatMountain
import com.skiapp.data.Stations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** La Gran Estación: estrenarla, qué se conserva y que el motor usa sus tablas. */
class GreatStationTest {
    private val fresh = GameEngine.newGame(1_000L)

    /** Primera estación en la Cumbre, con lo justo para estrenar la Gran Estación al cerrar. */
    private val summit = fresh.copy(
        money = 5e9, totalEarned = 4e13, playSeconds = 9_000.0, zone = 3,
        generators = mapOf("taquillero" to 80),
        lifts = mapOf("debutantes" to 12, "cumbre" to 3),
        slopes = mapOf("conejo" to 20, "cumbre" to 4),
        upgrades = setOf("tpv"),
        revealed = setOf("gen:taquillero", "tab:lifts", "tab:slopes", "zone:2", "zone:3"),
        progress = Progress(
            seasons = 4, crystals = 20, crystalsEarned = Balance.GREAT_STATION_CRYSTALS,
            perks = setOf("capital", "telesilla"), records = mapOf("1:2" to 900.0, "1:3" to 2_400.0),
        ),
    )

    @Test
    fun `se puede estrenar con la ultima zona abierta y los Cristales ganados`() {
        assertSame(Stations.great, GameEngine.nextStation(summit))
        // Sin la última zona no se cierra la temporada, así que tampoco hay mudanza.
        assertNull(GameEngine.nextStation(summit.copy(zone = 2)))
        assertNull(GameEngine.closeSeason(summit.copy(zone = 2), 0L, moveOn = true))
        // Cuentan los Cristales de esta temporada: con los ganados antes, más los de ahora.
        val gained = GameEngine.seasonCrystals(summit)
        val justEnough = summit.copy(progress = summit.progress.copy(crystalsEarned = Balance.GREAT_STATION_CRYSTALS - gained))
        assertNotNull(GameEngine.nextStation(justEnough))
        val short = summit.copy(progress = summit.progress.copy(crystalsEarned = Balance.GREAT_STATION_CRYSTALS - gained - 1))
        assertNull(GameEngine.nextStation(short))
        assertNull(GameEngine.closeSeason(short, 0L, moveOn = true))
        // Sin mudarse, cerrar sigue siendo posible.
        assertNotNull(GameEngine.closeSeason(short, 0L))
    }

    @Test
    fun `al estrenarla se conserva lo permanente y se empieza de cero en el Valle`() {
        val gained = GameEngine.seasonCrystals(summit)
        val s = GameEngine.closeSeason(summit, 7_000L, moveOn = true)!!
        val p = s.progress
        assertEquals(Stations.great.id, p.station)
        assertSame(Stations.great, s.station)
        assertEquals(5, p.seasons)
        assertEquals(20 + gained, p.crystals)
        assertEquals(Balance.GREAT_STATION_CRYSTALS + gained, p.crystalsEarned)
        assertEquals(setOf("capital", "telesilla"), p.perks)
        // La primera estación queda en Progreso con sus récords.
        assertEquals(900.0, p.records.getValue("1:2"), 0.0)
        assertEquals(2_400.0, p.records.getValue("1:3"), 0.0)
        // La Gran Estación empieza de cero, con las ventajas que actúan al empezar.
        assertEquals(1, s.zone)
        assertEquals(50_000.0, s.money, 0.0)
        assertEquals(mapOf(GreatMountain.map.startLift to 3), s.lifts)
        assertEquals(mapOf(GreatMountain.map.startSlope to 1), s.slopes)
        assertTrue(s.generators.isEmpty() && s.upgrades.isEmpty())
        // Sus zonas se descubren de nuevo; las pestañas ya conocidas siguen a la vista.
        assertFalse(s.revealed.any { it.startsWith(Unlocks.ZONE_PREFIX) })
        assertTrue(s.isRevealed(Unlocks.TAB_LIFTS) && s.isRevealed(Unlocks.TAB_SLOPES))
    }

    @Test
    fun `en la Gran Estacion las temporadas siguen alli y no hay mas estaciones`() {
        val great = GameEngine.closeSeason(summit, 0L, moveOn = true)!!
        val top = great.copy(zone = Stations.great.lastZone, totalEarned = 1e18)
        assertTrue(GameEngine.canCloseSeason(top))
        assertNull(GameEngine.nextStation(top))
        assertNull(GameEngine.closeSeason(top, 0L, moveOn = true))
        val next = GameEngine.closeSeason(top, 0L)!!
        assertEquals(Stations.great.id, next.progress.station)
        assertEquals(1, next.zone)
        // La zona 3 ya no basta para cerrar: la última de la Gran Estación es la 4.
        assertFalse(GameEngine.canCloseSeason(great.copy(zone = 3)))
    }

    @Test
    fun `la Gran Estacion usa sus propias tablas`() {
        val s = GameEngine.closeSeason(summit, 0L, moveOn = true)!!.copy(zone = 4)
        val st = Stations.great
        // Precio de su zona 4 y contenido propio (generadores, servicios, mejoras).
        assertEquals(Balance.BASE_TICKET_PRICE * st.zone(4).priceMult, Economy.of(s).ticketPrice, 1e-9)
        val ave = st.generator("ave").baseCost
        assertTrue(GameEngine.buyGenerator(s.copy(money = ave), "ave", BuyMode.ONE) != null)
        assertNull(GameEngine.buyGenerator(fresh.copy(money = ave), "ave", BuyMode.ONE))
        assertTrue(GameEngine.serviceAvailable(s, "helisqui"))
        assertFalse(GameEngine.serviceAvailable(fresh.copy(zone = 3), "helisqui"))
        assertNotNull(st.upgrade("forfait_picos"))
        assertNull(Stations.first.upgrade("forfait_picos"))
        // El teleférico es el tipo que sigue a la telecabina; el de pico a pico empieza ya así.
        val tram = st.map.lift("teleferico")
        assertEquals("teleferico", Lifts.typeDef(st, Lifts.typeIndex(tram, 1)).id)
        assertEquals(0, Lifts.extra(st, Lifts.typeIndex(tram, 1)))
        assertEquals(1, Lifts.extra(st, Lifts.typeIndex(tram, 2)))
        assertEquals(Balance.teleferico.capacity * st.zone(4).capacityMult, Lifts.capacity(st, tram, 1, Modifiers()), 1e-6)
    }

    @Test
    fun `el snowpark es el quinto color de pista`() {
        val st = Stations.great
        val byColor = Difficulty.entries.associateWith { d -> st.map.slopes.first { it.difficulty == d }.id }
        val four = GameEngine.closeSeason(summit, 0L, moveOn = true)!!.copy(
            zone = 3, slopes = byColor.filterKeys { it != Difficulty.PARK }.values.associateWith { 1 },
        )
        val five = four.copy(slopes = four.slopes + (byColor.getValue(Difficulty.PARK) to 1))
        assertEquals(4, Economy.of(four).varietyColors)
        assertEquals(5, Economy.of(five).varietyColors)
        assertEquals(1.0 + Balance.VARIETY_BONUS[5], Economy.of(five).varietyMult, 1e-12)
        assertTrue(Preview.varietyGain(four, st.map.slope(byColor.getValue(Difficulty.PARK))) > 0.0)
    }
}
