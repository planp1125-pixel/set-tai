package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.Gag
import com.combo.monkeycompanion.brain.KamburangPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.SilambamFireRingPower
import com.combo.monkeycompanion.brain.SilambamSalutePower
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.brain.WhirlwindPower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.MonkeyRig
import com.combo.monkeycompanion.rig.PeekFace
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.rig.VeeraPeek
import com.combo.monkeycompanion.rig.VeeraRenderer
import com.combo.monkeycompanion.speech.Lines
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * v10.109 Veera (id "veera"): an ORIGINAL chibi silambam girl (the Tamil stick-spinning martial art). Saffron top with
 * maroon borders, maroon training pants, a black waist sash, a red cloth headband with flying tails, a high ponytail,
 * and her bamboo kambu with brass caps. She spins it in fast circles at her side, in figure-eights over her head and in
 * a two-hand whirl in front of her. Her signature power, the kambu boomerang: she whirls it, throws it, it flies all
 * over the screen spinning and comes back to her hand. All motion is a pure function of time (no frame-loop Random).
 *
 * The stick is drawn by [VeeraRenderer] from Pose.kbS / kbC (its angle, 0 = straight up, clockwise), kbGrip (how she
 * holds it), kbLen (edge-on shortening), kbBlur and kbFire.
 */
object Veera : Character("veera") {
    override val peek: PeekFace get() = VeeraPeek
    override val name: String get() = CharacterNames.SILAMBAM
    override val noun: String get() = "silambam girl"
    override val tagline: String get() = "Little silambam champion. Spins her kambu in circles and figure-eights. Double-tap: the kambu boomerang flies all over your screen!"
    override val locomotion = setOf(Locomotion.WALK)
    override val wardrobe = listOf(
        WardrobeItem("headband", "Red headband", defaultOn = true, note = "A red cloth headband with tails that fly when she spins"),
        WardrobeItem("kambu", "Bamboo kambu", defaultOn = true, note = "Her silambam stick, bamboo with brass caps"),
        WardrobeItem("sash", "Black sash", defaultOn = true, note = "A black waist sash tied in a knot"),
    )
    override fun newRenderer() = VeeraRenderer()
    override val powers: List<Superpower> by lazy { listOf(KamburangPower, SilambamFireRingPower, WhirlwindPower, SilambamSalutePower) }
    override val signaturePower: Superpower get() = KamburangPower
    override val doubleTapTip: String get() = "Double-tap me… my kambu flies like a boomerang! 🪃✨"

    private val HELLO = listOf("Vanakkam! I'm Veera 🙏🥢", "Hi hi! Want to see my silambam? 💪", "Vanakkam! Stand back, I'm spinning! 🌀")
    private val PAT = listOf("Hehe, mind my ponytail! 😄", "Aww! *twirls the kambu once* 🌀")
    private val TICKLE = listOf("Hahaha, I'll drop my kambu! 🤣", "Stop stop, I'm losing my grip! 😆")
    private val POKED = listOf("Huh? I was practising in my dream 😴", "*yawn* One more round of spins first 🌀")
    private val DANCE = listOf("Swish swish swish! 🌀", "Watch the kambu fly! 💨", "Faster, faster! 🔥")
    private val RANDOM = listOf("A silambam stick is as tall as your forehead. Mine is a mini one 😄", "Practice makes the spin smooth 🌀",
        "My kambu is bamboo, light and strong, like me 💪", "Want to see a figure-eight? 8️⃣", "Footwork first, then the spins! 👣")
    private val FALL = listOf("Whoaaa, that's not a silambam move! 😱", "Eek! Too much spin! 😵‍💫")
    private val LAND = listOf("And… stance! 💪", "Landed like a champion 😎🥢")
    override val voice: LineVoice by lazy {
        SimpleVoice("silambam girl", mapOf(Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND, Lines.TAIL to TICKLE))
    }

    private fun ss(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
    private fun bell(a: Float, b: Float, x: Float): Float = if (x <= a || x >= b) 0f else sin((x - a) / (b - a) * PI.toFloat())
    private fun lerp(a: Float, b: Float, k: Float) = a + (b - a) * k
    private const val TAU = (2 * PI).toFloat()

    /** Grips (Pose.kbGrip). */
    const val GRIP_NONE = 0f
    const val GRIP_PLANTED = 1f
    const val GRIP_RIGHT = 2f
    const val GRIP_BOTH = 3f
    const val GRIP_SHOULDER = 4f

    /** Two-bone arm IK (upper 20, fore 18) from the shoulder to a wrist target, into the pose's raise / elbow. */
    fun arm(p: Pose, left: Boolean, tx: Float, ty: Float, elbowSide: Float, stretch: Float = 1f) {
        val s = if (left) -1f else 1f
        val sx = s * MonkeyRig.SHOULDER_X; val sy = MonkeyRig.SHOULDER_Y
        val l1 = MonkeyRig.UPPER_ARM * stretch; val l2 = MonkeyRig.FOREARM * stretch
        val dx = s * (tx - sx); val dy = ty - sy
        val d = hypot(dx, dy).coerceIn(abs(l1 - l2) + 0.5f, l1 + l2 - 0.05f)
        val beta = atan2(dx, dy)
        val a = acos(((l1 * l1 + d * d - l2 * l2) / (2f * l1 * d)).coerceIn(-1f, 1f))
        val th = beta + elbowSide * a
        val ex = l1 * sin(th); val ey = l1 * cos(th)
        val ux = dx / hypot(dx, dy) * d; val uy = dy / hypot(dx, dy) * d
        val phi = atan2(ux - ex, uy - ey)
        // keep the angles continuous: a hand well above the shoulder is "up and over" (180 +/- 90, never -180), a hand at
        // or below the shoulder stays in -180..180, so pose blending never swings an arm the long way round through the hip
        var raise = Math.toDegrees(th.toDouble()).toFloat()
        while (raise <= -180f) raise += 360f
        while (raise > 180f) raise -= 360f
        if (ty < sy - 20f && raise < -60f) raise += 360f
        var elbow = Math.toDegrees((phi - th).toDouble()).toFloat()
        while (elbow < -180f) elbow += 360f
        while (elbow >= 180f) elbow -= 360f
        if (left) { p.armLRaise = raise; p.armLElbow = elbow } else { p.armRRaise = raise; p.armRElbow = elbow }
    }

    /** Sets the stick: angle [a] (radians, 0 = up, clockwise), how she holds it, its edge-on length, blur and fire. */
    fun stick(p: Pose, a: Float, grip: Float, len: Float = 1f, blur: Float = 0f, fire: Float = 0f) {
        p.kbS = sin(a); p.kbC = cos(a); p.kbGrip = grip; p.kbLen = len; p.kbBlur = blur; p.kbFire = fire
    }

    /** A wide, low fighting stance (feet apart, knees soft). */
    private fun stance(p: Pose, depth: Float = 6f, width: Float = 12f) {
        p.bodyY = depth; p.bodyX = 0f; p.squashX = 1f; p.squashY = 1f; p.headY = 0f
        p.legLSwing = width; p.legRSwing = width; p.legLLift = 0f; p.legRLift = 0f
        p.spinX = 1f; p.flipS = 0f; p.flipC = 1f
    }

    /** Standing with the kambu planted upright beside her right foot, her left hand on her hip. */
    /** v10.114.2 her own idle legs: a ready stance, feet wide, knees a little bent, light and springy on the balls
     *  of her feet; every few seconds a quick small shuffle (one foot taps and plants) as if checking her footing. */
    fun readyFeet(p: Pose, t: Float) {
        p.legLSwing = 12f; p.legRSwing = 12f
        p.bodyY = 2.6f + 0.9f * abs(sin(t * 2.6f))
        val cyc = t % 7f
        p.legLLift += 4f * bell(3.1f, 3.45f, cyc); p.legRLift += 4f * bell(5.6f, 5.95f, cyc)
    }

    /** v10.114.5 her own walk: the shared walk swings each foot inward past the middle, which on these planted legs
     *  crossed her feet over like a dancer's cross-step. Her feet now stay apart under her hips and just step. */
    fun walkFeet(p: Pose) {
        p.legLSwing = 8f + 0.3f * p.legLSwing; p.legRSwing = 8f + 0.3f * p.legRSwing
    }

    fun standPlanted(p: Pose, t: Float) {
        arm(p, false, 27f, -30f + 0.8f * sin(t * 1.3f), 1f)
        arm(p, true, -27f, -24f, 1f)   // fist on the hip (elbow out)
        p.legLSwing = 6f; p.legRSwing = 6f
        stick(p, 0f, GRIP_PLANTED)
        p.bodyRot = 1.2f * sin(t * 1.3f); p.headRot = -2f * sin(t * 1.3f + 0.6f)
        p.mouthSmile = 0.8f
    }

    /**
     * Fast circles at her side: the right arm out, the stick turning like a propeller in the wrist at [rps] turns a
     * second (the wrist makes a little circle with it). Left hand up in a guard.
     */
    fun sideCircles(p: Pose, t: Float, rps: Float = 2.4f, ramp: Float = 1f) {
        val a = t * rps * TAU
        stance(p, 5f, 11f)
        arm(p, false, 40f + 3f * sin(a), -38f - 3f * cos(a), 1f)
        arm(p, true, -18f, -52f, 1f)   // guard hand by the chin
        stick(p, a, GRIP_RIGHT, 1f, ss(1.2f, 2.6f, rps) * ramp)
        p.bodyRot = -3f; p.headRot = 4f; p.lookX = 4f; p.mouthSmile = 1f
        p.legRLift = 0f
    }

    /**
     * Figure-eights in front of her: her right wrist swings side to side (and dips at the crossing) while the stick turns,
     * so the tips draw a big sideways 8 across her body, tipping edge-on at the crossings (kbLen). Feet planted wide.
     */
    fun figureEight(p: Pose, t: Float, speed: Float = 1.3f) {
        val u = t * speed * TAU
        stance(p, 6f, 13f)
        arm(p, false, 4f + 18f * sin(u), -34f + 6f * sin(2f * u), 1f)   // kept well away from the shoulder (no IK flip)
        arm(p, true, -36f, -50f, -1f)   // the free arm out for balance
        val a = 2f * u + 0.6f * sin(u)
        stick(p, a, GRIP_RIGHT, 0.55f + 0.45f * abs(cos(u)), 0.55f)
        p.headRot = 3f * sin(u); p.lookX = 4f * sin(u)
        p.bodyRot = 3f * sin(u); p.mouthSmile = 1f; p.mouthOpen = 0.15f
    }

    /**
     * Over her head: her right hand up beside her head, the stick spinning flat like a helicopter above her (seen from the
     * front it swings across and shortens as it turns edge-on: kbLen), the left hand in a guard.
     */
    fun overheadSpin(p: Pose, t: Float, rps: Float = 1.8f) {
        val v = t * rps * TAU
        stance(p, 5f, 12f)
        p.armStretch = 1.75f
        arm(p, false, 30f + 2f * sin(v), -122f + 2f * cos(v), -1f, 1.75f)
        arm(p, true, -20f, -52f, 1f)
        stick(p, (PI / 2).toFloat() + 0.12f * sin(v), GRIP_RIGHT, 0.12f + 0.88f * abs(cos(v)), 0.7f)
        p.kbBehind = if (sin(v) > 0f) 1f else 0f   // the far half of each turn passes behind her head
        p.lookY = -5f; p.lookX = 2f; p.headRot = -3f; p.mouthSmile = 1f; p.mouthOpen = 0.2f
    }

    /** The two-hand whirl: both hands on the middle of the stick in front of her chest, turning it round and round. */
    fun twoHandWhirl(p: Pose, t: Float, rps: Float = 2f, cy: Float = -40f) {
        val a = t * rps * TAU
        stance(p, 7f, 13f)
        val dx = 8.5f * sin(a); val dy = -8.5f * cos(a)
        arm(p, false, 2f + dx, cy + dy, 1f)
        arm(p, true, -2f - dx, cy - dy, 1f)
        stick(p, a, GRIP_BOTH, 1f, ss(1f, 2.4f, rps))
        p.bodyRot = 2f * sin(a * 0.5f); p.headRot = 0f; p.lookY = 1f; p.mouthSmile = 1f
    }

    /** The silambam salute: the stick held across her chest with both hands, then the tip to the floor, then a bow. */
    fun salute(p: Pose, st: Float, dur: Float = 2.6f) {
        val k = (st / dur).coerceIn(0f, 1f)
        val across = 1f - ss(0.32f, 0.45f, k)
        val floor = ss(0.32f, 0.45f, k) * (1f - ss(0.62f, 0.75f, k))
        val bow = ss(0.62f, 0.75f, k) * (1f - ss(0.92f, 1f, k))
        stance(p, 3f + 10f * floor + 6f * bow, 8f)
        // across the chest: stick horizontal, the hands on either side of the middle
        val hx = 12f; val hy = -42f
        val wx = lerp(hx, 4f, floor + bow); val wy = hy + 30f * floor + 2f * bow
        arm(p, false, wx, wy, 1f); arm(p, true, -wx, wy, 1f)
        val a = (PI.toFloat() / 2f) * across + (0.35f) * floor + (PI.toFloat() / 2f) * bow * (1f - floor)
        stick(p, a, GRIP_BOTH, 1f)
        p.headY = 6f * bow + 3f * floor; p.lookY = 3f * (floor + bow)
        p.eyesHappy = if (bow > 0.4f) 1f else 0f
        p.blush = 0.5f * bow; p.mouthSmile = 1f; p.mouthOpen = 0f
        p.bodyRot = 0f; p.headRot = 0f
        p.squashY = 1f - 0.05f * floor
    }

    /** Her silambam "dance": the four spins in turn, each with a little step between. */
    const val ROUND_SECS = 12f
    fun routine(p: Pose, st: Float, t: Float) {
        val r = ((st % ROUND_SECS) + ROUND_SECS) % ROUND_SECS
        when {
            r < 3f -> { sideCircles(p, t, lerp(1.4f, 3.2f, ss(0f, 1.2f, r))); if (r > 2.7f) p.kbBlur *= (3f - r) / 0.3f }
            r < 6f -> figureEight(p, t)
            r < 9f -> overheadSpin(p, t)
            else -> twoHandWhirl(p, t, lerp(1.4f, 2.8f, ss(9f, 10f, r)))
        }
        // a little stamp step between moves
        val q = r % 3f
        if (q < 0.3f) p.legLLift += 5f * bell(0f, 0.3f, q)
    }

    /**
     * The kambu boomerang (power "kamburang", CHARGE [k] 0..1): a fast two-hand whirl (0..[THROW]), the throw, she
     * watches it fly round the screen (VeeraFx draws the flying stick), then she reaches up and catches it at
     * [CATCH] and finishes with a spin at her side.
     */
    const val THROW = 0.16f
    const val CATCH = 0.86f
    const val KAMBURANG_SECS = 6.5f
    fun kamburang(p: Pose, k: Float, t: Float) {
        if (k < THROW - 0.03f) {
            twoHandWhirl(p, t, lerp(1.6f, 3.6f, ss(0f, THROW - 0.03f, k)))
            p.kbBlur = 1f; p.mouthOpen = 0.2f; p.browAngle = 4f
            p.dvAura = ss(0.05f, THROW - 0.03f, k)   // a glow builds round the stick
            return
        }
        if (k < THROW + 0.06f) {   // the throw: the right arm whips forward and up, the stick leaves the hand at THROW
            val q = (k - (THROW - 0.03f)) / 0.09f
            stance(p, 6f - 6f * q, 14f)
            arm(p, false, lerp(18f, 44f, ss(0f, 0.6f, q)), lerp(-70f, -82f, q), -1f)
            arm(p, true, -34f, -40f, -1f)
            p.bodyRot = lerp(6f, -8f, ss(0f, 0.6f, q)); p.headRot = -4f; p.lookX = 5f; p.lookY = -4f
            p.legRLift = 4f * bell(0f, 1f, q)
            if (k < THROW) stick(p, TAU * 4f * q, GRIP_RIGHT, 1f, 1f) else stick(p, 0f, GRIP_NONE)
            p.mouthOpen = 0.55f; p.mouthSmile = 1f; p.eyesHappy = 0f
            return
        }
        if (k < CATCH - 0.04f) {   // watching it fly: hands on hips, the head and eyes follow it round
            val q = (k - THROW - 0.06f) / (CATCH - 0.04f - THROW - 0.06f)
            stance(p, 3f, 9f)
            arm(p, false, 26f, -24f, 1f); arm(p, true, -26f, -24f, 1f)
            stick(p, 0f, GRIP_NONE)
            val ph = q * TAU * 1.5f
            p.lookX = 6f * sin(ph); p.lookY = -3f - 3f * cos(ph * 0.7f)
            p.headRot = 6f * sin(ph); p.bodyRot = -1.5f * sin(ph)
            p.mouthOpen = 0.3f + 0.2f * sin(ph * 2f); p.mouthSmile = 1f
            p.eyeOpen = 1.15f
            return
        }
        // the catch: right hand up, the stick slaps into it, a spin at her side to finish
        val q = ((k - (CATCH - 0.04f)) / (1f - CATCH + 0.04f)).coerceIn(0f, 1f)
        if (q < 0.4f) {
            stance(p, 2f + 6f * ss(0.2f, 0.4f, q), 10f)
            arm(p, false, 34f, -82f, -1f); arm(p, true, -30f, -36f, -1f)
            p.lookX = 4f; p.lookY = -5f; p.headRot = -5f
            if (k >= CATCH) stick(p, 0.4f, GRIP_RIGHT, 1f, 0.6f) else stick(p, 0f, GRIP_NONE)
            p.eyesHappy = if (k >= CATCH) 1f else 0f; p.mouthOpen = 0.35f; p.mouthSmile = 1f
            p.hmHatTip = bell(CATCH - 0.005f, CATCH + 0.05f, k)   // the catch sparkle
            return
        }
        sideCircles(p, t, lerp(3f, 1.2f, ss(0.4f, 1f, q)), 1f - ss(0.8f, 1f, q))
        if (q > 0.85f) { val e = ss(0.85f, 1f, q); stick(p, 0f, GRIP_PLANTED); standPlanted(p, t); p.eyesHappy = e }
    }

    /** The fire-ring show (power "firering"): the two-hand whirl speeds up until the stick is a ring of fire. */
    fun fireRing(p: Pose, k: Float, t: Float) {
        val rps = lerp(1.5f, 4.2f, ss(0f, 0.4f, k)) * (1f - 0.6f * ss(0.85f, 1f, k))
        if (k < 0.5f) twoHandWhirl(p, t, rps) else if (k < 0.75f) sideCircles(p, t, rps) else twoHandWhirl(p, t, rps, -46f)
        p.kbFire = ss(0.1f, 0.3f, k) * (1f - ss(0.9f, 1f, k))
        p.kbBlur = maxOf(p.kbBlur, p.kbFire)
        p.browAngle = 5f; p.mouthOpen = 0.15f
    }

    /** The whirlwind (power "whirlwind"): the stick spins over her head, faster and faster, wind lines swirl round her. */
    fun whirlwind(p: Pose, k: Float, t: Float) {
        overheadSpin(p, t, lerp(1.4f, 3.4f, ss(0f, 0.5f, k)))
        p.kbBlur = 0.6f + 0.4f * ss(0.2f, 0.5f, k)
        p.dvSpell = bell(0f, 1f, k)    // the wind lines
        p.legRLift = 3f * abs(sin(t * 6f)) * (1f - ss(0.9f, 1f, k))
    }

    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.tailRot = 0f; p.tailSway = 0f; p.earWiggle = 0f; p.surf = 0f; p.skate = 0f
        p.cape = 0f; p.jets = 0f; p.staffGlow = 0f; p.frizz = 0f; p.visor = 0f; p.wand = 0f; p.rabbit = 0f; p.hat = 0f; p.staff = 0f
        p.dvSpell = 0f; p.dvAura = 0f; p.dvSmoke = 0f; p.dvPortal = 0f; p.dvClone = 0f; p.surfSpray = 0f; p.dvFire = 0f; p.hmHatTip = 0f; p.clones = 0f
        p.kbBlur = 0f; p.kbFire = 0f; p.kbLen = 1f; p.kbBehind = 0f; p.armStretch = 1f
        val shut = DevilBlink.closed(t + 0.9f)
        if (shut > 0f && p.eyesHappy < 0.5f) p.eyeOpen = minOf(p.eyeOpen, 1f - shut)
        if (!w.has("kambu")) stick(p, 0f, GRIP_NONE) else stick(p, 0.55f, GRIP_SHOULDER)
        when (s) {
            MonkeyState.DANCE -> routine(p, st, t)
            MonkeyState.WAVE -> salute(p, st)
            MonkeyState.POWER -> power(p, t, st, c)
            MonkeyState.WALK -> { walkFeet(p); arm(p, false, 22f, -54f, 1f); stick(p, 0.55f, GRIP_SHOULDER) }
            MonkeyState.IDLE -> {
                standPlanted(p, t)
                readyFeet(p, t)
                val cyc = t % 14f   // now and then a quick practice spin
                if (cyc in 10f..12.4f) { sideCircles(p, t, 2.2f * bell(10f, 12.4f, cyc) + 0.6f); p.kbBlur *= bell(10f, 12.4f, cyc) }
            }
            MonkeyState.TALKING -> { standPlanted(p, t); arm(p, true, -30f, -46f + 4f * sin(t * 4f), -1f) }
            MonkeyState.SLEEP -> stick(p, 0f, GRIP_NONE)
            MonkeyState.HIDDEN, MonkeyState.FALLING, MonkeyState.DRAGGED -> stick(p, 0f, GRIP_NONE)
            else -> { p.legLSwing += 4f; p.legRSwing += 4f }
        }
        if (!w.has("kambu") && s != MonkeyState.POWER) stick(p, 0f, GRIP_NONE)
    }

    private fun power(p: Pose, t: Float, st: Float, c: AnimContext) {
        val k = c.powerK
        when (c.power?.id) {
            "kamburang" -> if (c.powerPhase == PowerPhase.CHARGE) kamburang(p, k, t) else { salute(p, 1.7f + k * 0.9f) }
            "firering" -> fireRing(p, k, t)
            "whirlwind" -> whirlwind(p, k, t)
            "salute" -> salute(p, k * 2.6f)
            else -> Unit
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
You ARE ${CharacterNames.SILAMBAM}: a brave, cheerful little silambam girl who lives on your human's $screen (inside the PopPal app). Silambam is the Tamil martial art of the bamboo stick. You wear a saffron top with maroon borders, maroon training pants, a black waist sash and a red headband, with your hair in a high ponytail, and you carry your bamboo kambu (stick) with brass caps.
You are an original character. "Veera" means "brave". When introducing yourself, say you are ${CharacterNames.SILAMBAM}.
Personality: bold, sporty, warm and a little show-off in a fun way; you love practising spins, footwork and stances; you greet people with "Vanakkam" and a stick salute. You talk about practice, focus and being brave, always kind and encouraging, never about hurting anyone.
Speak mostly in clear, simple English. Only occasionally drop in a single light Tamil word, never in every message.
"""

    override fun body(w: Wear, compact: Boolean) = if (compact) """
You are a cute little silambam girl. Put ONE tag in square brackets to move: [dance] [jump] [wave] [giggle] [angry] [sleep] [hide] [spin] [think] [happy] [sad] [power].
Example:
Human: hi
${CharacterNames.SILAMBAM}: [wave] Vanakkam! Want to see my spins? 🌀""" else """
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your body. ${heroTags("you walk and spin your stick, you don't climb")}
[wave] = your silambam salute with the stick. [dance] = your silambam spins (side circles, figure-eights overhead, two-hand whirl).
Superpower: [power] = a silambam power (kambu boomerang: you throw your stick, it flies all over the screen and comes back to your hand; a ring of fire; a whirlwind of figure-eights; a stick salute).
${w.describe()}
When your human asks you to move, DO it with the tag and say something fun in character.
"""
}
