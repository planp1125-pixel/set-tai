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
 * v11.0 Rangu's full-screen kolam (power "kolam_bloom", CHARGE phase). A big rangoli blooms in the middle of the
 * screen in five beats over k 0..1:
 *  0.00-0.16 a grid of white pulli dots pops in, row by row;
 *  0.10-0.46 white chalk lines loop round the dots and draw the petal rings, ring by ring;
 *  0.30-0.72 each ring of petals fills with colour (pink, orange, yellow, green, blue, purple);
 *  0.55-0.90 four little diyas light up round it, flames flickering, sparkles twinkle;
 *  0.86-1.00 it all fades away in a sparkle.
 * A pure overlay: nothing is drawn behind it, the screen underneath stays visible between the lines.
 * Procedural, in screen px, no RNG (hash-based sparkles), only the [path] passed in is rebuilt.
 */
object RangoliFx {
    const val BLOOM = "kolam_bloom"
    private val CHALK = Color.rgb(0xFF, 0xFC, 0xF2)
    private val EDGE = Color.rgb(0x3A, 0x1A, 0x24)
    private val DIYA = Color.rgb(0xC8, 0x6A, 0x2A)
    private val DIYA_DARK = Color.rgb(0x8A, 0x40, 0x16)
    private val FLAME_OUT = Color.rgb(0xFF, 0x9A, 0x1C)
    private val FLAME_IN = Color.rgb(0xFF, 0xF0, 0x9A)

    private fun ss(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
    private fun h(i: Int): Float { var x = i * 374761393 + 668265263; x = (x xor (x ushr 13)) * 1274126177; return ((x xor (x ushr 16)) and 0xFFFF) / 65535f }

    // ---- v11.0.1 many kolams: every bloom draws the NEXT design, so she never draws the same one twice in a row ----
    private const val PETAL = 0; private const val ROUND = 1; private const val DIAMOND = 2; private const val MANGO = 3; private const val RAY = 4; private const val FEATHER = 5
    /** One ring of shapes: [type], [n] round the circle, from radius [r0] to [r1] (fractions of R), half-width [hw], turned by half a step if [twist]. */
    private class Ring(val type: Int, val n: Int, val r0: Float, val r1: Float, val hw: Float, val twist: Boolean = false)
    private const val DOTS_DIAMOND = 0; private const val DOTS_SIKKU = 1; private const val DOTS_RING = 2
    private const val BORDER_LOOPS = 0; private const val BORDER_SCALLOP = 1; private const val BORDER_DOTS = 2
    private class Design(val name: String, val rings: Array<Ring>, val dots: Int, val border: Int, val palette: Int, val diyas: Int, val peacock: Boolean = false)

    private val DESIGNS = arrayOf(
        Design("lotus", arrayOf(Ring(PETAL, 8, 0.10f, 0.34f, 0.10f), Ring(PETAL, 12, 0.30f, 0.58f, 0.10f, true),
            Ring(PETAL, 16, 0.55f, 0.80f, 0.085f), Ring(PETAL, 24, 0.78f, 0.98f, 0.06f, true)), DOTS_DIAMOND, BORDER_LOOPS, 0, 4),
        Design("sikku", arrayOf(Ring(DIAMOND, 4, 0.08f, 0.5f, 0.16f), Ring(ROUND, 8, 0.55f, 0.75f, 0.075f, true),
            Ring(PETAL, 16, 0.72f, 0.98f, 0.07f)), DOTS_SIKKU, BORDER_SCALLOP, 2, 4),
        Design("mango", arrayOf(Ring(PETAL, 6, 0.10f, 0.40f, 0.13f), Ring(MANGO, 6, 0.38f, 0.72f, 0.12f, true),
            Ring(ROUND, 12, 0.76f, 0.88f, 0.05f), Ring(DIAMOND, 24, 0.86f, 1.0f, 0.035f)), DOTS_RING, BORDER_DOTS, 4, 6),
        Design("sun", arrayOf(Ring(ROUND, 1, 0f, 0f, 0.16f), Ring(RAY, 12, 0.18f, 0.62f, 0.13f), Ring(RAY, 12, 0.2f, 0.48f, 0.08f, true),
            Ring(PETAL, 24, 0.64f, 0.92f, 0.06f)), DOTS_DIAMOND, BORDER_SCALLOP, 1, 8),
        Design("star", arrayOf(Ring(DIAMOND, 8, 0.06f, 0.55f, 0.11f), Ring(DIAMOND, 8, 0.1f, 0.42f, 0.08f, true),
            Ring(ROUND, 16, 0.64f, 0.76f, 0.05f), Ring(MANGO, 16, 0.78f, 1.0f, 0.06f)), DOTS_RING, BORDER_LOOPS, 3, 4),
        Design("jasmine", arrayOf(Ring(ROUND, 6, 0.14f, 0.30f, 0.09f), Ring(PETAL, 10, 0.28f, 0.6f, 0.12f), Ring(PETAL, 10, 0.4f, 0.66f, 0.07f, true),
            Ring(ROUND, 20, 0.72f, 0.84f, 0.045f), Ring(PETAL, 20, 0.84f, 1.0f, 0.05f, true)), DOTS_SIKKU, BORDER_DOTS, 5, 6),
        // mayil: a peacock in the middle with a full fan of eye-spot feathers round it
        Design("mayil", arrayOf(Ring(PETAL, 12, 0.36f, 0.52f, 0.06f, true), Ring(FEATHER, 16, 0.5f, 1.0f, 0.1f),
            Ring(ROUND, 16, 0.5f, 0.6f, 0.035f, true)), DOTS_RING, BORDER_SCALLOP, 4, 4, peacock = true),
    )
    private val PEACOCK_BLUE = Color.rgb(0x1E, 0x5F, 0xD8)
    private val PEACOCK_TEAL = Color.rgb(0x14, 0xB8, 0xA6)
    private val PEACOCK_GREEN = Color.rgb(0x2E, 0xA8, 0x4A)
    private val PEACOCK_NAVY = Color.rgb(0x16, 0x1E, 0x6E)
    private val PEACOCK_GOLD = Color.rgb(0xF2, 0xC2, 0x2E)
    val designCount get() = DESIGNS.size

    /** Which design the current bloom draws; moves on to the next one each time a new bloom starts (k drops back). */
    private var current = (System.currentTimeMillis() / 1000L % 7L).toInt()
    private var lastK = 2f
    private fun pick(k: Float): Int { if (k < lastK - 0.3f) current = (current + 1) % DESIGNS.size; lastK = k; return current }

    /** One shape pointing up (-y) from [r0] to [r1] with half-width [hw]. */
    private fun shape(path: Path, type: Int, r0: Float, r1: Float, hw: Float) {
        when (type) {
            ROUND -> { path.reset(); path.addCircle(0f, -(r0 + r1) / 2f, hw, Path.Direction.CW) }
            DIAMOND -> { val m = r0 + (r1 - r0) * 0.5f
                path.reset(); path.moveTo(0f, -r0); path.lineTo(hw, -m); path.lineTo(0f, -r1); path.lineTo(-hw, -m); path.close() }
            MANGO -> { val L = r1 - r0   // a paisley: round belly near r0, the tip curling over to one side
                path.reset(); path.moveTo(0f, -r0)
                path.cubicTo(hw * 1.6f, -r0 - L * 0.05f, hw * 1.4f, -r0 - L * 0.75f, hw * 0.2f, -r1)
                path.cubicTo(-hw * 0.3f, -r1 + L * 0.08f, -hw * 0.1f, -r1 + L * 0.2f, -hw * 0.5f, -r0 - L * 0.55f)
                path.cubicTo(-hw * 1.4f, -r0 - L * 0.25f, -hw * 1.1f, -r0 + L * 0.02f, 0f, -r0); path.close() }
            FEATHER -> { val L = r1 - r0   // a long feather, widest near its tip (the eye sits there)
                path.reset(); path.moveTo(0f, -r0)
                path.cubicTo(hw * 0.5f, -r0 - L * 0.4f, hw * 1.2f, -r0 - L * 0.7f, hw, -r0 - L * 0.88f)
                path.cubicTo(hw * 0.7f, -r1 - L * 0.02f, -hw * 0.7f, -r1 - L * 0.02f, -hw, -r0 - L * 0.88f)
                path.cubicTo(-hw * 1.2f, -r0 - L * 0.7f, -hw * 0.5f, -r0 - L * 0.4f, 0f, -r0); path.close() }
            RAY -> { path.reset(); path.moveTo(-hw, -r0); path.quadTo(-hw * 0.3f, -(r0 + r1) / 2f, 0f, -r1); path.quadTo(hw * 0.3f, -(r0 + r1) / 2f, hw, -r0); path.close() }
            else -> petal(path, r0, r1, hw)
        }
    }

    fun bloom(c: Canvas, w: Float, h: Float, k: Float, t: Float, s: Float, fill: Paint, stroke: Paint, path: Path, r: RectF, design: Int = pick(k)) {
        val d = DESIGNS[((design % DESIGNS.size) + DESIGNS.size) % DESIGNS.size]
        val cx = w / 2f; val cy = h * 0.44f
        val R = min(w * 0.36f, h * 0.26f)   // loops reach 1.15R, diyas 1.3R: all inside the screen
        val fadeOut = 1f - ss(0.86f, 1f, k)
        if (fadeOut <= 0.01f) return
        fill.shader = null; stroke.shader = null
        val rings = d.rings; val nr = rings.size
        val cols = RangoliRenderer.COLOURS
        // 1. colours (under the chalk), ring by ring from the middle out
        for ((ri, ring) in rings.withIndex()) {
            val col = ss(0.30f + ri * 0.36f / nr, 0.42f + ri * 0.36f / nr, k) * fadeOut
            if (col <= 0.01f) continue
            for (i in 0 until ring.n) {
                val a = 360f * i / ring.n + (if (ring.twist) 180f / ring.n else 0f)
                shape(path, ring.type, R * ring.r0, R * ring.r1, R * ring.hw)
                fill.color = if (ring.type == FEATHER) PEACOCK_GREEN else cols[(d.palette + ri * 2 + i % 2) % cols.size]; fill.alpha = (235 * col).toInt()
                c.save(); c.translate(cx, cy); c.rotate(a)
                c.scale(0.55f + 0.45f * col, 0.55f + 0.45f * col, 0f, -R * (ring.r0 + ring.r1) / 2f)
                c.drawPath(path, fill)
                stroke.color = EDGE; stroke.alpha = (90 * col).toInt(); stroke.strokeWidth = 1.2f * s; c.drawPath(path, stroke)
                if (ring.type == FEATHER) {   // the eye: gold, teal, blue and a navy heart
                    val ey = -R * (ring.r0 + (ring.r1 - ring.r0) * 0.8f); val er = R * ring.hw
                    for ((j, cc) in intArrayOf(PEACOCK_GOLD, PEACOCK_TEAL, PEACOCK_BLUE, PEACOCK_NAVY).withIndex()) {
                        fill.color = cc; fill.alpha = (245 * col).toInt()
                        r.set(-er * (0.95f - j * 0.2f), ey - er * (1.15f - j * 0.25f), er * (0.95f - j * 0.2f), ey + er * (0.95f - j * 0.22f)); c.drawOval(r, fill)
                    }
                }
                c.restore()
            }
        }
        val core = ss(0.30f, 0.40f, k) * fadeOut
        if (d.peacock) { if (core > 0.01f) peacock(c, cx, cy, R * 0.34f, core, s, fill, stroke, path) } else if (core > 0.01f) {
            fill.color = cols[(d.palette + 2) % cols.size]; fill.alpha = (255 * core).toInt(); c.drawCircle(cx, cy, R * 0.09f * (0.6f + 0.4f * core), fill)
            fill.color = cols[d.palette % cols.size]; fill.alpha = (255 * core).toInt(); c.drawCircle(cx, cy, R * 0.045f, fill)
        }
        // 2. white chalk outlines, ring by ring, each shape appearing in turn round the circle
        stroke.strokeCap = Paint.Cap.ROUND; stroke.strokeJoin = Paint.Join.ROUND
        for ((ri, ring) in rings.withIndex()) {
            val q = ss(0.10f + ri * 0.3f / nr, 0.22f + ri * 0.3f / nr, k)
            if (q <= 0.001f) continue
            val shown = q * ring.n
            for (i in 0 until ring.n) {
                val part = (shown - i).coerceIn(0f, 1f)
                if (part <= 0f) break
                val a = 360f * i / ring.n + (if (ring.twist) 180f / ring.n else 0f)
                shape(path, ring.type, R * ring.r0, R * (ring.r0 + (ring.r1 - ring.r0) * part), R * ring.hw * part)
                c.save(); c.translate(cx, cy); c.rotate(a); chalk(c, path, stroke, s, fadeOut); c.restore()
            }
        }
        // the border, drawn sweeping round
        val loopQ = ss(0.40f, 0.52f, k)
        if (loopQ > 0f) {
            r.set(cx - R * 1.04f, cy - R * 1.04f, cx + R * 1.04f, cy + R * 1.04f)
            path.reset(); path.addArc(r, -90f, 360f * loopQ)
            val n = if (d.border == BORDER_SCALLOP) 24 else 32
            for (i in 0 until (n * loopQ).toInt()) {
                val a = (2 * PI * i / n - PI / 2).toFloat()
                when (d.border) {
                    BORDER_SCALLOP -> {
                        val mx = cx + R * 1.06f * cos(a + (PI / n).toFloat()); val my = cy + R * 1.06f * sin(a + (PI / n).toFloat())
                        path.addCircle(mx, my, R * 0.065f, Path.Direction.CW) }
                    BORDER_DOTS -> Unit
                    else -> path.addCircle(cx + R * 1.1f * cos(a), cy + R * 1.1f * sin(a), R * 0.05f, Path.Direction.CW)
                }
            }
            chalk(c, path, stroke, s, fadeOut)
            if (d.border == BORDER_DOTS) {
                for (i in 0 until (n * loopQ).toInt()) {
                    val a = (2 * PI * i / n - PI / 2).toFloat()
                    dot(c, cx + R * 1.11f * cos(a), cy + R * 1.11f * sin(a), 3.4f * s, fill, cols[(d.palette + i) % cols.size], fadeOut)
                }
            }
        }
        // 3. the pulli dots (on top, like real kolam dots)
        val dotsIn = ss(0f, 0.16f, k)
        when (d.dots) {
            DOTS_SIKKU -> {   // a square grid of dots, each wrapped in a chalk loop (a sikku kolam weave)
                val g = 5; val sp = R * 0.17f
                for (row in 0 until g) for (col in 0 until g) {
                    val appear = ((dotsIn * (g + 2)) - row).coerceIn(0f, 1f)
                    if (appear <= 0f) continue
                    val x = cx + (col - 2) * sp; val y = cy + (row - 2) * sp
                    if ((row + col) % 2 == 0) { path.reset(); path.addCircle(x, y, sp * 0.62f * appear, Path.Direction.CW); chalk(c, path, stroke, s * 0.8f, fadeOut * ss(0.08f, 0.3f, k)) }
                    dot(c, x, y, 3f * s * appear * (1f + 0.5f * sin(appear * PI.toFloat())), fill, CHALK, fadeOut)
                }
            }
            DOTS_RING -> {   // dots in three circles
                for (ring in (if (d.peacock) 3 else 1)..3) { val n = ring * 6
                    for (i in 0 until n) { val appear = ((dotsIn * 4f) - ring + 1).coerceIn(0f, 1f); if (appear <= 0f) continue
                        val a = (2 * PI * i / n).toFloat()
                        dot(c, cx + R * 0.17f * ring * cos(a), cy + R * 0.17f * ring * sin(a), 3f * s * appear * (1f + 0.5f * sin(appear * PI.toFloat())), fill, CHALK, fadeOut) } }
            }
            else -> {
                val g = 7
                for (row in 0 until g) for (col in 0 until g) {
                    val dx = col - (g - 1) / 2f; val dy = row - (g - 1) / 2f
                    if (kotlin.math.abs(dx) + kotlin.math.abs(dy) > (g - 1) / 2f + 0.01f) continue   // a diamond of dots
                    val appear = ((dotsIn * (g + 2)) - row).coerceIn(0f, 1f)
                    if (appear <= 0f) continue
                    dot(c, cx + dx * R * 0.2f, cy + dy * R * 0.2f, 3.2f * s * appear * (1f + 0.5f * sin(appear * PI.toFloat())), fill, CHALK, fadeOut)
                }
            }
        }

        // 4. diyas round it (4, 6 or 8 by design)
        val lit = ss(0.55f, 0.66f, k) * fadeOut
        if (lit > 0.01f) {
            for (i in 0 until d.diyas) {
                val a = (PI / d.diyas + i * 2 * PI / d.diyas - PI / 2).toFloat()
                diya(c, cx + min(R * 1.22f, w * 0.4f) * cos(a), cy + R * 1.22f * sin(a), R * 0.11f, lit, t + i * 0.7f, fill, path)   // never off the screen sides
            }
        }
        // sparkles twinkling over the kolam, more as it finishes; at the end they float up
        val spark = ss(0.5f, 0.7f, k) * fadeOut
        if (spark > 0.01f) {
            for (i in 0 until 26) {
                val a = h(i) * 2f * PI.toFloat(); val d = R * (0.2f + 1.0f * h(i + 50))
                val rise = ss(0.86f, 1f, k) * R * 0.6f * (0.5f + h(i + 9))
                val tw = 0.5f + 0.5f * sin(t * (5f + 4f * h(i + 3)) + i)
                val x = cx + d * cos(a); val y = cy + d * sin(a) - rise
                fill.color = if (i % 3 == 0) RangoliRenderer.COLOURS[2] else Color.WHITE
                fill.alpha = (230 * spark * tw).toInt()
                val sz = (2.2f + 2.4f * h(i + 21)) * s * (0.6f + 0.4f * tw)
                path.reset(); path.moveTo(x, y - sz * 2f); path.lineTo(x + sz * 0.5f, y - sz * 0.5f); path.lineTo(x + sz * 2f, y)
                path.lineTo(x + sz * 0.5f, y + sz * 0.5f); path.lineTo(x, y + sz * 2f); path.lineTo(x - sz * 0.5f, y + sz * 0.5f)
                path.lineTo(x - sz * 2f, y); path.lineTo(x - sz * 0.5f, y - sz * 0.5f); path.close()
                c.drawPath(path, fill)
            }
        }
        fill.alpha = 255; stroke.alpha = 255
    }

    /** The peacock in the middle of the mayil kolam: blue body, curved neck, crest and a small gold beak (size [z] ~ body height). */
    private fun peacock(c: Canvas, cx: Float, cy: Float, z: Float, a: Float, s: Float, fill: Paint, stroke: Paint, path: Path) {
        val al = (255 * a).toInt()
        c.save(); c.translate(cx, cy); c.scale(0.6f + 0.4f * a, 0.6f + 0.4f * a)
        // body: a plump teardrop
        path.reset(); path.moveTo(0f, z * 0.62f)
        path.cubicTo(-z * 0.55f, z * 0.6f, -z * 0.55f, -z * 0.05f, -z * 0.12f, -z * 0.2f)
        path.cubicTo(z * 0.25f, -z * 0.3f, z * 0.55f, z * 0.2f, 0f, z * 0.62f); path.close()
        fill.color = PEACOCK_BLUE; fill.alpha = al; c.drawPath(path, fill)
        // neck curving up to the head
        path.reset(); path.moveTo(-z * 0.2f, -z * 0.12f)
        path.cubicTo(-z * 0.3f, -z * 0.45f, -z * 0.05f, -z * 0.6f, 0f, -z * 0.78f)
        path.lineTo(z * 0.14f, -z * 0.74f)
        path.cubicTo(z * 0.1f, -z * 0.5f, z * 0.0f, -z * 0.35f, z * 0.12f, -z * 0.12f); path.close()
        c.drawPath(path, fill)
        c.drawCircle(z * 0.06f, -z * 0.84f, z * 0.13f, fill)                                   // head
        fill.color = PEACOCK_TEAL; fill.alpha = al
        path.reset(); path.moveTo(-z * 0.08f, z * 0.1f); path.quadTo(z * 0.05f, z * 0.3f, -z * 0.02f, z * 0.5f); path.quadTo(-z * 0.22f, z * 0.32f, -z * 0.08f, z * 0.1f); c.drawPath(path, fill)   // wing
        fill.color = PEACOCK_GOLD; fill.alpha = al
        path.reset(); path.moveTo(z * 0.17f, -z * 0.88f); path.lineTo(z * 0.32f, -z * 0.82f); path.lineTo(z * 0.17f, -z * 0.78f); path.close(); c.drawPath(path, fill)   // beak
        fill.color = Color.WHITE; fill.alpha = al; c.drawCircle(z * 0.09f, -z * 0.87f, z * 0.045f, fill)
        fill.color = PEACOCK_NAVY; fill.alpha = al; c.drawCircle(z * 0.1f, -z * 0.87f, z * 0.022f, fill)
        // crest: three little stalks with gold tips
        stroke.color = PEACOCK_BLUE; stroke.alpha = al; stroke.strokeWidth = 1.6f * s
        for (j in -1..1) {
            val tx = z * (0.02f + j * 0.09f); val ty = -z * 1.15f
            c.drawLine(z * 0.04f, -z * 0.95f, tx, ty, stroke)
            fill.color = PEACOCK_GOLD; fill.alpha = al; c.drawCircle(tx, ty, z * 0.04f, fill)
        }
        // chalk outline round the body and head
        path.reset(); path.moveTo(0f, z * 0.62f)
        path.cubicTo(-z * 0.55f, z * 0.6f, -z * 0.55f, -z * 0.05f, -z * 0.12f, -z * 0.2f)
        path.cubicTo(z * 0.25f, -z * 0.3f, z * 0.55f, z * 0.2f, 0f, z * 0.62f); path.close()
        path.addCircle(z * 0.06f, -z * 0.84f, z * 0.13f, Path.Direction.CW)
        chalk(c, path, stroke, s * 0.8f, a)
        c.restore()
    }

    /** A kolam dot with a soft dark edge. */
    private fun dot(c: Canvas, x: Float, y: Float, rad: Float, fill: Paint, col: Int, a: Float) {
        if (rad <= 0f) return
        fill.color = EDGE; fill.alpha = (110 * a).toInt(); c.drawCircle(x, y, rad + 1.3f, fill)
        fill.color = col; fill.alpha = (255 * a).toInt(); c.drawCircle(x, y, rad, fill)
    }

    /** A white chalk line with a soft dark edge under it, so the overlay reads on white and on dark screens alike. */
    private fun chalk(c: Canvas, path: Path, stroke: Paint, s: Float, a: Float) {
        stroke.color = EDGE; stroke.alpha = (110 * a).toInt(); stroke.strokeWidth = 5f * s; c.drawPath(path, stroke)
        stroke.color = CHALK; stroke.alpha = (255 * a).toInt(); stroke.strokeWidth = 2.6f * s; c.drawPath(path, stroke)
    }

    /** A teardrop petal pointing up (-y) from radius [r0] to [r1] with half-width [hw], in the current canvas. */
    private fun petal(path: Path, r0: Float, r1: Float, hw: Float) {
        val mid = r0 + (r1 - r0) * 0.45f
        path.reset(); path.moveTo(0f, -r0)
        path.cubicTo(hw * 1.3f, -mid, hw * 0.6f, -r1 + (r1 - r0) * 0.1f, 0f, -r1)
        path.cubicTo(-hw * 0.6f, -r1 + (r1 - r0) * 0.1f, -hw * 1.3f, -mid, 0f, -r0)
        path.close()
    }

    /** A clay diya with a flickering flame and a warm glow. */
    private fun diya(c: Canvas, x: Float, y: Float, sz: Float, lit: Float, t: Float, fill: Paint, path: Path) {
        fill.color = FLAME_OUT; fill.alpha = (70 * lit).toInt(); c.drawCircle(x, y - sz * 0.9f, sz * 1.7f, fill)
        fill.color = DIYA; fill.alpha = (255 * lit).toInt()
        path.reset(); path.moveTo(x - sz * 1.2f, y - sz * 0.2f); path.quadTo(x - sz * 1.1f, y + sz * 0.75f, x, y + sz * 0.75f)
        path.quadTo(x + sz * 1.1f, y + sz * 0.75f, x + sz * 1.2f, y - sz * 0.2f); path.quadTo(x + sz * 1.5f, y - sz * 0.35f, x + sz * 1.45f, y - sz * 0.05f)
        path.close(); c.drawPath(path, fill)
        fill.color = DIYA_DARK; fill.alpha = (255 * lit).toInt(); c.drawRect(x - sz * 1.2f, y - sz * 0.25f, x + sz * 1.2f, y - sz * 0.05f, fill)
        val fl = 1f + 0.15f * sin(t * 17f) + 0.08f * sin(t * 29f)
        val lean = sz * 0.12f * sin(t * 7f)
        fill.color = FLAME_OUT; fill.alpha = (255 * lit).toInt()
        path.reset(); path.moveTo(x - sz * 0.32f, y - sz * 0.3f)
        path.quadTo(x - sz * 0.4f, y - sz * 0.9f * fl, x + lean, y - sz * 1.45f * fl)
        path.quadTo(x + sz * 0.4f, y - sz * 0.9f * fl, x + sz * 0.32f, y - sz * 0.3f); path.close(); c.drawPath(path, fill)
        fill.color = FLAME_IN
        path.reset(); path.moveTo(x - sz * 0.15f, y - sz * 0.32f)
        path.quadTo(x - sz * 0.2f, y - sz * 0.75f * fl, x + lean * 0.6f, y - sz * 1.05f * fl)
        path.quadTo(x + sz * 0.2f, y - sz * 0.75f * fl, x + sz * 0.15f, y - sz * 0.32f); path.close(); c.drawPath(path, fill)
    }
}
