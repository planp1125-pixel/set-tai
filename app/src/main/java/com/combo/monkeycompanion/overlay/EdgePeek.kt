package com.combo.monkeycompanion.overlay

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.CustomCharacter
import com.combo.monkeycompanion.character.Wear
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.MonkeyRenderer
import com.combo.monkeycompanion.rig.MonkeyRig
import com.combo.monkeycompanion.rig.Pose
import kotlin.math.exp
import kotlin.math.sin

/**
 * v10.98: the character's own head and one hand peeping round a screen edge, like someone opening a door a little
 * and popping their head out. The real body, face, hair and outfit are drawn with the character's renderer; the
 * body is leaned behind the edge and everything below the chin is clipped away, except the hand that grips the edge.
 *
 * [side]: 1 = right screen edge (the head comes in from the right), -1 = left edge, 2 = bottom edge.
 * [edge]: that edge's x (sides) or y (bottom) in the canvas. [along]: the head centre's y (sides) or x (bottom).
 * [head]: head diameter in px. [out]: 0 = only the top/back of the head shows, 1 = the full peek.
 */
internal class EdgePeek {
    val rig = MonkeyRig()
    val pose = Pose()
    private val anim = AnimContext()
    private val clip = Path()
    private val round = Path()
    private val pt = FloatArray(2)
    private val gapPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fingerFill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fingerLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.rgb(0x3A, 0x26, 0x18) }
    private val fingerRect = RectF()

    /** Head box (face, hair, beard) in canvas space after the last [draw]. */
    val headBox = RectF()
    /** Head centre in canvas space after the last [draw]. */
    var headX = 0f; private set
    var headY = 0f; private set
    /** Where the gripping hand ended up (canvas space), for tests. */
    var handX = 0f; private set
    var handY = 0f; private set

    fun draw(
        c: Canvas,
        character: Character,
        renderer: MonkeyRenderer,
        wear: Wear,
        side: Int,
        edge: Float,
        along: Float,
        head: Float,
        out: Float,
        t: Float,
        talk: Float = 0f,
        binoculars: Float = 0f,
        gap: Boolean = true,
    ) {
        val k = out.coerceIn(0f, 1f)
        val fingers = character.fingerColour
        character.fill(pose, MonkeyState.IDLE, t, t, anim, wear)
        pose.bodyX = 0f; pose.bodyY = 0f; pose.squashX = 1f; pose.squashY = 1f; pose.size = 1f
        pose.shadow = 0f; pose.fade = 1f; pose.backView = 0f; pose.zzz = 0f; pose.hangSwing = 0f
        pose.armStretch = 1f; pose.binoculars = binoculars
        val bottom = side == 2
        // v10.97.17: talking lifts the head a little more so the mouth shows; it settles back to eye level after.
        val target = if (talk > 0f) 1f else 0f
        rise = if (lastT < 0f || t < lastT) target else rise + (target - rise) * (1f - exp(-(t - lastT) * 6f))
        lastT = t
        // v10.97.17: from the sides the whole head leans out round the edge like someone looking out from behind a
        // door (about 45 degrees), so the edge itself hides the chin and mouth and only the hair, forehead and the
        // nearer eye come round it; nothing is cut off in mid-air. Talking straightens it up a little.
        val lean = 1f - 0.45f * rise
        pose.bodyRot = if (bottom) 0f else 32f * k * lean
        pose.headRot = if (bottom) 0f else 14f * k * lean
        pose.headY = 0f
        // From the bottom the eyes look round (left, right) while the head waits at eye level.
        pose.lookX = if (bottom) 2.6f * sin(t * 1.3f) * (1f - rise) else 3f * k
        pose.lookY = if (bottom) -1.5f else 0f
        if (talk > 0f) pose.mouthOpen = talk
        // The arm nearest the edge reaches for it; the other one hangs behind the edge.
        pose.armRRaise = 8f; pose.armRElbow = -6f

        val facing = when (side) { 1 -> -1f; -1 -> 1f; else -> 1f }
        val scale = head / (2f * MonkeyRig.HEAD_R)
        val r = head / 2f
        rig.layout(pose, 0f, 0f, scale, facing)
        headCentre(pt)
        val hx0 = pt[0]; val hy0 = pt[1]
        // vis: how far the head centre sits inside the edge, in head radii (negative = still behind it).
        val tx: Float; val ty: Float
        if (bottom) {
            // Eye level: the edge runs across the nose (talking: across the neck, so the mouth and chin show).
            val vis = lerp(0f, 0.34f + 0.62f * rise, k)
            tx = along; ty = edge - vis * r
        } else {
            val vis = lerp(-0.1f, 0.12f + 0.30f * rise, k)
            tx = if (side == 1) edge - vis * r else edge + vis * r
            ty = along
        }
        val ax = tx - hx0; val ay = ty - hy0
        rig.layout(pose, ax, ay, scale, facing)
        headCentre(pt); headX = pt[0]; headY = pt[1]
        // The hand holds the edge above the leaning head (sides), or both hands beside it (bottom).
        val showHand = k > 0.25f
        if (showHand) {
            // Long arm on purpose: only the hand shows, and it has to reach the edge from a shoulder hidden behind it.
            pose.armStretch = if (bottom) 1f else 1.7f
            rig.layout(pose, ax, ay, scale, facing)
            val hx = if (bottom) headX - 1.15f * r else if (side == 1) edge - 0.3f * r else edge + 0.3f * r
            // people's fingers hold the edge above the head; a rig hand (animals) grips it under the chin
            val hy = if (bottom) edge - 0.2f * r else if (fingers != null) headY - 1.25f * r else headY + 0.98f * r
            rig.solveArm(pose, true, hx, hy)
            rig.layout(pose, ax, ay, scale, facing)
            rig.handPoint(true, pt); handX = pt[0]; handY = pt[1]
        }
        renderer.faceRect(rig, headBox)

        c.save()
        if (gap && k > 0.02f && !bottom) drawGap(c, side, edge, headY - 1.7f * r, headY + 1.3f * r, r, k)
        // Only what is on the screen side of the edge shows ...
        val big = 100_000f
        when (side) {
            1 -> c.clipRect(-big, -big, edge, big)
            -1 -> c.clipRect(edge, -big, big, big)
            else -> c.clipRect(-big, -big, big, edge)
        }
        // ... and of the body, only the head and the gripping hand. The cut runs under the chin in the head's own
        // tilt (sides), so a leaning head is never sliced flat across the face; on the bottom edge the edge does it.
        if (!bottom) {
            clip.reset()
            clip.addRect(-big, -big, big, CHIN_Y, Path.Direction.CW)
            // ... and no stray shoulder beside the chin: only what is round the head itself
            round.reset()
            round.addCircle(0f, MonkeyRig.HEAD_CY, MonkeyRig.HEAD_R * 1.3f, Path.Direction.CW)
            clip.op(round, Path.Op.INTERSECT)
            clip.transform(rig.head)
            if (showHand && fingers == null) clip.addCircle(handX, handY, 0.36f * r, Path.Direction.CW)
            c.clipPath(clip)
        }
        renderer.anim = null
        renderer.draw(c, rig, pose, t)
        c.restore()
        // People curl their fingers round the edge, like a hand holding a door open (bottom: both hands, either side).
        if (showHand && fingers != null) {
            if (bottom) {
                drawFingers(c, side, edge, headX - 1.50f * r, r, fingers, k)
                drawFingers(c, side, edge, headX + 0.86f * r, r, fingers, k)
            } else {
                drawFingers(c, side, edge, headY - 1.62f * r, r, fingers, k)
            }
        }
    }

    /** 0 = at eye level, 1 = lifted to talk; eased between frames. */
    private var rise = 0f
    private var lastT = -1f

    /** Skin colour for the fingers on the edge (people); null = the character's own rig hand shows instead. */
    private val Character.fingerColour: Int? get() = (this as? CustomCharacter)?.spec?.skinColor

    private fun drawFingers(c: Canvas, side: Int, edge: Float, at: Float, r: Float, colour: Int, k: Float) {
        val len = 0.27f * r; val thick = 0.15f * r; val gap = 0.02f * r
        fingerFill.color = colour; fingerFill.alpha = (255 * ((k - 0.25f) / 0.35f).coerceIn(0f, 1f)).toInt()
        fingerLine.strokeWidth = 0.045f * r; fingerLine.alpha = fingerFill.alpha
        for (i in 0 until 4) {
            val o = at + i * (thick + gap)
            val reach = len * (if (i == 0 || i == 3) 0.8f else 1f)
            when (side) {
                1 -> fingerRect.set(edge - reach, o, edge + thick, o + thick)
                -1 -> fingerRect.set(edge - thick, o, edge + reach, o + thick)
                else -> fingerRect.set(o, edge - reach, o + thick, edge + thick)
            }
            c.drawRoundRect(fingerRect, thick / 2, thick / 2, fingerFill)
            c.drawRoundRect(fingerRect, thick / 2, thick / 2, fingerLine)
        }
    }

    /** A soft shadow along the edge, as if a door had opened a crack: it shows where the body is hiding. */
    private fun drawGap(c: Canvas, side: Int, edge: Float, top: Float, bottom: Float, r: Float, k: Float) {
        val w = 0.42f * r
        val x0 = if (side == 1) edge - w else edge
        val x1 = if (side == 1) edge else edge + w
        val dark = Color.argb((70 * k).toInt(), 0x20, 0x14, 0x0C)
        gapPaint.shader = LinearGradient(if (side == 1) x1 else x0, 0f, if (side == 1) x0 else x1, 0f,
            dark, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(x0, top, x1, bottom), w * 0.5f, w * 0.5f, gapPaint)
        gapPaint.shader = null
    }

    private fun headCentre(out: FloatArray) {
        out[0] = 0f; out[1] = MonkeyRig.HEAD_CY; rig.head.mapPoints(out)
    }

    private fun lerp(a: Float, b: Float, k: Float) = a + (b - a) * k

    private companion object {
        /** Head-space y just under the chin (the head centre is at -34, radius 34); a beard may hang a little lower. */
        const val CHIN_Y = 7f
    }
}
