package com.easytodo.wang.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class TaskQueriesTest {
    private val zoneId = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 11, 29)
    private val now = today
        .atTime(12, 0)
        .atZone(zoneId)
        .toInstant()
        .toEpochMilli()

    @Test
    fun filtersSeparateActiveCompletedUnscheduledAndTrash() {
        val tasks = listOf(
            task("today", now),
            task("tomorrow", atDate(today.plusDays(1))),
            task("unscheduled", null),
            task("completed", now, completed = true),
            task("deleted", now, deleted = true),
        )

        assertEquals(
            listOf("today"),
            TaskQueries.filterTasks(tasks, TaskFilter.TODAY, nowMillis = now, zoneId = zoneId).map { it.title },
        )
        assertEquals(
            listOf("today", "tomorrow", "unscheduled"),
            TaskQueries.filterTasks(tasks, TaskFilter.ALL, nowMillis = now, zoneId = zoneId).map { it.title },
        )
        assertEquals(
            listOf("unscheduled"),
            TaskQueries.filterTasks(tasks, TaskFilter.UNSCHEDULED, nowMillis = now, zoneId = zoneId).map { it.title },
        )
        assertEquals(
            listOf("completed"),
            TaskQueries.filterTasks(tasks, TaskFilter.COMPLETED, nowMillis = now, zoneId = zoneId).map { it.title },
        )
        assertEquals(
            listOf("deleted"),
            TaskQueries.filterTasks(tasks, TaskFilter.TRASH, nowMillis = now, zoneId = zoneId).map { it.title },
        )
    }

    @Test
    fun todayAndTomorrowIncludeFutureRecurringOccurrences() {
        val recurring = task(
            title = "每日站会",
            dueAtMillis = atDate(today.minusDays(1)),
            recurrence = RecurrenceRule.DAILY,
        )

        val todayTasks = TaskQueries.filterTasks(
            listOf(recurring),
            TaskFilter.TODAY,
            nowMillis = now,
            zoneId = zoneId,
        )
        val tomorrowTasks = TaskQueries.filterTasks(
            listOf(recurring),
            TaskFilter.TOMORROW,
            nowMillis = now,
            zoneId = zoneId,
        )

        assertEquals(listOf("每日站会"), todayTasks.map { it.title })
        assertEquals(atDate(today), todayTasks.single().dueAtMillis)
        assertEquals(listOf("每日站会"), tomorrowTasks.map { it.title })
        assertEquals(atDate(today.plusDays(1)), tomorrowTasks.single().dueAtMillis)
    }

    @Test
    fun nextSevenDaysExpandsOneRecurringTaskPerOccurrence() {
        val recurring = task(
            title = "每天吃药",
            dueAtMillis = atDate(today),
            recurrence = RecurrenceRule.DAILY,
        )

        val tasks = TaskQueries.filterTasks(
            listOf(recurring),
            TaskFilter.NEXT_7_DAYS,
            nowMillis = now,
            zoneId = zoneId,
        )

        assertEquals(7, tasks.size)
        assertEquals(
            (0L..6L).map { atDate(today.plusDays(it)) },
            tasks.map { it.dueAtMillis },
        )
        assertTrue(tasks.all { it.id == recurring.id })
    }

    @Test
    fun calendarQueriesExpandFutureOccurrencesWithoutChangingStoredTask() {
        val recurring = task(
            title = "每周复盘",
            dueAtMillis = atDate(today),
            recurrence = RecurrenceRule.WEEKLY,
        )
        val nextWeek = today.plusWeeks(1)

        val onDate = TaskQueries.tasksOnDate(
            listOf(recurring),
            nextWeek,
            zoneId = zoneId,
        )
        val inRange = TaskQueries.expandCalendarTasks(
            listOf(recurring),
            today,
            nextWeek,
            zoneId = zoneId,
        )

        assertEquals(listOf("每周复盘"), onDate.map { it.title })
        assertEquals(atDate(nextWeek), onDate.single().dueAtMillis)
        assertEquals(listOf(atDate(today), atDate(nextWeek)), inRange.map { it.dueAtMillis })
        assertEquals(atDate(today), recurring.dueAtMillis)
    }

    @Test
    fun calendarIncludesUndatedTaskOnlyOnItsCompletionDate() {
        val completedToday = task("completed-today", null, completed = true).copy(completedAtMillis = now)
        val completedYesterday = task("completed-yesterday", null, completed = true).copy(
            completedAtMillis = atDate(today.minusDays(1)),
        )

        assertEquals(
            listOf("completed-today"),
            TaskQueries.tasksOnDate(
                listOf(completedToday, completedYesterday),
                today,
                nowMillis = now,
                zoneId = zoneId,
            ).map { it.title },
        )
        assertEquals(
            listOf("completed-yesterday"),
            TaskQueries.tasksOnDate(
                listOf(completedToday, completedYesterday),
                today.minusDays(1),
                nowMillis = now,
                zoneId = zoneId,
            ).map { it.title },
        )
    }

    @Test
    fun overdueTasksIncludeOnlyEarlierUnfinishedTasks() {
        val tasks = listOf(
            task("yesterday", atDate(today.minusDays(1))),
            task("today", atDate(today)),
            task("completed", atDate(today.minusDays(1)), completed = true),
            task("deleted", atDate(today.minusDays(1)), deleted = true),
        )

        assertEquals(
            listOf("yesterday"),
            TaskQueries.overdueTasks(tasks, now, zoneId).map { it.title },
        )
    }

    @Test
    fun dayPaperForTodayMergesOverdueTasksWithoutDuplicatingTodayOccurrence() {
        val overdue = task("overdue", atDate(today.minusDays(1)))
        val recurring = task(
            title = "daily",
            dueAtMillis = atDate(today.minusDays(1)),
            recurrence = RecurrenceRule.DAILY,
        )
        val scheduledToday = task("today", atDate(today))
        val tasks = listOf(overdue, recurring, scheduledToday)

        val day = TaskQueries.dayPaperTasks(tasks, today, nowMillis = now, zoneId = zoneId)

        assertEquals(listOf("overdue", "daily", "today"), day.map { it.title })
        assertEquals(1, day.count { it.id == recurring.id })
    }

    @Test
    fun dayPaperShowsTheFinishedOccurrenceOfATodayRecurringTask() {
        val recurring = task(
            title = "每日站会",
            dueAtMillis = atDate(today),
            recurrence = RecurrenceRule.DAILY,
        )
        val next = RecurrenceCalculator.nextOccurrence(atDate(today), RecurrenceRule.DAILY, zoneId)
        val (advanced, history) = TaskCompletion.complete(recurring, now, next, "history")

        val day = TaskQueries.dayPaperTasks(
            listOf(advanced, history),
            today,
            nowMillis = now,
            zoneId = zoneId,
        )

        assertEquals(listOf("每日站会"), day.map { it.title })
        assertTrue(day.single().isCompleted)
        assertEquals(atDate(today), day.single().dueAtMillis)
    }

    @Test
    fun pastCalendarDotsShowFinishedOccurrencesOfRecurringTask() {
        val yesterday = today.minusDays(1)
        val recurring = task(
            title = "每日站会",
            dueAtMillis = atDate(yesterday),
            recurrence = RecurrenceRule.DAILY,
        )
        val next = RecurrenceCalculator.nextOccurrence(atDate(yesterday), RecurrenceRule.DAILY, zoneId)
        val (advanced, history) = TaskCompletion.complete(recurring, now, next, "history")

        val result = TaskQueries.pastCalendarTasksByDay(
            tasks = listOf(advanced, history),
            startDate = yesterday,
            endDate = yesterday,
            today = today,
            nowMillis = now,
            zoneId = zoneId,
        )

        assertEquals(listOf("每日站会"), result.getValue(yesterday).map { it.title })
        assertTrue(result.getValue(yesterday).single().isCompleted)
    }

    @Test
    fun searchMatchesTitleAndNoteIgnoringCase() {
        val tasks = listOf(task("Weekly Report", null, note = "Write Summary"))

        assertEquals(1, TaskQueries.filterTasks(tasks, TaskFilter.ALL, "report").size)
        assertEquals(1, TaskQueries.filterTasks(tasks, TaskFilter.ALL, "summary").size)
        assertTrue(TaskQueries.filterTasks(tasks, TaskFilter.ALL, "missing").isEmpty())
    }

    @Test
    fun pastCalendarTasksGroupPastDaysAndSkipTodayAndFuture() {
        val yesterday = today.minusDays(1)
        val dayBefore = today.minusDays(2)
        val tasks = listOf(
            task("dayBefore", atDate(dayBefore)),
            task("yesterdayActive", atDate(yesterday)),
            task("yesterdayDone", atDate(yesterday), completed = true),
            task("today", atDate(today)),
            task("future", atDate(today.plusDays(1))),
            task("deleted", atDate(yesterday), deleted = true),
        )

        val result = TaskQueries.pastCalendarTasksByDay(
            tasks = tasks,
            startDate = dayBefore,
            endDate = today.plusDays(1),
            today = today,
            nowMillis = now,
            zoneId = zoneId,
        )

        assertEquals(setOf(dayBefore, yesterday), result.keys)
        assertEquals(listOf("dayBefore"), result.getValue(dayBefore).map { it.title })
        assertEquals(
            setOf("yesterdayActive", "yesterdayDone"),
            result.getValue(yesterday).map { it.title }.toSet(),
        )
    }

    @Test
    fun pastCalendarTasksIncludeRecurringInstancesAndUndatedCompleted() {
        val recurring = task(
            title = "每日站会",
            dueAtMillis = atDate(today.minusDays(4)),
            recurrence = RecurrenceRule.DAILY,
        )
        val completedUndated = task("undatedDone", null, completed = true).copy(
            completedAtMillis = atDate(today.minusDays(2)),
        )

        val result = TaskQueries.pastCalendarTasksByDay(
            tasks = listOf(recurring, completedUndated),
            startDate = today.minusDays(3),
            endDate = today.minusDays(1),
            today = today,
            zoneId = zoneId,
        )

        assertEquals(today.minusDays(3), result.keys.min())
        assertEquals(today.minusDays(1), result.keys.max())
        assertEquals(3, result.values.count { tasks -> tasks.any { it.id == "每日站会" } })
        assertEquals(
            listOf("undatedDone"),
            result.getValue(today.minusDays(2)).map { it.title }.filter { it == "undatedDone" },
        )
    }

    @Test
    fun pastCalendarTasksReturnEmptyWhenNoPastDatesInRange() {
        val result = TaskQueries.pastCalendarTasksByDay(
            tasks = listOf(task("today", atDate(today))),
            startDate = today,
            endDate = today.plusDays(6),
            today = today,
            zoneId = zoneId,
        )

        assertTrue(result.isEmpty())
    }

    private fun atDate(date: LocalDate): Long =
        date.atTime(12, 0).atZone(zoneId).toInstant().toEpochMilli()

    private fun task(
        title: String,
        dueAtMillis: Long?,
        note: String = "",
        completed: Boolean = false,
        deleted: Boolean = false,
        recurrence: RecurrenceRule = RecurrenceRule.NONE,
    ) = TodoTask(
        id = title,
        title = title,
        note = note,
        dueAtMillis = dueAtMillis,
        createdAtMillis = 1L,
        updatedAtMillis = 1L,
        completedAtMillis = if (completed) 2L else null,
        deletedAtMillis = if (deleted) 3L else null,
        recurrence = recurrence,
    )
}
