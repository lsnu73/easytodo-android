package com.easytodo.wang.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class TaskFilter {
    ALL,
    TODAY,
    TOMORROW,
    NEXT_7_DAYS,
    UNSCHEDULED,
    COMPLETED,
    TRASH,
}

object TaskQueries {
    fun filterTasks(
        tasks: List<TodoTask>,
        filter: TaskFilter,
        query: String = "",
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<TodoTask> {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val keyword = query.trim()
        val filtered = tasks.filter { task ->
            val matchesQuery = keyword.isEmpty() ||
                task.title.contains(keyword, ignoreCase = true) ||
                task.note.contains(keyword, ignoreCase = true)
            val matchesFilter = when (filter) {
                TaskFilter.ALL -> !task.isDeleted && !task.isCompleted
                TaskFilter.TODAY -> !task.isDeleted && !task.isCompleted &&
                    task.dueAtMillis.toLocalDate(zoneId) == today
                TaskFilter.TOMORROW -> !task.isDeleted && !task.isCompleted &&
                    task.dueAtMillis.toLocalDate(zoneId) == today.plusDays(1)
                TaskFilter.NEXT_7_DAYS -> {
                    val date = task.dueAtMillis.toLocalDate(zoneId)
                    !task.isDeleted && !task.isCompleted && date != null &&
                        !date.isBefore(today) && !date.isAfter(today.plusDays(6))
                }
                TaskFilter.UNSCHEDULED -> !task.isDeleted && !task.isCompleted &&
                    task.dueAtMillis == null
                TaskFilter.COMPLETED -> !task.isDeleted && task.isCompleted
                TaskFilter.TRASH -> task.isDeleted
            }
            matchesQuery && matchesFilter
        }

        return when (filter) {
            TaskFilter.COMPLETED -> filtered.sortedByDescending { it.completedAtMillis }
            TaskFilter.TRASH -> filtered.sortedByDescending { it.deletedAtMillis }
            else -> filtered.sortedWith(activeTaskOrder())
        }
    }

    private fun Long?.toLocalDate(zoneId: ZoneId): LocalDate? =
        this?.let { Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate() }
}
