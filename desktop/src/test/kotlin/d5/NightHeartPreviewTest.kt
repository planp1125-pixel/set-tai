package d5

import android.graphics.Canvas
import android.graphics.Paint
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.NightHeartPower
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.character.Minmini
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.FireflyFx
import com.combo.monkeycompanion.rig.MinminiRenderer
import com.combo.monkeycompanion.rig.MonkeyRig
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.rig.ScreenFx
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** v10.113 Minmini's night-light heart: her power (screen fx) and the proposal frames, on phone-shaped screens. */
class NightHeartPreviewTest {
    private val w = 270; private val h = 480

    private fun appScreen(dark: Boolean): Pair<BufferedImage, java.awt.Graphics2D> {
        val img = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.color = if (dark) java.awt.Color(0x12, 0x14, 0x1C) else java.awt.Color(0xF6, 0xF7, 0xFA); g.fillRect(0, 0, w, h)
        g.color = if (dark) java.awt.Color(0x26, 0x2A, 0x36) else java.awt.Color.WHITE
        for (i in 0 until 7) g.fillRoundRect(14, 16 + i * 60, w - 28, 48, 14, 14)
        g.color = if (dark) java.awt.Color(0x44, 0x4A, 0x5A) else java.awt.Color(0xD8, 0xDC, 0xE6)
        for (i in 0 until 7) { g.fillRoundRect(26, 28 + i * 60, 110, 8, 6, 6); g.fillRoundRect(26, 42 + i * 60, 170, 6, 6, 6) }
        return img to g
    }

    private fun minmini(g: java.awt.Graphics2D, k: Float, t: Float, dark: Boolean, x: Float, y: Float, kneel: Boolean = false) {
        val wear = CharacterRegistry.wear(Minmini)
        val r = Minmini.newRenderer().also { it.wear = wear }
        (r as? MinminiRenderer)?.night = dark
        val ac = AnimContext(); ac.power = NightHeartPower; ac.powerPhase = PowerPhase.CHARGE; ac.powerK = k
        val p = Pose(); p.reset(); Minmini.fill(p, if (kneel) MonkeyState.IDLE else MonkeyState.POWER, t, t, ac, wear)
        val rig = MonkeyRig(); rig.layout(p, x, y, 0.75f, -1f)
        r.draw(Canvas(g), rig, p, t)
    }

    /** Her own power on her phone (or a friend's, sent as a Superpower visit). */
    private fun power(k: Float, dark: Boolean): BufferedImage {
        val (img, g) = appScreen(dark)
        val t = k * 6.5f
        val fx = ScreenFx(); fx.powerId = NightHeartPower.id
        fx.draw(Canvas(g), w.toFloat(), h.toFloat(), PowerPhase.CHARGE, k, t, false, 215f, 465f, 215f, 400f, 1f, dark = dark)
        minmini(g, k, t, dark, 215f, 465f)
        g.dispose(); return img
    }

    /** The proposal on the friend's phone: the night-light heart with the question bubble. */
    private fun proposal(k: Float, dark: Boolean): BufferedImage {
        val (img, g) = appScreen(dark)
        val t = k * 10f
        FireflyFx.nightHeart(Canvas(g), w.toFloat(), h.toFloat(), k, t, 1f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL })
        minmini(g, 0.5f, t, dark, 215f, 465f, kneel = true)
        if (k in 0.5f..0.9f) {   // the reveal line (drawn by the app's bubble; sketched here)
            g.color = java.awt.Color(255, 255, 255, 235); g.fillRoundRect(20, 360, 170, 46, 18, 18)
            g.color = java.awt.Color(0x60, 0x20, 0x40); g.font = g.font.deriveFont(java.awt.Font.BOLD, 12f)
            g.drawString("I lit up the night for you…", 30, 380); g.drawString("will you be mine? 💖", 30, 396)
        }
        g.dispose(); return img
    }

    private fun sheet(name: String, shots: List<Pair<String, BufferedImage>>) {
        val cols = 4
        val out = BufferedImage(w * cols + (cols - 1) * 8, (h + 30) * ((shots.size + cols - 1) / cols), BufferedImage.TYPE_INT_ARGB)
        val sg = out.createGraphics(); sg.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        sg.color = java.awt.Color.WHITE; sg.fillRect(0, 0, out.width, out.height)
        for ((i, s) in shots.withIndex()) {
            val x = (i % cols) * (w + 8); val y = (i / cols) * (h + 30)
            sg.drawImage(s.second, x, y, null)
            sg.color = java.awt.Color(0x30, 0x24, 0x40); sg.font = sg.font.deriveFont(java.awt.Font.BOLD, 16f)
            sg.drawString(s.first, x + 8, y + h + 21)
        }
        sg.dispose()
        val dir = File("build/d4"); dir.mkdirs()
        ImageIO.write(out, "png", File(dir, "power-$name-preview.png"))
        assertTrue(File(dir, "power-$name-preview.png").length() > 1000)
    }

    @Test fun nightHeartPreview() = sheet("nightheart", listOf(
        "1. Night falls, swarm" to proposal(0.2f, false),
        "2. They fly together" to proposal(0.5f, false),
        "3. The heart" to proposal(0.62f, false),
        "4. Dark mode phone" to proposal(0.72f, true),
        "Her power: swarm" to power(0.18f, true),
        "Her power: gathering" to power(0.4f, true),
        "Her power: heart" to power(0.62f, false),
        "Her power: heart (dark)" to power(0.66f, true),
    ))
}
