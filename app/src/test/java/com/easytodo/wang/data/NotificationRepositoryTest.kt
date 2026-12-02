package com.easytodo.wang.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationRepositoryTest {
    @Test
    fun publishDeduplicatesByKindAndSourceKey() = runBlocking {
        var now = 10_000L
        val repository = NotificationRepository(InMemoryNotificationStorage(), { now })

        val first = repository.publish(NotificationKind.OVERDUE, "任务", "已逾期", sourceKey = "task-1")
        val duplicate = repository.publish(NotificationKind.OVERDUE, "任务", "已逾期", sourceKey = "task-1")

        assertEquals(1, repository.notifications.value.size)
        assertFalse(repository.notifications.value.single().isRead)
        assertEquals("task-1", first?.sourceKey)
        assertNull(duplicate)
    }

    @Test
    fun markReadAndMarkAllReadUpdateState() = runBlocking {
        val repository = NotificationRepository(InMemoryNotificationStorage(), { 10_000L })
        repository.publish(NotificationKind.MILESTONE, "一", "第一条")
        repository.publish(NotificationKind.MILESTONE, "二", "第二条")
        val firstId = repository.notifications.value.first().id

        repository.markRead(firstId)
        assertTrue(repository.notifications.value.first { it.id == firstId }.isRead)
        assertEquals(1, repository.notifications.value.count { !it.isRead })

        repository.markAllRead()
        assertTrue(repository.notifications.value.all { it.isRead })
    }

    @Test
    fun markReadLoadsPersistedNotificationsBeforeUpdating() = runBlocking {
        val stored = AppNotification(
            id = "stored",
            kind = NotificationKind.MILESTONE,
            title = "已保存",
            message = "内容",
            occurredAtMillis = 10_000L,
        )
        val storage = InMemoryNotificationStorage(listOf(stored))
        val repository = NotificationRepository(storage, { 10_000L })

        repository.markRead(stored.id)

        assertEquals(1, repository.notifications.value.size)
        assertTrue(repository.notifications.value.single().isRead)
        assertTrue(storage.read().single().isRead)
    }

    @Test
    fun pendingSystemDeliveryCanBeMarkedPosted() = runBlocking {
        val repository = NotificationRepository(InMemoryNotificationStorage(), { 10_000L })
        val notification = repository.publish(NotificationKind.MILESTONE, "一", "第一条", sourceKey = "pending")

        assertEquals(listOf(notification), repository.pendingSystemNotifications())
        assertFalse(requireNotNull(notification).systemNotificationPosted!!)

        repository.markSystemNotificationPosted(requireNotNull(notification).id)

        assertTrue(repository.pendingSystemNotifications().isEmpty())
        assertTrue(repository.notifications.value.single().systemNotificationPosted!!)
    }

    @Test
    fun foregroundSuppressionPreventsLaterSystemDelivery() = runBlocking {
        val storage = InMemoryNotificationStorage()
        val repository = NotificationRepository(storage, { 10_000L })
        val notification = repository.publish(NotificationKind.MILESTONE, "前台", "只显示角标", sourceKey = "foreground")

        repository.markSystemNotificationSuppressed(requireNotNull(notification).id)

        assertTrue(repository.pendingSystemNotifications().isEmpty())
        assertTrue(storage.read().single().systemNotificationSuppressed)
        assertFalse(storage.read().single().systemNotificationPosted!!)
    }

    @Test
    fun deleteAllClearsVisibleNotificationsAndSuppressesTheirSources() = runBlocking {
        val storage = InMemoryNotificationStorage()
        val repository = NotificationRepository(storage, { 10_000L })
        repository.publish(NotificationKind.MILESTONE, "一", "第一条", sourceKey = "one")
        repository.publish(NotificationKind.MILESTONE, "二", "第二条", sourceKey = "two")

        repository.deleteAll()

        assertTrue(repository.notifications.value.isEmpty())
        assertTrue(storage.read().all { it.isDismissed })
        assertNull(repository.publish(NotificationKind.MILESTONE, "一", "第一条", sourceKey = "one"))
        assertTrue(repository.notifications.value.isEmpty())
    }

    @Test
    fun deletingHandledReminderRemovesItAndBlocksSameSourceButAllowsSnoozedInstance() = runBlocking {
        val repository = NotificationRepository(InMemoryNotificationStorage(), { 10_000L })
        val reminder = repository.publish(
            NotificationKind.REMINDER,
            "任务",
            "提醒",
            taskId = "task-1",
            sourceKey = "reminder:task-1:1000",
        )!!

        repository.delete(reminder.id)

        assertTrue(repository.notifications.value.isEmpty())
        assertNull(
            repository.publish(
                NotificationKind.REMINDER,
                "任务",
                "提醒",
                taskId = "task-1",
                sourceKey = "reminder:task-1:1000",
            ),
        )
        val snoozed = repository.publish(
            NotificationKind.REMINDER,
            "任务",
            "提醒",
            taskId = "task-1",
            sourceKey = "reminder:task-1:2000",
        )
        assertTrue(snoozed != null)
        assertEquals(1, repository.notifications.value.size)
    }

    @Test
    fun loadPrunesNotificationsOlderThanSevenDays() = runBlocking {
        val old = AppNotification(
            id = "old",
            kind = NotificationKind.MILESTONE,
            title = "旧通知",
            message = "过期",
            occurredAtMillis = 1L,
        )
        val repository = NotificationRepository(InMemoryNotificationStorage(listOf(old)), { 8L * 24L * 60L * 60L * 1000L })

        repository.load()

        assertTrue(repository.notifications.value.isEmpty())
    }
}
