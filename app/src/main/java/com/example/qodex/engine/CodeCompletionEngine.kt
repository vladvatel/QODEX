package com.example.qodex.engine

import com.example.qodex.model.CodeLanguage

data class CompletionSuggestion(
    val label: String,
    val insertText: String,
    val kind: String
)

object CodeCompletionEngine {

    private val identifierRegex = Regex("\\b[A-Za-z_][A-Za-z0-9_]{2,}\\b")

    fun suggest(
        content: String,
        cursorOffset: Int,
        language: CodeLanguage
    ): List<CompletionSuggestion> {
        val safeOffset = cursorOffset.coerceIn(0, content.length)
        val prefix = extractPrefix(content, safeOffset)

        val baseSuggestions = when (language) {
            CodeLanguage.PYTHON -> listOf(
                CompletionSuggestion("def", "def name():\n    ", "kw"),
                CompletionSuggestion("class", "class Name:\n    ", "kw"),
                CompletionSuggestion("print", "print()", "fn"),
                CompletionSuggestion("import", "import ", "kw"),
                CompletionSuggestion("return", "return ", "kw"),
                CompletionSuggestion("if __name__", "if __name__ == \"__main__\":\n    ", "snip"),
                CompletionSuggestion("for", "for item in items:\n    ", "kw")
            )
            CodeLanguage.KOTLIN -> listOf(
                CompletionSuggestion("fun", "fun name() {\n    \n}", "kw"),
                CompletionSuggestion("val", "val ", "kw"),
                CompletionSuggestion("var", "var ", "kw"),
                CompletionSuggestion("println", "println()", "fn"),
                CompletionSuggestion("when", "when (x) {\n    else -> {}\n}", "kw"),
                CompletionSuggestion("data class", "data class Model()", "snip")
            )
            CodeLanguage.JAVASCRIPT -> listOf(
                CompletionSuggestion("const", "const ", "kw"),
                CompletionSuggestion("function", "function name() {\n  \n}", "kw"),
                CompletionSuggestion("console.log", "console.log()", "fn"),
                CompletionSuggestion("document.getElementById", "document.getElementById(\"\")", "api"),
                CompletionSuggestion("requestAnimationFrame", "requestAnimationFrame()", "api")
            )
            CodeLanguage.TYPESCRIPT -> listOf(
                CompletionSuggestion("interface", "interface Props {\n  id: string;\n}", "kw"),
                CompletionSuggestion("type", "type Result<T> = { ok: true; value: T } | { ok: false; error: string };", "kw"),
                CompletionSuggestion("const", "const value: string = \"\";", "kw"),
                CompletionSuggestion("function", "function run(input: string): void {\n  \n}", "kw"),
                CompletionSuggestion("console.log", "console.log()", "fn")
            )
            CodeLanguage.HTML -> listOf(
                CompletionSuggestion("<div>", "<div></div>", "tag"),
                CompletionSuggestion("<canvas>", "<canvas id=\"stage\" width=\"300\" height=\"160\"></canvas>", "tag"),
                CompletionSuggestion("<script>", "<script></script>", "tag"),
                CompletionSuggestion("<button>", "<button></button>", "tag")
            )
            CodeLanguage.CSS -> listOf(
                CompletionSuggestion("display: flex", "display: flex;", "prop"),
                CompletionSuggestion("background", "background: #0b1220;", "prop"),
                CompletionSuggestion("border-radius", "border-radius: 12px;", "prop"),
                CompletionSuggestion("padding", "padding: 16px;", "prop")
            )
            CodeLanguage.JSON -> listOf(
                CompletionSuggestion("\"key\": \"value\"", "\"key\": \"value\"", "json"),
                CompletionSuggestion("true", "true", "val"),
                CompletionSuggestion("false", "false", "val")
            )
            else -> listOf(
                CompletionSuggestion("return", "return", "kw"),
                CompletionSuggestion("if", "if () {}", "kw")
            )
        }

        val fileIdentifiers = identifierRegex.findAll(content)
            .map { it.value }
            .distinct()
            .filter { it != prefix }
            .take(12)
            .map { CompletionSuggestion(it, it, "id") }
            .toList()

        val combined = (baseSuggestions + fileIdentifiers).distinctBy { it.label }
        return if (prefix.isEmpty()) {
            combined.take(8)
        } else {
            combined.filter { it.label.startsWith(prefix, ignoreCase = true) && it.label != prefix }
                .ifEmpty { combined.filter { it.label.contains(prefix, ignoreCase = true) } }
                .take(8)
        }
    }

    fun extractPrefix(content: String, cursorOffset: Int): String {
        val safeOffset = cursorOffset.coerceIn(0, content.length)
        var start = safeOffset
        while (start > 0 && (content[start - 1].isLetterOrDigit() || content[start - 1] == '_' || content[start - 1] == '<')) {
            start--
        }
        return content.substring(start, safeOffset)
    }
}
