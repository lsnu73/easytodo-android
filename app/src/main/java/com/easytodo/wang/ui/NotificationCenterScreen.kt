package com.easytodo.wang.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.easytodo.wang.data.AppNotification
import com.easytodo.wang.data.NotificationActionKind
import com.easytodo.wang.data.NotificationKind
import com.easytodo.wang.ui.theme.DeskTopBar
import com.easytodo.wang.ui.theme.EasyTodoColors
import com.easytodo.wang.ui.theme.PaperHeader
import com.easytodo.wang.ui.theme.PaperSheet
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationCenterScreen(
    viewModel: NotificationViewModel,
    onDismiss: () -> Unit,
    onOpenTask: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    val unreadCount by viewModel.unreadCount.collectAsState()

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            DeskTopBar(
                title = "通知中心",
                actions = {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = EasyTodoColors.BrassLight,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        PaperSheet(
            modifier = Modifier
                .padding(innerPadding)
                .padding(12.dp)
                .fillMaxSize(),
        ) {
            PaperHeader(title = "航空信封", count = "未读 $unreadCount")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 64.dp, end = 12.dp, top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = !state.onlyUnread,
                    onClick = { viewModel.setOnlyUnread(false) },
                    label = { Text("全部 ${state.totalCount}") },
                )
                FilterChip(
                    selected = state.onlyUnread,
                    onClick = { viewModel.setOnlyUnread(true) },
                    label = { Text("未读 $unreadCount") },
                )
                Box(modifier = Modifier.weight(1f))
                TextButton(
                    enabled = unreadCount > 0,
                    onClick = viewModel::markAllRead,
                ) { Text("全部已读") }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 64.dp, end = 12.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    enabled = state.totalCount > 0,
                    onClick = viewModel::deleteAll,
                ) { Text("清空通知") }
            }
            if (state.notifications.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (state.onlyUnread) "没有未读通知" else "暂无通知",
                        style = MaterialTheme.typography.bodyLarge,
                        color = EasyTodoColors.Ink2,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 64.dp, end = 12.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.notifications.size, key = { state.notifications[it].id }) { index ->
                        val notification = state.notifications[index]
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
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (notification.isRead) EasyTodoColors.Paper2 else EasyTodoColors.Paper,
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (notification.isRead) EasyTodoColors.PaperBorder else typeColor.copy(alpha = 0.45f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            NotificationStamp(notification.kind.label, typeColor)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = notification.kind.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = typeColor,
                        modifier = Modifier.weight(1f),
                    )
                    if (!notification.isRead) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .background(typeColor, CircleShape),
                        )
                    }
                }
                Text(
                    text = notification.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = EasyTodoColors.Ink,
                )
                Text(
                    text = notification.occurredAtMillis.formatNotificationTime(),
                    style = MaterialTheme.typography.labelSmall,
                    color = EasyTodoColors.Ink3,
                )
                if (expanded) {
                    Text(
                        text = notification.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = EasyTodoColors.Ink2,
                    )
                    NotificationActions(
                        notification = notification,
                        onOpenTask = onOpenTask,
                        onComplete = onComplete,
                        onSnooze = onSnooze,
                        onRescan = onRescan,
                    )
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (notification.taskId != null && actionKind != NotificationActionKind.OPEN_TASK) {
            TextButton(onClick = onOpenTask) { Text("查看任务") }
        }
        when (actionKind) {
            NotificationActionKind.OPEN_TASK -> TextButton(onClick = onOpenTask) { Text("查看任务") }
            NotificationActionKind.COMPLETE_TASK -> TextButton(onClick = onComplete) { Text("完成任务") }
            NotificationActionKind.RESCAN_REMINDERS -> TextButton(onClick = onRescan) { Text("重新扫描") }
            NotificationActionKind.SNOOZE_TASK -> TextButton(onClick = onSnooze) { Text("推迟15分钟") }
            else -> Unit
        }
        if (notification.kind == NotificationKind.REMINDER && notification.taskId != null &&
            actionKind != NotificationActionKind.SNOOZE_TASK
        ) {
            TextButton(onClick = onSnooze) { Text("推迟15分钟") }
        }
    }
}

@Composable
private fun NotificationStamp(label: String, color: Color) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .border(1.dp, color, CircleShape)
            .padding(5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label.take(2),
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelMedium,
            color = color,
        )
    }
}

private fun NotificationKind.color(): Color = when (this) {
    NotificationKind.TODO_DUE -> Color(0xFF2B5A4C)
    NotificationKind.OVERDUE -> Color(0xFFB07522)
    NotificationKind.REMINDER -> Color(0xFF2B5A4C)
    NotificationKind.SOFTWARE_ERROR -> Color(0xFFA32B2B)
    NotificationKind.AI_CONFIGURATION -> Color(0xFF65558C)
    NotificationKind.REMINDER_SCAN -> Color(0xFF4D4740)
    NotificationKind.MILESTONE -> Color(0xFF2F4FA2)
}

private fun Long.formatNotificationTime(): String =
    Instant.ofEpochMilli(this)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
