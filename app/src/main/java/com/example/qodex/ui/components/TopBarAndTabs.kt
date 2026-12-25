package com.example.qodex.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Web
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.EditorTab
import com.example.qodex.model.IdeSettings
import com.example.qodex.model.LocalQodexStrings
import com.example.ui.theme.LocalEditorPalette
import com.example.ui.theme.PremiumGold

@Composable
fun QodexTopBar(
    projectName: String,
    activeLanguageName: String,
    appLanguage: AppLanguage,
    onOpenExplorer: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPremium: () -> Unit,
    onOpenLanguages: () -> Unit,
    onOpenProblemsAndDebug: () -> Unit,
    onOpenImportExport: () -> Unit,
    onOpenDeveloperProfiles: () -> Unit,
    onToggleLanguage: () -> Unit,
    onOpenIntelligence: () -> Unit = {}
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.panelBackground)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Main Menu Button (fixed order)
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("main_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Menu,
                        contentDescription = strings.mainMenu,
                        tint = palette.editorText
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(strings.projectExplorer) },
                        leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenExplorer()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(strings.languages) },
                        leadingIcon = { Icon(Icons.Default.Code, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenLanguages()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(strings.problemsAndDebug) },
                        leadingIcon = { Icon(Icons.Default.BugReport, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenProblemsAndDebug()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("QODEX Intelligence (Pro)") },
                        leadingIcon = { Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = PremiumGold) },
                        onClick = {
                            menuExpanded = false
                            onOpenIntelligence()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(strings.importExport) },
                        leadingIcon = { Icon(Icons.Default.ImportExport, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenImportExport()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(strings.developerProfilesTitle) },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenDeveloperProfiles()
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (appLanguage == AppLanguage.RO) "Limbă: Română -> EN"
                                else "Language: English -> RO"
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.Language, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onToggleLanguage()
                        }
                    )
                }
            }

            // Brand Logo + Name + Active Language Pill + Project
            Image(
                painter = painterResource(id = R.drawable.qodex_icon_fg_1797450200368),
                contentDescription = "QODEX logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = strings.appName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        ),
                        color = palette.editorText,
                        maxLines = 1
                    )
                    Surface(
                        color = palette.accent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("top_bar_language_badge")
                    ) {
                        Text(
                            text = activeLanguageName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = projectName,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.lineNumberText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(onClick = onOpenExplorer)
                )
            }

            // Search Button
            IconButton(
                onClick = onOpenSearch,
                modifier = Modifier.testTag("search_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = strings.search,
                    tint = palette.editorText
                )
            }

            // Settings Button
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("settings_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = strings.settings,
                    tint = palette.editorText
                )
            }

            // Visible PREMIUM Button (solid yellow with black text)
            Button(
                onClick = onOpenPremium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PremiumGold,
                    contentColor = Color.Black
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(36.dp)
                    .minimumInteractiveComponentSize()
                    .border(1.dp, Color(0xFFEAB308), RoundedCornerShape(10.dp))
                    .testTag("premium_button")
            ) {
                Icon(
                    imageVector = Icons.Default.WorkspacePremium,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = strings.premiumButton,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
            }
        }
        HorizontalDivider(color = palette.panelBorder, thickness = 1.dp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorActionToolbar(
    settings: IdeSettings,
    errorCount: Int,
    warningCount: Int,
    canUndo: Boolean,
    canRedo: Boolean,
    onRun: () -> Unit,
    onDebug: () -> Unit,
    onOpenWebPreview: () -> Unit,
    onFormat: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleFindReplace: () -> Unit,
    onOpenProblems: () -> Unit,
    onOpenExplorer: () -> Unit
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current
    val iconSize = settings.toolbarDensity.iconSizeDp.dp
    val btnHeight = settings.toolbarDensity.buttonHeightDp.dp

    // Non-scrolling two-row / wrapping layout so all enabled controls + locked Errors badge remain immediately accessible
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.panelSurface)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("editor_action_toolbar"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (settings.showToolbarExplorer) {
            ToolbarIconChip(
                onClick = onOpenExplorer,
                contentDescription = strings.projectExplorer,
                testTag = "explorer_shortcut_button"
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = strings.projectExplorer, tint = palette.editorText, modifier = Modifier.size(iconSize))
            }
        }

        if (settings.showToolbarRun) {
            Button(
                onClick = onRun,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.accentOnColor
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .height(btnHeight)
                    .minimumInteractiveComponentSize()
                    .testTag("run_button")
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(iconSize))
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.run, style = MaterialTheme.typography.labelLarge)
            }
        }

        if (settings.showToolbarDebug) {
            Surface(
                onClick = onDebug,
                color = palette.panelBackground,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .height(btnHeight)
                    .minimumInteractiveComponentSize()
                    .border(1.dp, palette.panelBorder, RoundedCornerShape(8.dp))
                    .testTag("debug_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.BugReport, contentDescription = null, tint = palette.warningColor, modifier = Modifier.size(iconSize))
                    Text(strings.debug, style = MaterialTheme.typography.labelLarge, color = palette.editorText)
                }
            }
        }

        if (settings.showToolbarPreview) {
            Surface(
                onClick = onOpenWebPreview,
                color = palette.panelBackground,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .height(btnHeight)
                    .minimumInteractiveComponentSize()
                    .border(1.dp, palette.panelBorder, RoundedCornerShape(8.dp))
                    .testTag("web_preview_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.Web, contentDescription = null, tint = palette.functionColor, modifier = Modifier.size(iconSize))
                    Text(strings.previewWeb, style = MaterialTheme.typography.labelLarge, color = palette.editorText)
                }
            }
        }

        if (settings.showToolbarFormat) {
            ToolbarIconChip(
                onClick = onFormat,
                contentDescription = strings.formatCode,
                testTag = "format_button"
            ) {
                Icon(
                    imageVector = Icons.Default.AutoFixHigh,
                    contentDescription = strings.formatCode,
                    tint = palette.accent,
                    modifier = Modifier.size(iconSize)
                )
            }
        }

        if (settings.showToolbarFind) {
            ToolbarIconChip(
                onClick = onToggleFindReplace,
                contentDescription = strings.findInFile,
                testTag = "find_in_file_button"
            ) {
                Icon(Icons.Default.FindInPage, contentDescription = strings.findInFile, tint = palette.editorText, modifier = Modifier.size(iconSize))
            }
        }

        if (settings.showToolbarUndoRedo) {
            ToolbarIconChip(
                onClick = onUndo,
                enabled = canUndo,
                contentDescription = strings.undo,
                testTag = "undo_button"
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Undo,
                    contentDescription = strings.undo,
                    tint = if (canUndo) palette.editorText else palette.lineNumberText.copy(alpha = 0.4f),
                    modifier = Modifier.size(iconSize)
                )
            }
            ToolbarIconChip(
                onClick = onRedo,
                enabled = canRedo,
                contentDescription = strings.redo,
                testTag = "redo_button"
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Redo,
                    contentDescription = strings.redo,
                    tint = if (canRedo) palette.editorText else palette.lineNumberText.copy(alpha = 0.4f),
                    modifier = Modifier.size(iconSize)
                )
            }
        }

        // LOCKED: Errors / Warnings button can NEVER be hidden or removed
        Surface(
            onClick = onOpenProblems,
            color = if (errorCount > 0) palette.errorColor.copy(alpha = 0.16f) else palette.panelBackground,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .height(btnHeight)
                .minimumInteractiveComponentSize()
                .border(
                    1.dp,
                    if (errorCount > 0) palette.errorColor.copy(alpha = 0.6f) else palette.panelBorder,
                    RoundedCornerShape(8.dp)
                )
                .testTag("problems_badge_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    Icons.Default.ErrorOutline,
                    contentDescription = strings.problemsAndDebug,
                    tint = if (errorCount > 0) palette.errorColor else palette.lineNumberText,
                    modifier = Modifier.size(iconSize)
                )
                Text(
                    text = "$errorCount/$warningCount",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.editorText
                )
            }
        }
    }
    HorizontalDivider(color = palette.panelBorder, thickness = 1.dp)
}

@Composable
private fun ToolbarIconChip(
    onClick: () -> Unit,
    enabled: Boolean = true,
    contentDescription: String,
    testTag: String,
    content: @Composable () -> Unit
) {
    val palette = LocalEditorPalette.current
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = palette.panelBackground,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .border(1.dp, palette.panelBorder, RoundedCornerShape(8.dp))
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

@Composable
fun OpenFileTabStrip(
    tabs: List<EditorTab>,
    activeIndex: Int,
    settings: IdeSettings,
    onSelectTab: (Int) -> Unit,
    onCloseTab: (Int) -> Unit
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current

    if (!settings.showTabStrip || tabs.isEmpty()) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.tabBarBackground)
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEachIndexed { index, tab ->
            val isActive = index == activeIndex
            val langDotColor = when (tab.language) {
                CodeLanguage.PYTHON -> Color(0xFF38BDF8)
                CodeLanguage.JSON -> Color(0xFFFACC15)
                CodeLanguage.HTML -> Color(0xFFF97316)
                CodeLanguage.CSS -> Color(0xFF60A5FA)
                CodeLanguage.JAVASCRIPT -> Color(0xFFFDE047)
                CodeLanguage.TYPESCRIPT -> Color(0xFF3B82F6)
                CodeLanguage.KOTLIN -> Color(0xFFA855F7)
                CodeLanguage.JAVA -> Color(0xFFFB923C)
                CodeLanguage.C, CodeLanguage.CPP -> Color(0xFF94A3B8)
                CodeLanguage.PHP -> Color(0xFF818CF8)
                else -> palette.accent
            }

            Row(
                modifier = Modifier
                    .widthIn(min = 104.dp, max = settings.tabMaxWidthDp.dp)
                    .background(if (isActive) palette.tabActiveBackground else palette.tabBarBackground)
                    .clickable { onSelectTab(index) }
                    .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
                    .testTag("editor_tab_$index"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(langDotColor)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (tab.isDirty) "${tab.fileName} •" else tab.fileName,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    color = if (isActive) palette.editorText else palette.lineNumberText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                IconButton(
                    onClick = { onCloseTab(index) },
                    modifier = Modifier.testTag("close_tab_$index")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = strings.closeTab,
                        tint = palette.lineNumberText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
    HorizontalDivider(color = palette.panelBorder, thickness = 1.dp)
}
