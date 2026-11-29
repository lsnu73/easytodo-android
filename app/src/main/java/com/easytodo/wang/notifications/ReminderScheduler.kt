package com.easytodo.wang.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.edit
import com.easytodo.wang.data.TodoTask

internal const val ACTION_REMINDER_ALARM = "com.easytodo.wang.action.REMINDER_ALARM"
internal const val EXTRA_TASK_ID = "com.easytodo.wang.extra.TASK_ID"
internal const val EXTRA_TRIGGER_AT_MILLIS = "com.easytodo.wang.extra.TRIGGER_AT_MILLIS"

internal class ReminderScheduler(context: Context) {
    private val context = context.applicationContext
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun rescheduleAll(tasks: List<TodoTask>, nowMillis: Long = System.currentTimeMillis()) {
        val desired = planReminderAlarms(tasks, nowMillis).associateBy { it.taskId }
        val previousTaskIds = preferences.getStringSet(KEY_TASK_IDS, emptySet()).orEmpty()

        (previousTaskIds - desired.keys).forEach(::cancel)
        desired.forEach { (taskId, alarm) -> schedule(alarm) }

        preferences.edit {
            putStringSet(KEY_TASK_IDS, desired.keys.toSet())
        }
    }

    private fun schedule(alarm: ReminderAlarm) {
        val pendingIntent = alarmPendingIntent(alarm.taskId, alarm.triggerAtMillis)
        val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()
        try {
            if (exactAllowed) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarm.triggerAtMillis, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarm.triggerAtMillis, pendingIntent)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarm.triggerAtMillis, pendingIntent)
        }
    }

    private fun cancel(taskId: String) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_REMINDER_ALARM
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode(taskId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        pendingIntent?.let(alarmManager::cancel)
    }

    private fun alarmPendingIntent(taskId: String, triggerAtMillis: Long): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_REMINDER_ALARM
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_TRIGGER_AT_MILLIS, triggerAtMillis)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode(taskId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun requestCode(taskId: String): Int = "reminder:$taskId".hashCode()

    private companion object {
        const val PREFERENCES_NAME = "reminder_alarms"
        const val KEY_TASK_IDS = "task_ids"
    }
}
