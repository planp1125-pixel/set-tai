package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.FlagPlantPower
import com.combo.monkeycompanion.brain.Gag
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.SpaceWalkPower
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.brain.ZeroGPower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.AppuPeek
import com.combo.monkeycompanion.rig.AppuRenderer
import com.combo.monkeycompanion.rig.PeekFace
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.speech.Lines
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * v10.109 Astro Appu (id "astro"): an ORIGINAL chibi kid astronaut (not based on any comic, cartoon or film character).
 * A puffy white space suit with teal pads and an orange chest panel, a round glass bubble helmet with a little antenna
 * light, a backpack with two air nozzles. He has no gravity: he hovers off the floor, drifts and bobs slowly, his legs
 * dangle, and now and then he tumbles head over heels in slow motion. His puffs are soft white air, never fire.
 * Powers: the zero-gravity bubble (signature: a wave of zero gravity spreads over the screen and little space things
 * float up), plant a flag, and a slow space walk. All motion is a pure function of time (no frame-loop Random).
 */
object Appu : Character("astro") {
    override val peek: PeekFace get() = AppuPeek
    override val name: String get() = CharacterNames.ASTRONAUT
    override val noun: String get() = "little astronaut"
    override val tagline: String get() = "Kid astronaut with no gravity. Floats, drifts and tumbles in slow motion. Double-tap: a zero-gravity bubble and everything floats!"
    override val locomotion = setOf(Locomotion.WALK)
    override val wardrobe = listOf(
        WardrobeItem("helmet", "Bubble helmet", defaultOn = true, note = "A round glass helmet with a little antenna light"),
        WardrobeItem("backpack", "Air backpack", defaultOn = true, note = "Two nozzles that puff soft white air"),
        WardrobeItem("patch", "Star patch", defaultOn = true, note = "A round star patch on his chest"),
    )
    override fun newRenderer() = AppuRenderer()
    override val powers: List<Superpower> by lazy { listOf(ZeroGPower, FlagPlantPower, SpaceWalkPower) }
    override val signaturePower: Superpower get() = ZeroGPower
    override val doubleTapTip: String get() = "Double-tap me… zero gravity for everyone! 🧑‍🚀🫧"

    private val HELLO = listOf("Hello from space! I'm Astro Appu 🧑‍🚀👋", "Hiii! *floats over slowly* 🪐", "Vanakkam, Earthling! 🚀")
    private val PAT = listOf("Hehe, careful, I'll drift away! 🫧", "Aww! *does a slow somersault* 🙃")
    private val TICKLE = listOf("Hahaha, I can't hold on to anything! 🤣", "Stop stop, I'm spinning! 😵‍💫")
    private val POKED = listOf("Huh? I was dreaming of the moon 🌙😴", "*yawn* Five more orbits 🪐")
    private val DANCE = listOf("Zero-gravity dance! 🕺🫧", "Look, slow-motion moves! 🙃", "Spin in space! 🌌")
    private val RANDOM = listOf("Up here, my snacks float away 🍪🫧", "Did you know a day on the Moon is about a month long? 🌙",
        "I counted the stars. Lost count at 7 ✨", "Gravity? Never heard of it 😎", "Hold on, I'm upside down again 🙃")
    private val FALL = listOf("Whoaaa, gravity is back?! 😱", "Eek! Wrong planet! 😵")
    private val LAND = listOf("Touchdown! 🚀", "One small hop for Appu 😄👣")
    override val voice: LineVoice by lazy {
        SimpleVoice("little astronaut", mapOf(Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND, Lines.TAIL to TICKLE))
    }

    private fun ss(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
    private fun bell(a: Float, b: Float, x: Float): Float = if (x <= a || x >= b) 0f else sin((x - a) / (b - a) * PI.toFloat())
    private const val TAU = (2 * PI).toFloat()

    /** How high he hovers above the floor at rest (rig units). */
    const val HOVER = 14f

    /** A slow somersault: [k] 0..1 is one whole turn (head over heels), blend-safe as sin / cos. */
    fun flip(p: Pose, k: Float) {
        val a = ss(0f, 1f, k) * TAU; p.flipS = sin(a); p.flipC = cos(a)
    }

    /**
     * Floating at rest: he hovers, bobs slowly, drifts a little side to side, his body tilts lazily, his legs dangle
     * and swing out of step, his arms drift out from his body. [h] = height (rig units above the floor).
     */
    fun float(p: Pose, t: Float, h: Float = HOVER) {
        // one slow drift drives everything: the body leads, the head, arms and legs follow a beat behind (as in water)
        val d = sin(t * 0.43f)
        val bob = sin(t * 0.95f)
        p.bodyY = -h - 4f * bob
        p.bodyX = 5f * d
        p.bodyRot = -5f * cos(t * 0.43f) + 2.5f * sin(t * 0.61f)     // leans into the way he drifts
        p.headRot = 4f * cos(t * 0.43f - 0.9f)                        // the big helmet lags behind
        p.legLSwing = 9f + 6f * sin(t * 0.95f - 1.1f); p.legRSwing = 11f + 6f * sin(t * 0.95f - 1.9f)
        p.legLLift = 5f + 3f * sin(t * 0.95f - 1.5f); p.legRLift = 3f + 3f * sin(t * 0.95f - 2.4f)
        p.armLRaise = 42f + 12f * sin(t * 0.95f - 0.8f); p.armRRaise = 40f + 12f * sin(t * 0.95f - 1.4f)
        p.armLElbow = -26f + 10f * sin(t * 0.95f - 1.6f); p.armRElbow = -26f + 10f * sin(t * 0.95f - 2.2f)
        p.lookX = 2.5f * sin(t * 0.31f); p.lookY = -1f
        p.squashX = 1f; p.squashY = 1f; p.spinX = 1f; p.flipS = 0f; p.flipC = 1f
        p.shadow = 0.55f - 0.15f * sin(t * 1.15f)
        p.mouthSmile = 0.9f
    }

    /** His slow-motion dance: drifting with a full somersault and a lazy twirl every few seconds. */
    const val DANCE_SECS = 8f
    fun spaceDance(p: Pose, st: Float, t: Float) {
        val r = ((st % DANCE_SECS) + DANCE_SECS) % DANCE_SECS
        float(p, t, HOVER - 4f)
        if (r in 1f..4.6f) { flip(p, (r - 1f) / 3.6f); p.bodyX = 0f; p.bodyRot = 0f; p.legLSwing = 6f; p.legRSwing = 6f; p.legLLift += 8f * bell(1f, 4.6f, r); p.legRLift += 8f * bell(1f, 4.6f, r); p.zgPuff = bell(0.9f, 1.4f, r) }
        if (r in 5.2f..7.6f) { val q = (r - 5.2f) / 2.4f; p.spinX = cos(ss(0f, 1f, q) * TAU); p.armLRaise = 100f; p.armRRaise = 100f; p.zgPuff = bell(5.1f, 5.6f, r) }
        p.eyesHappy = if (r in 2f..3.8f) 1f else 0f
        p.mouthOpen = 0.25f; p.mouthSmile = 1f
    }

    /** The zero-gravity bubble (power "zerog", CHARGE [k]): he presses the chest button, the bubble swells, he tumbles slowly. */
    const val ZEROG_SECS = 6.5f
    fun zeroG(p: Pose, k: Float, t: Float) {
        float(p, t, HOVER + 5f * ss(0.1f, 0.3f, k) * (1f - ss(0.88f, 1f, k)))
        if (k < 0.14f) {   // presses the big button on his chest
            p.armRRaise = 18f; p.armRElbow = -112f
            p.lookY = 4f; p.lookX = -1f; p.headRot = 0f
        }
        p.zgBubble = ss(0.1f, 0.24f, k) * (1f - ss(0.88f, 0.98f, k))
        if (k in 0.3f..0.75f) flip(p, (k - 0.3f) / 0.45f)
        if (k in 0.75f..0.88f) { p.armLRaise = 150f; p.armRRaise = 150f }   // arms up: wheee
        p.zgPuff = bell(0.1f, 0.2f, k) + bell(0.86f, 0.96f, k)
        p.eyesHappy = if (k in 0.4f..0.7f) 1f else 0f
        p.mouthOpen = if (k > 0.24f) 0.45f else 0.1f; p.mouthSmile = 1f
        p.eyeOpen = if (k in 0.14f..0.3f) 1.2f else 1f
    }

    /** Plant a flag (power "flagplant", POSE [k]): drifts down, plants it with a puff of dust, a salute, it waves. */
    fun flagPlant(p: Pose, k: Float, t: Float) {
        val down = 1f - ss(0.05f, 0.3f, k)
        float(p, t, 4f + (HOVER - 4f) * maxOf(down, ss(0.75f, 1f, k)))
        p.zgFlag = if (k < 0.32f) 0.5f else 1f
        if (k < 0.32f) {   // holding the flag high in his left hand, then pushing it down
            val q = k / 0.32f
            p.armLRaise = 118f - 80f * ss(0.6f, 1f, q); p.armLElbow = -10f
        } else if (k < 0.7f) {   // the salute
            p.armRRaise = 150f; p.armRElbow = -150f; p.headRot = -6f; p.lookX = -4f
            p.eyesHappy = if (k > 0.45f) 1f else 0f
        }
        p.dvSmoke = bell(0.3f, 0.46f, k)   // moon dust
        p.mouthSmile = 1f; p.mouthOpen = if (k in 0.32f..0.45f) 0.4f else 0f
    }

    /** A slow space walk (power "spacewalk"): long slow strides in the air, a somersault, a wave. */
    fun spaceWalk(p: Pose, k: Float, t: Float) {
        float(p, t, HOVER + 6f)
        val stride = sin(t * 1.6f)
        p.legLSwing = 6f + 22f * stride; p.legRSwing = 6f - 22f * stride
        p.legLLift = 6f + 6f * stride; p.legRLift = 6f - 6f * stride
        p.armLRaise = 30f - 20f * stride; p.armRRaise = 30f + 20f * stride
        p.bodyX = -10f + 20f * ss(0f, 1f, k)
        if (k in 0.35f..0.75f) flip(p, (k - 0.35f) / 0.4f)
        if (k > 0.8f) { p.armRRaise = 160f + 14f * sin(t * 8f); p.armRElbow = -20f }
        p.zgPuff = bell(0.3f, 0.38f, k) + bell(0.74f, 0.8f, k)
        p.mouthSmile = 1f; p.mouthOpen = 0.2f
    }

    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.tailRot = 0f; p.tailSway = 0f; p.earWiggle = 0f; p.surf = 0f; p.skate = 0f
        p.cape = 0f; p.jets = 0f; p.staffGlow = 0f; p.frizz = 0f; p.visor = 0f; p.wand = 0f; p.rabbit = 0f; p.hat = 0f; p.staff = 0f
        p.dvSpell = 0f; p.dvAura = 0f; p.dvSmoke = 0f; p.dvPortal = 0f; p.dvClone = 0f; p.surfSpray = 0f; p.dvFire = 0f; p.hmHatTip = 0f; p.clones = 0f
        p.zgPuff = 0f; p.zgFlag = 0f; p.zgBubble = 0f; p.kbGrip = 0f
        val shut = DevilBlink.closed(t + 2.3f)
        if (shut > 0f && p.eyesHappy < 0.5f) p.eyeOpen = minOf(p.eyeOpen, 1f - shut)
        when (s) {
            MonkeyState.IDLE, MonkeyState.TALKING -> {
                float(p, t)
                val cyc = t % 16f   // now and then a slow somersault, with a little puff to start it
                if (cyc in 11f..14.6f) { flip(p, (cyc - 11f) / 3.6f); p.zgPuff = bell(10.8f, 11.4f, cyc); p.eyesHappy = if (cyc in 12f..13.6f) 1f else 0f }
                if (s == MonkeyState.TALKING) { p.armRRaise = 70f + 14f * sin(t * 4f); p.armRElbow = -40f }
            }
            MonkeyState.WALK -> {   // low-gravity hops: slow, high, floaty
                val ph = (t * 0.9f) % 1f
                p.bodyY = -4f - 20f * sin(ph * PI.toFloat())
                p.legLSwing = 14f * sin(t * 2f); p.legRSwing = -14f * sin(t * 2f)
                p.legLLift = 6f; p.legRLift = 6f
                p.armLRaise = 40f; p.armRRaise = 40f; p.bodyRot = 5f * sin(t * 1.2f)
                p.shadow = 0.7f - 0.3f * sin(ph * PI.toFloat())
            }
            MonkeyState.DANCE -> spaceDance(p, st, t)
            MonkeyState.WAVE -> { float(p, t); p.armRRaise = 150f + 18f * sin(t * 5f); p.armRElbow = -25f; p.eyesHappy = 1f; p.mouthOpen = 0.3f }
            MonkeyState.POWER -> power(p, t, st, c)
            MonkeyState.SLEEP -> { float(p, t, HOVER - 6f); p.bodyRot = -24f + 4f * sin(t * 0.8f); p.headRot = -14f; p.eyesHappy = 0f; p.eyeOpen = 0f; p.armLRaise = 20f; p.armRRaise = 20f }   // asleep, floating on his side
            else -> Unit
        }
    }

    private fun power(p: Pose, t: Float, st: Float, c: AnimContext) {
        val k = c.powerK
        when (c.power?.id) {
            "zerog" -> if (c.powerPhase == PowerPhase.CHARGE) zeroG(p, k, t) else { float(p, t); p.armRRaise = 150f + 18f * sin(t * 5f); p.eyesHappy = 1f }
            "flagplant" -> flagPlant(p, k, t)
            "spacewalk" -> spaceWalk(p, k, t)
            else -> float(p, t)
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
You ARE ${CharacterNames.ASTRONAUT}: a cheerful little kid astronaut who lives on your human's $screen (inside the PopPal app). You wear a puffy white space suit with teal pads, an orange chest panel with buttons, a round glass bubble helmet with a little antenna light, and an air backpack.
You are an original character. When introducing yourself, say you are ${CharacterNames.ASTRONAUT}.
Personality: curious, dreamy, playful and a bit clumsy; you have no gravity, so you float, drift and tumble slowly; you love stars, planets and space facts (keep them true and simple), and floating snacks. Always kind and encouraging.
Speak mostly in clear, simple English. Only occasionally drop in a single light Tamil word, never in every message.
"""

    override fun body(w: Wear, compact: Boolean) = if (compact) """
You are a cute little astronaut who floats. Put ONE tag in square brackets to move: [dance] [jump] [wave] [giggle] [angry] [sleep] [hide] [spin] [think] [happy] [sad] [power].
Example:
Human: hi
${CharacterNames.ASTRONAUT}: [wave] Hello from space! 🧑‍🚀""" else """
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your body. ${heroTags("you float with no gravity, you don't climb")}
[wave] = a slow floating wave. [dance] = your slow-motion zero-gravity dance with a somersault.
Superpower: [power] = a space power (zero-gravity bubble: everything floats up; plant a flag; a slow space walk).
${w.describe()}
When your human asks you to move, DO it with the tag and say something fun in character.
"""
}
