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
 * v10.98 Thapaal: an ORIGINAL chibi postman parrot (a green Indian parakeet) on the shared biped rig. Round green head,
 * big shiny eyes with an orange ring, a red hooked beak, a black-and-pink neck ring, a khaki postman cap with a red
 * band and a brass badge, a brown satchel on a strap, feathered wings for arms (they flap harder while flying), thin
 * pink-grey legs and a long blue-tipped tail.
 * Pose slots he reads: dvFire = flap speed (0 calm .. 1 flying, the wing swipe sets it), dvSpell = the letter
 * (0..1: out of the satchel, opened, read), dvClone = song notes, surfSpray = falling feathers. No RNG.
 */
class ParrotRenderer : MonkeyRenderer() {
    companion object {
        val GREEN = Color.rgb(0x3F, 0xB5, 0x4A)
        val GREEN_LIGHT = Color.rgb(0x8F, 0xDB, 0x6A)
        val GREEN_DARK = Color.rgb(0x27, 0x87, 0x33)
        val BELLY = Color.rgb(0xC8, 0xEE, 0x7A)
        val TIP = Color.rgb(0x2E, 0x8B, 0xC0)
        val BEAK = Color.rgb(0xE5, 0x39, 0x35)
        val BEAK_DARK = Color.rgb(0xA8, 0x1C, 0x1C)
        val RING = Color.rgb(0x1B, 0x1B, 0x1B)
        val RING_PINK = Color.rgb(0xF4, 0x8F, 0xB1)
        val EYE_RING = Color.rgb(0xFF, 0xA7, 0x26)
        val KHAKI = Color.rgb(0xC9, 0xA6, 0x6B)
        val KHAKI_DARK = Color.rgb(0x9C, 0x7B, 0x45)
        val BAND = Color.rgb(0xD3, 0x2F, 0x2F)
        val BRASS = Color.rgb(0xFF, 0xC8, 0x3D)
        val BAG = Color.rgb(0x8D, 0x5A, 0x2B)
        val BAG_DARK = Color.rgb(0x5D, 0x3A, 0x1A)
        val LEGS = Color.rgb(0xB8, 0x9A, 0x9A)
        val LEGS_DARK = Color.rgb(0x8A, 0x70, 0x70)
        val PAPER = Color.rgb(0xFF, 0xF8, 0xE7)
        val INK = Color.rgb(0x1E, 0x3A, 0x22)
        const val HEAD_SCALE = 1.14f
    }

    init { outline.color = INK }

    override val angerFlush: Boolean get() = false

    override val faceBox: FloatArray = floatArrayOf(-44f * HEAD_SCALE, -100f * HEAD_SCALE, 44f * HEAD_SCALE, 6f * HEAD_SCALE)

    private val headShader = RadialGradient(-12f, -56f, 52f, intArrayOf(GREEN_LIGHT, GREEN, GREEN_DARK), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
    private val bodyShader = RadialGradient(-8f, -36f, 50f, intArrayOf(GREEN_LIGHT, GREEN, GREEN_DARK), floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP)

    /** Egg-shaped bird body (hips space). */
    private val torso = Path().apply {
        moveTo(0f, -56f)
        cubicTo(20f, -56f, 30f, -36f, 29f, -14f)
        cubicTo(28f, 6f, 16f, 14f, 0f, 14f)
        cubicTo(-16f, 14f, -28f, 6f, -29f, -14f)
        cubicTo(-30f, -36f, -20f, -56f, 0f, -56f)
        close()
    }
    private val wing = Path()
    private val neck = Path()

    /** Wing beat (degrees) on top of the rig's arm angle: calm flutter at rest, fast and wide while flying. */
    private fun flapDeg(): Float {
        val f = pose.dvFire.coerceIn(0f, 1f)
        val airborne = pose.shadow < 0.05f
        val hz = 4f + 14f * f + if (airborne) 4f else 0f
        val amp = 6f + 26f * f + if (airborne) 8f else 0f
        return amp * sin(now * hz)
    }

    override fun drawBehind(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) { outline.color = INK; drawTailFeathers(c, rig, p) }

    /**
     * A fan of three long tapered tail feathers from under the body (the middle one longest, a parakeet's tail),
     * green fading to blue at the tips, each with a centre shaft; they sway gently and flutter in flight.
     */
    private fun drawTailFeathers(c: Canvas, rig: MonkeyRig, p: Pose) {
        c.save(); c.concat(rig.hips)
        val sway = 5f * sin(now * 1.7f) + 10f * p.dvFire.coerceIn(0f, 1f) * sin(now * 9f)
        for (i in intArrayOf(-1, 1, 0)) {
            val len = if (i == 0) 56f else 46f   // v10.99.6: shorter, so the tail never pokes out of the window bottom
            val spread = i * 9f
            val sw = sway * (if (i == 0) 1f else 0.8f)
            val w = if (i == 0) 8f else 7f
            tmp.reset()
            tmp.moveTo(spread * 0.3f - w * 0.6f, 4f)
            tmp.cubicTo(spread - w, 26f, spread + sw - w * 0.7f, len - 18f, spread + sw, len)
            tmp.cubicTo(spread + sw + w * 0.7f, len - 18f, spread + w, 26f, spread * 0.3f + w * 0.6f, 4f)
            tmp.close()
            fill.shader = null; fill.color = if (i == 0) GREEN else GREEN_DARK; c.drawPath(tmp, fill)
            c.save(); c.clipRect(-60f, len - 24f, 60f, len + 4f); fill.color = TIP; c.drawPath(tmp, fill); c.restore()
            stroke.shader = null; stroke.color = INK; stroke.alpha = 90; stroke.strokeWidth = 1.2f
            c.drawLine(spread * 0.3f, 8f, spread + sw, len - 4f, stroke); stroke.alpha = 255
            outline.strokeWidth = 2.2f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        }
        c.restore()
    }

    /** A thin bird limb (pink-grey) with the dark outline. */
    private fun bLimb(c: Canvas, m: Matrix, len: Float, w: Float, col: Int) {
        c.save(); c.concat(m)
        stroke.shader = null
        stroke.color = INK; stroke.strokeWidth = w + 2 * OW; c.drawLine(0f, 0f, 0f, len, stroke)
        stroke.color = col; stroke.strokeWidth = w; c.drawLine(0f, 0f, 0f, len, stroke)
        c.restore()
    }

    /** Short scaly legs and real parrot feet: two toes forward, two back, curled (zygodactyl), tiny dark claws. */
    override fun drawLegs(c: Canvas, rig: MonkeyRig) {
        val legLen = LEG * 0.6f
        bLimb(c, rig.legL, legLen, 6.5f, LEGS); bLimb(c, rig.legR, legLen, 6.5f, LEGS)
        for (leg in arrayOf(rig.legL, rig.legR)) {
            c.save(); c.concat(leg)
            val fy = legLen
            stroke.shader = null
            for ((dx, curl) in arrayOf(7f to 1f, 4f to 1f, -6f to -1f, -3f to -1f)) {
                tmp.reset(); tmp.moveTo(0f, fy); tmp.quadTo(dx * 1.2f, fy + 3f, dx + curl * 2f, fy + 7f)
                stroke.color = INK; stroke.strokeWidth = 4f + 2 * OW; c.drawPath(tmp, stroke)
                stroke.color = LEGS; stroke.strokeWidth = 4f; c.drawPath(tmp, stroke)
                fill.shader = null; fill.color = INK; c.drawCircle(dx + curl * 2f, fy + 8f, 1.4f, fill)
            }
            stroke.color = LEGS_DARK; stroke.strokeWidth = 1f
            for (i in 1..2) { val y = legLen * (0.3f * i); c.drawLine(-2.5f, y, 2.5f, y, stroke) }
            c.restore()
        }
    }

    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        c.save(); c.concat(rig.hips)
        fill.shader = bodyShader; c.drawPath(torso, fill); fill.shader = null
        // soft light belly
        fill.color = BELLY; oval.set(-17f, -40f, 17f, 10f); c.drawOval(oval, fill)
        stroke.shader = null; stroke.color = GREEN; stroke.strokeWidth = 1.6f
        for (i in 0..2) { val y = -28f + i * 11f; tmp.reset(); tmp.moveTo(-9f, y); tmp.quadTo(0f, y + 5f, 9f, y); c.drawPath(tmp, stroke) }
        c.drawPath(torso, outline)
        c.restore()
    }

    /** The postman's satchel: a strap across the chest and a brown bag on the hip (an envelope peeks out). */
    override fun drawTorsoExtras(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        if (!has("bag")) return
        c.save(); c.concat(rig.hips)
        stroke.shader = null; stroke.color = BAG_DARK; stroke.strokeWidth = 5f
        c.drawLine(-20f, -50f, 18f, -6f, stroke)
        fill.shader = null; fill.color = BAG
        oval.set(8f, -14f, 34f, 10f); c.drawRoundRect(oval, 5f, 5f, fill); c.drawRoundRect(oval, 5f, 5f, outline)
        if (p.dvSpell < 0.05f) { fill.color = PAPER; oval.set(12f, -19f, 28f, -11f); c.drawRect(oval, fill); c.drawRect(oval, outline) }
        fill.color = BAG_DARK; oval.set(8f, -14f, 34f, -3f); c.drawRoundRect(oval, 5f, 5f, fill); c.drawRoundRect(oval, 5f, 5f, outline)
        fill.color = BRASS; c.drawCircle(21f, -4f, 2.4f, fill)
        c.restore()
    }

    /** Feathered wings for arms: a long leaf along the whole arm, blue flight feathers at the tip, beating on top. */
    override fun drawArms(c: Canvas, rig: MonkeyRig) {
        val len = rig.upperLen + rig.foreLen * 0.85f
        val a = flapDeg()
        for ((m, s) in arrayOf(rig.armLUpper to 1f, rig.armRUpper to -1f)) {
            c.save(); c.concat(m); c.rotate(s * a)
            wing.reset()
            wing.moveTo(0f, -5f)
            wing.cubicTo(15f, 4f, 16f, len * 0.6f, 7f, len + 6f)
            wing.lineTo(4f, len + 16f); wing.lineTo(0f, len + 7f); wing.lineTo(-4f, len + 14f); wing.lineTo(-7f, len + 4f)
            wing.cubicTo(-13f, len * 0.5f, -11f, 3f, 0f, -5f)
            wing.close()
            fill.shader = null; fill.color = GREEN; c.drawPath(wing, fill)
            // lighter shoulder feathers (coverts) with a scalloped lower edge
            c.save(); c.clipPath(wing)
            fill.color = GREEN_LIGHT; oval.set(-14f, -10f, 16f, len * 0.42f); c.drawOval(oval, fill)
            fill.color = GREEN
            for (i in -1..1) c.drawCircle(i * 6f + 1f, len * 0.42f + 2f, 5f, fill)
            c.restore()
            fill.color = TIP
            c.save(); c.clipRect(-30f, len - 6f, 30f, len + 30f); c.drawPath(wing, fill); c.restore()
            stroke.shader = null; stroke.color = GREEN_DARK; stroke.strokeWidth = 1.8f
            for (i in 1..3) { val y = len * (0.25f + 0.2f * i); c.drawLine(-6f, y, 8f, y + 6f, stroke) }
            outline.strokeWidth = 2.4f; c.drawPath(wing, outline); outline.strokeWidth = OW
            c.restore()
        }
    }

    /** No monkey tail: the bird's tail is drawn behind the body. */
    override fun drawTail(c: Canvas, rig: MonkeyRig) {}

    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) {
        c.scale(HEAD_SCALE, HEAD_SCALE)
        drawHeadShape(c)
    }

    private fun drawHeadShape(c: Canvas) {
        drawNeck(c)
        fill.shader = headShader; oval.set(-36f, -80f, 36f, -2f); c.drawOval(oval, fill); fill.shader = null
        c.drawOval(oval, outline)
    }

    /**
     * v10.98.1 a real bird neck: a short, thick feathered neck that flows from under the head into the body (no
     * "ball on a stick" gap), with the black-and-pink ring wrapped round it below the face. Bottom edge unlined so
     * it melts into the chest.
     */
    private fun drawNeck(c: Canvas) {
        neck.reset()
        neck.moveTo(-25f, -30f)
        neck.cubicTo(-28f, -10f, -29f, 8f, -24f, 24f)
        neck.lineTo(24f, 24f)
        neck.cubicTo(29f, 8f, 28f, -10f, 25f, -30f)
        neck.close()
        fill.shader = null; fill.color = GREEN; c.drawPath(neck, fill)
        // light throat feathers running down into the belly
        fill.color = BELLY; oval.set(-13f, -4f, 13f, 30f); c.drawOval(oval, fill)
        stroke.shader = null; stroke.color = GREEN; stroke.strokeWidth = 1.4f
        for (i in 0..1) { val y = 10f + i * 7f; tmp.reset(); tmp.moveTo(-6f, y); tmp.quadTo(0f, y + 3f, 6f, y); c.drawPath(tmp, stroke) }
        // side outlines only
        tmp.reset(); tmp.moveTo(-25f, -30f); tmp.cubicTo(-28f, -10f, -29f, 8f, -24f, 24f); c.drawPath(tmp, outline)
        tmp.reset(); tmp.moveTo(25f, -30f); tmp.cubicTo(28f, -10f, 29f, 8f, 24f, 24f); c.drawPath(tmp, outline)
        // the ring around the neck, curving with it
        stroke.color = RING; stroke.strokeWidth = 4f
        tmp.reset(); tmp.moveTo(-27f, -1f); tmp.quadTo(0f, 12f, 27f, -1f); c.drawPath(tmp, stroke)
        stroke.color = RING_PINK; stroke.strokeWidth = 2.6f
        tmp.reset(); tmp.moveTo(-27f, 4f); tmp.quadTo(0f, 17f, 27f, 4f); c.drawPath(tmp, stroke)
    }

    override fun drawCheeks(c: Canvas, p: Pose) {
        fill.shader = null; fill.color = GREEN_LIGHT; fill.alpha = 170
        c.drawCircle(-22f, -28f, 7f, fill); c.drawCircle(22f, -28f, 7f, fill); fill.alpha = 255
    }

    override val glintEye: FloatArray? = floatArrayOf(15f, -48f, 1.1f)

    /** Big round eyes with an orange ring and a dark shiny pupil. */
    override fun drawEyes(c: Canvas, p: Pose) {
        for (s in intArrayOf(-1, 1)) {
            val ex = s * 15f + p.lookX * 0.8f
            val ey = -45f + p.lookY * 0.7f
            if ((s < 0 && p.wink > 0.5f) || p.eyesHappy > 0.5f) {
                stroke.shader = null; stroke.color = INK; stroke.strokeWidth = 3f
                tmp.reset(); tmp.moveTo(ex - 8f, ey + 3f); tmp.quadTo(ex, ey - 8f, ex + 8f, ey + 3f); c.drawPath(tmp, stroke)
                continue
            }
            val open = p.eyeOpen.coerceIn(0f, 1.4f)
            if (open < 0.15f) {
                stroke.shader = null; stroke.color = INK; stroke.strokeWidth = 3f
                tmp.reset(); tmp.moveTo(ex - 8f, ey); tmp.quadTo(ex, ey + 4f, ex + 8f, ey); c.drawPath(tmp, stroke)
                continue
            }
            val ry = 11f * open
            fill.shader = null; fill.color = EYE_RING; oval.set(ex - 12.5f, ey - ry - 1.5f, ex + 12.5f, ey + ry + 1.5f); c.drawOval(oval, fill)
            fill.color = Color.WHITE; oval.set(ex - 10f, ey - ry * 0.9f, ex + 10f, ey + ry * 0.9f); c.drawOval(oval, fill)
            fill.color = Color.rgb(0x15, 0x12, 0x10)
            oval.set(ex - 6.5f + p.lookX * 0.4f, ey - ry * 0.62f, ex + 6.5f + p.lookX * 0.4f, ey + ry * 0.62f); c.drawOval(oval, fill)
            fill.color = Color.WHITE; c.drawCircle(ex + 2.5f + p.lookX * 0.4f, ey - ry * 0.3f, 2.6f, fill)
            outline.strokeWidth = 2f; oval.set(ex - 12.5f, ey - ry - 1.5f, ex + 12.5f, ey + ry + 1.5f); c.drawOval(oval, outline); outline.strokeWidth = OW
        }
    }

    /** Little feather brows. */
    override fun drawBrows(c: Canvas, p: Pose) {
        stroke.shader = null; stroke.color = GREEN_DARK; stroke.strokeWidth = 3f
        for (s in intArrayOf(-1, 1)) {
            c.save(); c.translate(s * 16f + p.lookX * 0.6f, -61f + p.browY); c.rotate(-s * p.browAngle)
            c.drawLine(-6f, 1f, 6f, -1f, stroke)
            c.restore()
        }
    }

    /** The red hooked upper beak (the lower beak is the mouth). */
    override fun drawNose(c: Canvas, p: Pose) {
        val x = p.lookX * 0.5f
        tmp.reset()
        tmp.moveTo(x - 10f, -34f)
        tmp.cubicTo(x - 8f, -40f, x + 8f, -40f, x + 10f, -34f)
        tmp.cubicTo(x + 11f, -24f, x + 7f, -14f, x + 1f, -11f)
        tmp.cubicTo(x - 1f, -16f, x - 7f, -22f, x - 10f, -34f)
        tmp.close()
        fill.shader = null; fill.color = BEAK; c.drawPath(tmp, fill)
        outline.strokeWidth = 2f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        fill.color = Color.WHITE; fill.alpha = 120; c.drawCircle(x - 4f, -33f, 2.2f, fill); fill.alpha = 255
        fill.color = BEAK_DARK; c.drawCircle(x + 4f, -35.5f, 1.3f, fill)   // the nostril
    }

    /** The darker lower beak: tucked under at rest, drops open to talk and sing. */
    override fun drawMouth(c: Canvas, p: Pose) {
        val x = p.lookX * 0.5f
        val o = (p.mouthOpen.coerceIn(0f, 1.2f)) * 7f
        tmp.reset()
        tmp.moveTo(x - 7f, -24f)
        tmp.quadTo(x - 6f, -16f + o, x - 1f, -15f + o)
        tmp.quadTo(x + 3f, -18f + o * 0.6f, x + 4f, -22f)
        tmp.close()
        fill.shader = null; fill.color = BEAK_DARK; c.drawPath(tmp, fill)
        outline.strokeWidth = 1.8f; c.drawPath(tmp, outline); outline.strokeWidth = OW
    }

    override fun drawHeadExtras(c: Canvas, p: Pose, t: Float) {
        if (has("cap")) drawCap(c)
        val n = p.dvClone.coerceIn(0f, 1f)
        if (n > 0.02f) drawNotes(c, n)
    }

    /** Khaki postman cap: a round crown, a front peak, a red band and a brass badge. */
    private fun drawCap(c: Canvas) {
        fill.shader = null; fill.color = KHAKI
        tmp.reset(); tmp.moveTo(-30f, -66f); tmp.cubicTo(-30f, -92f, 30f, -92f, 30f, -66f); tmp.close()
        c.drawPath(tmp, fill); c.drawPath(tmp, outline)
        fill.color = BAND; oval.set(-30f, -71f, 30f, -64f); c.drawRect(oval, fill); c.drawRect(oval, outline)
        fill.color = KHAKI_DARK
        tmp.reset(); tmp.moveTo(-26f, -65f); tmp.quadTo(0f, -56f, 30f, -64f); tmp.quadTo(8f, -61f, -26f, -65f); tmp.close()
        c.drawPath(tmp, fill); c.drawPath(tmp, outline)
        fill.color = BRASS; c.drawCircle(0f, -78f, 4.2f, fill); c.drawCircle(0f, -78f, 4.2f, outline)
    }

    /** Music notes floating up from the beak while he sings. */
    private fun drawNotes(c: Canvas, k: Float) {
        for (i in 0..2) {
            val ph = ((now * 0.9f + i / 3f) % 1f)
            val x = 22f + 14f * ph + 6f * sin(now * 4f + i)
            val y = -26f - 46f * ph
            val a = (255 * k * (1f - ph)).toInt().coerceIn(0, 255)
            fill.shader = null; fill.color = if (i == 1) BAND else GREEN_DARK; fill.alpha = a
            oval.set(x - 4.5f, y - 3.5f, x + 4.5f, y + 3.5f); c.drawOval(oval, fill)
            stroke.shader = null; stroke.color = fill.color; stroke.alpha = a; stroke.strokeWidth = 2f
            c.drawLine(x + 4f, y, x + 4f, y - 14f, stroke); c.drawLine(x + 4f, y - 14f, x + 10f, y - 11f, stroke)
            stroke.alpha = 255; fill.alpha = 255
        }
    }

    /** The letter (held up by the wing) and the falling feathers, in front of everything. */
    override fun drawFront(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        if (has("bag") && p.backView < 0.5f) {   // the satchel strap crosses the chest, over the neck feathers
            c.save(); c.concat(rig.hips)
            stroke.shader = null; stroke.color = BAG_DARK; stroke.strokeWidth = 5f
            c.drawLine(-21f, -46f, 14f, -12f, stroke)
            stroke.color = BAG; stroke.strokeWidth = 2f; c.drawLine(-21f, -46f, 14f, -12f, stroke)
            fill.shader = null; fill.color = BRASS; c.drawCircle(-12f, -37f, 2f, fill)
            c.restore()
        }
        val l = p.dvSpell.coerceIn(0f, 1f)
        if (l > 0.02f) drawLetter(c, rig, l)
        val f = p.surfSpray.coerceIn(0f, 1f)
        if (f > 0.02f) drawFeathers(c, rig, f)
    }

    /** 0..0.3 out of the bag, 0.3..0.55 the flap opens, 0.55..1 the letter slides up for reading. */
    private fun drawLetter(c: Canvas, rig: MonkeyRig, k: Float) {
        c.save(); c.concat(rig.hips)
        val rise = (k / 0.3f).coerceIn(0f, 1f)
        val x = 22f + 12f * rise; val y = -6f - 70f * rise
        c.translate(x, y); c.rotate(-8f * rise)
        val sc = 0.7f + 0.5f * rise; c.scale(sc, sc)
        val open = ((k - 0.3f) / 0.25f).coerceIn(0f, 1f)
        val read = ((k - 0.55f) / 0.45f).coerceIn(0f, 1f)
        fill.shader = null
        if (read > 0f) {   // the letter slides up out of the envelope
            fill.color = Color.WHITE; oval.set(-14f, -12f - 18f * read, 14f, 6f); c.drawRect(oval, fill); c.drawRect(oval, outline)
            stroke.shader = null; stroke.color = Color.rgb(0x90, 0x90, 0xA0); stroke.strokeWidth = 1.4f
            for (i in 0..2) { val ly = -8f - 18f * read + i * 5f; c.drawLine(-9f, ly, 9f - i * 3f, ly, stroke) }
        }
        fill.color = PAPER; oval.set(-18f, -12f, 18f, 12f); c.drawRect(oval, fill); c.drawRect(oval, outline)
        // flap: a closed V that folds up and back when opened
        tmp.reset(); tmp.moveTo(-18f, -12f); tmp.lineTo(0f, -12f + 12f * (1f - 2f * open)); tmp.lineTo(18f, -12f)
        stroke.shader = null; stroke.color = INK; stroke.strokeWidth = 1.8f; c.drawPath(tmp, stroke)
        if (open < 0.5f) { fill.color = BAND; c.drawCircle(0f, -2f, 3.4f, fill) }   // red wax seal
        c.restore()
    }

    /** Green feathers fluttering down around him (deterministic paths). */
    private fun drawFeathers(c: Canvas, rig: MonkeyRig, k: Float) {
        c.save(); c.concat(rig.hips)
        for (i in 0 until 8) {
            val ph = ((now * 0.6f + i / 8f) % 1f)
            val x = (i - 3.5f) * 15f + 12f * sin(now * 2.6f + i * 1.7f)
            val y = -90f + 130f * ph
            val a = (255 * k * (1f - ph * 0.6f)).toInt().coerceIn(0, 255)
            c.save(); c.translate(x, y); c.rotate(40f * sin(now * 3f + i))
            fill.shader = null; fill.color = if (i % 3 == 0) TIP else GREEN; fill.alpha = a
            oval.set(-3f, -9f, 3f, 9f); c.drawOval(oval, fill)
            stroke.shader = null; stroke.color = GREEN_DARK; stroke.alpha = a; stroke.strokeWidth = 1.2f; c.drawLine(0f, -9f, 0f, 11f, stroke)
            stroke.alpha = 255; fill.alpha = 255
            c.restore()
        }
        c.restore()
    }

    override fun drawBack(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        outline.color = INK
        drawTailFeathers(c, rig, p)
        drawLegs(c, rig)
        drawTorso(c, rig)
        c.save(); c.concat(rig.head); c.scale(HEAD_SCALE, HEAD_SCALE)
        drawHeadShape(c)
        if (has("cap")) drawCap(c)
        c.restore()
        drawArms(c, rig)
    }
}

/** Thapaal peeking out of the edge tab: green head and neck ring, postman cap, a big ringed eye and the hooked beak. */
object ParrotPeek : PeekFace("parrot") {
    override fun drawFace(c: Canvas, wear: Wear?, s: State) {
        val tw = s.tw; val cy = s.cy
        val bob = if (s.peeking) sin(s.t * 7f) * 0.07f * tw else 0f
        val y0 = cy + bob
        // green head with a lighter cheek, and the black-and-pink ring under it
        fill(ParrotRenderer.GREEN); c.drawCircle(0f, y0, tw * 0.6f, paint)
        fill(ParrotRenderer.GREEN_LIGHT); c.drawCircle(0.18f * tw, y0 + 0.16f * tw, 0.2f * tw, paint)
        stroke(ParrotRenderer.RING, 0.07f * tw); r.set(-0.55f * tw, y0 - 0.1f * tw, 0.5f * tw, y0 + 0.62f * tw); c.drawArc(r, 20f, 120f, false, paint)
        stroke(ParrotRenderer.RING_PINK, 0.04f * tw); r.set(-0.55f * tw, y0 - 0.02f * tw, 0.5f * tw, y0 + 0.7f * tw); c.drawArc(r, 25f, 110f, false, paint)
        // hooked red beak into the screen, darker lower beak
        fill(ParrotRenderer.BEAK_DARK)
        path.reset(); path.moveTo(0.42f * tw, y0 + 0.1f * tw); path.quadTo(0.62f * tw, y0 + 0.2f * tw, 0.52f * tw, y0 + 0.32f * tw); path.lineTo(0.38f * tw, y0 + 0.22f * tw); path.close(); c.drawPath(path, paint)
        fill(ParrotRenderer.BEAK)
        path.reset(); path.moveTo(0.36f * tw, y0 - 0.14f * tw); path.quadTo(0.95f * tw, y0 - 0.12f * tw, 0.7f * tw, y0 + 0.3f * tw)
        path.quadTo(0.66f * tw, y0 + 0.1f * tw, 0.4f * tw, y0 + 0.12f * tw); path.close(); c.drawPath(path, paint)
        // one big eye with the orange ring
        val ey = y0 - 0.18f * tw; val ex = 0.16f * tw + s.look * 0.5f
        fill(ParrotRenderer.EYE_RING); c.drawCircle(ex, ey, 0.15f * tw, paint)
        if (s.blink) { fill(ParrotRenderer.INK); c.drawRect(ex - 0.12f * tw, ey - 0.7f * s.density, ex + 0.12f * tw, ey + 0.7f * s.density, paint) }
        else {
            fill(Color.WHITE); c.drawCircle(ex, ey, 0.115f * tw, paint)
            fill(Color.rgb(0x15, 0x12, 0x10)); c.drawCircle(ex + 0.02f * tw, ey, 0.07f * tw, paint)
            fill(Color.WHITE); c.drawCircle(ex + 0.05f * tw, ey - 0.04f * tw, 0.025f * tw, paint)
        }
        if (wear?.has("cap") != false) {   // khaki cap: crown, red band, the peak out over the beak and a brass badge
            fill(ParrotRenderer.KHAKI); r.set(-0.62f * tw, y0 - 0.78f * tw, 0.42f * tw, y0 - 0.22f * tw); c.drawArc(r, 180f, 180f, true, paint)
            fill(ParrotRenderer.BAND); c.drawRect(-0.6f * tw, y0 - 0.56f * tw, 0.42f * tw, y0 - 0.44f * tw, paint)
            fill(ParrotRenderer.KHAKI_DARK)
            path.reset(); path.moveTo(0.1f * tw, y0 - 0.48f * tw); path.quadTo(0.6f * tw, y0 - 0.5f * tw, 0.72f * tw, y0 - 0.36f * tw); path.lineTo(0.2f * tw, y0 - 0.4f * tw); path.close(); c.drawPath(path, paint)
            fill(ParrotRenderer.BRASS); c.drawCircle(-0.1f * tw, y0 - 0.64f * tw, 0.06f * tw, paint)
        }
    }
    override val wardrobeShown = setOf("cap")
}
