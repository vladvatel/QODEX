package com.example.qodex.engine

import com.example.qodex.model.CodeLanguage
import org.json.JSONArray
import org.json.JSONObject

object CodeFormatter {

    fun format(source: String, language: CodeLanguage, tabSize: Int): Result<String> = runCatching {
        when (language) {
            CodeLanguage.JSON -> formatJson(source, tabSize)
            CodeLanguage.KOTLIN,
            CodeLanguage.JAVA,
            CodeLanguage.JAVASCRIPT,
            CodeLanguage.TYPESCRIPT,
            CodeLanguage.C,
            CodeLanguage.CPP,
            CodeLanguage.RUST,
            CodeLanguage.PHP,
            CodeLanguage.CSS -> formatBraceLanguage(source, tabSize, language)
            else -> formatWhitespace(source, tabSize, language)
        }
    }

    private fun formatJson(source: String, tabSize: Int): String {
        val trimmed = source.trim()
        if (trimmed.isEmpty()) return ""
        return when {
            trimmed.startsWith("{") -> JSONObject(trimmed).toString(tabSize) + "\n"
            trimmed.startsWith("[") -> JSONArray(trimmed).toString(tabSize) + "\n"
            else -> error("Invalid JSON root token")
        }
    }

    private fun formatBraceLanguage(source: String, tabSize: Int, language: CodeLanguage): String {
        val indentUnit = " ".repeat(tabSize.coerceIn(2, 8))
        val lines = source.replace("\r\n", "\n").split("\n")
        val out = StringBuilder()
        var level = 0
        var lastWasBlank = false
        var inBlockComment = false
        var inDoubleQuote = false
        var inSingleQuote = false
        var inBacktick = false
        val allowLineSlash = language != CodeLanguage.CSS
        val allowHashComment = language == CodeLanguage.PHP
        val allowSingleQuote = true
        val allowBacktick = language == CodeLanguage.JAVASCRIPT || language == CodeLanguage.TYPESCRIPT

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                if (!lastWasBlank && out.isNotEmpty()) {
                    out.append("\n")
                }
                lastWasBlank = true
                continue
            }
            lastWasBlank = false

            val startsWithClosing = !inBlockComment && !inDoubleQuote && !inSingleQuote && !inBacktick &&
                (trimmed.startsWith("}") || trimmed.startsWith("]"))
            if (startsWithClosing && level > 0) {
                level--
            }

            out.append(indentUnit.repeat(level)).append(trimmed).append("\n")

            var openBraces = 0
            var closeBraces = 0
            var escaped = false
            var i = 0
            val len = trimmed.length
            while (i < len) {
                val ch = trimmed[i]
                val next = if (i + 1 < len) trimmed[i + 1] else '\u0000'

                if (inBlockComment) {
                    if (ch == '*' && next == '/') {
                        inBlockComment = false
                        i += 2
                    } else {
                        i++
                    }
                    continue
                }
                if (inDoubleQuote) {
                    if (escaped) escaped = false
                    else if (ch == '\\') escaped = true
                    else if (ch == '"') inDoubleQuote = false
                    i++
                    continue
                }
                if (inSingleQuote) {
                    if (escaped) escaped = false
                    else if (ch == '\\') escaped = true
                    else if (ch == '\'') inSingleQuote = false
                    i++
                    continue
                }
                if (inBacktick) {
                    if (escaped) escaped = false
                    else if (ch == '\\') escaped = true
                    else if (ch == '`') inBacktick = false
                    i++
                    continue
                }

                if (allowLineSlash && ch == '/' && next == '/') break
                if (allowHashComment && ch == '#') break
                if (ch == '/' && next == '*') {
                    inBlockComment = true
                    i += 2
                    continue
                }
                if (ch == '"') {
                    inDoubleQuote = true
                    escaped = false
                    i++
                    continue
                }
                if (allowSingleQuote && ch == '\'') {
                    inSingleQuote = true
                    escaped = false
                    i++
                    continue
                }
                if (allowBacktick && ch == '`') {
                    inBacktick = true
                    escaped = false
                    i++
                    continue
                }

                if (ch == '{') openBraces++
                else if (ch == '}') closeBraces++
                i++
            }

            val delta = openBraces - closeBraces
            level = (level + delta + if (startsWithClosing) 1 else 0).coerceAtLeast(0)
        }
        return out.toString().trimEnd() + "\n"
    }

    private fun formatWhitespace(source: String, tabSize: Int, language: CodeLanguage): String {
        val indentUnit = " ".repeat(tabSize.coerceIn(2, 8))
        val lines = source.replace("\r\n", "\n").split("\n")
        val out = mutableListOf<String>()
        var blankRun = 0
        var inDoubleQuote = false
        var inSingleQuote = false
        var tripleQuoteChar: Char? = null
        val supportsStrings = language != CodeLanguage.TEXT && language != CodeLanguage.HTML

        for (line in lines) {
            val sb = StringBuilder(line.length)
            var escaped = false
            var i = 0
            while (i < line.length) {
                val ch = line[i]
                val next = if (i + 1 < line.length) line[i + 1] else '\u0000'
                val next2 = if (i + 2 < line.length) line[i + 2] else '\u0000'

                if (supportsStrings && tripleQuoteChar != null) {
                    sb.append(ch)
                    if (escaped) {
                        escaped = false
                    } else if (ch == '\\') {
                        escaped = true
                    } else if (ch == tripleQuoteChar && next == tripleQuoteChar && next2 == tripleQuoteChar) {
                        sb.append(next).append(next2)
                        tripleQuoteChar = null
                        i += 2
                    }
                    i++
                    continue
                }
                if (supportsStrings && (inDoubleQuote || inSingleQuote)) {
                    sb.append(ch)
                    if (escaped) escaped = false
                    else if (ch == '\\') escaped = true
                    else if (inDoubleQuote && ch == '"') inDoubleQuote = false
                    else if (inSingleQuote && ch == '\'') inSingleQuote = false
                    i++
                    continue
                }

                if (supportsStrings && language == CodeLanguage.PYTHON && (ch == '"' || ch == '\'') && next == ch && next2 == ch) {
                    tripleQuoteChar = ch
                    sb.append(ch).append(next).append(next2)
                    i += 3
                    continue
                }
                if (supportsStrings && ch == '"') {
                    inDoubleQuote = true
                    escaped = false
                    sb.append(ch)
                } else if (supportsStrings && ch == '\'') {
                    inSingleQuote = true
                    escaped = false
                    sb.append(ch)
                } else if (ch == '\t') {
                    sb.append(indentUnit)
                } else {
                    sb.append(ch)
                }
                i++
            }
            val normalized = sb.toString().trimEnd()
            if (normalized.isEmpty()) {
                blankRun++
                if (blankRun <= 1 && out.isNotEmpty()) {
                    out.add("")
                }
            } else {
                blankRun = 0
                out.add(normalized)
            }
        }
        return out.joinToString("\n").trimEnd() + "\n"
    }
}
