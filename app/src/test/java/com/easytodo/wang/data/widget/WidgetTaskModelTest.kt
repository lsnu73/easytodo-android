package com.easytodo.wang.data.widget

import com.easytodo.wang.data.RecurrenceRule
import com.easytodo.wang.data.TaskKind
import com.easytodo.wang.data.TodoTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class WidgetTaskModelTest {
    private val zoneId = ZoneId.of("Asia/Shanghai")
    private val now = ZonedDateTime.of(2026, 12, 2, 10, 0, 0, 0, zoneId)
        .toInstant()
        .toEpochMilli()
    private val today = LocalDate.of(2026, 12, 2)

    private fun at(date: LocalDate, hour: Int, minute: Int = 0): Long =
        date.atTime(hour, minute).atZone(zoneId).toInstant().toEpochMilli()

    private fun task(
        id: String,
        title: String = id,
        dueAtMillis: Long? = null,
        completed: Boolean = false,
        deleted: Boolean = false,
        kind: TaskKind = TaskKind.TASK,
        parentId: String? = null,
        recurrence: RecurrenceRule = RecurrenceRule.NONE,
    ): TodoTask = TodoTask(
        id = id,
        title = title,
        dueAtMillis = dueAtMillis,
        createdAtMillis = 0L,
        updatedAtMillis = 0L,
        completedAtMillis = if (completed) 1L else null,
        deletedAtMillis = if (deleted) 1L else null,
        recurrence = recurrence,
        parentId = parentId,
        kind = kind,
    )

    @Test
    fun todaySortsByTimeAndSkipsOtherDays() {
        val tasks = listOf(
            task("late", "乙", at(today, 15)),
            task("early", "甲", at(today, 8, 30)),
            task("tomorrow", "丙", at(today.plusDays(1), 9)),
            task("done", "丁", at(today, 7), completed = true),
            task("deleted", "戊", at(today, 6), deleted = true),
            task("undated", "己", null),
        )

        val data = WidgetTaskModel.today(tasks, now, zoneId)

        assertEquals(listOf("甲", "乙"), data.items.map { it.title })
        assertEquals(listOf(at(today, 8, 30), at(today, 15)), data.items.map { it.dueAtMillis })
        assertEquals(0, data.hiddenCount)
    }

    @Test
    fun todayIncludesStepsWithStepLabel() {
        val tasks = listOf(
            task("parent", "主任务", at(today, 20)),
            task("step1", "第一步", at(today, 8), kind = TaskKind.STEP, parentId = "parent"),
            task("step2", "第二步", at(today, 9), kind = TaskKind.STEP, parentId = "parent"),
        )

        val data = WidgetTaskModel.today(tasks, now, zoneId)

        assertEquals(listOf("第一步", "第二步", "主任务"), data.items.map { it.title })
        assertEquals(listOf("第1步", "第2步", null), data.items.map { it.stepLabel })
    }

    @Test
    fun todayExpandsDailyRecurrenceToToday() {
        val recurring = task(
            "daily",
            "日常",
            at(today.minusDays(1), 8, 15),
            recurrence = RecurrenceRule.DAILY,
        )

        val data = WidgetTaskModel.today(listOf(recurring), now, zoneId)

        assertEquals(1, data.items.size)
        assertEquals(at(today, 8, 15), data.items.first().dueAtMillis)
        assertEquals(recurring.id, data.items.first().taskId)
    }

    @Test
    fun todayLimitsItemsAndCountsHidden() {
        val tasks = (1..8).map { index -> task("t$index", "任务$index", at(today, index)) }

        val data = WidgetTaskModel.today(tasks, now, zoneId)

        assertEquals(WidgetTaskModel.TODAY_MAX_ITEMS, data.items.size)
        assertEquals("任务1", data.items.first().title)
        assertEquals(2, data.hiddenCount)
    }

    @Test
    fun weekStartsOnMondayAndKeepsSevenColumns() {
        val days = WidgetTaskModel.week(emptyList(), now, zoneId)

        assertEquals(7, days.size)
        assertEquals(LocalDate.of(2026, 11, 30), days.first().date)
        assertEquals(LocalDate.of(2026, 12, 6), days.last().date)
        assertEquals(
            listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日"),
            days.map { it.weekdayLabel },
        )
        assertEquals(
            listOf("11/30", "12/1", "12/2", "12/3", "12/4", "12/5", "12/6"),
            days.map { it.dateLabel },
        )
    }

    @Test
    fun weekMarksOnlyTodayColumn() {
        val days = WidgetTaskModel.week(emptyList(), now, zoneId)

        assertEquals(listOf(2), days.mapIndexedNotNull { index, day -> if (day.isToday) index else null })
        assertEquals(today, days.single { it.isToday }.date)
    }

    @Test
    fun weekGroupsTasksByDayAndSortsByTime() {
        val monday = LocalDate.of(2026, 11, 30)
        val tasks = listOf(
            task("m2", "周一晚", at(monday, 15)),
            task("m1", "周一早", at(monday, 8)),
            task("w1", "周三", at(today, 9)),
        )

        val days = WidgetTaskModel.week(tasks, now, zoneId)

        assertEquals(listOf("周一早", "周一晚"), days[0].items.map { it.title })
        assertEquals(listOf("周三"), days[2].items.map { it.title })
        assertTrue(days[1].items.isEmpty())
        assertTrue(days[3].items.isEmpty())
    }

    @Test
    fun weekCapsItemsPerDayAndCountsHidden() {
        val tuesday = LocalDate.of(2026, 12, 1)
        val tasks = (8..12).map { hour -> task("t$hour", "任务$hour", at(tuesday, hour)) }

        val days = WidgetTaskModel.week(tasks, now, zoneId)

        assertEquals(WidgetTaskModel.WEEK_MAX_ITEMS_PER_DAY, days[1].items.size)
        assertEquals(listOf("任务8", "任务9", "任务10"), days[1].items.map { it.title })
        assertEquals(2, days[1].hiddenCount)
    }

    @Test
    fun weekExpandsRecurrenceAcrossAllDays() {
        val base = LocalDate.of(2026, 11, 29)
        val recurring = task(
            "daily",
            "每日计划",
            at(base, 8),
            recurrence = RecurrenceRule.DAILY,
        )

        val days = WidgetTaskModel.week(listOf(recurring), now, zoneId)

        days.forEachIndexed { index, day ->
            assertEquals(1, day.items.size)
            assertEquals(at(LocalDate.of(2026, 11, 30).plusDays(index.toLong()), 8), day.items.first().dueAtMillis)
        }
    }

    @Test
    fun weekStartUsesPreviousOrSameMonday() {
        assertEquals(LocalDate.of(2026, 11, 30), WidgetTaskModel.weekStart(today))
        assertEquals(LocalDate.of(2026, 11, 30), WidgetTaskModel.weekStart(LocalDate.of(2026, 11, 30)))
        assertEquals(LocalDate.of(2026, 11, 30), WidgetTaskModel.weekStart(LocalDate.of(2026, 12, 6)))
    }

    @Test
    fun formatDueTimePadsHoursAndMinutes() {
        assertEquals("09:05", WidgetTaskModel.formatDueTime(at(today, 9, 5), zoneId))
        assertEquals("23:59", WidgetTaskModel.formatDueTime(at(today, 23, 59), zoneId))
    }
}
