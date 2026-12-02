package com.easytodo.wang.sync

import com.easytodo.wang.data.RecurrenceRule
import com.easytodo.wang.data.ReminderMode
import com.easytodo.wang.data.ReminderRule
import com.easytodo.wang.data.ReminderUnit
import com.easytodo.wang.data.TaskKind
import com.easytodo.wang.data.TodoTask
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncMappingTest {
    @Test
    fun taskRoundTripKeepsSyncedFields() {
        val due = Instant.parse("2026-12-03T08:30:00Z").toEpochMilli()
        val updated = Instant.parse("2026-12-02T04:51:00Z").toEpochMilli()
        val task = TodoTask(
            id = "task-1",
            title = "同步任务",
            note = "备注",
            dueAtMillis = due,
            createdAtMillis = updated - 1000,
            updatedAtMillis = updated,
            completedAtMillis = updated,
            reminder = ReminderRule(ReminderMode.CUSTOM, customAmount = 30, customUnit = ReminderUnit.MINUTE),
            snoozedReminderAtMillis = due - 60_000,
            recurrence = RecurrenceRule.WEEKLY,
            parentId = "parent-1",
            prerequisiteIds = listOf("pre-1", "pre-2"),
            kind = TaskKind.STEP,
        )

        val dto = task.toSyncDto("device-1")
        assertEquals("Step", dto.kind)
        assertEquals("Completed", dto.status)
        assertEquals("Weekly", dto.recurrence)
        assertEquals("device-1", dto.deviceId)
        assertEquals(due.toIsoString(), dto.dueAt)

        val restored = dto.toTask(updated)
        assertEquals(task.id, restored.id)
        assertEquals(task.title, restored.title)
        assertEquals(task.note, restored.note)
        assertEquals(task.dueAtMillis, restored.dueAtMillis)
        assertEquals(task.updatedAtMillis, restored.updatedAtMillis)
        assertEquals(task.snoozedReminderAtMillis, restored.snoozedReminderAtMillis)
        assertEquals(task.parentId, restored.parentId)
        assertEquals(task.prerequisiteIds, restored.prerequisiteIds)
        assertEquals(TaskKind.STEP, restored.kind)
        assertEquals(RecurrenceRule.WEEKLY, restored.recurrence)
        assertEquals(ReminderMode.CUSTOM, restored.reminder.mode)
        assertEquals(30, restored.reminder.customAmount)
        assertEquals(ReminderUnit.MINUTE, restored.reminder.customUnit)
        assertTrue(restored.isCompleted)
    }

    @Test
    fun reminderNoneBecomesNullAndDeletedTombstoneSurvives() {
        val task = TodoTask(
            id = "task-2",
            title = "删除任务",
            createdAtMillis = 1L,
            updatedAtMillis = 2L,
            deletedAtMillis = 3L,
        )

        val dto = task.toSyncDto("device-1")
        assertNull(dto.reminder)
        assertEquals(3L, parseIsoMillis(dto.deletedAt))
        assertEquals("None", dto.recurrence)
        assertEquals("Active", dto.status)

        val restored = dto.toTask(2L)
        assertTrue(restored.isDeleted)
        assertEquals(ReminderMode.NONE, restored.reminder.mode)
        assertEquals(3L, restored.deletedAtMillis)
    }

    @Test
    fun beforeOneDayMapsToCustomDayOffset() {
        val dto = ReminderRule(ReminderMode.BEFORE_1_DAY).toSyncDto()
        assertEquals("Custom", dto?.mode)
        assertEquals("1.00:00:00", dto?.customOffset)
        assertEquals(24L * 60L, parseTimeSpanMinutes(dto?.customOffset))
    }

    @Test
    fun timeSpanFormatMatchesDotNetRuntime() {
        assertEquals("00:05:00", formatTimeSpan(5))
        assertEquals("01:00:00", formatTimeSpan(60))
        assertEquals("1.00:00:00", formatTimeSpan(24L * 60L))
        assertEquals(5L, parseTimeSpanMinutes("00:05:00"))
        assertEquals(60L, parseTimeSpanMinutes("01:00:00"))
        assertEquals(24L * 60L, parseTimeSpanMinutes("1.00:00:00"))
    }

    @Test
    fun isoParsingAcceptsOffsetFormat() {
        assertEquals(
            Instant.parse("2026-12-02T12:51:00+08:00").toEpochMilli(),
            parseIsoMillis("2026-12-02T12:51:00+08:00"),
        )
        assertNull(parseIsoMillis(""))
        assertNull(parseIsoMillis("not-a-time"))
    }
}