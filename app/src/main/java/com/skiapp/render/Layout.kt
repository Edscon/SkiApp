package com.skiapp.render

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Medidas que comparten la simulación de los puntos, el dibujo y los tests: la plaza y su paseo,
 * los edificios, las estaciones, las colas en zigzag y el ancho de las pistas. Así los puntos van
 * exactamente por donde se dibuja.
 *
 * Lo que tiene tamaño de pantalla va en dp, anclado a un punto del mapa, y se pasa a unidades de
 * mapa con `wpd` (unidades de mapa por dp). Con cualquier zoom se ve del mismo tamaño.
 *
 * La plaza es una franja de [PLAZA_DP] de alto bajo la línea `plazaTop` del mapa (la cámara la deja
 * siempre abajo). De arriba abajo: la puerta de las estaciones del pueblo (en la línea), su cola en
 * zigzag, el paseo ([WALK_DP]) y la fila de edificios ([ROW_DP]).
 */
object Layout {
    // ------------------------------------------------------------------ Plaza

    const val PLAZA_DP = 45f
    /** El paseo: por aquí se anda de una punta a otra del pueblo. */
    const val WALK_DP = 21f
    /** Centro de la fila de edificios (Taquilla y servicios): bajo el paseo, sin tocar a quien anda por él. */
    const val ROW_DP = 33.5f

    /** Casitas de los servicios y de la Taquilla, con su tejado: todo su dibujo cabe aquí (dp). */
    const val BUILDING_W_DP = 20f
    const val BUILDING_H_DP = 16f
    const val TICKET_W_DP = 26f
    const val TICKET_H_DP = 20f

    fun walkY(plazaTop: Float, wpd: Float): Float = plazaTop + WALK_DP * wpd

    fun rowY(plazaTop: Float, wpd: Float): Float = plazaTop + ROW_DP * wpd

    /** Puerta de la Taquilla (arriba, hacia el paseo): por ahí salen los que llegan. */
    fun ticketDoorY(plazaTop: Float, wpd: Float): Float = rowY(plazaTop, wpd) - TICKET_H_DP / 2f * wpd

    /** Centro de un servicio: en la fila de la plaza o, si su sitio está en la montaña, allí. */
    fun serviceY(spotY: Float, plazaTop: Float, wpd: Float): Float =
        if (spotY > plazaTop) rowY(plazaTop, wpd) else spotY

    // ------------------------------------------------------------------ Estaciones

    /** ¿La estación de este tipo tapa a los que entran (silla, telecabina y teleférico)? */
    fun hides(visual: Int): Boolean = visual >= SkierSim.VISUAL_CHAIR

    /** Medio ancho de una estación (dp). La cinta y el telesquí no tienen edificio encima del paso. */
    fun stationHalfW(visual: Int): Float = when (visual) {
        SkierSim.VISUAL_CHAIR -> 10f
        SkierSim.VISUAL_CABIN -> 12f
        SkierSim.VISUAL_TRAM -> 13f
        else -> 0f
    }

    /** Alto de una estación (dp). */
    fun stationH(visual: Int): Float = when (visual) {
        SkierSim.VISUAL_CHAIR -> 13f
        SkierSim.VISUAL_CABIN -> 15f
        SkierSim.VISUAL_TRAM -> 17f
        else -> 0f
    }

    /**
     * Estación inferior de un remonte del pueblo: encima de la línea de la plaza, con la puerta en
     * ella. Escribe izquierda, arriba, derecha y abajo en [out] (vacío si no tapa).
     */
    fun baseStationRect(bx: Float, visual: Int, plazaTop: Float, wpd: Float, out: FloatArray, o: Int = 0) {
        val hw = stationHalfW(visual) * wpd
        out[o] = bx - hw
        out[o + 1] = plazaTop - stationH(visual) * wpd
        out[o + 2] = bx + hw
        out[o + 3] = plazaTop
    }

    /** Estación de un nodo de montaña, centrada en él (vacío si no tapa). */
    fun nodeStationRect(cx: Float, cy: Float, visual: Int, wpd: Float, out: FloatArray, o: Int = 0) {
        val hw = stationHalfW(visual) * wpd
        val hh = stationH(visual) / 2f * wpd
        out[o] = cx - hw
        out[o + 1] = cy - hh
        out[o + 2] = cx + hw
        out[o + 3] = cy + hh
    }

    /** Caseta del telesquí en el pueblo: al lado del arranque, en el lado contrario al cable. */
    fun tbarBaseHut(bx: Float, side: Int, plazaTop: Float, wpd: Float, out: FloatArray) {
        val a = bx + side * HUT_GAP_DP * wpd
        val b = bx + side * (HUT_GAP_DP + HUT_W_DP) * wpd
        out[0] = min(a, b)
        out[1] = plazaTop - HUT_H_DP * wpd
        out[2] = max(a, b)
        out[3] = plazaTop
    }

    /** Caseta del telesquí arriba: encima del nodo, donde no llegan ni el cable ni las pistas. */
    fun tbarTopHut(cx: Float, cy: Float, wpd: Float, out: FloatArray) {
        out[0] = cx - HUT_W_DP / 2f * wpd
        out[1] = cy - (HUT_GAP_DP + HUT_H_DP) * wpd
        out[2] = cx + HUT_W_DP / 2f * wpd
        out[3] = cy - HUT_GAP_DP * wpd
    }

    const val HUT_W_DP = 9f
    const val HUT_H_DP = 8f
    const val HUT_GAP_DP = 3f

    /**
     * Donde arranca el cable en el pueblo: la cinta y el telesquí, a ras de la plaza (se sube
     * andando desde la cola); los demás, a media altura de su estación (dentro, tapado).
     */
    fun cableBottomY(visual: Int, plazaTop: Float, wpd: Float): Float =
        if (hides(visual)) plazaTop - stationH(visual) / 2f * wpd else plazaTop

    /**
     * Torres de un remonte: una cada [TOWER_EVERY_DP] como mucho, a [TOWER_MARGIN_DP] de cada punta
     * del cable: así quedan fuera de la estación más grande con el cable a cualquier inclinación.
     */
    const val TOWER_EVERY_DP = 42f
    const val TOWER_MARGIN_DP = 24f

    /** Cuántas torres tiene un cable de [lenDp] dp (ninguna si es muy corto). */
    fun towerCount(lenDp: Float): Int {
        val span = lenDp - 2f * TOWER_MARGIN_DP
        return if (span <= 0f) 0 else (span / TOWER_EVERY_DP).toInt() + 1
    }

    /** A cuántos dp del arranque del cable va la torre [k] de las [n] de un cable de [lenDp] dp. */
    fun towerAtDp(k: Int, n: Int, lenDp: Float): Float {
        val f = if (n == 1) 0.5f else k / (n - 1f)
        return TOWER_MARGIN_DP + (lenDp - 2f * TOWER_MARGIN_DP) * f
    }

    /**
     * Cuánto se ve un punto en (x, y) junto a un rectángulo que tapa (izquierda, arriba, derecha y
     * abajo en [r] desde [o]): 0 a 1 dp dentro, 1 a 2 dp fuera. Un rectángulo vacío no tapa.
     */
    fun outsideAlpha(x: Float, y: Float, r: FloatArray, o: Int, wpd: Float): Float {
        if (r[o + 2] <= r[o]) return 1f
        val qx = abs(x - (r[o] + r[o + 2]) / 2f) - (r[o + 2] - r[o]) / 2f
        val qy = abs(y - (r[o + 1] + r[o + 3]) / 2f) - (r[o + 3] - r[o + 1]) / 2f
        val ox = max(qx, 0f)
        val oy = max(qy, 0f)
        val d = sqrt(ox * ox + oy * oy) + min(max(qx, qy), 0f)
        return smoothstep((d / wpd + 1f) / 3f)
    }

    // ------------------------------------------------------------------ Colas

    /** Separación entre los de la cola (dp). */
    const val SLOT_DP = 5f
    /** Medio ancho de los carriles del zigzag y de su valla (dp). */
    const val LANE_HALF_DP = 10f
    const val FENCE_HALF_DP = 12.5f
    /** Alto de los tres carriles y de la valla, bajo la línea de la plaza (dp). */
    val LANE_Y_DP = floatArrayOf(3.75f, 9.25f, 14.75f)
    const val FENCE_TOP_DP = 1f
    const val FENCE_BOTTOM_DP = 17.5f

    /**
     * Recorrido de la cola de un remonte del pueblo (dp; x por el lado de la cola): de la puerta
     * de la estación baja al primer carril, va y vuelve por los tres y sale por abajo al paseo, por
     * donde sigue si no cabe. [BASE_PATH_S] es la distancia recorrida en cada vértice.
     */
    private val BASE_PATH_X = floatArrayOf(0f, 0f, 10f, 10f, -10f, -10f, 10f, 10f)
    private val BASE_PATH_Y = floatArrayOf(0f, 3.75f, 3.75f, 9.25f, 9.25f, 14.75f, 14.75f, WALK_DP)
    private val BASE_PATH_S = floatArrayOf(0f, 3.75f, 13.75f, 19.25f, 39.25f, 44.75f, 64.75f, 71f)

    /** Donde la cola del pueblo sale al paseo: hasta aquí llegan andando los que vienen a hacerla. */
    val BASE_ENTRY_S: Float = BASE_PATH_S.last()

    /** Huecos de la cola fuera de la estación: el zigzag, la salida y el paseo; en la montaña, la fila. */
    const val BASE_SLOTS = 21
    const val NODE_SLOTS = 6

    /** Dentro de la estación se espera en fila hacia el embarque, hasta [INSIDE_DP] dp de la puerta. */
    const val INSIDE_DP = 6f

    /** Plazas de espera dentro de la estación (las de una silla o cabina); 1 si no hay edificio. */
    fun insideSlots(visual: Int, seats: Int): Int = if (hides(visual)) seats else 1

    fun queueCap(base: Boolean, inside: Int): Int = inside + if (base) BASE_SLOTS else NODE_SLOTS

    /**
     * Dónde del recorrido (distancia en dp desde la puerta; negativo, dentro) espera el que va el
     * [k]-ésimo en la cola. Los primeros [inside] esperan dentro; con cinta o telesquí, el primero
     * espera en el arranque, en la puerta.
     */
    fun slotS(k: Int, inside: Int, hides: Boolean, base: Boolean): Float = when {
        k < inside -> if (hides) -INSIDE_DP + 0.7f * k else 0f
        else -> (if (!base) 3f else if (hides) 3.75f else SLOT_DP) + SLOT_DP * (k - inside)
    }

    /**
     * Punto del recorrido de la cola a [s] dp de la puerta. En el pueblo, la puerta está en la línea
     * de la plaza ([bx], `plazaTop`) y el recorrido es el zigzag; en un nodo de montaña ([cx], [cy]),
     * la puerta está en el costado de su estación y la fila sale recta hacia [dir].
     */
    fun queuePoint(
        base: Boolean, bx: Float, cx: Float, cy: Float, dir: Int, visual: Int,
        plazaTop: Float, wpd: Float, s: Float, out: FloatArray,
    ) {
        if (!base) {
            out[0] = cx + dir * (stationHalfW(visual) + s) * wpd
            out[1] = cy + nodeLineDp(visual) * wpd
            return
        }
        if (s <= 0f) {
            out[0] = bx
            out[1] = plazaTop + s * wpd
            return
        }
        val last = BASE_PATH_S.size - 1
        if (s >= BASE_PATH_S[last]) {
            out[0] = bx + dir * (BASE_PATH_X[last] + s - BASE_PATH_S[last]) * wpd
            out[1] = plazaTop + BASE_PATH_Y[last] * wpd
            return
        }
        var k = 1
        while (BASE_PATH_S[k] < s) k++
        val f = (s - BASE_PATH_S[k - 1]) / (BASE_PATH_S[k] - BASE_PATH_S[k - 1])
        out[0] = bx + dir * (BASE_PATH_X[k - 1] + (BASE_PATH_X[k] - BASE_PATH_X[k - 1]) * f) * wpd
        out[1] = plazaTop + (BASE_PATH_Y[k - 1] + (BASE_PATH_Y[k] - BASE_PATH_Y[k - 1]) * f) * wpd
    }

    /** En la montaña, la fila va a la altura del suelo de la estación (dp bajo su centro). */
    fun nodeLineDp(visual: Int): Float = max(0f, stationH(visual) / 2f - 3f)

    /** Cuánto se ve el que hace cola a [s] dp de la puerta: dentro de un edificio, nada. */
    fun queueAlpha(s: Float, hides: Boolean): Float = if (!hides) 1f else smoothstep((s + 1f) / 3f)

    // ------------------------------------------------------------------ Pistas

    /** Medio ancho de una pista (dp) según su nivel: crece con el nivel hasta un tope. */
    fun slopeHalfWidthDp(level: Int): Float = (7f + 0.5f * (level - 1).coerceIn(0, 8)) / 2f

    /** Las pistas se estrechan en sus extremos: a [TAPER_MIN] de su ancho, en [TAPER_DP] de recorrido. */
    const val TAPER_DP = 22f
    const val TAPER_MIN = 0.5f

    /** Fracción del medio ancho a [sDp] dp del principio de una pista de [lenDp] dp. */
    fun slopeTaper(sDp: Float, lenDp: Float): Float =
        TAPER_MIN + (1f - TAPER_MIN) * smoothstep(min(sDp, lenDp - sDp) / TAPER_DP)

    /**
     * Los esquiadores salen en fila: los primeros [SKI_FILE_DP] van por el centro y se abren poco a
     * poco en los [SKI_SPREAD_DP] siguientes; al acabar, igual.
     */
    const val SKI_FILE_DP = 4f
    const val SKI_SPREAD_DP = 16f

    fun skiSpread(sDp: Float, lenDp: Float): Float =
        smoothstep((min(sDp, lenDp - sDp) - SKI_FILE_DP) / SKI_SPREAD_DP)

    /**
     * Señal de salida de una pista: un disco de [SIGN_DP] dp sobre la pista, a [SIGN_AT_DP] dp de
     * recorrido desde la estación de arriba o a [SIGN_AT_SHARE] de la pista si es más (así se aparta
     * de los remontes que salen de esa estación), y nunca pasada [SIGN_MAX_SHARE].
     */
    const val SIGN_DP = 11f
    const val SIGN_AT_DP = 22f
    const val SIGN_AT_SHARE = 0.2f
    const val SIGN_MAX_SHARE = 0.45f

    /** A cuántos dp de recorrido desde arriba va la señal de salida de una pista de [lenDp] dp. */
    fun signAtDp(lenDp: Float): Float = min(max(SIGN_AT_DP, SIGN_AT_SHARE * lenDp), SIGN_MAX_SHARE * lenDp)

    fun smoothstep(v: Float): Float {
        val c = v.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    // ------------------------------------------------------------------ Pinos

    /** Ancho y alto de un pino de tamaño 1 (dp), del pie a la punta. */
    const val PINE_W_DP = 7f
    const val PINE_H_DP = 10f
    /** El pino más grande (tamaño máximo de [pineScale]). */
    const val PINE_MAX_SCALE = 1.15f

    /** Tamaño del pino [k] del mapa: tres tamaños que se alternan, para que el bosque no parezca un patrón. */
    fun pineScale(k: Int): Float = when (k % 3) {
        0 -> 1f
        1 -> 0.85f
        else -> PINE_MAX_SCALE
    }
}
