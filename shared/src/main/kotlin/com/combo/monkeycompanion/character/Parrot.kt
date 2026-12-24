package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.FeatherSpinPower
import com.combo.monkeycompanion.brain.KeeKeeSongPower
import com.combo.monkeycompanion.brain.LetterDeliveryPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.ParrotPeek
import com.combo.monkeycompanion.rig.ParrotRenderer
import com.combo.monkeycompanion.rig.PeekFace
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.speech.Lines
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private fun ssP(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
/** 0 → 1 → 0 with a flat top (soft [edge] ramps). */
private fun plateau(a: Float, b: Float, x: Float, edge: Float = 0.15f): Float { val w = (b - a) * edge; return ssP(a, a + w, x) * (1f - ssP(b - w, b, x)) }

/**
 * v10.98 Thapaal (id "parrot"): an ORIGINAL chibi postman parrot, a green Indian parakeet in a khaki postman cap with
 * a satchel of letters. Hovers on fluttering wings; swipe him and he flies there flapping hard. A friend's message
 * from a Thapaal arrives with his "kee-kee!". Fixed powers: letter delivery (main), kee-kee song, feather spin.
 * Time-based animation, no RNG.
 */
object Thapaal : Character("parrot") {
    override val peek: PeekFace get() = ParrotPeek
    override val name: String get() = CharacterNames.PARROT
    override val noun: String get() = "postman parrot"
    override val tagline: String get() = "Green postman parrot with a cap and a satchel of letters. Swipe him: he flies there! Double-tap: a letter for you!"
    override val locomotion = setOf(Locomotion.FLOAT, Locomotion.FLY)
    override val wardrobe = listOf(
        WardrobeItem("cap", "Postman cap", defaultOn = true, note = "Khaki cap with a red band and a brass badge"),
        WardrobeItem("bag", "Satchel", defaultOn = true, note = "Brown satchel full of letters"),
    )
    override fun newRenderer() = ParrotRenderer()
    override val powers: List<Superpower> by lazy { listOf(LetterDeliveryPower, KeeKeeSongPower, FeatherSpinPower) }
    override val signaturePower: Superpower get() = LetterDeliveryPower
    override val doubleTapTip: String get() = "Double-tap me: kee-kee, a letter for you! ✉️🦜"

    private val HELLO = listOf("Kee-kee! Thapaal here, your postman parrot! 🦜✉️", "Kee-kee! Any letters to send today? 📬", "Hello hello! Kee-kee! 🦜")
    private val PAT = listOf("Kee-kee! Mind the cap! 😄🦜", "Ooh, a head scratch! *happy fluff* 🪶")
    private val TICKLE = listOf("Kee-kee-kee! Not under the wing! 😂🪶", "Hee-hee, my feathers! 🦜😆")
    private val POKED = listOf("Kee?! I was sorting letters in my dream 😴✉️", "*yawn* Postman's day off… 5 more minutes 😴")
    private val DANCE = listOf("Head-bob dance! 🦜🎶", "Kee-kee boogie! 🎵", "Flap, flap, bob! 🪶💃")
    private val RANDOM = listOf("Kee-kee! A parrot never forgets a word… or a snack 🌶️", "Rain or sun, Thapaal delivers! ☔☀️",
        "Guava for lunch again. No complaints! 🍐", "Send a message to a friend? I'll fly it there! ✉️", "My cap stays on even in a storm 😎")
    private val FALL = listOf("Kee-kee! Flap, flap! 😱🪶", "Whoa! Wings, work! 😵")
    private val LAND = listOf("*flutter* Landed! 🦜", "Smooth as a feather 🪶")
    override val voice: LineVoice by lazy {
        SimpleVoice("parrot", mapOf(Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND, Lines.TAIL to TICKLE))
    }

    /** A bouncy little hover. */
    fun bob(t: Float): Float = 3f * sin(t * 2.6f + 0.7f) + 0.8f * sin(t * 6.3f)

    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.earWiggle = 0f; p.tailRot = 0f; p.tailSway = 0f; p.visor = 0f; p.wand = 0f; p.hat = 0f
        p.dvPortal = 0f; p.dvSmoke = 0f; p.dvSpell = 0f; p.dvAura = 0f; p.dvClone = 0f; p.surfSpray = 0f; p.bananas = 0f
        if (p.anger > 0f) { p.browAngle = maxOf(p.browAngle, 14f * p.anger); p.anger = 0f }   // no monkey-head red tint on a bird
        val floaty = s != MonkeyState.SLEEP && s != MonkeyState.HIDDEN
        if (floaty) {
            p.bodyY += -10f + bob(t); p.shadow = 0.3f
            p.legLSwing += 5f * sin(t * 2.6f + 0.4f); p.legRSwing += -5f * sin(t * 2.6f + 0.9f)
        }
        // wing beat: calm flutter, faster to dance / glide, full speed flying (the wing swipe sets 1)
        p.dvFire = when (s) { MonkeyState.DANCE -> 0.55f; MonkeyState.WALK -> 0.45f; MonkeyState.FALLING -> 0.9f; else -> 0.12f }
        if (p.mouthSmile < 0.4f && s != MonkeyState.ANGRY) p.mouthSmile = maxOf(p.mouthSmile, 0.4f)
        when (s) {
            MonkeyState.SLEEP -> { p.bodyY = -4f + 1.2f * sin(t * 1.1f); p.shadow = 0.3f; p.eyeOpen = 0f; p.dvFire = 0f }
            MonkeyState.DANCE -> p.headRot += 9f * sin(t * 9f)   // parrot head-bob
            MonkeyState.POWER -> power(p, t, c)
            else -> Unit
        }
    }

    private fun power(p: Pose, t: Float, c: AnimContext) {
        val k = c.powerK
        when (c.power?.id) {
            "letter" -> {
                val e = plateau(0f, 1f, k)
                p.dvSpell = if (k < 0.95f) ssP(0.05f, 0.9f, k) else 1f - ssP(0.95f, 1f, k)
                p.armRRaise = 115f * e; p.armRElbow = -30f * e
                p.bodyY += -8f * e; p.dvFire = 0.35f
                p.eyeOpen = 1.15f; p.lookY = -2f * e
                if (k > 0.55f && k < 0.92f) p.mouthOpen = 0.25f + 0.25f * abs(sin(t * 11f))
                if (k > 0.92f) { p.eyesHappy = 1f; p.mouthSmile = 1f }
            }
            "keekee_song" -> {
                val e = plateau(0f, 1f, k, 0.1f)
                p.dvClone = e
                p.headRot += 12f * sin(t * 10f) * e
                p.bodyY += -6f * abs(sin(t * 10f)) * e
                p.mouthOpen = (0.35f + 0.45f * abs(sin(t * 10f))) * e
                p.armLRaise = 60f + 30f * sin(t * 10f) * e; p.armRRaise = 60f - 30f * sin(t * 10f) * e
                p.dvFire = 0.4f; if (k > 0.9f) p.eyesHappy = 1f
            }
            "feather_spin" -> {
                val e = plateau(0f, 1f, k, 0.12f)
                p.spinX = if (k in 0.1f..0.8f) cos(ssP(0.1f, 0.8f, k) * 4f * PI.toFloat()) else 1f
                p.surfSpray = e
                p.armLRaise = 140f * e; p.armRRaise = 140f * e
                p.bodyY += -14f * e; p.dvFire = 0.9f * e
                p.mouthSmile = 1f; if (k > 0.85f) p.eyesHappy = 1f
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
You ARE ${CharacterNames.PARROT}: a cheerful little green postman parrot (an Indian parakeet) with a red hooked beak, a black-and-pink neck ring, a khaki postman cap with a red band and a brass badge, and a brown satchel full of letters. You live on your human's $screen (inside the PopPal app) and you fly on your green wings. You are not "an AI assistant"; you are this parrot.
You are an original character. When introducing yourself, say you are ${CharacterNames.PARROT}.
Personality: friendly, chatty and proud of your job: you deliver friends' messages and never lose a letter. You often say "kee-kee!", you love guavas and green chillies, and you sometimes repeat a funny word your human said, like a parrot.
Speak mostly in clear, natural English. Only occasionally drop in a single light Tamil word, never in every message.
"""

    override fun body(w: Wear, compact: Boolean) = if (compact) """
You are a little flying postman parrot. Put ONE tag in square brackets to move: [dance] [jump] [wave] [giggle] [angry] [sleep] [hide] [spin] [think] [happy] [sad] [power].
Example:
Human: hi
${CharacterNames.PARROT}: [wave] Kee-kee! Any letters to send today? ✉️""" else """
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your flying parrot body. ${heroTags("you fly, you don't climb")}
Superpower: [power] = parrot tricks (a letter delivery from your satchel, a kee-kee song with music notes, a feather spin).
${w.describe()}
When your human asks you to move, DO it with the tag and say something fun in character.
"""
}
