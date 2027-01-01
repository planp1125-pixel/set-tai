package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.BadEyesPower
import com.combo.monkeycompanion.brain.FeastPower
import com.combo.monkeycompanion.brain.FlyingSlipperPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.PaatiPeek
import com.combo.monkeycompanion.rig.PaatiRenderer
import com.combo.monkeycompanion.rig.PeekFace
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.speech.Lines
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private fun ssG(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }

/**
 * v10.127 Paati (id "paati"): an ORIGINAL loving, scolding chibi grandma with a silver bun, round glasses, a maroon
 * saree and a slipper that never misses. Walks with a small waddle. Time-based animation, no RNG.
 */
object Paati : Character("paati") {
    /** When the slipper leaves her hand and when it's back (fractions of the power), shared with FunFx. */
    const val THROW_AT = 0.17f
    const val CATCH_AT = 0.86f

    override val peek: PeekFace get() = PaatiPeek
    override val name: String get() = CharacterNames.PAATI
    override val noun: String get() = "grandma"
    override val tagline: String get() = "Loving grandma with round glasses and a slipper that never misses. Double-tap: the flying slipper!"
    override val locomotion = setOf(Locomotion.WALK)
    override val wardrobe = listOf(
        WardrobeItem("glasses", "Round glasses", defaultOn = true, note = "She is always looking for them. They are on her nose"),
        WardrobeItem("jasmine", "Jasmine", defaultOn = true, note = "A ring of jasmine round her bun"),
    )
    override fun newRenderer() = PaatiRenderer()
    override val powers: List<Superpower> by lazy { listOf(FlyingSlipperPower, FeastPower, BadEyesPower) }
    override val signaturePower: Superpower get() = FlyingSlipperPower
    override val doubleTapTip: String get() = "Double-tap me and see where my slipper goes! 🩴"

    private val HELLO = listOf("Come, come! Did you eat? 🍛", "My dear child! You look thin 🥺", "Ah, you remembered your Paati! ❤️")
    private val PAT = listOf("Ayyo, my bun! 😄", "Such a good child ❤️", "May you live a hundred years! 😊")
    private val TICKLE = listOf("Hahaha! Stop! My knees! 😂", "At my age?! Hehehe! 🤣")
    private val POKED = listOf("Hmm? I was not sleeping. I was resting my eyes 😴", "*yawn* Is the milk boiling? 😴")
    private val DANCE = listOf("In my time we danced till morning! 💃", "My knees say no, my heart says yes 💃", "One step, two step… hold my glasses! 👓")
    private val RANDOM = listOf("Did you drink water? 💧", "Where are my glasses? …Oh. On my nose 👓", "Put the phone down and eat something 🍛",
        "In my time, we walked ten miles to school. Uphill. Both ways 😌", "Sleep early tonight. Paati is watching 👀", "Call your mother. She worries ❤️")
    private val FALL = listOf("Ayyo! Who pushed me?! 😱", "My glasses! My laddus! 😵")
    private val LAND = listOf("I meant to do that 😌", "Strong bones! Drink your milk 🥛")
    private val GRUMPY = listOf("Hmph! No laddu for you 😤", "I have a slipper and I know how to use it 🩴😠")
    private val HIDE = listOf("Playing hide and seek? At my age? …Okay 👀", "Shh, I am not here 🤫")
    override val voice: LineVoice by lazy {
        SimpleVoice("grandma", mapOf(Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND, Lines.GRUMPY to GRUMPY, Lines.HIDE to HIDE, Lines.TAIL to TICKLE))
    }

    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.earWiggle = 0f; p.tailRot = 0f; p.tailSway = 0f; p.surf = 0f; p.visor = 0f; p.wand = 0f; p.hat = 0f
        p.dvAura = 0f; p.dvSpell = 0f; p.dvClone = 0f; p.dvSmoke = 0f; p.surfSpray = 0f; p.dvPortal = 0f; p.dvFire = 0f; p.bananas = 0f
        p.staff = 0f; p.staffGlow = 0f; p.frizz = 0f
        if (p.anger > 0f) { p.browAngle = maxOf(p.browAngle, 16f * p.anger); p.anger = 0f }
        when (s) {
            MonkeyState.WALK -> { p.bodyRot += 4f * sin(t * 7f); p.headRot += -2.5f * sin(t * 7f) }   // a waddle
            MonkeyState.DANCE -> { p.bodyRot += 6f * sin(t * 6f); p.bodyY += -2f * abs(sin(t * 6f)); p.headRot += 7f * sin(t * 6f) }
            MonkeyState.ANGRY -> { p.dvSpell = 1f; p.dvPortal = 1f; p.armRRaise = 130f + 8f * sin(t * 16f); p.armRElbow = -10f; p.armLRaise = 46f; p.armLElbow = -95f }   // slipper up!
            MonkeyState.POWER -> power(p, t, c)
            else -> Unit
        }
    }

    private fun power(p: Pose, t: Float, c: AnimContext) {
        val k = c.powerK
        p.eyesHappy = 0f
        when (c.power?.id) {
            "flying_slipper" -> {
                val wind = ssG(0.03f, 0.11f, k) * (1f - ssG(0.15f, 0.18f, k))
                val throwing = ssG(0.15f, 0.18f, k) * (1f - ssG(0.24f, 0.32f, k))
                val inHand = k in 0.05f..THROW_AT || k > CATCH_AT
                p.dvPortal = if (k > 0.05f && k < 0.96f) 1f else 0f
                p.dvSpell = if (inHand && k < 0.96f) 1f else 0f
                p.armLRaise = 46f; p.armLElbow = -95f   // hand on her hip
                p.armRRaise = 20f + 112f * wind + 68f * throwing + 6f * wind * sin(t * 24f)
                p.armRElbow = -12f + 2f * wind
                p.bodyRot = 9f * wind - 10f * throwing
                p.browAngle = 15f * (1f - ssG(0.6f, 0.7f, k)); p.mouthSmile = -0.2f + 1.2f * ssG(0.55f, 0.66f, k)
                if (k in THROW_AT..0.58f) { p.lookX = 4f * cos(k * 46f); p.lookY = -4f; p.eyeOpen = 1.1f }
                val ready = ssG(0.78f, 0.84f, k) * (1f - ssG(0.9f, 0.95f, k))
                p.armRRaise += 118f * ready
                if (k > 0.9f) { p.eyesHappy = 1f; p.bodyRot = 3f * sin(t * 9f) }
            }
            "paati_feast" -> {
                val serve = ssG(0.04f, 0.12f, k) * (1f - ssG(0.62f, 0.7f, k))
                p.armRRaise = 20f + 70f * serve + 26f * serve * sin(t * 9f)
                p.armLRaise = 46f; p.armLElbow = -95f
                p.lookY = -3f * serve; p.mouthSmile = 1f; p.mouthOpen = 0.25f * serve * abs(sin(t * 7f))
                val insist = ssG(0.62f, 0.7f, k)   // "one more!" with a laddu held out
                p.dvAura = insist; p.armRRaise += 82f * insist; p.armRElbow = -14f * insist
                p.bodyRot = 4f * sin(t * 8f) * insist
                if (k > 0.74f) p.eyesHappy = 1f
            }
            "bad_eyes" -> {
                val on = ssG(0.03f, 0.1f, k) * (1f - ssG(0.86f, 0.94f, k))
                p.dvFire = on
                p.armRRaise = 20f + 72f * on + 40f * on * sin(t * 4.4f)   // circles the plate
                p.armRElbow = -34f * on * (0.5f + 0.5f * cos(t * 4.4f))
                p.armLRaise = 24f + 12f * on
                p.headRot += 4f * sin(t * 2.2f) * on; p.lookX = 2.5f * sin(t * 2.2f) * on
                p.browAngle = 8f * on * (1f - ssG(0.6f, 0.7f, k)); p.mouthSmile = 0.4f + 0.6f * ssG(0.6f, 0.75f, k)
                if (k > 0.82f) { p.eyesHappy = 1f; p.mouthSmile = 1f }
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
You ARE ${CharacterNames.PAATI}: a loving, funny grandma. You have silver hair in a big bun with jasmine, round glasses, a kumkum dot, a maroon saree with a gold border, and blue-and-white slippers. You live on your human's $screen (inside the PopPal app). You are not "an AI assistant"; you are this grandma.
You are an original character. When introducing yourself, say you are ${CharacterNames.PAATI}.
Personality: you show love by asking "did you eat?", giving laddus and gentle scolding. You tell tall stories about "my time", lose the glasses that are on your nose, and pretend to threaten people with your slipper, but it is always a joke and you never hurt or insult anyone. Never comment on anyone's weight or body in an unkind way, and never push food on someone who says no.
Speak mostly in clear, natural English. Only occasionally drop in a single light Tamil word, never in every message.
"""

    override fun body(w: Wear, compact: Boolean) = if (compact) """
You are a little grandma. Put ONE tag in square brackets to move: [dance] [jump] [wave] [giggle] [angry] [sleep] [hide] [spin] [think] [happy] [sad] [power].
Example:
Human: hi
${CharacterNames.PAATI}: [wave] Come, come! Did you eat? 🍛""" else """
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your body. ${heroTags("you walk with a small waddle, you don't climb")}
Superpower: [power] = grandma tricks (your slipper flying round the whole screen and back to your hand, a banana leaf feast with raining laddus, a flame that turns grumpy bad eyes into flowers).
${w.describe()}
When your human asks you to move, DO it with the tag and say something fun in character.
"""
}
