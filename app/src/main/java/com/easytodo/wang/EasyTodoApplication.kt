package com.easytodo.wang

import android.app.Application
import com.easytodo.wang.data.ai.AndroidAiKeyCipher
import com.easytodo.wang.data.ai.AiConfigRepository
import com.easytodo.wang.data.ai.AiTaskGenerator
import com.easytodo.wang.data.ai.JsonAiConfigStorage
import com.easytodo.wang.data.CanvasLayoutStore
import com.easytodo.wang.data.JsonNotificationStorage
import com.easytodo.wang.data.JsonSettingsStorage
import com.easytodo.wang.data.JsonTaskOutboxStore
import com.easytodo.wang.data.JsonTaskStorage
import com.easytodo.wang.data.NotificationKind
import com.easytodo.wang.data.NotificationRepository
import com.easytodo.wang.data.SettingsRepository
import com.easytodo.wang.data.TaskRepository
import com.easytodo.wang.data.TodoTask
import com.easytodo.wang.data.holiday.HolidayCalendar
import com.easytodo.wang.notifications.ReminderScheduler
import com.easytodo.wang.notifications.ReminderWorker
import com.easytodo.wang.notifications.SystemNotificationDispatcher
import com.easytodo.wang.notifications.SystemNotificationPresenter
import com.easytodo.wang.notifications.staleTaskNotifications
import com.easytodo.wang.sync.JsonSyncStateStore
import com.easytodo.wang.sync.SyncClientController
import com.easytodo.wang.ui.scanTaskNotifications
import java.io.File
import java.time.ZoneId

class EasyTodoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        SystemNotificationPresenter.ensureChannels(this)
        ReminderWorker.enqueuePeriodic(this)
        ReminderWorker.enqueueNow(this)
    }

    val taskRepository: TaskRepository by lazy {
        TaskRepository(
            storage = JsonTaskStorage(File(filesDir, "tasks.json")),
            holidayCalendar = com.easytodo.wang.data.HolidayCalendar { date ->
                holidayCalendar.isWorkday(date)
            },
            outbox = JsonTaskOutboxStore(File(filesDir, "sync-outbox.json")),
        )
    }

    val canvasLayoutStore: CanvasLayoutStore by lazy {
        CanvasLayoutStore(File(filesDir, "canvas-layout.json"))
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(JsonSettingsStorage(File(filesDir, "settings.json")))
    }

    val notificationRepository: NotificationRepository by lazy {
        NotificationRepository(JsonNotificationStorage(File(filesDir, "notifications.json")))
    }

    internal val notificationPresenter: SystemNotificationPresenter by lazy {
        SystemNotificationPresenter(this)
    }

    internal val reminderScheduler: ReminderScheduler by lazy {
        ReminderScheduler(this)
    }

    val syncController: SyncClientController by lazy {
        SyncClientController(
            context = this,
            taskRepository = taskRepository,
            stateStore = JsonSyncStateStore(File(filesDir, "sync-state.json")),
        )
    }

    internal val notificationDispatcher: SystemNotificationDispatcher by lazy {
        SystemNotificationDispatcher(
            context = this,
            settingsRepository = settingsRepository,
            notificationRepository = notificationRepository,
            taskRepository = taskRepository,
            presenter = notificationPresenter,
        )
    }

    suspend fun refreshNotificationsAndReminders() {
        taskRepository.load()
        notificationRepository.load()
        settingsRepository.load()
        reminderScheduler.rescheduleAll(taskRepository.tasks.value)
        scanTaskNotifications(
            tasks = taskRepository.tasks.value,
            now = System.currentTimeMillis(),
            notificationRepository = notificationRepository,
            zoneId = ZoneId.systemDefault(),
        )
        notificationDispatcher.displayPending()
        notificationRepository.pruneExpired()
    }

    suspend fun cancelStaleTaskNotifications(tasks: List<TodoTask>) {
        val now = System.currentTimeMillis()
        val zoneId = ZoneId.systemDefault()
        staleTaskNotifications(notificationRepository.notifications.value, tasks, now, zoneId)
            .forEach { notification ->
                notificationPresenter.cancel(notification)
                if (notification.kind == NotificationKind.REMINDER) {
                    // 提醒已被处理（完成/延期/删除）时从应用内通知中心移除；未处理的提醒仍保留。
                    notificationRepository.delete(notification.id)
                } else if (notification.systemNotificationPosted == false) {
                    notificationRepository.markSystemNotificationPosted(notification.id)
                }
            }
    }

    suspend fun sendTestNotification() {
        notificationRepository.load()
        notificationDispatcher.publish(
            kind = NotificationKind.MILESTONE,
            title = "测试通知",
            message = "系统通知与应用内通知均已发送。点击可打开通知中心。",
            sourceKey = "test:${System.currentTimeMillis()}",
            forceSystemNotification = true,
        )
    }

    val aiConfigRepository: AiConfigRepository by lazy {
        AiConfigRepository(JsonAiConfigStorage(File(filesDir, "providers.json")), AndroidAiKeyCipher())
    }

    val aiTaskGenerator: AiTaskGenerator by lazy {
        AiTaskGenerator(aiConfigRepository, taskRepository)
    }

    val holidayCalendar: HolidayCalendar by lazy {
        HolidayCalendar(File(filesDir, HolidayCalendar.CACHE_FILE_NAME))
    }
}
