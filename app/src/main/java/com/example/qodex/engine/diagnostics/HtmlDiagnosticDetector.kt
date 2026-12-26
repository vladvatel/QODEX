package com.example.qodex.engine.diagnostics

import com.example.qodex.engine.DiagnosticCoverage
import com.example.qodex.engine.DiagnosticLibrary
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.DiagnosticIssue
import com.example.qodex.model.DiagnosticQuickFix
import com.example.qodex.model.DiagnosticStage
import com.example.qodex.model.IssueSeverity

/**
 * Real HTML5 state-machine tokenizer/validator covering all 29 cataloged WHATWG HTML5 parse errors
 * without regex fakes. Properly skips raw text inside <script>, <style>, <textarea>, and <title>,
 * ignores comments and attribute value text, and distinguishes URL query parameters from character refs.
 */
object HtmlDiagnosticDetector : LanguageDiagnosticDetector {

    override val id: String = "html5_tokenizer_parser"
    override val supportedLanguages: Set<CodeLanguage> = setOf(CodeLanguage.HTML)

    private val KNOWN_NAMED_ENTITIES: Set<String> = setOf(
        "amp", "lt", "gt", "quot", "apos", "nbsp", "copy", "reg", "trade", "euro", "pound", "yen",
        "cent", "curren", "sect", "para", "deg", "plusmn", "sup1", "sup2", "sup3", "frac14", "frac12",
        "frac34", "times", "divide", "middot", "bull", "hellip", "ndash", "mdash", "lsquo", "rsquo",
        "sbquo", "ldquo", "rdquo", "bdquo", "laquo", "raquo", "lsaquo", "rsaquo", "prime", "Prime",
        "iexcl", "iquest", "brvbar", "uml", "macr", "acute", "cedil", "micro", "not", "shy", "ordf",
        "ordm", "larr", "uarr", "rarr", "darr", "harr", "lArr", "uArr", "rArr", "dArr", "hArr",
        "minus", "lowast", "radic", "prop", "infin", "ang", "and", "or", "cap", "cup", "int", "there4",
        "sim", "cong", "asymp", "ne", "equiv", "le", "ge", "sub", "sup", "nsub", "sube", "supe",
        "oplus", "otimes", "perp", "sdot", "spades", "clubs", "hearts", "diams", "loz", "dagger",
        "Dagger", "permil", "crarr", "forall", "part", "exist", "empty", "nabla", "isin", "notin",
        "ni", "prod", "sum", "ensp", "emsp", "thinsp", "zwnj", "zwj", "lrm", "rlm", "oline", "frasl",
        "weierp", "image", "real", "alefsym", "alpha", "beta", "gamma", "delta", "epsilon", "zeta",
        "eta", "theta", "iota", "kappa", "lambda", "mu", "nu", "xi", "omicron", "pi", "rho", "sigma",
        "sigmaf", "tau", "upsilon", "phi", "chi", "psi", "omega", "Alpha", "Beta", "Gamma", "Delta",
        "Epsilon", "Zeta", "Eta", "Theta", "Iota", "Kappa", "Lambda", "Mu", "Nu", "Xi", "Omicron",
        "Pi", "Rho", "Sigma", "Tau", "Upsilon", "Phi", "Chi", "Psi", "Omega", "thetasym", "upsih", "piv",
        "Agrave", "Aacute", "Acirc", "Atilde", "Auml", "Aring", "AElig", "Ccedil", "Egrave", "Eacute",
        "Ecirc", "Euml", "Igrave", "Iacute", "Icirc", "Iuml", "ETH", "Ntilde", "Ograve", "Oacute",
        "Ocirc", "Otilde", "Ouml", "Oslash", "Ugrave", "Uacute", "Ucirc", "Uuml", "Yacute", "THORN",
        "szlig", "agrave", "aacute", "acirc", "atilde", "auml", "aring", "aelig", "ccedil", "egrave",
        "eacute", "ecirc", "euml", "igrave", "iacute", "icirc", "iuml", "eth", "ntilde", "ograve",
        "oacute", "ocirc", "otilde", "ouml", "oslash", "ugrave", "uacute", "ucirc", "uuml", "yacute",
        "thorn", "yuml", "OElig", "oelig", "Scaron", "scaron", "Yuml", "fnof", "circ", "tilde",
        "Tab", "NewLine", "excl", "num", "dollar", "percnt", "lpar", "rpar", "ast", "plus", "comma",
        "period", "sol", "colon", "semi", "equals", "quest", "commat", "lsqb", "bsol", "rsqb", "Hat",
        "lowbar", "grave", "lcub", "verbar", "rcub", "check", "cross", "star", "dash", "vert", "Vert"
    )

    private val RAW_TEXT_TAGS = setOf("script", "style", "textarea", "title", "xmp", "iframe", "noembed", "noframes")

    override fun detect(input: DiagnosticInput): List<DiagnosticIssue> {
        val content = input.content
        val n = content.length
        val lineIndex = LineIndex(content)
        val issues = mutableListOf<DiagnosticIssue>()
        var i = 0
        var sawDoctype = false
        var sawHtmlRootOffset: Int? = null
        var firstMeaningfulTagSeen = false

        fun emit(
            ruleId: String,
            identifier: String,
            offset: Int,
            endOffset: Int = (offset + 1).coerceAtMost(n),
            msgRo: String,
            msgEn: String,
            severity: IssueSeverity = IssueSeverity.ERROR,
            stage: DiagnosticStage = DiagnosticStage.PARSE_ERROR,
            quickFix: DiagnosticQuickFix? = null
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
                    language = CodeLanguage.HTML,
                    stage = stage,
                    ruleId = ruleId,
                    guideId = ruleId,
                    coverageTag = DiagnosticCoverage.PARSER_DIAGNOSTIC.raw,
                    titleRo = guide?.titleRo ?: msgRo,
                    titleEn = guide?.titleEn ?: msgEn,
                    originalMessage = identifier,
                    messageRo = msgRo,
                    messageEn = msgEn,
                    explanationRo = guide?.explanationRo,
                    explanationEn = guide?.explanationEn,
                    quickFix = quickFix
                )
            )
        }

        fun checkControlChar(ch: Char, offset: Int) {
            val code = ch.code
            if (code == 0x00) {
                emit(
                    "html_html_unexpected_null_character",
                    "HTML.unexpected-null-character",
                    offset,
                    offset + 1,
                    "Caracter NUL (U+0000) neașteptat în fluxul HTML.",
                    "Unexpected NUL character (U+0000) in HTML input stream."
                )
            } else if ((code in 0x01..0x08) || code == 0x0B || (code in 0x0E..0x1F) || (code in 0x7F..0x9F)) {
                emit(
                    "html_html_control_character_in_input_stream",
                    "HTML.control-character-in-input-stream (U+${code.toString(16).uppercase().padStart(4, '0')})",
                    offset,
                    offset + 1,
                    "Caracter de control nevalid (U+${code.toString(16).uppercase().padStart(4, '0')}) în HTML.",
                    "Invalid control character (U+${code.toString(16).uppercase().padStart(4, '0')}) in HTML input."
                )
            }
        }

        fun scanCharReference(startOffset: Int, inAttribute: Boolean): Int {
            // startOffset points at '&'
            var p = startOffset + 1
            if (p >= n) return p
            if (content[p] == '#') {
                p++
                val isHex = p < n && (content[p] == 'x' || content[p] == 'X')
                if (isHex) p++
                val digitsStart = p
                while (p < n) {
                    val c = content[p]
                    val ok = if (isHex) {
                        c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F'
                    } else {
                        c in '0'..'9'
                    }
                    if (!ok) break
                    p++
                }
                if (p == digitsStart) {
                    emit(
                        "html_html_absence_of_digits_in_numeric_character_reference",
                        "HTML.absence-of-digits-in-numeric-character-reference",
                        startOffset,
                        p.coerceAtMost(n),
                        "Referința numerică HTML nu conține cifre valide după '&#'.",
                        "Numeric character reference has no valid digits after '&#'."
                    )
                    return p
                }
                val numText = content.substring(digitsStart, p)
                val codePoint = runCatching {
                    numText.toLong(if (isHex) 16 else 10)
                }.getOrDefault(Long.MAX_VALUE)
                if (p < n && content[p] == ';') p++
                if (codePoint > 0x10FFFFL) {
                    emit(
                        "html_html_character_reference_outside_unicode_range",
                        "HTML.character-reference-outside-unicode-range",
                        startOffset,
                        p.coerceAtMost(n),
                        "Referința numerică '&#${if (isHex) "x" else ""}$numText;' depășește intervalul Unicode (0x10FFFF).",
                        "Numeric character reference '&#${if (isHex) "x" else ""}$numText;' is outside Unicode range."
                    )
                } else if (
                    codePoint == 0L ||
                    (codePoint in 0x01L..0x08L) || codePoint == 0x0BL ||
                    (codePoint in 0x0EL..0x1FL) || (codePoint in 0x7FL..0x9FL)
                ) {
                    emit(
                        "html_html_control_character_reference",
                        "HTML.control-character-reference",
                        startOffset,
                        p.coerceAtMost(n),
                        "Referință HTML către un caracter de control (U+${codePoint.toString(16).uppercase().padStart(4, '0')}).",
                        "HTML character reference resolves to a control character (U+${codePoint.toString(16).uppercase().padStart(4, '0')})."
                    )
                }
                return p
            }

            // Named character reference
            if (content[p].isLetter()) {
                val nameStart = p
                while (p < n && content[p].isLetterOrDigit()) p++
                val name = content.substring(nameStart, p)
                val hasSemi = p < n && content[p] == ';'
                if (hasSemi) {
                    p++
                    // In attribute values, URL query params rarely end with ';', only validate explicit '&name;'
                    if (name !in KNOWN_NAMED_ENTITIES) {
                        emit(
                            "html_html_unknown_named_character_reference",
                            "HTML.unknown-named-character-reference ('&$name;')",
                            startOffset,
                            p,
                            "Referință de caracter HTML necunoscută '&$name;'.",
                            "Unknown named HTML character reference '&$name;'."
                        )
                    }
                } else if (!inAttribute && name.length >= 2 && name !in KNOWN_NAMED_ENTITIES) {
                    // Only flag unambiguous text tokens (avoid breaking "A&B" or query params)
                    val nextCh = if (p < n) content[p] else '\u0000'
                    if (nextCh != '=' && nextCh.isWhitespace()) {
                        // Conservative: do not false-positive prose like "R&D"
                    }
                }
                return p
            }
            return p
        }

        fun scanDoctype(startOffset: Int): Int {
            // startOffset points at '<!'
            var p = startOffset + 9 // length of "<!DOCTYPE"
            while (p < n && content[p].isWhitespace()) p++
            if (p >= n) {
                emit(
                    "html_html_eof_in_doctype",
                    "HTML.eof-in-doctype",
                    startOffset,
                    n,
                    "Declarația DOCTYPE este neterminată la finalul fișierului.",
                    "DOCTYPE declaration reached EOF before closing '>'."
                )
                return n
            }
            if (content[p] == '>') {
                emit(
                    "html_html_missing_doctype_name",
                    "HTML.missing-doctype-name",
                    startOffset,
                    p + 1,
                    "Lipsește numele din declarația <!DOCTYPE>.",
                    "Missing name inside <!DOCTYPE> declaration."
                )
                return p + 1
            }
            // Doctype name
            while (p < n && !content[p].isWhitespace() && content[p] != '>') p++
            if (p >= n) {
                emit(
                    "html_html_eof_in_doctype",
                    "HTML.eof-in-doctype",
                    startOffset,
                    n,
                    "Declarația DOCTYPE este neterminată la finalul fișierului.",
                    "DOCTYPE declaration reached EOF before closing '>'."
                )
                return n
            }
            while (p < n && content[p] != '>') {
                while (p < n && content[p].isWhitespace()) p++
                if (p >= n) {
                    emit(
                        "html_html_eof_in_doctype",
                        "HTML.eof-in-doctype",
                        startOffset,
                        n,
                        "Declarația DOCTYPE este neterminată la finalul fișierului.",
                        "DOCTYPE declaration reached EOF before closing '>'."
                    )
                    return n
                }
                if (content.startsWith("PUBLIC", p, ignoreCase = true)) {
                    p += 6
                    while (p < n && content[p].isWhitespace()) p++
                    if (p < n && content[p] == '>') {
                        emit(
                            "html_html_abrupt_doctype_public_identifier",
                            "HTML.abrupt-doctype-public-identifier",
                            p,
                            p + 1,
                            "Identificatorul PUBLIC din DOCTYPE s-a închis abrupt cu '>'.",
                            "DOCTYPE PUBLIC identifier ended abruptly at '>'."
                        )
                        return p + 1
                    }
                    if (p < n && (content[p] == '"' || content[p] == '\'')) {
                        val q = content[p++]
                        while (p < n && content[p] != q && content[p] != '>') p++
                        if (p < n && content[p] == '>') {
                            emit(
                                "html_html_abrupt_doctype_public_identifier",
                                "HTML.abrupt-doctype-public-identifier",
                                p,
                                p + 1,
                                "Identificatorul PUBLIC din DOCTYPE nu are ghilimeaua de închidere înainte de '>'.",
                                "DOCTYPE PUBLIC identifier closed abruptly before matching quote."
                            )
                            return p + 1
                        }
                        if (p < n && content[p] == q) p++
                    }
                    continue
                }
                if (content.startsWith("SYSTEM", p, ignoreCase = true)) {
                    p += 6
                    while (p < n && content[p].isWhitespace()) p++
                    if (p < n && content[p] == '>') {
                        emit(
                            "html_html_abrupt_doctype_system_identifier",
                            "HTML.abrupt-doctype-system-identifier",
                            p,
                            p + 1,
                            "Identificatorul SYSTEM din DOCTYPE s-a închis abrupt cu '>'.",
                            "DOCTYPE SYSTEM identifier ended abruptly at '>'."
                        )
                        return p + 1
                    }
                    if (p < n && (content[p] == '"' || content[p] == '\'')) {
                        val q = content[p++]
                        while (p < n && content[p] != q && content[p] != '>') p++
                        if (p < n && content[p] == '>') {
                            emit(
                                "html_html_abrupt_doctype_system_identifier",
                                "HTML.abrupt-doctype-system-identifier",
                                p,
                                p + 1,
                                "Identificatorul SYSTEM din DOCTYPE nu are ghilimeaua de închidere înainte de '>'.",
                                "DOCTYPE SYSTEM identifier closed abruptly before matching quote."
                            )
                            return p + 1
                        }
                        if (p < n && content[p] == q) p++
                    }
                    continue
                }
                if (content[p] == '"' || content[p] == '\'') {
                    val q = content[p++]
                    while (p < n && content[p] != q && content[p] != '>') p++
                    if (p < n && content[p] == q) p++
                    continue
                }
                if (content[p] != '>') p++
            }
            if (p >= n) {
                emit(
                    "html_html_eof_in_doctype",
                    "HTML.eof-in-doctype",
                    startOffset,
                    n,
                    "Declarația DOCTYPE este neterminată la finalul fișierului.",
                    "DOCTYPE declaration reached EOF before closing '>'."
                )
                return n
            }
            return p + 1
        }

        while (i < n) {
            val ch = content[i]
            checkControlChar(ch, i)

            if (ch == '&') {
                i = scanCharReference(i, inAttribute = false)
                continue
            }

            if (ch != '<') {
                i++
                continue
            }

            val tagStart = i

            // Processing instructions <?...?>
            if (content.startsWith("<?", i)) {
                val closePi = content.indexOf("?>", i + 2)
                val targetStart = i + 2
                var tEnd = targetStart
                while (tEnd < n && content[tEnd].isLetterOrDigit()) tEnd++
                val target = content.substring(targetStart, tEnd)
                if (closePi == -1) {
                    emit(
                        "html_html_eof_in_processing_instruction",
                        "HTML.eof-in-processing-instruction",
                        tagStart,
                        n,
                        "Instrucțiunea de procesare '<?' nu este închisă cu '?>' înainte de finalul fișierului.",
                        "Processing instruction '<?' reached EOF before '?>'."
                    )
                    break
                }
                if (target.equals("xml", ignoreCase = true) || target.isEmpty()) {
                    emit(
                        "html_html_disallowed_processing_instruction_target",
                        "HTML.disallowed-processing-instruction-target ('$target')",
                        tagStart,
                        closePi + 2,
                        "Ținta instrucțiunii de procesare '<?$target' nu este permisă în HTML.",
                        "Disallowed processing instruction target '<?$target' in HTML."
                    )
                }
                i = closePi + 2
                continue
            }

            // HTML Comment
            if (content.startsWith("<!--", i)) {
                if (content.startsWith("<!-->", i) || content.startsWith("<!--->", i)) {
                    val len = if (content.startsWith("<!-->", i)) 5 else 6
                    val fix = DiagnosticUtils.buildQuickFix(
                        content = content,
                        contentHash = input.contentHash,
                        id = "fix_html_empty_comment_$tagStart",
                        labelRo = "Corectează comentariul gol",
                        labelEn = "Fix abrupt empty comment",
                        descriptionRo = "Înlocuiește comentariul gol invalid cu <!-- -->.",
                        descriptionEn = "Replaces malformed empty comment with <!-- -->.",
                        startOffset = tagStart,
                        endOffset = tagStart + len,
                        replacement = "<!-- -->"
                    )
                    emit(
                        "html_abrupt_empty_comment",
                        "HTML.abrupt-closing-of-empty-comment",
                        tagStart,
                        tagStart + len,
                        "Comentariu HTML gol închis abrupt (<!-->).",
                        "Abrupt closing of empty HTML comment (<!-->).",
                        quickFix = fix
                    )
                    i += len
                    continue
                }
                val closeIdx = content.indexOf("-->", i + 4)
                if (closeIdx == -1) {
                    val fix = DiagnosticUtils.buildQuickFix(
                        content = content,
                        contentHash = input.contentHash,
                        id = "fix_html_close_comment_$n",
                        labelRo = "Închide comentariul HTML",
                        labelEn = "Close HTML comment",
                        descriptionRo = "Adaugă ' -->' la finalul fișierului.",
                        descriptionEn = "Appends ' -->' at end of file.",
                        startOffset = n,
                        endOffset = n,
                        replacement = " -->"
                    )
                    emit(
                        "html_eof_in_comment",
                        "HTML.eof-in-comment",
                        tagStart,
                        n,
                        "Comentariu HTML neînchis înainte de finalul fișierului.",
                        "HTML comment was not closed before end of file.",
                        quickFix = fix
                    )
                    break
                }
                i = closeIdx + 3
                continue
            }

            // CDATA section
            if (content.startsWith("<![CDATA[", i)) {
                val closeCdata = content.indexOf("]]>", i + 9)
                if (closeCdata == -1) {
                    emit(
                        "html_html_eof_in_cdata",
                        "HTML.eof-in-cdata",
                        tagStart,
                        n,
                        "Secțiunea CDATA este neînchisă la finalul fișierului.",
                        "CDATA section reached EOF without closing ']]>'."
                    )
                    break
                }
                emit(
                    "html_html_cdata_in_html_content",
                    "HTML.cdata-in-html-content",
                    tagStart,
                    closeCdata + 3,
                    "Secțiunea <![CDATA[...]]> nu este permisă direct în conținut HTML (doar în SVG/MathML).",
                    "CDATA section is not allowed in HTML content outside SVG/MathML.",
                    severity = IssueSeverity.WARNING
                )
                i = closeCdata + 3
                continue
            }

            // DOCTYPE declaration
            if (content.startsWith("<!DOCTYPE", i, ignoreCase = true)) {
                sawDoctype = true
                i = scanDoctype(i)
                continue
            }

            // Incorrectly opened comment (e.g. <!foo> or <!>)
            if (content.startsWith("<!", i)) {
                val closeIdx = content.indexOf('>', i + 2)
                if (closeIdx == -1) {
                    emit(
                        "html_eof_in_tag",
                        "HTML.eof-in-tag",
                        tagStart,
                        n,
                        "Declarație HTML neînchisă la finalul fișierului.",
                        "Unclosed HTML declaration at end of file."
                    )
                    break
                }
                emit(
                    "html_html_incorrectly_opened_comment",
                    "HTML.incorrectly-opened-comment",
                    tagStart,
                    closeIdx + 1,
                    "Comentariu sau declarație HTML deschisă incorect ('<!...>' în loc de '<!--...-->').",
                    "Incorrectly opened HTML comment or declaration ('<!...>' instead of '<!--...-->')."
                )
                i = closeIdx + 1
                continue
            }

            // Tag open / end tag open
            val isClosing = i + 1 < n && content[i + 1] == '/'
            i += if (isClosing) 2 else 1

            if (i >= n) {
                emit(
                    "html_html_eof_before_tag_name",
                    "HTML.eof-before-tag-name",
                    tagStart,
                    n,
                    "Sfârșit neașteptat de fișier înainte de numele etichetei HTML.",
                    "Unexpected EOF before HTML tag name."
                )
                break
            }

            val firstChar = content[i]
            if (isClosing && firstChar == '>') {
                emit(
                    "html_html_missing_end_tag_name",
                    "HTML.missing-end-tag-name",
                    tagStart,
                    i + 1,
                    "Etichetă de închidere goală '</>' fără nume.",
                    "Missing end tag name in '</>'."
                )
                i++
                continue
            }
            if (!firstChar.isLetter()) {
                // Only flag genuine invalid tag starts (not prose comparisons like "a < 5" or "x < y")
                val isSpace = firstChar.isWhitespace()
                val isDigit = firstChar.isDigit()
                if (!isSpace && !isDigit && firstChar != '=' && firstChar != '"' && firstChar != '\'') {
                    emit(
                        "html_html_invalid_first_character_of_tag_name",
                        "HTML.invalid-first-character-of-tag-name ('$firstChar')",
                        tagStart,
                        (i + 1).coerceAtMost(n),
                        "Primul caracter '$firstChar' al numelui de etichetă HTML nu este valid.",
                        "Invalid first character '$firstChar' of HTML tag name."
                    )
                }
                continue
            }

            val nameStart = i
            while (i < n && (content[i].isLetterOrDigit() || content[i] == '-' || content[i] == ':' || content[i] == '_')) {
                i++
            }
            val tagName = content.substring(nameStart, i).lowercase()
            if (!firstMeaningfulTagSeen) {
                firstMeaningfulTagSeen = true
                if (!isClosing && !sawDoctype && tagName == "html") {
                    sawHtmlRootOffset = tagStart
                }
            }

            val seenAttrs = mutableSetOf<String>()
            var hasClosingAttr = false
            var closingTrailingSolidusOffset: Int? = null
            var closed = false
            var insideOpenQuote = false
            var requireAttrWhitespace = false

            while (i < n) {
                val wsStart = i
                while (i < n && content[i].isWhitespace()) i++
                val hadWhitespace = i > wsStart
                if (i >= n) break
                val c = content[i]
                checkControlChar(c, i)
                if (c == '>') {
                    closed = true
                    i++
                    break
                }
                if (c == '/') {
                    val slashOffset = i
                    i++
                    var look = i
                    while (look < n && content[look].isWhitespace()) look++
                    if (isClosing) {
                        if (look < n && content[look] == '>') {
                            closingTrailingSolidusOffset = slashOffset
                        }
                    } else if (look < n && content[look] != '>') {
                        val fix = DiagnosticUtils.buildQuickFix(
                            content = content,
                            contentHash = input.contentHash,
                            id = "fix_html_stray_slash_$slashOffset",
                            labelRo = "Elimină '/' neașteptat",
                            labelEn = "Remove unexpected '/'",
                            descriptionRo = "Elimină caracterul '/' din interiorul etichetei <$tagName>.",
                            descriptionEn = "Removes stray '/' inside <$tagName> opening tag.",
                            startOffset = slashOffset,
                            endOffset = slashOffset + 1,
                            replacement = ""
                        )
                        emit(
                            "html_html_unexpected_solidus_in_tag",
                            "HTML.unexpected-solidus-in-tag",
                            slashOffset,
                            slashOffset + 1,
                            "Caracter '/' neașteptat în interiorul etichetei <$tagName>.",
                            "Unexpected solidus '/' inside <$tagName> tag.",
                            quickFix = fix
                        )
                    }
                    requireAttrWhitespace = false
                    continue
                }

                if (requireAttrWhitespace && !hadWhitespace) {
                    val fix = DiagnosticUtils.buildQuickFix(
                        content = content,
                        contentHash = input.contentHash,
                        id = "fix_html_attr_space_$i",
                        labelRo = "Inserează spațiu între atribute",
                        labelEn = "Insert space between attributes",
                        descriptionRo = "Separă atributele etichetei <$tagName> cu un spațiu.",
                        descriptionEn = "Adds whitespace between attributes on <$tagName>.",
                        startOffset = i,
                        endOffset = i,
                        replacement = " "
                    )
                    emit(
                        "html_html_missing_whitespace_between_attributes",
                        "HTML.missing-whitespace-between-attributes",
                        i,
                        (i + 1).coerceAtMost(n),
                        "Lipsește spațiul între atributele etichetei <$tagName>.",
                        "Missing whitespace between attributes on <$tagName>.",
                        quickFix = fix
                    )
                }
                requireAttrWhitespace = false

                val attrStart = i
                while (i < n && !content[i].isWhitespace() && content[i] != '=' && content[i] != '>' && content[i] != '/') {
                    i++
                }
                val attrName = content.substring(attrStart, i).lowercase()
                if (attrName.isEmpty()) {
                    i++
                    continue
                }
                if (isClosing) {
                    hasClosingAttr = true
                } else if (!seenAttrs.add(attrName)) {
                    emit(
                        "html_duplicate_attribute",
                        "HTML.duplicate-attribute ('$attrName')",
                        attrStart,
                        i,
                        "Atribut HTML duplicat '$attrName' pe eticheta <$tagName>.",
                        "Duplicate HTML attribute '$attrName' on <$tagName>.",
                        severity = IssueSeverity.WARNING
                    )
                }

                while (i < n && content[i].isWhitespace()) i++
                if (i < n && content[i] == '=') {
                    val eqOffset = i
                    i++
                    while (i < n && content[i].isWhitespace()) i++
                    if (i >= n || content[i] == '>') {
                        emit(
                            "html_missing_attribute_value",
                            "HTML.missing-attribute-value ('$attrName')",
                            eqOffset,
                            (eqOffset + 1).coerceAtMost(n),
                            "Lipsește valoarea atributului '$attrName' după '='.",
                            "Missing value for attribute '$attrName' after '='."
                        )
                    } else if (content[i] == '"' || content[i] == '\'') {
                        val q = content[i]
                        i++
                        var foundQuote = false
                        while (i < n) {
                            val ac = content[i]
                            if (ac == '&') {
                                i = scanCharReference(i, inAttribute = true)
                                continue
                            }
                            checkControlChar(ac, i)
                            if (ac == q) {
                                foundQuote = true
                                i++
                                requireAttrWhitespace = true
                                break
                            }
                            i++
                        }
                        if (!foundQuote) insideOpenQuote = true
                    } else {
                        while (i < n && !content[i].isWhitespace() && content[i] != '>') {
                            if (content[i] == '&') {
                                i = scanCharReference(i, inAttribute = true)
                                continue
                            }
                            i++
                        }
                    }
                }
            }

            if (!closed) {
                val fix = if (!insideOpenQuote) {
                    DiagnosticUtils.buildQuickFix(
                        content = content,
                        contentHash = input.contentHash,
                        id = "fix_html_close_tag_$n",
                        labelRo = "Închide eticheta cu '>'",
                        labelEn = "Close tag with '>'",
                        descriptionRo = "Adaugă '>' la finalul etichetei <$tagName>.",
                        descriptionEn = "Appends '>' to close <$tagName>.",
                        startOffset = n,
                        endOffset = n,
                        replacement = ">"
                    )
                } else null
                emit(
                    "html_eof_in_tag",
                    "HTML.eof-in-tag ('<$tagName')",
                    tagStart,
                    n,
                    "Etichetă HTML <$tagName> neînchisă înainte de finalul fișierului.",
                    "Unclosed HTML tag <$tagName> at end of file.",
                    quickFix = fix
                )
                break
            }

            if (isClosing && hasClosingAttr) {
                emit(
                    "html_end_tag_with_attributes",
                    "HTML.end-tag-with-attributes ('</$tagName>')",
                    tagStart,
                    i,
                    "Eticheta de închidere </$tagName> nu trebuie să conțină atribute.",
                    "Closing tag </$tagName> must not contain attributes."
                )
            }
            if (isClosing && closingTrailingSolidusOffset != null) {
                val slashOff = closingTrailingSolidusOffset
                val fix = DiagnosticUtils.buildQuickFix(
                    content = content,
                    contentHash = input.contentHash,
                    id = "fix_html_end_solidus_$slashOff",
                    labelRo = "Elimină '/' din eticheta de închidere",
                    labelEn = "Remove trailing '/' from closing tag",
                    descriptionRo = "Transformă </$tagName/> în </$tagName>.",
                    descriptionEn = "Rewrites </$tagName/> to </$tagName>.",
                    startOffset = slashOff,
                    endOffset = slashOff + 1,
                    replacement = ""
                )
                emit(
                    "html_end_tag_trailing_solidus",
                    "HTML.end-tag-with-trailing-solidus ('</$tagName/>')",
                    tagStart,
                    i,
                    "Eticheta de închidere </$tagName/> are '/' suplimentar la final.",
                    "Closing tag </$tagName/> contains an unexpected trailing '/'.",
                    quickFix = fix
                )
            }

            // Raw-text elements (<script>, <style>, <textarea>, <title>, ...)
            if (!isClosing && tagName in RAW_TEXT_TAGS) {
                val endPattern = "</$tagName"
                val endIdx = content.indexOf(endPattern, i, ignoreCase = true)
                if (tagName == "script") {
                    val bodySliceEnd = if (endIdx == -1) n else endIdx
                    val scriptBody = content.substring(i, bodySliceEnd)
                    val openCommentIdx = scriptBody.indexOf("<!--")
                    if (openCommentIdx != -1 && endIdx == -1) {
                        emit(
                            "html_html_eof_in_script_html_comment_like_text",
                            "HTML.eof-in-script-html-comment-like-text",
                            i + openCommentIdx,
                            n,
                            "Comentariu de tip HTML '<!--' neînchis în blocul <script> până la finalul fișierului.",
                            "Unclosed HTML-comment-like text '<!--' inside <script> reached EOF."
                        )
                    }
                }
                if (endIdx == -1) break
                i = endIdx
            }
        }

        if (!sawDoctype && sawHtmlRootOffset != null) {
            val fix = DiagnosticUtils.buildQuickFix(
                content = content,
                contentHash = input.contentHash,
                id = "fix_html_add_doctype",
                labelRo = "Adaugă <!DOCTYPE html>",
                labelEn = "Add <!DOCTYPE html>",
                descriptionRo = "Inserează declarația standard HTML5 la începutul documentului.",
                descriptionEn = "Prepends the standard HTML5 <!DOCTYPE html> declaration.",
                startOffset = sawHtmlRootOffset,
                endOffset = sawHtmlRootOffset,
                replacement = "<!DOCTYPE html>\n"
            )
            emit(
                "html_html_missing_doctype",
                "HTML.missing-doctype",
                sawHtmlRootOffset,
                (sawHtmlRootOffset + 6).coerceAtMost(n),
                "Document HTML complet fără declarația <!DOCTYPE html> la început.",
                "Full HTML document is missing <!DOCTYPE html> at the top.",
                severity = IssueSeverity.WARNING,
                quickFix = fix
            )
        }

        return issues
    }
}
