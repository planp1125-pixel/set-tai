package com.combo.monkeycompanion.visits

import android.graphics.Bitmap
import android.graphics.Canvas
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.Signatures
import com.combo.monkeycompanion.character.AutoAnna
import com.combo.monkeycompanion.character.Bubbu
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.character.Camo
import com.combo.monkeycompanion.character.Clucky
import com.combo.monkeycompanion.character.Paati
import com.combo.monkeycompanion.character.Tavvu
import com.combo.monkeycompanion.character.Wear
import com.combo.monkeycompanion.engine.CharacterProfiles
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.ChameleonArt
import com.combo.monkeycompanion.rig.FunFx
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.rig.ScreenFx
import com.combo.monkeycompanion.v5.ClipLines
import com.combo.monkeycompanion.world.Population
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.random.Random

/** v10.127 Paati, Auto Anna, Bubbu, Tavvu and Clucky: known everywhere, and every power draws on the whole screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NewCharactersTest {
    private val both = listOf(Paati, AutoAnna, Bubbu, Tavvu, Clucky, Camo)

    @Test fun theyAreKnownEverywhere() {
        assertSame(Paati, CharacterRegistry.byId("grandma")); assertSame(AutoAnna, CharacterRegistry.byId("auto anna"))
        for (c in both) {
            assertTrue(c.id in Population.allIds); assertEquals(c.id, CharacterProfiles.of(c).id)
            assertEquals(c.name, Population.displayName(c.id))
            assertNotNull(Signatures.intro(c.id)); assertNotNull(Signatures.exit(c.id))
            assertTrue(ClipLines.pool(c.id) !== ClipLines.custom)
            assertEquals(if (c === Camo) 4 else 3, c.powers.size); assertSame(c.powers.first(), c.signaturePower)
        }
    }

    @Test fun everyPowerDrawsInEveryPhase() {
        val c = Canvas(Bitmap.createBitmap(540, 1100, Bitmap.Config.ARGB_8888)); val fx = ScreenFx()
        for (ch in both) for (pw in ch.powers) {
            fx.powerId = pw.id
            val plan = pw.plan(0.3f, 0f, false, Random(5)); assertTrue(pw.id, plan.any { FunFx.handles(pw.id, it.phase) })
            for ((leg, step) in plan.withIndex()) { fx.leg = leg; var k = 0f; while (k <= 1f) { if (fx.wants(step.phase, pw)) fx.draw(c, 540f, 1100f, step.phase, k, k * step.secs, false, 160f, 1000f, 150f, 900f, 2f, 170f, 880f, 1); k += 0.04f } }
        }
    }

    @Test fun autoAnnaNeverLeavesHisSeat() {
        for (s in MonkeyState.entries) {
            val p = Pose(); p.reset(); val a = AnimContext(); a.stateSecs = 0.7f
            if (s == MonkeyState.POWER) { a.power = AutoAnna.powers[0]; a.powerPhase = PowerPhase.POSE; a.powerK = 0.5f }
            AutoAnna.fill(p, s, 0.7f, 0.7f, a, Wear(AutoAnna))
            assertTrue("$s", p.armRRaise <= 58f && p.skate == 0f && kotlin.math.abs(p.bodyRot) <= 14f)
        }
    }

    @Test fun camoShowsColoursMostOfTheTimeAndHisLightsCanBeSwitchedOff() {
        val see = listOf(ChameleonArt.GLASS, ChameleonArt.GLASS_LIGHTS)
        val glass = (0 until 120).count { Camo.styleFor(MonkeyState.IDLE, it.toFloat(), true, true) in see }
        assertTrue("glass for $glass of 120 seconds", glass in 18..50)
        for (s in MonkeyState.entries) for (i in 0..40) {
            assertTrue(Camo.styleFor(s, i * 3f, false, true) in listOf(ChameleonArt.GLASS, ChameleonArt.FULL))
            assertTrue(Camo.styleFor(s, i * 3f, true, false) !in see)
        }
    }

    @Test fun camoReallyStepsAndHisFeetKeepUpWithTheGround() {
        val a = AnimContext(); a.walkDp = 34f; val p = Pose(); val w = Wear(Camo)
        fun turns(st: Float): Float { p.reset(); Camo.fill(p, MonkeyState.WALK, st, st, a, w); assertEquals(0f, p.bodyRot, 0.01f); assertEquals(1f, p.dvSpell, 0.01f); return p.phase }
        val perSecond = turns(3f) - turns(2f); val dp = ChameleonArt.STRIDE * 0.66f * CharacterProfiles.of(Camo).drawScale
        assertEquals(34f, perSecond * dp, 0.5f); assertTrue(CharacterProfiles.of(Camo).walksScreenEdges && !Wear(Camo).has("branch"))
    }

    /** v10.130.2 the phone draws through the smooth blend: steps, light style and tongue must come out of it untouched. */
    @Test fun theSmoothBlendKeepsHisStepsAndColours() {
        val e = com.combo.monkeycompanion.engine.anim.AnimEngine(); val cur = Pose(); val to = Pose(); val a = AnimContext(); a.walkDp = 34f; val w = Wear(Camo); val seen = HashSet<Int>(); var last = -1f
        for (i in 0 until 1800) { val t = i / 30f; Camo.fill(to, if (i < 900) MonkeyState.WALK else MonkeyState.IDLE, t, t, a, w); e.smoothPose(cur, to, 1f / 30f, 0.37f)
            assertEquals(to.code, cur.code); assertTrue(cur.phase > last); last = cur.phase; if (i > 900) seen += cur.code; if (i == 300) assertEquals(1f, cur.dvSpell, 0.01f) }
        assertTrue("colours while resting: $seen", seen.size >= 4)
    }

    /** v10.130 no giant copies: Camo and Tavvu stay on the screen themselves, at their own size, all through their powers. */
    @Test fun camoAndTavvuDoTheirPowersThemselves() {
        for ((ch, ids) in listOf(Camo to listOf("bug_catch", "light_show", "paint_screen"), Tavvu to listOf("tongue_catch", "glass_splat"))) for (pw in ch.powers.filter { it.id in ids }) {
            val a = AnimContext(); a.power = pw; val p = Pose()
            for ((leg, step) in pw.plan(0.78f, 0f, false, Random(3)).withIndex()) for (i in 0..20) {
                a.powerLeg = leg; a.powerPhase = step.phase; a.powerK = i / 20f; p.reset(); ch.fill(p, MonkeyState.POWER, i * 0.1f, i * 0.1f, a, Wear(ch))
                assertTrue("${pw.id} $leg $i", p.fade > 0.99f && p.size in 0.9f..1.15f)
            }
        }
    }

    @Test fun everybodyHidesAtAboutTheSameSize() {
        for (ch in CharacterRegistry.all) {
            val n = 700; val b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888); val r = ch.newRenderer(); val w = Wear(ch); r.wear = w
            com.combo.monkeycompanion.overlay.EdgePeek().draw(Canvas(b), ch, r, w, 2, 500f, 350f, head = 132f, out = 0f, t = 0.35f, gap = false)
            var lo = n; var hi = 0; for (y in 0 until 500 step 3) for (x in 0 until n step 3) if ((b.getPixel(x, y) ushr 24) > 120) { lo = minOf(lo, x); hi = maxOf(hi, x) }
            assertTrue("${ch.id} ${hi - lo}", hi - lo in 110..186)   // about 40 to 60 dp on the edge
        }
    }

    /** Counts how many things are painted; paints nothing. */
    private class Counter : Canvas() {
        var n = 0
        override fun drawPath(path: android.graphics.Path, paint: android.graphics.Paint) { n++ }
        override fun drawCircle(cx: Float, cy: Float, radius: Float, paint: android.graphics.Paint) { n++ }
        override fun drawOval(oval: android.graphics.RectF, paint: android.graphics.Paint) { n++ }
        override fun drawOval(l: Float, t: Float, r: Float, b: Float, paint: android.graphics.Paint) { n++ }
        override fun drawRect(rect: android.graphics.RectF, paint: android.graphics.Paint) { n++ }
        override fun drawRect(l: Float, t: Float, r: Float, b: Float, paint: android.graphics.Paint) { n++ }
        override fun drawRoundRect(rect: android.graphics.RectF, rx: Float, ry: Float, paint: android.graphics.Paint) { n++ }
        override fun drawRoundRect(l: Float, t: Float, r: Float, b: Float, rx: Float, ry: Float, paint: android.graphics.Paint) { n++ }
        override fun drawLine(x0: Float, y0: Float, x1: Float, y1: Float, paint: android.graphics.Paint) { n++ }
        override fun drawArc(oval: android.graphics.RectF, start: Float, sweep: Float, useCenter: Boolean, paint: android.graphics.Paint) { n++ }
        override fun drawText(text: String, x: Float, y: Float, paint: android.graphics.Paint) { n++ }
    }

    /**
     * v10.131.1 the owner's battery rule: a new character never costs more battery than the ones we already have. The
     * heaviest old one (Tara) paints about 256 things per picture; Camo had crept up to 355 before this test existed.
     */
    @Test fun nobodyIsHeavierToDrawThanTheOthers() {
        for (ch in CharacterRegistry.all) for (s in listOf(MonkeyState.IDLE, MonkeyState.WALK)) {
            val c = Counter(); val p = Pose(); val a = AnimContext(); val w = Wear(ch); val r = ch.newRenderer(); r.wear = w; val rig = com.combo.monkeycompanion.rig.MonkeyRig(); val frames = 400
            for (i in 0 until frames) { val t = i * 0.25f; a.stateSecs = t; p.reset(); ch.fill(p, s, t, t, a, w); rig.layout(p, 144f, 330f, 1.3f * CharacterProfiles.of(ch).drawScale, 1f); r.draw(c, rig, p, t) }
            val each = c.n / frames
            assertTrue("${ch.id} $s paints $each things per picture; the limit is 290", each in 15..290)
        }
    }

    @Test fun hisShortCutCrossesTheScreen() {
        val legs = AutoAnna.powers[0].plan(0.5f, 0f, false, Random(1)).filter { it.phase == PowerPhase.FLY }
        assertTrue(legs.count { it.tx < 0.15f } >= 2 && legs.count { it.tx > 0.85f } >= 2)
        assertEquals(0f, legs.last().ty, 0.001f)
    }
}
