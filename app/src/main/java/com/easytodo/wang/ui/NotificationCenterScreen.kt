package com.easytodo.wang.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.easytodo.wang.data.AppNotification
import com.easytodo.wang.data.NotificationActionKind
import com.easytodo.wang.data.NotificationKind
import com.easytodo.wang.ui.theme.EasyTodoColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val ContentPaper = Color(0xFFF5F2EC)
private val CardBg = Color(0xFFFFFDF9)
private val InkC = Color(0xFF211D19)
private val Ink2C = Color(0xFF574E45)
private val Ink3C = Color(0xFF9A8F81)
private val LineC = Color(0xFFE4DDD1)
private val Line2C = Color(0xFFCFC6B6)
private val AirmailRed = Color(0xFFB23A2C)
private val AirmailBlue = Color(0xFF2F4266)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationCenterScreen(
    viewModel: NotificationViewModel,
    onDismiss: () -> Unit,
    onOpenTask: (String) -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenSyncSettings: () -> Unit = {},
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
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).background(ContentPaper),
        ) {
            Text(
                "通知中心",
                style = MaterialTheme.typography.headlineSmall,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Black,
                letterSpacing = 3.sp,
                color = EasyTodoColors.Brass,
                modifier = Modifier.padding(start = 22.dp, top = 14.dp, bottom = 2.dp),
            )
            Subbar(unreadCount = unreadCount)
            Filters(
                totalCount = state.totalCount,
                unreadCount = unreadCount,
                onlyUnread = state.onlyUnread,
                onFilterAll = { viewModel.setOnlyUnread(false) },
                onFilterUnread = { viewModel.setOnlyUnread(true) },
                onMarkAllRead = viewModel::markAllRead,
                onClearAll = viewModel::deleteAll,
            )
            if (notifications.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (query.isNotBlank()) "没有匹配的通知" else if (state.onlyUnread) "没有未读通知" else "暂无通知",
                        fontFamily = FontFamily.Serif,
                        color = Ink2C,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(notifications, key = { _, item -> item.id }) { index, notification ->
                        NotificationEnvelope(
                            notification = notification,
                            number = envelopeNumber(index),
                            onToggle = { if (!notification.isRead) viewModel.markRead(notification.id) },
                            onComplete = { notification.taskId?.let { viewModel.completeTask(it, notification) } },
                            onDelete = { viewModel.deleteWithTask(notification) },
                            onOpenSyncSettings = onOpenSyncSettings,
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(Modifier.weight(1f).height(1.dp).background(LineC))
                            MonoText("END OF LIST · ${notifications.size} 封", Ink3C, 9.sp, 3.sp)
                            Box(Modifier.weight(1f).height(1.dp).background(LineC))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Subbar(unreadCount: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MonoText("近 7 天", Ink3C, 10.5.sp, 1.5.sp)
        SubDot()
        MonoText("仅本机", Ink3C, 10.5.sp, 1.5.sp)
        SubDot()
        MonoText(
            if (unreadCount > 0) "$unreadCount 条未读" else "全部已读",
            InkC, 10.5.sp, 1.5.sp, FontWeight.Bold,
        )
        Spacer(Modifier.weight(1f))
        AirmailStripe(Modifier.size(width = 46.dp, height = 8.dp))
    }
}

@Composable
private fun SubDot() {
    Box(Modifier.padding(horizontal = 8.dp).size(3.dp).background(Line2C, CircleShape))
}

@Composable
private fun Filters(
    totalCount: Int,
    unreadCount: Int,
    onlyUnread: Boolean,
    onFilterAll: () -> Unit,
    onFilterUnread: () -> Unit,
    onMarkAllRead: () -> Unit,
    onClearAll: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            TabButton(selected = !onlyUnread, label = "全部 $totalCount", onClick = onFilterAll)
            TabButton(selected = onlyUnread, label = "未读 $unreadCount", onClick = onFilterUnread)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LinkAction("全部已读", enabled = unreadCount > 0, onClick = onMarkAllRead)
            LinkAction("清空通知", enabled = totalCount > 0, onClick = onClearAll)
        }
    }
}

@Composable
private fun TabButton(selected: Boolean, label: String, onClick: () -> Unit) {
    val bg = if (selected) InkC else Color.Transparent
    val fg = if (selected) Color(0xFFF7F3EC) else Ink2C
    val borderColor = if (selected) InkC else Line2C
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(2.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(2.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        MonoText(label, fg, 11.5.sp, 1.4.sp, if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun LinkAction(label: String, enabled: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        fontFamily = FontFamily.Monospace,
        fontSize = 10.5.sp,
        letterSpacing = 1.2.sp,
        color = if (enabled) Ink3C else Ink3C.copy(alpha = 0.4f),
        modifier = Modifier
            .clip(RoundedCornerShape(2.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 4.dp),
    )
}

@Composable
private fun NotificationEnvelope(
    notification: AppNotification,
    number: String,
    onToggle: () -> Unit,
    onComplete: () -> Unit,
    onDelete: () -> Unit,
    onOpenSyncSettings: () -> Unit,
) {
    var expanded by remember(notification.id) { mutableStateOf(notification.kind == NotificationKind.SYNC_OFFLINE) }
    val presentation = notificationPresentation(notification.kind)
    val tone = presentation.tone.color()
    val unread = !notification.isRead

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(2.dp))
            .background(CardBg)
            .border(1.dp, LineC, RoundedCornerShape(2.dp))
            .clickable {
                expanded = !expanded
                onToggle()
            },
    ) {
        AirmailStripe(Modifier.fillMaxWidth().height(4.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.width(3.dp).fillMaxHeight().background(tone))
            Column(
                modifier = Modifier.weight(1f).padding(start = 18.dp, end = 16.dp, top = 14.dp, bottom = 15.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(5.dp).background(
                            if (unread) tone else Line2C,
                            CircleShape,
                        ),
                    )
                    Spacer(Modifier.width(7.dp))
                    MonoText("${presentation.code} / $number", Ink3C, 9.5.sp, 2.2.sp)
                    if (unread) {
                        Spacer(Modifier.width(7.dp))
                        MonoText("NEW", AirmailRed, 8.5.sp, 2.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    MonoText(notification.occurredAtMillis.formatNotificationTime(), Ink3C, 11.sp, 0.6.sp)
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        notification.kind.label,
                        fontFamily = FontFamily.Serif,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.3.sp,
                        color = InkC,
                    )
                    Spacer(Modifier.width(9.dp))
                    MonoText(presentation.stateText, tone, 10.sp, 1.8.sp)
                }
                AnimatedVisibility(
                    visible = expanded,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Column {
                        Box(Modifier.fillMaxWidth().padding(top = 15.dp, bottom = 13.dp).height(1.dp).background(LineC))
                        Text(
                            text = remember(notification) {
                                buildAnnotatedString {
                                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = InkC, background = AirmailRed.copy(alpha = 0.16f))) {
                                        append(notification.title)
                                    }
                                    append(" ")
                                    withStyle(SpanStyle(color = Ink2C)) {
                                        append(notification.message)
                                    }
                                }
                            },
                            fontFamily = FontFamily.Serif,
                            fontSize = 15.sp,
                            lineHeight = 27.sp,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MonoText(
                                notification.dueAtMillis?.let { "截止 ${it.formatNotificationDue()}" } ?: "记录 ${notification.occurredAtMillis.formatNotificationTime()}",
                                Ink3C, 10.sp, 1.2.sp,
                            )
                            MonoText("  ·  ", Ink3C.copy(alpha = 0.5f), 10.sp, 1.2.sp)
                            Box(Modifier.size(5.dp).background(tone, CircleShape))
                            Spacer(Modifier.width(6.dp))
                            MonoText(presentation.stateText, tone, 10.sp, 1.4.sp)
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            if (notification.taskId != null) {
                                ActionButton(
                                    label = "完成代办",
                                    code = "DONE",
                                    primary = true,
                                    modifier = Modifier.weight(1.25f),
                                    onClick = onComplete,
                                )
                            }
                            if (notification.action?.kind == NotificationActionKind.OPEN_SYNC_SETTINGS) {
                                ActionButton(
                                    label = "同步设置",
                                    code = "SYNC",
                                    primary = true,
                                    modifier = Modifier.weight(1f),
                                    onClick = onOpenSyncSettings,
                                )
                            }
                            ActionButton(
                                label = "删除",
                                code = "DELETE",
                                primary = false,
                                modifier = Modifier.weight(1f),
                                onClick = onDelete,
                            )
                        }
                        Spacer(Modifier.height(13.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            MonoText("点击收起 · COLLAPSE", Ink3C.copy(alpha = 0.85f), 8.5.sp, 2.6.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionButton(
    label: String,
    code: String,
    primary: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bg = if (primary) InkC else CardBg
    val borderColor = if (primary) InkC else Line2C
    val fg = if (primary) Color(0xFFF7F3EC) else Ink2C
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(2.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(label, fontFamily = FontFamily.Serif, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp, color = fg)
        Spacer(Modifier.width(7.dp))
        MonoText(code, fg.copy(alpha = 0.55f), 8.sp, 2.2.sp)
    }
}

@Composable
private fun AirmailStripe(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val seg = 12.dp.toPx()
        val stroke = 3.dp.toPx()
        var x = 0f
        var i = 0
        while (x < size.width + seg) {
            drawLine(
                color = if (i % 2 == 0) AirmailRed else AirmailBlue,
                start = Offset(x, size.height),
                end = Offset(x + seg, 0f),
                strokeWidth = stroke,
            )
            x += seg
            i++
        }
    }
}

@Composable
private fun MonoText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    letterSpacing: TextUnit,
    fontWeight: FontWeight = FontWeight.Normal,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier,
        fontFamily = FontFamily.Monospace,
        fontSize = fontSize,
        letterSpacing = letterSpacing,
        fontWeight = fontWeight,
        color = color,
    )
}

private fun Long.formatNotificationTime(): String =
    Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))

private fun Long.formatNotificationDue(): String =
    Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MM-dd EEE HH:mm"))
