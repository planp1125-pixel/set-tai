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
        )
        val encoded = shapes.encode()
        assertTrue(encoded.length < 4096)
        assertEquals(shapes, LookShapes.decode(encoded))
        assertNull(LookShapes.decode(encoded.dropLast(2)))
        assertNull(CustomCompanionSpec.fromJson(CustomCompanionSpec().toJson())?.lookShapes)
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
    fun takesBeardFromDarkPixelsEvenWhenTheModelCallsItSkin() {
        val traced = checkNotNull(tracePortrait(beardBrightness = 105))
        val clean = checkNotNull(tracePortrait(beardBrightness = 110))
        assertTrue(traced.beardTraced)
        assertTrue(traced.beard.isNotEmpty())
        assertTrue(clean.beardTraced)
        assertTrue(clean.beard.isEmpty())
        assertTrue(traced.hair.isNotEmpty())
        assertNotNull(traced.faceOutline)
        assertNull(tracePortrait(beardBrightness = 90, modelFoundFace = false))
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

    private fun rectangle(left: Float, top: Float, right: Float, bottom: Float) =
        ShapePath(listOf(left, top, right, top, right, bottom, left, bottom))

    private fun render(spec: CustomCompanionSpec): Bitmap {
        val bitmap = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
        val center = Matrix().apply { setTranslate(80f, 118f) }
        ChibiHumanRenderer(CustomCharacter(spec)).drawHeadAt(Canvas(bitmap), center, Pose(), 0f)
        return bitmap
    }

    private fun tracePortrait(beardBrightness: Int, modelFoundFace: Boolean = true): LookShapes? {
        val size = 128
        val labels = ByteArray(size * size)
        val pixels = IntArray(size * size) { Color.WHITE }
        for (y in 12..109) {
            for (x in 30..97) {
                val i = y * size + x
                val hair = x in 31..96 && y <= 34
                val beard = x in 42..85 && y in 85..106
                if (hair) labels[i] = PersonParts.HAIR.toByte()
                else if (modelFoundFace && y >= 20) labels[i] = PersonParts.FACE_SKIN.toByte()
                val value = if (hair) 35 else if (beard) beardBrightness else 150
                pixels[i] = Color.rgb(value, value, value)
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        return LookTracer.trace(
            bitmap, PersonParts(size, size, labels),
            listOf(30f to 20f, 98f to 20f, 98f to 110f, 30f to 110f),
            FaceUnits(47f to 49f, 81f to 49f), 67f, RectF(56f, 76f, 73f, 83f),
        )
    }
}
