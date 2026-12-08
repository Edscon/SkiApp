package com.skiapp.render

import android.graphics.Bitmap
import android.graphics.RenderNode
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.skiapp.data.Stations
import com.skiapp.engine.Economy
import com.skiapp.ui.ContentNames
import com.skiapp.ui.GreatFixtures
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.lang.management.ManagementFactory
import java.util.Locale

/**
 * Lo que cuesta un frame de la montaña, medido en la JVM con la estación más grande (la Gran
 * Estación con los Picos), en el lienzo que tiene en un móvil de 392×850 dp (392×425 dp, a 2x):
 *
 * - `sim.step`: un paso de los puntos.
 * - `renderer.draw`, grabado: lo que hace el hilo principal en cada frame (en el móvil, lo que mide
 *   la traza «renderer.draw»), en un `RenderNode` como el de Compose.
 * - `renderer.draw`, pintado: además, los píxeles, en un bitmap y en la CPU. En el móvil los pinta
 *   la GPU en otro hilo; sirve para comparar un dibujo con otro.
 * - Los bytes que se crean en cada frame, con el contador de la JVM (`ThreadMXBean`). En
 *   renderer.draw salen unos 65 por icono de edificio: los crea el `VectorPainter` de Compose al
 *   pintarlo, no el renderer.
 *
 * De los tiempos se queda la mejor de [ROUNDS] rondas; de los bytes, la peor. Se imprime y se apunta
 * en el README; no compara tiempos, que varían con la máquina. Solo con
 * `./gradlew test -PuiTests`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w392dp-h850dp-xhdpi")
class RenderCostTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `lo que cuesta un frame de la montana, medido`() {
        // Los iconos de verdad: los crea Compose, como en MountainView.
        var icons: SceneIcons? = null
        compose.setContent {
            val ticket = rememberVectorPainter(Icons.Filled.ConfirmationNumber)
            val lock = rememberVectorPainter(Icons.Filled.Lock)
            val unlock = rememberVectorPainter(Icons.Filled.LockOpen)
            val services = Stations.all.flatMap { it.services }.distinctBy { it.id }
                .associate { it.id to rememberVectorPainter(ContentNames.serviceIcon(it.id)) }
            icons = SceneIcons(ticket, lock, unlock, services)
        }
        compose.waitForIdle()
        val cost = measure(icons!!)
        println(cost)
        assertTrue(cost.dots > 0)
    }

    class Cost(
        val dots: Int,
        val stepUs: Double,
        val recordUs: Double,
        val rasterUs: Double,
        val stepBytes: Double,
        val drawBytes: Double,
    ) {
        override fun toString() = (
            "Un frame en la Gran Estación con los Picos (%d puntos): sim.step %.0f µs; renderer.draw grabado %.0f µs, " +
                "pintado %.0f µs; se crean %.0f bytes en sim.step y %.0f en renderer.draw grabado"
            ).format(Locale.ROOT, dots, stepUs, recordUs, rasterUs, stepBytes, drawBytes)
    }

    private fun measure(icons: SceneIcons): Cost {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val density = context.resources.displayMetrics.density
        val w = W_DP * density
        val h = H_DP * density
        val s = GreatFixtures.picos
        val station = s.station
        val eco = Economy.of(s)
        val cam = Camera(station.map, s.zone).apply { fit(w, h, density) }
        val wpd = density / cam.scale
        val sim = SkierSim(station).apply {
            sync(s, eco)
            prewarm(PREWARM, wpd)
        }
        val ui = SceneUi().apply {
            state = s
            this.eco = eco
            legend = { "● = ${it.toLong()} esquiadores" }
        }
        val floaters = Array(16) { Floater() }
        val renderer = MountainRenderer(density)
        val text = TextMeasurer(createFontFamilyResolver(context), Density(density), LayoutDirection.Ltr)
        val scope = CanvasDrawScope()
        val size = Size(w, h)
        val dpx = Density(density)
        val node = RenderNode("montaña").apply { setPosition(0, 0, w.toInt(), h.toInt()) }
        val threads = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        val me = Thread.currentThread().id
        // Solo la llamada a renderer.draw, como la traza de MountainView: el tiempo y los bytes.
        var recordNs = 0L
        var drawBytes = 0L
        fun record() {
            val canvas = node.beginRecording()
            scope.draw(dpx, LayoutDirection.Ltr, Canvas(canvas), size) {
                val b0 = threads.getThreadAllocatedBytes(me)
                val t0 = System.nanoTime()
                renderer.draw(this, cam, sim, ui, icons, text, floaters)
                recordNs += System.nanoTime() - t0
                drawBytes += threads.getThreadAllocatedBytes(me) - b0
            }
            node.endRecording()
        }
        val bitmap = Bitmap.createBitmap(w.toInt(), h.toInt(), Bitmap.Config.ARGB_8888)
        val raster = Canvas(android.graphics.Canvas(bitmap))
        fun paint() {
            scope.draw(dpx, LayoutDirection.Ltr, raster, size) {
                renderer.draw(this, cam, sim, ui, icons, text, floaters)
            }
        }
        val dt = 1f / 60f
        // Calentamiento: el JIT, los textos medidos y los trazos ya creados.
        repeat(WARMUP) {
            sim.step(dt, wpd)
            record()
            paint()
        }
        // Varias rondas: de cada medida se queda la mejor, la que menos ruido de la máquina lleva.
        var best: Cost? = null
        repeat(ROUNDS) {
            recordNs = 0L
            drawBytes = 0L
            var stepNs = 0L
            var rasterNs = 0L
            var stepBytes = 0L
            repeat(FRAMES) {
                val b0 = threads.getThreadAllocatedBytes(me)
                var t0 = System.nanoTime()
                sim.step(dt, wpd)
                stepNs += System.nanoTime() - t0
                stepBytes += threads.getThreadAllocatedBytes(me) - b0
                record()
                t0 = System.nanoTime()
                paint()
                rasterNs += System.nanoTime() - t0
            }
            val round = Cost(
                dots = sim.activeDots,
                stepUs = stepNs / 1e3 / FRAMES,
                recordUs = recordNs / 1e3 / FRAMES,
                rasterUs = rasterNs / 1e3 / FRAMES,
                stepBytes = stepBytes.toDouble() / FRAMES,
                drawBytes = drawBytes.toDouble() / FRAMES,
            )
            best = best?.let {
                Cost(
                    round.dots, minOf(it.stepUs, round.stepUs), minOf(it.recordUs, round.recordUs),
                    minOf(it.rasterUs, round.rasterUs), maxOf(it.stepBytes, round.stepBytes), maxOf(it.drawBytes, round.drawBytes),
                )
            } ?: round
        }
        return best!!
    }

    private companion object {
        /** La montaña en un móvil de 392×850 dp, entre el HUD y el panel (dp). */
        const val W_DP = 392f
        const val H_DP = 425f
        const val PREWARM = 150f
        const val WARMUP = 120
        const val ROUNDS = 3
        const val FRAMES = 200
    }
}
