package com.example.qodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import com.example.BuildConfig
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.EditorFontChoice
import com.example.qodex.model.IdeSettings
import com.example.qodex.model.IdeThemeId
import com.example.qodex.model.LocalQodexStrings
import com.example.ui.theme.LocalEditorPalette
import com.example.ui.theme.PremiumGold
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: IdeSettings,
    onBack: () -> Unit,
    onUpdateSettings: ((IdeSettings) -> IdeSettings) -> Unit,
    onSelectTheme: (IdeThemeId) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onOpenLanguages: () -> Unit,
    onOpenPremium: () -> Unit,
    onOpenProfiles: () -> Unit
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current

    Scaffold(
        containerColor = palette.editorBackground,
        topBar = {
            TopAppBar(
                title = { Text(strings.settingsTitle, color = palette.editorText) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back, tint = palette.editorText)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.panelBackground)
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Aspect
                item {
                    SettingsSectionCard(title = strings.categoryAppearance) {
                        // Language Switcher RO / EN
                        Text(strings.uiLanguageLabel, style = MaterialTheme.typography.titleMedium, color = palette.editorText)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = settings.appLanguage == lang,
                                    onClick = { onSelectLanguage(lang) },
                                    label = { Text(lang.label) },
                                    modifier = Modifier.testTag("language_chip_${lang.code}")
                                )
                            }
                        }

                        HorizontalDivider(color = palette.panelBorder)

                        // Themes: Free + Locked Premium
                        Text(strings.themeSelectionLabel, style = MaterialTheme.typography.titleMedium, color = palette.editorText)
                        Text(strings.freeThemesLabel, style = MaterialTheme.typography.labelMedium, color = palette.lineNumberText)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IdeThemeId.entries.filter { !it.isPremium }.forEach { theme ->
                                ThemePreviewCard(
                                    theme = theme,
                                    isSelected = settings.themeId == theme,
                                    isLocked = false,
                                    onClick = { onSelectTheme(theme) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = PremiumGold, modifier = Modifier.size(16.dp))
                            Text(strings.premiumThemesLabel, style = MaterialTheme.typography.labelMedium, color = PremiumGold)
                        }

                        val premiumThemes = IdeThemeId.entries.filter { it.isPremium }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            premiumThemes.chunked(2).forEach { rowThemes ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowThemes.forEach { theme ->
                                        ThemePreviewCard(
                                            theme = theme,
                                            isSelected = false,
                                            isLocked = true,
                                            onClick = onOpenPremium,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = palette.panelBorder)

                        // Font family
                        Text(strings.fontFamilyLabel, style = MaterialTheme.typography.titleMedium, color = palette.editorText)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            EditorFontChoice.entries.forEach { font ->
                                FilterChip(
                                    selected = settings.editorFont == font,
                                    onClick = { onUpdateSettings { it.copy(editorFont = font) } },
                                    label = { Text(font.label) }
                                )
                            }
                        }

                        // Font size slider
                        Text(
                            text = "${strings.fontSizeLabel}: ${settings.editorFontSizeSp.roundToInt()} sp",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.editorText
                        )
                        Slider(
                            value = settings.editorFontSizeSp,
                            onValueChange = { size -> onUpdateSettings { it.copy(editorFontSizeSp = size) } },
                            valueRange = 11f..22f
                        )

                        // Line spacing slider
                        Text(
                            text = "${strings.lineSpacingLabel}: ${String.format("%.2f", settings.lineHeightMultiplier)}x",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.editorText
                        )
                        Slider(
                            value = settings.lineHeightMultiplier,
                            onValueChange = { mult -> onUpdateSettings { it.copy(lineHeightMultiplier = mult) } },
                            valueRange = 1.2f..1.9f
                        )
                    }
                }

                // 2. Editor
                item {
                    SettingsSectionCard(title = strings.categoryEditor) {
                        SettingsSwitchRow(
                            label = strings.autoSaveLabel,
                            checked = settings.autoSaveEnabled,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(autoSaveEnabled = v) } }
                        )
                        SettingsSwitchRow(
                            label = strings.codeFormatterLabel,
                            checked = settings.codeFormatterEnabled,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(codeFormatterEnabled = v) } }
                        )
                        SettingsSwitchRow(
                            label = strings.codeMinimapLabel,
                            checked = settings.showMinimap,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(showMinimap = v) } }
                        )
                        SettingsSwitchRow(
                            label = strings.codeCompletionLabel,
                            checked = settings.codeCompletionEnabled,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(codeCompletionEnabled = v) } }
                        )
                        SettingsSwitchRow(
                            label = strings.lineNumbersLabel,
                            checked = settings.showLineNumbers,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(showLineNumbers = v) } }
                        )
                        Text(strings.indentationLabel, style = MaterialTheme.typography.bodyMedium, color = palette.editorText)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(2, 4, 8).forEach { spaces ->
                                FilterChip(
                                    selected = settings.tabSize == spaces,
                                    onClick = { onUpdateSettings { it.copy(tabSize = spaces) } },
                                    label = { Text("$spaces") }
                                )
                            }
                        }
                    }
                }

                // 3. Limbaje
                item {
                    SettingsSectionCard(title = strings.categoryLanguages) {
                        Text(
                            text = strings.runtimeIntegrationNotice,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.lineNumberText
                        )
                        OutlinedButton(
                            onClick = onOpenLanguages,
                            modifier = Modifier.testTag("settings_open_languages_button")
                        ) {
                            Icon(Icons.Default.Code, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.runtimeManagementTitle)
                        }
                    }
                }

                // 4. Terminal
                item {
                    SettingsSectionCard(title = strings.categoryTerminal) {
                        Text(strings.terminalFontLabel, style = MaterialTheme.typography.bodyMedium, color = palette.editorText)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            EditorFontChoice.entries.forEach { font ->
                                FilterChip(
                                    selected = settings.terminalFont == font,
                                    onClick = { onUpdateSettings { it.copy(terminalFont = font) } },
                                    label = { Text(font.label) }
                                )
                            }
                        }
                        Text(
                            text = "${strings.terminalSizeLabel}: ${settings.terminalFontSizeSp.roundToInt()} sp",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.editorText
                        )
                        Slider(
                            value = settings.terminalFontSizeSp,
                            onValueChange = { sz -> onUpdateSettings { it.copy(terminalFontSizeSp = sz) } },
                            valueRange = 10f..18f
                        )
                        SettingsSwitchRow(
                            label = strings.terminalHistoryLabel,
                            checked = settings.saveTerminalHistory,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(saveTerminalHistory = v) } }
                        )
                    }
                }

                // 5. Securitate
                item {
                    SettingsSectionCard(title = strings.categorySecurity) {
                        SettingsSwitchRow(
                            label = strings.sandboxIsolationLabel,
                            checked = settings.sandboxIsolationEnabled,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(sandboxIsolationEnabled = v) } }
                        )
                        Text(
                            text = "${strings.resourceLimitsLabel}: ${settings.sandboxMaxMemoryMb} MB",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.editorText
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(128, 256, 512).forEach { mb ->
                                FilterChip(
                                    selected = settings.sandboxMaxMemoryMb == mb,
                                    onClick = { onUpdateSettings { it.copy(sandboxMaxMemoryMb = mb) } },
                                    label = { Text("${mb} MB") }
                                )
                            }
                        }
                        SettingsSwitchRow(
                            label = strings.controlledAccessLabel,
                            checked = settings.sandboxControlledFileAccess,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(sandboxControlledFileAccess = v) } }
                        )
                        SettingsSwitchRow(
                            label = strings.networkRestrictionLabel,
                            checked = settings.sandboxRestrictNetwork,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(sandboxRestrictNetwork = v) } }
                        )
                    }
                }

                // 6. Dezvoltator
                item {
                    SettingsSectionCard(title = strings.categoryDeveloper) {
                        InfoRow("Engine UI", "Jetpack Compose (Material 3)")
                        InfoRow("Storage", "Android Private FS + SAF + DataStore")
                        InfoRow("Web Preview", "Isolated Local Android WebView")
                        InfoRow("Version Code", BuildConfig.VERSION_CODE.toString())
                        OutlinedButton(
                            onClick = onOpenProfiles,
                            modifier = Modifier.testTag("settings_open_profiles_button")
                        ) {
                            Icon(Icons.Default.Person, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.developerProfilesTitle)
                        }
                    }
                }

                // 7. Despre QODEX
                item {
                    SettingsSectionCard(title = strings.categoryAbout) {
                        InfoRow("App Name", "QODEX")
                        InfoRow("Version", BuildConfig.VERSION_NAME)
                        InfoRow("Package ID", BuildConfig.APPLICATION_ID)
                        InfoRow("Developer", "Vlad Vațel")
                        InfoRow("Mode", "100% Offline • No Cloud • No Ads")
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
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
private fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalEditorPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = palette.editorText,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ThemePreviewCard(
    theme: IdeThemeId,
    isSelected: Boolean,
    isLocked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalEditorPalette.current
    val borderColor = when {
        isSelected -> palette.accent
        isLocked -> PremiumGold.copy(alpha = 0.55f)
        else -> palette.panelBorder
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.panelSurface)
            .border(if (isSelected) 2.dp else 1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp)
            .testTag("theme_card_${theme.name}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                theme.previewSwatches.forEach { swatch ->
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(1.dp, palette.panelBorder, CircleShape)
                    )
                }
            }
            if (isLocked) {
                Surface(
                    color = PremiumGold,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = Color.Black, modifier = Modifier.size(11.dp))
                        Text(
                            text = "PREMIUM",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.Black
                        )
                    }
                }
            } else if (isSelected) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
            }
        }
        Text(
            text = theme.displayName,
            style = MaterialTheme.typography.titleMedium,
            color = palette.editorText
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val palette = LocalEditorPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.lineNumberText)
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = palette.editorText)
    }
}
