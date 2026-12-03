package com.easytodo.wang.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

internal val SettingsBrown = Color(0xFF5B4C31)
internal val SettingsInk = Color(0xFF443627)
internal val SettingsMuted = Color(0xFF786A55)
internal val SettingsPaper = Color(0x8CFFFDF6)
internal val SettingsKeyCell = Color(0x2E8A6A3F)
internal val SettingsActive = Color(0x33B03A3A)

@Composable
internal fun SettingsSectionHeading(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 20.dp).padding(top = 14.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(18.dp).background(EasyTodoColors.Red).testTag("settings-section-marker"),
            contentAlignment = Alignment.Center,
        ) {
            Text("§", color = Color(0xFFF7E0E0), fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
        }
        Text(
            text = text,
            modifier = Modifier.padding(start = 8.dp, end = 10.dp).testTag("settings-section-label"),
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelMedium,
            color = SettingsInk,
        )
        Box(
            modifier = Modifier.weight(1f).height(1.dp).background(Color(0x666F6247)).testTag("settings-section-line"),
        )
    }
}

@Composable
internal fun SettingsFormRow(
    label: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
    value: @Composable () -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 6.dp).height(IntrinsicSize.Min).heightIn(min = 42.dp)
            .background(SettingsPaper)
            .border(1.dp, SettingsBrown)
            .drawBehind {
                val x = 82.dp.toPx()
                val border = 1.dp.toPx()
                drawRect(
                    SettingsKeyCell,
                    topLeft = Offset(border, border),
                    size = androidx.compose.ui.geometry.Size(x - border, size.height - border * 2),
                )
                drawLine(SettingsBrown, Offset(x, border), Offset(x, size.height - border), strokeWidth = border)
            }.testTag("settings-form-row"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.width(82.dp).fillMaxHeight().padding(horizontal = 8.dp, vertical = 6.dp).testTag("settings-form-key"),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(label, fontFamily = FontFamily.Serif, style = MaterialTheme.typography.labelSmall, color = SettingsInk)
        }
        Box(
            modifier = Modifier.weight(1f).fillMaxHeight().padding(horizontal = 6.dp, vertical = 4.dp).testTag("settings-form-value"),
            contentAlignment = Alignment.CenterStart,
        ) {
            value()
        }
        if (action != null) {
            Box(Modifier.fillMaxHeight().width(1.dp).background(SettingsBrown))
            // 按钮高度固定，并与表单行上下边框保持间距。
            Box(
                modifier = Modifier.fillMaxHeight().padding(horizontal = 8.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                action()
            }
        }
    }
}

@Composable
internal fun SettingsPaperButton(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 30.dp).border(1.5.dp, if (selected) EasyTodoColors.Red else SettingsBrown, RoundedCornerShape(2.dp)).background(if (selected) SettingsActive else Color(0x66FFFDF6)),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            fontFamily = FontFamily.Serif,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) EasyTodoColors.Red else SettingsInk,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
internal fun settingsTextFieldColors(): TextFieldColors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
    focusedTextColor = SettingsInk,
    unfocusedTextColor = SettingsInk,
    focusedContainerColor = SettingsPaper,
    unfocusedContainerColor = SettingsPaper,
    focusedBorderColor = SettingsBrown,
    unfocusedBorderColor = SettingsBrown,
    cursorColor = EasyTodoColors.Red,
    focusedLabelColor = SettingsMuted,
    unfocusedLabelColor = SettingsMuted,
    focusedPlaceholderColor = SettingsMuted,
    unfocusedPlaceholderColor = SettingsMuted,
)
