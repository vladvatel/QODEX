package com.example.qodex.monetization

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.appopen.AppOpenAd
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
 * Manages GDPR/UMP consent, MobileAds initialization, preloaded rare Interstitials,
 * and App Open ads on foreground resume. Never overlaps full-screen ads and safely
 * clears/skips everything when Premium is active.
 */
class AdMobManager(
    context: Context
) {
    private val appContext = context.applicationContext
    private val isInitializing = AtomicBoolean(false)
    private val isLoadingInterstitial = AtomicBoolean(false)
    private val isLoadingAppOpen = AtomicBoolean(false)
    private val isShowingFullScreenAd = AtomicBoolean(false)

    private val interstitialPolicy = InterstitialPolicy(sessionStartMs = SystemClock.elapsedRealtime())
    private val appOpenPolicy = AppOpenPolicy()

    private var interstitialAd: InterstitialAd? = null
    private var appOpenAd: AppOpenAd? = null
    private var appOpenLoadTimeMs: Long? = null
    private var consentInformation: ConsentInformation? = null

    @Volatile
    private var isPremiumUser: Boolean = false

    private val _state = MutableStateFlow(AdsUiState())
    val state: StateFlow<AdsUiState> = _state.asStateFlow()

    fun setPremium(premium: Boolean) {
        isPremiumUser = premium
        if (premium) {
            interstitialAd = null
            appOpenAd = null
            appOpenLoadTimeMs = null
        } else if (_state.value.isMobileAdsInitialized && _state.value.canRequestAds) {
            preloadInterstitial()
            preloadAppOpenAd()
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
        } else {
            interstitialAd = null
            appOpenAd = null
            appOpenLoadTimeMs = null
        }
    }

    private fun initializeMobileAds() {
        if (_state.value.isMobileAdsInitialized || !isInitializing.compareAndSet(false, true)) return
        runCatching {
            MobileAds.initialize(appContext) {
                _state.update { it.copy(isMobileAdsInitialized = true) }
                if (!isPremiumUser && _state.value.canRequestAds) {
                    preloadInterstitial()
                    preloadAppOpenAd()
                }
            }
        }.onFailure {
            isInitializing.set(false)
        }
    }

    fun preloadAppOpenAd() {
        if (isPremiumUser || !_state.value.canRequestAds || !_state.value.isMobileAdsInitialized) return
        val now = SystemClock.elapsedRealtime()
        if (appOpenAd != null && !appOpenPolicy.isExpired(now, appOpenLoadTimeMs)) return
        if (!isLoadingAppOpen.compareAndSet(false, true)) return

        AppOpenAd.load(
            appContext,
            MonetizationConfig.appOpenAdUnitId,
            AdRequest.Builder().build(),
            object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) {
                    isLoadingAppOpen.set(false)
                    if (isPremiumUser) {
                        appOpenAd = null
                        appOpenLoadTimeMs = null
                        return
                    }
                    appOpenAd = ad
                    appOpenLoadTimeMs = SystemClock.elapsedRealtime()
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    isLoadingAppOpen.set(false)
                    appOpenAd = null
                    appOpenLoadTimeMs = null
                }
            }
        )
    }

    fun maybeShowAppOpenAd(activity: Activity): Boolean {
        val ad = appOpenAd
        val now = SystemClock.elapsedRealtime()
        val allowed = appOpenPolicy.canShow(
            nowMs = now,
            loadTimeMs = appOpenLoadTimeMs,
            isPremium = isPremiumUser,
            isAdReady = ad != null && _state.value.canRequestAds,
            isOtherFullScreenAdShowing = isShowingFullScreenAd.get()
        )
        if (!allowed || ad == null) {
            if (!isPremiumUser && (ad == null || appOpenPolicy.isExpired(now, appOpenLoadTimeMs))) {
                appOpenAd = null
                appOpenLoadTimeMs = null
                preloadAppOpenAd()
            }
            return false
        }

        if (!isShowingFullScreenAd.compareAndSet(false, true)) return false
        appOpenAd = null
        appOpenLoadTimeMs = null
        appOpenPolicy.markShown(now)
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                isShowingFullScreenAd.set(false)
                preloadAppOpenAd()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                isShowingFullScreenAd.set(false)
                preloadAppOpenAd()
            }
        }
        ad.show(activity)
        return true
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
            isAdReady = ad != null && _state.value.canRequestAds && !isShowingFullScreenAd.get(),
            isTypingActive = isTypingActive
        )
        if (!allowed || ad == null) {
            if (!isPremiumUser && ad == null) {
                preloadInterstitial()
            }
            return false
        }

        if (!isShowingFullScreenAd.compareAndSet(false, true)) return false
        interstitialAd = null
        interstitialPolicy.markShown(now)
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                isShowingFullScreenAd.set(false)
                preloadInterstitial()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                isShowingFullScreenAd.set(false)
                preloadInterstitial()
            }
        }
        ad.show(activity)
        return true
    }
}
