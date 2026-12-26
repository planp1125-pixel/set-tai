package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * v11.0 firefly lights for friend-visit gifts (any character can send them):
 *  [swarm] fireflies drift and blink all over the screen;
 *  [heart] the firefly proposal: they wander in from everywhere, gather into a big glowing heart that pulses, then
 *  drift away. A pure overlay with only a light dusk wash so the lights read; procedural, hash-based, no RNG.
 */
object FireflyFx {
    private val GLOW = Color.rgb(0xD8, 0xFF, 0x5A)
    private val CORE = Color.rgb(0xFF, 0xFF, 0xD0)
    private val WARM = Color.rgb(0xFF, 0xD2, 0x4A)

    private fun ss(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
    private fun hs(i: Int): Float { var x = i * 374761393 + 668265263; x = (x xor (x ushr 13)) * 1274126177; return ((x xor (x ushr 16)) and 0xFFFF) / 65535f }

    /** One firefly: a soft halo, a glow and a bright core; [b] = brightness 0..1. */
    private fun bug(c: Canvas, x: Float, y: Float, b: Float, s: Float, fill: Paint, warm: Boolean = false) {
        if (b <= 0.01f) return
        fill.shader = null
        fill.color = if (warm) WARM else GLOW
        fill.alpha = (50 * b).toInt(); c.drawCircle(x, y, 11f * s, fill)
        fill.alpha = (120 * b).toInt(); c.drawCircle(x, y, 5.5f * s, fill)
        fill.color = CORE; fill.alpha = (255 * b).toInt(); c.drawCircle(x, y, 2.4f * s, fill)
        fill.alpha = 255
    }

    private fun dusk(c: Canvas, w: Float, h: Float, a: Float, fill: Paint) {
        fill.shader = null; fill.color = Color.rgb(0x0C, 0x14, 0x30); fill.alpha = (85 * a).toInt(); c.drawRect(0f, 0f, w, h, fill); fill.alpha = 255
    }

    /** Where firefly [i] wanders at time [t] (screen px): slow looping paths over the whole screen. */
    private fun wander(i: Int, t: Float, w: Float, h: Float, out: FloatArray) {
        val ax = 0.18f + 0.22f * hs(i + 1); val ay = 0.14f + 0.2f * hs(i + 2)
        val fx = 0.21f + 0.25f * hs(i + 3); val fy = 0.17f + 0.23f * hs(i + 4)
        out[0] = w * (0.5f + (hs(i + 5) - 0.5f) * 0.6f + ax * sin(t * fx + 6.28f * hs(i + 6)))
        out[1] = h * (0.5f + (hs(i + 7) - 0.5f) * 0.7f + ay * sin(t * fy + 6.28f * hs(i + 8)))
    }
    private val p0 = FloatArray(2)

    /** Fireflies drifting and blinking all over the screen; [k] 0..1 over the reveal. */
    fun swarm(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float, fill: Paint) {
        val env = ss(0f, 0.12f, k) * (1f - ss(0.85f, 1f, k))
        if (env <= 0.01f) return
        dusk(c, w, h, env, fill)
        for (i in 0 until 46) {
            wander(i, t + 40f * hs(i + 9), w, h, p0)
            val blink = 0.35f + 0.65f * (0.5f + 0.5f * sin(t * (2.2f + 2f * hs(i + 10)) + 6.28f * hs(i + 11)))
            val born = ss(hs(i + 12) * 0.25f, hs(i + 12) * 0.25f + 0.1f, k)
            bug(c, p0[0], p0[1], env * blink * born, s * (0.75f + 0.5f * hs(i + 13)), fill, warm = i % 5 == 0)
        }
    }

    /** The firefly proposal heart, centred at ([cx], [cy]) with half-width [size]. */
    fun heart(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float, fill: Paint, cx: Float = w / 2f, cy: Float = h * 0.36f,
              size: Float = min(w, h) * 0.42f) =
        heartOf(c, w, h, k, t, s, fill, cx, cy, size, GLOW, CORE, WARM, duskA = 85, n = 60, outline = 44, swarm = 0f)

    // v10.113 Minmini's night-light heart: her red lights, a deep night-light dark, a full swarm first.
    private val NIGHT_GLOW = Color.rgb(0xFF, 0x3B, 0x30)
    private val NIGHT_CORE = Color.rgb(0xFF, 0xD6, 0xC8)
    private val NIGHT_WARM = Color.rgb(0xFF, 0x6E, 0x8A)

    /**
     * v10.113 Minmini's night-light heart (her proposal, and her "night-light heart" power): the screen goes to a soft
     * night-light dark, a big swarm of her red fireflies drifts all over it, then they fly together into a large
     * glowing heart that beats softly, and at the end they scatter like sparks. [k] 0..1 over the whole show.
     */
    fun nightHeart(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float, fill: Paint, cx: Float = w / 2f, cy: Float = h * 0.4f,
                   size: Float = min(w, h) * 0.37f) =
        heartOf(c, w, h, k, t, s, fill, cx, cy, size, NIGHT_GLOW, NIGHT_CORE, NIGHT_WARM, duskA = 175, n = 96, outline = 60, swarm = 0.22f)

    /**
     * The shared heart show. [swarm] = how long (share of [k]) the lights only wander before they gather (0 = gather at once);
     * [outline] of the [n] lights trace the heart, the rest fill it.
     */
    private fun heartOf(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float, fill: Paint, cx: Float, cy: Float, size: Float,
                        glowC: Int, coreC: Int, warmC: Int, duskA: Int, n: Int, outline: Int, swarm: Float) {
        val env = ss(0f, 0.08f, k) * (1f - ss(0.9f, 1f, k))
        if (env <= 0.01f) return
        fill.shader = null; fill.color = Color.rgb(0x0C, 0x14, 0x30); fill.alpha = (duskA * env).toInt(); c.drawRect(0f, 0f, w, h, fill); fill.alpha = 255
        val g0 = 0.12f + swarm; val span = 0.3f
        val gather = ss(g0, g0 + span, k)          // fly from wandering into the heart
        val formed = g0 + span
        val leave = ss(0.82f, 0.96f, k)            // and drift off again at the end
        val pulse = 1f + 0.05f * sin(t * 4f) * ss(formed, formed + 0.08f, k)
        val glow = ss(formed - 0.02f, formed + 0.13f, k) * (1f - leave) * env
        if (glow > 0.01f) {   // a soft glow inside the heart once it has formed
            fill.shader = null; fill.color = warmC
            for (r in 0 until 3) {
                fill.alpha = ((if (duskA > 120) 70 else 40) * glow).toInt()
                VisitHeart.fill(c, cx, cy + size * 0.06f, size * (0.55f - r * 0.12f) * pulse, fill)
            }
            fill.alpha = 255
        }
        for (i in 0 until n) {
            val inner = i >= outline
            val th = if (inner) 6.283f * hs(i + 30) else i * (2f * PI.toFloat() / outline)
            val rr = if (inner) 0.25f + 0.55f * hs(i + 31) else 1f
            val hx = 16f * sin(th) * sin(th) * sin(th)
            val hy = -(13f * cos(th) - 5f * cos(2f * th) - 2f * cos(3f * th) - cos(4f * th))
            val tx = cx + hx / 17f * size * rr * pulse + 1.5f * s * sin(t * 3f + i)
            val ty = cy + hy / 17f * size * rr * pulse + 1.5f * s * cos(t * 2.6f + i)
            wander(i, t + 40f * hs(i + 9), w, h, p0)
            val g = ss(hs(i + 14) * 0.3f, 0.7f + hs(i + 14) * 0.3f, gather)   // each one arrives at its own moment
            var x = p0[0] + (tx - p0[0]) * g; var y = p0[1] + (ty - p0[1]) * g
            if (leave > 0f) { x += (hs(i + 15) - 0.5f) * w * 0.5f * leave; y -= h * 0.25f * leave * (0.5f + hs(i + 16)) }
            val born = if (swarm > 0f) ss(hs(i + 12) * swarm * 0.6f, hs(i + 12) * swarm * 0.6f + 0.08f, k) else 1f
            val twinkle = if (g > 0.98f) 0.8f + 0.2f * sin(t * 5f + i) else 0.4f + 0.6f * (0.5f + 0.5f * sin(t * 3f + i * 1.7f))
            bugOf(c, x, y, env * born * twinkle * (1f - leave * 0.7f), s * (if (inner) 1.0f else 1.3f), fill, if (inner) warmC else glowC, coreC)
        }
    }

    private fun bugOf(c: Canvas, x: Float, y: Float, b: Float, s: Float, fill: Paint, glowC: Int, coreC: Int) {
        if (b <= 0.01f) return
        fill.shader = null
        fill.color = glowC
        fill.alpha = (50 * b).toInt(); c.drawCircle(x, y, 11f * s, fill)
        fill.alpha = (120 * b).toInt(); c.drawCircle(x, y, 5.5f * s, fill)
        fill.color = coreC; fill.alpha = (255 * b).toInt(); c.drawCircle(x, y, 2.4f * s, fill)
        fill.alpha = 255
    }
}

/** A filled heart shape (shared by the firefly heart's glow). */
internal object VisitHeart {
    private val path = android.graphics.Path()
    fun fill(c: Canvas, cx: Float, cy: Float, size: Float, p: Paint) {
        path.reset()
        path.moveTo(cx, cy + size * 0.85f)
        path.cubicTo(cx - size * 1.3f, cy - size * 0.05f, cx - size * 0.75f, cy - size * 1.05f, cx, cy - size * 0.45f)
        path.cubicTo(cx + size * 0.75f, cy - size * 1.05f, cx + size * 1.3f, cy - size * 0.05f, cx, cy + size * 0.85f)
        path.close(); c.drawPath(path, p)
    }
}
