package com.easytodo.wang.notifications

import com.easytodo.wang.data.AppNotification
import com.easytodo.wang.data.NotificationKind
import com.easytodo.wang.data.TodoTask
import java.time.Instant
import java.time.ZoneId

internal fun isTaskNotificationCurrent(
    notification: AppNotification,
    task: TodoTask?,
    nowMillis: Long,
    zoneId: ZoneId,
): Boolean {
    if (task == null || task.isDeleted || task.isCompleted) return false
    val dueAtMillis = task.dueAtMillis ?: return false
    val dueDate = Instant.ofEpochMilli(dueAtMillis).atZone(zoneId).toLocalDate()
    val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
    val expectedSourceKey = when (notification.kind) {
        NotificationKind.REMINDER -> "reminder:${task.id}:${task.nextReminderAtMillis()}"
        NotificationKind.TODO_DUE -> "due:${task.id}:$dueDate"
        NotificationKind.OVERDUE -> "overdue:${task.id}:$dueDate"
        else -> return true
    }
    if (notification.sourceKey != expectedSourceKey) return false
    return when (notification.kind) {
        NotificationKind.TODO_DUE -> dueDate == today
        NotificationKind.OVERDUE -> dueDate.isBefore(today)
        else -> true
    }
}
