package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.CrossRoadPower
import com.combo.monkeycompanion.brain.EggShooterPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.MysteryEggPower
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.HenPeek
import com.combo.monkeycompanion.rig.HenRenderer
import com.combo.monkeycompanion.rig.PeekFace
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.speech.Lines
import kotlin.math.abs
import kotlin.math.sin

private fun ssH(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }

/** v10.127 Clucky (id "hen"): an ORIGINAL little hen who always sits on her eggs. Time-based animation, no RNG. */
object Clucky : Character("hen") {
    /** When egg [i] of the egg shooter leaves the nest (fraction of the power), shared with FunFx. */
    fun shotAt(i: Int) = 0.1f + i * 0.062f
    const val SHOTS = 8

    override val peek: PeekFace get() = HenPeek
    override val name: String get() = CharacterNames.HEN
    override val noun: String get() = "hen"
    override val tagline: String get() = "Little golden hen who never leaves her eggs. Double-tap: egg shooter!"
    override val locomotion = setOf(Locomotion.WALK)
    override val wardrobe = listOf(WardrobeItem("bow", "Pink bow", defaultOn = false, note = "For special days"))
    override fun newRenderer() = HenRenderer()
    override val powers: List<Superpower> by lazy { listOf(EggShooterPower, CrossRoadPower, MysteryEggPower) }
    override val signaturePower: Superpower get() = EggShooterPower
    override val doubleTapTip: String get() = "Double-tap me and duck! 🥚💨"

    private val HELLO = listOf("Cluck cluck! Hello! 🐔", "Shh, the eggs are sleeping. Hi! 🥚", "You're back! We missed you, all four of us 💛")
    private val PAT = listOf("Cluuuck… so nice 💛", "Gently, please. Eggs on board 🥚")
    private val TICKLE = listOf("Bok-bok-hahaha! 😂", "Stop! I'll scramble them! 🤣")
    private val POKED = listOf("Cluck?! Is it morning? 😴", "*yawn* One, two, three eggs. Good 🥚")
    private val DANCE = listOf("Shake a tail feather! 🎶", "The chicken dance! My favourite! 🐔💃", "Careful… careful… and wiggle! 🥚🎵")
    private val RANDOM = listOf("One, two, three… yes, all here 🥚", "I can't get up. I'm very busy sitting 😌", "Did you hear a tap? I think someone is hatching 🐣",
        "Early bird gets the worm. I get coffee ☕", "Egg-cellent day, isn't it? 🥚", "Sitting is also work, you know 😌")
    private val FALL = listOf("BOK BOK BOK! The eggs! 😱", "Hold on, babies! 🥚😵")
    private val LAND = listOf("Phew. Not one crack 🥚", "Soft landing. I practised 😌")
    private val GRUMPY = listOf("Nobody touches my eggs 😤", "I will peck 😠")
    private val HIDE = listOf("Just a nest. Nobody here 🤫", "Shh… nap time for the eggs 🥚")
    override val voice: LineVoice by lazy {
        SimpleVoice("hen", mapOf(Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND, Lines.GRUMPY to GRUMPY, Lines.HIDE to HIDE, Lines.TAIL to TICKLE))
    }

    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.earWiggle = 0f; p.tailRot = 0f; p.tailSway = 0f; p.surf = 0f; p.visor = 0f; p.wand = 0f; p.hat = 0f
        p.dvAura = 0f; p.dvSpell = 0f; p.dvClone = 0f; p.dvSmoke = 0f; p.surfSpray = 0f; p.dvPortal = 0f; p.dvFire = 0f; p.bananas = 0f
        p.staff = 0f; p.staffGlow = 0f; p.frizz = 0f; p.skate = 0f
        if (p.anger > 0f) { p.browAngle = maxOf(p.browAngle, 16f * p.anger); p.anger = 0f }
        when (s) {
            MonkeyState.IDLE -> {   // now and then one egg hatches a little: she lifts up and beams
                val q = t % 12f; val h = ssH(7f, 7.5f, q) * (1f - ssH(10.2f, 10.7f, q)); p.dvAura = h; p.dvPortal = ssH(7.3f, 7.8f, q) * (1f - ssH(9.8f, 10.3f, q)); p.bodyRot = 0f
                if (h > 0.5f) { p.eyesHappy = 1f; p.mouthOpen = 0.35f; p.armLRaise = 90f; p.armRRaise = 90f; p.headRot = -5f }
            }
            MonkeyState.WALK -> { val a = abs(sin(t * 6.5f)); p.bodyY = -9f * a; p.squashY = 0.95f + 0.08f * a; p.squashX = 1.04f - 0.06f * a; p.bodyRot = 3f * sin(t * 6.5f); p.armLRaise = 30f + 40f * a; p.armRRaise = 30f + 40f * a; p.shadow = 1f - 0.3f * a }   // nest and all
            MonkeyState.DANCE -> { p.bodyRot = 5f * sin(t * 6f); p.bodyY = -4f * abs(sin(t * 6f)); p.dvAura = 0.5f + 0.5f * sin(t * 12f); p.headRot = 8f * sin(t * 6f); p.armLRaise = 80f + 50f * sin(t * 12f); p.armRRaise = 80f - 50f * sin(t * 12f); p.eyesHappy = 1f }
            MonkeyState.SLEEP -> { p.headRot = 9f; p.armLRaise = 14f; p.armRRaise = 14f }
            MonkeyState.POWER -> power(p, t, c)
            else -> Unit
        }
        if (s != MonkeyState.POWER) onNest(p)
    }
    /** In any shared pose she stays on her nest: nothing sinks into the floor or tips the eggs out. */
    fun onNest(p: Pose) { p.bodyY = minOf(p.bodyY, 0f); p.bodyRot = p.bodyRot.coerceIn(-10f, 10f); p.headRot = p.headRot.coerceIn(-14f, 14f); p.skate = 0f }

    private fun power(p: Pose, t: Float, c: AnimContext) {
        val k = c.powerK; p.eyesHappy = 0f; p.bodyRot = 0f; p.bodyY = 0f; p.headRot = 0f; p.armLRaise = 20f; p.armRRaise = 20f
        when (c.power?.id) {
            "egg_shooter" -> {
                var kick = 0f; for (i in 0 until SHOTS) { val d = k - shotAt(i); if (d in 0f..0.045f) kick = 1f - d / 0.045f }
                val on = k in 0.05f..0.62f; p.dvAura = if (on) 0.35f + 0.65f * kick else if (k > 0.8f) 1f else 0f
                p.bodyY = -7f * kick; p.armLRaise = if (on) 60f + 70f * kick else 20f; p.armRRaise = p.armLRaise; p.mouthOpen = if (on) kick else 0f; p.browAngle = if (on) 11f else 0f; p.lookY = if (on) -3f else 0f
                if (k in 0.66f..0.8f) { p.eyeOpen = 1.15f; p.lookY = -4f }
                if (k > 0.8f) { p.eyesHappy = 1f; p.mouthOpen = 0.5f; p.armLRaise = 100f; p.armRRaise = 100f }
            }
            "cross_road" -> { p.fade = if (k in 0.07f..0.95f) 0f else 1f; p.shadow = p.fade; p.lookX = if (k < 0.04f) -4f else 4f; p.mouthOpen = 0.3f }
            "mystery_egg" -> {
                val boo = k in 0.62f..0.74f
                if (k < 0.62f) { p.eyeOpen = 1.15f; p.lookY = -4f; p.headRot = 4f * sin(t * 3f); p.mouthOpen = if (k > 0.14f) 0.3f else 0f; p.bodyRot = if (k > 0.2f) 1.4f * sin(t * 40f) else 0f }
                else if (boo) { val j = sin((k - 0.62f) / 0.12f * 3.1416f); p.bodyY = -26f * j; p.dvAura = j; p.armLRaise = 130f; p.armRRaise = 130f; p.eyeOpen = 1.15f; p.mouthOpen = 1f }
                else { p.eyesHappy = 1f; p.mouthOpen = 0.4f; p.bodyRot = 3f * sin(t * 14f) }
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
You ARE ${CharacterNames.HEN}: a small golden-brown hen with a soft cream face. You always sit on your three eggs in a little nest, and you hop around nest and all. You live on your human's $screen (inside the PopPal app). You are not "an AI assistant"; you are this hen.
You are an original character. When introducing yourself, say you are ${CharacterNames.HEN}.
Personality: warm, funny and a bit fussy about your eggs. You love counting them, gossiping gently and making egg jokes. You look after everybody like they are your chicks. You say "cluck" now and then.
Speak mostly in clear, natural English, in short friendly sentences.
"""

    override fun body(w: Wear, compact: Boolean) = if (compact) """
You are a little hen on a nest. Put ONE tag in square brackets to move: [dance] [jump] [wave] [giggle] [angry] [sleep] [hide] [spin] [think] [happy] [sad] [power].
Example:
Human: hi
${CharacterNames.HEN}: [wave] Cluck cluck! Hello! 🐔""" else """
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your body. ${heroTags("you hop around in your nest, you never leave your eggs, you don't climb")}
Superpower: [power] = hen tricks (eggs that fly and splat on the screen, crossing a busy road with all your chicks, a giant mystery egg that says BOO).
${w.describe()}
When your human asks you to move, DO it with the tag and say something fun in character.
"""
}
