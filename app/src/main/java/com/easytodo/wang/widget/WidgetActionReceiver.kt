package com.easytodo.wang.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.easytodo.wang.EasyTodoApplication
import com.easytodo.wang.notifications.EXTRA_TASK_ID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_REFRESH,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> refresh(context)

            ACTION_COMPLETE_TASK -> completeTask(context, intent)
            else -> Unit
        }
    }

    private fun refresh(context: Context) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                WidgetUpdater.refreshFromStorage(context)
            } catch (_: Exception) {
                Unit
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun completeTask(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
        val expectedDueAtMillis = intent.getLongExtra(EXTRA_EXPECTED_DUE_AT_MILLIS, Long.MIN_VALUE)
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val application = context.applicationContext as EasyTodoApplication
                application.taskRepository.load()
                if (expectedDueAtMillis != Long.MIN_VALUE) {
                    application.taskRepository.completeTaskIfDueAt(taskId, expectedDueAtMillis)
                }
                val tasks = application.taskRepository.tasks.value
                application.notificationRepository.load()
                application.cancelStaleTaskNotifications(tasks)
                application.reminderScheduler.rescheduleAll(tasks)
                WidgetUpdater.updateAll(context, tasks)
            } catch (_: Exception) {
                Unit
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        internal const val ACTION_REFRESH = "com.easytodo.wang.widget.action.REFRESH"
        internal const val ACTION_COMPLETE_TASK = "com.easytodo.wang.widget.action.COMPLETE_TASK"
        internal const val EXTRA_EXPECTED_DUE_AT_MILLIS =
            "com.easytodo.wang.widget.extra.EXPECTED_DUE_AT_MILLIS"
    }
}
