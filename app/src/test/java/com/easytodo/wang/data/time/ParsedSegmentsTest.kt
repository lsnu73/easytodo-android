package com.easytodo.wang.data.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ParsedSegmentsTest {
    private val now = ZonedDateTime.of(2026, 11, 18, 10, 0, 0, 0, ZoneId.of("Asia/Shanghai"))

    private fun parse(input: String) = NaturalTimeParser.parse(input, now)

    private fun segmentsOf(input: String) = parse(input).segments
        .sortedBy { it.start }
        .map { Triple(input.substring(it.start, it.endExclusive), it.start, it.kind) }

    @Test
    fun timeAndReminderWordsAreLocatedInOriginalInput() {
        val input = "今天下午5点出去吃饭，提前5分钟"
        assertEquals(
            listOf(
                Triple("今天", 0, ParsedSegmentKind.Time),
                Triple("下午5点", 2, ParsedSegmentKind.Time),
                Triple("提前5分钟", 11, ParsedSegmentKind.Reminder),
            ),
            segmentsOf(input),
        )
    }

    @Test
    fun recurrenceWordKeepsWeekdayPrefixForTimeRule() {
        val input = "每周三下午4点开会"
        assertEquals(
            listOf(
                Triple("每", 0, ParsedSegmentKind.Recurrence),
                Triple("周三", 1, ParsedSegmentKind.Time),
                Triple("下午4点", 3, ParsedSegmentKind.Time),
            ),
            segmentsOf(input),
        )
    }

    @Test
    fun wholeRecurrenceWordIsHighlightedWithoutWeekday() {
        assertEquals(
            listOf(Triple("每周", 0, ParsedSegmentKind.Recurrence)),
            segmentsOf("每周跑步"),
        )
    }

    @Test
    fun leadingWhitespaceKeepsOriginalOffsets() {
        assertEquals(
            listOf(Triple("明天", 2, ParsedSegmentKind.Time)),
            segmentsOf("  明天开会"),
        )
    }

    @Test
    fun unrecognizedAndFailedInputsHaveNoSegments() {
        for (input in listOf("", "   ", "给绿萝浇水", "2月30日出发", "13月1日出发")) {
            assertEquals(input, emptyList<Triple<String, Int, ParsedSegmentKind>>(), segmentsOf(input))
        }
    }

    @Test
    fun segmentsStayInsideInputAndNeverOverlap() {
        val inputs = listOf(
            "今天下午5点出去吃饭，提前5分钟",
            "每周三下午4点开会",
            "每天提前10分钟早上8点背单词",
            "12月20号晚上8点看演出",
            "下周三交周报",
            "明天下午3点开会，提前1小时",
            "只工作日晨会",
        )
        for (input in inputs) {
            val segments = parse(input).segments.sortedBy { it.start }
            var cursor = 0
            for (segment in segments) {
                assertTrue(input, segment.start >= cursor)
                assertTrue(input, segment.endExclusive > segment.start)
                assertTrue(input, segment.endExclusive <= input.length)
                cursor = segment.endExclusive
            }
            assertTrue(input, segments.isNotEmpty())
        }
    }

    @Test
    fun splitParsedTextCoversWholeInputInOrder() {
        val input = "今天下午5点出去吃饭，提前5分钟"
        val pieces = splitParsedText(input, parse(input).segments)
        assertEquals(input, pieces.joinToString("") { it.text })
        assertEquals(
            listOf(
                ParsedSegmentKind.Time,
                ParsedSegmentKind.Time,
                null,
                ParsedSegmentKind.Reminder,
            ),
            pieces.map { it.kind },
        )
        assertEquals(listOf("今天", "下午5点", "出去吃饭，", "提前5分钟"), pieces.map { it.text })
    }

    @Test
    fun splitParsedTextWithoutSegmentsKeepsPlainText() {
        assertEquals(
            listOf(ParsedTextPiece("给绿萝浇水", null)),
            splitParsedText("给绿萝浇水", emptyList()),
        )
    }

    @Test
    fun splitParsedTextClampsSegmentsOutsideInput() {
        val pieces = splitParsedText(
            "明天开会",
            listOf(ParsedSegment(0, 2, ParsedSegmentKind.Time), ParsedSegment(8, 12, ParsedSegmentKind.Reminder)),
        )
        assertEquals(listOf("明天", "开会"), pieces.map { it.text })
        assertEquals(listOf(ParsedSegmentKind.Time, null), pieces.map { it.kind })
    }
}
