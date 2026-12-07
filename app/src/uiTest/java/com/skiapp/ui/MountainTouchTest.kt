package com.skiapp.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.skiapp.R
import com.skiapp.engine.Economy
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
import com.skiapp.render.Camera
import com.skiapp.render.MountainRenderer
import com.skiapp.render.Selection
import com.skiapp.ui.theme.SkiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.hypot

/**
 * Lo que se toca en la montaña mide al menos 48 dp: se toca justo dentro del borde de cada zona
 * (a 23 dp del centro de un edificio, de la línea de un remonte o del centro del cartel de zona).
 * Solo con `./gradlew test -PuiTests`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w392dp-h600dp-xhdpi")
class MountainTouchTest {

    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val selected = ArrayList<Selection>()
    private lateinit var state: GameState
    private lateinit var cam: Camera

    /** Justo dentro de una zona de 48 dp: a 23 dp de su centro. */
    private val edge get() = 23f * compose.density.density

    private fun mountain() = compose.onNodeWithContentDescription(context.getString(R.string.a11y_mountain))

    /** Pinta la montaña y prepara una cámara como la suya, para saber dónde cae cada cosa en pantalla. */
    private fun show(s: GameState) {
        state = s
        compose.setContent {
            SkiTheme {
                MountainView(s, Economy.of(s), null, { 0.0 }, { selected += it }, Modifier.fillMaxSize(), prewarmSeconds = 0f)
            }
        }
        compose.waitForIdle()
        // Robolectric no dibuja la vista por su cuenta, y la cámara y el cartel se colocan al dibujar.
        // En un móvil la montaña siempre se ha dibujado antes del primer toque.
        compose.onRoot().captureToImage()
        val size = mountain().fetchSemanticsNode().size
        cam = Camera(s.station.map, s.zone).apply { fit(size.width.toFloat(), size.height.toFloat(), compose.density.density) }
    }

    private fun tapAt(x: Float, y: Float): Selection? {
        selected.clear()
        mountain().performTouchInput { click(Offset(x, y)) }
        compose.waitForIdle()
        return selected.singleOrNull()
    }

    @Test
    fun losEdificiosSeTocanA24dpDeSuCentro() {
        show(GameEngine.newGame().copy(services = mapOf("cafeteria" to 1)))
        val c = MountainRenderer(compose.density.density).serviceCenter(cam, state.station.map, "cafeteria")!!
        val x = c.x
        val y = c.y
        // Por debajo queda el borde de la pantalla.
        for ((dx, dy) in listOf(-1f to 0f, 1f to 0f, 0f to -1f)) {
            assertEquals(Selection.Service("cafeteria"), tapAt(x + dx * edge, y + dy * edge))
        }
    }

    @Test
    fun losRemontesTienenUnaFranjaDe48dp() {
        show(GameEngine.newGame())
        val lift = state.station.map.lifts.first { it.id == "debutantes" }
        val ax = cam.sx(lift.bottom.x)
        val ay = cam.sy(lift.bottom.y)
        val bx = cam.sx(lift.top.x)
        val by = cam.sy(lift.top.y)
        val len = hypot(bx - ax, by - ay)
        // Hacia la izquierda de la línea, donde no hay otra pista cerca.
        val nx = (by - ay) / len
        val ny = -(bx - ax) / len
        val hit = tapAt((ax + bx) / 2f + nx * edge, (ay + by) / 2f + ny * edge)
        assertEquals(Selection.Lift("debutantes"), hit)
    }

    @Test
    fun elCartelDeZonaSeTocaAunqueSeaMasBajoQue48dp() {
        show(GameEngine.newGame())
        val pos = state.station.map.zoneLabelPos(state.zone + 1)
        assertEquals(Selection.Zone(2), tapAt(cam.sx(pos.x), cam.sy(pos.y) - edge))
        assertEquals(Selection.Zone(2), tapAt(cam.sx(pos.x), cam.sy(pos.y) + edge))
    }
}
