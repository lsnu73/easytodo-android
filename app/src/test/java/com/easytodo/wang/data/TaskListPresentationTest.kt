package com.easytodo.wang.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class TaskListPresentationTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 11, 29)
    private val now = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun todayPlacesCompletedTasksInTrailingGroup() {
        val active = task("active", today.atTime(15, 0))
        val completed = task("completed", today.atTime(9, 0), completed = true)
        val presentation = TaskListPresentation.build(listOf(active, completed), TaskFilter.TODAY, nowMillis = now, zoneId = zone)
        assertEquals(
            listOf("active", "已完成", "completed"),
            presentation.items.map {
                when (it) {
                    is TaskListItem.Group -> it.title
                    is TaskListItem.Task -> it.task.title
                }
            },
        )
    }

    @Test
    fun todayIncludesOnlyUndatedTasksCompletedToday() {
        val completedToday = task("completed-today", today.atTime(9, 0)).copy(
            dueAtMillis = null,
            completedAtMillis = now,
        )
        val completedYesterday = task("completed-yesterday", today.atTime(9, 0)).copy(
            dueAtMillis = null,
            completedAtMillis = now - 24L * 60L * 60L * 1000L,
        )

        val presentation = TaskListPresentation.build(
            listOf(completedToday, completedYesterday),
            TaskFilter.TODAY,
            nowMillis = now,
            zoneId = zone,
        )

        assertEquals(
            listOf("已完成", "completed-today"),
            presentation.items.map {
                when (it) {
                    is TaskListItem.Group -> it.title
                    is TaskListItem.Task -> it.task.title
                }
            },
        )
    }

    @Test
    fun todayMovesFinishedRecurringOccurrenceIntoCompletedGroup() {
        val recurring = task("每日站会", today.atTime(8, 0), recurrence = RecurrenceRule.DAILY)
        val next = RecurrenceCalculator.nextOccurrence(
            today.atTime(8, 0).atZone(zone).toInstant().toEpochMilli(),
            RecurrenceRule.DAILY,
            zone,
        )
        val (advanced, history) = TaskCompletion.complete(
            task = recurring,
            nowMillis = now,
            nextOccurrenceMillis = next,
            historyTaskId = "history",
        )

        val presentation = TaskListPresentation.build(
            listOf(advanced, history),
            TaskFilter.TODAY,
            nowMillis = now,
            zoneId = zone,
        )

        assertEquals(
            listOf("已完成", "每日站会"),
            presentation.items.map {
                when (it) {
                    is TaskListItem.Group -> it.title
                    is TaskListItem.Task -> it.task.title
                }
            },
        )
        assertEquals("history", presentation.items.filterIsInstance<TaskListItem.Task>().single().task.id)
    }

    @Test
    fun tomorrowAndWeekUseOccurrenceDatesForGrouping() {
        val recurring = task("daily", today.atTime(8, 0), recurrence = RecurrenceRule.DAILY)
        val tomorrow = TaskListPresentation.build(listOf(recurring), TaskFilter.TOMORROW, nowMillis = now, zoneId = zone)
        val week = TaskListPresentation.build(listOf(recurring), TaskFilter.NEXT_7_DAYS, nowMillis = now, zoneId = zone)
        assertEquals(today.plusDays(1).atTime(8, 0).atZone(zone).toInstant().toEpochMilli(), tomorrow.items.filterIsInstance<TaskListItem.Task>().single().task.dueAtMillis)
        assertEquals(7, week.items.filterIsInstance<TaskListItem.Task>().size)
        assertEquals(7, week.items.filterIsInstance<TaskListItem.Group>().size)
        assertEquals(7, week.chips.values.map { it.first().text }.toSet().size)
        assertTrue(week.chips.values.any { it.first().text == "11/30 08:00" })
    }

    @Test
    fun chipsFollowDesktopOrderAndOverdueColor() {
        val task = task("step", today.atTime(8, 0), recurrence = RecurrenceRule.DAILY, kind = TaskKind.STEP).copy(
            reminder = ReminderRule(ReminderMode.BEFORE_5_MINUTES),
            prerequisiteIds = listOf("before"),
            parentId = "root",
        )
        val chips = TaskListPresentation.chips(task, listOf(task("root", today.atTime(7, 0)), task), now, zone)
        assertEquals(listOf("08:00", "提前5分钟", "每天", "1/1", "⛓ 有先后"), chips.map { it.text })
        assertEquals(
            listOf(
                TaskChipKind.TIME,
                TaskChipKind.REMINDER,
                TaskChipKind.RECURRENCE,
                TaskChipKind.STEP_INDEX,
                TaskChipKind.RELATION,
            ),
            chips.map { it.kind },
        )
        assertTrue(chips.first().overdue)
    }

    @Test
    fun reminderAndRecurrenceChipsCarryCompactLabels() {
        val task = task("compact", today.atTime(8, 0), recurrence = RecurrenceRule.WORKDAYS).copy(
            reminder = ReminderRule(ReminderMode.ON_TIME),
        )
        val chips = TaskListPresentation.chips(task, listOf(task), now, zone).associateBy { it.kind }

        assertEquals("准时", chips.getValue(TaskChipKind.REMINDER).text)
        assertEquals("准", chips.getValue(TaskChipKind.REMINDER).compactText)
        assertEquals("只工作日", chips.getValue(TaskChipKind.RECURRENCE).text)
        assertEquals("公", chips.getValue(TaskChipKind.RECURRENCE).compactText)
    }

    @Test
    fun compactRecurrenceMapsEachShortLabel() {
        assertEquals("天", TaskListPresentation.compactRecurrenceText(RecurrenceRule.DAILY))
        assertEquals("周", TaskListPresentation.compactRecurrenceText(RecurrenceRule.WEEKLY))
        assertEquals("年", TaskListPresentation.compactRecurrenceText(RecurrenceRule.YEARLY))
        assertEquals("公", TaskListPresentation.compactRecurrenceText(RecurrenceRule.WORKDAYS))
        assertEquals("假", TaskListPresentation.compactRecurrenceText(RecurrenceRule.HOLIDAYS))
    }

    @Test
    fun compactReminderShortensOnTimeAndKeepsOthers() {
        assertEquals("准", TaskListPresentation.compactReminderText(ReminderRule(ReminderMode.ON_TIME)))
        assertEquals("提前5分钟", TaskListPresentation.compactReminderText(ReminderRule(ReminderMode.BEFORE_5_MINUTES)))
        assertEquals(
            "提前2小时",
            TaskListPresentation.compactReminderText(
                ReminderRule(ReminderMode.CUSTOM, customAmount = 2, customUnit = ReminderUnit.HOUR),
            ),
        )
    }

    @Test
    fun compactChipsRewritesOnlyReminderAndRecurrence() {
        val chips = listOf(
            TaskChip("08:00", kind = TaskChipKind.TIME),
            TaskChip("准时", kind = TaskChipKind.REMINDER, compactText = "准"),
            TaskChip("每周", kind = TaskChipKind.RECURRENCE, compactText = "周"),
            TaskChip("1/2", kind = TaskChipKind.STEP_INDEX),
        )

        assertEquals(
            listOf("08:00", "准", "周", "1/2"),
            TaskListPresentation.compactChips(chips).map { it.text },
        )
    }

    @Test
    fun compactChipsWhenFullLabelsLeaveTitleFittingLessThanNeeded() {
        assertTrue(
            TaskListPresentation.useCompactChips(
                rowWidth = 240f,
                fixedWidth = 60f,
                titleWidth = 200f,
                fullChipWidths = listOf(80f, 90f),
            ),
        )
        assertTrue(
            TaskListPresentation.useCompactChips(
                rowWidth = 240f,
                fixedWidth = 60f,
                titleWidth = 200f,
                fullChipWidths = listOf(40f),
            ),
        )
        assertTrue(
            !TaskListPresentation.useCompactChips(
                rowWidth = 240f,
                fixedWidth = 60f,
                titleWidth = 30f,
                fullChipWidths = listOf(40f),
            ),
        )
        assertTrue(
            TaskListPresentation.useCompactChips(
                rowWidth = 240f,
                fixedWidth = 60f,
                titleWidth = 30f,
                fullChipWidths = listOf(160f),
            ),
        )
        assertTrue(
            !TaskListPresentation.useCompactChips(
                rowWidth = 240f,
                fixedWidth = 60f,
                titleWidth = 10f,
                fullChipWidths = emptyList(),
            ),
        )
    }

    @Test
    fun dayPaperChipShowsTimeOnly() {
        val task = task("day", today.plusDays(5).atTime(8, 30))
        val chips = TaskListPresentation.chips(task, listOf(task), now, zone, timeOnly = true)
        assertEquals("08:30", chips.first().text)
    }

    @Test
    fun parentRowShowsStepProgressAfterIndexChips() {
        val parent = task("parent", today.atTime(7, 0))
        val first = task("first", today.atTime(8, 0), kind = TaskKind.STEP).copy(parentId = parent.id, completedAtMillis = now)
        val second = task("second", today.atTime(9, 0), kind = TaskKind.STEP).copy(parentId = parent.id)
        val chips = TaskListPresentation.chips(parent, listOf(parent, first, second), now, zone)
        assertEquals("07:00", chips.first().text)
        assertTrue(chips.any { it.text == "▤ 1/2 步" })
    }

    @Test
    fun blockedTasksAreHiddenButCompletedTasksRemainVisible() {
        val prerequisite = task("before", today.atTime(13, 0))
        val blocked = task("blocked", today.atTime(15, 0), prerequisiteIds = listOf("before"))
        val hidden = TaskListPresentation.build(listOf(prerequisite, blocked), TaskFilter.TODAY, nowMillis = now, zoneId = zone)
        assertTrue(hidden.items.none { it is TaskListItem.Task && it.task.id == "blocked" })
        val completed = blocked.copy(completedAtMillis = now)
        val visible = TaskListPresentation.build(listOf(prerequisite, completed), TaskFilter.TODAY, nowMillis = now, zoneId = zone)
        assertTrue(visible.items.any { it is TaskListItem.Task && it.task.id == "blocked" })
    }

    @Test
    fun todayPlacesOverdueTasksAfterUnfinishedTasks() {
        val yesterday = task("yesterday", today.minusDays(1).atTime(9, 0))
        val earlierToday = task("earlier", today.atTime(9, 0))
        val laterToday = task("later", today.atTime(15, 0))

        val presentation = TaskListPresentation.build(
            listOf(yesterday, earlierToday, laterToday),
            TaskFilter.TODAY,
            nowMillis = now,
            zoneId = zone,
        )

        assertEquals(
            listOf("later", "逾期", "yesterday", "earlier"),
            presentation.items.map {
                when (it) {
                    is TaskListItem.Group -> it.title
                    is TaskListItem.Task -> it.task.title
                }
            },
        )
    }

    @Test
    fun todayPlacesOverdueBetweenUnfinishedAndCompletedGroups() {
        val yesterday = task("yesterday", today.minusDays(1).atTime(9, 0))
        val earlierToday = task("earlier", today.atTime(9, 0))
        val laterToday = task("later", today.atTime(15, 0))
        val completed = task("completed", today.atTime(8, 0), completed = true)

        val presentation = TaskListPresentation.build(
            listOf(yesterday, earlierToday, laterToday, completed),
            TaskFilter.TODAY,
            nowMillis = now,
            zoneId = zone,
        )

        assertEquals(
            listOf("later", "逾期", "yesterday", "earlier", "已完成", "completed"),
            presentation.items.map {
                when (it) {
                    is TaskListItem.Group -> it.title
                    is TaskListItem.Task -> it.task.title
                }
            },
        )
    }

    @Test
    fun splitOverdueSeparatesPastDueUnfinishedTasks() {
        val past = task("past", today.atTime(9, 0))
        val future = task("future", today.atTime(15, 0))
        val completedPast = task("completed", today.atTime(8, 0), completed = true)

        val (overdue, rest) = TaskListPresentation.splitOverdue(
            listOf(past, future, completedPast),
            now,
        )

        assertEquals(listOf("past"), overdue.map { it.id })
        assertEquals(listOf("future", "completed"), rest.map { it.id })
    }

    private fun task(
        id: String,
        due: java.time.LocalDateTime,
        completed: Boolean = false,
        recurrence: RecurrenceRule = RecurrenceRule.NONE,
        kind: TaskKind = TaskKind.TASK,
        prerequisiteIds: List<String> = emptyList(),
    ) = TodoTask(
        id = id,
        title = id,
        dueAtMillis = due.atZone(zone).toInstant().toEpochMilli(),
        createdAtMillis = 1L,
        updatedAtMillis = 1L,
        completedAtMillis = if (completed) now else null,
        recurrence = recurrence,
        kind = kind,
        prerequisiteIds = prerequisiteIds,
    )
}
