package com.skiapp.ads

import com.google.android.gms.ads.RequestConfiguration
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Lo que dice cada petición de anuncio. El juego es para todos los públicos (PEGI 3) y en Play se
 * publica para mayores de 18: anuncios aptos para todos (G) y sin marcar como dirigidos a niños ni a
 * menores de la edad de consentimiento.
 */
class AdRequestsTest {

    @Test
    fun `los anuncios son aptos para todos y no van dirigidos a ninos`() {
        val r = AdMobAds.REQUESTS
        assertEquals(RequestConfiguration.MAX_AD_CONTENT_RATING_G, r.maxAdContentRating)
        @Suppress("DEPRECATION")
        assertEquals(RequestConfiguration.TAG_FOR_CHILD_DIRECTED_TREATMENT_FALSE, r.tagForChildDirectedTreatment)
        @Suppress("DEPRECATION")
        assertEquals(RequestConfiguration.TAG_FOR_UNDER_AGE_OF_CONSENT_FALSE, r.tagForUnderAgeOfConsent)
    }
}
