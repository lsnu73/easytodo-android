package com.easytodo.wang.data

import kotlinx.serialization.Serializable

@Serializable
enum class ReminderMode {
    NONE,
    ON_TIME,
    BEFORE_5_MINUTES,
    BEFORE_1_HOUR,
    BEFORE_1_DAY,
    CUSTOM,
}

@Serializable
enum class ReminderUnit {
    MINUTE,
    HOUR,
    DAY,
}

@Serializable
data class ReminderRule(
    val mode: ReminderMode = ReminderMode.NONE,
    val customAmount: Int = 30,
    val customUnit: ReminderUnit = ReminderUnit.MINUTE,
) {
    val offsetMillis: Long?
        get() = when (mode) {
            ReminderMode.NONE -> null
            ReminderMode.ON_TIME -> 0L
            ReminderMode.BEFORE_5_MINUTES -> 5L * MINUTE_MILLIS
            ReminderMode.BEFORE_1_HOUR -> 60L * MINUTE_MILLIS
            ReminderMode.BEFORE_1_DAY -> 24L * 60L * MINUTE_MILLIS
            ReminderMode.CUSTOM -> customAmount.coerceAtLeast(1).toLong() * when (customUnit) {
                ReminderUnit.MINUTE -> MINUTE_MILLIS
                ReminderUnit.HOUR -> 60L * MINUTE_MILLIS
                ReminderUnit.DAY -> 24L * 60L * MINUTE_MILLIS
            }
        }

    val displayName: String
        get() = when (mode) {
            ReminderMode.NONE -> "不提醒"
            ReminderMode.ON_TIME -> "准时"
            ReminderMode.BEFORE_5_MINUTES -> "提前 5 分钟"
            ReminderMode.BEFORE_1_HOUR -> "提前 1 小时"
            ReminderMode.BEFORE_1_DAY -> "提前 1 天"
            ReminderMode.CUSTOM -> "提前 ${customAmount.coerceAtLeast(1)} ${customUnit.label()}"
        }

    fun reminderAtMillis(dueAtMillis: Long?): Long? =
        dueAtMillis?.let { due -> offsetMillis?.let { due - it } }

    private fun ReminderUnit.label(): String = when (this) {
        ReminderUnit.MINUTE -> "分钟"
        ReminderUnit.HOUR -> "小时"
        ReminderUnit.DAY -> "天"
    }

    private companion object {
        const val MINUTE_MILLIS = 60_000L
    }
}

@Serializable
enum class RecurrenceRule(val label: String) {
    NONE("不重复"),
    DAILY("每天"),
    WEEKLY("每周"),
    MONTHLY("每月"),
    YEARLY("每年"),
    WORKDAYS("只工作日"),
    HOLIDAYS("只节假日"),
}

@Serializable
enum class TaskKind {
    TASK,
    STEP,
}

@Serializable
data class TodoTask(
    val id: String,
    val title: String,
    val note: String = "",
    val dueAtMillis: Long? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val completedAtMillis: Long? = null,
    val deletedAtMillis: Long? = null,
    val reminder: ReminderRule = ReminderRule(),
    val snoozedReminderAtMillis: Long? = null,
    val recurrence: RecurrenceRule = RecurrenceRule.NONE,
    val parentId: String? = null,
    val prerequisiteIds: List<String> = emptyList(),
    val kind: TaskKind = TaskKind.TASK,
) {
    val isCompleted: Boolean get() = completedAtMillis != null
    val isDeleted: Boolean get() = deletedAtMillis != null

    fun nextReminderAtMillis(): Long? =
        snoozedReminderAtMillis ?: reminder.reminderAtMillis(dueAtMillis)
}
