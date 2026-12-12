package com.easytodo.wang.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DamagedPaperPolygonTest {
    private val width = 900f
    private val height = 1200f

    private fun points() = damagedPaperPolygon(width, height, notch = 12f, step = 140f)

    @Test
    fun polygonIsDeterministic() {
        assertTrue(points().contentEquals(points()))
    }

    @Test
    fun polygonFormsClosedQuadrilateralWithNotches() {
        val polygon = points()
        assertTrue("坐标必须成对出现", polygon.size % 2 == 0)
        assertTrue("至少包含四个角之外的缺口点", polygon.size / 2 > 4)
        assertEquals(0f, polygon[0], 0f)
        assertEquals(0f, polygon[1], 0f)
    }

    @Test
    fun everyPointStaysInsidePaperBounds() {
        val polygon = points()
        var index = 0
        while (index + 1 < polygon.size) {
            val x = polygon[index]
            val y = polygon[index + 1]
            assertTrue("x=$x", x in 0f..width)
            assertTrue("y=$y", y in 0f..height)
            index += 2
        }
    }

    @Test
    fun seedChangesEdgeDamage() {
        val first = damagedPaperPolygon(width, height, notch = 12f, step = 140f, seed = 1)
        val second = damagedPaperPolygon(width, height, notch = 12f, step = 140f, seed = 2)
        assertTrue(!first.contentEquals(second))
    }

    @Test
    fun tinySheetDegradesToPlainRectangle() {
        val polygon = damagedPaperPolygon(20f, 20f, notch = 12f, step = 140f)
        assertEquals(8, polygon.size)
    }
}
