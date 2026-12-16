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
        for (i in colours.indices) {
            val c = colours[i]
            colours[i] = (3 * Color.red(c) + 4 * Color.green(c) + Color.blue(c)) / 8
        }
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
        val hairOnHead = connectedHair(hair, width, height, left * scale, right * scale, faceTop * scale, eyeGap * scale)
        val hairFront = BooleanArray(colours.size)
        val hairBack = BooleanArray(colours.size)
        for (i in hairOnHead.indices) {
            if (!hairOnHead[i]) continue
            // v10.63: inside the face, below the brows, it is never hair (glasses frames, shadows)
            if (inside[i] && faceV[i] > -0.30f) continue
            val behindHead = i / width > (units.centerY + 0.10f * eyeGap) * scale && !inside[i]
            if (behindHead) hairBack[i] = true else hairFront[i] = true
        }

        var frontMask = majority(hairFront, width, height)
        extendForeheadToHair(frontMask, faceMask, width, height, units.centerX * scale,
            (units.centerY * scale).toInt(), (eyeGap * scale).roundToInt())
        val faceOutline = paths(faceMask, width, height, minArea, tolerance, scale, units, 1)
            .firstOrNull() ?: return null
        val curly = hasCurls(hairFront, colours, width, eyeGap * scale)
        if (!curly) frontMask = open(frontMask, width, height, (eyeGap * scale * 0.045f).roundToInt().coerceIn(1, 4))
        val leveledOutline = outline.map { (x, y) -> units.project(x, y) }
        val chinBottom = leveledOutline.maxOf { it.second }
        val chinCentre = leveledOutline.filter { it.second >= chinBottom - 0.12f }
            .map { it.first }.average().toFloat()
        val lowerHeight = chinBottom - noseWingLine
        val lowerArea = inside.indices.count { inside[it] && faceV[it] >= noseWingLine }
        val cheeks = Array(2) { mutableListOf<Int>() }
        val cheekMask = BooleanArray(colours.size)
        for (i in face.indices) {
            if (!face[i] || abs(faceU[i]) !in 0.28f..0.76f ||
                faceV[i] !in 0.20f..minOf(noseWingLine - 0.045f, 0.55f)) continue
            val side = if (faceU[i] < 0f) 0 else 1
            cheeks[side] += colours[i]
            cheekMask[i] = true
        }
        val reference = cheeks.map { samples ->
            samples.sort()
            if (samples.size >= 8) samples[samples.size * 2 / 3] else 0
        }
        val chinGuard = chinBottom - maxOf(0.025f, lowerHeight * 0.025f)
        for (i in beard.indices) {
            lower[i] = lower[i] && faceV[i] < chinGuard
            val side = if (faceU[i] < 0f) 0 else 1
            if (!lower[i] || reference[side] <= 0) continue
            beard[i] = colours[i] < reference[side] * 0.60f
            stubble[i] = colours[i] < reference[side] * 0.80f
        }
        var leftHair = 0
        var rightHair = 0
        var aboveJaw = false
        for (i in stubble.indices) {
            if (!stubble[i]) continue
            if (faceU[i] < chinCentre) leftHair++ else rightHair++
            if (faceV[i] <= chinBottom - lowerHeight * 0.24f) aboveJaw = true
        }
        val totalHair = leftHair + rightHair
        val bilateral = minOf(leftHair, rightHair) >= maxOf(lowerArea * 0.012f, totalHair * 0.10f)
        val radius = (eyeGap * scale * 0.025f).roundToInt().coerceIn(1, 4)
        val smoothSkin = texture(cheekMask, colours, width, radius)
        val fullBeard = lowerArea > 0 && totalHair >= lowerArea * 0.08f && bilateral && aboveJaw &&
            texture(stubble, colours, width, radius) >= maxOf(0.035f, smoothSkin * 1.13f + 0.002f)
        // A small goatee can cover less than 8% of the face. Require stronger texture and keep
        // the fallback confined to the centre below the lip, above the under-chin shadow.
        val compact = BooleanArray(stubble.size) { i ->
            stubble[i] && abs(faceU[i] - chinCentre) <= 0.43f && (i / width + 0.5f) / scale > mouth.bottom &&
                faceV[i] < chinBottom - maxOf(0.05f, lowerHeight * 0.08f)
        }
        val compactLeft = compact.indices.count { compact[it] && faceU[it] < chinCentre }
        val compactRight = compact.count { it } - compactLeft
        val compactBeard = !fullBeard && compactLeft + compactRight >= maxOf(20f, lowerArea * 0.028f) &&
            minOf(compactLeft, compactRight) >= maxOf(6f, lowerArea * 0.006f) &&
            texture(compact, colours, width, radius) >= maxOf(0.046f, smoothSkin * 1.40f + 0.006f)
        if (compactBeard) for (i in lower.indices) {
            lower[i] = compact[i]
            stubble[i] = compact[i]
            beard[i] = beard[i] && compact[i]
        }
        val enoughBeard = fullBeard || compactBeard

        if (enoughBeard) for (mask in listOf(beard, stubble)) {
            val smoothed = majority(close(mask, width, height), width, height)
            for (i in mask.indices) mask[i] = smoothed[i] && lower[i]
        }
        val beardPaths = if (enoughBeard) paths(beard, width, height, minArea * 0.5f, tolerance * 0.70f, scale, units, 3,
            passes = 3, keepHoles = true) else emptyList()
        val stubblePaths = if (enoughBeard) paths(stubble, width, height, minArea * 0.5f, tolerance, scale, units, 2,
            passes = 3, maxPoints = 24, keepHoles = true) else emptyList()
        val hairTolerance = if (curly) tolerance * 0.55f else tolerance
        return LookShapes(
            version = 3,
            hair = paths(frontMask, width, height, minArea, hairTolerance, scale, units, 3, passes = if (curly) 2 else 3),
            hairBack = paths(majority(hairBack, width, height), width, height, minArea, tolerance, scale, units, 3, passes = 3),
            beard = beardPaths,
            stubble = stubblePaths,
            faceOutline = faceOutline,
            beardTraced = true,
            curlyHair = curly,
        )
    }

    /** Local second differences remove gradual lighting changes. Sample only inside each region. */
    /** v10.63: morphological opening (erode then dilate) removes thin hair spikes, keeps the hair mass. */
    private fun open(mask: BooleanArray, width: Int, height: Int, r: Int): BooleanArray {
        fun pass(src: BooleanArray, erode: Boolean): BooleanArray {
            val h = BooleanArray(src.size)
            for (y in 0 until height) for (x in 0 until width) {
                var v = erode
                for (k in -r..r) {
                    val xx = x + k
                    val s = xx in 0 until width && src[y * width + xx]
                    if (erode && !s) { v = false; break }
                    if (!erode && s) { v = true; break }
                }
                h[y * width + x] = v
            }
            val out = BooleanArray(src.size)
            for (y in 0 until height) for (x in 0 until width) {
                var v = erode
                for (k in -r..r) {
                    val yy = y + k
                    val s = yy in 0 until height && h[yy * width + x]
                    if (erode && !s) { v = false; break }
                    if (!erode && s) { v = true; break }
                }
                out[y * width + x] = v
            }
            return out
        }
        val opened = pass(pass(mask, true), false)
        // never lose the whole mask (very short hair): keep the original then
        return if (opened.count { it } < mask.count { it } * 0.5f) mask else opened
    }

    private fun texture(mask: BooleanArray, luminance: IntArray, width: Int, radius: Int): Float {
        val dy = radius * width
        var sum = 0f
        var count = 0
        for (i in dy until mask.size - dy) {
            if (!mask[i] || i % width !in radius until width - radius ||
                !mask[i - radius] || !mask[i + radius] || !mask[i - dy] || !mask[i + dy]) continue
            val centre = luminance[i]
            val detail = abs(luminance[i - radius] + luminance[i + radius] - 2 * centre) +
                abs(luminance[i - dy] + luminance[i + dy] - 2 * centre)
            sum += (detail / (4f * (centre + 35f))).coerceAtMost(0.4f)
            count++
        }
        return if (count >= 12) sum / count else 0f
    }

    private fun hasCurls(hair: BooleanArray, luminance: IntArray, width: Int, eyeGap: Float): Boolean {
        val top = IntArray(width) { Int.MAX_VALUE }
        val bottom = IntArray(width) { Int.MIN_VALUE }
        for (i in hair.indices) {
            if (!hair[i]) continue
            val x = i % width
            val y = i / width
            top[x] = minOf(top[x], y)
            bottom[x] = maxOf(bottom[x], y)
        }
        val step = (eyeGap * 0.065f).roundToInt().coerceAtLeast(2)
        var bumps = 0
        var valid = 0
        for ((edge, empty) in listOf(top to Int.MAX_VALUE, bottom to Int.MIN_VALUE)) {
            for (x in step until width - step step step) {
                val l = edge[x - step]
                val m = edge[x]
                val r = edge[x + step]
                if (l == empty || m == empty || r == empty) continue
                valid++
                val deviation = abs(m - (l + r) / 2f)
                if (deviation in maxOf(1.5f, eyeGap * 0.027f)..(eyeGap * 0.24f)) bumps++
            }
        }
        val radius = (eyeGap * 0.035f).roundToInt().coerceIn(1, 4)
        val detail = texture(hair, luminance, width, radius)
        if (valid >= 12 && bumps >= 5 && bumps >= valid * 0.28f && detail >= 0.036f) return true
        // Tight curls can have a smooth outer silhouette but many small highlights and shadows inside.
        var bright = 0
        var dark = 0
        var samples = 0
        val dy = radius * width
        for (i in dy until hair.size - dy) {
            if (!hair[i] || i % width !in radius until width - radius ||
                !hair[i - radius] || !hair[i + radius] || !hair[i - dy] || !hair[i + dy]) continue
            val centre = luminance[i]
            val threshold = maxOf(5f, centre * 0.075f)
            val horizontal = centre - (luminance[i - radius] + luminance[i + radius]) * 0.5f
            val vertical = centre - (luminance[i - dy] + luminance[i + dy]) * 0.5f
            if (minOf(horizontal, vertical) >= threshold) bright++
            if (maxOf(horizontal, vertical) <= -threshold) dark++
            samples++
        }
        return samples >= 60 && detail >= 0.055f && minOf(bright, dark) >= samples * 0.085f
    }

    /** Extend skin under the measured bangs when the landmark forehead starts too low. */
    private fun extendForeheadToHair(
        hair: BooleanArray, face: BooleanArray, width: Int, height: Int, centreX: Float, eyeY: Int, eyeGap: Int,
    ) {
        val first = (centreX - eyeGap).toInt().coerceIn(0, width - 1)
        val last = (centreX + eyeGap).toInt().coerceIn(0, width - 1)
        for (x in first..last) {
            var lastHair = -1
            for (y in 0..eyeY.coerceIn(0, height - 1)) {
                val i = y * width + x
                if (hair[i]) lastHair = y
                if (!face[i]) continue
                if (lastHair >= 0 && y - lastHair <= eyeGap) {
                    for (bridgeY in maxOf(0, lastHair - 3)..y) face[bridgeY * width + x] = true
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
