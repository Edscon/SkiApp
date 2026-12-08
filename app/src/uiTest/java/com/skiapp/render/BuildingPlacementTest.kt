package com.skiapp.render

import androidx.compose.ui.geometry.isSpecified
import com.skiapp.data.Stations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Los edificios se dibujan donde los vigilan la simulación de los puntos y los tests de la montaña
 * (`DotRules`, `BaseLookTest`): en la fila de [Layout]. Si el renderer los colocara con su propia
 * cuenta, esos tests mirarían un sitio en el que no se dibuja nada. Va con Robolectric porque el
 * renderer usa clases de Android; solo con `./gradlew test -PuiTests`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class BuildingPlacementTest {

    @Test
    fun losEdificiosSeDibujanDondeLosVigilanLosTests() {
        for (st in Stations.all) {
            val map = st.map
            for (zone in 1..st.lastZone) for (density in listOf(1f, 2.75f)) for ((w, h) in SCREENS) {
                val cam = Camera(map, zone).apply { fit(w * density, h * density, density) }
                val renderer = MountainRenderer(density)
                val wpd = density / cam.scale
                val where = "${st.id}, zona $zone, $w×$h dp a ${density}x"

                val ticket = renderer.ticketCenter(cam, map)
                assertEquals("Taquilla ($where)", cam.sx(map.ticketOffice.x), ticket.x, TOL)
                assertEquals("Taquilla ($where)", cam.sy(Layout.rowY(map.plazaTop, wpd)), ticket.y, TOL)
                for ((id, spot) in map.serviceSpots) {
                    val c = renderer.serviceCenter(cam, map, id)
                    assertTrue("$id sin sitio ($where)", c.isSpecified)
                    assertEquals("$id ($where)", cam.sx(spot.x), c.x, TOL)
                    assertEquals("$id ($where)", cam.sy(Layout.serviceY(spot.y, map.plazaTop, wpd)), c.y, TOL)
                }
            }
        }
    }

    private companion object {
        /** Una pantalla de 360 dp y otra grande, como en los tests de la montaña. */
        val SCREENS = listOf(360f to 640f, 412f to 915f)
        /** Píxeles: solo el redondeo de las cuentas. */
        const val TOL = 0.01f
    }
}
