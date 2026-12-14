package com.skiapp.sound

import androidx.annotation.RawRes
import com.skiapp.R

/**
 * El archivo de `res/raw` de cada sonido. Se nombran uno a uno, sin buscarlos por su nombre: así
 * la versión optimizada no los quita al recortar recursos. Los prepara `tools/sound/cc0.py` a
 * partir de originales CC0 (su ficha está en `tools/sound/sources.json`).
 */
object SoundFiles {
    /** La música en bucle. */
    @RawRes
    val MUSIC: Int = R.raw.music_loop

    @RawRes
    fun effect(sfx: Sfx): Int = when (sfx) {
        Sfx.TAP_1 -> R.raw.sfx_tap_1
        Sfx.TAP_2 -> R.raw.sfx_tap_2
        Sfx.TAP_3 -> R.raw.sfx_tap_3
        Sfx.TAP_4 -> R.raw.sfx_tap_4
        Sfx.BUY_FLOW -> R.raw.sfx_buy_flow
        Sfx.BUY_SLOPES -> R.raw.sfx_buy_slopes
        Sfx.BUY_SERVICES -> R.raw.sfx_buy_services
        Sfx.BUY_UPGRADES -> R.raw.sfx_buy_upgrades
        Sfx.BUY_PERK -> R.raw.sfx_buy_perk
        Sfx.LIFT -> R.raw.sfx_lift
        Sfx.MILESTONE -> R.raw.sfx_milestone
        Sfx.REWARD -> R.raw.sfx_reward
        Sfx.OFFER -> R.raw.sfx_offer
        Sfx.SNOW -> R.raw.sfx_snow
        Sfx.ACHIEVEMENT -> R.raw.sfx_achievement
        Sfx.ZONE -> R.raw.sfx_zone
        Sfx.SEASON -> R.raw.sfx_season
        Sfx.STATION -> R.raw.sfx_station
        Sfx.OFFLINE -> R.raw.sfx_offline
    }
}
