package com.easytodo.wang

import android.app.Application
import com.easytodo.wang.data.ai.AndroidAiKeyCipher
import com.easytodo.wang.data.ai.AiConfigRepository
import com.easytodo.wang.data.ai.AiTaskGenerator
import com.easytodo.wang.data.ai.JsonAiConfigStorage
import com.easytodo.wang.data.CanvasLayoutStore
import com.easytodo.wang.data.JsonNotificationStorage
import com.easytodo.wang.data.JsonSettingsStorage
import com.easytodo.wang.data.JsonTaskStorage
import com.easytodo.wang.data.NotificationRepository
import com.easytodo.wang.data.SettingsRepository
import com.easytodo.wang.data.TaskRepository
import com.easytodo.wang.data.holiday.HolidayCalendar
import java.io.File

class EasyTodoApplication : Application() {
    val taskRepository: TaskRepository by lazy {
        TaskRepository(
            storage = JsonTaskStorage(File(filesDir, "tasks.json")),
            holidayCalendar = com.easytodo.wang.data.HolidayCalendar { date ->
                holidayCalendar.isWorkday(date)
            },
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
