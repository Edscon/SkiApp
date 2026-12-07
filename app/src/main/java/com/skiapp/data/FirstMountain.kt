package com.skiapp.data

import com.skiapp.data.MountainMap.Companion.BASE

/** Mapa de la primera estación: una colina para empezar y una montaña con tres zonas. */
object FirstMountain {
    // Estaciones superiores (nodos).
    private val P1 = P(0.395f, 0.780f) // Debutantes
    private val P2 = P(0.615f, 0.752f) // El Prado
    private val M1 = P(0.255f, 0.505f) // El Collado
    private val M2 = P(0.745f, 0.470f) // El Bosque
    private val S1 = P(0.500f, 0.125f) // La Cumbre
    private val S2 = P(0.835f, 0.265f) // El Glaciar

    private val mainMountain = listOf(
        P(-0.25f, 1.10f), P(-0.25f, 0.86f), P(-0.05f, 0.74f), P(0.08f, 0.60f), P(0.17f, 0.47f),
        P(0.27f, 0.35f), P(0.36f, 0.25f), P(0.44f, 0.16f), P(0.50f, 0.095f), P(0.56f, 0.15f),
        P(0.63f, 0.22f), P(0.70f, 0.215f), P(0.78f, 0.18f), P(0.86f, 0.21f), P(0.92f, 0.29f),
        P(0.99f, 0.40f), P(1.07f, 0.55f), P(1.25f, 0.80f), P(1.25f, 1.10f),
    )
    private val mainShadow = listOf(
        P(0.50f, 0.095f), P(0.56f, 0.15f), P(0.63f, 0.22f), P(0.70f, 0.215f), P(0.78f, 0.18f),
        P(0.86f, 0.21f), P(0.92f, 0.29f), P(0.99f, 0.40f), P(1.07f, 0.55f), P(1.25f, 0.80f),
        P(1.25f, 1.10f), P(0.80f, 1.10f), P(0.66f, 0.70f), P(0.60f, 0.45f), P(0.55f, 0.25f),
    )
    private val hill = listOf(
        P(0.12f, 1.10f), P(0.12f, 0.95f), P(0.22f, 0.88f), P(0.30f, 0.81f), P(0.37f, 0.772f),
        P(0.42f, 0.762f), P(0.50f, 0.748f), P(0.58f, 0.738f), P(0.64f, 0.742f), P(0.70f, 0.79f),
        P(0.78f, 0.86f), P(0.88f, 0.95f), P(0.88f, 1.10f),
    )
    private val hillShadow = listOf(
        P(0.58f, 0.738f), P(0.64f, 0.742f), P(0.70f, 0.79f), P(0.78f, 0.86f), P(0.88f, 0.95f),
        P(0.88f, 1.10f), P(0.70f, 1.10f), P(0.63f, 0.86f),
    )

    val map = MountainMap(
        startLift = "debutantes",
        startSlope = "conejo",
        lifts = listOf(
            LiftSlot("debutantes", zone = 1, minType = 0, fromNode = BASE, toNode = "p1",
                bottom = P(0.445f, 0.918f), top = P1, mainSlope = "conejo", queueDir = 1),
            LiftSlot("prado", zone = 1, minType = 1, fromNode = BASE, toNode = "p2",
                bottom = P(0.575f, 0.918f), top = P2, mainSlope = "prado", queueDir = 1),
            LiftSlot("collado", zone = 2, minType = 1, fromNode = BASE, toNode = "m1",
                bottom = P(0.165f, 0.918f), top = M1, mainSlope = "pinar", queueDir = 1),
            LiftSlot("bosque", zone = 2, minType = 1, fromNode = BASE, toNode = "m2",
                bottom = P(0.835f, 0.918f), top = M2, mainSlope = "bosque", queueDir = 1),
            LiftSlot("cumbre", zone = 3, minType = 2, fromNode = "m1", toNode = "s1",
                bottom = M1, top = S1, mainSlope = "cumbre", requiresLift = "collado", queueDir = -1),
            LiftSlot("glaciar", zone = 3, minType = 2, fromNode = "m2", toNode = "s2",
                bottom = M2, top = S2, mainSlope = "glaciar", requiresLift = "bosque", queueDir = 1),
        ),
        slopes = listOf(
            SlopeSlot("conejo", 1, Difficulty.GREEN, "p1", BASE, P1, P(0.345f, 0.800f), P(0.300f, 0.870f), P(0.335f, 0.915f)),
            SlopeSlot("ardilla", 1, Difficulty.GREEN, "p1", BASE, P1, P(0.440f, 0.810f), P(0.515f, 0.865f), P(0.500f, 0.915f)),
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
        ),
        ticketOffice = P(0.500f, 0.955f),
        // Los servicios del pueblo van en la fila de la plaza: la Taquilla en medio y los demás a sus
        // lados, a la misma distancia (0,12 los primeros y 0,11 entre uno y el siguiente).
        serviceSpots = mapOf(
            "cafeteria" to P(0.380f, 0.958f),
            "alquiler" to P(0.620f, 0.958f),
            "escuela" to P(0.270f, 0.958f),
            "tienda" to P(0.730f, 0.958f),
            "restaurante" to P(0.515f, 0.258f),
            "apres" to P(0.160f, 0.958f),
        ),
        behind = listOf(
            Shape(listOf(P(-0.30f, 1.0f), P(-0.05f, 0.52f), P(0.06f, 0.40f), P(0.16f, 0.50f), P(0.32f, 1.0f)), Fill.BACK),
            Shape(listOf(P(0.70f, 1.0f), P(0.86f, 0.30f), P(0.94f, 0.15f), P(1.04f, 0.26f), P(1.30f, 1.0f)), Fill.BACK),
        ),
        mountain = mainMountain,
        onMountain = listOf(Shape(mainShadow, Fill.SHADOW)),
        front = listOf(Shape(hill, Fill.SNOW), Shape(hillShadow, Fill.SHADOW)),
        plazaTop = 0.925f,
        fog = listOf(1.2f, 0.42f, -1f),
        labels = listOf(P(0.50f, 0.60f), P(0.50f, 0.60f), P(0.50f, 0.30f)),
        cameras = listOf(
            floatArrayOf(0.235f, 0.655f, 0.765f, 0.990f),
            floatArrayOf(0.030f, 0.360f, 0.970f, 0.990f),
            floatArrayOf(-0.020f, 0.060f, 1.020f, 0.990f),
        ),
        // Pinos (solo decorativos), de atrás adelante. Los sacó una vez un script con las reglas de
        // `PineRules` (los tests de la base) y se quedan fijos.
        pines = listOf(
            P(0.875f, 0.499f), P(0.889f, 0.515f), P(0.893f, 0.533f), P(0.861f, 0.550f), P(0.906f, 0.552f),
            P(0.156f, 0.561f), P(0.389f, 0.564f), P(0.627f, 0.565f), P(0.451f, 0.568f), P(0.342f, 0.568f),
            P(0.553f, 0.570f), P(0.654f, 0.576f), P(0.119f, 0.577f), P(0.612f, 0.579f), P(0.478f, 0.580f),
            P(0.324f, 0.583f), P(0.138f, 0.584f), P(0.377f, 0.586f), P(0.410f, 0.592f), P(0.664f, 0.593f),
            P(0.630f, 0.595f), P(0.553f, 0.595f), P(0.349f, 0.599f), P(0.119f, 0.602f), P(0.603f, 0.602f),
            P(0.396f, 0.602f), P(0.476f, 0.606f), P(0.532f, 0.613f), P(0.424f, 0.614f), P(0.500f, 0.615f),
            P(0.642f, 0.616f), P(0.551f, 0.616f), P(0.661f, 0.617f), P(0.358f, 0.617f), P(0.105f, 0.618f),
            P(0.390f, 0.624f), P(0.084f, 0.628f), P(0.569f, 0.629f), P(0.613f, 0.630f), P(0.664f, 0.640f),
            P(0.924f, 0.643f), P(0.074f, 0.650f), P(0.067f, 0.671f), P(0.039f, 0.679f), P(0.075f, 0.687f),
            P(0.923f, 0.688f), P(0.316f, 0.691f), P(0.022f, 0.712f), P(0.428f, 0.721f), P(0.494f, 0.722f),
            P(0.004f, 0.722f), P(0.360f, 0.723f), P(0.060f, 0.727f), P(0.459f, 0.728f), P(0.043f, 0.730f),
            P(0.378f, 0.734f), P(0.327f, 0.730f), P(0.003f, 0.742f), P(0.054f, 0.752f), P(0.006f, 0.775f),
            P(0.042f, 0.778f), P(0.021f, 0.785f), P(0.276f, 0.833f), P(0.275f, 0.871f), P(0.275f, 0.918f),
        ),
    )
}
