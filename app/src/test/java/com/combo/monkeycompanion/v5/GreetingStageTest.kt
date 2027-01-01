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
        // (the JVM test canvas can't rasterise text or gradients, so the look is checked on a phone, not here)
        for (words in listOf("HAPPY PONGAL", "தமிழ் வாழ்த்து", "🎉")) {
            val s = GreetingStage(skye, Wear(skye), words)
            for (f in 0 until s.frameCount step 12) s.draw(c, f)
        }
    }
}
