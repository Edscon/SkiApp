package com.skiapp

import android.app.Application
import com.skiapp.ads.AdMobAds
import com.skiapp.ads.AdService

/** La aplicación: guarda lo que tiene que durar más que la Activity, como los anuncios. */
class SkiApp : Application() {
    /** Anuncios recompensados. No hacen nada, ni piden el consentimiento, hasta que la pantalla llama a `start`. */
    val ads: AdService by lazy { AdMobAds(this, BuildConfig.ADMOB_REWARDED_ID) }
}
