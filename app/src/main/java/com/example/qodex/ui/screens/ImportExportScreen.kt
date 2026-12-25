package com.example.qodex.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.unit.dp
import com.example.qodex.model.EditorTab
import com.example.qodex.model.LocalQodexStrings
import com.example.qodex.model.ProjectInfo
import com.example.qodex.monetization.NativeAdvancedAdCard
import com.example.ui.theme.LocalEditorPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportExportScreen(
    activeProject: ProjectInfo?,
    activeTab: EditorTab?,
    isPremium: Boolean = false,
    canRequestAds: Boolean = false,
    onBack: () -> Unit,
    onExportZip: (Uri) -> Unit,
    onExportSingleFile: (Uri) -> Unit,
    onImportZip: (Uri, String) -> Unit
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current

    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var importProjectName by remember { mutableStateOf("ImportedProject") }
    var pendingExportZipUri by remember { mutableStateOf<Uri?>(null) }

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            pendingExportZipUri = uri
        }
    }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            onExportSingleFile(uri)
        }
    }

    val importZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            importProjectName = "Imported_${System.currentTimeMillis() % 1000}"
            pendingImportUri = uri
        }
    }

    Scaffold(
        containerColor = palette.editorBackground,
        topBar = {
            TopAppBar(
                title = { Text(strings.importExportTitle, color = palette.editorText) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("import_export_back_button")) {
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
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = strings.importExportSummary,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.lineNumberText
                )

                // Export ZIP
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.panelBackground, RoundedCornerShape(16.dp))
                        .border(1.dp, palette.panelBorder, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Archive, contentDescription = null, tint = palette.accent)
                        Text(strings.exportZipAction, style = MaterialTheme.typography.titleMedium, color = palette.editorText)
                    }
                    Text(
                        text = activeProject?.name ?: "—",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.lineNumberText
                    )
                    Button(
                        onClick = {
                            val defaultName = "${activeProject?.name ?: "qodex_project"}.zip"
                            exportZipLauncher.launch(defaultName)
                        },
                        enabled = activeProject != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_zip_button")
                    ) {
                        Text(strings.exportZipAction)
                    }
                }

                // Import ZIP
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.panelBackground, RoundedCornerShape(16.dp))
                        .border(1.dp, palette.panelBorder, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.FileOpen, contentDescription = null, tint = palette.functionColor)
                        Text(strings.importZipAction, style = MaterialTheme.typography.titleMedium, color = palette.editorText)
                    }
                    OutlinedButton(
                        onClick = { importZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*")) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_zip_button")
                    ) {
                        Text(strings.importZipAction)
                    }
                }

                // Export Active File
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.panelBackground, RoundedCornerShape(16.dp))
                        .border(1.dp, palette.panelBorder, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Description, contentDescription = null, tint = palette.stringColor)
                        Text(strings.exportSingleFileAction, style = MaterialTheme.typography.titleMedium, color = palette.editorText)
                    }
                    Text(
                        text = activeTab?.relativePath ?: "—",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.lineNumberText
                    )
                    OutlinedButton(
                        onClick = {
                            exportFileLauncher.launch(activeTab?.fileName ?: "code.txt")
                        },
                        enabled = activeTab != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_single_file_button")
                    ) {
                        Text(strings.exportSingleFileAction)
                    }
                }

                if (!isPremium && canRequestAds) {
                    NativeAdvancedAdCard(
                        isPremium = isPremium,
                        canRequestAds = canRequestAds
                    )
                }
            }
        }
    }

    // Confirm ZIP Export
    pendingExportZipUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingExportZipUri = null },
            title = { Text(strings.exportZipAction) },
            text = { Text("${activeProject?.name ?: "Project"} -> ZIP") },
            confirmButton = {
                Button(onClick = {
                    onExportZip(uri)
                    pendingExportZipUri = null
                }) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { pendingExportZipUri = null }) { Text(strings.cancel) }
            }
        )
    }

    // Confirm ZIP Import with Project Name
    pendingImportUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImportUri = null },
            title = { Text(strings.importZipAction) },
            text = {
                OutlinedTextField(
                    value = importProjectName,
                    onValueChange = { importProjectName = it },
                    singleLine = true,
                    label = { Text(strings.newProject) }
                )
            },
            confirmButton = {
                Button(onClick = {
                    onImportZip(uri, importProjectName)
                    pendingImportUri = null
                }) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportUri = null }) { Text(strings.cancel) }
            }
        )
    }
}
