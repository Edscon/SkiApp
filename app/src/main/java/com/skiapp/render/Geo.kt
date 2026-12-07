package com.skiapp.render

import com.skiapp.data.LiftSlot
import com.skiapp.data.MountainMap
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

    companion object {
        private val cache = HashMap<MountainMap, Geo>()

        fun of(map: MountainMap): Geo = synchronized(cache) { cache.getOrPut(map) { Geo(map) } }
    }
}
