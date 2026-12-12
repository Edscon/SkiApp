package com.skiapp.sound

import androidx.annotation.RawRes

/**
 * El archivo de `res/raw` de cada sonido; 0, sin archivo (no suena). Se nombran uno a uno, sin
 * buscarlos por su nombre: así la versión optimizada no los quita al recortar recursos.
 */
object SoundFiles {
    /** La música en bucle. */
    @RawRes
    const val MUSIC: Int = 0

    @RawRes
    @Suppress("UNUSED_PARAMETER")
    fun effect(sfx: Sfx): Int = 0
}
