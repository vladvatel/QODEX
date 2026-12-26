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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SouthEast
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.qodex.engine.DiagnosticCoverage
import com.example.qodex.engine.DiagnosticGuideEntry
import com.example.qodex.engine.DiagnosticLibrary
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.DebuggerState
import com.example.qodex.model.DiagnosticIssue
import com.example.qodex.model.EditorTab
import com.example.qodex.model.IssueSeverity
import com.example.qodex.model.LocalQodexStrings
import com.example.qodex.monetization.NativeAdvancedAdCard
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
    isScanning: Boolean = false,
    scanProgressScanned: Int = 0,
    scanProgressTotal: Int = 0,
    isPremium: Boolean = false,
    canRequestAds: Boolean = false,
    onBack: () -> Unit,
    onJumpToIssue: (relativePath: String, line: Int) -> Unit,
    onApplyQuickFix: (DiagnosticIssue) -> Unit = {},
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
                    isScanning = isScanning,
                    scanProgressScanned = scanProgressScanned,
                    scanProgressTotal = scanProgressTotal,
                    isPremium = isPremium,
                    canRequestAds = canRequestAds,
                    onJumpToIssue = onJumpToIssue,
                    onApplyQuickFix = onApplyQuickFix
                )
            } else {
                DebuggerSection(
                    openTabs = openTabs,
                    debuggerState = debuggerState,
                    appLanguage = appLanguage,
                    isPremium = isPremium,
                    canRequestAds = canRequestAds,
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
    isScanning: Boolean,
    scanProgressScanned: Int,
    scanProgressTotal: Int,
    isPremium: Boolean,
    canRequestAds: Boolean,
    onJumpToIssue: (relativePath: String, line: Int) -> Unit,
    onApplyQuickFix: (DiagnosticIssue) -> Unit
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current
    val isRo = appLanguage == AppLanguage.RO
    var filter by remember { mutableStateOf<IssueSeverity?>(null) }
    var explainedIssue by remember { mutableStateOf<DiagnosticIssue?>(null) }
    var quickFixIssue by remember { mutableStateOf<DiagnosticIssue?>(null) }

    val filtered = remember(diagnostics, filter) {
        if (filter == null) diagnostics else diagnostics.filter { it.severity == filter }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isScanning) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (isRo)
                        "Scanare proiect: $scanProgressScanned / $scanProgressTotal fișiere..."
                    else
                        "Scanning project: $scanProgressScanned / $scanProgressTotal files...",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent
                )
                LinearProgressIndicator(
                    progress = {
                        if (scanProgressTotal > 0) (scanProgressScanned.toFloat() / scanProgressTotal).coerceIn(0f, 1f) else 0f
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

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
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.CheckCircleOutline, contentDescription = null, tint = palette.stringColor, modifier = Modifier.size(44.dp))
                    Text(strings.noIssuesFound, style = MaterialTheme.typography.bodyLarge, color = palette.lineNumberText)
                    val catalogCount = DiagnosticLibrary.totalLoadedCount()
                    if (catalogCount > 0) {
                        Text(
                            text = if (isRo)
                                "Bibliotecă offline încărcată: $catalogCount diagnostice de referință (${DiagnosticLibrary.activeCatalogCount()} cu detector/parser/runtime activ)."
                            else
                                "Offline library loaded: $catalogCount reference diagnostics (${DiagnosticLibrary.activeCatalogCount()} with active detector/parser/runtime).",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.lineNumberText
                        )
                    }
                }
            }
            if (!isPremium && canRequestAds) {
                NativeAdvancedAdCard(
                    isPremium = isPremium,
                    canRequestAds = canRequestAds
                )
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
                    val msg = if (isRo) issue.messageRo else issue.messageEn
                    val title = if (isRo) issue.titleRo else issue.titleEn
                    val stageLabel = if (isRo) issue.stage.labelRo else issue.stage.labelEn
                    val locationLabel = when {
                        issue.line != null && issue.column != null -> "${issue.relativePath}:${issue.line}:${issue.column}"
                        issue.line != null -> "${issue.relativePath}:${issue.line}"
                        else -> "${issue.relativePath} • ${if (isRo) "poziție indisponibilă" else "position unavailable"}"
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.panelBackground, RoundedCornerShape(12.dp))
                            .border(1.dp, palette.panelBorder, RoundedCornerShape(12.dp))
                            .clickable(enabled = issue.line != null) {
                                issue.line?.let { onJumpToIssue(issue.relativePath, it) }
                            }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(icon, contentDescription = issue.severity.name, tint = iconTint, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    issue.language?.let { lang ->
                                        DiagnosticBadge(
                                            text = lang.displayName,
                                            accent = false
                                        )
                                    }
                                    DiagnosticBadge(
                                        text = stageLabel,
                                        accent = true
                                    )
                                }
                                Text(
                                    text = locationLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.accent
                                )
                                if (!title.isNullOrBlank() && title != msg) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.editorText
                                    )
                                }
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.editorText
                                )
                                issue.originalMessage?.takeIf { it.isNotBlank() }?.let { raw ->
                                    Text(
                                        text = raw,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = palette.lineNumberText
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (issue.quickFix != null) {
                                OutlinedButton(
                                    onClick = { quickFixIssue = issue },
                                    modifier = Modifier.testTag("quick_fix_button_${issue.ruleId ?: "generic"}")
                                ) {
                                    Text(if (isRo) "Aplică repararea" else "Apply fix")
                                }
                            }
                            TextButton(
                                onClick = { explainedIssue = issue },
                                modifier = Modifier.testTag("explain_issue_button_${issue.ruleId ?: "generic"}")
                            ) {
                                Icon(Icons.Default.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isRo) "Explică problema" else "Explain issue")
                            }
                        }
                    }
                }

                if (!isPremium && canRequestAds) {
                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        NativeAdvancedAdCard(
                            isPremium = isPremium,
                            canRequestAds = canRequestAds
                        )
                    }
                }
            }
        }
    }

    explainedIssue?.let { issue ->
        val guide = DiagnosticLibrary.findByRuleId(issue.guideId ?: issue.ruleId)
            ?: issue.originalMessage?.let { DiagnosticLibrary.findByOriginalIdentifier(it) }
        OfflineDiagnosticGuideDialog(
            issue = issue,
            guide = guide,
            appLanguage = appLanguage,
            onOpenQuickFix = issue.quickFix?.let {
                {
                    explainedIssue = null
                    quickFixIssue = issue
                }
            },
            onDismiss = { explainedIssue = null }
        )
    }

    quickFixIssue?.let { issue ->
        val fix = issue.quickFix
        if (fix != null) {
            QuickFixPreviewDialog(
                issue = issue,
                appLanguage = appLanguage,
                onConfirmApply = {
                    quickFixIssue = null
                    onApplyQuickFix(issue)
                },
                onDismiss = { quickFixIssue = null }
            )
        }
    }
}

@Composable
private fun DiagnosticBadge(text: String, accent: Boolean) {
    val palette = LocalEditorPalette.current
    Surface(
        color = if (accent) palette.accent.copy(alpha = 0.14f) else palette.panelSurface,
        shape = RoundedCornerShape(6.dp),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = if (accent) palette.accent.copy(alpha = 0.45f) else palette.panelBorder
        )
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = if (accent) palette.accent else palette.lineNumberText
        )
    }
}

@Composable
private fun QuickFixPreviewDialog(
    issue: DiagnosticIssue,
    appLanguage: AppLanguage,
    onConfirmApply: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalEditorPalette.current
    val isRo = appLanguage == AppLanguage.RO
    val fix = issue.quickFix ?: return

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelBackground,
        title = {
            Text(
                text = if (isRo) fix.labelRo else fix.labelEn,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.editorText
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isRo) fix.descriptionRo else fix.descriptionEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.editorText
                )
                GuideBubble(
                    label = if (isRo) "Înainte" else "Before",
                    text = fix.originalSnippet,
                    monospace = true
                )
                GuideBubble(
                    label = if (isRo) "După reparare" else "After fix",
                    text = fix.fixedSnippet,
                    monospace = true
                )
                Text(
                    text = if (isRo)
                        "Siguranță: fișierul este verificat prin hash înainte de modificare, modificarea poate fi anulată imediat cu Undo, iar codul nu este rulat automat."
                    else
                        "Safety: file hash is verified before editing, the change is immediately undoable, and code is never auto-executed.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.lineNumberText
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmApply,
                modifier = Modifier.testTag("quick_fix_confirm_button")
            ) {
                Text(if (isRo) "Aplică repararea" else "Apply fix")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("quick_fix_cancel_button")) {
                Text(if (isRo) "Anulează" else "Cancel")
            }
        }
    )
}

/**
 * Fixed 6-part editorial bubble-style offline guide (NO free-text input, NO AI claims, NO network).
 */
@Composable
private fun OfflineDiagnosticGuideDialog(
    issue: DiagnosticIssue,
    guide: DiagnosticGuideEntry?,
    appLanguage: AppLanguage,
    onOpenQuickFix: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current
    val isRo = appLanguage == AppLanguage.RO
    val coverage = guide?.coverage ?: DiagnosticCoverage.fromRaw(issue.coverageTag)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelBackground,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.MenuBook, contentDescription = null, tint = palette.accent)
                Column {
                    Text(
                        text = if (isRo) "QODEX Guide (Offline)" else "QODEX Guide (Offline)",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.editorText
                    )
                    Text(
                        text = if (isRo)
                            "Bibliotecă locală fixă (${DiagnosticLibrary.totalLoadedCount()} intrări) — zero rețea, nu este AI generativ"
                        else
                            "Fixed local library (${DiagnosticLibrary.totalLoadedCount()} entries) — zero network, not generative AI",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.lineNumberText
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GuideBubble(
                    label = if (isRo) "Identificator original" else "Original identifier",
                    text = guide?.originalIdentifier ?: issue.originalMessage ?: issue.ruleId ?: "—",
                    monospace = true
                )
                GuideBubble(
                    label = if (isRo) "Ce înseamnă problema?" else "What does this mean?",
                    text = when {
                        guide != null -> if (isRo) guide.explanationRo else guide.explanationEn
                        else -> if (isRo) issue.messageRo else issue.messageEn
                    }
                )
                if (guide != null) {
                    val cause = if (isRo) guide.causeRo else guide.causeEn
                    if (cause.isNotBlank()) {
                        GuideBubble(
                            label = if (isRo) "De ce apare?" else "Why does it happen?",
                            text = cause
                        )
                    }
                    if (guide.badExample.isNotBlank()) {
                        GuideBubble(
                            label = if (isRo) "Exemplu incorect" else "Incorrect example",
                            text = guide.badExample,
                            monospace = true
                        )
                    }
                    if (guide.goodExample.isNotBlank()) {
                        GuideBubble(
                            label = if (isRo) "Exemplu corect" else "Correct example",
                            text = guide.goodExample,
                            monospace = true
                        )
                    }
                    val guidance = if (isRo) guide.guidanceRo else guide.guidanceEn
                    if (guidance.isNotBlank()) {
                        GuideBubble(
                            label = if (isRo) "Cum o rezolvi?" else "How to fix it?",
                            text = guidance
                        )
                    }
                    val verification = if (isRo) guide.verificationRo else guide.verificationEn
                    if (verification.isNotBlank()) {
                        GuideBubble(
                            label = if (isRo) "Verificare" else "Verification",
                            text = verification
                        )
                    }
                }
                Text(
                    text = if (isRo) "Statut: ${coverage.labelRo}" else "Status: ${coverage.labelEn}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent
                )
            }
        },
        dismissButton = if (onOpenQuickFix != null) {
            {
                OutlinedButton(
                    onClick = onOpenQuickFix,
                    modifier = Modifier.testTag("offline_guide_quick_fix_button")
                ) {
                    Text(if (isRo) "Previzualizează repararea" else "Preview fix")
                }
            }
        } else null,
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("offline_guide_close_button")) {
                Text(strings.close)
            }
        }
    )
}

@Composable
private fun GuideBubble(label: String, text: String, monospace: Boolean = false) {
    val palette = LocalEditorPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.panelSurface, RoundedCornerShape(12.dp))
            .border(1.dp, palette.panelBorder, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = palette.accent
        )
        Text(
            text = text,
            style = if (monospace) {
                MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily)
            } else {
                MaterialTheme.typography.bodySmall
            },
            color = palette.editorText
        )
    }
}

@Composable
private fun DebuggerSection(
    openTabs: List<EditorTab>,
    debuggerState: DebuggerState,
    appLanguage: AppLanguage,
    isPremium: Boolean,
    canRequestAds: Boolean,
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
