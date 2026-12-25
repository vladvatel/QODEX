package com.example.qodex.monetization

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.MobileAds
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
 * Manages GDPR/UMP consent and MobileAds initialization exclusively for Native Advanced ads.
 * Banner, Interstitial, and App Open formats have been removed from QODEX.
 */
class AdMobManager(
    context: Context
) {
    private val appContext = context.applicationContext
    private val isInitializing = AtomicBoolean(false)
    private var consentInformation: ConsentInformation? = null

    @Volatile
    private var isPremiumUser: Boolean = false

    private val _state = MutableStateFlow(AdsUiState())
    val state: StateFlow<AdsUiState> = _state.asStateFlow()

    fun setPremium(premium: Boolean) {
        isPremiumUser = premium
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
        }
    }

    private fun initializeMobileAds() {
        if (_state.value.isMobileAdsInitialized || !isInitializing.compareAndSet(false, true)) return
        runCatching {
            MobileAds.initialize(appContext) {
                _state.update { it.copy(isMobileAdsInitialized = true) }
            }
        }.onFailure {
            isInitializing.set(false)
        }
    }
}
