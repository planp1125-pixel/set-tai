package com.combo.monkeycompanion.v5

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.combo.monkeycompanion.TestPaths
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.character.Wear
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.FileOutputStream

/** v10.126 Skye's greeting video: the user's words written in fireworks, ending on the PopPal card. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class GreetingStageTest {
    private val skye get() = CharacterRegistry.byId("rocketgirl")!!

    @Test fun wordsAreCleanedAndSplitIntoShortLines() {
        assertEquals("HAPPY NEW YEAR", GreetingStage.clean("  "))
        assertEquals("HAPPY PONGAL", GreetingStage.clean(" HAPPY   PONGAL "))
        assertEquals(GreetingStage.MAX_CHARS, GreetingStage.clean("x".repeat(90)).length)
        assertEquals(listOf("HAPPY NEW", "YEAR"), GreetingStage.lines("HAPPY NEW YEAR"))
        assertEquals(listOf("CONGRATS!"), GreetingStage.lines("CONGRATS!"))
        assertTrue(GreetingStage.lines("HAPPY BIRTHDAY MY DEAREST FRIEND PRIYA").size <= 3)
    }

    @Test fun theVideoPlaysSkyesFlightTheWordsAndTheCard() {
        val stage = GreetingStage(skye, Wear(skye), "HAPPY NEW YEAR")
        assertEquals((GreetingStage.FPS * GreetingStage.SECONDS).toInt(), stage.frameCount)
        val bmp = Bitmap.createBitmap(GreetingStage.W, GreetingStage.H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val shots = listOf(0.6f, 1.6f, 2.6f, 3.6f, 4.4f, 5.6f, 7.0f, 8.6f, 9.8f)
        var i = 0
        for (f in 0 until stage.frameCount) {
            stage.draw(c, f)
            if (i < shots.size && f == (shots[i] * GreetingStage.FPS).toInt()) {
                FileOutputStream(TestPaths.out("greeting/frame-${"%02d".format(i)}.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                i++
            }
        }
        // the words are written: lots of bright firework dots in the top half at ~5.6 s
        stage.draw(c, (5.6f * GreetingStage.FPS).toInt())
        var bright = 0
        for (y in 40 until GreetingStage.H / 2 step 2) for (x in 0 until GreetingStage.W step 2) {
            val px = bmp.getPixel(x, y)
            if (Color.red(px) > 200 && Color.green(px) > 110) bright++
        }
        // small thumbnails in the log, so the look can be checked without downloading anything
        for ((n, at) in listOf(2.6f, 5.6f, 9.8f).withIndex()) {
            stage.draw(c, (at * GreetingStage.FPS).toInt())
            val th = Bitmap.createScaledBitmap(bmp, 240, 424, true)
            FileOutputStream(TestPaths.out("greeting/thumb-$n.jpg")).use { th.compress(Bitmap.CompressFormat.JPEG, 60, it) }
        }
        assertTrue("the words become firework dots (${stage.dots})", stage.dots > 150)
        assertTrue("the words shine in the sky ($bright bright dots)", bright > 150)
        for (words in listOf("HAPPY PONGAL", "தமிழ் வாழ்த்து", "🎉")) {
            val s = GreetingStage(skye, Wear(skye), words)
            for (f in 0 until s.frameCount step 12) s.draw(c, f)
        }
    }
}
