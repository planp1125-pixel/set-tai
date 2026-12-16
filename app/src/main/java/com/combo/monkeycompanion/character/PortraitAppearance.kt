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

    fun hairShade(pixels: List<Int>, highlight: Int?): Int? {
        if (pixels.size < 40) return null
        val corrected = pixels.map { whiteBalance(it, highlight) }.sortedBy(::light)
        val dark = corrected.take((corrected.size * 0.40f).roundToInt())
        val representative = Color.rgb(dark.map(Color::red).average().roundToInt(),
            dark.map(Color::green).average().roundToInt(), dark.map(Color::blue).average().roundToInt())
        val lightNeutral = corrected.count { pixel ->
            val r = Color.red(pixel)
            val g = Color.green(pixel)
            val b = Color.blue(pixel)
            light(pixel) >= 118 && maxOf(r, g, b) - minOf(r, g, b) <= 24
        } > corrected.size / 2
        return closestHair(representative, lightNeutral)
    }

    fun naturalHair(pixel: Int, highlight: Int? = null): Int = closestHair(whiteBalance(pixel, highlight), false)

    private fun whiteBalance(pixel: Int, highlight: Int?): Int {
        val level = highlight?.let(::light) ?: 1
        fun correct(channel: Int, neutral: Int?) =
            if (neutral == null) channel else (channel * (level.toFloat() / neutral.coerceAtLeast(1)).coerceIn(0.72f, 1.38f))
                .roundToInt().coerceIn(0, 255)
        return Color.rgb(correct(Color.red(pixel), highlight?.let(Color::red)),
            correct(Color.green(pixel), highlight?.let(Color::green)), correct(Color.blue(pixel), highlight?.let(Color::blue)))
    }

    private fun closestHair(pixel: Int, lightNeutral: Boolean): Int {
        val r = Color.red(pixel)
        val g = Color.green(pixel)
        val b = Color.blue(pixel)
        val brightness = light(pixel)
        // Cool or green casts are not pigments in the automatic hair palette.
        val corrected = if (g > r + 5 || b > r + 5) Color.rgb(brightness, brightness, brightness) else pixel
        return palette.indices.filter { lightNeutral || it !in 3..4 }.minBy { index ->
            val shade = palette[index]
            val dr = Color.red(shade) - Color.red(corrected)
            val dg = Color.green(shade) - Color.green(corrected)
            val db = Color.blue(shade) - Color.blue(corrected)
            3 * dr * dr + 4 * dg * dg + db * db
        }.let(palette::get)
    }

    fun eyewear(bitmap: Bitmap, units: FaceUnits, features: LookShapes? = null): PhotoEyewear {
        fun brightness(u: Float, v: Float): Int {
            val (x, y) = units.pixel(u, v)
            return light(bitmap.getPixel(x.roundToInt().coerceIn(0, bitmap.width - 1),
                y.roundToInt().coerceIn(0, bitmap.height - 1)))
        }
        data class EyeEvidence(val covered: Boolean = false, val darkCore: Boolean = false, val frame: Boolean = false)

        fun sideEvidence(side: Int, eye: ShapePath?, brow: ShapePath?): EyeEvidence {
            val cheek = (-2..2).flatMap { x -> (0..3).map { y -> brightness(side * (0.57f + x * 0.035f), 0.34f + 0.03f * y) } }
                .sorted()[12]
            if (cheek < 36) return EyeEvidence()
            val eyeX = eye?.points?.filterIndexed { i, _ -> i % 2 == 0 }
            val x = eyeX?.let { (it.min() + it.max()) * 0.5f } ?: (side * 0.50f)
            val halfWidth = eyeX?.let { ((it.max() - it.min()) / 2f).coerceIn(0.15f, 0.32f) } ?: 0.21f
            val browLine = brow?.points?.filterIndexed { i, _ -> i % 2 == 1 }?.max()?.coerceIn(-0.43f, -0.23f) ?: -0.29f
            fun darkFraction(v: Float): Float = (-4..4).count { i ->
                brightness(x + i * halfWidth * 0.26f, v) < cheek * 0.69f
            } / 9f
            val core = listOf(-0.14f, -0.08f, 0.07f, 0.14f).all { darkFraction(it) >= 0.67f }
            val pastCorner = x + side * (halfWidth + 0.075f)
            val coversOutside = listOf(-0.11f, -0.03f, 0.05f).all { brightness(pastCorner, it) < cheek * 0.72f }
            val coversBrow = darkFraction(browLine) >= 0.67f && darkFraction(browLine + 0.055f) >= 0.67f

            val visibleEye = (-2..2).any { y ->
                val aperture = (-6..6).map { i -> brightness(x + i * halfWidth / 6f, y * 0.032f) }
                val whiteStrip = aperture.any { it >= cheek * 0.91f } ||
                    aperture.zipWithNext().any { (a, b) -> minOf(a, b) >= cheek * 0.78f }
                val iris = aperture.subList(4, 9).min()
                val bothSides = minOf(aperture.take(4).max(), aperture.takeLast(4).max())
                val irisEdge = bothSides - iris >= maxOf(15f, cheek * 0.15f)
                whiteStrip || irisEdge
            }

            // Lens boundaries form a continuous, sharp light step beneath the eye.
            // A broad shadow can pass the coverage checks but has no such rim.
            val rimRows = (-4..4).map { column ->
                val u = x + column * halfWidth * 0.20f
                (5..15).filter { row ->
                    val v = row * 0.025f
                    val inner = brightness(u, v - 0.025f)
                    val outer = brightness(u, v + 0.025f)
                    inner < cheek * 0.69f && outer >= cheek * 0.74f &&
                        outer - inner >= maxOf(18f, cheek * 0.18f)
                }
            }
            var runs = emptyMap<Int, Int>()
            var longestRim = 0
            for (rows in rimRows) {
                runs = rows.associateWith { row -> 1 + (row - 3..row + 3).maxOf { runs[it] ?: 0 } }
                longestRim = maxOf(longestRim, runs.values.maxOrNull() ?: 0)
            }

            val lowerRim = (4..10).any { row ->
                val v = row * 0.032f
                (-5..5).count { i ->
                    val u = x + i * 0.042f
                    val here = brightness(u, v)
                    val adjacent = minOf(brightness(u, v - 0.075f), brightness(u, v + 0.075f))
                    here < cheek * 0.69f && adjacent - here >= maxOf(14f, cheek * 0.13f)
                } >= 6
            }
            val sideRim = listOf(-1, 1).any { edge ->
                (6..10).any { column ->
                    val u = x + edge * column * 0.032f
                    (0..6).count { row ->
                        val v = (row - 3) * 0.045f
                        val here = brightness(u, v)
                        val adjacent = minOf(brightness(u - edge * 0.068f, v), brightness(u + edge * 0.068f, v))
                        here < cheek * 0.72f && adjacent - here >= maxOf(14f, cheek * 0.13f)
                    } >= 4
                }
            }
            return EyeEvidence(core && coversOutside && coversBrow && !visibleEye && longestRim >= 5, core, lowerRim && sideRim)
        }
        val left = sideEvidence(-1, features?.eyeL, features?.browL)
        val right = sideEvidence(1, features?.eyeR, features?.browR)
        return when {
            left.covered && right.covered -> PhotoEyewear.SUNGLASSES
            left.darkCore || right.darkCore -> PhotoEyewear.NONE
            left.frame && right.frame -> PhotoEyewear.GLASSES
            else -> PhotoEyewear.NONE
        }
    }

    private fun light(pixel: Int) = (Color.red(pixel) * 3 + Color.green(pixel) * 4 + Color.blue(pixel)) / 8
}
