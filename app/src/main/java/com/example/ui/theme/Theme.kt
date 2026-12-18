package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.EditorThemePalette
import com.example.qodex.model.IdeThemeId
import com.example.qodex.model.IdeThemeRegistry
import com.example.qodex.model.LocalQodexStrings
import com.example.qodex.model.stringsFor

val LocalEditorPalette = staticCompositionLocalOf {
    IdeThemeRegistry.getPalette(IdeThemeId.FREE_DARK)
}

@Composable
fun QodexTheme(
    themeId: IdeThemeId = IdeThemeId.FREE_DARK,
    appLanguage: AppLanguage = AppLanguage.RO,
    colorOverrides: Map<String, Long> = emptyMap(),
    content: @Composable () -> Unit
) {
    val safeThemeId = if (themeId.isPremium) IdeThemeId.FREE_DARK else themeId
    val palette: EditorThemePalette = IdeThemeRegistry.getPalette(safeThemeId, colorOverrides)
    val strings = stringsFor(appLanguage)

    CompositionLocalProvider(
        LocalEditorPalette provides palette,
        LocalQodexStrings provides strings
    ) {
        MaterialTheme(
            colorScheme = palette.materialColorScheme,
            typography = QodexTypography,
            content = content
        )
    }
}
