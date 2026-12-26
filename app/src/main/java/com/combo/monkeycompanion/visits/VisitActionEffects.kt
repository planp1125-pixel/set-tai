package com.combo.monkeycompanion.visits

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.combo.monkeycompanion.brain.MonkeyState
import kotlin.math.cos
import kotlin.math.sin

/** Small transparent effects rendered in the visit window. */
internal class VisitActionEffects(private val kind: VisitKind, character: String) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val splashColor = Color.HSVToColor(floatArrayOf((character.hashCode().ushr(1) % 135 + 160).toFloat(), 0.6f, 0.98f))
    private val splashPattern = (character.hashCode().ushr(1) % 3)
    private val confetti = intArrayOf(0xFFFF607B.toInt(), 0xFFFFCD58.toInt(), 0xFF78DED8.toInt(), 0xFFB5A0FF.toInt())

    val state = when (kind) {
        VisitKind.DANCE, VisitKind.PARTY, VisitKind.FLOWER_SHOWER, VisitKind.FIREWORKS, VisitKind.KOLAM, VisitKind.FIREFLIES -> MonkeyState.DANCE
        VisitKind.CRACK, VisitKind.SPLASH, VisitKind.UFO_BEAM -> MonkeyState.PLAYFUL
        VisitKind.HUG, VisitKind.CAKE, VisitKind.UNKNOWN -> MonkeyState.HAPPY_PAT
        VisitKind.KISS -> MonkeyState.GIGGLE
        VisitKind.POWER -> MonkeyState.POWER
        VisitKind.SLEEP -> MonkeyState.SLEEP
        VisitKind.PROPOSE_RING, VisitKind.PROPOSE_ROSE, VisitKind.PROPOSE_BOUQUET,
        VisitKind.PROPOSE_FIREWORKS, VisitKind.PROPOSE_BALLOON, VisitKind.PROPOSE_FIREFLIES, VisitKind.PROPOSE_NIGHT_HEART, VisitKind.PROPOSE_SPRAY_HEART -> MonkeyState.IDLE   // the kneel pose is applied on top
        else -> MonkeyState.WAVE
    }

    fun draw(canvas: Canvas, x: Float, y: Float, progress: Float, density: Float) {
        val fade = ((1f - progress) * 3f).coerceIn(0f, 1f)
        val t = progress * 6.2f
        paint.strokeWidth = 1.6f * density
        paint.style = Paint.Style.FILL
        when (kind) {
            VisitKind.CRACK -> {
                val strike = (t * 3f).coerceAtMost(1f)
                val cx = x - 24 * density
                val cy = y - 63 * density
                for (branch in 0 until 8) {
                    val angle = branch * 0.79f
                    var px = cx
                    var py = cy
                    for (segment in 1..4) {
                        val r = density * (8 + segment * 13) * strike
                        val zig = angle + if (segment % 2 == 0) 0.24f else -0.15f
                        val nx = cx + cos(zig) * r
                        val ny = cy + sin(zig) * r
                        paint.color = Color.DKGRAY
                        paint.alpha = (180 * fade).toInt()
                        canvas.drawLine(px, py, nx, ny, paint)
                        paint.color = Color.WHITE
                        paint.alpha = (210 * fade).toInt()
                        canvas.drawLine(px + density, py, nx + density, ny, paint)
                        px = nx
                        py = ny
                    }
                }
            }
            VisitKind.PARTY, VisitKind.SPLASH, VisitKind.POWER, VisitKind.NUDGE, VisitKind.UNKNOWN -> {
                for (i in 0 until if (kind == VisitKind.NUDGE) 5 else 20) {
                    val phase = (t * (0.7f + i % 3 * 0.12f) + i * 0.09f) % 1f
                    val angle = i * 2.399f + t * 0.3f
                    val px = x + cos(angle) * (12 + phase * 104) * density
                    val py = y - (35 + sin(angle) * 55 * phase + (1 - phase) * 62) * density
                    paint.color = when (kind) {
                        VisitKind.SPLASH -> splashColor
                        VisitKind.POWER, VisitKind.UNKNOWN -> 0xFFFFD973.toInt()
                        VisitKind.NUDGE -> 0xFFE56966.toInt()
                        else -> confetti[i % confetti.size]
                    }
                    paint.alpha = ((1 - phase) * fade * 235).toInt()
                    val radius = (2.5f + i % 3) * density
                    if (kind == VisitKind.PARTY || kind == VisitKind.SPLASH && splashPattern == 2) {
                        canvas.save()
                        canvas.rotate(angle * 75, px, py)
                        canvas.drawRect(px - radius, py - radius, px + radius, py + radius * 0.7f, paint)
                        canvas.restore()
                    } else if (kind == VisitKind.SPLASH && splashPattern == 1) {
                        canvas.drawOval(px - radius, py - radius * 1.8f, px + radius, py + radius, paint)
                    } else {
                        canvas.drawCircle(px, py, radius, paint)
                    }
                }
            }
            VisitKind.HUG, VisitKind.KISS, VisitKind.SLEEP, VisitKind.DANCE -> {
                val glyph = when (kind) {
                    VisitKind.HUG -> "♡"
                    VisitKind.KISS -> "💋"
                    VisitKind.SLEEP -> "z"
                    else -> "♪"
                }
                for (i in 0..3) {
                    val phase = (t * 0.68f + i * 0.26f) % 1f
                    paint.color = if (kind == VisitKind.SLEEP) 0xFFB5A0FF.toInt() else 0xFFFF6888.toInt()
                    paint.alpha = ((1 - phase) * fade * 255).toInt()
                    paint.textSize = (21 + i * 3) * density
                    canvas.drawText(glyph, x + (sin(phase * 3 + i) * 36 - 12) * density,
                        y - (62 + phase * 72) * density, paint)
                }
            }
            else -> Unit
        }
    }
}
