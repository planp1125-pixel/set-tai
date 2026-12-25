package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.combo.monkeycompanion.character.Wear
import com.combo.monkeycompanion.engine.anim.Appendage
import kotlin.math.cos
import kotlin.math.sin

/**
 * v10.102 Jinu (id "genie"): an ORIGINAL chibi lamp genie (a friendly "bootham" from a brass lamp). Soft violet skin,
 * a big saffron turban with a ruby and a peacock feather, a curly white moustache and a little goatee, a green
 * embroidered vest over a round belly, a magenta sash, bead bracelets, and instead of legs a swirly lilac smoke tail
 * curling down into his brass lamp. Deliberately not any film genie: no blue skin, no topknot, no gold wrist cuffs.
 * Pose slots he reads: dvAura = wish magic (sparkles round his raised hands), dvClone = smoke rings whirling round him.
 * The vanishing puff (Poof!) uses the shared fade + puff, in lilac. No RNG.
 */
class GenieRenderer : HumanRenderer() {
    companion object {
        val SKIN = Color.rgb(0xB0, 0x8C, 0xE8)
        val SKIN_SHADE = Color.rgb(0x84, 0x60, 0xC4)
        val SKIN_LIGHT = Color.rgb(0xCE, 0xB4, 0xF6)
        val TURBAN = Color.rgb(0xFF, 0x9A, 0x22)
        val TURBAN_DARK = Color.rgb(0xD8, 0x70, 0x0E)
        val TURBAN_LIGHT = Color.rgb(0xFF, 0xC0, 0x5C)
        val RUBY = Color.rgb(0xE0, 0x1E, 0x4A)
        val GOLD = Color.rgb(0xF5, 0xC2, 0x30)
        val VEST = Color.rgb(0x1E, 0x9E, 0x6A)
        val VEST_DARK = Color.rgb(0x13, 0x6E, 0x4A)
        val SASH = Color.rgb(0xD8, 0x2A, 0x8A)
        val WHITE_HAIR = Color.rgb(0xFA, 0xF8, 0xFF)
        val HAIR_SHADE = Color.rgb(0xC8, 0xC2, 0xDC)
        val SMOKE = Color.rgb(0xC8, 0xB0, 0xF2)
        val SMOKE_DARK = Color.rgb(0x9C, 0x80, 0xDA)
        val BRASS = Color.rgb(0xDC, 0x9A, 0x22)
        val BRASS_DARK = Color.rgb(0xA8, 0x72, 0x1A)
        val BRASS_LIGHT = Color.rgb(0xF8, 0xCC, 0x5A)
        val EYE = Color.rgb(0x2A, 0x1A, 0x3A)
        val FEATHER_GREEN = Color.rgb(0x2E, 0xA8, 0x4A)
        val FEATHER_BLUE = Color.rgb(0x1E, 0x5F, 0xD8)
        val SPARKLE = Color.rgb(0xFF, 0xF2, 0xA0)
    }
    override val skin = SKIN
    override val skinShade = SKIN_SHADE
    override val hair = WHITE_HAIR
    private var smokeShader: Shader? = null
    private var turbanShader: Shader? = null
    private val tail = Path()

    override fun drawJets(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit
    override fun drawLegs(c: Canvas, rig: MonkeyRig) = Unit

    /** The lamp and the smoke tail, behind the body (hips space). */
    override fun drawBehind(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        c.save(); c.concat(rig.hips)
        if (on("lamp")) drawLamp(c, t)
        drawTail(c, p, t)
        c.restore()
    }

    private fun on(id: String) = wear == null || has(id)

    private fun drawTail(c: Canvas, p: Pose, t: Float) {
        val sw = 4f * sin(t * 2.1f) + (anim?.appendageAngle(Appendage.HAIR) ?: 0f) * 0.3f
        val endX = if (on("lamp")) 16f else 6f + sw; val endY = if (on("lamp")) 25f else 34f
        tail.reset()
        tail.moveTo(-21f, -4f)
        tail.cubicTo(-24f, 10f, -8f + sw, 14f, -4f + sw, 20f)
        tail.cubicTo(0f + sw, 26f, endX - 6f, endY + 2f, endX, endY)
        tail.cubicTo(endX + 1f, endY - 6f, 12f + sw * 0.5f, 18f, 10f + sw * 0.6f, 12f)
        tail.cubicTo(8f, 6f, 22f, 6f, 21f, -4f)
        tail.close()
        if (smokeShader == null) smokeShader = LinearGradient(0f, -4f, 0f, 30f, SMOKE, SMOKE_DARK, Shader.TileMode.CLAMP)
        fill.shader = smokeShader; c.drawPath(tail, fill); fill.shader = null
        outline.strokeWidth = 1.8f; c.drawPath(tail, outline); outline.strokeWidth = OW
        // swirl lines in the smoke
        stroke.shader = null; stroke.color = Color.argb(170, 0xF4, 0xEE, 0xFF); stroke.strokeWidth = 1.6f
        tmp.reset(); tmp.moveTo(-14f, 2f); tmp.quadTo(-6f + sw, 8f, 4f, 4f); c.drawPath(tmp, stroke)
        tmp.reset(); tmp.moveTo(-6f + sw, 13f); tmp.quadTo(2f + sw, 17f, 8f + sw * 0.6f, 13f); c.drawPath(tmp, stroke)
    }

    /** A little brass oil lamp with a long spout and a curled handle; his smoke tail pours out of the spout. */
    private fun drawLamp(c: Canvas, t: Float) {
        // handle (left)
        stroke.shader = null; stroke.color = BRASS_DARK; stroke.strokeWidth = 3.2f
        oval.set(-30f, 24f, -16f, 34f); c.drawArc(oval, 90f, 200f, false, stroke)
        // body
        fill.shader = null; fill.color = BRASS
        tmp.reset(); tmp.moveTo(-20f, 30f)
        tmp.cubicTo(-20f, 22f, 4f, 21f, 10f, 26f)
        tmp.quadTo(16f, 25f, 22f, 22f)         // spout
        tmp.quadTo(25f, 21f, 24f, 24f)
        tmp.quadTo(18f, 30f, 10f, 33f)
        tmp.cubicTo(4f, 38f, -18f, 38f, -20f, 30f); tmp.close()
        c.drawPath(tmp, fill)
        fill.color = BRASS_LIGHT; oval.set(-16f, 25f, 2f, 29f); c.drawOval(oval, fill)   // shine
        fill.color = BRASS_DARK; fill.alpha = 110; oval.set(-16f, 32f, 8f, 36.5f); c.drawOval(oval, fill); fill.alpha = 255
        outline.strokeWidth = 1.8f; c.drawPath(tmp, outline)
        // foot and lid
        fill.color = BRASS_DARK; oval.set(-12f, 35.5f, 4f, 39f); c.drawOval(oval, fill); c.drawOval(oval, outline)
        fill.color = BRASS; oval.set(-10f, 21f, 0f, 25f); c.drawOval(oval, fill); c.drawOval(oval, outline)
        fill.color = RUBY; c.drawCircle(-5f, 30f, 1.8f, fill)
        outline.strokeWidth = OW
        // a glint that slides along
        fill.color = Color.argb(200, 255, 255, 240); c.drawCircle(-12f + 4f * sin(t * 1.3f), 27f, 1.4f, fill)
    }

    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        c.save(); c.concat(rig.hips)
        // round violet belly and chest
        fill.shader = null; fill.color = SKIN; c.drawPath(suit, fill); c.drawPath(suit, outline)
        fill.color = SKIN_LIGHT; oval.set(-12f, -40f, 12f, -6f); c.drawOval(oval, fill)
        // open green vest with gold embroidery
        fill.color = VEST
        for (s in intArrayOf(-1, 1)) {
            tmp.reset(); tmp.moveTo(s * 7f, -59f)
            tmp.cubicTo(s * 18f, -58f, s * 24f, -44f, s * 23.5f, -26f)
            tmp.cubicTo(s * 23f, -16f, s * 20f, -9f, s * 16f, -7f)
            tmp.cubicTo(s * 12f, -20f, s * 10f, -40f, s * 7f, -59f); tmp.close()
            c.drawPath(tmp, fill); outline.strokeWidth = 1.6f; c.drawPath(tmp, outline)
            fill.color = GOLD
            for (k in 0..4) c.drawCircle(s * (9f + k * 1.6f), -52f + k * 9f, 1.2f, fill)
            fill.color = VEST
        }
        outline.strokeWidth = OW
        // magenta sash with a knot
        fill.color = SASH; oval.set(-23f, -9f, 23f, -1f); c.drawRoundRect(oval, 3f, 3f, fill); c.drawRoundRect(oval, 3f, 3f, outline)
        tmp.reset(); tmp.moveTo(10f, -5f); tmp.lineTo(15f, 6f); tmp.lineTo(9f, 5f); tmp.close(); c.drawPath(tmp, fill); c.drawPath(tmp, outline)
        fill.color = GOLD; c.drawCircle(10f, -5f, 2f, fill)
        // belly button
        stroke.shader = null; stroke.color = SKIN_SHADE; stroke.strokeWidth = 1.2f; oval.set(-1.5f, -16f, 1.5f, -13f); c.drawArc(oval, 0f, 180f, false, stroke)
        c.restore()
    }

    override fun drawArms(c: Canvas, rig: MonkeyRig) {
        for (u in arrayOf(rig.armLUpper, rig.armRUpper)) limb(c, u, rig.upperLen, 9f, SKIN, true)
        for (f in arrayOf(rig.armLFore, rig.armRFore)) limb(c, f, rig.foreLen, 8f, SKIN, true)
        for (u in arrayOf(rig.armLUpper, rig.armRUpper)) limb(c, u, rig.upperLen, 9f, SKIN, false)
        for (f in arrayOf(rig.armLFore, rig.armRFore)) limb(c, f, rig.foreLen, 8f, SKIN, false)
        for (f in arrayOf(rig.armLFore, rig.armRFore)) {
            blob(c, f, 0f, rig.foreLen + 2f, 5.5f, 5.5f, SKIN)
            c.save(); c.concat(f)   // bead bracelets
            for (k in -2..2) { fill.shader = null; fill.color = if (k % 2 == 0) RUBY else WHITE_HAIR; c.drawCircle(k * 1.8f, rig.foreLen - 3.5f, 1.3f, fill) }
            c.restore()
        }
        val p = pose
        if (p.dvAura > 0.02f) {   // wish sparkles circling his raised hands
            for (left in booleanArrayOf(true, false)) {
                rig.handPoint(left, pts)
                for (i in 0 until 6) {
                    val a = now * 4f + i * 1.047f + (if (left) 0f else 0.5f)
                    val r = 10f * rig.scale * (1f + 0.3f * sin(now * 6f + i))
                    star(c, pts[0] + cos(a) * r, pts[1] + sin(a) * r * 0.8f, 2.6f * rig.scale, (230 * p.dvAura).toInt())
                }
            }
        }
    }

    private fun star(c: Canvas, x: Float, y: Float, sz: Float, a: Int) {
        fill.shader = null; fill.color = SPARKLE; fill.alpha = a
        tmp.reset(); tmp.moveTo(x, y - sz * 2f); tmp.lineTo(x + sz * 0.5f, y - sz * 0.5f); tmp.lineTo(x + sz * 2f, y)
        tmp.lineTo(x + sz * 0.5f, y + sz * 0.5f); tmp.lineTo(x, y + sz * 2f); tmp.lineTo(x - sz * 0.5f, y + sz * 0.5f)
        tmp.lineTo(x - sz * 2f, y); tmp.lineTo(x - sz * 0.5f, y - sz * 0.5f); tmp.close(); c.drawPath(tmp, fill); fill.alpha = 255
    }

    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) {
        humanHead(c, withHair = false)
        // little pointed ear tips + gold hoops
        for (s in intArrayOf(-1, 1)) {
            stroke.shader = null; stroke.color = GOLD; stroke.strokeWidth = 1.8f
            oval.set(s * 33f - 3.5f, -27f, s * 33f + 3.5f, -20f); c.drawOval(oval, stroke)
        }
        if (on("turban")) drawTurban(c, p, t)
        else { fill.shader = null; fill.color = WHITE_HAIR; oval.set(-26f, -70f, 26f, -52f); c.drawOval(oval, fill); outline.strokeWidth = 1.6f; c.drawOval(oval, outline); outline.strokeWidth = OW }
    }

    /** A big wrapped saffron turban with fold lines, a ruby brooch and a peacock feather. */
    private fun drawTurban(c: Canvas, p: Pose, t: Float) {
        if (turbanShader == null) turbanShader = RadialGradient(-10f, -82f, 46f, intArrayOf(TURBAN_LIGHT, TURBAN, TURBAN_DARK), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        val lag = (anim?.appendageAngle(Appendage.HAIR) ?: 0f) * 0.5f
        // peacock feather (behind the turban dome), swaying a beat late
        c.save(); c.translate(2f, -88f); c.rotate(12f + lag + 3f * sin(t * 2.4f))
        stroke.shader = null; stroke.color = Color.rgb(0x8A, 0x6A, 0x2A); stroke.strokeWidth = 1.4f; c.drawLine(0f, 0f, 0f, -26f, stroke)
        fill.shader = null; fill.color = FEATHER_GREEN; oval.set(-6f, -34f, 6f, -14f); c.drawOval(oval, fill)
        outline.strokeWidth = 1.2f; c.drawOval(oval, outline)
        fill.color = GOLD; oval.set(-4f, -30f, 4f, -20f); c.drawOval(oval, fill)
        fill.color = FEATHER_BLUE; oval.set(-2.6f, -28.5f, 2.6f, -21.5f); c.drawOval(oval, fill)
        fill.color = Color.rgb(0x16, 0x1E, 0x6E); c.drawCircle(0f, -25f, 1.4f, fill)
        outline.strokeWidth = OW; c.restore()
        // the turban: a wide dome wrapped round the head
        fill.shader = turbanShader
        tmp.reset(); tmp.moveTo(-36f, -52f)
        tmp.cubicTo(-42f, -76f, -24f, -98f, 0f, -98f)
        tmp.cubicTo(24f, -98f, 42f, -76f, 36f, -52f)
        tmp.cubicTo(20f, -58f, -20f, -58f, -36f, -52f); tmp.close()
        c.drawPath(tmp, fill); fill.shader = null
        outline.strokeWidth = 2.2f; c.drawPath(tmp, outline)
        // wrap folds
        stroke.shader = null; stroke.color = TURBAN_DARK; stroke.strokeWidth = 1.6f
        tmp.reset(); tmp.moveTo(-34f, -62f); tmp.cubicTo(-18f, -72f, 6f, -60f, 30f, -78f); c.drawPath(tmp, stroke)
        tmp.reset(); tmp.moveTo(-30f, -76f); tmp.cubicTo(-12f, -86f, 10f, -74f, 26f, -90f); c.drawPath(tmp, stroke)
        tmp.reset(); tmp.moveTo(-34f, -56f); tmp.cubicTo(-14f, -64f, 14f, -64f, 34f, -56f); c.drawPath(tmp, stroke)
        // ruby brooch in a gold setting
        fill.color = GOLD; c.drawCircle(0f, -70f, 6.5f, fill); c.drawCircle(0f, -70f, 6.5f, outline)
        fill.color = RUBY; c.drawCircle(0f, -70f, 4f, fill)
        fill.color = Color.argb(200, 255, 255, 255); c.drawCircle(-1.4f, -71.5f, 1.2f, fill)
        outline.strokeWidth = OW
    }

    override fun drawEyes(c: Canvas, p: Pose) {
        for (s in intArrayOf(-1, 1)) {
            val ex = s * 11.5f + p.lookX * 0.8f; val ey = -36f + p.lookY * 0.8f
            if (p.eyesHappy > 0.5f || (s < 0 && p.wink > 0.5f)) {
                stroke.shader = null; stroke.color = EYE; stroke.strokeWidth = 2.4f
                tmp.reset(); tmp.moveTo(ex - 6f, ey + 1.5f); tmp.quadTo(ex, ey - 5f, ex + 6f, ey + 1.5f); c.drawPath(tmp, stroke); continue
            }
            val ry = 7.5f * p.eyeOpen.coerceIn(0.05f, 1.3f)
            if (ry < 1.5f) { stroke.shader = null; stroke.color = EYE; stroke.strokeWidth = 2.2f; c.drawLine(ex - 6f, ey, ex + 6f, ey, stroke); continue }
            fill.shader = null; fill.color = Color.WHITE; oval.set(ex - 6.5f, ey - ry, ex + 6.5f, ey + ry); c.drawOval(oval, fill)
            outline.strokeWidth = 1.5f; c.drawOval(oval, outline); outline.strokeWidth = OW
            fill.color = EYE; oval.set(ex - 4.2f, ey - ry * 0.75f, ex + 4.2f, ey + ry * 0.85f); c.drawOval(oval, fill)
            fill.color = Color.WHITE; c.drawCircle(ex + 1.6f, ey - ry * 0.35f, 1.8f, fill); c.drawCircle(ex - 1.4f, ey + ry * 0.35f, 0.8f, fill)
        }
    }

    /** Bushy white brows. */
    override fun drawBrows(c: Canvas, p: Pose) {
        for (s in intArrayOf(-1, 1)) {
            c.save(); c.translate(s * 11.5f + p.lookX * 0.6f, -47f + p.browY * 0.7f); c.rotate(-s * p.browAngle * 0.8f)
            fill.shader = null; fill.color = WHITE_HAIR
            tmp.reset(); tmp.moveTo(-7f, 1.5f); tmp.quadTo(-2f, -4.5f, 7f, -1f); tmp.quadTo(1f, -0.5f, -7f, 1.5f); tmp.close()
            c.drawPath(tmp, fill); outline.strokeWidth = 1.1f; c.drawPath(tmp, outline); outline.strokeWidth = OW
            c.restore()
        }
    }

    override fun drawNose(c: Canvas, p: Pose) {
        fill.shader = null; fill.color = SKIN_SHADE
        oval.set(-4f + p.lookX * 0.6f, -30f, 4f + p.lookX * 0.6f, -23.5f); c.drawOval(oval, fill)
        fill.color = SKIN_LIGHT; c.drawCircle(-1.2f + p.lookX * 0.6f, -28.5f, 1.2f, fill)
    }

    /** A curly white handlebar moustache over the mouth, and a little goatee. */
    override fun drawMouth(c: Canvas, p: Pose) {
        val mx = p.lookX * 0.5f
        val o = p.mouthOpen.coerceIn(0f, 1.2f)
        if (o > 0.12f) {
            fill.shader = null; fill.color = Color.rgb(0x5A, 0x1A, 0x40)
            oval.set(mx - 5f, -19f, mx + 5f, -17f + 8f * o); c.drawOval(oval, fill)
            fill.color = Color.rgb(0xFF, 0x8A, 0xB0); oval.set(mx - 3f, -17f + 4f * o, mx + 3f, -17f + 8f * o); c.drawOval(oval, fill)
        } else {
            stroke.shader = null; stroke.color = Color.rgb(0x5A, 0x1A, 0x40); stroke.strokeWidth = 1.8f
            val sm = p.mouthSmile.coerceIn(-1f, 1f)
            tmp.reset(); tmp.moveTo(mx - 5f, -17.5f - 1.5f * sm); tmp.quadTo(mx, -17.5f + 3.5f * sm, mx + 5f, -17.5f - 1.5f * sm); c.drawPath(tmp, stroke)
        }
        // goatee
        fill.shader = null; fill.color = WHITE_HAIR
        tmp.reset(); tmp.moveTo(mx - 4f, -11.5f); tmp.quadTo(mx, -9f, mx + 4f, -11.5f); tmp.quadTo(mx + 1.5f, -3f, mx, -1.5f); tmp.quadTo(mx - 1.5f, -3f, mx - 4f, -11.5f); tmp.close()
        c.drawPath(tmp, fill); outline.strokeWidth = 1.2f; c.drawPath(tmp, outline)
        // moustache: two curls from under the nose
        for (s in intArrayOf(-1, 1)) {
            tmp.reset(); tmp.moveTo(mx, -23f)
            tmp.cubicTo(mx + s * 5f, -25.5f, mx + s * 10f, -22f, mx + s * 13f, -24f)   // sweeps out…
            tmp.cubicTo(mx + s * 15.5f, -25.5f, mx + s * 16f, -28f, mx + s * 14f, -27.5f)    // …and curls up at the tip
            tmp.cubicTo(mx + s * 14f, -25.5f, mx + s * 11f, -20f, mx, -20.5f); tmp.close()
            c.drawPath(tmp, fill); c.drawPath(tmp, outline)
        }
        outline.strokeWidth = OW
    }

    override fun drawCheeks(c: Canvas, p: Pose) {
        fill.shader = null; fill.color = Color.rgb(0xFF, 0x80, 0xB8); fill.alpha = 120
        c.drawCircle(-21f, -27f, 4.5f, fill); c.drawCircle(21f, -27f, 4.5f, fill); fill.alpha = 255
    }

    override fun drawFront(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        if (p.dvClone > 0.02f) {   // smoke rings whirling round him
            c.save(); c.concat(rig.hips)
            for (i in 0 until 3) {
                val ph = (t * 0.9f + i / 3f) % 1f
                val y = 20f - ph * 90f
                val rx = 30f + 12f * sin(ph * 3.14f); val ry = 7f
                stroke.shader = null; stroke.color = SMOKE; stroke.alpha = (200 * p.dvClone * sin(ph * 3.14f)).toInt(); stroke.strokeWidth = 4.5f
                oval.set(-rx, y - ry, rx, y + ry); c.drawOval(oval, stroke)
                star(c, rx * cos(t * 5f + i * 2f), y + ry * sin(t * 5f + i * 2f), 2.4f, (230 * p.dvClone).toInt())
            }
            stroke.alpha = 255; c.restore()
        }
    }

    /** Poof! a lilac smoke puff instead of the white one. */
    override fun drawPuff(c: Canvas, rig: MonkeyRig, p: Pose) {
        pts[0] = 0f; pts[1] = -75f; rig.root.mapPoints(pts)
        val cx = pts[0]; val cy = pts[1]; val s = rig.scale
        val k = p.puff.coerceIn(0f, 1f)
        val a = (235 * (1f - k * k)).toInt()
        fill.shader = null
        for (i in 0 until 10) {
            val ang = i * 0.628f + 0.3f
            val d = (14f + 58f * k) * s
            val r = (28f + 14f * sin(i * 1.7f)) * s * (1f - 0.35f * k)
            fill.color = if (i % 2 == 0) SMOKE else Color.rgb(0xE6, 0xDA, 0xFF); fill.alpha = a
            c.drawCircle(cx + cos(ang) * d, cy + sin(ang) * d * 0.8f, r, fill)
        }
        for (i in 0 until 6) star(c, cx + cos(i * 1.05f + k * 3f) * 70f * k * s, cy + sin(i * 1.05f + k * 3f) * 55f * k * s, 3f * s, (240 * (1f - k)).toInt())
        fill.alpha = 255
    }
}

object GeniePeek : PeekFace("genie") {
    override val wardrobeShown = setOf("turban")
    override fun drawFace(c: Canvas, wear: Wear?, s: State) {
        val tw = s.tw; val cy = s.cy
        val bob = if (s.peeking) sin(s.t * 5f) * 0.08f * tw else 0f
        fill(GenieRenderer.SKIN); c.drawCircle(0f, cy + bob, 0.46f * tw, paint)
        if (wear?.has("turban") != false) {
            fill(GenieRenderer.TURBAN); r.set(-0.5f * tw, cy - 0.85f * tw + bob, 0.5f * tw, cy - 0.12f * tw + bob); c.drawArc(r, 180f, 180f, true, paint)
            fill(GenieRenderer.RUBY); c.drawCircle(0f, cy - 0.32f * tw + bob, 0.06f * tw, paint)
        }
        fill(GenieRenderer.WHITE_HAIR)
        r.set(0.05f * tw, cy + 0.12f * tw + bob, 0.42f * tw, cy + 0.26f * tw + bob); c.drawOval(r, paint)   // moustache
        for (i in 0..1) {
            val y = eyeY(s, i) + bob
            fill(Color.WHITE); c.drawCircle(0.22f * tw + s.look * 0.5f, y, 0.1f * tw, paint)
            fill(GenieRenderer.EYE); c.drawCircle(0.24f * tw + s.look * 0.5f, y, if (s.blink) 0.02f * tw else 0.06f * tw, paint)
        }
    }
}
