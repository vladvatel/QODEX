package com.example.qodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.qodex.engine.DiagnosticLibrary
import com.example.qodex.model.AppLanguage
import com.example.qodex.ui.components.IntelligenceAssistantMessageBubble
import com.example.qodex.ui.components.IntelligenceComposerBar
import com.example.qodex.ui.components.IntelligenceModelSelectorDock
import com.example.qodex.ui.components.QodexIntelligenceTopBar
import com.example.ui.theme.LocalEditorPalette
import com.example.ui.theme.PremiumGold
import com.example.ui.theme.PremiumGoldSurface

enum class IntelligenceModelOption(
    val id: String,
    val displayIdentity: String,
    val plannedBackingModel: String,
    val descriptionRo: String,
    val descriptionEn: String
) {
    CODER_PRO(
        id = "qodex_intelligence_1_1_coder_pro",
        displayIdentity = "QODEX Intelligence 1.1 Coder Pro",
        plannedBackingModel = "Claude Haiku 5.5",
        descriptionRo = "Raționament și analiză avansată pentru proiecte complexe",
        descriptionEn = "Reasoning and deeper analysis for complex codebases"
    ),
    CODER_FLASH(
        id = "qodex_intelligence_1_3_coder_flash",
        displayIdentity = "QODEX Intelligence 1.3 Coder Flash",
        plannedBackingModel = "GPT-6 Luna",
        descriptionRo = "Răspunsuri rapide pentru explicații și refactorizări punctuale",
        descriptionEn = "Fast responses for explanations and targeted edits"
    )
}

enum class IntelligenceAccessState {
    LOCKED_REQUIRES_PRO,
    UNCONFIGURED_ENDPOINT,
    READY
}

data class IntelligenceChatMessage(
    val id: String,
    val isUser: Boolean,
    val textRo: String,
    val textEn: String,
    val modelTag: String? = null
)

data class IntelligenceChatUiState(
    val selectedModel: IntelligenceModelOption = IntelligenceModelOption.CODER_PRO,
    val isAutoSelected: Boolean = false,
    val hasFreeModelsRoute: Boolean = false,
    val draftInput: String = "",
    val messages: List<IntelligenceChatMessage> = emptyList(),
    val accessState: IntelligenceAccessState = IntelligenceAccessState.LOCKED_REQUIRES_PRO,
    val lastRejectionMessageRo: String? = null,
    val lastRejectionMessageEn: String? = null
)

@Composable
fun QodexIntelligenceChatScreen(
    state: IntelligenceChatUiState,
    appLanguage: AppLanguage,
    onBack: () -> Unit,
    onSelectModel: (IntelligenceModelOption) -> Unit,
    onSelectAuto: () -> Unit = {},
    onDraftChange: (String) -> Unit,
    onSendMessage: () -> Unit,
    onTriggerPlannedAction: (String) -> Unit,
    onOpenProUpgrade: () -> Unit
) {
    val palette = LocalEditorPalette.current
    val isRo = appLanguage == AppLanguage.RO
    val isLocked = state.accessState == IntelligenceAccessState.LOCKED_REQUIRES_PRO
    val isUnconfigured = state.accessState == IntelligenceAccessState.UNCONFIGURED_ENDPOINT
    val canInteract = state.accessState == IntelligenceAccessState.READY

    Scaffold(
        containerColor = palette.editorBackground,
        topBar = {
            QodexIntelligenceTopBar(
                appLanguage = appLanguage,
                showProBadge = true,
                backButtonTestTag = "intelligence_back_button",
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Scrollable upper area (status banner, quick actions, and full-width conversation thread)
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Status / Lock Banner
                if (isLocked) {
                    item(key = "pro_lock_banner") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PremiumGoldSurface, RoundedCornerShape(14.dp))
                                .border(1.dp, PremiumGold, RoundedCornerShape(14.dp))
                                .padding(12.dp)
                                .testTag("intelligence_pro_lock_banner"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = PremiumGold)
                                Text(
                                    text = if (isRo) "Necesar planul QODEX Pro" else "QODEX Pro plan required",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = palette.editorText
                                )
                            }
                            Text(
                                text = if (isRo)
                                    "Interacțiunea conversațională, trimiterea de mesaje și acțiunile rapide sunt dezactivate până la confirmarea abonamentului QODEX Pro prin Google Play Billing."
                                else
                                    "Conversational input, message sending, and quick actions remain disabled until QODEX Pro is confirmed via Google Play Billing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.editorText
                            )
                            Button(
                                onClick = onOpenProUpgrade,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PremiumGold,
                                    contentColor = Color.Black
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("intelligence_upgrade_pro_button")
                            ) {
                                Icon(Icons.Default.WorkspacePremium, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isRo) "Vezi planul Pro" else "View Pro plan")
                            }
                        }
                    }
                } else if (isUnconfigured) {
                    item(key = "unconfigured_banner") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.panelSurface, RoundedCornerShape(14.dp))
                                .border(1.dp, palette.warningColor, RoundedCornerShape(14.dp))
                                .padding(12.dp)
                                .testTag("intelligence_unconfigured_banner"),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isRo)
                                    "Serviciu indisponibil — configurare API lipsă"
                                else
                                    "Service unavailable — missing API configuration",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.warningColor
                            )
                            Text(
                                text = if (isRo)
                                    "Configurări lipsă: endpoint securizat server-side și credențiale API pentru QODEX Intelligence 1.1 Coder Pro și QODEX Intelligence 1.3 Coder Flash. Nu sunt generate răspunsuri simulate."
                                else
                                    "Missing configuration: secure server-side endpoint and API credentials for QODEX Intelligence 1.1 Coder Pro and QODEX Intelligence 1.3 Coder Flash. No simulated responses are generated.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.editorText
                            )
                        }
                    }
                }

                // Quick Actions (strictly gated)
                item(key = "quick_actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val actions = if (isRo) {
                            listOf("Explain" to "Explică fișierul", "Refactor" to "Refactorizează", "Debug" to "Analizează erori")
                        } else {
                            listOf("Explain" to "Explain file", "Refactor" to "Refactor", "Debug" to "Debug issues")
                        }
                        actions.forEach { (actionId, label) ->
                            FilterChip(
                                selected = false,
                                onClick = { onTriggerPlannedAction(actionId) },
                                enabled = canInteract,
                                label = { Text(label, maxLines = 1) },
                                leadingIcon = { Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("intelligence_action_$actionId")
                            )
                        }
                    }
                }

                // Full-width conversation messages
                if (state.messages.isEmpty()) {
                    item {
                        IntelligenceAssistantMessageBubble(
                            headerTag = "QODEX Intelligence",
                            headerTagColor = if (isLocked) PremiumGold else palette.accent
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (isRo)
                                        "Conversațiile AI generative devin disponibile după confirmarea planului Pro și configurarea endpoint-urilor."
                                    else
                                        "Generative AI conversations become available after Pro confirmation and endpoint configuration.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.editorText
                                )
                                val count = DiagnosticLibrary.totalLoadedCount()
                                val countSuffix = if (count > 0) {
                                    if (isRo) " ($count intrări)" else " ($count entries)"
                                } else {
                                    ""
                                }
                                Text(
                                    text = if (isRo)
                                        "Pentru explicații imediate offline, folosește butonul «Explică problema» din Problems & Debugger$countSuffix."
                                    else
                                        "For immediate offline explanations, use «Explain issue» inside Problems & Debugger$countSuffix.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.accent
                                )
                            }
                        }
                    }
                } else {
                    items(state.messages, key = { it.id }) { msg ->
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
            }

            // Inline rejection notice if ViewModel blocked an action
            val rejection = if (isRo) state.lastRejectionMessageRo else state.lastRejectionMessageEn
            if (!rejection.isNullOrBlank()) {
                Text(
                    text = rejection,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.warningColor
                )
            }

            // Model selector dock placed directly above the composer bar
            IntelligenceModelSelectorDock(
                selectedModel = state.selectedModel,
                isAutoSelected = state.isAutoSelected,
                accessState = state.accessState,
                appLanguage = appLanguage,
                hasFreeModelsRoute = state.hasFreeModelsRoute,
                showOfflineModeChip = false,
                isExpanded = true,
                onSelectAuto = onSelectAuto,
                onSelectModel = onSelectModel
            )

            // Bottom composer bar (strictly disabled when locked or unconfigured)
            IntelligenceComposerBar(
                draftInput = state.draftInput,
                accessState = state.accessState,
                appLanguage = appLanguage,
                onDraftChange = onDraftChange,
                onSendMessage = onSendMessage,
                onOpenProUpgrade = onOpenProUpgrade,
                showProUpgradeBanner = false,
                inputTestTag = "intelligence_message_input",
                sendButtonTestTag = "intelligence_send_button",
                upgradeButtonTestTag = "intelligence_composer_upgrade_pro_button"
            )
        }
    }
}
