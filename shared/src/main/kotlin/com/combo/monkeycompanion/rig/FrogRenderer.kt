package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.combo.monkeycompanion.character.Wear
import com.combo.monkeycompanion.rig.MonkeyRig.Companion.LEG
import kotlin.math.cos
import kotlin.math.sin

/** v10.127 Tavvu's face and his "stuck on the glass" shape, shared by the body and the full-screen effects. */
internal object FrogArt {
    val GREEN = Color.rgb(0x8C, 0xD0, 0x60)
    val LIGHT = Color.rgb(0xC8, 0xF0, 0xA0)
    val DARK = Color.rgb(0x5E, 0xA8, 0x3C)
    val BELLY = Color.rgb(0xF4, 0xFC, 0xE0)
    val LINE = Color.rgb(0x4C, 0x58, 0x42)
    val LEAF = Color.rgb(0x58, 0xB0, 0x4A)
    private val f = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val l = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val p = Path()
    private val r = RectF()
    private val shade = RadialGradient(-12f, -40f, 66f, intArrayOf(LIGHT, GREEN, DARK), floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP)

    /** The head in head space (neck at 0,0, 92 wide). [open] eyes 0..1, [mouth] 0..1, [puff] the singing throat. */
    fun head(c: Canvas, open: Float, happy: Boolean, lx: Float, ly: Float, mouth: Float, puff: Float, blush: Boolean, cross: Boolean = false, tint: Int = 0, brow: Float = 0f) {
        f.alpha = 255; f.shader = null; l.color = LINE; l.strokeWidth = 2.1f
        if (puff > 0.04f) { f.color = BELLY; r.set(-22f * (0.6f + 0.5f * puff), -10f, 22f * (0.6f + 0.5f * puff), -4f + 24f * puff); c.drawOval(r, f); c.drawOval(r, l); f.color = Color.argb(150, 255, 255, 255); c.drawCircle(-8f * puff, 3f * puff, 3.4f * puff, f) }
        val base = if (tint == 0) GREEN else tint
        for (s in intArrayOf(-1, 1)) { f.color = base; c.drawCircle(s * 21f, -50f, 15f, f); c.drawCircle(s * 21f, -50f, 15f, l) }
        p.reset(); p.moveTo(0f, -56f); p.cubicTo(28f, -57f, 46f, -46f, 47f, -26f); p.cubicTo(48f, -8f, 28f, 0f, 0f, 0f); p.cubicTo(-28f, 0f, -48f, -8f, -47f, -26f); p.cubicTo(-46f, -46f, -28f, -57f, 0f, -56f); p.close()
        f.color = Color.BLACK; f.alpha = 255; if (tint == 0) f.shader = shade else f.color = tint; c.drawPath(p, f); f.shader = null; c.drawPath(p, l)
        // the eye bumps melt into the head
        for (s in intArrayOf(-1, 1)) { f.color = if (tint == 0) Color.rgb(0xB0, 0xE4, 0x86) else tint; c.drawCircle(s * 21f, -49f, 13.6f, f) }
        for (s in intArrayOf(-1, 1)) {
            val ex = s * 21f; val ey = -50f; l.color = LINE; l.strokeWidth = 2.6f
            if (happy) { p.reset(); p.moveTo(ex - 7f, ey + 3f); p.quadTo(ex, ey - 7f, ex + 7f, ey + 3f); c.drawPath(p, l); continue }
            if (open < 0.22f) { p.reset(); p.moveTo(ex - 7f, ey); p.quadTo(ex, ey + 6f, ex + 7f, ey); c.drawPath(p, l); continue }
            val h = open.coerceIn(0.3f, 1.1f); f.color = Color.WHITE; r.set(ex - 10f, ey - 10.4f * h, ex + 10f, ey + 10.4f * h); c.drawOval(r, f)
            val px = ex + (if (cross) -s * 3.6f else lx.coerceIn(-4f, 4f) * 0.8f); val py = ey + ly.coerceIn(-4f, 4f) * 0.7f
            f.color = Color.rgb(0x1A, 0x14, 0x12); r.set(px - 6.9f, py - 7.2f * h, px + 6.9f, py + 7.2f * h); c.drawOval(r, f); f.color = Color.WHITE; c.drawCircle(px + 2.3f, py - 2.6f, 2.8f, f); c.drawCircle(px - 2.5f, py + 2.7f, 1.3f, f)
        }
        if (brow > 2f) { l.strokeWidth = 2.6f; for (s in intArrayOf(-1, 1)) { c.save(); c.translate(s * 20f, -63f); c.rotate(s * -brow); c.drawLine(-6f, 0f, 6f, 0f, l); c.restore() } }
        if (blush) { f.color = Color.rgb(0xFF, 0x96, 0xA8); f.alpha = 160; for (s in intArrayOf(-1, 1)) { r.set(s * 33f - 6.8f, -21f, s * 33f + 6.8f, -13f); c.drawOval(r, f) }; f.alpha = 255; l.color = Color.rgb(0xE8, 0x70, 0x86); l.strokeWidth = 1.4f; for (s in intArrayOf(-1, 1)) for (i in 0..1) c.drawLine(s * 33f - 3f + i * 4.4f, -15.2f, s * 33f - 1.2f + i * 4.4f, -18.8f, l) }
        f.color = DARK; for (s in intArrayOf(-1, 1)) c.drawCircle(s * 3.2f, -28f, 1.2f, f)
        l.color = LINE; l.strokeWidth = 2.2f
        if (mouth > 0.15f) { p.reset(); p.moveTo(-17f, -20f); p.quadTo(0f, -14f, 17f, -20f); val mo = mouth.coerceIn(0.5f, 1f); p.cubicTo(15f, -20f + 22f * mo, -15f, -20f + 22f * mo, -17f, -20f); p.close(); f.color = Color.rgb(0xB8, 0x3C, 0x56); c.drawPath(p, f); c.save(); c.clipPath(p); f.color = Color.rgb(0xFF, 0x92, 0xA4); c.drawCircle(0f, -7f + 5f * mo, 9f, f); c.restore(); c.drawPath(p, l) }
        else { p.reset(); p.moveTo(-17f, -20f); p.quadTo(0f, -10f, 17f, -20f); c.drawPath(p, l); c.drawLine(-18.5f, -21.6f, -16f, -19.4f, l); c.drawLine(18.5f, -21.6f, 16f, -19.4f, l) }
    }

    /** Seen through the glass: belly and sticky toes flat on the screen, about 150 wide. [down] = sliding, [limp] = letting go. */
    fun splat(c: Canvas, down: Float, open: Float, limp: Float, squashed: Boolean) {
        f.shader = null; f.alpha = 255; l.color = LINE
        for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) {
            val ax = sx * 24f; val ay = if (sy < 0) -6f else 34f; val hx = sx * (if (sy < 0) 62f else 52f); val hy = (if (sy < 0) -44f - 16f * down + 40f * limp else 66f - 14f * down + 20f * limp)
            p.reset(); p.moveTo(ax, ay); p.quadTo(sx * (if (sy < 0) 46f else 62f), if (sy < 0) 8f else 34f, hx, hy)
            l.strokeWidth = 19f; c.drawPath(p, l); l.color = GREEN; l.strokeWidth = 14.5f; c.drawPath(p, l); l.color = LINE
            for (i in -1..1) { val a = Math.toRadians((if (sy < 0) -90.0 else 90.0) + i * 46.0 + sx * (if (sy < 0) 16.0 else -16.0)).toFloat(); val tx = hx + cos(a) * 15f; val ty = hy + sin(a) * 15f
                l.strokeWidth = 11f; c.drawLine(hx, hy, tx, ty, l); l.color = GREEN; l.strokeWidth = 7f; c.drawLine(hx, hy, tx, ty, l); l.color = LINE; f.color = LIGHT; c.drawCircle(tx, ty, 6.8f, f); l.strokeWidth = 2f; c.drawCircle(tx, ty, 6.8f, l); f.color = Color.argb(150, 255, 255, 255); c.drawCircle(tx - 1.8f, ty - 1.8f, 2f, f) }
            f.color = GREEN; c.drawCircle(hx, hy, 7f, f)
        }
        f.color = GREEN; r.set(-36f, -22f, 36f, 52f); c.drawOval(r, f); l.strokeWidth = 2.4f; c.drawOval(r, l); f.color = BELLY; r.set(-28f, -12f, 28f, 47f); c.drawOval(r, f)
        f.color = Color.argb(110, 255, 255, 255); r.set(-17f, -2f, -5f, 20f); c.drawOval(r, f); l.color = Color.rgb(0xD6, 0xE4, 0xB8); l.strokeWidth = 1.8f; c.drawLine(-2f, 30f, 2f, 30f, l)
        c.save(); c.translate(0f, -6f); if (squashed) c.scale(1.06f, 0.94f); head(c, open, false, 0f, if (down > 0.05f) 3.6f else 0f, if (squashed) 0.2f else 0.8f, 0f, true); c.restore()
        if (squashed) { f.color = Color.argb(90, 255, 255, 255); for (s in intArrayOf(-1, 1)) { r.set(s * 33f - 9f, -28f, s * 33f + 9f, -16f); c.drawOval(r, f) } }   // cheeks pressed flat
    }

    /** A choir frog sitting on 0,0. */
    fun chorus(c: Canvas, tint: Int, sing: Float, cheer: Boolean) {
        f.shader = null; f.alpha = 255; l.color = LINE; l.strokeWidth = 2.4f
        for (s in intArrayOf(-1, 1)) { f.color = tint; r.set(s * 24f - 14f, -14f, s * 24f + 14f, 2f); c.drawOval(r, f); c.drawOval(r, l) }
        f.color = tint; r.set(-25f, -36f, 25f, 2f); c.drawOval(r, f); c.drawOval(r, l); f.color = BELLY; r.set(-16f, -28f, 16f, 0f); c.drawOval(r, f)
        if (cheer) for (s in intArrayOf(-1, 1)) { l.strokeWidth = 12f; c.drawLine(s * 20f, -26f, s * 46f, -56f, l); l.color = tint; l.strokeWidth = 7.6f; c.drawLine(s * 20f, -26f, s * 46f, -56f, l); l.color = LINE }
        c.save(); c.translate(0f, -24f); head(c, 1f, cheer || sing > 0.3f, 0f, 0f, if (cheer) 0.9f else 0f, sing, true, tint = tint); c.restore()
    }

    /** The leaf umbrella: handle bottom at 0,0, [h] tall. */
    fun umbrella(c: Canvas, h: Float, sway: Float) {
        c.save(); c.rotate(sway); l.color = Color.rgb(0x3E, 0x7E, 0x2A); l.strokeWidth = 4.6f; c.drawLine(0f, 0f, 0f, -h + 8f, l); l.color = Color.rgb(0x7C, 0xC0, 0x54); l.strokeWidth = 2f; c.drawLine(0f, 0f, 0f, -h + 8f, l)
        p.reset(); p.moveTo(-46f, -h + 14f); p.cubicTo(-40f, -h - 14f, 40f, -h - 14f, 46f, -h + 14f); p.quadTo(38f, -h + 6f, 30f, -h + 13f); p.quadTo(22f, -h + 4f, 11f, -h + 12f); p.quadTo(0f, -h + 4f, -11f, -h + 12f); p.quadTo(-22f, -h + 4f, -30f, -h + 13f); p.quadTo(-38f, -h + 6f, -46f, -h + 14f); p.close()
        f.shader = null; f.alpha = 255; f.color = LEAF; c.drawPath(p, f); l.color = Color.rgb(0x2E, 0x6E, 0x2A); l.strokeWidth = 2.2f; c.drawPath(p, l); l.color = Color.rgb(0x86, 0xD0, 0x70); l.strokeWidth = 1.6f
        for (x in floatArrayOf(-24f, 0f, 24f)) c.drawLine(x * 0.2f, -h - 4f, x, -h + 8f, l); c.restore()
    }
}

/**
 * v10.127 Tavvu (id "frog", from "thavalai"): an ORIGINAL little rain frog with big eyes on top of his head and a leaf
 * umbrella. Baby proportions like Bubbu: a big head on a tiny body.
 * Pose: dvSpell = the umbrella is up, dvPortal = his singing throat 0..1. code [TONGUE] = his tongue is out ([Pose.aim] degrees from
 * straight up, [Pose.phase] 0..1 how far); code [STUCK] = flat on the glass ([Pose.phase] sliding, [Pose.aim] letting go). No RNG.
 */
class FrogRenderer : V1014BodyRenderer() {
    override val skin = FrogArt.GREEN
    override val skinShade = FrogArt.DARK
    override val hair = FrogArt.DARK
    override val headScale = 1.3f
    override val headDrop = 30f
    private val BOX = floatArrayOf(-47f, -68f, 47f, 4f)
    override val faceBox: FloatArray get() = BOX
    private val path = Path()
    private val inv = Matrix()
    private val mv = FloatArray(9)
    private val body = RadialGradient(-8f, -24f, 52f, intArrayOf(FrogArt.LIGHT, FrogArt.GREEN, FrogArt.DARK), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
    private val UP = 72f
    companion object { const val TONGUE = 1; const val STUCK = 2 }
    private val stuck get() = pose.code == STUCK
    override fun mouthPoint(rig: MonkeyRig, p: Pose, out: FloatArray): Boolean { out[0] = 0f; out[1] = headDrop - 15f * headScale; rig.head.mapPoints(out); return true }

    private inline fun small(c: Canvas, rig: MonkeyRig, b: () -> Unit) { c.save(); c.concat(rig.hips); c.translate(0f, 34f); c.scale(0.74f, 0.74f); c.translate(0f, -34f); if (rig.hips.invert(inv)) c.concat(inv); b(); c.restore() }
    private fun stub(c: Canvas, m: Matrix, len: Float, w: Float, edge: Boolean) { c.save(); c.concat(m); stroke.shader = null; stroke.strokeCap = Paint.Cap.ROUND; stroke.color = if (edge) FrogArt.LINE else FrogArt.GREEN; stroke.strokeWidth = if (edge) w + 5f else w; c.drawLine(0f, 0f, 0f, len, stroke); c.restore() }
    private fun arm(c: Canvas, rig: MonkeyRig, u: Matrix, f: Matrix) {
        for (e in booleanArrayOf(true, false)) { stub(c, u, rig.upperLen, 14f, e); stub(c, f, rig.foreLen, 14f, e) }
        c.save(); c.concat(f); fill.shader = null; for (i in -1..1) { fill.color = FrogArt.LINE; c.drawCircle(i * 7.6f, rig.foreLen + 5f - (if (i == 0) -2f else 0f), 6.4f, fill) }; for (i in -1..1) { fill.color = FrogArt.LIGHT; c.drawCircle(i * 7.6f, rig.foreLen + 5f - (if (i == 0) -2f else 0f), 4.4f, fill) }; c.restore()
    }

    override fun drawJets(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit
    override fun drawTorsoExtras(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit
    override fun drawBehind(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) { pushBody(c, rig, p) }

    override fun drawLegs(c: Canvas, rig: MonkeyRig) { if (!stuck) legs(c, rig) }
    private fun legs(c: Canvas, rig: MonkeyRig) = small(c, rig) {
        for (e in booleanArrayOf(true, false)) for (m in arrayOf(rig.legL, rig.legR)) stub(c, m, LEG - 5f, 19f, e)
        for ((i, m) in arrayOf(rig.legL, rig.legR).withIndex()) {
            val s = if (i == 0) -1f else 1f; c.save(); c.concat(m); fill.shader = null; stroke.color = FrogArt.LINE; stroke.strokeWidth = 2.6f
            for (k in -1..1) { fill.color = FrogArt.LIGHT; c.drawCircle(s * 5f + k * 10f, LEG + 4f, 6.2f, fill); c.drawCircle(s * 5f + k * 10f, LEG + 4f, 6.2f, stroke) }
            fill.color = FrogArt.GREEN; oval.set(s * 4f - 15f, LEG - 11f, s * 4f + 15f, LEG + 5f); c.drawOval(oval, fill); c.restore()
        }
    }
    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        if (!stuck) { belly(c, rig); return }
        val p = pose; c.save(); c.concat(rig.hips); c.translate(0f, -46f); c.scale(1.04f, 1.04f); FrogArt.splat(c, p.phase, p.eyeOpen, p.aim, p.mouthOpen < 0.5f); c.restore()
    }
    private fun belly(c: Canvas, rig: MonkeyRig) = small(c, rig) {
        c.save(); c.concat(rig.hips)
        path.reset(); path.moveTo(0f, -62f); path.cubicTo(24f, -62f, 34f, -44f, 39f, -22f); path.cubicTo(45f, 8f, 27f, 23f, 0f, 23f); path.cubicTo(-27f, 23f, -45f, 8f, -39f, -22f); path.cubicTo(-34f, -44f, -24f, -62f, 0f, -62f); path.close()
        fill.color = Color.BLACK; fill.alpha = 255; fill.shader = body; c.drawPath(path, fill); fill.shader = null; fill.color = FrogArt.BELLY; oval.set(-26f, -40f, 26f, 19f); c.drawOval(oval, fill)
        stroke.shader = null; stroke.color = FrogArt.LINE; stroke.strokeWidth = 2.8f; c.drawPath(path, stroke); c.restore()
    }
    override fun drawArms(c: Canvas, rig: MonkeyRig) {
        val p = pose; if (stuck) return
        if (p.armLRaise <= UP) small(c, rig) { arm(c, rig, rig.armLUpper, rig.armLFore) }
        if (p.armRRaise <= UP) right(c, rig)
        if (on("bow")) {   // a little yellow raincoat collar with a button
            c.save(); c.concat(rig.hips); c.translate(0f, -25f); fill.shader = null; fill.color = Color.rgb(0xFF, 0xD0, 0x3C); stroke.color = Color.rgb(0xB0, 0x80, 0x10); stroke.strokeWidth = 1.8f
            for (s in intArrayOf(-1, 1)) { path.reset(); path.moveTo(0f, -4f); path.lineTo(s * 22f, -7f); path.quadTo(s * 23f, 7f, s * 9f, 9f); path.close(); c.drawPath(path, fill); c.drawPath(path, stroke) }
            c.restore()
        }
    }
    private fun right(c: Canvas, rig: MonkeyRig) = small(c, rig) {
        if (pose.dvSpell > 0.5f) { c.save(); c.concat(rig.armRFore); c.translate(0f, rig.foreLen + 3f); rig.armRFore.getValues(mv); c.rotate(-Math.toDegrees(kotlin.math.atan2(mv[3].toDouble(), mv[0].toDouble())).toFloat()); c.translate(0f, 10f); c.scale(1.2f, 1.2f); FrogArt.umbrella(c, 142f, -15f + 2f * sin(now * 2f)); c.restore() }
        arm(c, rig, rig.armRUpper, rig.armRFore)
    }

    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) { if (p.code != STUCK) FrogArt.head(c, p.eyeOpen, p.eyesHappy > 0.5f || p.wink > 0.5f, p.lookX, p.lookY, p.mouthOpen, p.dvPortal, true, brow = p.browAngle) }
    override fun drawCheeks(c: Canvas, p: Pose) = Unit
    override fun drawEyes(c: Canvas, p: Pose) = Unit
    override fun drawBrows(c: Canvas, p: Pose) = Unit
    override fun drawNose(c: Canvas, p: Pose) = Unit
    override fun drawMouth(c: Canvas, p: Pose) = Unit
    /** The first bit of his tongue, over his own face; the rest of it is drawn across the screen (FunFx.lick), same width. */
    override fun drawHeadExtras(c: Canvas, p: Pose, t: Float) {
        if (p.code != TONGUE || p.phase < 0.01f) return
        val a = Math.toRadians((p.aim - p.headRot - p.bodyRot).toDouble()).toFloat(); val d = 74f * (p.phase * 5f).coerceAtMost(1f); val x = sin(a) * d; val y = -15f - cos(a) * d; val wd = FlyHunt.WIDE / headScale
        stroke.shader = null; stroke.strokeCap = Paint.Cap.ROUND; stroke.color = Color.rgb(0xB0, 0x36, 0x54); stroke.strokeWidth = wd * 1.36f; c.drawLine(0f, -15f, x, y, stroke); stroke.color = Color.rgb(0xFF, 0x86, 0x9C); stroke.strokeWidth = wd; c.drawLine(0f, -15f, x, y, stroke); stroke.color = Color.argb(140, 255, 255, 255); stroke.strokeWidth = wd * 0.22f; c.drawLine(0f, -15f, x, y, stroke)
    }
    override fun drawFront(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        if (stuck) { popBody(c); return }
        if (p.armLRaise > UP) small(c, rig) { arm(c, rig, rig.armLUpper, rig.armLFore) }
        if (p.armRRaise > UP) right(c, rig)
        popBody(c)
    }
}

/** v10.130 his fly hunt, shared by his body (Tavvu) and the screen (FunFx), so tongue and flies always agree. */
internal object FlyHunt {
    const val N = 5
    const val START = 0.08f
    const val EACH = 0.14f
    const val BURP = 0.84f
    /** Tongue width and the height of his mouth above his feet, in rig units. */
    const val WIDE = 12f
    const val MOUTH = 62f
    /** Where each fly is, in degrees from straight up (+ = the side he looks to), and how far out on that line. */
    val ANG = floatArrayOf(-30f, 24f, -11f, 60f, 8f)
    val FAR = floatArrayOf(0.88f, 0.94f, 0.6f, 0.88f, 0.9f)
    private fun ss(a: Float, b: Float, x: Float): Float { val u = ((x - a) / (b - a)).coerceIn(0f, 1f); return u * u * (3f - 2f * u) }
    fun cur(k: Float): Int { val q = (k - START) / EACH; return if (q >= 0f && q < N) q.toInt() else -1 }
    fun part(k: Float): Float { val q = (k - START) / EACH; return q - kotlin.math.floor(q) }
    fun reach(k: Float): Float { if (cur(k) < 0) return 0f; val u = part(k); return ss(0.24f, 0.36f, u) * (1f - ss(0.46f, 0.68f, u)) }
}

object FrogPeek : PeekFace("frog") {
    override val wardrobeShown = emptySet<String>()
    override fun drawFace(c: Canvas, wear: Wear?, s: State) {
        val tw = s.tw; val cy = s.cy; val bob = if (s.peeking) sin(s.t * 7f) * 0.06f * tw else 0f
        fill(FrogArt.GREEN); r.set(-0.52f * tw, cy - 0.34f * tw + bob, 0.52f * tw, cy + 0.46f * tw + bob); c.drawOval(r, paint)
        for (i in 0..1) {
            val y = eyeY(s, i) - 0.1f * tw + bob
            fill(FrogArt.GREEN); c.drawCircle(0.24f * tw, y, 0.19f * tw, paint); fill(Color.WHITE); c.drawCircle(0.25f * tw, y, if (s.blink) 0.03f * tw else 0.13f * tw, paint)
            if (!s.blink) { fill(Color.rgb(0x1A, 0x14, 0x12)); c.drawCircle(0.25f * tw + s.look * 0.5f, y, 0.085f * tw, paint) }
        }
        stroke(FrogArt.LINE, 0.04f * tw); c.drawLine(0.05f * tw, cy + 0.24f * tw + bob, 0.3f * tw, cy + 0.2f * tw + bob, paint)
    }
}
