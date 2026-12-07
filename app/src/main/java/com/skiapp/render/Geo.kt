package com.skiapp.render

import com.skiapp.data.LiftSlot
import com.skiapp.data.MountainMap
import com.skiapp.data.P
import com.skiapp.data.SlopeSlot
import kotlin.math.sqrt

/** Geometría precalculada de un mapa (en unidades de mapa). Se calcula una vez por mapa: [of]. */
class Geo private constructor(map: MountainMap) {
    class LiftGeo(val slot: LiftSlot) {
        val bx = slot.bottom.x
        val by = slot.bottom.y
        val tx = slot.top.x
        val ty = slot.top.y
        val length: Float
        /** Dirección unitaria de abajo arriba. */
        val dx: Float
        val dy: Float
        /** Normal unitaria (para colocar los asientos de una silla). */
        val nx: Float
        val ny: Float

        init {
            val ddx = tx - bx
            val ddy = ty - by
            length = sqrt(ddx * ddx + ddy * ddy)
            dx = ddx / length
            dy = ddy / length
            nx = -dy
            ny = dx
        }

        fun x(t: Float) = bx + (tx - bx) * t
        fun y(t: Float) = by + (ty - by) * t
    }

    class SlopeGeo(val slot: SlopeSlot) {
        private val x0 = slot.p0.x
        private val y0 = slot.p0.y
        private val x1 = slot.c1.x
        private val y1 = slot.c1.y
        private val x2 = slot.c2.x
        private val y2 = slot.c2.y
        private val x3 = slot.p3.x
        private val y3 = slot.p3.y
        val length: Float

        init {
            var len = 0f
            var px = x0
            var py = y0
            for (i in 1..32) {
                val t = i / 32f
                val qx = x(t)
                val qy = y(t)
                len += sqrt((qx - px) * (qx - px) + (qy - py) * (qy - py))
                px = qx
                py = qy
            }
            length = len
        }

        fun x(t: Float): Float {
            val u = 1f - t
            return u * u * u * x0 + 3f * u * u * t * x1 + 3f * u * t * t * x2 + t * t * t * x3
        }

        fun y(t: Float): Float {
            val u = 1f - t
            return u * u * u * y0 + 3f * u * u * t * y1 + 3f * u * t * t * y2 + t * t * t * y3
        }

        /** Derivada (sin normalizar). */
        fun dx(t: Float): Float {
            val u = 1f - t
            return 3f * u * u * (x1 - x0) + 6f * u * t * (x2 - x1) + 3f * t * t * (x3 - x2)
        }

        fun dy(t: Float): Float {
            val u = 1f - t
            return 3f * u * u * (y1 - y0) + 6f * u * t * (y2 - y1) + 3f * t * t * (y3 - y2)
        }

        /**
         * La curva muestreada para dibujarla como una cinta: [RIBBON_SAMPLES] + 1 puntos y su normal
         * unitaria (la misma con la que la simulación aparta a los esquiadores del eje).
         */
        val px = FloatArray(RIBBON_SAMPLES + 1)
        val py = FloatArray(RIBBON_SAMPLES + 1)
        val pnx = FloatArray(RIBBON_SAMPLES + 1)
        val pny = FloatArray(RIBBON_SAMPLES + 1)
        /** Recorrido de verdad hasta cada muestra (la curva no avanza igual con t en todos sus tramos). */
        private val run = FloatArray(RIBBON_SAMPLES + 1)

        init {
            for (k in 0..RIBBON_SAMPLES) {
                val t = k / RIBBON_SAMPLES.toFloat()
                px[k] = x(t)
                py[k] = y(t)
                val ddx = dx(t)
                val ddy = dy(t)
                val len = sqrt(ddx * ddx + ddy * ddy).coerceAtLeast(1e-6f)
                pnx[k] = -ddy / len
                pny[k] = ddx / len
                if (k > 0) {
                    val sx = px[k] - px[k - 1]
                    val sy = py[k] - py[k - 1]
                    run[k] = run[k - 1] + sqrt(sx * sx + sy * sy)
                }
            }
        }

        /** El t de la curva a [dist] (unidades de mapa) de recorrido desde arriba. */
        fun tAt(dist: Float): Float {
            if (dist <= 0f) return 0f
            for (k in 1..RIBBON_SAMPLES) {
                if (run[k] >= dist) {
                    val f = (dist - run[k - 1]) / (run[k] - run[k - 1]).coerceAtLeast(1e-9f)
                    return (k - 1 + f) / RIBBON_SAMPLES
                }
            }
            return 1f
        }
    }

    val lifts: List<LiftGeo> = map.lifts.map { LiftGeo(it) }
    val slopes: List<SlopeGeo> = map.slopes.map { SlopeGeo(it) }

    /** Nodo de montaña: donde acaba un remonte (y de donde salen pistas y quizá otro remonte). */
    class NodeGeo(val id: String, val x: Float, val y: Float)

    /** Los nodos de montaña (la plaza, [MountainMap.BASE], no cuenta). */
    val nodes: List<NodeGeo> = map.lifts.map { NodeGeo(it.toNode, it.top.x, it.top.y) }.distinctBy { it.id }
    private val nodeIndex = nodes.withIndex().associate { it.value.id to it.index }

    /** Nodo de cada extremo (índice en [nodes], o -1 si es la plaza). */
    val liftBottomNode = IntArray(lifts.size) { nodeOf(lifts[it].slot.fromNode) }
    val liftTopNode = IntArray(lifts.size) { nodeOf(lifts[it].slot.toNode) }
    val slopeFromNode = IntArray(slopes.size) { nodeOf(slopes[it].slot.fromNode) }
    val slopeToNode = IntArray(slopes.size) { nodeOf(slopes[it].slot.toNode) }

    private fun nodeOf(id: String): Int = nodeIndex[id] ?: -1

    /**
     * De qué lado de la estación de cada nodo va la insignia «+k» (1, a la derecha; -1, a la
     * izquierda): del que no sale casi en horizontal ningún cable ni ninguna pista, que la taparían.
     * Si no cabe en la pantalla, el dibujo la pasa al otro lado.
     */
    val badgeSide = IntArray(nodes.size) { n ->
        var right = 0
        var left = 0
        fun look(dx: Float, dy: Float) {
            val len = sqrt(dx * dx + dy * dy)
            if (len < 1e-6f) return
            // De 35° por encima a 15° por debajo de la horizontal (y crece hacia abajo).
            val sin = dy / len
            if (sin > -0.57f && sin < 0.26f) if (dx > 0f) right++ else left++
        }
        for (i in lifts.indices) {
            val g = lifts[i]
            if (liftTopNode[i] == n) look(g.bx - g.tx, g.by - g.ty)
            if (liftBottomNode[i] == n) look(g.tx - g.bx, g.ty - g.by)
        }
        for (j in slopes.indices) {
            val slot = slopes[j].slot
            if (slopeFromNode[j] == n) look(slot.c1.x - slot.p0.x, slot.c1.y - slot.p0.y)
            if (slopeToNode[j] == n) look(slot.c2.x - slot.p3.x, slot.c2.y - slot.p3.y)
        }
        if (left < right) -1 else 1
    }

    /**
     * Si cada pino está en la colina del primer plano: esos se dibujan encima de ella (y nunca se
     * velan); los demás, bajo el velo de las zonas cerradas.
     */
    val pineInFront = BooleanArray(map.pines.size) { k ->
        val p = map.pines[k]
        map.front.any { inPolygon(it.points, p.x, p.y) }
    }

    companion object {
        /** Tramos con los que se dibuja cada pista. */
        const val RIBBON_SAMPLES = 40

        private val cache = HashMap<MountainMap, Geo>()

        fun of(map: MountainMap): Geo = synchronized(cache) { cache.getOrPut(map) { Geo(map) } }

        /** Si (x, y) cae dentro del polígono [pts] (regla par-impar). */
        fun inPolygon(pts: List<P>, x: Float, y: Float): Boolean {
            var inside = false
            var j = pts.size - 1
            for (i in pts.indices) {
                val a = pts[i]
                val b = pts[j]
                if ((a.y > y) != (b.y > y) && x < (b.x - a.x) * (y - a.y) / (b.y - a.y) + a.x) inside = !inside
                j = i
            }
            return inside
        }
    }
}
