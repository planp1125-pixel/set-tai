package d5

import android.graphics.Canvas
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.RopeShowPower
import com.combo.monkeycompanion.brain.Signatures
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.character.Tara
import com.combo.monkeycompanion.engine.CharacterProfiles
import com.combo.monkeycompanion.engine.rope.RopeFeel
import com.combo.monkeycompanion.engine.rope.TaraRope
import com.combo.monkeycompanion.engine.swipe.SwipeTravel
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.MonkeyRig
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.rig.TaraRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * v10.110 Tightrope Tara: registered with her powers, intro / exit and swipe; her rope's physics keeps her on it however
 * hard it is shaken (her lean is capped, she never leaves it without a push), a flip's push launches her and she lands
 * back on it; the rope settles to rest; and her body stays near her window.
 */
class TaraPreviewTest {
    @Test fun registeredWithHerPowers() {
        assertSame(Tara, CharacterRegistry.byId("tara")); assertSame(Tara, CharacterRegistry.byId("Tightrope Tara")); assertSame(Tara, CharacterRegistry.byId("rope girl"))
        assertEquals(listOf("ropeshow", "ropeflip", "ropekambu", "ropedance"), Tara.powers.map { it.id })
        assertSame(RopeShowPower, Tara.signaturePower)
        for (p in Tara.powers) assertTrue(p.plan(0.5f, 0.5f, false, Random(1)).sumOf { it.secs.toDouble() } in 2.0..13.0)
        assertEquals("tara", CharacterProfiles.of(Tara).id)
        assertEquals(SwipeTravel.Style.ROPE_HOP, SwipeTravel.styleFor("tara", false))
        assertNotNull(Signatures.intro("tara")); assertNotNull(Signatures.exit("tara"))
    }

    private fun rope(): TaraRope = TaraRope(1080f, 3f).also { it.tx = 540f; it.settle(); it.u = it.heightAt(it.tx) + it.give }

    @Test fun shakingTheRopeNeverThrowsHerOff() {
        val r = rope()
        var t = 0f; var worstLean = 0f; var worstGap = 0f
        while (t < 10f) {
            // a finger yanking the rope up and down hard near the left, then flicks
            if (t < 6f) r.grab(240f, 120f * sin(t * 2f * PI.toFloat() * 2.6f), 1f) else r.release()
            if (t in 7f..7.02f) r.flick(860f, -4000f)
            r.step(1f / 60f)
            assertFalse("thrown off at $t", r.airborne)
            worstLean = maxOf(worstLean, abs(r.error))
            worstGap = maxOf(worstGap, abs(r.u - r.give - r.heightAt(r.tx)))
            t += 1f / 60f
        }
        assertTrue("lean $worstLean", worstLean <= TaraRope.MAX_LEAN + 0.01f)
        assertTrue("her body left her feet by $worstGap px", worstGap < 60f * 3f)
        // and it all settles back down
        repeat(60 * 20) { r.step(1f / 60f) }
        assertTrue("still moving ${r.motion}", r.motion < 0.05f)
        assertTrue(abs(r.heightAt(r.tx) - r.restHeight(r.tx)) < 4f * 3f)
    }

    @Test fun aFlipLaunchesHerAndSheLandsBackOnTheRope() {
        val r = rope()
        val beat = Tara.Beat()
        var t = 0f; var flew = false; var landedAt = -1f
        while (t < Tara.FLIP_SECS + 1f) {
            val k = (t / Tara.FLIP_SECS).coerceAtMost(1f)
            Tara.beat(beat, MonkeyState.POWER, t, t, com.combo.monkeycompanion.brain.RopeFlipPower, PowerPhase.POSE, k)
            r.push = beat.push; r.launch = beat.launch; r.airborneHeld = beat.hold; r.pushRelease = beat.release
            r.step(1f / 60f)
            if (r.airborne) flew = true else if (flew && landedAt < 0f) landedAt = t
            t += 1f / 60f
        }
        assertTrue(flew)
        assertTrue("landed at $landedAt", landedAt in (Tara.FLIP_DOWN * Tara.FLIP_SECS - 0.25f)..(Tara.FLIP_DOWN * Tara.FLIP_SECS + 0.35f))
    }

    @Test fun tiltingThePhoneMovesUpright() {
        val r = rope(); r.tilt = 0.3f
        repeat(60 * 8) { r.step(1f / 60f) }
        assertEquals(-0.3f, r.lean, 0.08f)   // she leans to stay level with the real world
    }

    private fun pose(st: MonkeyState, t: Float, stt: Float = t, power: Superpower? = null, phase: PowerPhase = PowerPhase.POSE, k: Float = 0f, f: RopeFeel? = null): Pose {
        val ac = AnimContext(); ac.power = power; ac.powerPhase = phase; ac.powerK = k; ac.rope = f
        val p = Pose(); p.reset(); Tara.fill(p, st, t, stt, ac, CharacterRegistry.wear(Tara)); return p
    }

    @Test fun herStatesOnTheRope() {
        assertEquals(Tara.GRIP_BACK, pose(MonkeyState.IDLE, 3f).kbGrip)
        val chance = Tara.bikeChance
        Tara.bikeChance = 0f
        assertEquals(Tara.GRIP_BOTH, pose(MonkeyState.WALK, 3f).kbGrip)   // the kambu held level as a pole
        Tara.bikeChance = 1f
        assertTrue(pose(MonkeyState.WALK, 3f).trBike > 0.9f)               // some walks are bike rides
        Tara.bikeChance = chance
        assertTrue(pose(MonkeyState.IDLE, 15f).trSit > 0.9f)              // sitting, legs dangling
        assertTrue(pose(MonkeyState.SLEEP, 4f).trLie > 0.9f)              // lying along the rope
        val air = pose(MonkeyState.POWER, 3f, power = com.combo.monkeycompanion.brain.RopeFlipPower, k = 0.33f)
        assertTrue(air.trAir > 0.9f)
        val p = pose(MonkeyState.POWER, 3f, power = com.combo.monkeycompanion.brain.RopeSilambamPower, k = 0.35f)
        assertEquals(1f, p.kbS * p.kbS + p.kbC * p.kbC, 0.001f)
        // a live rope: a shaken rope makes her lean and work for it
        val f = RopeFeel().apply { live = true; lean = 20f; err = 20f; effort = 1f }
        val w = pose(MonkeyState.IDLE, 3f, f = f)
        assertTrue(w.bodyRot > 10f && w.trWobble > 0.9f)
    }

    /** How far ink spills past the overlay window (96 x 118 dp, feet 7 dp above its bottom), in dp: left, top, right. */
    private fun spill(p: Pose, t: Float): FloatArray {
        val d = 3f; val bw = 96 * d; val bh = 118 * d; val pad = 90 * d
        val img = BufferedImage((bw + 2 * pad).toInt(), (bh + 2 * pad).toInt(), BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        val r = TaraRenderer().also { it.wear = CharacterRegistry.wear(Tara); it.drawLocalRope = false }
        val rig = MonkeyRig()
        rig.layout(p, pad + bw / 2f, pad + bh - 7 * d, 0.66f * d * CharacterProfiles.of(Tara).drawScale, 1f)
        r.draw(Canvas(g), rig, p, t)
        g.dispose()
        var minX = img.width; var minY = img.height; var maxX = 0
        for (y in 0 until img.height) for (x in 0 until img.width) if ((img.getRGB(x, y) ushr 24) > 40) { if (x < minX) minX = x; if (x > maxX) maxX = x; if (y < minY) minY = y }
        return floatArrayOf((pad - minX) / d, (pad - minY) / d, (maxX - pad - bw) / d)
    }

    @Test fun sheStaysNearHerWindow() {
        val shots = mutableListOf<Pair<String, Pose>>()
        for (st in listOf(MonkeyState.IDLE, MonkeyState.WALK, MonkeyState.TALKING, MonkeyState.WAVE, MonkeyState.SLEEP))
            for (t in floatArrayOf(0.3f, 2.7f, 5.8f, 12.4f, 15f, 20f)) shots += "$st@$t" to pose(st, t)
        var x = 0f
        while (x < Tara.DANCE_SECS) { shots += "DANCE@$x" to pose(MonkeyState.DANCE, 3f + x, x); x += 0.2f }
        for (pw in Tara.powers) for (k in floatArrayOf(0.1f, 0.3f, 0.5f, 0.7f, 0.9f)) {
            shots += "${pw.id}@$k" to pose(MonkeyState.POWER, 1.7f + k, power = pw, phase = PowerPhase.CHARGE, k = k)
            shots += "${pw.id}@$k pose" to pose(MonkeyState.POWER, 1.7f + k, power = pw, phase = PowerPhase.POSE, k = k)
        }
        var worst = 0f
        for ((label, p) in shots) {
            val s = spill(p, 2f)
            // arms out for balance and the kambu spinning may reach a little past the edge (her flight leaves the window on purpose)
            if (label.startsWith("ropeflip") || label.startsWith("ropeshow")) continue
            worst = maxOf(worst, s[0], s[1], s[2])
            assertTrue("$label spills ${s.toList()}", s[0] <= 14f && s[1] <= 14f && s[2] <= 14f)
        }
        println("Tara worst spill (dp): $worst")
    }
}
