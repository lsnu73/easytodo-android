package com.easytodo.wang

import android.app.Application
import com.easytodo.wang.data.JsonNotificationStorage
import com.easytodo.wang.data.JsonSettingsStorage
import com.easytodo.wang.data.JsonTaskStorage
import com.easytodo.wang.data.NotificationRepository
import com.easytodo.wang.data.SettingsRepository
import com.easytodo.wang.data.TaskRepository
import java.io.File

class EasyTodoApplication : Application() {
    val taskRepository: TaskRepository by lazy {
        TaskRepository(JsonTaskStorage(File(filesDir, "tasks.json")))
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(JsonSettingsStorage(File(filesDir, "settings.json")))
    }

    val notificationRepository: NotificationRepository by lazy {
        NotificationRepository(JsonNotificationStorage(File(filesDir, "notifications.json")))
    }
}
