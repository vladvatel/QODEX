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
    TYPESCRIPT("TypeScript", listOf("ts", "tsx")),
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

enum class ToolbarDensity(val labelRo: String, val labelEn: String, val buttonHeightDp: Int, val iconSizeDp: Int) {
    COMPACT("Compact", "Compact", 34, 16),
    NORMAL("Normal", "Normal", 40, 18),
    LARGE("Mare", "Large", 46, 20);

    companion object {
        fun fromName(value: String?): ToolbarDensity =
            entries.firstOrNull { it.name == value } ?: NORMAL
    }
}

data class CustomQuickItem(
    val label: String,
    val insertText: String
)

object DefaultIdePresets {
    val defaultOpenFiles = listOf("main.py", "test.py", "config.json")
    const val MAX_EXTRA_DEFAULT_FILES = 15

    val defaultQuickKeys = listOf(
        CustomQuickItem("TAB", "    "),
        CustomQuickItem("{}", "{}"),
        CustomQuickItem("()", "()"),
        CustomQuickItem("[]", "[]"),
        CustomQuickItem("\"", "\"\""),
        CustomQuickItem(":", ":"),
        CustomQuickItem(";", ";"),
        CustomQuickItem("=", " = "),
        CustomQuickItem("->", " -> ")
    )

    val defaultCustomCompletions = listOf(
        CustomQuickItem("def", "def name():\n    "),
        CustomQuickItem("class", "class Name:\n    "),
        CustomQuickItem("print", "print()"),
        CustomQuickItem("import", "import "),
        CustomQuickItem("return", "return ")
    )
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
    val minimapWidthDp: Int = 58,
    val codeCompletionEnabled: Boolean = true,
    val showQuickKeysBar: Boolean = true,
    val useBuiltInLanguageCompletions: Boolean = true,
    val customQuickKeys: List<CustomQuickItem> = DefaultIdePresets.defaultQuickKeys,
    val customCompletions: List<CustomQuickItem> = DefaultIdePresets.defaultCustomCompletions,
    val showLineNumbers: Boolean = true,
    val showBreakpointDots: Boolean = true,
    // Action Toolbar & Tabs & Status bar customization (Errors badge is always locked ON)
    val toolbarDensity: ToolbarDensity = ToolbarDensity.NORMAL,
    val showToolbarExplorer: Boolean = true,
    val showToolbarRun: Boolean = true,
    val showToolbarDebug: Boolean = true,
    val showToolbarPreview: Boolean = true,
    val showToolbarFormat: Boolean = true,
    val showToolbarFind: Boolean = true,
    val showToolbarUndoRedo: Boolean = true,
    val showTabStrip: Boolean = true,
    val tabMaxWidthDp: Int = 210,
    val showStatusBar: Boolean = true,
    val showStatusTerminalToggle: Boolean = true,
    val showStatusFilePath: Boolean = true,
    val showStatusLanguage: Boolean = true,
    val showStatusCursorPos: Boolean = true,
    val showStatusSaveState: Boolean = true,
    // Default startup files (3 base + up to 15 additional)
    val defaultOpenFiles: List<String> = DefaultIdePresets.defaultOpenFiles,
    // Terminal customization
    val terminalFont: EditorFontChoice = EditorFontChoice.JETBRAINS_MONO,
    val terminalFontSizeSp: Float = 12f,
    val terminalHeightDp: Int = 145,
    val terminalPromptPrefix: String = "qodex@offline:~$",
    val terminalShowExitCodes: Boolean = true,
    val terminalVisibleByDefault: Boolean = true,
    val saveTerminalHistory: Boolean = true,
    // Full Color Overrides (key = ColorTargetKey.name, value = ARGB Long)
    val colorOverrides: Map<String, Long> = emptyMap(),
    // Security
    val sandboxIsolationEnabled: Boolean = true,
    val sandboxMaxMemoryMb: Int = 256,
    val sandboxControlledFileAccess: Boolean = true,
    val sandboxRestrictNetwork: Boolean = true
)

enum class RuntimeInstallStatus { ACTIVE, INTEGRATION_READY, NOT_INSTALLED }

data class LanguageRuntimeSpec(
    val id: String,
    val name: String,
    val shortDescriptionRo: String,
    val shortDescriptionEn: String,
    val runtimeVersion: String?,
    val status: RuntimeInstallStatus,
    val plannedEngineName: String,
    val supportsDebugInFuture: Boolean = true,
    val androidStrategyRo: String = "",
    val androidStrategyEn: String = "",
    val pendingNativeStepsRo: List<String> = emptyList(),
    val pendingNativeStepsEn: List<String> = emptyList()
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
    const val MONTHLY_PRICE = "15,99 RON"
    const val ANNUAL_PRICE = "124,99 RON"
    const val LIFETIME_PRICE = "649,99 RON"

    val plans = listOf(
        PremiumPlanSpec(
            id = "monthly",
            priceDisplay = MONTHLY_PRICE,
            billingCycleRo = "/lună",
            billingCycleEn = "/month",
            isHighlighted = true
        ),
        PremiumPlanSpec(
            id = "annual",
            priceDisplay = ANNUAL_PRICE,
            billingCycleRo = "/an",
            billingCycleEn = "/year",
            isHighlighted = false
        ),
        PremiumPlanSpec(
            id = "lifetime",
            priceDisplay = LIFETIME_PRICE,
            billingCycleRo = "",
            billingCycleEn = "",
            isHighlighted = false
        )
    )
}
