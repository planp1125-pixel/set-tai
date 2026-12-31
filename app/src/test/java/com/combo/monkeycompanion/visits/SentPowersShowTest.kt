package com.combo.monkeycompanion.visits

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.rig.KaavalFx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.max

/**
 * v10.121.3 every power a friend can be sent plays in full on the friend's phone (and in Play's preview, which draws the
 * same show): the sender's character is never hidden under the power's own screen effect or its particles. Each power
 * is sent as a message, played frame by frame the way the friend's reveal plays it, and on every frame the body's
 * solid pixels must come out exactly as the body draws on its own. Before the fix Karuppu's thunder painted its white
 * flash and near-black night over Karuppasamy, so the friend saw only the lightning.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = android.app.Application::class)
class SentPowersShowTest {
    private val w = 270
    private val h = 585
    private val density = 0.75f

    private fun msg(character: String, power: String?) =
        VisitMessage(42L, "maya", character, VisitKind.POWER.actionLabel, VisitKind.POWER, power = power)

    /** Every (character, power) a friend can be sent: each character's own powers plus its rare hidden ones. */
    private fun everyPower() = CharacterRegistry.all.flatMap { ch -> Stars.powersOf(ch).map { ch to it } }

    private class Frame(val body: Int, val covered: Int, val karuppu: Boolean, val at: Long = 0, val note: String = "")

    /** Plays one sent power through to the end and gives, per frame, how many solid body pixels were covered. */
    private fun play(m: VisitMessage, stepMs: Long = 200L): List<Frame> {
        val show = VisitPowerShow.of(m)!!
        val total = VisitPowerShow.durationMs(m)!!
        val sb = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val sc = Canvas(sb)
        val bb = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val bc = Canvas(bb)
        val sp = IntArray(w * h); val bp = IntArray(w * h)
        show.debugBody = bc
        val out = ArrayList<Frame>()
        var t = 0L
        while (t <= total) {
            sb.eraseColor(Color.TRANSPARENT); bb.eraseColor(Color.TRANSPARENT)
            show.draw(sc, w.toFloat(), h.toFloat(), t, density)
            sb.getPixels(sp, 0, w, 0, 0, w, h); bb.getPixels(bp, 0, w, 0, 0, w, h)
            var body = 0; var covered = 0; var sample = ""
            for (i in bp.indices) {
                val b = bp[i]
                if (Color.alpha(b) < 255) continue
                body++
                val s = sp[i]
                val d = max(abs(Color.red(s) - Color.red(b)), max(abs(Color.green(s) - Color.green(b)), abs(Color.blue(s) - Color.blue(b))))
                if (d > 24) { covered++; if (sample.isEmpty()) sample = "x=${i % w} y=${i / w} body=${Integer.toHexString(b)} show=${Integer.toHexString(s)}" }
            }
            out += Frame(body, covered, show.debugPose.kvKaruppu > 0.5f, t, sample)
            t += stepMs
        }
        show.debugBody = null
        return out
    }

    @Test fun karuppusThunderShowsKaruppasamyInTheLightning() {
        val m = msg("kaaval", KaavalFx.THUNDER)
        assertEquals(KaavalFx.THUNDER, VisitPowerShow.of(m)!!.power.id)
        val frames = play(m, stepMs = 50L)
        val seen = frames.filter { it.karuppu }
        assertTrue("Karuppasamy appears in the lightning (frames: ${seen.size})", seen.size >= 2)
        for (f in seen) {
            assertTrue("Karuppasamy is drawn (${f.body} px)", f.body > 400)
            assertTrue("nothing covers Karuppasamy (${f.covered} of ${f.body} px covered)", f.covered <= max(3, f.body / 200))
        }
    }

    @Test fun everySentPowerShowsTheWholeCharacterOnTheFriendsPhone() {
        val bad = ArrayList<String>()
        var played = 0
        for ((ch, pw) in everyPower()) {
            val m = msg(ch.id, pw.id)
            if (VisitCartoonShow.isCartoon(m)) { assertFalse(m.hasUnknownPower); continue }   // v10.125 a whole cartoon (StrongPowersTest)
            val show = VisitPowerShow.of(m)
            if (show == null || show.power.id != pw.id) { bad += "${ch.id}/${pw.id}: the friend's phone plays ${show?.power?.id}"; continue }
            if (m.hasUnknownPower) { bad += "${ch.id}/${pw.id}: the friend's phone calls it unknown"; continue }
            played++
            val worst = play(m).filter { it.body > 0 }.maxByOrNull { it.covered.toFloat() / it.body } ?: continue
            // tiny rounding at anti-aliased edges is fine; a covered body is not
            if (worst.covered > max(3, worst.body / 200)) bad += "${ch.id}/${pw.id}: ${worst.covered} of ${worst.body} body px covered at ${worst.at} ms, ${worst.note}"
        }
        assertTrue("some powers were played ($played)", played > 50)
        assertTrue("powers that hide the character on the friend's phone:\n" + bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun guestStarPowersReachTheGuestAndItsPower() {
        val bad = ArrayList<String>()
        for ((ch, pw) in everyPower()) {
            val wire = GuestPower.encode(ch.id, pw.id) ?: run { bad += "${ch.id}/${pw.id}: too long to send as a guest"; null } ?: continue
            assertTrue("the friend server accepts $wire", Regex("^[a-z0-9_]{2,40}$").matches(wire))
            val m = msg("monkey", wire)
            assertFalse("$wire is known on the friend's phone", m.hasUnknownPower)
            if (VisitCartoonShow.isCartoon(m)) { assertNotNull(VisitCartoonShow.of(m)); continue }   // v10.125 the cartoon show as a guest
            val show = VisitPowerShow.of(m)
            assertNotNull(show)
            if (m.showCharacter().id != ch.id || show!!.power.id != pw.id) bad += "$wire plays ${m.showCharacter().id}/${show?.power?.id}"
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun sharedPowersDrawOnTheFriendsScreen() {
        for (kind in listOf(VisitKind.CRACK, VisitKind.DRAGON_FIRE, VisitKind.UFO_BEAM)) {
            val fx = VisitFullScreenEffects(kind, "monkey")
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            fx.draw(Canvas(bmp), w.toFloat(), h.toFloat(), 0.5f, density)
            val px = IntArray(w * h); bmp.getPixels(px, 0, w, 0, 0, w, h)
            assertTrue("${kind.wire} draws something", px.count { Color.alpha(it) > 0 } > 500)
        }
    }
}
