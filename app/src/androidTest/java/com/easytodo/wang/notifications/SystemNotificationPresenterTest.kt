package com.easytodo.wang.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.easytodo.wang.AppForeground
import com.easytodo.wang.data.AppNotification
import com.easytodo.wang.data.InMemoryNotificationStorage
import com.easytodo.wang.data.InMemorySettingsStorage
import com.easytodo.wang.data.InMemoryTaskStorage
import com.easytodo.wang.data.NotificationKind
import com.easytodo.wang.data.NotificationRepository
import com.easytodo.wang.data.ReminderMode
import com.easytodo.wang.data.ReminderRule
import com.easytodo.wang.data.SettingsRepository
import com.easytodo.wang.data.TaskRepository
import com.easytodo.wang.data.TodoTask
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SystemNotificationPresenterTest {
    @Test
    fun dispatcherPostsOnlyWhenAppIsInBackground() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        SystemNotificationPresenter.ensureChannels(context)
        val notifications = NotificationRepository(InMemoryNotificationStorage())
        val dispatcher = SystemNotificationDispatcher(
            context,
            SettingsRepository(InMemorySettingsStorage()),
            notifications,
            TaskRepository(InMemoryTaskStorage()),
        )
        val notification = notifications.publish(
            NotificationKind.MILESTONE,
            "前后台分流测试",
            "后台才显示系统通知",
            sourceKey = "foreground-gate-test",
        )!!
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val id = notification.sourceKey!!.hashCode()
        AppForeground.isForeground = true
        try {
            assertTrue(!dispatcher.display(notification))
            assertTrue(manager.activeNotifications.none { it.id == id })
            assertTrue(notifications.pendingSystemNotifications().isEmpty())
            AppForeground.isForeground = false
            assertTrue(!dispatcher.display(notification))
            val background = notifications.publish(
                NotificationKind.MILESTONE,
                "后台通知测试",
                "后台产生系统通知",
                sourceKey = "background-post-test",
            )!!
            assertTrue(dispatcher.display(background))
            val backgroundId = background.sourceKey!!.hashCode()
            val deadline = System.currentTimeMillis() + 5_000L
            while (System.currentTimeMillis() < deadline && manager.activeNotifications.none { it.id == backgroundId }) Thread.sleep(25)
            assertTrue(manager.activeNotifications.any { it.id == backgroundId })
            manager.cancel(backgroundId)
        } finally {
            AppForeground.isForeground = false
            manager.cancel(id)
        }
    }

    @Test
    fun forcedTestNotificationPostsInForegroundAndKeepsInAppRecord() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        SystemNotificationPresenter.ensureChannels(context)
        val notifications = NotificationRepository(InMemoryNotificationStorage())
        val settings = SettingsRepository(InMemorySettingsStorage())
        settings.setInstantNotifications(false)
        val dispatcher = SystemNotificationDispatcher(
            context,
            settings,
            notifications,
            TaskRepository(InMemoryTaskStorage()),
        )
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val id = "forced-foreground-test".hashCode()
        AppForeground.isForeground = true
        try {
            val notification = dispatcher.publish(
                NotificationKind.MILESTONE,
                "测试通知",
                "同时显示系统通知和应用内通知",
                sourceKey = "forced-foreground-test",
                forceSystemNotification = true,
            )!!
            val deadline = System.currentTimeMillis() + 5_000L
            while (System.currentTimeMillis() < deadline && manager.activeNotifications.none { it.id == id }) Thread.sleep(25)
            val active = manager.activeNotifications.firstOrNull { it.id == id }
            assertTrue(active != null)
            assertEquals("notifications_immediate", active!!.notification.channelId)
            val stored = notifications.notifications.value.single()
            assertTrue(stored.systemNotificationPosted!!)
            assertFalse(stored.systemNotificationSuppressed)
        } finally {
            AppForeground.isForeground = false
            manager.cancel(id)
        }
    }

    @Test
    fun postsAndCancelsSystemNotification() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            instrumentation.uiAutomation.grantRuntimePermission(
                context.packageName,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        }
        SystemNotificationPresenter.ensureChannels(context)
        val presenter = SystemNotificationPresenter(context)
        val notification = AppNotification(
            id = "notification-id",
            kind = NotificationKind.MILESTONE,
            title = "系统通知测试",
            message = "通知栏已显示测试内容",
            occurredAtMillis = System.currentTimeMillis(),
            sourceKey = "system-notification-test",
        )
        val systemNotificationId = requireNotNull(notification.sourceKey).hashCode()

        val posted = presenter.post(notification, instant = true)

        assertTrue(posted)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val deadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline &&
            manager.activeNotifications.none { it.id == systemNotificationId }
        ) {
            Thread.sleep(25)
        }
        assertEquals(
            1,
            manager.activeNotifications.count { it.id == systemNotificationId },
        )

        presenter.cancel(systemNotificationId)
        val cancelDeadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < cancelDeadline &&
            manager.activeNotifications.any { it.id == systemNotificationId }
        ) {
            Thread.sleep(25)
        }
        assertTrue(manager.activeNotifications.none { it.id == systemNotificationId })
    }

    @Test
    fun reminderNotificationUsesSystemDefaultStyle() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        SystemNotificationPresenter.ensureChannels(context)
        val presenter = SystemNotificationPresenter(context)
        val now = System.currentTimeMillis()
        val task = TodoTask(
            id = "task-reminder",
            title = "测试通知",
            dueAtMillis = now + 60_000L,
            createdAtMillis = now,
            updatedAtMillis = now,
            reminder = ReminderRule(mode = ReminderMode.ON_TIME),
        )
        val notification = AppNotification(
            id = "notification-reminder",
            kind = NotificationKind.REMINDER,
            title = task.title,
            message = "任务提醒",
            occurredAtMillis = now,
            taskId = task.id,
            sourceKey = "reminder:${task.id}:${now + 60_000L}",
        )
        val systemNotificationId = requireNotNull(notification.sourceKey).hashCode()

        val posted = presenter.post(notification, instant = true, task = task)

        assertTrue(posted)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val deadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline &&
            manager.activeNotifications.none { it.id == systemNotificationId }
        ) {
            Thread.sleep(25)
        }
        val active = manager.activeNotifications.firstOrNull { it.id == systemNotificationId }
        assertTrue(active != null)
        val postedNotification = active!!.notification
        assertEquals(task.title, postedNotification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertEquals(listOf("完成任务", "推迟15分钟"), postedNotification.actions.map { it.title.toString() })
        manager.cancel(systemNotificationId)
    }
}
