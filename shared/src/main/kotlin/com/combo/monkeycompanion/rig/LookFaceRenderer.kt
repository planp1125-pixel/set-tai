package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.combo.monkeycompanion.character.CustomCompanionSpec
import com.combo.monkeycompanion.character.PhotoFaceShape
import com.combo.monkeycompanion.character.ShapePath
import kotlin.math.abs

private object LookStyle {
    const val EYE_SCALE = 1.30f
    const val BROW_THICKNESS = 1.15f
    const val LIP_FULLNESS = 1.15f
    const val CHIN_OPEN = 3.5f
    const val STUBBLE_ALPHA = 77
}

internal class LookFaceRenderer(private val currentSpec: () -> CustomCompanionSpec) {
    private val spec get() = currentSpec()
    private val mesh get() = spec.faceMesh
    private val gap get() = 2f * mesh.eyeHalfSpacing()
    private val eyeLine get() = PhotoFaceShape.EYE_Y + mesh.eyeYOffset * 42f
    private val path = Path()
    private val bounds = RectF()
    private val eyeVertices = FloatArray(96)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun outline(target: Path, points: List<Float>) {
        target.reset()
        append(target, points, gap, eyeLine) { u, v ->
            (u + mesh.templeShift(u, v)) to v
        }
    }

    private inline fun append(
        target: Path, points: List<Float>, scale: Float, baseline: Float, closed: Boolean = true,
        transform: (Float, Float) -> Pair<Float, Float>,
    ) {
        for (i in points.indices step 2) {
            val (u, v) = transform(points[i], points[i + 1])
            val cheek = 1f + 0.06f * (1f - abs(v - 0.5f) / 0.8f).coerceIn(0f, 1f)
            val x = u * scale * cheek
            val y = baseline + (v - (v - 0.9f).coerceAtLeast(0f) * 0.08f) * scale
            if (i == 0) target.moveTo(x, y) else target.lineTo(x, y)
        }
        if (closed) target.close()
    }

    fun hair(c: Canvas, paths: List<ShapePath>, highlight: Boolean) {
        val colour = spec.hairColor
        for ((index, shape) in paths.withIndex()) {
            path.reset()
            val scale = gap
            val baseline = eyeLine
            append(path, shape.points, scale, baseline) { x, y -> x to y }
            fill(c, colour)
            stroke(c, ChibiHumanRenderer.darken(colour, 0.82f), 1.4f)
            if (highlight && index == 0) {
                measure(shape)
                val x = bounds.centerX() * scale
                val y = baseline + bounds.top * scale
                val w = bounds.width() * scale
                val h = bounds.height() * scale
                c.save()
                c.clipPath(path)
                paint.style = Paint.Style.STROKE
                paint.color = ChibiHumanRenderer.lighten(colour, 90)
                paint.alpha = 46
                paint.strokeWidth = 1.35f
                c.drawArc(RectF(x - 0.42f * w, y + 0.11f * h, x + 0.38f * w, y + 0.66f * h), 204f, 107f, false, paint)
                paint.alpha = 27
                c.drawArc(RectF(x - 0.32f * w, y + 0.24f * h, x + 0.38f * w, y + 0.64f * h), 215f, 76f, false, paint)
                c.restore()
            }
        }
    }

    fun beard(c: Canvas, p: Pose, head: Path) {
        val look = spec.lookShapes?.takeIf { it.beardTraced } ?: return
        val scale = gap
        val baseline = eyeLine
        val colour = spec.hairColor
        val chinDrop = p.mouthOpen.coerceIn(0f, 1f) * LookStyle.CHIN_OPEN / scale
        c.save()
        c.clipPath(head)
        for ((paths, alpha) in listOf(look.stubble to LookStyle.STUBBLE_ALPHA, look.beard to 255)) {
            path.reset()
            for (shape in paths) append(path, shape.points, scale, baseline) { x, y ->
                x to (y + chinDrop * ((y - 0.95f) / 0.5f).coerceIn(0f, 1f))
            }
            stroke(c, colour, 1.6f, if (alpha == 255) 56 else 25)
            fill(c, colour, alpha)
        }
        c.restore()
    }

    fun eye(c: Canvas, p: Pose, shape: ShapePath, left: Boolean) {
        measure(shape)
        val scale = gap
        val baseline = eyeLine
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        val open = if (left && p.wink > 0.5f) 0.08f else p.eyeOpen.coerceIn(0.08f, 1.25f)
        val width = bounds.width() * scale * LookStyle.EYE_SCALE
        val height = maxOf(bounds.height(), bounds.width() * 0.23f) * scale * LookStyle.EYE_SCALE
        val verticalScale = height / (bounds.height() * scale).coerceAtLeast(0.01f)
        val gazeX = p.lookX.coerceIn(-width * 0.14f, width * 0.14f)
        val gazeY = p.lookY.coerceIn(-height * 0.12f, height * 0.12f)
        val points = shape.points
        val count = points.size / 2
        var leftCorner = 0
        var rightCorner = 0
        for (i in 1 until count) {
            if (points[i * 2] < points[leftCorner * 2]) leftCorner = i
            if (points[i * 2] > points[rightCorner * 2]) rightCorner = i
        }
        if (leftCorner == rightCorner) return
        val lidTilt = (points[rightCorner * 2 + 1] - points[leftCorner * 2 + 1]) /
            bounds.width().coerceAtLeast(0.01f)
        val softenTilt = lidTilt - lidTilt.coerceIn(-0.13f, 0.13f)
        for (i in 0 until count) {
            val relativeX = points[i * 2] - cx
            eyeVertices[i * 2] = (cx + relativeX * LookStyle.EYE_SCALE) * scale
            eyeVertices[i * 2 + 1] = baseline +
                (cy + (points[i * 2 + 1] - cy - relativeX * softenTilt) * verticalScale * open) * scale
        }

        path.reset()
        val last = (count - 1) * 2
        path.moveTo((eyeVertices[last] + eyeVertices[0]) * 0.5f, (eyeVertices[last + 1] + eyeVertices[1]) * 0.5f)
        for (i in 0 until count) {
            val at = i * 2
            val next = ((i + 1) % count) * 2
            path.quadTo(eyeVertices[at], eyeVertices[at + 1],
                (eyeVertices[at] + eyeVertices[next]) * 0.5f, (eyeVertices[at + 1] + eyeVertices[next + 1]) * 0.5f)
        }
        path.close()
        if (open > 0.22f) {
            fill(c, Color.rgb(248, 235, 221))
            c.save()
            c.clipPath(path)
            val x = cx * scale + gazeX
            val y = cy * scale + baseline + gazeY
            val iris = height * 0.375f
            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(68, 39, 26)
            c.drawCircle(x, y, iris, paint)
            paint.color = Color.rgb(31, 21, 17)
            c.drawCircle(x, y, iris * 0.67f, paint)
            paint.color = Color.WHITE
            c.drawCircle(x - iris * 0.30f, y - iris * 0.34f, iris * 0.23f, paint)
            c.drawCircle(x + iris * 0.38f, y + iris * 0.21f, iris * 0.14f, paint)
            c.restore()
        }

        // Trace only the upper edge. The lower lid blends into the skin.
        fun lidY(direction: Int): Float {
            var i = (leftCorner + direction + count) % count
            var sum = 0f
            var n = 0
            while (i != rightCorner) {
                sum += eyeVertices[i * 2 + 1]
                n++
                i = (i + direction + count) % count
            }
            return if (n > 0) sum / n else (eyeVertices[leftCorner * 2 + 1] + eyeVertices[rightCorner * 2 + 1]) * 0.5f
        }
        val direction = if (lidY(1) <= lidY(-1)) 1 else -1
        path.reset()
        path.moveTo(eyeVertices[leftCorner * 2], eyeVertices[leftCorner * 2 + 1])
        var i = (leftCorner + direction + count) % count
        while (i != rightCorner) {
            val next = (i + direction + count) % count
            path.quadTo(eyeVertices[i * 2], eyeVertices[i * 2 + 1],
                (eyeVertices[i * 2] + eyeVertices[next * 2]) * 0.5f,
                (eyeVertices[i * 2 + 1] + eyeVertices[next * 2 + 1]) * 0.5f)
            i = next
        }
        path.lineTo(eyeVertices[rightCorner * 2], eyeVertices[rightCorner * 2 + 1])
        stroke(c, ChibiHumanRenderer.darken(spec.skinColor, 0.40f), if (open > 0.22f) 1.15f else 1.35f)
    }

    fun brow(c: Canvas, p: Pose, shape: ShapePath, side: Int) {
        measure(shape)
        val scale = gap
        val baseline = eyeLine
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        path.reset()
        val points = shape.points
        val left = (points.indices step 2).minBy { points[it] }
        val right = (points.indices step 2).maxBy { points[it] }
        val inwardDrop = (points[right + 1] - points[left + 1]) * -side
        val lift = (inwardDrop - 0.025f).coerceAtLeast(0f)
        append(path, points, scale, baseline) { x, y ->
            val across = ((x - cx) / (bounds.width() * 0.5f).coerceAtLeast(0.01f)).coerceIn(-1f, 1f)
            x to (cy + (y - cy) * LookStyle.BROW_THICKNESS + side * across * lift * 0.5f)
        }
        c.save()
        c.translate(p.lookX * 0.6f, p.browY + mesh.browYOffset * 42f)
        c.rotate(-side * p.browAngle.coerceIn(-8f, 8f), cx * scale, cy * scale + baseline)
        fill(c, spec.hairColor)
        c.restore()
    }

    fun nose(c: Canvas, p: Pose, shape: ShapePath) {
        path.reset()
        append(path, shape.points, gap, eyeLine, closed = false) { x, y -> x to y }
        c.save()
        c.translate(p.lookX * 0.55f, mesh.noseYOffset * 42f)
        stroke(c, ChibiHumanRenderer.darken(spec.skinColor, 0.66f), 1.65f)
        c.restore()
    }

    fun lips(c: Canvas, p: Pose, upper: ShapePath, lower: ShapePath): Float {
        measure(upper)
        val upperMiddle = bounds.centerY()
        val minX = bounds.left
        val maxX = bounds.right
        val upperBottom = bounds.bottom
        measure(lower)
        val lowerMiddle = bounds.centerY()
        val scale = gap
        val baseline = eyeLine
        val width = (maxX - minX).coerceAtLeast(0.01f)
        val cx = (minX + maxX) / 2f
        val mouthY = (upperBottom + bounds.top) / 2f
        val resting = (mesh.photoShape?.smile ?: 0.32f).coerceIn(0.25f, 0.88f)
        val smile = (p.mouthSmile * 0.75f + resting).coerceIn(-0.7f, 1.6f) * 2.6f / scale
        val opening = p.mouthOpen.coerceIn(0f, 1f) * LookStyle.CHIN_OPEN / scale
        val dx = p.lookX * 0.5f
        val dy = mesh.mouthYOffset * 42f
        c.save()
        c.translate(dx, dy)
        if (opening > 0.001f) {
            val cornerY = baseline + (mouthY - smile) * scale
            val centerY = baseline + mouthY * scale
            path.reset()
            path.moveTo(minX * scale, cornerY)
            path.quadTo(cx * scale, centerY - 0.8f, maxX * scale, cornerY)
            path.quadTo(cx * scale, centerY + opening * scale * 1.85f, minX * scale, cornerY)
            path.close()
            fill(c, Color.rgb(61, 26, 29))
        }
        for (isUpper in listOf(true, false)) {
            val middle = if (isUpper) upperMiddle else lowerMiddle
            val shape = if (isUpper) upper else lower
            path.reset()
            append(path, shape.points, scale, baseline) { x, y ->
                val corner = (2f * abs(x - cx) / width).coerceAtMost(1f)
                val fullness = 1f + (LookStyle.LIP_FULLNESS - 1f) * (1f - corner)
                x to (middle + (y - middle) * fullness - corner * corner * smile +
                    if (isUpper) 0f else opening * (1f - corner * corner))
            }
            val colour = ChibiHumanRenderer.darken(spec.skinColor, if (isUpper) 0.63f else 0.80f)
            fill(c, Color.rgb((Color.red(colour) + 18).coerceAtMost(255), Color.green(colour), Color.blue(colour)))
        }
        c.restore()
        return baseline + mouthY * scale + dy
    }

    private fun fill(c: Canvas, colour: Int, alpha: Int = 255) {
        paint.style = Paint.Style.FILL
        paint.color = colour
        paint.alpha = alpha
        c.drawPath(path, paint)
    }

    private fun stroke(c: Canvas, colour: Int, width: Float, alpha: Int = 255) {
        paint.style = Paint.Style.STROKE
        paint.color = colour
        paint.strokeWidth = width
        paint.alpha = alpha
        c.drawPath(path, paint)
    }

    private fun measure(shape: ShapePath) {
        val points = shape.points
        bounds.set(points[0], points[1], points[0], points[1])
        for (i in points.indices step 2) {
            bounds.left = minOf(bounds.left, points[i])
            bounds.top = minOf(bounds.top, points[i + 1])
            bounds.right = maxOf(bounds.right, points[i])
            bounds.bottom = maxOf(bounds.bottom, points[i + 1])
        }
    }
}
