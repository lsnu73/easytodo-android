package com.easytodo.wang.ui

import com.easytodo.wang.data.InMemoryNotificationStorage
import com.easytodo.wang.data.NotificationKind
import com.easytodo.wang.data.NotificationRepository
import com.easytodo.wang.data.RecurrenceRule
import com.easytodo.wang.data.ReminderMode
import com.easytodo.wang.data.ReminderRule
import com.easytodo.wang.data.TodoTask
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class NotificationViewModelTest {
    private val zoneId = ZoneId.of("UTC")
    private val now = ZonedDateTime.of(2026, 11, 29, 10, 0, 0, 0, zoneId)
        .toInstant().toEpochMilli()

    @Test
    fun reminderIsPublishedOnlyAfterItsCalculatedTime() = runBlocking {
        val repository = NotificationRepository(InMemoryNotificationStorage(), { now })
        val task = task(
            dueAt = now,
            reminder = ReminderRule(mode = ReminderMode.BEFORE_5_MINUTES),
        )

        scanTaskNotifications(listOf(task), now - 6 * 60_000L, repository, zoneId)
        assertTrue(repository.notifications.value.none { it.kind == NotificationKind.REMINDER })

        scanTaskNotifications(listOf(task), now - 4 * 60_000L, repository, zoneId)
        assertEquals(1, repository.notifications.value.count { it.kind == NotificationKind.REMINDER })
    }

    @Test
    fun dueTodayNotificationWaitsForItsDueTime() = runBlocking {
        val repository = NotificationRepository(InMemoryNotificationStorage(), { now })
        val dueLater = now + 2 * 60 * 60_000L
        val task = task(dueLater, ReminderRule(mode = ReminderMode.NONE))

        scanTaskNotifications(listOf(task), now, repository, zoneId)
        assertTrue(repository.notifications.value.none { it.kind == NotificationKind.TODO_DUE })

        scanTaskNotifications(listOf(task), dueLater, repository, zoneId)
        assertEquals(1, repository.notifications.value.count { it.kind == NotificationKind.TODO_DUE })
    }

    @Test
    fun tasksDueOnLaterDatesAreNotAnnouncedToday() = runBlocking {
        val repository = NotificationRepository(InMemoryNotificationStorage(), { now })
        val dueTomorrow = now + 24 * 60 * 60_000L
        val task = task(dueTomorrow, ReminderRule(mode = ReminderMode.NONE))

        scanTaskNotifications(listOf(task), now, repository, zoneId)

        assertTrue(repository.notifications.value.none { it.kind == NotificationKind.TODO_DUE })
    }

    @Test
    fun overdueTasksAreAnnouncedImmediately() = runBlocking {
        val repository = NotificationRepository(InMemoryNotificationStorage(), { now })
        val task = task(now - 24 * 60 * 60_000L, ReminderRule(mode = ReminderMode.NONE))

        scanTaskNotifications(listOf(task), now, repository, zoneId)

        assertEquals(1, repository.notifications.value.count { it.kind == NotificationKind.OVERDUE })
    }

    @Test
    fun repeatedScansDoNotDuplicateTheSameReminderInstance() = runBlocking {
        val repository = NotificationRepository(InMemoryNotificationStorage(), { now })
        val task = task(
            dueAt = now,
            reminder = ReminderRule(mode = ReminderMode.BEFORE_1_HOUR),
        )

        scanTaskNotifications(listOf(task), now, repository, zoneId)
        scanTaskNotifications(listOf(task), now, repository, zoneId)

        assertEquals(1, repository.notifications.value.count { it.kind == NotificationKind.REMINDER })
    }

    @Test
    fun customReminderUsesAmountAndUnit() = runBlocking {
        val repository = NotificationRepository(InMemoryNotificationStorage(), { now })
        val task = task(
            dueAt = now,
            reminder = ReminderRule(
                mode = ReminderMode.CUSTOM,
                customAmount = 1,
                customUnit = com.easytodo.wang.data.ReminderUnit.DAY,
            ),
        )

        scanTaskNotifications(listOf(task), now - 24 * 60 * 60_000L - 1, repository, zoneId)
        assertTrue(repository.notifications.value.none { it.kind == NotificationKind.REMINDER })

        scanTaskNotifications(listOf(task), now - 24 * 60 * 60_000L, repository, zoneId)
        assertEquals(1, repository.notifications.value.count { it.kind == NotificationKind.REMINDER })
    }

    @Test
    fun completedAndDeletedTasksDoNotPublishReminders() = runBlocking {
        val repository = NotificationRepository(InMemoryNotificationStorage(), { now })
        val task = task(now, ReminderRule(mode = ReminderMode.ON_TIME))

        scanTaskNotifications(
            listOf(
                task.copy(id = "completed", completedAtMillis = now - 1),
                task.copy(id = "deleted", deletedAtMillis = now - 1),
            ),
            now,
            repository,
            zoneId,
        )

        assertTrue(repository.notifications.value.none { it.kind == NotificationKind.REMINDER })
    }

    @Test
    fun scanReturnsOnlyNewlyPublishedNotifications() = runBlocking {
        val repository = NotificationRepository(InMemoryNotificationStorage(), { now })
        val task = task(now, ReminderRule(mode = ReminderMode.ON_TIME))

        val first = scanTaskNotifications(listOf(task), now, repository, zoneId)
        val second = scanTaskNotifications(listOf(task), now, repository, zoneId)

        assertEquals(1, first.count { it.kind == NotificationKind.REMINDER })
        assertTrue(second.none { it.kind == NotificationKind.REMINDER })
    }

    @Test
    fun snoozedReminderUsesTheNewTimeAndSourceKey() = runBlocking {
        val repository = NotificationRepository(InMemoryNotificationStorage(), { now })
        val task = task(now, ReminderRule(mode = ReminderMode.ON_TIME))
            .copy(snoozedReminderAtMillis = now + 15 * 60_000L)

        scanTaskNotifications(listOf(task), now + 14 * 60_000L, repository, zoneId)
        assertTrue(repository.notifications.value.none { it.kind == NotificationKind.REMINDER })

        scanTaskNotifications(listOf(task), now + 15 * 60_000L, repository, zoneId)
        val reminder = repository.notifications.value.single { it.kind == NotificationKind.REMINDER }
        assertEquals("reminder:${task.id}:${now + 15 * 60_000L}", reminder.sourceKey)
    }

    @Test
    fun staleRemindersAreNotPublished() = runBlocking {
        val repository = NotificationRepository(InMemoryNotificationStorage(), { now })
        val task = task(now - 25 * 60 * 60_000L, ReminderRule(mode = ReminderMode.ON_TIME))

        scanTaskNotifications(listOf(task), now, repository, zoneId)

        assertTrue(repository.notifications.value.none { it.kind == NotificationKind.REMINDER })
    }

    @Test
    fun nextRecurringInstanceGetsANewReminderSourceKey() = runBlocking {
        val repository = NotificationRepository(InMemoryNotificationStorage(), { now })
        val task = task(
            dueAt = now,
            reminder = ReminderRule(mode = ReminderMode.ON_TIME),
            recurrence = RecurrenceRule.DAILY,
        )
        val nextDay = 24 * 60 * 60 * 1000L

        scanTaskNotifications(listOf(task), now, repository, zoneId)
        scanTaskNotifications(listOf(task.copy(dueAtMillis = now + nextDay)), now + nextDay, repository, zoneId)

        assertEquals(2, repository.notifications.value.count { it.kind == NotificationKind.REMINDER })
    }

    @Test
    fun onTimeReminderPublishesOverdueInsteadOfDueAfterDueTime() = runBlocking {
        val repository = NotificationRepository(InMemoryNotificationStorage(), { now })
        val task = task(now, ReminderRule(mode = ReminderMode.ON_TIME))

        scanTaskNotifications(listOf(task), now, repository, zoneId)

        assertEquals(1, repository.notifications.value.count { it.kind == NotificationKind.OVERDUE })
        assertTrue(repository.notifications.value.none { it.kind == NotificationKind.TODO_DUE })
        assertEquals(1, repository.notifications.value.count { it.kind == NotificationKind.REMINDER })
    }

    @Test
    fun onTimeReminderDoesNotPublishDueBeforeItsDueTime() = runBlocking {
        val repository = NotificationRepository(InMemoryNotificationStorage(), { now })
        val task = task(now + 2 * 60 * 60_000L, ReminderRule(mode = ReminderMode.ON_TIME))

        scanTaskNotifications(listOf(task), now, repository, zoneId)

        assertTrue(repository.notifications.value.none { it.kind == NotificationKind.TODO_DUE })
        assertTrue(repository.notifications.value.none { it.kind == NotificationKind.OVERDUE })
    }

    @Test
    fun onTimeTaskKeepsOnlyOneOverdueNotificationAfterDateRollover() = runBlocking {
        val repository = NotificationRepository(InMemoryNotificationStorage(), { now })
        val task = task(now, ReminderRule(mode = ReminderMode.ON_TIME))

        scanTaskNotifications(listOf(task), now, repository, zoneId)
        scanTaskNotifications(listOf(task), now + 24 * 60 * 60_000L, repository, zoneId)

        assertEquals(1, repository.notifications.value.count { it.kind == NotificationKind.OVERDUE })
        assertTrue(repository.notifications.value.none { it.kind == NotificationKind.TODO_DUE })
    }

    @Test
    fun overdueScanRemovesSupersededDueNotification() = runBlocking {
        val repository = NotificationRepository(InMemoryNotificationStorage(), { now })
        val task = task(now, ReminderRule(mode = ReminderMode.ON_TIME))
        val dueDate = java.time.Instant.ofEpochMilli(now).atZone(zoneId).toLocalDate()
        repository.publish(
            kind = NotificationKind.TODO_DUE,
            title = task.title,
            message = "任务今天到期。",
            taskId = task.id,
            dueAtMillis = now,
            sourceKey = "due:${task.id}:$dueDate",
        )

        scanTaskNotifications(listOf(task), now, repository, zoneId)

        assertTrue(repository.notifications.value.none { it.kind == NotificationKind.TODO_DUE })
        assertEquals(1, repository.notifications.value.count { it.kind == NotificationKind.OVERDUE })
    }

    private fun task(
        dueAt: Long,
        reminder: ReminderRule,
        recurrence: RecurrenceRule = RecurrenceRule.NONE,
    ) = TodoTask(
        id = "task-1",
        title = "测试任务",
        dueAtMillis = dueAt,
        createdAtMillis = dueAt - 1_000L,
        updatedAtMillis = dueAt - 1_000L,
        reminder = reminder,
        recurrence = recurrence,
    )
}
