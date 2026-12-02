package com.easytodo.wang.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.easytodo.wang.sync.SyncConnectionState
import com.easytodo.wang.sync.SyncRuntimeState
import com.easytodo.wang.ui.theme.EasyTodoColors
import com.easytodo.wang.ui.theme.SettingsBrown
import com.easytodo.wang.ui.theme.SettingsFormRow
import com.easytodo.wang.ui.theme.SettingsInk
import com.easytodo.wang.ui.theme.SettingsMuted
import com.easytodo.wang.ui.theme.SettingsPaperButton
import com.easytodo.wang.ui.theme.SettingsSectionHeading

/** 设置资料卷中的“待办同步”资料页：主机发现、配对、连接状态与手动同步。 */
@Composable
internal fun SyncSettingsDocument(viewModel: SyncViewModel) {
    val state by viewModel.uiState.collectAsState()
    var hostInput by rememberSaveable { mutableStateOf("") }
    var pinInput by rememberSaveable { mutableStateOf("") }
    var nameInput by rememberSaveable { mutableStateOf("") }
    var autoDiscover by rememberSaveable { mutableStateOf(true) }
    var pairedAttempt by remember { mutableStateOf("") }
    var wasPaired by remember { mutableStateOf(state.token.isNotBlank()) }

    LaunchedEffect(state.hostUrl, state.deviceName) {
        if (hostInput.isBlank() && state.hostUrl.isNotBlank()) hostInput = state.hostUrl
        if (nameInput.isBlank() && state.deviceName.isNotBlank()) nameInput = state.deviceName
    }
    // 配对成功后保留已输入的 PIN；清除配对时才复位，避免旧 PIN 被再次使用。
    LaunchedEffect(state.token) {
        if (wasPaired && state.token.isBlank()) {
            pinInput = ""
            pairedAttempt = ""
        }
        wasPaired = state.token.isNotBlank()
    }

    val host = hostInput.ifBlank { state.hostUrl }
    LaunchedEffect(pinInput, host) {
        val attempt = "$pinInput|$host"
        if (pinInput.length == 6 && state.token.isBlank() && host.isNotBlank() && pairedAttempt != attempt) {
            pairedAttempt = attempt
            viewModel.pair(pinInput, host)
        } else if (pinInput.length < 6) {
            pairedAttempt = ""
        }
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SettingsSectionHeading("状态")
        SettingsFormRow("连接") {
            val label = statusLabel(state)
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = statusColor(state))
                    if (state.message.isNotBlank() && state.message != label) {
                        Text(state.message, style = MaterialTheme.typography.labelSmall, color = SettingsMuted)
                    }
                }
                if (state.enabled || state.token.isNotBlank()) {
                    SettingsPaperButton(
                        text = if (state.enabled) "断开" else "连接",
                        selected = state.enabled,
                    ) {
                        if (state.enabled) viewModel.disconnect() else viewModel.connect()
                    }
                }
            }
        }
        SettingsFormRow("最近同步") {
            Text(lastSyncText(state), style = MaterialTheme.typography.labelSmall, color = SettingsInk)
        }
        SettingsFormRow("同步") {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "待办添加或修改后 30 秒自动同步",
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = SettingsMuted,
                )
                SettingsPaperButton("同步", false, enabled = state.token.isNotBlank()) {
                    viewModel.syncNow()
                }
            }
        }
        if (state.lastError.isNotBlank()) {
            SettingsFormRow("最近错误") {
                Text(state.lastError, style = MaterialTheme.typography.labelSmall, color = EasyTodoColors.Red)
            }
        }

        SettingsSectionHeading("主机")
        SettingsFormRow("设备名") {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("sync-device-name"),
                )
                Spacer(Modifier.width(6.dp))
                SettingsPaperButton("保存", false) { viewModel.setDeviceName(nameInput) }
            }
        }
        SettingsFormRow("发现方式") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
            ) {
                SettingsPaperButton("自动发现", autoDiscover) { autoDiscover = true }
                SettingsPaperButton("手动发现", !autoDiscover) { autoDiscover = false }
            }
        }
        if (autoDiscover) {
            SettingsFormRow("发现主机") {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = if (state.discovering) "正在搜索局域网" else "通过局域网广播查找主机",
                            style = MaterialTheme.typography.labelSmall,
                            color = SettingsMuted,
                        )
                        if (host.isNotBlank()) {
                            Text(
                                text = "当前主机：$host",
                                style = MaterialTheme.typography.labelSmall,
                                color = SettingsInk,
                            )
                        }
                    }
                    SettingsPaperButton("搜索", state.discovering, enabled = !state.discovering) {
                        viewModel.discover()
                    }
                }
            }
            state.candidates.forEach { candidate ->
                SettingsFormRow(candidate.deviceName.ifBlank { "未知主机" }) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(candidate.hostUrl, style = MaterialTheme.typography.labelSmall, color = SettingsInk)
                            Text(candidate.source, style = MaterialTheme.typography.labelSmall, color = SettingsMuted)
                        }
                        SettingsPaperButton("使用", false) {
                            hostInput = candidate.hostUrl
                            viewModel.setHostUrl(candidate.hostUrl)
                        }
                    }
                }
            }
        } else {
            SettingsFormRow("主机地址") {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = hostInput,
                        onValueChange = { hostInput = it },
                        singleLine = true,
                        placeholder = { Text("http://192.168.1.10:58080") },
                        modifier = Modifier.weight(1f).testTag("sync-host-url"),
                    )
                    Spacer(Modifier.width(6.dp))
                    SettingsPaperButton("保存", false) { viewModel.setHostUrl(hostInput) }
                }
            }
        }

        SettingsSectionHeading("配对")
        val pinEnabled = state.token.isBlank() && state.connection != SyncConnectionState.PAIRING
        val pinFocusRequester = remember { FocusRequester() }
        SettingsFormRow("六位 PIN") {
            Column(
                modifier = Modifier.fillMaxWidth().clickable(enabled = pinEnabled) { pinFocusRequester.requestFocus() },
            ) {
                Text(
                    text = when {
                        state.token.isNotBlank() -> "已配对，清除配对后可重新输入"
                        host.isBlank() -> "请先选择或填写主机地址"
                        state.connection == SyncConnectionState.PAIRING -> "正在配对…"
                        else -> "输入主机上显示的六位数字，输满后自动连接"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = SettingsMuted,
                )
                PinUnderlineField(
                    value = pinInput,
                    enabled = pinEnabled,
                    focusRequester = pinFocusRequester,
                    onValueChange = { pinInput = it },
                )
            }
        }
        SettingsFormRow("设备 ID") {
            Text(
                text = state.deviceId.ifBlank { "未生成" },
                style = MaterialTheme.typography.labelSmall,
                color = SettingsInk,
            )
        }

        SettingsSectionHeading("维护")
        SettingsFormRow("清除配对") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                SettingsPaperButton("清除配对信息", false, enabled = state.token.isNotBlank()) {
                    viewModel.clearPairing()
                }
            }
        }
    }
}

/** 六根下划线的 PIN 输入：不显示系统输入框边框，输满六位由外部自动配对。 */
@Composable
private fun PinUnderlineField(
    value: String,
    enabled: Boolean,
    focusRequester: FocusRequester,
    onValueChange: (String) -> Unit,
) {
    BasicTextField(
        value = value,
        onValueChange = { onValueChange(it.filter(Char::isDigit).take(6)) },
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {}),
        cursorBrush = SolidColor(Color.Transparent),
        textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp).focusRequester(focusRequester).testTag("sync-pin"),
        decorationBox = { innerTextField ->
            Box(modifier = Modifier.fillMaxWidth()) {
                innerTextField()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    repeat(6) { index ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = value.getOrNull(index)?.toString().orEmpty(),
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = SettingsInk,
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp)
                                    .height(1.5.dp)
                                    .background(if (index < value.length) EasyTodoColors.Red else SettingsBrown),
                            )
                        }
                    }
                }
            }
        },
    )
}

private fun statusLabel(state: SyncRuntimeState): String = when (state.connection) {
    SyncConnectionState.IDLE -> "未连接"
    SyncConnectionState.CONNECTING -> "连接中"
    SyncConnectionState.ONLINE -> "已连接"
    SyncConnectionState.OFFLINE -> "离线"
    SyncConnectionState.PAIRING -> "配对中"
    SyncConnectionState.ERROR -> "需要处理"
}

private fun statusColor(state: SyncRuntimeState): androidx.compose.ui.graphics.Color = when (state.connection) {
    SyncConnectionState.ONLINE -> EasyTodoColors.Green
    SyncConnectionState.ERROR -> EasyTodoColors.Red
    SyncConnectionState.PAIRING, SyncConnectionState.CONNECTING -> EasyTodoColors.Blue
    else -> SettingsMuted
}

private fun lastSyncText(state: SyncRuntimeState): String {
    if (state.lastSyncedAtMillis <= 0L) return "尚未同步"
    val formatter = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    return java.time.Instant.ofEpochMilli(state.lastSyncedAtMillis)
        .atZone(java.time.ZoneId.systemDefault())
        .format(formatter)
}