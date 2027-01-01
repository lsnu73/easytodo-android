package com.easytodo.wang.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class TaskCompletionTest {
    private val zoneId = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 11, 29)
    private val now = today.atTime(12, 0).atZone(zoneId).toInstant().toEpochMilli()

    @Test
    fun plainTaskIsCompletedInPlace() {
        val task = task("写周报", atDate(today), recurrence = RecurrenceRule.NONE)
        val reminder = ReminderRule(ReminderMode.ON_TIME)
        val withReminder = task.copy(reminder = reminder, snoozedReminderAtMillis = now - 1_000L)

        val result = TaskCompletion.complete(withReminder, now, null, historyTaskId = "history")

        assertEquals(1, result.size)
        val completed = result.single()
        assertEquals(task.id, completed.id)
        assertEquals(now, completed.completedAtMillis)
        assertEquals(now, completed.updatedAtMillis)
        assertEquals(atDate(today), completed.dueAtMillis)
        assertEquals(reminder, completed.reminder)
    }

    @Test
    fun recurringTaskAdvancesAndKeepsTheFinishedOccurrence() {
        val task = task("每日站会", atDate(today), recurrence = RecurrenceRule.DAILY)
        val next = RecurrenceCalculator.nextOccurrence(atDate(today), RecurrenceRule.DAILY, zoneId)

        val (advanced, history) = TaskCompletion.complete(task, now, next, historyTaskId = "history")

        assertEquals(atDate(today), task.dueAtMillis)
        assertEquals(next, advanced.dueAtMillis)
        assertNull(advanced.completedAtMillis)
        assertEquals(RecurrenceRule.DAILY, advanced.recurrence)

        assertEquals("history", history.id)
        assertNotEquals(advanced.id, history.id)
        assertEquals("每日站会", history.title)
        assertEquals(atDate(today), history.dueAtMillis)
        assertEquals(now, history.completedAtMillis)
        assertEquals(now, history.updatedAtMillis)
        assertEquals(RecurrenceRule.NONE, history.recurrence)
        assertTrue(history.isCompleted)
    }

    @Test
    fun finishedOccurrenceDropsReminderAndBlockingRelations() {
        val task = task("每日站会", atDate(today), recurrence = RecurrenceRule.DAILY).copy(
            reminder = ReminderRule(ReminderMode.BEFORE_5_MINUTES),
            snoozedReminderAtMillis = now + 60_000L,
            prerequisiteIds = listOf("other"),
        )
        val next = RecurrenceCalculator.nextOccurrence(atDate(today), RecurrenceRule.DAILY, zoneId)

        val (advanced, history) = TaskCompletion.complete(task, now, next, historyTaskId = "history")

        assertNull(advanced.snoozedReminderAtMillis)
        assertEquals(ReminderRule(ReminderMode.BEFORE_5_MINUTES), advanced.reminder)
        assertNull(history.snoozedReminderAtMillis)
        assertEquals(ReminderRule(), history.reminder)
        assertTrue(history.prerequisiteIds.isEmpty())
    }

    @Test
    fun undatedRecurringTaskStillLeavesAFinishedOccurrence() {
        val task = task("每天喝水", null, recurrence = RecurrenceRule.DAILY)
        val next = RecurrenceCalculator.nextOccurrence(now, RecurrenceRule.DAILY, zoneId)

        val (advanced, history) = TaskCompletion.complete(task, now, next, historyTaskId = "history")

        assertEquals(next, advanced.dueAtMillis)
        assertNull(history.dueAtMillis)
        assertEquals(now, history.completedAtMillis)
        assertTrue(TaskQueries.completedOn(history, today, zoneId))
    }

    private fun atDate(date: LocalDate): Long =
        date.atTime(8, 0).atZone(zoneId).toInstant().toEpochMilli()

    private fun task(
        title: String,
        dueAtMillis: Long?,
        recurrence: RecurrenceRule = RecurrenceRule.NONE,
    ) = TodoTask(
        id = title,
        title = title,
        dueAtMillis = dueAtMillis,
        createdAtMillis = 1L,
        updatedAtMillis = 1L,
        recurrence = recurrence,
    )
}
