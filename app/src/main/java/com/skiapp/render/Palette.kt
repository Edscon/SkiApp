package com.skiapp.render

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.skiapp.data.Difficulty

/**
 * Paleta pintada (mejora visual 3): la luz de la tarde llega de arriba a la izquierda. Lo que da el
 * sol es cálido (crema, melocotón, dorado) y lo que queda en sombra, frío (lavanda, azul violeta):
 * no hay gris neutro. Entre la luz y la sombra, un borde coral. Lo importante va más saturado: los
 * esquiadores, la cola, las pistas y la Taquilla. El naranja y el rojo de la cola no los usa nada
 * más en la montaña ([QueueWait], [QueueAngry]); `PaletteTest` lo vigila.
 */
object Palette {
    // --- Cielo: de azul arriba a albaricoque en el horizonte, con el resplandor del sol ---
    val SkyTop = Color(0xFF9FB3E6)
    val SkyMid = Color(0xFFCDC3EA)
    val SkyLow = Color(0xFFFADBC4)
    val SunGlow = Color(0xFFFFE9C6)

    // --- Lejanía: más azul y más clara cuanto más lejos (perspectiva aérea) ---
    /** La cordillera lejana: arriba y en su pie, con la bruma del horizonte. */
    val FarRange = Color(0xFFCBC4E8)
    val FarRangeLow = Color(0xFFEDD6DA)
    /** Las montañas del fondo: arriba y abajo. */
    val BackMountain = Color(0xFFABAEDC)
    val BackMountainLow = Color(0xFFDCC9DF)

    // --- Nieve al sol, en sombra y entre las dos ---
    /** La nieve de las cimas, melocotón con el sol de la tarde. */
    val SnowTop = Color(0xFFFFE3C9)
    /** La nieve al sol, a media ladera: el tono de la montaña. */
    val SnowLit = Color(0xFFFFF1E2)
    /** La nieve al sol junto a la plaza. */
    val SnowLow = Color(0xFFFBF3EC)
    /** Blanco cálido: el aro de los esquiadores, el borde de las pistas, las cabinas y los brillos. */
    val Snow = Color(0xFFFFFCF6)
    /** La ladera en sombra, lavanda, y su parte de abajo, más cálida por la luz que rebota en la nieve. */
    val MountainShadow = Color(0xFFB9B1E0)
    val ShadowLow = Color(0xFFD3C5E8)
    /** Las pinceladas de la sombra: más honda, violeta, y más fría, azul. */
    val ShadowDeep = Color(0xFFA69ED8)
    val ShadowCool = Color(0xFFA8B5E8)
    /** El borde entre la luz y la sombra, coral. */
    val Terminator = Color(0xFFF4A3A0)
    /** La luz de borde de la cresta, dorada. */
    val Rim = Color(0xFFFFD08A)
    /** Los destellos de la nieve al sol. */
    val Sparkle = Color(0xFFFFF8E8)

    // --- Plaza ---
    val Plaza = Color(0xFFF6ECE2)
    /** La sombra del borde de nieve entre la montaña y la plaza, en dos tonos. */
    val BankShadow = Color(0xFFC7BDE3)
    val BankShade = Color(0xFFDED4EC)
    /** El paseo de la plaza, por donde se anda, y los caminos que bajan a él. */
    val Walkway = Color(0xFFE5D4D0)

    // --- Pinos ---
    /** Copa al sol y en sombra, tronco y la nieve de la copa (al sol y en sombra). */
    val Pine = Color(0xFF4F8A72)
    val PineShade = Color(0xFF2B5462)
    val Trunk = Color(0xFF7A4E3D)
    val PineSnow = Color(0xFFFFF6EA)
    val PineSnowShade = Color(0xFFD9D0F0)

    // --- Edificios ---
    /** Madera cálida; su borde de arriba al sol; su lado en sombra; la sombra que proyectan. */
    val Building = Color(0xFF9A5E4A)
    val BuildingTop = Color(0xFFC98A69)
    val BuildingShade = Color(0xFF74485A)
    val CastShadow = Color(0xFF5B4F9A)
    /** La Taquilla, dorada (lo que se toca en la montaña), con el icono en [Ink], su borde al sol y su lado en sombra. */
    val Taquilla = Color(0xFFF2B640)
    val TaquillaTop = Color(0xFFFFD98A)
    val TaquillaShade = Color(0xFFBF8A4C)

    // --- Remontes ---
    val Cable = Color(0xFF463C5A)
    /** El brillo del cable del lado del sol. */
    val CableLight = Color(0xFFF6DDB6)
    /** Sillas de los telesillas: más claras que el cable, para que se vean sus pasajeros (≥ 3:1). */
    val Chair = Color(0xFF7D7398)
    /** Cinta transportadora: se ve construida sobre la nieve y la plaza (≥ 2,5:1). */
    val Conveyor = Color(0xFF978CAB)
    /** Ventanas de las cabinas, encendidas. */
    val Window = Color(0xFFFFE2A0)
    /** La franja de abajo de las cabinas del teleférico, verde azulado: no se confunde con nada. */
    val Tram = Color(0xFF2E6E78)

    // --- Decorado ---
    /** Glaciar y lago helado. */
    val Ice = Color(0xFFCADCF2)
    val Lake = Color(0xFFB7CDEB)
    val LakeEdge = Color(0xFF93AEDA)

    // --- Señales: pistas, puntos, colas y destellos ---
    val Green = Color(0xFF2E9A68)
    val Blue = Color(0xFF3567D2)
    /** Carmesí: se separa del rojo de la cola. */
    val Red = Color(0xFFB91C3C)
    /** Azul noche en vez de negro neutro. */
    val Black = Color(0xFF25213A)
    /** Snowpark: morado. */
    val Park = Color(0xFF8A4BB4)
    val ParkShadow = Color(0xFF5A2C78)
    /** La cola a los 8 s y a los 14 s: en la montaña, solo la cola los usa. */
    val QueueWait = Color(0xFFFF8A00)
    val QueueAngry = Color(0xFFE53935)
    /** Destello de una compra en la montaña: dorado, no naranja. */
    val Flash = Color(0xFFFFC766)
    /** Puntos y texto. */
    val Ink = Color(0xFF24224A)
    /** Texto secundario: contraste ≥ 4,5:1 sobre las tarjetas y sobre la nieve. */
    val Muted = Color(0xFF5D5878)
    val Dashed = Color(0xFFB3A9CC)
    val DashedFaint = Color(0xFFCEC6E0)

    // --- Nevada y nube ---
    /** El velo de la nevada (azul violeta), los copos (blanco cálido) y su borde lavanda, que es también el de la nube. */
    val Veil = Color(0xFF3F3A7A)
    val Flake = Color(0xFFFFFBF4)
    val FlakeHalo = Color(0xFFA9A0D6)
    /** La nube: crema, con la panza lavanda debajo y la luz dorada del sol arriba a la izquierda. */
    val Cloud = Color(0xFFFFF7EC)
    val CloudUnder = Color(0xFFCBC1E6)
    val CloudRim = Color(0xFFFFD49A)

    // --- Interfaz: el blanco cálido de la tarde ---
    /** El fondo de la pantalla: crema, como la nieve al sol (antes, azul muy pálido). */
    val Background = Color(0xFFF7F0E8)
    /** Tarjetas, hojas, diálogos, avisos y el panel de compras: blanco cálido (antes, blanco). */
    val Card = Color(0xFFFFFBF6)
    /** Verde oscurecido para texto pequeño: contraste ≥ 4,5:1 sobre las tarjetas y el fondo. */
    val GreenText = Color(0xFF1E7A44)
    /** Rojo para texto sobre las tarjetas (6,3:1, AA): las bajadas de «Ingresos ahora». */
    val RedText = Color(0xFFB3261E)
    /** Botones y dinero: el naranja de la tarde, algo más suave que antes; el texto, en tinta (6:1). */
    val Accent = Color(0xFFF28A24)
    /**
     * El acento oscurecido para texto e iconos: ≥ 4,5:1 sobre las tarjetas, el fondo y el naranja
     * suave de [AccentSoft]. Es también el del «+5 €» en la montaña.
     */
    val AccentText = Color(0xFFA14D0A)
    /** Fondo naranja suave (lo que ya se puede pagar). */
    val AccentSoft = Color(0xFFFCE4C8)
    /** La estrella de la mejor opción: algo más oscura que [Accent], contraste ≥ 3:1 sobre las tarjetas. */
    val Star = Color(0xFFDE7300)
    /** Avisos de la interfaz y el halo de una pista saturada, que también es un atasco: el rojo de la cola. */
    val Alert = QueueAngry

    fun difficulty(d: Difficulty): Color = when (d) {
        Difficulty.GREEN -> Green
        Difficulty.BLUE -> Blue
        Difficulty.RED -> Red
        Difficulty.BLACK -> Black
        Difficulty.PARK -> Park
    }

    /**
     * Tonos con los que se hace el degradado del cielo, mezclados en Oklab ([skyAt]): así el paso del
     * lavanda al albaricoque no se agrisa por el camino.
     */
    const val SKY_STOPS = 8
    /** Dónde está [SkyMid] entre [SkyTop] y [SkyLow] (0 arriba, 1 abajo). */
    const val SKY_MID_AT = 0.55f

    /** El cielo a la altura [t] (0 arriba, 1 abajo), mezclado en Oklab entre sus tres tonos. */
    fun skyAt(t: Float): Color =
        if (t <= SKY_MID_AT) lerp(SkyTop, SkyMid, t / SKY_MID_AT)
        else lerp(SkyMid, SkyLow, (t - SKY_MID_AT) / (1f - SKY_MID_AT))

    /**
     * Todos los colores que se pintan en la montaña salvo los de la cola, por su nombre: para los
     * tests (`PaletteTest`).
     */
    val scene: Map<String, Color> by lazy {
        mapOf(
            "SkyTop" to SkyTop, "SkyMid" to SkyMid, "SkyLow" to SkyLow, "SunGlow" to SunGlow,
            "FarRange" to FarRange, "FarRangeLow" to FarRangeLow, "BackMountain" to BackMountain,
            "BackMountainLow" to BackMountainLow, "SnowTop" to SnowTop, "SnowLit" to SnowLit, "SnowLow" to SnowLow,
            "Snow" to Snow, "MountainShadow" to MountainShadow, "ShadowLow" to ShadowLow,
            "ShadowDeep" to ShadowDeep, "ShadowCool" to ShadowCool, "Terminator" to Terminator,
            "Rim" to Rim, "Sparkle" to Sparkle, "Plaza" to Plaza, "BankShadow" to BankShadow, "BankShade" to BankShade,
            "Walkway" to Walkway, "Pine" to Pine, "PineShade" to PineShade, "Trunk" to Trunk, "PineSnow" to PineSnow,
            "PineSnowShade" to PineSnowShade, "Building" to Building, "BuildingTop" to BuildingTop,
            "BuildingShade" to BuildingShade, "CastShadow" to CastShadow, "Taquilla" to Taquilla,
            "TaquillaTop" to TaquillaTop, "TaquillaShade" to TaquillaShade, "Cable" to Cable, "CableLight" to CableLight, "Chair" to Chair,
            "Conveyor" to Conveyor, "Window" to Window, "Tram" to Tram, "Ice" to Ice, "Lake" to Lake,
            "LakeEdge" to LakeEdge, "Green" to Green, "Blue" to Blue, "Red" to Red, "Black" to Black, "Park" to Park,
            "ParkShadow" to ParkShadow, "Flash" to Flash, "Ink" to Ink, "Muted" to Muted, "Dashed" to Dashed,
            "DashedFaint" to DashedFaint, "Veil" to Veil, "Flake" to Flake, "FlakeHalo" to FlakeHalo, "Cloud" to Cloud,
            "CloudUnder" to CloudUnder, "CloudRim" to CloudRim, "AccentText" to AccentText,
        )
    }
}
