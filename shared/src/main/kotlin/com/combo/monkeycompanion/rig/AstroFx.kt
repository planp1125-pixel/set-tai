package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.sin

/**
 * v10.109 Astro Appu's zero-gravity bubble, full screen (power "zerog", CHARGE). A ripple of zero gravity spreads out
 * from him over the whole screen with a soft space tint and a few twinkling stars, then little space things drift up
 * from the bottom of the screen and float about, turning slowly: ringed planets, stars, a crescent moon, a donut, a
 * cookie and soap bubbles. At the end they all drift up and off. It only draws its own things (it can't move other
 * apps). Procedural, hash-based, no RNG, no state.
 */
object AstroFx {
    const val ZEROG = "zerog"
    private fun ss(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
    private fun hs(i: Int): Float { var x = i * 374761393 + 668265263; x = (x xor (x ushr 13)) * 1274126177; return ((x xor (x ushr 16)) and 0xFFFF) / 65535f }
    private val PLANETS = intArrayOf(Color.rgb(0xFF, 0x9A, 0x5A), Color.rgb(0x8A, 0x7A, 0xFF), Color.rgb(0x5A, 0xD0, 0xA8), Color.rgb(0xFF, 0x6A, 0x9A))
    private val r = RectF()

    fun zeroG(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float, fill: Paint, stroke: Paint, path: Path) {
        fill.shader = null; stroke.shader = null; stroke.style = Paint.Style.STROKE
        val env = ss(0.12f, 0.3f, k) * (1f - ss(0.88f, 1f, k))
        // the ripple: rings spreading out from his chest over the whole screen
        val bx = cx; val by = cy - 60f * s
        for (i in 0 until 3) {
            val q = ((k - 0.12f - i * 0.05f) / 0.3f)
            if (q <= 0f || q >= 1f) continue
            val rr = q * (w + h)
            stroke.color = Color.rgb(0x9E, 0xD8, 0xFF); stroke.alpha = (170 * (1f - q)).toInt(); stroke.strokeWidth = (10f - 6f * q) * s
            c.drawCircle(bx, by, rr, stroke)
        }
        stroke.alpha = 255
        if (env <= 0.01f) return
        // a soft deep-space tint and twinkling stars
        fill.color = Color.rgb(0x1A, 0x14, 0x48); fill.alpha = (60 * env).toInt(); c.drawRect(0f, 0f, w, h, fill)
        for (i in 0 until 30) {
            val tw = 0.5f + 0.5f * sin(t * (2f + 2f * hs(i * 11)) + i)
            fill.color = Color.WHITE; fill.alpha = (200 * env * tw).toInt()
            c.drawCircle(w * hs(i * 3 + 1), h * hs(i * 7 + 2), (1f + 1.6f * hs(i * 5)) * s, fill)
        }
        // the floating things: they rise in from below, bob and turn, and drift off the top at the end
        for (i in 0 until 14) {
            val x0 = w * (0.08f + 0.84f * hs(i * 13 + 5))
            val home = h * (0.12f + 0.62f * hs(i * 17 + 9))
            val rise = ss(0.18f + 0.03f * (i % 5), 0.42f + 0.03f * (i % 5), k)
            val away = ss(0.82f, 1f, k)
            val y = (h + 40f * s) + (home - h - 40f * s) * rise - (home + 80f * s) * away + 10f * s * sin(t * (0.8f + 0.4f * hs(i)) + i)
            val x = x0 + 14f * s * sin(t * (0.5f + 0.3f * hs(i * 3)) + i * 2f)
            val rot = (t * (20f + 40f * hs(i * 19)) + i * 40f) * (if (i % 2 == 0) 1f else -1f)
            val size = (17f + 14f * hs(i * 23)) * s
            val a = (255 * env).toInt()
            c.save(); c.translate(x, y); c.rotate(rot)
            when (i % 6) {
                0 -> planet(c, size, PLANETS[(i / 6) % PLANETS.size], a, fill, stroke)
                1 -> star(c, size, a, fill, path)
                2 -> moon(c, size, a, fill)
                3 -> donut(c, size, a, fill, stroke)
                4 -> cookie(c, size, a, fill)
                else -> bubble(c, size, a, stroke)
            }
            c.restore()
        }
        fill.alpha = 255; stroke.alpha = 255
    }

    private fun planet(c: Canvas, r0: Float, col: Int, a: Int, fill: Paint, stroke: Paint) {
        fill.color = col; fill.alpha = a; c.drawCircle(0f, 0f, r0 * 0.7f, fill)
        fill.color = Color.WHITE; fill.alpha = a / 3; c.drawCircle(-r0 * 0.22f, -r0 * 0.22f, r0 * 0.25f, fill)
        stroke.color = Color.rgb(0xFF, 0xE6, 0xA0); stroke.alpha = a; stroke.strokeWidth = r0 * 0.14f
        r.set(-r0 * 1.15f, -r0 * 0.32f, r0 * 1.15f, r0 * 0.32f); c.drawOval(r, stroke)
    }
    private fun star(c: Canvas, r0: Float, a: Int, fill: Paint, path: Path) {
        path.reset()
        for (i in 0 until 10) {
            val ang = -Math.PI.toFloat() / 2f + i * Math.PI.toFloat() / 5f
            val rr = if (i % 2 == 0) r0 else r0 * 0.45f
            if (i == 0) path.moveTo(cos(ang) * rr, sin(ang) * rr) else path.lineTo(cos(ang) * rr, sin(ang) * rr)
        }
        path.close(); fill.color = Color.rgb(0xFF, 0xD2, 0x3A); fill.alpha = a; c.drawPath(path, fill)
    }
    private fun moon(c: Canvas, r0: Float, a: Int, fill: Paint) {
        fill.color = Color.rgb(0xFF, 0xF2, 0xB8); fill.alpha = a; c.drawCircle(0f, 0f, r0 * 0.75f, fill)
        fill.color = Color.rgb(0x1A, 0x14, 0x48); fill.alpha = a; c.drawCircle(r0 * 0.32f, -r0 * 0.12f, r0 * 0.62f, fill)
    }
    private fun donut(c: Canvas, r0: Float, a: Int, fill: Paint, stroke: Paint) {
        stroke.color = Color.rgb(0xE0, 0xA0, 0x5A); stroke.alpha = a; stroke.strokeWidth = r0 * 0.5f; c.drawCircle(0f, 0f, r0 * 0.5f, stroke)
        stroke.color = Color.rgb(0xFF, 0x7A, 0xB8); stroke.strokeWidth = r0 * 0.34f; c.drawCircle(0f, 0f, r0 * 0.5f, stroke)
        fill.alpha = a
        for (i in 0 until 6) { fill.color = if (i % 2 == 0) Color.WHITE else Color.rgb(0x7A, 0xD0, 0xFF); val ang = i * 1.05f; c.drawCircle(cos(ang) * r0 * 0.5f, sin(ang) * r0 * 0.5f, r0 * 0.06f, fill) }
    }
    private fun cookie(c: Canvas, r0: Float, a: Int, fill: Paint) {
        fill.color = Color.rgb(0xD8, 0x9A, 0x50); fill.alpha = a; c.drawCircle(0f, 0f, r0 * 0.7f, fill)
        fill.color = Color.rgb(0x5A, 0x34, 0x1C)
        for ((x, y) in arrayOf(-0.3f to -0.2f, 0.25f to -0.3f, 0.1f to 0.25f, -0.25f to 0.3f, 0.35f to 0.1f)) c.drawCircle(x * r0, y * r0, r0 * 0.09f, fill)
    }
    private fun bubble(c: Canvas, r0: Float, a: Int, stroke: Paint) {
        stroke.color = Color.rgb(0xC8, 0xEE, 0xFF); stroke.alpha = a; stroke.strokeWidth = r0 * 0.08f; c.drawCircle(0f, 0f, r0 * 0.7f, stroke)
        stroke.color = Color.WHITE; stroke.strokeWidth = r0 * 0.1f
        r.set(-r0 * 0.5f, -r0 * 0.5f, r0 * 0.5f, r0 * 0.5f); c.drawArc(r, 200f, 50f, false, stroke)
    }
}
