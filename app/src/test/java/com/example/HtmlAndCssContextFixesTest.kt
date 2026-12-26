package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.qodex.engine.DiagnosticCoverage
import com.example.qodex.engine.DiagnosticLibrary
import com.example.qodex.engine.diagnostics.CssPropertyCatalog
import com.example.qodex.engine.diagnostics.CssPropertyStatus
import com.example.qodex.engine.diagnostics.DiagnosticEngine
import com.example.qodex.engine.diagnostics.HtmlDiagnosticDetector
import com.example.qodex.engine.diagnostics.HtmlDiagnosticDetector.CharReferenceKind
import com.example.qodex.engine.diagnostics.HtmlEntityCatalog
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.DiagnosticStage
import com.example.qodex.model.IssueSeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HtmlAndCssContextFixesTest {

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        DiagnosticLibrary.ensureLoaded(context)
        HtmlEntityCatalog.ensureLoaded(context)
        CssPropertyCatalog.ensureLoaded(context)
        DiagnosticEngine.clearCache()
    }

    // =========================================================================
    // 1. HTML — WHATWG Character Reference Context & Missing Semicolon
    // =========================================================================

    @Test
    fun htmlTokenizerDistinguishesAttributeContextFromTextForLegacyAndSemicolonRefs() {
        // href="?a=1&copy=2" (attribute, next char '='): MUST stay literal, no missing-semicolon error
        val urlAttr = "href=\"?a=1&copy=2\""
        val urlRes = HtmlDiagnosticDetector.resolveCharReference(urlAttr, urlAttr.indexOf('&'), inAttribute = true)
        assertEquals(CharReferenceKind.LITERAL_ATTRIBUTE_LEGACY_BLOCKED, urlRes.kind)
        assertEquals("copy", urlRes.matchedName)
        assertFalse(urlRes.missingSemicolon)
        assertEquals(urlAttr.indexOf('&') + 1, urlRes.nextOffset)

        // title="&notit;" (attribute, longest legacy prefix "not" followed by 'i' alnum): MUST stay literal
        val notitAttr = "title=\"&notit;\""
        val notitAttrRes = HtmlDiagnosticDetector.resolveCharReference(notitAttr, notitAttr.indexOf('&'), inAttribute = true)
        assertEquals(CharReferenceKind.LITERAL_ATTRIBUTE_LEGACY_BLOCKED, notitAttrRes.kind)
        assertEquals("not", notitAttrRes.matchedName)
        assertFalse(notitAttrRes.missingSemicolon)
        assertEquals(notitAttr.indexOf('&') + 1, notitAttrRes.nextOffset)

        // "&notit;" in TEXT context: legacy prefix "not" IS recognized with missingSemicolon=true, stops right before 'i'
        val notitText = "<p>&notit;</p>"
        val notitTextAmp = notitText.indexOf('&')
        val notitTextRes = HtmlDiagnosticDetector.resolveCharReference(notitText, notitTextAmp, inAttribute = false)
        assertEquals(CharReferenceKind.VALID_LEGACY, notitTextRes.kind)
        assertEquals("not", notitTextRes.matchedName)
        assertTrue(notitTextRes.missingSemicolon)
        assertEquals('i', notitText[notitTextRes.nextOffset])

        // "&notin;" is a full valid semicolon-terminated entity (longest match beats "not")
        val notinText = "<p>&notin;</p>"
        val notinRes = HtmlDiagnosticDetector.resolveCharReference(notinText, notinText.indexOf('&'), inAttribute = false)
        assertEquals(CharReferenceKind.VALID_SEMICOLON, notinRes.kind)
        assertEquals("notin", notinRes.matchedName)
        assertFalse(notinRes.missingSemicolon)
        assertEquals(notinText.indexOf(';') + 1, notinRes.nextOffset)

        // title="&copy;" — valid semicolon-terminated reference inside attribute
        val copyAttr = "title=\"&copy;\""
        val copyAttrRes = HtmlDiagnosticDetector.resolveCharReference(copyAttr, copyAttr.indexOf('&'), inAttribute = true)
        assertEquals(CharReferenceKind.VALID_SEMICOLON, copyAttrRes.kind)
        assertEquals("copy", copyAttrRes.matchedName)
        assertFalse(copyAttrRes.missingSemicolon)
        assertEquals(copyAttr.indexOf(';') + 1, copyAttrRes.nextOffset)

        // title="&copy" — legacy ref at end of attribute value: recognized, MUST report missing semicolon
        val copyAttrNoSemi = "title=\"&copy\""
        val copyAttrNoSemiRes = HtmlDiagnosticDetector.resolveCharReference(copyAttrNoSemi, copyAttrNoSemi.indexOf('&'), inAttribute = true)
        assertEquals(CharReferenceKind.VALID_LEGACY, copyAttrNoSemiRes.kind)
        assertEquals("copy", copyAttrNoSemiRes.matchedName)
        assertTrue(copyAttrNoSemiRes.missingSemicolon)
        assertEquals('"', copyAttrNoSemi[copyAttrNoSemiRes.nextOffset])

        // title="&CounterClockwiseContourIntegral;" — valid full-catalog entity in attribute
        val ccAttr = "title=\"&CounterClockwiseContourIntegral;\""
        val ccAttrRes = HtmlDiagnosticDetector.resolveCharReference(ccAttr, ccAttr.indexOf('&'), inAttribute = true)
        assertEquals(CharReferenceKind.VALID_SEMICOLON, ccAttrRes.kind)
        assertEquals("CounterClockwiseContourIntegral", ccAttrRes.matchedName)
        assertFalse(ccAttrRes.missingSemicolon)
        assertEquals(ccAttr.indexOf(';') + 1, ccAttrRes.nextOffset)

        // &copy in text — valid legacy semicolon-less reference with missingSemicolon=true
        val copyText = "<p>&copy 2026</p>"
        val copyTextRes = HtmlDiagnosticDetector.resolveCharReference(copyText, copyText.indexOf('&'), inAttribute = false)
        assertEquals(CharReferenceKind.VALID_LEGACY, copyTextRes.kind)
        assertEquals("copy", copyTextRes.matchedName)
        assertTrue(copyTextRes.missingSemicolon)
        assertEquals(' ', copyText[copyTextRes.nextOffset])

        // &DefinitelyUnknownEntity; — must be identified as unknown named reference
        val unk = "<p>&DefinitelyUnknownEntity;</p>"
        val unkRes = HtmlDiagnosticDetector.resolveCharReference(unk, unk.indexOf('&'), inAttribute = false)
        assertEquals(CharReferenceKind.UNKNOWN_NAMED_SEMICOLON, unkRes.kind)
        assertEquals("DefinitelyUnknownEntity", unkRes.matchedName)
        assertFalse(unkRes.missingSemicolon)
        assertEquals(unk.indexOf(';') + 1, unkRes.nextOffset)

        // R&D — literal ampersand, no missing semicolon error
        val prose = "R&D"
        val proseRes = HtmlDiagnosticDetector.resolveCharReference(prose, 1, inAttribute = false)
        assertEquals(CharReferenceKind.LITERAL_AMPERSAND, proseRes.kind)
        assertFalse(proseRes.missingSemicolon)
        assertEquals(2, proseRes.nextOffset)
    }

    @Test
    fun htmlNumericReferencesCoverAllWhatwgSpecialCasesAndWindows1252Mapping() {
        // Valid decimal & hex WITH semicolon
        val decOk = HtmlDiagnosticDetector.resolveCharReference("&#169;", 0, inAttribute = false)
        assertEquals(CharReferenceKind.VALID_NUMERIC, decOk.kind)
        assertEquals(169L, decOk.decodedCodePoint)
        assertFalse(decOk.missingSemicolon)
        assertEquals(6, decOk.nextOffset)

        val hexOk = HtmlDiagnosticDetector.resolveCharReference("&#xA9;", 0, inAttribute = true)
        assertEquals(CharReferenceKind.VALID_NUMERIC, hexOk.kind)
        assertEquals(0xA9L, hexOk.decodedCodePoint)
        assertFalse(hexOk.missingSemicolon)
        assertEquals(6, hexOk.nextOffset)

        // Valid decimal & hex WITHOUT semicolon -> VALID_NUMERIC + missingSemicolon=true
        val decNoSemi = HtmlDiagnosticDetector.resolveCharReference("&#169", 0, inAttribute = false)
        assertEquals(CharReferenceKind.VALID_NUMERIC, decNoSemi.kind)
        assertEquals(169L, decNoSemi.decodedCodePoint)
        assertTrue(decNoSemi.missingSemicolon)
        assertEquals(5, decNoSemi.nextOffset)

        val hexNoSemi = HtmlDiagnosticDetector.resolveCharReference("&#xA9", 0, inAttribute = true)
        assertEquals(CharReferenceKind.VALID_NUMERIC, hexNoSemi.kind)
        assertEquals(0xA9L, hexNoSemi.decodedCodePoint)
        assertTrue(hexNoSemi.missingSemicolon)
        assertEquals(5, hexNoSemi.nextOffset)

        // Absence of digits: &#; and &#x; (NO missing-semicolon emitted since no digits consumed)
        for (empty in listOf("&#;", "&#x;")) {
            val res = HtmlDiagnosticDetector.resolveCharReference(empty, 0, inAttribute = false)
            assertEquals(CharReferenceKind.INVALID_NUMERIC, res.kind)
            assertEquals("html_html_absence_of_digits_in_numeric_character_reference", res.numericErrorRuleId)
            assertFalse(res.missingSemicolon)
        }

        // Distinct NULL character reference: &#0; -> decoded U+FFFD
        val nullRef = HtmlDiagnosticDetector.resolveCharReference("&#0;", 0, inAttribute = false)
        assertEquals(CharReferenceKind.INVALID_NUMERIC, nullRef.kind)
        assertEquals("html_html_null_character_reference", nullRef.numericErrorRuleId)
        assertEquals(0xFFFDL, nullRef.decodedCodePoint)
        assertFalse(nullRef.missingSemicolon)

        // Distinct surrogate character reference: &#xD800; -> decoded U+FFFD
        val surrRef = HtmlDiagnosticDetector.resolveCharReference("&#xD800;", 0, inAttribute = false)
        assertEquals(CharReferenceKind.INVALID_NUMERIC, surrRef.kind)
        assertEquals("html_html_surrogate_character_reference", surrRef.numericErrorRuleId)
        assertEquals(0xFFFDL, surrRef.decodedCodePoint)

        // Distinct Unicode noncharacter reference: &#xFDD0; -> keeps code point
        val noncharRef = HtmlDiagnosticDetector.resolveCharReference("&#xFDD0;", 0, inAttribute = false)
        assertEquals(CharReferenceKind.INVALID_NUMERIC, noncharRef.kind)
        assertEquals("html_html_noncharacter_character_reference", noncharRef.numericErrorRuleId)
        assertEquals(0xFDD0L, noncharRef.decodedCodePoint)

        // Outside Unicode range: &#x110000; -> decoded U+FFFD
        val rangeRef = HtmlDiagnosticDetector.resolveCharReference("&#x110000;", 0, inAttribute = true)
        assertEquals(CharReferenceKind.INVALID_NUMERIC, rangeRef.kind)
        assertEquals("html_html_character_reference_outside_unicode_range", rangeRef.numericErrorRuleId)
        assertEquals(0xFFFDL, rangeRef.decodedCodePoint)

        // Windows-1252 replacement mapping in 0x80..0x9F: &#x80; -> U+20AC (€), &#x99; -> U+2122 (™), &#x81; unmapped stays 0x81
        val win80 = HtmlDiagnosticDetector.resolveCharReference("&#x80;", 0, inAttribute = false)
        assertEquals(CharReferenceKind.INVALID_NUMERIC, win80.kind)
        assertEquals("html_html_control_character_reference", win80.numericErrorRuleId)
        assertEquals(0x80L, win80.numericCodePoint)
        assertEquals(0x20ACL, win80.decodedCodePoint)

        val win99 = HtmlDiagnosticDetector.resolveCharReference("&#x99;", 0, inAttribute = false)
        assertEquals(0x2122L, win99.decodedCodePoint)

        val win81 = HtmlDiagnosticDetector.resolveCharReference("&#x81;", 0, inAttribute = false)
        assertEquals(0x81L, win81.decodedCodePoint)

        // Control chars: &#x07; and &#x0D; (CR per WHATWG §13.2.5.80)
        for (ctrl in listOf("&#x07;", "&#x0D;")) {
            val res = HtmlDiagnosticDetector.resolveCharReference(ctrl, 0, inAttribute = false)
            assertEquals("html_html_control_character_reference", res.numericErrorRuleId)
        }

        // ASCII whitespace (TAB, LF, FF, SPACE) must NOT be flagged as control errors
        for ((ws, cp) in listOf("&#9;" to 9L, "&#10;" to 10L, "&#12;" to 12L, "&#32;" to 32L)) {
            val res = HtmlDiagnosticDetector.resolveCharReference(ws, 0, inAttribute = false)
            assertEquals("Expected VALID_NUMERIC for ASCII whitespace $ws", CharReferenceKind.VALID_NUMERIC, res.kind)
            assertEquals(cp, res.decodedCodePoint)
            assertFalse(res.missingSemicolon)
        }

        // End-to-end verification of distinct numeric diagnostics in document analysis
        val numDoc = "<!DOCTYPE html><html><body><p>&#169; &#xA9; &#9; &#10; &#12; &#32; &#169 &#xA9 &#; &#x; &#0; &#xD800; &#xFDD0; &#x110000; &#x80; &#x07;</p></body></html>"
        val issues = DiagnosticEngine.analyze("nums.html", "nums.html", numDoc, CodeLanguage.HTML)
        assertEquals(2, issues.count { it.ruleId == "html_html_missing_semicolon_after_character_reference" })
        assertEquals(2, issues.count { it.ruleId == "html_html_absence_of_digits_in_numeric_character_reference" })
        assertEquals(1, issues.count { it.ruleId == "html_html_null_character_reference" })
        assertEquals(1, issues.count { it.ruleId == "html_html_surrogate_character_reference" })
        assertEquals(1, issues.count { it.ruleId == "html_html_noncharacter_character_reference" })
        assertEquals(1, issues.count { it.ruleId == "html_html_character_reference_outside_unicode_range" })
        assertEquals(2, issues.count { it.ruleId == "html_html_control_character_reference" })
        assertTrue(issues.first { it.ruleId == "html_html_control_character_reference" }.messageEn.contains("U+20AC"))
    }

    @Test
    fun htmlDocumentTestsSeparateCleanSemicolonRefsLegacyMissingSemiAndBlockedAttributes() {
        // 1. Clean doc: ONLY semicolon-terminated valid refs, literal attribute sequences, and literal prose/URL '&'
        val cleanSemicolonAndLiteralDoc = """
            <!DOCTYPE html>
            <html>
              <body>
                <a href="?a=1&copy=2" title="&notit;" data-sym="&copy;">Double</a>
                <a href='?a=1&copy=2' title='&CounterClockwiseContourIntegral;'>Single</a>
                <a href=?a=1&copy=2 title=&notit;>Unquoted</a>
                <p>R&D &CounterClockwiseContourIntegral; &#169; &#xA9;</p>
              </body>
            </html>
        """.trimIndent()
        val cleanIssues = DiagnosticEngine.analyze("clean_ctx.html", "clean_ctx.html", cleanSemicolonAndLiteralDoc, CodeLanguage.HTML)
        assertTrue("Expected zero issues on strictly valid semicolon/literal HTML: $cleanIssues", cleanIssues.isEmpty())

        // 2. Legacy semicolon-less doc: recognized WITHOUT unknown-named error, BUT MUST report missing-semicolon
        val legacyNoSemiDoc = """
            <!DOCTYPE html>
            <html>
              <body>
                <a title="&copy">AttrNoSemi</a>
                <p>&copy &notit; &#169 &#xA9</p>
              </body>
            </html>
        """.trimIndent()
        val legacyIssues = DiagnosticEngine.analyze("legacy_nosemi.html", "legacy_nosemi.html", legacyNoSemiDoc, CodeLanguage.HTML)
        assertTrue(legacyIssues.none { it.ruleId == "html_html_unknown_named_character_reference" })
        assertEquals(
            "Expected missing-semicolon-after-character-reference for all 5 legacy/numeric refs without ';': $legacyIssues",
            5,
            legacyIssues.count { it.ruleId == "html_html_missing_semicolon_after_character_reference" && it.severity == IssueSeverity.ERROR }
        )

        // 3. Unknown named references across double-quoted, single-quoted, unquoted attributes, and text
        val unknownDoc = """
            <!DOCTYPE html>
            <html>
              <body>
                <a title="&DefinitelyUnknownEntity;" data-s='&DefinitelyUnknownEntity;' data-u=&DefinitelyUnknownEntity;>x</a>
                <p>&DefinitelyUnknownEntity;</p>
              </body>
            </html>
        """.trimIndent()
        val unknownIssues = DiagnosticEngine.analyze("unk_ctx.html", "unk_ctx.html", unknownDoc, CodeLanguage.HTML)
        assertEquals(
            4,
            unknownIssues.count { it.ruleId == "html_html_unknown_named_character_reference" && it.severity == IssueSeverity.ERROR }
        )
    }

    // =========================================================================
    // 2. CSS — Vendor-Prefixed Properties from mdn/data + @mdn/browser-compat-data
    // =========================================================================

    @Test
    fun cssRecognizesAllRequiredVendorPropertiesWithDistinctStatusesAndRejectsUnknownVendorNames() {
        // Confirm exact catalog statuses and provenance
        assertEquals(CssPropertyStatus.NONSTANDARD, CssPropertyCatalog.statusEnumOf("-webkit-appearance"))
        assertEquals(CssPropertyStatus.NONSTANDARD, CssPropertyCatalog.statusEnumOf("-moz-appearance"))
        assertEquals(CssPropertyStatus.NONSTANDARD, CssPropertyCatalog.statusEnumOf("-ms-overflow-style"))
        assertEquals(CssPropertyStatus.STANDARD, CssPropertyCatalog.statusEnumOf("-webkit-line-clamp"))
        assertEquals(CssPropertyStatus.NONSTANDARD, CssPropertyCatalog.statusEnumOf("-webkit-backdrop-filter"))
        assertEquals("mdn/bcd", CssPropertyCatalog.sourceOf("-webkit-backdrop-filter"))
        assertEquals(CssPropertyStatus.EXPERIMENTAL, CssPropertyCatalog.statusEnumOf("-webkit-text-size-adjust"))
        assertEquals("mdn/bcd", CssPropertyCatalog.sourceOf("-webkit-text-size-adjust"))
        assertEquals(CssPropertyStatus.NONSTANDARD, CssPropertyCatalog.statusEnumOf("-moz-osx-font-smoothing"))
        assertEquals("mdn/bcd", CssPropertyCatalog.sourceOf("-moz-osx-font-smoothing"))
        assertEquals(CssPropertyStatus.OBSOLETE, CssPropertyCatalog.statusEnumOf("clip"))
        assertEquals(CssPropertyStatus.OBSOLETE, CssPropertyCatalog.statusEnumOf("grid-gap"))
        assertEquals(CssPropertyStatus.EXPERIMENTAL, CssPropertyCatalog.statusEnumOf("anchor-name"))
        assertEquals(CssPropertyStatus.STANDARD, CssPropertyCatalog.statusEnumOf("text-wrap"))

        // Verify all required vendor-prefixed, custom, experimental, obsolete, and text-wrap properties pass cleanly
        val validCss = """
            .card {
              -webkit-appearance: none;
              -moz-appearance: none;
              -ms-overflow-style: none;
              -webkit-line-clamp: 2;
              -webkit-backdrop-filter: blur(8px);
              -webkit-text-size-adjust: 100%;
              -moz-osx-font-smoothing: grayscale;
              -ms-scrollbar-3dlight-color: #ccc;
              --my-custom-property: anything;
              anchor-name: --card-anchor;
              clip: auto;
              text-wrap: balance;
              text-wrap: pretty;
            }
        """.trimIndent()
        val validIssues = DiagnosticEngine.analyze("vendor_ok.css", "vendor_ok.css", validCss, CodeLanguage.CSS)
        assertTrue("Expected ZERO issues for recognized vendor/status properties: $validIssues", validIssues.isEmpty())

        // Misspelled & fabricated vendor-prefixed properties MUST trigger LINT_DIAGNOSTIC / STATIC_WARNING / WARNING
        val badVendorCss = """
            .card {
              -webkit-apearance: none;
              -webkit-completely-fake-property: 1;
              -moz-totally-unknown: 2;
              -ms-scrollbar-3dlight-colr: #fff;
            }
        """.trimIndent()
        val badVendorIssues = DiagnosticEngine.analyze("vendor_bad.css", "vendor_bad.css", badVendorCss, CodeLanguage.CSS)
        assertEquals("Expected 4 lint warnings for unknown vendor properties: $badVendorIssues", 4, badVendorIssues.size)
        badVendorIssues.forEach { issue ->
            assertEquals("css_css_unknown_or_invalid_property_name_declaration_is_discarded", issue.ruleId)
            assertEquals(DiagnosticCoverage.LINT_DIAGNOSTIC.raw, issue.coverageTag)
            assertEquals(DiagnosticStage.STATIC_WARNING, issue.stage)
            assertEquals(IssueSeverity.WARNING, issue.severity)
        }

        // Vendor-prefixed property value must NOT be rejected by incomplete core grammars
        val vendorValueCss = ".x { -webkit-appearance: searchfield; -webkit-line-clamp: none; }"
        assertTrue(DiagnosticEngine.analyze("vendor_val.css", "vendor_val.css", vendorValueCss, CodeLanguage.CSS).isEmpty())

        // Invalid text-wrap value MUST still remain PARSER_DIAGNOSTIC / PARSE_ERROR / ERROR
        val twIssues = DiagnosticEngine.analyze("tw_bad.css", "tw_bad.css", ".h { text-wrap: diagonal; }", CodeLanguage.CSS)
        assertEquals(1, twIssues.size)
        assertEquals("css_css_property_value_does_not_match_the_property_s_required_val_149a29", twIssues.first().ruleId)
        assertEquals(DiagnosticCoverage.PARSER_DIAGNOSTIC.raw, twIssues.first().coverageTag)
        assertEquals(DiagnosticStage.PARSE_ERROR, twIssues.first().stage)
        assertEquals(IssueSeverity.ERROR, twIssues.first().severity)
    }
}
