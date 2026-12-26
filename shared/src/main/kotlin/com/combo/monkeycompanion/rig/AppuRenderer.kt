package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.combo.monkeycompanion.character.Wear
import com.combo.monkeycompanion.rig.MonkeyRig.Companion.HEAD_CY
import com.combo.monkeycompanion.rig.MonkeyRig.Companion.LEG
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * v10.109 Astro Appu (id "astro"): an ORIGINAL chibi kid astronaut, not based on any comic, cartoon or film character
 * and with no real space-agency logos. A puffy white suit with soft grey shading, teal knee and elbow pads, teal gloves
 * and boots, an orange chest panel with three round buttons, a round star patch, a teal collar ring, a round glass
 * bubble helmet (with a shine and a little antenna with a blinking light) over a round boy face with a short black tuft,
 * and a grey backpack with two air nozzles.
 *
 * Pose slots he reads (Appu.adapt sets each one every frame): zgPuff = soft white air puffs from the backpack nozzles,
 * zgFlag = the little star flag (0.5 in his left hand, 1 planted on the floor beside him, waving), zgBubble = the
 * zero-gravity bubble round him, dvSmoke = a puff of moon dust at his feet. All motion is a pure function of time.
 */
class AppuRenderer : V1014BodyRenderer() {
    companion object {
        val SUIT = Color.rgb(0xF6, 0xF7, 0xFB)
        val SUIT_SHADE = Color.rgb(0xC9, 0xCE, 0xDC)
        val TEAL = Color.rgb(0x1E, 0xB0, 0xB0)
        val TEAL_DARK = Color.rgb(0x12, 0x7C, 0x80)
        val ORANGE = Color.rgb(0xFF, 0x8A, 0x2A)
        val ORANGE_DARK = Color.rgb(0xD0, 0x62, 0x10)
        val PACK = Color.rgb(0x9A, 0xA2, 0xB4)
        val PACK_DARK = Color.rgb(0x6C, 0x74, 0x88)
        val GLASS = Color.argb(24, 0xB8, 0xE4, 0xFF)
        val GLASS_RIM = Color.rgb(0xD8, 0xDE, 0xEA)
        val STAR = Color.rgb(0xFF, 0xD2, 0x3A)
        val SKIN = Color.rgb(0xCC, 0x8E, 0x62)
        val SKIN_SHADE = Color.rgb(0xA0, 0x66, 0x42)
        val SKIN_LIGHT = Color.rgb(0xE8, 0xB4, 0x8A)
        val HAIR = Color.rgb(0x1C, 0x12, 0x14)
        val HAIR_SHINE = Color.rgb(0x50, 0x3C, 0x46)
        val IRIS = Color.rgb(0x5A, 0x34, 0x1C)
        val PUFF = Color.rgb(0xFF, 0xFF, 0xFF)
        val DUST = Color.rgb(0xD8, 0xD2, 0xC4)
        val BUBBLE = Color.rgb(0x9E, 0xD8, 0xFF)
        val FLAG = Color.rgb(0x1E, 0xB0, 0xB0)
        /** The helmet glass: centre and radius in head space. */
        const val HELM_R = 43f
        const val HELM_CY = -37f
    }
    override val skin = SKIN
    override val skinShade = SKIN_SHADE
    override val hair = HAIR
    override val glintEye: FloatArray? = null   // his own eyes carry two catch-lights
    override val headScale: Float = 1.14f
    override val headDrop: Float = 4f
    private val BOX = floatArrayOf(-52f, -96f, 52f, 6f)
    override val faceBox: FloatArray get() = BOX
    override val angerFlush: Boolean get() = false
    /** His somersaults turn about the middle of his body (with the big helmet), so he stays inside his window. */
    override val flipPivotY: Float get() = -70f
    /** v10.109.1 his new face (the same chibi shape as the girls': round cheeks, a soft small chin). */
    private val faceOval = Path().apply {
        moveTo(0f, -64f)
        cubicTo(18f, -64f, 28f, -52f, 28f, -37f)
        cubicTo(28f, -22f, 17f, -10f, 0f, -8f)
        cubicTo(-17f, -10f, -28f, -22f, -28f, -37f)
        cubicTo(-28f, -52f, -18f, -64f, 0f, -64f)
        close()
    }
    private val faceShader = RadialGradient(-6f, -44f, 40f, intArrayOf(SKIN_LIGHT, SKIN, SKIN_SHADE), floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP)
    /** Messy boy hair: a round top and a spiky fringe falling over his forehead, short at the sides. */
    private val hairTop = Path().apply {
        moveTo(-29f, -36f)
        cubicTo(-33f, -60f, -18f, -72f, 0f, -72f)
        cubicTo(18f, -72f, 33f, -60f, 29f, -36f)
        quadTo(27f, -44f, 24f, -47f)
        lineTo(22f, -41f); lineTo(17f, -50f)          // fringe spikes, swept to his right
        lineTo(13f, -43f); lineTo(8f, -52f)
        lineTo(3f, -44f); lineTo(-3f, -53f)
        lineTo(-8f, -45f); lineTo(-14f, -52f)
        lineTo(-18f, -45f); lineTo(-23f, -48f)
        quadTo(-27f, -44f, -29f, -36f); close()
    }
    /** The little cowlick that sways in zero gravity. */
    private val curl = Path()

    override fun drawJets(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit

    /** A tiny ringed planet that orbits him slowly while he floats (behind him on the far half of the loop). */
    private fun buddy(c: Canvas, rig: MonkeyRig, t: Float, far: Boolean) {
        if (pose.zgBubble > 0.3f || pose.fade < 0.5f) return
        val a = t * 0.9f
        val isFar = sin(a) < 0f
        if (isFar != far) return
        pts[0] = 0f; pts[1] = -70f; rig.root.mapPoints(pts)
        val s = rig.scale
        val x = pts[0] + cos(a) * 62f * s; val y = pts[1] + sin(a) * 14f * s - 30f * s
        val r = (5.2f + 1.2f * sin(a)) * s
        fill.shader = null; fill.color = Color.rgb(0x8A, 0x7A, 0xFF); c.drawCircle(x, y, r, fill)
        fill.color = Color.argb(110, 255, 255, 255); c.drawCircle(x - r * 0.35f, y - r * 0.35f, r * 0.35f, fill)
        stroke.shader = null; stroke.color = Color.rgb(0xFF, 0xD8, 0x8A); stroke.strokeWidth = 1.4f * s
        oval.set(x - r * 1.7f, y - r * 0.45f, x + r * 1.7f, y + r * 0.45f); c.drawOval(oval, stroke)
    }

    override fun drawBehind(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        buddy(c, rig, t, true)
        if (p.zgBubble > 0.02f) bubble(c, rig, p.zgBubble.coerceIn(0f, 1f), t, true)
        if (p.zgFlag > 0.75f) plantedFlag(c, rig, t)
        pushBody(c, rig, p)
        if (on("backpack")) backpack(c, rig, p, t)
    }

    /** The grey backpack behind his shoulders, two nozzles at the bottom puffing soft white air (never fire). */
    private fun backpack(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        c.save(); c.concat(rig.hips)
        fill.shader = null; fill.color = PACK
        oval.set(-27f, -58f, 27f, -14f); c.drawRoundRect(oval, 9f, 9f, fill); c.drawRoundRect(oval, 9f, 9f, outline)
        fill.color = PACK_DARK
        for (s in floatArrayOf(-1f, 1f)) {
            oval.set(s * 17f - 5f, -16f, s * 17f + 5f, -8f); c.drawRect(oval, fill); outline.strokeWidth = 1.5f; c.drawRect(oval, outline); outline.strokeWidth = OW
        }
        val e = p.zgPuff.coerceIn(0f, 1f)
        if (e > 0.02f) {
            for (s in floatArrayOf(-1f, 1f)) for (k in 0 until 4) {
                val ph = ((t * 2.2f + k * 0.25f) % 1f)
                val x = s * (17f + 6f * ph) + 3f * sin(t * 5f + k)
                val y = -6f + 30f * ph
                fill.color = PUFF; fill.alpha = (210 * e * (1f - ph)).toInt()
                c.drawCircle(x, y, 4f + 9f * ph, fill)
            }
            fill.alpha = 255
        }
        c.restore()
    }

    override fun drawLegs(c: Canvas, rig: MonkeyRig) {
        limb(c, rig.legL, LEG, 14f, SUIT, true); limb(c, rig.legR, LEG, 14f, SUIT, true)
        limb(c, rig.legL, LEG, 14f, SUIT, false); limb(c, rig.legR, LEG, 14f, SUIT, false)
        for ((i, m) in arrayOf(rig.legL, rig.legR).withIndex()) {
            val s = if (i == 0) -1f else 1f
            c.save(); c.concat(m)
            stroke.shader = null; stroke.color = SUIT_SHADE; stroke.strokeWidth = 1.4f
            c.drawLine(-6.5f, LEG * 0.25f, 6.5f, LEG * 0.25f, stroke)
            fill.shader = null; fill.color = TEAL; oval.set(-6f, LEG * 0.42f, 6f, LEG * 0.62f); c.drawRoundRect(oval, 3f, 3f, fill)   // knee pad
            outline.strokeWidth = 1.4f; c.drawRoundRect(oval, 3f, 3f, outline)
            // chunky boot
            fill.color = TEAL_DARK
            tmp.reset(); tmp.moveTo(-7.5f, LEG - 3f); tmp.lineTo(7.5f, LEG - 3f); tmp.lineTo(8f, LEG + 3f)
            tmp.quadTo(s * 13f, LEG + 4f, s * 12f, LEG + 8f); tmp.lineTo(-s * 8f, LEG + 8f); tmp.quadTo(-s * 9f, LEG + 2f, -7.5f, LEG - 3f); tmp.close()
            c.drawPath(tmp, fill); c.drawPath(tmp, outline)
            fill.color = SUIT_SHADE; c.drawRect(-s * 7.5f, LEG + 6f, s * 11.5f, LEG + 8f, fill)
            outline.strokeWidth = OW
            c.restore()
        }
    }

    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        c.save(); c.concat(rig.hips)
        c.save(); c.scale(1.08f, 1f)
        fill.shader = RadialGradient(-6f, -36f, 34f, intArrayOf(Color.WHITE, SUIT, SUIT_SHADE), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
        c.drawPath(suit, fill); fill.shader = null
        c.drawPath(suit, outline)
        c.restore()
        // orange chest panel with three buttons
        fill.color = ORANGE; oval.set(-11f, -40f, 11f, -22f); c.drawRoundRect(oval, 4f, 4f, fill)
        outline.strokeWidth = 1.5f; c.drawRoundRect(oval, 4f, 4f, outline)
        val blink = if ((now * 1.5f) % 1f < 0.5f) 1f else 0.55f
        for ((i, col) in intArrayOf(Color.rgb(0xFF, 0x40, 0x50), Color.rgb(0x50, 0xE0, 0x70), Color.rgb(0x40, 0xA8, 0xFF)).withIndex()) {
            fill.color = col; fill.alpha = if (i == 1) (255 * blink).toInt() else 255; c.drawCircle(-6f + i * 6f, -31f, 2.4f, fill)
        }
        fill.alpha = 255
        // a belt line and the star patch
        stroke.shader = null; stroke.color = SUIT_SHADE; stroke.strokeWidth = 2f; c.drawLine(-22f, -6f, 22f, -6f, stroke)
        // soft quilted seams, the backpack straps over his shoulders and a little yellow name tag
        stroke.strokeWidth = 1.2f
        tmp.reset(); tmp.moveTo(-19f, -18f); tmp.quadTo(0f, -14f, 19f, -18f); c.drawPath(tmp, stroke)
        if (on("backpack")) for (s in floatArrayOf(-1f, 1f)) {
            fill.color = PACK; tmp.reset(); tmp.moveTo(s * 13f, -58f); tmp.lineTo(s * 19f, -57f); tmp.lineTo(s * 21f, -14f); tmp.lineTo(s * 16f, -14f); tmp.close()
            c.drawPath(tmp, fill); outline.strokeWidth = 1.2f; c.drawPath(tmp, outline)
            fill.color = PACK_DARK; oval.set(s * 18.5f - 3f, -30f, s * 18.5f + 3f, -25f); c.drawRoundRect(oval, 1.5f, 1.5f, fill)
        }
        outline.strokeWidth = OW
        if (on("patch")) {
            fill.color = TEAL_DARK; c.drawCircle(-15f, -46f, 5.6f, fill); c.drawCircle(-15f, -46f, 5.6f, outline)
            star(c, -15f, -46f, 4.2f, STAR, 255)
        }
        outline.strokeWidth = OW
        c.restore()
    }

    override fun drawArms(c: Canvas, rig: MonkeyRig) {
        for (pass in arrayOf(true, false)) {
            limb(c, rig.armLUpper, rig.upperLen, 12f, SUIT, pass); limb(c, rig.armLFore, rig.foreLen, 11f, SUIT, pass)
            limb(c, rig.armRUpper, rig.upperLen, 12f, SUIT, pass); limb(c, rig.armRFore, rig.foreLen, 11f, SUIT, pass)
        }
        for (m in arrayOf(rig.armLUpper, rig.armRUpper)) {
            c.save(); c.concat(m); stroke.shader = null; stroke.color = ORANGE; stroke.strokeWidth = 2.6f; c.drawLine(-5.8f, rig.upperLen * 0.35f, 5.8f, rig.upperLen * 0.35f, stroke); c.restore()
            blob(c, m, 0f, rig.upperLen, 6.4f, 4.6f, TEAL)   // elbow pads
        }
        for (m in arrayOf(rig.armLFore, rig.armRFore)) {
            c.save(); c.concat(m)
            stroke.shader = null; stroke.color = SUIT_SHADE; stroke.strokeWidth = 1.2f; c.drawLine(-5.5f, rig.foreLen * 0.5f, 5.5f, rig.foreLen * 0.5f, stroke)
            c.restore()
            blob(c, m, 0f, rig.foreLen + 3f, 7.4f, 7.2f, TEAL)   // glove
            blob(c, m, -5f, rig.foreLen + 1f, 2.8f, 2.4f, TEAL)   // thumb
        }
        if (pose.zgFlag in 0.25f..0.75f) handFlag(c, rig, now)
    }

    // ------------------------------------------------------------------ head

    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) {
        // the inside of the helmet glass, a touch darker, behind his head
        if (on("helmet")) { fill.shader = null; fill.color = Color.argb(70, 0xA8, 0xC8, 0xF0); c.drawCircle(0f, HELM_CY, HELM_R, fill) }
        // neck and ears
        fill.shader = null; fill.color = SKIN_SHADE; oval.set(-5.4f, -14f, 5.4f, 4f); c.drawRoundRect(oval, 4f, 4f, fill)
        for (s in intArrayOf(-1, 1)) {
            fill.color = SKIN; oval.set(s * 27.5f - 4.2f, -42f, s * 27.5f + 4.2f, -31f); c.drawOval(oval, fill)
            outline.strokeWidth = 1.4f; c.drawOval(oval, outline); outline.strokeWidth = OW
            fill.color = SKIN_SHADE; c.drawCircle(s * 27.8f, -36.5f, 1.6f, fill)
        }
        // the face
        fill.shader = faceShader; c.drawPath(faceOval, fill); fill.shader = null
        outline.strokeWidth = 2f; c.drawPath(faceOval, outline); outline.strokeWidth = OW
        // hair, a shine streak and the cowlick
        fill.color = HAIR; c.drawPath(hairTop, fill); outline.strokeWidth = 1.6f; c.drawPath(hairTop, outline); outline.strokeWidth = OW
        stroke.shader = null; stroke.color = HAIR_SHINE; stroke.strokeWidth = 1.8f
        tmp.reset(); tmp.moveTo(-15f, -64f); tmp.quadTo(-2f, -69f, 12f, -64f); c.drawPath(tmp, stroke)
        val bob = 1.8f * sin(t * 2.3f)
        curl.reset(); curl.moveTo(-1f, -71f); curl.quadTo(0f + bob, -80f, 7f + bob, -78f)
        stroke.color = HAIR; stroke.strokeWidth = 3f; c.drawPath(curl, stroke)
    }

    /** Big sparkly eyes like the girls' (no lashes): a thick upper lid line, brown irises, two catch-lights. */
    override fun drawEyes(c: Canvas, p: Pose) {
        for (s in intArrayOf(-1, 1)) {
            val ex = s * 10.8f + p.lookX * 0.8f; val ey = -33.5f + p.lookY * 0.8f
            if (p.eyesHappy > 0.5f || (s < 0 && p.wink > 0.5f)) {
                stroke.shader = null; stroke.color = Color.rgb(0x22, 0x14, 0x10); stroke.strokeWidth = 2.5f
                tmp.reset(); tmp.moveTo(ex - 6.2f, ey + 1.5f); tmp.quadTo(ex, ey - 5.5f, ex + 6.2f, ey + 1.5f); c.drawPath(tmp, stroke); continue
            }
            val open = p.eyeOpen
            val ry = 8f * open
            if (ry < 1.4f) { stroke.color = Color.rgb(0x22, 0x14, 0x10); stroke.strokeWidth = 2.3f; tmp.reset(); tmp.moveTo(ex - 6f, ey); tmp.quadTo(ex, ey + 2.5f, ex + 6f, ey); c.drawPath(tmp, stroke); continue }
            val rx = 6.4f * (if (open > 1f) 1f + (open - 1f) * 0.5f else 1f)
            fill.shader = null; fill.color = Color.WHITE; oval.set(ex - rx, ey - ry, ex + rx, ey + ry); c.drawOval(oval, fill)
            val ir = rx * 0.84f
            fill.color = IRIS; oval.set(ex - ir, ey - ry * 0.84f, ex + ir, ey + ry * 0.94f); c.drawOval(oval, fill)
            fill.color = Color.rgb(0x9A, 0x62, 0x34); fill.alpha = 150
            oval.set(ex - ir * 0.72f, ey + ry * 0.08f, ex + ir * 0.72f, ey + ry * 0.86f); c.drawOval(oval, fill); fill.alpha = 255
            fill.color = Color.rgb(0x10, 0x08, 0x06); c.drawCircle(ex, ey + 0.5f, ir * 0.46f, fill)
            fill.color = Color.WHITE
            c.drawCircle(ex + 2f, ey - ry * 0.38f, 2.3f, fill); c.drawCircle(ex - 1.9f, ey + ry * 0.42f, 1.05f, fill)
            stroke.shader = null; stroke.color = Color.rgb(0x22, 0x14, 0x10); stroke.strokeWidth = 2.4f
            oval.set(ex - rx - 0.4f, ey - ry - 0.4f, ex + rx + 0.4f, ey + ry + 0.4f); c.drawArc(oval, 200f, 140f, false, stroke)
        }
    }
    override fun drawBrows(c: Canvas, p: Pose) {
        stroke.shader = null; stroke.color = HAIR; stroke.strokeWidth = 2.4f
        for (s in intArrayOf(-1, 1)) {
            c.save(); c.translate(s * 10.8f + p.lookX * 0.6f, -44.5f + p.browY * 0.7f); c.rotate(-s * p.browAngle * 0.8f)
            tmp.reset(); tmp.moveTo(-4.4f, 0.8f); tmp.quadTo(0f, -1.6f, 4.4f, 0.4f); c.drawPath(tmp, stroke); c.restore()
        }
    }
    override fun drawMouth(c: Canvas, p: Pose) = cuteGirlMouth(c, p)
    override fun drawNose(c: Canvas, p: Pose) = cuteGirlNose(c, p, SKIN_SHADE)


    override fun drawCheeks(c: Canvas, p: Pose) = cuteGirlCheeks(c, p)

    override fun drawHeadExtras(c: Canvas, p: Pose, t: Float) {
        if (!on("helmet")) return
        // the glass bubble, its shine, the rim and the collar, and the antenna light
        fill.shader = null; fill.color = GLASS; c.drawCircle(0f, HELM_CY, HELM_R, fill)
        stroke.shader = null; stroke.color = Color.WHITE; stroke.alpha = 200; stroke.strokeWidth = 4f
        oval.set(-HELM_R + 7f, HELM_CY - HELM_R + 7f, HELM_R - 7f, HELM_CY + HELM_R - 7f)
        c.drawArc(oval, 200f, 55f, false, stroke)
        stroke.alpha = 140; stroke.strokeWidth = 2.4f; c.drawArc(oval, 265f, 12f, false, stroke)
        stroke.alpha = 255
        // a soft window reflection on the glass (curved pane + two small glints)
        fill.color = Color.argb(70, 255, 255, 255)
        tmp.reset(); tmp.moveTo(18f, -70f); tmp.quadTo(36f, -58f, 38f, -38f); tmp.quadTo(32f, -50f, 14f, -64f); tmp.close(); c.drawPath(tmp, fill)
        fill.color = Color.argb(170, 255, 255, 255); c.drawCircle(-26f, -62f, 2.6f, fill); c.drawCircle(-20f, -68f, 1.4f, fill)
        stroke.color = GLASS_RIM; stroke.strokeWidth = 3.2f; c.drawCircle(0f, HELM_CY, HELM_R, stroke)
        outline.strokeWidth = 1.6f; c.drawCircle(0f, HELM_CY, HELM_R + 1.8f, outline); outline.strokeWidth = OW
        fill.color = TEAL; oval.set(-26f, 0f, 26f, 11f); c.drawRoundRect(oval, 5f, 5f, fill); c.drawRoundRect(oval, 5f, 5f, outline)
        fill.color = STAR; oval.set(-24f, 1.5f, 24f, 4f); c.drawRoundRect(oval, 1.2f, 1.2f, fill)
        for (k in -2..2) { fill.color = Color.rgb(0xE8, 0xEA, 0xF0); c.drawCircle(k * 9f, 7.5f, 1.3f, fill) }
        // antenna on the right of the helmet
        stroke.color = PACK_DARK; stroke.strokeWidth = 2f; c.drawLine(30f, -68f, 38f, -86f, stroke)
        val on = (t * 1.2f) % 1f < 0.55f
        if (on) { fill.color = Color.argb(80, 255, 220, 90); c.drawCircle(38f, -88f, 8f, fill) }
        star(c, 38f, -88f, 5f, if (on) STAR else Color.rgb(0xB0, 0x90, 0x30), 255)
    }

    // ------------------------------------------------------------------ fx

    override fun drawFront(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        popBody(c)
        buddy(c, rig, t, false)
        if (p.dvSmoke > 0.02f) dust(c, rig, p.dvSmoke.coerceIn(0f, 1f))
        if (p.zgBubble > 0.02f) bubble(c, rig, p.zgBubble.coerceIn(0f, 1f), t, false)
    }

    /** The zero-gravity bubble: a big soap-bubble sphere round him (back fill behind, rim and shine in front). */
    private fun bubble(c: Canvas, rig: MonkeyRig, e: Float, t: Float, back: Boolean) {
        pts[0] = 0f; pts[1] = -48f; rig.hips.mapPoints(pts)
        val r = (70f + 4f * sin(t * 2f)) * rig.scale * (0.6f + 0.4f * e)
        val cx = pts[0]; val cy = pts[1]
        if (back) {
            fill.shader = RadialGradient(cx, cy, r, intArrayOf(Color.argb((20 * e).toInt(), 0xC8, 0xEE, 0xFF), Color.argb((70 * e).toInt(), 0x9E, 0xD8, 0xFF)), null, Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, r, fill); fill.shader = null
            return
        }
        stroke.shader = null; stroke.color = BUBBLE; stroke.alpha = (200 * e).toInt(); stroke.strokeWidth = 2.6f * rig.scale
        c.drawCircle(cx, cy, r, stroke)
        stroke.color = Color.rgb(0xFF, 0xB8, 0xF0); stroke.alpha = (110 * e).toInt(); stroke.strokeWidth = 1.6f * rig.scale
        oval.set(cx - r + 3f * rig.scale, cy - r + 3f * rig.scale, cx + r - 3f * rig.scale, cy + r - 3f * rig.scale)
        c.drawArc(oval, 20f + t * 20f, 70f, false, stroke)
        stroke.color = Color.WHITE; stroke.alpha = (220 * e).toInt(); stroke.strokeWidth = 4f * rig.scale
        oval.set(cx - r * 0.78f, cy - r * 0.78f, cx + r * 0.78f, cy + r * 0.78f); c.drawArc(oval, 205f, 40f, false, stroke)
        stroke.alpha = 255
    }

    /** A puff of moon dust round his feet (the flag going in). */
    private fun dust(c: Canvas, rig: MonkeyRig, e: Float) {
        c.save(); c.concat(rig.root)
        for (i in 0 until 7) {
            val a = i * 0.9f
            val x = cos(a) * (14f + 26f * (1f - e)) * (if (i % 2 == 0) 1f else -1f)
            val y = -4f - 10f * (1f - e) * (0.5f + 0.5f * sin(a * 3f))
            fill.shader = null; fill.color = DUST; fill.alpha = (200 * e).toInt()
            c.drawCircle(x - 30f, y, 5f + 6f * (1f - e), fill)
        }
        fill.alpha = 255
        c.restore()
    }

    /** The little flag held up in his left glove. */
    private fun handFlag(c: Canvas, rig: MonkeyRig, t: Float) {
        pts[0] = 0f; pts[1] = rig.foreLen + 3f; rig.armLFore.mapPoints(pts)
        val s = rig.scale
        flag(c, pts[0], pts[1] + 10f * s, pts[0], pts[1] - 46f * s, s, t)
    }

    /** The flag planted on the floor to his left, waving. */
    private fun plantedFlag(c: Canvas, rig: MonkeyRig, t: Float) {
        pts[0] = -50f; pts[1] = 2f; rig.root.mapPoints(pts)
        val s = rig.scale
        flag(c, pts[0], pts[1], pts[0], pts[1] - 84f * s, s * 1.3f, t, -1f)
    }

    private fun flag(c: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, s: Float, t: Float, dir: Float = 1f) {
        stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = 4.2f * s; c.drawLine(x0, y0, x1, y1, stroke)
        stroke.color = Color.rgb(0xE8, 0xEA, 0xF0); stroke.strokeWidth = 2.4f * s; c.drawLine(x0, y0, x1, y1, stroke)
        fill.shader = null; fill.color = Color.rgb(0xE8, 0xEA, 0xF0); c.drawCircle(x1, y1, 2.6f * s, fill)
        val w = 30f * s * dir; val h = 20f * s
        tmp.reset(); tmp.moveTo(x1, y1 + 2f * s)
        for (k in 1..6) { val f = k / 6f; tmp.lineTo(x1 + w * f, y1 + 2f * s + 3f * s * sin(t * 6f - f * 4f) * f) }
        for (k in 6 downTo 0) { val f = k / 6f; tmp.lineTo(x1 + w * f, y1 + 2f * s + h + 3f * s * sin(t * 6f - f * 4f) * f) }
        tmp.close()
        fill.color = FLAG; c.drawPath(tmp, fill); outline.strokeWidth = 1.4f * abs(s); c.drawPath(tmp, outline); outline.strokeWidth = OW
        star(c, x1 + w * 0.45f, y1 + 2f * s + h * 0.5f + 2f * s * sin(t * 6f - 1.8f) * 0.45f, 6f * s, STAR, 255)
    }

    private fun star(c: Canvas, x: Float, y: Float, r: Float, color: Int, alpha: Int) {
        fill.shader = null; fill.color = color; fill.alpha = alpha.coerceIn(0, 255)
        tmp.reset()
        for (i in 0 until 10) {
            val a = -Math.PI.toFloat() / 2f + i * Math.PI.toFloat() / 5f
            val rr = if (i % 2 == 0) r else r * 0.45f
            if (i == 0) tmp.moveTo(x + cos(a) * rr, y + sin(a) * rr) else tmp.lineTo(x + cos(a) * rr, y + sin(a) * rr)
        }
        tmp.close(); c.drawPath(tmp, fill); fill.alpha = 255
    }
}

/** The edge-hide peek: his face in the round glass helmet, lying on its side, with the antenna light. */
object AppuPeek : PeekFace("astro") {
    override fun drawFace(c: Canvas, wear: Wear?, s: State) {
        val tw = s.tw; val cy = s.cy
        val bob = if (s.peeking) sin(s.t * 3f) * 0.08f * tw else 0f
        fill(AppuRenderer.GLASS_RIM); c.drawCircle(0f, cy + bob, 0.56f * tw, paint)
        fill(AppuRenderer.SKIN); r.set(-0.4f * tw, cy - 0.44f * tw + bob, 0.44f * tw, cy + 0.44f * tw + bob); c.drawOval(r, paint)
        fill(AppuRenderer.HAIR); r.set(-0.46f * tw, cy - 0.3f * tw + bob, -0.18f * tw, cy + 0.3f * tw + bob); c.drawOval(r, paint)
        for (i in 0..1) {
            val y = eyeY(s, i) + bob
            fill(Color.rgb(0x2A, 0x18, 0x10)); c.drawCircle(0.25f * tw + s.look * 0.5f, y, if (s.blink) 0.02f * tw else 0.09f * tw, paint)
            if (!s.blink) { fill(Color.WHITE); c.drawCircle(0.22f * tw + s.look * 0.5f, y - 0.03f * tw, 0.028f * tw, paint) }
        }
        fill(Color.rgb(0xFF, 0x50, 0x50)); c.drawCircle(-0.62f * tw, cy - 0.3f * tw + bob, 0.06f * tw, paint)
    }
}
