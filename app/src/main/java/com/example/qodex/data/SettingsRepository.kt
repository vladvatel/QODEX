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
import com.example.qodex.model.CustomQuickItem
import com.example.qodex.model.DefaultIdePresets
import com.example.qodex.model.EditorFontChoice
import com.example.qodex.model.IdeSettings
import com.example.qodex.model.IdeThemeId
import com.example.qodex.model.ToolbarDensity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.qodexDataStore: DataStore<Preferences> by preferencesDataStore(name = "qodex_settings")

data class PremiumEntitlement(
    val isPremium: Boolean = false,
    val activePlanId: String? = null
)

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
        val MINIMAP_WIDTH = intPreferencesKey("minimap_width")
        val CODE_COMPLETION = booleanPreferencesKey("code_completion")
        val SHOW_QUICK_KEYS = booleanPreferencesKey("show_quick_keys")
        val USE_BUILTIN_COMPLETIONS = booleanPreferencesKey("use_builtin_completions")
        val CUSTOM_QUICK_KEYS_JSON = stringPreferencesKey("custom_quick_keys_json")
        val CUSTOM_COMPLETIONS_JSON = stringPreferencesKey("custom_completions_json")
        val SHOW_LINE_NUMBERS = booleanPreferencesKey("show_line_numbers")
        val SHOW_BREAKPOINT_DOTS = booleanPreferencesKey("show_breakpoint_dots")
        val TOOLBAR_DENSITY = stringPreferencesKey("toolbar_density")
        val TB_EXPLORER = booleanPreferencesKey("tb_explorer")
        val TB_RUN = booleanPreferencesKey("tb_run")
        val TB_DEBUG = booleanPreferencesKey("tb_debug")
        val TB_PREVIEW = booleanPreferencesKey("tb_preview")
        val TB_FORMAT = booleanPreferencesKey("tb_format")
        val TB_FIND = booleanPreferencesKey("tb_find")
        val TB_UNDO_REDO = booleanPreferencesKey("tb_undo_redo")
        val SHOW_TAB_STRIP = booleanPreferencesKey("show_tab_strip")
        val TAB_MAX_WIDTH = intPreferencesKey("tab_max_width")
        val SHOW_STATUS_BAR = booleanPreferencesKey("show_status_bar")
        val STATUS_TERM_TOGGLE = booleanPreferencesKey("status_term_toggle")
        val STATUS_FILE_PATH = booleanPreferencesKey("status_file_path")
        val STATUS_LANGUAGE = booleanPreferencesKey("status_language")
        val STATUS_CURSOR = booleanPreferencesKey("status_cursor")
        val STATUS_SAVE_STATE = booleanPreferencesKey("status_save_state")
        val DEFAULT_OPEN_FILES_JSON = stringPreferencesKey("default_open_files_json")
        val TERMINAL_FONT = stringPreferencesKey("terminal_font")
        val TERMINAL_FONT_SIZE = floatPreferencesKey("terminal_font_size")
        val TERMINAL_HEIGHT = intPreferencesKey("terminal_height")
        val TERMINAL_PROMPT = stringPreferencesKey("terminal_prompt")
        val TERMINAL_EXIT_CODES = booleanPreferencesKey("terminal_exit_codes")
        val TERMINAL_VISIBLE_DEFAULT = booleanPreferencesKey("terminal_visible_default")
        val SAVE_TERMINAL_HISTORY = booleanPreferencesKey("save_terminal_history")
        val COLOR_OVERRIDES_JSON = stringPreferencesKey("color_overrides_json")
        val SANDBOX_ISOLATION = booleanPreferencesKey("sandbox_isolation")
        val SANDBOX_MAX_MEMORY = intPreferencesKey("sandbox_max_memory")
        val SANDBOX_CONTROLLED_FILES = booleanPreferencesKey("sandbox_controlled_files")
        val SANDBOX_RESTRICT_NETWORK = booleanPreferencesKey("sandbox_restrict_network")
        val ACTIVE_PROJECT_ID = stringPreferencesKey("active_project_id")
        val IS_PREMIUM = booleanPreferencesKey("is_premium")
        val PREMIUM_PLAN_ID = stringPreferencesKey("premium_plan_id")
    }

    val settingsFlow: Flow<IdeSettings> = context.qodexDataStore.data.map { prefs ->
        fromPreferences(prefs)
    }

    val premiumEntitlementFlow: Flow<PremiumEntitlement> = context.qodexDataStore.data.map { prefs ->
        PremiumEntitlement(
            isPremium = prefs[Keys.IS_PREMIUM] ?: false,
            activePlanId = prefs[Keys.PREMIUM_PLAN_ID]
        )
    }

    val activeProjectIdFlow: Flow<String?> = context.qodexDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_PROJECT_ID]
    }

    suspend fun setActiveProjectId(projectId: String) {
        context.qodexDataStore.edit { it[Keys.ACTIVE_PROJECT_ID] = projectId }
    }

    suspend fun setPremiumEntitlement(isPremium: Boolean, activePlanId: String?) {
        context.qodexDataStore.edit { prefs ->
            prefs[Keys.IS_PREMIUM] = isPremium
            if (isPremium && !activePlanId.isNullOrBlank()) {
                prefs[Keys.PREMIUM_PLAN_ID] = activePlanId
            } else {
                prefs.remove(Keys.PREMIUM_PLAN_ID)
            }
            if (!isPremium) {
                val currentTheme = IdeThemeId.fromId(prefs[Keys.THEME_ID])
                if (currentTheme.isPremium) {
                    prefs[Keys.THEME_ID] = IdeThemeId.FREE_DARK.name
                }
            }
        }
    }

    suspend fun resetToDefaults() {
        context.qodexDataStore.edit { prefs ->
            val currentProject = prefs[Keys.ACTIVE_PROJECT_ID]
            val currentLang = prefs[Keys.APP_LANGUAGE]
            val isPremium = prefs[Keys.IS_PREMIUM]
            val planId = prefs[Keys.PREMIUM_PLAN_ID]
            prefs.clear()
            if (currentProject != null) prefs[Keys.ACTIVE_PROJECT_ID] = currentProject
            if (currentLang != null) prefs[Keys.APP_LANGUAGE] = currentLang
            if (isPremium != null) prefs[Keys.IS_PREMIUM] = isPremium
            if (planId != null) prefs[Keys.PREMIUM_PLAN_ID] = planId
        }
    }

    suspend fun updateSettings(transform: (IdeSettings) -> IdeSettings) {
        context.qodexDataStore.edit { prefs ->
            val current = fromPreferences(prefs)
            val updated = transform(current)
            val isPremium = prefs[Keys.IS_PREMIUM] ?: false
            val safeTheme = if (updated.themeId.isPremium && !isPremium) current.themeId else updated.themeId

            prefs[Keys.THEME_ID] = safeTheme.name
            prefs[Keys.APP_LANGUAGE] = updated.appLanguage.code
            prefs[Keys.EDITOR_FONT] = updated.editorFont.name
            prefs[Keys.EDITOR_FONT_SIZE] = updated.editorFontSizeSp.coerceIn(10f, 24f)
            prefs[Keys.LINE_SPACING] = updated.lineHeightMultiplier.coerceIn(1.15f, 2.0f)
            prefs[Keys.TAB_SIZE] = updated.tabSize.coerceIn(2, 8)
            prefs[Keys.AUTO_SAVE] = updated.autoSaveEnabled
            prefs[Keys.CODE_FORMATTER] = updated.codeFormatterEnabled
            prefs[Keys.SHOW_MINIMAP] = updated.showMinimap
            prefs[Keys.MINIMAP_WIDTH] = updated.minimapWidthDp.coerceIn(36, 96)
            prefs[Keys.CODE_COMPLETION] = updated.codeCompletionEnabled
            prefs[Keys.SHOW_QUICK_KEYS] = updated.showQuickKeysBar
            prefs[Keys.USE_BUILTIN_COMPLETIONS] = updated.useBuiltInLanguageCompletions
            prefs[Keys.CUSTOM_QUICK_KEYS_JSON] = encodeQuickItems(updated.customQuickKeys)
            prefs[Keys.CUSTOM_COMPLETIONS_JSON] = encodeQuickItems(updated.customCompletions)
            prefs[Keys.SHOW_LINE_NUMBERS] = updated.showLineNumbers
            prefs[Keys.SHOW_BREAKPOINT_DOTS] = updated.showBreakpointDots
            prefs[Keys.TOOLBAR_DENSITY] = updated.toolbarDensity.name
            prefs[Keys.TB_EXPLORER] = updated.showToolbarExplorer
            prefs[Keys.TB_RUN] = updated.showToolbarRun
            prefs[Keys.TB_DEBUG] = updated.showToolbarDebug
            prefs[Keys.TB_PREVIEW] = updated.showToolbarPreview
            prefs[Keys.TB_FORMAT] = updated.showToolbarFormat
            prefs[Keys.TB_FIND] = updated.showToolbarFind
            prefs[Keys.TB_UNDO_REDO] = updated.showToolbarUndoRedo
            prefs[Keys.SHOW_TAB_STRIP] = updated.showTabStrip
            prefs[Keys.TAB_MAX_WIDTH] = updated.tabMaxWidthDp.coerceIn(120, 260)
            prefs[Keys.SHOW_STATUS_BAR] = updated.showStatusBar
            prefs[Keys.STATUS_TERM_TOGGLE] = updated.showStatusTerminalToggle
            prefs[Keys.STATUS_FILE_PATH] = updated.showStatusFilePath
            prefs[Keys.STATUS_LANGUAGE] = updated.showStatusLanguage
            prefs[Keys.STATUS_CURSOR] = updated.showStatusCursorPos
            prefs[Keys.STATUS_SAVE_STATE] = updated.showStatusSaveState
            prefs[Keys.DEFAULT_OPEN_FILES_JSON] = encodeStringList(
                updated.defaultOpenFiles.take(DefaultIdePresets.defaultOpenFiles.size + DefaultIdePresets.MAX_EXTRA_DEFAULT_FILES)
            )
            prefs[Keys.TERMINAL_FONT] = updated.terminalFont.name
            prefs[Keys.TERMINAL_FONT_SIZE] = updated.terminalFontSizeSp.coerceIn(10f, 20f)
            prefs[Keys.TERMINAL_HEIGHT] = updated.terminalHeightDp.coerceIn(90, 280)
            prefs[Keys.TERMINAL_PROMPT] = updated.terminalPromptPrefix.ifBlank { "qodex@offline:~$" }
            prefs[Keys.TERMINAL_EXIT_CODES] = updated.terminalShowExitCodes
            prefs[Keys.TERMINAL_VISIBLE_DEFAULT] = updated.terminalVisibleByDefault
            prefs[Keys.SAVE_TERMINAL_HISTORY] = updated.saveTerminalHistory
            prefs[Keys.COLOR_OVERRIDES_JSON] = encodeColorMap(updated.colorOverrides)
            prefs[Keys.SANDBOX_ISOLATION] = updated.sandboxIsolationEnabled
            prefs[Keys.SANDBOX_MAX_MEMORY] = updated.sandboxMaxMemoryMb.coerceIn(64, 1024)
            prefs[Keys.SANDBOX_CONTROLLED_FILES] = updated.sandboxControlledFileAccess
            prefs[Keys.SANDBOX_RESTRICT_NETWORK] = updated.sandboxRestrictNetwork
        }
    }

    private fun fromPreferences(prefs: Preferences): IdeSettings {
        val rawTheme = IdeThemeId.fromId(prefs[Keys.THEME_ID])
        val isPremium = prefs[Keys.IS_PREMIUM] ?: false
        val safeTheme = if (rawTheme.isPremium && !isPremium) IdeThemeId.FREE_DARK else rawTheme
        return IdeSettings(
            themeId = safeTheme,
            appLanguage = AppLanguage.fromCode(prefs[Keys.APP_LANGUAGE]),
            editorFont = EditorFontChoice.fromName(prefs[Keys.EDITOR_FONT]),
            editorFontSizeSp = prefs[Keys.EDITOR_FONT_SIZE] ?: 14f,
            lineHeightMultiplier = prefs[Keys.LINE_SPACING] ?: 1.45f,
            tabSize = prefs[Keys.TAB_SIZE] ?: 4,
            autoSaveEnabled = prefs[Keys.AUTO_SAVE] ?: true,
            codeFormatterEnabled = prefs[Keys.CODE_FORMATTER] ?: true,
            showMinimap = prefs[Keys.SHOW_MINIMAP] ?: true,
            minimapWidthDp = prefs[Keys.MINIMAP_WIDTH] ?: 58,
            codeCompletionEnabled = prefs[Keys.CODE_COMPLETION] ?: true,
            showQuickKeysBar = prefs[Keys.SHOW_QUICK_KEYS] ?: true,
            useBuiltInLanguageCompletions = prefs[Keys.USE_BUILTIN_COMPLETIONS] ?: true,
            customQuickKeys = prefs[Keys.CUSTOM_QUICK_KEYS_JSON]?.let(::decodeQuickItems) ?: DefaultIdePresets.defaultQuickKeys,
            customCompletions = prefs[Keys.CUSTOM_COMPLETIONS_JSON]?.let(::decodeQuickItems) ?: DefaultIdePresets.defaultCustomCompletions,
            showLineNumbers = prefs[Keys.SHOW_LINE_NUMBERS] ?: true,
            showBreakpointDots = prefs[Keys.SHOW_BREAKPOINT_DOTS] ?: true,
            toolbarDensity = ToolbarDensity.fromName(prefs[Keys.TOOLBAR_DENSITY]),
            showToolbarExplorer = prefs[Keys.TB_EXPLORER] ?: true,
            showToolbarRun = prefs[Keys.TB_RUN] ?: true,
            showToolbarDebug = prefs[Keys.TB_DEBUG] ?: true,
            showToolbarPreview = prefs[Keys.TB_PREVIEW] ?: true,
            showToolbarFormat = prefs[Keys.TB_FORMAT] ?: true,
            showToolbarFind = prefs[Keys.TB_FIND] ?: true,
            showToolbarUndoRedo = prefs[Keys.TB_UNDO_REDO] ?: true,
            showTabStrip = prefs[Keys.SHOW_TAB_STRIP] ?: true,
            tabMaxWidthDp = prefs[Keys.TAB_MAX_WIDTH] ?: 210,
            showStatusBar = prefs[Keys.SHOW_STATUS_BAR] ?: true,
            showStatusTerminalToggle = prefs[Keys.STATUS_TERM_TOGGLE] ?: true,
            showStatusFilePath = prefs[Keys.STATUS_FILE_PATH] ?: true,
            showStatusLanguage = prefs[Keys.STATUS_LANGUAGE] ?: true,
            showStatusCursorPos = prefs[Keys.STATUS_CURSOR] ?: true,
            showStatusSaveState = prefs[Keys.STATUS_SAVE_STATE] ?: true,
            defaultOpenFiles = prefs[Keys.DEFAULT_OPEN_FILES_JSON]?.let(::decodeStringList) ?: DefaultIdePresets.defaultOpenFiles,
            terminalFont = EditorFontChoice.fromName(prefs[Keys.TERMINAL_FONT]),
            terminalFontSizeSp = prefs[Keys.TERMINAL_FONT_SIZE] ?: 12f,
            terminalHeightDp = prefs[Keys.TERMINAL_HEIGHT] ?: 145,
            terminalPromptPrefix = prefs[Keys.TERMINAL_PROMPT] ?: "qodex@offline:~$",
            terminalShowExitCodes = prefs[Keys.TERMINAL_EXIT_CODES] ?: true,
            terminalVisibleByDefault = prefs[Keys.TERMINAL_VISIBLE_DEFAULT] ?: true,
            saveTerminalHistory = prefs[Keys.SAVE_TERMINAL_HISTORY] ?: true,
            colorOverrides = prefs[Keys.COLOR_OVERRIDES_JSON]?.let(::decodeColorMap) ?: emptyMap(),
            sandboxIsolationEnabled = prefs[Keys.SANDBOX_ISOLATION] ?: true,
            sandboxMaxMemoryMb = prefs[Keys.SANDBOX_MAX_MEMORY] ?: 256,
            sandboxControlledFileAccess = prefs[Keys.SANDBOX_CONTROLLED_FILES] ?: true,
            sandboxRestrictNetwork = prefs[Keys.SANDBOX_RESTRICT_NETWORK] ?: true
        )
    }

    private fun encodeQuickItems(items: List<CustomQuickItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("label", item.label)
                put("insertText", item.insertText)
            })
        }
        return arr.toString()
    }

    private fun decodeQuickItems(raw: String): List<CustomQuickItem> = runCatching {
        val arr = JSONArray(raw)
        List(arr.length()) { idx ->
            val obj = arr.getJSONObject(idx)
            CustomQuickItem(
                label = obj.optString("label", ""),
                insertText = obj.optString("insertText", "")
            )
        }.filter { it.label.isNotBlank() }
    }.getOrDefault(emptyList())

    private fun encodeStringList(items: List<String>): String {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun decodeStringList(raw: String): List<String> = runCatching {
        val arr = JSONArray(raw)
        List(arr.length()) { idx -> arr.getString(idx) }.filter { it.isNotBlank() }
    }.getOrDefault(DefaultIdePresets.defaultOpenFiles)

    private fun encodeColorMap(map: Map<String, Long>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    private fun decodeColorMap(raw: String): Map<String, Long> = runCatching {
        val obj = JSONObject(raw)
        val result = mutableMapOf<String, Long>()
        obj.keys().forEach { key ->
            result[key] = obj.getLong(key)
        }
        result
    }.getOrDefault(emptyMap())
}
