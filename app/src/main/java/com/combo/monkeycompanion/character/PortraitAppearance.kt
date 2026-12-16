package com.combo.monkeycompanion.character

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.roundToInt

internal enum class PhotoEyewear { NONE, GLASSES, SUNGLASSES }

internal object PortraitAppearance {
    private val palette = listOf(
        Color.rgb(27, 22, 20),    // black
        Color.rgb(63, 44, 35),    // dark brown
        Color.rgb(111, 74, 50),   // brown
        Color.rgb(142, 140, 136), // grey
        Color.rgb(221, 217, 207), // white
        Color.rgb(194, 155, 91),  // blonde
        Color.rgb(133, 66, 42),   // auburn
    )

    fun neutralHighlight(bitmap: Bitmap, parts: PersonParts?): Int? {
        val candidates = mutableListOf<Int>()
        val stride = (maxOf(bitmap.width, bitmap.height) / 60).coerceAtLeast(1)
        for (y in 0 until bitmap.height step stride) {
            for (x in 0 until bitmap.width step stride) {
                val part = parts?.at(x.toFloat(), y.toFloat())
                if (part != null && part != PersonParts.BACKGROUND && part != PersonParts.CLOTHES) continue
                val pixel = bitmap.getPixel(x, y)
                val r = Color.red(pixel)
                val g = Color.green(pixel)
                val b = Color.blue(pixel)
                val peak = maxOf(r, g, b)
                if (peak in 155..252 && minOf(r, g, b) >= peak * 0.72f) candidates += pixel
            }
        }
        if (candidates.size < 24) return null
        val bright = candidates.sortedByDescending(::light).take(candidates.size / 3)
        return Color.rgb(bright.map(Color::red).average().roundToInt(),
            bright.map(Color::green).average().roundToInt(), bright.map(Color::blue).average().roundToInt())
    }

    fun naturalHair(pixel: Int, highlight: Int? = null): Int {
        val level = highlight?.let(::light) ?: 1
        fun correct(channel: Int, neutral: Int?) =
            if (neutral == null) channel else (channel * (level.toFloat() / neutral.coerceAtLeast(1)).coerceIn(0.72f, 1.38f))
                .roundToInt().coerceIn(0, 255)
        val r = correct(Color.red(pixel), highlight?.let(Color::red))
        val g = correct(Color.green(pixel), highlight?.let(Color::green))
        val b = correct(Color.blue(pixel), highlight?.let(Color::blue))
        val brightness = light(Color.rgb(r, g, b))
        // Cool or green casts are not pigments in the automatic hair palette.
        val corrected = if (g > r + 5 || b > r + 5) Color.rgb(brightness, brightness, brightness)
            else Color.rgb(r, g, b)
        return palette.minBy { shade ->
            val dr = Color.red(shade) - Color.red(corrected)
            val dg = Color.green(shade) - Color.green(corrected)
            val db = Color.blue(shade) - Color.blue(corrected)
            3 * dr * dr + 4 * dg * dg + db * db
        }
    }

    fun eyewear(bitmap: Bitmap, units: FaceUnits): PhotoEyewear {
        fun brightness(u: Float, v: Float): Int {
            val (x, y) = units.pixel(u, v)
            return light(bitmap.getPixel(x.roundToInt().coerceIn(0, bitmap.width - 1),
                y.roundToInt().coerceIn(0, bitmap.height - 1)))
        }
        data class EyeEvidence(val darkLens: Boolean = false, val frame: Boolean = false, val thinRim: Int = 0)

        fun sideEvidence(side: Int): EyeEvidence {
            val cheek = (-2..2).flatMap { x -> (0..3).map { y -> brightness(side * (0.57f + x * 0.035f), 0.34f + 0.03f * y) } }
                .sorted()[12]
            if (cheek < 36) return EyeEvidence()
            fun darkFraction(v: Float): Float = (-4..4).count { i ->
                brightness(side * 0.50f + i * 0.048f, v) < cheek * 0.63f
            } / 9f
            val lens = listOf(-0.15f, -0.10f, 0.09f, 0.15f).all { darkFraction(it) >= 0.65f }

            val lowerRim = (4..10).any { row ->
                val v = row * 0.032f
                (-5..5).count { i ->
                    val u = side * 0.50f + i * 0.042f
                    val here = brightness(u, v)
                    val above = brightness(u, v - 0.075f)
                    val below = brightness(u, v + 0.075f)
                    here < cheek * 0.69f && minOf(above, below) - here >= maxOf(14f, cheek * 0.13f)
                } >= 6
            }
            val sideRim = listOf(-1, 1).any { edge ->
                (6..10).any { column ->
                    val u = side * 0.50f + edge * column * 0.032f
                    (0..6).count { row ->
                        val v = (row - 3) * 0.045f
                        val here = brightness(u, v)
                        val inset = brightness(u - edge * 0.068f, v)
                        val outside = brightness(u + edge * 0.068f, v)
                        here < cheek * 0.72f && minOf(inset, outside) - here >= maxOf(14f, cheek * 0.13f)
                    } >= 4
                }
            }
            // Thin metal frames can be bright. Look for a longer dark valley below the eyelid
            // with bright pixels on both sides of it, independently from the side rims.
            val thinRim = (8..12).maxOf { row ->
                val v = row * 0.025f
                (-8..8).count { i ->
                    val u = side * 0.50f + i * 0.035f
                    val here = brightness(u, v)
                    val adjacent = minOf(brightness(u, v - 0.075f), brightness(u, v + 0.075f))
                    here < cheek && adjacent - here >= maxOf(9f, cheek * 0.055f)
                }
            }
            return EyeEvidence(lens, lowerRim && sideRim, thinRim)
        }
        val left = sideEvidence(-1)
        val right = sideEvidence(1)
        val thinPair = maxOf(left.thinRim, right.thinRim) >= 8 && minOf(left.thinRim, right.thinRim) >= 2
        return when {
            left.darkLens && right.darkLens -> PhotoEyewear.SUNGLASSES
            (left.frame && right.frame) || thinPair -> PhotoEyewear.GLASSES
            else -> PhotoEyewear.NONE
        }
    }

    private fun light(pixel: Int) = (Color.red(pixel) * 3 + Color.green(pixel) * 4 + Color.blue(pixel)) / 8
}
