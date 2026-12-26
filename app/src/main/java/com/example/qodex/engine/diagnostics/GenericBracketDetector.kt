package com.example.qodex.engine.diagnostics

import com.example.qodex.engine.DiagnosticCoverage
import com.example.qodex.engine.DiagnosticLibrary
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.DiagnosticIssue
import com.example.qodex.model.DiagnosticStage
import com.example.qodex.model.IssueSeverity

/**
 * Lexer-aware bracket balance checker used honestly for languages without a bundled compiler
 * (C, C++, Java, Kotlin, Rust, PHP, Perl, Ruby, Text).
 */
object GenericBracketDetector : LanguageDiagnosticDetector {

    override val id: String = "generic_bracket_lexer"
    override val supportedLanguages: Set<CodeLanguage> = setOf(
        CodeLanguage.C,
        CodeLanguage.CPP,
        CodeLanguage.JAVA,
        CodeLanguage.KOTLIN,
        CodeLanguage.RUST,
        CodeLanguage.PHP,
        CodeLanguage.PERL,
        CodeLanguage.RUBY,
        CodeLanguage.TEXT
    )

    override fun detect(input: DiagnosticInput): List<DiagnosticIssue> = scanBrackets(input)

    fun scanBrackets(input: DiagnosticInput): List<DiagnosticIssue> {
        val content = input.content
        val language = input.language
        val issues = mutableListOf<DiagnosticIssue>()
        val unmatchedGuide = DiagnosticLibrary.findByRuleId("syntax_unmatched_bracket")
        val unclosedGuide = DiagnosticLibrary.findByRuleId("syntax_unclosed_bracket")
        val commentGuide = DiagnosticLibrary.findByRuleId("syntax_unterminated_comment")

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

        val stack = ArrayDeque<Triple<Char, Int, Int>>() // ch, line, col
        var i = 0
        var lineNum = 1
        var colNum = 1
        val n = content.length
        var inLineComment = false
        var inBlockComment = false
        var blockCommentLine = 1
        var blockCommentCol = 1
        var blockCommentOffset = 0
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
                i++; colNum++; continue
            }

            if (inBlockComment) {
                if (ch == '*' && next == '/') {
                    inBlockComment = false
                    i += 2; colNum += 2
                } else {
                    i++; colNum++
                }
                continue
            }

            if (tripleQuoteChar != null) {
                if (escaped) {
                    escaped = false; i++; colNum++; continue
                }
                if (ch == '\\') {
                    escaped = true; i++; colNum++; continue
                }
                if (ch == tripleQuoteChar && next == tripleQuoteChar && next2 == tripleQuoteChar) {
                    tripleQuoteChar = null
                    i += 3; colNum += 3
                } else {
                    i++; colNum++
                }
                continue
            }

            if (inSingleQuote) {
                if (escaped) escaped = false
                else if (ch == '\\') escaped = true
                else if (ch == '\'') inSingleQuote = false
                i++; colNum++; continue
            }

            if (inDoubleQuote) {
                if (escaped) escaped = false
                else if (ch == '\\') escaped = true
                else if (ch == '"') inDoubleQuote = false
                i++; colNum++; continue
            }

            if (inTemplateLiteral) {
                if (escaped) {
                    escaped = false; i++; colNum++; continue
                }
                if (ch == '\\') {
                    escaped = true; i++; colNum++; continue
                }
                if (ch == '`') {
                    inTemplateLiteral = false; i++; colNum++; continue
                }
                if (ch == '$' && next == '{') {
                    templateReturnStack.addLast(templateExprBraceDepth)
                    templateExprBraceDepth = 1
                    inTemplateLiteral = false
                    i += 2; colNum += 2; continue
                }
                i++; colNum++; continue
            }

            if (supportsLineDoubleSlash && ch == '/' && next == '/') {
                inLineComment = true; i += 2; colNum += 2; continue
            }
            if (supportsSlashComments && ch == '/' && next == '*') {
                inBlockComment = true
                blockCommentLine = lineNum
                blockCommentCol = colNum
                blockCommentOffset = i
                i += 2; colNum += 2; continue
            }
            if (supportsHashComment && ch == '#') {
                inLineComment = true; i++; colNum++; continue
            }

            if (supportsPythonTripleQuotes && (ch == '"' || ch == '\'') && next == ch && next2 == ch) {
                tripleQuoteChar = ch; i += 3; colNum += 3; continue
            }
            if (treatDoubleQuoteAsString && ch == '"') {
                inDoubleQuote = true; escaped = false; i++; colNum++; continue
            }
            if (treatApostropheAsString && ch == '\'') {
                inSingleQuote = true; escaped = false; i++; colNum++; continue
            }
            if (supportsBacktickTemplate && ch == '`') {
                inTemplateLiteral = true; escaped = false; i++; colNum++; continue
            }

            if (templateExprBraceDepth > 0) {
                if (ch == '{') {
                    templateExprBraceDepth++
                } else if (ch == '}') {
                    templateExprBraceDepth--
                    if (templateExprBraceDepth == 0) {
                        templateExprBraceDepth = if (templateReturnStack.isNotEmpty()) templateReturnStack.removeLast() else 0
                        inTemplateLiteral = true
                        i++; colNum++; continue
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
                                fileName = input.fileName,
                                relativePath = input.relativePath,
                                line = lineNum,
                                column = colNum,
                                offset = i,
                                language = language,
                                stage = DiagnosticStage.SYNTAX_ERROR,
                                ruleId = "syntax_unmatched_bracket",
                                guideId = "syntax_unmatched_bracket",
                                coverageTag = DiagnosticCoverage.ACTIVE_DETECTOR.raw,
                                titleRo = unmatchedGuide?.titleRo ?: "Paranteză de închidere fără pereche",
                                titleEn = unmatchedGuide?.titleEn ?: "Unmatched closing bracket",
                                originalMessage = "QODEX.syntax.unmatched-closing-bracket ('$ch')",
                                messageRo = "Paranteză de închidere neașteptată '$ch'.",
                                messageEn = "Unexpected closing bracket '$ch'.",
                                explanationRo = unmatchedGuide?.explanationRo,
                                explanationEn = unmatchedGuide?.explanationEn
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

        if (inBlockComment) {
            issues.add(
                DiagnosticIssue(
                    severity = IssueSeverity.ERROR,
                    fileName = input.fileName,
                    relativePath = input.relativePath,
                    line = blockCommentLine,
                    column = blockCommentCol,
                    offset = blockCommentOffset,
                    language = language,
                    stage = DiagnosticStage.SYNTAX_ERROR,
                    ruleId = "syntax_unterminated_comment",
                    guideId = "syntax_unterminated_comment",
                    coverageTag = DiagnosticCoverage.ACTIVE_DETECTOR.raw,
                    titleRo = commentGuide?.titleRo ?: "Comentariu bloc neînchis",
                    titleEn = commentGuide?.titleEn ?: "Unterminated block comment",
                    originalMessage = "QODEX.syntax.unterminated-comment",
                    messageRo = "Comentariu bloc '/*' rămas neînchis până la finalul fișierului.",
                    messageEn = "Block comment '/*' is never closed before end of file.",
                    explanationRo = commentGuide?.explanationRo,
                    explanationEn = commentGuide?.explanationEn
                )
            )
        }

        while (stack.isNotEmpty()) {
            val (ch, openLine, openCol) = stack.removeLast()
            issues.add(
                DiagnosticIssue(
                    severity = IssueSeverity.ERROR,
                    fileName = input.fileName,
                    relativePath = input.relativePath,
                    line = openLine,
                    column = openCol,
                    language = language,
                    stage = DiagnosticStage.SYNTAX_ERROR,
                    ruleId = "syntax_unclosed_bracket",
                    guideId = "syntax_unclosed_bracket",
                    coverageTag = DiagnosticCoverage.ACTIVE_DETECTOR.raw,
                    titleRo = unclosedGuide?.titleRo ?: "Paranteză deschisă rămasă neînchisă",
                    titleEn = unclosedGuide?.titleEn ?: "Unclosed opening bracket",
                    originalMessage = "QODEX.syntax.unclosed-opening-bracket ('$ch')",
                    messageRo = "Paranteză deschisă '$ch' rămasă neînchisă.",
                    messageEn = "Unclosed opening bracket '$ch'.",
                    explanationRo = unclosedGuide?.explanationRo,
                    explanationEn = unclosedGuide?.explanationEn
                )
            )
        }
        return issues
    }
}
