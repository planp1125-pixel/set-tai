package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * v10.102 Jinu's full-screen wish (power "genie_wish", CHARGE phase). A pure overlay:
 *  0.00-0.45 a lilac and gold smoke spiral pours up from the bottom of the screen, twisting as it climbs;
 *  0.40-0.55 it bursts into a ring of sparkles near the top;
 *  0.45-0.95 gold coins (spinning), stars and little gift boxes rain down;
 *  0.90-1.00 everything fades.
 * Procedural, hash-based, no RNG; only [path] is rebuilt.
 */
object GenieFx {
    const val WISH = "genie_wish"
    private val SMOKE_A = Color.rgb(0xC8, 0xB0, 0xF2)
    private val SMOKE_B = Color.rgb(0xE8, 0xDE, 0xFF)
    private val GOLD = Color.rgb(0xF5, 0xC2, 0x30)
    private val GOLD_DARK = Color.rgb(0xB8, 0x84, 0x12)
    private val GOLD_LIGHT = Color.rgb(0xFF, 0xE6, 0x8A)
    private val SPARK = Color.rgb(0xFF, 0xF2, 0xA0)
    private val GIFTS = intArrayOf(Color.rgb(0xE0, 0x1E, 0x4A), Color.rgb(0x1E, 0x9E, 0x6A), Color.rgb(0x84, 0x60, 0xC4))

    private fun ss(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
    private fun hs(i: Int): Float { var x = i * 374761393 + 668265263; x = (x xor (x ushr 13)) * 1274126177; return ((x xor (x ushr 16)) and 0xFFFF) / 65535f }

    fun wish(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, s: Float, fill: Paint, stroke: Paint, path: Path) {
        val fade = 1f - ss(0.9f, 1f, k)
        if (fade <= 0.01f) return
        fill.shader = null; stroke.shader = null
        val x0 = cx.coerceIn(w * 0.2f, w * 0.8f)
        // 1. the smoke spiral: puffs along a twisting column, growing from the bottom up, then thinning away
        val rise = ss(0f, 0.42f, k); val thin = 1f - ss(0.45f, 0.75f, k)
        if (rise > 0f && thin > 0.01f) {
            val n = 46
            for (i in 0 until n) {
                val q = i / (n - 1f)
                if (q > rise) break
                val y = h * (1.02f - 0.82f * q)
                val wob = (24f + 90f * q) * s * 0.6f
                val x = x0 + wob * sin(q * 9f - t * 3f) + (w * 0.5f - x0) * q
                val r = (10f + 34f * q) * s * (0.8f + 0.2f * sin(t * 4f + i))
                fill.color = if (i % 3 == 0) SMOKE_B else SMOKE_A; fill.alpha = (150 * thin * fade).toInt()
                c.drawCircle(x, y, r, fill)
                if (i % 4 == 0) star(c, x + r * 0.6f * cos(t * 3f + i), y + r * 0.4f * sin(t * 3f + i), 3f * s, (220 * thin * fade).toInt(), fill, path)
            }
        }
        // 2. the burst: a ring of sparkles flying out near the top
        val burst = ss(0.4f, 0.58f, k)
        if (burst > 0f && burst < 1f || (k in 0.4f..0.7f)) {
            val bx = w * 0.5f; val by = h * 0.2f
            val a = (1f - ss(0.55f, 0.72f, k)) * fade
            for (i in 0 until 18) {
                val ang = i * (2f * PI.toFloat() / 18) + 0.2f
                val d = min(w, h) * 0.38f * burst
                star(c, bx + cos(ang) * d, by + sin(ang) * d * 0.8f, (3.5f + 2f * hs(i)) * s, (240 * a).toInt(), fill, path)
            }
            fill.color = SPARK; fill.alpha = (120 * a * (1f - burst)).toInt(); c.drawCircle(bx, by, min(w, h) * 0.18f * burst, fill)
        }
        // 3. the rain of coins, stars and gifts
        val rain = ss(0.45f, 0.52f, k)
        if (rain > 0f) {
            val rk = ((k - 0.45f) / 0.5f).coerceIn(0f, 1f)
            for (i in 0 until 40) {
                val start = hs(i + 3) * 0.35f
                val q = ((rk - start) / 0.65f).coerceIn(0f, 1f)
                if (q <= 0f || q >= 1f) continue
                val x = w * (0.05f + 0.9f * hs(i + 1)) + 16f * s * sin(t * 2f + i)
                val y = -20f * s + (h + 40f * s) * q * q * 0.6f + h * 0.4f * q
                val a = (255 * fade).toInt()
                when (i % 5) {
                    0, 1, 2 -> coin(c, x, y, 9f * s, t * 6f + i, a, fill, stroke)
                    3 -> star(c, x, y, 4.5f * s, a, fill, path)
                    else -> gift(c, x, y, 9f * s, GIFTS[i % 3], t * 90f + i * 40f, a, fill, stroke)
                }
            }
        }
        fill.alpha = 255; stroke.alpha = 255
    }

    private fun coin(c: Canvas, x: Float, y: Float, r: Float, spin: Float, a: Int, fill: Paint, stroke: Paint) {
        val sx = kotlin.math.abs(cos(spin)).coerceAtLeast(0.15f)
        c.save(); c.translate(x, y); c.scale(sx, 1f)
        fill.color = GOLD_DARK; fill.alpha = a; c.drawCircle(0f, 0f, r, fill)
        fill.color = GOLD; fill.alpha = a; c.drawCircle(0f, 0f, r * 0.82f, fill)
        fill.color = GOLD_LIGHT; fill.alpha = a; c.drawCircle(-r * 0.25f, -r * 0.25f, r * 0.25f, fill)
        stroke.color = GOLD_DARK; stroke.alpha = a; stroke.strokeWidth = r * 0.12f; c.drawCircle(0f, 0f, r * 0.55f, stroke)
        c.restore()
    }

    private fun gift(c: Canvas, x: Float, y: Float, r: Float, col: Int, rot: Float, a: Int, fill: Paint, stroke: Paint) {
        c.save(); c.translate(x, y); c.rotate(rot)
        fill.color = col; fill.alpha = a; c.drawRect(-r, -r * 0.8f, r, r * 0.8f, fill)
        fill.color = GOLD; fill.alpha = a; c.drawRect(-r * 0.18f, -r * 0.8f, r * 0.18f, r * 0.8f, fill); c.drawRect(-r, -r * 0.14f, r, r * 0.14f, fill)
        stroke.color = GOLD; stroke.alpha = a; stroke.strokeWidth = r * 0.16f
        c.drawCircle(-r * 0.3f, -r * 1.0f, r * 0.28f, stroke); c.drawCircle(r * 0.3f, -r * 1.0f, r * 0.28f, stroke)
        c.restore()
    }

    private fun star(c: Canvas, x: Float, y: Float, sz: Float, a: Int, fill: Paint, path: Path) {
        if (a <= 0) return
        fill.color = SPARK; fill.alpha = a
        path.reset(); path.moveTo(x, y - sz * 2f); path.lineTo(x + sz * 0.5f, y - sz * 0.5f); path.lineTo(x + sz * 2f, y)
        path.lineTo(x + sz * 0.5f, y + sz * 0.5f); path.lineTo(x, y + sz * 2f); path.lineTo(x - sz * 0.5f, y + sz * 0.5f)
        path.lineTo(x - sz * 2f, y); path.lineTo(x - sz * 0.5f, y - sz * 0.5f); path.close(); c.drawPath(path, fill)
    }
}
