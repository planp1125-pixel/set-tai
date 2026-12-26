package d5

import android.graphics.Canvas
import com.combo.monkeycompanion.brain.ExperimentPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.SigPose
import com.combo.monkeycompanion.brain.Signatures
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.character.Professor
import com.combo.monkeycompanion.engine.CharacterProfiles
import com.combo.monkeycompanion.engine.swipe.SwipeTravel
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.MonkeyRig
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.rig.SignaturePoses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import kotlin.random.Random

/**
 * v10.112 Professor, the chemistry professor: registered with his own powers, intro, exit and fizz-jet swipe; the double-tap
 * experiment picks fire or coloured smoke; the blast leaves him sooty and frazzled; his body and flask stay inside the
 * overlay window (96 x 118 dp, feet 7 dp above its bottom). The effects (smoke cloud, flames, foam, bubbles) may reach past
 * it: those are drawn full-screen by ProfessorFx too.
 */
class ProfessorPreviewTest {
    private val c: Character = Professor

    @Test fun registeredWithHisOwnPowers() {
        assertSame(Professor, CharacterRegistry.byId("professor")); assertSame(Professor, CharacterRegistry.byId("Professor"))
        assertSame(Professor, CharacterRegistry.byId("chemistry professor"))
        assertEquals(listOf("experiment", "bubblebrew", "colourshow", "eureka"), c.powers.map { it.id })
        assertSame(ExperimentPower, c.signaturePower)
        for (p in c.powers) assertTrue(p.plan(0.5f, 0.5f, false, Random(1)).sumOf { it.secs.toDouble() } in 2.0..11.0)
        assertEquals("professor", CharacterProfiles.of(c).id)
        assertEquals(SwipeTravel.Style.FIZZ_JET, SwipeTravel.styleFor("professor", false))
        assertNotNull(Signatures.intro("professor")); assertNotNull(Signatures.exit("professor"))
        assertTrue(Signatures.intro("professor")!!.totalSecs <= Signatures.MAX_SECS && Signatures.exit("professor")!!.totalSecs <= Signatures.MAX_SECS)
    }

    @Test fun theExperimentIsFireOrSmoke() {
        val phases = (1..40).map { ExperimentPower.plan(0.5f, 0f, false, Random(it)).single().phase }.toSet()
        assertEquals(setOf(PowerPhase.CHARGE, PowerPhase.BREATH), phases)
        val fire = pose(MonkeyState.POWER, 3f, power = ExperimentPower, phase = PowerPhase.CHARGE, k = 0.38f)
        assertTrue(fire.pfFire > 0.5f && fire.pfSoot > 0.9f && fire.pfFrazzle > 0.5f && fire.pfSmoke < 0.01f)
        val smoke = pose(MonkeyState.POWER, 3f, power = ExperimentPower, phase = PowerPhase.BREATH, k = 0.38f)
        assertTrue(smoke.pfSmoke > 0.5f && smoke.pfSoot > 0.9f && smoke.pfFire < 0.01f)
        assertTrue(pose(MonkeyState.POWER, 3f, power = ExperimentPower, phase = PowerPhase.CHARGE, k = 0.1f).pfSoot < 0.01f)   // clean before the BOOM
        assertTrue(pose(MonkeyState.IDLE, 3f).pfSoot < 0.01f)
    }

    private fun pose(st: MonkeyState, t: Float, stt: Float = t, power: Superpower? = null, phase: PowerPhase = PowerPhase.POSE, k: Float = 0f): Pose {
        val ac = AnimContext(); ac.power = power; ac.powerPhase = phase; ac.powerK = k
        val p = Pose(); p.reset(); c.fill(p, st, t, stt, ac, CharacterRegistry.wear(c)); return p
    }

    /** How far ink spills past the overlay window, in dp: left, top, right (effects off: just him and his flask). */
    private fun spill(p: Pose, t: Float): FloatArray {
        p.pfSmoke = 0f; p.pfBoom = 0f; p.pfShards = 0f; p.pfFire = 0f; p.pfHairFire = 0f; p.pfBubbles = 0f; p.pfJet = 0f; p.pfFizz = minOf(p.pfFizz, 0.4f)
        p.pfShake = 0f; p.pfSoot = 0f; p.pfCough = 0f; p.pfBulb = 0f; p.pfGone = 0f
        val d = 3f; val bw = 96 * d; val bh = 118 * d; val pad = 90 * d
        val img = BufferedImage((bw + 2 * pad).toInt(), (bh + 2 * pad).toInt(), BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        val r = c.newRenderer().also { it.wear = CharacterRegistry.wear(c) }
        val rig = MonkeyRig()
        rig.layout(p, pad + bw / 2f, pad + bh - 7 * d, 0.66f * d * CharacterProfiles.of(c).drawScale, 1f)
        r.draw(Canvas(g), rig, p, t)
        g.dispose()
        var minX = img.width; var minY = img.height; var maxX = 0
        for (y in 0 until img.height) for (x in 0 until img.width) if ((img.getRGB(x, y) ushr 24) > 40) { if (x < minX) minX = x; if (x > maxX) maxX = x; if (y < minY) minY = y }
        return floatArrayOf((pad - minX) / d, (pad - minY) / d, (maxX - pad - bw) / d)
    }

    @Test fun heStaysInTheWindow() {
        val shots = mutableListOf<Pair<String, Pose>>()
        for (st in listOf(MonkeyState.IDLE, MonkeyState.WALK, MonkeyState.TALKING, MonkeyState.WAVE))
            for (t in floatArrayOf(0.3f, 1.1f, 2.7f, 4.2f, 6.4f, 7.5f, 10.4f, 13.5f, 14.6f)) shots += "$st@$t" to pose(st, t)
        var x = 0f
        while (x < 6f) { shots += "DANCE@$x" to pose(MonkeyState.DANCE, 3f + x, x); x += 0.2f }
        for (pw in c.powers) for (k in floatArrayOf(0.05f, 0.15f, 0.22f, 0.3f, 0.5f, 0.7f, 0.85f, 0.95f)) {
            shots += "${pw.id}@$k" to pose(MonkeyState.POWER, 1.7f + k, power = pw, phase = PowerPhase.CHARGE, k = k)
            shots += "${pw.id}@$k breath" to pose(MonkeyState.POWER, 1.7f + k, power = pw, phase = PowerPhase.BREATH, k = k)
            shots += "${pw.id}@$k pose" to pose(MonkeyState.POWER, 1.7f + k, power = pw, phase = PowerPhase.POSE, k = k)
        }
        for (kind in listOf(SigPose.PROF_POOF_IN, SigPose.PROF_GLASSES, SigPose.PROF_FIZZ, SigPose.PROF_POOF_OUT))
            for (k in floatArrayOf(0.1f, 0.3f, 0.5f, 0.7f, 0.9f)) {
                val p = pose(MonkeyState.IDLE, 2f + k); SignaturePoses.pose(p, c, kind, k, 2f + k, AnimContext()); shots += "sig$kind@$k" to p
            }
        val bad = mutableListOf<String>()
        for ((label, p) in shots) {
            val s = spill(p, 2f)
            if (!(s[0] <= 2f && s[1] <= 2f && s[2] <= 2f)) bad += "$label ${s.map { it.toInt() }}"
        }
        assertTrue("professor spills: $bad", bad.isEmpty())
    }
}
