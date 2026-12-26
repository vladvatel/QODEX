package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.qodex.engine.DiagnosticCoverage
import com.example.qodex.engine.DiagnosticLibrary
import com.example.qodex.engine.diagnostics.CssPropertyCatalog
import com.example.qodex.engine.diagnostics.DiagnosticEngine
import com.example.qodex.engine.diagnostics.HtmlDiagnosticDetector
import com.example.qodex.engine.diagnostics.HtmlDiagnosticDetector.CharReferenceKind
import com.example.qodex.engine.diagnostics.HtmlEntityCatalog
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.DiagnosticStage
import com.example.qodex.model.IssueSeverity
import org.junit.Assert.assertEquals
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
    // 1. HTML — WHATWG Character Reference Context (Text vs Attributes)
    // =========================================================================

    @Test
    fun htmlTokenizerDistinguishesAttributeContextFromTextForLegacyAndSemicolonRefs() {
        // href="?a=1&copy=2" (attribute, next char '='): MUST stay literal, consume only '&'
        val urlAttr = "href=\"?a=1&copy=2\""
        val urlRes = HtmlDiagnosticDetector.resolveCharReference(urlAttr, urlAttr.indexOf('&'), inAttribute = true)
        assertEquals(CharReferenceKind.LITERAL_ATTRIBUTE_LEGACY_BLOCKED, urlRes.kind)
        assertEquals("copy", urlRes.matchedName)
        assertEquals(urlAttr.indexOf('&') + 1, urlRes.nextOffset)

        // title="&notit;" (attribute, longest legacy prefix "not" followed by 'i' alnum): MUST stay literal
        val notitAttr = "title=\"&notit;\""
        val notitAttrRes = HtmlDiagnosticDetector.resolveCharReference(notitAttr, notitAttr.indexOf('&'), inAttribute = true)
        assertEquals(CharReferenceKind.LITERAL_ATTRIBUTE_LEGACY_BLOCKED, notitAttrRes.kind)
        assertEquals("not", notitAttrRes.matchedName)
        assertEquals(notitAttr.indexOf('&') + 1, notitAttrRes.nextOffset)

        // "&notit;" in TEXT context: legacy prefix "not" IS decoded, stopping right before 'i'
        val notitText = "<p>&notit;</p>"
        val notitTextAmp = notitText.indexOf('&')
        val notitTextRes = HtmlDiagnosticDetector.resolveCharReference(notitText, notitTextAmp, inAttribute = false)
        assertEquals(CharReferenceKind.VALID_LEGACY, notitTextRes.kind)
        assertEquals("not", notitTextRes.matchedName)
        assertEquals('i', notitText[notitTextRes.nextOffset])

        // "&notin;" is a full valid semicolon-terminated entity (longest match beats "not")
        val notinText = "<p>&notin;</p>"
        val notinRes = HtmlDiagnosticDetector.resolveCharReference(notinText, notinText.indexOf('&'), inAttribute = false)
        assertEquals(CharReferenceKind.VALID_SEMICOLON, notinRes.kind)
        assertEquals("notin", notinRes.matchedName)
        assertEquals(notinText.indexOf(';') + 1, notinRes.nextOffset)

        // title="&copy;" — valid semicolon-terminated reference inside attribute
        val copyAttr = "title=\"&copy;\""
        val copyAttrRes = HtmlDiagnosticDetector.resolveCharReference(copyAttr, copyAttr.indexOf('&'), inAttribute = true)
        assertEquals(CharReferenceKind.VALID_SEMICOLON, copyAttrRes.kind)
        assertEquals("copy", copyAttrRes.matchedName)
        assertEquals(copyAttr.indexOf(';') + 1, copyAttrRes.nextOffset)

        // title="&CounterClockwiseContourIntegral;" — valid full-catalog entity in attribute
        val ccAttr = "title=\"&CounterClockwiseContourIntegral;\""
        val ccAttrRes = HtmlDiagnosticDetector.resolveCharReference(ccAttr, ccAttr.indexOf('&'), inAttribute = true)
        assertEquals(CharReferenceKind.VALID_SEMICOLON, ccAttrRes.kind)
        assertEquals("CounterClockwiseContourIntegral", ccAttrRes.matchedName)
        assertEquals(ccAttr.indexOf(';') + 1, ccAttrRes.nextOffset)

        // &copy in text — valid legacy semicolon-less reference, consumes strictly "&copy"
        val copyText = "<p>&copy 2026</p>"
        val copyTextAmp = copyText.indexOf('&')
        val copyTextRes = HtmlDiagnosticDetector.resolveCharReference(copyText, copyTextAmp, inAttribute = false)
        assertEquals(CharReferenceKind.VALID_LEGACY, copyTextRes.kind)
        assertEquals("copy", copyTextRes.matchedName)
        assertEquals(' ', copyText[copyTextRes.nextOffset])

        // &CounterClockwiseContourIntegral; in text
        val ccText = "<p>&CounterClockwiseContourIntegral;</p>"
        val ccTextRes = HtmlDiagnosticDetector.resolveCharReference(ccText, ccText.indexOf('&'), inAttribute = false)
        assertEquals(CharReferenceKind.VALID_SEMICOLON, ccTextRes.kind)
        assertEquals("CounterClockwiseContourIntegral", ccTextRes.matchedName)
        assertEquals(ccText.indexOf(';') + 1, ccTextRes.nextOffset)

        // &DefinitelyUnknownEntity; — must be identified as unknown named reference
        val unk = "<p>&DefinitelyUnknownEntity;</p>"
        val unkRes = HtmlDiagnosticDetector.resolveCharReference(unk, unk.indexOf('&'), inAttribute = false)
        assertEquals(CharReferenceKind.UNKNOWN_NAMED_SEMICOLON, unkRes.kind)
        assertEquals("DefinitelyUnknownEntity", unkRes.matchedName)
        assertEquals(unk.indexOf(';') + 1, unkRes.nextOffset)

        // R&D — literal ampersand, consumes strictly '&'
        val prose = "R&D"
        val proseRes = HtmlDiagnosticDetector.resolveCharReference(prose, 1, inAttribute = false)
        assertEquals(CharReferenceKind.LITERAL_AMPERSAND, proseRes.kind)
        assertEquals(2, proseRes.nextOffset)
    }

    @Test
    fun htmlLongestPrefixHandlesTrailingLettersDigitsAndQuotedOrUnquotedAttributes() {
        // Legacy prefix followed by digit in TEXT -> decoded, stops right before '2'
        val textDigit = "<p>&copy2</p>"
        val tdRes = HtmlDiagnosticDetector.resolveCharReference(textDigit, textDigit.indexOf('&'), inAttribute = false)
        assertEquals(CharReferenceKind.VALID_LEGACY, tdRes.kind)
        assertEquals("copy", tdRes.matchedName)
        assertEquals('2', textDigit[tdRes.nextOffset])

        // Legacy prefix followed by digit in ATTRIBUTE -> blocked (literal)
        val attrDigit = "href=\"?a=1&copy2=3\""
        val adRes = HtmlDiagnosticDetector.resolveCharReference(attrDigit, attrDigit.indexOf('&'), inAttribute = true)
        assertEquals(CharReferenceKind.LITERAL_ATTRIBUTE_LEGACY_BLOCKED, adRes.kind)
        assertEquals("copy", adRes.matchedName)
        assertEquals(attrDigit.indexOf('&') + 1, adRes.nextOffset)

        // Legacy prefix at end of attribute value followed by quote -> decoded (not blocked!)
        val attrEnd = "title=\"&copy\""
        val aeRes = HtmlDiagnosticDetector.resolveCharReference(attrEnd, attrEnd.indexOf('&'), inAttribute = true)
        assertEquals(CharReferenceKind.VALID_LEGACY, aeRes.kind)
        assertEquals("copy", aeRes.matchedName)
        assertEquals('"', attrEnd[aeRes.nextOffset])

        // Legacy prefix followed by '&' in URL -> decoded, stops right before next '&'
        val attrNextAmp = "href=\"?a=1&copy&b=2\""
        val aaRes = HtmlDiagnosticDetector.resolveCharReference(attrNextAmp, attrNextAmp.indexOf('&'), inAttribute = true)
        assertEquals(CharReferenceKind.VALID_LEGACY, aaRes.kind)
        assertEquals("copy", aaRes.matchedName)
        assertEquals('&', attrNextAmp[aaRes.nextOffset])

        // Legacy longest-match picks "Aacute" over any shorter prefix, and case-sensitive
        val aacute = "<p>&Aacute</p>"
        val aacRes = HtmlDiagnosticDetector.resolveCharReference(aacute, aacute.indexOf('&'), inAttribute = false)
        assertEquals(CharReferenceKind.VALID_LEGACY, aacRes.kind)
        assertEquals("Aacute", aacRes.matchedName)
        assertEquals('<', aacute[aacRes.nextOffset])

        // Numeric valid & invalid character references
        val decOk = HtmlDiagnosticDetector.resolveCharReference("&#169;", 0, inAttribute = false)
        assertEquals(CharReferenceKind.VALID_NUMERIC, decOk.kind)
        assertEquals(169L, decOk.numericCodePoint)
        assertEquals(6, decOk.nextOffset)

        val hexOk = HtmlDiagnosticDetector.resolveCharReference("&#xA9;", 0, inAttribute = true)
        assertEquals(CharReferenceKind.VALID_NUMERIC, hexOk.kind)
        assertEquals(0xA9L, hexOk.numericCodePoint)
        assertEquals(6, hexOk.nextOffset)

        val numEmpty = HtmlDiagnosticDetector.resolveCharReference("&#;", 0, inAttribute = true)
        assertEquals(CharReferenceKind.INVALID_NUMERIC, numEmpty.kind)
        assertEquals("html_html_absence_of_digits_in_numeric_character_reference", numEmpty.numericErrorRuleId)

        val numRange = HtmlDiagnosticDetector.resolveCharReference("&#x110000;", 0, inAttribute = true)
        assertEquals(CharReferenceKind.INVALID_NUMERIC, numRange.kind)
        assertEquals("html_html_character_reference_outside_unicode_range", numRange.numericErrorRuleId)

        val numCtrl = HtmlDiagnosticDetector.resolveCharReference("&#x07;", 0, inAttribute = false)
        assertEquals(CharReferenceKind.INVALID_NUMERIC, numCtrl.kind)
        assertEquals("html_html_control_character_reference", numCtrl.numericErrorRuleId)

        // End-to-end document checks across double-quoted, single-quoted, and unquoted attributes
        val validDoc = """
            <!DOCTYPE html>
            <html>
              <body>
                <a href="?a=1&copy=2" title="&notit;" data-sym="&copy;">Double</a>
                <a href='?a=1&copy=2' title='&CounterClockwiseContourIntegral;'>Single</a>
                <a href=?a=1&copy=2 title=&notit;>Unquoted</a>
                <p>R&D &copy &notit; &CounterClockwiseContourIntegral;</p>
              </body>
            </html>
        """.trimIndent()
        val validIssues = DiagnosticEngine.analyze("ctx_ok.html", "ctx_ok.html", validDoc, CodeLanguage.HTML)
        assertTrue("Expected zero issues on WHATWG-valid attribute/text doc: $validIssues", validIssues.isEmpty())

        // Invalid references inside double-quoted, single-quoted, unquoted attributes, and text MUST fire
        val invalidDoc = """
            <!DOCTYPE html>
            <html>
              <body>
                <a title="&DefinitelyUnknownEntity;" data-s='&DefinitelyUnknownEntity;' data-u=&DefinitelyUnknownEntity;>x</a>
                <p>&DefinitelyUnknownEntity;</p>
                <p>&#x110000; &#;</p>
              </body>
            </html>
        """.trimIndent()
        val invalidIssues = DiagnosticEngine.analyze("ctx_bad.html", "ctx_bad.html", invalidDoc, CodeLanguage.HTML)
        assertEquals(
            "Expected 4 unknown named character references (3 attr styles + 1 text)",
            4,
            invalidIssues.count { it.ruleId == "html_html_unknown_named_character_reference" && it.severity == IssueSeverity.ERROR }
        )
        assertTrue(invalidIssues.any { it.ruleId == "html_html_character_reference_outside_unicode_range" })
        assertTrue(invalidIssues.any { it.ruleId == "html_html_absence_of_digits_in_numeric_character_reference" })
    }

    // =========================================================================
    // 2. CSS — Vendor-Prefixed Property Validation Against Complete Catalog
    // =========================================================================

    @Test
    fun cssRecognizesCatalogedVendorPropertiesAcrossAllStatusesAndRejectsUnknownVendorNames() {
        // Confirm catalog statuses directly
        assertEquals("nonstandard", CssPropertyCatalog.statusOf("-webkit-appearance"))
        assertEquals("nonstandard", CssPropertyCatalog.statusOf("-moz-appearance"))
        assertEquals("nonstandard", CssPropertyCatalog.statusOf("-ms-overflow-style"))
        assertEquals("standard", CssPropertyCatalog.statusOf("-webkit-line-clamp"))
        assertEquals("experimental", CssPropertyCatalog.statusOf("anchor-name"))
        assertEquals("obsolete", CssPropertyCatalog.statusOf("clip"))
        assertEquals("standard", CssPropertyCatalog.statusOf("text-wrap"))

        // Recognized vendor, custom, modern, experimental, nonstandard, and obsolete properties -> ZERO warnings/errors
        val validCss = """
            .card {
              -webkit-appearance: none;
              -moz-appearance: none;
              -ms-overflow-style: none;
              -webkit-line-clamp: 2;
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
        val vendorValueIssues = DiagnosticEngine.analyze("vendor_val.css", "vendor_val.css", vendorValueCss, CodeLanguage.CSS)
        assertTrue("Expected no false value errors on recognized vendor properties: $vendorValueIssues", vendorValueIssues.isEmpty())

        // Invalid text-wrap value MUST still remain PARSER_DIAGNOSTIC / PARSE_ERROR / ERROR
        val invalidTextWrap = ".h { text-wrap: diagonal; }"
        val twIssues = DiagnosticEngine.analyze("tw_bad.css", "tw_bad.css", invalidTextWrap, CodeLanguage.CSS)
        assertEquals(1, twIssues.size)
        assertEquals("css_css_property_value_does_not_match_the_property_s_required_val_149a29", twIssues.first().ruleId)
        assertEquals(DiagnosticCoverage.PARSER_DIAGNOSTIC.raw, twIssues.first().coverageTag)
        assertEquals(DiagnosticStage.PARSE_ERROR, twIssues.first().stage)
        assertEquals(IssueSeverity.ERROR, twIssues.first().severity)
    }
}
