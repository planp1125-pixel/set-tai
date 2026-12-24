package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.combo.monkeycompanion.character.Wear
import com.combo.monkeycompanion.rig.MonkeyRig.Companion.LEG
import kotlin.math.sin

/**
 * v10.99 Pori: an ORIGINAL chibi baby dragon on the shared biped rig, drawn in the same soft style as Gajju and Angel:
 * a big round baby head with huge glossy amber eyes set low, tiny soft brows, pink blush, a soft muzzle with comma
 * nostrils and a small smile with one tiny fang; curved cream-to-orange horns with growth rings, three soft head
 * spikes and webbed ear fins; a chubby teal body with a golden plated belly (a tiny kolam on it), little webbed wings
 * with a gradient membrane, chubby arms and feet with cream claws, and a thick tapered tail with a heart-spade tip.
 * Pose slots he reads: dvFire = wing beat (0 calm .. 1 flying), dvSmoke = nose smoke, dvSpell = mouth flame
 * (fire breath). No RNG.
 */
class DragonRenderer : MonkeyRenderer() {
    companion object {
        val SCALE = Color.rgb(0x34, 0xB8, 0x9F)
        val SCALE_LIGHT = Color.rgb(0x8E, 0xE6, 0xCC)
        val SCALE_DARK = Color.rgb(0x1E, 0x86, 0x73)
        val MUZZLE = Color.rgb(0xA8, 0xF0, 0xD8)
        val BELLY = Color.rgb(0xFF, 0xD3, 0x6E)
        val BELLY_LIGHT = Color.rgb(0xFF, 0xEE, 0xB8)
        val BELLY_LINE = Color.rgb(0xE6, 0xA6, 0x3C)
        val GOLD = Color.rgb(0xF2, 0xA9, 0x1E)
        val HORN = Color.rgb(0xFF, 0x9A, 0x3C)
        val HORN_TIP = Color.rgb(0xFF, 0xF0, 0xD0)
        val WING = Color.rgb(0x2E, 0xA6, 0x8E)
        val WING_SKIN = Color.rgb(0xB6, 0xF2, 0xDE)
        val WING_SKIN_DARK = Color.rgb(0x6C, 0xD6, 0xB8)
        val SPIKE = Color.rgb(0xFF, 0x96, 0x52)
        val SPIKE_LIGHT = Color.rgb(0xFF, 0xC8, 0x86)
        val CHEEK = Color.rgb(0xFF, 0x7A, 0x9C)
        val CLAW = Color.rgb(0xFF, 0xF3, 0xD6)
        val EYE_DARK = Color.rgb(0x2A, 0x16, 0x0E)
        val EYE_IRIS = Color.rgb(0xB8, 0x5A, 0x12)
        val EYE_GLOW = Color.rgb(0xFF, 0xB8, 0x3C)
        val INK = Color.rgb(0x13, 0x3B, 0x34)
        const val HEAD_SCALE = 1.14f
    }

    init { outline.color = INK }

    override val angerFlush: Boolean get() = false

    override val faceBox: FloatArray = floatArrayOf(-52f * HEAD_SCALE, -108f * HEAD_SCALE, 52f * HEAD_SCALE, 6f * HEAD_SCALE)

    private val headShader = RadialGradient(-14f, -60f, 60f, intArrayOf(SCALE_LIGHT, SCALE, SCALE_DARK), floatArrayOf(0f, 0.58f, 1f), Shader.TileMode.CLAMP)
    private val bodyShader = RadialGradient(-12f, -38f, 56f, intArrayOf(SCALE_LIGHT, SCALE, SCALE_DARK), floatArrayOf(0f, 0.58f, 1f), Shader.TileMode.CLAMP)
    private val bellyShader = LinearGradient(0f, -44f, 0f, 12f, BELLY_LIGHT, BELLY, Shader.TileMode.CLAMP)
    private val hornShader = LinearGradient(0f, -78f, 0f, -104f, HORN, HORN_TIP, Shader.TileMode.CLAMP)
    private val spikeShader = LinearGradient(0f, -80f, 0f, -96f, SPIKE, SPIKE_LIGHT, Shader.TileMode.CLAMP)
    private val wingShader = LinearGradient(0f, 0f, 52f, -26f, WING_SKIN, WING_SKIN_DARK, Shader.TileMode.CLAMP)
    private val wingShaderL = LinearGradient(0f, 0f, -52f, -26f, WING_SKIN, WING_SKIN_DARK, Shader.TileMode.CLAMP)

    /** Pear-shaped chubby body (hips space). */
    private val torso = Path().apply {
        moveTo(0f, -54f)
        cubicTo(21f, -54f, 34f, -34f, 34f, -12f)
        cubicTo(34f, 9f, 19f, 16f, 0f, 16f)
        cubicTo(-19f, 16f, -34f, 9f, -34f, -12f)
        cubicTo(-34f, -34f, -21f, -54f, 0f, -54f)
        close()
    }
    /** Big round baby head, a little wider than tall, with soft full cheeks (head space, neck at 0,0). */
    private val head = Path().apply {
        moveTo(0f, -86f)
        cubicTo(28f, -86f, 46f, -68f, 46f, -46f)
        cubicTo(46f, -22f, 30f, -6f, 0f, -6f)
        cubicTo(-30f, -6f, -46f, -22f, -46f, -46f)
        cubicTo(-46f, -68f, -28f, -86f, 0f, -86f)
        close()
    }
    private val wing = Path()
    private val under = Path()

    private fun beat(): Float {
        val f = pose.dvFire.coerceIn(0f, 1f)
        val air = pose.shadow < 0.05f
        val hz = 3f + 15f * f + if (air) 4f else 0f
        val amp = 8f + 26f * f + if (air) 8f else 0f
        return amp * sin(now * hz)
    }

    override fun drawBehind(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        outline.color = INK
        drawDragonTail(c, rig, p)
        drawWings(c, rig)
    }

    /** Little webbed wings from the upper back: a gradient membrane with a scalloped edge between three finger bones. */
    private fun drawWings(c: Canvas, rig: MonkeyRig) {
        val a = beat()
        c.save(); c.concat(rig.hips)
        for (side in intArrayOf(-1, 1)) {
            c.save(); c.translate(side * 15f, -44f); c.rotate(side * (-16f + a))
            val x = side.toFloat()
            wing.reset()
            wing.moveTo(0f, 2f)
            wing.cubicTo(x * 14f, -20f, x * 34f, -34f, x * 54f, -32f)          // leading edge up to the claw
            wing.quadTo(x * 50f, -22f, x * 52f, -10f)                          // scallop 1
            wing.quadTo(x * 44f, -10f, x * 40f, 0f)                            // scallop 2
            wing.quadTo(x * 31f, -2f, x * 26f, 9f)                             // scallop 3
            wing.quadTo(x * 13f, 4f, 0f, 9f)
            wing.close()
            fill.shader = if (side > 0) wingShader else wingShaderL; c.drawPath(wing, fill); fill.shader = null
            stroke.shader = null; stroke.color = WING; stroke.strokeWidth = 3.2f
            tmp.reset(); tmp.moveTo(0f, 3f); tmp.quadTo(x * 30f, -30f, x * 54f, -32f); c.drawPath(tmp, stroke)
            stroke.strokeWidth = 2.2f
            c.drawLine(x * 22f, -20f, x * 52f, -10f, stroke); c.drawLine(x * 14f, -10f, x * 40f, 0f, stroke)
            outline.strokeWidth = 2.2f; c.drawPath(wing, outline); outline.strokeWidth = OW
            fill.color = CLAW; c.drawCircle(x * 54f, -33f, 2.4f, fill); c.drawCircle(x * 54f, -33f, 2.4f, outline)
            c.restore()
        }
        c.restore()
    }

    /** A thick tapered tail curling up behind him, golden underside, three soft spikes and a heart-shaped spade tip. */
    private fun drawDragonTail(c: Canvas, rig: MonkeyRig, p: Pose) {
        c.save(); c.concat(rig.hips)
        val sw = 6f * sin(now * 1.6f) + 4f * p.tailSway
        // soft spikes along the top (drawn first, behind the tail)
        fill.shader = null
        for ((i, f) in floatArrayOf(0.3f, 0.55f, 0.78f).withIndex()) {
            val bx = -16f - 40f * f + sw * f; val by = 10f - 8f * f - 22f * f * f
            tmp.reset(); tmp.moveTo(bx - 5f, by - 2f); tmp.quadTo(bx - 2f, by - 13f + i, bx + 3f, by - 12f + i); tmp.quadTo(bx + 4f, by - 5f, bx + 6f, by + 1f); tmp.close()
            fill.color = SPIKE; c.drawPath(tmp, fill); outline.strokeWidth = 1.8f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        }
        tmp.reset()
        tmp.moveTo(-10f, 6f)
        tmp.cubicTo(-28f, 22f, -54f + sw, 16f, -60f + sw, -6f)
        tmp.cubicTo(-62f + sw, -16f, -57f + sw, -24f, -52f + sw, -26f)
        tmp.cubicTo(-52f + sw, -16f, -50f + sw, -6f, -42f + sw, 0f)
        tmp.cubicTo(-32f, 6f, -20f, 2f, -10f, -10f)
        tmp.close()
        fill.shader = bodyShader; c.drawPath(tmp, fill); fill.shader = null
        stroke.shader = null; stroke.color = BELLY; stroke.strokeWidth = 4f
        under.reset(); under.moveTo(-14f, 8f); under.cubicTo(-30f, 18f, -50f + sw, 12f, -55f + sw, -4f); c.drawPath(under, stroke)
        c.drawPath(tmp, outline)
        // heart-spade tip
        val tx = -52f + sw; val ty = -28f
        tmp.reset()
        tmp.moveTo(tx, ty + 4f)
        tmp.cubicTo(tx - 12f, ty - 2f, tx - 9f, ty - 14f, tx - 2f, ty - 11f)
        tmp.lineTo(tx, ty - 16f); tmp.lineTo(tx + 2f, ty - 11f)
        tmp.cubicTo(tx + 9f, ty - 14f, tx + 12f, ty - 2f, tx, ty + 4f)
        tmp.close()
        fill.shader = null; fill.color = SPIKE; c.drawPath(tmp, fill)
        fill.color = SPIKE_LIGHT; c.drawCircle(tx - 3f, ty - 7f, 2.2f, fill)
        outline.strokeWidth = 2f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        c.restore()
    }

    private fun limb(c: Canvas, m: Matrix, len: Float, w: Float) {
        c.save(); c.concat(m)
        stroke.shader = null
        stroke.color = INK; stroke.strokeWidth = w + 2 * OW; c.drawLine(0f, 0f, 0f, len, stroke)
        stroke.color = SCALE; stroke.strokeWidth = w; c.drawLine(0f, 0f, 0f, len, stroke)
        stroke.color = SCALE_LIGHT; stroke.alpha = 120; stroke.strokeWidth = w * 0.35f; c.drawLine(-w * 0.18f, 2f, -w * 0.18f, len - 2f, stroke); stroke.alpha = 255
        c.restore()
    }

    /** Short chubby legs with round feet and three cream claws. */
    override fun drawLegs(c: Canvas, rig: MonkeyRig) {
        val len = LEG * 0.55f
        limb(c, rig.legL, len, 16f); limb(c, rig.legR, len, 16f)
        for (leg in arrayOf(rig.legL, rig.legR)) {
            c.save(); c.concat(leg)
            fill.shader = null; fill.color = SCALE; oval.set(-12f, len - 6f, 12f, len + 8f); c.drawOval(oval, fill); c.drawOval(oval, outline)
            fill.color = CLAW
            for (x in floatArrayOf(-7f, 0f, 7f)) { oval.set(x - 2.6f, len + 4f, x + 2.6f, len + 10f); c.drawOval(oval, fill); outline.strokeWidth = 1.4f; c.drawOval(oval, outline); outline.strokeWidth = OW }
            c.restore()
        }
    }

    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        c.save(); c.concat(rig.hips)
        fill.shader = bodyShader; c.drawPath(torso, fill); fill.shader = null
        // soft shadow under the big head
        fill.color = SCALE_DARK; fill.alpha = 70; oval.set(-24f, -60f, 24f, -42f); c.drawOval(oval, fill); fill.alpha = 255
        // golden plated belly: curved plates, a tiny kolam (four dots round a diamond) on the top plate
        fill.shader = bellyShader; oval.set(-21f, -44f, 21f, 13f); c.drawOval(oval, fill); fill.shader = null
        stroke.shader = null; stroke.color = BELLY_LINE; stroke.strokeWidth = 1.8f
        for (i in 0..2) {
            val y = -24f + i * 11f; val hw = 17f - (if (i == 2) 4f else 0f)
            tmp.reset(); tmp.moveTo(-hw, y); tmp.quadTo(0f, y + 5f, hw, y); c.drawPath(tmp, stroke)
        }
        fill.color = GOLD
        tmp.reset(); tmp.moveTo(0f, -38f); tmp.lineTo(3f, -34f); tmp.lineTo(0f, -30f); tmp.lineTo(-3f, -34f); tmp.close(); c.drawPath(tmp, fill)
        for ((dx, dy) in arrayOf(0f to -41f, 6f to -34f, 0f to -27f, -6f to -34f)) c.drawCircle(dx, dy, 1.3f, fill)
        outline.strokeWidth = 1.6f; oval.set(-21f, -44f, 21f, 13f); c.drawOval(oval, outline); outline.strokeWidth = OW
        c.drawPath(torso, outline)
        c.restore()
    }

    /** Chubby arms with round hands and little cream claws. */
    override fun drawArms(c: Canvas, rig: MonkeyRig) {
        for ((up, fore) in arrayOf(rig.armLUpper to rig.armLFore, rig.armRUpper to rig.armRFore)) {
            limb(c, up, rig.upperLen, 13f)
            limb(c, fore, rig.foreLen * 0.78f, 12f)
            c.save(); c.concat(fore)
            val hy = rig.foreLen * 0.78f + 3f
            fill.shader = null; fill.color = SCALE; c.drawCircle(0f, hy, 8f, fill); c.drawCircle(0f, hy, 8f, outline)
            fill.color = CLAW
            for (x in floatArrayOf(-4.5f, 0f, 4.5f)) { oval.set(x - 2f, hy + 5f, x + 2f, hy + 10f); c.drawOval(oval, fill) }
            c.restore()
        }
    }

    override fun drawTail(c: Canvas, rig: MonkeyRig) {}

    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) {
        c.scale(HEAD_SCALE, HEAD_SCALE)
        drawHeadShape(c, true)
    }

    /** Ear fins, horns and head spikes behind, a short neck, the head, then the soft muzzle. */
    private fun drawHeadShape(c: Canvas, front: Boolean) {
        drawEarFins(c)
        drawHorns(c)
        // short neck so the head flows into the body
        fill.shader = null; fill.color = SCALE; oval.set(-25f, -26f, 25f, 18f); c.drawOval(oval, fill)
        fill.shader = headShader; c.drawPath(head, fill); fill.shader = null
        c.drawPath(head, outline)
        if (front) {   // a soft lighter muzzle, no hard outline
            fill.color = MUZZLE; oval.set(-20f, -34f, 20f, -10f); c.drawOval(oval, fill)
            fill.color = Color.WHITE; fill.alpha = 70; oval.set(-12f, -32f, 2f, -26f); c.drawOval(oval, fill); fill.alpha = 255
        }
    }

    /** Webbed ear fins on the sides: three soft spines with a scalloped membrane. */
    private fun drawEarFins(c: Canvas) {
        for (side in intArrayOf(-1, 1)) {
            val x = side.toFloat()
            tmp.reset()
            tmp.moveTo(x * 40f, -62f)
            tmp.quadTo(x * 54f, -72f, x * 62f, -70f)
            tmp.quadTo(x * 56f, -62f, x * 60f, -56f)
            tmp.quadTo(x * 52f, -52f, x * 56f, -44f)
            tmp.quadTo(x * 46f, -42f, x * 40f, -40f)
            tmp.close()
            fill.shader = null; fill.color = WING_SKIN_DARK; c.drawPath(tmp, fill)
            stroke.shader = null; stroke.color = WING; stroke.strokeWidth = 1.8f
            c.drawLine(x * 41f, -58f, x * 60f, -69f, stroke); c.drawLine(x * 41f, -52f, x * 58f, -56f, stroke); c.drawLine(x * 41f, -46f, x * 54f, -44f, stroke)
            outline.strokeWidth = 2.2f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        }
    }

    /** Pink blush ovals under the eyes. */
    override fun drawCheeks(c: Canvas, p: Pose) {
        fill.shader = null; fill.color = CHEEK; fill.alpha = 150
        for (s in intArrayOf(-1, 1)) { oval.set(s * 30f - 8f, -31f, s * 30f + 8f, -24f); c.drawOval(oval, fill) }
        fill.alpha = 255
    }

    override val glintEye: FloatArray? = floatArrayOf(19f, -48f, 1.4f)

    /** Huge glossy baby eyes set low: dark eye, a warm amber glow below, three sparkles, a clean rim (Gajju's style). */
    override fun drawEyes(c: Canvas, p: Pose) {
        for (s in intArrayOf(-1, 1)) {
            val ex = s * 19f + p.lookX * 0.9f
            val ey = -48f + p.lookY * 0.8f
            if ((s < 0 && p.wink > 0.5f) || p.eyesHappy > 0.5f) {
                stroke.shader = null; stroke.color = EYE_DARK; stroke.strokeWidth = 3.2f
                tmp.reset(); tmp.moveTo(ex - 10f, ey + 3f); tmp.quadTo(ex, ey - 9f, ex + 10f, ey + 3f); c.drawPath(tmp, stroke)
                continue
            }
            val open = p.eyeOpen
            val big = if (open > 1f) 1f + (open - 1f) * 0.3f else 1f
            val ry = 15f * open.coerceAtMost(1f) * big
            if (ry < 2f) {
                stroke.shader = null; stroke.color = EYE_DARK; stroke.strokeWidth = 3f
                tmp.reset(); tmp.moveTo(ex - 10f, ey); tmp.quadTo(ex, ey + 5f, ex + 10f, ey); c.drawPath(tmp, stroke)
                continue
            }
            val rx = 13f * big
            fill.shader = null; fill.color = EYE_DARK
            oval.set(ex - rx, ey - ry, ex + rx, ey + ry); c.drawOval(oval, fill)
            fill.color = EYE_IRIS
            oval.set(ex - rx * 0.78f, ey + ry * 0.02f, ex + rx * 0.78f, ey + ry * 0.94f); c.drawOval(oval, fill)
            fill.color = EYE_GLOW
            oval.set(ex - rx * 0.5f, ey + ry * 0.45f, ex + rx * 0.5f, ey + ry * 0.9f); c.drawOval(oval, fill)
            fill.color = Color.WHITE
            c.drawCircle(ex + rx * 0.3f, ey - ry * 0.36f, 5.4f * big, fill)
            c.drawCircle(ex - rx * 0.42f, ey + ry * 0.36f, 2.6f * big, fill)
            c.drawCircle(ex + rx * 0.55f, ey + ry * 0.05f, 1.4f * big, fill)
            outline.strokeWidth = 2.4f
            oval.set(ex - rx, ey - ry, ex + rx, ey + ry); c.drawOval(oval, outline)
            outline.strokeWidth = OW
        }
    }

    /** Tiny soft brows high on the forehead. */
    override fun drawBrows(c: Canvas, p: Pose) {
        stroke.shader = null; stroke.color = INK; stroke.strokeWidth = 2f
        for (s in intArrayOf(-1, 1)) {
            c.save()
            c.translate(s * 21f + p.lookX * 0.7f, -70f + p.browY)
            c.rotate(-s * p.browAngle)
            tmp.reset(); tmp.moveTo(-5f, 1.5f); tmp.quadTo(0f, -2f, 5f, 1.5f); c.drawPath(tmp, stroke)
            c.restore()
        }
    }

    /** Two little comma nostrils; small smoke puffs drift up from them now and then. */
    override fun drawNose(c: Canvas, p: Pose) {
        val x = p.lookX * 0.5f
        stroke.shader = null; stroke.color = SCALE_DARK; stroke.strokeWidth = 2.2f
        for (s in intArrayOf(-1, 1)) { tmp.reset(); tmp.moveTo(x + s * 5f, -29f); tmp.quadTo(x + s * 8f, -28f, x + s * 7.5f, -25.5f); c.drawPath(tmp, stroke) }
        val puff = maxOf(p.dvSmoke.coerceIn(0f, 1f), idlePuff())
        if (puff > 0.02f) {
            fill.shader = null; fill.color = Color.rgb(0xD6, 0xD2, 0xCE)
            for (i in 0..2) {
                val f = (now * 0.8f + i / 3f) % 1f
                fill.alpha = (170 * puff * (1f - f)).toInt()
                c.drawCircle(x + (if (i % 2 == 0) -7f else 7f) + 4f * sin(now * 3f + i), -32f - 26f * f, 3f + 5f * f, fill)
            }
            fill.alpha = 255
        }
    }

    /** About every 9 s a little puff of smoke from the nose (a pure function of time). */
    private fun idlePuff(): Float {
        val ph = (now % 9f) / 9f
        return if (ph > 0.86f) sin((ph - 0.86f) / 0.14f * Math.PI.toFloat()) else 0f
    }

    /** A small sweet smile with one tiny fang; open: a round mouth with a pink tongue (and a flame in the fire breath). */
    override fun drawMouth(c: Canvas, p: Pose) {
        val x = p.lookX * 0.5f
        val o = p.mouthOpen.coerceIn(0f, 1.2f)
        if (o > 0.12f) {
            oval.set(x - 7f, -20f, x + 7f, -17f + 11f * o)
            fill.shader = null; fill.color = Color.rgb(0x7A, 0x1E, 0x2C); c.drawOval(oval, fill)
            fill.color = Color.rgb(0xFF, 0x86, 0x9A); oval.set(x - 4.5f, -17f + 6f * o, x + 4.5f, -17f + 11f * o); c.drawOval(oval, fill)
            val fl = p.dvSpell.coerceIn(0f, 1f)
            if (fl > 0.02f) {
                fill.color = DragonFx.FLAME_MID; fill.alpha = (255 * fl).toInt(); c.drawCircle(x, -17f + 5f * o, 4.5f * o + 2f, fill)
                fill.color = DragonFx.FLAME_CORE; c.drawCircle(x, -17f + 5f * o, 2.4f * o + 1f, fill); fill.alpha = 255
            }
            outline.strokeWidth = 2f; oval.set(x - 7f, -20f, x + 7f, -17f + 11f * o); c.drawOval(oval, outline); outline.strokeWidth = OW
        } else {
            stroke.shader = null; stroke.color = INK; stroke.strokeWidth = 2.4f
            val sm = p.mouthSmile.coerceIn(-1f, 1f) * 4.5f
            tmp.reset(); tmp.moveTo(x - 8f, -19f); tmp.quadTo(x, -19f + sm, x + 8f, -19f); c.drawPath(tmp, stroke)
            // one tiny fang poking down at the corner
            fill.shader = null; fill.color = Color.WHITE
            val fy = -19f + sm * 0.45f
            tmp.reset(); tmp.moveTo(x + 2.5f, fy); tmp.lineTo(x + 4.2f, fy + 3.6f); tmp.lineTo(x + 5.6f, fy - 0.4f); tmp.close(); c.drawPath(tmp, fill)
        }
    }

    /** Curved cream-tipped horns with two growth rings, and three soft spikes on top of the head. */
    private fun drawHorns(c: Canvas) {
        for (s in intArrayOf(-1, 1)) {
            val x = s.toFloat()
            tmp.reset()
            tmp.moveTo(x * 12f, -80f)
            tmp.cubicTo(x * 13f, -94f, x * 20f, -103f, x * 31f, -106f)
            tmp.cubicTo(x * 26f, -98f, x * 25f, -88f, x * 27f, -78f)
            tmp.close()
            fill.shader = hornShader; c.drawPath(tmp, fill); fill.shader = null
            stroke.shader = null; stroke.color = Color.rgb(0xD8, 0x6E, 0x22); stroke.strokeWidth = 1.4f
            c.drawLine(x * 14f, -88f, x * 25f, -87f, stroke); c.drawLine(x * 17f, -95f, x * 26f, -95f, stroke)
            outline.strokeWidth = 2.2f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        }
        for ((i, sx) in floatArrayOf(-7f, 0f, 7f).withIndex()) {
            val hgt = if (i == 1) 12f else 8f
            tmp.reset(); tmp.moveTo(sx - 4.5f, -84f); tmp.quadTo(sx - 1f, -84f - hgt, sx + 1f, -84f - hgt); tmp.quadTo(sx + 4.5f, -86f, sx + 4.5f, -84f); tmp.close()
            fill.shader = spikeShader; c.drawPath(tmp, fill); fill.shader = null
            outline.strokeWidth = 1.8f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        }
    }

    override fun drawHeadExtras(c: Canvas, p: Pose, t: Float) {}

    override fun drawBack(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        outline.color = INK
        drawLegs(c, rig)
        drawTorso(c, rig)
        drawDragonTail(c, rig, p)
        c.save(); c.concat(rig.head); c.scale(HEAD_SCALE, HEAD_SCALE)
        drawHeadShape(c, false)
        c.restore()
        drawWings(c, rig)
        drawArms(c, rig)
    }
}

/** Pori peeking out of the edge tab: round teal head, a curved horn, an ear fin, one big glossy eye, blush and muzzle. */
object DragonPeek : PeekFace("dragon") {
    override fun drawFace(c: Canvas, wear: Wear?, s: State) {
        val tw = s.tw; val y0 = s.cy + if (s.peeking) sin(s.t * 5f) * 0.06f * tw else 0f
        // ear fin and horn behind the head
        fill(DragonRenderer.WING_SKIN_DARK)
        path.reset(); path.moveTo(-0.45f * tw, y0 - 0.25f * tw); path.quadTo(-0.85f * tw, y0 - 0.55f * tw, -0.95f * tw, y0 - 0.42f * tw)
        path.quadTo(-0.75f * tw, y0 - 0.2f * tw, -0.85f * tw, y0 - 0.05f * tw); path.lineTo(-0.45f * tw, y0 + 0.05f * tw); path.close(); c.drawPath(path, paint)
        fill(DragonRenderer.HORN)
        path.reset(); path.moveTo(-0.05f * tw, y0 - 0.5f * tw); path.cubicTo(-0.02f * tw, y0 - 0.85f * tw, 0.12f * tw, y0 - 1.0f * tw, 0.36f * tw, y0 - 1.02f * tw)
        path.cubicTo(0.22f * tw, y0 - 0.86f * tw, 0.2f * tw, y0 - 0.66f * tw, 0.24f * tw, y0 - 0.48f * tw); path.close(); c.drawPath(path, paint)
        fill(DragonRenderer.HORN_TIP); c.drawCircle(0.3f * tw, y0 - 0.98f * tw, 0.05f * tw, paint)
        // head with a lighter top-left
        fill(DragonRenderer.SCALE); c.drawCircle(0f, y0, tw * 0.64f, paint)
        fill(DragonRenderer.SCALE_LIGHT); paint.alpha = 110; c.drawCircle(-0.16f * tw, y0 - 0.2f * tw, tw * 0.34f, paint); paint.alpha = 255
        // muzzle into the screen with comma nostrils and a tiny smile
        fill(DragonRenderer.MUZZLE); r.set(0.22f * tw, y0 + 0.04f * tw, 0.86f * tw, y0 + 0.44f * tw); c.drawOval(r, paint)
        stroke(DragonRenderer.SCALE_DARK, 0.04f * tw)
        c.drawPoint(0.62f * tw, y0 + 0.16f * tw, paint); c.drawPoint(0.75f * tw, y0 + 0.18f * tw, paint)
        path.reset(); path.moveTo(0.42f * tw, y0 + 0.33f * tw); path.quadTo(0.55f * tw, y0 + 0.4f * tw, 0.68f * tw, y0 + 0.32f * tw); c.drawPath(path, paint)
        // blush
        fill(DragonRenderer.CHEEK); paint.alpha = 150; r.set(0.0f, y0 + 0.08f * tw, 0.22f * tw, y0 + 0.2f * tw); c.drawOval(r, paint); paint.alpha = 255
        // one big glossy eye (dark, amber glow, sparkles)
        val ex = 0.24f * tw + s.look * 0.5f; val ey = y0 - 0.18f * tw
        if (s.blink) { stroke(DragonRenderer.EYE_DARK, 0.05f * tw); path.reset(); path.moveTo(ex - 0.14f * tw, ey); path.quadTo(ex, ey + 0.06f * tw, ex + 0.14f * tw, ey); c.drawPath(path, paint) }
        else {
            fill(DragonRenderer.EYE_DARK); r.set(ex - 0.15f * tw, ey - 0.18f * tw, ex + 0.15f * tw, ey + 0.18f * tw); c.drawOval(r, paint)
            fill(DragonRenderer.EYE_IRIS); r.set(ex - 0.11f * tw, ey, ex + 0.11f * tw, ey + 0.16f * tw); c.drawOval(r, paint)
            fill(DragonRenderer.EYE_GLOW); r.set(ex - 0.07f * tw, ey + 0.08f * tw, ex + 0.07f * tw, ey + 0.15f * tw); c.drawOval(r, paint)
            fill(Color.WHITE); c.drawCircle(ex + 0.05f * tw, ey - 0.07f * tw, 0.055f * tw, paint); c.drawCircle(ex - 0.06f * tw, ey + 0.07f * tw, 0.025f * tw, paint)
        }
        // a puff of smoke from the nose while peeking
        if (s.peeking) {
            val f = (s.t * 0.7f) % 1f
            fill(Color.argb((150 * (1f - f)).toInt(), 0xD6, 0xD2, 0xCE)); c.drawCircle(0.9f * tw + 0.2f * tw * f, y0 + 0.05f * tw - 0.4f * tw * f, (0.06f + 0.1f * f) * tw, paint)
        }
    }
}
