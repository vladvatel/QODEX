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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import com.example.BuildConfig
import com.example.qodex.auth.GoogleAuthState
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.EditorFontChoice
import com.example.qodex.model.IdeSettings
import com.example.qodex.model.IdeThemeId
import com.example.qodex.model.LocalQodexStrings
import com.example.qodex.monetization.NativeAdvancedAdCard
import com.example.ui.theme.LocalEditorPalette
import com.example.ui.theme.PremiumGold
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: IdeSettings,
    activeProjectFiles: List<String>,
    onBack: () -> Unit,
    onUpdateSettings: ((IdeSettings) -> IdeSettings) -> Unit,
    onSelectTheme: (IdeThemeId) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onOpenLanguages: () -> Unit,
    onOpenPremium: () -> Unit,
    onOpenProfiles: () -> Unit,
    onResetDefaults: () -> Unit,
    isPremium: Boolean = false,
    canRequestAds: Boolean = false,
    isAdPrivacyOptionsRequired: Boolean = false,
    onOpenAdPrivacyOptions: () -> Unit = {},
    googleAuthState: GoogleAuthState = GoogleAuthState.SignedOut,
    onGoogleSignIn: () -> Unit = {},
    onGoogleSignOut: () -> Unit = {},
    onOpenIntelligence: () -> Unit = {}
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current
    val isRo = settings.appLanguage == AppLanguage.RO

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
                // 0. Optional Google Account (never gates local editing)
                item {
                    SettingsSectionCard(title = if (isRo) "Cont Google (opțional)" else "Google Account (optional)") {
                        Text(
                            text = if (isRo)
                                "Autentificarea este opțională. Proiectele rămân exclusiv pe dispozitiv (fără Firestore sau sincronizare cloud)."
                            else
                                "Sign-in is optional. Projects stay strictly on device (no Firestore or cloud sync).",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.lineNumberText
                        )
                        when (googleAuthState) {
                            is GoogleAuthState.SignedIn -> {
                                InfoRow(
                                    label = if (isRo) "Conectat" else "Signed in",
                                    value = googleAuthState.email ?: googleAuthState.displayName ?: googleAuthState.uid.take(8)
                                )
                                OutlinedButton(
                                    onClick = onGoogleSignOut,
                                    modifier = Modifier.testTag("settings_google_sign_out_button")
                                ) {
                                    Text(if (isRo) "Deconectare" else "Sign out")
                                }
                            }
                            GoogleAuthState.Loading -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Text(if (isRo) "Se conectează..." else "Signing in...", color = palette.editorText)
                                }
                            }
                            GoogleAuthState.Cancelled -> {
                                Text(
                                    if (isRo) "Autentificarea a fost anulată." else "Sign-in was cancelled.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.warningColor
                                )
                                Button(
                                    onClick = onGoogleSignIn,
                                    modifier = Modifier.testTag("settings_google_sign_in_button")
                                ) { Text(if (isRo) "Conectează-te cu Google" else "Sign in with Google") }
                            }
                            GoogleAuthState.Offline -> {
                                Text(
                                    if (isRo) "Offline — conectarea Google necesită internet." else "Offline — Google Sign-In requires internet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.warningColor
                                )
                                OutlinedButton(
                                    onClick = onGoogleSignIn,
                                    modifier = Modifier.testTag("settings_google_sign_in_button")
                                ) { Text(if (isRo) "Încearcă din nou" else "Retry") }
                            }
                            is GoogleAuthState.Error -> {
                                Text(
                                    if (isRo) googleAuthState.messageRo else googleAuthState.messageEn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.errorColor
                                )
                                OutlinedButton(
                                    onClick = onGoogleSignIn,
                                    modifier = Modifier.testTag("settings_google_sign_in_button")
                                ) { Text(if (isRo) "Încearcă din nou" else "Retry") }
                            }
                            GoogleAuthState.SignedOut -> {
                                Button(
                                    onClick = onGoogleSignIn,
                                    modifier = Modifier.testTag("settings_google_sign_in_button")
                                ) { Text(if (isRo) "Conectează-te cu Google" else "Sign in with Google") }
                            }
                        }
                        HorizontalDivider(color = palette.panelBorder)
                        OutlinedButton(
                            onClick = onOpenIntelligence,
                            modifier = Modifier.testTag("settings_open_intelligence_button")
                        ) {
                            Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = PremiumGold)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("QODEX Intelligence (Pro)")
                        }
                    }
                }

                // 1. Aspect & Themes
                item {
                    SettingsSectionCard(title = strings.categoryAppearance) {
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
                                            isSelected = settings.themeId == theme,
                                            isLocked = !isPremium,
                                            onClick = { if (isPremium) onSelectTheme(theme) else onOpenPremium() },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = palette.panelBorder)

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

                        Text(
                            text = "${strings.lineSpacingLabel}: ${String.format(Locale.US, "%.2f", settings.lineHeightMultiplier)}x",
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

                // 2. Color Studio (26 targets)
                item {
                    ColorStudioSection(
                        settings = settings,
                        onUpdateSettings = onUpdateSettings
                    )
                }

                // 3. Editor Core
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

                // 4. Toolbars, Tabs, Status Bar & Minimap
                item {
                    ToolbarsAndBarsSection(
                        settings = settings,
                        onUpdateSettings = onUpdateSettings
                    )
                }

                // 5. Bottom Commands (def, class...), TAB & Brackets
                item {
                    BottomBarAndCommandsSection(
                        settings = settings,
                        onUpdateSettings = onUpdateSettings
                    )
                }

                // 6. Default Startup Files (3 + up to 15 extra)
                item {
                    DefaultStartupFilesSection(
                        settings = settings,
                        activeProjectFiles = activeProjectFiles,
                        onUpdateSettings = onUpdateSettings
                    )
                }

                // 7. Limbaje
                item {
                    SettingsSectionCard(title = strings.categoryLanguages) {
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

                // 8. Terminal (Expanded)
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
                        Text(
                            text = if (isRo) "Înălțime terminal: ${settings.terminalHeightDp} dp"
                            else "Terminal height: ${settings.terminalHeightDp} dp",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.editorText
                        )
                        Slider(
                            value = settings.terminalHeightDp.toFloat(),
                            onValueChange = { h -> onUpdateSettings { it.copy(terminalHeightDp = h.roundToInt()) } },
                            valueRange = 90f..280f
                        )
                        OutlinedTextField(
                            value = settings.terminalPromptPrefix,
                            onValueChange = { prefix -> onUpdateSettings { it.copy(terminalPromptPrefix = prefix.take(32)) } },
                            singleLine = true,
                            label = { Text(if (isRo) "Prefix prompt terminal" else "Terminal prompt prefix") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("terminal_prompt_prefix_input")
                        )
                        SettingsSwitchRow(
                            label = if (isRo) "Afișează coduri de ieșire (exit code)" else "Show exit codes",
                            checked = settings.terminalShowExitCodes,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(terminalShowExitCodes = v) } }
                        )
                        SettingsSwitchRow(
                            label = if (isRo) "Terminal vizibil la pornire" else "Show terminal on startup",
                            checked = settings.terminalVisibleByDefault,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(terminalVisibleByDefault = v) } }
                        )
                        SettingsSwitchRow(
                            label = strings.terminalHistoryLabel,
                            checked = settings.saveTerminalHistory,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(saveTerminalHistory = v) } }
                        )
                    }
                }

                // 9. Securitate
                item {
                    SettingsSectionCard(title = strings.categorySecurity) {
                        SettingsSwitchRow(
                            label = strings.sandboxIsolationLabel,
                            checked = settings.sandboxIsolationEnabled,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(sandboxIsolationEnabled = v) } },
                            subtitle = strings.sandboxIsolationSubtitle
                        )
                        Text(
                            text = "${strings.resourceLimitsLabel}: ${settings.sandboxMaxMemoryMb} MB",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.editorText
                        )
                        Text(
                            text = strings.resourceLimitsSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.lineNumberText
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
                            onCheckedChange = { v -> onUpdateSettings { it.copy(sandboxControlledFileAccess = v) } },
                            subtitle = strings.controlledAccessSubtitle
                        )
                        SettingsSwitchRow(
                            label = strings.networkRestrictionLabel,
                            checked = settings.sandboxRestrictNetwork,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(sandboxRestrictNetwork = v) } },
                            subtitle = strings.networkRestrictionSubtitle
                        )
                        if (isAdPrivacyOptionsRequired) {
                            HorizontalDivider(color = palette.panelBorder)
                            Text(
                                text = strings.adPrivacyOptionsSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.lineNumberText
                            )
                            OutlinedButton(
                                onClick = onOpenAdPrivacyOptions,
                                modifier = Modifier.testTag("settings_ad_privacy_button")
                            ) {
                                Text(strings.adPrivacyOptionsLabel)
                            }
                        }
                    }
                }

                // 10. Reset All
                item {
                    ResetSettingsCard(
                        appLanguage = settings.appLanguage,
                        onResetDefaults = onResetDefaults
                    )
                }

                // 11. Dezvoltator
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

                // 12. Despre QODEX
                item {
                    SettingsSectionCard(title = strings.categoryAbout) {
                        InfoRow("App Name", "QODEX")
                        InfoRow("Version", BuildConfig.VERSION_NAME)
                        InfoRow("Package ID", BuildConfig.APPLICATION_ID)
                        InfoRow("Developer", "Vlad Vațel")
                        InfoRow("Mode", if (isPremium) "Local Execution • Premium (No Ads)" else "Local Execution • Ad-supported")
                    }
                }

                if (!isPremium && canRequestAds) {
                    item {
                        NativeAdvancedAdCard(
                            isPremium = isPremium,
                            canRequestAds = canRequestAds
                        )
                    }
                }
            }
        }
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
