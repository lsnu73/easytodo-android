package com.easytodo.wang.data.holiday

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class HolidayCalendarTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private var now = Instant.parse("2026-11-29T02:00:00Z")

    private fun calendar(
        file: File? = null,
        fetch: suspend (Int) -> List<HolidayApiEntry> = { emptyList() },
    ) = HolidayCalendar(file, { now }, ZoneOffset.UTC, fetch)

    private fun entry(year: Int, month: Int, day: Int, type: String = "holiday") =
        HolidayApiEntry(LocalDate.of(year, month, day), "测试", type)

    @Test
    fun builtinDataProvidesFallbackAndBadges() {
        val calendar = calendar()

        assertEquals(32, calendar.getYear(2026)?.holidays?.size)
        assertEquals(6, calendar.getYear(2026)?.adjustedWorkdays?.size)
        assertEquals(29, calendar.getYear(2027)?.holidays?.size)
        assertEquals(5, calendar.getYear(2027)?.adjustedWorkdays?.size)
        assertEquals(HolidayKind.Holiday, calendar.getKind(LocalDate.of(2026, 1, 1)))
        assertEquals(HolidayKind.AdjustedWorkday, calendar.getKind(LocalDate.of(2026, 1, 4)))
        assertEquals(HolidayKind.None, calendar.getKind(LocalDate.of(2026, 1, 5)))
        assertEquals("假", calendar.badgeText(LocalDate.of(2026, 1, 1)))
        assertEquals("班", calendar.badgeText(LocalDate.of(2026, 1, 4)))
        assertNull(calendar.badgeText(LocalDate.of(2026, 1, 5)))
        assertTrue(calendar.isWorkday(LocalDate.of(2026, 1, 4)))
        assertFalse(calendar.isWorkday(LocalDate.of(2026, 1, 1)))
        assertNull(calendar.badgeText(LocalDate.of(2028, 1, 1)))
        assertTrue(calendar.isWorkday(LocalDate.of(2028, 1, 3)))
        assertFalse(calendar.isWorkday(LocalDate.of(2028, 1, 2)))
    }

    @Test
    fun badgeTextMatchesAllKinds() {
        assertEquals("假", HolidayKind.Holiday.badgeText())
        assertEquals("班", HolidayKind.AdjustedWorkday.badgeText())
        assertNull(HolidayKind.None.badgeText())
    }

    @Test
    fun ensureYearUsesDataBeforeLastHolidayWithoutFetching() = runBlocking {
        var calls = 0
        val calendar = calendar { calls++; emptyList() }

        assertTrue(calendar.ensureYear(2027))
        assertEquals(0, calls)
    }

    @Test
    fun ensureYearFetchesOnLastHolidayAndPersistsNewData() = runBlocking {
        now = Instant.parse("2027-10-07T02:00:00Z")
        var calls = 0
        val file = temporaryFolder.newFile("holidays-cache.json")
        val calendar = calendar(file) { year -> calls++; listOf(entry(year, 10, 8)) }

        assertTrue(calendar.ensureYear(2027))
        assertEquals(1, calls)
        assertEquals(HolidayKind.Holiday, calendar.getKind(LocalDate.of(2027, 10, 8)))
        assertFalse(File(file.parentFile, "${file.name}.tmp").exists())

        val restored = calendar(file)
        assertEquals(HolidayKind.Holiday, restored.getKind(LocalDate.of(2027, 10, 8)))
        assertEquals(32, restored.getYear(2026)?.holidays?.size)
    }

    @Test
    fun failedEnsureKeepsFallbackAndWaitsSixtySeconds() = runBlocking {
        var calls = 0
        val calendar = calendar { calls++; throw IllegalStateException("offline") }

        assertTrue(calendar.ensureYear(2026))
        assertTrue(calendar.ensureYear(2026))
        assertEquals(1, calls)
        assertEquals(HolidayKind.Holiday, calendar.getKind(LocalDate.of(2026, 1, 1)))

        now = now.plusSeconds(61)
        assertTrue(calendar.ensureYear(2026))
        assertEquals(2, calls)
    }

    @Test
    fun emptyApiResponseIsFailureForUnknownYearAndRetriesAfterCooldown() = runBlocking {
        var calls = 0
        val calendar = calendar { calls++; emptyList() }

        assertFalse(calendar.ensureYear(2028))
        assertFalse(calendar.ensureYear(2028))
        assertEquals(1, calls)
        now = now.plusSeconds(61)
        assertFalse(calendar.ensureYear(2028))
        assertEquals(2, calls)
    }

    @Test
    fun concurrentEnsureOnlyFetchesOnce() = runBlocking {
        var calls = 0
        val calendar = calendar { year ->
            calls++
            delay(50)
            listOf(entry(year, 12, 31))
        }

        val results = (1..12).map { async { calendar.ensureYear(2028) } }.awaitAll()
        assertTrue(results.all { it })
        assertEquals(1, calls)
    }

    @Test
    fun failedManualRefreshConsumesAndPersistsDailyQuota() = runBlocking {
        var calls = 0
        val file = temporaryFolder.newFile("holidays-cache.json")
        val calendar = calendar(file) { calls++; throw IllegalStateException("offline") }

        assertEquals(ManualFetchResult.Failed, calendar.manualRefresh(2026))
        assertEquals(ManualFetchResult.AlreadyFetchedToday, calendar.manualRefresh(2026))
        assertEquals(1, calls)
        assertEquals(LocalDate.of(2026, 11, 29), calendar.state.value.lastManualFetch)
        assertTrue(calendar.state.value.manualFetchFailed)
        assertFalse(calendar.state.value.manualFetchInProgress)
        assertEquals(HolidayKind.Holiday, calendar.getKind(LocalDate.of(2026, 1, 1)))

        val restored = calendar(file)
        assertEquals(ManualFetchResult.AlreadyFetchedToday, restored.manualRefresh(2026))
        assertEquals(1, calls)

        now = now.plusSeconds(24 * 60 * 60)
        assertEquals(ManualFetchResult.Failed, restored.manualRefresh(2026))
        assertEquals(2, calls)
    }

    @Test
    fun emptyManualRefreshIsFailureAndConsumesQuota() = runBlocking {
        var calls = 0
        val calendar = calendar { calls++; emptyList() }

        assertEquals(ManualFetchResult.Failed, calendar.manualRefresh(2027))
        assertEquals(ManualFetchResult.AlreadyFetchedToday, calendar.manualRefresh(2027))
        assertEquals(1, calls)
        assertEquals(HolidayKind.Holiday, calendar.getKind(LocalDate.of(2027, 1, 1)))
    }

    @Test
    fun successfulManualRefreshBypassesFreshnessAndPersistsQuota() = runBlocking {
        var calls = 0
        val file = temporaryFolder.newFile("holidays-cache.json")
        val calendar = calendar(file) { year -> calls++; listOf(entry(year, 12, 31, "workday")) }

        assertEquals(ManualFetchResult.Success, calendar.manualRefresh(2027))
        assertEquals(1, calls)
        assertEquals(HolidayKind.AdjustedWorkday, calendar.getKind(LocalDate.of(2027, 12, 31)))
        assertFalse(calendar.state.value.manualFetchFailed)
        assertEquals(ManualFetchResult.AlreadyFetchedToday, calendar.manualRefresh(2027))
        assertEquals(1, calls)

        val restored = calendar(file)
        assertEquals(HolidayKind.AdjustedWorkday, restored.getKind(LocalDate.of(2027, 12, 31)))
        assertEquals(LocalDate.of(2026, 11, 29), restored.state.value.lastManualFetch)
    }

    @Test
    fun concurrentManualRefreshConsumesOneQuota() = runBlocking {
        var calls = 0
        val calendar = calendar { year -> calls++; delay(50); listOf(entry(year, 12, 31)) }

        val results = (1..8).map { async { calendar.manualRefresh(2028) } }.awaitAll()
        assertEquals(1, results.count { it == ManualFetchResult.Success })
        assertEquals(7, results.count { it == ManualFetchResult.AlreadyFetchedToday })
        assertEquals(1, calls)
        assertFalse(calendar.state.value.manualFetchInProgress)
    }

    @Test
    fun corruptCacheIsIgnoredAndBuiltinRemainsAvailable() {
        val file = temporaryFolder.newFile("holidays-cache.json")
        file.writeText("{ broken")

        val calendar = calendar(file)
        assertNull(calendar.state.value.lastManualFetch)
        assertEquals(HolidayKind.Holiday, calendar.getKind(LocalDate.of(2027, 1, 1)))
    }

    @Test
    fun cacheDropsBadDatesAndLoadsQuota() {
        val file = temporaryFolder.newFile("holidays-cache.json")
        file.writeText(
            """
            {
              "lastManualFetch": "2026-11-29",
              "years": {
                "2028": {
                  "holidays": ["2028-01-01", "bad", null, 7],
                  "workdays": ["2028-01-02"]
                },
                "invalid": {"holidays": [], "workdays": []}
              }
            }
            """.trimIndent(),
        )

        val calendar = calendar(file)
        assertEquals(HolidayKind.Holiday, calendar.getKind(LocalDate.of(2028, 1, 1)))
        assertEquals(HolidayKind.AdjustedWorkday, calendar.getKind(LocalDate.of(2028, 1, 2)))
        assertEquals(LocalDate.of(2026, 11, 29), calendar.state.value.lastManualFetch)
    }
}
