package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * v10.129 the chameleon: an ORIGINAL cartoon, side view, looking right. v10.130: he stands on his own four feet, which are
 * at y 0 (the branch is only an outfit now), really steps when he walks, and his tail is a soft spring that curls, sways
 * and unrolls. About 158 tall and 198 wide. His skin is divided by dark lines into little boxes, in [LINES] columns from head to tail
 * tip and up to [ROWS] rows. The BOXES light up, not the lines: every style is only a rule "how bright and which colour is
 * the box in column i, row j now", like a wall of serial lights. GLASS styles draw him
 * see-through: on the phone the real wallpaper shows through, so nothing ever reads the screen. Pure functions of time.
 */
internal object ChameleonArt {
    const val RUN = 0; const val BLINK = 1; const val RAINBOW = 2; const val FILL = 3; const val COMET = 4; const val MIDDLE = 5
    const val SPARKLE = 6; const val PULSE = 7; const val FULL = 8; const val GLASS = 9; const val GLASS_LIGHTS = 10; const val PLAIN = 11; const val MUSIC = 12
    /** All boxes lit: the colour [eatNew] has run to [eatK] of the way to the tail, [eatOld] is behind it. */
    const val EAT = 13
    var eatNew = 0; var eatOld = 0; var eatK = 1f
    const val ROWS = 3
    const val LINES = 27
    private const val HEAD_LINES = 4; private const val RIBS = 8   // the rest are tail boxes
    private val INK = Color.rgb(0x2E, 0x4A, 0x3A)
    private val LAMPS = intArrayOf(Color.rgb(0xFF, 0x46, 0x5A), Color.rgb(0xFF, 0xC8, 0x28), Color.rgb(0x3C, 0xF0, 0xFF), Color.rgb(0xFF, 0x6A, 0xE0), Color.rgb(0xFF, 0x8A, 0x2A))
    private val BODIES = intArrayOf(Color.rgb(0x6C, 0xCC, 0x58), Color.rgb(0x40, 0xC4, 0xC0), Color.rgb(0x5C, 0x9C, 0xF4), Color.rgb(0xA8, 0x7C, 0xF0), Color.rgb(0xFF, 0x7C, 0xA8), Color.rgb(0xFF, 0x9C, 0x44), Color.rgb(0xFF, 0xD0, 0x48))
    private val f = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val l = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val body = Path(); private val head = Path(); private val tail = Path(); private val q = Path(); private val r = RectF(); private val hsv = FloatArray(3)
    private fun len(x: Float, y: Float) = sqrt(x * x + y * y)
    private fun fr(v: Float) = v - floor(v)
    private fun hs(i: Int) = fr(sin(i * 12.9898f + 3.1f) * 43758.547f)
    private fun hue(h: Float, s: Float = 0.75f): Int { hsv[0] = fr(h / 360f) * 360f; hsv[1] = s; hsv[2] = 1f; return Color.HSVToColor(hsv) }
    private fun mix(a: Int, b: Int, k: Float): Int { val u = k.coerceIn(0f, 1f); return Color.rgb((Color.red(a) + (Color.red(b) - Color.red(a)) * u).toInt(), (Color.green(a) + (Color.green(b) - Color.green(a)) * u).toInt(), (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * u).toInt()) }
    private fun al(c: Int, a: Float) = Color.argb((255 * a.coerceIn(0f, 1f)).toInt(), Color.red(c), Color.green(c), Color.blue(c))

    // ── the box lights: brightness 0..1 and colour of the box in column [i], row [j] at time [t] ──
    private var lampOn = 0f; private var lampCol = 0
    private fun lamp(style: Int, i: Int, j: Int, t: Float) {
        val n = LINES
        when (style) {
            RUN, GLASS_LIGHTS -> { val w = i / 4f - t * 1.5f; val k = fr(w); lampOn = if (k > 0.26f) 1f else 0f; lampCol = LAMPS[Math.floorMod(floor(w).toInt(), 5)] }   // three columns on, one off, running to the tail
            BLINK -> { val b = floor(t * 2.4f).toInt(); lampOn = if ((i + j + b) % 2 == 0) 1f else 0f; lampCol = LAMPS[Math.floorMod(b + (i + j) / 2, 5)] }                       // a chess board that keeps swapping
            RAINBOW -> { lampOn = 1f; lampCol = hue(i * 24f + j * 22f - t * 240f) }
            FILL -> { val w = t * 0.4f; val k = fr(w) * 2f; val c = LAMPS[Math.floorMod(floor(w).toInt(), 5)]; val p = (i + j / 3f) / n; lampOn = if (k < 1f) (if (p < k * 1.05f) 1f else 0f) else (if (p > (k - 1f) * 1.05f) 1f else 0f); lampCol = c }   // box by box on, box by box off
            COMET -> { val w = t * 0.7f; val k = fr(w) * 2f; val back = k > 1f; val at = (if (back) 2f - k else k) * (n + 5f) - 2.5f; val d = (at - i) * (if (back) -1f else 1f); lampOn = if (d in -0.8f..8f) 1f - max(0f, d) / 8f else 0f; lampCol = LAMPS[Math.floorMod(floor(w * 2f).toInt(), 5)] }   // one light with a tail, there and back
            MIDDLE -> { val w = t * 0.8f; val k = fr(w); val p = abs(i - (n - 1) / 2f) / ((n - 1) / 2f); val d = abs(p - (1f - k)); lampOn = (1.25f - d * 4f).coerceIn(0f, 1f); lampCol = LAMPS[Math.floorMod(floor(w).toInt(), 5)] }   // from both ends, meeting in the middle
            SPARKLE -> { val b = floor(t * 4.5f + hs(i * 7 + j * 3)).toInt(); val k = fr(t * 4.5f + hs(i * 7 + j * 3)); lampOn = if (hs(i * 31 + j * 57 + b * 17) > 0.5f) 1f - k * 0.5f else 0f; lampCol = LAMPS[Math.floorMod(i * 3 + j * 2 + b, 5)] }
            PULSE -> { val w = t * 0.7f; lampOn = 0.1f + 0.9f * (0.5f - 0.5f * cos(w * 2f * PI.toFloat())); lampCol = LAMPS[Math.floorMod(floor(w).toInt(), 5)] }
            MUSIC -> { val lv = 1.6f + 1.1f * sin(t * 7.3f + i * 1.7f) + 0.8f * sin(t * 4.1f + i * 2.9f); val up = ROWS - 1 - j; lampOn = if (lv > up) 1f else 0f; lampCol = if (up == 0) LAMPS[2] else if (up == 1) LAMPS[1] else LAMPS[0] }   // bars that jump with the beat
            EAT -> { lampOn = 1f; val at = eatK * (n + 3f); lampCol = if (abs(i - at) < 1.6f) Color.WHITE else if (i < at) eatNew else eatOld }
            else -> { lampOn = 0f; lampCol = Color.WHITE }
        }
    }
    /** For the full-screen effects: the brightness of a box, with its colour in [lightColour]. */
    fun light(style: Int, i: Int, j: Int, t: Float): Float { lamp(style, i, j, t); return lampOn }
    val lightColour: Int get() = lampCol
    /** Where his eyes look at time [t] (calm: a new spot about every two seconds): x is returned, y is left in [gazeY]. */
    var gazeY = 0f; private set
    fun gaze(t: Float, k: Int): Float {
        val w = t * 0.5f + k * 0.37f; val i = floor(w).toInt(); val e = (fr(w) * 5f).coerceAtMost(1f); val m = e * e * (3f - 2f * e)
        fun p(a: Int, b: Int) = fr(sin((a * 7 + k * 13 + b * 5) * 12.9898f) * 43758.547f) * 2f - 1f
        gazeY = (p(i - 1, 1) + (p(i, 1) - p(i - 1, 1)) * m) * 0.7f; return p(i - 1, 0) + (p(i, 0) - p(i - 1, 0)) * m
    }
    private fun lit(style: Int) = style <= PULSE || style == GLASS_LIGHTS || style == MUSIC || style == EAT
    private fun glassy(style: Int) = style == GLASS || style == GLASS_LIGHTS
    private fun skin(style: Int, t: Float): Int = when { style == FULL -> { val w = t / 1.5f; val i = floor(w).toInt(); mix(BODIES[i % 7], BODIES[(i + 1) % 7], (fr(w) * 2.4f - 1.4f)) }; lit(style) -> Color.rgb(0x3E, 0x9C, 0x52); else -> BODIES[0] }

    /** v10.130.2 coloured glass: the see-through body always has soft colour flowing through it, from his nose to his tail. [x] = place along him. */
    private fun tint(x: Float, t: Float, a: Float): Int { val h = 200f + t * 26f - x * 0.95f + 34f * sin(t * 0.7f + x * 0.02f); return al(hue(h, 0.62f), a) }
    /** A soft band of light that slides over the glass every few seconds (0 = not here). */
    private fun shine(x: Float, y: Float, t: Float): Float { val at = fr(t / 3.6f) * 420f - 190f; return (1f - abs(x + y * 0.5f + 50f - at) / 20f).coerceIn(0f, 1f) }

    private val gx = FloatArray((RIBS + 1) * (ROWS + 1)); private val gy = FloatArray((RIBS + 1) * (ROWS + 1))
    private val inner = Path(); private val cx4 = FloatArray(4); private val cy4 = FloatArray(4)
    /**
     * One box with corners [cx4],[cy4]: off it is a slightly darker tile, on it is filled with light, brightest in the
     * middle, and spills a little glow over its dark border.
     */
    private fun box(c: Canvas, style: Int, i: Int, j: Int, t: Float, skin: Int, border: Float = 2.2f, far: Boolean = false) {
        val mx = (cx4[0] + cx4[1] + cx4[2] + cx4[3]) / 4f; val my = (cy4[0] + cy4[1] + cy4[2] + cy4[3]) / 4f
        fun shape(p: Path, k: Float) { p.reset(); for (v in 0..3) { val x0 = mx + (cx4[v] - mx) * k; val y0 = my + (cy4[v] - my) * k; if (v == 0) p.moveTo(x0, y0) else p.lineTo(x0, y0) }; p.close() }
        shape(q, 1f); val glass = glassy(style); val on: Float
        if (lit(style)) { lamp(style, i, j, t); on = lampOn } else on = 0f
        if (glass) {
            if (on > 0.97f) { f.color = al(lampCol, 0.7f); c.drawPath(q, f) }   // lit: the lamp colour covers the tint anyway
            else { f.color = tint(mx + 18f * j, t, if ((i + j) % 2 == 0) 0.20f else 0.08f); c.drawPath(q, f); if (on > 0.03f) { f.color = al(lampCol, 0.66f * on); c.drawPath(q, f) } }
            val sh = shine(mx, my, t); if (sh > 0.02f) { f.color = Color.argb((120 * sh).toInt(), 255, 255, 255); c.drawPath(q, f) }
            if (on > 0.03f) { shape(inner, 0.62f); f.color = al(mix(lampCol, Color.WHITE, 0.6f), 0.55f * on); c.drawPath(inner, f) }
            l.color = Color.argb(if (on > 0.3f) 150 else 74, 255, 255, 255); l.strokeWidth = border * 0.55f; c.drawPath(q, l); return
        }
        // v10.131 battery: nothing is painted that the next layer hides, and his glow is mixed into the border's own colour,
        // so a lit box takes 3 strokes of the brush instead of 6 and still looks the same on the phone
        val quiet = style == PLAIN || style == FULL
        if (on < 0.87f) { f.color = if (quiet) mix(skin, if ((i + j) % 2 == 0) Color.WHITE else Color.rgb(0x10, 0x40, 0x30), 0.10f) else mix(skin, Color.rgb(0x0C, 0x28, 0x26), 0.42f + 0.06f * ((i + j) % 2)); c.drawPath(q, f) }
        if (on > 0.03f) { f.color = al(lampCol, min(1f, on * 1.15f)); c.drawPath(q, f); shape(inner, 0.6f); f.color = al(mix(lampCol, Color.WHITE, 0.52f), on * 0.92f); c.drawPath(inner, f) }
        val line = if (quiet) mix(skin, Color.rgb(0x10, 0x3A, 0x2C), 0.36f) else Color.rgb(0x12, 0x30, 0x2C)
        l.color = if (on > 0.3f) mix(line, lampCol, 0.3f * on) else line; l.strokeWidth = border; c.drawPath(q, l)
    }
    /** Is any part of the box in [cx4],[cy4] inside this rectangle? (Boxes that the clip would throw away are not drawn.) */
    private fun seen(x0: Float, y0: Float, x1: Float, y1: Float) = max(max(cx4[0], cx4[1]), max(cx4[2], cx4[3])) > x0 && min(min(cx4[0], cx4[1]), min(cx4[2], cx4[3])) < x1 &&
        max(max(cy4[0], cy4[1]), max(cy4[2], cy4[3])) > y0 && min(min(cy4[0], cy4[1]), min(cy4[2], cy4[3])) < y1
    private fun corners(a: Float, b: Float, c0: Float, d: Float, e: Float, g: Float, h: Float, k: Float) { cx4[0] = a; cy4[0] = b; cx4[1] = c0; cy4[1] = d; cx4[2] = e; cy4[2] = g; cx4[3] = h; cy4[3] = k }

    private fun bez(a: Float, b: Float, c: Float, d: Float, u: Float): Float { val v = 1f - u; return v * v * v * a + 3f * v * v * u * b + 3f * v * u * u * c + u * u * u * d }
    private fun backX(u: Float) = bez(20f, -6f, -58f, -70f, u); private fun backY(u: Float) = bez(-134f, -166f, -156f, -92f, u)
    private fun bellyX(u: Float) = bez(30f, 8f, -36f, -66f, u); private fun bellyY(u: Float) = bez(-80f, -60f, -56f, -72f, u)
    // ── the tail: a chain of little links, each bent a bit more than the last, so it can sway, unroll and roll up ──
    private const val TN = 60
    private val tx = FloatArray(TN + 1); private val ty = FloatArray(TN + 1)
    /** Bend the tail for time [t]; [walk] 0..1 = it swings more and opens a little, [low] 0..1 = asleep, rolled up tight. */
    private fun bendTail(t: Float, walk: Float, low: Float) {
        val calm = 1f - 0.75f * low; val sway = calm * ((0.20f + 0.10f * walk) * sin(t * 1.9f) + 0.07f * sin(t * 3.1f + 1f))
        val flick = fr(t / 5.3f).let { if (it < 0.3f) sin(it / 0.3f * PI.toFloat()) else 0f } * calm * (1f - walk)      // now and then it unrolls and rolls back in
        val roll = 1f + 0.10f * calm * sin(t * 1.3f + 0.6f) - 0.31f * flick - 0.10f * walk + 0.05f * low
        var g = (PI * 0.96).toFloat() + sway * 0.8f + 0.16f * flick; var x = -58f; var y = -84f; tx[0] = x; ty[0] = y; val step = 168f / TN
        for (i in 1..TN) {   // heading g: PI = back; turning down and then in under itself
            val u = i / TN.toFloat(); val r0 = if (u < 0.12f) 90f else 23.5f - 18.2f * ((u - 0.12f) / 0.88f).let { it * (1.55f - 0.55f * it) }
            g -= step / r0 * roll; g += calm * 0.030f * sin(t * 2.6f - u * 7f); x += cos(g) * step; y += sin(g) * step; tx[i] = x; ty[i] = y
        }
    }
    private fun tailW(u: Float) = 10.5f - 7f * u
    private val td = FloatArray(3); private val tb = FloatArray(2)
    private fun tailAt(u: Float): FloatArray { val q0 = u.coerceIn(0f, 1f) * TN; val i = min(TN - 1, q0.toInt()); val k = q0 - i; td[0] = tx[i] + (tx[i + 1] - tx[i]) * k; td[1] = ty[i] + (ty[i + 1] - ty[i]) * k; td[2] = tailW(u); return td }
    private fun tailSide(u: Float, sg: Float, grow: Float) { val i = min(TN - 1, (u.coerceIn(0f, 1f) * TN).toInt()); val a = tailAt(u); val dx = tx[min(TN, i + 1)] - tx[max(0, i - 1)]; val dy = ty[min(TN, i + 1)] - ty[max(0, i - 1)]; val d = max(0.01f, len(dx, dy)); tb[0] = a[0] + sg * dy / d * (a[2] + grow); tb[1] = a[1] - sg * dx / d * (a[2] + grow) }
    private fun ribbon(from: Int) {   // glass: only from where it leaves his body, or you would see its root through him
        tail.reset(); for (side in intArrayOf(1, -1)) for (j in from..TN) { val i = if (side > 0) j else TN + from - j; tailSide(i / TN.toFloat(), side.toFloat(), 0f); if (side > 0 && j == from) tail.moveTo(tb[0], tb[1]) else tail.lineTo(tb[0], tb[1]) }
        tail.close(); tail.addCircle(tx[TN], ty[TN], tailW(1f), Path.Direction.CW)
    }

    // ── the walk ──
    /** How far he comes forward in one full step cycle, in art units. */
    const val STRIDE = 46f
    private const val STANCE = 0.62f
    private const val GROUND = -24f        // the floor, before the shift in draw()
    private var footDx = 0f; private var footUp = 0f
    /** One foot at [ph] (turns): on the floor it slides back with the ground, then it lifts and reaches forward again. */
    private fun step(ph: Float, walk: Float) {
        val k = fr(ph); val half = STRIDE * STANCE / 2f
        if (k < STANCE) { footDx = half - 2f * half * (k / STANCE); footUp = 0f } else { val u = (k - STANCE) / (1f - STANCE); val e = u * u * (3f - 2f * u); footDx = -half + 2f * half * e; footUp = 12f * sin(u * PI.toFloat()) }
        footDx *= walk; footUp *= walk
    }
    /** Where the tip of his mouth is (art units, feet at 0,0) when his head is turned by [nod] degrees. */
    fun mouthX(nod: Float): Float { val a = Math.toRadians(nod.toDouble()).toFloat(); return 16f + 70f * cos(a) - 12f * sin(a) }
    fun mouthY(nod: Float): Float { val a = Math.toRadians(nod.toDouble()).toFloat(); return -104f + 70f * sin(a) + 12f * cos(a) - GROUND }

    /**
     * Draw him. [ex],[ey] = where the near eye looks, [fx],[fy] the far one (-1..1). [open] eyelid,
     * [mouth] 0..1, [nod] head tilt in degrees, [lift] the near front foot waves 0..1. [walk] 0..1 = stepping, [phase] = the
     * step cycle in turns (one turn = [STRIDE] forward), [low] 0..1 = lying down, [branch] = standing on his branch (an outfit).
     */
    fun draw(c: Canvas, t: Float, style: Int, ex: Float, ey: Float, fx: Float, fy: Float, open: Float, happy: Boolean, mouth: Float, nod: Float, lift: Float, walk: Float = 0f, phase: Float = 0f, low: Float = 0f, branch: Boolean = false) {
        val glass = glassy(style); val sk = skin(style, t); val ink = if (glass) Color.argb(215, 255, 255, 255) else mix(sk, Color.rgb(0x14, 0x24, 0x24), 0.72f); val br = 1.4f * sin(t * 2f)
        f.shader = null; f.alpha = 255; c.save(); c.translate(0f, -GROUND - (if (branch) 15f else 0f)); if (branch) branch(c); bendTail(t, walk, low); ribbon(if (glass) 5 else 0)
        // his body rocks forward and back over his feet, the way chameleons walk; the feet stay where they are
        val bx = walk * 2.6f * sin(phase * 4f * PI.toFloat()); val by = low * 15f - walk * 1.6f * abs(sin(phase * 2f * PI.toFloat()))
        fun legAt(hx: Float, hy: Float, fx0: Float, ph: Float, idx: Int, knee: Float, far: Boolean, up: Float) { step(phase + ph, walk); leg(c, style, t, hx + bx, hy + by, fx0 + footDx, GROUND - 14f - footUp, idx, sk, ink, glass, far, up, knee) }
        c.save(); c.translate(bx, by)
        fun fillIt(p: Path, top: Float, bot: Float, dark: Float = 0f) { if (glass) { f.color = Color.BLACK; f.alpha = 255; f.shader = LinearGradient(95f, top, -105f, bot, intArrayOf(tint(95f, t, 0.46f), tint(45f, t, 0.42f), tint(-5f, t, 0.42f), tint(-55f, t, 0.42f), tint(-105f, t, 0.46f)), null, Shader.TileMode.CLAMP); c.drawPath(p, f); f.shader = null } else { val b = if (dark > 0f) mix(sk, Color.rgb(0x10, 0x30, 0x2C), dark) else sk; f.color = Color.BLACK; f.alpha = 255; f.shader = LinearGradient(0f, top, 0f, bot, intArrayOf(mix(b, Color.WHITE, 0.26f), b, mix(b, Color.rgb(0x10, 0x38, 0x30), 0.24f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP); c.drawPath(p, f); f.shader = null } }
        fun edge(p: Path, w: Float = 3f) { if (glass) { l.color = Color.argb(80, 20, 40, 60); l.strokeWidth = w + 1.6f; c.drawPath(p, l) }; l.color = ink; l.strokeWidth = if (glass) w * 0.78f else w; c.drawPath(p, l) }
        // tail and its rings
        fillIt(tail, -96f, -30f); c.save(); c.clipPath(tail); val rings = LINES - HEAD_LINES - RIBS
        for (k in rings - 1 downTo 0) { val u0 = 0.05f + 0.95f * k / rings; val u1 = 0.05f + 0.95f * (k + 1) / rings
            tailSide(u0, 1f, 1f); val ax = tb[0]; val ay = tb[1]; tailSide(u1, 1f, 1f); val qx = tb[0]; val qy = tb[1]; tailSide(u1, -1f, 1f); val dx = tb[0]; val dy = tb[1]; tailSide(u0, -1f, 1f); corners(ax, ay, qx, qy, dx, dy, tb[0], tb[1]); box(c, style, HEAD_LINES + RIBS + k, 1, t, sk, 2f) }; c.restore(); edge(tail); c.restore()
        // far legs, darker
        legAt(4f, -82f, 10f, 0.03f, 9, -1f, true, 0f); legAt(-36f, -80f, -20f, 0.53f, 9, 1f, true, 0f)
        c.save(); c.translate(bx, by)
        // spikes along the back: soft little leaves
        for (k in 0..11) { val u = 0.07f + k * 0.073f; val x = backX(u); val y = backY(u) + br * 0.4f; val a = atan2(backY(u + 0.02f) - backY(u), backX(u + 0.02f) - backX(u)); val h = (if (k < 3) 8f + k * 2f else 14f - (k - 3) * 0.95f); c.save(); c.translate(x, y); c.rotate(Math.toDegrees(a.toDouble()).toFloat() + 180f); q.reset(); q.moveTo(-5.2f, 2f); q.quadTo(-7f, -h * 0.7f, -2.5f, -h); q.quadTo(5f, -h * 0.6f, 5.2f, 2f); q.close(); if (glass) f.color = Color.argb(36, 255, 255, 255) else f.color = if (style == FULL) mix(sk, Color.rgb(0x80, 0x30, 0x60), 0.42f) else Color.rgb(0xF0, 0x92, 0x7C); c.drawPath(q, f); edge(q, 2.3f); c.restore() }
        // body with its light lines
        body.reset(); body.moveTo(20f, -134f + br * 0.4f); body.cubicTo(-6f, -166f + br, -58f, -156f + br, -70f, -92f); body.cubicTo(-73f, -80f, -72f, -74f, -66f, -72f); body.cubicTo(-36f, -56f - br * 0.5f, 8f, -60f - br * 0.5f, 30f, -80f); body.close(); fillIt(body, -152f, -58f)
        c.save(); c.clipPath(body); if (!glass) { q.reset(); q.moveTo(34f, -84f); q.cubicTo(8f, -76f, -36f, -72f, -72f, -80f); q.lineTo(-72f, -40f); q.lineTo(34f, -40f); q.close(); f.color = mix(sk, Color.rgb(0xFF, 0xF4, 0xCC), 0.62f); c.drawPath(q, f) }
        fun at(u: Float, v: Float): FloatArray { val uu = u.coerceIn(0f, 1f); val x0 = backX(uu); val y0 = backY(uu) - 4f; val x1 = bellyX(uu * 0.98f); val y1 = bellyY(uu) - (if (glass) 2f else 7f); val m = 15f * 4f * v * (1f - v) * 0.5f; return floatArrayOf(x0 + (x1 - x0) * v + m, y0 + (y1 - y0) * v) }
        for (k in 0..RIBS) for (j in 0..ROWS) { val a = at(0.02f + 0.94f * k / RIBS, j / 3f); gx[k * 4 + j] = a[0]; gy[k * 4 + j] = a[1] }   // every corner once: neighbours share them
        for (k in 0 until RIBS) for (j in 0 until ROWS) { val a = k * 4 + j; val b = a + 4; corners(gx[a], gy[a], gx[b], gy[b], gx[b + 1], gy[b + 1], gx[a + 1], gy[a + 1]); box(c, style, HEAD_LINES + k, j, t, sk) }
        c.restore(); edge(body)
        if (!glass) { f.color = Color.argb(70, 255, 255, 255); c.save(); c.translate(-26f, -139f); c.rotate(-8f); r.set(-17f, -3.6f, 17f, 3.6f); c.drawOval(r, f); c.restore() }
        // near hind leg with a round thigh, near front leg
        c.restore(); legAt(-48f, -84f, -46f, 0f, 10, 1f, false, 0f); legAt(14f, -84f, 28f, 0.5f, 6, -1f, false, lift)
        c.save(); c.translate(bx, by); head(c, t, style, sk, ink, glass, ex, ey, fx, fy, open, happy, mouth, nod + walk * 1.8f * sin(phase * 4f * PI.toFloat() + 1f), ::fillIt, ::edge); c.restore(); c.restore()
    }
    /**
     * v10.130 only his head, for peeping round a screen edge: the edge is at x 0 and he looks along +x. [out] = how much of
     * his head (in art units from the tip of his nose) is past the edge, middle of the eye at y 0.
     */
    fun peep(c: Canvas, t: Float, style: Int, out: Float, ex: Float, ey: Float, open: Float, mouth: Float) {
        val sk = skin(style, t); val ink = mix(sk, Color.rgb(0x14, 0x24, 0x24), 0.72f); f.shader = null; f.alpha = 255
        c.save(); c.translate(out - 92f, 113f)
        fun fillIt(p: Path, top: Float, bot: Float, dark: Float) { val b = if (dark > 0f) mix(sk, Color.rgb(0x10, 0x30, 0x2C), dark) else sk; f.color = Color.BLACK; f.shader = LinearGradient(0f, top, 0f, bot, intArrayOf(mix(b, Color.WHITE, 0.26f), b, mix(b, Color.rgb(0x10, 0x38, 0x30), 0.24f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP); c.drawPath(p, f); f.shader = null }
        fun edge(p: Path, w: Float) { l.color = ink; l.strokeWidth = w; c.drawPath(p, l) }
        head(c, t, style, sk, ink, false, ex, ey, ex, ey, open, false, mouth, 0f, ::fillIt, ::edge); c.restore()
        // two toes holding on to the edge, below his chin
        for (s in intArrayOf(0, 1)) { r.set(-9f, 54f + s * 13f, 15f - s * 2f, 66f + s * 13f); f.color = mix(sk, Color.WHITE, 0.14f); c.drawRoundRect(r, 6f, 6f, f); l.color = ink; l.strokeWidth = 2.7f; c.drawRoundRect(r, 6f, 6f, l) }
    }
    /** Top of the branch at [x]. */
    private fun perch(x: Float) = GROUND - 1f
    private fun branch(c: Canvas) {
        q.reset(); q.moveTo(-84f, perch(-84f) - 1f); q.cubicTo(-40f, perch(-40f) - 3f, 30f, perch(30f) + 3f, 86f, perch(86f) - 5f); q.quadTo(91f, perch(86f) + 1f, 86f, perch(86f) + 7f); q.cubicTo(30f, perch(30f) + 18f, -40f, perch(-40f) + 13f, -84f, perch(-84f) + 15f); q.close()
        f.color = Color.BLACK; f.alpha = 255; f.shader = LinearGradient(0f, -60f, 0f, -30f, Color.rgb(0xC8, 0x92, 0x5C), Color.rgb(0x8A, 0x58, 0x32), Shader.TileMode.CLAMP); c.drawPath(q, f); f.shader = null; l.color = Color.rgb(0x54, 0x36, 0x22); l.strokeWidth = 3f; c.drawPath(q, l)
        f.color = Color.rgb(0xE8, 0xC0, 0x8C); r.set(-89f, perch(-84f) - 1f, -79f, perch(-84f) + 15f); c.drawOval(r, f); c.drawOval(r, l); l.strokeWidth = 1.5f; r.set(-86.4f, perch(-84f) + 3.4f, -81.6f, perch(-84f) + 10.6f); c.drawOval(r, l)
        l.color = Color.rgb(0x7A, 0x4C, 0x2A); l.strokeWidth = 1.8f; c.drawLine(-62f, perch(-62f) + 6f, -44f, perch(-44f) + 5f, l); c.drawLine(-4f, perch(-4f) + 9f, 14f, perch(14f) + 9f, l); c.drawLine(50f, perch(50f) + 5f, 70f, perch(70f) + 3f, l)
        for (s in intArrayOf(0, 1)) { c.save(); c.translate(72f + s * 5f, perch(74f) - 3f); c.rotate(22f + s * 46f); q.reset(); q.moveTo(0f, 0f); q.quadTo(-7f, -9f, 0f, -19f); q.quadTo(7f, -9f, 0f, 0f); q.close(); f.color = Color.rgb(0x8C, 0xD0, 0x50); c.drawPath(q, f); l.color = Color.rgb(0x4A, 0x80, 0x2A); l.strokeWidth = 2f; c.drawPath(q, l); c.restore() }
    }
    /**
     * One leg of two bones: hip ([x0],[y0]) to the ankle ([ax],[ay]), the knee bending forward ([side] 1) or back (-1), and a
     * two-toed mitten on the floor. [lift] 0..1 = this foot is up, waving.
     */
    private fun leg(c: Canvas, style: Int, t: Float, x0: Float, y0: Float, ax: Float, ay: Float, idx: Int, sk: Int, ink: Int, glass: Boolean, far: Boolean, lift: Float, side: Float) {
        val col = if (far) mix(sk, Color.rgb(0x10, 0x34, 0x30), 0.32f) else sk; val fx = ax + lift * 32f; val fy = ay - lift * (36f + 7f * sin(t * 13f)); val thick = if (far) 11f else 13f
        val ddx = fx - x0; val ddy = fy - y0; val dist = max(8f, len(ddx, ddy)); val half = min(dist / 2f, 27.6f); val out = sqrt(max(0f, 28f * 28f - half * half)).coerceAtMost(17f); val kxx = x0 + ddx / 2f + side * ddy / dist * out; val kyy = y0 + ddy / 2f - side * ddx / dist * out
        fun limb(w: Float, colr: Int) { l.color = colr; l.strokeWidth = w; q.reset(); q.moveTo(x0, y0); q.lineTo(kxx, kyy); q.lineTo(fx, fy); c.drawPath(q, l) }
        val thigh = !far && x0 < -40f
        if (glass) { limb(thick + 3f, Color.argb(60, 255, 255, 255)); limb(thick, tint(x0, t, if (far) 0.34f else 0.5f)) } else { if (thigh) { c.save(); c.translate(x0 + 5f, y0 + 5f); c.rotate(28f); r.set(-15f, -19f, 15f, 17f); f.color = mix(col, Color.WHITE, 0.1f); c.drawOval(r, f); l.color = ink; l.strokeWidth = 3f; c.drawOval(r, l); c.restore() }; limb(thick + 6f, ink); limb(thick, mix(col, Color.WHITE, if (far) 0f else 0.1f)) }
        if (!far && (lit(style) || style == PLAIN)) for (k in 0..1) { val u0 = 0.16f + 0.36f * k; val u1 = u0 + 0.36f; val dx = fx - kxx; val dy = fy - kyy; val d = max(1f, len(dx, dy)); val nx = dy / d * thick * 0.5f; val ny = -dx / d * thick * 0.5f; corners(kxx + dx * u0 + nx, kyy + dy * u0 + ny, kxx + dx * u0 - nx, kyy + dy * u0 - ny, kxx + dx * u1 - nx, kyy + dy * u1 - ny, kxx + dx * u1 + nx, kyy + dy * u1 + ny); box(c, style, idx + k, k, t, sk, 2f) }
        for (s in intArrayOf(-1, 1)) { c.save(); c.translate(fx + s * 5.4f, fy + 4f); c.rotate(-s * 12f); r.set(-6.2f, -8.5f, 6.2f, 10.5f); f.color = if (glass) tint(fx, t, 0.5f) else mix(col, Color.WHITE, if (far) 0f else 0.14f); c.drawOval(r, f); l.color = ink; l.strokeWidth = if (glass) 2.1f else 2.7f; c.drawOval(r, l); c.restore() }
    }
    private fun head(c: Canvas, t: Float, style: Int, sk: Int, ink: Int, glass: Boolean, ex: Float, ey: Float, fx: Float, fy: Float, open: Float, happy: Boolean, mouth: Float, nod: Float, fillIt: (Path, Float, Float, Float) -> Unit, edge: (Path, Float) -> Unit) {
        c.save(); c.rotate(nod, 16f, -104f)
        // the far eye peeps over the nose
        q.reset(); q.addCircle(70f, -131f, 14.5f, Path.Direction.CW); fillIt(q, -146f, -116f, 0.16f); edge(q, 2.6f)
        if (!happy && open > 0.2f) { f.color = Color.rgb(0xFF, 0xF8, 0xE0); c.drawCircle(73f, -132f, 8.4f, f); f.color = Color.rgb(0x1E, 0x18, 0x1A); c.drawCircle(74.5f + fx * 2.6f, -132f + fy * 2.6f, 4.6f, f); f.color = Color.WHITE; c.drawCircle(76f + fx * 2.6f, -134f + fy * 2.6f, 1.6f, f) }
        head.reset(); head.moveTo(6f, -84f); head.cubicTo(-4f, -108f, -8f, -136f, -10f, -162f); head.cubicTo(-11f, -178f, 2f, -182f, 14f, -176f); head.cubicTo(36f, -166f, 58f, -148f, 74f, -126f); head.cubicTo(88f, -116f, 94f, -104f, 90f, -92f); head.cubicTo(84f, -74f, 58f, -66f, 36f, -68f); head.cubicTo(22f, -69f, 11f, -74f, 6f, -84f); head.close(); fillIt(head, -180f, -66f, 0f)
        c.save(); c.clipPath(head)
        if (!glass) { q.reset(); q.moveTo(96f, -88f); q.cubicTo(74f, -78f, 48f, -78f, 26f, -86f); q.cubicTo(14f, -88f, 4f, -84f, 0f, -80f); q.lineTo(0f, -50f); q.lineTo(96f, -50f); q.close(); f.color = mix(sk, Color.rgb(0xFF, 0xF4, 0xCC), 0.62f); c.drawPath(q, f) }
        // boxes round the eye in three rings, the outer ones covering the helmet
        val rad = floatArrayOf(27f, 41f, 57f, 88f)
        for (ring in 2 downTo 0) { val n = if (ring == 0) 7 else 8; val a0 = if (ring == 0) 128f else 122f; val a1 = if (ring == 0) 318f else 312f; for (k in 0 until n) { val g0 = Math.toRadians((a0 + (a1 - a0) * k / n).toDouble()).toFloat(); val g1 = Math.toRadians((a0 + (a1 - a0) * (k + 1) / n).toDouble()).toFloat(); val r0 = rad[ring]; val r1 = rad[ring + 1]
            corners(40f + cos(g0) * r0, -113f + sin(g0) * r0, 40f + cos(g1) * r0, -113f + sin(g1) * r0, 40f + cos(g1) * r1, -113f + sin(g1) * r1, 40f + cos(g0) * r1, -113f + sin(g0) * r1); if (seen(-13f, -182f, 96f, -66f)) box(c, style, ring + 1, k % ROWS, t, sk) } }
        c.restore(); edge(head, 3f)
        if (!glass) { f.color = Color.argb(80, 255, 255, 255); c.save(); c.translate(10f, -166f); c.rotate(28f); r.set(-10f, -3.2f, 10f, 3.2f); c.drawOval(r, f); c.restore() }
        // the big near eye: a ringed turret, then the eye itself, rolling on its own
        val x = 40f; val y = -113f; q.reset(); q.addCircle(x, y, 27f, Path.Direction.CW); if (glass) { f.color = Color.argb(34, 255, 255, 255); c.drawPath(q, f) } else { f.color = mix(sk, Color.WHITE, 0.3f); c.drawPath(q, f) }; edge(q, 2.8f)
        if (!glass) { l.color = mix(sk, Color.rgb(0x10, 0x40, 0x30), 0.28f); l.strokeWidth = 1.8f; c.drawCircle(x, y, 23f, l) }
        val lx = ex.coerceIn(-1f, 1f); val ly = ey.coerceIn(-1f, 1f); val cx = x + lx * 3f; val cy = y + ly * 3f
        if (happy) { l.color = ink; l.strokeWidth = 4f; q.reset(); q.moveTo(x - 12f, y + 4f); q.quadTo(x, y - 13f, x + 12f, y + 4f); c.drawPath(q, l) }
        else if (open < 0.2f) { l.color = ink; l.strokeWidth = 4f; q.reset(); q.moveTo(x - 12f, y - 1f); q.quadTo(x, y + 10f, x + 12f, y - 1f); c.drawPath(q, l) }
        else { f.color = Color.rgb(0xFF, 0xF8, 0xE0); r.set(cx - 18.6f, cy - 18.6f * open.coerceAtMost(1.05f), cx + 18.6f, cy + 18.6f * open.coerceAtMost(1.05f)); c.drawOval(r, f); l.color = if (glass) Color.rgb(0x2E, 0x3A, 0x40) else ink; l.strokeWidth = 2.2f; c.drawOval(r, l)
            val px = cx + lx * 5f; val py = cy + ly * 5f; f.color = Color.rgb(0xC8, 0x7C, 0x22); c.drawCircle(px, py, 12f, f); f.color = Color.rgb(0x1E, 0x14, 0x14); c.drawCircle(px, py, 8.4f, f); f.color = Color.WHITE; c.drawCircle(px + 3.6f, py - 4.2f, 3.9f, f); c.drawCircle(px - 3.8f, py + 4f, 1.8f, f) }
        // nostril, blush, and a long happy smile
        f.color = ink; c.save(); c.translate(82f, -109f); c.rotate(34f); r.set(-2.7f, -1.7f, 2.7f, 1.7f); c.drawOval(r, f); c.restore()
        f.color = Color.argb(if (glass) 110 else 165, 0xFF, 0x8C, 0xA0); r.set(17f, -88f, 33f, -78.5f); c.drawOval(r, f)
        l.color = ink; l.strokeWidth = 3f
        if (mouth > 0.1f) { val m = mouth.coerceIn(0.4f, 1f); q.reset(); q.moveTo(89f, -93f); q.cubicTo(72f, -84f, 56f, -82f, 42f, -86f); q.cubicTo(50f, -86f + 17f * m, 76f, -86f + 17f * m, 89f, -93f); q.close(); f.color = Color.rgb(0xC4, 0x40, 0x5A); c.drawPath(q, f); c.save(); c.clipPath(q); f.color = Color.rgb(0xFF, 0x96, 0xA8); c.drawCircle(64f, -72f, 9f, f); c.restore(); c.drawPath(q, l) }
        else { q.reset(); q.moveTo(90f, -93f); q.cubicTo(74f, -82f, 56f, -79f, 41f, -86f); q.quadTo(37.5f, -88f, 37f, -91.5f); c.drawPath(q, l) }
        c.restore()
    }
}

/** v10.130 the bug hunt, shared by his body (Camo) and the screen (FunFx), so head, tongue and bugs always agree. */
internal object BugHunt {
    const val N = 7
    const val START = 0.07f
    const val EACH = 0.116f
    const val END = START + N * EACH
    /** How steeply each bug flies above his mouth (degrees), and how far out on that line (1 = near the screen's edge). */
    val UP = floatArrayOf(68f, 26f, 80f, 48f, 9f, 75f, 62f)
    val FAR = floatArrayOf(0.74f, 0.9f, 0.94f, 0.72f, 0.9f, 0.56f, 0.96f)
    val COLOURS = intArrayOf(Color.rgb(0xFF, 0x46, 0x5A), Color.rgb(0xFF, 0xC8, 0x28), Color.rgb(0x3C, 0xC8, 0xFF), Color.rgb(0x6A, 0xE0, 0x50), Color.rgb(0xFF, 0x6A, 0xD0), Color.rgb(0xFF, 0x8A, 0x2A), Color.WHITE)
    private fun ss(a: Float, b: Float, x: Float): Float { val u = ((x - a) / (b - a)).coerceIn(0f, 1f); return u * u * (3f - 2f * u) }
    fun cur(k: Float): Int { val q = (k - START) / EACH; return if (q >= 0f && q < N) q.toInt() else -1 }
    fun part(k: Float): Float { val q = (k - START) / EACH; return q - floor(q) }
    /** 0..1 how far the tongue is out. */
    fun reach(k: Float): Float { if (cur(k) < 0) return 0f; val u = part(k); return ss(0.24f, 0.38f, u) * (1f - ss(0.46f, 0.7f, u)) }
    private fun tilt(i: Int) = if (i < 0 || i >= N) 0f else -(UP[i] * 0.5f).coerceAtMost(32f)
    /** His head turns to the next bug first, holds still for the shot, and then looks for another one. */
    fun nod(k: Float): Float { val q = (k - START) / EACH; if (q <= -1f) return 0f; val i = floor(q).toInt(); val e = ss(0f, 0.2f, q - i); val a = tilt(i - 1); return a + (tilt(i) - a) * e }
    /** His colours now: each bug's colour runs from his mouth to the tip of his tail. */
    fun style(k: Float): Int {
        val q = (k - START) / EACH; val eaten = if (q < 0.7f) -1 else min(N - 1, floor(q - 0.7f).toInt()); if (eaten < 0) return ChameleonArt.PLAIN
        val run = ((q - 0.7f - eaten) / 0.5f).coerceIn(0f, 1f); if (eaten == N - 1 && run >= 0.5f) return ChameleonArt.RAINBOW
        ChameleonArt.eatNew = COLOURS[eaten]; ChameleonArt.eatOld = if (eaten == 0) Color.rgb(0x6C, 0xCC, 0x58) else COLOURS[eaten - 1]; ChameleonArt.eatK = run; return ChameleonArt.EAT
    }
}
