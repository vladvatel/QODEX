package com.example.qodex.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.qodex.engine.CompletionSuggestion
import com.example.qodex.engine.SyntaxHighlightingTransformation
import com.example.qodex.model.CustomQuickItem
import com.example.qodex.model.EditorFontChoice
import com.example.qodex.model.EditorTab
import com.example.qodex.model.IdeSettings
import com.example.qodex.model.LocalQodexStrings
import com.example.qodex.viewmodel.ScrollToLineRequest
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalEditorPalette
import com.example.ui.theme.RobotoMonoFontFamily
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun CodeEditorArea(
    activeTab: EditorTab?,
    settings: IdeSettings,
    completions: List<CompletionSuggestion>,
    showFindReplace: Boolean,
    findQuery: String,
    replaceQuery: String,
    onContentChanged: (String, Int) -> Unit,
    onToggleBreakpoint: (Int) -> Unit,
    onInsertCompletion: (CompletionSuggestion) -> Unit,
    onInsertQuickKey: (String) -> Unit,
    onFindQueryChange: (String) -> Unit,
    onReplaceQueryChange: (String) -> Unit,
    onReplaceNext: () -> Unit,
    onReplaceAll: () -> Unit,
    onCloseFindReplace: () -> Unit,
    onOpenExplorer: () -> Unit,
    modifier: Modifier = Modifier,
    scrollToLineRequest: ScrollToLineRequest? = null,
    onScrollRequestHandled: (Long) -> Unit = {}
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current

    if (activeTab == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(palette.editorBackground)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Code,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = strings.noFileOpenTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.editorText
                )
                Text(
                    text = strings.noFileOpenSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.lineNumberText
                )
                Button(onClick = onOpenExplorer) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.openExplorer)
                }
            }
        }
        return
    }

    val fontFamily = when (settings.editorFont) {
        EditorFontChoice.JETBRAINS_MONO -> JetBrainsMonoFontFamily
        EditorFontChoice.ROBOTO_MONO -> RobotoMonoFontFamily
    }
    val density = LocalDensity.current
    val lineHeightSp = (settings.editorFontSizeSp * settings.lineHeightMultiplier).sp
    val gutterLineHeightDp = with(density) { lineHeightSp.toDp() }
    val lineHeightPx = with(density) { lineHeightSp.toPx() }
    val topPaddingPx = with(density) { 10.dp.toPx() }

    var textFieldValue by remember(activeTab.filePath) {
        mutableStateOf(
            TextFieldValue(
                text = activeTab.content,
                selection = TextRange(activeTab.selectionOffset.coerceIn(0, activeTab.content.length))
            )
        )
    }

    LaunchedEffect(activeTab.content, activeTab.filePath) {
        if (textFieldValue.text != activeTab.content) {
            textFieldValue = TextFieldValue(
                text = activeTab.content,
                selection = TextRange(activeTab.selectionOffset.coerceIn(0, activeTab.content.length))
            )
        }
    }

    val lines = remember(activeTab.content) { activeTab.content.split("\n") }
    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()
    var viewportHeightPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(scrollToLineRequest?.nonce, activeTab.filePath) {
        val req = scrollToLineRequest ?: return@LaunchedEffect
        if (req.filePath == activeTab.filePath) {
            val safeOffset = activeTab.selectionOffset.coerceIn(0, activeTab.content.length)
            textFieldValue = TextFieldValue(
                text = activeTab.content,
                selection = TextRange(safeOffset)
            )
            val targetY = calculateScrollYForLine(req.line, lineHeightPx, topPaddingPx)
            verticalScroll.animateScrollTo(targetY.coerceIn(0, verticalScroll.maxValue.coerceAtLeast(targetY)))
            onScrollRequestHandled(req.nonce)
        }
    }

    LaunchedEffect(activeTab.cursorLine, viewportHeightPx, lineHeightPx) {
        if (viewportHeightPx <= 0 || lineHeightPx <= 0f) return@LaunchedEffect
        val cursorTop = calculateScrollYForLine(activeTab.cursorLine, lineHeightPx, topPaddingPx)
        val cursorBottom = (cursorTop + lineHeightPx).roundToInt()
        val currentScroll = verticalScroll.value
        val visibleBottom = currentScroll + viewportHeightPx
        val marginPx = (lineHeightPx * 1.5f).roundToInt()
        if (cursorTop < currentScroll + marginPx) {
            verticalScroll.animateScrollTo((cursorTop - marginPx).coerceAtLeast(0))
        } else if (cursorBottom > visibleBottom - marginPx) {
            verticalScroll.animateScrollTo((cursorBottom - viewportHeightPx + marginPx).coerceAtLeast(0))
        }
    }

    val syntaxTransformation = remember(activeTab.language, palette) {
        SyntaxHighlightingTransformation(activeTab.language, palette)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .background(palette.editorBackground)
    ) {
        AnimatedVisibility(visible = showFindReplace) {
            FindReplacePanel(
                findQuery = findQuery,
                replaceQuery = replaceQuery,
                onFindChange = onFindQueryChange,
                onReplaceChange = onReplaceQueryChange,
                onReplaceNext = onReplaceNext,
                onReplaceAll = onReplaceAll,
                onClose = onCloseFindReplace
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val showMinimapNow = settings.showMinimap && maxWidth >= 300.dp

            Row(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .onSizeChanged { viewportHeightPx = it.height }
                        .verticalScroll(verticalScroll)
                ) {
                    if (settings.showLineNumbers) {
                        Column(
                            modifier = Modifier
                                .background(palette.gutterBackground)
                                .padding(horizontal = 6.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            lines.forEachIndexed { idx, _ ->
                                val lineNum = idx + 1
                                val hasBreakpoint = settings.showBreakpointDots && (lineNum in activeTab.breakpoints)
                                val isCurrentLine = lineNum == activeTab.cursorLine
                                Row(
                                    modifier = Modifier
                                        .height(gutterLineHeightDp)
                                        .clickable(enabled = settings.showBreakpointDots) {
                                            if (settings.showBreakpointDots) onToggleBreakpoint(lineNum)
                                        }
                                        .padding(horizontal = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (settings.showBreakpointDots) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(if (hasBreakpoint) palette.errorColor else Color.Transparent)
                                        )
                                    }
                                    Text(
                                        text = lineNum.toString(),
                                        style = TextStyle(
                                            fontFamily = fontFamily,
                                            fontSize = (settings.editorFontSizeSp * 0.85f).sp,
                                            lineHeight = lineHeightSp,
                                            color = if (isCurrentLine) palette.accent else palette.lineNumberText,
                                            fontWeight = if (isCurrentLine) FontWeight.Bold else FontWeight.Normal
                                        )
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(palette.panelBorder)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(horizontalScroll)
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        BasicTextField(
                            value = textFieldValue,
                            onValueChange = { next ->
                                textFieldValue = next
                                onContentChanged(next.text, next.selection.start)
                            },
                            textStyle = TextStyle(
                                fontFamily = fontFamily,
                                fontSize = settings.editorFontSizeSp.sp,
                                lineHeight = lineHeightSp,
                                color = palette.editorText
                            ),
                            cursorBrush = SolidColor(palette.accent),
                            visualTransformation = syntaxTransformation,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("code_editor_field")
                        )
                    }
                }

                if (showMinimapNow) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(palette.panelBorder)
                    )
                    CodeMinimap(
                        lines = lines,
                        currentLine = activeTab.cursorLine,
                        modifier = Modifier
                            .width(settings.minimapWidthDp.dp)
                            .fillMaxHeight()
                            .background(palette.minimapBackground)
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                            .testTag("code_minimap")
                    )
                }
            }
        }

        QuickKeysAndCompletionBar(
            completions = if (settings.codeCompletionEnabled) completions else emptyList(),
            quickKeys = if (settings.showQuickKeysBar) settings.customQuickKeys else emptyList(),
            tabSpaces = " ".repeat(settings.tabSize),
            onInsertCompletion = onInsertCompletion,
            onInsertQuickKey = onInsertQuickKey
        )
    }
}

@Composable
private fun CodeMinimap(
    lines: List<String>,
    currentLine: Int,
    modifier: Modifier = Modifier
) {
    val palette = LocalEditorPalette.current
    Canvas(modifier = modifier) {
        val total = max(lines.size, 1)
        val rowPitch = (size.height / max(total, 30)).coerceIn(2f, 5f)
        val barHeight = max(1.5f, rowPitch * 0.65f)

        lines.forEachIndexed { index, line ->
            val y = index * rowPitch
            if (y > size.height) return@forEachIndexed
            if (index + 1 == currentLine) {
                drawRect(
                    color = palette.accent.copy(alpha = 0.28f),
                    topLeft = Offset(0f, y - 1f),
                    size = Size(size.width, rowPitch + 2f)
                )
            }
            val trimmed = line.trimStart()
            if (trimmed.isNotEmpty()) {
                val indentRatio = ((line.length - trimmed.length) / 36f).coerceIn(0f, 0.4f)
                val lenRatio = (trimmed.length / 72f).coerceIn(0.1f, 0.9f)
                val barColor = when {
                    trimmed.startsWith("#") || trimmed.startsWith("//") -> palette.commentColor.copy(alpha = 0.7f)
                    trimmed.startsWith("def ") || trimmed.startsWith("fun ") || trimmed.startsWith("function ") -> palette.keywordColor.copy(alpha = 0.85f)
                    else -> palette.editorText.copy(alpha = 0.42f)
                }
                drawRect(
                    color = barColor,
                    topLeft = Offset(size.width * indentRatio, y),
                    size = Size((size.width * lenRatio).coerceAtMost(size.width * (1f - indentRatio)), barHeight)
                )
            }
        }
    }
}

@Composable
private fun FindReplacePanel(
    findQuery: String,
    replaceQuery: String,
    onFindChange: (String) -> Unit,
    onReplaceChange: (String) -> Unit,
    onReplaceNext: () -> Unit,
    onReplaceAll: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.panelSurface)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = findQuery,
                onValueChange = onFindChange,
                singleLine = true,
                label = { Text(strings.findInFile) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("find_input")
            )
            OutlinedTextField(
                value = replaceQuery,
                onValueChange = onReplaceChange,
                singleLine = true,
                label = { Text(strings.replace) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("replace_input")
            )
            IconButton(onClick = onClose, modifier = Modifier.testTag("close_find_replace_button")) {
                Icon(Icons.Default.Close, contentDescription = strings.close, tint = palette.editorText)
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onReplaceNext, modifier = Modifier.testTag("replace_next_button")) {
                Text(strings.replace)
            }
            TextButton(onClick = onReplaceAll, modifier = Modifier.testTag("replace_all_button")) {
                Text(strings.replaceAll)
            }
        }
        HorizontalDivider(color = palette.panelBorder)
    }
}

@Composable
private fun QuickKeysAndCompletionBar(
    completions: List<CompletionSuggestion>,
    quickKeys: List<CustomQuickItem>,
    tabSpaces: String,
    onInsertCompletion: (CompletionSuggestion) -> Unit,
    onInsertQuickKey: (String) -> Unit
) {
    if (completions.isEmpty() && quickKeys.isEmpty()) return

    val palette = LocalEditorPalette.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.panelBackground)
    ) {
        HorizontalDivider(color = palette.panelBorder, thickness = 1.dp)
        if (completions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                completions.forEach { item ->
                    Surface(
                        onClick = { onInsertCompletion(item) },
                        color = palette.panelSurface,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = item.kind,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent
                            )
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.editorText
                            )
                        }
                    }
                }
            }
        }

        if (quickKeys.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                quickKeys.forEach { item ->
                    val insert = if (item.label.equals("TAB", ignoreCase = true) && item.insertText.isBlank()) {
                        tabSpaces
                    } else {
                        item.insertText
                    }
                    Surface(
                        onClick = { onInsertQuickKey(insert) },
                        color = palette.panelSurface,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(1.dp, palette.panelBorder, RoundedCornerShape(6.dp))
                    ) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.editorText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

internal fun calculateScrollYForLine(
    targetLine: Int,
    lineHeightPx: Float,
    topPaddingPx: Float
): Int {
    if (targetLine <= 1 || lineHeightPx <= 0f) return 0
    return (topPaddingPx + (targetLine - 1) * lineHeightPx).roundToInt().coerceAtLeast(0)
}
