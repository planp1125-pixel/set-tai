package com.combo.monkeycompanion.character

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.RectF
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.rig.ChibiHumanRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.hypot

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LookTracerTest {
    @Test
    fun tiltedEyesLandOnAHorizontalLineOneFaceUnitApart() {
        val units = FaceUnits(16f to 18f, 10f to 10f)
        val (lx, ly) = units.project(10f, 10f)
        val (rx, ry) = units.project(16f, 18f)
        assertEquals(-0.5f, lx, 0.001f)
        assertEquals(0.5f, rx, 0.001f)
        assertEquals(0f, ly, 0.001f)
        assertEquals(0f, ry, 0.001f)
    }

    @Test
    fun busyShapeRecipeRoundTripsUnderFourKilobytes() {
        val path = ShapePath(List(48) { listOf(it / 100f, -it / 100f) }.flatten())
        val paths = List(3) { path }
        val shapes = LookShapes(
            hair = paths, hairBack = paths, beard = paths, faceOutline = path,
            browL = path, browR = path, eyeL = path, eyeR = path, upperLip = path, lowerLip = path,
            nose = path, shade = List(3) { ShadeShape(path, 1) }, beardTraced = true,
            version = 3, stubble = List(2) { ShapePath(path.points.take(48)) }, curlyHair = true,
        )
        val encoded = shapes.encode()
        assertTrue(encoded.length < 4096)
        assertEquals(shapes, LookShapes.decode(encoded))
        val spec = CustomCompanionSpec(lookShapes = shapes, facePortraitBase64 = "A".repeat(16_384))
        val restored = checkNotNull(CustomCompanionSpec.fromJson(spec.toJson()))
        assertEquals(shapes, restored.lookShapes)
        assertEquals(spec.facePortraitBase64, restored.facePortraitBase64)
        assertNull(LookShapes.decode(encoded.dropLast(2)))
        assertNull(CustomCompanionSpec.fromJson(CustomCompanionSpec().toJson())?.lookShapes)
        val old = LookShapes(beard = paths, beardTraced = true)
        assertEquals(old, LookShapes.decode(old.encode()))
    }

    @Test
    fun tracesARoundedClosedCircleAndSimplifiesSquareCorners() {
        val size = 64
        val mask = BooleanArray(size * size) { i ->
            hypot(i % size + 0.5f - 32f, i / size + 0.5f - 32f) <= 18f
        }
        val circle = LookContours.trace(mask, size, size, 80f, 0.75f, 1).single()
        assertTrue(circle.size in 12..48)
        assertTrue(circle.all { (x, y) -> hypot(x - 32f, y - 32f) in 16.5f..19f })
        val (x, y) = circle.first()
        val (lastX, lastY) = circle.last()
        assertTrue(hypot(x - lastX, y - lastY) < 6f)

        val corners = listOf(0f to 0f, 10f to 0f, 10f to 10f, 0f to 10f)
        val square = listOf(corners[0], 5f to 0f, corners[1], 10f to 5f, corners[2], corners[3])
        assertEquals(corners, LookContours.simplifyClosed(square, 0.1f))
    }

    @Test
    fun separatesDenseBeardFromStubbleAndKeepsTheCheeksClear() {
        val dense = checkNotNull(tracePortrait(beardBrightness = 80, textured = true))
        val stubble = checkNotNull(tracePortrait(beardBrightness = 105, textured = true))
        val clean = checkNotNull(tracePortrait(beardBrightness = 150))
        assertTrue(dense.beardTraced && dense.beard.isNotEmpty())
        assertTrue(stubble.beardTraced && stubble.beard.isEmpty() && stubble.stubble.isNotEmpty())
        assertTrue(clean.beardTraced && clean.beard.isEmpty() && clean.stubble.isEmpty())
        assertTrue((dense.beard + dense.stubble).all { path ->
            path.points.filterIndexed { i, _ -> i % 2 == 1 }.all { it >= 18f / 34f }
        })

        val face = checkNotNull(dense.faceOutline)
        val forehead = face.points.filterIndexed { i, _ -> i % 2 == 1 }.min()
        val frontHair = dense.hair.first().points.filterIndexed { i, _ -> i % 2 == 1 }.max()
        assertTrue(frontHair > forehead)
        assertNull(tracePortrait(beardBrightness = 80, modelFoundFace = false))
    }

    @Test
    fun rejectsSmallMarksEveningShadowsAndTheBandUnderTheChin() {
        val tiny = tracePortrait(45, beardX = 61..66, beardY = 93..100)
        val shadow = tracePortrait(45, beardX = 30..97, beardY = 84..107)
        val jaw = tracePortrait(35, beardX = 39..89, beardY = 101..109)
        val side = tracePortrait(50, beardX = 36..51, beardY = 68..100)
        for (trace in listOf(tiny, shadow, jaw, side)) {
            val result = checkNotNull(trace)
            assertTrue(result.beardTraced && result.beard.isEmpty() && result.stubble.isEmpty())
        }
    }

    @Test
    fun fullBeardKeepsTheJawAndACompactGoateeKeepsBothSidesOfTheChin() {
        val full = checkNotNull(tracePortrait(72, beardX = 33..94, beardY = 68..106, textured = true))
        val goatee = checkNotNull(tracePortrait(78, beardX = 55..73, beardY = 88..106, textured = true))
        val fullX = full.beard.flatMap { it.points.filterIndexed { i, _ -> i % 2 == 0 } }
        val fullY = full.beard.flatMap { it.points.filterIndexed { i, _ -> i % 2 == 1 } }
        val goateeX = goatee.beard.flatMap { it.points.filterIndexed { i, _ -> i % 2 == 0 } }
        assertTrue(fullX.min() < -0.8f && fullX.max() > 0.8f && fullY.max() > 1.55f)
        assertTrue(goateeX.min() < -0.12f && goateeX.max() > 0.12f)
        assertTrue(goateeX.max() - goateeX.min() < 0.65f)
    }

    @Test
    fun keepsSparseCentredStubbleWithoutInventingADenseBeard() {
        val look = checkNotNull(tracePortrait(105, beardX = 59..69, beardY = 89..104, textured = true))
        assertTrue(look.stubble.isNotEmpty())
        assertTrue(look.beard.isEmpty())
    }

    @Test
    fun baldAndCleanShavenPortraitsStayClean() {
        val bald = checkNotNull(tracePortrait(140, hasHair = false))
        val teen = checkNotNull(tracePortrait(150, hasHair = true))
        assertTrue(bald.hair.isEmpty() && bald.beard.isEmpty() && bald.stubble.isEmpty())
        assertTrue(teen.hair.isNotEmpty() && teen.beard.isEmpty() && teen.stubble.isEmpty())
    }

    @Test
    fun preservesRecedingForeheadAndSideHairTufts() {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 14..109) {
            for (x in 24..103) {
                val i = y * size + x
                val sideHair = (x in 24..33 || x in 94..103) && y in 16..50
                val faceSkin = !sideHair && ((x in 30..97 && y in 26..109) || (x in 36..92 && y in 14..25))
                if (sideHair) {
                    labels[i] = PersonParts.HAIR.toByte()
                    pixels[i] = Color.rgb(132, 130, 128)
                } else if (faceSkin) {
                    labels[i] = PersonParts.FACE_SKIN.toByte()
                    pixels[i] = Color.rgb(150, 150, 150)
                }
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 26f, 98f to 26f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
            )
        )
        val face = checkNotNull(look.faceOutline)
        val foreheadTop = face.points.filterIndexed { i, _ -> i % 2 == 1 }.min()
        val hairX = look.hair.flatMap { it.points.filterIndexed { i, _ -> i % 2 == 0 } }
        assertTrue(foreheadTop < -0.90f)
        assertEquals(2, look.hair.size)
        assertTrue(hairX.min() < -0.85f && hairX.max() > 0.85f)
    }

    @Test
    fun mergesBeardBlotchesAndFillsInteriorHolesIntoOneSmoothShape() {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 12..109) {
            for (x in 30..97) {
                val i = y * size + x
                val hair = x in 31..96 && y in 12..34
                val mainBlotch = (x in 36..51 || x in 55..73 || x in 77..92) && y in 88..106 &&
                    !(x in 63..65 && y in 95..97)
                val strayCheek = x in 31..35 && y in 69..74
                if (hair) labels[i] = PersonParts.HAIR.toByte()
                else if (y >= 38) labels[i] = PersonParts.FACE_SKIN.toByte()
                val grain = (x * 7 + y * 13) % 21 - 10
                val value = when {
                    hair -> 35
                    mainBlotch || strayCheek -> 72 + grain
                    else -> 150
                }
                pixels[i] = Color.rgb(value, value, value)
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
            )
        )
        assertEquals(1, look.beard.size)
        val xs = look.beard.single().points.filterIndexed { i, _ -> i % 2 == 0 }
        assertTrue(xs.min() < -0.75f && xs.max() > 0.75f)
    }

    @Test
    fun tracedHairRetainsABumpyForeheadWhenItHasCurlTexture() {
        val curls = checkNotNull(tracePortrait(150, curly = true))
        val straight = checkNotNull(tracePortrait(150))
        val textureOnly = checkNotNull(tracePortrait(150, hairSpots = true))
        assertTrue(curls.curlyHair && curls.hair.isNotEmpty())
        assertTrue(!textureOnly.curlyHair && textureOnly.hair.isNotEmpty())
        assertTrue(!straight.curlyHair && straight.hair.isNotEmpty())
    }

    @Test
    fun straightBangsWithSmoothCrownAreNotMarkedCurly() {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 12..109) {
            for (x in 30..97) {
                val i = y * size + x
                val bangs = when (x % 9) {
                    0 -> 4
                    1 -> 2
                    else -> 0
                }
                val hair = x in 31..96 && y in 12..(32 + bangs)
                if (hair) {
                    labels[i] = PersonParts.HAIR.toByte()
                    val v = 35 + if ((x + y) % 2 == 0) 18 else -14
                    pixels[i] = Color.rgb(v, v, v)
                } else if (y >= 38) {
                    labels[i] = PersonParts.FACE_SKIN.toByte()
                    pixels[i] = Color.rgb(150, 150, 150)
                }
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
            )
        )
        assertTrue(!look.curlyHair && look.hair.isNotEmpty())
    }

    @Test
    fun glassesAndBrowsInsideTheFaceNeverFillTheForeheadWithHair() {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 10..109) {
            for (x in 22..105) {
                val i = y * size + x
                val topHair = x in 24..103 && y in 10..20
                val sideHair = (x in 22..33 || x in 94..105) && y in 16..52
                val glassesTop = x in 30..97 && y in 36..41
                val faceSkin = x in 30..97 && y in 21..109 && !sideHair && !glassesTop
                when {
                    topHair || sideHair || glassesTop -> {
                        labels[i] = PersonParts.HAIR.toByte()
                        pixels[i] = Color.rgb(32, 30, 30)
                    }
                    faceSkin -> {
                        labels[i] = PersonParts.FACE_SKIN.toByte()
                        pixels[i] = Color.rgb(155, 150, 145)
                    }
                }
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
                browTop = -0.40f,
            )
        )
        val spec = CustomCompanionSpec(
            hairColor = Color.rgb(32, 30, 30),
            skinColor = Color.rgb(190, 140, 105),
            lookShapes = look,
        )
        val rendered = render(spec)
        // Center forehead above the brows stays clean skin, not filled solid black hair.
        assertNotEquals(spec.hairColor, rendered.getPixel(80, 68))
    }

    @Test
    fun glassesLabeledAsOthersNeverChopOffTheForehead() {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 10..109) {
            for (x in 30..97) {
                val i = y * size + x
                when {
                    y in 10..19 -> {
                        labels[i] = PersonParts.HAIR.toByte()
                        pixels[i] = Color.rgb(30, 28, 28)
                    }
                    y in 34..55 -> {
                        labels[i] = PersonParts.OTHERS.toByte()
                        pixels[i] = Color.rgb(55, 55, 60)
                    }
                    else -> {
                        labels[i] = PersonParts.FACE_SKIN.toByte()
                        pixels[i] = Color.rgb(160, 120, 96)
                    }
                }
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
                browTop = -0.40f,
            )
        )
        val faceYs = checkNotNull(look.faceOutline).points.filterIndexed { i, _ -> i % 2 == 1 }
        assertTrue(faceYs.min() < -0.75f && faceYs.max() > 1.50f)
    }

    @Test
    fun detectsSilverGreyMoustacheAndBeardOnWarmSkinWithoutFalsePositives() {
        fun buildGreyHairPortrait(withFacialHair: Boolean): LookShapes? {
            val size = 128
            val labels = ByteArray(size * size)
            val pixels = IntArray(size * size) { Color.WHITE }
            for (y in 12..109) {
                for (x in 30..97) {
                    val i = y * size + x
                    val hair = x in 31..96 && y in 12..34
                    val moustache = withFacialHair && x in 48..80 && y in 68..74
                    val chinBeard = withFacialHair && x in 38..90 && y in 87..106
                    if (hair) {
                        labels[i] = PersonParts.HAIR.toByte()
                        pixels[i] = Color.rgb(142, 140, 136)
                    } else if (y >= 38) {
                        labels[i] = PersonParts.FACE_SKIN.toByte()
                        val grain = (x * 7 + y * 13) % 21 - 10
                        pixels[i] = if (moustache || chinBeard) {
                            val v = 182 + grain
                            Color.rgb(v, v, v)
                        } else {
                            Color.rgb(156, 108, 86)
                        }
                    }
                }
            }
            val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
            return LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
            )
        }
        val bearded = checkNotNull(buildGreyHairPortrait(withFacialHair = true))
        val clean = checkNotNull(buildGreyHairPortrait(withFacialHair = false))
        val beardYs = bearded.beard.flatMap { it.points.filterIndexed { i, _ -> i % 2 == 1 } }
        assertTrue(bearded.beardTraced && bearded.beard.isNotEmpty())
        assertTrue(beardYs.min() < 0.80f && beardYs.max() > 1.45f)
        assertTrue(clean.beardTraced && clean.beard.isEmpty() && clean.stubble.isEmpty())
    }

    @Test
    fun noseInterpolationPreservesTheWingEndpoints() {
        val nose = checkNotNull(smoothFeature(listOf(-0.3f to 0.5f, 0f to 0.64f, 0.33f to 0.52f), closed = false))
        assertEquals(listOf(-0.3f, 0.5f), nose.points.take(2))
        assertEquals(listOf(0.33f, 0.52f), nose.points.takeLast(2))
    }

    @Test
    fun tracedEyesBlinkAndTracedLipsChangeWithSpeechAndSmile() {
        val spec = CustomCompanionSpec(lookShapes = LookShapes(
            eyeL = rectangle(-0.8f, -0.13f, -0.2f, 0.13f),
            eyeR = rectangle(0.2f, -0.13f, 0.8f, 0.13f),
            upperLip = rectangle(-0.40f, 0.71f, 0.40f, 0.85f),
            lowerLip = rectangle(-0.40f, 0.86f, 0.40f, 1.04f),
        ))
        val rest = render(spec, Pose().apply { mouthSmile = 0f })
        val blink = render(spec, Pose().apply { eyeOpen = 0f; mouthSmile = 0f })
        val talking = render(spec, Pose().apply { mouthOpen = 1f; mouthSmile = 0f })
        val smile = render(spec, Pose().apply { mouthSmile = 1f })
        assertNotEquals(rest.getPixel(63, 80), blink.getPixel(63, 80))
        assertTrue((94..107).any { y -> rest.getPixel(80, y) != talking.getPixel(80, y) })
        assertTrue((92..106).any { y -> rest.getPixel(86, y) != smile.getPixel(86, y) })
    }

    @Test
    fun clearFramesLeaveTheEyesVisibleAndDarkLensesCoverThem() {
        val spec = CustomCompanionSpec(analysisSummary = "Face fitted from your photo")
        val bare = render(spec)
        val clear = render(spec.copy(glasses = true))
        val dark = render(spec.copy(glasses = true, darkLenses = true))
        assertEquals(bare.getPixel(69, 79), clear.getPixel(69, 79))
        assertNotEquals(clear.getPixel(69, 79), dark.getPixel(69, 79))
    }

    @Test
    fun thePresetMoustacheHasTwoLobesWithASkinGap() {
        val pigment = Color.rgb(31, 21, 41)
        val spec = CustomCompanionSpec(facialHair = FacialHairStyle.MOUSTACHE_CLASSIC, hairColor = pigment)
        val moustache = render(spec)
        assertTrue((92..96).any { y ->
            moustache.getPixel(76, y) == pigment && moustache.getPixel(84, y) == pigment &&
                moustache.getPixel(80, y) != pigment
        })
        // Soft rounded ends stay above the mouth corners (no long drooping fangs).
        assertTrue((68..92).none { x -> moustache.getPixel(x, 100) == pigment })
    }

    @Test
    fun olderPhotoWithNoSavedEyeContoursStillUsesTheFriendlyEyes() {
        val recipe = CustomCompanionSpec(analysisSummary = "Face fitted from your photo")
        val normal = render(recipe)
        val blink = render(recipe, Pose().apply { eyeOpen = 0f })
        val sclera = Color.rgb(235, 217, 201)
        fun countSclera(bitmap: Bitmap) = (71..86).sumOf { y ->
            (60..100).count { x -> bitmap.getPixel(x, y) == sclera }
        }
        assertTrue(countSclera(normal) > 6)
        assertEquals(0, countSclera(blink))
    }

    @Test
    fun rendersTracedHairAndBeardAndKeepsLegacyHairAsFallback() {
        val hairColour = Color.rgb(48, 23, 63)
        val legacy = CustomCompanionSpec(
            hairColor = hairColour,
            hairStyle = HairStyle.CURLY_WAVY_CROP,
            facialHair = FacialHairStyle.NONE,
        )
        val shapes = LookShapes(
            hair = listOf(rectangle(-0.9f, -2.7f, 0.9f, -0.9f)),
            faceOutline = rectangle(-1.1f, -1.1f, 1.1f, 1.65f),
            beard = listOf(rectangle(-0.5f, 0.95f, 0.5f, 1.55f)),
            beardTraced = true,
        )
        val traced = render(legacy.copy(lookShapes = shapes))
        val fallback = render(legacy.copy(lookShapes = LookShapes(faceOutline = shapes.faceOutline)))
        val old = render(legacy)
        assertEquals(hairColour, traced.getPixel(80, 35))
        assertEquals(hairColour, traced.getPixel(80, 110))
        assertNotEquals(hairColour, fallback.getPixel(80, 110))
        assertTrue((45..61).any { y -> old.getPixel(80, y) == hairColour })
        assertTrue((45..61).any { y -> fallback.getPixel(80, y) == hairColour })
    }

    @Test
    fun distinguishesThreeDayStubbleOneWeekBeardAndFullDarkBeard() {
        val threeDay = checkNotNull(tracePortrait(beardBrightness = 115, textured = true))
        val oneWeek = checkNotNull(tracePortrait(beardBrightness = 76, textured = true))
        val fullDark = checkNotNull(tracePortrait(beardBrightness = 42, textured = true))
        assertEquals(1, threeDay.beardDensity)
        assertTrue(threeDay.beard.isEmpty() && threeDay.stubble.isNotEmpty())
        assertEquals(2, oneWeek.beardDensity)
        assertTrue(oneWeek.beard.isNotEmpty())
        assertEquals(3, fullDark.beardDensity)
        assertTrue(fullDark.beard.isNotEmpty())
        val decoded = checkNotNull(LookShapes.decode(oneWeek.encode()))
        assertEquals(4, decoded.version)
        assertEquals(2, decoded.beardDensity)
        assertEquals(oneWeek.soulPatch, decoded.soulPatch)
        assertEquals(oneWeek.beard.size, decoded.beard.size)

        // Medium 1-week beard renders softer (skin blends through) than thick full dark beard.
        val hairColour = Color.rgb(32, 22, 18)
        val base = CustomCompanionSpec(hairColor = hairColour, skinColor = Color.rgb(185, 130, 95))
        val beardBox = listOf(rectangle(-0.5f, 0.95f, 0.5f, 1.55f))
        val faceBox = rectangle(-1.1f, -1.1f, 1.1f, 1.65f)
        val medBmp = render(base.copy(lookShapes = LookShapes(version = 4, faceOutline = faceBox, beard = beardBox, beardTraced = true, beardDensity = 2)))
        val fullBmp = render(base.copy(lookShapes = LookShapes(version = 4, faceOutline = faceBox, beard = beardBox, beardTraced = true, beardDensity = 3)))
        val medPx = medBmp.getPixel(80, 110)
        val fullPx = fullBmp.getPixel(80, 110)
        assertEquals(hairColour, fullPx)
        assertNotEquals(hairColour, medPx)
        assertTrue("1-week beard blends warmer than solid black", Color.red(medPx) > Color.red(fullPx) + 12)
    }

    @Test
    fun detectsAndRendersUnderLipSoulPatch() {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 12..109) {
            for (x in 30..97) {
                val i = y * size + x
                val hair = x in 31..96 && y in 12..34
                val chinBeard = x in 42..85 && y in 94..106
                val soulPatch = x in 61..67 && y in 85..91
                if (hair) labels[i] = PersonParts.HAIR.toByte()
                else if (y >= 38) labels[i] = PersonParts.FACE_SKIN.toByte()
                val grain = (x * 7 + y * 13) % 21 - 10
                val value = when {
                    hair -> 35
                    chinBeard || soulPatch -> 68 + grain
                    else -> 150
                }
                pixels[i] = Color.rgb(value, value, value)
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
            )
        )
        assertTrue("soul patch detected under lower lip", look.soulPatch)
        val decoded = checkNotNull(LookShapes.decode(look.encode()))
        assertEquals(4, decoded.version)
        assertTrue(decoded.soulPatch)
        assertEquals(look.beardDensity, decoded.beardDensity)

        val hairColour = Color.rgb(30, 20, 16)
        val skinColour = Color.rgb(190, 140, 105)
        val base = CustomCompanionSpec(hairColor = hairColour, skinColor = skinColour)
        val faceBox = rectangle(-1.1f, -1.1f, 1.1f, 1.65f)
        val lowerLip = rectangle(-0.38f, 0.86f, 0.38f, 1.00f)
        val withPatch = render(base.copy(lookShapes = LookShapes(version = 4, faceOutline = faceBox, lowerLip = lowerLip, beardTraced = true, beardDensity = 2, soulPatch = true)))
        val withoutPatch = render(base.copy(lookShapes = LookShapes(version = 4, faceOutline = faceBox, lowerLip = lowerLip, beardTraced = true, beardDensity = 2, soulPatch = false)))
        assertTrue("soul patch darkens pixels directly below lower lip",
            (100..112).any { y -> Color.red(withPatch.getPixel(80, y)) + 15 < Color.red(withoutPatch.getPixel(80, y)) })
    }

    @Test
    fun curlySidesWithCurlTextureAreMarkedCurly() {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 12..109) {
            val sideWave = intArrayOf(0, 3, 5, 3, 0, -2)[y % 6]
            for (x in 16..111) {
                val i = y * size + x
                val topHair = x in (20 + sideWave)..(107 - sideWave) && y in 12..34
                val sideHair = y in 26..80 && (x in (18 + sideWave)..30 || x in 97..(109 - sideWave))
                if (topHair || sideHair) {
                    labels[i] = PersonParts.HAIR.toByte()
                    val v = 35 + if ((x + y) % 2 == 0) 24 else -16
                    pixels[i] = Color.rgb(v, v, v)
                } else if (x in 30..97 && y >= 38) {
                    labels[i] = PersonParts.FACE_SKIN.toByte()
                    pixels[i] = Color.rgb(150, 150, 150)
                }
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
            )
        )
        assertTrue("fluffy curly sides with curl texture are marked curly", look.curlyHair)
    }

    @Test
    fun smoothCurvedShortHairDomeIsNotMarkedCurly() {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 8..109) {
            for (x in 28..99) {
                val i = y * size + x
                val dx = x - 64
                val domeTop = 10 + (dx * dx) / 140
                val hair = x in 29..98 && y in domeTop..34
                if (hair) {
                    labels[i] = PersonParts.HAIR.toByte()
                    val v = 36 + if ((x + y) % 2 == 0) 14 else -10
                    pixels[i] = Color.rgb(v, v, v)
                } else if (x in 30..97 && y >= 36) {
                    labels[i] = PersonParts.FACE_SKIN.toByte()
                    pixels[i] = Color.rgb(150, 150, 150)
                }
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
            )
        )
        assertTrue("smooth curved short hair dome must not get false curls", !look.curlyHair && look.hair.isNotEmpty())
    }

    @Test
    fun voluminousFluffyCurlyHairInsideTightCropIsMarkedCurly() {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 4..109) {
            for (x in 14..113) {
                val i = y * size + x
                val topHair = x in 14..113 && y in 4..36
                val sideHair = y in 36..72 && (x in 14..30 || x in 97..113)
                if (topHair || sideHair) {
                    labels[i] = PersonParts.HAIR.toByte()
                    // Coil-scale dark/bright curl highlights (~4px period)
                    val coil = ((x / 4) + (y / 4)) % 2 == 0
                    val v = if (coil) 95 else 24
                    pixels[i] = Color.rgb(v, v, v)
                } else if (x in 30..97 && y >= 37) {
                    labels[i] = PersonParts.FACE_SKIN.toByte()
                    pixels[i] = Color.rgb(150, 150, 150)
                }
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
            )
        )
        assertTrue("voluminous cropped curly coils are marked curly", look.curlyHair)
    }

    @Test
    fun sideLitUnevenBeardIsBalancedSymmetricallyAcrossTheChin() {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 12..109) {
            for (x in 30..97) {
                val i = y * size + x
                val hair = x in 31..96 && y in 12..34
                val shadedLeft = x in 34..64 && y in 74..106
                val sunlitRight = x in 64..80 && y in 90..106
                if (hair) labels[i] = PersonParts.HAIR.toByte()
                else if (y >= 38) labels[i] = PersonParts.FACE_SKIN.toByte()
                val grain = (x * 7 + y * 13) % 21 - 10
                val value = when {
                    hair -> 35
                    shadedLeft || sunlitRight -> 64 + grain
                    else -> 150
                }
                pixels[i] = Color.rgb(value, value, value)
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
            )
        )
        assertTrue(look.beard.isNotEmpty())
        val xs = look.beard.flatMap { it.points.filterIndexed { i, _ -> i % 2 == 0 } }
        assertTrue("left beard preserved (${xs.min()})", xs.min() < -0.75f)
        assertTrue("sunlit right beard mirrored evenly (${xs.max()})", xs.max() > 0.75f)
    }

    @Test
    fun femaleAndChildCharactersNeverRenderTracedBeardOrSoulPatch() {
        val hairColour = Color.rgb(30, 20, 16)
        val skinColour = Color.rgb(190, 140, 105)
        val shapes = LookShapes(
            version = 4,
            faceOutline = rectangle(-1.1f, -1.1f, 1.1f, 1.65f),
            lowerLip = rectangle(-0.38f, 0.86f, 0.38f, 1.00f),
            beard = listOf(rectangle(-0.5f, 0.95f, 0.5f, 1.55f)),
            beardTraced = true,
            beardDensity = 3,
            soulPatch = true,
        )
        val woman = render(CustomCompanionSpec(gender = CompanionGender.FEMALE, hairColor = hairColour, skinColor = skinColour, lookShapes = shapes))
        val child = render(CustomCompanionSpec(gender = CompanionGender.BOY_CHILD, ageGroup = AgeGroup.CHILD_KUTTY, hairColor = hairColour, skinColor = skinColour, lookShapes = shapes))
        assertNotEquals(hairColour, woman.getPixel(80, 110))
        assertNotEquals(hairColour, child.getPixel(80, 110))
    }

    @Test
    fun longBeardExtendsAndRendersBelowTheChinOval() {
        val size = 140
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 12..130) {
            for (x in 30..97) {
                val i = y * size + x
                val hair = x in 31..96 && y in 12..34
                val upperBeard = x in 36..91 && y in 78..109
                val hangingBeard = y in 110..126 && x in (44 + (y - 110) / 2)..(84 - (y - 110) / 2)
                when {
                    hair -> labels[i] = PersonParts.HAIR.toByte()
                    hangingBeard -> labels[i] = PersonParts.HAIR.toByte()
                    y in 38..109 -> labels[i] = PersonParts.FACE_SKIN.toByte()
                }
                val grain = (x * 7 + y * 13) % 21 - 10
                val value = when {
                    hair -> 35
                    upperBeard || hangingBeard -> 42 + grain
                    y in 38..109 -> 150
                    else -> 240
                }
                pixels[i] = Color.rgb(value, value, value)
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
            )
        )
        val faceMaxY = checkNotNull(look.faceOutline).points.filterIndexed { i, _ -> i % 2 == 1 }.max()
        val beardMaxY = look.beard.flatMap { it.points.filterIndexed { i, _ -> i % 2 == 1 } }.max()
        assertTrue("long beard extends below chin ($beardMaxY > $faceMaxY)", beardMaxY > faceMaxY + 0.15f)

        val pigment = Color.rgb(32, 22, 18)
        val rendered = render(CustomCompanionSpec(hairColor = pigment, lookShapes = look))
        val shortOnly = render(CustomCompanionSpec(hairColor = pigment, lookShapes = look.copy(beard = emptyList(), stubble = emptyList())))
        assertTrue("rendered beard draws pixels below the chin",
            (116..134).any { y -> rendered.getPixel(80, y) == pigment && shortOnly.getPixel(80, y) != pigment })
    }

    @Test
    fun frenchBeardKeepsBothMoustacheAndChinGoateeWithCleanCheeks() {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 12..109) {
            for (x in 30..97) {
                val i = y * size + x
                val hair = x in 31..96 && y in 12..34
                val moustache = x in 56..71 && y in 70..74
                val chinGoatee = x in 58..69 && y in 86..92
                if (hair) labels[i] = PersonParts.HAIR.toByte()
                else if (y >= 38) labels[i] = PersonParts.FACE_SKIN.toByte()
                val grain = (x * 7 + y * 13) % 21 - 10
                val value = when {
                    hair -> 35
                    moustache || chinGoatee -> 58 + grain
                    else -> 150
                }
                pixels[i] = Color.rgb(value, value, value)
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
            )
        )
        val ys = look.beard.flatMap { it.points.filterIndexed { i, _ -> i % 2 == 1 } }
        val xs = look.beard.flatMap { it.points.filterIndexed { i, _ -> i % 2 == 0 } }
        assertTrue("French beard keeps moustache above upper lip (${ys.min()})", ys.min() < 0.78f)
        assertTrue("French beard keeps chin goatee below lower lip (${ys.max()})", ys.max() > 1.15f)
        assertTrue("French beard keeps cheeks bare (${xs.max() - xs.min()})", xs.max() - xs.min() < 0.90f)
    }

    @Test
    fun shortBeardWithDarkNeckShadowDoesNotExtendBelowChin() {
        val size = 140
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 12..130) {
            for (x in 30..97) {
                val i = y * size + x
                val hair = x in 31..96 && y in 12..34
                val shortBeard = x in 36..91 && y in 78..109
                val darkNeck = y in 110..128 && x in 42..86
                when {
                    hair -> labels[i] = PersonParts.HAIR.toByte()
                    darkNeck -> labels[i] = PersonParts.BODY_SKIN.toByte()
                    y in 38..109 -> labels[i] = PersonParts.FACE_SKIN.toByte()
                }
                val grain = (x * 7 + y * 13) % 21 - 10
                val value = when {
                    hair -> 35
                    shortBeard -> 42 + grain
                    darkNeck -> 40
                    y in 38..109 -> 150
                    else -> 240
                }
                pixels[i] = Color.rgb(value, value, value)
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
            )
        )
        val faceMaxY = checkNotNull(look.faceOutline).points.filterIndexed { i, _ -> i % 2 == 1 }.max()
        val beardMaxY = look.beard.flatMap { it.points.filterIndexed { i, _ -> i % 2 == 1 } }.max()
        assertTrue("short beard must not leak into shadowed neck ($beardMaxY <= ${faceMaxY + 0.05f})", beardMaxY <= faceMaxY + 0.05f)
    }

    @Test
    fun smoothCheekShadeDoesNotCreateBeardOrStubble() {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 12..109) {
            for (x in 30..97) {
                val i = y * size + x
                val hair = x in 31..96 && y in 12..34
                val shadedCheek = y in 68..104 && (x in 30..48 || x in 79..97)
                if (hair) labels[i] = PersonParts.HAIR.toByte()
                else if (y >= 38) labels[i] = PersonParts.FACE_SKIN.toByte()
                val noise = ((x + y) % 3) - 1
                pixels[i] = when {
                    hair -> Color.rgb(35, 35, 35)
                    shadedCheek -> Color.rgb(122 + noise, 95 + noise, 78 + noise)
                    y >= 38 -> Color.rgb(165 + noise, 130 + noise, 108 + noise)
                    else -> Color.WHITE
                }
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
            )
        )
        assertTrue("smooth cheek shade must stay bare skin", look.beard.isEmpty() && look.stubble.isEmpty())
    }

    @Test
    fun thinChinStripFrenchBeardKeepsBothMoustacheAndGoatee() {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 12..109) {
            for (x in 30..97) {
                val i = y * size + x
                val hair = x in 31..96 && y in 12..34
                val moustache = x in 56..71 && y in 70..74
                val thinChinStrip = x in 57..70 && y in 103..107
                if (hair) labels[i] = PersonParts.HAIR.toByte()
                else if (y >= 38) labels[i] = PersonParts.FACE_SKIN.toByte()
                val grain = (x * 7 + y * 13) % 21 - 10
                val value = when {
                    hair -> 35
                    moustache || thinChinStrip -> 55 + grain
                    else -> 150
                }
                pixels[i] = Color.rgb(value, value, value)
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 88f),
            )
        )
        val ys = look.beard.flatMap { it.points.filterIndexed { i, _ -> i % 2 == 1 } }
        assertTrue("French beard keeps moustache (${ys.minOrNull()})", (ys.minOrNull() ?: 9f) < 0.78f)
        assertTrue("French beard keeps low thin chin strip (${ys.maxOrNull()})", (ys.maxOrNull() ?: 0f) > 1.50f)
    }

    @Test
    fun shortStraightHairSlightlyWiderThanFaceIsNotMarkedCurly() {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 12..109) {
            for (x in 26..101) {
                val i = y * size + x
                val topHair = x in 26..101 && y in 12..34
                val sideHair = y in 34..54 && (x in 26..30 || x in 97..101)
                if (topHair || sideHair) {
                    labels[i] = PersonParts.HAIR.toByte()
                    val v = 36 + (((x / 4) + (y / 4)) % 2) * 14
                    pixels[i] = Color.rgb(v, v, v)
                } else if (x in 30..97 && y >= 38) {
                    labels[i] = PersonParts.FACE_SKIN.toByte()
                    pixels[i] = Color.rgb(150, 150, 150)
                }
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
            )
        )
        assertTrue("normal short straight hair must not be marked curly", !look.curlyHair && look.hair.isNotEmpty())
    }

    @Test
    fun connectedFullBeardMoustacheDoesNotCarveSkinGapAtMouthCorners() {
        val hairColour = Color.rgb(32, 22, 18)
        val skinColour = Color.rgb(200, 150, 115)
        val shapes = LookShapes(
            version = 4,
            faceOutline = rectangle(-1.1f, -1.1f, 1.1f, 1.65f),
            nose = ShapePath(listOf(-0.18f, 0.50f, 0f, 0.56f, 0.18f, 0.50f)),
            upperLip = rectangle(-0.32f, 0.80f, 0.32f, 0.90f),
            lowerLip = rectangle(-0.32f, 0.91f, 0.32f, 1.04f),
            beard = listOf(rectangle(-0.85f, 0.56f, 0.85f, 1.58f)),
            beardTraced = true,
            beardDensity = 3,
        )
        val rendered = render(CustomCompanionSpec(hairColor = hairColour, skinColor = skinColour, lookShapes = shapes))
        assertTrue("connected moustache must not carve bare skin gaps beside the mouth",
            (62..98).none { x -> rendered.getPixel(x, 96) == skinColour })
    }

    @Test
    fun crushedJetBlackBeardOnBrightCheeksIsStillDetected() {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 12..109) {
            for (x in 30..97) {
                val i = y * size + x
                val hair = x in 31..96 && y in 12..34
                val jetBlackBeard = x in 36..91 && y in 78..106
                if (hair) labels[i] = PersonParts.HAIR.toByte()
                else if (y >= 38) labels[i] = PersonParts.FACE_SKIN.toByte()
                val v = when {
                    hair -> 20
                    jetBlackBeard -> 16 + ((x * 5 + y * 9) % 7) - 3
                    y >= 38 -> 185
                    else -> 255
                }
                pixels[i] = Color.rgb(v, v, v)
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
            )
        )
        assertTrue("crushed jet-black beard on bright cheeks must be detected", look.beard.isNotEmpty())
    }

    @Test
    fun sunlitWhiteBeardOnTexturedWarmSkinIsStillDetected() {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 12..109) {
            for (x in 30..97) {
                val i = y * size + x
                val hair = x in 31..96 && y in 12..34
                val whiteBeard = x in 38..89 && y in 78..106
                if (hair) labels[i] = PersonParts.HAIR.toByte()
                else if (y >= 38) labels[i] = PersonParts.FACE_SKIN.toByte()
                pixels[i] = when {
                    hair -> Color.rgb(224, 222, 220)
                    whiteBeard -> {
                        val v = 224 + ((x * 5 + y * 9) % 11) - 5
                        Color.rgb(v, v, v)
                    }
                    y >= 38 -> {
                        val g = ((x * 7 + y * 13) % 15) - 7
                        Color.rgb(158 + g, 110 + g, 84 + g)
                    }
                    else -> Color.WHITE
                }
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
            )
        )
        assertTrue("sunlit white/silver beard on warm weathered skin must be detected", look.beard.isNotEmpty())
    }

    @Test
    fun evenBeardBalancesUnevenTracedBeardSymmetricallyAroundMouth() {
        val uneven = LookShapes(
            version = 4,
            faceOutline = rectangle(-1.1f, -1.1f, 1.1f, 1.65f),
            upperLip = rectangle(-0.30f, 0.78f, 0.30f, 0.88f),
            lowerLip = rectangle(-0.30f, 0.89f, 0.30f, 1.02f),
            beard = listOf(rectangle(-0.82f, 0.70f, 0.15f, 1.55f)),
            beardTraced = true,
            beardDensity = 2,
        )
        val balanced = LookTracer.evenBeard(uneven)
        assertTrue(balanced.beard.isNotEmpty())
        val xs = balanced.beard.flatMap { p -> p.points.filterIndexed { i, _ -> i % 2 == 0 } }
        assertTrue("left side kept (${xs.min()})", xs.min() < -0.70f)
        assertTrue("right side filled symmetrically (${xs.max()})", xs.max() > 0.70f)
        assertTrue("balanced left & right evenly (${xs.min()}..${xs.max()})", kotlin.math.abs(xs.min() + xs.max()) < 0.12f)
    }

    @Test
    fun heavyCurlyBangsCoveringForeheadStillTraceFullCurlyHair() {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 4..109) {
            for (x in 14..113) {
                val i = y * size + x
                val heavyBangs = x in 14..113 && y in 4..48
                val curlySides = y in 49..74 && (x in 14..30 || x in 97..113)
                if (heavyBangs || curlySides) {
                    labels[i] = PersonParts.HAIR.toByte()
                    val coil = ((x / 4) + (y / 4)) % 2 == 0
                    val v = if (coil) 95 else 24
                    pixels[i] = Color.rgb(v, v, v)
                } else if (x in 30..97 && y >= 49) {
                    labels[i] = PersonParts.FACE_SKIN.toByte()
                    pixels[i] = Color.rgb(150, 150, 150)
                }
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
            )
        )
        assertTrue("heavy curly bangs must not abort LookTracer and must stay curly", look.hair.isNotEmpty() && look.curlyHair)
    }

    @Test
    fun prominentMoustacheAndGoateeWithCleanCheeksDoesNotBecomeFullBeard() {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 12..109) {
            for (x in 30..97) {
                val i = y * size + x
                val hair = x in 31..96 && y in 12..34
                // Prominent moustache + trimmed chin goatee (> 8% of lower face) with clean cheeks
                // plus a mild one-sided cheek shadow on the left edge.
                val moustache = x in 50..78 && y in 68..75
                val chinGoatee = x in 52..76 && y in 88..105
                val oneSideShadow = x in 33..41 && y in 88..98
                if (hair) labels[i] = PersonParts.HAIR.toByte()
                else if (y >= 38) labels[i] = PersonParts.FACE_SKIN.toByte()
                val grain = (x * 7 + y * 13) % 21 - 10
                val value = when {
                    hair -> 32
                    moustache || chinGoatee -> 54 + grain
                    oneSideShadow -> 112 + (grain / 3)
                    else -> 152
                }
                pixels[i] = Color.rgb(value, value, value)
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 84f),
            )
        )
        val xs = (look.beard + look.stubble).flatMap { it.points.filterIndexed { i, _ -> i % 2 == 0 } }
        val ys = (look.beard + look.stubble).flatMap { it.points.filterIndexed { i, _ -> i % 2 == 1 } }
        assertTrue("keeps moustache above upper lip (${ys.minOrNull()})", (ys.minOrNull() ?: 9f) < 0.78f)
        assertTrue("keeps chin goatee below lower lip (${ys.maxOrNull()})", (ys.maxOrNull() ?: 0f) > 1.25f)
        assertTrue("cheeks stay bare instead of wrapping into full beard (span=${xs.max() - xs.min()})", xs.max() - xs.min() < 1.05f)
        assertTrue("goatee stays symmetric (left=${xs.min()}, right=${xs.max()})", kotlin.math.abs(xs.min() + xs.max()) < 0.25f)
    }

    @Test
    fun detectsWhiteBeardOnDarkHairedOrBaldManAndRendersItSilver() {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 16..109) {
            for (x in 26..101) {
                val i = y * size + x
                val sideHair = (x in 26..33 || x in 94..101) && y in 30..62
                val face = x in 30..97 && y in 20..109 && !sideHair
                val whiteBeard = face && y in 74..107 && (x in 31..96) && !(x in 52..76 && y in 76..84)
                when {
                    sideHair -> {
                        labels[i] = PersonParts.HAIR.toByte()
                        pixels[i] = Color.rgb(34, 30, 28)
                    }
                    face -> {
                        labels[i] = PersonParts.FACE_SKIN.toByte()
                        val grain = (x * 7 + y * 13) % 19 - 9
                        pixels[i] = if (whiteBeard) {
                            val v = (204 + grain).coerceIn(180, 225)
                            Color.rgb(v, v, v)
                        } else {
                            Color.rgb(154, 102, 76)
                        }
                    }
                }
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
            )
        )
        assertTrue("white beard detected even with dark side hair", look.beardTraced && look.beard.isNotEmpty())
        assertTrue("silverBeard flag set for bright white beard", look.silverBeard)
        val decoded = checkNotNull(LookShapes.decode(look.encode()))
        assertTrue("silverBeard round-trips through v4 encoding", decoded.silverBeard)
        val rendered = render(
            CustomCompanionSpec(
                hairColor = Color.rgb(34, 30, 28),
                skinColor = Color.rgb(154, 102, 76),
                lookShapes = decoded,
            )
        )
        val chin = rendered.getPixel(80, 114)
        assertTrue("silver beard renders bright silver-white instead of black hairColor", Color.red(chin) > 175 && Color.blue(chin) > 170)
    }

    @Test
    fun rejectsSmoothOneSidedCheekShadowOnCleanShavenFace() {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 12..109) {
            for (x in 30..97) {
                val i = y * size + x
                val hair = x in 31..96 && y in 12..34
                val smoothShadow = x in 30..44 && y in 66..106
                if (hair) {
                    labels[i] = PersonParts.HAIR.toByte()
                    pixels[i] = Color.rgb(72, 52, 38)
                } else if (y >= 38) {
                    labels[i] = PersonParts.FACE_SKIN.toByte()
                    pixels[i] = if (smoothShadow) Color.rgb(74, 58, 48) else Color.rgb(198, 156, 132)
                }
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
            )
        )
        assertTrue("smooth one-sided cheek shadow must stay clean-shaven", look.beardTraced && look.beard.isEmpty() && look.stubble.isEmpty())
    }

    @Test
    fun mirrorsLopsidedSideHairOnBaldHeadSymmetrically() {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 16..109) {
            for (x in 22..105) {
                val i = y * size + x
                val leftSideHair = x in 22..32 && y in 30..62
                val face = x in 30..97 && y in 20..109 && !leftSideHair
                when {
                    leftSideHair -> {
                        labels[i] = PersonParts.HAIR.toByte()
                        pixels[i] = Color.rgb(34, 32, 30)
                    }
                    face -> {
                        labels[i] = PersonParts.FACE_SKIN.toByte()
                        pixels[i] = Color.rgb(168, 126, 98)
                    }
                }
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val look = checkNotNull(
            LookTracer.trace(
                bitmap, PersonParts(size, size, labels),
                listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
                FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
            )
        )
        val hairXs = look.hair.flatMap { it.points.filterIndexed { i, _ -> i % 2 == 0 } }
        assertTrue("bald side hair mirrored to both left and right sides", hairXs.any { it < -0.7f } && hairXs.any { it > 0.7f })
    }

    private fun rectangle(left: Float, top: Float, right: Float, bottom: Float) =
        ShapePath(listOf(left, top, right, top, right, bottom, left, bottom))

    private fun render(spec: CustomCompanionSpec, pose: Pose = Pose()): Bitmap {
        val bitmap = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
        val center = Matrix().apply { setTranslate(80f, 118f) }
        ChibiHumanRenderer(CustomCharacter(spec)).drawHeadAt(Canvas(bitmap), center, pose, 0f)
        return bitmap
    }

    private fun tracePortrait(
        beardBrightness: Int,
        modelFoundFace: Boolean = true,
        beardX: IntRange = 42..85,
        beardY: IntRange = 85..106,
        textured: Boolean = false,
        hasHair: Boolean = true,
        curly: Boolean = false,
        hairSpots: Boolean = curly,
    ): LookShapes? {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 12..109) {
            for (x in 30..97) {
                val i = y * size + x
                val curl = if (curly) intArrayOf(0, 2, 4, 5, 4, 2)[x % 6] else 0
                val hair = hasHair && x in 31..96 && y in (12 - curl)..(34 + curl)
                val beard = x in beardX && y in beardY
                if (hair) labels[i] = PersonParts.HAIR.toByte()
                else if (modelFoundFace && y >= if (hasHair) 38 else 20) labels[i] = PersonParts.FACE_SKIN.toByte()
                val grain = (x * 7 + y * 13) % 21 - 10
                val value = when {
                    hair -> 35 + if (hairSpots) (if ((x + y) % 2 == 0) 21 else -16) else 0
                    x in 31..44 && y in 57..65 -> 35
                    beard -> beardBrightness + if (textured) grain else 0
                    else -> 150
                }
                pixels[i] = Color.rgb(value, value, value)
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        return LookTracer.trace(
            bitmap, PersonParts(size, size, labels),
            listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
            FaceUnits(47f to 49f, 81f to 49f), 18f / 34f, RectF(56f, 76f, 73f, 83f),
        )
    }
}
