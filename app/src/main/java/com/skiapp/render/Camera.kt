package com.skiapp.render

import com.skiapp.data.MountainMap
import kotlin.math.min

/**
 * Cámara 2D: encuadra el rectángulo de mapa de la zona abierta dentro del lienzo (sin recortarlo,
 * con la plaza del pueblo siempre abajo y del mismo alto) y hace un zoom out suave al abrir zonas.
 *
 * Con [intro] (al estrenar una estación) la llegada es un momento: un destello blanco, la montaña
 * entera sin velo y, tras una pausa, la bajada hasta el valle mientras el velo vuelve a cubrir lo
 * que aún está cerrado.
 */
class Camera(private val map: MountainMap, initialZone: Int, intro: Boolean = false) {
    private val from = FloatArray(4)
    private val to = FloatArray(4)
    private val cur = FloatArray(4)
    private val view = FloatArray(3)
    private var progress = 1f
    private var zone = initialZone
    private var hold = 0f
    private var duration = ZOOM_SECONDS
    /** Segundos desde que empezó la llegada; < 0 si no hay llegada en curso. */
    private var introTime = if (intro) 0f else -1f

    /** Píxeles por unidad de mapa. */
    var scale = 1f
        private set
    var left = 0f
        private set
    var top = 0f
        private set

    init {
        (if (intro) map.fullView() else map.cameraRect(initialZone)).copyInto(cur)
        cur.copyInto(from)
        if (intro) {
            map.cameraRect(initialZone).copyInto(to)
            progress = 0f
            hold = INTRO_HOLD_SECONDS
            duration = INTRO_SECONDS
        } else {
            cur.copyInto(to)
        }
    }

    val animating: Boolean get() = progress < 1f

    /** Si es la llegada a una estación (la pausa con la montaña entera y la bajada). */
    val arriving: Boolean get() = introTime >= 0f && progress < 1f

    /** Cuánto se ha hecho del movimiento, ya suavizado: 0 al empezar (y en la pausa de la llegada), 1 al acabar. */
    val blend: Float get() = easeInOut(progress)

    /** Destello blanco de la llegada a una estación (de 1 a 0). */
    val flash: Float get() = if (introTime < 0f) 0f else (1f - introTime / FLASH_SECONDS).coerceIn(0f, 1f)

    /** Durante la llegada, cuánto se ve la montaña sin velo (1 → 0 mientras baja la cámara). */
    val reveal: Float get() = when {
        introTime < 0f -> 0f
        hold > 0f -> 1f
        else -> 1f - easeInOut(progress)
    }

    fun target(newZone: Int) {
        if (newZone == zone) return
        zone = newZone
        cur.copyInto(from)
        map.cameraRect(newZone).copyInto(to)
        progress = 0f
        hold = 0f
        duration = ZOOM_SECONDS
        introTime = -1f
    }

    fun update(dt: Float) {
        if (introTime >= 0f) introTime += dt
        if (progress >= 1f) {
            introTime = -1f
            return
        }
        if (hold > 0f) {
            hold -= dt
            return
        }
        progress = min(1f, progress + dt / duration)
        val e = easeInOut(progress)
        for (i in 0..3) cur[i] = from[i] + (to[i] - from[i]) * e
        // Al acabar, justo en su sitio: el encuadre en reposo es el mismo que el de [restView].
        if (progress >= 1f) to.copyInto(cur)
    }

    /**
     * Encaja el encuadre en un lienzo de [width] × [height] píxeles. La plaza ocupa siempre una
     * franja de [Layout.PLAZA_DP] dp abajo, con cualquier zoom; la montaña (hasta `plazaTop`) se
     * encaja en el resto.
     */
    fun fit(width: Float, height: Float, density: Float = 1f) {
        fitRect(cur, map.plazaTop, width, height, density, view)
        left = view[0]
        top = view[1]
        scale = view[2]
    }

    /** Dónde se parará la cámara, en un lienzo de [width] × [height]: (izquierda, arriba, escala) en [out]. */
    fun restView(width: Float, height: Float, density: Float, out: FloatArray) =
        fitRect(to, map.plazaTop, width, height, density, out)

    /** Dónde empezó el movimiento en curso (la montaña entera, en la llegada a una estación), como [restView]. */
    fun startView(width: Float, height: Float, density: Float, out: FloatArray) =
        fitRect(from, map.plazaTop, width, height, density, out)

    fun sx(x: Float): Float = (x - left) * scale
    fun sy(y: Float): Float = (y - top) * scale
    fun wx(px: Float): Float = px / scale + left
    fun wy(py: Float): Float = py / scale + top

    private fun easeInOut(t: Float): Float =
        if (t < 0.5f) 4f * t * t * t else 1f - ((-2f * t + 2f).let { it * it * it }) / 2f

    companion object {
        /**
         * El encuadre del rectángulo de mapa [rect] (izquierda, arriba, derecha, abajo) en un lienzo de
         * [width] × [height]: su izquierda, su arriba y su escala, en [out].
         */
        fun fitRect(rect: FloatArray, plazaTop: Float, width: Float, height: Float, density: Float, out: FloatArray) {
            val plaza = min(Layout.PLAZA_DP * density, height / 2f)
            val rw = rect[2] - rect[0]
            val rh = plazaTop - rect[1]
            val scale = min(width / rw, (height - plaza) / rh)
            val visibleW = width / scale
            out[0] = (rect[0] + rect[2]) / 2f - visibleW / 2f
            out[1] = plazaTop - (height - plaza) / scale
            out[2] = scale
        }

        const val ZOOM_SECONDS = 1.6f
        /** Llegada a una estación: la montaña entera durante un momento y luego la bajada al valle. */
        const val INTRO_HOLD_SECONDS = 1.4f
        const val INTRO_SECONDS = 2.6f
        const val FLASH_SECONDS = 0.8f
    }
}
