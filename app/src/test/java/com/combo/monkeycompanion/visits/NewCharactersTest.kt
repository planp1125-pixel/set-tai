package com.combo.monkeycompanion.visits

import android.graphics.Bitmap
import android.graphics.Canvas
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.Signatures
import com.combo.monkeycompanion.character.AutoAnna
import com.combo.monkeycompanion.character.Bubbu
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.character.Camo
import com.combo.monkeycompanion.character.Clucky
import com.combo.monkeycompanion.character.Paati
import com.combo.monkeycompanion.character.Tavvu
import com.combo.monkeycompanion.character.Wear
import com.combo.monkeycompanion.engine.CharacterProfiles
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.ChameleonArt
import com.combo.monkeycompanion.rig.FunFx
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.rig.ScreenFx
import com.combo.monkeycompanion.v5.ClipLines
import com.combo.monkeycompanion.world.Population
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

/** v10.127 Paati, Auto Anna, Bubbu, Tavvu and Clucky: known everywhere, and every power draws on the whole screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class NewCharactersTest {
    private val both = listOf(Paati, AutoAnna, Bubbu, Tavvu, Clucky, Camo)

    @Test fun theyAreKnownEverywhere() {
        assertSame(Paati, CharacterRegistry.byId("grandma")); assertSame(AutoAnna, CharacterRegistry.byId("auto anna"))
        for (c in both) {
            assertTrue(c.id in Population.allIds); assertEquals(c.id, CharacterProfiles.of(c).id)
            assertEquals(c.name, Population.displayName(c.id))
            assertNotNull(Signatures.intro(c.id)); assertNotNull(Signatures.exit(c.id))
            assertTrue(ClipLines.pool(c.id) !== ClipLines.custom)
            assertEquals(if (c === Camo) 4 else 3, c.powers.size); assertSame(c.powers.first(), c.signaturePower)
        }
    }

    @Test fun everyPowerDrawsInEveryPhase() {
        val c = Canvas(Bitmap.createBitmap(540, 1100, Bitmap.Config.ARGB_8888)); val fx = ScreenFx()
        for (ch in both) for (pw in ch.powers) {
            fx.powerId = pw.id
            val plan = pw.plan(0.3f, 0f, false, Random(5)); assertTrue(pw.id, plan.any { FunFx.handles(pw.id, it.phase) })
            for (step in plan) { var k = 0f; while (k <= 1f) { if (fx.wants(step.phase, pw)) fx.draw(c, 540f, 1100f, step.phase, k, k * step.secs, false, 160f, 1000f, 150f, 900f, 2f, 170f, 880f, 1); k += 0.04f } }
        }
    }

    @Test fun autoAnnaNeverLeavesHisSeat() {
        for (s in MonkeyState.entries) {
            val p = Pose(); p.reset(); val a = AnimContext(); a.stateSecs = 0.7f
            if (s == MonkeyState.POWER) { a.power = AutoAnna.powers[0]; a.powerPhase = PowerPhase.POSE; a.powerK = 0.5f }
            AutoAnna.fill(p, s, 0.7f, 0.7f, a, Wear(AutoAnna))
            assertTrue("$s", p.armRRaise <= 58f && p.skate == 0f && kotlin.math.abs(p.bodyRot) <= 14f)
        }
    }

    @Test fun camoIsOftenGlassAndHisLightsCanBeSwitchedOff() {
        val see = listOf(ChameleonArt.GLASS, ChameleonArt.GLASS_LIGHTS)
        val glass = (0 until 120).count { Camo.styleFor(MonkeyState.IDLE, it.toFloat(), true, true) in see }
        assertTrue("glass for $glass of 120 seconds", glass >= 48)
        for (s in MonkeyState.entries) for (i in 0..40) {
            assertTrue(Camo.styleFor(s, i * 3f, false, true) in listOf(ChameleonArt.GLASS, ChameleonArt.FULL))
            assertTrue(Camo.styleFor(s, i * 3f, true, false) !in see)
        }
    }

    @Test fun hisShortCutCrossesTheScreen() {
        val legs = AutoAnna.powers[0].plan(0.5f, 0f, false, Random(1)).filter { it.phase == PowerPhase.FLY }
        assertTrue(legs.count { it.tx < 0.15f } >= 2 && legs.count { it.tx > 0.85f } >= 2)
        assertEquals(0f, legs.last().ty, 0.001f)
    }
}
