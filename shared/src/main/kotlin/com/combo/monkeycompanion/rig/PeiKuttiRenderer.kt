package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.sin

/**
 * v10.100 Pei Kutti ("little ghost" in Tamil), the friendly ghost (procedural, no images). A soft white sheet: a round
 * dome head that flows straight into a bell-shaped sheet with a wavy hem (no legs, she floats), little sheet-flap arms,
 * big black oval eyes, always-pink blush cheeks, a small smile and a little pink bow. The hem ripples all the time and
 * trails behind her when she drifts. All fx are pure functions of time + pose slots (no RNG).
 * Pose slots she borrows from the devil (never on the same body): dvSpell = the "BOO!" pop (0..1), dvAura = the
 * see-through shimmer, dvSmoke = how far she has sunk into the dark (lights-out).
 */
class PeiKuttiRenderer : DevilRenderer() {
    companion object {
        val SHEET = Color.rgb(0xFF, 0xFF, 0xFF)
        val SHEET_SHADE = Color.rgb(0xE9, 0xE6, 0xF4)
        val FOLD = Color.argb(120, 0xC6, 0xC0, 0xDC)
        val BLUSH = Color.argb(150, 0xFF, 0x7E, 0x96)
        val BOW = Color.rgb(0xFF, 0x86, 0xB0)
        val BOW_DEEP = Color.rgb(0xD9, 0x4F, 0x86)
        val BOO = Color.rgb(0x6A, 0x4C, 0xC8)
        val GHOST_BOX = floatArrayOf(-52f, -112f, 52f, 8f)
        /** Her round head (head space; the neck is at 0,0): a ball a little bigger than everyone's chibi head. */
        const val HEAD_R = 37f
        const val HEAD_Y = -30f

        /** The hem ripple at [t] for scallop [i] (rig units). */
        fun ripple(t: Float, i: Int): Float = 3.2f * sin(t * 3.1f + i * 1.7f)
    }
    override val skin = SHEET
    override val skinShade = SHEET_SHADE
    override val hair = SHEET
    override val faceBox: FloatArray get() = GHOST_BOX
    private val sheetShader = RadialGradient(-12f, -30f, 80f, intArrayOf(SHEET, SHEET, SHEET_SHADE), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
    private val headShaderG = RadialGradient(-10f, -38f, 62f, intArrayOf(SHEET, SHEET, SHEET_SHADE), floatArrayOf(0f, 0.75f, 1f), Shader.TileMode.CLAMP)

    override fun drawTail(c: Canvas, rig: MonkeyRig) = Unit
    override fun drawLegs(c: Canvas, rig: MonkeyRig) = Unit   // the sheet hides them: she floats

    override fun drawShadow(c: Canvas, rig: MonkeyRig, p: Pose) {
        val w = 22f * rig.scale
        fill.shader = null; fill.color = Color.argb(26, 70, 50, 110)
        oval.set(rig.anchorX - w, rig.anchorY - 3f * rig.scale, rig.anchorX + w, rig.anchorY + 3f * rig.scale); c.drawOval(oval, fill)
    }

    /** How far the hem trails behind (-1..1, in hips space): she drifts, the sheet lags. */
    private fun trail(rig: MonkeyRig): Float = (-(anim?.velocityX ?: 0f) / 700f * rig.facingSign).coerceIn(-1f, 1f)

    /**
     * The sheet below the head: a narrow neck right under the round head, then it flares out wide into a flowing wavy
     * hem with five soft scallops (the outer ones flick up a little). It ripples all the time and trails behind a drift.
     * The arms are little sheet flaps drawn first, so the body covers their roots and only the round tips show.
     */
    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        val t = now; val tr = trail(rig)
        flaps(c, rig)
        c.save(); c.concat(rig.hips)
        val hemY = 22f
        val lean = 11f * tr + 2.5f * sin(t * 1.3f)   // the hem lags behind a drift and sways a little by itself
        tmp.reset(); tmp.moveTo(-19f, -62f)
        // left side: the neck pinch, then a soft belly curve out to the hem corner
        tmp.cubicTo(-18f, -44f, -30f, -30f, -38f + lean * 0.4f, -8f)
        tmp.cubicTo(-43f + lean * 0.7f, 6f, -48f + lean, 16f, -50f + lean, hemY - 3f + ripple(t, 0))
        val n = 5; val x0h = -50f + lean; val span = 100f
        for (i in 0 until n) {   // scallops along the hem, each rippling on its own
            val xa = x0h + span * i / n; val xb = x0h + span * (i + 1) / n
            val dip = 13f + ripple(t, i + 1)
            val endY = if (i == n - 1) hemY - 3f + ripple(t, n + 1) else hemY + 0.6f * ripple(t, i + 2)
            tmp.cubicTo(xa + span / n * 0.15f, hemY + dip, xb - span / n * 0.15f, hemY + dip, xb, endY)
        }
        tmp.cubicTo(48f + lean, 16f, 43f + lean * 0.7f, 6f, 38f + lean * 0.4f, -8f)
        tmp.cubicTo(30f, -30f, 18f, -44f, 19f, -62f)   // left open: the fill closes it, the outline has no line across the neck
        fill.color = SHEET; fill.shader = sheetShader; c.drawPath(tmp, fill); fill.shader = null   // opaque paint: the shader takes the paint's alpha
        c.drawPath(tmp, soft)
        // two soft folds flowing down to the hem
        line.shader = null; line.color = FOLD; line.strokeWidth = 1.6f
        tmp.reset(); tmp.moveTo(-12f, -26f); tmp.quadTo(-19f + lean * 0.5f, 0f, -25f + lean, hemY + 6f); c.drawPath(tmp, line)
        tmp.reset(); tmp.moveTo(11f, -22f); tmp.quadTo(17f + lean * 0.5f, 2f, 22f + lean, hemY + 7f); c.drawPath(tmp, line)
        c.restore()
    }

    /** The arms are drawn inside [drawTorso] (behind the sheet). */
    override fun drawArms(c: Canvas, rig: MonkeyRig) = Unit

    /** Little round sheet flaps poking out of her sides. */
    private fun flaps(c: Canvas, rig: MonkeyRig) {
        for ((u, f) in arrayOf(rig.armLUpper to rig.armLFore, rig.armRUpper to rig.armRFore)) {
            line.shader = null
            for (pass in 0..1) for ((m, len) in arrayOf(u to rig.upperLen * 0.8f, f to rig.foreLen * 0.3f)) {
                c.save(); c.concat(m)
                if (pass == 0) { line.color = LINE; line.strokeWidth = 14f + 2 * LW } else { line.color = SHEET; line.strokeWidth = 14f }
                c.drawLine(0f, 0f, 0f, len, line); c.restore()
            }
        }
    }

    /**
     * A big round head (wider than the neck), with a little gathered twist on top. The outline leaves a gap at the
     * bottom where the neck joins, so head and sheet read as one piece with a visible neck pinch.
     */
    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) {
        val r = HEAD_R; val cy = HEAD_Y
        val sw = 3f * sin(t * 2.2f)
        tmp.reset(); tmp.moveTo(-5f, cy - r + 1f); tmp.cubicTo(-4f, cy - r - 8f, 2f + sw, cy - r - 13f, 6f + sw, cy - r - 11f)
        tmp.cubicTo(3f + sw, cy - r - 7f, 5f, cy - r - 4f, 5f, cy - r + 1f); tmp.close()
        fill.shader = null; fill.color = SHEET; c.drawPath(tmp, fill); c.drawPath(tmp, soft)
        fill.color = SHEET; fill.shader = headShaderG; c.drawCircle(0f, cy, r, fill); fill.shader = null
        oval.set(-r, cy - r, r, cy + r)
        c.drawArc(oval, 122f, 296f, false, soft)   // no outline across the neck
    }

    /** Always-pink blush. */
    override fun drawCheeks(c: Canvas, p: Pose) {
        fill.shader = null; fill.color = BLUSH
        val big = 1f + 0.3f * p.blush.coerceIn(0f, 1f)
        for (s in intArrayOf(-1, 1)) { oval.set(s * 23f - 6.5f * big, -22f, s * 23f + 6.5f * big, -16f); c.drawOval(oval, fill) }
    }

    /** A small sweet smile; a round "O" while talking, and a big one for BOO. */
    override fun drawMouth(c: Canvas, p: Pose) {
        val o = p.mouthOpen.coerceIn(0f, 1.3f)
        val y = -12f
        if (o >= 0.12f) {
            fill.shader = null; fill.color = Color.rgb(0x4A, 0x1C, 0x3A)
            val r = 2.6f + 4.5f * o
            oval.set(-r * 0.85f, y - 1.5f, r * 0.85f, y - 1.5f + 1.7f * r); c.drawOval(oval, fill)
            if (o > 0.6f) { fill.color = Color.rgb(0xF0, 0x74, 0x8C); oval.set(-r * 0.5f, y + 1.1f * r, r * 0.5f, y + 1.6f * r); c.drawOval(oval, fill) }
        } else {
            line.shader = null; line.color = EYE; line.strokeWidth = 1.7f
            val curve = if (p.mouthSmile < -0.4f) -2.5f else 3f
            tmp.reset(); tmp.moveTo(-3.8f, y); tmp.quadTo(0f, y + curve, 3.8f, y); c.drawPath(tmp, line)
        }
    }

    /** The little pink bow on the side of her head (wardrobe "bow"). */
    override fun drawHeadExtras(c: Canvas, p: Pose, t: Float) {
        if (!(wear == null || has("bow"))) return
        c.save(); c.translate(-24f, -56f); c.rotate(-30f)
        fill.shader = null; fill.color = BOW
        for (s in intArrayOf(-1, 1)) {
            tmp.reset(); tmp.moveTo(0f, 0f); tmp.cubicTo(s * 6f, -9f, s * 14f, -7f, s * 13f, 0f); tmp.cubicTo(s * 14f, 7f, s * 6f, 9f, 0f, 0f); tmp.close()
            c.drawPath(tmp, fill); soft.color = BOW_DEEP; soft.strokeWidth = 1.2f; c.drawPath(tmp, soft)
        }
        fill.color = BOW_DEEP; c.drawCircle(0f, 0f, 3f, fill)
        soft.color = LINE; soft.strokeWidth = LW
        c.restore()
    }

    override fun drawFront(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        if (p.dvAura > 0.02f) shimmer(c, rig, p.dvAura.coerceIn(0f, 1f), t)
        if (p.dvSpell > 0.02f) boo(c, rig, p.dvSpell.coerceIn(0f, 1f), t)
    }

    /** "BOO!" pops out above her head, big then settling, with two little wisps. */
    private fun boo(c: Canvas, rig: MonkeyRig, e: Float, t: Float) {
        val s = rig.scale
        pts[0] = 46f; pts[1] = -142f; rig.root.mapPoints(pts)   // up beside her head, never over her face
        val pop = if (e < 0.25f) e / 0.25f * 1.25f else 1.25f - 0.25f * ((e - 0.25f) / 0.75f).coerceIn(0f, 1f)
        val a = (255 * (if (e > 0.85f) (1f - e) / 0.15f else 1f)).toInt().coerceIn(0, 255)
        val x = pts[0] + 2f * s * sin(t * 30f) * (1f - e); val y = pts[1]
        fxText.textSize = 24f * s * pop
        fxText.style = android.graphics.Paint.Style.STROKE; fxText.strokeWidth = 5f * s; fxText.color = Color.WHITE; fxText.alpha = a
        c.drawText("BOO!", x, y, fxText)
        fxText.style = android.graphics.Paint.Style.FILL; fxText.color = BOO; fxText.alpha = a
        c.drawText("BOO!", x, y, fxText)
        fxText.alpha = 255
        for (side in intArrayOf(-1, 1)) {   // two little wisps curling off the sides
            line.shader = null; line.color = BOO; line.alpha = (a * 0.6f).toInt(); line.strokeWidth = 2.4f * s
            val wx = x + side * 40f * s * pop; val wy = y - 10f * s
            tmp.reset(); tmp.moveTo(wx, wy); tmp.quadTo(wx + side * 10f * s, wy - 10f * s, wx + side * 4f * s, wy - 18f * s); c.drawPath(tmp, line)
            line.alpha = 255
        }
    }

    /** See-through: a soft lilac shimmer runs over her outline. */
    private fun shimmer(c: Canvas, rig: MonkeyRig, e: Float, t: Float) {
        val s = rig.scale
        pts[0] = 0f; pts[1] = -60f; rig.hips.mapPoints(pts)
        for (i in 0 until 6) {
            val ang = t * 1.4f + i * 1.047f
            val x = pts[0] + kotlin.math.cos(ang) * 46f * s; val y = pts[1] + sin(ang) * 58f * s
            star(c, x, y, (3f + 1.5f * sin(t * 6f + i)) * s, if (i % 2 == 0) Color.WHITE else Color.rgb(0xC9, 0xB8, 0xFF), (220 * e).toInt())
        }
    }
}

/** The edge-hide peek: her white dome head lying on its side, the big black eyes and pink cheeks. */
object PeiKuttiPeek : PeekFace("ghost") {
    override fun drawFace(c: Canvas, wear: com.combo.monkeycompanion.character.Wear?, s: State) {
        val tw = s.tw; val cy = s.cy
        val bob = if (s.peeking) sin(s.t * 5f) * 0.06f * tw else 0f
        fill(PeiKuttiRenderer.SHEET)
        r.set(-0.72f * tw, cy - 0.68f * tw + bob, 0.64f * tw, cy + 0.68f * tw + bob); c.drawOval(r, paint)   // her round head
        stroke(DevilRenderer.LINE, 1.2f * s.density); c.drawOval(r, paint)
        fill(PeiKuttiRenderer.BLUSH)
        for (i in 0..1) { val y = eyeY(s, i) + bob + (if (i == 0) -0.16f else 0.16f) * tw; c.drawCircle(0.08f * tw, y, 0.1f * tw, paint) }
        if (wear == null || wear.has("bow")) { fill(PeiKuttiRenderer.BOW); c.drawCircle(-0.5f * tw, cy - 0.45f * tw + bob, 0.12f * tw, paint) }
        for (i in 0..1) {
            val y = eyeY(s, i) + bob
            if (s.blink) { stroke(DevilRenderer.EYE, 1.6f * s.density); c.drawLine(0.22f * tw, y, 0.38f * tw, y, paint) }
            else { fill(DevilRenderer.EYE); r.set(0.2f * tw + s.look, y - 0.09f * tw, 0.42f * tw + s.look, y + 0.09f * tw); c.drawOval(r, paint) }
        }
    }
}
