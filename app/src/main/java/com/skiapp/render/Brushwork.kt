package com.skiapp.render

import com.skiapp.data.Fill
import com.skiapp.data.MountainMap
import com.skiapp.data.P
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Las pinceladas y los destellos de una estación: salen de una semilla fija, así que siempre son los
 * mismos y no bailan al mover la cámara.
 *
 * Las pinceladas van en manchas, como las de un pincel seco: unos trazos casi paralelos, uno junto a
 * otro, que siguen la ladera (cerca de la cresta, su inclinación; más abajo, casi horizontales). El
 * centro de cada mancha está en coordenadas del mapa; cada trazo, a unos dp de ese centro. Cada mancha
 * lleva un tono de la paleta, cálido al sol y frío en la sombra, y algún trazo de otro tono. Los
 * destellos van en la nieve al sol, cerca de la cresta.
 */
class Brushwork(map: MountainMap) {
    /**
     * Cuántos trazos hay y, de cada uno: el centro de su mancha (mapa), dónde va desde ese centro
     * (dp), su ángulo (rad), su largo (dp), su tono ([TONES]), si es ancho y si va en la colina.
     */
    val count: Int
    val x: FloatArray
    val y: FloatArray
    val dx: FloatArray
    val dy: FloatArray
    val angle: FloatArray
    val lengthDp: FloatArray
    val tone: IntArray
    val wide: BooleanArray
    val onHill: BooleanArray
    /** Cuántas manchas hay: para los tests. */
    val patches: Int
    /** Los destellos de la nieve al sol: su centro y su tamaño (de 0,6 a 1). */
    val sparkles: Int
    val sparkX: FloatArray
    val sparkY: FloatArray
    val sparkSize: FloatArray

    init {
        val rnd = Random(SEED)
        val hill = map.front.filter { it.fill == Fill.SNOW }
        val hillShade = map.front.filter { it.fill == Fill.SHADOW }
        val shade = map.onMountain.filter { it.fill == Fill.SHADOW }
        val other = map.onMountain.filter { it.fill == Fill.ICE || it.fill == Fill.LAKE }
        val xs = ArrayList<Float>()
        val ys = ArrayList<Float>()
        val dxs = ArrayList<Float>()
        val dys = ArrayList<Float>()
        val angles = ArrayList<Float>()
        val lengths = ArrayList<Float>()
        val tones = ArrayList<Int>()
        val wides = ArrayList<Boolean>()
        val hills = ArrayList<Boolean>()
        var n = 0
        repeat(CANDIDATES) {
            val px = X0 + (X1 - X0) * rnd.nextFloat()
            val py = Y0 + (map.plazaTop - Y0) * rnd.nextFloat()
            val hillBody = hill.firstOrNull { inside(it.points, px, py) }
            val inHill = hillBody != null
            if (!inHill && (!inside(map.mountain, px, py) || other.any { inside(it.points, px, py) })) {
                // Fuera de la montaña, o en el glaciar o el lago: sin mancha.
                return@repeat
            }
            val body = hillBody?.points ?: map.mountain
            val inShade = (if (inHill) hillShade else shade).any { inside(it.points, px, py) }
            val crest = crestY(body, px)
            val depth = ((py - crest) / (map.plazaTop - crest).coerceAtLeast(1e-3f)).coerceIn(0f, 1f)
            val base = atan(crestSlope(body, px)) * (1f - 0.75f * depth) + (rnd.nextFloat() - 0.5f) * 2f * JITTER
            val r = rnd.nextFloat()
            val main = if (inShade) {
                // En la sombra: más honda arriba y con la luz que rebota en la nieve abajo.
                when {
                    r < 0.45f * (1f - depth) + 0.15f -> TONE_SHADE_DEEP
                    r < 0.75f -> TONE_SHADE_COOL
                    else -> TONE_SHADE_BOUNCE
                }
            } else {
                // Al sol: melocotón cerca de la cresta, blanco más abajo y algún toque coral.
                when {
                    r < 0.1f -> TONE_LIT_CORAL
                    r < 0.1f + 0.5f * (1f - depth) + 0.1f -> TONE_LIT_PEACH
                    else -> TONE_LIT_WHITE
                }
            }
            // El otro tono de la mancha: al sol, blanco o melocotón; en la sombra, la luz que rebota o la más honda.
            val second = when (main) {
                TONE_LIT_WHITE -> TONE_LIT_PEACH
                TONE_LIT_PEACH, TONE_LIT_CORAL -> TONE_LIT_WHITE
                TONE_SHADE_BOUNCE -> TONE_SHADE_COOL
                else -> TONE_SHADE_BOUNCE
            }
            val strokes = MIN_STROKES + rnd.nextInt(MAX_STROKES - MIN_STROKES + 1)
            val gap = MIN_GAP_DP + (MAX_GAP_DP - MIN_GAP_DP) * rnd.nextFloat()
            val len = MIN_LEN_DP + (MAX_LEN_DP - MIN_LEN_DP) * rnd.nextFloat()
            val isWide = rnd.nextFloat() < WIDE_SHARE
            val ca = cos(base)
            val sa = sin(base)
            for (i in 0 until strokes) {
                val off = (i - (strokes - 1) / 2f) * gap
                val along = (rnd.nextFloat() - 0.5f) * len * 0.45f
                xs += px
                ys += py
                dxs += -sa * off + ca * along
                dys += ca * off + sa * along
                angles += base + (rnd.nextFloat() - 0.5f) * 2f * STROKE_JITTER
                lengths += len * (0.55f + 0.5f * rnd.nextFloat())
                tones += if (rnd.nextFloat() < SECOND_SHARE) second else main
                wides += isWide
                hills += inHill
            }
            n++
        }
        patches = n
        count = xs.size
        x = xs.toFloatArray()
        y = ys.toFloatArray()
        dx = dxs.toFloatArray()
        dy = dys.toFloatArray()
        angle = angles.toFloatArray()
        lengthDp = lengths.toFloatArray()
        tone = tones.toIntArray()
        wide = wides.toBooleanArray()
        onHill = hills.toBooleanArray()

        val sx = ArrayList<Float>()
        val sy = ArrayList<Float>()
        val ss = ArrayList<Float>()
        repeat(SPARKLE_CANDIDATES) {
            val px = X0 + (X1 - X0) * rnd.nextFloat()
            val py = crestY(map.mountain, px) + SPARKLE_MIN_DEPTH + (SPARKLE_MAX_DEPTH - SPARKLE_MIN_DEPTH) * rnd.nextFloat()
            val size = 0.6f + 0.4f * rnd.nextFloat()
            val ok = py < map.plazaTop && inside(map.mountain, px, py) &&
                shade.none { inside(it.points, px, py) } && other.none { inside(it.points, px, py) } &&
                map.front.none { inside(it.points, px, py) }
            if (ok) {
                sx += px
                sy += py
                ss += size
            }
        }
        sparkles = sx.size
        sparkX = sx.toFloatArray()
        sparkY = sy.toFloatArray()
        sparkSize = ss.toFloatArray()
    }

    companion object {
        const val SEED = 20261209
        /** Sitios que se prueban para las manchas y para los destellos. */
        const val CANDIDATES = 260
        const val SPARKLE_CANDIDATES = 40
        /** La zona donde se buscan manchas (unidades de mapa): lo que puede verse de la montaña. */
        private const val X0 = -0.12f
        private const val X1 = 1.12f
        private const val Y0 = 0.04f
        /** Trazos por mancha, el hueco entre ellos y su largo (dp). */
        const val MIN_STROKES = 3
        const val MAX_STROKES = 6
        const val MIN_GAP_DP = 2.6f
        const val MAX_GAP_DP = 4.2f
        const val MIN_LEN_DP = 9f
        const val MAX_LEN_DP = 22f
        /** Cuántas manchas son de trazo ancho, cuántos trazos llevan el otro tono y cuánto se tuercen (rad). */
        private const val WIDE_SHARE = 0.45f
        private const val SECOND_SHARE = 0.2f
        const val JITTER = 0.25f
        const val STROKE_JITTER = 0.07f
        /** Los destellos, entre estas distancias bajo la cresta (unidades de mapa). */
        const val SPARKLE_MIN_DEPTH = 0.01f
        const val SPARKLE_MAX_DEPTH = 0.07f

        /** Los tonos: tres al sol y tres en la sombra. */
        const val TONE_LIT_PEACH = 0
        const val TONE_LIT_WHITE = 1
        const val TONE_LIT_CORAL = 2
        const val TONE_SHADE_DEEP = 3
        const val TONE_SHADE_COOL = 4
        const val TONE_SHADE_BOUNCE = 5
        const val TONES = 6

        fun isLit(tone: Int): Boolean = tone < TONE_SHADE_DEEP

        private val cache = HashMap<MountainMap, Brushwork>()

        /** Las de cada estación, hechas una vez. */
        fun of(map: MountainMap): Brushwork = synchronized(cache) { cache.getOrPut(map) { Brushwork(map) } }

        /** ¿Está (x, y) dentro del polígono? (Regla par-impar.) */
        fun inside(pts: List<P>, x: Float, y: Float): Boolean {
            var c = false
            var j = pts.size - 1
            for (i in pts.indices) {
                val a = pts[i]
                val b = pts[j]
                if ((a.y > y) != (b.y > y) && x < (b.x - a.x) * (y - a.y) / (b.y - a.y) + a.x) c = !c
                j = i
            }
            return c
        }

        /** La altura (y) del borde de arriba del polígono en [x]: la más alta de las aristas que lo cruzan. */
        fun crestY(pts: List<P>, x: Float): Float {
            var best = Float.MAX_VALUE
            for (i in 0 until pts.size - 1) {
                val a = pts[i]
                val b = pts[i + 1]
                if (a.x == b.x || x < min(a.x, b.x) || x > maxOf(a.x, b.x)) continue
                val yy = a.y + (b.y - a.y) * (x - a.x) / (b.x - a.x)
                if (yy < best) best = yy
            }
            return if (best == Float.MAX_VALUE) pts.minOf { it.y } else best
        }

        /** La pendiente (dy/dx) del borde de arriba del polígono en [x]. */
        fun crestSlope(pts: List<P>, x: Float): Float {
            var best = Float.MAX_VALUE
            var slope = 0f
            for (i in 0 until pts.size - 1) {
                val a = pts[i]
                val b = pts[i + 1]
                if (a.x == b.x || x < min(a.x, b.x) || x > maxOf(a.x, b.x)) continue
                val yy = a.y + (b.y - a.y) * (x - a.x) / (b.x - a.x)
                if (yy < best) {
                    best = yy
                    slope = (b.y - a.y) / (b.x - a.x)
                }
            }
            return slope
        }
    }
}
