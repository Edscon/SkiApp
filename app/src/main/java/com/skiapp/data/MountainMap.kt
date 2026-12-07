package com.skiapp.data

/** Punto en coordenadas normalizadas del mapa: x de 0 (izquierda) a 1, y de 0 (arriba) a 1 (abajo). */
data class P(val x: Float, val y: Float)

/**
 * Tipo de pista: define su color y lo rápido que bajan los esquiadores. El Snowpark (morado, con
 * saltos dibujados) cuenta como un color más para el bonus de variedad.
 */
enum class Difficulty { GREEN, BLUE, RED, BLACK, PARK }

/**
 * Ranura fija de remonte. Se construye con su tipo mínimo ([minType], índice en los tipos de remonte
 * de la estación) y cada mejora lo sube un tipo. Construirlo abre también su pista principal
 * ([mainSlope]), así un remonte nunca queda sin bajada.
 */
data class LiftSlot(
    val id: String,
    val zone: Int,
    val minType: Int,
    val fromNode: String,
    val toNode: String,
    val bottom: P,
    val top: P,
    val mainSlope: String,
    val requiresLift: String? = null,
    /** Hacia qué lado crece la cola en la estación inferior: -1 izquierda, +1 derecha. */
    val queueDir: Int = 1,
)

/** Ranura fija de pista: curva Bézier cúbica de p0 (arriba) a p3 (abajo). */
data class SlopeSlot(
    val id: String,
    val zone: Int,
    val difficulty: Difficulty,
    val fromNode: String,
    val toNode: String,
    val p0: P,
    val c1: P,
    val c2: P,
    val p3: P,
)

/** Relleno de una forma del relieve (solo decorativo). */
enum class Fill { BACK, SNOW, SHADOW, ICE, LAKE }

/** Forma decorativa del relieve: un polígono con su relleno. */
class Shape(val points: List<P>, val fill: Fill)

/**
 * Mapa predefinido de una estación (topología y geometría). Los números de economía (costes,
 * capacidades) están en [Balance]; aquí solo hay dónde está cada cosa.
 *
 * Grafo: los remontes unen una estación inferior con una superior y las pistas van de una
 * superior a una inferior. [BASE] es la plaza del pueblo: todas las bajadas que acaban allí
 * conectan con todos los remontes que salen de allí. A cada nodo superior llega un solo remonte.
 */
class MountainMap(
    val startLift: String,
    val startSlope: String,
    val lifts: List<LiftSlot>,
    val slopes: List<SlopeSlot>,
    /** Dónde está la Taquilla (su x; la plaza la coloca en su fila de edificios). */
    val ticketOffice: P,
    /** Dónde se dibuja el edificio de cada servicio: los de la plaza, en su fila (solo cuenta su x). */
    val serviceSpots: Map<String, P>,
    /** Relieve detrás de la montaña principal. */
    val behind: List<Shape>,
    /** Silueta de la montaña principal: el velo de las zonas cerradas se dibuja sobre ella. */
    val mountain: List<P>,
    /** Sombras y detalles sobre la montaña, bajo el velo. */
    val onMountain: List<Shape>,
    /** Primer plano: la colina de la primera zona, que el velo nunca cubre. */
    val front: List<Shape>,
    /** Línea superior de la plaza del pueblo. */
    val plazaTop: Float,
    /** Por zona abierta (zona − 1): altura por encima de la cual se vela la montaña; < 0, sin velo. */
    private val fog: List<Float>,
    /** Dónde se rotula cada zona cerrada (zona − 1; la primera no se usa). */
    private val labels: List<P>,
    /** Rectángulo (izq, arriba, der, abajo) que enseña la cámara con cada zona abierta (zona − 1). */
    private val cameras: List<FloatArray>,
    /**
     * Pinos (solo decorativos): el pie de cada uno. Son fijos y nunca pisan pistas, remontes,
     * estaciones, edificios ni la plaza, con ningún zoom (lo comprueba `BaseLookTest`).
     */
    val pines: List<P> = emptyList(),
) {
    private val liftById = lifts.associateBy { it.id }
    private val slopeById = slopes.associateBy { it.id }

    fun lift(id: String): LiftSlot = liftById.getValue(id)
    fun slope(id: String): SlopeSlot = slopeById.getValue(id)
    fun hasLift(id: String): Boolean = id in liftById
    fun hasSlope(id: String): Boolean = id in slopeById

    /** Remonte que lleva hasta un nodo (para saber si una pista ya es alcanzable). */
    fun liftReaching(node: String): LiftSlot? = lifts.firstOrNull { it.toNode == node }

    fun fogLimitY(unlockedZone: Int): Float = fog[(unlockedZone - 1).coerceIn(0, fog.size - 1)]

    fun zoneLabelPos(zone: Int): P = labels[(zone - 1).coerceIn(0, labels.size - 1)]

    fun cameraRect(unlockedZone: Int): FloatArray = cameras[(unlockedZone - 1).coerceIn(0, cameras.size - 1)]

    /** La montaña entera (el encuadre con todas las zonas abiertas). */
    fun fullView(): FloatArray = cameras.last()

    companion object {
        const val BASE = "base"
    }
}
