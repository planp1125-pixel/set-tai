package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.combo.monkeycompanion.character.Wear
import com.combo.monkeycompanion.engine.anim.Appendage
import com.combo.monkeycompanion.rig.MonkeyRig.Companion.LEG
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * v11.0 Rangu (id "rangoli"): an ORIGINAL chibi Tamil girl who draws kolams. Mango-yellow silk pavadai with a magenta
 * and gold zari border, a royal-blue puff-sleeved blouse, one long black braid with a jasmine string and a red tassel,
 * gold jhumkas and bangles, silver anklets, a bindi, and a little brass bowl of rangoli powder.
 * Pose slots she reads: dvAura = powder pinch falling from her right hand, surfSpray = petal shower (dvSpell = its
 * progress 0..1), dvClone = pavadai flare (twirl), dvSmoke = the ring of colours on the floor. No RNG.
 */
class RangoliRenderer : V1014BodyRenderer() {
    companion object {
        val SKIN = Color.rgb(0xB9, 0x7A, 0x52)
        val SKIN_SHADE = Color.rgb(0x8E, 0x55, 0x34)
        val SKIN_LIGHT = Color.rgb(0xD8, 0x9E, 0x76)
        val HAIR = Color.rgb(0x1C, 0x12, 0x10)
        val HAIR_SHINE = Color.rgb(0x4E, 0x36, 0x30)
        val SKIRT = Color.rgb(0xFF, 0xC2, 0x2E)
        val SKIRT_DARK = Color.rgb(0xE0, 0x96, 0x10)
        val SKIRT_LIGHT = Color.rgb(0xFF, 0xDC, 0x6E)
        val BORDER = Color.rgb(0xD8, 0x1F, 0x6C)
        val BORDER_DARK = Color.rgb(0x9C, 0x10, 0x4C)
        val ZARI = Color.rgb(0xFF, 0xD7, 0x4A)
        val BLOUSE = Color.rgb(0x2F, 0x52, 0xD0)
        val BLOUSE_DARK = Color.rgb(0x1E, 0x36, 0x9A)
        val GOLD = Color.rgb(0xF2, 0xB8, 0x22)
        val SILVER = Color.rgb(0xD8, 0xDC, 0xE4)
        val JASMINE = Color.rgb(0xFF, 0xFF, 0xF4)
        val JASMINE_GREEN = Color.rgb(0x6C, 0xA8, 0x3C)
        val TASSEL = Color.rgb(0xE0, 0x1E, 0x3A)
        val BINDI = Color.rgb(0xD0, 0x10, 0x30)
        val BRASS = Color.rgb(0xE0, 0xA8, 0x30)
        val BRASS_DARK = Color.rgb(0xA8, 0x74, 0x14)
        val SANDAL = Color.rgb(0xA8, 0x5A, 0x2A)
        /** The rangoli colours (powder, petals, the floor ring and the screen kolam all use these). */
        val COLOURS = intArrayOf(Color.rgb(0xFF, 0x3D, 0x7F), Color.rgb(0xFF, 0x8A, 0x1C), Color.rgb(0xFF, 0xD2, 0x2E),
            Color.rgb(0x2E, 0xC4, 0x6A), Color.rgb(0x2E, 0x9C, 0xF0), Color.rgb(0x9B, 0x4D, 0xE8))
        val MARIGOLD = Color.rgb(0xFF, 0x9A, 0x10)
        val ROSE = Color.rgb(0xF0, 0x3A, 0x6A)
    }
    override val skin = SKIN
    override val skinShade = SKIN_SHADE
    override val hair = HAIR

    private val faceOval = Path().apply {
        moveTo(0f, -66f)
        cubicTo(17f, -66f, 27f, -54f, 27f, -38f)
        cubicTo(27f, -24f, 16f, -12f, 0f, -8.5f)
        cubicTo(-16f, -12f, -27f, -24f, -27f, -38f)
        cubicTo(-27f, -54f, -17f, -66f, 0f, -66f)
        close()
    }
    private var faceShader: Shader? = null
    private val pt = FloatArray(4)

    private fun h(i: Int): Float { var x = i * 374761393 + 668265263; x = (x xor (x ushr 13)) * 1274126177; return ((x xor (x ushr 16)) and 0xFFFF) / 65535f }

    override fun drawJets(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit

    override fun drawBehind(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        if (p.dvSmoke > 0.02f) drawColourRing(c, rig, p, t)
        pushBody(c, rig, p)
        c.save(); c.concat(rig.head)
        // back hair behind the face
        fill.shader = null; fill.color = HAIR
        oval.set(-30f, -70f, 30f, -22f); c.drawOval(oval, fill)
        drawBraid(c, p, t)
        if (on("jasmine")) drawJasmineArc(c)
        c.restore()
    }

    /** One long plait hanging down behind her right shoulder: overlapping plait lobes, jasmine along the top, a red tassel. */
    private fun drawBraid(c: Canvas, p: Pose, t: Float) {
        val sw = (anim?.appendageAngle(Appendage.HAIR) ?: 0f) * 0.6f + 3f * sin(t * 2.3f) + 18f * p.dvClone
        c.save(); c.translate(14f, -40f); c.rotate(-8f + sw)
        val n = 7
        for (i in 0 until n) {
            val y = 6f + i * 9.5f
            val w = 9.5f - i * 0.75f
            val off = if (i % 2 == 0) -1.6f else 1.6f
            fill.shader = null; fill.color = HAIR
            oval.set(off - w, y - 6.5f, off + w, y + 6.5f); c.drawOval(oval, fill)
            outline.strokeWidth = 1.4f; c.drawOval(oval, outline); outline.strokeWidth = OW
            stroke.shader = null; stroke.color = HAIR_SHINE; stroke.strokeWidth = 1.2f
            c.drawLine(off - w * 0.5f, y - 2.5f, off + w * 0.3f, y + 2.5f, stroke)
        }
        val endY = 6f + n * 9.5f
        // tassel (kunjalam): a gold cap and red tufts that swing a beat behind
        fill.color = GOLD; oval.set(-4.5f, endY - 6f, 4.5f, endY + 1f); c.drawOval(oval, fill); c.drawOval(oval, outline)
        c.save(); c.translate(0f, endY); c.rotate(sw * 0.8f)
        fill.color = TASSEL
        for (k in -1..1) {
            tmp.reset(); tmp.moveTo(k * 2.5f - 2f, 0f); tmp.quadTo(k * 4f, 9f, k * 3f, 14f); tmp.quadTo(k * 1.5f + 1.5f, 9f, k * 2.5f + 2f, 0f); tmp.close()
            c.drawPath(tmp, fill)
        }
        outline.strokeWidth = 1.2f
        tmp.reset(); tmp.moveTo(-5f, 0f); tmp.quadTo(-6f, 10f, -3f, 15f); tmp.lineTo(3f, 15f); tmp.quadTo(6f, 10f, 5f, 0f); c.drawPath(tmp, outline)
        outline.strokeWidth = OW
        c.restore()
        if (on("jasmine")) {   // the jasmine string runs down the top of the plait
            for (i in 0 until 9) {
                val y = 2f + i * 5.2f
                val x = 8.5f - i * 0.35f
                fill.color = JASMINE_GREEN; c.drawCircle(x - 1.5f, y + 1.5f, 1.1f, fill)
                fill.color = JASMINE; oval.set(x - 2.4f, y - 3.2f, x + 2.4f, y + 3.2f); c.drawOval(oval, fill)
                outline.strokeWidth = 0.9f; c.drawOval(oval, outline); outline.strokeWidth = OW
            }
        }
        c.restore()
    }

    /** A crescent of jasmine buds pinned at the back of her head; only the part outside the head shows. */
    private fun drawJasmineArc(c: Canvas) {
        for (i in 0 until 9) {
            val a = Math.toRadians((-70.0 + i * 13.0)).toFloat()
            val x = 30.5f * cos(a); val y = -42f + 30.5f * sin(a)
            fill.shader = null; fill.color = JASMINE_GREEN; c.drawCircle(x * 0.94f, y + 1f, 1.3f, fill)
            fill.color = JASMINE
            c.save(); c.translate(x, y); c.rotate(Math.toDegrees(a.toDouble()).toFloat() + 90f)
            oval.set(-2.6f, -3.6f, 2.6f, 3.6f); c.drawOval(oval, fill)
            outline.strokeWidth = 0.9f; c.drawOval(oval, outline); outline.strokeWidth = OW
            c.restore()
        }
    }

    override fun drawLegs(c: Canvas, rig: MonkeyRig) {
        limb(c, rig.legL, LEG, 8f, SKIN, true); limb(c, rig.legR, LEG, 8f, SKIN, true)
        limb(c, rig.legL, LEG, 8f, SKIN, false); limb(c, rig.legR, LEG, 8f, SKIN, false)
        for ((i, m) in arrayOf(rig.legL, rig.legR).withIndex()) {
            val s = if (i == 0) -1f else 1f
            blob(c, m, s * 1.5f, LEG + 2f, 7.5f, 4.5f, SKIN)   // bare feet
            c.save(); c.concat(m)
            // sandal strap
            stroke.shader = null; stroke.color = SANDAL; stroke.strokeWidth = 2.2f
            c.drawLine(s * 1.5f - 5f, LEG + 2.5f, s * 1.5f + 5f, LEG + 2.5f, stroke)
            fill.shader = null; fill.color = SANDAL; oval.set(s * 1.5f - 8.5f, LEG + 5.2f, s * 1.5f + 8.5f, LEG + 7.6f); c.drawRoundRect(oval, 1.2f, 1.2f, fill)
            // silver anklet (kolusu) with little bells
            stroke.color = SILVER; stroke.strokeWidth = 1.6f
            c.drawLine(-4.8f, LEG - 3.5f, 4.8f, LEG - 3.5f, stroke)
            fill.color = SILVER
            for (k in -1..1) c.drawCircle(k * 3.2f, LEG - 1.8f, 1.1f, fill)
            c.restore()
        }
    }

    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        val p = pose
        c.save(); c.concat(rig.hips)
        // neck: from under the chin (head lifted by Rangu.NECK_LIFT) down into the blouse
        val neckTop = MonkeyRig.NECK_Y + p.headY - 10f
        fill.shader = null; fill.color = SKIN_SHADE
        oval.set(-6.5f, neckTop, 6.5f, -54f); c.drawRoundRect(oval, 4f, 4f, fill); c.drawRoundRect(oval, 4f, 4f, outline)
        fill.color = SKIN; oval.set(-4.6f, neckTop + 4f, 4.6f, -55f); c.drawRoundRect(oval, 3f, 3f, fill)
        // blouse
        c.save(); c.scale(0.82f, 1f)
        fill.shader = null; fill.color = BLOUSE; c.drawPath(suit, fill); c.drawPath(suit, outline)
        stroke.shader = null; stroke.color = GOLD; stroke.strokeWidth = 2.2f
        tmp.reset(); tmp.moveTo(-9f, -59f); tmp.quadTo(0f, -50f, 9f, -59f); c.drawPath(tmp, stroke)   // gold neckline
        c.restore()
        // the pavadai: a long flared silk skirt from the waist to the ankles
        val flare = p.dvClone.coerceIn(0f, 1f)
        val sway = ((p.legLSwing + p.legRSwing) * 0.12f).coerceIn(-6f, 6f) + 3f * flare * sin(now * 14f)
        val top = -16f; val bot = 28f - 7f * flare
        val tw = 18.5f; val bw = 29f + 15f * flare
        tmp.reset()
        tmp.moveTo(-tw, top)
        tmp.cubicTo(-tw - 3f, top + 14f, -bw + sway - 1f, bot - 12f, -bw + sway, bot)
        val scallops = 6
        for (i in 0 until scallops) {   // soft pleat scallops along the hem
            val x0 = -bw + sway + (2f * bw) * i / scallops
            val x1 = -bw + sway + (2f * bw) * (i + 1) / scallops
            tmp.quadTo((x0 + x1) / 2f, bot + 3.2f, x1, bot)
        }
        tmp.cubicTo(bw + sway - 1f, bot - 12f, tw + 3f, top + 14f, tw, top)
        tmp.close()
        if (skirtShader == null) skirtShader = android.graphics.LinearGradient(-30f, 0f, 30f, 0f, intArrayOf(SKIRT_DARK, SKIRT_LIGHT, SKIRT, SKIRT_DARK), floatArrayOf(0f, 0.35f, 0.65f, 1f), Shader.TileMode.CLAMP)
        fill.shader = skirtShader; c.drawPath(tmp, fill); fill.shader = null
        // pleat lines
        stroke.shader = null; stroke.color = SKIRT_DARK; stroke.strokeWidth = 1.2f
        for (i in 1 until scallops) {
            val k = i / scallops.toFloat()
            c.drawLine(-tw + 2f * tw * k, top + 4f, -bw + sway + 2f * bw * k, bot - 9f, stroke)
        }
        // border: magenta band with a gold zari line and little gold mango motifs
        c.save(); c.clipPath(tmp)
        fill.color = BORDER; c.drawRect(-60f, bot - 9f, 60f, bot + 6f, fill)
        fill.color = ZARI; c.drawRect(-60f, bot - 9.5f, 60f, bot - 7.6f, fill); c.drawRect(-60f, bot - 1.6f, 60f, bot - 0.4f, fill)
        for (i in -6..6) {
            val x = i * 6f + sway * 0.8f
            oval.set(x - 1.6f, bot - 6.2f, x + 1.6f, bot - 2.6f); c.drawOval(oval, fill)
        }
        c.restore()
        c.drawPath(tmp, outline)
        // waistband
        fill.color = BORDER; oval.set(-19.5f, top - 2.5f, 19.5f, top + 3f); c.drawRoundRect(oval, 2f, 2f, fill)
        fill.color = ZARI; c.drawRect(-19f, top - 0.3f, 19f, top + 0.9f, fill)
        outline.strokeWidth = 1.6f; c.drawRoundRect(oval, 2f, 2f, outline); outline.strokeWidth = OW
        c.restore()
    }
    private var skirtShader: Shader? = null

    override fun drawArms(c: Canvas, rig: MonkeyRig) {
        for (u in arrayOf(rig.armLUpper, rig.armRUpper)) limb(c, u, rig.upperLen, 7.5f, SKIN, true)
        for (f in arrayOf(rig.armLFore, rig.armRFore)) limb(c, f, rig.foreLen, 6.5f, SKIN, true)
        for (u in arrayOf(rig.armLUpper, rig.armRUpper)) limb(c, u, rig.upperLen, 7.5f, SKIN, false)
        for (f in arrayOf(rig.armLFore, rig.armRFore)) limb(c, f, rig.foreLen, 6.5f, SKIN, false)
        for (u in arrayOf(rig.armLUpper, rig.armRUpper)) {   // puff sleeves with a gold edge
            blob(c, u, 0f, 5.5f, 8.5f, 8f, BLOUSE)
            c.save(); c.concat(u); stroke.shader = null; stroke.color = GOLD; stroke.strokeWidth = 1.8f
            oval.set(-7.5f, 8f, 7.5f, 14.5f); c.drawArc(oval, 10f, 160f, false, stroke); c.restore()
        }
        for (f in arrayOf(rig.armLFore, rig.armRFore)) {
            blob(c, f, 0f, rig.foreLen + 1.5f, 4.8f, 4.8f, SKIN)
            c.save(); c.concat(f)   // gold bangles
            stroke.shader = null; stroke.color = GOLD; stroke.strokeWidth = 1.7f
            c.drawLine(-4.2f, rig.foreLen - 4.5f, 4.2f, rig.foreLen - 4.5f, stroke)
            stroke.color = BORDER; c.drawLine(-4.2f, rig.foreLen - 2.6f, 4.2f, rig.foreLen - 2.6f, stroke)
            c.restore()
        }
        if (on("bowl")) drawBowl(c, rig)
    }

    /** A little brass bowl of pink rangoli powder in her left hand. */
    private fun drawBowl(c: Canvas, rig: MonkeyRig) {
        c.save(); c.concat(rig.armLFore); c.translate(0f, rig.foreLen + 4.5f)
        val wf = rig.armLFore; wf.getValues(mv)
        val ang = Math.toDegrees(kotlin.math.atan2(mv[3].toDouble(), mv[0].toDouble())).toFloat()
        c.rotate(-ang)   // the bowl stays upright whatever the arm does
        fill.shader = null; fill.color = COLOURS[0]
        oval.set(-7f, -6.5f, 7f, 1.5f); c.drawOval(oval, fill)                     // the powder mound
        fill.color = Color.argb(150, 255, 255, 255); c.drawCircle(-2f, -3.5f, 1.4f, fill)
        fill.color = BRASS
        tmp.reset(); tmp.moveTo(-9f, -1.5f); tmp.quadTo(-8.5f, 7f, 0f, 7.5f); tmp.quadTo(8.5f, 7f, 9f, -1.5f); tmp.close()
        c.drawPath(tmp, fill); outline.strokeWidth = 1.5f; c.drawPath(tmp, outline)
        fill.color = BRASS_DARK; oval.set(-9.5f, -3f, 9.5f, 0f); c.drawOval(oval, fill); c.drawOval(oval, outline); outline.strokeWidth = OW
        fill.color = COLOURS[0]; oval.set(-8f, -3.2f, 8f, -0.6f); c.drawOval(oval, fill)
        c.restore()
    }
    private val mv = FloatArray(9)

    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) {
        // ears with gold jhumkas (little bells that swing)
        val jsw = (anim?.appendageAngle(Appendage.HAIR) ?: 0f) * 0.4f + 4f * sin(t * 3.3f)
        for (s in intArrayOf(-1, 1)) {
            fill.shader = null; fill.color = SKIN
            oval.set(s * 26.5f - 4f, -42f, s * 26.5f + 4f, -32f); c.drawOval(oval, fill)
            outline.strokeWidth = 1.4f; c.drawOval(oval, outline)
            if (on("jhumka")) {
                c.save(); c.translate(s * 26.5f, -31f); c.rotate(jsw * s)
                fill.color = GOLD; c.drawCircle(0f, 0f, 1.5f, fill)
                tmp.reset(); tmp.moveTo(-3.6f, 6.5f); tmp.quadTo(-3.6f, 1.6f, 0f, 1.6f); tmp.quadTo(3.6f, 1.6f, 3.6f, 6.5f); tmp.close()
                c.drawPath(tmp, fill); outline.strokeWidth = 1.1f; c.drawPath(tmp, outline)
                fill.color = BORDER; c.drawCircle(0f, 4f, 0.9f, fill)
                fill.color = GOLD; for (k in -1..1) c.drawCircle(k * 2.2f, 7.6f, 0.9f, fill)
                c.restore()
            }
            outline.strokeWidth = OW
        }
        // face
        if (faceShader == null) faceShader = RadialGradient(-6f, -46f, 40f, intArrayOf(SKIN_LIGHT, SKIN, SKIN_SHADE), floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP)
        fill.shader = faceShader; c.drawPath(faceOval, fill); fill.shader = null
        outline.strokeWidth = 2f; c.drawPath(faceOval, outline); outline.strokeWidth = OW
        // hair: smooth, parted in the middle, combed back into the braid
        fill.color = HAIR
        tmp.reset(); tmp.moveTo(-28.5f, -36f)
        tmp.cubicTo(-31f, -62f, -16f, -72.5f, 0f, -72.5f)
        tmp.cubicTo(16f, -72.5f, 31f, -62f, 28.5f, -36f)
        tmp.quadTo(26f, -52f, 14f, -58f)
        tmp.quadTo(6f, -61f, 0.6f, -63.5f)
        tmp.lineTo(-0.6f, -63.5f)
        tmp.quadTo(-6f, -61f, -14f, -58f)
        tmp.quadTo(-26f, -52f, -28.5f, -36f); tmp.close()
        c.drawPath(tmp, fill); outline.strokeWidth = 1.6f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        stroke.shader = null; stroke.color = HAIR_SHINE; stroke.strokeWidth = 1.6f
        tmp.reset(); tmp.moveTo(-17f, -66f); tmp.quadTo(-9f, -69.5f, -3f, -68f); c.drawPath(tmp, stroke)
        tmp.reset(); tmp.moveTo(5f, -68.5f); tmp.quadTo(12f, -69f, 18f, -65f); c.drawPath(tmp, stroke)
        stroke.color = SKIN_SHADE; stroke.strokeWidth = 1.1f; c.drawLine(0f, -64f, 0f, -71.5f, stroke)   // the parting
        // bindi: a red dot with a tiny white dot above
        if (on("bindi")) {
            fill.color = BINDI; c.drawCircle(p.lookX * 0.3f, -44.5f, 1.9f, fill)
            fill.color = Color.WHITE; c.drawCircle(p.lookX * 0.3f, -48f, 0.7f, fill)
        }
    }
    override fun drawCheeks(c: Canvas, p: Pose) = cuteGirlCheeks(c, p)
    override fun drawEyes(c: Canvas, p: Pose) = cuteGirlEyes(c, p)
    override fun drawBrows(c: Canvas, p: Pose) = cuteGirlBrows(c, p, HAIR)
    override fun drawNose(c: Canvas, p: Pose) = cuteGirlNose(c, p, SKIN_SHADE)
    override fun drawMouth(c: Canvas, p: Pose) = cuteGirlMouth(c, p)

    override fun drawFront(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        popBody(c)
        if (p.dvAura > 0.02f) drawPowder(c, rig, p, t)
        if (p.surfSpray > 0.02f) drawPetals(c, rig, p, t)
    }

    /** Rig units → canvas px, from the hips matrix. */
    private fun unit(rig: MonkeyRig): Float {
        pt[0] = 0f; pt[1] = 0f; pt[2] = 10f; pt[3] = 0f; rig.hips.mapPoints(pt)
        return hypot(pt[2] - pt[0], pt[3] - pt[1]) / 10f
    }

    /** A thin stream of coloured powder trickling from her pinched right fingers. */
    private fun drawPowder(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        val u = unit(rig); rig.handPoint(false, pt)
        val hx = pt[0]; val hy = pt[1] + 3f * u
        fill.shader = null
        for (i in 0 until 14) {
            val ph = (t * 1.8f + i / 14f) % 1f
            val col = COLOURS[(i + (t * 2f).toInt()) % COLOURS.size]
            fill.color = col; fill.alpha = (235 * p.dvAura * (1f - ph * 0.6f)).toInt()
            val x = hx + (h(i) - 0.5f) * 6f * u * ph + 2f * u * sin(t * 6f + i)
            val y = hy + ph * 30f * u
            c.drawCircle(x, y, (1.2f + 0.8f * h(i + 40)) * u, fill)
        }
        fill.alpha = 255
    }

    /** Marigold, rose and jasmine petals: tossed up from her hand, then fluttering down around her. */
    private fun drawPetals(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        val u = unit(rig); val k = p.dvSpell.coerceIn(0f, 1f)
        rig.handPoint(false, pt); val hx = pt[0]; val hy = pt[1]
        pt[0] = 0f; pt[1] = MonkeyRig.HEAD_CY - MonkeyRig.HEAD_R - 26f; rig.head.mapPoints(pt)
        val topY = pt[1]
        pt[0] = 0f; pt[1] = -MonkeyRig.HIP_Y; rig.hips.mapPoints(pt)
        val cx = pt[0]; val floorY = pt[1]
        for (i in 0 until 22) {
            val d = h(i) * 0.12f                       // each petal leaves a moment apart
            val q = ((k - d) / 0.88f).coerceIn(0f, 1f)
            if (q <= 0f) continue
            val spread = (h(i + 7) - 0.5f) * 76f * u
            val up = (q / 0.28f).coerceAtMost(1f)
            val fall = ((q - 0.28f) / 0.72f).coerceIn(0f, 1f)
            val ux = hx + (cx + spread * 0.5f - hx) * up
            val uy = hy + (topY - h(i + 3) * 14f * u - hy) * (1f - (1f - up) * (1f - up))
            val x = ux + spread * 0.5f * fall + 7f * u * sin(t * 3.2f + i * 1.7f) * fall
            val y = uy + (floorY - uy) * fall
            val col = when (i % 3) { 0 -> MARIGOLD; 1 -> ROSE; else -> JASMINE }
            fill.shader = null; fill.color = col; fill.alpha = (255 * p.surfSpray * (if (fall > 0.92f) (1f - fall) / 0.08f else 1f)).toInt()
            c.save(); c.translate(x, y); c.rotate(t * 160f * (if (i % 2 == 0) 1f else -1f) + i * 40f)
            oval.set(-3.4f * u, -2f * u, 3.4f * u, 2f * u); c.drawOval(oval, fill)
            if (col == JASMINE) { stroke.shader = null; stroke.color = Color.rgb(0xC8, 0xC8, 0xB0); stroke.alpha = fill.alpha; stroke.strokeWidth = 0.6f * u; c.drawOval(oval, stroke); stroke.alpha = 255 }
            c.restore()
        }
        fill.alpha = 255
    }

    /** A ring of rangoli colours drawn on the floor round her feet as she twirls (segments appear one by one). */
    private fun drawColourRing(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        val u = unit(rig)
        pt[0] = 0f; pt[1] = -MonkeyRig.HIP_Y; rig.hips.mapPoints(pt)
        val cx = pt[0]; val cy = pt[1] + 2f * u
        val a = p.dvSmoke.coerceIn(0f, 1f)
        val segs = 12
        val shown = (segs * (a * 1.15f)).toInt().coerceAtMost(segs)
        stroke.shader = null; stroke.strokeWidth = 5.5f * u; stroke.strokeCap = android.graphics.Paint.Cap.ROUND
        oval.set(cx - 44f * u, cy - 9f * u, cx + 44f * u, cy + 9f * u)
        for (i in 0 until shown) {
            stroke.color = COLOURS[i % COLOURS.size]; stroke.alpha = (230 * a).toInt()
            c.drawArc(oval, i * 30f + 3f, 24f, false, stroke)
        }
        fill.shader = null; fill.color = Color.WHITE; fill.alpha = (220 * a).toInt()
        for (i in 0 until shown) {
            val ang = Math.toRadians(i * 30.0 + 15.0)
            c.drawCircle(cx + 44f * u * cos(ang).toFloat(), cy + 9f * u * sin(ang).toFloat(), 1.4f * u, fill)
        }
        stroke.alpha = 255; fill.alpha = 255
    }
}

object RangoliPeek : PeekFace("rangoli") {
    override val wardrobeShown = setOf("jasmine", "bindi")
    override fun drawFace(c: Canvas, wear: Wear?, s: State) {
        val tw = s.tw; val cy = s.cy
        val bob = if (s.peeking) sin(s.t * 6f) * 0.08f * tw else 0f
        // the braid hanging down behind, with jasmine
        fill(RangoliRenderer.HAIR)
        for (k in 0..4) c.drawCircle(-0.46f * tw, cy + (0.1f + k * 0.2f) * tw + bob, (0.13f - k * 0.012f) * tw, paint)
        fill(RangoliRenderer.TASSEL); c.drawCircle(-0.47f * tw, cy + 1.08f * tw + bob, 0.07f * tw, paint)
        if ((wear?.has("jasmine") != false)) { fill(RangoliRenderer.JASMINE); for (k in 0..3) c.drawCircle(-0.36f * tw, cy + (0.02f + k * 0.2f) * tw + bob, 0.045f * tw, paint) }
        fill(RangoliRenderer.HAIR); r.set(-0.47f * tw, cy - 0.58f * tw + bob, 0.47f * tw, cy + 0.2f * tw + bob); c.drawOval(r, paint)
        fill(RangoliRenderer.SKIN); r.set(-0.42f * tw, cy - 0.44f * tw + bob, 0.42f * tw, cy + 0.46f * tw + bob); c.drawOval(r, paint)
        fill(RangoliRenderer.HAIR); r.set(-0.44f * tw, cy - 0.56f * tw + bob, 0.44f * tw, cy - 0.2f * tw + bob); c.drawArc(r, 180f, 180f, true, paint)
        if ((wear?.has("bindi") != false)) { fill(RangoliRenderer.BINDI); c.drawCircle(0.06f * tw + s.look * 0.3f, cy - 0.12f * tw + bob, 0.035f * tw, paint) }
        for (i in 0..1) {
            val y = eyeY(s, i) + bob
            fill(Color.rgb(0x2A, 0x18, 0x10)); c.drawCircle(0.25f * tw + s.look * 0.5f, y, if (s.blink) 0.02f * tw else 0.08f * tw, paint)
        }
    }
}
