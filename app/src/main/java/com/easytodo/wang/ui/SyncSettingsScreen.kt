package com.easytodo.wang.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.easytodo.wang.sync.DEFAULT_HTTP_PORT
import com.easytodo.wang.sync.SyncConnectionState
import com.easytodo.wang.sync.SyncRuntimeState
import com.easytodo.wang.ui.theme.EasyTodoColors
import com.easytodo.wang.ui.theme.SettingsBrown
import com.easytodo.wang.ui.theme.SettingsFormRow
import com.easytodo.wang.ui.theme.SettingsInk
import com.easytodo.wang.ui.theme.SettingsMuted
import com.easytodo.wang.ui.theme.SettingsPaper
import com.easytodo.wang.ui.theme.SettingsPaperButton
import com.easytodo.wang.ui.theme.SettingsSectionHeading
import kotlinx.coroutines.delay

/** 设置资料卷中的“待办同步”资料页：扫描主机、配对、连接状态与手动同步。 */
@Composable
internal fun SyncSettingsDocument(viewModel: SyncViewModel) {
    val state by viewModel.uiState.collectAsState()
    var connectTarget by remember { mutableStateOf<SyncHostEntry?>(null) }
    var pendingDisconnectHost by remember { mutableStateOf("") }
    var manualHosts by remember { mutableStateOf(listOf<String>()) }
    var manualExpanded by remember { mutableStateOf(false) }
    var manualInput by remember { mutableStateOf("") }
    var editingName by remember { mutableStateOf<String?>(null) }
    var pairingHostUrl by remember { mutableStateOf("") }
    var errorDialog by remember { mutableStateOf<Pair<SyncHostEntry, String>?>(null) }

    // 断开需要两次点击：第一次标记，3 秒内未再次点击则复位。
    LaunchedEffect(pendingDisconnectHost) {
        if (pendingDisconnectHost.isNotBlank()) {
            delay(DISCONNECT_CONFIRM_MILLIS)
            pendingDisconnectHost = ""
        }
    }
    LaunchedEffect(state.enabled) {
        if (!state.enabled) pendingDisconnectHost = ""
    }
    LaunchedEffect(state.connection) {
        if (state.connection != SyncConnectionState.PAIRING) pairingHostUrl = ""
    }

    val hosts = mergeSyncHosts(syncHostEntries(state), manualHosts)
    val paired = state.token.isNotBlank()

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SettingsSectionHeading("连接")
        SettingsPaperButton(
            text = if (state.discovering) "正在扫描局域网…" else "扫描主机",
            selected = state.discovering,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .testTag("sync-scan-hosts"),
            enabled = !state.discovering,
        ) {
            viewModel.discover()
        }

        if (state.discovering) {
            Text(
                text = "正在通过局域网广播查找主机…",
                modifier = Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.labelSmall,
                color = SettingsMuted,
            )
        } else if (hosts.isEmpty()) {
            Text(
                text = "未发现主机，点击上方按钮扫描同一局域网内的电脑",
                modifier = Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.labelSmall,
                color = SettingsMuted,
            )
        }

        hosts.forEach { host ->
            val pairedHost = state.isPairedTo(host.hostUrl)
            val action = state.syncHostAction(host.hostUrl)
            val pendingDisconnect = action == SyncHostAction.DISCONNECT && pendingDisconnectHost == host.hostUrl
            val pairingHost = pairingHostUrl == host.hostUrl && state.connection == SyncConnectionState.PAIRING
            val hostError = state.syncHostError(host.hostUrl)
            val canDeleteHost = action == SyncHostAction.CONNECT && !pairingHost
            SyncHostRow(
                host = host,
                errorMessage = hostError,
                onShowError = { errorDialog = host to requireNotNull(hostError) },
                statusLabel = when {
                    action == SyncHostAction.DISCONNECT || action == SyncHostAction.CONNECTING -> null
                    pairedHost -> statusLabel(state)
                    pairingHost -> "配对中"
                    else -> null
                },
                statusColor = when {
                    pairedHost -> statusColor(state)
                    pairingHost -> EasyTodoColors.Blue
                    else -> SettingsMuted
                },
                statusMessage = when {
                    action == SyncHostAction.DISCONNECT || action == SyncHostAction.CONNECTING -> null
                    hostError != null -> null
                    pairedHost -> state.message.takeIf { it.isNotBlank() && it != statusLabel(state) }
                    pairingHost -> "正在使用 PIN 连接主机"
                    else -> null
                },
                action = action,
                pendingDisconnect = pendingDisconnect,
                onConnect = {
                    when {
                        pairedHost -> viewModel.connect()
                        state.hasStoredPairing(host.hostUrl) -> viewModel.connectToRecentHost(host.hostUrl)
                        else -> connectTarget = host
                    }
                },
                onDisconnect = {
                    if (pendingDisconnectHost == host.hostUrl) {
                        pendingDisconnectHost = ""
                        viewModel.disconnect()
                    } else {
                        pendingDisconnectHost = host.hostUrl
                    }
                },
                onClearPairing = { viewModel.clearPairing() },
                canDeleteHost = canDeleteHost,
                onDeleteHost = {
                    pendingDisconnectHost = ""
                    manualHosts = manualHosts.filterNot { sameSyncHost(it, host.hostUrl) }
                    viewModel.deleteHost(host.hostUrl)
                },
            )
        }
        if (!paired && hosts.isNotEmpty()) {
            Text(
                text = "连接后请输入主机上显示的六位 PIN",
                modifier = Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.labelSmall,
                color = SettingsMuted,
            )
        }

        ManualHostSection(
            expanded = manualExpanded,
            input = manualInput,
            onToggle = { manualExpanded = !manualExpanded },
            onInputChange = { manualInput = it },
            onAdd = {
                manualHostUrl(manualInput)?.let { url ->
                    manualHosts = manualHosts + url
                    manualInput = ""
                    manualExpanded = false
                }
            },
        )

        SettingsSectionHeading("状态")
        SettingsFormRow("最近同步") {
            Text(lastSyncText(state), style = MaterialTheme.typography.labelSmall, color = SettingsInk)
        }
        SettingsFormRow(
            label = "同步",
            action = {
                SettingsPaperButton("同步", false, enabled = paired) {
                    viewModel.syncNow()
                }
            },
        ) {
            Text(
                text = "待办添加或修改后 30 秒自动同步",
                style = MaterialTheme.typography.labelSmall,
                color = SettingsMuted,
            )
        }
        if (state.lastError.isNotBlank()) {
            SettingsFormRow("最近错误") {
                Text(state.lastError, style = MaterialTheme.typography.labelSmall, color = EasyTodoColors.Red)
            }
        }

        SettingsSectionHeading("设备")
        SettingsFormRow(
            label = "设备名",
            action = {
                SettingsPaperButton("修改", false) { editingName = state.deviceName }
            },
        ) {
            Text(
                text = state.deviceName.ifBlank { "未设置" },
                style = MaterialTheme.typography.labelSmall,
                color = SettingsInk,
            )
        }
        SettingsFormRow("设备 ID") {
            Text(
                text = state.deviceId.ifBlank { "未生成" },
                style = MaterialTheme.typography.labelSmall,
                color = SettingsInk,
            )
        }

        }

    connectTarget?.let { target ->
        PairPinDialog(
            host = target,
            onDismiss = { connectTarget = null },
            onConfirm = { pin ->
                pairingHostUrl = target.hostUrl
                viewModel.pair(pin, target.hostUrl)
                connectTarget = null
            },
        )
    }

    editingName?.let { current ->
        DeviceNameDialog(
            initial = current,
            onDismiss = { editingName = null },
            onConfirm = { name ->
                viewModel.setDeviceName(name)
                editingName = null
            },
        )
    }

    errorDialog?.let { (host, error) ->
        PaperConfirmDialog(
            title = ConfirmDialogCopy.ConnectionErrorTitle,
            message = ConfirmDialogCopy.connectionErrorMessage(host.name, host.hostUrl, error),
            actions = listOf(
                PaperDialogAction(
                    label = ConfirmDialogCopy.Close,
                    primary = true,
                    onClick = { errorDialog = null },
                ),
            ),
            onDismiss = { errorDialog = null },
        )
    }
}

/** 主机列表下方的“手动添加”折叠区：只输入 IP，端口固定显示在输入框右侧。 */
@Composable
private fun ManualHostSection(
    expanded: Boolean,
    input: String,
    onToggle: () -> Unit,
    onInputChange: (String) -> Unit,
    onAdd: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle).testTag("sync-manual-toggle"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f).height(1.dp).background(SettingsBrown))
            Text(
                text = if (expanded) "▾" else "▸",
                modifier = Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.labelSmall,
                color = SettingsMuted,
            )
            Text(
                text = "手动添加",
                modifier = Modifier.padding(start = 4.dp, end = 8.dp),
                style = MaterialTheme.typography.labelSmall,
                color = SettingsMuted,
            )
            Box(Modifier.weight(1f).height(1.dp).background(SettingsBrown))
        }
        if (expanded) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = onInputChange,
                    singleLine = true,
                    placeholder = { Text("192.168.1.10") },
                    modifier = Modifier.weight(1f).testTag("sync-manual-ip"),
                )
                Text(
                    text = ":$DEFAULT_HTTP_PORT",
                    modifier = Modifier.padding(horizontal = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = SettingsInk,
                )
                SettingsPaperButton("添加", false, enabled = manualHostUrl(input) != null) {
                    onAdd()
                }
            }
        }
    }
}

@Composable
private fun DeviceNameDialog(
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("修改设备名") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "同步状态与主机列表中会显示该名称",
                    style = MaterialTheme.typography.labelSmall,
                    color = SettingsMuted,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(48) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .focusRequester(focusRequester)
                        .testTag("sync-device-name-dialog"),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}

@Composable
private fun SyncHostRow(
    host: SyncHostEntry,
    errorMessage: String?,
    onShowError: () -> Unit,
    statusLabel: String?,
    statusColor: Color,
    statusMessage: String?,
    action: SyncHostAction,
    pendingDisconnect: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onClearPairing: () -> Unit,
    canDeleteHost: Boolean,
    onDeleteHost: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .height(IntrinsicSize.Min)
            .background(SettingsPaper)
            .border(1.dp, SettingsBrown)
            .testTag("sync-host-row"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(host.name, style = MaterialTheme.typography.labelMedium, color = SettingsInk)
                if (errorMessage != null) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "连接错误",
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .size(16.dp)
                            .clickable(onClick = onShowError),
                        tint = EasyTodoColors.Red,
                    )
                }
            }
            Text(host.hostUrl, style = MaterialTheme.typography.labelSmall, color = SettingsMuted)
            if (statusLabel != null) {
                Text(statusLabel, style = MaterialTheme.typography.labelSmall, color = statusColor)
                if (!statusMessage.isNullOrBlank()) {
                    Text(statusMessage, style = MaterialTheme.typography.labelSmall, color = SettingsMuted)
                }
            }
        }
        Box(Modifier.fillMaxHeight().width(1.dp).background(SettingsBrown))
        Row(
            modifier = Modifier.padding(start = 8.dp, top = 10.dp, bottom = 10.dp, end = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (action) {
                SyncHostAction.DISCONNECT -> {
                    SettingsPaperButton(
                        text = if (pendingDisconnect) "再次点击断开" else "断开连接",
                        selected = pendingDisconnect,
                        onClick = onDisconnect,
                    )
                    SettingsPaperButton("删除配对", false, onClick = onClearPairing)
                }
                SyncHostAction.CONNECTING -> {
                    SettingsPaperButton("连接中", true, enabled = false, onClick = {})
                }
                SyncHostAction.CONNECT -> {
                    SettingsPaperButton("连接", false, onClick = onConnect)
                    if (canDeleteHost) {
                        SettingsPaperButton("删除主机", false, onClick = onDeleteHost)
                    }
                }
            }
        }
    }
}

@Composable
private fun PairPinDialog(
    host: SyncHostEntry,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var pin by remember(host.hostUrl) { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(host.hostUrl) {
        runCatching { focusRequester.requestFocus() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("连接主机") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(host.name, style = MaterialTheme.typography.bodyMedium, color = SettingsInk)
                Text(host.hostUrl, style = MaterialTheme.typography.labelSmall, color = SettingsMuted)
                Text(
                    text = "请输入主机上显示的六位 PIN",
                    modifier = Modifier.padding(top = 10.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = SettingsMuted,
                )
                PinUnderlineField(
                    value = pin,
                    enabled = true,
                    focusRequester = focusRequester,
                    onValueChange = { pin = it },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(pin) }, enabled = pin.length == 6) {
                Text("连接")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}

/** 六根下划线的 PIN 输入：不显示系统输入框边框，输满六位后可确认连接。 */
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

private const val DISCONNECT_CONFIRM_MILLIS = 3_000L