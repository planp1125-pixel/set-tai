package d5

import android.graphics.Canvas
import com.combo.monkeycompanion.brain.GuardLightPower
import com.combo.monkeycompanion.brain.KaruppuThunderPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.NightRidePower
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.SigPose
import com.combo.monkeycompanion.brain.Signatures
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.character.KaavalVeeran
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
 * v10.111 Kaaval Veeran, the village night watchman: registered with his own powers, intro, exit and gallop swipe, his
 * lantern stays in a hand, Vellai the horse is under him only while he rides, and he (and she) stay inside the overlay
 * window (96 x 118 dp, feet 7 dp above its bottom), riding and rearing included.
 */
class KaavalPreviewTest {
    private val c: Character = KaavalVeeran

    @Test fun registeredWithHisOwnPowers() {
        assertSame(KaavalVeeran, CharacterRegistry.byId("kaaval")); assertSame(KaavalVeeran, CharacterRegistry.byId("Kaaval Veeran"))
        assertSame(KaavalVeeran, CharacterRegistry.byId("watchman")); assertSame(KaavalVeeran, CharacterRegistry.byId("kavalkaran"))
        assertEquals(listOf("guardlight", "patrol", "whistle", "nightride"), c.powers.map { it.id })
        assertSame(GuardLightPower, c.signaturePower)
        for (p in c.powers) assertTrue(p.plan(0.5f, 0.5f, false, Random(1)).sumOf { it.secs.toDouble() } in 2.0..11.0)
        assertEquals("kaaval", CharacterProfiles.of(c).id)
        assertEquals(SwipeTravel.Style.GALLOP, SwipeTravel.styleFor("kaaval", false))
        assertNotNull(Signatures.intro("kaaval")); assertNotNull(Signatures.exit("kaaval"))
    }

    private fun pose(st: MonkeyState, t: Float, stt: Float = t, power: Superpower? = null, phase: PowerPhase = PowerPhase.POSE, k: Float = 0f): Pose {
        val ac = AnimContext(); ac.power = power; ac.powerPhase = phase; ac.powerK = k
        val p = Pose(); p.reset(); c.fill(p, st, t, stt, ac, CharacterRegistry.wear(c)); return p
    }

    @Test fun vellaiIsThereOnlyWhileHeRides() {
        assertTrue(pose(MonkeyState.IDLE, 3f).kvRide < 0.5f)
        assertTrue(pose(MonkeyState.WALK, 3f).kvRide < 0.5f)
        assertTrue(pose(MonkeyState.DANCE, 3f, 1f).kvRide > 0.5f)
        val r = pose(MonkeyState.POWER, 3f, power = NightRidePower, k = 0.5f)
        assertTrue(r.kvRide > 0.5f && r.kvRear > 0.9f)
        assertEquals(KaavalVeeran.SADDLE - KaavalVeeran.horseBob(r), r.bodyY, 0.01f)   // he sits in the saddle
        assertEquals(KaavalVeeran.LAMP_RIGHT, pose(MonkeyState.IDLE, 3f).kvLamp)
        assertEquals(KaavalVeeran.LAMP_LEFT, pose(MonkeyState.WAVE, 3f, 0.9f).kvLamp)   // swapped hands for the salute
    }

    /** How far ink spills past the overlay window, in dp: left, top, right. */
    private fun spill(p: Pose, t: Float): FloatArray {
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

    @Test fun heAndVellaiStayInTheWindow() {
        val shots = mutableListOf<Pair<String, Pose>>()
        for (st in listOf(MonkeyState.IDLE, MonkeyState.WALK, MonkeyState.TALKING, MonkeyState.WAVE))
            for (t in floatArrayOf(0.3f, 1.1f, 2.7f, 4.2f, 7.5f, 9.6f, 12.4f, 13.5f)) shots += "$st@$t" to pose(st, t)
        var x = 0f
        while (x < 12f) { shots += "DANCE@$x" to pose(MonkeyState.DANCE, 3f + x, x); x += 0.2f }
        for (pw in c.powers) for (k in floatArrayOf(0.1f, 0.3f, 0.5f, 0.7f, 0.9f)) {
            shots += "${pw.id}@$k" to pose(MonkeyState.POWER, 1.7f + k, power = pw, phase = PowerPhase.CHARGE, k = k)
            shots += "${pw.id}@$k pose" to pose(MonkeyState.POWER, 1.7f + k, power = pw, phase = PowerPhase.POSE, k = k)
        }
        for (kind in listOf(SigPose.KAAVAL_GALLOP, SigPose.KAAVAL_REAR, SigPose.KAAVAL_LAND, SigPose.KAAVAL_SALUTE, SigPose.KAAVAL_MOUNT))
            for (k in floatArrayOf(0.1f, 0.3f, 0.5f, 0.7f, 0.9f)) {
                val p = pose(MonkeyState.IDLE, 2f + k); SignaturePoses.pose(p, c, kind, k, 2f + k, AnimContext()); shots += "sig$kind@$k" to p
            }
        for ((label, p) in shots) {
            val s = spill(p, 2f)
            assertTrue("kaaval $label spills ${s.toList()}", s[0] <= 2f && s[1] <= 2f && s[2] <= 2f)
        }
    }

    /** v10.113 the rare thunder scene: kept out of the menus, Karuppasamy only in the lightning, the window grows for it. */
    @Test fun theThunderSceneStaysRareAndFits() {
        assertTrue(c.powers.none { it.id == "karuppu_thunder" })
        assertEquals(listOf(KaruppuThunderPower), c.hiddenPowers)
        assertTrue(!KaruppuThunderPower.randomPick)
        fun at(k: Float) = pose(MonkeyState.POWER, 2f, power = KaruppuThunderPower, phase = PowerPhase.CHARGE, k = k)
        // v10.114.1 Karuppasamy is seen only in each lightning strike's light; the watchman in the dark between them
        val s = KaavalVeeran.STRIKES
        assertEquals(3, s.size)
        assertTrue(at(s[0] - 0.05f).kvKaruppu < 0.5f)
        for (a in s) assertTrue("strike at $a", at(a + 0.01f).kvKaruppu > 0.5f)
        assertTrue(at(s[0] + 0.07f).kvKaruppu < 0.5f)   // dark between the first two strikes
        assertTrue(at(s[1] + 0.15f).kvKaruppu < 0.5f)   // dark between the second and the third
        assertTrue(at(KaavalVeeran.FLASH_OUT + 0.05f).kvKaruppu < 0.5f)
        assertTrue(at(s[1] + 0.08f).kvRear > 0.9f)   // front legs high in the long, bright second flash
        var k = 0f
        while (k <= 1f) {
            val sp = spill(pose(MonkeyState.POWER, 2f + k, power = KaruppuThunderPower, phase = PowerPhase.CHARGE, k = k), 2f)
            // MonkeyView grows the window by 30 dp on each side and 110 dp up for this scene
            assertTrue("thunder@$k spills ${sp.toList()}", sp[0] <= 30f && sp[1] <= 110f && sp[2] <= 30f)
            k += 0.05f
        }
    }
}
