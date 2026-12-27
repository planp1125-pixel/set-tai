package com.combo.monkeycompanion.visits

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import com.combo.monkeycompanion.TestPaths
import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.character.CustomCharacter
import com.combo.monkeycompanion.character.CustomCompanionSpec
import com.combo.monkeycompanion.character.FacialHairStyle
import com.combo.monkeycompanion.character.Wear
import com.combo.monkeycompanion.overlay.EdgePeek
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.character.OutfitStyle
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.MonkeyRig
import com.combo.monkeycompanion.rig.Pose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/**
 * v10.98 previews -> build/test-out/peek/: the head-and-hand peek from each edge, and a friend's request and
 * message as they peek in on the overlay (with the "1 of 2" badge).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EdgePeekPreviewTest {
    private val beard = CustomCharacter(CustomCompanionSpec(id = "custom_peek", name = "Mani"))
    private val glasses = CustomCharacter(CustomCompanionSpec(id = "custom_peek2", name = "Ravi",
        facialHair = FacialHairStyle.MOUSTACHE_CLASSIC, glasses = true))

    private fun save(b: Bitmap, name: String) {
        TestPaths.out("peek/$name").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun edgePeeksFromEverySide() {
        val chars: List<Character> = listOf(beard, glasses, CharacterRegistry.byId("monkey")!!, CharacterRegistry.byId("superboy")!!)
        val cell = 220; val outs = listOf(0f, 0.5f, 1f)
        val cols = outs.size * 3
        val b = Bitmap.createBitmap(cell * cols, cell * chars.size, Bitmap.Config.ARGB_8888)
        val c = Canvas(b); c.drawColor(Color.rgb(0xEE, 0xF1, 0xF4))
        val line = Paint().apply { color = Color.rgb(0x60, 0x70, 0x80); strokeWidth = 2f }
        chars.forEachIndexed { row, ch ->
            val renderer = ch.newRenderer()
            val wear = Wear(ch)
            renderer.wear = wear
            var col = 0
            for (side in listOf(1, -1, 2)) for (out in outs) {
                val peek = EdgePeek()
                val x0 = col * cell.toFloat(); val y0 = row * cell.toFloat()
                c.save(); c.clipRect(x0, y0, x0 + cell, y0 + cell); c.translate(x0, y0)
                val edge = when (side) { 1 -> cell - 30f; -1 -> 30f; else -> cell - 30f }
                when (side) {
                    1, -1 -> c.drawLine(edge, 0f, edge, cell.toFloat(), line)
                    else -> c.drawLine(0f, edge, cell.toFloat(), edge, line)
                }
                peek.draw(c, ch, renderer, wear, side, edge, if (side == 2) cell * 0.6f else cell * 0.4f, head = 120f, out = out, t = 0.4f)
                c.restore()
                assertTrue("${ch.id} side $side out $out head inside the cell", peek.headY in 0f..cell.toFloat())
                col++
            }
        }
        save(b, "edge-peek.png")
    }

    /** v10.97.24: resting behind the edge: still, blink, look aside, ducked -> peek/rest-moves.png */
    @Test fun restingMovesBehindTheEdge() {
        val chars: List<Character> = listOf(beard, CharacterRegistry.byId("monkey")!!)
        val moves = listOf(Triple(0f, 0f, 0f), Triple(1f, 0f, 0f), Triple(0f, 1f, 0f), Triple(0f, 0f, 0.6f))
        val cell = 220
        val b = Bitmap.createBitmap(cell * moves.size * 3, cell * chars.size, Bitmap.Config.ARGB_8888)
        val c = Canvas(b); c.drawColor(Color.rgb(0xEE, 0xF1, 0xF4))
        val line = Paint().apply { color = Color.rgb(0x60, 0x70, 0x80); strokeWidth = 2f }
        chars.forEachIndexed { row, ch ->
            val renderer = ch.newRenderer(); val wear = Wear(ch); renderer.wear = wear
            var col = 0
            for (side in listOf(1, -1, 2)) for ((blink, look, duck) in moves) {
                val peek = EdgePeek()
                val x0 = col * cell.toFloat(); val y0 = row * cell.toFloat()
                c.save(); c.clipRect(x0, y0, x0 + cell, y0 + cell); c.translate(x0, y0)
                val edge = when (side) { 1 -> cell - 30f; -1 -> 30f; else -> cell - 30f }
                if (side == 2) c.drawLine(0f, edge, cell.toFloat(), edge, line) else c.drawLine(edge, 0f, edge, cell.toFloat(), line)
                peek.draw(c, ch, renderer, wear, side, edge, if (side == 2) cell * 0.6f else cell * 0.4f, head = 120f, out = 0f, t = 0.35f,
                    gap = false, blink = blink, look = look, duck = duck)
                c.restore(); col++
            }
        }
        save(b, "rest-moves.png")
    }

    /** v10.97.20: a custom character in everyday clothes, Zoom's suit and Bolt's armour -> peek/costumes.png */
    @Test fun costumesForCustomCharacters() {
        val base = CustomCompanionSpec(id = "custom_costume", name = "Mani")
        val ids = listOf("everyday", "zoom", "bolt")
        val specs = ids.map { base.wearCostume(it) }
        assertEquals(listOf(OutfitStyle.TSHIRT_CARGO, OutfitStyle.SUPER_SUIT, OutfitStyle.IRON_ARMOUR_SUIT), specs.map { it.outfitStyle })
        assertEquals(ids, specs.map { it.costume })
        // the face, hair and body are untouched, and the costume is saved
        specs.forEach { assertEquals(base.faceMesh, it.faceMesh); assertEquals(base.bodyBuild, it.bodyBuild) }
        assertEquals("bolt", CustomCompanionSpec.fromJson(specs[2].toJson())?.costume)
        val cell = 300
        val b = Bitmap.createBitmap(cell * ids.size, cell, Bitmap.Config.ARGB_8888)
        val c = Canvas(b); c.drawColor(Color.rgb(0xEE, 0xF1, 0xF4))
        specs.forEachIndexed { i, spec ->
            val ch = CustomCharacter(spec)
            val renderer = ch.newRenderer(); val wear = Wear(ch); renderer.wear = wear
            val rig = MonkeyRig(); val pose = Pose()
            ch.fill(pose, MonkeyState.IDLE, 0.4f, 0.4f, AnimContext(), wear)
            rig.layout(pose, i * cell + cell / 2f, cell * 0.92f, cell * 0.80f / MonkeyRig.HEIGHT, 1f)
            renderer.draw(c, rig, pose, 0.4f)
        }
        save(b, "costumes.png")
    }

    /** v10.98 Thapaal the postman parrot: rest, wing flight, his three powers, his edge peek and a friend message he brings. */
    @Test fun thapaalTheParrot() {
        val ch = com.combo.monkeycompanion.character.Thapaal
        assertEquals(ch, CharacterRegistry.byId("parrot"))
        assertEquals(com.combo.monkeycompanion.engine.swipe.SwipeTravel.Style.WINGS,
            com.combo.monkeycompanion.engine.swipe.SwipeTravel.styleFor("parrot", false))
        val cell = 300
        val shots = listOf<Pair<String, (Pose, AnimContext) -> Unit>>(
            "rest" to { _, _ -> },
            "fly" to { p, _ -> p.dvFire = 1f; p.shadow = 0f; p.armLRaise = 100f; p.armRRaise = 100f; p.bodyRot = 10f },
            "letter" to { _, a -> a.power = com.combo.monkeycompanion.brain.LetterDeliveryPower; a.powerK = 0.72f },
            "song" to { _, a -> a.power = com.combo.monkeycompanion.brain.KeeKeeSongPower; a.powerK = 0.5f },
            "spin" to { _, a -> a.power = com.combo.monkeycompanion.brain.FeatherSpinPower; a.powerK = 0.86f },
        )
        val b = Bitmap.createBitmap(cell * (shots.size + 1), cell, Bitmap.Config.ARGB_8888)
        val c = Canvas(b); c.drawColor(Color.rgb(0xEE, 0xF1, 0xF4))
        shots.forEachIndexed { i, (name, set) ->
            val renderer = ch.newRenderer(); val wear = Wear(ch); renderer.wear = wear
            val rig = MonkeyRig(); val pose = Pose(); val a = AnimContext()
            val state = if (name in setOf("letter", "song", "spin")) MonkeyState.POWER else MonkeyState.IDLE
            set(pose, a)
            ch.fill(pose, state, 0.4f, 0.4f, a, wear)
            set(pose, a)
            rig.layout(pose, i * cell + cell / 2f, cell * 0.88f, cell * 0.74f / MonkeyRig.HEIGHT, 1f)
            renderer.draw(c, rig, pose, 0.4f)
        }
        // the edge peek face, big
        val st = com.combo.monkeycompanion.rig.PeekFace.State().apply { tw = 90f; cy = cell / 2f; t = 0.3f }
        c.save(); c.translate(shots.size * cell + 60f, 0f); ch.peek.draw(c, Wear(ch), st); c.restore()
        save(b, "parrot.png")

        // a friend whose companion is Thapaal sends a message: it pops in with him (and his kee-kee)
        val ctx = RuntimeEnvironment.getApplication()
        val d = ctx.resources.displayMetrics.density
        val w = (276 * d).toInt(); val h = (265 * d).toInt()
        val v = VisitActorView(ctx, VisitMessage(9, "kavi", "parrot", "Kee-kee! Coming to the match tonight? ⚽", VisitKind.TEXT), "Kavi", onDeparted = {})
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, w, h)
        val sheet = Bitmap.createBitmap(w * 3, h, Bitmap.Config.ARGB_8888)
        val sc = Canvas(sheet)
        fun shot(): Bitmap { val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas(bmp).apply { drawColor(Color.rgb(0xEE, 0xF1, 0xF4)); v.draw(this) }; return bmp }
        shot()
        listOf(500L, 900L, 3000L).forEachIndexed { i, ms -> ShadowSystemClock.advanceBy(Duration.ofMillis(ms)); sc.drawBitmap(shot(), i * w.toFloat(), 0f, null) }
        save(sheet, "parrot-message.png")
    }

    /** v10.99 Pori the baby dragon: rest, flight, fire-breath pose, sky loop, peek; then his two full-screen moments. */
    @Test fun poriTheDragon() {
        val ch = com.combo.monkeycompanion.character.Pori
        assertEquals(ch, CharacterRegistry.byId("dragon"))
        assertEquals(ch, CharacterRegistry.byId("pori"))
        val cell = 300
        val fire = com.combo.monkeycompanion.brain.FireBreathPower
        val shots = listOf<Pair<String, (Pose, AnimContext) -> Unit>>(
            "rest" to { _, _ -> },
            "fly" to { p, _ -> p.dvFire = 1f; p.shadow = 0f; p.armLRaise = 100f; p.armRRaise = 100f; p.bodyRot = 10f },
            "inhale" to { _, a -> a.power = fire; a.powerPhase = com.combo.monkeycompanion.brain.PowerPhase.BREATH; a.powerK = 0.25f },
            "blow" to { _, a -> a.power = fire; a.powerPhase = com.combo.monkeycompanion.brain.PowerPhase.BREATH; a.powerK = 0.6f },
            "angry" to { _, _ -> },
        )
        val b = Bitmap.createBitmap(cell * (shots.size + 1), cell, Bitmap.Config.ARGB_8888)
        val c = Canvas(b); c.drawColor(Color.rgb(0xEE, 0xF1, 0xF4))
        shots.forEachIndexed { i, (name, set) ->
            val renderer = ch.newRenderer(); val wear = Wear(ch); renderer.wear = wear
            val rig = MonkeyRig(); val pose = Pose(); val a = AnimContext()
            val state = when (name) { "inhale", "blow" -> MonkeyState.POWER; "angry" -> MonkeyState.ANGRY; else -> MonkeyState.IDLE }
            set(pose, a)
            ch.fill(pose, state, 0.4f, 0.4f, a, wear)
            if (name == "fly") set(pose, a)
            rig.layout(pose, i * cell + cell / 2f, cell * 0.88f, cell * 0.72f / MonkeyRig.HEIGHT, 1f)
            renderer.draw(c, rig, pose, 0.4f)
        }
        val st = com.combo.monkeycompanion.rig.PeekFace.State().apply { tw = 90f; cy = cell / 2f + 20f; t = 0.3f }
        c.save(); c.translate(shots.size * cell + 60f, 0f); ch.peek.draw(c, Wear(ch), st); c.restore()
        save(b, "dragon.png")

        // the full-screen moments on three phone-sized screens (each clipped to its own screen):
        // fire breath (k 0.6), grow big looking around (k 0.3) and the roar (k 0.55)
        val w = 540; val h = 1080
        val sheet = Bitmap.createBitmap(w * 3, h, Bitmap.Config.ARGB_8888)
        val sc = Canvas(sheet); sc.drawColor(Color.rgb(0xDD, 0xE3, 0xEA))
        val fx = com.combo.monkeycompanion.rig.ScreenFx()
        listOf(Triple("firebreath", com.combo.monkeycompanion.brain.PowerPhase.BREATH, 0.6f),
            Triple("dragon_giant", com.combo.monkeycompanion.brain.PowerPhase.PEEK, 0.24f),
            Triple("dragon_giant", com.combo.monkeycompanion.brain.PowerPhase.PEEK, 0.55f)).forEachIndexed { i, (id, ph, k) ->
            sc.save(); sc.translate(i * w.toFloat(), 0f); sc.clipRect(0f, 0f, w.toFloat(), h.toFloat())
            fx.powerId = id
            fx.draw(sc, w.toFloat(), h.toFloat(), ph, k, 1.3f, false, 90f, 980f, 90f, 860f, 1.5f, 110f, 860f, 1)
            sc.restore()
        }
        save(sheet, "dragon-screen.png")
    }

        /** v10.99 every built-in character side by side at rest, to keep a new one at the same polish as the rest. */
    @Test fun lineupOfEveryCharacter() {
        val all = CharacterRegistry.all
        val cell = 240; val cols = 8; val rows = (all.size + cols - 1) / cols
        val b = Bitmap.createBitmap(cell * cols, cell * rows, Bitmap.Config.ARGB_8888)
        val c = Canvas(b); c.drawColor(Color.rgb(0xEE, 0xF1, 0xF4))
        all.forEachIndexed { i, ch ->
            val renderer = ch.newRenderer(); val wear = Wear(ch); renderer.wear = wear   // its own Wear: never touch the shared cache
            val rig = MonkeyRig(); val pose = Pose()
            ch.fill(pose, MonkeyState.IDLE, 0.4f, 0.4f, AnimContext(), wear)
            rig.layout(pose, (i % cols) * cell + cell / 2f, (i / cols) * cell + cell * 0.9f, cell * 0.72f / MonkeyRig.HEIGHT, 1f)
            renderer.draw(c, rig, pose, 0.4f)
        }
        save(b, "lineup.png")
    }

        /**
     * v10.99.6 every built-in character fits its overlay window, drawn exactly as the app sizes it (box 96 x 118 dp,
     * feet 7 dp above its bottom, rig 0.66 dp per unit x the character's drawScale), at rest and through its hover bob.
     * The window grows with the Size setting by the same factor as the body, so fitting at Normal = fitting at every
     * size. Prints each character's free margins; the new ones must not touch any edge. fit.png shows every box.
     */
    @Test fun everyCharacterFitsItsWindow() {
        val px = 3f   // px per dp
        val bw = (96 * px).toInt(); val bh = (118 * px).toInt(); val ground = bh - 7 * px
        val all = CharacterRegistry.all
        val sheet = Bitmap.createBitmap(bw * all.size, bh, Bitmap.Config.ARGB_8888)
        val sc = Canvas(sheet); sc.drawColor(Color.rgb(0xEE, 0xF1, 0xF4))
        val border = Paint().apply { style = Paint.Style.STROKE; color = Color.RED; strokeWidth = 2f }
        val cut = ArrayList<String>()
        all.forEachIndexed { i, ch ->
            val scale = 0.66f * px * com.combo.monkeycompanion.engine.CharacterProfiles.of(ch).drawScale
            var top = bh; var bottom = bh; var left = bw; var right = bw
            for (tt in floatArrayOf(0.1f, 0.5f, 0.9f, 1.3f, 1.7f, 2.1f, 2.5f)) {
                val b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
                val renderer = ch.newRenderer(); val wear = Wear(ch); renderer.wear = wear
                val rig = MonkeyRig(); val pose = Pose()
                ch.fill(pose, MonkeyState.IDLE, tt, tt, AnimContext(), wear)
                rig.layout(pose, bw / 2f, ground, scale, 1f)
                renderer.draw(Canvas(b), rig, pose, tt)
                val row = IntArray(bw)
                var minY = bh; var maxY = -1; var minX = bw; var maxX = -1
                for (y in 0 until bh) { b.getPixels(row, 0, bw, 0, y, bw, 1)
                    for (x in 0 until bw) if ((row[x] ushr 24) > 40) { if (y < minY) minY = y; if (y > maxY) maxY = y; if (x < minX) minX = x; if (x > maxX) maxX = x } }
                top = minOf(top, minY); bottom = minOf(bottom, bh - 1 - maxY); left = minOf(left, minX); right = minOf(right, bw - 1 - maxX)
                if (tt == 0.1f) sc.drawBitmap(b, i * bw.toFloat(), 0f, null)
            }
            sc.drawRect(i * bw + 1f, 1f, (i + 1) * bw - 1f, bh - 1f, border)
            println("FIT ${ch.id}: free top ${top / px}dp bottom ${bottom / px}dp left ${left / px}dp right ${right / px}dp")
            if (minOf(top, bottom, left, right) <= 0) cut += ch.id
        }
        save(sheet, "fit.png")
        println("FIT touching an edge: $cut")
        assertTrue("Thapaal and Pori fit their windows (touching: $cut)", "parrot" !in cut && "dragon" !in cut)
    }

        @Test fun friendRequestAndMessagePeekIn() {
        val ctx = RuntimeEnvironment.getApplication()
        val d = ctx.resources.displayMetrics.density
        val w = (304 * d).toInt(); val h = (316 * d).toInt()
        val appearance = CustomCompanionSpec(id = "custom_peek", name = "Mani").toJson()
        val ask = VisitMessage(1, "mani", "monkey", "", VisitKind.CAKE, appearance = appearance)
        val text = VisitMessage(2, "mani", "monkey", "Hey! Are you coming for lunch today?", VisitKind.TEXT, appearance = appearance)
        val frames = ArrayList<Bitmap>()
        fun shot(v: View): Bitmap {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp); c.drawColor(Color.rgb(0xEE, 0xF1, 0xF4))
            v.draw(c)
            return bmp
        }
        fun actor(m: VisitMessage): VisitActorView = VisitActorView(ctx, m, "Mani", onDeparted = {}).also {
            it.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            it.layout(0, 0, w, h)
        }
        val a = actor(ask)
        a.queueBadge = "1 of 2"
        shot(a)                                                   // starts the clock
        for (ms in listOf(400L, 700L, 900L)) { ShadowSystemClock.advanceBy(Duration.ofMillis(ms)); frames += shot(a) }
        a.acceptSurprise()
        for (ms in listOf(300L, 500L, 1200L)) { ShadowSystemClock.advanceBy(Duration.ofMillis(ms)); frames += shot(a) }
        val m = actor(text)
        m.queueBadge = "2 of 2"
        shot(m)
        for (ms in listOf(500L, 900L, 5000L)) { ShadowSystemClock.advanceBy(Duration.ofMillis(ms)); frames += shot(m) }
        val sheet = Bitmap.createBitmap(w * 3, h * 3, Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        frames.forEachIndexed { i, f -> c.drawBitmap(f, (i % 3) * w.toFloat(), (i / 3) * h.toFloat(), null) }
        save(sheet, "visit-peek.png")
    }
}
