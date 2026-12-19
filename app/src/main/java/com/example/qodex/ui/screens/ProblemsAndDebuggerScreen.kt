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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SouthEast
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.DebuggerState
import com.example.qodex.model.DiagnosticIssue
import com.example.qodex.model.EditorTab
import com.example.qodex.model.IssueSeverity
import com.example.qodex.model.LocalQodexStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalEditorPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProblemsAndDebuggerScreen(
    diagnostics: List<DiagnosticIssue>,
    openTabs: List<EditorTab>,
    debuggerState: DebuggerState,
    appLanguage: AppLanguage,
    initialTab: Int = 0,
    onBack: () -> Unit,
    onJumpToIssue: (relativePath: String, line: Int) -> Unit,
    onPrepareDebug: () -> Unit,
    onDebugAction: (String) -> Unit,
    onContinueDebug: () -> Unit = { onDebugAction("Continue") }
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current
    var selectedSection by remember { mutableIntStateOf(initialTab) }

    Scaffold(
        containerColor = palette.editorBackground,
        topBar = {
            TopAppBar(
                title = { Text(strings.problemsAndDebug, color = palette.editorText) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("problems_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back, tint = palette.editorText)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.panelBackground)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
        ) {
            TabRow(
                selectedTabIndex = selectedSection,
                containerColor = palette.panelBackground,
                contentColor = palette.accent
            ) {
                Tab(
                    selected = selectedSection == 0,
                    onClick = { selectedSection = 0 },
                    text = { Text("${strings.errorsTab} / ${strings.warningsTab} (${diagnostics.size})") }
                )
                Tab(
                    selected = selectedSection == 1,
                    onClick = { selectedSection = 1 },
                    text = { Text(strings.debuggerTitle) }
                )
            }

            if (selectedSection == 0) {
                ProblemsSection(
                    diagnostics = diagnostics,
                    appLanguage = appLanguage,
                    onJumpToIssue = onJumpToIssue
                )
            } else {
                DebuggerSection(
                    openTabs = openTabs,
                    debuggerState = debuggerState,
                    appLanguage = appLanguage,
                    onContinueDebug = onContinueDebug,
                    onDebugAction = onDebugAction
                )
            }
        }
    }
}

@Composable
private fun ProblemsSection(
    diagnostics: List<DiagnosticIssue>,
    appLanguage: AppLanguage,
    onJumpToIssue: (relativePath: String, line: Int) -> Unit
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current
    var filter by remember { mutableStateOf<IssueSeverity?>(null) }

    val filtered = remember(diagnostics, filter) {
        if (filter == null) diagnostics else diagnostics.filter { it.severity == filter }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = filter == IssueSeverity.ERROR,
                onClick = { filter = if (filter == IssueSeverity.ERROR) null else IssueSeverity.ERROR },
                label = { Text("${strings.errorsTab} (${diagnostics.count { it.severity == IssueSeverity.ERROR }})") }
            )
            FilterChip(
                selected = filter == IssueSeverity.WARNING,
                onClick = { filter = if (filter == IssueSeverity.WARNING) null else IssueSeverity.WARNING },
                label = { Text("${strings.warningsTab} (${diagnostics.count { it.severity == IssueSeverity.WARNING }})") }
            )
            FilterChip(
                selected = filter == IssueSeverity.INFORMATION,
                onClick = { filter = if (filter == IssueSeverity.INFORMATION) null else IssueSeverity.INFORMATION },
                label = { Text("${strings.infoTab} (${diagnostics.count { it.severity == IssueSeverity.INFORMATION }})") }
            )
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.CheckCircleOutline, contentDescription = null, tint = palette.stringColor, modifier = Modifier.size(44.dp))
                    Text(strings.noIssuesFound, style = MaterialTheme.typography.bodyLarge, color = palette.lineNumberText)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { issue ->
                    val icon = when (issue.severity) {
                        IssueSeverity.ERROR -> Icons.Default.Error
                        IssueSeverity.WARNING -> Icons.Default.Warning
                        IssueSeverity.INFORMATION -> Icons.Default.Info
                    }
                    val iconTint = when (issue.severity) {
                        IssueSeverity.ERROR -> palette.errorColor
                        IssueSeverity.WARNING -> palette.warningColor
                        IssueSeverity.INFORMATION -> palette.accent
                    }
                    val msg = if (appLanguage == AppLanguage.RO) issue.messageRo else issue.messageEn

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.panelBackground, RoundedCornerShape(12.dp))
                            .border(1.dp, palette.panelBorder, RoundedCornerShape(12.dp))
                            .clickable { onJumpToIssue(issue.relativePath, issue.line) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(icon, contentDescription = issue.severity.name, tint = iconTint, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${issue.relativePath}:${issue.line}",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.accent
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.editorText
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DebuggerSection(
    openTabs: List<EditorTab>,
    debuggerState: DebuggerState,
    appLanguage: AppLanguage,
    onContinueDebug: () -> Unit,
    onDebugAction: (String) -> Unit
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current

    val allBreakpoints = remember(openTabs) {
        openTabs.flatMap { tab -> tab.breakpoints.sorted().map { tab.relativePath to it } }
    }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = palette.warningColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.warningColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.BugReport, contentDescription = null, tint = palette.warningColor)
                    Text(
                        text = strings.debuggerBannerNotice,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.editorText
                    )
                }
            }
        }

        // Controls
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.panelBackground, RoundedCornerShape(14.dp))
                    .border(1.dp, palette.panelBorder, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onContinueDebug,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("debug_continue_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.continueDebug)
                    }
                    Button(
                        onClick = { onDebugAction("Stop") },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.errorColor),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("debug_stop_button")
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.stopDebug)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onDebugAction("Step Over") },
                        modifier = Modifier.weight(1f).testTag("debug_step_over_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.stepOver, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onDebugAction("Step Into") },
                        modifier = Modifier.weight(1f).testTag("debug_step_into_button")
                    ) {
                        Icon(Icons.Default.SouthEast, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.stepInto, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onDebugAction("Step Out") },
                        modifier = Modifier.weight(1f).testTag("debug_step_out_button")
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.stepOut, maxLines = 1)
                    }
                }
            }
        }

        // Execution state panel
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.panelBackground, RoundedCornerShape(14.dp))
                    .border(1.dp, palette.panelBorder, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(strings.executionStatePanel, style = MaterialTheme.typography.titleMedium, color = palette.accent)
                HorizontalDivider(color = palette.panelBorder)
                Text(
                    text = if (appLanguage == AppLanguage.RO) debuggerState.statusLabelRo else debuggerState.statusLabelEn,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.editorText
                )
                Text(
                    text = "File: ${debuggerState.activeFile.ifEmpty { "—" }} • Line: ${debuggerState.currentLine ?: "—"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.lineNumberText
                )
            }
        }

        // Breakpoints panel
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.panelBackground, RoundedCornerShape(14.dp))
                    .border(1.dp, palette.panelBorder, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(strings.breakpointsLabel, style = MaterialTheme.typography.titleMedium, color = palette.accent)
                HorizontalDivider(color = palette.panelBorder)
                if (allBreakpoints.isEmpty()) {
                    Text(
                        text = if (appLanguage == AppLanguage.RO)
                            "Atinge orice număr de linie din editor pentru a adăuga un breakpoint."
                        else
                            "Tap any line number in the editor gutter to toggle a breakpoint.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.lineNumberText
                    )
                } else {
                    allBreakpoints.forEach { (path, line) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(palette.errorColor)
                            )
                            Text(
                                text = "$path : line $line",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = palette.editorText
                            )
                        }
                    }
                }
            }
        }

        // Variables panel
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.panelBackground, RoundedCornerShape(14.dp))
                    .border(1.dp, palette.panelBorder, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(strings.variablesPanel, style = MaterialTheme.typography.titleMedium, color = palette.accent)
                HorizontalDivider(color = palette.panelBorder)
                if (debuggerState.variables.isEmpty()) {
                    Text("—", style = MaterialTheme.typography.bodySmall, color = palette.lineNumberText)
                } else {
                    debuggerState.variables.forEach { variable ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${variable.name}: ${variable.type}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = palette.functionColor
                            )
                            Text(
                                text = variable.value,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = palette.stringColor
                            )
                        }
                    }
                }
            }
        }
    }
}
