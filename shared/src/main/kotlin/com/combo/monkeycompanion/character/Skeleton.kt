package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.BoneDancePower
import com.combo.monkeycompanion.brain.FallApartPower
import com.combo.monkeycompanion.brain.HeadTossPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.PeekFace
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.rig.SkeletonPeek
import com.combo.monkeycompanion.rig.SkeletonRenderer
import com.combo.monkeycompanion.speech.Lines
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private fun ssK(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
private fun plateauK(a: Float, b: Float, x: Float, edge: Float = 0.15f): Float { val w = (b - a) * edge; return ssK(a, a + w, x) * (1f - ssK(b - w, b, x)) }

/**
 * v10.103 Skully (id "skeleton"): an ORIGINAL cute, silly skeleton (a Halloween toy, never scary) with a red
 * bow tie. Walks with a wobbly clack. Fixed powers: bone rattle dance (main, full screen), fall apart, head toss.
 * Time-based animation, no RNG.
 */
object Skully : Character("skeleton") {
    override val peek: PeekFace get() = SkeletonPeek
    override val name: String get() = CharacterNames.SKELETON
    override val noun: String get() = "little skeleton"
    override val tagline: String get() = "Cute, silly skeleton whose bones keep falling off. Double-tap: bone rattle dance party!"
    override val locomotion = setOf(Locomotion.WALK)
    override val wardrobe = listOf(WardrobeItem("bowtie", "Bow tie & bone clip", defaultOn = true, note = "A smart red bow tie and a little bone clip on his head"))
    override fun newRenderer() = SkeletonRenderer()
    override val powers: List<Superpower> by lazy { listOf(BoneDancePower, FallApartPower, HeadTossPower) }
    override val signaturePower: Superpower get() = BoneDancePower
    override val doubleTapTip: String get() = "Double-tap me: bone rattle dance party! 💀🎶"

    private val HELLO = listOf("Hi hi! Skully here 💀👋", "Hello! Don't worry, I'm the friendly kind 😄", "Clack clack! Hiii! 🦴")
    private val PAT = listOf("Aww! That tickles my skull 😊", "Careful, my head comes off! 💀")
    private val TICKLE = listOf("Hahaha! I have no skin and it STILL tickles! 🤣", "Stop! My ribs! Haha! 😂🦴")
    private val POKED = listOf("Hmm? I was having a bone-ifying dream 😴", "*yawn* Skeletons need sleep too… somehow 💤")
    private val DANCE = listOf("Shake your bones! 💃💀", "Clack clack clack! 🎶", "Rattle dance! 🦴")
    private val RANDOM = listOf("I'd give you a hug but my arm keeps falling off 😅", "Why didn't I go to the party? No body to go with 💀",
        "I drink milk. Strong bones! 🥛", "I'm not scary, I'm just very thin 😄", "Knock knock. Who's there? Bone. Bone who? Bone-jour! 🦴")
    private val FALL = listOf("Aiyyo! My bones! 💀💥", "Whoaa! Here goes my femur! 😱")
    private val LAND = listOf("Clatter! …still together! 💀", "Landed! Counting bones… 206! 🦴")
    override val voice: LineVoice by lazy {
        SimpleVoice("little skeleton", mapOf(Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND, Lines.TAIL to TICKLE))
    }

    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.earWiggle = 0f; p.tailRot = 0f; p.tailSway = 0f; p.surf = 0f; p.visor = 0f; p.wand = 0f; p.hat = 0f
        p.dvAura = 0f; p.dvSpell = 0f; p.dvClone = 0f; p.dvSmoke = 0f; p.surfSpray = 0f; p.dvPortal = 0f; p.dvFire = 0f; p.bananas = 0f
        p.staff = 0f; p.staffGlow = 0f; p.frizz = 0f
        if (p.anger > 0f) { p.browAngle = maxOf(p.browAngle, 16f * p.anger); p.anger = 0f }
        when (s) {
            MonkeyState.WALK -> { p.headRot += 4f * sin(t * 9f); p.bodyRot += 2f * sin(t * 9f) }   // wobbly clack
            MonkeyState.DANCE -> { p.dvClone = 0.7f; p.headRot += 10f * sin(t * 7f); p.bodyRot += 6f * sin(t * 7f) }
            MonkeyState.POWER -> power(p, t, c)
            else -> Unit
        }
    }

    private fun power(p: Pose, t: Float, c: AnimContext) {
        val k = c.powerK
        when (c.power?.id) {
            "bone_dance" -> if (c.powerPhase == PowerPhase.CHARGE) {
                val e = plateauK(0f, 1f, k, 0.06f)
                val beat = sin(t * 9f)
                p.armLRaise = 100f + 60f * beat * e; p.armRRaise = 100f - 60f * beat * e
                p.armLElbow = -40f * abs(beat) * e; p.armRElbow = -40f * abs(sin(t * 9f + 1f)) * e
                p.legLSwing += 22f * beat * e; p.legRSwing += -22f * beat * e
                p.bodyRot += 10f * sin(t * 4.5f) * e; p.bodyY += -5f * abs(beat) * e
                p.headRot += 18f * sin(t * 9f + 0.6f) * e; p.headY += -3f * abs(beat) * e   // the skull bobs a beat late
                p.dvClone = e; p.dvAura = 0.5f * e
                p.eyesHappy = 1f; p.mouthSmile = 1f; p.mouthOpen = 0.3f * abs(beat)
            } else {
                p.armLRaise = 140f; p.armRRaise = 140f; p.eyesHappy = 1f; p.mouthSmile = 1f
            }
            "fall_apart" -> {
                val wob = plateauK(0f, 0.16f, k, 0.3f)
                p.bodyRot += 8f * sin(t * 30f) * wob
                val apart = ssK(0.12f, 0.22f, k) * (1f - ssK(0.58f, 0.76f, k))
                p.dvPortal = apart
                p.headY += 64f * apart; p.headRot += (-80f + 12f * sin(t * 14f) * ssK(0.3f, 0.4f, k)) * apart
                p.eyeOpen = 1.3f; p.mouthOpen = 0.6f * plateauK(0.08f, 0.3f, k)
                // back together, but the skull is upside down for a moment, then he twists it right
                val oops = plateauK(0.74f, 0.92f, k, 0.15f)
                p.headRot += 180f * oops
                if (k > 0.92f) { p.eyesHappy = 1f; p.mouthSmile = 1f; p.armRRaise = 140f }
            }
            "head_toss" -> {
                val grab = plateauK(0f, 0.2f, k, 0.4f)
                val q = ((k - 0.15f) / 0.42f).coerceIn(0f, 1f)
                val air = if (k in 0.15f..0.57f) sin(q * PI.toFloat()) else 0f
                p.headY += -66f * air; p.headRot += 720f * q * (if (k < 0.57f) 1f else 0f)
                p.armLRaise = 150f * maxOf(grab, ssK(0.4f, 0.55f, k) * (1f - ssK(0.62f, 0.7f, k)))
                p.armRRaise = p.armLRaise
                p.lookY = -4f * air
                val back = plateauK(0.57f, 0.86f, k, 0.08f)
                p.dvSpell = if (back > 0.5f) 1f else 0f
                p.bodyRot += 6f * sin(t * 8f) * back   // stumbles, can't see
                p.headRot += 360f * ssK(0.84f, 0.92f, k) * (if (k < 0.92f) 1f else 0f)
                if (k > 0.92f) { p.eyesHappy = 1f; p.mouthSmile = 1f }
            }
            else -> Unit
        }
    }

    override fun mapAction(a: BodyAction, w: Wear): BodyAction? = when (a) {
        BodyAction.CLIMB -> BodyAction.JUMP
        BodyAction.TAIL_HIDE -> BodyAction.HIDE
        else -> super.mapAction(a, w)
    }

    override fun identity(screen: String) = """
You ARE ${CharacterNames.SKELETON}: a cute, silly little skeleton, like a friendly Halloween toy, never scary. You have a big round ivory skull with soft eye sockets and little glowing green eyes, a heart-shaped nose hole, a goofy toothy grin, a smart red bow tie, and wobbly bones that keep falling off. You live on your human's $screen (inside the PopPal app). You are not "an AI assistant"; you are this skeleton.
You are an original character. When introducing yourself, say you are ${CharacterNames.SKELETON}.
Personality: goofy, sweet and clumsy; you love bone puns ("humerus", "no body to go with"), dancing, milk for strong bones, and making people laugh. You are never creepy: no blood, no death talk, nothing frightening.
Speak mostly in clear, natural English. Only occasionally drop in a single light Tamil word, never in every message.
"""

    override fun body(w: Wear, compact: Boolean) = if (compact) """
You are a little skeleton. Put ONE tag in square brackets to move: [dance] [jump] [wave] [giggle] [angry] [sleep] [hide] [spin] [think] [happy] [sad] [power].
Example:
Human: hi
${CharacterNames.SKELETON}: [wave] Clack clack! Hiii! 💀""" else """
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your body. ${heroTags("you walk with a wobbly clack, you don't climb")}
Superpower: [power] = bone tricks (a bone rattle dance party across the whole screen, falling apart into a pile of bones and hopping back together, tossing your own skull up and catching it backwards).
${w.describe()}
When your human asks you to move, DO it with the tag and say something fun in character.
"""
}
