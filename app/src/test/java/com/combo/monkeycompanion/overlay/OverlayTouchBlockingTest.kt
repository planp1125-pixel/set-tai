package com.combo.monkeycompanion.overlay

import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import com.combo.monkeycompanion.ai.ChatHub
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.character.CharacterRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings

/**
 * Verifies Play-review touch-blocking guarantees:
 * 1. Touchable character window stays tight to body bounds (not body + bubble + effects + armour).
 * 2. Speech bubble gets its own small touchable window only while visible, removed immediately when hidden.
 * 3. Every FLAG_NOT_TOUCHABLE overlay window obeys Android 12+ pass-through alpha <= 0.8f and is removed when idle.
 * 4. Full-screen video/game apps automatically tuck the character to the screen edge without overriding userHidden.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h780dp-xxhdpi")
class OverlayTouchBlockingTest {
    private val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()

    private class Host : OverlayHost {
        var x = 0; var y = 0; var w = 0; var h = 0
        var fx: ((Canvas) -> Unit)? = null
        var fxAdded = 0
        var bubbleX = 0; var bubbleY = 0; var bubbleW = 0; var bubbleH = 0
        var bubbleDraw: ((Canvas) -> Unit)? = null
        var bubbleTouch: ((MotionEvent) -> Boolean)? = null
        var fullscreen = false

        override fun screenWidth() = 1080
        override fun screenHeight() = 2340
        override fun placeWindow(x: Int, y: Int, w: Int, h: Int) {
            this.x = x; this.y = y; this.w = w; this.h = h
        }
        override fun showFx(draw: ((Canvas) -> Unit)?): Boolean {
            fx = draw
            if (draw != null) fxAdded++
            return draw != null
        }
        override fun placeBubbleWindow(
            x: Int, y: Int, w: Int, h: Int,
            focusable: Boolean,
            draw: ((Canvas) -> Unit)?,
            onTouch: ((MotionEvent) -> Boolean)?,
        ): Boolean {
            bubbleDraw = draw
            bubbleTouch = onTouch
            if (draw == null) {
                bubbleW = 0; bubbleH = 0
                return false
            }
            bubbleX = x; bubbleY = y; bubbleW = w; bubbleH = h
            return true
        }
        override fun isFullscreenOrGame(): Boolean = fullscreen
    }

    private fun newView(charId: String = "monkey"): Pair<MonkeyView, Host> {
        com.combo.monkeycompanion.fun5.Stage.resetImeForTest()
        ChatHub.init(ctx)
        ctx.getSharedPreferences("settai_v3", 0).edit().clear().commit()
        ChatHub.settings.batterySaver = false
        ChatHub.settings.gags = false
        ChatHub.settings.roam = false
        CharacterRegistry.select(charId)
        val host = Host()
        val v = MonkeyView(ctx, host)
        v.layout(0, 0, 1080, 2340)
        v.debugQuiet = true
        v.debugFrames(20)
        v.debugSurf("FLOOR", frac = 0.5f)
        v.debugFrames(10)
        return v to host
    }

    @Test fun characterWindowStaysTightToBodyBoundsWithBubbleAndEffects() {
        val (v, host) = newView("monkey")
        val padMax = (8f * ctx.resources.displayMetrics.density).toInt() + 1

        // 1. Idle: character window equals tight body bounds, no bubble or FX window attached.
        assertEquals(v.boxW, host.w)
        assertEquals(v.boxH, host.h)
        assertNull("no bubble window when silent", host.bubbleDraw)
        assertNull("no FX window when idle", host.fx)

        // 2. Speech bubble showing: character window stays tight to body bounds; bubble gets its own small window.
        v.debugSay("Hey! Tap any app icon right beside me without getting blocked!")
        v.debugFrames(5)
        assertEquals("character window width not enlarged by bubble", v.boxW, host.w)
        assertEquals("character window height not enlarged by bubble", v.boxH, host.h)
        assertTrue("bubble hosted in separate window", v.debugBubbleHosted)
        assertNotNull("bubble window attached while showing", host.bubbleDraw)
        assertTrue("bubble window is small (${host.bubbleW}x${host.bubbleH})", host.bubbleW in 100..900 && host.bubbleH in 60..700)

        // Tapping the bubble dismisses it and removes the bubble window once faded out.
        val now = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, host.bubbleW / 2f, host.bubbleH / 2f, 0)
        val up = MotionEvent.obtain(now, now + 40, MotionEvent.ACTION_UP, host.bubbleW / 2f, host.bubbleH / 2f, 0)
        assertTrue(host.bubbleTouch!!.invoke(down))
        assertTrue(host.bubbleTouch!!.invoke(up))
        down.recycle(); up.recycle()
        v.debugFrames(30)
        assertNull("bubble window removed once bubble hides", host.bubbleDraw)
        assertFalse(v.debugBubbleHosted)

        // 3. Superpower running: character window still stays tight; effects run in untouchable FX window and close after.
        v.debugPower(Superpower.KovamMode, false)
        assertTrue(v.debugPowerOn)
        var maxW = 0; var maxH = 0; var frames = 0
        while (v.debugPowerOn && frames < 60 * 15) {
            v.debugFrames(1); frames++
            maxW = maxOf(maxW, host.w)
            maxH = maxOf(maxH, host.h)
        }
        assertTrue("power window width stayed tight ($maxW vs ${v.boxW})", maxW <= v.boxW + padMax)
        assertTrue("power window height stayed tight ($maxH vs ${v.boxH})", maxH <= v.boxH + padMax)
        assertTrue("FX window used during power", host.fxAdded > 0)
        v.debugFrames(120)
        assertNull("FX window removed after effect ends", host.fx)
    }

    @Test fun notTouchableOverlayWindowsObeyAndroid12PassThroughAlpha() {
        val maxAlpha = OverlayPassThrough.safeAlpha(ctx)
        assertTrue("safeAlpha <= 0.8f (got $maxAlpha)", maxAlpha <= 0.8f + 1e-4f)

        val testLp = WindowManager.LayoutParams().apply {
            flags = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            alpha = 1f
        }
        OverlayPassThrough.applyIfNotTouchable(ctx, testLp)
        assertTrue("applyIfNotTouchable clamps alpha to <= 0.8f (got ${testLp.alpha})", testLp.alpha <= 0.8f + 1e-4f)

        // Exercise the real MonkeyOverlayService window creation & layout params.
        ShadowSettings.setCanDrawOverlays(true)
        ChatHub.init(ctx)
        ctx.getSharedPreferences("settai_v3", 0).edit().clear().commit()
        CharacterRegistry.select("monkey")
        val svc = Robolectric.buildService(MonkeyOverlayService::class.java).create().get()
        shadowOf(Looper.getMainLooper()).idle()
        try {
            val viewField = svc.javaClass.getDeclaredField("view").apply { isAccessible = true }
            val paramsField = svc.javaClass.getDeclaredField("params").apply { isAccessible = true }
            val fxField = svc.javaClass.getDeclaredField("fxView").apply { isAccessible = true }
            val fxParamsField = svc.javaClass.getDeclaredField("fxParams").apply { isAccessible = true }
            val bubbleRootField = svc.javaClass.getDeclaredField("bubbleRoot").apply { isAccessible = true }
            val bubbleParamsField = svc.javaClass.getDeclaredField("bubbleParams").apply { isAccessible = true }

            val mv = viewField.get(svc) as MonkeyView
            mv.layout(0, 0, svc.screenWidth(), svc.screenHeight())
            mv.debugQuiet = true
            mv.unhide()
            mv.debugFrames(30)
            mv.debugSurf("FLOOR", frac = 0.5f)
            mv.debugFrames(10)

            // FX window: FLAG_NOT_TOUCHABLE + alpha <= 0.8f, and removed on showFx(null).
            assertTrue(svc.showFx { })
            assertNotNull(fxField.get(svc))
            val fxLp = fxParamsField.get(svc) as WindowManager.LayoutParams
            assertTrue("fxView has FLAG_NOT_TOUCHABLE", (fxLp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0)
            assertTrue("fxView alpha <= 0.8f (got ${fxLp.alpha})", fxLp.alpha <= 0.8f + 1e-4f)
            svc.showFx(null)
            assertNull("fxView removed when effect stops", fxField.get(svc))
            assertNull("fxParams cleared when effect stops", fxParamsField.get(svc))

            // setTouchThrough(true) also clamps alpha <= 0.8f and restores 1f on false.
            svc.setTouchThrough(true)
            val charLp = paramsField.get(svc) as WindowManager.LayoutParams
            assertTrue((charLp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0)
            assertTrue("touchThrough alpha <= 0.8f (got ${charLp.alpha})", charLp.alpha <= 0.8f + 1e-4f)
            svc.setTouchThrough(false)
            assertEquals(1f, charLp.alpha, 0.001f)

            // Speech bubble gets its own small window while character window stays tight to body bounds.
            mv.debugSay("Testing tight overlay window!")
            mv.debugFrames(5)
            assertEquals("service character window width equals boxW", mv.boxW, charLp.width)
            assertEquals("service character window height equals boxH", mv.boxH, charLp.height)
            assertNotNull("bubbleRoot attached while showing", bubbleRootField.get(svc))
            val bubLp = bubbleParamsField.get(svc) as WindowManager.LayoutParams
            assertTrue("bubble window sized tightly (${bubLp.width}x${bubLp.height})", bubLp.width < svc.screenWidth() && bubLp.height < svc.screenHeight() / 2)

            mv.hush()
            mv.debugFrames(30)
            assertNull("bubbleRoot removed when bubble hides", bubbleRootField.get(svc))
        } finally {
            svc.onDestroy()
        }
    }

    @Test fun fullscreenAppTucksCharacterToEdgeAndRespectsUserHide() {
        val (v, host) = newView("monkey")
        assertFalse(v.debugHidden)

        // Enter full-screen video/game: character automatically tucks to the screen edge.
        host.fullscreen = true
        v.syncFullscreenDodge(force = true)
        v.debugFrames(40)
        assertTrue("hidden while fullscreen app in front", v.debugHidden)
        assertTrue("tracked as fullscreenHidden", v.fullscreenHidden)
        assertFalse("not marked userHidden", v.userHidden)
        assertTrue("window shrunk to edge tab (${host.w}px)", host.w < 100)

        // Exit full-screen app: character comes back out.
        host.fullscreen = false
        v.syncFullscreenDodge(force = true)
        v.debugFrames(5)
        assertFalse("returned after exiting fullscreen", v.debugHidden)
        assertFalse(v.fullscreenHidden)

        // Strict userHidden rule: if the user manually hid the character, fullscreen exit never unhides it.
        v.hideToEdge(1, rest = false)
        v.debugFrames(40)
        assertTrue(v.userHidden)
        host.fullscreen = true
        v.syncFullscreenDodge(force = true)
        host.fullscreen = false
        v.syncFullscreenDodge(force = true)
        assertTrue("still hidden because user hid it", v.userHidden)
        assertTrue(v.debugHidden)
    }
}
