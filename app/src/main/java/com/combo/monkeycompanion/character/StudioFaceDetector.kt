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
            lipHeight = (lowerLip.bottom - upperLip.top).coerceAtLeast(1f)
        )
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
) {
    /** Convert measured proportions to the existing animated character's editable mesh. */
    fun fit(mesh: FaceLandmarkMesh): FaceLandmarkMesh = mesh.copy(
        eyeSpacingRatio = (eyeDistance / faceWidth).coerceIn(0.30f, 0.50f),
        eyeAspectRatio = eyeAspect.coerceIn(0.27f, 0.58f),
        noseWidthRatio = (noseWidth / eyeDistance / 0.55f).coerceIn(0.72f, 1.45f),
        noseLengthRatio = (noseLength / eyeDistance / 0.65f).coerceIn(0.72f, 1.42f),
        noseXOffset = (noseOffset * 1.5f).coerceIn(-0.14f, 0.14f),
        mouthWidthRatio = (mouthWidth / eyeDistance / 0.86f).coerceIn(0.70f, 1.50f),
        mouthXOffset = (mouthOffset * 1.5f).coerceIn(-0.14f, 0.14f),
        jawWidthRatio = (jawWidth / faceWidth / 0.75f).coerceIn(0.76f, 1.25f),
        chinLengthRatio = (chinLength / eyeDistance / 0.46f).coerceIn(0.76f, 1.30f),
        lipFullnessRatio = (lipHeight / mouthWidth / 0.23f).coerceIn(0.70f, 1.50f),
        headAspectWidthToHeight = (faceWidth / faceHeight).coerceIn(0.62f, 1.02f)
    )
}
