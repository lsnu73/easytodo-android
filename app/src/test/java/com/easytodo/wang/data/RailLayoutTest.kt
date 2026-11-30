package com.easytodo.wang.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RailLayoutTest {
    @Test
    fun chainUsesOneLane() {
        val (rows, edges) = graph(4, 0 to 1, 1 to 2, 2 to 3)

        val layout = RailLayout.Layout(rows, edges)

        assertNotNull(layout)
        assertEquals(1, layout!!.lanes)
    }

    @Test
    fun fanOutUsesTwoLanesWithoutCrossings() {
        val (rows, edges) = graph(6, 0 to 1, 0 to 2, 0 to 3, 0 to 4, 0 to 5)

        val layout = RailLayout.Layout(rows, edges)

        assertNotNull(layout)
        assertEquals(2, layout!!.lanes)
        assertEquals(0, layout.crossings)
    }

    @Test
    fun fanOutKeepsEveryBranchConnectedToSharedTrunk() {
        val (rows, edges) = graph(3, 0 to 1, 0 to 2)

        val layout = RailLayout.Layout(rows, edges)

        assertNotNull(layout)
        assertEquals(2, layout!!.lanes)
        assertEquals(setOf(id(0) to id(1), id(0) to id(2)), layout.lane.keys)
        assertEquals(0, layout.lane.getValue(id(0) to id(1)))
        assertEquals(0, layout.lane.getValue(id(0) to id(2)))
        assertEquals(0, layout.col.getValue(id(0)))
        assertEquals(1, layout.col.getValue(id(1)))
        assertEquals(0, layout.col.getValue(id(2)))
    }

    @Test
    fun fanInUsesTwoLanesWithoutCrossings() {
        val (rows, edges) = graph(6, 0 to 5, 1 to 5, 2 to 5, 3 to 5, 4 to 5)

        val layout = RailLayout.Layout(rows, edges)

        assertNotNull(layout)
        assertEquals(2, layout!!.lanes)
        assertEquals(0, layout.crossings)
    }

    @Test
    fun fanOutThenFanInUsesThreeLanesWithoutCrossings() {
        val (rows, edges) = graph(
            6,
            0 to 1, 0 to 2, 0 to 3, 0 to 4,
            1 to 5, 2 to 5, 3 to 5, 4 to 5,
        )

        val layout = RailLayout.Layout(rows, edges)

        assertNotNull(layout)
        assertEquals(3, layout!!.lanes)
        assertEquals(0, layout.crossings)
        assertEquals(6, layout.col.size)
    }

    @Test
    fun prefersExtraLaneOverCrossing() {
        val (rows, edges) = graph(4, 0 to 2, 0 to 3, 1 to 3)

        val layout = RailLayout.Layout(rows, edges)

        assertNotNull(layout)
        assertEquals(0, layout!!.crossings)
        assertEquals(3, layout.lanes)
    }

    @Test
    fun overLimitReturnsNullAndExactLimitFits() {
        val (denseRows, denseEdges) = graph(
            250,
            *(0 until 125).flatMap { from -> (125 until 250).map { to -> from to to } }.toTypedArray(),
        )
        assertNull(RailLayout.Layout(denseRows, denseEdges))

        val (chainRows, chainEdges) = graph(3, 0 to 1, 1 to 2)
        assertNotNull(RailLayout.Layout(chainRows, chainEdges, maxLanes = 1))
    }

    @Test
    fun noEdgesReturnsNull() {
        val (rows, edges) = graph(2)

        assertNull(RailLayout.Layout(rows, edges))
    }

    @Test
    fun backwardEdgeIsSkipped() {
        val (rows, edges) = graph(3, 1 to 2, 2 to 0)

        val layout = RailLayout.Layout(rows, edges)

        assertNotNull(layout)
        assertEquals(setOf(id(1) to id(2)), layout!!.lane.keys)
    }

    @Test
    fun multiplePredecessorsKeepEveryEdgeLane() {
        val (rows, edges) = graph(6, 0 to 5, 1 to 5, 2 to 5, 3 to 5, 4 to 5)

        val layout = RailLayout.Layout(rows, edges)

        assertNotNull(layout)
        assertEquals(edges.toSet(), layout!!.lane.keys)
        assertTrue(layout.lane.values.all { it in 0 until layout.lanes })
    }

    @Test
    fun lineKeysDoNotCollideForDelimiterContainingIds() {
        val rows = listOf("to X", "D", "Y", "X>Y", "E")
        val edges = listOf("to X" to "Y", "to X" to "E", "D" to "X>Y")

        val layout = RailLayout.Layout(rows, edges)

        assertNotNull(layout)
        assertTrue(layout!!.lane.getValue("to X" to "Y") != layout.lane.getValue("D" to "X>Y"))
    }

    @Test
    fun columnNumbersAreValid() {
        val (rows, edges) = graph(
            6,
            0 to 1, 0 to 2, 0 to 3, 0 to 4,
            1 to 5, 2 to 5, 3 to 5, 4 to 5,
        )

        val layout = RailLayout.Layout(rows, edges)

        assertNotNull(layout)
        assertEquals(rows.toSet(), layout!!.col.keys)
        assertTrue(layout.col.values.all { it in 0 until layout.lanes })
        assertTrue(layout.lane.values.all { it in 0 until layout.lanes })
        for (edge in edges) {
            val from = rows.indexOf(edge.first)
            val to = rows.indexOf(edge.second)
            for (row in from + 1 until to) {
                assertFalse(layout.col.getValue(rows[row]) == layout.lane.getValue(edge))
            }
        }
    }

    private fun id(n: Int): String = "00000000-0000-0000-0000-${n.toString().padStart(12, '0')}"

    private fun graph(rowCount: Int, vararg edges: Pair<Int, Int>): Pair<List<String>, List<Pair<String, String>>> {
        val rows = (0 until rowCount).map(::id)
        val mappedEdges = edges.map { (from, to) -> id(from) to id(to) }
        return rows to mappedEdges
    }
}
