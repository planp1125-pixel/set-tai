package com.combo.monkeycompanion.character

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** v10.97.11: the beard and moustache picked from Gokul's phone photo (the website Studio image's person). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PhotoBeardTest {
    // Gokul's phone reading: lip 0.39/0.70, chin 0.30/1.00, jaw 1.00
    private val gokulZones = BeardZones(upperLip = 0.70f, chin = 1.00f, jawSides = 1.00f, cheeks = 0.06f, upperLipTone = 0.39f, chinTone = 0.30f)

    /** A traced beard over the chin and most of the jaw, none on the cheeks (reads chin 1, jaw about 0.67). */
    private val jawBeard = LookShapes(
        version = 4,
        beard = listOf(ShapePath(listOf(-0.8f, 1.27f, 0.8f, 1.27f, 0.8f, 1.8f, -0.8f, 1.8f))),
        beardTraced = true,
    )

    @Test
    fun aDarkMoustacheThatCoversMostOfTheLipIsNotAPencilLine() {
        assertEquals(MoustacheShape.CLASSIC, gokulZones.moustacheShape())
        // a light, thin one still is
        assertEquals(MoustacheShape.PENCIL, gokulZones.copy(upperLipTone = 0.55f).moustacheShape())
    }

    @Test
    fun aFaceModelUnsureOfNoBeardDoesNotTakeAwayTheJawBeard() {
        val r = PhotoBeard.read(jawBeard)
        assert(r.chin >= 0.4f && r.jaw in 0.5f..0.85f && r.cheeks < 0.4f) { r.toString() }
        val spec = CustomCompanionSpec(facialHair = FacialHairStyle.SHORT_BOXED_BEARD, lookShapes = jawBeard)
        val unsure = PhotoBeard.decide(spec, gokulZones, modelFacial = "none", modelSure = 0.41f, keepTraced = false)
        assertEquals(BeardStyle.SHORT, unsure.beardStyle)
        assertEquals(MoustacheShape.CLASSIC, unsure.moustacheShape)
        // a sure "no beard" still keeps it to the chin (v10.97.8)
        val sure = PhotoBeard.decide(spec, gokulZones, modelFacial = "none", modelSure = 0.7f, keepTraced = false)
        assertEquals(BeardStyle.CIRCLE, sure.beardStyle)
    }

    @Test
    fun aTracedBeardIsDrawnAsThePhotosOwnShapeLikeTheOldBuild() {
        val spec = CustomCompanionSpec(facialHair = FacialHairStyle.SHORT_BOXED_BEARD, lookShapes = jawBeard)
        val fitted = PhotoBeard.decide(spec, gokulZones, modelFacial = "none", modelSure = 0.41f)
        assertEquals(null, fitted.beardStyle)
        assertEquals(FacialHairStyle.SHORT_BOXED_BEARD, fitted.facialHair)

        // the quick check offers it as "Like my photo"; pressing Done keeps it
        val guess = PhotoChoices.guess(fitted)
        assertEquals(null, guess.beard)
        assertEquals(null, guess.applyTo(fitted, guess).beardStyle)
        // picking a style draws that style
        assertEquals(BeardStyle.FULL, guess.copy(beard = BeardStyle.FULL).applyTo(fitted, guess).beardStyle)
        // changing only the moustache keeps the photo's own beard and swaps just the moustache
        val thick = guess.copy(moustache = MoustacheShape.THICK).applyTo(fitted, guess)
        assertEquals(null, thick.beardStyle)
        assertEquals(MoustacheShape.THICK, thick.moustacheShape)
        assertEquals(true, thick.ownMoustache)
        // and it survives saving
        assertEquals(true, CustomCompanionSpec.fromJson(thick.toJson())?.ownMoustache)
        // picking a style afterwards draws the style with its own moustache again
        assertEquals(false, guess.copy(beard = BeardStyle.FULL, moustache = MoustacheShape.THICK).applyTo(fitted, guess).ownMoustache)
        // a colour change on the photo beard still falls back to the style the photo reads as
        assertEquals(BeardStyle.SHORT, guess.copy(beardTone = BeardTone.WHITE).applyTo(fitted, guess).beardStyle)
    }

    @Test
    fun noTraceMeansAPickedStyle() {
        val spec = CustomCompanionSpec(facialHair = FacialHairStyle.GOATEE_SOUL)
        val fitted = PhotoBeard.decide(spec, gokulZones, modelFacial = "beard", modelSure = 0.8f)
        assertEquals(BeardStyle.CIRCLE, fitted.beardStyle)
    }

    @Test
    fun aClearMoustacheIsKeptWhenTheFirstFitSaidClean() {
        // the man on the phone: dark upper lip, bare chin, the face model says moustache
        val lip = BeardZones(upperLip = 0.68f, chin = 0.45f, jawSides = 0.3f, cheeks = 0.1f, upperLipTone = 0.56f, chinTone = 1.00f)
        val spec = CustomCompanionSpec(facialHair = FacialHairStyle.NONE)
        val fit = PhotoBeard.decide(spec, lip, modelFacial = "moustache", modelSure = 0.35f)
        assertEquals(BeardStyle.NONE, fit.beardStyle)
        assertEquals(true, fit.moustacheShape != MoustacheShape.NONE)
        // a shadow under the nose with the model sure of a clean face stays clean
        assertEquals(MoustacheShape.NONE, PhotoBeard.decide(spec, lip, modelFacial = "none", modelSure = 0.85f).moustacheShape)
    }

    @Test
    fun moustacheEndsReadFromThePhoto() {
        val dark = BeardZones(upperLip = 0.97f, chin = 0.2f, jawSides = 0.3f, cheeks = 0.1f, upperLipTone = 0.42f, chinTone = 0.88f)
        // tips curling up onto bare cheek: handlebar
        assertEquals(MoustacheShape.HANDLEBAR, dark.copy(upTips = 0.5f, aboveTips = 0.95f).moustacheShape())
        // a beard high on the cheeks darkens the same spot, but there is no bare cheek above it: not a handlebar
        assertEquals(MoustacheShape.THICK, dark.copy(upTips = 0.5f, aboveTips = 0.55f).moustacheShape())
        // ends hanging beside the lips over a bare chin: retro
        assertEquals(MoustacheShape.RETRO, dark.copy(droopTips = 0.5f).moustacheShape())
        // the same dark sides with a bearded chin are the beard, not a droop
        assertEquals(MoustacheShape.THICK, dark.copy(droopTips = 0.5f, chinTone = 0.4f).moustacheShape())
        // one shadowed corner is not enough: both ends must be dark (the lighter one counts)
        assertEquals(MoustacheShape.THICK, dark.copy(droopTips = 0.9f).moustacheShape())
    }

    @Test
    fun fullAndGreyBeardsKeepTheirStyle() {
        val full = LookShapes(
            version = 4,
            beard = listOf(ShapePath(listOf(-0.95f, 0.70f, 0.95f, 0.70f, 0.95f, 1.8f, -0.95f, 1.8f))),
            beardTraced = true,
        )
        val spec = CustomCompanionSpec(facialHair = FacialHairStyle.FULL_BEARD_MADRAS, lookShapes = full)
        assertEquals(BeardStyle.FULL, PhotoBeard.decide(spec, gokulZones, modelFacial = "beard", modelSure = 0.9f).beardStyle)
        // a grey short beard keeps its style too
        val grey = PhotoBeard.decide(CustomCompanionSpec(facialHair = FacialHairStyle.SHORT_BOXED_BEARD, lookShapes = jawBeard.copy(silverBeard = true)),
            gokulZones, modelFacial = "beard", modelSure = 0.9f)
        assertEquals(BeardStyle.SHORT, grey.beardStyle)
    }
}
