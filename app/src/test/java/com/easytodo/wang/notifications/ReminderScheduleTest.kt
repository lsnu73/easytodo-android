package com.easytodo.wang.notifications

import com.easytodo.wang.data.RecurrenceRule
import com.easytodo.wang.data.ReminderMode
import com.easytodo.wang.data.ReminderRule
import com.easytodo.wang.data.TodoTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderScheduleTest {
    private val now = 1_000_000L

    @Test
    fun futureReminderIsScheduled() {
        val task = task("task-1", dueAt = now + 600_000L)

        val alarms = planReminderAlarms(listOf(task), now)

        assertEquals(listOf(ReminderAlarm(task.id, now + 300_000L)), alarms)
    }

    @Test
    fun snoozedTimeOverridesTheOriginalRule() {
        val task = task("task-1", dueAt = now + 600_000L)
            .copy(snoozedReminderAtMillis = now + 420_000L)

        val alarms = planReminderAlarms(listOf(task), now)

        assertEquals(listOf(ReminderAlarm(task.id, now + 420_000L)), alarms)
    }

    @Test
    fun inactivePastAndReminderFreeTasksAreExcluded() {
        val active = task("active", dueAt = now + 600_000L)
        val tasks = listOf(
            active,
            task("completed", dueAt = now + 600_000L).copy(completedAtMillis = now),
            task("deleted", dueAt = now + 600_000L).copy(deletedAtMillis = now),
            task("past", dueAt = now),
            task("undated", dueAt = null),
            task("disabled", dueAt = now + 600_000L).copy(reminder = ReminderRule()),
        )

        val alarms = planReminderAlarms(tasks, now)

        assertEquals(listOf(ReminderAlarm(active.id, now + 300_000L)), alarms)
    }

    @Test
    fun alarmsAreOrderedByTriggerTime() {
        val later = task("later", dueAt = now + 1_200_000L)
        val earlier = task("earlier", dueAt = now + 600_000L)

        val alarms = planReminderAlarms(listOf(later, earlier), now)

        assertTrue(alarms[0].triggerAtMillis < alarms[1].triggerAtMillis)
    }

    private fun task(id: String, dueAt: Long?): TodoTask = TodoTask(
        id = id,
        title = id,
        dueAtMillis = dueAt,
        createdAtMillis = now,
        updatedAtMillis = now,
        reminder = ReminderRule(mode = ReminderMode.BEFORE_5_MINUTES),
        recurrence = RecurrenceRule.NONE,
    )
}
