package com.example

import android.app.Application
import android.webkit.WebView
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import androidx.test.core.app.ApplicationProvider
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.ColorTargetKey
import com.example.qodex.model.EditorTab
import com.example.qodex.model.IdeSettings
import com.example.qodex.model.TerminalEntry
import com.example.qodex.model.TerminalEntryType
import com.example.qodex.model.stringsFor
import com.example.qodex.ui.components.CodeEditorArea
import com.example.qodex.ui.components.IdeStatusBar
import com.example.qodex.ui.components.RetractableTerminalPanel
import com.example.qodex.ui.components.calculateScrollYForLine
import com.example.qodex.ui.modals.ColorPickerDialog
import com.example.qodex.ui.modals.configurePreviewWebSettings
import com.example.qodex.ui.modals.loadPreviewContentIfChanged
import com.example.qodex.ui.modals.parseValidHexRgb
import com.example.qodex.ui.modals.sanitizeHexInput
import com.example.ui.theme.QodexTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuditFixesPart5UiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun a7_calculateScrollYForLineComputesExpectedOffset() {
        assertEquals(0, calculateScrollYForLine(targetLine = 1, lineHeightPx = 30f, topPaddingPx = 10f))
        assertEquals(0, calculateScrollYForLine(targetLine = 0, lineHeightPx = 30f, topPaddingPx = 10f))
        assertEquals(100, calculateScrollYForLine(targetLine = 4, lineHeightPx = 30f, topPaddingPx = 10f))
    }

    @Test
    fun a9_terminalScrollsWhenLastEntryIdChangesAtFixedSize() {
        val initialEntries = (1..30).map {
            TerminalEntry(id = "id-$it", text = "line $it", type = TerminalEntryType.OUTPUT)
        }
        var entries by mutableStateOf(initialEntries)

        composeTestRule.setContent {
            QodexTheme(appLanguage = AppLanguage.RO) {
                RetractableTerminalPanel(
                    isVisible = true,
                    projectName = "Demo",
                    entries = entries,
                    settings = IdeSettings(terminalHeightDp = 120),
                    onToggleVisibility = {},
                    onClear = {},
                    onSubmitCommand = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("line 30").assertIsDisplayed()

        // Same list size (30), sliding window with new last entry ID
        entries = initialEntries.drop(1) + TerminalEntry(
            id = "id-31-new",
            text = "line 31 latest",
            type = TerminalEntryType.OUTPUT
        )
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("line 31 latest").assertIsDisplayed()
    }

    @Test
    fun m5_statusBarShowsSavedLabelWhenCleanEvenWithAutoSaveOn() {
        val strings = stringsFor(ApplicationProvider.getApplicationContext<Application>(), AppLanguage.RO)
        val cleanTab = EditorTab(
            filePath = "/tmp/main.py",
            relativePath = "main.py",
            fileName = "main.py",
            content = "print(1)",
            savedContent = "print(1)",
            language = CodeLanguage.PYTHON
        )

        composeTestRule.setContent {
            QodexTheme(appLanguage = AppLanguage.RO) {
                IdeStatusBar(
                    activeTab = cleanTab,
                    settings = IdeSettings(autoSaveEnabled = true, showStatusSaveState = true),
                    isTerminalVisible = false,
                    onToggleTerminal = {}
                )
            }
        }
        composeTestRule.onNodeWithText(strings.savedLabel).assertIsDisplayed()
    }

    @Test
    fun b15_gutterRowHeightMatchesScaledLineHeightAndGuardsBreakpoints() {
        val scales = listOf(1.0f, 1.3f, 2.0f)
        var currentScale by mutableStateOf(scales.first())
        val toggledLines = mutableListOf<Int>()
        val settings = IdeSettings(
            editorFontSizeSp = 14f,
            lineHeightMultiplier = 1.4f,
            showLineNumbers = true,
            showBreakpointDots = false
        )
        val tab = EditorTab(
            filePath = "/tmp/app.py",
            relativePath = "app.py",
            fileName = "app.py",
            content = "line1\nline2\nline3\nline4\nline5",
            savedContent = "line1\nline2\nline3\nline4\nline5",
            language = CodeLanguage.PYTHON
        )

        var capturedExpectedDp = 0f
        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            val testDensity = Density(baseDensity.density, fontScale = currentScale)
            capturedExpectedDp = with(testDensity) {
                (settings.editorFontSizeSp * settings.lineHeightMultiplier).sp.toDp().value
            }
            CompositionLocalProvider(LocalDensity provides testDensity) {
                QodexTheme(appLanguage = AppLanguage.RO) {
                    CodeEditorArea(
                        activeTab = tab,
                        settings = settings,
                        completions = emptyList(),
                        showFindReplace = false,
                        findQuery = "",
                        replaceQuery = "",
                        onContentChanged = { _, _ -> },
                        onToggleBreakpoint = { toggledLines.add(it) },
                        onInsertCompletion = {},
                        onInsertQuickKey = {},
                        onFindQueryChange = {},
                        onReplaceQueryChange = {},
                        onReplaceNext = {},
                        onReplaceAll = {},
                        onCloseFindReplace = {},
                        onOpenExplorer = {}
                    )
                }
            }
        }

        scales.forEach { scale ->
            currentScale = scale
            composeTestRule.waitForIdle()
            val expectedHeightDp = capturedExpectedDp
            val bounds1 = composeTestRule.onNodeWithText("1").getUnclippedBoundsInRoot()
            val bounds2 = composeTestRule.onNodeWithText("2").getUnclippedBoundsInRoot()
            val stepDp = bounds2.top.value - bounds1.top.value
            assertTrue(
                "Expected gutter line step ~$expectedHeightDp dp at fontScale=$scale, got $stepDp dp",
                abs(stepDp - expectedHeightDp) <= 1.5f
            )
        }

        composeTestRule.onNodeWithText("2").performClick()
        assertTrue("Breakpoint toggle must be blocked when showBreakpointDots=false", toggledLines.isEmpty())
    }

    @Test
    @Suppress("DEPRECATION")
    fun b18_c19_webPreviewSettingsHardenedAndLoadsOncePerKey() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        var loadCalls = 0
        val webView = object : WebView(context) {
            override fun loadDataWithBaseURL(
                baseUrl: String?,
                data: String,
                mimeType: String?,
                encoding: String?,
                historyUrl: String?
            ) {
                loadCalls++
            }
        }

        configurePreviewWebSettings(webView.settings)
        assertFalse(webView.settings.allowFileAccess)
        assertFalse(webView.settings.allowContentAccess)
        assertFalse(webView.settings.allowFileAccessFromFileURLs)
        assertFalse(webView.settings.allowUniversalAccessFromFileURLs)
        assertFalse(webView.settings.domStorageEnabled)

        val key1 = Triple(0, "about:blank", "<h1>Hi</h1>")
        assertTrue(loadPreviewContentIfChanged(webView, key1, "about:blank", "<h1>Hi</h1>"))
        assertFalse(loadPreviewContentIfChanged(webView, key1, "about:blank", "<h1>Hi</h1>"))
        assertEquals("Identical key must not reload WebView", 1, loadCalls)

        val key2 = Triple(1, "about:blank", "<h1>Hi</h1>")
        assertTrue(loadPreviewContentIfChanged(webView, key2, "about:blank", "<h1>Hi</h1>"))
        assertEquals("Changed reload nonce must trigger reload", 2, loadCalls)

        webView.stopLoading()
        webView.destroy()
    }

    @Test
    fun m2_hexSanitizerAndValidatorRejectInvalidHexAndDisableConfirm() {
        assertEquals("#1A2B3C", sanitizeHexInput("#1a2b3cZZZ##"))
        assertEquals("FF00AA", sanitizeHexInput("ff00aa123"))
        assertEquals("#AB", sanitizeHexInput("#a#b"))
        assertEquals(0x1A2B3C, parseValidHexRgb("#1A2B3C"))
        assertEquals(0x1A2B3C, parseValidHexRgb("1A2B3C"))
        assertNull(parseValidHexRgb("#123"))
        assertNull(parseValidHexRgb("#GGGGGG"))
        assertNull(parseValidHexRgb(""))

        var confirmed: Long? = null
        composeTestRule.setContent {
            QodexTheme(appLanguage = AppLanguage.RO) {
                ColorPickerDialog(
                    targetKey = ColorTargetKey.ACCENT,
                    currentColor = Color(0xFF112233),
                    isOverridden = false,
                    appLanguage = AppLanguage.RO,
                    onConfirm = { confirmed = it },
                    onResetColor = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("color_hex_input").performTextClearance()
        composeTestRule.onNodeWithTag("color_hex_input").performTextInput("#12")
        composeTestRule.onNodeWithTag("confirm_color_button").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("color_hex_input").performTextClearance()
        composeTestRule.onNodeWithTag("color_hex_input").performTextInput("#336699")
        composeTestRule.onNodeWithTag("confirm_color_button").assertIsEnabled()
        composeTestRule.onNodeWithTag("confirm_color_button").performClick()
        assertEquals(0xFF336699L, confirmed)
    }
}
