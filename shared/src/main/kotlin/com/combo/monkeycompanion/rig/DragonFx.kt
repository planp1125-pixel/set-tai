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
 *  - [fireBreath]: a big inhale, then a soft cartoon flame (round puffs: red-orange outside, orange, a yellow core)
 *    rolls right across the screen, the screen glows warm, sparks fly, and a little smoke drifts up at the end;
 *  - [giantFace]: he "grows big": his huge face (the same glossy-eyed baby face, front on) rises from the bottom of
 *    the screen, looks around, blinks, ROARS with smoke from both nostrils, hiccups a tiny flame and sinks back.
 * Pure functions of time, no RNG, no allocation (the paints and paths are ScreenFx's).
 */
object DragonFx {
    const val FIRE = "firebreath"
    const val GIANT = "dragon_giant"

    private fun smooth(k: Float): Float { val c = k.coerceIn(0f, 1f); return c * c * (3f - 2f * c) }
    private fun bump(k: Float) = if (k <= 0f || k >= 1f) 0f else sin(PI.toFloat() * k)

    val FLAME_OUT = Color.rgb(0xFF, 0x5E, 0x2A)
    val FLAME_MID = Color.rgb(0xFF, 0x9E, 0x24)
    val FLAME_CORE = Color.rgb(0xFF, 0xE9, 0x7A)
    private val SMOKE = Color.rgb(0x9A, 0x94, 0x90)

    fun fireBreath(c: Canvas, w: Float, h: Float, k: Float, t: Float, ex: Float, ey: Float, facing: Int, s: Float,
                   fill: Paint, stroke: Paint, path: Path) {
        val blow = if (k > 0.32f) 1f - smooth((k - 0.88f) / 0.12f) else 0f
        if (blow > 0.01f) {
            fill.color = Color.rgb(0xFF, 0x7A, 0x2A); fill.alpha = (40 * blow).toInt()
            c.drawRect(0f, 0f, w, h, fill)
            val reach = (w + 120f * s) * smooth((k - 0.32f) / 0.22f)
            val mx = ex + facing * 16f * s; val my = ey + 18f * s
            val n = 26
            // three passes so every core sits on top of every outer puff: a soft, layered cartoon flame
            for (layer in 0..2) {
                fill.color = when (layer) { 0 -> FLAME_OUT; 1 -> FLAME_MID; else -> FLAME_CORE }
                for (i in 0 until n) {
                    val f = i / (n - 1f)
                    if (layer == 2 && f > 0.75f) continue
                    val along = reach * f
                    val spread = 10f * s + reach * 0.13f * f
                    val wob = sin(t * 11f + i * 1.3f) * spread * 0.35f
                    val rad = spread * (when (layer) { 0 -> 1f; 1 -> 0.68f; else -> 0.38f }) * (0.85f + 0.15f * sin(t * 23f + i * 2.1f))
                    val x = mx + facing * along; val y = my + wob - reach * 0.04f * f * f
                    fill.alpha = ((if (layer == 0) 215 else 245) * blow * (1f - 0.5f * smooth((f - 0.75f) / 0.25f))).toInt()
                    c.drawCircle(x, y, rad, fill)
                }
            }
            // little flame tongues licking up off the top, and sparks flying ahead
            for (i in 0 until 7) {
                val f = (t * 1.6f + i / 7f) % 1f
                val base = 0.15f + 0.75f * (i / 7f)
                val x = mx + facing * reach * base; val spread = 10f * s + reach * 0.13f * base
                val y = my - spread * (0.7f + 0.9f * f)
                fill.color = FLAME_MID; fill.alpha = (230 * blow * (1f - f)).toInt()
                c.drawCircle(x + facing * 10f * s * f, y, spread * 0.28f * (1f - 0.6f * f), fill)
            }
            fill.color = FLAME_CORE
            for (i in 0 until 14) {
                val f = (t * 1.3f + i / 14f) % 1f
                val x = mx + facing * reach * (0.2f + 0.8f * f)
                val y = my - reach * 0.2f * f * (0.4f + 0.6f * abs(sin(i * 1.7f))) + (i % 3 - 1) * 12f * s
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
        val inK = smooth((k - 0.05f) / 0.18f) * (1f - smooth((k - 0.84f) / 0.12f))
        if (inK <= 0.01f) return
        val R = min(w * 0.5f, h * 0.36f)
        val roar = bump((k - 0.42f) / 0.26f)
        val shake = 6f * s * roar * sin(t * 60f)
        val fx = w / 2f + shake
        val fy = h + R * 1.1f - R * 1.95f * inK + shake * 0.6f + 6f * s * sin(t * 2f)
        if (roar > 0.01f) { fill.color = Color.rgb(0xFF, 0x70, 0x20); fill.alpha = (36 * roar).toInt(); c.drawRect(0f, 0f, w, h, fill) }
        val ink = DragonRenderer.INK
        stroke.color = ink; stroke.alpha = 255; stroke.strokeWidth = 6f * s
        for (side in intArrayOf(-1, 1)) {
            val x = side.toFloat()
            // webbed ear fin
            path.reset()
            path.moveTo(fx + x * R * 0.86f, fy - R * 0.4f)
            path.quadTo(fx + x * R * 1.2f, fy - R * 0.62f, fx + x * R * 1.36f, fy - R * 0.58f)
            path.quadTo(fx + x * R * 1.22f, fy - R * 0.4f, fx + x * R * 1.3f, fy - R * 0.26f)
            path.quadTo(fx + x * R * 1.12f, fy - R * 0.16f, fx + x * R * 1.2f, fy)
            path.quadTo(fx + x * R * 1.0f, fy + R * 0.02f, fx + x * R * 0.86f, fy + R * 0.06f)
            path.close()
            fill.color = DragonRenderer.WING_SKIN_DARK; fill.alpha = 255; c.drawPath(path, fill); c.drawPath(path, stroke)
            // curved horn with a cream tip
            path.reset()
            path.moveTo(fx + x * R * 0.26f, fy - R * 0.86f)
            path.cubicTo(fx + x * R * 0.28f, fy - R * 1.22f, fx + x * R * 0.44f, fy - R * 1.42f, fx + x * R * 0.7f, fy - R * 1.48f)
            path.cubicTo(fx + x * R * 0.58f, fy - R * 1.3f, fx + x * R * 0.56f, fy - R * 1.05f, fx + x * R * 0.6f, fy - R * 0.78f)
            path.close()
            fill.color = DragonRenderer.HORN; c.drawPath(path, fill)
            fill.color = DragonRenderer.HORN_TIP; c.drawCircle(fx + x * R * 0.64f, fy - R * 1.43f, R * 0.06f, fill)
            c.drawPath(path, stroke)
        }
        // three soft head spikes
        for ((i, sx) in floatArrayOf(-0.16f, 0f, 0.16f).withIndex()) {
            val hgt = if (i == 1) 0.3f else 0.2f
            path.reset(); path.moveTo(fx + (sx - 0.1f) * R, fy - R * 0.94f); path.quadTo(fx + (sx - 0.02f) * R, fy - R * (0.94f + hgt), fx + (sx + 0.02f) * R, fy - R * (0.94f + hgt))
            path.quadTo(fx + (sx + 0.1f) * R, fy - R * 0.96f, fx + (sx + 0.1f) * R, fy - R * 0.92f); path.close()
            fill.color = DragonRenderer.SPIKE; c.drawPath(path, fill); c.drawPath(path, stroke)
        }
        // the big round head, lighter towards the top left
        fill.color = DragonRenderer.SCALE; c.drawCircle(fx, fy, R, fill)
        fill.color = DragonRenderer.SCALE_LIGHT; fill.alpha = 90; c.drawCircle(fx - R * 0.25f, fy - R * 0.35f, R * 0.55f, fill); fill.alpha = 255
        c.drawCircle(fx, fy, R, stroke)
        // blush
        fill.color = DragonRenderer.CHEEK; fill.alpha = 150
        for (side in intArrayOf(-1, 1)) { r.set(fx + side * R * 0.62f - R * 0.17f, fy + R * 0.12f, fx + side * R * 0.62f + R * 0.17f, fy + R * 0.27f); c.drawOval(r, fill) }
        fill.alpha = 255
        // two huge glossy eyes (they squint shut on the blink, widen on the roar)
        val blink = 1f - bump((k - 0.3f) / 0.08f)
        val look = sin(t * 1.4f) * R * 0.04f
        for (side in intArrayOf(-1, 1)) {
            val ex = fx + side * R * 0.4f + look; val ey = fy - R * 0.22f
            val rx = R * 0.27f * (1f + 0.06f * roar); val ry = R * 0.32f * blink * (1f + 0.06f * roar)
            if (ry < R * 0.04f) {
                stroke.strokeWidth = 8f * s; path.reset(); path.moveTo(ex - rx, ey); path.quadTo(ex, ey + R * 0.08f, ex + rx, ey); c.drawPath(path, stroke); stroke.strokeWidth = 6f * s
                continue
            }
            fill.color = DragonRenderer.EYE_DARK; r.set(ex - rx, ey - ry, ex + rx, ey + ry); c.drawOval(r, fill)
            fill.color = DragonRenderer.EYE_IRIS; r.set(ex - rx * 0.78f, ey + ry * 0.02f, ex + rx * 0.78f, ey + ry * 0.94f); c.drawOval(r, fill)
            fill.color = DragonRenderer.EYE_GLOW; r.set(ex - rx * 0.5f, ey + ry * 0.45f, ex + rx * 0.5f, ey + ry * 0.9f); c.drawOval(r, fill)
            fill.color = Color.WHITE
            c.drawCircle(ex + rx * 0.3f, ey - ry * 0.36f, R * 0.075f, fill)
            c.drawCircle(ex - rx * 0.42f, ey + ry * 0.36f, R * 0.035f, fill)
            r.set(ex - rx, ey - ry, ex + rx, ey + ry); c.drawOval(r, stroke)
            // small soft brow (a little fiercer on the roar)
            stroke.strokeWidth = 7f * s
            path.reset(); path.moveTo(ex - rx * 0.6f, ey - R * 0.44f + side * R * 0.05f * roar)
            path.quadTo(ex, ey - R * 0.52f, ex + rx * 0.6f, ey - R * 0.44f - side * R * 0.05f * roar); c.drawPath(path, stroke)
            stroke.strokeWidth = 6f * s
        }
        // soft muzzle with comma nostrils
        val my = fy + R * 0.36f
        fill.color = DragonRenderer.MUZZLE; r.set(fx - R * 0.46f, my - R * 0.24f, fx + R * 0.46f, my + R * 0.3f + R * 0.12f * roar); c.drawOval(r, fill)
        stroke.color = DragonRenderer.SCALE_DARK; stroke.strokeWidth = 7f * s
        for (side in intArrayOf(-1, 1)) {
            path.reset(); path.moveTo(fx + side * R * 0.1f, my - R * 0.12f); path.quadTo(fx + side * R * 0.18f, my - R * 0.1f, fx + side * R * 0.17f, my - R * 0.03f); c.drawPath(path, stroke)
        }
        stroke.color = ink; stroke.strokeWidth = 6f * s
        // mouth: a sweet smile with one tiny fang, or a big round roar with fangs and a pink tongue
        if (roar > 0.05f) {
            r.set(fx - R * 0.26f, my + R * 0.04f, fx + R * 0.26f, my + R * 0.06f + R * 0.34f * roar)
            val tt = r.top; val tb = r.bottom
            fill.color = Color.rgb(0x7A, 0x1E, 0x2C); c.drawOval(r, fill)
            fill.color = Color.rgb(0xFF, 0x86, 0x9A)
            r.set(fx - R * 0.15f, tb - (tb - tt) * 0.42f, fx + R * 0.15f, tb - 2f * s); c.drawOval(r, fill)
            r.set(fx - R * 0.26f, tt, fx + R * 0.26f, tb); c.drawOval(r, stroke)
            fill.color = Color.WHITE
            for (f in floatArrayOf(-0.13f, 0.13f)) {
                path.reset(); path.moveTo(fx + R * f - R * 0.04f, tt + 3f * s); path.lineTo(fx + R * f, tt + R * 0.1f); path.lineTo(fx + R * f + R * 0.04f, tt + 3f * s); path.close()
                c.drawPath(path, fill)
            }
        } else {
            path.reset(); path.moveTo(fx - R * 0.2f, my + R * 0.1f); path.quadTo(fx, my + R * 0.2f, fx + R * 0.2f, my + R * 0.1f); c.drawPath(path, stroke)
            fill.color = Color.WHITE
            path.reset(); path.moveTo(fx + R * 0.06f, my + R * 0.145f); path.lineTo(fx + R * 0.09f, my + R * 0.23f); path.lineTo(fx + R * 0.13f, my + R * 0.13f); path.close()
            c.drawPath(path, fill)
        }
        // smoke puffs from both nostrils on the roar and after it
        val puff = roar + bump((k - 0.7f) / 0.12f)
        if (puff > 0.02f) {
            fill.color = Color.rgb(0xC0, 0xBA, 0xB6)
            for (side in intArrayOf(-1, 1)) for (i in 0 until 4) {
                val f = (t * 0.9f + i / 4f) % 1f
                fill.alpha = (150 * min(1f, puff) * (1f - f)).toInt()
                c.drawCircle(fx + side * R * (0.16f + 0.4f * f), my - R * (0.1f + 0.55f * f), R * (0.05f + 0.1f * f), fill)
            }
            fill.alpha = 255
        }
        // the hiccup: a tiny flame popping out of the smile after the roar
        val hic = bump((k - 0.72f) / 0.08f)
        if (hic > 0.02f) {
            fill.color = FLAME_MID; fill.alpha = (255 * hic).toInt()
            c.drawCircle(fx, my + R * 0.24f, R * 0.09f * hic, fill)
            fill.color = FLAME_CORE; c.drawCircle(fx, my + R * 0.24f, R * 0.045f * hic, fill)
            fill.alpha = 255
        }
        fill.alpha = 255; stroke.alpha = 255
    }
}
