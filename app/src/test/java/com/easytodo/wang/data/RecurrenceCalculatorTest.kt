package com.easytodo.wang.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class RecurrenceCalculatorTest {
    private val zoneId = ZoneId.of("UTC")

    @Test
    fun nextOccurrenceHandlesCalendarRules() {
        val base = at(LocalDate.of(2026, 1, 31), 9, 15)

        assertEquals(at(LocalDate.of(2026, 2, 1), 9, 15), RecurrenceCalculator.nextOccurrence(base, RecurrenceRule.DAILY, zoneId))
        assertEquals(at(LocalDate.of(2026, 2, 7), 9, 15), RecurrenceCalculator.nextOccurrence(base, RecurrenceRule.WEEKLY, zoneId))
        assertEquals(at(LocalDate.of(2026, 2, 28), 9, 15), RecurrenceCalculator.nextOccurrence(base, RecurrenceRule.MONTHLY, zoneId))
        assertEquals(at(LocalDate.of(2027, 1, 31), 9, 15), RecurrenceCalculator.nextOccurrence(base, RecurrenceRule.YEARLY, zoneId))
        assertNull(RecurrenceCalculator.nextOccurrence(base, RecurrenceRule.NONE, zoneId))
    }

    @Test
    fun workdaysAndHolidaysUseWeekendFallback() {
        val friday = at(LocalDate.of(2026, 11, 27), 18, 30)

        assertEquals(
            at(LocalDate.of(2026, 11, 30), 18, 30),
            RecurrenceCalculator.nextOccurrence(friday, RecurrenceRule.WORKDAYS, zoneId),
        )
        assertEquals(
            at(LocalDate.of(2026, 11, 28), 18, 30),
            RecurrenceCalculator.nextOccurrence(friday, RecurrenceRule.HOLIDAYS, zoneId),
        )
    }

    @Test
    fun holidayCalendarCanBeInjected() {
        val friday = at(LocalDate.of(2026, 11, 27), 9, 0)
        val calendar = HolidayCalendar { date -> date.dayOfWeek.value <= 5 && date != LocalDate.of(2026, 11, 30) }

        assertEquals(
            at(LocalDate.of(2026, 12, 1), 9, 0),
            RecurrenceCalculator.nextOccurrence(friday, RecurrenceRule.WORKDAYS, zoneId, calendar),
        )
    }

    @Test
    fun occursOnOnlyMatchesFutureOccurrences() {
        val base = at(LocalDate.of(2026, 11, 29), 9, 0)

        assertFalse(RecurrenceCalculator.occursOn(base, RecurrenceRule.DAILY, LocalDate.of(2026, 11, 29), zoneId))
        assertTrue(RecurrenceCalculator.occursOn(base, RecurrenceRule.DAILY, LocalDate.of(2026, 11, 30), zoneId))
        assertFalse(RecurrenceCalculator.occursOn(base, RecurrenceRule.WEEKLY, LocalDate.of(2026, 11, 30), zoneId))
        assertTrue(RecurrenceCalculator.occursOn(base, RecurrenceRule.WEEKLY, LocalDate.of(2026, 12, 6), zoneId))
        assertFalse(RecurrenceCalculator.occursOn(base, RecurrenceRule.NONE, LocalDate.of(2026, 11, 30), zoneId))
    }

    @Test
    fun occurrencesBetweenReturnsEachFutureInstanceInRange() {
        val base = at(LocalDate.of(2026, 11, 29), 9, 0)

        val occurrences = RecurrenceCalculator.occurrencesBetween(
            baseTimeMillis = base,
            rule = RecurrenceRule.DAILY,
            startDate = LocalDate.of(2026, 11, 30),
            endDate = LocalDate.of(2026, 12, 2),
            zoneId = zoneId,
        )

        assertEquals(
            listOf(
                at(LocalDate.of(2026, 11, 30), 9, 0),
                at(LocalDate.of(2026, 12, 1), 9, 0),
                at(LocalDate.of(2026, 12, 2), 9, 0),
            ),
            occurrences,
        )
    }

    private fun at(date: LocalDate, hour: Int, minute: Int): Long =
        date.atTime(hour, minute).atZone(zoneId).toInstant().toEpochMilli()
}
