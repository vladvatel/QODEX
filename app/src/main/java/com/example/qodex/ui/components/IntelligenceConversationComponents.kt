package com.example.qodex.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.LocalQodexStrings
import com.example.qodex.ui.screens.IntelligenceAccessState
import com.example.qodex.ui.screens.IntelligenceModelOption
import com.example.ui.theme.LocalEditorPalette
import com.example.ui.theme.PremiumGold
import com.example.ui.theme.PremiumGoldSurface

const val INTELLIGENCE_AUTO_LABEL_RO = "Automat (folosește modelele gratuite disponibile)"
const val INTELLIGENCE_AUTO_LABEL_EN = "Auto (uses available free models)"
const val INTELLIGENCE_AVAILABLE_IN_PRO_RO = "Disponibile în planul Pro"
const val INTELLIGENCE_AVAILABLE_IN_PRO_EN = "Available in the Pro plan"
const val INTELLIGENCE_CONTINUE_IN_PRO_RO = "Continuarea conversației este disponibilă în planul Pro"
const val INTELLIGENCE_CONTINUE_IN_PRO_EN = "Continuing the conversation is available in the Pro plan"
const val OFFLINE_GUIDE_SOURCE_RO = "Sursă: biblioteca offline QODEX Guide"
const val OFFLINE_GUIDE_SOURCE_EN = "Source: QODEX Guide offline library"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QodexIntelligenceTopBar(
    appLanguage: AppLanguage,
    showProBadge: Boolean = true,
    backButtonTestTag: String = "intelligence_back_button",
    onBack: () -> Unit
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current
    val isRo = appLanguage == AppLanguage.RO

    TopAppBar(
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "QODEX Intelligence",
                    color = palette.editorText,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (showProBadge) {
                    Surface(
                        color = PremiumGold,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "PRO",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.Black,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        },
        navigationIcon = {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag(backButtonTestTag)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = if (isRo) strings.back else strings.back,
                    tint = palette.editorText
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.panelBackground)
    )
}

/**
 * Full-width assistant message bubble reused by both QODEX Intelligence and QODEX Guide.
 * Keeps content full-width across the conversation area without forcing a narrow left column.
 */
@Composable
fun IntelligenceAssistantMessageBubble(
    modifier: Modifier = Modifier,
    sourceLabel: String? = null,
    sourceTagTestTag: String? = null,
    headerTag: String? = null,
    headerTagColor: Color = PremiumGold,
    content: @Composable () -> Unit
) {
    val palette = LocalEditorPalette.current
    Surface(
        color = palette.panelSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, palette.panelBorder, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!headerTag.isNullOrBlank() || !sourceLabel.isNullOrBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (!headerTag.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = headerTagColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = headerTag,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = headerTagColor
                            )
                        }
                    }
                    if (!sourceLabel.isNullOrBlank()) {
                        Surface(
                            color = palette.panelBackground,
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, palette.panelBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .let { mod ->
                                        if (sourceTagTestTag != null) mod.testTag(sourceTagTestTag) else mod
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = null,
                                    tint = palette.lineNumberText,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = sourceLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.lineNumberText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = palette.panelBorder.copy(alpha = 0.7f))
            }
            content()
        }
    }
}

/**
 * Shared model selector dock placed directly above the message composer bar.
 *
 * Strictly honest availability:
 * - "Automat (folosește modelele gratuite disponibile)" is selectable ONLY when [hasFreeModelsRoute] is true.
 * - Offline explanation mode (when [showOfflineModeChip] is true) is displayed separately, never disguised as a generative model.
 * - Pro models display "Disponibile în planul Pro" and stay locked when [accessState] is [IntelligenceAccessState.LOCKED_REQUIRES_PRO].
 */
@Composable
fun IntelligenceModelSelectorDock(
    selectedModel: IntelligenceModelOption,
    isAutoSelected: Boolean = false,
    accessState: IntelligenceAccessState,
    appLanguage: AppLanguage,
    hasFreeModelsRoute: Boolean = false,
    showOfflineModeChip: Boolean = false,
    isExpanded: Boolean = true,
    onToggleExpanded: (() -> Unit)? = null,
    onSelectAuto: () -> Unit = {},
    onSelectModel: (IntelligenceModelOption) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalEditorPalette.current
    val isRo = appLanguage == AppLanguage.RO
    val isLocked = accessState == IntelligenceAccessState.LOCKED_REQUIRES_PRO
    val canSelectProModels = accessState == IntelligenceAccessState.READY
    val canSelectAuto = hasFreeModelsRoute

    val activeSummaryLabel = when {
        canSelectAuto && isAutoSelected -> if (isRo) INTELLIGENCE_AUTO_LABEL_RO else INTELLIGENCE_AUTO_LABEL_EN
        canSelectProModels -> selectedModel.displayIdentity
        showOfflineModeChip -> if (isRo) "Mod explicații offline • QODEX Guide" else "Offline explanation mode • QODEX Guide"
        isLocked -> if (isRo) "Modele QODEX Intelligence (Pro)" else "QODEX Intelligence models (Pro)"
        else -> if (isRo) "Endpoint API neconfigurat" else "API endpoint not configured"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.panelBackground, RoundedCornerShape(14.dp))
            .border(1.dp, palette.panelBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Header / collapse toggle (only rendered when collapsible)
        if (onToggleExpanded != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(onClick = onToggleExpanded)
                    .testTag("intelligence_model_selector_toggle")
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRo) "Selector de modele" else "Model selector",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.lineNumberText
                    )
                    Text(
                        text = activeSummaryLabel,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (showOfflineModeChip && !canSelectProModels && !canSelectAuto) palette.accent else palette.editorText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isRo) "Extinde sau restrânge modelele" else "Expand or collapse models",
                    tint = palette.lineNumberText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        AnimatedVisibility(visible = isExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Separate offline mode indicator (never presented as a generative AI model)
                if (showOfflineModeChip) {
                    Surface(
                        color = palette.accent.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, palette.accent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .testTag("intelligence_offline_mode_indicator")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isRo) "Mod activ: explicații offline QODEX Guide" else "Active mode: QODEX Guide offline explanations",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.editorText
                                )
                                Text(
                                    text = if (isRo) "Separă explicațiile locale de conversația cu modelele generative." else "Separates local explanations from generative model chat.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.lineNumberText
                                )
                            }
                        }
                    }
                }

                // Auto option: active ONLY if a real free models route exists
                val autoLabel = if (isRo) INTELLIGENCE_AUTO_LABEL_RO else INTELLIGENCE_AUTO_LABEL_EN
                val autoSelectedNow = canSelectAuto && isAutoSelected
                Surface(
                    onClick = { if (canSelectAuto) onSelectAuto() },
                    enabled = canSelectAuto,
                    color = if (autoSelectedNow) palette.accent.copy(alpha = 0.14f) else palette.panelSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .border(
                            1.dp,
                            if (autoSelectedNow) palette.accent else palette.panelBorder,
                            RoundedCornerShape(10.dp)
                        )
                        .testTag("intelligence_model_AUTO")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = autoLabel,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (canSelectAuto) palette.editorText else palette.lineNumberText
                            )
                            Text(
                                text = if (canSelectAuto) {
                                    if (isRo) "Rută gratuită activă" else "Free route active"
                                } else {
                                    if (isRo) "Indisponibil momentan — nicio rută gratuită conectată" else "Currently unavailable — no free model route connected"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.lineNumberText
                            )
                        }
                        if (autoSelectedNow) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = if (isRo) "Selectat" else "Selected",
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        } else if (!canSelectAuto) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = if (isRo) "Indisponibil" else "Unavailable",
                                tint = palette.lineNumberText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Pro models: Coder Pro & Coder Flash
                IntelligenceModelOption.entries.forEach { model ->
                    val selected = canSelectProModels && !isAutoSelected && selectedModel == model
                    Surface(
                        onClick = { onSelectModel(model) },
                        enabled = canSelectProModels,
                        color = if (selected) palette.accent.copy(alpha = 0.14f) else palette.panelSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .border(
                                1.dp,
                                if (selected) palette.accent else palette.panelBorder,
                                RoundedCornerShape(10.dp)
                            )
                            .testTag("intelligence_model_${model.name}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = model.displayIdentity,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (canSelectProModels) palette.editorText else palette.lineNumberText
                                )
                                Text(
                                    text = when {
                                        isLocked -> if (isRo) INTELLIGENCE_AVAILABLE_IN_PRO_RO else INTELLIGENCE_AVAILABLE_IN_PRO_EN
                                        canSelectProModels -> if (isRo) model.descriptionRo else model.descriptionEn
                                        else -> if (isRo) "Configurare API necesară" else "API configuration required"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isLocked) PremiumGold else palette.lineNumberText
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = if (isRo) "Selectat" else "Selected",
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else if (isLocked) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = if (isRo) "Pro" else "Pro",
                                    tint = PremiumGold,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Shared bottom composer bar for QODEX Intelligence and QODEX Guide explanation view.
 * Strictly disables typing and sending for non-Pro or unconfigured states.
 */
@Composable
fun IntelligenceComposerBar(
    draftInput: String,
    accessState: IntelligenceAccessState,
    appLanguage: AppLanguage,
    onDraftChange: (String) -> Unit,
    onSendMessage: () -> Unit,
    onOpenProUpgrade: () -> Unit,
    modifier: Modifier = Modifier,
    showProUpgradeBanner: Boolean = true,
    inputTestTag: String = "intelligence_message_input",
    sendButtonTestTag: String = "intelligence_send_button",
    upgradeButtonTestTag: String = "intelligence_upgrade_pro_button"
) {
    val palette = LocalEditorPalette.current
    val isRo = appLanguage == AppLanguage.RO
    val isLocked = accessState == IntelligenceAccessState.LOCKED_REQUIRES_PRO
    val canInteract = accessState == IntelligenceAccessState.READY

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isLocked && showProUpgradeBanner) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PremiumGoldSurface, RoundedCornerShape(12.dp))
                    .border(1.dp, PremiumGold.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = PremiumGold,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (isRo) INTELLIGENCE_CONTINUE_IN_PRO_RO else INTELLIGENCE_CONTINUE_IN_PRO_EN,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = palette.editorText,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = onOpenProUpgrade,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PremiumGold,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(upgradeButtonTestTag)
                ) {
                    Icon(
                        imageVector = Icons.Default.WorkspacePremium,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isRo) "Vezi Pro" else "View Pro",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1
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
                value = draftInput,
                onValueChange = onDraftChange,
                enabled = canInteract,
                placeholder = {
                    Text(
                        text = when (accessState) {
                            IntelligenceAccessState.LOCKED_REQUIRES_PRO ->
                                if (isRo) "Necesită QODEX Pro" else "Requires QODEX Pro"
                            IntelligenceAccessState.UNCONFIGURED_ENDPOINT ->
                                if (isRo) "Endpoint API neconfigurat" else "API endpoint not configured"
                            IntelligenceAccessState.READY ->
                                if (isRo) "Scrie o întrebare despre cod..." else "Ask about your code..."
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag(inputTestTag)
            )
            Button(
                onClick = onSendMessage,
                enabled = canInteract && draftInput.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(52.dp)
                    .testTag(sendButtonTestTag)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = if (isRo) "Trimite" else "Send"
                )
            }
        }
    }
}
