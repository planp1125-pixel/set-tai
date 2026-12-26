package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * v10.114 Zoe's full-screen spray paintings (only her own drawings, over the screen like paint on a wall; she never
 * touches other apps). Each painting is a list of spray strokes revealed in order as the paint progress u goes 0..1
 * (past 1 only the drips keep running down). A stroke is a soft overspray halo, a solid core, speckles round it and,
 * on the low parts, paint drips. Text is swept on left to right with the nozzle zig-zagging over the letters.
 *
 *  - [HEART]: a big pink heart, filled with zig-zag rows, outlined, a white shine and sparkles (the signature).
 *  - [PROPOSE]: a big red heart with "Will you" / "be mine?" and two painted boxes, both saying yes.
 *  - [TAG]: a name or any text she is sent, in bubble letters with a crown and stars.
 *  - [MEME]: a cheeky smiley in shades with a caption.
 *
 * The art sits round (0.5 w, 0.36 h), [R] = 0.42 w. [beam] draws the thin mist from her can (hx, hy) to the paint point.
 * All motion is a pure function of u / t (fixed seeds, no frame-loop Random).
 */
object ZoeFx {
    const val HEART = 0
    const val PROPOSE = 1
    const val TAG = 2
    const val MEME = 3

    val PINK = Color.rgb(0xFF, 0x4F, 0x9A)
    val PINK_LIGHT = Color.rgb(0xFF, 0x9C, 0xC8)
    val RED = Color.rgb(0xE8, 0x24, 0x3C)
    val RED_DARK = Color.rgb(0xA8, 0x10, 0x28)
    val YELLOW = Color.rgb(0xFF, 0xD2, 0x3A)
    val ORANGE = Color.rgb(0xFF, 0x8A, 0x1E)
    val TEAL = Color.rgb(0x1E, 0xC8, 0xC0)
    val PURPLE = Color.rgb(0x8A, 0x4F, 0xFF)
    val INK = Color.rgb(0x1E, 0x16, 0x2A)
    val WHITE = Color.WHITE
    /** The can's colours by Pose.spHue (0 pink, 1 red, 2 yellow, 3 teal, 4 purple). */
    val HUES = intArrayOf(PINK, RED, YELLOW, TEAL, PURPLE)

    fun hue(h: Float): Int {
        val i = h.toInt().coerceIn(0, HUES.size - 1); val j = (i + 1).coerceAtMost(HUES.size - 1)
        return mix(HUES[i], HUES[j], (h - i).coerceIn(0f, 1f))
    }
    fun mix(a: Int, b: Int, k: Float): Int = Color.rgb(
        ((a shr 16 and 255) + ((b shr 16 and 255) - (a shr 16 and 255)) * k).toInt(),
        ((a shr 8 and 255) + ((b shr 8 and 255) - (a shr 8 and 255)) * k).toInt(),
        ((a and 255) + ((b and 255) - (a and 255)) * k).toInt())

    private fun ss(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
    private fun hash(i: Int): Float { var x = i * 374761393 + 668265263; x = (x xor (x ushr 13)) * 1274126177; return ((x xor (x ushr 16)) and 0xFFFF) / 65535f }

    // ------------------------------------------------------------------ paintings as strokes

    /** A stroke kind: a spray line along [pts] (art units, x,y pairs), or text swept on. */
    private class Seg(
        val pts: FloatArray, val width: Float, val color: Int, val weight: Float,
        val clip: Int = -1,                 // >= 0: clipped to that shape (the zig-zag fill)
        val text: String? = null, val tx: Float = 0f, val ty: Float = 0f, val tsize: Float = 0f, val tcol2: Int = 0, val tilt: Float = 0f,
        val drips: Boolean = true,
    ) {
        val cum = FloatArray(pts.size / 2).also { c ->
            for (i in 1 until c.size) c[i] = c[i - 1] + hypot(pts[i * 2] - pts[i * 2 - 2], pts[i * 2 + 1] - pts[i * 2 - 1])
        }
        val len: Float get() = cum.last()
        /** Speckles: (along, side offset, radius) */
        val dots = FloatArray(if (text != null) 0 else (len * 26f).toInt().coerceIn(6, 220) * 3).also { d ->
            for (i in 0 until d.size / 3) { d[i * 3] = hash(i * 3 + pts.size) * len; d[i * 3 + 1] = (hash(i * 7 + 11) - 0.5f) * 2f; d[i * 3 + 2] = 0.2f + 0.8f * hash(i * 5 + 3) }
        }
        var u0 = 0f; var u1 = 1f
    }

    private class Art(val segs: List<Seg>, val shapes: List<FloatArray>, val sparkles: FloatArray)

    private fun heartPts(n: Int, sx: Float, sy: Float, ox: Float, oy: Float): FloatArray {
        val out = FloatArray((n + 1) * 2)
        for (i in 0..n) {
            val a = (i.toFloat() / n) * 2f * PI.toFloat()
            val sn = sin(a)
            val x = 16f * sn * sn * sn
            val y = -(13f * cos(a) - 5f * cos(2f * a) - 2f * cos(3f * a) - cos(4f * a))
            out[i * 2] = ox + x / 17f * sx; out[i * 2 + 1] = oy + (y / 17f + 0.12f) * sy
        }
        return out
    }

    /** Zig-zag rows filling a closed polygon [poly] from top to bottom, [rows] of them. */
    private fun zigzag(poly: FloatArray, rows: Int): FloatArray {
        var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        for (i in 0 until poly.size / 2) { minY = minOf(minY, poly[i * 2 + 1]); maxY = maxOf(maxY, poly[i * 2 + 1]) }
        val out = ArrayList<Float>()
        for (r in 0 until rows) {
            val y = minY + (maxY - minY) * (r + 0.5f) / rows
            var lo = Float.MAX_VALUE; var hi = -Float.MAX_VALUE
            val n = poly.size / 2
            for (i in 0 until n) {
                val x0 = poly[i * 2]; val y0 = poly[i * 2 + 1]; val j = (i + 1) % n; val x1 = poly[j * 2]; val y1 = poly[j * 2 + 1]
                if ((y0 <= y && y1 > y) || (y1 <= y && y0 > y)) { val x = x0 + (y - y0) / (y1 - y0) * (x1 - x0); lo = minOf(lo, x); hi = maxOf(hi, x) }
            }
            if (lo > hi) continue
            val pad = 0.04f
            if (r % 2 == 0) { out += lo - pad; out += y; out += hi + pad; out += y + (maxY - minY) * 0.25f / rows }
            else { out += hi + pad; out += y; out += lo - pad; out += y + (maxY - minY) * 0.25f / rows }
        }
        return out.toFloatArray()
    }

    private fun arc(cx: Float, cy: Float, rx: Float, ry: Float, a0: Float, a1: Float, n: Int = 24): FloatArray {
        val out = FloatArray((n + 1) * 2)
        for (i in 0..n) { val a = a0 + (a1 - a0) * i / n; out[i * 2] = cx + cos(a) * rx; out[i * 2 + 1] = cy + sin(a) * ry }
        return out
    }
    private fun line(vararg p: Float) = p

    private fun build(kind: Int, text: String): Art {
        val segs = ArrayList<Seg>(); val shapes = ArrayList<FloatArray>()
        val sparkles: FloatArray
        fun time(list: List<Seg>) {
            val tot = list.sumOf { it.weight.toDouble() }.toFloat(); var a = 0f
            for (s in list) { s.u0 = a / tot; a += s.weight; s.u1 = a / tot }
        }
        when (kind) {
            HEART, PROPOSE -> {
                val big = if (kind == HEART) 1f else 0.82f
                val oy = if (kind == HEART) 0f else -0.5f
                val h = heartPts(72, 0.96f * big, 0.96f * big, 0f, oy)
                shapes += h
                val col = if (kind == HEART) PINK else RED
                segs += Seg(zigzag(h, 9), 0.27f * big, col, 5f, clip = 0, drips = false)
                segs += Seg(h, 0.075f, INK, 2.4f)
                segs += Seg(arc(-0.42f * big, -0.32f * big + oy, 0.22f * big, 0.2f * big, PI.toFloat() * 1.05f, PI.toFloat() * 1.55f, 10), 0.05f, WHITE, 0.5f, drips = false)
                if (kind == HEART) {
                    val name = text.ifBlank { "YOU" }.uppercase()
                    segs += Seg(FloatArray(4), 0f, WHITE, 2.2f, text = name, tx = 0f, ty = 0.16f, tsize = if (name.length <= 4) 0.36f else 0.24f, tcol2 = YELLOW, tilt = -6f)
                    sparkles = floatArrayOf(0.95f, -0.75f, 0.12f, -0.98f, 0.35f, 0.09f, 0.84f, 0.62f, 0.07f, -0.9f, 0.7f, 0.08f)
                } else {
                    segs += Seg(FloatArray(4), 0f, WHITE, 2.4f, text = "Will you", tx = 0f, ty = 0.62f, tsize = 0.32f, tcol2 = PINK_LIGHT, tilt = -4f)
                    segs += Seg(FloatArray(4), 0f, WHITE, 2.6f, text = "be mine?", tx = 0.02f, ty = 1.02f, tsize = 0.38f, tcol2 = PINK_LIGHT, tilt = -4f)
                    // two painted boxes, both "YES"
                    for ((i, bx) in floatArrayOf(-0.5f, 0.32f).withIndex()) {
                        val x0 = bx; val y0 = 1.2f; val sz = 0.17f
                        segs += Seg(line(x0, y0, x0 + sz, y0, x0 + sz, y0 + sz, x0, y0 + sz, x0, y0 - 0.01f), 0.04f, PINK, 0.7f, drips = false)
                        segs += Seg(line(x0 + 0.03f, y0 + 0.08f, x0 + 0.07f, y0 + 0.14f, x0 + 0.2f, y0 - 0.06f), 0.05f, YELLOW, 0.4f, drips = false)
                        segs += Seg(FloatArray(4), 0f, WHITE, 0.9f, text = if (i == 0) "YES" else "YES!", tx = x0 + sz + 0.2f, ty = y0 + 0.16f, tsize = 0.17f, tcol2 = YELLOW)
                    }
                    sparkles = floatArrayOf(0.9f, -0.95f, 0.11f, -0.92f, 0.05f, 0.08f, 0.88f, 0.4f, 0.07f, -0.85f, 0.62f, 0.07f)
                }
            }
            TAG -> {
                val t = text.ifBlank { "HELLO!" }.uppercase()
                val sz = (2.5f / maxOf(4, t.length)).coerceIn(0.22f, 0.6f)
                // a yellow crown over the name and a few stars
                segs += Seg(line(-0.3f, -0.42f, -0.36f, -0.7f, -0.16f, -0.52f, 0f, -0.78f, 0.16f, -0.52f, 0.36f, -0.7f, 0.3f, -0.42f, -0.3f, -0.42f), 0.07f, YELLOW, 1.6f)
                segs += Seg(line(-0.3f, -0.42f, -0.36f, -0.7f, -0.16f, -0.52f, 0f, -0.78f, 0.16f, -0.52f, 0.36f, -0.7f, 0.3f, -0.42f, -0.3f, -0.42f), 0.025f, INK, 1f, drips = false)
                segs += Seg(FloatArray(4), 0f, TEAL, 4.5f, text = t, tx = 0f, ty = 0.08f + sz * 0.35f, tsize = sz, tcol2 = PURPLE, tilt = -7f)
                segs += Seg(arc(0f, 0.38f, 0.8f, 0.1f, PI.toFloat() * 0.05f, PI.toFloat() * 0.95f, 16), 0.05f, PINK, 1f)
                sparkles = floatArrayOf(-0.85f, -0.5f, 0.1f, 0.82f, -0.62f, 0.08f, 0.9f, 0.5f, 0.07f, -0.92f, 0.45f, 0.06f)
            }
            else -> {   // MEME: a cheeky smiley in shades, a caption
                val face = arc(0f, -0.1f, 0.62f, 0.62f, 0f, 2f * PI.toFloat(), 56)
                shapes += face
                segs += Seg(zigzag(face, 8), 0.24f, YELLOW, 4f, clip = 0, drips = false)
                segs += Seg(face, 0.07f, INK, 2f)
                // the shades: two lenses and a bridge (filled by a short zig-zag each)
                for (s in floatArrayOf(-1f, 1f)) {
                    val lens = line(s * 0.06f, -0.3f, s * 0.48f, -0.3f, s * 0.44f, -0.14f, s * 0.3f, -0.08f, s * 0.12f, -0.12f, s * 0.06f, -0.3f)
                    shapes += lens
                    segs += Seg(zigzag(lens, 3), 0.1f, INK, 0.9f, clip = shapes.size - 1, drips = false)
                }
                segs += Seg(line(-0.6f, -0.32f, 0.6f, -0.32f), 0.05f, INK, 0.6f, drips = false)
                segs += Seg(line(0.26f, -0.26f, 0.36f, -0.22f), 0.03f, WHITE, 0.2f, drips = false)
                // a smirk
                segs += Seg(arc(0.04f, 0.06f, 0.3f, 0.18f, PI.toFloat() * 0.12f, PI.toFloat() * 0.78f, 14), 0.06f, INK, 0.9f)
                segs += Seg(FloatArray(4), 0f, WHITE, 3.6f, text = text.ifBlank { "U ROCK!" }.uppercase(), tx = 0f, ty = 0.92f, tsize = 0.3f, tcol2 = TEAL, tilt = -4f)
                sparkles = floatArrayOf(-0.8f, -0.85f, 0.1f, 0.82f, -0.8f, 0.08f, 0.85f, 0.35f, 0.06f)
            }
        }
        time(segs)
        return Art(segs, shapes, sparkles)
    }

    private val cache = HashMap<String, Art>()
    private fun art(kind: Int, text: String): Art = synchronized(cache) { cache.getOrPut("$kind|$text") { build(kind, text) } }

    /** Where the nozzle paints at progress [u], in art units (x across, y down; the art spans about -1..1, text below). */
    fun nozzle(kind: Int, text: String, u: Float, out: FloatArray) {
        val a = art(kind, text)
        val uu = u.coerceIn(0f, 0.9999f)
        val s = a.segs.firstOrNull { uu < it.u1 } ?: a.segs.last()
        val q = ((uu - s.u0) / (s.u1 - s.u0)).coerceIn(0f, 1f)
        if (s.text != null) {
            val w = s.tsize * 0.66f * s.text.length
            out[0] = s.tx - w / 2f + w * q
            out[1] = s.ty - s.tsize * (0.36f + 0.3f * sin(q * s.text.length * PI.toFloat() * 1.5f))
            return
        }
        pointAt(s, q * s.len, out)
    }

    private fun pointAt(s: Seg, d: Float, out: FloatArray) {
        val n = s.cum.size
        var i = 1
        while (i < n - 1 && s.cum[i] < d) i++
        val l0 = s.cum[i - 1]; val l1 = s.cum[i]
        val f = if (l1 > l0) ((d - l0) / (l1 - l0)).coerceIn(0f, 1f) else 0f
        out[0] = s.pts[i * 2 - 2] + (s.pts[i * 2] - s.pts[i * 2 - 2]) * f
        out[1] = s.pts[i * 2 - 1] + (s.pts[i * 2 + 1] - s.pts[i * 2 - 1]) * f
    }

    private val pa = FloatArray(2)
    private val pb = FloatArray(2)
    private val textPaint = Paint().apply { isAntiAlias = true; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }

    /** The art's centre and unit on a [w] x [h] screen. */
    fun centreX(w: Float) = w * 0.5f
    fun centreY(h: Float) = h * 0.34f
    fun unit(w: Float, h: Float) = minOf(w * 0.4f, h * 0.24f)

    /**
     * Draws painting [kind] (with [text] for the heart's name, a tag or a meme caption) at paint progress [u] (0..1, the
     * drips keep running to 1.4), the whole painting at opacity [alpha] (it fades off the wall at the end).
     */
    fun wall(c: Canvas, w: Float, h: Float, kind: Int, text: String, u: Float, alpha: Float, t: Float, s: Float, fill: Paint, stroke: Paint, path: Path) {
        if (alpha <= 0.01f || u <= 0f) return
        val a = art(kind, text)
        val cx = centreX(w); val cy = centreY(h); val R = unit(w, h)
        val layered = alpha < 0.99f
        if (layered) c.saveLayerAlpha(null, (255 * alpha).toInt())
        stroke.strokeCap = Paint.Cap.ROUND; stroke.strokeJoin = Paint.Join.ROUND
        for (sg in a.segs) {
            if (u <= sg.u0) break
            val q = ((u - sg.u0) / (sg.u1 - sg.u0)).coerceIn(0f, 1f)
            if (sg.text != null) { drawText(c, sg, q, u, cx, cy, R, s, fill, stroke); continue }
            if (sg.clip >= 0) {
                val poly = a.shapes[sg.clip]
                path.reset()
                for (i in 0 until poly.size / 2) { val x = cx + poly[i * 2] * R; val y = cy + poly[i * 2 + 1] * R; if (i == 0) path.moveTo(x, y) else path.lineTo(x, y) }
                path.close()
                c.save(); c.clipPath(path)
                sprayLine(c, sg, q * sg.len, cx, cy, R, fill, stroke, path, false)
                c.restore()
                // a soft overspray just outside the shape
                spraySpeckle(c, sg, q * sg.len, cx, cy, R, fill, 1.4f)
            } else {
                sprayLine(c, sg, q * sg.len, cx, cy, R, fill, stroke, path, true)
            }
            if (sg.drips) drips(c, sg, q, u, cx, cy, R, fill, stroke)
        }
        // sparkles once it's done
        val sp = ss(0.92f, 1.05f, u)
        if (sp > 0.01f) {
            for (i in 0 until a.sparkles.size / 3) {
                val x = cx + a.sparkles[i * 3] * R; val y = cy + a.sparkles[i * 3 + 1] * R
                val r = a.sparkles[i * 3 + 2] * R * sp * (0.8f + 0.3f * sin(t * 5f + i * 1.7f))
                star(c, x, y, r, fill, path)
            }
        }
        stroke.strokeCap = Paint.Cap.BUTT; stroke.strokeJoin = Paint.Join.MITER
        if (layered) c.restore()
    }

    private fun star(c: Canvas, x: Float, y: Float, r: Float, fill: Paint, path: Path) {
        path.reset()
        for (i in 0 until 8) {
            val a = i * PI.toFloat() / 4f
            val rr = if (i % 2 == 0) r else r * 0.28f
            val px = x + sin(a) * rr; val py = y - cos(a) * rr
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close(); fill.shader = null; fill.color = WHITE; fill.alpha = 235; c.drawPath(path, fill); fill.alpha = 255
    }

    private fun sprayLine(c: Canvas, sg: Seg, d: Float, cx: Float, cy: Float, R: Float, fill: Paint, stroke: Paint, path: Path, speckle: Boolean) {
        if (d <= 0.0001f) return
        path.reset()
        val n = sg.cum.size
        path.moveTo(cx + sg.pts[0] * R, cy + sg.pts[1] * R)
        var i = 1
        while (i < n && sg.cum[i] <= d) { path.lineTo(cx + sg.pts[i * 2] * R, cy + sg.pts[i * 2 + 1] * R); i++ }
        if (i < n) { pointAt(sg, d, pa); path.lineTo(cx + pa[0] * R, cy + pa[1] * R) }
        stroke.shader = null
        stroke.color = sg.color; stroke.alpha = 40; stroke.strokeWidth = sg.width * R * 2.2f; c.drawPath(path, stroke)
        stroke.alpha = 80; stroke.strokeWidth = sg.width * R * 1.45f; c.drawPath(path, stroke)
        stroke.alpha = 245; stroke.strokeWidth = sg.width * R; c.drawPath(path, stroke)
        stroke.alpha = 255
        if (speckle) spraySpeckle(c, sg, d, cx, cy, R, fill, 1f)
    }

    private fun spraySpeckle(c: Canvas, sg: Seg, d: Float, cx: Float, cy: Float, R: Float, fill: Paint, spread: Float) {
        fill.shader = null
        for (i in 0 until sg.dots.size / 3) {
            val along = sg.dots[i * 3]
            if (along > d) continue
            pointAt(sg, along, pa); pointAt(sg, minOf(sg.len, along + 0.01f), pb)
            var nx = -(pb[1] - pa[1]); var ny = pb[0] - pa[0]
            val l = hypot(nx, ny); if (l < 1e-5f) { nx = 0f; ny = 1f } else { nx /= l; ny /= l }
            val off = sg.dots[i * 3 + 1] * sg.width * (1.25f + 0.7f * abs(sg.dots[i * 3 + 1])) * spread
            fill.color = sg.color; fill.alpha = (70 + 120 * sg.dots[i * 3 + 2]).toInt()
            c.drawCircle(cx + (pa[0] + nx * off) * R, cy + (pa[1] + ny * off) * R, maxOf(0.6f, sg.width * R * 0.09f * sg.dots[i * 3 + 2]), fill)
        }
        fill.alpha = 255
    }

    /** Paint drips running down from the lowest-facing parts of a stroke, growing after the nozzle passes. */
    private fun drips(c: Canvas, sg: Seg, q: Float, u: Float, cx: Float, cy: Float, R: Float, fill: Paint, stroke: Paint) {
        val n = 5
        for (k in 0 until n) {
            val at = (0.12f + 0.76f * k / (n - 1) + 0.05f * (hash(k + sg.pts.size) - 0.5f)).coerceIn(0f, 1f)
            if (q < at) continue
            if (hash(k * 13 + sg.pts.size) < 0.35f) continue
            val uAt = sg.u0 + (sg.u1 - sg.u0) * at
            val grow = ss(uAt, uAt + 0.3f, u)
            if (grow <= 0.01f) continue
            pointAt(sg, at * sg.len, pa)
            val len = (0.08f + 0.16f * hash(k * 31 + 7)) * R * grow
            val x = cx + pa[0] * R; val y0 = cy + pa[1] * R + sg.width * R * 0.3f
            val wd = maxOf(1.2f, sg.width * R * 0.28f)
            stroke.shader = null; stroke.color = sg.color; stroke.alpha = 235; stroke.strokeWidth = wd
            c.drawLine(x, y0, x, y0 + len, stroke); stroke.alpha = 255
            fill.shader = null; fill.color = sg.color; c.drawCircle(x, y0 + len, wd * 0.85f, fill)
        }
    }

    /** Bubble letters swept on: a drop shadow, a thick dark outline, a two-colour fill and a white streak. */
    private fun drawText(c: Canvas, sg: Seg, q: Float, u: Float, cx: Float, cy: Float, R: Float, s: Float, fill: Paint, stroke: Paint) {
        val txt = sg.text ?: return
        val p = textPaint
        p.textSize = sg.tsize * R
        p.textAlign = Paint.Align.CENTER
        val x = cx + sg.tx * R; val y = cy + sg.ty * R
        val tw = p.measureText(txt); val asc = p.ascent()
        val left = x - tw / 2f - 0.06f * R; val sweep = left + (tw + 0.12f * R) * q
        c.save(); c.rotate(sg.tilt, x, y)
        c.save(); c.clipRect(left - 0.1f * R, y + asc - 0.2f * R, sweep, y + 0.5f * R)
        val o = maxOf(1.6f, p.textSize * 0.075f)
        // drop shadow
        p.shader = null; p.color = Color.argb(150, 0x2A, 0x10, 0x3A)
        c.drawText(txt, x + o * 1.6f, y + o * 1.9f, p)
        // outline: the text offset all round in ink
        p.color = INK
        for (i in 0 until 12) { val a = i * PI.toFloat() / 6f; c.drawText(txt, x + cos(a) * o, y + sin(a) * o, p) }
        // the two-colour fill (top colour to bottom colour)
        p.shader = LinearGradient(0f, y + asc, 0f, y, sg.color, sg.tcol2, Shader.TileMode.CLAMP)
        c.drawText(txt, x, y, p); p.shader = null
        // a white streak across the top of the letters
        c.save(); c.clipRect(left - 0.1f * R, y + asc * 0.98f, sweep, y + asc * 0.8f)
        p.color = Color.argb(150, 255, 255, 255); c.drawText(txt, x, y, p)
        c.restore()
        c.restore()
        // overspray round the letters already painted
        fill.shader = null
        val cnt = (txt.length * 9).coerceAtMost(120)
        for (i in 0 until cnt) {
            val fx = left + (tw + 0.12f * R) * hash(i * 3 + 1)
            if (fx > sweep) continue
            val fy = y + asc * 1.1f + (-asc * 1.4f) * hash(i * 5 + 2)
            fill.color = if (i % 3 == 0) sg.tcol2 else sg.color; fill.alpha = (60 + 100 * hash(i * 7)).toInt()
            c.drawCircle(fx, fy, (0.4f + 1.4f * hash(i * 11)) * s, fill)
        }
        fill.alpha = 255
        // drips under a few letters
        for (k in 0 until txt.length) {
            if (hash(k * 17 + txt.length) < 0.55f) continue
            val lx = left + 0.06f * R + tw * (k + 0.5f) / txt.length
            if (lx > sweep) continue
            val at = (lx - left) / (tw + 0.12f * R)
            val uAt = sg.u0 + (sg.u1 - sg.u0) * at
            val grow = ss(uAt, uAt + 0.3f, u)
            val len = (0.06f + 0.12f * hash(k * 23)) * R * grow
            val wd = maxOf(1.2f, p.textSize * 0.06f)
            stroke.shader = null; stroke.color = sg.tcol2; stroke.strokeWidth = wd; stroke.strokeCap = Paint.Cap.ROUND
            c.drawLine(lx, y - o, lx, y - o + len, stroke)
            fill.color = sg.tcol2; c.drawCircle(lx, y - o + len, wd * 0.85f, fill)
        }
        c.restore()
    }

    /**
     * The fine mist from her can's nozzle ([hx], [hy]) to where the paint lands: a soft cone of paint dust with specks
     * flying along it, and a puff where it hits the wall. [e] = how hard she sprays (0..1).
     */
    fun beam(c: Canvas, hx: Float, hy: Float, px: Float, py: Float, col: Int, e: Float, t: Float, s: Float, fill: Paint, path: Path) {
        if (e <= 0.01f) return
        val dx = px - hx; val dy = py - hy; val d = hypot(dx, dy).coerceAtLeast(1f)
        val nx = -dy / d; val ny = dx / d
        val w0 = 1.5f * s; val w1 = 11f * s
        path.reset(); path.moveTo(hx + nx * w0, hy + ny * w0); path.lineTo(px + nx * w1, py + ny * w1)
        path.lineTo(px - nx * w1, py - ny * w1); path.lineTo(hx - nx * w0, hy - ny * w0); path.close()
        fill.shader = LinearGradient(hx, hy, px, py, Color.argb((150 * e).toInt(), col shr 16 and 255, col shr 8 and 255, col and 255),
            Color.argb((40 * e).toInt(), col shr 16 and 255, col shr 8 and 255, col and 255), Shader.TileMode.CLAMP)
        c.drawPath(path, fill); fill.shader = null
        for (i in 0 until 16) {
            val ph = (t * 2.6f + hash(i) ) % 1f
            val side = (hash(i * 3 + 1) - 0.5f) * 2f
            val x = hx + dx * ph + nx * side * (w0 + (w1 - w0) * ph)
            val y = hy + dy * ph + ny * side * (w0 + (w1 - w0) * ph)
            fill.color = col; fill.alpha = (180 * e * (1f - 0.5f * ph)).toInt()
            c.drawCircle(x, y, (0.8f + 1.4f * hash(i * 7)) * s, fill)
        }
        fill.shader = RadialGradient(px, py, 20f * s, intArrayOf(Color.argb((120 * e).toInt(), col shr 16 and 255, col shr 8 and 255, col and 255), Color.argb(0, col shr 16 and 255, col shr 8 and 255, col and 255)), null, Shader.TileMode.CLAMP)
        c.drawCircle(px, py, 20f * s, fill); fill.shader = null; fill.alpha = 255
    }

    // ------------------------------------------------------------------ the painted door (intro / exit)

    /**
     * A door sprayed on the wall, standing on the floor at ([x], [floorY]), [dh] tall: the outline traced on (u 0..1),
     * the panel filled (u 1..1.5), then it swings open to a dark doorway ([open] 0..1). [alpha] fades the whole door.
     */
    fun door(c: Canvas, x: Float, floorY: Float, dh: Float, u: Float, open: Float, alpha: Float, s: Float, fill: Paint, stroke: Paint, path: Path) {
        if (alpha <= 0.01f || u <= 0f) return
        val dw = dh * 0.52f
        val l = x - dw / 2f; val r = x + dw / 2f; val top = floorY - dh
        val layered = alpha < 0.99f
        if (layered) c.saveLayerAlpha(null, (255 * alpha).toInt())
        fun doorPath() {
            path.reset(); path.moveTo(l, floorY); path.lineTo(l, top + dw / 2f)
            path.quadTo(l, top, x, top); path.quadTo(r, top, r, top + dw / 2f); path.lineTo(r, floorY)
        }
        // the panel and the doorway
        val pf = ss(1f, 1.45f, u)
        if (pf > 0f) {
            doorPath(); path.close()
            c.save(); c.clipPath(path)
            fill.shader = null; fill.color = Color.rgb(0x2A, 0x16, 0x3E); fill.alpha = (255 * pf).toInt(); c.drawRect(l - 4f, top - 4f, r + 4f, floorY + 2f, fill)
            fill.alpha = 255
            // the door panel, hinged at the left, swinging open (it gets narrower)
            val pw = dw * (1f - 0.86f * open)
            fill.shader = LinearGradient(l, 0f, l + pw, 0f, TEAL, Color.rgb(0x14, 0x9A, 0x94), Shader.TileMode.CLAMP)
            fill.alpha = (255 * pf).toInt(); c.drawRect(l, top, l + pw, floorY, fill); fill.shader = null; fill.alpha = 255
            if (open > 0.02f) {   // light spilling out of the doorway
                fill.shader = RadialGradient(x + dw * 0.1f, floorY - dh * 0.45f, dh * 0.6f, intArrayOf(Color.argb((170 * open).toInt(), 255, 230, 150), Color.argb(0, 255, 230, 150)), null, Shader.TileMode.CLAMP)
                c.drawRect(l + pw, top, r, floorY, fill); fill.shader = null
            }
            // the knob and two painted panels
            stroke.shader = null; stroke.color = Color.rgb(0x0E, 0x6E, 0x6A); stroke.strokeWidth = 2f * s; stroke.alpha = (255 * pf).toInt()
            c.drawRect(l + pw * 0.16f, top + dh * 0.22f, l + pw * 0.84f, top + dh * 0.5f, stroke)
            c.drawRect(l + pw * 0.16f, top + dh * 0.58f, l + pw * 0.84f, top + dh * 0.9f, stroke)
            stroke.alpha = 255
            fill.color = YELLOW; fill.alpha = (255 * pf).toInt(); c.drawCircle(l + pw * 0.86f, floorY - dh * 0.46f, 3.2f * s, fill); fill.alpha = 255
            c.restore()
        }
        // the outline, traced on
        val q = u.coerceIn(0f, 1f)
        val per = 2f * dh + dw * 1.2f
        stroke.shader = null; stroke.strokeCap = Paint.Cap.ROUND; stroke.strokeJoin = Paint.Join.ROUND
        doorPath()
        if (q < 1f) {   // partial outline: up the left side, over the arch, down the right side
            path.reset()
            val d = q * per
            val sideH = dh - dw / 2f
            path.moveTo(l, floorY)
            if (d < sideH) path.lineTo(l, floorY - d) else {
                path.lineTo(l, top + dw / 2f)
                val arcLen = dw * 1.2f
                val f = ((d - sideH) / arcLen).coerceIn(0f, 1f)
                val n = (f * 20f).toInt().coerceAtLeast(1)
                for (i in 1..n) {
                    val a = PI.toFloat() * (1f - minOf(f, i / 20f))
                    path.lineTo(x + cos(a) * dw / 2f, top + dw / 2f - sin(a) * dw / 2f)
                }
                if (d > sideH + arcLen) path.lineTo(r, top + dw / 2f + (d - sideH - arcLen))
            }
        }
        stroke.color = YELLOW; stroke.alpha = 60; stroke.strokeWidth = 12f * s; c.drawPath(path, stroke)
        stroke.alpha = 255; stroke.strokeWidth = 5f * s; c.drawPath(path, stroke)
        stroke.color = INK; stroke.strokeWidth = 1.4f * s; c.drawPath(path, stroke)
        stroke.strokeCap = Paint.Cap.BUTT; stroke.strokeJoin = Paint.Join.MITER
        if (layered) c.restore()
    }

    /** The tip of the door's outline at trace progress [u] (where her paint lands while she paints it). */
    fun doorTip(x: Float, floorY: Float, dh: Float, u: Float, out: FloatArray) {
        val dw = dh * 0.52f; val l = x - dw / 2f; val r = x + dw / 2f; val top = floorY - dh
        val per = 2f * dh + dw * 1.2f; val d = u.coerceIn(0f, 1f) * per; val sideH = dh - dw / 2f; val arcLen = dw * 1.2f
        when {
            d < sideH -> { out[0] = l; out[1] = floorY - d }
            d < sideH + arcLen -> { val a = PI.toFloat() * (1f - (d - sideH) / arcLen); out[0] = x + cos(a) * dw / 2f; out[1] = top + dw / 2f - sin(a) * dw / 2f }
            else -> { out[0] = r; out[1] = top + dw / 2f + (d - sideH - arcLen) }
        }
    }

    // ------------------------------------------------------------------ the swipe's rainbow trail

    /** A rainbow stripe of spray along [xs]/[ys] (oldest first), fading at its old end; [n] points used. */
    fun trail(c: Canvas, xs: FloatArray, ys: FloatArray, n: Int, s: Float, stroke: Paint, path: Path) {
        if (n < 2) return
        val cols = intArrayOf(RED, ORANGE, YELLOW, TEAL, PURPLE)
        stroke.shader = null; stroke.strokeCap = Paint.Cap.ROUND; stroke.strokeJoin = Paint.Join.ROUND
        for ((k, col) in cols.withIndex()) {
            val off = (k - 2) * 4.2f * s
            for (i in 1 until n) {
                val f = i.toFloat() / n
                stroke.color = col; stroke.alpha = (230 * f).toInt(); stroke.strokeWidth = 4.6f * s
                c.drawLine(xs[i - 1], ys[i - 1] + off, xs[i], ys[i] + off, stroke)
            }
        }
        stroke.alpha = 255; stroke.strokeCap = Paint.Cap.BUTT; stroke.strokeJoin = Paint.Join.MITER
    }

    // ------------------------------------------------------------------ hooks for ScreenFx and the signatures

    /** Her four painting powers (ScreenFx draws them in CHARGE). */
    fun isPainting(powerId: String?) = powerId == "sprayheart" || powerId == "propose" || powerId == "spraytag" || powerId == "spraymeme"

    private val nz = FloatArray(2)

    /**
     * A painting power at power progress [k]: the painting on the screen (fading out over the last few percent) and the
     * mist from her can (the hand [hx], [hy]) to where the paint lands. [text] = the heart's name / the tag / the caption
     * ("" = YOU / HELLO! / U ROCK!).
     */
    fun power(c: Canvas, w: Float, h: Float, powerId: String?, k: Float, t: Float, hx: Float, hy: Float, s: Float, text: String,
              fill: Paint, stroke: Paint, path: Path) {
        val Z = com.combo.monkeycompanion.character.Zoe
        val (kind, u) = when (powerId) {
            "sprayheart" -> HEART to Z.heartU(k)
            "propose" -> PROPOSE to Z.proposeU(k)
            "spraytag" -> TAG to Z.tagU(k)
            else -> MEME to Z.memeU(k)
        }
        val alpha = 1f - ss(0.96f, 1f, k)
        wall(c, w, h, kind, text, u, alpha, t, s, fill, stroke, path)
        if (u > 0.005f && u < 0.995f) {
            nozzle(kind, text, u, nz)
            val R = unit(w, h)
            beam(c, hx, hy, centreX(w) + nz[0] * R, centreY(h) + nz[1] * R, hue(Z.hueFor(kind, u)), 1f, t, s, fill, path)
        }
    }

    private val tip = FloatArray(2)

    /**
     * The signature door, standing on the floor where her feet are ([fx], [fy]): [mode] 0 = it paints itself on and swings
     * open (intro, she is hidden), 1 = open, then it closes and fades (she has stepped out), 2 = her paint traces it from
     * her hand ([hx], [hy]) (exit), 3 = it opens, she steps in, it closes and fades.
     */
    fun signatureDoor(c: Canvas, mode: Int, k: Float, t: Float, fx: Float, fy: Float, hx: Float, hy: Float, s: Float, w: Float, fill: Paint, stroke: Paint, path: Path) {
        val dh = 118f * s
        when (mode) {
            0 -> {
                val u = if (k < 0.62f) ss(0.03f, 0.62f, k) else 1f + 0.5f * ss(0.62f, 0.82f, k)
                door(c, fx, fy + 3f * s, dh, u, ss(0.82f, 1f, k), 1f, s, fill, stroke, path)
                if (k in 0.03f..0.82f) {   // her paint comes in from the nearer screen edge: she sprays it from outside
                    if (k < 0.62f) doorTip(fx, fy + 3f * s, dh, u, tip) else { tip[0] = fx + 18f * s * sin(t * 9f); tip[1] = fy - dh * (0.2f + 0.6f * ss(0.62f, 0.82f, k)) }
                    val ex = if (fx < w / 2f) -4f else w + 4f
                    beam(c, ex, fy - dh * 1.4f, tip[0], tip[1], if (k < 0.62f) YELLOW else TEAL, 1f, t, s, fill, path)
                }
            }
            1 -> door(c, fx, fy + 3f * s, dh, 1.5f, 1f - ss(0.55f, 0.85f, k), 1f - ss(0.75f, 1f, k), s, fill, stroke, path)
            2 -> {
                val u = if (k < 0.75f) ss(0.05f, 0.75f, k) else 1f + 0.5f * ss(0.75f, 1f, k)
                door(c, fx, fy + 3f * s, dh, u, 0f, 1f, s, fill, stroke, path)
                if (k in 0.05f..0.98f) {
                    if (k < 0.75f) doorTip(fx, fy + 3f * s, dh, u, tip) else { tip[0] = fx + 18f * s * sin(t * 9f); tip[1] = fy - dh * (0.3f + 0.5f * ss(0.75f, 1f, k)) }
                    beam(c, hx, hy, tip[0], tip[1], if (k < 0.75f) YELLOW else TEAL, 1f, t, s, fill, path)
                }
            }
            else -> door(c, fx, fy + 3f * s, dh, 1.5f, ss(0f, 0.25f, k) * (1f - ss(0.62f, 0.85f, k)), 1f - ss(0.8f, 1f, k), s, fill, stroke, path)
        }
    }

    @Suppress("unused") private fun unusedSqrt(x: Float) = sqrt(x)
}
