package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.GlassSplatPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.RainPartyPower
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.brain.TongueCatchPower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.FlyHunt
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

    /** v10.130 little Tavvu does the tongue and the splat himself, at his own size; FunFx only draws flies, drops and words. */
    private fun power(p: Pose, t: Float, c: AnimContext) {
        val k = c.powerK; val leg = c.powerLeg; val ph = c.powerPhase; p.eyesHappy = 0f
        when (c.power?.id) {
            "tongue_catch" -> { p.reset(); when {
                ph == PowerPhase.LAND -> drop(p, k)
                ph == PowerPhase.FLY -> hop(p, k)
                ph == PowerPhase.DROOP -> {
                    val i = FlyHunt.cur(k); val u = FlyHunt.part(k); val out = FlyHunt.reach(k); p.armLRaise = 30f; p.armRRaise = 30f
                    if (i >= 0) {
                        val a = FlyHunt.ANG[i]; val ready = ssF(0.02f, 0.2f, u) * (1f - ssF(0.22f, 0.28f, u)); p.code = FrogRenderer.TONGUE; p.aim = a; p.phase = out
                        p.lookX = a / 16f; p.lookY = -3.2f; p.headRot = a * 0.12f; p.bodyRot = a * 0.06f; p.squashY = 1f - 0.12f * ready + 0.06f * out; p.squashX = 1f + 0.08f * ready - 0.03f * out
                        p.mouthOpen = if (u in 0.2f..0.72f) 0.9f else 0f; if (u > 0.76f) { p.eyesHappy = 1f; p.squashY = 1f - 0.07f * abs(sin(u * 30f)) }   // gulp
                    } else if (k > FlyHunt.BURP) { val q = (k - FlyHunt.BURP) / (1f - FlyHunt.BURP); p.mouthOpen = if (q in 0.08f..0.7f) 0.8f else 0f; p.dvPortal = if (q < 0.1f) q * 10f else 0f; p.lookY = 1f; p.eyeOpen = if (q in 0.1f..0.6f) 0.1f else 1f; p.armLRaise = 20f; p.armRRaise = 20f }
                    else { p.lookX = 4f * sin(k * 90f); p.lookY = -3.5f }
                }
                else -> { p.eyesHappy = 1f; p.armLRaise = 92f; p.armRRaise = 92f; p.bodyY = -8f * abs(sin(t * 8f)); p.mouthOpen = 0.6f }
            } }
            "glass_splat" -> { p.reset(); when {
                ph == PowerPhase.LAND && leg == 0 -> drop(p, k)
                ph == PowerPhase.FLY && leg <= 1 -> hop(p, k)
                ph == PowerPhase.DROOP && leg <= 2 -> { val q = ssF(0f, 0.7f, k); p.squashY = 1f - 0.26f * q; p.squashX = 1f + 0.16f * q; p.bodyX = if (k > 0.5f) 1.6f * sin(t * 50f) else 0f; p.lookY = -4f; p.browAngle = 8f; p.armLRaise = 20f; p.armRRaise = 20f }   // ready…
                ph == PowerPhase.TAKEOFF -> { p.squashY = 1.16f; p.squashX = 0.9f; p.armLRaise = 96f; p.armRRaise = 96f; p.legLSwing = 8f; p.legRSwing = 8f; p.mouthOpen = 0.9f; p.lookY = -4f; p.size = 1f + 0.08f * k; p.shadow = 0f }
                ph == PowerPhase.DROOP -> { val w = 1f - ssF(0f, 0.3f, k); p.code = FrogRenderer.STUCK; p.squashX = 1f + 0.16f * w * kotlin.math.cos(k * 60f); p.squashY = 2f - p.squashX; p.bodyX = 3f * w * sin(t * 80f); p.eyeOpen = if (k in 0.55f..0.62f || k in 0.74f..0.8f) 0f else 1f; p.size = 1.08f; p.shadow = 0f }
                ph == PowerPhase.FLY -> { p.code = FrogRenderer.STUCK; p.phase = ssF(0f, 0.25f, k); p.bodyRot = 3f * sin(t * 2f); p.bodyX = 0.8f * sin(t * 55f); p.size = 1.08f; p.shadow = 0f }
                ph == PowerPhase.LAND -> { p.code = FrogRenderer.STUCK; p.aim = ssF(0f, 0.3f, k); p.mouthOpen = 1f; p.bodyRot = 24f * k; p.size = 1.08f - 0.08f * k; p.shadow = 0f }
                else -> { val b = (1f - k); p.squashY = 1f - 0.24f * (1f - ssF(0f, 0.2f, k)); p.squashX = 1f + 0.16f * (1f - ssF(0f, 0.2f, k)); p.headRot = 7f * sin(t * 7f) * b; p.lookX = 4f * sin(t * 12f) * b; p.lookY = 3f * kotlin.math.cos(t * 12f) * b; p.mouthOpen = 0.4f; p.armLRaise = 18f; p.armRRaise = 18f }
            } }
            "rain_party" -> { val sing = k in 0.3f..0.66f; p.dvSpell = if (k < 0.72f) 1f else 0f; if (p.dvSpell > 0f) { p.armRRaise = 58f; p.armRElbow = 34f } else { p.armLRaise = 100f + 12f * sin(t * 12f); p.armRRaise = 100f - 12f * sin(t * 12f); p.mouthOpen = 0.8f; p.bodyY += -9f * abs(sin(t * 8f)) }
                p.eyesHappy = 1f; p.dvPortal = if (sing) abs(sin(t * 4.7f)) else 0f; p.bodyRot += 5f * sin(t * 4.7f) }
            else -> Unit
        }
    }

    /** Two hops to his place (he never steps), and coming down if he was up in the air. */
    private fun hop(p: Pose, k: Float) { val a = abs(sin(k * 2f * Math.PI.toFloat())); p.bodyY = -20f * a; p.squashY = 0.92f + 0.16f * a; p.squashX = 1.06f - 0.1f * a; p.legLLift = 5f * a; p.legRLift = 5f * a; p.armLRaise = 24f + 30f * a; p.armRRaise = 24f + 30f * a; p.shadow = 1f - 0.3f * a }
    private fun drop(p: Pose, k: Float) { p.armLRaise = 80f * (1f - k); p.armRRaise = 80f * (1f - k); p.squashY = 1f + 0.08f * (1f - k); p.shadow = k; p.mouthOpen = 0.4f }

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
