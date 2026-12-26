package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import com.combo.monkeycompanion.character.Veera
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * v10.109 Veera's kambu boomerang, full screen (power "kamburang", CHARGE). Between Veera.THROW and Veera.CATCH her
 * stick flies all over the screen like a boomerang, spinning end over end: up and out to the far top corner, across the
 * top, down the other side, a loop through the middle, along the bottom and back into her hand. It grows a little on
 * the far swoops (as if it comes toward you), leaves a whoosh trail and a ring of ghost sticks, and gives a little
 * spark burst at each sharp turn by an edge. Procedural, a pure function of k and t (no RNG, no state).
 */
object VeeraFx {
    const val BOOMERANG = "kamburang"
    private fun ss(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }

    /** The route in screen fractions for a girl standing on the left half (mirrored when she stands on the right). */
    private val ROUTE = floatArrayOf(
        0.62f, 0.56f,   0.86f, 0.32f,   0.74f, 0.10f,   0.42f, 0.07f,   0.14f, 0.20f,
        0.17f, 0.46f,   0.46f, 0.58f,   0.70f, 0.72f,
    )
    /** The far points of its big curves, where it hangs for a moment (a soft glint, no spark). */
    private val TURNS = intArrayOf(2, 5)
    private val xs = FloatArray(ROUTE.size / 2 + 2)
    private val ys = FloatArray(ROUTE.size / 2 + 2)
    private val pos = FloatArray(2)

    /** Where the stick is at [u] 0..1 of the flight (screen px), into [pos]. */
    private fun at(u: Float) {
        val n = xs.size
        val seg = (u.coerceIn(0f, 1f) * (n - 1)).coerceAtMost(n - 1.0001f)
        val i = seg.toInt(); val f = seg - i
        fun px(j: Int) = xs[j.coerceIn(0, n - 1)]
        fun py(j: Int) = ys[j.coerceIn(0, n - 1)]
        // Catmull-Rom through the points
        val f2 = f * f; val f3 = f2 * f
        fun cr(a: Float, b: Float, c: Float, d: Float) = 0.5f * ((2f * b) + (-a + c) * f + (2f * a - 5f * b + 4f * c - d) * f2 + (-a + 3f * b - 3f * c + d) * f3)
        pos[0] = cr(px(i - 1), px(i), px(i + 1), px(i + 2)); pos[1] = cr(py(i - 1), py(i), py(i + 1), py(i + 2))
    }

    /** The throw hand and the catch hand, relative to her feet ([cx],[cy]), for [facing] (1 = right). */
    fun handX(cx: Float, s: Float, facing: Int) = cx + facing * 30f * s
    fun handY(cy: Float, s: Float) = cy - 92f * s

    /**
     * [w],[h] screen, [k] CHARGE progress, [cx],[cy] her feet, [s] dp, [stickPx] the stick's length in px on her.
     */
    fun boomerang(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float, stickPx: Float,
                  fill: Paint, stroke: Paint, path: Path) {
        val t0 = Veera.THROW; val t1 = Veera.CATCH
        if (k <= t0 || k >= t1) return
        val raw = (k - t0) / (t1 - t0)
        val u = 0.5f * raw + 0.5f * ss(0f, 1f, raw)   // quick out of the hand, slows a touch at the far end, quick home
        val mirror = cx > w / 2f
        val facing = if (mirror) -1 else 1
        val n = xs.size
        xs[0] = handX(cx, s, facing); ys[0] = handY(cy, s)
        for (i in 0 until ROUTE.size / 2) {
            val fx = ROUTE[i * 2]
            xs[i + 1] = (if (mirror) 1f - fx else fx) * w; ys[i + 1] = ROUTE[i * 2 + 1] * h
        }
        xs[n - 1] = xs[0] + facing * 2f * s; ys[n - 1] = ys[0] - 4f * s
        fill.shader = null; stroke.shader = null
        stroke.style = Paint.Style.STROKE; stroke.strokeCap = Paint.Cap.ROUND
        // the whoosh trail: a fading ribbon behind it
        val trail = 26
        var lx = 0f; var ly = 0f
        for (i in 0..trail) {
            at(u - i * 0.0065f)
            if (i > 0) {
                val a = 1f - i / trail.toFloat()
                stroke.color = Color.rgb(0xFF, 0xE2, 0x8A); stroke.alpha = (150 * a).toInt(); stroke.strokeWidth = (18f * a + 2f) * s
                c.drawLine(lx, ly, pos[0], pos[1], stroke)
            }
            lx = pos[0]; ly = pos[1]
        }
        stroke.alpha = 255
        // a soft glint where it hangs for a moment at the far end of a curve
        for (ti in TURNS) {
            val d = u - ti / (n - 1f)
            if (d < -0.05f || d > 0.05f) continue
            val e = 1f - abs(d) / 0.05f
            fill.shader = null; fill.color = Color.WHITE; fill.alpha = (120 * e).toInt(); c.drawCircle(xs[ti], ys[ti], 26f * s * e, fill); fill.alpha = 255
        }
        // the boomerang: spinning flat and fast, seen tilted (a flattened disc), bigger on the far swoops
        at(u)
        val x = pos[0]; val y = pos[1]
        at(u + 0.004f)
        val tilt = Math.toDegrees(kotlin.math.atan2((pos[1] - y).toDouble(), (pos[0] - x).toDouble())).toFloat()
        val grow = 1.5f + 0.9f * sin(PI.toFloat() * u)
        val rr = stickPx * grow / 2f
        val flat = 0.42f + 0.22f * sin(u * 4f * PI.toFloat())   // how edge-on the spinning disc looks
        val spin = u * 70f * PI.toFloat()                         // very fast turns
        c.save(); c.translate(x, y); c.rotate(tilt * 0.35f)
        // the blurred disc it sweeps
        fill.shader = android.graphics.RadialGradient(0f, 0f, rr, intArrayOf(Color.argb(30, 0xF2, 0xD6, 0x96), Color.argb(120, 0xF2, 0xD6, 0x96), Color.argb(0, 0xF2, 0xD6, 0x96)),
            floatArrayOf(0f, 0.86f, 1f), Shader.TileMode.CLAMP)
        c.save(); c.scale(1f, flat); c.drawCircle(0f, 0f, rr * 1.05f, fill); c.restore(); fill.shader = null
        // ghost sticks trailing the spin
        for (g in 6 downTo 1) {
            val ga = spin - g * 0.32f
            val gx = cos(ga) * rr; val gy = sin(ga) * rr * flat
            stroke.color = VeeraRenderer.BAMBOO_LIGHT; stroke.alpha = (150 * (1f - g / 7f)).toInt(); stroke.strokeWidth = 4.6f * s * grow * 0.6f
            c.drawLine(-gx, -gy, gx, gy, stroke)
        }
        stroke.alpha = 255
        // two bright swoosh arcs riding the rim
        stroke.color = Color.WHITE; stroke.strokeWidth = 2.6f * s
        val deg = Math.toDegrees(spin.toDouble()).toFloat() % 360f
        c.save(); c.scale(1f, flat)
        val ov = android.graphics.RectF(-rr - 3f * s, -rr - 3f * s, rr + 3f * s, rr + 3f * s)
        stroke.alpha = 220; c.drawArc(ov, deg + 20f, 70f, false, stroke); c.drawArc(ov, deg + 200f, 70f, false, stroke)
        stroke.alpha = 255
        c.restore()
        // the stick itself
        val dx = cos(spin) * rr; val dy = sin(spin) * rr * flat
        stick(c, -dx, -dy, dx, dy, s * grow * 0.6f, stroke)
        c.restore()
        // speed lines behind it
        stroke.color = Color.WHITE; stroke.strokeWidth = 2f * s
        for (k in 0 until 3) {
            at(u - 0.02f - k * 0.012f)
            val sx = pos[0]; val sy = pos[1]
            at(u - 0.03f - k * 0.012f)
            stroke.alpha = (160 - k * 45)
            c.drawLine(sx + (k - 1) * 6f * s, sy + (k - 1) * 6f * s, pos[0] + (k - 1) * 6f * s, pos[1] + (k - 1) * 6f * s, stroke)
        }
        stroke.alpha = 255
    }

    /** The bamboo stick in screen px ([u] = px per rig unit). */
    private fun stick(c: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, u: Float, stroke: Paint) {
        val len = hypot(x1 - x0, y1 - y0).coerceAtLeast(0.01f)
        val ux = (x1 - x0) / len; val uy = (y1 - y0) / len
        stroke.color = MonkeyRenderer.OUTLINE; stroke.strokeWidth = (4.6f + 3.2f) * u; c.drawLine(x0, y0, x1, y1, stroke)
        stroke.color = VeeraRenderer.BAMBOO; stroke.strokeWidth = 4.6f * u; c.drawLine(x0, y0, x1, y1, stroke)
        stroke.color = VeeraRenderer.BAMBOO_DARK; stroke.strokeWidth = 1.4f * u
        for (k in 1..4) {
            val f = k / 5f
            val nx = x0 + (x1 - x0) * f; val ny = y0 + (y1 - y0) * f
            c.drawLine(nx - uy * 2.6f * u, ny + ux * 2.6f * u, nx + uy * 2.6f * u, ny - ux * 2.6f * u, stroke)
        }
        for ((ex, ey, sg) in arrayOf(Triple(x0, y0, 1f), Triple(x1, y1, -1f))) {
            stroke.color = MonkeyRenderer.OUTLINE; stroke.strokeWidth = (5.6f + 2.8f) * u
            c.drawLine(ex, ey, ex + ux * sg * 5f * u, ey + uy * sg * 5f * u, stroke)
            stroke.color = VeeraRenderer.BRASS; stroke.strokeWidth = 5.6f * u
            c.drawLine(ex, ey, ex + ux * sg * 5f * u, ey + uy * sg * 5f * u, stroke)
        }
        if (abs(len) < 0f) Unit
    }
}
