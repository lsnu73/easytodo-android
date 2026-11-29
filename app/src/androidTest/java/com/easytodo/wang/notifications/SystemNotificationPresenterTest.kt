package com.easytodo.wang.notifications

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.easytodo.wang.data.AppNotification
import com.easytodo.wang.data.NotificationKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SystemNotificationPresenterTest {
    @Test
    fun postsAndCancelsSystemNotification() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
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
}
