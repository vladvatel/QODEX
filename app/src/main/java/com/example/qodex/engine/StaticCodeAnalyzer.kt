package com.example.qodex.engine

import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.DiagnosticIssue
import com.example.qodex.model.IssueSeverity

internal data class StrictJsonError(
    val ruleId: String,
    val originalIdentifier: String,
    val line: Int,
    val column: Int,
    val offset: Int,
    val messageRo: String,
    val messageEn: String
)

object StaticCodeAnalyzer {

    const val MAX_ANALYZE_BYTES = 512_000

    fun analyze(
        fileName: String,
        relativePath: String,
        content: String,
        language: CodeLanguage
    ): List<DiagnosticIssue> {
        val issues = mutableListOf<DiagnosticIssue>()

        if (content.isBlank()) {
            issues.add(
                DiagnosticIssue(
                    severity = IssueSeverity.INFORMATION,
                    fileName = fileName,
                    relativePath = relativePath,
                    line = null,
                    ruleId = "info_empty_file",
                    originalMessage = "QODEX.info.empty-file",
                    messageRo = "Fișierul este gol.",
                    messageEn = "File is empty."
                )
            )
            return issues
        }

        when (language) {
            CodeLanguage.JSON -> {
                findStrictJsonError(content)?.let { err ->
                    val guide = DiagnosticLibrary.findByRuleId(err.ruleId)
                    issues.add(
                        DiagnosticIssue(
                            severity = IssueSeverity.ERROR,
                            fileName = fileName,
                            relativePath = relativePath,
                            line = err.line,
                            column = err.column,
                            offset = err.offset,
                            ruleId = err.ruleId,
                            originalMessage = err.originalIdentifier,
                            messageRo = err.messageRo,
                            messageEn = err.messageEn,
                            explanationRo = guide?.explanationRo,
                            explanationEn = guide?.explanationEn
                        )
                    )
                }
            }

            CodeLanguage.HTML -> {
                scanHtmlStructuralErrors(content, fileName, relativePath, issues)
            }

            CodeLanguage.CSS -> {
                scanCssBraces(content, fileName, relativePath, issues)
            }

            else -> {
                // Bracket balance check (single-pass skipping strings/comments/template literals)
                val stack = ArrayDeque<Triple<Char, Int, Int>>() // ch, line, col
                scanBracketsSinglePass(content, language, fileName, relativePath, stack, issues)
                while (stack.isNotEmpty()) {
                    val (ch, lineNum, colNum) = stack.removeLast()
                    issues.add(
                        DiagnosticIssue(
                            severity = IssueSeverity.ERROR,
                            fileName = fileName,
                            relativePath = relativePath,
                            line = lineNum,
                            column = colNum,
                            ruleId = "syntax_unclosed_bracket",
                            originalMessage = "QODEX.syntax.unclosed-opening-bracket ('$ch')",
                            messageRo = "Paranteză deschisă '$ch' rămasă neînchisă.",
                            messageEn = "Unclosed opening bracket '$ch'."
                        )
                    )
                }
            }
        }

        // Python leading TAB check (skips triple-quoted strings and comments!)
        if (language == CodeLanguage.PYTHON) {
            scanPythonLeadingTabs(content, fileName, relativePath, issues)
        }

        // Task markers (TODO / FIXME) — informational only
        val lines = content.split("\n")
        lines.forEachIndexed { index, line ->
            if (line.contains("TODO", ignoreCase = true) || line.contains("FIXME", ignoreCase = true)) {
                issues.add(
                    DiagnosticIssue(
                        severity = IssueSeverity.INFORMATION,
                        fileName = fileName,
                        relativePath = relativePath,
                        line = index + 1,
                        ruleId = "info_task_marker",
                        originalMessage = "QODEX.info.task-marker",
                        messageRo = "Marcaj de lucru detectat: ${line.trim().take(72)}",
                        messageEn = "Task marker found: ${line.trim().take(72)}"
                    )
                )
            }
        }

        return issues
    }

    private fun scanPythonLeadingTabs(
        content: String,
        fileName: String,
        relativePath: String,
        issues: MutableList<DiagnosticIssue>
    ) {
        var i = 0
        val n = content.length
        var line = 1
        var atLineStart = true
        var tripleQuote: Char? = null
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
                    // Check line isn't just whitespace or comment
                    var j = i
                    while (j < n && (content[j] == '\t' || content[j] == ' ')) j++
                    if (j < n && content[j] != '\n' && content[j] != '\r' && content[j] != '#') {
                        issues.add(
                            DiagnosticIssue(
                                severity = IssueSeverity.WARNING,
                                fileName = fileName,
                                relativePath = relativePath,
                                line = line,
                                column = 1,
                                offset = i,
                                ruleId = "python_tab_indentation",
                                originalMessage = "Python.TabError",
                                messageRo = "Indentare cu TAB detectată în Python; se recomandă 4 spații (PEP 8).",
                                messageEn = "TAB indentation detected in Python; 4 spaces recommended (PEP 8)."
                            )
                        )
                    }
                    atLineStart = false
                } else if (ch == ' ') {
                    // still scanning leading spaces, keep checking only if tab follows mixed? skip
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
                i += 3
                continue
            }
            if (ch == '"' || ch == '\'') {
                val quote = ch
                i++
                var strEsc = false
                while (i < n && content[i] != '\n') {
                    val sc = content[i]
                    if (strEsc) {
                        strEsc = false
                    } else if (sc == '\\') {
                        strEsc = true
                    } else if (sc == quote) {
                        i++
                        break
                    }
                    i++
                }
                continue
            }
            i++
        }
    }

    private fun scanCssBraces(
        content: String,
        fileName: String,
        relativePath: String,
        issues: MutableList<DiagnosticIssue>
    ) {
        val stack = ArrayDeque<Pair<Int, Int>>() // line, col
        var i = 0
        val n = content.length
        var line = 1
        var col = 1
        var inComment = false
        var quote: Char? = null
        var escaped = false

        while (i < n) {
            val ch = content[i]
            val next = if (i + 1 < n) content[i + 1] else '\u0000'

            if (inComment) {
                if (ch == '*' && next == '/') {
                    inComment = false
                    i += 2
                    col += 2
                } else {
                    if (ch == '\n') {
                        line++
                        col = 1
                    } else col++
                    i++
                }
                continue
            }
            if (quote != null) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == quote) {
                    quote = null
                }
                if (ch == '\n') {
                    line++
                    col = 1
                } else col++
                i++
                continue
            }
            if (ch == '/' && next == '*') {
                inComment = true
                i += 2
                col += 2
                continue
            }
            if (ch == '"' || ch == '\'') {
                quote = ch
                escaped = false
                i++
                col++
                continue
            }
            if (ch == '{') {
                stack.addLast(line to col)
            } else if (ch == '}') {
                if (stack.isEmpty()) {
                    issues.add(
                        DiagnosticIssue(
                            severity = IssueSeverity.ERROR,
                            fileName = fileName,
                            relativePath = relativePath,
                            line = line,
                            column = col,
                            offset = i,
                            ruleId = "css_unmatched_brace",
                            originalMessage = "CSS: Unmatched or missing closing brace in a style rule or nested block",
                            messageRo = "Acoladă CSS '}' suplimentară (fără '{' pereche).",
                            messageEn = "Unexpected closing CSS brace '}' with no matching '{'."
                        )
                    )
                } else {
                    stack.removeLast()
                }
            }
            if (ch == '\n') {
                line++
                col = 1
            } else col++
            i++
        }

        while (stack.isNotEmpty()) {
            val (openLine, openCol) = stack.removeLast()
            issues.add(
                DiagnosticIssue(
                    severity = IssueSeverity.ERROR,
                    fileName = fileName,
                    relativePath = relativePath,
                    line = openLine,
                    column = openCol,
                    ruleId = "css_unmatched_brace",
                    originalMessage = "CSS: Unmatched or missing closing brace in a style rule or nested block",
                    messageRo = "Acoladă CSS '{' rămasă neînchisă.",
                    messageEn = "Unclosed opening CSS brace '{'."
                )
            )
        }
    }

    private fun scanHtmlStructuralErrors(
        content: String,
        fileName: String,
        relativePath: String,
        issues: MutableList<DiagnosticIssue>
    ) {
        var i = 0
        val n = content.length
        var line = 1
        var col = 1

        fun advance(count: Int = 1) {
            repeat(count) {
                if (i < n) {
                    if (content[i] == '\n') {
                        line++
                        col = 1
                    } else {
                        col++
                    }
                    i++
                }
            }
        }

        while (i < n) {
            val ch = content[i]
            if (ch != '<') {
                advance()
                continue
            }

            val tagStartLine = line
            val tagStartCol = col
            val tagStartOffset = i

            // HTML Comment
            if (content.startsWith("<!--", i)) {
                if (content.startsWith("<!-->", i) || content.startsWith("<!--->", i)) {
                    issues.add(
                        DiagnosticIssue(
                            severity = IssueSeverity.ERROR,
                            fileName = fileName,
                            relativePath = relativePath,
                            line = tagStartLine,
                            column = tagStartCol,
                            offset = tagStartOffset,
                            ruleId = "html_abrupt_empty_comment",
                            originalMessage = "HTML.abrupt-closing-of-empty-comment",
                            messageRo = "Comentariu HTML gol închis abrupt (<!-->).",
                            messageEn = "Abrupt closing of empty HTML comment (<!-->)."
                        )
                    )
                    advance(if (content.startsWith("<!-->", i)) 5 else 6)
                    continue
                }
                advance(4)
                val closeIdx = content.indexOf("-->", i)
                if (closeIdx == -1) {
                    issues.add(
                        DiagnosticIssue(
                            severity = IssueSeverity.ERROR,
                            fileName = fileName,
                            relativePath = relativePath,
                            line = tagStartLine,
                            column = tagStartCol,
                            offset = tagStartOffset,
                            ruleId = "html_eof_in_comment",
                            originalMessage = "HTML.eof-in-comment",
                            messageRo = "Comentariu HTML neînchis înainte de finalul fișierului.",
                            messageEn = "HTML comment was not closed before end of file."
                        )
                    )
                    return
                }
                advance((closeIdx + 3) - i)
                continue
            }

            // Doctype / declarations
            if (content.startsWith("<!", i) || content.startsWith("<?", i)) {
                val closeIdx = content.indexOf('>', i)
                if (closeIdx == -1) {
                    issues.add(
                        DiagnosticIssue(
                            severity = IssueSeverity.ERROR,
                            fileName = fileName,
                            relativePath = relativePath,
                            line = tagStartLine,
                            column = tagStartCol,
                            offset = tagStartOffset,
                            ruleId = "html_eof_in_tag",
                            originalMessage = "HTML.eof-in-tag",
                            messageRo = "Declarație HTML neînchisă la finalul fișierului.",
                            messageEn = "Unclosed HTML declaration at end of file."
                        )
                    )
                    return
                }
                advance((closeIdx + 1) - i)
                continue
            }

            // Skip raw text inside <script> or <style> after parsing start tag
            val isClosing = i + 1 < n && content[i + 1] == '/'
            if (isClosing) {
                advance(2)
            } else {
                advance(1)
            }

            // Must start with ASCII letter for a real HTML tag (otherwise treat '<' as text, e.g. "a < b")
            if (i >= n || !content[i].isLetter()) {
                continue
            }

            val nameStart = i
            while (i < n && (content[i].isLetterOrDigit() || content[i] == '-' || content[i] == ':' || content[i] == '_')) {
                advance()
            }
            val tagName = content.substring(nameStart, i).lowercase()

            // Parse attributes / content until unquoted '>'
            val seenAttrs = mutableSetOf<String>()
            var hasClosingAttr = false
            var sawTrailingSolidus = false
            var closed = false

            while (i < n) {
                while (i < n && content[i].isWhitespace()) advance()
                if (i >= n) break
                val c = content[i]
                if (c == '>') {
                    closed = true
                    advance()
                    break
                }
                if (c == '/') {
                    if (isClosing) sawTrailingSolidus = true
                    advance()
                    continue
                }
                // Attribute name
                val attrStartLine = line
                val attrStartCol = col
                val attrStartOffset = i
                while (i < n && !content[i].isWhitespace() && content[i] != '=' && content[i] != '>' && content[i] != '/') {
                    advance()
                }
                val attrName = content.substring(attrStartOffset, i).lowercase()
                if (attrName.isEmpty()) {
                    advance()
                    continue
                }
                if (isClosing) {
                    hasClosingAttr = true
                } else if (!seenAttrs.add(attrName)) {
                    issues.add(
                        DiagnosticIssue(
                            severity = IssueSeverity.WARNING,
                            fileName = fileName,
                            relativePath = relativePath,
                            line = attrStartLine,
                            column = attrStartCol,
                            offset = attrStartOffset,
                            ruleId = "html_duplicate_attribute",
                            originalMessage = "HTML.duplicate-attribute ('$attrName')",
                            messageRo = "Atribut HTML duplicat '$attrName' pe eticheta <$tagName>.",
                            messageEn = "Duplicate HTML attribute '$attrName' on <$tagName>."
                        )
                    )
                }

                while (i < n && content[i].isWhitespace()) advance()
                if (i < n && content[i] == '=') {
                    val eqLine = line
                    val eqCol = col
                    val eqOffset = i
                    advance()
                    while (i < n && content[i].isWhitespace()) advance()
                    if (i >= n || content[i] == '>') {
                        issues.add(
                            DiagnosticIssue(
                                severity = IssueSeverity.ERROR,
                                fileName = fileName,
                                relativePath = relativePath,
                                line = eqLine,
                                column = eqCol,
                                offset = eqOffset,
                                ruleId = "html_missing_attribute_value",
                                originalMessage = "HTML.missing-attribute-value ('$attrName')",
                                messageRo = "Lipsește valoarea atributului '$attrName' după '='.",
                                messageEn = "Missing value for attribute '$attrName' after '='."
                            )
                        )
                    } else if (content[i] == '"' || content[i] == '\'') {
                        val q = content[i]
                        advance()
                        while (i < n && content[i] != q) advance()
                        if (i < n && content[i] == q) advance()
                    } else {
                        while (i < n && !content[i].isWhitespace() && content[i] != '>') advance()
                    }
                }
            }

            if (!closed) {
                issues.add(
                    DiagnosticIssue(
                        severity = IssueSeverity.ERROR,
                        fileName = fileName,
                        relativePath = relativePath,
                        line = tagStartLine,
                        column = tagStartCol,
                        offset = tagStartOffset,
                        ruleId = "html_eof_in_tag",
                        originalMessage = "HTML.eof-in-tag ('<$tagName')",
                        messageRo = "Etichetă HTML <$tagName> neînchisă înainte de finalul fișierului.",
                        messageEn = "Unclosed HTML tag <$tagName> at end of file."
                    )
                )
                return
            }

            if (isClosing && hasClosingAttr) {
                issues.add(
                    DiagnosticIssue(
                        severity = IssueSeverity.ERROR,
                        fileName = fileName,
                        relativePath = relativePath,
                        line = tagStartLine,
                        column = tagStartCol,
                        offset = tagStartOffset,
                        ruleId = "html_end_tag_with_attributes",
                        originalMessage = "HTML.end-tag-with-attributes ('</$tagName>')",
                        messageRo = "Eticheta de închidere </$tagName> nu trebuie să conțină atribute.",
                        messageEn = "Closing tag </$tagName> must not contain attributes."
                    )
                )
            }
            if (isClosing && sawTrailingSolidus) {
                issues.add(
                    DiagnosticIssue(
                        severity = IssueSeverity.ERROR,
                        fileName = fileName,
                        relativePath = relativePath,
                        line = tagStartLine,
                        column = tagStartCol,
                        offset = tagStartOffset,
                        ruleId = "html_end_tag_trailing_solidus",
                        originalMessage = "HTML.end-tag-with-trailing-solidus ('</$tagName/>')",
                        messageRo = "Eticheta de închidere </$tagName/> are '/' suplimentar la final.",
                        messageEn = "Closing tag </$tagName/> contains an unexpected trailing '/'."
                    )
                )
            }

            // Skip raw content inside <script> or <style> so JS/CSS comparisons don't trigger HTML errors
            if (!isClosing && (tagName == "script" || tagName == "style")) {
                val endPattern = "</$tagName"
                val endIdx = content.indexOf(endPattern, i, ignoreCase = true)
                if (endIdx == -1) return
                advance(endIdx - i)
            }
        }
    }

    private fun scanBracketsSinglePass(
        content: String,
        language: CodeLanguage,
        fileName: String,
        relativePath: String,
        stack: ArrayDeque<Triple<Char, Int, Int>>,
        issues: MutableList<DiagnosticIssue>
    ) {
        val supportsSlashComments = language in setOf(
            CodeLanguage.C, CodeLanguage.CPP, CodeLanguage.JAVA, CodeLanguage.KOTLIN,
            CodeLanguage.JAVASCRIPT, CodeLanguage.TYPESCRIPT, CodeLanguage.RUST,
            CodeLanguage.PHP, CodeLanguage.CSS
        )
        val supportsLineDoubleSlash = supportsSlashComments && language != CodeLanguage.CSS
        val supportsHashComment = language in setOf(
            CodeLanguage.PYTHON, CodeLanguage.RUBY, CodeLanguage.PERL, CodeLanguage.PHP
        )
        val supportsPythonTripleQuotes = language == CodeLanguage.PYTHON
        val supportsBacktickTemplate = language == CodeLanguage.JAVASCRIPT || language == CodeLanguage.TYPESCRIPT
        val treatApostropheAsString = language !in setOf(CodeLanguage.HTML, CodeLanguage.CSS, CodeLanguage.TEXT)
        val treatDoubleQuoteAsString = language != CodeLanguage.HTML && language != CodeLanguage.TEXT

        var i = 0
        var lineNum = 1
        var colNum = 1
        val n = content.length
        var inLineComment = false
        var inBlockComment = false
        var inSingleQuote = false
        var inDoubleQuote = false
        var tripleQuoteChar: Char? = null
        var inTemplateLiteral = false
        var templateExprBraceDepth = 0
        val templateReturnStack = ArrayDeque<Int>()
        var escaped = false

        while (i < n) {
            val ch = content[i]
            val next = if (i + 1 < n) content[i + 1] else '\u0000'
            val next2 = if (i + 2 < n) content[i + 2] else '\u0000'

            if (ch == '\n') {
                lineNum++
                colNum = 1
                inLineComment = false
                escaped = false
                i++
                continue
            }

            if (inLineComment) {
                i++
                colNum++
                continue
            }

            if (inBlockComment) {
                if (ch == '*' && next == '/') {
                    inBlockComment = false
                    i += 2
                    colNum += 2
                } else {
                    i++
                    colNum++
                }
                continue
            }

            if (tripleQuoteChar != null) {
                if (escaped) {
                    escaped = false
                    i++
                    colNum++
                    continue
                }
                if (ch == '\\') {
                    escaped = true
                    i++
                    colNum++
                    continue
                }
                if (ch == tripleQuoteChar && next == tripleQuoteChar && next2 == tripleQuoteChar) {
                    tripleQuoteChar = null
                    i += 3
                    colNum += 3
                } else {
                    i++
                    colNum++
                }
                continue
            }

            if (inSingleQuote) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '\'') {
                    inSingleQuote = false
                }
                i++
                colNum++
                continue
            }

            if (inDoubleQuote) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inDoubleQuote = false
                }
                i++
                colNum++
                continue
            }

            if (inTemplateLiteral) {
                if (escaped) {
                    escaped = false
                    i++
                    colNum++
                    continue
                }
                if (ch == '\\') {
                    escaped = true
                    i++
                    colNum++
                    continue
                }
                if (ch == '`') {
                    inTemplateLiteral = false
                    i++
                    colNum++
                    continue
                }
                if (ch == '$' && next == '{') {
                    templateReturnStack.addLast(templateExprBraceDepth)
                    templateExprBraceDepth = 1
                    inTemplateLiteral = false
                    i += 2
                    colNum += 2
                    continue
                }
                i++
                colNum++
                continue
            }

            // Detect comment starts
            if (supportsLineDoubleSlash && ch == '/' && next == '/') {
                inLineComment = true
                i += 2
                colNum += 2
                continue
            }
            if (supportsSlashComments && ch == '/' && next == '*') {
                inBlockComment = true
                i += 2
                colNum += 2
                continue
            }
            if (supportsHashComment && ch == '#') {
                inLineComment = true
                i++
                colNum++
                continue
            }

            // Detect string starts
            if (supportsPythonTripleQuotes && (ch == '"' || ch == '\'') && next == ch && next2 == ch) {
                tripleQuoteChar = ch
                i += 3
                colNum += 3
                continue
            }
            if (treatDoubleQuoteAsString && ch == '"') {
                inDoubleQuote = true
                escaped = false
                i++
                colNum++
                continue
            }
            if (treatApostropheAsString && ch == '\'') {
                inSingleQuote = true
                escaped = false
                i++
                colNum++
                continue
            }
            if (supportsBacktickTemplate && ch == '`') {
                inTemplateLiteral = true
                escaped = false
                i++
                colNum++
                continue
            }

            // Track JS/TS template expression `${ ... }`
            if (templateExprBraceDepth > 0) {
                if (ch == '{') {
                    templateExprBraceDepth++
                } else if (ch == '}') {
                    templateExprBraceDepth--
                    if (templateExprBraceDepth == 0) {
                        templateExprBraceDepth = if (templateReturnStack.isNotEmpty()) templateReturnStack.removeLast() else 0
                        inTemplateLiteral = true
                        i++
                        colNum++
                        continue
                    }
                }
            }

            when (ch) {
                '(', '[', '{' -> stack.addLast(Triple(ch, lineNum, colNum))
                ')', ']', '}' -> {
                    val expected = when (ch) {
                        ')' -> '('
                        ']' -> '['
                        else -> '{'
                    }
                    if (stack.isEmpty() || stack.last().first != expected) {
                        issues.add(
                            DiagnosticIssue(
                                severity = IssueSeverity.ERROR,
                                fileName = fileName,
                                relativePath = relativePath,
                                line = lineNum,
                                column = colNum,
                                offset = i,
                                ruleId = "syntax_unmatched_bracket",
                                originalMessage = "QODEX.syntax.unmatched-closing-bracket ('$ch')",
                                messageRo = "Paranteză de închidere neașteptată '$ch'.",
                                messageEn = "Unexpected closing bracket '$ch'."
                            )
                        )
                    } else {
                        stack.removeLast()
                    }
                }
            }
            i++
            colNum++
        }
    }

    internal fun findStrictJsonErrorLine(content: String): Int? =
        findStrictJsonError(content)?.line

    /**
     * Strict RFC 8259 JSON scanner covering all 16 cataloged JSON grammar error conditions
     * with exact line, column, character offset, and catalog ruleId.
     */
    internal fun findStrictJsonError(content: String): StrictJsonError? {
        var i = 0
        val n = content.length
        var line = 1
        var col = 1
        var recordedError: StrictJsonError? = null

        fun fail(
            ruleId: String,
            identifier: String,
            msgRo: String,
            msgEn: String,
            errLine: Int = line,
            errCol: Int = col,
            errOffset: Int = i
        ): Boolean {
            if (recordedError == null) {
                recordedError = StrictJsonError(ruleId, identifier, errLine, errCol, errOffset, msgRo, msgEn)
            }
            return false
        }

        fun advance() {
            if (i < n) {
                if (content[i] == '\n') {
                    line++
                    col = 1
                } else {
                    col++
                }
                i++
            }
        }

        fun skipWs() {
            while (i < n && (content[i] == ' ' || content[i] == '\t' || content[i] == '\n' || content[i] == '\r')) {
                advance()
            }
        }

        fun isHexDigit(c: Char): Boolean =
            c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F'

        fun parseString(isMemberKey: Boolean = false): Boolean {
            if (i >= n || content[i] != '"') {
                return if (isMemberKey) {
                    fail(
                        "json_member_name_unquoted",
                        "JSON: Object member name is not a double-quoted JSON string",
                        "Cheia obiectului JSON trebuie încadrată în ghilimele duble (\").",
                        "JSON object member name must be a double-quoted string."
                    )
                } else {
                    fail(
                        "json_missing_value",
                        "JSON: Missing value after a colon or array/object separator",
                        "Lipsește o valoare JSON validă.",
                        "Missing valid JSON value."
                    )
                }
            }
            val startLine = line
            val startCol = col
            val startOffset = i
            advance() // skip opening '"'
            while (i < n) {
                val c = content[i]
                if (c.code < 0x20) {
                    if (c == '\n' || c == '\r') {
                        return fail(
                            "json_unterminated_string",
                            "JSON: Unterminated JSON string",
                            "Șir JSON neînchis înainte de sfârșitul liniei.",
                            "Unterminated JSON string before end of line.",
                            startLine,
                            startCol,
                            startOffset
                        )
                    }
                    return fail(
                        "json_unescaped_control_char",
                        "JSON: Unescaped control character inside a JSON string",
                        "Caracter de control neescapat (cod ${c.code}) în interiorul șirului JSON.",
                        "Unescaped control character (code ${c.code}) inside JSON string."
                    )
                }
                if (c == '\\') {
                    val escLine = line
                    val escCol = col
                    val escOffset = i
                    advance()
                    if (i >= n) {
                        return fail(
                            "json_unterminated_string",
                            "JSON: Unterminated JSON string",
                            "Șir JSON neînchis după '\\'.",
                            "Unterminated JSON string after '\\'.",
                            startLine,
                            startCol,
                            startOffset
                        )
                    }
                    val esc = content[i]
                    if (esc == 'u') {
                        advance()
                        repeat(4) {
                            if (i >= n || !isHexDigit(content[i])) {
                                return fail(
                                    "json_invalid_escape",
                                    "JSON: Invalid JSON escape sequence",
                                    "Secvență Unicode escape '\\uXXXX' invalidă în șir JSON.",
                                    "Invalid Unicode escape sequence '\\uXXXX' in JSON string.",
                                    escLine,
                                    escCol,
                                    escOffset
                                )
                            }
                            advance()
                        }
                    } else if (esc in charArrayOf('"', '\\', '/', 'b', 'f', 'n', 'r', 't')) {
                        advance()
                    } else {
                        return fail(
                            "json_invalid_escape",
                            "JSON: Invalid JSON escape sequence",
                            "Secvență escape invalidă '\\$esc' în șir JSON.",
                            "Invalid escape sequence '\\$esc' in JSON string.",
                            escLine,
                            escCol,
                            escOffset
                        )
                    }
                    continue
                }
                if (c == '"') {
                    advance()
                    return true
                }
                advance()
            }
            return fail(
                "json_unterminated_string",
                "JSON: Unterminated JSON string",
                "Șir JSON neînchis la finalul fișierului.",
                "Unterminated JSON string at end of file.",
                startLine,
                startCol,
                startOffset
            )
        }

        fun parseLiteral(expected: String): Boolean {
            val l = line
            val c = col
            val off = i
            if (content.startsWith(expected, i)) {
                val endIdx = i + expected.length
                val nextOk = endIdx >= n || content[endIdx].isWhitespace() || content[endIdx] in charArrayOf(',', '}', ']')
                if (nextOk) {
                    repeat(expected.length) { advance() }
                    return true
                }
            }
            return fail(
                "json_invalid_literal",
                "JSON: Invalid literal in place of true, false, or null",
                "Literal JSON invalid; se aștepta true, false sau null.",
                "Invalid JSON literal; expected true, false, or null.",
                l,
                c,
                off
            )
        }

        fun parseNumber(): Boolean {
            if (i < n && content[i] == '-') {
                advance()
                if (i >= n || !content[i].isDigit()) {
                    return fail(
                        "json_minus_without_digit",
                        "JSON: Minus sign not followed by an integer digit",
                        "Semnul '-' nu este urmat de o cifră în numărul JSON.",
                        "Minus sign is not followed by an integer digit."
                    )
                }
            }
            if (i >= n || !content[i].isDigit()) {
                return fail(
                    "json_missing_value",
                    "JSON: Missing value after a colon or array/object separator",
                    "Lipsește o valoare JSON validă.",
                    "Missing valid JSON value."
                )
            }
            if (content[i] == '0') {
                val zeroLine = line
                val zeroCol = col
                val zeroOffset = i
                advance()
                if (i < n && content[i].isDigit()) {
                    return fail(
                        "json_leading_zero_number",
                        "JSON: Invalid number with a leading zero",
                        "Număr JSON invalid: zerourile la început nu sunt permise.",
                        "Invalid JSON number: leading zeros are not permitted.",
                        zeroLine,
                        zeroCol,
                        zeroOffset
                    )
                }
            } else {
                while (i < n && content[i].isDigit()) advance()
            }
            if (i < n && content[i] == '.') {
                advance()
                if (i >= n || !content[i].isDigit()) {
                    return fail(
                        "json_fraction_missing_digits",
                        "JSON: Decimal point not followed by one or more digits",
                        "Punctul zecimal '.' trebuie urmat de cel puțin o cifră.",
                        "Decimal point '.' must be followed by at least one digit."
                    )
                }
                while (i < n && content[i].isDigit()) advance()
            }
            if (i < n && (content[i] == 'e' || content[i] == 'E')) {
                advance()
                if (i < n && (content[i] == '+' || content[i] == '-')) advance()
                if (i >= n || !content[i].isDigit()) {
                    return fail(
                        "json_exponent_missing_digits",
                        "JSON: Exponent marker not followed by one or more digits (optional sign permitted)",
                        "Exponentul trebuie urmat de cel puțin o cifră.",
                        "Exponent marker must be followed by at least one digit."
                    )
                }
                while (i < n && content[i].isDigit()) advance()
            }
            return true
        }

        fun parseValue(): Boolean {
            skipWs()
            if (i >= n) {
                return fail(
                    "json_missing_value",
                    "JSON: Missing value after a colon or array/object separator",
                    "Lipsește o valoare JSON validă.",
                    "Missing valid JSON value."
                )
            }
            when (val c = content[i]) {
                '"' -> return parseString(isMemberKey = false)
                't' -> return parseLiteral("true")
                'f' -> return parseLiteral("false")
                'n' -> return parseLiteral("null")
                '{' -> {
                    advance()
                    skipWs()
                    if (i < n && content[i] == '}') {
                        advance()
                        return true
                    }
                    while (true) {
                        skipWs()
                        if (i >= n) {
                            return fail(
                                "json_missing_value",
                                "JSON: Missing value after a colon or array/object separator",
                                "Obiect JSON neînchis (lipsește '}').",
                                "Unclosed JSON object (missing '}')."
                            )
                        }
                        if (!parseString(isMemberKey = true)) return false
                        skipWs()
                        if (i >= n || content[i] != ':') {
                            return fail(
                                "json_missing_colon",
                                "JSON: Colon missing between an object member name and its value",
                                "Lipsește ':' între cheia și valoarea obiectului JSON.",
                                "Missing ':' between JSON object key and value."
                            )
                        }
                        advance()
                        if (!parseValue()) return false
                        skipWs()
                        if (i >= n) {
                            return fail(
                                "json_missing_value",
                                "JSON: Missing value after a colon or array/object separator",
                                "Obiect JSON neînchis (lipsește '}').",
                                "Unclosed JSON object (missing '}')."
                            )
                        }
                        if (content[i] == '}') {
                            advance()
                            return true
                        }
                        if (content[i] != ',') {
                            return fail(
                                "json_missing_comma_object",
                                "JSON: Comma missing between object members",
                                "Lipsește virgula ',' între membrii obiectului JSON.",
                                "Missing comma ',' between JSON object members."
                            )
                        }
                        val commaLine = line
                        val commaCol = col
                        val commaOffset = i
                        advance()
                        skipWs()
                        if (i < n && content[i] == '}') {
                            return fail(
                                "json_trailing_comma_object",
                                "JSON: Trailing comma before a closing object brace",
                                "Virgulă finală nepermisă înainte de '}' în JSON.",
                                "Trailing comma before closing '}' is not allowed in JSON.",
                                commaLine,
                                commaCol,
                                commaOffset
                            )
                        }
                    }
                }
                '[' -> {
                    advance()
                    skipWs()
                    if (i < n && content[i] == ']') {
                        advance()
                        return true
                    }
                    while (true) {
                        if (!parseValue()) return false
                        skipWs()
                        if (i >= n) {
                            return fail(
                                "json_missing_value",
                                "JSON: Missing value after a colon or array/object separator",
                                "Array JSON neînchis (lipsește ']').",
                                "Unclosed JSON array (missing ']')."
                            )
                        }
                        if (content[i] == ']') {
                            advance()
                            return true
                        }
                        if (content[i] != ',') {
                            return fail(
                                "json_missing_comma_array",
                                "JSON: Comma missing between array elements",
                                "Lipsește virgula ',' între elementele listei JSON.",
                                "Missing comma ',' between JSON array elements."
                            )
                        }
                        val commaLine = line
                        val commaCol = col
                        val commaOffset = i
                        advance()
                        skipWs()
                        if (i < n && content[i] == ']') {
                            return fail(
                                "json_trailing_comma_array",
                                "JSON: Trailing comma before a closing array bracket",
                                "Virgulă finală nepermisă înainte de ']' în JSON.",
                                "Trailing comma before closing ']' is not allowed in JSON.",
                                commaLine,
                                commaCol,
                                commaOffset
                            )
                        }
                    }
                }
                else -> {
                    if (c == '-' || c.isDigit()) {
                        return parseNumber()
                    } else if (c.isLetter()) {
                        return fail(
                            "json_invalid_literal",
                            "JSON: Invalid literal in place of true, false, or null",
                            "Literal JSON invalid '$c...'; se aștepta true, false sau null.",
                            "Invalid JSON literal starting with '$c'; expected true, false, or null."
                        )
                    } else {
                        return fail(
                            "json_missing_value",
                            "JSON: Missing value after a colon or array/object separator",
                            "Valoare JSON lipsă sau caracter neașteptat '$c'.",
                            "Missing JSON value or unexpected character '$c'."
                        )
                    }
                }
            }
            return false
        }

        val ok = parseValue()
        if (!ok) return recordedError
        skipWs()
        if (i < n) {
            return StrictJsonError(
                ruleId = "json_trailing_content",
                originalIdentifier = "JSON: Non-whitespace content after the top-level JSON value",
                line = line,
                column = col,
                offset = i,
                messageRo = "Conținut neașteptat după valoarea JSON principală.",
                messageEn = "Unexpected non-whitespace content after top-level JSON value."
            )
        }
        return null
    }
}
