package com.combo.monkeycompanion.character

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import com.combo.monkeycompanion.character.PersonParts.Companion.FACE_SKIN
import com.combo.monkeycompanion.character.PersonParts.Companion.HAIR
import com.combo.monkeycompanion.character.PersonParts.Companion.OTHERS
import kotlin.math.abs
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
        val cheek = mutableListOf<Int>()
        val eyeGap = units.eyeGap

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
                if (label == FACE_SKIN && abs(abs(u) - 0.43f) < 0.17f && v in 0.23f..0.49f && v < noseWingLine) {
                    cheek += brightness(i)
                }
                lower[i] = face[i] && v >= noseWingLine && !lips.contains(px, py)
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
        val reliableBeard = cheek.size >= 8
        if (reliableBeard) {
            cheek.sort()
            val reference = cheek[cheek.size / 2]
            for (i in beard.indices) {
                if (!lower[i]) continue
                val luminance = brightness(i)
                beard[i] = luminance < reference * 0.60f
                stubble[i] = luminance < reference * 0.80f
            }
            for (mask in listOf(beard, stubble)) {
                val smoothed = majority(close(mask, width, height), width, height)
                for (i in mask.indices) mask[i] = smoothed[i] && lower[i]
            }
        }
        // Preserve lighter openings in facial hair with opposite-winding inner contours.
        val beardPaths = paths(beard, width, height, minArea * 0.5f, tolerance, scale, units, 3,
            passes = 3, keepHoles = true)
        val stubblePaths = paths(stubble, width, height, minArea * 0.5f, tolerance, scale, units, 2,
            passes = 3, maxPoints = 24, keepHoles = true)
        return LookShapes(
            version = 2,
            hair = paths(frontMask, width, height, minArea, tolerance, scale, units, 3, passes = 3),
            hairBack = paths(majority(hairBack, width, height), width, height, minArea, tolerance, scale, units, 3, passes = 3),
            beard = beardPaths,
            stubble = stubblePaths,
            faceOutline = faceOutline,
            beardTraced = reliableBeard && (stubblePaths.isNotEmpty() || stubble.none { it }),
        )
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
