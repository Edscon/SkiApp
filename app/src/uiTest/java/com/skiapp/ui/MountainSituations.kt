package com.skiapp.ui

import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
import com.skiapp.render.Selection

/**
 * Una situación de las capturas de la montaña: la partida, lo seleccionado y cuántos frames se
 * dejan pasar. Con [then], tras [frames] frames la partida pasa a ser esa (una compra a mitad) y se
 * dejan otros [framesAfter].
 */
class Situation(
    val name: String,
    val state: GameState,
    val selection: Selection? = null,
    val intro: Boolean = false,
    val frames: Int = 40,
    val then: GameState? = null,
    val framesAfter: Int = 0,
)

/**
 * Las 12 situaciones de las capturas de la montaña. Las usan `MountainScreenshotTest` (la montaña
 * sola) y `PhoneShotsTest` (la pantalla entera, al tamaño de un móvil), con el mismo nombre.
 */
object MountainSituations {
    val inicio = Situation("01_inicio", GameEngine.newGame().copy(generators = mapOf("taquillero" to 2), taps = 40))

    val cola = Situation(
        "02_cola",
        GameEngine.newGame().copy(generators = mapOf("taquillero" to 9, "cartel" to 1), reputation = 1.5),
    )

    val zonaMedia = Situation(
        "03_zona_media",
        GameEngine.newGame().copy(
            zone = 2,
            generators = mapOf("taquillero" to 25, "cartel" to 12, "web" to 2),
            lifts = mapOf("debutantes" to 3, "prado" to 2, "collado" to 2, "bosque" to 1),
            slopes = mapOf("conejo" to 4, "ardilla" to 2, "prado" to 3, "mirador" to 1, "pinar" to 2, "collado" to 1, "bosque" to 1),
            reputation = 4.0,
        ),
        selection = Selection.Slope("prado"),
    )

    val cumbre = Situation(
        "04_cumbre",
        GameEngine.newGame().copy(
            zone = 3,
            generators = mapOf("taquillero" to 100, "cartel" to 100, "web" to 25, "autobus" to 10),
            lifts = mapOf("debutantes" to 6, "prado" to 5, "collado" to 5, "bosque" to 6, "cumbre" to 4, "glaciar" to 5),
            slopes = mapOf(
                "conejo" to 8, "ardilla" to 7, "prado" to 8, "mirador" to 7, "pinar" to 7, "collado" to 6,
                "bosque" to 7, "rebeco" to 6, "cumbre" to 6, "aguila" to 5, "glaciar" to 6, "diablo" to 5,
            ),
            services = mapOf("cafeteria" to 50, "alquiler" to 40, "escuela" to 30, "tienda" to 20, "restaurante" to 10),
            reputation = 4.5,
        ),
    )

    val granLlegada = Situation("05_gran_llegada", GreatFixtures.valle, intro = true, frames = 78)

    val granValle = Situation("06_gran_valle", GreatFixtures.valle)

    val granLagos = Situation("07_gran_lagos", GreatFixtures.lagos, selection = Selection.Slope("parque"))

    val granPicos = Situation("08_gran_picos", GreatFixtures.picos, selection = Selection.Lift("teleferico"))

    val pistasLlenas = Situation(
        "09_pistas_llenas",
        GameEngine.newGame().copy(
            generators = mapOf("taquillero" to 25, "cartel" to 12),
            lifts = mapOf("debutantes" to 4),
            slopes = mapOf("conejo" to 1),
        ),
    )

    val granGlaciar = Situation("10_gran_glaciar", GreatFixtures.glaciar)

    /**
     * El remonte del Valle pasa de telesilla a telecabina con gente subiendo, a los 0,4 s de la
     * mejora: con su destello a medias (dura 0,8 s).
     */
    val mejoraAMitad = GreatFixtures.valle.let { v ->
        Situation("11_mejora_telecabina", v, then = v.copy(lifts = v.lifts + ("valle" to 6)), framesAfter = 24)
    }

    /** La entrada del teleférico del Valle con su cola, en los Picos (las capturas la recortan). */
    val telefericoCola = Situation("12_teleferico_cola", GreatFixtures.picos)
}
