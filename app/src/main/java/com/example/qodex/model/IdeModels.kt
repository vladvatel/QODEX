package com.example.qodex.model

import java.util.UUID

enum class CodeLanguage(
    val displayName: String,
    val extensions: List<String>,
    val supportsWebPreview: Boolean = false
) {
    PYTHON("Python", listOf("py")),
    KOTLIN("Kotlin", listOf("kt", "kts")),
    JAVA("Java", listOf("java")),
    JAVASCRIPT("JavaScript", listOf("js", "mjs")),
    C("C", listOf("c", "h")),
    CPP("C++", listOf("cpp", "cc", "hpp")),
    RUST("Rust", listOf("rs")),
    PERL("Perl", listOf("pl", "pm")),
    PHP("PHP", listOf("php")),
    RUBY("Ruby", listOf("rb")),
    HTML("HTML", listOf("html", "htm"), supportsWebPreview = true),
    CSS("CSS", listOf("css"), supportsWebPreview = true),
    JSON("JSON", listOf("json")),
    TEXT("Text", listOf("txt", "md", "log"));

    companion object {
        fun fromFileName(fileName: String): CodeLanguage {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return entries.firstOrNull { ext in it.extensions } ?: TEXT
        }
    }
}

data class ProjectInfo(
    val id: String,
    val name: String,
    val rootPath: String,
    val lastModifiedMillis: Long
)

data class FileNode(
    val name: String,
    val relativePath: String,
    val absolutePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val language: CodeLanguage,
    val children: List<FileNode> = emptyList()
)

data class EditorTab(
    val filePath: String,
    val relativePath: String,
    val fileName: String,
    val content: String,
    val savedContent: String,
    val language: CodeLanguage,
    val cursorLine: Int = 1,
    val cursorColumn: Int = 1,
    val selectionOffset: Int = 0,
    val breakpoints: Set<Int> = emptySet(),
    val undoStack: List<String> = emptyList(),
    val redoStack: List<String> = emptyList()
) {
    val isDirty: Boolean get() = content != savedContent
}

enum class IssueSeverity { ERROR, WARNING, INFORMATION }

data class DiagnosticIssue(
    val id: String = UUID.randomUUID().toString(),
    val severity: IssueSeverity,
    val fileName: String,
    val relativePath: String,
    val line: Int,
    val messageRo: String,
    val messageEn: String
)

enum class TerminalEntryType { COMMAND, OUTPUT, ERROR, INFO, EXIT_CODE }

data class TerminalEntry(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val type: TerminalEntryType,
    val exitCode: Int? = null
)

enum class EditorFontChoice(val label: String) {
    JETBRAINS_MONO("JetBrains Mono"),
    ROBOTO_MONO("Roboto Mono");

    companion object {
        fun fromName(value: String?): EditorFontChoice =
            entries.firstOrNull { it.name == value } ?: JETBRAINS_MONO
    }
}

data class IdeSettings(
    val themeId: IdeThemeId = IdeThemeId.FREE_DARK,
    val appLanguage: AppLanguage = AppLanguage.RO,
    val editorFont: EditorFontChoice = EditorFontChoice.JETBRAINS_MONO,
    val editorFontSizeSp: Float = 14f,
    val lineHeightMultiplier: Float = 1.45f,
    val tabSize: Int = 4,
    val autoSaveEnabled: Boolean = true,
    val codeFormatterEnabled: Boolean = true,
    val showMinimap: Boolean = true,
    val codeCompletionEnabled: Boolean = true,
    val showLineNumbers: Boolean = true,
    val terminalFont: EditorFontChoice = EditorFontChoice.JETBRAINS_MONO,
    val terminalFontSizeSp: Float = 12f,
    val saveTerminalHistory: Boolean = true,
    val sandboxIsolationEnabled: Boolean = true,
    val sandboxMaxMemoryMb: Int = 256,
    val sandboxControlledFileAccess: Boolean = true,
    val sandboxRestrictNetwork: Boolean = true
)

enum class RuntimeInstallStatus { NOT_INSTALLED, INTEGRATION_READY }

data class LanguageRuntimeSpec(
    val id: String,
    val name: String,
    val shortDescriptionRo: String,
    val shortDescriptionEn: String,
    val runtimeVersion: String?,
    val status: RuntimeInstallStatus,
    val plannedEngineName: String,
    val supportsDebugInFuture: Boolean = true
)

data class DebugVariable(
    val name: String,
    val type: String,
    val value: String
)

data class DebuggerState(
    val isSessionPrepared: Boolean = false,
    val statusLabelRo: String = "Pregătit (fără runtime activ)",
    val statusLabelEn: String = "Prepared (no active runtime)",
    val activeFile: String = "",
    val currentLine: Int? = null,
    val variables: List<DebugVariable> = emptyList()
)

data class PremiumPlanSpec(
    val id: String,
    val priceDisplay: String,
    val billingCycleRo: String,
    val billingCycleEn: String,
    val isHighlighted: Boolean = false
)

object PremiumPricingCatalog {
    const val MONTHLY_PRICE = "20,99 RON"
    const val ANNUAL_PRICE = "199,99 RON"
    const val LIFETIME_PRICE = "599,99 RON"

    val plans = listOf(
        PremiumPlanSpec(
            id = "monthly",
            priceDisplay = MONTHLY_PRICE,
            billingCycleRo = "/ lună",
            billingCycleEn = "/ month"
        ),
        PremiumPlanSpec(
            id = "annual",
            priceDisplay = ANNUAL_PRICE,
            billingCycleRo = "/ an",
            billingCycleEn = "/ year",
            isHighlighted = true
        ),
        PremiumPlanSpec(
            id = "lifetime",
            priceDisplay = LIFETIME_PRICE,
            billingCycleRo = "o singură plată",
            billingCycleEn = "one-time"
        )
    )
}
