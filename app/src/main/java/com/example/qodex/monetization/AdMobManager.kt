package com.example.qodex.monetization

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicBoolean

data class AdsUiState(
    val canRequestAds: Boolean = false,
    val isPrivacyOptionsRequired: Boolean = false,
    val isMobileAdsInitialized: Boolean = false
)

/**
 * Manages GDPR/UMP consent, MobileAds initialization, and preloaded rare interstitials.
 * All calls safely no-op if Play Services is unavailable or the user has Premium.
 */
class AdMobManager(
    context: Context
) {
    private val appContext = context.applicationContext
    private val isInitializing = AtomicBoolean(false)
    private val isLoadingInterstitial = AtomicBoolean(false)
    private val interstitialPolicy = InterstitialPolicy(sessionStartMs = SystemClock.elapsedRealtime())

    private var interstitialAd: InterstitialAd? = null
    private var consentInformation: ConsentInformation? = null

    @Volatile
    private var isPremiumUser: Boolean = false

    private val _state = MutableStateFlow(AdsUiState())
    val state: StateFlow<AdsUiState> = _state.asStateFlow()

    fun setPremium(premium: Boolean) {
        isPremiumUser = premium
        if (premium) {
            interstitialAd = null
        } else if (_state.value.isMobileAdsInitialized && _state.value.canRequestAds) {
            preloadInterstitial()
        }
    }

    fun requestConsentAndInitialize(activity: Activity) {
        if (isPremiumUser) return
        runCatching {
            val info = UserMessagingPlatform.getConsentInformation(activity)
            consentInformation = info

            val params = ConsentRequestParameters.Builder().build()
            info.requestConsentInfoUpdate(
                activity,
                params,
                {
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                        syncConsentState(info)
                    }
                },
                {
                    syncConsentState(info)
                }
            )

            // If consent was already obtained on a prior session, initialize immediately.
            if (info.canRequestAds()) {
                syncConsentState(info)
            }
        }
    }

    fun showPrivacyOptionsForm(activity: Activity, onComplete: () -> Unit = {}) {
        runCatching {
            UserMessagingPlatform.showPrivacyOptionsForm(activity) {
                consentInformation?.let(::syncConsentState)
                onComplete()
            }
        }.onFailure {
            onComplete()
        }
    }

    private fun syncConsentState(info: ConsentInformation) {
        val canRequest = info.canRequestAds()
        val privacyRequired = info.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        _state.update {
            it.copy(
                canRequestAds = canRequest,
                isPrivacyOptionsRequired = privacyRequired
            )
        }
        if (canRequest) {
            initializeMobileAds()
        }
    }

    private fun initializeMobileAds() {
        if (_state.value.isMobileAdsInitialized || !isInitializing.compareAndSet(false, true)) return
        runCatching {
            MobileAds.initialize(appContext) {
                _state.update { it.copy(isMobileAdsInitialized = true) }
                if (!isPremiumUser && _state.value.canRequestAds) {
                    preloadInterstitial()
                }
            }
        }.onFailure {
            isInitializing.set(false)
        }
    }

    fun preloadInterstitial() {
        if (isPremiumUser || !_state.value.canRequestAds || !_state.value.isMobileAdsInitialized) return
        if (interstitialAd != null || !isLoadingInterstitial.compareAndSet(false, true)) return

        val adRequest = AdRequest.Builder().build()
        InterstitialAd.load(
            appContext,
            MonetizationConfig.interstitialAdUnitId,
            adRequest,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    isLoadingInterstitial.set(false)
                    if (isPremiumUser) {
                        interstitialAd = null
                        return
                    }
                    interstitialAd = ad
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    isLoadingInterstitial.set(false)
                    interstitialAd = null
                }
            }
        )
    }

    fun maybeShowInterstitial(activity: Activity, isTypingActive: Boolean = false): Boolean {
        val ad = interstitialAd
        val now = SystemClock.elapsedRealtime()
        val allowed = interstitialPolicy.canShow(
            nowMs = now,
            isPremium = isPremiumUser,
            isAdReady = ad != null && _state.value.canRequestAds,
            isTypingActive = isTypingActive
        )
        if (!allowed || ad == null) {
            if (!isPremiumUser && ad == null) {
                preloadInterstitial()
            }
            return false
        }

        interstitialAd = null
        interstitialPolicy.markShown(now)
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                preloadInterstitial()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                preloadInterstitial()
            }
        }
        ad.show(activity)
        return true
    }
}
