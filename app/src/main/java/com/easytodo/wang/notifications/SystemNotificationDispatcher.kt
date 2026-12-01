package com.easytodo.wang.notifications

import android.content.Context
import com.easytodo.wang.data.AppNotification
import com.easytodo.wang.data.NotificationAction
import com.easytodo.wang.data.NotificationKind
import com.easytodo.wang.data.NotificationRepository
import com.easytodo.wang.data.SettingsRepository
import com.easytodo.wang.data.TaskRepository
import java.time.ZoneId
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class SystemNotificationDispatcher(
    context: Context,
    private val settingsRepository: SettingsRepository,
    private val notificationRepository: NotificationRepository,
    private val taskRepository: TaskRepository,
    private val presenter: SystemNotificationPresenter = SystemNotificationPresenter(context),
    private val isAppInForeground: () -> Boolean = { com.easytodo.wang.AppForeground.isForeground },
) {
    private val settingsMutex = Mutex()
    private var settingsLoaded = false

    suspend fun publish(
        kind: NotificationKind,
        title: String,
        message: String,
        taskId: String? = null,
        sourceKey: String? = null,
        action: NotificationAction? = null,
        forceSystemNotification: Boolean = false,
    ): AppNotification? {
        val notification = notificationRepository.publish(
            kind = kind,
            title = title,
            message = message,
            taskId = taskId,
            sourceKey = sourceKey,
            action = action,
        )
        if (notification != null) display(notification, forceSystemNotification)
        return notification
    }

    suspend fun displayPending() {
        notificationRepository.pendingSystemNotifications().forEach { display(it) }
    }

    suspend fun display(notification: AppNotification, forceSystemNotification: Boolean = false): Boolean {
        val current = notificationRepository.notifications.value.firstOrNull { it.id == notification.id } ?: notification
        val reminder = usesSystemPopup(current.kind)
        // 只有提醒类走系统弹窗；其余类型仅保留在应用内通知中心。
        if (!reminder && !forceSystemNotification) {
            if (!current.systemNotificationSuppressed) {
                notificationRepository.markSystemNotificationSuppressed(current.id)
            }
            return false
        }
        if (current.systemNotificationSuppressed && !forceSystemNotification) return false
        if (isAppInForeground() && !forceSystemNotification && !reminder) {
            notificationRepository.markSystemNotificationSuppressed(current.id)
            return false
        }
        val instant = forceSystemNotification || reminder || loadInstantSetting()
        val task = current.taskId?.let { id ->
            taskRepository.tasks.value.firstOrNull { it.id == id }
        }
        if (current.taskId != null &&
            !isTaskNotificationCurrent(current, task, System.currentTimeMillis(), ZoneId.systemDefault())
        ) {
            presenter.cancel(current)
            notificationRepository.markSystemNotificationPosted(current.id)
            return false
        }
        val displayed = presenter.post(current, instant, task)
        if (displayed) {
            notificationRepository.markSystemNotificationPosted(current.id)
            // 提醒类不自动标记已读，未处理时继续留在应用内通知中心。
            if (instant && !reminder) notificationRepository.markRead(current.id)
        }
        return displayed
    }

    private suspend fun loadInstantSetting(): Boolean = settingsMutex.withLock {
        if (!settingsLoaded) {
            settingsRepository.load()
            settingsLoaded = true
        }
        settingsRepository.settings.value.instantNotifications
    }
}
