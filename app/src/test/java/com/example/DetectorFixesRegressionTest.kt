package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.qodex.engine.DiagnosticCoverage
import com.example.qodex.engine.DiagnosticLibrary
import com.example.qodex.engine.diagnostics.CssPropertyCatalog
import com.example.qodex.engine.diagnostics.DiagnosticEngine
import com.example.qodex.engine.diagnostics.HtmlEntityCatalog
import com.example.qodex.engine.diagnostics.PythonStaticDetector
import com.example.qodex.engine.diagnostics.QuickFixApplier
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.DiagnosticStage
import com.example.qodex.model.IssueSeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DetectorFixesRegressionTest {

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        DiagnosticLibrary.ensureLoaded(context)
        HtmlEntityCatalog.ensureLoaded(context)
        CssPropertyCatalog.ensureLoaded(context)
        DiagnosticEngine.clearCache()
    }

    // =========================================================================
    // 1. PYTHON — Real TabError vs PEP 8 Stylistic TAB Warning
    // =========================================================================

    @Test
    fun pythonSpacesOnlyProducesZeroTabDiagnostics() {
        val code = """
            def greet(name):
                if name:
                    return f"Hello {name}"
                return "Hello"
        """.trimIndent()
        val issues = DiagnosticEngine.analyze("spaces.py", "spaces.py", code, CodeLanguage.PYTHON)
        assertTrue(issues.none { it.ruleId == PythonStaticDetector.RULE_TAB_ERROR })
        assertTrue(issues.none { it.ruleId == PythonStaticDetector.RULE_PEP8_TAB_STYLE })
    }

    @Test
    fun pythonConsistentTabOnlyDoesNotEmitTabErrorOnlyPep8Warning() {
        val code = "def greet(name):\n\tif name:\n\t\treturn name\n\treturn 'hi'\n"
        val issues = DiagnosticEngine.analyze("tabs.py", "tabs.py", code, CodeLanguage.PYTHON, tabSize = 4)

        val tabErrors = issues.filter { it.ruleId == PythonStaticDetector.RULE_TAB_ERROR }
        val pep8Warnings = issues.filter { it.ruleId == PythonStaticDetector.RULE_PEP8_TAB_STYLE }

        assertEquals("Consistent TAB-only code must NOT emit Python.TabError", 0, tabErrors.size)
        assertEquals(3, pep8Warnings.size)
        pep8Warnings.forEach { w ->
            assertEquals("QODEX.python.pep8-tab-indentation", w.originalMessage)
            assertEquals(IssueSeverity.WARNING, w.severity)
            assertEquals(DiagnosticStage.STATIC_WARNING, w.stage)
            assertEquals(DiagnosticCoverage.LINT_DIAGNOSTIC.raw, w.coverageTag)
            assertNotNull("PEP 8 warning must offer a tab-stop-aware Quick Fix", w.quickFix)
        }
    }

    @Test
    fun pythonMixedButConsistentIndentationDoesNotEmitTabError() {
        // Case A: top-level function uses spaces, separate top-level function uses tabs (valid in Python 3)
        val separateBlocks = "def a():\n    return 1\n\ndef b():\n\treturn 2\n"
        val issuesA = DiagnosticEngine.analyze("mix_ok_a.py", "mix_ok_a.py", separateBlocks, CodeLanguage.PYTHON)
        assertTrue("Separate space/tab blocks must NOT emit TabError: $issuesA", issuesA.none { it.ruleId == PythonStaticDetector.RULE_TAB_ERROR })
        assertEquals(1, issuesA.count { it.ruleId == PythonStaticDetector.RULE_PEP8_TAB_STYLE })

        // Case B: nested block adds 1 tab after 4 spaces -> col goes 4->8 AND alt goes 4->5 (valid & unambiguous in CPython)
        val nestedOk = "def f():\n    if True:\n    \treturn 1\n"
        val issuesB = DiagnosticEngine.analyze("mix_ok_b.py", "mix_ok_b.py", nestedOk, CodeLanguage.PYTHON)
        assertTrue("Unambiguous nested mixed indentation must NOT emit TabError: $issuesB", issuesB.none { it.ruleId == PythonStaticDetector.RULE_TAB_ERROR })
        assertEquals(1, issuesB.count { it.ruleId == PythonStaticDetector.RULE_PEP8_TAB_STYLE })
    }

    @Test
    fun pythonMixedAmbiguousIndentationEmitsRealTabErrorWithoutQuickFix() {
        // Case 1: equal visual col at TAB_SIZE=8 (8 spaces vs 1 tab), different altCol (8 vs 1)
        val sameColConflict = "def f():\n    if True:\n        a = 1\n\tb = 2\n"
        val issues1 = DiagnosticEngine.analyze("bad1.py", "bad1.py", sameColConflict, CodeLanguage.PYTHON)
        val err1 = issues1.firstOrNull { it.ruleId == PythonStaticDetector.RULE_TAB_ERROR }
        assertNotNull("Expected Python.TabError on line 4: $issues1", err1)
        assertEquals("Python.TabError", err1!!.originalMessage)
        assertEquals(IssueSeverity.ERROR, err1.severity)
        assertEquals(DiagnosticStage.SYNTAX_ERROR, err1.stage)
        assertEquals(4, err1.line)
        assertNull("Ambiguous TabError must NOT offer auto Quick Fix", err1.quickFix)

        // Case 2: push conflict (4 spaces -> 1 tab: col 4<8, alt 4>=1)
        val pushConflict = "def f():\n    a = 1\n\tb = 2\n"
        val issues2 = DiagnosticEngine.analyze("bad2.py", "bad2.py", pushConflict, CodeLanguage.PYTHON)
        val err2 = issues2.firstOrNull { it.ruleId == PythonStaticDetector.RULE_TAB_ERROR }
        assertNotNull("Expected Python.TabError on line 3: $issues2", err2)
        assertEquals(3, err2!!.line)
        assertEquals(IssueSeverity.ERROR, err2.severity)
        assertNull(err2.quickFix)

        // Case 3: dedent conflict (1 tab -> 2 tabs -> 4 spaces + 1 tab)
        val dedentConflict = "if True:\n\tif True:\n\t\ta = 1\n    \tb = 2\n"
        val issues3 = DiagnosticEngine.analyze("bad3.py", "bad3.py", dedentConflict, CodeLanguage.PYTHON)
        val err3 = issues3.firstOrNull { it.ruleId == PythonStaticDetector.RULE_TAB_ERROR }
        assertNotNull("Expected Python.TabError on line 4: $issues3", err3)
        assertEquals(4, err3!!.line)
        assertNull(err3.quickFix)
    }

    @Test
    fun pythonIgnoresTabsInCommentsDocstringsMultilineStringsContinuationsAndInline() {
        val code = """
            def demo():
                # 	tab in comment line
            	# 	leading tab before comment line
                doc = '''
            	tab inside docstring
            		double tab inside docstring
                '''
                multi = (
            	"tab inside implicit parens continuation"
                )
                total = 1 + \
            	2
                inline = "a\tb"	# inline tab
                return doc, multi, total, inline
        """.trimIndent()
        val issues = DiagnosticEngine.analyze("clean_tabs.py", "clean_tabs.py", code, CodeLanguage.PYTHON)
        assertTrue("No TabError or PEP 8 warning expected for ignored contexts: $issues", issues.isEmpty())
    }

    @Test
    fun pythonTabStopAwareQuickFixPreservesColumnAlignment() {
        assertEquals("    ", PythonStaticDetector.expandLeadingTabsToTabStops("\t", tabSize = 4))
        assertEquals("        ", PythonStaticDetector.expandLeadingTabsToTabStops("\t\t", tabSize = 4))
        // 2 spaces + tab with tabSize=4 reaches column 4 (2 extra spaces, NOT 4!)
        assertEquals("    ", PythonStaticDetector.expandLeadingTabsToTabStops("  \t", tabSize = 4))
        // 4 spaces + tab with tabSize=4 reaches column 8
        assertEquals("        ", PythonStaticDetector.expandLeadingTabsToTabStops("    \t", tabSize = 4))
        // 3 spaces + tab with tabSize=4 reaches column 4 (1 extra space)
        assertEquals("    ", PythonStaticDetector.expandLeadingTabsToTabStops("   \t", tabSize = 4))

        val src = "def f():\n\treturn 1\n"
        val issue = DiagnosticEngine.analyze("qf.py", "qf.py", src, CodeLanguage.PYTHON, tabSize = 4)
            .first { it.ruleId == PythonStaticDetector.RULE_PEP8_TAB_STYLE }
        val applied = QuickFixApplier.apply(src, issue.quickFix!!) as QuickFixApplier.ApplyResult.Applied
        assertEquals("def f():\n    return 1\n", applied.newContent)

        val stale = QuickFixApplier.apply(src + "# modified", issue.quickFix!!)
        assertTrue(stale is QuickFixApplier.ApplyResult.RejectedStaleContent)
    }

    // =========================================================================
    // 2. HTML — Complete WHATWG HTML5 Named Character References (2,231 entries)
    // =========================================================================

    @Test
    fun htmlEntityCatalogLoadsAll2231WhatwgEntriesAndProducesZeroFalsePositives() {
        val catalog = HtmlEntityCatalog.get()
        assertEquals(2231, catalog.allEntities.size)
        assertEquals(2125, catalog.semicolonEntities.size)
        assertEquals(106, catalog.legacyEntities.size)
        assertTrue("CounterClockwiseContourIntegral;" in catalog.semicolonEntities)
        assertTrue("NotEqualTilde;" in catalog.semicolonEntities)

        // Validate EVERY SINGLE semicolon-terminated entry (all 2,125)
        val semiChunk = StringBuilder("<!DOCTYPE html><html><body><p>")
        for (entity in catalog.semicolonEntities) {
            semiChunk.append('&').append(entity).append(' ')
        }
        semiChunk.append("</p></body></html>")
        val semiIssues = DiagnosticEngine.analyze("all_semi.html", "all_semi.html", semiChunk.toString(), CodeLanguage.HTML)
        assertTrue(
            "Expected ZERO errors across all 2,125 semicolon HTML5 entities, got: ${semiIssues.take(10)}",
            semiIssues.none { it.ruleId == "html_html_unknown_named_character_reference" }
        )

        // Validate EVERY SINGLE legacy semicolon-less entry (all 106):
        // recognized (zero unknown-named-character-reference), and each reports missing-semicolon-after-character-reference.
        val legacyChunk = StringBuilder("<!DOCTYPE html><html><body><p>")
        for (entity in catalog.legacyEntities) {
            legacyChunk.append('&').append(entity).append(' ')
        }
        legacyChunk.append("</p></body></html>")
        val legacyIssues = DiagnosticEngine.analyze("all_legacy.html", "all_legacy.html", legacyChunk.toString(), CodeLanguage.HTML)
        assertTrue(
            "Expected ZERO unknown-named-character-reference across all 106 legacy HTML5 entities, got: ${legacyIssues.filter { it.ruleId == "html_html_unknown_named_character_reference" }.take(10)}",
            legacyIssues.none { it.ruleId == "html_html_unknown_named_character_reference" }
        )
        assertEquals(
            "Expected missing-semicolon-after-character-reference for all 106 legacy HTML5 entities",
            106,
            legacyIssues.count { it.ruleId == "html_html_missing_semicolon_after_character_reference" }
        )
    }

    @Test
    fun htmlEntitiesRespectCaseSensitivityLegacyAttributesNumericAndProse() {
        val validHtml = """
            <!DOCTYPE html>
            <html>
              <head><title>R&D &amp; AT&T &CounterClockwiseContourIntegral;</title></head>
              <body>
                <p>&amp; &copy; &Aacute; &aacute; &CounterClockwiseContourIntegral; &NotEqualTilde;</p>
                <p>Numeric: &#169; &#xA9;</p>
                <a href="https://example.com/search?a=1&b=2&copy=2&reg=3&notit=4">Link</a>
                <!-- &FakeCommentEntity; -->
                <script>const x = "&FakeScriptEntity;";</script>
                <style>.a::before { content: "&FakeStyleEntity;"; }</style>
                <textarea>&FakeTextareaEntity;</textarea>
              </body>
            </html>
        """.trimIndent()
        val validIssues = DiagnosticEngine.analyze("valid_ent.html", "valid_ent.html", validHtml, CodeLanguage.HTML)
        assertTrue("Unexpected diagnostics on valid HTML entities: $validIssues", validIssues.isEmpty())

        // Legacy semicolon-less named & numeric references MUST report missing-semicolon (not unknown-named).
        // Includes &reg_id=3 because '_' is neither '=' nor ASCII alphanumeric under WHATWG §13.2.5.73.
        val missingSemiHtml = """
            <!DOCTYPE html>
            <html>
              <body>
                <a href="https://example.com/search?a=1&reg_id=3&amp;ok=1">x</a>
                <p>Legacy: &copy &amp &lt &gt &quot &reg</p>
                <p>Numeric: &#169 &#xA9</p>
              </body>
            </html>
        """.trimIndent()
        val missingSemiIssues = DiagnosticEngine.analyze("missing_semi.html", "missing_semi.html", missingSemiHtml, CodeLanguage.HTML)
        assertTrue(missingSemiIssues.none { it.ruleId == "html_html_unknown_named_character_reference" })
        assertEquals(9, missingSemiIssues.count { it.ruleId == "html_html_missing_semicolon_after_character_reference" })

        // Case-sensitivity & nonexistent entities in text and attributes
        val badCases = listOf(
            "<p>&AACUTE;</p>",
            "<p>&nonexistententity;</p>",
            "<p>&CounterClockwiseFake;</p>",
            "<a title=\"&bogusentity;\">x</a>"
        )
        for (html in badCases) {
            val issues = DiagnosticEngine.analyze("bad_ent.html", "bad_ent.html", html, CodeLanguage.HTML)
            assertTrue(
                "Expected html_html_unknown_named_character_reference for <$html>, got ${issues.map { it.ruleId }}",
                issues.any { it.ruleId == "html_html_unknown_named_character_reference" && it.severity == IssueSeverity.ERROR }
            )
        }
    }

    // =========================================================================
    // 3. CSS — Complete mdn/data Catalog (675 properties) + text-wrap + lint_diagnostic
    // =========================================================================

    @Test
    fun cssPropertyCatalogLoadsMdnDataAndAcceptsModernPropertiesAndTextWrap() {
        val catalog = CssPropertyCatalog.get()
        assertEquals(938, catalog.propertyStatuses.size)
        assertEquals(36, catalog.descriptorsByAtRule.values.sumOf { it.size })
        assertTrue(CssPropertyCatalog.isKnownProperty("text-wrap"))

        val modernCss = """
            /* { not-a-real-prop: 1; display: nope; } */
            @font-face {
              font-family: "QodexMono";
              src: url("mono.woff2") format("woff2");
              font-display: swap;
              unicode-range: U+0000-00FF;
              size-adjust: 100%;
            }
            @property --accent {
              syntax: "<color>";
              inherits: false;
              initial-value: #3b82f6;
            }
            .heading {
              text-wrap: balance;
              text-wrap: pretty;
              text-wrap: wrap;
              text-wrap: nowrap;
              text-wrap: auto;
              text-wrap: stable;
              text-wrap: wrap balance;
              text-wrap-mode: wrap;
              text-wrap-style: pretty;
              text-box-trim: trim-both;
              text-box-edge: cap alphabetic;
              interpolate-size: allow-keywords;
              field-sizing: content;
              anchor-name: --hero;
              position-anchor: --hero;
              position-area: top center;
              view-transition-name: card-header;
              view-transition-class: card;
              timeline-scope: --scroll;
              animation-timeline: scroll();
              animation-range: entry 0% cover 40%;
              scroll-timeline: --sc block;
              view-timeline: --vt inline;
              scrollbar-gutter: stable;
              overscroll-behavior-inline: contain;
              content-visibility: auto;
              contain-intrinsic-size: auto 400px;
              --custom-var: "fake-prop: 1;";
              -webkit-appearance: none;
              -moz-appearance: none;
              -ms-overflow-style: none;
              -webkit-line-clamp: 2;
              color: var(--accent, #fff);
              width: clamp(200px, calc(100% - 2rem), min(900px, max(400px, 80vw)));
              padding-top: env(safe-area-inset-top);
              content: attr(data-label);
            }
        """.trimIndent()
        val issues = DiagnosticEngine.analyze("modern.css", "modern.css", modernCss, CodeLanguage.CSS)
        assertTrue("Unexpected CSS diagnostics on valid modern CSS: $issues", issues.isEmpty())
    }

    @Test
    fun cssSeparatesUnknownPropertyLintWarningFromParseErrors() {
        val unknownPropCss = ".card { totally-fake-prop: 123px; }"
        val unknownIssues = DiagnosticEngine.analyze("warn.css", "warn.css", unknownPropCss, CodeLanguage.CSS)
        assertEquals(1, unknownIssues.size)
        val w = unknownIssues.first()
        assertEquals("css_css_unknown_or_invalid_property_name_declaration_is_discarded", w.ruleId)
        assertEquals(DiagnosticCoverage.LINT_DIAGNOSTIC.raw, w.coverageTag)
        assertEquals(DiagnosticStage.STATIC_WARNING, w.stage)
        assertEquals(IssueSeverity.WARNING, w.severity)

        // At-rule descriptor (`src`) mistakenly used outside @font-face MUST warn as lint_diagnostic
        val misplacedDesc = ".card { src: url('x.woff2'); }"
        val descIssues = DiagnosticEngine.analyze("src.css", "src.css", misplacedDesc, CodeLanguage.CSS)
        assertEquals(1, descIssues.size)
        assertEquals(DiagnosticCoverage.LINT_DIAGNOSTIC.raw, descIssues.first().coverageTag)

        // Invalid text-wrap value is a real PARSE_ERROR / ERROR / parser_diagnostic
        val badTextWrap = ".h { text-wrap: diagonal; }"
        val twIssues = DiagnosticEngine.analyze("tw.css", "tw.css", badTextWrap, CodeLanguage.CSS)
        assertEquals(1, twIssues.size)
        val err = twIssues.first()
        assertEquals("css_css_property_value_does_not_match_the_property_s_required_val_149a29", err.ruleId)
        assertEquals(DiagnosticCoverage.PARSER_DIAGNOSTIC.raw, err.coverageTag)
        assertEquals(DiagnosticStage.PARSE_ERROR, err.stage)
        assertEquals(IssueSeverity.ERROR, err.severity)
    }

    // =========================================================================
    // 4. Combined Multi-Language Regression Test
    // =========================================================================

    @Test
    fun combinedMultiLanguageAnalysisCacheGuideAndQuickFixRemainConsistent() {
        val html = "<!DOCTYPE html>\n<html><body><p>&CounterClockwiseContourIntegral; &bogusRef;</p></body></html>"
        val css = ".title {\n  text-wrap: balance;\n  unknown-foo: 1;\n  color: red\n  background: blue;\n}"
        val py = "def ok():\n\treturn 1\n\ndef bad():\n    a = 1\n\tb = 2\n"

        val hIssues = DiagnosticEngine.analyze("index.html", "index.html", html, CodeLanguage.HTML)
        val cIssues = DiagnosticEngine.analyze("style.css", "style.css", css, CodeLanguage.CSS)
        val pIssues = DiagnosticEngine.analyze("main.py", "main.py", py, CodeLanguage.PYTHON, tabSize = 4)

        // HTML: exact line/col for &bogusRef;, zero error for &CounterClockwiseContourIntegral;
        assertEquals(1, hIssues.size)
        assertEquals(2, hIssues.first().line)
        assertEquals("html_html_unknown_named_character_reference", hIssues.first().ruleId)
        assertNotNull(DiagnosticLibrary.findByRuleId(hIssues.first().guideId))

        // CSS: 1 lint warning (unknown-foo) + 1 parse error (missing semicolon)
        assertEquals(1, cIssues.count { it.coverageTag == DiagnosticCoverage.LINT_DIAGNOSTIC.raw })
        assertEquals(1, cIssues.count { it.coverageTag == DiagnosticCoverage.PARSER_DIAGNOSTIC.raw })
        val cssFixIssue = cIssues.first { it.quickFix != null }
        val cssFixed = QuickFixApplier.apply(css, cssFixIssue.quickFix!!) as QuickFixApplier.ApplyResult.Applied
        assertTrue(cssFixed.newContent.contains("color: red;"))
        cIssues.forEach { assertNotNull("Missing guide for ${it.guideId}", DiagnosticLibrary.findByRuleId(it.guideId)) }

        // Python: line 2 is PEP 8 warning (with Quick Fix), line 6 is real TabError (no Quick Fix)
        val pyPep8 = pIssues.first { it.ruleId == PythonStaticDetector.RULE_PEP8_TAB_STYLE }
        val pyErr = pIssues.first { it.ruleId == PythonStaticDetector.RULE_TAB_ERROR }
        assertEquals(2, pyPep8.line)
        assertNotNull(pyPep8.quickFix)
        assertEquals(6, pyErr.line)
        assertNull(pyErr.quickFix)
        assertNotNull(DiagnosticLibrary.findByRuleId(pyPep8.guideId))
        assertNotNull(DiagnosticLibrary.findByRuleId(pyErr.guideId))
    }
}
