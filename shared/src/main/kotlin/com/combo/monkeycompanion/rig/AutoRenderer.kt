package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.combo.monkeycompanion.character.Wear
import kotlin.math.cos
import kotlin.math.sin

/**
 * v10.127 Auto Anna (id "auto"): an ORIGINAL chibi auto-rickshaw driver, always sitting in his tiny yellow auto. Khaki
 * shirt, red towel round his neck, a proud little moustache; the auto has a marigold garland, a lemon-and-chilli charm
 * and a big rubber bulb horn.
 * Pose slots he reads: dvAura = how fast the wheels turn 0..1, dvSpell = the horn is being squeezed 0..1,
 * dvFire = headlight on 0..1, dvSmoke = exhaust puffs 0..1. The auto is drawn in hips space, so it bounces, tilts and
 * turns with him. No RNG.
 */
class AutoRenderer : V1014BodyRenderer() {
    companion object {
        val SKIN = Color.rgb(0xB4, 0x78, 0x4E)
        val SKIN_SHADE = Color.rgb(0x86, 0x52, 0x32)
        val SKIN_LIGHT = Color.rgb(0xD8, 0xA0, 0x76)
        val HAIR = Color.rgb(0x1A, 0x12, 0x12)
        val KHAKI = Color.rgb(0xC9, 0xA2, 0x5C)
        val KHAKI_DARK = Color.rgb(0x98, 0x74, 0x38)
        val TOWEL = Color.rgb(0xD8, 0x2C, 0x3A)
        val YELLOW = Color.rgb(0xFF, 0xC8, 0x1E)
        val YELLOW_DARK = Color.rgb(0xDA, 0x97, 0x08)
        val YELLOW_LIGHT = Color.rgb(0xFF, 0xE4, 0x7C)
        val GREEN = Color.rgb(0x14, 0x8A, 0x4A)
        val GREEN_DARK = Color.rgb(0x0B, 0x5E, 0x32)
        val INSIDE = Color.rgb(0x4A, 0x32, 0x28)
        val SEAT = Color.rgb(0x8E, 0x24, 0x34)
        val TYRE = Color.rgb(0x2A, 0x2A, 0x30)
        val CHROME = Color.rgb(0xD6, 0xDC, 0xE6)
        val GLASS = Color.argb(90, 0xBF, 0xE8, 0xFF)
        val MARIGOLD = Color.rgb(0xFF, 0x8E, 0x12)
        const val G = 34f       // the ground, in hips space
    }
    override val skin = SKIN
    override val skinShade = SKIN_SHADE
    override val hair = HAIR
    override val headScale = 0.86f
    override val headDrop = 9f
    override val flipPivotY: Float get() = -38f
    private val BOX = floatArrayOf(-34f, -76f, 34f, 8f)
    override val faceBox: FloatArray get() = BOX
    private val faceShader = RadialGradient(-8f, -46f, 46f, intArrayOf(SKIN_LIGHT, SKIN, SKIN_SHADE), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
    private val roofShader = LinearGradient(0f, -132f, 0f, -106f, intArrayOf(YELLOW_LIGHT, YELLOW, YELLOW_DARK), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
    private val bodyShader = LinearGradient(0f, -26f, 0f, 22f, intArrayOf(YELLOW_LIGHT, YELLOW, YELLOW_DARK), floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP)
    private val pth = Path()

    override fun drawJets(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit
    override fun drawLegs(c: Canvas, rig: MonkeyRig) = Unit   // inside the auto

    override fun drawBehind(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        pushBody(c, rig, p)
        c.save(); c.concat(rig.hips)
        if (p.dvSmoke > 0.02f) for (i in 0 until 5) {   // putt-putt exhaust
            val f = (t * 1.6f + i / 5f) % 1f
            fill.shader = null; fill.color = Color.argb((130 * p.dvSmoke * (1f - f)).toInt(), 0x90, 0x94, 0x9C)
            c.drawCircle(-70f - 20f * f, 16f - 16f * f + 2f * sin(i * 3f + t * 4f), 3f + 6f * f, fill)
        }
        // inside: dark cabin and the red passenger seat
        fill.shader = null; fill.color = INSIDE
        pth.reset(); pth.moveTo(-62f, -12f); pth.lineTo(-60f, -119f); pth.lineTo(42f, -119f); pth.lineTo(50f, -12f); pth.close(); c.drawPath(pth, fill)
        fill.color = SEAT; oval.set(-56f, -56f, -30f, -8f); c.drawRoundRect(oval, 7f, 7f, fill); outline.strokeWidth = 1.5f; c.drawRoundRect(oval, 7f, 7f, outline)
        fill.color = Color.argb(70, 0xBF, 0xE8, 0xFF); oval.set(-54f, -98f, -36f, -68f); c.drawRoundRect(oval, 4f, 4f, fill)   // little back window
        outline.strokeWidth = OW
        c.restore()
    }

    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        c.save(); c.concat(rig.hips)
        fill.shader = null; fill.color = KHAKI; c.drawPath(suit, fill); c.drawPath(suit, outline)
        stroke.shader = null; stroke.color = KHAKI_DARK; stroke.strokeWidth = 1.5f
        c.drawLine(0f, -48f, 0f, -14f, stroke)
        oval.set(5f, -42f, 16f, -31f); c.drawRoundRect(oval, 1.5f, 1.5f, stroke)   // pocket with a pen
        stroke.color = Color.rgb(0x22, 0x4C, 0xC0); stroke.strokeWidth = 2f; c.drawLine(13f, -45f, 13f, -37f, stroke)
        fill.color = KHAKI_DARK; for (i in 0..2) c.drawCircle(0f, -42f + i * 9f, 1.3f, fill)
        if (on("towel")) {
            fill.color = TOWEL
            pth.reset(); pth.moveTo(-15f, -59f); pth.quadTo(0f, -45f, 15f, -59f); pth.lineTo(19f, -53f); pth.quadTo(0f, -36f, -12f, -47f); pth.lineTo(-11f, -24f); pth.lineTo(-20f, -25f); pth.lineTo(-19f, -52f); pth.close()
            c.drawPath(pth, fill); outline.strokeWidth = 1.6f; c.drawPath(pth, outline); outline.strokeWidth = OW
            stroke.color = Color.rgb(0xFF, 0xF2, 0xE0); stroke.strokeWidth = 1.5f
            c.drawLine(-19f, -30f, -11.4f, -29f, stroke); c.drawLine(-19f, -34f, -11.6f, -33f, stroke)
        }
        // handlebar, reached by his right hand
        stroke.color = CHROME; stroke.strokeWidth = 3.4f; c.drawLine(37f, -12f, 31f, -33f, stroke)
        stroke.color = TYRE; stroke.strokeWidth = 5f; c.drawLine(25f, -33f, 37f, -35f, stroke)
        c.restore()
    }

    override fun drawArms(c: Canvas, rig: MonkeyRig) {
        if (!armOut(pose)) arm(c, rig.armLUpper, rig.armLFore, rig)
        arm(c, rig.armRUpper, rig.armRFore, rig)
    }
    private fun armOut(p: Pose) = p.armLRaise > 58f
    private fun arm(c: Canvas, u: android.graphics.Matrix, f: android.graphics.Matrix, rig: MonkeyRig) {
        limb(c, u, rig.upperLen, 9f, SKIN, true); limb(c, f, rig.foreLen, 8f, SKIN, true); limb(c, u, rig.upperLen, 9f, SKIN, false); limb(c, f, rig.foreLen, 8f, SKIN, false)
        blob(c, f, 0f, rig.foreLen + 1.5f, 6.8f, 6.8f, SKIN); blob(c, u, 0f, 6f, 8.8f, 10f, KHAKI)
    }

    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) {
        for (s in intArrayOf(-1, 1)) {
            fill.shader = null; fill.color = SKIN; oval.set(s * 32f - 5f, -40f, s * 32f + 5f, -26f); c.drawOval(oval, fill); outline.strokeWidth = 1.6f; c.drawOval(oval, outline); outline.strokeWidth = OW
        }
        fill.alpha = 255; fill.shader = faceShader; c.drawCircle(0f, -35f, 32f, fill); fill.shader = null; c.drawCircle(0f, -35f, 32f, outline)
        // oiled black hair with a side parting and a small puff
        fill.color = HAIR
        pth.reset(); pth.moveTo(-33f, -34f); pth.cubicTo(-37f, -68f, -14f, -76f, 4f, -74f); pth.cubicTo(28f, -74f, 36f, -56f, 33f, -34f)
        pth.quadTo(30f, -47f, 24f, -52f); pth.quadTo(4f, -50f, -12f, -60f); pth.quadTo(-20f, -48f, -28f, -46f); pth.quadTo(-31f, -42f, -33f, -34f); pth.close()
        c.drawPath(pth, fill); outline.strokeWidth = 1.6f; c.drawPath(pth, outline); outline.strokeWidth = OW
        stroke.shader = null; stroke.color = Color.rgb(0x56, 0x46, 0x46); stroke.strokeWidth = 1.8f
        pth.reset(); pth.moveTo(-6f, -68f); pth.quadTo(10f, -71f, 22f, -61f); c.drawPath(pth, stroke)
        // three little ash lines and a dot
        stroke.color = Color.argb(210, 255, 255, 255); stroke.strokeWidth = 1.3f
        for (i in 0..2) c.drawLine(-7f + p.lookX * 0.3f, -51.5f + i * 2.3f, 7f + p.lookX * 0.3f, -51.5f + i * 2.3f, stroke)
        fill.color = Color.rgb(0xD0, 0x10, 0x30); c.drawCircle(p.lookX * 0.3f, -49f, 1.7f, fill)
    }
    override fun drawCheeks(c: Canvas, p: Pose) = cuteGirlCheeks(c, p)
    override fun drawEyes(c: Canvas, p: Pose) {   // big round friendly eyes, no lashes
        for (s in intArrayOf(-1, 1)) {
            val ex = s * 11f + p.lookX * 0.8f; val ey = -33f + p.lookY * 0.8f
            stroke.shader = null; stroke.color = HAIR; stroke.strokeWidth = 2.4f
            if (p.eyesHappy > 0.5f || (s < 0 && p.wink > 0.5f)) { pth.reset(); pth.moveTo(ex - 6f, ey + 1.5f); pth.quadTo(ex, ey - 6f, ex + 6f, ey + 1.5f); c.drawPath(pth, stroke); continue }
            val ry = 7.6f * p.eyeOpen
            if (ry < 1.4f) { pth.reset(); pth.moveTo(ex - 6f, ey); pth.quadTo(ex, ey + 2.8f, ex + 6f, ey); c.drawPath(pth, stroke); continue }
            val rx = 6.4f
            fill.shader = null; fill.color = Color.WHITE; oval.set(ex - rx, ey - ry, ex + rx, ey + ry); c.drawOval(oval, fill)
            fill.color = Color.rgb(0x2A, 0x16, 0x0E); oval.set(ex - 4.4f, ey - ry * 0.7f, ex + 4.4f, ey + ry * 0.78f); c.drawOval(oval, fill)
            fill.color = Color.WHITE; c.drawCircle(ex + 1.6f, ey - ry * 0.3f, 1.9f, fill); c.drawCircle(ex - 1.6f, ey + ry * 0.36f, 0.9f, fill)
            stroke.strokeWidth = 1.8f; c.drawOval(oval.apply { set(ex - rx, ey - ry, ex + rx, ey + ry) }, stroke)
        }
    }
    override fun drawBrows(c: Canvas, p: Pose) {
        stroke.shader = null; stroke.color = HAIR; stroke.strokeWidth = 3.2f
        for (s in intArrayOf(-1, 1)) { c.save(); c.translate(s * 11f + p.lookX * 0.6f, -44f + p.browY * 0.7f); c.rotate(-s * p.browAngle * 0.8f); pth.reset(); pth.moveTo(-5.5f, 1f); pth.quadTo(0f, -2.4f, 5.5f, 0.6f); c.drawPath(pth, stroke); c.restore() }
    }
    override fun drawNose(c: Canvas, p: Pose) {
        stroke.shader = null; stroke.color = SKIN_SHADE; stroke.strokeWidth = 2f
        pth.reset(); pth.moveTo(p.lookX * 0.5f - 2.5f, -26f); pth.quadTo(p.lookX * 0.5f, -22.5f, p.lookX * 0.5f + 2.5f, -26f); c.drawPath(pth, stroke)
    }
    override fun drawMouth(c: Canvas, p: Pose) {
        c.save(); c.translate(0f, 3.5f); cuteGirlMouth(c, p); c.restore()
        // the moustache: thick, curled up at the ends
        val mx = p.lookX * 0.5f
        fill.shader = null; fill.color = HAIR
        pth.reset(); pth.moveTo(mx, -21.5f); pth.cubicTo(mx + 5f, -25f, mx + 11f, -21f, mx + 15f, -25f); pth.cubicTo(mx + 14f, -17f, mx + 6f, -15.5f, mx, -18.5f)
        pth.cubicTo(mx - 6f, -15.5f, mx - 14f, -17f, mx - 15f, -25f); pth.cubicTo(mx - 11f, -21f, mx - 5f, -25f, mx, -21.5f); pth.close(); c.drawPath(pth, fill)
    }
    override fun drawHeadExtras(c: Canvas, p: Pose, t: Float) = Unit

    private fun wheel(c: Canvas, x: Float, r: Float, t: Float) {
        fill.shader = null; fill.color = TYRE; c.drawCircle(x, G - r, r, fill); c.drawCircle(x, G - r, r, outline)
        fill.color = CHROME; c.drawCircle(x, G - r, r * 0.55f, fill)
        c.save(); c.translate(x, G - r); c.rotate(t * 620f * pose.dvAura)
        stroke.shader = null; stroke.color = Color.rgb(0x7A, 0x84, 0x94); stroke.strokeWidth = 1.8f
        for (i in 0 until 3) { c.rotate(60f); c.drawLine(-r * 0.5f, 0f, r * 0.5f, 0f, stroke) }
        fill.color = Color.rgb(0xE0, 0x38, 0x38); c.drawCircle(0f, 0f, r * 0.17f, fill); c.restore()
    }

    override fun drawFront(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        c.save(); c.concat(rig.hips)
        wheel(c, -43f, 13f, t); wheel(c, 54f, 12f, t)
        // windscreen and front pillar
        fill.shader = null; fill.color = GLASS
        pth.reset(); fill.alpha = 90; pth.moveTo(40f, -118f); pth.lineTo(50f, -116f); pth.lineTo(67f, -22f); pth.lineTo(49f, -22f); pth.close(); c.drawPath(pth, fill)
        stroke.shader = null; stroke.color = Color.argb(150, 255, 255, 255); stroke.strokeWidth = 2f; c.drawLine(51f, -88f, 58f, -52f, stroke)
        stroke.color = OUTLINE; stroke.strokeWidth = 7.4f; c.drawLine(40f, -117f, 50f, -20f, stroke); stroke.color = YELLOW; stroke.strokeWidth = 4.2f; c.drawLine(40f, -117f, 50f, -20f, stroke)
        stroke.color = OUTLINE; stroke.strokeWidth = 4f; c.drawLine(50f, -116f, 67f, -22f, stroke); stroke.color = CHROME; stroke.strokeWidth = 1.8f; c.drawLine(50f, -116f, 67f, -22f, stroke)
        // rear canopy quarter
        fill.alpha = 255; fill.shader = bodyShader2; pth.reset(); pth.moveTo(-64f, -119f); pth.lineTo(-44f, -119f); pth.quadTo(-38f, -62f, -46f, -18f); pth.lineTo(-68f, -18f); pth.quadTo(-72f, -66f, -64f, -108f); pth.close()
        c.drawPath(pth, fill); fill.shader = null; c.drawPath(pth, outline)
        stroke.color = YELLOW_DARK; stroke.strokeWidth = 1.5f; c.drawLine(-57f, -100f, -59f, -28f, stroke)
        // lower body: yellow tub with a green band, curving up into the nose
        pth.reset(); pth.moveTo(-70f, -20f); pth.lineTo(44f, -20f); pth.quadTo(52f, -27f, 62f, -25f); pth.cubicTo(74f, -22f, 76f, -2f, 71f, 9f)
        pth.quadTo(66f, 6f, 54f, 6f); pth.quadTo(42f, 7f, 39f, 20f); pth.lineTo(-27f, 20f); pth.quadTo(-30f, 5f, -43f, 5f); pth.quadTo(-57f, 5f, -60f, 19f); pth.lineTo(-68f, 19f); pth.quadTo(-74f, 0f, -70f, -20f); pth.close()
        fill.alpha = 255; fill.shader = bodyShader; c.drawPath(pth, fill); fill.shader = null
        c.save(); c.clipPath(pth); fill.color = GREEN; c.drawRect(-80f, -6f, 80f, 6f, fill); fill.color = Color.WHITE; c.drawRect(-80f, -7.6f, 80f, -5.8f, fill); fill.color = GREEN_DARK; c.drawRect(-80f, 6f, 80f, 7.5f, fill)
        fill.color = Color.rgb(0xE0, 0x38, 0x38)   // painted hearts and dots, in the style of auto art
        for (i in 0..4) { val x = -22f + i * 13f; heart(c, x, 13f, 3.4f) }
        c.restore()
        c.drawPath(pth, outline)
        fill.color = Color.rgb(0xE0, 0x30, 0x30); oval.set(-72f, -16f, -67f, -9f); c.drawRoundRect(oval, 2f, 2f, fill)   // tail lamp
        // headlight
        if (p.dvFire > 0.05f) {
            fill.shader = RadialGradient(74f, -12f, 30f, Color.argb((190 * p.dvFire).toInt(), 255, 240, 160), Color.argb(0, 255, 240, 160), Shader.TileMode.CLAMP); fill.alpha = 255; c.drawCircle(74f, -12f, 30f, fill); fill.shader = null
        }
        fill.color = CHROME; c.drawCircle(70f, -12f, 7.5f, fill); outline.strokeWidth = 1.7f; c.drawCircle(70f, -12f, 7.5f, outline)
        fill.color = Color.rgb(0xFF, 0xF3, 0xB8); c.drawCircle(70.5f, -12f, 5f, fill); fill.color = Color.WHITE; c.drawCircle(69f, -14f, 1.6f, fill)
        // bulb horn
        if (on("horn")) {
            val sq = p.dvSpell.coerceIn(0f, 1f)
            fill.color = GOLD; pth.reset(); pth.moveTo(50f, -30f); pth.lineTo(66f, -36f); pth.lineTo(66f, -22f); pth.close(); c.drawPath(pth, fill); c.drawPath(pth, outline)
            fill.color = Color.rgb(0xD8, 0x2A, 0x34); oval.set(38f + 2f * sq, -35f + 3f * sq, 51f, -24f - 3f * sq); c.drawOval(oval, fill); c.drawOval(oval, outline)
            if (sq > 0.3f) { stroke.color = Color.rgb(0xE0, 0x38, 0x38); stroke.strokeWidth = 2.6f; for (i in 0..1) { val q = 7f + i * 7f; oval.set(67f - q, -29f - q, 67f + q, -29f + q); c.drawArc(oval, -38f, 76f, false, stroke) } }
        }
        c.save(); c.translate(0f, -11f)
        // roof, with a marigold garland and the lemon-chilli charm
        pth.reset(); pth.moveTo(-70f, -104f); pth.cubicTo(-70f, -124f, -52f, -130f, -10f, -130f); pth.cubicTo(28f, -130f, 50f, -124f, 56f, -106f); pth.quadTo(56f, -102f, 51f, -102f); pth.lineTo(-64f, -102f); pth.quadTo(-70f, -101f, -70f, -104f); pth.close()
        fill.alpha = 255; fill.shader = roofShader; c.drawPath(pth, fill); fill.shader = null; outline.strokeWidth = OW; c.drawPath(pth, outline)
        c.save(); c.clipPath(pth); fill.color = GREEN; c.drawRect(-80f, -109f, 80f, -100f, fill); c.restore(); c.drawPath(pth, outline)
        stroke.color = Color.argb(150, 255, 255, 255); stroke.strokeWidth = 2.4f; pth.reset(); pth.moveTo(-50f, -121f); pth.quadTo(-20f, -126f, 14f, -125f); c.drawPath(pth, stroke)
        val sw = 3f * sin(t * 4f) + p.bodyRot * -0.4f
        if (on("garland")) {
            for (i in 0..10) {
                val f = i / 10f; val x = -34f + 76f * f; val y = -101f + 8f * 4f * f * (1f - f) * 0.55f
                fill.color = if (i % 2 == 0) MARIGOLD else YELLOW; c.drawCircle(x, y, 4.1f, fill); outline.strokeWidth = 0.9f; c.drawCircle(x, y, 4.1f, outline)
            }
            c.save(); c.translate(61f, -62f); c.rotate(sw); c.translate(-61f, 62f)
            stroke.color = Color.rgb(0x50, 0x40, 0x30); stroke.strokeWidth = 1f; c.drawLine(58f, -66f, 58f, -50f, stroke)
            fill.color = Color.rgb(0xF6, 0xE0, 0x3C); c.drawCircle(58f, -60f, 3.6f, fill); c.drawCircle(58f, -60f, 3.6f, outline)
            stroke.color = Color.rgb(0x2E, 0x9E, 0x3E); stroke.strokeWidth = 2.2f; for (i in 0..2) c.drawLine(58f, -55f + i * 2.5f, 58f + (if (i % 2 == 0) -5f else 5f), -51f + i * 2.5f, stroke)
            c.restore()
        }
        outline.strokeWidth = OW
        c.restore()
        c.restore()
        // a raised left arm leans out of the side, in front of the auto
        if (armOut(p)) arm(c, rig.armLUpper, rig.armLFore, rig)
        popBody(c)
    }
    private val bodyShader2 = LinearGradient(-72f, 0f, -40f, 0f, intArrayOf(YELLOW_DARK, YELLOW, YELLOW_LIGHT), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
    private val GOLD = Color.rgb(0xF4, 0xBE, 0x30)
    private fun heart(c: Canvas, x: Float, y: Float, s: Float) { tmp.reset(); tmp.moveTo(x, y + s); tmp.cubicTo(x - s * 1.8f, y - s * 0.3f, x - s * 0.8f, y - s * 1.3f, x, y - s * 0.4f); tmp.cubicTo(x + s * 0.8f, y - s * 1.3f, x + s * 1.8f, y - s * 0.3f, x, y + s); tmp.close(); c.drawPath(tmp, fill) }
}

/** A tiny auto seen from the side, nose to +x, [u] = its half-length; for the traffic jam effect. */
internal fun paintMiniAuto(c: Canvas, x: Float, y: Float, u: Float, dir: Float, body: Int, roll: Float, fill: Paint, line: Paint, path: Path, who: Int) {
    c.save(); c.translate(x, y); c.scale(dir * u / 50f, u / 50f)
    fill.shader = null; line.shader = null; line.style = Paint.Style.STROKE
    val ink = Color.rgb(0x3A, 0x22, 0x10)
    fill.color = Color.rgb(0x8A, 0x6C, 0x5A); path.reset(); path.moveTo(-42f, -18f); path.lineTo(-40f, -70f); path.lineTo(26f, -70f); path.lineTo(34f, -18f); path.close(); c.drawPath(path, fill)
    // the driver: a round face and a shirt
    fill.color = intArrayOf(Color.rgb(0xC9, 0xA2, 0x5C), Color.rgb(0x4C, 0x9A, 0xE0), Color.rgb(0xE8, 0x6A, 0x6A))[who % 3]; c.drawCircle(2f, -22f, 13f, fill)
    fill.color = intArrayOf(AutoRenderer.SKIN, Color.rgb(0xC6, 0x8A, 0x60), Color.rgb(0x80, 0x50, 0x34))[who % 3]; c.drawCircle(3f, -44f, 14f, fill)
    line.color = ink; line.strokeWidth = 2.4f; c.drawCircle(3f, -44f, 14f, line)
    fill.color = AutoRenderer.HAIR; path.reset(); path.moveTo(-11.5f, -44f); path.cubicTo(-13f, -62f, 19f, -62f, 17.5f, -44f); path.quadTo(8f, -53f, -11.5f, -44f); path.close(); c.drawPath(path, fill)
    c.drawCircle(3f, -42f, 1.9f, fill); c.drawCircle(11f, -42f, 1.9f, fill); path.reset(); path.moveTo(0f, -35f); path.quadTo(7f, -40f, 14f, -35f); path.quadTo(7f, -33f, 0f, -35f); path.close(); c.drawPath(path, fill)
    // body, roof, pillar
    fill.color = body; path.reset(); path.moveTo(-48f, -20f); path.lineTo(32f, -20f); path.cubicTo(50f, -24f, 54f, -6f, 50f, 2f); path.lineTo(-46f, 2f); path.quadTo(-50f, -8f, -48f, -20f); path.close(); c.drawPath(path, fill); c.drawPath(path, line)
    fill.color = AutoRenderer.GREEN; c.drawRect(-47f, -10f, 50f, -4f, fill)
    fill.color = body; path.reset(); path.moveTo(-46f, -68f); path.cubicTo(-46f, -84f, 28f, -86f, 34f, -68f); path.close(); c.drawPath(path, fill); c.drawPath(path, line)
    path.reset(); path.moveTo(-44f, -68f); path.lineTo(-30f, -68f); path.lineTo(-30f, -20f); path.lineTo(-47f, -20f); path.close(); c.drawPath(path, fill); c.drawPath(path, line)
    line.strokeWidth = 4f; c.drawLine(28f, -68f, 38f, -21f, line)
    fill.color = Color.rgb(0xFF, 0xF3, 0xB8); c.drawCircle(48f, -12f, 5f, fill); line.strokeWidth = 2f; c.drawCircle(48f, -12f, 5f, line)
    for (wx in floatArrayOf(-28f, 34f)) {
        fill.color = AutoRenderer.TYRE; c.drawCircle(wx, 4f, 10f, fill); fill.color = AutoRenderer.CHROME; c.drawCircle(wx, 4f, 5f, fill)
        line.color = Color.rgb(0x6A, 0x74, 0x84); line.strokeWidth = 1.8f; c.drawLine(wx - 4.5f * cos(roll), 4f - 4.5f * sin(roll), wx + 4.5f * cos(roll), 4f + 4.5f * sin(roll), line); line.color = ink
    }
    c.restore()
}

object AutoPeek : PeekFace("auto") {
    override val wardrobeShown = setOf("towel")
    override fun drawFace(c: Canvas, wear: Wear?, s: State) {
        val tw = s.tw; val cy = s.cy; val bob = if (s.peeking) sin(s.t * 14f) * 0.03f * tw else 0f
        // the auto's yellow roof over his head, his face under it
        fill(AutoRenderer.HAIR); r.set(-0.46f * tw, cy - 0.5f * tw + bob, 0.46f * tw, cy + 0.3f * tw + bob); c.drawOval(r, paint)
        fill(AutoRenderer.SKIN); r.set(-0.42f * tw, cy - 0.38f * tw + bob, 0.42f * tw, cy + 0.46f * tw + bob); c.drawOval(r, paint)
        fill(AutoRenderer.YELLOW); r.set(-0.5f * tw, cy - 0.76f * tw + bob, 0.52f * tw, cy - 0.16f * tw + bob); c.drawArc(r, 180f, 180f, true, paint)
        fill(AutoRenderer.GREEN); c.drawRect(-0.5f * tw, cy - 0.47f * tw + bob, 0.52f * tw, cy - 0.38f * tw + bob, paint)
        if (wear?.has("towel") != false) { fill(AutoRenderer.TOWEL); r.set(-0.4f * tw, cy + 0.42f * tw + bob, 0.34f * tw, cy + 0.6f * tw + bob); c.drawRoundRect(r, 0.06f * tw, 0.06f * tw, paint) }
        for (i in 0..1) { fill(Color.rgb(0x20, 0x12, 0x0C)); c.drawCircle(0.25f * tw + s.look * 0.5f, eyeY(s, i) + bob, if (s.blink) 0.02f * tw else 0.08f * tw, paint) }
    }
}
