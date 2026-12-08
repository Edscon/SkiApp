package com.skiapp.render

import com.skiapp.engine.GameEngine
import com.skiapp.ui.GreatFixtures
import org.junit.Assert.assertEquals
import org.junit.Test

/** El destello al comprar (fase 4 de la mejora visual 2): solo lo nuevo, y se apaga a los 0,8 s. */
class FlashesTest {
    private val start = GameEngine.newGame()
    private val map = start.station.map
    private val geos = Geo.of(map)
    private val lift = geos.lifts.indexOfFirst { it.slot.id == map.startLift }
    private val slope = geos.slopes.indexOfFirst { it.slot.id == map.startSlope }

    private fun assertNone(f: Flashes, g: Geo, time: Float, exceptLift: Int = -1, exceptSlope: Int = -1) {
        for (i in g.lifts.indices) if (i != exceptLift) assertEquals("remonte $i", -1f, f.lift(i, time), 0f)
        for (j in g.slopes.indices) if (j != exceptSlope) assertEquals("pista $j", -1f, f.slope(j, time), 0f)
    }

    @Test
    fun `lo que ya hay al abrir el juego no destella`() {
        val f = Flashes()
        f.update(GreatFixtures.picos, Geo.of(GreatFixtures.picos.station.map), 100f)
        assertNone(f, Geo.of(GreatFixtures.picos.station.map), 100f)
    }

    @Test
    fun `comprar o mejorar destella 0,8 s y se apaga`() {
        val f = Flashes()
        f.update(start, geos, 10f)
        // Se mejora el remonte del inicio: destella él solo.
        val better = start.copy(lifts = start.lifts + (map.startLift to 2))
        f.update(better, geos, 11f)
        assertEquals(0f, f.lift(lift, 11f), 1e-6f)
        assertEquals(0.5f, f.lift(lift, 11.4f), 1e-4f)
        assertEquals(-1f, f.lift(lift, 11f + Flashes.SECONDS + 0.01f), 0f)
        assertNone(f, geos, 11f, exceptLift = lift)
        // Se construye otra pista: destella ella, desde que se compra.
        val other = geos.slopes.indexOfFirst { it.slot.id != map.startSlope && it.slot.zone == 1 }
        val built = better.copy(slopes = better.slopes + (geos.slopes[other].slot.id to 1))
        f.update(built, geos, 12f)
        assertEquals(0f, f.slope(other, 12f), 1e-6f)
        assertEquals(-1f, f.slope(slope, 12f), 0f)
        // Sin más compras, el destello sigue su curso y acaba.
        f.update(built, geos, 12.4f)
        assertEquals(0.5f, f.slope(other, 12.4f), 1e-4f)
        assertNone(f, geos, 13f)
    }

    @Test
    fun `bajar de nivel o cambiar de estacion no destella`() {
        val f = Flashes()
        f.update(start.copy(lifts = start.lifts + (map.startLift to 5)), geos, 1f)
        // Una temporada nueva: todo vuelve a empezar.
        f.update(start, geos, 2f)
        assertNone(f, geos, 2f)
        // La Gran Estación, con lo que ya tiene: nada es nuevo.
        val great = GreatFixtures.valle
        val greatGeos = Geo.of(great.station.map)
        f.update(great, greatGeos, 3f)
        assertNone(f, greatGeos, 3f)
    }
}
