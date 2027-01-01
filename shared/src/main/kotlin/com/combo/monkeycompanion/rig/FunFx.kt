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
import com.combo.monkeycompanion.character.Bubbu
import com.combo.monkeycompanion.character.Clucky
import com.combo.monkeycompanion.character.Paati
import com.combo.monkeycompanion.character.Tavvu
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
        "flying_slipper", "paati_feast", "bad_eyes", "traffic_jam", "crazy_meter", "panda_bowling", "bamboo_forest", "five_minutes", "tongue_catch", "glass_splat", "rain_party", "egg_shooter", "cross_road", "mystery_egg", "bug_catch", "light_show", "now_you_see_me", "paint_screen" -> phase == PowerPhase.POSE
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
            "panda_bowling" -> bowling(c, w, h, k, t, cx, cy, s)
            "bamboo_forest" -> forest(c, w, h, k, t, hx, hy, s)
            "five_minutes" -> fiveMinutes(c, w, h, k, t, s)
            "tongue_catch" -> tongue(c, w, h, k, t, s)
            "glass_splat" -> splat(c, w, h, k, t, cx, cy, s)
            "rain_party" -> rainParty(c, w, h, k, t, s)
            "egg_shooter" -> eggs(c, w, h, k, t, cx, cy, s)
            "cross_road" -> road(c, w, h, k, t, cx, cy, s)
            "mystery_egg" -> mystery(c, w, h, k, t, s)
            "bug_catch" -> bugs(c, w, h, k, t, s)
            "light_show" -> lightShow(c, w, h, k, t, s)
            "now_you_see_me" -> hideSeek(c, w, h, k, t, cx, cy, s)
            "paint_screen" -> paintScreen(c, w, h, k, t, s)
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

    // ───────────── Bubbu ─────────────

    private val PX = floatArrayOf(0f, 0.12f, 0.88f, 0.14f, 0.5f)
    private val PY = floatArrayOf(0f, 0.6f, 0.44f, 0.74f, 0.9f)

    private fun bowling(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float) {
        val out = Bubbu.BALL_OUT; val back = Bubbu.BALL_BACK; val aim = 0.42f; val hit = 0.52f
        val r0 = 21f * s; val rBig = min(w * 0.19f, h * 0.1f); val homeY = cy - r0
        // the lane
        val lane = env(k, 0.01f, 0.74f, 0.07f)
        if (lane > 0.01f) {
            path.reset(); path.moveTo(w * 0.33f, h * 0.2f); path.lineTo(w * 0.67f, h * 0.2f); path.lineTo(w * 0.9f, h); path.lineTo(w * 0.1f, h); path.close()
            fill.alpha = 255; fill.shader = LinearGradient(0f, h * 0.2f, 0f, h, Color.argb(al(0.92f * lane), 0xF2, 0xCC, 0x8E), Color.argb(al(0.92f * lane), 0xD8, 0x9C, 0x58), Shader.TileMode.CLAMP); c.drawPath(path, fill); fill.shader = null
            line.color = Color.argb(al(0.5f * lane), 0xA8, 0x6C, 0x34); line.strokeWidth = 2f * s; for (i in 1..5) { val q = i / 6f; c.drawLine(w * (0.33f + 0.34f * q), h * 0.2f, w * (0.1f + 0.8f * q), h, line) }
            line.color = Color.argb(al(lane), 0x8A, 0x50, 0x24); line.strokeWidth = 5f * s; c.drawLine(w * 0.33f, h * 0.2f, w * 0.1f, h, line); c.drawLine(w * 0.67f, h * 0.2f, w * 0.9f, h, line)
            fill.color = Color.argb(al(0.8f * lane), 0xE0, 0x4A, 0x3A); for (i in -1..1) { val ax = w * (0.5f + i * 0.11f); val ay = h * (0.62f + 0.02f * abs(i)); path.reset(); path.moveTo(ax, ay - 15f * s); path.lineTo(ax + 8f * s, ay + 8f * s); path.lineTo(ax - 8f * s, ay + 8f * s); path.close(); c.drawPath(path, fill) }
        }
        // ten bamboo pins, the back row first
        var n = 0
        for (row in 0..3) for (j in 0..(3 - row)) {
            val i = n++; val px = w * 0.5f + (j - (3 - row) / 2f) * w * 0.1f; val base = h * (0.3f + row * 0.022f); val ph = h * 0.088f * (1f + row * 0.05f)
            if (k < hit) { val z = pop(0.03f + i * 0.008f, 0.12f + i * 0.008f, k); if (z > 0.01f) { c.save(); c.translate(px, base); c.scale(z, z); pin(c, ph); c.restore() } }
            else {
                val q = (k - hit) / 0.3f; if (q > 1.2f) continue
                val vx = (px / w - 0.5f) * 2.4f + (hs(i, 81) - 0.5f) * 1.5f; val x = px + vx * w * 0.8f * q; val y = base - (0.5f + 0.35f * hs(i, 82)) * h * q * 1.5f + 1.9f * h * q * q
                c.save(); c.translate(x, y - ph / 2f); c.rotate((hs(i, 83) - 0.5f) * 2600f * q); c.translate(0f, ph / 2f); val z = 1f + 0.7f * q; c.scale(z, z); pin(c, ph); c.restore()
            }
        }
        // the ball
        if (k in out..back) {
            val x: Float; val y: Float; val r: Float
            if (k < aim) {
                val q = (k - out) / (aim - out) * (PX.size - 1); val j = q.toInt().coerceAtMost(PX.size - 2); val u = q - j
                val ax = if (j == 0) cx else PX[j] * w; val ay = if (j == 0) homeY else PY[j] * h
                x = ax + (PX[j + 1] * w - ax) * u; y = ay + (PY[j + 1] * h - ay) * u - sin(u * PI.toFloat()) * h * 0.07f; r = r0 + (rBig * 1.25f - r0) * ss(0f, 4f, q)
                for (g in 5 downTo 1) { fill.color = Color.argb(al(0.16f * (1f - g / 6f)), 120, 110, 140); val v = (q - g * 0.06f).coerceAtLeast(0f); val jj = v.toInt().coerceAtMost(PX.size - 2); val uu = v - jj; val bx = if (jj == 0) cx else PX[jj] * w; val by = if (jj == 0) homeY else PY[jj] * h; c.drawCircle(bx + (PX[jj + 1] * w - bx) * uu, by + (PY[jj + 1] * h - by) * uu - sin(uu * PI.toFloat()) * h * 0.07f, r * (1f - g * 0.08f), fill) }
                for (b in 1..3) { val d = q - b; if (d < 0f || d > 0.8f) continue; val e = pop(0f, 0.25f, d) * (1f - ss(0.5f, 0.8f, d)); word(c, "BOING!", (PX[b] * w).coerceIn(w * 0.24f, w * 0.76f), PY[b] * h - 62f * s, 32f * s, w * 0.42f, e, if (b % 2 == 0) 10f else -10f, Color.rgb(0xFF, 0xD2, 0x3C), Color.rgb(0x6A, 0x2C, 0x8A)) }
            } else if (k < hit) { val u = (k - aim) / (hit - aim); val a = u * u; x = w * 0.5f; y = h * (0.9f + (0.33f - 0.9f) * a); r = rBig * (1.25f - 0.45f * a)
                line.color = Color.argb(180, 255, 255, 255); line.strokeWidth = 5f * s; for (i in -2..2) c.drawLine(x + i * r * 0.45f, y + r * 1.1f, x + i * r * 0.5f, y + r * (1.5f + 1.6f * a), line)
            } else { val u = ss(0.6f, back, k); x = w * 0.5f + (cx - w * 0.5f) * u; y = h * 0.33f + (homeY - h * 0.33f) * u - sin(u * PI.toFloat()) * h * 0.16f; r = rBig * 0.8f + (r0 - rBig * 0.8f) * u }
            if (k in hit..0.66f) { val b = pop(hit, hit + 0.04f, k) * (1f - ss(0.6f, 0.66f, k)); c.save(); c.translate(w * 0.5f, h * 0.31f); c.scale(b, b); burst(c, 0f, 0f, w * 0.42f, Color.rgb(0xFF, 0xC8, 0x2E), Color.rgb(0xE2, 0x4E, 0x1C), 16); burst(c, 0f, 0f, w * 0.31f, Color.rgb(0xFF, 0xF4, 0xC2), Color.rgb(0xFF, 0xA8, 0x2E), 16, 0.2f); c.restore() }
            c.save(); c.translate(x, y); c.rotate((k - out) * 5200f); c.scale(r / 36f, r / 36f); PandaArt.ball(c); c.restore()
        }
        if (k in hit..(hit + 0.03f)) { fill.color = Color.argb(al(0.7f * (1f - (k - hit) / 0.03f)), 255, 255, 255); c.drawRect(0f, 0f, w, h, fill) }
        if (k > hit) for (i in 0 until 44) {   // confetti
            val q = ((k - hit) / 0.4f - 0.1f * hs(i, 84)); if (q <= 0f || q > 1f) continue
            fill.color = col(intArrayOf(Color.rgb(0xFF, 0x5C, 0x8E), Color.rgb(0x4C, 0xC0, 0xFF), Color.rgb(0xFF, 0xD2, 0x3C), Color.rgb(0x6C, 0xD8, 0x6A))[i % 4], 1f - ss(0.8f, 1f, q)); c.save(); c.translate(w * hs(i, 85), h * (-0.05f + 1.05f * q * (0.6f + 0.5f * hs(i, 86)))); c.rotate(t * 300f + i * 40f); c.drawRect(-5f * s, -3f * s, 5f * s, 3f * s, fill); c.restore()
        }
        word(c, "STRIKE!", w / 2f, h * 0.52f, 74f * s, w * 0.88f, pop(hit + 0.02f, hit + 0.1f, k) * (1f - ss(0.8f, 0.85f, k)) * (1f + 0.04f * sin(t * 14f)), -7f, Color.rgb(0xFF, 0xE2, 0x4A), Color.rgb(0xC8, 0x20, 0x3C))
        val dz = ss(0.89f, 0.92f, k) * (1f - ss(0.96f, 1f, k)); if (dz > 0.01f) for (i in 0 until 5) { val a = t * 5f + i * TAU / 5f; burst(c, cx + cos(a) * 40f * s, cy - 104f * s + sin(a) * 11f * s, 8f * s * dz, Color.rgb(0xFF, 0xEE, 0x6A), Color.rgb(0xE8, 0x9A, 0x1A), 5, a) }
    }
    /** A bowling pin cut from bamboo, standing on 0,0, [h] tall. */
    private fun pin(c: Canvas, h: Float) {
        path.reset(); path.moveTo(-h * 0.13f, 0f); path.cubicTo(-h * 0.24f, -h * 0.32f, -h * 0.16f, -h * 0.5f, -h * 0.085f, -h * 0.64f); path.cubicTo(-h * 0.17f, -h * 0.8f, -h * 0.12f, -h, 0f, -h); path.cubicTo(h * 0.12f, -h, h * 0.17f, -h * 0.8f, h * 0.085f, -h * 0.64f); path.cubicTo(h * 0.16f, -h * 0.5f, h * 0.24f, -h * 0.32f, h * 0.13f, 0f); path.close()
        fill.shader = null; fill.color = PandaArt.BAMBOO; c.drawPath(path, fill); c.save(); c.clipPath(path); fill.color = PandaArt.BAMBOO_LIGHT; c.drawRect(-h * 0.12f, -h, -h * 0.05f, 0f, fill); fill.color = Color.WHITE; c.drawRect(-h, -h * 0.72f, h, -h * 0.55f, fill); fill.color = Color.rgb(0xE8, 0x3E, 0x4A); c.drawRect(-h, -h * 0.66f, h, -h * 0.61f, fill); c.restore()
        ink.color = Color.rgb(0x2E, 0x5E, 0x1A); ink.strokeWidth = h * 0.045f; c.drawPath(path, ink); ink.color = Color.rgb(0x3A, 0x22, 0x10)
    }

    private fun forest(c: Canvas, w: Float, h: Float, k: Float, t: Float, hx: Float, hy: Float, s: Float) {
        val n = 9; val cw = min(w * 0.062f, 34f * s)
        val tint = env(k, 0f, 0.84f, 0.1f); fill.color = Color.argb(al(0.3f * tint), 0xC8, 0xF0, 0xB0); c.drawRect(0f, 0f, w, h, fill)
        for (pass in 0..1) for (i in 0 until n) {
            if (i % 2 != pass) continue
            val grow = pop(0.02f + 0.1f * hs(i, 91), 0.2f + 0.1f * hs(i, 91), k); if (grow <= 0f) continue
            val full = h * (0.62f + 0.3f * hs(i, 92)); val order = ((i * 4) % n) / n.toFloat()
            var eaten = 0f; var bite = 0; var last = -1f   // three big bites each
            for (b in 0..2) { val at = 0.34f + b * 0.145f + order * 0.13f; if (k > at) { eaten = (b + 1) / 3f; last = k - at; bite = b } }
            val top = h - full * grow * (1f - eaten); val x = w * (i + 0.5f) / n
            val shake = if (last in 0f..0.02f) 5f * s * sin(t * 90f) else 0f
            if (eaten < 0.99f) PandaArt.cane(c, x + shake, h + cw, top, cw, eaten > 0f, true, 1.6f * sin(t * 1.6f + i) * (1f - eaten))
            if (last in 0f..0.07f) {   // crumbs fly, CHOMP
                val q = last / 0.07f; for (j in 0 until 9) { fill.color = col(if (j % 2 == 0) PandaArt.BAMBOO else PandaArt.BAMBOO_LIGHT, 1f - q); c.drawCircle(x + (hs(j + i * 9, 93) - 0.5f) * w * 0.3f * q, top + (hs(j, 94) - 0.7f) * h * 0.1f * q + h * 0.1f * q * q, (4f + 5f * hs(j, 95)) * s, fill) }
            }
            if (last in 0f..0.05f && order * 3f % 1f < 0.1f) word(c, arrayOf("CHOMP!", "NOM!", "CRUNCH!")[bite], x.coerceIn(w * 0.2f, w * 0.8f), (top - 26f * s).coerceIn(h * 0.1f, h * 0.8f), 38f * s, w * 0.4f, pop(0f, 0.014f, last) * (1f - ss(0.035f, 0.05f, last)), if (i % 2 == 0) -9f else 9f, Color.WHITE, Color.rgb(0x2E, 0x7A, 0x22))
        }
        val bk = ss(0.82f, 0.84f, k) * (1f - ss(0.93f, 0.97f, k))
        if (bk > 0.01f) {
            val q = ((k - 0.82f) / 0.14f).coerceIn(0f, 1f); val mx = hx + (w * 0.5f - hx) * 0.1f; val my = hy - 30f * s
            for (i in 0 until 16) { val u = (q * 1.5f - i * 0.05f).coerceIn(0f, 1f); fill.color = Color.argb(al(0.42f * bk * (1f - 0.6f * u)), 0xA4, 0xDC, 0x6A); c.drawCircle(mx + (w * 0.5f + (hs(i, 96) - 0.5f) * w * 0.9f - mx) * u, my + (h * (0.2f + 0.34f * hs(i, 97)) - my) * u, (12f + 62f * u) * s, fill) }
            word(c, "BUUURP!", w / 2f + 5f * s * sin(t * 50f), h * 0.36f, 72f * s, w * 0.88f, pop(0.82f, 0.86f, k) * (1f - ss(0.93f, 0.97f, k)), -6f, Color.rgb(0xE6, 0xFF, 0x9C), Color.rgb(0x3E, 0x7E, 0x1E))
        }
    }

    private fun fiveMinutes(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float) {
        val nt = env(k, 0f, 1f, 0.08f); val ring = 0.56f; val wake = 0.72f; val again = 0.79f
        fill.alpha = 255; fill.shader = LinearGradient(0f, 0f, 0f, h, Color.argb(al(0.88f * nt), 0x1C, 0x1E, 0x52), Color.argb(al(0.7f * nt), 0x5C, 0x4C, 0x9A), Shader.TileMode.CLAMP); c.drawRect(0f, 0f, w, h, fill); fill.shader = null
        for (i in 0 until 34) { fill.color = Color.argb(al(nt * (0.45f + 0.55f * abs(sin(t * 1.7f + i)))), 255, 250, 210); c.drawCircle(w * hs(i, 101), h * 0.8f * hs(i, 102), (1.4f + 2f * hs(i, 103)) * s, fill) }
        val mo = pop(0.04f, 0.16f, k) * nt; fill.color = Color.argb(al(nt), 255, 240, 176); c.drawCircle(w * 0.2f, h * 0.14f, 36f * s * mo, fill); fill.color = Color.argb(al(0.5f * nt), 0xE6, 0xCC, 0x86); c.drawCircle(w * 0.2f - 10f * s, h * 0.14f - 7f * s, 7f * s * mo, fill); c.drawCircle(w * 0.2f + 12f * s, h * 0.14f + 9f * s, 5f * s * mo, fill)
        // the giant on his cloud
        val come = pop(0.06f, 0.2f, k); val go = ss(0.92f, 1f, k); val br = sin(t * 2.4f); val awake = k in wake..again
        val jump = if (awake) -h * 0.045f * sin(((k - wake) / (again - wake)) * PI.toFloat()) else 0f
        val z = w * 0.66f / 82f; val gy = h * 0.6f + (1f - come) * h * 0.8f + go * h * 0.8f + 6f * s * sin(t * 1.1f)
        c.save(); c.translate(w / 2f, gy + jump); cloud(c, w * 0.47f, t, 1f, true)
        c.save(); c.scale(z, z * (1f + 0.022f * br)); c.rotate(if (awake) 0f else 5f)
        PandaArt.head(c, if (awake) 1.25f else 0f, false, false, 2f, -3f, 0.4f, if (awake) 0.9f else 0.18f + 0.12f * br, 0f, true, cap = true); c.restore()
        cloud(c, w * 0.47f, t, 1f, false)
        fill.shader = null; for (d in intArrayOf(-1, 1)) { fill.color = PandaArt.BLACK; r.set(d * w * 0.2f - w * 0.075f, -w * 0.02f, d * w * 0.2f + w * 0.075f, w * 0.085f); c.drawOval(r, fill); ink.color = PandaArt.INK; ink.strokeWidth = 3f * s; c.drawOval(r, ink); ink.color = Color.rgb(0x3A, 0x22, 0x10) }
        // the sleepy bubble at his nose, bigger with every breath, until the alarm
        if (k > 0.2f && k < wake) { val q = (0.5f + 0.5f * br) * (0.6f + 0.6f * ss(0.2f, 0.7f, k)); val br0 = (8f + 50f * q) * s; val bx = 6f * z + br0 * 0.75f; val by = -21f * z + br0 * 0.35f
            fill.color = Color.argb(120, 0xC8, 0xF0, 0xFF); c.drawCircle(bx, by, br0, fill); line.color = Color.argb(230, 255, 255, 255); line.strokeWidth = 3f * s; c.drawCircle(bx, by, br0, line); fill.color = Color.argb(220, 255, 255, 255); c.drawCircle(bx - br0 * 0.35f, by - br0 * 0.4f, br0 * 0.16f, fill) }
        c.restore()
        if (k in 0.2f..ring + 0.1f) for (i in 0..3) { val q = (t * 0.36f + i * 0.25f) % 1f; val e = ss(0f, 0.15f, q) * (1f - ss(0.75f, 1f, q)); word(c, "Z", w * (0.66f + 0.2f * q + 0.03f * sin(q * 9f)), gy - 62f * z - q * h * 0.24f, (26f + 44f * q) * s, w * 0.3f, e, 12f * sin(q * 8f), Color.rgb(0xD6, 0xDC, 0xFF), Color.rgb(0x4A, 0x4C, 0x9E)) }
        // the alarm clock: rings, then is thrown away
        if (k > ring - 0.05f && k < 0.93f) {
            val fling = ((k - again) / 0.11f).coerceIn(0f, 1.3f); val inn = pop(ring - 0.05f, ring + 0.01f, k); val sh = if (fling <= 0f) 1f else 0f
            val ax = w * 0.74f + sh * 5f * s * sin(t * 95f) + fling * w * 0.5f; val ay = -60f * s + (h * 0.2f + 60f * s) * inn - sin(fling * PI.toFloat() * 0.7f) * h * 0.12f
            c.save(); c.translate(ax, ay); c.rotate(sh * 9f * sin(t * 70f) + fling * 720f); clock(c, 42f * s, t); c.restore()
            if (fling <= 0f && k > ring) { word(c, "RING!", w * 0.3f, h * 0.24f, 46f * s, w * 0.44f, pop(ring, ring + 0.03f, k) * (1f + 0.08f * sin(t * 40f)), -12f, Color.rgb(0xFF, 0xE0, 0x4A), Color.rgb(0xD0, 0x28, 0x34)); word(c, "RING!", w * 0.56f, h * 0.31f, 40f * s, w * 0.4f, pop(ring + 0.03f, ring + 0.06f, k) * (1f + 0.08f * sin(t * 40f + 2f)), 9f, Color.rgb(0xFF, 0xE0, 0x4A), Color.rgb(0xD0, 0x28, 0x34)) }
        }
        if (k in wake..(wake + 0.05f)) word(c, "POP!", w * 0.62f, gy - 8f * z, 44f * s, w * 0.4f, pop(wake, wake + 0.015f, k) * (1f - ss(wake + 0.03f, wake + 0.05f, k)), 8f, Color.WHITE, Color.rgb(0x3E, 0x8A, 0xD8))
        word(c, "5 MORE", w / 2f, h * 0.17f, 66f * s, w * 0.86f, pop(again, again + 0.05f, k) * (1f - ss(0.94f, 0.99f, k)), -4f, Color.WHITE, Color.rgb(0x5A, 0x3E, 0xB0))
        word(c, "MINUTES!", w / 2f, h * 0.17f + 66f * s, 66f * s, w * 0.86f, pop(again + 0.02f, again + 0.07f, k) * (1f - ss(0.94f, 0.99f, k)), -4f, Color.WHITE, Color.rgb(0x5A, 0x3E, 0xB0))
    }
    private val CL = floatArrayOf(-0.82f, 0.1f, 0.26f, -0.5f, 0.02f, 0.34f, -0.12f, 0.1f, 0.38f, 0.3f, 0.06f, 0.36f, 0.7f, 0.09f, 0.3f, 0.95f, 0.16f, 0.18f, -1f, 0.18f, 0.16f)
    private fun cloud(c: Canvas, u: Float, t: Float, a: Float, behind: Boolean) {
        for (i in 0 until CL.size / 3) { val b = 1f + 0.03f * sin(t * 1.5f + i); val dy = if (behind) -0.1f else 0.16f
            fill.shader = null; fill.color = if (behind) col(Color.rgb(0xC4, 0xCC, 0xF2), a) else col(Color.rgb(0xF4, 0xF6, 0xFF), a); c.drawCircle(CL[i * 3] * u, (CL[i * 3 + 1] + dy) * u, CL[i * 3 + 2] * u * b * (if (behind) 1f else 0.86f), fill) }
    }
    private fun clock(c: Canvas, q: Float, t: Float) {
        ink.color = Color.rgb(0x4A, 0x12, 0x1C); ink.strokeWidth = q * 0.09f; fill.shader = null
        for (d in intArrayOf(-1, 1)) { c.drawLine(d * q * 0.55f, q * 0.75f, d * q * 0.8f, q * 1.12f, ink); c.save(); c.rotate(d * 36f); fill.color = Color.rgb(0xFF, 0xD0, 0x3C); r.set(-q * 0.4f, -q * 1.45f, q * 0.4f, -q * 0.8f); c.drawArc(r, 180f, 180f, true, fill); c.drawArc(r, 180f, 180f, true, ink); c.restore() }
        fill.color = Color.rgb(0xE8, 0x3A, 0x4A); c.drawCircle(0f, 0f, q, fill); c.drawCircle(0f, 0f, q, ink); fill.color = Color.rgb(0xFF, 0xFD, 0xF4); c.drawCircle(0f, 0f, q * 0.76f, fill)
        ink.strokeWidth = q * 0.07f; for (i in 0 until 12) { val a = i * TAU / 12f; c.drawLine(cos(a) * q * 0.62f, sin(a) * q * 0.62f, cos(a) * q * 0.7f, sin(a) * q * 0.7f, ink) }
        ink.strokeWidth = q * 0.11f; c.drawLine(0f, 0f, 0f, -q * 0.5f, ink); c.drawLine(0f, 0f, q * 0.34f, q * 0.14f, ink); ink.color = Color.rgb(0x3A, 0x22, 0x10)
    }

    // ───────────── Tavvu ─────────────

    /** Flies to catch: where each one is zapped (screen fractions) and when. */
    private val FX = floatArrayOf(0.2f, 0.8f, 0.3f, 0.72f, 0.5f)
    private val FY = floatArrayOf(0.3f, 0.2f, 0.12f, 0.38f, 0.24f)
    private const val ZAP0 = 0.2f
    private const val ZAPS = 0.1f

    private fun tongue(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float) {
        val up = pop(0.02f, 0.13f, k) * (1f - ss(0.93f, 1f, k)); val z = w * 0.8f / 92f; val gy = h * 1.0f + (1f - up) * z * 90f - z * 4f
        val n = FX.size; val q = (k - ZAP0) / ZAPS; val cur = if (q >= 0f && q < n) q.toInt() else -1; val u = if (cur >= 0) q - cur else 0f
        val reach = if (cur >= 0) ss(0.18f, 0.36f, u) * (1f - ss(0.46f, 0.72f, u)) else 0f
        val boss = cur == n - 1; val gulp = k > ZAP0 + n * ZAPS - 0.02f && k < 0.78f
        // flies
        for (i in 0 until n) {
            val at = ZAP0 + (i + 0.36f) * ZAPS; val big = i == n - 1; val r0 = (if (big) 30f else 17f) * s
            val inn = pop(0.03f + i * 0.02f, 0.12f + i * 0.02f, k); if (inn <= 0f) continue
            val wob = 1f - ss(at - 0.03f, at, k); val fx = FX[i] * w + wob * w * 0.1f * sin(t * (4f + i) + i * 2f); val fy = FY[i] * h + wob * h * 0.05f * cos(t * (5.3f + i) + i)
            if (k < at) fly(c, fx, fy, r0 * inn, t, big, false)
            else if (cur == i && reach > 0.01f) { val mx = w / 2f; val my = gy - 17f * z; fly(c, mx + (fx - mx) * reach, my + (fy - my) * reach, r0, t, big, true) }
        }
        // the giant frog, rising from the bottom edge
        val tx = if (cur >= 0) FX[cur] * w else w * (0.5f + 0.2f * sin(t * 2f)); val ty = if (cur >= 0) FY[cur] * h else h * 0.25f
        c.save(); c.translate(w / 2f, gy); c.scale(z, z)
        val look = ((tx - w / 2f) / w * 9f); val after = k > 0.8f
        FrogArt.head(c, if (gulp) 0f else 1f, k in 0.78f..0.8f, if (after) 0f else look, if (after) 3.4f else -3.4f, if (reach > 0.02f || (cur >= 0 && u < 0.2f)) 1f else if (gulp) 0f else 0.3f, if (gulp) 0.9f * abs(sin(k * 60f)) else 0f, true, cross = after)
        c.restore()
        if (reach > 0.01f) {   // the long sticky tongue, over the face
            val mx = w / 2f; val my = gy - 15f * z; val ex = mx + (tx - mx) * reach; val ey = my + (ty - my) * reach; val bend = w * 0.1f * (if (cur % 2 == 0) 1f else -1f) * (1f - reach * 0.7f)
            path.reset(); path.moveTo(mx, my); path.quadTo((mx + ex) / 2f + bend, (my + ey) / 2f, ex, ey)
            line.color = Color.rgb(0xB0, 0x36, 0x54); line.strokeWidth = (if (boss) 34f else 26f) * s; c.drawPath(path, line); line.color = Color.rgb(0xFF, 0x86, 0x9C); line.strokeWidth = (if (boss) 27f else 20f) * s; c.drawPath(path, line); line.color = Color.argb(130, 255, 255, 255); line.strokeWidth = 4f * s; c.drawPath(path, line)
            fill.color = Color.rgb(0xFF, 0x86, 0x9C); c.drawCircle(ex, ey, (if (boss) 25f else 18f) * s, fill); ink.color = Color.rgb(0xB0, 0x36, 0x54); ink.strokeWidth = 3.4f * s; c.drawCircle(ex, ey, (if (boss) 25f else 18f) * s, ink); ink.color = Color.rgb(0x3A, 0x22, 0x10)
            fly(c, ex, ey, (if (boss) 30f else 17f) * s, t, boss, true)
        }
        if (cur >= 0) { val e = pop(0.34f, 0.48f, u) * (1f - ss(0.82f, 0.98f, u)); word(c, arrayOf("SLURP!", "ZAP!", "YUM!", "SLURP!", "GOTCHA!")[cur], (tx + (if (tx < w / 2f) 0.16f else -0.16f) * w).coerceIn(w * 0.3f, w * 0.7f), ty + 52f * s, (if (boss) 62f else 42f) * s, w * (if (boss) 0.8f else 0.5f), e, if (cur % 2 == 0) -9f else 9f, Color.WHITE, Color.rgb(0xD0, 0x2E, 0x5E)) }
        word(c, "GULP!", w / 2f, h * 0.36f, 64f * s, w * 0.8f, pop(0.7f, 0.74f, k) * (1f - ss(0.8f, 0.83f, k)), 0f, Color.rgb(0xE0, 0xFF, 0x9C), Color.rgb(0x2E, 0x7A, 0x22))
        if (k > 0.8f) {   // one more lands right on his nose
            val a = ss(0.8f, 0.87f, k); val nx = w / 2f; val ny = gy - 30f * z; fly(c, nx + (1f - a) * w * 0.4f * cos(t * 7f), ny - (1f - a) * h * 0.3f, 20f * s, if (a >= 1f) 0.2f else t, false, false)
            word(c, "HI!", w * 0.5f, gy - 82f * z, 40f * s, w * 0.3f, pop(0.87f, 0.9f, k) * (1f - ss(0.95f, 0.99f, k)), 8f, Color.WHITE, Color.rgb(0x5A, 0x4A, 0x6A))
        }
    }
    private fun fly(c: Canvas, x: Float, y: Float, r0: Float, t: Float, boss: Boolean, caught: Boolean) {
        if (r0 < 1f) return
        c.save(); c.translate(x, y); ink.strokeWidth = max(1.4f, r0 * 0.1f); fill.shader = null
        for (d in intArrayOf(-1, 1)) { c.save(); c.rotate(d * (38f + 24f * sin(t * 70f)) ); fill.color = Color.argb(190, 0xD6, 0xF0, 0xFF); r.set(-r0 * 0.34f, -r0 * 1.5f, r0 * 0.34f, -r0 * 0.3f); c.drawOval(r, fill); c.drawOval(r, ink); c.restore() }
        fill.color = Color.rgb(0x5A, 0x52, 0x78); c.drawCircle(0f, 0f, r0 * 0.74f, fill); c.drawCircle(0f, 0f, r0 * 0.74f, ink)
        for (d in intArrayOf(-1, 1)) { fill.color = Color.WHITE; c.drawCircle(d * r0 * 0.3f, -r0 * 0.14f, r0 * 0.28f, fill); fill.color = Color.rgb(0x1A, 0x10, 0x1A); c.drawCircle(d * r0 * 0.3f, -r0 * (if (caught) 0.14f else 0.08f), r0 * (if (caught) 0.08f else 0.14f), fill) }
        if (caught) { fill.color = Color.rgb(0xC0, 0x38, 0x54); c.drawCircle(0f, r0 * 0.34f, r0 * 0.16f, fill) } else { path.reset(); path.moveTo(-r0 * 0.2f, r0 * 0.26f); path.quadTo(0f, r0 * 0.46f, r0 * 0.2f, r0 * 0.26f); c.drawPath(path, ink) }
        if (boss) { path.reset(); path.moveTo(-r0 * 0.5f, -r0 * 0.62f); path.lineTo(-r0 * 0.56f, -r0 * 1.2f); path.lineTo(-r0 * 0.22f, -r0 * 0.9f); path.lineTo(0f, -r0 * 1.32f); path.lineTo(r0 * 0.22f, -r0 * 0.9f); path.lineTo(r0 * 0.56f, -r0 * 1.2f); path.lineTo(r0 * 0.5f, -r0 * 0.62f); path.close(); fill.color = Color.rgb(0xFF, 0xD0, 0x3C); c.drawPath(path, fill); c.drawPath(path, ink) }
        c.restore()
    }

    private fun splat(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float) {
        val out = Tavvu.JUMP; val hit = 0.25f; val off = 0.74f; if (k < out) return
        val z = w * 0.9f / 150f; val my = h * 0.36f
        val smearTop = my; val slide = ss(0.42f, off, k); val y1 = my + slide * slide * h * 0.3f
        if (k > hit && k < 0.95f) {   // wet smears left on the glass where he slid
            val a = 1f - ss(0.84f, 0.95f, k); for (d in floatArrayOf(-0.34f, -0.13f, 0.13f, 0.34f)) { val x = w / 2f + d * w; fill.color = Color.argb(al(0.2f * a), 0x9C, 0xE0, 0x7C); r.set(x - 15f * s, smearTop, x + 15f * s, y1 + 40f * s); c.drawRoundRect(r, 15f * s, 15f * s, fill); fill.color = Color.argb(al(0.4f * a), 255, 255, 255); r.set(x - 9f * s, smearTop + 8f * s, x - 5f * s, y1 + 20f * s); c.drawRoundRect(r, 2f * s, 2f * s, fill) }
        }
        if (k < hit) {   // leaps straight at you
            val u = (k - out) / (hit - out); val a = u * u; val x = cx + (w / 2f - cx) * u; val y = cy - 36f * s + (my - cy + 36f * s) * u - sin(u * PI.toFloat()) * h * 0.12f
            line.color = Color.argb(150, 255, 255, 255); line.strokeWidth = 5f * s; for (i in 0 until 14) { val g = i * TAU / 14f; val d0 = w * (0.3f + 0.5f * a); c.drawLine(x + cos(g) * d0, y + sin(g) * d0, x + cos(g) * d0 * 1.35f, y + sin(g) * d0 * 1.35f, line) }
            c.save(); c.translate(x, y); val zz = z * (0.14f + 0.86f * a); c.scale(zz, zz); FrogArt.splat(c, 0f, 1.1f, 0f, false); c.restore(); return
        }
        val m = k - hit; val shake = (1f - ss(0f, 0.07f, m)) * 10f * s * sin(t * 95f)
        if (m < 0.03f) { fill.color = Color.argb(al(0.65f * (1f - m / 0.03f)), 255, 255, 255); c.drawRect(0f, 0f, w, h, fill) }
        val ring = (m / 0.12f).coerceIn(0f, 1f)
        if (ring < 1f) for (i in 0 until 22) { val g = i * TAU / 22f + hs(i, 121); val d = w * (0.36f + 0.5f * ring * (0.6f + 0.6f * hs(i, 122))); fill.color = Color.argb(al(0.9f * (1f - ring)), 0x7C, 0xD0, 0xF4); c.drawCircle(w / 2f + cos(g) * d, my + sin(g) * d, (5f + 9f * hs(i, 123)) * s, fill) }
        val fall = ss(off, off + 0.09f, k); val sq = 1f + 0.16f * (1f - ss(0f, 0.09f, m)) * cos(m * 150f)
        if (fall < 1f) { c.save(); c.translate(w / 2f + shake, y1 + fall * fall * h); c.rotate(2.5f * sin(t * 2f) * slide + fall * 30f); c.scale(z * sq, z * (2f - sq)); FrogArt.splat(c, slide * (1f - fall), if (k in 0.36f..0.385f || k in 0.5f..0.52f) 0f else 1f, if (fall > 0f) 1f else 0f, true); c.restore() }
        word(c, "SPLAT!", w / 2f, h * 0.11f, 78f * s, w * 0.88f, pop(hit, hit + 0.05f, k) * (1f - ss(0.44f, 0.47f, k)), -6f, Color.rgb(0xD8, 0xFF, 0x7A), Color.rgb(0x1E, 0x7A, 0x2E))
        if (k > 0.47f && k < off) { val e = pop(0.47f, 0.52f, k) * (1f - ss(off - 0.03f, off, k)); word(c, "SQUEEEAK", w / 2f + 4f * s * sin(t * 60f), h * 0.12f, 50f * s, w * 0.86f, e, 4f * sin(t * 18f), Color.WHITE, Color.rgb(0x3E, 0x8A, 0xD8)) }
        word(c, "PLOP!", w / 2f, h * 0.86f, 58f * s, w * 0.7f, pop(0.82f, 0.86f, k) * (1f - ss(0.93f, 0.97f, k)), -4f, Color.rgb(0xBF, 0xEC, 0xFF), Color.rgb(0x1E, 0x66, 0xB0))
    }

    private val GREENS = intArrayOf(Color.rgb(0x8C, 0xD0, 0x60), Color.rgb(0x5C, 0xC8, 0xA0), Color.rgb(0xC4, 0xD8, 0x4C), Color.rgb(0x78, 0xB8, 0xE8))
    private fun rainParty(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float) {
        val e = env(k, 0f, 1f, 0.06f); val sun = ss(0.66f, 0.78f, k); val wet = (1f - sun)
        fill.color = Color.argb(al(0.42f * e * (0.25f + 0.75f * wet)), 0x4A, 0x66, 0x8E); c.drawRect(0f, 0f, w, h, fill)
        if (sun > 0f) {   // the sun and a rainbow over everything
            fill.alpha = 255; fill.shader = RadialGradient(w * 0.82f, h * 0.1f, w * 0.5f, Color.argb(al(0.8f * sun * e), 255, 236, 150), Color.argb(0, 255, 236, 150), Shader.TileMode.CLAMP); c.drawCircle(w * 0.82f, h * 0.1f, w * 0.5f, fill); fill.shader = null
            fill.color = Color.argb(al(sun * e), 0xFF, 0xD8, 0x4A); c.drawCircle(w * 0.82f, h * 0.1f, 34f * s, fill)
            val cols = intArrayOf(0xFF5A5A, 0xFF9E3C, 0xFFE04A, 0x6CD86A, 0x4CB0F0, 0x9A7AE8); line.strokeCap = Paint.Cap.BUTT
            for (i in cols.indices) { val rad = w * 0.66f - i * 15f * s; line.color = Color.argb(al(0.72f * sun * e), cols[i] shr 16 and 255, cols[i] shr 8 and 255, cols[i] and 255); line.strokeWidth = 15.5f * s; r.set(w / 2f - rad, h * 0.66f - rad * 1.25f, w / 2f + rad, h * 0.66f + rad * 1.25f); c.drawArc(r, 180f, 180f * sun, false, line) }; line.strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until 70) {   // rain
            val q = (t * (1.5f + 0.6f * hs(i, 131)) + hs(i, 132)) % 1f; val a = e * wet * ss(0.08f, 0.14f, k); if (a <= 0.02f) break
            val x = w * (hs(i, 133) * 1.15f - 0.05f) - q * 26f * s; val y = h * (0.06f + 0.9f * q); line.color = Color.argb(al(0.75f * a), 0xBE, 0xE6, 0xFF); line.strokeWidth = (1.8f + 1.6f * hs(i, 134)) * s; c.drawLine(x, y, x - 4f * s, y + 20f * s, line)
        }
        val cl = pop(0f, 0.1f, k) * (1f - ss(0.66f, 0.8f, k) * 1.2f); if (cl > 0f) for (d in intArrayOf(-1, 1)) { c.save(); c.translate(w / 2f + d * w * (0.27f + 0.8f * (1f - cl)), h * 0.055f); for (i in 0..4) { fill.color = Color.argb(al(e), 0x8E, 0x9E, 0xBC); c.drawCircle((i - 2) * w * 0.11f, (if (i % 2 == 0) 8f else -6f) * s, w * (0.1f + 0.02f * (i % 2)), fill) }; c.restore() }
        // the pond
        val level = h * (1f - 0.34f * ss(0.1f, 0.36f, k) * (1f - ss(0.92f, 1f, k)))
        path.reset(); path.moveTo(0f, h); var x0 = 0f; while (x0 <= w + 1f) { path.lineTo(x0, level + 5f * s * sin(x0 / (34f * s) + t * 2.6f)); x0 += 12f * s }; path.lineTo(w, level); path.lineTo(w, h); path.close()
        fill.alpha = 255; fill.shader = LinearGradient(0f, level, 0f, h, Color.argb(205, 0x7C, 0xD4, 0xF0), Color.argb(225, 0x2E, 0x86, 0xC8), Shader.TileMode.CLAMP); c.drawPath(path, fill); fill.shader = null
        if (wet > 0.3f && k > 0.2f) for (i in 0 until 9) { val q = (t * 1.3f + hs(i, 136)) % 1f; line.color = Color.argb(al(0.6f * (1f - q)), 255, 255, 255); line.strokeWidth = 2f * s; val x = w * hs(i, 137); val y = level + (h - level) * (0.14f + 0.7f * hs(i, 138)); r.set(x - 24f * s * q, y - 7f * s * q, x + 24f * s * q, y + 7f * s * q); c.drawOval(r, line) }
        for (i in 0..1) { val x = ((t * 0.07f + i * 0.5f + 0.1f) % 1.3f - 0.15f) * w; boat(c, x, level + (if (i == 0) 3f else 58f) * s + 4f * s * sin(t * 2f + i), (if (i == 0) 24f else 32f) * s, 6f * sin(t * 2.2f + i), if (i == 0) Color.rgb(0xFF, 0xF6, 0xE2) else Color.rgb(0xFF, 0xC4, 0xD2)) }
        // the frog choir on lily pads
        for (i in 0..3) {
            val inn = pop(0.26f + i * 0.03f, 0.38f + i * 0.03f, k); if (inn <= 0.02f) continue
            val x = w * (0.17f + 0.22f * i); val y = level + (26f + (if (i % 2 == 0) 0f else 52f)) * s + 4f * s * sin(t * 1.8f + i); val u = 23f * s * (1f - ss(0.92f, 1f, k))
            fill.color = Color.rgb(0x3E, 0x9A, 0x48); r.set(x - u * 1.7f, y - u * 0.4f, x + u * 1.7f, y + u * 0.5f); c.drawArc(r, 20f, 330f, true, fill); ink.strokeWidth = 2.2f * s; c.drawArc(r, 20f, 330f, true, ink)
            val beat = (t * 1.5f + i * 0.5f) % 2f; val sing = if (beat < 1f) sin(beat * PI.toFloat()) else 0f; val jump = if (sun > 0.5f) abs(sin(t * 7f + i)) * 15f * s else 0f
            c.save(); c.translate(x, y + u * 0.2f - jump); val z = u * 1.9f / 92f * inn * 1.5f; c.scale(z, z); FrogArt.chorus(c, GREENS[i], sing, sun > 0.5f); c.restore()
            if (beat < 0.9f && sun < 0.5f && i % 2 == (t / 2f).toInt() % 2) word(c, arrayOf("RIBBIT!", "CROAK!", "RIBBIT!", "GRONK!")[i], x.coerceIn(w * 0.2f, w * 0.8f), y - u * 4.3f - beat * 14f * s, 26f * s, w * 0.34f, pop(0f, 0.2f, beat) * (1f - ss(0.7f, 0.9f, beat)), if (i % 2 == 0) -8f else 8f, Color.WHITE, Color.rgb(0x2A, 0x7A, 0x3A))
        }
        for (i in 0 until 7) { val q = (t * 0.45f + hs(i, 141)) % 1f; val a = e * ss(0.36f, 0.42f, k) * sin(q * PI.toFloat()); if (a < 0.03f) continue; val x = w * hs(i, 142) + 16f * s * sin(t * 3f + i); val y = level - q * h * 0.4f; fill.color = Color.argb(al(a), 255, 255, 255); val u = 7f * s; r.set(x - u, y - u * 0.7f, x + u, y + u * 0.7f); c.drawOval(r, fill); line.color = fill.color; line.strokeWidth = 2.6f * s; c.drawLine(x + u * 0.9f, y, x + u * 0.9f, y - u * 3f, line); c.drawLine(x + u * 0.9f, y - u * 3f, x + u * 2f, y - u * 2.2f, line) }
        word(c, "RAIN PARTY!", w / 2f, h * 0.24f, 58f * s, w * 0.88f, pop(0.12f, 0.18f, k) * (1f - ss(0.32f, 0.36f, k)), -5f, Color.rgb(0xCF, 0xF2, 0xFF), Color.rgb(0x1E, 0x5A, 0xA8))
        word(c, "YAAAY!", w / 2f, h * 0.3f, 66f * s, w * 0.84f, pop(0.76f, 0.82f, k) * (1f - ss(0.92f, 0.97f, k)) * (1f + 0.05f * sin(t * 13f)), 5f, Color.WHITE, Color.rgb(0xE8, 0x5A, 0x8C))
    }
    /** A folded paper boat, [u] = half its length. */
    private fun boat(c: Canvas, x: Float, y: Float, u: Float, rot: Float, col: Int) {
        c.save(); c.translate(x, y); c.rotate(rot); fill.shader = null; ink.strokeWidth = max(1.8f, u * 0.08f)
        fill.color = col; path.reset(); path.moveTo(0f, -u * 1.05f); path.lineTo(u * 0.5f, -u * 0.1f); path.lineTo(-u * 0.5f, -u * 0.1f); path.close(); c.drawPath(path, fill); c.drawPath(path, ink)
        path.reset(); path.moveTo(-u, -u * 0.3f); path.lineTo(u, -u * 0.3f); path.lineTo(u * 0.6f, u * 0.4f); path.lineTo(-u * 0.6f, u * 0.4f); path.close(); c.drawPath(path, fill); c.drawPath(path, ink); c.restore()
    }

    // ───────────── Clucky ─────────────

    private val SX = floatArrayOf(0.24f, 0.78f, 0.52f, 0.2f, 0.82f, 0.36f, 0.68f)
    private val SY = floatArrayOf(0.2f, 0.3f, 0.12f, 0.46f, 0.52f, 0.62f, 0.72f)
    private val SPLATS = arrayOf("SPLAT!", "POW!", "SPLOSH!", "SPLAT!", "PLOP!", "SQUISH!", "SPLAT!")

    private fun eggs(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float) {
        val fly = 0.055f; val n = Clucky.SHOTS; val gone = ss(0.95f, 1f, k); val sx = cx; val sy = cy - 34f * s
        for (i in 0 until n - 1) {   // the splats first, then the eggs still in the air
            val q = (k - Clucky.shotAt(i) - fly) / 0.5f; if (q <= 0f) continue
            val u = w * (0.15f + 0.035f * hs(i, 151)); val e = pop(0f, 0.07f, q); c.save(); c.translate(SX[i] * w, SY[i] * h); c.scale(e, e); HenArt.splat(c, u, u * 2.1f * ss(0.15f, 1.1f, q), i, 1f - gone); c.restore()
        }
        for (i in 0 until n - 1) {
            val at = Clucky.shotAt(i); val q = (k - at - fly) / 0.5f
            if (k in at..(at + fly)) { val u = (k - at) / fly; flyingEgg(c, sx + (SX[i] * w - sx) * u, sy + (SY[i] * h - sy) * u - sin(u * PI.toFloat()) * h * 0.06f, (9f + 34f * u * u) * s, t * 900f, sx, sy, s) }
            if (q in 0f..0.2f) { for (j in 0 until 9) { val g = j * TAU / 9f + i; val d = w * 0.5f * q; fill.color = Color.argb(al(0.9f * (1f - q / 0.2f)), 255, 250, 236); c.drawCircle(SX[i] * w + cos(g) * (w * 0.1f + d), SY[i] * h + sin(g) * (w * 0.1f + d), (4f + 5f * hs(j, 152)) * s, fill) }
                word(c, SPLATS[i], (SX[i] * w).coerceIn(w * 0.28f, w * 0.72f), SY[i] * h - w * 0.19f, 42f * s, w * 0.5f, pop(0f, 0.04f, q) * (1f - ss(0.14f, 0.2f, q)), if (i % 2 == 0) -9f else 9f, Color.rgb(0xFF, 0xD8, 0x3C), Color.rgb(0xC8, 0x4A, 0x14)) }
        }
        for (i in 0 until n) { val d = k - Clucky.shotAt(i); if (d in 0f..0.03f) { val a = 1f - d / 0.03f; for (j in 0..5) { fill.color = Color.argb(al(0.6f * a), 255, 255, 255); val g = -PI.toFloat() * (0.15f + 0.7f * j / 5f); c.drawCircle(sx + cos(g) * 46f * s * (1.3f - a), sy + sin(g) * 40f * s * (1.3f - a), 9f * s * a, fill) } } }
        // the last egg: it lands softly, wobbles, cracks, and says hi
        val at = Clucky.shotAt(n - 1); val mx = w / 2f; val my = h * 0.42f; val big = w * 0.17f
        if (k > at) {
            val u = ((k - at) / 0.1f).coerceIn(0f, 1f); val crack = 0.76f
            if (k < crack) { val sh = ss(0.66f, crack, k) * sin(t * 62f); c.save(); c.translate(sx + (mx - sx) * u, sy + (my - sy) * u - sin(u * PI.toFloat()) * h * 0.1f); c.rotate(720f * (1f - u) * (1f - u) + 10f * sh); val z = 0.15f + 0.85f * u; c.scale(z, z); HenArt.egg(c, 0f, 0f, big, 0f, 4f * s); if (k > 0.68f) cracks(c, big, ss(0.68f, crack, k), s); c.restore()
                if (k > 0.66f) word(c, "?", mx + big * 1.35f, my - big * 1.1f, 60f * s, w * 0.2f, pop(0.66f, 0.69f, k), 12f * sin(t * 9f), Color.WHITE, Color.rgb(0x8A, 0x5A, 0x3A)) }
            else {
                val e = pop(crack, crack + 0.05f, k) * (1f - gone); val z = big * 2.1f / 130f * e; val b = abs(sin(t * 7f)) * 12f * s
                for (d in intArrayOf(-1, 1)) { val q = (k - crack) / 0.24f; c.save(); c.translate(mx + d * w * 0.5f * q, my + big * 0.6f - h * 0.14f * sin(q * PI.toFloat()) + q * q * h * 0.5f); c.rotate(d * 300f * q); shell(c, big * 0.7f, s); c.restore() }
                c.save(); c.translate(mx, my + big * 1.15f - b); c.scale(z, z); HenArt.chick(c, true, 1f, false, 0.7f, 0.5f + 0.5f * sin(t * 15f), true); c.restore()
                word(c, "HI!", mx, my - big * 1.5f, 78f * s, w * 0.6f, pop(crack + 0.03f, crack + 0.08f, k) * (1f - gone) * (1f + 0.05f * sin(t * 12f)), -5f, Color.WHITE, Color.rgb(0xF0, 0x6A, 0x8C))
                for (i in 0 until 9) { val q = ((k - crack) / 0.24f - 0.05f * i).coerceIn(0f, 1f); if (q > 0f && q < 1f) heart(c, mx + (hs(i, 156) - 0.5f) * w * 0.8f, my - q * h * 0.32f + h * 0.06f, (8f + 8f * hs(i, 157)) * s, col(Color.rgb(0xFF, 0x5C, 0x86), 1f - ss(0.6f, 1f, q))) }
            }
        }
        word(c, "EGG ATTACK!", w / 2f, h * 0.4f, 56f * s, w * 0.88f, pop(0.02f, 0.06f, k) * (1f - ss(0.12f, 0.15f, k)), -4f, Color.WHITE, Color.rgb(0xE0, 0x7A, 0x1C))
    }
    private fun flyingEgg(c: Canvas, x: Float, y: Float, u: Float, rot: Float, sx: Float, sy: Float, s: Float) {
        for (g in 1..4) { fill.color = Color.argb(al(0.3f * (1f - g / 5f)), 255, 255, 255); c.drawCircle(x + (sx - x) * g * 0.08f, y + (sy - y) * g * 0.08f, u * (1f - g * 0.15f), fill) }
        HenArt.egg(c, x, y, u, rot, max(2f, u * 0.09f).coerceAtMost(4f * s))
    }
    private fun cracks(c: Canvas, u: Float, q: Float, s: Float) {
        ink.color = Color.rgb(0x5A, 0x48, 0x50); ink.strokeWidth = 3.4f * s; path.reset(); val n = 9; for (i in 0..n) { val x = -u * 0.9f + u * 1.8f * i / n; if (abs(x) > u * 0.95f * q) continue; val y = u * (if (i % 2 == 0) -0.12f else 0.14f); if (path.isEmpty) path.moveTo(x, y) else path.lineTo(x, y) }; c.drawPath(path, ink); ink.color = Color.rgb(0x3A, 0x22, 0x10)
    }
    private fun shell(c: Canvas, u: Float, s: Float) { path.reset(); path.moveTo(-u, 0f); path.cubicTo(-u * 0.9f, u * 1.1f, u * 0.9f, u * 1.1f, u, 0f); path.lineTo(u * 0.6f, u * 0.28f); path.lineTo(u * 0.25f, -u * 0.06f); path.lineTo(-u * 0.15f, u * 0.28f); path.lineTo(-u * 0.55f, -u * 0.04f); path.close(); fill.shader = null; fill.color = HenArt.SHELL; c.drawPath(path, fill); ink.color = HenArt.INK; ink.strokeWidth = 3f * s; c.drawPath(path, ink); ink.color = Color.rgb(0x3A, 0x22, 0x10) }

    private val CARS = intArrayOf(Color.rgb(0xFF, 0x7A, 0x6A), Color.rgb(0x5C, 0xB4, 0xF0), Color.rgb(0xFF, 0xCE, 0x4A), Color.rgb(0x7C, 0xD0, 0x8A), Color.rgb(0xB8, 0x90, 0xF0))
    private const val LANES = 5
    private const val ROAD0 = 0.13f
    private const val HOP = 0.08f
    /** How far up the road (in lanes, 0 = kerb) somebody is who set off [late] after her. */
    private fun steps(k: Float, late: Float): Float { val q = ((k - ROAD0 - late) / HOP).coerceIn(0f, LANES + 1f); val i = q.toInt().toFloat(); return (i + ss(0.25f, 0.95f, q - i)).coerceAtMost(LANES + 1f) }

    private fun road(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float) {
        val e = env(k, 0.01f, 0.97f, 0.05f); val laneH = h * 0.118f; val kerb = h * 0.93f; val u = min(w * 0.17f, laneH * 0.62f)
        val top = kerb - laneH * (LANES + 0.5f)
        fill.color = Color.argb(al(0.95f * e), 0x8C, 0xCE, 0x74); c.drawRect(0f, top - laneH * 1.1f, w, h, fill); fill.color = Color.argb(al(e), 0x5A, 0x5E, 0x6C); c.drawRect(0f, top, w, kerb - laneH * 0.5f, fill)
        fill.color = Color.argb(al(e), 0xE8, 0xE4, 0xDC); c.drawRect(0f, top - 7f * s, w, top, fill); c.drawRect(0f, kerb - laneH * 0.5f, w, kerb - laneH * 0.5f + 7f * s, fill)
        line.color = Color.argb(al(0.85f * e), 255, 244, 190); line.strokeWidth = 4f * s; for (l in 1 until LANES) { val y = kerb - laneH * (l + 0.5f); var x = 12f * s; while (x < w) { c.drawLine(x, y, x + 24f * s, y, line); x += 52f * s } }
        fun yOf(st: Float) = kerb - laneH * st
        val last = 0.21f   // the last chick, who stopped to look at a butterfly
        for (l in 1..LANES) {   // cars: they brake for her, wait for every chick, then drive on
            val dir = if (l % 2 == 0) 1f else -1f; val arrive = ROAD0 + HOP * (l - 1.2f); val leave = ROAD0 + HOP * (l + 0.1f) + last; val before = (arrive - k).coerceAtLeast(0f); val after = (k - leave).coerceAtLeast(0f)
            val d = -before * w * 2.4f - before * before * w * 6f + after * after * w * 46f; val gap = w * 0.82f
            for (i in -7..7) { val x = w * 0.5f + (i + 0.5f) * gap + dir * d; if (x < -u * 1.5f || x > w + u * 1.5f) continue; val stopped = before <= 0f && after <= 0f; val a = e; if (a < 0.4f) continue
                c.save(); c.translate(x, yOf(l.toFloat()) + laneH * 0.34f - (if (stopped) abs(sin(t * 9f + i)) * 1.5f * s else 0f)); c.scale(dir, 1f); HenArt.car(c, u, CARS[(l * 2 + i + 20) % CARS.size], x / (u * 0.22f), stopped); c.restore() }
            if (k in arrive..(arrive + 0.05f)) word(c, if (l % 2 == 0) "SCREECH!" else "BEEP BEEP!", if (l % 2 == 0) w * 0.27f else w * 0.73f, yOf(l.toFloat()) - laneH * 0.42f, 27f * s, w * 0.42f, pop(0f, 0.012f, k - arrive) * (1f - ss(0.036f, 0.05f, k - arrive)), if (l % 2 == 0) -7f else 7f, Color.rgb(0xFF, 0xE0, 0x4A), Color.rgb(0xC8, 0x28, 0x34))
        }
        // the parade: drawn far to near, so nearer ones overlap
        val out = ss(0.07f, 0.1f, k) * (1f - ss(0.93f, 0.96f, k)); val end = ss(0.77f, 0.85f, k)
        if (end > 0f) { fill.alpha = 255; fill.shader = LinearGradient(0f, 0f, 0f, h, Color.argb(al(end * e), 0xC8, 0xF0, 0xFF), Color.argb(al(end * e), 0x9A, 0xDA, 0x80), Shader.TileMode.CLAMP); c.drawRect(0f, 0f, w, h, fill); fill.shader = null }   // a sunny meadow on the other side
        if (out > 0.01f) {
            fun who(late: Float): FloatArray { val st = steps(k, late); val q = ((k - ROAD0 - late) / HOP).coerceIn(0f, LANES + 1f); val hop = sin(((q - q.toInt()) - 0.25f).coerceIn(0f, 0.7f) / 0.7f * PI.toFloat()); val set = ss(0.07f, ROAD0, k); return floatArrayOf(cx + (w * 0.5f - cx) * set, cy + (yOf(st) + laneH * 0.3f - cy) * set, if (q > 0f && q < LANES + 1f) hop else 0f) }
            val m = who(0f); val zoom = 1f + 1.9f * end
            c.save(); c.translate(m[0], (m[1] - m[2] * 16f * s) * (1f - end) + h * 0.5f * end); val z = laneH * 1.25f / 185f * zoom * out; c.scale(z, z); HenArt.bird(c, 8f * m[2] + 8f * end, 0f, 0.3f + 0.7f * max(m[2], end), 0.3f + 0.7f * max(m[2], end), 1f, end > 0.5f, 3f * sin(t * 5f), 0f, 0.5f * m[2] + 0.5f * end, 0f, 0f, false); c.restore()
            for (i in 0..5) {
                val late = if (i == 5) last else 0.045f + i * 0.024f; val b = who(late); val lost = i == 5 && steps(k, late) in 1.8f..3.2f
                val rx = b[0] + (if (i % 2 == 0) -1f else 1f) * w * 0.018f; val row = i - 2.5f; val ex = w * 0.5f + row * w * 0.155f; val ey = h * 0.62f
                val x = rx + (ex - rx) * end; val y = b[1] + (ey - b[1]) * end - abs(sin(t * 12f + i)) * 5f * s - b[2] * 11f * s; val zz = laneH * 0.56f / 130f * (1f + 0.5f * end) * out
                c.save(); c.translate(x, y); c.scale(zz, zz); HenArt.chick(c, i == 2, 1f, end > 0.5f && i % 2 == 0, if (lost) 1f else 0.3f, if (lost || end > 0.5f) 0.5f + 0.5f * sin(t * 18f) else 0.2f, true, if (lost) 4f * sin(t * 10f) else 0f); c.restore()
                if (lost) word(c, "WAIT!", x + w * 0.17f, y - laneH * 0.55f, 30f * s, w * 0.3f, 1f, 6f * sin(t * 14f), Color.WHITE, Color.rgb(0xE0, 0x6A, 0x1C))
            }
        }
        word(c, "WHY DID SHE CROSS?", w / 2f, h * 0.09f, 44f * s, w * 0.9f, pop(0.1f, 0.15f, k) * (1f - ss(0.74f, 0.77f, k)), -3f, Color.WHITE, Color.rgb(0x3A, 0x6E, 0xC0))
        word(c, "TO SAY HI!", w / 2f, h * 0.1f, 64f * s, w * 0.88f, pop(0.83f, 0.88f, k) * (1f - ss(0.94f, 0.98f, k)) * (1f + 0.05f * sin(t * 12f)), 4f, Color.rgb(0xFF, 0xE2, 0x4A), Color.rgb(0xE0, 0x4E, 0x7A))
    }

    private fun mystery(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float) {
        val land = 0.13f; val boo = 0.62f; val u = min(w * 0.33f, h * 0.17f); val mx = w / 2f; val floor = h * 0.66f; val my = floor - u * 0.95f
        val dim = env(k, 0.1f, boo + 0.03f, 0.1f); fill.color = Color.argb(al(0.45f * dim), 0x2A, 0x20, 0x3A); c.drawRect(0f, 0f, w, h, fill)
        if (k > land && k < boo) { fill.alpha = 255; fill.shader = RadialGradient(mx, my, u * 2.3f, Color.argb(al(0.6f * dim), 255, 240, 190), Color.argb(0, 255, 240, 190), Shader.TileMode.CLAMP); c.drawCircle(mx, my, u * 2.3f, fill); fill.shader = null }
        if (k < boo) {
            val f0 = (k / land).coerceIn(0f, 1f); val y = my - (1f - f0 * f0) * h * 1.1f; val m = k - land; val sq = if (m in 0f..0.08f) 1f - 0.22f * sin(m / 0.08f * PI.toFloat()) else 1f
            var wob = 0f; for (i in 0..2) { val a = 0.25f + i * 0.12f; if (k in a..(a + 0.07f)) wob = sin((k - a) / 0.07f * PI.toFloat()) }
            val rage = ss(0.55f, boo, k)
            if (k > land) { fill.color = Color.argb(80, 30, 20, 30); r.set(mx - u * 0.95f, floor - 7f * s, mx + u * 0.95f, floor + 9f * s); c.drawOval(r, fill) }
            if (m in 0f..0.1f) for (i in 0 until 12) { val q = m / 0.1f; val d = (if (i % 2 == 0) 1f else -1f) * (u + w * 0.35f * q * (0.4f + 0.6f * hs(i, 161))); fill.color = Color.argb(al(0.6f * (1f - q)), 0xE8, 0xE0, 0xD4); c.drawCircle(mx + d, floor - 12f * s * q * hs(i, 162), (10f + 16f * q) * s, fill) }
            c.save(); c.translate(mx, y + (if (sq < 1f) u * (1f - sq) else 0f)); c.rotate(wob * 11f * sin(t * 30f) + rage * 6f * sin(t * 75f), 0f, u); c.scale((2f - sq) * (1f + 0.05f * rage), sq); HenArt.egg(c, 0f, 0f, u, 0f, 5f * s)
            fill.color = Color.argb(150, 0xFF, 0xC4, 0xD0); c.drawCircle(-u * 0.35f, -u * 0.5f, u * 0.12f, fill); fill.color = Color.argb(150, 0xB8, 0xDC, 0xFF); c.drawCircle(u * 0.38f, -u * 0.1f, u * 0.15f, fill); fill.color = Color.argb(150, 0xFF, 0xE0, 0x9A); c.drawCircle(-u * 0.1f, u * 0.48f, u * 0.13f, fill)
            if (k > 0.3f) cracks(c, u, 0.3f + 0.35f * ss(0.37f, 0.42f, k) + 0.4f * ss(0.5f, 0.55f, k), s)
            if (k > 0.5f) { for (d in intArrayOf(-1, 1)) { fill.color = Color.rgb(0x2A, 0x1E, 0x28); r.set(d * u * 0.22f - u * 0.11f, -u * 0.06f, d * u * 0.22f + u * 0.11f, u * 0.1f); c.drawOval(r, fill); fill.color = Color.WHITE; c.drawCircle(d * u * 0.22f, u * 0.02f, u * (if ((t * 0.9f) % 1f < 0.1f) 0.01f else 0.045f), fill) } }   // somebody looks out
            c.restore()
            word(c, "THUD!", mx, my - u * 1.75f, 62f * s, w * 0.8f, pop(land, land + 0.03f, k) * (1f - ss(0.2f, 0.23f, k)), -6f, Color.rgb(0xFF, 0xE2, 0x7A), Color.rgb(0x8A, 0x4A, 0x2A))
            for (i in 0..2) { val a = 0.27f + i * 0.12f; word(c, arrayOf("tok", "tok tok", "CRACK!")[i], mx + (if (i % 2 == 0) -1f else 1f) * w * 0.24f, my - u * 1.55f, (34f + i * 9f) * s, w * 0.44f, pop(a, a + 0.02f, k) * (1f - ss(a + 0.07f, a + 0.09f, k)), if (i % 2 == 0) -10f else 10f, Color.WHITE, Color.rgb(0x6A, 0x4A, 0x7A)) }
            return
        }
        // BOO!
        val m = (k - boo) / (1f - boo); val e = pop(0f, 0.12f, m); val away = ss(0.84f, 1f, m)
        if (m < 0.08f) { fill.color = Color.argb(al(0.85f * (1f - m / 0.08f)), 255, 255, 255); c.drawRect(0f, 0f, w, h, fill) }
        if (m < 0.5f) { c.save(); c.translate(mx, h * 0.42f); val b = e * (1f - ss(0.36f, 0.5f, m)); c.scale(b, b); burst(c, 0f, 0f, w * 0.62f, Color.rgb(0xFF, 0x9A, 0x4A), Color.rgb(0xE0, 0x4E, 0x2C), 18); burst(c, 0f, 0f, w * 0.5f, Color.rgb(0xFF, 0xE8, 0x8A), Color.rgb(0xFF, 0xB8, 0x3C), 18, 0.15f); c.restore() }
        for (i in 0 until 12) { val q = m * 1.5f; if (q > 1f) break; val g = -PI.toFloat() * (0.05f + 0.9f * hs(i, 163)); val x = mx + cos(g) * w * 0.9f * q; val y = my + sin(g) * h * 0.5f * q + q * q * h * 0.7f; c.save(); c.translate(x, y); c.rotate(i * 50f + 500f * q * (if (i % 2 == 0) 1f else -1f)); shell(c, u * (0.14f + 0.16f * hs(i, 164)), s); c.restore() }
        for (i in 0 until 36) { val q = (m * 1.25f - 0.15f * hs(i, 165)); if (q <= 0f || q > 1f) continue; fill.color = col(CARS[i % CARS.size], 1f - ss(0.75f, 1f, q)); c.save(); c.translate(w * hs(i, 166), h * (-0.05f + 1.05f * q * (0.5f + 0.6f * hs(i, 167)))); c.rotate(t * 260f + i * 31f); c.drawRect(-5f * s, -3.4f * s, 5f * s, 3.4f * s, fill); c.restore() }
        val big = w * (0.86f - 0.24f * ss(0.3f, 0.45f, m)) / 130f * e; val jig = if (m > 0.45f) abs(sin(t * 8f)) * 16f * s else 0f
        c.save(); c.translate(mx, h * 0.62f + away * h * 0.7f - jig); c.rotate(if (m > 0.45f) 5f * sin(t * 8f) else 0f); c.scale(big, big); HenArt.chick(c, true, 1.1f, m > 0.45f, if (m < 0.45f) 1f else 0.5f, if (m < 0.45f) 1f else 0.5f + 0.5f * sin(t * 16f), true); c.restore()
        word(c, "BOO!", mx, h * 0.13f, 110f * s, w * 0.88f, pop(0.01f, 0.1f, m) * (1f - ss(0.42f, 0.46f, m)) * (1f + 0.05f * sin(t * 40f)), -5f, Color.WHITE, Color.rgb(0xD0, 0x30, 0x58))
        word(c, "HEHEHE!", mx, h * 0.15f, 58f * s, w * 0.84f, pop(0.48f, 0.56f, m) * (1f - ss(0.84f, 0.92f, m)), 4f * sin(t * 12f), Color.rgb(0xFF, 0xE8, 0x6A), Color.rgb(0xE0, 0x78, 0x1C))
    }

    // ───────────── Camo ─────────────

    private val BUGC = intArrayOf(Color.rgb(0xFF, 0x46, 0x5A), Color.rgb(0xFF, 0xC8, 0x28), Color.rgb(0x4C, 0xD8, 0x6A), Color.rgb(0x3C, 0xC0, 0xFF), Color.rgb(0xFF, 0x6A, 0xD0), Color.rgb(0xFF, 0x8A, 0x2A))
    private val BX = floatArrayOf(0.8f, 0.2f, 0.7f, 0.16f, 0.86f, 0.3f, 0.6f)
    private val BY = floatArrayOf(0.3f, 0.2f, 0.11f, 0.38f, 0.45f, 0.1f, 0.24f)
    private const val BUG0 = 0.13f
    private const val BUGS = 0.092f
    private fun floorI(v: Float) = kotlin.math.floor(v).toInt()
    private fun frac(v: Float) = v - kotlin.math.floor(v)
    private fun deep(c: Int) = Color.rgb((Color.red(c) * 0.55f).toInt(), (Color.green(c) * 0.45f).toInt(), (Color.blue(c) * 0.55f).toInt())
    private fun square(c: Canvas, x: Float, y: Float, u: Float, rot: Float, colr: Int) { c.save(); c.translate(x, y); c.rotate(rot); r.set(-u, -u, u, u); fill.color = colr; c.drawRoundRect(r, u * 0.3f, u * 0.3f, fill); c.restore() }

    /** Seven glowing bugs, every colour there is and a rainbow one last; he takes the colour of each one he eats. */
    private fun bugs(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float) {
        val n = 7; val up = pop(0.03f, 0.11f, k) * (1f - ss(0.94f, 1f, k)); val q = (k - BUG0) / BUGS
        val cur = if (q >= 0f && q < n) q.toInt() else -1; val u = if (cur >= 0) q - cur else 0f
        val z = w * 0.8f / 180f; val gx = w / 2f; val gy = h * 0.965f + (1f - up) * h * 0.6f
        fill.color = Color.argb(al(0.42f * env(k, 0.02f, 0.98f, 0.06f)), 0x12, 0x1A, 0x3A); c.drawRect(0f, 0f, w, h, fill)
        val reach = if (cur >= 0) ss(0.14f, 0.32f, u) * (1f - ss(0.42f, 0.66f, u)) else 0f
        val dir = if (q < 0f) 1f else if (BX[if (cur >= 0) cur else n - 1] >= 0.5f) 1f else -1f   // he turns to the bug he is after
        for (i in 0 until n) {
            val at = BUG0 + (i + 0.32f) * BUGS; val inn = pop(0.02f + i * 0.014f, 0.09f + i * 0.014f, k); if (inn <= 0f || k >= at) continue
            val wob = 1f - ss(at - 0.025f, at, k)
            bug(c, BX[i] * w + wob * w * 0.07f * sin(t * (2.6f + i * 0.5f) + i), BY[i] * h + wob * h * 0.035f * cos(t * (3.1f + i * 0.4f) + i * 2f), (if (i == n - 1) 27f else 20f) * s * inn, t, i, false)
        }
        // the colour of the last bug runs from his mouth to the tip of his tail
        val eaten = if (q < 0.62f) -1 else min(n - 1, floorI(q - 0.62f)); val run = if (eaten >= 0) ((q - 0.62f - eaten) / 0.55f).coerceIn(0f, 1f) else 0f
        val style = if (eaten < 0) ChameleonArt.PLAIN else if (eaten == n - 1 && run >= 0.5f) ChameleonArt.RAINBOW else ChameleonArt.EAT
        if (style == ChameleonArt.EAT) { ChameleonArt.eatNew = if (eaten == n - 1) Color.WHITE else BUGC[eaten]; ChameleonArt.eatOld = if (eaten == 0) Color.rgb(0x6C, 0xCC, 0x58) else BUGC[eaten - 1]; ChameleonArt.eatK = run }
        val tx = if (cur >= 0) BX[cur] * w else w * 0.7f; val ty = if (cur >= 0) BY[cur] * h else h * 0.3f
        val nod = if (cur >= 0) -7f else 2f * sin(t * 3f); val done = k > 0.84f
        val fx = ChameleonArt.gaze(t, 2); val fy = ChameleonArt.gazeY
        c.save(); c.translate(gx, gy); c.scale(z * dir, z)
        ChameleonArt.draw(c, t, style, 0.75f, -0.8f, fx, fy, 1f, done || (cur >= 0 && u > 0.66f), if (done || reach > 0.01f || (cur >= 0 && u < 0.14f)) 0.8f else 0f, nod, if (done) 1f else 0f); c.restore()
        if (reach > 0.01f) {
            val a = Math.toRadians(nod.toDouble()).toFloat(); val hx = 68f; val hy = 14f; val mx = gx + dir * z * (16f + hx * cos(a) - hy * sin(a)); val my = gy + z * (-133f + hx * sin(a) + hy * cos(a))
            val ex = mx + (tx - mx) * reach; val ey = my + (ty - my) * reach
            path.reset(); path.moveTo(mx, my); path.quadTo((mx + ex) / 2f + dir * w * 0.1f * (1f - reach * 0.8f), (my + ey) / 2f + h * 0.05f * (1f - reach), ex, ey)
            line.color = Color.rgb(0xB0, 0x36, 0x54); line.strokeWidth = 19f * s; c.drawPath(path, line); line.color = Color.rgb(0xFF, 0x86, 0x9C); line.strokeWidth = 13.5f * s; c.drawPath(path, line); line.color = Color.argb(140, 255, 255, 255); line.strokeWidth = 3f * s; c.drawPath(path, line)
            fill.color = Color.rgb(0xB0, 0x36, 0x54); c.drawCircle(ex, ey, 17f * s, fill); fill.color = Color.rgb(0xFF, 0x86, 0x9C); c.drawCircle(ex, ey, 14f * s, fill)
            if (u >= 0.32f) bug(c, ex, ey - 5f * s, (if (cur == n - 1) 27f else 20f) * s, t, cur, true)
        }
        if (cur >= 0) word(c, arrayOf("ZAP!", "SLURP!", "YUM!", "GOTCHA!", "SNAP!", "TASTY!", "RAINBOW!")[cur], (tx + (if (tx < w / 2f) 0.14f else -0.14f) * w).coerceIn(w * 0.28f, w * 0.72f), ty + 50f * s, (if (cur == n - 1) 58f else 40f) * s, w * (if (cur == n - 1) 0.84f else 0.46f),
            pop(0.28f, 0.42f, u) * (1f - ss(0.84f, 1f, u)), if (cur % 2 == 0) -8f else 8f, Color.WHITE, if (cur == n - 1) Color.rgb(0x7A, 0x3A, 0xD0) else deep(BUGC[cur]))
        if (k > 0.8f) for (i in 0 until 26) { val g = (k - 0.8f) / 0.17f - 0.3f * hs(i, 171); if (g <= 0f || g >= 1f) continue; square(c, gx + (hs(i, 173) - 0.5f) * w * 0.95f, gy - h * 0.2f - g * h * 0.5f, (7f + 7f * hs(i, 172)) * s, t * 160f + i * 40f, col(BUGC[i % 6], 1f - g)) }
        word(c, "YUMMY!", w / 2f, h * 0.3f, 76f * s, w * 0.86f, pop(0.82f, 0.87f, k) * (1f - ss(0.94f, 0.98f, k)) * (1f + 0.05f * sin(t * 12f)), -5f, Color.rgb(0xFF, 0xE2, 0x4A), Color.rgb(0xD0, 0x30, 0x70))
    }
    /** A round glowing bug in its own colour; number 6 is the rainbow one. */
    private fun bug(c: Canvas, x: Float, y: Float, u: Float, t: Float, i: Int, caught: Boolean) {
        if (u < 1f) return
        ChameleonArt.light(ChameleonArt.RAINBOW, 0, 0, t); val colr = if (i == 6) ChameleonArt.lightColour else BUGC[i]; val dark = Color.rgb(0x3A, 0x22, 0x10); ink.strokeWidth = max(1.5f, u * 0.11f)
        fill.color = col(colr, 0.22f); c.drawCircle(x, y, u * 2f, fill); fill.color = col(colr, 0.3f); c.drawCircle(x, y, u * 1.5f, fill)
        c.save(); c.translate(x, y)
        for (d in intArrayOf(-1, 1)) {
            c.save(); c.rotate(d * (46f + 22f * sin(t * 62f))); fill.color = Color.argb(200, 0xE8, 0xF6, 0xFF); r.set(-u * 0.4f, -u * 1.6f, u * 0.4f, -u * 0.3f); c.drawOval(r, fill); c.drawOval(r, ink); c.restore()
            c.drawLine(d * u * 0.3f, -u * 0.8f, d * u * 0.55f, -u * 1.3f, ink); fill.color = dark; c.drawCircle(d * u * 0.55f, -u * 1.32f, u * 0.13f, fill)
        }
        if (i == 6) { c.save(); path.reset(); path.addCircle(0f, 0f, u, Path.Direction.CW); c.clipPath(path); for (b in 0..5) { fill.color = BUGC[(b + floorI(t * 8f)) % 6]; c.drawRect(-u, -u + b * u / 3f, u, -u + (b + 1) * u / 3f + 1f, fill) }; c.restore() }
        else { fill.color = colr; c.drawCircle(0f, 0f, u, fill) }
        c.drawCircle(0f, 0f, u, ink); c.drawLine(0f, u * 0.15f, 0f, u * 0.95f, ink); fill.color = Color.argb(110, 0x20, 0x10, 0x20); for (d in intArrayOf(-1, 1)) c.drawCircle(d * u * 0.5f, u * 0.42f, u * 0.16f, fill)
        fill.color = Color.argb(150, 255, 255, 255); c.drawCircle(-u * 0.5f, -u * 0.5f, u * 0.17f, fill)
        for (d in intArrayOf(-1, 1)) { fill.color = Color.WHITE; c.drawCircle(d * u * 0.34f, -u * 0.2f, u * 0.29f, fill); fill.color = Color.rgb(0x1A, 0x10, 0x1A); c.drawCircle(d * u * 0.34f, -u * (if (caught) 0.2f else 0.14f), u * (if (caught) 0.09f else 0.17f), fill) }
        c.restore()
    }

    /** One box of light on the screen wall. */
    private fun tile(c: Canvas, x: Float, y: Float, d: Float, colr: Int, on: Float, a: Float) {
        val g = d * 0.05f; r.set(x + g, y + g, x + d - g, y + d - g); fill.color = Color.argb(al(0.88f * a), 0x16, 0x1A, 0x34); c.drawRoundRect(r, d * 0.14f, d * 0.14f, fill); if (on < 0.03f) return
        fill.color = col(colr, on * a); c.drawRoundRect(r, d * 0.14f, d * 0.14f, fill)
        r.set(x + d * 0.2f, y + d * 0.2f, x + d * 0.8f, y + d * 0.8f); fill.color = Color.argb(al(0.3f * on * a), 255, 255, 255); c.drawRoundRect(r, d * 0.12f, d * 0.12f, fill)
        r.set(x + d * 0.34f, y + d * 0.34f, x + d * 0.66f, y + d * 0.66f); fill.color = Color.argb(al(0.46f * on * a), 255, 255, 255); c.drawRoundRect(r, d * 0.08f, d * 0.08f, fill)
    }
    private val HEART = arrayOf("0110110", "1111111", "1111111", "0111110", "0011100", "0001000")
    private val WALL = intArrayOf(ChameleonArt.RUN, ChameleonArt.BLINK, ChameleonArt.MUSIC, ChameleonArt.RAINBOW, ChameleonArt.SPARKLE, -1)
    private fun lightShow(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float) {
        val a = env(k, 0.02f, 0.98f, 0.04f); if (a <= 0f) return
        val cols = 9; val d = w / cols; val rows = kotlin.math.ceil(h / d).toInt(); val part = WALL[((k - 0.07f) / 0.145f).toInt().coerceIn(0, 5)]; val top = (rows - HEART.size) / 2 - 3; val beat = 0.5f + 0.5f * abs(sin(t * 5f))
        for (y in 0 until rows) for (x in 0 until cols) {
            val late = 0.05f * (abs(x - 4f) + abs(y - rows / 2f)) / (rows * 0.6f); val open = pop(0.02f + late, 0.07f + late, k); if (open <= 0f) continue
            val on: Float; val colr: Int
            when (part) {
                ChameleonArt.MUSIC -> { val lv = rows * (0.36f + 0.2f * sin(t * 6.3f + x * 1.3f) + 0.14f * sin(t * 9.7f + x * 2.7f)); val up = rows - 1 - y; on = if (up < lv) 1f else 0f; colr = if (up < rows * 0.2f) BUGC[2] else if (up < rows * 0.4f) BUGC[1] else BUGC[0] }
                -1 -> { val hx = x - 1; val hy = y - top
                    if (hy in HEART.indices && hx in 0..6 && HEART[hy][hx] == '1') { on = 0.55f + 0.45f * beat; colr = BUGC[0] }
                    else { val dd = kotlin.math.hypot(x - 4f, y - top - 2.5f); on = (0.9f - abs(frac(t * 0.9f) * 15f - dd) * 0.6f).coerceIn(0f, 1f) * 0.55f; colr = BUGC[4] } }
                ChameleonArt.RUN -> { on = ChameleonArt.light(part, y + abs(x - 4), 0, t); colr = ChameleonArt.lightColour }
                else -> { on = ChameleonArt.light(part, y, x, t); colr = ChameleonArt.lightColour }
            }
            tile(c, x * d + d * (1f - open) / 2f, y * d + d * (1f - open) / 2f, d * open, colr, on, a)
        }
        word(c, "LIGHT SHOW!", w / 2f, h * 0.3f, 60f * s, w * 0.9f, pop(0.07f, 0.12f, k) * (1f - ss(0.19f, 0.22f, k)), -4f, Color.WHITE, Color.rgb(0x5A, 0x2A, 0xB0))
        word(c, "FOR YOU!", w / 2f, h * 0.66f, 60f * s, w * 0.84f, pop(0.84f, 0.88f, k) * (1f - ss(0.95f, 0.98f, k)) * (1f + 0.06f * beat), -4f, Color.WHITE, Color.rgb(0xD0, 0x2A, 0x58))
    }

    private val EX = floatArrayOf(0.27f, 0.73f, 0.26f, 0.7f, 0.5f)
    private val EY = floatArrayOf(0.22f, 0.36f, 0.56f, 0.7f, 0.13f)
    private fun hideSeek(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float) {
        if (k in 0.03f..0.14f) for (i in 0 until 16) { val q = (k - 0.03f) / 0.11f; val g = i * TAU / 16f; square(c, cx + cos(g) * 90f * s * q, cy - 52f * s + sin(g) * 90f * s * q, 8f * s * (1f - q * 0.5f), 0f, col(BUGC[i % 6], 1f - q)) }
        word(c, "WHERE AM I?", w / 2f, h * 0.45f, 56f * s, w * 0.88f, pop(0.09f, 0.13f, k) * (1f - ss(0.18f, 0.2f, k)), -4f, Color.WHITE, Color.rgb(0x3A, 0x8A, 0x6A))
        for (i in 0 until 5) {   // only the eyes, rolling about, a little bigger every time
            val q = (k - 0.19f - i * 0.085f) / 0.1f; if (q < 0f || q > 1f) continue
            val e = pop(0f, 0.18f, q) * (1f - ss(0.84f, 1f, q)); val u = (26f + 5f * i) * s; val x = EX[i] * w; val y = EY[i] * h; c.save(); c.translate(x, y); c.scale(e, e)
            for (d in intArrayOf(-1, 1)) {
                val ex = d * u * 1.2f; fill.color = Color.argb(60, 255, 255, 255); c.drawCircle(ex, 0f, u * 1.25f, fill); line.color = Color.argb(230, 255, 255, 255); line.strokeWidth = 3f * s; c.drawCircle(ex, 0f, u * 1.25f, line)
                if (q in 0.5f..0.56f) { ink.strokeWidth = 4f * s; c.drawLine(ex - u * 0.7f, 0f, ex + u * 0.7f, 0f, ink); continue }
                fill.color = Color.rgb(0xFF, 0xF8, 0xE0); c.drawCircle(ex, 0f, u, fill); ink.strokeWidth = 3f * s; c.drawCircle(ex, 0f, u, ink)
                val lx = sin(t * 9f + d * 1.7f + i) * u * 0.34f; val ly = cos(t * 7f + d + i) * u * 0.3f; fill.color = Color.rgb(0xC8, 0x7C, 0x22); c.drawCircle(ex + lx, ly, u * 0.6f, fill); fill.color = Color.rgb(0x1E, 0x14, 0x14); c.drawCircle(ex + lx, ly, u * 0.42f, fill); fill.color = Color.WHITE; c.drawCircle(ex + lx + u * 0.18f, ly - u * 0.2f, u * 0.17f, fill)
            }
            c.restore(); word(c, arrayOf("HERE!", "NOPE!", "OVER HERE!", "TOO SLOW!", "PSST!")[i], x.coerceIn(w * 0.3f, w * 0.7f), y + u * 2.3f, 34f * s, w * 0.54f, e, if (i % 2 == 0) -7f else 7f, Color.WHITE, deep(BUGC[i]))
        }
        // then the giant: glass first, his lights switch on, and TA-DA
        val g = ss(0.63f, 0.7f, k) * (1f - ss(0.94f, 1f, k)); if (g <= 0.01f) return
        val on = k > 0.74f; val z = w * 0.92f / 180f * (0.9f + 0.1f * g) * (if (on) 1f + 0.05f * sin(((k - 0.74f) / 0.06f).coerceAtMost(1f) * PI.toFloat()) else 1f)
        if (on) { fill.color = Color.argb(al(0.75f * (1f - ss(0.74f, 0.78f, k))), 255, 255, 255); c.drawRect(0f, 0f, w, h, fill); fill.alpha = 255; fill.shader = RadialGradient(w / 2f, h * 0.5f, w * 0.85f, Color.argb(al(0.7f * g), 255, 240, 160), Color.argb(0, 255, 240, 160), Shader.TileMode.CLAMP); c.drawCircle(w / 2f, h * 0.5f, w * 0.85f, fill); fill.shader = null }
        val ax = ChameleonArt.gaze(t, 1); val ay = ChameleonArt.gazeY; val bx = ChameleonArt.gaze(t, 2); val by = ChameleonArt.gazeY
        c.save(); c.translate(w / 2f, h * 0.5f + 105f * z); c.scale(z * g, z * g); ChameleonArt.draw(c, t, if (on) ChameleonArt.RAINBOW else ChameleonArt.GLASS, ax, ay, bx, by, 1f, k > 0.86f, if (on) 0.9f else 0f, if (on) 3f * sin(t * 8f) else 0f, if (on) ss(0.76f, 0.8f, k) else 0f); c.restore()
        if (on) for (i in 0 until 30) { val q = (k - 0.74f) / 0.22f - 0.25f * hs(i, 181); if (q <= 0f || q >= 1f) continue; square(c, w * hs(i, 183), h * (-0.04f + 1.05f * q), (6f + 6f * hs(i, 182)) * s, t * 200f + 30f * i, col(BUGC[i % 6], 1f - ss(0.7f, 1f, q))) }
        word(c, "TA-DAAA!", w / 2f, h * 0.17f, 78f * s, w * 0.88f, pop(0.75f, 0.81f, k) * (1f - ss(0.93f, 0.97f, k)) * (1f + 0.05f * sin(t * 12f)), -5f, Color.rgb(0xFF, 0xE2, 0x4A), Color.rgb(0xC8, 0x2A, 0x6A))
    }

    private fun paintScreen(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float) {
        val lanes = 5; val cols = 9; val d = w / cols; val rows = kotlin.math.ceil(h / d).toInt(); val start = 0.04f; val run = 0.118f
        for (y in 0 until rows) {
            val lane = (y * lanes / rows).coerceAtMost(lanes - 1); val q = (k - start - lane * run) / run
            for (x in 0 until cols) {
                val px = (x + 0.5f) / cols; val age = q * 1.35f - 0.2f - (if (lane % 2 == 1) 1f - px else px); if (age <= 0f) continue
                val drop = ((k - 0.78f - 0.05f * hs(x, 191) - 0.045f * (1f - y.toFloat() / rows)) / 0.13f).coerceAtLeast(0f); val dy = drop * drop * h * 1.5f; if (y * d + dy > h) continue
                val e = pop(0f, 0.16f, age.coerceAtMost(1f)); ChameleonArt.light(ChameleonArt.RAINBOW, y, x, t * 0.45f)
                c.save(); c.translate((x + 0.5f) * d, (y + 0.5f) * d + dy); c.rotate(drop * (hs(x + y * 9, 192) - 0.5f) * 240f); c.scale(e, e); tile(c, -d / 2f, -d / 2f, d, ChameleonArt.lightColour, 0.95f, 0.94f); c.restore()
            }
        }
        for (lane in 0 until lanes) {
            val q = (k - start - lane * run) / run; if (q < -0.05f || q > 1.05f) continue
            val dir = if (lane % 2 == 1) -1f else 1f; val x = w * 0.5f + dir * w * (q * 1.7f - 0.85f); val y = h * (lane + 1f) / lanes - 4f * s; val z = h / lanes * 1.04f / 210f
            for (i in 0..4) { line.color = Color.argb(150, 255, 255, 255); line.strokeWidth = 4f * s; val ly = y - h / lanes * (0.25f + 0.14f * i); c.drawLine(x - dir * (100f * z + 10f * s), ly, x - dir * (100f * z + (40f + 24f * hs(i + lane, 193)) * s), ly, line) }
            c.save(); c.translate(x, y - abs(sin(t * 16f)) * 9f * s); c.rotate(dir * 5f * sin(t * 16f)); c.scale(z * dir, z); ChameleonArt.draw(c, t, ChameleonArt.RAINBOW, 0.9f, 0f, 0.9f, -0.3f, 1f, false, 0.8f, 5f * sin(t * 16f + 1f), 0f); c.restore()
        }
        for (i in 0..1) word(c, arrayOf("SPLISH!", "SPLASH!")[i], w * (if (i == 0) 0.34f else 0.64f), h * (if (i == 0) 0.32f else 0.72f), 44f * s, w * 0.5f, pop(0.2f + i * 0.24f, 0.23f + i * 0.24f, k) * (1f - ss(0.3f + i * 0.24f, 0.33f + i * 0.24f, k)), if (i == 0) -8f else 8f, Color.WHITE, Color.rgb(0x6A, 0x2A, 0xB0))
        word(c, "MASTERPIECE!", w / 2f, h * 0.42f, 64f * s, w * 0.92f, pop(0.65f, 0.7f, k) * (1f - ss(0.8f, 0.84f, k)) * (1f + 0.04f * sin(t * 12f)), -5f, Color.WHITE, Color.rgb(0xC8, 0x2A, 0x6A))
        word(c, "ALL CLEAN!", w / 2f, h * 0.42f, 58f * s, w * 0.84f, pop(0.87f, 0.9f, k) * (1f - ss(0.95f, 0.99f, k)), 4f, Color.rgb(0xD6, 0xF2, 0xFF), Color.rgb(0x2A, 0x6A, 0xC0))
    }
}
