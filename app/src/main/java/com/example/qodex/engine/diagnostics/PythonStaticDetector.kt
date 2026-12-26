package com.example.qodex.engine.diagnostics

import com.example.qodex.engine.DiagnosticCoverage
import com.example.qodex.engine.DiagnosticLibrary
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.DiagnosticIssue
import com.example.qodex.model.DiagnosticStage
import com.example.qodex.model.IssueSeverity

/**
 * Lexer-aware Python static checks (NO Python interpreter is bundled in APK):
 * - Detects leading TAB indentation outside comments and triple-quoted strings (PEP 8 warning, with Quick Fix).
 * - Checks bracket balance and unterminated triple-quoted strings safely.
 */
object PythonStaticDetector : LanguageDiagnosticDetector {

    override val id: String = "python_static_lexer"
    override val supportedLanguages: Set<CodeLanguage> = setOf(CodeLanguage.PYTHON)

    override fun detect(input: DiagnosticInput): List<DiagnosticIssue> {
        val issues = mutableListOf<DiagnosticIssue>()
        issues.addAll(GenericBracketDetector.scanBrackets(input))
        scanLeadingTabsAndDocstrings(input, issues)
        return issues
    }

    private fun scanLeadingTabsAndDocstrings(input: DiagnosticInput, out: MutableList<DiagnosticIssue>) {
        val content = input.content
        val n = content.length
        val tabGuide = DiagnosticLibrary.findByRuleId("python_tab_indentation")
        val strGuide = DiagnosticLibrary.findByRuleId("syntax_unterminated_string")
        val spacesPerTab = " ".repeat(input.tabSize.coerceIn(2, 8))
        var i = 0
        var line = 1
        var atLineStart = true
        var tripleQuote: Char? = null
        var tripleStartLine = 1
        var tripleStartOffset = 0
        var escaped = false

        while (i < n) {
            val ch = content[i]
            val next = if (i + 1 < n) content[i + 1] else '\u0000'
            val next2 = if (i + 2 < n) content[i + 2] else '\u0000'

            if (tripleQuote != null) {
                if (escaped) {
                    escaped = false
                    i++
                    continue
                }
                if (ch == '\\') {
                    escaped = true
                    i++
                    continue
                }
                if (ch == '\n') {
                    line++
                    atLineStart = true
                    i++
                    continue
                }
                if (ch == tripleQuote && next == tripleQuote && next2 == tripleQuote) {
                    tripleQuote = null
                    i += 3
                    atLineStart = false
                    continue
                }
                i++
                continue
            }

            if (atLineStart) {
                if (ch == '\t') {
                    val tabStart = i
                    var j = i
                    var tabCount = 0
                    while (j < n && (content[j] == '\t' || content[j] == ' ')) {
                        if (content[j] == '\t') tabCount++
                        j++
                    }
                    if (j < n && content[j] != '\n' && content[j] != '\r' && content[j] != '#') {
                        val replacement = content.substring(tabStart, j).replace("\t", spacesPerTab)
                        val fix = DiagnosticUtils.buildQuickFix(
                            content = content,
                            contentHash = input.contentHash,
                            id = "fix_py_tab_$tabStart",
                            labelRo = "Înlocuiește TAB cu spații",
                            labelEn = "Convert TAB indentation to spaces",
                            descriptionRo = "Înlocuiește $tabCount caracter(e) TAB de la începutul liniei $line cu spații (${input.tabSize}/TAB).",
                            descriptionEn = "Replaces $tabCount leading TAB character(s) on line $line with spaces (${input.tabSize}/TAB).",
                            startOffset = tabStart,
                            endOffset = j,
                            replacement = replacement
                        )
                        out.add(
                            DiagnosticIssue(
                                severity = IssueSeverity.WARNING,
                                fileName = input.fileName,
                                relativePath = input.relativePath,
                                line = line,
                                column = 1,
                                offset = tabStart,
                                endLine = line,
                                endColumn = (j - tabStart) + 1,
                                endOffset = j,
                                language = CodeLanguage.PYTHON,
                                stage = DiagnosticStage.STATIC_WARNING,
                                ruleId = "python_tab_indentation",
                                guideId = "python_tab_indentation",
                                coverageTag = DiagnosticCoverage.ACTIVE_DETECTOR.raw,
                                titleRo = tabGuide?.titleRo ?: "Indentare cu TAB în Python",
                                titleEn = tabGuide?.titleEn ?: "TAB indentation in Python",
                                originalMessage = "Python.TabError",
                                messageRo = "Indentare cu TAB detectată în Python; se recomandă ${input.tabSize} spații (PEP 8).",
                                messageEn = "TAB indentation detected in Python; ${input.tabSize} spaces recommended (PEP 8).",
                                explanationRo = tabGuide?.explanationRo,
                                explanationEn = tabGuide?.explanationEn,
                                quickFix = fix
                            )
                        )
                    }
                    atLineStart = false
                    i = j
                    continue
                } else if (ch == ' ') {
                    atLineStart = false
                } else if (ch == '\n') {
                    line++
                    i++
                    continue
                } else {
                    atLineStart = false
                }
            }

            if (ch == '\n') {
                line++
                atLineStart = true
                i++
                continue
            }
            if (ch == '#') {
                while (i < n && content[i] != '\n') i++
                continue
            }
            if ((ch == '"' || ch == '\'') && next == ch && next2 == ch) {
                tripleQuote = ch
                tripleStartLine = line
                tripleStartOffset = i
                i += 3
                continue
            }
            if (ch == '"' || ch == '\'') {
                val quote = ch
                i++
                var strEsc = false
                while (i < n && content[i] != '\n') {
                    val sc = content[i]
                    if (strEsc) strEsc = false
                    else if (sc == '\\') strEsc = true
                    else if (sc == quote) {
                        i++
                        break
                    }
                    i++
                }
                continue
            }
            i++
        }

        if (tripleQuote != null) {
            val lineIndex = LineIndex(content)
            val (_, startCol) = lineIndex.lineAndColumn(tripleStartOffset)
            out.add(
                DiagnosticIssue(
                    severity = IssueSeverity.ERROR,
                    fileName = input.fileName,
                    relativePath = input.relativePath,
                    line = tripleStartLine,
                    column = startCol,
                    offset = tripleStartOffset,
                    language = CodeLanguage.PYTHON,
                    stage = DiagnosticStage.SYNTAX_ERROR,
                    ruleId = "syntax_unterminated_string",
                    guideId = "syntax_unterminated_string",
                    coverageTag = DiagnosticCoverage.ACTIVE_DETECTOR.raw,
                    titleRo = strGuide?.titleRo ?: "Șir triplu neînchis",
                    titleEn = strGuide?.titleEn ?: "Unterminated triple-quoted string",
                    originalMessage = "QODEX.syntax.unterminated-string (Python triple-quote)",
                    messageRo = "Șir Python cu ghilimele triple rămas neînchis până la finalul fișierului.",
                    messageEn = "Triple-quoted Python string is never closed before end of file.",
                    explanationRo = strGuide?.explanationRo,
                    explanationEn = strGuide?.explanationEn
                )
            )
        }
    }
}
