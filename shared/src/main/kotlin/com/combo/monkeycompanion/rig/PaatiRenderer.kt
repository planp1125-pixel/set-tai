package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.combo.monkeycompanion.character.Wear
import com.combo.monkeycompanion.rig.MonkeyRig.Companion.LEG
import kotlin.math.cos
import kotlin.math.sin

/**
 * v10.127 Paati (id "paati"): an ORIGINAL chibi grandma. Silver hair in a big bun with a jasmine ring, big round
 * glasses, a kumkum dot, gold nose studs, a maroon cotton saree with a gold border over a green blouse, and her famous
 * blue-and-white slippers.
 * Pose slots she reads: dvSpell = the slipper is in her right hand, dvPortal = that slipper is not on her foot,
 * dvAura = a laddu in her hand, dvFire = the little aarti plate with a flame. No RNG.
 */
class PaatiRenderer : V1014BodyRenderer() {
    companion object {
        val SKIN = Color.rgb(0xD0, 0x96, 0x6C)
        val SKIN_SHADE = Color.rgb(0x9A, 0x62, 0x3E)
        val SKIN_LIGHT = Color.rgb(0xEC, 0xBC, 0x96)
        val HAIR = Color.rgb(0xD9, 0xD9, 0xE0)
        val HAIR_SHADE = Color.rgb(0xA4, 0xA4, 0xB2)
        val SAREE = Color.rgb(0xB0, 0x1E, 0x46)
        val SAREE_DARK = Color.rgb(0x7E, 0x10, 0x30)
        val SAREE_LIGHT = Color.rgb(0xD4, 0x42, 0x66)
        val GOLD = Color.rgb(0xF4, 0xBE, 0x30)
        val GOLD_DARK = Color.rgb(0xC0, 0x8A, 0x12)
        val BLOUSE = Color.rgb(0x1F, 0x8A, 0x5C)
        val FRAME = Color.rgb(0x5A, 0x2E, 0x1A)
        val SLIPPER = Color.rgb(0x2C, 0x7B, 0xE5)
        val SLIPPER_TOP = Color.rgb(0xF6, 0xF8, 0xFC)
        val JASMINE = Color.rgb(0xFF, 0xFF, 0xF4)
        val LADDU = Color.rgb(0xF5, 0x9E, 0x1E)
        val LADDU_DARK = Color.rgb(0xC8, 0x70, 0x0C)
    }
    override val skin = SKIN
    override val skinShade = SKIN_SHADE
    override val hair = HAIR
    private val face = Path().apply {
        moveTo(0f, -67f); cubicTo(19f, -67f, 30f, -54f, 30f, -36f); cubicTo(30f, -18f, 17f, -6f, 0f, -6f)
        cubicTo(-17f, -6f, -30f, -18f, -30f, -36f); cubicTo(-30f, -54f, -19f, -67f, 0f, -67f); close()
    }
    private val faceShader = RadialGradient(-7f, -46f, 44f, intArrayOf(SKIN_LIGHT, SKIN, SKIN_SHADE), floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP)
    private val skirtShader = LinearGradient(-32f, 0f, 32f, 0f, intArrayOf(SAREE_DARK, SAREE_LIGHT, SAREE, SAREE_DARK), floatArrayOf(0f, 0.34f, 0.66f, 1f), Shader.TileMode.CLAMP)

    override fun drawJets(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit
    override val faceBox: FloatArray get() = BOX
    private val BOX = floatArrayOf(-38f, -100f, 38f, 4f)

    override fun drawBehind(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        pushBody(c, rig, p)
        c.save(); c.concat(rig.head)
        // the bun on top, with its ring of jasmine
        fill.shader = null; fill.color = HAIR
        c.drawCircle(0f, -78f, 14.5f, fill); c.drawCircle(0f, -78f, 14.5f, outline)
        stroke.shader = null; stroke.color = HAIR_SHADE; stroke.strokeWidth = 1.5f
        oval.set(-9f, -87f, 9f, -70f); c.drawArc(oval, 200f, 250f, false, stroke)
        oval.set(-4.5f, -82.5f, 4.5f, -74f); c.drawArc(oval, 160f, 260f, false, stroke)
        c.restore()
    }

    override fun drawLegs(c: Canvas, rig: MonkeyRig) {
        limb(c, rig.legL, LEG, 9f, SKIN, true); limb(c, rig.legR, LEG, 9f, SKIN, true)
        limb(c, rig.legL, LEG, 9f, SKIN, false); limb(c, rig.legR, LEG, 9f, SKIN, false)
        for ((i, m) in arrayOf(rig.legL, rig.legR).withIndex()) {
            val s = if (i == 0) -1f else 1f
            blob(c, m, s * 1.5f, LEG + 1.5f, 7.8f, 4.6f, SKIN)
            if (i == 1 && pose.dvPortal > 0.5f) continue   // that slipper is busy
            c.save(); c.concat(m); c.translate(s * 1.5f, LEG + 4f)
            fill.shader = null; fill.color = SLIPPER
            oval.set(-10f, 0.4f, 10f, 5f); c.drawRoundRect(oval, 2.3f, 2.3f, fill)
            fill.color = SLIPPER_TOP; oval.set(-10f, 0f, 10f, 2.2f); c.drawRoundRect(oval, 1.1f, 1.1f, fill)
            outline.strokeWidth = 1.3f; oval.set(-10f, 0f, 10f, 5f); c.drawRoundRect(oval, 2.3f, 2.3f, outline); outline.strokeWidth = OW
            stroke.shader = null; stroke.color = SLIPPER; stroke.strokeWidth = 2.6f
            tmp.reset(); tmp.moveTo(-6.5f, 0f); tmp.quadTo(0f, -7f, 6.5f, 0f); c.drawPath(tmp, stroke)
            c.restore()
        }
    }

    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        val p = pose
        c.save(); c.concat(rig.hips)
        // blouse
        fill.shader = null; fill.color = BLOUSE; c.drawPath(suit, fill); c.drawPath(suit, outline)
        // a soft midriff line of skin, then the saree from the waist to the ankles
        val sway = ((p.legRSwing - p.legLSwing) * 0.12f).coerceIn(-6f, 6f)
        val sit = ((minOf(p.legLSwing, p.legRSwing) - 25f) / 40f).coerceIn(0f, 1f)   // sitting: the saree pools in her lap
        val top = -24f; val bot = 27f - 17f * sit; val tw = 22.5f; val bw = 29f
        tmp.reset(); tmp.moveTo(-tw, top); tmp.cubicTo(-tw - 5f, top + 14f, -bw + sway, bot - 14f, -bw + sway, bot)
        tmp.quadTo(sway, bot + 4.5f, bw + sway, bot); tmp.cubicTo(bw + sway, bot - 14f, tw + 5f, top + 14f, tw, top); tmp.close()
        fill.alpha = 255; fill.shader = skirtShader; c.drawPath(tmp, fill); fill.shader = null
        c.save(); c.clipPath(tmp)
        stroke.shader = null; stroke.color = SAREE_DARK; stroke.strokeWidth = 1.5f
        for (i in -2..2) c.drawLine(4f + i * 4.6f, top + 2f, 4f + i * 7f + sway, bot, stroke)   // front pleats
        fill.color = GOLD; tmp2.reset(); tmp2.moveTo(-60f, bot - 7.5f); tmp2.quadTo(sway, bot - 3f, 60f, bot - 7.5f); tmp2.lineTo(60f, bot + 9f); tmp2.lineTo(-60f, bot + 9f); tmp2.close(); c.drawPath(tmp2, fill)
        stroke.color = SAREE_DARK; stroke.strokeWidth = 1.3f
        for (i in -6..6) { val x = i * 5.2f + sway; c.drawLine(x - 1.6f, bot + 0.6f, x, bot - 3f, stroke); c.drawLine(x, bot - 3f, x + 1.6f, bot + 0.6f, stroke) }
        c.restore()
        c.drawPath(tmp, outline)
        // the pallu: a broad band from her right hip up over her left shoulder
        tmp.reset(); tmp.moveTo(tw + 1f, top + 9f); tmp.cubicTo(10f, top + 2f, -2f, -44f, -6f, -60f)
        tmp.lineTo(-20f, -54f); tmp.cubicTo(-24f, -42f, -24f, -30f, -tw - 0.5f, top + 7f); tmp.quadTo(0f, top + 17f, tw + 1f, top + 9f); tmp.close()
        fill.color = SAREE; c.drawPath(tmp, fill); outline.strokeWidth = 1.8f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        stroke.color = GOLD; stroke.strokeWidth = 4f
        tmp.reset(); tmp.moveTo(tw - 2f, top + 8f); tmp.cubicTo(9f, top, -3.5f, -44f, -7.8f, -57f); c.drawPath(tmp, stroke)
        stroke.color = GOLD_DARK; stroke.strokeWidth = 1f; c.drawPath(tmp, stroke)
        // a thin gold chain
        stroke.color = GOLD; stroke.strokeWidth = 1.8f
        tmp.reset(); tmp.moveTo(-8f, -57f); tmp.quadTo(3f, -40f, 10f, -56f); c.drawPath(tmp, stroke)
        fill.color = GOLD; c.drawCircle(2.4f, -47.5f, 2.2f, fill)
        c.restore()
    }
    private val tmp2 = Path()

    override fun drawArms(c: Canvas, rig: MonkeyRig) {
        for (u in arrayOf(rig.armLUpper, rig.armRUpper)) limb(c, u, rig.upperLen, 9f, SKIN, true)
        for (f in arrayOf(rig.armLFore, rig.armRFore)) limb(c, f, rig.foreLen, 7.5f, SKIN, true)
        for (u in arrayOf(rig.armLUpper, rig.armRUpper)) limb(c, u, rig.upperLen, 9f, SKIN, false)
        for (f in arrayOf(rig.armLFore, rig.armRFore)) limb(c, f, rig.foreLen, 7.5f, SKIN, false)
        for ((i, u) in arrayOf(rig.armLUpper, rig.armRUpper).withIndex()) {
            blob(c, u, 0f, 5f, 8.6f, 9f, if (i == 0) SAREE else BLOUSE)
            c.save(); c.concat(u); stroke.shader = null; stroke.color = GOLD; stroke.strokeWidth = 2f
            oval.set(-7.5f, 7.5f, 7.5f, 14.5f); c.drawArc(oval, 15f, 150f, false, stroke); c.restore()
        }
        val p = pose
        if (p.dvSpell > 0.5f) { c.save(); c.concat(rig.armRFore); c.translate(0f, rig.foreLen + 3f); c.rotate(90f); drawSlipper(c, 0f, -4f, 18f); c.restore() }
        for (f in arrayOf(rig.armLFore, rig.armRFore)) {
            blob(c, f, 0f, rig.foreLen + 1.5f, 6.6f, 6.6f, SKIN)
            c.save(); c.concat(f); stroke.shader = null; stroke.color = GOLD; stroke.strokeWidth = 1.9f
            c.drawLine(-4.6f, rig.foreLen - 4.6f, 4.6f, rig.foreLen - 4.6f, stroke); stroke.color = Color.rgb(0x22, 0xA8, 0x62)
            c.drawLine(-4.6f, rig.foreLen - 2.2f, 4.6f, rig.foreLen - 2.2f, stroke); c.restore()
        }
        if (p.dvAura > 0.05f) { c.save(); c.concat(rig.armRFore); c.translate(0f, rig.foreLen + 8f); drawLaddu(c, 0f, 0f, 7.5f * p.dvAura); c.restore() }
        if (p.dvFire > 0.05f) {
            c.save(); c.concat(rig.armRFore); c.translate(0f, rig.foreLen + 5f)
            rig.armRFore.getValues(mv); c.rotate(-Math.toDegrees(kotlin.math.atan2(mv[3].toDouble(), mv[0].toDouble())).toFloat())
            fill.shader = null; fill.color = GOLD; oval.set(-12f, -2f, 12f, 4f); c.drawOval(oval, fill); outline.strokeWidth = 1.4f; c.drawOval(oval, outline); outline.strokeWidth = OW
            val fl = 1f + 0.15f * sin(now * 17f)
            fill.color = Color.rgb(0xFF, 0x8C, 0x1A); tmp.reset(); tmp.moveTo(-5f, 0f); tmp.quadTo(-5f, -9f, 0f, -17f * fl); tmp.quadTo(5f, -9f, 5f, 0f); tmp.close(); c.drawPath(tmp, fill)
            fill.color = Color.rgb(0xFF, 0xE8, 0x7A); tmp.reset(); tmp.moveTo(-2.6f, 0f); tmp.quadTo(-2.6f, -5f, 0f, -9.5f * fl); tmp.quadTo(2.6f, -5f, 2.6f, 0f); tmp.close(); c.drawPath(tmp, fill)
            c.restore()
        }
    }
    private val mv = FloatArray(9)

    /** Her slipper seen from above, toe up, half-length [r] (also used big by the screen effect). */
    private fun drawSlipper(c: Canvas, x: Float, y: Float, r: Float) = paintSlipper(c, x, y, r, fill, outline, stroke, tmp)
    private fun drawLaddu(c: Canvas, x: Float, y: Float, r: Float) = paintLaddu(c, x, y, r, fill, outline)

    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) {
        for (s in intArrayOf(-1, 1)) {   // ears and gold studs
            fill.shader = null; fill.color = SKIN; oval.set(s * 29.5f - 4.5f, -41f, s * 29.5f + 4.5f, -29f); c.drawOval(oval, fill)
            outline.strokeWidth = 1.5f; c.drawOval(oval, outline); outline.strokeWidth = OW
            fill.color = GOLD; c.drawCircle(s * 30.5f, -28.5f, 2.6f, fill)
        }
        fill.alpha = 255; fill.shader = faceShader; c.drawPath(face, fill); fill.shader = null
        outline.strokeWidth = 2f; c.drawPath(face, outline)
        // silver hair: parted in the middle and combed back
        fill.color = HAIR
        tmp.reset(); tmp.moveTo(-31.5f, -34f); tmp.cubicTo(-35f, -62f, -19f, -74f, 0f, -74f); tmp.cubicTo(19f, -74f, 35f, -62f, 31.5f, -34f)
        tmp.quadTo(28f, -52f, 15f, -57.5f); tmp.quadTo(6f, -60.5f, 0f, -64f); tmp.quadTo(-6f, -60.5f, -15f, -57.5f); tmp.quadTo(-28f, -52f, -31.5f, -34f); tmp.close()
        c.drawPath(tmp, fill); outline.strokeWidth = 1.7f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        stroke.shader = null; stroke.color = HAIR_SHADE; stroke.strokeWidth = 1.3f
        for (s in intArrayOf(-1, 1)) for (k in 0..1) { tmp.reset(); tmp.moveTo(s * (4f + k * 6f), -70f + k * 1.5f); tmp.quadTo(s * (18f + k * 4f), -67f + k * 2f, s * (26f + k * 2f), -52f + k * 5f); c.drawPath(tmp, stroke) }
        stroke.color = SKIN_SHADE; stroke.strokeWidth = 1.2f; c.drawLine(0f, -65f, 0f, -72.5f, stroke)
        if (on("jasmine")) for (i in 0 until 11) {   // jasmine round the foot of the bun
            val a = Math.toRadians(200.0 + i * 14.0).toFloat()
            fill.color = JASMINE; val x = 19f * cos(a); val y = -68f + 11f * sin(a)
            c.drawCircle(x, y, 3.3f, fill); outline.strokeWidth = 0.9f; c.drawCircle(x, y, 3.3f, outline); outline.strokeWidth = OW
        }
        // kumkum, smile lines
        fill.color = Color.rgb(0xD0, 0x10, 0x30); c.drawCircle(p.lookX * 0.3f, -50f, 2.7f, fill)
        stroke.color = SKIN_SHADE; stroke.strokeWidth = 1.1f; stroke.alpha = 150
        for (s in intArrayOf(-1, 1)) {
            tmp.reset(); tmp.moveTo(s * 8.5f, -22.5f); tmp.quadTo(s * 12f, -18f, s * 10.5f, -13.5f); c.drawPath(tmp, stroke)
            c.drawLine(s * 23.5f, -35f, s * 26.5f, -37f, stroke); c.drawLine(s * 23.5f, -32.5f, s * 27f, -32.5f, stroke)
        }
        stroke.alpha = 255
    }
    override fun drawCheeks(c: Canvas, p: Pose) = cuteGirlCheeks(c, p)
    override fun drawEyes(c: Canvas, p: Pose) = cuteGirlEyes(c, p)
    override fun drawBrows(c: Canvas, p: Pose) = cuteGirlBrows(c, p, HAIR_SHADE)
    override fun drawNose(c: Canvas, p: Pose) {
        cuteGirlNose(c, p, SKIN_SHADE)
        fill.shader = null; fill.color = GOLD; c.drawCircle(-4.4f + p.lookX * 0.5f, -25f, 1.3f, fill); c.drawCircle(4.4f + p.lookX * 0.5f, -25f, 1.3f, fill)
    }
    override fun drawMouth(c: Canvas, p: Pose) { c.save(); c.translate(0f, 1.5f); cuteGirlMouth(c, p); c.restore() }

    override fun drawHeadExtras(c: Canvas, p: Pose, t: Float) {
        if (!on("glasses")) return
        stroke.shader = null; stroke.color = FRAME; stroke.strokeWidth = 2.1f
        for (s in intArrayOf(-1, 1)) {
            fill.shader = null; fill.color = Color.argb(38, 255, 255, 255); c.drawCircle(s * 11.3f, -33.5f, 10.2f, fill)
            c.drawCircle(s * 11.3f, -33.5f, 10.2f, stroke)
            c.drawLine(s * 21.5f, -35f, s * 29f, -37f, stroke)
        }
        tmp.reset(); tmp.moveTo(-1.8f, -35f); tmp.quadTo(0f, -37.5f, 1.8f, -35f); c.drawPath(tmp, stroke)
        stroke.color = Color.argb(150, 255, 255, 255); stroke.strokeWidth = 1.5f
        for (s in intArrayOf(-1, 1)) c.drawLine(s * 11.3f - 6.5f, -36f, s * 11.3f - 3.5f, -40f, stroke)
    }
    override fun drawFront(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) { popBody(c) }
}

/** A blue-and-white rubber slipper from above, toe up, centred at ([x],[y]), half-length [r]. */
internal fun paintSlipper(c: Canvas, x: Float, y: Float, r: Float, fill: android.graphics.Paint, outline: android.graphics.Paint, stroke: android.graphics.Paint, path: Path) {
    val keep = outline.strokeWidth
    c.save(); c.translate(x, y)
    path.reset(); path.moveTo(0f, -r)
    path.cubicTo(r * 0.52f, -r, r * 0.56f, -r * 0.35f, r * 0.36f, r * 0.12f); path.cubicTo(r * 0.30f, r * 0.4f, r * 0.42f, r, 0f, r)
    path.cubicTo(-r * 0.42f, r, -r * 0.30f, r * 0.4f, -r * 0.36f, r * 0.12f); path.cubicTo(-r * 0.56f, -r * 0.35f, -r * 0.52f, -r, 0f, -r); path.close()
    fill.shader = null; fill.color = PaatiRenderer.SLIPPER; c.save(); c.translate(r * 0.06f, r * 0.07f); c.drawPath(path, fill); c.restore()
    fill.color = PaatiRenderer.SLIPPER_TOP; c.drawPath(path, fill)
    outline.strokeWidth = maxOf(1.2f, r * 0.06f); c.drawPath(path, outline)
    fill.color = Color.argb(60, 0x2C, 0x7B, 0xE5)
    for (i in 0..2) c.drawCircle(0f, r * (0.42f + i * 0.18f), r * 0.05f, fill)
    stroke.shader = null; stroke.color = PaatiRenderer.SLIPPER; stroke.strokeWidth = r * 0.17f
    path.reset(); path.moveTo(-r * 0.4f, r * 0.05f); path.quadTo(-r * 0.3f, -r * 0.5f, 0f, -r * 0.62f); path.quadTo(r * 0.3f, -r * 0.5f, r * 0.4f, r * 0.05f); c.drawPath(path, stroke)
    c.restore(); outline.strokeWidth = keep
}

/** One orange laddu with a few raisins. */
internal fun paintLaddu(c: Canvas, x: Float, y: Float, r: Float, fill: android.graphics.Paint, outline: android.graphics.Paint) {
    val keep = outline.strokeWidth
    fill.shader = null; fill.color = PaatiRenderer.LADDU; c.drawCircle(x, y, r, fill)
    fill.color = PaatiRenderer.LADDU_DARK
    for (i in 0 until 7) { val a = i * 2.4f; val d = r * (0.25f + 0.09f * i); c.drawCircle(x + d * cos(a), y + d * sin(a), r * 0.13f, fill) }
    fill.color = Color.argb(130, 255, 235, 170); c.drawCircle(x - r * 0.35f, y - r * 0.38f, r * 0.22f, fill)
    outline.strokeWidth = maxOf(1.2f, r * 0.1f); c.drawCircle(x, y, r, outline); outline.strokeWidth = keep
}

object PaatiPeek : PeekFace("paati") {
    override val wardrobeShown = setOf("glasses")
    override fun drawFace(c: Canvas, wear: Wear?, s: State) {
        val tw = s.tw; val cy = s.cy; val bob = if (s.peeking) sin(s.t * 6f) * 0.08f * tw else 0f
        fill(PaatiRenderer.HAIR); c.drawCircle(-0.05f * tw, cy - 0.7f * tw + bob, 0.2f * tw, paint)
        r.set(-0.48f * tw, cy - 0.58f * tw + bob, 0.48f * tw, cy + 0.3f * tw + bob); c.drawOval(r, paint)
        fill(PaatiRenderer.SKIN); r.set(-0.43f * tw, cy - 0.44f * tw + bob, 0.43f * tw, cy + 0.48f * tw + bob); c.drawOval(r, paint)
        fill(PaatiRenderer.HAIR); r.set(-0.45f * tw, cy - 0.56f * tw + bob, 0.45f * tw, cy - 0.18f * tw + bob); c.drawArc(r, 180f, 180f, true, paint)
        fill(Color.rgb(0xD0, 0x10, 0x30)); c.drawCircle(0.08f * tw + s.look * 0.3f, cy - 0.22f * tw + bob, 0.04f * tw, paint)
        for (i in 0..1) {
            val y = eyeY(s, i) + bob
            fill(Color.rgb(0x2A, 0x18, 0x10)); c.drawCircle(0.25f * tw + s.look * 0.5f, y, if (s.blink) 0.02f * tw else 0.08f * tw, paint)
            if (wear?.has("glasses") != false) { stroke(PaatiRenderer.FRAME, 0.045f * tw); c.drawCircle(0.25f * tw, y, 0.16f * tw, paint) }
        }
    }
}
