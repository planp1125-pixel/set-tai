package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.combo.monkeycompanion.character.Wear
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * v10.109 Veera (id "veera"): an ORIGINAL chibi silambam girl, not based on any real person or film character. Big
 * head with a side-swept fringe and a high ponytail, a red cloth headband knotted at the side with two tails that fly
 * when she spins, big determined eyes and a little black pottu. A saffron knee-length top with maroon borders and side
 * slits, a black waist sash knotted at her left hip, maroon training pants gathered at the ankle with black bands, bare
 * feet, red cloth wrist bands. Her kambu: a bamboo stick with darker node rings and brass caps at both ends.
 *
 * Legs are two-bone IK with the feet planted (as Natya's), so her low stances come from Pose.bodyY. The stick comes from
 * Pose.kbS / kbC / kbGrip / kbLen / kbBlur / kbFire; dvAura = a glow on the stick (wind-up), dvSpell = whirlwind lines,
 * hmHatTip = the catch sparkle. All motion is a pure function of time (no RNG).
 */
class VeeraRenderer : V1014BodyRenderer() {
    companion object {
        val SKIN = Color.rgb(0xB8, 0x7A, 0x52)
        val SKIN_SHADE = Color.rgb(0x8C, 0x55, 0x34)
        val SKIN_LIGHT = Color.rgb(0xD8, 0xA0, 0x76)
        val HAIR = Color.rgb(0x16, 0x10, 0x12)
        val HAIR_SHINE = Color.rgb(0x4A, 0x3A, 0x44)
        val SAFFRON = Color.rgb(0xFF, 0x8C, 0x1A)
        val SAFFRON_DARK = Color.rgb(0xD8, 0x66, 0x0C)
        val SAFFRON_LIGHT = Color.rgb(0xFF, 0xB2, 0x5A)
        val MAROON = Color.rgb(0x8A, 0x16, 0x2C)
        val MAROON_DARK = Color.rgb(0x5E, 0x0C, 0x1C)
        val MAROON_LIGHT = Color.rgb(0xB0, 0x34, 0x4C)
        val SASH = Color.rgb(0x1C, 0x18, 0x1E)
        val SASH_LIGHT = Color.rgb(0x44, 0x3C, 0x48)
        val BAND = Color.rgb(0xE0, 0x1E, 0x2A)
        val BAND_DARK = Color.rgb(0xA8, 0x10, 0x1E)
        val BAMBOO = Color.rgb(0xD8, 0xAE, 0x62)
        val BAMBOO_DARK = Color.rgb(0x9C, 0x72, 0x30)
        val BAMBOO_LIGHT = Color.rgb(0xF2, 0xD6, 0x96)
        val BRASS = Color.rgb(0xE8, 0xB8, 0x2A)
        val BRASS_DARK = Color.rgb(0xA8, 0x7A, 0x10)
        val GOLD = Color.rgb(0xF5, 0xC2, 0x30)
        val FIRE_OUT = Color.rgb(0xFF, 0x5A, 0x14)
        val FIRE_MID = Color.rgb(0xFF, 0xA0, 0x1E)
        val FIRE_IN = Color.rgb(0xFF, 0xF0, 0x8A)
        val WIND = Color.rgb(0xC8, 0xE8, 0xFF)
        const val HIP_JX = 8.5f
        const val THIGH = 14.6f
        const val SHIN = 14.6f
        const val ANKLE_Y = 25.6f
        const val HEAD_SCALE = 1.2f
        const val HEAD_DROP = 5f
        /** The kambu's length in rig units (a chibi stick, about forehead-high on her). */
        const val STICK = 84f
    }
    override val skin = SKIN
    override val skinShade = SKIN_SHADE
    override val hair = HAIR
    override val headScale: Float = HEAD_SCALE
    override val headDrop: Float = HEAD_DROP
    override val glintEye: FloatArray? = floatArrayOf(10.5f, -34.5f, 0.9f)
    private val BOX = floatArrayOf(-50f, -100f, 50f, 6f)
    override val faceBox: FloatArray get() = BOX

    private val faceOval = Path().apply {
        moveTo(0f, -66f)
        cubicTo(17f, -66f, 27f, -54f, 27f, -38f)
        cubicTo(27f, -24f, 16f, -12f, 0f, -8.5f)
        cubicTo(-16f, -12f, -27f, -24f, -27f, -38f)
        cubicTo(-27f, -54f, -17f, -66f, 0f, -66f)
        close()
    }
    private val faceShader = RadialGradient(-6f, -46f, 40f, intArrayOf(SKIN_LIGHT, SKIN, SKIN_SHADE), floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP)
    private val hipsInv = Matrix()
    private val pt = FloatArray(2)
    private val knee = FloatArray(4)
    private val ankle = FloatArray(4)
    private val hipJ = FloatArray(4)
    /** This frame's wrists in hips space (left x,y, right x,y). */
    private val wrist = FloatArray(4)

    /** How hard she is spinning right now (ponytail and headband tails fly out). */
    private val spinning: Float get() = maxOf(pose.kbBlur, pose.kbFire).coerceIn(0f, 1f)

    override fun drawJets(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit

    override fun drawBehind(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        pushBody(c, rig, p)
        c.save(); c.concat(rig.head); c.translate(0f, HEAD_DROP); c.scale(HEAD_SCALE, HEAD_SCALE)
        fill.shader = null; fill.color = HAIR
        oval.set(-29f, -68f, 29f, -24f); c.drawOval(oval, fill)
        ponytail(c, t)
        if (on("headband")) bandTails(c, t)
        c.restore()
        if (p.kbBehind > 0.5f) { wristsNow(rig); drawStick(c, rig, t) }
    }

    private fun wristsNow(rig: MonkeyRig) {
        if (!rig.hips.invert(hipsInv)) return
        for ((i, m) in arrayOf(rig.armLFore, rig.armRFore).withIndex()) {
            pt[0] = 0f; pt[1] = rig.foreLen + 2.5f; m.mapPoints(pt); hipsInv.mapPoints(pt)
            wrist[i * 2] = pt[0]; wrist[i * 2 + 1] = pt[1]
        }
    }

    /** A high ponytail tied with a red band; it swings with her and streams out when she spins. */
    private fun ponytail(c: Canvas, t: Float) {
        val e = spinning
        val sw = (6f + 8f * e) * sin(t * (3.2f + 6f * e))
        val out = 10f * e
        tmp.reset(); tmp.moveTo(-5f, -70f)
        tmp.cubicTo(-3f, -88f, 16f + sw, -92f, 26f + sw + out, -80f)
        tmp.cubicTo(36f + sw * 1.3f + out * 1.6f, -66f, 33f + sw * 1.6f + out * 2f, -48f, 26f + sw * 1.8f + out * 2.2f, -38f)
        tmp.cubicTo(25f + sw + out, -54f, 21f + sw * 0.6f + out * 0.6f, -70f, 9f, -76f)
        tmp.cubicTo(6f, -75f, 4f, -73f, 5f, -68f); tmp.close()
        fill.shader = null; fill.color = HAIR; c.drawPath(tmp, fill)
        outline.strokeWidth = 1.8f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        stroke.shader = null; stroke.color = HAIR_SHINE; stroke.strokeWidth = 1.5f
        tmp.reset(); tmp.moveTo(5f, -82f); tmp.quadTo(20f + sw, -86f, 27f + sw * 1.3f + out, -68f); c.drawPath(tmp, stroke)
    }

    /** The headband's two loose tails, flying out from the knot above her right ear. */
    private fun bandTails(c: Canvas, t: Float) {
        val e = spinning
        for (k in 0..1) {
            val ph = t * (5f + 7f * e) + k * 1.3f
            val len = 18f + 5f * k + 10f * e
            val wv = (3f + 2f * e) * sin(ph)
            val ax = 25f; val ay = -56f + k * 3f
            val ang = 0.25f + 0.25f * k - 0.5f * e
            val ex = ax + len * cos(ang); val ey = ay + len * sin(ang) + 6f
            tmp.reset(); tmp.moveTo(ax, ay - 2.4f)
            tmp.quadTo((ax + ex) / 2f, (ay + ey) / 2f - 4f + wv, ex, ey + wv * 0.6f)
            tmp.lineTo(ex - 2f, ey + 4f + wv * 0.6f)
            tmp.quadTo((ax + ex) / 2f, (ay + ey) / 2f + 1.5f + wv, ax, ay + 2.4f); tmp.close()
            fill.shader = null; fill.color = if (k == 0) BAND else BAND_DARK; c.drawPath(tmp, fill)
            outline.strokeWidth = 1.3f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        }
    }

    // ------------------------------------------------------------------ legs

    private fun solveLegs() {
        val p = pose
        val planted = abs(p.bodyRot) < 30f
        for (i in 0..1) {
            val s = if (i == 0) -1f else 1f
            val swing = Math.toRadians((if (i == 0) p.legLSwing else p.legRSwing).toDouble()).toFloat()
            val lift = if (i == 0) p.legLLift else p.legRLift
            val hx = s * HIP_JX; val hy = -2f
            val reach = THIGH + SHIN
            var ax: Float; var ay: Float
            if (planted) {
                ax = s * (HIP_JX - 4.5f + (THIGH + SHIN) * 0.94f * sin(swing))
                ay = minOf(ANKLE_Y - p.bodyY, hy + 27.6f * cos(swing) + 0.01f) - lift
            } else {
                ax = hx + s * reach * sin(swing); ay = hy + reach * cos(swing) - lift
            }
            var dx = ax - hx; var dy = ay - hy
            var d = hypot(dx, dy)
            if (d > reach - 0.05f) { val k = (reach - 0.05f) / d; dx *= k; dy *= k; d = reach - 0.05f; ax = hx + dx; ay = hy + dy }
            if (d < 4f) d = 4f
            // v10.114.2: the knees open out less than Natya's dancer turnout (an athlete's bend); the rest of the bend
            // goes toward the viewer, so it only shortens the leg
            val h = 0.6f * sqrt(maxOf(0f, THIGH * THIGH - (d / 2f) * (d / 2f)))
            var nx = dy / d; var ny = -dx / d
            if (nx * s < 0f) { nx = -nx; ny = -ny }
            knee[i * 2] = hx + dx / 2f + nx * h; knee[i * 2 + 1] = hy + dy / 2f + ny * h
            ankle[i * 2] = ax; ankle[i * 2 + 1] = ay
            hipJ[i * 2] = hx; hipJ[i * 2 + 1] = hy
        }
    }

    override fun drawLegs(c: Canvas, rig: MonkeyRig) {
        solveLegs()
        c.save(); c.concat(rig.hips)
        // loose maroon training pants, gathered at the ankle
        stroke.shader = null; stroke.color = OUTLINE
        for (i in 0..1) {
            stroke.strokeWidth = 11.5f + 2 * OW; c.drawLine(hipJ[i * 2], hipJ[i * 2 + 1], knee[i * 2], knee[i * 2 + 1], stroke)
            stroke.strokeWidth = 10f + 2 * OW; c.drawLine(knee[i * 2], knee[i * 2 + 1], ankle[i * 2], ankle[i * 2 + 1] - 2f, stroke)
        }
        for (i in 0..1) {
            stroke.color = MAROON; stroke.strokeWidth = 11.5f; c.drawLine(hipJ[i * 2], hipJ[i * 2 + 1], knee[i * 2], knee[i * 2 + 1], stroke)
            stroke.strokeWidth = 10f; c.drawLine(knee[i * 2], knee[i * 2 + 1], ankle[i * 2], ankle[i * 2 + 1] - 2f, stroke)
            // a soft fold line down the front
            stroke.color = MAROON_LIGHT; stroke.strokeWidth = 1.2f
            c.drawLine(hipJ[i * 2] * 1.1f, hipJ[i * 2 + 1] + 4f, knee[i * 2] * 0.98f, knee[i * 2 + 1], stroke)
        }
        for (i in 0..1) feet(c, i)
        c.restore()
    }

    /** A bare foot with a black cloth band where the pants are gathered. */
    private fun feet(c: Canvas, i: Int) {
        val p = pose
        val s = if (i == 0) -1f else 1f
        val kx = knee[i * 2]; val ky = knee[i * 2 + 1]; val ax = ankle[i * 2]; val ay = ankle[i * 2 + 1]
        val ang = Math.toDegrees(atan2((ax - kx).toDouble(), (ay - ky).toDouble())).toFloat()
        c.save(); c.translate(ax, ay + 3f)
        if (ay < ANKLE_Y - p.bodyY - 2f) c.rotate(s * (if (pose.legLSwing + pose.legRSwing < 30f) 12f else 55f), 0f, -2f)   // v10.114.5 a step stays flat; only a big kick points the toes
        fill.shader = null; fill.color = SKIN
        tmp.reset(); tmp.moveTo(-3.5f * s, -3f); tmp.quadTo(-4.5f * s, 3.4f, 1f * s, 3.4f); tmp.lineTo(7.5f * s, 3.2f)
        tmp.quadTo(10.5f * s, 2.6f, 9f * s, -0.4f); tmp.quadTo(4f * s, -2.4f, 3f * s, -3.4f); tmp.close()
        c.drawPath(tmp, fill); outline.strokeWidth = 1.5f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        c.restore()
        c.save(); c.translate(ax, ay); c.rotate(-ang)
        fill.color = SASH; oval.set(-6.4f, -5.5f, 6.4f, -0.8f); c.drawRoundRect(oval, 2f, 2f, fill)
        outline.strokeWidth = 1.2f; c.drawRoundRect(oval, 2f, 2f, outline); outline.strokeWidth = OW
        c.restore()
    }

    // ------------------------------------------------------------------ torso

    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        c.save(); c.concat(rig.hips)
        // the saffron top's skirt part, to mid-thigh, with side slits (two flaps that swing with her steps)
        val sw = 0.25f * (knee[2] - 12f)
        for (side in intArrayOf(-1, 1)) {
            val kx = if (side < 0) knee[0] else knee[2]
            tmp.reset(); tmp.moveTo(side * 2f, -12f); tmp.lineTo(side * 18f, -12f)
            tmp.quadTo(side * 20f + 0.3f * (kx - side * 12f), 2f, side * 17f + 0.45f * (kx - side * 12f), 12f)
            tmp.lineTo(side * 1f + 0.2f * sw * side, 12.5f); tmp.close()
            fill.shader = null; fill.color = if (side < 0) SAFFRON_DARK else SAFFRON; c.drawPath(tmp, fill)
            outline.strokeWidth = 1.5f; c.drawPath(tmp, outline); outline.strokeWidth = OW
            stroke.shader = null; stroke.color = MAROON; stroke.strokeWidth = 2.4f
            c.drawLine(side * 17f + 0.45f * (kx - side * 12f), 11f, side * 1.5f, 11.2f, stroke)
        }
        c.save(); c.scale(0.8f, 1f)
        fill.shader = null; fill.color = SAFFRON; c.drawPath(suit, fill)
        c.save(); c.clipPath(suit)
        // a little shade on her left side and a maroon V neckline with a border
        fill.color = SAFFRON_DARK; c.drawRect(-30f, -60f, -16f, 10f, fill)
        tmp.reset(); tmp.moveTo(-11f, -60f); tmp.lineTo(0f, -44f); tmp.lineTo(11f, -60f); tmp.close()
        fill.color = SKIN; c.drawPath(tmp, fill)
        stroke.shader = null; stroke.color = MAROON; stroke.strokeWidth = 3f
        tmp.reset(); tmp.moveTo(-12f, -60f); tmp.lineTo(0f, -43f); tmp.lineTo(12f, -60f); c.drawPath(tmp, stroke)
        stroke.color = GOLD; stroke.strokeWidth = 1f
        tmp.reset(); tmp.moveTo(-14f, -59f); tmp.lineTo(0f, -40f); tmp.lineTo(14f, -59f); c.drawPath(tmp, stroke)
        // little woven checks near the hem
        fill.color = SAFFRON_LIGHT
        for ((x, y) in arrayOf(-8f to -26f, 6f to -30f, -2f to -20f, 12f to -22f)) c.drawCircle(x, y, 1f, fill)
        c.restore()
        c.drawPath(suit, outline)
        c.restore()
        if (on("sash")) sash(c)
        c.restore()
    }

    /** The black waist sash, knotted at her left hip with two ends hanging down. */
    private fun sash(c: Canvas) {
        fill.shader = null; fill.color = SASH
        tmp.reset(); tmp.moveTo(-19.5f, -16f); tmp.quadTo(0f, -12f, 19.5f, -16f); tmp.lineTo(19f, -9f); tmp.quadTo(0f, -5f, -19f, -9f); tmp.close()
        c.drawPath(tmp, fill); outline.strokeWidth = 1.3f; c.drawPath(tmp, outline)
        stroke.shader = null; stroke.color = SASH_LIGHT; stroke.strokeWidth = 1f
        tmp.reset(); tmp.moveTo(-17f, -13f); tmp.quadTo(0f, -9f, 17f, -13f); c.drawPath(tmp, stroke)
        val sway = 2.5f * sin(now * 3f) + 6f * spinning * sin(now * 9f)
        for (k in 0..1) {
            val x0 = -15f + k * 2.5f
            tmp.reset(); tmp.moveTo(x0 - 2f, -9f); tmp.lineTo(x0 + 2.5f, -9f)
            tmp.quadTo(x0 + 2f + sway * 0.5f, 0f, x0 + 1.5f - k * 3f + sway, 9f + 2f * k)
            tmp.lineTo(x0 - 2.5f - k * 3f + sway, 8f + 2f * k)
            tmp.quadTo(x0 - 3f + sway * 0.5f, 0f, x0 - 2f, -9f); tmp.close()
            fill.color = SASH; c.drawPath(tmp, fill); c.drawPath(tmp, outline)
        }
        fill.color = SASH; c.drawCircle(-15f, -11f, 3.6f, fill); c.drawCircle(-15f, -11f, 3.6f, outline)
        outline.strokeWidth = OW
    }

    // ------------------------------------------------------------------ arms

    override fun drawArms(c: Canvas, rig: MonkeyRig) {
        val sleeve = rig.upperLen * 0.62f
        for (pass in arrayOf(true, false)) {
            limb(c, rig.armLUpper, rig.upperLen, 7f, SKIN, pass); limb(c, rig.armLFore, rig.foreLen, 6.6f, SKIN, pass)
            limb(c, rig.armRUpper, rig.upperLen, 7f, SKIN, pass); limb(c, rig.armRFore, rig.foreLen, 6.6f, SKIN, pass)
        }
        // short saffron sleeves with a maroon edge
        for (m in arrayOf(rig.armLUpper, rig.armRUpper)) {
            limb(c, m, sleeve, 9.4f, SAFFRON, true); limb(c, m, sleeve, 9.4f, SAFFRON, false)
            c.save(); c.concat(m)
            stroke.shader = null; stroke.color = MAROON; stroke.strokeWidth = 2.4f; c.drawLine(-4.7f, sleeve, 4.7f, sleeve, stroke)
            c.restore()
        }
        // red cloth wrist bands
        for (m in arrayOf(rig.armLFore, rig.armRFore)) {
            c.save(); c.concat(m)
            stroke.color = BAND; stroke.strokeWidth = 3.4f; c.drawLine(-3.9f, rig.foreLen - 3.5f, 3.9f, rig.foreLen - 3.5f, stroke)
            c.restore()
        }
        wristsNow(rig)   // where the wrists are this frame (hips space), for the stick and the fists
        fists(c, rig, false)
    }

    /** Her two fists (drawn again over the stick where she grips it). */
    private fun fists(c: Canvas, rig: MonkeyRig, gripOnly: Boolean) {
        val g = grip
        c.save(); c.concat(rig.hips)
        for (i in 0..1) {
            val holding = (i == 1 && g in 1..4 && g != 3) || (g == 3)
            if (gripOnly && !holding) continue
            val x = wrist[i * 2]; val y = wrist[i * 2 + 1]
            fill.shader = null; fill.color = SKIN
            oval.set(x - 4.6f, y - 4.2f, x + 4.6f, y + 4.4f); c.drawOval(oval, fill)
            outline.strokeWidth = 1.5f; c.drawOval(oval, outline)
            stroke.shader = null; stroke.color = SKIN_SHADE; stroke.strokeWidth = 0.8f
            c.drawLine(x - 2.6f, y - 0.5f, x + 2.6f, y - 0.5f, stroke); c.drawLine(x - 2.2f, y + 1.8f, x + 2.2f, y + 1.8f, stroke)
            outline.strokeWidth = OW
        }
        c.restore()
    }

    private val grip: Int get() = if (!on("kambu")) 0 else (pose.kbGrip + 0.5f).toInt()

    // ------------------------------------------------------------------ the kambu

    /** The stick in hips space: center, unit direction (toward the "top" tip), half length. */
    private fun stickGeom(out: FloatArray): Boolean {
        val p = pose
        val g = grip
        if (g == 0) return false
        val a = atan2(p.kbS, p.kbC)
        var dx = sin(a); var dy = -cos(a)
        val half = STICK / 2f * p.kbLen.coerceIn(0.2f, 1f)
        val cx: Float; val cy: Float
        when (g) {
            1 -> {   // planted upright beside her right foot, the hand on it
                dx = 0.04f; dy = -1f
                val floor = ANKLE_Y - p.bodyY + 5f
                cx = wrist[2] + 2f; cy = floor - STICK / 2f
                out[0] = cx; out[1] = cy; out[2] = dx; out[3] = dy; out[4] = STICK / 2f; return true
            }
            3 -> { cx = (wrist[0] + wrist[2]) / 2f; cy = (wrist[1] + wrist[3]) / 2f }
            4 -> { cx = wrist[2] + dx * 20f; cy = wrist[3] + dy * 20f }
            else -> { cx = wrist[2]; cy = wrist[3] }
        }
        out[0] = cx; out[1] = cy; out[2] = dx; out[3] = dy; out[4] = half
        return true
    }
    private val geom = FloatArray(5)

    private fun drawStick(c: Canvas, rig: MonkeyRig, t: Float) {
        if (!stickGeom(geom)) return
        val p = pose
        val cx = geom[0]; val cy = geom[1]; val dx = geom[2]; val dy = geom[3]; val half = geom[4]
        c.save(); c.concat(rig.hips)
        val blur = p.kbBlur.coerceIn(0f, 1f); val fire = p.kbFire.coerceIn(0f, 1f)
        val a = atan2(dx, -dy)
        if (blur > 0.05f && grip != 1) {
            // the blurred disc the spinning stick sweeps, and ghost sticks trailing behind it
            fill.shader = RadialGradient(cx, cy, half + 4f, intArrayOf(Color.argb((40 * blur).toInt(), 0xF2, 0xD6, 0x96), Color.argb((90 * blur).toInt(), 0xF2, 0xD6, 0x96), Color.argb(0, 0xF2, 0xD6, 0x96)),
                floatArrayOf(0f, 0.85f, 1f), Shader.TileMode.CLAMP)
            oval.set(cx - half - 4f, cy - (half + 4f) * p.kbLen.coerceIn(0.35f, 1f), cx + half + 4f, cy + (half + 4f) * p.kbLen.coerceIn(0.35f, 1f))
            c.drawOval(oval, fill); fill.shader = null
            for (k in 5 downTo 1) {
                val ga = a - k * 0.32f
                val gx = sin(ga); val gy = -cos(ga)
                stroke.shader = null; stroke.color = BAMBOO_LIGHT; stroke.alpha = (120 * blur * (1f - k / 6f)).toInt(); stroke.strokeWidth = 5f
                c.drawLine(cx - gx * half, cy - gy * half, cx + gx * half, cy + gy * half, stroke)
            }
            stroke.alpha = 255
            // swoosh arcs at the tips
            stroke.color = Color.WHITE; stroke.alpha = (170 * blur).toInt(); stroke.strokeWidth = 2f
            val deg = Math.toDegrees(a.toDouble()).toFloat() - 90f
            oval.set(cx - half - 3f, cy - half - 3f, cx + half + 3f, cy + half + 3f)
            c.drawArc(oval, deg - 70f, 60f, false, stroke); c.drawArc(oval, deg + 110f, 60f, false, stroke)
            stroke.alpha = 255
        }
        if (fire > 0.02f && grip != 1) fireRing(c, cx, cy, half, a, fire, t)
        if (p.dvAura > 0.02f) {
            fill.shader = RadialGradient(cx, cy, half * 1.3f, intArrayOf(Color.argb((150 * p.dvAura).toInt(), 255, 236, 150), Color.argb(0, 255, 236, 150)), null, Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, half * 1.3f, fill); fill.shader = null
        }
        stickBody(c, cx - dx * half, cy - dy * half, cx + dx * half, cy + dy * half)
        if (fire > 0.02f && grip != 1) { tipFlame(c, cx + dx * half, cy + dy * half, a, fire, t, 0); tipFlame(c, cx - dx * half, cy - dy * half, a + Math.PI.toFloat(), fire, t, 1) }
        c.restore()
    }

    /** The bamboo stick itself: outline, bamboo with node rings, a light streak and brass caps. */
    fun stickBody(c: Canvas, x0: Float, y0: Float, x1: Float, y1: Float) {
        stroke.shader = null
        stroke.color = OUTLINE; stroke.strokeWidth = 4.6f + 2f * 1.6f; c.drawLine(x0, y0, x1, y1, stroke)
        stroke.color = BAMBOO; stroke.strokeWidth = 4.6f; c.drawLine(x0, y0, x1, y1, stroke)
        val len = hypot(x1 - x0, y1 - y0).coerceAtLeast(0.01f)
        val ux = (x1 - x0) / len; val uy = (y1 - y0) / len
        stroke.color = BAMBOO_LIGHT; stroke.strokeWidth = 1.3f
        c.drawLine(x0 + ux * 6f - uy * 1.1f, y0 + uy * 6f + ux * 1.1f, x1 - ux * 6f - uy * 1.1f, y1 - uy * 6f + ux * 1.1f, stroke)
        stroke.color = BAMBOO_DARK; stroke.strokeWidth = 1.4f
        for (k in 1..4) {
            val f = k / 5f
            val nx = x0 + (x1 - x0) * f; val ny = y0 + (y1 - y0) * f
            c.drawLine(nx - uy * 2.6f, ny + ux * 2.6f, nx + uy * 2.6f, ny - ux * 2.6f, stroke)
        }
        for ((ex, ey, s) in arrayOf(Triple(x0, y0, 1f), Triple(x1, y1, -1f))) {
            stroke.color = OUTLINE; stroke.strokeWidth = 5.6f + 2f * 1.4f
            c.drawLine(ex, ey, ex + ux * s * 5f, ey + uy * s * 5f, stroke)
            stroke.color = BRASS; stroke.strokeWidth = 5.6f
            c.drawLine(ex, ey, ex + ux * s * 5f, ey + uy * s * 5f, stroke)
            stroke.color = BRASS_DARK; stroke.strokeWidth = 1f
            val mx = ex + ux * s * 3.4f; val my = ey + uy * s * 3.4f
            c.drawLine(mx - uy * 2.8f, my + ux * 2.8f, mx + uy * 2.8f, my - ux * 2.8f, stroke)
        }
    }

    /** The blazing ring a fire-tipped stick draws as it spins. */
    private fun fireRing(c: Canvas, cx: Float, cy: Float, half: Float, a: Float, e: Float, t: Float) {
        val r = half + 2f
        val ry = r * pose.kbLen.coerceIn(0.35f, 1f)
        stroke.shader = null
        oval.set(cx - r, cy - ry, cx + r, cy + ry)
        stroke.color = FIRE_OUT; stroke.alpha = (130 * e).toInt(); stroke.strokeWidth = 9f; c.drawOval(oval, stroke)
        stroke.color = FIRE_MID; stroke.alpha = (200 * e).toInt(); stroke.strokeWidth = 5f; c.drawOval(oval, stroke)
        stroke.color = FIRE_IN; stroke.alpha = (230 * e).toInt(); stroke.strokeWidth = 2f; c.drawOval(oval, stroke)
        // sparks flying off the ring
        for (i in 0 until 10) {
            val ph = (t * 1.6f + i / 10f) % 1f
            val ang = i * 0.628f + t * 3f
            val rr = r + 4f + 22f * ph
            fill.shader = null; fill.color = if (i % 2 == 0) FIRE_IN else FIRE_MID; fill.alpha = (255 * e * (1f - ph)).toInt()
            c.drawCircle(cx + cos(ang) * rr, cy + sin(ang) * rr * (ry / r), 1.6f * (1f - ph) + 0.5f, fill)
        }
        stroke.alpha = 255; fill.alpha = 255
    }

    /** A flame at one tip, streaming back against the spin. */
    private fun tipFlame(c: Canvas, x: Float, y: Float, a: Float, e: Float, t: Float, seed: Int) {
        val fl = 1f + 0.18f * sin(t * 30f + seed * 2f)
        c.save(); c.translate(x, y); c.rotate(Math.toDegrees(a.toDouble()).toFloat() - 90f)
        for ((col, sc) in arrayOf(FIRE_OUT to 1f, FIRE_MID to 0.7f, FIRE_IN to 0.42f)) {
            tmp.reset(); tmp.moveTo(0f, -5f * sc); tmp.quadTo(-12f * sc * fl, -6f * sc, -20f * sc * fl, 0f)
            tmp.quadTo(-12f * sc * fl, 6f * sc, 0f, 5f * sc); tmp.quadTo(4f * sc, 0f, 0f, -5f * sc); tmp.close()
            fill.shader = null; fill.color = col; fill.alpha = (235 * e).toInt(); c.drawPath(tmp, fill)
        }
        fill.alpha = 255
        c.restore()
    }

    // ------------------------------------------------------------------ head

    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) {
        fill.shader = null; fill.color = SKIN_SHADE
        oval.set(-5.2f, -14f, 5.2f, 5f); c.drawRoundRect(oval, 4f, 4f, fill)
        fill.color = SKIN; oval.set(-4.7f, -14f, 4.7f, 3.5f); c.drawRoundRect(oval, 4f, 4f, fill)
        for (s in intArrayOf(-1, 1)) {
            fill.color = SKIN; oval.set(s * 26.5f - 4f, -42f, s * 26.5f + 4f, -32f); c.drawOval(oval, fill)
            outline.strokeWidth = 1.4f; c.drawOval(oval, outline); outline.strokeWidth = OW
            fill.color = GOLD; c.drawCircle(s * 26.8f, -30.5f, 1.8f, fill)   // little gold studs
        }
        fill.shader = faceShader; c.drawPath(faceOval, fill); fill.shader = null
        outline.strokeWidth = 2f; c.drawPath(faceOval, outline); outline.strokeWidth = OW
        // hair: smooth sides pulled up to the ponytail, and a side-swept fringe over the forehead
        fill.color = HAIR
        for (s in floatArrayOf(-1f, 1f)) {
            tmp.reset(); tmp.moveTo(0f, -68f)
            tmp.cubicTo(s * 14f, -69f, s * 30f, -60f, s * 29f, -40f)
            tmp.quadTo(s * 28f, -35f, s * 25.5f, -33f)
            tmp.quadTo(s * 24.5f, -46f, s * 18f, -54f)
            tmp.cubicTo(s * 12f, -60f, s * 5f, -62f, 0f, -62f)
            tmp.close()
            c.drawPath(tmp, fill); outline.strokeWidth = 1.6f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        }
        tmp.reset(); tmp.moveTo(-24f, -50f)
        tmp.cubicTo(-22f, -66f, 10f, -70f, 24f, -54f)
        tmp.quadTo(18f, -52f, 14f, -46f)        // fringe tips, swept to her left
        tmp.quadTo(10f, -52f, 4f, -50f)
        tmp.quadTo(2f, -47f, -2f, -45f)
        tmp.quadTo(-6f, -51f, -12f, -48f)
        tmp.quadTo(-16f, -46f, -19f, -42f)
        tmp.quadTo(-21f, -47f, -24f, -50f); tmp.close()
        c.drawPath(tmp, fill); outline.strokeWidth = 1.5f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        stroke.shader = null; stroke.color = HAIR_SHINE; stroke.strokeWidth = 1.5f
        tmp.reset(); tmp.moveTo(-14f, -60f); tmp.quadTo(0f, -64f, 14f, -58f); c.drawPath(tmp, stroke)
        // a little black pottu
        fill.color = Color.rgb(0x1A, 0x10, 0x12); c.drawCircle(-5f, -42.5f, 1.4f, fill)
    }

    /** The red headband across her forehead, knotted above the right ear (wardrobe "headband"). */
    override fun drawHeadExtras(c: Canvas, p: Pose, t: Float) {
        // the ponytail band at the crown
        fill.shader = null; fill.color = BAND
        oval.set(-6.5f, -76f, 7.5f, -67f); c.drawOval(oval, fill); outline.strokeWidth = 1.2f; c.drawOval(oval, outline); outline.strokeWidth = OW
        if (!on("headband")) return
        tmp.reset(); tmp.moveTo(-27.5f, -54f); tmp.quadTo(0f, -68f, 27.5f, -54f); tmp.lineTo(27f, -48.5f); tmp.quadTo(0f, -62f, -27f, -48.5f); tmp.close()
        fill.color = BAND; c.drawPath(tmp, fill); outline.strokeWidth = 1.4f; c.drawPath(tmp, outline)
        stroke.shader = null; stroke.color = BAND_DARK; stroke.strokeWidth = 0.9f
        tmp.reset(); tmp.moveTo(-26f, -51.5f); tmp.quadTo(0f, -64.5f, 26f, -51.5f); c.drawPath(tmp, stroke)
        fill.color = BAND_DARK; c.drawCircle(26f, -52f, 3.6f, fill); c.drawCircle(26f, -52f, 3.6f, outline)
        outline.strokeWidth = OW
    }

    override fun drawCheeks(c: Canvas, p: Pose) = cuteGirlCheeks(c, p)
    override fun drawBrows(c: Canvas, p: Pose) {
        // a touch bolder than the other girls: determined, slightly angled
        stroke.shader = null; stroke.color = HAIR; stroke.strokeWidth = 2.1f
        for (s in intArrayOf(-1, 1)) {
            c.save(); c.translate(s * 10.5f + p.lookX * 0.6f, -44.5f + p.browY * 0.7f); c.rotate(-s * (p.browAngle * 0.8f + 4f))
            tmp.reset(); tmp.moveTo(-4.4f, 1f); tmp.quadTo(0f, -1.6f, 4.4f, 0.4f); c.drawPath(tmp, stroke)
            c.restore()
        }
    }
    override fun drawNose(c: Canvas, p: Pose) = cuteGirlNose(c, p, SKIN_SHADE)
    override fun drawMouth(c: Canvas, p: Pose) = cuteGirlMouth(c, p)
    override fun drawEyes(c: Canvas, p: Pose) = cuteGirlEyes(c, p)

    // ------------------------------------------------------------------ fx

    override fun drawFront(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        if (p.dvSpell > 0.02f) wind(c, rig, p.dvSpell.coerceIn(0f, 1f), t, true)
        if (p.kbBehind <= 0.5f) drawStick(c, rig, t)
        if (grip != 0) fists(c, rig, true)
        if (p.dvSpell > 0.02f) wind(c, rig, p.dvSpell.coerceIn(0f, 1f), t, false)
        if (p.hmHatTip > 0.02f) catchSparkle(c, rig, p.hmHatTip.coerceIn(0f, 1f), t)
        popBody(c)
    }

    /** Whirlwind: pale wind streaks swirling round her (back half behind the stick, front half in front). */
    private fun wind(c: Canvas, rig: MonkeyRig, e: Float, t: Float, back: Boolean) {
        c.save(); c.concat(rig.hips)
        stroke.shader = null; stroke.color = WIND; stroke.strokeWidth = 2.2f
        for (i in 0 until 6) {
            val y = 10f - i * 17f
            val r = 34f + 6f * (i % 3) + 4f * e
            val start = ((t * 260f + i * 61f) % 360f)
            oval.set(-r, y - r * 0.28f, r, y + r * 0.28f)
            val inBack = (start % 360f) > 180f
            if (inBack != back) continue
            stroke.alpha = (200 * e).toInt()
            c.drawArc(oval, start, 70f, false, stroke)
        }
        stroke.alpha = 255
        c.restore()
    }

    /** The catch: a bright star where the stick slaps into her hand. */
    private fun catchSparkle(c: Canvas, rig: MonkeyRig, e: Float, t: Float) {
        c.save(); c.concat(rig.hips)
        val x = wrist[2]; val y = wrist[3]
        stroke.shader = null; stroke.color = Color.rgb(0xFF, 0xE6, 0x8A); stroke.strokeWidth = 2f; stroke.alpha = (230 * e).toInt()
        for (i in 0 until 8) {
            val a = i * 0.785f
            val r0 = 8f + 6f * (1f - e); val r1 = r0 + 8f * e
            c.drawLine(x + cos(a) * r0, y + sin(a) * r0, x + cos(a) * r1, y + sin(a) * r1, stroke)
        }
        stroke.alpha = 255
        fill.shader = RadialGradient(x, y, 14f, intArrayOf(Color.argb((220 * e).toInt(), 255, 255, 230), Color.argb(0, 255, 255, 230)), null, Shader.TileMode.CLAMP)
        c.drawCircle(x, y, 14f, fill); fill.shader = null
        c.restore()
    }
}

/** The edge-hide peek: her face lying on its side, the fringe, the red headband and the ponytail. */
object VeeraPeek : PeekFace("veera") {
    override fun drawFace(c: Canvas, wear: Wear?, s: State) {
        val tw = s.tw; val cy = s.cy
        val bob = if (s.peeking) sin(s.t * 6f) * 0.08f * tw else 0f
        fill(VeeraRenderer.HAIR)
        r.set(-0.95f * tw, cy - 0.12f * tw + bob, -0.4f * tw, cy + 0.12f * tw + bob); c.drawOval(r, paint)   // the ponytail, behind
        fill(VeeraRenderer.HAIR); r.set(-0.5f * tw, cy - 0.52f * tw + bob, 0.1f * tw, cy + 0.52f * tw + bob); c.drawOval(r, paint)
        fill(VeeraRenderer.SKIN); r.set(-0.4f * tw, cy - 0.46f * tw + bob, 0.44f * tw, cy + 0.44f * tw + bob); c.drawOval(r, paint)
        if (wear == null || wear.has("headband")) { fill(VeeraRenderer.BAND); r.set(-0.3f * tw, cy - 0.46f * tw + bob, -0.16f * tw, cy + 0.46f * tw + bob); c.drawRect(r, paint) }
        fill(VeeraRenderer.HAIR); r.set(-0.16f * tw, cy - 0.3f * tw + bob, -0.06f * tw, cy + 0.36f * tw + bob); c.drawOval(r, paint)   // the fringe
        for (i in 0..1) {
            val y = eyeY(s, i) + bob
            fill(Color.rgb(0x2A, 0x18, 0x10)); c.drawCircle(0.25f * tw + s.look * 0.5f, y, if (s.blink) 0.02f * tw else 0.085f * tw, paint)
            if (!s.blink) { fill(Color.WHITE); c.drawCircle(0.22f * tw + s.look * 0.5f, y - 0.03f * tw, 0.025f * tw, paint) }
        }
    }
}
