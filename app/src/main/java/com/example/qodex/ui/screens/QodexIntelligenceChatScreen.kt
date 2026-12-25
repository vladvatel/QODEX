package com.example.qodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.unit.dp
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.LocalQodexStrings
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
        descriptionRo = "Rationament și analiză avansată pentru proiecte complexe",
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
    val draftInput: String = "",
    val messages: List<IntelligenceChatMessage> = emptyList(),
    val accessState: IntelligenceAccessState = IntelligenceAccessState.LOCKED_REQUIRES_PRO,
    val lastRejectionMessageRo: String? = null,
    val lastRejectionMessageEn: String? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QodexIntelligenceChatScreen(
    state: IntelligenceChatUiState,
    appLanguage: AppLanguage,
    onBack: () -> Unit,
    onSelectModel: (IntelligenceModelOption) -> Unit,
    onDraftChange: (String) -> Unit,
    onSendMessage: () -> Unit,
    onTriggerPlannedAction: (String) -> Unit,
    onOpenProUpgrade: () -> Unit
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current
    val isRo = appLanguage == AppLanguage.RO
    val isLocked = state.accessState == IntelligenceAccessState.LOCKED_REQUIRES_PRO
    val isUnconfigured = state.accessState == IntelligenceAccessState.UNCONFIGURED_ENDPOINT
    val canInteract = state.accessState == IntelligenceAccessState.READY

    Scaffold(
        containerColor = palette.editorBackground,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("QODEX Intelligence", color = palette.editorText)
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
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("intelligence_back_button")) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.back,
                            tint = palette.editorText
                        )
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
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Model selector (exact planned identities & backing model names)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.panelBackground, RoundedCornerShape(14.dp))
                        .border(1.dp, palette.panelBorder, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isRo) "Modele planificate" else "Planned models",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.lineNumberText
                    )
                    IntelligenceModelOption.entries.forEach { model ->
                        val selected = state.selectedModel == model
                        Surface(
                            onClick = { onSelectModel(model) },
                            enabled = canInteract,
                            color = if (selected) palette.accent.copy(alpha = 0.14f) else palette.panelSurface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (selected) palette.accent else palette.panelBorder,
                                    RoundedCornerShape(10.dp)
                                )
                                .testTag("intelligence_model_${model.name}")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = model.displayIdentity,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (canInteract) palette.editorText else palette.lineNumberText
                                    )
                                    Text(
                                        text = "${model.plannedBackingModel} • ${if (isRo) model.descriptionRo else model.descriptionEn}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.lineNumberText
                                    )
                                }
                                if (isLocked) {
                                    Icon(Icons.Default.Lock, contentDescription = "Pro", tint = PremiumGold, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                // Status / Lock Banner
                if (isLocked) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PremiumGoldSurface, RoundedCornerShape(14.dp))
                            .border(1.dp, PremiumGold, RoundedCornerShape(14.dp))
                            .padding(14.dp)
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
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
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
                } else if (isUnconfigured) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.panelSurface, RoundedCornerShape(14.dp))
                            .border(1.dp, palette.warningColor, RoundedCornerShape(14.dp))
                            .padding(14.dp)
                            .testTag("intelligence_unconfigured_banner"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                "Configurări lipsă: endpoint securizat server-side și credențiale API pentru Claude Haiku 5.5 (QODEX Intelligence 1.1 Coder Pro) și GPT-6 Luna (QODEX Intelligence 1.3 Coder Flash). Nu sunt generate răspunsuri simulate."
                            else
                                "Missing configuration: secure server-side endpoint and API credentials for Claude Haiku 5.5 (QODEX Intelligence 1.1 Coder Pro) and GPT-6 Luna (QODEX Intelligence 1.3 Coder Flash). No simulated responses are generated.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.editorText
                        )
                    }
                }

                // Planned Quick Actions (strictly gated)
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

                // Distinct message bubbles
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(palette.panelBackground.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .border(1.dp, palette.panelBorder, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.messages.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = if (isLocked) PremiumGold else palette.accent,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = if (isRo)
                                        "Conversațiile AI generative vor fi disponibile exclusiv după confirmarea planului Pro și configurarea endpoint-urilor."
                                    else
                                        "Generative AI conversations are available exclusively after Pro confirmation and endpoint configuration.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.lineNumberText
                                )
                                Text(
                                    text = if (isRo)
                                        "Pentru explicații imediate offline, folosește butonul «Explică problema» din panoul Problems & Debugger (bibliotecă locală fixă cu 1.074 intrări)."
                                    else
                                        "For immediate offline explanations, use «Explain issue» inside Problems & Debugger (fixed local library with 1,074 entries).",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.accent
                                )
                            }
                        }
                    } else {
                        items(state.messages, key = { it.id }) { msg ->
                            val align = if (msg.isUser) Alignment.End else Alignment.Start
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = align
                            ) {
                                Surface(
                                    color = if (msg.isUser) palette.accent.copy(alpha = 0.22f) else palette.panelSurface,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .widthIn(max = 520.dp)
                                        .border(
                                            1.dp,
                                            if (msg.isUser) palette.accent else palette.panelBorder,
                                            RoundedCornerShape(14.dp)
                                        )
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        msg.modelTag?.let { tag ->
                                            Text(
                                                text = tag,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = PremiumGold
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                        }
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

                // Input row (strictly disabled when locked or unconfigured)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = state.draftInput,
                        onValueChange = onDraftChange,
                        enabled = canInteract,
                        placeholder = {
                            Text(
                                text = when (state.accessState) {
                                    IntelligenceAccessState.LOCKED_REQUIRES_PRO ->
                                        if (isRo) "Necesită QODEX Pro" else "Requires QODEX Pro"
                                    IntelligenceAccessState.UNCONFIGURED_ENDPOINT ->
                                        if (isRo) "Endpoint API neconfigurat" else "API endpoint not configured"
                                    IntelligenceAccessState.READY ->
                                        if (isRo) "Scrie o întrebare despre cod..." else "Ask about your code..."
                                }
                            )
                        },
                        maxLines = 3,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("intelligence_message_input")
                    )
                    Button(
                        onClick = onSendMessage,
                        enabled = canInteract && state.draftInput.isNotBlank(),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("intelligence_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = if (isRo) "Trimite" else "Send")
                    }
                }
                if (isLocked) {
                    OutlinedButton(
                        onClick = onOpenProUpgrade,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isRo) "Deblochează cu QODEX Pro (69,99 RON/lună)" else "Unlock with QODEX Pro (69,99 RON/month)")
                    }
                }
            }
        }
    }
}
