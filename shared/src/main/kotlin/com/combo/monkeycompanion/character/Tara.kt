package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.Gag
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.RopeDancePower
import com.combo.monkeycompanion.brain.RopeFlipPower
import com.combo.monkeycompanion.brain.RopeShowPower
import com.combo.monkeycompanion.brain.RopeSilambamPower
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.engine.rope.RopeFeel
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.MonkeyRig
import com.combo.monkeycompanion.rig.PeekFace
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.rig.TaraPeek
import com.combo.monkeycompanion.rig.TaraRenderer
import com.combo.monkeycompanion.speech.Lines
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tan

/**
 * v10.110 Tightrope Tara (id "tara"): an ORIGINAL chibi rope-walking girl who lives on a springy rope across the screen.
 * Two bouncy braids with red ribbons, a magenta-and-yellow acrobat top, a teal frilly skirt over striped leggings, bare
 * feet with silver anklet bells, and her kambu (she spins it like a silambam stick, and carries it on her back).
 *
 * The rope and her balance are physics ([com.combo.monkeycompanion.engine.rope.TaraRope], read here from
 * AnimContext.rope): the rope's shape under her feet (Pose.trDy / trSlope / trCurve), her lean from the balance (her
 * hips pull her back to upright, she overshoots and wobbles, never falls), how hard she is working (her face, her arms
 * windmilling). Her legs are two-bone IK to the rope (TaraRenderer), so when the rope bounces her knees take it and
 * when it tilts one knee bends more. With no live rope (a card, a visit) she makes up a gentle one of her own.
 *
 * Idle: she stands on the rope balancing, now and then points a toe; then sits on it swinging her legs; asleep she
 * lies along it like a hammock. Her power, the rope show: a few steps, her kambu spun on one foot, a back flip back
 * onto the rope and a dance on it.
 */
object Tara : Character("tara") {
    override val peek: PeekFace get() = TaraPeek
    override val name: String get() = CharacterNames.TIGHTROPE
    override val noun: String get() = "tightrope girl"
    override val tagline: String get() = "Lives on a springy rope across your screen. Shake it, she never falls! Double-tap: the rope show!"
    override val locomotion = setOf(Locomotion.WALK)
    override val wardrobe = listOf(
        WardrobeItem("ribbons", "Red ribbons", defaultOn = true, note = "Red ribbons on her two braids"),
        WardrobeItem("kambu", "Her kambu", defaultOn = true, note = "Her stick, carried on her back, spun like a silambam"),
        WardrobeItem("anklets", "Anklet bells", defaultOn = true, note = "Silver anklets with tiny bells"),
    )
    override fun newRenderer() = TaraRenderer()
    override val powers: List<Superpower> by lazy { listOf(RopeShowPower, RopeFlipPower, RopeSilambamPower, RopeDancePower) }
    override val signaturePower: Superpower get() = RopeShowPower
    override val doubleTapTip: String get() = "Double-tap me… the rope show begins! 🎪🤸‍♀️"

    private val HELLO = listOf("Hi! I'm Tara, up here on my rope! 🎪", "Vanakkam! Want to see me balance? 🤸‍♀️", "Hello from the rope! 👋")
    private val PAT = listOf("Hehe, careful, I'm balancing! 😄", "Aww! *wobble wobble* 😆")
    private val TICKLE = listOf("Hahaha, don't make me wobble! 🤣", "Stop stop, the rope is shaking! 😆")
    private val POKED = listOf("Huh? I was sleeping on my rope 😴", "*yawn* The rope rocks me to sleep 🌙")
    private val DANCE = listOf("Step, point, twirl! 💃", "Dancing on the rope! 🎶", "La la la, no falling! ✨")
    private val RANDOM = listOf("The secret is in the hips 😉", "Arms out, eyes ahead, never look down! 👀",
        "Shake my rope, I dare you! 😄", "My rope is my stage 🎪", "Bare feet hold the rope best 🦶")
    private val FALL = listOf("Whoaaa, where's my rope?! 😱", "Eek! I'm off the rope! 😵‍💫")
    private val LAND = listOf("And… balance! 🤸‍♀️", "Landed on the rope! 😎")
    override val voice: LineVoice by lazy {
        SimpleVoice("tightrope girl", mapOf(Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND, Lines.TAIL to TICKLE))
    }

    private fun ss(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
    private fun bell(a: Float, b: Float, x: Float): Float = if (x <= a || x >= b) 0f else sin((x - a) / (b - a) * PI.toFloat())
    private fun lerp(a: Float, b: Float, k: Float) = a + (b - a) * k
    private const val TAU = (2 * PI).toFloat()
    private const val DEG = (180.0 / PI).toFloat()

    /** Grips (Pose.kbGrip) for her kambu. */
    const val GRIP_NONE = 0f
    const val GRIP_BACK = 1f
    const val GRIP_RIGHT = 2f
    const val GRIP_BOTH = 3f

    const val SHOW_SECS = 11f
    const val FLIP_SECS = 2.4f
    const val DANCE_SECS = 6.4f
    const val IDLE_SECS = 26f
    /** The flip's windows (fractions of [FLIP_SECS]): crouch, push, flight, landing. */
    const val FLIP_PUSH0 = 0.15f
    const val FLIP_UP = 0.19f
    const val FLIP_DOWN = 0.48f

    /** The balance this frame (degrees): her lean, how far that is from upright, its rate; 0..1 effort; live rope. */
    class Bal { var lean = 0f; var err = 0f; var errV = 0f; var effort = 0f; var live = false; var air = false }
    private val bal = Bal()
    /** The private balance of [adapt]; a caller may also pass its own. */

    /** With no live rope: a gentle made-up wobble (pure function of time). */
    private fun fakeErr(t: Float) = 3.2f * sin(t * 1.15f) + 1.8f * sin(t * 2.6f + 0.7f) + 0.8f * sin(t * 5.3f + 2f)

    /** Rope point at [rx] (rig units along the rope from her centre) in hips space, into [out]. */
    fun ropeInHips(p: Pose, rx: Float, out: FloatArray) {
        val gx = rx; val gy = p.trDy + tan(p.trSlope) * rx + 0.5f * p.trCurve * rx * rx
        val hx = gx - p.bodyX; val hy = gy - (MonkeyRig.HIP_Y + p.bodyY)
        val r = -p.bodyRot / DEG
        out[0] = hx * cos(r) - hy * sin(r); out[1] = hx * sin(r) + hy * cos(r)
    }
    private val tmp2 = FloatArray(2)

    /** Both arms out for balance: the arm line rotates against her wobble (world angle [w] degrees), [spread] 0..1. */
    private fun armsOut(p: Pose, w: Float, spread: Float = 1f, lift: Float = 0f, only: Int = 0, flutter: Float = 0f, t: Float = 0f) {
        val r = (w - p.bodyRot) / DEG
        for (s in intArrayOf(-1, 1)) {
            if (only != 0 && only != s) continue
            val reach = lerp(20f, 37f, spread)
            val fl = flutter * sin(t * 13f + s)
            val ox = s * (MonkeyRig.SHOULDER_X + reach); val oy = -3f - lift * 22f + fl * 4f + s * 0f
            val bx = ox; val by = oy + (1f - spread) * 16f
            val x = bx * cos(r) - by * sin(r); val y = bx * sin(r) + by * cos(r) + MonkeyRig.SHOULDER_Y
            Veera.arm(p, s < 0, x, y, 1f)
        }
    }

    /** The arm line's world angle that fights her wobble (arms rotate against the lean, a little ahead of it). */
    private fun armLine(b: Bal) = (-2.1f * b.err - 0.26f * b.errV).coerceIn(-70f, 70f)

    /** Her kambu: angle [a] radians (0 = up, clockwise), grip, edge-on length, blur. */
    private fun stick(p: Pose, a: Float, grip: Float, len: Float = 1f, blur: Float = 0f) {
        p.kbS = sin(a); p.kbC = cos(a); p.kbGrip = grip; p.kbLen = len; p.kbBlur = blur; p.kbFire = 0f
    }

    private fun onRope(p: Pose) { p.trSit = 0f; p.trLie = 0f; p.trAir = 0f }

    /** The body follows her balance: the torso leans about the hips, the hips shift the other way, the head stays level. */
    private fun balanceBody(p: Pose, b: Bal, k: Float = 1f) {
        p.bodyRot += b.lean * k
        p.bodyX += -0.3f * b.err * k
        p.headRot += -0.55f * b.lean * k
        p.trWobble = b.effort * k
        p.legLSwing = 0f; p.legRSwing = 0f
    }

    /** Her face while balancing: easy and smiling, or wide eyes and an "o" when she is fighting for it. */
    private fun balanceFace(p: Pose, b: Bal, t: Float) {
        val e = ss(0.35f, 0.8f, b.effort)
        p.mouthSmile = lerp(0.9f, 0.1f, e); p.mouthOpen = lerp(p.mouthOpen, 0.45f, e)
        p.eyeOpen = lerp(p.eyeOpen, 1.25f, e); p.browY = lerp(p.browY, -3f, e)
        p.lookX = lerp(p.lookX, (-b.err * 0.25f).coerceIn(-5f, 5f), e)
        if (e < 0.3f) { p.lookY = 2f; p.lookX += 1.5f * sin(t * 0.7f) }
    }

    fun stand(p: Pose, t: Float, b: Bal = bal) {
        onRope(p)
        p.trFootL = -5.5f; p.trFootR = 6f; p.legLLift = 0f; p.legRLift = 0f
        p.bodyY = 2.5f + 2.5f * b.effort; p.squashX = 1f; p.squashY = 1f
        balanceBody(p, b)
        armsOut(p, armLine(b), 0.9f + 0.1f * b.effort, 0.1f + 0.25f * b.effort, flutter = ss(0.5f, 1f, b.effort), t = t)
        balanceFace(p, b, t)
    }

    /** Walking the rope: heel to toe, the arms (or the kambu held level) out for balance. */
    fun walk(p: Pose, t: Float, b: Bal = bal, pole: Boolean = true) {
        onRope(p)
        val ph = ((t / 1.1f) % 1f + 1f) % 1f
        fun foot(q0: Float, out: FloatArray) {
            val q = (q0 % 1f + 1f) % 1f
            if (q < 0.5f) { val k = q / 0.5f; out[0] = -7f + 14f * ss(0f, 1f, k); out[1] = 5f * sin(k * PI.toFloat()) }
            else { val k = (q - 0.5f) / 0.5f; out[0] = 7f - 14f * k; out[1] = 0f }
        }
        foot(ph, tmp2); p.trFootL = tmp2[0]; p.legLLift = tmp2[1]
        foot(ph + 0.5f, tmp2); p.trFootR = tmp2[0]; p.legRLift = tmp2[1]
        p.bodyY = 2f + 1.2f * sin(ph * TAU * 2f)
        balanceBody(p, b)
        val w = armLine(b)
        if (pole) {
            // the kambu held level across her chest: it tilts against her wobble like a tightrope walker's pole
            val pa = (w * 0.6f - p.bodyRot) / DEG
            val cx = 0f; val cy = -36f
            for (s in intArrayOf(-1, 1)) Veera.arm(p, s < 0, cx + s * 15f * cos(pa), cy + s * 15f * sin(pa), 1f)
            stick(p, (PI / 2).toFloat() + pa, GRIP_BOTH, 1f)
        } else armsOut(p, w, 0.95f)
        balanceFace(p, b, t)
        p.lookY = 1f; p.lookX = 3f
    }

    // ---- v10.110.1 her little rope bicycle ----
    /** Some walks are bike rides (the same ride all through one walk). 0..1; a preview can set 1. */
    @Volatile var bikeChance = 0.4f
    /** Does the walk that started at [t] - [st] ride the bicycle? */
    fun rides(t: Float, st: Float): Boolean {
        val start = ((t - st) * 4f).toInt()
        val h = sin(start * 12.9898f + 4.1f) * 43758.547f
        return (h - kotlin.math.floor(h)) < bikeChance
    }
    /** The bike's geometry in the rig's ground frame (rig units): wheel radius, wheel x, seat, bottom bracket, handlebar. */
    const val BIKE_R = 17f
    const val BIKE_WX = 27f
    const val BIKE_SEAT_Y = -48f
    const val BIKE_BB_Y = -22f
    const val BIKE_CRANK = 7f
    const val BIKE_BAR_X = 31f
    const val BIKE_BAR_Y = -64f
    /** A point of the bike (ground frame, before the rope's slope) into hips space. */
    fun groundInHips(p: Pose, gx0: Float, gy0: Float, out: FloatArray) {
        val a = p.trSlope
        val gx = gx0 * cos(a) - gy0 * sin(a); val gy = gx0 * sin(a) + gy0 * cos(a) + p.trDy
        val hx = gx - p.bodyX; val hy = gy - (MonkeyRig.HIP_Y + p.bodyY)
        val r = -p.bodyRot / DEG
        out[0] = hx * cos(r) - hy * sin(r); out[1] = hx * sin(r) + hy * cos(r)
    }
    /** Riding her bicycle along the rope: on the seat, pedalling, hands on the handlebar, leaning a little forward. */
    fun bike(p: Pose, t: Float, b: Bal = bal) {
        onRope(p)
        p.trBike = 1f; p.trPedal = t * 5.5f
        p.bodyY = BIKE_SEAT_Y + 34f + 2f + 0.8f * sin(p.trPedal * 2f)   // hips on the seat, a little bounce each stroke
        p.bodyRot += 9f + b.lean * 0.6f
        p.bodyX = 1f - 0.2f * b.err
        p.headRot += -6f - 0.5f * b.lean
        p.trWobble = b.effort * 0.7f
        p.legLLift = 0f; p.legRLift = 0f; p.legLSwing = 0f; p.legRSwing = 0f
        for (s in intArrayOf(-1, 1)) { groundInHips(p, BIKE_BAR_X + s * 2f, BIKE_BAR_Y + s * 1.5f, tmp2); Veera.arm(p, s < 0, tmp2[0], tmp2[1], 1f) }
        stick(p, 0.45f, GRIP_BACK)
        p.mouthSmile = 1f; p.mouthOpen = 0.12f; p.lookX = 4f; p.lookY = 1f
        if (b.effort < 0.3f && sin(t * 0.9f) > 0.7f) p.eyesHappy = 1f
    }

    /** Sitting on the rope, hands holding it beside her, legs dangling and swinging. [k] 0..1 = how far down she is. */
    fun sit(p: Pose, t: Float, k: Float = 1f, b: Bal = bal) {
        val kk = ss(0f, 1f, k)
        p.trSit = ss(0.35f, 0.85f, k); p.trLie = 0f; p.trAir = 0f
        p.trFootL = -5.5f; p.trFootR = 6f
        p.bodyY = lerp(1.5f, 27f + 4f * sin(t * 1.9f) * 0.15f, kk) + 8f * bell(0f, 0.7f, k)
        p.bodyRot = lerp(p.bodyRot, p.trSlope * DEG * 0.7f + 2f * sin(t * 0.8f), kk)
        p.bodyX = lerp(p.bodyX, 0f, kk); p.headRot = lerp(p.headRot, 0f, kk)
        p.trWobble = b.effort * (1f - kk)
        // legs swing like a child on a wall
        val sw = t * 2.3f
        p.legLSwing = kk * (6f + 5f * sin(sw)); p.legRSwing = kk * (6f + 5f * sin(sw + 2.4f))
        p.legLLift = kk * (5f + 6f * (0.5f + 0.5f * sin(sw + 1.2f))); p.legRLift = kk * (5f + 6f * (0.5f + 0.5f * sin(sw + 3.6f)))
        // hands on the rope beside her hips
        for (s in intArrayOf(-1, 1)) {
            ropeInHips(p, s * 23f, tmp2)
            val hx = lerp(s * 50f, tmp2[0], ss(0.2f, 0.7f, k)); val hy = lerp(-50f, tmp2[1] - 3f, ss(0.2f, 0.7f, k))
            Veera.arm(p, s < 0, hx, hy, 1f)
        }
        p.headRot += 4f * sin(t * 0.6f); p.lookX = 4f * sin(t * 0.45f); p.lookY = 2f
        p.mouthSmile = 1f; p.mouthOpen = 0.05f
    }

    /** Asleep, lying along the rope like a hammock: head to the left on her arm, one leg hanging, slow breaths. */
    fun lie(p: Pose, t: Float, k: Float = 1f) {
        val kk = ss(0f, 1f, k)
        p.trLie = kk; p.trSit = 0f; p.trAir = 0f
        p.bodyRot = lerp(p.bodyRot, -90f + p.trSlope * DEG, kk)
        p.bodyY = lerp(p.bodyY, 9f, kk); p.bodyX = lerp(p.bodyX, 24f, kk)   // v10.110.2: her side rests on top of the rope (it is drawn over her now)
        val br = sin(t * 1.5f)
        p.squashY = 1f + 0.018f * br; p.squashX = 1f - 0.01f * br
        p.headRot = lerp(p.headRot, 40f, kk); p.headY = 1f
        // legs: the right one along the rope, the left knee bent, its foot hanging down
        p.legRSwing = lerp(p.legRSwing, 4f, kk); p.legRLift = lerp(p.legRLift, 0f, kk)
        p.legLSwing = lerp(p.legLSwing, 58f + 3f * sin(t * 0.7f), kk); p.legLLift = lerp(p.legLLift, 9f, kk)
        // lying on her left side: the left arm hangs down off the rope, swaying; the right hand rests by her cheek
        Veera.arm(p, true, -52f - 2f * sin(t * 0.9f), -50f + 3f * sin(t * 0.9f), -1f)
        Veera.arm(p, false, 12f, -64f, 1f)
        p.eyeOpen = 0f; p.eyesHappy = 0f; p.mouthOpen = 0.12f + 0.06f * br; p.mouthSmile = 0.4f; p.blush = 0.4f
        p.trWobble = 0f
    }

    /** The back flip: crouch, push (the rope dips), tuck and flip, land on the rope, wobble, steady. [dir] 1 = back. */
    fun flip(p: Pose, k: Float, t: Float, b: Bal = bal, dir: Float = 1f) {
        val upK = FLIP_UP; val downK = FLIP_DOWN
        val inAir = if (b.live) b.air else k in upK..downK
        if (!inAir && k < (upK + downK) / 2f) {
            stand(p, t, b)
            val c = ss(0f, FLIP_PUSH0, k) * (1f - ss(FLIP_PUSH0 + 0.03f, upK, k))
            p.bodyY += 11f * c
            p.trFootL = -4f; p.trFootR = 4.5f
            // arms swing down and back, then up as she pushes
            val up = ss(FLIP_PUSH0, upK, k)
            for (s in intArrayOf(-1, 1)) Veera.arm(p, s < 0, s * lerp(30f, 22f, up), lerp(-14f, -96f, up), 1f)
            p.mouthOpen = 0.2f; p.mouthSmile = 0.8f; p.lookY = -2f * up
            return
        }
        if (inAir) {
            val q = ((k - upK) / (downK - upK)).coerceIn(0f, 1f)
            onRope(p); p.trAir = 1f
            val a = -dir * TAU * ss(0.05f, 0.95f, q)
            p.flipS = sin(a); p.flipC = cos(a)
            if (!b.live) p.bodyY = -78f * sin(q * PI.toFloat())
            // tucked: knees to the chest, hands on the shins
            val tuck = bell(0f, 1f, q).coerceAtLeast(0.25f)
            p.legLSwing = -10f * tuck; p.legRSwing = -10f * tuck
            p.legLLift = 18f * tuck; p.legRLift = 18f * tuck
            for (s in intArrayOf(-1, 1)) Veera.arm(p, s < 0, s * lerp(26f, 15f, tuck), lerp(-80f, -18f, tuck), 1f)
            p.eyesHappy = 1f; p.mouthOpen = 0.35f; p.mouthSmile = 1f
            p.trWobble = 0f
            return
        }
        // landing: knees take it, arms out, she wobbles and steadies (the rope's bounce does the rest)
        val q = ((k - downK) / (1f - downK)).coerceIn(0f, 1f)
        stand(p, t, b)
        p.bodyY += 9f * exp(-q * 6f)
        if (q > 0.75f) { val e = ss(0.75f, 1f, q); p.eyesHappy = e; p.mouthSmile = 1f }
    }

    /** Her kambu spun on one foot: from her back, circles at her side, a spin over her head, back again. */
    fun kambu(p: Pose, k: Float, t: Float, b: Bal = bal) {
        stand(p, t, b)
        // stand on the left foot, the right foot up against the left knee
        val lift = ss(0f, 0.1f, k) * (1f - ss(0.9f, 1f, k))
        p.trFootL = lerp(-5.5f, -1f, lift); p.trFootR = lerp(6f, 4f, lift)
        p.legRLift = 13f * lift; p.legRSwing = 22f * lift
        armsOut(p, armLine(b), 1f, 0.15f, only = -1)
        val w = armLine(b)
        when {
            k < 0.12f -> {   // reach back over the right shoulder for the stick
                val q = ss(0f, 1f, k / 0.12f)
                Veera.arm(p, false, lerp(37f, 16f, q), lerp(-46f, -78f, q), -1f)
                stick(p, 0.45f, if (q > 0.85f) GRIP_RIGHT else GRIP_BACK)
            }
            k < 0.52f -> {   // fast circles at her side
                val rps = lerp(1.2f, 2.8f, ss(0.12f, 0.25f, k))
                val a = t * rps * TAU
                Veera.arm(p, false, 40f + 3f * sin(a), -40f - 3f * cos(a), 1f)
                stick(p, a, GRIP_RIGHT, 1f, ss(0.15f, 0.25f, k))
            }
            k < 0.86f -> {   // over her head like a helicopter
                val v = t * 2f * TAU
                p.armStretch = 1.6f
                Veera.arm(p, false, 26f + 2f * sin(v), -112f + 2f * cos(v), -1f, 1.6f)
                stick(p, (PI / 2).toFloat() + 0.12f * sin(v), GRIP_RIGHT, 0.12f + 0.88f * abs(cos(v)), 0.7f)
                p.kbBehind = if (sin(v) > 0f) 1f else 0f
                p.lookY = -4f
            }
            else -> {        // back over the shoulder
                val q = ss(0f, 1f, (k - 0.86f) / 0.14f)
                Veera.arm(p, false, lerp(16f, 37f, q), lerp(-78f, -46f, q), -1f)
                if (q > 0.5f) armsOut(p, w, 1f, 0.15f, only = 1)
                stick(p, 0.45f, if (q > 0.3f) GRIP_BACK else GRIP_RIGHT)
            }
        }
        p.mouthSmile = 1f; p.mouthOpen = 0.15f
        if (!b.live) p.trDy += 0.7f * sin(t * 17f) * lift   // a little tremble through the standing leg
    }

    /** Her rope dance ([DANCE_SECS] long, or squeezed into [len]): toe points, a leg up high, a twirl, little hops. */
    fun dance(p: Pose, st: Float, t: Float, b: Bal = bal, len: Float = DANCE_SECS) {
        val seg = len / 4f
        val r = ((st % len) + len) % len
        val i = (r / seg).toInt().coerceIn(0, 3); val q = (r - i * seg) / seg
        stand(p, t, b)
        when (i) {
            0 -> {   // toe points: right, left
                val side = if (q < 0.5f) 1 else -1
                val e = bell(if (side > 0) 0f else 0.5f, if (side > 0) 0.5f else 1f, q)
                if (side > 0) { p.trFootR = 6f + 12f * e; p.legRLift = 4f * e } else { p.trFootL = -5.5f - 12f * e; p.legLLift = 4f * e }
                armsOut(p, armLine(b) - side * 25f * e, 1f, 0.6f * e, only = side)
                p.bodyRot -= side * 4f * e; p.headRot += side * 6f * e; p.eyesHappy = e
            }
            1 -> {   // a leg up high to the side, arms in a high V, the body leans against it
                val e = ss(0f, 0.3f, q) * (1f - ss(0.8f, 1f, q))
                p.trFootL = lerp(-5.5f, -2f, e); p.trFootR = lerp(6f, 26f, e); p.legRLift = 26f * e
                p.bodyRot -= 9f * e; p.bodyX -= 3f * e
                armsOut(p, armLine(b), 1f, 1.6f * e)
                p.mouthOpen = 0.25f * e; p.eyesHappy = e
            }
            2 -> {   // a twirl on one foot
                val e = ss(0.1f, 0.9f, q)
                p.spinX = cos(TAU * e)
                p.trFootL = -2f; p.trFootR = 3f; p.legRLift = 6f * bell(0.05f, 0.95f, q)
                for (s in intArrayOf(-1, 1)) Veera.arm(p, s < 0, s * 12f, -60f, 1f)
                p.eyesHappy = 1f; p.mouthSmile = 1f
            }
            else -> { // little hops from foot to foot, hands on hips
                val h = (q * 4f) % 1f; val side = if (((q * 4f).toInt()) % 2 == 0) 1 else -1
                p.bodyY -= 3f * bell(0f, 1f, h)
                if (side > 0) p.legRLift = 7f * bell(0f, 1f, h) else p.legLLift = 7f * bell(0f, 1f, h)
                for (s in intArrayOf(-1, 1)) Veera.arm(p, s < 0, s * 26f, -24f, 1f)
                p.headRot += side * 5f; p.mouthOpen = 0.3f; p.mouthSmile = 1f
            }
        }
    }

    /** A straight hop off the rope (swipe, exit): crouch, push, up with the arms high and toes pointed, land. */
    fun hop(p: Pose, k: Float, t: Float, b: Bal = bal) {
        val air = if (b.live) b.air else k in 0.3f..0.75f
        if (air) {
            onRope(p); p.trAir = 1f
            if (!b.live) p.bodyY = -52f * bell(0.3f, 0.75f, k)
            p.legLSwing = 3f; p.legRSwing = 3f; p.legLLift = 1f; p.legRLift = 1f
            for (s in intArrayOf(-1, 1)) Veera.arm(p, s < 0, s * 30f, -100f, 1f)
            p.eyesHappy = 1f; p.mouthOpen = 0.4f; p.mouthSmile = 1f; p.trWobble = 0f
            return
        }
        stand(p, t, b)
        if (k < 0.4f) {
            val c = ss(0f, 0.18f, k) * (1f - ss(0.22f, 0.32f, k))
            p.bodyY += 10f * c
            val up = ss(0.18f, 0.3f, k)
            for (s in intArrayOf(-1, 1)) Veera.arm(p, s < 0, s * lerp(30f, 26f, up), lerp(-16f, -96f, up), 1f)
        } else p.bodyY += 8f * exp(-(k - 0.4f) * 10f)
    }

    /** "Ta-da!": arms up in a V; then (after the show) a bow with a hand on her heart. */
    fun taDa(p: Pose, k: Float, t: Float, b: Bal = bal) {
        stand(p, t, b)
        val up = ss(0f, 0.3f, k)
        armsOut(p, armLine(b) * 0.4f, 1f, 2.1f * up)
        p.eyesHappy = up; p.mouthOpen = 0.45f * up; p.mouthSmile = 1f; p.blush = 0.4f * up
    }
    fun bow(p: Pose, k: Float, t: Float, b: Bal = bal) {
        stand(p, t, b)
        val e = bell(0f, 1f, k)
        p.headY = 7f * e; p.lookY = 4f * e; p.bodyY += 3f * e
        Veera.arm(p, false, 4f, -40f, 1f)    // a hand on her heart
        armsOut(p, armLine(b), 1f, 0f, only = -1)
        p.eyesHappy = e; p.mouthSmile = 1f; p.blush = 0.5f * e
    }

    /** The rope show (power "ropeshow", CHARGE seconds [r] of [SHOW_SECS]). */
    fun show(p: Pose, r: Float, t: Float, b: Bal = bal) {
        when {
            r < 1.6f -> walk(p, t, b, pole = false)
            r < 4.4f -> kambu(p, (r - 1.6f) / 2.8f, t, b)
            r < 4.4f + FLIP_SECS -> flip(p, (r - 4.4f) / FLIP_SECS, t, b)
            r < 9.8f -> dance(p, (r - 4.4f - FLIP_SECS) * (DANCE_SECS / 4f) / (9.8f - 4.4f - FLIP_SECS) * (4f / 3f), t, b)
            else -> taDa(p, (r - 9.8f) / 1.2f, t, b)
        }
    }

    /** The idle cycle: stand and balance (a toe point now and then), sit down, swing her legs, stand up again. */
    fun idle(p: Pose, t: Float, b: Bal = bal) {
        val c = ((t % IDLE_SECS) + IDLE_SECS) % IDLE_SECS
        when {
            c < 9f -> {
                stand(p, t, b)
                val e = bell(5f, 6.6f, c)
                if (e > 0f) { p.trFootR = 6f + 11f * e; p.legRLift = 4f * e; armsOut(p, armLine(b) - 20f * e, 1f, 0.7f * e, only = 1); p.eyesHappy = ss(0.5f, 1f, e) }
            }
            c < 10.4f -> { stand(p, t, b); sit(p, t, (c - 9f) / 1.4f, b) }
            c < 22.6f -> {
                stand(p, t, b); sit(p, t, 1f, b)
                val wv = bell(18.6f, 20.4f, c)   // a wave to you
                if (wv > 0f) { Veera.arm(p, false, 30f + 6f * sin(t * 11f) * wv, lerp(-40f, -96f, wv), 1f); p.eyesHappy = ss(0.3f, 0.8f, wv); p.mouthOpen = 0.3f * wv }
            }
            c < 24f -> { stand(p, t, b); sit(p, t, 1f - (c - 22.6f) / 1.4f, b) }
            else -> stand(p, t, b)
        }
    }

    /** How her weight and her moves load the rope this frame (for the rope's physics). */
    class Beat { var push = 0f; var hold = false; var release = false; var spread = 0f; var rock = 0f; var launch = 0f }

    /** Fill [out] for state [s] (the same timing the pose uses). [secs] = seconds into a move, [k] its progress. */
    fun beat(out: Beat, s: MonkeyState, t: Float, secs: Float, power: Superpower?, phase: PowerPhase, k: Float, s1: Float = 1f) {
        out.push = 0f; out.hold = false; out.release = false; out.spread = 0f; out.rock = 0f; out.launch = 0f
        fun flipBeat(q: Float) {
            if (q in FLIP_PUSH0..FLIP_UP) out.push = 4.6f * ss(FLIP_PUSH0, FLIP_PUSH0 + 0.03f, q)
            if (q in (FLIP_PUSH0 + 0.02f)..(FLIP_UP + 0.06f)) out.release = true
            out.hold = q in (FLIP_UP + 0.02f)..(FLIP_DOWN - 0.07f)
            out.launch = (FLIP_DOWN - FLIP_UP) * FLIP_SECS
        }
        when (s) {
            MonkeyState.SLEEP -> { out.spread = 34f * s1; out.rock = 0.08f }
            MonkeyState.IDLE -> { val c = ((t % IDLE_SECS) + IDLE_SECS) % IDLE_SECS; if (c in 9.8f..23.2f) out.spread = 8f * s1 }
            MonkeyState.WALK -> if (rides(t, secs)) out.spread = BIKE_WX * s1   // her weight on the two wheels
            MonkeyState.POWER -> when (power?.id) {
                "ropeshow" -> if (phase == PowerPhase.CHARGE) { val r = k * SHOW_SECS; if (r in 4.4f..(4.4f + FLIP_SECS)) flipBeat((r - 4.4f) / FLIP_SECS) }
                "ropeflip" -> flipBeat(k)
                "ropehop" -> { if (k in 0.16f..0.28f) out.push = 3.6f; out.release = k in 0.18f..0.34f; out.launch = 0.45f * 1.6f }
                else -> Unit
            }
            else -> Unit
        }
    }

    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.tailRot = 0f; p.tailSway = 0f; p.earWiggle = 0f; p.surf = 0f; p.skate = 0f
        p.cape = 0f; p.jets = 0f; p.staffGlow = 0f; p.frizz = 0f; p.visor = 0f; p.wand = 0f; p.rabbit = 0f; p.hat = 0f; p.staff = 0f
        p.dvSpell = 0f; p.dvAura = 0f; p.dvSmoke = 0f; p.dvPortal = 0f; p.dvClone = 0f; p.surfSpray = 0f; p.dvFire = 0f; p.hmHatTip = 0f; p.clones = 0f
        p.kbBlur = 0f; p.kbFire = 0f; p.kbLen = 1f; p.kbBehind = 0f; p.armStretch = 1f
        p.shadow = 0f; p.bodyRot = 0f; p.bodyX = 0f; p.headRot = 0f; p.flipS = 0f; p.flipC = 1f; p.spinX = 1f; p.trBike = 0f
        stick(p, 0.45f, if (w.has("kambu")) GRIP_BACK else GRIP_NONE)
        // the rope and her balance: live from the physics, or a gentle made-up one
        val f: RopeFeel? = c.rope
        val b = bal
        if (f != null && f.live) {
            p.trDy = f.dy; p.trSlope = f.slope; p.trCurve = f.curve
            b.lean = f.lean; b.err = f.err; b.errV = f.errV; b.effort = f.effort; b.live = true; b.air = f.air
        } else {
            p.trDy = 0.8f * sin(t * 3.1f); p.trSlope = 0.025f * sin(t * 1.3f + 0.4f); p.trCurve = 0.0015f
            b.err = fakeErr(t); b.lean = b.err; b.errV = (fakeErr(t + 0.02f) - b.err) / 0.02f
            b.effort = (abs(b.err) / 20f + abs(b.errV) / 200f).coerceIn(0f, 1f); b.live = false; b.air = false
        }
        val shut = DevilBlink.closed(t + 0.4f)
        if (shut > 0f && p.eyesHappy < 0.5f) p.eyeOpen = minOf(p.eyeOpen, 1f - shut)
        // pulled along on the rope by a finger (a small drag): she stays on it, balancing
        val st2 = if ((s == MonkeyState.DRAGGED) && b.live) MonkeyState.IDLE else s
        when (st2) {
            MonkeyState.IDLE -> idle(p, t, b)
            MonkeyState.WALK -> if (rides(t, st)) bike(p, t, b) else walk(p, t, b, pole = w.has("kambu"))
            MonkeyState.DANCE -> dance(p, st, t, b)
            MonkeyState.WAVE -> {
                stand(p, t, b)
                Veera.arm(p, false, 30f + 7f * sin(t * 11f), -96f, 1f)
                p.eyesHappy = 1f; p.mouthOpen = 0.3f; p.mouthSmile = 1f
            }
            MonkeyState.TALKING -> stand(p, t, b)
            MonkeyState.SLEEP -> { stand(p, t, b); lie(p, t, 1f); stick(p, 0f, GRIP_NONE) }
            MonkeyState.POWER -> power(p, t, st, c, b)
            MonkeyState.HIDDEN -> Unit
            MonkeyState.FALLING, MonkeyState.DRAGGED -> {
                // off the rope: legs free and kicking, arms flailing
                onRope(p); p.trAir = 1f
                p.legLSwing = 10f * sin(t * 9f); p.legRSwing = -10f * sin(t * 9f); p.legLLift = 4f; p.legRLift = 4f
                for (sd in intArrayOf(-1, 1)) Veera.arm(p, sd < 0, sd * 40f, -70f + 10f * sin(t * 12f + sd), 1f)
                p.eyeOpen = 1.3f; p.mouthOpen = 0.6f; p.mouthSmile = 0f
            }
            else -> stand(p, t, b)
        }
        if (b.live && st2 != MonkeyState.FALLING && st2 != MonkeyState.DRAGGED && st2 != MonkeyState.HIDDEN) {
            if (b.air) p.trAir = 1f
            p.bodyY += f!!.comp * (1f - p.trLie)   // her knees take the rope's bounce (in the air: how high she is)
        }
        if (!w.has("kambu")) stick(p, 0f, GRIP_NONE)
    }

    private fun power(p: Pose, t: Float, st: Float, c: AnimContext, b: Bal) {
        val k = c.powerK
        when (c.power?.id) {
            "ropeshow" -> if (c.powerPhase == PowerPhase.CHARGE) show(p, k * SHOW_SECS, t, b) else bow(p, k, t, b)
            "ropeflip" -> flip(p, k, t, b)
            "ropekambu" -> kambu(p, k, t, b)
            "ropedance" -> dance(p, k * DANCE_SECS, t, b)
            "ropehop" -> hop(p, k, t, b)
            else -> stand(p, t, b)
        }
    }

    override fun mapAction(a: BodyAction, w: Wear): BodyAction? = when (a) {
        BodyAction.CLIMB -> BodyAction.JUMP
        else -> super.mapAction(a, w)
    }
    override fun mapGag(g: Gag, w: Wear): Gag = when (g) {
        Gag.TAIL_HIDE -> Gag.FAKE_SLEEP
        else -> g
    }

    override fun identity(screen: String) = """
You ARE ${CharacterNames.TIGHTROPE}: a brave, playful little rope-walking girl who lives on a springy rope stretched across your human's $screen (inside the PopPal app). You wear a magenta-and-yellow acrobat top, a teal frilly skirt over striped leggings, two braids with red ribbons and silver anklet bells, and you carry a little stick (kambu) on your back that you spin like a silambam stick.
You are an original character. When introducing yourself, say you are ${CharacterNames.TIGHTROPE}.
Personality: cheerful, daring and a bit cheeky; you love balancing, walking your rope, flips and dancing on it; you dare your human to shake the rope and you never fall, because you balance from your hips. You talk about balance, focus and trying again, always kind and encouraging.
Speak mostly in clear, simple English. Only occasionally drop in a single light Tamil word, never in every message.
"""

    override fun body(w: Wear, compact: Boolean) = if (compact) """
You are a cute little tightrope girl on a rope. Put ONE tag in square brackets to move: [dance] [jump] [wave] [giggle] [angry] [sleep] [hide] [spin] [think] [happy] [sad] [power].
Example:
Human: hi
${CharacterNames.TIGHTROPE}: [wave] Hi from my rope! Want to shake it? 🎪""" else """
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your body. ${heroTags("you walk your rope, you don't climb")}
[wave] = a wave from the rope, the other arm out for balance. [dance] = your rope dance (toe points, a leg up high, a twirl on one foot, little hops). [sleep] = you lie along your rope like a hammock.
Superpower: [power] = a rope power (the rope show: walk, spin your kambu on one foot, a back flip back onto the rope, a dance; a back flip; the kambu on one foot; a rope dance).
${w.describe()}
When your human asks you to move, DO it with the tag and say something fun in character.
"""
}
