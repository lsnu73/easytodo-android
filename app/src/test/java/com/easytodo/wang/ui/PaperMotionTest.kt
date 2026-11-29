package com.easytodo.wang.ui

import com.easytodo.wang.data.AnimationMode
import org.junit.Assert.assertEquals
import org.junit.Test

class PaperMotionTest {
    @Test
    fun usesDesktopDurationsForAllAnimationModes() {
        assertEquals(0, paperMotionDuration(AnimationMode.OFF))
        assertEquals(150, paperMotionDuration(AnimationMode.FAST))
        assertEquals(300, paperMotionDuration(AnimationMode.FULL))
    }
}
