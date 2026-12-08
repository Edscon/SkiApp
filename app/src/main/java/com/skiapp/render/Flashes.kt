package com.skiapp.render

import com.skiapp.engine.GameState

/**
 * El destello al comprar: cuándo subió de nivel por última vez cada remonte y cada pista (al
 * construirlo o al mejorarlo), en el tiempo de la simulación. Solo lo usa el renderer y no se
 * guarda en la partida: al abrir el juego o al cambiar de estación, lo que ya había no destella; al
 * bajar de nivel (una temporada nueva), tampoco.
 */
class Flashes {
    private var geos: Geo? = null
    private var liftLevel = IntArray(0)
    private var slopeLevel = IntArray(0)
    private var liftAt = FloatArray(0)
    private var slopeAt = FloatArray(0)

    /** Mira los niveles de este frame ([time]: el de la simulación). */
    fun update(s: GameState, geos: Geo, time: Float) {
        if (geos !== this.geos) {
            this.geos = geos
            liftLevel = IntArray(geos.lifts.size) { -1 }
            slopeLevel = IntArray(geos.slopes.size) { -1 }
            liftAt = FloatArray(geos.lifts.size) { NEVER }
            slopeAt = FloatArray(geos.slopes.size) { NEVER }
        }
        for (i in liftLevel.indices) {
            val level = s.liftLevel(geos.lifts[i].slot.id)
            if (liftLevel[i] >= 0 && level > liftLevel[i]) liftAt[i] = time
            liftLevel[i] = level
        }
        for (j in slopeLevel.indices) {
            val level = s.slopeLevel(geos.slopes[j].slot.id)
            if (slopeLevel[j] >= 0 && level > slopeLevel[j]) slopeAt[j] = time
            slopeLevel[j] = level
        }
    }

    /** Cuánto lleva el destello del remonte [i] en [time], de 0 a 1, o -1 si no tiene. */
    fun lift(i: Int, time: Float): Float = progress(liftAt[i], time)

    /** Cuánto lleva el destello de la pista [j] en [time], de 0 a 1, o -1 si no tiene. */
    fun slope(j: Int, time: Float): Float = progress(slopeAt[j], time)

    companion object {
        /** Lo que dura un destello (s). */
        const val SECONDS = 0.8f
        private const val NEVER = -1e9f

        private fun progress(at: Float, time: Float): Float {
            val p = (time - at) / SECONDS
            return if (p >= 0f && p < 1f) p else -1f
        }
    }
}
