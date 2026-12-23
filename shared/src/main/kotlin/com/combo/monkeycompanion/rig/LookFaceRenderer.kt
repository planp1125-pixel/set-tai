package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.combo.monkeycompanion.character.AgeGroup
import com.combo.monkeycompanion.character.CustomCompanionSpec
import com.combo.monkeycompanion.character.LookShapes
import com.combo.monkeycompanion.character.PhotoFaceShape
import com.combo.monkeycompanion.character.ShapePath
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.hypot

private object LookStyle {
    const val EYE_SCALE = 1.30f
    const val EYE_ASPECT = 0.65f
    const val MAX_LID_SLOPE = 0.08749f
    const val BROW_THICKNESS = 1.15f
    const val LIP_FULLNESS = 1.15f
    const val CHIN_OPEN = 3.5f
    /** v10.97.12: how much the face below the mouth line is shortened, the same for the outline and every shape in it
     *  (0.08 up to v10.97.7, 0.02 for the outline since v10.97.8) */
    const val LOWER_FACE_SQUASH = 0.02f
    const val STUBBLE_ALPHA = 84
    const val MEDIUM_STUBBLE_BASE_ALPHA = 68
    const val MEDIUM_BEARD_ALPHA = 165
}

internal class LookFaceRenderer(private val currentSpec: () -> CustomCompanionSpec) {
    private val spec get() = currentSpec()
    private val mesh get() = spec.faceMesh
    private val gap get() = 2f * mesh.eyeHalfSpacing()
    private val eyeLine get() = PhotoFaceShape.EYE_Y + mesh.eyeYOffset * 42f
    private val path = Path()
    private val beardClip = Path()
    private val moustacheCutout = Path()
    private val headBounds = RectF()
    private val bounds = RectF()
    private val eyeVertices = FloatArray(96)
    private val roundedVertices = FloatArray(96)
    private var lastBeardRecipe: LookShapes? = null
    private var tracedMoustache: MoustacheFit? = null

    private data class MoustacheFit(
        val centre: Float, val top: Float, val bottom: Float, val left: Float, val right: Float,
        val stubble: Boolean = false, val connectsLeft: Boolean = false, val connectsRight: Boolean = false,
    )
    private val fallbackLeft = roundEye(-0.5f)
    private val fallbackRight = roundEye(0.5f)

    private fun roundEye(x: Float) = ShapePath(listOf(
        x - 0.20f, -0.01f, x - 0.16f, -0.062f, x - 0.08f, -0.085f, x, -0.097f,
        x + 0.10f, -0.075f, x + 0.18f, -0.039f, x + 0.20f, 0.010f,
        x + 0.155f, 0.058f, x + 0.07f, 0.080f, x, 0.084f, x - 0.105f, 0.069f, x - 0.17f, 0.043f,
    ))
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun outline(target: Path, points: List<Float>) {
        target.reset()
        // v10.97.8: the face outline keeps its full length (the lower-face squash made slim faces look round)
        append(target, points, gap, eyeLine) { u, v ->
            (u + mesh.templeShift(u, v)) to v
        }
    }

    /** Exact left and right head edges at ear height so ears never float away from an asymmetric face outline. */
    fun earEdges(points: List<Float>, earY: Float): Pair<Float, Float>? {
        val scale = gap
        val baseline = eyeLine
        val count = points.size / 2
        if (count < 3) return null
        fun sx(i: Int): Float {
            val u = points[i * 2]
            val v = points[i * 2 + 1]
            val cheek = 1f + 0.06f * (1f - abs(v - 0.5f) / 0.8f).coerceIn(0f, 1f)
            return (u + mesh.templeShift(u, v)) * scale * cheek
        }
        fun sy(i: Int): Float {
            val v = points[i * 2 + 1]
            return baseline + (v - (v - 0.9f).coerceAtLeast(0f) * LookStyle.LOWER_FACE_SQUASH) * scale
        }
        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        for (i in 0 until count) {
            val j = (i + 1) % count
            val ax = sx(i)
            val ay = sy(i)
            val bx = sx(j)
            val by = sy(j)
            if ((ay <= earY && by >= earY) || (by <= earY && ay >= earY)) {
                val x = if (abs(by - ay) < 0.001f) (ax + bx) * 0.5f
                else ax + (bx - ax) * (earY - ay) / (by - ay)
                minX = minOf(minX, x)
                maxX = maxOf(maxX, x)
            }
        }
        return if (minX.isFinite() && maxX.isFinite() && maxX - minX >= 10f) minX to maxX else null
    }

    private inline fun append(
        target: Path, points: List<Float>, scale: Float, baseline: Float, closed: Boolean = true, rounded: Boolean = false,
        // v10.97.12: one squash for the outline and everything inside it. v10.97.8 changed only the outline (0.08 to
        // 0.02), so the traced beard, moustache and lips were drawn shorter than the face and sat above the chin.
        squash: Float = LookStyle.LOWER_FACE_SQUASH,
        transform: (Float, Float) -> Pair<Float, Float>,
    ) {
        for (i in points.indices step 2) {
            val (u, v) = transform(points[i], points[i + 1])
            val cheek = 1f + 0.06f * (1f - abs(v - 0.5f) / 0.8f).coerceIn(0f, 1f)
            val x = u * scale * cheek
            val y = baseline + (v - (v - 0.9f).coerceAtLeast(0f) * squash) * scale
            if (rounded) {
                roundedVertices[i] = x
                roundedVertices[i + 1] = y
            } else if (i == 0) target.moveTo(x, y) else target.lineTo(x, y)
        }
        if (rounded) {
            val start = points.size - 2
            target.moveTo((roundedVertices[start] + roundedVertices[0]) * 0.5f,
                (roundedVertices[start + 1] + roundedVertices[1]) * 0.5f)
            for (i in points.indices step 2) {
                val next = (i + 2) % points.size
                target.quadTo(roundedVertices[i], roundedVertices[i + 1],
                    (roundedVertices[i] + roundedVertices[next]) * 0.5f,
                    (roundedVertices[i + 1] + roundedVertices[next + 1]) * 0.5f)
            }
        }
        if (closed) target.close()
    }

    fun hair(c: Canvas, paths: List<ShapePath>, highlight: Boolean) {
        val colour = spec.hairColor
        for ((index, shape) in paths.withIndex()) {
            path.reset()
            val scale = gap
            val baseline = eyeLine
            val curls = spec.lookShapes?.curlyHair == true
            if (curls) curlyOutline(shape, scale, baseline)
            else append(path, shape.points, scale, baseline) { x, y -> x to y }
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
                if (curls) {
                    for (i in 0..8) {
                        val row = i % 3
                        val cx = x + (i / 3 - 1) * 0.26f * w + (row - 1) * 0.045f * w
                        val cy = y + (0.19f + 0.18f * row + (i % 2) * 0.037f) * h
                        val radius = (0.082f + (i % 4) * 0.009f) * w
                        c.drawArc(RectF(cx - radius, cy - radius, cx + radius, cy + radius),
                            185f + (i % 3) * 19f, 192f, false, paint)
                    }
                } else {
                    c.drawArc(RectF(x - 0.42f * w, y + 0.11f * h, x + 0.38f * w, y + 0.66f * h), 204f, 107f, false, paint)
                    paint.alpha = 27
                    c.drawArc(RectF(x - 0.32f * w, y + 0.24f * h, x + 0.38f * w, y + 0.64f * h), 215f, 76f, false, paint)
                }
                c.restore()
            }
        }
    }

    /** Follow the traced hairline with short, rounded curl lobes, including across the forehead. */
    private fun curlyOutline(shape: ShapePath, scale: Float, baseline: Float) {
        val points = shape.points
        path.moveTo(points[0] * scale, baseline + points[1] * scale)
        for (i in points.indices step 2) {
            val next = (i + 2) % points.size
            val x = points[i] * scale
            val y = baseline + points[i + 1] * scale
            val dx = points[next] * scale - x
            val dy = baseline + points[next + 1] * scale - y
            val length = hypot(dx, dy)
            if (length < 0.001f) continue
            val segments = (length / 4.4f).toInt() + 1
            val bump = minOf(length / segments * 0.42f, 1.7f) * (0.76f + (i % 7) * 0.07f)
            for (section in 0 until segments) {
                val mid = (section + 0.5f) / segments
                val end = (section + 1f) / segments
                path.quadTo(x + dx * mid + dy / length * bump, y + dy * mid - dx / length * bump,
                    x + dx * end, y + dy * end)
            }
        }
        path.close()
    }

    fun beard(c: Canvas, p: Pose, head: Path) {
        if (spec.gender.isFemale || spec.gender.isChildDefault || spec.ageGroup == AgeGroup.CHILD_KUTTY) return
        val look = spec.lookShapes?.takeIf { it.beardTraced } ?: return
        val scale = gap
        val baseline = eyeLine
        val hairLum = (Color.red(spec.hairColor) * 299 + Color.green(spec.hairColor) * 587 + Color.blue(spec.hairColor) * 114) / 1000
        val colour = if (look.silverBeard && hairLum < 125) Color.rgb(214, 212, 208) else spec.hairColor
        val chinDrop = p.mouthOpen.coerceIn(0f, 1f) * LookStyle.CHIN_OPEN / scale
        if (lastBeardRecipe !== look) {
            lastBeardRecipe = look
            tracedMoustache = fitMoustache(look)
        }
        val fit = tracedMoustache
        c.save()
        val faceChin = look.faceOutline?.points?.let { pts ->
            (1 until pts.size step 2).maxOfOrNull { pts[it] }
        }
        val beardBottom = look.beard.maxOfOrNull { shape ->
            (1 until shape.points.size step 2).maxOfOrNull { shape.points[it] } ?: Float.NEGATIVE_INFINITY
        }
        if (faceChin != null && beardBottom != null && beardBottom > faceChin + 0.04f) {
            // Long beard hangs below the bony chin oval: keep cheeks clipped to the head while opening below the chin.
            head.computeBounds(headBounds, true)
            beardClip.reset()
            beardClip.addPath(head)
            val chinY = baseline + faceChin * scale
            beardClip.addRect(headBounds.left, chinY - 4f, headBounds.right,
                baseline + (beardBottom + chinDrop + 0.12f) * scale, Path.Direction.CW)
            c.clipPath(beardClip)
        } else {
            c.clipPath(head)
        }
        c.save()
        if (fit != null) {
            moustacheCutout.reset()
            moustacheCutout.fillType = Path.FillType.EVEN_ODD
            moustacheCutout.addRect(-256f, -256f, 256f, 256f, Path.Direction.CW)
            // When the moustache connects into a beard/French beard at the mouth corners, keep the cutout
            // strictly inside the upper-lip arch so we never punch a skin moat between moustache and beard.
            val left = if (fit.connectsLeft) (fit.centre - fit.left * 0.72f) * scale else (fit.centre - fit.left) * scale - 1.8f
            val right = if (fit.connectsRight) (fit.centre + fit.right * 0.72f) * scale else (fit.centre + fit.right) * scale + 1.8f
            val top = baseline + fit.top * scale - 1.6f
            val bottom = baseline + fit.bottom * scale + if (fit.connectsLeft || fit.connectsRight) 0.3f else 1.0f
            val r = ((bottom - top) * 0.5f).coerceAtLeast(1f)
            if (right > left + 1f) {
                moustacheCutout.addRoundRect(RectF(left, top, right, bottom), r, r, Path.Direction.CW)
                c.clipPath(moustacheCutout)
            }
        }
        val stubbleAlpha = when {
            look.beard.isEmpty() && look.beardDensity == 2 -> LookStyle.MEDIUM_BEARD_ALPHA
            look.beard.isEmpty() && look.beardDensity >= 3 -> 255
            look.beardDensity == 1 && look.beard.isNotEmpty() -> 42
            look.beardDensity == 2 -> LookStyle.MEDIUM_STUBBLE_BASE_ALPHA
            else -> LookStyle.STUBBLE_ALPHA
        }
        val beardAlpha = when (look.beardDensity) {
            1 -> LookStyle.STUBBLE_ALPHA
            2 -> LookStyle.MEDIUM_BEARD_ALPHA
            else -> 255
        }
        for ((paths, alpha) in listOf(look.stubble to stubbleAlpha, look.beard to beardAlpha)) {
            if (paths.isEmpty()) continue
            path.reset()
            for (shape in paths) append(path, shape.points, scale, baseline, rounded = true) { x, y ->
                x to (y + chinDrop * ((y - 0.95f) / 0.5f).coerceIn(0f, 1f))
            }
            if (alpha == 255) stroke(c, colour, 1.25f, 42)
            else if (alpha >= LookStyle.MEDIUM_BEARD_ALPHA) stroke(c, colour, 1.0f, 24)
            fill(c, colour, alpha)
        }
        c.restore()
        if (look.soulPatch) {
            drawSoulPatch(c, look, scale, baseline, chinDrop, colour)
        }
        if (fit != null) {
            val centre = fit.centre * scale + p.lookX * 0.5f
            val middle = baseline + (fit.top * 0.38f + fit.bottom * 0.62f) * scale
            val stacheAlpha = when {
                fit.stubble -> (LookStyle.STUBBLE_ALPHA + 24).coerceAtMost(255)
                look.beardDensity == 2 -> 212
                else -> 255
            }
            val leftSpan = fit.left * scale * if (fit.connectsLeft) 1.14f else 1f
            val rightSpan = fit.right * scale * if (fit.connectsRight) 1.14f else 1f
            moustache(
                c, centre, middle, leftSpan, rightSpan,
                ((fit.bottom - fit.top) * scale * 0.86f).coerceIn(2.4f, 4.9f),
                colour, stacheAlpha,
                connectLeft = fit.connectsLeft,
                connectRight = fit.connectsRight,
            )
        }
        c.restore()
    }

    /** Small centred tuft of facial hair directly beneath the lower lip (soul patch). */
    private fun drawSoulPatch(c: Canvas, look: LookShapes, scale: Float, baseline: Float, chinDrop: Float, colour: Int) {
        val lower = look.lowerLip?.points ?: return
        val lipX = (lower.indices step 2).map { lower[it] }
        val cx = (lipX.min() + lipX.max()) * 0.5f
        val mouthWidth = (lipX.max() - lipX.min()).coerceIn(0.35f, 1.05f)
        val lipBot = (1 until lower.size step 2).maxOf { lower[it] }
        val drop = chinDrop * ((lipBot - 0.95f) / 0.5f).coerceIn(0f, 1f)
        val x = cx * scale
        val topY = baseline + (lipBot + drop + 0.010f) * scale
        val halfW = (mouthWidth * 0.16f * scale).coerceIn(2.0f, 4.0f)
        val h = (0.17f * scale).coerceIn(2.4f, 4.8f)
        path.reset()
        path.moveTo(x - halfW, topY)
        path.quadTo(x, topY - h * 0.12f, x + halfW, topY)
        path.cubicTo(x + halfW * 0.85f, topY + h * 0.62f, x + halfW * 0.35f, topY + h, x, topY + h)
        path.cubicTo(x - halfW * 0.35f, topY + h, x - halfW * 0.85f, topY + h * 0.62f, x - halfW, topY)
        path.close()
        val alpha = when (look.beardDensity) {
            1 -> LookStyle.STUBBLE_ALPHA + 20
            2 -> 195
            else -> 240
        }
        fill(c, colour, alpha)
    }

    /** Fit the moustache to the dense beard or stubble band above the upper lip. Leave the jaw outline intact. */
    private fun fitMoustache(look: LookShapes): MoustacheFit? {
        val lips = look.upperLip?.points ?: return null
        val nose = look.nose?.points ?: return null
        if (look.beard.isEmpty() && look.stubble.isEmpty()) return null
        val lipX = (lips.indices step 2).map { lips[it] }
        val centre = (lipX.min() + lipX.max()) * 0.5f
        val lipTop = (1 until lips.size step 2).minOf { lips[it] }
        val noseBase = (1 until nose.size step 2).maxOf { nose[it] }
        val top = maxOf(noseBase - 0.045f, lipTop - 0.31f)
        val bottom = lipTop - 0.005f
        if (bottom - top < 0.06f) return null
        val halfMouth = ((lipX.max() - lipX.min()) * 0.5f).coerceIn(0.20f, 0.55f)
        val width = maxOf(halfMouth * 1.48f, 0.48f).coerceAtMost(0.74f)
        fun fitIn(paths: List<ShapePath>, isStubble: Boolean): MoustacheFit? {
            if (paths.isEmpty()) return null
            fun lobe(side: Int): Float {
                var extent = 0f
                var hits = 0
                for (column in 1..12) {
                    val dx = width * column / 12f
                    for (row in 0..5) {
                        val y = top + (bottom - top) * (row + 0.5f) / 6f
                        if (containsDenseBeard(paths, centre + side * dx, y)) {
                            hits++
                            extent = dx
                        }
                    }
                }
                return if (hits >= 9) extent else 0f
            }
            val left = lobe(-1)
            val right = lobe(1)
            if (minOf(left, right) < 0.13f) return null
            val minSpan = maxOf(halfMouth * 1.02f, 0.24f)
            fun connectsCorner(side: Int): Boolean {
                val allBeard = if (isStubble) look.stubble else look.beard + look.stubble
                val x0 = centre + side * (halfMouth * 0.82f)
                val x1 = centre + side * maxOf(halfMouth * 1.65f, 0.72f)
                val y0 = lipTop + 0.04f
                val y1 = lipTop + 0.42f
                var hits = 0
                for (col in 0..5) {
                    val sx = x0 + (x1 - x0) * col / 5f
                    for (row in 0..4) {
                        val sy = y0 + (y1 - y0) * row / 4f
                        if (containsDenseBeard(allBeard, sx, sy)) hits++
                    }
                }
                return hits >= 4
            }
            return MoustacheFit(
                centre, top, bottom,
                maxOf(left, minSpan), maxOf(right, minSpan),
                stubble = isStubble,
                connectsLeft = connectsCorner(-1),
                connectsRight = connectsCorner(1),
            )
        }
        return fitIn(look.beard, isStubble = false) ?: fitIn(look.stubble, isStubble = true)
    }

    private fun containsDenseBeard(paths: List<ShapePath>, x: Float, y: Float): Boolean {
        var covered = false
        for (shape in paths) {
            val points = shape.points
            var last = points.size - 2
            for (i in points.indices step 2) {
                val a = points[last + 1]
                val b = points[i + 1]
                if ((a > y) != (b > y) && x < points[last] + (points[i] - points[last]) * (y - a) / (b - a)) {
                    covered = !covered
                }
                last = i
            }
        }
        return covered
    }

    fun moustache(
        c: Canvas, x: Float, y: Float, left: Float, right: Float, thickness: Float, colour: Int, alpha: Int = 255,
        connectLeft: Boolean = false, connectRight: Boolean = false,
    ) {
        val topH = thickness * 0.84f
        val botH = thickness * 0.46f
        val baseDrop = minOf(thickness * 0.36f, (left + right) * 0.095f)
        val connectedDrop = minOf(thickness * 1.25f, (left + right) * 0.22f)
        val leftDrop = if (connectLeft) connectedDrop else baseDrop
        val rightDrop = if (connectRight) connectedDrop else baseDrop
        val lx = x - left
        val rx = x + right
        // Natural curved moustache: gentle top philtrum dip, smooth arch hugging the upper lip,
        // softly rounded ends when standalone (no fangs) and smooth downward blend when connected into a beard.
        path.reset()
        path.moveTo(x, y - topH * 0.10f)
        // Right upper arch curving smoothly to soft rounded/blended end
        path.cubicTo(x + right * 0.22f, y - topH * 1.24f, x + right * 0.72f, y - topH * 1.06f, rx, y + rightDrop - botH * 0.32f)
        path.cubicTo(rx + thickness * 0.14f, y + rightDrop + botH * 0.30f, rx - right * 0.08f, y + rightDrop + botH * 0.94f, x + right * 0.70f, y + botH * 0.72f)
        // Smooth arched bottom hugging the upper lip to left rounded/blended end
        path.cubicTo(x + right * 0.36f, y + botH * 0.32f, x - left * 0.36f, y + botH * 0.32f, x - left * 0.70f, y + botH * 0.72f)
        path.cubicTo(lx + left * 0.08f, y + leftDrop + botH * 0.94f, lx - thickness * 0.14f, y + leftDrop + botH * 0.30f, lx, y + leftDrop - botH * 0.32f)
        // Left upper arch returning to gentle top philtrum dip
        path.cubicTo(x - left * 0.72f, y - topH * 1.06f, x - left * 0.22f, y - topH * 1.24f, x, y - topH * 0.10f)
        path.close()
        stroke(c, colour, 0.8f, 45 * alpha / 255)
        fill(c, colour, alpha)
    }

    /** v10.97.2: where a moustache sits on a photo face, in canvas units: the mouth centre, the base of the nose,
     *  the top of the upper lip as drawn, and half the drawn mouth width. Null when the lips or nose were not traced. */
    data class MoustacheBox(val x: Float, val noseBase: Float, val lipTop: Float, val halfMouth: Float)

    fun moustacheBox(): MoustacheBox? {
        val look = spec.lookShapes ?: return null
        val upper = look.upperLip ?: return null
        val nose = look.nose ?: return null
        measure(nose)
        val noseV = bounds.bottom
        measure(upper)
        if (bounds.width() <= 0.01f) return null
        val drawnTopV = bounds.centerY() + (bounds.top - bounds.centerY()) * LookStyle.LIP_FULLNESS
        fun y(v: Float) = eyeLine + (v - (v - 0.9f).coerceAtLeast(0f) * LookStyle.LOWER_FACE_SQUASH) * gap
        val lipTop = y(drawnTopV) + mesh.mouthYOffset * 42f
        val noseBase = y(noseV) + mesh.noseYOffset * 42f
        return MoustacheBox(bounds.centerX() * gap, noseBase, lipTop, bounds.width() * 0.5f * gap * 1.04f)
    }

    /** v10.96.2: the curled-up ends of a handlebar moustache, drawn just outside the moustache's own ends. */
    /**
     * v10.97.12: retro handlebar ends that grow out of the moustache instead of sitting on the face as separate
     * blobs ("bugs"). Each tip starts inside the moustache end (at the end's own height, which [moustache] drops
     * below the centre line), runs outward thick at the root, dips a little and turns up only gently to a thin point.
     */
    fun handlebarTips(c: Canvas, x: Float, y: Float, half: Float, thickness: Float, colour: Int, alpha: Int = 255,
                      connected: Boolean = false) {
        val t = thickness
        // the same end drop as [moustache], so the root lands on the end, not above it
        val drop = if (connected) minOf(t * 1.25f, half * 2f * 0.22f) else minOf(t * 0.36f, half * 2f * 0.095f)
        for (sign in listOf(-1f, 1f)) {
            val ex = x + sign * half
            val ey = y + drop
            path.reset()
            path.moveTo(ex - sign * t * 1.6f, ey - t * 0.10f)                      // root: a point well inside the end
            path.cubicTo(ex - sign * t * 0.4f, ey - t * 0.42f, ex + sign * t * 1.25f, ey - t * 0.15f,
                ex + sign * t * 1.85f, ey - t * 0.95f)                               // thin, gently upturned point
            path.cubicTo(ex + sign * t * 1.55f, ey + t * 0.05f, ex + sign * t * 0.6f, ey + t * 0.34f,
                ex - sign * t * 1.6f, ey - t * 0.10f)                                // lower edge back to the root
            path.close()
            fill(c, colour, alpha)
        }
    }

    /**
     * v10.97.12: retro droop ends: from inside each moustache end, round over it and run down past the mouth corner
     * to a thin point about halfway down the lips (not hanging to the chin).
     */
    fun retroTips(c: Canvas, x: Float, y: Float, half: Float, thickness: Float, colour: Int, alpha: Int = 255,
                  connected: Boolean = false) {
        val t = thickness
        val drop = if (connected) minOf(t * 1.25f, half * 2f * 0.22f) else minOf(t * 0.36f, half * 2f * 0.095f)
        for (sign in listOf(-1f, 1f)) {
            val ex = x + sign * half
            val ey = y + drop
            path.reset()
            path.moveTo(ex - sign * t * 1.6f, ey - t * 0.05f)                      // root: a point well inside the end
            path.cubicTo(ex - sign * t * 0.2f, ey - t * 0.55f, ex + sign * t * 1.0f, ey + t * 0.30f,
                ex + sign * t * 0.80f, ey + t * 1.85f)                               // outer edge down to a thin point
            path.cubicTo(ex + sign * t * 0.35f, ey + t * 0.85f, ex - sign * t * 0.4f, ey + t * 0.40f,
                ex - sign * t * 1.6f, ey - t * 0.05f)                                // inner edge back to the root
            path.close()
            fill(c, colour, alpha)
        }
    }

    fun eye(c: Canvas, p: Pose, contour: ShapePath?, left: Boolean) {
        val fallback = if (left) fallbackLeft else fallbackRight
        var shape = contour ?: fallback
        measure(shape)
        if (bounds.width() !in 0.12f..0.86f || bounds.height() < 0.025f) {
            shape = fallback
            measure(shape)
        }
        val scale = gap
        val baseline = eyeLine
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        val open = if (left && p.wink > 0.5f) 0.08f else p.eyeOpen.coerceIn(0.08f, 1.25f)
        val width = bounds.width() * scale * LookStyle.EYE_SCALE
        val height = width * LookStyle.EYE_ASPECT
        val gazeX = p.lookX.coerceIn(-width * 0.10f, width * 0.10f)
        val gazeY = p.lookY.coerceIn(-height * 0.09f, height * 0.09f)
        val points = shape.points
        val count = points.size / 2
        var leftCorner = 0
        var rightCorner = 0
        for (i in 1 until count) {
            if (points[i * 2] < points[leftCorner * 2]) leftCorner = i
            if (points[i * 2] > points[rightCorner * 2]) rightCorner = i
        }
        if (leftCorner == rightCorner) return
        val lidTilt = (points[rightCorner * 2 + 1] - points[leftCorner * 2 + 1]) / bounds.width()
        val tilt = lidTilt.coerceIn(-LookStyle.MAX_LID_SLOPE, LookStyle.MAX_LID_SLOPE)
        for (i in 0 until count) {
            val relativeX = points[i * 2] - cx
            val u = relativeX * 2f / bounds.width()
            val v = ((points[i * 2 + 1] - cy - relativeX * lidTilt) * 2f / bounds.height()).coerceIn(-1f, 1f)
            val angle = atan2(v, u)
            // Blend the traced lid into a rounder aperture while retaining its asymmetry.
            val x = (cos(angle) * 0.70f + u * 0.30f) * width * 0.5f
            val y = (sin(angle) * 0.70f + v * 0.30f) * height * open * 0.5f
            eyeVertices[i * 2] = cx * scale + x
            eyeVertices[i * 2 + 1] = cy * scale + baseline + y + x * tilt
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
            fill(c, Color.rgb(235, 217, 201))
            c.save()
            c.clipPath(path)
            val x = cx * scale + gazeX
            val y = cy * scale + baseline + gazeY
            val iris = height * 0.40f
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
        val lidEndY = baseline + cy * scale + height * 0.055f
        fun upperY(index: Int) = minOf(eyeVertices[index * 2 + 1], lidEndY)
        path.moveTo(eyeVertices[leftCorner * 2], upperY(leftCorner))
        var i = (leftCorner + direction + count) % count
        while (i != rightCorner) {
            val next = (i + direction + count) % count
            path.quadTo(eyeVertices[i * 2], upperY(i),
                (eyeVertices[i * 2] + eyeVertices[next * 2]) * 0.5f, (upperY(i) + upperY(next)) * 0.5f)
            i = next
        }
        path.lineTo(eyeVertices[rightCorner * 2], upperY(rightCorner))
        stroke(c, ChibiHumanRenderer.darken(spec.skinColor, 0.40f), if (open > 0.22f) (height * 0.17f).coerceIn(1.50f, 2.15f) else 1.55f)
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
        fill(c, browColour(spec.hairColor))
        c.restore()
    }

    fun nose(c: Canvas, p: Pose, shape: ShapePath) {
        path.reset()
        append(path, shape.points, gap, eyeLine, closed = false) { x, y -> x to y }
        c.save()
        c.translate(p.lookX * 0.55f, mesh.noseYOffset * 42f)
        val line = ChibiHumanRenderer.darken(spec.skinColor, 0.66f)
        stroke(c, line, 1.65f)
        // v10.94: small nostril wings at both ends, sized by the person's measured nose width,
        // so a broad nose and a narrow nose no longer look the same
        measure(shape)
        val half = bounds.width() * 0.5f * gap
        if (half > 1.2f) {
            val wing = (half * 0.34f).coerceIn(1.0f, 3.4f)
            for (side in intArrayOf(-1, 1)) {
                val x = (if (side < 0) bounds.left else bounds.right) * gap
                val y = eyeLine + bounds.centerY() * gap
                path.reset()
                path.moveTo(x - side * wing * 0.15f, y + wing * 0.25f)
                path.quadTo(x + side * wing * 0.75f, y - wing * 0.10f, x + side * wing * 0.05f, y - wing * 1.05f)
                stroke(c, line, 1.25f, 190)
            }
        }
        c.restore()
    }

    /**
     * v10.94: seniors get two soft smile lines from the nose wings toward the mouth corners and two faint
     * forehead lines, so age shows on the face and not only in the hair colour. Eyes are left as they are.
     */
    fun ageLines(c: Canvas, p: Pose) {
        val look = spec.lookShapes ?: return
        val nose = look.nose ?: return
        val lip = look.upperLip ?: return
        measure(nose)
        val noseLeft = bounds.left; val noseRight = bounds.right; val noseY = bounds.centerY()
        measure(lip)
        val lipLeft = bounds.left; val lipRight = bounds.right; val lipY = bounds.centerY()
        if (lipY <= noseY) return
        val line = ChibiHumanRenderer.darken(spec.skinColor, 0.80f)
        c.save()
        c.translate(p.lookX * 0.55f, mesh.noseYOffset * 42f)
        for (side in intArrayOf(-1, 1)) {
            val sx = ((if (side < 0) noseLeft else noseRight) + side * 0.07f) * gap
            val sy = eyeLine + (noseY - 0.02f) * gap
            val ex = ((if (side < 0) lipLeft else lipRight) + side * 0.03f) * gap
            val ey = eyeLine + (lipY + 0.06f) * gap
            path.reset()
            path.moveTo(sx, sy)
            path.quadTo(sx + side * 0.09f * gap, (sy + ey) * 0.5f, ex, ey)
            stroke(c, line, 1.15f, 150)
        }
        c.restore()
        val brows = listOfNotNull(look.browL, look.browR)
        if (brows.size == 2) {
            measure(brows[0]); val top0 = bounds.top
            measure(brows[1]); val top = minOf(top0, bounds.top)
            for (k in 1..2) {
                val y = eyeLine + (top - 0.16f * k) * gap
                val w = (0.42f - 0.08f * k) * gap
                path.reset()
                path.moveTo(-w, y + 0.8f)
                path.quadTo(0f, y - 1.2f, w, y + 0.8f)
                stroke(c, line, 1.0f, 95)
            }
        }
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
        // v10.63: a smiling photo gives a clearly visible smile; a big grin shows a strip of teeth
        val resting = (mesh.photoShape?.smile ?: 0.32f).coerceIn(0.25f, 1.25f)
        val smile = (p.mouthSmile * 0.75f + resting).coerceIn(-0.7f, 1.8f) * 3.8f / scale
        val talk = p.mouthOpen.coerceIn(0f, 1f) * LookStyle.CHIN_OPEN / scale
        val grin = ((resting - 0.88f) / 0.32f).coerceIn(0f, 1f) * LookStyle.CHIN_OPEN * 0.68f / scale
        val opening = maxOf(talk, grin)
        val dx = p.lookX * 0.5f
        val dy = mesh.mouthYOffset * 42f
        c.save()
        c.translate(dx, dy)
        if (opening > 0.001f) {
            val insetL = (minX + width * 0.14f) * scale
            val insetR = (maxX - width * 0.14f) * scale
            val topY = baseline + upperBottom * scale
            val cornerY = baseline + (mouthY - smile * 0.45f) * scale
            val centerY = baseline + mouthY * scale
            path.reset()
            path.moveTo(insetL, cornerY)
            path.quadTo(cx * scale, topY - 0.3f, insetR, cornerY)
            // Keep the dark mouth cavity and teeth strictly between the inner lip edges.
            path.quadTo(cx * scale, centerY + opening * scale * 1.0f, insetL, cornerY)
            path.close()
            fill(c, Color.rgb(61, 26, 29))
            if (grin > 0.001f) {
                // upper teeth: a soft white band tucked neatly under the upper lip
                path.reset()
                path.moveTo(insetL + 0.6f, cornerY + 0.25f)
                path.quadTo(cx * scale, topY, insetR - 0.6f, cornerY + 0.25f)
                path.quadTo(cx * scale, topY + opening * scale * 0.72f, insetL + 0.6f, cornerY + 0.25f)
                path.close()
                fill(c, Color.rgb(250, 248, 242))
            }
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

    /** v10.63: brows are a darker, calmer version of the hair colour (never reddish); grey hair keeps grey brows. */
    private fun browColour(hair: Int): Int {
        val r = Color.red(hair)
        val g = Color.green(hair)
        val b = Color.blue(hair)
        val light = (r * 3 + g * 4 + b) / 8
        if (light > 150 || (light >= 115 && maxOf(r, g, b) - minOf(r, g, b) <= 24)) {
            return ChibiHumanRenderer.darken(hair, 0.80f)
        }
        val dark = ChibiHumanRenderer.darken(hair, 0.72f)
        return Color.rgb((Color.red(dark) + 0x2A) / 2, (Color.green(dark) + 0x1E) / 2, (Color.blue(dark) + 0x18) / 2)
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
