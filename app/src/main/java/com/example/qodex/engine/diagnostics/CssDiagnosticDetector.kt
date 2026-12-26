package com.example.qodex.engine.diagnostics

import com.example.qodex.engine.DiagnosticCoverage
import com.example.qodex.engine.DiagnosticLibrary
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.DiagnosticIssue
import com.example.qodex.model.DiagnosticQuickFix
import com.example.qodex.model.DiagnosticStage
import com.example.qodex.model.IssueSeverity

/**
 * Real CSS tokenizer + structural block/at-rule/selector/declaration validator covering 7 of 8
 * cataloged CSS diagnostics:
 * 1. unmatched/unclosed braces (with EOF quick fix)
 * 2. missing semicolon between declarations (with insertion quick fix)
 * 3. malformed at-rule prelude or block
 * 4. missing or invalid required `syntax` descriptor in @property
 * 5. invalid selector syntax
 * 6. unknown/invalid property name (strictly ignores --custom and -vendor-* properties!)
 * 7. invalid property value grammar for core unambiguous properties (skips var/calc/env/keywords)
 *
 * Custom property substitution validation (#8) requires live computed-style resolution
 * and stays honestly classified as `catalog_only`.
 */
object CssDiagnosticDetector : LanguageDiagnosticDetector {

    override val id: String = "css_tokenizer_parser"
    override val supportedLanguages: Set<CodeLanguage> = setOf(CodeLanguage.CSS)

    private val KNOWN_AT_RULES_BLOCK = setOf(
        "media", "supports", "keyframes", "container", "scope", "layer", "document", "starting-style"
    )
    private val KNOWN_AT_RULES_PRELUDE_REQUIRED = setOf(
        "media", "supports", "keyframes", "container", "import", "charset", "namespace", "property"
    )
    private val KNOWN_AT_RULES_STATEMENT_ONLY = setOf("import", "charset", "namespace")

    private val STANDARD_CSS_PROPERTIES: Set<String> = setOf(
        "accent-color", "align-content", "align-items", "align-self", "all", "animation",
        "animation-delay", "animation-direction", "animation-duration", "animation-fill-mode",
        "animation-iteration-count", "animation-name", "animation-play-state", "animation-timing-function",
        "appearance", "aspect-ratio", "backdrop-filter", "backface-visibility", "background",
        "background-attachment", "background-blend-mode", "background-clip", "background-color",
        "background-image", "background-origin", "background-position", "background-repeat",
        "background-size", "block-size", "border", "border-block", "border-block-color",
        "border-block-end", "border-block-start", "border-block-style", "border-block-width",
        "border-bottom", "border-bottom-color", "border-bottom-left-radius", "border-bottom-right-radius",
        "border-bottom-style", "border-bottom-width", "border-collapse", "border-color",
        "border-end-end-radius", "border-end-start-radius", "border-image", "border-inline",
        "border-inline-color", "border-inline-end", "border-inline-start", "border-inline-style",
        "border-inline-width", "border-left", "border-left-color", "border-left-style", "border-left-width",
        "border-radius", "border-right", "border-right-color", "border-right-style", "border-right-width",
        "border-spacing", "border-start-end-radius", "border-start-start-radius", "border-style",
        "border-top", "border-top-color", "border-top-left-radius", "border-top-right-radius",
        "border-top-style", "border-top-width", "border-width", "bottom", "box-decoration-break",
        "box-shadow", "box-sizing", "break-after", "break-before", "break-inside", "caption-side",
        "caret-color", "clear", "clip", "clip-path", "color", "color-scheme", "column-count",
        "column-fill", "column-gap", "column-rule", "column-span", "column-width", "columns",
        "contain", "container", "container-name", "container-type", "content", "counter-increment",
        "counter-reset", "counter-set", "cursor", "direction", "display", "empty-cells", "fill",
        "filter", "flex", "flex-basis", "flex-direction", "flex-flow", "flex-grow", "flex-shrink",
        "flex-wrap", "float", "font", "font-family", "font-feature-settings", "font-kerning",
        "font-optical-sizing", "font-size", "font-size-adjust", "font-stretch", "font-style",
        "font-synthesis", "font-variant", "font-variant-numeric", "font-variation-settings",
        "font-weight", "forced-color-adjust", "gap", "grid", "grid-area", "grid-auto-columns",
        "grid-auto-flow", "grid-auto-rows", "grid-column", "grid-column-end", "grid-column-gap",
        "grid-column-start", "grid-gap", "grid-row", "grid-row-end", "grid-row-gap", "grid-row-start",
        "grid-template", "grid-template-areas", "grid-template-columns", "grid-template-rows", "height",
        "hyphens", "image-rendering", "initial-value", "inherits", "inline-size", "inset",
        "inset-block", "inset-inline", "isolation", "justify-content", "justify-items", "justify-self",
        "left", "letter-spacing", "line-break", "line-height", "list-style", "list-style-image",
        "list-style-position", "list-style-type", "margin", "margin-block", "margin-block-end",
        "margin-block-start", "margin-bottom", "margin-inline", "margin-inline-end",
        "margin-inline-start", "margin-left", "margin-right", "margin-top", "mask", "max-block-size",
        "max-height", "max-inline-size", "max-width", "min-block-size", "min-height", "min-inline-size",
        "min-width", "mix-blend-mode", "object-fit", "object-position", "opacity", "order", "orphans",
        "outline", "outline-color", "outline-offset", "outline-style", "outline-width", "overflow",
        "overflow-anchor", "overflow-wrap", "overflow-x", "overflow-y", "overscroll-behavior",
        "padding", "padding-block", "padding-block-end", "padding-block-start", "padding-bottom",
        "padding-inline", "padding-inline-end", "padding-inline-start", "padding-left",
        "padding-right", "padding-top", "page-break-after", "page-break-before", "page-break-inside",
        "paint-order", "perspective", "perspective-origin", "place-content", "place-items", "place-self",
        "pointer-events", "position", "quotes", "resize", "right", "rotate", "row-gap", "scale",
        "scroll-behavior", "scroll-margin", "scroll-padding", "scroll-snap-align", "scroll-snap-type",
        "scrollbar-color", "scrollbar-gutter", "scrollbar-width", "src", "stroke", "stroke-dasharray",
        "stroke-dashoffset", "stroke-linecap", "stroke-linejoin", "stroke-width", "syntax", "tab-size",
        "table-layout", "text-align", "text-align-last", "text-decoration", "text-decoration-color",
        "text-decoration-line", "text-decoration-style", "text-decoration-thickness", "text-indent",
        "text-justify", "text-overflow", "text-rendering", "text-shadow", "text-transform",
        "text-underline-offset", "top", "touch-action", "transform", "transform-origin",
        "transform-style", "transition", "transition-delay", "transition-duration",
        "transition-property", "transition-timing-function", "translate", "unicode-bidi",
        "unicode-range", "user-select", "vertical-align", "visibility", "white-space", "widows",
        "width", "will-change", "word-break", "word-spacing", "word-wrap", "writing-mode", "z-index",
        "zoom"
    )

    private val ENUM_VALUE_GRAMMARS: Map<String, Set<String>> = mapOf(
        "display" to setOf(
            "none", "block", "inline", "inline-block", "flex", "inline-flex", "grid", "inline-grid",
            "table", "inline-table", "table-row", "table-cell", "table-column", "table-caption",
            "list-item", "contents", "flow-root", "ruby", "run-in"
        ),
        "position" to setOf("static", "relative", "absolute", "fixed", "sticky"),
        "visibility" to setOf("visible", "hidden", "collapse"),
        "overflow" to setOf("visible", "hidden", "clip", "scroll", "auto"),
        "overflow-x" to setOf("visible", "hidden", "clip", "scroll", "auto"),
        "overflow-y" to setOf("visible", "hidden", "clip", "scroll", "auto"),
        "text-align" to setOf("left", "right", "center", "justify", "start", "end", "match-parent"),
        "flex-direction" to setOf("row", "row-reverse", "column", "column-reverse"),
        "flex-wrap" to setOf("nowrap", "wrap", "wrap-reverse"),
        "box-sizing" to setOf("content-box", "border-box"),
        "float" to setOf("none", "left", "right", "inline-start", "inline-end"),
        "clear" to setOf("none", "left", "right", "both", "inline-start", "inline-end"),
        "pointer-events" to setOf(
            "auto", "none", "visiblepainted", "visiblefill", "visiblestroke", "visible",
            "painted", "fill", "stroke", "all"
        )
    )

    private val CSS_WIDE_KEYWORDS = setOf("inherit", "initial", "unset", "revert", "revert-layer")

    private val VALID_PROPERTY_SYNTAX_TOKENS = setOf(
        "*", "<length>", "<number>", "<percentage>", "<length-percentage>", "<color>", "<image>",
        "<url>", "<integer>", "<angle>", "<time>", "<resolution>", "<transform-function>",
        "<custom-ident>", "<transform-list>", "<string>"
    )

    private const val RULE_UNMATCHED_BRACE = "css_unmatched_brace"
    private const val RULE_MISSING_SEMICOLON = "css_css_missing_semicolon_between_declarations_causing_the_combin_f05e2e"
    private const val RULE_MALFORMED_AT_RULE = "css_css_malformed_at_rule_prelude_or_at_rule_block_rejected_by_th_621820"
    private const val RULE_PROPERTY_SYNTAX = "css_css_missing_or_invalid_required_syntax_descriptor_in_an_prope_25e521"
    private const val RULE_INVALID_SELECTOR = "css_css_selector_invalid_according_to_the_selector_grammar_invali_b4ff00"
    private const val RULE_UNKNOWN_PROPERTY = "css_css_unknown_or_invalid_property_name_declaration_is_discarded"
    private const val RULE_INVALID_VALUE = "css_css_property_value_does_not_match_the_property_s_required_val_149a29"

    private val MISSING_SEMI_LINE_REGEX = Regex("""(?m)([a-zA-Z0-9_%)'"#\-]+)[ \t]*\r?\n[ \t]*([a-zA-Z_-][a-zA-Z0-9_-]*[ \t]*:)""")
    private val NUMBER_REGEX = Regex("""^-?\d+(\.\d+)?$""")
    private val INT_REGEX = Regex("""^-?\d+$""")

    override fun detect(input: DiagnosticInput): List<DiagnosticIssue> {
        val content = input.content
        val lineIndex = LineIndex(content)
        val issues = mutableListOf<DiagnosticIssue>()

        fun emit(
            ruleId: String,
            identifier: String,
            offset: Int,
            endOffset: Int,
            msgRo: String,
            msgEn: String,
            severity: IssueSeverity = IssueSeverity.ERROR,
            stage: DiagnosticStage = DiagnosticStage.PARSE_ERROR,
            quickFix: DiagnosticQuickFix? = null
        ) {
            val guide = DiagnosticLibrary.findByRuleId(ruleId)
            val safeOff = offset.coerceIn(0, content.length)
            val safeEnd = endOffset.coerceIn(safeOff, content.length)
            val (l, c) = lineIndex.lineAndColumn(safeOff)
            val (el, ec) = lineIndex.lineAndColumn(safeEnd)
            issues.add(
                DiagnosticIssue(
                    severity = severity,
                    fileName = input.fileName,
                    relativePath = input.relativePath,
                    line = l,
                    column = c,
                    offset = safeOff,
                    endLine = el,
                    endColumn = ec,
                    endOffset = safeEnd,
                    language = CodeLanguage.CSS,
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

        // Mask comments and strings with spaces of identical length so offsets stay exact!
        val masked = maskCommentsAndStrings(content)
        val n = masked.length

        // Pass 1: brace matching & collect block tree
        val openBraces = ArrayDeque<Int>()
        val blocks = mutableListOf<BlockSpan>()
        for (i in 0 until n) {
            when (masked[i]) {
                '{' -> openBraces.addLast(i)
                '}' -> {
                    if (openBraces.isEmpty()) {
                        emit(
                            RULE_UNMATCHED_BRACE,
                            "CSS: Unmatched or missing closing brace in a style rule or nested block",
                            i,
                            i + 1,
                            "Acoladă CSS '}' suplimentară (fără '{' pereche).",
                            "Unexpected closing CSS brace '}' with no matching '{'."
                        )
                    } else {
                        val openIdx = openBraces.removeLast()
                        blocks.add(BlockSpan(openIdx, i))
                    }
                }
            }
        }
        while (openBraces.isNotEmpty()) {
            val openIdx = openBraces.removeLast()
            val fix = DiagnosticUtils.buildQuickFix(
                content = content,
                contentHash = input.contentHash,
                id = "fix_css_close_brace_$openIdx",
                labelRo = "Adaugă '}' lipsă la final",
                labelEn = "Insert missing '}' at EOF",
                descriptionRo = "Închide blocul CSS deschis la linia ${lineIndex.lineOf(openIdx)}.",
                descriptionEn = "Closes the CSS block opened on line ${lineIndex.lineOf(openIdx)}.",
                startOffset = content.length,
                endOffset = content.length,
                replacement = "\n}"
            )
            emit(
                RULE_UNMATCHED_BRACE,
                "CSS: Unmatched or missing closing brace in a style rule or nested block",
                openIdx,
                openIdx + 1,
                "Acoladă CSS '{' rămasă neînchisă.",
                "Unclosed opening CSS brace '{'.",
                quickFix = fix
            )
        }

        // Pass 2: validate headers/at-rules/selectors and declaration bodies
        val sortedBlocks = blocks.sortedBy { it.openBrace }
        val parentRanges = sortedBlocks.map { it.openBrace to it.closeBrace }

        for (block in sortedBlocks) {
            val headerStart = findHeaderStart(masked, block.openBrace)
            val rawHeader = content.substring(headerStart, block.openBrace)
            val maskedHeader = masked.substring(headerStart, block.openBrace)
            val trimmedHeader = maskedHeader.trim()
            val headerOffset = headerStart + maskedHeader.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)

            val hasNestedBlock = sortedBlocks.any { it.openBrace > block.openBrace && it.closeBrace < block.closeBrace }

            if (trimmedHeader.startsWith("@")) {
                val atName = extractAtRuleName(trimmedHeader)
                val prelude = trimmedHeader.removePrefix("@$atName").trim()
                if (atName in KNOWN_AT_RULES_STATEMENT_ONLY) {
                    emit(
                        RULE_MALFORMED_AT_RULE,
                        "CSS: Malformed at-rule prelude or at-rule block (@$atName)",
                        headerOffset,
                        block.openBrace,
                        "Regula '@$atName' nu acceptă un bloc '{...}', ci se termină cu ';'.",
                        "At-rule '@$atName' must end with ';' and cannot contain a '{...}' block."
                    )
                } else if (atName in KNOWN_AT_RULES_PRELUDE_REQUIRED && prelude.isEmpty()) {
                    emit(
                        RULE_MALFORMED_AT_RULE,
                        "CSS: Malformed at-rule prelude or at-rule block (@$atName)",
                        headerOffset,
                        block.openBrace,
                        "Regula '@$atName' necesită o condiție sau un identificator înainte de '{'.",
                        "At-rule '@$atName' requires a prelude before '{'."
                    )
                }
                if (atName == "property") {
                    validatePropertyAtRule(content, masked, block, headerOffset, ::emit)
                }
            } else {
                // Style rule selector
                val selectorTrim = rawHeader.trim()
                if (selectorTrim.isEmpty()) {
                    emit(
                        RULE_INVALID_SELECTOR,
                        "CSS: Selector invalid according to the selector grammar",
                        headerOffset,
                        block.openBrace + 1,
                        "Bloc CSS fără selector valid înainte de '{'.",
                        "CSS style block has an empty selector before '{'."
                    )
                } else if (isInvalidSelector(trimmedHeader)) {
                    emit(
                        RULE_INVALID_SELECTOR,
                        "CSS: Selector invalid according to the selector grammar",
                        headerOffset,
                        block.openBrace,
                        "Selector CSS invalid: '${selectorTrim.take(48)}'.",
                        "Invalid CSS selector syntax: '${selectorTrim.take(48)}'."
                    )
                }
            }

            // Skip declaration scanning inside wrapper at-rules that hold nested rules
            val isAtWrapper = trimmedHeader.startsWith("@") && extractAtRuleName(trimmedHeader) in KNOWN_AT_RULES_BLOCK
            if (!isAtWrapper && !hasNestedBlock) {
                validateDeclarations(
                    content = content,
                    masked = masked,
                    contentHash = input.contentHash,
                    bodyStart = block.openBrace + 1,
                    bodyEnd = block.closeBrace,
                    emit = ::emit
                )
            }
        }

        // Check top-level statement at-rules missing ';' or wrongly using ';'
        scanTopLevelStatementAtRules(masked, parentRanges, ::emit)

        return issues
    }

    private data class BlockSpan(val openBrace: Int, val closeBrace: Int)

    private fun maskCommentsAndStrings(content: String): String {
        val chars = content.toCharArray()
        val n = chars.size
        var i = 0
        while (i < n) {
            val c = chars[i]
            val next = if (i + 1 < n) chars[i + 1] else '\u0000'
            if (c == '/' && next == '*') {
                chars[i] = ' '; chars[i + 1] = ' '; i += 2
                while (i < n) {
                    if (chars[i] == '*' && i + 1 < n && chars[i + 1] == '/') {
                        chars[i] = ' '; chars[i + 1] = ' '; i += 2; break
                    }
                    if (chars[i] != '\n') chars[i] = ' '
                    i++
                }
                continue
            }
            if (c == '"' || c == '\'') {
                val q = c
                chars[i] = ' '
                i++
                var esc = false
                while (i < n) {
                    val sc = chars[i]
                    if (esc) {
                        if (sc != '\n') chars[i] = ' '
                        esc = false
                    } else if (sc == '\\') {
                        chars[i] = ' '
                        esc = true
                    } else if (sc == q) {
                        chars[i] = ' '
                        i++
                        break
                    } else if (sc != '\n') {
                        chars[i] = ' '
                    }
                    i++
                }
                continue
            }
            i++
        }
        return String(chars)
    }

    private fun findHeaderStart(masked: String, openBrace: Int): Int {
        var p = openBrace - 1
        while (p >= 0) {
            val c = masked[p]
            if (c == '{' || c == '}' || c == ';') return p + 1
            p--
        }
        return 0
    }

    private fun extractAtRuleName(trimmedAtHeader: String): String {
        var p = 1
        while (p < trimmedAtHeader.length && (trimmedAtHeader[p].isLetterOrDigit() || trimmedAtHeader[p] == '-')) p++
        return trimmedAtHeader.substring(1, p).lowercase()
    }

    private fun isInvalidSelector(maskedTrimmed: String): Boolean {
        if (maskedTrimmed.isEmpty()) return true
        // Unbalanced '(' or '[' in selector
        var paren = 0
        var bracket = 0
        for (c in maskedTrimmed) {
            when (c) {
                '(' -> paren++
                ')' -> if (--paren < 0) return true
                '[' -> bracket++
                ']' -> if (--bracket < 0) return true
            }
        }
        if (paren != 0 || bracket != 0) return true
        if (maskedTrimmed.endsWith(",") || maskedTrimmed.endsWith(">") || maskedTrimmed.endsWith("+") || maskedTrimmed.endsWith("~")) {
            return true
        }
        if (maskedTrimmed.startsWith(",") || maskedTrimmed.startsWith(">") || maskedTrimmed.startsWith("+") || maskedTrimmed.startsWith("~")) {
            return true
        }
        if (Regex(""">\s*>|\+\s*\+|~\s*~|,\s*,""").containsMatchIn(maskedTrimmed)) {
            return true
        }
        return false
    }

    private fun validatePropertyAtRule(
        content: String,
        masked: String,
        block: BlockSpan,
        headerOffset: Int,
        emit: (String, String, Int, Int, String, String, IssueSeverity, DiagnosticStage, DiagnosticQuickFix?) -> Unit
    ) {
        val body = content.substring(block.openBrace + 1, block.closeBrace)
        val syntaxRegex = Regex("""(?i)\bsyntax\s*:\s*([^;}\r\n]+)""")
        val match = syntaxRegex.find(body)
        if (match == null) {
            emit(
                RULE_PROPERTY_SYNTAX,
                "CSS: Missing or invalid required syntax descriptor in an @property rule",
                headerOffset,
                block.closeBrace + 1,
                "Regula @property trebuie să includă descriptorul obligatoriu 'syntax'.",
                "@property rule is missing the required 'syntax' descriptor.",
                IssueSeverity.ERROR,
                DiagnosticStage.PARSE_ERROR,
                null
            )
            return
        }
        val rawVal = match.groupValues[1].trim()
        val unquoted = if (rawVal.length >= 2 &&
            ((rawVal.startsWith("\"") && rawVal.endsWith("\"")) ||
                (rawVal.startsWith("'") && rawVal.endsWith("'")))
        ) {
            rawVal.substring(1, rawVal.length - 1).trim()
        } else {
            null
        }
        val validSyntax = unquoted != null && unquoted.isNotEmpty() &&
            unquoted.split("|").all { part ->
                val p = part.trim().trimEnd('+', '#')
                p in VALID_PROPERTY_SYNTAX_TOKENS || Regex("""^[a-zA-Z_-][a-zA-Z0-9_-]*$""").matches(p)
            }
        if (!validSyntax) {
            val valStart = block.openBrace + 1 + match.groups[1]!!.range.first
            emit(
                RULE_PROPERTY_SYNTAX,
                "CSS: Missing or invalid required syntax descriptor in an @property rule",
                valStart,
                valStart + rawVal.length,
                "Descriptorul 'syntax' din @property este invalid: '$rawVal' (folosește ex: \"<color>\").",
                "Invalid @property 'syntax' descriptor value: '$rawVal' (expected quoted syntax like \"<color>\").",
                IssueSeverity.ERROR,
                DiagnosticStage.PARSE_ERROR,
                null
            )
        }
    }

    private fun validateDeclarations(
        content: String,
        masked: String,
        contentHash: String,
        bodyStart: Int,
        bodyEnd: Int,
        emit: (String, String, Int, Int, String, String, IssueSeverity, DiagnosticStage, DiagnosticQuickFix?) -> Unit
    ) {
        val maskedBody = masked.substring(bodyStart, bodyEnd)
        val rawBody = content.substring(bodyStart, bodyEnd)

        // Split declarations on ';' (top level)
        var start = 0
        var parenDepth = 0
        for (i in 0..maskedBody.length) {
            val isEnd = i == maskedBody.length
            val ch = if (isEnd) ';' else maskedBody[i]
            if (!isEnd) {
                if (ch == '(') parenDepth++
                else if (ch == ')') parenDepth = (parenDepth - 1).coerceAtLeast(0)
            }
            if (ch == ';' && parenDepth == 0) {
                val segStart = bodyStart + start
                val segRaw = rawBody.substring(start, i)
                val segMasked = maskedBody.substring(start, i)
                if (segMasked.isNotBlank()) {
                    val colonIdx = segMasked.indexOf(':')
                    if (colonIdx > 0) {
                        val propTrim = segMasked.substring(0, colonIdx).trim()
                        val propOffset = segStart + segMasked.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
                        val valStartInSeg = colonIdx + 1
                        val valRaw = segRaw.substring(valStartInSeg).trim()
                        val valMasked = segMasked.substring(valStartInSeg).trim()
                        val valOffset = segStart + valStartInSeg +
                            segRaw.substring(valStartInSeg).indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)

                        // Detect missing semicolon across lines within the same declaration chunk
                        val missingSemi = MISSING_SEMI_LINE_REGEX.find(valRaw)
                        val nextPropName = missingSemi?.groupValues?.getOrNull(2)?.trimEnd(':', ' ', '\t')?.lowercase()
                        val looksLikeNextDecl = nextPropName != null &&
                            (nextPropName.startsWith("--") || nextPropName.startsWith("-") || nextPropName in STANDARD_CSS_PROPERTIES)

                        if (missingSemi != null && looksLikeNextDecl && !valRaw.contains("url(", ignoreCase = true)) {
                            val prevTokenEnd = valOffset + missingSemi.groups[1]!!.range.last + 1
                            val fix = DiagnosticUtils.buildQuickFix(
                                content = content,
                                contentHash = contentHash,
                                id = "fix_css_semi_$prevTokenEnd",
                                labelRo = "Inserează ';' la finalul declarației",
                                labelEn = "Insert missing ';'",
                                descriptionRo = "Adaugă punct și virgulă ';' înainte de '$nextPropName:'.",
                                descriptionEn = "Inserts missing ';' before '$nextPropName:'.",
                                startOffset = prevTokenEnd,
                                endOffset = prevTokenEnd,
                                replacement = ";"
                            )
                            emit(
                                RULE_MISSING_SEMICOLON,
                                "CSS: Missing semicolon between declarations",
                                prevTokenEnd,
                                (prevTokenEnd + 1).coerceAtMost(content.length),
                                "Lipsește ';' între declarația '$propTrim' și '$nextPropName'.",
                                "Missing ';' between '$propTrim' and '$nextPropName' declarations.",
                                IssueSeverity.ERROR,
                                DiagnosticStage.PARSE_ERROR,
                                fix
                            )
                        } else {
                            // Strictly skip custom properties (--*) and vendor prefixes (-webkit-*, etc.)
                            val propLower = propTrim.lowercase()
                            val isCustom = propLower.startsWith("--")
                            val isVendor = !isCustom && propLower.startsWith("-")
                            if (!isCustom && !isVendor && Regex("^[a-zA-Z-]+$").matches(propLower)) {
                                if (propLower !in STANDARD_CSS_PROPERTIES) {
                                    emit(
                                        RULE_UNKNOWN_PROPERTY,
                                        "CSS: Unknown or invalid property name ('$propLower')",
                                        propOffset,
                                        propOffset + propTrim.length,
                                        "Proprietate CSS necunoscută '$propLower' (poate fi ignorată de browser).",
                                        "Unknown CSS property '$propLower' (may be discarded by browsers).",
                                        IssueSeverity.WARNING,
                                        DiagnosticStage.STATIC_WARNING,
                                        null
                                    )
                                } else {
                                    validateCorePropertyValue(
                                        propLower = propLower,
                                        rawValue = valRaw,
                                        valOffset = valOffset,
                                        emit = emit
                                    )
                                }
                            }
                        }
                    }
                }
                start = i + 1
            }
        }
    }

    private fun validateCorePropertyValue(
        propLower: String,
        rawValue: String,
        valOffset: Int,
        emit: (String, String, Int, Int, String, String, IssueSeverity, DiagnosticStage, DiagnosticQuickFix?) -> Unit
    ) {
        val cleaned = rawValue
            .replace(Regex("""!important\s*$""", RegexOption.IGNORE_CASE), "")
            .trim()
            .lowercase()
        if (cleaned.isEmpty()) return
        if (cleaned in CSS_WIDE_KEYWORDS) return
        // Skip dynamic CSS functions (never false-positive var(), calc(), env(), clamp(), etc.)
        if (cleaned.contains("var(") || cleaned.contains("calc(") || cleaned.contains("env(") ||
            cleaned.contains("clamp(") || cleaned.contains("min(") || cleaned.contains("max(") ||
            cleaned.contains("attr(")
        ) {
            return
        }

        val allowed = ENUM_VALUE_GRAMMARS[propLower]
        if (allowed != null && cleaned !in allowed) {
            emit(
                RULE_INVALID_VALUE,
                "CSS: Property value does not match '$propLower' grammar ('$cleaned')",
                valOffset,
                valOffset + rawValue.length,
                "Valoarea '$cleaned' nu este validă pentru proprietatea '$propLower'.",
                "Value '$cleaned' is invalid for CSS property '$propLower'.",
                IssueSeverity.ERROR,
                DiagnosticStage.PARSE_ERROR,
                null
            )
            return
        }

        when (propLower) {
            "opacity" -> {
                val ok = if (cleaned.endsWith("%")) {
                    cleaned.dropLast(1).toDoubleOrNull()?.let { it in 0.0..100.0 } == true
                } else {
                    NUMBER_REGEX.matches(cleaned) && cleaned.toDoubleOrNull()?.let { it in 0.0..1.0 } == true
                }
                if (!ok) {
                    emit(
                        RULE_INVALID_VALUE,
                        "CSS: Property value does not match 'opacity' grammar ('$cleaned')",
                        valOffset,
                        valOffset + rawValue.length,
                        "Valoarea 'opacity' trebuie să fie între 0 și 1 (sau 0%–100%), nu '$cleaned'.",
                        "CSS 'opacity' must be between 0 and 1 (or 0%–100%), got '$cleaned'.",
                        IssueSeverity.ERROR,
                        DiagnosticStage.PARSE_ERROR,
                        null
                    )
                }
            }
            "z-index" -> {
                if (cleaned != "auto" && !INT_REGEX.matches(cleaned)) {
                    emit(
                        RULE_INVALID_VALUE,
                        "CSS: Property value does not match 'z-index' grammar ('$cleaned')",
                        valOffset,
                        valOffset + rawValue.length,
                        "Valoarea 'z-index' trebuie să fie un număr întreg sau 'auto', nu '$cleaned'.",
                        "CSS 'z-index' must be an integer or 'auto', got '$cleaned'.",
                        IssueSeverity.ERROR,
                        DiagnosticStage.PARSE_ERROR,
                        null
                    )
                }
            }
            "font-weight" -> {
                val keywords = setOf("normal", "bold", "bolder", "lighter")
                val validNum = NUMBER_REGEX.matches(cleaned) && cleaned.toDoubleOrNull()?.let { it in 1.0..1000.0 } == true
                if (cleaned !in keywords && !validNum) {
                    emit(
                        RULE_INVALID_VALUE,
                        "CSS: Property value does not match 'font-weight' grammar ('$cleaned')",
                        valOffset,
                        valOffset + rawValue.length,
                        "Valoarea 'font-weight' invalidă: '$cleaned' (folosește ex: normal, bold, 400–700).",
                        "Invalid CSS 'font-weight' value: '$cleaned' (expected normal, bold, or 1–1000).",
                        IssueSeverity.ERROR,
                        DiagnosticStage.PARSE_ERROR,
                        null
                    )
                }
            }
        }
    }

    private fun scanTopLevelStatementAtRules(
        masked: String,
        blockRanges: List<Pair<Int, Int>>,
        emit: (String, String, Int, Int, String, String, IssueSeverity, DiagnosticStage, DiagnosticQuickFix?) -> Unit
    ) {
        fun isInsideAnyBlock(pos: Int): Boolean =
            blockRanges.any { (open, close) -> pos > open && pos < close }

        val regex = Regex("""@([a-zA-Z-]+)([^;{}\r\n]*);""")
        regex.findAll(masked).forEach { m ->
            if (isInsideAnyBlock(m.range.first)) return@forEach
            val name = m.groupValues[1].lowercase()
            val prelude = m.groupValues[2].trim()
            if (name in KNOWN_AT_RULES_PRELUDE_REQUIRED && prelude.isEmpty()) {
                emit(
                    RULE_MALFORMED_AT_RULE,
                    "CSS: Malformed at-rule prelude or at-rule block (@$name)",
                    m.range.first,
                    m.range.last + 1,
                    "Regula '@$name' nu are parametrii obligatorii.",
                    "At-rule '@$name' is missing its required prelude.",
                    IssueSeverity.ERROR,
                    DiagnosticStage.PARSE_ERROR,
                    null
                )
            }
        }
    }
}
