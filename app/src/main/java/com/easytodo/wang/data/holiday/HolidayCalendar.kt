package com.easytodo.wang.data.holiday

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 与电脑端 HolidayCalendar 相同的角标语义：调休上班优先于放假，未知年份不标角标。 */
enum class HolidayKind {
    None,
    Holiday,
    AdjustedWorkday,
}

/** 日格角标纯展示规则，供 Compose 与单元测试共用。 */
fun HolidayKind.badgeText(): String? = when (this) {
    HolidayKind.Holiday -> "假"
    HolidayKind.AdjustedWorkday -> "班"
    HolidayKind.None -> null
}

/** 一年的官方放假与调休上班日期。 */
data class HolidayYear(
    val year: Int,
    val holidays: Set<LocalDate>,
    val adjustedWorkdays: Set<LocalDate>,
) {
    init {
        require(year in 1..9999)
        require(holidays.all { it.year == year })
        require(adjustedWorkdays.all { it.year == year })
    }

    val lastHoliday: LocalDate?
        get() = holidays.maxOrNull()

    fun isWorkday(date: LocalDate): Boolean =
        adjustedWorkdays.contains(date) ||
            (date.dayOfWeek.value !in 6..7 && !holidays.contains(date))

    fun isRestDay(date: LocalDate): Boolean = !isWorkday(date)
}

/** 手动刷新结果；成功与失败都消耗当天额度。 */
enum class ManualFetchResult {
    Success,
    Failed,
    AlreadyFetchedToday,
}

/** Compose 可收集的不可变快照；years 只包含已加载年份。 */
data class HolidayState(
    val years: Map<Int, HolidayYear> = emptyMap(),
    val lastManualFetch: LocalDate? = null,
    val manualFetchInProgress: Boolean = false,
    val manualFetchFailed: Boolean = false,
)

/**
 * 线程安全的手机端节假日日历。内置 2026/2027 数据兜底，缓存位于应用私有目录；
 * 所有网络、文件与解析失败均降级保留现有数据，不向 UI 抛异常（调用方取消除外）。
 */
class HolidayCalendar internal constructor(
    private val cacheFile: File?,
    private val clock: () -> Instant,
    private val zoneId: ZoneId,
    private val fetcher: suspend (Int) -> List<HolidayApiEntry>,
) {
    constructor(
        cacheFile: File? = null,
        clock: () -> Instant = Instant::now,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ) : this(cacheFile, clock, zoneId, ::fetchHolidayYearSuspend)

    private val cache = cacheFile?.let(::HolidayCache)
    private val loadedCache = cache?.load()
    private val stateMutex = Mutex()
    private val fetchMutex = Mutex()
    private val failedAt = mutableMapOf<Int, Instant>()
    private val _state = MutableStateFlow(
        HolidayState(
            years = builtinYears() + loadedCache?.years.orEmpty(),
            lastManualFetch = loadedCache?.lastManualFetch,
        ),
    )

    /** 收集此 Flow 即可在自动/手动拉取成功后刷新日格角标。 */
    val state: StateFlow<HolidayState> = _state.asStateFlow()

    fun getYear(year: Int): HolidayYear? = state.value.years[year]

    fun getKind(date: LocalDate): HolidayKind {
        val year = getYear(date.year) ?: return HolidayKind.None
        return when {
            date in year.adjustedWorkdays -> HolidayKind.AdjustedWorkday
            date in year.holidays -> HolidayKind.Holiday
            else -> HolidayKind.None
        }
    }

    fun isWorkday(date: LocalDate): Boolean =
        getYear(date.year)?.isWorkday(date) ?: (date.dayOfWeek.value !in 6..7)

    fun isRestDay(date: LocalDate): Boolean = !isWorkday(date)

    fun badgeText(date: LocalDate): String? = getKind(date).badgeText()

    /**
     * 该年已有数据且今天早于最后放假日时直接复用，否则自动拉取。
     * 无数据、已到期或失败后有 60 秒重试冷却；返回当前是否有可用年份数据。
     */
    suspend fun ensureYear(year: Int): Boolean {
        require(year in 1..9999)
        val today = today()
        stateMutex.withLock {
            if (isFreshLocked(year, today) || inFailureWindowLocked(year)) {
                return hasYearLocked(year)
            }
        }
        return fetchMutex.withLock {
            stateMutex.withLock {
                if (isFreshLocked(year, today) || inFailureWindowLocked(year)) {
                    return@withLock hasYearLocked(year)
                }
            }
            try {
                fetchAndApply(year)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                stateMutex.withLock { failedAt[year] = now() }
            }
            stateMutex.withLock { hasYearLocked(year) }
        }
    }

    /**
     * 强制刷新并绕过有效期/失败冷却；lastManualFetch 等于今天时不发请求。
     * 额度在请求前写入内存与缓存，因此失败也消耗，进程重启后仍然有效。
     */
    suspend fun manualRefresh(year: Int): ManualFetchResult {
        require(year in 1..9999)
        val today = today()
        stateMutex.withLock {
            if (_state.value.lastManualFetch == today) return ManualFetchResult.AlreadyFetchedToday
            _state.value = _state.value.copy(
                lastManualFetch = today,
                manualFetchInProgress = true,
                manualFetchFailed = false,
            )
            persistLocked()
        }

        var succeeded = false
        try {
            fetchMutex.withLock { succeeded = fetchAndApply(year) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            succeeded = false
        } finally {
            withContext(NonCancellable) {
                stateMutex.withLock {
                    if (!succeeded) failedAt[year] = now()
                    _state.value = _state.value.copy(
                        manualFetchInProgress = false,
                        manualFetchFailed = !succeeded,
                    )
                    persistLocked()
                }
            }
        }
        return if (succeeded) ManualFetchResult.Success else ManualFetchResult.Failed
    }

    private suspend fun fetchAndApply(year: Int): Boolean {
        val entries = withContext(Dispatchers.IO) { fetcher(year) }
            .filter { it.date.year == year }
        if (entries.isEmpty()) return false
        val holidays = entries.filter { it.type.equals("holiday", ignoreCase = true) }
            .map { it.date }.toSet()
        val workdays = entries.filter { it.type.equals("workday", ignoreCase = true) }
            .map { it.date }.toSet()
        if (holidays.isEmpty() && workdays.isEmpty()) return false
        val entry = HolidayYear(year, holidays, workdays)
        stateMutex.withLock {
            _state.value = _state.value.copy(
                years = _state.value.years + (year to entry),
                manualFetchFailed = false,
            )
            failedAt.remove(year)
            persistLocked()
        }
        return true
    }

    private fun isFreshLocked(year: Int, today: LocalDate): Boolean =
        state.value.years[year]?.lastHoliday?.let { today < it } == true

    private fun inFailureWindowLocked(year: Int): Boolean {
        val failed = failedAt[year] ?: return false
        return Duration.between(failed, now()) < FETCH_RETRY_AFTER
    }

    private fun hasYearLocked(year: Int): Boolean = state.value.years.containsKey(year)

    private suspend fun persistLocked() {
        cache ?: return
        val years = state.value.years
        val lastManualFetch = state.value.lastManualFetch
        withContext(Dispatchers.IO) { cache.write(years, lastManualFetch) }
    }

    private fun now(): Instant = clock()

    private fun today(): LocalDate = LocalDate.ofInstant(now(), zoneId)

    companion object {
        private val FETCH_RETRY_AFTER = Duration.ofSeconds(60)

        /** 唯一默认缓存文件名，调用方传入 context.filesDir 即可。 */
        const val CACHE_FILE_NAME = "holidays-cache.json"

        fun fromContext(context: Context): HolidayCalendar =
            HolidayCalendar(File(context.filesDir, CACHE_FILE_NAME))

        internal const val BUILTIN_JSON = """
            {
              "years": {
                "2026": {
                  "holidays": [
                    "2026-01-01", "2026-01-02", "2026-01-03",
                    "2026-02-15", "2026-02-16", "2026-02-17", "2026-02-18", "2026-02-19",
                    "2026-02-20", "2026-02-21", "2026-02-22", "2026-02-23",
                    "2026-04-04", "2026-04-05", "2026-04-06",
                    "2026-05-01", "2026-05-02", "2026-05-03", "2026-05-04", "2026-05-05",
                    "2026-06-19", "2026-06-20", "2026-06-21",
                    "2026-09-25", "2026-09-26", "2026-09-27",
                    "2026-10-01", "2026-10-02", "2026-10-03", "2026-10-04", "2026-10-05",
                    "2026-10-06", "2026-10-07"
                  ],
                  "workdays": ["2026-01-04", "2026-02-14", "2026-02-28", "2026-05-09", "2026-09-20", "2026-10-10"]
                },
                "2027": {
                  "holidays": [
                    "2027-01-01", "2027-01-02", "2027-01-03",
                    "2027-02-05", "2027-02-06", "2027-02-07", "2027-02-08", "2027-02-09",
                    "2027-02-10", "2027-02-11", "2027-02-12", "2027-02-13",
                    "2027-04-03", "2027-04-04", "2027-04-05",
                    "2027-05-01", "2027-05-02", "2027-05-03", "2027-05-04", "2027-05-05",
                    "2027-06-09", "2027-09-15",
                    "2027-10-01", "2027-10-02", "2027-10-03", "2027-10-04", "2027-10-05",
                    "2027-10-06", "2027-10-07"
                  ],
                  "workdays": ["2027-01-31", "2027-02-14", "2027-05-08", "2027-09-26", "2027-10-09"]
                }
              }
            }
        """

        private fun builtinYears(): Map<Int, HolidayYear> {
            val document = Json.decodeFromString<HolidayCacheDocument>(BUILTIN_JSON)
            return document.years.map { (year, value) ->
                year to HolidayYear(
                    year,
                    value.holidays.map(LocalDate::parse).toSet(),
                    value.workdays.map(LocalDate::parse).toSet(),
                )
            }.toMap()
        }
    }
}
