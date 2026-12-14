package com.easytodo.wang.data.widget

import com.easytodo.wang.data.HolidayCalendar
import com.easytodo.wang.data.RecurrenceCalculator
import com.easytodo.wang.data.RecurrenceRule
import com.easytodo.wang.data.TaskKind
import com.easytodo.wang.data.TaskRelations
import com.easytodo.wang.data.TodoTask
import com.easytodo.wang.data.WeekendHolidayCalendar
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class WidgetTaskItem(
    val taskId: String,
    val title: String,
    val dueAtMillis: Long,
    val stepLabel: String?,
)

data class WidgetTodayData(
    val items: List<WidgetTaskItem>,
    val hiddenCount: Int,
)

data class WidgetWeekDay(
    val date: LocalDate,
    val weekdayLabel: String,
    val dateLabel: String,
    val items: List<WidgetTaskItem>,
    val hiddenCount: Int,
    val isToday: Boolean = false,
)

object WidgetTaskModel {
    const val TODAY_MAX_ITEMS = 6
    const val WEEK_MAX_ITEMS_PER_DAY = 3

    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)
    private val dateFormat = DateTimeFormatter.ofPattern("M/d", Locale.CHINA)
    private val weekdayLabels = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

    fun today(
        tasks: List<TodoTask>,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        holidayCalendar: HolidayCalendar = WeekendHolidayCalendar,
        maxItems: Int = TODAY_MAX_ITEMS,
    ): WidgetTodayData {
        val date = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val items = itemsOn(tasks, date, zoneId, holidayCalendar)
        return WidgetTodayData(
            items = items.take(maxItems),
            hiddenCount = (items.size - maxItems).coerceAtLeast(0),
        )
    }

    fun week(
        tasks: List<TodoTask>,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        holidayCalendar: HolidayCalendar = WeekendHolidayCalendar,
        maxItemsPerDay: Int = WEEK_MAX_ITEMS_PER_DAY,
    ): List<WidgetWeekDay> {
        val todayDate = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val monday = weekStart(todayDate)
        return (0L..6L).map { offset ->
            val date = monday.plusDays(offset)
            val items = itemsOn(tasks, date, zoneId, holidayCalendar)
            WidgetWeekDay(
                date = date,
                weekdayLabel = weekdayLabels[date.dayOfWeek.value - 1],
                dateLabel = date.format(dateFormat),
                items = items.take(maxItemsPerDay),
                hiddenCount = (items.size - maxItemsPerDay).coerceAtLeast(0),
                isToday = date == todayDate,
            )
        }
    }

    fun itemsOn(
        tasks: List<TodoTask>,
        date: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault(),
        holidayCalendar: HolidayCalendar = WeekendHolidayCalendar,
    ): List<WidgetTaskItem> = tasks
        .asSequence()
        .filter { !it.isDeleted && !it.isCompleted && it.dueAtMillis != null }
        .mapNotNull { task ->
            occurrenceOn(task, date, zoneId, holidayCalendar)?.let { due ->
                WidgetTaskItem(
                    taskId = task.id,
                    title = task.title,
                    dueAtMillis = due,
                    stepLabel = stepLabel(task, tasks),
                )
            }
        }
        .sortedWith(compareBy({ it.dueAtMillis }, { it.title }, { it.taskId }))
        .toList()

    fun stepLabel(task: TodoTask, tasks: List<TodoTask>): String? {
        if (task.kind != TaskKind.STEP) return null
        val position = TaskRelations.stepPosition(task, tasks) ?: return null
        return "第${position.first}步"
    }

    fun formatDueTime(dueAtMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(dueAtMillis).atZone(zoneId).format(timeFormat)

    fun weekStart(today: LocalDate): LocalDate =
        today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    private fun occurrenceOn(
        task: TodoTask,
        date: LocalDate,
        zoneId: ZoneId,
        holidayCalendar: HolidayCalendar,
    ): Long? {
        val due = task.dueAtMillis ?: return null
        val baseDate = Instant.ofEpochMilli(due).atZone(zoneId).toLocalDate()
        if (baseDate == date) return due
        if (baseDate.isAfter(date) || task.recurrence == RecurrenceRule.NONE) return null
        return RecurrenceCalculator.occurrencesBetween(
            baseTimeMillis = due,
            rule = task.recurrence,
            startDate = date,
            endDate = date,
            zoneId = zoneId,
            holidayCalendar = holidayCalendar,
        ).firstOrNull()
    }
}
