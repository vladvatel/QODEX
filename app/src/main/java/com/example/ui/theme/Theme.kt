package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.EditorThemePalette
import com.example.qodex.model.IdeThemeId
import com.example.qodex.model.IdeThemeRegistry
import com.example.qodex.model.LocalQodexStrings
import com.example.qodex.model.stringsFor

val LocalEditorPalette = staticCompositionLocalOf {
    IdeThemeRegistry.getPalette(IdeThemeId.FREE_DARK)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun QodexTheme(
    themeId: IdeThemeId = IdeThemeId.FREE_DARK,
    appLanguage: AppLanguage = AppLanguage.RO,
    colorOverrides: Map<String, Long> = emptyMap(),
    isPremium: Boolean = false,
    content: @Composable () -> Unit
) {
    val safeThemeId = if (themeId.isPremium && !isPremium) IdeThemeId.FREE_DARK else themeId
    val palette: EditorThemePalette = IdeThemeRegistry.getPalette(safeThemeId, colorOverrides)
    val context = LocalContext.current
    val strings = remember(context, appLanguage) { stringsFor(context, appLanguage) }
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = palette.panelBackground.luminance() > 0.5f
            controller.isAppearanceLightNavigationBars = palette.statusBarBackground.luminance() > 0.5f
        }
    }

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
