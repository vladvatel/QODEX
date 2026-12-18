package com.example.qodex.engine

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.EditorThemePalette

class SyntaxHighlightingTransformation(
    private val language: CodeLanguage,
    private val palette: EditorThemePalette
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val highlighted = SyntaxHighlighter.highlight(text.text, language, palette)
        return TransformedText(highlighted, OffsetMapping.Identity)
    }
}

object SyntaxHighlighter {

    private val pythonKeywords = setOf(
        "def", "class", "import", "from", "as", "return", "if", "elif", "else",
        "for", "while", "in", "is", "not", "and", "or", "True", "False", "None",
        "try", "except", "finally", "with", "assert", "pass", "break", "continue", "lambda", "async", "await"
    )

    private val kotlinJavaKeywords = setOf(
        "package", "import", "fun", "val", "var", "class", "interface", "object", "enum",
        "data", "sealed", "return", "if", "else", "when", "for", "while", "in", "is",
        "true", "false", "null", "try", "catch", "finally", "public", "private", "protected",
        "override", "suspend", "void", "static", "final", "new", "extends", "implements"
    )

    private val jsPhpRustKeywords = setOf(
        "const", "let", "var", "function", "return", "if", "else", "for", "while",
        "switch", "case", "break", "continue", "true", "false", "null", "undefined",
        "import", "export", "from", "class", "async", "await", "fn", "mut", "pub",
        "struct", "impl", "use", "mod", "match", "echo", "require", "def", "end"
    )

    private val cCppKeywords = setOf(
        "int", "float", "double", "char", "void", "bool", "long", "short", "unsigned",
        "const", "struct", "class", "public", "private", "return", "if", "else",
        "for", "while", "switch", "case", "break", "include", "define", "nullptr", "true", "false"
    )

    private val typescriptOnlyKeywords = setOf(
        "interface", "type", "enum", "implements", "declare", "namespace", "readonly",
        "keyof", "infer", "as", "satisfies", "unknown", "never", "any", "public", "private", "protected"
    )

    private val builtinTypes = setOf(
        "str", "int", "float", "bool", "list", "dict", "String", "Int", "Boolean",
        "List", "Map", "Unit", "Any", "Array", "Promise", "Record", "number", "string",
        "boolean", "void", "document", "window", "console", "canvas", "ctx"
    )

    private val commentRegexHash = Regex("#[^\\n]*")
    private val commentRegexSlash = Regex("//[^\\n]*")
    private val blockCommentRegex = Regex("/\\*[\\s\\S]*?\\*/")
    private val htmlCommentRegex = Regex("<!--[\\s\\S]*?-->")
    private val stringRegex = Regex("(\"([^\"\\\\]|\\\\.)*\")|('([^'\\\\]|\\\\.)*')")
    private val numberRegex = Regex("\\b\\d+(\\.\\d+)?\\b")
    private val wordRegex = Regex("\\b[A-Za-z_][A-Za-z0-9_]*\\b")
    private val htmlTagRegex = Regex("</?[A-Za-z][A-Za-z0-9-]*|>")
    private val functionCallRegex = Regex("\\b([A-Za-z_][A-Za-z0-9_]*)\\s*(?=\\()")
    private val jsonKeyRegex = Regex("\"([^\"\\\\]|\\\\.)*\"\\s*(?=:)")
    private val bracketRegex = Regex("[{}\\[\\]()]")

    fun highlight(source: String, language: CodeLanguage, palette: EditorThemePalette): AnnotatedString {
        return buildAnnotatedString {
            append(source)
            if (source.isEmpty()) return@buildAnnotatedString

            // Base editor text color
            addStyle(SpanStyle(color = palette.editorText), 0, source.length)

            // Brackets
            bracketRegex.findAll(source).forEach { match ->
                addStyle(
                    SpanStyle(color = palette.bracketColor, fontWeight = FontWeight.SemiBold),
                    match.range.first,
                    match.range.last + 1
                )
            }

            // Numbers
            numberRegex.findAll(source).forEach { match ->
                addStyle(SpanStyle(color = palette.numberColor), match.range.first, match.range.last + 1)
            }

            if (language == CodeLanguage.HTML) {
                htmlTagRegex.findAll(source).forEach { match ->
                    addStyle(
                        SpanStyle(color = palette.keywordColor, fontWeight = FontWeight.SemiBold),
                        match.range.first,
                        match.range.last + 1
                    )
                }
            }

            // Function calls
            functionCallRegex.findAll(source).forEach { match ->
                val group = match.groups[1] ?: return@forEach
                addStyle(SpanStyle(color = palette.functionColor), group.range.first, group.range.last + 1)
            }

            // Keywords & types
            val keywords = when (language) {
                CodeLanguage.PYTHON, CodeLanguage.RUBY, CodeLanguage.PERL -> pythonKeywords + jsPhpRustKeywords
                CodeLanguage.KOTLIN, CodeLanguage.JAVA -> kotlinJavaKeywords
                CodeLanguage.C, CodeLanguage.CPP -> cCppKeywords
                CodeLanguage.JAVASCRIPT, CodeLanguage.RUST, CodeLanguage.PHP -> jsPhpRustKeywords
                CodeLanguage.TYPESCRIPT -> jsPhpRustKeywords + typescriptOnlyKeywords
                CodeLanguage.JSON -> setOf("true", "false", "null")
                else -> emptySet()
            }

            if (keywords.isNotEmpty() || language != CodeLanguage.TEXT) {
                wordRegex.findAll(source).forEach { match ->
                    val word = match.value
                    when {
                        word in keywords -> addStyle(
                            SpanStyle(color = palette.keywordColor, fontWeight = FontWeight.SemiBold),
                            match.range.first,
                            match.range.last + 1
                        )
                        word in builtinTypes -> addStyle(
                            SpanStyle(color = palette.typeColor),
                            match.range.first,
                            match.range.last + 1
                        )
                    }
                }
            }

            // Strings (applied after keywords so strings override keywords inside quotes)
            stringRegex.findAll(source).forEach { match ->
                addStyle(SpanStyle(color = palette.stringColor), match.range.first, match.range.last + 1)
            }

            // JSON keys override string color
            if (language == CodeLanguage.JSON) {
                jsonKeyRegex.findAll(source).forEach { match ->
                    val endQuote = source.indexOf('"', match.range.first + 1)
                    if (endQuote > match.range.first) {
                        addStyle(
                            SpanStyle(color = palette.functionColor, fontWeight = FontWeight.Medium),
                            match.range.first,
                            endQuote + 1
                        )
                    }
                }
            }

            // Comments (highest priority)
            when (language) {
                CodeLanguage.PYTHON, CodeLanguage.RUBY, CodeLanguage.PERL -> {
                    commentRegexHash.findAll(source).forEach { match ->
                        addStyle(
                            SpanStyle(color = palette.commentColor, fontStyle = FontStyle.Italic),
                            match.range.first,
                            match.range.last + 1
                        )
                    }
                }
                CodeLanguage.HTML -> {
                    htmlCommentRegex.findAll(source).forEach { match ->
                        addStyle(
                            SpanStyle(color = palette.commentColor, fontStyle = FontStyle.Italic),
                            match.range.first,
                            match.range.last + 1
                        )
                    }
                }
                else -> {
                    blockCommentRegex.findAll(source).forEach { match ->
                        addStyle(
                            SpanStyle(color = palette.commentColor, fontStyle = FontStyle.Italic),
                            match.range.first,
                            match.range.last + 1
                        )
                    }
                    commentRegexSlash.findAll(source).forEach { match ->
                        addStyle(
                            SpanStyle(color = palette.commentColor, fontStyle = FontStyle.Italic),
                            match.range.first,
                            match.range.last + 1
                        )
                    }
                }
            }
        }
    }
}
