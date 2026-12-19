package com.example.qodex.ui.modals

import android.annotation.SuppressLint
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TabletAndroid
import androidx.compose.material.icons.filled.Web
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.qodex.model.LocalQodexStrings
import com.example.qodex.viewmodel.WebPreviewPayload
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalEditorPalette
import com.example.ui.theme.TerminalPalette

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebPreviewModal(
    payload: WebPreviewPayload,
    consoleLogs: List<String>,
    onConsoleLog: (String) -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current
    var mobileFrame by remember { mutableStateOf(false) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.panelBackground,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f)
                .border(1.dp, palette.panelBorder, RoundedCornerShape(18.dp))
                .testTag("web_preview_modal")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.panelSurface)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Web, contentDescription = null, tint = palette.accent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.webPreviewTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.editorText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${payload.title} • ${strings.webPreviewSubtitle}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.lineNumberText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { mobileFrame = !mobileFrame }) {
                        Icon(
                            imageVector = if (mobileFrame) Icons.Default.TabletAndroid else Icons.Default.PhoneAndroid,
                            contentDescription = if (mobileFrame) strings.fullViewport else strings.mobileViewport,
                            tint = palette.editorText
                        )
                    }
                    IconButton(
                        onClick = {
                            reloadNonce++
                            onRefresh()
                        },
                        modifier = Modifier.testTag("refresh_web_preview_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = strings.refreshPreview, tint = palette.accent)
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_web_preview_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = strings.close, tint = palette.editorText)
                    }
                }

                // Architectural 2D note banner
                Surface(
                    color = palette.accent.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.graphics2DArchitectureNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                HorizontalDivider(color = palette.panelBorder)

                // Isolated WebView Container
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(palette.editorBackground),
                    contentAlignment = Alignment.Center
                ) {
                    val frameModifier = if (mobileFrame) {
                        Modifier
                            .widthIn(max = 360.dp)
                            .fillMaxHeight()
                            .padding(10.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(2.dp, palette.panelBorder, RoundedCornerShape(14.dp))
                    } else {
                        Modifier.fillMaxSize()
                    }

                    AndroidView(
                        modifier = frameModifier,
                        factory = { ctx ->
                            WebView(ctx).apply {
                                configurePreviewWebSettings(settings)
                                webViewClient = WebViewClient()
                                webChromeClient = object : WebChromeClient() {
                                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                        consoleMessage?.let {
                                            onConsoleLog("[${it.messageLevel()}] ${it.message()}")
                                        }
                                        return true
                                    }
                                }
                            }
                        },
                        update = { webView ->
                            val key = Triple(reloadNonce, payload.baseUrl, payload.htmlContent)
                            loadPreviewContentIfChanged(
                                webView = webView,
                                loadKey = key,
                                baseUrl = payload.baseUrl,
                                htmlContent = payload.htmlContent
                            )
                        },
                        onRelease = { webView ->
                            webView.stopLoading()
                            webView.destroy()
                        }
                    )
                }

                // Separate JS Console tray inside Preview modal
                HorizontalDivider(color = TerminalPalette.Border)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TerminalPalette.Background)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = strings.consoleOutput,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = TerminalPalette.Prompt
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (consoleLogs.isEmpty()) {
                            item {
                                Text(
                                    text = "console.log() output ready...",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = TerminalPalette.Output.copy(alpha = 0.55f)
                                )
                            }
                        } else {
                            items(consoleLogs) { logLine ->
                                Text(
                                    text = logLine,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = TerminalPalette.Output
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Suppress("DEPRECATION")
internal fun configurePreviewWebSettings(settings: WebSettings) {
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = false
    settings.allowFileAccess = false
    settings.allowContentAccess = false
    settings.allowFileAccessFromFileURLs = false
    settings.allowUniversalAccessFromFileURLs = false
    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
}

internal fun loadPreviewContentIfChanged(
    webView: WebView,
    loadKey: Any,
    baseUrl: String,
    htmlContent: String
): Boolean {
    if (webView.tag == loadKey) return false
    webView.tag = loadKey
    webView.loadDataWithBaseURL(
        baseUrl,
        htmlContent,
        "text/html",
        "UTF-8",
        null
    )
    return true
}
