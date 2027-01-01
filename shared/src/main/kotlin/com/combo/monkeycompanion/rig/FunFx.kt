package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.character.Paati
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * v10.127 the full-screen parts of Paati's and Auto Anna's powers (screen pixels, [s] = density). Pure functions of the
 * power's progress and the clock, like [BoostFx]: no state, no Random.
 */
object FunFx {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND; color = Color.rgb(0x3A, 0x22, 0x10) }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
    private val path = Path()
    private val r = RectF()
    private const val TAU = (2.0 * PI).toFloat()

    fun handles(id: String?, phase: PowerPhase?): Boolean = when (id) {
        "flying_slipper", "paati_feast", "bad_eyes", "traffic_jam", "crazy_meter" -> phase == PowerPhase.POSE
        "zigzag_ride" -> phase == PowerPhase.DROOP || phase == PowerPhase.FLY || phase == PowerPhase.POSE
        else -> false
    }

    private fun ss(a: Float, b: Float, x: Float): Float { val u = ((x - a) / (b - a)).coerceIn(0f, 1f); return u * u * (3f - 2f * u) }
    private fun env(k: Float, a: Float, b: Float, e: Float) = ss(a, a + e, k) * (1f - ss(b - e, b, k))
    private fun hs(i: Int, salt: Int): Float { val v = sin(i * 12.9898f + salt * 78.233f) * 43758.547f; return v - kotlin.math.floor(v) }
    private fun al(v: Float) = (255f * v.coerceIn(0f, 1f)).toInt()
    private fun col(c: Int, a: Float) = Color.argb(al(a), Color.red(c), Color.green(c), Color.blue(c))
    /** 0 -> 1 with a springy overshoot. */
    private fun pop(a: Float, b: Float, x: Float): Float { val u = ((x - a) / (b - a)).coerceIn(0f, 1f); return if (u <= 0f) 0f else 1f + 1.9f * (u - 1f) * (u - 1f) * (u - 1f) + 0.9f * (u - 1f) * (u - 1f) }

    /** Comic word with a thick edge, sized to fit [maxW]. */
    private fun word(c: Canvas, w: String, x: Float, y: Float, size: Float, maxW: Float, k: Float, rot: Float, face: Int, edge: Int) {
        if (k <= 0.01f) return
        text.textSize = size; val tw = text.measureText(w); val sz = if (tw > maxW) size * maxW / tw else size
        c.save(); c.translate(x, y); c.rotate(rot); c.scale(k, k); text.textSize = sz
        text.style = Paint.Style.STROKE; text.strokeJoin = Paint.Join.ROUND; text.strokeWidth = sz * 0.22f; text.color = edge; c.drawText(w, 0f, sz * 0.35f, text)
        text.style = Paint.Style.FILL; text.color = face; c.drawText(w, 0f, sz * 0.35f, text); c.restore()
    }
    private fun burst(c: Canvas, x: Float, y: Float, rad: Float, color: Int, edge: Int, n: Int = 14, rot: Float = 0f) {
        path.reset()
        for (i in 0 until n * 2) { val a = rot + i * PI.toFloat() / n; val q = if (i % 2 == 0) rad * (0.92f + 0.16f * hs(i, 3)) else rad * 0.66f; if (i == 0) path.moveTo(x + cos(a) * q, y + sin(a) * q) else path.lineTo(x + cos(a) * q, y + sin(a) * q) }
        path.close(); fill.shader = null; fill.color = color; c.drawPath(path, fill); ink.color = edge; ink.strokeWidth = max(2f, rad * 0.05f); c.drawPath(path, ink); ink.color = Color.rgb(0x3A, 0x22, 0x10)
    }
    private fun heart(c: Canvas, x: Float, y: Float, q: Float, color: Int) {
        path.reset(); path.moveTo(x, y + q * 0.9f); path.cubicTo(x - q * 1.7f, y - q * 0.3f, x - q * 0.8f, y - q * 1.3f, x, y - q * 0.4f); path.cubicTo(x + q * 0.8f, y - q * 1.3f, x + q * 1.7f, y - q * 0.3f, x, y + q * 0.9f); path.close()
        fill.shader = null; fill.color = color; c.drawPath(path, fill)
    }
    private fun flower(c: Canvas, x: Float, y: Float, q: Float, rot: Float, petal: Int) {
        fill.shader = null; fill.color = petal
        for (i in 0 until 6) { val a = rot + i * TAU / 6f; c.drawCircle(x + cos(a) * q * 0.62f, y + sin(a) * q * 0.62f, q * 0.42f, fill) }
        fill.color = Color.rgb(0xFF, 0xD8, 0x3C); c.drawCircle(x, y, q * 0.38f, fill)
    }

    fun draw(c: Canvas, w: Float, h: Float, id: String, phase: PowerPhase, k: Float, t: Float, cx: Float, cy: Float, hx: Float, hy: Float, s: Float, facing: Int) {
        fill.shader = null; fill.alpha = 255; line.shader = null; line.alpha = 255
        when (id) {
            "flying_slipper" -> slipper(c, w, h, k, t, hx, hy, s)
            "paati_feast" -> feast(c, w, h, k, t, s)
            "bad_eyes" -> badEyes(c, w, h, k, t, hx, hy, s)
            "zigzag_ride" -> zigzag(c, w, h, phase, k, t, cx, cy, s, facing)
            "traffic_jam" -> jam(c, w, h, k, t, s)
            "crazy_meter" -> meter(c, w, h, k, t, s)
        }
        fill.shader = null; fill.alpha = 255; line.shader = null; line.alpha = 255
    }

    // ───────────── Paati ─────────────

    /** Where the slipper turns: hand, four walls, then the middle of the glass. */
    private val WX = floatArrayOf(0f, 0.94f, 0.06f, 0.94f, 0.06f, 0.5f)
    private val WY = floatArrayOf(0f, 0.16f, 0.34f, 0.5f, 0.12f, 0.36f)

    private fun slipper(c: Canvas, w: Float, h: Float, k: Float, t: Float, hx: Float, hy: Float, s: Float) {
        val a = Paati.THROW_AT; val smack = 0.56f
        val r0 = 34f * s; val big = min(w * 0.42f, h * 0.24f)
        val mx = w * 0.5f; val my = h * 0.36f
        if (k < a || k > Paati.CATCH_AT + 0.01f) {
            if (k > Paati.CATCH_AT) for (i in 0 until 9) {   // she caught it: hearts
                val f = ((k - Paati.CATCH_AT) / 0.14f - i * 0.05f).coerceIn(0f, 1f); if (f <= 0f) continue
                heart(c, w * (0.12f + 0.76f * hs(i, 5)), h * (0.7f - 0.5f * f * (0.6f + 0.4f * hs(i, 6))), (9f + 8f * hs(i, 7)) * s, col(Color.rgb(0xFF, 0x4D, 0x7A), 1f - ss(0.6f, 1f, f)))
            }
            return
        }
        if (k < smack) {
            val n = WX.size - 1; val q = ((k - a) / (smack - a)) * n; val i = q.toInt().coerceAtMost(n - 1)
            fun at(v: Float): FloatArray { val j = v.toInt().coerceIn(0, n - 1); val u = (v - j).coerceIn(0f, 1f); val x0 = if (j == 0) hx else WX[j] * w; val y0 = if (j == 0) hy else WY[j] * h
                return floatArrayOf(x0 + (WX[j + 1] * w - x0) * u, y0 + (WY[j + 1] * h - y0) * u) }
            for (g in 6 downTo 1) {   // motion trail
                val v = q - g * 0.07f; if (v < 0f) continue; val o = at(v)
                fill.color = col(PaatiRenderer.SLIPPER, 0.22f * (1f - g / 7f)); c.drawCircle(o[0], o[1], r0 * (1f - g * 0.09f), fill)
            }
            val grow = r0 + (big - r0) * ss(n - 1f, n.toFloat(), q)
            val o = at(q); c.save(); c.translate(o[0], o[1]); c.rotate(t * 900f); paintSlipper(c, 0f, 0f, grow, fill, ink, line, path); c.restore()
            for (b in 1 until n) {   // a smack at each wall
                val d = q - b; if (d < 0f || d > 0.85f) continue; val f = 1f - ss(0.45f, 0.85f, d); val e = pop(0f, 0.25f, d)
                val bx = WX[b] * w + (if (WX[b] > 0.5f) -30f else 30f) * s; val by = WY[b] * h
                if (f > 0.05f) { c.save(); c.translate(bx, by); c.scale(e * f, e * f); burst(c, 0f, 0f, 50f * s, Color.rgb(0xFF, 0xE1, 0x4A), Color.rgb(0xE2, 0x5A, 0x1C), 10); c.restore()
                    word(c, arrayOf("THAK!", "TOK!", "THUP!", "PAT!")[(b - 1) % 4], bx, by, 26f * s, 84f * s, e * f, -10f, Color.rgb(0xD8, 0x2A, 0x2A), Color.WHITE) }
            }
            return
        }
        // SMACK on the glass: star burst, cracks of light, the big slipper flat on the screen; it slides, then flies home
        val m = (k - smack) / (Paati.CATCH_AT - smack)
        val shake = (1f - ss(0f, 0.22f, m)) * 9f * s * sin(t * 90f)
        val starK = pop(0f, 0.12f, m) * (1f - ss(0.5f, 0.66f, m))
        if (m < 0.09f) { fill.color = Color.argb(al(0.7f * (1f - m / 0.09f)), 255, 255, 255); c.drawRect(0f, 0f, w, h, fill) }
        if (starK > 0.01f) {
            c.save(); c.translate(mx + shake, my); c.scale(starK, starK)
            burst(c, 0f, 0f, min(w * 0.56f, h * 0.34f), Color.rgb(0xFF, 0xD9, 0x3A), Color.rgb(0xE2, 0x4E, 0x1C), 16, 0.1f)
            burst(c, 0f, 0f, min(w * 0.44f, h * 0.27f), Color.rgb(0xFF, 0xF4, 0xC2), Color.rgb(0xFF, 0xA8, 0x2E), 16, 0.3f); c.restore()
        }
        val home = ss(0.66f, 1f, m); val slide = ss(0.34f, 0.62f, m) * h * 0.1f
        val x = mx + (hx - mx) * home + shake; val y = my + slide + (hy - my - slide) * home - sin(home * PI.toFloat()) * h * 0.12f
        val sq = 1f + 0.22f * (1f - ss(0f, 0.2f, m)) * cos(m * 60f)
        c.save(); c.translate(x, y); c.rotate(-18f + 720f * home); c.scale(sq, 2f - sq); paintSlipper(c, 0f, 0f, big + (r0 - big) * home, fill, ink, line, path); c.restore()
        word(c, "THWACK!", mx, my - big * 1.16f, 62f * s, w * 0.86f, pop(0.02f, 0.16f, m) * (1f - ss(0.56f, 0.66f, m)), -7f, Color.rgb(0xE0, 0x22, 0x32), Color.WHITE)
        if (m < 0.6f) for (i in 0 until 7) { val q = t * 3.2f + i * TAU / 7f   // dizzy stars
            val e = ss(0.08f, 0.2f, m) * (1f - ss(0.5f, 0.6f, m)); if (e > 0f) burst(c, mx + cos(q) * big * 1.25f, my + sin(q) * big * 0.95f, 11f * s * e, Color.rgb(0xFF, 0xF0, 0x7A), Color.rgb(0xE8, 0x9A, 0x1A), 5, q) }
    }

    private fun feast(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float) {
        val up = pop(0.03f, 0.14f, k); val out = ss(0.92f, 1f, k)
        if (up <= 0f || out >= 1f) return
        val lw = w * 0.93f; val lh = min(h * 0.27f, lw * 0.62f); val x0 = (w - lw) / 2f
        val y0 = h * 0.31f + (1f - up) * h * 0.9f + out * h * 0.9f
        // the leaf
        path.reset(); path.moveTo(x0, y0 + lh * 0.5f); path.cubicTo(x0 + lw * 0.05f, y0 - lh * 0.06f, x0 + lw * 0.55f, y0 - lh * 0.08f, x0 + lw * 0.99f, y0 + lh * 0.06f)
        path.cubicTo(x0 + lw * 1.01f, y0 + lh * 0.4f, x0 + lw * 1.01f, y0 + lh * 0.65f, x0 + lw * 0.98f, y0 + lh * 0.94f); path.cubicTo(x0 + lw * 0.5f, y0 + lh * 1.08f, x0 + lw * 0.05f, y0 + lh * 1.06f, x0, y0 + lh * 0.5f); path.close()
        fill.color = Color.argb(60, 0, 0, 0); c.save(); c.translate(0f, 7f * s); c.drawPath(path, fill); c.restore()
        fill.alpha = 255; fill.shader = LinearGradient(0f, y0, 0f, y0 + lh, intArrayOf(Color.rgb(0x62, 0xB8, 0x46), Color.rgb(0x3E, 0x96, 0x34), Color.rgb(0x56, 0xAC, 0x40)), null, Shader.TileMode.CLAMP); c.drawPath(path, fill); fill.shader = null
        c.save(); c.clipPath(path); line.color = Color.argb(70, 0xD8, 0xF0, 0xA0); line.strokeWidth = 1.6f * s
        for (i in 0..16) { val x = x0 + lw * i / 16f; c.drawLine(x, y0 + lh * 0.5f, x + lw * 0.07f, y0 - lh * 0.1f, line); c.drawLine(x, y0 + lh * 0.5f, x + lw * 0.07f, y0 + lh * 1.1f, line) }
        line.color = Color.rgb(0xA6, 0xD8, 0x78); line.strokeWidth = 5f * s; c.drawLine(x0, y0 + lh * 0.5f, x0 + lw, y0 + lh * 0.5f, line); c.restore()
        ink.strokeWidth = 2.6f * s; c.drawPath(path, ink)
        // dishes drop on one by one
        val u = lh * 0.16f
        for (i in 0 until 8) {
            val at = 0.14f + i * 0.045f; val d = ((k - at) / 0.05f).coerceIn(0f, 1f); if (d <= 0f) continue
            val px = x0 + lw * floatArrayOf(0.5f, 0.19f, 0.35f, 0.65f, 0.8f, 0.22f, 0.8f, 0.92f)[i]; val py = y0 + lh * floatArrayOf(0.72f, 0.26f, 0.2f, 0.2f, 0.25f, 0.76f, 0.76f, 0.5f)[i]
            val y = py - (1f - d * d) * h * 0.6f; val land = ((k - at - 0.05f) / 0.05f).coerceIn(0f, 1f); val sq = 1f - 0.25f * sin(land * PI.toFloat()) * (if (d >= 1f) 1f else 0f)
            c.save(); c.translate(px, y); c.scale(2f - sq, sq); dish(c, i, u); c.restore()
        }
        // laddu rain, piling up along the bottom
        val rain = ss(0.55f, 0.6f, k)
        if (rain > 0f) for (i in 0 until 46) {
            val q = ((k - 0.55f - hs(i, 21) * 0.22f) / 0.13f).coerceAtLeast(0f); if (q <= 0f) continue
            val rad = (11f + 7f * hs(i, 22)) * s; val lx = w * hs(i, 23); val rest = h - rad * (0.8f + 2.4f * hs(i, 24))
            val y = min(rest, -rad + q * q * (h + rad)); val b = if (y >= rest) abs(sin((q - 1f).coerceIn(0f, 1.2f) * 5f)) * 16f * s * (1f - (q - 1f).coerceIn(0f, 1f)) else 0f
            paintLaddu(c, lx, y - b + out * h * 0.4f, rad, fill, ink)
        }
        word(c, "DID YOU EAT?", w / 2f, h * 0.2f, 46f * s, w * 0.86f, pop(0.08f, 0.16f, k) * (1f - ss(0.54f, 0.58f, k)), -4f, Color.rgb(0xFF, 0xD2, 0x3C), Color.rgb(0x8E, 0x14, 0x34))
        word(c, "ONE MORE!", w / 2f, h * 0.2f, 56f * s, w * 0.86f, pop(0.6f, 0.68f, k) * (1f - ss(0.9f, 0.95f, k)) * (1f + 0.05f * sin(t * 12f)), 4f, Color.WHITE, Color.rgb(0xE0, 0x6A, 0x10))
    }

    private fun dish(c: Canvas, i: Int, u: Float) {
        ink.strokeWidth = max(1.6f, u * 0.09f); fill.shader = null
        when (i) {
            0 -> {   // rice mountain with sambar running down
                path.reset(); path.moveTo(-u * 1.7f, u * 0.7f); path.quadTo(-u * 1.1f, -u * 1.1f, 0f, -u * 1.25f); path.quadTo(u * 1.1f, -u * 1.1f, u * 1.7f, u * 0.7f); path.quadTo(0f, u * 1.1f, -u * 1.7f, u * 0.7f); path.close()
                fill.color = Color.rgb(0xFF, 0xFD, 0xF4); c.drawPath(path, fill); c.drawPath(path, ink)
                fill.color = Color.rgb(0xD9, 0x7A, 0x1E); path.reset(); path.moveTo(-u * 0.75f, -u * 0.55f); path.quadTo(0f, -u * 1.7f, u * 0.75f, -u * 0.55f); path.quadTo(u * 0.7f, u * 0.25f, u * 0.4f, -u * 0.05f); path.quadTo(u * 0.1f, u * 0.6f, -u * 0.15f, 0f); path.quadTo(-u * 0.55f, u * 0.35f, -u * 0.75f, -u * 0.55f); path.close(); c.drawPath(path, fill)
            }
            1 -> vada(c, u * 0.8f)
            2 -> curry(c, u, Color.rgb(0x6A, 0xA8, 0x30), Color.rgb(0xF4, 0xE8, 0xC0))
            3 -> curry(c, u, Color.rgb(0xE8, 0x8A, 0x22), Color.rgb(0xC0, 0x3A, 0x1A))
            4 -> curry(c, u, Color.rgb(0xC2, 0x2E, 0x34), Color.rgb(0xF0, 0xC0, 0x40))
            5 -> { fill.color = Color.rgb(0xF6, 0xDC, 0x92); r.set(-u * 1.1f, -u * 0.75f, u * 1.1f, u * 0.75f); c.drawOval(r, fill); c.drawOval(r, ink); fill.color = Color.rgb(0xE6, 0xBE, 0x62); for (j in 0..7) c.drawCircle(u * 0.9f * (hs(j, 41) - 0.5f) * 1.7f, u * 0.55f * (hs(j, 42) - 0.5f) * 1.7f, u * 0.14f, fill) }   // papad
            6 -> { for ((a, b) in listOf(-0.55f to 0.2f, 0.55f to 0.2f, 0f to -0.5f)) paintLaddu(c, a * u, b * u, u * 0.58f, fill, ink) }
            else -> { fill.color = Color.rgb(0xFF, 0xD8, 0x3A); path.reset(); path.moveTo(-u * 0.15f, -u * 1f); path.quadTo(u * 0.9f, 0f, -u * 0.1f, u * 0.95f); path.quadTo(0f, 0f, -u * 0.5f, -u * 0.85f); path.close(); c.drawPath(path, fill); c.drawPath(path, ink) }   // banana
        }
    }
    private fun vada(c: Canvas, q: Float) { fill.color = Color.rgb(0xC9, 0x82, 0x2C); c.drawCircle(0f, 0f, q, fill); c.drawCircle(0f, 0f, q, ink); fill.color = Color.rgb(0x4E, 0xA0, 0x3A); c.drawCircle(0f, 0f, q * 0.3f, fill); c.drawCircle(0f, 0f, q * 0.3f, ink); fill.color = Color.rgb(0xE8, 0xAE, 0x58); c.drawCircle(-q * 0.45f, -q * 0.45f, q * 0.13f, fill) }
    private fun curry(c: Canvas, u: Float, body: Int, bits: Int) { fill.color = body; r.set(-u * 0.95f, -u * 0.6f, u * 0.95f, u * 0.6f); c.drawOval(r, fill); c.drawOval(r, ink); fill.color = bits; for (j in 0..6) c.drawCircle(u * 1.3f * (hs(j, 43) - 0.5f), u * 0.75f * (hs(j, 44) - 0.5f), u * 0.15f, fill) }

    private fun badEyes(c: Canvas, w: Float, h: Float, k: Float, t: Float, hx: Float, hy: Float, s: Float) {
        val dark = env(k, 0f, 0.95f, 0.1f) * (1f - 0.55f * ss(0.35f, 0.8f, k))
        fill.color = Color.argb(al(0.5f * dark), 0x24, 0x12, 0x3C); c.drawRect(0f, 0f, w, h, fill)
        // warm glow and the golden ring that grows out of her flame, three waves
        val glow = env(k, 0.06f, 0.96f, 0.1f); val rad = max(w, h)
        if (glow > 0.01f) { fill.alpha = 255; fill.shader = RadialGradient(hx, hy, rad * 0.5f, Color.argb(al(0.55f * glow), 255, 190, 80), Color.argb(0, 255, 160, 60), Shader.TileMode.CLAMP); c.drawCircle(hx, hy, rad * 0.5f, fill); fill.shader = null }
        val front = ss(0.3f, 0.78f, k) * rad * 1.15f
        if (k in 0.3f..0.8f) for (i in 0..2) { val q = front - i * 26f * s; if (q > 0f) { line.color = Color.argb(al((0.9f - i * 0.28f) * (1f - ss(0.72f, 0.8f, k))), 255, 214, 100); line.strokeWidth = (9f - i * 2.6f) * s; c.drawCircle(hx, hy, q, line) } }
        for (i in 0 until 13) {
            val ex = w * (0.12f + 0.76f * ((i * 0.381f) % 1f)) + 9f * s * sin(t * 1.3f + i); val ey = h * (0.07f + 0.68f * ((i + 0.5f) / 13f)) + 8f * s * cos(t * 1.1f + i * 2f)
            val come = pop(0.02f + 0.012f * i, 0.12f + 0.012f * i, k); val d = kotlin.math.hypot(ex - hx, ey - hy)
            val hit = ((front - d) / (rad * 0.16f)).coerceIn(0f, 1f); val q = (24f + 9f * hs(i, 31)) * s
            if (hit < 0.35f) { val z = come * (1f - hit); if (z > 0.01f) { c.save(); c.translate(ex + (if (hit > 0f) sin(t * 70f) * 4f * s else 0f), ey); c.scale(z, z); badEye(c, q, t, i, hx - ex, hy - ey, hit > 0f); c.restore() } }
            else { val z = pop(0.35f, 1f, hit) * (1f - ss(0.93f, 1f, k)); flower(c, ex, ey, q * 1.05f * z, t * 0.8f + i, intArrayOf(Color.rgb(0xFF, 0x8E, 0x12), Color.rgb(0xFF, 0x5C, 0x8E), Color.rgb(0xFF, 0xFF, 0xF2), Color.rgb(0xFF, 0xC4, 0x24))[i % 4])
                val sp = 1f - hit; if (sp > 0f) for (j in 0..5) { val a = j * TAU / 6f; line.color = Color.argb(al(sp * 1.5f), 255, 236, 150); line.strokeWidth = 3f * s; c.drawLine(ex + cos(a) * q * 1.3f, ey + sin(a) * q * 1.3f, ex + cos(a) * q * 1.9f, ey + sin(a) * q * 1.9f, line) } }
        }
        word(c, "ALL GONE!", w / 2f, h * 0.2f, 58f * s, w * 0.84f, pop(0.78f, 0.86f, k) * (1f - ss(0.95f, 1f, k)), -4f, Color.rgb(0xFF, 0xE0, 0x62), Color.rgb(0xB0, 0x3C, 0x10))
    }
    private fun badEye(c: Canvas, q: Float, t: Float, i: Int, dx: Float, dy: Float, scared: Boolean) {
        fill.color = Color.rgb(0x6E, 0x4A, 0xA8)   // a grumpy purple smoke puff with one eye
        for (j in 0 until 7) { val a = j * TAU / 7f + 0.2f * sin(t * 2f + i); c.drawCircle(cos(a) * q * 0.72f, sin(a) * q * 0.6f, q * 0.48f, fill) }
        fill.color = Color.rgb(0x8C, 0x66, 0xC8); c.drawCircle(0f, 0f, q * 0.84f, fill)
        fill.color = Color.WHITE; r.set(-q * 0.6f, -q * 0.46f, q * 0.6f, q * 0.52f); c.drawOval(r, fill); ink.strokeWidth = max(1.6f, q * 0.07f); c.drawOval(r, ink)
        val n = max(1f, kotlin.math.hypot(dx, dy)); fill.color = Color.rgb(0xD0, 0x24, 0x3C); val px = dx / n * q * 0.2f; val py = dy / n * q * 0.14f
        c.drawCircle(px, py, q * (if (scared) 0.16f else 0.28f), fill); fill.color = Color.rgb(0x18, 0x0A, 0x1E); c.drawCircle(px, py, q * (if (scared) 0.08f else 0.14f), fill)
        ink.strokeWidth = q * 0.17f; val b = if (scared) -0.18f else 0.2f; c.drawLine(-q * 0.68f, -q * (0.62f + b), 0f, -q * (0.5f - b), ink); c.drawLine(0f, -q * (0.5f - b), q * 0.68f, -q * (0.62f + b), ink)
    }

    // ───────────── Auto Anna ─────────────

    private fun zigzag(c: Canvas, w: Float, h: Float, ph: PowerPhase, k: Float, t: Float, cx: Float, cy: Float, s: Float, facing: Int) {
        val f = facing.toFloat()
        if (ph == PowerPhase.FLY) {
            // a patch of road under the wheels, dashes rushing back, dust behind, and a honk at the start of every leg
            val y = cy + 7f * s; val e = env(k, 0f, 1f, 0.1f)
            fill.color = Color.argb(al(0.9f * e), 0x4A, 0x4E, 0x58); r.set(cx - 125f * s, y - 8f * s, cx + 125f * s, y + 11f * s); c.drawRoundRect(r, 9f * s, 9f * s, fill)
            c.save(); c.clipRect(r.left, r.top, r.right, r.bottom); line.color = Color.argb(al(e), 255, 236, 150); line.strokeWidth = 3.2f * s
            val off = (t * 520f * s) % (44f * s); var x = -4; while (x <= 4) { val q = cx + x * 44f * s - f * off; c.drawLine(q - 11f * s, y + 2f * s, q + 11f * s, y + 2f * s, line); x++ }; c.restore()
            for (i in 0 until 12) { val q = (t * 2.2f + i / 12f) % 1f; fill.color = Color.argb(al(0.55f * (1f - q) * e), 0xC8, 0xBC, 0xA4); c.drawCircle(cx - f * (48f + 120f * q) * s, y - (4f + 34f * q * hs(i, 51)) * s, (6f + 15f * q) * s, fill) }
            line.color = Color.argb(al(0.6f * e), 255, 255, 255); line.strokeWidth = 3.5f * s
            for (i in 0..4) { val q = (t * 3f + i * 0.21f) % 1f; val ly = y - (24f + i * 19f) * s; c.drawLine(cx - f * (62f + 50f * q) * s, ly, cx - f * (96f + 90f * q) * s, ly, line) }
            val p = pop(0f, 0.16f, k) * (1f - ss(0.45f, 0.58f, k))
            if (p > 0.01f) { val bx = (cx + f * 30f * s).coerceIn(w * 0.34f, w * 0.66f); val by = (cy - 138f * s).coerceAtLeast(34f * s); word(c, if (cy < h * 0.5f) "PEEP PEEP!" else "PAAM PAAM!", bx, by, 40f * s, w * 0.62f, p, 5f * sin(t * 24f), Color.rgb(0xFF, 0xD2, 0x1E), Color.rgb(0xB4, 0x1C, 0x22)) }
            // a surprised hen jumps out of the way
            val hk = ss(0.1f, 0.95f, k); val side = if (f > 0f) 0.2f else 0.8f; hen(c, w * side + f * -40f * s * hk, cy - sin(hk * PI.toFloat()) * 95f * s, 17f * s, t, -f, e)
        } else if (ph == PowerPhase.POSE) {
            val p = pop(0.1f, 0.35f, k) * (1f - ss(0.86f, 1f, k))
            word(c, "SHORT CUT!", w / 2f, h * 0.26f, 54f * s, w * 0.84f, p, -5f, Color.WHITE, Color.rgb(0x14, 0x8A, 0x4A))
            for (i in 0 until 8) { val q = ss(0f, 0.7f, k); fill.color = Color.argb(al(0.5f * (1f - q)), 0xC8, 0xBC, 0xA4); c.drawCircle(cx + (i - 3.5f) * 26f * s * (0.6f + q), cy - 8f * s * q, (9f + 14f * q) * s, fill) }
        }
    }
    private fun hen(c: Canvas, x: Float, y: Float, u: Float, t: Float, dir: Float, a: Float) {
        if (a < 0.05f) return
        c.save(); c.translate(x, y - u); c.scale(dir * a, a); fill.shader = null; ink.strokeWidth = u * 0.12f
        fill.color = Color.rgb(0xFF, 0xF4, 0xE2); path.reset(); path.moveTo(-u * 1.1f, -u * 0.7f); path.quadTo(-u * 0.9f, u * 0.8f, u * 0.2f, u * 0.75f); path.quadTo(u * 1.1f, u * 0.5f, u * 0.75f, -u * 1.1f); path.quadTo(u * 0.3f, -u * 1.5f, u * 0.15f, -u * 0.6f); path.quadTo(-u * 0.4f, -u * 0.1f, -u * 1.1f, -u * 0.7f); path.close(); c.drawPath(path, fill); c.drawPath(path, ink)
        c.save(); c.translate(-u * 0.1f, 0f); c.rotate(-50f * abs(sin(t * 22f))); fill.color = Color.rgb(0xE8, 0xC4, 0x92); r.set(-u * 0.95f, -u * 0.25f, u * 0.15f, u * 0.35f); c.drawOval(r, fill); c.drawOval(r, ink); c.restore()
        fill.color = Color.rgb(0xE2, 0x2C, 0x34); for (j in 0..2) c.drawCircle(u * (0.3f + j * 0.18f), -u * (1.35f + 0.1f * (j % 2)), u * 0.17f, fill)
        fill.color = Color.rgb(0xFF, 0xA8, 0x1E); path.reset(); path.moveTo(u * 0.75f, -u * 1.05f); path.lineTo(u * 1.25f, -u * 0.85f); path.lineTo(u * 0.72f, -u * 0.7f); path.close(); c.drawPath(path, fill)
        fill.color = Color.rgb(0x1E, 0x12, 0x10); c.drawCircle(u * 0.5f, -u * 0.95f, u * 0.13f, fill); line.color = Color.rgb(0xE8, 0x8E, 0x1E); line.strokeWidth = u * 0.14f
        for (j in intArrayOf(-1, 1)) c.drawLine(j * u * 0.22f, u * 0.7f, j * u * 0.42f, u * (1.1f + 0.15f * sin(t * 26f * j)), line); c.restore()
    }

    private val PAINTS = intArrayOf(Color.rgb(0xFF, 0xC8, 0x1E), Color.rgb(0x3E, 0xB8, 0x72), Color.rgb(0x4C, 0x9A, 0xE8), Color.rgb(0xFF, 0x7A, 0x5C), Color.rgb(0xB0, 0x7C, 0xE8), Color.rgb(0xFF, 0xA2, 0x2E))
    private fun jam(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float) {
        val lanes = 6; val u = min(w * 0.145f, h * 0.06f); val e = env(k, 0f, 1f, 0.07f)
        val green = ss(0.7f, 0.72f, k)
        for (l in 0 until lanes) {
            val y = h * (0.245f + 0.105f * l); val dir = if (l % 2 == 0) 1f else -1f
            fill.color = Color.argb(al(0.86f * e), 0x4A, 0x4E, 0x58); c.drawRect(0f, y - u * 0.1f, w, y + u * 0.42f, fill)
            line.color = Color.argb(al(0.8f * e), 255, 255, 255); line.strokeWidth = 2f * s; var d = 0f; while (d < w) { c.drawLine(d, y + u * 0.37f, d + 16f * s, y + u * 0.37f, line); d += 34f * s }
            for (i in 0 until 3) {
                val park = w * (0.19f + 0.31f * i) + (hs(l * 3 + i, 61) - 0.5f) * w * 0.05f; val order = if (dir > 0f) 2 - i else i   // the front one arrives first and leaves first
                val inn = ss(0.02f + order * 0.05f + l * 0.008f, 0.2f + order * 0.05f + l * 0.008f, k); val go = ((k - 0.72f - order * 0.025f - l * 0.006f) / 0.17f).coerceIn(0f, 1.5f)
                val start = if (dir > 0f) -u * 2.4f else w + u * 2.4f; val x = start + (park - start) * inn + dir * go * go * (w + u * 5f)
                if (x < -u * 2.3f || x > w + u * 2.3f) continue
                val stuck = inn >= 1f && go <= 0f; val beat = ((t * 2.3f + hs(l * 3 + i, 62)) % 1f); val hop = if (stuck && beat < 0.35f) abs(sin(beat / 0.35f * PI.toFloat())) * 4f * s else 0f
                paintMiniAuto(c, x, y - hop, u, dir, PAINTS[(l * 2 + i) % PAINTS.size], x / (u * 0.2f) * 1f, fill, ink, path, l + i)
                if (stuck && beat < 0.5f && (l + i) % 2 == 0) word(c, arrayOf("PEEP!", "PAAM!", "POM!", "HONK!")[(l + i) % 4], x + dir * u * 0.5f, y - u * 1.9f, 19f * s, u * 2f, pop(0f, 0.15f, beat) * (1f - ss(0.38f, 0.5f, beat)), dir * -8f, Color.rgb(0xFF, 0xDA, 0x2E), Color.rgb(0xC0, 0x1E, 0x28))
            }
        }
        // the traffic light
        val drop = pop(0.1f, 0.2f, k) * (1f - ss(0.93f, 1f, k)); val bw = 52f * s; val bh = 92f * s; val by = -bh - 30f * s + (bh + 50f * s) * drop
        line.color = Color.rgb(0x3A, 0x3E, 0x48); line.strokeWidth = 6f * s; c.drawLine(w / 2f, -10f, w / 2f, by, line)
        fill.color = Color.rgb(0x2C, 0x30, 0x3A); r.set(w / 2f - bw / 2f, by, w / 2f + bw / 2f, by + bh); c.drawRoundRect(r, 12f * s, 12f * s, fill); ink.strokeWidth = 2.6f * s; c.drawRoundRect(r, 12f * s, 12f * s, ink)
        for (i in 0..1) { val on = if (i == 0) 1f - green else green; val lc = if (i == 0) Color.rgb(0xFF, 0x3A, 0x3A) else Color.rgb(0x3E, 0xE8, 0x6A); val ly = by + bh * (0.28f + 0.44f * i)
            if (on > 0.5f) { fill.shader = RadialGradient(w / 2f, ly, 48f * s, col(lc, 0.6f), col(lc, 0f), Shader.TileMode.CLAMP); fill.alpha = 255; c.drawCircle(w / 2f, ly, 48f * s, fill); fill.shader = null }
            fill.color = if (on > 0.5f) lc else Color.rgb(0x50, 0x54, 0x5E); c.drawCircle(w / 2f, ly, 16f * s, fill); c.drawCircle(w / 2f, ly, 16f * s, ink) }
        word(c, "GO GO GO!", w / 2f, h * 0.2f, 52f * s, w * 0.84f, pop(0.72f, 0.78f, k) * (1f - ss(0.92f, 0.97f, k)), -5f, Color.rgb(0x5C, 0xF0, 0x80), Color.rgb(0x0E, 0x5A, 0x30))
    }

    private fun meter(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float) {
        val boom = 0.7f; val down = pop(0.03f, 0.16f, k); val mad = ss(0.24f, 0.62f, k)
        val bw = min(w * 0.8f, h * 0.46f); val bh = bw * 0.72f; val cx = w / 2f
        if (k < boom) {
            val sh = mad * 7f * s; val x = cx + sh * sin(t * 71f); val y = -bh + (bh + h * 0.2f) * down + sh * cos(t * 83f)
            c.save(); c.translate(x, y + bh / 2f); c.rotate(mad * 4f * sin(t * 37f)); val puff = 1f + 0.1f * mad + 0.05f * mad * sin(t * 24f); c.scale(puff, 2f - puff + 0.1f * mad)
            fill.color = Color.argb(70, 0, 0, 0); r.set(-bw / 2f + 6f * s, -bh / 2f + 10f * s, bw / 2f + 6f * s, bh / 2f + 10f * s); c.drawRoundRect(r, 26f * s, 26f * s, fill)
            fill.alpha = 255; fill.shader = LinearGradient(0f, -bh / 2f, 0f, bh / 2f, Color.rgb(0xFF, 0xD6, 0x4A), Color.rgb(0xE8, 0x9E, 0x12), Shader.TileMode.CLAMP); r.set(-bw / 2f, -bh / 2f, bw / 2f, bh / 2f); c.drawRoundRect(r, 26f * s, 26f * s, fill); fill.shader = null; ink.strokeWidth = 4f * s; c.drawRoundRect(r, 26f * s, 26f * s, ink)
            fill.color = Color.rgb(0x1C, 0x12, 0x10); r.set(-bw * 0.42f, -bh * 0.17f, bw * 0.42f, bh * 0.27f); c.drawRoundRect(r, 10f * s, 10f * s, fill); c.drawRoundRect(r, 10f * s, 10f * s, ink)
            text.style = Paint.Style.FILL; text.color = Color.rgb(0x7A, 0x1A, 0x1A); text.textSize = bh * 0.14f; c.drawText("AUTO METER", 0f, -bh * 0.27f, text)
            // the fare: 25 … then it races away
            val v = if (k < 0.24f) 25 else (25.0 + Math.pow(10.0, 1.0 + 5.1 * mad.toDouble()) + (t * 977f % 89f) * mad).toLong().toInt()
            val str = "Rs " + "%,d".format(java.util.Locale.US, min(v, 999999)); text.textSize = bh * 0.3f; val tw = text.measureText(str); if (tw > bw * 0.78f) text.textSize *= bw * 0.78f / tw
            text.color = if (mad > 0.75f && (t * 9f) % 1f < 0.5f) Color.rgb(0xFF, 0x4A, 0x3A) else Color.rgb(0xFF, 0xB0, 0x2A); c.drawText(str, 0f, bh * 0.05f + text.textSize * 0.36f, text)
            for (i in 0..2) { fill.color = if (((t * (3f + 9f * mad)).toInt() + i) % 3 == 0) Color.rgb(0xFF, 0x50, 0x40) else Color.rgb(0x8A, 0x3A, 0x1E); c.drawCircle((i - 1) * bw * 0.16f, bh * 0.39f, bh * 0.045f, fill) }
            c.restore()
            if (mad > 0.25f) for (i in 0 until 12) { val q = (t * 1.3f + i / 12f) % 1f; fill.color = Color.argb(al(0.5f * mad * (1f - q)), 0xE8, 0xE8, 0xEE); c.drawCircle(x + (if (i % 2 == 0) -1 else 1) * bw * (0.44f + 0.14f * q), y + bh * 0.2f - q * 120f * s, (10f + 26f * q) * s, fill) }
            if (mad > 0.5f) for (i in 0 until 6) { val q = (t * 2.6f + i / 6f) % 1f; val a = i * 1.7f + (t * 2.6f).toInt(); burst(c, x + cos(a) * bw * (0.5f + 0.18f * q), y + bh / 2f + sin(a) * bh * (0.55f + 0.2f * q), 17f * s * (1f - q), Color.rgb(0xFF, 0xF0, 0x7A), Color.rgb(0xFF, 0x8A, 0x1E), 5, a) }
            return
        }
        // it bursts: springs, coins and hearts everywhere, then the stamp
        val q = (k - boom) / (1f - boom); val my = h * 0.2f + bh / 2f; val fade = 1f - ss(0.86f, 1f, q)
        if (q < 0.1f) { fill.color = Color.argb(al(0.8f * (1f - q / 0.1f)), 255, 250, 220); c.drawRect(0f, 0f, w, h, fill) }
        if (q < 0.4f) { c.save(); c.translate(cx, my); val b = pop(0f, 0.1f, q) * (1f - ss(0.28f, 0.4f, q)); c.scale(b, b); burst(c, 0f, 0f, bw * 0.66f, Color.rgb(0xFF, 0x9A, 0x2A), Color.rgb(0xD0, 0x3A, 0x1A), 16); burst(c, 0f, 0f, bw * 0.48f, Color.rgb(0xFF, 0xE8, 0x7A), Color.rgb(0xFF, 0xB4, 0x2E), 16, 0.2f); c.restore() }
        for (i in 0 until 40) {
            val a = TAU * hs(i, 71); val sp = 0.35f + 0.65f * hs(i, 72); val x = cx + cos(a) * sp * w * 0.72f * (1f - (1f - q) * (1f - q)); val y = my + sin(a) * sp * h * 0.34f * (1f - (1f - q) * (1f - q)) + q * q * h * 0.42f
            val z = (12f + 9f * hs(i, 73)) * s
            when (i % 3) {
                0 -> heart(c, x, y, z, col(Color.rgb(0xFF, 0x4D, 0x7A), fade))
                1 -> { c.save(); c.translate(x, y); c.scale(max(0.15f, abs(cos(t * 7f + i))), 1f); fill.color = col(Color.rgb(0xFF, 0xC8, 0x2E), fade); c.drawCircle(0f, 0f, z, fill); line.color = col(Color.rgb(0xC0, 0x84, 0x10), fade); line.strokeWidth = z * 0.18f; c.drawCircle(0f, 0f, z * 0.72f, line); c.restore() }
                else -> { line.color = col(Color.rgb(0x8A, 0x94, 0xA4), fade); line.strokeWidth = 2.4f * s; path.reset(); for (j in 0..6) { val px = x + (j - 3) * z * 0.36f; val py = y + (if (j % 2 == 0) -z else z) * 0.6f; if (j == 0) path.moveTo(px, py) else path.lineTo(px, py) }; c.drawPath(path, line) }
            }
        }
        val st = ss(0.16f, 0.26f, q); if (st <= 0f) return
        val z = (1f + 1.6f * (1f - st)) * (1f - ss(0.92f, 1f, q))
        c.save(); c.translate(cx, my); c.rotate(-9f); c.scale(z, z); r.set(-w * 0.43f, -62f * s, w * 0.43f, 62f * s)
        fill.color = Color.argb(al(0.95f * st), 255, 252, 240); c.drawRoundRect(r, 18f * s, 18f * s, fill); line.color = col(Color.rgb(0x14, 0x8A, 0x4A), st); line.strokeWidth = 6f * s; c.drawRoundRect(r, 18f * s, 18f * s, line)
        text.style = Paint.Style.FILL; text.color = col(Color.rgb(0x14, 0x8A, 0x4A), st); text.textSize = 50f * s; val t1 = text.measureText("FREE"); text.textSize = min(50f * s, 50f * s * w * 0.6f / t1); c.drawText("FREE", 0f, -2f * s, text)
        text.textSize = 27f * s; val t2 = text.measureText("FOR FRIENDS"); if (t2 > w * 0.76f) text.textSize *= w * 0.76f / t2; c.drawText("FOR FRIENDS", 0f, 36f * s, text); c.restore()
    }
}
