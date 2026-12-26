package com.combo.monkeycompanion.engine.rope

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * v10.110 Tightrope Tara's rope: a real springy line across the screen, and her balance on it.
 *
 * The rope is a taut string between the two screen edges, solved as the wave equation on [N] + 1 nodes (vertical
 * displacement only, ends tied): tension carries waves along it, it sags a little under its own weight and more under
 * hers, and it rings for a few seconds when it is plucked, flicked, dragged or landed on. Tara is a separate mass on
 * springy legs (her knees): the legs pull her body toward the rope point under her feet, and push the rope down by the
 * same force, so the dip travels with her when she walks, she bobs when the rope bounces, she can push off it (a flip)
 * and land back on it (the rope takes the hit).
 *
 * Her balance is an inverted pendulum about her feet with control from her hips: gravity tips her (more when the rope
 * drops away under her, less when it lifts her), the rope's slope turns her feet and drags her body with it, and her
 * hips pull her back toward upright with a little lag, so she wobbles and overshoots and always comes back. Past
 * [SAVE] she fights much harder (arms out, hips shifted, a "whoa!") and the lean is capped at [MAX_LEAN]: she never
 * falls. Tilting the phone moves "upright" (she leans to stay level with the real world).
 *
 * Everything is deterministic (no random numbers); positions are in screen pixels, [s] = pixels per dp.
 */
class TaraRope(val width: Float, val s: Float = 1f, val n: Int = N) {
    companion object {
        const val N = 64
        /** Her lean is capped here (radians, ~37 degrees): she never falls. */
        const val MAX_LEAN = 0.65f
        /** Past this error (radians) she fights much harder: the save. */
        const val SAVE = 0.3f
        private const val SUB = 6
    }

    val dx = width / n
    /** Node displacement below the straight line between the ties (px, + = down) and velocity. */
    val y = FloatArray(n + 1)
    val v = FloatArray(n + 1)
    private val f = FloatArray(n + 1)

    // ---- tuning (px, seconds) ----
    /** Wave speed along the rope. */
    var c = 880f * s
    /** Gravity. */
    var g = 1800f * s
    /** How much of the rope's own weight shows (a light rope barely sags on its own). */
    var selfWeight = 0.25f
    /** Damping of the rope's swing (per second) and of its fine ripples. */
    var damp = 0.65f
    var smooth = 0.05f
    /** Her mass in rope-lengths (the rope weighs 1 per px). */
    var mass = 60f * s
    /** Her legs: static knee give (px) and damping ratio. */
    var give = 3.2f * s
    var legZeta = 0.42f
    /** How hard her toes and legs can hold on (multiples of her weight) when the rope drops away under her. */
    var grip = 12f
    /** How far her legs extend above the rope before her feet leave it on a push (px). */
    var reach = 5f * s
    /** On a push, the flight it gives (seconds in the air); 0 = whatever the push gives. */
    var launch = 0f

    // ---- her ----
    /** Where she stands along the rope (px from the left tie). */
    var tx = width / 2f
    /** Her body's height (same coordinates as [y]: + = down) and its velocity. */
    var u = 0f
    var uv = 0f
    /** She is in the air (no load on the rope): set by the show; she reconnects when her feet reach the rope. */
    var airborne = false
    /** Extra push of her legs into the rope, in multiples of her weight (crouch-and-push before a flip). */
    var push = 0f
    /** How her weight spreads along the rope (px): standing ~ one node, sitting a little more, lying along it a lot. */
    var spread = 0f
    /** Phone tilt (radians, + = clockwise): "down" turns by this much on the screen. */
    var tilt = 0f
    /** A soft rocking force at her (sleep: the rope sways like a hammock), px/s^2 amplitude, and its rate (Hz). */
    var rock = 0f
    var rockHz = 0.5f

    // ---- her balance (radians, + = clockwise on the screen like Pose.bodyRot) ----
    var lean = 0f
    var leanV = 0f
    private var slopePrev = 0f
    private var vPrev = 0f
    /** Rope slope under her (radians), its rate, and the rope's vertical acceleration under her (px/s^2). */
    var slope = 0f; private set
    private var slopeAvg = 0f
    var slopeV = 0f; private set
    var ropeAcc = 0f; private set
    /** Rope curvature under her (1/px). */
    var curve = 0f; private set
    var time = 0f; private set

    // ---- a finger on the rope ----
    private var grabX = -1f
    private var grabY = 0f
    private var grabK = 0f

    /** A finger holds the rope at [x] and pulls it to [yTarget] (px below the straight line); [x] < 0 lets go. */
    fun grab(x: Float, yTarget: Float, stiffness: Float = 1f) { grabX = x; grabY = yTarget; grabK = stiffness }
    fun release() { grabX = -1f }

    /** A flick (or a pluck) at [x]: the rope there gets a kick of [speed] px/s (+ = down), spread over [width] px. */
    fun flick(x: Float, speed: Float, width: Float = 40f * s) {
        for (i in 1 until n) { val d = (i * dx - x) / width; v[i] += speed * exp(-d * d) }
    }

    /** Height of the rope at [x] (px below the straight line between the ties). */
    fun heightAt(x: Float): Float {
        val q = (x / dx).coerceIn(0f, n - 0.0001f); val j = q.toInt(); val k = q - j
        return y[j] + (y[j + 1] - y[j]) * k
    }
    private fun velAt(x: Float): Float {
        val q = (x / dx).coerceIn(0f, n - 0.0001f); val j = q.toInt(); val k = q - j
        return v[j] + (v[j + 1] - v[j]) * k
    }
    /** Slope dy/dx at [x], from a smoothed central difference over about two nodes. */
    fun slopeAt(x: Float): Float { val h = dx * 1.5f; return (heightAt((x + h).coerceAtMost(width)) - heightAt((x - h).coerceAtLeast(0f))) / (2f * h) }

    /** Settle: the rope and her sag find their rest shape (no wobble). */
    fun settle(secs: Float = 4f) {
        val d0 = damp; val l0 = lean; damp = 6f
        var t = 0f; while (t < secs) { step(1f / 60f); t += 1f / 60f }
        damp = d0; lean = l0; leanV = 0f
        for (i in 0..n) v[i] = 0f; uv = 0f
    }

    /** The rope's resting height at [x] with her standing still there (self weight + her weight), px below the ties. */
    fun restHeight(x: Float): Float {
        val l = width; val xx = x.coerceIn(0f, l)
        return selfWeight * g * xx * (l - xx) / (2f * c * c) + mass * g * xx * (l - xx) / (c * c * l)
    }

    /** How much the rope (and she) is still moving: 0 = still enough to stop animating. */
    val motion: Float get() {
        var e = 0f
        for (i in 1 until n) e = maxOf(e, abs(v[i]))
        return maxOf(e / (60f * s), abs(leanV), if (airborne) 1f else 0f)
    }

    /** Her static knee bend (px): how far her body sits below "legs straight" while standing still. */
    val restGive: Float get() = give

    fun step(dt: Float) {
        val h = dt / SUB
        repeat(SUB) { sub(h) }
        time += dt
        // the balance runs at the frame rate on the rope's state under her
        val sl = atan(slopeAt(tx))
        val sv = (sl - slopePrev) / dt
        slopeV += (sv - slopeV) * (1f - exp(-dt * 25f))
        slopePrev = sl; slope = sl
        slopeAvg += (sl - slopeAvg) * (1f - exp(-dt / 1.5f))   // her feet get used to a steady slope: only changes push her
        val rv = velAt(tx)
        val ra = (rv - vPrev) / dt
        ropeAcc += (ra - ropeAcc) * (1f - exp(-dt * 20f))
        vPrev = rv
        val hh = dx * 2f
        curve = (heightAt((tx + hh).coerceAtMost(width)) - 2f * heightAt(tx) + heightAt((tx - hh).coerceAtLeast(0f))) / (hh * hh)
        balance(dt)
    }

    private fun sub(h: Float) {
        val gy = g * cos(tilt)
        val c2 = c * c / (dx * dx)
        java.util.Arrays.fill(f, 0f)
        // her legs: a spring + damper between her body and the rope point under her
        val k = mass * g / give
        val dmp = 2f * legZeta * kotlin.math.sqrt(k * mass)
        val yr = heightAt(tx); val vr = velAt(tx)
        var legF = 0f
        if (airborne) {
            // in the air: falls freely; lands when her feet come down onto the rope
            uv += gy * h; u += uv * h
            if (u >= yr && uv > vr) airborne = false
        }
        if (!airborne) {
            // < 0 holds her body up; her toes grip the rope, so her legs can also hold her down a little (she is not thrown off)
            legF = minOf(grip * mass * gy, k * (yr - u) + dmp * (vr - uv)) - push * mass * gy
            if (push > 0f || pushRelease) legF = minOf(0f, k * (yr - u) + dmp * (vr - uv)) - push * mass * gy
            val bodyAcc = gy + legF / mass
            uv += bodyAcc * h; u += uv * h
            if (pushRelease && uv < vr - 40f * s && u < yr - reach) {
                airborne = true
                if (launch > 0f) uv = minOf(uv, minOf(vr, 0f) - g * cos(tilt) * launch / 2f)   // her legs snap straight: a flight of [launch] seconds
            }
        }
        // the load on the rope (minus the body force), spread over [spread] px round her feet
        if (!airborne) {
            val load = -legF   // >0 pushes the rope down
            spreadLoad(load)
        }
        val rk = rock * mass * sin(2f * PI.toFloat() * rockHz * time)
        if (rock != 0f) spreadLoad(rk)
        val node = dx   // mass of one node (rope weighs 1 per px)
        for (i in 1 until n) {
            val lap = y[i - 1] - 2f * y[i] + y[i + 1]
            var a = c2 * lap + gy * selfWeight + f[i] / node - damp * v[i]
            if (grabX >= 0f) {
                val d = (i * dx - grabX) / (22f * s)
                val w = exp(-d * d)
                a += w * grabK * 900f * (grabY - y[i]) - w * 30f * v[i]
            }
            v[i] += a * h
        }
        // fine ripples die out (a light, always-stable smoothing of the velocities)
        for (i in 1 until n) f[i] = smooth * (v[i - 1] - 2f * v[i] + v[i + 1])
        for (i in 1 until n) v[i] += f[i]
        for (i in 1 until n) y[i] += v[i] * h
        y[0] = 0f; y[n] = 0f; v[0] = 0f; v[n] = 0f
    }

    /** While the show holds her up (a flip's flight), she cannot land early. */
    var airborneHeld = false
    /** Set during a push: she leaves the rope as soon as she is moving up faster than it. */
    var pushRelease = false

    private fun spreadLoad(load: Float) {
        val w = maxOf(spread, dx)
        var sum = 0f
        val i0 = ((tx - 2f * w) / dx).toInt().coerceIn(1, n - 1); val i1 = ((tx + 2f * w) / dx).toInt().coerceIn(1, n - 1)
        for (i in i0..i1) { val d = (i * dx - tx) / w; sum += maxOf(0f, 1f - abs(d) * 0.5f) }
        if (sum <= 0f) return
        for (i in i0..i1) { val d = (i * dx - tx) / w; f[i] += load * maxOf(0f, 1f - abs(d) * 0.5f) / sum }
    }

    /**
     * Her balance. e = how far she is from upright (upright = -tilt on the screen). Gravity tips her by sin(e), more when
     * the rope drops under her; the rope's slope turns her feet and drags her body (ankles); her hips pull back with a
     * proportional + damping control (a lag: she overshoots and wobbles); past [SAVE] the save kicks in.
     */
    private fun balance(dt: Float) {
        if (airborne || spread > 30f * s) { leanV *= exp(-dt * 6f); lean *= exp(-dt * 4f); return }
        val upright = -tilt
        val geff = (1f - ropeAcc / g).coerceIn(0.2f, 3f)
        var e = lean - upright
        val save = ((abs(e) - SAVE) / (MAX_LEAN - SAVE)).coerceIn(0f, 1f)
        val kp = 24f + 90f * save
        val kd = 2.4f + 6f * save
        val acc = 9f * geff * sin(e) - kp * e - kd * leanV + 30f * (slope - slopeAvg) - 7f * slopeV +
            0.004f * ropeAcc * sin(time * 7.3f)   // a hard jolt nudges her one way or the other
        leanV += acc * dt
        lean += leanV * dt
        e = lean - upright
        if (abs(e) > MAX_LEAN) { lean = upright + MAX_LEAN * (if (e > 0f) 1f else -1f); leanV *= -0.2f }
    }

    /** How far she is from upright now (radians). */
    val error: Float get() = lean + tilt
    /** 0..1: how hard she is working to stay up (her face, her arms). */
    val effort: Float get() = (abs(error) / 0.35f + abs(leanV) / 3.5f).coerceIn(0f, 1f)

    /** Fill [out] for the body: the rope under her, her lean and how much her knees take, in rig units ([scale] px each). */
    fun feel(out: RopeFeel, scale: Float, anchorY: Float = heightAt(tx)) {
        out.slope = slope
        out.curve = curve * scale
        out.dy = (heightAt(tx) - anchorY) / scale
        val comp = (u - give - heightAt(tx)) / scale
        out.comp = if (airborne) comp else comp.coerceIn(-6f, 16f)
        out.lean = Math.toDegrees(lean.toDouble()).toFloat()
        out.err = Math.toDegrees(error.toDouble()).toFloat()
        out.errV = Math.toDegrees(leanV.toDouble()).toFloat()
        out.effort = effort
        out.air = airborne
        out.tilt = Math.toDegrees(tilt.toDouble()).toFloat()
        out.live = true
    }

    /** Where the rig should stand: the rope point under her feet (her body's bob comes as RopeFeel.comp). */
    val anchor: Float get() = heightAt(tx)
}

/** What the rope and her balance tell the body this frame (AnimContext.rope). */
class RopeFeel {
    /** The rope's angle under her (radians, + = it runs down to the right). */
    var slope = 0f
    /** The rope's curvature (per rig unit). */
    var curve = 0f
    /** Where the rope is under her feet relative to the rig anchor (rig units, + = below: her legs reach down). */
    var dy = 0f
    /** How far her body sits below its rest height (rig units): her knees taking a bounce (+) or stretching (-); in the air, how high she is (-). */
    var comp = 0f
    /** Her body's lean (degrees, + = clockwise) from the balance, and how far that is from upright, and its rate. */
    var lean = 0f
    var err = 0f
    var errV = 0f
    /** 0..1 how hard she is working to stay up. */
    var effort = 0f
    var air = false
    var tilt = 0f
    /** A live rope (the full-screen one); false = the body makes up a gentle rope of its own. */
    var live = false
}
