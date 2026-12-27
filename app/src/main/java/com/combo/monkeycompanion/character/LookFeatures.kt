package com.combo.monkeycompanion.character

import android.graphics.PointF
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceContour

/** Convert ML Kit's front-facing contours to the same eye-aligned coordinates as the masks. */
internal fun traceFaceFeatures(face: Face, units: FaceUnits, base: LookShapes?): LookShapes {
    fun points(type: Int) = face.getContour(type)?.points.orEmpty().map { units.project(it.x, it.y) }
    fun strip(top: Int, bottom: Int): ShapePath? {
        val a = points(top).sortedBy { it.first }
        val b = points(bottom).sortedByDescending { it.first }
        return if (a.size >= 3 && b.size >= 3) smoothFeature(a + b) else null
    }
    val eyes = listOf(points(FaceContour.LEFT_EYE), points(FaceContour.RIGHT_EYE)).filter { it.isNotEmpty() }
    val brows = listOfNotNull(
        strip(FaceContour.LEFT_EYEBROW_TOP, FaceContour.LEFT_EYEBROW_BOTTOM),
        strip(FaceContour.RIGHT_EYEBROW_TOP, FaceContour.RIGHT_EYEBROW_BOTTOM),
    )
    return (base ?: LookShapes(version = 2)).copy(
        eyeL = eyes.firstOrNull { eye -> eye.sumOf { it.first.toDouble() } < 0 }?.let { smoothFeature(it) },
        eyeR = eyes.firstOrNull { eye -> eye.sumOf { it.first.toDouble() } >= 0 }?.let { smoothFeature(it) },
        browL = brows.firstOrNull { it.points[0] < 0f },
        browR = brows.firstOrNull { it.points[0] >= 0f },
        nose = smoothFeature(points(FaceContour.NOSE_BOTTOM).sortedBy { it.first }, closed = false),
        upperLip = strip(FaceContour.UPPER_LIP_TOP, FaceContour.UPPER_LIP_BOTTOM),
        lowerLip = strip(FaceContour.LOWER_LIP_TOP, FaceContour.LOWER_LIP_BOTTOM),
    )
}

internal fun noseWingLevel(points: List<PointF>, units: FaceUnits): Float {
    val outline = points.map { units.project(it.x, it.y) }
    // The outermost points mark the wings. Use the lower wing to keep both cheeks clear.
    return maxOf(outline.minBy { it.first }.second, outline.maxBy { it.first }.second)
}

/** Catmull–Rom interpolation with local bounds to retain fine lid and lip contours. */
internal fun smoothFeature(points: List<Pair<Float, Float>>, closed: Boolean = true): ShapePath? {
    if (points.size !in 3..48) return null
    val segments = if (closed) points.size else points.lastIndex
    val steps = minOf(3, (48 - if (closed) 0 else 1) / segments)
    fun point(i: Int) = points[if (closed) (i + points.size) % points.size else i.coerceIn(points.indices)]
    fun interpolate(a: Float, b: Float, c: Float, d: Float, t: Float): Float =
        (b + 0.5f * t * (c - a + t * (2f * a - 5f * b + 4f * c - d + t * (3f * b - a - 3f * c + d))))
            .coerceIn(minOf(b, c), maxOf(b, c))

    val coordinates = ArrayList<Float>((segments * steps + 1) * 2)
    for (i in 0 until segments) {
        val (ax, ay) = point(i - 1)
        val (bx, by) = point(i)
        val (cx, cy) = point(i + 1)
        val (dx, dy) = point(i + 2)
        repeat(steps) { k ->
            val t = k.toFloat() / steps
            coordinates.add(interpolate(ax, bx, cx, dx, t))
            coordinates.add(interpolate(ay, by, cy, dy, t))
        }
    }
    if (!closed) {
        coordinates.add(points.last().first)
        coordinates.add(points.last().second)
    }
    return if (coordinates.all { it in -8f..8f }) ShapePath(coordinates) else null
}
