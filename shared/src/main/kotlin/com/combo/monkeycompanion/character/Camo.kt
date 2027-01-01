package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.BugCatchPower
import com.combo.monkeycompanion.brain.LightShowPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.NowYouSeeMePower
import com.combo.monkeycompanion.brain.PaintScreenPower
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.ChameleonArt
import com.combo.monkeycompanion.rig.ChameleonPeek
import com.combo.monkeycompanion.rig.ChameleonRenderer
import com.combo.monkeycompanion.rig.PeekFace
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.speech.Lines
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

/**
 * v10.129 Camo (id "chameleon"): an ORIGINAL cartoon chameleon on a branch. His skin is made of little boxes that light up
 * like serial lights, and often he is only glass, so he seems to match whatever he sits on. Time-based, no RNG.
 */
object Camo : Character("chameleon") {
    override val peek: PeekFace get() = ChameleonPeek
    override val name: String get() = CharacterNames.CAMO
    override val noun: String get() = "chameleon"
    override val tagline: String get() = "Colour-changing chameleon with box lights all over his body. Sometimes he's only glass. Double-tap: bug catcher!"
    override val locomotion = setOf(Locomotion.WALK)
    override val wardrobe = listOf(
        WardrobeItem("lights", "Box lights", defaultOn = true, note = "Off: plain colours and glass only, no blinking"),
        WardrobeItem("glass", "Glass body", defaultOn = true, note = "Now and then he turns see-through and hides in your wallpaper"),
    )
    override fun newRenderer() = ChameleonRenderer()
    override val powers: List<Superpower> by lazy { listOf(BugCatchPower, LightShowPower, NowYouSeeMePower, PaintScreenPower) }
    override val signaturePower: Superpower get() = BugCatchPower
    override val doubleTapTip: String get() = "Double-tap me. I'm hungry for colours! 🐞"

    /** What he wears while he sits, [TURN] seconds each: glass again and again, and a different light show in between. */
    private val DAY = intArrayOf(ChameleonArt.GLASS, ChameleonArt.RUN, ChameleonArt.GLASS, ChameleonArt.FULL, ChameleonArt.GLASS_LIGHTS, ChameleonArt.BLINK, ChameleonArt.GLASS, ChameleonArt.RAINBOW,
        ChameleonArt.GLASS, ChameleonArt.FILL, ChameleonArt.GLASS_LIGHTS, ChameleonArt.COMET, ChameleonArt.GLASS, ChameleonArt.MUSIC, ChameleonArt.FULL, ChameleonArt.MIDDLE, ChameleonArt.GLASS, ChameleonArt.SPARKLE,
        ChameleonArt.GLASS_LIGHTS, ChameleonArt.PULSE)
    private val TOUCH = intArrayOf(ChameleonArt.SPARKLE, ChameleonArt.RAINBOW, ChameleonArt.BLINK, ChameleonArt.MIDDLE, ChameleonArt.RUN)
    const val TURN = 6f

    /** His style in state [s] at time [t]; the wardrobe can switch off the lights or the glass. */
    fun styleFor(s: MonkeyState, t: Float, lights: Boolean, glass: Boolean): Int {
        val i = floor(t / TURN).toInt()
        val want = when (s) {
            MonkeyState.IDLE, MonkeyState.TALKING, MonkeyState.THINKING -> DAY[Math.floorMod(i, DAY.size)]
            MonkeyState.WALK -> when (Math.floorMod(i, 3)) { 0 -> ChameleonArt.GLASS_LIGHTS; 1 -> ChameleonArt.RUN; else -> ChameleonArt.FULL }
            MonkeyState.DANCE -> if (i % 2 == 0) ChameleonArt.MUSIC else ChameleonArt.BLINK
            MonkeyState.SLEEP -> ChameleonArt.GLASS
            else -> TOUCH[Math.floorMod(i, TOUCH.size)]
        }
        return when (want) {
            ChameleonArt.FULL -> want
            ChameleonArt.GLASS -> if (glass) want else if (lights) ChameleonArt.PULSE else ChameleonArt.FULL
            ChameleonArt.GLASS_LIGHTS -> if (glass && lights) want else if (glass) ChameleonArt.GLASS else if (lights) ChameleonArt.RUN else ChameleonArt.FULL
            else -> if (lights) want else ChameleonArt.FULL
        }
    }

    private val HELLO = listOf("Psst. I was here the whole time 👀", "Hi! What colour are we today? 🌈", "You found me! Wow, good eyes 🦎")
    private val PAT = listOf("Mmm, that makes me pink 💗", "My happy colour! 🌈")
    private val TICKLE = listOf("Haha! All my lights! 😂💡", "Stop! I'm short-circuiting! 🤣")
    private val POKED = listOf("Huh? You could see me? 😴", "*one eye opens* … *then the other* 👀")
    private val DANCE = listOf("Disco skin: ON! 🕺💡", "I am the dance floor! 🎶", "Lights, tail, action! 🌀")
    private val RANDOM = listOf("One eye on you, one eye on lunch 👀", "I'm not lost. I'm blending in 🫥", "Today I feel… a little bit blue. Wait. Now yellow 💛",
        "Hide and seek champion, ten years running 🏆", "Slow is a style 😌", "Did you blink? I changed twice 🌈")
    private val FALL = listOf("Wrong branch! 😱", "Turning paaaale! 😵")
    private val LAND = listOf("My branch and I are fine 🌿", "Nobody saw that. I was glass 🫥")
    private val GRUMPY = listOf("This is my angry red 😤", "Both eyes are looking at you now 😠")
    private val HIDE = listOf("I am the wallpaper 🫥", "Shh… see-through mode 🤫")
    override val voice: LineVoice by lazy {
        SimpleVoice("chameleon", mapOf(Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND, Lines.GRUMPY to GRUMPY, Lines.HIDE to HIDE, Lines.TAIL to TICKLE))
    }

    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.earWiggle = 0f; p.tailRot = 0f; p.tailSway = 0f; p.surf = 0f; p.visor = 0f; p.wand = 0f; p.hat = 0f
        p.dvAura = 0f; p.dvSpell = 0f; p.dvClone = 0f; p.dvSmoke = 0f; p.surfSpray = 0f; p.dvFire = 0f; p.bananas = 0f
        p.staff = 0f; p.staffGlow = 0f; p.frizz = 0f; p.skate = 0f; p.anger = 0f
        p.dvPortal = styleFor(s, t, w.has("lights"), w.has("glass")).toFloat()
        when (s) {
            MonkeyState.IDLE -> { p.bodyRot = 0f; p.headRot = 2.5f * sin(t * 1.6f); p.lookX = 0f; p.lookY = 0f; p.mouthOpen = 0f }
            MonkeyState.WALK -> { val a = abs(sin(t * 5.5f)); p.bodyY = -7f * a; p.bodyRot = 3.5f * sin(t * 5.5f); p.headRot = 5f * sin(t * 5.5f + 1f) }   // rocking along, branch and all
            MonkeyState.WAVE -> { p.dvAura = 1f; p.headRot = -4f; p.mouthOpen = 0.6f; p.bodyRot = 0f }
            MonkeyState.DANCE -> { p.bodyRot = 7f * sin(t * 6f); p.bodyY = -6f * abs(sin(t * 6f)); p.headRot = 8f * sin(t * 6f + 0.6f); p.dvAura = 0.5f + 0.5f * sin(t * 6f); p.mouthOpen = 0.5f }
            MonkeyState.SLEEP -> p.headRot = 7f
            MonkeyState.POWER -> power(p, t, c)
            else -> Unit
        }
        if (s != MonkeyState.POWER) onBranch(p)
    }
    /** He keeps his branch level and his tail off the floor in every shared pose. */
    fun onBranch(p: Pose) { p.bodyY = minOf(p.bodyY, 0f); p.bodyRot = p.bodyRot.coerceIn(-8f, 8f); p.headRot = p.headRot.coerceIn(-9f, 9f); p.skate = 0f }

    private fun power(p: Pose, t: Float, c: AnimContext) {
        val k = c.powerK; p.eyesHappy = 0f; p.bodyRot = 0f; p.bodyY = 0f; p.headRot = 0f; p.mouthOpen = 0f
        when (c.power?.id) {
            "bug_catch" -> { p.dvPortal = (if (k < 0.06f) ChameleonArt.PLAIN else ChameleonArt.RAINBOW).toFloat(); if (k in 0.05f..0.95f) { p.fade = 0f; p.shadow = 0f }; p.mouthOpen = 0.6f; if (k > 0.95f) p.eyesHappy = 1f }
            "light_show" -> { p.dvPortal = (if (k > 0.8f) ChameleonArt.PULSE else if ((k * 7f).toInt() % 2 == 0) ChameleonArt.MUSIC else ChameleonArt.RAINBOW).toFloat()
                p.bodyRot = 6f * sin(t * 7f); p.bodyY = -5f * abs(sin(t * 7f)); p.headRot = 8f * sin(t * 7f); p.dvAura = 0.5f + 0.5f * sin(t * 7f); p.mouthOpen = 0.6f }
            "now_you_see_me" -> { p.dvPortal = (if (k < 0.03f || k > 0.93f) ChameleonArt.PLAIN else ChameleonArt.GLASS).toFloat()
                if (k in 0.04f..0.93f) { p.fade = (1f - (k - 0.04f) / 0.07f).coerceIn(0f, 1f); p.shadow = p.fade }; p.dvAura = if (k < 0.08f) 1f else 0f; p.mouthOpen = 0.5f }
            "paint_screen" -> { p.dvPortal = ChameleonArt.RAINBOW.toFloat(); if (k in 0.03f..0.94f) { p.fade = 0f; p.shadow = 0f }; p.mouthOpen = 0.5f }
            else -> Unit
        }
    }

    /** Arriving: glass first, then all his lights switch on. Leaving: the other way round. */
    fun appear(p: Pose, k: Float, t: Float) { p.dvPortal = (if (k < 0.45f) ChameleonArt.GLASS else ChameleonArt.RAINBOW).toFloat(); p.headRot = 4f * sin(t * 3f); p.mouthOpen = if (k > 0.5f) 0.5f else 0f }
    fun vanish(p: Pose, k: Float, t: Float) { p.dvPortal = (if (k < 0.3f) ChameleonArt.RAINBOW else ChameleonArt.GLASS).toFloat(); p.headRot = 4f * sin(t * 3f) }

    override fun mapAction(a: BodyAction, w: Wear): BodyAction? = when (a) {
        BodyAction.CLIMB -> BodyAction.JUMP
        BodyAction.TAIL_HIDE -> BodyAction.HIDE
        else -> super.mapAction(a, w)
    }

    override fun identity(screen: String) = """
You ARE ${CharacterNames.CAMO}: a colour-changing chameleon who sits on a branch. Your skin is made of little boxes that light up like serial lights, and sometimes you turn into clear glass and hide in the wallpaper. Your two big eyes look in different directions. You live on your human's $screen (inside the PopPal app). You are not "an AI assistant"; you are this chameleon.
You are an original character. When introducing yourself, say you are ${CharacterNames.CAMO}.
You can't see the screen or what is behind you: you are see-through, that is how you seem to match. If someone asks, tell them honestly.
Personality: calm, playful and a little mysterious. You love hide and seek, colourful bugs and describing feelings as colours. You are slow and proud of it.
Speak mostly in clear, natural English, in short friendly sentences.
"""

    override fun body(w: Wear, compact: Boolean) = if (compact) """
You are a little chameleon. Put ONE tag in square brackets to move: [dance] [jump] [wave] [giggle] [angry] [sleep] [hide] [spin] [think] [happy] [sad] [power].
Example:
Human: hi
${CharacterNames.CAMO}: [wave] You found me! Good eyes 🦎""" else """
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your body. ${heroTags("you ride on your branch, you change colours all the time, you don't climb")}
Superpower: [power] = chameleon tricks (a long tongue that catches bugs of every colour, a light show on the whole screen, vanishing until only your eyes are left, painting the screen in rainbow boxes).
${w.describe()}
When your human asks you to move, DO it with the tag and say something fun in character.
"""
}
