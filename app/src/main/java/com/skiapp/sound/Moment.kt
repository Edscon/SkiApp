package com.skiapp.sound

/**
 * Lo que pasa en el juego y puede sonar o vibrar. Los de la jugada (tocar la Taquilla, comprar, el
 * premio de un anuncio) suenan al hacerla; los demás, cuando su aviso o su diálogo sale en pantalla.
 * Qué archivo suena en cada uno lo decide [Sound].
 */
enum class Moment {
    /** Toque en la Taquilla: lo que más suena, así que es lo más corto y suave, y lleva tope. */
    TAP,

    // Comprar: la misma familia de sonido en todas las pestañas, con un matiz en cada una. Las fichas
    // de la montaña suenan como su pestaña.
    BUY_FLOW,
    BUY_SLOPES,
    BUY_SERVICES,
    BUY_UPGRADES,

    /** Una ventaja de Progreso, con Cristales. */
    BUY_PERK,

    /** Construir o mejorar un remonte: suena a la vez que su destello. */
    LIFT,

    /** Una afluencia llega a 10, 25, 50 o 100 unidades (×2): un brillo encima del de comprar. */
    MILESTONE,

    /**
     * Abrir una zona, cerrar la temporada, estrenar estación o atrapar la nube: al tocar solo vibra,
     * porque el sonido va con su aviso (y así no suena el de comprar encima).
     */
    OPEN,

    /** El premio de un anuncio: el Turbo o doblar lo ganado fuera. */
    REWARD,

    // Avisos y diálogos: suenan al salir en pantalla, no al entrar en la cola.
    ZONE,
    SEASON,
    STATION,
    ACHIEVEMENT,
    SNOW,
    OFFER,

    /** Ha llegado una compra con dinero real (en «Comprar» o en un aviso). */
    PURCHASE,

    /** El resumen al volver («Mientras no estabas…»). */
    OFFLINE,
}
