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
        val unsure = PhotoBeard.decide(spec, gokulZones, modelFacial = "none", modelSure = 0.41f)
        assertEquals(BeardStyle.SHORT, unsure.beardStyle)
        assertEquals(MoustacheShape.CLASSIC, unsure.moustacheShape)
        // a sure "no beard" still keeps it to the chin (v10.97.8)
        val sure = PhotoBeard.decide(spec, gokulZones, modelFacial = "none", modelSure = 0.7f)
        assertEquals(BeardStyle.CIRCLE, sure.beardStyle)
    }
}
