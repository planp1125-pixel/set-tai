package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.combo.monkeycompanion.character.KaavalVeeran
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Kaaval Veeran's full-screen effects (only its own drawings; it never moves other apps):
 *  - [guard]: the guard light. From the lantern a warm golden dome spreads over the screen (a big bubble anchored at
 *    the bottom), sparkles run round its rim, and two pranks fly in from the top (a water balloon, a custard pie) and
 *    bounce off the dome with a "TING!".
 *  - [patrol]: the night patrol. The screen goes dark, a cone of lantern light sweeps it from side to side.
 *  - [night]: a midnight sky (deep blue, a crescent moon, twinkling stars) for his gallop in and out.
 * All motion is a pure function of k / t (no RNG).
 */
object KaavalFx {
    const val GUARD = "guardlight"
    const val PATROL = "patrol"
    const val THUNDER = "karuppu_thunder"

    private fun ss(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
    private fun bell(a: Float, b: Float, x: Float): Float = if (x <= a || x >= b) 0f else sin((x - a) / (b - a) * PI.toFloat())
    private fun lerp(a: Float, b: Float, k: Float) = a + (b - a) * k
    private val GOLD = Color.rgb(0xF2, 0xC0, 0x34)
    private val GOLD_LIGHT = Color.rgb(0xFF, 0xF0, 0xB8)

    /** The dome's top edge at screen x (an ellipse anchored below the bottom of the screen). */
    private fun domeY(x: Float, w: Float, h: Float): Float {
        val cx = w / 2f; val cy = h * 1.02f; val rx = w * 0.78f; val ry = h * 0.84f
        val u = ((x - cx) / rx).coerceIn(-1f, 1f)
        return cy - ry * sqrt(1f - u * u)
    }

    fun guard(c: Canvas, w: Float, h: Float, k: Float, t: Float, lx: Float, ly: Float, s: Float, fill: Paint, stroke: Paint, path: Path) {
        val grow = ss(KaavalVeeran.FLARE - 0.04f, KaavalVeeran.FLARE + 0.1f, k)
        val e = grow * (1f - ss(0.9f, 1f, k))
        // the flash out of the lantern as it flares
        val flash = bell(KaavalVeeran.FLARE - 0.06f, KaavalVeeran.FLARE + 0.12f, k)
        if (flash > 0.01f) {
            val r = 40f * s + w * 1.1f * ss(KaavalVeeran.FLARE - 0.06f, KaavalVeeran.FLARE + 0.12f, k)
            fill.shader = RadialGradient(lx, ly, r, intArrayOf(Color.argb((170 * flash).toInt(), 0xFF, 0xF2, 0xC0), Color.argb((70 * flash).toInt(), 0xFF, 0xCC, 0x60), Color.argb(0, 0xFF, 0xB0, 0x40)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(lx, ly, r, fill); fill.shader = null
        }
        if (e > 0.01f) {
            c.save()
            // the dome grows out of the lantern: clip to a widening circle round it
            if (grow < 0.999f) { path.reset(); path.addCircle(lx, ly, 30f * s + h * 1.3f * grow, Path.Direction.CW); c.clipPath(path) }
            val cx = w / 2f; val cy = h * 1.02f; val rx = w * 0.78f; val ry = h * 0.84f
            path.reset(); path.addOval(android.graphics.RectF(cx - rx, cy - ry, cx + rx, cy + ry), Path.Direction.CW)
            fill.shader = RadialGradient(cx, cy, ry, intArrayOf(Color.argb((30 * e).toInt(), 0xFF, 0xE0, 0x90), Color.argb((45 * e).toInt(), 0xFF, 0xD4, 0x70), Color.argb((120 * e).toInt(), 0xFF, 0xC4, 0x40)), floatArrayOf(0f, 0.82f, 1f), Shader.TileMode.CLAMP)
            c.drawPath(path, fill); fill.shader = null
            // a soft honeycomb shimmer: a few curved bands across the dome
            stroke.shader = null; stroke.style = Paint.Style.STROKE; stroke.color = GOLD_LIGHT
            for (i in 1..4) {
                val f = i / 5f
                stroke.strokeWidth = 1.4f * s; stroke.alpha = (70 * e * (0.6f + 0.4f * sin(t * 2f + i))).toInt()
                c.drawOval(android.graphics.RectF(cx - rx * f, cy - ry * f, cx + rx * f, cy + ry * f), stroke)
            }
            stroke.color = GOLD; stroke.strokeWidth = 4f * s; stroke.alpha = (220 * e).toInt(); c.drawPath(path, stroke)
            stroke.color = GOLD_LIGHT; stroke.strokeWidth = 1.6f * s; stroke.alpha = (230 * e).toInt()
            c.drawOval(android.graphics.RectF(cx - rx + 5f * s, cy - ry + 5f * s, cx + rx - 5f * s, cy + ry - 5f * s), stroke)
            stroke.alpha = 255
            // sparkles running along the rim
            for (i in 0 until 14) {
                val a = PI.toFloat() * (1.02f + 0.96f * (((t * 0.06f) + i / 14f) % 1f))
                val sx = cx + cos(a) * rx; val sy = cy + sin(a) * ry
                val tw = 0.5f + 0.5f * sin(t * 6f + i * 1.9f)
                star(c, sx, sy, (3f + 4f * tw) * s * e, (230 * e * tw).toInt(), fill, path)
            }
            c.restore()
        }
        // the pranks
        balloon(c, w, h, k, t, s, fill, stroke, path)
        pie(c, w, h, k, t, s, fill, stroke, path)
        stroke.style = Paint.Style.STROKE
    }

    /** A water balloon from the top right: it hits the dome at HIT1, bursts and the splash slides off the dome. */
    private fun balloon(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float, fill: Paint, stroke: Paint, path: Path) {
        val k0 = KaavalVeeran.HIT1 - 0.12f; val k1 = KaavalVeeran.HIT1
        if (k < k0 || k > k1 + 0.16f) return
        val hx = w * 0.66f; val hy = domeY(hx, w, h)
        val blue = Color.rgb(0x4A, 0xA8, 0xF0); val blueD = Color.rgb(0x2A, 0x78, 0xC8)
        if (k < k1) {
            val q = (k - k0) / (k1 - k0)
            val x = lerp(w * 1.05f, hx, q); val y = lerp(-30f * s, hy - 14f * s, q) - 40f * s * sin(q * PI.toFloat())
            c.save(); c.translate(x, y); c.rotate(-30f + 40f * q)
            fill.shader = null; fill.style = Paint.Style.FILL; fill.color = blue
            path.reset(); path.moveTo(0f, -14f * s); path.cubicTo(10f * s, -14f * s, 12f * s, 4f * s, 0f, 12f * s); path.cubicTo(-12f * s, 4f * s, -10f * s, -14f * s, 0f, -14f * s); path.close()
            c.drawPath(path, fill)
            stroke.shader = null; stroke.style = Paint.Style.STROKE; stroke.color = blueD; stroke.strokeWidth = 1.8f * s; c.drawPath(path, stroke)
            fill.color = Color.WHITE; fill.alpha = 200; c.drawCircle(-4f * s, -6f * s, 3f * s, fill); fill.alpha = 255
            fill.color = blueD; c.drawCircle(0f, 13f * s, 2.4f * s, fill)
            c.restore()
        } else {
            val q = ((k - k1) / 0.16f).coerceIn(0f, 1f)
            ting(c, hx, hy - 10f * s, q, s, fill, stroke, path)
            // droplets bouncing off up and away, and a splash sliding down the dome
            for (i in 0 until 9) {
                val a = -PI.toFloat() * (0.15f + 0.7f * i / 8f)
                val v = (70f + 30f * (i % 3)) * s
                val x = hx + cos(a) * v * q; val y = hy - 8f * s + sin(a) * v * q + 160f * s * q * q
                fill.color = blue; fill.alpha = (255 * (1f - q)).toInt()
                c.drawCircle(x, y, (3.4f - 1.4f * q) * s, fill)
            }
            for (sd in floatArrayOf(-1f, 1f)) {
                val x = hx + sd * 60f * s * q; val y = domeY(x, w, h) - 3f * s
                fill.color = blue; fill.alpha = (180 * (1f - q)).toInt()
                c.drawOval(android.graphics.RectF(x - 8f * s, y - 3f * s, x + 8f * s, y + 3f * s), fill)
            }
            fill.alpha = 255
        }
    }

    /** A custard pie from the top left: it hits the dome at HIT2 and bounces away spinning. */
    private fun pie(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float, fill: Paint, stroke: Paint, path: Path) {
        val k0 = KaavalVeeran.HIT2 - 0.11f; val k1 = KaavalVeeran.HIT2
        if (k < k0 || k > k1 + 0.2f) return
        val hx = w * 0.3f; val hy = domeY(hx, w, h)
        val x: Float; val y: Float; val rot: Float
        if (k < k1) {
            val q = (k - k0) / (k1 - k0)
            x = lerp(-30f * s, hx, q); y = lerp(h * 0.05f, hy - 12f * s, q) - 30f * s * sin(q * PI.toFloat()); rot = 20f * q
        } else {
            val q = ((k - k1) / 0.2f).coerceIn(0f, 1f)
            x = hx - 120f * s * q; y = hy - 12f * s - 220f * s * q + 160f * s * q * q; rot = 20f - 540f * q
            ting(c, hx, hy - 10f * s, (q * 1.25f).coerceAtMost(1f), s, fill, stroke, path)
        }
        c.save(); c.translate(x, y); c.rotate(rot)
        fill.shader = null; fill.style = Paint.Style.FILL
        fill.color = Color.rgb(0xC8, 0x8A, 0x4A); c.drawOval(android.graphics.RectF(-16f * s, -2f * s, 16f * s, 7f * s), fill)
        fill.color = Color.rgb(0xFF, 0xF8, 0xEC)
        path.reset(); path.moveTo(-15f * s, 1f * s); path.quadTo(-12f * s, -10f * s, -4f * s, -8f * s); path.quadTo(0f, -14f * s, 5f * s, -8f * s)
        path.quadTo(13f * s, -9f * s, 15f * s, 1f * s); path.close(); c.drawPath(path, fill)
        stroke.shader = null; stroke.style = Paint.Style.STROKE; stroke.color = Color.rgb(0x8A, 0x5A, 0x2A); stroke.strokeWidth = 1.6f * s
        c.drawOval(android.graphics.RectF(-16f * s, -2f * s, 16f * s, 7f * s), stroke)
        fill.color = Color.rgb(0xE0, 0x30, 0x40); c.drawCircle(0f, -11f * s, 2.6f * s, fill)   // a cherry on top
        c.restore()
    }

    /** "TING!": a little star burst where a prank hits the dome, and the word popping up. */
    private fun ting(c: Canvas, x: Float, y: Float, q: Float, s: Float, fill: Paint, stroke: Paint, path: Path) {
        val e = 1f - ss(0.5f, 1f, q)
        if (e <= 0.01f) return
        stroke.shader = null; stroke.style = Paint.Style.STROKE; stroke.color = GOLD_LIGHT; stroke.strokeWidth = 3f * s; stroke.alpha = (255 * e).toInt()
        for (i in 0 until 8) {
            val a = i * 0.785f; val r0 = (8f + 20f * q) * s; val r1 = r0 + 12f * s * e
            c.drawLine(x + cos(a) * r0, y + sin(a) * r0, x + cos(a) * r1, y + sin(a) * r1, stroke)
        }
        stroke.alpha = 255
        fill.shader = null; fill.style = Paint.Style.FILL; fill.textSize = 22f * s * (0.8f + 0.4f * ss(0f, 0.25f, q)); fill.isFakeBoldText = true
        fill.textAlign = Paint.Align.CENTER
        fill.color = Color.rgb(0x8A, 0x5A, 0x10); fill.alpha = (255 * e).toInt(); c.drawText("TING!", x + 1.5f * s, y - 26f * s - 20f * s * q + 1.5f * s, fill)
        fill.color = Color.rgb(0xFF, 0xE0, 0x50); fill.alpha = (255 * e).toInt(); c.drawText("TING!", x, y - 26f * s - 20f * s * q, fill)
        fill.alpha = 255; fill.textAlign = Paint.Align.LEFT; fill.isFakeBoldText = false
    }

    private fun star(c: Canvas, x: Float, y: Float, a: Float, alpha: Int, fill: Paint, path: Path) {
        fill.shader = null; fill.style = Paint.Style.FILL; fill.color = GOLD_LIGHT; fill.alpha = alpha.coerceIn(0, 255)
        path.reset(); path.moveTo(x, y - a); path.lineTo(x + a * 0.3f, y - a * 0.3f); path.lineTo(x + a, y); path.lineTo(x + a * 0.3f, y + a * 0.3f)
        path.lineTo(x, y + a); path.lineTo(x - a * 0.3f, y + a * 0.3f); path.lineTo(x - a, y); path.lineTo(x - a * 0.3f, y - a * 0.3f); path.close()
        c.drawPath(path, fill); fill.alpha = 255
    }

    /** The night patrol: the screen dark but for a cone of warm light from the lantern, swept by [KaavalVeeran.beamAngle]. */
    fun patrol(c: Canvas, w: Float, h: Float, k: Float, t: Float, lx: Float, ly: Float, s: Float, fill: Paint, path: Path) {
        val dark = ss(0f, 0.1f, k) * (1f - ss(0.9f, 1f, k))
        if (dark <= 0.01f) return
        val beam = ss(0.06f, 0.14f, k) * (1f - ss(0.86f, 0.95f, k))
        val a = KaavalVeeran.beamAngle(k)
        val len = h * 1.4f; val half = 0.26f
        val ax = lx + sin(a - half) * len; val ay = ly - cos(a - half) * len
        val bx = lx + sin(a + half) * len; val by = ly - cos(a + half) * len
        path.reset(); path.fillType = Path.FillType.EVEN_ODD
        path.addRect(0f, 0f, w, h, Path.Direction.CW)
        if (beam > 0.05f) { path.moveTo(lx, ly); path.lineTo(lx + (ax - lx) * beam, ly + (ay - ly) * beam); path.lineTo(lx + (bx - lx) * beam, ly + (by - ly) * beam); path.close() }
        fill.shader = null; fill.style = Paint.Style.FILL; fill.color = Color.rgb(0x0C, 0x10, 0x2A); fill.alpha = (215 * dark).toInt()
        c.drawPath(path, fill); fill.alpha = 255
        path.fillType = Path.FillType.WINDING
        if (beam > 0.05f) {   // a warm tint inside the cone
            path.reset(); path.moveTo(lx, ly); path.lineTo(lx + (ax - lx) * beam, ly + (ay - ly) * beam); path.lineTo(lx + (bx - lx) * beam, ly + (by - ly) * beam); path.close()
            fill.shader = RadialGradient(lx, ly, len * 0.8f, intArrayOf(Color.argb((120 * beam).toInt(), 0xFF, 0xE0, 0x90), Color.argb((30 * beam).toInt(), 0xFF, 0xD0, 0x70)), null, Shader.TileMode.CLAMP)
            c.drawPath(path, fill); fill.shader = null
        }
        // a few stars in the dark sky
        for (i in 0 until 12) {
            val x = (i * 97f % w); val y = (i * 53f % (h * 0.45f)) + 30f * s
            fill.color = Color.WHITE; fill.alpha = (200 * dark * (0.5f + 0.5f * sin(t * 3f + i))).toInt()
            c.drawCircle(x, y, 1.4f * s, fill)
        }
        fill.alpha = 255
    }

    /** A midnight sky laid over the screen ([e] 0..1): deep blue, a crescent moon, twinkling stars. */
    fun night(c: Canvas, w: Float, h: Float, e: Float, t: Float, s: Float, fill: Paint, path: Path) {
        if (e <= 0.01f) return
        fill.shader = null; fill.style = Paint.Style.FILL
        fill.color = Color.rgb(0x10, 0x16, 0x3A); fill.alpha = (205 * e).toInt(); c.drawRect(0f, 0f, w, h, fill)
        val mx = w * 0.78f; val my = h * 0.12f; val mr = 26f * s
        fill.shader = RadialGradient(mx, my, mr * 3f, intArrayOf(Color.argb((90 * e).toInt(), 0xFF, 0xF4, 0xC8), Color.argb(0, 0xFF, 0xF4, 0xC8)), null, Shader.TileMode.CLAMP)
        c.drawCircle(mx, my, mr * 3f, fill); fill.shader = null
        path.reset(); path.fillType = Path.FillType.EVEN_ODD
        path.addCircle(mx, my, mr, Path.Direction.CW); path.addCircle(mx + mr * 0.45f, my - mr * 0.2f, mr * 0.86f, Path.Direction.CW)
        fill.color = Color.rgb(0xFF, 0xF2, 0xB8); fill.alpha = (255 * e).toInt(); c.drawPath(path, fill)
        path.fillType = Path.FillType.WINDING
        for (i in 0 until 18) {
            val x = (i * 83f + 17f) % w; val y = ((i * 47f) % (h * 0.55f)) + 24f * s
            fill.color = Color.WHITE; fill.alpha = (230 * e * (0.45f + 0.55f * sin(t * 2.6f + i * 1.3f).coerceAtLeast(0f))).toInt()
            c.drawCircle(x, y, (1f + (i % 3) * 0.5f) * s, fill)
        }
        fill.alpha = 255
    }

    /**
     * v10.113 Karuppu's thunder: a stormy midnight (darker than [night]), slanting rain, a far flicker, and a lightning
     * bolt from the sky down beside him at each of the two flashes, with the whole sky lighting up.
     */
    fun thunder(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float, fill: Paint, stroke: Paint, path: Path) {
        val e = ss(0f, 0.08f, k) * (1f - ss(0.88f, 1f, k))
        if (e <= 0.01f) return
        night(c, w, h, e, t, s, fill, path)
        fill.shader = null; fill.style = Paint.Style.FILL
        fill.color = Color.rgb(0x06, 0x08, 0x18); fill.alpha = (70 * e).toInt(); c.drawRect(0f, 0f, w, h, fill)   // storm clouds over the moon
        fill.alpha = 255
        // rain
        stroke.shader = null; stroke.style = Paint.Style.STROKE; stroke.color = Color.rgb(0xB8, 0xC8, 0xE8); stroke.strokeWidth = 1.3f * s
        val rain = e * ss(0.1f, 0.2f, k) * (1f - 0.7f * ss(KaavalVeeran.FLASH_OUT - 0.1f, KaavalVeeran.FLASH_OUT, k))
        for (i in 0 until 46) {
            val x0 = ((i * 97.3f) % w)
            val ph = ((t * (1.6f + 0.3f * (i % 3)) + i * 0.137f) % 1f)
            val y = -20f * s + (h + 40f * s) * ph
            val x = x0 - 0.25f * y
            stroke.alpha = (120 * rain).toInt()
            c.drawLine(x, y, x - 4f * s, y + 16f * s, stroke)
        }
        // the sky lights up at each flash, and once far away before
        val far = bell(0.18f, 0.23f, k)
        val f1 = bell(KaavalVeeran.FLASH_IN - 0.04f, KaavalVeeran.FLASH_IN + 0.06f, k)
        val f2 = 0.3f * bell(KaavalVeeran.FLASH_OUT - 0.03f, KaavalVeeran.FLASH_OUT + 0.05f, k)   // the landing: a soft light, no bolt
        val inScene = k > KaavalVeeran.FLASH_IN && k < KaavalVeeran.FLASH_IN + 0.7f * (KaavalVeeran.FLASH_OUT - KaavalVeeran.FLASH_IN)   // the thunder fades before she lands
        val flicker = if (inScene) 0.25f * maxOf(0f, sin(t * 23f) * sin(t * 7f)) else 0f
        val sky = maxOf(0.35f * far, f1, f2, flicker)
        if (sky > 0.01f) { fill.color = Color.rgb(0xE0, 0xE8, 0xFF); fill.alpha = (170 * sky).toInt(); c.drawRect(0f, 0f, w, h, fill); fill.alpha = 255 }
        if (far > 0.05f) bolt(c, w * 0.18f, 0f, w * 0.1f, h * 0.35f, 7, far * 0.6f, s, stroke, path, 3)
        if (f1 > 0.05f) bolt(c, cx + 60f * s, 0f, cx + 8f * s, cy - 40f * s, 11, f1, s, stroke, path, 1)
        if (flicker > 0.05f) bolt(c, w * 0.82f, 0f, w * 0.9f, h * 0.3f, 6, flicker * 2f, s, stroke, path, 4 + ((t * 3f).toInt() % 3))
        stroke.alpha = 255
    }

    /** A jagged lightning bolt from (x0, y0) to (x1, y1), [n] kinks, a glow and a white core (the same shape for a [seed]). */
    private fun bolt(c: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, n: Int, e: Float, s: Float, stroke: Paint, path: Path, seed: Int) {
        path.reset(); path.moveTo(x0, y0)
        for (i in 1 until n) {
            val f = i / n.toFloat()
            val j = (((i * 73 + seed * 151) % 97) / 97f - 0.5f) * 46f * s
            path.lineTo(x0 + (x1 - x0) * f + j, y0 + (y1 - y0) * f)
        }
        path.lineTo(x1, y1)
        stroke.shader = null; stroke.style = Paint.Style.STROKE
        stroke.color = Color.rgb(0x9A, 0xB8, 0xFF); stroke.strokeWidth = 9f * s; stroke.alpha = (90 * e).toInt().coerceIn(0, 255); c.drawPath(path, stroke)
        stroke.color = Color.rgb(0xD8, 0xE6, 0xFF); stroke.strokeWidth = 4f * s; stroke.alpha = (200 * e).toInt().coerceIn(0, 255); c.drawPath(path, stroke)
        stroke.color = Color.WHITE; stroke.strokeWidth = 1.8f * s; stroke.alpha = (255 * e).toInt().coerceIn(0, 255); c.drawPath(path, stroke)
    }
}
