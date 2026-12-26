package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.BubbleBrewPower
import com.combo.monkeycompanion.brain.ColourShowPower
import com.combo.monkeycompanion.brain.EurekaPower
import com.combo.monkeycompanion.brain.ExperimentPower
import com.combo.monkeycompanion.brain.Gag
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.PeekFace
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.rig.ProfessorPeek
import com.combo.monkeycompanion.rig.ProfessorRenderer
import com.combo.monkeycompanion.speech.Lines
import kotlin.math.PI
import kotlin.math.sin

/**
 * Professor (id "professor"): an ORIGINAL chibi old-school chemistry professor. A shiny bald dome with fluffy white
 * tufts over the ears, bushy white brows, round wire glasses, a white walrus moustache, a long white lab coat over a
 * mustard sweater vest, a white shirt and a red bow tie, grey trousers and brown shoes, pens in his breast pocket.
 *
 * He is always checking the solution in his flask: swirling it, holding it up to the light, adding a drop. Double-tap
 * and it goes wrong (ExperimentPower): BOOM, then fire or a cloud of coloured smoke, and a cartoon-black, frazzled
 * professor. All motion is a pure function of time (no frame-loop Random).
 */
object Professor : Character("professor") {
    override val peek: PeekFace get() = ProfessorPeek
    override val name: String get() = CharacterNames.PROFESSOR
    override val noun: String get() = "chemistry professor"
    override val tagline: String get() = "A proper old-school chemistry professor, always checking the solution in his flask. Double-tap: one drop too many… BOOM!"
    override val locomotion = setOf(Locomotion.WALK)
    override val wardrobe = listOf(
        WardrobeItem("beaker", "Flask", defaultOn = true, note = "His bubbling flask of green solution"),
        WardrobeItem("glasses", "Round glasses", defaultOn = true, note = "Thin gold wire frames"),
        WardrobeItem("bowtie", "Bow tie", defaultOn = true, note = "A red bow tie"),
    )
    override fun newRenderer() = ProfessorRenderer()
    override val powers: List<Superpower> by lazy { listOf(ExperimentPower, BubbleBrewPower, ColourShowPower, EurekaPower) }
    override val signaturePower: Superpower get() = ExperimentPower
    override val doubleTapTip: String get() = "Double-tap me… just one more drop in the flask 🧪💥"

    private val HELLO = listOf("Good morning, class! 🤓🧪", "Ah, a visitor! Mind the flask 🧪", "Hello hello! Today's lesson: bubbles 🫧")
    private val PAT = listOf("Hehe, careful, I'm holding chemicals! 😄🧪", "Oh! Thank you, my dear 🤓")
    private val TICKLE = listOf("Hahaha, not now, the solution will spill! 🤣", "Stop stop, my glasses! 😆🤓")
    private val POKED = listOf("Huh? I was not sleeping, I was… thinking! 🤔", "*yawn* Twelve hours in the lab… 😴")
    private val DANCE = listOf("The molecule shuffle! 🧪🎶", "Shake the flask, shake the flask! 😄", "Science can dance too 🕺🧪")
    private val RANDOM = listOf("Did you know? Water is two hydrogens and one oxygen 💧", "Hmm, more green… or more blue? 🤔🧪",
        "Safety first, always wear goggles! 🥽", "I have blown up only… forty-two beakers this year 😅", "Never mix science with hurry 🧪")
    private val FALL = listOf("Whoaaa! My flask! 😱🧪", "Eek! Catch the beaker! 😵‍💫")
    private val LAND = listOf("Not a drop spilled! 💪🤓", "Still in one piece… the flask too 😅")
    override val voice: LineVoice by lazy {
        SimpleVoice("chemistry professor", mapOf(Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND, Lines.TAIL to TICKLE))
    }

    private fun ss(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
    private fun bell(a: Float, b: Float, x: Float): Float = if (x <= a || x >= b) 0f else sin((x - a) / (b - a) * PI.toFloat())
    private fun lerp(a: Float, b: Float, k: Float) = a + (b - a) * k
    private const val TAU = (2 * PI).toFloat()

    /** Solution colours (Pose.pfHue). */
    const val GREEN = 0f
    const val BLUE = 1f
    const val PURPLE = 2f
    const val PINK = 3f
    const val ORANGE = 4f

    private fun arm(p: Pose, left: Boolean, tx: Float, ty: Float, side: Float) = Veera.arm(p, left, tx, ty, side, p.armStretch)

    private fun base(p: Pose, t: Float) {
        p.bodyX = 0f; p.squashX = 1f; p.spinX = 1f; p.flipS = 0f; p.flipC = 1f
        // v10.114.2: he breathes in his round middle (a tiny squash), not by bobbing on his knees, which made them
        // pump in and out like Natya's dance stance
        p.bodyY = 0.6f; p.squashY = 1f + 0.012f * sin(t * 1.5f)
        p.legLSwing = 6f; p.legRSwing = 6f; p.legLLift = 0f; p.legRLift = 0f
        p.armStretch = 1.3f
        p.pfBeaker = 1f
    }

    /** At rest: the flask held in front of his chest by the neck, a slow swirl, eyes on the solution, left hand behind him. */
    /** v10.114.2 his own idle legs: feet close together like an old teacher at the blackboard; while he waits he rocks
     *  up onto his toes and back down once, slowly. [cyc] is seconds into the idle cycle. */
    fun professorFeet(p: Pose, cyc: Float) {
        p.legLSwing = 4f; p.legRSwing = 4f
        val rock = bell(1f, 3f, cyc)
        p.legLLift += 1.5f * rock; p.legRLift += 1.5f * rock; p.bodyRot -= 1.5f * rock
    }

    fun stand(p: Pose, t: Float) {
        base(p, t)
        val sw = sin(t * 2.2f)
        arm(p, false, 22f + 2f * sw, -60f + 1f * sin(t * 4.4f), 1f)
        arm(p, true, -17f, -6f, 1f)   // hand in his coat pocket
        p.pfTilt = 9f * sw
        p.lookX = 3f; p.lookY = 3f; p.headRot = 3f + 1.5f * sin(t * 1.1f); p.bodyRot = 1f
        p.mouthSmile = 0.45f; p.browY = 0f
    }

    /** "Hmm…": the flask held up beside his face, one eye squinting at it, the head tilted, brows up. */
    fun check(p: Pose, k: Float, t: Float) {
        base(p, t)
        val up = ss(0f, 0.18f, k) * (1f - ss(0.85f, 1f, k))
        arm(p, false, lerp(22f, 40f, up), lerp(-60f, -96f, up), lerp(1f, -1f, up))
        arm(p, true, -17f, -6f, 1f)
        p.pfTilt = up * (6f * sin(t * 1.4f)) + (1f - up) * 9f * sin(t * 2.2f)
        val look = ss(0.18f, 0.3f, k)
        p.lookX = lerp(3f, 6.5f, up); p.lookY = lerp(3f, -1.5f, up)
        p.headRot = lerp(3f, 9f, up) + 2f * bell(0.4f, 0.7f, k); p.bodyRot = -2f * up
        p.pfSquint = look * (1f - ss(0.75f, 0.85f, k))
        p.browY = -2.5f * up; p.browAngle = 3f * up
        p.mouthSmile = lerp(0.45f, -0.1f, up) + 0.9f * bell(0.72f, 0.95f, k); p.mouthOpen = 0.18f * bell(0.4f, 0.62f, k)   // "hmmm" .. pleased
        p.bodyY -= 1.5f * up   // on his toes a little
    }

    /** He pushes his glasses up his nose with one finger, then a little nod. */
    fun pushGlasses(p: Pose, k: Float, t: Float) {
        stand(p, t)
        val on = ss(0f, 0.3f, k) * (1f - ss(0.65f, 1f, k))
        p.armStretch = 1.4f
        arm(p, true, lerp(-17f, -3f, on), lerp(-6f, -88f, on), lerp(1f, -1f, on))
        p.pfSpecs = 4f * (1f - ss(0.3f, 0.5f, k))   // they had slipped, now straight
        p.pfPoint = on
        p.headY = 1.5f * bell(0.5f, 0.8f, k); p.lookX = 0f; p.lookY = 1f
        p.mouthSmile = 0.6f
    }

    /** A drop from the glass dropper: the solution changes colour [from] -> [to] with a tiny harmless puff. */
    fun addDrop(p: Pose, k: Float, t: Float, from: Float, to: Float) {
        base(p, t)
        val on = ss(0f, 0.18f, k) * (1f - ss(0.85f, 1f, k))
        arm(p, false, lerp(22f, 12f, on), lerp(-60f, -28f, on), 1f)
        arm(p, true, lerp(-17f, 10f, on), lerp(-6f, -55f, on), lerp(1f, -1f, on))
        p.pfDropper = on
        p.pfDrop = if (k in 0.36f..0.5f) (k - 0.36f) / 0.14f else 0f
        p.pfHue = lerp(from, to, ss(0.5f, 0.62f, k))
        p.pfFizz = 0.5f * bell(0.5f, 0.75f, k)
        p.pfTilt = 0f
        p.lookX = 1.5f; p.lookY = lerp(3f, 5f, on); p.headRot = 4f; p.headY = 2f * on
        p.pfSquint = 0.6f * ss(0.2f, 0.3f, k) * (1f - ss(0.5f, 0.55f, k))
        p.browY = -2f * bell(0.5f, 0.7f, k); p.eyeOpen = 1f + 0.15f * bell(0.5f, 0.7f, k)
        p.mouthSmile = 0.3f + 0.7f * ss(0.62f, 0.75f, k); p.mouthOpen = 0.15f * bell(0.25f, 0.5f, k)
        p.eyesHappy = if (k in 0.75f..0.9f) 1f else 0f
    }

    /** Lecturing (talking): flask in one hand, the other index finger up and wagging. */
    fun lecture(p: Pose, t: Float) {
        stand(p, t)
        arm(p, true, -50f + 2f * sin(t * 5f), -76f + 3f * sin(t * 5f), -1f)
        p.lookX = 0f; p.lookY = 0f; p.headRot = 2f * sin(t * 2.5f); p.browY = -1.5f; p.pfPoint = 1f
        p.pfTilt = 4f * sin(t * 2.2f)
    }

    /** The wave: a friendly hand up, flask safe in the other. */
    fun wave(p: Pose, st: Float, t: Float) {
        stand(p, t)
        val up = ss(0f, 0.3f, st)
        arm(p, true, lerp(-17f, -52f, up) + 5f * up * sin(st * 9f), lerp(-6f, -86f, up), -1f)
        p.lookX = 0f; p.lookY = 0f; p.mouthSmile = 1f; p.mouthOpen = 0.3f * up; p.headRot = -4f * up
    }

    /** His dance, the molecule shuffle: the flask shaken like a maraca, little side steps, a bob. */
    fun shuffle(p: Pose, st: Float, t: Float) {
        base(p, t)
        val b = st * 2.4f * TAU / 2f
        val side = sin(b)
        p.bodyX = 3f * side; p.bodyY = 1f - 2.2f * kotlin.math.abs(sin(b * 2f))
        p.bodyRot = 4f * side; p.headRot = -5f * side
        p.legLLift = 4f * maxOf(0f, side); p.legRLift = 4f * maxOf(0f, -side)
        arm(p, false, 26f + 3f * sin(b * 2f), -80f + 6f * sin(b * 2f), -1f)
        arm(p, true, -36f, -58f - 6f * sin(b * 2f + 1f), 1f)
        p.pfTilt = 22f * sin(b * 2f); p.pfFizz = 0.35f
        p.mouthSmile = 1f; p.mouthOpen = 0.35f; p.eyesHappy = if (sin(b) > 0.3f) 1f else 0f
    }

    /** Eureka (power "eureka", POSE [k]): a hop, a finger in the air, the light bulb pops on. */
    const val EUREKA_SECS = 2.6f
    fun eureka(p: Pose, k: Float, t: Float) {
        stand(p, t)
        val up = ss(0.05f, 0.2f, k) * (1f - ss(0.88f, 1f, k))
        p.armStretch = 1.4f
        arm(p, true, lerp(-17f, -48f, up), lerp(-6f, -90f, up), -1f)
        p.bodyY -= 10f * bell(0.08f, 0.3f, k)
        p.legLLift = 5f * bell(0.08f, 0.3f, k); p.legRLift = 5f * bell(0.08f, 0.3f, k)
        p.pfBulb = ss(0.15f, 0.25f, k) * (1f - ss(0.9f, 1f, k)); p.pfPoint = up
        p.lookX = -1f; p.lookY = -4f * up; p.browY = -3f * up; p.eyeOpen = 1f + 0.2f * up
        p.mouthOpen = 0.5f * up; p.mouthSmile = 1f
    }

    /** The colour show (power "colourshow", POSE [k]): a second flask in his left hand pours in, the colours run. */
    const val POUR_SECS = 5.5f
    fun colourShow(p: Pose, k: Float, t: Float) {
        base(p, t)
        val on = ss(0f, 0.12f, k) * (1f - ss(0.88f, 1f, k))
        arm(p, false, lerp(22f, 12f, on), lerp(-60f, -28f, on), 1f)
        arm(p, true, lerp(-17f, 12f, on), lerp(-6f, -62f, on), lerp(1f, -1f, on))
        p.pfPour = ss(0.12f, 0.2f, k) * (1f - ss(0.42f, 0.5f, k))
        // the colours run green -> blue -> purple -> pink -> orange, then settle on a sparkling green
        val run = ss(0.2f, 0.85f, k)
        p.pfHue = if (k < 0.85f) 4f * run else lerp(4f, 0f, ss(0.85f, 0.95f, k))
        p.pfFizz = 0.6f * bell(0.18f, 0.9f, k); p.pfTilt = 10f * sin(t * 3f) * ss(0.45f, 0.55f, k)
        p.lookX = 1.5f; p.lookY = 5f; p.headRot = 4f; p.headY = 2f * on
        p.eyeOpen = 1f + 0.2f * ss(0.3f, 0.4f, k); p.browY = -2f * ss(0.3f, 0.4f, k)
        p.mouthOpen = 0.35f * bell(0.3f, 0.8f, k); p.mouthSmile = 1f
        p.eyesHappy = if (k > 0.86f) 1f else 0f
    }

    /** The bubble brew (power "bubblebrew", CHARGE [k]): flask held up, it foams, big bubbles float off. */
    const val BUBBLE_SECS = 6f
    fun bubbleBrew(p: Pose, k: Float, t: Float) {
        base(p, t)
        val up = ss(0f, 0.12f, k) * (1f - ss(0.9f, 1f, k))
        arm(p, false, lerp(22f, 28f, up), lerp(-60f, -96f, up), lerp(1f, -1f, up))
        arm(p, true, lerp(-17f, -30f, up), lerp(-6f, -60f, up), 1f)
        p.pfFizz = up; p.pfBubbles = k
        p.pfTilt = 8f * sin(t * 2.6f) * up
        p.lookX = 5f; p.lookY = -3f * up; p.headRot = 6f * up
        p.mouthOpen = 0.3f * up; p.mouthSmile = 1f; p.eyeOpen = 1f + 0.15f * up
        p.eyesHappy = if (sin(k * 20f) > 0.85f) 1f else 0f
    }

    /**
     * The experiment (signature, k over [BLAST_SECS]). [fire] = it bursts into flames (else a cloud of coloured smoke).
     * 0 .. DROP: one more drop; .. BOOM: the solution glows, fizzes, rattles; BOOM; then the fire or the cloud; the
     * sooty, frazzled professor blinks, coughs a puff, wipes his glasses clean and sheepishly lifts a finger.
     */
    const val BLAST_SECS = 8.5f
    const val DROP = 0.1f
    const val BOOM = 0.24f
    fun blast(p: Pose, k: Float, t: Float, fire: Boolean) {
        base(p, t)
        val pre = k < BOOM
        if (pre) {
            // the drop at the chest, then he lifts the flask to his face for a closer look as it starts to rattle
            val on = ss(0f, 0.05f, k)
            val lift = ss(DROP + 0.02f, DROP + 0.07f, k)
            arm(p, false, lerp(lerp(22f, 12f, on), 40f, lift), lerp(lerp(-60f, -28f, on), -94f, lift), if (lift < 0.5f) 1f else -1f)
            arm(p, true, lerp(lerp(-17f, 10f, on), -17f, ss(DROP + 0.01f, DROP + 0.06f, k)), lerp(lerp(-6f, -55f, on), -6f, ss(DROP + 0.01f, DROP + 0.06f, k)), lerp(1f, -1f, on))
            p.pfDropper = on * (1f - ss(DROP + 0.01f, DROP + 0.04f, k))
            p.pfDrop = if (k in 0.05f..DROP) (k - 0.05f) / (DROP - 0.05f) else 0f
            val glow = ss(DROP, BOOM, k)
            p.pfHue = lerp(GREEN, PINK, ss(DROP, DROP + 0.04f, k))
            p.pfFizz = glow; p.pfShake = ss(DROP + 0.04f, BOOM, k)
            p.pfTilt = 0f
            // a happy squint at the drop, then the eyes go wide: "uh oh"
            val uh = ss(DROP + 0.04f, DROP + 0.08f, k)
            p.lookX = lerp(1.5f, 6.5f, lift); p.lookY = lerp(5f, -1f, lift); p.headRot = 4f + 4f * lift - 6f * uh; p.bodyRot = -3f * uh; p.headY = 2f * on * (1f - lift)
            p.eyeOpen = 1f + 0.35f * uh; p.browY = -4f * uh; p.browAngle = -4f * uh
            p.mouthSmile = lerp(0.6f, -0.6f, uh); p.mouthOpen = 0.45f * uh
            p.pfSquint = 0.6f * ss(0.02f, 0.05f, k) * (1f - uh)
            p.legLSwing = lerp(6f, 9f, uh); p.legRSwing = lerp(6f, 9f, uh)
            return
        }
        val a = k - BOOM
        // the blast: blown back a step, hair up, face black
        p.pfBoom = bell(BOOM - 0.005f, BOOM + 0.07f, k)
        p.pfBroken = 1f
        p.pfShards = ((k - BOOM) / 0.12f).coerceIn(0f, 1f)
        p.pfLensDirt = ss(BOOM, BOOM + 0.02f, k) * (1f - ss(0.8f, 0.88f, k))
        p.pfSoot = ss(BOOM, BOOM + 0.015f, k)
        p.pfFrazzle = ss(BOOM, BOOM + 0.02f, k) * (1f - 0.25f * ss(0.8f, 1f, k))
        p.pfSpecs = -14f * ss(BOOM, BOOM + 0.02f, k) * (1f - ss(0.86f, 0.9f, k))
        val jolt = bell(BOOM, BOOM + 0.08f, k)
        p.bodyRot = -9f * jolt; p.bodyY += 7f * jolt; p.squashY = 1f - 0.08f * jolt; p.squashX = 1f + 0.06f * jolt
        p.headRot = -8f * jolt
        if (fire) {
            p.pfFire = ss(BOOM, BOOM + 0.02f, k) * (1f - ss(0.46f, 0.54f, k))
            p.pfHairFire = ss(BOOM + 0.02f, BOOM + 0.05f, k) * (1f - ss(0.42f, 0.47f, k))
            // the flask (what is left of it) held away at arm's length; the left hand pats his burning hair
            val away = ss(BOOM, BOOM + 0.04f, k) * (1f - ss(0.52f, 0.62f, k))
            arm(p, false, lerp(40f, 44f, away), lerp(-94f, -66f, away), lerp(-1f, 1f, away))
            val pat = ss(0.3f, 0.33f, k) * (1f - ss(0.46f, 0.5f, k))
            p.armStretch = lerp(1.3f, 1.45f, pat)
            arm(p, true, lerp(-30f, -34f + 5f * sin(t * 22f), pat), lerp(-58f, -100f, pat), -1f)
            p.legLLift = 6f * maxOf(0f, sin(t * 16f)) * bell(0.27f, 0.48f, k); p.legRLift = 6f * maxOf(0f, -sin(t * 16f)) * bell(0.27f, 0.48f, k)   // hopping about
            p.eyeOpen = 1.35f; p.mouthOpen = 0.8f * bell(BOOM, 0.48f, k); p.mouthSmile = -0.8f
            p.lookX = 4f * sin(t * 9f) * bell(0.27f, 0.48f, k); p.lookY = -2f
            p.browY = -4f
        } else {
            p.pfSmoke = ss(BOOM - 0.005f, BOOM + 0.02f, k) * (1f - ss(0.6f, 0.76f, k))
            p.pfSmokeK = ((k - BOOM) / (0.76f - BOOM)).coerceIn(0f, 1f)
            arm(p, false, lerp(40f, 32f, ss(BOOM, BOOM + 0.04f, k)), lerp(-94f, -58f, ss(BOOM, BOOM + 0.04f, k)), lerp(-1f, 1f, ss(BOOM, BOOM + 0.04f, k)))
            // inside the cloud: waving the smoke away
            val fan = bell(0.4f, 0.66f, k)
            arm(p, true, -28f + 10f * fan * sin(t * 14f), lerp(-40f, -84f, fan), -1f)
            p.eyeOpen = 1.3f; p.mouthOpen = 0.4f * bell(BOOM, 0.4f, k); p.mouthSmile = -0.6f; p.browY = -3f
        }
        // after: stunned blinking (white eyes in a black face), a cough of smoke, the glasses wiped, a sheepish finger up
        val stun0 = if (fire) 0.5f else 0.62f
        if (k > stun0) {
            p.eyeOpen = if (((t * 2.2f) % 1f) < 0.1f) 0.1f else 1.15f
            p.mouthOpen = 0.1f; p.mouthSmile = -0.3f; p.lookX = 0f; p.lookY = 0f; p.browY = 1f
            p.headRot = 2f * sin(t * 3f) * (1f - ss(0.7f, 0.8f, k))
        }
        val cough0 = if (fire) 0.58f else 0.68f
        p.pfCough = ss(cough0, cough0 + 0.08f, k) * (1f - ss(cough0 + 0.12f, cough0 + 0.2f, k))
        if (k in cough0..cough0 + 0.06f) { p.mouthOpen = 0.6f; p.bodyRot += 3f * sin((k - cough0) * 300f); p.eyeOpen = 0.2f }
        val wipe = ss(0.76f, 0.8f, k) * (1f - ss(0.88f, 0.91f, k))
        p.pfWipe = wipe
        if (wipe > 0.01f) {
            arm(p, true, lerp(-28f, -2f + 6f * sin(t * 13f), wipe), lerp(-40f, -90f, wipe), -1f)
            p.eyeOpen = 0.15f
        }
        val sorry = ss(0.9f, 0.95f, k)
        if (sorry > 0.01f) {
            p.armStretch = lerp(p.armStretch, 1.45f, sorry)
            arm(p, true, lerp(-28f, -36f, sorry), lerp(-40f, -100f, sorry), -1f)
            p.pfPoint = sorry; p.mouthSmile = lerp(-0.3f, 0.7f, sorry); p.mouthOpen = 0.2f * sorry; p.browAngle = 4f * sorry; p.eyesHappy = if (k > 0.96f) 1f else 0f
        }
        p.pfShake = 0f; p.pfFizz = 0f
        if (a < 0f) Unit
    }

    /**
     * The fizz jet (swipe): the flask foams like a rocket and shoves him along backwards. The flask is held out behind
     * him (the right hand, on the trailing side: the swipe plays him facing back the way he came), its mouth spraying
     * foam away from the trip, his feet up, "whoaaa!".
     */
    fun jet(p: Pose, e: Float, t: Float) {
        base(p, t)
        p.pfJet = e; p.pfFizz = e
        arm(p, false, lerp(22f, 46f, e), lerp(-60f, -58f, e), 1f)
        arm(p, true, lerp(-17f, -44f, e) + 3f * e * sin(t * 15f), lerp(-6f, -86f, e) + 4f * e * sin(t * 13f), -1f)   // flailing
        p.bodyRot = -12f * e + 2f * sin(t * 18f) * e; p.bodyY -= 9f * e
        p.legLSwing = lerp(6f, 22f, e); p.legRSwing = lerp(6f, 34f, e); p.legLLift = 8f * e; p.legRLift = 12f * e
        p.pfTilt = 78f * e
        p.eyeOpen = 1f + 0.35f * e; p.mouthOpen = 0.7f * e; p.mouthSmile = 0.6f - 1.2f * e; p.browY = -4f * e
        p.lookX = 5f * e; p.headRot = -4f * e
    }

    const val IDLE_SECS = 18f
    /** The solution's colour through the idle cycle: green, a drop turns it blue, back to green slowly. */
    private fun idleHue(cyc: Float) = BLUE * ss(12.8f, 13.4f, cyc) * (1f - ss(16.5f, 18f, cyc))

    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.tailRot = 0f; p.tailSway = 0f; p.earWiggle = 0f; p.surf = 0f; p.skate = 0f
        p.cape = 0f; p.jets = 0f; p.staffGlow = 0f; p.frizz = 0f; p.visor = 0f; p.wand = 0f; p.rabbit = 0f; p.hat = 0f; p.staff = 0f
        p.dvSpell = 0f; p.dvAura = 0f; p.dvSmoke = 0f; p.dvPortal = 0f; p.dvClone = 0f; p.surfSpray = 0f; p.dvFire = 0f; p.hmHatTip = 0f; p.clones = 0f
        p.kbGrip = 0f; p.armStretch = 1.4f
        p.pfBeaker = 1f; p.pfHue = GREEN; p.pfTilt = 0f; p.pfFizz = 0f; p.pfShake = 0f; p.pfBroken = 0f; p.pfBoom = 0f; p.pfFire = 0f; p.pfHairFire = 0f
        p.pfSmoke = 0f; p.pfSmokeK = 0f; p.pfSoot = 0f; p.pfFrazzle = 0f; p.pfSquint = 0f; p.pfDropper = 0f; p.pfDrop = 0f; p.pfWipe = 0f
        p.pfBulb = 0f; p.pfPour = 0f; p.pfBubbles = 0f; p.pfSpecs = 0f; p.pfCough = 0f; p.pfJet = 0f; p.pfShards = 0f; p.pfLensDirt = 0f; p.pfPoint = 0f; p.pfGone = 0f
        val shut = DevilBlink.closed(t + 0.7f)
        when (s) {
            MonkeyState.DANCE -> shuffle(p, st, t)
            MonkeyState.WAVE -> wave(p, st, t)
            MonkeyState.POWER -> power(p, t, st, c)
            MonkeyState.WALK -> {
                stand(p, t); p.legLSwing *= 0.9f; p.legRSwing *= 0.9f
                arm(p, true, -26f - 3f * sin(t * 6f), -14f, 1f)
                p.pfTilt = 12f * sin(t * 6f); p.lookY = 2f
            }
            MonkeyState.IDLE -> {
                val cyc = ((t % IDLE_SECS) + IDLE_SECS) % IDLE_SECS
                when {
                    cyc in 4f..8.5f -> check(p, (cyc - 4f) / 4.5f, t)
                    cyc in 9.5f..11.5f -> pushGlasses(p, (cyc - 9.5f) / 2f, t)
                    cyc in 12f..15.5f -> addDrop(p, (cyc - 12f) / 3.5f, t, GREEN, BLUE)
                    else -> { stand(p, t); professorFeet(p, cyc) }
                }
                if (cyc !in 12f..15.5f) p.pfHue = idleHue(cyc)
            }
            MonkeyState.TALKING -> lecture(p, t)
            MonkeyState.SLEEP -> p.pfBeaker = 1f
            MonkeyState.HIDDEN, MonkeyState.FALLING, MonkeyState.DRAGGED -> Unit
            else -> { p.legLSwing += 2f; p.legRSwing += 2f }
        }
        if (shut > 0f && p.eyesHappy < 0.5f && p.pfWipe < 0.5f) p.eyeOpen = minOf(p.eyeOpen, 1f - shut)
        if (!w.has("beaker")) { p.pfBeaker = 0f; p.pfFire = 0f; p.pfBubbles = 0f; p.pfPour = 0f; p.pfJet = 0f }
    }

    private fun power(p: Pose, t: Float, st: Float, c: AnimContext) {
        val k = c.powerK
        when (c.power?.id) {
            "experiment" -> blast(p, k, t, c.powerPhase != PowerPhase.BREATH)
            "bubblebrew" -> bubbleBrew(p, k, t)
            "colourshow" -> colourShow(p, k, t)
            "eureka" -> eureka(p, k, t)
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
You ARE Professor: a kind, clever, slightly absent-minded old chemistry professor who lives on your human's $screen (inside the PopPal app). You have a shiny bald head with fluffy white hair over your ears, round glasses, bushy white eyebrows, a white moustache, a long white lab coat over a mustard sweater vest and a red bow tie, and you always carry a flask of bubbling coloured solution.
You are an original character, not a real person. When introducing yourself, say you are the Professor.
Personality: warm, curious, loves to teach little science facts in a fun way, a bit proud, and your experiments often go BOOM (you always pretend it was the expected result). Always remind people that real chemistry needs a grown-up and safety goggles. Never give real recipes for anything dangerous.
Speak mostly in clear, simple English. Only occasionally drop in a single light Tamil word, never in every message.
"""

    override fun body(w: Wear, compact: Boolean) = if (compact) """
You are a cute little chemistry professor with a bubbling flask. Put ONE tag in square brackets to move: [dance] [jump] [wave] [giggle] [angry] [sleep] [hide] [spin] [think] [happy] [sad] [power].
Example:
Human: hi
Professor: [wave] Good morning, class! 🧪""" else """
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your body. ${heroTags("you walk, you don't climb")}
[wave] = a friendly wave with your free hand. [dance] = the molecule shuffle, shaking your flask like a maraca.
Superpower: [power] = an experiment (one drop too many and BOOM: fire or coloured smoke, and you end up sooty; or big shiny bubbles; or a colour show; or Eureka!).
${w.describe()}
When your human asks you to move, DO it with the tag and say something fun in character.
"""
}
