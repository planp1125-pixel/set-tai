package com.combo.monkeycompanion.character

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import com.combo.monkeycompanion.character.PersonParts.Companion.FACE_SKIN
import com.combo.monkeycompanion.character.PersonParts.Companion.HAIR
import com.combo.monkeycompanion.character.PersonParts.Companion.OTHERS
import kotlin.math.roundToInt

internal object LookTracer {
    fun trace(
        bitmap: Bitmap,
        parts: PersonParts,
        outline: List<Pair<Float, Float>>,
        units: FaceUnits,
        noseWingLine: Float,
        lips: RectF,
    ): LookShapes? {
        if (outline.size < 3) return null
        val scale = (512f / maxOf(bitmap.width, bitmap.height)).coerceAtMost(1f)
        val width = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val height = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        val work = Bitmap.createScaledBitmap(bitmap, width, height, true)
        val colours = IntArray(width * height)
        work.getPixels(colours, 0, width, 0, 0, width, height)
        if (work !== bitmap) work.recycle()

        val left = outline.minOf { it.first }
        val right = outline.maxOf { it.first }
        val faceTop = outline.minOf { it.second }
        val faceBottom = outline.maxOf { it.second }
        val faceWidth = right - left
        val minArea = faceWidth * (faceBottom - faceTop) * scale * scale * 0.015f
        val tolerance = faceWidth * scale * 0.012f
        val inside = BooleanArray(colours.size)
        val face = BooleanArray(colours.size)
        val hair = BooleanArray(colours.size)
        val lower = BooleanArray(colours.size)
        val beard = BooleanArray(colours.size)
        val stubble = BooleanArray(colours.size)
        val faceU = FloatArray(colours.size)
        val faceV = FloatArray(colours.size)
        val eyeGap = units.eyeGap
        // Mask out lip colour, tooth shadows, and the dark corners of a wide smile.
        val mouth = RectF(lips.left - 0.14f * eyeGap, lips.top - 0.035f * eyeGap,
            lips.right + 0.14f * eyeGap, lips.bottom + 0.10f * eyeGap)

        fun brightness(index: Int): Int {
            val c = colours[index]
            return (3 * Color.red(c) + 4 * Color.green(c) + Color.blue(c)) / 8
        }

        for (y in 0 until height) {
            val py = (y + 0.5f) / scale
            for (x in 0 until width) {
                val px = (x + 0.5f) / scale
                val i = y * width + x
                val label = parts.at(px, py)
                hair[i] = label == HAIR
                if (px !in left..right || py !in faceTop..faceBottom || !contains(outline, px, py)) continue
                inside[i] = true
                val (u, v) = units.project(px, py)
                face[i] = label == FACE_SKIN || (v >= noseWingLine && (label == HAIR || label == OTHERS))
                faceU[i] = u
                faceV[i] = v
                lower[i] = face[i] && v >= noseWingLine && !mouth.contains(px, py)
            }
        }

        if (face.count { it } < inside.count { it } * 0.70f) return null
        val faceMask = majority(face, width, height)
        val faceOutline = paths(faceMask, width, height, minArea, tolerance, scale, units, 1)
            .firstOrNull() ?: return null

        val hairOnHead = connectedHair(hair, width, height, left * scale, right * scale, faceTop * scale, eyeGap * scale)
        val hairFront = BooleanArray(colours.size)
        val hairBack = BooleanArray(colours.size)
        for (i in hairOnHead.indices) {
            if (!hairOnHead[i]) continue
            val behindHead = i / width > (units.centerY + 0.10f * eyeGap) * scale && !inside[i]
            if (behindHead) hairBack[i] = true else hairFront[i] = true
        }

        val frontMask = majority(hairFront, width, height)
        joinHairline(frontMask, faceMask, width, height, (units.centerY * scale).toInt(), (eyeGap * scale * 0.26f).roundToInt())
        val chin = outline.maxOf { (x, y) -> units.project(x, y).second }
        val lowerHeight = (chin - noseWingLine).coerceAtLeast(0f)
        val lowerArea = inside.indices.count { inside[it] && faceV[it] >= noseWingLine }
        val rowsPerUnit = eyeGap * scale
        val rowCount = (lowerHeight * rowsPerUnit).roundToInt() + 1
        val rows = IntArray(colours.size) { i ->
            ((faceV[i] - noseWingLine) * rowsPerUnit).roundToInt().coerceIn(0, rowCount - 1)
        }
        val cheekLeft = FloatArray(rowCount)
        val cheekRight = FloatArray(rowCount)
        for (i in inside.indices) {
            if (!inside[i] || faceV[i] < noseWingLine) continue
            val row = rows[i]
            cheekLeft[row] = minOf(cheekLeft[row], faceU[i])
            cheekRight[row] = maxOf(cheekRight[row], faceU[i])
        }
        val samples = Array(rowCount * 2) { mutableListOf<Int>() }
        fun sideIndex(i: Int) = rows[i] * 2 + if (faceU[i] < 0f) 0 else 1
        for (i in lower.indices) {
            if (!lower[i]) continue
            val row = rows[i]
            val edge = if (faceU[i] < 0f) cheekLeft[row] else cheekRight[row]
            if (edge == 0f || faceU[i] / edge !in 0.58f..0.87f) continue
            val x = (i % width + 0.5f) / scale
            val y = (i / width + 0.5f) / scale
            if (parts.isFaceSkin(x, y)) samples[sideIndex(i)] += brightness(i)
        }
        val cheek = IntArray(samples.size) { i ->
            // Narrow, leveled rows keep the reference under the same lighting as the candidate.
            val local = mutableListOf<Int>()
            for (j in i - 4..i + 4 step 2) if (j in samples.indices) local.addAll(samples[j])
            local.sort()
            if (local.size >= 5) local[local.size * 3 / 4] else 0
        }
        val chinGuard = chin - maxOf(0.045f, lowerHeight * 0.055f)
        for (i in beard.indices) {
            lower[i] = lower[i] && faceV[i] < chinGuard
            val reference = cheek[sideIndex(i)]
            if (!lower[i] || reference <= 0) continue
            val value = brightness(i)
            beard[i] = value < reference * 0.60f
            stubble[i] = value < reference * 0.80f
        }
        for (mask in listOf(beard, stubble)) {
            val smoothed = majority(close(mask, width, height), width, height)
            for (i in mask.indices) mask[i] = smoothed[i] && mask[i]
        }
        val enoughBeard = lowerArea > 0 && stubble.count { it } >= lowerArea * 0.08f &&
            stubble.indices.any { stubble[it] && faceV[it] <= chin - lowerHeight * 0.23f }
        // A lone blob at the edge of the face is likely a cast shadow, even if it covers 8%.
        // Use the retained outer paths so small flecks on the other cheek cannot validate it.
        val lightPaths = if (enoughBeard) paths(stubble, width, height, minArea * 0.5f, tolerance, scale, units, 2,
            passes = 3, maxPoints = 24, keepHoles = true) else emptyList()
        val spans = lightPaths.filter { path ->
            val y = (1 until path.points.size step 2).map { path.points[it] }
            signedArea(path) > 0f && y.max() - y.min() >= 0.15f
        }.map { path ->
            val x = (path.points.indices step 2).map { path.points[it] }
            x.min() to x.max()
        }
        val supported = spans.any { (l, r) -> minOf(r, 0.34f) - maxOf(l, -0.34f) >= 0.22f } ||
            (spans.any { it.first < -0.50f } && spans.any { it.second > 0.50f })
        val beardPaths = if (supported) paths(beard, width, height, minArea * 0.5f, tolerance, scale, units, 3,
            passes = 3, keepHoles = true) else emptyList()
        return LookShapes(
            version = 2,
            hair = paths(frontMask, width, height, minArea, tolerance, scale, units, 3, passes = 3),
            hairBack = paths(majority(hairBack, width, height), width, height, minArea, tolerance, scale, units, 3, passes = 3),
            beard = beardPaths,
            stubble = if (supported) lightPaths else emptyList(),
            faceOutline = faceOutline,
            beardTraced = true,
        )
    }

    private fun signedArea(path: ShapePath): Float {
        val p = path.points
        var area = 0f
        for (i in p.indices step 2) {
            val next = (i + 2) % p.size
            area += p[i] * p[next + 1] - p[next] * p[i + 1]
        }
        return area * 0.5f
    }

    /** Bridge a narrow gap between independently traced mask edges and overlap the forehead slightly. */
    private fun joinHairline(hair: BooleanArray, face: BooleanArray, width: Int, height: Int, eyeY: Int, maxGap: Int) {
        for (x in 0 until width) {
            var lastHair = -1
            for (y in 0..eyeY.coerceIn(0, height - 1)) {
                val i = y * width + x
                if (hair[i]) lastHair = y
                if (!face[i] || lastHair < 0) continue
                if (y - lastHair <= maxGap) {
                    for (bridgeY in lastHair..minOf(y + 2, height - 1)) hair[bridgeY * width + x] = true
                }
                break
            }
        }
    }

    private fun paths(
        mask: BooleanArray, width: Int, height: Int, area: Float, tolerance: Float,
        scale: Float, units: FaceUnits, count: Int, passes: Int = 2, maxPoints: Int = 48, keepHoles: Boolean = false,
    ): List<ShapePath> = LookContours.trace(mask, width, height, area, tolerance, count, passes, maxPoints, keepHoles)
        .mapNotNull { loop ->
            val points = loop.flatMap { (x, y) ->
                val (u, v) = units.project(x / scale, y / scale)
                listOf(u, v)
            }
            if (points.all { it in -8f..8f }) ShapePath(points) else null
        }

    private fun contains(path: List<Pair<Float, Float>>, x: Float, y: Float): Boolean {
        var inside = false
        var previous = path.last()
        for (point in path) {
            val (ax, ay) = previous
            val (bx, by) = point
            if ((ay > y) != (by > y) && x < ax + (bx - ax) * (y - ay) / (by - ay)) inside = !inside
            previous = point
        }
        return inside
    }

    private fun connectedHair(
        mask: BooleanArray, width: Int, height: Int, left: Float, right: Float, top: Float, eyeGap: Float,
    ): BooleanArray {
        val kept = BooleanArray(mask.size)
        val queue = IntArray(mask.size)
        var tail = 0
        fun add(i: Int) {
            if (mask[i] && !kept[i]) {
                kept[i] = true
                queue[tail++] = i
            }
        }
        val start = (top - eyeGap * 0.4f).roundToInt().coerceIn(0, height - 1)
        val end = (top + eyeGap * 0.6f).roundToInt().coerceIn(0, height - 1)
        for (y in start..end) {
            for (x in left.roundToInt().coerceIn(0, width - 1)..right.roundToInt().coerceIn(0, width - 1)) {
                add(y * width + x)
            }
        }
        var head = 0
        while (head < tail) {
            val i = queue[head++]
            if (i % width > 0) add(i - 1)
            if (i % width < width - 1) add(i + 1)
            if (i >= width) add(i - width)
            if (i < mask.size - width) add(i + width)
        }
        return kept
    }

    private fun majority(mask: BooleanArray, width: Int, height: Int): BooleanArray =
        neighbourhood(mask, width, height, radius = 1, threshold = 5)

    private fun close(mask: BooleanArray, width: Int, height: Int): BooleanArray {
        val expanded = neighbourhood(mask, width, height, radius = 2, threshold = 1)
        return neighbourhood(expanded, width, height, radius = 2, threshold = 25)
    }

    private fun neighbourhood(mask: BooleanArray, width: Int, height: Int, radius: Int, threshold: Int): BooleanArray {
        val stride = width + 1
        val sums = IntArray(stride * (height + 1))
        for (y in 0 until height) {
            var row = 0
            for (x in 0 until width) {
                if (mask[y * width + x]) row++
                sums[(y + 1) * stride + x + 1] = row + sums[y * stride + x + 1]
            }
        }
        return BooleanArray(mask.size) { i ->
            val x = i % width
            val y = i / width
            val left = (x - radius).coerceAtLeast(0)
            val right = (x + radius + 1).coerceAtMost(width)
            val top = (y - radius).coerceAtLeast(0)
            val bottom = (y + radius + 1).coerceAtMost(height)
            sums[bottom * stride + right] - sums[top * stride + right] -
                sums[bottom * stride + left] + sums[top * stride + left] >= threshold
        }
    }
}
