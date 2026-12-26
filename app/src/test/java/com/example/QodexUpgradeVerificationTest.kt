package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.qodex.data.ProjectFileRepository
import com.example.qodex.engine.DiagnosticCoverage
import com.example.qodex.engine.DiagnosticLibrary
import com.example.qodex.engine.StaticCodeAnalyzer
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.IssueSeverity
import com.example.qodex.ui.screens.IntelligenceAccessState
import com.example.qodex.ui.screens.IntelligenceChatUiState
import com.example.qodex.ui.screens.IntelligenceModelOption
import com.example.qodex.ui.screens.PremiumScreen
import com.example.qodex.ui.screens.QodexIntelligenceChatScreen
import com.example.ui.theme.QodexTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QodexUpgradeVerificationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun diagnosticCatalogHasAll1078EntriesAcross13GroupsAnd65ImplementedDetectors() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val entries = DiagnosticLibrary.ensureLoaded(context)
        assertEquals(1078, entries.size)
        assertEquals(55, entries.count { it.coverage == DiagnosticCoverage.PARSER_DIAGNOSTIC })
        assertEquals(1, entries.count { it.coverage == DiagnosticCoverage.LINT_DIAGNOSTIC })
        assertEquals(8, entries.count { it.coverage == DiagnosticCoverage.RUNTIME_DIAGNOSTIC })
        assertEquals(1, entries.count { it.coverage == DiagnosticCoverage.ACTIVE_DETECTOR })
        assertEquals(0, entries.count { it.coverage == DiagnosticCoverage.COMPILER_DIAGNOSTIC })
        assertEquals(1013, entries.count { it.coverage == DiagnosticCoverage.CATALOG_ONLY })
        assertEquals(65, entries.count { it.coverage.isImplemented })
        assertEquals(entries.size, entries.map { it.ruleId }.toSet().size)
        assertEquals(entries.size, entries.map { it.originalIdentifier }.toSet().size)

        // Verify fixed misclassification (-Werror is a compile error, not a warning)
        val werror = DiagnosticLibrary.findByRuleId("java_compiler_err_warnings_and_werror")
        assertNotNull(werror)
        assertEquals("compile", werror!!.category)
        assertEquals("ERROR", werror.severity)
        assertEquals("COMPILE_ERROR", werror.stage)

        val expectedGroups = mapOf(
            "JAVA" to 250,
            "KOTLIN" to 200,
            "RUST" to 160,
            "CPP" to 160,
            "PYTHON" to 51,
            "JAVASCRIPT" to 8,
            "TYPESCRIPT" to 86,
            "PHP" to 26,
            "PERL" to 51,
            "RUBY" to 29,
            "HTML" to 33,
            "CSS" to 8,
            "JSON" to 16
        )
        assertEquals(expectedGroups, entries.groupingBy { it.language }.eachCount())

        // Every implemented entry has rich 6-part RO/EN explanations, examples, and verification
        entries.filter { it.coverage.isImplemented }.forEach { entry ->
            assertTrue("Missing RO explanation for ${entry.ruleId}", entry.explanationRo.isNotBlank())
            assertTrue("Missing EN explanation for ${entry.ruleId}", entry.explanationEn.isNotBlank())
            assertTrue("Missing causeRo for ${entry.ruleId}", entry.causeRo.isNotBlank())
            assertTrue("Missing badExample for ${entry.ruleId}", entry.badExample.isNotBlank())
            assertTrue("Missing goodExample for ${entry.ruleId}", entry.goodExample.isNotBlank())
            assertTrue("Missing verificationRo for ${entry.ruleId}", entry.verificationRo.isNotBlank())
            assertTrue("Missing verificationEn for ${entry.ruleId}", entry.verificationEn.isNotBlank())
        }
    }

    @Test
    fun all16JsonRfc8259DetectorsFireOnMalformedInputsAndIgnoreValidStrings() {
        val cases = listOf(
            "json_member_name_unquoted" to "{key: 1}",
            "json_missing_colon" to "{\"key\" 1}",
            "json_missing_comma_object" to "{\"a\": 1 \"b\": 2}",
            "json_missing_comma_array" to "[1 2]",
            "json_trailing_comma_object" to "{\"a\": 1,}",
            "json_trailing_comma_array" to "[1,]",
            "json_unterminated_string" to "{\"a\": \"unterminated}",
            "json_unescaped_control_char" to "{\"a\": \"col1\tcol2\"}",
            "json_invalid_escape" to "{\"a\": \"bad\\qescape\"}",
            "json_invalid_literal" to "{\"a\": truX}",
            "json_leading_zero_number" to "{\"a\": 01}",
            "json_minus_without_digit" to "{\"a\": -}",
            "json_fraction_missing_digits" to "{\"a\": 1.}",
            "json_exponent_missing_digits" to "{\"a\": 1e+}",
            "json_missing_value" to "{\"a\": }",
            "json_trailing_content" to "{\"a\": 1} extra"
        )

        for ((expectedRule, payload) in cases) {
            val issues = StaticCodeAnalyzer.analyze("test.json", "test.json", payload, CodeLanguage.JSON)
            assertTrue(
                "Expected $expectedRule for payload <$payload>, got ${issues.map { it.ruleId }}",
                issues.any { it.ruleId == expectedRule && it.severity == IssueSeverity.ERROR && it.line != null }
            )
        }

        // Valid JSON containing tricky text inside strings must report zero errors
        val validJson = """
            {
              "sample": "{unquoted: 1, [1 2], truX, 01, 1e+}",
              "escaped": "line1\nline2\t\"quoted\"\\\u0041",
              "number": -0.25e+2,
              "nested": [true, false, null, []]
            }
        """.trimIndent()
        val validIssues = StaticCodeAnalyzer.analyze("ok.json", "ok.json", validJson, CodeLanguage.JSON)
        assertTrue(validIssues.none { it.severity == IssueSeverity.ERROR })
    }

    @Test
    fun all7HtmlDetectorsFireCorrectlyAndSkipCommentsScriptAndQuotes() {
        val cases = listOf(
            "html_abrupt_empty_comment" to "<!-->",
            "html_abrupt_empty_comment" to "<!--->",
            "html_duplicate_attribute" to "<div id=\"a\" id=\"b\"></div>",
            "html_end_tag_with_attributes" to "</div class=\"x\">",
            "html_end_tag_trailing_solidus" to "</div/>",
            "html_eof_in_comment" to "<div><!-- unclosed comment",
            "html_eof_in_tag" to "<div class=\"x\"",
            "html_missing_attribute_value" to "<input type=>"
        )

        for ((expectedRule, html) in cases) {
            val issues = StaticCodeAnalyzer.analyze("page.html", "page.html", html, CodeLanguage.HTML)
            val expectedSeverity = if (expectedRule == "html_duplicate_attribute") IssueSeverity.WARNING else IssueSeverity.ERROR
            assertTrue(
                "Expected $expectedRule ($expectedSeverity) for <$html>, got ${issues.map { "${it.ruleId}:${it.severity}" }}",
                issues.any { it.ruleId == expectedRule && it.severity == expectedSeverity }
            )
        }

        // Clean HTML with misleading patterns inside comment, script, and attribute values
        val cleanHtml = """
            <!DOCTYPE html>
            <html>
              <body>
                <!-- <div id="a" id="b"> </div class="x"> <input type=> -->
                <p title="</div/> <input type=>">Hello</p>
                <script>
                  const s = "<div id='a' id='a'><!>";
                </script>
              </body>
            </html>
        """.trimIndent()
        val cleanIssues = StaticCodeAnalyzer.analyze("clean.html", "clean.html", cleanHtml, CodeLanguage.HTML)
        assertTrue(
            "Unexpected HTML errors/warnings: $cleanIssues",
            cleanIssues.none { it.severity == IssueSeverity.ERROR || it.severity == IssueSeverity.WARNING }
        )
    }

    @Test
    fun cssBracePythonTabAndEmptyFileBehaveAccurately() {
        val badCss = "body { color: red;"
        val cssIssues = StaticCodeAnalyzer.analyze("a.css", "a.css", badCss, CodeLanguage.CSS)
        assertTrue(cssIssues.any { it.ruleId == "css_unmatched_brace" })

        val goodCss = """
            /* { unmatched brace inside comment */
            .x::after { content: "}"; color: #fff; }
        """.trimIndent()
        assertTrue(
            StaticCodeAnalyzer.analyze("ok.css", "ok.css", goodCss, CodeLanguage.CSS)
                .none { it.ruleId == "css_unmatched_brace" }
        )

        val tabPy = "def f():\n\treturn 1\n"
        val pyIssues = StaticCodeAnalyzer.analyze("a.py", "a.py", tabPy, CodeLanguage.PYTHON)
        assertTrue(pyIssues.none { it.ruleId == "python_tab_indentation" })
        assertTrue(
            pyIssues.any {
                it.ruleId == "python_pep8_tab_indentation" &&
                    it.severity == IssueSeverity.WARNING &&
                    it.coverageTag == DiagnosticCoverage.LINT_DIAGNOSTIC.raw
            }
        )

        val cleanPy = """
            def f():
                doc = '''
            \tnot indentation
                '''
                # \t comment
                return doc
        """.trimIndent()
        assertTrue(
            StaticCodeAnalyzer.analyze("ok.py", "ok.py", cleanPy, CodeLanguage.PYTHON)
                .none { it.ruleId == "python_tab_indentation" || it.ruleId == "python_pep8_tab_indentation" }
        )

        // Empty file reports nullable line instead of fake line 1
        val emptyIssues = StaticCodeAnalyzer.analyze("empty.txt", "empty.txt", "", CodeLanguage.TEXT)
        assertEquals(1, emptyIssues.size)
        assertEquals("info_empty_file", emptyIssues.first().ruleId)
        assertNull(emptyIssues.first().line)
    }

    @Test
    fun repositoryEnforcesCanonicalPathsAndLocalProjectOperations(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ProjectFileRepository(context)

        // Name validation rejects traversal and separators
        assertTrue(runCatching { repo.validateEntryName("../escape") }.isFailure)
        assertTrue(runCatching { repo.validateEntryName("a/b") }.isFailure)
        assertTrue(runCatching { repo.validateEntryName("a\\b") }.isFailure)
        assertTrue(runCatching { repo.validateEntryName("..") }.isFailure)
        assertEquals("valid_file.py", repo.validateEntryName(" valid_file.py "))

        val base = Files.createTempDirectory("qodex_base_test").toFile()
        val outside = Files.createTempDirectory("qodex_outside_test").toFile()
        try {
            assertTrue(runCatching { repo.ensureContainedIn(base, File(base, "../outside")) }.isFailure)
            val safeChild = repo.ensureContainedIn(base, File(base, "sub/file.txt"))
            assertNotNull(safeChild)

            // Symlink escape guard (if OS permits creating symlinks)
            val secret = File(outside, "secret.txt").apply { writeText("nope") }
            val link = File(base, "escape_link")
            val linkCreated = runCatching { Files.createSymbolicLink(link.toPath(), secret.toPath()) }.isSuccess
            if (linkCreated) {
                assertTrue(runCatching { repo.ensureContainedIn(base, link) }.isFailure)
            }
        } finally {
            base.deleteRecursively()
            outside.deleteRecursively()
        }

        // End-to-end local create, rename, move, archive, delete
        val created = repo.createProject("UpgradeUnitProj").getOrThrow()
        val fileA = File(created.rootPath, "a.py").apply { writeText("print(1)\n") }
        val folderB = File(created.rootPath, "pkg").apply { mkdirs() }

        val moved = repo.moveEntry(fileA.absolutePath, folderB.absolutePath, created.rootPath).getOrThrow()
        assertTrue(moved.absolutePath.endsWith("/pkg/a.py"))
        assertTrue(moved.exists())

        // Cannot move directory into itself
        assertTrue(repo.moveEntry(folderB.absolutePath, folderB.absolutePath, created.rootPath).isFailure)

        val renamed = repo.renameProject(created.rootPath, "UpgradeUnitProjRenamed").getOrThrow()
        assertEquals("UpgradeUnitProjRenamed", renamed.name)

        val archiveZip = repo.archiveProject(renamed.rootPath, removeOriginal = false).getOrThrow()
        assertTrue(archiveZip.exists() && archiveZip.length() > 0L)
        assertTrue(repo.listArchivedProjects().any { it.absolutePath == archiveZip.absolutePath })

        assertTrue(repo.deleteProject(renamed.rootPath).isSuccess)
        archiveZip.delete()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun intelligenceScreenShowsProLockAndExactModelIdentitiesAndUnconfiguredState() {
        var upgradeClicked = false
        composeTestRule.setContent {
            QodexTheme(appLanguage = AppLanguage.RO) {
                QodexIntelligenceChatScreen(
                    state = IntelligenceChatUiState(
                        selectedModel = IntelligenceModelOption.CODER_PRO,
                        accessState = IntelligenceAccessState.LOCKED_REQUIRES_PRO
                    ),
                    appLanguage = AppLanguage.RO,
                    onBack = {},
                    onSelectModel = {},
                    onDraftChange = {},
                    onSendMessage = {},
                    onTriggerPlannedAction = {},
                    onOpenProUpgrade = { upgradeClicked = true }
                )
            }
        }

        assertEquals("QODEX Intelligence 1.1 Coder Pro", IntelligenceModelOption.CODER_PRO.displayIdentity)
        assertEquals("Claude Haiku 5.5", IntelligenceModelOption.CODER_PRO.plannedBackingModel)
        assertEquals("QODEX Intelligence 1.3 Coder Flash", IntelligenceModelOption.CODER_FLASH.displayIdentity)
        assertEquals("GPT-6 Luna", IntelligenceModelOption.CODER_FLASH.plannedBackingModel)

        composeTestRule.onNodeWithText("QODEX Intelligence 1.1 Coder Pro").assertIsDisplayed()
        composeTestRule.onNodeWithText("QODEX Intelligence 1.3 Coder Flash").assertIsDisplayed()
        assertEquals(0, composeTestRule.onAllNodes(androidx.compose.ui.test.hasText("Claude Haiku 5.5", substring = true)).fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodes(androidx.compose.ui.test.hasText("GPT-6 Luna", substring = true)).fetchSemanticsNodes().size)

        composeTestRule.onNodeWithTag("intelligence_pro_lock_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("intelligence_message_input").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("intelligence_send_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("intelligence_upgrade_pro_button").performClick()
        assertTrue(upgradeClicked)
    }

    @Test
    fun premiumScreenContextualProEntryHighlightsProBannerAndHero() {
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

        composeTestRule.onNodeWithTag("premium_required_reason_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hero_tier_card_pro").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hero_purchase_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("PLĂTEȘTE · 69,99 RON").assertIsDisplayed()
        assertEquals(0, composeTestRule.onAllNodes(androidx.compose.ui.test.hasText("Claude Haiku 5.5", substring = true)).fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodes(androidx.compose.ui.test.hasText("GPT-6 Luna", substring = true)).fetchSemanticsNodes().size)
    }
}
