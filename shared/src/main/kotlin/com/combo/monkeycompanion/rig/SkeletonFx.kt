package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * v10.103 Skully's full-screen bone party (power "bone_dance", CHARGE phase). A pure overlay:
 * soft coloured disco spots sweep the screen while little bones, cute skulls and music notes bounce along the bottom
 * and float up. Fades in over the first 10 %, out over the last 10 %. Procedural, hash-based, no RNG.
 */
object SkeletonFx {
    const val DANCE = "bone_dance"
    private val SPOTS = intArrayOf(Color.rgb(0xFF, 0x5A, 0x9A), Color.rgb(0x5A, 0xB4, 0xFF), Color.rgb(0xFF, 0xC2, 0x30), Color.rgb(0x7C, 0xE0, 0x7A), Color.rgb(0xB0, 0x7C, 0xFF))
    private val BONE = Color.rgb(0xF6, 0xF1, 0xE4)
    private val SOCKET = Color.rgb(0x3A, 0x2E, 0x4A)
    private val INK = Color.rgb(0x2A, 0x22, 0x30)
    private fun ss(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
    private fun hs(i: Int): Float { var x = i * 374761393 + 668265263; x = (x xor (x ushr 13)) * 1274126177; return ((x xor (x ushr 16)) and 0xFFFF) / 65535f }

    fun party(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float, fill: Paint, stroke: Paint, path: Path) {
        val env = ss(0f, 0.1f, k) * (1f - ss(0.9f, 1f, k))
        if (env <= 0.01f) return
        fill.shader = null; stroke.shader = null
        // disco spots sweeping round
        for (i in 0 until 5) {
            val a = t * (0.9f + 0.2f * i) + i * 1.3f
            val x = w * (0.5f + 0.38f * cos(a)); val y = h * (0.45f + 0.3f * sin(a * 1.3f))
            fill.color = SPOTS[i]; fill.alpha = (44 * env).toInt(); c.drawCircle(x, y, w * 0.26f, fill)
        }
        // bouncing things: bones, skulls, notes
        val n = 30
        for (i in 0 until n) {
            val start = hs(i * 11 + 5) * 0.5f
            val q = ((k - 0.05f - start * 0.6f) / 0.6f).coerceIn(0f, 1f)
            if (q <= 0f || q >= 1f) continue
            val a = (env * (1f - ss(0.85f, 1f, q)) * 255).toInt()
            val x = w * (0.04f + 0.92f * ((i * 0.618034f + 0.13f * hs(i * 7 + 1)) % 1f)) + 30f * s * sin(t * 1.5f + i)
            val bounce = abs(sin(t * (3f + hs(i) * 2f) + i)) * h * 0.12f
            val rise = q * h * (0.3f + 0.5f * hs(i * 7 + 3))
            val y = h * 0.95f - bounce - rise
            val rot = t * (120f + 160f * hs(i * 7 + 4)) * (if (i % 2 == 0) 1f else -1f)
            when (i % 3) {
                0 -> bone(c, x, y, 16f * s, rot, a, fill, stroke)
                1 -> skull(c, x, y, 13f * s, rot * 0.15f, a, fill, stroke, path)
                else -> note(c, x, y, 7f * s, SPOTS[i % 5], a, fill, stroke)
            }
        }
        fill.alpha = 255; stroke.alpha = 255
    }

    private fun bone(c: Canvas, x: Float, y: Float, L: Float, rot: Float, a: Int, fill: Paint, stroke: Paint) {
        c.save(); c.translate(x, y); c.rotate(rot)
        val r = L * 0.22f
        fill.color = INK; fill.alpha = a
        for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) c.drawCircle(sx * L * 0.5f, sy * r * 0.8f, r + 1.6f, fill)
        stroke.color = INK; stroke.alpha = a; stroke.strokeWidth = r * 1.3f + 3.2f; c.drawLine(-L * 0.5f, 0f, L * 0.5f, 0f, stroke)
        fill.color = BONE; fill.alpha = a
        for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) c.drawCircle(sx * L * 0.5f, sy * r * 0.8f, r, fill)
        stroke.color = BONE; stroke.alpha = a; stroke.strokeWidth = r * 1.3f; c.drawLine(-L * 0.5f, 0f, L * 0.5f, 0f, stroke)
        c.restore()
    }

    private fun skull(c: Canvas, x: Float, y: Float, r: Float, rot: Float, a: Int, fill: Paint, stroke: Paint, path: Path) {
        c.save(); c.translate(x, y); c.rotate(rot)
        fill.color = INK; fill.alpha = a; c.drawCircle(0f, 0f, r + 1.6f, fill); c.drawRect(-r * 0.55f - 1.6f, r * 0.4f, r * 0.55f + 1.6f, r * 1.05f + 1.6f, fill)
        fill.color = BONE; fill.alpha = a; c.drawCircle(0f, 0f, r, fill); c.drawRect(-r * 0.55f, r * 0.4f, r * 0.55f, r * 1.05f, fill)
        fill.color = SOCKET; fill.alpha = a
        c.drawCircle(-r * 0.38f, -r * 0.05f, r * 0.28f, fill); c.drawCircle(r * 0.38f, -r * 0.05f, r * 0.28f, fill)
        path.reset(); path.moveTo(0f, r * 0.2f); path.lineTo(-r * 0.12f, r * 0.42f); path.lineTo(r * 0.12f, r * 0.42f); path.close(); c.drawPath(path, fill)
        stroke.color = SOCKET; stroke.alpha = a; stroke.strokeWidth = r * 0.08f
        for (k in -1..1) c.drawLine(k * r * 0.2f, r * 0.62f, k * r * 0.2f, r * 1.0f, stroke)
        c.restore()
    }

    private fun note(c: Canvas, x: Float, y: Float, sz: Float, col: Int, a: Int, fill: Paint, stroke: Paint) {
        fill.color = col; fill.alpha = a
        c.save(); c.translate(x, y); c.rotate(-20f); c.drawOval(-sz, -sz * 0.7f, sz, sz * 0.7f, fill); c.restore()
        stroke.color = col; stroke.alpha = a; stroke.strokeWidth = sz * 0.35f
        c.drawLine(x + sz * 0.85f, y, x + sz * 0.85f, y - sz * 3f, stroke); c.drawLine(x + sz * 0.85f, y - sz * 3f, x + sz * 2f, y - sz * 2.2f, stroke)
    }
}
