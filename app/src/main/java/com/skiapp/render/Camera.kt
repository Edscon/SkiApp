package com.skiapp.render

import com.skiapp.data.MountainMap
import kotlin.math.min

/**
 * Cámara 2D: encuadra el rectángulo de mapa de la zona abierta dentro del lienzo (sin recortarlo,
 * pegado abajo para que el pueblo quede siempre en la base) y hace un zoom out suave al abrir zonas.
 */
class Camera(initialZone: Int) {
    private val from = FloatArray(4)
    private val to = FloatArray(4)
    private val cur = FloatArray(4)
    private var progress = 1f
    private var zone = initialZone

    /** Píxeles por unidad de mapa. */
    var scale = 1f
        private set
    var left = 0f
        private set
    var top = 0f
        private set

    init {
        MountainMap.cameraRect(initialZone).copyInto(cur)
        cur.copyInto(from)
        cur.copyInto(to)
    }

    val animating: Boolean get() = progress < 1f

    fun target(newZone: Int) {
        if (newZone == zone) return
        zone = newZone
        cur.copyInto(from)
        MountainMap.cameraRect(newZone).copyInto(to)
        progress = 0f
    }

    fun update(dt: Float) {
        if (progress >= 1f) return
        progress = min(1f, progress + dt / ZOOM_SECONDS)
        val e = easeInOut(progress)
        for (i in 0..3) cur[i] = from[i] + (to[i] - from[i]) * e
    }

    fun fit(width: Float, height: Float) {
        val rw = cur[2] - cur[0]
        val rh = cur[3] - cur[1]
        scale = min(width / rw, height / rh)
        val visibleW = width / scale
        val visibleH = height / scale
        left = (cur[0] + cur[2]) / 2f - visibleW / 2f
        top = cur[3] - visibleH
    }

    fun sx(x: Float): Float = (x - left) * scale
    fun sy(y: Float): Float = (y - top) * scale
    fun wx(px: Float): Float = px / scale + left
    fun wy(py: Float): Float = py / scale + top

    private fun easeInOut(t: Float): Float =
        if (t < 0.5f) 4f * t * t * t else 1f - ((-2f * t + 2f).let { it * it * it }) / 2f

    companion object {
        const val ZOOM_SECONDS = 1.6f
    }
}
