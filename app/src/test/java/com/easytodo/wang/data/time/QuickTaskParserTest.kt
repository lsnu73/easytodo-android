package com.easytodo.wang.data.time

import com.easytodo.wang.data.RecurrenceRule
import com.easytodo.wang.data.ReminderMode
import com.easytodo.wang.data.ReminderRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class QuickTaskParserTest {
    private val now = ZonedDateTime.of(2026, 11, 18, 10, 0, 0, 0, ZoneId.of("Asia/Shanghai"))

    private fun parse(input: String) = QuickTaskParser.parse(input, now)

    private fun epochOf(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, now.zone).toInstant().toEpochMilli()

    @Test
    fun blankInputProducesEmptyTask() {
        val input = parse("   ")
        assertEquals("", input.title)
        assertNull(input.dueAtMillis)
        assertEquals(ReminderRule(), input.reminder)
        assertEquals(RecurrenceRule.NONE, input.recurrence)
    }

    @Test
    fun plainTitleIsKeptAsIs() {
        val input = parse("给绿萝浇水")
        assertEquals("给绿萝浇水", input.title)
        assertNull(input.dueAtMillis)
        assertEquals(ReminderRule(), input.reminder)
        assertEquals(RecurrenceRule.NONE, input.recurrence)
    }

    @Test
    fun parsesDateAndClockIntoDueTime() {
        val input = parse("明天下午3点开会")
        assertEquals("开会", input.title)
        assertEquals(epochOf(2026, 11, 19, 15, 0), input.dueAtMillis)
    }

    @Test
    fun dateOnlyUsesDefaultClock() {
        val input = parse("明天去买菜")
        assertEquals("去买菜", input.title)
        assertEquals(epochOf(2026, 11, 19, 9, 0), input.dueAtMillis)
    }

    @Test
    fun customDateOnlyTimeIsApplied() {
        val input = QuickTaskParser.parse("明天去买菜", now, LocalTime.of(14, 30))
        assertEquals(epochOf(2026, 11, 19, 14, 30), input.dueAtMillis)
    }

    @Test
    fun parsesReminderHint() {
        val input = parse("明天交周报 提前5分钟")
        assertEquals("交周报", input.title)
        assertEquals(epochOf(2026, 11, 19, 9, 0), input.dueAtMillis)
        assertEquals(ReminderRule(mode = ReminderMode.BEFORE_5_MINUTES), input.reminder)
    }

    @Test
    fun parsesRecurrenceHint() {
        val input = parse("每天给绿萝浇水")
        assertEquals("给绿萝浇水", input.title)
        assertEquals(RecurrenceRule.DAILY, input.recurrence)
    }
}
