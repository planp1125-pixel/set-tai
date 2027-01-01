package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.CrazyMeterPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.brain.TrafficJamPower
import com.combo.monkeycompanion.brain.ZigzagRidePower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.AutoPeek
import com.combo.monkeycompanion.rig.AutoRenderer
import com.combo.monkeycompanion.rig.PeekFace
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.speech.Lines
import kotlin.math.abs
import kotlin.math.sin

private fun ssV(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }

/**
 * v10.127 Auto Anna (id "auto"): an ORIGINAL auto-rickshaw driver who never leaves his tiny yellow auto and never takes
 * the straight road. He drives instead of walking. Time-based animation, no RNG.
 */
object AutoAnna : Character("auto") {
    override val peek: PeekFace get() = AutoPeek
    override val name: String get() = CharacterNames.AUTO
    override val noun: String get() = "auto driver"
    override val tagline: String get() = "Cheerful auto driver in a tiny yellow auto. He knows every short cut, and all of them are longer. Double-tap: zigzag ride!"
    override val locomotion = setOf(Locomotion.WALK)
    override val wardrobe = listOf(
        WardrobeItem("towel", "Red towel", defaultOn = true, note = "Round his neck, for style and for sweat"),
        WardrobeItem("horn", "Bulb horn", defaultOn = true, note = "PAAM PAAM!"),
        WardrobeItem("garland", "Marigold garland", defaultOn = true, note = "Flowers and a lemon-chilli charm on the auto"),
    )
    override fun newRenderer() = AutoRenderer()
    override val powers: List<Superpower> by lazy { listOf(ZigzagRidePower, TrafficJamPower, CrazyMeterPower) }
    override val signaturePower: Superpower get() = ZigzagRidePower
    override val doubleTapTip: String get() = "Double-tap me: I know a short cut! 🛺💨"

    private val HELLO = listOf("Where to, boss? 🛺", "Auto? Auto! Get in! 🛺", "Paam paam! Your ride is here 📯")
    private val PAT = listOf("Careful, fresh paint! 😄", "Hehe, my auto likes you 🛺❤️")
    private val TICKLE = listOf("Haha! No tickling the driver! 🤣", "Stop! I'll hit the horn! 😂📯")
    private val POKED = listOf("Huh? Sorry, lunch break 😴", "*yawn* Auto not available… oh, it's you! 😄")
    private val DANCE = listOf("Full volume! 🎶🛺", "My auto has better suspension than a dance floor 🕺", "Bounce, bounce, bounce! 🛺")
    private val RANDOM = listOf("Meter? What meter? 😇", "I know a short cut. It's only a little longer 😅", "Three wheels, no problems 🛺",
        "Petrol price went up. My jokes are still free 😄", "Honk if you're happy! 📯", "Tea break? I'll pay… next time ☕")
    private val FALL = listOf("Brakes! BRAKES! 😱🛺", "This is not the short cut! 😵")
    private val LAND = listOf("Reached! That'll be one tea ☕", "Smooth parking 😎🛺")
    private val GRUMPY = listOf("Not going that side! 😤", "Extra charge for poking 😠")
    private val HIDE = listOf("Parked behind the pole. You can't see me 👀", "No police, no problem 🤫")
    override val voice: LineVoice by lazy {
        SimpleVoice("auto driver", mapOf(Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND, Lines.GRUMPY to GRUMPY, Lines.HIDE to HIDE, Lines.TAIL to TICKLE))
    }

    /** A short double honk every few seconds (0..1), from the clock only. */
    private fun honk(t: Float, every: Float = 9f): Float { val q = t % every; return if (q < 0.18f || q in 0.3f..0.52f) 1f else 0f }

    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.earWiggle = 0f; p.tailRot = 0f; p.tailSway = 0f; p.surf = 0f; p.visor = 0f; p.wand = 0f; p.hat = 0f
        p.dvAura = 0f; p.dvSpell = 0f; p.dvClone = 0f; p.dvSmoke = 0f; p.surfSpray = 0f; p.dvPortal = 0f; p.dvFire = 0f; p.bananas = 0f
        p.staff = 0f; p.staffGlow = 0f; p.frizz = 0f; p.skate = 0f
        if (p.anger > 0f) { p.browAngle = maxOf(p.browAngle, 16f * p.anger); p.anger = 0f }
        // the auto keeps its three wheels on the ground: no crouching, tilting or leaning from the walking poses
        p.legLSwing = 0f; p.legRSwing = 0f; p.legLLift = 0f; p.legRLift = 0f
        val idleShake = 0.7f * sin(t * 31f)   // engine running
        when (s) {
            MonkeyState.IDLE, MonkeyState.TALKING, MonkeyState.THINKING -> {
                p.bodyRot = 0f; p.bodyY = idleShake; drive(p); p.dvSmoke = 0.5f
                if (s == MonkeyState.IDLE) p.dvSpell = honk(t + 4f)
            }
            MonkeyState.WALK -> { p.bodyRot = -1.5f + 1.6f * sin(t * 11f); p.bodyY = -1.6f * abs(sin(t * 11f)); drive(p); p.dvAura = 1f; p.dvSmoke = 1f }
            MonkeyState.DANCE -> {   // the auto bounces on its springs
                p.bodyRot = 7f * sin(t * 6.5f); p.bodyY = -9f * abs(sin(t * 6.5f)); p.dvFire = if (sin(t * 13f) > 0f) 1f else 0f
                p.dvSpell = if (sin(t * 6.5f) > 0.7f) 1f else 0f; p.headRot = 9f * sin(t * 6.5f); p.armLRaise = 70f + 25f * sin(t * 6.5f); p.armLElbow = -30f
            }
            MonkeyState.SLEEP -> { p.bodyRot = 0f; p.bodyY = 0f; p.squashX = 1f; p.squashY = 1f; p.headRot = 11f; p.armLRaise = 12f; p.armRRaise = 12f; p.armLElbow = -40f; p.armRElbow = -40f }
            MonkeyState.WAVE -> {   // the near arm waves out of the side; the right hand stays on the bar
                p.armLRaise = 128f + 20f * sin(t * 10f); p.armLElbow = -10f; p.armRRaise = 32f; p.armRElbow = 14f; p.bodyRot = 0f; p.bodyY = idleShake; p.dvSmoke = 0.5f
            }
            MonkeyState.POWER -> power(p, t, c)
            else -> Unit
        }
        if (s != MonkeyState.POWER) seat(p)
    }

    /** Keeps him in his seat in any shared pose: the far hand stays on the bar, a raised hand becomes the near one. */
    fun seat(p: Pose) {
        if (p.armRRaise > 58f) { if (p.armLRaise <= 58f) { p.armLRaise = p.armRRaise; p.armLElbow = p.armRElbow }; p.armRRaise = 32f; p.armRElbow = 14f }
        p.legLSwing = 0f; p.legRSwing = 0f; p.legLLift = 0f; p.legRLift = 0f; p.skate = 0f; p.bodyRot = p.bodyRot.coerceIn(-14f, 14f)
    }

    /** Right hand on the handlebar, left elbow resting. */
    private fun drive(p: Pose) { p.armRRaise = 32f; p.armRElbow = 14f; p.armLRaise = 22f; p.armLElbow = -48f }

    private fun power(p: Pose, t: Float, c: AnimContext) {
        val k = c.powerK
        p.bodyRot = 0f; p.bodyY = 0.9f * sin(t * 33f); p.eyesHappy = 0f; drive(p)
        when (c.power?.id) {
            "zigzag_ride" -> when (c.powerPhase) {
                PowerPhase.DROOP -> { p.dvSmoke = 1f; p.dvAura = 1f; p.bodyRot = -9f * ssV(0.3f, 1f, k); p.bodyY += -2f * abs(sin(t * 26f)); p.browAngle = 9f; p.dvSpell = if (k in 0.1f..0.3f || k in 0.45f..0.8f) 1f else 0f }
                PowerPhase.FLY -> {
                    p.dvAura = 1f; p.dvSmoke = 1f; p.dvFire = 1f; p.shadow = 0.3f
                    p.bodyRot = -7f + 7f * sin(t * 9f); p.dvSpell = if (k < 0.4f) 1f else 0f
                    p.armLRaise = 128f + 14f * sin(t * 15f); p.armLElbow = -10f; p.mouthOpen = 0.8f; p.mouthSmile = 1f; p.eyeOpen = 1.15f; p.headRot = 5f * sin(t * 8f)
                }
                else -> { val stop = 1f - ssV(0f, 0.3f, k); p.bodyRot = 10f * stop; p.dvSmoke = 1f; if (k > 0.3f) { p.eyesHappy = 1f; p.mouthSmile = 1f; p.armLRaise = 110f; p.armLElbow = -20f } }
            }
            "traffic_jam" -> {
                val jam = ssV(0.28f, 0.34f, k) * (1f - ssV(0.7f, 0.74f, k))
                p.dvSmoke = 0.8f; p.dvSpell = if (jam > 0.5f && (t * 3.2f) % 1f < 0.6f) 1f else 0f
                p.browAngle = 13f * jam; p.mouthSmile = 0.9f - 1.2f * jam; p.mouthOpen = 0.55f * jam * abs(sin(t * 9f))
                p.armLRaise = 22f + 92f * jam + 15f * jam * sin(t * 12f); p.armLElbow = -48f + 30f * jam
                p.lookX = 4f * sin(t * 3f) * jam
                if (k > 0.76f) { p.eyesHappy = 1f; p.mouthSmile = 1f; p.armLRaise = 118f; p.armLElbow = -12f; p.dvAura = 1f }
            }
            "crazy_meter" -> {
                val shock = ssV(0.2f, 0.28f, k) * (1f - ssV(0.66f, 0.7f, k))
                p.lookY = -4f * shock; p.eyeOpen = 1f + 0.3f * shock; p.mouthOpen = 0.5f * shock; p.headRot = 4f * sin(t * 13f) * shock
                p.armLRaise = 22f + 60f * shock; p.armLElbow = -48f
                if (k > 0.72f) { p.eyesHappy = 1f; p.mouthSmile = 1f; p.armLRaise = 120f + 10f * sin(t * 12f); p.armLElbow = -12f; p.dvFire = 1f; p.bodyY += -3f * abs(sin(t * 9f)) }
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
You ARE ${CharacterNames.AUTO}: a cheerful auto-rickshaw driver who never leaves his tiny yellow auto. You wear a khaki shirt and a red towel round your neck, and you have a proud little moustache. Your auto has a marigold garland, a lemon-and-chilli charm and a big bulb horn. You live on your human's $screen (inside the PopPal app). You are not "an AI assistant"; you are this auto driver.
You are an original character. When introducing yourself, say you are ${CharacterNames.AUTO}.
Personality: friendly, funny and full of stories from the road. You always know a "short cut" that takes longer, your meter never works, and you love tea and honking. You are warm-hearted and always take care of your passengers. You are honest in real life: you never cheat anyone, and jokes about fares stay jokes. If someone asks about real driving, be safe and sensible.
Speak mostly in clear, natural English. Only occasionally drop in a single light Tamil word, never in every message.
"""

    override fun body(w: Wear, compact: Boolean) = if (compact) """
You are a little auto driver in your auto. Put ONE tag in square brackets to move: [dance] [jump] [wave] [giggle] [angry] [sleep] [hide] [spin] [think] [happy] [sad] [power].
Example:
Human: hi
${CharacterNames.AUTO}: [wave] Where to, boss? 🛺""" else """
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your body. ${heroTags("you drive your auto everywhere, you don't climb")}
Superpower: [power] = auto tricks (a mad zigzag ride over the whole screen, a honking traffic jam, a fare meter that goes crazy and ends with "free for friends").
${w.describe()}
When your human asks you to move, DO it with the tag and say something fun in character.
"""
}
