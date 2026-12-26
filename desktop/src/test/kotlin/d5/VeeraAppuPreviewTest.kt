package d5

import android.graphics.Canvas
import com.combo.monkeycompanion.brain.KamburangPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.brain.ZeroGPower
import com.combo.monkeycompanion.character.Appu
import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.character.Veera
import com.combo.monkeycompanion.engine.CharacterProfiles
import com.combo.monkeycompanion.engine.swipe.SwipeTravel
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.MonkeyRig
import com.combo.monkeycompanion.rig.Pose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.random.Random

/**
 * v10.109 Veera the silambam girl and Astro Appu the zero-gravity kid astronaut: registered with their own powers and
 * swipe moves, Veera's kambu is drawn in her hand (and goes up into the air only for the boomerang), its angle never
 * jumps (arms keep continuous angles), Appu hovers off the floor, and both stay inside a generous overlay window.
 */
class VeeraAppuPreviewTest {
    @Test fun registeredWithTheirOwnPowers() {
        assertSame(Veera, CharacterRegistry.byId("veera")); assertSame(Veera, CharacterRegistry.byId("silambam girl"))
        assertSame(Appu, CharacterRegistry.byId("astro")); assertSame(Appu, CharacterRegistry.byId("Astro Appu")); assertSame(Appu, CharacterRegistry.byId("astronaut"))
        assertEquals(listOf("kamburang", "firering", "whirlwind", "salute"), Veera.powers.map { it.id })
        assertEquals(listOf("zerog", "flagplant", "spacewalk"), Appu.powers.map { it.id })
        assertSame(KamburangPower, Veera.signaturePower); assertSame(ZeroGPower, Appu.signaturePower)
        for (c in listOf<Character>(Veera, Appu)) for (p in c.powers) assertTrue(p.plan(0.5f, 0.5f, false, Random(1)).sumOf { it.secs.toDouble() } in 2.0..11.0)
        assertEquals("veera", CharacterProfiles.of(Veera).id); assertEquals("astro", CharacterProfiles.of(Appu).id)
        assertEquals(SwipeTravel.Style.VAULT, SwipeTravel.styleFor("veera", false))
        assertEquals(SwipeTravel.Style.FLOAT, SwipeTravel.styleFor("astro", false))
    }

    private fun pose(c: Character, st: MonkeyState, t: Float, stt: Float = t, power: Superpower? = null, phase: PowerPhase = PowerPhase.POSE, k: Float = 0f): Pose {
        val ac = AnimContext(); ac.power = power; ac.powerPhase = phase; ac.powerK = k
        val p = Pose(); p.reset(); c.fill(p, st, t, stt, ac, CharacterRegistry.wear(c)); return p
    }

    @Test fun theKambuStaysInHerHandUntilSheThrowsIt() {
        assertEquals(Veera.GRIP_PLANTED, pose(Veera, MonkeyState.IDLE, 3f).kbGrip)
        assertEquals(Veera.GRIP_SHOULDER, pose(Veera, MonkeyState.WALK, 3f).kbGrip)
        assertEquals(Veera.GRIP_BOTH, pose(Veera, MonkeyState.POWER, 3f, power = KamburangPower, phase = PowerPhase.CHARGE, k = 0.08f).kbGrip)
        assertEquals(Veera.GRIP_NONE, pose(Veera, MonkeyState.POWER, 3f, power = KamburangPower, phase = PowerPhase.CHARGE, k = 0.5f).kbGrip)   // flying round the screen
        assertEquals(Veera.GRIP_RIGHT, pose(Veera, MonkeyState.POWER, 3f, power = KamburangPower, phase = PowerPhase.CHARGE, k = 0.9f).kbGrip)  // caught
        // the stick angle is a unit vector
        val p = pose(Veera, MonkeyState.DANCE, 4f, 1.5f); assertEquals(1f, p.kbS * p.kbS + p.kbC * p.kbC, 0.001f)
    }

    @Test fun armAnglesNeverJumpAcrossTheHip() {
        // an arm going over her head must not wrap from +180 to -180 between frames (blending would swing it down)
        for (c in listOf<Character>(Veera)) {
            var prev = Float.NaN
            var t = 0f
            while (t < Veera.ROUND_SECS) {
                val r = pose(c, MonkeyState.DANCE, 3f + t, t).armRRaise
                val cut = (t % 3f) < 0.05f   // the routine switches moves every 3 s (the host blends those)
                if (!prev.isNaN() && !cut) assertTrue("raise jumped $prev -> $r at $t", abs(r - prev) < 120f)
                prev = r; t += 1f / 60f
            }
        }
    }

    @Test fun appuHoversOffTheFloor() {
        var t = 0f
        while (t < 10f) { assertTrue(pose(Appu, MonkeyState.IDLE, t).bodyY < -10f); t += 0.25f }
        val zg = pose(Appu, MonkeyState.POWER, 3f, power = ZeroGPower, phase = PowerPhase.CHARGE, k = 0.5f)
        assertTrue(zg.zgBubble > 0.9f)
        assertTrue(atan2(zg.flipS, zg.flipC) != 0f)   // tumbling
    }

    /** How far ink spills past the overlay window (96 x 118 dp, feet 7 dp above its bottom), in dp: left, top, right. */
    private fun spill(c: Character, p: Pose, t: Float): FloatArray {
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

    @Test fun theyStayNearTheirWindow() {
        val worst = HashMap<String, Float>()
        for (c in listOf<Character>(Veera, Appu)) {
            val shots = mutableListOf<Pair<String, Pose>>()
            for (st in listOf(MonkeyState.IDLE, MonkeyState.WALK, MonkeyState.TALKING, MonkeyState.WAVE))
                for (t in floatArrayOf(0.3f, 1.1f, 2.7f, 4.2f, 9.6f, 12.4f)) shots += "$st@$t" to pose(c, st, t)
            var x = 0f
            while (x < 12f) { shots += "DANCE@$x" to pose(c, MonkeyState.DANCE, 3f + x, x); x += 0.2f }
            for (pw in c.powers) for (k in floatArrayOf(0.1f, 0.3f, 0.5f, 0.7f, 0.9f)) {
                shots += "${pw.id}@$k" to pose(c, MonkeyState.POWER, 1.7f + k, power = pw, phase = PowerPhase.CHARGE, k = k)
                shots += "${pw.id}@$k pose" to pose(c, MonkeyState.POWER, 1.7f + k, power = pw, phase = PowerPhase.POSE, k = k)
            }
            for ((label, p) in shots) {
                val s = spill(c, p, 2f)
                val m = maxOf(s[0], s[1], s[2])
                if (m > (worst[c.id] ?: -99f)) worst[c.id] = m
                // a stick tip or a glove may graze the edge, never more
                assertTrue("${c.id} $label spills ${s.toList()}", s[0] <= 2f && s[1] <= 2f && s[2] <= 2f)
            }
        }
        println("worst spill (dp): $worst")
    }
}
