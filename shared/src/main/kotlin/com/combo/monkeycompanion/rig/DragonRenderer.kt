package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.combo.monkeycompanion.character.Wear
import com.combo.monkeycompanion.rig.MonkeyRig.Companion.LEG
import kotlin.math.sin

/**
 * v10.99 Pori: an ORIGINAL chibi baby dragon on the shared biped rig. Chubby teal-green body, a golden belly with a
 * little kolam of dots, a round head with a soft snout and two nostrils, big friendly eyes, two short orange horns
 * and ear frills, small bat-style wings on his back (they beat harder in flight), stubby clawed arms and feet, a
 * row of soft back spikes and a curly tail with a spade tip. Little smoke puffs pop from his nose now and then.
 * Pose slots he reads: dvFire = wing beat (0 calm .. 1 flying), dvSmoke = nose smoke, dvSpell = mouth flame
 * (fire breath). No RNG.
 */
class DragonRenderer : MonkeyRenderer() {
    companion object {
        val SCALE = Color.rgb(0x2F, 0xB3, 0x9A)
        val SCALE_LIGHT = Color.rgb(0x7F, 0xE0, 0xC4)
        val SCALE_DARK = Color.rgb(0x1B, 0x7E, 0x6C)
        val BELLY = Color.rgb(0xFF, 0xD9, 0x7A)
        val BELLY_LINE = Color.rgb(0xE0, 0xA8, 0x3A)
        val GOLD = Color.rgb(0xF2, 0xA9, 0x1E)
        val HORN = Color.rgb(0xFF, 0x9A, 0x3C)
        val WING = Color.rgb(0x5C, 0xC9, 0xB0)
        val WING_SKIN = Color.rgb(0xA8, 0xEE, 0xD8)
        val SPIKE = Color.rgb(0xFF, 0x8A, 0x4C)
        val CHEEK = Color.rgb(0xFF, 0x8F, 0xA3)
        val INK = Color.rgb(0x14, 0x3A, 0x34)
        const val HEAD_SCALE = 1.12f
    }

    init { outline.color = INK }

    override val angerFlush: Boolean get() = false

    override val faceBox: FloatArray = floatArrayOf(-48f * HEAD_SCALE, -100f * HEAD_SCALE, 48f * HEAD_SCALE, 6f * HEAD_SCALE)

    private val headShader = RadialGradient(-12f, -54f, 54f, intArrayOf(SCALE_LIGHT, SCALE, SCALE_DARK), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
    private val bodyShader = RadialGradient(-10f, -36f, 54f, intArrayOf(SCALE_LIGHT, SCALE, SCALE_DARK), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)

    /** Pear-shaped chubby body (hips space). */
    private val torso = Path().apply {
        moveTo(0f, -54f)
        cubicTo(20f, -54f, 33f, -34f, 33f, -12f)
        cubicTo(33f, 8f, 18f, 15f, 0f, 15f)
        cubicTo(-18f, 15f, -33f, 8f, -33f, -12f)
        cubicTo(-33f, -34f, -20f, -54f, 0f, -54f)
        close()
    }
    private val wing = Path()

    private fun beat(): Float {
        val f = pose.dvFire.coerceIn(0f, 1f)
        val air = pose.shadow < 0.05f
        val hz = 3f + 15f * f + if (air) 4f else 0f
        val amp = 8f + 26f * f + if (air) 8f else 0f
        return amp * sin(now * hz)
    }

    override fun drawBehind(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        outline.color = INK
        drawDragonTail(c, rig, p)
        drawWings(c, rig)
    }

    /** Two small bat-style wings from his upper back: a leathery membrane between three finger bones. */
    private fun drawWings(c: Canvas, rig: MonkeyRig) {
        val a = beat()
        c.save(); c.concat(rig.hips)
        for (side in intArrayOf(-1, 1)) {
            c.save(); c.translate(side * 14f, -44f); c.rotate(side * (-18f + a))
            wing.reset()
            wing.moveTo(0f, 0f)
            wing.quadTo(side * 22f, -26f, side * 50f, -30f)
            wing.quadTo(side * 46f, -18f, side * 50f, -6f)
            wing.quadTo(side * 40f, -8f, side * 38f, 4f)
            wing.quadTo(side * 28f, 0f, side * 24f, 12f)
            wing.quadTo(side * 12f, 6f, 0f, 8f)
            wing.close()
            fill.shader = null; fill.color = WING_SKIN; c.drawPath(wing, fill)
            stroke.shader = null; stroke.color = WING; stroke.strokeWidth = 3f
            c.drawLine(0f, 2f, side * 50f, -30f, stroke); c.drawLine(0f, 3f, side * 50f, -6f, stroke); c.drawLine(0f, 4f, side * 38f, 4f, stroke)
            outline.strokeWidth = 2.2f; c.drawPath(wing, outline); outline.strokeWidth = OW
            c.restore()
        }
        c.restore()
    }

    /** A thick curly tail with soft spikes and a spade tip, swinging gently. */
    private fun drawDragonTail(c: Canvas, rig: MonkeyRig, p: Pose) {
        c.save(); c.concat(rig.hips)
        val sw = 6f * sin(now * 1.6f) + 4f * p.tailSway
        tmp.reset()
        tmp.moveTo(-12f, 2f)
        tmp.cubicTo(-30f, 14f, -50f + sw, 12f, -58f + sw, -6f)
        tmp.cubicTo(-62f + sw, -18f, -54f + sw, -26f, -48f + sw, -24f)
        tmp.cubicTo(-52f + sw, -16f, -50f + sw, -6f, -44f + sw, -2f)
        tmp.cubicTo(-34f, 4f, -22f, 4f, -10f, -8f)
        tmp.close()
        fill.shader = null; fill.color = SCALE; c.drawPath(tmp, fill); c.drawPath(tmp, outline)
        // spade tip
        val tx = -48f + sw; val ty = -26f
        tmp.reset(); tmp.moveTo(tx, ty + 3f); tmp.lineTo(tx - 8f, ty - 6f); tmp.lineTo(tx, ty - 14f); tmp.lineTo(tx + 7f, ty - 5f); tmp.close()
        fill.color = SPIKE; c.drawPath(tmp, fill); outline.strokeWidth = 2f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        c.restore()
    }

    private fun limb(c: Canvas, m: Matrix, len: Float, w: Float) {
        c.save(); c.concat(m)
        stroke.shader = null
        stroke.color = INK; stroke.strokeWidth = w + 2 * OW; c.drawLine(0f, 0f, 0f, len, stroke)
        stroke.color = SCALE; stroke.strokeWidth = w; c.drawLine(0f, 0f, 0f, len, stroke)
        c.restore()
    }

    /** Short chunky legs with round feet and three little claws. */
    override fun drawLegs(c: Canvas, rig: MonkeyRig) {
        val len = LEG * 0.55f
        limb(c, rig.legL, len, 15f); limb(c, rig.legR, len, 15f)
        for (leg in arrayOf(rig.legL, rig.legR)) {
            c.save(); c.concat(leg)
            fill.shader = null; fill.color = SCALE; oval.set(-11f, len - 5f, 11f, len + 8f); c.drawOval(oval, fill); c.drawOval(oval, outline)
            fill.color = Color.WHITE
            for (x in floatArrayOf(-6f, 0f, 6f)) { tmp.reset(); tmp.moveTo(x - 2.5f, len + 6f); tmp.lineTo(x, len + 11f); tmp.lineTo(x + 2.5f, len + 6f); tmp.close(); c.drawPath(tmp, fill) }
            c.restore()
        }
    }

    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        c.save(); c.concat(rig.hips)
        fill.shader = bodyShader; c.drawPath(torso, fill); fill.shader = null
        // golden belly plates
        fill.color = BELLY; oval.set(-20f, -42f, 20f, 12f); c.drawOval(oval, fill)
        stroke.shader = null; stroke.color = BELLY_LINE; stroke.strokeWidth = 1.8f
        for (i in 0..3) { val y = -32f + i * 11f; val hw = 14f - abs4(i - 1.5f) * 3f; c.drawLine(-hw, y, hw, y, stroke) }
        // a little kolam of dots in the middle
        fill.color = GOLD
        for ((dx, dy) in arrayOf(0f to -24f, -6f to -18f, 6f to -18f, 0f to -12f)) c.drawCircle(dx, dy, 1.8f, fill)
        c.drawPath(torso, outline)
        c.restore()
    }

    private fun abs4(x: Float) = if (x < 0f) -x else x

    /** Stubby arms with round hands and white claws. */
    override fun drawArms(c: Canvas, rig: MonkeyRig) {
        for ((up, fore) in arrayOf(rig.armLUpper to rig.armLFore, rig.armRUpper to rig.armRFore)) {
            limb(c, up, rig.upperLen, 12f)
            limb(c, fore, rig.foreLen * 0.8f, 11f)
            c.save(); c.concat(fore)
            val hy = rig.foreLen * 0.8f + 3f
            fill.shader = null; fill.color = SCALE; c.drawCircle(0f, hy, 7.5f, fill); c.drawCircle(0f, hy, 7.5f, outline)
            fill.color = Color.WHITE
            for (x in floatArrayOf(-4f, 0f, 4f)) { tmp.reset(); tmp.moveTo(x - 2f, hy + 6f); tmp.lineTo(x, hy + 10f); tmp.lineTo(x + 2f, hy + 6f); tmp.close(); c.drawPath(tmp, fill) }
            c.restore()
        }
    }

    override fun drawTail(c: Canvas, rig: MonkeyRig) {}

    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) {
        c.scale(HEAD_SCALE, HEAD_SCALE)
        drawHeadShape(c, true)
    }

    /** Ear frills, back spikes, the round head and the soft snout. */
    private fun drawHeadShape(c: Canvas, front: Boolean) {
        // ear frills (behind the head)
        for (s in intArrayOf(-1, 1)) {
            tmp.reset(); tmp.moveTo(s * 30f, -58f); tmp.lineTo(s * 50f, -66f); tmp.lineTo(s * 44f, -54f); tmp.lineTo(s * 52f, -46f); tmp.lineTo(s * 32f, -42f); tmp.close()
            fill.shader = null; fill.color = WING; c.drawPath(tmp, fill); outline.strokeWidth = 2.2f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        }
        // short neck so the head flows into the body
        fill.color = SCALE; oval.set(-24f, -24f, 24f, 18f); c.drawOval(oval, fill)
        fill.shader = headShader; oval.set(-40f, -82f, 40f, -4f); c.drawOval(oval, fill); fill.shader = null
        c.drawOval(oval, outline)
        if (front) {
            // the snout: a soft lighter oval at the bottom of the face
            fill.color = SCALE_LIGHT; oval.set(-21f, -36f, 21f, -8f); c.drawOval(oval, fill)
            outline.strokeWidth = 2f; c.drawOval(oval, outline); outline.strokeWidth = OW
        }
    }

    override fun drawCheeks(c: Canvas, p: Pose) {
        fill.shader = null; fill.color = CHEEK; fill.alpha = 215
        c.drawCircle(-27f, -34f, 6.5f, fill); c.drawCircle(27f, -34f, 6.5f, fill); fill.alpha = 255
    }

    override val glintEye: FloatArray? = floatArrayOf(17f, -52f, 1.1f)

    /** Big friendly eyes: amber iris, round dark pupil, two shines. */
    override fun drawEyes(c: Canvas, p: Pose) {
        for (s in intArrayOf(-1, 1)) {
            val ex = s * 16f + p.lookX * 0.8f
            val ey = -50f + p.lookY * 0.7f
            if ((s < 0 && p.wink > 0.5f) || p.eyesHappy > 0.5f) {
                stroke.shader = null; stroke.color = INK; stroke.strokeWidth = 3.2f
                tmp.reset(); tmp.moveTo(ex - 9f, ey + 3f); tmp.quadTo(ex, ey - 8f, ex + 9f, ey + 3f); c.drawPath(tmp, stroke)
                continue
            }
            val open = p.eyeOpen.coerceIn(0f, 1.4f)
            if (open < 0.15f) {
                stroke.shader = null; stroke.color = INK; stroke.strokeWidth = 3.2f
                tmp.reset(); tmp.moveTo(ex - 9f, ey); tmp.quadTo(ex, ey + 4f, ex + 9f, ey); c.drawPath(tmp, stroke)
                continue
            }
            val ry = 12f * open
            fill.shader = null; fill.color = Color.WHITE; oval.set(ex - 11f, ey - ry, ex + 11f, ey + ry); c.drawOval(oval, fill)
            fill.color = Color.rgb(0xF5, 0xA6, 0x23)
            oval.set(ex - 8f + p.lookX * 0.4f, ey - ry * 0.78f, ex + 8f + p.lookX * 0.4f, ey + ry * 0.78f); c.drawOval(oval, fill)
            fill.color = Color.rgb(0x1A, 0x12, 0x10)
            oval.set(ex - 5f + p.lookX * 0.4f, ey - ry * 0.55f, ex + 5f + p.lookX * 0.4f, ey + ry * 0.55f); c.drawOval(oval, fill)
            fill.color = Color.WHITE; c.drawCircle(ex + 2.5f + p.lookX * 0.4f, ey - ry * 0.3f, 2.8f, fill); c.drawCircle(ex - 2.5f + p.lookX * 0.4f, ey + ry * 0.3f, 1.3f, fill)
            outline.strokeWidth = 2.2f; oval.set(ex - 11f, ey - ry, ex + 11f, ey + ry); c.drawOval(oval, outline); outline.strokeWidth = OW
        }
    }

    override fun drawBrows(c: Canvas, p: Pose) {
        stroke.shader = null; stroke.color = SCALE_DARK; stroke.strokeWidth = 3.4f
        for (s in intArrayOf(-1, 1)) {
            c.save(); c.translate(s * 17f + p.lookX * 0.6f, -67f + p.browY); c.rotate(-s * p.browAngle)
            c.drawLine(-7f, 1f, 7f, -1f, stroke)
            c.restore()
        }
    }

    /** Two nostrils on the snout, with small smoke puffs drifting up now and then. */
    override fun drawNose(c: Canvas, p: Pose) {
        val x = p.lookX * 0.5f
        fill.shader = null; fill.color = INK
        oval.set(x - 9f, -31f, x - 4f, -27f); c.drawOval(oval, fill)
        oval.set(x + 4f, -31f, x + 9f, -27f); c.drawOval(oval, fill)
        val puff = maxOf(p.dvSmoke.coerceIn(0f, 1f), idlePuff())
        if (puff > 0.02f) {
            fill.color = Color.rgb(0xC8, 0xC4, 0xC0)
            for (i in 0..2) {
                val f = (now * 0.8f + i / 3f) % 1f
                fill.alpha = (170 * puff * (1f - f)).toInt()
                c.drawCircle(x + (if (i % 2 == 0) -7f else 7f) + 4f * sin(now * 3f + i), -34f - 26f * f, 3f + 5f * f, fill)
            }
            fill.alpha = 255
        }
    }

    /** About every 9 s a little puff of smoke from the nose (a pure function of time). */
    private fun idlePuff(): Float {
        val ph = (now % 9f) / 9f
        return if (ph > 0.86f) sin((ph - 0.86f) / 0.14f * Math.PI.toFloat()) else 0f
    }

    /** A wide happy mouth with two tiny fangs; a little flame in it during the fire breath. */
    override fun drawMouth(c: Canvas, p: Pose) {
        val x = p.lookX * 0.5f
        val o = p.mouthOpen.coerceIn(0f, 1.2f)
        if (o > 0.12f) {
            oval.set(x - 9f, -22f, x + 9f, -18f + 12f * o)
            fill.shader = null; fill.color = Color.rgb(0x8E, 0x1B, 0x2A); c.drawOval(oval, fill)
            val fl = p.dvSpell.coerceIn(0f, 1f)
            if (fl > 0.02f) {
                fill.color = DragonFx.FLAME_MID; fill.alpha = (255 * fl).toInt(); c.drawCircle(x, -18f + 6f * o, 5f * o + 2f, fill)
                fill.color = DragonFx.FLAME_CORE; c.drawCircle(x, -18f + 6f * o, 2.6f * o + 1f, fill); fill.alpha = 255
            }
            outline.strokeWidth = 2f; c.drawOval(oval, outline); outline.strokeWidth = OW
        } else {
            stroke.shader = null; stroke.color = INK; stroke.strokeWidth = 2.6f
            val sm = p.mouthSmile.coerceIn(-1f, 1f) * 6f
            tmp.reset(); tmp.moveTo(x - 11f, -21f); tmp.quadTo(x, -21f + sm, x + 11f, -21f); c.drawPath(tmp, stroke)
        }
        // two tiny fangs
        fill.shader = null; fill.color = Color.WHITE
        for (s in intArrayOf(-1, 1)) { tmp.reset(); tmp.moveTo(x + s * 6f - 2f, -21f + (if (o > 0.12f) 0f else 0.25f * p.mouthSmile.coerceIn(0f, 1f) * 6f)); tmp.lineTo(x + s * 6f, -16.5f); tmp.lineTo(x + s * 6f + 2f, -21f); tmp.close(); c.drawPath(tmp, fill) }
    }

    override fun drawHeadExtras(c: Canvas, p: Pose, t: Float) {
        drawHorns(c)
    }

    /** Two short curved orange horns and a soft spike on top. */
    private fun drawHorns(c: Canvas) {
        for (s in intArrayOf(-1, 1)) {
            tmp.reset()
            tmp.moveTo(s * 13f, -78f)
            tmp.quadTo(s * 16f, -96f, s * 28f, -100f)
            tmp.quadTo(s * 22f, -90f, s * 25f, -76f)
            tmp.close()
            fill.shader = null; fill.color = HORN; c.drawPath(tmp, fill); outline.strokeWidth = 2.2f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        }
        tmp.reset(); tmp.moveTo(-6f, -80f); tmp.lineTo(0f, -91f); tmp.lineTo(6f, -80f); tmp.close()
        fill.color = SPIKE; c.drawPath(tmp, fill); outline.strokeWidth = 2f; c.drawPath(tmp, outline); outline.strokeWidth = OW
    }

    override fun drawBack(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        outline.color = INK
        drawLegs(c, rig)
        drawTorso(c, rig)
        drawDragonTail(c, rig, p)
        c.save(); c.concat(rig.head); c.scale(HEAD_SCALE, HEAD_SCALE)
        drawHeadShape(c, false); drawHorns(c)
        c.restore()
        drawWings(c, rig)
        drawArms(c, rig)
    }
}

/** Pori peeking out of the edge tab: teal head with a horn and frill, a big amber eye and the snout into the screen. */
object DragonPeek : PeekFace("dragon") {
    override fun drawFace(c: Canvas, wear: Wear?, s: State) {
        val tw = s.tw; val cy = s.cy
        val bob = if (s.peeking) sin(s.t * 5f) * 0.06f * tw else 0f
        // horn and frill
        fill(DragonRenderer.HORN)
        path.reset(); path.moveTo(-0.05f * tw, cy - 0.5f * tw + bob); path.quadTo(0.05f * tw, cy - 1.0f * tw + bob, 0.32f * tw, cy - 0.95f * tw + bob)
        path.quadTo(0.12f * tw, cy - 0.8f * tw + bob, 0.2f * tw, cy - 0.48f * tw + bob); path.close(); c.drawPath(path, paint)
        fill(DragonRenderer.SCALE); c.drawCircle(0f, cy + bob, tw * 0.62f, paint)
        // snout into the screen with two nostrils
        fill(DragonRenderer.SCALE_LIGHT); r.set(0.2f * tw, cy + 0.02f * tw + bob, 0.85f * tw, cy + 0.44f * tw + bob); c.drawOval(r, paint)
        fill(DragonRenderer.INK); c.drawCircle(0.6f * tw, cy + 0.14f * tw + bob, 0.045f * tw, paint); c.drawCircle(0.74f * tw, cy + 0.17f * tw + bob, 0.045f * tw, paint)
        // one big eye
        val y = cy - 0.2f * tw + bob
        fill(Color.WHITE); c.drawCircle(0.22f * tw + s.look * 0.5f, y, 0.17f * tw, paint)
        if (s.blink) { fill(DragonRenderer.INK); c.drawRect(0.08f * tw, y - 0.7f * s.density, 0.38f * tw, y + 0.7f * s.density, paint) }
        else {
            fill(Color.rgb(0xF5, 0xA6, 0x23)); c.drawCircle(0.25f * tw + s.look * 0.5f, y, 0.12f * tw, paint)
            fill(Color.rgb(0x1A, 0x12, 0x10)); c.drawCircle(0.26f * tw + s.look * 0.5f, y, 0.07f * tw, paint)
            fill(Color.WHITE); c.drawCircle(0.29f * tw + s.look * 0.5f, y - 0.05f * tw, 0.03f * tw, paint)
        }
        // a puff of smoke from the nose while peeking
        if (s.peeking) {
            val f = (s.t * 0.7f) % 1f
            fill(Color.argb((150 * (1f - f)).toInt(), 0xC8, 0xC4, 0xC0)); c.drawCircle(0.85f * tw + 0.2f * tw * f, cy + 0.05f * tw - 0.4f * tw * f + bob, (0.06f + 0.1f * f) * tw, paint)
        }
    }
}
