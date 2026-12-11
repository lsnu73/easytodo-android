package com.easytodo.wang.notifications

import com.easytodo.wang.data.AppNotification
import com.easytodo.wang.data.NotificationKind
import com.easytodo.wang.data.ReminderMode
import com.easytodo.wang.data.TodoTask
import java.time.Instant
import java.time.ZoneId

/**
 * 任务当前应发布的到期类通知：准时提醒的任务到点后只发布“待办逾期”，
 * 其他提醒规则在到期当天发布“待办到期”、之后发布“待办逾期”。
 */
internal fun dueNotificationKind(
    task: TodoTask,
    nowMillis: Long,
    zoneId: ZoneId,
    requireReached: Boolean = false,
): NotificationKind? {
    val dueAtMillis = task.dueAtMillis ?: return null
    if (requireReached && dueAtMillis > nowMillis) return null
    val dueDate = Instant.ofEpochMilli(dueAtMillis).atZone(zoneId).toLocalDate()
    val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
    if (dueDate.isAfter(today)) return null
    return if (dueDate == today && task.reminder.mode != ReminderMode.ON_TIME) {
        NotificationKind.TODO_DUE
    } else {
        NotificationKind.OVERDUE
    }
}

internal fun isTaskNotificationCurrent(
    notification: AppNotification,
    task: TodoTask?,
    nowMillis: Long,
    zoneId: ZoneId,
): Boolean {
    if (task == null || task.isDeleted || task.isCompleted) return false
    val dueAtMillis = task.dueAtMillis ?: return false
    val dueDate = Instant.ofEpochMilli(dueAtMillis).atZone(zoneId).toLocalDate()
    val expectedSourceKey = when (notification.kind) {
        NotificationKind.REMINDER -> "reminder:${task.id}:${task.nextReminderAtMillis()}"
        NotificationKind.TODO_DUE, NotificationKind.OVERDUE -> {
            if (dueNotificationKind(task, nowMillis, zoneId) != notification.kind) return false
            val prefix = if (notification.kind == NotificationKind.TODO_DUE) "due" else "overdue"
            "$prefix:${task.id}:$dueDate"
        }
        else -> return true
    }
    return notification.sourceKey == expectedSourceKey
}

internal fun staleTaskNotifications(
    notifications: List<AppNotification>,
    tasks: List<TodoTask>,
    nowMillis: Long,
    zoneId: ZoneId,
): List<AppNotification> = notifications.filter { notification ->
    val taskId = notification.taskId ?: return@filter false
    val task = tasks.firstOrNull { it.id == taskId }
    !isTaskNotificationCurrent(notification, task, nowMillis, zoneId)
}
