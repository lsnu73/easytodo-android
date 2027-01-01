package com.easytodo.wang.data

/**
 * 完成一次任务的落库结果。
 *
 * 重复任务采用滚动实例模型，完成时原任务直接推进到下一实例，不会留下完成时间；
 * 因此这次完成另存一条已完成记录，保证当日纸、“今天”纸和日历历史小点仍能看到它。
 */
object TaskCompletion {
    fun complete(
        task: TodoTask,
        nowMillis: Long,
        nextOccurrenceMillis: Long?,
        historyTaskId: String,
    ): List<TodoTask> {
        if (nextOccurrenceMillis == null) {
            return listOf(task.copy(completedAtMillis = nowMillis, updatedAtMillis = nowMillis))
        }
        val advanced = task.copy(
            dueAtMillis = nextOccurrenceMillis,
            completedAtMillis = null,
            snoozedReminderAtMillis = null,
            updatedAtMillis = nowMillis,
        )
        val history = task.copy(
            id = historyTaskId,
            createdAtMillis = nowMillis,
            completedAtMillis = nowMillis,
            updatedAtMillis = nowMillis,
            reminder = ReminderRule(),
            snoozedReminderAtMillis = null,
            recurrence = RecurrenceRule.NONE,
            prerequisiteIds = emptyList(),
        )
        return listOf(advanced, history)
    }
}
