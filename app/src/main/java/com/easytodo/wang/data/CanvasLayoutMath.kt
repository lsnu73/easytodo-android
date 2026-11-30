package com.easytodo.wang.data

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min

object CanvasLayoutMath {
    const val CardWidth = 118.5f
    const val CardHeight = 58.5f
    private const val ColumnStep = 150f
    private const val RowStep = 84f
    private const val Margin = 12f
    private const val Gap = 12f

    fun reset(ids: List<String>, viewportWidth: Float, viewportHeight: Float): CanvasLayout {
        if (ids.isEmpty()) return CanvasLayout()
        val columns = if (viewportWidth > 0f) {
            floor(viewportWidth / ColumnStep).toInt().coerceIn(1, ids.size)
        } else {
            ids.size.coerceAtMost(3)
        }
        val rows = (ids.size + columns - 1) / columns
        val contentWidth = (columns - 1) * ColumnStep + CardWidth
        val contentHeight = (rows - 1) * RowStep + CardHeight
        val zoom = if (viewportWidth > Margin * 2 && viewportHeight > Margin * 2) {
            min(1f, min((viewportWidth - Margin * 2) / contentWidth, (viewportHeight - Margin * 2) / contentHeight))
        } else 1f
        return CanvasLayout(
            cards = ids.mapIndexed { index, id ->
                id to CanvasPoint(Margin + (index % columns) * ColumnStep, Margin + (index / columns) * RowStep)
            }.toMap(),
            zoom = zoom,
        )
    }

    fun placeNewCards(
        ids: List<String>,
        existing: Map<String, CanvasPoint>,
        anchor: CanvasPoint,
        viewportWidth: Float,
        viewportHeight: Float,
        pan: CanvasPoint = CanvasPoint(),
        zoom: Float = 1f,
    ): Map<String, CanvasPoint> {
        if (ids.isEmpty()) return existing
        val safeZoom = zoom.takeIf { it > 0f } ?: 1f
        val minX = -pan.x / safeZoom
        val minY = -pan.y / safeZoom
        val maxX = minX + viewportWidth / safeZoom
        val maxY = minY + viewportHeight / safeZoom
        val placed = existing.toMutableMap()
        val pending = ids.filterNot { it in existing }.distinct()
        pending.forEach { id ->
            val candidates = generateSequence(0) { it + 1 }.take(20).flatMap { ring ->
                val minColumn = floor((minX - Margin) / ColumnStep).toInt() - ring
                val maxColumn = floor((maxX - Margin) / ColumnStep).toInt() + ring
                val minRow = floor((minY - Margin) / RowStep).toInt() - ring
                val maxRow = floor((maxY - Margin) / RowStep).toInt() + ring
                (minRow..maxRow).flatMap { row -> (minColumn..maxColumn).map { column -> column to row } }
            }.distinct().map { (column, row) ->
                CanvasPoint(Margin + column * ColumnStep, Margin + row * RowStep)
            }.filter { point ->
                point.x in (minX + 4f)..(maxX - CardWidth - 4f) &&
                    point.y in (minY + 4f)..(maxY - CardHeight - 4f)
            }.sortedWith(compareBy<CanvasPoint> {
                abs(it.x - anchor.x) + abs(it.y - anchor.y)
            }.thenBy { it.x }.thenBy { it.y })
            val free = candidates.firstOrNull { point -> placed.values.none { overlaps(point, it) } }
                ?: placed.values.maxOfOrNull { it.y + CardHeight + Gap }
                    ?.let { CanvasPoint(anchor.x.coerceAtLeast(minX + 4f), it + Gap) }
                ?: anchor
            placed[id] = free
        }
        return placed
    }

    private fun overlaps(first: CanvasPoint, second: CanvasPoint): Boolean =
        abs(first.x - second.x) < CardWidth + Gap && abs(first.y - second.y) < CardHeight + Gap
}
