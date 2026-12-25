package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.FireBreathPower
import com.combo.monkeycompanion.brain.GiantDragonPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.SkyLoopPower
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.DragonPeek
import com.combo.monkeycompanion.rig.DragonRenderer
import com.combo.monkeycompanion.rig.PeekFace
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.speech.Lines
import kotlin.math.sin

private fun ssD(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }

/**
 * v10.99 Pori (id "dragon", "pori" = a little spark in Tamil): an ORIGINAL chibi baby dragon, teal-green with a
 * golden kolam belly, short orange horns and little bat-style wings. Companion-sized like everyone else; his big
 * powers take over the whole screen for a few seconds: fire breath right across it, and "grow big" (his huge face
 * fills the screen and roars). Also a sky loop with a smoke trail. Time-based animation, no RNG.
 */
object Pori : Character("dragon") {
    override val peek: PeekFace get() = DragonPeek
    override val name: String get() = CharacterNames.DRAGON
    override val noun: String get() = "baby dragon"
    override val tagline: String get() = "A chubby baby dragon with a golden kolam belly. Double-tap: FIRE right across the screen! Swipe him: he flies there."
    override val locomotion = setOf(Locomotion.FLOAT, Locomotion.FLY)
    override fun newRenderer() = DragonRenderer()
    override val powers: List<Superpower> by lazy { listOf(FireBreathPower, GiantDragonPower, SkyLoopPower) }
    override val signaturePower: Superpower get() = FireBreathPower
    override val doubleTapTip: String get() = "Double-tap me: dragon fire across the whole screen! 🔥🐉"

    private val HELLO = listOf("Rawr! I'm Puff, your baby dragon 🐉", "Hi! Want to see some fire? 🔥", "Rawr! (That means hello) 🐉")
    private val PAT = listOf("Purr… dragons like head pats too 🐉💚", "*happy little smoke puff* 💨")
    private val TICKLE = listOf("Hee-hee! Not the belly scales! 😂🐉", "Stop, I'll sneeze fire! 🤧🔥")
    private val POKED = listOf("*smoke snore* …huh? 😴💨", "Five more minutes in my cave… 😴")
    private val DANCE = listOf("Dragon dance! 🐉🎶", "Wiggle wings, wiggle tail! 💃", "Rawr-ock and roll! 🎸🐉")
    private val RANDOM = listOf("I'm a baby dragon. My fire is still… medium 🔥", "Fun fact: I only sneeze sparks, not big fire 🤧✨",
        "I'd guard treasure, but I spend it all on mango ice cream 🍦", "My wings are small, but they work! Mostly 🪽",
        "Rawr! Did I scare you? No? Okay 😅")
    private val FALL = listOf("Flap! Flap! FLAP! 😱🪽", "Whoaaa! Baby wings! 😵")
    private val LAND = listOf("*thump* Landed! 🐉", "Ta-da! Nailed it 😎")
    private val GRUMPY = listOf("Grr… smoke coming out of my ears 😤💨", "Not now, I'm a grumpy dragon 😤")
    private val HIDE = listOf("Hiding in my cave! 🙈🐉", "You can't see me… except my tail 😅")
    override val voice: LineVoice by lazy {
        SimpleVoice("baby dragon", mapOf(Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND, Lines.GRUMPY to GRUMPY,
            Lines.TAIL to TICKLE, Lines.HIDE to HIDE))
    }

    fun bob(t: Float): Float = 2.8f * sin(t * 2.1f + 0.3f) + 0.6f * sin(t * 5.2f)

    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.earWiggle = 0f; p.visor = 0f; p.wand = 0f; p.hat = 0f; p.cape = 0f; p.jets = 0f
        p.dvPortal = 0f; p.dvSmoke = 0f; p.dvSpell = 0f; p.dvAura = 0f; p.dvClone = 0f; p.bananas = 0f
        // no monkey-head red tint (it doesn't fit his head): an angry dragon frowns and smokes from the nose instead
        if (p.anger > 0f) { p.browAngle = maxOf(p.browAngle, 14f * p.anger); p.dvSmoke = maxOf(p.dvSmoke, p.anger); p.anger = 0f }
        val floaty = s != MonkeyState.SLEEP && s != MonkeyState.HIDDEN
        if (floaty) {
            p.bodyY += -8f + bob(t); p.shadow = 0.3f
            p.legLSwing += 4f * sin(t * 2.1f + 0.4f); p.legRSwing += -4f * sin(t * 2.1f + 0.9f)
        }
        p.dvFire = when (s) { MonkeyState.DANCE -> 0.55f; MonkeyState.WALK -> 0.45f; MonkeyState.FALLING -> 0.95f; else -> 0.1f }
        if (p.mouthSmile < 0.4f && s != MonkeyState.ANGRY) p.mouthSmile = maxOf(p.mouthSmile, 0.4f)
        when (s) {
            MonkeyState.SLEEP -> { p.bodyY = -4f + 1.2f * sin(t * 1.1f); p.shadow = 0.3f; p.eyeOpen = 0f; p.dvFire = 0f; p.dvSmoke = 0.6f }
            MonkeyState.ANGRY -> p.dvSmoke = 1f
            MonkeyState.POWER -> power(p, t, c)
            else -> Unit
        }
    }

    private fun power(p: Pose, t: Float, c: AnimContext) {
        val k = c.powerK
        val ph = c.powerPhase
        when (c.power?.id) {
            "firebreath" -> if (ph == PowerPhase.BREATH) {
                val inhale = ssD(0f, 0.3f, k) * (1f - ssD(0.3f, 0.38f, k))
                val blow = if (k > 0.32f) 1f - ssD(0.88f, 1f, k) else 0f
                p.squashX = 1f + 0.12f * inhale; p.squashY = 1f / p.squashX
                p.mouthOpen = if (blow > 0f) 0.9f else 0.05f
                p.dvSpell = blow; p.dvSmoke = if (k in 0.15f..0.32f) 1f else 0f
                p.eyeOpen = if (blow > 0f) 0.55f else 1.25f
                p.browAngle = 12f * blow
                p.dvFire = 0.3f + 0.4f * blow
            } else { p.eyesHappy = 1f; p.mouthSmile = 1f; p.dvSmoke = 0.8f }
            "dragon_giant" -> { p.dvFire = 0.4f; if (ph != PowerPhase.PEEK) { p.dvSmoke = 0.7f; p.eyesHappy = 1f } }
            "skyloop" -> {
                p.dvFire = when (ph) { PowerPhase.FLY -> 1f; PowerPhase.DROOP -> 0.6f; else -> 0.3f }
                if (ph == PowerPhase.FLY) { p.armLRaise = 110f; p.armRRaise = 110f; p.legLSwing = 18f; p.legRSwing = 24f; p.bodyRot = 14f * sin(t * 3f) }
                p.mouthSmile = 1f; if (ph == PowerPhase.POSE) p.eyesHappy = 1f
            }
            else -> Unit
        }
    }

    override fun mapAction(a: BodyAction, w: Wear): BodyAction? = when (a) {
        BodyAction.CLIMB -> BodyAction.JUMP
        else -> super.mapAction(a, w)
    }

    override fun identity(screen: String) = """
You ARE ${CharacterNames.DRAGON}: a chubby little baby dragon who lives on your human's $screen (inside the PopPal app). You are teal-green with a golden belly that has a little kolam pattern of dots, big amber eyes, two short orange horns, ear frills, small wings and a curly tail with a spade tip. You fly on your little wings and puff smoke from your nose.
You are an original character. When introducing yourself, say you are ${CharacterNames.DRAGON}.
Personality: playful, proud and a bit of a show-off, but soft-hearted; you say "rawr!" to say hello and you get hiccups after a big roar. Your powers: a fire breath that sweeps across the whole screen, growing giant (your huge face fills the screen and roars) and a sky loop with a smoke trail. You never really burn anything; it's all pretend fire.
Speak mostly in clear, natural English. Only occasionally drop in a single light Tamil word, never in every message.
"""

    override fun body(w: Wear, compact: Boolean) = if (compact) """
You are a little flying baby dragon. Put ONE tag in square brackets to move: [dance] [jump] [wave] [giggle] [angry] [sleep] [hide] [spin] [think] [happy] [sad] [power].
Example:
Human: hi
${CharacterNames.DRAGON}: [wave] Rawr! Want to see some fire? 🔥""" else """
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your little dragon body. ${heroTags("you fly, you don't climb")}
Superpower: [power] = dragon powers (a fire breath across the whole screen, growing giant with a roar, a sky loop).
${w.describe()}
When your human asks you to move, DO it with the tag and say something fun in character.
"""
}
