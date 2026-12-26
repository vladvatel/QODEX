package com.example.qodex.engine.diagnostics

import com.example.qodex.engine.DiagnosticCoverage
import com.example.qodex.engine.DiagnosticLibrary
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.DiagnosticIssue
import com.example.qodex.model.DiagnosticStage
import com.example.qodex.model.IssueSeverity

/**
 * Parses genuine runtime error output captured from AndroidX JavaScriptSandbox (V8)
 * and WebView JS console logs, mapping all 8 cataloged JavaScript Error classes to
 * `runtime_diagnostic` issues.
 *
 * Note: JavaScriptRuntimeModule executes user source via `new Function('console', 'process', code)`,
 * which introduces a 2-line preamble in V8 stack traces (`<anonymous>:LINE:COL`).
 * Pass `wrapperLineOffset = 2` to recover the exact user line number.
 */
object JavaScriptRuntimeDiagnosticParser {

    private val ERROR_TYPE_TO_RULE = mapOf(
        "AggregateError" to ("javascript_javascript_aggregateerror" to "JavaScript.AggregateError"),
        "EvalError" to ("javascript_javascript_evalerror" to "JavaScript.EvalError"),
        "RangeError" to ("javascript_javascript_rangeerror" to "JavaScript.RangeError"),
        "ReferenceError" to ("javascript_javascript_referenceerror" to "JavaScript.ReferenceError"),
        "SyntaxError" to ("javascript_javascript_syntaxerror" to "JavaScript.SyntaxError"),
        "TypeError" to ("javascript_javascript_typeerror" to "JavaScript.TypeError"),
        "URIError" to ("javascript_javascript_urierror" to "JavaScript.URIError"),
        "Error" to ("javascript_javascript_error" to "JavaScript.Error")
    )

    private val ERROR_HEADER_REGEX = Regex(
        """\b(AggregateError|EvalError|RangeError|ReferenceError|SyntaxError|TypeError|URIError|Error)\s*:\s*([^\r\n]+)"""
    )
    private val V8_ANONYMOUS_LOC_REGEX = Regex("""<anonymous>:(\d+):(\d+)""")
    private val GENERIC_LOC_REGEX = Regex("""(?:\bat\s+.*|\()(\d+):(\d+)\)?""")

    fun parseRuntimeStderr(
        fileName: String,
        relativePath: String,
        stderr: String,
        wrapperLineOffset: Int = 2
    ): List<DiagnosticIssue> {
        if (stderr.isBlank()) return emptyList()
        val match = ERROR_HEADER_REGEX.find(stderr) ?: return emptyList()
        val errorClass = match.groupValues[1]
        val detail = match.groupValues[2].trim()
        val (ruleId, originalId) = ERROR_TYPE_TO_RULE[errorClass] ?: return emptyList()
        val guide = DiagnosticLibrary.findByRuleId(ruleId)

        var line: Int? = null
        var column: Int? = null
        val anonLoc = V8_ANONYMOUS_LOC_REGEX.find(stderr)
        if (anonLoc != null) {
            val rawLine = anonLoc.groupValues[1].toIntOrNull()
            line = rawLine?.let { (it - wrapperLineOffset).coerceAtLeast(1) }
            column = anonLoc.groupValues[2].toIntOrNull()
        } else {
            val genLoc = GENERIC_LOC_REGEX.find(stderr)
            if (genLoc != null) {
                line = genLoc.groupValues[1].toIntOrNull()
                column = genLoc.groupValues[2].toIntOrNull()
            }
        }

        val stage = if (errorClass == "SyntaxError") DiagnosticStage.SYNTAX_ERROR else DiagnosticStage.RUNTIME_ERROR
        return listOf(
            DiagnosticIssue(
                severity = IssueSeverity.ERROR,
                fileName = fileName,
                relativePath = relativePath,
                line = line,
                column = column,
                language = CodeLanguage.JAVASCRIPT,
                stage = stage,
                ruleId = ruleId,
                guideId = ruleId,
                coverageTag = DiagnosticCoverage.RUNTIME_DIAGNOSTIC.raw,
                titleRo = guide?.titleRo ?: errorClass,
                titleEn = guide?.titleEn ?: errorClass,
                originalMessage = "$originalId: $detail",
                messageRo = "Eroare capturată din motorul JavaScript: $errorClass — $detail",
                messageEn = "Captured JavaScript runtime error: $errorClass — $detail",
                explanationRo = guide?.explanationRo,
                explanationEn = guide?.explanationEn
            )
        )
    }
}
