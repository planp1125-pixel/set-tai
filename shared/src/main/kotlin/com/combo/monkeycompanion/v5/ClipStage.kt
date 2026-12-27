package com.combo.monkeycompanion.v5

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.SigStep
import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.Wear
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.MonkeyRig
import com.combo.monkeycompanion.rig.Pose
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * v10.120 one share clip, frame by frame: the character's own place ([ClipScene]), the character arriving its own way
 * and playing the line's reaction with its own body (character.fill, so every body adapts the moves), the line's
 * effect, and the caption wrapped to fit. Pure drawing (android.graphics), so the app encodes it and previews run on the JVM.
 */
class ClipStage(private val character: Character, wear: Wear?, val line: ClipLine) {
    private val wear: Wear = wear ?: Wear(character)
    val scene: ClipScene = ClipLines.scene(character.id)
    private val entry = ClipLines.entry(character.id)
    private val rig = MonkeyRig()
    private val target = Pose()
    private val cur = Pose()
    private val ctx = AnimContext()
    private val renderer = character.newRenderer().also { it.wear = this.wear }
    private var simulated = -1
    private var x = 0f
    private val sigs = HashMap<ClipMove, SigStep>()

    private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
    private val shadow = Paint(text).apply { color = Color.argb(170, 0, 0, 0) }
    private val headPt = FloatArray(2)

    private fun sigFor(m: ClipMove, secs: Float) = sigs.getOrPut(m) { SigStep(PowerPhase.POSE, secs, kind = m.kind) }

    /** The pose for frame [j] (frames must come in order; [advanceTo] replays from the start when asked to go back). */
    private fun step(j: Int) {
        val t = j / ClipScript.FPS.toFloat()
        val f = ClipScript.frame(j)
        val (m, local, secs) = ClipScript.moveAt(line, entry, t)
        m.gag?.let { ctx.gag = character.mapGag(it, wear) }
        ctx.stateSecs = secs
        val state: MonkeyState
        if (m.isSig) { ctx.sig = sigFor(m, secs); ctx.sigK = (local / secs).coerceIn(0f, 1f); ctx.sigFade = 1f; state = MonkeyState.POWER }
        else { ctx.sig = null; state = m.state }
        target.reset()
        character.fill(target, state, t, local, ctx, wear)
        if (j == 0) cur.set(target) else cur.blendToward(target, 1f - exp(-14f / ClipScript.FPS))
        x = if (entry.walks) f.walkX else 0f
    }

    private fun advanceTo(i: Int) {
        if (i < simulated) simulated = -1
        while (simulated < i) step(++simulated)
    }

    /** Draws frame [i] into [c] (ClipScript.W x ClipScript.H). */
    fun draw(c: Canvas, i: Int) {
        advanceTo(i)
        val f = ClipScript.frame(i)
        val w = ClipScript.W.toFloat(); val h = ClipScript.H.toFloat()
        ClipScenes.draw(c, scene, w, h, f.t, bg, p, path)

        val scale = 2.3f
        val ax = w * (0.5f + x); val ay = h * 0.8f + 4f
        rig.layout(cur, ax, ay, scale, 1f)
        renderer.draw(c, rig, cur, f.t)

        headPt[0] = 0f; headPt[1] = 0f; rig.head.mapPoints(headPt)
        val lineT = f.t - ClipScript.ENTRY
        if (lineT > 0f) ClipFxDraw.draw(c, line.fx, headPt[0], headPt[1] - 24f * scale, w, h, lineT, p, path, text)

        if (f.captionAlpha > 0f) drawCaption(c, w, f.captionAlpha)
        if (f.showLogo) {
            text.textSize = 22f; text.alpha = 235; shadow.textSize = 22f; shadow.alpha = 170
            c.drawText("made with PopPal", w / 2 + 2f, h - 28f, shadow); c.drawText("made with PopPal", w / 2, h - 30f, text)
        }
    }

    private fun drawCaption(c: Canvas, w: Float, a: Float) {
        val maxW = w - 44f
        var size = 34f
        var lines = ClipScript.wrap(line.text, maxW) { s -> text.textSize = size; text.measureText(s) }
        while (lines.size > 3 && size > 24f) { size -= 3f; lines = ClipScript.wrap(line.text, maxW) { s -> text.textSize = size; text.measureText(s) } }
        val lh = size * 1.22f
        val name = "— ${character.name}"
        val top = 58f
        val boxH = lines.size * lh + 40f
        p.style = Paint.Style.FILL; p.shader = null; p.color = Color.argb((105 * a).toInt(), 0, 0, 0)
        rect.set(12f, top - size - 2f, w - 12f, top - size + boxH + 8f); c.drawRoundRect(rect, 26f, 26f, p)
        text.alpha = (255 * a).toInt(); shadow.alpha = (170 * a).toInt()
        text.textSize = size; shadow.textSize = size
        lines.forEachIndexed { li, s -> val y = top + li * lh; c.drawText(s, w / 2 + 2f, y + 2f, shadow); c.drawText(s, w / 2, y, text) }
        text.textSize = 24f; shadow.textSize = 24f
        val ny = top + lines.size * lh + 8f
        c.drawText(name, w / 2 + 2f, ny + 2f, shadow); c.drawText(name, w / 2, ny, text)
    }

    fun frameCount() = ClipScript.FRAMES
}

/** The places a clip can play in. Simple shapes, a little motion from [t]. The floor line is at 80% of the height. */
object ClipScenes {
    private fun rgb(r: Int, g: Int, b: Int) = Color.rgb(r, g, b)
    private fun argb(a: Int, r: Int, g: Int, b: Int) = Color.argb(a, r, g, b)

    fun draw(c: Canvas, s: ClipScene, w: Float, h: Float, t: Float, bg: Paint, p: Paint, path: Path) {
        p.shader = null; p.style = Paint.Style.FILL; p.alpha = 255
        val g = h * 0.8f
        fun sky(vararg cols: Int) { bg.shader = LinearGradient(0f, 0f, 0f, g, cols, null, Shader.TileMode.CLAMP); c.drawRect(0f, 0f, w, g + 2f, bg) }
        fun ground(top: Int, base: Int, lip: Int = top) {
            p.shader = null; p.color = base; c.drawRect(0f, g, w, h, p); p.color = lip; c.drawRect(0f, g, w, g + 14f, p)
        }
        fun stars(n: Int, maxY: Float, seed: Int = 7) {
            for (k in 0 until n) {
                val sx = ((k * 73 + seed * 31) % 97) / 97f * w; val sy = ((k * 41 + seed * 17) % 89) / 89f * maxY
                val tw = 0.55f + 0.45f * sin(t * 3f + k * 1.7f)
                p.color = argb((230 * tw).toInt(), 255, 250, 220); c.drawCircle(sx, sy, 1.6f + (k % 3), p)
            }
        }
        fun moon(cx: Float, cy: Float, r: Float) {
            p.shader = RadialGradient(cx, cy, r * 2.6f, intArrayOf(argb(110, 255, 244, 200), argb(0, 255, 244, 200)), null, Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, r * 2.6f, p); p.shader = null
            p.color = rgb(0xFF, 0xF3, 0xC4); c.drawCircle(cx, cy, r, p)
            p.color = argb(60, 0xC8, 0xB0, 0x70); c.drawCircle(cx - r * 0.3f, cy - r * 0.2f, r * 0.18f, p); c.drawCircle(cx + r * 0.25f, cy + r * 0.3f, r * 0.12f, p)
        }
        fun cloud(cx: Float, cy: Float, k: Float, col: Int = argb(235, 255, 255, 255)) {
            p.color = col; c.drawCircle(cx, cy, 26f * k, p); c.drawCircle(cx + 28f * k, cy - 10f * k, 32f * k, p)
            c.drawCircle(cx + 60f * k, cy, 24f * k, p); c.drawRoundRect(cx - 20f * k, cy, cx + 80f * k, cy + 22f * k, 12f * k, 12f * k, p)
        }
        fun wrapX(x: Float) = ((x % (w + 200f)) + w + 200f) % (w + 200f) - 100f
        fun tree(x: Float, base: Float, k: Float, leaf: Int, trunk: Int) {
            p.color = trunk; c.drawRect(x - 9f * k, base - 90f * k, x + 9f * k, base, p)
            p.color = leaf; c.drawCircle(x, base - 110f * k, 48f * k, p); c.drawCircle(x - 34f * k, base - 88f * k, 34f * k, p); c.drawCircle(x + 34f * k, base - 88f * k, 34f * k, p)
        }
        fun palm(x: Float, base: Float, k: Float, col: Int) {
            p.color = col; p.style = Paint.Style.STROKE; p.strokeWidth = 12f * k
            path.reset(); path.moveTo(x, base); path.quadTo(x + 22f * k, base - 110f * k, x + 8f * k, base - 210f * k); c.drawPath(path, p)
            p.strokeWidth = 9f * k
            for (a in 0 until 5) {
                val ang = -PI.toFloat() * (0.1f + a * 0.2f) + 0.05f * sin(t * 1.5f + a)
                path.reset(); path.moveTo(x + 8f * k, base - 210f * k)
                path.quadTo(x + 8f * k + 50f * k * cos(ang), base - 230f * k + 40f * k * sin(ang), x + 8f * k + 90f * k * cos(ang), base - 190f * k - 10f * k * sin(ang))
                c.drawPath(path, p)
            }
            p.style = Paint.Style.FILL
        }
        when (s) {
            ClipScene.JUNGLE -> {
                sky(rgb(0x9F, 0xE2, 0xFF), rgb(0xC8, 0xF0, 0xC0))
                p.color = argb(200, 0xFF, 0xE0, 0x6A); c.drawCircle(w * 0.82f, h * 0.3f, 40f, p)
                p.color = rgb(0x5C, 0xA8, 0x4E); c.drawCircle(w * 0.15f, h * 0.84f, 220f, p); c.drawCircle(w * 0.9f, h * 0.86f, 200f, p)
                p.color = rgb(0x2F, 0x7A, 0x34)
                for (k in 0 until 6) {
                    val x = (k + 0.5f) * w / 6f; val sway = 10f * sin(t * 1.5f + k)
                    p.style = Paint.Style.STROKE; p.strokeWidth = 5f; path.reset(); path.moveTo(x, 0f); path.quadTo(x + sway, 90f + k * 14f, x - sway * 0.5f, 150f + k * 22f); c.drawPath(path, p)
                    p.style = Paint.Style.FILL; c.drawOval(x - sway * 0.5f - 14f, 140f + k * 22f, x - sway * 0.5f + 14f, 166f + k * 22f, p)
                }
                ground(0, rgb(0x5B, 0x3A, 0x1E), rgb(0x7A, 0xB8, 0x3A))
            }
            ClipScene.NIGHT_VILLAGE -> {
                sky(rgb(0x0E, 0x14, 0x38), rgb(0x23, 0x2E, 0x5E), rgb(0x3A, 0x4A, 0x6E))
                stars(40, g * 0.55f); moon(w * 0.8f, h * 0.3f, 32f)
                // huts and palms in silhouette
                p.color = rgb(0x16, 0x1C, 0x36)
                palm(w * 0.12f, g - 10f, 1.0f, rgb(0x16, 0x1C, 0x36)); palm(w * 0.9f, g - 6f, 0.85f, rgb(0x16, 0x1C, 0x36))
                for ((hx, hw) in listOf(w * 0.3f to 110f, w * 0.68f to 130f)) {
                    p.color = rgb(0x1B, 0x22, 0x40); c.drawRect(hx - hw / 2, g - 80f, hx + hw / 2, g, p)
                    path.reset(); path.moveTo(hx - hw / 2 - 18f, g - 78f); path.lineTo(hx, g - 140f); path.lineTo(hx + hw / 2 + 18f, g - 78f); path.close()
                    p.color = rgb(0x26, 0x2C, 0x4C); c.drawPath(path, p)
                    p.color = argb((160 + 60 * sin(t * 2f + hx)).toInt().coerceIn(0, 255), 0xFF, 0xC8, 0x5A); c.drawRect(hx + 14f, g - 58f, hx + 34f, g - 36f, p)
                }
                for (k in 0 until 7) { // fireflies
                    val fx = (w * ((k * 0.137f + t * 0.03f * (1 + k % 3)) % 1f)); val fy = g - 30f - 60f * ((k * 0.31f) % 1f) + 10f * sin(t * 2f + k)
                    p.color = argb((140 + 110 * sin(t * 4f + k)).toInt().coerceIn(0, 255), 0xFF, 0xF0, 0x80); c.drawCircle(fx, fy, 3.2f, p)
                }
                ground(0, rgb(0x3A, 0x2A, 0x22), rgb(0x4A, 0x5A, 0x3A))
            }
            ClipScene.NIGHT_SKY -> {
                sky(rgb(0x12, 0x0C, 0x30), rgb(0x36, 0x1A, 0x58), rgb(0x6A, 0x2C, 0x5E))
                stars(36, g * 0.6f, 3)
                for (b in 0 until 3) { // fireworks, each bursting in turn
                    val ph = ((t + b * 0.7f) % 2.1f) / 2.1f
                    val cx = w * (0.2f + 0.3f * b); val cy = h * (0.18f + 0.07f * (b % 2))
                    val col = intArrayOf(rgb(0xFF, 0xD2, 0x4A), rgb(0xFF, 0x6A, 0xB0), rgb(0x6A, 0xE0, 0xFF))[b]
                    p.style = Paint.Style.STROKE; p.strokeWidth = 4f; p.color = col; p.alpha = (255 * (1f - ph)).toInt()
                    for (r in 0 until 12) { val a = r * PI.toFloat() / 6f; val r0 = 70f * ph; val r1 = r0 + 18f
                        c.drawLine(cx + r0 * cos(a), cy + r0 * sin(a), cx + r1 * cos(a), cy + r1 * sin(a), p) }
                    p.style = Paint.Style.FILL; p.alpha = 255
                }
                p.color = rgb(0x1E, 0x14, 0x34)
                for (k in 0 until 7) { val bx = k * w / 6f - 20f; val bh = 70f + 40f * ((k * 37) % 5) / 4f; c.drawRect(bx, g - bh, bx + w / 6f - 6f, g, p) }
                p.color = argb(200, 0xFF, 0xD8, 0x7A)
                for (k in 0 until 14) { val bx = (k * 37 % 100) / 100f * w; val by = g - 20f - (k * 23 % 60); c.drawRect(bx, by, bx + 8f, by + 10f, p) }
                ground(0, rgb(0x2A, 0x22, 0x3A), rgb(0x3E, 0x34, 0x52))
            }
            ClipScene.STAGE -> {
                sky(rgb(0x2A, 0x10, 0x18), rgb(0x46, 0x16, 0x22))
                p.shader = RadialGradient(w / 2, g - 60f, w * 0.7f, intArrayOf(argb(150, 0xFF, 0xF0, 0xC0), argb(0, 0xFF, 0xF0, 0xC0)), null, Shader.TileMode.CLAMP)
                path.reset(); path.moveTo(w / 2 - 50f, 0f); path.lineTo(w / 2 + 50f, 0f); path.lineTo(w / 2 + 190f, g + 30f); path.lineTo(w / 2 - 190f, g + 30f); path.close(); c.drawPath(path, p)
                p.shader = null
                for (side in 0..1) { // curtains with folds
                    for (k in 0 until 4) {
                        val x0 = if (side == 0) k * 22f else w - (k + 1) * 22f
                        p.color = if (k % 2 == 0) rgb(0xB0, 0x1E, 0x2E) else rgb(0x8E, 0x14, 0x24)
                        path.reset(); path.moveTo(x0, 0f); path.lineTo(x0 + 22f, 0f); path.lineTo(x0 + 22f + (if (side == 0) -1 else 1) * 6f * sin(t + k), g); path.lineTo(x0, g); path.close(); c.drawPath(path, p)
                    }
                }
                p.color = rgb(0xC2, 0x24, 0x34); c.drawRect(0f, 0f, w, 40f, p)
                p.color = rgb(0xE8, 0xB8, 0x4A); for (k in 0 until 12) c.drawCircle(k * w / 11f, 42f, 7f, p)
                ground(0, rgb(0x7A, 0x4A, 0x26), rgb(0x9A, 0x62, 0x34))
                p.color = argb(70, 0, 0, 0); for (k in 1 until 6) c.drawRect(0f, g + 14f + k * 26f, w, g + 16f + k * 26f, p)
                for (k in 0 until 5) { val fx = w * (0.1f + 0.2f * k); p.color = argb((180 + 70 * sin(t * 5f + k)).toInt().coerceIn(0, 255), 0xFF, 0xD8, 0x6A); c.drawCircle(fx, g + 6f, 6f, p) }
            }
            ClipScene.LAB -> {
                sky(rgb(0xD8, 0xEE, 0xEA), rgb(0xBC, 0xDE, 0xDA))
                p.color = rgb(0x2E, 0x4A, 0x40); c.drawRoundRect(40f, 230f, 250f, 370f, 10f, 10f, p) // chalkboard
                p.color = rgb(0x8A, 0x62, 0x3A); p.style = Paint.Style.STROKE; p.strokeWidth = 6f; c.drawRoundRect(40f, 230f, 250f, 370f, 10f, 10f, p); p.style = Paint.Style.FILL
                p.color = argb(220, 255, 255, 255); p.textSize = 26f; p.textAlign = Paint.Align.LEFT; p.typeface = Typeface.DEFAULT_BOLD
                c.drawText("H2O + ?", 62f, 276f, p); c.drawText("E = mc²", 62f, 316f, p); c.drawText("☕ = 💡", 62f, 354f, p)
                p.color = rgb(0x9A, 0x70, 0x48); c.drawRect(280f, 280f, w - 20f, 290f, p); c.drawRect(280f, 370f, w - 20f, 380f, p)
                val cols = intArrayOf(rgb(0x6A, 0xD0, 0x7A), rgb(0xFF, 0x8A, 0x6A), rgb(0x6A, 0x9A, 0xFF), rgb(0xE0, 0x6A, 0xE0))
                for (k in 0 until 4) {
                    val fx = 300f + k * 42f; p.color = argb(150, 0xE8, 0xF6, 0xF8); c.drawRect(fx, 230f, fx + 22f, 280f, p)
                    p.color = cols[k]; c.drawRect(fx, 252f + 6f * sin(t * 2f + k), fx + 22f, 280f, p)
                    p.color = cols[(k + 1) % 4]; c.drawCircle(fx + 11f, 358f, 12f, p); p.color = argb(150, 0xE8, 0xF6, 0xF8); c.drawRect(fx + 6f, 328f, fx + 16f, 348f, p)
                    val by = 325f - ((t * 30f + k * 13f) % 40f); p.color = argb(160, 255, 255, 255); c.drawCircle(fx + 11f + 3f * sin(t * 4f + k), by, 3f, p)
                }
                ground(0, rgb(0x5E, 0x6C, 0x78), rgb(0x8C, 0x9A, 0xA6))
                p.color = argb(50, 255, 255, 255); for (k in 0 until 8) c.drawRect(k * w / 8f, g + 14f, k * w / 8f + 2f, h, p)
            }
            ClipScene.STREET -> {
                sky(rgb(0xFF, 0xD6, 0xA8), rgb(0xFF, 0xC0, 0x9A))
                val wallTop = 120f
                p.color = rgb(0xB8, 0x5A, 0x44); c.drawRect(0f, wallTop, w, g, p)
                p.color = rgb(0x9A, 0x48, 0x36)
                var row = 0; var y = wallTop
                while (y < g) { c.drawRect(0f, y, w, y + 2f, p); var x = if (row % 2 == 0) 0f else 30f; while (x < w) { c.drawRect(x, y, x + 2f, y + 26f, p); x += 60f }; y += 26f; row++ }
                val blobs = intArrayOf(rgb(0xFF, 0x4A, 0x9A), rgb(0x4A, 0xD8, 0xFF), rgb(0xFF, 0xE0, 0x3A), rgb(0x7A, 0xF0, 0x6A))
                for (k in 0 until 4) { p.color = argb(210, Color.red(blobs[k]), Color.green(blobs[k]), Color.blue(blobs[k])); c.drawCircle(60f + k * 120f, 260f + 60f * (k % 2), 46f, p); c.drawCircle(96f + k * 120f, 290f + 60f * (k % 2), 30f, p) }
                p.color = argb(230, 255, 255, 255); p.textSize = 54f; p.textAlign = Paint.Align.CENTER; p.typeface = Typeface.DEFAULT_BOLD
                p.textSize = 40f; c.drawText("POP!", w * 0.84f, 300f, p)
                ground(0, rgb(0x6E, 0x6E, 0x74), rgb(0x9A, 0x9A, 0xA0))
                p.color = argb(60, 0, 0, 0); for (k in 0 until 6) c.drawRect(k * w / 5f, g + 14f, k * w / 5f + 3f, g + 60f, p)
            }
            ClipScene.CITY -> {
                sky(rgb(0x8C, 0xD2, 0xFF), rgb(0xD8, 0xF0, 0xFF))
                cloud(wrapX(40f + t * 18f), 250f, 0.9f); cloud(wrapX(300f + t * 12f), 320f, 0.7f)
                val cols = intArrayOf(rgb(0x5A, 0x6E, 0x9A), rgb(0x7A, 0x86, 0xB0), rgb(0x4A, 0x5C, 0x86))
                for (k in 0 until 7) {
                    val bx = k * 72f - 10f; val bh = 180f + ((k * 53) % 5) * 45f
                    p.color = cols[k % 3]; c.drawRect(bx, g - bh, bx + 64f, g, p)
                    p.color = argb(200, 0xFF, 0xF2, 0xB0)
                    var wy = g - bh + 16f; while (wy < g - 20f) { c.drawRect(bx + 10f, wy, bx + 24f, wy + 14f, p); c.drawRect(bx + 38f, wy, bx + 52f, wy + 14f, p); wy += 34f }
                }
                ground(0, rgb(0x44, 0x46, 0x50), rgb(0x8A, 0x8C, 0x96))
                p.color = rgb(0xF0, 0xE0, 0x6A); for (k in 0 until 6) c.drawRect(k * 90f + 10f, g + 70f, k * 90f + 60f, g + 78f, p)
            }
            ClipScene.SPACE -> {
                sky(rgb(0x06, 0x04, 0x18), rgb(0x1A, 0x10, 0x3E), rgb(0x2E, 0x1A, 0x5A))
                stars(60, g, 11)
                p.color = rgb(0xE0, 0x8A, 0x4A); c.drawCircle(w * 0.2f, h * 0.31f, 40f, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 6f; p.color = rgb(0xF6, 0xD2, 0x8A); c.drawOval(w * 0.2f - 72f, h * 0.31f - 13f, w * 0.2f + 72f, h * 0.31f + 13f, p); p.style = Paint.Style.FILL
                p.color = rgb(0x3A, 0x8A, 0xE8); c.drawCircle(w * 0.84f, h * 0.44f, 22f, p); p.color = rgb(0x5A, 0xC8, 0x6A); c.drawCircle(w * 0.84f - 6f, h * 0.44f - 4f, 9f, p)
                val sx = wrapX(t * 140f); p.color = argb(220, 255, 255, 255); c.drawLine(sx, 250f, sx - 40f, 230f, p.apply { strokeWidth = 3f })
                ground(0, rgb(0x6A, 0x6A, 0x7A), rgb(0x8E, 0x8E, 0x9E))
                p.color = rgb(0x5A, 0x5A, 0x6A); c.drawOval(60f, g + 40f, 140f, g + 64f, p); c.drawOval(300f, g + 90f, 420f, g + 120f, p); c.drawOval(200f, g + 30f, 240f, g + 44f, p)
            }
            ClipScene.BEACH -> {
                sky(rgb(0x7A, 0xD0, 0xFF), rgb(0xD0, 0xF2, 0xFF))
                p.color = rgb(0xFF, 0xE2, 0x5A); c.drawCircle(w * 0.8f, h * 0.28f, 44f, p)
                cloud(wrapX(60f + t * 14f), 300f, 0.8f)
                val sea = g - 120f
                p.color = rgb(0x2A, 0x9A, 0xD8); c.drawRect(0f, sea, w, g, p)
                p.color = argb(200, 255, 255, 255); p.style = Paint.Style.STROKE; p.strokeWidth = 4f
                for (r in 0 until 3) { path.reset(); var x = 0f; path.moveTo(0f, sea + 20f + r * 32f)
                    while (x <= w) { path.lineTo(x, sea + 20f + r * 32f + 6f * sin(x / 30f + t * 3f + r)); x += 12f }; c.drawPath(path, p) }
                p.style = Paint.Style.FILL
                palm(w * 0.1f, g + 6f, 1f, rgb(0x3A, 0x7A, 0x3A))
                ground(0, rgb(0xF0, 0xD2, 0x8E), rgb(0xF6, 0xE0, 0xA6))
                p.color = rgb(0xFF, 0x8A, 0x8A); c.drawCircle(380f, g + 60f, 10f, p); p.color = rgb(0xFF, 0xD0, 0x6A); c.drawCircle(90f, g + 100f, 8f, p)
            }
            ClipScene.UNDERWATER -> {
                bg.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(rgb(0x4A, 0xC8, 0xF0), rgb(0x1A, 0x6A, 0xB0), rgb(0x0E, 0x3A, 0x78)), null, Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w, h, bg)
                for (k in 0 until 4) { p.color = argb(40, 255, 255, 255)
                    path.reset(); val x0 = 60f + k * 110f + 20f * sin(t * 0.7f + k); path.moveTo(x0, 0f); path.lineTo(x0 + 40f, 0f); path.lineTo(x0 + 120f, g); path.lineTo(x0 + 50f, g); path.close(); c.drawPath(path, p) }
                for (k in 0 until 2) { // fish
                    val fx = wrapX(k * 260f + t * (50f + 20f * k)); val fy = 230f + k * 140f
                    p.color = if (k == 0) rgb(0xFF, 0x9A, 0x3A) else rgb(0xFF, 0xD8, 0x4A); c.drawOval(fx - 24f, fy - 12f, fx + 24f, fy + 12f, p)
                    path.reset(); path.moveTo(fx - 20f, fy); path.lineTo(fx - 40f, fy - 14f); path.lineTo(fx - 40f, fy + 14f); path.close(); c.drawPath(path, p)
                    p.color = Color.BLACK; c.drawCircle(fx + 12f, fy - 3f, 3f, p)
                }
                p.style = Paint.Style.STROKE; p.strokeWidth = 10f; p.color = rgb(0x2E, 0x9A, 0x4E)
                for (k in 0 until 5) { val sx = 30f + k * 105f; path.reset(); path.moveTo(sx, h); path.quadTo(sx + 20f * sin(t * 1.4f + k), g - 40f, sx - 10f + 16f * sin(t * 1.2f + k), g - 110f - 20f * (k % 2)); c.drawPath(path, p) }
                p.style = Paint.Style.FILL
                p.color = rgb(0xE8, 0xD0, 0x96); c.drawRect(0f, g + 6f, w, h, p)
                p.color = argb(150, 255, 255, 255); for (k in 0 until 10) { val by = h - ((t * 60f + k * 83f) % h); c.drawCircle(30f + k * 47f + 6f * sin(t * 2f + k), by, 4f + k % 3 * 2f, p) }
            }
            ClipScene.SKY -> {
                sky(rgb(0x9A, 0xD8, 0xFF), rgb(0xFF, 0xE6, 0xF2))
                p.style = Paint.Style.STROKE; p.strokeWidth = 12f
                val rc = intArrayOf(rgb(0xFF, 0x8A, 0x8A), rgb(0xFF, 0xD2, 0x6A), rgb(0x8A, 0xE0, 0x8A), rgb(0x8A, 0xB8, 0xFF))
                for (k in 0 until 4) { p.color = argb(120, Color.red(rc[k]), Color.green(rc[k]), Color.blue(rc[k])); val r = 260f - k * 12f; c.drawArc(RectF(w / 2 - r, g - r * 0.9f, w / 2 + r, g + r * 1.1f), 180f, 180f, false, p) }
                p.style = Paint.Style.FILL
                cloud(wrapX(30f + t * 16f), 250f, 0.9f); cloud(wrapX(280f + t * 10f), 330f, 0.8f); cloud(wrapX(160f + t * 22f), 360f, 0.6f)
                p.color = rgb(0xFF, 0xFF, 0xFF); c.drawRect(0f, g + 10f, w, h, p)
                for (k in 0 until 9) c.drawCircle(k * 60f, g + 14f, 34f, p)
                p.color = rgb(0xE6, 0xEE, 0xFA); c.drawRect(0f, g + 60f, w, h, p)
            }
            ClipScene.CIRCUS -> {
                sky(rgb(0x5A, 0x14, 0x22), rgb(0x8A, 0x22, 0x30))
                for (k in 0 until 10) { p.color = if (k % 2 == 0) rgb(0xE8, 0x3A, 0x4A) else rgb(0xFF, 0xF4, 0xE8)
                    path.reset(); path.moveTo(w / 2, -40f); path.lineTo(k * w / 9f - w / 18f, g); path.lineTo((k + 1) * w / 9f - w / 18f, g); path.close(); c.drawPath(path, p) }
                p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = rgb(0x6A, 0x4A, 0x3A); c.drawLine(0f, 200f, w, 220f, p); p.style = Paint.Style.FILL
                val fc = intArrayOf(rgb(0x4A, 0x9A, 0xFF), rgb(0xFF, 0xD2, 0x3A), rgb(0x5A, 0xD0, 0x6A))
                for (k in 0 until 9) { val fx = k * w / 8f; val fy = 200f + 20f * fx / w; p.color = fc[k % 3]
                    path.reset(); path.moveTo(fx, fy); path.lineTo(fx + 40f, fy + 2f); path.lineTo(fx + 20f, fy + 34f + 3f * sin(t * 3f + k)); path.close(); c.drawPath(path, p) }
                p.shader = RadialGradient(w / 2, g, w * 0.6f, intArrayOf(argb(120, 255, 248, 200), argb(0, 255, 248, 200)), null, Shader.TileMode.CLAMP); c.drawRect(0f, 0f, w, h, p); p.shader = null
                ground(0, rgb(0xC8, 0x8A, 0x4A), rgb(0xE0, 0xA8, 0x5A))
                p.color = rgb(0xB0, 0x2A, 0x3A); p.style = Paint.Style.STROKE; p.strokeWidth = 10f; c.drawOval(30f, g + 20f, w - 30f, g + 140f, p); p.style = Paint.Style.FILL
            }
            ClipScene.KOLAM_YARD -> {
                sky(rgb(0xFF, 0xD8, 0x9A), rgb(0xFF, 0xEC, 0xC8))
                p.color = rgb(0xF6, 0xE4, 0xC2); c.drawRect(0f, 150f, w, g, p)
                p.color = rgb(0x8A, 0x52, 0x2E); c.drawRect(w / 2 - 70f, g - 250f, w / 2 + 70f, g, p)
                p.color = rgb(0xA8, 0x6A, 0x3A); c.drawRect(w / 2 - 58f, g - 238f, w / 2 - 4f, g, p); c.drawRect(w / 2 + 4f, g - 238f, w / 2 + 58f, g, p)
                p.color = rgb(0x3A, 0x9A, 0x3A) // mango leaf thoranam
                for (k in 0 until 9) { val lx = w / 2 - 80f + k * 20f; path.reset(); path.moveTo(lx, g - 256f); path.quadTo(lx + 10f, g - 230f + 3f * sin(t * 2f + k), lx, g - 214f); path.quadTo(lx - 10f, g - 230f, lx, g - 256f); c.drawPath(path, p) }
                p.color = rgb(0xE0, 0x3A, 0x5A); c.drawRect(w / 2 - 84f, g - 262f, w / 2 + 84f, g - 254f, p)
                p.color = rgb(0xD8, 0x5A, 0x2A); c.drawRect(0f, g - 24f, w, g, p) // red stripe at the base of the wall
                ground(0, rgb(0xB8, 0x86, 0x52), rgb(0xC8, 0x96, 0x62))
                p.style = Paint.Style.STROKE; p.strokeWidth = 4f; p.color = argb(235, 255, 255, 255)
                val kx = w / 2; val ky = g + 80f
                for (k in 0 until 8) { val a = k * PI.toFloat() / 4f; c.drawCircle(kx + 52f * cos(a), ky + 22f * sin(a), 16f, p) }
                c.drawOval(kx - 90f, ky - 36f, kx + 90f, ky + 36f, p)
                p.style = Paint.Style.FILL; p.color = rgb(0xFF, 0x5A, 0x8A); c.drawCircle(kx, ky, 10f, p)
            }
            ClipScene.SPOOKY -> {
                sky(rgb(0x2A, 0x14, 0x4A), rgb(0x5A, 0x2A, 0x7A), rgb(0x8A, 0x4A, 0x8A))
                stars(24, g * 0.45f, 5); moon(w * 0.2f, h * 0.3f, 38f)
                p.color = rgb(0x1E, 0x10, 0x30)
                c.drawRect(w * 0.6f, g - 230f, w * 0.92f, g, p)
                path.reset(); path.moveTo(w * 0.56f, g - 226f); path.lineTo(w * 0.76f, g - 320f); path.lineTo(w * 0.96f, g - 226f); path.close(); c.drawPath(path, p)
                p.color = argb((170 + 80 * sin(t * 6f)).toInt().coerceIn(0, 255), 0xFF, 0xC8, 0x4A); c.drawRect(w * 0.68f, g - 180f, w * 0.72f, g - 150f, p); c.drawRect(w * 0.8f, g - 120f, w * 0.84f, g - 90f, p)
                p.color = rgb(0x1E, 0x10, 0x30); p.style = Paint.Style.STROKE; p.strokeWidth = 4f
                for (k in 0 until 3) { // bats
                    val bx = wrapX(k * 170f + t * 60f); val by = 170f + k * 50f + 12f * sin(t * 3f + k); val flap = 10f * sin(t * 14f + k)
                    path.reset(); path.moveTo(bx - 20f, by - flap); path.quadTo(bx - 10f, by - 6f, bx, by); path.quadTo(bx + 10f, by - 6f, bx + 20f, by - flap); c.drawPath(path, p)
                }
                p.style = Paint.Style.FILL
                ground(0, rgb(0x2E, 0x1E, 0x40), rgb(0x44, 0x2E, 0x5A))
                p.color = rgb(0xF0, 0x8A, 0x2A); c.drawOval(60f, g - 10f, 120f, g + 36f, p); p.color = rgb(0x3A, 0x7A, 0x2A); c.drawRect(86f, g - 22f, 94f, g - 8f, p)
            }
            ClipScene.PARK -> {
                sky(rgb(0x8A, 0xD4, 0xFF), rgb(0xDA, 0xF4, 0xFF))
                cloud(wrapX(50f + t * 14f), 300f, 0.8f)
                p.color = argb(200, 0xFF, 0xE0, 0x6A); c.drawCircle(w * 0.84f, h * 0.29f, 36f, p)
                p.color = rgb(0x7A, 0xC4, 0x6A); c.drawCircle(w * 0.25f, g + 160f, 260f, p); c.drawCircle(w * 0.85f, g + 180f, 240f, p)
                tree(w * 0.12f, g, 1f, rgb(0x3E, 0x9A, 0x4A), rgb(0x7A, 0x52, 0x32)); tree(w * 0.88f, g, 1.15f, rgb(0x4A, 0xAA, 0x52), rgb(0x7A, 0x52, 0x32))
                ground(0, rgb(0x5A, 0xA8, 0x4A), rgb(0x76, 0xC2, 0x5A))
                val fc = intArrayOf(rgb(0xFF, 0x6A, 0x8A), rgb(0xFF, 0xD2, 0x4A), rgb(0xFF, 0xFF, 0xFF))
                for (k in 0 until 8) { p.color = fc[k % 3]; c.drawCircle(20f + k * 60f, g + 40f + 30f * (k % 3), 7f, p) }
            }
            ClipScene.HOME -> {
                sky(rgb(0xFF, 0xE8, 0xD0), rgb(0xFF, 0xDA, 0xBC))
                p.color = rgb(0x9A, 0xD8, 0xFF); c.drawRect(60f, 230f, 210f, 400f, p)
                p.color = rgb(0xFF, 0xFF, 0xFF); c.drawRect(132f, 230f, 138f, 400f, p); c.drawRect(60f, 312f, 210f, 318f, p)
                p.color = rgb(0xE8, 0x6A, 0x6A); c.drawRect(40f, 220f, 76f, 420f, p); c.drawRect(194f, 220f, 230f, 420f, p)
                p.color = rgb(0x8A, 0x5A, 0x3A); c.drawRect(290f, 250f, 410f, 340f, p); p.color = rgb(0xFF, 0xD2, 0x6A); c.drawRect(300f, 260f, 400f, 330f, p)
                p.color = rgb(0xFF, 0x8A, 0x4A); c.drawCircle(350f, 295f, 22f, p)
                p.color = rgb(0x6A, 0x7A, 0xD8); c.drawRoundRect(250f, g - 110f, w - 10f, g - 10f, 26f, 26f, p); c.drawRoundRect(240f, g - 150f, w + 10f, g - 80f, 30f, 30f, p)
                ground(0, rgb(0xB8, 0x7E, 0x4E), rgb(0xCC, 0x92, 0x5E))
                p.color = argb(50, 0, 0, 0); for (k in 0 until 6) c.drawRect(0f, g + 14f + k * 24f, w, g + 16f + k * 24f, p)
            }
            ClipScene.DESERT -> {
                sky(rgb(0xFF, 0x9A, 0x5A), rgb(0xFF, 0xD2, 0x8A))
                p.color = argb(230, 0xFF, 0xF0, 0xA0); c.drawCircle(w * 0.72f, h * 0.31f, 54f, p)
                p.color = rgb(0xE8, 0xA8, 0x5A); path.reset(); path.moveTo(0f, g - 60f); path.quadTo(w * 0.3f, g - 160f, w * 0.6f, g - 50f); path.quadTo(w * 0.85f, g - 120f, w, g - 70f); path.lineTo(w, g); path.lineTo(0f, g); path.close(); c.drawPath(path, p)
                p.color = rgb(0xC8, 0x8A, 0x4A); path.reset(); path.moveTo(w * 0.62f, g - 50f); path.lineTo(w * 0.76f, g - 190f); path.lineTo(w * 0.9f, g - 50f); path.close(); c.drawPath(path, p)
                palm(w * 0.12f, g + 4f, 0.9f, rgb(0x4A, 0x7A, 0x3A))
                ground(0, rgb(0xE6, 0xB8, 0x6A), rgb(0xF0, 0xC8, 0x7A))
                p.color = rgb(0xF6, 0xD2, 0x4A); for (k in 0 until 5) c.drawCircle(80f + k * 80f, g + 50f + 20f * (k % 2), 6f, p)
            }
        }
        p.shader = null; bg.shader = null; p.alpha = 255; p.style = Paint.Style.FILL
    }
}

/** The line's effect round the head at ([hx],[hy]); [t] seconds into the line. */
object ClipFxDraw {
    private fun heart(path: Path, x: Float, y: Float, s: Float) {
        path.reset(); path.moveTo(x, y + s * 0.9f)
        path.cubicTo(x - s * 1.4f, y - s * 0.1f, x - s * 0.7f, y - s * 1.1f, x, y - s * 0.35f)
        path.cubicTo(x + s * 0.7f, y - s * 1.1f, x + s * 1.4f, y - s * 0.1f, x, y + s * 0.9f); path.close()
    }
    private fun star(path: Path, x: Float, y: Float, r: Float, points: Int, inner: Float, rot: Float) {
        path.reset()
        for (k in 0 until points * 2) {
            val a = rot + k * PI.toFloat() / points - PI.toFloat() / 2; val rr = if (k % 2 == 0) r else r * inner
            if (k == 0) path.moveTo(x + rr * cos(a), y + rr * sin(a)) else path.lineTo(x + rr * cos(a), y + rr * sin(a))
        }
        path.close()
    }

    fun draw(c: Canvas, fx: ClipFx, hx: Float, hy: Float, w: Float, h: Float, t: Float, p: Paint, path: Path, text: Paint) {
        p.shader = null; p.style = Paint.Style.FILL
        val fade = (t / 0.4f).coerceIn(0f, 1f)
        fun a(v: Float) = (255 * v * fade).toInt().coerceIn(0, 255)
        when (fx) {
            ClipFx.NONE -> {}
            ClipFx.ZZZ -> for (k in 0 until 3) {
                val ph = ((t * 0.55f + k / 3f) % 1f)
                text.color = Color.WHITE; text.alpha = a(1f - ph); text.textSize = 26f + 26f * ph
                p.color = Color.argb(a((1f - ph) * 0.6f), 0x3A, 0x4A, 0x9A)
                val zx = hx + 40f + 70f * ph; val zy = hy - 10f - 120f * ph
                c.drawText("Z", zx + 2f, zy + 2f, p.apply { textSize = text.textSize; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }); c.drawText("Z", zx, zy, text)
            }
            ClipFx.HEARTS -> for (k in 0 until 5) {
                val ph = ((t * 0.45f + k / 5f) % 1f)
                val x = hx + (k - 2) * 46f + 14f * sin(t * 3f + k); val y = hy + 20f - 180f * ph
                p.color = if (k % 2 == 0) Color.argb(a(1f - ph), 0xFF, 0x4A, 0x7A) else Color.argb(a(1f - ph), 0xFF, 0x8A, 0xB0)
                heart(path, x, y, 14f + 6f * ph); c.drawPath(path, p)
            }
            ClipFx.SPARKLES -> for (k in 0 until 7) {
                val ang = k * 0.9f + t * 0.8f; val r = 70f + 30f * sin(t * 2f + k)
                val tw = 0.5f + 0.5f * sin(t * 6f + k * 1.3f)
                p.color = if (k % 2 == 0) Color.argb(a(tw), 0xFF, 0xE2, 0x5A) else Color.argb(a(tw), 0xFF, 0xFF, 0xFF)
                star(path, hx + r * cos(ang), hy + 10f + r * 0.8f * sin(ang), 8f + 7f * tw, 4, 0.35f, t); c.drawPath(path, p)
            }
            ClipFx.NOTES -> for (k in 0 until 4) {
                val ph = ((t * 0.5f + k / 4f) % 1f)
                text.color = if (k % 2 == 0) Color.rgb(0xFF, 0xF0, 0x6A) else Color.rgb(0xA0, 0xF0, 0xFF); text.alpha = a(1f - ph); text.textSize = 34f
                c.drawText(if (k % 2 == 0) "♪" else "♫", hx + (if (k % 2 == 0) -60f else 60f) + 16f * sin(t * 3f + k), hy - 140f * ph, text)
            }
            ClipFx.SWEAT -> for (k in 0 until 2) {
                val ph = ((t * 0.8f + k * 0.5f) % 1f)
                val x = hx + 46f + k * 14f; val y = hy - 10f + 50f * ph
                p.color = Color.argb(a(1f - ph * 0.7f), 0x7A, 0xC8, 0xFF)
                path.reset(); path.moveTo(x, y - 14f); path.quadTo(x + 10f, y + 2f, x, y + 8f); path.quadTo(x - 10f, y + 2f, x, y - 14f); c.drawPath(path, p)
            }
            ClipFx.QUESTION -> {
                text.color = Color.rgb(0xFF, 0xB0, 0x3A); text.alpha = a(1f); text.textSize = 56f
                val bob = 8f * sin(t * 4f)
                c.drawText("?", hx + 50f, hy - 30f + bob, text)
                text.textSize = 36f; text.alpha = a(0.8f); c.drawText("?", hx - 52f, hy - 10f - bob, text)
            }
            ClipFx.STARS -> for (k in 0 until 5) {
                val ang = t * 3f + k * 2f * PI.toFloat() / 5f
                p.color = Color.argb(a(1f), 0xFF, 0xD8, 0x3A)
                star(path, hx + 62f * cos(ang), hy - 16f + 18f * sin(ang), 11f, 5, 0.45f, t * 2f); c.drawPath(path, p)
            }
            ClipFx.CONFETTI -> {
                val cols = intArrayOf(Color.rgb(0xFF, 0x5A, 0x7A), Color.rgb(0xFF, 0xD2, 0x3A), Color.rgb(0x5A, 0xD0, 0xFF), Color.rgb(0x7A, 0xE0, 0x6A), Color.rgb(0xC0, 0x7A, 0xFF))
                for (k in 0 until 28) {
                    val x = ((k * 61) % 100) / 100f * w + 20f * sin(t * 2f + k)
                    val y = ((t * (90f + (k % 5) * 25f) + k * 47f) % (h * 0.85f))
                    p.color = cols[k % cols.size]; p.alpha = a(1f)
                    c.save(); c.rotate(t * 200f + k * 40f, x, y); c.drawRect(x - 6f, y - 3f, x + 6f, y + 3f, p); c.restore()
                }
            }
            ClipFx.BUBBLES -> {
                p.style = Paint.Style.STROKE; p.strokeWidth = 3f
                for (k in 0 until 12) {
                    val ph = ((t * 0.35f + k / 12f) % 1f)
                    val x = hx + (k - 6) * 34f + 18f * sin(t * 2f + k); val y = hy + 160f - 420f * ph
                    p.color = Color.argb(a((1f - ph) * 0.9f), 255, 255, 255); c.drawCircle(x, y, 6f + (k % 4) * 4f, p)
                }
                p.style = Paint.Style.FILL
            }
            ClipFx.PETALS -> for (k in 0 until 16) {
                val x = ((k * 53) % 100) / 100f * w + 30f * sin(t * 1.5f + k)
                val y = ((t * (60f + (k % 4) * 20f) + k * 61f) % (h * 0.82f))
                p.color = if (k % 3 == 0) Color.argb(a(1f), 0xFF, 0x9A, 0xC0) else Color.argb(a(1f), 0xFF, 0xFF, 0xF4)
                c.save(); c.rotate(t * 90f + k * 30f, x, y); c.drawOval(x - 7f, y - 4f, x + 7f, y + 4f, p); c.restore()
            }
            ClipFx.SMOKE -> for (k in 0 until 6) {
                val ph = ((t * 0.4f + k / 6f) % 1f)
                val x = hx + (k - 3) * 22f + 30f * sin(t + k); val y = hy - 10f - 150f * ph
                p.color = Color.argb(a((1f - ph) * 0.55f), 0x9A, 0x96, 0xA6); c.drawCircle(x, y, 18f + 26f * ph, p)
            }
        }
        text.color = Color.WHITE; text.alpha = 255; p.alpha = 255
    }
}
