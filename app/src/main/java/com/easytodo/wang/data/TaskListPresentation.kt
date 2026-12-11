package com.easytodo.wang.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class TaskChip(val text: String, val overdue: Boolean = false, val stepIndex: Boolean = false)

sealed interface TaskListItem {
    data class Group(val title: String, val completed: Boolean = false) : TaskListItem
    data class Task(val task: TodoTask) : TaskListItem
}

data class TaskPresentation(
    val items: List<TaskListItem>,
    val chips: Map<String, List<TaskChip>>,
)

object TaskListPresentation {
    fun build(
        tasks: List<TodoTask>,
        filter: TaskFilter,
        query: String = "",
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        holidayCalendar: HolidayCalendar = WeekendHolidayCalendar,
    ): TaskPresentation {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val active = TaskQueries.filterTasks(tasks, filter, query, nowMillis, zoneId, holidayCalendar)
            .filterNot { TaskRelations.isBlocked(it, tasks) }
        val items = mutableListOf<TaskListItem>()
        when (filter) {
            TaskFilter.TODAY -> {
                val todayTasks = active.filter { !it.isCompleted }
                val todayOverdue = todayTasks.filter { task ->
                    task.dueAtMillis?.let { it < nowMillis } == true
                }
                val previousOverdue = TaskQueries.overdueTasks(tasks, nowMillis, zoneId, query)
                    .filter { it.kind == TaskKind.TASK }
                    .filterNot { TaskRelations.isBlocked(it, tasks) }
                val overdue = (todayOverdue + previousOverdue)
                    .distinctBy { it.id }
                    .sortedWith(activeTaskOrder())
                val overdueIds = overdue.mapTo(mutableSetOf()) { it.id }
                if (overdue.isNotEmpty()) {
                    items += TaskListItem.Group("逾期")
                    items += overdue.map { TaskListItem.Task(it) }
                }
                items += todayTasks.filterNot { it.id in overdueIds }.map { TaskListItem.Task(it) }
                val completed = tasks.filter {
                    it.kind == TaskKind.TASK && !it.isDeleted && it.isCompleted &&
                        TaskQueries.completedOn(it, today, zoneId)
                }.filter { it.matchesQuery(query.trim()) }.sortedByDescending { it.completedAtMillis }
                if (completed.isNotEmpty()) {
                    items += TaskListItem.Group("已完成", completed = true)
                    items += completed.map { TaskListItem.Task(it) }
                }
            }
            TaskFilter.NEXT_7_DAYS -> {
                active.groupBy { dueDate(it, zoneId) }.toSortedMap().forEach { (date, grouped) ->
                    items += TaskListItem.Group(date.format(DateTimeFormatter.ofPattern("M/d EEEE", java.util.Locale.CHINA)))
                    items += grouped.map { TaskListItem.Task(it) }
                }
            }
            else -> items += active.map { TaskListItem.Task(it) }
        }
        val allItems = items.filterIsInstance<TaskListItem.Task>().map { it.task }
        return TaskPresentation(items, allItems.associate { "${it.id}:${it.dueAtMillis}" to chips(it, tasks, nowMillis, zoneId) })
    }

    /** 把列表中已过截止时间且未完成的任务分到“逾期”组，保持原有顺序。 */
    fun splitOverdue(tasks: List<TodoTask>, nowMillis: Long): Pair<List<TodoTask>, List<TodoTask>> =
        tasks.partition { !it.isCompleted && it.dueAtMillis != null && it.dueAtMillis < nowMillis }

    fun chips(
        task: TodoTask,
        allTasks: List<TodoTask>,
        nowMillis: Long,
        zoneId: ZoneId,
        timeOnly: Boolean = false,
    ): List<TaskChip> {
        val result = mutableListOf<TaskChip>()
        task.dueAtMillis?.let { due ->
            val date = Instant.ofEpochMilli(due).atZone(zoneId)
            val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
            val text = when {
                timeOnly -> date.format(DateTimeFormatter.ofPattern("HH:mm"))
                date.toLocalDate() == today -> date.format(DateTimeFormatter.ofPattern("HH:mm"))
                else -> date.format(DateTimeFormatter.ofPattern("M/d HH:mm"))
            }
            result += TaskChip(text, overdue = !task.isCompleted && due < nowMillis)
        }
        if (task.reminder.mode != ReminderMode.NONE) result += TaskChip("⏰ ${task.reminder.displayName.replace(" ", "")}")
        if (task.recurrence != RecurrenceRule.NONE) result += TaskChip("↻ ${task.recurrence.label}")
        TaskRelations.stepPosition(task, allTasks)?.let { (index, count) -> result += TaskChip("$index/$count", stepIndex = true) }
        val steps = allTasks.filter { it.parentId == task.id && !it.isDeleted }
        if (steps.isNotEmpty()) result += TaskChip("▤ ${steps.count { it.isCompleted }}/${steps.size} 步")
        if (task.parentId != null || task.prerequisiteIds.isNotEmpty()) result += TaskChip("⛓ 有先后")
        return result
    }

    private fun dueDate(task: TodoTask, zoneId: ZoneId): LocalDate =
        Instant.ofEpochMilli(requireNotNull(task.dueAtMillis)).atZone(zoneId).toLocalDate()

    private fun TodoTask.matchesQuery(keyword: String): Boolean = keyword.isEmpty() ||
        title.contains(keyword, ignoreCase = true) || note.contains(keyword, ignoreCase = true)
}
