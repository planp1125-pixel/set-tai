package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.RadialGradient
import android.graphics.Shader
import com.combo.monkeycompanion.character.Wear
import kotlin.math.cos
import kotlin.math.sin

/**
 * v10.103 Skully (id "skeleton"): an ORIGINAL cute, silly little skeleton, a Halloween toy rather than anything
 * scary. A big round ivory skull with soft eye sockets and little glowing eyes, a heart-shaped nose hole, a goofy
 * toothy grin, a red bow tie, a wobbly spine and ribcage, bone arms and legs with knobbly ends.
 * Pose slots he reads: dvAura = a green glow-in-the-dark aura (dance / night), dvPortal = collapsed into a pile of
 * bones (0 = together, 1 = a heap on the floor), dvSpell = skull on backwards (shows the back of the skull),
 * dvClone = music notes popping off him while he dances. [night] makes his bones glow green. No RNG.
 */
class SkeletonRenderer : HumanRenderer() {
    companion object {
        val BONE = Color.rgb(0xF6, 0xF1, 0xE4)
        val BONE_SHADE = Color.rgb(0xD6, 0xCC, 0xB4)
        val BONE_LIGHT = Color.rgb(0xFF, 0xFD, 0xF6)
        val SOCKET = Color.rgb(0x3A, 0x2E, 0x4A)
        val PUPIL = Color.rgb(0x7C, 0xF0, 0xB0)
        val BOW = Color.rgb(0xE0, 0x24, 0x4A)
        val GHOST_GREEN = Color.rgb(0x8C, 0xFF, 0xB8)
    }
    override val skin = BONE
    override val skinShade = BONE_SHADE
    override val hair = BONE
    /** Dark mode: the bones glow green like a glow-in-the-dark toy. */
    var night = false
    private var skullShader: Shader? = null
    private val pt = FloatArray(2)

    override fun drawJets(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit
    private fun on(id: String) = wear == null || has(id)

    private fun scatter(c: Canvas, rig: MonkeyRig, m: Matrix, dx: Float, dy: Float, rot: Float) {
        val a = pose.dvPortal
        if (a <= 0.001f) return
        pt[0] = 0f; pt[1] = 0f; m.mapPoints(pt)
        c.translate(dx * a * rig.scale, dy * a * rig.scale); c.rotate(rot * a, pt[0], pt[1])
    }

    private fun glowA(): Float = maxOf(pose.dvAura, if (night) 0.6f else 0f)

    /** A cartoon bone along +y from 0 to [len]: a shaft with two knobs at each end. */
    private fun bone(c: Canvas, m: Matrix, len: Float, w: Float) {
        c.save(); c.concat(m)
        val g = glowA()
        if (g > 0.02f) { stroke.shader = null; stroke.color = GHOST_GREEN; stroke.alpha = (110 * g).toInt(); stroke.strokeWidth = w + 9f; c.drawLine(0f, 0f, 0f, len, stroke); stroke.alpha = 255 }
        stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = w + 2 * OW; c.drawLine(0f, 2f, 0f, len - 2f, stroke)
        fill.shader = null
        for (y in floatArrayOf(0f, len)) for (s in intArrayOf(-1, 1)) { fill.color = BONE; c.drawCircle(s * w * 0.45f, y, w * 0.62f, fill); c.drawCircle(s * w * 0.45f, y, w * 0.62f, outline) }
        stroke.color = BONE; stroke.strokeWidth = w; c.drawLine(0f, 0f, 0f, len, stroke)
        for (y in floatArrayOf(0f, len)) for (s in intArrayOf(-1, 1)) { fill.color = BONE; c.drawCircle(s * w * 0.45f, y, w * 0.62f - 1f, fill) }
        stroke.color = BONE_SHADE; stroke.strokeWidth = 1.4f; c.drawLine(w * 0.22f, 3f, w * 0.22f, len - 3f, stroke)
        c.restore()
    }

    override fun drawLegs(c: Canvas, rig: MonkeyRig) {
        for ((i, m) in arrayOf(rig.legL, rig.legR).withIndex()) {
            val sgn = if (i == 0) -1f else 1f
            c.save(); scatter(c, rig, m, sgn * 18f, 18f, sgn * 85f)
            bone(c, m, MonkeyRig.LEG - 3f, 5.5f)
            // a little foot bone
            c.save(); c.concat(m)
            fill.shader = null; fill.color = BONE; oval.set(-7f + sgn * 3f, MonkeyRig.LEG - 3f, 7f + sgn * 3f, MonkeyRig.LEG + 5f)
            c.drawRoundRect(oval, 4f, 4f, fill); c.drawRoundRect(oval, 4f, 4f, outline)
            stroke.shader = null; stroke.color = BONE_SHADE; stroke.strokeWidth = 1.2f
            for (k in 0..2) c.drawLine(-3f + sgn * 3f + k * 3f, MonkeyRig.LEG + 1f, -3f + sgn * 3f + k * 3f, MonkeyRig.LEG + 4f, stroke)
            c.restore(); c.restore()
        }
    }

    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        val p = pose
        // spine + pelvis (they drop straight down into the pile)
        c.save(); scatter(c, rig, rig.hips, -2f, 30f, 70f)
        c.save(); c.concat(rig.hips)
        val g = glowA()
        if (g > 0.02f) { fill.shader = null; fill.color = GHOST_GREEN; fill.alpha = (70 * g).toInt(); oval.set(-26f, -62f, 26f, 2f); c.drawOval(oval, fill); fill.alpha = 255 }
        // spine: a stack of little vertebrae
        for (k in 0..6) {
            val y = -56f + k * 7.6f
            fill.shader = null; fill.color = BONE; oval.set(-4.5f, y - 2.8f, 4.5f, y + 2.8f); c.drawRoundRect(oval, 2.5f, 2.5f, fill)
            outline.strokeWidth = 1.4f; c.drawRoundRect(oval, 2.5f, 2.5f, outline)
        }
        // pelvis: a soft butterfly
        fill.color = BONE
        tmp.reset(); tmp.moveTo(0f, -10f)
        tmp.cubicTo(-8f, -14f, -20f, -12f, -19f, -4f); tmp.cubicTo(-18f, 3f, -8f, 4f, -3f, 0f)
        tmp.lineTo(3f, 0f); tmp.cubicTo(8f, 4f, 18f, 3f, 19f, -4f); tmp.cubicTo(20f, -12f, 8f, -14f, 0f, -10f); tmp.close()
        c.drawPath(tmp, fill); outline.strokeWidth = 1.8f; c.drawPath(tmp, outline)
        fill.color = BONE_SHADE; c.drawCircle(-10f, -5f, 2.6f, fill); c.drawCircle(10f, -5f, 2.6f, fill)
        c.restore(); c.restore()
        // the ribcage (it tumbles off sideways)
        c.save(); scatter(c, rig, rig.hips, 20f, 34f, -60f)
        c.save(); c.concat(rig.hips)
        stroke.shader = null
        for (k in 0..3) {
            val y = -50f + k * 8f
            val wdt = 19f - k * 1.8f
            for (s in intArrayOf(-1, 1)) {
                tmp.reset(); tmp.moveTo(s * 3f, y); tmp.cubicTo(s * (wdt + 2f), y - 4f, s * (wdt + 3f), y + 6f, s * (wdt - 4f), y + 7f)
                stroke.color = OUTLINE; stroke.strokeWidth = 6.4f; c.drawPath(tmp, stroke)
                stroke.color = BONE; stroke.strokeWidth = 3.8f; c.drawPath(tmp, stroke)
            }
        }
        // collarbones
        for (s in intArrayOf(-1, 1)) { stroke.color = OUTLINE; stroke.strokeWidth = 6f; c.drawLine(s * 3f, -55f, s * 20f, -52f, stroke); stroke.color = BONE; stroke.strokeWidth = 3.6f; c.drawLine(s * 3f, -55f, s * 20f, -52f, stroke) }
        // the red bow tie
        if (on("bowtie")) {
            fill.shader = null; fill.color = BOW
            for (s in intArrayOf(-1, 1)) { tmp.reset(); tmp.moveTo(0f, -51f); tmp.lineTo(s * 10f, -56f); tmp.lineTo(s * 10f, -45f); tmp.close(); c.drawPath(tmp, fill); outline.strokeWidth = 1.6f; c.drawPath(tmp, outline) }
            c.drawCircle(0f, -51f, 3f, fill); c.drawCircle(0f, -51f, 3f, outline)
            fill.color = Color.argb(140, 255, 255, 255); c.drawCircle(-6f, -53f, 1.2f, fill)
        }
        outline.strokeWidth = OW
        c.restore(); c.restore()
        // music notes popping off while he dances
        if (p.dvClone > 0.02f) {
            pt[0] = 0f; pt[1] = -40f; rig.hips.mapPoints(pt)
            for (k in 0 until 4) {
                val ph = (now * 0.8f + k / 4f) % 1f
                val x = pt[0] + (if (k % 2 == 0) -1f else 1f) * (30f + 26f * ph) * rig.scale
                val y = pt[1] - (10f + 70f * ph) * rig.scale
                note(c, x, y, 5f * rig.scale, (255 * p.dvClone * (1f - ph)).toInt(), k)
            }
        }
    }

    private fun note(c: Canvas, x: Float, y: Float, sz: Float, a: Int, k: Int) {
        val col = intArrayOf(Color.rgb(0xFF, 0x5A, 0x9A), Color.rgb(0x5A, 0xB4, 0xFF), Color.rgb(0xFF, 0xC2, 0x30), Color.rgb(0x7C, 0xE0, 0x7A))[k % 4]
        fill.shader = null; fill.color = col; fill.alpha = a; oval.set(x - sz, y - sz * 0.7f, x + sz, y + sz * 0.7f); c.drawOval(oval, fill)
        stroke.shader = null; stroke.color = col; stroke.alpha = a; stroke.strokeWidth = sz * 0.35f
        c.drawLine(x + sz * 0.85f, y, x + sz * 0.85f, y - sz * 3f, stroke); c.drawLine(x + sz * 0.85f, y - sz * 3f, x + sz * 2f, y - sz * 2.2f, stroke)
        fill.alpha = 255; stroke.alpha = 255
    }

    override fun drawArms(c: Canvas, rig: MonkeyRig) {
        for ((i, pair) in arrayOf(rig.armLUpper to rig.armLFore, rig.armRUpper to rig.armRFore).withIndex()) {
            val sgn = if (i == 0) -1f else 1f
            c.save(); scatter(c, rig, pair.first, sgn * 34f, 40f, sgn * 140f)
            bone(c, pair.first, rig.upperLen, 4.6f); bone(c, pair.second, rig.foreLen, 4.2f)
            // a little bony hand: palm + three finger bones
            c.save(); c.concat(pair.second)
            val L = rig.foreLen + 3f
            fill.shader = null; fill.color = BONE; c.drawCircle(0f, L, 4.2f, fill); c.drawCircle(0f, L, 4.2f, outline)
            stroke.shader = null
            for (f in -1..1) {
                stroke.color = OUTLINE; stroke.strokeWidth = 4f; c.drawLine(f * 2.6f, L + 2f, f * 3.6f, L + 8f, stroke)
                stroke.color = BONE; stroke.strokeWidth = 2.2f; c.drawLine(f * 2.6f, L + 2f, f * 3.6f, L + 8f, stroke)
            }
            c.restore(); c.restore()
        }
    }

    /** How far the jaw has dropped this frame (rig units): it follows the talking mouth, so he clacks as he speaks. */
    private var jawDrop = 0f

    /**
     * The big round skull with a SEPARATE little jaw: the dome softens into chubby cheeks; the rounded jaw hangs under
     * it and drops when he talks or laughs (clack clack), showing a dark mouth and a pink tongue. Closed, the seam
     * between them is his smile. Plus a shine, faint seams and a bone clip.
     */
    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) {
        val g = glowA()
        if (g > 0.02f) { fill.shader = null; fill.color = GHOST_GREEN; fill.alpha = (90 * g).toInt(); c.drawCircle(0f, -36f, 42f, fill); fill.alpha = 255 }
        if (skullShader == null) skullShader = RadialGradient(-12f, -54f, 54f, intArrayOf(BONE_LIGHT, BONE, BONE_SHADE), floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP)
        val back = p.dvSpell > 0.5f
        val o = p.mouthOpen.coerceIn(0f, 1.2f)
        val d = 9.5f * o
        jawDrop = d
        val sm = p.mouthSmile.coerceIn(-1f, 1f)
        val dip = 4.5f + 2.5f * sm   // how much the smile seam curves down in the middle
        // 1. the mouth gap (behind the skull and the jaw) and the tongue
        if (!back && d > 0.6f) {
            fill.shader = null; fill.color = SOCKET
            oval.set(-15f, -17f, 15f, -11f + dip + d); c.drawOval(oval, fill)
        }
        // 2. the jaw: a rounded little chin whose top edge matches the smile seam; it wobbles a hair as it clacks
        c.save(); c.translate(0f, d); if (d > 0.6f) c.rotate(1.6f * sin(t * 38f) * o, 0f, -16f)
        tmp.reset(); tmp.moveTo(-20f, -17f)
        tmp.quadTo(0f, -17f + dip * 2f, 20f, -17f)
        tmp.cubicTo(20f, -6f, 12f, 0f, 0f, 0f)
        tmp.cubicTo(-12f, 0f, -20f, -6f, -20f, -17f); tmp.close()
        fill.shader = null; fill.color = BONE; c.drawPath(tmp, fill)
        fill.color = BONE_SHADE; fill.alpha = 110; oval.set(-10f, -5f, 10f, -1f); c.drawOval(oval, fill); fill.alpha = 255   // under-chin shade
        outline.strokeWidth = 2.2f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        if (!back && d > 2f) {   // the pink tongue resting on the jaw, peeking up into the open mouth
            val top = -17f + dip
            fill.color = Color.rgb(0xFF, 0x7A, 0x9A); oval.set(-6.5f, top - 4.5f, 6.5f, top + 2f); c.drawOval(oval, fill)
            outline.strokeWidth = 1.2f; c.drawOval(oval, outline); outline.strokeWidth = OW
            stroke.shader = null; stroke.color = Color.rgb(0xD8, 0x4A, 0x70); stroke.strokeWidth = 1f; c.drawLine(0f, top - 3.5f, 0f, top, stroke)
        }
        c.restore()
        // 3. the skull: dome to cheeks; its bottom edge is the smile seam
        tmp.reset(); tmp.moveTo(0f, -73f)
        tmp.cubicTo(24f, -73f, 37f, -58f, 36f, -38f)
        tmp.cubicTo(35.5f, -27f, 31f, -19f, 23f, -16.5f)
        tmp.quadTo(0f, -16.5f + dip * 2f, -23f, -16.5f)
        tmp.cubicTo(-31f, -19f, -35.5f, -27f, -36f, -38f)
        tmp.cubicTo(-37f, -58f, -24f, -73f, 0f, -73f); tmp.close()
        fill.shader = skullShader; c.drawPath(tmp, fill); fill.shader = null
        outline.strokeWidth = 2.4f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        // soft shading under the cheekbones and a cute shine on the dome
        fill.color = BONE_SHADE; fill.alpha = 120
        for (s in intArrayOf(-1, 1)) { oval.set(s * 24f - 5f, -27f, s * 24f + 5f, -20f); c.drawOval(oval, fill) }
        fill.color = Color.WHITE; fill.alpha = 200; oval.set(-24f, -66f, -10f, -56f); c.drawOval(oval, fill)
        fill.alpha = 230; c.drawCircle(-6f, -64f, 2.2f, fill); fill.alpha = 255
        if (p.dvSpell > 0.5f) {   // back of the skull: a seam down the middle and the bone clip from behind
            stroke.shader = null; stroke.color = BONE_SHADE; stroke.strokeWidth = 1.6f
            tmp.reset(); tmp.moveTo(0f, -72f); tmp.lineTo(2.5f, -64f); tmp.lineTo(-2.5f, -56f); tmp.lineTo(2.5f, -48f); tmp.lineTo(0f, -40f); c.drawPath(tmp, stroke)
            boneClip(c, -1f)
            return
        }
        // faint little seams on the side of the dome (skulls have them; drawn soft so they read as detail, not cracks)
        stroke.shader = null; stroke.color = BONE_SHADE; stroke.strokeWidth = 1.2f
        tmp.reset(); tmp.moveTo(22f, -66f); tmp.lineTo(25f, -62f); tmp.lineTo(23f, -58f); tmp.lineTo(27f, -54f); c.drawPath(tmp, stroke)
        boneClip(c, 1f)
    }

    /** A tiny bone-shaped hair clip on the top of his head (the "cute" detail). */
    private fun boneClip(c: Canvas, side: Float) {
        if (!on("bowtie")) return
        c.save(); c.translate(side * 17f, -68f); c.rotate(side * 28f)
        fill.shader = null
        for (pass in 0..1) {
            fill.color = if (pass == 0) OUTLINE else BOW
            val e = if (pass == 0) 1.4f else 0f
            c.drawRect(-6f - e * 0.3f, -1.8f - e, 6f + e * 0.3f, 1.8f + e, fill)
            for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) c.drawCircle(sx * 6.5f, sy * 2f, 2.6f + e, fill)
        }
        fill.color = Color.argb(150, 255, 255, 255); c.drawCircle(-5f, -2f, 1f, fill)
        c.restore()
    }

    /** Big round sockets holding big shiny cartoon eyes (two highlights), so he reads cute, not spooky. */
    override fun drawEyes(c: Canvas, p: Pose) {
        if (p.dvSpell > 0.5f) return
        val iris = if (night || p.dvAura > 0.3f) GHOST_GREEN else PUPIL
        for (s in intArrayOf(-1, 1)) {
            val ex = s * 13.5f; val ey = -39f
            fill.shader = null; fill.color = SOCKET
            // a soft rounded socket, slightly taller than wide
            oval.set(ex - 11f, ey - 12f, ex + 11f, ey + 10.5f); c.drawOval(oval, fill)
            if (p.eyesHappy > 0.5f || (s < 0 && p.wink > 0.5f)) {
                stroke.shader = null; stroke.color = iris; stroke.strokeWidth = 3f
                tmp.reset(); tmp.moveTo(ex - 6f, ey + 1.5f); tmp.quadTo(ex, ey - 6f, ex + 6f, ey + 1.5f); c.drawPath(tmp, stroke); continue
            }
            val open = p.eyeOpen.coerceIn(0.1f, 1.3f)
            if (open < 0.3f) { stroke.shader = null; stroke.color = iris; stroke.strokeWidth = 2.6f; c.drawLine(ex - 6f, ey, ex + 6f, ey, stroke); continue }
            val px = ex + p.lookX * 0.8f; val py = ey + p.lookY * 0.7f
            val ry = 7.2f * open
            // a soft glow, the big iris, a darker centre, then two sparkles
            fill.color = Color.argb(70, Color.red(iris), Color.green(iris), Color.blue(iris)); oval.set(px - 9f, py - ry - 2f, px + 9f, py + ry + 2f); c.drawOval(oval, fill)
            fill.color = iris; oval.set(px - 6.6f, py - ry, px + 6.6f, py + ry); c.drawOval(oval, fill)
            fill.color = Color.rgb(0x2E, 0x8A, 0x60); oval.set(px - 3.4f, py - ry * 0.55f, px + 3.4f, py + ry * 0.55f); c.drawOval(oval, fill)
            fill.color = Color.WHITE; c.drawCircle(px - 2.4f, py - ry * 0.42f, 2.4f, fill); c.drawCircle(px + 2.6f, py + ry * 0.45f, 1.1f, fill)
        }
    }

    override fun drawBrows(c: Canvas, p: Pose) {
        if (p.dvSpell > 0.5f || p.browAngle < 4f || p.eyesHappy > 0.5f) return
        for (s in intArrayOf(-1, 1)) {
            stroke.shader = null; stroke.color = BONE_SHADE; stroke.strokeWidth = 3f
            c.save(); c.translate(s * 13.5f, -55f); c.rotate(-s * p.browAngle); c.drawLine(-6f, 0f, 6f, 0f, stroke); c.restore()
        }
    }

    /** A little upside-down heart nose. */
    override fun drawNose(c: Canvas, p: Pose) {
        if (p.dvSpell > 0.5f) return
        fill.shader = null; fill.color = SOCKET
        tmp.reset(); tmp.moveTo(0f, -21.5f); tmp.cubicTo(-4.5f, -24.5f, -4f, -29f, 0f, -27f); tmp.cubicTo(4f, -29f, 4.5f, -24.5f, 0f, -21.5f); tmp.close()
        c.drawPath(tmp, fill)
    }

    /** Two tiny buck teeth hanging from the skull at the middle of the smile seam, and dimples at its ends. */
    override fun drawMouth(c: Canvas, p: Pose) {
        if (p.dvSpell > 0.5f) return
        val sm = p.mouthSmile.coerceIn(-1f, 1f)
        val dip = 4.5f + 2.5f * sm
        val ty = -16.5f + dip   // the seam's lowest point
        fill.shader = null; fill.color = BONE_LIGHT
        for (s in intArrayOf(-1, 1)) {
            oval.set(if (s < 0) -3.6f else 0.4f, ty - 0.6f, if (s < 0) -0.4f else 3.6f, ty + 3.8f)
            c.drawRoundRect(oval, 1.2f, 1.2f, fill); outline.strokeWidth = 1.1f; c.drawRoundRect(oval, 1.2f, 1.2f, outline)
        }
        outline.strokeWidth = OW
        stroke.shader = null; stroke.color = BONE_SHADE; stroke.strokeWidth = 1.3f
        c.drawLine(-24.5f, -19f, -22.5f, -15.5f, stroke); c.drawLine(24.5f, -19f, 22.5f, -15.5f, stroke)
    }

    override fun drawCheeks(c: Canvas, p: Pose) {
        if (p.dvSpell > 0.5f) return
        fill.shader = null; fill.color = Color.rgb(0xFF, 0x86, 0xB0); fill.alpha = 140
        oval.set(-31f, -27f, -21f, -21f); c.drawOval(oval, fill); oval.set(21f, -27f, 31f, -21f); c.drawOval(oval, fill); fill.alpha = 255
    }

    /** Poof: a puff of pale dust with little bones flying out. */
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
            fill.color = if (i % 2 == 0) Color.rgb(0xE8, 0xE2, 0xD0) else Color.rgb(0xF6, 0xF2, 0xE8); fill.alpha = a
            c.drawCircle(cx + cos(ang) * d, cy + sin(ang) * d * 0.8f, r, fill)
        }
        fill.alpha = 255
    }
}

object SkeletonPeek : PeekFace("skeleton") {
    override val wardrobeShown = emptySet<String>()
    override fun drawFace(c: Canvas, wear: Wear?, s: State) {
        val tw = s.tw; val cy = s.cy
        val bob = if (s.peeking) sin(s.t * 5f) * 0.08f * tw else 0f
        fill(SkeletonRenderer.BONE); c.drawCircle(0f, cy + bob, 0.48f * tw, paint)
        for (i in 0..1) {
            val y = eyeY(s, i) + bob
            fill(SkeletonRenderer.SOCKET); c.drawCircle(0.22f * tw, y, 0.13f * tw, paint)
            fill(SkeletonRenderer.PUPIL); c.drawCircle(0.22f * tw + s.look * 0.4f, y, if (s.blink) 0.02f * tw else 0.05f * tw, paint)
        }
        fill(SkeletonRenderer.SOCKET); r.set(0.08f * tw, cy + 0.24f * tw + bob, 0.4f * tw, cy + 0.32f * tw + bob); c.drawRect(r, paint)
    }
}
