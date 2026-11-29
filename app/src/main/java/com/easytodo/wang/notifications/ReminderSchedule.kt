package com.easytodo.wang.notifications

import com.easytodo.wang.data.TodoTask

internal data class ReminderAlarm(
    val taskId: String,
    val triggerAtMillis: Long,
)

internal fun planReminderAlarms(tasks: List<TodoTask>, nowMillis: Long): List<ReminderAlarm> =
    tasks.asSequence()
        .filter { !it.isDeleted && !it.isCompleted }
        .mapNotNull { task ->
            val triggerAtMillis = task.nextReminderAtMillis()
            if (triggerAtMillis != null && triggerAtMillis > nowMillis) {
                ReminderAlarm(task.id, triggerAtMillis)
            } else {
                null
            }
        }
        .sortedBy { it.triggerAtMillis }
        .toList()
