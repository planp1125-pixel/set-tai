package com.combo.monkeycompanion.overlay

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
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
import kotlin.math.max
import kotlin.math.min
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
        /** v10.97.18: a friend's request or message: the character stands behind the edge like someone holding a
         *  door half open, half of them showing (sides only). Otherwise a side peek is the eye-level peek turned 90°. */
        door: Boolean = false,
        /** v10.97.24: little moves while resting behind the edge: 1 = eyes shut, -1..1 = eyes look aside, 1 = ducked down */
        blink: Float = 0f,
        look: Float = 0f,
        duck: Float = 0f,
    ) {
        this.blink = blink; this.look = look; this.duck = duck
        if (character.id == "chameleon") { chameleon(c, side, edge, along, head, out, t, talk, door); return }
        if (side == 2 || door) {
            drawPeek(c, character, renderer, wear, side, edge, along, head, out, t, talk, binoculars, gap, door)
            return
        }
        // v10.97.18: from a side the head comes out exactly like the bottom peek, turned 90 degrees: the top of the
        // head points into the screen and only the hair and eyes come out past the edge (talking: the mouth too).
        frame.reset()
        frame.setRotate(if (side == 1) -90f else 90f)
        frame.postTranslate(edge, along)
        c.save()
        c.concat(frame)
        drawPeek(c, character, renderer, wear, 2, 0f, 0f, head, out, t, talk, binoculars, false, false)
        c.restore()
        pt[0] = headX; pt[1] = headY; frame.mapPoints(pt); headX = pt[0]; headY = pt[1]
        pt[0] = handX; pt[1] = handY; frame.mapPoints(pt); handX = pt[0]; handY = pt[1]
        frame.mapRect(headBox)
    }

    private val frame = Matrix()

    /**
     * v10.130 Camo is drawn from the side, so he peeps like a real chameleon: nose first, straight out of the edge (from the
     * bottom he looks up), one big eye rolling about. The shared way showed a huge turned-over body instead.
     */
    private fun chameleon(c: Canvas, side: Int, edge: Float, along: Float, head: Float, out: Float, t: Float, talk: Float, door: Boolean) {
        val k = out.coerceIn(0f, 1f); val z = head / 112f; val art = com.combo.monkeycompanion.rig.ChameleonArt
        val shown = (if (door) 104f * k else lerp(61f, 104f, k)) * (1f - 0.7f * duck.coerceIn(0f, 1f)); val from = if (side == 2) -1 else side
        frame.reset(); frame.setScale(z, z)
        if (side == 2) frame.postRotate(-90f) else if (side == 1) frame.postScale(-1f, 1f)
        if (side == 2) frame.postTranslate(along, edge) else frame.postTranslate(edge, along)
        c.save()
        if (side != 2) drawEdgeShadeSide(c, from, edge, along, head) else drawEdgeShade(c, edge, along, head / 2f)
        val big = 100_000f
        when (side) { 1 -> c.clipRect(-big, -big, edge, big); -1 -> c.clipRect(edge, -big, big, big); else -> c.clipRect(-big, -big, big, edge) }
        c.concat(frame)
        val ex = (art.gaze(t, 1) + look).coerceIn(-1f, 1f); val ey = art.gazeY
        art.peep(c, t, art.RAINBOW, shown, ex, ey, (1f - blink).coerceIn(0f, 1f), talk); c.restore()
        pt[0] = shown - 52f; pt[1] = 0f; frame.mapPoints(pt); headX = pt[0]; headY = pt[1]; pt[0] = 0f; pt[1] = 66f; frame.mapPoints(pt); handX = pt[0]; handY = pt[1]
        headBox.set(shown - 104f, -70f, shown, 48f); frame.mapRect(headBox)
    }
    private fun drawEdgeShadeSide(c: Canvas, side: Int, edge: Float, y: Float, head: Float) {
        val w = 0.28f * head; val x1 = if (side == 1) edge - w else edge + w
        gapPaint.shader = LinearGradient(edge, 0f, x1, 0f, Color.argb(64, 0x20, 0x14, 0x0C), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(min(edge, x1), y - 1.1f * head, max(edge, x1), y + 1.1f * head), w, w, gapPaint); gapPaint.shader = null
    }
    private var blink = 0f
    private var look = 0f
    private var duck = 0f

    private fun drawPeek(
        c: Canvas, character: Character, renderer: MonkeyRenderer, wear: Wear, side: Int, edge: Float, along: Float,
        head: Float, out: Float, t: Float, talk: Float, binoculars: Float, gap: Boolean, door: Boolean,
    ) {
        val k = out.coerceIn(0f, 1f)
        val fingers = character.fingerColour
        character.fill(pose, MonkeyState.IDLE, t, t, anim, wear)
        pose.bodyX = 0f; pose.bodyY = 0f; pose.squashX = 1f; pose.squashY = 1f; pose.size = 1f
        pose.shadow = 0f; pose.fade = 1f; pose.backView = 0f; pose.zzz = 0f; pose.hangSwing = 0f
        pose.armStretch = 1f; pose.binoculars = binoculars
        val bottom = side == 2
        // Talking lifts the eye-level head a little so the mouth shows; it settles back to eye level after.
        val target = if (talk > 0f) 1f else 0f
        rise = if (lastT < 0f || t < lastT) target else rise + (target - rise) * (1f - exp(-(t - lastT) * 6f))
        lastT = t
        // Door: a small lean out from behind the edge, as if holding it open.
        pose.bodyRot = if (bottom) 0f else 6f * k
        pose.headRot = if (bottom) 0f else 4f * k
        pose.headY = 0f
        // At eye level the eyes look round (left, right) while the head waits.
        pose.lookX = if (bottom) 2.6f * sin(t * 1.3f) * (1f - rise) + 3.4f * look else 3f * k
        if (blink > 0f) pose.eyeOpen = (1f - blink).coerceIn(0f, 1f)
        pose.lookY = if (bottom) -1.5f else 0f
        if (talk > 0f) pose.mouthOpen = talk
        pose.armRRaise = 8f; pose.armRElbow = -6f

        val facing = when (side) { 1 -> -1f; -1 -> 1f; else -> 1f }
        val scale = head / (2f * MonkeyRig.HEAD_R) * peekSize(character)
        val r = head / 2f
        rig.layout(pose, 0f, 0f, scale, facing)
        headCentre(pt)
        val hx0 = pt[0]; val hy0 = pt[1]
        // vis: how far the head centre sits inside the edge, in head radii (negative = still behind it).
        val tx: Float; val ty: Float
        if (bottom) {
            // Eye level: the edge runs across the nose (talking: across the neck, so the mouth and chin show).
            // v10.97.24: at rest a duck pulls the head down behind the edge, then it pops back up
            val vis = peekLift(character) + lerp(0f, 0.34f + 0.62f * rise, k) - 0.62f * duck.coerceIn(0f, 1f)
            tx = along; ty = edge - vis * r
        } else {
            // Door half open: about two thirds of the head and the near half of the body come out.
            val vis = lerp(-1.3f, 0.36f, k)
            tx = if (side == 1) edge - vis * r else edge + vis * r
            ty = along
        }
        val ax = tx - hx0; val ay = ty - hy0
        rig.layout(pose, ax, ay, scale, facing)
        headCentre(pt); headX = pt[0]; headY = pt[1]
        // v10.97.24: the hands hold the edge at rest too (bottom and side peeks), so the cut-off head reads as
        // someone peeking over a wall rather than a head sliced in half
        val showHand = k > 0.25f || bottom
        if (showHand) {
            rig.layout(pose, ax, ay, scale, facing)
            // bottom: a hand beside the head; door: the hand holds the door's edge at chest height (people's own
            // fingers curl round it, so their arm reaches just behind the edge)
            val behind = if (fingers != null) 0.25f * r else -0.3f * r
            val hx = if (bottom) headX - 1.15f * r else if (side == 1) edge + behind else edge - behind
            val hy = if (bottom) edge - 0.2f * r else headY + 1.45f * r
            rig.solveArm(pose, true, hx, hy)
            rig.layout(pose, ax, ay, scale, facing)
            rig.handPoint(true, pt); handX = pt[0]; handY = pt[1]
        }
        renderer.faceRect(rig, headBox)

        c.save()
        if (gap && k > 0.02f && !bottom) drawGap(c, side, edge, headY - 1.5f * r, headY + 6f * r, r, k)
        // v10.97.24: eye-level peeks (bottom and the sides): a soft shadow along the edge behind the head
        if (bottom) drawEdgeShade(c, edge, headX, r)
        // Only what is on the screen side of the edge shows.
        val big = 100_000f
        when (side) {
            1 -> c.clipRect(-big, -big, edge, big)
            -1 -> c.clipRect(edge, -big, big, big)
            else -> c.clipRect(-big, -big, big, edge)
        }
        renderer.anim = null
        renderer.draw(c, rig, pose, t)
        c.restore()
        // People curl their fingers round the edge (bottom: both hands, either side of the head; door: one hand).
        if (showHand && fingers != null) {
            if (bottom) {
                drawFingers(c, side, edge, headX - 1.50f * r, r, fingers, 1f)
                drawFingers(c, side, edge, headX + 0.86f * r, r, fingers, 1f)
            } else {
                drawFingers(c, side, edge, headY + 1.25f * r, r, fingers, k)
            }
        }
    }

    /**
     * v10.106 every character peeks at the same standard size: a few bodies draw a much bigger head than the shared
     * rig (Puff's dragon head with its horns, Gajju's big ears), so they are scaled down to match the rest; Skye's slim head a little up. Out on
     * the screen they still use the size set in the app.
     */
    private fun peekSize(ch: Character): Float = when (ch.id) { "dragon" -> 0.6f; "gajju" -> 0.5f; "rocketgirl" -> 1.05f
        "chittu" -> 0.76f; "astro" -> 0.76f; "parrot" -> 0.8f; "genie" -> 0.8f; "robot" -> 0.88f   // v10.130 big ears, helmet, cap, turban, box head
        "monkey", "mask", "professor" -> 0.86f; "armour", "veera", "skater", "zoe" -> 0.88f
        "auto" -> 0.52f; "panda" -> 0.57f; "hen" -> 0.62f; "frog" -> 0.84f   // v10.130 the newest ones too (they filled the whole tab)
        else -> 1f }
    /** v10.130 lifts a head whose eyes sit low (in head radii), so a resting peek shows them over the edge like everyone else's. */
    private fun peekLift(ch: Character): Float = when (ch.id) { "auto" -> 0.34f; "panda" -> 0.62f; "hen" -> 0.52f; "rocketgirl" -> 0.74f; else -> 0f }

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

    /** v10.97.24: a soft shadow along the bottom edge (in the peek's frame), darkest at the edge, under the head. */
    private fun drawEdgeShade(c: Canvas, edge: Float, x: Float, r: Float) {
        val h = 0.55f * r; val half = 2.3f * r
        gapPaint.shader = LinearGradient(0f, edge, 0f, edge - h, Color.argb(64, 0x20, 0x14, 0x0C), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(x - half, edge - h, x + half, edge + h), h, h, gapPaint)
        gapPaint.shader = null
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
}
