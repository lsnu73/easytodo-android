package com.easytodo.wang.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.easytodo.wang.EasyTodoApplication
import com.easytodo.wang.data.NotificationAction
import com.easytodo.wang.data.NotificationActionKind
import com.easytodo.wang.data.NotificationKind
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

internal class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_REMINDER_ALARM) return
        val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
        val triggerAtMillis = intent.getLongExtra(EXTRA_TRIGGER_AT_MILLIS, Long.MIN_VALUE)
        if (triggerAtMillis == Long.MIN_VALUE) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val application = context.applicationContext as EasyTodoApplication
                application.taskRepository.load()
                application.notificationRepository.load()
                val task = application.taskRepository.tasks.value.firstOrNull { it.id == taskId }
                val now = System.currentTimeMillis()
                if (task != null && !task.isDeleted && !task.isCompleted &&
                    task.nextReminderAtMillis() == triggerAtMillis &&
                    triggerAtMillis >= now - REMINDER_STALE_MILLIS
                ) {
                    val reminderTime = Instant.ofEpochMilli(triggerAtMillis)
                        .atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                    application.notificationDispatcher.publish(
                        kind = NotificationKind.REMINDER,
                        title = task.title,
                        message = "任务提醒，计划时间 $reminderTime。",
                        taskId = task.id,
                        sourceKey = "reminder:${task.id}:$triggerAtMillis",
                        action = NotificationAction("查看任务", NotificationActionKind.OPEN_TASK, task.id),
                    )
                }
                application.reminderScheduler.rescheduleAll(application.taskRepository.tasks.value, now)
            } catch (_: Exception) {
                ReminderWorker.enqueueNow(context)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val REMINDER_STALE_MILLIS = 24L * 60L * 60L * 1000L
    }
}
