package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.combo.monkeycompanion.character.Wear
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Karuppasamy (id "karuppu"), drawn with respect in the traditional look: dark skin, large calm eyes lined with kohl,
 * thick arched brows, a full upswept moustache, three white lines of holy ash across the forehead with a red kumkum
 * dot, a tall red turban crown with gold bands, a jewel and a pleated fan crest, big gold ear hoops, a gold chain and a
 * marigold garland over a bare chest, a red cloth across the shoulder, gold armlets, a black veshti to the ankles with
 * a red border and a red waist sash, silver anklets. The aruval rests upright in his left hand. A soft golden light
 * behind him (ksHalo), the right hand raised in blessing, palm out (ksBless), flower petals drifting down (ksPetals).
 */
class KaruppuRenderer : V1014BodyRenderer() {
    companion object {
        val SKIN = Color.rgb(0x4C, 0x36, 0x2C)
        val SKIN_SHADE = Color.rgb(0x2E, 0x1E, 0x18)
        val SKIN_LIGHT = Color.rgb(0x74, 0x54, 0x44)
        val PALM = Color.rgb(0x8A, 0x60, 0x4C)
        val HAIR = Color.rgb(0x0C, 0x08, 0x08)
        val HAIR_SHINE = Color.rgb(0x5A, 0x50, 0x56)
        val RED = Color.rgb(0xC0, 0x1A, 0x22)
        val RED_DARK = Color.rgb(0x86, 0x0E, 0x16)
        val RED_LIGHT = Color.rgb(0xE2, 0x40, 0x40)
        val BLACK = Color.rgb(0x1A, 0x16, 0x1A)
        val BLACK_LIGHT = Color.rgb(0x3A, 0x34, 0x3C)
        val GOLD = Color.rgb(0xF0, 0xBE, 0x30)
        val GOLD_DARK = Color.rgb(0xA8, 0x78, 0x10)
        val GOLD_LIGHT = Color.rgb(0xFF, 0xE6, 0x8C)
        val ASH = Color.rgb(0xF6, 0xF2, 0xEA)
        val KUMKUM = Color.rgb(0xE0, 0x10, 0x20)
        val MARIGOLD = Color.rgb(0xFF, 0x9A, 0x1A)
        val MARIGOLD_Y = Color.rgb(0xFF, 0xCC, 0x2A)
        val STEEL = Color.rgb(0xC8, 0xCE, 0xD8)
        val STEEL_DARK = Color.rgb(0x7E, 0x86, 0x94)
        val WOOD = Color.rgb(0x6A, 0x40, 0x22)
        val SILVER = Color.rgb(0xDC, 0xDC, 0xE4)
        const val HIP_JX = 8f
        const val THIGH = 14.6f
        const val SHIN = 14.6f
        const val ANKLE_Y = 25.6f
        const val HEAD_SCALE = 1.1f
        const val HEAD_DROP = 4f
    }
    override val skin = SKIN
    override val skinShade = SKIN_SHADE
    override val hair = HAIR
    override val headScale: Float = HEAD_SCALE
    override val headDrop: Float = HEAD_DROP
    override val glintEye: FloatArray? = null
    private val BOX = floatArrayOf(-54f, -118f, 54f, 6f)
    override val faceBox: FloatArray get() = BOX

    private val faceOval = Path().apply {
        moveTo(0f, -64f)
        cubicTo(17f, -64f, 26.5f, -53f, 26.5f, -38f)
        cubicTo(26.5f, -22f, 17f, -8f, 0f, -6f)
        cubicTo(-17f, -8f, -26.5f, -22f, -26.5f, -38f)
        cubicTo(-26.5f, -53f, -17f, -64f, 0f, -64f)
        close()
    }
    private val faceShader = RadialGradient(-5f, -44f, 40f, intArrayOf(SKIN_LIGHT, SKIN, SKIN_SHADE), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
    private val hipsInv = Matrix()
    private val pt = FloatArray(2)
    private val ankle = FloatArray(4)
    private val wrist = FloatArray(4)
    private val tmp2 = Path()

    override fun drawJets(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit

    private fun wristsNow(rig: MonkeyRig) {
        if (!rig.hips.invert(hipsInv)) return
        for ((i, m) in arrayOf(rig.armLFore, rig.armRFore).withIndex()) {
            pt[0] = 0f; pt[1] = rig.foreLen + 2.5f; m.mapPoints(pt); hipsInv.mapPoints(pt)
            wrist[i * 2] = pt[0]; wrist[i * 2 + 1] = pt[1]
        }
    }

    /** The soft golden light behind him: a round glow with gentle rays (prabhavali). */
    override fun drawBehind(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        pushBody(c, rig, p)
        val e = p.ksHalo.coerceIn(0f, 1f)
        if (e > 0.02f) {
            c.save(); c.concat(rig.hips)
            val cx = 0f; val cy = -82f
            val r = 74f + 10f * e
            fill.shader = RadialGradient(cx, cy, r * 1.5f, intArrayOf(Color.argb((170 * e).toInt(), 0xFF, 0xE6, 0x9A), Color.argb((70 * e).toInt(), 0xFF, 0xC8, 0x50), Color.argb(0, 0xFF, 0xB0, 0x30)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, r * 1.5f, fill); fill.shader = null
            stroke.shader = null; stroke.color = GOLD_LIGHT
            for (i in 0 until 24) {
                val a = i * 0.2618f + t * 0.05f
                val l = if (i % 2 == 0) 1f else 0.7f
                stroke.strokeWidth = if (i % 2 == 0) 2.2f else 1.4f; stroke.alpha = (110 * e).toInt()
                c.drawLine(cx + cos(a) * r * 0.62f, cy + sin(a) * r * 0.62f, cx + cos(a) * r * (0.62f + 0.5f * l), cy + sin(a) * r * (0.62f + 0.5f * l), stroke)
            }
            stroke.color = GOLD; stroke.strokeWidth = 2.6f; stroke.alpha = (200 * e).toInt()
            c.drawCircle(cx, cy, r * 0.62f, stroke)
            stroke.color = GOLD_LIGHT; stroke.strokeWidth = 1.2f; stroke.alpha = (160 * e).toInt()
            c.drawCircle(cx, cy, r * 0.56f, stroke)
            stroke.alpha = 255
            c.restore()
        }
        // the aruval (behind the arm that holds it), resting upright; held up high on the horse it is drawn in front (drawFront)
        wristsNowFromPose(rig)
        if (pose.kvKaruppu <= 0.5f) aruval(c, rig)
    }

    private fun wristsNowFromPose(rig: MonkeyRig) {
        // the arms are laid out before drawBehind, so their matrices are this frame's
        wristsNow(rig)
    }

    /** The aruval: a wooden handle in his left fist, a long steel blade rising above it with a forward hook at the top. */
    private fun aruval(c: Canvas, rig: MonkeyRig) {
        c.save(); c.concat(rig.hips)
        val riding = pose.kvKaruppu > 0.5f   // v10.113 in Kaaval Veeran's thunder scene he holds it up in his right hand
        val x = wrist[0]; val y = wrist[1]   // his right hand (screen left)
        c.save(); c.translate(x, y); if (riding) { c.rotate(-8f); c.scale(-1f, 1f) } else { c.rotate(-14f); c.scale(-1f, 1f) }
        // handle
        stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = 4.6f + 2f; c.drawLine(0f, 9f, 0f, -12f, stroke)
        stroke.color = WOOD; stroke.strokeWidth = 4.6f; c.drawLine(0f, 9f, 0f, -12f, stroke)
        fill.shader = null; fill.color = GOLD; oval.set(-3.4f, -14f, 3.4f, -11f); c.drawRect(oval, fill); outline.strokeWidth = 1f; c.drawRect(oval, outline)
        // blade: long, a little wider at the top, curving forward into a hook
        tmp.reset(); tmp.moveTo(-2.4f, -13f)
        tmp.lineTo(-3.2f, -50f)
        tmp.cubicTo(-3.4f, -62f, 4f, -72f, 14f, -70f)
        tmp.cubicTo(17f, -69.5f, 18f, -66f, 15f, -65f)
        tmp.cubicTo(9f, -64f, 4.6f, -60f, 4f, -50f)
        tmp.lineTo(2.6f, -13f); tmp.close()
        fill.color = STEEL; c.drawPath(tmp, fill)
        outline.strokeWidth = 1.5f; c.drawPath(tmp, outline)
        stroke.color = Color.WHITE; stroke.strokeWidth = 1.1f; stroke.alpha = 190
        tmp2.reset(); tmp2.moveTo(-1.3f, -16f); tmp2.lineTo(-1.8f, -50f); tmp2.quadTo(-1.6f, -60f, 6f, -66f); c.drawPath(tmp2, stroke)
        stroke.alpha = 255; stroke.color = STEEL_DARK; stroke.strokeWidth = 0.9f
        c.drawLine(2f, -16f, 2.8f, -48f, stroke)
        // a small red cloth tied at the hilt and a tiny bell
        fill.color = RED; tmp2.reset(); tmp2.moveTo(-2f, -13f); tmp2.quadTo(-8f, -10f, -9f, -4f); tmp2.lineTo(-6f, -4.5f); tmp2.quadTo(-5f, -9f, -1f, -11f); tmp2.close()
        c.drawPath(tmp2, fill); outline.strokeWidth = 1f; c.drawPath(tmp2, outline)
        fill.color = GOLD; c.drawCircle(-7.5f, -2.5f, 1.6f, fill)
        outline.strokeWidth = OW
        c.restore()
        c.restore()
    }

    // ------------------------------------------------------------------ legs (a long veshti, only the feet show)

    /** v10.113 riding the black horse in Kaaval Veeran's thunder scene: seated, the near bare foot by the horse's flank. */
    private val riding: Boolean get() = pose.kvRide > 0.5f

    override fun drawLegs(c: Canvas, rig: MonkeyRig) {
        val p = pose
        c.save(); c.concat(rig.hips)
        if (riding) {
            stroke.shader = null
            stroke.color = OUTLINE; stroke.strokeWidth = 8f + 2 * OW; c.drawLine(13f, 15f, 11f, 32f, stroke)
            stroke.color = SKIN; stroke.strokeWidth = 8f; c.drawLine(13f, 15f, 11f, 32f, stroke)
            c.save(); c.translate(11f, 35f)
            fill.shader = null; fill.color = SKIN
            tmp.reset(); tmp.moveTo(-3.5f, -4f); tmp.quadTo(-4.5f, 3.4f, 1f, 3.4f); tmp.lineTo(7.5f, 3.2f)
            tmp.quadTo(10.5f, 2.6f, 9f, -0.4f); tmp.quadTo(4f, -2.4f, 3f, -4.4f); tmp.close()
            c.drawPath(tmp, fill); outline.strokeWidth = 1.5f; c.drawPath(tmp, outline)
            stroke.color = SILVER; stroke.strokeWidth = 2f; c.drawLine(-3.4f, -3f, 3.6f, -3.4f, stroke)
            outline.strokeWidth = OW
            c.restore()
            ankle[0] = -12f; ankle[1] = 18f; ankle[2] = 12f; ankle[3] = 18f
            c.restore()
            return
        }
        for (i in 0..1) {
            val s = if (i == 0) -1f else 1f
            val swing = Math.toRadians((if (i == 0) p.legLSwing else p.legRSwing).toDouble()).toFloat()
            ankle[i * 2] = s * (HIP_JX - 4.5f + (THIGH + SHIN) * 0.94f * sin(swing))
            ankle[i * 2 + 1] = minOf(ANKLE_Y - p.bodyY, -2f + 27.6f * cos(swing))
        }
        for (i in 0..1) {
            val s = if (i == 0) -1f else 1f
            val ax = ankle[i * 2]; val ay = ankle[i * 2 + 1]
            c.save(); c.translate(ax, ay + 3f)
            fill.shader = null; fill.color = SKIN
            tmp.reset(); tmp.moveTo(-3.5f * s, -4f); tmp.quadTo(-4.5f * s, 3.4f, 1f * s, 3.4f); tmp.lineTo(7.5f * s, 3.2f)
            tmp.quadTo(10.5f * s, 2.6f, 9f * s, -0.4f); tmp.quadTo(4f * s, -2.4f, 3f * s, -4.4f); tmp.close()
            c.drawPath(tmp, fill); outline.strokeWidth = 1.5f; c.drawPath(tmp, outline)
            stroke.shader = null; stroke.color = SILVER; stroke.strokeWidth = 2f   // silver anklet
            c.drawLine(-3.4f * s, -3f, 3.6f * s, -3.4f, stroke)
            fill.color = SILVER; for (k in 0..2) c.drawCircle((-2f + k * 2.5f) * s, -1.6f, 0.8f, fill)
            outline.strokeWidth = OW
            c.restore()
        }
        c.restore()
    }

    // ------------------------------------------------------------------ torso

    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        c.save(); c.concat(rig.hips)
        // the black veshti, waist to ankles, with a red and gold border
        val lx = ankle[0]; val rx = ankle[2]; val fy = minOf(ankle[1], ankle[3]) - 1f
        tmp.reset(); tmp.moveTo(-19.5f, -10f); tmp.lineTo(19.5f, -10f)
        if (riding) {   // draped over the horse, to the knee
            tmp.quadTo(23f, 4f, 20f, fy); tmp.quadTo(2f, fy + 3f, -15f, fy - 4f); tmp.quadTo(-20f, 2f, -19.5f, -10f); tmp.close()
        } else {
        tmp.quadTo(22f, 8f, rx + 7f, fy)
        tmp.quadTo((lx + rx) / 2f, fy + 2f, lx - 7f, fy)
        tmp.quadTo(-22f, 8f, -19.5f, -10f); tmp.close()
        }
        fill.shader = null; fill.color = BLACK; c.drawPath(tmp, fill)
        c.save(); c.clipPath(tmp)
        fill.color = BLACK_LIGHT; c.drawRect(8f, -10f, 30f, 40f, fill)
        stroke.shader = null; stroke.color = RED; stroke.strokeWidth = 3.6f; c.drawLine(-30f, fy - 1.8f, 30f, fy - 1.8f, stroke)
        stroke.color = GOLD; stroke.strokeWidth = 1.1f; c.drawLine(-30f, fy - 4.4f, 30f, fy - 4.4f, stroke)
        stroke.color = BLACK_LIGHT; stroke.strokeWidth = 1.1f; c.drawLine(2f, -8f, 3f, fy - 5f, stroke); c.drawLine(6f, -8f, 8f, fy - 5f, stroke)
        c.restore()
        outline.strokeWidth = 1.5f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        // bare chest
        c.save(); c.scale(0.84f, 1f)
        fill.color = SKIN; c.drawPath(suit, fill)
        c.save(); c.clipPath(suit)
        fill.color = SKIN_SHADE; fill.alpha = 150; c.drawRect(-30f, -60f, -16f, 10f, fill); fill.alpha = 255
        stroke.color = SKIN_SHADE; stroke.strokeWidth = 1.2f
        tmp2.reset(); tmp2.moveTo(-12f, -40f); tmp2.quadTo(-6f, -36f, -1f, -39f); c.drawPath(tmp2, stroke)
        tmp2.reset(); tmp2.moveTo(12f, -40f); tmp2.quadTo(6f, -36f, 1f, -39f); c.drawPath(tmp2, stroke)
        c.restore()
        c.drawPath(suit, outline)
        c.restore()
        // the red cloth across his left shoulder to the right hip, gold edged
        tmp.reset(); tmp.moveTo(-18f, -56f); tmp.lineTo(-10f, -59f); tmp.lineTo(19f, -14f); tmp.lineTo(11f, -10f); tmp.close()
        fill.color = RED; c.drawPath(tmp, fill); outline.strokeWidth = 1.3f; c.drawPath(tmp, outline)
        stroke.color = GOLD; stroke.strokeWidth = 1f; c.drawLine(-15f, -56f, 14f, -11.5f, stroke)
        // the red waist sash with a gold border and a knot
        tmp.reset(); tmp.moveTo(-20f, -15f); tmp.quadTo(0f, -12f, 20f, -15f); tmp.lineTo(19.5f, -7f); tmp.quadTo(0f, -4f, -19.5f, -7f); tmp.close()
        fill.color = RED; c.drawPath(tmp, fill); c.drawPath(tmp, outline)
        stroke.color = GOLD; stroke.strokeWidth = 1.3f; tmp.reset(); tmp.moveTo(-19.5f, -8.5f); tmp.quadTo(0f, -5.5f, 19.5f, -8.5f); c.drawPath(tmp, stroke)
        fill.color = RED_DARK; c.drawCircle(13f, -10f, 3.6f, fill); c.drawCircle(13f, -10f, 3.6f, outline)
        for (k in 0..1) {
            tmp.reset(); tmp.moveTo(11f + k * 3f, -7f); tmp.lineTo(14f + k * 3f, -7f); tmp.lineTo(15f + k * 4f, 6f + k * 2f); tmp.lineTo(11.5f + k * 3.5f, 5f + k * 2f); tmp.close()
            fill.color = RED; c.drawPath(tmp, fill); c.drawPath(tmp, outline)
        }
        // gold chain with a pendant
        stroke.color = GOLD_DARK; stroke.strokeWidth = 2.6f
        oval.set(-11f, -66f, 11f, -42f); c.drawArc(oval, 20f, 140f, false, stroke)
        stroke.color = GOLD; stroke.strokeWidth = 1.8f; c.drawArc(oval, 20f, 140f, false, stroke)
        fill.color = GOLD; oval.set(-3f, -45f, 3f, -38f); c.drawOval(oval, fill); outline.strokeWidth = 1f; c.drawOval(oval, outline)
        fill.color = KUMKUM; c.drawCircle(0f, -41.5f, 1.4f, fill)
        // the marigold garland: orange and yellow flowers in a long loop from his shoulders
        for (i in 0..18) {
            val u = i / 18f
            val a = Math.PI.toFloat() * u
            val gx = -15f * cos(a); val gy = -56f + 42f * sin(a)
            fill.color = if (i % 2 == 0) MARIGOLD else MARIGOLD_Y
            c.drawCircle(gx, gy, 3.2f, fill); outline.strokeWidth = 0.8f; c.drawCircle(gx, gy, 3.2f, outline)
            fill.color = Color.rgb(0xD8, 0x6A, 0x10); c.drawCircle(gx, gy, 1f, fill)
        }
        outline.strokeWidth = OW
        c.restore()
    }

    // ------------------------------------------------------------------ arms

    override fun drawArms(c: Canvas, rig: MonkeyRig) {
        for (pass in arrayOf(true, false)) {
            limb(c, rig.armLUpper, rig.upperLen, 8f, SKIN, pass); limb(c, rig.armLFore, rig.foreLen, 7.4f, SKIN, pass)
            limb(c, rig.armRUpper, rig.upperLen, 8f, SKIN, pass); limb(c, rig.armRFore, rig.foreLen, 7.4f, SKIN, pass)
        }
        for (m in arrayOf(rig.armLUpper, rig.armRUpper)) {   // gold armlets
            c.save(); c.concat(m)
            stroke.shader = null; stroke.color = GOLD_DARK; stroke.strokeWidth = 4f; c.drawLine(-4.6f, rig.upperLen * 0.5f, 4.6f, rig.upperLen * 0.5f, stroke)
            stroke.color = GOLD; stroke.strokeWidth = 2.6f; c.drawLine(-4.4f, rig.upperLen * 0.5f, 4.4f, rig.upperLen * 0.5f, stroke)
            fill.shader = null; fill.color = KUMKUM; c.drawCircle(0f, rig.upperLen * 0.5f, 1.1f, fill)
            c.restore()
        }
        for (m in arrayOf(rig.armLFore, rig.armRFore)) {   // gold bangles
            c.save(); c.concat(m)
            stroke.color = GOLD; stroke.strokeWidth = 2.2f; c.drawLine(-4f, rig.foreLen - 3f, 4f, rig.foreLen - 3f, stroke)
            c.restore()
        }
        wristsNow(rig)
        c.save(); c.concat(rig.hips)
        // left fist round the aruval handle
        val lx = wrist[0]; val ly = wrist[1]
        fill.shader = null; fill.color = SKIN; oval.set(lx - 4.6f, ly - 4.2f, lx + 4.6f, ly + 4.4f); c.drawOval(oval, fill)
        outline.strokeWidth = 1.5f; c.drawOval(oval, outline)
        // right hand: relaxed, or the open blessing palm facing out, fingers up
        val b = pose.ksBless
        val rx = wrist[2]; val ry = wrist[3]
        if (b > 0.5f) {
            // the open palm is drawn in front of everything (drawFront)
        } else {
            fill.color = SKIN; oval.set(rx - 4.4f, ry - 4.2f, rx + 4.4f, ry + 4.6f); c.drawOval(oval, fill)
            outline.strokeWidth = 1.5f; c.drawOval(oval, outline)
        }
        outline.strokeWidth = OW
        c.restore()
    }

    /** The blessing hand: palm out, fingers up, a little red dot of kumkum in the palm. */
    private fun palm(c: Canvas, rig: MonkeyRig) {
        val rx = wrist[2]; val ry = wrist[3]
        c.save(); c.concat(rig.hips)
        run {
            c.save(); c.translate(rx, ry - 2f); c.scale(1.25f, 1.25f)
            fill.color = SKIN
            for ((fx, fl) in arrayOf(-3.6f to 7f, -1.2f to 8.6f, 1.3f to 8.4f, 3.7f to 6.8f)) {
                oval.set(fx - 1.25f, -3f - fl, fx + 1.25f, -2f); c.drawRoundRect(oval, 1.2f, 1.2f, fill)
                outline.strokeWidth = 1f; c.drawRoundRect(oval, 1.2f, 1.2f, outline)
            }
            tmp.reset(); tmp.moveTo(-4.8f, -2f); tmp.quadTo(-9f, -4f, -8.6f, -7f); tmp.quadTo(-6.4f, -7f, -4f, -4f); tmp.close()   // thumb
            c.drawPath(tmp, fill); c.drawPath(tmp, outline)
            oval.set(-5f, -4f, 5f, 5f); c.drawRoundRect(oval, 3f, 3f, fill); outline.strokeWidth = 1.4f; c.drawRoundRect(oval, 3f, 3f, outline)
            fill.color = PALM; oval.set(-3.2f, -2.6f, 3.2f, 3.4f); c.drawOval(oval, fill)
            fill.color = KUMKUM; c.drawCircle(0f, 0.4f, 1f, fill)
            c.restore()
        }
        outline.strokeWidth = OW
        c.restore()
    }

    override fun drawFront(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        if (p.kvKaruppu > 0.5f) { aruval(c, rig); val rx = wrist[0]; val ry = wrist[1]; c.save(); c.concat(rig.hips); fill.shader = null; fill.color = SKIN; oval.set(rx - 4.6f, ry - 4.2f, rx + 4.6f, ry + 4.4f); c.drawOval(oval, fill); outline.strokeWidth = 1.5f; c.drawOval(oval, outline); outline.strokeWidth = OW; c.restore() }
        if (p.ksBless > 0.5f) palm(c, rig)
        if (p.ksPetals > 0.02f) petals(c, rig, p.ksPetals.coerceIn(0f, 1f), t)
        popBody(c)
    }

    /** Marigold and jasmine petals drifting down round him (pure functions of time). */
    private fun petals(c: Canvas, rig: MonkeyRig, e: Float, t: Float) {
        c.save(); c.concat(rig.hips)
        for (i in 0 until 16) {
            val sp = 0.18f + 0.05f * (i % 4)
            val ph = ((t * sp + i * 0.137f) % 1f)
            val x = -70f + (i * 37f % 140f) + 8f * sin(t * 1.3f + i)
            val y = -170f + 200f * ph
            val a = (255 * e * minOf(1f, ph * 5f, (1f - ph) * 4f)).toInt().coerceIn(0, 255)
            c.save(); c.translate(x, y); c.rotate(t * 90f + i * 40f)
            fill.shader = null; fill.color = when (i % 3) { 0 -> MARIGOLD; 1 -> MARIGOLD_Y; else -> Color.rgb(0xFF, 0xFF, 0xF4) }; fill.alpha = a
            oval.set(-2.6f, -1.4f, 2.6f, 1.4f); c.drawOval(oval, fill)
            c.restore()
        }
        fill.alpha = 255
        c.restore()
    }

    // ------------------------------------------------------------------ head

    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) {
        fill.shader = null; fill.color = SKIN_SHADE
        oval.set(-6f, -14f, 6f, 5f); c.drawRoundRect(oval, 4f, 4f, fill)
        fill.color = SKIN; oval.set(-5.4f, -14f, 5.4f, 3.5f); c.drawRoundRect(oval, 4f, 4f, fill)
        for (s in intArrayOf(-1, 1)) {
            fill.color = SKIN; oval.set(s * 26f - 4.5f, -43f, s * 26f + 4.5f, -31f); c.drawOval(oval, fill)
            outline.strokeWidth = 1.4f; c.drawOval(oval, outline)
        }
        fill.shader = faceShader; c.drawPath(faceOval, fill); fill.shader = null
        outline.strokeWidth = 2f; c.drawPath(faceOval, outline); outline.strokeWidth = OW
        // long black hair falling behind the shoulders, sideburns
        fill.color = HAIR
        for (s in floatArrayOf(-1f, 1f)) {
            tmp.reset(); tmp.moveTo(s * 18f, -58f); tmp.quadTo(s * 27f, -54f, s * 27.5f, -42f); tmp.lineTo(s * 25.5f, -30f)
            tmp.quadTo(s * 22.5f, -34f, s * 22f, -44f); tmp.quadTo(s * 21f, -52f, s * 14f, -56f); tmp.close()
            c.drawPath(tmp, fill)
        }
        // three lines of holy ash across the forehead and the red kumkum dot
        stroke.shader = null; stroke.color = ASH; stroke.strokeWidth = 1.6f
        for (k in 0..2) { val y = -55.5f + k * 2.9f; tmp.reset(); tmp.moveTo(-13f, y + 0.6f); tmp.quadTo(0f, y - 1.2f, 13f, y + 0.6f); c.drawPath(tmp, stroke) }
        fill.color = KUMKUM; oval.set(-1.7f, -54.5f, 1.7f, -49.5f); c.drawOval(oval, fill)
        // big gold ear hoops
        for (s in floatArrayOf(-1f, 1f)) {
            stroke.color = GOLD_DARK; stroke.strokeWidth = 2.4f; c.drawCircle(s * 27f, -27f, 4.6f, stroke)
            stroke.color = GOLD; stroke.strokeWidth = 1.5f; c.drawCircle(s * 27f, -27f, 4.6f, stroke)
            fill.color = KUMKUM; c.drawCircle(s * 27f, -22.4f, 1.1f, fill)
        }
    }

    /** The tall red turban crown: gold bands, a jewel at the front, a pleated red fan crest with gold edges. */
    override fun drawHeadExtras(c: Canvas, p: Pose, t: Float) {
        // fan crest (behind the crown, rising above it)
        for (i in 0..8) {
            val a = -1.15f + i * (2.3f / 8f)
            val bx = 0f; val by = -80f
            val tx = bx + sin(a) * 40f; val ty = by - cos(a) * 40f
            tmp.reset(); tmp.moveTo(bx - 3f, by); tmp.lineTo(tx - cos(a) * 4.6f, ty - sin(a) * 4.6f); tmp.lineTo(tx + cos(a) * 4.6f, ty + sin(a) * 4.6f); tmp.lineTo(bx + 3f, by); tmp.close()
            fill.shader = null; fill.color = if (i % 2 == 0) RED else RED_LIGHT; c.drawPath(tmp, fill)
            outline.strokeWidth = 1.2f; c.drawPath(tmp, outline)
            fill.color = GOLD; c.drawCircle(tx, ty, 2.2f, fill); c.drawCircle(tx, ty, 2.2f, outline)
        }
        // the crown body
        tmp.reset(); tmp.moveTo(-28f, -54f)
        tmp.cubicTo(-31f, -70f, -24f, -88f, 0f, -90f)
        tmp.cubicTo(24f, -88f, 31f, -70f, 28f, -54f)
        tmp.quadTo(0f, -64f, -28f, -54f); tmp.close()
        fill.color = RED; c.drawPath(tmp, fill)
        c.save(); c.clipPath(tmp)
        fill.color = RED_DARK; c.drawRect(-36f, -94f, -16f, -48f, fill)
        stroke.shader = null; stroke.color = RED_DARK; stroke.strokeWidth = 1.4f
        for (i in 0..3) { tmp2.reset(); tmp2.moveTo(-34f, -60f - i * 8f); tmp2.quadTo(0f, -72f - i * 6f, 34f, -60f - i * 8f); c.drawPath(tmp2, stroke) }
        stroke.color = GOLD; stroke.strokeWidth = 3f
        tmp2.reset(); tmp2.moveTo(-34f, -74f); tmp2.quadTo(0f, -86f, 34f, -74f); c.drawPath(tmp2, stroke)
        c.restore()
        outline.strokeWidth = 2f; c.drawPath(tmp, outline)
        // the gold forehead band with little studs and a red jewel at the front
        tmp.reset(); tmp.moveTo(-28.5f, -55f); tmp.quadTo(0f, -66f, 28.5f, -55f); tmp.lineTo(28f, -60f); tmp.quadTo(0f, -71f, -28f, -60f); tmp.close()
        fill.color = GOLD; c.drawPath(tmp, fill); outline.strokeWidth = 1.3f; c.drawPath(tmp, outline)
        fill.color = GOLD_LIGHT; for (k in -3..3) c.drawCircle(k * 7.5f, -60.5f + 0.006f * k * k * 56f - 2.4f + 2.4f, 1f, fill)
        tmp.reset(); tmp.moveTo(0f, -72f); tmp.lineTo(5f, -64f); tmp.lineTo(0f, -57f); tmp.lineTo(-5f, -64f); tmp.close()
        fill.color = GOLD; c.drawPath(tmp, fill); c.drawPath(tmp, outline)
        fill.color = KUMKUM; oval.set(-2.6f, -67f, 2.6f, -61f); c.drawOval(oval, fill)
        fill.color = Color.WHITE; fill.alpha = 200; c.drawCircle(-0.9f, -65.4f, 0.8f, fill); fill.alpha = 255
        outline.strokeWidth = OW
    }

    override fun drawCheeks(c: Canvas, p: Pose) = Unit

    /** Thick, high, gracefully arched brows. */
    override fun drawBrows(c: Canvas, p: Pose) {
        fill.shader = null; fill.color = HAIR
        for (s in intArrayOf(-1, 1)) {
            c.save(); c.translate(s * 11f, -44.5f)
            tmp.reset(); tmp.moveTo(-6.5f * s, 2f); tmp.cubicTo(-3f * s, -3f, 4f * s, -3.6f, 8f * s, 0.6f); tmp.quadTo(2f * s, -1f, -6.5f * s, 2f); tmp.close()
            c.drawPath(tmp, fill)
            c.restore()
        }
    }

    /** Large calm almond eyes lined with kohl, the lids a little lowered (a gentle, steady gaze). */
    override fun drawEyes(c: Canvas, p: Pose) {
        for (s in intArrayOf(-1, 1)) {
            val ex = s * 11f + p.lookX * 0.6f; val ey = -34.5f + p.lookY * 0.5f
            val open = p.eyeOpen.coerceIn(0f, 1.2f)
            if (open < 0.2f) {
                stroke.shader = null; stroke.color = HAIR; stroke.strokeWidth = 2.2f
                tmp.reset(); tmp.moveTo(ex - 7f, ey); tmp.quadTo(ex, ey + 2.6f, ex + 7f, ey + 0.4f * s); c.drawPath(tmp, stroke)
                continue
            }
            val h = 7.4f * open
            tmp.reset(); tmp.moveTo(ex - 7.4f * s, ey + 0.6f)
            tmp.cubicTo(ex - 4f * s, ey - h, ex + 4f * s, ey - h, ex + 8f * s, ey - 0.4f)
            tmp.cubicTo(ex + 4f * s, ey + h * 0.75f, ex - 4f * s, ey + h * 0.75f, ex - 7.4f * s, ey + 0.6f); tmp.close()
            fill.shader = null; fill.color = Color.rgb(0xFA, 0xF6, 0xEE); c.drawPath(tmp, fill)
            c.save(); c.clipPath(tmp)
            fill.color = Color.rgb(0x2A, 0x18, 0x10); c.drawCircle(ex + p.lookX * 0.3f, ey + 0.4f, 4.8f, fill)
            fill.color = Color.rgb(0x05, 0x02, 0x02); c.drawCircle(ex + p.lookX * 0.3f, ey + 0.8f, 2.2f, fill)
            fill.color = Color.WHITE; c.drawCircle(ex + 1.8f, ey - 1.6f, 1.5f, fill); c.drawCircle(ex - 1.6f, ey + 2f, 0.7f, fill)
            // the lowered upper lid
            fill.color = SKIN; c.drawRect(ex - 9f, ey - h - 1f, ex + 9f, ey - h * 0.74f, fill)
            c.restore()
            stroke.shader = null; stroke.color = HAIR; stroke.strokeWidth = 2.4f
            tmp2.reset(); tmp2.moveTo(ex - 7.6f * s, ey + 0.4f); tmp2.cubicTo(ex - 4f * s, ey - h * 0.78f, ex + 4f * s, ey - h * 0.78f, ex + 9f * s, ey - 1.2f); c.drawPath(tmp2, stroke)
            stroke.strokeWidth = 1.5f
            tmp2.reset(); tmp2.moveTo(ex - 7f * s, ey + 1f); tmp2.cubicTo(ex - 4f * s, ey + h * 0.72f, ex + 4f * s, ey + h * 0.72f, ex + 8.6f * s, ey - 1.6f); c.drawPath(tmp2, stroke)
        }
    }

    override fun drawNose(c: Canvas, p: Pose) {
        stroke.shader = null; stroke.color = SKIN_SHADE; stroke.strokeWidth = 1.8f
        tmp.reset(); tmp.moveTo(-1f, -30f); tmp.quadTo(3.4f, -25f, 0.5f, -23.4f); c.drawPath(tmp, stroke)
        tmp.reset(); tmp.moveTo(-3.6f, -24f); tmp.quadTo(-1.6f, -22.6f, 0.5f, -23.4f); c.drawPath(tmp, stroke)
    }

    /** A calm, closed, gentle smile under a full upswept moustache. */
    override fun drawMouth(c: Canvas, p: Pose) {
        val smile = p.mouthSmile.coerceIn(0f, 1f)
        stroke.shader = null; stroke.color = Color.rgb(0x2A, 0x10, 0x10); stroke.strokeWidth = 1.8f
        tmp.reset(); tmp.moveTo(-4.6f, -13.4f - smile); tmp.quadTo(0f, -12f + 2.4f * smile, 4.6f, -13.4f - smile); c.drawPath(tmp, stroke)
        val y = -20.5f
        fill.shader = null; fill.color = HAIR
        for (s in floatArrayOf(-1f, 1f)) {
            tmp.reset(); tmp.moveTo(0f, y - 3.6f)
            tmp.cubicTo(s * 7f, y - 6f, s * 15f, y - 4.4f, s * 20f, y - 1f)
            tmp.cubicTo(s * 24f, y + 2f, s * 26.5f, y - 5f, s * 25.5f, y - 11f)   // sweeping up past the cheek
            tmp.cubicTo(s * 29f, y - 6f, s * 28f, y + 4.5f, s * 21f, y + 4.2f)
            tmp.cubicTo(s * 14f, y + 4f, s * 6f, y + 2.6f, 0f, y + 1.2f); tmp.close()
            c.drawPath(tmp, fill); outline.strokeWidth = 1.2f; c.drawPath(tmp, outline)
            stroke.color = HAIR_SHINE; stroke.strokeWidth = 1f
            tmp.reset(); tmp.moveTo(s * 4f, y - 3f); tmp.quadTo(s * 14f, y - 3.4f, s * 21f, y + 0.4f); tmp.quadTo(s * 24f, y + 1f, s * 25f, y - 6f); c.drawPath(tmp, stroke)
        }
        outline.strokeWidth = OW
    }
}

/** The edge-hide peek: his face on its side under the red crown. */
object KaruppuPeek : PeekFace("karuppu") {
    override fun drawFace(c: Canvas, wear: Wear?, s: State) {
        val tw = s.tw; val cy = s.cy
        fill(KaruppuRenderer.RED); r.set(-0.62f * tw, cy - 0.52f * tw, -0.1f * tw, cy + 0.52f * tw); c.drawOval(r, paint)
        fill(KaruppuRenderer.SKIN); r.set(-0.36f * tw, cy - 0.44f * tw, 0.44f * tw, cy + 0.44f * tw); c.drawOval(r, paint)
        fill(KaruppuRenderer.GOLD); r.set(-0.3f * tw, cy - 0.46f * tw, -0.22f * tw, cy + 0.46f * tw); c.drawRect(r, paint)
        fill(KaruppuRenderer.HAIR); r.set(0.2f * tw, cy - 0.36f * tw, 0.3f * tw, cy + 0.36f * tw); c.drawOval(r, paint)
        for (i in 0..1) {
            val y = eyeY(s, i)
            fill(Color.WHITE); c.drawCircle(0.04f * tw, y, 0.09f * tw, paint)
            fill(Color.rgb(0x10, 0x08, 0x06)); c.drawCircle(0.06f * tw, y, 0.05f * tw, paint)
        }
    }
}
