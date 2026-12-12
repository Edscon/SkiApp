package com.skiapp.ads

import android.app.Activity
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Anuncios de mentira para los tests: [ready] se pone a mano y [completes] decide si el anuncio se
 * ve entero (hay premio) o se cierra antes (no lo hay). Pasa por la misma [RewardGate] que AdMob.
 */
class FakeAdService(
    ready: Boolean = true,
    var completes: Boolean = true,
    privacy: Boolean = false,
) : AdService {
    override val ready = MutableStateFlow(ready)
    override val privacyOptions = MutableStateFlow(privacy)

    /** Hay un anuncio en pantalla: lo pone el test a mano. */
    override val showing = MutableStateFlow(false)

    var started = 0
        private set
    /** Veces que se ha mirado la privacidad sin arrancar los anuncios. */
    var privacyChecks = 0
        private set
    var shown = 0
        private set
    var privacyShown = 0
        private set

    override fun start(activity: Activity) {
        started++
    }

    override fun refreshPrivacy(activity: Activity) {
        privacyChecks++
    }

    override fun show(activity: Activity, onReward: () -> Unit) = watch(onReward)

    /** Lo mismo que [show], sin Activity (para los tests JVM). */
    fun watch(onReward: () -> Unit) {
        shown++
        val gate = RewardGate(onReward)
        if (completes) gate.earned()
    }

    override fun showPrivacyOptions(activity: Activity) {
        privacyShown++
    }
}
