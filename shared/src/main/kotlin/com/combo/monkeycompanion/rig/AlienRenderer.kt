package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Shader
import com.combo.monkeycompanion.character.Wear
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * v10.107 Zorp (id "alien"): a cute, clumsy 3-eyed lime-green alien sitting waist-up inside a clear glass bubble dome
 * on top of a silver-and-teal retro-cute flying saucer with colorful glowing rim lights and a cyan hover ring.
 *
 * Pose slots read:
 *  - dvAura = saucer hover & rim glow intensity (higher during tractor beam / disco)
 *  - dvFire = neon disco spotlight glow (full during UFO disco; boosted automatically in [night] dark mode)
 *  - dvPortal = dizzy spiral eyes + orbiting comic stars (during clumsy spin / bumps / startled)
 *  - dvSpell = short mini tractor-beam glow right underneath the saucer belly
 * No RNG.
 */
class AlienRenderer : HumanRenderer() {
    companion object {
        val SKIN = Color.rgb(0x7E, 0xDC, 0x4E)        // bright lime green
        val SKIN_LIGHT = Color.rgb(0xB4, 0xF5, 0x7A)
        val SKIN_SHADE = Color.rgb(0x52, 0xAD, 0x2E)
        val ANTENNA_TIP = Color.rgb(0xFF, 0xE8, 0x52)
        val SAUCER_LIGHT = Color.rgb(0xD8, 0xE6, 0xF2)
        val SAUCER_MID = Color.rgb(0x98, 0xB2, 0xC8)
        val SAUCER_DARK = Color.rgb(0x5C, 0x76, 0x8E)
        val TEAL = Color.rgb(0x38, 0xD4, 0xE6)
        val CYAN = Color.rgb(0x4C, 0xF0, 0xFF)
        val MINT = Color.rgb(0x52, 0xFF, 0xA8)
        val PINK = Color.rgb(0xFF, 0x62, 0xBC)
        val YELLOW = Color.rgb(0xFF, 0xDF, 0x4A)
        val RED_KNOB = Color.rgb(0xFF, 0x4C, 0x5E)
    }

    /** Set by the host from darkMode(): lights up the neon disco saucer rim & aura at night. */
    var night = false

    override val skin = SKIN
    override val skinShade = SKIN_SHADE
    override val hair = SKIN_SHADE
    private var saucerShader: Shader? = null
    private val pt = FloatArray(2)

    override fun drawJets(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit
    private fun discoOn(): Boolean = (wear == null || has("disco")) && (night || pose.dvFire > 0.1f)

    // Zorp sits inside the UFO — no dangling human legs; instead draw the glowing hover ring + mini belly beam!
    override fun drawLegs(c: Canvas, rig: MonkeyRig) {
        val p = pose
        c.save(); c.concat(rig.hips)
        val pulse = 0.65f + 0.35f * sin(now * 5.2f)
        val glow = maxOf(p.dvAura, if (night) 0.75f else 0.45f)

        // Mini belly tractor glow when beam power is active
        if (p.dvSpell > 0.02f) {
            fill.shader = null
            fill.color = Color.argb((115 * p.dvSpell).toInt(), 0x52, 0xFF, 0xA8)
            tmp.reset()
            tmp.moveTo(-16f, 2f); tmp.lineTo(16f, 2f); tmp.lineTo(38f, 46f); tmp.lineTo(-38f, 46f); tmp.close()
            c.drawPath(tmp, fill)
        }

        // Hover rings underneath the saucer
        stroke.shader = null
        val r1 = 22f + 2.5f * pulse
        oval.set(-r1, 14f, r1, 22f)
        stroke.color = CYAN; stroke.strokeWidth = 2.4f; stroke.alpha = (195 * glow).toInt()
        c.drawOval(oval, stroke)
        oval.set(-(r1 * 0.68f), 20f, r1 * 0.68f, 26f)
        stroke.color = MINT; stroke.strokeWidth = 1.6f; stroke.alpha = (135 * glow * pulse).toInt()
        c.drawOval(oval, stroke)

        // Dark-mode / disco bottom light rays
        if (discoOn()) {
            val rayA = if (p.dvFire > 0.1f) p.dvFire else 0.55f
            val cols = intArrayOf(PINK, CYAN, YELLOW, MINT)
            for (i in 0 until 6) {
                val ang = 0.35f + i * 0.48f + 0.15f * sin(now * 4f + i)
                stroke.color = cols[(i + (now * 4f).toInt()) % cols.size]
                stroke.strokeWidth = 3.2f; stroke.alpha = (165 * rayA).toInt()
                c.drawLine(cos(ang) * 14f, 6f, cos(ang) * 44f, 6f + sin(ang) * 32f, stroke)
            }
        }
        stroke.alpha = 255
        c.restore()
    }

    // Back half of the glass dome + Zorp's little green waist/chest, neck & control panel
    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        c.save(); c.concat(rig.hips)
        // Back interior of the glass dome
        fill.shader = null
        fill.color = Color.argb(if (night) 75 else 55, 0x8E, 0xE8, 0xFF)
        oval.set(-40f, -132f, 40f, -12f)
        c.drawArc(oval, 180f, 180f, true, fill)

        // Zorp's chubby green body inside the cockpit
        fill.color = SKIN
        oval.set(-18f, -52f, 18f, -14f)
        c.drawOval(oval, fill)
        outline.strokeWidth = 2.2f; c.drawOval(oval, outline); outline.strokeWidth = OW

        // Cute lime-green neck connecting torso seamlessly up into the head
        fill.color = SKIN
        oval.set(-7.5f, -68f, 7.5f, -45f)
        c.drawRoundRect(oval, 5f, 5f, fill)
        // Soft under-chin shadow on the upper neck
        fill.color = SKIN_SHADE; fill.alpha = 115
        oval.set(-7.2f, -66f, 7.2f, -55f)
        c.drawOval(oval, fill); fill.alpha = 255
        // Crisp left & right neck outlines
        stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = 2.2f
        c.drawLine(-7.5f, -65f, -7.5f, -49f, stroke)
        c.drawLine(7.5f, -65f, 7.5f, -49f, stroke)

        // Little lighter belly patch
        fill.color = SKIN_LIGHT; fill.alpha = 140
        oval.set(-10f, -44f, 10f, -20f); c.drawOval(oval, fill)
        fill.alpha = 255

        // Cockpit dashboard rim & tiny red-knobbed joysticks
        fill.color = SAUCER_DARK
        oval.set(-28f, -28f, 28f, -10f); c.drawOval(oval, fill); c.drawOval(oval, outline)
        stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = 2.4f
        val jTilt = 3.5f * sin(now * (if (pose.dvPortal > 0.2f) 18f else 3f))
        c.drawLine(-10f, -21f, -11f + jTilt, -33f, stroke)
        c.drawLine(10f, -21f, 11f - jTilt, -33f, stroke)
        fill.color = RED_KNOB
        c.drawCircle(-11f + jTilt, -34f, 3.2f, fill); c.drawCircle(-11f + jTilt, -34f, 3.2f, outline)
        c.drawCircle(11f - jTilt, -34f, 3.2f, fill); c.drawCircle(11f - jTilt, -34f, 3.2f, outline)
        c.restore()
    }

    // Little stubby lime-green arms (can wave or hold the joysticks!)
    override fun drawArms(c: Canvas, rig: MonkeyRig) {
        val armScale = 0.72f
        for ((u, f) in arrayOf(rig.armLUpper to rig.armLFore, rig.armRUpper to rig.armRFore)) {
            stroke.shader = null
            for (pass in 0..1) {
                for ((m, len) in arrayOf(u to rig.upperLen * armScale, f to rig.foreLen * armScale)) {
                    c.save(); c.concat(m)
                    stroke.color = if (pass == 0) OUTLINE else SKIN
                    stroke.strokeWidth = if (pass == 0) 11.5f else 7.5f
                    c.drawLine(0f, 0f, 0f, len, stroke)
                    c.restore()
                }
            }
            c.save(); c.concat(f)
            fill.shader = null; fill.color = SKIN
            val hy = rig.foreLen * armScale + 1f
            c.drawCircle(0f, hy, 5.4f, fill)
            outline.strokeWidth = 2.0f; c.drawCircle(0f, hy, 5.4f, outline); outline.strokeWidth = OW
            c.restore()
        }
    }

    // Round lime-green alien head + two wiggly antennae with glowing yellow bobble tips!
    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) {
        val wag = 4f * sin(t * 5.4f) + (if (p.dvPortal > 0.2f) 7f * sin(t * 22f) else 0f)
        for (sgn in intArrayOf(-1, 1)) {
            stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = 4.6f
            tmp.reset(); tmp.moveTo(sgn * 11f, -51f); tmp.quadTo(sgn * 18f + wag * 0.4f, -64f, sgn * 23f + wag, -71f)
            c.drawPath(tmp, stroke)
            stroke.color = SKIN; stroke.strokeWidth = 2.5f; c.drawPath(tmp, stroke)
            val tx = sgn * 23f + wag; val ty = -71f
            if (night || p.dvAura > 0.6f) {
                fill.shader = null; fill.color = Color.argb(115, 0xFF, 0xE8, 0x52); c.drawCircle(tx, ty, 7.8f, fill)
            }
            fill.shader = null; fill.color = ANTENNA_TIP; c.drawCircle(tx, ty, 4.6f, fill)
            outline.strokeWidth = 1.8f; c.drawCircle(tx, ty, 4.6f, outline); outline.strokeWidth = OW
        }

        // Cute round lime-green head resting cleanly on the neck inside the glass dome
        fill.shader = null; fill.color = SKIN
        oval.set(-28f, -55f, 28f, -7f)
        c.drawOval(oval, fill)
        // Soft highlight on top-left
        fill.color = SKIN_LIGHT; fill.alpha = 150
        oval.set(-18f, -52f, 9f, -37f); c.drawOval(oval, fill); fill.alpha = 255
        outline.strokeWidth = 2.4f; oval.set(-28f, -55f, 28f, -7f); c.drawOval(oval, outline); outline.strokeWidth = OW
    }

    // THREE expressive eyes (two main + centered forehead eye!)
    override fun drawEyes(c: Canvas, p: Pose) {
        val dizzy = p.dvPortal > 0.25f
        drawAlienEye(c, -12.5f, -30f, 7.8f, p, dizzy, 0f)
        drawAlienEye(c, 12.5f, -30f, 7.8f, p, dizzy, 0.15f)
        drawAlienEye(c, 0f, -43f, 5.6f, p, dizzy, 0.35f)
    }

    override fun drawNose(c: Canvas, p: Pose) = Unit

    override fun drawCheeks(c: Canvas, p: Pose) {
        fill.shader = null; fill.color = PINK; fill.alpha = (110 + 90 * p.blush.coerceIn(0f, 1f)).toInt().coerceAtMost(220)
        oval.set(-23f, -24f, -13f, -19f); c.drawOval(oval, fill)
        oval.set(13f, -24f, 23f, -19f); c.drawOval(oval, fill)
        fill.alpha = 255
    }

    override fun drawMouth(c: Canvas, p: Pose) {
        val dizzy = p.dvPortal > 0.25f
        if (dizzy) {
            stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = 2.0f
            tmp.reset(); tmp.moveTo(-7.5f, -15.5f); tmp.quadTo(-4f, -19f, 0f, -15.5f); tmp.quadTo(4f, -12f, 7.5f, -15.5f)
            c.drawPath(tmp, stroke)
            return
        }
        val open = p.mouthOpen.coerceIn(0f, 1.3f)
        if (open > 0.16f) {
            val h = 3.5f + 5.5f * minOf(1f, open)
            fill.shader = null; fill.color = Color.rgb(0x6A, 0x1E, 0x36)
            oval.set(-7f, -18.5f, 7f, -18.5f + h * 1.4f); c.drawArc(oval, 0f, 180f, true, fill)
            fill.color = PINK
            oval.set(-4.2f, -18.5f + h * 0.75f, 4.2f, -18.5f + h * 1.35f); c.drawOval(oval, fill)
            outline.strokeWidth = 1.8f; oval.set(-7f, -18.5f, 7f, -18.5f + h * 1.4f); c.drawArc(oval, 0f, 180f, true, outline); outline.strokeWidth = OW
        } else {
            val sm = p.mouthSmile.coerceIn(-1f, 1f)
            stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = 2.2f
            tmp.reset(); tmp.moveTo(-6.5f, -16f); tmp.quadTo(0f, -16f + 5.2f * sm, 6.5f, -16f)
            c.drawPath(tmp, stroke)
        }
    }

    override fun drawHeadExtras(c: Canvas, p: Pose, t: Float) = Unit

    private fun drawAlienEye(c: Canvas, cx: Float, cy: Float, rad: Float, p: Pose, dizzy: Boolean, phaseOff: Float) {
        if (dizzy) {
            fill.shader = null; fill.color = Color.WHITE; c.drawCircle(cx, cy, rad, fill)
            outline.strokeWidth = 1.8f; c.drawCircle(cx, cy, rad, outline)
            stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = 1.5f
            tmp.reset()
            val spin = now * 10f + phaseOff * 6f
            for (step in 0..18) {
                val frac = step / 18f
                val ang = spin + frac * 3.1f * PI.toFloat()
                val rr = rad * 0.78f * frac
                val x = cx + cos(ang) * rr; val y = cy + sin(ang) * rr
                if (step == 0) tmp.moveTo(x, y) else tmp.lineTo(x, y)
            }
            c.drawPath(tmp, stroke); outline.strokeWidth = OW
            return
        }
        if (p.eyesHappy > 0.5f) {
            stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = 2.4f
            oval.set(cx - rad * 0.75f, cy - rad * 0.45f, cx + rad * 0.75f, cy + rad * 0.55f)
            c.drawArc(oval, 195f, 150f, false, stroke)
            return
        }
        val open = p.eyeOpen.coerceIn(0f, 1.5f)
        if (open < 0.12f) {
            stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = 2.2f
            c.drawLine(cx - rad * 0.7f, cy, cx + rad * 0.7f, cy, stroke)
            return
        }
        val ry = rad * minOf(1.18f, open)
        fill.shader = null; fill.color = Color.WHITE
        oval.set(cx - rad, cy - ry, cx + rad, cy + ry); c.drawOval(oval, fill)
        outline.strokeWidth = 1.8f; c.drawOval(oval, outline); outline.strokeWidth = OW

        val lx = (p.lookX * 0.35f).coerceIn(-rad * 0.35f, rad * 0.35f)
        val ly = (p.lookY * 0.35f).coerceIn(-ry * 0.35f, ry * 0.35f)
        fill.color = OUTLINE; c.drawCircle(cx + lx, cy + ly, rad * 0.58f, fill)
        fill.color = Color.WHITE; c.drawCircle(cx + lx - rad * 0.22f, cy + ly - rad * 0.22f, rad * 0.23f, fill)
        c.drawCircle(cx + lx + rad * 0.18f, cy + ly + rad * 0.18f, rad * 0.11f, fill)

        if (abs(p.browAngle) > 2f) {
            stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = 2.0f
            val tilt = p.browAngle * 0.12f * (if (cx < 0f) 1f else if (cx > 0f) -1f else 0f)
            c.drawLine(cx - rad * 0.65f, cy - ry - 2.5f - tilt, cx + rad * 0.65f, cy - ry - 2.5f + tilt, stroke)
        }
    }

    // Foreground: the clear curved glass bubble dome OVER Zorp + the silver-and-teal flying saucer + neon porthole lights!
    override fun drawFront(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        c.save(); c.concat(rig.hips)

        // Clear glass dome front tint + glossy white highlight arc + crisp outline
        fill.shader = null
        fill.color = Color.argb(if (night) 46 else 36, 0xC8, 0xF6, 0xFF)
        oval.set(-40f, -132f, 40f, -12f)
        c.drawArc(oval, 180f, 180f, false, fill)
        stroke.shader = null; stroke.color = Color.argb(200, 0xFF, 0xFF, 0xFF); stroke.strokeWidth = 3.2f
        oval.set(-33f, -124f, 33f, -20f)
        c.drawArc(oval, 200f, 52f, false, stroke)
        outline.strokeWidth = 2.4f
        oval.set(-40f, -132f, 40f, -12f)
        c.drawArc(oval, 180f, 180f, false, outline)

        // Saucer underside belly
        fill.color = SAUCER_DARK
        oval.set(-32f, -10f, 32f, 10f); c.drawOval(oval, fill); c.drawOval(oval, outline)

        // Main chunky silver-teal saucer body
        if (saucerShader == null) {
            saucerShader = LinearGradient(-52f, -24f, 52f, 4f,
                intArrayOf(SAUCER_DARK, SAUCER_LIGHT, SAUCER_MID, SAUCER_DARK),
                floatArrayOf(0f, 0.28f, 0.72f, 1f), Shader.TileMode.CLAMP)
        }
        fill.shader = saucerShader
        oval.set(-50f, -26f, 50f, 4f)
        c.drawOval(oval, fill); fill.shader = null
        outline.strokeWidth = 2.6f; c.drawOval(oval, outline)

        // Glowing cyan/teal equator stripe
        stroke.color = if (discoOn()) CYAN else TEAL
        stroke.strokeWidth = 2.4f; stroke.alpha = if (discoOn()) 245 else 190
        oval.set(-47f, -21f, 47f, 1f)
        c.drawArc(oval, 14f, 152f, false, stroke)
        stroke.alpha = 255

        // 7 colorful glowing porthole lights around the saucer rim!
        val cols = intArrayOf(PINK, CYAN, YELLOW, MINT, PINK, CYAN, YELLOW)
        val chase = (now * (if (discoOn()) 9f else 3.5f)).toInt()
        for (i in 0 until 7) {
            val frac = (i - 3f) / 3f
            val lx = frac * 39f
            val ly = -12f + (1f - frac * frac) * 8.5f
            val col = cols[(i + chase) % cols.size]
            if (discoOn() || p.dvAura > 0.65f) {
                fill.color = col; fill.alpha = 115; c.drawCircle(lx, ly, 7.2f, fill)
            }
            fill.color = col; fill.alpha = 255
            c.drawCircle(lx, ly, 4.1f, fill)
            outline.strokeWidth = 1.4f; c.drawCircle(lx, ly, 4.1f, outline)
        }

        // Orbiting comic stars around the dome when dizzy (clumsy spin / bump!)
        if (p.dvPortal > 0.25f) {
            val sa = (255 * p.dvPortal.coerceIn(0f, 1f)).toInt()
            for (i in 0 until 3) {
                val ang = now * 6.5f + i * (PI.toFloat() * 2f / 3f)
                val sx = cos(ang) * 34f
                val sy = -120f + sin(ang) * 9f
                fill.color = if (i % 2 == 0) YELLOW else CYAN; fill.alpha = sa
                oval.set(sx - 2f, sy - 6f, sx + 2f, sy + 6f); c.drawOval(oval, fill)
                oval.set(sx - 6f, sy - 2f, sx + 6f, sy + 2f); c.drawOval(oval, fill)
            }
            fill.alpha = 255
        }

        outline.strokeWidth = OW
        c.restore()
    }

    /** Poof: a flash of cyan-mint warp energy rings! */
    override fun drawPuff(c: Canvas, rig: MonkeyRig, p: Pose) {
        pt[0] = 0f; pt[1] = -60f; rig.root.mapPoints(pt)
        val cx = pt[0]; val cy = pt[1]; val s = rig.scale
        val k = p.puff.coerceIn(0f, 1f)
        val a = (230 * (1f - k * k)).toInt()
        stroke.shader = null
        stroke.color = CYAN; stroke.strokeWidth = 3.2f * s; stroke.alpha = a
        c.drawCircle(cx, cy, (14f + 56f * k) * s, stroke)
        stroke.color = MINT; stroke.strokeWidth = 2.0f * s; stroke.alpha = (a * 0.8f).toInt()
        c.drawCircle(cx, cy, (8f + 38f * k) * s, stroke)
        stroke.alpha = 255
    }
}

object AlienPeek : PeekFace("alien") {
    override val wardrobeShown = emptySet<String>()
    override fun drawFace(c: Canvas, wear: Wear?, s: State) {
        val tw = s.tw; val cy = s.cy
        val bob = if (s.peeking) sin(s.t * 4.5f) * 0.08f * tw else 0f
        // Glass dome hint
        fill(Color.argb(90, 0xB8, 0xF2, 0xFF))
        r.set(-0.56f * tw, cy - 0.62f * tw + bob, 0.56f * tw, cy + 0.52f * tw + bob); c.drawOval(r, paint)
        // Yellow antenna tip
        fill(AlienRenderer.ANTENNA_TIP)
        c.drawCircle(0.05f * tw, cy - 0.68f * tw + bob, 0.1f * tw, paint)
        // Green alien head
        fill(AlienRenderer.SKIN)
        c.drawCircle(0f, cy + bob, 0.44f * tw, paint)
        // Three glossy eyes (two main + top center)
        val rad = 0.11f * tw
        for (i in 0..1) {
            val y = eyeY(s, i) + bob
            if (s.blink) {
                fill(Color.rgb(0x1E, 0x22, 0x30))
                c.drawRect(0.08f * tw, y - 0.5f * s.density, 0.28f * tw, y + 0.5f * s.density, paint)
            } else {
                fill(Color.WHITE); c.drawCircle(0.18f * tw, y, rad, paint)
                fill(Color.rgb(0x1E, 0x22, 0x30)); c.drawCircle(0.18f * tw + s.look * 0.5f, y, rad * 0.58f, paint)
            }
        }
        val ty = cy - 0.24f * tw + bob
        if (s.blink) {
            fill(Color.rgb(0x1E, 0x22, 0x30))
            c.drawRect(-0.10f * tw, ty - 0.5f * s.density, 0.06f * tw, ty + 0.5f * s.density, paint)
        } else {
            fill(Color.WHITE); c.drawCircle(-0.02f * tw, ty, rad * 0.8f, paint)
            fill(Color.rgb(0x1E, 0x22, 0x30)); c.drawCircle(-0.02f * tw + s.look * 0.4f, ty, rad * 0.46f, paint)
        }
    }
}
