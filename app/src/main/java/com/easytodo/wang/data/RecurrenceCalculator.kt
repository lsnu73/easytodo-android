package com.easytodo.wang.data

import java.time.LocalDate
import java.time.ZoneId

fun interface HolidayCalendar {
    fun isWorkday(date: LocalDate): Boolean
}

object WeekendHolidayCalendar : HolidayCalendar {
    override fun isWorkday(date: LocalDate): Boolean = date.dayOfWeek.value <= 5
}

object RecurrenceCalculator {
    const val SCAN_LIMIT_DAYS = 400

    fun nextOccurrence(
        baseTimeMillis: Long,
        rule: RecurrenceRule,
        zoneId: ZoneId = ZoneId.systemDefault(),
        holidayCalendar: HolidayCalendar = WeekendHolidayCalendar,
    ): Long? {
        val base = java.time.Instant.ofEpochMilli(baseTimeMillis).atZone(zoneId)
        return when (rule) {
            RecurrenceRule.NONE -> null
            RecurrenceRule.DAILY -> base.plusDays(1)
            RecurrenceRule.WEEKLY -> base.plusWeeks(1)
            RecurrenceRule.MONTHLY -> base.plusMonths(1)
            RecurrenceRule.YEARLY -> base.plusYears(1)
            RecurrenceRule.WORKDAYS -> advanceToMatchingDate(base) {
                holidayCalendar.isWorkday(it)
            }
            RecurrenceRule.HOLIDAYS -> advanceToMatchingDate(base) {
                !holidayCalendar.isWorkday(it)
            }
        }?.toInstant()?.toEpochMilli()
    }

    fun occursOn(
        baseTimeMillis: Long,
        rule: RecurrenceRule,
        date: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault(),
        holidayCalendar: HolidayCalendar = WeekendHolidayCalendar,
    ): Boolean {
        if (rule == RecurrenceRule.NONE) return false
        val baseDate = java.time.Instant.ofEpochMilli(baseTimeMillis).atZone(zoneId).toLocalDate()
        if (date <= baseDate) return false

        var cursor = baseTimeMillis
        repeat(SCAN_LIMIT_DAYS) {
            val next = nextOccurrence(cursor, rule, zoneId, holidayCalendar) ?: return false
            val nextDate = java.time.Instant.ofEpochMilli(next).atZone(zoneId).toLocalDate()
            if (nextDate == date) return true
            if (nextDate > date) return false
            cursor = next
        }
        return false
    }

    fun occurrencesBetween(
        baseTimeMillis: Long,
        rule: RecurrenceRule,
        startDate: LocalDate,
        endDate: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault(),
        holidayCalendar: HolidayCalendar = WeekendHolidayCalendar,
    ): List<Long> {
        if (rule == RecurrenceRule.NONE || startDate.isAfter(endDate)) return emptyList()

        val occurrences = mutableListOf<Long>()
        var cursor = baseTimeMillis
        repeat(SCAN_LIMIT_DAYS) {
            val next = nextOccurrence(cursor, rule, zoneId, holidayCalendar) ?: return occurrences
            val nextDate = java.time.Instant.ofEpochMilli(next).atZone(zoneId).toLocalDate()
            if (nextDate.isAfter(endDate)) return occurrences
            if (!nextDate.isBefore(startDate)) occurrences += next
            cursor = next
        }
        return occurrences
    }

    private fun advanceToMatchingDate(
        base: java.time.ZonedDateTime,
        predicate: (LocalDate) -> Boolean,
    ): java.time.ZonedDateTime? {
        val baseDate = base.toLocalDate()
        for (days in 1..SCAN_LIMIT_DAYS) {
            val candidateDate = baseDate.plusDays(days.toLong())
            if (predicate(candidateDate)) {
                return base.plusDays(days.toLong())
            }
        }
        return null
    }
}
