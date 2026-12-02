package com.easytodo.wang.data

import kotlinx.serialization.Serializable

enum class NotificationKind(val label: String) {
    TODO_DUE("待办到期"),
    OVERDUE("待办逾期"),
    REMINDER("任务提醒"),
    SOFTWARE_ERROR("系统错误"),
    AI_CONFIGURATION("AI 配置错误"),
    REMINDER_SCAN("提醒扫描异常"),
    MILESTONE("里程碑"),
    SYNC_OFFLINE("同步离线"),
}

enum class NotificationActionKind {
    OPEN_TASK,
    OPEN_AI_SETTINGS,
    COMPLETE_TASK,
    RESCAN_REMINDERS,
    SNOOZE_TASK,
    OPEN_LOGS,
    OPEN_SYNC_SETTINGS,
}

@Serializable
data class NotificationAction(
    val label: String,
    val kind: NotificationActionKind,
    val payload: String? = null,
)

@Serializable
data class AppNotification(
    val id: String,
    val kind: NotificationKind,
    val title: String,
    val message: String,
    val occurredAtMillis: Long,
    val isRead: Boolean = false,
    val taskId: String? = null,
    val dueAtMillis: Long? = null,
    val sourceKey: String? = null,
    val action: NotificationAction? = null,
    val isDismissed: Boolean = false,
    val systemNotificationPosted: Boolean? = null,
    val systemNotificationSuppressed: Boolean = false,
)
