package com.combo.monkeycompanion.visits

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import com.combo.monkeycompanion.rig.MonkeyRig
import com.combo.monkeycompanion.rig.Pose
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural character poses, held props, and full-screen pass-through effects for Phase 1 gifts
 * (Flower shower, Surprise cake, Fireworks) and upgraded full-screen powers (Superpower, Screen crack).
 * Zero allocations in onDraw; deterministic seeded Random so frame-loop RNG is never touched.
 */
internal object VisitGiftProps {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val rect = RectF()
    private val path = Path()
    private val hand = FloatArray(2)
    private val bouquetColors = intArrayOf(0xFFE53935.toInt(), 0xFFFF80AB.toInt(), 0xFFFFD54F.toInt(), 0xFFFFFFFF.toInt(), 0xFFBA68C8.toInt())
    private val bouquetOffsets = floatArrayOf(-8f, -16f, 0f, -20f, 8f, -16f, -4f, -26f, 5f, -26f)

    fun applyCharacterPose(pose: Pose, kind: VisitKind, progress: Float, t: Float) {
        when (kind) {
            VisitKind.FLOWER_SHOWER -> {
                pose.armLRaise = 128f + 16f * sin(t * 7f)
                pose.armRRaise = 128f + 16f * cos(t * 7f)
                pose.armLElbow = -16f
                pose.armRElbow = -16f
                pose.bodyRot = 4f * sin(t * 5f)
                pose.mouthSmile = 1f
                pose.eyesHappy = 0.65f
                pose.blush = 0.45f
            }
            VisitKind.CAKE -> {
                pose.armRRaise = 76f
                pose.armRElbow = 28f
                pose.armLRaise = 30f + 8f * sin(t * 4f)
                pose.headRot = 4f * sin(t * 3f)
                pose.mouthSmile = 1f
                pose.blush = 0.5f
            }
            VisitKind.FIREWORKS -> {
                pose.armRRaise = 148f
                pose.armRElbow = -10f
                pose.armLRaise = 115f + 18f * sin(t * 8f)
                pose.bodyY = -5f * abs(sin(t * 5.2f))
                pose.mouthSmile = 1f
                pose.eyesHappy = 0.45f
            }
            VisitKind.POWER -> {
                pose.armLRaise = 136f
                pose.armRRaise = 136f
                pose.armLElbow = -14f
                pose.armRElbow = -14f
                pose.bodyY = -8f - 4f * sin(t * 9f)
                pose.mouthSmile = 0.9f
            }
            VisitKind.CRACK -> {
                if (progress < 0.25f) {
                    pose.armRRaise = 130f
                    pose.armLRaise = 95f
                } else {
                    pose.armRRaise = 70f
                    pose.armLRaise = 60f
                }
                pose.mouthSmile = 0.8f
            }
            VisitKind.UNKNOWN -> {
                pose.armLRaise = 122f + 12f * sin(t * 6f)
                pose.armRRaise = 122f + 12f * cos(t * 6f)
                pose.armLElbow = -12f
                pose.armRElbow = -12f
                pose.mouthSmile = 0.9f
                pose.eyesHappy = 0.55f
            }
            else -> Unit
        }
    }

    /**
     * v10.82 proposal poses. [answer]: -1 still asking (kneeling), 0 "Yes!" (happy jumps), 1 "Let's stay friends"
     * (stands, smiles, offers the flower anyway), 2 "Not now" (a polite bow).
     */
    fun applyProposalPose(pose: Pose, kind: VisitKind, t: Float, answer: Int) {
        when (answer) {
            0 -> {
                pose.bodyY = -10f * abs(sin(t * 6f))
                pose.armLRaise = 140f + 10f * sin(t * 8f); pose.armRRaise = 140f + 10f * cos(t * 8f)
                pose.armLElbow = -12f; pose.armRElbow = -12f
                pose.mouthSmile = 1f; pose.eyesHappy = 0.85f; pose.blush = 0.9f
            }
            1 -> {
                pose.armRRaise = 62f; pose.armRElbow = 16f; pose.armLRaise = 18f
                pose.headRot = 5f * sin(t * 2f)
                pose.mouthSmile = 0.75f; pose.eyesHappy = 0.45f; pose.blush = 0.3f
            }
            2 -> {
                pose.bodyRot = 12f; pose.headRot = 10f
                pose.armLRaise = 18f; pose.armRRaise = 18f
                pose.mouthSmile = 0.45f; pose.eyesHappy = 0.3f
            }
            else -> {   // one knee down, looking up, offering the gift; free hand on the heart
                pose.squashY = 0.87f; pose.squashX = 1.05f; pose.bodyY = 8f
                pose.legLLift = 16f; pose.legRSwing = 18f
                when (kind) {
                    VisitKind.PROPOSE_BALLOON -> { pose.armRRaise = 150f; pose.armRElbow = -6f }
                    VisitKind.PROPOSE_FIREWORKS -> { pose.armRRaise = 138f + 6f * sin(t * 3f); pose.armRElbow = -8f }
                    else -> { pose.armRRaise = 80f + 4f * sin(t * 2.4f); pose.armRElbow = 18f }
                }
                pose.armLRaise = 24f; pose.armLElbow = 46f
                pose.headRot = -4f; pose.lookY = -0.45f
                pose.mouthSmile = 0.85f; pose.blush = 0.85f; pose.eyesHappy = 0.25f
            }
        }
    }

    fun drawHeldProp(
        canvas: Canvas,
        kind: VisitKind,
        rig: MonkeyRig,
        progress: Float,
        t: Float,
        density: Float,
        answer: Int = -1,
    ) {
        val fade = if (kind.isProposal) (progress * 8f).coerceIn(0f, 1f) * ((1f - progress) * 6f).coerceIn(0f, 1f)
            else ((1f - progress) * 4f).coerceIn(0f, 1f) * (progress * 8f).coerceIn(0f, 1f)
        if (fade <= 0.01f) return
        rig.handPoint(left = false, hand)
        val hx = hand[0]
        val hy = hand[1]
        if (kind.isProposal) {
            when {
                answer == 2 -> Unit
                answer == 1 -> drawRose(canvas, hx, hy, density, fade)   // gives the flower anyway
                kind == VisitKind.PROPOSE_RING -> drawRingBox(canvas, hx, hy, progress, t, density, fade)
                kind == VisitKind.PROPOSE_ROSE -> drawRose(canvas, hx, hy, density, fade)
                kind == VisitKind.PROPOSE_BOUQUET -> drawBouquet(canvas, hx, hy, density, fade)
                kind == VisitKind.PROPOSE_FIREWORKS -> drawSparkler(canvas, hx, hy, t, density, fade)
                kind == VisitKind.PROPOSE_BALLOON -> drawBalloonString(canvas, hx, hy, t, density, fade)
            }
            return
        }
        when (kind) {
            VisitKind.CAKE -> drawCake(canvas, hx - 12f * density, hy - 6f * density, t, density, fade)
            VisitKind.FLOWER_SHOWER -> drawHandFlowers(canvas, hx, hy, t, density, fade)
            VisitKind.FIREWORKS -> drawSparkler(canvas, hx, hy, t, density, fade)
            else -> Unit
        }
    }

    private fun drawCake(c: Canvas, cx: Float, cy: Float, t: Float, d: Float, fade: Float) {
        val a = (255 * fade).toInt()
        val bob = 2f * d * sin(t * 4.2f)
        val y = cy + bob
        // Golden plate
        fill.color = Color.argb(a, 0xF5, 0xC8, 0x5B)
        rect.set(cx - 26f * d, y + 6f * d, cx + 26f * d, y + 13f * d)
        c.drawOval(rect, fill)
        // Cake sponge body
        fill.color = Color.argb(a, 0xFF, 0xE0, 0xB2)
        rect.set(cx - 20f * d, y - 14f * d, cx + 20f * d, y + 9f * d)
        c.drawRoundRect(rect, 5f * d, 5f * d, fill)
        // Strawberry cream stripe
        fill.color = Color.argb(a, 0xFF, 0x8A, 0xA8)
        c.drawRect(cx - 20f * d, y - 3f * d, cx + 20f * d, y + 1.5f * d, fill)
        // Top pink frosting + drips
        fill.color = Color.argb(a, 0xFF, 0x6F, 0x91)
        rect.set(cx - 21f * d, y - 17f * d, cx + 21f * d, y - 9f * d)
        c.drawRoundRect(rect, 6f * d, 6f * d, fill)
        for (i in -2..2) {
            val dx = cx + i * 7.5f * d
            val drop = (3f + (abs(i) % 2) * 3f) * d
            c.drawCircle(dx, y - 9f * d + drop * 0.5f, 3.2f * d, fill)
        }
        // Three candles + warm flickering flames
        val candleColors = intArrayOf(0xFF4FC3F7.toInt(), 0xFFFFD54F.toInt(), 0xFFBA68C8.toInt())
        for (i in -1..1) {
            val kx = cx + i * 9f * d
            fill.color = candleColors[i + 1]
            fill.alpha = a
            rect.set(kx - 2f * d, y - 28f * d, kx + 2f * d, y - 16f * d)
            c.drawRoundRect(rect, 1f * d, 1f * d, fill)
            val flick = sin(t * 18f + i * 2.1f) * 1.4f * d
            val glowR = (7f + 1.5f * sin(t * 14f + i)) * d
            fill.color = Color.argb((85 * fade).toInt(), 0xFF, 0xD5, 0x4F)
            c.drawCircle(kx + flick * 0.4f, y - 32f * d, glowR, fill)
            fill.color = Color.argb(a, 0xFF, 0x98, 0x00)
            path.reset()
            path.moveTo(kx, y - 28f * d)
            path.quadTo(kx - 3.5f * d, y - 32f * d, kx + flick, y - 37f * d)
            path.quadTo(kx + 3.5f * d, y - 32f * d, kx, y - 28f * d)
            path.close()
            c.drawPath(path, fill)
            fill.color = Color.argb(a, 0xFF, 0xF5, 0x9D)
            c.drawCircle(kx + flick * 0.3f, y - 31.5f * d, 1.8f * d, fill)
        }
    }

    /** Red velvet ring box; the lid opens and the diamond sparkles. */
    private fun drawRingBox(c: Canvas, cx: Float, cy: Float, progress: Float, t: Float, d: Float, fade: Float) {
        val a = (255 * fade).toInt()
        val bx = cx - 9f * d; val by = cy - 8f * d
        fill.color = Color.argb(a, 0xB7, 0x1C, 0x1C)
        rect.set(bx, by, bx + 18f * d, by + 11f * d); c.drawRoundRect(rect, 2.5f * d, 2.5f * d, fill)
        fill.color = Color.argb(a, 0x7F, 0x00, 0x00)
        rect.set(bx + 2f * d, by + 1f * d, bx + 16f * d, by + 4f * d); c.drawRoundRect(rect, 1.5f * d, 1.5f * d, fill)
        // lid swings open over the first part of the reveal
        val open = (progress / 0.18f).coerceIn(0f, 1f)
        c.save(); c.rotate(-105f * open, bx, by)
        fill.color = Color.argb(a, 0xC6, 0x28, 0x28)
        rect.set(bx, by - 8f * d, bx + 18f * d, by); c.drawRoundRect(rect, 3f * d, 3f * d, fill)
        c.restore()
        if (open < 0.4f) return
        val ra = (a * ((open - 0.4f) / 0.6f)).toInt()
        val rx = bx + 9f * d; val ry = by - 3f * d
        stroke.color = Color.argb(ra, 0xFF, 0xC1, 0x07); stroke.strokeWidth = 2.2f * d
        c.drawCircle(rx, ry, 4.2f * d, stroke)
        path.reset()
        path.moveTo(rx, ry - 11f * d); path.lineTo(rx + 3.6f * d, ry - 7.4f * d); path.lineTo(rx, ry - 4f * d); path.lineTo(rx - 3.6f * d, ry - 7.4f * d); path.close()
        fill.color = Color.argb(ra, 0xE1, 0xF5, 0xFE); c.drawPath(path, fill)
        stroke.color = Color.argb(ra, 0xFF, 0xFF, 0xFF); stroke.strokeWidth = 1.4f * d
        val tw = 0.5f + 0.5f * sin(t * 9f)
        for (i in 0 until 4) {
            val ang = i * (PI.toFloat() / 2f) + PI.toFloat() / 4f
            val len = (5f + 4f * tw) * d
            c.drawLine(rx + cos(ang) * 4f * d, ry - 8f * d + sin(ang) * 4f * d, rx + cos(ang) * len, ry - 8f * d + sin(ang) * len, stroke)
        }
    }

    /** One long-stem red rose held up. */
    private fun drawRose(c: Canvas, cx: Float, cy: Float, d: Float, fade: Float) {
        val a = (255 * fade).toInt()
        stroke.color = Color.argb(a, 0x2E, 0x7D, 0x32); stroke.strokeWidth = 2.2f * d
        c.drawLine(cx, cy + 10f * d, cx + 3f * d, cy - 20f * d, stroke)
        fill.color = Color.argb(a, 0x43, 0xA0, 0x47)
        rect.set(cx - 7f * d, cy - 8f * d, cx + 1f * d, cy - 3f * d); c.drawOval(rect, fill)
        fill.color = Color.argb(a, 0xC6, 0x28, 0x28); c.drawCircle(cx + 3f * d, cy - 25f * d, 7f * d, fill)
        fill.color = Color.argb(a, 0xE5, 0x39, 0x35); c.drawCircle(cx + 1.5f * d, cy - 26.5f * d, 4.6f * d, fill)
        stroke.color = Color.argb(a, 0x8E, 0x00, 0x00); stroke.strokeWidth = 1.2f * d
        rect.set(cx - 0.5f * d, cy - 29f * d, cx + 6.5f * d, cy - 22f * d); c.drawArc(rect, 200f, 250f, false, stroke)
    }

    /** A small wrapped bouquet of mixed flowers. */
    private fun drawBouquet(c: Canvas, cx: Float, cy: Float, d: Float, fade: Float) {
        val a = (255 * fade).toInt()
        val colors = bouquetColors; val offs = bouquetOffsets
        for (i in 0 until 5) {
            fill.color = colors[i]; fill.alpha = a
            c.drawCircle(cx + offs[i * 2] * d, cy + offs[i * 2 + 1] * d, 5.5f * d, fill)
            fill.color = Color.argb(a, 0xFF, 0xEB, 0x3B)
            c.drawCircle(cx + offs[i * 2] * d, cy + offs[i * 2 + 1] * d, 1.6f * d, fill)
        }
        path.reset()
        path.moveTo(cx - 13f * d, cy - 12f * d); path.lineTo(cx + 13f * d, cy - 12f * d); path.lineTo(cx + 2f * d, cy + 12f * d); path.lineTo(cx - 2f * d, cy + 12f * d); path.close()
        fill.color = Color.argb(a, 0xF8, 0xBB, 0xD0); c.drawPath(path, fill)
        stroke.color = Color.argb(a, 0xEC, 0x40, 0x7A); stroke.strokeWidth = 1.6f * d
        c.drawLine(cx - 5f * d, cy + 2f * d, cx + 5f * d, cy + 2f * d, stroke)
    }

    /** String up to a heart balloon, with the ring tied just under it. */
    private fun drawBalloonString(c: Canvas, cx: Float, cy: Float, t: Float, d: Float, fade: Float) {
        val a = (255 * fade).toInt()
        val sway = 4f * sin(t * 2f) * d
        val topX = cx + sway; val topY = cy - 62f * d
        stroke.color = Color.argb(a, 0xEE, 0xEE, 0xEE); stroke.strokeWidth = 1.2f * d
        c.drawLine(cx, cy, topX, topY, stroke)
        stroke.color = Color.argb(a, 0xFF, 0xC1, 0x07); stroke.strokeWidth = 1.8f * d
        c.drawCircle(cx + sway * 0.5f, cy - 30f * d, 3.4f * d, stroke)
        drawHeartShape(c, topX, topY - 12f * d, 15f * d, Color.argb(a, 0xE5, 0x1C, 0x3A))
        fill.color = Color.argb((a * 0.5f).toInt(), 0xFF, 0xFF, 0xFF)
        c.drawCircle(topX - 5f * d, topY - 18f * d, 2.6f * d, fill)
    }

    fun drawHeartShape(c: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        path.reset()
        path.moveTo(cx, cy + size * 0.85f)
        path.cubicTo(cx - size * 1.25f, cy, cx - size * 0.65f, cy - size * 0.95f, cx, cy - size * 0.35f)
        path.cubicTo(cx + size * 0.65f, cy - size * 0.95f, cx + size * 1.25f, cy, cx, cy + size * 0.85f)
        path.close()
        fill.color = color
        c.drawPath(path, fill)
    }

    private fun drawHandFlowers(c: Canvas, cx: Float, cy: Float, t: Float, d: Float, fade: Float) {
        val colors = intArrayOf(0xFFFF6B9D.toInt(), 0xFFFFB74D.toInt(), 0xFFFFF176.toInt(), 0xFFF48FB1.toInt())
        for (i in 0 until 6) {
            val phase = (t * 0.9f + i * 0.17f) % 1f
            val px = cx + sin(t * 4f + i * 1.4f) * (10f + phase * 18f) * d
            val py = cy - phase * 36f * d
            fill.color = colors[i % colors.size]
            fill.alpha = ((1f - phase) * 235 * fade).toInt()
            c.save()
            c.translate(px, py)
            c.rotate(t * 80f + i * 60f)
            rect.set(-4.5f * d, -2.5f * d, 4.5f * d, 2.5f * d)
            c.drawOval(rect, fill)
            c.restore()
        }
    }

    private fun drawSparkler(c: Canvas, cx: Float, cy: Float, t: Float, d: Float, fade: Float) {
        val a = (255 * fade).toInt()
        val tipX = cx - 10f * d
        val tipY = cy - 22f * d
        stroke.color = Color.argb(a, 0x8D, 0x6E, 0x63)
        stroke.strokeWidth = 2.4f * d
        c.drawLine(cx, cy + 2f * d, tipX, tipY, stroke)
        // Sparkler glow & crackling star rays
        fill.color = Color.argb((120 * fade).toInt(), 0xFF, 0xE0, 0x82)
        c.drawCircle(tipX, tipY, (10f + 3f * sin(t * 25f)) * d, fill)
        stroke.color = Color.argb(a, 0xFF, 0xF8, 0xE1)
        stroke.strokeWidth = 1.8f * d
        for (i in 0 until 8) {
            val ang = i * (PI.toFloat() / 4f) + t * 5f
            val len = (7f + ((i * 5 + (t * 20).toInt()) % 7)) * d
            c.drawLine(tipX, tipY, tipX + cos(ang) * len, tipY + sin(ang) * len, stroke)
        }
        fill.color = Color.argb(a, 0xFF, 0xFF, 0xFF)
        c.drawCircle(tipX, tipY, 3f * d, fill)
    }
}

/**
 * Full-screen procedural effect renderer drawn in a separate touch-transparent window
 * (FLAG_NOT_TOUCHABLE + OverlayPassThrough alpha <= 0.8f).
 */
internal class VisitFullScreenEffects(private val kind: VisitKind, characterId: String) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val rect = RectF()
    private val seed = (characterId.hashCode() * 31 + kind.wire.hashCode()) or 7
    private val powerHue = (characterId.hashCode().ushr(1) % 360).toFloat()

    // Precomputed deterministic particle tables (zero allocations in draw)
    private val flowerCount = 48
    private val flowerX = FloatArray(flowerCount)
    private val flowerY0 = FloatArray(flowerCount)
    private val flowerSpeed = FloatArray(flowerCount)
    private val flowerSize = FloatArray(flowerCount)
    private val flowerSway = FloatArray(flowerCount)
    private val flowerSpin = FloatArray(flowerCount)
    private val flowerType = IntArray(flowerCount)
    private val flowerColor = IntArray(flowerCount)

    private val confettiCount = 42
    private val confX = FloatArray(confettiCount)
    private val confY0 = FloatArray(confettiCount)
    private val confSpeed = FloatArray(confettiCount)
    private val confSpin = FloatArray(confettiCount)
    private val confColor = IntArray(confettiCount)

    private val fwCount = 7
    private val fwX = FloatArray(fwCount)
    private val fwY = FloatArray(fwCount)
    private val fwStart = FloatArray(fwCount)
    private val fwColorA = IntArray(fwCount)
    private val fwColorB = IntArray(fwCount)
    private val fwSparks = IntArray(fwCount)

    init {
        val rnd = Random(seed)
        val flowerPalette = intArrayOf(
            0xFFFF5C8A.toInt(), // rose pink
            0xFFFF85A1.toInt(), // cherry blossom
            0xFFFFB703.toInt(), // marigold gold
            0xFFFFF8E7.toInt(), // jasmine white
            0xFFE63946.toInt(), // deep rose
            0xFFFFC8DD.toInt(), // soft blush
        )
        for (i in 0 until flowerCount) {
            flowerX[i] = rnd.nextFloat()
            flowerY0[i] = -0.05f - rnd.nextFloat() * 0.85f
            flowerSpeed[i] = 0.72f + rnd.nextFloat() * 0.65f
            flowerSize[i] = 7.5f + rnd.nextFloat() * 9.5f
            flowerSway[i] = 0.8f + rnd.nextFloat() * 1.8f
            flowerSpin[i] = (if (i % 2 == 0) 1f else -1f) * (35f + rnd.nextFloat() * 75f)
            flowerType[i] = i % 3 // 0 = 5-petal blossom, 1 = rose swirl, 2 = single petal
            flowerColor[i] = flowerPalette[i % flowerPalette.size]
        }

        val cakePalette = intArrayOf(
            0xFFFF6B9D.toInt(), 0xFFFFD166.toInt(), 0xFF4CC9F0.toInt(),
            0xFFB5A0FF.toInt(), 0xFF06D6A0.toInt(), 0xFFFF9F1C.toInt(),
        )
        for (i in 0 until confettiCount) {
            confX[i] = rnd.nextFloat()
            confY0[i] = -0.05f - rnd.nextFloat() * 0.7f
            confSpeed[i] = 0.8f + rnd.nextFloat() * 0.75f
            confSpin[i] = (if (i % 2 == 0) 1f else -1f) * (80f + rnd.nextFloat() * 140f)
            confColor[i] = cakePalette[i % cakePalette.size]
        }

        val fwPairs = arrayOf(
            intArrayOf(0xFFFFD166.toInt(), 0xFFFF6B6B.toInt()),
            intArrayOf(0xFF4CC9F0.toInt(), 0xFFB5179E.toInt()),
            intArrayOf(0xFF06D6A0.toInt(), 0xFFFFE66D.toInt()),
            intArrayOf(0xFFFF85A1.toInt(), 0xFFFFFFFF.toInt()),
            intArrayOf(0xFF9B5DE5.toInt(), 0xFF00F5D4.toInt()),
            intArrayOf(0xFFFF9F1C.toInt(), 0xFFFF006E.toInt()),
            intArrayOf(0xFF3A86FF.toInt(), 0xFFFFBE0B.toInt()),
        )
        for (i in 0 until fwCount) {
            fwX[i] = 0.16f + (i % 3) * 0.32f + (rnd.nextFloat() - 0.5f) * 0.14f
            fwY[i] = 0.16f + rnd.nextFloat() * 0.34f
            fwStart[i] = i * 0.11f
            fwColorA[i] = fwPairs[i % fwPairs.size][0]
            fwColorB[i] = fwPairs[i % fwPairs.size][1]
            fwSparks[i] = 18 + (i % 3) * 4
        }
    }

    /** v10.82: "Yes!" was tapped at this reveal progress: hearts burst for the rest of the reveal. */
    var celebrateFrom = -1f

    fun draw(canvas: Canvas, width: Float, height: Float, progress: Float, density: Float) {
        if (width <= 0f || height <= 0f) return
        val p = progress.coerceIn(0f, 1f)
        if (kind.isProposal) {
            val env = (p * 6f).coerceIn(0f, 1f) * ((1f - p) * 6f).coerceIn(0f, 1f)
            if (env <= 0.005f) return
            drawProposal(canvas, width, height, p, env, density)
            if (celebrateFrom >= 0f) drawHeartBurst(canvas, width, height, ((p - celebrateFrom) / (1f - celebrateFrom).coerceAtLeast(0.05f)).coerceIn(0f, 1f), env, density)
            return
        }
        if (drawShared(canvas, width, height, p, density)) return
        val fadeIn = (p * 7f).coerceIn(0f, 1f)
        val fadeOut = ((1f - p) * 4.5f).coerceIn(0f, 1f)
        val env = fadeIn * fadeOut
        if (env <= 0.005f) return

        when (kind) {
            VisitKind.FLOWER_SHOWER -> drawFlowerShower(canvas, width, height, p, env, density)
            VisitKind.CAKE -> drawCakeCelebration(canvas, width, height, p, env, density)
            VisitKind.FIREWORKS -> drawFireworks(canvas, width, height, p, env, density)
            VisitKind.POWER -> drawPowerShow(canvas, width, height, p, env, density)
            VisitKind.CRACK -> drawScreenCrack(canvas, width, height, p, env, density)
            VisitKind.UNKNOWN -> drawSparkleFallback(canvas, width, height, p, env, density)
            // v11.0 kolam / fireflies / dragon fire: they run their own fade over the whole reveal
            else -> Unit
        }
    }

    /** v11.0 the shared character effects, drawn over the whole reveal (k = progress). */
    private fun drawShared(canvas: Canvas, w: Float, h: Float, p: Float, d: Float): Boolean {
        val t = p * VisitAskRules.REVEAL_MS / 1000f
        when (kind) {
            VisitKind.KOLAM -> com.combo.monkeycompanion.rig.RangoliFx.bloom(canvas, w, h, p, t, d, fill, stroke, path, rect)   // a different design each time
            VisitKind.FIREFLIES -> com.combo.monkeycompanion.rig.FireflyFx.swarm(canvas, w, h, p, t, d, fill)
            VisitKind.DRAGON_FIRE -> com.combo.monkeycompanion.rig.DragonFx.fireBreath(canvas, w, h, (p * 1.1f).coerceAtMost(1f), t, w * 0.1f, h * 0.62f, 1, d, fill, stroke, path)
            VisitKind.UFO_BEAM -> com.combo.monkeycompanion.rig.AlienFx.tractorBeam(canvas, w, h, p, t, w * 0.5f, h * 0.22f, d, true, fill, stroke, path, rect, drawTopSaucer = true)
            else -> return false
        }
        return true
    }

    private val sprayStroke = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { style = android.graphics.Paint.Style.STROKE }
    private val sprayPath = android.graphics.Path()

    private fun drawProposal(c: Canvas, w: Float, h: Float, p: Float, env: Float, d: Float) {
        // soft rosy evening tint
        fill.color = Color.argb((34 * env).toInt(), 0x88, 0x0E, 0x4F)
        c.drawRect(0f, 0f, w, h, fill)
        if (kind == VisitKind.PROPOSE_SPRAY_HEART) {   // v10.114 Zoe's spray-paint heart, painted on like a wall, with rising hearts
            val u = if (p < 0.72f) p / 0.72f else 1f + 0.4f * ((p - 0.72f) / 0.28f).coerceIn(0f, 1f)
            com.combo.monkeycompanion.rig.ZoeFx.wall(c, w, h, com.combo.monkeycompanion.rig.ZoeFx.PROPOSE, "", u, env, p * PROPOSAL_REVEAL_MS / 1000f, d, fill, sprayStroke, sprayPath)
            if (p > 0.72f) drawRisingHearts(c, w, h, p, env, d, count = 6, speed = 0.45f)
            return
        }
        if (kind == VisitKind.PROPOSE_NIGHT_HEART) {   // v10.113 Minmini's night-light heart (no rosy petals: it's night)
            com.combo.monkeycompanion.rig.FireflyFx.nightHeart(c, w, h, p, p * PROPOSAL_REVEAL_MS / 1000f, d, fill)
            return
        }
        if (kind == VisitKind.PROPOSE_FIREFLIES) {   // v11.0: fireflies gather into a glowing heart
            com.combo.monkeycompanion.rig.FireflyFx.heart(c, w, h, p, p * PROPOSAL_REVEAL_MS / 1000f, d, fill)
            drawRisingHearts(c, w, h, p, env, d, count = 6, speed = 0.45f)
            return
        }
        if (kind == VisitKind.PROPOSE_FIREWORKS) {
            drawFireworks(c, w, h, (p * 0.9f).coerceAtMost(1f), env, d)
            drawSparkHeart(c, w * 0.5f, h * 0.3f, kotlin.math.min(w, h) * 0.2f, ((p - 0.3f) / 0.25f).coerceIn(0f, 1f), env, d)
        }
        drawPetals(c, w, h, p, env, d)
        drawRisingHearts(c, w, h, p, env, d, count = 10, speed = 0.55f)
        if (kind == VisitKind.PROPOSE_BALLOON) {
            val rise = (p / 0.45f).coerceIn(0f, 1f)
            val ease = 1f - (1f - rise) * (1f - rise)
            val bx = w * 0.5f + 14f * d * sin(p * 9f)
            val by = h * 1.05f + (h * 0.32f - h * 1.05f) * ease
            val size = kotlin.math.min(w, h) * 0.13f
            stroke.color = Color.argb((230 * env).toInt(), 0xEE, 0xEE, 0xEE); stroke.strokeWidth = 1.6f * d
            c.drawLine(bx, by + size * 0.8f, bx - 6f * d, by + size * 2.6f, stroke)
            stroke.color = Color.argb((255 * env).toInt(), 0xFF, 0xC1, 0x07); stroke.strokeWidth = 3f * d
            c.drawCircle(bx - 6f * d, by + size * 2.6f + 7f * d, 7f * d, stroke)
            fill.color = Color.argb((255 * env).toInt(), 0xE1, 0xF5, 0xFE)
            c.drawCircle(bx - 6f * d, by + size * 2.6f - 2f * d, 4f * d, fill)
            VisitGiftProps.drawHeartShape(c, bx, by, size, Color.argb((245 * env).toInt(), 0xE5, 0x1C, 0x3A))
            fill.color = Color.argb((110 * env).toInt(), 0xFF, 0xFF, 0xFF)
            c.drawCircle(bx - size * 0.35f, by - size * 0.3f, size * 0.16f, fill)
        }
    }

    /** Rose petals drifting down (the flower table, petals only, rose colours). */
    private fun drawPetals(c: Canvas, w: Float, h: Float, p: Float, env: Float, d: Float) {
        val n = if (kind == VisitKind.PROPOSE_FIREWORKS) flowerCount / 2 else flowerCount
        for (i in 0 until n) {
            val y = (flowerY0[i] + p * flowerSpeed[i] * 1.2f) * h
            if (y < -20f * d || y > h + 20f * d) continue
            val x = flowerX[i] * w + sin(p * 8f * flowerSway[i] + i) * 18f * d
            fill.color = if (i % 3 == 0) 0xFFFF8FAB.toInt() else if (i % 3 == 1) 0xFFE53950.toInt() else 0xFFC2185B.toInt()
            fill.alpha = (225 * env).toInt()
            c.save(); c.translate(x, y); c.rotate(p * flowerSpin[i] * 4f)
            val s = flowerSize[i] * 0.75f * d
            rect.set(-s, -s * 0.55f, s, s * 0.55f); c.drawOval(rect, fill)
            c.restore()
        }
    }

    private fun drawRisingHearts(c: Canvas, w: Float, h: Float, p: Float, env: Float, d: Float, count: Int, speed: Float) {
        for (i in 0 until count) {
            val k = ((p * speed * 2f + confY0[i % confettiCount] * -1f + i * 0.13f) % 1f)
            val x = confX[i % confettiCount] * w + sin(k * 9f + i) * 14f * d
            val y = h * (1.05f - k * 1.1f)
            val a = (sin(k * PI.toFloat()) * 210 * env).toInt().coerceIn(0, 255)
            VisitGiftProps.drawHeartShape(c, x, y, (7f + (i % 3) * 3f) * d,
                Color.argb(a, 0xFF, if (i % 2 == 0) 0x4D else 0x80, if (i % 2 == 0) 0x6D else 0xAB))
        }
    }

    /** A big heart drawn by sparks (the fireworks proposal). */
    private fun drawSparkHeart(c: Canvas, cx: Float, cy: Float, size: Float, grow: Float, env: Float, d: Float) {
        if (grow <= 0f) return
        val n = 46
        for (i in 0 until n) {
            val th = i * (2f * PI.toFloat() / n)
            val hx = 16f * sin(th) * sin(th) * sin(th)
            val hy = -(13f * cos(th) - 5f * cos(2f * th) - 2f * cos(3f * th) - cos(4f * th))
            val x = cx + hx / 17f * size * grow
            val y = cy + hy / 17f * size * grow
            fill.color = if (i % 2 == 0) 0xFFFF4D6D.toInt() else 0xFFFFD6E0.toInt()
            fill.alpha = (255 * env).toInt()
            c.drawCircle(x, y, 3.2f * d, fill)
        }
    }

    /** "Yes!": a burst of hearts and confetti from the bottom. */
    private fun drawHeartBurst(c: Canvas, w: Float, h: Float, k: Float, env: Float, d: Float) {
        for (i in 0 until 26) {
            val ang = -PI.toFloat() / 2f + (i - 13) * 0.09f
            val dist = (0.25f + (i % 5) * 0.12f) * h * (1f - (1f - k) * (1f - k))
            val x = w * 0.5f + cos(ang) * dist * 0.9f
            val y = h * 0.95f + sin(ang) * dist + k * k * 60f * d
            val a = ((1f - k) * 1.4f).coerceIn(0f, 1f) * env
            VisitGiftProps.drawHeartShape(c, x, y, (8f + (i % 4) * 3f) * d, Color.argb((240 * a).toInt(), 0xFF, 0x2E + (i % 3) * 30, 0x63))
        }
        for (i in 0 until confettiCount) {
            val y = (confY0[i] + k * confSpeed[i]) * h
            if (y < 0f || y > h) continue
            fill.color = confColor[i]; fill.alpha = (220 * env).toInt()
            c.save(); c.translate(confX[i] * w, y); c.rotate(k * confSpin[i] * 3f)
            rect.set(-4f * d, -2f * d, 4f * d, 2f * d); c.drawRect(rect, fill); c.restore()
        }
    }

    private fun drawFlowerShower(c: Canvas, w: Float, h: Float, p: Float, env: Float, d: Float) {
        // Soft warm rosy top glow
        fill.color = Color.argb((26 * env).toInt(), 0xFF, 0xB3, 0xC6)
        c.drawRect(0f, 0f, w, h * 0.22f, fill)

        val t = p * 5.0f
        for (i in 0 until flowerCount) {
            val yFrac = flowerY0[i] + p * flowerSpeed[i] * 1.65f
            if (yFrac < -0.08f || yFrac > 1.08f) continue
            val x = (flowerX[i] * w + sin(t * flowerSway[i] + i) * 28f * d).coerceIn(-30f * d, w + 30f * d)
            val y = yFrac * h
            val r = flowerSize[i] * d
            val edgeAlpha = (1f - abs(yFrac - 0.5f).coerceAtMost(0.5f) * 0.4f) * env
            val a = (235 * edgeAlpha).toInt().coerceIn(0, 255)
            c.save()
            c.translate(x, y)
            c.rotate(t * flowerSpin[i] + i * 31f)
            when (flowerType[i]) {
                0 -> {
                    // 5-petal cherry / jasmine blossom
                    fill.color = flowerColor[i]
                    fill.alpha = a
                    for (petal in 0 until 5) {
                        val ang = petal * (2f * PI.toFloat() / 5f)
                        c.save()
                        c.rotate(ang * 57.2958f)
                        rect.set(-r * 0.34f, -r * 0.95f, r * 0.34f, -r * 0.1f)
                        c.drawOval(rect, fill)
                        c.restore()
                    }
                    fill.color = Color.argb(a, 0xFF, 0xD5, 0x4F)
                    c.drawCircle(0f, 0f, r * 0.28f, fill)
                }
                1 -> {
                    // Layered rose / marigold bloom
                    fill.color = flowerColor[i]
                    fill.alpha = a
                    c.drawCircle(0f, 0f, r * 0.72f, fill)
                    fill.color = Color.argb((a * 0.65f).toInt(), 0xFF, 0xFF, 0xFF)
                    c.drawCircle(-r * 0.18f, -r * 0.16f, r * 0.32f, fill)
                    fill.color = flowerColor[i]
                    fill.alpha = a
                    c.drawCircle(r * 0.08f, r * 0.08f, r * 0.28f, fill)
                }
                else -> {
                    // Graceful fluttering rose petal
                    fill.color = flowerColor[i]
                    fill.alpha = a
                    rect.set(-r * 0.65f, -r * 0.38f, r * 0.65f, r * 0.38f)
                    c.drawOval(rect, fill)
                }
            }
            c.restore()
        }
    }

    private fun drawCakeCelebration(c: Canvas, w: Float, h: Float, p: Float, env: Float, d: Float) {
        val t = p * 5.0f
        // Warm golden festive framing along top
        fill.color = Color.argb((28 * env).toInt(), 0xFF, 0xD5, 0x4F)
        c.drawRect(0f, 0f, w, h * 0.18f, fill)

        // 8 pastel balloons floating gently upward along left & right sides
        val balloonColors = intArrayOf(
            0xFFFF6B9D.toInt(), 0xFF4CC9F0.toInt(), 0xFFFFD166.toInt(), 0xFFB5A0FF.toInt(),
            0xFF06D6A0.toInt(), 0xFFFF9F1C.toInt(), 0xFFFF85A1.toInt(), 0xFF72EFDD.toInt(),
        )
        for (i in 0 until 8) {
            val leftSide = i % 2 == 0
            val bx = (if (leftSide) 0.09f + (i / 2) * 0.055f else 0.91f - (i / 2) * 0.055f) * w + sin(t * 2.2f + i) * 10f * d
            val by = h * (1.12f - p * (1.18f + (i % 3) * 0.15f))
            if (by < -60f * d || by > h + 60f * d) continue
            val rx = (18f + (i % 3) * 3f) * d
            val ry = rx * 1.24f
            val a = (220 * env).toInt()
            // String
            stroke.color = Color.argb((150 * env).toInt(), 0xE0, 0xE0, 0xE0)
            stroke.strokeWidth = 1.4f * d
            path.reset()
            path.moveTo(bx, by + ry)
            path.quadTo(bx + sin(t * 4f + i) * 8f * d, by + ry + 18f * d, bx, by + ry + 36f * d)
            c.drawPath(path, stroke)
            // Balloon oval + highlight
            fill.color = balloonColors[i]
            fill.alpha = a
            rect.set(bx - rx, by - ry, bx + rx, by + ry)
            c.drawOval(rect, fill)
            fill.color = Color.argb((a * 0.45f).toInt(), 0xFF, 0xFF, 0xFF)
            c.drawCircle(bx - rx * 0.3f, by - ry * 0.3f, rx * 0.24f, fill)
        }

        // Tumbling confetti ribbons
        for (i in 0 until confettiCount) {
            val yFrac = confY0[i] + p * confSpeed[i] * 1.55f
            if (yFrac < -0.05f || yFrac > 1.05f) continue
            val x = confX[i] * w + sin(t * 3.1f + i) * 20f * d
            val y = yFrac * h
            val rw = (4.5f + (i % 3) * 1.6f) * d
            val rh = rw * 0.55f
            fill.color = confColor[i]
            fill.alpha = (230 * env).toInt()
            c.save()
            c.translate(x, y)
            c.rotate(t * confSpin[i] + i * 23f)
            c.drawRect(-rw, -rh, rw, rh, fill)
            c.restore()
        }

        // Twinkling golden sparkles
        for (i in 0 until 14) {
            val pulse = 0.4f + 0.6f * abs(sin(t * 4.5f + i * 1.1f))
            val sx = ((i * 0.173f + 0.08f) % 0.88f + 0.06f) * w
            val sy = ((i * 0.229f + 0.12f) % 0.72f + 0.08f) * h
            drawFourPointStar(c, sx, sy, (6f + (i % 3) * 2.5f) * d * pulse, Color.argb((220 * env * pulse).toInt(), 0xFF, 0xEE, 0x58))
        }
    }

    private fun drawFireworks(c: Canvas, w: Float, h: Float, p: Float, env: Float, d: Float) {
        // Subtle twilight tint so bright firework sparks pop clearly over any wallpaper
        fill.color = Color.argb((42 * env).toInt(), 0x0B, 0x10, 0x26)
        c.drawRect(0f, 0f, w, h, fill)

        val burstDur = 0.34f
        for (b in 0 until fwCount) {
            val local = (p - fwStart[b]) / burstDur
            if (local <= 0f || local >= 1.15f) continue
            val cx = fwX[b] * w
            val cy = fwY[b] * h
            // Launch comet phase (0..0.22)
            if (local < 0.22f) {
                val k = local / 0.22f
                val startY = h * 0.92f
                val ry = startY + (cy - startY) * k
                stroke.color = Color.argb((210 * env).toInt(), 0xFF, 0xF3, 0xC4)
                stroke.strokeWidth = 2.6f * d
                c.drawLine(cx, ry, cx, (ry + 36f * d).coerceAtMost(h), stroke)
                fill.color = Color.argb((255 * env).toInt(), 0xFF, 0xFF, 0xFF)
                c.drawCircle(cx, ry, 3.2f * d, fill)
                continue
            }
            // Explosion phase (0.22..1.15)
            val exp = ((local - 0.22f) / 0.93f).coerceIn(0f, 1f)
            val ease = 1f - (1f - exp) * (1f - exp)
            val alpha = ((1f - exp) * 1.25f).coerceIn(0f, 1f) * env
            val maxR = min(w, h) * (0.16f + (b % 3) * 0.035f)
            val gravity = exp * exp * 52f * d

            // Burst flash halo
            if (exp < 0.28f) {
                val fa = ((1f - exp / 0.28f) * 110 * env).toInt()
                fill.color = fwColorA[b]
                fill.alpha = fa
                c.drawCircle(cx, cy, maxR * 0.42f * (0.4f + exp * 2f), fill)
            }

            // Outer ring of sparkling trails
            val n = fwSparks[b]
            stroke.strokeWidth = (2.4f * (1f - exp * 0.55f)) * d
            for (i in 0 until n) {
                val ang = i * (2f * PI.toFloat() / n) + b * 0.37f
                val radius = maxR * ease * (0.82f + (i % 3) * 0.1f)
                val tailR = (radius - 16f * d * (1f - exp * 0.5f)).coerceAtLeast(0f)
                val sx = cx + cos(ang) * radius
                val sy = cy + sin(ang) * radius + gravity
                val tx = cx + cos(ang) * tailR
                val ty = cy + sin(ang) * tailR + gravity * 0.72f
                val col = if (i % 2 == 0) fwColorA[b] else fwColorB[b]
                stroke.color = col
                stroke.alpha = (235 * alpha).toInt()
                c.drawLine(tx, ty, sx, sy, stroke)
                fill.color = Color.argb((250 * alpha).toInt(), 0xFF, 0xFF, 0xFF)
                c.drawCircle(sx, sy, (2.2f * (1f - exp * 0.4f)) * d, fill)
            }

            // Inner ring of counter-colored dots
            val innerN = n / 2
            for (i in 0 until innerN) {
                val ang = i * (2f * PI.toFloat() / innerN) + 0.2f
                val r2 = maxR * 0.54f * ease
                val sx = cx + cos(ang) * r2
                val sy = cy + sin(ang) * r2 + gravity * 0.8f
                fill.color = fwColorB[b]
                fill.alpha = (225 * alpha).toInt()
                c.drawCircle(sx, sy, 2.8f * d * (1f - exp * 0.35f), fill)
            }
        }
    }

    private fun drawPowerShow(c: Canvas, w: Float, h: Float, p: Float, env: Float, d: Float) {
        val cx = w * 0.5f
        val cy = h * 0.52f
        val maxR = min(w, h) * 0.62f
        val baseColor = Color.HSVToColor(floatArrayOf(powerHue, 0.75f, 1f))
        val accentColor = Color.HSVToColor(floatArrayOf((powerHue + 45f) % 360f, 0.65f, 1f))

        // Expanding energy shockwaves
        for (ring in 0 until 4) {
            val phase = (p * 2.4f + ring * 0.25f) % 1f
            val r = maxR * (0.12f + phase * 0.92f)
            stroke.color = if (ring % 2 == 0) baseColor else accentColor
            stroke.alpha = ((1f - phase) * 210 * env).toInt()
            stroke.strokeWidth = (5f * (1f - phase * 0.5f)) * d
            c.drawCircle(cx, cy, r, stroke)
        }
        // Streaking radial energy orbs
        for (i in 0 until 24) {
            val phase = (p * 2.1f + i * 0.083f) % 1f
            val ang = i * 2.399f + p * 3.2f
            val r = maxR * (0.1f + phase * 0.9f)
            val px = cx + cos(ang) * r
            val py = cy + sin(ang) * r
            fill.color = if (i % 2 == 0) baseColor else Color.WHITE
            fill.alpha = ((1f - phase) * 235 * env).toInt()
            c.drawCircle(px, py, (3f + (i % 3) * 1.6f) * d, fill)
        }
    }

    private fun drawScreenCrack(c: Canvas, w: Float, h: Float, p: Float, env: Float, d: Float) {
        // Quick white impact flash at the start
        if (p < 0.14f) {
            fill.color = Color.argb(((1f - p / 0.14f) * 140).toInt(), 0xFF, 0xFF, 0xFF)
            c.drawRect(0f, 0f, w, h, fill)
        }
        val grow = (p / 0.18f).coerceIn(0f, 1f)
        val cx = w * 0.52f
        val cy = h * 0.46f
        val maxL = min(w, h) * 0.52f
        val rays = 11
        for (pass in 0..1) {
            stroke.color = if (pass == 0) Color.argb((170 * env).toInt(), 0x1E, 0x1E, 0x24) else Color.argb((235 * env).toInt(), 0xFF, 0xFF, 0xFF)
            stroke.strokeWidth = if (pass == 0) 3.4f * d else 1.5f * d
            val rnd = Random(seed)
            for (i in 0 until rays) {
                var ang = (i / rays.toFloat()) * 2f * PI.toFloat() + (rnd.nextFloat() - 0.5f) * 0.42f
                var px = cx
                var py = cy
                val len = maxL * (0.45f + 0.55f * rnd.nextFloat()) * grow
                path.reset()
                path.moveTo(px, py)
                for (seg in 1..6) {
                    ang += (rnd.nextFloat() - 0.5f) * 0.55f
                    px += cos(ang) * (len / 6f)
                    py += sin(ang) * (len / 6f)
                    path.lineTo(px, py)
                }
                c.drawPath(path, stroke)
            }
            for (ring in 1..2) {
                val rr = maxL * 0.16f * ring * grow
                path.reset()
                for (i in 0..rays) {
                    val ang = (i % rays / rays.toFloat()) * 2f * PI.toFloat()
                    val jitter = 0.85f + 0.28f * ((i * 7 + ring * 3) % 5) / 5f
                    val px = cx + cos(ang) * rr * jitter
                    val py = cy + sin(ang) * rr * jitter
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                c.drawPath(path, stroke)
            }
        }
        fill.color = Color.argb((110 * env).toInt(), 0xFF, 0xFF, 0xFF)
        c.drawCircle(cx, cy, 10f * d * grow, fill)
    }

    /** Shimmering sparkle shower played as a graceful fallback for future effects not yet in this app version. */
    private fun drawSparkleFallback(c: Canvas, w: Float, h: Float, p: Float, env: Float, d: Float) {
        val count = 28
        for (i in 0 until count) {
            val idx = i % confettiCount
            val phase = (p * (0.85f + confSpeed[idx] * 0.45f) + (i * 0.073f)) % 1f
            val x = confX[idx] * w + sin(p * 6f + i * 1.3f) * 16f * d
            val y = h * (0.95f - phase * 0.9f)
            val twinkle = 0.45f + 0.55f * abs(sin(p * 14f + i * 1.7f))
            val alpha = (sin(phase * PI.toFloat()) * twinkle * 245 * env).toInt().coerceIn(0, 255)
            val color = if (i % 3 == 0) Color.argb(alpha, 0xFF, 0xE0, 0x82)
                else if (i % 3 == 1) Color.argb(alpha, 0xFF, 0xFF, 0xFF)
                else Color.argb(alpha, 0xB3, 0xE5, 0xFC)
            val starR = (5.5f + (i % 4) * 2.4f) * d * (0.7f + 0.35f * twinkle)
            drawFourPointStar(c, x, y, starR, color)
        }
    }

    private fun drawFourPointStar(c: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        fill.color = color
        val inner = r * 0.28f
        path.reset()
        path.moveTo(cx, cy - r)
        path.lineTo(cx + inner, cy - inner)
        path.lineTo(cx + r, cy)
        path.lineTo(cx + inner, cy + inner)
        path.lineTo(cx, cy + r)
        path.lineTo(cx - inner, cy + inner)
        path.lineTo(cx - r, cy)
        path.lineTo(cx - inner, cy - inner)
        path.close()
        c.drawPath(path, fill)
    }
}

/** Transparent full-screen view that draws [VisitFullScreenEffects] at the current reveal progress. */
internal class VisitFullScreenFxView(
    context: Context,
    message: VisitMessage,
) : View(context) {
    private val density = resources.displayMetrics.density
    private val fx = VisitFullScreenEffects(message.kind, message.character)
    /** v10.90.8: a ✨ Superpower plays the sender's real power here instead of the rings. */
    private val show = VisitPowerShow.of(message)?.also { sh ->
        // v10.121.3 Karuppu's thunder sounds on the friend's phone (and in Play's preview) as on the sender's
        sh.onThunder = { vol, rate -> runCatching { com.combo.monkeycompanion.audio.Sfx.play(context, com.combo.monkeycompanion.audio.Sfx.S.THUNDER, vol, rate) } }
    }
    /** v10.125 Billa & Chittu's cartoon show, sent as a Superpower. */
    private val cartoon = VisitCartoonShow.of(message)
    private val showMs = if (show != null || cartoon != null) VisitPowerShow.durationMs(message) ?: 0L else 0L
    private var progress = 0f

    fun updateProgress(value: Float) {
        progress = value.coerceIn(0f, 1f)
        invalidate()
    }

    /** v10.82: the friend said "Yes!" to a proposal. */
    fun celebrate() {
        if (fx.celebrateFrom < 0f) fx.celebrateFrom = progress
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (progress <= 0f) return
        if (cartoon != null) { cartoon.draw(canvas, width.toFloat(), height.toFloat(), (progress * showMs).toLong(), density); return }
        if (show != null) {
            show.draw(canvas, width.toFloat(), height.toFloat(), (progress * showMs).toLong(), density)
            return
        }
        fx.draw(canvas, width.toFloat(), height.toFloat(), progress, density)
    }
}
