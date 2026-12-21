package com.example.qodex.ui.modals

import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.qodex.model.LocalQodexStrings
import com.example.ui.theme.DeveloperProfileColors

private data class DeveloperProfileLink(
    val title: String,
    val subtitle: String,
    val url: String?,
    val icon: ImageVector,
    val tag: String
)

/**
 * Fixed-style modal dialog independent from the active editor theme.
 */
@Composable
fun DeveloperProfilesModal(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalQodexStrings.current

    val items = listOf(
        DeveloperProfileLink(
            title = "Site",
            subtitle = "vladvatel.wordpress.com",
            url = "https://vladvatel.wordpress.com",
            icon = Icons.Default.Language,
            tag = "profile_site_card"
        ),
        DeveloperProfileLink(
            title = "WhatsApp",
            subtitle = "x.gd/vlad00",
            url = "https://x.gd/vlad00",
            icon = Icons.AutoMirrored.Filled.Chat,
            tag = "profile_whatsapp_card"
        ),
        DeveloperProfileLink(
            title = "TikTok",
            subtitle = "tiktok.com/@vlad.vatel",
            url = "https://tiktok.com/@vlad.vatel",
            icon = Icons.Default.MusicNote,
            tag = "profile_tiktok_card"
        ),
        DeveloperProfileLink(
            title = "X",
            subtitle = "x.com/vlad_vatel",
            url = "https://x.com/vlad_vatel",
            icon = Icons.Default.AlternateEmail,
            tag = "profile_x_card"
        ),
        DeveloperProfileLink(
            title = "Netlify",
            subtitle = strings.netlifySubtitle,
            url = "https://vladvatel.netlify.app",
            icon = Icons.Default.CloudUpload,
            tag = "profile_netlify_card"
        )
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        // Explicit #000000 outer background regardless of editor theme
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DeveloperProfileColors.OuterScrim.copy(alpha = 0.92f))
                .clickable(onClick = onDismiss)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = DeveloperProfileColors.DialogBackground,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .border(1.dp, DeveloperProfileColors.SubtleBorder, RoundedCornerShape(20.dp))
                    .clickable(enabled = false, onClick = {})
                    .testTag("developer_profiles_modal")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Text(
                        text = "Profilurile lui Vlad Vațel",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = DeveloperProfileColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items.forEach { item ->
                            val isExternal = item.url != null
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(DeveloperProfileColors.CardBackground, RoundedCornerShape(14.dp))
                                    .border(1.dp, DeveloperProfileColors.SubtleBorder, RoundedCornerShape(14.dp))
                                    .let { mod ->
                                        if (isExternal) {
                                            mod.clickable {
                                                runCatching {
                                                    val intent = Intent(Intent.ACTION_VIEW, item.url.toUri())
                                                    context.startActivity(intent)
                                                }
                                            }
                                        } else mod
                                    }
                                    .padding(horizontal = 14.dp, vertical = 14.dp)
                                    .testTag(item.tag),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.title,
                                    tint = DeveloperProfileColors.IconBlue,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = DeveloperProfileColors.TextPrimary
                                    )
                                    Text(
                                        text = item.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DeveloperProfileColors.TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isExternal) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = strings.externalLinkLabel,
                                        tint = DeveloperProfileColors.IconBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DeveloperProfileColors.CloseButtonBlue,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("close_profiles_button")
                        ) {
                            Text("Închide")
                        }
                    }
                }
            }
        }
    }
}
