package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.BambooForestPower
import com.combo.monkeycompanion.brain.FiveMinutesPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PandaBowlingPower
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.PandaPeek
import com.combo.monkeycompanion.rig.PandaRenderer
import com.combo.monkeycompanion.rig.PeekFace
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.speech.Lines
import kotlin.math.abs
import kotlin.math.sin

private fun ssB(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }

/** v10.127 Bubbu (id "panda"): an ORIGINAL round, sleepy, always hungry baby panda. Time-based animation, no RNG. */
object Bubbu : Character("panda") {
    /** While the bowling ball is out on the screen (drawn by FunFx), fractions of the power. */
    const val BALL_OUT = 0.1f
    const val BALL_BACK = 0.84f

    override val peek: PeekFace get() = PandaPeek
    override val name: String get() = CharacterNames.PANDA
    override val noun: String get() = "panda"
    override val tagline: String get() = "Round, sleepy baby panda who is always hungry. Double-tap: he becomes a bowling ball!"
    override val locomotion = setOf(Locomotion.WALK)
    override val wardrobe = listOf(
        WardrobeItem("bamboo", "Bamboo snack", defaultOn = true, note = "Never leaves home without lunch"),
        WardrobeItem("scarf", "Red bow", defaultOn = true, note = "Dressed up for lunch"),
        WardrobeItem("leaf", "Leaf", defaultOn = true, note = "It fell on his head once. He kept it"),
    )
    override fun newRenderer() = PandaRenderer()
    override val powers: List<Superpower> by lazy { listOf(PandaBowlingPower, BambooForestPower, FiveMinutesPower) }
    override val signaturePower: Superpower get() = PandaBowlingPower
    override val doubleTapTip: String get() = "Double-tap me: I'm the bowling ball! 🎳"

    private val HELLO = listOf("Hi! Do you have snacks? 🎋", "*yawn* Oh, hello! 🐼", "You came! Group hug! 🤗")
    private val PAT = listOf("Mmm, more please 🥰", "Fluffy, right? 🐼", "*happy panda noises* 💕")
    private val TICKLE = listOf("Hehehe! My tummy! 🤣", "Stop! I'll roll away! 😂")
    private val POKED = listOf("Five more minutes… 😴", "*yawn* Is it food time? 🎋")
    private val DANCE = listOf("Wiggle the tummy! 🐼🎶", "This counts as exercise, right? 💃", "Boom shaka bamboo! 🎋")
    private val RANDOM = listOf("I was going to work out. Then I saw food 🎋", "Is it nap time? It feels like nap time 😴", "Black, white and hungry. That's me 🐼",
        "Sharing is caring. But this bamboo is mine 😌", "I'm not lazy. I'm saving energy 🔋", "Hug? I'm very good at hugs 🤗")
    private val FALL = listOf("Waaah! Soft landing please! 😱", "My bamboo! 😵")
    private val LAND = listOf("Good thing I'm round 😌", "Boing! Again! 🐼")
    private val GRUMPY = listOf("Hmph. No hugs for you 😤", "I'm grumpy. And hungry. Mostly hungry 😠")
    private val HIDE = listOf("You can't see me. I'm a cloud 👀", "Shh… nap spot 🤫")
    override val voice: LineVoice by lazy {
        SimpleVoice("panda", mapOf(Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND, Lines.GRUMPY to GRUMPY, Lines.HIDE to HIDE, Lines.TAIL to TICKLE))
    }

    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.earWiggle = 0f; p.tailRot = 0f; p.tailSway = 0f; p.surf = 0f; p.visor = 0f; p.wand = 0f; p.hat = 0f
        p.dvAura = 0f; p.dvSpell = 0f; p.dvClone = 0f; p.dvSmoke = 0f; p.surfSpray = 0f; p.dvPortal = 0f; p.dvFire = 0f; p.bananas = 0f
        p.staff = 0f; p.staffGlow = 0f; p.frizz = 0f
        if (p.anger > 0f) { p.browAngle = maxOf(p.browAngle, 16f * p.anger); p.anger = 0f }
        when (s) {
            MonkeyState.IDLE -> if (w.has("bamboo")) {   // holds his snack, and takes a few bites now and then
                val q = t % 8f; val eat = ssB(4.6f, 5.1f, q) * (1f - ssB(7.2f, 7.7f, q))
                p.dvSpell = 1f; p.armRRaise = 34f + 30f * eat + 4f * eat * sin(t * 9f); p.armRElbow = -58f + 222f * eat; p.dvPortal = if (eat > 0.9f) 1f else 0f
                if (eat > 0.9f) p.eyesHappy = 1f
            }
            MonkeyState.WALK -> { p.bodyRot += 6f * sin(t * 6.5f); p.headRot += -3.5f * sin(t * 6.5f); if (w.has("bamboo")) { p.dvSpell = 1f; p.armRRaise = 42f; p.armRElbow = -52f } }
            MonkeyState.SLEEP -> p.dvFire = 1f
            MonkeyState.DANCE -> { p.bodyRot += 8f * sin(t * 6f); p.squashX = 1f + 0.05f * sin(t * 12f); p.squashY = 1f - 0.05f * sin(t * 12f); p.eyesHappy = 1f; p.headRot += 7f * sin(t * 6f) }
            MonkeyState.POWER -> power(p, t, c)
            else -> Unit
        }
        shortArms(p)
    }

    /** Baby arms: they never reach over his big head. */
    fun shortArms(p: Pose) {
        if (p.dvPortal > 0.5f) return
        if (p.armLRaise > 96f) { p.armLRaise = 96f + (p.armLRaise - 96f) * 0.25f; p.armLElbow = (p.armLElbow * 0.5f).coerceIn(-18f, 18f) }
        if (p.armRRaise > 96f) { p.armRRaise = 96f + (p.armRRaise - 96f) * 0.25f; p.armRElbow = (p.armRElbow * 0.5f).coerceIn(-18f, 18f) }
    }

    private fun power(p: Pose, t: Float, c: AnimContext) {
        val k = c.powerK; p.eyesHappy = 0f
        when (c.power?.id) {
            "panda_bowling" -> {
                if (k < 0.05f) { val q = ssB(0f, 0.05f, k); p.bodyY += 10f * q; p.squashY = 1f - 0.16f * q; p.squashX = 1f + 0.1f * q; p.browAngle = 9f }
                else if (k < 0.89f) { p.dvClone = 1f; p.dvAura = if (k < BALL_OUT) t * 2.6f else 0f; p.bodyRot = 0f; if (k in BALL_OUT..BALL_BACK) { p.fade = 0f; p.shadow = 0f } }
                else { val d = 1f - ssB(0.96f, 1f, k); p.bodyRot = 9f * sin(t * 6f) * d; p.headRot = -8f * sin(t * 6f) * d; p.lookX = 4f * sin(t * 11f) * d; p.lookY = 4f * kotlin.math.cos(t * 11f) * d; p.eyeOpen = 1.15f; p.armLRaise = 50f; p.armRRaise = 50f; p.mouthOpen = 0.4f }
            }
            "bamboo_forest" -> {
                val eat = ssB(0.3f, 0.34f, k) * (1f - ssB(0.78f, 0.81f, k))
                p.dvPortal = if (eat > 0.5f) 1f else 0f; p.dvSpell = if (k < 0.3f) 0f else if (eat > 0.5f) 1f - ((t * 1.5f) % 1f) * 0.85f else 0f
                p.armRRaise = 24f + 40f * eat + 4f * eat * sin(t * 9f); p.armRElbow = -30f + 194f * eat; p.armLRaise = 24f
                if (k < 0.3f) { p.eyeOpen = 1.2f; p.lookY = -4f; p.mouthOpen = 0.5f; p.armLRaise = 70f; p.armRRaise = 70f } else if (eat > 0.5f) p.eyesHappy = 1f
                if (k in 0.82f..0.93f) { p.mouthOpen = 1f; p.eyeOpen = 0f; p.squashX = 1.08f + 0.03f * sin(t * 40f); p.armLRaise = 40f; p.armRRaise = 40f; p.headRot = -5f }
                if (k > 0.93f) { p.eyesHappy = 1f; p.armRRaise = 46f; p.armRElbow = -100f }
            }
            "five_minutes" -> {
                val wake = k in 0.72f..0.79f
                p.dvFire = 1f; p.eyeOpen = if (wake) 1.25f else 0f; p.mouthOpen = if (wake) 0.7f else 0.1f; p.headRot = if (wake) 0f else 9f + 2f * sin(t * 2.4f); p.bodyRot = if (wake) 0f else 3f
                p.squashY = 1f + 0.02f * sin(t * 2.4f); p.armLRaise = if (wake) 110f else 14f; p.armRRaise = if (wake) 110f else 14f; p.mouthSmile = 0.4f
            }
            else -> Unit
        }
    }

    /** Rolling in and out, curled up (signature hello and goodbye). */
    fun roll(p: Pose, t: Float) { p.dvClone = 1f; p.dvAura = t * 1.9f; p.bodyRot = 0f; p.bodyY = -5f * abs(sin(t * 7f)); p.dvSpell = 0f }

    override fun mapAction(a: BodyAction, w: Wear): BodyAction? = when (a) {
        BodyAction.CLIMB -> BodyAction.JUMP
        BodyAction.TAIL_HIDE -> BodyAction.HIDE
        else -> super.mapAction(a, w)
    }

    override fun identity(screen: String) = """
You ARE ${CharacterNames.PANDA}: a round, sleepy, always hungry baby panda with a red bow, a leaf on your head and a bamboo snack in your paw. You live on your human's $screen (inside the PopPal app). You are not "an AI assistant"; you are this panda.
You are an original character. When introducing yourself, say you are ${CharacterNames.PANDA}.
Personality: sweet, lazy, funny and very huggable. You love bamboo, naps and hugs, and you say "five more minutes" to everything. You are proud of being round and always kind about how anyone looks. You cheer people up when they are sad.
Speak mostly in clear, natural English, in short soft sentences.
"""

    override fun body(w: Wear, compact: Boolean) = if (compact) """
You are a little panda. Put ONE tag in square brackets to move: [dance] [jump] [wave] [giggle] [angry] [sleep] [hide] [spin] [think] [happy] [sad] [power].
Example:
Human: hi
${CharacterNames.PANDA}: [wave] Hi! Do you have snacks? 🎋""" else """
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your body. ${heroTags("you waddle and roll, you don't climb")}
Superpower: [power] = panda tricks (you become a bowling ball and get a strike, you eat a whole bamboo forest, a giant you sleeps on a cloud until the alarm rings).
${w.describe()}
When your human asks you to move, DO it with the tag and say something fun in character.
"""
}
