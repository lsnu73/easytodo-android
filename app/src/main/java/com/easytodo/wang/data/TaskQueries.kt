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
        holidayCalendar: HolidayCalendar = WeekendHolidayCalendar,
    ): List<TodoTask> {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val keyword = query.trim()
        val matchingTasks = tasks.filter { it.kind == TaskKind.TASK && it.matchesQuery(keyword) }
        val filtered = when (filter) {
            TaskFilter.TODAY -> matchingTasks.expandOccurrences(today, today, zoneId, holidayCalendar)
            TaskFilter.TOMORROW -> {
                val tomorrow = today.plusDays(1)
                matchingTasks.expandOccurrences(tomorrow, tomorrow, zoneId, holidayCalendar)
            }
            TaskFilter.NEXT_7_DAYS -> matchingTasks.expandOccurrences(
                today,
                today.plusDays(6),
                zoneId,
                holidayCalendar,
            )
            TaskFilter.ALL -> matchingTasks.filter { !it.isDeleted && !it.isCompleted }
            TaskFilter.UNSCHEDULED -> matchingTasks.filter {
                !it.isDeleted && !it.isCompleted && it.dueAtMillis == null
            }
            TaskFilter.COMPLETED -> matchingTasks.filter { !it.isDeleted && it.isCompleted }
            TaskFilter.TRASH -> matchingTasks.filter { it.isDeleted }
        }

        return when (filter) {
            TaskFilter.COMPLETED -> filtered.sortedByDescending { it.completedAtMillis }
            TaskFilter.TRASH -> filtered.sortedByDescending { it.deletedAtMillis }
            else -> filtered.sortedWith(activeTaskOrder())
        }
    }

    fun completedOn(task: TodoTask, date: LocalDate, zoneId: ZoneId): Boolean {
        if (task.dueAtMillis != null) {
            return Instant.ofEpochMilli(task.dueAtMillis).atZone(zoneId).toLocalDate() == date
        }
        val completedAt = task.completedAtMillis ?: return false
        return Instant.ofEpochMilli(completedAt).atZone(zoneId).toLocalDate() == date
    }

    fun tasksOnDate(
        tasks: List<TodoTask>,
        date: LocalDate,
        query: String = "",
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        holidayCalendar: HolidayCalendar = WeekendHolidayCalendar,
    ): List<TodoTask> {
        val active = expandCalendarTasks(tasks, date, date, query, zoneId, holidayCalendar)
        val completed = tasks.filter {
            it.kind == TaskKind.TASK && !it.isDeleted && it.isCompleted &&
                completedOn(it, date, zoneId)
        }.filter { it.matchesQuery(query.trim()) }.sortedByDescending { it.completedAtMillis }
        return active + completed
    }

    /** 今天之前到期且仍未完成的任务；步骤只保留当前可执行的一步，供“逾期”分组使用。 */
    fun overdueTasks(
        tasks: List<TodoTask>,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        query: String = "",
    ): List<TodoTask> {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val keyword = query.trim()
        return tasks
            .filter { !it.isDeleted && !it.isCompleted && it.dueAtMillis != null && it.matchesQuery(keyword) }
            .filter {
                Instant.ofEpochMilli(requireNotNull(it.dueAtMillis)).atZone(zoneId).toLocalDate()
                    .isBefore(today)
            }
            .filter { isCurrentStep(it, tasks) }
            .sortedWith(activeTaskOrder())
    }

    /** 当日纸任务：今天额外并入更早日期的逾期任务，避免逾期待办只在过去日期里可见。 */
    fun dayPaperTasks(
        tasks: List<TodoTask>,
        date: LocalDate,
        query: String = "",
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        holidayCalendar: HolidayCalendar = WeekendHolidayCalendar,
    ): List<TodoTask> {
        val base = tasksOnDate(tasks, date, query, nowMillis, zoneId, holidayCalendar)
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        if (date != today) return base
        val baseIds = base.mapTo(mutableSetOf()) { it.id }
        return overdueTasks(tasks, nowMillis, zoneId, query).filterNot { it.id in baseIds } + base
    }

    /** 日历格里过去日期的小点来源：按当日纸同一套任务集合（含已完成与重复实例）取每天的实际待办。 */
    fun pastCalendarTasksByDay(
        tasks: List<TodoTask>,
        startDate: LocalDate,
        endDate: LocalDate,
        today: LocalDate,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        holidayCalendar: HolidayCalendar = WeekendHolidayCalendar,
    ): Map<LocalDate, List<TodoTask>> {
        val last = minOf(endDate, today.minusDays(1))
        if (last.isBefore(startDate)) return emptyMap()
        val result = mutableMapOf<LocalDate, List<TodoTask>>()
        var date = startDate
        while (!date.isAfter(last)) {
            val dayTasks = tasksOnDate(
                tasks = tasks,
                date = date,
                query = "",
                nowMillis = nowMillis,
                zoneId = zoneId,
                holidayCalendar = holidayCalendar,
            )
            if (dayTasks.isNotEmpty()) result[date] = dayTasks
            date = date.plusDays(1)
        }
        return result
    }

    fun expandCalendarTasks(
        tasks: List<TodoTask>,
        startDate: LocalDate,
        endDate: LocalDate,
        query: String = "",
        zoneId: ZoneId = ZoneId.systemDefault(),
        holidayCalendar: HolidayCalendar = WeekendHolidayCalendar,
    ): List<TodoTask> {
        val keyword = query.trim()
        return tasks
            .filter { it.kind == TaskKind.TASK && !it.isDeleted && !it.isCompleted && it.dueAtMillis != null && it.matchesQuery(keyword) }
            .filter { task -> isCurrentStep(task, tasks) }
            .expandOccurrences(startDate, endDate, zoneId, holidayCalendar)
            .sortedWith(activeTaskOrder())
    }

    private fun isCurrentStep(task: TodoTask, allTasks: List<TodoTask>): Boolean {
        if (task.kind != TaskKind.STEP || task.parentId == null) return true
        val siblings = allTasks.filter { it.parentId == task.parentId && it.kind == TaskKind.STEP && !it.isDeleted }
        if (siblings.none { it.isCompleted }) return siblings.firstOrNull { it.id == task.id } != null
        return task.prerequisiteIds.all { id -> allTasks.firstOrNull { it.id == id }?.isCompleted == true } ||
            siblings.firstOrNull { !it.isCompleted }?.id == task.id
    }

    private fun List<TodoTask>.expandOccurrences(
        startDate: LocalDate,
        endDate: LocalDate,
        zoneId: ZoneId,
        holidayCalendar: HolidayCalendar,
    ): List<TodoTask> = flatMap { task ->
        if (task.isDeleted || task.isCompleted || task.dueAtMillis == null) {
            emptyList()
        } else {
            val baseTime = requireNotNull(task.dueAtMillis)
            val baseDate = Instant.ofEpochMilli(baseTime).atZone(zoneId).toLocalDate()
            val dates = when {
                baseDate.isBefore(startDate) -> RecurrenceCalculator.occurrencesBetween(
                    baseTimeMillis = baseTime,
                    rule = task.recurrence,
                    startDate = startDate,
                    endDate = endDate,
                    zoneId = zoneId,
                    holidayCalendar = holidayCalendar,
                ).map { Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate() }
                !baseDate.isAfter(endDate) -> {
                    val directDates = if (baseDate >= startDate) listOf(baseDate) else emptyList()
                    val futureDates = RecurrenceCalculator.occurrencesBetween(
                        baseTimeMillis = baseTime,
                        rule = task.recurrence,
                        startDate = maxOf(startDate, baseDate.plusDays(1)),
                        endDate = endDate,
                        zoneId = zoneId,
                        holidayCalendar = holidayCalendar,
                    ).map { Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate() }
                    (directDates + futureDates).distinct()
                }
                else -> emptyList()
            }
            dates.map { date -> task.withOccurrenceDate(baseTime, date, zoneId) }
        }
    }

    private fun TodoTask.withOccurrenceDate(
        baseTimeMillis: Long,
        date: LocalDate,
        zoneId: ZoneId,
    ): TodoTask {
        val base = Instant.ofEpochMilli(baseTimeMillis).atZone(zoneId)
        if (base.toLocalDate() == date) return this
        return copy(
            dueAtMillis = date.atTime(base.toLocalTime()).atZone(zoneId).toInstant().toEpochMilli(),
        )
    }

    private fun TodoTask.matchesQuery(keyword: String): Boolean = keyword.isEmpty() ||
        title.contains(keyword, ignoreCase = true) ||
        note.contains(keyword, ignoreCase = true)
}
