package com.skiapp.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.skiapp.R
import com.skiapp.data.Stations
import com.skiapp.engine.Achievements
import com.skiapp.engine.BuyMode
import com.skiapp.engine.Economy
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
import com.skiapp.engine.Unlocks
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
import kotlin.math.roundToInt

/**
 * Las 12 situaciones de [MountainSituations], y un toque en la Taquilla, en la pantalla entera
 * (HUD, montaña y panel), al tamaño de un móvil: 392×850 dp, o el de `-Pscreen=w360dp-h640dp`
 * ([ScreenSizeRule]). De cada una guarda la pantalla (`movil_NN_nombre.png`) y solo la montaña
 * (`montana_NN_nombre.png`), del tamaño que tiene entre el HUD y el panel. Sirven para comparar el
 * dibujo antes y después de cambiarlo. Lo seleccionado no se dibuja: abriría su ficha encima de la
 * montaña. Solo con `-PuiTests`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w392dp-h850dp-xhdpi")
class PhoneShotsTest {

    @get:Rule(order = 0)
    val size = ScreenSizeRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val dir = File(System.getProperty("skiapp.screenshotDir") ?: "build/screenshots").apply { mkdirs() }
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    /** Una partida quieta: la pantalla se dibuja, pero no se compra nada. Un toque en la Taquilla da [income]. */
    private class StillGame(private val income: Double = 0.0) : GameActions {
        override fun tapTicket() = income
        override fun buyGenerator(id: String, mode: BuyMode) = false
        override fun buyService(id: String, mode: BuyMode) = false
        override fun buyLift(id: String) = false
        override fun buySlope(id: String, mode: BuyMode) = false
        override fun buyUpgrade(id: String) = false
        override fun unlockZone() = false
        override fun closeSeason(adBonus: Boolean) = false
        override fun moveToNextStation(adBonus: Boolean) = false
        override fun buyPerk(id: String) = false
        override fun markAchievementsSeen() = Unit
        override fun catchCloud() = false
        override fun grantTurbo() = false
        override fun doubleOffline() = false
        override fun setMusic(enabled: Boolean) = Unit
        override fun setEffects(enabled: Boolean) = Unit
        override fun setVibration(enabled: Boolean) = Unit
        override fun setNotify(enabled: Boolean) = Unit
        override fun markNotifyAsked() = Unit
        override fun setInfiniteMoney(enabled: Boolean) = Unit
        override fun resetGame() = Unit
        override fun dismissOffline() = Unit
        override fun dismissNotice() = Unit
        override fun dismissIntro() = Unit
        override fun dismissSummitTip() = Unit
    }

    /** Como tras un tick, y con los mensajes de inicio y de la Cumbre ya vistos: nada tapa la montaña. */
    private fun revealed(s: GameState): GameState {
        val eco = Economy.of(s)
        return Achievements.update(Unlocks.update(s, eco), eco).copy(introSeen = true, summitTipSeen = true)
    }

    /**
     * Dibuja [situation] y guarda la pantalla y la montaña con el nombre [name]. Justo antes de
     * capturar hace [last] (un toque, por ejemplo). Devuelve el fichero de la montaña.
     */
    private fun shot(
        situation: Situation,
        name: String = situation.name,
        game: GameActions = StillGame(),
        last: () -> Unit = {},
    ): File {
        var current by mutableStateOf(revealed(situation.state))
        val notice = if (situation.intro) {
            Notice.StationOpened(Stations.great.id, GameEngine.crystalBonus(current.progress.crystalsEarned))
        } else null
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SkiTheme {
                // Sin lo seleccionado: en la pantalla de verdad, abre su ficha encima de la montaña (el
                // halo se ve en MountainScreenshotTest).
                GameScreen(current, Economy.of(current), game, notice = notice)
            }
        }
        repeat(situation.frames) { compose.mainClock.advanceTimeByFrame() }
        val then = situation.then
        if (then != null) {
            // Robolectric solo dibuja al capturar. En el móvil se dibuja en cada frame, y el renderer ve
            // lo que había antes del cambio y lo que hay justo después (el destello de una compra).
            compose.onRoot().captureToImage()
            current = revealed(then)
            compose.mainClock.advanceTimeByFrame()
            compose.onRoot().captureToImage()
            repeat(situation.framesAfter) { compose.mainClock.advanceTimeByFrame() }
        }
        last()
        val phone = File(dir, "movil_$name.png")
        compose.onRoot().captureRoboImage(phone.path)
        // La montaña se recorta de la pantalla: con una ficha abierta (otra ventana), la captura del
        // nodo sería la de toda la pantalla, ficha incluida.
        val b = compose.onNodeWithContentDescription(context.getString(R.string.a11y_mountain)).fetchSemanticsNode().boundsInRoot
        val image = ImageIO.read(phone)
        val left = b.left.roundToInt().coerceIn(0, image.width - 1)
        val top = b.top.roundToInt().coerceIn(0, image.height - 1)
        val w = (b.right.roundToInt() - left).coerceAtMost(image.width - left)
        val h = (b.bottom.roundToInt() - top).coerceAtMost(image.height - top)
        val mountain = File(dir, "montana_$name.png")
        ImageIO.write(image.getSubimage(left, top, w, h), "png", mountain)
        return mountain
    }

    @Test
    fun inicio() {
        shot(MountainSituations.inicio)
    }

    @Test
    fun cola() {
        shot(MountainSituations.cola)
    }

    @Test
    fun zonaMedia() {
        shot(MountainSituations.zonaMedia)
    }

    @Test
    fun cumbre() {
        shot(MountainSituations.cumbre)
    }

    @Test
    fun granLlegada() {
        shot(MountainSituations.granLlegada)
    }

    @Test
    fun granValle() {
        shot(MountainSituations.granValle)
    }

    @Test
    fun granLagos() {
        shot(MountainSituations.granLagos)
    }

    @Test
    fun granPicos() {
        shot(MountainSituations.granPicos)
    }

    @Test
    fun pistasLlenas() {
        shot(MountainSituations.pistasLlenas)
    }

    @Test
    fun granGlaciar() {
        shot(MountainSituations.granGlaciar)
    }

    @Test
    fun mejoraAMitad() {
        shot(MountainSituations.mejoraAMitad)
    }

    /**
     * La entrada del teleférico del Valle con su cola: además de la montaña, un recorte de 150 dp de
     * ancho con la plaza entera y lo mismo encima (`zoom_12_teleferico_cola.png`, a la densidad de
     * la captura).
     */
    @Test
    fun telefericoCola() {
        val sit = MountainSituations.telefericoCola
        val file = shot(sit)
        val s = revealed(sit.state)
        val map = s.station.map
        val lift = map.lift("valle")
        val image = ImageIO.read(file)
        val density = compose.density.density
        val cam = Camera(map, s.zone).apply { fit(image.width.toFloat(), image.height.toFloat(), density) }
        val w = (150f * density).toInt().coerceAtMost(image.width)
        val h = (2f * Layout.PLAZA_DP * density).toInt().coerceAtMost(image.height)
        val left = (cam.sx(lift.bottom.x) - w / 2f).toInt().coerceIn(0, image.width - w)
        val top = (cam.sy(map.plazaTop) - h / 2f).toInt().coerceIn(0, image.height - h)
        ImageIO.write(image.getSubimage(left, top, w, h), "png", File(dir, "zoom_${sit.name}.png"))
    }

    /**
     * Un toque en la Taquilla de la primera partida: el «+5 €» sube sobre la plaza y la nieve, con
     * su contorno claro (`montana_13_toque_taquilla.png`).
     */
    @OptIn(ExperimentalTestApi::class)
    @Test
    fun toqueTaquilla() {
        shot(MountainSituations.inicio, name = "13_toque_taquilla", game = StillGame(income = 5.0)) {
            compose.onNodeWithContentDescription(context.getString(R.string.a11y_mountain))
                .performCustomAccessibilityActionWithLabel(context.getString(R.string.a11y_sell))
            // Una quinta parte de su vida: ya ha subido un poco y aún no se apaga.
            repeat(10) { compose.mainClock.advanceTimeByFrame() }
        }
    }
}
