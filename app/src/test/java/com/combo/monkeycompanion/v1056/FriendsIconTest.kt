package com.combo.monkeycompanion.v1056

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import android.view.MotionEvent
import androidx.test.core.app.ApplicationProvider
import com.combo.monkeycompanion.agent.ActivityScheduler
import com.combo.monkeycompanion.ai.ChatHub
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.landing.LandingE2ETest
import com.combo.monkeycompanion.mind.MindHub
import com.combo.monkeycompanion.overlay.MonkeyView
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** v10.56: the friends chat icon is drawn on the character (top-left of the head) and opens the friend chats. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FriendsIconTest {
    private val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val bmp = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)

    @Before fun clean() {
        ChatHub.init(ctx); MindHub.init(ctx); ActivityScheduler.resetForTest(ctx)
        MindHub.focusBuddy.stop(); MindHub.campfire.stop(); MindHub.neighbourMode = "SOLO"
    }
    @After fun after() { ActivityScheduler.resetForTest(ctx); MindHub.neighbourMode = "DUO" }

    private fun view(): MonkeyView {
        ctx.getSharedPreferences("settai_v3", 0).edit().clear().commit()
        ChatHub.settings.gags = false
        ChatHub.settings.batterySaver = false
        ChatHub.settings.chatButton = true
        CharacterRegistry.select("monkey")
        val v = MonkeyView(ctx, LandingE2ETest.Host())
        v.debugNoNightCampfire = true
        v.layout(0, 0, 1080, 2340)
        v.debugFrames(60)
        v.debugSurf("FLOOR", frac = 0.5f)
        v.debugFrames(10)
        v.debugQuiet = true
        return v
    }

    private var clock = 90_000L
    private fun send(v: MonkeyView, a: Int, x: Float, y: Float) {
        val e = MotionEvent.obtain(clock, clock, a, x, y, 0)
        v.dispatchTouchEvent(e); e.recycle()
    }
    private fun frame(v: MonkeyView, n: Int = 1) { v.debugFrames(n); v.draw(Canvas(bmp)) }

    @Test fun iconSitsTopLeftOfTheHeadAndOpensFriendChats() {
        val v = view()
        frame(v, 5)
        assertTrue(v.debugFriendsIconVisible)
        val p = FloatArray(2); v.debugFriendsIcon(p)
        val face = RectF(); v.debugFaceRect(face)
        assertTrue("left of the face centre", p[0] < face.centerX())
        assertTrue("in the upper half of the head", p[1] < face.centerY())
        val chat = FloatArray(2); v.debugChatFab(chat)
        assertTrue("clear of the chat button", Math.hypot((p[0] - chat[0]).toDouble(), (p[1] - chat[1]).toDouble()) > v.debugChatFabRadius * 1.5)
        send(v, MotionEvent.ACTION_DOWN, p[0], p[1])
        ShadowSystemClock.advanceBy(Duration.ofMillis(80)); clock += 80
        send(v, MotionEvent.ACTION_UP, p[0], p[1])
        assertEquals(1, v.debugFriendsOpened)
    }

    @Test fun restingButtonsAreReadableOnAWhiteScreen() {
        val v = view()
        frame(v, 5)
        val big = Bitmap.createBitmap(1080, 2340, Bitmap.Config.ARGB_8888)
        big.eraseColor(Color.WHITE)
        v.draw(Canvas(big))
        val chat = FloatArray(2); v.debugChatFab(chat)
        // the ring around the faint button must be clearly darker than white
        var darkest = 255
        val r = v.debugChatFabRadius.toInt() + 3
        for (dx in -r..r) for (dy in -r..r) {
            val x = (chat[0] + dx).toInt(); val y = (chat[1] + dy).toInt()
            if (x !in 0 until 1080 || y !in 0 until 2340) continue
            val c = big.getPixel(x, y)
            darkest = minOf(darkest, (Color.red(c) + Color.green(c) + Color.blue(c)) / 3)
        }
        assertTrue("faint button visible on white (darkest=$darkest)", darkest < 175)
    }
}
