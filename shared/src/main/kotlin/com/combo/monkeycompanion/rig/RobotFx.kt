package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/**
 * v10.103 Tinku-Bot's full-screen laser scan (power "laser_scan", CHARGE phase). A pure overlay:
 *  0.00-0.15 a faint cyan grid fades in;
 *  0.10-0.80 a red scan line sweeps down the screen and back up, with a glow trail; little target brackets lock on
 *            to spots as the line passes them;
 *  0.80-1.00 a quick green "OK" flash of the grid, then everything fades.
 * Procedural, hash-based, no RNG.
 */
object RobotFx {
    const val SCAN = "laser_scan"
    private fun ss(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
    private fun hs(i: Int): Float { var x = i * 374761393 + 668265263; x = (x xor (x ushr 13)) * 1274126177; return ((x xor (x ushr 16)) and 0xFFFF) / 65535f }

    fun scan(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float, fill: Paint, stroke: Paint) {
        val fade = 1f - ss(0.9f, 1f, k)
        if (fade <= 0.01f) return
        fill.shader = null; stroke.shader = null
        val ok = ss(0.8f, 0.84f, k) * (1f - ss(0.86f, 0.95f, k))
        // grid
        val gA = ss(0f, 0.15f, k) * fade
        val step = min(w, h) / 7f
        if (step < 4f) return   // a zero-size screen (tests, a rotation in progress) would make the grid loops endless
        stroke.strokeWidth = 1.2f * s
        stroke.color = if (ok > 0.05f) Color.rgb(0x4C, 0xE0, 0x6A) else Color.rgb(0x4C, 0xF0, 0xFF)
        stroke.alpha = (55 * gA + 90 * ok).toInt()
        var x = (w % step) / 2f; while (x < w) { c.drawLine(x, 0f, x, h, stroke); x += step }
        var y = (h % step) / 2f; while (y < h) { c.drawLine(0f, y, w, y, stroke); y += step }
        // the sweep: down 0.1-0.45, up 0.45-0.8
        val sk = ((k - 0.1f) / 0.7f).coerceIn(0f, 1f)
        val pos = if (sk < 0.5f) ss(0f, 1f, sk * 2f) else 1f - ss(0f, 1f, (sk - 0.5f) * 2f)
        val ly = h * (0.04f + 0.92f * pos)
        val on = k in 0.1f..0.8f
        if (on) {
            val dir = if (sk < 0.5f) -1f else 1f   // the trail is behind the line
            for (i in 0 until 10) {
                fill.color = Color.RED; fill.alpha = ((60 - i * 6) * fade).toInt().coerceAtLeast(0)
                val yy = ly + dir * i * 9f * s
                c.drawRect(0f, yy - 4f * s, w, yy + 4f * s, fill)
            }
            fill.color = Color.rgb(0xFF, 0x3A, 0x3A); fill.alpha = (230 * fade).toInt(); c.drawRect(0f, ly - 2.2f * s, w, ly + 2.2f * s, fill)
            fill.color = Color.WHITE; fill.alpha = (200 * fade).toInt(); c.drawRect(0f, ly - 0.8f * s, w, ly + 0.8f * s, fill)
        }
        // target brackets locking on as the line passes
        for (i in 0 until 7) {
            val tx = w * (0.12f + 0.76f * hs(i * 3 + 1)); val ty = h * (0.1f + 0.8f * hs(i * 3 + 2))
            val passT = 0.1f + 0.35f * ((ty / h - 0.04f) / 0.92f)   // when the downward sweep reaches it
            val lock = ss(passT, passT + 0.06f, k) * (1f - ss(0.8f, 0.9f, k))
            if (lock <= 0.01f) continue
            val sz = (34f - 16f * lock) * s
            stroke.color = if (i % 3 == 0) Color.rgb(0xFF, 0xD2, 0x3A) else Color.rgb(0x4C, 0xF0, 0xFF)
            stroke.alpha = (230 * lock * fade).toInt(); stroke.strokeWidth = 2.6f * s
            val L = sz * 0.45f
            for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) {
                val cx = tx + sx * sz; val cy = ty + sy * sz
                c.drawLine(cx, cy, cx - sx * L, cy, stroke); c.drawLine(cx, cy, cx, cy - sy * L, stroke)
            }
            // a blinking centre dot + little "data" dashes
            fill.alpha = ((if (sin(t * 12f + i) > 0f) 230 else 80) * lock * fade).toInt()
            c.drawCircle(tx, ty, 3f * s, fill)
            for (d in 0..2) c.drawRect(tx + sz + 6f * s, ty - sz + d * 7f * s, tx + sz + (10f + 22f * abs(sin(i * 1.7f + d))) * s, ty - sz + d * 7f * s + 3f * s, fill)
        }
        fill.alpha = 255; stroke.alpha = 255
    }
}
