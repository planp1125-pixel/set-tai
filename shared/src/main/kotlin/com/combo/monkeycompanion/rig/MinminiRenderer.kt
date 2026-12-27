package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.cos
import kotlin.math.sin

/**
 * v10.100 Minmini ("firefly" in Tamil), a tiny glowing bug (procedural, no images). Same chibi face as Tutty and Angel
 * (round head, big black oval eyes, here with a tiny catch-light), soft lemon head with two antennae tipped with little
 * lights, a small amber body with a cream belly, stubby arms, thin little legs, four see-through wings that flutter
 * fast, and her tail lamp: a round glowing light under her body that breathes softly. In dark mode ([night]) she glows
 * brighter and a few firefly friends circle her. All fx are pure functions of time + pose slots (no RNG).
 * Pose slots she borrows from the devil (never on the same body): dvAura = lamp brightness (0..1), dvFire = wing
 * flutter speed (0 calm .. 1 flying fast), dvSpell = the glowing-heart progress, dvClone = the lamp-flash progress.
 */
class MinminiRenderer : DevilRenderer() {
    companion object {
        val LEMON = Color.rgb(0xFF, 0xF1, 0xB8)
        val LEMON_SHADE = Color.rgb(0xF2, 0xD9, 0x8C)
        val AMBER = Color.rgb(0xC8, 0x7E, 0x3C)
        val AMBER_DEEP = Color.rgb(0x93, 0x55, 0x22)
        val BELLY = Color.rgb(0xF7, 0xCF, 0x7E)
        val LEG = Color.rgb(0x6B, 0x45, 0x2A)
        val LAMP = Color.rgb(0xFF, 0x4A, 0x3C)
        val LAMP_CORE = Color.rgb(0xFF, 0xD6, 0xC8)
        val LAMP_DIM = Color.rgb(0xC8, 0x6A, 0x60)
        val GLOW = Color.rgb(0xFF, 0x3B, 0x30)
        val WING = Color.argb(115, 0xFF, 0xFF, 0xFF)
        val WING_LINE = Color.argb(190, 0x8C, 0xB8, 0xE0)
        val CHEEK = Color.argb(140, 0xFF, 0x8E, 0x7A)
        val HEART = Color.rgb(0xFF, 0x4D, 0x5E)
        val MINMINI_BOX = floatArrayOf(-52f, -104f, 52f, 6f)

        /** The lamp's soft breathing at [t] (0..1). */
        fun breathe(t: Float): Float = 0.5f + 0.5f * sin(t * 1.7f)
        /** Lamp-flash brightness at flash progress [k]: three quick flashes. */
        fun flash(k: Float): Float {
            var f = 0f
            for (at in floatArrayOf(0.12f, 0.42f, 0.72f)) { val d = (k - at) / 0.1f; if (d in 0f..1f) f = maxOf(f, 1f - d) else if (d in -0.3f..0f) f = maxOf(f, 1f + d / 0.3f) }
            return f
        }
    }
    override val skin = LEMON
    override val skinShade = LEMON_SHADE
    override val hair = LEMON
    override val faceBox: FloatArray get() = MINMINI_BOX
    /** True when the phone is in dark mode (set by the overlay every frame): a brighter lamp and firefly friends. */
    @Volatile var night = false
    private val headShaderM = RadialGradient(-12f, -48f, 60f, intArrayOf(LEMON, LEMON, LEMON_SHADE), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
    private val bodyShaderM = RadialGradient(-6f, -40f, 34f, intArrayOf(Color.rgb(0xDC, 0x96, 0x52), AMBER, AMBER_DEEP), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
    private val lampPt = FloatArray(2)
    private val GLOW_R = 70f
    private val glowShader = RadialGradient(0f, 0f, GLOW_R, intArrayOf(Color.argb(150, 0xFF, 0x4A, 0x3C), Color.argb(70, 0xFF, 0x3B, 0x30), Color.argb(0, 0xFF, 0x3B, 0x30)),
        floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)

    override fun drawTail(c: Canvas, rig: MonkeyRig) = Unit
    override fun drawShadow(c: Canvas, rig: MonkeyRig, p: Pose) {
        val w = 16f * rig.scale
        fill.shader = null; fill.color = Color.argb(30, 90, 80, 20)
        oval.set(rig.anchorX - w, rig.anchorY - 2.5f * rig.scale, rig.anchorX + w, rig.anchorY + 2.5f * rig.scale); c.drawOval(oval, fill)
    }

    private fun bright(p: Pose): Float = (p.dvAura + 0.8f * flash(p.dvClone)).coerceIn(0f, 1.4f) * (if (night) 1.15f else 1f)

    /** The soft glow round her lamp, then the wings (both behind the body). */
    override fun drawBehind(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        val b = bright(p)
        lampPt[0] = 0f; lampPt[1] = 12f; rig.hips.mapPoints(lampPt)
        val s = rig.scale
        if (b > 0.02f) {   // a soft round glow (one cached gradient in hips space, sized and dimmed per frame: no allocation)
            c.save(); c.concat(rig.hips); c.translate(0f, 12f); val g = 0.6f + 0.4f * b.coerceIn(0f, 1.4f); c.scale(g, g)
            fill.color = Color.WHITE; fill.alpha = ((if (night) 235 else 150) * b.coerceIn(0f, 1f)).toInt().coerceIn(0, 255)
            fill.shader = glowShader; c.drawCircle(0f, 0f, GLOW_R, fill); fill.shader = null; fill.alpha = 255
            c.restore()
        }
        val fc = flash(p.dvClone)
        if (fc > 0.02f || p.dvClone > 0.02f) {   // lamp flash: a ring of light spreading from the lamp
            val k = p.dvClone
            for (at in floatArrayOf(0.12f, 0.42f, 0.72f)) {
                val u = (k - at) / 0.28f
                if (u in 0f..1f) { line.shader = null; line.color = GLOW; line.alpha = (200 * (1f - u)).toInt(); line.strokeWidth = 3f * s
                    c.drawCircle(lampPt[0], lampPt[1], (20f + 90f * u) * s, line); line.alpha = 255 }
            }
        }
        wings(c, rig, p, t)
        lamp(c, rig, p)
    }

    /** The tail lamp: a round light under her body (her thin legs hang in front of it), brighter in the middle. */
    private fun lamp(c: Canvas, rig: MonkeyRig, p: Pose) {
        val b = bright(p).coerceIn(0f, 1.2f)
        c.save(); c.concat(rig.hips)
        // lamp: a round light, brighter in the middle
        oval.set(-17f, -8f, 17f, 30f)
        fill.shader = null; fill.color = if (b > 0.15f) LAMP else LAMP_DIM; c.drawOval(oval, fill)
        soft.color = Color.rgb(0xC2, 0x2E, 0x26); c.drawOval(oval, soft); soft.color = LINE
        fill.color = LAMP_CORE; fill.alpha = (255 * b.coerceIn(0f, 1f)).toInt()
        oval.set(-10f, 2f, 10f, 24f); c.drawOval(oval, fill); fill.alpha = 255
        line.shader = null; line.color = Color.argb(90, 0xB0, 0x30, 0x28); line.strokeWidth = 1.4f   // two soft segment lines
        tmp.reset(); tmp.moveTo(-15f, 6f); tmp.quadTo(0f, 11f, 15f, 6f); c.drawPath(tmp, line)
        tmp.reset(); tmp.moveTo(-14f, 17f); tmp.quadTo(0f, 22f, 14f, 17f); c.drawPath(tmp, line)
        c.restore()
    }

    /** Four see-through wings at her back, fluttering fast. */
    private fun wings(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        val fly = p.dvFire.coerceIn(0f, 1f)
        val a = (10f + 16f * fly) * sin(t * (22f + 18f * fly))
        c.save(); c.concat(rig.hips)
        for (s in intArrayOf(-1, 1)) for (pair in 0..1) {
            c.save(); c.translate(s * 8f, -46f + pair * 10f); c.rotate(-s * (if (pair == 0) 28f + a else -8f - 0.7f * a))
            val len = if (pair == 0) 34f else 26f; val wid = if (pair == 0) 13f else 10f
            oval.set(0f, -wid / 2f, s * len, wid / 2f); if (s < 0) oval.set(s * len, -wid / 2f, 0f, wid / 2f)
            fill.shader = null; fill.color = WING; c.drawOval(oval, fill)
            line.shader = null; line.color = WING_LINE; line.strokeWidth = 1.2f; c.drawOval(oval, line)
            c.drawLine(s * 3f, 0f, s * len * 0.8f, 0f, line)
            c.restore()
        }
        c.restore()
    }

    /** Thin little bug legs with round feet. */
    override fun drawLegs(c: Canvas, rig: MonkeyRig) {
        for (m in arrayOf(rig.legL, rig.legR)) {
            c.save(); c.concat(m)
            line.shader = null; line.color = LEG; line.strokeWidth = 3.4f
            c.drawLine(0f, -2f, 0f, MonkeyRig.LEG - 9f, line)
            fill.shader = null; fill.color = LEG; c.drawCircle(0f, MonkeyRig.LEG - 8f, 3.4f, fill)
            c.restore()
        }
    }

    /** The small amber body with a cream belly (in front of the lamp). */
    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        c.save(); c.concat(rig.hips)
        // body
        tmp.reset(); tmp.moveTo(0f, -58f)
        tmp.cubicTo(12f, -58f, 19f, -40f, 19f, -22f); tmp.cubicTo(19f, -8f, 11f, -2f, 0f, -2f)
        tmp.cubicTo(-11f, -2f, -19f, -8f, -19f, -22f); tmp.cubicTo(-19f, -40f, -12f, -58f, 0f, -58f); tmp.close()
        fill.shader = bodyShaderM; c.drawPath(tmp, fill); fill.shader = null
        soft.color = AMBER_DEEP; c.drawPath(tmp, soft); soft.color = LINE
        fill.color = BELLY; oval.set(-9f, -40f, 9f, -8f); c.drawOval(oval, fill)
        c.restore()
    }

    override fun drawArms(c: Canvas, rig: MonkeyRig) {
        for ((u, f) in arrayOf(rig.armLUpper to rig.armLFore, rig.armRUpper to rig.armRFore)) {
            line.shader = null
            for (pass in 0..1) for ((m, len) in arrayOf(u to rig.upperLen * 0.7f, f to rig.foreLen * ARM_K)) {
                c.save(); c.concat(m)
                if (pass == 0) { line.color = AMBER_DEEP; line.strokeWidth = 8f + 2 * LW } else { line.color = AMBER; line.strokeWidth = 8f }
                c.drawLine(0f, 0f, 0f, len, line); c.restore()
            }
            c.save(); c.concat(f); fill.shader = null; fill.color = LEMON; c.drawCircle(0f, rig.foreLen * ARM_K + 1f, 5.5f, fill)
            soft.color = AMBER_DEEP; c.drawCircle(0f, rig.foreLen * ARM_K + 1f, 5.5f, soft); soft.color = LINE; c.restore()
        }
    }

    /** Round lemon head with two curly antennae, each tipped with a tiny light. */
    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) {
        val b = bright(p).coerceIn(0f, 1f)
        for (s in intArrayOf(-1, 1)) {
            val sw = 3f * sin(t * 2.6f + s)
            tmp.reset(); tmp.moveTo(s * 10f, -64f); tmp.cubicTo(s * 12f, -78f, s * 20f + sw, -86f, s * 26f + sw, -88f)
            line.shader = null; line.color = AMBER_DEEP; line.strokeWidth = 2.4f; c.drawPath(tmp, line)
            fill.shader = null; fill.color = GLOW; fill.alpha = (70 * (0.4f + b)).toInt().coerceIn(0, 255); c.drawCircle(s * 26f + sw, -88f, 8f, fill)
            fill.alpha = 255; fill.color = LAMP; c.drawCircle(s * 26f + sw, -88f, 4f, fill)
        }
        oval.set(-36f, -66f, 36f, 0f)
        fill.shader = headShaderM; c.drawRoundRect(oval, 34f, 32f, fill); fill.shader = null
        soft.color = Color.rgb(0xC9, 0xA9, 0x5E); c.drawRoundRect(oval, 34f, 32f, soft); soft.color = LINE
    }

    /** The shared big black eyes, plus a tiny catch-light (she's a bright little bug). */
    override fun drawEyes(c: Canvas, p: Pose) {
        super.drawEyes(c, p)
        if (p.eyesHappy > 0.5f || p.eyeOpen < 0.4f) return
        fill.shader = null; fill.color = Color.WHITE; fill.alpha = 230
        for (s in intArrayOf(-1, 1)) { if (s < 0 && p.wink > 0.5f) continue; c.drawCircle(s * 13f + p.lookX * 0.7f + 2.4f, -36f + p.lookY * 0.5f, 2.2f, fill) }
        fill.alpha = 255
    }

    override fun drawCheeks(c: Canvas, p: Pose) {
        fill.shader = null; fill.color = CHEEK
        for (s in intArrayOf(-1, 1)) { oval.set(s * 23f - 6f, -21f, s * 23f + 6f, -15.5f); c.drawOval(oval, fill) }
    }

    override fun drawMouth(c: Canvas, p: Pose) {
        val o = p.mouthOpen.coerceIn(0f, 1f)
        val y = -12f
        if (o >= 0.12f) {
            fill.shader = null; fill.color = Color.rgb(0x8A, 0x3A, 0x2A)
            oval.set(-3f - 1.5f * o, y - 1.5f, 3f + 1.5f * o, y + 1.5f + 5f * o); c.drawOval(oval, fill)
        } else {
            line.shader = null; line.color = EYE; line.strokeWidth = 1.7f
            val curve = if (p.mouthSmile < -0.4f) -2.5f else 3f
            tmp.reset(); tmp.moveTo(-3.6f, y); tmp.quadTo(0f, y + curve, 3.6f, y); c.drawPath(tmp, line)
        }
    }

    override fun drawHeadExtras(c: Canvas, p: Pose, t: Float) = Unit

    override fun drawFront(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        if (night && (wear == null || has("friends"))) friends(c, rig, t)
        if (p.dvSpell > 0.02f) heart(c, rig, p.dvSpell.coerceIn(0f, 1f), t)
    }

    /** Dark mode: three little firefly friends circling her. */
    private fun friends(c: Canvas, rig: MonkeyRig, t: Float) {
        val s = rig.scale
        pts[0] = 0f; pts[1] = -60f; rig.hips.mapPoints(pts)
        for (i in 0 until 3) {
            val ang = t * (0.9f + 0.25f * i) + i * 2.094f
            val x = pts[0] + cos(ang) * (62f + 8f * i) * s; val y = pts[1] + sin(ang) * (40f + 6f * i) * s
            dot(c, x, y, s * 0.8f, 0.55f + 0.45f * sin(t * (2f + i) + i))
        }
    }

    private fun dot(c: Canvas, x: Float, y: Float, s: Float, a: Float) {
        fill.shader = null; fill.color = GLOW
        fill.alpha = (36 * a).toInt().coerceIn(0, 255); c.drawCircle(x, y, 14f * s, fill)
        fill.alpha = (90 * a).toInt().coerceIn(0, 255); c.drawCircle(x, y, 7f * s, fill)
        fill.color = LAMP_CORE; fill.alpha = (255 * a).toInt().coerceIn(0, 255); c.drawCircle(x, y, 2.8f * s, fill)
        fill.alpha = 255
    }

    /** Heart outline point [i] of [n] (unit size, centre 0,0, y down). */
    private fun heartPt(i: Int, n: Int, out: FloatArray) {
        val th = i * 6.2832f / n
        val sn = sin(th)
        out[0] = 16f * sn * sn * sn / 17f
        out[1] = -(13f * cos(th) - 5f * cos(2 * th) - 2f * cos(3 * th) - cos(4 * th)) / 17f
    }

    /** Little lights fly in and line up into a heart above her head; it glows, then floats up and away. */
    private fun heart(c: Canvas, rig: MonkeyRig, e: Float, t: Float) {
        val s = rig.scale
        pts[0] = 0f; pts[1] = -60f; rig.hips.mapPoints(pts)
        val bx = pts[0]; val by = pts[1]
        val gather = (e / 0.45f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
        val away = ((e - 0.72f) / 0.28f).coerceIn(0f, 1f)
        val cx = bx; val cy = by - (100f + 120f * away * away) * s
        val size = 30f * s * (1f - 0.45f * away)
        val alpha = 1f - away
        val n = 16
        // the glowing heart itself, once the lights are in place
        val glow = ((e - 0.38f) / 0.12f).coerceIn(0f, 1f) * alpha
        if (glow > 0.01f) {
            tmp.reset()
            for (i in 0..40) { heartPt(i, 40, hp); val x = cx + hp[0] * size; val y = cy + hp[1] * size; if (i == 0) tmp.moveTo(x, y) else tmp.lineTo(x, y) }
            tmp.close()
            fill.shader = null; fill.color = GLOW; fill.alpha = (70 * glow * (0.8f + 0.2f * sin(t * 6f))).toInt()
            c.save(); c.translate(cx, cy); c.scale(1.25f, 1.25f); c.translate(-cx, -cy); c.drawPath(tmp, fill); c.restore()
            fill.color = HEART; fill.alpha = (210 * glow).toInt(); c.drawPath(tmp, fill)
            fill.alpha = 255
        }
        for (i in 0 until n) {
            heartPt(i, n, hp)
            val hx = cx + hp[0] * size; val hy = cy + hp[1] * size
            val ang = i * 0.3927f + 0.4f
            val sx = bx + cos(ang) * 80f * s; val sy = by + sin(ang) * 60f * s
            val x = sx + (hx - sx) * gather; val y = sy + (hy - sy) * gather
            dot(c, x, y, s * 0.7f, alpha * (0.6f + 0.4f * sin(t * 7f + i)))
        }
    }
}

/** The edge-hide peek: her lemon head on its side, antennae with little lights poking out, big eyes and a catch-light. */
object MinminiPeek : PeekFace("firefly") {
    override fun drawFace(c: Canvas, wear: com.combo.monkeycompanion.character.Wear?, s: State) {
        val tw = s.tw; val cy = s.cy
        val bob = if (s.peeking) sin(s.t * 7f) * 0.05f * tw else 0f
        for (i in 0..1) {   // antennae out of the top of her head (the head lies on its side in the tab)
            val side = if (i == 0) -1f else 1f
            stroke(MinminiRenderer.AMBER_DEEP, 0.07f * tw)
            c.drawLine(-0.55f * tw, cy + side * 0.2f * tw + bob, -0.98f * tw, cy + side * 0.42f * tw + bob, paint)
            fill(Color.argb(90, 0xFF, 0x3B, 0x30)); c.drawCircle(-1f * tw, cy + side * 0.44f * tw + bob, 0.16f * tw, paint)
            fill(MinminiRenderer.LAMP); c.drawCircle(-1f * tw, cy + side * 0.44f * tw + bob, 0.08f * tw, paint)
        }
        fill(MinminiRenderer.LEMON)
        r.set(-0.68f * tw, cy - 0.66f * tw + bob, 0.6f * tw, cy + 0.66f * tw + bob); c.drawRoundRect(r, 0.6f * tw, 0.6f * tw, paint)
        stroke(Color.rgb(0xC9, 0xA9, 0x5E), 1.2f * s.density); c.drawRoundRect(r, 0.6f * tw, 0.6f * tw, paint)
        fill(MinminiRenderer.CHEEK)
        for (i in 0..1) { val y = eyeY(s, i) + bob + (if (i == 0) -0.16f else 0.16f) * tw; c.drawCircle(0.08f * tw, y, 0.09f * tw, paint) }
        for (i in 0..1) {
            val y = eyeY(s, i) + bob
            if (s.blink) { stroke(DevilRenderer.EYE, 1.6f * s.density); c.drawLine(0.22f * tw, y, 0.38f * tw, y, paint) }
            else { fill(DevilRenderer.EYE); r.set(0.2f * tw + s.look, y - 0.09f * tw, 0.42f * tw + s.look, y + 0.09f * tw); c.drawOval(r, paint)
                fill(Color.WHITE); c.drawCircle(0.27f * tw + s.look, y - 0.04f * tw, 0.03f * tw, paint) }
        }
    }
}
