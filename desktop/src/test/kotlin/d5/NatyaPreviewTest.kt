package d5

import android.graphics.Canvas
import com.combo.monkeycompanion.brain.FilmiStarPower
import com.combo.monkeycompanion.brain.GhungrooStompPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.NatyaShowPower
import com.combo.monkeycompanion.brain.NatyaTwirlPower
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.character.Locomotion
import com.combo.monkeycompanion.character.Natya
import com.combo.monkeycompanion.engine.CharacterProfiles
import com.combo.monkeycompanion.engine.anim.AnimEngine
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.MonkeyRig
import com.combo.monkeycompanion.rig.Pose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.random.Random

/**
 * v10.105 Natya the classical dancer girl: registered, her powers, her dance sits low with the knees out and her feet on
 * the floor, she fits the overlay window (96 x 118 dp, feet 7 dp above its bottom), and preview sheets of every pose.
 */
class NatyaPreviewTest {
    @Test fun registeredWithHerOwnPowers() {
        assertSame(Natya, CharacterRegistry.byId("natya"))
        assertSame(Natya, CharacterRegistry.byId("Natya"))
        assertEquals("hollowman", CharacterRegistry.byId("dancer")?.id)   // "dancer" was already Echo's word; Natya's id is "natya"
        assertSame(Natya, CharacterRegistry.byId("dancer girl"))
        assertTrue(CharacterRegistry.all.any { it.id == "natya" })   // (newer characters come after her)
        assertEquals(listOf("filmistar", "silkpop", "mirrorclones", "raindance", "natyashow", "ghungroo", "natyatwirl"), Natya.powers.map { it.id })
        assertSame(FilmiStarPower, Natya.signaturePower)
        for (p in Natya.powers) assertTrue(p.plan(0.5f, 0.5f, false, Random(1)).sumOf { it.secs.toDouble() } in 2.0..11.0)
        assertTrue(Natya.can(Locomotion.WALK))
        assertEquals("natya", CharacterProfiles.of(Natya).id)
    }

    @Test fun herDanceIsAStanceNotHops() {
        val ac = AnimContext(); val wear = CharacterRegistry.wear(Natya)
        var lowest = 0f
        var t = 0f
        while (t < Natya.LOOP_SECS) {
            val p = Pose(); p.reset(); Natya.fill(p, MonkeyState.DANCE, 3f + t, t, ac, wear)
            assertTrue("never hops off the floor at $t (bodyY ${p.bodyY})", p.bodyY > -1f)
            lowest = maxOf(lowest, p.bodyY)
            t += 0.1f
        }
        assertTrue("sits into her half-sitting stance", lowest > 12f)
        // the tiny bow: palms together (anjali) in the middle of it
        val p = Pose(); p.reset(); Natya.fill(p, MonkeyState.WAVE, 1f, 1f, ac, wear)
        assertEquals(3f, p.dvClone); assertEquals(3f, p.dvPortal)
    }

    @Test fun theStarSwitchChangesHerCostumeAndBack() {
        val ac = AnimContext(); ac.power = FilmiStarPower; ac.powerPhase = PowerPhase.CHARGE
        val wear = CharacterRegistry.wear(Natya)
        fun at(k: Float): Pose { ac.powerK = k; val p = Pose(); p.reset(); Natya.fill(p, MonkeyState.POWER, 2f + k, 2f + k, ac, wear); return p }
        assertEquals(0f, at(0.03f).dvFire)          // still in her silk, spinning
        assertTrue(at(0.06f).hmHatTip > 0.9f)       // the flash hides the swap
        assertEquals(1f, at(0.4f).dvFire)           // western outfit, dancing
        assertEquals(2f, at(0.7f).dvFire)           // sunglasses on for the pop street dance
        assertEquals(0f, at(0.97f).dvFire)          // back in her silk
        ac.powerPhase = PowerPhase.POSE; ac.powerK = 0.5f
        val p = Pose(); p.reset(); Natya.fill(p, MonkeyState.POWER, 9f, 9f, ac, wear); assertEquals(0f, p.dvFire)
    }

    @Test fun mirrorClonesAndRainDance() {
        val wear = CharacterRegistry.wear(Natya)
        val ac = AnimContext(); ac.power = com.combo.monkeycompanion.brain.MirrorClonesPower; ac.powerPhase = PowerPhase.CLONES; ac.powerK = 0.5f
        var p = Pose(); p.reset(); Natya.fill(p, MonkeyState.POWER, 3f, 3f, ac, wear)
        assertEquals(1f, p.clones, 0.001f)
        ac.power = com.combo.monkeycompanion.brain.SilkPopPower; ac.powerPhase = PowerPhase.POSE; ac.powerK = 0.5f
        p = Pose(); p.reset(); Natya.fill(p, MonkeyState.POWER, 3f, 3f, ac, wear)
        assertEquals(-1f, p.dvFire)   // shades on, still in her silk
        ac.power = com.combo.monkeycompanion.brain.RainDancePower; ac.powerPhase = PowerPhase.CHARGE; ac.powerK = 0.9f
        p = Pose(); p.reset(); Natya.fill(p, MonkeyState.POWER, 3f, 3f, ac, wear)
        assertTrue("flowers have popped (${p.surfSpray})", p.surfSpray >= 8f)
        // beat matching: a fast song makes her dance the wild moves, a slow one the classical routine
        Natya.Beat.bpm = 140f
        p = Pose(); p.reset(); Natya.fill(p, MonkeyState.DANCE, 3f, 0.1f, AnimContext(), wear)
        val wildRight = p.armRRaise
        Natya.Beat.bpm = 80f
        p = Pose(); p.reset(); Natya.fill(p, MonkeyState.DANCE, 3f, 0.1f, AnimContext(), wear)
        assertTrue(kotlin.math.abs(p.armRRaise - wildRight) > 5f)
        Natya.Beat.bpm = 0f
    }

    /** Draws her in the overlay window at [d] px per dp and returns how far ink spills past each edge (dp: left, top, right). */
    private fun spill(st: MonkeyState, power: Superpower?, k: Float, t: Float, stt: Float = t): FloatArray {
        val d = 3f; val bw = 96 * d; val bh = 118 * d; val pad = 60 * d
        val img = BufferedImage((bw + 2 * pad).toInt(), (bh + 2 * pad).toInt(), BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        val wear = CharacterRegistry.wear(Natya)
        val r = Natya.newRenderer().also { it.wear = wear }
        val ac = AnimContext(); ac.power = power; ac.powerPhase = PowerPhase.POSE; ac.powerK = k
        val p = Pose(); p.reset(); Natya.fill(p, st, t, stt, ac, wear)
        val rig = MonkeyRig()
        rig.layout(p, pad + bw / 2f, pad + bh - 7 * d, 0.66f * d * CharacterProfiles.of(Natya).drawScale, 1f)
        r.draw(Canvas(g), rig, p, t)
        g.dispose()
        var minX = img.width; var minY = img.height; var maxX = 0
        for (y in 0 until img.height) for (x in 0 until img.width) if ((img.getRGB(x, y) ushr 24) > 40) { if (x < minX) minX = x; if (x > maxX) maxX = x; if (y < minY) minY = y }
        return floatArrayOf((pad - minX) / d, (pad - minY) / d, (maxX - pad - bw) / d)
    }

    /** v10.105.4 the guru vanakkam: palms at the chest, hands down to the floor, fingertips up to the eyes, anjali, then rest. */
    @Test fun herHelloIsTheGuruVanakkam() {
        fun wrist(st: Float, secs: Float = Natya.VANAKKAM_SECS): FloatArray {
            val ac = AnimContext(); ac.stateSecs = secs
            val p = Pose(); p.reset(); Natya.fill(p, MonkeyState.WAVE, 2f + st, st, ac, CharacterRegistry.wear(Natya))
            val rig = MonkeyRig(); rig.layout(p, 0f, 0f, 1f, 1f)
            val pt = floatArrayOf(0f, rig.foreLen); rig.armRFore.mapPoints(pt); return floatArrayOf(pt[0], pt[1], p.dvPortal, p.eyesHappy)
        }
        val v = Natya.VANAKKAM_SECS
        val chest = wrist(0.05f * v); assertTrue("palms join at the chest", chest[0] < 6f && chest[1] < -60f && chest[2] == 3f)
        val floor = wrist(0.40f * v); assertTrue("hands touch the floor: ${floor.toList()}", floor[1] > -12f)
        val eyes = wrist(0.59f * v); assertTrue("fingertips up to the eyes: ${eyes.toList()}", eyes[1] < -100f && eyes[3] == 1f)
        val guru = wrist(0.78f * v); assertTrue("anjali to the guru", guru[0] < 6f && guru[2] == 3f && guru[3] == 1f)
        val short = wrist(1.1f, 2.2f); assertTrue("a short wave keeps the quick bow", short[0] < 6f && short[2] == 3f)
    }

    @Test fun sheFitsTheWindow() {
        val shots = mutableListOf<Pair<String, FloatArray>>()
        for (st in listOf(MonkeyState.IDLE, MonkeyState.WALK, MonkeyState.TALKING, MonkeyState.WAVE))
            for (t in floatArrayOf(0.3f, 1.1f, 2.7f, 4.2f, 9.6f)) shots += "$st@$t" to spill(st, null, 0f, t)
        var x = 0f
        while (x < Natya.LOOP_SECS) { shots += "DANCE@$x" to spill(MonkeyState.DANCE, null, 0f, 3f + x, x); x += 0.25f }
        for (pw in Natya.powers) for (k in floatArrayOf(0.1f, 0.3f, 0.5f, 0.7f, 0.9f)) shots += "${pw.id}@$k" to spill(MonkeyState.POWER, pw, k, 1.7f)
        for ((label, s) in shots) assertTrue("$label spills ${s.toList()}", s[0] <= 0.5f && s[1] <= 0.5f && s[2] <= 0.5f)
    }

    // ---------------- preview sheet ----------------

    private val sky = java.awt.Color(0xEE, 0xE8, 0xF4)

    private fun shot(st: MonkeyState, power: Superpower? = null, k: Float = 0.5f, phase: PowerPhase = PowerPhase.POSE, t0: Float = 1.3f, stAt: Float = -1f): BufferedImage {
        val cell = 300
        val img = BufferedImage(cell, cell, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.color = sky; g.fillRect(0, 0, cell, cell)
        val ch: Character = Natya
        val wear = CharacterRegistry.wear(ch)
        val r = ch.newRenderer().also { it.wear = wear }
        val e = AnimEngine(); e.setTuning(CharacterProfiles.of(ch).anim); r.anim = e
        val ac = AnimContext(); ac.power = power; ac.powerPhase = phase; ac.powerK = k
        val rig = MonkeyRig(); val p = Pose()
        for (i in 0 until 60) {
            val t = t0 - (59 - i) / 60f
            val stt = if (stAt >= 0f) maxOf(0f, stAt - (59 - i) / 60f) else t
            p.reset(); ch.fill(p, st, t, stt, ac, wear)
            e.step(p, 1f / 60f, 150f, 258f, 1f, 1f, true)
            rig.layout(p, 150f, 258f, 1.25f, 1f)
            if (i < 59) r.draw(Canvas(BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB).createGraphics()), rig, p, t)
            else r.draw(Canvas(g), rig, p, t)
        }
        g.dispose()
        return img
    }

    @Test fun dancerPreviewSheet() {
        val names = listOf("Natyarambhe", "Reach up right", "Reach up left", "Lotus hands", "Eyes and neck", "Side lunge", "Leg lift", "Twirl")
        val shots = listOf("Standing" to shot(MonkeyState.IDLE), "Tiny bow" to shot(MonkeyState.WAVE, stAt = 0.75f)) +
            names.mapIndexed { i, n -> n to shot(MonkeyState.DANCE, stAt = i * Natya.KEY_SECS + 0.55f, t0 = 3f + i) } +
            listOf("Star switch: flash" to shot(MonkeyState.POWER, FilmiStarPower, 0.06f, PowerPhase.CHARGE),
                "Western dance" to shot(MonkeyState.POWER, FilmiStarPower, 0.4f, PowerPhase.CHARGE), "Silk pop in shades" to shot(MonkeyState.POWER, com.combo.monkeycompanion.brain.SilkPopPower, 0.4f),
                "Pop dance in shades" to shot(MonkeyState.POWER, FilmiStarPower, 0.66f, PowerPhase.CHARGE),
                "Rain dance flowers" to shot(MonkeyState.POWER, com.combo.monkeycompanion.brain.RainDancePower, 0.8f, PowerPhase.CHARGE),
                "Stage show" to shot(MonkeyState.POWER, NatyaShowPower, 0.3f), "Ghungroo stomp" to shot(MonkeyState.POWER, GhungrooStompPower, 0.5f, t0 = 2.27f),
                "Twirl power" to shot(MonkeyState.POWER, NatyaTwirlPower, 0.45f), "Sleeping" to shot(MonkeyState.SLEEP))
        val cols = 4; val cell = 300
        val sheet = BufferedImage(cell * cols, (cell + 30) * ((shots.size + cols - 1) / cols), BufferedImage.TYPE_INT_ARGB)
        val sg = sheet.createGraphics()
        sg.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        sg.color = java.awt.Color.WHITE; sg.fillRect(0, 0, sheet.width, sheet.height)
        for ((i, s) in shots.withIndex()) {
            val (label, img) = s
            var ink = 0
            val bg = img.getRGB(2, 2)
            for (y in 0 until cell step 3) for (xx in 0 until cell step 3) if (img.getRGB(xx, y) != bg) ink++
            assertTrue("$label draws something", ink > 300)
            val x = (i % cols) * cell; val y = (i / cols) * (cell + 30)
            sg.drawImage(img, x, y, null)
            sg.color = java.awt.Color(0x30, 0x24, 0x40); sg.font = sg.font.deriveFont(java.awt.Font.BOLD, 18f)
            sg.drawString(label, x + 12, y + cell + 22)
        }
        sg.dispose()
        val out = File("build/d4"); out.mkdirs()
        ImageIO.write(sheet, "png", File(out, "power-natya-preview.png"))
    }
}
