package com.easytodo.wang.data.widget

import com.easytodo.wang.data.RecurrenceRule
import com.easytodo.wang.data.ReminderMode
import com.easytodo.wang.data.ReminderRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class WidgetAddTaskStateTest {
    private val zoneId = ZoneId.of("Asia/Shanghai")
    private val now = ZonedDateTime.of(2026, 12, 2, 10, 0, 0, 0, zoneId)

    private fun epochOf(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zoneId).toInstant().toEpochMilli()

    @Test
    fun parsesChineseTimeAndCleansTitle() {
        val state = WidgetAddTaskLogic.onTitleChanged(WidgetAddTaskState(), "明天下午3点开会", now)

        assertEquals(epochOf(2026, 12, 3, 15, 0), state.dueAtMillis)
        val params = WidgetAddTaskLogic.toParams(state, now)
        assertEquals("开会", params?.title)
        assertEquals(epochOf(2026, 12, 3, 15, 0), params?.dueAtMillis)
    }

    @Test
    fun dateOnlyWordUsesCurrentClock() {
        val state = WidgetAddTaskLogic.onTitleChanged(WidgetAddTaskState(), "明天去买菜", now)

        val params = WidgetAddTaskLogic.toParams(state, now)
        assertEquals("去买菜", params?.title)
        assertEquals(epochOf(2026, 12, 3, 10, 0), params?.dueAtMillis)
    }

    @Test
    fun plainTitleKeepsNoDueTime() {
        val state = WidgetAddTaskLogic.onTitleChanged(WidgetAddTaskState(), "给绿萝浇水", now)

        assertNull(state.dueAtMillis)
        assertEquals(ReminderRule(), state.reminder)
        assertEquals(RecurrenceRule.NONE, state.recurrence)
        assertEquals("给绿萝浇水", WidgetAddTaskLogic.toParams(state, now)?.title)
    }

    @Test
    fun manualDueTimeSurvivesLaterTitleChanges() {
        var state = WidgetAddTaskLogic.onTitleChanged(WidgetAddTaskState(), "明天开会", now)
        val manual = epochOf(2026, 12, 5, 18, 30)
        state = WidgetAddTaskLogic.withDue(state, manual)
        state = WidgetAddTaskLogic.onTitleChanged(state, "后天开会", now)

        assertEquals(manual, state.dueAtMillis)
        assertEquals(manual, WidgetAddTaskLogic.toParams(state, now)?.dueAtMillis)
        assertEquals("开会", WidgetAddTaskLogic.toParams(state, now)?.title)
    }

    @Test
    fun clearedManualDueTimeDoesNotGetParsedAgain() {
        var state = WidgetAddTaskLogic.onTitleChanged(WidgetAddTaskState(), "明天开会", now)
        state = WidgetAddTaskLogic.withDue(state, epochOf(2026, 12, 5, 18, 0))
        state = WidgetAddTaskLogic.withDue(state, null)
        state = WidgetAddTaskLogic.onTitleChanged(state, "明天开会", now)

        assertNull(state.dueAtMillis)
        assertNull(WidgetAddTaskLogic.toParams(state, now)?.dueAtMillis)
    }

    @Test
    fun removingTimeWordClearsParsedDueTime() {
        var state = WidgetAddTaskLogic.onTitleChanged(WidgetAddTaskState(), "明天开会", now)
        assertEquals(epochOf(2026, 12, 3, 10, 0), state.dueAtMillis)

        state = WidgetAddTaskLogic.onTitleChanged(state, "开会", now)
        assertNull(state.dueAtMillis)
    }

    @Test
    fun parsedReminderIsApplied() {
        val state = WidgetAddTaskLogic.onTitleChanged(WidgetAddTaskState(), "明天交周报 提前5分钟", now)

        val params = WidgetAddTaskLogic.toParams(state, now)
        assertEquals(ReminderRule(mode = ReminderMode.BEFORE_5_MINUTES), params?.reminder)
        assertEquals(epochOf(2026, 12, 3, 10, 0), params?.dueAtMillis)
    }

    @Test
    fun parsedRecurrenceIsApplied() {
        val state = WidgetAddTaskLogic.onTitleChanged(WidgetAddTaskState(), "每天给绿萝浇水", now)

        val params = WidgetAddTaskLogic.toParams(state, now)
        assertEquals(RecurrenceRule.DAILY, params?.recurrence)
        assertEquals("给绿萝浇水", params?.title)
    }

    @Test
    fun manualReminderWinsOverParsedReminder() {
        var state = WidgetAddTaskLogic.withReminder(
            WidgetAddTaskState(),
            ReminderRule(mode = ReminderMode.BEFORE_1_DAY),
        )
        state = WidgetAddTaskLogic.onTitleChanged(state, "明天交周报 提前5分钟", now)

        assertEquals(ReminderRule(mode = ReminderMode.BEFORE_1_DAY), state.reminder)
    }

    @Test
    fun manualRecurrenceWinsOverParsedRecurrence() {
        var state = WidgetAddTaskLogic.withRecurrence(WidgetAddTaskState(), RecurrenceRule.WEEKLY)
        state = WidgetAddTaskLogic.onTitleChanged(state, "每天给绿萝浇水", now)

        assertEquals(RecurrenceRule.WEEKLY, state.recurrence)
        assertEquals("给绿萝浇水", WidgetAddTaskLogic.toParams(state, now)?.title)
    }

    @Test
    fun noteIsTrimmed() {
        var state = WidgetAddTaskLogic.onTitleChanged(WidgetAddTaskState(), "开会", now)
        state = WidgetAddTaskLogic.withNote(state, "  带上资料  ")

        assertEquals("带上资料", WidgetAddTaskLogic.toParams(state, now)?.note)
    }

    @Test
    fun blankTitleProducesNoParams() {
        val state = WidgetAddTaskLogic.onTitleChanged(WidgetAddTaskState(), "   ", now)

        assertNull(WidgetAddTaskLogic.toParams(state, now))
    }
}
