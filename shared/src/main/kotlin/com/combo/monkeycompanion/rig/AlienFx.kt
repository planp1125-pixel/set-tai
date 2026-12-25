package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * v10.107 Zorp's full-screen UFO effects:
 *  - [tractorBeam] (power "tractor_beam" & shared friend gift "ufo_beam"): glowing cyan-green conical beam shining
 *    straight down with pulsing energy rings, sparkles, and three floating objects (pizza slice, red heart, rubber
 *    duck) lifted up and gently released.
 *  - [disco] (power "ufo_disco"): sweeping neon pink/cyan/yellow/lime party beams and twinkling stars, richer in
 *    dark mode.
 * Procedural, deterministic, zero-size safe, no RNG.
 */
object AlienFx {
    const val BEAM = "tractor_beam"
    const val DISCO = "ufo_disco"

    private val CYAN = Color.rgb(0x4C, 0xF0, 0xFF)
    private val MINT = Color.rgb(0x52, 0xFF, 0xA8)
    private val PINK = Color.rgb(0xFF, 0x5C, 0xB8)
    private val GOLD = Color.rgb(0xFF, 0xDF, 0x4A)
    private val RED = Color.rgb(0xFF, 0x42, 0x5A)
    private val CRUST = Color.rgb(0xD9, 0x8A, 0x36)
    private val CHEESE = Color.rgb(0xFF, 0xD2, 0x4C)
    private val PEPP = Color.rgb(0xD8, 0x34, 0x34)
    private val DUCK = Color.rgb(0xFF, 0xD8, 0x36)
    private val BEAK = Color.rgb(0xFF, 0x8A, 0x1E)
    private val INK = Color.rgb(0x1E, 0x22, 0x30)

    private fun ss(e0: Float, e1: Float, x: Float): Float {
        val q = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return q * q * (3f - 2f * q)
    }

    private fun hs(i: Int): Float {
        var x = i * 374761393 + 668265263
        x = (x xor (x ushr 13)) * 1274126177
        return ((x xor (x ushr 16)) and 0xFFFF) / 65535f
    }

    /**
     * Glowing conical tractor beam from ([beamX], [beamTop]) down to [beamBot] lifting a pizza slice, red heart,
     * and rubber ducky. Works both as Zorp's own power and as the shared "🛸 UFO beam" friend gift.
     */
    fun tractorBeam(
        c: Canvas, w: Float, h: Float, k: Float, t: Float,
        cx: Float, cy: Float, s: Float, dark: Boolean,
        fill: Paint, stroke: Paint, path: Path, r: RectF,
        drawTopSaucer: Boolean = false,
    ) {
        if (w < 4f || h < 4f) return
        val env = ss(0f, 0.14f, k) * (1f - ss(0.86f, 1f, k))
        if (env <= 0.005f) return
        fill.shader = null; stroke.shader = null

        val bx = cx.coerceIn(w * 0.18f, w * 0.82f)
        // Beam starts right below the saucer belly so the UFO always sits cleanly at the top above the cone.
        val topY = if (drawTopSaucer) h * 0.19f else (cy - 14f * s).coerceIn(h * 0.08f, h * 0.65f)
        val botY = (topY + min(h * 0.74f, maxOf(h * 0.42f, h - topY - 18f * s))).coerceAtMost(h - 8f * s)
        val span = (botY - topY).coerceAtLeast(40f * s)
        val topHalf = 22f * s
        val botHalf = min(w * 0.34f, 118f * s) * (0.3f + 0.7f * ss(0f, 0.22f, k))

        // Subtle space-dimming backdrop (stronger in dark mode so the glow pops)
        fill.color = Color.rgb(0x0A, 0x16, 0x26)
        fill.alpha = ((if (dark) 90 else 44) * env).toInt()
        c.drawRect(0f, 0f, w, h, fill)

        // Layered translucent cyan-mint tractor beam cone
        for (layer in 0 until 3) {
            val f = 1f - layer * 0.26f
            path.reset()
            path.moveTo(bx - topHalf * f, topY)
            path.lineTo(bx + topHalf * f, topY)
            path.lineTo(bx + botHalf * f, botY)
            path.lineTo(bx - botHalf * f, botY)
            path.close()
            fill.color = if (layer == 0) CYAN else MINT
            fill.alpha = ((if (dark) 62 else 46) * env).toInt()
            c.drawPath(path, fill)
        }

        // Glowing ground pool oval + rising tractor-energy rings
        r.set(bx - botHalf, botY - 14f * s, bx + botHalf, botY + 14f * s)
        fill.color = MINT; fill.alpha = (75 * env).toInt(); c.drawOval(r, fill)
        stroke.color = CYAN; stroke.strokeWidth = 2.2f * s; stroke.alpha = (210 * env).toInt(); c.drawOval(r, stroke)

        for (i in 0 until 4) {
            val ph = (1f - ((t * 0.85f + i * 0.25f) % 1f))
            val ry = topY + span * ph
            val rw = topHalf + (botHalf - topHalf) * ph
            r.set(bx - rw * 0.92f, ry - 7f * s, bx + rw * 0.92f, ry + 7f * s)
            stroke.color = if (i % 2 == 0) MINT else CYAN
            stroke.strokeWidth = 1.8f * s
            stroke.alpha = (165 * env * sin(ph * PI.toFloat())).toInt().coerceIn(0, 255)
            c.drawOval(r, stroke)
        }

        // Lift curve: objects rise from the bottom toward the saucer, hover playfully, then settle back down
        val lift = ss(0.10f, 0.56f, k) * (1f - 0.55f * ss(0.72f, 0.96f, k))
        val objA = (255 * env).toInt()

        // 1. Pepperoni pizza slice (left-mid of beam)
        val pY = botY - span * (0.18f + 0.50f * lift) + 5f * s * sin(t * 4.5f)
        val pX = bx - botHalf * 0.34f * (1f - 0.45f * lift) + 4f * s * cos(t * 3.1f)
        drawPizza(c, pX, pY, 17f * s, -18f + 14f * sin(t * 3.6f), objA, fill, stroke, path)

        // 2. Glossy red heart (upper-right of beam)
        val hY = botY - span * (0.30f + 0.48f * lift) + 4f * s * sin(t * 5.2f + 1.4f)
        val hX = bx + botHalf * 0.26f * (1f - 0.45f * lift) + 3f * s * sin(t * 2.8f)
        drawHeart(c, hX, hY, 13f * s, 10f * sin(t * 4f + 0.8f), objA, fill, stroke, path)

        // 3. Cute yellow rubber ducky (lower-right of beam)
        val dY = botY - span * (0.12f + 0.42f * lift) + 5f * s * sin(t * 4.0f + 2.5f)
        val dX = bx + botHalf * 0.22f * (1f - 0.35f * lift) - 4f * s * cos(t * 2.7f)
        drawDuck(c, dX, dY, 15f * s, 9f * sin(t * 3.2f + 1f), objA, fill, stroke, r)

        // Sparkles rising inside and around the beam
        for (i in 0 until 14) {
            val ph = 1f - ((t * (0.55f + 0.25f * hs(i)) + hs(i + 17)) % 1f)
            val sy = topY + span * ph
            val spread = topHalf + (botHalf - topHalf) * ph + 16f * s
            val sx = bx + (hs(i + 31) - 0.5f) * 2f * spread
            val tw = 0.45f + 0.55f * sin(t * 9f + i * 2.1f)
            fill.color = if (i % 3 == 0) GOLD else Color.WHITE
            fill.alpha = (230 * env * tw).toInt()
            drawStar(c, sx, sy, (2.5f + 2.5f * hs(i + 7)) * s, fill, r)
        }

        // Optional mini hovering UFO sitting cleanly at the top above the beam when sent as a shared gift
        if (drawTopSaucer) drawMiniSaucer(c, bx, topY - 8f * s, 1.05f * s, t, env, fill, stroke, r)

        fill.alpha = 255; stroke.alpha = 255
    }

    /** Full-screen neon saucer disco beams + twinkling galaxy stars. */
    fun disco(
        c: Canvas, w: Float, h: Float, k: Float, t: Float,
        cx: Float, cy: Float, s: Float, dark: Boolean,
        fill: Paint, stroke: Paint, path: Path,
    ) {
        if (w < 4f || h < 4f) return
        val env = ss(0f, 0.14f, k) * (1f - ss(0.84f, 1f, k))
        if (env <= 0.005f) return
        fill.shader = null; stroke.shader = null

        fill.color = Color.rgb(0x12, 0x0C, 0x28)
        fill.alpha = ((if (dark) 115 else 65) * env).toInt()
        c.drawRect(0f, 0f, w, h, fill)

        val ox = cx.coerceIn(w * 0.12f, w * 0.88f)
        val oy = (cy - 42f * s).coerceIn(h * 0.12f, h * 0.88f)
        val reach = (w + h) * 0.9f
        val cols = intArrayOf(PINK, CYAN, GOLD, MINT)
        for (i in 0 until 8) {
            val baseAng = i * (PI.toFloat() * 2f / 8f) + t * (if (i % 2 == 0) 1.4f else -1.1f)
            val halfSpread = 0.11f
            path.reset()
            path.moveTo(ox, oy)
            path.lineTo(ox + cos(baseAng - halfSpread) * reach, oy + sin(baseAng - halfSpread) * reach)
            path.lineTo(ox + cos(baseAng + halfSpread) * reach, oy + sin(baseAng + halfSpread) * reach)
            path.close()
            fill.color = cols[i % cols.size]
            fill.alpha = ((if (dark) 78 else 54) * env).toInt()
            c.drawPath(path, fill)
        }

        // Twinkling disco stars across the screen
        val r = RectF()
        for (i in 0 until 20) {
            val sx = w * (0.06f + 0.88f * hs(i * 3 + 1))
            val sy = h * (0.08f + 0.84f * hs(i * 3 + 2))
            val tw = 0.35f + 0.65f * sin(t * 10f + i * 1.9f)
            fill.color = cols[i % cols.size]
            fill.alpha = (235 * env * tw).toInt()
            drawStar(c, sx, sy, (3.2f + 3.8f * hs(i + 11)) * s, fill, r)
        }
        fill.alpha = 255; stroke.alpha = 255
    }

    private fun drawMiniSaucer(c: Canvas, x: Float, y: Float, s: Float, t: Float, env: Float, fill: Paint, stroke: Paint, r: RectF) {
        val a = (255 * env).toInt()
        c.save(); c.translate(x, y); c.rotate(5f * sin(t * 3.5f))
        // Glass dome
        r.set(-22f * s, -30f * s, 22f * s, 4f * s)
        fill.color = Color.argb((130 * env).toInt(), 0xB8, 0xF4, 0xFF); c.drawArc(r, 180f, 180f, true, fill)
        stroke.color = Color.argb(a, 0x1E, 0x22, 0x30); stroke.strokeWidth = 2.4f * s; c.drawArc(r, 180f, 180f, false, stroke)
        // Little 3-eyed green head peeking inside
        fill.color = Color.argb(a, 0x7E, 0xDC, 0x4E); c.drawCircle(0f, -10f * s, 11f * s, fill)
        fill.color = Color.argb(a, 0x1E, 0x22, 0x30)
        c.drawCircle(-4.5f * s, -10f * s, 2.2f * s, fill); c.drawCircle(4.5f * s, -10f * s, 2.2f * s, fill); c.drawCircle(0f, -15f * s, 1.8f * s, fill)
        // Saucer body
        r.set(-42f * s, -8f * s, 42f * s, 14f * s)
        fill.color = Color.argb(a, 0xB8, 0xCA, 0xDC); c.drawOval(r, fill); c.drawOval(r, stroke)
        val lights = intArrayOf(PINK, CYAN, GOLD, MINT, PINK)
        val spin = (t * 6f).toInt()
        for (i in 0 until 5) {
            val lx = (-28f + i * 14f) * s; val ly = (2f + 2.5f * sin(i * 0.8f)) * s
            fill.color = lights[(i + spin) % lights.size]; fill.alpha = a
            c.drawCircle(lx, ly, 3.8f * s, fill)
        }
        c.restore()
    }

    private fun drawPizza(c: Canvas, x: Float, y: Float, sz: Float, rot: Float, a: Int, fill: Paint, stroke: Paint, path: Path) {
        c.save(); c.translate(x, y); c.rotate(rot)
        path.reset(); path.moveTo(0f, sz); path.lineTo(-sz * 0.72f, -sz * 0.62f); path.lineTo(sz * 0.72f, -sz * 0.62f); path.close()
        fill.color = CHEESE; fill.alpha = a; c.drawPath(path, fill)
        stroke.color = CRUST; stroke.strokeWidth = sz * 0.24f; stroke.alpha = a
        c.drawLine(-sz * 0.72f, -sz * 0.62f, sz * 0.72f, -sz * 0.62f, stroke)
        fill.color = PEPP; fill.alpha = a
        c.drawCircle(-sz * 0.2f, -sz * 0.2f, sz * 0.14f, fill)
        c.drawCircle(sz * 0.2f, -sz * 0.12f, sz * 0.14f, fill)
        c.drawCircle(0f, sz * 0.28f, sz * 0.13f, fill)
        stroke.color = INK; stroke.strokeWidth = sz * 0.1f; stroke.alpha = a; c.drawPath(path, stroke)
        c.restore()
    }

    private fun drawHeart(c: Canvas, x: Float, y: Float, sz: Float, rot: Float, a: Int, fill: Paint, stroke: Paint, path: Path) {
        c.save(); c.translate(x, y); c.rotate(rot)
        path.reset()
        path.moveTo(0f, sz * 0.82f)
        path.cubicTo(-sz * 1.05f, sz * 0.15f, -sz * 0.92f, -sz * 0.82f, 0f, -sz * 0.28f)
        path.cubicTo(sz * 0.92f, -sz * 0.82f, sz * 1.05f, sz * 0.15f, 0f, sz * 0.82f)
        path.close()
        fill.color = RED; fill.alpha = a; c.drawPath(path, fill)
        stroke.color = INK; stroke.strokeWidth = sz * 0.12f; stroke.alpha = a; c.drawPath(path, stroke)
        fill.color = Color.WHITE; fill.alpha = (a * 0.65f).toInt(); c.drawCircle(-sz * 0.34f, -sz * 0.28f, sz * 0.15f, fill)
        c.restore()
    }

    private fun drawDuck(c: Canvas, x: Float, y: Float, sz: Float, rot: Float, a: Int, fill: Paint, stroke: Paint, r: RectF) {
        c.save(); c.translate(x, y); c.rotate(rot)
        stroke.color = INK; stroke.strokeWidth = sz * 0.11f; stroke.alpha = a
        // Body
        r.set(-sz * 0.72f, -sz * 0.15f, sz * 0.68f, sz * 0.66f)
        fill.color = DUCK; fill.alpha = a; c.drawOval(r, fill); c.drawOval(r, stroke)
        // Head
        c.drawCircle(-sz * 0.22f, -sz * 0.38f, sz * 0.40f, fill); c.drawCircle(-sz * 0.22f, -sz * 0.38f, sz * 0.40f, stroke)
        // Beak
        r.set(-sz * 0.82f, -sz * 0.46f, -sz * 0.48f, -sz * 0.24f)
        fill.color = BEAK; fill.alpha = a; c.drawOval(r, fill); c.drawOval(r, stroke)
        // Eye
        fill.color = INK; fill.alpha = a; c.drawCircle(-sz * 0.32f, -sz * 0.46f, sz * 0.08f, fill)
        c.restore()
    }

    private fun drawStar(c: Canvas, x: Float, y: Float, rr: Float, fill: Paint, r: RectF) {
        r.set(x - rr * 0.34f, y - rr, x + rr * 0.34f, y + rr); c.drawOval(r, fill)
        r.set(x - rr, y - rr * 0.34f, x + rr, y + rr * 0.34f); c.drawOval(r, fill)
    }
}
