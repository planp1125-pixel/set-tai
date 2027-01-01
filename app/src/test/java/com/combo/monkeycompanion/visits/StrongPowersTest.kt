package com.combo.monkeycompanion.visits

import android.graphics.Bitmap
import android.graphics.Canvas
import com.combo.monkeycompanion.brain.CartoonShowPower
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.rig.BoostFx
import com.combo.monkeycompanion.rig.ScreenFx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

/** v10.125 the weak powers made strong: full-screen effects, travelling powers, moves, and Billa & Chittu's show. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class StrongPowersTest {
    private val upgraded = listOf(
        "bubbleshow", "tailsplash", "pearlglow", "kickflip", "grind", "boardspin", "letter", "keekee_song", "feather_spin",
        "hattip", "lean", "firering", "whirlwind", "natyashow", "mirrorclones", "spacewalk", "flagplant", "rocket_feet",
        "transform_glitch", "lamp_hop", "smoke_swirl", "fall_apart", "head_toss", "petal_shower", "colour_twirl", "lampflash",
        "glowheart", "angelheal", "halospin", "colourshow", "shadowclone", "seethrough", "nightride", "clumsy_spin", "confetti",
    )

    @Test fun everyUpgradedPowerDrawsOnTheWholeScreenInEveryPhaseOfItsPlan() {
        val bmp = Bitmap.createBitmap(540, 1100, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val fx = ScreenFx()
        val all = CharacterRegistry.all.flatMap { it.powers }.distinctBy { it.id }.associateBy { it.id }
        for (id in upgraded) {
            val pw = all[id]
            assertNotNull("no power $id", pw)
            val plan = pw!!.plan(0.3f, 0f, false, Random(5))
            assertTrue("$id has a full-screen phase", plan.any { fx.wants(it.phase, pw) && BoostFx.handles(id, it.phase) })
            fx.powerId = id
            for (step in plan) {
                if (!fx.wants(step.phase, pw)) continue
                var k = 0f
                while (k <= 1f) {
                    fx.draw(c, 540f, 1100f, step.phase, k, k * step.secs, false, 160f, 1000f, 150f, 900f, 2f, 170f, 880f, 1)
                    k += 0.05f
                }
            }
        }
    }

    @Test fun travellingPowersReallyGoAcrossTheScreen() {
        val all = CharacterRegistry.all.flatMap { it.powers }.distinctBy { it.id }.associateBy { it.id }
        for (id in listOf("grind", "rocket_feet", "nightride", "clumsy_spin")) {
            val plan = all.getValue(id).plan(0.2f, 0f, false, Random(1))
            val legs = plan.filter { it.phase == PowerPhase.FLY }
            assertTrue("$id flies", legs.isNotEmpty())
            assertTrue("$id covers the width", legs.maxOf { it.tx } - 0.2f > 0.5f || legs.any { it.tx > 0.8f })
            val secs = plan.sumOf { it.secs.toDouble() }
            assertTrue("$id lasts $secs s", secs in 2.0..9.0)
        }
    }

    @Test fun smallMovesStayHomeAndTheCartoonShowIsSendOnly() {
        for (ch in CharacterRegistry.all) for (pw in VisitPowerShow.sendable(ch)) assertFalse("${ch.id} sends move ${pw.id}", pw.isMove)
        val moves = CharacterRegistry.all.flatMap { it.powers }.filter { it.isMove }.map { it.id }.toSet()
        assertEquals(setOf("dancespin", "salute", "silkpop", "natyatwirl", "eureka", "spellsparks", "devjuggle"), moves)
        for (id in listOf("billa", "chittu")) {
            val ch = CharacterRegistry.byId(id)!!
            assertTrue(VisitPowerShow.sendable(ch).any { it.id == CartoonShowPower.id })
            assertFalse(ch.powers.any { it.id == CartoonShowPower.id })
        }
    }

    @Test fun theCartoonShowPlaysAWholeEpisodeOnTheFriendsScreen() {
        val m = VisitMessage(77L, "maya", "billa", "show", VisitKind.POWER, power = CartoonShowPower.id)
        assertNull(VisitPowerShow.of(m))
        val ms = VisitPowerShow.durationMs(m)
        assertNotNull(ms)
        assertTrue("an episode, not a blink: $ms", ms!! > 8_000L)
        val show = VisitCartoonShow.of(m)!!
        val bmp = Bitmap.createBitmap(1080, 2340, Bitmap.Config.ARGB_8888)   // a real phone screen
        val c = Canvas(bmp)
        val stage = com.combo.monkeycompanion.engine.show.EpisodeRenderer(com.combo.monkeycompanion.rig.BillaRenderer(), com.combo.monkeycompanion.rig.ChittuRenderer())
        val ep = com.combo.monkeycompanion.engine.show.Episodes.byIndex(77)
        var t = 0L
        while (t <= ms) {
            show.draw(c, 1080f, 2340f, t, 2.75f)
            stage.draw(c, ep, (t / 1000f).coerceAtMost(ep.total), 1080f, 2340f, 56f * 2.75f, 2.75f)   // fits without errors
            t += 400L
        }
        assertEquals(ms, VisitPowerShow.durationMs(m.copy()))
    }
}
