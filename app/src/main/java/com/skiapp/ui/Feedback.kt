package com.skiapp.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import com.skiapp.sound.Moment
import com.skiapp.sound.Sound

/**
 * La respuesta del móvil a lo que pasa en el juego, en un solo sitio: el sonido ([Sound], que mira
 * «Efectos» y los topes) y la vibración (con «Vibración»). La pantalla le pasa cada momento.
 *
 * Vibra lo que hace el jugador, como hasta ahora: un toque corto en la Taquilla y uno de confirmar al
 * comprar, abrir, cerrar la temporada o recibir un premio. Los avisos solo suenan.
 */
@Stable
class Feedback internal constructor(private val sound: Sound, private val view: View) {
    /** El ajuste «Vibración» de la partida. */
    internal var vibration = true

    fun moment(m: Moment) {
        sound.moment(m)
        if (vibration) haptic(m)?.let { view.performHapticFeedback(it) }
    }

    private fun haptic(m: Moment): Int? = when (m) {
        Moment.TAP -> HapticFeedbackConstants.KEYBOARD_TAP
        Moment.BUY_FLOW, Moment.BUY_SLOPES, Moment.BUY_SERVICES, Moment.BUY_UPGRADES, Moment.BUY_PERK,
        Moment.LIFT, Moment.OPEN, Moment.REWARD,
        -> CONFIRM
        else -> null
    }

    private companion object {
        val CONFIRM = if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
    }
}

/** La respuesta de esta pantalla, con el ajuste de vibración de ahora. */
@Composable
fun rememberFeedback(sound: Sound, vibration: Boolean): Feedback {
    val view = LocalView.current
    val feedback = remember(sound, view) { Feedback(sound, view) }
    feedback.vibration = vibration
    return feedback
}
