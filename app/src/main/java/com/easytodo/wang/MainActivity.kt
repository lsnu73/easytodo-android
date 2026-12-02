package com.easytodo.wang

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.easytodo.wang.notifications.ACTION_OPEN_NOTIFICATIONS
import com.easytodo.wang.notifications.ACTION_OPEN_TASK
import com.easytodo.wang.notifications.EXTRA_NOTIFICATION_ID
import com.easytodo.wang.notifications.EXTRA_TASK_ID
import com.easytodo.wang.ui.AiSettingsViewModel
import com.easytodo.wang.ui.EasyTodoApp
import com.easytodo.wang.ui.NotificationViewModel
import com.easytodo.wang.ui.SettingsViewModel
import com.easytodo.wang.ui.SyncViewModel
import com.easytodo.wang.ui.TaskViewModel
import com.easytodo.wang.ui.theme.EasyTodoTheme
import com.easytodo.wang.ui.theme.deskBackground
import com.easytodo.wang.sync.SyncService
import com.easytodo.wang.widget.WidgetUpdater
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val notificationTaskId = mutableStateOf<String?>(null)
    private val notificationCenterRequested = mutableStateOf(false)
    private var notificationViewModel: NotificationViewModel? = null
    private var pendingNotificationReadId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val application = application as EasyTodoApplication
        val repository = application.taskRepository
        val taskViewModel = ViewModelProvider(
            this,
            TaskViewModel.factory(repository, application.aiTaskGenerator),
        )[TaskViewModel::class.java]
        val settingsViewModel = ViewModelProvider(
            this,
            SettingsViewModel.factory(application.settingsRepository),
        )[SettingsViewModel::class.java]
        val aiSettingsViewModel = ViewModelProvider(
            this,
            AiSettingsViewModel.factory(application.aiConfigRepository),
        )[AiSettingsViewModel::class.java]
        val syncViewModel = ViewModelProvider(
            this,
            SyncViewModel.factory(application.syncController),
        )[SyncViewModel::class.java]
        val notificationViewModel = ViewModelProvider(
            this,
            NotificationViewModel.factory(
                repository,
                application.notificationRepository,
                onTasksChanged = { tasks ->
                    application.reminderScheduler.rescheduleAll(tasks)
                    application.cancelStaleTaskNotifications(tasks)
                },
                onNotificationPublished = { notification ->
                    application.notificationDispatcher.display(notification)
                },
                onNotificationsDeleted = application.notificationPresenter::cancelAll,
                onNotificationHandled = application.notificationPresenter::cancel,
            ),
        )[NotificationViewModel::class.java]
        this.notificationViewModel = notificationViewModel
        lifecycleScope.launch {
            repository.load()
            WidgetUpdater.updateAll(this@MainActivity, repository.tasks.value)
            repository.tasks.collect { tasks -> WidgetUpdater.updateAll(this@MainActivity, tasks) }
        }
        handleIntent(intent)
        pendingNotificationReadId?.let { id -> notificationViewModel.markRead(id) }
        pendingNotificationReadId = null

        setContent {
            EasyTodoTheme {
                Box(modifier = Modifier.fillMaxSize().deskBackground()) {
                    EasyTodoApp(
                        taskViewModel,
                        settingsViewModel,
                        aiSettingsViewModel,
                        notificationViewModel,
                        syncViewModel,
                        application.holidayCalendar,
                        application.canvasLayoutStore,
                        notificationTaskId = notificationTaskId.value,
                        onNotificationTaskHandled = {
                            notificationTaskId.value = null
                            clearNotificationIntent()
                        },
                        notificationCenterRequested = notificationCenterRequested.value,
                        onNotificationCenterHandled = {
                            notificationCenterRequested.value = false
                            clearNotificationIntent()
                        },
                        onTestNotification = {
                            lifecycleScope.launch { application.sendTestNotification() }
                        },
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        AppForeground.isForeground = true
        val syncState = (application as EasyTodoApplication).syncController.runtime.value
        if (syncState.enabled && syncState.token.isNotBlank()) {
            SyncService.start(this)
        }
    }

    override fun onStop() {
        AppForeground.isForeground = false
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
        pendingNotificationReadId?.let { id -> notificationViewModel?.markRead(id) }
        pendingNotificationReadId = null
    }

    private fun clearNotificationIntent() {
        setIntent(Intent(Intent.ACTION_MAIN))
    }

    private fun handleIntent(intent: Intent?) {
        val sourceIntent = intent ?: return
        when (sourceIntent.action) {
            ACTION_OPEN_TASK -> {
                notificationCenterRequested.value = false
                notificationTaskId.value = sourceIntent.getStringExtra(EXTRA_TASK_ID)
            }
            ACTION_OPEN_NOTIFICATIONS -> {
                notificationTaskId.value = null
                notificationCenterRequested.value = true
            }
        }
        sourceIntent.getStringExtra(EXTRA_NOTIFICATION_ID)?.let { id ->
            if (notificationViewModel != null) {
                notificationViewModel?.markRead(id)
            } else {
                pendingNotificationReadId = id
            }
        }
    }
}
