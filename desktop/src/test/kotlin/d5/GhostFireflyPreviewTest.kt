package d5

import android.graphics.Canvas
import com.combo.monkeycompanion.brain.EdgeDriftPower
import com.combo.monkeycompanion.brain.GhostBooPower
import com.combo.monkeycompanion.brain.GlowHeartPower
import com.combo.monkeycompanion.brain.LampFlashPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.NightSwarmPower
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.SeeThroughPower
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.character.Locomotion
import com.combo.monkeycompanion.character.Minmini
import com.combo.monkeycompanion.character.PeiKutti
import com.combo.monkeycompanion.engine.CharacterProfiles
import com.combo.monkeycompanion.engine.anim.AnimEngine
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.MinminiRenderer
import com.combo.monkeycompanion.rig.MonkeyRig
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.rig.ScreenFx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.random.Random

/** v10.100 Pei Kutti the friendly ghost and Minmini the firefly: registered, their powers, and preview sheets of every pose. */
class GhostFireflyPreviewTest {
    @Test fun registeredWithTheirOwnPowers() {
        assertSame(PeiKutti, CharacterRegistry.byId("ghost"))
        assertSame(PeiKutti, CharacterRegistry.byId("Pei Kutti"))
        assertSame(Minmini, CharacterRegistry.byId("firefly"))
        assertSame(Minmini, CharacterRegistry.byId("Minmini"))
        CharacterRegistry.all.map { it.id }.let { ids -> assertEquals(listOf("ghost", "firefly"), ids.subList(ids.indexOf("ghost"), ids.indexOf("ghost") + 2)) }
        assertEquals(listOf("peiboo", "edgedrift", "seethrough"), PeiKutti.powers.map { it.id })
        assertEquals(listOf("nightswarm", "nightheart", "glowheart", "lampflash"), Minmini.powers.map { it.id })
        assertSame(GhostBooPower, PeiKutti.signaturePower); assertSame(NightSwarmPower, Minmini.signaturePower)
        for (c in listOf(PeiKutti, Minmini)) {
            for (p in c.powers) assertTrue(p.plan(0.5f, 0.5f, false, Random(1)).sumOf { it.secs.toDouble() } in 2.0..9.0)
            assertFalse("${c.id} floats, never walks", c.can(Locomotion.WALK))
            assertTrue(CharacterProfiles.of(c).id == c.id)
        }
        // the edge drift really goes to one edge and comes back in from the other
        val plan = EdgeDriftPower.plan(0.8f, 0.2f, false, Random(3))
        assertEquals(1f, plan[0].tx); assertEquals(PowerPhase.TELEPORT, plan[1].phase); assertEquals(0f, plan[1].tx)
    }

    private val sky = java.awt.Color(0xE6, 0xEA, 0xF2)
    private val night = java.awt.Color(0x1C, 0x20, 0x2C)

    /** One pose of [ch]. [st] = seconds into the routine (Pei Kutti's edge drift reads it). */
    private fun shot(ch: Character, st: MonkeyState, power: Superpower? = null, k: Float = 0.5f, phase: PowerPhase = PowerPhase.POSE,
                     vx: Float = 0f, t0: Float = 1.3f, stAt: Float = -1f, dark: Boolean = false): BufferedImage {
        val cell = 300
        val img = BufferedImage(cell, cell, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.color = if (dark) night else sky; g.fillRect(0, 0, cell, cell)
        val wear = CharacterRegistry.wear(ch)
        val r = ch.newRenderer().also { it.wear = wear }
        (r as? MinminiRenderer)?.night = dark
        val e = AnimEngine(); e.setTuning(CharacterProfiles.of(ch).anim); r.anim = e
        val ac = AnimContext(); ac.power = power; ac.powerPhase = phase; ac.powerK = k
        val rig = MonkeyRig(); val p = Pose()
        var x = 150f
        for (i in 0 until 90) {
            val t = t0 + i / 60f
            p.reset(); ch.fill(p, st, t, if (stAt >= 0f) stAt else t, ac, wear)
            x += vx / 60f
            e.step(p, 1f / 60f, x, 250f, 1f, 1f, true)
            rig.layout(p, 150f, 250f, 1.25f, 1f)
            if (i < 89) r.draw(Canvas(BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB).createGraphics()), rig, p, t)
            else r.draw(Canvas(g), rig, p, t)
        }
        g.dispose()
        return img
    }

    /** A phone-sized frame: a pretend app screen, the power's full-screen effect behind, the character on top. */
    private fun phone(ch: Character, power: Superpower, k: Float, dark: Boolean, t: Float = 2.2f): BufferedImage {
        val w = 300; val h = 300
        val img = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.color = if (dark) java.awt.Color(0x12, 0x14, 0x1C) else java.awt.Color(0xF6, 0xF7, 0xFA); g.fillRect(0, 0, w, h)
        g.color = if (dark) java.awt.Color(0x26, 0x2A, 0x36) else java.awt.Color(0xFF, 0xFF, 0xFF)
        for (i in 0 until 4) g.fillRoundRect(16, 18 + i * 52, w - 32, 40, 14, 14)
        g.color = if (dark) java.awt.Color(0x44, 0x4A, 0x5A) else java.awt.Color(0xD8, 0xDC, 0xE6)
        for (i in 0 until 4) { g.fillRoundRect(28, 30 + i * 52, 120, 8, 6, 6); g.fillRoundRect(28, 44 + i * 52, 180, 6, 6, 6) }
        val fx = ScreenFx(); fx.powerId = power.id
        fx.draw(Canvas(g), w.toFloat(), h.toFloat(), PowerPhase.CHARGE, k, t, false, 210f, 280f, 210f, 220f, 1f, dark = dark)
        val wear = CharacterRegistry.wear(ch)
        val r = ch.newRenderer().also { it.wear = wear }
        (r as? MinminiRenderer)?.night = dark
        val ac = AnimContext(); ac.power = power; ac.powerPhase = PowerPhase.CHARGE; ac.powerK = k
        val rig = MonkeyRig(); val p = Pose()
        p.reset(); ch.fill(p, MonkeyState.POWER, t, t, ac, wear)
        rig.layout(p, 210f, 285f, 0.8f, 1f)
        r.draw(Canvas(g), rig, p, t)
        g.dispose()
        return img
    }

    private fun sheet(name: String, shots: List<Pair<String, BufferedImage>>) {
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
        ImageIO.write(sheet, "png", File(out, "power-$name-preview.png"))
    }

    @Test fun ghostPreviewSheet() = sheet("ghost", listOf(
        "Floating" to shot(PeiKutti, MonkeyState.IDLE),
        "Drifting" to shot(PeiKutti, MonkeyState.WALK, vx = 420f),
        "Goes see-through" to shot(PeiKutti, MonkeyState.IDLE, t0 = 13f * 0.68f - 1.5f),
        "Sleeping" to shot(PeiKutti, MonkeyState.SLEEP),
        "Lights flicker…" to phone(PeiKutti, GhostBooPower, 0.45f, dark = false, t = 2.31f),
        "…lights out" to phone(PeiKutti, GhostBooPower, 0.92f, dark = false),
        "BOO!" to shot(PeiKutti, MonkeyState.POWER, GhostBooPower, 0.2f),
        "Giggle" to shot(PeiKutti, MonkeyState.POWER, GhostBooPower, 0.8f),
        "Through the edge" to shot(PeiKutti, MonkeyState.POWER, EdgeDriftPower, 0.8f, PowerPhase.FLY, vx = 500f, stAt = 1.3f),
        "See-through power" to shot(PeiKutti, MonkeyState.POWER, SeeThroughPower, 0.5f),
        "Dancing" to shot(PeiKutti, MonkeyState.DANCE),
        "In dark mode" to shot(PeiKutti, MonkeyState.IDLE, dark = true),
    ))

    @Test fun fireflyPreviewSheet() = sheet("firefly", listOf(
        "Hovering" to shot(Minmini, MonkeyState.IDLE),
        "Flying" to shot(Minmini, MonkeyState.WALK, vx = 420f),
        "Sleeping" to shot(Minmini, MonkeyState.SLEEP),
        "Dark mode (friends)" to shot(Minmini, MonkeyState.IDLE, dark = true),
        "Night-light swarm" to phone(Minmini, NightSwarmPower, 0.55f, dark = false, t = 3.1f),
        "Swarm, dark mode" to phone(Minmini, NightSwarmPower, 0.55f, dark = true, t = 3.1f),
        "Heart: lights gather" to shot(Minmini, MonkeyState.POWER, GlowHeartPower, 0.28f),
        "Glowing heart" to shot(Minmini, MonkeyState.POWER, GlowHeartPower, 0.6f),
        "Heart floats away" to shot(Minmini, MonkeyState.POWER, GlowHeartPower, 0.84f),
        "Lamp flash" to shot(Minmini, MonkeyState.POWER, LampFlashPower, 0.14f),
        "Dancing" to shot(Minmini, MonkeyState.DANCE),
        "Heart in dark mode" to shot(Minmini, MonkeyState.POWER, GlowHeartPower, 0.6f, dark = true),
    ))
}
