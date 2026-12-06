package com.skiapp.render

import com.skiapp.data.Stations
import com.skiapp.engine.Bottleneck
import com.skiapp.engine.Economy
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** La simulación visual debe contar lo mismo que la economía: la cola ES el indicador. */
class SkierSimTest {
    /** Zoom de la zona 1 en un móvil (unidades de mapa por dp). */
    private val wpd = 1f / 740f
    private val cinta = 0 // «debutantes» es el primer remonte del mapa.

    private fun run(sim: SkierSim, s: GameState, seconds: Int) {
        sim.sync(s, Economy.of(s))
        repeat(seconds * 20) { sim.step(0.05f, wpd) }
    }

    private fun waitingAtLeast(sim: SkierSim, seconds: Float) =
        (0 until SkierSim.N).count { sim.state[it] == SkierSim.QUEUE && sim.wait[it] >= seconds }

    @Test
    fun `la cola crece con cuello de botella y se vacia al mejorar el remonte`() {
        val saturated = GameEngine.newGame().copy(generators = mapOf("taquillero" to 9, "cartel" to 1))
        assertEquals(Bottleneck.LIFTS, Economy.of(saturated).bottleneck)
        val sim = SkierSim(Stations.first)
        run(sim, saturated, 180)
        val before = sim.queueLen[cinta]
        assertTrue("cola larga: $before", before >= 12)
        assertTrue("hay puntos naranjas", waitingAtLeast(sim, SkierSim.PATIENCE_ORANGE) > 0)

        // Telesilla de 2 (60 esq/min): los remontes dejan de ser el cuello de botella.
        val upgraded = saturated.copy(lifts = mapOf("debutantes" to 3))
        assertTrue(Economy.of(upgraded).liftCapacity > Economy.of(upgraded).demand)
        run(sim, upgraded, 40)
        assertTrue("la cola baja: $before → ${sim.queueLen[cinta]}", sim.queueLen[cinta] <= before / 3)
    }

    @Test
    fun `sin cuello de botella no hay cola`() {
        val fluid = GameEngine.newGame().copy(generators = mapOf("taquillero" to 3))
        assertEquals(Bottleneck.NONE, Economy.of(fluid).bottleneck)
        val sim = SkierSim(Stations.first)
        run(sim, fluid, 180)
        assertTrue("cola corta: ${sim.queueLen[cinta]}", sim.queueLen[cinta] <= 3)
        assertEquals(0, waitingAtLeast(sim, SkierSim.PATIENCE_ORANGE))
    }

    @Test
    fun `nunca hay mas puntos que el pool y la escala sube con la afluencia`() {
        val huge = GameEngine.newGame().copy(
            zone = 3,
            generators = mapOf("taquillero" to 100, "cartel" to 100, "web" to 100, "autobus" to 100, "agencia" to 100),
            lifts = mapOf("debutantes" to 6, "prado" to 5, "collado" to 5, "bosque" to 5, "cumbre" to 4, "glaciar" to 4),
            slopes = mapOf(
                "conejo" to 8, "ardilla" to 8, "prado" to 8, "mirador" to 8, "pinar" to 8, "collado" to 8,
                "bosque" to 8, "rebeco" to 8, "cumbre" to 8, "aguila" to 8, "glaciar" to 8, "diablo" to 8,
            ),
        )
        val sim = SkierSim(Stations.first)
        run(sim, huge, 150)
        assertTrue(sim.scale > 1.0)
        assertTrue(sim.activeDots <= SkierSim.N)
    }
}
