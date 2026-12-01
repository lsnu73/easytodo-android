package com.easytodo.wang.notifications

import com.easytodo.wang.data.NotificationKind
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationRoutingTest {
    @Test
    fun onlyReminderUsesSystemPopup() {
        assertTrue(usesSystemPopup(NotificationKind.REMINDER))
    }

    @Test
    fun otherKindsStayInAppOnly() {
        val inAppOnly = NotificationKind.entries - NotificationKind.REMINDER
        inAppOnly.forEach { kind ->
            assertFalse(kind.name, usesSystemPopup(kind))
        }
    }
}
