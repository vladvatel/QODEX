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
            CodeLanguage.CSS -> formatBraceLanguage(source, tabSize)
            else -> formatWhitespace(source, tabSize)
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

    private fun formatBraceLanguage(source: String, tabSize: Int): String {
        val indentUnit = " ".repeat(tabSize.coerceIn(2, 8))
        val lines = source.replace("\r\n", "\n").split("\n")
        val out = StringBuilder()
        var level = 0
        var lastWasBlank = false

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

            val startsWithClosing = trimmed.startsWith("}") || trimmed.startsWith("]")
            if (startsWithClosing && level > 0) {
                level--
            }

            out.append(indentUnit.repeat(level)).append(trimmed).append("\n")

            val openBraces = trimmed.count { it == '{' }
            val closeBraces = trimmed.count { it == '}' }
            val delta = openBraces - closeBraces
            level = (level + delta + if (startsWithClosing) 1 else 0).coerceAtLeast(0)
        }
        return out.toString().trimEnd() + "\n"
    }

    private fun formatWhitespace(source: String, tabSize: Int): String {
        val indentUnit = " ".repeat(tabSize.coerceIn(2, 8))
        val lines = source.replace("\r\n", "\n").split("\n")
        val out = mutableListOf<String>()
        var blankRun = 0
        for (line in lines) {
            val normalized = line.replace("\t", indentUnit).trimEnd()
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
