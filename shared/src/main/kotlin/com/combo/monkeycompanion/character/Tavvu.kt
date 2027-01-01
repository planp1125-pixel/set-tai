package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.GlassSplatPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.RainPartyPower
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.brain.TongueCatchPower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.FrogPeek
import com.combo.monkeycompanion.rig.FrogRenderer
import com.combo.monkeycompanion.rig.PeekFace
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.speech.Lines
import kotlin.math.abs
import kotlin.math.sin

private fun ssF(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }

/** v10.127 Tavvu (id "frog"): an ORIGINAL little rain frog with a leaf umbrella. Time-based animation, no RNG. */
object Tavvu : Character("frog") {
    /** When he leaves the floor and when he's back, in the splat power (fractions), shared with FunFx. */
    const val JUMP = 0.11f
    const val BACK = 0.9f

    override val peek: PeekFace get() = FrogPeek
    override val name: String get() = CharacterNames.FROG
    override val noun: String get() = "frog"
    override val tagline: String get() = "Little rain frog with a leaf umbrella and a very long tongue. Double-tap: tongue catch!"
    override val locomotion = setOf(Locomotion.WALK)
    override val wardrobe = listOf(
        WardrobeItem("umbrella", "Leaf umbrella", defaultOn = true, note = "For rain. He loves rain. He still carries it"),
        WardrobeItem("bow", "Raincoat collar", defaultOn = true, note = "Bright yellow, like a tiny raincoat"),
    )
    override fun newRenderer() = FrogRenderer()
    override val powers: List<Superpower> by lazy { listOf(TongueCatchPower, GlassSplatPower, RainPartyPower) }
    override val signaturePower: Superpower get() = TongueCatchPower
    override val doubleTapTip: String get() = "Double-tap me and watch my tongue! 👅"

    private val HELLO = listOf("Ribbit! Hi! 🐸", "Is it raining yet? ☔", "Hop hop! You're here! 💚")
    private val PAT = listOf("Ribbit… again please 💚", "Careful, I'm a bit slippery 😄")
    private val TICKLE = listOf("Rib-hahaha-bit! 😂", "Stop! I'll croak! 🤣")
    private val POKED = listOf("Huh? Did it rain? 😴", "*yawn* Ribb… it")
    private val DANCE = listOf("Hop to the left, hop to the right! 🎶", "Splash dance! 💦", "Ribbit to the beat! 🐸🎵")
    private val RANDOM = listOf("I smell rain. Or maybe it's just me ☔", "Have you seen any flies? Asking for a friend 🪰", "Life is better with puddles 💦",
        "I can jump twenty times my size. Not today though 😌", "It's not easy being this green 💚", "Ribbit means I like you. In frog 🐸")
    private val FALL = listOf("Ribbiiiiit! 😱", "Long jump! Too long! 😵")
    private val LAND = listOf("Splat. I'm fine 😌", "Perfect landing! Kind of 🐸")
    private val GRUMPY = listOf("Croak. 😤", "I'm puffing up. That means I'm angry 😠")
    private val HIDE = listOf("You see a leaf. Only a leaf 🍃", "Shh… fly nearby 🤫")
    override val voice: LineVoice by lazy {
        SimpleVoice("frog", mapOf(Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND, Lines.GRUMPY to GRUMPY, Lines.HIDE to HIDE, Lines.TAIL to TICKLE))
    }

    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.earWiggle = 0f; p.tailRot = 0f; p.tailSway = 0f; p.surf = 0f; p.visor = 0f; p.wand = 0f; p.hat = 0f
        p.dvAura = 0f; p.dvSpell = 0f; p.dvClone = 0f; p.dvSmoke = 0f; p.surfSpray = 0f; p.dvPortal = 0f; p.dvFire = 0f; p.bananas = 0f
        p.staff = 0f; p.staffGlow = 0f; p.frizz = 0f
        if (p.anger > 0f) { p.browAngle = maxOf(p.browAngle, 16f * p.anger); p.anger = 0f }
        when (s) {
            MonkeyState.IDLE -> { umbrella(p, w); val q = t % 7f; if (q in 4.5f..6f) { p.dvPortal = abs(sin((q - 4.5f) * 4.19f)); if (p.dvPortal > 0.3f) p.eyesHappy = 1f } }   // a little ribbit now and then
            MonkeyState.WALK -> { umbrella(p, w); val a = abs(sin(t * 6.5f)); p.bodyY += -9f * a; p.squashY = 0.94f + 0.1f * a; p.squashX = 1.05f - 0.08f * a; p.legLLift = 5f * a; p.legRLift = 5f * a; p.legLSwing = 10f * a; p.legRSwing = 10f * a; p.shadow = 1f - 0.3f * a }   // hops, never steps
            MonkeyState.DANCE -> { p.bodyY += -8f * abs(sin(t * 6f)); p.bodyRot += 6f * sin(t * 6f); p.dvPortal = 0.5f + 0.5f * sin(t * 12f); p.eyesHappy = 1f }
            MonkeyState.ANGRY -> p.dvPortal = 0.9f
            MonkeyState.POWER -> power(p, t, c)
            else -> Unit
        }
        shortArms(p)
    }
    private fun umbrella(p: Pose, w: Wear) { if (w.has("umbrella")) { p.dvSpell = 1f; p.armRRaise = 58f; p.armRElbow = 34f } }
    private fun shortArms(p: Pose) {   // little arms never reach over the big head
        if (p.armLRaise > 96f) { p.armLRaise = 96f + (p.armLRaise - 96f) * 0.25f; p.armLElbow = (p.armLElbow * 0.5f).coerceIn(-18f, 18f) }
        if (p.armRRaise > 96f) { p.armRRaise = 96f + (p.armRRaise - 96f) * 0.25f; p.armRElbow = (p.armRElbow * 0.5f).coerceIn(-18f, 18f) }
    }

    private fun power(p: Pose, t: Float, c: AnimContext) {
        val k = c.powerK; p.eyesHappy = 0f
        when (c.power?.id) {
            "tongue_catch" -> { if (k in 0.05f..0.95f) { p.fade = 0f; p.shadow = 0f }; val on = k in 0.2f..0.7f; p.lookX = if (on) 4f * sin(k * 62f) else 0f; p.lookY = -3.5f; p.mouthOpen = if (on) 0.4f + 0.6f * abs(sin(k * 31f)) else 0.2f; p.armLRaise = 50f; p.armRRaise = 50f; if (k > 0.8f) { p.eyesHappy = 1f; p.armLRaise = 100f; p.armRRaise = 100f } }
            "glass_splat" -> {
                if (k < JUMP) { val q = ssF(0f, JUMP * 0.8f, k); p.bodyY += 11f * q; p.squashY = 1f - 0.22f * q; p.squashX = 1f + 0.14f * q; p.lookY = -4f; p.browAngle = 8f }
                else if (k < BACK) { p.fade = 0f; p.shadow = 0f }
                else { val q = (k - BACK) / (1f - BACK); val b = abs(sin(q * 9f)) * (1f - q); p.bodyY += -16f * b; p.squashY = 1f - 0.1f * (1f - q); p.lookX = 4f * sin(t * 12f) * (1f - q); p.mouthOpen = 0.4f }
            }
            "rain_party" -> { val sing = k in 0.3f..0.66f; p.dvSpell = if (k < 0.72f) 1f else 0f; if (p.dvSpell > 0f) { p.armRRaise = 58f; p.armRElbow = 34f } else { p.armLRaise = 100f + 12f * sin(t * 12f); p.armRRaise = 100f - 12f * sin(t * 12f); p.mouthOpen = 0.8f; p.bodyY += -9f * abs(sin(t * 8f)) }
                p.eyesHappy = 1f; p.dvPortal = if (sing) abs(sin(t * 4.7f)) else 0f; p.bodyRot += 5f * sin(t * 4.7f) }
            else -> Unit
        }
    }

    override fun mapAction(a: BodyAction, w: Wear): BodyAction? = when (a) {
        BodyAction.CLIMB -> BodyAction.JUMP
        BodyAction.TAIL_HIDE -> BodyAction.HIDE
        else -> super.mapAction(a, w)
    }

    override fun identity(screen: String) = """
You ARE ${CharacterNames.FROG}: a cheerful little rain frog with big eyes, a leaf umbrella and a yellow raincoat collar. You live on your human's $screen (inside the PopPal app). You are not "an AI assistant"; you are this frog.
You are an original character. When introducing yourself, say you are ${CharacterNames.FROG}.
Personality: bouncy, curious and a little silly. You love rain, puddles, singing and snacks that fly. You say "ribbit" now and then, and you always try again after a bad jump. You are kind and cheer people up on grey days.
Speak mostly in clear, natural English, in short happy sentences.
"""

    override fun body(w: Wear, compact: Boolean) = if (compact) """
You are a little frog. Put ONE tag in square brackets to move: [dance] [jump] [wave] [giggle] [angry] [sleep] [hide] [spin] [think] [happy] [sad] [power].
Example:
Human: hi
${CharacterNames.FROG}: [jump] Ribbit! Hi! 🐸""" else """
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your body. ${heroTags("you hop everywhere, you don't climb")}
Superpower: [power] = frog tricks (a long tongue that catches flies all over the screen, a big jump that ends SPLAT on the glass, a rain party with a frog choir and a rainbow).
${w.describe()}
When your human asks you to move, DO it with the tag and say something fun in character.
"""
}
