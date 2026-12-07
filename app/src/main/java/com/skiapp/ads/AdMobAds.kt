package com.skiapp.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.thread

/**
 * Anuncios recompensados con Google Mobile Ads (AdMob). Antes del primer anuncio se pide el
 * consentimiento con UMP, como indica Google: se actualiza la información de consentimiento una vez
 * por arranque, se enseña el formulario si hace falta y solo entonces se inicia el SDK y se carga.
 *
 * Hay uno para toda la app (`SkiApp.ads`). Todo pasa en el hilo principal, salvo el arranque del
 * SDK, que Google pide hacer fuera de él.
 */
class AdMobAds(context: Context, private val adUnitId: String) : AdService {
    private val app = context.applicationContext
    private val consent: ConsentInformation = UserMessagingPlatform.getConsentInformation(app)
    private val main = Handler(Looper.getMainLooper())

    private val _ready = MutableStateFlow(false)
    override val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val _privacy = MutableStateFlow(false)
    override val privacyOptions: StateFlow<Boolean> = _privacy.asStateFlow()

    private var consentAsked = false
    private var sdkStarted = false
    private var loading = false
    private var ad: RewardedAd? = null
    private var failures = 0

    override fun start(activity: Activity) {
        updatePrivacy()
        if (!consentAsked) {
            consentAsked = true
            val params = ConsentRequestParameters.Builder().setTagForUnderAgeOfConsent(FOR_CHILDREN).build()
            consent.requestConsentInfoUpdate(
                activity,
                params,
                {
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                        updatePrivacy()
                        startSdk()
                    }
                },
                {
                    // Sin conexión: se vuelve a preguntar la próxima vez que se abra la app.
                    consentAsked = false
                    startSdk()
                },
            )
        }
        // Con el consentimiento de otra vez no hace falta esperar a la respuesta para cargar.
        startSdk()
    }

    /** Inicia el SDK (una vez) y carga un anuncio, si el consentimiento lo permite. */
    private fun startSdk() {
        if (!consent.canRequestAds()) return
        if (sdkStarted) {
            load()
            return
        }
        sdkStarted = true
        MobileAds.setRequestConfiguration(REQUESTS)
        thread(name = "ads-init") { MobileAds.initialize(app) { main.post(::load) } }
    }

    private fun load() {
        if (!sdkStarted || ad != null || loading) return
        loading = true
        RewardedAd.load(
            app,
            adUnitId,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(loaded: RewardedAd) {
                    loading = false
                    failures = 0
                    ad = loaded
                    _ready.value = true
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    loading = false
                    // Sin conexión o sin anuncios que dar: se reintenta, cada vez más espaciado.
                    main.postDelayed(::load, RETRY_MS shl failures.coerceAtMost(MAX_BACKOFF))
                    failures++
                }
            },
        )
    }

    override fun show(activity: Activity, onReward: () -> Unit) {
        val shown = ad ?: return
        // Cada anuncio se enseña una vez: el botón desaparece hasta que se cargue el siguiente.
        ad = null
        _ready.value = false
        val gate = RewardGate(onReward)
        shown.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() = load()
            override fun onAdFailedToShowFullScreenContent(error: AdError) = load()
        }
        shown.show(activity) { gate.earned() }
    }

    override fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) {
            updatePrivacy()
            startSdk()
        }
    }

    private fun updatePrivacy() {
        _privacy.value = consent.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    private companion object {
        /**
         * El juego no va dirigido a niños ni trata a sus jugadores como menores de la edad de
         * consentimiento. Es el único sitio donde se dice, para UMP y para cada petición de anuncio.
         */
        const val FOR_CHILDREN = false

        /**
         * Las dos etiquetas están obsoletas en favor de `setAgeRestrictedTreatment`, pero esta no
         * tiene un valor para «no va dirigido a niños» (solo sin especificar, niño o adolescente).
         * Se mantienen para que cada petición lo diga explícitamente.
         */
        @Suppress("DEPRECATION")
        val REQUESTS: RequestConfiguration = RequestConfiguration.Builder()
            .setTagForChildDirectedTreatment(
                if (FOR_CHILDREN) {
                    RequestConfiguration.TAG_FOR_CHILD_DIRECTED_TREATMENT_TRUE
                } else {
                    RequestConfiguration.TAG_FOR_CHILD_DIRECTED_TREATMENT_FALSE
                },
            )
            .setTagForUnderAgeOfConsent(
                if (FOR_CHILDREN) {
                    RequestConfiguration.TAG_FOR_UNDER_AGE_OF_CONSENT_TRUE
                } else {
                    RequestConfiguration.TAG_FOR_UNDER_AGE_OF_CONSENT_FALSE
                },
            )
            .build()

        /** Primer reintento tras un fallo de carga; después se dobla, hasta 30 s × 2⁵ = 16 min. */
        const val RETRY_MS = 30_000L
        const val MAX_BACKOFF = 5
    }
}
