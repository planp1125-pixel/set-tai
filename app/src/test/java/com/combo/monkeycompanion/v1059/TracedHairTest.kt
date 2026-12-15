package com.combo.monkeycompanion.v1059

import com.combo.monkeycompanion.character.CustomCompanionSpec
import com.combo.monkeycompanion.character.HairStyle
import com.combo.monkeycompanion.character.HairTrace
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** v10.59: the traced hair outline is saved, loaded and shared with the character. */
@RunWith(RobolectricTestRunner::class)
class TracedHairTest {
    private val trace = HairTrace(List(HairTrace.POINTS) { it * 0.03f }, 0.6f, 0.2f, 1.2f)

    @Test fun traceSurvivesEncodeAndDecode() {
        val back = HairTrace.decode(trace.encode())!!
        assertEquals(trace.crown.size, back.crown.size)
        assertEquals(0.36f, back.crown.last(), 0.001f)
        assertEquals(0.6f, back.fringeLeft, 0.001f)
        assertEquals(1.2f, back.sideLength, 0.001f)
        assertFalse(back.bald)
    }

    @Test fun badTextIsIgnored() {
        assertNull(HairTrace.decode(""))
        assertNull(HairTrace.decode("1,2,3"))
        assertTrue(HairTrace(List(HairTrace.POINTS) { 0f }, 0f, 0f, 0f).bald)
    }

    @Test fun specKeepsTracedHair() {
        val spec = CustomCompanionSpec(hairStyle = HairStyle.TRACED, hairTrace = trace.encode())
        val back = CustomCompanionSpec.fromJson(spec.toJson())!!
        assertEquals(HairStyle.TRACED, back.hairStyle)
        assertEquals(trace.encode(), back.hairTrace)
    }
}

/** v10.61: beard zones from the segmentation model pick the beard style. */
class BeardZonesTest {
    @Test fun zonesPickTheRightBeard() {
        val z = com.combo.monkeycompanion.character.BeardZones::class
        assertNotNull(z)
        fun style(lip: Float, chin: Float, jaw: Float, cheeks: Float) =
            com.combo.monkeycompanion.character.BeardZones(lip, chin, jaw, cheeks).style()
        assertEquals(com.combo.monkeycompanion.character.FacialHairStyle.NONE, style(0.05f, 0.05f, 0.05f, 0.05f))
        assertEquals(com.combo.monkeycompanion.character.FacialHairStyle.GOATEE_SOUL, style(0.6f, 0.7f, 0.2f, 0.1f))
        assertEquals(com.combo.monkeycompanion.character.FacialHairStyle.SHORT_BOXED_BEARD, style(0.6f, 0.7f, 0.6f, 0.2f))
        assertEquals(com.combo.monkeycompanion.character.FacialHairStyle.FULL_BEARD_MADRAS, style(0.8f, 0.8f, 0.8f, 0.7f))
        assertEquals(com.combo.monkeycompanion.character.FacialHairStyle.MOUSTACHE_CLASSIC, style(0.6f, 0.1f, 0.05f, 0.05f))
    }
}
