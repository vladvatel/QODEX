package com.example.qodex.model

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

enum class IdeThemeId(
    val isPremium: Boolean,
    val isDark: Boolean,
    val displayName: String,
    val previewSwatches: List<Color>
) {
    FREE_LIGHT(
        isPremium = false,
        isDark = false,
        displayName = "Free Light",
        previewSwatches = listOf(Color(0xFFF8FAFC), Color(0xFF0F172A), Color(0xFF2563EB), Color(0xFF059669))
    ),
    FREE_DARK(
        isPremium = false,
        isDark = true,
        displayName = "Free Dark",
        previewSwatches = listOf(Color(0xFF0F172A), Color(0xFFE2E8F0), Color(0xFF38BDF8), Color(0xFF34D399))
    ),
    PREMIUM_BLUE(
        isPremium = true,
        isDark = true,
        displayName = "Premium Blue",
        previewSwatches = listOf(Color(0xFF071B36), Color(0xFFFACC15), Color(0xFF38BDF8), Color(0xFFFDE047))
    ),
    PREMIUM_RED(
        isPremium = true,
        isDark = true,
        displayName = "Premium Red",
        previewSwatches = listOf(Color(0xFF1E090C), Color(0xFFFFFFFF), Color(0xFFEF4444), Color(0xFFFCA5A5))
    ),
    PREMIUM_YELLOW(
        isPremium = true,
        isDark = true,
        displayName = "Premium Yellow",
        previewSwatches = listOf(Color(0xFF141204), Color(0xFFFACC15), Color(0xFF000000), Color(0xFFFEF08A))
    ),
    PREMIUM_NEON(
        isPremium = true,
        isDark = true,
        displayName = "Premium Neon",
        previewSwatches = listOf(Color(0xFF150B24), Color(0xFF22D3EE), Color(0xFFF472B6), Color(0xFFA3E635))
    );

    companion object {
        fun fromId(name: String?): IdeThemeId =
            entries.firstOrNull { it.name == name } ?: FREE_DARK
    }
}

enum class ColorTargetKey(val labelRo: String, val labelEn: String) {
    EDITOR_BG("Fundal editor", "Editor background"),
    EDITOR_TEXT("Text editor", "Editor text"),
    GUTTER_BG("Fundal numere linie", "Gutter background"),
    LINE_NUMBER("Text numere linie", "Line number text"),
    MINIMAP_BG("Fundal minimap", "Minimap background"),
    PANEL_BG("Fundal panouri", "Panel background"),
    PANEL_SURFACE("Suprafață bare/carduri", "Toolbar/surface background"),
    PANEL_BORDER("Contur panouri", "Panel border"),
    TAB_BAR_BG("Fundal bară taburi", "Tab bar background"),
    TAB_ACTIVE_BG("Tab activ", "Active tab background"),
    STATUS_BAR_BG("Fundal bară stare", "Status bar background"),
    STATUS_BAR_TEXT("Text bară stare", "Status bar text"),
    ACCENT("Culoare accent", "Accent color"),
    SYNTAX_KEYWORD("Sintaxă: Cuvinte cheie", "Syntax: Keywords"),
    SYNTAX_STRING("Sintaxă: Șiruri", "Syntax: Strings"),
    SYNTAX_COMMENT("Sintaxă: Comentarii", "Syntax: Comments"),
    SYNTAX_NUMBER("Sintaxă: Numere", "Syntax: Numbers"),
    SYNTAX_FUNCTION("Sintaxă: Funcții", "Syntax: Functions"),
    SYNTAX_TYPE("Sintaxă: Tipuri", "Syntax: Types"),
    SYNTAX_BRACKET("Sintaxă: Paranteze", "Syntax: Brackets"),
    TERMINAL_BG("Terminal: Fundal", "Terminal: Background"),
    TERMINAL_HEADER("Terminal: Antet", "Terminal: Header"),
    TERMINAL_PROMPT("Terminal: Prompt", "Terminal: Prompt"),
    TERMINAL_COMMAND("Terminal: Comandă", "Terminal: Command"),
    TERMINAL_OUTPUT("Terminal: Output", "Terminal: Output"),
    TERMINAL_ERROR("Terminal: Eroare", "Terminal: Error")
}

data class EditorThemePalette(
    val themeId: IdeThemeId,
    val editorBackground: Color,
    val editorText: Color,
    val gutterBackground: Color,
    val lineNumberText: Color,
    val activeLineBackground: Color,
    val minimapBackground: Color,
    val panelBackground: Color,
    val panelSurface: Color,
    val panelBorder: Color,
    val tabBarBackground: Color,
    val tabActiveBackground: Color,
    val statusBarBackground: Color,
    val statusBarText: Color,
    val accent: Color,
    val accentOnColor: Color,
    val keywordColor: Color,
    val stringColor: Color,
    val commentColor: Color,
    val numberColor: Color,
    val functionColor: Color,
    val typeColor: Color,
    val operatorColor: Color,
    val bracketColor: Color,
    val errorColor: Color,
    val warningColor: Color,
    val terminalBackground: Color = Color(0xFF0A0E14),
    val terminalHeader: Color = Color(0xFF111722),
    val terminalPrompt: Color = Color(0xFF38BDF8),
    val terminalCommand: Color = Color(0xFFF8FAFC),
    val terminalOutput: Color = Color(0xFFCBD5E1),
    val terminalError: Color = Color(0xFFF87171),
    val materialColorScheme: ColorScheme
) {
    fun colorFor(key: ColorTargetKey): Color = when (key) {
        ColorTargetKey.EDITOR_BG -> editorBackground
        ColorTargetKey.EDITOR_TEXT -> editorText
        ColorTargetKey.GUTTER_BG -> gutterBackground
        ColorTargetKey.LINE_NUMBER -> lineNumberText
        ColorTargetKey.MINIMAP_BG -> minimapBackground
        ColorTargetKey.PANEL_BG -> panelBackground
        ColorTargetKey.PANEL_SURFACE -> panelSurface
        ColorTargetKey.PANEL_BORDER -> panelBorder
        ColorTargetKey.TAB_BAR_BG -> tabBarBackground
        ColorTargetKey.TAB_ACTIVE_BG -> tabActiveBackground
        ColorTargetKey.STATUS_BAR_BG -> statusBarBackground
        ColorTargetKey.STATUS_BAR_TEXT -> statusBarText
        ColorTargetKey.ACCENT -> accent
        ColorTargetKey.SYNTAX_KEYWORD -> keywordColor
        ColorTargetKey.SYNTAX_STRING -> stringColor
        ColorTargetKey.SYNTAX_COMMENT -> commentColor
        ColorTargetKey.SYNTAX_NUMBER -> numberColor
        ColorTargetKey.SYNTAX_FUNCTION -> functionColor
        ColorTargetKey.SYNTAX_TYPE -> typeColor
        ColorTargetKey.SYNTAX_BRACKET -> bracketColor
        ColorTargetKey.TERMINAL_BG -> terminalBackground
        ColorTargetKey.TERMINAL_HEADER -> terminalHeader
        ColorTargetKey.TERMINAL_PROMPT -> terminalPrompt
        ColorTargetKey.TERMINAL_COMMAND -> terminalCommand
        ColorTargetKey.TERMINAL_OUTPUT -> terminalOutput
        ColorTargetKey.TERMINAL_ERROR -> terminalError
    }
}

object IdeThemeRegistry {
    fun getPalette(themeId: IdeThemeId, overrides: Map<String, Long> = emptyMap()): EditorThemePalette {
        val base = when (themeId) {
            IdeThemeId.FREE_LIGHT -> freeLight()
            IdeThemeId.FREE_DARK -> freeDark()
            IdeThemeId.PREMIUM_BLUE -> premiumBlue()
            IdeThemeId.PREMIUM_RED -> premiumRed()
            IdeThemeId.PREMIUM_YELLOW -> premiumYellow()
            IdeThemeId.PREMIUM_NEON -> premiumNeon()
        }
        if (overrides.isEmpty()) return base

        fun ov(key: ColorTargetKey, fallback: Color): Color =
            overrides[key.name]?.let { Color(it.toInt()) } ?: fallback

        val customAccent = ov(ColorTargetKey.ACCENT, base.accent)
        val customBg = ov(ColorTargetKey.EDITOR_BG, base.editorBackground)
        val customPanel = ov(ColorTargetKey.PANEL_BG, base.panelBackground)
        val customText = ov(ColorTargetKey.EDITOR_TEXT, base.editorText)

        val updatedScheme = if (themeId.isDark) {
            darkColorScheme(
                primary = customAccent,
                onPrimary = base.accentOnColor,
                background = customBg,
                onBackground = customText,
                surface = customPanel,
                onSurface = customText,
                surfaceVariant = ov(ColorTargetKey.PANEL_SURFACE, base.panelSurface),
                onSurfaceVariant = ov(ColorTargetKey.LINE_NUMBER, base.lineNumberText),
                outline = ov(ColorTargetKey.PANEL_BORDER, base.panelBorder),
                error = base.errorColor
            )
        } else {
            lightColorScheme(
                primary = customAccent,
                onPrimary = base.accentOnColor,
                background = customBg,
                onBackground = customText,
                surface = customPanel,
                onSurface = customText,
                surfaceVariant = ov(ColorTargetKey.PANEL_SURFACE, base.panelSurface),
                onSurfaceVariant = ov(ColorTargetKey.LINE_NUMBER, base.lineNumberText),
                outline = ov(ColorTargetKey.PANEL_BORDER, base.panelBorder),
                error = base.errorColor
            )
        }

        return base.copy(
            editorBackground = customBg,
            editorText = customText,
            gutterBackground = ov(ColorTargetKey.GUTTER_BG, base.gutterBackground),
            lineNumberText = ov(ColorTargetKey.LINE_NUMBER, base.lineNumberText),
            minimapBackground = ov(ColorTargetKey.MINIMAP_BG, base.minimapBackground),
            panelBackground = customPanel,
            panelSurface = ov(ColorTargetKey.PANEL_SURFACE, base.panelSurface),
            panelBorder = ov(ColorTargetKey.PANEL_BORDER, base.panelBorder),
            tabBarBackground = ov(ColorTargetKey.TAB_BAR_BG, base.tabBarBackground),
            tabActiveBackground = ov(ColorTargetKey.TAB_ACTIVE_BG, base.tabActiveBackground),
            statusBarBackground = ov(ColorTargetKey.STATUS_BAR_BG, base.statusBarBackground),
            statusBarText = ov(ColorTargetKey.STATUS_BAR_TEXT, base.statusBarText),
            accent = customAccent,
            keywordColor = ov(ColorTargetKey.SYNTAX_KEYWORD, base.keywordColor),
            stringColor = ov(ColorTargetKey.SYNTAX_STRING, base.stringColor),
            commentColor = ov(ColorTargetKey.SYNTAX_COMMENT, base.commentColor),
            numberColor = ov(ColorTargetKey.SYNTAX_NUMBER, base.numberColor),
            functionColor = ov(ColorTargetKey.SYNTAX_FUNCTION, base.functionColor),
            typeColor = ov(ColorTargetKey.SYNTAX_TYPE, base.typeColor),
            bracketColor = ov(ColorTargetKey.SYNTAX_BRACKET, base.bracketColor),
            terminalBackground = ov(ColorTargetKey.TERMINAL_BG, base.terminalBackground),
            terminalHeader = ov(ColorTargetKey.TERMINAL_HEADER, base.terminalHeader),
            terminalPrompt = ov(ColorTargetKey.TERMINAL_PROMPT, base.terminalPrompt),
            terminalCommand = ov(ColorTargetKey.TERMINAL_COMMAND, base.terminalCommand),
            terminalOutput = ov(ColorTargetKey.TERMINAL_OUTPUT, base.terminalOutput),
            terminalError = ov(ColorTargetKey.TERMINAL_ERROR, base.terminalError),
            materialColorScheme = updatedScheme
        )
    }

    private fun freeLight() = EditorThemePalette(
        themeId = IdeThemeId.FREE_LIGHT,
        editorBackground = Color(0xFFFFFFFF),
        editorText = Color(0xFF1E293B),
        gutterBackground = Color(0xFFF1F5F9),
        lineNumberText = Color(0xFF64748B),
        activeLineBackground = Color(0xFFF8FAFC),
        minimapBackground = Color(0xFFF1F5F9),
        panelBackground = Color(0xFFF8FAFC),
        panelSurface = Color(0xFFFFFFFF),
        panelBorder = Color(0xFFCBD5E1),
        tabBarBackground = Color(0xFFE2E8F0),
        tabActiveBackground = Color(0xFFFFFFFF),
        statusBarBackground = Color(0xFF1E40AF),
        statusBarText = Color(0xFFFFFFFF),
        accent = Color(0xFF2563EB),
        accentOnColor = Color(0xFFFFFFFF),
        keywordColor = Color(0xFF7C3AED),
        stringColor = Color(0xFF059669),
        commentColor = Color(0xFF94A3B8),
        numberColor = Color(0xFFD97706),
        functionColor = Color(0xFF0284C7),
        typeColor = Color(0xFF0D9488),
        operatorColor = Color(0xFF475569),
        bracketColor = Color(0xFFDC2626),
        errorColor = Color(0xFFDC2626),
        warningColor = Color(0xFFD97706),
        materialColorScheme = lightColorScheme(
            primary = Color(0xFF2563EB),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFDBEAFE),
            onPrimaryContainer = Color(0xFF1E3A8A),
            secondary = Color(0xFF0284C7),
            onSecondary = Color(0xFFFFFFFF),
            background = Color(0xFFF1F5F9),
            onBackground = Color(0xFF0F172A),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xFFE2E8F0),
            onSurfaceVariant = Color(0xFF475569),
            outline = Color(0xFFCBD5E1),
            error = Color(0xFFDC2626)
        )
    )

    private fun freeDark() = EditorThemePalette(
        themeId = IdeThemeId.FREE_DARK,
        editorBackground = Color(0xFF0E141B),
        editorText = Color(0xFFE2E8F0),
        gutterBackground = Color(0xFF131B24),
        lineNumberText = Color(0xFF64748B),
        activeLineBackground = Color(0xFF1A2432),
        minimapBackground = Color(0xFF0B1016),
        panelBackground = Color(0xFF111822),
        panelSurface = Color(0xFF182230),
        panelBorder = Color(0xFF273449),
        tabBarBackground = Color(0xFF0B1017),
        tabActiveBackground = Color(0xFF0E141B),
        statusBarBackground = Color(0xFF162030),
        statusBarText = Color(0xFFCBD5E1),
        accent = Color(0xFF38BDF8),
        accentOnColor = Color(0xFF082F49),
        keywordColor = Color(0xFFC084FC),
        stringColor = Color(0xFF34D399),
        commentColor = Color(0xFF64748B),
        numberColor = Color(0xFFFBBF24),
        functionColor = Color(0xFF38BDF8),
        typeColor = Color(0xFF2DD4BF),
        operatorColor = Color(0xFF94A3B8),
        bracketColor = Color(0xFFF472B6),
        errorColor = Color(0xFFF87171),
        warningColor = Color(0xFFFBBF24),
        materialColorScheme = darkColorScheme(
            primary = Color(0xFF38BDF8),
            onPrimary = Color(0xFF082F49),
            primaryContainer = Color(0xFF0C4A6E),
            onPrimaryContainer = Color(0xFFE0F2FE),
            secondary = Color(0xFF34D399),
            onSecondary = Color(0xFF064E3B),
            background = Color(0xFF0B1017),
            onBackground = Color(0xFFE2E8F0),
            surface = Color(0xFF111822),
            onSurface = Color(0xFFE2E8F0),
            surfaceVariant = Color(0xFF1A2433),
            onSurfaceVariant = Color(0xFF94A3B8),
            outline = Color(0xFF2D3B52),
            error = Color(0xFFF87171)
        )
    )

    private fun premiumBlue() = EditorThemePalette(
        themeId = IdeThemeId.PREMIUM_BLUE,
        editorBackground = Color(0xFF071A33),
        editorText = Color(0xFFF8FAFC),
        gutterBackground = Color(0xFF0A2242),
        lineNumberText = Color(0xFF7DD3FC),
        activeLineBackground = Color(0xFF0F2C52),
        minimapBackground = Color(0xFF051326),
        panelBackground = Color(0xFF081D3A),
        panelSurface = Color(0xFF0D284D),
        panelBorder = Color(0xFF1E4976),
        tabBarBackground = Color(0xFF05152B),
        tabActiveBackground = Color(0xFF071A33),
        statusBarBackground = Color(0xFFFACC15),
        statusBarText = Color(0xFF071A33),
        accent = Color(0xFFFACC15),
        accentOnColor = Color(0xFF071A33),
        keywordColor = Color(0xFFFACC15),
        stringColor = Color(0xFF67E8F9),
        commentColor = Color(0xFF60A5FA),
        numberColor = Color(0xFFFDE047),
        functionColor = Color(0xFF38BDF8),
        typeColor = Color(0xFFBAE6FD),
        operatorColor = Color(0xFFFDE68A),
        bracketColor = Color(0xFFFACC15),
        errorColor = Color(0xFFF87171),
        warningColor = Color(0xFFFACC15),
        materialColorScheme = darkColorScheme(
            primary = Color(0xFFFACC15),
            onPrimary = Color(0xFF071A33),
            background = Color(0xFF051326),
            onBackground = Color(0xFFF8FAFC),
            surface = Color(0xFF081D3A),
            onSurface = Color(0xFFF8FAFC),
            surfaceVariant = Color(0xFF0D284D),
            onSurfaceVariant = Color(0xFF93C5FD),
            outline = Color(0xFF1E4976)
        )
    )

    private fun premiumRed() = EditorThemePalette(
        themeId = IdeThemeId.PREMIUM_RED,
        editorBackground = Color(0xFF1C090D),
        editorText = Color(0xFFFFFFFF),
        gutterBackground = Color(0xFF280D12),
        lineNumberText = Color(0xFFFCA5A5),
        activeLineBackground = Color(0xFF341118),
        minimapBackground = Color(0xFF140609),
        panelBackground = Color(0xFF220B10),
        panelSurface = Color(0xFF2F1016),
        panelBorder = Color(0xFF5C1E28),
        tabBarBackground = Color(0xFF16070A),
        tabActiveBackground = Color(0xFF1C090D),
        statusBarBackground = Color(0xFFDC2626),
        statusBarText = Color(0xFFFFFFFF),
        accent = Color(0xFFEF4444),
        accentOnColor = Color(0xFFFFFFFF),
        keywordColor = Color(0xFFFCA5A5),
        stringColor = Color(0xFFFFFFFF),
        commentColor = Color(0xFF9F5B65),
        numberColor = Color(0xFFFEE2E2),
        functionColor = Color(0xFFF87171),
        typeColor = Color(0xFFFECACA),
        operatorColor = Color(0xFFFFFFFF),
        bracketColor = Color(0xFFEF4444),
        errorColor = Color(0xFFEF4444),
        warningColor = Color(0xFFFCA5A5),
        materialColorScheme = darkColorScheme(
            primary = Color(0xFFEF4444),
            onPrimary = Color(0xFFFFFFFF),
            background = Color(0xFF140609),
            onBackground = Color(0xFFFFFFFF),
            surface = Color(0xFF220B10),
            onSurface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFF2F1016),
            onSurfaceVariant = Color(0xFFFECACA),
            outline = Color(0xFF5C1E28)
        )
    )

    private fun premiumYellow() = EditorThemePalette(
        themeId = IdeThemeId.PREMIUM_YELLOW,
        editorBackground = Color(0xFF0C0B04),
        editorText = Color(0xFFFEF08A),
        gutterBackground = Color(0xFF161406),
        lineNumberText = Color(0xFFCA8A04),
        activeLineBackground = Color(0xFF211E09),
        minimapBackground = Color(0xFF080702),
        panelBackground = Color(0xFF121005),
        panelSurface = Color(0xFF1D1A08),
        panelBorder = Color(0xFF423A0E),
        tabBarBackground = Color(0xFF090802),
        tabActiveBackground = Color(0xFF0C0B04),
        statusBarBackground = Color(0xFFFACC15),
        statusBarText = Color(0xFF000000),
        accent = Color(0xFFFACC15),
        accentOnColor = Color(0xFF000000),
        keywordColor = Color(0xFFFACC15),
        stringColor = Color(0xFFFFFFFF),
        commentColor = Color(0xFF854D0E),
        numberColor = Color(0xFFFDE047),
        functionColor = Color(0xFFFEF9C3),
        typeColor = Color(0xFFEAB308),
        operatorColor = Color(0xFFFACC15),
        bracketColor = Color(0xFFFFFFFF),
        errorColor = Color(0xFFF87171),
        warningColor = Color(0xFFFACC15),
        materialColorScheme = darkColorScheme(
            primary = Color(0xFFFACC15),
            onPrimary = Color(0xFF000000),
            background = Color(0xFF080702),
            onBackground = Color(0xFFFEF9C3),
            surface = Color(0xFF121005),
            onSurface = Color(0xFFFEF9C3),
            surfaceVariant = Color(0xFF1D1A08),
            onSurfaceVariant = Color(0xFFEAB308),
            outline = Color(0xFF423A0E)
        )
    )

    private fun premiumNeon() = EditorThemePalette(
        themeId = IdeThemeId.PREMIUM_NEON,
        editorBackground = Color(0xFF150B24),
        editorText = Color(0xFFF8FAFC),
        gutterBackground = Color(0xFF1C0F30),
        lineNumberText = Color(0xFFA78BFA),
        activeLineBackground = Color(0xFF281642),
        minimapBackground = Color(0xFF0F071A),
        panelBackground = Color(0xFF190D2B),
        panelSurface = Color(0xFF24133D),
        panelBorder = Color(0xFF4C1D95),
        tabBarBackground = Color(0xFF11081F),
        tabActiveBackground = Color(0xFF150B24),
        statusBarBackground = Color(0xFF7C3AED),
        statusBarText = Color(0xFFFFFFFF),
        accent = Color(0xFF22D3EE),
        accentOnColor = Color(0xFF0F071A),
        keywordColor = Color(0xFFF472B6),
        stringColor = Color(0xFFA3E635),
        commentColor = Color(0xFF8B5CF6),
        numberColor = Color(0xFF22D3EE),
        functionColor = Color(0xFF38BDF8),
        typeColor = Color(0xFFE879F9),
        operatorColor = Color(0xFFF472B6),
        bracketColor = Color(0xFF22D3EE),
        errorColor = Color(0xFFFB7185),
        warningColor = Color(0xFFFDE047),
        materialColorScheme = darkColorScheme(
            primary = Color(0xFF22D3EE),
            onPrimary = Color(0xFF0F071A),
            secondary = Color(0xFFF472B6),
            onSecondary = Color(0xFF0F071A),
            background = Color(0xFF0F071A),
            onBackground = Color(0xFFF8FAFC),
            surface = Color(0xFF190D2B),
            onSurface = Color(0xFFF8FAFC),
            surfaceVariant = Color(0xFF24133D),
            onSurfaceVariant = Color(0xFFC4B5FD),
            outline = Color(0xFF4C1D95)
        )
    )
}
