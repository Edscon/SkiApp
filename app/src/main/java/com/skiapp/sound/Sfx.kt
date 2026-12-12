package com.skiapp.sound

/**
 * Los efectos: uno por archivo de `res/raw`, generados por `tools/sound/effects.py`.
 *
 * [priority]: si suenan demasiados a la vez, SoundPool corta antes los de menos prioridad (la
 * Taquilla, la que menos). [duckMillis]: lo que baja la música (6 dB) mientras suena; 0, nada. Va
 * con la duración del archivo, que comprueba `SoundFilesTest`.
 */
enum class Sfx(val priority: Int, val duckMillis: Long = 0) {
    TAP_1(0),
    TAP_2(0),
    TAP_3(0),
    TAP_4(0),
    BUY_FLOW(1),
    BUY_SLOPES(1),
    BUY_SERVICES(1),
    BUY_UPGRADES(1),
    BUY_PERK(1),
    LIFT(2),
    MILESTONE(2),
    REWARD(2),
    OFFER(2),
    SNOW(3, 2_000),
    ACHIEVEMENT(3, 2_000),
    ZONE(3, 2_000),
    SEASON(3, 2_000),
    STATION(3, 2_000),
    OFFLINE(3, 1_500),
    ;

    companion object {
        /** Las cuatro variantes de la Taquilla, que van rotando. */
        val TAPS = listOf(TAP_1, TAP_2, TAP_3, TAP_4)
    }
}
