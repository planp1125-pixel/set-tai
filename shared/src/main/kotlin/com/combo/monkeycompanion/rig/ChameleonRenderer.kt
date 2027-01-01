package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import com.combo.monkeycompanion.character.Wear
import kotlin.math.hypot
import kotlin.math.sin

/**
 * v10.129 Camo (id "chameleon"): the chameleon of [ChameleonArt].
 * Pose: code = his light style (see ChameleonArt), phase = his step cycle in turns, dvAura = the near front foot waves 0..1,
 * dvSpell = walking 0..1, dvClone = lying down 0..1, dvFire = standing on his branch. No RNG.
 */
class ChameleonRenderer : V1014BodyRenderer() {
    override val skin = Color.rgb(0x6C, 0xCC, 0x58)
    override val skinShade = Color.rgb(0x3E, 0x9C, 0x52)
    override val hair = Color.rgb(0x3E, 0x9C, 0x52)
    companion object { /** His drawing is a little left-heavy (the tail), so it stands this far to the right. */ const val SHIFT = 8f }
    private val BOX = floatArrayOf(-6f, -84f, 98f, 30f)
    override val faceBox: FloatArray get() = BOX
    override val flipPivotY: Float get() = -com.combo.monkeycompanion.character.Camo.PIVOT + 32f

    override fun drawJets(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit
    override fun drawTorsoExtras(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit
    override fun drawShadow(c: Canvas, rig: MonkeyRig, p: Pose) {
        val lift = (-p.bodyY / 60f).coerceIn(0f, 1f); val w = 60f * (1f - 0.4f * lift) * rig.scale
        fill.shader = null; fill.color = Color.argb((42 * (1f - 0.5f * lift)).toInt(), 40, 20, 0)
        oval.set(rig.anchorX - w, rig.anchorY - 4f * rig.scale, rig.anchorX + w, rig.anchorY + 4f * rig.scale); c.drawOval(oval, fill)
    }
    override fun drawBehind(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) { pushBody(c, rig, p) }
    override fun drawLegs(c: Canvas, rig: MonkeyRig) = Unit
    override fun drawArms(c: Canvas, rig: MonkeyRig) = Unit
    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        val p = pose; c.save(); c.concat(rig.hips); c.translate(SHIFT, 32f)
        // each eye rolls on its own; a real look (a tap, a friend) pulls both the same way
        val pull = (hypot(p.lookX, p.lookY) / 4f).coerceIn(0f, 1f)
        val ax = ChameleonArt.gaze(now, 1); val ay = ChameleonArt.gazeY; val bx = ChameleonArt.gaze(now, 2); val by = ChameleonArt.gazeY
        fun to(a: Float, l: Float) = a + (l / 4f - a) * pull
        ChameleonArt.draw(c, now, p.code, to(ax, p.lookX), to(ay, p.lookY), to(bx, p.lookX), to(by, p.lookY), p.eyeOpen, p.eyesHappy > 0.5f || p.wink > 0.5f, p.mouthOpen, p.headRot, p.dvAura,
            p.dvSpell.coerceIn(0f, 1f), p.phase, p.dvClone.coerceIn(0f, 1f), p.dvFire > 0.5f)
        c.restore()
    }
    override fun mouthPoint(rig: MonkeyRig, p: Pose, out: FloatArray): Boolean { out[0] = ChameleonArt.mouthX(p.headRot) + SHIFT; out[1] = ChameleonArt.mouthY(p.headRot) + 32f; rig.hips.mapPoints(out); return true }
    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) = Unit
    override fun drawCheeks(c: Canvas, p: Pose) = Unit
    override fun drawEyes(c: Canvas, p: Pose) = Unit
    override fun drawBrows(c: Canvas, p: Pose) = Unit
    override fun drawNose(c: Canvas, p: Pose) = Unit
    override fun drawMouth(c: Canvas, p: Pose) = Unit
    override fun drawHeadExtras(c: Canvas, p: Pose, t: Float) = Unit
    override fun drawFront(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) { popBody(c) }
}

object ChameleonPeek : PeekFace("chameleon") {
    override val wardrobeShown = emptySet<String>()
    override fun drawFace(c: Canvas, wear: Wear?, s: State) {
        val tw = s.tw; val cy = s.cy; val bob = if (s.peeking) sin(s.t * 5f) * 0.05f * tw else 0f; val ink = Color.rgb(0x1E, 0x44, 0x34)
        ChameleonArt.light(ChameleonArt.RAINBOW, 3, 1, s.t * 0.3f); val sk = ChameleonArt.lightColour   // his skin keeps changing, even when only half of him shows
        fill(sk); r.set(-0.46f * tw, cy - 0.78f * tw + bob, 0.3f * tw, cy + 0.3f * tw + bob); c.drawOval(r, paint)
        r.set(-0.5f * tw, cy - 0.46f * tw + bob, 0.52f * tw, cy + 0.48f * tw + bob); c.drawOval(r, paint); stroke(ink, 0.03f * tw); c.drawArc(r, 20f, 160f, false, paint)
        for (i in 0..1) {
            val y = eyeY(s, i) + bob; fill(Color.WHITE); c.drawCircle(0.25f * tw, y, 0.19f * tw, paint); stroke(ink, 0.035f * tw); c.drawCircle(0.25f * tw, y, 0.19f * tw, paint)
            val gx = ChameleonArt.gaze(s.t, 1 + i) * 0.06f * tw + s.look * 0.3f
            if (s.blink) { fill(sk); c.drawCircle(0.25f * tw, y, 0.17f * tw, paint) }
            else { fill(Color.rgb(0x1E, 0x14, 0x14)); c.drawCircle(0.25f * tw + gx, y, 0.1f * tw, paint); fill(Color.WHITE); c.drawCircle(0.28f * tw + gx, y - 0.04f * tw, 0.035f * tw, paint) }
        }
    }
}
