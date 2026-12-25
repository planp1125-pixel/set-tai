package d5

import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.SigFade
import com.combo.monkeycompanion.brain.Signatures
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.Pose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v10.106 signature intros and exits: every built-in character has both, they stay short, an exit ends with the body
 * gone, an intro ends with it fully there, and every leg poses without NaNs.
 */
class SignatureShowTest {
    private val ids = CharacterRegistry.all.map { it.id }

    @Test fun everyCharacterHasAnIntroAndAnExit() {
        assertEquals(ids.toSet(), Signatures.ids)
        for (id in ids) {
            assertNotNull("intro for $id", Signatures.intro(id))
            assertNotNull("exit for $id", Signatures.exit(id))
            assertTrue("goodbye lines for $id", Signatures.byeLines(id).isNotEmpty())
        }
        assertEquals(null, Signatures.intro("custom_123"))
    }

    @Test fun theyStayShortAndNeverShowInTheMenu() {
        for (id in ids) for (show in listOf(Signatures.intro(id)!!, Signatures.exit(id)!!)) {
            val secs = show.totalSecs
            assertTrue("${show.id} is ${secs}s", secs in 1.5f..Signatures.MAX_SECS)
            assertTrue(show.id.startsWith("sig_"))
            assertTrue(!show.randomPick && show.crashChance == 0f)
            val ch = CharacterRegistry.byId(id)!!
            assertTrue("${show.id} must not be in the power menu", ch.powers.none { it === show })
        }
    }

    private fun poseAt(id: String, exit: Boolean, legIndex: Int, k: Float): Pose {
        val ch = CharacterRegistry.byId(id)!!
        val show = if (exit) Signatures.exit(id)!! else Signatures.intro(id)!!
        val legs = show.legs(0.3f)
        val leg = legs[legIndex]
        val ac = AnimContext()
        ac.power = leg.source ?: show; ac.powerPhase = leg.phase; ac.powerK = if (leg.source != null) leg.mapK(k) else k
        ac.sig = leg; ac.sigK = k; ac.sigFade = leg.fadeAt(k)
        val p = Pose(); p.reset()
        ch.fill(p, MonkeyState.POWER, 3f + k, legs.take(legIndex).sumOf { it.secs.toDouble() }.toFloat() + k * leg.secs, ac, CharacterRegistry.wear(ch))
        return p
    }

    @Test fun exitsEndGoneIntrosEndThere() {
        for (id in ids) {
            val ex = Signatures.exit(id)!!.legs(0.3f)
            val endEx = poseAt(id, true, ex.size - 1, 0.995f)
            assertTrue("$id exit should end with the body gone (fade ${endEx.fade})", endEx.fade < 0.08f)
            val intro = Signatures.intro(id)!!.legs(0.3f)
            val endIn = poseAt(id, false, intro.size - 1, 0.99f)
            assertTrue("$id intro should end fully visible (fade ${endIn.fade})", endIn.fade > 0.9f)
            assertTrue("$id intro must not end hidden", intro.last().fade != SigFade.HIDDEN && intro.last().fade != SigFade.OUT)
        }
    }

    @Test fun everyLegPosesCleanly() {
        for (id in ids) for (exit in listOf(false, true)) {
            val legs = (if (exit) Signatures.exit(id)!! else Signatures.intro(id)!!).legs(0.7f)
            for (i in legs.indices) for (k in floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
                val p = poseAt(id, exit, i, k)
                for (v in floatArrayOf(p.bodyX, p.bodyY, p.armLRaise, p.armRRaise, p.armLElbow, p.armRElbow, p.headRot, p.fade, p.squashX, p.squashY, p.spinX))
                    assertTrue("$id ${if (exit) "exit" else "intro"} leg $i k $k gives $v", v.isFinite())
            }
            // arriving / leaving legs that move the body only move it on the floor line or up (never below the floor)
            for (l in legs) if (!l.ty.isNaN()) assertTrue(l.ty in 0f..1f)
            if (exit) assertTrue("$id exit: the last leg fades or poofs", legs.last().fade == SigFade.OUT || legs.last().kind == com.combo.monkeycompanion.brain.SigPose.POOF)
            assertTrue(legs.all { it.phase != PowerPhase.CRASH })
        }
    }
}
