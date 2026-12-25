package com.example.qodex.monetization

import com.example.BuildConfig

enum class QodexPlanTier(
    val id: String,
    val displayName: String,
    val rank: Int,
    val subscriptionProductId: String,
    val lifetimeProductId: String,
    val isRecommended: Boolean = false
) {
    START(
        id = "start",
        displayName = "Start",
        rank = 1,
        subscriptionProductId = "qodex_start_sub",
        lifetimeProductId = "qodex_start_lifetime"
    ),
    GO(
        id = "go",
        displayName = "Go",
        rank = 2,
        subscriptionProductId = "qodex_go_sub",
        lifetimeProductId = "qodex_go_lifetime"
    ),
    PLUS(
        id = "plus",
        displayName = "Plus",
        rank = 3,
        subscriptionProductId = "qodex_plus_sub",
        lifetimeProductId = "qodex_plus_lifetime",
        isRecommended = true
    ),
    PRO(
        id = "pro",
        displayName = "Pro",
        rank = 4,
        subscriptionProductId = "qodex_pro_sub",
        lifetimeProductId = "qodex_pro_lifetime"
    );

    companion object {
        val ordered: List<QodexPlanTier> = listOf(START, GO, PLUS, PRO)

        fun fromId(id: String?): QodexPlanTier? =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}

enum class BillingCycle(
    val id: String,
    val basePlanId: String?,
    val rank: Int
) {
    MONTHLY(id = "monthly", basePlanId = "monthly", rank = 1),
    ANNUAL(id = "annual", basePlanId = "annual", rank = 2),
    LIFETIME(id = "lifetime", basePlanId = null, rank = 3);

    companion object {
        fun fromId(id: String?): BillingCycle? =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}

data class ResolvedPlan(
    val tier: QodexPlanTier,
    val cycle: BillingCycle,
    val isLegacy: Boolean = false
) {
    /** Canonical plan key used in UI price maps and activePlanId state, e.g. "plus_annual". */
    val planKey: String get() = "${tier.id}_${cycle.id}"
}

/**
 * Single centralized configuration for Google Play Billing product IDs
 * (4 subscriptions with monthly/annual base plans + 4 one-time lifetime products + legacy mapping)
 * and Native Advanced AdMob unit ID.
 */
object MonetizationConfig {
    // Active 4-plan subscriptions (each configured in Play Console with base plans "monthly" & "annual").
    const val SUB_START = "qodex_start_sub"
    const val SUB_GO = "qodex_go_sub"
    const val SUB_PLUS = "qodex_plus_sub"
    const val SUB_PRO = "qodex_pro_sub"

    const val BASE_PLAN_MONTHLY = "monthly"
    const val BASE_PLAN_ANNUAL = "annual"

    // Active 4-plan one-time lifetime products.
    const val INAPP_START_LIFETIME = "qodex_start_lifetime"
    const val INAPP_GO_LIFETIME = "qodex_go_lifetime"
    const val INAPP_PLUS_LIFETIME = "qodex_plus_lifetime"
    const val INAPP_PRO_LIFETIME = "qodex_pro_lifetime"

    // Legacy product IDs retained solely for existing buyers' entitlement resolution.
    const val LEGACY_PRODUCT_MONTHLY = "qodex_premium_monthly"
    const val LEGACY_PRODUCT_ANNUAL = "qodex_premium_annual"
    const val LEGACY_PRODUCT_LIFETIME = "qodex_premium_lifetime"

    val subscriptionProductIds: List<String> = listOf(
        SUB_START, SUB_GO, SUB_PLUS, SUB_PRO,
        LEGACY_PRODUCT_MONTHLY, LEGACY_PRODUCT_ANNUAL
    )

    val activeSubscriptionProductIds: List<String> = listOf(
        SUB_START, SUB_GO, SUB_PLUS, SUB_PRO
    )

    val inAppProductIds: List<String> = listOf(
        INAPP_START_LIFETIME, INAPP_GO_LIFETIME, INAPP_PLUS_LIFETIME, INAPP_PRO_LIFETIME,
        LEGACY_PRODUCT_LIFETIME
    )

    val activeInAppProductIds: List<String> = listOf(
        INAPP_START_LIFETIME, INAPP_GO_LIFETIME, INAPP_PLUS_LIFETIME, INAPP_PRO_LIFETIME
    )

    val legacyProductIds: Set<String> = setOf(
        LEGACY_PRODUCT_MONTHLY,
        LEGACY_PRODUCT_ANNUAL,
        LEGACY_PRODUCT_LIFETIME
    )

    val allPremiumProductIds: Set<String> = (subscriptionProductIds + inAppProductIds).toSet()

    // Native Advanced is the ONLY active AdMob format in QODEX.
    val nativeAdUnitId: String = BuildConfig.ADMOB_NATIVE_UNIT_ID

    fun planKey(tier: QodexPlanTier, cycle: BillingCycle): String = "${tier.id}_${cycle.id}"

    fun parsePlanKey(planKey: String?): Pair<QodexPlanTier, BillingCycle>? {
        if (planKey.isNullOrBlank()) return null
        val normalized = planKey.trim().lowercase()
        // Support legacy keys ("monthly", "annual", "lifetime") by mapping to Plus.
        BillingCycle.fromId(normalized)?.let { cycle ->
            return QodexPlanTier.PLUS to cycle
        }
        val parts = normalized.split('_')
        if (parts.size != 2) return null
        val tier = QodexPlanTier.fromId(parts[0]) ?: return null
        val cycle = BillingCycle.fromId(parts[1]) ?: return null
        return tier to cycle
    }

    fun productIdFor(tier: QodexPlanTier, cycle: BillingCycle): String = when (cycle) {
        BillingCycle.MONTHLY, BillingCycle.ANNUAL -> tier.subscriptionProductId
        BillingCycle.LIFETIME -> tier.lifetimeProductId
    }

    fun productIdFromPlanKey(planKey: String): String? {
        val (tier, cycle) = parsePlanKey(planKey) ?: return null
        return productIdFor(tier, cycle)
    }

    fun basePlanIdFromPlanKey(planKey: String): String? {
        val (_, cycle) = parsePlanKey(planKey) ?: return null
        return cycle.basePlanId
    }

    fun resolveProduct(productId: String?, basePlanId: String? = null): ResolvedPlan? = when (productId) {
        SUB_START -> ResolvedPlan(QodexPlanTier.START, resolveCycleFromBasePlan(basePlanId))
        SUB_GO -> ResolvedPlan(QodexPlanTier.GO, resolveCycleFromBasePlan(basePlanId))
        SUB_PLUS -> ResolvedPlan(QodexPlanTier.PLUS, resolveCycleFromBasePlan(basePlanId))
        SUB_PRO -> ResolvedPlan(QodexPlanTier.PRO, resolveCycleFromBasePlan(basePlanId))
        INAPP_START_LIFETIME -> ResolvedPlan(QodexPlanTier.START, BillingCycle.LIFETIME)
        INAPP_GO_LIFETIME -> ResolvedPlan(QodexPlanTier.GO, BillingCycle.LIFETIME)
        INAPP_PLUS_LIFETIME -> ResolvedPlan(QodexPlanTier.PLUS, BillingCycle.LIFETIME)
        INAPP_PRO_LIFETIME -> ResolvedPlan(QodexPlanTier.PRO, BillingCycle.LIFETIME)
        // Legacy compatibility: existing Premium buyers map cleanly to Plus.
        LEGACY_PRODUCT_MONTHLY -> ResolvedPlan(QodexPlanTier.PLUS, BillingCycle.MONTHLY, isLegacy = true)
        LEGACY_PRODUCT_ANNUAL -> ResolvedPlan(QodexPlanTier.PLUS, BillingCycle.ANNUAL, isLegacy = true)
        LEGACY_PRODUCT_LIFETIME -> ResolvedPlan(QodexPlanTier.PLUS, BillingCycle.LIFETIME, isLegacy = true)
        else -> null
    }

    private fun resolveCycleFromBasePlan(basePlanId: String?): BillingCycle = when (basePlanId?.lowercase()) {
        BASE_PLAN_ANNUAL -> BillingCycle.ANNUAL
        else -> BillingCycle.MONTHLY
    }
}
