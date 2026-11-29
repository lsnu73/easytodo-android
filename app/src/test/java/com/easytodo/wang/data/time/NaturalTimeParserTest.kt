package com.easytodo.wang.data.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

class NaturalTimeParserTest {
    // 与桌面基准一致：2026-11-18 周三，10:00 +08:00。
    private val now = ZonedDateTime.of(2026, 11, 18, 10, 0, 0, 0, ZoneId.of("Asia/Shanghai"))

    private fun parse(input: String) = NaturalTimeParser.parse(input, now)

    private fun assertDate(input: String, expected: LocalDate) {
        val result = parse(input)
        assertNotNull(input, result.time)
        assertEquals(input, expected, result.time?.toLocalDate())
    }

    private fun assertClock(input: String, hour: Int, minute: Int) {
        val result = parse(input)
        assertNotNull(input, result.time)
        assertEquals(input, hour, result.time?.hour)
        assertEquals(input, minute, result.time?.minute)
        assertEquals(input, 0, result.time?.second)
    }

    @Test
    fun plainTextIsNotRecognized() {
        val result = parse("给绿萝浇水")
        assertEquals(NaturalTimeStatus.NotRecognized, result.status)
        assertNull(result.time)
        assertNull(result.matchedText)
        assertNull(result.reminder)
        assertEquals(RecurrenceHint.None, result.recurrence)
        assertFalse(result.hasExplicitTime)
        assertEquals("给绿萝浇水", result.cleanedText)
    }

    @Test
    fun emptyAndWhitespaceInputsAreNotRecognized() {
        for (input in listOf("", "   ", "\t\n")) {
            val result = parse(input)
            assertEquals(input, NaturalTimeStatus.NotRecognized, result.status)
            assertEquals(input, "没有输入", result.message)
            assertEquals(input, "", result.cleanedText)
            assertNull(result.time)
        }
    }

    @Test
    fun relativeDaysFullTable() {
        val cases = listOf(
            Triple("今天交周报", 0L, "交周报"),
            Triple("明天去买菜", 1L, "去买菜"),
            Triple("后天体检", 2L, "体检"),
            Triple("大后天验收", 3L, "验收"),
            Triple("昨天忘记的事", -1L, "忘记的事"),
            Triple("前天寄的快递", -2L, "寄的快递"),
            Triple("大前天买的东西", -3L, "买的东西"),
        )
        for ((input, offset, cleaned) in cases) {
            val result = parse(input)
            assertNotNull(input, result.time)
            assertEquals(input, now.toLocalDate().plusDays(offset), result.time?.toLocalDate())
            assertEquals(input, cleaned, result.cleanedText)
            assertFalse(input, result.hasExplicitTime)
        }
    }

    @Test
    fun relativeDayAliasesAreRecognized() {
        assertDate("今日复盘", now.toLocalDate())
        assertDate("明日复诊", now.toLocalDate().plusDays(1))
        assertEquals("复诊", parse("明日复诊").cleanedText)
    }

    @Test
    fun bigDayBeforeYesterdayDoesNotMatchAsDayBeforeYesterday() {
        val result = parse("大前天买的东西")
        assertEquals(now.toLocalDate().minusDays(3), result.time?.toLocalDate())
        assertEquals("大前天", result.matchedText)
        assertEquals("买的东西", result.cleanedText)
        assertEquals(NaturalTimeStatus.PastTime, result.status)
    }

    @Test
    fun dateOnlyDefaultsToNineAndAcceptsCallerTime() {
        assertClock("明天去买菜", 9, 0)
        val custom = NaturalTimeParser.parse("明天去买菜", now, LocalTime.of(14, 30))
        assertEquals(
            ZonedDateTime.of(2026, 11, 19, 14, 30, 0, 0, now.zone),
            custom.time,
        )
        assertFalse(custom.hasExplicitTime)
        assertEquals(ReminderHint.OnTime, custom.reminder)
    }

    @Test
    fun dateOnlyTimeDiscardsSecondsLikeDesktop() {
        val custom = NaturalTimeParser.parse("明天", now, LocalTime.of(14, 30, 45, 123_000_000))
        assertEquals(
            ZonedDateTime.of(2026, 11, 19, 14, 30, 0, 0, now.zone),
            custom.time,
        )
    }

    @Test
    fun explicitTimeFlagDistinguishesDateAndClock() {
        assertFalse(parse("明天去买菜").hasExplicitTime)
        assertTrue(parse("明天下午3点开会").hasExplicitTime)
        assertTrue(parse("15:30 开会").hasExplicitTime)
        assertTrue(parse("明天中午吃饭").hasExplicitTime)
        assertFalse(parse("元旦寄贺卡").hasExplicitTime)
    }

    @Test
    fun weekdaysTakeFutureOccurrence() {
        val cases = listOf(
            "周一" to LocalDate.of(2026, 11, 23),
            "周二" to LocalDate.of(2026, 11, 24),
            "周三" to LocalDate.of(2026, 11, 25),
            "周四" to LocalDate.of(2026, 11, 19),
            "周五" to LocalDate.of(2026, 11, 20),
            "周六" to LocalDate.of(2026, 11, 21),
            "周日" to LocalDate.of(2026, 11, 22),
        )
        for ((word, date) in cases) {
            assertDate(word + "整理", date)
            assertEquals("整理", parse(word + "整理").cleanedText)
        }
    }

    @Test
    fun weekdayAliasesAreRecognized() {
        assertDate("星期一整理", LocalDate.of(2026, 11, 23))
        assertDate("星期天整理", LocalDate.of(2026, 11, 22))
        assertDate("周日整理", LocalDate.of(2026, 11, 22))
        assertDate("周一天气", LocalDate.of(2026, 11, 23))
    }

    @Test
    fun nextWeekMatrix() {
        val cases = listOf(
            "下周" to LocalDate.of(2026, 11, 23),
            "下周一" to LocalDate.of(2026, 11, 23),
            "下周二" to LocalDate.of(2026, 11, 24),
            "下周三" to LocalDate.of(2026, 11, 25),
            "下周四" to LocalDate.of(2026, 11, 26),
            "下周五" to LocalDate.of(2026, 11, 27),
            "下周六" to LocalDate.of(2026, 11, 28),
            "下周日" to LocalDate.of(2026, 11, 29),
            "下下周" to LocalDate.of(2026, 11, 30),
            "下下周一" to LocalDate.of(2026, 11, 30),
            "下下周三" to LocalDate.of(2026, 12, 2),
            "下下周日" to LocalDate.of(2026, 12, 6),
        )
        for ((word, date) in cases) {
            assertDate(word + "复查", date)
            assertEquals("复查", parse(word + "复查").cleanedText)
        }
    }

    @Test
    fun nextWeekIsAnchoredToMondayRegardlessOfCurrentDay() {
        val monday = ZonedDateTime.of(2026, 11, 16, 10, 0, 0, 0, now.zone)
        val sunday = ZonedDateTime.of(2026, 11, 22, 10, 0, 0, 0, now.zone)
        for (current in listOf(monday, sunday)) {
            assertEquals(
                LocalDate.of(2026, 11, 23),
                NaturalTimeParser.parse("下周", current).time?.toLocalDate(),
            )
            assertEquals(
                LocalDate.of(2026, 11, 25),
                NaturalTimeParser.parse("下周三", current).time?.toLocalDate(),
            )
            assertEquals(
                LocalDate.of(2026, 11, 30),
                NaturalTimeParser.parse("下下周", current).time?.toLocalDate(),
            )
        }
    }

    @Test
    fun weekendTakesComingSaturday() {
        assertDate("周末露营", LocalDate.of(2026, 11, 21))
        assertDate("这周末露营", LocalDate.of(2026, 11, 21))
        val saturday = now.with(java.time.DayOfWeek.SATURDAY)
        val result = NaturalTimeParser.parse("周末休息", saturday)
        assertEquals(LocalDate.of(2026, 11, 28), result.time?.toLocalDate())
        val sunday = now.with(java.time.DayOfWeek.SUNDAY)
        assertEquals(
            LocalDate.of(2026, 11, 28),
            NaturalTimeParser.parse("这周末休息", sunday).time?.toLocalDate(),
        )
    }

    @Test
    fun absoluteDatesTakeNextFutureYearWhenNeeded() {
        assertDate("3月5日植树", LocalDate.of(2027, 3, 5))
        assertDate("12月20号年会", LocalDate.of(2026, 12, 20))
        assertDate("11月19日提交", LocalDate.of(2026, 11, 19))
        assertDate("11月18日提交", LocalDate.of(2026, 11, 18))
        assertDate("12-20 团建", LocalDate.of(2026, 12, 20))
        assertDate("1-1 计划", LocalDate.of(2027, 1, 1))
    }

    @Test
    fun absoluteDateWithClockCombinesAndCleansTitle() {
        val result = parse("12月20号晚上8点年会")
        assertEquals(
            ZonedDateTime.of(2026, 12, 20, 20, 0, 0, 0, now.zone),
            result.time,
        )
        assertEquals("年会", result.cleanedText)
        assertEquals("12月20号 晚上8点", result.matchedText)
        assertTrue(result.hasExplicitTime)
    }

    @Test
    fun bareClockTakesNextOccurrenceIncludingEqualTime() {
        val cases = listOf(
            Triple("8点浇花", LocalDate.of(2026, 11, 19), 8),
            Triple("9点59分浇花", LocalDate.of(2026, 11, 19), 9),
            Triple("10点浇花", LocalDate.of(2026, 11, 19), 10),
            Triple("14点开会", LocalDate.of(2026, 11, 18), 14),
            Triple("10点01分开会", LocalDate.of(2026, 11, 18), 10),
        )
        for ((input, date, hour) in cases) {
            val result = parse(input)
            assertEquals(input, date, result.time?.toLocalDate())
            assertEquals(input, hour, result.time?.hour)
            assertEquals(NaturalTimeStatus.Parsed, result.status)
        }
    }

    @Test
    fun clockMatrixConvertsDayPartsAndMinutes() {
        val cases = listOf(
            Triple("早上7点", 7, 0),
            Triple("上午9点半", 9, 30),
            Triple("中午12点", 12, 0),
            Triple("下午2点", 14, 0),
            Triple("下午4点20分", 16, 20),
            Triple("晚上11点", 23, 0),
            Triple("晚上11点半", 23, 30),
            Triple("下午12点", 12, 0),
            Triple("晚上12点", 12, 0),
        )
        for ((clock, hour, minute) in cases) {
            val result = parse("明天" + clock + "打卡")
            assertEquals(clock, now.toLocalDate().plusDays(1), result.time?.toLocalDate())
            assertEquals(clock, hour, result.time?.hour)
            assertEquals(clock, minute, result.time?.minute)
            assertEquals(clock, "打卡", result.cleanedText)
        }
    }

    @Test
    fun chineseNumbersAndHalfHourAreSupported() {
        val cases = listOf(
            Triple("明天八点半散步", 8, 30),
            Triple("明天下午三点讨论", 15, 0),
            Triple("明天九点十五分喂猫", 9, 15),
            Triple("明天十点十分休息", 10, 10),
            Triple("明天十二点吃饭", 12, 0),
            Triple("明天二十三点睡觉", 23, 0),
            Triple("明天两点集合", 2, 0),
            Triple("明天晚上十点半休息", 22, 30),
        )
        for ((input, hour, minute) in cases) {
            assertClock(input, hour, minute)
            assertEquals(now.toLocalDate().plusDays(1), parse(input).time?.toLocalDate())
        }
        assertEquals("喂猫", parse("明天九点十五分喂猫").cleanedText)
        assertEquals("散步", parse("明天晚上八点半散步").cleanedText)
    }

    @Test
    fun colonClockSupportsWhitespaceAndFullWidthColon() {
        assertClock("明天17:30取快递", 17, 30)
        assertClock("15:30 开会", 15, 30)
        assertClock("明天上午9：05晨会", 9, 5)
        val spaced = parse("明天 下午 3 点 20 分 开会")
        assertEquals(15, spaced.time?.hour)
        assertEquals(20, spaced.time?.minute)
        assertEquals("开会", spaced.cleanedText)
        assertClock("明天下午3点", 15, 0)
    }

    @Test
    fun noonWordMeansTwelveOClock() {
        assertClock("明天中午吃饭", 12, 0)
        assertEquals("吃饭", parse("明天中午吃饭").cleanedText)
        assertTrue(parse("明天中午吃饭").hasExplicitTime)
        assertClock("中午", 12, 0)
    }

    @Test
    fun invalidClockNumbersReturnFailure() {
        for (input in listOf("明天24点开会", "明天17:60开会", "明天9点61分开会")) {
            val result = parse(input)
            assertEquals(input, NaturalTimeStatus.NotRecognized, result.status)
            assertEquals(input, "时刻数字超出范围", result.message)
            assertNull(input, result.time)
            assertNull(input, result.matchedText)
            assertNull(input, result.reminder)
        }
        assertEquals("24点开会", parse("明天24点开会").cleanedText)
    }

    @Test
    fun invalidDatesReturnFailure() {
        for (input in listOf("13月1日聚会", "1月32日聚会", "2月30日聚会", "2027年2月29日聚会")) {
            val result = parse(input)
            assertEquals(input, NaturalTimeStatus.NotRecognized, result.status)
            assertEquals(input, "日期数字超出范围", result.message)
            assertNull(input, result.time)
            assertEquals(input, input, result.cleanedText)
        }
    }

    @Test
    fun recurrenceWordsFullTable() {
        val cases = listOf(
            "每天给绿萝浇水" to RecurrenceHint.Daily,
            "每日记账" to RecurrenceHint.Daily,
            "每周给妈妈打电话" to RecurrenceHint.Weekly,
            "每月提交报销单" to RecurrenceHint.Monthly,
            "每年体检" to RecurrenceHint.Yearly,
            "只工作日健身" to RecurrenceHint.WorkdaysOnly,
            "工作日站会" to RecurrenceHint.WorkdaysOnly,
            "只节假日睡懒觉" to RecurrenceHint.HolidaysOnly,
            "节假日休息" to RecurrenceHint.HolidaysOnly,
        )
        for ((input, expected) in cases) {
            assertEquals(input, expected, parse(input).recurrence)
            assertEquals(input, NaturalTimeStatus.Parsed, parse(input).status)
            assertNull(input, parse(input).time)
        }
        assertEquals("给绿萝浇水", parse("每天给绿萝浇水").cleanedText)
        assertEquals("1号交房租", parse("每月1号交房租").cleanedText)
        assertEquals("11月体检", parse("每年11月体检").cleanedText)
        assertEquals("走一万步", parse("每天走一万步").cleanedText)
    }

    @Test
    fun recurrenceAloneKeepsItsHintWithoutReminder() {
        for (word in listOf("每天", "每周", "每月", "每年", "工作日", "节假日")) {
            val result = parse(word)
            assertEquals(word, NaturalTimeStatus.Parsed, result.status)
            assertEquals(word, word, result.matchedText)
            assertEquals(word, word, result.cleanedText)
            assertNull(word, result.time)
            assertNull(word, result.reminder)
            assertFalse(word, result.hasExplicitTime)
        }
    }

    @Test
    fun recurrenceOnlyUsesFirstMatchingWord() {
        val result = parse("每天每周整理")
        assertEquals(RecurrenceHint.Daily, result.recurrence)
        assertEquals("每周整理", result.cleanedText)
        assertEquals("每天", result.matchedText)
    }

    @Test
    fun weeklyWeekdayKeepsWeekdayAndRecurrence() {
        val result = parse("每周三下午4点值日 提前10分钟")
        assertEquals(RecurrenceHint.Weekly, result.recurrence)
        assertEquals(
            ZonedDateTime.of(2026, 11, 25, 16, 0, 0, 0, now.zone),
            result.time,
        )
        assertEquals(ReminderHint(true, 10, ReminderUnit.Minute), result.reminder)
        assertEquals("值日", result.cleanedText)
        assertEquals("每周 提前10分钟 周三 下午4点", result.matchedText)
    }

    @Test
    fun recurrenceAndClockMatrix() {
        val cases = listOf(
            Triple("每天早上8点晨跑", RecurrenceHint.Daily, 8),
            Triple("工作日早上9点站会", RecurrenceHint.WorkdaysOnly, 9),
            Triple("只节假日晚上7点散步", RecurrenceHint.HolidaysOnly, 19),
            Triple("每月15号下午2点开会", RecurrenceHint.Monthly, 14),
        )
        for ((input, recurrence, hour) in cases) {
            val result = parse(input)
            assertEquals(input, recurrence, result.recurrence)
            assertEquals(input, hour, result.time?.hour)
            assertTrue(input, result.hasExplicitTime)
            assertEquals(input, ReminderHint.OnTime, result.reminder)
        }
        assertEquals("晨跑", parse("每天早上8点晨跑").cleanedText)
        assertEquals("站会", parse("工作日早上9点站会").cleanedText)
        assertEquals("散步", parse("只节假日晚上7点散步").cleanedText)
    }

    @Test
    fun specificReminderWordsAreRecognized() {
        val cases = listOf(
            "提前5分钟" to ReminderHint.Before5Minutes,
            "提前 5 分钟" to ReminderHint.Before5Minutes,
            "提前五分钟" to ReminderHint.Before5Minutes,
            "提前五 分钟" to ReminderHint.Before5Minutes,
            "提前1小时" to ReminderHint.Before1Hour,
            "提前 1 小时" to ReminderHint.Before1Hour,
            "提前一小时" to ReminderHint.Before1Hour,
            "提前1个小时" to ReminderHint.Before1Hour,
        )
        for ((hint, expected) in cases) {
            val result = parse("明天下午3点开会 " + hint)
            assertEquals(hint, expected, result.reminder)
            assertEquals(hint, "开会", result.cleanedText)
        }
    }

    @Test
    fun customReminderAmountsAndUnitsAreRecognized() {
        val cases = listOf(
            Triple("提前45分钟", 45, ReminderUnit.Minute),
            Triple("提前 30 分钟", 30, ReminderUnit.Minute),
            Triple("提前3小时", 3, ReminderUnit.Hour),
            Triple("提前 2 小时", 2, ReminderUnit.Hour),
            Triple("提前2天", 2, ReminderUnit.Day),
            Triple("提前 10 天", 10, ReminderUnit.Day),
        )
        for ((hint, amount, unit) in cases) {
            val result = parse("明天下午3点开会 " + hint)
            assertEquals(hint, ReminderHint(true, amount, unit), result.reminder)
            assertEquals(hint, "开会", result.cleanedText)
        }
    }

    @Test
    fun genericReminderWordsAreOnTime() {
        for (hint in listOf("提醒", "提醒我", "提醒准时", "提醒我准时")) {
            val result = parse("明天开会 " + hint)
            assertEquals(hint, ReminderHint.OnTime, result.reminder)
            assertEquals(hint, "开会", result.cleanedText)
        }
    }

    @Test
    fun reminderAloneIsParsedWithoutTime() {
        for (input in listOf("提前5分钟", "提前一小时", "提前30分钟", "提醒我")) {
            val result = parse(input)
            assertEquals(input, NaturalTimeStatus.Parsed, result.status)
            assertNull(input, result.time)
            assertNotNull(input, result.reminder)
            assertEquals(input, input, result.cleanedText)
            assertFalse(input, result.hasExplicitTime)
        }
        val combined = parse("每天喝水 提前10分钟")
        assertEquals(RecurrenceHint.Daily, combined.recurrence)
        assertEquals(ReminderHint(true, 10, ReminderUnit.Minute), combined.reminder)
        assertEquals("喝水", combined.cleanedText)
        assertEquals("每天 提前10分钟", combined.matchedText)
    }

    @Test
    fun timeDefaultsToOnTimeButPlainTextHasNoReminder() {
        assertEquals(ReminderHint.OnTime, parse("明天下午3点开会").reminder)
        assertEquals(ReminderHint.OnTime, parse("15:30开会").reminder)
        assertEquals(ReminderHint.OnTime, parse("下周一").reminder)
        assertNull(parse("买食材").reminder)
        assertNull(parse("每天整理").reminder)
    }

    @Test
    fun pastRelativeDaysAndClocksAreFlagged() {
        val cases = listOf(
            "昨天忘记的事",
            "前天寄的快递",
            "大前天买的东西",
            "昨天上午8点开会",
            "今天9点开会",
            "11月18日提交",
        )
        for (input in cases) {
            val result = parse(input)
            assertEquals(input, NaturalTimeStatus.PastTime, result.status)
            assertEquals(input, "时间在过去，是否设为下周同时刻？", result.message)
            assertNotNull(input, result.time)
        }
        assertEquals(NaturalTimeStatus.Parsed, parse("今天11点开会").status)
        assertNull(parse("今天11点开会").message)
    }

    @Test
    fun festivalWordsTakeNextOccurrenceFromNovember2026() {
        val cases = listOf(
            Triple("元旦", 2027, 1 to 1),
            Triple("劳动节", 2027, 5 to 1),
            Triple("五一", 2027, 5 to 1),
            Triple("国庆节", 2027, 10 to 1),
            Triple("国庆", 2027, 10 to 1),
            Triple("十一", 2027, 10 to 1),
            Triple("春节", 2027, 2 to 6),
            Triple("过年", 2027, 2 to 6),
            Triple("清明节", 2027, 4 to 5),
            Triple("清明", 2027, 4 to 5),
            Triple("端午", 2027, 6 to 9),
            Triple("端午节", 2027, 6 to 9),
            Triple("中秋节", 2027, 9 to 15),
            Triple("中秋", 2027, 9 to 15),
        )
        for ((word, year, monthDay) in cases) {
            val result = parse(word + "活动")
            assertNotNull(word, result.time)
            assertEquals(word, LocalDate.of(year, monthDay.first, monthDay.second), result.time?.toLocalDate())
            assertEquals(word, "活动", result.cleanedText)
            assertFalse(word, result.hasExplicitTime)
        }
    }

    @Test
    fun lunarFestivalTableCovers2026Through2028() {
        val tables = listOf(
            Triple("春节", listOf(2026 to (2 to 17), 2027 to (2 to 6), 2028 to (1 to 26)), "拜年"),
            Triple("清明", listOf(2026 to (4 to 5), 2027 to (4 to 5), 2028 to (4 to 4)), "扫墓"),
            Triple("端午", listOf(2026 to (6 to 19), 2027 to (6 to 9), 2028 to (5 to 28)), "包粽子"),
            Triple("中秋", listOf(2026 to (9 to 25), 2027 to (9 to 15), 2028 to (10 to 3)), "赏月"),
        )
        for ((word, entries, title) in tables) {
            for ((year, monthDay) in entries) {
                val yearStart = ZonedDateTime.of(year, 1, 1, 10, 0, 0, 0, now.zone)
                val currentYear = NaturalTimeParser.parse(word + title, yearStart)
                assertEquals(
                    "$word $year",
                    LocalDate.of(year, monthDay.first, monthDay.second),
                    currentYear.time?.toLocalDate(),
                )
                val yearEnd = ZonedDateTime.of(year, 12, 31, 10, 0, 0, 0, now.zone)
                val result = NaturalTimeParser.parse(word + title, yearEnd)
                val expected = entries.firstOrNull { it.first == year + 1 }
                if (expected == null) {
                    assertEquals("$word $year", NaturalTimeStatus.NotRecognized, result.status)
                    assertEquals(word + title, result.cleanedText)
                } else {
                    assertEquals(
                        "$word $year",
                        LocalDate.of(year + 1, expected.second.first, expected.second.second),
                        result.time?.toLocalDate(),
                    )
                }
            }
        }
    }

    @Test
    fun lunarFestivalOutsideTableIsNotRecognized() {
        for (current in listOf(
            ZonedDateTime.of(2024, 12, 31, 10, 0, 0, 0, now.zone),
            ZonedDateTime.of(2028, 12, 31, 10, 0, 0, 0, now.zone),
        )) {
            for (word in listOf("春节", "清明", "端午", "中秋")) {
                val result = NaturalTimeParser.parse(word + "活动", current)
                assertEquals(word, NaturalTimeStatus.NotRecognized, result.status)
                assertNull(word, result.time)
                assertEquals(word + "活动", result.cleanedText)
            }
        }
    }

    @Test
    fun fixedFestivalOnTodayStillUsesToday() {
        val result = parse("元旦活动")
        assertEquals(LocalDate.of(2027, 1, 1), result.time?.toLocalDate())
        val newYear = ZonedDateTime.of(2027, 1, 1, 10, 0, 0, 0, now.zone)
        val today = NaturalTimeParser.parse("元旦活动", newYear)
        assertEquals(LocalDate.of(2027, 1, 1), today.time?.toLocalDate())
        assertEquals(NaturalTimeStatus.PastTime, today.status)
    }

    @Test
    fun festivalAndClockCombine() {
        val result = parse("春节下午3点拜年")
        assertEquals(
            ZonedDateTime.of(2027, 2, 6, 15, 0, 0, 0, now.zone),
            result.time,
        )
        assertEquals("拜年", result.cleanedText)
        assertTrue(result.hasExplicitTime)
        val custom = NaturalTimeParser.parse("元旦寄贺卡", now, LocalTime.of(8, 15))
        assertEquals(
            ZonedDateTime.of(2027, 1, 1, 8, 15, 0, 0, now.zone),
            custom.time,
        )
        assertEquals("寄贺卡", parse("元旦寄贺卡").cleanedText)
    }

    @Test
    fun relativeDayWinsOverOtherDateWords() {
        assertDate("明天周五开会", now.toLocalDate().plusDays(1))
        assertEquals("周五开会", parse("明天周五开会").cleanedText)
        assertDate("明天春节聚会", now.toLocalDate().plusDays(1))
        assertEquals("春节聚会", parse("明天春节聚会").cleanedText)
        assertDate("后天3月5日聚会", now.toLocalDate().plusDays(2))
        assertEquals("3月5日聚会", parse("后天3月5日聚会").cleanedText)
    }

    @Test
    fun unsupportedExpressionsAreNotRecognized() {
        for (input in listOf(
            "晚自习后背单词",
            "下个月聚会",
            "有空的时候整理房间",
            "尽快报销",
            "12月聚会",
            "月底总结",
        )) {
            val result = parse(input)
            assertEquals(input, NaturalTimeStatus.NotRecognized, result.status)
            assertNull(input, result.time)
            assertEquals(input, input, result.cleanedText)
        }
    }

    @Test
    fun whitespaceIsCollapsedAfterRemovingTimeWords() {
        val result = parse("  明天  下午3点  开会  ")
        assertEquals("开会", result.cleanedText)
        assertEquals(now.toLocalDate().plusDays(1), result.time?.toLocalDate())
        assertEquals(15, result.time?.hour)
        val plain = parse("  整理   房间  ")
        assertEquals("整理 房间", plain.cleanedText)
    }

    @Test
    fun cleanedTextFallsBackToOriginalForOnlyTimeWords() {
        for (input in listOf("明天", "每周三", "15:30", "提醒我")) {
            assertEquals(input, parse(input).cleanedText)
        }
        assertEquals("明天   下午3点", parse("明天   下午3点").cleanedText)
    }

    @Test
    fun fullCombinationRemovesAllTimeWords() {
        val result = parse("每天早上8点晨跑 提前5分钟")
        assertEquals("晨跑", result.cleanedText)
        assertEquals(RecurrenceHint.Daily, result.recurrence)
        assertEquals(8, result.time?.hour)
        assertEquals(ReminderHint.Before5Minutes, result.reminder)
        assertEquals("每天 提前5分钟 早上8点", result.matchedText)
    }

    @Test
    fun weekendWithClockCombines() {
        val result = parse("周末上午10点打球")
        assertEquals(
            ZonedDateTime.of(2026, 11, 21, 10, 0, 0, 0, now.zone),
            result.time,
        )
        assertEquals("打球", result.cleanedText)
    }

    @Test
    fun parseKeepsTimezoneAndUsesMidnightForFestivalResolver() {
        val zone = ZoneId.of("America/New_York")
        val current = ZonedDateTime.of(2026, 3, 7, 10, 0, 0, 0, zone)
        val result = NaturalTimeParser.parse("明天上午9点开会", current)
        assertEquals(zone, result.time?.zone)
        assertEquals(LocalDate.of(2026, 3, 8), result.time?.toLocalDate())
        assertEquals(9, result.time?.hour)
    }

    @Test
    fun weekdayOnSaturdayRollsToNextWeek() {
        val saturday = ZonedDateTime.of(2026, 11, 21, 10, 0, 0, 0, now.zone)
        val result = NaturalTimeParser.parse("周六打球", saturday)
        assertEquals(LocalDate.of(2026, 11, 28), result.time?.toLocalDate())
        assertEquals("周六", result.matchedText)
    }

    @Test
    fun nextWeekCrossesYearBoundary() {
        val current = ZonedDateTime.of(2026, 12, 30, 10, 0, 0, 0, now.zone)
        assertEquals(
            LocalDate.of(2027, 1, 4),
            NaturalTimeParser.parse("下周一", current).time?.toLocalDate(),
        )
        assertEquals(
            LocalDate.of(2027, 1, 13),
            NaturalTimeParser.parse("下下周三", current).time?.toLocalDate(),
        )
    }

    @Test
    fun nextWeekAcceptsSundayAlias() {
        assertDate("下下周天复查", LocalDate.of(2026, 12, 6))
        assertEquals("复查", parse("下下周天复查").cleanedText)
    }

    @Test
    fun leapDayIsValidInLeapYear() {
        val current = ZonedDateTime.of(2028, 1, 1, 10, 0, 0, 0, now.zone)
        val result = NaturalTimeParser.parse("2月29日出发", current)
        assertEquals(LocalDate.of(2028, 2, 29), result.time?.toLocalDate())
        assertEquals(9, result.time?.hour)
    }

    @Test
    fun zeroMonthAndDayAreRejected() {
        for (input in listOf("0月1日聚会", "1月0日聚会")) {
            val result = parse(input)
            assertEquals(NaturalTimeStatus.NotRecognized, result.status)
            assertEquals("日期数字超出范围", result.message)
            assertNull(result.time)
        }
    }

    @Test
    fun dashDateOutOfRangeIsRejected() {
        for (input in listOf("13-1 聚会", "1-32 聚会")) {
            val result = parse(input)
            assertEquals(input, NaturalTimeStatus.NotRecognized, result.status)
            assertEquals(input, "日期数字超出范围", result.message)
            assertEquals(input, input, result.cleanedText)
        }
    }

    @Test
    fun bareDayPartTimesUseTodayWhenStillAhead() {
        val cases = listOf(
            Triple("上午11点开会", 11, 0),
            Triple("下午2点开会", 14, 0),
            Triple("晚上8点开会", 20, 0),
            Triple("中午吃饭", 12, 0),
        )
        for ((input, hour, minute) in cases) {
            val result = parse(input)
            assertEquals(input, now.toLocalDate(), result.time?.toLocalDate())
            assertEquals(input, hour, result.time?.hour)
            assertEquals(input, minute, result.time?.minute)
        }
    }

    @Test
    fun bareClockAtCurrentMinuteWithSecondsRollsTomorrow() {
        val current = now.withSecond(30).withNano(500_000_000)
        val result = NaturalTimeParser.parse("10点开会", current)
        assertEquals(now.toLocalDate().plusDays(1), result.time?.toLocalDate())
        assertEquals(10, result.time?.hour)
        assertEquals(0, result.time?.second)
        assertEquals(0, result.time?.nano)
    }

    @Test
    fun chineseNineteenAndTwentyAreSupported() {
        assertClock("明天十九点开会", 19, 0)
        assertClock("明天二十点开会", 20, 0)
        assertClock("明天9点二十分开会", 9, 20)
    }

    @Test
    fun dateOnlyMidnightIsHonored() {
        val result = NaturalTimeParser.parse("后天", now, LocalTime.MIDNIGHT)
        assertEquals(
            ZonedDateTime.of(2026, 11, 20, 0, 0, 0, 0, now.zone),
            result.time,
        )
        assertFalse(result.hasExplicitTime)
    }

    @Test
    fun fixedFestivalAfterItsDateRollsToNextYear() {
        val current = ZonedDateTime.of(2027, 1, 2, 10, 0, 0, 0, now.zone)
        val result = NaturalTimeParser.parse("元旦活动", current)
        assertEquals(LocalDate.of(2028, 1, 1), result.time?.toLocalDate())
        assertEquals("活动", result.cleanedText)
    }

    @Test
    fun lunarFestivalWithoutTableYearFallsBackToWeekday() {
        val current = ZonedDateTime.of(2028, 12, 20, 10, 0, 0, 0, now.zone)
        val result = NaturalTimeParser.parse("春节周五活动", current)
        assertEquals(java.time.DayOfWeek.FRIDAY, result.time?.dayOfWeek)
        assertEquals("周五", result.matchedText)
        assertEquals("春节活动", result.cleanedText)
    }

    @Test
    fun customReminderAllowsZeroAndLargeAmounts() {
        assertEquals(
            ReminderHint(true, 0, ReminderUnit.Minute),
            parse("明天 提前0分钟").reminder,
        )
        assertEquals(
            ReminderHint(true, 999, ReminderUnit.Hour),
            parse("明天 提前999小时").reminder,
        )
    }

    @Test
    fun fixedOffsetIsPreserved() {
        val offset = ZoneOffset.ofHours(-5)
        val current = ZonedDateTime.of(2026, 11, 18, 10, 0, 0, 0, offset)
        val result = NaturalTimeParser.parse("明天下午3点开会", current)
        assertEquals(offset, result.time?.offset)
        assertEquals(
            ZonedDateTime.of(2026, 11, 19, 15, 0, 0, 0, offset),
            result.time,
        )
    }

    @Test
    fun failureDropsPreviouslyExtractedHints() {
        val result = parse("每天明天24点开会 提前5分钟")
        assertEquals(NaturalTimeStatus.NotRecognized, result.status)
        assertEquals("时刻数字超出范围", result.message)
        assertNull(result.time)
        assertNull(result.matchedText)
        assertNull(result.reminder)
        assertEquals(RecurrenceHint.None, result.recurrence)
        assertFalse(result.hasExplicitTime)
        assertEquals("24点开会", result.cleanedText)
    }
}
