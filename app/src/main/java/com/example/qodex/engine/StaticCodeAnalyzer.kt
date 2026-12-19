package com.example.qodex.engine

import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.DiagnosticIssue
import com.example.qodex.model.IssueSeverity
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

object StaticCodeAnalyzer {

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
                    line = 1,
                    messageRo = "Fișierul este gol.",
                    messageEn = "File is empty."
                )
            )
            return issues
        }

        // JSON structural validation (also run strict RFC 8259 check because Android org.json accepts unquoted strings / double commas)
        if (language == CodeLanguage.JSON) {
            val trimmed = content.trim()
            try {
                if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed)
                findStrictJsonErrorLine(content)?.let { errLine ->
                    issues.add(
                        DiagnosticIssue(
                            severity = IssueSeverity.ERROR,
                            fileName = fileName,
                            relativePath = relativePath,
                            line = errLine,
                            messageRo = "JSON invalid: sintaxă nevalidă la linia $errLine.",
                            messageEn = "Invalid JSON: syntax error on line $errLine."
                        )
                    )
                }
            } catch (e: JSONException) {
                issues.add(
                    DiagnosticIssue(
                        severity = IssueSeverity.ERROR,
                        fileName = fileName,
                        relativePath = relativePath,
                        line = extractJsonErrorLine(e.message, content),
                        messageRo = "JSON invalid: ${e.message ?: "eroare de sintaxă"}",
                        messageEn = "Invalid JSON: ${e.message ?: "syntax error"}"
                    )
                )
            }
        }

        // Bracket balance check (single-pass with persistent state across lines)
        val stack = ArrayDeque<Pair<Char, Int>>()
        scanBracketsSinglePass(content, language, fileName, relativePath, stack, issues)

        val lines = content.split("\n")
        lines.forEachIndexed { index, line ->
            val lineNum = index + 1
            if (language == CodeLanguage.PYTHON && line.startsWith("\t")) {
                issues.add(
                    DiagnosticIssue(
                        severity = IssueSeverity.WARNING,
                        fileName = fileName,
                        relativePath = relativePath,
                        line = lineNum,
                        messageRo = "Indentare cu TAB detectată în Python; se recomandă 4 spații (PEP 8).",
                        messageEn = "TAB indentation detected in Python; 4 spaces recommended (PEP 8)."
                    )
                )
            }

            if (line.contains("TODO", ignoreCase = true) || line.contains("FIXME", ignoreCase = true)) {
                issues.add(
                    DiagnosticIssue(
                        severity = IssueSeverity.INFORMATION,
                        fileName = fileName,
                        relativePath = relativePath,
                        line = lineNum,
                        messageRo = "Marcaj de lucru detectat: ${line.trim().take(72)}",
                        messageEn = "Task marker found: ${line.trim().take(72)}"
                    )
                )
            }
        }

        while (stack.isNotEmpty()) {
            val (ch, lineNum) = stack.removeLast()
            issues.add(
                DiagnosticIssue(
                    severity = IssueSeverity.ERROR,
                    fileName = fileName,
                    relativePath = relativePath,
                    line = lineNum,
                    messageRo = "Paranteză deschisă '$ch' rămasă neînchisă.",
                    messageEn = "Unclosed opening bracket '$ch'."
                )
            )
        }

        return issues
    }

    private fun scanBracketsSinglePass(
        content: String,
        language: CodeLanguage,
        fileName: String,
        relativePath: String,
        stack: ArrayDeque<Pair<Char, Int>>,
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
        val supportsHtmlComment = language == CodeLanguage.HTML
        val supportsPythonTripleQuotes = language == CodeLanguage.PYTHON
        val supportsBacktickTemplate = language == CodeLanguage.JAVASCRIPT || language == CodeLanguage.TYPESCRIPT
        val treatApostropheAsString = language !in setOf(CodeLanguage.HTML, CodeLanguage.CSS, CodeLanguage.TEXT)
        val treatDoubleQuoteAsString = language != CodeLanguage.HTML && language != CodeLanguage.TEXT

        var i = 0
        var lineNum = 1
        val n = content.length
        var inLineComment = false
        var inBlockComment = false
        var inHtmlComment = false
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
                inLineComment = false
                escaped = false
                i++
                continue
            }

            if (inLineComment) {
                i++
                continue
            }

            if (inBlockComment) {
                if (ch == '*' && next == '/') {
                    inBlockComment = false
                    i += 2
                } else {
                    i++
                }
                continue
            }

            if (inHtmlComment) {
                if (ch == '-' && next == '-' && next2 == '>') {
                    inHtmlComment = false
                    i += 3
                } else {
                    i++
                }
                continue
            }

            if (tripleQuoteChar != null) {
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
                if (ch == tripleQuoteChar && next == tripleQuoteChar && next2 == tripleQuoteChar) {
                    tripleQuoteChar = null
                    i += 3
                } else {
                    i++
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
                continue
            }

            if (inTemplateLiteral) {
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
                if (ch == '`') {
                    inTemplateLiteral = false
                    i++
                    continue
                }
                if (ch == '$' && next == '{') {
                    templateReturnStack.addLast(templateExprBraceDepth)
                    templateExprBraceDepth = 1
                    inTemplateLiteral = false
                    i += 2
                    continue
                }
                i++
                continue
            }

            // Detect comment starts
            if (supportsHtmlComment && ch == '<' && next == '!' && next2 == '-' && i + 3 < n && content[i + 3] == '-') {
                inHtmlComment = true
                i += 4
                continue
            }
            if (supportsLineDoubleSlash && ch == '/' && next == '/') {
                inLineComment = true
                i += 2
                continue
            }
            if (supportsSlashComments && ch == '/' && next == '*') {
                inBlockComment = true
                i += 2
                continue
            }
            if (supportsHashComment && ch == '#') {
                inLineComment = true
                i++
                continue
            }

            // Detect string starts
            if (supportsPythonTripleQuotes && (ch == '"' || ch == '\'') && next == ch && next2 == ch) {
                tripleQuoteChar = ch
                i += 3
                continue
            }
            if (treatDoubleQuoteAsString && ch == '"') {
                inDoubleQuote = true
                escaped = false
                i++
                continue
            }
            if (treatApostropheAsString && ch == '\'') {
                inSingleQuote = true
                escaped = false
                i++
                continue
            }
            if (supportsBacktickTemplate && ch == '`') {
                inTemplateLiteral = true
                escaped = false
                i++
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
                        continue
                    }
                }
            }

            when (ch) {
                '(', '[', '{' -> stack.addLast(ch to lineNum)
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
        }
    }

    internal fun extractJsonErrorLine(message: String?, content: String): Int {
        if (message != null) {
            Regex("""\bline\s+(\d+)""", RegexOption.IGNORE_CASE).find(message)
                ?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?.takeIf { it >= 1 }
                ?.let { return it }

            Regex("""(?:at\s+)?character\s+(\d+)""", RegexOption.IGNORE_CASE).find(message)
                ?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?.let { rawCharIndex ->
                    // org.json counts 1-based character index relative to trimmed input
                    val leadingWs = content.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
                    val trimmedLen = content.trimEnd().length - leadingWs
                    val zeroBased = (rawCharIndex - 1).coerceIn(0, trimmedLen.coerceAtLeast(0))
                    val absoluteIdx = (leadingWs + zeroBased).coerceIn(0, content.length)
                    return content.substring(0, absoluteIdx).count { it == '\n' } + 1
                }
        }
        return findStrictJsonErrorLine(content) ?: 1
    }

    /**
     * Minimal strict RFC 8259 JSON scanner returning the 1-based error line, or null when valid.
     */
    internal fun findStrictJsonErrorLine(content: String): Int? {
        var i = 0
        val n = content.length
        var line = 1

        fun skipWs() {
            while (i < n && content[i].isWhitespace()) {
                if (content[i] == '\n') line++
                i++
            }
        }

        fun failLine(): Int = line

        fun parseString(): Boolean {
            if (i >= n || content[i] != '"') return false
            i++
            while (i < n) {
                val c = content[i]
                if (c == '\n') return false
                if (c == '\\') {
                    i += 2
                    continue
                }
                if (c == '"') {
                    i++
                    return true
                }
                i++
            }
            return false
        }

        fun parseLiteral(lit: String): Boolean {
            if (content.startsWith(lit, i)) {
                i += lit.length
                return true
            }
            return false
        }

        fun parseNumber(): Boolean {
            val start = i
            if (i < n && content[i] == '-') i++
            if (i >= n || !content[i].isDigit()) return false
            if (content[i] == '0') i++ else while (i < n && content[i].isDigit()) i++
            if (i < n && content[i] == '.') {
                i++
                if (i >= n || !content[i].isDigit()) return false
                while (i < n && content[i].isDigit()) i++
            }
            if (i < n && (content[i] == 'e' || content[i] == 'E')) {
                i++
                if (i < n && (content[i] == '+' || content[i] == '-')) i++
                if (i >= n || !content[i].isDigit()) return false
                while (i < n && content[i].isDigit()) i++
            }
            return i > start
        }

        fun parseValue(): Boolean {
            skipWs()
            if (i >= n) return false
            when (content[i]) {
                '"' -> return parseString()
                't' -> return parseLiteral("true")
                'f' -> return parseLiteral("false")
                'n' -> return parseLiteral("null")
                '{', '[' -> {
                    val isObj = content[i] == '{'
                    val closer = if (isObj) '}' else ']'
                    i++
                    skipWs()
                    if (i < n && content[i] == closer) {
                        i++
                        return true
                    }
                    while (true) {
                        skipWs()
                        if (isObj) {
                            if (!parseString()) return false
                            skipWs()
                            if (i >= n || content[i] != ':') return false
                            i++
                        }
                        if (!parseValue()) return false
                        skipWs()
                        if (i >= n) return false
                        if (content[i] == closer) {
                            i++
                            return true
                        }
                        if (content[i] != ',') return false
                        i++
                    }
                }
                else -> return parseNumber()
            }
        }

        val ok = parseValue()
        if (!ok) return failLine()
        skipWs()
        return if (i < n) failLine() else null
    }
}
