package com.combo.monkeycompanion.visits

import android.graphics.Bitmap
import android.graphics.Canvas
import com.combo.monkeycompanion.character.CharacterRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** v10.90.8: a ✨ Superpower visit plays the sender's real power, the one they picked. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class VisitPowerShowTest {
    private fun msg(kind: VisitKind, character: String = "monkey", power: String? = null) =
        VisitMessage(42L, "maya", character, kind.actionLabel, kind, power = power)

    @Test fun pickedPowerIsPlayedAndUnknownFallsBackToTheFirst() {
        val monkey = CharacterRegistry.byId("monkey")!!
        val powers = VisitPowerShow.sendable(monkey)
        assertTrue(powers.isNotEmpty())
        val last = powers.last()
        assertEquals(last.id, VisitPowerShow.of(msg(VisitKind.POWER, power = last.id))!!.power.id)
        assertEquals(powers.first().id, VisitPowerShow.of(msg(VisitKind.POWER, power = "nope"))!!.power.id)
        assertEquals(powers.first().id, VisitPowerShow.of(msg(VisitKind.POWER))!!.power.id)
    }

    @Test fun onlySuperpowerVisitsGetAShowAndItLastsTheWholeRoutine() {
        assertNull(VisitPowerShow.of(msg(VisitKind.CRACK)))
        assertNull(VisitPowerShow.durationMs(msg(VisitKind.DANCE)))
        val ms = VisitPowerShow.durationMs(msg(VisitKind.POWER))
        assertNotNull(ms)
        assertTrue("long enough to see the power: $ms", ms!! >= 2_000L)
    }

    @Test fun idsAreCleaned() {
        assertEquals("rocket", VisitPowerShow.cleanId(" rocket "))
        assertNull(VisitPowerShow.cleanId("Rocket!"))
        assertNull(VisitPowerShow.cleanId(""))
        assertNull(VisitPowerShow.cleanId(null))
    }

    @Test fun everyCharactersPowerDrawsWithoutCrashing() {
        val bmp = Bitmap.createBitmap(540, 1100, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        for (ch in CharacterRegistry.all) for (pw in VisitPowerShow.sendable(ch)) {
            val m = msg(VisitKind.POWER, ch.id, pw.id)
            val show = VisitPowerShow.of(m) ?: continue
            val total = VisitPowerShow.durationMs(m)!!
            var t = 0L
            while (t <= total) { show.draw(c, 540f, 1100f, t, 2f); t += 120L }
        }
    }
}
