package com.combo.monkeycompanion.character

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.hypot

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PortraitAppearanceTest {
    @Test
    fun distinguishesFramesDarkLensesAndShadedBareEyes() {
        val units = FaceUnits(44f to 40f, 84f to 40f)
        for (kind in PhotoEyewear.entries) {
            val colors = IntArray(128 * 100) { i ->
                val x = i % 128
                val y = i / 128
                val dx = minOf(abs(x - 44), abs(x - 84))
                val dy = abs(y - 40)
                val eye = dx <= 7 && dy <= 2
                val lens = dx <= 13 && y in 26..52
                val frame = dx <= 11 && dy <= 10 && (dx >= 9 || dy >= 8)
                val value = when {
                    eye || (lens && kind == PhotoEyewear.SUNGLASSES) -> 40
                    frame && kind == PhotoEyewear.GLASSES -> 45
                    dy <= 6 && dx <= 8 -> 125
                    else -> 179
                }
                Color.rgb(value, value, value)
            }
            val bitmap = Bitmap.createBitmap(colors, 128, 100, Bitmap.Config.ARGB_8888)
            assertEquals(kind, PortraitAppearance.eyewear(bitmap, units))
        }
    }

    @Test
    fun sunglassesRequireBothBrowsOuterCornersAndNoVisibleEye() {
        val units = FaceUnits(44f to 40f, 84f to 40f)
        for (missing in listOf("left lens", "brows", "corners", "visible eyes", "iris detail", "shadow", "smooth shadow")) {
            val colors = IntArray(128 * 100) { i ->
                val x = i % 128
                val y = i / 128
                val dx = minOf(abs(x - 44), abs(x - 84))
                val lens = when (missing) {
                    "left lens" -> x > 64 && dx <= 13 && y in 26..52
                    "brows" -> dx <= 13 && y in 33..52
                    "corners" -> dx <= 8 && y in 26..52
                    "visible eyes" -> dx <= 13 && y in 26..52 && !(dx in 3..7 && y in 38..42)
                    "iris detail" -> dx <= 13 && y in 26..52
                    else -> dx <= 9 && y in 33..47
                }
                val value = when {
                    missing == "smooth shadow" -> {
                        val distance = maxOf(abs(y - 38) - 12, dx - 13).coerceIn(0, 15)
                        53 + distance * 8
                    }
                    missing == "iris detail" && y in 38..42 && dx in 4..7 -> 92
                    lens -> 45
                    else -> 179
                }
                Color.rgb(value, value, value)
            }
            val bitmap = Bitmap.createBitmap(colors, 128, 100, Bitmap.Config.ARGB_8888)
            assertEquals(missing, PhotoEyewear.NONE, PortraitAppearance.eyewear(bitmap, units))
        }
    }

    @Test
    fun correctsCoolTintAndKeepsNaturalAndManuallyChosenColoursOnReload() {
        val blueCast = Color.rgb(25, 34, 46)
        val blueWhite = Color.rgb(169, 196, 228)
        assertEquals(Color.rgb(27, 22, 20), PortraitAppearance.naturalHair(blueCast, blueWhite))
        val teal = PortraitAppearance.naturalHair(Color.rgb(27, 115, 136))
        assertTrue(Color.red(teal) >= Color.blue(teal) && Color.red(teal) >= Color.green(teal))
        for (color in listOf(Color.rgb(142, 140, 136), Color.rgb(221, 217, 207),
            Color.rgb(194, 155, 91), Color.rgb(10, 80, 220))) {
            val spec = CustomCompanionSpec(hairColor = color, glasses = true, darkLenses = true)
            assertEquals(color, CustomCompanionSpec.fromJson(spec.toJson())?.hairColor)
            assertEquals(true, CustomCompanionSpec.fromJson(spec.toJson())?.darkLenses)
        }
    }

    @Test
    fun hairShineDoesNotMakeDarkHairGreyAndLightPigmentStaysColoured() {
        val black = Color.rgb(27, 22, 20)
        val grey = Color.rgb(142, 140, 136)
        val white = Color.rgb(221, 217, 207)
        val blonde = Color.rgb(194, 155, 91)
        assertEquals(black, PortraitAppearance.hairShade(List(62) { black } + List(38) { white }, null))
        assertEquals(grey, PortraitAppearance.hairShade(List(88) { grey } + List(12) { white }, null))
        assertEquals(white, PortraitAppearance.hairShade(List(70) { white } + List(30) { Color.rgb(254, 254, 254) }, null))
        assertEquals(blonde, PortraitAppearance.hairShade(List(90) { blonde } + List(10) { white }, null))
    }

    @Test
    fun detectsRoundAndThinBridgedGlassesWithoutTriggeringOnEyeBagsOrBrows() {
        val units = FaceUnits(44f to 40f, 84f to 40f)
        fun render(pixel: (Int, Int) -> Int): Bitmap = Bitmap.createBitmap(
            IntArray(128 * 100) { i ->
                val v = pixel(i % 128, i / 128)
                Color.rgb(v, v, v)
            },
            128, 100, Bitmap.Config.ARGB_8888,
        )
        val roundDark = render { x, y ->
            val r = minOf(hypot((x - 44).toFloat(), (y - 40).toFloat()), hypot((x - 84).toFloat(), (y - 40).toFloat()))
            if (r in 10.2f..12.2f) 50 else 179
        }
        val thinWire = render { x, y ->
            val r = minOf(hypot((x - 44).toFloat(), (y - 40).toFloat()), hypot((x - 84).toFloat(), (y - 40).toFloat()))
            val bridge = y in 39..40 && x in 55..73
            if (r in 10.5f..11.7f || bridge) 148 else 179
        }
        val bareBagsAndBrows = render { x, y ->
            val dx = minOf(abs(x - 44), abs(x - 84))
            val dy = abs(y - 40)
            when {
                dx <= 6 && dy <= 2 -> 40
                x in 32..96 && y in 27..30 -> 40
                dx <= 9 && y in 47..48 -> 140
                else -> 179
            }
        }
        val womanWithDarkGlasses = render { x, y ->
            val dx = minOf(abs(x - 44), abs(x - 84))
            val dy = abs(y - 40)
            val eye = dx <= 6 && dy <= 2
            val rim = (dx in 9..11 && y in 31..50) || (dx <= 11 && (y in 31..33 || y in 48..50))
            val bridge = y in 38..40 && x in 55..73
            when {
                eye -> 40
                rim || bridge -> 45
                else -> 179
            }
        }
        val manWithEyeBagsAndBrowShadow = render { x, y ->
            val dx = minOf(abs(x - 44), abs(x - 84))
            val dy = abs(y - 40)
            when {
                dx <= 6 && dy <= 2 -> 40
                (x in 30..56 || x in 72..98) && y in 27..30 -> 45
                x in 56..72 && y in 33..35 -> 130
                dx <= 9 && y in 45..48 -> 135
                else -> 179
            }
        }
        val womanWithOneSideOccludedGlasses = render { x, y ->
            val dx = minOf(abs(x - 44), abs(x - 84))
            val dy = abs(y - 40)
            val eye = dx <= 6 && dy <= 2
            val leftOuterRim = x in 33..35 && y in 31..50
            val topAndBottomRims = dx <= 11 && (y in 31..33 || y in 48..50)
            val bridge = y in 38..40 && x in 55..73
            when {
                eye -> 40
                leftOuterRim || topAndBottomRims || bridge -> 48
                else -> 179
            }
        }
        val childWithDoubleEyelids = render { x, y ->
            val dx = minOf(abs(x - 44), abs(x - 84))
            val dy = abs(y - 40)
            when {
                dx <= 7 && dy <= 3 -> 40
                dx <= 9 && (y == 34 || y == 46) -> 95
                else -> 179
            }
        }
        val thickHighBridgeFrames = render { x, y ->
            val dx = minOf(abs(x - 44), abs(x - 84))
            val dy = abs(y - 40)
            val eye = dx <= 6 && dy <= 2
            val rim = (dx in 9..13 && y in 30..51) || (dx <= 13 && (y in 30..34 || y in 47..51))
            val highBridge = y in 33..36 && x in 55..73
            when {
                eye -> 40
                rim || highBridge -> 38
                else -> 179
            }
        }
        val aviatorSunglassesBelowBrows = render { x, y ->
            val dx = minOf(abs(x - 44), abs(x - 84))
            val lens = dx <= 13 && y in 33..52
            val bridge = y in 38..40 && x in 55..73
            when {
                lens || bridge -> 42
                else -> 179
            }
        }
        val boyWithLowerEyelidCreasesAndCornerShadows = render { x, y ->
            val dx = minOf(abs(x - 44), abs(x - 84))
            val dy = abs(y - 40)
            when {
                dx <= 6 && dy <= 2 -> 40
                dx <= 10 && y in 47..49 -> 80
                dx in 10..11 && y in 36..48 -> 80
                else -> 179
            }
        }
        assertEquals(PhotoEyewear.GLASSES, PortraitAppearance.eyewear(roundDark, units))
        assertEquals(PhotoEyewear.GLASSES, PortraitAppearance.eyewear(thinWire, units))
        assertEquals(PhotoEyewear.GLASSES, PortraitAppearance.eyewear(womanWithDarkGlasses, units))
        assertEquals(PhotoEyewear.GLASSES, PortraitAppearance.eyewear(womanWithOneSideOccludedGlasses, units))
        assertEquals(PhotoEyewear.GLASSES, PortraitAppearance.eyewear(thickHighBridgeFrames, units))
        assertEquals(PhotoEyewear.SUNGLASSES, PortraitAppearance.eyewear(aviatorSunglassesBelowBrows, units))
        assertEquals(PhotoEyewear.NONE, PortraitAppearance.eyewear(bareBagsAndBrows, units))
        assertEquals(PhotoEyewear.NONE, PortraitAppearance.eyewear(manWithEyeBagsAndBrowShadow, units))
        assertEquals(PhotoEyewear.NONE, PortraitAppearance.eyewear(childWithDoubleEyelids, units))
        assertEquals(PhotoEyewear.NONE, PortraitAppearance.eyewear(boyWithLowerEyelidCreasesAndCornerShadows, units))
    }

    @Test
    fun detectsShadedGreySaltAndPepperAndNaturalGreyHair() {
        val black = Color.rgb(27, 22, 20)
        val darkBrown = Color.rgb(63, 44, 35)
        val grey = Color.rgb(142, 140, 136)
        val white = Color.rgb(221, 217, 207)
        val shadedGrey = List(40) { Color.rgb(72, 71, 70) } + List(60) { Color.rgb(112, 110, 108) }
        val saltAndPepper = List(55) { black } + List(45) { Color.rgb(146, 144, 140) }
        val flashLitGrey = List(25) { Color.rgb(82, 80, 78) } + List(40) { Color.rgb(156, 154, 150) } + List(35) { Color.rgb(230, 228, 224) }
        val thinDarkWithGlare = List(62) { Color.rgb(42, 38, 36) } + List(28) { Color.rgb(100, 98, 95) } + List(10) { Color.rgb(190, 188, 185) }
        val sunlitBlack = List(60) { Color.rgb(44, 42, 40) } + List(40) { Color.rgb(92, 86, 80) }
        val studioLitBlack = List(100) { Color.rgb(82, 79, 76) }
        val coolStudioBlack = List(100) { Color.rgb(62, 78, 84) }
        assertEquals(grey, PortraitAppearance.hairShade(shadedGrey, null))
        assertEquals(grey, PortraitAppearance.hairShade(saltAndPepper, null))
        assertEquals(grey, PortraitAppearance.hairShade(flashLitGrey, null))
        assertEquals(black, PortraitAppearance.hairShade(thinDarkWithGlare, null))
        assertEquals(black, PortraitAppearance.hairShade(sunlitBlack, null))
        assertEquals(black, PortraitAppearance.hairShade(studioLitBlack, null))
        assertEquals(black, PortraitAppearance.hairShade(coolStudioBlack, null))
        assertEquals(darkBrown, PortraitAppearance.hairShade(List(100) { darkBrown }, null))
        assertEquals(grey, PortraitAppearance.naturalHair(Color.rgb(130, 128, 125)))
        assertEquals(white, PortraitAppearance.naturalHair(Color.rgb(218, 215, 208)))
        // Medium brown hair with 25% deep strand shadows must stay brown, not clamp to black.
        val mediumBrownWithShadows = List(25) { Color.rgb(34, 24, 20) } +
            List(60) { Color.rgb(112, 76, 48) } +
            List(15) { Color.rgb(160, 124, 92) }
        val pickedBrown = PortraitAppearance.hairShade(mediumBrownWithShadows, null)
        assertTrue("medium brown hair must not turn jet black ($pickedBrown)", pickedBrown != black)
    }

    @Test
    fun deepEyeSocketsWithoutBridgeDoNotTriggerGlassesWhileBridgedRimlessDoes() {
        val units = FaceUnits(44f to 40f, 84f to 40f)
        fun render(pixel: (Int, Int) -> Int): Bitmap = Bitmap.createBitmap(
            IntArray(128 * 100) { i ->
                val v = pixel(i % 128, i / 128)
                Color.rgb(v, v, v)
            },
            128, 100, Bitmap.Config.ARGB_8888,
        )
        // Deep uneven eye-socket shadows + dark brows with NO nose bridge.
        val deepSocketsNoBridge = render { x, y ->
            val dx = minOf(abs(x - 44), abs(x - 84))
            val dy = abs(y - 40)
            val eye = dx <= 6 && dy <= 2
            val brow = (x in 30..56 || x in 72..98) && y in 27..30
            val leftSocket = x in 32..56 && y in 48..50 || (x in 32..34 && y in 34..50)
            val rightFaint = x in 72..96 && y in 48..49 || (x in 94..95 && y in 36..49)
            when {
                eye || brow -> 40
                leftSocket -> 110
                rightFaint -> 148
                else -> 179
            }
        }
        // Thin rimless frames: metallic nose bridge + subtle outer temple hinges on both sides.
        val bridgedRimless = render { x, y ->
            val dx = minOf(abs(x - 44), abs(x - 84))
            val dy = abs(y - 40)
            val eye = dx <= 6 && dy <= 2
            val bridge = y in 38..39 && x in 55..73
            val hinges = (x in 32..33 || x in 95..96) && y in 35..46
            when {
                eye -> 40
                bridge || hinges -> 145
                else -> 179
            }
        }
        assertEquals(PhotoEyewear.NONE, PortraitAppearance.eyewear(deepSocketsNoBridge, units))
        assertEquals(PhotoEyewear.GLASSES, PortraitAppearance.eyewear(bridgedRimless, units))
    }

    @Test
    fun smilesMoreWhenTheClassifierFindsASmile() {
        assertTrue(photoRestingSmile(0.93f, -0.3f) > photoRestingSmile(0.04f, 0.85f))
        assertEquals(0.25f, photoRestingSmile(null, -0.3f), 0.001f)
    }

    @Test
    fun onlyAppliesTheBodyChoiceWhenExplicitlySelected() {
        val beard = ShapePath(listOf(-0.4f, 0.9f, 0.4f, 0.9f, 0f, 1.4f))
        val spec = CustomCompanionSpec(
            gender = CompanionGender.FEMALE,
            facialHair = FacialHairStyle.SHORT_BOXED_BEARD,
            hairColor = Color.rgb(194, 155, 91),
            lookShapes = LookShapes(beard = listOf(beard), beardTraced = true),
        )
        val man = applyConfirmedPhotoChoice(spec, CompanionGender.MALE)
        val girl = applyConfirmedPhotoChoice(spec, CompanionGender.GIRL_CHILD)
        assertEquals(CompanionGender.MALE, man.gender)
        assertEquals(listOf(beard), man.lookShapes?.beard)
        assertEquals(CompanionGender.GIRL_CHILD, girl.gender)
        assertEquals(AgeGroup.CHILD_KUTTY, girl.ageGroup)
        assertEquals(FacialHairStyle.NONE, girl.facialHair)
        assertTrue(checkNotNull(girl.lookShapes).beard.isEmpty())
        assertEquals(spec.hairColor, girl.hairColor)
        assertEquals(spec.faceMesh, girl.faceMesh)
        val manFromGuessedFemaleHair = applyConfirmedPhotoChoice(
            spec.copy(hairStyle = HairStyle.TWO_BRAIDS_JASMINE),
            CompanionGender.MALE,
        )
        assertTrue("selecting Man must never keep female pigtail fallback hair", !manFromGuessedFemaleHair.hairStyle.isFemaleStyle)
    }
}
