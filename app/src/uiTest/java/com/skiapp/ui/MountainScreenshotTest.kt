package com.skiapp.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.skiapp.engine.Economy
import com.skiapp.engine.GameState
import com.skiapp.render.Camera
import com.skiapp.render.Layout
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

    private fun shot(situation: Situation) {
        val state = situation.state
        val name = "mountain_${situation.name}"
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
                    selection = situation.selection,
                    onTicketTap = { 0.0 },
                    onSelect = {},
                    modifier = Modifier.fillMaxSize(),
                    intro = situation.intro,
                )
            }
        }
        // Unos frames para que el bucle se asiente después del precalentamiento.
        repeat(situation.frames) { compose.mainClock.advanceTimeByFrame() }
        val then = situation.then
        if (then != null) {
            // Robolectric solo dibuja al capturar. En el móvil se dibuja en cada frame, y el renderer ve
            // lo que había antes del cambio y lo que hay justo después (el destello de una compra).
            compose.onRoot().captureToImage()
            current = then
            compose.mainClock.advanceTimeByFrame()
            compose.onRoot().captureToImage()
            repeat(situation.framesAfter) { compose.mainClock.advanceTimeByFrame() }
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
    fun inicio() = shot(MountainSituations.inicio)

    @Test
    fun colaEnLaCinta() = shot(MountainSituations.cola)

    @Test
    fun zonaMedia() = shot(MountainSituations.zonaMedia)

    @Test
    fun cumbre() = shot(MountainSituations.cumbre)

    @Test
    fun granEstacionLlegada() = shot(MountainSituations.granLlegada)

    @Test
    fun granEstacionValle() = shot(MountainSituations.granValle)

    @Test
    fun granEstacionLagos() = shot(MountainSituations.granLagos)

    @Test
    fun granEstacionPicos() = shot(MountainSituations.granPicos)

    @Test
    fun cuelloDeBotellaEnLasPistas() = shot(MountainSituations.pistasLlenas)

    @Test
    fun granEstacionGlaciar() = shot(MountainSituations.granGlaciar)

    /** El remonte del Valle pasa de telesilla a telecabina con gente subiendo. */
    @Test
    fun mejoraAMitad() = shot(MountainSituations.mejoraAMitad)

    /** Primer plano de la entrada del teleférico del Valle con su cola, en los Picos: la plaza entera y lo mismo encima. */
    @Test
    @Config(sdk = [35], qualifiers = "w392dp-h420dp-xxxhdpi")
    fun entradaDelTelefericoConCola() {
        val sit = MountainSituations.telefericoCola
        val s = sit.state
        val lift = s.station.map.lift("valle")
        shot(sit)
        closeUp(File(dir, "mountain_${sit.name}.png"), s, lift.bottom.x, s.station.map.plazaTop, 150f, 2f * Layout.PLAZA_DP)
    }
}
