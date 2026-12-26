package com.example

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.qodex.engine.diagnostics.DiagnosticEngine
import com.example.qodex.engine.DiagnosticGuideEntry
import com.example.qodex.engine.DiagnosticLibrary
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.PremiumPricingCatalog
import com.example.qodex.ui.components.INTELLIGENCE_AUTO_LABEL_RO
import com.example.qodex.ui.components.INTELLIGENCE_AVAILABLE_IN_PRO_RO
import com.example.qodex.ui.components.INTELLIGENCE_CONTINUE_IN_PRO_RO
import com.example.qodex.ui.components.OFFLINE_GUIDE_SOURCE_RO
import com.example.qodex.ui.screens.DiagnosticExplanationConversationContent
import com.example.qodex.ui.screens.IntelligenceAccessState
import com.example.qodex.ui.screens.IntelligenceChatUiState
import com.example.qodex.ui.screens.IntelligenceModelOption
import com.example.qodex.ui.screens.PremiumScreen
import com.example.ui.theme.QodexTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class QodexGuideConversationUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        DiagnosticLibrary.ensureLoaded(context)
    }

    @Test
    fun offlineGuideRendersFullWidthAssistantBubbleWithNoFakeUserMessageAndDiscreteSource() {
        val issue = DiagnosticEngine.analyze("config.json", "config.json", "{\"a\": 1,}", CodeLanguage.JSON).first()
        var quickFixOpened = false
        var jumpClicked = false
        var proUpgradeClicked = false
        var sendAttempts = 0

        composeTestRule.setContent {
            QodexTheme(appLanguage = AppLanguage.RO) {
                DiagnosticExplanationConversationContent(
                    issue = issue,
                    appLanguage = AppLanguage.RO,
                    intelligenceState = IntelligenceChatUiState(
                        accessState = IntelligenceAccessState.LOCKED_REQUIRES_PRO,
                        hasFreeModelsRoute = false,
                        messages = emptyList()
                    ),
                    guideLoader = { target ->
                        DiagnosticLibrary.findByRuleId(target.guideId ?: target.ruleId)
                    },
                    onOpenQuickFix = { quickFixOpened = true },
                    onJumpToCode = { jumpClicked = true },
                    onSelectModel = {},
                    onSelectAuto = {},
                    onDraftChange = {},
                    onSendMessage = { sendAttempts++ },
                    onOpenProUpgrade = { proUpgradeClicked = true },
                    onDismiss = {}
                )
            }
        }

        composeTestRule.waitForIdle()

        // 1. Unified header + full-width assistant bubble matching conversation container width
        composeTestRule.onAllNodesWithText("QODEX Intelligence").assertCountEquals(2)
        val listBounds = composeTestRule.onNodeWithTag("offline_guide_conversation_list").getUnclippedBoundsInRoot()
        val bubbleBounds = composeTestRule.onNodeWithTag("offline_guide_assistant_bubble").getUnclippedBoundsInRoot()
        val listWidth = listBounds.right - listBounds.left
        val bubbleWidth = bubbleBounds.right - bubbleBounds.left
        assertTrue(
            "Expected assistant bubble ($bubbleWidth) to span full conversation width ($listWidth)",
            (listWidth - bubbleWidth) <= 2.dp
        )

        // 2. No fake user message bubble before the explanation
        assertEquals(0, composeTestRule.onAllNodes(hasText("Explică-mi", substring = true)).fetchSemanticsNodes().size)

        // 3. Discrete offline source label
        composeTestRule.onNodeWithTag("offline_guide_source_label").assertIsDisplayed()
        composeTestRule.onNodeWithText(OFFLINE_GUIDE_SOURCE_RO).assertIsDisplayed()

        // 4. Non-Pro composer strictly disabled, no sends possible, Pro upgrade accessible
        composeTestRule.onNodeWithText(INTELLIGENCE_CONTINUE_IN_PRO_RO).assertIsDisplayed()
        composeTestRule.onNodeWithTag("guide_intelligence_message_input").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("guide_intelligence_send_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("guide_intelligence_upgrade_pro_button").performClick()
        assertTrue(proUpgradeClicked)
        assertEquals(0, sendAttempts)

        // 5. Auto does NOT pretend free models exist; offline mode shown separately
        composeTestRule.onNodeWithTag("intelligence_offline_mode_indicator").assertIsDisplayed()
        composeTestRule.onNodeWithText(INTELLIGENCE_AUTO_LABEL_RO).assertIsDisplayed()
        composeTestRule.onNodeWithTag("intelligence_model_AUTO").assertIsNotEnabled()

        // 6. Pro models locked with exact label
        composeTestRule.onNodeWithText("QODEX Intelligence 1.1 Coder Pro").assertIsDisplayed()
        composeTestRule.onNodeWithText("QODEX Intelligence 1.3 Coder Flash").assertIsDisplayed()
        composeTestRule.onNodeWithTag("intelligence_model_CODER_PRO").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("intelligence_model_CODER_FLASH").assertIsNotEnabled()
        composeTestRule.onAllNodesWithText(INTELLIGENCE_AVAILABLE_IN_PRO_RO).assertCountEquals(2)

        // 7. Existing explanation actions (Quick Fix & Jump to code) remain functional
        composeTestRule.onNodeWithTag("offline_guide_quick_fix_button").performScrollTo().performClick()
        assertTrue(quickFixOpened)
        composeTestRule.onNodeWithTag("offline_guide_jump_button").performScrollTo().performClick()
        assertTrue(jumpClicked)
    }

    @Test
    fun offlineGuideShowsRealLocalLookupLoadingStateUntilResolved() {
        val issue = DiagnosticEngine.analyze("config.json", "config.json", "{\"a\": 1,}", CodeLanguage.JSON).first()
        val gate = CompletableDeferred<DiagnosticGuideEntry?>()
        val realGuide = DiagnosticLibrary.findByRuleId(issue.guideId ?: issue.ruleId)

        composeTestRule.setContent {
            QodexTheme(appLanguage = AppLanguage.RO) {
                DiagnosticExplanationConversationContent(
                    issue = issue,
                    appLanguage = AppLanguage.RO,
                    intelligenceState = IntelligenceChatUiState(
                        accessState = IntelligenceAccessState.LOCKED_REQUIRES_PRO
                    ),
                    guideLoader = { gate.await() },
                    onOpenQuickFix = null,
                    onJumpToCode = null,
                    onSelectModel = {},
                    onSelectAuto = {},
                    onDraftChange = {},
                    onSendMessage = {},
                    onOpenProUpgrade = {},
                    onDismiss = {}
                )
            }
        }

        // Loading indicator visible while actual lookup is running (no fake delay, no fake AI reasoning)
        composeTestRule.onNodeWithTag("offline_guide_loading_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Se caută explicația în biblioteca locală...").assertIsDisplayed()
        assertEquals(0, composeTestRule.onAllNodes(hasText("Se gândește", substring = true)).fetchSemanticsNodes().size)

        // Complete lookup -> indicator disappears and explanation appears
        gate.complete(realGuide)
        composeTestRule.waitForIdle()
        assertEquals(0, composeTestRule.onAllNodes(hasText("Se caută explicația în biblioteca locală...")).fetchSemanticsNodes().size)
        composeTestRule.onNodeWithTag("offline_guide_assistant_bubble").assertIsDisplayed()
        composeTestRule.onNodeWithText(OFFLINE_GUIDE_SOURCE_RO).assertIsDisplayed()
    }

    @Test
    fun proReadyStateEnablesComposerAndModelSelection() {
        val issue = DiagnosticEngine.analyze("config.json", "config.json", "{\"a\": 1,}", CodeLanguage.JSON).first()
        var selectedModel: IntelligenceModelOption = IntelligenceModelOption.CODER_PRO
        var draft = ""
        var sentCount = 0

        composeTestRule.setContent {
            QodexTheme(appLanguage = AppLanguage.RO) {
                DiagnosticExplanationConversationContent(
                    issue = issue,
                    appLanguage = AppLanguage.RO,
                    intelligenceState = IntelligenceChatUiState(
                        selectedModel = selectedModel,
                        accessState = IntelligenceAccessState.READY,
                        draftInput = "Explică mai simplu"
                    ),
                    guideLoader = { DiagnosticLibrary.findByRuleId(it.guideId ?: it.ruleId) },
                    onOpenQuickFix = null,
                    onJumpToCode = null,
                    onSelectModel = { selectedModel = it },
                    onSelectAuto = {},
                    onDraftChange = { draft = it },
                    onSendMessage = { sentCount++ },
                    onOpenProUpgrade = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("intelligence_model_CODER_PRO").assertIsEnabled()
        composeTestRule.onNodeWithTag("intelligence_model_CODER_FLASH").assertIsEnabled().performClick()
        assertEquals(IntelligenceModelOption.CODER_FLASH, selectedModel)

        composeTestRule.onNodeWithTag("guide_intelligence_message_input")
            .assertIsEnabled()
            .performTextInput("?")
        assertTrue(draft.isNotEmpty())

        composeTestRule.onNodeWithTag("guide_intelligence_send_button")
            .assertIsEnabled()
            .performClick()
        assertEquals(1, sentCount)
    }

    @Test
    fun proPlanDisplaysExactAccesCompletLaQodexIntelligenceBenefit() {
        val proTier = PremiumPricingCatalog.tiers.first { it.tierId == "pro" }
        assertTrue(proTier.benefitsRo.contains("Acces complet la QODEX Intelligence"))
        assertTrue(proTier.benefitsEn.contains("Full access to QODEX Intelligence"))

        composeTestRule.setContent {
            QodexTheme(appLanguage = AppLanguage.RO) {
                PremiumScreen(
                    appLanguage = AppLanguage.RO,
                    requiredPlanId = "pro",
                    isBillingConfigured = false,
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Acces complet la QODEX Intelligence").performScrollTo().assertIsDisplayed()
    }
}
