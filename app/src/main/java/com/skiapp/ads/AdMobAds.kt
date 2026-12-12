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

    private val _showing = MutableStateFlow(false)
    override val showing: StateFlow<Boolean> = _showing.asStateFlow()

    private var consentAsked = false
    private var privacyChecked = false
    private var sdkStarted = false
    private var loading = false
    private var ad: RewardedAd? = null
    private var failures = 0

    override fun start(activity: Activity) {
        updatePrivacy()
        if (!consentAsked) {
            consentAsked = true
            consent.requestConsentInfoUpdate(
                activity,
                consentParams(),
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

    override fun refreshPrivacy(activity: Activity) {
        // Lo que UMP recuerda de otras veces.
        updatePrivacy()
        // Quien nunca ha pasado por el consentimiento no ha llegado a la Zona media: no se pregunta nada.
        if (privacyChecked || consent.consentStatus == ConsentInformation.ConsentStatus.UNKNOWN) return
        privacyChecked = true
        // Actualizar la información no enseña ningún formulario (eso solo lo hace start).
        consent.requestConsentInfoUpdate(activity, consentParams(), { updatePrivacy() }, { privacyChecked = false })
    }

    private fun consentParams() = ConsentRequestParameters.Builder().setTagForUnderAgeOfConsent(FOR_CHILDREN).build()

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
            override fun onAdShowedFullScreenContent() {
                _showing.value = true
            }

            override fun onAdDismissedFullScreenContent() {
                _showing.value = false
                load()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                _showing.value = false
                load()
            }
        }
        shown.show(activity) { gate.earned() }
    }

    override fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) {
            updatePrivacy()
            // Con la nueva elección se vuelve a cargar, pero solo si los anuncios ya estaban en marcha:
            // tras reiniciar, no empiezan hasta la Zona media.
            if (sdkStarted) startSdk()
        }
    }

    private fun updatePrivacy() {
        _privacy.value = consent.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    internal companion object {
        /**
         * El juego no va dirigido a niños ni trata a sus jugadores como menores de la edad de
         * consentimiento (en Play, público de 18 años o más). Es el único sitio donde se dice, para
         * UMP y para cada petición de anuncio.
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
            // El juego es para todos los públicos (PEGI 3): sus anuncios también (G).
            .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_G)
            .build()

        /** Primer reintento tras un fallo de carga; después se dobla, hasta 30 s × 2⁵ = 16 min. */
        const val RETRY_MS = 30_000L
        const val MAX_BACKOFF = 5
    }
}
