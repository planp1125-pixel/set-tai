package d5

import android.graphics.Canvas
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.SigPose
import com.combo.monkeycompanion.brain.Signatures
import com.combo.monkeycompanion.brain.SprayHeartPower
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.character.Zoe
import com.combo.monkeycompanion.engine.CharacterProfiles
import com.combo.monkeycompanion.engine.swipe.SwipeTravel
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.MonkeyRig
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.rig.SignaturePoses
import com.combo.monkeycompanion.rig.ZoeFx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import kotlin.random.Random

/**
 * v10.114 Zoe, the spray-paint artist: registered with her own powers, intro, exit and spray-jet swipe; her paintings
 * (heart, proposal, words, meme) draw on a phone-sized screen; the heart ends with the pink face; her body and can stay
 * inside the overlay window (96 x 118 dp, feet 7 dp above its bottom). The paint mist and paintings are full-screen (ZoeFx).
 */
class ZoePreviewTest {
    private val c: Character = Zoe

    @Test fun registeredWithHerOwnPowers() {
        assertSame(Zoe, CharacterRegistry.byId("zoe")); assertSame(Zoe, CharacterRegistry.byId("Zoe")); assertSame(Zoe, CharacterRegistry.byId("spray girl"))
        assertEquals(listOf("sprayheart", "propose", "spraytag", "spraymeme"), c.powers.map { it.id })
        assertSame(SprayHeartPower, c.signaturePower)
        for (p in c.powers) assertTrue(p.plan(0.5f, 0.5f, false, Random(1)).sumOf { it.secs.toDouble() } in 2.0..14.0)
        assertEquals("zoe", CharacterProfiles.of(c).id)
        assertEquals(SwipeTravel.Style.SPRAY_JET, SwipeTravel.styleFor("zoe", false))
        assertNotNull(Signatures.intro("zoe")); assertNotNull(Signatures.exit("zoe"))
        assertTrue(Signatures.intro("zoe")!!.totalSecs <= Signatures.MAX_SECS && Signatures.exit("zoe")!!.totalSecs <= Signatures.MAX_SECS)
        for (id in c.powers.map { it.id }) assertTrue(ZoeFx.isPainting(id))
    }

    @Test fun theHeartEndsInAPinkFace() {
        assertTrue(pose(MonkeyState.POWER, 3f, power = SprayHeartPower, phase = PowerPhase.CHARGE, k = 0.3f).spSpray > 0.5f)
        assertTrue(pose(MonkeyState.POWER, 3f, power = SprayHeartPower, phase = PowerPhase.CHARGE, k = 0.3f).spFace < 0.01f)
        assertTrue(pose(MonkeyState.POWER, 3f, power = SprayHeartPower, phase = PowerPhase.CHARGE, k = 0.86f).spFace > 0.9f)
        assertTrue(pose(MonkeyState.IDLE, 3f).spFace < 0.01f)
    }

    @Test fun herPaintingsDrawOnAPhoneScreen() {
        val img = BufferedImage(360, 760, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        val fill = android.graphics.Paint(); val stroke = android.graphics.Paint().apply { style = android.graphics.Paint.Style.STROKE }; val path = android.graphics.Path()
        for (id in c.powers.map { it.id }) ZoeFx.power(Canvas(g), 360f, 760f, id, 0.5f, 2f, 300f, 600f, 1f, "", fill, stroke, path)
        g.dispose()
        var ink = 0
        for (y in 0 until img.height step 4) for (x in 0 until img.width step 4) if ((img.getRGB(x, y) ushr 24) > 40) ink++
        assertTrue("paint on the screen: $ink", ink > 400)
    }

    private fun pose(st: MonkeyState, t: Float, stt: Float = t, power: Superpower? = null, phase: PowerPhase = PowerPhase.POSE, k: Float = 0f): Pose {
        val ac = AnimContext(); ac.power = power; ac.powerPhase = phase; ac.powerK = k
        val p = Pose(); p.reset(); c.fill(p, st, t, stt, ac, CharacterRegistry.wear(c)); return p
    }

    /** How far ink spills past the overlay window, in dp: left, top, right (effects off: just her and her can). */
    private fun spill(p: Pose, t: Float): FloatArray {
        p.spSpray = 0f; p.spShake = 0f; p.hearts = 0f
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

    @Test fun sheStaysInTheWindow() {
        val shots = mutableListOf<Pair<String, Pose>>()
        for (st in listOf(MonkeyState.IDLE, MonkeyState.WALK, MonkeyState.TALKING, MonkeyState.WAVE))
            for (t in floatArrayOf(0.3f, 1.1f, 2.7f, 4.2f, 6.4f, 7.5f, 10.4f, 13.5f, 14.6f)) shots += "$st@$t" to pose(st, t)
        var x = 0f
        while (x < 6f) { shots += "DANCE@$x" to pose(MonkeyState.DANCE, 3f + x, x); x += 0.2f }
        for (pw in c.powers) for (k in floatArrayOf(0.05f, 0.15f, 0.22f, 0.3f, 0.4f, 0.5f, 0.6f, 0.7f, 0.79f, 0.82f, 0.88f, 0.95f)) {
            shots += "${pw.id}@$k" to pose(MonkeyState.POWER, 1.7f + k, power = pw, phase = PowerPhase.CHARGE, k = k)
            shots += "${pw.id}@$k pose" to pose(MonkeyState.POWER, 1.7f + k, power = pw, phase = PowerPhase.POSE, k = k)
        }
        for (kind in listOf(SigPose.ZOE_WAIT, SigPose.ZOE_STEP_OUT, SigPose.ZOE_PAINT_DOOR, SigPose.ZOE_STEP_IN))
            for (k in floatArrayOf(0.1f, 0.3f, 0.5f, 0.7f, 0.9f)) {
                val p = pose(MonkeyState.IDLE, 2f + k); SignaturePoses.pose(p, c, kind, k, 2f + k, AnimContext()); shots += "sig$kind@$k" to p
            }
        val bad = mutableListOf<String>()
        for ((label, p) in shots) {
            val s = spill(p, 2f)
            if (!(s[0] <= 2f && s[1] <= 2f && s[2] <= 2f)) bad += "$label ${s.map { it.toInt() }}"
        }
        assertTrue("zoe spills: $bad", bad.isEmpty())
    }
}
