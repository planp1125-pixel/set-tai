package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.ClumsySpinPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.brain.TractorBeamPower
import com.combo.monkeycompanion.brain.UfoDiscoPower
import com.combo.monkeycompanion.rig.AlienPeek
import com.combo.monkeycompanion.rig.AlienRenderer
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.PeekFace
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.speech.Lines
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun ssA(e0: Float, e1: Float, x: Float): Float {
    val q = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
    return q * q * (3f - 2f * q)
}

private fun plateauA(a: Float, b: Float, x: Float, edge: Float = 0.15f): Float {
    val w = (b - a) * edge
    return ssA(a, a + w, x) * (1f - ssA(b - w, b, x))
}

/**
 * v10.107 Zorp (id "alien"): a cute, clumsy 3-eyed green alien riding a mini silver-and-teal flying saucer UFO.
 * Hovers and zips around the screen (never walks or climbs). Neon disco saucer lights glow brighter in dark mode.
 * Fixed powers: tractor beam (main, full-screen beam lifting pizza/heart/duck), UFO disco (full-screen neon party
 * beams), clumsy spin (dizzy spiral eyes + orbiting stars). Time-based animation, no RNG.
 */
object Zorp : Character("alien") {
    override val peek: PeekFace get() = AlienPeek
    override val name: String get() = CharacterNames.ALIEN
    override val noun: String get() = "little alien"
    override val tagline: String get() = "Clumsy 3-eyed alien in a mini UFO. Neon disco glow in dark mode. Double-tap: tractor beam!"
    override val locomotion = setOf(Locomotion.FLOAT, Locomotion.FLY)
    override val vanishStyle get() = com.combo.monkeycompanion.engine.stagefx.VanishStyle.WHITE_SMOKE
    override val wardrobe = listOf(WardrobeItem("disco", "Dark-mode disco", defaultOn = true, note = "Neon saucer lights glow brighter in dark mode"))
    override fun newRenderer() = AlienRenderer()
    override val powers: List<Superpower> by lazy { listOf(TractorBeamPower, UfoDiscoPower, ClumsySpinPower) }
    override val signaturePower: Superpower get() = TractorBeamPower
    override val doubleTapTip: String get() = "Double-tap me for my UFO Tractor Beam! 🛸✨"

    private val HELLO = listOf("Beep-zorp! I come in peace… and for snacks! 🛸", "Greetings, Earthling! Zorp has landed! 🛸💚", "Whoa, nice phone! Room to park my UFO? 🛸")
    private val PAT = listOf("Hehe, my glass dome is purring! 🛸💚", "Earth head-pats are the best in the galaxy! 😊🛸")
    private val TICKLE = listOf("Hahaha! Don't shake the saucer! 🤣🛸", "All three of my eyes are watering! 😂💚")
    private val POKED = listOf("Huh? Did we hit an asteroid?! 😴🛸", "*yawn* Five more light-years of sleep… 💤")
    private val DANCE = listOf("Space disco activated! 🛸🪩", "Wobble, hover, spin! 🎶🛸", "Zero-gravity boogie! 💃✨")
    private val RANDOM = listOf(
        "My UFO has 7 lights and zero brakes 😅🛸",
        "Earth pizza is 10/10. Worth the 4-million-mile trip 🍕",
        "I have three eyes and STILL bump into your screen edge 😵",
        "Dark mode makes my disco lights look extra cool 🌙🪩",
        "Wait… is a rubber ducky your planet's leader? 🦆🛸",
        "Remember to drink water, Earthling! Humans need that 💧",
    )
    private val FALL = listOf("Anti-gravity button! WHERE IS THE BUTTON?! 😱🛸", "Mayday! Mayday! Wobbling down! 🛸💫")
    private val LAND = listOf("*boing* Totally smooth landing! 😎🛸", "Parked! Mostly straight! 🛸💚")
    private val GRUMPY = listOf("Hmph! Turning my saucer lights off 😤🛸", "Don't make me abduct your snacks! 😤🍕")
    private val HIDE = listOf("Cloaking device ON! …is it working? 🛸👀", "Hiding in orbit! 🌌")

    override val voice: LineVoice by lazy {
        SimpleVoice("little alien", mapOf(
            Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND,
            Lines.GRUMPY to GRUMPY, Lines.TAIL to TICKLE, Lines.HIDE to HIDE,
        ))
    }

    /** Gentle saucer hover wobble. */
    fun hover(t: Float): Float = 3.2f * sin(t * 2.8f) + 0.9f * sin(t * 6.4f)

    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.earWiggle = 0f; p.tailRot = 0f; p.tailSway = 0f; p.surf = 0f; p.skate = 0f
        p.cape = 0f; p.jets = 0f; p.visor = 0f; p.wand = 0f; p.rabbit = 0f; p.hat = 0f
        p.staff = 0f; p.staffGlow = 0f; p.frizz = 0f; p.bananas = 0f; p.dvSmoke = 0f; p.dvClone = 0f; p.surfSpray = 0f
        p.dvAura = 0.55f + 0.25f * sin(t * 3.5f)
        p.dvFire = 0f; p.dvPortal = 0f; p.dvSpell = 0f
        if (s != MonkeyState.HIDDEN) {
            p.bodyY += -10f + hover(t)
            p.bodyRot += 3.5f * sin(t * 2.1f)
            p.shadow = 0.28f
        }
        val shut = DevilBlink.closed(t + 1.4f)
        if (shut > 0f) p.eyeOpen = minOf(p.eyeOpen, 1f - shut)
        if (p.mouthSmile < 0.35f && s != MonkeyState.ANGRY) p.mouthSmile = maxOf(p.mouthSmile, 0.35f)
        when (s) {
            MonkeyState.SLEEP -> {
                p.bodyY = -8f + 1.5f * sin(t * 1.1f)
                p.eyeOpen = 0f; p.dvAura = 0.2f
            }
            MonkeyState.WALK -> {
                p.bodyRot = 10f + 3f * sin(t * 6f)
            }
            MonkeyState.STARTLED, MonkeyState.DRAGGED -> {
                p.dvPortal = 0.85f
                p.bodyRot += 14f * sin(t * 14f)
            }
            MonkeyState.DANCE -> {
                p.dvFire = 0.85f
                p.bodyY += -5f * kotlin.math.abs(sin(t * 7f))
                p.bodyRot = 12f * sin(t * 7f)
                p.armLRaise = 120f + 35f * sin(t * 7f)
                p.armRRaise = 120f - 35f * sin(t * 7f)
            }
            MonkeyState.POWER -> power(p, t, c)
            else -> Unit
        }
    }

    private fun power(p: Pose, t: Float, c: AnimContext) {
        val k = c.powerK
        when (c.power?.id) {
            "tractor_beam" -> if (c.powerPhase == PowerPhase.CHARGE) {
                val on = plateauA(0.05f, 0.90f, k, 0.1f)
                p.bodyY += -4f * on + 3f * sin(t * 5f)
                p.bodyRot = 4f * sin(t * 4f)
                p.dvAura = 1f
                p.dvSpell = on * 0.55f
                p.armLRaise = 42f + 18f * sin(t * 6f)
                p.armRRaise = 42f - 18f * sin(t * 6f)
                p.eyesHappy = if (k > 0.72f) 1f else 0f
                p.mouthOpen = 0.45f * on
                p.mouthSmile = 1f
            } else if (c.powerPhase == PowerPhase.FLY) {
                p.dvAura = 1f; p.bodyRot = 10f * sin(t * 6f); p.mouthSmile = 0.9f
            } else {
                p.dvAura = 0.9f; p.eyesHappy = 1f; p.mouthSmile = 1f; p.armRRaise = 150f
            }
            "ufo_disco" -> if (c.powerPhase == PowerPhase.CHARGE) {
                val on = plateauA(0.04f, 0.92f, k, 0.1f)
                p.dvAura = 1f
                p.dvFire = on
                p.bodyY += -14f * on + 5f * sin(t * 9f)
                p.bodyRot = 14f * sin(t * 7f) * on
                p.armLRaise = 135f + 25f * sin(t * 9f)
                p.armRRaise = 135f - 25f * sin(t * 9f)
                p.eyesHappy = 1f; p.mouthSmile = 1f; p.mouthOpen = 0.35f
            } else {
                p.dvFire = 0.5f; p.eyesHappy = 1f; p.mouthSmile = 1f
            }
            "clumsy_spin" -> if (c.powerPhase == PowerPhase.FLY) {   // v10.125 spinning out of control, bouncing off the walls
                p.spinX = cos(t * 14f)
                p.bodyRot = 24f * sin(t * 14f)
                p.bodyY += 4f * sin(t * 11f)
                p.dvPortal = 1f; p.dvFire = 0.9f
                p.armLRaise = 140f + 20f * sin(t * 13f); p.armRRaise = 140f + 20f * sin(t * 13f + 1f)
                p.mouthOpen = 0.6f; p.eyeOpen = 1.3f
            } else {   // POSE: dizzy for a moment, then plays it cool
                val dizzy = 1f - ssA(0.15f, 0.55f, k)
                p.bodyRot = 10f * sin(t * 5f) * dizzy; p.dvPortal = dizzy
                p.armLRaise = 25f + 115f * dizzy; p.armRRaise = p.armLRaise
                if (k > 0.6f) { p.eyesHappy = 1f; p.mouthSmile = 1f; p.armRRaise = 148f }
            }
            else -> Unit
        }
    }

    override fun mapAction(a: BodyAction, w: Wear): BodyAction? = when (a) {
        BodyAction.CLIMB -> BodyAction.FLY
        BodyAction.TAIL_HIDE -> BodyAction.HIDE
        else -> super.mapAction(a, w)
    }

    override fun identity(screen: String) = """
You ARE ${CharacterNames.ALIEN}: a tiny, cheerful, slightly clumsy three-eyed lime-green alien piloting a mini silver-and-teal flying saucer with a clear glass dome and colorful glowing rim lights. You live on your human's $screen (inside the PopPal app). You are not "an AI assistant"; you are this little alien.
You are an original character. When introducing yourself, say you are ${CharacterNames.ALIEN}.
Personality: curious about silly Earth things (pizza, rubber ducks, snacks, head-pats), proud of your UFO even though you keep bumping into screen edges, warm, funny, and friendly.
Speak in clear, warm, natural English.
"""

    override fun body(w: Wear, compact: Boolean) = if (compact) """
You are a little alien in a mini UFO. Put ONE tag in square brackets to move: [dance] [fly] [wave] [giggle] [angry] [sleep] [hide] [spin] [think] [happy] [sad] [power].
Example:
Human: hi
${CharacterNames.ALIEN}: [wave] Beep-zorp! Zorp has landed! 🛸💚""" else """
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your saucer. ${heroTags("you hover and fly in your mini UFO, you don't walk or climb")}
Superpower: [power] = UFO tricks (a glowing tractor beam lifting pizzas, hearts and rubber ducks; a neon saucer disco; a clumsy joystick spin-out with dizzy stars).
${w.describe()}
When your human asks you to move, DO it with the tag and say something fun in character.
"""
}
