package com.easytodo.wang.data.time

import com.easytodo.wang.data.RecurrenceRule
import com.easytodo.wang.data.ReminderMode
import com.easytodo.wang.data.ReminderRule
import com.easytodo.wang.data.ReminderUnit
import java.time.LocalTime
import java.time.ZonedDateTime

data class QuickTaskInput(
    val title: String,
    val dueAtMillis: Long?,
    val reminder: ReminderRule,
    val recurrence: RecurrenceRule,
)

object QuickTaskParser {
    fun parse(
        raw: String,
        now: ZonedDateTime,
        dateOnlyTime: LocalTime = LocalTime.of(9, 0),
    ): QuickTaskInput {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return QuickTaskInput("", null, ReminderRule(), RecurrenceRule.NONE)
        }
        val result = NaturalTimeParser.parse(trimmed, now, dateOnlyTime)
        val recognized = result.status != NaturalTimeStatus.NotRecognized
        val title = if (recognized && result.cleanedText.isNotBlank()) result.cleanedText else trimmed
        return QuickTaskInput(
            title = title,
            dueAtMillis = if (recognized) result.time?.toInstant()?.toEpochMilli() else null,
            reminder = if (recognized) result.reminder?.toReminderRule() ?: ReminderRule() else ReminderRule(),
            recurrence = if (recognized) result.recurrence.toRecurrenceRule() else RecurrenceRule.NONE,
        )
    }

    private fun ReminderHint.toReminderRule(): ReminderRule = when {
        amount == 0 -> ReminderRule(mode = ReminderMode.ON_TIME)
        amount == 5 && unit == com.easytodo.wang.data.time.ReminderUnit.Minute ->
            ReminderRule(mode = ReminderMode.BEFORE_5_MINUTES)
        amount == 1 && unit == com.easytodo.wang.data.time.ReminderUnit.Hour ->
            ReminderRule(mode = ReminderMode.BEFORE_1_HOUR)
        amount == 1 && unit == com.easytodo.wang.data.time.ReminderUnit.Day ->
            ReminderRule(mode = ReminderMode.BEFORE_1_DAY)
        else -> ReminderRule(
            mode = ReminderMode.CUSTOM,
            customAmount = amount.coerceAtLeast(1),
            customUnit = when (unit) {
                com.easytodo.wang.data.time.ReminderUnit.Minute -> ReminderUnit.MINUTE
                com.easytodo.wang.data.time.ReminderUnit.Hour -> ReminderUnit.HOUR
                com.easytodo.wang.data.time.ReminderUnit.Day -> ReminderUnit.DAY
            },
        )
    }

    private fun RecurrenceHint.toRecurrenceRule(): RecurrenceRule = when (this) {
        RecurrenceHint.None -> RecurrenceRule.NONE
        RecurrenceHint.Daily -> RecurrenceRule.DAILY
        RecurrenceHint.Weekly -> RecurrenceRule.WEEKLY
        RecurrenceHint.Monthly -> RecurrenceRule.MONTHLY
        RecurrenceHint.Yearly -> RecurrenceRule.YEARLY
        RecurrenceHint.WorkdaysOnly -> RecurrenceRule.WORKDAYS
        RecurrenceHint.HolidaysOnly -> RecurrenceRule.HOLIDAYS
    }
}
