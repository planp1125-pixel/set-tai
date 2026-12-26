package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.combo.monkeycompanion.character.Professor
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Professor's full-screen effects (only its own drawings; it never moves other apps):
 *  - [blast]: the experiment. A big comic starburst and a white flash at the flask, glass bits flying; then either embers
 *    and a warm glow (the fire, CHARGE) or a huge cloud of coloured smoke that billows out over the screen and drifts
 *    up and away (BREATH). The body's own window draws him sooty inside it.
 *  - [bubbles]: the bubble brew. Big shiny rainbow bubbles float up from the flask over the whole screen and pop.
 * [fx],[fy] = the flask (the hand that holds it), [s] = screen density. All motion is a pure function of k / t.
 */
object ProfessorFx {
    const val EXPERIMENT = "experiment"
    const val BUBBLES = "bubblebrew"

    private fun ss(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
    private fun bell(a: Float, b: Float, x: Float): Float = if (x <= a || x >= b) 0f else sin((x - a) / (b - a) * PI.toFloat())

    fun blast(c: Canvas, w: Float, h: Float, k: Float, t: Float, fx: Float, fy: Float, s: Float, smoke: Boolean, fill: Paint, stroke: Paint, path: Path) {
        val boom = Professor.BOOM
        // a white flash over the screen
        val flash = bell(boom - 0.005f, boom + 0.04f, k)
        if (flash > 0.01f) { fill.shader = null; fill.color = Color.WHITE; fill.alpha = (120 * flash).toInt(); c.drawRect(0f, 0f, w, h, fill); fill.alpha = 255 }
        // the starburst
        val e = bell(boom - 0.005f, boom + 0.08f, k)
        if (e > 0.01f) {
            val r = (40f + 90f * e) * s
            for ((kk, col) in arrayOf(1f to Color.rgb(0xFF, 0x7A, 0x1E), 0.76f to Color.rgb(0xFF, 0xD2, 0x3A), 0.46f to Color.rgb(0xFF, 0xFA, 0xD8))) {
                path.reset()
                for (i in 0 until 24) {
                    val a = i * (PI.toFloat() * 2f / 24f) + 0.13f
                    val rr = r * kk * (if (i % 2 == 0) 1f else 0.6f + 0.08f * sin(i * 3.7f))
                    val px = fx + cos(a) * rr; val py = fy + sin(a) * rr * 0.86f
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close(); fill.shader = null; fill.color = col; fill.alpha = (255 * minOf(1f, e * 1.6f)).toInt(); c.drawPath(path, fill)
            }
            stroke.shader = null; stroke.color = Color.rgb(0xFF, 0xB0, 0x30); stroke.strokeWidth = 3f * s; stroke.alpha = (220 * e).toInt()
            for (i in 0 until 12) { val a = i * 0.524f + 0.3f; c.drawLine(fx + cos(a) * r * 1.05f, fy + sin(a) * r * 0.9f, fx + cos(a) * r * 1.45f, fy + sin(a) * r * 1.25f, stroke) }
            stroke.alpha = 255; fill.alpha = 255
        }
        // glass bits flying out and falling
        val q = ((k - boom) / 0.14f)
        if (q > 0f && q < 1f) {
            for (i in 0 until 10) {
                val a = -PI.toFloat() * (0.08f + 0.84f * i / 9f)
                val v = (90f + 40f * ((i * 7) % 5)) * s
                val px = fx + cos(a) * v * q; val py = fy + sin(a) * v * q + 260f * s * q * q
                fill.color = Color.argb((230 * (1f - q)).toInt(), 0xD8, 0xF0, 0xFF)
                c.save(); c.translate(px, py); c.rotate(q * 700f + i * 40f)
                path.reset(); path.moveTo(-4f * s, -2.6f * s); path.lineTo(4.4f * s, -1f * s); path.lineTo(0.4f * s, 4f * s); path.close(); c.drawPath(path, fill)
                c.restore()
            }
        }
        if (k < boom) return
        if (!smoke) {
            // the fire: a warm glow round the flask and embers drifting up
            val f = ss(boom, boom + 0.02f, k) * (1f - ss(0.46f, 0.54f, k))
            if (f > 0.01f) {
                val gr = (90f + 10f * sin(t * 17f)) * s
                fill.shader = RadialGradient(fx, fy, gr, intArrayOf(Color.argb((110 * f).toInt(), 0xFF, 0xA0, 0x30), Color.argb(0, 0xFF, 0x80, 0x20)), null, Shader.TileMode.CLAMP)
                c.drawCircle(fx, fy, gr, fill); fill.shader = null
                for (i in 0 until 14) {
                    val ph = ((t * 0.7f + i * 0.137f) % 1f)
                    val x = fx + (sin(i * 2.7f) * 30f + 14f * sin(t * 3f + i)) * s * (0.5f + ph)
                    val y = fy - 150f * s * ph
                    fill.color = if (i % 3 == 0) Color.rgb(0xFF, 0xE8, 0x60) else Color.rgb(0xFF, 0x8A, 0x1E)
                    fill.alpha = (230 * f * (1f - ph)).toInt(); c.drawCircle(x, y, (2.2f + 1.5f * (i % 2)) * s, fill)
                }
                fill.alpha = 255
            }
            return
        }
        // the coloured smoke: billows out of the flask, swallows him and spreads, hangs, then drifts up the screen and thins
        val sk = ((k - boom) / (0.76f - boom)).coerceIn(0f, 1f)
        val a = ss(boom - 0.005f, boom + 0.02f, k) * (1f - ss(0.66f, 0.8f, k))
        if (a <= 0.01f) return
        val grow = ss(0f, 0.2f, sk)
        val rise = h * 0.45f * ss(0.4f, 1f, sk)
        val thin = 1f - 0.8f * ss(0.5f, 1f, sk)
        val gx = fx; val gy = fy - 30f * s * grow
        val n = 34
        for (pass in 0..2) for (i in 0 until n) {
            val ang = i * 2.399f
            val dist = (14f + 150f * ((i * 0.618f) % 1f)) * s * grow
            val cx = gx + cos(ang) * dist * 1.25f + 6f * s * sin(t * 0.8f + i)
            val cy = gy + sin(ang) * dist * 0.9f - rise * (0.5f + 0.5f * ((i * 0.37f) % 1f)) + 4f * s * sin(t * 1.1f + i * 1.3f)
            val r = (22f + 26f * ((i * 0.41f) % 1f)) * s * (0.3f + 0.7f * grow) * (1f + 0.5f * ss(0.4f, 1f, sk))
            val sector = (atan2(cy - gy, cx - gx) / (PI.toFloat() * 2f) + 1.08f) % 1f
            val col = ProfessorRenderer.SMOKE[(sector * ProfessorRenderer.SMOKE.size).toInt().coerceIn(0, ProfessorRenderer.SMOKE.size - 1)]
            val al = (215 * a * thin).toInt().coerceIn(0, 255)
            fill.shader = null
            when (pass) {
                0 -> { fill.color = ProfessorRenderer.mix(col, Color.rgb(0x3A, 0x22, 0x10), 0.25f); fill.alpha = al; c.drawCircle(cx + 1f * s, cy + 2f * s, r + 2f * s, fill) }
                1 -> { fill.color = col; fill.alpha = al; c.drawCircle(cx, cy, r, fill) }
                else -> { fill.color = ProfessorRenderer.mix(col, Color.WHITE, 0.4f); fill.alpha = (al * 0.8f).toInt(); c.drawCircle(cx - r * 0.22f, cy - r * 0.26f, r * 0.55f, fill) }
            }
        }
        fill.alpha = 255
    }

    fun bubbles(c: Canvas, w: Float, h: Float, k: Float, t: Float, fx: Float, fy: Float, s: Float, fill: Paint, stroke: Paint) {
        val n = 26
        for (i in 0 until n) {
            val born = 0.05f + 0.68f * i / n
            val age = (k - born) / 0.3f
            if (age <= 0f || age >= 1.08f) continue
            val side = if (i % 2 == 0) 1f else -1f
            val drift = side * w * (0.08f + 0.36f * ((i * 0.53f) % 1f))
            val bx = fx + drift * ss(0f, 1f, age) + 14f * s * sin(t * 1.7f + i)
            val by = fy - 10f * s - (fy * (0.5f + 0.5f * ((i * 0.29f) % 1f))) * age
            val r = (5f + (14f + 20f * ((i * 0.71f) % 1f)) * ss(0f, 0.25f, age)) * s
            if (age >= 1f) {
                stroke.shader = null; stroke.color = Color.argb(200, 255, 255, 255); stroke.strokeWidth = 2f * s
                for (j in 0 until 6) { val a = j * 1.047f; c.drawLine(bx + cos(a) * r * 0.8f, by + sin(a) * r * 0.8f, bx + cos(a) * r * 1.3f, by + sin(a) * r * 1.3f, stroke) }
                continue
            }
            val col = ProfessorRenderer.HUES[i % ProfessorRenderer.HUES.size]
            fill.shader = RadialGradient(bx - r * 0.3f, by - r * 0.3f, r * 1.2f, intArrayOf(Color.argb(30, 255, 255, 255), Color.argb(50, Color.red(col), Color.green(col), Color.blue(col)), Color.argb(120, Color.red(col), Color.green(col), Color.blue(col))), floatArrayOf(0f, 0.7f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(bx, by, r, fill); fill.shader = null
            stroke.shader = null; stroke.color = ProfessorRenderer.mix(col, Color.WHITE, 0.3f); stroke.strokeWidth = 1.6f * s; stroke.alpha = 210; c.drawCircle(bx, by, r, stroke)
            stroke.alpha = 255
        }
    }
}
