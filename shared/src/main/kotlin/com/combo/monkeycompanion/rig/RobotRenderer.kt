package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Shader
import com.combo.monkeycompanion.character.Wear
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * v10.103 Tinku-Bot (id "robot"): an ORIGINAL tiny clunky tin robot. A boxy head with a dark screen face (glowing
 * cyan emoji eyes and a pixel mouth), a springy antenna with a blinking red bulb, ear bolts, a round tin-can body with
 * rivets and a chest panel of blinking lights and a dial, pipe arms with two-prong claws, coil-spring legs and boot
 * feet. Always a bit broken: the antenna wobbles late, a bolt rattles.
 * Pose slots he reads: dvAura = eye laser glow, dvFire = rocket flames from his feet, dvClone = transform parts popping
 * out (umbrella, spring, toaster), dvPortal = collapsed into a pile of parts (0 = built, 1 = scattered),
 * dvSpell = glitch sparks. No RNG.
 */
class RobotRenderer : HumanRenderer() {
    companion object {
        val METAL = Color.rgb(0xB8, 0xC4, 0xD2)
        val METAL_LIGHT = Color.rgb(0xE4, 0xEC, 0xF4)
        val METAL_DARK = Color.rgb(0x7C, 0x8A, 0x9C)
        val ACCENT = Color.rgb(0xFF, 0x8A, 0x1E)      // orange trim
        val ACCENT_DARK = Color.rgb(0xD0, 0x62, 0x08)
        val SCREEN = Color.rgb(0x16, 0x22, 0x3A)
        val GLOW = Color.rgb(0x4C, 0xF0, 0xFF)
        val RED = Color.rgb(0xFF, 0x3A, 0x3A)
        val GREEN = Color.rgb(0x4C, 0xE0, 0x6A)
        val YELLOW = Color.rgb(0xFF, 0xD2, 0x3A)
        val BOLT = Color.rgb(0x9A, 0xA6, 0xB4)
    }
    override val skin = METAL
    override val skinShade = METAL_DARK
    override val hair = METAL
    private var bodyShader: Shader? = null
    private var headShader: Shader? = null
    private val pt = FloatArray(2)

    override fun drawJets(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit
    private fun on(id: String) = wear == null || has(id)

    /** Moves the canvas for one body part while he's collapsed into a pile (dvPortal). */
    private fun scatter(c: Canvas, rig: MonkeyRig, m: Matrix, dx: Float, dy: Float, rot: Float) {
        val a = pose.dvPortal
        if (a <= 0.001f) return
        pt[0] = 0f; pt[1] = 0f; m.mapPoints(pt)
        c.translate(dx * a * rig.scale, dy * a * rig.scale); c.rotate(rot * a, pt[0], pt[1])
    }

    override fun drawLegs(c: Canvas, rig: MonkeyRig) {
        val p = pose
        for ((i, m) in arrayOf(rig.legL, rig.legR).withIndex()) {
            val sgn = if (i == 0) -1f else 1f
            c.save(); scatter(c, rig, m, sgn * 26f, 16f, sgn * 80f)
            c.save(); c.concat(m)
            // the coil spring
            val len = MonkeyRig.LEG - 4f
            stroke.shader = null; stroke.strokeWidth = 3.2f
            tmp.reset(); tmp.moveTo(0f, 0f)
            val coils = 5
            for (k in 1..coils * 2) { val y = len * k / (coils * 2f); tmp.lineTo(if (k % 2 == 0) -5.5f else 5.5f, y) }
            tmp.lineTo(0f, len)
            stroke.color = OUTLINE; stroke.strokeWidth = 5.4f; c.drawPath(tmp, stroke)
            stroke.color = METAL_DARK; stroke.strokeWidth = 3f; c.drawPath(tmp, stroke)
            // the boot
            fill.shader = null; fill.color = ACCENT
            oval.set(-10f + sgn * 2f, len - 1f, 10f + sgn * 2f, len + 9f); c.drawRoundRect(oval, 4f, 4f, fill); c.drawRoundRect(oval, 4f, 4f, outline)
            fill.color = ACCENT_DARK; c.drawRect(-9f + sgn * 2f, len + 6f, 9f + sgn * 2f, len + 8f, fill)
            // rocket flames out of the soles
            if (p.dvFire > 0.02f) {
                val fl = p.dvFire * (0.75f + 0.25f * sin(now * 40f + i * 2f))
                fill.color = Color.argb((230 * p.dvFire).toInt(), 0xFF, 0x8A, 0x1E)
                tmp.reset(); tmp.moveTo(-7f + sgn * 2f, len + 9f); tmp.quadTo(sgn * 2f, len + 9f + 30f * fl, 7f + sgn * 2f, len + 9f); tmp.close(); c.drawPath(tmp, fill)
                fill.color = Color.argb((240 * p.dvFire).toInt(), 0xFF, 0xE0, 0x5A)
                tmp.reset(); tmp.moveTo(-4f + sgn * 2f, len + 9f); tmp.quadTo(sgn * 2f, len + 9f + 16f * fl, 4f + sgn * 2f, len + 9f); tmp.close(); c.drawPath(tmp, fill)
            }
            c.restore(); c.restore()
        }
    }

    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        val p = pose
        c.save(); scatter(c, rig, rig.hips, 4f, 26f, -24f)
        c.save(); c.concat(rig.hips)
        if (bodyShader == null) bodyShader = LinearGradient(-24f, 0f, 24f, 0f, intArrayOf(METAL_DARK, METAL_LIGHT, METAL, METAL_DARK), floatArrayOf(0f, 0.3f, 0.65f, 1f), Shader.TileMode.CLAMP)
        // neck bolt
        fill.shader = null; fill.color = METAL_DARK; c.drawRect(-6f, -62f, 6f, -54f, fill); c.drawRect(-6f, -62f, 6f, -54f, outline)
        // the tin can
        fill.shader = bodyShader; oval.set(-24f, -57f, 24f, -2f); c.drawRoundRect(oval, 14f, 14f, fill); fill.shader = null
        outline.strokeWidth = 2.4f; c.drawRoundRect(oval, 14f, 14f, outline); outline.strokeWidth = OW
        // orange bands
        fill.color = ACCENT; c.drawRect(-23.5f, -50f, 23.5f, -46.5f, fill); c.drawRect(-23.5f, -11f, 23.5f, -7.5f, fill)
        // rivets
        fill.color = BOLT
        for (k in 0..4) { val x = -18f + k * 9f; c.drawCircle(x, -53f, 1.4f, fill); c.drawCircle(x, -4.8f, 1.4f, fill) }
        // chest panel with blinking lights and a dial
        fill.color = SCREEN; oval.set(-14f, -42f, 14f, -16f); c.drawRoundRect(oval, 4f, 4f, fill); outline.strokeWidth = 1.6f; c.drawRoundRect(oval, 4f, 4f, outline)
        val blink = ((now * 3f).toInt()) % 3
        for (k in 0..2) {
            val col = intArrayOf(RED, YELLOW, GREEN)[k]
            fill.color = col; fill.alpha = if (k == blink) 255 else 90; c.drawCircle(-8f + k * 8f, -36f, 2.6f, fill)
        }
        fill.alpha = 255
        // the dial (needle twitches)
        fill.color = METAL_LIGHT; c.drawCircle(-5f, -23f, 4.5f, fill); c.drawCircle(-5f, -23f, 4.5f, outline)
        val ang = -1f + 0.5f * sin(now * 2.3f) + 0.25f * sin(now * 11f)
        stroke.shader = null; stroke.color = RED; stroke.strokeWidth = 1.2f; c.drawLine(-5f, -23f, -5f + cos(ang) * 3.6f, -23f + sin(ang) * 3.6f, stroke)
        // a grille
        stroke.color = METAL_DARK; stroke.strokeWidth = 1.4f; for (k in 0..2) c.drawLine(3f, -26f + k * 3f, 10f, -26f + k * 3f, stroke)
        outline.strokeWidth = OW
        c.restore(); c.restore()
        // transform glitch: an umbrella pops out of his head side, a spring boings out, a toaster slides out of his tummy
        if (p.dvClone > 0.02f) drawGadgets(c, rig, p.dvClone)
    }

    private fun drawGadgets(c: Canvas, rig: MonkeyRig, k: Float) {
        c.save(); c.concat(rig.hips)
        val u = ssr(0f, 0.35f, k); val s = ssr(0.2f, 0.55f, k); val tt = ssr(0.4f, 0.75f, k)
        // umbrella (left shoulder)
        if (u > 0f) {
            c.save(); c.translate(-22f, -56f); c.rotate(-30f * u)
            stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = 1.8f; c.drawLine(0f, 0f, 0f, -34f * u, stroke)
            fill.shader = null; fill.color = RED
            oval.set(-20f * u, -48f * u, 20f * u, -22f * u); c.drawArc(oval, 180f, 180f, true, fill); outline.strokeWidth = 1.6f; c.drawArc(oval, 180f, 180f, true, outline)
            fill.color = Color.WHITE; oval.set(-7f * u, -48f * u, 7f * u, -22f * u); c.drawArc(oval, 180f, 180f, true, fill)
            outline.strokeWidth = OW; c.restore()
        }
        // spring with a boxing glove (right side)
        if (s > 0f) {
            val L = 34f * s + 3f * sin(now * 30f) * s
            stroke.shader = null; stroke.color = METAL_DARK; stroke.strokeWidth = 2f
            tmp.reset(); tmp.moveTo(22f, -30f)
            for (q in 1..8) tmp.lineTo(22f + L * q / 8f, -30f + if (q % 2 == 0) -4f else 4f)
            c.drawPath(tmp, stroke)
            fill.shader = null; fill.color = RED; c.drawCircle(24f + L, -30f, 7f * s, fill); c.drawCircle(24f + L, -30f, 7f * s, outline)
        }
        // toaster out of the tummy, toast popping up
        if (tt > 0f) {
            c.save(); c.translate(0f, -18f + 22f * tt)
            fill.shader = null; fill.color = METAL_LIGHT; oval.set(-12f, -8f, 12f, 8f); c.drawRoundRect(oval, 3f, 3f, fill); c.drawRoundRect(oval, 3f, 3f, outline)
            val toast = 14f * ssr(0.6f, 0.8f, k)
            fill.color = Color.rgb(0xE0, 0xA8, 0x5A); oval.set(-6f, -10f - toast, 6f, -4f - toast); c.drawRoundRect(oval, 2f, 2f, fill); c.drawRoundRect(oval, 2f, 2f, outline)
            c.restore()
        }
        c.restore()
    }

    private fun ssr(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }

    override fun drawArms(c: Canvas, rig: MonkeyRig) {
        for ((i, pair) in arrayOf(rig.armLUpper to rig.armLFore, rig.armRUpper to rig.armRFore).withIndex()) {
            val sgn = if (i == 0) -1f else 1f
            c.save(); scatter(c, rig, pair.first, sgn * 38f, 30f, sgn * 120f)
            limb(c, pair.first, rig.upperLen, 7f, METAL_DARK, true); limb(c, pair.second, rig.foreLen, 7f, METAL_DARK, true)
            limb(c, pair.first, rig.upperLen, 7f, METAL, false); limb(c, pair.second, rig.foreLen, 7f, METAL, false)
            blob(c, pair.second, 0f, 0f, 4.5f, 4.5f, ACCENT)   // elbow joint
            // the claw
            c.save(); c.concat(pair.second)
            val L = rig.foreLen
            val open = 18f + 10f * sin(now * 3f + i)
            stroke.shader = null
            for (s in intArrayOf(-1, 1)) {
                c.save(); c.translate(0f, L); c.rotate(s * open)
                stroke.color = OUTLINE; stroke.strokeWidth = 5f; c.drawLine(0f, 0f, 0f, 8f, stroke)
                stroke.color = METAL_DARK; stroke.strokeWidth = 3f; c.drawLine(0f, 0f, 0f, 8f, stroke)
                c.restore()
            }
            fill.shader = null; fill.color = METAL_LIGHT; c.drawCircle(0f, L, 3.5f, fill); c.drawCircle(0f, L, 3.5f, outline)
            c.restore(); c.restore()
        }
        val p = pose
        if (p.dvSpell > 0.02f) {   // glitch sparks round his body
            pt[0] = 0f; pt[1] = -30f; rig.hips.mapPoints(pt)
            for (k in 0 until 6) {
                val a = now * 9f + k * 1.05f
                val r = (26f + 10f * sin(now * 13f + k)) * rig.scale
                val x = pt[0] + cos(a) * r; val y = pt[1] + sin(a) * r
                stroke.shader = null; stroke.color = if (k % 2 == 0) YELLOW else GLOW; stroke.alpha = (255 * p.dvSpell).toInt(); stroke.strokeWidth = 2f * rig.scale
                c.drawLine(x, y, x + 4f * rig.scale, y - 5f * rig.scale, stroke); c.drawLine(x + 4f * rig.scale, y - 5f * rig.scale, x + 1f * rig.scale, y - 8f * rig.scale, stroke)
            }
            stroke.alpha = 255
        }
    }

    /** A boxy tin head with a screen face, ear bolts and a springy antenna. */
    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) {
        // antenna (lags behind)
        val sway = 10f * sin(t * 3.1f) + (anim?.appendageAngle(com.combo.monkeycompanion.engine.anim.Appendage.HAIR) ?: 0f) * 0.6f
        c.save(); c.translate(0f, -70f); c.rotate(sway)
        stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = 4.4f; c.drawLine(0f, 0f, 0f, -16f, stroke)
        stroke.color = METAL_DARK; stroke.strokeWidth = 2.4f; c.drawLine(0f, 0f, 0f, -16f, stroke)
        val on = ((t * 1.6f) % 1f) < 0.55f
        fill.shader = null
        if (on) { fill.color = Color.argb(90, 0xFF, 0x3A, 0x3A); c.drawCircle(0f, -20f, 9f, fill) }
        fill.color = if (on) RED else Color.rgb(0x90, 0x22, 0x22); c.drawCircle(0f, -20f, 5f, fill); c.drawCircle(0f, -20f, 5f, outline)
        fill.color = Color.argb(200, 255, 255, 255); c.drawCircle(-1.6f, -21.6f, 1.4f, fill)
        c.restore()
        // ear bolts
        for (s in intArrayOf(-1, 1)) {
            fill.shader = null; fill.color = ACCENT; oval.set(s * 34f - 6f, -46f, s * 34f + 6f, -24f)
            c.drawRoundRect(oval, 4f, 4f, fill); c.drawRoundRect(oval, 4f, 4f, outline)
            fill.color = METAL_LIGHT; c.drawCircle(s * 37f, -35f, 3f, fill); c.drawCircle(s * 37f, -35f, 3f, outline)
        }
        // the head box
        if (headShader == null) headShader = LinearGradient(0f, -72f, 0f, -2f, intArrayOf(METAL_LIGHT, METAL, METAL_DARK), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        fill.shader = headShader; oval.set(-34f, -72f, 34f, -2f); c.drawRoundRect(oval, 16f, 16f, fill); fill.shader = null
        outline.strokeWidth = 2.4f; c.drawRoundRect(oval, 16f, 16f, outline)
        // the screen
        fill.color = SCREEN; oval.set(-27f, -62f, 27f, -12f); c.drawRoundRect(oval, 10f, 10f, fill)
        outline.strokeWidth = 1.8f; c.drawRoundRect(oval, 10f, 10f, outline); outline.strokeWidth = OW
        // a glare on the glass
        fill.color = Color.argb(46, 255, 255, 255); tmp.reset(); tmp.moveTo(-22f, -58f); tmp.lineTo(-8f, -58f); tmp.lineTo(-20f, -40f); tmp.lineTo(-24f, -44f); tmp.close(); c.drawPath(tmp, fill)
        // forehead rivets
        fill.color = BOLT; for (k in -1..1) c.drawCircle(k * 12f, -67f, 1.5f, fill)
    }

    override fun drawEyes(c: Canvas, p: Pose) {
        val glowA = (60 + 140 * p.dvAura).toInt()
        val col = if (p.dvAura > 0.3f) RED else GLOW
        for (s in intArrayOf(-1, 1)) {
            val ex = s * 11f + p.lookX * 0.9f; val ey = -40f + p.lookY * 0.7f
            fill.shader = null; stroke.shader = null
            if (p.eyesHappy > 0.5f || (s < 0 && p.wink > 0.5f)) {
                stroke.color = col; stroke.strokeWidth = 3.2f
                tmp.reset(); tmp.moveTo(ex - 6f, ey + 2f); tmp.lineTo(ex, ey - 4f); tmp.lineTo(ex + 6f, ey + 2f); c.drawPath(tmp, stroke); continue
            }
            val hh = 13f * p.eyeOpen.coerceIn(0.05f, 1.3f)
            if (hh < 2.5f) { stroke.color = col; stroke.strokeWidth = 3f; c.drawLine(ex - 6f, ey, ex + 6f, ey, stroke); continue }
            fill.color = col; fill.alpha = glowA; oval.set(ex - 9f, ey - hh / 2f - 3f, ex + 9f, ey + hh / 2f + 3f); c.drawRoundRect(oval, 6f, 6f, fill)
            fill.alpha = 255; oval.set(ex - 5.5f, ey - hh / 2f, ex + 5.5f, ey + hh / 2f); c.drawRoundRect(oval, 4f, 4f, fill)
            fill.color = Color.WHITE; c.drawRect(ex - 3.5f, ey - hh / 2f + 1.5f, ex - 1f, ey - hh / 2f + 4.5f, fill)
        }
    }

    override fun drawBrows(c: Canvas, p: Pose) {
        if (p.browAngle < 4f || p.eyesHappy > 0.5f) return   // pixel brows only when cross
        for (s in intArrayOf(-1, 1)) {
            stroke.shader = null; stroke.color = GLOW; stroke.strokeWidth = 2.6f
            c.save(); c.translate(s * 11f, -53f); c.rotate(-s * p.browAngle); c.drawLine(-5f, 0f, 5f, 0f, stroke); c.restore()
        }
    }

    override fun drawNose(c: Canvas, p: Pose) = Unit

    override fun drawMouth(c: Canvas, p: Pose) {
        val mx = p.lookX * 0.6f
        stroke.shader = null; fill.shader = null
        val col = if (p.dvAura > 0.3f) RED else GLOW
        val o = p.mouthOpen.coerceIn(0f, 1.2f)
        if (o > 0.12f) {
            fill.color = col; oval.set(mx - 6f, -24f, mx + 6f, -24f + 9f * o); c.drawRoundRect(oval, 2f, 2f, fill)
            fill.color = SCREEN; oval.set(mx - 4f, -22f, mx + 4f, -22f + 6f * o); c.drawRect(oval, fill)
            return
        }
        // a pixel smile: five little blocks
        val sm = p.mouthSmile.coerceIn(-1f, 1f)
        fill.color = col
        for (k in -2..2) {
            val y = -21f + (if (abs(k) == 2) -2.5f * sm else if (abs(k) == 1) -0.8f * sm else 0f)
            c.drawRect(mx + k * 3.4f - 1.5f, y - 1.5f, mx + k * 3.4f + 1.5f, y + 1.5f, fill)
        }
    }

    override fun drawCheeks(c: Canvas, p: Pose) {
        fill.shader = null; fill.color = Color.rgb(0xFF, 0x6A, 0xA8); fill.alpha = 150
        for (s in intArrayOf(-1, 1)) for (k in 0..1) c.drawRect(s * 20f - 3f + k * 3.5f, -30f, s * 20f - 1f + k * 3.5f, -28f, fill)
        fill.alpha = 255
    }

    /** His eye laser: a short red beam from the eyes while scanning (the full sweep is RobotFx). */
    override fun drawFront(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        if (p.dvAura < 0.3f) return
        c.save(); c.concat(rig.head)
        val a = ((p.dvAura - 0.3f) / 0.7f).coerceIn(0f, 1f)
        for (s in intArrayOf(-1, 1)) {
            fill.shader = null; fill.color = Color.argb((90 * a).toInt(), 0xFF, 0x3A, 0x3A)
            tmp.reset(); tmp.moveTo(s * 11f - 3f, -40f); tmp.lineTo(s * 11f + 3f, -40f); tmp.lineTo(s * 11f + 8f, -40f + 34f); tmp.lineTo(s * 11f - 8f, -40f + 34f); tmp.close()
            c.drawPath(tmp, fill)
        }
        c.restore()
    }

    /** Poof: a puff of grey exhaust smoke with bolts. */
    override fun drawPuff(c: Canvas, rig: MonkeyRig, p: Pose) {
        pt[0] = 0f; pt[1] = -75f; rig.root.mapPoints(pt)
        val cx = pt[0]; val cy = pt[1]; val s = rig.scale
        val k = p.puff.coerceIn(0f, 1f)
        val a = (235 * (1f - k * k)).toInt()
        fill.shader = null
        for (i in 0 until 9) {
            val ang = i * 0.698f + 0.3f
            val d = (14f + 58f * k) * s
            val r = (28f + 12f * sin(i * 1.7f)) * s * (1f - 0.35f * k)
            fill.color = if (i % 2 == 0) Color.rgb(0xC8, 0xCC, 0xD4) else Color.rgb(0xE4, 0xE6, 0xEA); fill.alpha = a
            c.drawCircle(cx + cos(ang) * d, cy + sin(ang) * d * 0.8f, r, fill)
        }
        fill.alpha = 255
    }
}

object RobotPeek : PeekFace("robot") {
    override val wardrobeShown = emptySet<String>()
    override fun drawFace(c: Canvas, wear: Wear?, s: State) {
        val tw = s.tw; val cy = s.cy
        val bob = if (s.peeking) sin(s.t * 5f) * 0.08f * tw else 0f
        fill(RobotRenderer.METAL); r.set(-0.5f * tw, cy - 0.5f * tw + bob, 0.5f * tw, cy + 0.5f * tw + bob); c.drawRoundRect(r, 0.2f * tw, 0.2f * tw, paint)
        fill(RobotRenderer.SCREEN); r.set(-0.38f * tw, cy - 0.36f * tw + bob, 0.42f * tw, cy + 0.36f * tw + bob); c.drawRoundRect(r, 0.12f * tw, 0.12f * tw, paint)
        fill(RobotRenderer.RED); c.drawCircle(0f, cy - 0.68f * tw + bob, 0.08f * tw, paint)
        for (i in 0..1) {
            val y = eyeY(s, i) + bob
            fill(RobotRenderer.GLOW); r.set(0.16f * tw + s.look * 0.5f, y - (if (s.blink) 0.02f else 0.1f) * tw, 0.28f * tw + s.look * 0.5f, y + (if (s.blink) 0.02f else 0.1f) * tw)
            c.drawRoundRect(r, 0.04f * tw, 0.04f * tw, paint)
        }
    }
}
