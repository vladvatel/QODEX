package com.example

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.qodex.data.SettingsRepository
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.IdeThemeId
import com.example.qodex.monetization.BillingCycle
import com.example.qodex.monetization.EntitlementResolver
import com.example.qodex.monetization.MonetizationConfig
import com.example.qodex.monetization.QodexPlanTier
import com.example.qodex.ui.screens.PremiumScreen
import com.example.ui.theme.QodexTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuditFixesPart9MonetizationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun configuredAdMobUnitIdIsNativeAdvancedOnly() {
        assertEquals("ca-app-pub-4308096480522851/9167040316", MonetizationConfig.nativeAdUnitId)
        assertEquals(
            listOf("qodex_start_sub", "qodex_go_sub", "qodex_plus_sub", "qodex_pro_sub"),
            MonetizationConfig.activeSubscriptionProductIds
        )
        assertEquals(
            listOf(
                "qodex_start_lifetime",
                "qodex_go_lifetime",
                "qodex_plus_lifetime",
                "qodex_pro_lifetime"
            ),
            MonetizationConfig.activeInAppProductIds
        )
    }

    @Test
    fun productIdAndBasePlanMappingCoversAllFourTiersAndLegacyIds() {
        for (tier in QodexPlanTier.ordered) {
            assertEquals(tier.subscriptionProductId, MonetizationConfig.productIdFor(tier, BillingCycle.MONTHLY))
            assertEquals(tier.subscriptionProductId, MonetizationConfig.productIdFor(tier, BillingCycle.ANNUAL))
            assertEquals(tier.lifetimeProductId, MonetizationConfig.productIdFor(tier, BillingCycle.LIFETIME))

            assertEquals("monthly", MonetizationConfig.basePlanIdFromPlanKey("${tier.id}_monthly"))
            assertEquals("annual", MonetizationConfig.basePlanIdFromPlanKey("${tier.id}_annual"))
            assertNull(MonetizationConfig.basePlanIdFromPlanKey("${tier.id}_lifetime"))

            val resolvedSubAnnual = MonetizationConfig.resolveProduct(tier.subscriptionProductId, "annual")
            assertEquals(tier, resolvedSubAnnual?.tier)
            assertEquals(BillingCycle.ANNUAL, resolvedSubAnnual?.cycle)
            assertFalse(resolvedSubAnnual?.isLegacy == true)

            val resolvedLifetime = MonetizationConfig.resolveProduct(tier.lifetimeProductId)
            assertEquals(tier, resolvedLifetime?.tier)
            assertEquals(BillingCycle.LIFETIME, resolvedLifetime?.cycle)
        }

        val legacyMonthly = MonetizationConfig.resolveProduct(MonetizationConfig.LEGACY_PRODUCT_MONTHLY)
        assertEquals(QodexPlanTier.PLUS, legacyMonthly?.tier)
        assertEquals(BillingCycle.MONTHLY, legacyMonthly?.cycle)
        assertTrue(legacyMonthly?.isLegacy == true)

        val legacyAnnual = MonetizationConfig.resolveProduct(MonetizationConfig.LEGACY_PRODUCT_ANNUAL)
        assertEquals(QodexPlanTier.PLUS, legacyAnnual?.tier)
        assertEquals(BillingCycle.ANNUAL, legacyAnnual?.cycle)
        assertTrue(legacyAnnual?.isLegacy == true)

        val legacyLifetime = MonetizationConfig.resolveProduct(MonetizationConfig.LEGACY_PRODUCT_LIFETIME)
        assertEquals(QodexPlanTier.PLUS, legacyLifetime?.tier)
        assertEquals(BillingCycle.LIFETIME, legacyLifetime?.cycle)
        assertTrue(legacyLifetime?.isLegacy == true)
    }

    @Test
    fun entitlementResolverPrioritizesHighestTierThenCycleAndGatesProAndAds() {
        assertNull(EntitlementResolver.resolveActivePlanId(emptyList()))
        assertFalse(EntitlementResolver.isAdFree(null))
        assertFalse(EntitlementResolver.hasProIntelligenceAccess(null))

        assertEquals(
            "start_monthly",
            EntitlementResolver.resolveActivePlanId(listOf(MonetizationConfig.SUB_START))
        )
        assertEquals(
            "plus_lifetime",
            EntitlementResolver.resolveActivePlanId(
                listOf(MonetizationConfig.SUB_START, MonetizationConfig.LEGACY_PRODUCT_LIFETIME)
            )
        )
        assertEquals(
            "pro_monthly",
            EntitlementResolver.resolveActivePlanId(
                listOf(MonetizationConfig.INAPP_PLUS_LIFETIME, MonetizationConfig.SUB_PRO)
            )
        )

        // All 4 paid plans hide Native ads
        for (planKey in listOf("start_monthly", "go_annual", "plus_lifetime", "pro_monthly", "monthly")) {
            assertTrue("Expected $planKey to hide ads", EntitlementResolver.isAdFree(planKey))
        }

        // Only Pro unlocks QODEX Intelligence
        assertFalse(EntitlementResolver.hasProIntelligenceAccess("start_lifetime"))
        assertFalse(EntitlementResolver.hasProIntelligenceAccess("go_lifetime"))
        assertFalse(EntitlementResolver.hasProIntelligenceAccess("plus_lifetime"))
        assertTrue(EntitlementResolver.hasProIntelligenceAccess("pro_monthly"))
        assertTrue(EntitlementResolver.hasProIntelligenceAccess("pro_lifetime"))

        assertFalse(EntitlementResolver.satisfiesRequiredTier("plus_annual", "pro"))
        assertTrue(EntitlementResolver.satisfiesRequiredTier("pro_monthly", "pro"))
        assertTrue(EntitlementResolver.satisfiesRequiredTier("go_monthly", "start"))
    }

    @Test
    fun settingsRepositoryUnlocksAndRevertsPremiumThemesByEntitlement() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val repo = SettingsRepository(context)

        repo.setPremiumEntitlement(isPremium = false, activePlanId = null)
        repo.updateSettings { it.copy(themeId = IdeThemeId.PREMIUM_NEON) }
        assertEquals(IdeThemeId.FREE_DARK, repo.settingsFlow.first().themeId)

        repo.setPremiumEntitlement(isPremium = true, activePlanId = "plus_annual")
        repo.updateSettings { it.copy(themeId = IdeThemeId.PREMIUM_NEON) }
        assertEquals(IdeThemeId.PREMIUM_NEON, repo.settingsFlow.first().themeId)

        repo.resetToDefaults()
        val entitlementAfterReset = repo.premiumEntitlementFlow.first()
        assertTrue(entitlementAfterReset.isPremium)
        assertEquals("plus_annual", entitlementAfterReset.activePlanId)

        repo.updateSettings { it.copy(themeId = IdeThemeId.PREMIUM_BLUE) }
        assertEquals(IdeThemeId.PREMIUM_BLUE, repo.settingsFlow.first().themeId)
        repo.setPremiumEntitlement(isPremium = false, activePlanId = null)
        assertEquals(IdeThemeId.FREE_DARK, repo.settingsFlow.first().themeId)
    }

    @Test
    fun premiumScreenDefaultsToPlusHeroExpandsComparatorAndDisablesWhenUnconfigured() {
        var restoreClicked = false

        composeTestRule.setContent {
            QodexTheme(appLanguage = AppLanguage.RO, isPremium = false) {
                PremiumScreen(
                    appLanguage = AppLanguage.RO,
                    isPremium = false,
                    isBillingConfigured = false,
                    onRestorePurchases = { restoreClicked = true },
                    onBack = {}
                )
            }
        }

        val listNode = composeTestRule.onNode(hasScrollAction())
        composeTestRule.onNodeWithTag("hero_tier_card_plus").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hero_purchase_button").assertIsNotEnabled()
        listNode.performScrollToNode(hasTestTag("billing_unconfigured_notice"))
        composeTestRule.onNodeWithTag("billing_unconfigured_notice").assertIsDisplayed()
        composeTestRule.onNodeWithText("Achizițiile vor fi activate după configurarea Google Play Billing.")
            .assertIsDisplayed()

        listNode.performScrollToNode(hasTestTag("view_all_plans_button"))
        composeTestRule.onNodeWithTag("view_all_plans_button").performClick()

        for (tierId in listOf("start", "go", "plus", "pro")) {
            listNode.performScrollToNode(hasTestTag("comparator_tier_$tierId"))
            composeTestRule.onNodeWithTag("comparator_tier_$tierId").assertIsDisplayed()
        }

        listNode.performScrollToNode(hasTestTag("premium_restore_button"))
        composeTestRule.onNodeWithTag("premium_restore_button").performClick()
        assertTrue(restoreClicked)
    }
}
