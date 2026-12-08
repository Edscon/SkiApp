package com.skiapp

import android.app.Application
import com.skiapp.ads.AdMobAds
import com.skiapp.ads.AdService
import com.skiapp.billing.FakeStore
import com.skiapp.billing.PlayStore
import com.skiapp.billing.Store

/** La aplicación: guarda lo que tiene que durar más que la Activity, como los anuncios y la tienda. */
class SkiApp : Application() {
    /** Anuncios recompensados. No hacen nada, ni piden el consentimiento, hasta que la pantalla llama a `start`. */
    val ads: AdService by lazy { AdMobAds(this, BuildConfig.ADMOB_REWARDED_ID) }

    /**
     * La tienda con dinero real. La versión de pruebas no habla con Play ni cobra nada: en cada
     * compra pregunta qué pasa (correcta, cancelada, pendiente o error), y lo pendiente se paga al
     * volver a la app o con «Restaurar compras».
     */
    val store: Store by lazy { if (BuildConfig.DEBUG) FakeStore(payPendingOnQuery = true) else PlayStore(this) }
}
