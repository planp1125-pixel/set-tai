package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.BugCatchPower
import com.combo.monkeycompanion.brain.LightShowPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.NowYouSeeMePower
import com.combo.monkeycompanion.brain.PaintScreenPower
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.BugHunt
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
 * v10.129 Camo (id "chameleon"): an ORIGINAL cartoon chameleon who walks slowly round the edges of the screen. His skin is made of little boxes that light up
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
        WardrobeItem("branch", "His branch", defaultOn = false, note = "He stands on a little branch when he rests. He walks without it"),
        WardrobeItem("glass", "Glass body", defaultOn = true, note = "Now and then he turns see-through and hides in your wallpaper"),
    )
    override fun newRenderer() = ChameleonRenderer()
    override val powers: List<Superpower> by lazy { listOf(BugCatchPower, LightShowPower, NowYouSeeMePower, PaintScreenPower) }
    override val signaturePower: Superpower get() = BugCatchPower
    override val doubleTapTip: String get() = "Double-tap me. I'm hungry for colours! 🐞"

    /** What he wears while he rests, [TURN] seconds each (v10.130.2: mostly colours and lights, coloured glass now and then). */
    private val DAY = intArrayOf(ChameleonArt.RUN, ChameleonArt.GLASS, ChameleonArt.FULL, ChameleonArt.BLINK, ChameleonArt.GLASS_LIGHTS, ChameleonArt.RAINBOW, ChameleonArt.FILL, ChameleonArt.GLASS,
        ChameleonArt.COMET, ChameleonArt.MUSIC, ChameleonArt.FULL, ChameleonArt.GLASS_LIGHTS, ChameleonArt.MIDDLE, ChameleonArt.SPARKLE, ChameleonArt.GLASS, ChameleonArt.PULSE)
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
    private val POKED = listOf("Huh? You could see me? 😴", "*slowly opens his eyes* … Hi 👀")
    private val DANCE = listOf("Disco skin: ON! 🕺💡", "I am the dance floor! 🎶", "Lights, tail, action! 🌀")
    private val RANDOM = listOf("My eyes roll a lot. I'm not bored, I promise 👀", "I'm not lost. I'm blending in 🫥", "Today I feel… a little bit blue. Wait. Now yellow 💛",
        "Hide and seek champion, ten years running 🏆", "Slow is a style 😌", "Did you blink? I changed twice 🌈")
    private val FALL = listOf("My feet forgot to hold on! 😱", "Turning paaaale! 😵")
    private val LAND = listOf("Four feet, one landing 🦎", "Nobody saw that. I was glass 🫥")
    private val GRUMPY = listOf("This is my angry red 😤", "Both eyes are looking at you now 😠")
    private val HIDE = listOf("I am the wallpaper 🫥", "Shh… see-through mode 🤫")
    private val CLIMB = listOf("Sticky feet! Up we go 🦎", "Walls are just floors that stand up 😌", "Slow… and steady… 👣")
    private val HANG = listOf("The view is better upside down 🙃", "I can hold on like this all day 🦎")
    override val voice: LineVoice by lazy {
        SimpleVoice("chameleon", mapOf(Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND, Lines.GRUMPY to GRUMPY, Lines.HIDE to HIDE, Lines.CLIMB to CLIMB, Lines.HANG to HANG, Lines.TAIL to TICKLE))
    }

    /** How high above his feet he turns round when he walks up a wall in a power, in art units. */
    const val PIVOT = 82f
    /** How far one step cycle takes him on the screen, in dp (see ChameleonArt.STRIDE), so his feet don't slide. */
    private const val STEP_DP = ChameleonArt.STRIDE * 0.66f * com.combo.monkeycompanion.engine.CHAMELEON_DRAW_SCALE

    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.earWiggle = 0f; p.tailRot = 0f; p.tailSway = 0f; p.surf = 0f; p.visor = 0f; p.wand = 0f; p.hat = 0f
        p.dvAura = 0f; p.dvSpell = 0f; p.dvClone = 0f; p.dvSmoke = 0f; p.surfSpray = 0f; p.dvPortal = 0f; p.dvFire = 0f; p.bananas = 0f
        p.staff = 0f; p.staffGlow = 0f; p.frizz = 0f; p.skate = 0f; p.anger = 0f
        p.code = styleFor(s, t, w.has("lights"), w.has("glass"))
        if (w.has("branch") && s != MonkeyState.WALK && s != MonkeyState.POWER) p.dvFire = 1f
        p.phase = t * c.walkDp / STEP_DP   // runs on all the time, so his feet settle softly when he stops
        when (s) {
            MonkeyState.IDLE -> { p.bodyRot = 0f; p.bodyY = 0f; p.bodyX = 0f; p.headRot = 2.5f * sin(t * 1.6f); p.lookX = 0f; p.lookY = 0f; p.mouthOpen = 0f }
            MonkeyState.WALK -> walk(p, t * c.walkDp / STEP_DP)
            MonkeyState.WAVE -> { p.dvAura = 1f; p.headRot = -4f; p.mouthOpen = 0.6f; p.bodyRot = 0f }
            MonkeyState.DANCE -> { p.bodyRot = 0f; p.bodyY = 0f; p.bodyX = 0f; p.dvSpell = 0.55f; p.phase = t * 1.6f; p.dvClone = 0.5f + 0.5f * sin(t * 12f); p.headRot = 8f * sin(t * 6f + 0.6f); p.dvAura = (sin(t * 3f) * 1.6f).coerceIn(0f, 1f); p.mouthOpen = 0.5f }
            MonkeyState.SLEEP -> { p.headRot = 7f; p.dvClone = 1f }
            MonkeyState.POWER -> power(p, t, c)
            else -> Unit
        }
        if (s != MonkeyState.POWER) onFeet(p)
    }
    /** v10.130 he really steps: [turns] of the step cycle so far. His body stays level, his feet do the work. */
    private fun walk(p: Pose, turns: Float) { p.bodyY = 0f; p.bodyX = 0f; p.bodyRot = 0f; p.headRot = 0f; p.squashX = 1f; p.squashY = 1f; p.lookX = 0f; p.lookY = 0f; p.dvSpell = 1f; p.phase = turns }
    /** He keeps level and his tail off the floor in every shared pose. */
    fun onFeet(p: Pose) { p.bodyY = minOf(p.bodyY, 0f); p.bodyRot = p.bodyRot.coerceIn(-8f, 8f); p.headRot = p.headRot.coerceIn(-9f, 9f); p.skate = 0f }

    /** v10.130 the real little one does all of it, where he is; only bugs, lights and paint are drawn on the rest of the screen. */
    private fun power(p: Pose, t: Float, c: AnimContext) {
        val k = c.powerK; val leg = c.powerLeg; p.reset(); p.code = ChameleonArt.PLAIN
        if (c.powerPhase == PowerPhase.LAND) { p.code = ChameleonArt.FULL; p.mouthOpen = 0.4f; p.dvClone = if (k > 0.7f) 1f - (k - 0.7f) / 0.3f else 0f; return }   // off the wall, down to the floor
        when (c.power?.id) {
            "bug_catch" -> when {
                leg <= 1 && c.powerPhase == PowerPhase.FLY -> { walk(p, t * 1.9f); p.lookX = 3f; p.lookY = -3f }
                c.powerPhase == PowerPhase.DROOP -> {
                    p.code = BugHunt.style(k); p.headRot = BugHunt.nod(k); val i = BugHunt.cur(k); val u = BugHunt.part(k); val out = BugHunt.reach(k)
                    if (i >= 0) { p.lookX = 3f; p.lookY = -BugHunt.UP[i] / 22f; p.mouthOpen = if (u in 0.18f..0.72f) 0.9f else 0f; p.dvClone = 0.5f * out; p.eyesHappy = if (u > 0.74f) 1f else 0f; p.bodyX = -3f * out }
                    else if (k > BugHunt.END) { p.eyesHappy = 1f; p.mouthOpen = 0.6f; p.dvAura = 1f; p.headRot = -4f }
                }
                else -> { p.code = ChameleonArt.RAINBOW; p.eyesHappy = 1f; p.dvAura = 1f; p.mouthOpen = 0.6f }
            }
            "light_show" -> { p.code = if (k > 0.8f) ChameleonArt.PULSE else if ((k * 7f).toInt() % 2 == 0) ChameleonArt.MUSIC else ChameleonArt.RAINBOW
                p.dvSpell = 0.55f; p.phase = t * 1.7f; p.dvClone = 0.5f + 0.5f * sin(t * 13f); p.headRot = 8f * sin(t * 7f); p.dvAura = (sin(t * 3.5f) * 1.6f).coerceIn(0f, 1f); p.mouthOpen = 0.6f }
            "now_you_see_me" -> if (c.powerPhase == PowerPhase.DROOP) {
                val back = ((k - HERE) / 0.04f).coerceIn(0f, 1f)
                p.code = if (k < 0.03f) ChameleonArt.PLAIN else if (k < LIT) ChameleonArt.GLASS else ChameleonArt.RAINBOW
                p.fade = if (k < 0.5f) (1f - (k - 0.06f) / 0.07f).coerceIn(0f, 1f) else back; p.shadow = p.fade
                p.dvAura = if (k < 0.06f || k > LIT + 0.02f) 1f else 0f; p.mouthOpen = if (k > LIT) 0.9f else 0.3f
                if (k > LIT) { p.bodyY = -16f * abs(sin((k - LIT) * 34f)) * (1f - (k - LIT) / (1f - LIT)); p.eyesHappy = if (k > LIT + 0.07f) 1f else 0f }
            } else { p.code = ChameleonArt.RAINBOW; p.dvAura = 1f; p.mouthOpen = 0.5f }
            "paint_screen" -> { p.code = ChameleonArt.RAINBOW
                if (c.powerPhase == PowerPhase.FLY) { walk(p, t * 4.2f); p.mouthOpen = 0.5f; round(p, leg) } else { p.dvAura = 1f; p.eyesHappy = 1f; p.mouthOpen = 0.7f } }
            else -> Unit
        }
    }
    /** Where he shows himself again in "Now you see me", and when his lights go on (fractions). */
    const val HERE = 0.68f
    const val LIT = 0.76f
    /** Running round the screen: 1 floor, 2 up the right side, 3 along the top, 4 down the left side, 5 floor. Feet always on the edge. */
    private fun round(p: Pose, leg: Int) {
        val turn = when (leg) { 2 -> -90f; 3 -> -180f; 4 -> -270f; else -> 0f }; val a = Math.toRadians(turn.toDouble())
        p.flipS = sin(a).toFloat(); p.flipC = kotlin.math.cos(a).toFloat()
        when (leg) { 2 -> p.bodyX = 104f - PIVOT; 3 -> p.bodyY = -(118f - PIVOT); 4 -> p.bodyX = -(104f - PIVOT) }
    }

    /** Arriving: glass first, then all his lights switch on. Leaving: the other way round. */
    fun appear(p: Pose, k: Float, t: Float) { p.code = if (k < 0.45f) ChameleonArt.GLASS else ChameleonArt.RAINBOW; p.headRot = 4f * sin(t * 3f); p.mouthOpen = if (k > 0.5f) 0.5f else 0f }
    fun vanish(p: Pose, k: Float, t: Float) { p.code = if (k < 0.3f) ChameleonArt.RAINBOW else ChameleonArt.GLASS; p.headRot = 4f * sin(t * 3f) }

    override fun mapAction(a: BodyAction, w: Wear): BodyAction? = when (a) {
        BodyAction.CLIMB -> a   // v10.130 up the nearest side of the screen, on his own feet
        BodyAction.TAIL_HIDE -> BodyAction.HIDE
        else -> super.mapAction(a, w)
    }

    override fun identity(screen: String) = """
You ARE ${CharacterNames.CAMO}: a colour-changing chameleon who walks slowly round the edges of the screen, even up the sides and along the top. Your skin is made of little boxes that light up like serial lights, and sometimes you turn into clear glass and hide in the wallpaper. You have big rolling eyes. You live on your human's $screen (inside the PopPal app). You are not "an AI assistant"; you are this chameleon.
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
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your body. ${heroTags("you walk slowly on your four feet, also up the sides of the screen and along the top, you change colours all the time")}
Superpower: [power] = chameleon tricks (a long tongue that catches bugs of every colour, a light show on the whole screen, vanishing until only your eyes are left, painting the screen in rainbow boxes).
${w.describe()}
When your human asks you to move, DO it with the tag and say something fun in character.
"""
}
