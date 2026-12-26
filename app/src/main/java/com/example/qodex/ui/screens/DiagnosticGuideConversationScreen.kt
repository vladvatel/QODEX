package com.example.qodex.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.qodex.engine.DiagnosticCoverage
import com.example.qodex.engine.DiagnosticGuideEntry
import com.example.qodex.engine.DiagnosticLibrary
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.DiagnosticIssue
import com.example.qodex.model.IssueSeverity
import com.example.qodex.ui.components.IntelligenceAssistantMessageBubble
import com.example.qodex.ui.components.IntelligenceComposerBar
import com.example.qodex.ui.components.IntelligenceModelSelectorDock
import com.example.qodex.ui.components.OFFLINE_GUIDE_SOURCE_EN
import com.example.qodex.ui.components.OFFLINE_GUIDE_SOURCE_RO
import com.example.qodex.ui.components.QodexIntelligenceTopBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalEditorPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Full-width conversational presentation for QODEX Guide offline explanations,
 * unified visually with QODEX Intelligence.
 *
 * Strictly honest behavior:
 * - No fake user message bubble before the explanation.
 * - Loading indicator matches only the real local library lookup (zero artificial delays or fake reasoning).
 * - Discrete attribution: "Sursă: biblioteca offline QODEX Guide".
 * - Composer bar is strictly locked for non-Pro users and opens Premium with Pro selected contextually.
 */
@Composable
fun DiagnosticExplanationConversationDialog(
    issue: DiagnosticIssue,
    appLanguage: AppLanguage,
    intelligenceState: IntelligenceChatUiState,
    guideLoader: suspend (DiagnosticIssue) -> DiagnosticGuideEntry? = { target ->
        withContext(Dispatchers.Default) {
            DiagnosticLibrary.findByRuleId(target.guideId ?: target.ruleId)
                ?: target.originalMessage?.let { DiagnosticLibrary.findByOriginalIdentifier(it) }
        }
    },
    onOpenQuickFix: (() -> Unit)? = null,
    onJumpToCode: (() -> Unit)? = null,
    onSelectModel: (IntelligenceModelOption) -> Unit = {},
    onSelectAuto: () -> Unit = {},
    onDraftChange: (String) -> Unit = {},
    onSendMessage: () -> Unit = {},
    onOpenProUpgrade: () -> Unit = {},
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(onBack = onDismiss)
        DiagnosticExplanationConversationContent(
            issue = issue,
            appLanguage = appLanguage,
            intelligenceState = intelligenceState,
            guideLoader = guideLoader,
            onOpenQuickFix = onOpenQuickFix,
            onJumpToCode = onJumpToCode,
            onSelectModel = onSelectModel,
            onSelectAuto = onSelectAuto,
            onDraftChange = onDraftChange,
            onSendMessage = onSendMessage,
            onOpenProUpgrade = onOpenProUpgrade,
            onDismiss = onDismiss
        )
    }
}

@Composable
fun DiagnosticExplanationConversationContent(
    issue: DiagnosticIssue,
    appLanguage: AppLanguage,
    intelligenceState: IntelligenceChatUiState,
    guideLoader: suspend (DiagnosticIssue) -> DiagnosticGuideEntry?,
    onOpenQuickFix: (() -> Unit)?,
    onJumpToCode: (() -> Unit)?,
    onSelectModel: (IntelligenceModelOption) -> Unit,
    onSelectAuto: () -> Unit,
    onDraftChange: (String) -> Unit,
    onSendMessage: () -> Unit,
    onOpenProUpgrade: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalEditorPalette.current
    val isRo = appLanguage == AppLanguage.RO

    var isLoadingGuide by remember(issue.id) { mutableStateOf(true) }
    var resolvedGuide by remember(issue.id) { mutableStateOf<DiagnosticGuideEntry?>(null) }

    LaunchedEffect(issue.id) {
        isLoadingGuide = true
        resolvedGuide = guideLoader(issue)
        isLoadingGuide = false
    }

    val coverage = resolvedGuide?.coverage ?: DiagnosticCoverage.fromRaw(issue.coverageTag)
    val isLocked = intelligenceState.accessState == IntelligenceAccessState.LOCKED_REQUIRES_PRO

    Scaffold(
        containerColor = palette.editorBackground,
        topBar = {
            QodexIntelligenceTopBar(
                appLanguage = appLanguage,
                showProBadge = isLocked,
                backButtonTestTag = "offline_guide_close_button",
                onBack = onDismiss
            )
        }
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
                .imePadding()
        ) {
            val defaultSelectorExpanded = maxHeight >= 600.dp
            var selectorExpanded by remember(defaultSelectorExpanded) {
                mutableStateOf(defaultSelectorExpanded)
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Full-width conversation area — NO fake user message bubble before the explanation
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("offline_guide_conversation_list"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isLoadingGuide) {
                        item(key = "loading_explanation") {
                            IntelligenceAssistantMessageBubble(
                                headerTag = "QODEX Intelligence",
                                headerTagColor = palette.accent,
                                modifier = Modifier.testTag("offline_guide_loading_card")
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = palette.accent
                                        )
                                        Text(
                                            text = if (isRo)
                                                "Se caută explicația în biblioteca locală..."
                                            else
                                                "Searching explanation in local library...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.editorText
                                        )
                                    }
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = palette.accent
                                    )
                                }
                            }
                        }
                    } else {
                        item(key = "offline_guide_message_${issue.id}") {
                            IntelligenceAssistantMessageBubble(
                                headerTag = "QODEX Intelligence",
                                headerTagColor = palette.accent,
                                sourceLabel = if (isRo) OFFLINE_GUIDE_SOURCE_RO else OFFLINE_GUIDE_SOURCE_EN,
                                sourceTagTestTag = "offline_guide_source_label",
                                modifier = Modifier.testTag("offline_guide_assistant_bubble")
                            ) {
                                DiagnosticGuideBody(
                                    issue = issue,
                                    guide = resolvedGuide,
                                    coverage = coverage,
                                    isRo = isRo,
                                    onOpenQuickFix = onOpenQuickFix,
                                    onJumpToCode = onJumpToCode
                                )
                            }
                        }
                    }

                    // Real follow-up messages (only populated when Pro + live backend are active)
                    items(intelligenceState.messages, key = { it.id }) { msg ->
                        if (msg.isUser) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Surface(
                                    color = palette.accent.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .widthIn(max = 520.dp)
                                        .border(1.dp, palette.accent, RoundedCornerShape(16.dp))
                                ) {
                                    Text(
                                        text = if (isRo) msg.textRo else msg.textEn,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.editorText,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        } else {
                            IntelligenceAssistantMessageBubble(
                                headerTag = msg.modelTag ?: "QODEX Intelligence",
                                headerTagColor = palette.accent
                            ) {
                                Text(
                                    text = if (isRo) msg.textRo else msg.textEn,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.editorText
                                )
                            }
                        }
                    }
                }

                // Inline rejection notice if ViewModel blocked an action
                val rejection = if (isRo) intelligenceState.lastRejectionMessageRo else intelligenceState.lastRejectionMessageEn
                if (!rejection.isNullOrBlank()) {
                    Text(
                        text = rejection,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.warningColor
                    )
                }

                // Model selector placed immediately above the composer bar
                IntelligenceModelSelectorDock(
                    selectedModel = intelligenceState.selectedModel,
                    isAutoSelected = intelligenceState.isAutoSelected,
                    accessState = intelligenceState.accessState,
                    appLanguage = appLanguage,
                    hasFreeModelsRoute = intelligenceState.hasFreeModelsRoute,
                    showOfflineModeChip = true,
                    isExpanded = selectorExpanded,
                    onToggleExpanded = { selectorExpanded = !selectorExpanded },
                    onSelectAuto = onSelectAuto,
                    onSelectModel = onSelectModel
                )

                // Composer bar (disabled for non-Pro / unconfigured states)
                IntelligenceComposerBar(
                    draftInput = intelligenceState.draftInput,
                    accessState = intelligenceState.accessState,
                    appLanguage = appLanguage,
                    onDraftChange = onDraftChange,
                    onSendMessage = onSendMessage,
                    onOpenProUpgrade = onOpenProUpgrade,
                    inputTestTag = "guide_intelligence_message_input",
                    sendButtonTestTag = "guide_intelligence_send_button",
                    upgradeButtonTestTag = "guide_intelligence_upgrade_pro_button"
                )
            }
        }
    }
}

@Composable
private fun DiagnosticGuideBody(
    issue: DiagnosticIssue,
    guide: DiagnosticGuideEntry?,
    coverage: DiagnosticCoverage,
    isRo: Boolean,
    onOpenQuickFix: (() -> Unit)?,
    onJumpToCode: (() -> Unit)?
) {
    val palette = LocalEditorPalette.current
    val severityIcon = when (issue.severity) {
        IssueSeverity.ERROR -> Icons.Default.Error
        IssueSeverity.WARNING -> Icons.Default.Warning
        IssueSeverity.INFORMATION -> Icons.Default.Info
    }
    val severityTint = when (issue.severity) {
        IssueSeverity.ERROR -> palette.errorColor
        IssueSeverity.WARNING -> palette.warningColor
        IssueSeverity.INFORMATION -> palette.accent
    }
    val stageLabel = if (isRo) issue.stage.labelRo else issue.stage.labelEn
    val title = (if (isRo) issue.titleRo else issue.titleEn)
        ?.takeIf { it.isNotBlank() }
        ?: (if (isRo) issue.messageRo else issue.messageEn)
    val locationLabel = when {
        issue.line != null && issue.column != null -> "${issue.relativePath}:${issue.line}:${issue.column}"
        issue.line != null -> "${issue.relativePath}:${issue.line}"
        else -> "${issue.relativePath} • ${if (isRo) "poziție indisponibilă" else "position unavailable"}"
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Metadata badges
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = severityIcon,
                contentDescription = issue.severity.name,
                tint = severityTint,
                modifier = Modifier.size(18.dp)
            )
            issue.language?.let { lang ->
                Surface(
                    color = palette.panelBackground,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, palette.panelBorder)
                ) {
                    Text(
                        text = lang.displayName,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.lineNumberText
                    )
                }
            }
            Surface(
                color = palette.accent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f))
            ) {
                Text(
                    text = stageLabel,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent
                )
            }
        }

        // Title & location
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.editorText
            )
            Text(
                text = locationLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                color = palette.accent,
                modifier = if (onJumpToCode != null) {
                    Modifier.clickable(onClick = onJumpToCode)
                } else {
                    Modifier
                }
            )
        }

        GuideSectionCard(
            label = if (isRo) "Identificator original" else "Original identifier",
            text = guide?.originalIdentifier ?: issue.originalMessage ?: issue.ruleId ?: "—",
            monospace = true
        )
        GuideSectionCard(
            label = if (isRo) "Ce înseamnă problema?" else "What does this mean?",
            text = if (guide != null) {
                if (isRo) guide.explanationRo else guide.explanationEn
            } else {
                if (isRo) issue.messageRo else issue.messageEn
            }
        )
        if (guide != null) {
            val cause = if (isRo) guide.causeRo else guide.causeEn
            if (cause.isNotBlank()) {
                GuideSectionCard(
                    label = if (isRo) "De ce apare?" else "Why does it happen?",
                    text = cause
                )
            }
            if (guide.badExample.isNotBlank()) {
                GuideSectionCard(
                    label = if (isRo) "Exemplu incorect" else "Incorrect example",
                    text = guide.badExample,
                    monospace = true
                )
            }
            if (guide.goodExample.isNotBlank()) {
                GuideSectionCard(
                    label = if (isRo) "Exemplu corect" else "Correct example",
                    text = guide.goodExample,
                    monospace = true
                )
            }
            val guidance = if (isRo) guide.guidanceRo else guide.guidanceEn
            if (guidance.isNotBlank()) {
                GuideSectionCard(
                    label = if (isRo) "Cum o rezolvi?" else "How to fix it?",
                    text = guidance
                )
            }
            val verification = if (isRo) guide.verificationRo else guide.verificationEn
            if (verification.isNotBlank()) {
                GuideSectionCard(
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

        if (onOpenQuickFix != null || onJumpToCode != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onOpenQuickFix != null) {
                    OutlinedButton(
                        onClick = onOpenQuickFix,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("offline_guide_quick_fix_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Build,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isRo) "Previzualizează repararea" else "Preview fix",
                            maxLines = 1
                        )
                    }
                }
                if (onJumpToCode != null) {
                    OutlinedButton(
                        onClick = onJumpToCode,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("offline_guide_jump_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isRo) "Mergi la cod" else "Jump to code",
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideSectionCard(
    label: String,
    text: String,
    monospace: Boolean = false
) {
    val palette = LocalEditorPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.panelBackground, RoundedCornerShape(12.dp))
            .border(1.dp, palette.panelBorder, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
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
