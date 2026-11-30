package com.easytodo.wang.data

/** Result of a rail layout: [lanes] is the occupied lane count, [col] maps each row to its circle column,
 *  [lane] maps each forward edge to its lane, and [crossings] is the diagnostic crossing count.
 */
data class RailLayoutResult(
    val lanes: Int,
    val col: Map<String, Int>,
    val lane: Map<Pair<String, String>, Int>,
    val crossings: Int,
)

/** Line-driven lane layout for dependency graphs, ported from easyTodo.Core's RailLayout. */
object RailLayout {
    const val DefaultMaxLanes = 3

    private data class LineKey(val kind: Kind, val from: String, val to: String) {
        enum class Kind { FROM, TO, EDGE }
    }

    private data class LineInfo(
        var start: Int = Int.MAX_VALUE,
        var end: Int = Int.MIN_VALUE,
        val from: MutableSet<String> = mutableSetOf(),
    )

    private data class Placed(
        val lanes: Int,
        val col: Map<String, Int>,
        val laneByLine: Map<LineKey, Int>,
    )

    private data class Span(val top: Int, val bottom: Int)

    /** Kotlin-style alias used by the timeline view. */
    fun layout(
        rows: List<String>,
        edges: List<Pair<String, String>>,
        maxLanes: Int = DefaultMaxLanes,
    ): RailLayoutResult? = Layout(rows, edges, maxLanes)

    /** Lays out [rows] and [edges], returning null when there are no forward edges or [maxLanes] is exceeded. */
    fun Layout(
        rows: List<String>,
        edges: List<Pair<String, String>>,
        maxLanes: Int = DefaultMaxLanes,
    ): RailLayoutResult? {
        val index = mutableMapOf<String, Int>()
        for (r in rows.indices) index[rows[r]] = r

        val forward = edges.filter { (from, to) ->
            val ra = index[from]
            val rb = index[to]
            ra != null && rb != null && ra < rb
        }
        if (forward.isEmpty()) return null

        val outs = mutableMapOf<String, Int>()
        for ((from, _) in forward) outs[from] = (outs[from] ?: 0) + 1
        fun fanOut(edge: Pair<String, String>): Boolean = (outs[edge.first] ?: 0) > 1

        var best: RailLayoutResult? = null
        for (mode in 0..3) {
            fun lineOf(edge: Pair<String, String>): LineKey {
                val isFanOut = fanOut(edge)
                return when {
                    (mode == 0 || mode == 1) && isFanOut ->
                        LineKey(LineKey.Kind.FROM, edge.first, "")
                    (mode == 0 || mode == 2) && !isFanOut ->
                        LineKey(LineKey.Kind.TO, "", edge.second)
                    else -> LineKey(LineKey.Kind.EDGE, edge.first, edge.second)
                }
            }

            val placed = Place(rows, index, forward, { lineOf(it) }, maxLanes) ?: continue
            val laneOfEdge = LinkedHashMap<Pair<String, String>, Int>(forward.size)
            for (edge in forward) laneOfEdge[edge] = placed.laneByLine.getValue(lineOf(edge))
            val crossings = Crossings(placed.col, laneOfEdge, forward, index)

            if (best == null || crossings < best.crossings ||
                (crossings == best.crossings && placed.lanes < best.lanes)
            ) {
                best = RailLayoutResult(placed.lanes, placed.col, laneOfEdge, crossings)
            }
        }
        return best
    }

    private fun Place(
        rows: List<String>,
        index: Map<String, Int>,
        edges: List<Pair<String, String>>,
        lineOf: (Pair<String, String>) -> LineKey,
        max: Int,
    ): Placed? {
        val lines = LinkedHashMap<LineKey, LineInfo>()
        for (edge in edges) {
            val key = lineOf(edge)
            val info = lines.getOrPut(key) { LineInfo() }
            info.start = minOf(info.start, index.getValue(edge.first))
            info.end = maxOf(info.end, index.getValue(edge.second))
            info.from.add(edge.first)
        }
        fun merges(key: LineKey): Boolean = lines.getValue(key).from.size > 1

        val starting = Array(rows.size) { mutableListOf<LineKey>() }
        val ending = Array(rows.size) { mutableListOf<LineKey>() }
        for ((key, info) in lines) {
            starting[info.start].add(key)
            ending[info.end].add(key)
        }

        val lane = mutableMapOf<LineKey, Int>()
        val col = LinkedHashMap<String, Int>(rows.size)
        val taken = mutableMapOf<Int, LineKey?>()
        var takenLength = 0
        var lanes = 1

        for (r in rows.indices) {
            val ends = ending[r]
            val c = if (ends.isNotEmpty()) ends.minOf { lane.getValue(it) } else Free(taken, null)
            col[rows[r]] = c
            for (key in ends) taken[lane.getValue(key)] = null

            val ordered = starting[r]
            ordered.sortWith(
                compareBy<LineKey> { if (merges(it)) 1 else 0 }
                    .thenBy { lines.getValue(it).end },
            )
            for (n in ordered.indices) {
                val key = ordered[n]
                val i = if (n == 0 && !merges(key) && !Occupied(taken, c)) c else Free(taken, c)
                if (i >= max) return null
                taken[i] = key
                takenLength = maxOf(takenLength, i + 1)
                lane[key] = i
            }
            lanes = maxOf(lanes, maxOf(takenLength, c + 1))
            if (lanes > max) return null
        }
        return Placed(lanes, col, lane)
    }

    private fun Occupied(taken: Map<Int, LineKey?>, i: Int): Boolean = taken[i] != null

    private fun Free(taken: Map<Int, LineKey?>, besides: Int?): Int {
        var i = 0
        while (Occupied(taken, i) || i == besides) i++
        return i
    }

    private fun Crossings(
        col: Map<String, Int>,
        laneOfEdge: Map<Pair<String, String>, Int>,
        edges: List<Pair<String, String>>,
        index: Map<String, Int>,
    ): Int {
        val row = 64
        val half = row / 2
        val bendWindow = 20

        val runs = mutableMapOf<Int, MutableList<Span>>()
        for (edge in edges) {
            val lane = laneOfEdge.getValue(edge)
            val top = index.getValue(edge.first) * row + if (col.getValue(edge.first) == lane) half else row
            val bottom = index.getValue(edge.second) * row + if (col.getValue(edge.second) == lane) half else 0
            runs.getOrPut(lane) { mutableListOf() }.add(Span(top, bottom))
        }
        val spans = runs.mapValues { (_, laneRuns) -> Join(laneRuns) }

        val bends = LinkedHashSet<Triple<Int, Int, Int>>()
        for (edge in edges) {
            val lane = laneOfEdge.getValue(edge)
            val fromCol = col.getValue(edge.first)
            val toCol = col.getValue(edge.second)
            if (fromCol != lane) {
                bends.add(Triple(index.getValue(edge.first) * row + row - bendWindow, fromCol, lane))
            }
            if (toCol != lane) {
                bends.add(Triple(index.getValue(edge.second) * row, toCol, lane))
            }
        }

        val next = mutableMapOf<Int, Int>()
        var count = 0
        for ((top, a, b) in bends.sortedBy { it.first }) {
            for (c in minOf(a, b) + 1 until maxOf(a, b)) {
                val laneSpans = spans[c] ?: emptyList()
                var i = next[c] ?: 0
                while (i < laneSpans.size && laneSpans[i].bottom <= top) i++
                next[c] = i
                if (i < laneSpans.size && laneSpans[i].top < top + bendWindow) count++
            }
        }
        return count
    }

    private fun Join(runs: List<Span>): List<Span> {
        val spans = mutableListOf<Span>()
        for (run in runs.sortedBy { it.top }) {
            val last = spans.lastOrNull()
            if (last != null && run.top <= last.bottom) {
                spans[spans.lastIndex] = last.copy(bottom = maxOf(last.bottom, run.bottom))
            } else {
                spans.add(run)
            }
        }
        return spans
    }
}
