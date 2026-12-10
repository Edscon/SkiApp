package com.skiapp.render

import com.skiapp.data.Balance
import com.skiapp.data.Difficulty
import com.skiapp.data.StationDef
import com.skiapp.data.Stations
import com.skiapp.engine.Bottleneck
import com.skiapp.engine.Economy
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
import com.skiapp.engine.Generators
import com.skiapp.engine.Lifts
import com.skiapp.engine.Slopes
import com.skiapp.ui.GreatFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * La simulación visual debe contar lo mismo que la economía (la cola ES el indicador) y, a la vez,
 * verse bien: ningún esquiador salta, atraviesa la montaña o un edificio, flota fuera de pistas y
 * remontes ni se hunde ([DotRules]).
 */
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

    /**
     * La cola (sin los que ya esperan en el pie del cable para subir), de media durante los
     * [seconds] segundos siguientes.
     */
    private fun visibleQueue(sim: SkierSim, s: GameState, seconds: Int): Double {
        sim.sync(s, Economy.of(s))
        var sum = 0.0
        val steps = seconds * 20
        repeat(steps) {
            sim.step(0.05f, wpd)
            sum += maxOf(0, sim.queueLen[cinta] - sim.boardSlots(cinta))
        }
        return sum / steps
    }

    @Test
    fun `las eses no salen de la cinta y son mas cortas en las negras`() {
        // Carril y eses juntos nunca pasan del 90 % del medio ancho, en ninguna dificultad, con
        // cualquier carril, fase, ritmo y punto de la bajada (DotRules lo mira además en la pista).
        for (d in Difficulty.entries) {
            var max = 0f
            for (lane in listOf(-1f, -0.5f, 0f, 0.5f, 1f)) for (k in 0..400) {
                val sw = SkierSim.swing(d, lane, phase = k * 0.37f, sDp = k * 1.3f, turnMul = 0.85f + (k % 7) * 0.05f)
                max = maxOf(max, kotlin.math.abs(sw))
            }
            assertTrue("$d: llega a $max del medio ancho", max <= SkierSim.SWING_SHARE + 1e-4f)
        }
        // Anchas y lentas en las verdes, cortas en las negras.
        val order = listOf(Difficulty.GREEN, Difficulty.BLUE, Difficulty.RED, Difficulty.BLACK)
        for ((a, b) in order.zipWithNext()) {
            assertTrue("$a antes que $b", SkierSim.turnDp(a) > SkierSim.turnDp(b))
            assertTrue("$a antes que $b", SkierSim.turnShare(a) >= SkierSim.turnShare(b))
        }
    }

    @Test
    fun `la cola crece con cuello de botella y se vacia al mejorar el remonte`() {
        val saturated = cola
        assertEquals(Bottleneck.LIFTS, Economy.of(saturated).bottleneck)
        val sim = SkierSim(Stations.first)
        run(sim, saturated, 160)
        val before = visibleQueue(sim, saturated, 20)
        assertTrue("cola larga: $before", before >= 10)
        assertTrue("hay puntos naranjas", waitingAtLeast(sim, SkierSim.PATIENCE_ORANGE) > 0)

        // Telesilla de 2 (60 esq/min): los remontes dejan de ser el cuello de botella.
        val upgraded = saturated.copy(lifts = mapOf("debutantes" to 3))
        assertTrue(Economy.of(upgraded).liftCapacity > Economy.of(upgraded).demand)
        run(sim, upgraded, 20)
        val after = visibleQueue(sim, upgraded, 20)
        assertTrue("la cola baja: $before → $after", after <= before / 3)
    }

    @Test
    fun `sin cuello de botella no hay cola`() {
        val fluid = fluida
        assertEquals(Bottleneck.NONE, Economy.of(fluid).bottleneck)
        val sim = SkierSim(Stations.first)
        run(sim, fluid, 160)
        val queue = visibleQueue(sim, fluid, 20)
        assertTrue("cola corta: $queue", queue <= 1.5)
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

    // ------------------------------------------------------------------ Esquiadores sin bugs

    /** Una situación de juego: una partida y, opcionalmente, compras a mitad de la simulación. */
    private class Scene(
        val name: String,
        val station: StationDef,
        val start: GameState,
        /** (segundo, partida nueva): compras, mejoras o una zona abierta (con su zoom). */
        val changes: List<Pair<Float, GameState>> = emptyList(),
    )

    /**
     * Lo que se ha visto al simularla (medias por frame): esquiadores bajando, puntos visibles y
     * tapados, la cola más larga y la parte de las pistas abiertas con alguien bajando.
     */
    private class Seen(
        val rules: DotRules,
        val skiing: Double,
        val visible: Double,
        val hidden: Double,
        val maxQueue: Int,
        val slopesWithSkiers: Double,
    )

    /**
     * Simula [seconds] segundos a 60 fps como `MountainView` (sync, cámara, step), después de un
     * precalentamiento, y comprueba las reglas en cada paso.
     */
    private fun simulate(scene: Scene, seconds: Float = 120f): Seen {
        val sim = SkierSim(scene.station)
        var s = scene.start
        val cam = Camera(scene.station.map, s.zone)
        cam.fit(W, H)
        sim.sync(s, Economy.of(s))
        sim.prewarm(PREWARM, 1f / cam.scale)
        val rules = DotRules(scene.station)
        val dt = 1f / 60f
        var t = 0f
        var next = 0
        var skiing = 0L
        var visible = 0L
        var hidden = 0L
        var frames = 0
        var maxQueue = 0
        var withSkiers = 0.0
        val onSlope = BooleanArray(scene.station.map.slopes.size)
        while (t < seconds) {
            if (next < scene.changes.size && t >= scene.changes[next].first) s = scene.changes[next++].second
            sim.sync(s, Economy.of(s))
            cam.target(s.zone)
            cam.update(dt)
            cam.fit(W, H)
            sim.step(dt, 1f / cam.scale)
            rules.check(sim, s, dt, cam, W, H)
            onSlope.fill(false)
            for (d in 0 until SkierSim.N) {
                val st = sim.state[d]
                if (st == SkierSim.FREE) continue
                if (sim.alpha[d] > 0f) visible++ else hidden++
                if (st == SkierSim.SKI) {
                    skiing++
                    if (sim.alpha[d] > 0f) onSlope[sim.slopeOf[d]] = true
                }
            }
            val open = scene.station.map.slopes.count { s.slopeLevel(it.id) > 0 }
            if (open > 0) withSkiers += onSlope.count { it } / open.toDouble()
            for (q in sim.queueLen) maxQueue = maxOf(maxQueue, q)
            frames++
            t += dt
        }
        return Seen(
            rules, skiing / frames.toDouble(), visible / frames.toDouble(), hidden / frames.toDouble(), maxQueue,
            withSkiers / frames,
        )
    }

    /**
     * Comprueba las reglas en [scene] y, con [minSlopesWithSkiers], que esa parte de las pistas
     * abiertas tiene alguien bajando (de media).
     */
    private fun assertRules(scene: Scene, minSlopesWithSkiers: Double = 0.0) {
        val seen = simulate(scene)
        println(
            "${scene.name}: esquiando ${"%.0f".format(seen.skiing)} de ${"%.0f".format(seen.visible)} visibles " +
                "(${"%.0f".format(seen.hidden)} ocultos), cola máx. ${seen.maxQueue}, " +
                "pistas con esquiadores ${"%.0f".format(seen.slopesWithSkiers * 100)} %\n${seen.rules.report()}",
        )
        assertTrue("${scene.name}: ${seen.rules.report()}", seen.rules.failures.isEmpty())
        assertTrue(
            "${scene.name}: pistas con esquiadores ${"%.2f".format(seen.slopesWithSkiers)} < $minSlopesWithSkiers",
            seen.slopesWithSkiers >= minSlopesWithSkiers,
        )
    }

    @Test
    fun `primera estacion zona 1 sin cuello de botella`() =
        assertRules(Scene("zona 1 fluida", Stations.first, fluida))

    @Test
    fun `primera estacion zona 1 con cuello de botella en los remontes`() =
        assertRules(Scene("zona 1 con cola", Stations.first, cola))

    @Test
    fun `primera estacion zona 1 con cuello de botella en las pistas`() {
        assertEquals(Bottleneck.SLOPES, Economy.of(pistasLlenas).bottleneck)
        assertRules(Scene("zona 1, pistas llenas", Stations.first, pistasLlenas))
    }

    @Test
    fun `primera estacion zona media`() = assertRules(Scene("zona media", Stations.first, zonaMedia))

    @Test
    fun `primera estacion con la cumbre`() = assertRules(Scene("cumbre", Stations.first, cumbre))

    // En la Gran Estación las pistas se ven con esquiadores: más de la mitad de las abiertas tiene
    // a alguien bajando en cada momento, también con los remontes como cuello de botella.

    @Test
    fun `gran estacion valle`() = assertRules(Scene("gran valle", Stations.great, GreatFixtures.valle), GREAT_SLOPES)

    @Test
    fun `gran estacion lagos`() = assertRules(Scene("gran lagos", Stations.great, GreatFixtures.lagos), GREAT_SLOPES)

    @Test
    fun `gran estacion glaciar`() = assertRules(Scene("gran glaciar", Stations.great, GreatFixtures.glaciar), GREAT_SLOPES)

    @Test
    fun `gran estacion picos`() = assertRules(Scene("gran picos", Stations.great, GreatFixtures.picos), GREAT_SLOPES)

    @Test
    fun `mejoras y una zona nueva a mitad de la simulacion`() {
        val chairs = cola.copy(lifts = mapOf("debutantes" to 3), slopes = mapOf("conejo" to 1, "ardilla" to 1))
        val middle = chairs.copy(
            zone = 2,
            lifts = chairs.lifts + mapOf("collado" to 1, "bosque" to 1, "prado" to 1),
            slopes = chairs.slopes + mapOf("pinar" to 1, "bosque" to 1, "prado" to 1),
        )
        val wider = middle.copy(slopes = middle.slopes.mapValues { it.value + 4 }, lifts = middle.lifts + ("debutantes" to 4))
        assertRules(Scene("mejoras a mitad", Stations.first, cola, listOf(30f to chairs, 60f to middle, 90f to wider)))
    }

    @Test
    fun `de telesilla a telecabina con gente subiendo`() {
        val v = GreatFixtures.valle
        val gondola = v.copy(lifts = v.lifts + ("valle" to 6))
        val tram = gondola.copy(lifts = gondola.lifts + mapOf("valle" to 7, "solana" to 6))
        assertRules(Scene("telesilla → telecabina", Stations.great, v, listOf(30f to gondola, 70f to tram)))
    }

    @Test
    fun `nodo de montana sin pista abierta`() {
        // No pasa jugando (construir un remonte abre su pista), pero la simulación no debe romperse.
        val closed = cumbre.copy(slopes = cumbre.slopes + mapOf("cumbre" to 0, "aguila" to 0))
        assertRules(Scene("cumbre sin bajada", Stations.first, closed))
    }

    // ------------------------------------------------------------------ Por todas las pistas

    /**
     * Lo que baja cada pista abierta frente a lo que le toca por su capacidad (1 = justo su parte de
     * las bajadas), simulando [seconds] s a 60 fps con la cámara de su zona.
     */
    private fun runsPerCapacity(station: StationDef, s: GameState, seconds: Float = 300f): Map<String, Double> {
        val sim = SkierSim(station)
        val cam = Camera(station.map, s.zone)
        cam.fit(W, H)
        val eco = Economy.of(s)
        sim.sync(s, eco)
        sim.prewarm(PREWARM, 1f / cam.scale)
        val slopes = station.map.slopes
        val runs = LongArray(slopes.size)
        // La pista de cada punto en el paso anterior (-1: no esquía): cambiar de pista es una bajada más.
        val on = IntArray(SkierSim.N) { if (sim.state[it] == SkierSim.SKI) sim.slopeOf[it] else -1 }
        var t = 0f
        while (t < seconds) {
            sim.sync(s, eco)
            sim.step(1f / 60f, 1f / cam.scale)
            for (d in 0 until SkierSim.N) {
                val j = if (sim.state[d] == SkierSim.SKI) sim.slopeOf[d] else -1
                if (j >= 0 && j != on[d]) runs[j]++
                on[d] = j
            }
            t += 1f / 60f
        }
        val caps = slopes.map { Slopes.capacity(station, it, s.slopeLevel(it.id), eco.modifiers) }
        val allRuns = runs.sum().toDouble()
        val allCaps = caps.sum()
        return slopes.indices.filter { caps[it] > 0.0 }
            .associate { slopes[it].id to runs[it] / allRuns / (caps[it] / allCaps) }
    }

    /**
     * Todo comprado hasta donde llega el dinero infinito de la versión de pruebas (como con «Máx» en
     * cada cosa) y todas las zonas abiertas: las pistas acaban con mucha más capacidad que los remontes.
     */
    private fun allMaxed(base: GameState): GameState {
        val st = base.station
        fun bought(cost: (Int) -> Double): Int {
            var n = 0
            while (n < 10_000 && cost(n) <= Balance.INFINITE_MONEY) n++
            return n
        }
        return base.copy(
            zone = st.lastZone,
            generators = st.generators.associate { g -> g.id to bought { Generators.nextCost(g, it) } },
            lifts = st.map.lifts.associate { l -> l.id to bought { Lifts.nextCost(st, l, it) } },
            slopes = st.map.slopes.associate { p -> p.id to bought { Slopes.nextCost(st, p, it) } },
        )
    }

    @Test
    fun `las pistas de arriba tambien tienen esquiadores`() {
        // En una estación de montaña se elegía entre bajar y seguir subiendo comparando la capacidad
        // del remonte con la de cada pista, que crecen de forma muy distinta. Con todo al máximo, las
        // pistas tienen mucha más y casi nadie subía: a las de arriba no les llegaba ni una décima
        // parte de lo suyo. Ahora un remonte cuenta con la capacidad de las pistas a las que lleva.
        val maxed = listOf(
            Triple("primera", Stations.first, allMaxed(GameEngine.newGame())),
            Triple("gran", Stations.great, allMaxed(GreatFixtures.picos)),
        )
        for ((name, station, s) in maxed) {
            for ((id, share) in runsPerCapacity(station, s)) {
                assertTrue("$name, todo al máximo, $id: ${"%.2f".format(share)} de lo suyo", share >= 0.25)
            }
        }
        // Y al revés: en los Picos, el remonte del Pico Norte y el teleférico tienen mucha más
        // capacidad que las pistas que salen de su pie, y casi nadie bajaba por ellas.
        val picos = runsPerCapacity(Stations.great, GreatFixtures.picos)
        for (id in listOf("morrena", "norte", "corredor")) {
            assertTrue("picos, $id: ${"%.2f".format(picos.getValue(id))} de lo suyo", picos.getValue(id) >= 0.5)
        }
    }

    /**
     * Lo que cuesta, medido en la JVM con la estación más grande (la Gran Estación con los Picos):
     * el precalentamiento al abrir la app (150 s de simulación de golpe, como `MountainView`) y un
     * paso de frame. Se imprime y se apunta en el README; no compara tiempos, que varían con la
     * máquina. En un móvil se mide con la traza «prewarm» (ver «Rendimiento» en el README).
     */
    @Test
    fun `lo que cuesta el prewarm, medido`() {
        val station = Stations.great
        val s = GreatFixtures.picos
        val cam = Camera(station.map, s.zone)
        cam.fit(W, H)
        val wpd = 1f / cam.scale
        fun fresh() = SkierSim(station).apply { sync(s, Economy.of(s)) }
        repeat(3) { fresh().prewarm(APP_PREWARM, wpd) }
        val runs = 5
        var nanos = 0L
        repeat(runs) {
            val sim = fresh()
            val t0 = System.nanoTime()
            sim.prewarm(APP_PREWARM, wpd)
            nanos += System.nanoTime() - t0
        }
        val sim = fresh().apply { prewarm(APP_PREWARM, wpd) }
        val frames = 600
        val t1 = System.nanoTime()
        repeat(frames) { sim.step(1f / 60f, wpd) }
        val step = (System.nanoTime() - t1) / 1000.0 / frames
        println(
            "Prewarm de %.0f s en la Gran Estación con los Picos: %.0f ms; un paso de frame: %.0f µs; %d puntos"
                .format(java.util.Locale.ROOT, APP_PREWARM, nanos / 1e6 / runs, step, sim.activeDots),
        )
        assertTrue(sim.activeDots > 0)
    }

    private companion object {
        /** El precalentamiento de `MountainView` al abrir la app (s). */
        const val APP_PREWARM = 150f
        /** Lienzo de la montaña en un móvil (dp), como en las capturas. */
        const val W = 392f
        const val H = 420f
        const val PREWARM = 60f
        /** Parte de las pistas abiertas de la Gran Estación con alguien bajando (de media). */
        const val GREAT_SLOPES = 0.55

        val fluida: GameState = GameEngine.newGame().copy(generators = mapOf("taquillero" to 3))
        val cola: GameState = GameEngine.newGame().copy(generators = mapOf("taquillero" to 9, "cartel" to 1))
        /** Remontes de sobra y una sola pista verde: el cuello de botella son las pistas. */
        val pistasLlenas: GameState = GameEngine.newGame().copy(
            generators = mapOf("taquillero" to 25, "cartel" to 12),
            lifts = mapOf("debutantes" to 4),
            slopes = mapOf("conejo" to 1),
        )
        val zonaMedia: GameState = GameEngine.newGame().copy(
            zone = 2,
            generators = mapOf("taquillero" to 25, "cartel" to 12, "web" to 2),
            lifts = mapOf("debutantes" to 3, "prado" to 2, "collado" to 2, "bosque" to 1),
            slopes = mapOf("conejo" to 4, "ardilla" to 2, "prado" to 3, "mirador" to 1, "pinar" to 2, "collado" to 1, "bosque" to 1),
            services = mapOf("cafeteria" to 5, "alquiler" to 3),
            reputation = 4.0,
        )
        val cumbre: GameState = GameEngine.newGame().copy(
            zone = 3,
            generators = mapOf("taquillero" to 100, "cartel" to 100, "web" to 25, "autobus" to 10),
            lifts = mapOf("debutantes" to 6, "prado" to 5, "collado" to 5, "bosque" to 6, "cumbre" to 4, "glaciar" to 5),
            slopes = mapOf(
                "conejo" to 8, "ardilla" to 7, "prado" to 8, "mirador" to 7, "pinar" to 7, "collado" to 6,
                "bosque" to 7, "rebeco" to 6, "cumbre" to 6, "aguila" to 5, "glaciar" to 6, "diablo" to 5,
            ),
            services = mapOf("cafeteria" to 50, "alquiler" to 40, "escuela" to 30, "tienda" to 20, "restaurante" to 10),
            reputation = 4.5,
        )
    }
}
