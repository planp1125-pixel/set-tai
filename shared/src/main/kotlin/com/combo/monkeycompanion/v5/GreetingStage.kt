package com.combo.monkeycompanion.v5

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.Wear
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.DiwaliRocketArt
import com.combo.monkeycompanion.rig.Fireworks
import com.combo.monkeycompanion.rig.MonkeyRig
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.rig.RocketGirlRenderer
import com.combo.monkeycompanion.rig.SkyShow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * v10.126 a greeting video ("HAPPY NEW YEAR", "Happy Pongal", anything the user types): Skye flies in on her rocket,
 * lands, lights the rocket in her glass bottle, and instead of the usual sky show the rockets burst into the user's
 * own words written in fireworks across the night sky. It ends on a "made with PopPal" card, so whoever sees the
 * status asks how it was made. Drawn frame by frame offscreen (like [ClipStage]); the same words always give the same video.
 */
class GreetingStage(private val character: Character, wear: Wear?, words: String) : ClipFrames {
    companion object {
        const val W = ClipScript.W
        const val H = ClipScript.H
        const val FPS = ClipScript.FPS
        const val SECONDS = 11f
        const val LAND = 1.9f            // she has flown in and sits on her rocket by the bottle
        const val LIGHT = LAND + 0.2f    // the bottle appears and she lights it
        const val LAUNCH = LIGHT + SkyShow.LIGHT_END
        const val CARD = 9.2f            // the "made with PopPal" card
        const val MAX_CHARS = 40
        const val DEFAULT_WORDS = "HAPPY NEW YEAR"

        fun clean(raw: String?): String = raw.orEmpty().replace(Regex("\\s+"), " ").trim().take(MAX_CHARS).ifEmpty { DEFAULT_WORDS }

        /** Splits the words into at most 3 lines of similar length. */
        fun lines(words: String): List<String> {
            val ws = words.split(' ').filter { it.isNotEmpty() }
            if (words.length <= 11 || ws.size == 1) return listOf(words)
            val n = if (words.length <= 24) 2 else 3
            val target = words.length / n.toFloat()
            val out = ArrayList<String>(); var cur = StringBuilder()
            for (w in ws) {
                if (cur.isNotEmpty() && cur.length + 1 + w.length > target + 3 && out.size < n - 1) { out += cur.toString(); cur = StringBuilder() }
                if (cur.isNotEmpty()) cur.append(' ')
                cur.append(w)
            }
            if (cur.isNotEmpty()) out += cur.toString()
            return out
        }
    }

    override val frameCount get() = (FPS * SECONDS).toInt()
    /** How many firework dots spell the words (tests). */
    val dots: Int get() = wordLines.sumOf { it.tx.size }
    val words = clean(words)
    val caption get() = "$words 🎆\n— made with PopPal (planplabs.com)"

    private val wear: Wear = wear ?: Wear(character)
    private val rig = MonkeyRig()
    private val target = Pose()
    private val cur = Pose()
    private val ctx = AnimContext()
    private val renderer = character.newRenderer().also { it.wear = this.wear }
    private var fw = Fireworks(seed = this.words.hashCode().toLong() xor 0x5EEDL)
    private var show = SkyShow(this.words.hashCode().toLong(), fw)
    private var simulated = -1
    private var x = 0f; private var y = 0f; private var tilt = 0f
    private val scale = 2.1f
    private val pt = FloatArray(2)

    private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }

    // ── the words in fireworks: one rocket per line, each bursting into sparks that fly to the letters' dots ──
    private class Word(val line: Int, val tx: FloatArray, val ty: FloatArray, val col: IntArray, val fromX: Float, val fromY: Float,
                       val burstX: Float, val burstY: Float, val launch: Float)
    private val wordLines: List<Word> = buildWords()
    private val landX = W * 0.42f
    private val groundY = H * 0.8f + 4f

    private fun buildWords(): List<Word> {
        val ls = lines(this.words)
        val areaW = W * 0.9f
        val lineH = min(H * 0.36f / ls.size, 120f)
        val top = H * 0.1f
        val out = ArrayList<Word>()
        val palette = intArrayOf(Color.rgb(255, 215, 90), Color.rgb(255, 120, 170), Color.rgb(120, 230, 255))
        val dots = ArrayList<FloatArray>()   // per kept line: its dots (x, y pairs) in the small bitmap
        val sizes = ArrayList<Float>()       // the letter size each was sampled at
        var size = Float.MAX_VALUE           // one letter size for every line, so the greeting looks even
        for (line in ls) {
            // draw the line big into a small bitmap, then keep one dot every few pixels of the letters
            val bw = 360; val bh = 90
            val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER; color = Color.BLACK }
            tp.textSize = 80f
            val tw = tp.measureText(line)
            if (tw > bw * 0.96f) tp.textSize = 80f * bw * 0.96f / tw
            Canvas(bmp).drawText(line, bw / 2f, bh * 0.78f, tp)
            val xs = ArrayList<Float>(); val ys = ArrayList<Float>()
            val step = 3
            var yy = 0
            while (yy < bh) { var xx = (yy / step) % 2; while (xx < bw) { if ((bmp.getPixel(xx, yy) ushr 24) > 140) { xs += xx.toFloat(); ys += yy.toFloat() }; xx += step }; yy += step }
            bmp.recycle()
            val d = FloatArray(xs.size * 2) { if (it % 2 == 0) xs[it / 2] else ys[it / 2] }
            dots += d; sizes += tp.textSize
            if (xs.isEmpty()) continue
            size = min(size, tp.textSize * min(areaW / max(1f, xs.max() - xs.min()), lineH * 0.82f / max(1f, ys.max() - ys.min())))
        }
        for (li in ls.indices) {
            val xs = ArrayList<Float>(); val ys = ArrayList<Float>()
            for (i in dots[li].indices step 2) { xs += dots[li][i]; ys += dots[li][i + 1] }
            if (xs.isEmpty()) continue
            val minX = xs.min(); val maxX = xs.max(); val minY = ys.min(); val maxY = ys.max()
            val k = size / sizes[li]
            val cx = W / 2f; val cy = top + lineH * (li + 0.5f)
            val tx = FloatArray(xs.size) { cx + (xs[it] - (minX + maxX) / 2f) * k }
            val ty = FloatArray(ys.size) { cy + (ys[it] - (minY + maxY) / 2f) * k }
            val base = palette[li % palette.size]
            val col = IntArray(xs.size) { i -> if ((i * 7919) % 9 == 0) Color.WHITE else base }
            out += Word(li, tx, ty, col, 0f, 0f, cx, cy, LAUNCH + 0.15f + li * 0.55f)
        }
        return out
    }

    private fun ss(a: Float, b: Float, v: Float): Float { val u = ((v - a) / (b - a)).coerceIn(0f, 1f); return u * u * (3f - 2f * u) }
    private fun hs(i: Int): Float { val v = sin(i * 12.9898f + 4.1f) * 43758.547f; return v - kotlin.math.floor(v) }

    /** Simulate frame [j]: her flight in, the bottle show's timing, the fireworks engine. */
    private fun step(j: Int) {
        val t = j / FPS.toFloat()
        val dt = 1f / FPS
        // fly in: from the top right, a swooping arc down to her spot beside the bottle
        val q = ss(0f, LAND, t)
        val sx = W * 1.15f; val sy = H * 0.12f
        x = sx + (landX - sx) * q
        y = sy + (groundY - sy) * (q * q * (1.6f - 0.6f * q)) - sin(q * PI.toFloat()) * 40f
        tilt = -26f * (1f - ss(LAND - 0.5f, LAND, t))
        val state = if (t < LAND) MonkeyState.WALK else MonkeyState.IDLE
        target.reset()
        ctx.stateSecs = t
        character.fill(target, state, t, t, ctx, wear)
        target.bodyRot += tilt
        if (t >= CARD) { target.armRRaise = 150f + 14f * sin(t * 10f); target.mouthSmile = 1f; target.eyesHappy = 1f }
        else if (t > LAUNCH) { target.lookY -= 4f; target.mouthOpen = max(target.mouthOpen, 0.35f); target.mouthSmile = max(target.mouthSmile, 0.8f) }
        if (j == 0) cur.set(target) else cur.blendToward(target, 1f - exp(-14f / FPS))
        // the bottle show: start it when she lands, let her light it, then the words take over from the usual shells
        if (j > 0 && t >= LIGHT && !show.active && show.phase == SkyShow.Phase.IDLE) {
            rig.layout(cur, x, y, scale, -1f)
            pt[0] = RocketGirlRenderer.FUSE_X; pt[1] = RocketGirlRenderer.FUSE_Y; rig.hips.mapPoints(pt)
            val drop = ((DiwaliRocketArt.TUBE_B - 3f + SkyShow.STICK_IN) * SkyShow.ROCKET_K + SkyShow.BOTTLE_H) * scale
            show.start(pt[0], min(pt[1] + drop, groundY), scale, -1f, H * 0.08f, groundY, W.toFloat(), finaleChance = 0f)
        }
        show.step(dt)
        if (show.phase == SkyShow.Phase.LAUNCH && show.launched == 0) show.cancel()   // no ordinary shells: the words instead
        cur.rgReach = show.reach
        // a few ordinary bursts round the words once they're written
        for ((n, at) in floatArrayOf(LAUNCH + 1.6f, LAUNCH + 2.4f, LAUNCH + 3.3f, LAUNCH + 4.2f, LAUNCH + 5.0f).withIndex()) {
            if (t - dt < at && t >= at) fw.burstAt(W * (if (n % 2 == 0) 0.18f else 0.82f), H * (0.55f + 0.06f * (n % 3)), scale * 0.75f)
        }
        fw.step(dt)
    }

    private fun advanceTo(i: Int) {
        if (i < simulated) {   // going back: replay from the start with a fresh show
            simulated = -1
            fw = Fireworks(seed = words.hashCode().toLong() xor 0x5EEDL); show = SkyShow(words.hashCode().toLong(), fw)
        }
        while (simulated < i) step(++simulated)
    }

    override fun draw(c: Canvas, i: Int) {
        advanceTo(i)
        val t = i / FPS.toFloat()
        val w = W.toFloat(); val h = H.toFloat()
        ClipScenes.draw(c, ClipScene.NIGHT_SKY, w, h, t, bg, p, path)
        show.draw(c)
        drawWords(c, t)
        fw.draw(c)
        // her sparkle trail while she flies in
        if (t < LAND + 0.3f) for (n in 0 until 14) {
            val back = n * 0.035f
            val qq = ss(0f, LAND, t - back)
            val tx = W * 1.15f + (landX - W * 1.15f) * qq + 30f
            val ty = H * 0.12f + (groundY - H * 0.12f) * (qq * qq * (1.6f - 0.6f * qq)) - sin(qq * PI.toFloat()) * 40f - 40f
            p.shader = null; p.style = Paint.Style.FILL
            p.color = Color.argb((200 * (1f - n / 14f) * (1f - ss(LAND, LAND + 0.3f, t))).toInt(), 255, 200 - n * 6, 80)
            c.drawCircle(tx + 6f * sin(n * 2f + t * 20f), ty, 5f - n * 0.25f, p)
        }
        rig.layout(cur, x, y, scale, -1f)
        renderer.draw(c, rig, cur, t)
        if (t >= CARD - 0.4f) drawCard(c, w, h, ss(CARD - 0.4f, CARD + 0.2f, t), t)
        else {
            text.textSize = 20f; text.alpha = 220
            c.drawText("made with PopPal", w / 2, h - 30f, text)
        }
    }

    private fun drawWords(c: Canvas, t: Float) {
        p.style = Paint.Style.FILL
        if (wordLines.isEmpty()) {   // no dots could be made (no font): plain glowing words, so the wish still shows
            val k = ss(LAUNCH + 0.6f, LAUNCH + 1.2f, t) * (1f - ss(CARD - 1.2f, CARD, t))
            if (k <= 0.01f) return
            val ls = lines(words)
            text.color = Color.rgb(255, 215, 90); text.alpha = (255 * k).toInt(); text.textSize = 56f
            for ((i, l) in ls.withIndex()) c.drawText(l, W / 2f, H * 0.18f + i * 70f, text)
            text.color = Color.WHITE
            return
        }
        for (wd in wordLines) {
            val fromX = W * 0.3f; val fromY = groundY - 90f
            val rise = ((t - wd.launch) / 0.7f)
            if (rise < 0f) continue
            if (rise < 1f) {   // the rocket climbing with a glitter trail
                val rx = fromX + (wd.burstX - fromX) * ss(0f, 1f, rise) + 10f * sin(rise * 9f)
                val ry = fromY + (wd.burstY - fromY) * (1f - (1f - rise) * (1f - rise))
                for (n in 0 until 10) {
                    p.color = Color.argb((220 * (1f - n / 10f)).toInt(), 255, 210, 120)
                    c.drawCircle(rx - n * 2f * sin(rise * 9f), ry + n * 7f, 3.2f - n * 0.25f, p)
                }
                continue
            }
            val since = t - wd.launch - 0.7f
            if (since < 0.12f) {   // the flash of the burst
                p.shader = RadialGradient(wd.burstX, wd.burstY, 120f, Color.argb(200, 255, 255, 230), Color.argb(0, 255, 255, 230), Shader.TileMode.CLAMP)
                c.drawCircle(wd.burstX, wd.burstY, 120f, p); p.shader = null
            }
            val fly = ss(0f, 0.75f, since)
            val fall = ss(CARD - 1.2f, CARD + 0.2f, t)
            for (n in wd.tx.indices) {
                val sp = hs(n + wd.line * 1000)
                val ang = sp * 2f * PI.toFloat()
                val over = (1f - fly) * 40f   // sparks overshoot a little, like a real burst
                val px = wd.burstX + (wd.tx[n] - wd.burstX) * fly + cos(ang) * over
                val py = wd.burstY + (wd.ty[n] - wd.burstY) * fly + sin(ang) * over + fall * fall * (60f + 120f * sp)
                val tw = 0.6f + 0.4f * sin(t * 9f + n * 1.7f)
                val a = (1f - fall) * (if (since < 0.75f) 0.7f + 0.3f * fly else tw)
                if (a <= 0.02f) continue
                val col = wd.col[n]
                p.color = Color.argb((60 * a).toInt(), Color.red(col), Color.green(col), Color.blue(col))
                c.drawCircle(px, py, 4.6f, p)
                p.color = Color.argb((255 * a).toInt(), Color.red(col), Color.green(col), Color.blue(col))
                c.drawCircle(px, py, 2.1f, p)
                if (fall > 0.05f && n % 5 == 0) {   // a willow drip as the words melt away
                    p.color = Color.argb((120 * a).toInt(), 255, 200, 120)
                    c.drawCircle(px, py + 10f * fall, 1.4f, p)
                }
            }
        }
    }

    private fun drawCard(c: Canvas, w: Float, h: Float, k: Float, t: Float) {
        p.shader = null; p.style = Paint.Style.FILL
        p.color = Color.argb((110 * k).toInt(), 10, 6, 30); c.drawRect(0f, 0f, w, h, p)
        val cy = h * 0.17f
        p.color = Color.argb((235 * k).toInt(), 255, 255, 255)
        rect.set(36f, cy - 96f, w - 36f, cy + 150f); c.drawRoundRect(rect, 34f, 34f, p)
        text.color = Color.rgb(220, 40, 90); text.alpha = (255 * k).toInt(); text.textSize = 44f
        c.drawText("PopPal", w / 2, cy - 30f, text)
        text.color = Color.rgb(40, 30, 60); text.alpha = (255 * k).toInt(); text.textSize = 21f
        c.drawText("Send a character to your", w / 2, cy + 14f, text)
        c.drawText("friend's screen 🚀", w / 2, cy + 42f, text)
        text.color = Color.rgb(120, 60, 200); text.alpha = (255 * k).toInt(); text.textSize = 26f
        c.drawText("planplabs.com", w / 2, cy + 92f, text)
        text.color = Color.rgb(110, 100, 130); text.alpha = (255 * k).toInt(); text.textSize = 17f
        c.drawText("Free on Android", w / 2, cy + 124f, text)
        text.color = Color.WHITE
    }
}

/** v10.126 anything the clip encoder can turn into a video: a frame count and a frame painter. */
interface ClipFrames {
    val frameCount: Int
    fun draw(c: Canvas, i: Int)
}
