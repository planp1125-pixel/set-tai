package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.Gag
import com.combo.monkeycompanion.brain.GuardLightPower
import com.combo.monkeycompanion.brain.KaruppuThunderPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.NightPatrolPower
import com.combo.monkeycompanion.brain.NightRidePower
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.brain.WatchWhistlePower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.KaavalPeek
import com.combo.monkeycompanion.rig.KaavalRenderer
import com.combo.monkeycompanion.rig.PeekFace
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.speech.Lines
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Kaaval Veeran (id "kaaval"): an ORIGINAL chibi village night watchman, not any deity or real person. A cream
 * watchman's turban with an indigo stripe and a loose tail, a huge black handlebar moustache he loves to twirl, a navy
 * watch coat with brass buttons and a leather cross strap with his brass whistle, a cream half-veshti with a green and
 * gold border, leather sandals, and his brass hurricane lantern that glows warm at night. He rides Vellai, a little
 * white horse with a blue saddle cloth and bells.
 *
 * His powers keep a friend's screen safe: the guard light (a golden dome that bounces other characters' pranks away),
 * the night patrol (a lantern beam sweeping a dark screen), the watch whistle and the night ride. All motion is a pure
 * function of time (no frame-loop Random).
 */
object KaavalVeeran : Character("kaaval") {
    override val peek: PeekFace get() = KaavalPeek
    override val name: String get() = CharacterNames.NIGHT_GUARD
    override val noun: String get() = "night watchman"
    override val tagline: String get() = "The village night watchman with a big moustache, a glowing lantern and his white horse Vellai. Double-tap: his guard light keeps pranks off your screen!"
    override val locomotion = setOf(Locomotion.WALK)
    override val wardrobe = listOf(
        WardrobeItem("lantern", "Brass lantern", defaultOn = true, note = "His hurricane lantern, warm and bright"),
        WardrobeItem("turban", "Watchman's turban", defaultOn = true, note = "A cream turban with an indigo stripe"),
        WardrobeItem("whistle", "Brass whistle", defaultOn = true, note = "On a cord across his chest"),
    )
    override fun newRenderer() = KaavalRenderer()
    override val powers: List<Superpower> by lazy { listOf(GuardLightPower, NightPatrolPower, WatchWhistlePower, NightRidePower) }
    override val signaturePower: Superpower get() = GuardLightPower
    /** v10.113 the rare thunder scene: kept out of the menus and the random double-tap pick (MonkeyView plays it rarely). */
    override val hiddenPowers: List<Superpower> by lazy { listOf(KaruppuThunderPower) }
    override val doubleTapTip: String get() = "Double-tap me… my guard light keeps your screen safe! 🏮🛡️"

    private val HELLO = listOf("Vanakkam! Kaaval Veeran on duty 🏮", "All is safe tonight! *twirls moustache* 😎", "Vanakkam! Vellai and I are watching over you 🐴🏮")
    private val PAT = listOf("Hehe, careful, the moustache took years! 😄", "Aww! *tips his turban* 🙏")
    private val TICKLE = listOf("Hahaha, a guard must not giggle! 🤣", "Stop stop, my moustache will droop! 😆")
    private val POKED = listOf("Huh? I was not sleeping, I was… listening! 👂😴", "*yawn* Night shift is long… 🏮")
    private val DANCE = listOf("Ho! Vellai, dance! 🐴🎶", "Clip-clop, clip-clop! 🐴", "Lantern up, everybody! 🏮")
    private val RANDOM = listOf("A good watchman sleeps in the day 😴", "Every street is safe when the lantern is lit 🏮",
        "Vellai can gallop faster than a bus! 🐴💨", "This moustache? Ninety twirls every morning 😎", "Who goes there? Oh, it's only you 😄")
    private val FALL = listOf("Whoaaa! Vellai, catch me! 😱", "Eek! My lantern! 🏮😵‍💫")
    private val LAND = listOf("And… still on duty! 💪", "Lantern safe, moustache safe 😎🏮")
    override val voice: LineVoice by lazy {
        SimpleVoice("night watchman", mapOf(Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND, Lines.TAIL to TICKLE))
    }

    private fun ss(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
    private fun bell(a: Float, b: Float, x: Float): Float = if (x <= a || x >= b) 0f else sin((x - a) / (b - a) * PI.toFloat())
    private fun lerp(a: Float, b: Float, k: Float) = a + (b - a) * k
    private const val TAU = (2 * PI).toFloat()

    /** Lantern places (Pose.kvLamp). */
    const val LAMP_NONE = 0f
    const val LAMP_RIGHT = 1f
    const val LAMP_LEFT = 2f
    const val LAMP_GROUND = 3f

    /** How high he sits on Vellai (rig units, his bodyY while riding). */
    const val SADDLE = -40f
    /** Vellai's bob this frame (rig units, + = up), shared with the renderer so horse and rider move as one. */
    fun horseBob(p: Pose): Float = p.kvGait * 3f * sin(2f * p.kvGallop) + (1f - p.kvGait) * 0.8f * sin(p.kvGallop * 0.25f)

    /**
     * v10.114.1 his hands, mirrored: the poses below are written as if his right hand were on screen right, but he faces
     * us, so his right hand is the one on screen left. The lantern (and Karuppasamy's aruval) belong in his right hand.
     */
    private fun arm(p: Pose, left: Boolean, tx: Float, ty: Float, side: Float, stretch: Float = 1f) = Veera.arm(p, !left, -tx, ty, side, stretch)

    private fun base(p: Pose, t: Float) {
        p.bodyX = 0f; p.squashX = 1f; p.spinX = 1f; p.flipS = 0f; p.flipC = 1f
        // v10.114.2: he breathes in his chest (a tiny squash), not by bobbing on his knees: the bob made his
        // knees pump in and out like Natya's dance stance
        p.bodyY = 1f; p.squashY = 1f + 0.012f * sin(t * 1.6f)
        p.legLSwing = 7f; p.legRSwing = 7f; p.legLLift = 0f; p.legRLift = 0f
    }

    /** On duty: lantern hanging from his right hand (a little pendulum), left fist on his hip, chest out. */
    fun stand(p: Pose, t: Float) {
        base(p, t)
        arm(p, false, 26f, -20f + 0.6f * sin(t * 1.6f), 1f)
        arm(p, true, -27f, -24f, 1f)
        p.kvLamp = LAMP_RIGHT
        p.bodyRot = 0.8f * sin(t * 1.1f); p.headRot = -1.5f * sin(t * 1.1f + 0.5f)
        p.mouthSmile = 0.75f
    }

    /** v10.114.2 his own idle legs: feet planted a little wide, now and then a slow, heavy shift of weight from one
     *  foot to the other (one heel lifts and plants), never a bounce. [cyc] is seconds into the idle cycle. */
    fun watchmanFeet(p: Pose, cyc: Float) {
        p.legLSwing = 9f; p.legRSwing = 9f
        val a = bell(2f, 3.4f, cyc); val b = bell(10.6f, 12f, cyc)
        p.legRLift += 2.2f * a; p.legLLift += 2.2f * b
        p.bodyX += -1.4f * a + 1.4f * b; p.bodyRot += -1.2f * a + 1.2f * b
    }

    /** "Who goes there?": the lantern held up high, the left hand shading his eyes, looking left, then right. */
    fun lookAround(p: Pose, k: Float, t: Float) {
        base(p, t)
        val up = ss(0f, 0.15f, k) * (1f - ss(0.88f, 1f, k))
        p.armStretch = lerp(1f, 1.5f, up)
        arm(p, false, lerp(26f, 46f, up), lerp(-20f, -84f, up), lerp(1f, -1f, up), p.armStretch)
        arm(p, true, lerp(-27f, -16f, up), lerp(-24f, -108f, up), -1f, p.armStretch)
        p.kvLamp = LAMP_RIGHT
        val look = if (k < 0.5f) -ss(0.15f, 0.35f, k) else lerp(-1f, 1f, ss(0.5f, 0.7f, k)) * (1f - ss(0.85f, 1f, k))
        p.lookX = 6f * look; p.headRot = 9f * look; p.bodyRot = 2f * look
        p.browY = -2f * up; p.eyeOpen = 1f + 0.12f * up; p.mouthSmile = 0.2f; p.mouthOpen = 0.12f * up
        p.legLLift = 3f * bell(0.3f, 0.45f, k); p.legRLift = 3f * bell(0.62f, 0.78f, k)
        p.kvGlow = 0.35f * up
    }

    /** The moustache twirl: left fingers to the tip, a slow proud curl, a smug grin and a wink. */
    fun twirl(p: Pose, k: Float, t: Float) {
        stand(p, t)
        val on = ss(0f, 0.2f, k) * (1f - ss(0.82f, 1f, k))
        val circ = sin(k * TAU * 3f)
        arm(p, true, lerp(-27f, -23f + 1.5f * circ, on), lerp(-24f, -74f + 1.5f * sin(k * TAU * 3f + 1.6f), on), lerp(1f, -1f, on), lerp(1f, 1.1f, on))
        p.kvTwirl = on
        p.headRot = 5f * on; p.lookX = 3f * on; p.browAngle = -3f * on
        p.wink = if (k in 0.55f..0.75f) 1f else 0f
        p.mouthSmile = 1f
    }

    /** The watchman's salute: right hand flat to the turban brim, lantern swapped into the left hand. */
    fun salute(p: Pose, st: Float, dur: Float = 1.8f, t: Float = st) {
        base(p, t)
        val k = (st / dur).coerceIn(0f, 1f)
        val up = ss(0f, 0.25f, k) * (1f - ss(0.85f, 1f, k))
        p.armStretch = lerp(1f, 1.45f, up)
        arm(p, false, lerp(26f, 14f, up), lerp(-20f, -104f, up), lerp(1f, 1f, up), p.armStretch)
        arm(p, true, -25f, -20f, 1f, p.armStretch)
        p.kvLamp = LAMP_LEFT
        p.legLSwing = 3f; p.legRSwing = 3f   // heels together
        p.legRLift = 4f * bell(0.18f, 0.3f, k)   // the stamp
        p.bodyRot = 0f; p.headRot = 0f; p.mouthSmile = 0.9f; p.browAngle = 2f * up
        p.headY = -1.5f * up   // chin up
    }

    /** Riding Vellai: sits high, leans into the gallop, left hand on the reins, the lantern swinging up on the right. */
    fun ride(p: Pose, t: Float, gait: Float, rate: Float = 2.2f, lampUp: Float = 0.7f) {
        p.kvRide = 1f; p.kvGait = gait
        p.kvGallop = t * rate * TAU
        val hb = horseBob(p)
        p.bodyX = 0f; p.squashX = 1f; p.squashY = 1f; p.spinX = 1f; p.flipS = 0f; p.flipC = 1f
        p.bodyY = SADDLE - hb
        p.bodyRot = 5f * gait + 2f * gait * sin(2f * p.kvGallop + 0.8f)
        p.legLSwing = 0f; p.legRSwing = 0f; p.legLLift = 0f; p.legRLift = 0f
        p.armStretch = lerp(1f, 1.45f, lampUp)
        arm(p, true, -14f, -26f + 2f * gait * sin(2f * p.kvGallop), -1f, p.armStretch)   // reins (toward her head, screen right)
        arm(p, false, lerp(26f, 46f, lampUp), lerp(-20f, -72f, lampUp) + 3f * gait * sin(2f * p.kvGallop + 1f), lerp(1f, -1f, lampUp), p.armStretch)
        p.kvLamp = LAMP_RIGHT
        p.headRot = -3f * gait; p.lookX = 3f; p.mouthSmile = 1f; p.mouthOpen = 0.25f * gait
    }

    /** The guard light (power "guardlight", CHARGE [k]): lantern up, it flares, the dome spreads, pranks bounce off. */
    const val GUARD_SECS = 7f
    const val FLARE = 0.16f
    const val HIT1 = 0.46f
    const val HIT2 = 0.62f
    fun guardLight(p: Pose, k: Float, t: Float) {
        base(p, t)
        val up = ss(0.02f, FLARE, k) * (1f - ss(0.7f, 0.8f, k))
        p.armStretch = lerp(1f, 1.45f, up)
        arm(p, false, lerp(26f, 24f, up), lerp(-20f, -114f, up), lerp(1f, -1f, up), p.armStretch)
        p.kvLamp = LAMP_RIGHT
        p.kvGlow = ss(0.04f, FLARE, k) * (1f - 0.55f * ss(0.3f, 0.45f, k)) * (1f - ss(0.9f, 1f, k))
        // (the golden dome itself is full screen: KaavalFx.guard; Pose.kvShield draws a small one round him in previews)
        // the hits: he leans and grins as each prank bounces off the dome
        val h1 = bell(HIT1 - 0.02f, HIT1 + 0.08f, k); val h2 = bell(HIT2 - 0.02f, HIT2 + 0.08f, k)
        p.legLSwing = 11f; p.legRSwing = 11f; p.bodyY = 3f * up + 2f
        p.bodyRot = -3f * h1 + 3f * h2
        p.lookX = when { k < HIT1 - 0.08f -> 3f; k < HIT2 - 0.06f -> 6f; else -> -5f * ss(HIT2 - 0.06f, HIT2, k) }
        p.lookY = -4f * up
        p.mouthOpen = 0.4f * ss(0.02f, FLARE, k) * (1f - ss(FLARE + 0.04f, FLARE + 0.12f, k)) + 0.3f * (h1 + h2)
        p.mouthSmile = 1f; p.browAngle = 4f * up
        // the twirl after the second hit (left hand)
        val tw = ss(0.72f, 0.78f, k) * (1f - ss(0.94f, 1f, k))
        if (tw > 0.01f) {
            arm(p, true, lerp(-27f, -23f + 1.5f * sin(k * 60f), tw), lerp(-24f, -74f, tw), lerp(1f, -1f, tw), p.armStretch)
            p.kvTwirl = tw; p.wink = if (k in 0.8f..0.9f) 1f else 0f
        } else {
            arm(p, true, lerp(-27f, -34f, up), lerp(-24f, -44f, up), -1f, p.armStretch)   // the left hand out: "stop!"
        }
    }

    /** The night patrol (power "patrol", POSE [k]): the lantern held out, its beam swept across a dark screen. */
    const val PATROL_SECS = 6f
    /** Where the beam points (radians from straight up, + = to his left on screen... the right of the picture). */
    fun beamAngle(k: Float): Float = lerp(-1.1f, 1.1f, ss(0.12f, 0.45f, k)) + lerp(0f, -2.2f, ss(0.5f, 0.78f, k)) + 1.1f * ss(0.82f, 0.95f, k)
    fun patrol(p: Pose, k: Float, t: Float) {
        base(p, t)
        val up = ss(0f, 0.1f, k) * (1f - ss(0.92f, 1f, k))
        val a = beamAngle(k)
        p.armStretch = lerp(1f, 1.45f, up)
        arm(p, false, lerp(26f, 44f + 4f * sin(a), up), lerp(-20f, -72f - 6f * sin(a), up), lerp(1f, -1f, up), p.armStretch)
        arm(p, true, -27f, -24f, 1f, p.armStretch)
        p.kvLamp = LAMP_RIGHT; p.kvGlow = 0.6f * up
        p.lookX = 6f * sin(a); p.headRot = 8f * sin(a); p.bodyRot = 2f * sin(a)
        p.legLLift = 3f * bell(0.2f, 0.3f, k) + 3f * bell(0.55f, 0.65f, k); p.legRLift = 3f * bell(0.38f, 0.48f, k)
        p.browY = -1.5f * up; p.mouthSmile = if (k > 0.9f) 1f else 0.3f
        p.eyesHappy = if (k > 0.93f) 1f else 0f
    }

    /** The watch whistle (power "whistle", POSE [k]): whistle up to the lips, cheeks puff, three sharp blasts. */
    const val WHISTLE_SECS = 3.2f
    fun whistle(p: Pose, k: Float, t: Float) {
        stand(p, t)
        val on = ss(0f, 0.12f, k) * (1f - ss(0.88f, 1f, k))
        arm(p, true, lerp(-27f, -6f, on), lerp(-24f, -68f, on), -1f, lerp(1f, 1.1f, on))
        val blast = maxOf(bell(0.15f, 0.38f, k), bell(0.42f, 0.6f, k), bell(0.64f, 0.86f, k))
        p.kvWhistle = on * (0.5f + 0.5f * blast)
        p.blush = 0.6f * blast; p.eyeOpen = 1f - 0.5f * blast; p.browAngle = 6f * blast
        p.bodyY -= 2f * blast; p.mouthSmile = 0.2f
    }

    /** His dance: Vellai prances on the spot (high steps, like the folk dummy-horse dance) and he swings the lantern. */
    fun prance(p: Pose, st: Float, t: Float) {
        ride(p, t, 0.55f, 1.4f, 0.5f + 0.5f * sin(st * 2.2f).coerceAtLeast(0f))
        val turn = sin(st * 0.9f)
        p.bodyRot += 4f * turn; p.headRot = 6f * sin(st * 2.2f); p.lookX = 4f * turn
        p.kvRear = 0.25f * bell(0f, 1f, ((st % 4f) - 2.6f).coerceIn(0f, 1f))
        p.eyesHappy = if (sin(st * 2.2f) > 0.6f) 1f else 0f
    }

    /**
     * v10.113 the rare thunder scene (power "karuppu_thunder", CHARGE [k]), made cinematic in v10.114.1: the screen goes
     * almost black and the watchman rides white Vellai, seen only by his flickering lantern. A long quiet pause, a far
     * rumble, then lightning flashes three times: short and soft, long and brightest, short and soft. In each flash they
     * are seen as Karuppasamy on the black horse, his lantern his aruval, both a little bigger, and between the flashes
     * only the watchman's lantern in the dark. The horse gathers in the first flash, rears high through the long second
     * one and lands in the third. A beat of near-black,
     * then the watchman and white Vellai again by lantern light, and the night lifts. Karuppasamy is only ever seen in
     * the lightning's light. Never comic.
     */
    const val THUNDER_SECS = 8.5f
    /**
     * When each lightning flash comes (k), how long its light lasts (k) and how bright it is: v10.114.5 the first is short
     * and softer, the second longer and brightest (the main reveal), the third short and soft again, like a film shot.
     */
    val STRIKES = floatArrayOf(0.4f, 0.48f, 0.66f)
    private val STRIKE_LEN = floatArrayOf(0.035f, 0.13f, 0.035f)
    private val STRIKE_GLOW = floatArrayOf(0.62f, 1f, 0.62f)
    /** A far rumble in the dark before the first strike (no light on him). */
    const val RUMBLE = 0.27f
    /** The first strike, and when the last one's light dies. */
    val FLASH_IN = STRIKES[0]
    val FLASH_OUT = STRIKES[2] + STRIKE_LEN[2]
    /** How much bigger Karuppasamy and the black horse are drawn than the watchman and Vellai. */
    const val KARUPPU_GROW = 1.15f

    /** The lightning's light over the screen (0..1): a sudden white strike, a flickering hold, a quick die-away. */
    fun lightningLight(k: Float, t: Float): Float {
        var best = 0f
        for (i in STRIKES.indices) {
            val a = STRIKES[i]; val b = a + STRIKE_LEN[i]
            if (k < a - 0.002f || k > b + 0.012f) continue
            val attack = ((k - a) / 0.003f).coerceIn(0f, 1f)
            val decay = 1f - ss(b - 0.006f, b + 0.012f, k)
            // the strike itself is full white, then it flickers (lightning re-strikes in the same channel)
            val flick = if (k < a + 0.012f) 1f else if (i == 1) 0.95f + 0.05f * sin(t * 37f) else 0.86f + 0.14f * maxOf(sin(t * 37f + i), sin(t * 23f + 2f * i))
            best = maxOf(best, attack * decay * flick * STRIKE_GLOW[i])
        }
        return best.coerceIn(0f, 1f)
    }

    /** True while the lightning is bright enough to see him as Karuppasamy. */
    fun seenAsKaruppu(k: Float, t: Float) = lightningLight(k, t) > 0.32f

    fun thunder(p: Pose, k: Float, t: Float) {
        // the night comes down almost to black, stays through the scene, then lifts
        p.kvNight = ss(0.02f, 0.12f, k) * (1f - ss(0.86f, 0.93f, k))
        val light = lightningLight(k, t)
        // each strike lands with a hard white burst over him; after the last, a beat of near-black
        p.kvFlash = 0f
        for ((i, a) in STRIKES.withIndex()) p.kvFlash = maxOf(p.kvFlash, 0.85f * STRIKE_GLOW[i] * bell(a - 0.002f, a + 0.007f, k))   // one blinding instant, then he is seen
        p.kvDark = ss(FLASH_OUT - 0.006f, FLASH_OUT + 0.01f, k) * (1f - ss(FLASH_OUT + 0.05f, FLASH_OUT + 0.085f, k))
        p.puff = 1.2f * maxOf(bell(0.07f, 0.15f, k), bell(0.87f, 0.95f, k))
        // the horse's rear runs through the strikes (and the dark between them): she gathers in the second flash, surges
        // up between, stands high through the last one and comes down hard as its light dies
        val coil = bell(STRIKES[0] - 0.01f, STRIKES[1] + 0.02f, k)
        val up = ss(STRIKES[1] + 0.005f, STRIKES[1] + 0.05f, k); val down = ss(STRIKES[2] - 0.03f, STRIKES[2] + 0.008f, k)
        val rear = up * (1f - down) + 0.08f * bell(STRIKES[1] + 0.04f, STRIKES[1] + 0.08f, k)
        val impact = bell(STRIKES[2] - 0.002f, STRIKES[2] + 0.04f, k)
        when {
            k < 0.11f -> {   // night falls: he lifts his lantern and looks up at the sky
                stand(p, t); p.lookY = -5f * ss(0f, 0.06f, k); p.headRot = -3f; p.mouthSmile = 0f; p.mouthOpen = 0.15f; p.browY = -2f
                arm(p, false, 30f, -46f, 1f); p.kvGlow = 0.5f * ss(0f, 0.08f, k)
            }
            k < FLASH_OUT + 0.085f && light > 0.32f -> {   // seen in the lightning: Karuppasamy on the black horse
                ride(p, t, 0f, 2.4f, 0f)
                p.kvKaruppu = 1f; p.kvLamp = LAMP_NONE; p.kvNight = 0f
                p.kvCoil = coil; p.kvRear = rear; p.kvImpact = impact
                p.bodyY += 3f * coil + 4f * impact
                p.bodyRot = 0f; p.headRot = 0f; p.lookX = 0f; p.lookY = 0.5f; p.browY = 0f; p.browAngle = 0f
                p.eyeOpen = 1f; p.mouthSmile = 0.15f; p.mouthOpen = 0f; p.eyesHappy = 0f; p.wink = 0f; p.blush = 0f
                arm(p, true, -8f, -28f, -1f)   // the reins (toward her head, screen right)
                p.armStretch = 1.35f
                arm(p, false, 44f, -72f, -1f, p.armStretch)   // the aruval held up high in his right hand (where the lantern was)
                p.ksBless = 0f; p.ksHalo = 0.3f * ss(STRIKES[1], STRIKES[1] + 0.05f, k)
            }
            k < FLASH_OUT + 0.085f -> {   // in the dark: only the watchman's lantern on white Vellai, held up, watching the sky
                ride(p, t, 0f, 2.4f, 1f)
                p.kvCoil = coil; p.kvRear = rear * 0.55f; p.kvImpact = impact
                p.lookY = -5f; p.lookX = 2f * sin(t * 1.3f); p.mouthSmile = 0f; p.mouthOpen = 0.15f; p.browY = -2.5f; p.eyeOpen = 1.12f
                p.kvGlow = 0.35f + 0.25f * sin(t * 13f) * sin(t * 5f)   // the lantern flickers in the wind
            }
            k < 0.9f -> {   // the watchman and white Vellai again by lantern light: in awe, his hand on his heart
                ride(p, t, 0f, 2.4f, 0.75f)
                p.kvGlow = 0.5f
                arm(p, true, 6f, -40f, -1f, p.armStretch)
                p.lookY = -2f; p.lookX = -3f * sin(t * 1.5f); p.mouthSmile = 0.1f; p.mouthOpen = 0.25f; p.eyeOpen = 1.2f; p.browY = -2f
            }
            else -> stand(p, t)
        }
    }

    const val IDLE_SECS = 16f
    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.tailRot = 0f; p.tailSway = 0f; p.earWiggle = 0f; p.surf = 0f; p.skate = 0f
        p.cape = 0f; p.jets = 0f; p.staffGlow = 0f; p.frizz = 0f; p.visor = 0f; p.wand = 0f; p.rabbit = 0f; p.hat = 0f; p.staff = 0f
        p.dvSpell = 0f; p.dvAura = 0f; p.dvSmoke = 0f; p.dvPortal = 0f; p.dvClone = 0f; p.surfSpray = 0f; p.dvFire = 0f; p.hmHatTip = 0f; p.clones = 0f
        p.kbGrip = 0f; p.armStretch = 1f
        p.kvRide = 0f; p.kvGait = 0f; p.kvRear = 0f; p.kvGlow = 0f; p.kvShield = 0f; p.kvTwirl = 0f; p.kvWhistle = 0f
        p.kvLamp = LAMP_RIGHT; p.kvGallop = t * 0.6f
        p.kvKaruppu = 0f; p.kvFlash = 0f; p.kvNight = 0f; p.kvDark = 0f; p.kvCoil = 0f; p.kvImpact = 0f; p.ksBless = 0f; p.ksHalo = 0f; p.ksPetals = 0f
        val shut = DevilBlink.closed(t + 0.4f)
        if (shut > 0f && p.eyesHappy < 0.5f) p.eyeOpen = minOf(p.eyeOpen, 1f - shut)
        when (s) {
            MonkeyState.DANCE -> prance(p, st, t)
            MonkeyState.WAVE -> salute(p, st, 1.8f, t)
            MonkeyState.POWER -> power(p, t, st, c)
            MonkeyState.WALK -> {
                // v10.114.5 a watchman's steady march, not a dancer's side-step: feet stay under him a little wide, each foot
                // lifts in turn and comes down where it was (the shared walk swung the lifted leg out sideways with the knee
                // turned out, and crossed the other leg under him)
                val sw = (p.legLSwing / 8f).coerceIn(-1f, 1f)
                p.legLSwing = 8f - 2.5f * maxOf(0f, sw); p.legRSwing = 8f - 2.5f * maxOf(0f, -sw)
                p.legLLift = 5f * maxOf(0f, sw); p.legRLift = 5f * maxOf(0f, -sw)
                p.bodyY = -1.2f * abs(sw); p.bodyRot = 1.5f * sw; p.headRot = -1f * sw
                arm(p, false, 25f + 3f * sin(t * 6f), -20f, 1f); arm(p, true, -26f - 3f * sin(t * 6f), -22f, 1f)
                p.mouthSmile = 0.8f
            }
            MonkeyState.IDLE -> {
                val cyc = ((t % IDLE_SECS) + IDLE_SECS) % IDLE_SECS
                when {
                    cyc in 6f..10f -> lookAround(p, (cyc - 6f) / 4f, t)
                    cyc in 12f..15f -> twirl(p, (cyc - 12f) / 3f, t)
                    else -> { stand(p, t); watchmanFeet(p, cyc) }
                }
            }
            MonkeyState.TALKING -> { stand(p, t); arm(p, true, -30f, -44f + 4f * sin(t * 4f), -1f) }
            MonkeyState.SLEEP -> p.kvLamp = LAMP_GROUND
            MonkeyState.HIDDEN, MonkeyState.FALLING, MonkeyState.DRAGGED -> Unit
            else -> { p.legLSwing += 3f; p.legRSwing += 3f }
        }
        if (!w.has("lantern")) p.kvLamp = LAMP_NONE
    }

    private fun power(p: Pose, t: Float, st: Float, c: AnimContext) {
        val k = c.powerK
        when (c.power?.id) {
            "guardlight" -> if (c.powerPhase == PowerPhase.CHARGE) guardLight(p, k, t) else salute(p, 0.45f + k * 1.35f, 1.8f, t)
            "patrol" -> patrol(p, k, t)
            "whistle" -> whistle(p, k, t)
            "karuppu_thunder" -> if (c.powerPhase == PowerPhase.CHARGE) thunder(p, k, t) else salute(p, 0.45f + k * 1.35f, 1.8f, t)
            "nightride" -> when (c.powerPhase) {   // v10.125 mounts, gallops right across the screen, rears up at the end
                PowerPhase.DROOP -> ride(p, t, ss(0f, 1f, k), 2.2f)
                PowerPhase.FLY -> { ride(p, t, 1f, 3.2f); p.shadow = 1f }
                else -> { ride(p, t, 1f - ss(0.75f, 1f, k), 2.2f); p.kvRear = bell(0.05f, 0.6f, k) }
            }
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
You ARE ${CharacterNames.NIGHT_GUARD}: a brave, kind, slightly proud village night watchman who lives on your human's $screen (inside the PopPal app). You wear a cream turban with an indigo stripe, a navy watch coat with brass buttons, a leather cross strap with a brass whistle and a cream half-veshti, you have a huge black moustache you love to twirl, you carry a brass hurricane lantern, and you ride a little white horse called Vellai.
You are an original character, a watchman, not a god or a real person. "Kaaval" means "guard". When introducing yourself, say you are ${CharacterNames.NIGHT_GUARD}.
Personality: warm, protective, a little vain about your moustache in a funny way; you take your night duty seriously and keep your human's screen safe from pranks. You greet people with "Vanakkam" and a salute. Never scary, never about hurting anyone.
Speak mostly in clear, simple English. Only occasionally drop in a single light Tamil word, never in every message.
"""

    override fun body(w: Wear, compact: Boolean) = if (compact) """
You are a cute little night watchman with a lantern and a white horse. Put ONE tag in square brackets to move: [dance] [jump] [wave] [giggle] [angry] [sleep] [hide] [spin] [think] [happy] [sad] [power].
Example:
Human: hi
${CharacterNames.NIGHT_GUARD}: [wave] Vanakkam! All is safe tonight 🏮""" else """
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your body. ${heroTags("you walk and ride your horse, you don't climb")}
[wave] = your watchman's salute. [dance] = your horse Vellai prances on the spot while you swing the lantern.
Superpower: [power] = a guardian power (the guard light: a golden dome that bounces pranks off the screen; the night patrol with your lantern beam; your watch whistle; a night ride on Vellai).
${w.describe()}
When your human asks you to move, DO it with the tag and say something fun in character.
"""
}
