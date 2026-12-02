package com.easytodo.wang.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.easytodo.wang.sync.SyncConnectionState
import com.easytodo.wang.sync.SyncRuntimeState
import com.easytodo.wang.ui.theme.EasyTodoColors
import com.easytodo.wang.ui.theme.SettingsFormRow
import com.easytodo.wang.ui.theme.SettingsPaperButton
import com.easytodo.wang.ui.theme.SettingsSectionHeading

/** 设置资料卷中的“同步”资料页内容：主机发现、配对、连接状态与手动同步。 */
@Composable
internal fun SyncSettingsDocument(viewModel: SyncViewModel) {
    val state by viewModel.uiState.collectAsState()
    var hostInput by rememberSaveable { mutableStateOf("") }
    var pinInput by rememberSaveable { mutableStateOf("") }
    var nameInput by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(state.hostUrl, state.deviceName) {
        if (hostInput.isBlank() && state.hostUrl.isNotBlank()) hostInput = state.hostUrl
        if (nameInput.isBlank() && state.deviceName.isNotBlank()) nameInput = state.deviceName
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SettingsSectionHeading("状态")
        SettingsFormRow("连接") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(statusLabel(state), style = MaterialTheme.typography.labelMedium, color = statusColor(state))
                    Text(state.message, style = MaterialTheme.typography.labelSmall, color = EasyTodoColors.Ink3)
                }
                SettingsPaperButton(if (state.enabled) "断开" else "连接", state.enabled) {
                    if (state.enabled) viewModel.disconnect() else viewModel.connect()
                }
            }
        }
        SettingsFormRow("最近同步") {
            Text(lastSyncText(state), style = MaterialTheme.typography.labelSmall, color = EasyTodoColors.Ink2)
        }
        SettingsFormRow("立即同步") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsPaperButton("增量同步", false, enabled = state.token.isNotBlank()) {
                    viewModel.syncNow(full = false)
                }
                SettingsPaperButton("全量同步", false, enabled = state.token.isNotBlank()) {
                    viewModel.syncNow(full = true, mergeLocal = false)
                }
            }
        }
        if (state.firstSyncChoiceRequired) {
            SettingsFormRow("首次连接") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsPaperButton("以主机为准", false) {
                        viewModel.syncNow(full = true, mergeLocal = false)
                    }
                    SettingsPaperButton("合并本地任务", false) {
                        viewModel.syncNow(full = true, mergeLocal = true)
                    }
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("sync-device-name"),
                )
                SettingsPaperButton("保存", false) { viewModel.setDeviceName(nameInput) }
            }
        }
        SettingsFormRow("主机地址") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = hostInput,
                    onValueChange = { hostInput = it },
                    singleLine = true,
                    placeholder = { Text("http://192.168.1.10:58080") },
                    modifier = Modifier.weight(1f).testTag("sync-host-url"),
                )
                SettingsPaperButton("保存", false) { viewModel.setHostUrl(hostInput) }
            }
        }
        SettingsFormRow("发现主机") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (state.discovering) "正在搜索局域网" else "mDNS / UDP 广播",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = EasyTodoColors.Ink3,
                )
                SettingsPaperButton("搜索", state.discovering, enabled = !state.discovering) { viewModel.discover() }
            }
        }
        state.candidates.forEach { candidate ->
            SettingsFormRow(candidate.deviceName.ifBlank { "未知主机" }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(candidate.hostUrl, style = MaterialTheme.typography.labelSmall, color = EasyTodoColors.Ink2)
                        Text(candidate.source, style = MaterialTheme.typography.labelSmall, color = EasyTodoColors.Ink3)
                    }
                    SettingsPaperButton("使用", false) {
                        hostInput = candidate.hostUrl
                        viewModel.setHostUrl(candidate.hostUrl)
                    }
                }
            }
        }

        SettingsSectionHeading("配对")
        SettingsFormRow("六位 PIN") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { value -> pinInput = value.filter(Char::isDigit).take(6) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    placeholder = { Text("主机上显示的六位数字") },
                    modifier = Modifier.weight(1f).testTag("sync-pin"),
                )
                SettingsPaperButton("配对并连接", state.connection == SyncConnectionState.PAIRING) {
                    viewModel.pair(pinInput, hostInput.ifBlank { state.hostUrl })
                }
            }
        }
        SettingsFormRow("本机设备 ID") {
            Text(
                text = state.deviceId.ifBlank { "未生成" },
                style = MaterialTheme.typography.labelSmall,
                color = EasyTodoColors.Ink2,
            )
        }

        SettingsSectionHeading("维护")
        SettingsFormRow("清除配对") {
            SettingsPaperButton("清除配对信息", false, enabled = state.token.isNotBlank()) {
                viewModel.clearPairing()
            }
        }
        SettingsFormRow("说明") {
            Text(
                text = "同一局域网内由 Windows 主机作为权威数据源；手机只同步待办任务，不上传布局、设置、AI 配置与通知状态。HTTP 仅适用于可信局域网。",
                style = MaterialTheme.typography.labelSmall,
                color = EasyTodoColors.Ink3,
            )
        }
    }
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
    else -> EasyTodoColors.Ink3
}

private fun lastSyncText(state: SyncRuntimeState): String {
    if (state.lastSyncedAtMillis <= 0L) return "尚未同步"
    val formatter = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    return java.time.Instant.ofEpochMilli(state.lastSyncedAtMillis)
        .atZone(java.time.ZoneId.systemDefault())
        .format(formatter)
}