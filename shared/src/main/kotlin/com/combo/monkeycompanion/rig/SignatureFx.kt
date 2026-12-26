package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.combo.monkeycompanion.brain.SigFx
import kotlin.math.sin

/**
 * v10.106 screen effects of the signature intros and exits (brain.Signatures, SigFx): speed lines, a beam of light,
 * bubbles, falling petals, a dust ring, a sparkle trail, a time-freeze tint, a cheese and a mouse hole, a smoke trail,
 * little bell sparkles. Screen pixels; [cx],[cy] the feet, [hx],[hy] the raised hand, [s] density, [k] the leg's
 * progress. Stateless and allocation-free (the paints come from ScreenFx).
 */
object SignatureFx {
    private val GOLD = Color.rgb(0xFF, 0xD5, 0x4A)
    private val CHEESE = Color.rgb(0xFF, 0xC8, 0x2E)
    private val CHEESE_DARK = Color.rgb(0xD8, 0x96, 0x10)
    private val HOLE = Color.rgb(0x2A, 0x1C, 0x14)
    private val r = RectF()
    private fun ss(e0: Float, e1: Float, x: Float): Float { val q = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return q * q * (3f - 2f * q) }
    private fun hs(i: Int): Float { var x = i * 374761393 + 668265263; x = (x xor (x ushr 13)) * 1274126177; return ((x xor (x ushr 16)) and 0xFFFF) / 65535f }

    fun draw(c: Canvas, fx: Int, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, hx: Float, hy: Float, s: Float,
             facing: Int, fill: Paint, stroke: Paint, path: Path) {
        fill.shader = null; stroke.shader = null
        when (fx) {
            SigFx.SPEED -> speed(c, k, cx, cy, s, facing, stroke)
            SigFx.BEAM -> beam(c, h, k, t, cx, cy, s, fill, path)
            SigFx.BUBBLES -> bubbles(c, k, t, cx, cy, s, fill, stroke)
            SigFx.PETALS -> petals(c, w, h, k, t, s, fill)
            SigFx.DUST -> dust(c, k, cx, cy, s, fill)
            SigFx.SPARKLE_TRAIL -> trail(c, h, k, t, cx, cy, s, fill, GOLD)
            SigFx.FREEZE -> freeze(c, w, h, k, t, s, fill)
            SigFx.CHEESE -> cheese(c, hx, hy, s, fill, stroke, path)
            SigFx.HOLE -> hole(c, w, k, cx, cy, s, fill, true)
            SigFx.CHEESE_HOLE -> { cheese(c, hx, hy, s, fill, stroke, path); hole(c, w, ss(0f, 0.5f, k), cx, cy, s, fill, false) }
            SigFx.SMOKE_TRAIL -> smoke(c, h, k, t, cx, cy, s, fill)
            SigFx.BELLS -> bells(c, t, cx, cy, s, fill)
            SigFx.UFO_BEAM -> ufoBeam(c, h, k, t, cx, cy, s, fill, stroke, path)
            SigFx.NIGHT -> { KaavalFx.night(c, w, h, 1f, t, s, fill, path); dust(c, (t * 2.4f) % 1f, cx, cy, s, fill) }   // v10.111 Kaaval Veeran's midnight
            SigFx.DOOR_IN -> ZoeFx.signatureDoor(c, 0, k, t, cx, cy, hx, hy, s, w, fill, stroke, path)   // v10.114 Zoe's painted door
            SigFx.DOOR_SHUT -> ZoeFx.signatureDoor(c, 1, k, t, cx, cy, hx, hy, s, w, fill, stroke, path)
            SigFx.DOOR_PAINT -> ZoeFx.signatureDoor(c, 2, k, t, cx, cy, hx, hy, s, w, fill, stroke, path)
            SigFx.DOOR_LEAVE -> ZoeFx.signatureDoor(c, 3, k, t, cx, cy, hx, hy, s, w, fill, stroke, path)
            else -> Unit
        }
    }

    /** Streaks behind the body, the way it came from. */
    private fun speed(c: Canvas, k: Float, cx: Float, cy: Float, s: Float, facing: Int, stroke: Paint) {
        stroke.color = Color.WHITE; stroke.strokeWidth = 2.2f * s
        val back = -facing.toFloat()
        for (i in 0 until 6) {
            val y = cy - (8f + 13f * i) * s
            val len = (40f + 50f * hs(i)) * s
            val x0 = cx + back * (22f + 10f * hs(i + 9)) * s
            stroke.alpha = (170 * (0.5f + 0.5f * hs(i + 3))).toInt()
            c.drawLine(x0, y, x0 + back * len, y, stroke)
        }
        stroke.color = Color.rgb(0x9C, 0xC8, 0xFF); stroke.strokeWidth = 1.4f * s
        for (i in 0 until 4) {
            val y = cy - (14f + 17f * i) * s; val x0 = cx + back * 30f * s
            stroke.alpha = 140; c.drawLine(x0, y, x0 + back * 70f * s, y, stroke)
        }
        stroke.alpha = 255
    }

    /** A soft beam of light from the top of the screen down to the feet, with falling sparkles. */
    private fun beam(c: Canvas, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float, fill: Paint, path: Path) {
        val on = ss(0f, 0.2f, k) * (1f - 0.6f * ss(0.75f, 1f, k))
        val top = 0f; val wTop = 26f * s; val wBot = 70f * s
        for (layer in 0 until 3) {
            val f = 1f - layer * 0.3f
            path.reset(); path.moveTo(cx - wTop * f, top); path.lineTo(cx + wTop * f, top)
            path.lineTo(cx + wBot * f, cy + 4f * s); path.lineTo(cx - wBot * f, cy + 4f * s); path.close()
            fill.color = Color.rgb(0xFF, 0xF6, 0xC8); fill.alpha = (44 * on).toInt(); c.drawPath(path, fill)
        }
        for (i in 0 until 14) {
            val ph = (t * 0.35f + hs(i)) % 1f
            val y = top + (cy - top) * ph; val x = cx + (hs(i + 20) - 0.5f) * 2f * wBot * ph
            val tw = 0.5f + 0.5f * sin(t * 9f + i)
            fill.color = GOLD; fill.alpha = (220 * on * tw).toInt()
            star(c, x, y, (2.2f + 2f * hs(i + 7)) * s, fill, path)
        }
        fill.alpha = 255
    }

    /** Bubbles rising around her from the floor. */
    private fun bubbles(c: Canvas, k: Float, t: Float, cx: Float, cy: Float, s: Float, fill: Paint, stroke: Paint) {
        val on = ss(0f, 0.15f, k) * (1f - ss(0.85f, 1f, k))
        for (i in 0 until 18) {
            val ph = (t * (0.45f + 0.3f * hs(i)) + hs(i + 40)) % 1f
            val x = cx + (hs(i + 5) - 0.5f) * 120f * s + 6f * s * sin(t * 3f + i)
            val y = cy - ph * 170f * s
            val rr = (3f + 6f * hs(i + 11)) * s
            fill.color = Color.rgb(0xCF, 0xF2, 0xFF); fill.alpha = (70 * on * (1f - ph * 0.6f)).toInt(); c.drawCircle(x, y, rr, fill)
            stroke.color = Color.rgb(0x7F, 0xC8, 0xF0); stroke.strokeWidth = 1.2f * s; stroke.alpha = (200 * on * (1f - ph * 0.6f)).toInt()
            c.drawCircle(x, y, rr, stroke)
            fill.color = Color.WHITE; fill.alpha = (200 * on).toInt(); c.drawCircle(x - rr * 0.35f, y - rr * 0.35f, rr * 0.22f, fill)
        }
        stroke.alpha = 255; fill.alpha = 255
    }

    /** Pink, orange and white petals drifting down across the screen. */
    private fun petals(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float, fill: Paint) {
        val on = ss(0f, 0.15f, k) * (1f - ss(0.85f, 1f, k))
        val cols = intArrayOf(Color.rgb(0xFF, 0x7A, 0xA8), Color.rgb(0xFF, 0xA0, 0x2E), Color.WHITE, Color.rgb(0xFF, 0x5A, 0x7A))
        for (i in 0 until 26) {
            val ph = (t * (0.22f + 0.12f * hs(i)) + hs(i + 60)) % 1f
            val x = w * hs(i + 3) + 24f * s * sin(t * 1.6f + i * 1.3f)
            val y = -20f * s + (h + 40f * s) * ph
            fill.color = cols[i % cols.size]; fill.alpha = (230 * on).toInt()
            c.save(); c.translate(x, y); c.rotate(t * 90f * (if (i % 2 == 0) 1f else -1f) + i * 40f)
            r.set(-5f * s, -2.6f * s, 5f * s, 2.6f * s); c.drawOval(r, fill); c.restore()
        }
        fill.alpha = 255
    }

    /** A ring of dust puffing out from the feet as it lands. */
    private fun dust(c: Canvas, k: Float, cx: Float, cy: Float, s: Float, fill: Paint) {
        val e = ss(0f, 0.6f, k); val a = 1f - ss(0.2f, 0.8f, k)
        if (a <= 0.01f) return
        fill.color = Color.rgb(0xC8, 0xB8, 0xA0)
        for (i in 0 until 8) {
            val dir = if (i % 2 == 0) 1f else -1f
            val d = (12f + 50f * e * (0.6f + 0.4f * hs(i))) * s
            val rr = (5f + 8f * e) * s * (0.7f + 0.3f * hs(i + 3))
            fill.alpha = (150 * a).toInt(); c.drawCircle(cx + dir * d, cy - (2f + 8f * hs(i + 5) * e) * s, rr, fill)
        }
        fill.alpha = 255
    }

    /** Twinkling sparkles hanging in the air below the body (it is flying upward). */
    private fun trail(c: Canvas, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float, fill: Paint, col: Int) {
        for (i in 0 until 16) {
            val f = hs(i)
            val y = cy + 20f * s + f * 260f * s
            if (y > h) continue
            val x = cx + (hs(i + 30) - 0.5f) * 40f * s
            val tw = 0.5f + 0.5f * sin(t * 10f + i * 2f)
            fill.color = col; fill.alpha = (230 * tw * (1f - f * 0.7f)).toInt()
            star(c, x, y, (2.4f + 2.2f * hs(i + 8)) * s, fill, null)
        }
        fill.alpha = 255
    }

    /** Time freeze: the whole screen tints icy blue, with a few still sparkles. */
    private fun freeze(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float, fill: Paint) {
        val on = ss(0f, 0.25f, k)
        fill.color = Color.rgb(0x70, 0xA8, 0xE8); fill.alpha = (70 * on).toInt(); c.drawRect(0f, 0f, w, h, fill)
        fill.color = Color.WHITE
        for (i in 0 until 20) { fill.alpha = (150 * on).toInt(); c.drawCircle(w * hs(i), h * hs(i + 50), (1.5f + 2f * hs(i + 9)) * s, fill) }
        fill.alpha = 255
    }

    /** A wedge of cheese held up in the raised hand. */
    private fun cheese(c: Canvas, hx: Float, hy: Float, s: Float, fill: Paint, stroke: Paint, path: Path) {
        val x = hx; val y = hy - 6f * s
        path.reset(); path.moveTo(x - 9f * s, y + 5f * s); path.lineTo(x + 10f * s, y + 5f * s); path.lineTo(x + 10f * s, y - 4f * s); path.close()
        fill.color = CHEESE; fill.alpha = 255; c.drawPath(path, fill)
        stroke.color = CHEESE_DARK; stroke.strokeWidth = 1.4f * s; stroke.alpha = 255; c.drawPath(path, stroke)
        fill.color = CHEESE_DARK; c.drawCircle(x + 4f * s, y + 2f * s, 1.5f * s, fill); c.drawCircle(x + 7.5f * s, y - 1f * s, 1f * s, fill)
    }

    /** A little arched mouse hole at the nearer edge, on the floor. */
    private fun hole(c: Canvas, w: Float, k: Float, cx: Float, cy: Float, s: Float, fill: Paint, closing: Boolean) {
        val a = if (closing) 1f - ss(0.85f, 1f, k) else ss(0f, 1f, k)
        if (a <= 0.01f) return
        val left = cx < w / 2f
        val x = if (left) 0f else w
        val hw = 16f * s; val hh = 22f * s
        r.set(x - hw, cy - hh, x + hw, cy + hh)
        fill.color = Color.rgb(0x8A, 0x6A, 0x4A); fill.alpha = (255 * a).toInt(); c.drawArc(r.apply { inset(-3f * s, -3f * s) }, 180f, 180f, true, fill)
        r.set(x - hw, cy - hh, x + hw, cy + hh)
        fill.color = HOLE; fill.alpha = (255 * a).toInt(); c.drawArc(r, 180f, 180f, true, fill)
        fill.alpha = 255
    }

    /** Grey smoke puffs from the floor up to the body (a rocket / jets taking off). */
    private fun smoke(c: Canvas, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float, fill: Paint) {
        val floor = h - 10f * s
        for (i in 0 until 10) {
            val f = i / 10f
            val y = cy + 10f * s + (floor - cy) * f
            if (y > h) continue
            val rr = (7f + 9f * f + 3f * sin(t * 3f + i)) * s
            fill.color = Color.rgb(0xD8, 0xD8, 0xDC); fill.alpha = (150 * (1f - f * 0.6f) * (1f - ss(0.8f, 1f, k) * 0.5f)).toInt()
            c.drawCircle(cx + (hs(i) - 0.5f) * 14f * s, y, rr, fill)
        }
        fill.alpha = 255
    }

    /** Little gold sparkles at her ankles with each step (her ankle bells). */
    private fun bells(c: Canvas, t: Float, cx: Float, cy: Float, s: Float, fill: Paint) {
        for (i in 0 until 6) {
            val tw = 0.5f + 0.5f * sin(t * 12f + i * 1.7f)
            fill.color = GOLD; fill.alpha = (220 * tw).toInt()
            star(c, cx + (hs(i) - 0.5f) * 40f * s, cy - (2f + 10f * hs(i + 4)) * s, (1.8f + 1.6f * hs(i + 9)) * s, fill, null)
        }
        fill.alpha = 255
    }

    /** Cyan-mint UFO warp beam from top of screen down past Zorp, with pulsing energy rings and stars. */
    private fun ufoBeam(c: Canvas, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float, fill: Paint, stroke: Paint, path: Path) {
        val on = ss(0f, 0.16f, k) * (1f - 0.55f * ss(0.8f, 1f, k))
        if (on <= 0.01f) return
        val wTop = 22f * s; val wBot = 74f * s; val bot = (cy + 14f * s).coerceAtMost(h)
        for (layer in 0 until 3) {
            val f = 1f - layer * 0.28f
            path.reset(); path.moveTo(cx - wTop * f, 0f); path.lineTo(cx + wTop * f, 0f)
            path.lineTo(cx + wBot * f, bot); path.lineTo(cx - wBot * f, bot); path.close()
            fill.color = if (layer == 0) Color.rgb(0x4C, 0xF0, 0xFF) else Color.rgb(0x52, 0xFF, 0xA8)
            fill.alpha = (50 * on).toInt(); c.drawPath(path, fill)
        }
        stroke.color = Color.rgb(0x4C, 0xF0, 0xFF); stroke.strokeWidth = 2f * s
        for (i in 0 until 3) {
            val ph = (t * 1.1f + i * 0.33f) % 1f
            val y = bot * ph; val rw = wTop + (wBot - wTop) * ph
            r.set(cx - rw * 0.85f, y - 5f * s, cx + rw * 0.85f, y + 5f * s)
            stroke.alpha = (180 * on * (1f - ph * 0.5f)).toInt(); c.drawOval(r, stroke)
        }
        for (i in 0 until 12) {
            val ph = (t * 0.55f + hs(i)) % 1f
            val y = bot * ph; val x = cx + (hs(i + 24) - 0.5f) * 2f * wBot * ph
            val tw = 0.5f + 0.5f * sin(t * 10f + i)
            fill.color = if (i % 2 == 0) Color.rgb(0x52, 0xFF, 0xA8) else Color.WHITE
            fill.alpha = (225 * on * tw).toInt()
            star(c, x, y, (2.2f + 2f * hs(i + 7)) * s, fill, null)
        }
        fill.alpha = 255; stroke.alpha = 255
    }

    private fun star(c: Canvas, x: Float, y: Float, rr: Float, fill: Paint, path: Path?) {
        // a four-point twinkle: two thin diamonds
        r.set(x - rr * 0.35f, y - rr, x + rr * 0.35f, y + rr); c.drawOval(r, fill)
        r.set(x - rr, y - rr * 0.35f, x + rr, y + rr * 0.35f); c.drawOval(r, fill)
    }

}
