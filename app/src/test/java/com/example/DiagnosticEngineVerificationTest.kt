package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.qodex.engine.DiagnosticCoverage
import com.example.qodex.engine.DiagnosticLibrary
import com.example.qodex.engine.StaticCodeAnalyzer
import com.example.qodex.engine.diagnostics.DiagnosticEngine
import com.example.qodex.engine.diagnostics.JavaScriptRuntimeDiagnosticParser
import com.example.qodex.engine.diagnostics.QuickFixApplier
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.DebuggerState
import com.example.qodex.model.DiagnosticIssue
import com.example.qodex.model.DiagnosticStage
import com.example.qodex.model.IssueSeverity
import com.example.qodex.ui.screens.ProblemsAndDebuggerScreen
import com.example.ui.theme.QodexTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DiagnosticEngineVerificationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        DiagnosticLibrary.ensureLoaded(context)
        DiagnosticEngine.clearCache()
    }

    @Test
    fun html5TokenizerCoversAll29CatalogedParseErrorsWithoutFalsePositives() {
        val cases = listOf(
            "html_abrupt_empty_comment" to "<!-->",
            "html_html_abrupt_doctype_public_identifier" to "<!DOCTYPE html PUBLIC \"-//W3C>",
            "html_html_abrupt_doctype_system_identifier" to "<!DOCTYPE html SYSTEM \"about:legacy>",
            "html_html_absence_of_digits_in_numeric_character_reference" to "<p>&#;</p>",
            "html_html_cdata_in_html_content" to "<div><![CDATA[raw]]></div>",
            "html_html_character_reference_outside_unicode_range" to "<p>&#x110000;</p>",
            "html_html_control_character_in_input_stream" to "<p>a\u0007b</p>",
            "html_html_control_character_reference" to "<p>a&#x07;b</p>",
            "html_html_disallowed_processing_instruction_target" to "<?xml version=\"1.0\"?>",
            "html_duplicate_attribute" to "<div id=\"a\" id=\"b\"></div>",
            "html_end_tag_with_attributes" to "</div class=\"x\">",
            "html_end_tag_trailing_solidus" to "</div/>",
            "html_html_eof_before_tag_name" to "<div>ok</div><",
            "html_html_eof_in_cdata" to "<div><![CDATA[unclosed",
            "html_eof_in_comment" to "<!-- unclosed",
            "html_html_eof_in_doctype" to "<!DOCTYPE html",
            "html_html_eof_in_processing_instruction" to "<?xml version=\"1.0\"",
            "html_html_eof_in_script_html_comment_like_text" to "<script><!-- unclosed",
            "html_eof_in_tag" to "<div class=\"x\"",
            "html_html_incorrectly_opened_comment" to "<!- bad -->",
            "html_html_invalid_first_character_of_tag_name" to "<p><${'$'}bad</p>",
            "html_missing_attribute_value" to "<input value=>",
            "html_html_missing_doctype" to "<html><body>Hi</body></html>",
            "html_html_missing_doctype_name" to "<!DOCTYPE>",
            "html_html_missing_end_tag_name" to "<div>ok</>",
            "html_html_missing_whitespace_between_attributes" to "<div id=\"a\"class=\"b\"></div>",
            "html_html_unexpected_null_character" to "<p>a\u0000b</p>",
            "html_html_unexpected_solidus_in_tag" to "<div / class=\"x\"></div>",
            "html_html_unknown_named_character_reference" to "<p>&unknownentity;</p>"
        )

        assertEquals(29, cases.map { it.first }.toSet().size)

        for ((rule, html) in cases) {
            val issues = DiagnosticEngine.analyze("t.html", "t.html", html, CodeLanguage.HTML)
            assertTrue(
                "Expected HTML rule $rule for <$html>, got ${issues.map { it.ruleId }}",
                issues.any {
                    it.ruleId == rule &&
                        it.coverageTag == DiagnosticCoverage.PARSER_DIAGNOSTIC.raw &&
                        it.language == CodeLanguage.HTML &&
                        it.line != null
                }
            )
        }

        // Tricky valid HTML with entities, comments, script, style, URL query params, and prose '<'
        val cleanHtml = """
            <!DOCTYPE html>
            <html lang="ro">
              <head><title>QODEX &amp; Co &copy; &euro;</title></head>
              <body>
                <!-- <div id="a" id="a"> </div/> &bogus; <![CDATA[x]]> -->
                <a href="https://example.com?a=1&foo=2">a &lt; b</a>
                <p>If x < 10 and y > 2 then OK</p>
                <style>.x::after { content: "</div/> &bad;"; }</style>
                <script>
                  const s = "<!-- not an error --> <div id='a' id='a'>";
                </script>
              </body>
            </html>
        """.trimIndent()
        val cleanIssues = DiagnosticEngine.analyze("clean.html", "clean.html", cleanHtml, CodeLanguage.HTML)
        assertTrue(
            "Unexpected HTML diagnostics on clean HTML: $cleanIssues",
            cleanIssues.none { it.severity == IssueSeverity.ERROR || it.severity == IssueSeverity.WARNING }
        )
    }

    @Test
    fun cssParserCovers7RulesAndIgnoresCustomVendorAndDynamicValues() {
        val badCssCases = listOf(
            "css_unmatched_brace" to "body { color: red;",
            "css_css_missing_semicolon_between_declarations_causing_the_combin_f05e2e" to ".a {\n  color: red\n  background: blue;\n}",
            "css_css_malformed_at_rule_prelude_or_at_rule_block_rejected_by_th_621820" to "@media {\n  body { color: red; }\n}",
            "css_css_missing_or_invalid_required_syntax_descriptor_in_an_prope_25e521" to "@property --x { inherits: false; }",
            "css_css_selector_invalid_according_to_the_selector_grammar_invali_b4ff00" to ".btn, { color: white; }",
            "css_css_unknown_or_invalid_property_name_declaration_is_discarded" to ".a { colr: red; }",
            "css_css_property_value_does_not_match_the_property_s_required_val_149a29" to ".a { display: flx; opacity: 2; }"
        )

        for ((expectedRule, css) in badCssCases) {
            val issues = DiagnosticEngine.analyze("s.css", "s.css", css, CodeLanguage.CSS)
            val expectedCoverage = if (expectedRule == "css_css_unknown_or_invalid_property_name_declaration_is_discarded") {
                DiagnosticCoverage.LINT_DIAGNOSTIC.raw
            } else {
                DiagnosticCoverage.PARSER_DIAGNOSTIC.raw
            }
            assertTrue(
                "Expected CSS rule $expectedRule ($expectedCoverage) for <$css>, got ${issues.map { "${it.ruleId}:${it.coverageTag}" }}",
                issues.any { it.ruleId == expectedRule && it.coverageTag == expectedCoverage }
            )
        }

        // Valid modern CSS with custom properties, vendor prefixes, var()/calc(), comments, and strings
        val validCss = """
            /* { unmatched inside comment: colr: bad; */
            @property --accent {
              syntax: "<color>";
              inherits: false;
              initial-value: #3366ff;
            }
            @media (max-width: 720px) {
              .card {
                --my-custom-prop: anything;
                -webkit-appearance: none;
                -moz-appearance: none;
                display: var(--layout-mode, flex);
                opacity: calc(1 - 0.2);
                z-index: -1;
                font-weight: 600;
                position: inherit;
                content: "} color: red\nbackground: blue;";
              }
            }
        """.trimIndent()
        val validIssues = DiagnosticEngine.analyze("ok.css", "ok.css", validCss, CodeLanguage.CSS)
        assertTrue(
            "Unexpected CSS diagnostics on valid CSS: $validIssues",
            validIssues.none { it.severity == IssueSeverity.ERROR || it.severity == IssueSeverity.WARNING }
        )
    }

    @Test
    fun jsStaticLexerAndAll8RuntimeErrorParsersWorkAccurately() {
        // Static duplicate let/const in same block vs valid child scope shadowing
        val dupJs = "const total = 1;\nconst total = 2;\n"
        val dupIssues = DiagnosticEngine.analyze("a.js", "a.js", dupJs, CodeLanguage.JAVASCRIPT)
        assertTrue(dupIssues.any { it.ruleId == "js_duplicate_block_declaration" && it.line == 2 })

        val shadowJs = """
            const total = 1;
            // const total = 2;
            const s = "const total = 3; }";
            const re = /[/}\\)]+/g;
            const t = `value=${'$'}{total + 1}`;
            {
              const total = 4;
            }
        """.trimIndent()
        val shadowIssues = DiagnosticEngine.analyze("ok.js", "ok.js", shadowJs, CodeLanguage.JAVASCRIPT)
        assertTrue("Unexpected JS static issues: $shadowIssues", shadowIssues.none { it.severity == IssueSeverity.ERROR })

        // Unterminated template literal
        val badTpl = DiagnosticEngine.analyze("bad.js", "bad.js", "const x = `hello;", CodeLanguage.JAVASCRIPT)
        assertTrue(badTpl.any { it.ruleId == "syntax_unterminated_string" })

        // All 8 JS runtime error classes mapped from realistic V8 stack traces (+2 wrapper line offset adjusted!)
        val runtimeCases = listOf(
            "Error" to "javascript_javascript_error",
            "AggregateError" to "javascript_javascript_aggregateerror",
            "EvalError" to "javascript_javascript_evalerror",
            "RangeError" to "javascript_javascript_rangeerror",
            "ReferenceError" to "javascript_javascript_referenceerror",
            "SyntaxError" to "javascript_javascript_syntaxerror",
            "TypeError" to "javascript_javascript_typeerror",
            "URIError" to "javascript_javascript_urierror"
        )
        for ((errClass, expectedRule) in runtimeCases) {
            val stderr = "$errClass: boom detail\n    at eval (eval at <anonymous> (<anonymous>:6:12))"
            val parsed = JavaScriptRuntimeDiagnosticParser.parseRuntimeStderr("run.js", "run.js", stderr, wrapperLineOffset = 2)
            assertEquals(1, parsed.size)
            val issue = parsed.first()
            assertEquals(expectedRule, issue.ruleId)
            assertEquals(DiagnosticCoverage.RUNTIME_DIAGNOSTIC.raw, issue.coverageTag)
            assertEquals(4, issue.line) // 6 - 2 wrapper offset
            assertEquals(12, issue.column)
            assertEquals(
                if (errClass == "SyntaxError") DiagnosticStage.SYNTAX_ERROR else DiagnosticStage.RUNTIME_ERROR,
                issue.stage
            )
        }
    }

    @Test
    fun quickFixAppliesDeterministicallyAndRejectsStaleContentAndCachesUnchangedFiles() {
        // 1. JSON trailing comma Quick Fix
        val brokenJson = "{\n  \"a\": 1,\n}"
        val jsonIssue = DiagnosticEngine.analyze("c.json", "c.json", brokenJson, CodeLanguage.JSON).first()
        assertNotNull(jsonIssue.quickFix)
        val applied = QuickFixApplier.apply(brokenJson, jsonIssue.quickFix!!)
        assertTrue(applied is QuickFixApplier.ApplyResult.Applied)
        val fixedJson = (applied as QuickFixApplier.ApplyResult.Applied).newContent
        assertTrue(
            DiagnosticEngine.analyze("c.json", "c.json", fixedJson, CodeLanguage.JSON)
                .none { it.severity == IssueSeverity.ERROR }
        )

        // 2. Concurrent edit stale hash MUST be rejected safely
        val rejected = QuickFixApplier.apply(brokenJson + "\n// edited", jsonIssue.quickFix)
        assertTrue(rejected is QuickFixApplier.ApplyResult.RejectedStaleContent)

        // 3. HTML </div/> Quick Fix
        val brokenHtml = "</div/>"
        val htmlIssue = DiagnosticEngine.analyze("h.html", "h.html", brokenHtml, CodeLanguage.HTML).first()
        val htmlApplied = QuickFixApplier.apply(brokenHtml, htmlIssue.quickFix!!) as QuickFixApplier.ApplyResult.Applied
        assertEquals("</div>", htmlApplied.newContent)

        // 4. CSS missing semicolon Quick Fix
        val brokenCss = ".x {\n  color: red\n  background: blue;\n}"
        val cssIssue = DiagnosticEngine.analyze("s.css", "s.css", brokenCss, CodeLanguage.CSS)
            .first { it.ruleId == "css_css_missing_semicolon_between_declarations_causing_the_combin_f05e2e" }
        val cssApplied = QuickFixApplier.apply(brokenCss, cssIssue.quickFix!!) as QuickFixApplier.ApplyResult.Applied
        assertTrue(cssApplied.newContent.contains("color: red;"))

        // 5. Python leading TAB PEP 8 stylistic Quick Fix respecting tabSize=2
        val tabPy = "def f():\n\treturn 1\n"
        val pyIssues = DiagnosticEngine.analyze("p.py", "p.py", tabPy, CodeLanguage.PYTHON, tabSize = 2)
        assertTrue(pyIssues.none { it.ruleId == "python_tab_indentation" })
        val pyIssue = pyIssues.first { it.ruleId == "python_pep8_tab_indentation" }
        val pyApplied = QuickFixApplier.apply(tabPy, pyIssue.quickFix!!) as QuickFixApplier.ApplyResult.Applied
        assertEquals("def f():\n  return 1\n", pyApplied.newContent)

        // 6. Content-hash cache hit verification
        StaticCodeAnalyzer.clearCache()
        StaticCodeAnalyzer.analyze("cache.json", "cache.json", "{\"ok\":true}", CodeLanguage.JSON)
        assertEquals(1L, StaticCodeAnalyzer.cacheStats().misses)
        assertEquals(0L, StaticCodeAnalyzer.cacheStats().hits)
        StaticCodeAnalyzer.analyze("cache.json", "cache.json", "{\"ok\":true}", CodeLanguage.JSON)
        assertEquals(1L, StaticCodeAnalyzer.cacheStats().hits)
        StaticCodeAnalyzer.analyze("cache.json", "cache.json", "{\"ok\":false}", CodeLanguage.JSON)
        assertEquals(2L, StaticCodeAnalyzer.cacheStats().misses)
    }

    @Test
    fun problemsScreenDisplays6PartGuideAndQuickFixPreviewBeforeApplying() {
        val rawJson = "{\"a\": 1,}"
        val issue = DiagnosticEngine.analyze("config.json", "config.json", rawJson, CodeLanguage.JSON).first()
        var appliedIssue: DiagnosticIssue? = null

        composeTestRule.setContent {
            QodexTheme(appLanguage = AppLanguage.RO) {
                ProblemsAndDebuggerScreen(
                    diagnostics = listOf(issue),
                    openTabs = emptyList(),
                    debuggerState = DebuggerState(),
                    appLanguage = AppLanguage.RO,
                    onBack = {},
                    onJumpToIssue = { _, _ -> },
                    onApplyQuickFix = { appliedIssue = it },
                    onPrepareDebug = {},
                    onDebugAction = {}
                )
            }
        }

        // Card badges and separated originalMessage
        composeTestRule.onNodeWithText("JSON").assertIsDisplayed()
        composeTestRule.onNodeWithText("Eroare de parsare").assertIsDisplayed()
        composeTestRule.onNodeWithText("config.json:1:8").assertIsDisplayed()

        // Full-width conversational QODEX Guide view with discrete offline source attribution
        composeTestRule.onNodeWithTag("explain_issue_button_json_trailing_comma_object").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("offline_guide_source_label").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sursă: biblioteca offline QODEX Guide").assertIsDisplayed()
        composeTestRule.onNodeWithText("Ce înseamnă problema?").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("De ce apare?").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Exemplu incorect").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Exemplu corect").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Cum o rezolvi?").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Verificare").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Statut: Diagnostic din parser real offline").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("offline_guide_close_button").performClick()
        composeTestRule.waitForIdle()

        // Quick Fix preview dialog before confirm
        composeTestRule.onNodeWithTag("quick_fix_button_json_trailing_comma_object").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Înainte").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("După reparare").performScrollTo().assertIsDisplayed()
        assertEquals(null, appliedIssue)
        composeTestRule.onNodeWithTag("quick_fix_confirm_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(issue.ruleId, appliedIssue?.ruleId)
    }
}
