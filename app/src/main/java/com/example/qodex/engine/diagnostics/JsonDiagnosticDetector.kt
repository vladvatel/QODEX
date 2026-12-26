package com.example.qodex.engine.diagnostics

import com.example.qodex.engine.DiagnosticCoverage
import com.example.qodex.engine.DiagnosticLibrary
import com.example.qodex.engine.StrictJsonError
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.DiagnosticIssue
import com.example.qodex.model.DiagnosticQuickFix
import com.example.qodex.model.DiagnosticStage
import com.example.qodex.model.IssueSeverity

/**
 * Strict RFC 8259 recursive-descent JSON parser covering all 16 cataloged rules
 * with exact line/column/range and unambiguous deterministic Quick Fixes.
 */
object JsonDiagnosticDetector : LanguageDiagnosticDetector {

    override val id: String = "json_rfc8259_parser"
    override val supportedLanguages: Set<CodeLanguage> = setOf(CodeLanguage.JSON)

    override fun detect(input: DiagnosticInput): List<DiagnosticIssue> {
        val error = parse(input.content, input.contentHash) ?: return emptyList()
        val guide = DiagnosticLibrary.findByRuleId(error.ruleId)
        val lineIndex = LineIndex(input.content)
        val (endLine, endCol) = lineIndex.lineAndColumn(error.endOffset)
        return listOf(
            DiagnosticIssue(
                severity = IssueSeverity.ERROR,
                fileName = input.fileName,
                relativePath = input.relativePath,
                line = error.line,
                column = error.column,
                offset = error.offset,
                endLine = endLine,
                endColumn = endCol,
                endOffset = error.endOffset,
                language = CodeLanguage.JSON,
                stage = DiagnosticStage.PARSE_ERROR,
                ruleId = error.ruleId,
                guideId = error.ruleId,
                coverageTag = DiagnosticCoverage.PARSER_DIAGNOSTIC.raw,
                titleRo = guide?.titleRo ?: error.messageRo,
                titleEn = guide?.titleEn ?: error.messageEn,
                originalMessage = error.originalIdentifier,
                messageRo = error.messageRo,
                messageEn = error.messageEn,
                explanationRo = guide?.explanationRo,
                explanationEn = guide?.explanationEn,
                quickFix = error.quickFix
            )
        )
    }

    internal data class ParsedJsonError(
        val ruleId: String,
        val originalIdentifier: String,
        val line: Int,
        val column: Int,
        val offset: Int,
        val endOffset: Int,
        val messageRo: String,
        val messageEn: String,
        val quickFix: DiagnosticQuickFix? = null
    ) {
        fun toLegacyError(): StrictJsonError = StrictJsonError(
            ruleId = ruleId,
            originalIdentifier = originalIdentifier,
            line = line,
            column = column,
            offset = offset,
            messageRo = messageRo,
            messageEn = messageEn
        )
    }

    internal fun parseLegacy(content: String): StrictJsonError? =
        parse(content, DiagnosticUtils.contentHash(content))?.toLegacyError()

    internal fun parse(content: String, contentHash: String): ParsedJsonError? {
        var i = 0
        val n = content.length
        var line = 1
        var col = 1
        var recorded: ParsedJsonError? = null

        fun fail(
            ruleId: String,
            identifier: String,
            msgRo: String,
            msgEn: String,
            errLine: Int = line,
            errCol: Int = col,
            errOffset: Int = i,
            endOffset: Int = (errOffset + 1).coerceAtMost(n),
            quickFix: DiagnosticQuickFix? = null
        ): Boolean {
            if (recorded == null) {
                recorded = ParsedJsonError(
                    ruleId = ruleId,
                    originalIdentifier = identifier,
                    line = errLine,
                    column = errCol,
                    offset = errOffset,
                    endOffset = endOffset.coerceAtLeast(errOffset),
                    messageRo = msgRo,
                    messageEn = msgEn,
                    quickFix = quickFix
                )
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

        fun isIdentStart(c: Char): Boolean =
            c in 'a'..'z' || c in 'A'..'Z' || c == '_' || c == '$'

        fun isIdentPart(c: Char): Boolean =
            isIdentStart(c) || c in '0'..'9'

        fun parseString(isMemberKey: Boolean = false): Boolean {
            if (i >= n || content[i] != '"') {
                return if (isMemberKey) {
                    var fix: DiagnosticQuickFix? = null
                    var endOff = (i + 1).coerceAtMost(n)
                    if (i < n && isIdentStart(content[i])) {
                        var j = i
                        while (j < n && isIdentPart(content[j])) j++
                        var k = j
                        while (k < n && content[k].isWhitespace()) k++
                        if (k < n && content[k] == ':') {
                            val rawKey = content.substring(i, j)
                            endOff = j
                            fix = DiagnosticUtils.buildQuickFix(
                                content = content,
                                contentHash = contentHash,
                                id = "fix_json_quote_key_$i",
                                labelRo = "Pune ghilimele în jurul cheii",
                                labelEn = "Quote object key",
                                descriptionRo = "Transformă cheia $rawKey în \"$rawKey\".",
                                descriptionEn = "Wraps unquoted key $rawKey as \"$rawKey\".",
                                startOffset = i,
                                endOffset = j,
                                replacement = "\"$rawKey\""
                            )
                        }
                    }
                    fail(
                        "json_member_name_unquoted",
                        "JSON: Object member name is not a double-quoted JSON string",
                        "Cheia obiectului JSON trebuie încadrată în ghilimele duble (\").",
                        "JSON object member name must be a double-quoted string.",
                        endOffset = endOff,
                        quickFix = fix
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
            advance()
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
                            startOffset,
                            endOffset = i
                        )
                    }
                    val escaped = when (c) {
                        '\t' -> "\\t"
                        '\b' -> "\\b"
                        '\u000C' -> "\\f"
                        else -> null
                    }
                    val fix = escaped?.let { rep ->
                        DiagnosticUtils.buildQuickFix(
                            content = content,
                            contentHash = contentHash,
                            id = "fix_json_escape_ctrl_$i",
                            labelRo = "Escapează caracterul de control",
                            labelEn = "Escape control character",
                            descriptionRo = "Înlocuiește caracterul de control cu $rep.",
                            descriptionEn = "Replaces raw control character with $rep.",
                            startOffset = i,
                            endOffset = i + 1,
                            replacement = rep
                        )
                    }
                    return fail(
                        "json_unescaped_control_char",
                        "JSON: Unescaped control character inside a JSON string",
                        "Caracter de control neescapat (cod ${c.code}) în interiorul șirului JSON.",
                        "Unescaped control character (code ${c.code}) inside JSON string.",
                        quickFix = fix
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
                            startOffset,
                            endOffset = i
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
                                    escOffset,
                                    endOffset = (i + 1).coerceAtMost(n)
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
                            escOffset,
                            endOffset = (escOffset + 2).coerceAtMost(n)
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
                startOffset,
                endOffset = n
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
            var j = i
            while (j < n && (content[j].isLetterOrDigit() || content[j] == '_')) j++
            return fail(
                "json_invalid_literal",
                "JSON: Invalid literal in place of true, false, or null",
                "Literal JSON invalid; se aștepta true, false sau null.",
                "Invalid JSON literal; expected true, false, or null.",
                l,
                c,
                off,
                endOffset = j.coerceAtLeast(off + 1)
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
                    var endZero = i
                    while (endZero < n && content[endZero].isDigit()) endZero++
                    return fail(
                        "json_leading_zero_number",
                        "JSON: Invalid number with a leading zero",
                        "Număr JSON invalid: zerourile la început nu sunt permise.",
                        "Invalid JSON number: leading zeros are not permitted.",
                        zeroLine,
                        zeroCol,
                        zeroOffset,
                        endOffset = endZero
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

        fun looksLikeValueStart(offset: Int): Boolean {
            if (offset >= n) return false
            val ch = content[offset]
            return ch == '"' || ch == '{' || ch == '[' || ch == '-' || ch.isDigit() ||
                content.startsWith("true", offset) ||
                content.startsWith("false", offset) ||
                content.startsWith("null", offset)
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
                        val keyEndOffset = i
                        skipWs()
                        if (i >= n || content[i] != ':') {
                            val fix = if (looksLikeValueStart(i)) {
                                DiagnosticUtils.buildQuickFix(
                                    content = content,
                                    contentHash = contentHash,
                                    id = "fix_json_missing_colon_$keyEndOffset",
                                    labelRo = "Inserează ':' între cheie și valoare",
                                    labelEn = "Insert ':' between key and value",
                                    descriptionRo = "Adaugă două puncte ':' după numele proprietății JSON.",
                                    descriptionEn = "Adds missing colon ':' after the JSON member name.",
                                    startOffset = keyEndOffset,
                                    endOffset = keyEndOffset,
                                    replacement = ":"
                                )
                            } else null
                            return fail(
                                "json_missing_colon",
                                "JSON: Colon missing between an object member name and its value",
                                "Lipsește ':' între cheia și valoarea obiectului JSON.",
                                "Missing ':' between JSON object key and value.",
                                quickFix = fix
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
                            val fix = DiagnosticUtils.buildQuickFix(
                                content = content,
                                contentHash = contentHash,
                                id = "fix_json_trailing_comma_obj_$commaOffset",
                                labelRo = "Elimină virgula finală",
                                labelEn = "Remove trailing comma",
                                descriptionRo = "Șterge virgula ',' dinainte de '}' conform RFC 8259.",
                                descriptionEn = "Deletes the trailing ',' before '}' per RFC 8259.",
                                startOffset = commaOffset,
                                endOffset = commaOffset + 1,
                                replacement = ""
                            )
                            return fail(
                                "json_trailing_comma_object",
                                "JSON: Trailing comma before a closing object brace",
                                "Virgulă finală nepermisă înainte de '}' în JSON.",
                                "Trailing comma before closing '}' is not allowed in JSON.",
                                commaLine,
                                commaCol,
                                commaOffset,
                                endOffset = commaOffset + 1,
                                quickFix = fix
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
                            val fix = DiagnosticUtils.buildQuickFix(
                                content = content,
                                contentHash = contentHash,
                                id = "fix_json_trailing_comma_arr_$commaOffset",
                                labelRo = "Elimină virgula finală",
                                labelEn = "Remove trailing comma",
                                descriptionRo = "Șterge virgula ',' dinainte de ']' conform RFC 8259.",
                                descriptionEn = "Deletes the trailing ',' before ']' per RFC 8259.",
                                startOffset = commaOffset,
                                endOffset = commaOffset + 1,
                                replacement = ""
                            )
                            return fail(
                                "json_trailing_comma_array",
                                "JSON: Trailing comma before a closing array bracket",
                                "Virgulă finală nepermisă înainte de ']' în JSON.",
                                "Trailing comma before closing ']' is not allowed in JSON.",
                                commaLine,
                                commaCol,
                                commaOffset,
                                endOffset = commaOffset + 1,
                                quickFix = fix
                            )
                        }
                    }
                }
                else -> {
                    if (c == '-' || c.isDigit()) {
                        return parseNumber()
                    } else if (c.isLetter()) {
                        var j = i
                        while (j < n && (content[j].isLetterOrDigit() || content[j] == '_')) j++
                        return fail(
                            "json_invalid_literal",
                            "JSON: Invalid literal in place of true, false, or null",
                            "Literal JSON invalid '$c...'; se aștepta true, false sau null.",
                            "Invalid JSON literal starting with '$c'; expected true, false, or null.",
                            endOffset = j.coerceAtLeast(i + 1)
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
        }

        val ok = parseValue()
        if (!ok) return recorded
        skipWs()
        if (i < n) {
            val fix = DiagnosticUtils.buildQuickFix(
                content = content,
                contentHash = contentHash,
                id = "fix_json_trailing_content_$i",
                labelRo = "Elimină conținutul suplimentar",
                labelEn = "Remove trailing content",
                descriptionRo = "Șterge caracterele de după valoarea JSON principală.",
                descriptionEn = "Deletes unexpected characters after the top-level JSON value.",
                startOffset = i,
                endOffset = n,
                replacement = ""
            )
            return ParsedJsonError(
                ruleId = "json_trailing_content",
                originalIdentifier = "JSON: Non-whitespace content after the top-level JSON value",
                line = line,
                column = col,
                offset = i,
                endOffset = n,
                messageRo = "Conținut neașteptat după valoarea JSON principală.",
                messageEn = "Unexpected non-whitespace content after top-level JSON value.",
                quickFix = fix
            )
        }
        return null
    }
}
