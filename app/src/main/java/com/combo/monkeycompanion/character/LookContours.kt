package com.combo.monkeycompanion.character

import kotlin.math.abs
import kotlin.math.hypot

/** Traces closed outer boundaries along the edges of a binary pixel mask. */
internal object LookContours {
    fun trace(
        mask: BooleanArray, width: Int, height: Int, minArea: Float, tolerance: Float, limit: Int,
        passes: Int = 2, maxPoints: Int = 48, keepHoles: Boolean = false,
    ): List<List<Pair<Float, Float>>> {
        val stride = width + 1
        val edges = IntArray(stride * (height + 1))
        for (y in 0 until height) {
            for (x in 0 until width) {
                val i = y * width + x
                if (!mask[i]) continue
                val v = y * stride + x
                if (y == 0 || !mask[i - width]) edges[v] = edges[v] or 1
                if (x == width - 1 || !mask[i + 1]) edges[v + 1] = edges[v + 1] or 2
                if (y == height - 1 || !mask[i + width]) edges[v + stride + 1] = edges[v + stride + 1] or 4
                if (x == 0 || !mask[i - 1]) edges[v + stride] = edges[v + stride] or 8
            }
        }

        val steps = intArrayOf(1, stride, -1, -stride)
        val loops = mutableListOf<Pair<Float, List<Pair<Float, Float>>>>()
        for (start in edges.indices) {
            while (edges[start] != 0) {
                var vertex = start
                var direction = Integer.numberOfTrailingZeros(edges[vertex])
                val points = ArrayList<Pair<Float, Float>>()
                var area = 0f
                do {
                    edges[vertex] = edges[vertex] and (1 shl direction).inv()
                    val x = vertex % stride
                    val y = vertex / stride
                    points += x.toFloat() to y.toFloat()
                    vertex += steps[direction]
                    area += (x * (vertex / stride) - y * (vertex % stride)) / 2f
                    if (vertex == start || edges[vertex] == 0) break
                    // Keep the filled pixels to the right at diagonal contacts.
                    direction = when {
                        edges[vertex] and (1 shl ((direction + 1) % 4)) != 0 -> (direction + 1) % 4
                        edges[vertex] and (1 shl direction) != 0 -> direction
                        edges[vertex] and (1 shl ((direction + 3) % 4)) != 0 -> (direction + 3) % 4
                        else -> (direction + 2) % 4
                    }
                } while (true)
                if (vertex == start && points.size >= 3 && (area >= minArea || keepHoles && -area >= minArea)) loops += area to points
            }
        }
        return loops.sortedByDescending { abs(it.first) }.take(limit).mapNotNull { (_, points) ->
            simplifyClosed(points, tolerance).takeIf { it.size >= 3 }?.let { roundAndLimit(it, passes, maxPoints) }
        }
    }

    /** Douglas–Peucker over an explicitly closed loop. */
    internal fun simplifyClosed(points: List<Pair<Float, Float>>, tolerance: Float): List<Pair<Float, Float>> {
        if (points.size < 4) return points
        val closed = points + points.first()
        val keep = BooleanArray(closed.size)
        keep[0] = true
        keep[closed.lastIndex] = true
        val pending = ArrayDeque<Pair<Int, Int>>()
        pending += 0 to closed.lastIndex
        while (pending.isNotEmpty()) {
            val (start, end) = pending.removeLast()
            val (x, y) = closed[start]
            val dx = closed[end].first - x
            val dy = closed[end].second - y
            val lengthSquared = dx * dx + dy * dy
            var furthest = -1
            var distanceSquared = tolerance * tolerance
            for (i in start + 1 until end) {
                val px = closed[i].first - x
                val py = closed[i].second - y
                val fraction = if (lengthSquared == 0f) 0f else ((px * dx + py * dy) / lengthSquared).coerceIn(0f, 1f)
                val ex = px - fraction * dx
                val ey = py - fraction * dy
                val distance = ex * ex + ey * ey
                if (distance > distanceSquared) {
                    distanceSquared = distance
                    furthest = i
                }
            }
            if (furthest >= 0) {
                keep[furthest] = true
                pending += start to furthest
                pending += furthest to end
            }
        }
        return points.filterIndexed { i, _ -> keep[i] }
    }

    internal fun roundAndLimit(points: List<Pair<Float, Float>>, passes: Int = 2, maxPoints: Int = 48): List<Pair<Float, Float>> {
        var rounded = points
        repeat(passes) {
            rounded = rounded.indices.flatMap { i ->
                val (x, y) = rounded[i]
                val (nx, ny) = rounded[(i + 1) % rounded.size]
                listOf((x * 0.75f + nx * 0.25f) to (y * 0.75f + ny * 0.25f),
                    (x * 0.25f + nx * 0.75f) to (y * 0.25f + ny * 0.75f))
            }
        }
        if (rounded.size <= maxPoints) return rounded

        val lengths = FloatArray(rounded.size + 1)
        for (i in rounded.indices) {
            val (x, y) = rounded[i]
            val (nx, ny) = rounded[(i + 1) % rounded.size]
            lengths[i + 1] = lengths[i] + hypot(nx - x, ny - y)
        }
        var segment = 0
        return List(maxPoints) { i ->
            val position = i * lengths.last() / maxPoints
            while (segment < rounded.lastIndex && lengths[segment + 1] <= position) segment++
            val (x, y) = rounded[segment]
            val (nx, ny) = rounded[(segment + 1) % rounded.size]
            val t = (position - lengths[segment]) / (lengths[segment + 1] - lengths[segment]).coerceAtLeast(0.001f)
            (x + (nx - x) * t) to (y + (ny - y) * t)
        }
    }
}
