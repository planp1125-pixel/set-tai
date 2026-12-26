package com.combo.monkeycompanion.overlay

import android.graphics.Canvas
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.character.Tara
import com.combo.monkeycompanion.engine.rope.RopeFeel
import com.combo.monkeycompanion.engine.rope.TaraRope
import com.combo.monkeycompanion.rig.TaraRopeFx
import kotlin.math.abs
import kotlin.math.min

/**
 * v10.110 Tightrope Tara's rope on the real screen: a springy rope tied to both screen edges at the height her feet stand
 * on the floor, simulated by [TaraRope] (shared), with her on it. MonkeyView feeds it where she is and what she is doing,
 * and gets back the rope's feel for her body (balance, knees) and [drop], how far her box rides above / below its
 * ground line (the rope's bounce, her flips). The rope is drawn twice with the same pixels: in her own window (inside
 * it) and in the untouchable effects window (everywhere else).
 *
 * Shaking the phone shakes the rope, tilting it moves "upright" (she leans to stay level), tapping her jiggles the
 * rope, and dragging her a little up or down pulls the rope (let go: it twangs); a bigger drag lifts her off it.
 */
internal class TaraRopeRig(private val d: Float) {
    var rope: TaraRope? = null; private set
    val feel = RopeFeel()
    private val beat = Tara.Beat()
    /** 0..1 the rope fading in (she is on it) or out (she left it). */
    var alpha = 0f; private set
    var loaded = false; private set
    /** How far her box rides below its floor line (px, - = above: the rope lifting her, a flip). */
    var drop = 0f; private set
    /** The phone's tilt (radians, + = clockwise), from the motion sensor. */
    var tilt = 0f
    /** The straight line between the ties (screen px). */
    var tieY = 0f; private set
    /** Dragging her pulls the rope (a small drag). */
    var pulling = false; private set
    private var pullFromY = 0f

    fun reset() { rope = null; alpha = 0f; loaded = false; drop = 0f; pulling = false; tilt = 0f }

    /** True while the rope (or she on it) still moves enough to need smooth frames. */
    fun moving(): Boolean = alpha > 0f && (alpha < 0.999f || (rope?.motion ?: 0f) > 0.04f || pulling)

    /**
     * One frame. [feetX] = her feet's x, [floorFeetY] = where her feet stand on the floor, [visible] = the rope is shown,
     * [load] = she is standing / sitting / lying on it. Returns the rope's feel for her body, or null when she isn't on it.
     */
    fun step(dt: Float, screenW: Float, feetX: Float, floorFeetY: Float, visible: Boolean, load: Boolean,
             state: MonkeyState, t: Float, st: Float, power: Superpower?, phase: PowerPhase, k: Float, rigScale: Float): RopeFeel? {
        var r = rope
        if (r == null || abs(r.width - screenW) > 1f) {
            r = TaraRope(screenW, d).also { it.tx = feetX.coerceIn(it.dx, screenW - it.dx); it.settle(2.5f); it.u = it.heightAt(it.tx) + it.give }
            rope = r; loaded = true
        }
        alpha = (alpha + (if (visible) dt * 4f else -dt * 3f)).coerceIn(0f, 1f)
        if (!visible && alpha <= 0f) { loaded = false; drop = 0f; pulling = false; return null }
        r.tx = feetX.coerceIn(r.dx * 2f, screenW - r.dx * 2f)
        tieY = floorFeetY - r.restHeight(screenW / 2f)
        val wasLoaded = loaded
        if (load && !wasLoaded) {
            // landing on the rope (a drop, a flip-hop, a walk back on): her weight comes down on it from just above
            r.airborne = true; r.airborneHeld = false; r.u = r.heightAt(r.tx) - 1f; r.uv = maxOf(r.uv, 420f * d)
        }
        if (!load) { r.airborne = true; r.airborneHeld = true; r.u = r.heightAt(r.tx) - 300f * d; r.uv = 0f }
        loaded = load
        if (load) {
            Tara.beat(beat, state, t, st, power, phase, k, rigScale)
            r.push = beat.push; r.launch = beat.launch; r.airborneHeld = beat.hold && r.airborne; r.pushRelease = beat.release
            r.spread = beat.spread; r.rock = 0f   // no hammock rocking here: a sleeping rope stays still (low frame rate)
        } else { r.push = 0f; r.pushRelease = false; r.spread = 0f; r.rock = 0f; r.launch = 0f }
        r.tilt = tilt
        // the rope solver likes small steps: split a long (idle-rate) frame
        var left = dt.coerceAtMost(0.12f)
        while (left > 0.0005f) { val h = min(left, 1f / 50f); r.step(h); left -= h }
        if (!load) { drop = 0f; return null }
        r.feel(feel, rigScale)
        feel.live = true
        val rest = r.restHeight(screenW / 2f)
        if (r.airborne) {
            // in the air: her box carries her (the window goes up with her), the body itself only tucks and flips
            feel.comp = 0f
            drop = ((r.u - r.give) - rest).coerceIn(-320f * d, 40f * d)
        } else drop = (r.heightAt(r.tx) - rest).coerceIn(-60f * d, 60f * d)
        return feel
    }

    /** Draws the rope in screen pixels (the caller translates / clips / sets the layer alpha). */
    fun draw(c: Canvas, rigScale: Float) {
        val r = rope ?: return
        if (alpha <= 0.001f) return
        TaraRopeFx.draw(c, r, tieY, rigScale, 1f, alpha = alpha)
    }

    /** The phone was shaken: the rope bounces (harder for a hard shake). */
    fun shake(hard: Boolean) {
        val r = rope ?: return
        val v = (if (hard) 1500f else 900f) * d
        r.flick(r.width * 0.22f, v); r.flick(r.width * 0.71f, -v * 0.8f); r.flick(r.tx + 30f * d, v * 0.5f)
    }

    /** A tap on her: a little jiggle of the rope under her. */
    fun poke() { rope?.let { it.flick(it.tx + 26f * d, 520f * d) } }

    /** A drag started on her: a small drag pulls the rope under her feet. */
    fun startPull(fingerY: Float) { if (rope != null && loaded) { pulling = true; pullFromY = fingerY } }
    /** The finger moved: pull the rope at her feet by how far it moved (px, + = down). False = too far, she is lifted off. */
    fun pull(fingerY: Float): Boolean {
        val r = rope ?: return false
        if (!pulling) return false
        val dy = fingerY - pullFromY
        if (dy < -80f * d || dy > 110f * d) { release(); return false }
        r.grab(r.tx, r.restHeight(r.tx) + dy.coerceIn(-50f * d, 80f * d), 1.4f)
        return true
    }
    /** Let go of the rope: it twangs. */
    fun release() { rope?.release(); pulling = false }
}
