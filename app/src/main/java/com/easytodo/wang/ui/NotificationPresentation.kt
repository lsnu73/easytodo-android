package com.easytodo.wang.ui

import androidx.compose.ui.graphics.Color
import com.easytodo.wang.data.NotificationKind

enum class NotificationTone { Red, Amber, Green, Neutral }

data class NotificationPresentation(
    val code: String,
    val stateText: String,
    val tone: NotificationTone,
)

fun notificationPresentation(kind: NotificationKind): NotificationPresentation = when (kind) {
    NotificationKind.OVERDUE -> NotificationPresentation("OVERDUE", "仍未完成", NotificationTone.Red)
    NotificationKind.TODO_DUE -> NotificationPresentation("TODO_DUE", "待完成", NotificationTone.Amber)
    NotificationKind.REMINDER -> NotificationPresentation("REMINDER", "待开始", NotificationTone.Green)
    NotificationKind.SOFTWARE_ERROR -> NotificationPresentation("SOFTWARE_ERROR", "需处理", NotificationTone.Red)
    NotificationKind.AI_CONFIGURATION -> NotificationPresentation("AI_CONFIGURATION", "需处理", NotificationTone.Red)
    NotificationKind.REMINDER_SCAN -> NotificationPresentation("REMINDER_SCAN", "需处理", NotificationTone.Amber)
    NotificationKind.MILESTONE -> NotificationPresentation("MILESTONE", "已完成", NotificationTone.Green)
    NotificationKind.SYNC_OFFLINE -> NotificationPresentation("SYNC_OFFLINE", "已离线", NotificationTone.Red)
}

fun NotificationTone.color(): Color = when (this) {
    NotificationTone.Red -> Color(0xFFB23A2C)
    NotificationTone.Amber -> Color(0xFFA0721A)
    NotificationTone.Green -> Color(0xFF4C5C52)
    NotificationTone.Neutral -> Color(0xFF9A8F81)
}

fun envelopeNumber(index: Int): String = "%02d".format(index + 1)
