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

        // JSON structural validation
        if (language == CodeLanguage.JSON) {
            val trimmed = content.trim()
            try {
                if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed)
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

        // Bracket balance check
        val stack = ArrayDeque<Pair<Char, Int>>()
        val lines = content.split("\n")
        lines.forEachIndexed { index, line ->
            val lineNum = index + 1
            var inSingleQuote = false
            var inDoubleQuote = false
            var escaped = false

            for (ch in line) {
                if (escaped) {
                    escaped = false
                    continue
                }
                if (ch == '\\') {
                    escaped = true
                    continue
                }
                if (ch == '\'' && !inDoubleQuote) {
                    inSingleQuote = !inSingleQuote
                    continue
                }
                if (ch == '"' && !inSingleQuote) {
                    inDoubleQuote = !inDoubleQuote
                    continue
                }
                if (inSingleQuote || inDoubleQuote) continue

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
            }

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

    private fun extractJsonErrorLine(message: String?, content: String): Int {
        if (message == null) return 1
        val charMatch = Regex("character\\s+(\\d+)").find(message)
        val charIndex = charMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: return 1
        return content.take(charIndex.coerceAtMost(content.length)).count { it == '\n' } + 1
    }
}
