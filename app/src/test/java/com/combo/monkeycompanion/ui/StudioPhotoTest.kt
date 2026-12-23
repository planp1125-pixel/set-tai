package com.combo.monkeycompanion.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PointF
import android.graphics.Rect
import androidx.compose.ui.geometry.Offset
import com.combo.monkeycompanion.character.CompanionGender
import com.combo.monkeycompanion.character.BodyBuild
import com.combo.monkeycompanion.character.CustomCharacter
import com.combo.monkeycompanion.character.FaceLandmarkMesh
import com.combo.monkeycompanion.character.MeshFeatureTarget
import com.combo.monkeycompanion.character.LookShapes
import com.combo.monkeycompanion.character.ShapePath
import com.combo.monkeycompanion.character.PhotoFaceShape
import com.combo.monkeycompanion.rig.ChibiHumanRenderer
import com.combo.monkeycompanion.character.CustomCompanionSpec
import com.combo.monkeycompanion.character.OutfitStyle
import com.combo.monkeycompanion.character.PhotoCompanionAnalyzer
import com.combo.monkeycompanion.character.StudioFaceGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class StudioPhotoTest {
    @Test
    fun scorecardCapsThePickerResultAtNineInSelectionOrder() {
        val photos = (0..10).map { android.net.Uri.parse("content://photos/$it") }
        assertEquals(photos.take(9), scorecardSelection(listOf(photos.first()) + photos))
        assertTrue(scorecardSelection(emptyList()).isEmpty())
        val preview = scorecardCharacter(CustomCompanionSpec(), 160)
        assertEquals(160, preview.width)
        assertEquals(160, preview.height)
    }

    @Test
    fun cropStaysInsideThePhotoWhenPannedOrZoomedOut() {
        assertEquals(Rect(80, 240, 240, 400), studioCropRect(240, 400, Offset(235f, 370f), 160f))
        assertEquals(Rect(0, 0, 240, 240), studioCropRect(240, 400, Offset(20f, 30f), 360f))
        val portrait = studioCropRect(240, 400, Offset(120f, 200f), 180f, aspectHeight = STUDIO_CROP_ASPECT_HEIGHT)
        assertTrue("portrait crop is taller than wide to fit hair and full beard", portrait.height() > portrait.width())
        assertTrue(portrait.left >= 0 && portrait.top >= 0 && portrait.right <= 240 && portrait.bottom <= 400)
    }

    @Test
    fun aFaceFitUsesMeasuredFeaturesAndKeepsTheChosenBodyAndOutfit() {
        val bitmap = Bitmap.createBitmap(300, 360, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(173, 112, 78))
        }
        val chosen = CustomCompanionSpec(name = "Asha", gender = CompanionGender.FEMALE, bodyBuild = BodyBuild.ATHLETIC_BROAD,
            outfitStyle = OutfitStyle.NINJA_SHINOBI_SUIT, glasses = true,
            facePortraitBase64 = "previous-photo", faceGridColors = listOf(Color.BLUE), torsoGridColors = listOf(Color.RED))
        val face = StudioFaceGeometry(
            PointF(156f, 118f), eyeDistance = 80f, faceWidth = 180f, faceHeight = 234f, eyeAspect = 0.44f,
            noseWidth = 38f, noseLength = 64f, noseOffset = 0.03f, mouthWidth = 76f, mouthOffset = -0.02f,
            jawWidth = 126f, chinLength = 36f, lipHeight = 20f,
            lookShapes = LookShapes(
                faceOutline = ShapePath(listOf(-1f, -1f, 1f, -1f, 0f, 1f)),
                beard = listOf(ShapePath(listOf(-0.4f, 0.9f, 0.4f, 0.9f, 0f, 1.4f))),
                beardTraced = true,
            )
        )
        val result = PhotoCompanionAnalyzer.analyze(bitmap, chosen, face)
        val fit = result.spec

        assertEquals(CompanionGender.MALE, result.suggestedGender)
        assertEquals(CompanionGender.FEMALE, fit.gender)
        assertEquals("Asha", fit.name)
        assertEquals(chosen.bodyBuild, fit.bodyBuild)
        assertEquals(chosen.outfitStyle, fit.outfitStyle)
        assertTrue(fit.glasses)
        assertTrue(fit.facePortraitBase64.isEmpty())
        assertTrue(fit.faceGridColors.isEmpty())
        assertTrue(fit.torsoGridColors.isEmpty())
        assertEquals(face.lookShapes, CustomCompanionSpec.fromJson(fit.toJson())?.lookShapes)
        // v10.59: differences from the average face are drawn 1.6x stronger (cartoon likeness)
        val k = StudioFaceGeometry.EXAGGERATE
        assertEquals(0.36f + (0.44f - 0.36f) * k, fit.faceMesh.eyeAspectRatio, 0.001f)
        assertEquals(1f + (64f / 80f / 0.65f - 1f) * k, fit.faceMesh.noseLengthRatio, 0.001f)
        assertEquals(1f + (76f / 80f / 0.86f - 1f) * k, fit.faceMesh.mouthWidthRatio, 0.001f)
        assertFalse(fit.analysisSummary.contains("%"))

        val cleanAdult = face.copy(eyeAspect = 0.36f, lookShapes = LookShapes(faceOutline = face.lookShapes!!.faceOutline, beardTraced = true))
        val adultGuess = PhotoCompanionAnalyzer.analyze(bitmap, chosen.copy(gender = CompanionGender.BOY_CHILD), cleanAdult).suggestedGender
        assertEquals(CompanionGender.MALE, adultGuess)
    }

    @Test
    fun theCartoonUsesTheSavedContourAndEachTempleMovesIndependently() {
        val shape = PhotoFaceShape(listOf(
            0f to -1.4f, 0.5f to -1.2f, 0.9f to -0.5f, 1f to 0f,
            0.92f to 0.65f, 0.50f to 1.2f, 0f to 1.45f,
            -0.50f to 1.2f, -0.92f to 0.65f, -1f to 0f, -0.9f to -0.5f, -0.5f to -1.2f
        ), 2.85f, 0.43f, 0.44f, 0.55f, 0.87f, 0.88f)
        val spec = CustomCompanionSpec(faceMesh = FaceLandmarkMesh(eyeSpacingRatio = 0.44f, photoShape = shape))
        val renderer = ChibiHumanRenderer(CustomCharacter(spec))
        val (width, top, bottom) = renderer.headBounds()
        assertEquals(shape.scale, width, 0.001f)
        assertEquals(PhotoFaceShape.EYE_Y - 1.4f * shape.scale, top, 0.001f)
        assertEquals(PhotoFaceShape.EYE_Y + 1.45f * shape.scale, bottom, 0.001f)

        val mesh = spec.faceMesh
        val changed = mesh.nudgeFeature(MeshFeatureTarget.TEMPLE_LEFT, -0.06f, 0f)
        assertTrue(changed.featureAnchorNormalized(MeshFeatureTarget.TEMPLE_LEFT).first <
            mesh.featureAnchorNormalized(MeshFeatureTarget.TEMPLE_LEFT).first)
        assertEquals(mesh.featureAnchorNormalized(MeshFeatureTarget.TEMPLE_RIGHT),
            changed.featureAnchorNormalized(MeshFeatureTarget.TEMPLE_RIGHT))
        val reloaded = FaceLandmarkMesh.decode(changed.encode())
        assertEquals(shape, reloaded.photoShape)
        assertEquals(changed.leftTemple, reloaded.leftTemple, 0.001f)
        assertEquals(shape.scale / 2f, reloaded.eyeHalfSpacing(), 0.001f)
    }
}
