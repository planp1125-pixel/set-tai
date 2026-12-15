package com.combo.monkeycompanion.character

import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.Rect
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.hypot

/** The bundled model runs on the selected bitmap on this phone. */
internal object StudioFaceDetector {
    fun faces(bitmap: Bitmap): List<Rect> =
        detect(bitmap, contours = false).mapNotNull { face ->
            Rect(face.boundingBox).takeIf { it.intersect(0, 0, bitmap.width, bitmap.height) }
        }.sortedWith(compareBy<Rect> { it.centerX() }.thenBy { it.centerY() })

    fun measure(bitmap: Bitmap, selected: Rect?): StudioFaceGeometry? {
        val face = detect(bitmap, contours = true).firstOrNull() ?: return null
        if (abs(face.headEulerAngleY) > 30 || abs(face.headEulerAngleZ) > 22) return null
        if (selected != null && !selected.contains(face.boundingBox.centerX(), face.boundingBox.centerY())) return null

        val left = face.contour(FaceContour.LEFT_EYE) ?: return null
        val right = face.contour(FaceContour.RIGHT_EYE) ?: return null
        val outline = face.getContour(FaceContour.FACE)?.points.orEmpty()
        val noseBase = face.contour(FaceContour.NOSE_BOTTOM) ?: return null
        val bridge = face.contour(FaceContour.NOSE_BRIDGE) ?: return null
        val upperLip = face.contour(FaceContour.UPPER_LIP_TOP) ?: return null
        val lowerLip = face.contour(FaceContour.LOWER_LIP_BOTTOM) ?: return null
        val height = face.boundingBox.height().toFloat()
        val width = face.boundingBox.width().toFloat()
        val eyeLine = (left.y + right.y) / 2f
        val eyeDistance = hypot(left.x - right.x, left.y - right.y)
        if (height < 48f || width < 48f || eyeDistance < 16f || outline.size < 3) return null

        val chinY = outline.maxOf { it.y }
        val jawY = eyeLine + 0.72f * (chinY - eyeLine)
        val jawEdges = outline.indices.mapNotNull { i ->
            val a = outline[i]
            val b = outline[(i + 1) % outline.size]
            if ((a.y <= jawY) == (b.y <= jawY)) null
            else a.x + (b.x - a.x) * (jawY - a.y) / (b.y - a.y)
        }
        if (jawEdges.size < 2) return null
        val centerX = (left.x + right.x) / 2f
        return StudioFaceGeometry(
            eyeCenter = PointF(centerX, eyeLine),
            eyeDistance = eyeDistance,
            faceWidth = width,
            faceHeight = height,
            eyeAspect = (left.height / left.width + right.height / right.width) / 2f,
            noseWidth = noseBase.width,
            noseLength = (noseBase.y - bridge.top).coerceAtLeast(1f),
            noseOffset = (noseBase.x - centerX) / width,
            mouthWidth = maxOf(upperLip.width, lowerLip.width),
            mouthOffset = ((upperLip.x + lowerLip.x) / 2f - centerX) / width,
            jawWidth = jawEdges.max() - jawEdges.min(),
            chinLength = (chinY - lowerLip.bottom).coerceAtLeast(1f),
            lipHeight = (lowerLip.bottom - upperLip.top).coerceAtLeast(1f),
            hair = runCatching { traceHair(bitmap, face, outline, centerX, eyeLine, eyeDistance) }.getOrNull()
        )
    }

    /**
     * v10.59: measure the real hair outline. Rays go out from the face edge every 15° over the head; a pixel
     * counts as hair when its colour is nearer the sampled hair colour than the skin or the background.
     */
    private fun traceHair(bmp: Bitmap, face: Face, outline: List<PointF>, cx: Float, eyeY: Float, eyeDist: Float): HairTrace? {
        val w = bmp.width; val h = bmp.height
        fun px(x: Float, y: Float): Int? {
            val ix = x.toInt(); val iy = y.toInt()
            return if (ix in 0 until w && iy in 0 until h) bmp.getPixel(ix, iy) else null
        }
        fun avg(x: Float, y: Float, r: Int): Int? {
            var rs = 0; var gs = 0; var bs = 0; var n = 0
            for (dy in -r..r) for (dx in -r..r) px(x + dx, y + dy)?.let { rs += android.graphics.Color.red(it); gs += android.graphics.Color.green(it); bs += android.graphics.Color.blue(it); n++ }
            return if (n == 0) null else android.graphics.Color.rgb(rs / n, gs / n, bs / n)
        }
        fun dist(a: Int, b: Int): Int = abs(android.graphics.Color.red(a) - android.graphics.Color.red(b)) +
            abs(android.graphics.Color.green(a) - android.graphics.Color.green(b)) + abs(android.graphics.Color.blue(a) - android.graphics.Color.blue(b))
        fun lum(c: Int) = (android.graphics.Color.red(c) * 3 + android.graphics.Color.green(c) * 4 + android.graphics.Color.blue(c)) / 8

        val skin = avg(cx - eyeDist * 0.45f, eyeY + eyeDist * 0.45f, 3) ?: return null
        val corners = listOfNotNull(avg(4f, 4f, 3), avg(w - 5f, 4f, 3))
        val bg = corners.firstOrNull() ?: return null
        val top = outline.minOf { it.y }
        // hair colour: the darker half of pixels just above the forehead that are neither skin nor background
        val samples = ArrayList<Int>()
        var y = top - eyeDist * 0.05f
        while (y > top - eyeDist * 0.45f && y > 0) {
            var x = cx - eyeDist * 0.4f
            while (x < cx + eyeDist * 0.4f) {
                px(x, y)?.let { if (dist(it, skin) > 60 && corners.all { b -> dist(it, b) > 60 }) samples += it }
                x += 2f
            }
            y -= 2f
        }
        if (samples.size < 20) return HairTrace(List(HairTrace.POINTS) { 0f }, 0f, 0f, 0f)
        samples.sortBy { lum(it) }
        val dark = samples.take(samples.size / 2 + 1)
        val hair = android.graphics.Color.rgb(dark.sumOf { android.graphics.Color.red(it) } / dark.size,
            dark.sumOf { android.graphics.Color.green(it) } / dark.size, dark.sumOf { android.graphics.Color.blue(it) } / dark.size)
        // v10.60.1: a background close to the hair colour (dark wall, dark photo edge) can't be told apart from hair:
        // don't guess, let the drawn style be used instead
        if (corners.any { dist(it, hair) < 75 }) return null
        fun isHair(x: Float, y: Float): Boolean {
            val c = px(x, y) ?: return false
            val d = dist(c, hair)
            return d < 110 && d < dist(c, skin) && corners.all { d < dist(c, it) }
        }

        // face edge radius along a ray from the eye centre
        fun faceRadius(angle: Double): Float {
            val dx = kotlin.math.cos(angle).toFloat(); val dy = -kotlin.math.sin(angle).toFloat()
            return outline.maxOf { p -> val vx = p.x - cx; val vy = p.y - eyeY
                val along = vx * dx + vy * dy
                if (along <= 0f) 0f else if (abs(vx * dy - vy * dx) < eyeDist * 0.25f) along else 0f }
                .takeIf { it > 0f } ?: (eyeDist * 1.1f)
        }
        val crown = (0 until HairTrace.POINTS).map { i ->
            val a = Math.toRadians(180.0 - i * 15.0)
            val dx = kotlin.math.cos(a).toFloat(); val dy = -kotlin.math.sin(a).toFloat()
            val r0 = faceRadius(a)
            val step = maxOf(1f, r0 / 60f)
            var r = r0 * 0.92f; var last = r0; var gap = 0f
            while (r < r0 * 2.2f && gap < r0 * 0.07f) {
                if (isHair(cx + dx * r, eyeY + dy * r)) { last = r; gap = 0f } else gap += step
                r += step
            }
            ((last - r0) / r0).coerceIn(0f, 0.45f)
        }
        // fringe: how far down the forehead the hair comes, at the left and right of centre
        val browY = listOfNotNull(face.getContour(FaceContour.LEFT_EYEBROW_TOP), face.getContour(FaceContour.RIGHT_EYEBROW_TOP))
            .flatMap { it.points }.map { it.y }.average().toFloat().takeIf { !it.isNaN() } ?: (eyeY - eyeDist * 0.35f)
        val forehead = (browY - top).coerceAtLeast(eyeDist * 0.3f)
        fun fringe(x: Float): Float {
            var yy = browY - eyeDist * 0.08f
            while (yy > top - eyeDist * 0.2f) { if (isHair(x, yy)) break; yy -= 1f }
            return (1f - (browY - yy) / forehead).coerceIn(0f, 1f)
        }
        // sides: how far hair runs down beside the face, measured from the eye line (1 = chin)
        val chin = outline.maxOf { it.y }
        fun sideLength(sign: Float): Float {
            val edge = outline.filter { abs(it.y - eyeY) < eyeDist * 0.3f }.let { pts ->
                if (pts.isEmpty()) cx + sign * eyeDist else if (sign < 0) pts.minOf { it.x } else pts.maxOf { it.x } }
            val x = edge + sign * eyeDist * 0.12f
            var yy = eyeY; var last = eyeY; var gap = 0f
            while (yy < h - 1 && gap < eyeDist * 0.25f) { if (isHair(x, yy)) { last = yy; gap = 0f } else gap += 1f; yy += 1f }
            return ((last - eyeY) / (chin - eyeY).coerceAtLeast(1f)).coerceIn(0f, 1.8f)
        }
        return HairTrace(crown, fringe(cx - eyeDist * 0.35f), fringe(cx + eyeDist * 0.35f),
            maxOf(sideLength(-1f), sideLength(1f)))
    }

    private fun detect(bitmap: Bitmap, contours: Boolean): List<Face> {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setContourMode(if (contours) FaceDetectorOptions.CONTOUR_MODE_ALL else FaceDetectorOptions.CONTOUR_MODE_NONE)
            .setMinFaceSize(0.08f)
            .build()
        val detector = FaceDetection.getClient(options)
        return try {
            Tasks.await(detector.process(InputImage.fromBitmap(bitmap, 0)), 12, TimeUnit.SECONDS)
        } finally {
            detector.close()
        }
    }

    private fun Face.contour(type: Int): Contour? =
        getContour(type)?.points?.takeIf { it.size >= 2 }?.let { points ->
            Contour(points.minOf { it.x }, points.minOf { it.y }, points.maxOf { it.x }, points.maxOf { it.y })
        }

    private data class Contour(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val width: Float get() = (right - left).coerceAtLeast(1f)
        val height: Float get() = (bottom - top).coerceAtLeast(1f)
        val x: Float get() = (left + right) / 2f
        val y: Float get() = (top + bottom) / 2f
    }
}

internal data class StudioFaceGeometry(
    val eyeCenter: PointF, val eyeDistance: Float, val faceWidth: Float, val faceHeight: Float, val eyeAspect: Float,
    val noseWidth: Float, val noseLength: Float, val noseOffset: Float, val mouthWidth: Float, val mouthOffset: Float,
    val jawWidth: Float, val chinLength: Float, val lipHeight: Float,
    val hair: HairTrace? = null,
) {
    /** v10.59 cartoon rule: what makes you different from the average face is drawn a bit stronger, not averaged away. */
    private fun boost(ratio: Float, average: Float = 1f) = average + (ratio - average) * EXAGGERATE

    /** Convert measured proportions to the existing animated character's editable mesh. */
    fun fit(mesh: FaceLandmarkMesh): FaceLandmarkMesh = mesh.copy(
        eyeSpacingRatio = (eyeDistance / faceWidth).coerceIn(0.30f, 0.50f),
        eyeAspectRatio = boost(eyeAspect, 0.36f).coerceIn(0.25f, 0.60f),
        noseWidthRatio = boost(noseWidth / eyeDistance / 0.55f).coerceIn(0.65f, 1.55f),
        noseLengthRatio = boost(noseLength / eyeDistance / 0.65f).coerceIn(0.65f, 1.50f),
        noseXOffset = (noseOffset * 1.5f).coerceIn(-0.14f, 0.14f),
        mouthWidthRatio = boost(mouthWidth / eyeDistance / 0.86f).coerceIn(0.65f, 1.55f),
        mouthXOffset = (mouthOffset * 1.5f).coerceIn(-0.14f, 0.14f),
        jawWidthRatio = boost(jawWidth / faceWidth / 0.75f).coerceIn(0.72f, 1.30f),
        chinLengthRatio = boost(chinLength / eyeDistance / 0.46f).coerceIn(0.70f, 1.38f),
        lipFullnessRatio = boost(lipHeight / mouthWidth / 0.23f).coerceIn(0.65f, 1.55f),
        headAspectWidthToHeight = (faceWidth / faceHeight).coerceIn(0.62f, 1.02f)
    )

    companion object {
        const val EXAGGERATE = 1.6f
    }
}
