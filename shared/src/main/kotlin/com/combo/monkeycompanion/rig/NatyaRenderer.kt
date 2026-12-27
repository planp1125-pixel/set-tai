package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.combo.monkeycompanion.character.Wear
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * v10.105 Natya (id "natya"): an ORIGINAL chibi classical dancer girl (Bharatanatyam style), not based on any real
 * dancer or film character. Big head, big shiny eyes with a little kajal wing, a red bindi and a gold forehead jewel on
 * her centre parting, sun and moon hair discs, a round bun ringed with orange and white flowers. A peacock-teal silk
 * costume with a coral half-saree drape and gold borders, a gold waist belt, a coral pleated fan between the knees
 * that opens when she sits into her dance stance, red alta on her fingertips, palms and soles, and rows of tiny gold
 * ghungroo bells on both ankles.
 *
 * Her legs are drawn with a knee (two-bone IK in hips space): the feet stay on the floor and the knees open out when
 * the body sits lower, so the classic half-sitting stance (aramandi) comes from Pose.bodyY alone. legL/RSwing move a
 * foot out to the side, legL/RLift lift it. Her hands are drawn upright in hips space as mudras.
 * Pose slots she reads (she owns them, Natya.adapt sets every one each frame): dvClone / dvPortal = left / right hand
 * mudra (0 relaxed, 1 pataka flat hand, 2 alapadma lotus, 3 anjali palms together), dvSmoke = ghungroo jingle,
 * surfSpray = a dance syllable popping up (Tha, Ka, Dhi, Mi), dvSpell = stage spotlight + music notes,
 * dvAura = twirl sparkles. All motion is a pure function of time (no RNG).
 */
class NatyaRenderer : V1014BodyRenderer() {
    companion object {
        val SKIN = Color.rgb(0xC9, 0x8C, 0x62)
        val SKIN_SHADE = Color.rgb(0x9E, 0x64, 0x40)
        val SKIN_LIGHT = Color.rgb(0xE6, 0xB0, 0x86)
        val HAIR = Color.rgb(0x1A, 0x10, 0x14)
        val HAIR_SHINE = Color.rgb(0x52, 0x3A, 0x48)
        val SILK = Color.rgb(0x10, 0x9C, 0x9A)
        val SILK_DARK = Color.rgb(0x0A, 0x6E, 0x70)
        val SILK_LIGHT = Color.rgb(0x46, 0xC8, 0xBE)
        val CORAL = Color.rgb(0xFF, 0x6F, 0x7A)
        val CORAL_DARK = Color.rgb(0xD8, 0x45, 0x5A)
        val CORAL_LIGHT = Color.rgb(0xFF, 0x9C, 0xA0)
        val GOLD = Color.rgb(0xF5, 0xC2, 0x30)
        val GOLD_DARK = Color.rgb(0xC0, 0x8A, 0x12)
        val GOLD_LIGHT = Color.rgb(0xFF, 0xE6, 0x8A)
        val RUBY = Color.rgb(0xE0, 0x14, 0x3C)
        val ALTA = Color.rgb(0xD8, 0x1E, 0x2E)
        val BINDI = Color.rgb(0xD0, 0x10, 0x30)
        val KAJAL = Color.rgb(0x14, 0x0C, 0x10)
        val MARIGOLD = Color.rgb(0xFF, 0x96, 0x1E)
        val JASMINE = Color.rgb(0xFF, 0xFF, 0xF2)
        val NOTE = Color.rgb(0xFF, 0xB8, 0x20)
        val SPOT = Color.rgb(0xFF, 0xF2, 0xB8)
        // the filmi star switch's western party outfit (an original design): hot pink sequins, silver, white boots
        val PINK = Color.rgb(0xFF, 0x3C, 0x9C)
        val PINK_DARK = Color.rgb(0xC8, 0x1E, 0x74)
        val PINK_LIGHT = Color.rgb(0xFF, 0x8E, 0xC8)
        val SILVER = Color.rgb(0xE4, 0xE8, 0xF2)
        val SILVER_DARK = Color.rgb(0x9C, 0xA4, 0xB8)
        val NAIL = Color.rgb(0xFF, 0x4E, 0xA6)
        /** The half-sitting stance: hip joints, thigh and shin length (rig units, hips space). */
        const val HIP_JX = 8.5f
        const val THIGH = 14.6f
        const val SHIN = 14.6f
        /** Where the ankle sits on the floor when the body is at bodyY 0. */
        const val ANKLE_Y = 25.6f
        const val HEAD_SCALE = 1.2f
        const val HEAD_DROP = 5f
        val SYLLABLES = arrayOf("Tha", "Ka", "Dhi", "Mi")
    }
    override val skin = SKIN
    override val skinShade = SKIN_SHADE
    override val hair = HAIR
    override val headScale: Float = HEAD_SCALE
    override val headDrop: Float = HEAD_DROP
    override val glintEye: FloatArray? = floatArrayOf(10.5f, -34.5f, 0.9f)
    private val BOX = floatArrayOf(-50f, -100f, 50f, 6f)
    override val faceBox: FloatArray get() = BOX

    private val faceOval = Path().apply {
        moveTo(0f, -66f)
        cubicTo(17f, -66f, 27f, -54f, 27f, -38f)
        cubicTo(27f, -24f, 16f, -12f, 0f, -8.5f)
        cubicTo(-16f, -12f, -27f, -24f, -27f, -38f)
        cubicTo(-27f, -54f, -17f, -66f, 0f, -66f)
        close()
    }
    private val faceShader = RadialGradient(-6f, -46f, 40f, intArrayOf(SKIN_LIGHT, SKIN, SKIN_SHADE), floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP)
    private val fanShader = LinearGradient(0f, -8f, 0f, 22f, CORAL_LIGHT, CORAL, Shader.TileMode.CLAMP)
    private val hipsInv = Matrix()
    private val pt = FloatArray(2)
    private val pt2 = FloatArray(2)
    /** This frame's knees and ankles in hips space (left x,y then right x,y), written by [solveLegs]. */
    private val knee = FloatArray(4)
    private val ankle = FloatArray(4)
    private val hipJ = FloatArray(4)

    /** The filmi star switch has her in the western party outfit right now (Pose.dvFire >= 0.5). */
    private val western: Boolean get() = pose.dvFire >= 0.5f
    /** Fingertip / palm colour: red alta in her silk, pink nail polish in the western outfit. */
    private var alta = ALTA
    private val skirtShader = LinearGradient(0f, -12f, 0f, 24f, PINK_LIGHT, PINK, Shader.TileMode.CLAMP)

    override fun drawJets(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit

    override fun drawBehind(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        if (p.dvSpell > 0.02f && !western) spotlight(c, rig, p.dvSpell.coerceIn(0f, 1f), t)
        pushBody(c, rig, p)
        // the bun (or, in the western outfit, a swinging high ponytail) and the back hair, behind the face
        c.save(); c.concat(rig.head); c.translate(0f, HEAD_DROP); c.scale(HEAD_SCALE, HEAD_SCALE)
        fill.shader = null; fill.color = HAIR
        oval.set(-29f, -68f, 29f, -24f); c.drawOval(oval, fill)
        if (western) ponytail(c, t) else bun(c, t)
        c.restore()
    }

    /** A high ponytail that swings to the beat (western outfit). */
    private fun ponytail(c: Canvas, t: Float) {
        val sw = 9f * sin(t * 7.5f)
        tmp.reset(); tmp.moveTo(-6f, -70f)
        tmp.cubicTo(-4f, -92f, 18f + sw, -96f, 26f + sw, -82f)
        tmp.cubicTo(34f + sw * 1.4f, -66f, 30f + sw * 1.6f, -44f, 22f + sw * 1.8f, -34f)
        tmp.cubicTo(24f + sw, -50f, 20f + sw * 0.6f, -70f, 10f, -78f)
        tmp.cubicTo(6f, -76f, 4f, -72f, 6f, -66f); tmp.close()
        fill.shader = null; fill.color = HAIR; c.drawPath(tmp, fill)
        outline.strokeWidth = 1.8f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        stroke.shader = null; stroke.color = HAIR_SHINE; stroke.strokeWidth = 1.5f
        tmp.reset(); tmp.moveTo(6f, -84f); tmp.quadTo(20f + sw, -88f, 25f + sw * 1.3f, -70f); c.drawPath(tmp, stroke)
    }

    /** The round bun on top of her head with a ring of little orange and white flowers (wardrobe "bun"). */
    private fun bun(c: Canvas, t: Float) {
        val cx = 0f; val cy = -74f; val r = 12.5f
        fill.shader = null; fill.color = HAIR; c.drawCircle(cx, cy, r, fill)
        outline.strokeWidth = 1.8f; c.drawCircle(cx, cy, r, outline); outline.strokeWidth = OW
        stroke.shader = null; stroke.color = HAIR_SHINE; stroke.strokeWidth = 1.5f
        oval.set(cx - r * 0.62f, cy - r * 0.62f, cx + r * 0.62f, cy + r * 0.62f); c.drawArc(oval, 200f, 110f, false, stroke)
    }

    private fun flower(c: Canvas, x: Float, y: Float, col: Int, r: Float) {
        fill.shader = null; fill.color = col
        for (k in 0 until 5) {
            val a = k * 1.2566f
            c.drawCircle(x + cos(a) * r * 0.62f, y + sin(a) * r * 0.62f, r * 0.55f, fill)
        }
        fill.color = if (col == JASMINE) Color.rgb(0xE8, 0xD8, 0x70) else Color.rgb(0xD0, 0x5A, 0x10)
        c.drawCircle(x, y, r * 0.32f, fill)
    }

    // ------------------------------------------------------------------ legs

    /** Two-bone legs: feet planted on the floor, knees opening outward when the body sits lower. */
    private fun solveLegs(rig: MonkeyRig) {
        val p = pose
        val planted = abs(p.bodyRot) < 30f
        for (i in 0..1) {
            val s = if (i == 0) -1f else 1f
            val swing = Math.toRadians((if (i == 0) p.legLSwing else p.legRSwing).toDouble()).toFloat()
            val lift = if (i == 0) p.legLLift else p.legRLift
            val hx = s * HIP_JX; val hy = -2f
            val reach = THIGH + SHIN
            var ax: Float; var ay: Float
            if (planted) {
                ax = s * (HIP_JX - 4.5f + (THIGH + SHIN) * 0.94f * sin(swing))
                ay = minOf(ANKLE_Y - p.bodyY, hy + 27.6f * cos(swing) + 0.01f) - lift
            } else {
                ax = hx + s * reach * sin(swing); ay = hy + reach * cos(swing) - lift
            }
            var dx = ax - hx; var dy = ay - hy
            var d = hypot(dx, dy)
            if (d > reach - 0.05f) { val k = (reach - 0.05f) / d; dx *= k; dy *= k; d = reach - 0.05f; ax = hx + dx; ay = hy + dy }
            if (d < 4f) d = 4f
            val h = sqrt(maxOf(0f, THIGH * THIGH - (d / 2f) * (d / 2f)))
            // perpendicular to the hip->ankle line, on the outside (knees open out)
            var nx = dy / d; var ny = -dx / d
            if (nx * s < 0f) { nx = -nx; ny = -ny }
            knee[i * 2] = hx + dx / 2f + nx * h; knee[i * 2 + 1] = hy + dy / 2f + ny * h
            ankle[i * 2] = ax; ankle[i * 2 + 1] = ay
            hipJ[i * 2] = hx; hipJ[i * 2 + 1] = hy
        }
    }

    private fun seg(c: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, w: Float, col: Int) {
        stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = w + 2 * OW; c.drawLine(x0, y0, x1, y1, stroke)
        stroke.color = col; stroke.strokeWidth = w; c.drawLine(x0, y0, x1, y1, stroke)
    }

    override fun drawLegs(c: Canvas, rig: MonkeyRig) {
        solveLegs(rig)
        if (western) { westernLegs(c, rig); return }
        c.save(); c.concat(rig.hips)
        // silk trousers: thigh + shin with the outline pass first, so the knee joint is smooth
        stroke.shader = null; stroke.color = OUTLINE
        for (i in 0..1) {
            stroke.strokeWidth = 10f + 2 * OW
            c.drawLine(hipJ[i * 2], hipJ[i * 2 + 1], knee[i * 2], knee[i * 2 + 1], stroke)
            stroke.strokeWidth = 8.8f + 2 * OW
            c.drawLine(knee[i * 2], knee[i * 2 + 1], ankle[i * 2], ankle[i * 2 + 1], stroke)
        }
        for (i in 0..1) {
            stroke.color = SILK; stroke.strokeWidth = 10f
            c.drawLine(hipJ[i * 2], hipJ[i * 2 + 1], knee[i * 2], knee[i * 2 + 1], stroke)
            stroke.strokeWidth = 8.8f
            c.drawLine(knee[i * 2], knee[i * 2 + 1], ankle[i * 2], ankle[i * 2 + 1], stroke)
        }
        for (i in 0..1) feet(c, i)
        c.restore()
    }

    /** Western outfit: bare legs and sparkly white-and-silver boots up to mid-shin. */
    private fun westernLegs(c: Canvas, rig: MonkeyRig) {
        c.save(); c.concat(rig.hips)
        stroke.shader = null; stroke.color = OUTLINE
        for (i in 0..1) {
            stroke.strokeWidth = 7.6f + 2 * OW; c.drawLine(hipJ[i * 2], hipJ[i * 2 + 1], knee[i * 2], knee[i * 2 + 1], stroke)
            stroke.strokeWidth = 7f + 2 * OW; c.drawLine(knee[i * 2], knee[i * 2 + 1], ankle[i * 2], ankle[i * 2 + 1], stroke)
        }
        for (i in 0..1) {
            stroke.color = SKIN; stroke.strokeWidth = 7.6f; c.drawLine(hipJ[i * 2], hipJ[i * 2 + 1], knee[i * 2], knee[i * 2 + 1], stroke)
            stroke.strokeWidth = 7f; c.drawLine(knee[i * 2], knee[i * 2 + 1], ankle[i * 2], ankle[i * 2 + 1], stroke)
        }
        for (i in 0..1) {
            val s = if (i == 0) -1f else 1f
            val kx = knee[i * 2]; val ky = knee[i * 2 + 1]; val ax = ankle[i * 2]; val ay = ankle[i * 2 + 1]
            val mx = kx + (ax - kx) * 0.45f; val my = ky + (ay - ky) * 0.45f
            seg(c, mx, my, ax, ay, 9f, Color.WHITE)
            stroke.color = SILVER_DARK; stroke.strokeWidth = 1.4f
            c.drawLine(mx - 4.4f, my, mx + 4.4f, my, stroke)
            // the boot's foot, a little pointed and shiny; pointed down when she is up on her toes or in the air
            val ground = ANKLE_Y - pose.bodyY
            val toe = ay < ground - 2f
            c.save(); c.translate(ax, ay + 2.6f)
            if (toe) c.rotate(s * 62f, 0f, -2f)
            fill.shader = null; fill.color = Color.WHITE
            tmp.reset(); tmp.moveTo(-4.6f * s, -3.4f); tmp.quadTo(-5.6f * s, 3.6f, 0f, 3.8f); tmp.lineTo(8f * s, 3.4f)
            tmp.quadTo(11f * s, 2.4f, 8.6f * s, -0.6f); tmp.quadTo(3.6f * s, -2.2f, 4.4f * s, -3.6f); tmp.close()
            c.drawPath(tmp, fill); outline.strokeWidth = 1.5f; c.drawPath(tmp, outline); outline.strokeWidth = OW
            fill.color = SILVER; c.drawRect(-5.4f, 2.6f, 9f, 4f, fill)
            fill.color = PINK; c.drawCircle(2f * s, -0.6f, 1.3f, fill)
            c.restore()
            sparkleDots(c, mx, my + 2f, ax, ay, 3)
        }
        c.restore()
    }

    /** Little twinkling sequin glints along a line (pure function of time). */
    private fun sparkleDots(c: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, n: Int) {
        for (k in 0 until n) {
            val f = (k + 0.5f) / n
            val tw = 0.5f + 0.5f * sin(now * 9f + k * 2.1f + x0)
            if (tw < 0.55f) continue
            star(c, x0 + (x1 - x0) * f + (if (k % 2 == 0) -1.5f else 1.5f), y0 + (y1 - y0) * f, 1.4f + 1.2f * tw, Color.WHITE, (255 * tw).toInt())
        }
    }

    /** A foot turned out to the side, red alta round the sole, a gold hem band and two rows of ghungroo bells. */
    private fun feet(c: Canvas, i: Int) {
        val p = pose
        val s = if (i == 0) -1f else 1f
        val kx = knee[i * 2]; val ky = knee[i * 2 + 1]; val ax = ankle[i * 2]; val ay = ankle[i * 2 + 1]
        val ang = Math.toDegrees(atan2((ax - kx).toDouble(), (ay - ky).toDouble())).toFloat()
        // gold hem band on the trouser at the ankle
        c.save(); c.translate(ax, ay); c.rotate(-ang)
        fill.shader = null; fill.color = GOLD
        oval.set(-5.6f, -4.5f, 5.6f, -1.2f); c.drawRect(oval, fill)
        c.restore()
        // the foot (skin), turned out; pointed down when she is up on her toes or in the air
        c.save(); c.translate(ax, ay + 3.2f)
        if (ay < ANKLE_Y - p.bodyY - 2f) c.rotate(s * 62f, 0f, -2f)
        fill.color = SKIN
        tmp.reset(); tmp.moveTo(-3.5f * s, -3f); tmp.quadTo(-4.5f * s, 3.4f, 1f * s, 3.4f); tmp.lineTo(7.5f * s, 3.2f)
        tmp.quadTo(10.5f * s, 2.6f, 9f * s, -0.4f); tmp.quadTo(4f * s, -2.4f, 3f * s, -3.4f); tmp.close()
        c.drawPath(tmp, fill)
        // alta: a red border round the sole and red toe tips
        stroke.shader = null; stroke.color = ALTA; stroke.strokeWidth = 1.8f
        tmp.reset(); tmp.moveTo(-4f * s, 1f); tmp.quadTo(-4.2f * s, 3.2f, 1f * s, 3.2f); tmp.lineTo(7.5f * s, 3f); tmp.quadTo(10f * s, 2.4f, 9.2f * s, 0.4f)
        c.drawPath(tmp, stroke)
        tmp.reset(); tmp.moveTo(-3.5f * s, -3f); tmp.quadTo(-4.5f * s, 3.4f, 1f * s, 3.4f); tmp.lineTo(7.5f * s, 3.2f)
        tmp.quadTo(10.5f * s, 2.6f, 9f * s, -0.4f); tmp.quadTo(4f * s, -2.4f, 3f * s, -3.4f); tmp.close()
        outline.strokeWidth = 1.5f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        c.restore()
        if (!on("ghungroo")) return
        // ghungroo: two rows of tiny gold bells round the ankle, they shiver on a stamp
        val jingle = p.dvSmoke.coerceIn(0f, 1f)
        for (row in 0..1) {
            for (k in -2..2) {
                val jx = jingle * 0.9f * sin(now * 40f + k * 1.7f + row + i)
                val bx = ax + k * 2.3f + jx; val by = ay - 1.2f + row * 2.6f + 0.25f * k * k
                fill.color = GOLD_DARK; c.drawCircle(bx, by + 0.3f, 1.35f, fill)
                fill.color = GOLD; c.drawCircle(bx, by, 1.15f, fill)
                fill.color = GOLD_LIGHT; c.drawCircle(bx - 0.35f, by - 0.35f, 0.42f, fill)
            }
        }
    }

    // ------------------------------------------------------------------ torso

    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        if (western) { westernTorso(c, rig); return }
        c.save(); c.concat(rig.hips)
        c.save(); c.scale(0.8f, 1f)
        fill.shader = null; fill.color = SILK; c.drawPath(suit, fill)
        c.save(); c.clipPath(suit)
        // the lower costume below the belt is the same silk, a touch darker
        fill.color = SILK_DARK; c.drawRect(-30f, -9f, 30f, 10f, fill)
        // coral half-saree drape from her left shoulder across to the right hip, with gold borders
        tmp.reset(); tmp.moveTo(-23f, -54f); tmp.lineTo(-11f, -60f); tmp.lineTo(26f, -18f); tmp.lineTo(26f, -6f); tmp.close()
        fill.color = CORAL; c.drawPath(tmp, fill)
        stroke.shader = null; stroke.color = GOLD; stroke.strokeWidth = 2.4f
        c.drawLine(-23f, -54f, 26f, -6f, stroke); c.drawLine(-11f, -60f, 26f, -18f, stroke)
        stroke.color = CORAL_DARK; stroke.strokeWidth = 1f
        c.drawLine(-14f, -52f, 20f, -16f, stroke); c.drawLine(-10f, -55f, 23f, -20f, stroke)
        // little gold dots (zari buttis) on the silk
        fill.color = GOLD_LIGHT
        for ((x, y) in arrayOf(-14f to -34f, -6f to -24f, -18f to -20f, 12f to -46f)) c.drawCircle(x, y, 1.1f, fill)
        c.restore()
        c.drawPath(suit, outline)
        c.restore()
        // gold waist belt (oddiyanam) with a ruby in the middle
        fill.color = GOLD
        tmp.reset(); tmp.moveTo(-19f, -14f); tmp.quadTo(0f, -10f, 19f, -14f); tmp.lineTo(19f, -9f); tmp.quadTo(0f, -5f, -19f, -9f); tmp.close()
        c.drawPath(tmp, fill); outline.strokeWidth = 1.3f; c.drawPath(tmp, outline)
        fill.color = GOLD; c.drawCircle(0f, -9.6f, 4.4f, fill); c.drawCircle(0f, -9.6f, 4.4f, outline)
        fill.color = RUBY; c.drawCircle(0f, -9.6f, 2.2f, fill)
        fill.color = Color.WHITE; fill.alpha = 200; c.drawCircle(-0.8f, -10.4f, 0.7f, fill); fill.alpha = 255
        outline.strokeWidth = OW
        // a short gold necklace with a ruby drop
        stroke.shader = null; stroke.color = GOLD; stroke.strokeWidth = 2f
        oval.set(-9f, -66f, 9f, -50f); c.drawArc(oval, 25f, 130f, false, stroke)
        fill.color = GOLD; c.drawCircle(0f, -49.5f, 2.6f, fill)
        fill.color = RUBY; c.drawCircle(0f, -49.5f, 1.3f, fill)
        drawFan(c)
        c.restore()
    }

    /** Western outfit: a hot pink sequin party dress with a silver star belt and a flared ruffle skirt that twirls. */
    private fun westernTorso(c: Canvas, rig: MonkeyRig) {
        c.save(); c.concat(rig.hips)
        // the skirt first (behind the bodice): flares out to the knees, swishing with her hips
        val lx = minOf(knee[0], -12f) - 6f; val rx = maxOf(knee[2], 12f) + 6f
        val swish = 4f * sin(now * 7.5f) + 0.25f * pose.bodyX
        val hemY = maxOf(knee[1], knee[3]).coerceAtMost(18f) + 3f
        tmp.reset(); tmp.moveTo(-17f, -14f); tmp.lineTo(17f, -14f)
        tmp.cubicTo(22f, -4f, rx + swish, hemY - 8f, rx + 3f + swish, hemY)
        val n = 6
        for (k in 0 until n) {   // ruffle scallops along the hem
            val xa = rx + 3f + swish - (rx - lx + 6f) * k / n; val xb = rx + 3f + swish - (rx - lx + 6f) * (k + 1) / n
            tmp.quadTo((xa + xb) / 2f, hemY + 5f, xb, hemY)
        }
        tmp.cubicTo(lx - 3f + swish, hemY - 8f, -22f, -4f, -17f, -14f); tmp.close()
        fill.shader = skirtShader; fill.color = PINK; c.drawPath(tmp, fill); fill.shader = null
        stroke.shader = null; stroke.color = PINK_DARK; stroke.strokeWidth = 1.1f
        for (k in 1 until 5) { val f = k / 5f; c.drawLine(-15f + 30f * f, -12f, lx + swish + (rx - lx) * f, hemY, stroke) }
        stroke.color = SILVER; stroke.strokeWidth = 2.2f
        tmp.reset(); tmp.moveTo(rx + 2f + swish, hemY - 2f)
        for (k in 0 until n) {
            val xa = rx + 2f + swish - (rx - lx + 4f) * k / n; val xb = rx + 2f + swish - (rx - lx + 4f) * (k + 1) / n
            tmp.quadTo((xa + xb) / 2f, hemY + 2.6f, xb, hemY - 2f)
        }
        c.drawPath(tmp, stroke)
        tmp.reset(); tmp.moveTo(-17f, -14f); tmp.lineTo(17f, -14f)
        tmp.cubicTo(22f, -4f, rx + swish, hemY - 8f, rx + 3f + swish, hemY)
        for (k in 0 until n) {
            val xa = rx + 3f + swish - (rx - lx + 6f) * k / n; val xb = rx + 3f + swish - (rx - lx + 6f) * (k + 1) / n
            tmp.quadTo((xa + xb) / 2f, hemY + 5f, xb, hemY)
        }
        tmp.cubicTo(lx - 3f + swish, hemY - 8f, -22f, -4f, -17f, -14f); tmp.close()
        outline.strokeWidth = 1.5f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        sparkleDots(c, lx + 4f, hemY - 6f, rx - 2f, hemY - 8f, 5)
        // the bodice, down to the belt (the skirt shows below it)
        c.save(); c.clipRect(-40f, -90f, 40f, -10f); c.scale(0.8f, 1f)
        fill.color = PINK; c.drawPath(suit, fill)
        c.save(); c.clipPath(suit)
        // a sweetheart neckline edge and twinkling sequins
        stroke.color = PINK_LIGHT; stroke.strokeWidth = 2.2f
        tmp.reset(); tmp.moveTo(-16f, -52f); tmp.quadTo(-8f, -44f, 0f, -50f); tmp.quadTo(8f, -44f, 16f, -52f); c.drawPath(tmp, stroke)
        for (k in 0 until 9) {
            val x = -16f + (k % 3) * 16f + (if ((k / 3) % 2 == 0) 0f else 8f); val y = -40f + (k / 3) * 9f
            val tw = 0.5f + 0.5f * sin(now * 8f + k * 1.9f)
            fill.color = if (tw > 0.7f) Color.WHITE else PINK_LIGHT; c.drawCircle(x, y, 0.9f + 0.9f * tw, fill)
        }
        c.restore()
        c.drawPath(suit, outline)
        c.restore()
        // silver belt with a star buckle
        fill.color = SILVER
        tmp.reset(); tmp.moveTo(-19f, -14f); tmp.quadTo(0f, -10f, 19f, -14f); tmp.lineTo(19f, -9.5f); tmp.quadTo(0f, -5.5f, -19f, -9.5f); tmp.close()
        c.drawPath(tmp, fill); outline.strokeWidth = 1.3f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        star(c, 0f, -9.8f, 4.6f, Color.rgb(0xFF, 0xD8, 0x4A), 255)
        // a little silver star necklace
        stroke.color = SILVER_DARK; stroke.strokeWidth = 1.2f
        oval.set(-9f, -66f, 9f, -50f); c.drawArc(oval, 25f, 130f, false, stroke)
        star(c, 0f, -49.5f, 3.2f, SILVER, 255)
        c.restore()
    }

    /** The pleated coral fan between her knees: narrow at the belt, opening out to the knees with a gold hem. */
    private fun drawFan(c: Canvas) {
        val lx = knee[0] + 2.5f; val rx = knee[2] - 2.5f
        val by = (knee[1] + knee[3]) / 2f + 2f
        val half = ((rx - lx) / 2f).coerceAtLeast(7f)
        val mx = (lx + rx) / 2f
        val topY = -8f; val topW = 7f
        val n = 7
        tmp.reset(); tmp.moveTo(-topW, topY); tmp.lineTo(topW, topY)
        tmp.lineTo(mx + half, by - 1f)
        for (k in n downTo 1) {   // scalloped hem, one little dip per pleat
            val xa = mx - half + 2f * half * k / n; val xb = mx - half + 2f * half * (k - 1) / n
            tmp.quadTo((xa + xb) / 2f, by + 2.6f, xb, by - 1f)
        }
        tmp.close()
        fill.shader = fanShader; fill.color = CORAL; c.drawPath(tmp, fill); fill.shader = null
        // pleat lines radiating from the belt
        stroke.shader = null; stroke.color = CORAL_DARK; stroke.strokeWidth = 1f
        for (k in 1 until n) {
            val f = k.toFloat() / n
            c.drawLine(-topW + 2f * topW * f, topY, mx - half + 2f * half * f, by, stroke)
        }
        // gold hem band
        stroke.color = GOLD; stroke.strokeWidth = 2.4f
        tmp.reset(); tmp.moveTo(mx - half + 0.5f, by - 3f)
        for (k in 1..n) {
            val xa = mx - half + 2f * half * (k - 1) / n; val xb = mx - half + 2f * half * k / n
            tmp.quadTo((xa + xb) / 2f, by - 0.6f, xb, by - 3f)
        }
        c.drawPath(tmp, stroke)
        tmp.reset(); tmp.moveTo(-topW, topY); tmp.lineTo(topW, topY)
        tmp.lineTo(mx + half, by - 1f)
        for (k in n downTo 1) {
            val xa = mx - half + 2f * half * k / n; val xb = mx - half + 2f * half * (k - 1) / n
            tmp.quadTo((xa + xb) / 2f, by + 2.6f, xb, by - 1f)
        }
        tmp.close()
        outline.strokeWidth = 1.4f; c.drawPath(tmp, outline); outline.strokeWidth = OW
    }

    // ------------------------------------------------------------------ arms + mudras

    override fun drawArms(c: Canvas, rig: MonkeyRig) {
        val sleeve = rig.upperLen
        val w = western
        alta = if (w) NAIL else ALTA
        if (w) { westernArms(c, rig); return }
        limb(c, rig.armLUpper, sleeve, 8.5f, SILK, true); limb(c, rig.armLFore, rig.foreLen, 6.8f, SKIN, true)
        limb(c, rig.armRUpper, sleeve, 8.5f, SILK, true); limb(c, rig.armRFore, rig.foreLen, 6.8f, SKIN, true)
        limb(c, rig.armLFore, rig.foreLen, 6.8f, SKIN, false); limb(c, rig.armRFore, rig.foreLen, 6.8f, SKIN, false)
        limb(c, rig.armLUpper, sleeve, 8.5f, SILK, false); limb(c, rig.armRUpper, sleeve, 8.5f, SILK, false)
        // gold sleeve border at the elbow and a little armlet higher up
        stroke.shader = null
        for (m in arrayOf(rig.armLUpper, rig.armRUpper)) {
            c.save(); c.concat(m)
            stroke.color = GOLD; stroke.strokeWidth = 2.6f; c.drawLine(-4.6f, sleeve - 2f, 4.6f, sleeve - 2f, stroke)
            stroke.strokeWidth = 1.6f; c.drawLine(-4.4f, sleeve * 0.42f, 4.4f, sleeve * 0.42f, stroke)
            fill.shader = null; fill.color = RUBY; c.drawCircle(0f, sleeve * 0.42f, 1.2f, fill)
            c.restore()
        }
        // thin gold bangles at the wrists
        stroke.color = GOLD; stroke.strokeWidth = 1.5f
        for (m in arrayOf(rig.armLFore, rig.armRFore)) {
            c.save(); c.concat(m); c.drawLine(-3.8f, rig.foreLen - 3f, 3.8f, rig.foreLen - 3f, stroke); c.restore()
        }
        val p = pose
        hand(c, rig, rig.armLFore, -1f, p.dvClone)
        hand(c, rig, rig.armRFore, 1f, p.dvPortal)
    }

    /** Western outfit: bare arms with little pink puff sleeves and silver bangles. */
    private fun westernArms(c: Canvas, rig: MonkeyRig) {
        val up = rig.upperLen
        for (pass in arrayOf(true, false)) {
            limb(c, rig.armLUpper, up, 7f, SKIN, pass); limb(c, rig.armLFore, rig.foreLen, 6.6f, SKIN, pass)
            limb(c, rig.armRUpper, up, 7f, SKIN, pass); limb(c, rig.armRFore, rig.foreLen, 6.6f, SKIN, pass)
        }
        for (m in arrayOf(rig.armLUpper, rig.armRUpper)) blob(c, m, 0f, 3.5f, 6.4f, 6f, PINK)
        stroke.shader = null; stroke.color = SILVER; stroke.strokeWidth = 1.8f
        for (m in arrayOf(rig.armLFore, rig.armRFore)) {
            c.save(); c.concat(m); c.drawLine(-3.8f, rig.foreLen - 3f, 3.8f, rig.foreLen - 3f, stroke); c.drawLine(-3.8f, rig.foreLen - 5.6f, 3.8f, rig.foreLen - 5.6f, stroke); c.restore()
        }
        val p = pose
        hand(c, rig, rig.armLFore, -1f, p.dvClone)
        hand(c, rig, rig.armRFore, 1f, p.dvPortal)
    }

    /** One hand at the end of forearm [m], drawn upright in hips space (so a mudra always reads), side [s] = -1 left. */
    private fun hand(c: Canvas, rig: MonkeyRig, m: Matrix, s: Float, mudra: Float) {
        pt[0] = 0f; pt[1] = rig.foreLen; m.mapPoints(pt)
        pt2[0] = 0f; pt2[1] = rig.foreLen + 6f; m.mapPoints(pt2)
        if (!rig.hips.invert(hipsInv)) return
        hipsInv.mapPoints(pt); hipsInv.mapPoints(pt2)
        val wx = pt[0]; val wy = pt[1]
        val along = Math.toDegrees(atan2((pt2[0] - wx).toDouble(), (pt2[1] - wy).toDouble())).toFloat()   // 0 = pointing down
        val kind = (mudra + 0.5f).toInt().coerceIn(0, 3)
        c.save(); c.concat(rig.hips); c.translate(wx, wy)
        when (kind) {
            1 -> { c.rotate(s * 14f); c.scale(1.22f, 1.22f); pataka(c, s) }
            2 -> { c.rotate(s * 22f); c.scale(1.15f, 1.15f); alapadma(c, s) }
            3 -> { c.rotate(-s * 6f); c.scale(1.15f, 1.15f); anjali(c, s) }
            else -> { c.rotate(-along); relaxed(c) }
        }
        c.restore()
    }

    /** Relaxed hand along the forearm (fingers pointing away from the wrist = +y here). */
    private fun relaxed(c: Canvas) {
        fill.shader = null; fill.color = SKIN
        oval.set(-4.4f, -1f, 4.4f, 9f); c.drawOval(oval, fill)
        outline.strokeWidth = 1.5f; c.drawOval(oval, outline); outline.strokeWidth = OW
        fill.color = alta; c.drawCircle(0f, 4f, 1.4f, fill)
        stroke.shader = null; stroke.color = alta; stroke.strokeWidth = 1.6f
        oval.set(-4f, 1f, 4f, 9.2f); c.drawArc(oval, 30f, 120f, false, stroke)
    }

    /** Pataka: a flat open hand, fingers together pointing up, thumb tucked, red tips and a red palm dot. */
    private fun pataka(c: Canvas, s: Float) {
        fill.shader = null; fill.color = SKIN
        tmp.reset(); tmp.moveTo(-3.6f, 1.5f); tmp.lineTo(-3.8f, -8f); tmp.quadTo(-3.6f, -12.6f, 0f, -12.8f)
        tmp.quadTo(3.6f, -12.6f, 3.8f, -8f); tmp.lineTo(3.6f, 1.5f); tmp.close()
        c.drawPath(tmp, fill)
        c.save(); c.clipPath(tmp); fill.color = alta; c.drawRect(-5f, -14f, 5f, -10.8f, fill); c.restore()
        outline.strokeWidth = 1.5f; c.drawPath(tmp, outline)
        // thumb tucked along the inner side
        fill.color = SKIN; oval.set(-s * 6.4f - 1.8f, -6.5f, -s * 6.4f + 1.8f, 0.5f)
        c.save(); c.rotate(-s * 18f, -s * 4f, -2f); c.drawOval(oval, fill); c.drawOval(oval, outline); c.restore()
        outline.strokeWidth = OW
        stroke.shader = null; stroke.color = SKIN_SHADE; stroke.strokeWidth = 0.7f
        c.drawLine(-1.2f, -10.5f, -1.2f, -6f, stroke); c.drawLine(1.2f, -10.5f, 1.2f, -6f, stroke)
        fill.color = alta; c.drawCircle(0f, -3.5f, 1.6f, fill)
    }

    /** Alapadma: the lotus, five fingers fanned out wide, red tips and a red palm. */
    private fun alapadma(c: Canvas, s: Float) {
        fill.shader = null
        for (k in 0 until 5) {
            val a = Math.toRadians((-64.0 + k * 32.0) * s).toFloat()
            val len = if (k == 0) 7.5f else 9.6f - 0.4f * abs(k - 2.5f)
            c.save(); c.translate(0f, -4f); c.rotate(Math.toDegrees(a.toDouble()).toFloat())
            stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = 2.8f + 1.4f; c.drawLine(0f, 0f, 0f, -len, stroke)
            stroke.color = SKIN; stroke.strokeWidth = 2.8f; c.drawLine(0f, 0f, 0f, -len, stroke)
            fill.color = alta; c.drawCircle(0f, -len, 1.35f, fill)
            c.restore()
        }
        fill.color = SKIN; c.drawCircle(0f, -3f, 4.6f, fill)
        outline.strokeWidth = 1.5f
        oval.set(-4.6f, -7.6f, 4.6f, 1.6f); c.drawArc(oval, 10f, 160f, false, outline); outline.strokeWidth = OW
        fill.color = alta; c.drawCircle(0f, -3.4f, 1.8f, fill)
    }

    /** Anjali: one of the two palms pressed together, upright and slim (seen from the side). */
    private fun anjali(c: Canvas, s: Float) {
        fill.shader = null; fill.color = SKIN
        tmp.reset(); tmp.moveTo(s * -2.4f, 1f); tmp.quadTo(s * -3.2f, -6f, s * -0.6f, -12.5f)
        tmp.quadTo(s * 0.6f, -12.8f, s * 0.8f, -11f); tmp.lineTo(s * 1f, 1f); tmp.close()
        c.drawPath(tmp, fill)
        c.save(); c.clipPath(tmp); fill.color = alta; c.drawRect(-4f, -14f, 4f, -10.4f, fill); c.restore()
        outline.strokeWidth = 1.4f; c.drawPath(tmp, outline); outline.strokeWidth = OW
    }

    // ------------------------------------------------------------------ head

    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) {
        // a slim neck (the head sits a little higher, chibi-big)
        fill.shader = null; fill.color = SKIN_SHADE
        oval.set(-5.2f, -14f, 5.2f, 5f); c.drawRoundRect(oval, 4f, 4f, fill)
        fill.color = SKIN; oval.set(-4.7f, -14f, 4.7f, 3.5f); c.drawRoundRect(oval, 4f, 4f, fill)
        // ears with little ruby studs and a tiny gold bell drop (big silver hoops in the western outfit)
        val w = western
        for (s in intArrayOf(-1, 1)) {
            if (w) {
                fill.color = SKIN; oval.set(s * 26.5f - 4f, -42f, s * 26.5f + 4f, -32f); c.drawOval(oval, fill)
                outline.strokeWidth = 1.4f; c.drawOval(oval, outline); outline.strokeWidth = OW
                stroke.shader = null; stroke.color = SILVER; stroke.strokeWidth = 1.8f
                oval.set(s * 26.8f - 4.4f, -31f, s * 26.8f + 4.4f, -22f); c.drawOval(oval, stroke)
                continue
            }
            fill.color = SKIN; oval.set(s * 26.5f - 4f, -42f, s * 26.5f + 4f, -32f); c.drawOval(oval, fill)
            outline.strokeWidth = 1.4f; c.drawOval(oval, outline); outline.strokeWidth = OW
            fill.color = GOLD; c.drawCircle(s * 26.8f, -30f, 2.3f, fill)
            fill.color = RUBY; c.drawCircle(s * 26.8f, -30f, 1.1f, fill)
            val sw = 0.8f * sin(t * 3f + s)
            fill.color = GOLD; oval.set(s * 26.8f - 1.8f + sw, -27.6f, s * 26.8f + 1.8f + sw, -23.4f); c.drawOval(oval, fill)
        }
        // the face
        fill.shader = faceShader; c.drawPath(faceOval, fill); fill.shader = null
        outline.strokeWidth = 2f; c.drawPath(faceOval, outline); outline.strokeWidth = OW
        // sleek hair with a centre parting, two smooth sides sweeping back over the ears
        fill.color = HAIR
        for (s in floatArrayOf(-1f, 1f)) {
            tmp.reset(); tmp.moveTo(0f, -67.5f)
            tmp.cubicTo(s * 14f, -69f, s * 30f, -60f, s * 29f, -40f)
            tmp.quadTo(s * 28f, -33f, s * 25.5f, -30f)
            tmp.quadTo(s * 24.5f, -44f, s * 18f, -52f)
            tmp.cubicTo(s * 12f, -58f, s * 5f, -60f, 0f, -61.5f)
            tmp.close()
            c.drawPath(tmp, fill); outline.strokeWidth = 1.6f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        }
        stroke.shader = null; stroke.color = HAIR_SHINE; stroke.strokeWidth = 1.6f
        for (s in floatArrayOf(-1f, 1f)) { tmp.reset(); tmp.moveTo(s * 4f, -65.5f); tmp.quadTo(s * 16f, -66f, s * 22f, -56f); c.drawPath(tmp, stroke) }
        if (on("chutti") && !w) {
            // the forehead jewel down the parting, and the little sun (left) and moon (right) hair discs
            stroke.color = GOLD; stroke.strokeWidth = 1.3f; c.drawLine(0f, -66.5f, 0f, -58.5f, stroke)
            fill.color = GOLD; c.drawCircle(0f, -57f, 2.7f, fill)
            fill.color = RUBY; c.drawCircle(0f, -57f, 1.4f, fill)
            fill.color = GOLD
            tmp.reset(); tmp.moveTo(-1.6f, -54.6f); tmp.lineTo(1.6f, -54.6f); tmp.lineTo(0f, -51.6f); tmp.close(); c.drawPath(tmp, fill)
            c.drawCircle(-13f, -63.4f, 3.4f, fill); outline.strokeWidth = 0.9f; c.drawCircle(-13f, -63.4f, 3.4f, outline); outline.strokeWidth = OW
            fill.color = RUBY; c.drawCircle(-13f, -63.4f, 1.3f, fill)
            stroke.color = GOLD; stroke.strokeWidth = 2.2f
            oval.set(10f, -67f, 17f, -60f); c.drawArc(oval, 60f, 200f, false, stroke)
        }
        // red bindi between the brows (a tiny pink star in the western outfit)
        if (w) star(c, 0f, -46.5f, 2.4f, PINK, 255) else { fill.color = BINDI; c.drawCircle(0f, -46.5f, 1.8f, fill) }
    }

    /** The ring of flowers round the base of the bun, in front of the hair (wardrobe "bun"). */
    override fun drawHeadExtras(c: Canvas, p: Pose, t: Float) {
        if (western) {   // a pink scrunchie at the ponytail and a sparkly star clip
            fill.shader = null; fill.color = PINK
            oval.set(-8f, -76f, 8f, -66f); c.drawOval(oval, fill); outline.strokeWidth = 1.3f; c.drawOval(oval, outline); outline.strokeWidth = OW
            stroke.shader = null; stroke.color = PINK_DARK; stroke.strokeWidth = 0.9f
            for (k in -2..2) c.drawLine(k * 2.8f, -75f, k * 3.2f, -67f, stroke)
            star(c, -17f, -60f, 5.2f, Color.rgb(0xFF, 0xD8, 0x4A), 255)
            star(c, -17f, -60f, 2.2f, Color.WHITE, 230)
            return
        }
        if (!on("bun")) return
        for (i in 0..6) {
            val a = Math.toRadians(10.0 + i * 26.7).toFloat()
            flower(c, 13.5f * cos(a), -71.5f + 3.6f * sin(a), if (i % 2 == 0) MARIGOLD else JASMINE, 2.9f)
        }
    }

    override fun drawCheeks(c: Canvas, p: Pose) = cuteGirlCheeks(c, p)
    override fun drawBrows(c: Canvas, p: Pose) = cuteGirlBrows(c, p, HAIR)
    override fun drawNose(c: Canvas, p: Pose) {
        cuteGirlNose(c, p, SKIN_SHADE)
        fill.shader = null; fill.color = GOLD_LIGHT; c.drawCircle(p.lookX * 0.5f + 3.2f, -24.6f, 0.9f, fill)   // a tiny nose stud
    }
    override fun drawMouth(c: Canvas, p: Pose) = cuteGirlMouth(c, p)

    /** Pink cat-eye party sunglasses (the pop street dance in the star switch: Pose.dvFire >= 1.5). */
    private fun shades(c: Canvas, p: Pose) {
        val lx = p.lookX * 0.3f
        for (s in intArrayOf(-1, 1)) {
            val ex = s * 10.8f + lx; val ey = -33.5f
            tmp.reset(); tmp.moveTo(ex - s * 8.6f, ey - 3.6f); tmp.quadTo(ex, ey - 6.6f, ex + s * 9.6f, ey - 6.8f)
            tmp.quadTo(ex + s * 9.4f, ey + 4.6f, ex + s * 2f, ey + 6.4f); tmp.quadTo(ex - s * 7.6f, ey + 6.2f, ex - s * 8.6f, ey - 3.6f); tmp.close()
            fill.shader = LinearGradient(0f, ey - 6f, 0f, ey + 6f, Color.rgb(0x6A, 0x2A, 0x8A), Color.rgb(0x22, 0x10, 0x3A), Shader.TileMode.CLAMP)
            c.drawPath(tmp, fill); fill.shader = null
            stroke.shader = null; stroke.color = PINK; stroke.strokeWidth = 2.2f; c.drawPath(tmp, stroke)
            fill.color = Color.WHITE; fill.alpha = 210
            tmp.reset(); tmp.moveTo(ex - s * 4.6f, ey - 3.2f); tmp.lineTo(ex - s * 1.6f, ey - 4f); tmp.lineTo(ex - s * 5.4f, ey + 2.6f); tmp.close(); c.drawPath(tmp, fill)
            fill.alpha = 255
            star(c, ex + s * 9.8f, ey - 7.2f, 2.6f, Color.rgb(0xFF, 0xD8, 0x4A), 255)
        }
        stroke.color = PINK; stroke.strokeWidth = 2f
        tmp.reset(); tmp.moveTo(-2.4f + lx, -36.4f); tmp.quadTo(lx, -38.2f, 2.4f + lx, -36.4f); c.drawPath(tmp, stroke)
    }

    /** The big sparkly eyes, plus the dancer's little kajal wing at each outer corner. */
    override fun drawEyes(c: Canvas, p: Pose) {
        if (p.dvFire >= 1.5f || p.dvFire <= -0.5f) { shades(c, p); return }   // 2 = star switch pop dance, -1 = silk pop
        cuteGirlEyes(c, p)
        if (p.eyesHappy > 0.5f || 7.8f * p.eyeOpen < 1.4f) return
        stroke.shader = null; stroke.color = KAJAL; stroke.strokeWidth = 1.8f
        for (s in intArrayOf(-1, 1)) {
            if (s < 0 && p.wink > 0.5f) continue
            val ex = s * 10.5f + p.lookX * 0.8f; val ey = -33.5f + p.lookY * 0.8f
            val rx = 6.1f * (if (p.eyeOpen > 1f) 1f + (p.eyeOpen - 1f) * 0.5f else 1f)
            tmp.reset(); tmp.moveTo(ex + s * (rx - 0.6f), ey - 1.2f); tmp.quadTo(ex + s * (rx + 2.6f), ey - 2.6f, ex + s * (rx + 4.8f), ey - 5.4f)
            c.drawPath(tmp, stroke)
        }
    }

    // ------------------------------------------------------------------ fx

    override fun drawFront(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        handsOverFace(c, rig)
        popBody(c)
        if (p.dvSmoke > 0.05f && on("ghungroo")) jingle(c, rig, p.dvSmoke.coerceIn(0f, 1f), t)
        if (p.surfSpray > 0.05f && p.surfSpray < 1.5f) syllable(c, rig, p.surfSpray.coerceIn(0f, 1f), t)
        if (p.surfSpray >= 2f) flowers(c, rig, p.surfSpray - 2f, t)
        if (p.dvSpell > 0.02f) notes(c, rig, p.dvSpell.coerceIn(0f, 1f), t)
        if (p.dvAura > 0.02f) twirlSparkles(c, rig, p.dvAura.coerceIn(0f, 1f), t)
        if (p.hmHatTip > 0.02f) flashBurst(c, rig, p.hmHatTip.coerceIn(0f, 1f), t)
    }

    /** v10.105.4: when her hands come up to her eyes (the vanakkam), the forearms and hands go in front of the face. */
    private fun handsOverFace(c: Canvas, rig: MonkeyRig) {
        if (western || !rig.hips.invert(hipsInv)) return
        val p = pose
        for (left in arrayOf(true, false)) {
            val m = if (left) rig.armLFore else rig.armRFore
            pt[0] = 0f; pt[1] = rig.foreLen; m.mapPoints(pt); hipsInv.mapPoints(pt)
            if (pt[1] > -60f || abs(pt[0]) > 24f) continue
            limb(c, m, rig.foreLen, 6.8f, SKIN, true); limb(c, m, rig.foreLen, 6.8f, SKIN, false)
            stroke.shader = null; stroke.color = GOLD; stroke.strokeWidth = 1.5f
            c.save(); c.concat(m); c.drawLine(-3.8f, rig.foreLen - 3f, 3.8f, rig.foreLen - 3f, stroke); c.restore()
            hand(c, rig, m, if (left) -1f else 1f, if (left) p.dvClone else p.dvPortal)
        }
    }

    /** The costume-change flash: a starburst of light rays and a ring of stars, bright enough to hide the swap. */
    private fun flashBurst(c: Canvas, rig: MonkeyRig, e: Float, t: Float) {
        val s = rig.scale
        pts[0] = 0f; pts[1] = -40f; rig.hips.mapPoints(pts)
        val cx = pts[0]; val cy = pts[1]
        val len = (70f + 90f * e) * s
        for (i in 0 until 16) {
            val a = i * 0.3927f + t * 2.5f
            val wR = if (i % 2 == 0) 0.11f else 0.06f
            tmp.reset(); tmp.moveTo(cx, cy)
            tmp.lineTo(cx + cos(a - wR) * len, cy + sin(a - wR) * len); tmp.lineTo(cx + cos(a + wR) * len, cy + sin(a + wR) * len); tmp.close()
            fill.shader = null; fill.color = if (i % 4 == 0) PINK_LIGHT else if (i % 4 == 2) GOLD_LIGHT else Color.WHITE
            fill.alpha = (170 * e).toInt(); c.drawPath(tmp, fill)
        }
        fill.shader = RadialGradient(cx, cy, 80f * s, intArrayOf(Color.argb((255 * e).toInt(), 255, 255, 255), Color.argb((150 * e).toInt(), 255, 220, 240), Color.argb(0, 255, 220, 240)),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, 80f * s, fill); fill.shader = null
        for (i in 0 until 10) {
            val a = i * 0.628f - t * 3f
            val r = (50f + 40f * e) * s
            star(c, cx + cos(a) * r, cy + sin(a) * r * 0.85f, (4f + 4f * e) * s, if (i % 2 == 0) GOLD_LIGHT else PINK_LIGHT, (255 * e).toInt())
        }
    }

    /** A stamp: little gold jingle marks and a soft ring on the floor by the ankles. */
    private fun jingle(c: Canvas, rig: MonkeyRig, e: Float, t: Float) {
        c.save(); c.concat(rig.hips)
        for (i in 0..1) {
            val ax = ankle[i * 2]; val ay = ankle[i * 2 + 1]
            val s = if (i == 0) -1f else 1f
            stroke.shader = null; stroke.color = GOLD; stroke.alpha = (220 * e).toInt(); stroke.strokeWidth = 1.5f
            for (k in 0..2) {
                val a = Math.toRadians((-150.0 + k * 30.0) * (if (s < 0) 1.0 else -1.0) + (if (s < 0) 0.0 else 180.0)).toFloat()
                val r0 = 7f + 3f * (1f - e); val r1 = r0 + 4f
                c.drawLine(ax + cos(a) * r0, ay + sin(a) * r0, ax + cos(a) * r1, ay + sin(a) * r1, stroke)
            }
            oval.set(ax - 9f - 5f * (1f - e), ay + 4f, ax + 9f + 5f * (1f - e), ay + 7f)
            stroke.alpha = (110 * e).toInt(); c.drawOval(oval, stroke)
        }
        stroke.alpha = 255
        c.restore()
    }

    /** Rain dance: flowers on the floor around her feet, [n] of them popped (the fraction is the newest one's growth). */
    private fun flowers(c: Canvas, rig: MonkeyRig, n: Float, t: Float) {
        val cols = intArrayOf(PINK_LIGHT, Color.rgb(0xFF, 0xD2, 0x3A), Color.rgb(0xB8, 0x8C, 0xFF), Color.rgb(0xFF, 0x8A, 0x3C))
        val xs = floatArrayOf(-26f, 28f, -42f, 44f, -14f, 16f, -56f, 58f)
        c.save(); c.concat(rig.root)
        for (i in 0 until 8) {
            val g = (n - i).coerceIn(0f, 1f)
            if (g <= 0.01f) continue
            val pop = if (g < 1f) g * (1f + 0.35f * sin(g * Math.PI.toFloat())) else 1f + 0.04f * sin(t * 4f + i)
            val x = xs[i]; val hgt = (9f + 4f * (i % 3)) * pop
            stroke.shader = null; stroke.color = Color.rgb(0x3E, 0xA8, 0x4A); stroke.strokeWidth = 1.6f
            c.drawLine(x, 0f, x, -hgt, stroke)
            fill.shader = null; fill.color = Color.rgb(0x52, 0xC0, 0x5A)
            oval.set(x, -hgt * 0.5f - 2f, x + 5f * pop, -hgt * 0.5f + 1f); c.drawOval(oval, fill)
            flower(c, x, -hgt, cols[i % cols.size], 3.6f * pop)
        }
        c.restore()
    }

    /** A dance syllable (Tha, Ka, Dhi, Mi) pops up beside her head on each beat of the ghungroo stomp. */
    private fun syllable(c: Canvas, rig: MonkeyRig, e: Float, t: Float) {
        val s = rig.scale
        val beat = (t * 2f).toInt()
        val word = SYLLABLES[((beat % 4) + 4) % 4]
        val k = (t * 2f) - beat   // 0..1 inside the beat
        val side = if (beat % 2 == 0) 1f else -1f
        pts[0] = side * 54f; pts[1] = -150f - 10f * k; rig.root.mapPoints(pts)
        val pop = if (k < 0.2f) 0.6f + 2.5f * k else 1.1f - 0.1f * k
        val a = (255 * e * (if (k > 0.75f) (1f - k) / 0.25f else 1f)).toInt().coerceIn(0, 255)
        fxText.textSize = 17f * s * pop
        fxText.style = android.graphics.Paint.Style.STROKE; fxText.strokeWidth = 4f * s; fxText.color = Color.WHITE; fxText.alpha = a
        c.drawText(word, pts[0], pts[1], fxText)
        fxText.style = android.graphics.Paint.Style.FILL; fxText.color = CORAL_DARK; fxText.alpha = a
        c.drawText(word, pts[0], pts[1], fxText)
        fxText.alpha = 255
    }

    /** Stage show: music notes drift up around her. */
    private fun notes(c: Canvas, rig: MonkeyRig, e: Float, t: Float) {
        val s = rig.scale
        pts[0] = 0f; pts[1] = -60f; rig.hips.mapPoints(pts)
        val cx = pts[0]; val cy = pts[1]
        for (i in 0 until 5) {
            val ph = (t * 0.45f + i / 5f) % 1f
            val x = cx + (if (i % 2 == 0) -1f else 1f) * (40f + 14f * sin(i * 2.3f + t)) * s + 8f * s * sin(t * 2f + i)
            val y = cy + (30f - 120f * ph) * s
            val a = (255 * e * sin(ph * Math.PI.toFloat())).toInt().coerceIn(0, 255)
            note(c, x, y, 7f * s, if (i % 2 == 0) NOTE else if (western) PINK else CORAL, a, i % 2 == 0)
        }
    }

    private fun note(c: Canvas, x: Float, y: Float, r: Float, col: Int, a: Int, eighth: Boolean) {
        fill.shader = null; fill.color = col; fill.alpha = a
        oval.set(x - r * 0.62f, y - r * 0.42f, x + r * 0.62f, y + r * 0.42f)
        c.save(); c.rotate(-20f, x, y); c.drawOval(oval, fill); c.restore()
        stroke.shader = null; stroke.color = col; stroke.alpha = a; stroke.strokeWidth = r * 0.22f
        c.drawLine(x + r * 0.52f, y - r * 0.1f, x + r * 0.52f, y - r * 1.7f, stroke)
        if (eighth) c.drawLine(x + r * 0.52f, y - r * 1.7f, x + r * 1.2f, y - r * 1.1f, stroke)
        fill.alpha = 255; stroke.alpha = 255
    }

    /** A warm stage spotlight cone on her (behind the body). */
    private fun spotlight(c: Canvas, rig: MonkeyRig, e: Float, t: Float) {
        val s = rig.scale
        val fx = rig.anchorX; val fy = rig.anchorY
        val w = 62f * s; val top = fy - 210f * s
        tmp.reset(); tmp.moveTo(fx - 14f * s, top); tmp.lineTo(fx + 14f * s, top); tmp.lineTo(fx + w, fy + 4f * s); tmp.lineTo(fx - w, fy + 4f * s); tmp.close()
        fill.shader = LinearGradient(fx, top, fx, fy, Color.argb(0, 255, 242, 184), Color.argb((120 * e).toInt(), 255, 236, 160), Shader.TileMode.CLAMP)
        c.drawPath(tmp, fill); fill.shader = null
        fill.color = SPOT; fill.alpha = (110 * e).toInt()
        oval.set(fx - w, fy - 5f * s, fx + w, fy + 7f * s); c.drawOval(oval, fill); fill.alpha = 255
    }

    private fun star(c: Canvas, x: Float, y: Float, r: Float, color: Int, alpha: Int) {
        fill.shader = null; fill.color = color; fill.alpha = alpha.coerceIn(0, 255)
        tmp.reset()
        tmp.moveTo(x, y - r); tmp.quadTo(x, y, x + r, y); tmp.quadTo(x, y, x, y + r); tmp.quadTo(x, y, x - r, y); tmp.quadTo(x, y, x, y - r); tmp.close()
        c.drawPath(tmp, fill); fill.alpha = 255
    }

    /** Twirl: gold sparkles circling her skirt. */
    private fun twirlSparkles(c: Canvas, rig: MonkeyRig, e: Float, t: Float) {
        val s = rig.scale
        pts[0] = 0f; pts[1] = 4f; rig.hips.mapPoints(pts)
        for (i in 0 until 7) {
            val a = t * 6f + i * 0.8976f
            val x = pts[0] + cos(a) * 40f * s; val y = pts[1] + sin(a) * 9f * s - i * 3f * s
            star(c, x, y, (2.6f + 1.4f * sin(t * 9f + i)) * s, if (i % 2 == 0) GOLD_LIGHT else if (western) PINK_LIGHT else CORAL_LIGHT, (230 * e).toInt())
        }
    }
}

/** The edge-hide peek: her face lying on its side, centre-parted hair, the bun, a bindi and the kajal wing. */
object NatyaPeek : PeekFace("natya") {
    override fun drawFace(c: Canvas, wear: Wear?, s: State) {
        val tw = s.tw; val cy = s.cy
        val bob = if (s.peeking) sin(s.t * 6f) * 0.08f * tw else 0f
        fill(NatyaRenderer.HAIR)
        c.drawCircle(-0.62f * tw, cy + bob, 0.24f * tw, paint)   // the bun, behind
        if (wear == null || wear.has("bun")) {
            fill(NatyaRenderer.MARIGOLD)
            for (k in -2..2) c.drawCircle(-0.42f * tw, cy + k * 0.13f * tw + bob, 0.055f * tw, paint)
        }
        fill(NatyaRenderer.HAIR); r.set(-0.5f * tw, cy - 0.52f * tw + bob, 0.1f * tw, cy + 0.52f * tw + bob); c.drawOval(r, paint)
        fill(NatyaRenderer.SKIN); r.set(-0.4f * tw, cy - 0.46f * tw + bob, 0.44f * tw, cy + 0.44f * tw + bob); c.drawOval(r, paint)
        fill(NatyaRenderer.BINDI); c.drawCircle(0.06f * tw, cy + bob, 0.04f * tw, paint)
        for (i in 0..1) {
            val y = eyeY(s, i) + bob
            fill(Color.rgb(0x2A, 0x18, 0x10)); c.drawCircle(0.25f * tw + s.look * 0.5f, y, if (s.blink) 0.02f * tw else 0.085f * tw, paint)
            if (!s.blink) { fill(Color.WHITE); c.drawCircle(0.22f * tw + s.look * 0.5f, y - 0.03f * tw, 0.025f * tw, paint) }
        }
    }
}
