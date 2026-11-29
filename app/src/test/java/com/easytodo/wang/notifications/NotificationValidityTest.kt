package com.easytodo.wang.notifications

import com.easytodo.wang.data.AppNotification
import com.easytodo.wang.data.NotificationKind
import com.easytodo.wang.data.ReminderMode
import com.easytodo.wang.data.ReminderRule
import com.easytodo.wang.data.TodoTask
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationValidityTest {
    private val zoneId = ZoneId.of("Asia/Shanghai")
    private val now = LocalDate.of(2026, 11, 29).atTime(12, 0).atZone(zoneId).toInstant().toEpochMilli()

    @Test
    fun reminderStaysCurrentUntilTaskInstanceChanges() {
        val task = task(dueAt = now + 60_000L)
        val notification = notification(NotificationKind.REMINDER, task, requireNotNull(task.nextReminderAtMillis()))

        assertTrue(isTaskNotificationCurrent(notification, task, now, zoneId))
        assertFalse(
            isTaskNotificationCurrent(
                notification,
                task.copy(snoozedReminderAtMillis = now + 15 * 60_000L),
                now,
                zoneId,
            ),
        )
    }

    @Test
    fun completedDeletedAndMissingTasksInvalidateNotifications() {
        val task = task(dueAt = now + 60_000L)
        val notification = notification(NotificationKind.TODO_DUE, task, now)

        assertFalse(isTaskNotificationCurrent(notification, task.copy(completedAtMillis = now), now, zoneId))
        assertFalse(isTaskNotificationCurrent(notification, task.copy(deletedAtMillis = now), now, zoneId))
        assertFalse(isTaskNotificationCurrent(notification, null, now, zoneId))
    }

    @Test
    fun dueAndOverdueNotificationsFollowTheTaskDate() {
        val task = task(dueAt = now + 60_000L)
        val due = notification(NotificationKind.TODO_DUE, task, now)
        val overdue = notification(NotificationKind.OVERDUE, task, now)

        assertTrue(isTaskNotificationCurrent(due, task, now, zoneId))
        assertFalse(isTaskNotificationCurrent(overdue, task, now, zoneId))
        assertFalse(isTaskNotificationCurrent(due, task.copy(dueAtMillis = now + 24 * 60 * 60_000L), now, zoneId))
    }

    private fun task(dueAt: Long): TodoTask = TodoTask(
        id = "task-1",
        title = "任务",
        dueAtMillis = dueAt,
        createdAtMillis = now,
        updatedAtMillis = now,
        reminder = ReminderRule(mode = ReminderMode.BEFORE_5_MINUTES),
    )

    private fun notification(kind: NotificationKind, task: TodoTask, reminderAt: Long): AppNotification {
        val dueDate = java.time.Instant.ofEpochMilli(task.requireNotNullDueAt()).atZone(zoneId).toLocalDate()
        val sourceKey = when (kind) {
            NotificationKind.REMINDER -> "reminder:${task.id}:$reminderAt"
            NotificationKind.TODO_DUE -> "due:${task.id}:$dueDate"
            NotificationKind.OVERDUE -> "overdue:${task.id}:$dueDate"
            else -> null
        }
        return AppNotification(
            id = "notification-1",
            kind = kind,
            title = task.title,
            message = "内容",
            occurredAtMillis = now,
            taskId = task.id,
            sourceKey = sourceKey,
        )
    }

    private fun TodoTask.requireNotNullDueAt(): Long = requireNotNull(dueAtMillis)
}
