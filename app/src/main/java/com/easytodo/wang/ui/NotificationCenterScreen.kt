package com.easytodo.wang.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.easytodo.wang.data.AppNotification
import com.easytodo.wang.data.NotificationActionKind
import com.easytodo.wang.data.NotificationKind
import com.easytodo.wang.ui.theme.EasyTodoColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationCenterScreen(
    viewModel: NotificationViewModel,
    onDismiss: () -> Unit,
    onOpenTask: (String) -> Unit,
    onOpenSettings: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsState()
    val unreadCount by viewModel.unreadCount.collectAsState()
    var query by remember { mutableStateOf("") }
    val notifications = state.notifications.filter {
        query.isBlank() || it.title.contains(query, true) || it.message.contains(query, true)
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(36.dp)
                            .background(Color(0x59000000), RoundedCornerShape(4.dp))
                            .border(1.dp, EasyTodoColors.Brass, RoundedCornerShape(4.dp))
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Email, contentDescription = "消息", modifier = Modifier.size(18.dp), tint = EasyTodoColors.BrassLight)
                        Box(modifier = Modifier.padding(start = 8.dp).weight(1f)) {
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = EasyTodoColors.PaperText),
                                cursorBrush = SolidColor(EasyTodoColors.BrassLight),
                                modifier = Modifier.fillMaxWidth().testTag("notification-search"),
                            )
                            if (query.isEmpty()) Text("搜索通知…", style = MaterialTheme.typography.bodyMedium, color = EasyTodoColors.PaperText.copy(alpha = 0.6f))
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Email, contentDescription = "消息", tint = EasyTodoColors.BrassLight)
                    }
                    IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("notification-settings-button")) {
                        Icon(Icons.Default.Settings, contentDescription = "设置", tint = EasyTodoColors.BrassLight)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xE0301F0D),
                    actionIconContentColor = EasyTodoColors.BrassLight,
                ),
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 12.dp)) {
            Text("通知中心", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = EasyTodoColors.BrassLight, modifier = Modifier.padding(top = 12.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(selected = !state.onlyUnread, onClick = { viewModel.setOnlyUnread(false) }, label = { Text("全部 ${state.totalCount}") })
                FilterChip(selected = state.onlyUnread, onClick = { viewModel.setOnlyUnread(true) }, label = { Text("未读 $unreadCount") })
                Box(modifier = Modifier.weight(1f))
                Row {
                    TextButton(enabled = unreadCount > 0, onClick = viewModel::markAllRead) { Text("全部已读") }
                    TextButton(enabled = state.totalCount > 0, onClick = viewModel::deleteAll) { Text("清空通知") }
                }
            }
            if (notifications.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(if (query.isNotBlank()) "没有匹配的通知" else if (state.onlyUnread) "没有未读通知" else "暂无通知", color = EasyTodoColors.PaperText)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(notifications.size, key = { notifications[it].id }) { index ->
                        val notification = notifications[index]
                        NotificationEnvelope(
                            notification = notification,
                            onRead = { viewModel.markRead(notification.id) },
                            onOpenTask = { notification.taskId?.let(onOpenTask) },
                            onComplete = { notification.taskId?.let { viewModel.completeTask(it, notification) } },
                            onSnooze = { notification.taskId?.let { viewModel.snoozeTask(it, notification = notification) } },
                            onRescan = viewModel::rescan,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationEnvelope(
    notification: AppNotification,
    onRead: () -> Unit,
    onOpenTask: () -> Unit,
    onComplete: () -> Unit,
    onSnooze: () -> Unit,
    onRescan: () -> Unit,
) {
    var expanded by remember(notification.id) { mutableStateOf(false) }
    val typeColor = notification.kind.color()
    Card(
        onClick = {
            expanded = !expanded
            if (!notification.isRead) onRead()
        },
        modifier = Modifier.fillMaxWidth().background(EasyTodoColors.Paper).drawBehind {
            val stripe = Brush.linearGradient(
                colors = listOf(typeColor, EasyTodoColors.Paper, EasyTodoColors.Red, EasyTodoColors.Paper),
                start = Offset.Zero,
                end = Offset(42.dp.toPx(), 42.dp.toPx()),
            )
            drawRect(stripe, topLeft = Offset(0f, 0f), size = androidx.compose.ui.geometry.Size(size.width, 12.dp.toPx()))
            drawPath(
                Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width / 2f, size.height * 0.52f)
                    lineTo(size.width, 0f)
                    close()
                },
                color = EasyTodoColors.Paper2.copy(alpha = 0.68f),
            )
            drawLine(EasyTodoColors.PaperBorder, Offset(0f, size.height * 0.52f), Offset(size.width / 2f, size.height), 1f)
            drawLine(EasyTodoColors.PaperBorder, Offset(size.width, size.height * 0.52f), Offset(size.width / 2f, size.height), 1f)
        },
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = androidx.compose.foundation.BorderStroke(1.dp, typeColor.copy(alpha = 0.5f)),
    ) {
        Row(modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 20.dp, bottom = 12.dp), verticalAlignment = Alignment.Top) {
            NotificationStamp(notification.kind.label, typeColor)
            Column(modifier = Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(notification.kind.label, style = MaterialTheme.typography.labelSmall, color = typeColor, modifier = Modifier.weight(1f))
                    if (!notification.isRead) Box(Modifier.size(8.dp).background(typeColor, CircleShape))
                }
                Text(notification.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = EasyTodoColors.Ink)
                Text(notification.occurredAtMillis.formatNotificationTime(), style = MaterialTheme.typography.labelSmall, color = EasyTodoColors.Ink3)
                if (expanded) {
                    Text(notification.message, style = MaterialTheme.typography.bodyMedium, color = EasyTodoColors.Ink2)
                    NotificationActions(notification, onOpenTask, onComplete, onSnooze, onRescan)
                }
            }
        }
    }
}

@Composable
private fun NotificationActions(
    notification: AppNotification,
    onOpenTask: () -> Unit,
    onComplete: () -> Unit,
    onSnooze: () -> Unit,
    onRescan: () -> Unit,
) {
    val actionKind = notification.action?.kind
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (notification.taskId != null && actionKind != NotificationActionKind.OPEN_TASK) TextButton(onClick = onOpenTask) { Text("查看任务") }
        when (actionKind) {
            NotificationActionKind.OPEN_TASK -> TextButton(onClick = onOpenTask) { Text("查看任务") }
            NotificationActionKind.COMPLETE_TASK -> TextButton(onClick = onComplete) { Text("完成任务") }
            NotificationActionKind.RESCAN_REMINDERS -> TextButton(onClick = onRescan) { Text("重新扫描") }
            NotificationActionKind.SNOOZE_TASK -> TextButton(onClick = onSnooze) { Text("推迟15分钟") }
            else -> Unit
        }
        if (notification.kind == NotificationKind.REMINDER && notification.taskId != null && actionKind != NotificationActionKind.SNOOZE_TASK) {
            TextButton(onClick = onSnooze) { Text("推迟15分钟") }
        }
    }
}

@Composable
private fun NotificationStamp(label: String, color: Color) {
    Box(modifier = Modifier.size(52.dp).border(1.dp, color, CircleShape).padding(5.dp), contentAlignment = Alignment.Center) {
        Text(label.take(2), fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

private fun NotificationKind.color(): Color = when (this) {
    NotificationKind.TODO_DUE, NotificationKind.REMINDER -> Color(0xFF2B5A4C)
    NotificationKind.OVERDUE -> Color(0xFFB07522)
    NotificationKind.SOFTWARE_ERROR -> Color(0xFFA32B2B)
    NotificationKind.AI_CONFIGURATION -> Color(0xFF65558C)
    NotificationKind.REMINDER_SCAN -> Color(0xFF4D4740)
    NotificationKind.MILESTONE -> Color(0xFF2F4FA2)
}

private fun Long.formatNotificationTime(): String =
    Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
