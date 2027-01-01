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
import com.combo.monkeycompanion.rig.MonkeyRig.Companion.LEG
import kotlin.math.cos
import kotlin.math.sin

/** v10.127 Bubbu's head, ball shape and bamboo, shared by the body and the full-screen effects. No state, no RNG. */
internal object PandaArt {
    val WHITE = Color.rgb(0xFF, 0xFD, 0xF8)
    val SHADE = Color.rgb(0xDE, 0xDC, 0xE6)
    val BLACK = Color.rgb(0x3B, 0x36, 0x44)
    val BLACK_LIGHT = Color.rgb(0x5C, 0x55, 0x68)
    val INK = Color.rgb(0x2C, 0x22, 0x2A)
    val PINK = Color.rgb(0xFF, 0x9F, 0xB4)
    val BAMBOO = Color.rgb(0x7C, 0xC2, 0x4A)
    val BAMBOO_DARK = Color.rgb(0x4C, 0x8E, 0x2C)
    val BAMBOO_LIGHT = Color.rgb(0xB4, 0xE2, 0x7C)
    private val f = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val l = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val p = Path()
    private val r = RectF()
    private val headShader = RadialGradient(-10f, -48f, 62f, intArrayOf(Color.WHITE, WHITE, SHADE), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
    private val ballShader = RadialGradient(-10f, -12f, 48f, intArrayOf(Color.WHITE, WHITE, SHADE), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)

    /** Manikandan picked look B (button eyes, rosy cheeks). */
    private const val look = 1
    val SOFT = Color.rgb(0x54, 0x4A, 0x58)
    private val LINE = Color.rgb(0x5A, 0x48, 0x50)
    private val eyeShade = LinearGradient(0f, -11f, 0f, 11f, intArrayOf(Color.rgb(0x1E, 0x12, 0x18), Color.rgb(0x3A, 0x22, 0x24), Color.rgb(0x9A, 0x5E, 0x3E)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
    private val honey = LinearGradient(0f, -11f, 0f, 11f, intArrayOf(Color.rgb(0x5A, 0x2E, 0x14), Color.rgb(0xB8, 0x6A, 0x22), Color.rgb(0xFF, 0xC8, 0x5A)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)

    private fun face(q: Path, fluffy: Boolean) {
        q.reset()
        if (!fluffy) { q.moveTo(0f, -69f); q.cubicTo(25f, -69f, 42f, -54f, 45f, -31f); q.cubicTo(47.5f, -11f, 28f, 0f, 0f, 0f); q.cubicTo(-28f, 0f, -47.5f, -11f, -45f, -31f); q.cubicTo(-42f, -54f, -25f, -69f, 0f, -69f); q.close(); return }
        val n = 22
        for (i in 0..n) { val a = (i.toDouble() / n * 2 * Math.PI - Math.PI / 2).toFloat(); val am = ((i - 0.5) / n * 2 * Math.PI - Math.PI / 2).toFloat(); val ry = if (sin(a) > 0f) 32f else 35f; val ry2 = if (sin(am) > 0f) 35.5f else 38.5f
            val x = cos(a) * 43f; val y = -33f + sin(a) * ry; if (i == 0) q.moveTo(x, y) else q.quadTo(cos(am) * 47.5f, -33f + sin(am) * ry2, x, y) }
        q.close()
    }

    /** The head in head space (neck at 0,0). [open] 0..1+ eyes, [happy] = smiling shut eyes. */
    fun head(c: Canvas, open: Float, happy: Boolean, wink: Boolean, lx: Float, ly: Float, smile: Float, mouth: Float, brow: Float, leaf: Boolean, chew: Float = 0f, cap: Boolean = false) {
        f.alpha = 255; f.shader = null; l.color = LINE
        val es = if (look == 1) 33f else 31f
        for (s in intArrayOf(-1, 1)) {   // round ears, pink inside
            f.color = SOFT; c.drawCircle(s * es, -58f, if (look == 2) 14f else 13f, f); l.strokeWidth = 2f; c.drawCircle(s * es, -58f, if (look == 2) 14f else 13f, l)
            f.color = Color.rgb(0xF2, 0xA8, 0xB8); c.drawCircle(s * (es - 1f), -56.5f, 6.4f, f)
        }
        face(p, look == 2); f.alpha = 255; f.shader = headShader; c.drawPath(p, f); f.shader = null; l.color = LINE; l.strokeWidth = 2.1f; c.drawPath(p, l)
        if (cap) nightcap(c) else if (leaf) when (look) {
            0 -> for (a in intArrayOf(-38, 34)) { c.save(); c.translate(0f, -68f); c.rotate(a.toFloat()); leaf(c, 15f); c.restore() }   // a little sprout
            1 -> { c.save(); c.translate(0f, -69f); c.rotate(14f); leaf(c, 17f); c.restore() }
            else -> { c.save(); c.translate(25f, -62f); for (i in 0 until 5) { val a = i * 1.2566f; f.color = Color.rgb(0xFF, 0xB0, 0xC8); c.drawCircle(cos(a) * 5f, sin(a) * 5f, 4.2f, f); l.strokeWidth = 1f; c.drawCircle(cos(a) * 5f, sin(a) * 5f, 4.2f, l) }; f.color = Color.rgb(0xFF, 0xB0, 0xC8); c.drawCircle(0f, 0f, 5f, f); f.color = Color.rgb(0xFF, 0xD8, 0x4A); c.drawCircle(0f, 0f, 3.2f, f); c.restore() }
        }
        val ex0 = if (look == 1) 20f else 20.5f; val ey = if (look == 1) -25f else -27f
        for (s in intArrayOf(-1, 1)) {   // soft droopy patches
            c.save(); c.translate(s * (ex0 + 0.6f), ey + 0.6f); c.rotate(s * (if (look == 1) -28f else -20f))
            f.color = when (look) { 0 -> Color.rgb(0x8A, 0x7E, 0x90); 1 -> SOFT; else -> Color.rgb(0x6A, 0x5E, 0x6E) }
            when (look) { 0 -> r.set(-13f, -14f, 13f, 15f); 1 -> r.set(-9.5f, -11f, 9.5f, 13f); else -> r.set(-13.5f, -14f, 13.5f, 15f) }
            c.drawOval(r, f); c.restore()
        }
        for (s in intArrayOf(-1, 1)) {
            val ex = s * ex0; l.color = Color.WHITE; l.strokeWidth = 2.8f
            if (happy || (wink && s < 0)) { p.reset(); p.moveTo(ex - 6.5f, ey + 3f); p.quadTo(ex, ey - 7f, ex + 6.5f, ey + 3f); c.drawPath(p, l); continue }
            if (open < 0.22f) { p.reset(); p.moveTo(ex - 6.5f, ey); p.quadTo(ex, ey + 6f, ex + 6.5f, ey); c.drawPath(p, l); continue }
            val h = open.coerceIn(0.3f, 1.1f); val px = lx.coerceIn(-4f, 4f) * 0.45f; val py = ly.coerceIn(-4f, 4f) * 0.4f
            c.save(); c.translate(ex + px, ey + py); c.scale(1f, h); f.alpha = 255
            when (look) {
                0 -> { f.shader = eyeShade; r.set(-9.2f, -10.6f, 9.2f, 10.6f); c.drawOval(r, f); f.shader = null; f.color = Color.WHITE; r.set(-1.6f, -8.4f, 6.2f, -0.2f); c.drawOval(r, f); c.drawCircle(-4f, 4.2f, 2.3f, f); c.drawCircle(3.4f, 5.6f, 1.2f, f) }
                1 -> { f.color = Color.rgb(0x14, 0x0E, 0x14); c.drawCircle(0f, 0f, 6.6f, f); f.color = Color.WHITE; c.drawCircle(2.2f, -2.4f, 2.7f, f); c.drawCircle(-2.4f, 2.4f, 1.2f, f) }
                else -> { f.color = Color.WHITE; r.set(-10.4f, -11.2f, 10.4f, 11.2f); c.drawOval(r, f); f.shader = honey; r.set(-9f, -10f, 9f, 10f); c.drawOval(r, f); f.shader = null; f.color = Color.rgb(0x22, 0x10, 0x0E); r.set(-5.4f, -6.4f, 5.4f, 6f); c.drawOval(r, f); f.color = Color.WHITE; r.set(0f, -8.2f, 6.8f, -1f); c.drawOval(r, f); c.drawCircle(-4f, 4.4f, 2f, f) }
            }
            c.restore()
        }
        // big soft blush
        f.color = Color.rgb(0xFF, 0x9C, 0xB4); f.alpha = 150; for (s in intArrayOf(-1, 1)) { r.set(s * 29.5f - 7f, -14.5f, s * 29.5f + 7f, -6.5f); c.drawOval(r, f) }; f.alpha = 255
        if (look == 1) { l.color = Color.rgb(0xF0, 0x7C, 0x98); l.strokeWidth = 1.5f; for (s in intArrayOf(-1, 1)) for (i in 0..1) c.drawLine(s * 29.5f - 3f + i * 4.5f, -8.6f, s * 29.5f - 1f + i * 4.5f, -12.2f, l) }
        if (brow > 2f) { l.color = LINE; l.strokeWidth = 2.4f; for (s in intArrayOf(-1, 1)) { c.save(); c.translate(s * 18f, -46f); c.rotate(s * -brow); c.drawLine(-5f, 0f, 5f, 0f, l); c.restore() } }
        // a tiny nose and mouth, close to the eyes
        val ny = -19f
        if (mouth > 0.12f) { f.color = Color.rgb(0xC8, 0x48, 0x60); r.set(-4.6f, ny + 4.4f, 4.6f, ny + 6f + 9f * mouth.coerceAtMost(1f)); c.drawOval(r, f); c.save(); p.reset(); p.addOval(r, Path.Direction.CW); c.clipPath(p); f.color = Color.rgb(0xFF, 0x9C, 0xAA); c.drawCircle(0f, ny + 9.5f + 9f * mouth, 5f, f); c.restore(); l.color = LINE; l.strokeWidth = 1.5f; c.drawOval(r, l) }
        l.color = LINE; l.strokeWidth = 1.9f; val sm = 2.6f * smile.coerceIn(-0.6f, 1f)
        p.reset(); p.moveTo(-5.6f - chew, ny + 4.6f - sm * 0.3f); p.quadTo(-3f, ny + 6f + sm, 0f, ny + 3.8f); p.quadTo(3f, ny + 6f + sm, 5.6f + chew, ny + 4.6f - sm * 0.3f); c.drawPath(p, l)
        f.color = if (look == 1) Color.rgb(0x40, 0x34, 0x3E) else Color.rgb(0x5A, 0x40, 0x48); r.set(-3.8f, ny - 1.8f, 3.8f, ny + 3.2f); c.drawOval(r, f); f.color = Color.argb(200, 255, 255, 255); c.drawCircle(-1.3f, ny - 0.1f, 0.9f, f)
    }

    private fun nightcap(c: Canvas) {
        l.color = LINE; l.strokeWidth = 2f; f.shader = null; f.alpha = 255
        p.reset(); p.moveTo(-31f, -58f); p.quadTo(-12f, -90f, 20f, -91f); p.quadTo(45f, -89f, 48f, -66f); p.quadTo(36f, -76f, 31f, -57f); p.quadTo(0f, -76f, -31f, -58f); p.close(); f.color = Color.rgb(0x8F, 0xA6, 0xF2); c.drawPath(p, f); c.drawPath(p, l)
        p.reset(); p.moveTo(-35f, -54f); p.quadTo(0f, -76f, 34f, -53f); p.quadTo(37f, -60f, 31f, -63f); p.quadTo(0f, -83f, -33f, -64f); p.quadTo(-39f, -60f, -35f, -54f); p.close(); f.color = WHITE; c.drawPath(p, f); c.drawPath(p, l)
        c.drawCircle(48f, -62f, 6.4f, f); c.drawCircle(48f, -62f, 6.4f, l)
    }

    /** Curled up in a ball, middle at 0,0, radius 36; the caller turns and scales it. */
    fun ball(c: Canvas) {
        f.alpha = 255; f.shader = null; l.color = INK; l.strokeWidth = 2.8f
        for (s in intArrayOf(-1, 1)) { f.color = BLACK; c.drawCircle(s * 24f, -28f, 11f, f); c.drawCircle(s * 24f, -28f, 11f, l) }
        f.alpha = 255; f.shader = ballShader; c.drawCircle(0f, 0f, 36f, f); f.shader = null
        c.save(); p.reset(); p.addCircle(0f, 0f, 36f, Path.Direction.CW); c.clipPath(p)
        f.color = BLACK; for (s in intArrayOf(-1, 1)) { c.save(); c.translate(s * 23f, 25f); c.rotate(s * -36f); r.set(-15f, -9f, 15f, 11f); c.drawOval(r, f); c.restore() }   // hugging its own feet
        c.restore(); c.drawCircle(0f, 0f, 36f, l)
        for (s in intArrayOf(-1, 1)) { f.color = BLACK; r.set(s * 9f - 9f, 15f, s * 9f + 9f, 32f); c.drawOval(r, f); f.color = PINK; c.drawCircle(s * 9f, 25f, 3.8f, f); for (i in -1..1) c.drawCircle(s * 9f + i * 4f, 18.6f - (if (i == 0) 1f else 0f), 1.5f, f) }
        c.save(); c.translate(0f, 20f); c.scale(0.72f, 0.72f)
        f.color = PINK; f.alpha = 170; for (s in intArrayOf(-1, 1)) { r.set(s * 29f - 6.5f, -24f, s * 29f + 6.5f, -15f); c.drawOval(r, f) }; f.alpha = 255
        for (s in intArrayOf(-1, 1)) { c.save(); c.translate(s * 17f, -34f); c.rotate(s * -24f); f.color = BLACK; r.set(-11f, -12.5f, 11f, 13.5f); c.drawOval(r, f); c.restore(); l.color = WHITE; l.strokeWidth = 3f; p.reset(); p.moveTo(s * 15.5f - 6f, -32f); p.quadTo(s * 15.5f, -41f, s * 15.5f + 6f, -32f); c.drawPath(p, l) }
        f.color = INK; r.set(-5f, -27.5f, 5f, -21f); c.drawOval(r, f); l.color = INK; l.strokeWidth = 2.6f; p.reset(); p.moveTo(-7f, -18f); p.quadTo(-3.6f, -13f, 0f, -18f); p.quadTo(3.6f, -13f, 7f, -18f); c.drawPath(p, l)
        c.restore()
    }

    /** One leaf growing to +y -> tip up, length [q]. */
    fun leaf(c: Canvas, q: Float) {
        f.shader = null; f.alpha = 255; f.color = BAMBOO; p.reset(); p.moveTo(0f, 0f); p.quadTo(-q * 0.34f, -q * 0.5f, 0f, -q); p.quadTo(q * 0.34f, -q * 0.5f, 0f, 0f); p.close(); c.drawPath(p, f)
        l.color = BAMBOO_DARK; l.strokeWidth = maxOf(1.2f, q * 0.09f); c.drawPath(p, l); l.strokeWidth = maxOf(0.8f, q * 0.05f); c.drawLine(0f, 0f, 0f, -q * 0.75f, l)
    }

    /** A bamboo cane standing on ([x],[bottom]) up to [top], [w] wide; [bitten] = a bite taken out of the end. */
    fun cane(c: Canvas, x: Float, bottom: Float, top: Float, w: Float, bitten: Boolean, leaves: Boolean, lean: Float = 0f) {
        val h = bottom - top; if (h < w * 0.4f) return
        c.save(); c.rotate(lean, x, bottom); f.shader = null; f.alpha = 255
        p.reset(); p.moveTo(x - w / 2f, bottom); p.lineTo(x - w / 2f, top)
        if (bitten) { p.quadTo(x - w * 0.28f, top + w * 0.55f, x - w * 0.02f, top + w * 0.1f); p.quadTo(x + w * 0.24f, top + w * 0.75f, x + w / 2f, top + w * 0.18f) } else p.quadTo(x, top - w * 0.3f, x + w / 2f, top)
        p.lineTo(x + w / 2f, bottom); p.close(); f.color = BAMBOO; c.drawPath(p, f)
        c.save(); c.clipPath(p); f.color = BAMBOO_LIGHT; c.drawRect(x - w * 0.34f, top - w, x - w * 0.14f, bottom, f); f.color = Color.argb(60, 0x20, 0x60, 0x10); c.drawRect(x + w * 0.2f, top - w, x + w, bottom, f); c.restore()
        l.color = BAMBOO_DARK; l.strokeWidth = maxOf(1.4f, w * 0.11f); c.drawPath(p, l)
        val seg = w * 3.2f; var y = bottom - seg * 0.8f; var i = 0
        while (y > top + w * 0.7f) {
            l.strokeWidth = maxOf(1.6f, w * 0.17f); c.drawLine(x - w * 0.56f, y, x + w * 0.56f, y, l)
            if (leaves) { val s = if (i % 2 == 0) 1f else -1f; for (a in intArrayOf(48, 86)) { c.save(); c.translate(x + s * w * 0.5f, y); c.rotate(s * a.toFloat()); leaf(c, w * 1.9f); c.restore() } }
            y -= seg; i++
        }
        c.restore()
    }
}

/**
 * v10.127 Bubbu (id "panda"): an ORIGINAL round baby panda. Big soft head, droopy eye patches, a leaf on the head, a red
 * scarf and a bamboo snack always in hand.
 * Pose slots: dvClone = curled up in a ball (turned by dvAura turns), dvSpell = bamboo in the hand 0..1 (how much is
 * left), dvPortal = chewing 0..1, dvFire = the nightcap is on. No RNG.
 */
class PandaRenderer : V1014BodyRenderer() {
    companion object { val SCARF = Color.rgb(0xE8, 0x3E, 0x4A); val SCARF_DARK = Color.rgb(0xB2, 0x22, 0x32) }
    override val skin = PandaArt.BLACK
    override val skinShade = PandaArt.INK
    override val hair = PandaArt.BLACK
    override val headScale = 1.34f
    override val headDrop = 30f
    private val BOX = floatArrayOf(-41f, -78f, 41f, 4f)
    override val faceBox: FloatArray get() = BOX
    private val tum = Path()
    private val path = Path()
    private val belly = RadialGradient(-7f, -26f, 46f, intArrayOf(Color.WHITE, PandaArt.WHITE, PandaArt.SHADE), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
    private val ball get() = pose.dvClone > 0.5f

    override fun drawTorsoExtras(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit   // his own scarf, in drawArms
    override fun drawJets(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit
    override fun drawBehind(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) { pushBody(c, rig, p) }

    /** Everything below the neck is drawn small, from the ground up: a baby's body under a big head. */
    private inline fun small(c: Canvas, rig: MonkeyRig, body: () -> Unit) {
        c.save(); c.concat(rig.hips); c.translate(0f, 34f); c.scale(SMALL, SMALL); c.translate(0f, -34f)
        if (rig.hips.invert(inv)) c.concat(inv)
        body(); c.restore()
    }
    private val SMALL = 0.74f
    private val inv = android.graphics.Matrix()
    private val line = Color.rgb(0x5A, 0x48, 0x50)
    private fun stub(c: Canvas, m: android.graphics.Matrix, len: Float, w: Float, edge: Boolean) { c.save(); c.concat(m); stroke.shader = null; stroke.strokeCap = android.graphics.Paint.Cap.ROUND; stroke.color = if (edge) line else PandaArt.SOFT; stroke.strokeWidth = if (edge) w + 5f else w; c.drawLine(0f, 0f, 0f, len, stroke); c.restore() }
    private fun paw(c: Canvas, m: android.graphics.Matrix, x: Float, y: Float, rx: Float, ry: Float) { c.save(); c.concat(m); fill.shader = null; fill.color = PandaArt.SOFT; oval.set(x - rx, y - ry, x + rx, y + ry); c.drawOval(oval, fill); c.restore() }

    override fun drawLegs(c: Canvas, rig: MonkeyRig) {
        if (ball) return
        val sit = ((minOf(pose.legLSwing, pose.legRSwing) - 25f) / 40f).coerceIn(0f, 1f)
        small(c, rig) {
            for (e in booleanArrayOf(true, false)) for (m in arrayOf(rig.legL, rig.legR)) stub(c, m, LEG - 6f, 22f, e)
            for ((i, m) in arrayOf(rig.legL, rig.legR).withIndex()) {
                val s = if (i == 0) -1f else 1f
                c.save(); c.concat(m); fill.shader = null; fill.color = PandaArt.SOFT; stroke.color = line; stroke.strokeWidth = 2.6f
                if (sit < 0.5f) { oval.set(s * 2.5f - 14.5f, LEG - 11f, s * 2.5f + 14.5f, LEG + 8.5f); c.drawOval(oval, fill); c.drawOval(oval, stroke); fill.color = Color.argb(60, 255, 255, 255); oval.set(s * 2.5f - 7f, LEG - 8f, s * 2.5f + 3f, LEG - 3f); c.drawOval(oval, fill) }
                else { c.drawCircle(0f, LEG - 2f, 15f, fill); c.drawCircle(0f, LEG - 2f, 15f, stroke); fill.color = PandaArt.PINK; c.drawCircle(0f, LEG, 6.4f, fill); for (k in -1..1) c.drawCircle(k * 6.4f, LEG - 9f + (if (k == 0) -1.6f else 0f), 2.6f, fill) }
                c.restore()
            }
        }
    }

    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        if (ball) return
        small(c, rig) {
            c.save(); c.concat(rig.hips)
            tum.reset(); tum.moveTo(0f, -62f); tum.cubicTo(24f, -62f, 36f, -44f, 42f, -22f); tum.cubicTo(48f, 8f, 28f, 23f, 0f, 23f); tum.cubicTo(-28f, 23f, -48f, 8f, -42f, -22f); tum.cubicTo(-36f, -44f, -24f, -62f, 0f, -62f); tum.close()
            fill.alpha = 255; fill.shader = belly; c.drawPath(tum, fill); fill.shader = null
            c.save(); c.clipPath(tum); fill.color = PandaArt.SOFT; path.reset(); path.moveTo(-50f, -80f); path.lineTo(50f, -80f); path.lineTo(50f, -30f); path.quadTo(0f, -20f, -50f, -30f); path.close(); c.drawPath(path, fill); c.restore()
            stroke.shader = null; stroke.color = line; stroke.strokeWidth = 2.8f; c.drawPath(tum, stroke)
            c.restore()
        }
    }

    override fun drawArms(c: Canvas, rig: MonkeyRig) {
        if (ball) return
        if (pose.armLRaise <= UP) small(c, rig) { armPair(c, rig.armLUpper, rig.armLFore, rig) }
        if (!eating && pose.armRRaise <= UP) snackArm(c, rig)
        if (on("scarf")) {   // a soft bow under the chin
            c.save(); c.concat(rig.hips); c.translate(0f, -24f); fill.shader = null; stroke.shader = null; stroke.color = Color.rgb(0x9E, 0x26, 0x3C); stroke.strokeWidth = 1.7f
            for (s in intArrayOf(-1, 1)) { path.reset(); path.moveTo(0f, 0f); path.cubicTo(s * 7f, -10f, s * 17f, -9f, s * 16f, 0f); path.cubicTo(s * 17f, 9f, s * 7f, 9f, 0f, 0f); path.close(); fill.color = SCARF; c.drawPath(path, fill); c.drawPath(path, stroke); c.drawLine(s * 4f, 0f, s * 9f, -1f, stroke) }
            fill.color = SCARF; c.drawCircle(0f, 0f, 4.2f, fill); c.drawCircle(0f, 0f, 4.2f, stroke); c.restore()
        }
    }
    /** While he munches, that arm comes in front of his face. */
    private val eating get() = pose.dvPortal > 0.5f
    private val UP = 72f   // a raised little arm comes in front of the big head
    private fun armPair(c: Canvas, u: android.graphics.Matrix, f: android.graphics.Matrix, rig: MonkeyRig) { for (e in booleanArrayOf(true, false)) { stub(c, u, rig.upperLen, 18f, e); stub(c, f, rig.foreLen, 18f, e) } }
    private fun snackArm(c: Canvas, rig: MonkeyRig) = small(c, rig) {
        val p = pose
        armPair(c, rig.armRUpper, rig.armRFore, rig)
        if (p.dvSpell > 0.06f) {
            c.save(); c.concat(rig.armRFore); c.translate(0f, rig.foreLen); rig.armRFore.getValues(mv); c.rotate(-Math.toDegrees(kotlin.math.atan2(mv[3].toDouble(), mv[0].toDouble())).toFloat() + (if (eating) -44f else 20f))
            val bite = p.dvSpell < 0.97f; PandaArt.cane(c, 0f, 19f, 14f - (if (eating) 36f else 44f) * p.dvSpell, 9f, bite || eating, false)
            if (!bite && !eating) for (a in intArrayOf(-34, 8, 44)) { c.save(); c.translate(0f, -30f); c.rotate(a.toFloat()); PandaArt.leaf(c, 17f); c.restore() }
            c.restore(); paw(c, rig.armRFore, 0f, rig.foreLen, 9.4f, 9.4f)
        }
    }
    private val mv = FloatArray(9)

    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) {
        if (ball) return
        PandaArt.head(c, p.eyeOpen, p.eyesHappy > 0.5f, p.wink > 0.5f, p.lookX, p.lookY, p.mouthSmile, p.mouthOpen, p.browAngle, on("leaf"), p.dvPortal * 2.4f * sin(t * 17f), cap = p.dvFire > 0.5f)
        if (p.dvPortal > 0.3f) {   // cheeks full of bamboo, crumbs
            fill.shader = null; fill.color = PandaArt.BAMBOO
            for (i in 0 until 4) { val q = (t * 2.4f + i * 0.25f) % 1f; c.drawCircle((i - 1.5f) * 8f * (1f + q), -12f + 24f * q * q, 1.9f * (1f - q * 0.6f), fill) }
        }
    }
    override fun drawCheeks(c: Canvas, p: Pose) = Unit
    override fun drawEyes(c: Canvas, p: Pose) = Unit
    override fun drawBrows(c: Canvas, p: Pose) = Unit
    override fun drawNose(c: Canvas, p: Pose) = Unit
    override fun drawMouth(c: Canvas, p: Pose) = Unit
    override fun drawHeadExtras(c: Canvas, p: Pose, t: Float) = Unit

    override fun drawFront(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        if (ball) { c.save(); c.concat(rig.hips); c.translate(0f, -2f); c.rotate(360f * p.dvAura); PandaArt.ball(c); c.restore() }
        else {
            if (p.armLRaise > UP) { small(c, rig) { armPair(c, rig.armLUpper, rig.armLFore, rig) } }
            if (eating || p.armRRaise > UP) snackArm(c, rig)
        }
        popBody(c)
    }
}

object PandaPeek : PeekFace("panda") {
    override val wardrobeShown = setOf("scarf")
    override fun drawFace(c: Canvas, wear: Wear?, s: State) {
        val tw = s.tw; val cy = s.cy; val bob = if (s.peeking) sin(s.t * 5f) * 0.07f * tw else 0f
        fill(PandaArt.BLACK); c.drawCircle(0.3f * tw, cy - 0.46f * tw + bob, 0.17f * tw, paint); c.drawCircle(-0.3f * tw, cy - 0.46f * tw + bob, 0.17f * tw, paint)
        fill(PandaArt.WHITE); r.set(-0.5f * tw, cy - 0.5f * tw + bob, 0.5f * tw, cy + 0.46f * tw + bob); c.drawOval(r, paint)
        stroke(PandaArt.INK, 0.03f * tw); c.drawOval(r, paint)
        if (wear?.has("scarf") != false) { fill(PandaRenderer.SCARF); r.set(-0.4f * tw, cy + 0.42f * tw + bob, 0.4f * tw, cy + 0.6f * tw + bob); c.drawRoundRect(r, 0.07f * tw, 0.07f * tw, paint) }
        for (i in 0..1) {
            val y = eyeY(s, i) + bob
            fill(PandaArt.BLACK); c.drawCircle(0.24f * tw, y, 0.16f * tw, paint)
            fill(Color.WHITE); c.drawCircle(0.24f * tw + s.look * 0.3f, y, if (s.blink) 0.02f * tw else 0.1f * tw, paint)
            if (!s.blink) { fill(PandaArt.INK); c.drawCircle(0.24f * tw + s.look * 0.5f, y, 0.065f * tw, paint) }
        }
    }
}
