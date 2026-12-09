package com.skiapp.render

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Medidas que comparten la simulación de los puntos, el dibujo y los tests: la plaza y su paseo,
 * los edificios, el pie de los remontes, las colas en zigzag y el ancho de las pistas. Así los
 * puntos van exactamente por donde se dibuja.
 *
 * Lo que tiene tamaño de pantalla va en dp, anclado a un punto del mapa, y se pasa a unidades de
 * mapa con `wpd` (unidades de mapa por dp). Con cualquier zoom se ve del mismo tamaño.
 *
 * La plaza es una franja de [PLAZA_DP] de alto bajo la línea `plazaTop` del mapa (la cámara la deja
 * siempre abajo). De arriba abajo: el arranque de la cola de cada remonte del pueblo (en la línea,
 * bajo su cable), su zigzag, el paseo ([WALK_DP]) y, con margen, la fila de edificios ([ROW_DP]).
 */
object Layout {
    // ------------------------------------------------------------------ Plaza

    const val PLAZA_DP = 54f
    /** El paseo: por aquí se anda de una punta a otra del pueblo. */
    const val WALK_DP = 21f
    /**
     * Centro de la fila de edificios (Taquilla y servicios): bajo el paseo, con unos dp de margen
     * entre los dos y también abajo, hasta el borde de la plaza.
     */
    const val ROW_DP = 40f

    /** Edificios de los servicios y la Taquilla: todo su dibujo cabe aquí menos su sombra, que cae algo más abajo (dp). */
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

    // ------------------------------------------------------------------ Remontes

    /**
     * Cuánto sube el pie del cable de un remonte del pueblo sobre la línea de la plaza (dp). La cinta
     * y el telesquí arrancan a ras de ella; las sillas y las cabinas, lo que cuelgan, para que la que
     * sale no tape la cola. Ahí, en un cuadradito, se espera para subir.
     */
    fun footDp(visual: Int): Float = when (visual) {
        SkierSim.VISUAL_CHAIR -> SkierSim.CHAIR_HANG_DP + 1f
        SkierSim.VISUAL_CABIN -> SkierSim.CABIN_HANG_DP + SkierSim.CABIN_H_DP + 0.6f
        SkierSim.VISUAL_TRAM -> SkierSim.TRAM_HANG_DP + SkierSim.TRAM_H_DP + 0.6f
        else -> 0f
    }

    /** Donde arranca el cable de un remonte del pueblo: en su pie, [footDp] sobre la plaza. */
    fun cableBottomY(visual: Int, plazaTop: Float, wpd: Float): Float = plazaTop - footDp(visual) * wpd

    /**
     * Torres de un remonte: una cada [TOWER_EVERY_DP] como mucho, a [TOWER_MARGIN_DP] de cada punta
     * del cable, lejos de donde se sube y se baja.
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

    // ------------------------------------------------------------------ Colas

    /** Separación entre los de la cola (dp). */
    const val SLOT_DP = 5f
    /** Sitio del zigzag bajo la línea de la plaza (dp): no se dibuja, pero nadie más pasa por él. */
    const val ZIGZAG_HALF_DP = 12.5f
    const val ZIGZAG_TOP_DP = 1f
    const val ZIGZAG_BOTTOM_DP = 17.5f

    /**
     * Recorrido de la cola de un remonte del pueblo (dp; x por el lado de la cola): de la línea de la
     * plaza bajo el cable baja al primer carril, va y vuelve por los tres y sale por abajo al paseo,
     * por donde sigue si no cabe. Por encima de la línea (distancias negativas) sube al pie del cable.
     * [BASE_PATH_S] es la distancia recorrida en cada vértice.
     */
    private val BASE_PATH_X = floatArrayOf(0f, 0f, 10f, 10f, -10f, -10f, 10f, 10f)
    private val BASE_PATH_Y = floatArrayOf(0f, 3.75f, 3.75f, 9.25f, 9.25f, 14.75f, 14.75f, WALK_DP)
    private val BASE_PATH_S = floatArrayOf(0f, 3.75f, 13.75f, 19.25f, 39.25f, 44.75f, 64.75f, 71f)

    /** Medio ancho de los carriles del zigzag (dp), sacado del recorrido. */
    val LANE_HALF_DP: Float = BASE_PATH_X.maxOf { abs(it) }
    /** Alto de los carriles bajo la línea de la plaza (dp), de arriba abajo: los tramos horizontales del recorrido. */
    val LANE_Y_DP: FloatArray = (0 until BASE_PATH_Y.size - 1)
        .filter { BASE_PATH_Y[it] == BASE_PATH_Y[it + 1] && BASE_PATH_X[it] != BASE_PATH_X[it + 1] }
        .map { BASE_PATH_Y[it] }
        .toFloatArray()

    /** Donde la cola del pueblo sale al paseo: hasta aquí llegan andando los que vienen a hacerla. */
    val BASE_ENTRY_S: Float = BASE_PATH_S.last()

    /** Huecos de la cola detrás de los que van a subir: el zigzag, la salida y el paseo; en la montaña, la fila. */
    const val BASE_SLOTS = 21
    const val NODE_SLOTS = 6

    /** Los que esperan juntos en el pie del cable para subir a la misma silla o cabina; 1 en la cinta y el telesquí. */
    fun boardSlots(visual: Int, seats: Int): Int = if (visual >= SkierSim.VISUAL_CHAIR) seats else 1

    fun queueCap(base: Boolean, board: Int): Int = board + if (base) BASE_SLOTS else NODE_SLOTS

    /**
     * Dónde del recorrido (dp desde su arranque) espera el que va el [k]-ésimo en la cola. Los
     * primeros [board] esperan juntos en el pie del cable: en el pueblo, [foot] dp por encima de la
     * línea de la plaza; en la montaña, en el nodo. Los demás, en fila detrás.
     */
    fun slotS(k: Int, board: Int, foot: Float, base: Boolean): Float = when {
        k < board -> if (base) -foot else 0f
        else -> (if (base) SLOT_DP else 3f) + SLOT_DP * (k - board)
    }

    /**
     * Punto del recorrido de la cola a [s] dp de su arranque. En el pueblo arranca en la línea de la
     * plaza bajo el cable ([bx], `plazaTop`), sube al pie del cable si [s] es negativa y si no sigue
     * por el zigzag. En un nodo de montaña ([cx], [cy]) arranca en el nodo y sale recta hacia [dir].
     */
    fun queuePoint(
        base: Boolean, bx: Float, cx: Float, cy: Float, dir: Int,
        plazaTop: Float, wpd: Float, s: Float, out: FloatArray,
    ) {
        if (!base) {
            out[0] = cx + dir * s * wpd
            out[1] = cy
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
     * recorrido desde el nodo de arriba o a [SIGN_AT_SHARE] de la pista si es más (así se aparta de
     * los remontes que salen de ese nodo), y nunca pasada [SIGN_MAX_SHARE].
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
    /**
     * La forma del pino, en partes de su alto (del pie a la punta): lo alto del tronco, donde acaba
     * la punta del piso de abajo y donde empieza el de arriba; y el ancho del de arriba, en partes
     * del de abajo.
     */
    const val PINE_TRUNK = 0.15f
    const val PINE_LOW_TOP = 0.68f
    const val PINE_UP_BASE = 0.45f
    const val PINE_UP_W = 0.75f
    /**
     * La sombra de un pino en la nieve: un óvalo del pie a la derecha (el sol está arriba a la
     * izquierda), que empieza esta parte del medio ancho a la izquierda del pie y baja esta parte del
     * alto por debajo de él.
     */
    const val PINE_SHADOW_LEFT = 0.3f
    const val PINE_SHADOW_DOWN = 0.06f

    /**
     * La nieve del pino, dos triángulos blancos dentro de la copa: en la punta ([c] = 0, el 40 % de
     * arriba del piso de arriba) y algo más abajo ([c] = 1, donde acaba la punta del piso de
     * abajo). Dónde está su punta y lo que mide de alto, en partes del alto del pino; y su medio
     * ancho, en partes del medio ancho del pino.
     */
    fun pineSnowTop(c: Int): Float = if (c == 0) 1f else PINE_LOW_TOP
    fun pineSnowHeight(c: Int): Float = if (c == 0) (1f - PINE_UP_BASE) * 0.4f else PINE_LOW_TOP * 0.22f
    fun pineSnowHalf(c: Int): Float = if (c == 0) PINE_UP_W * 0.4f else 0.3f

    /** Tamaño del pino [k] del mapa: tres tamaños que se alternan, para que el bosque no parezca un patrón. */
    fun pineScale(k: Int): Float = when (k % 3) {
        0 -> 1f
        1 -> 0.85f
        else -> PINE_MAX_SCALE
    }
}
