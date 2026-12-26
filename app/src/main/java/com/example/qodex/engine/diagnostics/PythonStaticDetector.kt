package com.example.qodex.engine.diagnostics

import com.example.qodex.engine.DiagnosticCoverage
import com.example.qodex.engine.DiagnosticLibrary
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.DiagnosticIssue
import com.example.qodex.model.DiagnosticStage
import com.example.qodex.model.IssueSeverity

/**
 * Lexer-aware Python 3 static checks (NO Python interpreter is bundled in APK):
 *
 * 1. Real inconsistent/ambiguous indentation (`Python.TabError`, ERROR, SYNTAX_ERROR, NO auto Quick Fix),
 *    matching CPython's dual-stack algorithm (`TAB_SIZE = 8`, `ALT_TAB_SIZE = 1`).
 *    Consistent TAB-only indentation and unambiguous mixed indentation do NOT raise TabError.
 * 2. Separate stylistic PEP 8 warning (`QODEX.python.pep8-tab-indentation`, WARNING, STATIC_WARNING,
 *    `lint_diagnostic`) for valid leading TAB indentation outside comments, docstrings, multiline
 *    strings, and line continuations — with a tab-stop-aware Quick Fix.
 * 3. Bracket balance and unterminated triple-quoted string checks.
 */
object PythonStaticDetector : LanguageDiagnosticDetector {

    override val id: String = "python_static_lexer"
    override val supportedLanguages: Set<CodeLanguage> = setOf(CodeLanguage.PYTHON)

    const val RULE_TAB_ERROR = "python_tab_indentation"
    const val RULE_PEP8_TAB_STYLE = "python_pep8_tab_indentation"

    // CPython Parser/tokenizer.c constants
    private const val CPYTHON_TAB_SIZE = 8

    override fun detect(input: DiagnosticInput): List<DiagnosticIssue> {
        val issues = mutableListOf<DiagnosticIssue>()
        issues.addAll(GenericBracketDetector.scanBrackets(input))
        scanIndentationAndDocstrings(input, issues)
        return issues
    }

    /**
     * Expands each leading `\t` to the next multiple of [tabSize] based on the actual
     * running column position so visual column alignment is preserved.
     */
    internal fun expandLeadingTabsToTabStops(leadingWhitespace: String, tabSize: Int): String {
        val safeTabSize = tabSize.coerceIn(2, 8)
        val sb = StringBuilder(leadingWhitespace.length + safeTabSize)
        var col = 0
        for (ch in leadingWhitespace) {
            when (ch) {
                '\t' -> {
                    val spaces = safeTabSize - (col % safeTabSize)
                    repeat(spaces) { sb.append(' ') }
                    col += spaces
                }
                '\u000C' -> {
                    sb.append(ch)
                    col = 0
                }
                else -> {
                    sb.append(ch)
                    col++
                }
            }
        }
        return sb.toString()
    }

    private fun scanIndentationAndDocstrings(input: DiagnosticInput, out: MutableList<DiagnosticIssue>) {
        val content = input.content
        val n = content.length
        val tabErrorGuide = DiagnosticLibrary.findByRuleId(RULE_TAB_ERROR)
        val pep8Guide = DiagnosticLibrary.findByRuleId(RULE_PEP8_TAB_STYLE)
        val strGuide = DiagnosticLibrary.findByRuleId("syntax_unterminated_string")
        val quickFixTabSize = input.tabSize.coerceIn(2, 8)

        // CPython indentation stacks: standard tab stop = 8, alternate tab stop = 1
        val indentStack = ArrayDeque<Int>().apply { addLast(0) }
        val altIndentStack = ArrayDeque<Int>().apply { addLast(0) }

        var i = 0
        var line = 1
        var atLineStart = true
        var continuedByBackslash = false
        var parenDepth = 0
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
                    if (ch == '\n') {
                        line++
                        atLineStart = true
                    }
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
                val isLogicalLineStart = parenDepth == 0 && !continuedByBackslash
                continuedByBackslash = false

                // Measure leading indentation (spaces, tabs, form feeds)
                val indentStart = i
                var col = 0
                var altCol = 0
                var tabCount = 0
                var hasTab = false
                while (i < n) {
                    val wc = content[i]
                    when (wc) {
                        ' ' -> {
                            col++
                            altCol++
                            i++
                        }
                        '\t' -> {
                            col = ((col / CPYTHON_TAB_SIZE) + 1) * CPYTHON_TAB_SIZE
                            altCol++
                            tabCount++
                            hasTab = true
                            i++
                        }
                        '\u000C' -> {
                            col = 0
                            altCol = 0
                            i++
                        }
                        else -> break
                    }
                }
                val indentEnd = i

                // Skip blank lines and comment-only lines (Python tokenizer ignores their indentation)
                if (i >= n) break
                val firstCodeChar = content[i]
                if (firstCodeChar == '\n') {
                    line++
                    i++
                    atLineStart = true
                    continue
                }
                if (firstCodeChar == '\r') {
                    i++
                    if (i < n && content[i] == '\n') {
                        line++
                        i++
                    }
                    atLineStart = true
                    continue
                }
                if (firstCodeChar == '#') {
                    while (i < n && content[i] != '\n') i++
                    continue
                }

                // Only check indentation on real logical line starts (not continuations)
                if (isLogicalLineStart) {
                    val isTabError = evaluateCPythonTabError(
                        col = col,
                        altCol = altCol,
                        indentStack = indentStack,
                        altIndentStack = altIndentStack
                    )
                    if (isTabError) {
                        out.add(
                            DiagnosticIssue(
                                severity = IssueSeverity.ERROR,
                                fileName = input.fileName,
                                relativePath = input.relativePath,
                                line = line,
                                column = 1,
                                offset = indentStart,
                                endLine = line,
                                endColumn = (indentEnd - indentStart) + 1,
                                endOffset = indentEnd,
                                language = CodeLanguage.PYTHON,
                                stage = DiagnosticStage.SYNTAX_ERROR,
                                ruleId = RULE_TAB_ERROR,
                                guideId = RULE_TAB_ERROR,
                                coverageTag = DiagnosticCoverage.ACTIVE_DETECTOR.raw,
                                titleRo = tabErrorGuide?.titleRo ?: "Indentare inconsistentă (TabError)",
                                titleEn = tabErrorGuide?.titleEn ?: "Inconsistent tabs and spaces (TabError)",
                                originalMessage = "Python.TabError",
                                messageRo = "Amestec inconsistent între TAB și spații la indentarea liniei $line (Python.TabError). Nu există reparare automată sigură.",
                                messageEn = "Inconsistent use of tabs and spaces in indentation on line $line (Python.TabError). No safe automatic fix.",
                                explanationRo = tabErrorGuide?.explanationRo,
                                explanationEn = tabErrorGuide?.explanationEn,
                                quickFix = null
                            )
                        )
                    } else if (hasTab) {
                        val rawIndent = content.substring(indentStart, indentEnd)
                        val replacement = expandLeadingTabsToTabStops(rawIndent, quickFixTabSize)
                        val fix = DiagnosticUtils.buildQuickFix(
                            content = content,
                            contentHash = input.contentHash,
                            id = "fix_py_pep8_tab_$indentStart",
                            labelRo = "Convertește TAB în spații (PEP 8)",
                            labelEn = "Convert TAB indentation to spaces (PEP 8)",
                            descriptionRo = "Înlocuiește $tabCount caracter(e) TAB de la începutul liniei $line cu spații respectând tab stopurile (pas $quickFixTabSize).",
                            descriptionEn = "Expands $tabCount leading TAB character(s) on line $line to spaces respecting tab stops (step $quickFixTabSize).",
                            startOffset = indentStart,
                            endOffset = indentEnd,
                            replacement = replacement
                        )
                        out.add(
                            DiagnosticIssue(
                                severity = IssueSeverity.WARNING,
                                fileName = input.fileName,
                                relativePath = input.relativePath,
                                line = line,
                                column = 1,
                                offset = indentStart,
                                endLine = line,
                                endColumn = (indentEnd - indentStart) + 1,
                                endOffset = indentEnd,
                                language = CodeLanguage.PYTHON,
                                stage = DiagnosticStage.STATIC_WARNING,
                                ruleId = RULE_PEP8_TAB_STYLE,
                                guideId = RULE_PEP8_TAB_STYLE,
                                coverageTag = DiagnosticCoverage.LINT_DIAGNOSTIC.raw,
                                titleRo = pep8Guide?.titleRo ?: "Stil PEP 8: indentare cu TAB",
                                titleEn = pep8Guide?.titleEn ?: "PEP 8 style: TAB indentation",
                                originalMessage = "QODEX.python.pep8-tab-indentation",
                                messageRo = "Indentarea consecventă cu TAB este validă în Python; pentru stilul PEP 8 poți converti taburile în spații.",
                                messageEn = "Consistent TAB indentation is valid Python; convert tabs to spaces to follow PEP 8 style.",
                                explanationRo = pep8Guide?.explanationRo,
                                explanationEn = pep8Guide?.explanationEn,
                                quickFix = fix
                            )
                        )
                    }
                }
                atLineStart = false
                continue
            }

            if (ch == '\n') {
                line++
                atLineStart = true
                i++
                continue
            }
            if (ch == '\\') {
                // Check explicit line continuation: backslash followed by optional spaces/CR and newline
                var k = i + 1
                if (k < n && content[k] == '\r') k++
                if (k < n && content[k] == '\n') {
                    continuedByBackslash = true
                    line++
                    atLineStart = true
                    i = k + 1
                    continue
                }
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
            when (ch) {
                '(', '[', '{' -> parenDepth++
                ')', ']', '}' -> if (parenDepth > 0) parenDepth--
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

    /**
     * Exact CPython `Parser/tokenizer.c` comparison between standard tab stops (8) and
     * alternate tab stops (1). Returns `true` strictly when mixing tabs and spaces creates
     * an ambiguous/inconsistent indentation level (`TabError`).
     */
    private fun evaluateCPythonTabError(
        col: Int,
        altCol: Int,
        indentStack: ArrayDeque<Int>,
        altIndentStack: ArrayDeque<Int>
    ): Boolean {
        val topCol = indentStack.last()
        val topAltCol = altIndentStack.last()
        return when {
            col == topCol -> altCol != topAltCol
            col > topCol -> {
                if (altCol <= topAltCol) {
                    true
                } else {
                    indentStack.addLast(col)
                    altIndentStack.addLast(altCol)
                    false
                }
            }
            else -> {
                // Dedent: pop while current col is strictly less than stack top
                while (indentStack.size > 1 && col < indentStack.last()) {
                    indentStack.removeLast()
                    altIndentStack.removeLast()
                }
                if (col == indentStack.last()) {
                    altCol != altIndentStack.last()
                } else {
                    // Pure unindent mismatch (IndentationError, NOT TabError)
                    false
                }
            }
        }
    }
}
