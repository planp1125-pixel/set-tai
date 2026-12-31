package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import kotlin.math.abs
import kotlin.math.sin

/**
 * v10.125 clones that use the whole screen (drawn on the screen layer, where there is room):
 * - Natya's mirror clones: five copies in different outfits (silk, party outfit, each with or without sunglasses) line up
 *   across the full width and dance in sync with her.
 * - Kutti Satan's shadow clones: dark copies pop up all over the screen, high and low, and copy his dance.
 * The rig is already laid out for the real body; each copy is the same rig moved to its spot.
 */
object WideClones {
    const val SATAN_SPOTS = 5
    private val layer = Paint()
    private val shadow = Paint().apply { colorFilter = PorterDuffColorFilter(Color.rgb(70, 0, 12), PorterDuff.Mode.SRC_ATOP) }

    fun handles(id: String?) = id == "mirrorclones" || id == "shadowclone"

    private fun hs(i: Int, salt: Int): Float { val v = sin((i * 127.1f + salt * 311.7f) * 0.0174533f * 57.3f) * 43758.547f; return v - kotlin.math.floor(v) }

    /** Where shadow clone [i] stands (screen px, its feet). */
    fun satanSpot(i: Int, w: Float, h: Float, floorY: Float): Pair<Float, Float> {
        val x = w * (0.08f + 0.84f * ((i + 0.5f) / SATAN_SPOTS) + 0.06f * (hs(i, 90) - 0.5f))
        val y = floorY - (floorY * 0.6f) * hs(i, 91)
        return x to y
    }

    /**
     * Draw the copies for power [id]. [feetX],[feetY] = the real body's feet in the rig's own coordinates; [offX],[offY]
     * = where the rig's coordinates sit on [c] (the window's screen position, or 0 when [c] is already the screen).
     */
    fun draw(c: Canvas, renderer: MonkeyRenderer, rig: MonkeyRig, pose: Pose, t: Float, id: String,
             w: Float, h: Float, feetX: Float, feetY: Float, offX: Float, offY: Float) {
        when (id) {
            "mirrorclones" -> {
                val e = pose.clones
                if (e <= 0.02f) return
                val realX = feetX + offX
                val slots = 6
                var nearest = 0
                for (j in 1 until slots) if (abs(w * (j + 0.5f) / slots - realX) < abs(w * (nearest + 0.5f) / slots - realX)) nearest = j
                val outfits = floatArrayOf(0f, 1f, -1f, 2f, 1f)   // silk, party outfit, silk + shades, party + shades, party
                val keep = pose.dvFire
                var n = 0
                for (j in 0 until slots) {
                    if (j == nearest) continue
                    val tx = w * (j + 0.5f) / slots
                    pose.dvFire = outfits[n % outfits.size]; n++
                    layer.alpha = (240 * e).toInt().coerceIn(0, 255)
                    c.saveLayer(null, layer)
                    c.translate(tx - feetX, offY)
                    renderer.draw(c, rig, pose, t)
                    c.restore()
                }
                pose.dvFire = keep
            }
            "shadowclone" -> {
                val e = pose.dvClone
                if (e <= 0.02f) return
                for (i in 0 until SATAN_SPOTS) {
                    val (tx, ty) = satanSpot(i, w, h, feetY + offY)
                    if (abs(tx - (feetX + offX)) < w * 0.08f && abs(ty - (feetY + offY)) < h * 0.05f) continue
                    shadow.alpha = (190 * e).toInt().coerceIn(0, 255)
                    c.saveLayer(null, shadow)
                    c.translate(tx - feetX, ty - feetY)
                    renderer.draw(c, rig, pose, t + i * 0.07f)
                    c.restore()
                }
            }
        }
    }
}
