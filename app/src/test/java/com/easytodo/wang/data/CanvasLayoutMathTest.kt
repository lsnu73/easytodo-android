package com.easytodo.wang.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CanvasLayoutMathTest {
    @Test
    fun resetArrangesEveryCardWithoutOverlapInSmallViewport() {
        val ids = (1..12).map { "task-$it" }

        val layout = CanvasLayoutMath.reset(ids, 320f, 240f)

        assertEquals(ids.toSet(), layout.cards.keys)
        assertEquals(CanvasPoint(), layout.pan)
        assertTrue(layout.zoom < 1f)
        assertNoScreenOverlap(layout, 320f, 240f)
    }

    @Test
    fun resetKeepsCardGapsAtNormalZoom() {
        val layout = CanvasLayoutMath.reset(listOf("a", "b", "c", "d"), 600f, 400f)

        assertEquals(1f, layout.zoom)
        assertNoScreenOverlap(layout, 600f, 400f)
    }

    @Test
    fun newCardsAvoidExistingCardsAndEachOther() {
        val existing = mapOf(
            "existing" to CanvasPoint(12f, 12f),
            "dragged" to CanvasPoint(162f, 12f),
        )

        val placed = CanvasLayoutMath.placeNewCards(
            ids = listOf("new-1", "new-2", "new-3"),
            existing = existing,
            anchor = CanvasPoint(12f, 12f),
            viewportWidth = 600f,
            viewportHeight = 400f,
        )

        assertEquals(existing["existing"], placed["existing"])
        assertEquals(existing["dragged"], placed["dragged"])
        assertNoOverlap(placed)
    }

    @Test
    fun placingBeyondViewportCapacityStillNeverOverlaps() {
        val placed = CanvasLayoutMath.placeNewCards(
            ids = (1..20).map { "task-$it" },
            existing = emptyMap(),
            anchor = CanvasPoint(12f, 12f),
            viewportWidth = 320f,
            viewportHeight = 240f,
        )

        assertEquals(20, placed.size)
        assertNoOverlap(placed)
    }

    @Test
    fun placementAccountsForPanAndZoom() {
        val existing = mapOf("existing" to CanvasPoint(12f, 12f))

        val placed = CanvasLayoutMath.placeNewCards(
            ids = listOf("new"),
            existing = existing,
            anchor = CanvasPoint(62f, 12f),
            viewportWidth = 300f,
            viewportHeight = 300f,
            pan = CanvasPoint(-50f, 0f),
            zoom = 2f,
        )

        assertNoOverlap(placed)
        assertTrue(placed.getValue("new").x >= -25f)
    }

    @Test
    fun emptyResetAndPlacementLeaveLayoutUntouched() {
        assertEquals(CanvasLayout(), CanvasLayoutMath.reset(emptyList(), 320f, 240f))
        val existing = mapOf("a" to CanvasPoint(10f, 10f))
        assertEquals(existing, CanvasLayoutMath.placeNewCards(emptyList(), existing, CanvasPoint(), 320f, 240f))
    }

    private fun assertNoScreenOverlap(layout: CanvasLayout, width: Float, height: Float) {
        val screenCards = layout.cards.mapValues { (_, point) ->
            CanvasPoint(point.x * layout.zoom, point.y * layout.zoom)
        }
        assertNoOverlap(screenCards, CanvasLayoutMath.CardWidth * layout.zoom, CanvasLayoutMath.CardHeight * layout.zoom)
        screenCards.values.forEach { point ->
            assertTrue(point.x >= 0f && point.y >= 0f)
            assertTrue(point.x + CanvasLayoutMath.CardWidth * layout.zoom <= width + 0.01f)
            assertTrue(point.y + CanvasLayoutMath.CardHeight * layout.zoom <= height + 0.01f)
        }
    }

    private fun assertNoOverlap(cards: Map<String, CanvasPoint>) {
        assertNoOverlap(cards, CanvasLayoutMath.CardWidth, CanvasLayoutMath.CardHeight)
    }

    private fun assertNoOverlap(cards: Map<String, CanvasPoint>, width: Float, height: Float) {
        val entries = cards.entries.toList()
        entries.forEachIndexed { index, (_, first) ->
            entries.drop(index + 1).forEach { (_, second) ->
                val separated = kotlin.math.abs(first.x - second.x) >= width ||
                    kotlin.math.abs(first.y - second.y) >= height
                assertTrue("$first overlaps $second", separated)
            }
        }
    }
}
