package com.example.qodex.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.EditorFontChoice
import com.example.qodex.model.IdeSettings
import com.example.qodex.model.IdeThemeId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.qodexDataStore: DataStore<Preferences> by preferencesDataStore(name = "qodex_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val EDITOR_FONT = stringPreferencesKey("editor_font")
        val EDITOR_FONT_SIZE = floatPreferencesKey("editor_font_size")
        val LINE_SPACING = floatPreferencesKey("line_spacing")
        val TAB_SIZE = intPreferencesKey("tab_size")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
        val CODE_FORMATTER = booleanPreferencesKey("code_formatter")
        val SHOW_MINIMAP = booleanPreferencesKey("show_minimap")
        val CODE_COMPLETION = booleanPreferencesKey("code_completion")
        val SHOW_LINE_NUMBERS = booleanPreferencesKey("show_line_numbers")
        val TERMINAL_FONT = stringPreferencesKey("terminal_font")
        val TERMINAL_FONT_SIZE = floatPreferencesKey("terminal_font_size")
        val SAVE_TERMINAL_HISTORY = booleanPreferencesKey("save_terminal_history")
        val SANDBOX_ISOLATION = booleanPreferencesKey("sandbox_isolation")
        val SANDBOX_MAX_MEMORY = intPreferencesKey("sandbox_max_memory")
        val SANDBOX_CONTROLLED_FILES = booleanPreferencesKey("sandbox_controlled_files")
        val SANDBOX_RESTRICT_NETWORK = booleanPreferencesKey("sandbox_restrict_network")
        val ACTIVE_PROJECT_ID = stringPreferencesKey("active_project_id")
    }

    val settingsFlow: Flow<IdeSettings> = context.qodexDataStore.data.map { prefs ->
        val rawTheme = IdeThemeId.fromId(prefs[Keys.THEME_ID])
        val safeTheme = if (rawTheme.isPremium) IdeThemeId.FREE_DARK else rawTheme
        IdeSettings(
            themeId = safeTheme,
            appLanguage = AppLanguage.fromCode(prefs[Keys.APP_LANGUAGE]),
            editorFont = EditorFontChoice.fromName(prefs[Keys.EDITOR_FONT]),
            editorFontSizeSp = prefs[Keys.EDITOR_FONT_SIZE] ?: 14f,
            lineHeightMultiplier = prefs[Keys.LINE_SPACING] ?: 1.45f,
            tabSize = prefs[Keys.TAB_SIZE] ?: 4,
            autoSaveEnabled = prefs[Keys.AUTO_SAVE] ?: true,
            codeFormatterEnabled = prefs[Keys.CODE_FORMATTER] ?: true,
            showMinimap = prefs[Keys.SHOW_MINIMAP] ?: true,
            codeCompletionEnabled = prefs[Keys.CODE_COMPLETION] ?: true,
            showLineNumbers = prefs[Keys.SHOW_LINE_NUMBERS] ?: true,
            terminalFont = EditorFontChoice.fromName(prefs[Keys.TERMINAL_FONT]),
            terminalFontSizeSp = prefs[Keys.TERMINAL_FONT_SIZE] ?: 12f,
            saveTerminalHistory = prefs[Keys.SAVE_TERMINAL_HISTORY] ?: true,
            sandboxIsolationEnabled = prefs[Keys.SANDBOX_ISOLATION] ?: true,
            sandboxMaxMemoryMb = prefs[Keys.SANDBOX_MAX_MEMORY] ?: 256,
            sandboxControlledFileAccess = prefs[Keys.SANDBOX_CONTROLLED_FILES] ?: true,
            sandboxRestrictNetwork = prefs[Keys.SANDBOX_RESTRICT_NETWORK] ?: true
        )
    }

    val activeProjectIdFlow: Flow<String?> = context.qodexDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_PROJECT_ID]
    }

    suspend fun setActiveProjectId(projectId: String) {
        context.qodexDataStore.edit { it[Keys.ACTIVE_PROJECT_ID] = projectId }
    }

    suspend fun updateSettings(transform: (IdeSettings) -> IdeSettings) {
        context.qodexDataStore.edit { prefs ->
            val current = IdeSettings(
                themeId = IdeThemeId.fromId(prefs[Keys.THEME_ID]).let { if (it.isPremium) IdeThemeId.FREE_DARK else it },
                appLanguage = AppLanguage.fromCode(prefs[Keys.APP_LANGUAGE]),
                editorFont = EditorFontChoice.fromName(prefs[Keys.EDITOR_FONT]),
                editorFontSizeSp = prefs[Keys.EDITOR_FONT_SIZE] ?: 14f,
                lineHeightMultiplier = prefs[Keys.LINE_SPACING] ?: 1.45f,
                tabSize = prefs[Keys.TAB_SIZE] ?: 4,
                autoSaveEnabled = prefs[Keys.AUTO_SAVE] ?: true,
                codeFormatterEnabled = prefs[Keys.CODE_FORMATTER] ?: true,
                showMinimap = prefs[Keys.SHOW_MINIMAP] ?: true,
                codeCompletionEnabled = prefs[Keys.CODE_COMPLETION] ?: true,
                showLineNumbers = prefs[Keys.SHOW_LINE_NUMBERS] ?: true,
                terminalFont = EditorFontChoice.fromName(prefs[Keys.TERMINAL_FONT]),
                terminalFontSizeSp = prefs[Keys.TERMINAL_FONT_SIZE] ?: 12f,
                saveTerminalHistory = prefs[Keys.SAVE_TERMINAL_HISTORY] ?: true,
                sandboxIsolationEnabled = prefs[Keys.SANDBOX_ISOLATION] ?: true,
                sandboxMaxMemoryMb = prefs[Keys.SANDBOX_MAX_MEMORY] ?: 256,
                sandboxControlledFileAccess = prefs[Keys.SANDBOX_CONTROLLED_FILES] ?: true,
                sandboxRestrictNetwork = prefs[Keys.SANDBOX_RESTRICT_NETWORK] ?: true
            )
            val updated = transform(current)
            val safeTheme = if (updated.themeId.isPremium) current.themeId else updated.themeId
            prefs[Keys.THEME_ID] = safeTheme.name
            prefs[Keys.APP_LANGUAGE] = updated.appLanguage.code
            prefs[Keys.EDITOR_FONT] = updated.editorFont.name
            prefs[Keys.EDITOR_FONT_SIZE] = updated.editorFontSizeSp.coerceIn(10f, 24f)
            prefs[Keys.LINE_SPACING] = updated.lineHeightMultiplier.coerceIn(1.15f, 2.0f)
            prefs[Keys.TAB_SIZE] = updated.tabSize.coerceIn(2, 8)
            prefs[Keys.AUTO_SAVE] = updated.autoSaveEnabled
            prefs[Keys.CODE_FORMATTER] = updated.codeFormatterEnabled
            prefs[Keys.SHOW_MINIMAP] = updated.showMinimap
            prefs[Keys.CODE_COMPLETION] = updated.codeCompletionEnabled
            prefs[Keys.SHOW_LINE_NUMBERS] = updated.showLineNumbers
            prefs[Keys.TERMINAL_FONT] = updated.terminalFont.name
            prefs[Keys.TERMINAL_FONT_SIZE] = updated.terminalFontSizeSp.coerceIn(10f, 20f)
            prefs[Keys.SAVE_TERMINAL_HISTORY] = updated.saveTerminalHistory
            prefs[Keys.SANDBOX_ISOLATION] = updated.sandboxIsolationEnabled
            prefs[Keys.SANDBOX_MAX_MEMORY] = updated.sandboxMaxMemoryMb.coerceIn(64, 1024)
            prefs[Keys.SANDBOX_CONTROLLED_FILES] = updated.sandboxControlledFileAccess
            prefs[Keys.SANDBOX_RESTRICT_NETWORK] = updated.sandboxRestrictNetwork
        }
    }
}
