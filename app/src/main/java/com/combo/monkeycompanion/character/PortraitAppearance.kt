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

    fun hairShade(pixels: List<Int>, highlight: Int?, skin: Int? = null): Int? {
        if (pixels.size < 16) return null
        val corrected = pixels.map { whiteBalance(it, highlight) }.sortedBy(::light)
        val neutralGrey = corrected.count { light(it) >= 105 && isNeutral(it, 24) }
        val midGrey = corrected.count { light(it) in 105..198 && isNeutral(it, 24) }
        val brightNeutral = corrected.count { light(it) >= 185 && isNeutral(it, 24) }
        val greyHair = neutralGrey > corrected.size * 0.50f ||
            (midGrey >= corrected.size * 0.35f && midGrey + brightNeutral >= corrected.size * 0.44f)
        if (greyHair) {
            val darkStrands = corrected.count { light(it) < 120 }
            // Salt-and-pepper or flash-lit grey hair stays grey unless almost all hair is genuinely white.
            if (darkStrands > corrected.size * 0.15f) return palette[3]
            val from = (corrected.size * 0.20f).roundToInt().coerceIn(0, corrected.lastIndex)
            val to = (corrected.size * 0.65f).roundToInt().coerceIn(from + 1, corrected.size)
            val representative = averageColor(corrected.subList(from, to))
            return closestHair(representative, lightNeutral = true, greyOnly = true)
        }
        // Sample the 30th–58th percentile (body of hair, skipping deep strand shadows that turn brown hair black
        // while still ignoring specular glare highlights at the top of the distribution).
        val from = (corrected.size * 0.30f).roundToInt().coerceIn(0, corrected.lastIndex)
        val to = (corrected.size * 0.58f).roundToInt().coerceIn(from + 1, corrected.size)
        val representative = averageColor(corrected.subList(from, to))
        // v10.95.1: white or grey hair under warm light is pale and only faintly tinted; blond is clearly yellow
        val chroma = maxOf(Color.red(representative), Color.green(representative), Color.blue(representative)) -
            minOf(Color.red(representative), Color.green(representative), Color.blue(representative))
        if (light(representative) >= 150 && chroma <= light(representative) * 0.26f) {
            return closestHair(representative, lightNeutral = true, greyOnly = true)
        }
        val picked = closestHair(representative, lightNeutral = false)
        return if (skin != null && warmthFromLight(representative, whiteBalance(skin, highlight))) palette[0] else picked
    }

    /**
     * v10.94: old prints, sunsets and warm room light tint everything orange, so black hair reads as brown.
     * Dark hair that is no warmer than the person's own skin in the same photo is black under a warm light;
     * real brown hair is clearly warmer (redder against blue) than the skin beside it.
     */
    internal fun warmthFromLight(hair: Int, skin: Int): Boolean {
        // Only for clearly warm-tinted photos (skin far redder than blue) and dark hair: on ordinary photos the
        // likeness test showed this turning light-brown hair black.
        if (light(hair) >= 72) return false
        val hairWarmth = Color.red(hair).toFloat() / Color.blue(hair).coerceAtLeast(8)
        val skinWarmth = Color.red(skin).toFloat() / Color.blue(skin).coerceAtLeast(8)
        return skinWarmth >= 1.85f && hairWarmth <= skinWarmth * 1.08f
    }

    fun naturalHair(pixel: Int, highlight: Int? = null): Int {
        val balanced = whiteBalance(pixel, highlight)
        val lightNeutral = light(balanced) >= 105 && isNeutral(balanced, 24)
        return closestHair(balanced, lightNeutral)
    }

    private fun averageColor(pixels: List<Int>): Int = Color.rgb(
        pixels.map(Color::red).average().roundToInt(),
        pixels.map(Color::green).average().roundToInt(),
        pixels.map(Color::blue).average().roundToInt(),
    )

    private fun isNeutral(pixel: Int, maxChroma: Int): Boolean {
        val r = Color.red(pixel)
        val g = Color.green(pixel)
        val b = Color.blue(pixel)
        return maxOf(r, g, b) - minOf(r, g, b) <= maxChroma
    }

    private fun whiteBalance(pixel: Int, highlight: Int?): Int {
        val level = highlight?.let(::light) ?: 1
        fun correct(channel: Int, neutral: Int?) =
            if (neutral == null) channel else (channel * (level.toFloat() / neutral.coerceAtLeast(1)).coerceIn(0.72f, 1.38f))
                .roundToInt().coerceIn(0, 255)
        return Color.rgb(correct(Color.red(pixel), highlight?.let(Color::red)),
            correct(Color.green(pixel), highlight?.let(Color::green)), correct(Color.blue(pixel), highlight?.let(Color::blue)))
    }

    private fun closestHair(pixel: Int, lightNeutral: Boolean, greyOnly: Boolean = false): Int {
        val r = Color.red(pixel)
        val g = Color.green(pixel)
        val b = Color.blue(pixel)
        val brightness = light(pixel)
        // Cool or green casts (e.g. fluorescent/blue studio light on black hair) are not brown pigments.
        val corrected = if (g > r + 5 || b > r + 5) Color.rgb(brightness, brightness, brightness) else pixel
        val cr = Color.red(corrected)
        val cg = Color.green(corrected)
        val cb = Color.blue(corrected)
        val chroma = maxOf(cr, cg, cb) - minOf(cr, cg, cb)
        // Sunlit, studio-lit, or cool-lit neutral black hair stays black instead of snapping to warm brown.
        if (!greyOnly && !lightNeutral && (
                (brightness <= 68 && chroma <= 18) ||
                    (brightness < 105 && chroma <= 14)
                )
        ) {
            return palette[0]
        }
        val candidates = when {
            greyOnly -> listOf(3, 4)
            lightNeutral -> palette.indices.toList()
            else -> palette.indices.filter { it !in 3..4 }
        }
        return candidates.minBy { index ->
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
        fun longestRun(slices: List<List<Int>>, maxStep: Int): Int {
            var runs = emptyMap<Int, Int>()
            var best = 0
            for (positions in slices) {
                runs = positions.associateWith { pos -> 1 + (pos - maxStep..pos + maxStep).maxOf { runs[it] ?: 0 } }
                best = maxOf(best, runs.values.maxOrNull() ?: 0)
            }
            return best
        }
        data class EyeEvidence(
            val cheek: Int = 0,
            val covered: Boolean = false,
            val darkCore: Boolean = false,
            val coversOutside: Boolean = false,
            val visibleEye: Boolean = false,
            val hasLensRim: Boolean = false,
            val strongLower: Boolean = false,
            val veryStrongLower: Boolean = false,
            val thinLower: Boolean = false,
            val topRim: Boolean = false,
            val strongSide: Boolean = false,
            val veryStrongSide: Boolean = false,
            val thinSide: Boolean = false,
        )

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
            val longestRim = longestRun(rimRows, maxStep = 3)

            // Track curved horizontal rims across columns (lower rim below the eyelid, or top rim below the brow).
            // Only look 0.115 eye-gaps away for genuinely dark thick plastic frames (not soft smiling cheek creases).
            fun horizontalRimRun(rows: IntRange, darkCeiling: Float, minDrop: Float, contrastFraction: Float): Int {
                val threshold = maxOf(minDrop, cheek * contrastFraction)
                val columns = (-6..6).map { column ->
                    val u = x + column * 0.040f
                    rows.filter { row ->
                        val v = row * 0.025f
                        val here = brightness(u, v)
                        if (here >= cheek * darkCeiling) return@filter false
                        val thickDark = here < cheek * 0.60f
                        val above = if (thickDark) {
                            maxOf(brightness(u, v - 0.055f), brightness(u, v - 0.085f), brightness(u, v - 0.115f))
                        } else {
                            maxOf(brightness(u, v - 0.055f), brightness(u, v - 0.080f))
                        }
                        val below = if (thickDark) {
                            maxOf(brightness(u, v + 0.055f), brightness(u, v + 0.085f), brightness(u, v + 0.115f))
                        } else {
                            maxOf(brightness(u, v + 0.055f), brightness(u, v + 0.080f))
                        }
                        minOf(above, below) - here >= threshold
                    }
                }
                return longestRun(columns, maxStep = 2)
            }
            // Track vertical or gently curved side rims on inner or outer lens edges.
            fun sideRimRun(darkCeiling: Float, minDrop: Float, contrastFraction: Float): Int {
                val threshold = maxOf(minDrop, cheek * contrastFraction)
                return listOf(-1, 1).maxOf { edge ->
                    val maxColumn = if (edge == side) 14 else 11
                    var runs = emptyMap<Int, Int>()
                    var best = 0
                    for (row in -4..5) {
                        val v = row * 0.040f
                        val nextRuns = mutableMapOf<Int, Int>()
                        for (column in 6..maxColumn) {
                            val u = x + edge * column * 0.030f
                            val here = brightness(u, v)
                            if (here >= cheek * darkCeiling) continue
                            val thickDark = here < cheek * 0.60f
                            val inset = if (thickDark) {
                                maxOf(brightness(u - edge * 0.055f, v), brightness(u - edge * 0.085f, v), brightness(u - edge * 0.120f, v))
                            } else {
                                maxOf(brightness(u - edge * 0.055f, v), brightness(u - edge * 0.085f, v))
                            }
                            val outside = if (thickDark) {
                                maxOf(brightness(u + edge * 0.055f, v), brightness(u + edge * 0.085f, v), brightness(u + edge * 0.120f, v))
                            } else {
                                maxOf(brightness(u + edge * 0.055f, v), brightness(u + edge * 0.085f, v))
                            }
                            val prev = (column - 1..column + 1).maxOf { runs[it] ?: 0 }
                            if (minOf(inset, outside) - here >= threshold) {
                                val length = prev + 1
                                nextRuns[column] = length
                                best = maxOf(best, length)
                            } else if (row in -1..1 && prev > 0 && outside - here >= threshold) {
                                // At eye level the dark eyeball/lashes sit just inside the rim; carry the track across.
                                nextRuns[column] = prev
                            }
                        }
                        runs = nextRuns
                    }
                    best
                }
            }
            val topStart = ((browLine + 0.01f) / 0.025f).roundToInt().coerceIn(-12, -7)
            val strongLowerRun = horizontalRimRun(7..18, 0.78f, 13f, 0.11f)
            val strongLower = strongLowerRun >= 6
            val veryStrongLower = strongLowerRun >= 7
            val thinLower = strongLower || horizontalRimRun(7..18, 0.89f, 10f, 0.075f) >= 6
            val topRim = horizontalRimRun(topStart..-7, 0.72f, 16f, 0.14f) >= 8
            val strongSideRun = sideRimRun(0.78f, 13f, 0.11f)
            val strongSide = strongSideRun >= 4
            val veryStrongSide = strongSideRun >= 5
            val thinSide = strongSide || sideRimRun(0.89f, 10f, 0.075f) >= 4
            return EyeEvidence(
                cheek = cheek,
                covered = core && coversOutside && coversBrow && !visibleEye && longestRim >= 5,
                darkCore = core,
                coversOutside = coversOutside,
                visibleEye = visibleEye,
                hasLensRim = longestRim >= 5,
                strongLower = strongLower,
                veryStrongLower = veryStrongLower,
                thinLower = thinLower,
                topRim = topRim,
                strongSide = strongSide,
                veryStrongSide = veryStrongSide,
                thinSide = thinSide,
            )
        }
        val left = sideEvidence(-1, features?.eyeL, features?.browL)
        val right = sideEvidence(1, features?.eyeR, features?.browR)
        val avgCheek = (left.cheek + right.cheek) / 2
        // Horizontal frame bridge crossing the nose between the eyes (including high-set plastic & thin wire bridges).
        val bridgeRun = if (avgCheek >= 36) {
            val threshold = maxOf(10f, avgCheek * 0.075f)
            val columns = (-3..3).map { column ->
                val u = column * 0.040f
                (-6..3).filter { row ->
                    val v = row * 0.025f
                    val here = brightness(u, v)
                    val above = maxOf(brightness(u, v - 0.055f), brightness(u, v - 0.085f), brightness(u, v - 0.115f))
                    val below = maxOf(brightness(u, v + 0.055f), brightness(u, v + 0.085f), brightness(u, v + 0.115f))
                    // Above eye level (row < -4), require a genuinely dark bridge so soft brow shadows never trigger.
                    val ceiling = if (row < -4) 0.70f else 0.88f
                    val needDrop = if (row < -4) maxOf(18f, avgCheek * 0.18f) else threshold
                    here < avgCheek * ceiling && minOf(above, below) - here >= needDrop
                }
            }
            longestRun(columns, maxStep = 1)
        } else 0
        val bridge = bridgeRun >= 5
        val partialBridge = bridgeRun >= 4
        val aviatorSunglasses = bridge && left.darkCore && right.darkCore &&
            left.coversOutside && right.coversOutside &&
            left.hasLensRim && right.hasLensRim && !left.visibleEye && !right.visibleEye
        val topOrBridge = bridge || (left.topRim && right.topRim) ||
            (partialBridge && left.veryStrongLower && right.veryStrongLower && left.veryStrongSide && right.veryStrongSide)
        val strongBoth = topOrBridge && left.strongLower && right.strongLower && left.strongSide && right.strongSide
        val strongLowerPair = left.strongLower && right.strongLower &&
            (left.strongSide || right.strongSide) && bridge
        // Require a confirmed nose bridge for uneven/thin frames so deep eye sockets without glasses never hallucinate frames.
        val unevenPair = bridge && (
            (left.strongLower && left.strongSide && right.thinLower && right.thinSide) ||
            (right.strongLower && right.strongSide && left.thinLower && left.thinSide)
        )
        val bridgedPair = bridge && (
            (left.thinLower && right.thinLower && (left.thinSide || right.thinSide)) ||
            (left.thinSide && right.thinSide) ||
            (left.strongSide && right.strongSide)
        )
        return when {
            (left.covered && right.covered) || aviatorSunglasses -> PhotoEyewear.SUNGLASSES
            left.darkCore && right.darkCore && !left.visibleEye && !right.visibleEye -> PhotoEyewear.NONE
            strongBoth || strongLowerPair || unevenPair || bridgedPair -> PhotoEyewear.GLASSES
            else -> PhotoEyewear.NONE
        }
    }

    private fun light(pixel: Int) = (Color.red(pixel) * 3 + Color.green(pixel) * 4 + Color.blue(pixel)) / 8
}
