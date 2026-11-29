package com.easytodo.wang.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationRepositoryTest {
    @Test
    fun publishDeduplicatesByKindAndSourceKey() = runBlocking {
        var now = 10_000L
        val repository = NotificationRepository(InMemoryNotificationStorage(), { now })

        repository.publish(NotificationKind.OVERDUE, "任务", "已逾期", sourceKey = "task-1")
        repository.publish(NotificationKind.OVERDUE, "任务", "已逾期", sourceKey = "task-1")

        assertEquals(1, repository.notifications.value.size)
        assertFalse(repository.notifications.value.single().isRead)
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
