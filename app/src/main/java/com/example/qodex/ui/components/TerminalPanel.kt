package com.example.qodex.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.qodex.model.EditorFontChoice
import com.example.qodex.model.EditorTab
import com.example.qodex.model.IdeSettings
import com.example.qodex.model.LocalQodexStrings
import com.example.qodex.model.TerminalEntry
import com.example.qodex.model.TerminalEntryType
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalEditorPalette
import com.example.ui.theme.RobotoMonoFontFamily
import com.example.ui.theme.TerminalPalette

@Composable
fun RetractableTerminalPanel(
    isVisible: Boolean,
    projectName: String,
    entries: List<TerminalEntry>,
    settings: IdeSettings,
    isExecuting: Boolean = false,
    onStopExecution: () -> Unit = {},
    onToggleVisibility: () -> Unit,
    onClear: () -> Unit,
    onSubmitCommand: (String) -> Unit
) {
    val strings = LocalQodexStrings.current
    val palette = LocalEditorPalette.current
    val fontFamily = when (settings.terminalFont) {
        EditorFontChoice.JETBRAINS_MONO -> JetBrainsMonoFontFamily
        EditorFontChoice.ROBOTO_MONO -> RobotoMonoFontFamily
    }
    var commandText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val visibleEntries = remember(entries, settings.terminalShowExitCodes) {
        if (settings.terminalShowExitCodes) entries
        else entries.filter { it.type != TerminalEntryType.EXIT_CODE }
    }

    LaunchedEffect(visibleEntries.size) {
        if (visibleEntries.isNotEmpty()) {
            listState.animateScrollToItem(visibleEntries.lastIndex)
        }
    }

    AnimatedVisibility(visible = isVisible) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.terminalBackground)
                .testTag("terminal_panel")
        ) {
            HorizontalDivider(color = palette.panelBorder, thickness = 1.dp)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.terminalHeader)
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Terminal,
                    contentDescription = null,
                    tint = palette.terminalPrompt,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isExecuting) "${strings.terminalTitle} — $projectName (Running...)" else "${strings.terminalTitle} — $projectName",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.terminalCommand,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isExecuting) {
                    IconButton(
                        onClick = onStopExecution,
                        modifier = Modifier.testTag("stop_execution_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = strings.stopExecution,
                            tint = palette.terminalError,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.testTag("clear_terminal_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = strings.clearTerminal,
                        tint = palette.terminalOutput,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onToggleVisibility,
                    modifier = Modifier.testTag("hide_terminal_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = strings.hideTerminal,
                        tint = palette.terminalOutput
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(settings.terminalHeightDp.dp)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                items(visibleEntries, key = { it.id }) { entry ->
                    val textColor = when (entry.type) {
                        TerminalEntryType.COMMAND -> palette.terminalCommand
                        TerminalEntryType.OUTPUT -> palette.terminalOutput
                        TerminalEntryType.ERROR -> palette.terminalError
                        TerminalEntryType.INFO -> TerminalPalette.Info
                        TerminalEntryType.EXIT_CODE ->
                            if ((entry.exitCode ?: 0) == 0) TerminalPalette.ExitSuccess
                            else TerminalPalette.ExitNonZero
                    }
                    val display = if (entry.type == TerminalEntryType.COMMAND) {
                        "${settings.terminalPromptPrefix} ${entry.text}"
                    } else {
                        entry.text
                    }
                    Text(
                        text = display,
                        style = TextStyle(
                            fontFamily = fontFamily,
                            fontSize = settings.terminalFontSizeSp.sp,
                            lineHeight = (settings.terminalFontSizeSp * 1.35f).sp,
                            color = textColor,
                            fontWeight = if (entry.type == TerminalEntryType.COMMAND) FontWeight.SemiBold else FontWeight.Normal
                        )
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.terminalHeader)
                    .border(1.dp, palette.panelBorder, RoundedCornerShape(0.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${settings.terminalPromptPrefix} ",
                    style = TextStyle(
                        fontFamily = fontFamily,
                        fontSize = settings.terminalFontSizeSp.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.terminalPrompt
                    )
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (commandText.isEmpty()) {
                        Text(
                            text = strings.terminalCommandHint,
                            style = TextStyle(
                                fontFamily = fontFamily,
                                fontSize = settings.terminalFontSizeSp.sp,
                                color = palette.terminalOutput.copy(alpha = 0.5f)
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = commandText,
                        onValueChange = { commandText = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = fontFamily,
                            fontSize = settings.terminalFontSizeSp.sp,
                            color = palette.terminalCommand
                        ),
                        cursorBrush = SolidColor(palette.terminalPrompt),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                onSubmitCommand(commandText)
                                commandText = ""
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("terminal_command_input")
                    )
                }
                IconButton(
                    onClick = {
                        onSubmitCommand(commandText)
                        commandText = ""
                    },
                    modifier = Modifier.testTag("terminal_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = strings.sendCommand,
                        tint = palette.terminalPrompt,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun IdeStatusBar(
    activeTab: EditorTab?,
    settings: IdeSettings,
    isTerminalVisible: Boolean,
    onToggleTerminal: () -> Unit
) {
    if (!settings.showStatusBar) return

    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.statusBarBackground)
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("ide_status_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (settings.showStatusTerminalToggle) {
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onToggleTerminal)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("status_terminal_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (isTerminalVisible) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                    contentDescription = if (isTerminalVisible) strings.hideTerminal else strings.showTerminal,
                    tint = palette.statusBarText,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = strings.terminalTitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.statusBarText
                )
            }
        }

        if (settings.showStatusFilePath) {
            Text(
                text = activeTab?.relativePath ?: "—",
                style = MaterialTheme.typography.labelSmall,
                color = palette.statusBarText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }

        if (activeTab != null) {
            if (settings.showStatusLanguage) {
                Text(
                    text = activeTab.language.displayName,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.statusBarText
                )
            }
            if (settings.showStatusCursorPos) {
                Text(
                    text = strings.lineColFormat(activeTab.cursorLine, activeTab.cursorColumn),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.statusBarText
                )
            }
            if (settings.showStatusSaveState) {
                Text(
                    text = if (activeTab.isDirty) strings.unsavedLabel else if (settings.autoSaveEnabled) strings.autoSaveOn else strings.savedLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.statusBarText
                )
            }
        }
    }
}
