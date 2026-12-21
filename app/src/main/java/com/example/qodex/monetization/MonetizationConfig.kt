package com.example.qodex.monetization

import com.example.BuildConfig

/**
 * Single centralized configuration for Google Play Billing product IDs,
 * AdMob ad unit IDs (defaults to official Google test IDs), and ad pacing rules.
 */
object MonetizationConfig {
    // Google Play Console product IDs (configure exact IDs in Play Console).
    const val PRODUCT_MONTHLY = "qodex_premium_monthly"
    const val PRODUCT_ANNUAL = "qodex_premium_annual"
    const val PRODUCT_LIFETIME = "qodex_premium_lifetime"

    val subscriptionProductIds = listOf(PRODUCT_MONTHLY, PRODUCT_ANNUAL)
    val inAppProductIds = listOf(PRODUCT_LIFETIME)
    val allPremiumProductIds = setOf(PRODUCT_MONTHLY, PRODUCT_ANNUAL, PRODUCT_LIFETIME)

    // AdMob IDs from BuildConfig.
    val bannerAdUnitId: String = BuildConfig.ADMOB_BANNER_UNIT_ID
    val appOpenAdUnitId: String = BuildConfig.ADMOB_APP_OPEN_UNIT_ID
    val interstitialAdUnitId: String = BuildConfig.ADMOB_INTERSTITIAL_UNIT_ID
    val nativeAdUnitId: String = BuildConfig.ADMOB_NATIVE_UNIT_ID

    // Conservative pacing so ads never disrupt coding or violate Play policy.
    const val INTERSTITIAL_INITIAL_GRACE_MS = 3 * 60_000L
    const val INTERSTITIAL_COOLDOWN_MS = 5 * 60_000L
    const val APP_OPEN_COOLDOWN_MS = 4 * 60_000L
    const val APP_OPEN_EXPIRY_MS = 4 * 60 * 60_000L

    fun planIdFromProductId(productId: String?): String? = when (productId) {
        PRODUCT_MONTHLY -> "monthly"
        PRODUCT_ANNUAL -> "annual"
        PRODUCT_LIFETIME -> "lifetime"
        else -> null
    }

    fun productIdFromPlanId(planId: String): String = when (planId) {
        "monthly" -> PRODUCT_MONTHLY
        "annual" -> PRODUCT_ANNUAL
        "lifetime" -> PRODUCT_LIFETIME
        else -> PRODUCT_MONTHLY
    }
}

/**
 * Pure policy object controlling when an interstitial ad is permitted to appear.
 */
class InterstitialPolicy(
    private val sessionStartMs: Long,
    private val initialGraceMs: Long = MonetizationConfig.INTERSTITIAL_INITIAL_GRACE_MS,
    private val cooldownMs: Long = MonetizationConfig.INTERSTITIAL_COOLDOWN_MS
) {
    private var lastShownMs: Long? = null

    fun canShow(
        nowMs: Long,
        isPremium: Boolean,
        isAdReady: Boolean,
        isTypingActive: Boolean = false
    ): Boolean {
        if (isPremium || !isAdReady || isTypingActive) return false
        if (nowMs - sessionStartMs < initialGraceMs) return false
        val previous = lastShownMs
        if (previous != null && nowMs - previous < cooldownMs) return false
        return true
    }

    fun markShown(nowMs: Long) {
        lastShownMs = nowMs
    }
}

/**
 * Pure policy object controlling App Open ad freshness (Google 4h limit) and cooldown.
 */
class AppOpenPolicy(
    private val cooldownMs: Long = MonetizationConfig.APP_OPEN_COOLDOWN_MS,
    private val expiryMs: Long = MonetizationConfig.APP_OPEN_EXPIRY_MS
) {
    private var lastShownMs: Long? = null

    fun isExpired(nowMs: Long, loadTimeMs: Long?): Boolean {
        if (loadTimeMs == null) return true
        return nowMs - loadTimeMs >= expiryMs
    }

    fun canShow(
        nowMs: Long,
        loadTimeMs: Long?,
        isPremium: Boolean,
        isAdReady: Boolean,
        isOtherFullScreenAdShowing: Boolean
    ): Boolean {
        if (isPremium || !isAdReady || isOtherFullScreenAdShowing) return false
        if (isExpired(nowMs, loadTimeMs)) return false
        val previous = lastShownMs
        if (previous != null && nowMs - previous < cooldownMs) return false
        return true
    }

    fun markShown(nowMs: Long) {
        lastShownMs = nowMs
    }
}
