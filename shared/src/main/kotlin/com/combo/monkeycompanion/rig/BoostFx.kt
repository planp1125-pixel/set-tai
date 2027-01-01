package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.combo.monkeycompanion.brain.PowerPhase
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * v10.125 "strong powers": the powers that used to be a small effect next to the body now fill the screen (or carry
 * the character across it), so a friend can't miss them. Drawn by [ScreenFx] in screen pixels, from the power id,
 * its phase and the phase progress [k] only: no state, no Random (hash-based scatter), so the home screen, the
 * friend's visit and Replay all draw the same thing.
 */
object BoostFx {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }
    private val path = Path()
    private val path2 = Path()
    private val r = RectF()

    /** Powers drawn here while they stand still (their single POSE step, or the phases named). */
    private val still = setOf(
        "bubbleshow", "tailsplash", "pearlglow", "kickflip", "boardspin", "letter", "keekee_song", "feather_spin",
        "hattip", "lean", "firering", "whirlwind", "spacewalk", "flagplant", "transform_glitch", "lamp_hop",
        "smoke_swirl", "fall_apart", "head_toss", "petal_shower", "colour_twirl", "glowheart", "lampflash", "angelheal",
        "halospin", "colourshow", "seethrough", "shadowclone",
    )
    /** Powers that travel (their FLY legs carry the body) and keep an effect on the way. */
    private val moving = setOf("grind", "rocket_feet", "nightride", "clumsy_spin")

    fun handles(id: String?, phase: PowerPhase?): Boolean {
        if (id == null || phase == null) return false
        return when (id) {
            in still -> phase == PowerPhase.POSE
            in moving -> true
            "natyashow" -> phase == PowerPhase.CHARGE || phase == PowerPhase.POSE
            "mirrorclones" -> phase == PowerPhase.CLONES
            "confetti" -> phase == PowerPhase.CONFETTI || phase == PowerPhase.POSE
            else -> false
        }
    }

    // ───────────── helpers ─────────────
    private fun ss(a: Float, b: Float, x: Float): Float { val u = ((x - a) / (b - a)).coerceIn(0f, 1f); return u * u * (3f - 2f * u) }
    /** 0 → 1 over [a, a+e], 1 until [b-e], back to 0 at [b]. */
    private fun env(k: Float, a: Float = 0f, b: Float = 1f, e: Float = 0.1f) = ss(a, a + e, k) * (1f - ss(b - e, b, k))
    /** Stable 0..1 scatter for index [i] (no Random: the frame loop must not draw from it). */
    private fun hs(i: Int, salt: Int = 0): Float { val v = sin((i * 127.1f + salt * 311.7f) * 0.0174533f * 57.3f) * 43758.547f; return v - kotlin.math.floor(v) }
    private fun a(v: Float) = (255f * v.coerceIn(0f, 1f)).toInt()
    private fun col(c: Int, alpha: Float): Int = Color.argb(a(alpha), Color.red(c), Color.green(c), Color.blue(c))

    private fun heartPath(p: Path, x: Float, y: Float, size: Float) {
        p.reset()
        p.moveTo(x, y + size * 0.35f)
        p.cubicTo(x - size * 1.1f, y - size * 0.35f, x - size * 0.55f, y - size * 1.05f, x, y - size * 0.45f)
        p.cubicTo(x + size * 0.55f, y - size * 1.05f, x + size * 1.1f, y - size * 0.35f, x, y + size * 0.35f)
        p.close()
    }

    private fun star4(c: Canvas, x: Float, y: Float, rr: Float, color: Int) {
        path.reset()
        path.moveTo(x, y - rr); path.quadTo(x, y, x + rr, y); path.quadTo(x, y, x, y + rr); path.quadTo(x, y, x - rr, y); path.quadTo(x, y, x, y - rr)
        fill.color = color; c.drawPath(path, fill)
    }

    private fun bigWord(c: Canvas, word: String, x: Float, y: Float, size: Float, pop: Float, face: Int, edge: Int) {
        if (pop <= 0.01f) return
        val sc = if (pop < 1f) 0.4f + 0.75f * pop - 0.15f * pop * pop else 1f
        c.save(); c.translate(x, y); c.scale(sc, sc); c.rotate(-6f)
        text.textSize = size
        text.style = Paint.Style.STROKE; text.strokeWidth = size * 0.16f; text.strokeJoin = Paint.Join.ROUND
        text.color = edge; text.alpha = a(min(1f, pop * 2f)); c.drawText(word, 0f, size * 0.35f, text)
        text.style = Paint.Style.FILL; text.color = face; text.alpha = a(min(1f, pop * 2f)); c.drawText(word, 0f, size * 0.35f, text)
        c.restore()
    }

    private fun veil(c: Canvas, w: Float, h: Float, color: Int, alpha: Float) {
        if (alpha <= 0.005f) return
        fill.color = col(color, alpha); c.drawRect(0f, 0f, w, h, fill)
    }

    fun draw(c: Canvas, w: Float, h: Float, id: String, phase: PowerPhase, k: Float, t: Float,
             cx: Float, cy: Float, hx: Float, hy: Float, ex: Float, ey: Float, s: Float, facing: Int, dark: Boolean, words: String) {
        fill.shader = null; stroke.shader = null
        when (id) {
            "bubbleshow" -> fishTank(c, w, h, k, t, s)
            "tailsplash" -> bigSplash(c, w, h, k, t, cx, cy, s)
            "pearlglow" -> moonlightSea(c, w, h, k, t, hx, hy, s)
            "kickflip" -> taDa(c, w, h, k, t, cx, cy, s)
            "boardspin" -> spin360(c, w, h, k, t, cx, cy, s)
            "grind" -> grindRail(c, w, h, phase, k, t, cx, cy, s, facing)
            "letter" -> bigLetter(c, w, h, k, t, hx, hy, s, words)
            "keekee_song" -> songBirds(c, w, h, k, t, cx, cy, ex, ey, s)
            "feather_spin" -> featherTornado(c, w, h, k, t, cx, cy, s)
            "hattip" -> hatBurst(c, w, h, k, t, cx, cy, hx, hy, s)
            "lean" -> jelly(c, w, h, k, t, cx, cy, s)
            "firering" -> fireWheel(c, w, h, k, t, cx, cy, s, facing)
            "whirlwind" -> bigWhirlwind(c, w, h, k, t, cx, cy, s, facing)
            "natyashow" -> stageCurtains(c, w, h, phase, k, t, cx, cy, s)
            "mirrorclones" -> mirrorStage(c, w, h, k, t, cy, s)
            "spacewalk" -> outerSpace(c, w, h, k, t, s)
            "flagplant" -> missionComplete(c, w, h, k, t, cx, cy, s)
            "rocket_feet" -> rocketTrail(c, w, h, phase, k, t, cx, cy, s, facing)
            "transform_glitch" -> partsFly(c, w, h, k, t, cx, cy, s)
            "lamp_hop" -> smokeCloud(c, w, h, k, t, cx, cy, hx, hy, s)
            "smoke_swirl" -> smokeHeart(c, w, h, k, t, s)
            "fall_apart" -> bonesScatter(c, w, h, k, t, cx, cy, s)
            "head_toss" -> bonk(c, w, h, k, t, cx, cy, ex, ey, s)
            "petal_shower" -> petals(c, w, h, k, t, s)
            "colour_twirl" -> holi(c, w, h, k, t, s)
            "lampflash" -> torch(c, w, h, k, t, cx, cy, s, dark)
            "glowheart" -> heartForYou(c, w, h, k, t, cx, cy, s)
            "angelheal" -> goldenHeal(c, w, h, k, t, cx, cy, s)
            "halospin" -> haloOrbit(c, w, h, k, t, ex, ey, s)
            "colourshow" -> rainbowWave(c, w, h, k, t, hx, hy, s)
            "seethrough" -> cornerEyes(c, w, h, k, t, s)
            "shadowclone" -> shadowPuffs(c, w, h, k, t, cy, s)
            "nightride" -> nightGallop(c, w, h, phase, k, t, cx, cy, hx, hy, s, facing)
            "clumsy_spin" -> ufoBounce(c, w, h, phase, k, t, cx, cy, s)
            "confetti" -> confettiRain(c, w, h, phase, k, t, cx, cy, s)
        }
        fill.shader = null; stroke.shader = null; fill.alpha = 255; stroke.alpha = 255
    }

    // ───────────── Meenu the mermaid ─────────────

    /** Bubble show: the screen fills with water like a fish tank, bubbles rise and fish swim past, then it drains. */
    private fun fishTank(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float) {
        val lvl = h * 0.56f * ss(0.04f, 0.3f, k) * (1f - ss(0.84f, 1f, k))
        if (lvl < 2f) return
        val top = h - lvl
        path.reset(); path.moveTo(0f, h)
        var x = 0f
        while (x <= w + 8f * s) { path.lineTo(x, top + 7f * s * sin(x / (38f * s) + t * 2.4f) + 4f * s * sin(x / (17f * s) - t * 3.1f)); x += 8f * s }
        path.lineTo(w, h); path.close()
        fill.shader = LinearGradient(0f, top, 0f, h, Color.argb(120, 120, 220, 255), Color.argb(170, 20, 90, 170), Shader.TileMode.CLAMP)
        c.drawPath(path, fill); fill.shader = null
        stroke.color = Color.argb(170, 255, 255, 255); stroke.strokeWidth = 2.5f * s; c.drawPath(path, stroke)
        // shimmering light ribbons under the surface
        stroke.strokeWidth = 1.6f * s
        for (i in 0 until 5) {
            val yy = top + lvl * (0.18f + 0.15f * i)
            stroke.color = Color.argb(40, 255, 255, 255)
            path2.reset(); path2.moveTo(0f, yy)
            var xx = 0f
            while (xx <= w) { path2.lineTo(xx, yy + 5f * s * sin(xx / (30f * s) + t * (1.5f + i * 0.3f) + i)); xx += 12f * s }
            c.drawPath(path2, stroke)
        }
        // bubbles
        for (i in 0 until 30) {
            val sp = 0.18f + 0.22f * hs(i, 1)
            val f = (t * sp + hs(i, 2)) % 1f
            val bx = w * hs(i, 3) + 10f * s * sin(t * 2f + i)
            val by = h - f * lvl
            val br = (3f + 7f * hs(i, 4)) * s
            stroke.color = Color.argb(200, 230, 250, 255); stroke.strokeWidth = 1.4f * s; c.drawCircle(bx, by, br, stroke)
            fill.color = Color.argb(150, 255, 255, 255); c.drawCircle(bx - br * 0.35f, by - br * 0.35f, br * 0.25f, fill)
        }
        // fish
        val colors = intArrayOf(Color.rgb(255, 150, 40), Color.rgb(255, 215, 60), Color.rgb(255, 110, 160), Color.rgb(120, 230, 180))
        for (i in 0 until 4) {
            val dir = if (i % 2 == 0) 1f else -1f
            val sp = 0.09f + 0.05f * hs(i, 5)
            val f = (t * sp + hs(i, 6)) % 1f
            val fx = if (dir > 0f) -40f * s + f * (w + 80f * s) else w + 40f * s - f * (w + 80f * s)
            val fy = top + lvl * (0.3f + 0.55f * hs(i, 7)) + 6f * s * sin(t * 2.2f + i)
            val fs = (10f + 5f * hs(i, 8)) * s
            c.save(); c.translate(fx, fy); c.scale(dir, 1f)
            fill.color = colors[i]
            r.set(-fs, -fs * 0.6f, fs, fs * 0.6f); c.drawOval(r, fill)
            path.reset(); path.moveTo(-fs * 0.8f, 0f); path.lineTo(-fs * 1.7f, -fs * 0.6f + fs * 0.2f * sin(t * 9f)); path.lineTo(-fs * 1.7f, fs * 0.6f + fs * 0.2f * sin(t * 9f)); path.close()
            c.drawPath(path, fill)
            fill.color = Color.WHITE; c.drawCircle(fs * 0.5f, -fs * 0.12f, fs * 0.2f, fill)
            fill.color = Color.rgb(30, 30, 50); c.drawCircle(fs * 0.55f, -fs * 0.12f, fs * 0.1f, fill)
            c.restore()
        }
    }

    /** Tail splash: at the slap a wave runs out both ways across the screen; then drops slide down the "glass". */
    private fun bigSplash(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float) {
        val run = ss(0.38f, 0.78f, k)
        val fade = 1f - ss(0.7f, 0.85f, k)
        if (k > 0.38f && fade > 0.01f) {
            for (dir in intArrayOf(-1, 1)) {
                val front = cx + dir * run * (w * 1.05f)
                val ht = h * 0.32f * (0.5f + 0.5f * sin(run * PI.toFloat())) * fade
                path.reset(); path.moveTo(cx, h)
                path.lineTo(cx, h - ht * 0.35f)
                path.quadTo((cx + front) / 2f, h - ht * 0.9f, front, h - ht)
                path.quadTo(front + dir * 28f * s, h - ht * 0.9f, front + dir * 10f * s, h - ht * 0.6f)
                path.lineTo(front + dir * 6f * s, h); path.close()
                fill.shader = LinearGradient(0f, h - ht, 0f, h, Color.argb(a(0.75f * fade), 140, 220, 255), Color.argb(a(0.85f * fade), 30, 120, 210), Shader.TileMode.CLAMP)
                c.drawPath(path, fill); fill.shader = null
                // foam on the crest
                for (j in 0 until 10) {
                    val fx = front - dir * j * 14f * s; val fy = h - ht + (j * j) * 0.6f * s
                    fill.color = Color.argb(a(0.9f * fade), 255, 255, 255); c.drawCircle(fx, fy, (6f - j * 0.4f) * s, fill)
                }
            }
            // spray burst up from the slap
            val sp = ss(0.38f, 0.55f, k)
            for (i in 0 until 22) {
                val ang = PI.toFloat() * (0.15f + 0.7f * hs(i, 9))
                val dist = sp * (90f + 160f * hs(i, 10)) * s
                val px = cx + cos(ang) * dist; val py = cy - sin(ang) * dist + sp * sp * 80f * s
                fill.color = Color.argb(a(0.85f * (1f - sp * 0.6f)), 200, 240, 255); c.drawCircle(px, py, (3f + 3f * hs(i, 11)) * s, fill)
            }
        }
        // drops on the glass
        val drops = ss(0.5f, 0.6f, k) * (1f - ss(0.9f, 1f, k))
        if (drops > 0.01f) for (i in 0 until 26) {
            val dx = w * hs(i, 12); val dy0 = h * (0.08f + 0.7f * hs(i, 13))
            val slide = (k - 0.5f).coerceAtLeast(0f) * h * (0.06f + 0.2f * hs(i, 14))
            val dr = (4f + 7f * hs(i, 15)) * s
            val y = dy0 + slide
            stroke.color = Color.argb(a(0.25f * drops), 255, 255, 255); stroke.strokeWidth = dr * 0.5f
            c.drawLine(dx, dy0, dx, y - dr, stroke)
            path.reset(); path.moveTo(dx, y - dr * 1.8f); path.quadTo(dx + dr, y - dr * 0.2f, dx, y + dr); path.quadTo(dx - dr, y - dr * 0.2f, dx, y - dr * 1.8f); path.close()
            fill.color = Color.argb(a(0.45f * drops), 190, 230, 255); c.drawPath(path, fill)
            fill.color = Color.argb(a(0.8f * drops), 255, 255, 255); c.drawCircle(dx - dr * 0.3f, y - dr * 0.3f, dr * 0.25f, fill)
        }
    }

    /** Pearl glow: deep-sea moonlight, light rays from the top, the pearl lighting the whole screen, sparkles rising. */
    private fun moonlightSea(c: Canvas, w: Float, h: Float, k: Float, t: Float, hx: Float, hy: Float, s: Float) {
        val e = env(k, 0.05f, 1f, 0.15f)
        if (e <= 0.01f) return
        veil(c, w, h, Color.rgb(6, 40, 80), 0.45f * e)
        for (i in 0 until 6) {
            val x0 = w * (0.1f + 0.17f * i) + 30f * s * sin(t * 0.7f + i)
            path.reset(); path.moveTo(x0 - 14f * s, 0f); path.lineTo(x0 + 14f * s, 0f)
            path.lineTo(x0 + 70f * s + 40f * s * sin(t * 0.5f + i), h); path.lineTo(x0 - 30f * s + 40f * s * sin(t * 0.5f + i), h); path.close()
            fill.shader = LinearGradient(0f, 0f, 0f, h, Color.argb(a(0.28f * e), 220, 240, 255), Color.argb(0, 220, 240, 255), Shader.TileMode.CLAMP)
            c.drawPath(path, fill); fill.shader = null
        }
        val glow = e * (0.85f + 0.15f * sin(t * 4f))
        val rad = max(w, h) * 0.55f * ss(0.1f, 0.45f, k)
        if (rad > 1f) {
            fill.shader = RadialGradient(hx, hy - 20f * s, rad, intArrayOf(Color.argb(a(0.55f * glow), 255, 245, 255), Color.argb(a(0.2f * glow), 255, 200, 240), Color.argb(0, 255, 200, 240)),
                floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(hx, hy - 20f * s, rad, fill); fill.shader = null
        }
        for (i in 0 until 34) {
            val f = (t * (0.06f + 0.06f * hs(i, 16)) + hs(i, 17)) % 1f
            val x = w * hs(i, 18) + 16f * s * sin(t + i)
            val y = h * (1f - f)
            val tw = 0.5f + 0.5f * sin(t * 6f + i * 1.7f)
            star4(c, x, y, (3f + 4f * tw) * s, Color.argb(a(e * (0.4f + 0.6f * tw)), 255, 250, 255))
        }
    }

    // ───────────── Skater girl ─────────────

    /** Kickflip show: swooshes round her board while she flips, then a big "TA-DA!" with a dust puff and confetti. */
    private fun taDa(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float) {
        val sw = env(k, 0.06f, 0.66f, 0.05f)
        if (sw > 0.01f) {
            stroke.strokeWidth = 4f * s
            for (i in 0 until 3) {
                val rr = (40f + 16f * i) * s; val st = (t * 540f + i * 120f) % 360f
                stroke.color = Color.argb(a(0.55f * sw), 255, 255, 255)
                r.set(cx - rr, cy - 40f * s - rr * 0.5f, cx + rr, cy - 40f * s + rr * 0.5f); c.drawArc(r, st, 110f, false, stroke)
            }
        }
        val land = ss(0.64f, 0.68f, k)
        if (land > 0f) {
            val pf = ss(0.64f, 0.8f, k); val fade = 1f - ss(0.93f, 1f, k)
            for (i in 0 until 10) {   // dust puff at the feet
                val dir = if (i % 2 == 0) -1f else 1f
                val dd = pf * (30f + 50f * hs(i, 19)) * s
                fill.color = Color.argb(a(0.5f * fade * (1f - pf * 0.5f)), 220, 205, 180)
                c.drawCircle(cx + dir * dd, cy - 6f * s - pf * 10f * s * hs(i, 20), (8f + 8f * pf) * s, fill)
            }
            for (i in 0 until 40) {   // confetti burst from the top
                val ang = 2f * PI.toFloat() * hs(i, 21)
                val dist = pf * (w * 0.25f + w * 0.35f * hs(i, 22))
                val px = w / 2f + cos(ang) * dist; val py = h * 0.3f + sin(ang) * dist * 0.7f + pf * pf * h * 0.15f
                fill.color = Color.HSVToColor(a(fade), floatArrayOf(360f * hs(i, 23), 0.75f, 1f))
                c.save(); c.translate(px, py); c.rotate(t * 300f + i * 40f); c.drawRect(-4f * s, -2f * s, 4f * s, 2f * s, fill); c.restore()
            }
            bigWord(c, "TA-DA!", w / 2f, h * 0.3f, 64f * s, ss(0.66f, 0.74f, k) * fade, Color.rgb(255, 220, 70), Color.rgb(220, 40, 110))
        }
    }

    /** Board spin: launch dust, a big spiral swoosh round her in the air, "360!" and a landing ring. */
    private fun spin360(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float) {
        val air = env(k, 0.15f, 0.8f, 0.08f)
        if (air > 0.01f) {
            val rr = 95f * s * air
            val q = ss(0.2f, 0.75f, k)
            stroke.strokeWidth = 7f * s
            for (i in 0 until 4) {
                stroke.color = Color.argb(a(air * (0.7f - i * 0.15f)), 120, 220, 255)
                r.set(cx - rr - i * 8f * s, cy - 110f * s - rr - i * 8f * s, cx + rr + i * 8f * s, cy - 110f * s + rr + i * 8f * s)
                c.drawArc(r, q * 720f - 90f - i * 25f, 160f, false, stroke)
            }
            for (i in 0 until 8) {   // speed lines
                val ang = 2f * PI.toFloat() * i / 8f + t * 3f
                stroke.color = Color.argb(a(0.5f * air), 255, 255, 255); stroke.strokeWidth = 2.5f * s
                c.drawLine(cx + cos(ang) * rr * 1.3f, cy - 110f * s + sin(ang) * rr * 1.3f, cx + cos(ang) * rr * 1.7f, cy - 110f * s + sin(ang) * rr * 1.7f, stroke)
            }
            bigWord(c, "360!", w / 2f, h * 0.25f, 72f * s, ss(0.3f, 0.42f, k) * (1f - ss(0.85f, 0.95f, k)), Color.rgb(120, 230, 255), Color.rgb(20, 60, 140))
        }
        val ring = ss(0.78f, 1f, k)
        if (k > 0.78f) {
            stroke.color = Color.argb(a(1f - ring), 255, 255, 255); stroke.strokeWidth = 5f * s * (1f - ring) + 1f
            r.set(cx - ring * 160f * s, cy - ring * 30f * s, cx + ring * 160f * s, cy + ring * 30f * s); c.drawOval(r, stroke)
        }
        val launch = env(k, 0.1f, 0.3f, 0.05f)
        for (i in 0 until 8) {
            fill.color = Color.argb(a(0.45f * launch), 220, 205, 180)
            c.drawCircle(cx + (i - 3.5f) * 14f * s, cy - 4f * s - 10f * s * hs(i, 24) * launch, 9f * s * launch, fill)
        }
    }

    /** Grind: a metal rail along the bottom edge; sparks shower behind the board the whole way across. */
    private fun grindRail(c: Canvas, w: Float, h: Float, ph: PowerPhase, k: Float, t: Float, cx: Float, cy: Float, s: Float, facing: Int) {
        val e = when (ph) { PowerPhase.DROOP -> ss(0f, 1f, k); PowerPhase.FLY -> 1f; else -> 1f - ss(0.3f, 1f, k) }
        if (e <= 0.01f) return
        val ry = cy + 3f * s
        stroke.color = Color.argb(a(0.85f * e), 170, 180, 195); stroke.strokeWidth = 6f * s; c.drawLine(0f, ry, w, ry, stroke)
        stroke.color = Color.argb(a(0.9f * e), 235, 240, 250); stroke.strokeWidth = 2f * s; c.drawLine(0f, ry - 2f * s, w, ry - 2f * s, stroke)
        if (ph != PowerPhase.FLY) return
        val back = -facing.toFloat()
        val tick = (t * 30f).toInt()
        for (i in 0 until 26) {
            val life = hs(i + tick * 3, 25)
            val ang = PI.toFloat() * (0.05f + 0.35f * hs(i + tick, 26))
            val len = (20f + 60f * life) * s
            val x0 = cx + back * (6f + 10f * hs(i, 27)) * s; val y0 = ry - 3f * s
            val x1 = x0 + back * cos(ang) * len; val y1 = y0 - sin(ang) * len * 0.8f + len * 0.3f * life
            stroke.color = if (i % 3 == 0) Color.argb(230, 255, 255, 200) else Color.argb(220, 255, 170, 40); stroke.strokeWidth = 2.2f * s
            c.drawLine(x0, y0, x1, y1, stroke)
        }
        fill.shader = RadialGradient(cx, ry, 40f * s, Color.argb(160, 255, 200, 80), Color.argb(0, 255, 200, 80), Shader.TileMode.CLAMP)
        c.drawCircle(cx, ry, 40f * s, fill); fill.shader = null
        // the glowing hot trail she leaves on the rail
        fill.shader = LinearGradient(cx, ry, cx + back * w * 0.4f, ry, Color.argb(200, 255, 140, 40), Color.argb(0, 255, 140, 40), Shader.TileMode.CLAMP)
        c.drawRect(min(cx, cx + back * w * 0.4f), ry - 3f * s, max(cx, cx + back * w * 0.4f), ry + 1f * s, fill); fill.shader = null
    }

    // ───────────── Parry the post parrot ─────────────

    /** Letter delivery: the letter flies to the middle, opens into a big paper letter with words on it, then flies away. */
    private fun bigLetter(c: Canvas, w: Float, h: Float, k: Float, t: Float, hx: Float, hy: Float, s: Float, words: String) {
        if (k < 0.08f || k > 0.97f) return
        val fly = ss(0.08f, 0.28f, k); val open = ss(0.28f, 0.38f, k); val away = ss(0.86f, 0.97f, k)
        val mx = hx + (w / 2f - hx) * fly; val my = hy + (h * 0.42f - hy) * fly - sin(fly * PI.toFloat()) * 60f * s - away * h * 0.6f
        val lw = 60f * s + (w * 0.8f - 60f * s) * open; val lh = 40f * s + (h * 0.3f - 40f * s) * open
        c.save(); c.translate(mx, my); c.rotate((1f - fly) * -20f + away * 15f + 2f * sin(t * 2f) * open)
        // paper with a soft shadow
        fill.color = Color.argb(60, 0, 0, 0); r.set(-lw / 2f + 6f * s, -lh / 2f + 8f * s, lw / 2f + 6f * s, lh / 2f + 8f * s); c.drawRoundRect(r, 10f * s, 10f * s, fill)
        fill.color = Color.rgb(255, 248, 230); r.set(-lw / 2f, -lh / 2f, lw / 2f, lh / 2f); c.drawRoundRect(r, 10f * s, 10f * s, fill)
        stroke.color = Color.rgb(230, 170, 120); stroke.strokeWidth = 2f * s; c.drawRoundRect(r, 10f * s, 10f * s, stroke)
        if (open < 0.6f) {   // still an envelope: the flap and a red heart seal
            stroke.color = Color.rgb(220, 150, 100); stroke.strokeWidth = 2f * s * (1f - open)
            c.drawLine(-lw / 2f, -lh / 2f, 0f, lh * 0.05f, stroke); c.drawLine(lw / 2f, -lh / 2f, 0f, lh * 0.05f, stroke)
            heartPath(path, 0f, lh * 0.08f, 10f * s); fill.color = Color.rgb(220, 40, 70); c.drawPath(path, fill)
        } else {
            val ta = ss(0.38f, 0.48f, k)
            val lines = (if (words.isNotBlank()) words else "A letter for you!\nThinking of you 💌").split("\n").take(3)
            text.style = Paint.Style.FILL; text.color = Color.argb(a(ta), 120, 60, 40)
            text.textSize = min(26f * s, lh / (lines.size + 1.6f))
            for ((i, line) in lines.withIndex()) c.drawText(line, 0f, -lh / 2f + text.textSize * (1.5f + 1.25f * i), text)
            text.textSize = 14f * s; text.color = Color.argb(a(ta), 170, 110, 80)
            c.drawText("— delivered by Parry 🦜", lw * 0.18f, lh / 2f - 12f * s, text)
            heartPath(path, -lw / 2f + 22f * s, lh / 2f - 18f * s, 9f * s); fill.color = Color.argb(a(ta), 220, 40, 70); c.drawPath(path, fill)
        }
        c.restore()
        // little hearts floating up while it's open
        val hearts = env(k, 0.35f, 0.9f, 0.08f)
        for (i in 0 until 10) {
            val f = (t * 0.25f + hs(i, 28)) % 1f
            heartPath(path, w * (0.1f + 0.8f * hs(i, 29)), h * (0.85f - 0.7f * f), (6f + 5f * hs(i, 30)) * s)
            fill.color = Color.argb(a(hearts * (1f - f)), 255, 90, 130); c.drawPath(path, fill)
        }
    }

    /** Kee-kee song: music notes over the whole screen, the edges pulse to the beat, two little birds sing along. */
    private fun songBirds(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, ex: Float, ey: Float, s: Float) {
        val e = env(k, 0f, 1f, 0.1f)
        if (e <= 0.01f) return
        val beat = (0.5f + 0.5f * cos(t * 2f * PI.toFloat() * 2f)).let { it * it }
        val edge = 40f * s
        fill.shader = LinearGradient(0f, 0f, edge, 0f, Color.argb(a(0.35f * e * beat), 120, 230, 120), Color.argb(0, 120, 230, 120), Shader.TileMode.CLAMP); c.drawRect(0f, 0f, edge, h, fill)
        fill.shader = LinearGradient(w, 0f, w - edge, 0f, Color.argb(a(0.35f * e * beat), 255, 200, 80), Color.argb(0, 255, 200, 80), Shader.TileMode.CLAMP); c.drawRect(w - edge, 0f, w, h, fill)
        fill.shader = null
        val glyphs = arrayOf("♪", "♫", "♬", "♩")
        val colors = intArrayOf(Color.rgb(255, 90, 120), Color.rgb(90, 200, 255), Color.rgb(255, 200, 60), Color.rgb(120, 220, 120), Color.rgb(190, 120, 255))
        text.style = Paint.Style.FILL
        for (i in 0 until 26) {
            val f = (t * (0.12f + 0.1f * hs(i, 31)) + hs(i, 32)) % 1f
            val fromBird = i % 3
            val sx = when (fromBird) { 0 -> ex; 1 -> 24f * s; else -> w - 24f * s }
            val sy = when (fromBird) { 0 -> ey; 1 -> h * 0.45f; else -> h * 0.35f }
            val tx = w * hs(i, 33); val ty = h * 0.08f
            val x = sx + (tx - sx) * f + 26f * s * sin(t * 3f + i); val y = sy + (ty - sy) * f
            text.textSize = (22f + 16f * hs(i, 34)) * s * (1f + 0.15f * beat)
            text.color = col(colors[i % colors.size], e * (1f - f * 0.7f))
            c.drawText(glyphs[i % 4], x, y, text)
        }
        // two little birds peeking in from the edges, bobbing to the beat
        for (side in intArrayOf(-1, 1)) {
            val bx = if (side < 0) 18f * s else w - 18f * s
            val by = (if (side < 0) h * 0.45f else h * 0.35f) - 6f * s * beat
            val body = if (side < 0) Color.rgb(120, 200, 255) else Color.rgb(255, 190, 70)
            c.save(); c.translate(bx, by); c.scale(-side.toFloat() * e, e)
            fill.color = body; c.drawCircle(0f, 0f, 18f * s, fill); c.drawCircle(14f * s, -14f * s, 12f * s, fill)
            fill.color = Color.rgb(255, 150, 30); path.reset(); path.moveTo(24f * s, -16f * s); path.lineTo(36f * s, -12f * s + 4f * s * beat); path.lineTo(24f * s, -9f * s); path.close(); c.drawPath(path, fill)
            fill.color = Color.rgb(30, 30, 40); c.drawCircle(17f * s, -17f * s, 2.5f * s, fill)
            c.restore()
        }
    }

    /** Feather spin: a green twister grows round him and feathers swirl out over the whole screen and flutter down. */
    private fun featherTornado(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float) {
        val grow = ss(0.05f, 0.4f, k) * (1f - ss(0.78f, 0.95f, k))
        if (grow > 0.01f) {
            val top = cy - h * 0.6f * grow
            for (i in 0 until 9) {
                val f = i / 8f
                val y = cy - (cy - top) * f
                val rw = (30f + 120f * f) * s * grow
                stroke.color = Color.argb(a(0.45f * grow), 140, 220, 120); stroke.strokeWidth = 3f * s
                r.set(cx - rw, y - rw * 0.18f, cx + rw, y + rw * 0.18f)
                c.drawArc(r, (t * 720f + i * 40f) % 360f, 220f, false, stroke)
            }
        }
        val out = ss(0.25f, 0.6f, k); val fade = 1f - ss(0.88f, 1f, k)
        if (out > 0f) for (i in 0 until 34) {
            val ang = 2f * PI.toFloat() * hs(i, 35) + t * 1.5f * (1f - out)
            val dist = out * (w * 0.2f + w * 0.6f * hs(i, 36))
            val fall = ss(0.5f, 1f, k) * h * 0.35f * hs(i, 37)
            val x = cx + cos(ang) * dist + 14f * s * sin(t * 2.5f + i)
            val y = cy - h * 0.35f + sin(ang) * dist * 0.6f + fall
            feather(c, x, y, (14f + 8f * hs(i, 38)) * s, 40f * sin(t * 3f + i), if (i % 4 == 0) Color.rgb(255, 210, 70) else Color.rgb(90, 200, 90), fade)
        }
    }

    private fun feather(c: Canvas, x: Float, y: Float, len: Float, rot: Float, color: Int, alpha: Float) {
        c.save(); c.translate(x, y); c.rotate(rot)
        fill.color = col(color, alpha); r.set(-len * 0.22f, -len / 2f, len * 0.22f, len / 2f); c.drawOval(r, fill)
        stroke.color = col(Color.rgb(250, 250, 230), alpha * 0.8f); stroke.strokeWidth = 1.2f * (len / 14f); c.drawLine(0f, -len / 2f, 0f, len * 0.65f, stroke)
        c.restore()
    }

    // ───────────── Hollow Man ─────────────

    /** Hat tip: a spotlight on him; a flock of little top hats bursts out from under his hat and flies all over the screen. */
    private fun hatBurst(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, hx: Float, hy: Float, s: Float) {
        val e = env(k, 0f, 1f, 0.1f)
        if (e <= 0.01f) return
        fill.shader = RadialGradient(cx, cy - 70f * s, max(w, h) * 0.6f, intArrayOf(Color.argb(0, 10, 10, 30), Color.argb(0, 10, 10, 30), Color.argb(a(0.55f * e), 10, 10, 30)),
            floatArrayOf(0f, 0.18f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, fill); fill.shader = null
        val out = ss(0.25f, 0.85f, k)
        if (out <= 0f) return
        val fade = 1f - ss(0.88f, 1f, k)
        for (i in 0 until 18) {
            val ang = PI.toFloat() * (1.1f + 0.8f * hs(i, 39)) + 0.6f * hs(i, 40)
            val dist = out * (w * 0.25f + w * 0.6f * hs(i, 41))
            val x = hx + cos(ang) * dist; val y = hy + sin(ang) * dist * 0.8f - sin(out * PI.toFloat()) * 80f * s + out * out * h * 0.15f
            val sz = (9f + 6f * hs(i, 42)) * s
            c.save(); c.translate(x, y); c.rotate(out * 360f * (if (i % 2 == 0) 1f else -1f) * hs(i, 43))
            fill.color = col(Color.rgb(30, 30, 40), fade)
            c.drawRect(-sz * 0.7f, -sz * 1.6f, sz * 0.7f, 0f, fill)
            r.set(-sz * 1.3f, -sz * 0.25f, sz * 1.3f, sz * 0.25f); c.drawOval(r, fill)
            fill.color = col(Color.rgb(200, 40, 60), fade); c.drawRect(-sz * 0.7f, -sz * 0.6f, sz * 0.7f, -sz * 0.3f, fill)
            c.restore()
        }
        for (i in 0 until 12) {
            val tw = 0.5f + 0.5f * sin(t * 7f + i)
            star4(c, w * hs(i, 44), h * (0.1f + 0.6f * hs(i, 45)), 5f * s * tw, Color.argb(a(e * tw * out), 255, 240, 160))
        }
    }

    /** Jelly wobble: the whole screen wobbles like jelly with him, faster and faster, then snaps still with a "BOING". */
    private fun jelly(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float) {
        val e = env(k, 0f, 0.86f, 0.1f)
        val speed = 4f + 18f * ss(0f, 0.85f, k)
        if (e > 0.01f) {
            veil(c, w, h, Color.rgb(140, 255, 170), 0.12f * e)
            stroke.strokeWidth = 3f * s
            for (j in 0 until 9) {
                val y0 = h * (0.08f + j * 0.11f)
                path.reset(); path.moveTo(0f, y0)
                var x = 0f
                while (x <= w) { path.lineTo(x, y0 + 14f * s * e * sin(x / (60f * s) + t * speed + j)); x += 10f * s }
                stroke.color = Color.argb(a(0.3f * e), 120, 230, 150); c.drawPath(path, stroke)
            }
            for (i in 0 until 4) {
                val f = (t * speed * 0.08f + i / 4f) % 1f
                stroke.color = Color.argb(a(0.4f * e * (1f - f)), 160, 255, 190); stroke.strokeWidth = 5f * s * (1f - f)
                c.drawCircle(cx, cy - 60f * s, f * max(w, h) * 0.6f, stroke)
            }
        }
        val snap = env(k, 0.86f, 1f, 0.04f)
        if (snap > 0.01f) {
            veil(c, w, h, Color.WHITE, 0.25f * snap * (1f - ss(0.86f, 0.95f, k)))
            bigWord(c, "BOING!", w / 2f, h * 0.3f, 60f * s, snap, Color.rgb(140, 255, 160), Color.rgb(20, 110, 60))
        }
    }

    // ───────────── Veera ─────────────

    /** Ring of fire: the blazing ring leaves her hands and rolls across the floor like a wheel to the edge and back. */
    private fun fireWheel(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float, facing: Int) {
        val roll = env(k, 0.45f, 0.95f, 0.04f)
        if (roll <= 0.01f) return
        val q = ss(0.45f, 0.95f, k)
        val far = if (facing > 0) w - 60f * s else 60f * s
        val go = if (q < 0.5f) ss(0f, 0.5f, q) else 1f - ss(0.5f, 1f, q)
        val x = cx + (far - cx) * go
        val rr = 46f * s
        val y = cy - rr
        // scorch trail
        stroke.color = Color.argb(a(0.5f * roll), 255, 120, 30); stroke.strokeWidth = 4f * s
        c.drawLine(cx, cy - 1f * s, x, cy - 1f * s, stroke)
        fill.shader = RadialGradient(x, y, rr * 2.2f, Color.argb(a(0.45f * roll), 255, 160, 40), Color.argb(0, 255, 160, 40), Shader.TileMode.CLAMP)
        c.drawCircle(x, y, rr * 2.2f, fill); fill.shader = null
        stroke.color = Color.argb(a(roll), 255, 90, 20); stroke.strokeWidth = 9f * s; c.drawCircle(x, y, rr, stroke)
        stroke.color = Color.argb(a(roll), 255, 230, 120); stroke.strokeWidth = 3.5f * s; c.drawCircle(x, y, rr, stroke)
        val spin = (x - cx) / rr
        for (i in 0 until 14) {   // flame tongues round the rim
            val ang = spin + i * 2f * PI.toFloat() / 14f
            val fl = (10f + 8f * sin(t * 20f + i * 2f)) * s
            val bx = x + cos(ang) * rr; val by = y + sin(ang) * rr
            path.reset(); path.moveTo(bx - 4f * s, by); path.quadTo(bx, by - fl * 1.2f, bx + 2f * s, by - fl * 1.6f); path.quadTo(bx + 5f * s, by - fl * 0.6f, bx + 4f * s, by); path.close()
            fill.color = if (i % 2 == 0) Color.argb(a(roll), 255, 140, 20) else Color.argb(a(roll), 255, 210, 60); c.drawPath(path, fill)
        }
    }

    /** Whirlwind: grows to full height, sweeps across the screen with leaves swirling in it, and comes back to her. */
    private fun bigWhirlwind(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float, facing: Int) {
        val e = env(k, 0.35f, 0.95f, 0.06f)
        if (e <= 0.01f) return
        val q = ss(0.38f, 0.92f, k)
        val far = if (facing > 0) w * 0.82f else w * 0.18f
        val go = if (q < 0.5f) ss(0f, 0.5f, q) else 1f - ss(0.5f, 1f, q)
        val x = cx + (far - cx) * go
        val tall = h * 0.72f * e
        for (i in 0 until 14) {
            val f = i / 13f
            val y = cy - tall * f
            val wob = 18f * s * sin(t * 3f + f * 4f) * f
            val rw = (16f + 110f * f * f) * s
            stroke.color = Color.argb(a(0.5f * e * (1f - 0.4f * f)), 210, 225, 235); stroke.strokeWidth = (3f + 2f * f) * s
            r.set(x + wob - rw, y - rw * 0.2f, x + wob + rw, y + rw * 0.2f)
            c.drawArc(r, (t * 900f + i * 47f) % 360f, 240f, false, stroke)
        }
        for (i in 0 until 16) {   // leaves riding the funnel
            val f = (t * 0.4f + hs(i, 46)) % 1f
            val ang = t * 7f + i * 1.3f
            val rw = (20f + 100f * f * f) * s
            val lx = x + cos(ang) * rw; val ly = cy - tall * f + sin(ang) * rw * 0.2f
            c.save(); c.translate(lx, ly); c.rotate(ang * 57f)
            fill.color = col(if (i % 3 == 0) Color.rgb(230, 160, 40) else Color.rgb(110, 180, 60), e)
            r.set(-7f * s, -3.5f * s, 7f * s, 3.5f * s); c.drawOval(r, fill); c.restore()
        }
        for (i in 0 until 8) {
            fill.color = Color.argb(a(0.35f * e), 210, 195, 170)
            c.drawCircle(x + (i - 3.5f) * 16f * s + 8f * s * sin(t * 5f + i), cy - 6f * s, (10f + 4f * sin(t * 4f + i)) * s, fill)
        }
    }

    // ───────────── Natya ─────────────

    /** Stage show: the screen goes dark round her spotlight and red velvet curtains open from both sides (and close at the bow). */
    private fun stageCurtains(c: Canvas, w: Float, h: Float, ph: PowerPhase, k: Float, t: Float, cx: Float, cy: Float, s: Float) {
        val open: Float; val dark: Float
        if (ph == PowerPhase.CHARGE) { open = 0.15f + 0.45f * ss(0.1f, 1f, k); dark = ss(0f, 0.4f, k) }
        else { open = 0.6f + 0.4f * ss(0f, 0.12f, k) - 0.75f * ss(0.9f, 1f, k); dark = 1f - ss(0.92f, 1f, k) }
        if (dark > 0.01f) {
            fill.shader = RadialGradient(cx, cy - 70f * s, max(w, h) * 0.75f, intArrayOf(Color.argb(0, 8, 4, 20), Color.argb(0, 8, 4, 20), Color.argb(a(0.65f * dark), 8, 4, 20)),
                floatArrayOf(0f, 0.2f, 1f), Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, w, h, fill); fill.shader = null
            path.reset(); path.moveTo(cx - 30f * s, 0f); path.lineTo(cx + 30f * s, 0f); path.lineTo(cx + 120f * s, cy + 10f * s); path.lineTo(cx - 120f * s, cy + 10f * s); path.close()
            fill.shader = LinearGradient(0f, 0f, 0f, cy, Color.argb(a(0.1f * dark), 255, 240, 200), Color.argb(a(0.3f * dark), 255, 240, 200), Shader.TileMode.CLAMP)
            c.drawPath(path, fill); fill.shader = null
        }
        val cw = w * 0.5f * (1f - open.coerceIn(0f, 1f))
        for (side in intArrayOf(-1, 1)) {
            val x0 = if (side < 0) 0f else w - cw
            if (cw > 1f) {
                fill.shader = LinearGradient(x0, 0f, x0 + cw, 0f, intArrayOf(Color.rgb(140, 10, 30), Color.rgb(200, 30, 50), Color.rgb(130, 8, 28), Color.rgb(190, 25, 45)),
                    null, Shader.TileMode.MIRROR)
                c.drawRect(x0, 0f, x0 + cw, h, fill); fill.shader = null
                stroke.color = Color.argb(70, 0, 0, 0); stroke.strokeWidth = 2f * s
                var x = x0 + 14f * s; while (x < x0 + cw) { c.drawLine(x, 0f, x + 6f * s * sin(t + x), h, stroke); x += 22f * s }
            }
            // the gathered drape and its gold tie, always visible at the edge
            val tie = if (side < 0) max(cw, 26f * s) else w - max(cw, 26f * s)
            fill.color = Color.rgb(170, 20, 40)
            path.reset()
            if (side < 0) { path.moveTo(0f, 0f); path.lineTo(tie, 0f); path.quadTo(tie - 10f * s, h * 0.45f, tie + 8f * s, h * 0.55f); path.quadTo(tie - 6f * s, h * 0.8f, 0f, h); path.close() }
            else { path.moveTo(w, 0f); path.lineTo(tie, 0f); path.quadTo(tie + 10f * s, h * 0.45f, tie - 8f * s, h * 0.55f); path.quadTo(tie + 6f * s, h * 0.8f, w, h); path.close() }
            c.drawPath(path, fill)
            fill.color = Color.rgb(240, 190, 60); c.drawCircle(tie, h * 0.55f, 7f * s, fill)
        }
        // the valance with gold scallops along the top
        fill.color = Color.rgb(150, 12, 32); c.drawRect(0f, 0f, w, 34f * s, fill)
        fill.color = Color.rgb(240, 190, 60)
        var x = 0f; while (x < w) { r.set(x, 20f * s, x + 28f * s, 44f * s); c.drawArc(r, 0f, 180f, true, fill); x += 28f * s }
    }

    /** Mirror clones: a stage-light band along the floor for the five dancers (the dancers are [WideClones]). */
    private fun mirrorStage(c: Canvas, w: Float, h: Float, k: Float, t: Float, cy: Float, s: Float) {
        val e = env(k, 0f, 1f, 0.08f)
        if (e <= 0.01f) return
        fill.shader = LinearGradient(0f, cy - 140f * s, 0f, cy + 10f * s, Color.argb(0, 255, 210, 120), Color.argb(a(0.35f * e), 255, 210, 120), Shader.TileMode.CLAMP)
        c.drawRect(0f, cy - 140f * s, w, cy + 10f * s, fill); fill.shader = null
        for (i in 0 until 5) {
            val x = w * (0.1f + 0.2f * i)
            fill.color = Color.argb(a(0.18f * e * (0.7f + 0.3f * sin(t * 4f + i))), 255, 240, 200)
            r.set(x - 60f * s, cy - 10f * s, x + 60f * s, cy + 8f * s); c.drawOval(r, fill)
        }
    }

    // ───────────── Appu the astronaut ─────────────

    /** Space walk: the screen turns into space: stars drift past, the Earth rises in a corner, a shooting star crosses. */
    private fun outerSpace(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float) {
        val e = env(k, 0f, 1f, 0.12f)
        if (e <= 0.01f) return
        veil(c, w, h, Color.rgb(8, 10, 36), 0.72f * e)
        for (i in 0 until 70) {
            val x = ((hs(i, 47) * w - t * (8f + 30f * hs(i, 48)) * s) % w + w) % w
            val y = h * hs(i, 49)
            val tw = 0.55f + 0.45f * sin(t * (2f + 3f * hs(i, 50)) + i)
            fill.color = Color.argb(a(e * tw), 255, 255, 255); c.drawCircle(x, y, (0.8f + 1.8f * hs(i, 51)) * s, fill)
        }
        val er = w * 0.42f
        val ex = w * 0.95f; val ey = h + er * 0.35f - er * 0.55f * ss(0f, 0.4f, k)
        fill.shader = RadialGradient(ex, ey, er * 1.18f, Color.argb(a(0.5f * e), 120, 190, 255), Color.argb(0, 120, 190, 255), Shader.TileMode.CLAMP)
        c.drawCircle(ex, ey, er * 1.18f, fill); fill.shader = null
        fill.color = Color.argb(a(e), 40, 110, 220); c.drawCircle(ex, ey, er, fill)
        fill.color = Color.argb(a(e), 70, 170, 90)
        c.save(); c.clipPath(path.apply { reset(); addCircle(ex, ey, er, Path.Direction.CW) })
        for (i in 0 until 5) { r.set(ex - er + er * 0.4f * i - 20f * s, ey - er * 0.6f + er * 0.25f * (i % 3), ex - er + er * 0.4f * i + er * 0.35f, ey - er * 0.35f + er * 0.25f * (i % 3)); c.drawOval(r, fill) }
        fill.color = Color.argb(a(0.7f * e), 255, 255, 255); for (i in 0 until 3) { r.set(ex - er + i * er * 0.6f, ey - er * 0.2f + i * 20f * s, ex - er * 0.5f + i * er * 0.6f, ey - er * 0.12f + i * 20f * s); c.drawOval(r, fill) }
        c.restore()
        fill.color = Color.argb(a(e), 220, 220, 210); c.drawCircle(w * 0.12f, h * 0.14f, 22f * s, fill)
        fill.color = Color.argb(a(e), 180, 180, 170); c.drawCircle(w * 0.12f - 6f * s, h * 0.14f - 4f * s, 5f * s, fill); c.drawCircle(w * 0.12f + 7f * s, h * 0.14f + 6f * s, 4f * s, fill)
        val sh = ss(0.45f, 0.7f, k)
        if (sh in 0.001f..0.999f) {
            val sx = w * (0.1f + 0.8f * sh); val sy = h * (0.08f + 0.2f * sh)
            stroke.shader = LinearGradient(sx, sy, sx - 90f * s, sy - 25f * s, Color.WHITE, Color.argb(0, 255, 255, 255), Shader.TileMode.CLAMP)
            stroke.strokeWidth = 3f * s; c.drawLine(sx, sy, sx - 90f * s, sy - 25f * s, stroke); stroke.shader = null
        }
    }

    /** Plant a flag: a big "MISSION COMPLETE!" ribbon with a star burst, and a ring of moon dust round his feet. */
    private fun missionComplete(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float) {
        val dust = ss(0.42f, 0.7f, k)
        if (k > 0.42f) {
            val fade = 1f - dust
            for (i in 0 until 14) {
                val ang = 2f * PI.toFloat() * i / 14f
                fill.color = Color.argb(a(0.55f * fade), 210, 210, 220)
                c.drawCircle(cx + cos(ang) * dust * 120f * s, cy - 6f * s + sin(ang) * dust * 18f * s, (10f + 6f * dust) * s, fill)
            }
        }
        val e = env(k, 0.52f, 1f, 0.08f)
        if (e <= 0.01f) return
        val y = h * 0.22f
        for (i in 0 until 16) {
            val ang = 2f * PI.toFloat() * i / 16f + t * 0.5f
            stroke.color = Color.argb(a(0.35f * e), 255, 230, 120); stroke.strokeWidth = 6f * s
            c.drawLine(w / 2f + cos(ang) * 60f * s, y + sin(ang) * 60f * s, w / 2f + cos(ang) * w * 0.55f, y + sin(ang) * w * 0.55f, stroke)
        }
        val rw = w * 0.86f * ss(0.52f, 0.62f, k); val rh = 54f * s
        fill.color = Color.argb(a(e), 200, 30, 50)
        path.reset(); path.moveTo(w / 2f - rw / 2f - 24f * s, y - rh / 2f + 8f * s); path.lineTo(w / 2f - rw / 2f, y - rh / 2f + 8f * s); path.lineTo(w / 2f - rw / 2f, y + rh / 2f + 8f * s)
        path.lineTo(w / 2f - rw / 2f - 24f * s, y + rh / 2f + 8f * s); path.lineTo(w / 2f - rw / 2f - 12f * s, y + 8f * s); path.close(); c.drawPath(path, fill)
        path.reset(); path.moveTo(w / 2f + rw / 2f + 24f * s, y - rh / 2f + 8f * s); path.lineTo(w / 2f + rw / 2f, y - rh / 2f + 8f * s); path.lineTo(w / 2f + rw / 2f, y + rh / 2f + 8f * s)
        path.lineTo(w / 2f + rw / 2f + 24f * s, y + rh / 2f + 8f * s); path.lineTo(w / 2f + rw / 2f + 12f * s, y + 8f * s); path.close(); c.drawPath(path, fill)
        fill.color = Color.argb(a(e), 235, 50, 70); r.set(w / 2f - rw / 2f, y - rh / 2f, w / 2f + rw / 2f, y + rh / 2f); c.drawRect(r, fill)
        text.style = Paint.Style.FILL; text.color = Color.argb(a(e * ss(0.58f, 0.66f, k)), 255, 250, 230); text.textSize = min(30f * s, rw / 11f)
        c.drawText("MISSION COMPLETE!", w / 2f, y + text.textSize * 0.36f, text)
        for (i in 0 until 6) star4(c, w * (0.12f + 0.15f * i), y + (if (i % 2 == 0) -50f else 50f) * s, (6f + 4f * sin(t * 6f + i)) * s, Color.argb(a(e), 255, 230, 120))
    }

    // ───────────── Tinku-Bot ─────────────

    /** Rocket feet: on the ground a launch blast; in the air a smoke trail and flame glow under his feet. */
    private fun rocketTrail(c: Canvas, w: Float, h: Float, ph: PowerPhase, k: Float, t: Float, cx: Float, cy: Float, s: Float, facing: Int) {
        when (ph) {
            PowerPhase.DROOP -> {
                val e = ss(0.4f, 1f, k)
                for (i in 0 until 10) {
                    fill.color = Color.argb(a(0.5f * e), 200, 200, 205)
                    c.drawCircle(cx + (i - 4.5f) * 14f * s * (0.6f + e), cy - 6f * s, (8f + 8f * e) * s, fill)
                }
            }
            PowerPhase.FLY -> {
                for (i in 0 until 12) {   // a puffy trail hanging behind
                    val f = i / 11f
                    val px = cx - facing * f * 120f * s + 10f * s * sin(t * 5f + i)
                    val py = cy + 10f * s + f * 40f * s
                    fill.color = Color.argb(a(0.45f * (1f - f)), 225, 225, 230)
                    c.drawCircle(px, py, (8f + 16f * f) * s, fill)
                }
                fill.shader = RadialGradient(cx, cy + 8f * s, 46f * s, Color.argb(170, 255, 170, 60), Color.argb(0, 255, 170, 60), Shader.TileMode.CLAMP)
                c.drawCircle(cx, cy + 8f * s, 46f * s, fill); fill.shader = null
            }
            else -> {
                val ring = ss(0f, 0.6f, k)
                stroke.color = Color.argb(a(0.8f * (1f - ring)), 255, 255, 255); stroke.strokeWidth = 4f * s
                r.set(cx - ring * 130f * s, cy - ring * 22f * s, cx + ring * 130f * s, cy + ring * 22f * s); c.drawOval(r, stroke)
            }
        }
    }

    /** Transform glitch: glitch bars flash, then his gears, bolts and springs fly out all over the screen and zoom back. */
    private fun partsFly(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float) {
        val gl = env(k, 0.2f, 0.36f, 0.03f)
        if (gl > 0.01f) {
            val tick = (t * 24f).toInt()
            for (i in 0 until 7) {
                val y = h * hs(i + tick * 7, 52); val bh = (4f + 18f * hs(i + tick, 53)) * s
                fill.color = when (i % 3) { 0 -> Color.argb(a(0.4f * gl), 255, 40, 80); 1 -> Color.argb(a(0.4f * gl), 40, 255, 200); else -> Color.argb(a(0.4f * gl), 80, 120, 255) }
                c.drawRect(0f, y, w, y + bh, fill)
            }
            text.style = Paint.Style.FILL; text.textSize = 34f * s; text.color = Color.argb(a(gl), 255, 60, 80)
            val tw = text.measureText("ERROR 404: TRANSFORM"); if (tw > w * 0.86f) text.textSize *= w * 0.86f / tw   // never cut off at the sides
            c.drawText("ERROR 404: TRANSFORM", w / 2f + 4f * s * sin(t * 80f), h * 0.3f, text)
        }
        val out = ss(0.3f, 0.5f, k) * (1f - ss(0.62f, 0.82f, k))
        if (out <= 0.01f) return
        val by = cy - 50f * s
        for (i in 0 until 16) {
            val tx = w * (0.06f + 0.88f * hs(i, 54)); val ty = h * (0.08f + 0.75f * hs(i, 55))
            val x = cx + (tx - cx) * out; val y = by + (ty - by) * out - sin(out * PI.toFloat()) * 60f * s
            c.save(); c.translate(x, y); c.rotate(t * 360f * (0.5f + hs(i, 56)) * (if (i % 2 == 0) 1f else -1f))
            when (i % 4) {
                0 -> { fill.color = Color.rgb(150, 160, 175); c.drawCircle(0f, 0f, 12f * s, fill)
                    for (j in 0 until 8) { c.save(); c.rotate(j * 45f); c.drawRect(-3f * s, -16f * s, 3f * s, -10f * s, fill); c.restore() }
                    fill.color = Color.rgb(80, 90, 100); c.drawCircle(0f, 0f, 4f * s, fill) }
                1 -> { fill.color = Color.rgb(200, 200, 210); c.drawRect(-3f * s, -12f * s, 3f * s, 10f * s, fill); c.drawRect(-7f * s, -15f * s, 7f * s, -10f * s, fill) }
                2 -> { stroke.color = Color.rgb(230, 190, 60); stroke.strokeWidth = 2.5f * s
                    path.reset(); path.moveTo(-10f * s, 0f); for (j in 1..8) path.lineTo(-10f * s + j * 2.5f * s, if (j % 2 == 0) -6f * s else 6f * s); c.drawPath(path, stroke) }
                else -> { fill.color = Color.rgb(90, 200, 255); r.set(-9f * s, -6f * s, 9f * s, 6f * s); c.drawRoundRect(r, 3f * s, 3f * s, fill)
                    fill.color = Color.rgb(255, 80, 80); c.drawCircle(-4f * s, 0f, 2f * s, fill); fill.color = Color.rgb(80, 255, 120); c.drawCircle(4f * s, 0f, 2f * s, fill) }
            }
            c.restore()
        }
    }

    // ───────────── Jinu the genie ─────────────

    /** Lamp hop: a huge cloud of magic smoke billows out of the lamp and fills the screen, "POOF!", then clears. */
    private fun smokeCloud(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, hx: Float, hy: Float, s: Float) {
        val grow = ss(0.12f, 0.45f, k); val fade = 1f - ss(0.55f, 0.9f, k)
        val e = grow * fade
        if (e <= 0.01f) return
        val big = max(w, h)
        for (i in 0 until 22) {
            val ang = 2f * PI.toFloat() * hs(i, 57)
            val dist = grow * big * (0.1f + 0.45f * hs(i, 58))
            val x = cx + cos(ang) * dist + 20f * s * sin(t * 1.2f + i); val y = cy - 60f * s + sin(ang) * dist * 0.8f
            val rr = (60f + 90f * hs(i, 59)) * s * (0.4f + grow)
            fill.color = if (i % 3 == 0) Color.argb(a(0.55f * e), 150, 110, 230) else Color.argb(a(0.5f * e), 120, 160, 240)
            c.drawCircle(x, y, rr, fill)
        }
        for (i in 0 until 16) {
            val tw = 0.5f + 0.5f * sin(t * 8f + i)
            star4(c, w * hs(i, 60), h * hs(i, 61), (4f + 5f * tw) * s, Color.argb(a(e * tw), 255, 240, 170))
        }
        bigWord(c, "POOF!", w / 2f, h * 0.35f, 70f * s, ss(0.25f, 0.35f, k) * fade, Color.rgb(255, 230, 120), Color.rgb(90, 50, 160))
    }

    /** Smoke swirl: a trail of magic smoke draws one big heart across the middle of the screen, then it glows and fades. */
    private fun smokeHeart(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float) {
        val draw = ss(0.12f, 0.68f, k); val fade = 1f - ss(0.85f, 1f, k)
        if (draw <= 0.001f || fade <= 0.01f) return
        val hcx = w / 2f; val hcy = h * 0.42f; val sz = min(w, h) * 0.3f
        val n = 60
        val upto = (n * draw).toInt()
        for (i in 0..upto) {
            val q = i / n.toFloat() * 2f * PI.toFloat()
            val x = 16f * sin(q) * sin(q) * sin(q)
            val y = -(13f * cos(q) - 5f * cos(2f * q) - 2f * cos(3f * q) - cos(4f * q))
            val px = hcx + x / 16f * sz; val py = hcy + y / 16f * sz
            val age = (upto - i) / n.toFloat()
            fill.color = if (i % 2 == 0) Color.argb(a(0.55f * fade * (1f - age * 0.3f)), 200, 120, 255) else Color.argb(a(0.55f * fade * (1f - age * 0.3f)), 255, 130, 200)
            c.drawCircle(px + 4f * s * sin(t * 2f + i), py, (10f + 8f * hs(i, 62)) * s, fill)
            if (i == upto) star4(c, px, py, 12f * s, Color.argb(a(fade), 255, 250, 200))
        }
        val glow = ss(0.68f, 0.78f, k) * fade
        if (glow > 0.01f) {
            heartPath(path, hcx, hcy, sz * 0.85f)
            fill.shader = RadialGradient(hcx, hcy - sz * 0.2f, sz * 1.2f, Color.argb(a(0.45f * glow), 255, 160, 220), Color.argb(0, 255, 160, 220), Shader.TileMode.CLAMP)
            c.drawPath(path, fill); fill.shader = null
        }
    }

    // ───────────── Skully ─────────────

    private fun bone(c: Canvas, x: Float, y: Float, len: Float, rot: Float, alpha: Float, s: Float) {
        c.save(); c.translate(x, y); c.rotate(rot)
        fill.color = col(Color.rgb(245, 242, 230), alpha)
        c.drawRect(-len / 2f, -3f * s, len / 2f, 3f * s, fill)
        for (e in floatArrayOf(-1f, 1f)) { c.drawCircle(e * len / 2f, -4f * s, 4.5f * s, fill); c.drawCircle(e * len / 2f, 4f * s, 4.5f * s, fill) }
        stroke.color = col(Color.rgb(150, 140, 120), alpha * 0.6f); stroke.strokeWidth = 1f * s; c.drawLine(-len / 2f + 4f * s, 0f, len / 2f - 4f * s, 0f, stroke)
        c.restore()
    }

    /** Fall apart: his bones scatter all over the screen, rattle where they land, then jump back to him. */
    private fun bonesScatter(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float) {
        val out = ss(0.12f, 0.34f, k) * (1f - ss(0.62f, 0.82f, k))
        if (out <= 0.01f) return
        val by = cy - 50f * s
        val rattle = if (k in 0.34f..0.62f) 1f else 0f
        for (i in 0 until 16) {
            val tx = w * (0.05f + 0.9f * hs(i, 63)); val ty = h * (0.15f + 0.78f * hs(i, 64))
            val x = cx + (tx - cx) * out; val y = by + (ty - by) * out - sin(out * PI.toFloat()) * 140f * s
            val rot = out * 540f * (if (i % 2 == 0) 1f else -1f) + rattle * 8f * sin(t * 30f + i)
            bone(c, x, y, (22f + 14f * hs(i, 65)) * s, rot, 1f, s)
        }
        if (k in 0.36f..0.6f) {
            text.style = Paint.Style.FILL; text.textSize = 22f * s; text.color = Color.argb(200, 255, 255, 255)
            for (i in 0 until 4) c.drawText("clack", w * (0.15f + 0.23f * i), h * (0.3f + 0.15f * (i % 2)) + 4f * s * sin(t * 20f + i), text)
        }
    }

    /** Head toss: a huge comic "BONK!" when the skull peaks, a dotted flight arc, dizzy stars and bone confetti. */
    private fun bonk(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, ex: Float, ey: Float, s: Float) {
        val air = env(k, 0.15f, 0.57f, 0.05f)
        if (air > 0.01f) {
            fill.color = Color.argb(a(0.7f * air), 255, 255, 255)
            for (i in 0 until 12) { val f = i / 11f; c.drawCircle(ex + 8f * s * sin(f * 6f), ey - f * 220f * s, 3f * s, fill) }
        }
        val pop = env(k, 0.3f, 0.6f, 0.05f)
        if (pop > 0.01f) {
            val bx = w / 2f; val by = h * 0.22f
            path.reset()
            for (i in 0 until 20) { val ang = i * PI.toFloat() / 10f; val rr = (if (i % 2 == 0) 110f else 70f) * s * pop
                if (i == 0) path.moveTo(bx + cos(ang) * rr, by + sin(ang) * rr) else path.lineTo(bx + cos(ang) * rr, by + sin(ang) * rr) }
            path.close()
            fill.color = Color.argb(a(pop), 255, 230, 60); c.drawPath(path, fill)
            stroke.color = Color.argb(a(pop), 200, 60, 30); stroke.strokeWidth = 4f * s; c.drawPath(path, stroke)
            bigWord(c, "BONK!", bx, by, 54f * s, pop, Color.rgb(255, 80, 60), Color.WHITE)
        }
        val dz = env(k, 0.57f, 0.95f, 0.06f)
        if (dz > 0.01f) {
            for (i in 0 until 5) { val ang = t * 5f + i * 1.256f
                star4(c, ex + cos(ang) * 40f * s, ey - 60f * s + sin(ang) * 12f * s, 7f * s, Color.argb(a(dz), 255, 230, 80)) }
            for (i in 0 until 18) { val f = (t * 0.3f + hs(i, 66)) % 1f
                bone(c, w * hs(i, 67), h * f, 14f * s, t * 200f + i * 30f, dz * (1f - f), s) }
        }
    }

    // ───────────── Rangu ─────────────

    /** Flower shower: marigold, rose and jasmine petals fall over the whole screen and pile up along the bottom. */
    private fun petals(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float) {
        val e = env(k, 0.05f, 1f, 0.1f)
        if (e <= 0.01f) return
        val colors = intArrayOf(Color.rgb(255, 150, 20), Color.rgb(255, 190, 40), Color.rgb(220, 30, 70), Color.rgb(255, 250, 240))
        val pile = ss(0.4f, 0.9f, k)
        for (i in 0 until 70) {
            val f = ((t * (0.12f + 0.12f * hs(i, 68)) + hs(i, 69)) % 1f)
            val x = w * hs(i, 70) + 30f * s * sin(t * 1.6f + i)
            val y = -20f * s + f * (h + 30f * s)
            c.save(); c.translate(x, y); c.rotate(t * 120f * (if (i % 2 == 0) 1f else -1f) + i * 25f)
            fill.color = col(colors[i % colors.size], e)
            r.set(-6f * s, -3.5f * s, 6f * s, 3.5f * s); c.drawOval(r, fill)
            c.restore()
        }
        if (pile > 0.01f) for (i in 0 until 40) {
            val x = w * (i / 39f); val ph = (10f + 14f * hs(i, 71)) * s * pile
            fill.color = col(colors[i % colors.size], e)
            r.set(x - 12f * s, h - ph - 6f * s, x + 12f * s, h + 4f * s); c.drawOval(r, fill)
        }
    }

    /** Pavadai twirl: Holi powder clouds burst one after another all over the screen. */
    private fun holi(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float) {
        val colors = intArrayOf(Color.rgb(255, 60, 160), Color.rgb(255, 220, 30), Color.rgb(40, 210, 90), Color.rgb(40, 140, 255), Color.rgb(255, 130, 20), Color.rgb(170, 70, 255))
        for (b in 0 until 6) {
            val st = 0.18f + b * 0.1f
            val q = ((k - st) / 0.35f).coerceIn(0f, 1f)
            if (q <= 0f || q >= 1f) continue
            val bx = w * (0.15f + 0.7f * hs(b, 72)); val by = h * (0.15f + 0.6f * hs(b, 73))
            val fade = 1f - ss(0.5f, 1f, q)
            for (i in 0 until 14) {
                val ang = 2f * PI.toFloat() * hs(i + b * 20, 74)
                val dist = sqrt(q) * (40f + 110f * hs(i + b * 20, 75)) * s
                fill.color = col(colors[b], 0.45f * fade)
                c.drawCircle(bx + cos(ang) * dist, by + sin(ang) * dist, (26f + 30f * q) * s, fill)
            }
            for (i in 0 until 16) {
                val ang = 2f * PI.toFloat() * hs(i + b * 30, 76)
                val dist = q * (80f + 140f * hs(i + b * 30, 77)) * s
                fill.color = col(colors[(b + 1) % 6], fade)
                c.drawCircle(bx + cos(ang) * dist, by + sin(ang) * dist + q * q * 40f * s, 3f * s, fill)
            }
        }
    }

    // ───────────── Minmini ─────────────

    /** Lamp flash: the screen goes dark and her tail lamp becomes a torch beam that sweeps round and finds hidden hearts. */
    private fun torch(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float, dark: Boolean) {
        val e = env(k, 0.04f, 1f, 0.08f)
        if (e <= 0.01f) return
        val lx = cx; val ly = cy - 34f * s
        val sweep = ss(0.12f, 0.9f, k)
        val ang = (-170f + 160f * sweep + 12f * sin(t * 2.2f)) * PI.toFloat() / 180f   // from left round over the top to the right
        val spread = 0.32f
        val len = (w + h) * 1.2f
        path.reset(); path.fillType = Path.FillType.EVEN_ODD
        path.addRect(0f, 0f, w, h, Path.Direction.CW)
        path.moveTo(lx, ly)
        path.lineTo(lx + cos(ang - spread) * len, ly + sin(ang - spread) * len)
        path.lineTo(lx + cos(ang + spread) * len, ly + sin(ang + spread) * len)
        path.close()
        fill.color = Color.argb(a((if (dark) 0.88f else 0.78f) * e), 6, 8, 20); c.drawPath(path, fill)
        path.fillType = Path.FillType.WINDING
        path.reset(); path.moveTo(lx, ly)
        path.lineTo(lx + cos(ang - spread) * len, ly + sin(ang - spread) * len); path.lineTo(lx + cos(ang + spread) * len, ly + sin(ang + spread) * len); path.close()
        fill.shader = RadialGradient(lx, ly, len * 0.6f, Color.argb(a(0.35f * e), 255, 250, 170), Color.argb(0, 255, 250, 170), Shader.TileMode.CLAMP)
        c.drawPath(path, fill); fill.shader = null
        fill.shader = RadialGradient(lx, ly, 40f * s, Color.argb(a(e), 255, 255, 200), Color.argb(0, 255, 255, 200), Shader.TileMode.CLAMP); c.drawCircle(lx, ly, 40f * s, fill); fill.shader = null
        // hidden hearts: light up inside the beam, and stay faintly lit once found
        for (i in 0 until 6) {
            val px = w * (0.1f + 0.8f * hs(i, 78)); val py = h * (0.1f + 0.5f * hs(i, 79))
            val pa = kotlin.math.atan2(py - ly, px - lx)
            var d = pa - ang; while (d > PI) d -= 2f * PI.toFloat(); while (d < -PI) d += 2f * PI.toFloat()
            val inBeam = (1f - abs(d) / spread).coerceIn(0f, 1f)
            val passed = if ((-170f + 160f * sweep) * PI.toFloat() / 180f > pa) 0.45f else 0f
            val lit = max(inBeam, passed) * e
            if (lit <= 0.01f) continue
            heartPath(path, px, py, (18f + 6f * sin(t * 5f + i)) * s)
            fill.color = Color.argb(a(lit), 255, 80, 130); c.drawPath(path, fill)
            fill.shader = RadialGradient(px, py, 50f * s, Color.argb(a(0.5f * lit), 255, 120, 170), Color.argb(0, 255, 120, 170), Shader.TileMode.CLAMP)
            c.drawCircle(px, py, 50f * s, fill); fill.shader = null
        }
    }

    /** Glowing heart: her little lights become one big heart in the middle of the screen; it pulses, then flies off the top. */
    private fun heartForYou(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float) {
        val gather = ss(0.1f, 0.4f, k)
        if (k < 0.1f || k > 0.98f) return
        val fly = ss(0.7f, 0.96f, k)
        val hx = w / 2f; val hy = h * 0.4f - fly * h * 0.6f
        val sz = min(w, h) * 0.22f * (0.3f + 0.7f * ss(0.3f, 0.55f, k)) * (1f + 0.06f * sin(t * 8f))
        for (i in 0 until 24) {   // lights streaming in from her
            val q = (gather + hs(i, 80) * 0.2f).coerceIn(0f, 1f)
            if (q >= 1f) continue
            val x = cx + (hx - cx) * q + 30f * s * sin(q * 6f + i); val y = cy - 40f * s + (hy - cy + 40f * s) * q
            fill.color = Color.argb(200, 255, 240, 120); c.drawCircle(x, y, 4f * s, fill)
        }
        if (k > 0.3f) {
            fill.shader = RadialGradient(hx, hy, sz * 2.4f, Color.argb(150, 255, 220, 90), Color.argb(0, 255, 220, 90), Shader.TileMode.CLAMP)
            c.drawCircle(hx, hy, sz * 2.4f, fill); fill.shader = null
            heartPath(path, hx, hy, sz); fill.color = Color.argb(240, 255, 210, 70); c.drawPath(path, fill)
            heartPath(path, hx - sz * 0.15f, hy - sz * 0.15f, sz * 0.45f); fill.color = Color.argb(150, 255, 255, 220); c.drawPath(path, fill)
            if (fly > 0f) for (i in 0 until 14) { val f = i / 13f
                star4(c, hx + 12f * s * sin(t * 6f + i), hy + f * fly * h * 0.5f + sz, (6f - 4f * f) * s, Color.argb(a(1f - f), 255, 240, 150)) }
        }
    }

    // ───────────── Angel ─────────────

    /** Healing sparkle: golden light washes over the whole screen, sparkles rise and little healing crosses float along the top. */
    private fun goldenHeal(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, cy: Float, s: Float) {
        val e = env(k, 0f, 1f, 0.12f)
        if (e <= 0.01f) return
        val rad = max(w, h) * 1.1f * ss(0.05f, 0.5f, k)
        if (rad > 1f) {
            fill.shader = RadialGradient(cx, cy - 60f * s, rad, intArrayOf(Color.argb(a(0.5f * e), 255, 230, 140), Color.argb(a(0.25f * e), 255, 220, 120), Color.argb(0, 255, 220, 120)),
                floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy - 60f * s, rad, fill); fill.shader = null
        }
        for (i in 0 until 40) {
            val f = (t * (0.1f + 0.1f * hs(i, 81)) + hs(i, 82)) % 1f
            val tw = 0.5f + 0.5f * sin(t * 6f + i)
            star4(c, w * hs(i, 83), h * (1f - f), (3f + 4f * tw) * s, Color.argb(a(e * tw), 255, 240, 170))
        }
        stroke.color = Color.argb(a(0.9f * e), 255, 255, 255); stroke.strokeWidth = 3f * s
        for (i in 0 until 8) {
            val x = w * (0.08f + 0.12f * i); val y = 22f * s + 6f * s * sin(t * 3f + i)
            val q = 7f * s * (0.7f + 0.3f * sin(t * 5f + i))
            c.drawLine(x - q, y, x + q, y, stroke); c.drawLine(x, y - q, x, y + q, stroke)
        }
        fill.shader = LinearGradient(0f, 0f, 0f, 50f * s, Color.argb(a(0.45f * e), 255, 240, 160), Color.argb(0, 255, 240, 160), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, 50f * s, fill); fill.shader = null
    }

    /** Halo spin: a big ring of halo light flies a loop round the whole screen and comes back over her head. */
    private fun haloOrbit(c: Canvas, w: Float, h: Float, k: Float, t: Float, ex: Float, ey: Float, s: Float) {
        val e = env(k, 0.1f, 0.92f, 0.08f)
        if (e <= 0.01f) return
        val q = ss(0.12f, 0.88f, k)
        val ang = q * 2f * PI.toFloat() - PI.toFloat() / 2f
        val rx = w * 0.36f; val ry = h * 0.3f
        val ocx = w / 2f; val ocy = h * 0.42f
        val lift = sin(q * PI.toFloat())
        val x = ex + (ocx + cos(ang) * rx - ex) * lift; val y = ey - 60f * s + (ocy + sin(ang) * ry - ey + 60f * s) * lift
        for (i in 1..10) {
            val qq = (q - i * 0.012f).coerceAtLeast(0f); val aa = qq * 2f * PI.toFloat() - PI.toFloat() / 2f; val ll = sin(qq * PI.toFloat())
            val tx = ex + (ocx + cos(aa) * rx - ex) * ll; val ty = ey - 60f * s + (ocy + sin(aa) * ry - ey + 60f * s) * ll
            fill.color = Color.argb(a(0.3f * e * (1f - i / 10f)), 255, 230, 120); c.drawCircle(tx, ty, (10f - i * 0.6f) * s, fill)
        }
        fill.shader = RadialGradient(x, y, 70f * s, Color.argb(a(0.5f * e), 255, 230, 120), Color.argb(0, 255, 230, 120), Shader.TileMode.CLAMP)
        c.drawCircle(x, y, 70f * s, fill); fill.shader = null
        stroke.color = Color.argb(a(e), 255, 215, 80); stroke.strokeWidth = 7f * s
        r.set(x - 40f * s, y - 12f * s, x + 40f * s, y + 12f * s); c.drawOval(r, stroke)
        stroke.color = Color.argb(a(e), 255, 250, 210); stroke.strokeWidth = 2.5f * s; c.drawOval(r, stroke)
    }

    // ───────────── Professor ─────────────

    /** Colour show: when the colours run, rainbow rings spread from his flask over the whole screen. */
    private fun rainbowWave(c: Canvas, w: Float, h: Float, k: Float, t: Float, hx: Float, hy: Float, s: Float) {
        val e = env(k, 0.35f, 1f, 0.1f)
        if (e <= 0.01f) return
        val colors = intArrayOf(Color.rgb(255, 60, 60), Color.rgb(255, 150, 30), Color.rgb(255, 230, 40), Color.rgb(60, 210, 90), Color.rgb(40, 150, 255), Color.rgb(150, 80, 255))
        val big = (w + h)
        for (i in 0 until 6) {
            val f = ((t * 0.35f + i / 6f) % 1f)
            stroke.color = col(colors[i], 0.35f * e * (1f - f)); stroke.strokeWidth = (30f + 30f * f) * s
            c.drawCircle(hx, hy, f * big * 0.7f, stroke)
        }
        veil(c, w, h, colors[((t * 1.2f).toInt()) % 6], 0.06f * e)
    }

    // ───────────── Pei Kutti ─────────────

    /** See-through: while she's almost invisible, glowing eyes blink open in one corner after another. */
    private fun cornerEyes(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float) {
        val e = env(k, 0.15f, 0.8f, 0.06f)
        if (e <= 0.01f) return
        veil(c, w, h, Color.rgb(20, 10, 40), 0.3f * e)
        val spots = arrayOf(floatArrayOf(0.12f, 0.12f), floatArrayOf(0.85f, 0.18f), floatArrayOf(0.15f, 0.7f), floatArrayOf(0.8f, 0.75f), floatArrayOf(0.5f, 0.1f))
        for ((i, p) in spots.withIndex()) {
            val st = 0.18f + i * 0.11f
            val on = env(k, st, st + 0.2f, 0.04f) * e
            if (on <= 0.01f) continue
            val blink = if (((t * 1.3f + i) % 2.2f) < 0.12f) 0.15f else 1f
            for (side in intArrayOf(-1, 1)) {
                val x = w * p[0] + side * 16f * s; val y = h * p[1]
                fill.shader = RadialGradient(x, y, 22f * s, Color.argb(a(0.6f * on), 160, 255, 220), Color.argb(0, 160, 255, 220), Shader.TileMode.CLAMP)
                c.drawCircle(x, y, 22f * s, fill); fill.shader = null
                fill.color = Color.argb(a(on), 230, 255, 245); r.set(x - 9f * s, y - 7f * s * blink, x + 9f * s, y + 7f * s * blink); c.drawOval(r, fill)
                fill.color = Color.argb(a(on), 20, 30, 40); c.drawCircle(x + 2f * s * sin(t * 1.5f), y, 3.5f * s * blink, fill)
            }
        }
    }

    // ───────────── Kutti Satan ─────────────

    /** Shadow clones: a red smoke puff wherever a clone pops in or melts away (the clones are [WideClones]). */
    private fun shadowPuffs(c: Canvas, w: Float, h: Float, k: Float, t: Float, cy: Float, s: Float) {
        for (i in 0 until WideClones.SATAN_SPOTS) {
            val (x, y) = WideClones.satanSpot(i, w, h, cy)
            for (st in floatArrayOf(0.08f, 0.82f)) {
                val q = ((k - st) / 0.12f).coerceIn(0f, 1f)
                if (q <= 0f || q >= 1f) continue
                for (j in 0 until 7) {
                    val ang = 2f * PI.toFloat() * j / 7f
                    fill.color = Color.argb(a(0.6f * (1f - q)), 200, 40, 50)
                    c.drawCircle(x + cos(ang) * q * 50f * s, y - 50f * s + sin(ang) * q * 40f * s, (14f + 10f * q) * s, fill)
                }
            }
        }
    }

    // ───────────── travelling powers ─────────────

    /** Night ride: a soft night falls, his lantern lights the path and dust kicks up behind Vellai's hooves. */
    private fun nightGallop(c: Canvas, w: Float, h: Float, ph: PowerPhase, k: Float, t: Float, cx: Float, cy: Float, hx: Float, hy: Float, s: Float, facing: Int) {
        val e = when (ph) { PowerPhase.DROOP -> ss(0f, 1f, k); PowerPhase.FLY -> 1f; else -> 1f - ss(0.6f, 1f, k) }
        if (e <= 0.01f) return
        fill.shader = RadialGradient(hx, hy, max(w, h) * 0.55f, intArrayOf(Color.argb(0, 8, 10, 30), Color.argb(a(0.3f * e), 8, 10, 30), Color.argb(a(0.6f * e), 8, 10, 30)),
            floatArrayOf(0f, 0.3f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, fill); fill.shader = null
        fill.shader = RadialGradient(hx, hy, 140f * s, Color.argb(a(0.45f * e), 255, 210, 110), Color.argb(0, 255, 210, 110), Shader.TileMode.CLAMP)
        c.drawCircle(hx, hy, 140f * s, fill); fill.shader = null
        r.set(cx - 150f * s, cy - 14f * s, cx + 150f * s, cy + 10f * s)
        fill.shader = RadialGradient(cx, cy, 150f * s, Color.argb(a(0.4f * e), 255, 210, 110), Color.argb(0, 255, 210, 110), Shader.TileMode.CLAMP)
        c.drawOval(r, fill); fill.shader = null
        if (ph == PowerPhase.FLY) for (i in 0 until 12) {
            val f = ((t * 2.5f + i / 12f) % 1f)
            val x = cx - facing * (30f + f * 160f) * s; val y = cy - 8f * s - f * 30f * s * hs(i, 84)
            fill.color = Color.argb(a(0.5f * (1f - f)), 200, 185, 160); c.drawCircle(x, y, (8f + 18f * f) * s, fill)
        }
        for (i in 0 until 20) {
            val tw = 0.5f + 0.5f * sin(t * 3f + i * 2f)
            fill.color = Color.argb(a(e * tw * 0.8f), 255, 255, 230); c.drawCircle(w * hs(i, 85), h * 0.35f * hs(i, 86), 1.6f * s, fill)
        }
    }

    /** Clumsy spin: dizzy stars ring the saucer, speed streaks trail it, and a "BONK" star bursts at every wall it hits. */
    private fun ufoBounce(c: Canvas, w: Float, h: Float, ph: PowerPhase, k: Float, t: Float, cx: Float, cy: Float, s: Float) {
        val my = cy - 60f * s
        if (ph == PowerPhase.FLY) {
            if (k < 0.14f) {   // the start of every leg is a bounce off a wall
                val q = k / 0.14f
                path.reset()
                for (i in 0 until 16) { val ang = i * PI.toFloat() / 8f; val rr = (if (i % 2 == 0) 60f else 34f) * s * (0.5f + q)
                    if (i == 0) path.moveTo(cx + cos(ang) * rr, my + sin(ang) * rr) else path.lineTo(cx + cos(ang) * rr, my + sin(ang) * rr) }
                path.close(); fill.color = Color.argb(a(1f - q), 255, 240, 90); c.drawPath(path, fill)
                text.style = Paint.Style.FILL; text.textSize = 22f * s; text.color = Color.argb(a(1f - q), 220, 50, 40); c.drawText("BONK", cx, my + 8f * s, text)
            }
            stroke.strokeWidth = 3f * s
            for (i in 0 until 6) {
                val ang = t * 9f + i * 1.05f
                stroke.color = Color.argb(120, 160, 255, 220)
                c.drawLine(cx + cos(ang) * 70f * s, my + sin(ang) * 30f * s, cx + cos(ang) * 110f * s, my + sin(ang) * 46f * s, stroke)
            }
        }
        val dz = if (ph == PowerPhase.FLY) 1f else 1f - ss(0.3f, 0.7f, k)
        if (dz > 0.01f) for (i in 0 until 5) {
            val ang = t * 6f + i * 1.256f
            star4(c, cx + cos(ang) * 46f * s, my - 50f * s + sin(ang) * 12f * s, 8f * s, Color.argb(a(dz), 255, 230, 80))
        }
    }

    /** Confetti rockets: the shoulder rockets streak to the top and burst; confetti rains over the whole screen. */
    private fun confettiRain(c: Canvas, w: Float, h: Float, ph: PowerPhase, k: Float, t: Float, cx: Float, cy: Float, s: Float) {
        if (ph == PowerPhase.CONFETTI && k < 0.4f) {
            val q = ss(0.08f, 0.4f, k)
            for (side in intArrayOf(-1, 1)) {
                val x = cx + side * (30f * s + q * w * 0.25f); val y = cy - 90f * s - q * (cy - h * 0.15f)
                stroke.color = Color.argb(200, 255, 220, 150); stroke.strokeWidth = 3f * s
                c.drawLine(x, y, x - side * 18f * s, y + 40f * s, stroke)
                fill.color = Color.rgb(255, 90, 60); c.drawCircle(x, y, 6f * s, fill)
            }
            return
        }
        val q = if (ph == PowerPhase.CONFETTI) ss(0.4f, 1f, k) * 0.7f else 0.7f + 0.3f * k
        val fade = if (ph == PowerPhase.POSE) 1f - ss(0.6f, 1f, k) else 1f
        val burst = if (ph == PowerPhase.CONFETTI) ss(0.4f, 0.5f, k) else 1f
        if (ph == PowerPhase.CONFETTI && k < 0.55f) {
            for (side in intArrayOf(-1, 1)) {
                val bx = w / 2f + side * w * 0.25f; val by = h * 0.15f
                for (i in 0 until 12) { val ang = i * PI.toFloat() / 6f
                    stroke.color = Color.argb(a(1f - burst), 255, 230, 120); stroke.strokeWidth = 3f * s
                    c.drawLine(bx + cos(ang) * burst * 20f * s, by + sin(ang) * burst * 20f * s, bx + cos(ang) * burst * 90f * s, by + sin(ang) * burst * 90f * s, stroke) }
            }
        }
        for (i in 0 until 80) {
            val start = hs(i, 87) * 0.3f
            val f = ((q - start) / 0.7f).coerceIn(0f, 1f)
            if (f <= 0f) continue
            val x = w * hs(i, 88) + 24f * s * sin(t * 2f + i)
            val y = h * 0.15f + f * h * 0.95f
            fill.color = Color.HSVToColor(a(fade), floatArrayOf(360f * hs(i, 89), 0.7f, 1f))
            c.save(); c.translate(x, y); c.rotate(t * 250f * (if (i % 2 == 0) 1f else -1f) + i * 17f)
            c.drawRect(-5f * s, -2.5f * s, 5f * s, 2.5f * s, fill); c.restore()
        }
    }
}
