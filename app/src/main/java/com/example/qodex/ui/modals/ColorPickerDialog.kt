package com.example.qodex.ui.modals

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.ColorTargetKey
import com.example.qodex.model.LocalQodexStrings
import com.example.ui.theme.LocalEditorPalette

private val DeveloperColorSwatches = listOf(
    Color(0xFF000000),
    Color(0xFF0B1017),
    Color(0xFF0E141B),
    Color(0xFF1E293B),
    Color(0xFF334155),
    Color(0xFF64748B),
    Color(0xFFCBD5E1),
    Color(0xFFFFFFFF),
    Color(0xFF38BDF8),
    Color(0xFF2563EB),
    Color(0xFF22D3EE),
    Color(0xFF34D399),
    Color(0xFFA3E635),
    Color(0xFFFACC15),
    Color(0xFFF97316),
    Color(0xFFEF4444),
    Color(0xFFF472B6),
    Color(0xFFC084FC)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorPickerDialog(
    targetKey: ColorTargetKey,
    currentColor: Color,
    isOverridden: Boolean,
    appLanguage: AppLanguage,
    onConfirm: (Long) -> Unit,
    onResetColor: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current
    val initialArgb = currentColor.toArgb()

    var red by remember(targetKey, initialArgb) { mutableIntStateOf((initialArgb shr 16) and 0xFF) }
    var green by remember(targetKey, initialArgb) { mutableIntStateOf((initialArgb shr 8) and 0xFF) }
    var blue by remember(targetKey, initialArgb) { mutableIntStateOf(initialArgb and 0xFF) }
    var hexText by remember(targetKey, initialArgb) {
        mutableStateOf(String.format("#%02X%02X%02X", (initialArgb shr 16) and 0xFF, (initialArgb shr 8) and 0xFF, initialArgb and 0xFF))
    }
    var hexError by remember(targetKey, initialArgb) { mutableStateOf(false) }

    val previewColor = Color(red = red, green = green, blue = blue, alpha = 255)
    val title = if (appLanguage == AppLanguage.RO) targetKey.labelRo else targetKey.labelEn

    fun updateFromRgb(r: Int, g: Int, b: Int) {
        red = r.coerceIn(0, 255)
        green = g.coerceIn(0, 255)
        blue = b.coerceIn(0, 255)
        hexText = String.format("#%02X%02X%02X", red, green, blue)
        hexError = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelBackground,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.editorText
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(previewColor)
                            .border(1.dp, palette.panelBorder, RoundedCornerShape(10.dp))
                    )
                    OutlinedTextField(
                        value = hexText,
                        onValueChange = { raw ->
                            val sanitized = sanitizeHexInput(raw)
                            hexText = sanitized
                            val parsed = parseValidHexRgb(sanitized)
                            if (parsed != null) {
                                red = (parsed shr 16) and 0xFF
                                green = (parsed shr 8) and 0xFF
                                blue = parsed and 0xFF
                                hexError = false
                            } else {
                                hexError = true
                            }
                        },
                        singleLine = true,
                        isError = hexError,
                        label = { Text("HEX (#RRGGBB)") },
                        supportingText = if (hexError) {
                            {
                                Text(
                                    if (appLanguage == AppLanguage.RO) "Format invalid (ex: #1A2B3C)"
                                    else "Invalid format (e.g. #1A2B3C)"
                                )
                            }
                        } else null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("color_hex_input")
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DeveloperColorSwatches.forEach { swatch ->
                        val sArgb = swatch.toArgb()
                        val selected = ((sArgb and 0xFFFFFF) == ((red shl 16) or (green shl 8) or blue))
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) palette.accent else palette.panelBorder,
                                    shape = CircleShape
                                )
                                .clickable {
                                    updateFromRgb(
                                        (sArgb shr 16) and 0xFF,
                                        (sArgb shr 8) and 0xFF,
                                        sArgb and 0xFF
                                    )
                                }
                        )
                    }
                }

                RgbChannelSlider(
                    label = "R",
                    value = red,
                    trackColor = Color(0xFFEF4444),
                    onValueChange = { updateFromRgb(it, green, blue) }
                )
                RgbChannelSlider(
                    label = "G",
                    value = green,
                    trackColor = Color(0xFF22C55E),
                    onValueChange = { updateFromRgb(red, it, blue) }
                )
                RgbChannelSlider(
                    label = "B",
                    value = blue,
                    trackColor = Color(0xFF3B82F6),
                    onValueChange = { updateFromRgb(red, green, it) }
                )

                if (isOverridden) {
                    OutlinedButton(
                        onClick = onResetColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reset_single_color_button")
                    ) {
                        Text(
                            if (appLanguage == AppLanguage.RO) "Revino la culoarea temei"
                            else "Reset to theme default"
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val argbLong = (0xFF000000L or ((red.toLong() and 0xFF) shl 16) or ((green.toLong() and 0xFF) shl 8) or (blue.toLong() and 0xFF))
                    onConfirm(argbLong)
                },
                enabled = !hexError,
                modifier = Modifier.testTag("confirm_color_button")
            ) {
                Text(strings.confirm)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}

@Composable
private fun RgbChannelSlider(
    label: String,
    value: Int,
    trackColor: Color,
    onValueChange: (Int) -> Unit
) {
    val palette = LocalEditorPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = trackColor,
            modifier = Modifier.width(20.dp)
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.toInt()) },
            valueRange = 0f..255f,
            colors = SliderDefaults.colors(
                thumbColor = trackColor,
                activeTrackColor = trackColor
            ),
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value.toString().padStart(3, ' '),
            style = MaterialTheme.typography.labelMedium,
            color = palette.editorText,
            modifier = Modifier.width(30.dp)
        )
    }
}

private val STRICT_HEX_REGEX = Regex("^#?[0-9A-Fa-f]{6}$")

internal fun sanitizeHexInput(raw: String): String {
    val filtered = buildString {
        raw.forEach { ch ->
            when {
                ch == '#' && isEmpty() -> append('#')
                ch in '0'..'9' || ch in 'a'..'f' || ch in 'A'..'F' -> append(ch.uppercaseChar())
            }
        }
    }
    val maxLen = if (filtered.startsWith("#")) 7 else 6
    return filtered.take(maxLen)
}

internal fun parseValidHexRgb(input: String): Int? {
    if (!STRICT_HEX_REGEX.matches(input)) return null
    return input.removePrefix("#").toIntOrNull(16)
}
