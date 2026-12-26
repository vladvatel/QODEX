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

enum class DiagnosticStage(val labelRo: String, val labelEn: String) {
    PARSE_ERROR("Eroare de parsare", "Parse error"),
    SYNTAX_ERROR("Eroare de sintaxă", "Syntax error"),
    COMPILE_ERROR("Eroare de compilare", "Compile error"),
    TYPE_ERROR("Eroare de tip", "Type error"),
    RUNTIME_ERROR("Eroare la rulare", "Runtime error"),
    STATIC_WARNING("Avertisment static", "Static warning"),
    INFORMATIONAL("Informativ", "Informational")
}

data class DiagnosticQuickFix(
    val id: String,
    val labelRo: String,
    val labelEn: String,
    val descriptionRo: String,
    val descriptionEn: String,
    val startOffset: Int,
    val endOffset: Int,
    val replacement: String,
    val originalSnippet: String,
    val fixedSnippet: String,
    val expectedContentHash: String
)

data class DiagnosticIssue(
    val id: String = UUID.randomUUID().toString(),
    val severity: IssueSeverity,
    val fileName: String,
    val relativePath: String,
    val line: Int?,
    val messageRo: String,
    val messageEn: String,
    val column: Int? = null,
    val offset: Int? = null,
    val endLine: Int? = null,
    val endColumn: Int? = null,
    val endOffset: Int? = null,
    val language: CodeLanguage? = null,
    val stage: DiagnosticStage = DiagnosticStage.SYNTAX_ERROR,
    val ruleId: String? = null,
    val guideId: String? = null,
    val coverageTag: String = "active_detector",
    val titleRo: String? = null,
    val titleEn: String? = null,
    val originalMessage: String? = null,
    val explanationRo: String? = null,
    val explanationEn: String? = null,
    val quickFix: DiagnosticQuickFix? = null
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
    val tierId: String,
    val cycleId: String,
    val priceDisplay: String,
    val billingCycleRo: String,
    val billingCycleEn: String,
    val discountLabel: String? = null,
    val isHighlighted: Boolean = false
)

data class QodexTierCatalogSpec(
    val tierId: String,
    val name: String,
    val taglineRo: String,
    val taglineEn: String,
    val monthlyPrice: String,
    val annualPrice: String,
    val annualDiscountLabel: String,
    val lifetimePrice: String,
    val subscriptionProductId: String,
    val lifetimeProductId: String,
    val isRecommended: Boolean = false,
    val unlocksProIntelligence: Boolean = false,
    val benefitsRo: List<String>,
    val benefitsEn: List<String>
)

object PremiumPricingCatalog {
    const val DEFAULT_DISPLAY_TIER_ID = "plus"

    val tiers: List<QodexTierCatalogSpec> = listOf(
        QodexTierCatalogSpec(
            tierId = "start",
            name = "Start",
            taglineRo = "Experiență fără reclame și editor complet",
            taglineEn = "Ad-free coding with full editor comfort",
            monthlyPrice = "15,99 RON",
            annualPrice = "164,99 RON",
            annualDiscountLabel = "−15%",
            lifetimePrice = "924,99 RON",
            subscriptionProductId = "qodex_start_sub",
            lifetimeProductId = "qodex_start_lifetime",
            benefitsRo = listOf(
                "Fără reclame în aplicație",
                "Organizare locală completă a proiectelor și fișierelor",
                "Import și export ZIP offline",
                "Bibliotecă offline cu 1.074 de diagnostice și ghid fix"
            ),
            benefitsEn = listOf(
                "Ad-free experience across the app",
                "Full local project and file organization",
                "Offline ZIP import and export",
                "Offline library with 1,074 diagnostics and fixed guide"
            )
        ),
        QodexTierCatalogSpec(
            tierId = "go",
            name = "Go",
            taglineRo = "Personalizare vizuală extinsă și teme Premium",
            taglineEn = "Extended visual customization and Premium themes",
            monthlyPrice = "25,99 RON",
            annualPrice = "249,99 RON",
            annualDiscountLabel = "−20%",
            lifetimePrice = "1.399,99 RON",
            subscriptionProductId = "qodex_go_sub",
            lifetimeProductId = "qodex_go_lifetime",
            benefitsRo = listOf(
                "Tot ce include planul Start",
                "Toate temele Premium: Blue, Red, Yellow și Neon",
                "Studio de culori pentru 26 de elemente ale editorului",
                "Personalizare extinsă pentru bară de acțiuni și terminal"
            ),
            benefitsEn = listOf(
                "Everything in Start",
                "All Premium themes: Blue, Red, Yellow, and Neon",
                "Color Studio for 26 editor color targets",
                "Extended toolbar and terminal customization"
            )
        ),
        QodexTierCatalogSpec(
            tierId = "plus",
            name = "Plus",
            taglineRo = "Echilibrul ideal pentru lucru zilnic offline",
            taglineEn = "Best balance for everyday offline coding",
            monthlyPrice = "39,99 RON",
            annualPrice = "384,99 RON",
            annualDiscountLabel = "−20%",
            lifetimePrice = "2.154,99 RON",
            subscriptionProductId = "qodex_plus_sub",
            lifetimeProductId = "qodex_plus_lifetime",
            isRecommended = true,
            benefitsRo = listOf(
                "Tot ce include planul Go",
                "Analiză statică asincronă pe întregul proiect",
                "Previzualizare Web izolată (HTML/CSS/JS) și execuție JS locală",
                "Arhivare locală și gestionare sigură a proiectelor"
            ),
            benefitsEn = listOf(
                "Everything in Go",
                "Async full-project static code analysis",
                "Isolated Web preview (HTML/CSS/JS) and local JS execution",
                "Local project archiving and safe path management"
            )
        ),
        QodexTierCatalogSpec(
            tierId = "pro",
            name = "Pro",
            taglineRo = "Tot ecosistemul QODEX + acces QODEX Intelligence",
            taglineEn = "Full QODEX suite + QODEX Intelligence access",
            monthlyPrice = "69,99 RON",
            annualPrice = "629,99 RON",
            annualDiscountLabel = "−25%",
            lifetimePrice = "3.524,99 RON",
            subscriptionProductId = "qodex_pro_sub",
            lifetimeProductId = "qodex_pro_lifetime",
            unlocksProIntelligence = true,
            benefitsRo = listOf(
                "Tot ce include planul Plus",
                "Acces la ecranul conversațional QODEX Intelligence",
                "QODEX Intelligence 1.1 Coder Pro",
                "QODEX Intelligence 1.3 Coder Flash"
            ),
            benefitsEn = listOf(
                "Everything in Plus",
                "Access to the QODEX Intelligence conversational screen",
                "QODEX Intelligence 1.1 Coder Pro",
                "QODEX Intelligence 1.3 Coder Flash"
            )
        )
    )

    val plans: List<PremiumPlanSpec> = tiers.flatMap { tier ->
        listOf(
            PremiumPlanSpec(
                id = "${tier.tierId}_monthly",
                tierId = tier.tierId,
                cycleId = "monthly",
                priceDisplay = tier.monthlyPrice,
                billingCycleRo = "/lună",
                billingCycleEn = "/month",
                isHighlighted = tier.isRecommended
            ),
            PremiumPlanSpec(
                id = "${tier.tierId}_annual",
                tierId = tier.tierId,
                cycleId = "annual",
                priceDisplay = tier.annualPrice,
                billingCycleRo = "/an",
                billingCycleEn = "/year",
                discountLabel = tier.annualDiscountLabel,
                isHighlighted = false
            ),
            PremiumPlanSpec(
                id = "${tier.tierId}_lifetime",
                tierId = tier.tierId,
                cycleId = "lifetime",
                priceDisplay = tier.lifetimePrice,
                billingCycleRo = "",
                billingCycleEn = "",
                isHighlighted = false
            )
        )
    }

    fun tierById(tierId: String?): QodexTierCatalogSpec? =
        tiers.firstOrNull { it.tierId.equals(tierId, ignoreCase = true) }

    fun defaultTier(): QodexTierCatalogSpec =
        tierById(DEFAULT_DISPLAY_TIER_ID) ?: tiers.first()

    fun priceFor(tier: QodexTierCatalogSpec, cycleId: String): String = when (cycleId.lowercase()) {
        "annual" -> tier.annualPrice
        "lifetime" -> tier.lifetimePrice
        else -> tier.monthlyPrice
    }

    fun periodLabel(cycleId: String, appLanguage: AppLanguage): String = when (cycleId.lowercase()) {
        "annual" -> if (appLanguage == AppLanguage.RO) "anual" else "annual"
        "lifetime" -> if (appLanguage == AppLanguage.RO) "plată definitivă" else "one-time payment"
        else -> if (appLanguage == AppLanguage.RO) "lunar" else "monthly"
    }

    fun purchaseButtonLabel(tier: QodexTierCatalogSpec, cycleId: String, appLanguage: AppLanguage): String {
        val price = priceFor(tier, cycleId)
        return if (appLanguage == AppLanguage.RO) "PLĂTEȘTE · $price" else "PAY · $price"
    }

    fun purchaseButtonLabel(tierId: String, cycleId: String, appLanguage: AppLanguage): String {
        val tier = tierById(tierId) ?: defaultTier()
        return purchaseButtonLabel(tier, cycleId, appLanguage)
    }
}
