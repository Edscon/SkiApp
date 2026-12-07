package com.skiapp.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.skiapp.engine.Economy
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
import com.skiapp.render.Camera
import com.skiapp.render.Layout
import com.skiapp.render.Selection
import com.skiapp.ui.theme.SkiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import javax.imageio.ImageIO

/**
 * Capturas de la montaña con Robolectric (gráficos nativos). Solo con `./gradlew test -PuiTests`.
 * Sirven para revisar a ojo el render sin emulador; se guardan en app/screenshots/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// Alto similar al que tendrá la montaña entre el HUD y el panel de compras.
@Config(sdk = [35], qualifiers = "w392dp-h420dp-xhdpi")
class MountainScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val dir = File(System.getProperty("skiapp.screenshotDir") ?: "build/screenshots").apply { mkdirs() }

    private fun shot(
        name: String,
        state: GameState,
        selection: Selection? = null,
        prewarm: Float = 150f,
        intro: Boolean = false,
        frames: Int = 40,
        /** Compra a mitad: tras [frames] frames la partida pasa a ser esta y se dejan otros [framesAfter]. */
        then: GameState? = null,
        framesAfter: Int = 0,
    ) {
        val eco = Economy.of(state)
        println(
            "$name: demanda=${eco.demand.toInt()} capacidad=${eco.capacity.toInt()} (remontes ${eco.liftCapacity.toInt()}, " +
                "pistas ${eco.slopeCapacity.toInt()}) ocupación=${"%.2f".format(eco.occupancy)} cuello=${eco.bottleneck}",
        )
        var current by mutableStateOf(state)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SkiTheme {
                MountainView(
                    state = current,
                    eco = Economy.of(current),
                    selection = selection,
                    onTicketTap = { 0.0 },
                    onSelect = {},
                    modifier = Modifier.fillMaxSize(),
                    prewarmSeconds = prewarm,
                    intro = intro,
                )
            }
        }
        // Unos frames para que el bucle se asiente después del precalentamiento.
        repeat(frames) { compose.mainClock.advanceTimeByFrame() }
        if (then != null) {
            current = then
            repeat(framesAfter) { compose.mainClock.advanceTimeByFrame() }
        }
        compose.onRoot().captureRoboImage(File(dir, "$name.png").path)
    }

    /**
     * Primer plano: recorta la captura alrededor del punto de mapa ([x], [y]) con un marco de
     * [wDp] × [hDp] dp. Se usa con una densidad alta para que el recorte se vea nítido.
     */
    private fun closeUp(file: File, state: GameState, x: Float, y: Float, wDp: Float, hDp: Float) {
        val image = ImageIO.read(file)
        val density = compose.density.density
        val cam = Camera(state.station.map, state.zone).apply { fit(image.width.toFloat(), image.height.toFloat(), density) }
        val w = (wDp * density).toInt()
        val h = (hDp * density).toInt()
        val left = (cam.sx(x) - w / 2f).toInt().coerceIn(0, image.width - w)
        val top = (cam.sy(y) - h / 2f).toInt().coerceIn(0, image.height - h)
        ImageIO.write(image.getSubimage(left, top, w, h), "png", file)
    }

    @Test
    fun inicio() = shot("mountain_01_inicio", GameEngine.newGame().copy(generators = mapOf("taquillero" to 2), taps = 40))

    @Test
    fun colaEnLaCinta() = shot(
        "mountain_02_cola",
        GameEngine.newGame().copy(generators = mapOf("taquillero" to 9, "cartel" to 1), reputation = 1.5),
    )

    @Test
    fun zonaMedia() = shot(
        "mountain_03_zona_media",
        GameEngine.newGame().copy(
            zone = 2,
            generators = mapOf("taquillero" to 25, "cartel" to 12, "web" to 2),
            lifts = mapOf("debutantes" to 3, "prado" to 2, "collado" to 2, "bosque" to 1),
            slopes = mapOf("conejo" to 4, "ardilla" to 2, "prado" to 3, "mirador" to 1, "pinar" to 2, "collado" to 1, "bosque" to 1),
            reputation = 4.0,
        ),
        selection = Selection.Slope("prado"),
    )

    @Test
    fun cumbre() = shot(
        "mountain_04_cumbre",
        GameEngine.newGame().copy(
            zone = 3,
            generators = mapOf("taquillero" to 100, "cartel" to 100, "web" to 25, "autobus" to 10),
            lifts = mapOf("debutantes" to 6, "prado" to 5, "collado" to 5, "bosque" to 6, "cumbre" to 4, "glaciar" to 5),
            slopes = mapOf(
                "conejo" to 8, "ardilla" to 7, "prado" to 8, "mirador" to 7, "pinar" to 7, "collado" to 6,
                "bosque" to 7, "rebeco" to 6, "cumbre" to 6, "aguila" to 5, "glaciar" to 6, "diablo" to 5,
            ),
            services = mapOf("cafeteria" to 50, "alquiler" to 40, "escuela" to 30, "tienda" to 20, "restaurante" to 10),
            reputation = 4.5,
        ),
    )

    @Test
    fun granEstacionLlegada() = shot("mountain_05_gran_llegada", GreatFixtures.valle, intro = true, frames = 78)

    @Test
    fun granEstacionValle() = shot("mountain_06_gran_valle", GreatFixtures.valle)

    @Test
    fun granEstacionLagos() = shot("mountain_07_gran_lagos", GreatFixtures.lagos, selection = Selection.Slope("parque"))

    @Test
    fun granEstacionPicos() = shot("mountain_08_gran_picos", GreatFixtures.picos, selection = Selection.Lift("teleferico"))

    @Test
    fun cuelloDeBotellaEnLasPistas() = shot(
        "mountain_09_pistas_llenas",
        GameEngine.newGame().copy(
            generators = mapOf("taquillero" to 25, "cartel" to 12),
            lifts = mapOf("debutantes" to 4),
            slopes = mapOf("conejo" to 1),
        ),
    )

    @Test
    fun granEstacionGlaciar() = shot("mountain_10_gran_glaciar", GreatFixtures.glaciar)

    /** El remonte del Valle pasa de telesilla a telecabina con gente subiendo. */
    @Test
    fun mejoraAMitad() {
        val v = GreatFixtures.valle
        shot("mountain_11_mejora_telecabina", v, then = v.copy(lifts = v.lifts + ("valle" to 6)), framesAfter = 60)
    }

    /** Primer plano de la entrada del teleférico del Valle con su cola, en los Picos: la plaza entera y lo mismo encima. */
    @Test
    @Config(sdk = [35], qualifiers = "w392dp-h420dp-xxxhdpi")
    fun entradaDelTelefericoConCola() {
        val s = GreatFixtures.picos
        val lift = s.station.map.lift("valle")
        shot("mountain_12_teleferico_cola", s)
        closeUp(File(dir, "mountain_12_teleferico_cola.png"), s, lift.bottom.x, s.station.map.plazaTop, 150f, 2f * Layout.PLAZA_DP)
    }
}
