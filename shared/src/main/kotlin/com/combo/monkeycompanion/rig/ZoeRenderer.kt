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
 * v10.114 Zoe (id "zoe"): an ORIGINAL chibi street artist girl, not based on any real person or character. Big head
 * with a dark chin-length bob, blunt bangs and one pink streak, a teal cap worn backwards (the strap gap at her
 * forehead, the brim peeking out behind), big sparkly eyes, a yellow paint smudge on her cheek. A purple bandana with
 * white dots round her neck (Pose.spMask pulls it up over her nose), a yellow tee with white stripes under denim
 * dungaree shorts splashed with paint, a hip pouch with two spare cans, striped knee socks and chunky red high-tops.
 *
 * Her spray can sits in her right fist along the forearm (nozzle out), from Pose.spCan / spHue / spShake (rattle lines) /
 * spSpray (a mist puff at the nozzle; the long mist to the wall is ZoeFx.beam) / spPeek (turned round to her eye) /
 * spJet (spraying backwards). spFace = the pink splat on her face, spKneel = down on one knee, spShades = her shades.
 * [nozzleX] / [nozzleY] = the nozzle in view space this frame (for the full-screen mist). Legs are two-bone IK with the
 * feet planted (as Veera's). All motion is a pure function of time (no RNG).
 */
class ZoeRenderer : V1014BodyRenderer() {
    companion object {
        val SKIN = Color.rgb(0xC4, 0x8A, 0x62)
        val SKIN_SHADE = Color.rgb(0x96, 0x60, 0x40)
        val SKIN_LIGHT = Color.rgb(0xE0, 0xAE, 0x86)
        val HAIR = Color.rgb(0x2A, 0x1A, 0x1E)
        val HAIR_SHINE = Color.rgb(0x5C, 0x44, 0x4E)
        val STREAK = Color.rgb(0xFF, 0x5C, 0xA8)
        val CAP = Color.rgb(0x1E, 0xB4, 0xAE)
        val CAP_DARK = Color.rgb(0x12, 0x7E, 0x7A)
        val CAP_LIGHT = Color.rgb(0x6A, 0xDE, 0xD8)
        val TEE = Color.rgb(0xFF, 0xD2, 0x3A)
        val TEE_DARK = Color.rgb(0xE8, 0xAE, 0x1C)
        val DENIM = Color.rgb(0x3E, 0x6E, 0xC8)
        val DENIM_DARK = Color.rgb(0x2A, 0x4E, 0x96)
        val DENIM_LIGHT = Color.rgb(0x7E, 0xA6, 0xE8)
        val BANDANA = Color.rgb(0x8A, 0x4F, 0xE0)
        val BANDANA_DARK = Color.rgb(0x64, 0x34, 0xAC)
        val SHOE = Color.rgb(0xE8, 0x2C, 0x3C)
        val SHOE_DARK = Color.rgb(0xA8, 0x16, 0x26)
        val SOLE = Color.rgb(0xF6, 0xF4, 0xF0)
        val SOCK_STRIPE = Color.rgb(0x1E, 0xB4, 0xAE)
        val POUCH = Color.rgb(0x4A, 0x36, 0x2E)
        val POUCH_LIGHT = Color.rgb(0x70, 0x56, 0x48)
        val SILVER = Color.rgb(0xC8, 0xCE, 0xD8)
        val SILVER_DARK = Color.rgb(0x84, 0x8C, 0x9A)
        val GOLD = Color.rgb(0xF5, 0xC2, 0x30)
        const val HIP_JX = 8.5f
        const val THIGH = 14.6f
        const val SHIN = 14.6f
        const val ANKLE_Y = 25.6f
        const val HEAD_SCALE = 1.2f
        const val HEAD_DROP = 5f
        /** The can, in rig units (body length and radius). */
        const val CAN_LEN = 21f
        const val CAN_R = 5.2f
    }
    override val skin = SKIN
    override val skinShade = SKIN_SHADE
    override val hair = HAIR
    override val headScale: Float = HEAD_SCALE
    override val headDrop: Float = HEAD_DROP
    override val glintEye: FloatArray? = floatArrayOf(10.5f, -34.5f, 0.9f)
    private val BOX = floatArrayOf(-50f, -100f, 50f, 6f)
    override val faceBox: FloatArray get() = BOX

    /** The nozzle this frame, in view space (NaN before the first draw). */
    var nozzleX = Float.NaN; private set
    var nozzleY = Float.NaN; private set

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
    private val wrist = FloatArray(4)
    private val elbow = FloatArray(4)
    private val eye = FloatArray(2)

    override fun drawJets(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit

    override fun drawBehind(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        pushBody(c, rig, p)
        c.save(); c.concat(rig.head); c.translate(0f, HEAD_DROP); c.scale(HEAD_SCALE, HEAD_SCALE)
        // the back of the bob
        fill.shader = null; fill.color = HAIR
        tmp.reset(); tmp.moveTo(-30f, -40f); tmp.cubicTo(-34f, -74f, 34f, -74f, 30f, -40f)
        tmp.quadTo(32f, -24f, 28f, -16f); tmp.quadTo(20f, -14f, 16f, -20f); tmp.lineTo(-16f, -20f)
        tmp.quadTo(-20f, -14f, -28f, -16f); tmp.quadTo(-32f, -24f, -30f, -40f); tmp.close()
        c.drawPath(tmp, fill); outline.strokeWidth = 1.8f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        // the cap's brim, worn backwards: it peeks out behind, up on her left
        if (on("cap")) {
            tmp.reset(); tmp.moveTo(-14f, -68f); tmp.quadTo(-34f, -80f, -44f, -70f); tmp.quadTo(-40f, -62f, -24f, -60f); tmp.close()
            fill.color = CAP_DARK; c.drawPath(tmp, fill); outline.strokeWidth = 1.5f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        }
        c.restore()
        wristsNow(rig)
        if (p.spPeek > 0.5f || p.spCan < 0.05f) Unit
    }

    private fun wristsNow(rig: MonkeyRig) {
        if (!rig.hips.invert(hipsInv)) return
        for ((i, m) in arrayOf(rig.armLFore, rig.armRFore).withIndex()) {
            pt[0] = 0f; pt[1] = rig.foreLen + 2.5f; m.mapPoints(pt); hipsInv.mapPoints(pt)
            wrist[i * 2] = pt[0]; wrist[i * 2 + 1] = pt[1]
            pt[0] = 0f; pt[1] = 0f; m.mapPoints(pt); hipsInv.mapPoints(pt)
            elbow[i * 2] = pt[0]; elbow[i * 2 + 1] = pt[1]
        }
        // her right eye (the one the can points at when she peeks), hips space
        val hm = Matrix(rig.head); hm.preTranslate(0f, HEAD_DROP); hm.preScale(HEAD_SCALE, HEAD_SCALE)
        eye[0] = 10.5f; eye[1] = -33.5f; hm.mapPoints(eye); hipsInv.mapPoints(eye)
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
            // v10.114.2: the knees open out less than Natya's dancer turnout (a relaxed bend); the rest of the bend
            // goes toward the viewer, so it only shortens the leg
            val h = 0.5f * sqrt(maxOf(0f, THIGH * THIGH - (d / 2f) * (d / 2f)))
            var nx = dy / d; var ny = -dx / d
            if (nx * s < 0f) { nx = -nx; ny = -ny }
            knee[i * 2] = hx + dx / 2f + nx * h; knee[i * 2 + 1] = hy + dy / 2f + ny * h
            ankle[i * 2] = ax; ankle[i * 2 + 1] = ay
            hipJ[i * 2] = hx; hipJ[i * 2 + 1] = hy
        }
        // down on one knee (seen from the front): the left thigh goes straight down to the knee on the floor, the shin
        // hidden behind it; the right foot stays planted with its knee up
        val kn = p.spKneel.coerceIn(0f, 1f)
        if (kn > 0.01f) {
            val floor = ANKLE_Y - p.bodyY + 2f
            val kx = hipJ[0] - 2f; val ky = minOf(floor - 2.5f, hipJ[1] + THIGH - 0.3f)
            knee[0] += (kx - knee[0]) * kn; knee[1] += (ky - knee[1]) * kn
            ankle[0] += (kx - 1f - ankle[0]) * kn; ankle[1] += (ky + 2.4f - ankle[1]) * kn
        }
    }

    override fun drawLegs(c: Canvas, rig: MonkeyRig) {
        solveLegs()
        c.save(); c.concat(rig.hips)
        stroke.shader = null
        for (pass in 0..1) for (i in 0..1) {
            val ow = if (pass == 0) 2 * OW else 0f
            stroke.color = if (pass == 0) OUTLINE else SKIN
            stroke.strokeWidth = 8.6f + ow; c.drawLine(hipJ[i * 2], hipJ[i * 2 + 1], knee[i * 2], knee[i * 2 + 1], stroke)
            stroke.strokeWidth = 7.6f + ow; c.drawLine(knee[i * 2], knee[i * 2 + 1], ankle[i * 2], ankle[i * 2 + 1] - 2f, stroke)
        }
        for (i in 0..1) {
            // striped knee socks: from just below the knee to the ankle
            val kx = knee[i * 2]; val ky = knee[i * 2 + 1]; val ax = ankle[i * 2]; val ay = ankle[i * 2 + 1] - 2f
            val sx = kx + (ax - kx) * 0.22f; val sy = ky + (ay - ky) * 0.22f
            stroke.color = OUTLINE; stroke.strokeWidth = 8.2f + 2f * 1.4f; c.drawLine(sx, sy, ax, ay, stroke)
            stroke.color = Color.WHITE; stroke.strokeWidth = 8.2f; c.drawLine(sx, sy, ax, ay, stroke)
            val len = hypot(ax - sx, ay - sy).coerceAtLeast(0.01f); val ux = (ax - sx) / len; val uy = (ay - sy) / len
            stroke.color = SOCK_STRIPE; stroke.strokeWidth = 2f
            for (k in 0..2) {
                val f = 0.12f + k * 0.28f
                val mx = sx + (ax - sx) * f; val my = sy + (ay - sy) * f
                c.drawLine(mx - uy * 4f, my + ux * 4f, mx + uy * 4f, my - ux * 4f, stroke)
            }
        }
        for (i in 0..1) shoe(c, i)
        // the dungaree shorts: two short denim legs with rolled cuffs over the thighs
        for (i in 0..1) {
            val hx = hipJ[i * 2]; val hy = hipJ[i * 2 + 1] - 3f
            val ex = hx + (knee[i * 2] - hx) * 0.5f; val ey = hy + (knee[i * 2 + 1] - hy) * 0.5f
            stroke.color = OUTLINE; stroke.strokeWidth = 13.4f + 2 * OW; c.drawLine(hx, hy, ex, ey, stroke)
            stroke.color = if (i == 0) DENIM_DARK else DENIM; stroke.strokeWidth = 13.4f; c.drawLine(hx, hy, ex, ey, stroke)
            val len = hypot(ex - hx, ey - hy).coerceAtLeast(0.01f); val ux = (ex - hx) / len; val uy = (ey - hy) / len
            stroke.color = DENIM_LIGHT; stroke.strokeWidth = 3f
            c.drawLine(ex - ux * 1.6f - uy * 6.6f, ey - uy * 1.6f + ux * 6.6f, ex - ux * 1.6f + uy * 6.6f, ey - uy * 1.6f - ux * 6.6f, stroke)
        }
        c.restore()
    }

    /** A chunky red high-top with a white sole, white toe cap and laces. */
    private fun shoe(c: Canvas, i: Int) {
        val p = pose
        val s = if (i == 0) -1f else 1f
        val ax = ankle[i * 2]; val ay = ankle[i * 2 + 1]
        c.save(); c.translate(ax, ay + 2.5f)
        val kneeling = i == 0 && p.spKneel > 0.5f
        if (kneeling) { c.scale(0.8f, 0.55f, 0f, 2f); c.rotate(s * 160f, 0f, 0f) } else if (ay < ANKLE_Y - p.bodyY - 2f) c.rotate(s * (if (p.legLSwing + p.legRSwing < 30f) 12f else 40f), 0f, -2f)   // v10.114.5 a step stays flat
        fill.shader = null
        // the high top round the ankle
        fill.color = SHOE; oval.set(-5f, -7f, 5f, 2f); c.drawRoundRect(oval, 3f, 3f, fill)
        outline.strokeWidth = 1.4f; c.drawRoundRect(oval, 3f, 3f, outline)
        // the foot
        tmp.reset(); tmp.moveTo(-5f * s, -2f); tmp.quadTo(-6.5f * s, 4.6f, 0f, 4.8f); tmp.lineTo(9f * s, 4.8f)
        tmp.quadTo(12.5f * s, 4.4f, 11f * s, 0.6f); tmp.quadTo(5f * s, -2f, 3.5f * s, -3.5f); tmp.close()
        fill.color = SHOE; c.drawPath(tmp, fill)
        // white sole and toe cap
        fill.color = SOLE; oval.set(if (s > 0) -6f else -12.5f, 3f, if (s > 0) 12.5f else 6f, 6.4f); c.drawRoundRect(oval, 2f, 2f, fill)
        outline.strokeWidth = 1.2f; c.drawRoundRect(oval, 2f, 2f, outline)
        oval.set(if (s > 0) 6.5f else -11.6f, -0.2f, if (s > 0) 11.6f else -6.5f, 3.6f); c.drawOval(oval, fill)
        outline.strokeWidth = 1.5f; c.drawPath(tmp, outline)
        stroke.shader = null; stroke.color = Color.WHITE; stroke.strokeWidth = 1f
        c.drawLine(1f * s, -1.6f, 4f * s, -0.4f, stroke); c.drawLine(0f, -4.4f, 3f * s, -3.2f, stroke)
        outline.strokeWidth = OW
        c.restore()
    }

    // ------------------------------------------------------------------ torso

    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        c.save(); c.concat(rig.hips)
        c.save(); c.scale(0.8f, 1f)
        fill.shader = null; fill.color = TEE; c.drawPath(suit, fill)
        c.save(); c.clipPath(suit)
        fill.color = TEE_DARK; c.drawRect(-30f, -60f, -17f, 10f, fill)
        // white stripes on the tee
        fill.color = Color.argb(235, 255, 255, 255)
        for (k in 0..3) c.drawRect(-30f, -54f + k * 9f, 30f, -50.5f + k * 9f, fill)
        // the denim bib and the waist of the dungaree shorts
        tmp.reset(); tmp.moveTo(-14f, -44f); tmp.lineTo(14f, -44f); tmp.lineTo(16f, -14f); tmp.lineTo(-16f, -14f); tmp.close()
        fill.color = DENIM; c.drawPath(tmp, fill)
        fill.color = DENIM; c.drawRect(-30f, -16f, 30f, 10f, fill)
        fill.color = DENIM_DARK; c.drawRect(-30f, -16f, -18f, 10f, fill)
        outline.strokeWidth = 1.5f; c.drawPath(tmp, outline)
        stroke.shader = null; stroke.color = DENIM_LIGHT; stroke.strokeWidth = 1f
        tmp.reset(); tmp.moveTo(-12f, -42f); tmp.lineTo(12f, -42f); tmp.lineTo(13.6f, -16f); tmp.lineTo(-13.6f, -16f); tmp.close()
        stroke.pathEffect = null; c.drawPath(tmp, stroke)
        // the bib pocket with a little heart on it
        oval.set(-7f, -36f, 7f, -24f); fill.color = DENIM_DARK; c.drawRoundRect(oval, 2f, 2f, fill)
        outline.strokeWidth = 1.2f; c.drawRoundRect(oval, 2f, 2f, outline)
        fill.color = ZoeFx.PINK
        tmp.reset(); tmp.moveTo(0f, -26.5f); tmp.cubicTo(-6f, -30f, -3.5f, -35f, 0f, -32f); tmp.cubicTo(3.5f, -35f, 6f, -30f, 0f, -26.5f); tmp.close()
        c.drawPath(tmp, fill)
        // paint splashes on the denim
        for ((x, y, r, col) in arrayOf(Splash(-20f, -6f, 2.6f, ZoeFx.PINK), Splash(-15f, 2f, 1.4f, ZoeFx.PINK), Splash(18f, -10f, 2.2f, ZoeFx.TEAL),
                Splash(11f, 4f, 1.6f, ZoeFx.YELLOW), Splash(-9f, -20f, 1.2f, ZoeFx.TEAL), Splash(22f, 1f, 1.1f, ZoeFx.PINK))) {
            fill.color = col; c.drawCircle(x, y, r, fill); c.drawCircle(x + r * 1.3f, y + r * 0.6f, r * 0.45f, fill); c.drawCircle(x - r * 0.4f, y + r * 1.5f, r * 0.35f, fill)
        }
        // a seam down the middle
        stroke.color = DENIM_DARK; stroke.strokeWidth = 1f; c.drawLine(0f, -14f, 0f, 8f, stroke)
        c.restore()
        outline.strokeWidth = OW; c.drawPath(suit, outline)
        // straps over the shoulders with gold buttons
        stroke.color = OUTLINE; stroke.strokeWidth = 4.6f + 2f * 1.3f
        c.drawLine(-12f, -43f, -17f, -58f, stroke); c.drawLine(12f, -43f, 17f, -58f, stroke)
        stroke.color = DENIM; stroke.strokeWidth = 4.6f
        c.drawLine(-12f, -43f, -17f, -58f, stroke); c.drawLine(12f, -43f, 17f, -58f, stroke)
        fill.color = GOLD; c.drawCircle(-12f, -42.5f, 2f, fill); c.drawCircle(12f, -42.5f, 2f, fill)
        outline.strokeWidth = 1f; c.drawCircle(-12f, -42.5f, 2f, outline); c.drawCircle(12f, -42.5f, 2f, outline)
        outline.strokeWidth = OW
        c.restore()
        if (on("pouch")) pouch(c)
        c.restore()
    }
    private data class Splash(val x: Float, val y: Float, val r: Float, val col: Int)

    /** The hip pouch on her left, two spare cans poking out (teal and yellow caps). */
    private fun pouch(c: Canvas) {
        for ((dx, col) in arrayOf(-3f to ZoeFx.TEAL, 2.5f to ZoeFx.YELLOW)) {
            fill.shader = null; fill.color = col
            oval.set(-24f + dx - 2.6f, -14f, -24f + dx + 2.6f, -4f); c.drawRoundRect(oval, 1.5f, 1.5f, fill)
            outline.strokeWidth = 1.1f; c.drawRoundRect(oval, 1.5f, 1.5f, outline)
            fill.color = SILVER; c.drawCircle(-24f + dx, -14f, 1.8f, fill)
        }
        fill.color = POUCH; oval.set(-30f, -8f, -17f, 5f); c.drawRoundRect(oval, 3f, 3f, fill)
        outline.strokeWidth = 1.4f; c.drawRoundRect(oval, 3f, 3f, outline)
        fill.color = POUCH_LIGHT; oval.set(-30f, -8f, -17f, -3f); c.drawRoundRect(oval, 3f, 3f, fill)
        outline.strokeWidth = 1.1f; c.drawRoundRect(oval, 3f, 3f, outline)
        fill.color = GOLD; c.drawCircle(-23.5f, -3.5f, 1.1f, fill)
        outline.strokeWidth = OW
    }

    /** The bandana round her neck (down), drawn under the head. */
    override fun drawTorsoExtras(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        if (!on("bandana") || p.spMask > 0.5f) return
        c.save(); c.concat(rig.hips)
        fill.shader = null; fill.color = BANDANA
        tmp.reset(); tmp.moveTo(-13f, -60f); tmp.quadTo(0f, -54f, 13f, -60f); tmp.lineTo(11f, -55f); tmp.lineTo(0f, -45f); tmp.lineTo(-11f, -55f); tmp.close()
        c.drawPath(tmp, fill); outline.strokeWidth = 1.4f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        fill.color = Color.WHITE
        for ((x, y) in arrayOf(-6f to -55f, 0f to -51f, 6f to -55f, 0f to -56.5f, -2f to -48f)) c.drawCircle(x, y, 0.9f, fill)
        c.restore()
    }

    // ------------------------------------------------------------------ arms and the can

    override fun drawArms(c: Canvas, rig: MonkeyRig) {
        val sleeve = rig.upperLen * 0.55f
        for (pass in arrayOf(true, false)) {
            limb(c, rig.armLUpper, rig.upperLen, 7f, SKIN, pass); limb(c, rig.armLFore, rig.foreLen, 6.6f, SKIN, pass)
            limb(c, rig.armRUpper, rig.upperLen, 7f, SKIN, pass); limb(c, rig.armRFore, rig.foreLen, 6.6f, SKIN, pass)
        }
        for (m in arrayOf(rig.armLUpper, rig.armRUpper)) {
            limb(c, m, sleeve, 9.6f, TEE, true); limb(c, m, sleeve, 9.6f, TEE, false)
            c.save(); c.concat(m)
            stroke.shader = null; stroke.color = Color.WHITE; stroke.strokeWidth = 2.2f; c.drawLine(-4.8f, sleeve - 1.5f, 4.8f, sleeve - 1.5f, stroke)
            c.restore()
        }
        // a few bead bracelets on the left wrist
        c.save(); c.concat(rig.armLFore)
        for ((k, col) in intArrayOf(ZoeFx.PINK, ZoeFx.TEAL, ZoeFx.YELLOW).withIndex()) {
            stroke.color = col; stroke.strokeWidth = 1.5f; c.drawLine(-3.8f, rig.foreLen - 5.5f + k * 1.6f, 3.8f, rig.foreLen - 5.5f + k * 1.6f, stroke)
        }
        c.restore()
        wristsNow(rig)
        fists(c, rig, 0..1)
    }

    private fun fists(c: Canvas, rig: MonkeyRig, which: IntRange) {
        val p = pose
        c.save(); c.concat(rig.hips)
        for (i in which) {
            val x = wrist[i * 2]; val y = wrist[i * 2 + 1]
            fill.shader = null; fill.color = SKIN
            oval.set(x - 4.6f, y - 4.2f, x + 4.6f, y + 4.4f); c.drawOval(oval, fill)
            outline.strokeWidth = 1.5f; c.drawOval(oval, outline)
            stroke.shader = null; stroke.color = SKIN_SHADE; stroke.strokeWidth = 0.8f
            c.drawLine(x - 2.6f, y - 0.5f, x + 2.6f, y - 0.5f, stroke); c.drawLine(x - 2.2f, y + 1.8f, x + 2.2f, y + 1.8f, stroke)
            if (i == 0 && p.pfPoint > 0.5f) {   // thumb up
                fill.color = SKIN; oval.set(x - 1.8f, y - 10.5f, x + 1.8f, y - 2f); c.drawRoundRect(oval, 1.8f, 1.8f, fill)
                outline.strokeWidth = 1.3f; c.drawRoundRect(oval, 1.8f, 1.8f, outline)
            }
            outline.strokeWidth = OW
        }
        c.restore()
    }

    /** The can's axis this frame (hips space): from [w]rist, unit direction toward the nozzle. */
    private fun canDir(out: FloatArray) {
        val p = pose
        var dx = wrist[2] - elbow[2]; var dy = wrist[3] - elbow[3]
        var l = hypot(dx, dy).coerceAtLeast(0.01f); dx /= l; dy /= l
        val pk = p.spPeek.coerceIn(0f, 1f)
        if (pk > 0.01f) {   // turned round so the nozzle looks right at her eye
            var ex = eye[0] - wrist[2]; var ey = eye[1] - wrist[3]
            val el = hypot(ex, ey).coerceAtLeast(0.01f); ex /= el; ey /= el
            dx += (ex - dx) * pk; dy += (ey - dy) * pk
            l = hypot(dx, dy).coerceAtLeast(0.01f); dx /= l; dy /= l
        }
        out[0] = dx; out[1] = dy
    }
    private val cd = FloatArray(2)

    private fun can(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        canDir(cd)
        val dx = cd[0]; val dy = cd[1]; val nx = -dy; val ny = dx
        val shake = p.spShake.coerceIn(0f, 1f)
        val jig = 1.6f * shake * sin(t * 48f)
        val bx = wrist[2] - dx * 6f + dx * jig; val by = wrist[3] - dy * 6f + dy * jig   // the bottom of the can
        val tx = bx + dx * CAN_LEN; val ty = by + dy * CAN_LEN
        val col = ZoeFx.hue(p.spHue)
        c.save(); c.concat(rig.hips)
        // the body
        tmp.reset()
        tmp.moveTo(bx + nx * CAN_R, by + ny * CAN_R); tmp.lineTo(tx + nx * CAN_R, ty + ny * CAN_R)
        tmp.lineTo(tx - nx * CAN_R, ty - ny * CAN_R); tmp.lineTo(bx - nx * CAN_R, by - ny * CAN_R); tmp.close()
        fill.shader = null; fill.color = col; c.drawPath(tmp, fill)
        // a white label band with a star, a shine stripe
        val l0x = bx + dx * 5f; val l0y = by + dy * 5f; val l1x = bx + dx * 11f; val l1y = by + dy * 11f
        tmp.reset(); tmp.moveTo(l0x + nx * CAN_R, l0y + ny * CAN_R); tmp.lineTo(l1x + nx * CAN_R, l1y + ny * CAN_R)
        tmp.lineTo(l1x - nx * CAN_R, l1y - ny * CAN_R); tmp.lineTo(l0x - nx * CAN_R, l0y - ny * CAN_R); tmp.close()
        fill.color = Color.WHITE; c.drawPath(tmp, fill)
        fill.color = col; c.drawCircle((l0x + l1x) / 2f, (l0y + l1y) / 2f, 1.5f, fill)
        stroke.shader = null; stroke.color = Color.argb(150, 255, 255, 255); stroke.strokeWidth = 1.2f
        c.drawLine(bx + nx * 2.4f + dx, by + ny * 2.4f + dy, tx + nx * 2.4f - dx, ty + ny * 2.4f - dy, stroke)
        tmp.reset()
        tmp.moveTo(bx + nx * CAN_R, by + ny * CAN_R); tmp.lineTo(tx + nx * CAN_R, ty + ny * CAN_R)
        tmp.lineTo(tx - nx * CAN_R, ty - ny * CAN_R); tmp.lineTo(bx - nx * CAN_R, by - ny * CAN_R); tmp.close()
        outline.strokeWidth = 1.5f; c.drawPath(tmp, outline)
        // the silver shoulder dome and the nozzle cap
        fill.color = SILVER; c.drawCircle(tx, ty, CAN_R * 0.95f, fill); outline.strokeWidth = 1.3f; c.drawCircle(tx, ty, CAN_R * 0.95f, outline)
        val zx = tx + dx * 4.6f; val zy = ty + dy * 4.6f
        stroke.color = OUTLINE; stroke.strokeWidth = 4.4f; c.drawLine(tx + dx, ty + dy, zx, zy, stroke)
        stroke.color = Color.WHITE; stroke.strokeWidth = 2.6f; c.drawLine(tx + dx, ty + dy, zx, zy, stroke)
        fill.color = OUTLINE; c.drawCircle(zx, zy, 1f, fill)
        outline.strokeWidth = OW
        // where the nozzle is on the screen (for the long mist to the wall)
        pt[0] = zx; pt[1] = zy; rig.hips.mapPoints(pt); nozzleX = pt[0]; nozzleY = pt[1]
        // the rattle: motion arcs and a "clack" spark beside the can
        if (shake > 0.05f) {
            stroke.color = OUTLINE; stroke.strokeWidth = 1.4f; stroke.alpha = (200 * shake).toInt()
            for (s in floatArrayOf(-1f, 1f)) {
                val mx = (bx + tx) / 2f + nx * s * 8f; val my = (by + ty) / 2f + ny * s * 8f
                c.drawLine(mx - dx * 4f, my - dy * 4f, mx + dx * 4f, my + dy * 4f, stroke)
                c.drawLine(mx + nx * s * 3f - dx * 2.5f, my + ny * s * 3f - dy * 2.5f, mx + nx * s * 3f + dx * 2.5f, my + ny * s * 3f + dy * 2.5f, stroke)
            }
            stroke.alpha = 255
        }
        // the mist puff at the nozzle (short; the full-screen mist is ZoeFx.beam)
        val sp = p.spSpray.coerceIn(0f, 1f)
        if (sp > 0.02f) {
            val len = if (p.spPeek > 0.5f) hypot(eye[0] - zx, eye[1] - zy) + 6f else 22f + 30f * p.spJet
            val wd = if (p.spPeek > 0.5f) 9f else 10f + 14f * p.spJet
            tmp.reset(); tmp.moveTo(zx + nx * 1f, zy + ny * 1f); tmp.lineTo(zx + dx * len + nx * wd, zy + dy * len + ny * wd)
            tmp.quadTo(zx + dx * (len + wd * 0.6f), zy + dy * (len + wd * 0.6f), zx + dx * len - nx * wd, zy + dy * len - ny * wd)
            tmp.lineTo(zx - nx * 1f, zy - ny * 1f); tmp.close()
            fill.shader = RadialGradient(zx, zy, len + wd, intArrayOf(Color.argb((220 * sp).toInt(), col shr 16 and 255, col shr 8 and 255, col and 255),
                Color.argb(0, col shr 16 and 255, col shr 8 and 255, col and 255)), null, Shader.TileMode.CLAMP)
            c.drawPath(tmp, fill); fill.shader = null
            for (i in 0 until 10) {
                val ph = (t * 3.1f + i * 0.137f) % 1f
                val side = ((i * 37) % 19) / 9f - 1f
                fill.color = col; fill.alpha = (200 * sp * (1f - ph)).toInt()
                c.drawCircle(zx + dx * len * ph + nx * side * wd * ph, zy + dy * len * ph + ny * side * wd * ph, 1f + 0.8f * ((i * 7) % 3), fill)
            }
            fill.alpha = 255
        }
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
            stroke.shader = null; stroke.color = ZoeFx.TEAL; stroke.strokeWidth = 1.2f   // little hoops
            oval.set(s * 26.8f - 2f, -32f, s * 26.8f + 2f, -27.5f); c.drawOval(oval, stroke)
        }
        fill.shader = faceShader; c.drawPath(faceOval, fill); fill.shader = null
        outline.strokeWidth = 2f; c.drawPath(faceOval, outline); outline.strokeWidth = OW
        // the bob's sides, down to the jaw
        fill.color = HAIR
        for (s in floatArrayOf(-1f, 1f)) {
            tmp.reset(); tmp.moveTo(s * 4f, -66f)
            tmp.cubicTo(s * 22f, -68f, s * 31f, -58f, s * 30.5f, -40f)
            tmp.quadTo(s * 31f, -26f, s * 28f, -17f)
            tmp.quadTo(s * 24f, -15f, s * 21.5f, -18f)
            tmp.quadTo(s * 25f, -30f, s * 24f, -42f)
            tmp.cubicTo(s * 22f, -54f, s * 14f, -60f, s * 4f, -60f)
            tmp.close()
            c.drawPath(tmp, fill); outline.strokeWidth = 1.6f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        }
        // blunt bangs with a little wave, and the pink streak on her right
        tmp.reset(); tmp.moveTo(-25f, -48f)
        tmp.cubicTo(-24f, -66f, 24f, -66f, 25f, -48f)
        tmp.quadTo(20f, -44.5f, 15f, -46.5f)
        tmp.quadTo(10f, -43.5f, 5f, -46f)
        tmp.quadTo(0f, -43f, -5f, -46f)
        tmp.quadTo(-10f, -43.5f, -15f, -46.5f)
        tmp.quadTo(-20f, -44.5f, -25f, -48f); tmp.close()
        c.drawPath(tmp, fill)
        c.save(); c.clipPath(tmp)
        fill.color = STREAK
        tmp.reset(); tmp.moveTo(9f, -66f); tmp.lineTo(17f, -66f); tmp.lineTo(19f, -44f); tmp.lineTo(12f, -44f); tmp.close(); c.drawPath(tmp, fill)
        c.restore()
        tmp.reset(); tmp.moveTo(-25f, -48f)
        tmp.cubicTo(-24f, -66f, 24f, -66f, 25f, -48f)
        tmp.quadTo(20f, -44.5f, 15f, -46.5f); tmp.quadTo(10f, -43.5f, 5f, -46f); tmp.quadTo(0f, -43f, -5f, -46f)
        tmp.quadTo(-10f, -43.5f, -15f, -46.5f); tmp.quadTo(-20f, -44.5f, -25f, -48f); tmp.close()
        outline.strokeWidth = 1.5f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        stroke.shader = null; stroke.color = HAIR_SHINE; stroke.strokeWidth = 1.5f
        tmp.reset(); tmp.moveTo(-15f, -58f); tmp.quadTo(-4f, -62f, 4f, -60f); c.drawPath(tmp, stroke)
        // a yellow paint smudge on her left cheek
        fill.color = ZoeFx.YELLOW; fill.alpha = 220
        oval.set(-21f, -24f, -15f, -20.5f); c.drawOval(oval, fill); c.drawCircle(-14f, -19.5f, 0.9f, fill); fill.alpha = 255
    }

    override fun drawHeadExtras(c: Canvas, p: Pose, t: Float) {
        if (on("cap")) cap(c)
        if (on("bandana") && p.spMask > 0.5f) mask(c)
        if (p.spShades > 0.05f) shades(c, p.spShades.coerceIn(0f, 1f))
        if (p.spFace > 0.02f) splat(c, p, p.spFace.coerceIn(0f, 1f), t)
    }

    /** The teal cap worn backwards: the crown over her hair, the strap gap at her forehead showing the bangs. */
    private fun cap(c: Canvas) {
        tmp.reset(); tmp.moveTo(-26.5f, -52f); tmp.cubicTo(-27f, -76f, 27f, -76f, 26.5f, -52f)
        tmp.quadTo(14f, -57f, 9f, -56f)   // the back opening, seen at the front
        tmp.quadTo(6f, -63f, 0f, -63f); tmp.quadTo(-6f, -63f, -9f, -56f)
        tmp.quadTo(-14f, -57f, -26.5f, -52f); tmp.close()
        fill.shader = null; fill.color = CAP; c.drawPath(tmp, fill)
        c.save(); c.clipPath(tmp)
        fill.color = CAP_DARK; c.drawRect(-30f, -76f, -14f, -50f, fill)
        fill.color = CAP_LIGHT; oval.set(4f, -74f, 18f, -66f); c.drawOval(oval, fill)
        c.restore()
        outline.strokeWidth = 1.6f; c.drawPath(tmp, outline)
        // the little strap across the gap and a button on top
        stroke.shader = null; stroke.color = CAP_DARK; stroke.strokeWidth = 1.8f; c.drawLine(-8f, -57f, 8f, -57f, stroke)
        fill.color = CAP_DARK; c.drawCircle(0f, -73.5f, 2f, fill); outline.strokeWidth = 1f; c.drawCircle(0f, -73.5f, 2f, outline)
        stroke.color = CAP_DARK; stroke.strokeWidth = 0.9f
        tmp.reset(); tmp.moveTo(0f, -72f); tmp.quadTo(-12f, -70f, -19f, -58f); c.drawPath(tmp, stroke)
        tmp.reset(); tmp.moveTo(0f, -72f); tmp.quadTo(12f, -70f, 19f, -58f); c.drawPath(tmp, stroke)
        outline.strokeWidth = OW
    }

    /** The bandana pulled up over her nose and mouth (a painter's mask), dots on it. */
    private fun mask(c: Canvas) {
        tmp.reset(); tmp.moveTo(-26f, -30f); tmp.quadTo(0f, -26f, 26f, -30f)
        tmp.quadTo(24f, -16f, 12f, -11f); tmp.lineTo(0f, -4f); tmp.lineTo(-12f, -11f); tmp.quadTo(-24f, -16f, -26f, -30f); tmp.close()
        fill.shader = null; fill.color = BANDANA; c.drawPath(tmp, fill)
        c.save(); c.clipPath(tmp); fill.color = BANDANA_DARK; c.drawRect(-28f, -30f, -12f, -2f, fill); c.restore()
        outline.strokeWidth = 1.5f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        fill.color = Color.WHITE
        for ((x, y) in arrayOf(-15f to -22f, -6f to -18f, 4f to -22f, 14f to -19f, -2f to -11f, 9f to -13f, -10f to -13f)) c.drawCircle(x, y, 1f, fill)
        stroke.shader = null; stroke.color = BANDANA_DARK; stroke.strokeWidth = 1f
        tmp.reset(); tmp.moveTo(-4f, -24f); tmp.quadTo(0f, -21f, 4f, -24f); c.drawPath(tmp, stroke)   // the nose under it
    }

    private fun shades(c: Canvas, a: Float) {
        val al = (255 * a).toInt()
        fill.shader = null; fill.color = Color.rgb(0x16, 0x12, 0x1E); fill.alpha = al
        for (s in intArrayOf(-1, 1)) {
            tmp.reset(); val cx = s * 11f; val cy = -35f
            tmp.moveTo(cx - 9f, cy - 5f); tmp.lineTo(cx + 9f, cy - 5f); tmp.quadTo(cx + 9f, cy + 6f, cx, cy + 6.5f); tmp.quadTo(cx - 9f, cy + 6f, cx - 9f, cy - 5f); tmp.close()
            c.drawPath(tmp, fill)
            fill.color = Color.WHITE; fill.alpha = (al * 0.6f).toInt(); c.drawCircle(cx - 3.5f, cy - 1.5f, 1.6f, fill)
            fill.color = Color.rgb(0x16, 0x12, 0x1E); fill.alpha = al
        }
        stroke.shader = null; stroke.color = Color.rgb(0x16, 0x12, 0x1E); stroke.strokeWidth = 2.2f; stroke.alpha = al
        c.drawLine(-2.5f, -39f, 2.5f, -39f, stroke); c.drawLine(-20f, -39f, -27f, -40f, stroke); c.drawLine(20f, -39f, 27f, -40f, stroke)
        stroke.alpha = 255; fill.alpha = 255
    }

    /** The can went off in her face: a pink splat over her eyes and nose, drips, two blinking eyes peeping out. */
    private fun splat(c: Canvas, p: Pose, e: Float, t: Float) {
        val col = ZoeFx.PINK
        val full = e > 0.9f
        fill.shader = null; fill.color = col; fill.alpha = (255 * minOf(1f, e * 1.3f)).toInt()
        val r = 6f + 15f * e
        tmp.reset()
        for (i in 0..15) {
            val a = i * (Math.PI.toFloat() * 2f / 16f)
            val rr = r * (if (i % 2 == 0) 1f else 0.72f + 0.12f * sin(i * 2.3f))
            val x = 5f + cos(a) * rr * 1.25f; val y = -31f + sin(a) * rr * 0.8f
            if (i == 0) tmp.moveTo(x, y) else tmp.lineTo(x, y)
        }
        tmp.close(); c.drawPath(tmp, fill)
        // splashes and drips running down her cheeks
        for ((x, y, rr) in arrayOf(Triple(-17f, -40f, 2.4f), Triple(24f, -40f, 2f), Triple(-12f, -20f, 1.6f), Triple(26f, -26f, 1.4f))) c.drawCircle(x, y, rr * e, fill)
        stroke.shader = null; stroke.color = col; stroke.alpha = fill.alpha; stroke.strokeWidth = 2.4f; stroke.strokeCap = android.graphics.Paint.Cap.ROUND
        for ((x, len) in arrayOf(-6f to 9f, 8f to 13f, 17f to 7f)) {
            val l = len * e
            c.drawLine(x, -24f, x, -24f + l, stroke)
        }
        stroke.strokeCap = android.graphics.Paint.Cap.BUTT; stroke.alpha = 255
        fill.alpha = 255
        // eyes peeping out of the paint: white rings, blinking
        if (e > 0.5f && p.eyesHappy < 0.5f) {
            val open = p.eyeOpen.coerceIn(0f, 1.3f)
            for (s in intArrayOf(-1, 1)) {
                val ex = s * 10.5f; val ey = -33.5f
                if (open < 0.2f) {
                    stroke.color = OUTLINE; stroke.strokeWidth = 1.6f; c.drawLine(ex - 4.5f, ey, ex + 4.5f, ey, stroke)
                } else {
                    fill.color = Color.WHITE; oval.set(ex - 5.5f, ey - 5.5f * open, ex + 5.5f, ey + 5.5f * open); c.drawOval(oval, fill)
                    outline.strokeWidth = 1.2f; c.drawOval(oval, outline); outline.strokeWidth = OW
                    fill.color = Color.rgb(0x10, 0x08, 0x06); c.drawCircle(ex + p.lookX * 0.4f, ey + 0.5f, 2f, fill)
                }
            }
        }
        if (full) Unit
    }

    override fun drawCheeks(c: Canvas, p: Pose) = cuteGirlCheeks(c, p)
    override fun drawBrows(c: Canvas, p: Pose) = cuteGirlBrows(c, p, HAIR)
    override fun drawNose(c: Canvas, p: Pose) = cuteGirlNose(c, p, SKIN_SHADE)
    override fun drawMouth(c: Canvas, p: Pose) = cuteGirlMouth(c, p)
    override fun drawEyes(c: Canvas, p: Pose) = cuteGirlEyes(c, p)

    override fun drawFront(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        // the can (and the fist round it) in front of everything, so it reads even held up by her head
        if (p.spCan > 0.05f) { can(c, rig, p, t); fists(c, rig, 1..1) }
        popBody(c)
    }

    @Suppress("unused") private fun unused(y: Float, x: Float) = atan2(y, x)
}

/** The edge-hide peek: her face on its side, the bangs and the teal cap. */
object ZoePeek : PeekFace("zoe") {
    override fun drawFace(c: Canvas, wear: Wear?, s: State) {
        val tw = s.tw; val cy = s.cy
        val bob = if (s.peeking) sin(s.t * 6f) * 0.08f * tw else 0f
        fill(ZoeRenderer.HAIR); r.set(-0.5f * tw, cy - 0.54f * tw + bob, 0.12f * tw, cy + 0.54f * tw + bob); c.drawOval(r, paint)
        fill(ZoeRenderer.SKIN); r.set(-0.38f * tw, cy - 0.44f * tw + bob, 0.44f * tw, cy + 0.44f * tw + bob); c.drawOval(r, paint)
        if (wear == null || wear.has("cap")) { fill(ZoeRenderer.CAP); r.set(-0.6f * tw, cy - 0.5f * tw + bob, -0.24f * tw, cy + 0.5f * tw + bob); c.drawOval(r, paint) }
        fill(ZoeRenderer.HAIR); r.set(-0.22f * tw, cy - 0.36f * tw + bob, -0.08f * tw, cy + 0.36f * tw + bob); c.drawRect(r, paint)
        fill(ZoeRenderer.STREAK); r.set(-0.22f * tw, cy + 0.12f * tw + bob, -0.08f * tw, cy + 0.24f * tw + bob); c.drawRect(r, paint)
        for (i in 0..1) {
            val y = eyeY(s, i) + bob
            fill(Color.rgb(0x2A, 0x18, 0x10)); c.drawCircle(0.25f * tw + s.look * 0.5f, y, if (s.blink) 0.02f * tw else 0.085f * tw, paint)
            if (!s.blink) { fill(Color.WHITE); c.drawCircle(0.22f * tw + s.look * 0.5f, y - 0.03f * tw, 0.025f * tw, paint) }
        }
    }
}
