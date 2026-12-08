package com.skiapp.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.skiapp.R
import com.skiapp.data.LoadResult
import com.skiapp.data.SaveStore
import com.skiapp.data.Stations
import com.skiapp.engine.Fmt
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
import com.skiapp.ui.theme.SkiTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Prueba de humo de [GameRoute] con el ViewModel de verdad: lo que une la pantalla con el juego
 * (esperar a la partida guardada y pasar los avisos). Los demás tests de pantalla usan un juego
 * en memoria y no pasan por aquí. Solo con `./gradlew test -PuiTests`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w392dp-h850dp-xhdpi")
class GameRouteTest {

    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    /** Guardado en memoria que no devuelve la partida hasta que el test lo dice. */
    private class SlowStore(private val saved: GameState) : SaveStore {
        val release = CompletableDeferred<Unit>()
        override suspend fun load(): LoadResult {
            release.await()
            return LoadResult.Saved(saved)
        }
        override fun persist(state: GameState) = Unit
    }

    private fun mountain() = compose.onNodeWithContentDescription(context.getString(R.string.a11y_mountain))

    @Test
    fun laPantallaSaleAlCargarLaPartidaYEnsenaLosAvisos() {
        val store = SlowStore(GameEngine.newGame().copy(money = Stations.first.zone(2).unlockCost + 1_000.0, playSeconds = 1_500.0))
        // Sin onStart (lo llama MainActivity): el bucle de ticks no arranca y el test no puede colgarse.
        val vm = GameViewModel(store)
        compose.setContent { SkiTheme { GameRoute(vm) } }
        compose.waitForIdle()
        // Mientras se lee la partida, solo el cielo.
        mountain().assertDoesNotExist()

        store.release.complete(Unit)
        compose.waitForIdle()
        mountain().assertIsDisplayed()
        // Es una partida nueva: sale el mensaje de inicio.
        compose.onNodeWithText(context.getString(R.string.intro_goal)).assertIsDisplayed()

        // Abrir la Zona media avisa, y el aviso llega a la pantalla.
        compose.runOnIdle { assertTrue(vm.unlockZone()) }
        val zone = context.getString(ContentNames.zone(Stations.first, 2))
        compose.onNodeWithText(context.getString(R.string.notice_zone, zone, Fmt.duration(1_500.0))).assertIsDisplayed()
    }
}
