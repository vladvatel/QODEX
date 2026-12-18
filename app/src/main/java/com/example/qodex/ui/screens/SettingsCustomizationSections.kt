package com.example.qodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.ColorTargetKey
import com.example.qodex.model.CustomQuickItem
import com.example.qodex.model.DefaultIdePresets
import com.example.qodex.model.IdeSettings
import com.example.qodex.model.LocalQodexStrings
import com.example.qodex.model.ToolbarDensity
import com.example.qodex.ui.modals.ColorPickerDialog
import com.example.ui.theme.LocalEditorPalette
import kotlin.math.roundToInt

@Composable
fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val palette = LocalEditorPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.panelBackground, RoundedCornerShape(16.dp))
            .border(1.dp, palette.panelBorder, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = palette.accent
        )
        content()
    }
}

@Composable
fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    subtitle: String? = null
) {
    val palette = LocalEditorPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) palette.editorText else palette.lineNumberText
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.lineNumberText
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

@Composable
fun ToolbarsAndBarsSection(
    settings: IdeSettings,
    onUpdateSettings: ((IdeSettings) -> IdeSettings) -> Unit
) {
    val palette = LocalEditorPalette.current
    val isRo = settings.appLanguage == AppLanguage.RO

    SettingsSectionCard(
        title = if (isRo) "Bare, Butoane și Panouri" else "Toolbars, Buttons & Panels"
    ) {
        Text(
            text = if (isRo) "Dimensiune bară de acțiuni" else "Action toolbar size",
            style = MaterialTheme.typography.titleMedium,
            color = palette.editorText
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToolbarDensity.entries.forEach { density ->
                FilterChip(
                    selected = settings.toolbarDensity == density,
                    onClick = { onUpdateSettings { it.copy(toolbarDensity = density) } },
                    label = { Text(if (isRo) density.labelRo else density.labelEn) }
                )
            }
        }

        SettingsSwitchRow(
            label = if (isRo) "Buton Explorer în bară" else "Explorer button",
            checked = settings.showToolbarExplorer,
            onCheckedChange = { v -> onUpdateSettings { it.copy(showToolbarExplorer = v) } }
        )
        SettingsSwitchRow(
            label = if (isRo) "Buton Run" else "Run button",
            checked = settings.showToolbarRun,
            onCheckedChange = { v -> onUpdateSettings { it.copy(showToolbarRun = v) } }
        )
        SettingsSwitchRow(
            label = if (isRo) "Buton Debug" else "Debug button",
            checked = settings.showToolbarDebug,
            onCheckedChange = { v -> onUpdateSettings { it.copy(showToolbarDebug = v) } }
        )
        SettingsSwitchRow(
            label = if (isRo) "Buton Previzualizare" else "Web Preview button",
            checked = settings.showToolbarPreview,
            onCheckedChange = { v -> onUpdateSettings { it.copy(showToolbarPreview = v) } }
        )
        SettingsSwitchRow(
            label = if (isRo) "Buton Formatare cod" else "Format code button",
            checked = settings.showToolbarFormat,
            onCheckedChange = { v -> onUpdateSettings { it.copy(showToolbarFormat = v) } }
        )
        SettingsSwitchRow(
            label = if (isRo) "Buton Căutare în fișier" else "Find in file button",
            checked = settings.showToolbarFind,
            onCheckedChange = { v -> onUpdateSettings { it.copy(showToolbarFind = v) } }
        )
        SettingsSwitchRow(
            label = if (isRo) "Butoane Anulare / Refacere (Undo/Redo)" else "Undo / Redo buttons",
            checked = settings.showToolbarUndoRedo,
            onCheckedChange = { v -> onUpdateSettings { it.copy(showToolbarUndoRedo = v) } }
        )

        // Locked Errors badge explanation
        Surface(
            color = palette.panelSurface,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.panelBorder, RoundedCornerShape(10.dp))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRo) "Buton Erori / Avertismente (Fix)" else "Errors / Warnings button (Fixed)",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.editorText
                    )
                    Text(
                        text = if (isRo) "Nu poate fi ascuns sau eliminat. Bara de sus și meniul ≡ rămân de asemenea fixe."
                        else "Cannot be hidden or removed. Top bar & ≡ menu order also stay fixed.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.lineNumberText
                    )
                }
                Switch(checked = true, onCheckedChange = null, enabled = false)
            }
        }

        HorizontalDivider(color = palette.panelBorder)

        SettingsSwitchRow(
            label = if (isRo) "Afișează bara de taburi" else "Show open file tabs",
            checked = settings.showTabStrip,
            onCheckedChange = { v -> onUpdateSettings { it.copy(showTabStrip = v) } }
        )
        Text(
            text = if (isRo) "Lățime maximă tab: ${settings.tabMaxWidthDp} dp" else "Max tab width: ${settings.tabMaxWidthDp} dp",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.editorText
        )
        Slider(
            value = settings.tabMaxWidthDp.toFloat(),
            onValueChange = { w -> onUpdateSettings { it.copy(tabMaxWidthDp = w.roundToInt()) } },
            valueRange = 120f..300f
        )

        Text(
            text = if (isRo) "Lățime minimap: ${settings.minimapWidthDp} dp" else "Minimap width: ${settings.minimapWidthDp} dp",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.editorText
        )
        Slider(
            value = settings.minimapWidthDp.toFloat(),
            onValueChange = { w -> onUpdateSettings { it.copy(minimapWidthDp = w.roundToInt()) } },
            valueRange = 36f..96f
        )
        SettingsSwitchRow(
            label = if (isRo) "Indicatori Breakpoint pe margine" else "Gutter breakpoint dots",
            checked = settings.showBreakpointDots,
            onCheckedChange = { v -> onUpdateSettings { it.copy(showBreakpointDots = v) } }
        )

        HorizontalDivider(color = palette.panelBorder)

        SettingsSwitchRow(
            label = if (isRo) "Afișează bara de stare (jos)" else "Show bottom status bar",
            checked = settings.showStatusBar,
            onCheckedChange = { v -> onUpdateSettings { it.copy(showStatusBar = v) } }
        )
        if (settings.showStatusBar) {
            SettingsSwitchRow(
                label = if (isRo) "Status: Buton Terminal" else "Status: Terminal toggle",
                checked = settings.showStatusTerminalToggle,
                onCheckedChange = { v -> onUpdateSettings { it.copy(showStatusTerminalToggle = v) } }
            )
            SettingsSwitchRow(
                label = if (isRo) "Status: Cale fișier" else "Status: File path",
                checked = settings.showStatusFilePath,
                onCheckedChange = { v -> onUpdateSettings { it.copy(showStatusFilePath = v) } }
            )
            SettingsSwitchRow(
                label = if (isRo) "Status: Limbaj activ" else "Status: Active language",
                checked = settings.showStatusLanguage,
                onCheckedChange = { v -> onUpdateSettings { it.copy(showStatusLanguage = v) } }
            )
            SettingsSwitchRow(
                label = if (isRo) "Status: Linie și coloană" else "Status: Line & column",
                checked = settings.showStatusCursorPos,
                onCheckedChange = { v -> onUpdateSettings { it.copy(showStatusCursorPos = v) } }
            )
            SettingsSwitchRow(
                label = if (isRo) "Status: Indicator salvare" else "Status: Save state",
                checked = settings.showStatusSaveState,
                onCheckedChange = { v -> onUpdateSettings { it.copy(showStatusSaveState = v) } }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BottomBarAndCommandsSection(
    settings: IdeSettings,
    onUpdateSettings: ((IdeSettings) -> IdeSettings) -> Unit
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current
    val isRo = settings.appLanguage == AppLanguage.RO

    var addMode by remember { mutableStateOf<String?>(null) } // "cmd" or "key"
    var newLabel by remember { mutableStateOf("") }
    var newInsertText by remember { mutableStateOf("") }

    SettingsSectionCard(
        title = if (isRo) "Bara de comenzi, TAB și paranteze" else "Command Bar, TAB & Brackets"
    ) {
        SettingsSwitchRow(
            label = if (isRo) "Bara de comenzi / sugestii (def, class...)" else "Command & completion strip (def, class...)",
            checked = settings.codeCompletionEnabled,
            onCheckedChange = { v -> onUpdateSettings { it.copy(codeCompletionEnabled = v) } }
        )
        SettingsSwitchRow(
            label = if (isRo) "Sugestii automate ale limbajului" else "Built-in language suggestions",
            checked = settings.useBuiltInLanguageCompletions,
            onCheckedChange = { v -> onUpdateSettings { it.copy(useBuiltInLanguageCompletions = v) } }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isRo) "Comenzi personalizate (${settings.customCompletions.size})"
                else "Custom commands (${settings.customCompletions.size})",
                style = MaterialTheme.typography.titleMedium,
                color = palette.editorText
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        newLabel = ""
                        newInsertText = ""
                        addMode = "cmd"
                    },
                    modifier = Modifier.testTag("add_custom_command_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isRo) "Adaugă" else "Add")
                }
                if (settings.customCompletions.isNotEmpty()) {
                    TextButton(
                        onClick = { onUpdateSettings { it.copy(customCompletions = emptyList()) } },
                        modifier = Modifier.testTag("clear_all_commands_button")
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = palette.errorColor, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isRo) "Șterge tot" else "Clear all", color = palette.errorColor)
                    }
                }
            }
        }

        if (settings.customCompletions.isEmpty()) {
            Text(
                text = if (isRo) "Lista de comenzi este goală." else "Command list is empty.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.lineNumberText
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                settings.customCompletions.forEachIndexed { idx, cmd ->
                    EditableChip(
                        label = cmd.label,
                        onDelete = {
                            onUpdateSettings {
                                it.copy(customCompletions = it.customCompletions.filterIndexed { i, _ -> i != idx })
                            }
                        }
                    )
                }
            }
        }

        HorizontalDivider(color = palette.panelBorder)

        SettingsSwitchRow(
            label = if (isRo) "Bara rapidă cu TAB și paranteze" else "Quick-keys bar (TAB & brackets)",
            checked = settings.showQuickKeysBar,
            onCheckedChange = { v -> onUpdateSettings { it.copy(showQuickKeysBar = v) } }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isRo) "Simboluri rapide (${settings.customQuickKeys.size})"
                else "Quick symbols (${settings.customQuickKeys.size})",
                style = MaterialTheme.typography.titleMedium,
                color = palette.editorText
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        newLabel = ""
                        newInsertText = ""
                        addMode = "key"
                    },
                    modifier = Modifier.testTag("add_custom_quick_key_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isRo) "Adaugă" else "Add")
                }
                if (settings.customQuickKeys.isNotEmpty()) {
                    TextButton(
                        onClick = { onUpdateSettings { it.copy(customQuickKeys = emptyList()) } },
                        modifier = Modifier.testTag("clear_all_quick_keys_button")
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = palette.errorColor, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isRo) "Șterge tot" else "Clear all", color = palette.errorColor)
                    }
                }
            }
        }

        if (settings.customQuickKeys.isEmpty()) {
            Text(
                text = if (isRo) "Bara de simboluri este goală." else "Quick symbols list is empty.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.lineNumberText
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                settings.customQuickKeys.forEachIndexed { idx, key ->
                    EditableChip(
                        label = key.label,
                        onDelete = {
                            onUpdateSettings {
                                it.copy(customQuickKeys = it.customQuickKeys.filterIndexed { i, _ -> i != idx })
                            }
                        }
                    )
                }
            }
        }
    }

    if (addMode != null) {
        val addingCmd = addMode == "cmd"
        AlertDialog(
            onDismissRequest = { addMode = null },
            containerColor = palette.panelBackground,
            title = {
                Text(
                    text = if (addingCmd) {
                        if (isRo) "Adaugă comandă în bară" else "Add bar command"
                    } else {
                        if (isRo) "Adaugă tastă rapidă" else "Add quick key"
                    },
                    color = palette.editorText
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newLabel,
                        onValueChange = { newLabel = it },
                        singleLine = true,
                        label = { Text(if (isRo) "Etichetă afișată (ex: async)" else "Visible label (e.g. async)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newInsertText,
                        onValueChange = { newInsertText = it },
                        label = { Text(if (isRo) "Text inserat în cod (opțional)" else "Inserted code text (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newLabel.trim()
                        if (trimmed.isNotEmpty()) {
                            val snippet = if (newInsertText.isEmpty()) trimmed else newInsertText
                            val item = CustomQuickItem(label = trimmed, insertText = snippet)
                            if (addingCmd) {
                                onUpdateSettings { it.copy(customCompletions = it.customCompletions + item) }
                            } else {
                                onUpdateSettings { it.copy(customQuickKeys = it.customQuickKeys + item) }
                            }
                        }
                        addMode = null
                    }
                ) {
                    Text(strings.create)
                }
            },
            dismissButton = {
                TextButton(onClick = { addMode = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DefaultStartupFilesSection(
    settings: IdeSettings,
    activeProjectFiles: List<String>,
    onUpdateSettings: ((IdeSettings) -> IdeSettings) -> Unit
) {
    val palette = LocalEditorPalette.current
    val isRo = settings.appLanguage == AppLanguage.RO
    val maxTotalFiles = DefaultIdePresets.defaultOpenFiles.size + DefaultIdePresets.MAX_EXTRA_DEFAULT_FILES
    val extraUsed = (settings.defaultOpenFiles.size - DefaultIdePresets.defaultOpenFiles.size).coerceAtLeast(0)
    var newFileName by remember { mutableStateOf("") }

    fun addDefaultFile(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        if (settings.defaultOpenFiles.size >= maxTotalFiles) return
        if (settings.defaultOpenFiles.any { it.equals(clean, ignoreCase = true) }) return
        onUpdateSettings { it.copy(defaultOpenFiles = it.defaultOpenFiles + clean) }
    }

    SettingsSectionCard(
        title = if (isRo) "Fișiere deschise prestabilit" else "Default Startup Files"
    ) {
        Text(
            text = if (isRo) {
                "Configurează numele și numărul fișierelor deschise automat la pornirea proiectului (până la ${DefaultIdePresets.MAX_EXTRA_DEFAULT_FILES} fișiere suplimentare, maxim $maxTotalFiles total). Actual: ${settings.defaultOpenFiles.size}/$maxTotalFiles ($extraUsed suplimentare)."
            } else {
                "Configure names and count of files opened automatically at startup (up to ${DefaultIdePresets.MAX_EXTRA_DEFAULT_FILES} extra files, max $maxTotalFiles total). Current: ${settings.defaultOpenFiles.size}/$maxTotalFiles."
            },
            style = MaterialTheme.typography.bodySmall,
            color = palette.lineNumberText
        )

        if (settings.defaultOpenFiles.isEmpty()) {
            Text(
                text = if (isRo) "Niciun fișier prestabilit." else "No default startup files.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.lineNumberText
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                settings.defaultOpenFiles.forEachIndexed { idx, file ->
                    EditableChip(
                        label = file,
                        onDelete = {
                            onUpdateSettings {
                                it.copy(defaultOpenFiles = it.defaultOpenFiles.filterIndexed { i, _ -> i != idx })
                            }
                        }
                    )
                }
            }
        }

        val quickCandidates = remember(activeProjectFiles, settings.defaultOpenFiles) {
            (listOf("metadata.json") + activeProjectFiles)
                .distinct()
                .filter { candidate -> settings.defaultOpenFiles.none { it.equals(candidate, ignoreCase = true) } }
                .take(8)
        }

        if (quickCandidates.isNotEmpty() && settings.defaultOpenFiles.size < maxTotalFiles) {
            Text(
                text = if (isRo) "Adăugare rapidă din proiect:" else "Quick add from project:",
                style = MaterialTheme.typography.labelMedium,
                color = palette.editorText
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickCandidates.forEach { candidate ->
                    FilterChip(
                        selected = false,
                        onClick = { addDefaultFile(candidate) },
                        label = { Text("+ $candidate") },
                        modifier = Modifier.testTag("quick_add_default_$candidate")
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = newFileName,
                onValueChange = { newFileName = it },
                singleLine = true,
                enabled = settings.defaultOpenFiles.size < maxTotalFiles,
                label = { Text(if (isRo) "Nume fișier (ex: metadata.json)" else "File name (e.g. metadata.json)") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("default_file_input")
            )
            Button(
                onClick = {
                    addDefaultFile(newFileName)
                    newFileName = ""
                },
                enabled = newFileName.isNotBlank() && settings.defaultOpenFiles.size < maxTotalFiles,
                modifier = Modifier.testTag("add_default_file_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isRo) "Adaugă" else "Add")
            }
        }
    }
}

@Composable
fun ColorStudioSection(
    settings: IdeSettings,
    onUpdateSettings: ((IdeSettings) -> IdeSettings) -> Unit
) {
    val palette = LocalEditorPalette.current
    val isRo = settings.appLanguage == AppLanguage.RO
    var editingKey by remember { mutableStateOf<ColorTargetKey?>(null) }

    SettingsSectionCard(
        title = if (isRo) "Studio Culori (Personalizare completă)" else "Color Studio (Full Customization)"
    ) {
        Text(
            text = if (isRo) {
                "Modifică culoarea pentru editor, sintaxă, bare și terminal. Temele sistemului și modalul Profilurile lui Vlad Vațel își păstrează identitatea proprie."
            } else {
                "Customize colors for editor, syntax, bars, and terminal."
            },
            style = MaterialTheme.typography.bodySmall,
            color = palette.lineNumberText
        )

        if (settings.colorOverrides.isNotEmpty()) {
            OutlinedButton(
                onClick = { onUpdateSettings { it.copy(colorOverrides = emptyMap()) } },
                modifier = Modifier.testTag("reset_all_colors_button")
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    if (isRo) "Resetează culorile (${settings.colorOverrides.size})"
                    else "Reset all colors (${settings.colorOverrides.size})"
                )
            }
        }

        ColorTargetKey.entries.forEach { key ->
            val currentColor = palette.colorFor(key)
            val isOverridden = settings.colorOverrides.containsKey(key.name)
            val argb = currentColor.toArgb()
            val hex = String.format("#%02X%02X%02X", (argb shr 16) and 0xFF, (argb shr 8) and 0xFF, argb and 0xFF)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.panelSurface)
                    .border(
                        width = if (isOverridden) 1.5.dp else 1.dp,
                        color = if (isOverridden) palette.accent else palette.panelBorder,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable { editingKey = key }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("color_target_${key.name}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(currentColor)
                        .border(1.dp, palette.panelBorder, CircleShape)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRo) key.labelRo else key.labelEn,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = palette.editorText
                    )
                    Text(
                        text = if (isOverridden) "$hex • ${if (isRo) "Personalizat" else "Custom"}" else hex,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOverridden) palette.accent else palette.lineNumberText
                    )
                }
                Icon(Icons.Default.Palette, contentDescription = null, tint = palette.lineNumberText, modifier = Modifier.size(18.dp))
            }
        }
    }

    editingKey?.let { key ->
        ColorPickerDialog(
            targetKey = key,
            currentColor = palette.colorFor(key),
            isOverridden = settings.colorOverrides.containsKey(key.name),
            appLanguage = settings.appLanguage,
            onConfirm = { argbLong ->
                onUpdateSettings {
                    it.copy(colorOverrides = it.colorOverrides + (key.name to argbLong))
                }
                editingKey = null
            },
            onResetColor = {
                onUpdateSettings {
                    it.copy(colorOverrides = it.colorOverrides - key.name)
                }
                editingKey = null
            },
            onDismiss = { editingKey = null }
        )
    }
}

@Composable
fun ResetSettingsCard(
    appLanguage: AppLanguage,
    onResetDefaults: () -> Unit
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current
    val isRo = appLanguage == AppLanguage.RO
    var showConfirm by remember { mutableStateOf(false) }

    SettingsSectionCard(
        title = if (isRo) "Resetare configurare" else "Reset Configuration"
    ) {
        Text(
            text = if (isRo) "Restabilește toate culorile, barele, comenzile, terminalul și fișierele prestabilite."
            else "Restore all colors, toolbars, commands, terminal, and default startup files.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.lineNumberText
        )
        OutlinedButton(
            onClick = { showConfirm = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.errorColor),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("reset_all_settings_button")
        ) {
            Icon(Icons.Default.RestartAlt, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (isRo) "Resetează tot la implicit" else "Reset everything to defaults")
        }
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            containerColor = palette.panelBackground,
            title = {
                Text(
                    if (isRo) "Confirmă resetarea" else "Confirm reset",
                    color = palette.editorText
                )
            },
            text = {
                Text(
                    if (isRo) "Toate personalizările din Setări vor reveni la valorile implicite."
                    else "All Settings customizations will be restored to defaults.",
                    color = palette.lineNumberText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirm = false
                        onResetDefaults()
                    }
                ) {
                    Text(strings.confirm)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun EditableChip(
    label: String,
    onDelete: () -> Unit
) {
    val palette = LocalEditorPalette.current
    Surface(
        color = palette.panelSurface,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.border(1.dp, palette.panelBorder, RoundedCornerShape(8.dp))
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = palette.editorText
            )
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remove $label",
                    tint = palette.lineNumberText,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
