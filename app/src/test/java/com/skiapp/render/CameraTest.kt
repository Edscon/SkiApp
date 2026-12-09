package com.skiapp.render

import com.skiapp.data.Stations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lo que el fondo (`Backdrop`) le pide a la cámara para pintar sus cuadros mientras se mueve: dónde
 * empezó el movimiento, dónde se parará y cuánto lleva hecho. Si el encuadre del final no fuera
 * justo el de [Camera.restView], al parar se pintaría otro cuadro y se vería un salto.
 */
class CameraTest {
    private val map = Stations.great.map

    private fun view(cam: Camera) = floatArrayOf(cam.left, cam.top, cam.scale)

    private fun assertView(message: String, expected: FloatArray, actual: FloatArray, delta: Float) {
        for (i in 0..2) assertEquals("$message [$i]", expected[i], actual[i], delta)
    }

    @Test
    fun `al abrir una zona empieza donde estaba y se para justo donde dice`() {
        val cam = Camera(map, 1).apply { fit(W, H, DENSITY) }
        val before = view(cam)
        cam.target(2)
        val start = FloatArray(3).also { cam.startView(W, H, DENSITY, it) }
        val rest = FloatArray(3).also { cam.restView(W, H, DENSITY, it) }
        assertView("donde empieza", before, start, 1e-4f)
        assertTrue("la zona 2 se ve más lejos", rest[2] < start[2])
        assertEquals(0f, cam.blend, 0f)
        var last = 0f
        var frames = 0
        while (cam.animating) {
            assertFalse("abrir una zona no es una llegada", cam.arriving)
            cam.update(DT)
            cam.fit(W, H, DENSITY)
            assertTrue("el fundido solo avanza", cam.blend >= last)
            last = cam.blend
            frames++
        }
        assertEquals(1f, cam.blend, 0f)
        assertEquals((Camera.ZOOM_SECONDS / DT).toDouble(), frames.toDouble(), 2.0)
        // Exacto: con la cámara quieta, el cuadro pintado al final del movimiento vale tal cual.
        assertView("donde se para", rest, view(cam), 0f)
    }

    @Test
    fun `la llegada a una estacion empieza en la montana entera, espera y baja a la primera zona`() {
        val cam = Camera(map, 1, intro = true).apply { fit(W, H, DENSITY) }
        val start = FloatArray(3).also { cam.startView(W, H, DENSITY, it) }
        val rest = FloatArray(3).also { cam.restView(W, H, DENSITY, it) }
        val whole = FloatArray(3).also { Camera.fitRect(map.fullView(), map.plazaTop, W, H, DENSITY, it) }
        val first = FloatArray(3).also { Camera.fitRect(map.cameraRect(1), map.plazaTop, W, H, DENSITY, it) }
        assertView("empieza en la montaña entera", whole, start, 0f)
        assertView("se para en la primera zona", first, rest, 0f)
        assertView("y ahí está al empezar", start, view(cam), 1e-4f)
        assertTrue(cam.arriving)
        // La pausa: la montaña entera, quieta y sin velo.
        var t = 0f
        while (t < Camera.INTRO_HOLD_SECONDS - DT) {
            cam.update(DT)
            t += DT
            assertTrue(cam.arriving)
            assertEquals("en la pausa no se mueve", 0f, cam.blend, 0f)
            assertEquals("en la pausa no hay velo", 1f, cam.reveal, 0f)
        }
        while (cam.animating) {
            assertTrue(cam.arriving)
            cam.update(DT)
        }
        cam.fit(W, H, DENSITY)
        assertFalse(cam.arriving)
        assertEquals(0f, cam.reveal, 0f)
        assertView("donde se para", rest, view(cam), 0f)
    }

    private companion object {
        const val W = 784f
        const val H = 850f
        const val DENSITY = 2f
        const val DT = 1f / 60f
    }
}
