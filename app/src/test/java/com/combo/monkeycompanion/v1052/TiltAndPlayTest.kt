package com.combo.monkeycompanion.v1052

import androidx.test.core.app.ApplicationProvider
import com.combo.monkeycompanion.ai.ChatHub
import com.combo.monkeycompanion.brain.Distribution
import com.combo.monkeycompanion.brain.LongPressMenu
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.landing.LandingE2ETest
import com.combo.monkeycompanion.mind.MindHub
import com.combo.monkeycompanion.overlay.Feel
import com.combo.monkeycompanion.overlay.MonkeyView
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** v10.52: tilt rolls smoothly, bounces at most twice and then rests, buzzes only on those bumps; Play build has no Screen Smash. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class TiltAndPlayTest {
    private val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Before fun clean() { ChatHub.init(ctx); MindHub.init(ctx); MindHub.neighbourMode = "SOLO" }
    @After fun after() { MindHub.neighbourMode = "DUO"; CharacterRegistry.select("monkey"); Distribution.screenCapture = true }

    private fun view(id: String = "monkey", buzz: Int = 1): MonkeyView {
        ctx.getSharedPreferences("settai_v3", 0).edit().clear().commit()
        ChatHub.settings.gags = false; ChatHub.settings.batterySaver = false; ChatHub.settings.roam = false
        ChatHub.settings.touchFeel = true; ChatHub.settings.tiltBuzz = buzz
        CharacterRegistry.select(id)
        val v = MonkeyView(ctx, LandingE2ETest.Host())
        v.layout(0, 0, 1080, 2340)
        v.debugFrames(60)
        v.debugSurf("FLOOR", frac = 0.45f)
        v.debugFrames(10)
        v.debugQuiet = true
        synchronized(Feel.log) { Feel.log.clear() }
        return v
    }
    private var tMs = 5_000L
    private fun feed(v: MonkeyView, x: Float, y: Float, n: Int, each: () -> Unit = {}) = repeat(n) {
        v.debugTiltFeed(x, y, 0.3f, tMs, 1f / 60f); v.debugFrames(1); tMs += 16; each()
    }

    @Test fun aHardTiltBouncesAtMostTwiceThenRestsQuietly() {
        val v = view()
        v.debugPlace(400f, onFloor = true)
        feed(v, -9.6f, 0.4f, 240)      // on its side, right side down, 4 s
        assertTrue("at most two bump buzzes, got ${v.debugTiltBuzzes}", v.debugTiltBuzzes in 1..2)
        val x = v.debugBox().left; val b = v.debugTiltBuzzes
        feed(v, -9.6f, 0.4f, 60)
        assertEquals("resting against the edge", x, v.debugBox().left, 0.5f)
        assertEquals("no more buzzing while it rests", b, v.debugTiltBuzzes)
        assertFalse(v.debugHidden)
    }

    @Test fun tiltVibrationOffMeansNoBuzzAtAll() {
        val v = view(buzz = 0)
        v.debugPlace(400f, onFloor = true)
        feed(v, -9.6f, 0.4f, 240)
        assertEquals(0, v.debugTiltBuzzes)
    }

    @Test fun noFrozenMidAirBetweenGentleAndSteepTilt() {
        val v = view()
        v.debugPlace(400f, onFloor = true)
        val floorTop = v.debugXY[2]
        feed(v, 0.2f, -9.8f, 50)       // upside down: it leaves the floor
        assertTrue("left the floor", v.debugBox().top < floorTop - 100f)
        feed(v, 4.1f, 8.9f, 240)       // ~25°: used to freeze in mid-air here
        assertTrue("came back down to the floor (top=${v.debugBox().top}, floor=$floorTop)", v.debugBox().top > floorTop - 60f)
        feed(v, 0.2f, 9.8f, 60)
        assertFalse("upright on the floor: the roll is over", v.debugTiltOwns)
    }

    @Test fun movementIsSmoothFrameToFrame() {
        val v = view()
        v.debugPlace(300f, onFloor = true)
        var last = v.debugBox().left; var maxStep = 0f
        feed(v, -6.9f, 6.9f, 120) { val x = v.debugBox().left; maxStep = maxOf(maxStep, kotlin.math.abs(x - last)); last = x }
        assertTrue("no jumps (largest step ${maxStep}px)", maxStep < 40f)
    }

    /** v10.130.3: a phone lying almost flat used to send everybody sliding to one side. */
    @Test fun anAlmostFlatPhoneNeverMakesAnybodySlide() {
        val v = view(); v.debugPlace(400f, onFloor = true); val x = v.debugBox().left
        feed(v, 1.6f, 0.3f, 90); feed(v, -1.4f, -0.5f, 90)
        assertFalse(v.debugTiltOwns); assertEquals(x, v.debugBox().left, 0.5f)
    }

    /** v10.130.3: he slid to the side, and the phone stays tilted: he gets up again instead of walking against the tilt. */
    @Test fun afterARestAtTheSideHeLivesOnEvenIfThePhoneStaysTilted() {
        val v = view(); v.debugPlace(0f, onFloor = true)
        feed(v, 6.9f, 6.9f, 12); assertTrue(v.debugTiltOwns)   // (the live stage ticks too, so this clock runs twice as fast)
        feed(v, 6.9f, 6.9f, 110); assertFalse(v.debugTiltOwns)
        feed(v, 6.9f, 6.9f, 30); assertFalse("not grabbed again at the same tilt", v.debugTiltOwns)
    }

    @Test fun camoHoldsOnWithHisFeet() {
        val v = view("chameleon"); v.debugPlace(400f, onFloor = true); val x = v.debugBox().left
        feed(v, -9.6f, 0.4f, 60); assertFalse(v.debugTiltOwns); assertEquals(x, v.debugBox().left, 12f)
    }

    /** v10.130.3: floor, side, top, and always head first. */
    @Test fun camoWalksRoundTheEdgesHeadFirst() {
        val v = view("chameleon"); ChatHub.settings.roam = true; v.debugRefreshSettings()
        val seen = LinkedHashSet<String>(); var wrong = 0; var steps = 0; var last = v.debugBox(); var lastKind = v.debugSurfKind
        for (i in 0 until 30 * 420) {
            v.debugFrames(1, 1f / 30f); val b = v.debugBox(); val kind = v.debugSurfKind; seen += kind
            if (kind == lastKind) { val d = if (kind.startsWith("WALL")) b.top - last.top else b.left - last.left; if (kotlin.math.abs(d) in 1f..6f) { steps++; if (d * v.debugFacing < 0f) wrong++ } }
            last = b; lastKind = kind
            if ("CEIL" in seen && seen.any { it.startsWith("WALL") } && steps > 1500) break
        }
        assertTrue("walked on $seen ($steps steps)", "CEIL" in seen && seen.any { it.startsWith("WALL") })
        assertTrue("$wrong of $steps steps backwards", wrong <= steps / 50)
    }

    /** v10.131.1 he walks most of the time and slowly, so his walk runs at 30 pictures a second, not at full speed. */
    @Test fun camoWalksWithoutEatingTheBattery() {
        val v = view("chameleon"); ChatHub.settings.roam = true; v.debugRefreshSettings(); var walking = 0; var calm = 0
        for (i in 0 until 30 * 120) { v.debugFrames(1, 1f / 30f); if (v.debugState == com.combo.monkeycompanion.brain.MonkeyState.WALK) { walking++; if (v.adaptiveFrameDelayMs() == 33L) calm++ } }
        assertTrue("walked only $walking frames", walking > 300)
        assertTrue("$calm of $walking walking frames at 30 a second", calm > walking * 0.8f)
    }

    @Test fun playBuildHasNoScreenSmash() {
        Distribution.screenCapture = true
        assertTrue("smash" in LongPressMenu.groupItems("g_games"))
        Distribution.screenCapture = false
        assertFalse("smash" in LongPressMenu.groupItems("g_games"))
        assertTrue("sling_game" in LongPressMenu.groupItems("g_games"))
        val ring = LongPressMenu.layout(LongPressMenu.defaults(), emptyList(), emptyList(), false)
        assertFalse("smash" in ring.main + ring.more)
    }
}
