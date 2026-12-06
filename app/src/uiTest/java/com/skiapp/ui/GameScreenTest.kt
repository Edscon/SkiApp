package com.skiapp.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.skiapp.R
import com.skiapp.engine.BuyMode
import com.skiapp.engine.Economy
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
import com.skiapp.engine.Unlocks
import com.skiapp.ui.theme.SkiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** La pantalla completa con un juego de prueba que usa el motor real. Solo con `-PuiTests`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w392dp-h850dp-xhdpi")
class GameScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val dir = File(System.getProperty("skiapp.screenshotDir") ?: "build/screenshots").apply { mkdirs() }
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    /** Juego en memoria: aplica las acciones con el motor y desvela lo que toque, como el ViewModel. */
    private class FakeGame(initial: GameState) : GameActions {
        var state by mutableStateOf(initial)

        override fun tapTicket(): Double {
            val r = GameEngine.tap(state)
            state = r.state
            return r.value
        }

        override fun buyGenerator(id: String, mode: BuyMode) = apply(GameEngine.buyGenerator(state, id, mode))
        override fun buyService(id: String, mode: BuyMode) = apply(GameEngine.buyService(state, id, mode))
        override fun buyLift(id: String) = apply(GameEngine.buyLift(state, id))
        override fun buySlope(id: String, mode: BuyMode) = apply(GameEngine.buySlope(state, id, mode))
        override fun buyUpgrade(id: String) = apply(GameEngine.buyUpgrade(state, id))
        override fun unlockZone() = apply(GameEngine.unlockZone(state))

        fun tick(seconds: Double) {
            repeat((seconds / 0.1).toInt()) { state = GameEngine.tick(state, 0.1) }
        }

        private fun apply(next: GameState?): Boolean {
            if (next == null) return false
            state = Unlocks.update(next, Economy.of(next))
            return true
        }
    }

    private fun revealed(s: GameState) = Unlocks.update(s, Economy.of(s))

    private fun show(game: FakeGame, tab: ShopTab = ShopTab.FLOW) {
        compose.setContent {
            SkiTheme { GameScreen(game.state, Economy.of(game.state), game, initialTab = tab) }
        }
    }

    private fun shot(name: String, game: FakeGame, tab: ShopTab = ShopTab.FLOW) {
        compose.mainClock.autoAdvance = false
        show(game, tab)
        repeat(40) { compose.mainClock.advanceTimeByFrame() }
        compose.onRoot().captureRoboImage(File(dir, "$name.png").path)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `primera vez solo se ofrece el Taquillero y la taquilla vende`() {
        val game = FakeGame(GameEngine.newGame())
        show(game)
        compose.onNodeWithText("Taquillero").assertExists()
        compose.onNodeWithText("Cartel en la carretera").assertDoesNotExist()
        compose.onNodeWithText("Remontes").assertDoesNotExist()

        val mountain = compose.onNodeWithContentDescription(context.getString(R.string.a11y_mountain))
        repeat(3) { mountain.performCustomAccessibilityActionWithLabel(context.getString(R.string.a11y_sell)) }
        assertEquals(15.0, game.state.money, 1e-9)
        compose.onNodeWithContentDescription(context.getString(R.string.hud_money_cd, "15 €")).assertExists()

        compose.onNodeWithText(context.getString(R.string.action_buy)).performClick()
        assertEquals(1, game.state.generatorCount("taquillero"))
        assertEquals(0.0, game.state.money, 1e-9)

        // Sin tocar nada, llegan esquiadores y entra dinero.
        game.tick(60.0)
        assertTrue(game.state.totalSkiers > 1.0)
        assertTrue(game.state.money > 0.0)
    }

    @Test
    fun capturaInicio() = shot("pantalla_01_inicio", FakeGame(GameEngine.newGame()))

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun capturaTrasVender() {
        val game = FakeGame(GameEngine.newGame())
        compose.mainClock.autoAdvance = false
        show(game)
        repeat(30) { compose.mainClock.advanceTimeByFrame() }
        val mountain = compose.onNodeWithContentDescription(context.getString(R.string.a11y_mountain))
        mountain.performCustomAccessibilityActionWithLabel(context.getString(R.string.a11y_sell))
        repeat(12) { compose.mainClock.advanceTimeByFrame() }
        mountain.performCustomAccessibilityActionWithLabel(context.getString(R.string.a11y_sell))
        repeat(6) { compose.mainClock.advanceTimeByFrame() }
        compose.onRoot().captureRoboImage(File(dir, "pantalla_01b_venta.png").path)
    }

    @Test
    fun capturaRemontes() = shot(
        "pantalla_02_remontes",
        FakeGame(
            revealed(
                GameEngine.newGame().copy(
                    money = 180.0, totalEarned = 420.0, taps = 60,
                    generators = mapOf("taquillero" to 6, "cartel" to 1),
                ),
            ),
        ),
        ShopTab.LIFTS,
    )

    @Test
    fun capturaPistas() = shot(
        "pantalla_03_pistas",
        FakeGame(
            revealed(
                GameEngine.newGame().copy(
                    zone = 2, money = 42_000.0, totalEarned = 260_000.0, taps = 900, reputation = 3.8,
                    generators = mapOf("taquillero" to 25, "cartel" to 12, "web" to 2),
                    lifts = mapOf("debutantes" to 3, "prado" to 2, "collado" to 2, "bosque" to 1),
                    slopes = mapOf("conejo" to 4, "ardilla" to 2, "prado" to 3, "mirador" to 1, "pinar" to 2, "collado" to 1, "bosque" to 1),
                    services = mapOf("cafeteria" to 12, "alquiler" to 3),
                ),
            ),
        ),
        ShopTab.SLOPES,
    )

    @Test
    fun capturaMejoras() = shot(
        "pantalla_04_mejoras",
        FakeGame(
            revealed(
                GameEngine.newGame().copy(
                    zone = 2, money = 95_000.0, totalEarned = 400_000.0, taps = 900, reputation = 4.2,
                    generators = mapOf("taquillero" to 25, "cartel" to 12, "web" to 2),
                    lifts = mapOf("debutantes" to 3, "prado" to 2, "collado" to 2, "bosque" to 1),
                    slopes = mapOf("conejo" to 4, "ardilla" to 2, "prado" to 3, "mirador" to 1, "pinar" to 2, "collado" to 1, "bosque" to 1),
                    services = mapOf("cafeteria" to 12, "alquiler" to 3),
                    upgrades = setOf("tpv", "uniformes", "engrase"),
                ),
            ),
        ),
        ShopTab.UPGRADES,
    )
}
