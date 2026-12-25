package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.cos
import kotlin.math.sin

/**
 * v10.105 Natya's filmi star switch, full screen (power "filmistar", CHARGE phase). A pure overlay: coloured stage
 * light beams swing down from the top edge of the screen like a film set, gold and pink star confetti flutters down,
 * and the whole screen flashes white at the two costume changes (Natya.SWAP_IN / SWAP_OUT). The beams come on with
 * the first flash and go with the second. Procedural, hash-based, no RNG.
 */
object NatyaFx {
    const val STAR = "filmistar"
    private const val SWAP_IN = 0.085f
    private const val SWAP_OUT = 0.915f
    private val BEAMS = intArrayOf(Color.rgb(0xFF, 0x3C, 0x9C), Color.rgb(0xFF, 0xD2, 0x3A), Color.rgb(0x3C, 0xD2, 0xFF), Color.rgb(0xB0, 0x6C, 0xFF), Color.rgb(0xFF, 0x8A, 0x3C))
    private val CONFETTI = intArrayOf(Color.rgb(0xFF, 0xD8, 0x4A), Color.rgb(0xFF, 0x8E, 0xC8), Color.WHITE, Color.rgb(0x8E, 0xE4, 0xFF))
    private fun ss(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
    private fun bell(a: Float, b: Float, x: Float): Float = if (x <= a || x >= b) 0f else sin((x - a) / (b - a) * Math.PI.toFloat())
    private fun hs(i: Int): Float { var x = i * 374761393 + 668265263; x = (x xor (x ushr 13)) * 1274126177; return ((x xor (x ushr 16)) and 0xFFFF) / 65535f }

    fun stage(c: Canvas, w: Float, h: Float, k: Float, t: Float, cx: Float, s: Float, fill: Paint, path: Path) {
        fill.shader = null
        val env = ss(SWAP_IN - 0.02f, SWAP_IN + 0.05f, k) * (1f - ss(SWAP_OUT - 0.05f, SWAP_OUT + 0.02f, k))
        if (env > 0.01f) {
            // a soft dim so the lights read
            fill.color = Color.rgb(0x18, 0x08, 0x28); fill.alpha = (70 * env).toInt(); c.drawRect(0f, 0f, w, h, fill)
            // stage beams from lamps along the top edge, swinging to the beat
            for (i in 0 until 5) {
                val lx = w * (0.1f + 0.2f * i)
                val swing = 0.55f * sin(t * (1.6f + 0.25f * i) + i * 1.7f)
                val bx = lx + sin(swing) * h * 0.9f
                val half = w * 0.11f
                path.reset(); path.moveTo(lx - 6f * s, 0f); path.lineTo(lx + 6f * s, 0f); path.lineTo(bx + half, h); path.lineTo(bx - half, h); path.close()
                fill.color = BEAMS[i]; fill.alpha = (60 * env).toInt(); c.drawPath(path, fill)
                fill.alpha = (200 * env).toInt(); c.drawCircle(lx, 0f, 9f * s, fill)
            }
            // star confetti fluttering down
            for (i in 0 until 46) {
                val sp = 0.18f + 0.22f * hs(i * 7 + 1)
                val ph = (t * sp + hs(i * 13 + 3)) % 1f
                val x = w * hs(i * 5 + 2) + 16f * s * sin(t * 3f + i)
                val y = -10f * s + (h + 20f * s) * ph
                val r = (3f + 3f * hs(i * 3 + 9)) * s
                star(c, x, y, r, CONFETTI[i % CONFETTI.size], (230 * env).toInt(), fill, path)
            }
        }
        // the white flash at each costume change
        val flash = maxOf(bell(SWAP_IN - 0.04f, SWAP_IN + 0.05f, k), bell(SWAP_OUT - 0.04f, SWAP_OUT + 0.05f, k))
        if (flash > 0.01f) { fill.color = Color.WHITE; fill.alpha = (150 * flash).toInt(); c.drawRect(0f, 0f, w, h, fill) }
        fill.alpha = 255
    }

    private fun star(c: Canvas, x: Float, y: Float, r: Float, col: Int, a: Int, fill: Paint, path: Path) {
        fill.color = col; fill.alpha = a.coerceIn(0, 255)
        path.reset()
        path.moveTo(x, y - r); path.quadTo(x, y, x + r, y); path.quadTo(x, y, x, y + r); path.quadTo(x, y, x - r, y); path.quadTo(x, y, x, y - r); path.close()
        c.drawPath(path, fill)
    }
}
