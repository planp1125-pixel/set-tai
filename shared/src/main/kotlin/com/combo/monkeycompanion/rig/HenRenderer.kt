package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.combo.monkeycompanion.character.Wear
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** v10.127 Clucky, her nest, eggs and chicks (also drawn big by the full-screen effects). Ground at 0,0; she is 185 tall. */
internal object HenArt {
    val INK = Color.rgb(0x5A, 0x48, 0x50)
    val HI = Color.rgb(0xFF, 0xEB, 0xC8)
    val MID = Color.rgb(0xFF, 0xC9, 0x8A)
    val LO = Color.rgb(0xEB, 0xA0, 0x5A)
    val WING = Color.rgb(0xF0, 0xAC, 0x66)
    val CREAM = Color.rgb(0xFF, 0xF6, 0xE6)
    val RED = Color.rgb(0xFF, 0x64, 0x74)
    val SHELL = Color.rgb(0xFF, 0xFD, 0xF8)
    val BEAK = Color.rgb(0xFF, 0x9E, 0x2E)
    private val f = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val l = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val p = Path()
    private val r = RectF()
    private val headShade = RadialGradient(-16f, -137f, 93f, intArrayOf(HI, MID, LO), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
    private val bodyShade = RadialGradient(-10f, -66f, 56f, intArrayOf(HI, MID, LO), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
    private val chickShade = RadialGradient(-15f, -72f, 90f, intArrayOf(Color.rgb(0xFF, 0xF3, 0xA8), Color.rgb(0xFF, 0xDF, 0x5A), Color.rgb(0xF0, 0xB6, 0x2E)), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)

    private fun ov(c: Canvas, x: Float, y: Float, rx: Float, ry: Float, col: Int, w: Float = 2.8f, a: Int = 255) { f.shader = null; f.color = col; f.alpha = a; r.set(x - rx, y - ry, x + rx, y + ry); c.drawOval(r, f); f.alpha = 255; if (w > 0f) { l.color = INK; l.strokeWidth = w; c.drawOval(r, l) } }
    private fun dome(w: Float, top: Float, bot: Float, y: Float) { p.reset(); p.moveTo(0f, y - top); p.cubicTo(w * 0.56f, y - top, w * 0.94f, y - top * 0.6f, w, y); p.cubicTo(w * 1.05f, y + bot * 0.62f, w * 0.62f, y + bot, 0f, y + bot); p.cubicTo(-w * 0.62f, y + bot, -w * 1.05f, y + bot * 0.62f, -w, y); p.cubicTo(-w * 0.94f, y - top * 0.6f, -w * 0.56f, y - top, 0f, y - top); p.close() }
    private fun shaded(c: Canvas, s: Shader, w: Float = 3f) { f.color = Color.BLACK; f.alpha = 255; f.shader = s; c.drawPath(p, f); f.shader = null; l.color = INK; l.strokeWidth = w; c.drawPath(p, l) }

    fun egg(c: Canvas, x: Float, y: Float, u: Float, rot: Float = 0f, w: Float = 3f) {
        c.save(); c.translate(x, y); c.rotate(rot); p.reset(); p.moveTo(0f, -u * 1.25f); p.cubicTo(u * 0.62f, -u * 1.2f, u * 0.95f, -u * 0.1f, u * 0.9f, u * 0.3f); p.cubicTo(u * 0.8f, u * 1.1f, -u * 0.8f, u * 1.1f, -u * 0.9f, u * 0.3f); p.cubicTo(-u * 0.95f, -u * 0.1f, -u * 0.62f, -u * 1.2f, 0f, -u * 1.25f); p.close()
        f.shader = null; f.alpha = 255; f.color = SHELL; c.drawPath(p, f); c.save(); c.clipPath(p); f.color = Color.argb(20, 0xA0, 0x80, 0x90); for (k in 0..2) c.drawCircle(u * (0.72f + 0.09f * k), u * (0.52f + 0.08f * k), u * 0.8f, f); c.restore(); l.color = INK; l.strokeWidth = w; c.drawPath(p, l); c.restore()
    }

    fun nestBack(c: Canvas) { p.reset(); p.moveTo(-54f, -24f); p.quadTo(0f, -40f, 54f, -24f); p.quadTo(0f, -10f, -54f, -24f); p.close(); f.shader = null; f.alpha = 255; f.color = Color.rgb(0x9A, 0x6A, 0x34); c.drawPath(p, f); l.color = INK; l.strokeWidth = 3f; c.drawPath(p, l); for (x in floatArrayOf(-33f, 33f, 0f)) egg(c, x, -27f + (if (x == 0f) 2f else 0f), 15f, x * 0.35f) }
    fun nestFront(c: Canvas) {
        val straw = Color.rgb(0xD2, 0x9A, 0x58); p.reset(); p.moveTo(-57f, -24f); p.quadTo(0f, -7f, 57f, -24f); p.cubicTo(54f, 0f, 34f, 5f, 0f, 5f); p.cubicTo(-34f, 5f, -54f, 0f, -57f, -24f); p.close(); f.shader = null; f.alpha = 255; f.color = straw; c.drawPath(p, f); l.color = INK; l.strokeWidth = 3f; c.drawPath(p, l)
        l.strokeWidth = 2.6f; l.color = Color.rgb(0x94, 0x62, 0x2C); for (i in 0..7) { val x = -46f + i * 12f; val y = -12f + (4f - abs(i - 3.5f)) * 1.3f; c.drawLine(x, y - 3f, x + 13f, y + 3f + (i % 2) * 3f, l) }
        l.color = Color.rgb(0xF2, 0xCB, 0x88); for (i in 0..6) { val x = -42f + i * 13f; c.drawLine(x, -5f + (i % 3) * 2f, x + 11f, -9f + (i % 2) * 4f, l) }
        l.color = straw; l.strokeWidth = 3f; c.drawLine(-56f, -22f, -65f, -28f, l); c.drawLine(56f, -22f, 64f, -29f, l); c.drawLine(50f, -20f, 60f, -17f, l)
    }

    private fun eye(c: Canvas, x: Float, y: Float, q: Float, open: Float, happy: Boolean, lx: Float, ly: Float, shut: Int) {
        l.color = shut; l.strokeWidth = q * 0.42f
        if (happy) { p.reset(); p.moveTo(x - q, y + 3f); p.quadTo(x, y - q * 1.1f, x + q, y + 3f); c.drawPath(p, l); return }
        if (open < 0.22f) { p.reset(); p.moveTo(x - q, y - 1f); p.quadTo(x, y + q, x + q, y - 1f); c.drawPath(p, l); return }
        val h = open.coerceIn(0.3f, 1.15f); val px = x + lx.coerceIn(-4f, 4f) * q * 0.07f; val py = y + ly.coerceIn(-4f, 4f) * q * 0.06f
        ov(c, px, py, q, q * 1.08f * h, Color.rgb(0x1A, 0x12, 0x16), 0f); ov(c, px + q * 0.34f, py - q * 0.38f, q * 0.4f, q * 0.4f, Color.WHITE, 0f); ov(c, px - q * 0.36f, py + q * 0.38f, q * 0.19f, q * 0.19f, Color.WHITE, 0f)
    }
    private fun blush(c: Canvas, x: Float, y: Float) { for (s in intArrayOf(-1, 1)) { ov(c, s * x, y, 11f, 6.5f, Color.rgb(0xFF, 0x9C, 0xB4), 0f, 165); l.color = Color.rgb(0xF0, 0x7C, 0x98); l.strokeWidth = 2f; for (i in 0..1) c.drawLine(s * x - 4f + i * 7f, y + 2.5f, s * x - 1f + i * 7f, y - 2.5f, l) } }
    private fun beak(c: Canvas, y: Float, u: Float, open: Float) {
        if (open > 0.1f) { p.reset(); p.moveTo(-5.5f * u, y + 1f); p.quadTo(0f, y + (6f + 12f * open) * u, 5.5f * u, y + 1f); p.close(); f.color = Color.rgb(0xD0, 0x50, 0x6A); c.drawPath(p, f); l.color = INK; l.strokeWidth = 2.2f; c.drawPath(p, l) }
        p.reset(); p.moveTo(-7.5f * u, y); p.quadTo(0f, y - 9f * u, 7.5f * u, y); p.quadTo(0f, y + 6.5f * u, -7.5f * u, y); p.close(); f.color = BEAK; f.alpha = 255; c.drawPath(p, f); l.color = INK; l.strokeWidth = 2.3f; c.drawPath(p, l)
    }

    /** A baby chick; [hat] = half an egg shell on the head, [wave] lifts the wings 0..1. */
    fun chick(c: Canvas, hat: Boolean, open: Float, happy: Boolean, mouth: Float, wave: Float, feet: Boolean, lx: Float = 0f) {
        if (feet) for (s in intArrayOf(-1, 1)) { for (e in intArrayOf(0, 1)) { l.color = if (e == 0) INK else BEAK; l.strokeWidth = if (e == 0) 9f else 5f; for (a in intArrayOf(-28, 0, 28)) { c.save(); c.translate(s * 17f, -10f); c.rotate(a.toFloat()); c.drawLine(0f, 0f, 0f, 9f, l); c.restore() } } }
        for (s in intArrayOf(-1, 1)) { c.save(); c.translate(s * 54f, -52f); c.rotate(-s * 62f * wave); p.reset(); p.moveTo(0f, -12f); p.cubicTo(s * 30f, -14f, s * 32f, 18f, 0f, 14f); p.close(); f.shader = null; f.alpha = 255; f.color = Color.rgb(0xFF, 0xDF, 0x5A); c.drawPath(p, f); l.color = INK; l.strokeWidth = 3f; c.drawPath(p, l); c.restore() }
        dome(60f, 66f, 56f, -62f); shaded(c, chickShade); ov(c, 0f, -28f, 30f, 17f, Color.rgb(0xFF, 0xF6, 0xC8), 0f, 200)
        for (s in intArrayOf(-1, 1)) eye(c, s * 24f, -70f, 10.5f, open, happy, lx, 0f, Color.rgb(0x4A, 0x34, 0x30)); blush(c, 40f, -52f); beak(c, -58f, 1.15f, mouth)
        if (hat) { p.reset(); p.moveTo(-48f, -98f); p.cubicTo(-42f, -148f, 42f, -148f, 48f, -98f); p.lineTo(34f, -87f); p.lineTo(22f, -100f); p.lineTo(8f, -87f); p.lineTo(-6f, -100f); p.lineTo(-20f, -87f); p.lineTo(-34f, -100f); p.close(); f.color = SHELL; f.alpha = 255; c.drawPath(p, f); l.color = INK; l.strokeWidth = 3f; c.drawPath(p, l) }
        else { l.color = INK; l.strokeWidth = 3.4f; for (a in intArrayOf(-24, 0, 24)) { c.save(); c.translate(0f, -126f); c.rotate(a.toFloat()); c.drawLine(0f, 0f, 0f, -9f, l); c.restore() } }
    }

    /**
     * Clucky on her nest. [up] = how far she lifts off the eggs (units), [wl]/[wr] wings 0..1, [peek] = the hatching chick
     * 0..1, [tilt] of the head in degrees.
     */
    fun bird(c: Canvas, up: Float, tilt: Float, wl: Float, wr: Float, open: Float, happy: Boolean, lx: Float, ly: Float, mouth: Float, brow: Float, peek: Float, bow: Boolean) {
        f.alpha = 255; f.shader = null; nestBack(c)
        c.save(); c.translate(0f, -up)
        for (k in 0..2) { c.save(); c.translate(26f, -50f); c.rotate(34f + k * 26f); ov(c, 0f, -20f, 8f, 15f, if (k == 1) MID else WING, 3f); c.restore() }
        p.reset(); p.moveTo(0f, -86f); p.cubicTo(22f, -86f, 37f, -66f, 36f, -50f); p.cubicTo(35f, -36f, 20f, -32f, 0f, -32f); p.cubicTo(-20f, -32f, -35f, -36f, -36f, -50f); p.cubicTo(-37f, -66f, -22f, -86f, 0f, -86f); p.close(); shaded(c, bodyShade)
        for (s in intArrayOf(-1, 1)) { c.save(); c.translate(s * 31f, -60f); c.rotate(-s * (10f + 62f * (if (s < 0) wl else wr))); p.reset(); p.moveTo(-s * 4f, -9f); p.cubicTo(s * 12f, -12f, s * 18f, 6f, s * 9f, 19f); p.cubicTo(s * 2f, 20f, -s * 8f, 10f, -s * 4f, -9f); p.close(); f.color = WING; c.drawPath(p, f); l.color = INK; l.strokeWidth = 2.8f; c.drawPath(p, l); c.restore() }
        c.save(); c.rotate(tilt, 0f, -80f)
        for (d in intArrayOf(-1, 1)) ov(c, d * 10f, -167f, 7.5f, 8f, RED, 3f); ov(c, 0f, -171f, 8.5f, 10f, RED, 3f)
        dome(62f, 52f, 42f, -116f); shaded(c, headShade)
        ov(c, 0f, -99f, 38f, 20f, CREAM, 0f); for (s in intArrayOf(-1, 1)) ov(c, s * 24f, -108f, 21f, 20f, CREAM, 0f)
        for (s in intArrayOf(-1, 1)) eye(c, s * 25f, -108f, 9.2f, open, happy, lx, ly, Color.rgb(0x4A, 0x34, 0x30))
        if (brow > 2f) { l.color = INK; l.strokeWidth = 3f; for (s in intArrayOf(-1, 1)) { c.save(); c.translate(s * 24f, -126f); c.rotate(s * -brow); c.drawLine(-7f, 0f, 7f, 0f, l); c.restore() } }
        blush(c, 40f, -93f); beak(c, -98f, 1f, mouth)
        if (bow) { c.save(); c.translate(36f, -152f); c.scale(0.7f, 0.7f); f.color = Color.rgb(0xFF, 0x86, 0xA4); for (d in intArrayOf(-1, 1)) { p.reset(); p.moveTo(0f, 0f); p.cubicTo(d * 9f, -13f, d * 23f, -12f, d * 21f, 0f); p.cubicTo(d * 23f, 12f, d * 9f, 12f, 0f, 0f); p.close(); c.drawPath(p, f); l.color = INK; l.strokeWidth = 3f; c.drawPath(p, l) }; ov(c, 0f, 0f, 5.5f, 5.5f, Color.rgb(0xFF, 0x86, 0xA4), 3f); c.restore() }
        c.restore(); c.restore()
        if (peek > 0.02f) { c.save(); c.translate(-37f, -8f + 24f * (1f - peek)); c.scale(0.3f, 0.3f); c.rotate(-6f); chick(c, true, 1f, false, 0.2f, 0f, false); c.restore() }
        nestFront(c)
    }

    /** An egg that hit the glass: white splash, and a yolk with a small smile that slides down by [slide]; [u] = size. */
    fun splat(c: Canvas, u: Float, slide: Float, seed: Int, a: Float) {
        f.shader = null; f.color = Color.argb((240 * a).toInt(), 255, 255, 255); p.reset()
        val n = 9; for (i in 0..n) { val g = i * 6.2832f / n + seed; val m = g - 3.1416f / n; val q = u * (1f + 0.28f * sin(i % n * 2.4f + seed)); val x = cos(g) * u * 0.8f; val y = sin(g) * u * 0.74f; if (i == 0) p.moveTo(x, y) else p.quadTo(cos(m) * q * 1.55f, sin(m) * q * 1.42f, x, y) }; p.close()
        c.drawPath(p, f); r.set(-u * 0.72f, -u * 0.66f, u * 0.72f, u * 0.66f); c.drawOval(r, f)
        r.set(-u * 0.22f, 0f, u * 0.22f, u * 0.5f + slide); c.drawRoundRect(r, u * 0.22f, u * 0.22f, f)
        for (i in 0..4) { val g = i * 1.3f + seed * 2f; c.drawCircle(cos(g) * u * 1.45f, sin(g) * u * 1.3f, u * (0.09f + 0.05f * (i % 3)), f) }
        l.color = Color.argb((90 * a).toInt(), 0xB0, 0xA0, 0xB8); l.strokeWidth = u * 0.04f; c.drawPath(p, l)
        val y = slide * 0.9f; f.color = Color.argb((255 * a).toInt(), 0xFF, 0xB4, 0x2A); c.drawCircle(0f, y, u * 0.44f, f); f.color = Color.argb((200 * a).toInt(), 0xFF, 0xE0, 0x82); c.drawCircle(-u * 0.14f, y - u * 0.16f, u * 0.12f, f)
        f.color = Color.argb((255 * a).toInt(), 0x6A, 0x3A, 0x10); for (s in intArrayOf(-1, 1)) c.drawCircle(s * u * 0.14f, y, u * 0.045f, f); l.color = f.color; l.strokeWidth = u * 0.045f; p.reset(); p.moveTo(-u * 0.09f, y + u * 0.1f); p.quadTo(0f, y + u * 0.2f, u * 0.09f, y + u * 0.1f); c.drawPath(p, l)
    }

    /** A small round car seen from the side, nose to +x, [u] = half its length, standing on 0,0. */
    fun car(c: Canvas, u: Float, col: Int, roll: Float, scared: Boolean) {
        c.save(); c.scale(u / 50f, u / 50f); f.shader = null; f.alpha = 255; l.color = INK; l.strokeWidth = 3f
        p.reset(); p.moveTo(-48f, -14f); p.cubicTo(-50f, -36f, -36f, -36f, -30f, -38f); p.cubicTo(-22f, -66f, 18f, -66f, 26f, -38f); p.cubicTo(46f, -36f, 50f, -28f, 49f, -14f); p.close(); f.color = col; c.drawPath(p, f); c.drawPath(p, l)
        f.color = Color.rgb(0xD2, 0xF0, 0xFF); p.reset(); p.moveTo(-22f, -38f); p.cubicTo(-16f, -57f, -6f, -58f, -2f, -58f); p.lineTo(-2f, -38f); p.close(); c.drawPath(p, f); c.drawPath(p, l); p.reset(); p.moveTo(4f, -38f); p.lineTo(4f, -58f); p.cubicTo(12f, -57f, 17f, -50f, 20f, -38f); p.close(); c.drawPath(p, f); c.drawPath(p, l)
        ov(c, 46f, -25f, 4.5f, 5.5f, Color.rgb(0xFF, 0xF0, 0xA8), 2.4f); ov(c, -47f, -25f, 3f, 4f, Color.rgb(0xF0, 0x40, 0x48), 2f)
        if (scared) { ov(c, 34f, -29f, 2.4f, 2.4f, INK, 0f); ov(c, 24f, -29f, 2.4f, 2.4f, INK, 0f); ov(c, 29f, -21f, 3f, 3.6f, Color.rgb(0x8A, 0x2A, 0x3A), 0f) } else { ov(c, 34f, -28f, 2.4f, 2.4f, INK, 0f); ov(c, 24f, -28f, 2.4f, 2.4f, INK, 0f); l.strokeWidth = 2f; p.reset(); p.moveTo(26f, -23f); p.quadTo(29f, -20f, 32f, -23f); c.drawPath(p, l) }
        for (x in floatArrayOf(-27f, 27f)) { ov(c, x, -10f, 11f, 11f, Color.rgb(0x3A, 0x36, 0x42), 3f); ov(c, x, -10f, 5.5f, 5.5f, Color.rgb(0xE6, 0xEA, 0xF2), 0f); l.color = Color.rgb(0x8A, 0x90, 0xA0); l.strokeWidth = 2f; c.drawLine(x - 5f * cos(roll), -10f - 5f * sin(roll), x + 5f * cos(roll), -10f + 5f * sin(roll), l); l.color = INK }
        c.restore()
    }
}

/**
 * v10.127 Clucky (id "hen"): an ORIGINAL small golden-brown hen with a soft cream face who never leaves her eggs: nest and
 * all, she hops everywhere. The owner picked this look (P3, and P4 when a chick hatches).
 * Pose slots: dvAura = lifted off the eggs 0..1, dvPortal = the hatching chick peeks out 0..1. No RNG.
 */
class HenRenderer : V1014BodyRenderer() {
    companion object { const val S = 0.95f }
    override val skin = HenArt.MID
    override val skinShade = HenArt.LO
    override val hair = HenArt.RED
    override val headScale = 1.3f
    override val headDrop = 24f
    private val BOX = floatArrayOf(-46f, -74f, 46f, 2f)
    override val faceBox: FloatArray get() = BOX

    override fun drawJets(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit
    override fun drawTorsoExtras(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit
    override fun drawShadow(c: Canvas, rig: MonkeyRig, p: Pose) {
        val lift = (-p.bodyY / 60f).coerceIn(0f, 1f); val w = 54f * (1f - 0.4f * lift) * rig.scale
        fill.shader = null; fill.color = Color.argb((60 * (1f - 0.5f * lift)).toInt(), 40, 20, 0); oval.set(rig.anchorX - w, rig.anchorY - 4f * rig.scale, rig.anchorX + w, rig.anchorY + 4.5f * rig.scale); c.drawOval(oval, fill)
    }
    override fun drawBehind(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) { pushBody(c, rig, p) }
    override fun drawLegs(c: Canvas, rig: MonkeyRig) = Unit   // tucked under her, on the eggs
    override fun drawArms(c: Canvas, rig: MonkeyRig) = Unit
    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        val p = pose; c.save(); c.concat(rig.hips); c.translate(0f, 32f); c.scale(S, S)
        fun wing(a: Float) = ((a - 22f) / 110f).coerceIn(0f, 1.15f)
        HenArt.bird(c, 10f * p.dvAura, p.headRot, wing(p.armLRaise), wing(p.armRRaise), p.eyeOpen, p.eyesHappy > 0.5f || p.wink > 0.5f, p.lookX, p.lookY, p.mouthOpen, p.browAngle, p.dvPortal, on("bow"))
        c.restore()
    }
    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) = Unit
    override fun drawCheeks(c: Canvas, p: Pose) = Unit
    override fun drawEyes(c: Canvas, p: Pose) = Unit
    override fun drawBrows(c: Canvas, p: Pose) = Unit
    override fun drawNose(c: Canvas, p: Pose) = Unit
    override fun drawMouth(c: Canvas, p: Pose) = Unit
    override fun drawHeadExtras(c: Canvas, p: Pose, t: Float) = Unit
    override fun drawFront(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) { popBody(c) }
}

object HenPeek : PeekFace("hen") {
    override val wardrobeShown = emptySet<String>()
    override fun drawFace(c: Canvas, wear: Wear?, s: State) {
        val tw = s.tw; val cy = s.cy; val bob = if (s.peeking) sin(s.t * 6f) * 0.06f * tw else 0f
        fill(HenArt.RED); for (d in -1..1) c.drawCircle(d * 0.13f * tw, cy - 0.52f * tw + bob - (if (d == 0) 0.04f * tw else 0f), 0.1f * tw, paint)
        fill(HenArt.MID); r.set(-0.5f * tw, cy - 0.5f * tw + bob, 0.5f * tw, cy + 0.46f * tw + bob); c.drawOval(r, paint); stroke(HenArt.INK, 0.03f * tw); c.drawOval(r, paint)
        fill(HenArt.CREAM); r.set(-0.1f * tw, cy - 0.2f * tw + bob, 0.44f * tw, cy + 0.34f * tw + bob); c.drawOval(r, paint)
        for (i in 0..1) { val y = eyeY(s, i) + bob; fill(HenArt.INK); c.drawCircle(0.25f * tw + s.look * 0.5f, y, if (s.blink) 0.02f * tw else 0.09f * tw, paint); if (!s.blink) { fill(Color.WHITE); c.drawCircle(0.28f * tw + s.look * 0.5f, y - 0.03f * tw, 0.032f * tw, paint) } }
    }
}
