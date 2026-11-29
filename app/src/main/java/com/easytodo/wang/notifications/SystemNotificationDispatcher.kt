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
    ): AppNotification? {
        val notification = notificationRepository.publish(
            kind = kind,
            title = title,
            message = message,
            taskId = taskId,
            sourceKey = sourceKey,
            action = action,
        )
        if (notification != null) display(notification)
        return notification
    }

    suspend fun displayPending() {
        notificationRepository.pendingSystemNotifications().forEach { display(it) }
    }

    suspend fun display(notification: AppNotification): Boolean {
        val instant = loadInstantSetting()
        val task = notification.taskId?.let { id ->
            taskRepository.tasks.value.firstOrNull { it.id == id }
        }
        if (notification.taskId != null &&
            !isTaskNotificationCurrent(notification, task, System.currentTimeMillis(), ZoneId.systemDefault())
        ) {
            presenter.cancel(notification)
            notificationRepository.markSystemNotificationPosted(notification.id)
            return false
        }
        val displayed = presenter.post(notification, instant, task)
        if (displayed) {
            notificationRepository.markSystemNotificationPosted(notification.id)
            if (instant) notificationRepository.markRead(notification.id)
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
