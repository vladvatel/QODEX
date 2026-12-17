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
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.LanguageRuntimeSpec
import com.example.qodex.model.LocalQodexStrings
import com.example.qodex.model.RuntimeInstallStatus
import com.example.ui.theme.LocalEditorPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguagesScreen(
    languages: List<LanguageRuntimeSpec>,
    appLanguage: AppLanguage,
    onBack: () -> Unit
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current
    var selectedSpec by remember { mutableStateOf<LanguageRuntimeSpec?>(null) }

    Scaffold(
        containerColor = palette.editorBackground,
        topBar = {
            TopAppBar(
                title = { Text(strings.languages, color = palette.editorText) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("languages_back_button")) {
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
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        color = palette.accent.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, palette.accent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    ) {
                        Text(
                            text = strings.runtimeIntegrationNotice,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.editorText,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                items(languages, key = { it.id }) { spec ->
                    val desc = if (appLanguage == AppLanguage.RO) spec.shortDescriptionRo else spec.shortDescriptionEn
                    val statusLabel = when (spec.status) {
                        RuntimeInstallStatus.INTEGRATION_READY ->
                            if (spec.id == "javascript") strings.statusWebViewReady else strings.statusNotInstalled
                        RuntimeInstallStatus.NOT_INSTALLED -> strings.statusNotInstalled
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.panelBackground, RoundedCornerShape(16.dp))
                            .border(1.dp, palette.panelBorder, RoundedCornerShape(16.dp))
                            .padding(16.dp)
                            .testTag("language_card_${spec.id}"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Code, contentDescription = null, tint = palette.accent, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = spec.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.editorText,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                color = palette.panelSurface,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = spec.runtimeVersion ?: "—",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.functionColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.lineNumberText
                        )

                        Text(
                            text = "${strings.installStatusLabel}: $statusLabel",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (spec.id == "javascript") palette.stringColor else palette.warningColor
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            OutlinedButton(onClick = { selectedSpec = spec }) {
                                Icon(Icons.Default.Extension, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.manageRuntime)
                            }
                        }
                    }
                }
            }
        }
    }

    selectedSpec?.let { spec ->
        AlertDialog(
            onDismissRequest = { selectedSpec = null },
            title = { Text("${spec.name} — Runtime") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (appLanguage == AppLanguage.RO) spec.shortDescriptionRo else spec.shortDescriptionEn,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "${strings.runtimeVersionLabel}: ${spec.runtimeVersion ?: "N/A"}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = "Engine Bridge: ${spec.plannedEngineName}",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.runtimeIntegrationNotice,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedSpec = null }) {
                    Text(strings.close)
                }
            }
        )
    }
}
