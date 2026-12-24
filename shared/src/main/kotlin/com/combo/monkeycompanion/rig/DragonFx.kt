package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/**
 * v10.99 Pori the baby dragon's full-screen moments, drawn by [ScreenFx] in screen pixels while his power runs:
 *  - [fireBreath]: a big inhale, then a flickering flame sweeps right across the screen, the screen glows orange,
 *    and a little smoke drifts up at the end;
 *  - [giantFace]: he "grows big": his huge face slides in from the screen edge, looks around, ROARS (smoke from the
 *    nostrils), hiccups a tiny flame and slides back out.
 * Pure functions of time, no RNG, no allocation (the paints and paths are ScreenFx's).
 */
object DragonFx {
    const val FIRE = "firebreath"
    const val GIANT = "dragon_giant"

    private fun smooth(k: Float): Float { val c = k.coerceIn(0f, 1f); return c * c * (3f - 2f * c) }
    private fun bump(k: Float) = if (k <= 0f || k >= 1f) 0f else sin(PI.toFloat() * k)

    val FLAME_OUT = Color.rgb(0xFF, 0x5A, 0x1F)
    val FLAME_MID = Color.rgb(0xFF, 0x9A, 0x1F)
    val FLAME_CORE = Color.rgb(0xFF, 0xE8, 0x6A)
    private val SMOKE = Color.rgb(0x8A, 0x84, 0x80)

    fun fireBreath(c: Canvas, w: Float, h: Float, k: Float, t: Float, ex: Float, ey: Float, facing: Int, s: Float,
                   fill: Paint, stroke: Paint, path: Path) {
        val blow = if (k > 0.32f) 1f - smooth((k - 0.88f) / 0.12f) else 0f
        // warm glow over the whole screen while the fire is out
        if (blow > 0.01f) {
            fill.color = Color.rgb(0xFF, 0x70, 0x20); fill.alpha = (46 * blow).toInt()
            c.drawRect(0f, 0f, w, h, fill)
        }
        if (blow > 0.01f) {
            val reach = (w + 80f * s) * smooth((k - 0.32f) / 0.22f)
            val mx = ex + facing * 14f * s; val my = ey + 18f * s
            // three flame layers, each a wobbly cone (outer red-orange, orange, yellow-white core)
            val layers = intArrayOf(FLAME_OUT, FLAME_MID, FLAME_CORE)
            for ((i, col) in layers.withIndex()) {
                val spread = (0.3f - i * 0.085f) * reach
                val len = reach * (1f - i * 0.16f)
                path.reset(); path.moveTo(mx, my - 5f * s)
                val n = 7
                for (j in 1..n) {   // the top edge licks up and down
                    val f = j / n.toFloat()
                    val wob = sin(t * 19f + j * 1.9f + i) * 0.22f * spread * f
                    path.lineTo(mx + facing * len * f, my - spread * f + wob)
                }
                path.quadTo(mx + facing * (len + 40f * s), my + 6f * s * sin(t * 13f), mx + facing * len, my + spread)
                for (j in n downTo 1) {
                    val f = j / n.toFloat()
                    val wob = sin(t * 17f + j * 2.3f + i * 2f) * 0.22f * spread * f
                    path.lineTo(mx + facing * len * f, my + spread * f + wob)
                }
                path.lineTo(mx, my + 5f * s); path.close()
                fill.color = col; fill.alpha = ((if (i == 0) 210 else 235) * blow).toInt()
                c.drawPath(path, fill)
            }
            // sparks flying ahead and up
            fill.color = FLAME_CORE
            for (i in 0 until 14) {
                val f = (t * 1.3f + i / 14f) % 1f
                val x = mx + facing * reach * (0.2f + 0.8f * f)
                val y = my - reach * 0.22f * f * (0.4f + 0.6f * abs(sin(i * 1.7f))) + (i % 3 - 1) * 10f * s
                fill.alpha = (255 * blow * (1f - f)).toInt()
                c.drawCircle(x, y, (3.5f - 2f * f) * s, fill)
            }
        }
        // smoke rising at the end (and a wisp before he blows)
        val smoke = bump((k - 0.8f) / 0.2f) + 0.5f * bump((k - 0.18f) / 0.16f)
        if (smoke > 0.01f) {
            fill.color = SMOKE
            for (i in 0 until 6) {
                val f = (t * 0.5f + i / 6f) % 1f
                val x = ex + facing * (18f + 14f * i) * s; val y = ey - 20f * s - 120f * s * f
                fill.alpha = (110 * smoke * (1f - f)).toInt()
                c.drawCircle(x + 10f * s * sin(t * 2f + i), y, (10f + 18f * f) * s, fill)
            }
        }
        fill.alpha = 255; stroke.alpha = 255
    }

    fun giantFace(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, s: Float,
                  fill: Paint, stroke: Paint, path: Path, r: RectF) {
        val inK = smooth((k - 0.06f) / 0.16f) * (1f - smooth((k - 0.84f) / 0.12f))
        if (inK <= 0.01f) return
        val left = cx < w / 2f
        val dir = if (left) 1f else -1f
        val R = min(w, h) * 0.42f
        val roar = bump((k - 0.42f) / 0.26f)
        val shake = 6f * s * roar * sin(t * 60f)
        val fx = (if (left) -R * 0.9f + R * 1.45f * inK else w + R * 0.9f - R * 1.45f * inK) + shake
        val fy = h * 0.45f + shake * 0.6f
        if (roar > 0.01f) { fill.color = Color.rgb(0xFF, 0x60, 0x10); fill.alpha = (40 * roar).toInt(); c.drawRect(0f, 0f, w, h, fill) }
        val outline = DragonRenderer.INK
        stroke.color = outline; stroke.alpha = 255; stroke.strokeWidth = 6f * s
        // horns
        for (side in intArrayOf(-1, 1)) {
            path.reset()
            val hx = fx + side * R * 0.42f
            path.moveTo(hx - side * R * 0.14f, fy - R * 0.72f)
            path.quadTo(hx + side * R * 0.05f, fy - R * 1.35f, hx + side * R * 0.32f, fy - R * 1.32f)
            path.quadTo(hx + side * R * 0.08f, fy - R * 1.05f, hx + side * R * 0.14f, fy - R * 0.76f)
            path.close()
            fill.color = DragonRenderer.HORN; fill.alpha = 255; c.drawPath(path, fill); c.drawPath(path, stroke)
        }
        // the head and the snout pointing into the screen
        fill.color = DragonRenderer.SCALE; c.drawCircle(fx, fy, R, fill); c.drawCircle(fx, fy, R, stroke)
        val sx = fx + dir * R * 0.62f; val sy = fy + R * 0.32f
        r.set(sx - R * 0.55f, sy - R * 0.36f, sx + R * 0.55f, sy + R * 0.36f + R * 0.3f * roar)
        fill.color = DragonRenderer.MUZZLE; c.drawOval(r, fill)
        // blush under the eye
        fill.color = DragonRenderer.CHEEK; fill.alpha = 140
        r.set(fx - dir * R * 0.2f - R * 0.16f, fy + R * 0.02f, fx - dir * R * 0.2f + R * 0.16f, fy + R * 0.16f); c.drawOval(r, fill); fill.alpha = 255
        r.set(sx - R * 0.55f, sy - R * 0.36f, sx + R * 0.55f, sy + R * 0.36f + R * 0.3f * roar)
        // mouth: a smile, wide open (with little fangs) for the roar
        if (roar > 0.05f) {
            r.set(sx - R * 0.36f, sy + R * 0.02f, sx + R * 0.4f, sy + R * 0.1f + R * 0.42f * roar)
            fill.color = Color.rgb(0x8E, 0x1B, 0x2A); c.drawOval(r, fill); c.drawOval(r, stroke)
            fill.color = Color.WHITE
            for (f in floatArrayOf(-0.2f, 0.22f)) {
                path.reset(); path.moveTo(sx + R * f - R * 0.05f, r.top + 2f * s); path.lineTo(sx + R * f, r.top + R * 0.12f); path.lineTo(sx + R * f + R * 0.05f, r.top + 2f * s); path.close()
                c.drawPath(path, fill)
            }
        } else {
            stroke.strokeWidth = 5f * s
            path.reset(); path.moveTo(sx - R * 0.3f, sy + R * 0.12f); path.quadTo(sx, sy + R * 0.3f, sx + R * 0.34f, sy + R * 0.1f); c.drawPath(path, stroke)
            stroke.strokeWidth = 6f * s
        }
        // nostrils, with smoke puffs on the roar
        fill.color = outline
        for (n in intArrayOf(0, 1)) c.drawCircle(sx + dir * R * (0.18f + 0.18f * n), sy - R * 0.14f, R * 0.04f, fill)
        val puff = roar + bump((k - 0.7f) / 0.12f)
        if (puff > 0.02f) {
            fill.color = Color.rgb(0xB0, 0xAA, 0xA6)
            for (i in 0 until 5) {
                val f = (t * 0.9f + i / 5f) % 1f
                fill.alpha = (150 * min(1f, puff) * (1f - f)).toInt()
                c.drawCircle(sx + dir * R * (0.3f + 0.5f * f), sy - R * (0.2f + 0.5f * f), R * (0.07f + 0.12f * f), fill)
            }
            fill.alpha = 255
        }
        // the hiccup: a tiny flame from the mouth after the roar
        val hic = bump((k - 0.72f) / 0.08f)
        if (hic > 0.02f) {
            fill.color = FLAME_MID; fill.alpha = (255 * hic).toInt()
            c.drawCircle(sx + dir * R * 0.62f, sy + R * 0.16f, R * 0.1f * hic, fill)
            fill.color = FLAME_CORE; c.drawCircle(sx + dir * R * 0.62f, sy + R * 0.16f, R * 0.05f * hic, fill)
            fill.alpha = 255
        }
        // the big glossy baby eye (same as his small self): dark, amber glow below, sparkles; blinks once
        val ex = fx + dir * R * 0.06f; val ey = fy - R * 0.3f
        val er = R * 0.3f
        val blink = 1f - bump((k - 0.3f) / 0.08f)
        val ry = er * 1.12f * blink; val rx = er * 0.95f
        if (ry < er * 0.12f) {
            stroke.strokeWidth = 8f * s; path.reset(); path.moveTo(ex - rx, ey); path.quadTo(ex, ey + er * 0.3f, ex + rx, ey); c.drawPath(path, stroke); stroke.strokeWidth = 6f * s
        } else {
            val lx = sin(t * 1.4f) * er * 0.12f + dir * er * 0.08f
            fill.color = DragonRenderer.EYE_DARK; r.set(ex - rx + lx, ey - ry, ex + rx + lx, ey + ry); c.drawOval(r, fill)
            fill.color = DragonRenderer.EYE_IRIS; r.set(ex - rx * 0.78f + lx, ey + ry * 0.02f, ex + rx * 0.78f + lx, ey + ry * 0.94f); c.drawOval(r, fill)
            fill.color = DragonRenderer.EYE_GLOW; r.set(ex - rx * 0.5f + lx, ey + ry * 0.45f, ex + rx * 0.5f + lx, ey + ry * 0.9f); c.drawOval(r, fill)
            fill.color = Color.WHITE
            c.drawCircle(ex + rx * 0.3f + lx, ey - ry * 0.36f, er * 0.2f, fill)
            c.drawCircle(ex - rx * 0.42f + lx, ey + ry * 0.36f, er * 0.1f, fill)
            r.set(ex - rx + lx, ey - ry, ex + rx + lx, ey + ry); c.drawOval(r, stroke)
        }
        // a small soft brow high above the eye (it tilts a little fiercer on the roar)
        stroke.strokeWidth = 7f * s; stroke.color = DragonRenderer.INK
        path.reset(); path.moveTo(ex - er * 0.55f, ey - er * 1.55f + dir * er * 0.2f * roar); path.quadTo(ex, ey - er * 1.8f, ex + er * 0.55f, ey - er * 1.55f - dir * er * 0.2f * roar)
        c.drawPath(path, stroke)
        stroke.strokeWidth = 6f * s
        fill.alpha = 255; stroke.alpha = 255
    }
}
