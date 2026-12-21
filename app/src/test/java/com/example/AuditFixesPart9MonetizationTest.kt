package com.example

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.qodex.data.SettingsRepository
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.IdeThemeId
import com.example.qodex.monetization.AppOpenPolicy
import com.example.qodex.monetization.EntitlementResolver
import com.example.qodex.monetization.InterstitialPolicy
import com.example.qodex.monetization.MonetizationConfig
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
    fun interstitialPolicyEnforcesGraceCooldownAndPremiumRules() {
        val start = 10_000L
        val policy = InterstitialPolicy(
            sessionStartMs = start,
            initialGraceMs = MonetizationConfig.INTERSTITIAL_INITIAL_GRACE_MS,
            cooldownMs = MonetizationConfig.INTERSTITIAL_COOLDOWN_MS
        )

        // Blocked during initial 3-minute grace window
        assertFalse(policy.canShow(start + 60_000L, isPremium = false, isAdReady = true))
        // Allowed after grace window when non-Premium, ready, and not typing
        val firstShowTime = start + MonetizationConfig.INTERSTITIAL_INITIAL_GRACE_MS + 1L
        assertTrue(policy.canShow(firstShowTime, isPremium = false, isAdReady = true))
        // Blocked when Premium, ad missing, or actively typing
        assertFalse(policy.canShow(firstShowTime, isPremium = true, isAdReady = true))
        assertFalse(policy.canShow(firstShowTime, isPremium = false, isAdReady = false))
        assertFalse(policy.canShow(firstShowTime, isPremium = false, isAdReady = true, isTypingActive = true))

        // After showing, enforce 5-minute cooldown
        policy.markShown(firstShowTime)
        assertFalse(policy.canShow(firstShowTime + 4 * 60_000L, isPremium = false, isAdReady = true))
        assertTrue(policy.canShow(firstShowTime + MonetizationConfig.INTERSTITIAL_COOLDOWN_MS, isPremium = false, isAdReady = true))
    }

    @Test
    fun appOpenPolicyEnforcesExpiryCooldownAndOverlapGuards() {
        val policy = AppOpenPolicy(
            cooldownMs = MonetizationConfig.APP_OPEN_COOLDOWN_MS,
            expiryMs = MonetizationConfig.APP_OPEN_EXPIRY_MS
        )
        val loadTime = 100_000L

        assertTrue(
            policy.canShow(
                nowMs = loadTime + 10_000L,
                loadTimeMs = loadTime,
                isPremium = false,
                isAdReady = true,
                isOtherFullScreenAdShowing = false
            )
        )
        assertFalse(
            policy.canShow(
                nowMs = loadTime + 10_000L,
                loadTimeMs = loadTime,
                isPremium = true,
                isAdReady = true,
                isOtherFullScreenAdShowing = false
            )
        )
        assertFalse(
            policy.canShow(
                nowMs = loadTime + 10_000L,
                loadTimeMs = loadTime,
                isPremium = false,
                isAdReady = true,
                isOtherFullScreenAdShowing = true
            )
        )
        assertFalse(
            policy.canShow(
                nowMs = loadTime + MonetizationConfig.APP_OPEN_EXPIRY_MS,
                loadTimeMs = loadTime,
                isPremium = false,
                isAdReady = true,
                isOtherFullScreenAdShowing = false
            )
        )

        policy.markShown(loadTime + 10_000L)
        assertFalse(
            policy.canShow(
                nowMs = loadTime + 10_000L + 60_000L,
                loadTimeMs = loadTime,
                isPremium = false,
                isAdReady = true,
                isOtherFullScreenAdShowing = false
            )
        )
        assertTrue(
            policy.canShow(
                nowMs = loadTime + 10_000L + MonetizationConfig.APP_OPEN_COOLDOWN_MS,
                loadTimeMs = loadTime,
                isPremium = false,
                isAdReady = true,
                isOtherFullScreenAdShowing = false
            )
        )
    }

    @Test
    fun configuredAdMobUnitIdsMatchProductionUnits() {
        assertEquals("ca-app-pub-4308096480522851/8759846203", MonetizationConfig.bannerAdUnitId)
        assertEquals("ca-app-pub-4308096480522851/4489428708", MonetizationConfig.appOpenAdUnitId)
        assertEquals("ca-app-pub-4308096480522851/9783127148", MonetizationConfig.interstitialAdUnitId)
        assertEquals("ca-app-pub-4308096480522851/9167040316", MonetizationConfig.nativeAdUnitId)
    }

    @Test
    fun entitlementResolverPrioritizesLifetimeThenAnnualThenMonthly() {
        assertNull(EntitlementResolver.resolveActivePlanId(emptyList()))
        assertEquals("monthly", EntitlementResolver.resolveActivePlanId(listOf(MonetizationConfig.PRODUCT_MONTHLY)))
        assertEquals(
            "annual",
            EntitlementResolver.resolveActivePlanId(
                listOf(MonetizationConfig.PRODUCT_MONTHLY, MonetizationConfig.PRODUCT_ANNUAL)
            )
        )
        assertEquals(
            "lifetime",
            EntitlementResolver.resolveActivePlanId(
                listOf(
                    MonetizationConfig.PRODUCT_MONTHLY,
                    MonetizationConfig.PRODUCT_ANNUAL,
                    MonetizationConfig.PRODUCT_LIFETIME
                )
            )
        )
    }

    @Test
    fun settingsRepositoryUnlocksAndRevertsPremiumThemesByEntitlement() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val repo = SettingsRepository(context)

        // Start non-Premium: Premium theme cannot be selected
        repo.setPremiumEntitlement(isPremium = false, activePlanId = null)
        repo.updateSettings { it.copy(themeId = IdeThemeId.PREMIUM_NEON) }
        assertEquals(IdeThemeId.FREE_DARK, repo.settingsFlow.first().themeId)

        // Grant Premium: Premium theme persists & survives resetToDefaults
        repo.setPremiumEntitlement(isPremium = true, activePlanId = "annual")
        repo.updateSettings { it.copy(themeId = IdeThemeId.PREMIUM_NEON) }
        assertEquals(IdeThemeId.PREMIUM_NEON, repo.settingsFlow.first().themeId)

        repo.resetToDefaults()
        val entitlementAfterReset = repo.premiumEntitlementFlow.first()
        assertTrue(entitlementAfterReset.isPremium)
        assertEquals("annual", entitlementAfterReset.activePlanId)

        // Set Premium theme again, then revoke entitlement: safely reverts to FREE_DARK
        repo.updateSettings { it.copy(themeId = IdeThemeId.PREMIUM_BLUE) }
        assertEquals(IdeThemeId.PREMIUM_BLUE, repo.settingsFlow.first().themeId)
        repo.setPremiumEntitlement(isPremium = false, activePlanId = null)
        assertEquals(IdeThemeId.FREE_DARK, repo.settingsFlow.first().themeId)
    }

    @Test
    fun premiumScreenShowsLivePriceActiveCardAndRestoreAction() {
        var restoreClicked = false

        composeTestRule.setContent {
            QodexTheme(appLanguage = AppLanguage.RO, isPremium = true) {
                PremiumScreen(
                    appLanguage = AppLanguage.RO,
                    isPremium = true,
                    activePlanId = "annual",
                    planPrices = mapOf("annual" to "119,99 RON"),
                    onRestorePurchases = { restoreClicked = true },
                    onBack = {}
                )
            }
        }

        val listNode = composeTestRule.onNode(androidx.compose.ui.test.hasScrollAction())
        listNode.performScrollToNode(hasTestTag("premium_active_card"))
        composeTestRule.onNodeWithTag("premium_active_card").assertIsDisplayed()

        listNode.performScrollToNode(hasText("119,99 RON"))
        composeTestRule.onNodeWithText("119,99 RON").assertIsDisplayed()

        listNode.performScrollToNode(hasTestTag("plan_annual_button"))
        composeTestRule.onNodeWithTag("plan_annual_button").assertIsNotEnabled()

        listNode.performScrollToNode(hasTestTag("plan_lifetime_button"))
        composeTestRule.onNodeWithTag("plan_lifetime_button").assertIsEnabled()

        listNode.performScrollToNode(hasTestTag("restore_purchases_button"))
        composeTestRule.onNodeWithTag("restore_purchases_button").performClick()
        assertTrue(restoreClicked)
    }
}
