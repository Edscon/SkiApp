package com.skiapp.data

/** Punto en coordenadas normalizadas del mapa: x de 0 (izquierda) a 1, y de 0 (arriba) a 1 (abajo). */
data class P(val x: Float, val y: Float)

/** Dificultad de una pista: define su color y lo rápido que bajan los esquiadores. */
enum class Difficulty { GREEN, BLUE, RED, BLACK }

/**
 * Ranura fija de remonte. Se construye con su tipo mínimo ([minType], índice en [Balance.liftTypes])
 * y cada mejora lo sube un tipo. Construirlo abre también su pista principal ([mainSlope]),
 * así un remonte nunca queda sin bajada.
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

/**
 * Mapa predefinido de la estación (topología y geometría). Los números de economía
 * (costes, capacidades) están en [Balance]; aquí solo hay dónde está cada cosa.
 *
 * Grafo: los remontes unen una estación inferior con una superior y las pistas van de una
 * superior a una inferior. "base" es la plaza del pueblo: todas las bajadas que acaban allí
 * conectan con todos los remontes que salen de allí.
 */
object MountainMap {
    const val BASE = "base"

    // Estaciones superiores (nodos).
    private val P1 = P(0.395f, 0.780f) // Debutantes
    private val P2 = P(0.615f, 0.752f) // El Prado
    private val M1 = P(0.255f, 0.505f) // El Collado
    private val M2 = P(0.745f, 0.470f) // El Bosque
    private val S1 = P(0.500f, 0.125f) // La Cumbre
    private val S2 = P(0.835f, 0.265f) // El Glaciar

    val nodes: Map<String, P> = mapOf("p1" to P1, "p2" to P2, "m1" to M1, "m2" to M2, "s1" to S1, "s2" to S2)

    const val START_LIFT = "debutantes"
    const val START_SLOPE = "conejo"

    val lifts: List<LiftSlot> = listOf(
        LiftSlot("debutantes", zone = 1, minType = 0, fromNode = BASE, toNode = "p1",
            bottom = P(0.445f, 0.918f), top = P1, mainSlope = "conejo", queueDir = 1),
        LiftSlot("prado", zone = 1, minType = 1, fromNode = BASE, toNode = "p2",
            bottom = P(0.575f, 0.918f), top = P2, mainSlope = "prado", queueDir = 1),
        LiftSlot("collado", zone = 2, minType = 1, fromNode = BASE, toNode = "m1",
            bottom = P(0.165f, 0.918f), top = M1, mainSlope = "pinar", queueDir = -1),
        LiftSlot("bosque", zone = 2, minType = 1, fromNode = BASE, toNode = "m2",
            bottom = P(0.835f, 0.918f), top = M2, mainSlope = "bosque", queueDir = 1),
        LiftSlot("cumbre", zone = 3, minType = 2, fromNode = "m1", toNode = "s1",
            bottom = M1, top = S1, mainSlope = "cumbre", requiresLift = "collado", queueDir = -1),
        LiftSlot("glaciar", zone = 3, minType = 2, fromNode = "m2", toNode = "s2",
            bottom = M2, top = S2, mainSlope = "glaciar", requiresLift = "bosque", queueDir = 1),
    )

    val slopes: List<SlopeSlot> = listOf(
        SlopeSlot("conejo", 1, Difficulty.GREEN, "p1", BASE, P1, P(0.345f, 0.800f), P(0.300f, 0.870f), P(0.335f, 0.915f)),
        SlopeSlot("ardilla", 1, Difficulty.GREEN, "p1", BASE, P1, P(0.440f, 0.810f), P(0.500f, 0.860f), P(0.470f, 0.915f)),
        SlopeSlot("prado", 1, Difficulty.BLUE, "p2", BASE, P2, P(0.680f, 0.780f), P(0.700f, 0.870f), P(0.665f, 0.915f)),
        SlopeSlot("mirador", 1, Difficulty.BLUE, "p2", BASE, P2, P(0.580f, 0.790f), P(0.530f, 0.860f), P(0.525f, 0.915f)),
        SlopeSlot("pinar", 2, Difficulty.BLUE, "m1", BASE, M1, P(0.160f, 0.600f), P(0.070f, 0.780f), P(0.080f, 0.915f)),
        SlopeSlot("collado", 2, Difficulty.RED, "m1", BASE, M1, P(0.330f, 0.620f), P(0.200f, 0.780f), P(0.235f, 0.915f)),
        SlopeSlot("bosque", 2, Difficulty.BLUE, "m2", BASE, M2, P(0.850f, 0.570f), P(0.930f, 0.760f), P(0.920f, 0.915f)),
        SlopeSlot("rebeco", 2, Difficulty.RED, "m2", BASE, M2, P(0.670f, 0.600f), P(0.790f, 0.780f), P(0.765f, 0.915f)),
        SlopeSlot("cumbre", 3, Difficulty.RED, "s1", "m1", S1, P(0.420f, 0.200f), P(0.300f, 0.360f), M1),
        SlopeSlot("aguila", 3, Difficulty.BLACK, "s1", "m2", S1, P(0.580f, 0.220f), P(0.700f, 0.330f), M2),
        SlopeSlot("glaciar", 3, Difficulty.BLACK, "s2", "m2", S2, P(0.900f, 0.330f), P(0.820f, 0.420f), M2),
        SlopeSlot("diablo", 3, Difficulty.BLACK, "s2", BASE, S2, P(0.950f, 0.400f), P(1.020f, 0.700f), P(0.975f, 0.915f)),
    )

    private val liftById = lifts.associateBy { it.id }
    private val slopeById = slopes.associateBy { it.id }

    fun lift(id: String): LiftSlot = liftById.getValue(id)
    fun slope(id: String): SlopeSlot = slopeById.getValue(id)

    /** Remonte que lleva hasta un nodo (para saber si una pista ya es alcanzable). */
    fun liftReaching(node: String): LiftSlot? = lifts.firstOrNull { it.toNode == node }

    // --- Pueblo y edificios ---
    val ticketOffice = P(0.500f, 0.955f)
    val spawnPoint = P(0.500f, 0.940f)
    val exitPoint = P(0.500f, 0.995f)
    val serviceSpots: Map<String, P> = mapOf(
        "cafeteria" to P(0.395f, 0.958f),
        "alquiler" to P(0.605f, 0.958f),
        "escuela" to P(0.300f, 0.958f),
        "tienda" to P(0.700f, 0.958f),
        "restaurante" to P(0.560f, 0.150f),
        "apres" to P(0.205f, 0.958f),
    )

    // --- Relieve (solo decorativo) ---
    val mainMountain: List<P> = listOf(
        P(-0.25f, 1.10f), P(-0.25f, 0.86f), P(-0.05f, 0.74f), P(0.08f, 0.60f), P(0.17f, 0.47f),
        P(0.27f, 0.35f), P(0.36f, 0.25f), P(0.44f, 0.16f), P(0.50f, 0.095f), P(0.56f, 0.15f),
        P(0.63f, 0.22f), P(0.70f, 0.215f), P(0.78f, 0.18f), P(0.86f, 0.21f), P(0.92f, 0.29f),
        P(0.99f, 0.40f), P(1.07f, 0.55f), P(1.25f, 0.80f), P(1.25f, 1.10f),
    )
    val mainShadow: List<P> = listOf(
        P(0.50f, 0.095f), P(0.56f, 0.15f), P(0.63f, 0.22f), P(0.70f, 0.215f), P(0.78f, 0.18f),
        P(0.86f, 0.21f), P(0.92f, 0.29f), P(0.99f, 0.40f), P(1.07f, 0.55f), P(1.25f, 0.80f),
        P(1.25f, 1.10f), P(0.80f, 1.10f), P(0.66f, 0.70f), P(0.60f, 0.45f), P(0.55f, 0.25f),
    )
    val hill: List<P> = listOf(
        P(0.12f, 1.10f), P(0.12f, 0.95f), P(0.22f, 0.88f), P(0.30f, 0.81f), P(0.37f, 0.772f),
        P(0.42f, 0.762f), P(0.50f, 0.748f), P(0.58f, 0.738f), P(0.64f, 0.742f), P(0.70f, 0.79f),
        P(0.78f, 0.86f), P(0.88f, 0.95f), P(0.88f, 1.10f),
    )
    val hillShadow: List<P> = listOf(
        P(0.58f, 0.738f), P(0.64f, 0.742f), P(0.70f, 0.79f), P(0.78f, 0.86f), P(0.88f, 0.95f),
        P(0.88f, 1.10f), P(0.70f, 1.10f), P(0.63f, 0.86f),
    )
    val backgroundMountains: List<List<P>> = listOf(
        listOf(P(-0.30f, 1.0f), P(-0.05f, 0.52f), P(0.06f, 0.40f), P(0.16f, 0.50f), P(0.32f, 1.0f)),
        listOf(P(0.70f, 1.0f), P(0.86f, 0.30f), P(0.94f, 0.15f), P(1.04f, 0.26f), P(1.30f, 1.0f)),
    )
    /** Línea superior de la plaza del pueblo. */
    const val PLAZA_TOP = 0.925f

    /** Por encima de esta altura la montaña sale velada mientras la zona siguiente esté cerrada. */
    fun fogLimitY(unlockedZone: Int): Float = when (unlockedZone) {
        1 -> 1.2f
        2 -> 0.42f
        else -> -1f
    }

    /** Dónde se rotula la zona cerrada siguiente. */
    fun zoneLabelPos(zone: Int): P = if (zone == 2) P(0.50f, 0.60f) else P(0.50f, 0.30f)

    /** Rectángulo (izq, arriba, der, abajo) que la cámara debe mostrar con cada zona abierta. */
    fun cameraRect(unlockedZone: Int): FloatArray = when (unlockedZone) {
        1 -> floatArrayOf(0.235f, 0.655f, 0.765f, 0.990f)
        2 -> floatArrayOf(0.030f, 0.360f, 0.970f, 0.990f)
        else -> floatArrayOf(-0.020f, 0.060f, 1.020f, 0.990f)
    }
}
