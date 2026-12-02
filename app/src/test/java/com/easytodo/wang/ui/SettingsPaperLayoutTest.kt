package com.easytodo.wang.ui

import androidx.compose.ui.unit.dp
import com.easytodo.wang.data.AnimationMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsPaperLayoutTest {
    @Test
    fun settingsAndTaskPapersShareCentralDimensions() {
        listOf(true, false).forEach { narrow ->
            val width = if (narrow) 400.dp else 1200.dp
            val height = if (narrow) 800.dp else 900.dp
            assertEquals(if (narrow) 376.dp else 620.dp, paperWidth(narrow, width))
            assertEquals(if (narrow) 624.dp else 640.dp, paperHeight(narrow, height))
            assertTrue(paperBaseScale(narrow, width, height) > 0f)
        }
        assertEquals(310.dp, 620.dp * paperBaseScale(false, 630.dp, 700.dp))
    }

    @Test
    fun everySettingsPreviewSlotIsBelowCentralPaper() {
        listOf(SettingsMobileSlots, SettingsDesktopSlots).forEach { slots ->
            assertEquals(SettingsSection.entries.size, slots.size)
            assertTrue(slots.all { it.y >= 0.4f })
        }
        assertEquals(
            listOf(SettingsSection.AI, SettingsSection.PERMISSIONS, SettingsSection.SYNC, SettingsSection.ABOUT),
            SettingsSection.entries.toList(),
        )
    }

    @Test
    fun settingsPreviewPosesRemainBelowCenter() {
        listOf(true, false).forEach { narrow ->
            val width = if (narrow) 400.dp else 1200.dp
            val height = if (narrow) 800.dp else 900.dp
            val slots = if (narrow) SettingsMobileSlots else SettingsDesktopSlots
            slots.forEach { slot ->
                val pose = settingsPaperPose(slot, narrow, width, height, paperWidth(narrow, width), paperHeight(narrow, height))
                assertTrue(pose.y > 0.dp)
            }
        }
    }

    @Test
    fun settingsArchiveNumbersUseTwoDigitSequence() {
        assertEquals("01", settingsArchiveNumber(0))
        assertEquals("02", settingsArchiveNumber(1))
        assertEquals("03", settingsArchiveNumber(2))
        assertEquals("09", settingsArchiveNumber(8))
        assertEquals("10", settingsArchiveNumber(9))
    }

    @Test
    fun settingsMotionUsesSharedPaperDurations() {
        assertEquals(0, paperMotionDuration(AnimationMode.OFF))
        assertEquals(150, paperMotionDuration(AnimationMode.FAST))
        assertEquals(300, paperMotionDuration(AnimationMode.FULL))
    }
}
