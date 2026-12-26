package com.example.qodex.engine.diagnostics

import com.example.qodex.engine.DiagnosticCoverage
import com.example.qodex.engine.DiagnosticLibrary
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.DiagnosticIssue
import com.example.qodex.model.DiagnosticStage
import com.example.qodex.model.IssueSeverity

/**
 * Lexer-aware static detector for JavaScript & TypeScript.
 * Handles strings, template literals (with nested ${...}), line/block comments, and regex literals
 * accurately. Never claims to be a full TypeScript compiler (tsc is not bundled in APK).
 */
object JavaScriptStaticDetector : LanguageDiagnosticDetector {

    override val id: String = "js_static_lexer"
    override val supportedLanguages: Set<CodeLanguage> = setOf(CodeLanguage.JAVASCRIPT, CodeLanguage.TYPESCRIPT)

    private val KEYWORDS_ALLOWING_REGEX = setOf(
        "return", "throw", "case", "delete", "void", "typeof", "yield", "await",
        "in", "instanceof", "of", "new", "else", "do"
    )

    override fun detect(input: DiagnosticInput): List<DiagnosticIssue> {
        val content = input.content
        val n = content.length
        val issues = mutableListOf<DiagnosticIssue>()
        val lineIndex = LineIndex(content)

        fun emit(
            ruleId: String,
            identifier: String,
            offset: Int,
            endOffset: Int,
            msgRo: String,
            msgEn: String,
            severity: IssueSeverity = IssueSeverity.ERROR,
            stage: DiagnosticStage = DiagnosticStage.SYNTAX_ERROR
        ) {
            val guide = DiagnosticLibrary.findByRuleId(ruleId)
            val safeOff = offset.coerceIn(0, n)
            val safeEnd = endOffset.coerceIn(safeOff, n)
            val (line, col) = lineIndex.lineAndColumn(safeOff)
            val (endLine, endCol) = lineIndex.lineAndColumn(safeEnd)
            issues.add(
                DiagnosticIssue(
                    severity = severity,
                    fileName = input.fileName,
                    relativePath = input.relativePath,
                    line = line,
                    column = col,
                    offset = safeOff,
                    endLine = endLine,
                    endColumn = endCol,
                    endOffset = safeEnd,
                    language = input.language,
                    stage = stage,
                    ruleId = ruleId,
                    guideId = ruleId,
                    coverageTag = DiagnosticCoverage.ACTIVE_DETECTOR.raw,
                    titleRo = guide?.titleRo ?: msgRo,
                    titleEn = guide?.titleEn ?: msgEn,
                    originalMessage = identifier,
                    messageRo = msgRo,
                    messageEn = msgEn,
                    explanationRo = guide?.explanationRo,
                    explanationEn = guide?.explanationEn
                )
            )
        }

        val bracketStack = ArrayDeque<Pair<Char, Int>>() // ch, offset
        val scopeDecls = ArrayDeque<MutableMap<String, Int>>() // identifier -> first offset
        scopeDecls.addLast(mutableMapOf())

        var i = 0
        var prevSignificantChar: Char? = null
        var prevWord = ""
        var awaitingDeclIdent: String? = null // "let" or "const"
        var templateDepthStack = ArrayDeque<Int>()
        var braceDepth = 0

        fun canStartRegex(): Boolean {
            val prev = prevSignificantChar ?: return true
            if (prev in "([,{;=!?:&|+-*%^~") return true
            if (prev.isLetterOrDigit() || prev == '_' || prev == '$') {
                return prevWord in KEYWORDS_ALLOWING_REGEX
            }
            return false
        }

        while (i < n) {
            val c = content[i]
            val next = if (i + 1 < n) content[i + 1] else '\u0000'

            if (c.isWhitespace()) {
                i++
                continue
            }

            // Line comment
            if (c == '/' && next == '/') {
                i += 2
                while (i < n && content[i] != '\n') i++
                continue
            }

            // Block comment
            if (c == '/' && next == '*') {
                val start = i
                i += 2
                var closed = false
                while (i < n) {
                    if (content[i] == '*' && i + 1 < n && content[i + 1] == '/') {
                        closed = true
                        i += 2
                        break
                    }
                    i++
                }
                if (!closed) {
                    emit(
                        "syntax_unterminated_comment",
                        "QODEX.syntax.unterminated-comment",
                        start,
                        n,
                        "Comentariu bloc '/*' rămas neînchis până la finalul fișierului.",
                        "Block comment '/*' is never closed before end of file."
                    )
                    return issues
                }
                continue
            }

            // Strings
            if (c == '\'' || c == '"') {
                val q = c
                val start = i
                i++
                var esc = false
                var closed = false
                while (i < n) {
                    val sc = content[i]
                    if (esc) {
                        esc = false
                        i++
                        continue
                    }
                    if (sc == '\\') {
                        esc = true
                        i++
                        continue
                    }
                    if (sc == q) {
                        closed = true
                        i++
                        break
                    }
                    if (sc == '\n') {
                        break
                    }
                    i++
                }
                if (!closed) {
                    emit(
                        "syntax_unterminated_string",
                        "QODEX.syntax.unterminated-string",
                        start,
                        i,
                        "Șir de caractere neînchis înainte de sfârșitul liniei.",
                        "Unterminated string literal before end of line."
                    )
                }
                prevSignificantChar = q
                prevWord = ""
                awaitingDeclIdent = null
                continue
            }

            // Template literal
            if (c == '`') {
                val start = i
                i++
                var closed = false
                var esc = false
                while (i < n) {
                    val tc = content[i]
                    if (esc) {
                        esc = false; i++; continue
                    }
                    if (tc == '\\') {
                        esc = true; i++; continue
                    }
                    if (tc == '`') {
                        closed = true; i++; break
                    }
                    if (tc == '$' && i + 1 < n && content[i + 1] == '{') {
                        templateDepthStack.addLast(braceDepth)
                        braceDepth++
                        scopeDecls.addLast(mutableMapOf())
                        bracketStack.addLast('{' to (i + 1))
                        i += 2
                        closed = true // resumed after matching '}'
                        prevSignificantChar = '{'
                        prevWord = ""
                        awaitingDeclIdent = null
                        break
                    }
                    i++
                }
                if (!closed) {
                    emit(
                        "syntax_unterminated_string",
                        "QODEX.syntax.unterminated-string (template literal)",
                        start,
                        n,
                        "Template literal cu backtick '`' rămas neînchis.",
                        "Unterminated template literal (missing '`')."
                    )
                    return issues
                }
                continue
            }

            // Regex literal vs division operator
            if (c == '/' && canStartRegex()) {
                val start = i
                i++
                var inCharClass = false
                var esc = false
                var closed = false
                while (i < n && content[i] != '\n') {
                    val rc = content[i]
                    if (esc) {
                        esc = false; i++; continue
                    }
                    if (rc == '\\') {
                        esc = true; i++; continue
                    }
                    if (rc == '[') inCharClass = true
                    else if (rc == ']') inCharClass = false
                    else if (rc == '/' && !inCharClass) {
                        closed = true
                        i++
                        while (i < n && content[i].isLetter()) i++ // flags
                        break
                    }
                    i++
                }
                if (!closed) {
                    emit(
                        "syntax_unterminated_string",
                        "QODEX.syntax.unterminated-regex",
                        start,
                        i,
                        "Expresie regulată '/.../' neînchisă.",
                        "Unterminated regular expression literal '/.../'."
                    )
                }
                prevSignificantChar = '/'
                prevWord = ""
                awaitingDeclIdent = null
                continue
            }

            // Identifiers & keywords
            if (c.isLetter() || c == '_' || c == '$') {
                val start = i
                while (i < n && (content[i].isLetterOrDigit() || content[i] == '_' || content[i] == '$')) i++
                val word = content.substring(start, i)
                if (awaitingDeclIdent != null && prevSignificantChar != '.') {
                    val currentScope = scopeDecls.last()
                    val first = currentScope[word]
                    if (first != null && word != "as") {
                        emit(
                            "js_duplicate_block_declaration",
                            "QODEX.js.duplicate-block-declaration ('$word')",
                            start,
                            i,
                            "Variabila '$word' este deja declarată cu let/const în acest bloc.",
                            "Identifier '$word' has already been declared with let/const in this block."
                        )
                    } else if (first == null) {
                        currentScope[word] = start
                    }
                    awaitingDeclIdent = null
                } else if (word == "let" || word == "const") {
                    if (prevSignificantChar != '.') {
                        awaitingDeclIdent = word
                    }
                } else {
                    awaitingDeclIdent = null
                }
                prevSignificantChar = content[i - 1]
                prevWord = word
                continue
            }

            // Brackets & scopes
            when (c) {
                '(' -> {
                    bracketStack.addLast('(' to i)
                    awaitingDeclIdent = null
                }
                '[' -> {
                    bracketStack.addLast('[' to i)
                    awaitingDeclIdent = null
                }
                '{' -> {
                    bracketStack.addLast('{' to i)
                    braceDepth++
                    scopeDecls.addLast(mutableMapOf())
                    awaitingDeclIdent = null
                }
                ')', ']', '}' -> {
                    val expected = when (c) {
                        ')' -> '('
                        ']' -> '['
                        else -> '{'
                    }
                    if (bracketStack.isEmpty() || bracketStack.last().first != expected) {
                        emit(
                            "syntax_unmatched_bracket",
                            "QODEX.syntax.unmatched-closing-bracket ('$c')",
                            i,
                            i + 1,
                            "Paranteză de închidere neașteptată '$c'.",
                            "Unexpected closing bracket '$c'."
                        )
                    } else {
                        bracketStack.removeLast()
                        if (c == '}') {
                            if (scopeDecls.size > 1) scopeDecls.removeLast()
                            braceDepth = (braceDepth - 1).coerceAtLeast(0)
                            if (templateDepthStack.isNotEmpty() && braceDepth == templateDepthStack.last()) {
                                templateDepthStack.removeLast()
                                // Resume scanning template tail
                                i++
                                var esc = false
                                var tailClosed = false
                                while (i < n) {
                                    val tc = content[i]
                                    if (esc) { esc = false; i++; continue }
                                    if (tc == '\\') { esc = true; i++; continue }
                                    if (tc == '`') { tailClosed = true; i++; break }
                                    if (tc == '$' && i + 1 < n && content[i + 1] == '{') {
                                        templateDepthStack.addLast(braceDepth)
                                        braceDepth++
                                        scopeDecls.addLast(mutableMapOf())
                                        bracketStack.addLast('{' to (i + 1))
                                        i += 2
                                        tailClosed = true
                                        break
                                    }
                                    i++
                                }
                                if (!tailClosed) {
                                    emit(
                                        "syntax_unterminated_string",
                                        "QODEX.syntax.unterminated-string (template literal)",
                                        i,
                                        n,
                                        "Template literal cu backtick '`' rămas neînchis.",
                                        "Unterminated template literal (missing '`')."
                                    )
                                    return issues
                                }
                                prevSignificantChar = '`'
                                prevWord = ""
                                continue
                            }
                        }
                    }
                    awaitingDeclIdent = null
                }
                else -> {
                    awaitingDeclIdent = null
                }
            }

            prevSignificantChar = c
            prevWord = ""
            i++
        }

        while (bracketStack.isNotEmpty()) {
            val (ch, openOff) = bracketStack.removeLast()
            emit(
                "syntax_unclosed_bracket",
                "QODEX.syntax.unclosed-opening-bracket ('$ch')",
                openOff,
                (openOff + 1).coerceAtMost(n),
                "Paranteză deschisă '$ch' rămasă neînchisă.",
                "Unclosed opening bracket '$ch'."
            )
        }

        return issues
    }
}
