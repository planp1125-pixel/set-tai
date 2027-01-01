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
    override val headDrop = 11f
    override val flipPivotY: Float get() = -38f
    private val BOX = floatArrayOf(-34f, -76f, 34f, 8f)
    override val faceBox: FloatArray get() = BOX
    private val faceShader = RadialGradient(-8f, -46f, 46f, intArrayOf(SKIN_LIGHT, SKIN, SKIN_SHADE), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
    private val roofShader = LinearGradient(0f, -142f, 0f, -20f, intArrayOf(YELLOW_LIGHT, YELLOW, YELLOW), floatArrayOf(0f, 0.22f, 1f), Shader.TileMode.CLAMP)
    private val bodyShader = LinearGradient(0f, -36f, 0f, 22f, intArrayOf(YELLOW_LIGHT, YELLOW, YELLOW_DARK), floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP)
    private val pth = Path()

    override fun drawJets(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit
    override fun drawLegs(c: Canvas, rig: MonkeyRig) = Unit   // inside the auto

    override fun drawBehind(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        pushBody(c, rig, p)
        c.save(); c.concat(rig.hips)
        if (p.dvSmoke > 0.02f) for (i in 0 until 5) {   // putt-putt exhaust
            val f = (t * 1.6f + i / 5f) % 1f
            fill.shader = null; fill.color = Color.argb((130 * p.dvSmoke * (1f - f)).toInt(), 0x90, 0x94, 0x9C)
            c.drawCircle(-82f - 18f * f, 21f - 16f * f + 2f * sin(i * 3f + t * 4f), 3f + 6f * f, fill)
        }
        // the cabin: warm dark lining, a back window, and a tufted red bench
        fill.alpha = 255; fill.shader = cabinShader
        pth.reset(); pth.moveTo(-66f, 4f); pth.lineTo(-66f, -112f); pth.lineTo(48f, -116f); pth.lineTo(60f, -20f); pth.lineTo(56f, 4f); pth.close(); c.drawPath(pth, fill); fill.shader = null
        fill.color = Color.rgb(0xA9, 0xD8, 0xF0); oval.set(-44f, -96f, -27f, -66f); c.drawRoundRect(oval, 5f, 5f, fill); outline.strokeWidth = 1.5f; c.drawRoundRect(oval, 5f, 5f, outline)
        fill.color = SEAT; oval.set(-56f, -58f, -21f, 0f); c.drawRoundRect(oval, 9f, 9f, fill); c.drawRoundRect(oval, 9f, 9f, outline)
        stroke.shader = null; stroke.color = Color.rgb(0x66, 0x14, 0x24); stroke.strokeWidth = 1.5f
        c.drawLine(-38f, -55f, -38f, -4f, stroke); c.drawLine(-29f, -55f, -29f, -4f, stroke)
        stroke.color = Color.argb(120, 255, 190, 190); c.drawLine(-46f, -54.5f, -27f, -54.5f, stroke)
        outline.strokeWidth = OW
        c.restore()
    }
    private val cabinShader = LinearGradient(0f, -116f, 0f, 0f, intArrayOf(Color.rgb(0x38, 0x26, 0x22), Color.rgb(0x6A, 0x4A, 0x3C)), null, Shader.TileMode.CLAMP)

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

    override fun drawShadow(c: Canvas, rig: MonkeyRig, p: Pose) {   // as long as the auto
        val lift = (-p.bodyY / 60f).coerceIn(0f, 1f); val w = 72f * (1f - 0.4f * lift) * rig.scale
        fill.shader = null; fill.color = Color.argb((60 * (1f - 0.5f * lift)).toInt(), 40, 20, 0)
        oval.set(rig.anchorX - w, rig.anchorY - 4.5f * rig.scale, rig.anchorX + w, rig.anchorY + 4.5f * rig.scale); c.drawOval(oval, fill)
    }

    private fun wheel(c: Canvas, x: Float, r: Float, t: Float) {
        val y = G - r
        fill.shader = null; fill.color = TYRE; c.drawCircle(x, y, r, fill); c.drawCircle(x, y, r, outline)
        stroke.shader = null; stroke.color = Color.rgb(0xF2, 0xF2, 0xEC); stroke.strokeWidth = 1.9f; c.drawCircle(x, y, r * 0.7f, stroke)   // white wall
        fill.color = Color.rgb(0xB8, 0xC2, 0xD0); c.drawCircle(x, y, r * 0.56f, fill)
        c.save(); c.translate(x, y); c.rotate(t * 620f * pose.dvAura)
        fill.color = Color.rgb(0x56, 0x60, 0x70); for (i in 0 until 5) { c.rotate(72f); c.drawCircle(0f, -r * 0.37f, r * 0.1f, fill) }
        c.restore()
        fill.color = Color.rgb(0xF4, 0xF7, 0xFB); c.drawCircle(x, y, r * 0.21f, fill); stroke.color = Color.rgb(0x7A, 0x84, 0x94); stroke.strokeWidth = 1f; c.drawCircle(x, y, r * 0.21f, stroke)
    }

    override fun drawFront(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        c.save(); c.concat(rig.hips)
        fill.alpha = 255; fill.shader = null; outline.strokeWidth = OW
        // exhaust pipe and rear bumper
        stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = 7f; c.drawLine(-70f, 21f, -81f, 21f, stroke); stroke.color = Color.rgb(0x9A, 0xA4, 0xB2); stroke.strokeWidth = 3.4f; c.drawLine(-70f, 21f, -81f, 21f, stroke)
        wheel(c, 61f, 13f, t)
        // windscreen: a raked pane in a slim dark frame, two glints and a wiper
        pth.reset(); pth.moveTo(44f, -113f); pth.lineTo(53f, -113f); pth.quadTo(66f, -72f, 72f, -28f); pth.lineTo(54f, -26f); pth.quadTo(52f, -72f, 44f, -113f); pth.close()
        fill.color = Color.argb(120, 0xCF, 0xEE, 0xFF); c.drawPath(pth, fill)
        c.save(); c.clipPath(pth); stroke.color = Color.argb(190, 255, 255, 255); stroke.strokeWidth = 4f; c.drawLine(46f, -72f, 64f, -94f, stroke); stroke.strokeWidth = 2f; c.drawLine(48f, -62f, 68f, -86f, stroke); c.restore()
        stroke.color = Color.rgb(0x3A, 0x3A, 0x42); stroke.strokeWidth = 1.8f; c.drawLine(67f, -31f, 60f, -60f, stroke)
        stroke.color = OUTLINE; stroke.strokeWidth = 4.6f; c.drawPath(pth, stroke); stroke.color = Color.rgb(0x46, 0x4A, 0x56); stroke.strokeWidth = 1.5f; c.drawPath(pth, stroke)
        // the canopy: one soft piece from the sun visor, over the top and down the back
        pth.reset(); pth.moveTo(62f, -109f); pth.cubicTo(58f, -126f, 34f, -140f, -8f, -140f); pth.cubicTo(-52f, -140f, -76f, -130f, -79f, -100f); pth.cubicTo(-81f, -74f, -80f, -48f, -77f, -20f)
        pth.lineTo(-47f, -20f); pth.cubicTo(-51f, -46f, -52f, -74f, -49f, -92f); pth.quadTo(-47f, -106f, -32f, -107f); pth.lineTo(56f, -106f); pth.quadTo(62f, -105f, 62f, -109f); pth.close()
        fill.alpha = 255; fill.shader = roofShader; c.drawPath(pth, fill); fill.shader = null
        c.save(); c.clipPath(pth)
        fill.color = Color.argb(70, 0xB8, 0x6C, 0x00); tmp.reset(); tmp.moveTo(-90f, -96f); tmp.quadTo(-66f, -96f, -62f, -10f); tmp.lineTo(-90f, -10f); tmp.close(); c.drawPath(tmp, fill)   // soft shade down the back
        stroke.color = YELLOW_DARK; stroke.strokeWidth = 1.7f   // the ribs under the cloth
        for (x in floatArrayOf(-44f, -12f, 20f)) { tmp.reset(); tmp.moveTo(x - 3f, -141f); tmp.quadTo(x + 1f, -124f, x, -106f); c.drawPath(tmp, stroke) }
        tmp.reset(); tmp.moveTo(-80f, -88f); tmp.quadTo(-66f, -94f, -50f, -90f); c.drawPath(tmp, stroke); tmp.reset(); tmp.moveTo(-80f, -56f); tmp.quadTo(-66f, -61f, -51f, -57f); c.drawPath(tmp, stroke)
        c.restore()
        stroke.color = OUTLINE; stroke.strokeWidth = 6.2f; canopyEdge(c); stroke.color = GREEN; stroke.strokeWidth = 3.4f; canopyEdge(c)   // green piping round the opening
        c.drawPath(pth.apply { canopy(this) }, outline)
        stroke.color = Color.argb(190, 255, 255, 255); stroke.strokeWidth = 3f; tmp.reset(); tmp.moveTo(-62f, -121f); tmp.quadTo(-44f, -133f, -14f, -133.5f); c.drawPath(tmp, stroke); c.drawLine(-4f, -133.3f, 2f, -133f, stroke)
        // the body: a low door line that sweeps up into the round nose
        body(pth); fill.alpha = 255; fill.shader = bodyShader; c.drawPath(pth, fill); fill.shader = null
        c.save(); c.clipPath(pth)
        fill.color = GREEN; tmp.reset(); tmp.moveTo(-90f, -3f); tmp.cubicTo(-40f, -8f, 20f, 4f, 52f, -4f); tmp.cubicTo(66f, -8f, 76f, -14f, 90f, -14f); tmp.lineTo(90f, 40f); tmp.lineTo(-90f, 40f); tmp.close(); c.drawPath(tmp, fill)
        stroke.color = Color.WHITE; stroke.strokeWidth = 2f; tmp.reset(); tmp.moveTo(-90f, -3f); tmp.cubicTo(-40f, -8f, 20f, 4f, 52f, -4f); tmp.cubicTo(66f, -8f, 76f, -14f, 90f, -14f); c.drawPath(tmp, stroke)
        fill.color = GREEN_DARK; c.drawRect(-90f, 15f, 90f, 30f, fill)
        stroke.color = Color.argb(200, 255, 255, 255); stroke.strokeWidth = 2.2f; tmp.reset(); tmp.moveTo(56f, -30f); tmp.quadTo(70f, -31f, 75f, -20f); c.drawPath(tmp, stroke)
        c.restore()
        c.drawPath(pth, outline)
        // auto art: a red heart with two little leaves and dots
        fill.color = Color.rgb(0xFF, 0xD6, 0x3E); for (x in floatArrayOf(-20f, -13f, 21f, 28f)) c.drawCircle(x, 7.5f, 1.7f, fill)
        for (d in intArrayOf(-1, 1)) { c.save(); c.translate(4f + d * 9f, 7f); c.rotate(d * 24f); oval.set(-4.6f, -2f, 4.6f, 2f); c.drawOval(oval, fill); c.restore() }
        fill.color = Color.rgb(0xF2, 0x3C, 0x48); heart(c, 4f, 7f, 5f)
        // rear wheel under a wide round arch
        fill.color = Color.rgb(0x1E, 0x1E, 0x24); c.drawCircle(-50f, 19f, 17.5f, fill)
        wheel(c, -50f, 14.5f, t)
        stroke.color = OUTLINE; stroke.strokeWidth = 9f; oval.set(-69f, 0f, -31f, 38f); c.drawArc(oval, 184f, 172f, false, stroke); stroke.color = YELLOW; stroke.strokeWidth = 5f; c.drawArc(oval, 184f, 172f, false, stroke)
        stroke.color = Color.argb(170, 255, 255, 255); stroke.strokeWidth = 1.6f; oval.set(-70f, -1f, -30f, 39f); c.drawArc(oval, 215f, 50f, false, stroke)
        // rubber running board
        fill.color = Color.rgb(0x3C, 0x3E, 0x48); oval.set(-29f, 17f, 44f, 23.5f); c.drawRoundRect(oval, 3f, 3f, fill); outline.strokeWidth = 1.8f; c.drawRoundRect(oval, 3f, 3f, outline)
        // front mudguard hugging the single front wheel
        stroke.color = OUTLINE; stroke.strokeWidth = 9f; oval.set(44.5f, 4.5f, 77.5f, 37.5f); c.drawArc(oval, 192f, 156f, false, stroke); stroke.color = YELLOW; stroke.strokeWidth = 5f; c.drawArc(oval, 192f, 156f, false, stroke)
        stroke.color = Color.argb(170, 255, 255, 255); stroke.strokeWidth = 1.6f; oval.set(43.5f, 3.5f, 78.5f, 38.5f); c.drawArc(oval, 225f, 45f, false, stroke)
        // tail lamp, engine vents, blinker
        fill.color = Color.rgb(0xE8, 0x2E, 0x34); oval.set(-80f, -15f, -74f, -5f); c.drawRoundRect(oval, 2.5f, 2.5f, fill); outline.strokeWidth = 1.5f; c.drawRoundRect(oval, 2.5f, 2.5f, outline)
        stroke.color = YELLOW_DARK; stroke.strokeWidth = 1.8f; for (i in 0..2) c.drawLine(-66f + i * 6f, -14.5f, -64f + i * 6f, -8.5f, stroke)
        fill.color = Color.rgb(0xFF, 0x8A, 0x1E); oval.set(57f, -19f, 64f, -14f); c.drawRoundRect(oval, 2.5f, 2.5f, fill); outline.strokeWidth = 1.3f; c.drawRoundRect(oval, 2.5f, 2.5f, outline)
        // headlight in a chrome bowl
        if (p.dvFire > 0.05f) {
            fill.shader = RadialGradient(80f, -12f, 32f, Color.argb((200 * p.dvFire).toInt(), 255, 240, 160), Color.argb(0, 255, 240, 160), Shader.TileMode.CLAMP); fill.alpha = 255; c.drawCircle(80f, -12f, 32f, fill); fill.shader = null
        }
        fill.color = CHROME; c.drawCircle(76f, -12f, 8.4f, fill); outline.strokeWidth = 2f; c.drawCircle(76f, -12f, 8.4f, outline)
        fill.color = Color.rgb(0xFF, 0xF0, 0xA8); c.drawCircle(77f, -12f, 5.8f, fill); fill.color = Color.WHITE; c.drawCircle(75f, -14.4f, 1.9f, fill)
        // round mirror on its stalk
        stroke.color = OUTLINE; stroke.strokeWidth = 2.4f; tmp.reset(); tmp.moveTo(65f, -60f); tmp.quadTo(72f, -60f, 74f, -66f); c.drawPath(tmp, stroke)
        fill.color = CHROME; oval.set(70f, -79f, 80f, -65f); c.drawOval(oval, fill); outline.strokeWidth = 1.8f; c.drawOval(oval, outline); fill.color = Color.rgb(0xBF, 0xE6, 0xFF); oval.set(72f, -77f, 78f, -67f); c.drawOval(oval, fill)
        // bulb horn by the driver's hand
        if (on("horn")) {
            val sq = p.dvSpell.coerceIn(0f, 1f)
            c.save(); c.translate(0f, -3f); outline.strokeWidth = 1.8f
            fill.color = GOLD; pth.reset(); pth.moveTo(47f, -31f); pth.lineTo(55f, -32f); pth.quadTo(61f, -33f, 65f, -39f); pth.quadTo(68f, -30f, 65f, -21f); pth.quadTo(61f, -27f, 55f, -28f); pth.lineTo(47f, -28f); pth.close(); c.drawPath(pth, fill); c.drawPath(pth, outline)
            fill.color = Color.rgb(0xD8, 0x2A, 0x34); oval.set(35f + 2f * sq, -36f + 3f * sq, 48f, -24f - 3f * sq); c.drawOval(oval, fill); c.drawOval(oval, outline)
            fill.color = Color.argb(150, 255, 255, 255); c.drawCircle(40f, -32.5f + 2f * sq, 1.6f, fill)
            if (sq > 0.3f) { stroke.color = Color.rgb(0xE0, 0x38, 0x38); stroke.strokeWidth = 2.6f; for (i in 0..1) { val q = 8f + i * 7f; oval.set(68f - q, -30f - q, 68f + q, -30f + q); c.drawArc(oval, -38f, 76f, false, stroke) } }
            c.restore()
        }
        val sw = 4f * sin(t * 4f) + p.bodyRot * -0.6f
        if (on("garland")) {
            // marigolds in two soft loops along the roof edge, a longer flower at each end
            for (loop in 0..1) for (i in 0..7) {
                val f = i / 7f; val x = -36f + loop * 42f + 42f * f; val y = -106f + 4f * f * (1f - f) * 4f
                marigold(c, x, y, 3.1f, if (i % 2 == 0) MARIGOLD else Color.rgb(0xFF, 0xDA, 0x3A))
            }
            for (x in floatArrayOf(-36f, 48f)) for (i in 1..2) marigold(c, x + sw * 0.12f * i, -106f + i * 6f, 3.1f, if (i == 1) Color.rgb(0xFF, 0xDA, 0x3A) else Color.rgb(0xF2, 0x4C, 0x2E))
            // lemon and chillies swinging from the sun visor
            c.save(); c.translate(60f, -106f); c.rotate(-sw * 1.6f)
            stroke.color = Color.rgb(0x50, 0x40, 0x30); stroke.strokeWidth = 1.2f; c.drawLine(0f, 0f, 0f, 20f, stroke)
            outline.strokeWidth = 1.2f
            fill.color = Color.rgb(0x38, 0xA8, 0x48)
            for ((i, a) in floatArrayOf(-34f, 30f, -8f).withIndex()) { c.save(); c.translate(0f, 17f + i); c.rotate(a); tmp.reset(); tmp.moveTo(-1.9f, 0f); tmp.quadTo(-2f, 6f, 1.6f, 11f); tmp.quadTo(2.6f, 5f, 1.9f, 0f); tmp.close(); c.drawPath(tmp, fill); c.drawPath(tmp, outline); c.restore() }
            fill.color = Color.rgb(0xFF, 0xE0, 0x3A); oval.set(-4.6f, 7.5f, 4.6f, 18f); c.drawOval(oval, fill); c.drawOval(oval, outline); fill.color = Color.argb(200, 255, 255, 255); c.drawCircle(-1.5f, 11f, 1.3f, fill)
            c.restore()
        }
        outline.strokeWidth = OW
        c.restore()
        // a raised left arm leans out of the side, in front of the auto
        if (armOut(p)) arm(c, rig.armLUpper, rig.armLFore, rig)
        popBody(c)
    }

    private fun canopy(q: Path) {
        q.reset(); q.moveTo(62f, -109f); q.cubicTo(58f, -126f, 34f, -140f, -8f, -140f); q.cubicTo(-52f, -140f, -76f, -130f, -79f, -100f); q.cubicTo(-81f, -74f, -80f, -48f, -77f, -20f)
    }
    private fun canopyEdge(c: Canvas) {
        tmp.reset(); tmp.moveTo(60f, -106.5f); tmp.lineTo(-32f, -107f); tmp.quadTo(-47f, -106f, -49f, -92f); tmp.cubicTo(-52f, -74f, -51f, -46f, -47f, -18f); c.drawPath(tmp, stroke)
    }
    private fun body(q: Path) {
        q.reset(); q.moveTo(-78f, -22f); q.lineTo(-44f, -22f); q.cubicTo(-32f, -22f, -30f, -15f, -20f, -15f); q.lineTo(34f, -15f); q.cubicTo(44f, -15f, 44f, -33f, 56f, -34f)
        q.cubicTo(74f, -35f, 83f, -20f, 81f, 0f); q.quadTo(80f, 8f, 74f, 9f); q.lineTo(48f, 10f); q.quadTo(44f, 20f, 40f, 20f); q.lineTo(-72f, 20f); q.quadTo(-80f, 0f, -78f, -22f); q.close()
    }
    private fun marigold(c: Canvas, x: Float, y: Float, r: Float, col: Int) {
        fill.color = OUTLINE; c.drawCircle(x, y, r + 1f, fill); fill.color = col; c.drawCircle(x, y, r, fill); fill.color = Color.argb(70, 0xB0, 0x30, 0x00); c.drawCircle(x, y, r * 0.45f, fill)
    }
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
    // windscreen, canopy flowing down the back, body sweeping into the round nose
    fill.color = Color.argb(150, 0xCF, 0xEE, 0xFF); path.reset(); path.moveTo(25f, -70f); path.lineTo(31f, -70f); path.quadTo(39f, -44f, 42f, -18f); path.lineTo(32f, -18f); path.close(); c.drawPath(path, fill); c.drawPath(path, line)
    fill.color = body; path.reset(); path.moveTo(37f, -68f); path.cubicTo(32f, -82f, 14f, -88f, -8f, -88f); path.cubicTo(-38f, -88f, -50f, -80f, -50f, -58f); path.lineTo(-49f, -16f); path.lineTo(-31f, -16f); path.lineTo(-32f, -56f); path.quadTo(-31f, -66f, -22f, -67f); path.close(); c.drawPath(path, fill); c.drawPath(path, line)
    path.reset(); path.moveTo(-49f, -18f); path.lineTo(-28f, -18f); path.quadTo(-22f, -12f, -14f, -12f); path.lineTo(20f, -12f); path.quadTo(28f, -24f, 38f, -23f); path.cubicTo(52f, -22f, 54f, -8f, 51f, 3f); path.lineTo(-46f, 3f); path.quadTo(-50f, -8f, -49f, -18f); path.close(); c.drawPath(path, fill)
    c.save(); c.clipPath(path); fill.color = AutoRenderer.GREEN; c.drawRect(-52f, -5f, 54f, 5f, fill); c.restore(); c.drawPath(path, line)
    fill.color = Color.rgb(0xFF, 0xF3, 0xB8); c.drawCircle(49f, -11f, 5f, fill); line.strokeWidth = 2f; c.drawCircle(49f, -11f, 5f, line)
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
