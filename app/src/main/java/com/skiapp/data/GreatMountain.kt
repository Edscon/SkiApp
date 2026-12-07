package com.skiapp.data

import com.skiapp.data.MountainMap.Companion.BASE
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Mapa de la Gran Estación: una cordillera con dos picos, un glaciar y un lago helado, en cuatro
 * zonas (Valle → Lagos → Glaciar → Picos). El teleférico une los dos picos.
 */
object GreatMountain {
    // Estaciones superiores (nodos).
    private val V1 = P(0.390f, 0.785f) // El Valle
    private val V2 = P(0.625f, 0.765f) // La Solana
    private val V3 = P(0.230f, 0.800f) // Los Abedules
    private val L1 = P(0.180f, 0.585f) // El Ibón
    private val L2 = P(0.820f, 0.565f) // La Laguna
    private val G1 = P(0.300f, 0.330f) // La Morrena
    private val G2 = P(0.700f, 0.300f) // Los Seracs
    private val G3 = P(0.500f, 0.420f) // El Hielo
    private val K1 = P(0.300f, 0.100f) // Pico Norte
    private val K2 = P(0.720f, 0.085f) // Pico Sur

    private val range = listOf(
        P(-0.25f, 1.10f), P(-0.25f, 0.80f), P(-0.08f, 0.66f), P(0.05f, 0.52f), P(0.14f, 0.40f),
        P(0.21f, 0.26f), P(0.26f, 0.15f), P(0.30f, 0.075f), P(0.34f, 0.12f), P(0.40f, 0.17f),
        P(0.47f, 0.20f), P(0.52f, 0.205f), P(0.58f, 0.16f), P(0.65f, 0.10f), P(0.72f, 0.060f),
        P(0.79f, 0.11f), P(0.86f, 0.18f), P(0.93f, 0.28f), P(1.00f, 0.40f), P(1.08f, 0.56f),
        P(1.25f, 0.78f), P(1.25f, 1.10f),
    )
    private val northShadow = listOf(
        P(0.30f, 0.075f), P(0.34f, 0.12f), P(0.40f, 0.17f), P(0.47f, 0.20f), P(0.43f, 0.25f),
        P(0.36f, 0.23f), P(0.32f, 0.16f),
    )
    private val southShadow = listOf(
        P(0.72f, 0.060f), P(0.79f, 0.11f), P(0.86f, 0.18f), P(0.93f, 0.28f), P(1.00f, 0.40f),
        P(1.08f, 0.56f), P(1.25f, 0.78f), P(1.25f, 1.10f), P(0.86f, 1.10f), P(0.80f, 0.70f),
        P(0.77f, 0.42f), P(0.745f, 0.20f),
    )
    private val glacier = listOf(
        P(0.555f, 0.190f), P(0.610f, 0.140f), P(0.665f, 0.110f), P(0.690f, 0.160f), P(0.672f, 0.240f),
        P(0.630f, 0.320f), P(0.585f, 0.390f), P(0.545f, 0.430f), P(0.520f, 0.400f), P(0.530f, 0.330f),
        P(0.540f, 0.250f),
    )
    private val lake = ellipse(P(0.400f, 0.665f), rx = 0.085f, ry = 0.026f)
    private val hill = listOf(
        P(0.02f, 1.10f), P(0.02f, 0.96f), P(0.10f, 0.89f), P(0.18f, 0.825f), P(0.24f, 0.795f),
        P(0.30f, 0.785f), P(0.39f, 0.778f), P(0.50f, 0.765f), P(0.60f, 0.756f), P(0.66f, 0.760f),
        P(0.72f, 0.790f), P(0.80f, 0.850f), P(0.90f, 0.930f), P(0.98f, 0.980f), P(0.98f, 1.10f),
    )
    private val hillShadow = listOf(
        P(0.60f, 0.756f), P(0.66f, 0.760f), P(0.72f, 0.790f), P(0.80f, 0.850f), P(0.90f, 0.930f),
        P(0.98f, 0.980f), P(0.98f, 1.10f), P(0.76f, 1.10f), P(0.68f, 0.880f),
    )

    val map = MountainMap(
        startLift = "valle",
        startSlope = "corzo",
        lifts = listOf(
            LiftSlot("valle", zone = 1, minType = 0, fromNode = BASE, toNode = "v1",
                bottom = P(0.445f, 0.918f), top = V1, mainSlope = "corzo", queueDir = 1),
            LiftSlot("solana", zone = 1, minType = 1, fromNode = BASE, toNode = "v2",
                bottom = P(0.575f, 0.918f), top = V2, mainSlope = "solana", queueDir = 1),
            LiftSlot("abedul", zone = 1, minType = 1, fromNode = BASE, toNode = "v3",
                bottom = P(0.285f, 0.918f), top = V3, mainSlope = "abedul", queueDir = 1),
            LiftSlot("ibon", zone = 2, minType = 1, fromNode = BASE, toNode = "l1",
                bottom = P(0.125f, 0.918f), top = L1, mainSlope = "ibon", queueDir = 1),
            LiftSlot("laguna", zone = 2, minType = 1, fromNode = BASE, toNode = "l2",
                bottom = P(0.875f, 0.918f), top = L2, mainSlope = "laguna", queueDir = -1),
            LiftSlot("morrena", zone = 3, minType = 2, fromNode = "l1", toNode = "g1",
                bottom = L1, top = G1, mainSlope = "morrena", requiresLift = "ibon", queueDir = -1),
            LiftSlot("seracs", zone = 3, minType = 2, fromNode = "l2", toNode = "g2",
                bottom = L2, top = G2, mainSlope = "seracs", requiresLift = "laguna", queueDir = 1),
            LiftSlot("hielo", zone = 3, minType = 2, fromNode = "v2", toNode = "g3",
                bottom = V2, top = G3, mainSlope = "hielo", requiresLift = "solana", queueDir = 1),
            LiftSlot("pico_norte", zone = 4, minType = 3, fromNode = "g1", toNode = "k1",
                bottom = G1, top = K1, mainSlope = "norte", requiresLift = "morrena", queueDir = -1),
            // De pico a pico: empieza ya como teleférico (tipo 6).
            LiftSlot("teleferico", zone = 4, minType = 6, fromNode = "k1", toNode = "k2",
                bottom = K1, top = K2, mainSlope = "vertigo", requiresLift = "pico_norte", queueDir = -1),
        ),
        slopes = listOf(
            // Valle
            SlopeSlot("corzo", 1, Difficulty.GREEN, "v1", BASE, V1, P(0.340f, 0.810f), P(0.320f, 0.870f), P(0.360f, 0.915f)),
            SlopeSlot("liebre", 1, Difficulty.GREEN, "v1", BASE, V1, P(0.440f, 0.815f), P(0.505f, 0.862f), P(0.495f, 0.915f)),
            SlopeSlot("solana", 1, Difficulty.BLUE, "v2", BASE, V2, P(0.690f, 0.790f), P(0.715f, 0.870f), P(0.690f, 0.915f)),
            SlopeSlot("arroyo", 1, Difficulty.BLUE, "v2", BASE, V2, P(0.585f, 0.800f), P(0.525f, 0.865f), P(0.520f, 0.915f)),
            SlopeSlot("abedul", 1, Difficulty.RED, "v3", BASE, V3, P(0.170f, 0.830f), P(0.175f, 0.880f), P(0.215f, 0.915f)),
            // Lagos
            SlopeSlot("ibon", 2, Difficulty.BLUE, "l1", BASE, L1, P(0.090f, 0.670f), P(0.040f, 0.820f), P(0.060f, 0.915f)),
            SlopeSlot("nutria", 2, Difficulty.RED, "l1", "v3", L1, P(0.215f, 0.660f), P(0.250f, 0.730f), V3),
            SlopeSlot("laguna", 2, Difficulty.BLUE, "l2", BASE, L2, P(0.910f, 0.660f), P(0.960f, 0.820f), P(0.940f, 0.915f)),
            SlopeSlot("garza", 2, Difficulty.RED, "l2", BASE, L2, P(0.770f, 0.650f), P(0.800f, 0.800f), P(0.790f, 0.915f)),
            SlopeSlot("parque", 2, Difficulty.PARK, "l2", "v2", L2, P(0.740f, 0.600f), P(0.680f, 0.680f), V2),
            // Glaciar
            SlopeSlot("morrena", 3, Difficulty.RED, "g1", "l1", G1, P(0.240f, 0.410f), P(0.170f, 0.490f), L1),
            SlopeSlot("grieta", 3, Difficulty.BLACK, "g3", "l1", G3, P(0.420f, 0.470f), P(0.290f, 0.500f), L1),
            SlopeSlot("seracs", 3, Difficulty.BLACK, "g2", "l2", G2, P(0.790f, 0.370f), P(0.850f, 0.470f), L2),
            SlopeSlot("hielo", 3, Difficulty.RED, "g3", "v2", G3, P(0.560f, 0.520f), P(0.660f, 0.640f), V2),
            SlopeSlot("cornisa", 3, Difficulty.PARK, "g2", "l2", G2, P(0.660f, 0.400f), P(0.720f, 0.500f), L2),
            // Picos
            SlopeSlot("norte", 4, Difficulty.BLACK, "k1", "g1", K1, P(0.370f, 0.160f), P(0.380f, 0.260f), G1),
            SlopeSlot("corredor", 4, Difficulty.BLACK, "k1", "g1", K1, P(0.230f, 0.150f), P(0.200f, 0.250f), G1),
            SlopeSlot("vertigo", 4, Difficulty.BLACK, "k2", "g2", K2, P(0.705f, 0.160f), P(0.640f, 0.230f), G2),
            SlopeSlot("helada", 4, Difficulty.RED, "k2", "g3", K2, P(0.620f, 0.170f), P(0.540f, 0.300f), G3),
            SlopeSlot("gran_bajada", 4, Difficulty.BLACK, "k2", BASE, K2, P(0.900f, 0.200f), P(1.030f, 0.600f), P(0.985f, 0.915f)),
        ),
        ticketOffice = P(0.500f, 0.955f),
        // Los servicios del pueblo van en la fila de la plaza: la Taquilla en medio y los demás a sus
        // lados, a la misma distancia (0,12 los primeros y 0,11 entre uno y el siguiente).
        serviceSpots = mapOf(
            "cafeteria" to P(0.380f, 0.958f),
            "alquiler" to P(0.620f, 0.958f),
            "escuela" to P(0.270f, 0.958f),
            "tienda" to P(0.730f, 0.958f),
            "apres" to P(0.160f, 0.958f),
            "restaurante" to P(0.625f, 0.462f),
            "balneario" to P(0.505f, 0.660f),
            "helisqui" to P(0.740f, 0.210f),
        ),
        behind = listOf(
            Shape(listOf(P(-0.35f, 1.0f), P(-0.12f, 0.42f), P(-0.02f, 0.30f), P(0.10f, 0.40f), P(0.25f, 1.0f)), Fill.BACK),
            Shape(listOf(P(0.75f, 1.0f), P(0.92f, 0.25f), P(1.02f, 0.14f), P(1.12f, 0.26f), P(1.35f, 1.0f)), Fill.BACK),
        ),
        mountain = range,
        onMountain = listOf(
            Shape(northShadow, Fill.SHADOW),
            Shape(southShadow, Fill.SHADOW),
            Shape(glacier, Fill.ICE),
            Shape(lake, Fill.LAKE),
        ),
        front = listOf(Shape(hill, Fill.SNOW), Shape(hillShadow, Fill.SHADOW)),
        plazaTop = 0.925f,
        fog = listOf(1.2f, 0.53f, 0.25f, -1f),
        labels = listOf(P(0.50f, 0.66f), P(0.50f, 0.66f), P(0.50f, 0.40f), P(0.50f, 0.17f)),
        cameras = listOf(
            floatArrayOf(0.150f, 0.700f, 0.850f, 0.990f),
            floatArrayOf(0.020f, 0.470f, 0.980f, 0.990f),
            floatArrayOf(-0.020f, 0.220f, 1.020f, 0.990f),
            floatArrayOf(-0.030f, 0.030f, 1.030f, 0.990f),
        ),
        // Pinos (solo decorativos), de atrás adelante. Los sacó una vez un script con las reglas de
        // `PineRules` (los tests de la base) y se quedan fijos.
        pines = listOf(
            P(0.878f, 0.514f), P(0.908f, 0.514f), P(0.140f, 0.517f), P(0.121f, 0.521f), P(0.082f, 0.524f),
            P(0.113f, 0.534f), P(0.440f, 0.564f), P(0.354f, 0.564f), P(0.643f, 0.567f), P(0.670f, 0.567f),
            P(0.464f, 0.570f), P(0.331f, 0.574f), P(0.691f, 0.584f), P(0.394f, 0.586f), P(0.050f, 0.586f),
            P(0.029f, 0.587f), P(0.362f, 0.590f), P(0.479f, 0.590f), P(0.667f, 0.596f), P(0.019f, 0.601f),
            P(0.336f, 0.602f), P(0.650f, 0.603f), P(0.447f, 0.615f), P(-0.005f, 0.620f), P(0.386f, 0.620f),
            P(0.346f, 0.621f), P(0.323f, 0.622f), P(0.497f, 0.622f), P(0.370f, 0.628f), P(0.410f, 0.633f),
            P(-0.017f, 0.638f), P(0.252f, 0.644f), P(0.033f, 0.644f), P(0.285f, 0.646f), P(0.059f, 0.648f),
            P(-0.001f, 0.667f), P(0.068f, 0.668f), P(0.043f, 0.694f), P(0.003f, 0.696f), P(0.281f, 0.706f),
            P(0.474f, 0.726f), P(0.748f, 0.727f), P(0.372f, 0.729f), P(0.018f, 0.732f), P(0.491f, 0.733f),
            P(0.434f, 0.734f), P(0.409f, 0.746f), P(-0.012f, 0.746f), P(0.027f, 0.765f), P(0.001f, 0.772f),
            P(-0.002f, 0.791f), P(0.017f, 0.796f), P(0.751f, 0.844f),
        ),
    )

    private fun ellipse(c: P, rx: Float, ry: Float, n: Int = 20): List<P> = List(n) { i ->
        val a = 2.0 * PI * i / n
        P(c.x + rx * cos(a).toFloat(), c.y + ry * sin(a).toFloat())
    }
}
