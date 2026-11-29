package com.easytodo.wang.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.easytodo.wang.EasyTodoApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

internal class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != ACTION_COMPLETE_TASK && action != ACTION_SNOOZE_TASK) return
        val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
        val notificationId = intent.getStringExtra(EXTRA_NOTIFICATION_ID)
        val systemNotificationId = intent.getIntExtra(EXTRA_SYSTEM_NOTIFICATION_ID, 0)
        val snoozeMinutes = intent.getIntExtra(EXTRA_SNOOZE_MINUTES, 15)
        val expectedDueAtMillis = intent.getLongExtra(EXTRA_EXPECTED_DUE_AT_MILLIS, Long.MIN_VALUE)
        val expectedReminderAtMillis = intent.getLongExtra(EXTRA_EXPECTED_REMINDER_AT_MILLIS, Long.MIN_VALUE)

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val application = context.applicationContext as EasyTodoApplication
                application.taskRepository.load()
                when (action) {
                    ACTION_COMPLETE_TASK -> {
                        if (expectedDueAtMillis != Long.MIN_VALUE) {
                            application.taskRepository.completeTaskIfDueAt(taskId, expectedDueAtMillis)
                        }
                    }
                    ACTION_SNOOZE_TASK -> {
                        if (expectedReminderAtMillis != Long.MIN_VALUE) {
                            application.taskRepository.snoozeReminderIfCurrent(
                                taskId,
                                expectedReminderAtMillis,
                                snoozeMinutes,
                            )
                        }
                    }
                }
                application.notificationRepository.load()
                notificationId?.let { id -> application.notificationRepository.markRead(id) }
                application.notificationPresenter.cancel(systemNotificationId)
                application.cancelStaleTaskNotifications(application.taskRepository.tasks.value)
                application.reminderScheduler.rescheduleAll(application.taskRepository.tasks.value)
            } catch (_: Exception) {
                Unit
            } finally {
                pendingResult.finish()
            }
        }
    }
}
