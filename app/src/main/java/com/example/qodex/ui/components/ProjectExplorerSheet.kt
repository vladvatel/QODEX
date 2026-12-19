package com.example.qodex.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.qodex.model.FileNode
import com.example.qodex.model.LocalQodexStrings
import com.example.qodex.model.ProjectInfo
import com.example.ui.theme.LocalEditorPalette

@Composable
fun ProjectExplorerDrawerContent(
    projects: List<ProjectInfo>,
    activeProject: ProjectInfo?,
    fileTree: List<FileNode>,
    activeFilePath: String?,
    onSelectProject: (ProjectInfo) -> Unit,
    onCreateProject: (String) -> Unit,
    onOpenFile: (FileNode) -> Unit,
    onCreateEntry: (parentDirPath: String, name: String, isDirectory: Boolean) -> Unit,
    onRenameEntry: (FileNode, String) -> Unit,
    onDeleteEntry: (FileNode) -> Unit,
    onOpenImportExport: () -> Unit,
    onCloseDrawer: () -> Unit
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current

    val expandedDirs = remember { mutableStateMapOf<String, Boolean>() }
    var showProjectPicker by remember { mutableStateOf(false) }
    var createDialogMode by remember { mutableStateOf<CreateEntryMode?>(null) }
    var renameTarget by remember { mutableStateOf<FileNode?>(null) }
    var deleteTarget by remember { mutableStateOf<FileNode?>(null) }

    ModalDrawerSheet(
        drawerContainerColor = palette.panelBackground,
        drawerContentColor = palette.editorText,
        modifier = Modifier
            .widthIn(max = 330.dp)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .padding(12.dp)
        ) {
            Text(
                text = strings.projectExplorer,
                style = MaterialTheme.typography.titleLarge,
                color = palette.editorText
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Active Project Selector + New Project
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { showProjectPicker = true },
                    color = palette.panelSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, palette.panelBorder, RoundedCornerShape(10.dp))
                        .testTag("select_project_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.openProject,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.lineNumberText
                            )
                            Text(
                                text = activeProject?.name ?: "—",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.editorText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.Default.ExpandMore, contentDescription = null, tint = palette.accent)
                    }
                }

                IconButton(
                    onClick = { createDialogMode = CreateEntryMode.Project },
                    modifier = Modifier
                        .background(palette.accent.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                        .testTag("new_project_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = strings.newProject, tint = palette.accent)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Quick actions: New File, New Folder, Import/Export
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val rootPath = activeProject?.rootPath
                OutlinedButton(
                    onClick = {
                        if (rootPath != null) {
                            createDialogMode = CreateEntryMode.File(rootPath)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("new_file_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.newFile, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    onClick = {
                        if (rootPath != null) {
                            createDialogMode = CreateEntryMode.Folder(rootPath)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("new_folder_button")
                ) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.newFolder, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = palette.panelBorder)
            Spacer(modifier = Modifier.height(6.dp))

            // File Tree
            val flattened = remember(fileTree, expandedDirs.toMap()) {
                flattenTree(fileTree, expandedDirs, 0)
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(flattened, key = { it.node.absolutePath }) { entry ->
                    val node = entry.node
                    val isExpanded = expandedDirs[node.absolutePath] ?: true
                    val isSelected = node.absolutePath == activeFilePath
                    var nodeMenuOpen by remember { mutableStateOf(false) }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isSelected) palette.accent.copy(alpha = 0.18f) else androidx.compose.ui.graphics.Color.Transparent,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                if (node.isDirectory) {
                                    expandedDirs[node.absolutePath] = !isExpanded
                                } else {
                                    onOpenFile(node)
                                    onCloseDrawer()
                                }
                            }
                            .padding(start = (8 + entry.depth * 14).dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (node.isDirectory) {
                            Icon(
                                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = palette.lineNumberText,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = null,
                                tint = palette.warningColor,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Spacer(modifier = Modifier.width(22.dp))
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                tint = if (isSelected) palette.accent else palette.functionColor,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = node.name,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isSelected || node.isDirectory) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (isSelected) palette.accent else palette.editorText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        IconButton(onClick = { nodeMenuOpen = true }) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = strings.mainMenu,
                                tint = palette.lineNumberText,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = nodeMenuOpen,
                            onDismissRequest = { nodeMenuOpen = false }
                        ) {
                            if (node.isDirectory) {
                                DropdownMenuItem(
                                    text = { Text(strings.newFile) },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null) },
                                    onClick = {
                                        nodeMenuOpen = false
                                        createDialogMode = CreateEntryMode.File(node.absolutePath)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.newFolder) },
                                    leadingIcon = { Icon(Icons.Default.CreateNewFolder, contentDescription = null) },
                                    onClick = {
                                        nodeMenuOpen = false
                                        createDialogMode = CreateEntryMode.Folder(node.absolutePath)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(strings.rename) },
                                leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, contentDescription = null) },
                                onClick = {
                                    nodeMenuOpen = false
                                    renameTarget = node
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(strings.delete) },
                                leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = palette.errorColor) },
                                onClick = {
                                    nodeMenuOpen = false
                                    deleteTarget = node
                                }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.panelBorder)
            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    onCloseDrawer()
                    onOpenImportExport()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.panelSurface,
                    contentColor = palette.editorText
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.panelBorder, RoundedCornerShape(10.dp))
                    .testTag("explorer_import_export_button")
            ) {
                Icon(Icons.Default.ImportExport, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.importExport)
            }
        }
    }

    // Project Picker Dialog
    if (showProjectPicker) {
        AlertDialog(
            onDismissRequest = { showProjectPicker = false },
            title = { Text(strings.openProject) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    projects.forEach { proj ->
                        val isCurrent = proj.id == activeProject?.id
                        Surface(
                            onClick = {
                                showProjectPicker = false
                                onSelectProject(proj)
                            },
                            color = if (isCurrent) palette.accent.copy(alpha = 0.16f) else palette.panelSurface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, if (isCurrent) palette.accent else palette.panelBorder, RoundedCornerShape(10.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Folder, contentDescription = null, tint = palette.accent)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(proj.name, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showProjectPicker = false }) { Text(strings.close) }
            }
        )
    }

    // Create File / Folder / Project Dialog
    createDialogMode?.let { mode ->
        var inputName by remember(mode) { mutableStateOf("") }
        val title = when (mode) {
            is CreateEntryMode.Project -> strings.newProject
            is CreateEntryMode.Folder -> strings.newFolder
            is CreateEntryMode.File -> strings.newFile
        }
        AlertDialog(
            onDismissRequest = { createDialogMode = null },
            title = { Text(title) },
            text = {
                OutlinedTextField(
                    value = inputName,
                    onValueChange = { inputName = it },
                    singleLine = true,
                    label = { Text(strings.namePlaceholder) }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (inputName.isNotBlank()) {
                            when (mode) {
                                is CreateEntryMode.Project -> onCreateProject(inputName)
                                is CreateEntryMode.Folder -> onCreateEntry(mode.parentPath, inputName, true)
                                is CreateEntryMode.File -> onCreateEntry(mode.parentPath, inputName, false)
                            }
                            createDialogMode = null
                        }
                    }
                ) { Text(strings.create) }
            },
            dismissButton = {
                TextButton(onClick = { createDialogMode = null }) { Text(strings.cancel) }
            }
        )
    }

    // Rename Dialog
    renameTarget?.let { target ->
        var newName by remember(target) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(strings.rename) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newName.isNotBlank()) {
                            onRenameEntry(target, newName)
                            renameTarget = null
                        }
                    }
                ) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text(strings.cancel) }
            }
        )
    }

    // Delete Confirmation Dialog
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(strings.confirmDeleteTitle) },
            text = { Text(strings.confirmDeleteMessage(target.name)) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEntry(target)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.errorColor)
                ) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(strings.cancel) }
            }
        )
    }
}

private sealed class CreateEntryMode {
    data object Project : CreateEntryMode()
    data class File(val parentPath: String) : CreateEntryMode()
    data class Folder(val parentPath: String) : CreateEntryMode()
}

private data class FlattenedTreeRow(val node: FileNode, val depth: Int)

private fun flattenTree(
    nodes: List<FileNode>,
    expandedDirs: Map<String, Boolean>,
    depth: Int
): List<FlattenedTreeRow> {
    val result = mutableListOf<FlattenedTreeRow>()
    nodes.forEach { node ->
        result.add(FlattenedTreeRow(node, depth))
        if (node.isDirectory && (expandedDirs[node.absolutePath] ?: true)) {
            result.addAll(flattenTree(node.children, expandedDirs, depth + 1))
        }
    }
    return result
}
