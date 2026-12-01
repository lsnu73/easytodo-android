package com.easytodo.wang.ui

import com.easytodo.wang.data.NotificationKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationPresentationTest {
    @Test
    fun overdueMapsToRedStillUnfinished() {
        val p = notificationPresentation(NotificationKind.OVERDUE)
        assertEquals("OVERDUE", p.code)
        assertEquals("仍未完成", p.stateText)
        assertEquals(NotificationTone.Red, p.tone)
    }

    @Test
    fun todoDueMapsToAmberPending() {
        val p = notificationPresentation(NotificationKind.TODO_DUE)
        assertEquals("TODO_DUE", p.code)
        assertEquals("待完成", p.stateText)
        assertEquals(NotificationTone.Amber, p.tone)
    }

    @Test
    fun reminderMapsToGreenUpcoming() {
        val p = notificationPresentation(NotificationKind.REMINDER)
        assertEquals("REMINDER", p.code)
        assertEquals("待开始", p.stateText)
        assertEquals(NotificationTone.Green, p.tone)
    }

    @Test
    fun milestoneMapsToGreenDone() {
        val p = notificationPresentation(NotificationKind.MILESTONE)
        assertEquals("MILESTONE", p.code)
        assertEquals("已完成", p.stateText)
        assertEquals(NotificationTone.Green, p.tone)
    }

    @Test
    fun everyKindHasCodeAndState() {
        NotificationKind.values().forEach { kind ->
            val p = notificationPresentation(kind)
            assertTrue(p.code.isNotEmpty())
            assertTrue(p.stateText.isNotEmpty())
            assertEquals(kind.name, p.code)
        }
    }

    @Test
    fun envelopeNumbersAreTwoDigitOneBased() {
        assertEquals("01", envelopeNumber(0))
        assertEquals("09", envelopeNumber(8))
        assertEquals("10", envelopeNumber(9))
        assertEquals("11", envelopeNumber(10))
    }
}
