package com.easytodo.wang.data.time

import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime

enum class NaturalTimeStatus {
    Parsed,
    PastTime,
    NotRecognized,
    Ambiguous,
}

enum class ReminderUnit {
    Minute,
    Hour,
    Day,
}

enum class RecurrenceHint {
    None,
    Daily,
    Weekly,
    Monthly,
    Yearly,
    WorkdaysOnly,
    HolidaysOnly,
}

data class ReminderHint(
    val custom: Boolean,
    val amount: Int,
    val unit: ReminderUnit,
) {
    companion object {
        val OnTime = ReminderHint(false, 0, ReminderUnit.Minute)
        val Before5Minutes = ReminderHint(false, 5, ReminderUnit.Minute)
        val Before1Hour = ReminderHint(false, 1, ReminderUnit.Hour)
    }
}

enum class ParsedSegmentKind {
    Time,
    Reminder,
    Recurrence,
}

// 片段范围使用原始输入的下标，左闭右开。
data class ParsedSegment(
    val start: Int,
    val endExclusive: Int,
    val kind: ParsedSegmentKind,
)

data class ParsedTextPiece(
    val text: String,
    val kind: ParsedSegmentKind?,
)

fun splitParsedText(text: String, segments: List<ParsedSegment>): List<ParsedTextPiece> {
    val pieces = mutableListOf<ParsedTextPiece>()
    var cursor = 0
    segments.sortedBy { it.start }.forEach { segment ->
        val start = segment.start.coerceIn(cursor, text.length)
        val end = segment.endExclusive.coerceIn(start, text.length)
        if (start > cursor) pieces += ParsedTextPiece(text.substring(cursor, start), null)
        if (end > start) pieces += ParsedTextPiece(text.substring(start, end), segment.kind)
        cursor = end
    }
    if (cursor < text.length) pieces += ParsedTextPiece(text.substring(cursor), null)
    return pieces
}

data class NaturalTimeResult(
    val time: ZonedDateTime?,
    val matchedText: String?,
    val status: NaturalTimeStatus,
    val message: String?,
    val cleanedText: String,
    val reminder: ReminderHint?,
    val recurrence: RecurrenceHint,
    val hasExplicitTime: Boolean,
    val segments: List<ParsedSegment> = emptyList(),
)

object NaturalTimeParser {
    fun parse(
        input: String,
        now: ZonedDateTime,
        dateOnlyTime: LocalTime = LocalTime.of(9, 0),
    ): NaturalTimeResult {
        var begin = 0
        while (begin < input.length && input[begin].isWhitespace()) begin++
        var finish = input.length
        while (finish > begin && input[finish - 1].isWhitespace()) finish--
        var remainder = input.substring(begin, finish)
        if (remainder.isEmpty()) {
            return NaturalTimeResult(
                time = null,
                matchedText = null,
                status = NaturalTimeStatus.NotRecognized,
                message = "没有输入",
                cleanedText = "",
                reminder = null,
                recurrence = RecurrenceHint.None,
                hasExplicitTime = false,
            )
        }

        // remainder 每个字符在原始输入中的下标，删除片段时据此还原高亮范围。
        val origins = (begin until finish).toMutableList()
        val segments = mutableListOf<ParsedSegment>()
        val matched = mutableListOf<String>()
        var time: ZonedDateTime? = null
        var sawExplicitDate = false
        var reminder: ReminderHint? = null
        var recurrence = RecurrenceHint.None
        var hasExplicitTime = false

        fun consume(range: IntRange, kind: ParsedSegmentKind) {
            segments += ParsedSegment(origins[range.first], origins[range.last] + 1, kind)
            origins.subList(range.first, range.last + 1).clear()
            remainder = remainder.removeRange(range)
        }

        // "每周三"保留"周"给星期规则，其余重复词直接移除。
        for ((pattern, rule) in TimeRules.recurrenceWords) {
            val match = pattern.find(remainder) ?: continue
            recurrence = rule
            if (
                match.value == "每周" &&
                match.range.last + 1 < remainder.length &&
                TimeRules.weekdayIndex.containsKey(remainder[match.range.last + 1])
            ) {
                segments += ParsedSegment(
                    origins[match.range.first],
                    origins[match.range.last],
                    ParsedSegmentKind.Recurrence,
                )
                origins.subList(match.range.first, match.range.last).clear()
                remainder = remainder.substring(0, match.range.first) + "周" +
                    remainder.substring(match.range.last + 1)
            } else {
                consume(match.range, ParsedSegmentKind.Recurrence)
            }
            matched.add(match.value)
            break
        }

        // 具体提醒规则优先于泛化的"提醒"。
        for ((pattern, hint) in TimeRules.reminderHints) {
            val match = pattern.find(remainder) ?: continue
            reminder = hint(match)
            consume(match.range, ParsedSegmentKind.Reminder)
            matched.add(match.value)
            break
        }

        var dayOffset = 0
        var hasRelativeDay = false
        for ((pattern, offset) in TimeRules.relativeDays) {
            val match = pattern.find(remainder) ?: continue
            dayOffset = offset
            hasRelativeDay = true
            consume(match.range, ParsedSegmentKind.Time)
            matched.add(match.value)
            sawExplicitDate = true
            break
        }

        if (!hasRelativeDay) {
            var festival: Pair<Regex, (ZonedDateTime) -> ZonedDateTime?>? = null
            var festivalMatch: MatchResult? = null
            for (candidate in TimeRules.festivalWords) {
                val match = candidate.first.find(remainder)
                if (match != null) {
                    festival = candidate
                    festivalMatch = match
                    break
                }
            }
            val nextWeek = TimeRules.nextWeekRegex.find(remainder)
            val weekend = TimeRules.weekendRegex.find(remainder)
            val weekday = TimeRules.weekdayRegex.find(remainder)
            val resolvedFestival = festival?.second?.invoke(now)

            if (festivalMatch != null && resolvedFestival != null) {
                time = resolvedFestival
                consume(festivalMatch.range, ParsedSegmentKind.Time)
                matched.add(festivalMatch.value)
                sawExplicitDate = true
            } else if (nextWeek != null) {
                val weeks = if (nextWeek.groupValues[1] == "下下") 2 else 1
                val mondayOfThisWeek = now.toLocalDate().plusDays(-weekdayIndex(now).toLong())
                val weekday = nextWeek.groups[2]?.value
                dayOffset = if (weekday != null) {
                    val target = TimeRules.weekdayIndex.getValue(weekday[0])
                    mondayOfThisWeek.plusDays((7L * weeks + target)).toEpochDay() -
                        now.toLocalDate().toEpochDay()
                } else {
                    mondayOfThisWeek.plusDays(7L * weeks).toEpochDay() -
                        now.toLocalDate().toEpochDay()
                }.toInt()
                consume(nextWeek.range, ParsedSegmentKind.Time)
                matched.add(nextWeek.value)
                sawExplicitDate = true
            } else if (weekend != null) {
                val today = now.dayOfWeek.value
                dayOffset = ((6 - today) + 7) % 7
                if (dayOffset == 0) dayOffset = 7
                consume(weekend.range, ParsedSegmentKind.Time)
                matched.add(weekend.value)
                sawExplicitDate = true
            } else if (weekday != null) {
                val target = TimeRules.weekdayIndex.getValue(weekday.groupValues[1][0])
                dayOffset = (target - weekdayIndex(now) + 7) % 7
                if (dayOffset == 0) dayOffset = 7
                consume(weekday.range, ParsedSegmentKind.Time)
                matched.add(weekday.value)
                sawExplicitDate = true
            }
        }

        val absoluteDate = TimeRules.absoluteDateRegex.find(remainder)
        if (absoluteDate != null && !sawExplicitDate) {
            val month = if (absoluteDate.groups[1] != null) {
                absoluteDate.groupValues[1].toInt()
            } else {
                absoluteDate.groupValues[3].toInt()
            }
            val day = if (absoluteDate.groups[2] != null) {
                absoluteDate.groupValues[2].toInt()
            } else {
                absoluteDate.groupValues[4].toInt()
            }
            if (month !in 1..12 || day !in 1..31) {
                return fail(remainder, "日期数字超出范围")
            }

            val candidate = try {
                LocalDate.of(now.year, month, day).atStartOfDay(now.zone)
            } catch (_: DateTimeException) {
                return fail(remainder, "日期数字超出范围")
            }
            time = if (candidate.toLocalDate() < now.toLocalDate()) {
                LocalDate.of(now.year + 1, month, day).atStartOfDay(now.zone)
            } else {
                candidate
            }
            consume(absoluteDate.range, ParsedSegmentKind.Time)
            matched.add(absoluteDate.value)
            sawExplicitDate = true
        }

        val clock = TimeRules.clockRegex.find(remainder)
        if (clock != null && (clock.groups[2] != null || clock.value == "中午")) {
            hasExplicitTime = true
            val parsedClock = if (clock.groups[2] != null) {
                val parsedHour = TimeRules.parseNum(clock.groupValues[2])
                val parsedMinute = if (clock.groups[3] != null) {
                    if (clock.groupValues[3] == "半") 30 else TimeRules.parseNum(clock.groupValues[4])
                } else {
                    0
                }
                val convertedHour = TimeRules.to24Hour(clock.groups[1]?.value, parsedHour)
                if (convertedHour !in 0..23 || parsedMinute !in 0..59) {
                    return fail(remainder, "时刻数字超出范围")
                }
                withClock(time, now, dayOffset, convertedHour, parsedMinute)
            } else {
                withClock(time, now, dayOffset, 12, 0)
            }
            time = parsedClock
            if (!sawExplicitDate && parsedClock <= now) {
                time = parsedClock.plusDays(1)
            }
            consume(clock.range, ParsedSegmentKind.Time)
            matched.add(clock.value)
        } else if (time != null) {
            val absolute = requireNotNull(time)
            time = LocalDateTime.of(absolute.toLocalDate(), dateOnlyTime.withSecond(0).withNano(0))
                .atZone(now.zone)
        } else if (sawExplicitDate) {
            time = now.toLocalDate().plusDays(dayOffset.toLong())
                .atTime(dateOnlyTime.withSecond(0).withNano(0)).atZone(now.zone)
        }

        val cleaned = TimeRules.whitespaceRegex.replace(remainder, " ").trim()
        val parsedTime = time
        if (parsedTime == null && reminder == null && recurrence == RecurrenceHint.None) {
            return NaturalTimeResult(
                time = null,
                matchedText = null,
                status = NaturalTimeStatus.NotRecognized,
                message = null,
                cleanedText = cleaned.ifEmpty { input.trim() },
                reminder = null,
                recurrence = RecurrenceHint.None,
                hasExplicitTime = false,
            )
        }

        val status: NaturalTimeStatus
        val message: String?
        if (parsedTime != null && parsedTime < now) {
            status = NaturalTimeStatus.PastTime
            message = "时间在过去，是否设为下周同时刻？"
        } else {
            status = NaturalTimeStatus.Parsed
            message = null
        }

        return NaturalTimeResult(
            time = parsedTime,
            matchedText = matched.takeIf { it.isNotEmpty() }?.joinToString(" "),
            status = status,
            message = message,
            cleanedText = cleaned.ifEmpty { input.trim() },
            reminder = reminder ?: parsedTime?.let { ReminderHint.OnTime },
            recurrence = recurrence,
            hasExplicitTime = hasExplicitTime,
            segments = segments,
        )
    }

    private fun withClock(
        absolute: ZonedDateTime?,
        now: ZonedDateTime,
        dayOffset: Int,
        hour: Int,
        minute: Int,
    ): ZonedDateTime {
        val date = absolute?.toLocalDate()
            ?: now.toLocalDate().plusDays(dayOffset.toLong())
        return LocalDateTime.of(date, LocalTime.of(hour, minute)).atZone(now.zone)
    }

    private fun weekdayIndex(now: ZonedDateTime): Int = now.dayOfWeek.value - 1

    private fun fail(remainder: String, message: String) = NaturalTimeResult(
        time = null,
        matchedText = null,
        status = NaturalTimeStatus.NotRecognized,
        message = message,
        cleanedText = remainder.trim(),
        reminder = null,
        recurrence = RecurrenceHint.None,
        hasExplicitTime = false,
    )
}

private object TimeRules {
    // 大前天必须排在前天之前，否则会被较短词抢先匹配。
    val relativeDays = listOf(
        "大后天".toRegex() to 3,
        "后天".toRegex() to 2,
        "明天|明日".toRegex() to 1,
        "今天|今日".toRegex() to 0,
        "昨天".toRegex() to -1,
        "大前天".toRegex() to -3,
        "前天".toRegex() to -2,
    )

    val recurrenceWords = listOf(
        "每天|每日".toRegex() to RecurrenceHint.Daily,
        "每周".toRegex() to RecurrenceHint.Weekly,
        "每月".toRegex() to RecurrenceHint.Monthly,
        "每年".toRegex() to RecurrenceHint.Yearly,
        "只?工作日".toRegex() to RecurrenceHint.WorkdaysOnly,
        "只?节假日".toRegex() to RecurrenceHint.HolidaysOnly,
    )

    val weekdayIndex = mapOf(
        '一' to 0, '二' to 1, '三' to 2, '四' to 3,
        '五' to 4, '六' to 5, '日' to 6, '天' to 6,
    )

    private val lunarSpringFestival = mapOf(
        2026 to (2 to 17), 2027 to (2 to 6), 2028 to (1 to 26),
    )
    private val lunarQingming = mapOf(
        2026 to (4 to 5), 2027 to (4 to 5), 2028 to (4 to 4),
    )
    private val lunarDragonBoat = mapOf(
        2026 to (6 to 19), 2027 to (6 to 9), 2028 to (5 to 28),
    )
    private val lunarMidAutumn = mapOf(
        2026 to (9 to 25), 2027 to (9 to 15), 2028 to (10 to 3),
    )

    val festivalWords: List<Pair<Regex, (ZonedDateTime) -> ZonedDateTime?>> = listOf(
        "元旦".toRegex() to { now -> nextFixed(now, 1, 1) },
        "劳动节|五一".toRegex() to { now -> nextFixed(now, 5, 1) },
        "国庆(?:节)?|十一".toRegex() to { now -> nextFixed(now, 10, 1) },
        "清明(?:节)?".toRegex() to { now -> nextLunar(now, lunarQingming) },
        "春节|过年".toRegex() to { now -> nextLunar(now, lunarSpringFestival) },
        "端午(?:节)?".toRegex() to { now -> nextLunar(now, lunarDragonBoat) },
        "中秋(?:节)?".toRegex() to { now -> nextLunar(now, lunarMidAutumn) },
    )

    private fun nextFixed(now: ZonedDateTime, month: Int, day: Int): ZonedDateTime {
        val candidate = LocalDate.of(now.year, month, day).atStartOfDay(now.zone)
        return if (candidate.toLocalDate() < now.toLocalDate()) {
            LocalDate.of(now.year + 1, month, day).atStartOfDay(now.zone)
        } else {
            candidate
        }
    }

    private fun nextLunar(
        now: ZonedDateTime,
        table: Map<Int, Pair<Int, Int>>,
    ): ZonedDateTime? {
        val current = table[now.year]
        if (current != null) {
            val candidate = LocalDate.of(now.year, current.first, current.second).atStartOfDay(now.zone)
            if (candidate.toLocalDate() >= now.toLocalDate()) return candidate
        }
        val next = table[now.year + 1] ?: return null
        return LocalDate.of(now.year + 1, next.first, next.second).atStartOfDay(now.zone)
    }

    val nextWeekRegex = "(下下|下)周([一二三四五六日天])?".toRegex()
    val weekendRegex = "(这)?周末".toRegex()
    val weekdayRegex = "(?:周|星期)([一二三四五六日天])".toRegex()
    val absoluteDateRegex = "(\\d{1,2})月(\\d{1,2})[日号]?|(\\d{1,2})-(\\d{1,2})".toRegex()
    val clockRegex = (
        "(早上|上午|中午|下午|晚上)?\\s*(\\d{1,2}|[一二两三四五六七八九十]{1,3})" +
            "\\s*[点时:：]\\s*(半|((?:\\d{1,2}|[一二两三四五六七八九十]{1,3})\\s*分?)?)?|中午"
        ).toRegex()
    val whitespaceRegex = "\\s+".toRegex()

    val reminderHints: List<Pair<Regex, (MatchResult) -> ReminderHint>> = listOf(
        "提前\\s*5\\s*分钟|提前\\s*五\\s*分钟".toRegex() to { ReminderHint.Before5Minutes },
        "提前\\s*(?:1|一)\\s*(?:小时|个小时)".toRegex() to { ReminderHint.Before1Hour },
        "提前\\s*(\\d+)\\s*(分钟|小时|天)".toRegex() to { match ->
            ReminderHint(
                custom = true,
                amount = match.groupValues[1].toInt(),
                unit = when (match.groupValues[2]) {
                    "分钟" -> ReminderUnit.Minute
                    "小时" -> ReminderUnit.Hour
                    else -> ReminderUnit.Day
                },
            )
        },
        "提醒(我)?(准时)?".toRegex() to { ReminderHint.OnTime },
    )

    private val digits = mapOf(
        '一' to 1, '二' to 2, '两' to 2, '三' to 3, '四' to 4,
        '五' to 5, '六' to 6, '七' to 7, '八' to 8, '九' to 9,
    )

    fun parseNum(value: String): Int {
        val text = value.removeSuffix("分").trim()
        if (text.isEmpty()) return 0
        if (text.first().isDigit()) return text.toInt()
        if (text == "十") return 10
        val tenIndex = text.indexOf('十')
        if (tenIndex < 0) return digits[text.last()] ?: 0
        val tens = if (tenIndex > 0) digits[text[tenIndex - 1]]?.times(10) ?: 10 else 10
        val ones = if (tenIndex + 1 < text.length) digits[text[tenIndex + 1]] ?: 0 else 0
        return tens + ones
    }

    fun to24Hour(dayPart: String?, hour: Int): Int = when (dayPart) {
        "中午" -> 12
        "下午", "晚上" -> if (hour < 12) hour + 12 else hour
        else -> hour
    }
}
