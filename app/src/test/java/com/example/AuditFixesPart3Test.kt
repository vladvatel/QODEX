package com.example

import com.example.qodex.engine.CodeFormatter
import com.example.qodex.engine.StaticCodeAnalyzer
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.IssueSeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuditFixesPart3Test {

    @Test
    fun a10_staticAnalyzerNoFalsePositivesForCommentsStringsAndHtmlApostrophes() {
        val cases = listOf(
            Triple("c_comment", CodeLanguage.JAVASCRIPT, "// don't panic (here)\nconst x = 1;"),
            Triple("py_comment", CodeLanguage.PYTHON, "# it's fine )\nx = (1 + 2)"),
            Triple("py_triple", CodeLanguage.PYTHON, "s = \"\"\"\nmulti line )\nwith ( unbalanced\n\"\"\"\nprint(s)"),
            Triple("js_template", CodeLanguage.JAVASCRIPT, "const msg = `\nhello ) world\n${1 + 2}\n`;"),
            Triple("html_ro_apostrophe", CodeLanguage.HTML, "<p>Într-o zi s-a dus, n'am știut (ok).</p>"),
            Triple("php_hash_and_slash", CodeLanguage.PHP, "<?php\n# it's ok )\n// don't fail (\n\$x = (1);"),
            Triple("block_comment", CodeLanguage.KOTLIN, "/* don't fail (\n) */\nfun ok() {}")
        )

        cases.forEach { (label, lang, code) ->
            val errors = StaticCodeAnalyzer.analyze("t", "t", code, lang)
                .filter { it.severity == IssueSeverity.ERROR }
            assertTrue("Expected zero false errors for $label, got: $errors", errors.isEmpty())
        }

        // True errors must still be caught
        val unclosed = StaticCodeAnalyzer.analyze("t.py", "t.py", "foo(", CodeLanguage.PYTHON)
            .filter { it.severity == IssueSeverity.ERROR }
        assertTrue("Unclosed 'foo(' must report error", unclosed.isNotEmpty())

        val extraClose = StaticCodeAnalyzer.analyze("t.py", "t.py", "foo())", CodeLanguage.PYTHON)
            .filter { it.severity == IssueSeverity.ERROR }
        assertTrue("Extra ')' must report error", extraClose.isNotEmpty())
    }

    @Test
    fun a11_jsonErrorOnLine5ReportsLine5() {
        val invalidJson = """
            {
              "a": 1,
              "b": 2,
              "c": 3,
              "d": @bad
            }
        """.trimIndent()
        val errors = StaticCodeAnalyzer.analyze("config.json", "config.json", invalidJson, CodeLanguage.JSON)
            .filter { it.severity == IssueSeverity.ERROR }
        assertTrue("Expected JSON error", errors.isNotEmpty())
        assertEquals("Expected JSON error on line 5, got ${errors.first()}", 5, errors.first().line)

        // Fallback scanner when JSONException has no message
        assertEquals(5, StaticCodeAnalyzer.extractJsonErrorLine(null, invalidJson))
        // When message omits position
        assertEquals(5, StaticCodeAnalyzer.extractJsonErrorLine("Value cannot be parsed", invalidJson))
        // When message specifies line directly
        assertEquals(5, StaticCodeAnalyzer.extractJsonErrorLine("Unexpected token at line 5 column 8", invalidJson))

        // Android org.json silently accepts double commas and trailing tokens; strict scanner must reject them
        val doubleComma = "{\n  \"a\": [1, 2,,]\n}"
        val doubleCommaErrors = StaticCodeAnalyzer.analyze("dc.json", "dc.json", doubleComma, CodeLanguage.JSON)
            .filter { it.severity == IssueSeverity.ERROR }
        assertTrue("Expected error for double comma JSON", doubleCommaErrors.isNotEmpty())
        assertEquals(2, doubleCommaErrors.first().line)

        val trailing = "{\n  \"a\": 1\n} trailing"
        val trailingErrors = StaticCodeAnalyzer.analyze("tr.json", "tr.json", trailing, CodeLanguage.JSON)
            .filter { it.severity == IssueSeverity.ERROR }
        assertTrue("Expected error for trailing token JSON", trailingErrors.isNotEmpty())
        assertEquals(3, trailingErrors.first().line)
    }

    @Test
    fun a12_formatterIgnoresBracesInStringsCommentsCharLiteralsAndTabsInStrings() {
        val source = """
            fun demo() {
            val a = "{"
            val b = '}'
            // {
            /* } */
            if (true) {
            return a
            } else {
            return b.toString()
            }
            }
        """.trimIndent()

        val formatted = CodeFormatter.format(source, CodeLanguage.KOTLIN, 4).getOrThrow()
        val lines = formatted.trimEnd().split("\n")
        assertEquals("fun demo() {", lines[0])
        assertEquals("    val a = \"{\"", lines[1])
        assertEquals("    val b = '}'", lines[2])
        assertEquals("    // {", lines[3])
        assertEquals("    /* } */", lines[4])
        assertEquals("    if (true) {", lines[5])
        assertEquals("        return a", lines[6])
        assertEquals("    } else {", lines[7])
        assertEquals("        return b.toString()", lines[8])
        assertEquals("    }", lines[9])
        assertEquals("}", lines[10])

        // Python: leading tab becomes spaces, tab inside string stays intact
        val pySrc = "\tmsg = \"a\tb\"\n"
        val pyFormatted = CodeFormatter.format(pySrc, CodeLanguage.PYTHON, 4).getOrThrow()
        assertEquals("    msg = \"a\tb\"\n", pyFormatted)
    }
}
