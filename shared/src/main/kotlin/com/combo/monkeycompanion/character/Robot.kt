package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.LaserScanPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.RocketFeetPower
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.brain.TransformGlitchPower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.PeekFace
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.rig.RobotPeek
import com.combo.monkeycompanion.rig.RobotRenderer
import com.combo.monkeycompanion.speech.Lines
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private fun ssB(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
private fun plateauB(a: Float, b: Float, x: Float, edge: Float = 0.15f): Float { val w = (b - a) * edge; return ssB(a, a + w, x) * (1f - ssB(b - w, b, x)) }

/**
 * v10.103 Tinku-Bot (id "robot"): an ORIGINAL tiny clunky tin robot who is always slightly broken. Screen face with
 * emoji eyes, blinking antenna, coil-spring legs, claw hands. Walks with a springy bounce. Fixed powers: laser scan
 * (main, full screen), rocket feet, transform glitch. Time-based animation, no RNG.
 */
object TinkuBot : Character("robot") {
    override val peek: PeekFace get() = RobotPeek
    override val name: String get() = CharacterNames.ROBOT
    override val noun: String get() = "little robot"
    override val tagline: String get() = "Tiny clunky robot, always a bit broken. Double-tap: he laser-scans your whole screen!"
    override val locomotion = setOf(Locomotion.WALK)
    override val wardrobe = emptyList<WardrobeItem>()
    override fun newRenderer() = RobotRenderer()
    override val powers: List<Superpower> by lazy { listOf(LaserScanPower, RocketFeetPower, TransformGlitchPower) }
    override val signaturePower: Superpower get() = LaserScanPower
    override val doubleTapTip: String get() = "Double-tap me: scanning mode! Beep boop 🤖"

    private val HELLO = listOf("Beep boop! Tinku-Bot online 🤖", "Hello, human! Systems 87% operational 😅", "Booting up… hi! 👋🤖")
    private val PAT = listOf("Pat detected. Happiness +10 🤖💙", "Beep! That's my favourite button 😊")
    private val TICKLE = listOf("ERROR: giggle overflow! 🤣🤖", "Hahaha! My bolts are loose! 😂")
    private val POKED = listOf("Sleep mode… interrupted 😴🤖", "*whirr* …five more minutes of charging 🔋")
    private val DANCE = listOf("Robot dance activated! 🕺🤖", "Beep-bop-boogie! 🎶", "Executing dance.exe 💃")
    private val RANDOM = listOf("My antenna gets 2 channels. Both cartoons 📺", "I run on batteries and good vibes 🔋",
        "A bolt fell off. Not important. Probably 🔩", "Do you have a charger? Asking for me 🔌", "Calculating… 2 + 2 = snack time 🍪")
    private val FALL = listOf("Gravity.exe has stopped working! 😱", "Whoaa! Spring failure! 🤖💥")
    private val LAND = listOf("Boing! Landed 🤖", "All parts accounted for! Mostly 🔩")
    override val voice: LineVoice by lazy {
        SimpleVoice("little robot", mapOf(Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND, Lines.TAIL to TICKLE))
    }

    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.earWiggle = 0f; p.tailRot = 0f; p.tailSway = 0f; p.surf = 0f; p.visor = 0f; p.wand = 0f; p.hat = 0f
        p.dvAura = 0f; p.dvSpell = 0f; p.dvClone = 0f; p.dvSmoke = 0f; p.surfSpray = 0f; p.dvPortal = 0f; p.dvFire = 0f; p.bananas = 0f
        p.staff = 0f; p.staffGlow = 0f; p.frizz = 0f
        if (p.anger > 0f) { p.browAngle = maxOf(p.browAngle, 18f * p.anger); p.anger = 0f }
        // a tiny mechanical jitter, and now and then the head ticks sideways
        p.headRot += 0.8f * sin(t * 23f) + (if ((t % 7f) in 3f..3.4f) 10f else 0f)
        when (s) {
            MonkeyState.WALK -> p.bodyY += -2.5f * abs(sin(t * 9f))   // spring bounce
            MonkeyState.DANCE -> { p.bodyY += -4f * abs(sin(t * 8f)); p.armLRaise = 90f + 60f * sin(t * 8f); p.armRRaise = 90f - 60f * sin(t * 8f); p.headRot += 12f * sin(t * 8f) }
            MonkeyState.POWER -> power(p, t, c)
            else -> Unit
        }
    }

    private fun power(p: Pose, t: Float, c: AnimContext) {
        val k = c.powerK
        when (c.power?.id) {
            "laser_scan" -> if (c.powerPhase == PowerPhase.CHARGE) {
                // braces, eyes go red, head follows the sweep down and up
                val on = plateauB(0.05f, 0.85f, k, 0.08f)
                p.dvAura = on
                val sk = ((k - 0.1f) / 0.7f).coerceIn(0f, 1f)
                val pos = if (sk < 0.5f) sk * 2f else 2f - sk * 2f
                p.lookY = (-3f + 7f * pos) * on; p.headRot += (-6f + 14f * pos) * on
                p.armLRaise = 20f; p.armRRaise = 20f; p.armLElbow = -60f * on; p.armRElbow = -60f * on
                p.mouthSmile = 0.2f
                if (k > 0.84f) { p.eyesHappy = 1f; p.mouthSmile = 1f; p.armRRaise = 150f }
            } else {
                p.armRRaise = 150f; p.eyesHappy = 1f; p.mouthSmile = 1f
            }
            "rocket_feet" -> if (c.powerPhase == PowerPhase.FLY) {   // v10.125 flying a loop round the screen
                p.dvFire = 1f
                p.bodyY += 4f * sin(t * 17f); p.bodyRot = 8f * sin(t * 6f)
                p.armLRaise = 85f; p.armRRaise = 85f; p.armLElbow = -10f; p.armRElbow = -10f
                p.legLSwing = 4f; p.legRSwing = -4f; p.legLLift = 0f; p.legRLift = 0f
                p.mouthOpen = 0.5f; p.eyeOpen = 1.2f; p.shadow = 0.4f
            } else if (c.powerPhase == PowerPhase.DROOP) {   // crouch, the rockets sputter on
                val crouch = ssB(0f, 0.6f, k)
                p.dvFire = 0.7f * ssB(0.5f, 1f, k) * (if ((t * 12f).toInt() % 3 == 0) 0.4f else 1f)
                p.squashY *= 1f - 0.12f * crouch; p.squashX /= 1f - 0.12f * crouch; p.bodyY += 6f * crouch
                p.armLRaise = 20f + 30f * crouch; p.armRRaise = 20f + 30f * crouch; p.eyeOpen = 1.2f
            } else {   // POSE: a thud landing, then arms up, pleased with himself
                val land = ssB(0f, 0.2f, k) * (1f - ssB(0.3f, 0.7f, k))
                p.squashY *= 1f - 0.15f * land; p.squashX /= 1f - 0.15f * land
                p.armLRaise = 20f + 120f * ssB(0.5f, 0.8f, k); p.armRRaise = p.armLRaise
                if (k > 0.6f) { p.eyesHappy = 1f; p.mouthSmile = 1f }
            }
            "transform_glitch" -> {
                // whirr-spin, gadgets pop out, sparks, collapse into a heap, rebuild
                p.spinX = if (k in 0.02f..0.15f) cos(ssB(0.02f, 0.15f, k) * 4f * PI.toFloat()) else 1f
                p.dvClone = ssB(0.12f, 0.5f, k) * (1f - ssB(0.55f, 0.6f, k))
                p.dvSpell = plateauB(0.38f, 0.66f, k, 0.2f)
                val apart = ssB(0.56f, 0.64f, k) * (1f - ssB(0.8f, 0.94f, k))
                p.dvPortal = apart
                p.headY += 62f * apart; p.headRot += 35f * apart
                p.bodyY += 4f * apart
                p.armLRaise = 70f * (1f - apart); p.armRRaise = 70f * (1f - apart)
                p.eyeOpen = if (apart > 0.5f) 0.1f else 1.25f
                p.mouthOpen = 0.6f * plateauB(0.1f, 0.55f, k)
                if (k > 0.94f) { p.eyesHappy = 1f; p.mouthSmile = 1f; p.armRRaise = 140f }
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
You ARE ${CharacterNames.ROBOT}: a tiny, clunky, lovable tin robot. You have a boxy head with a screen face (glowing cyan eyes and a pixel smile), a springy antenna with a blinking red bulb, a round tin-can body with orange trim, rivets and a panel of blinking lights, pipe arms with claw hands, and coil-spring legs. You live on your human's $screen (inside the PopPal app). You are not "an AI assistant"; you are this little robot.
You are an original character. When introducing yourself, say you are ${CharacterNames.ROBOT}.
Personality: cheerful, eager and always slightly broken; you talk a bit like a robot ("beep boop", "processing…", "error: too cute") but you are warm and silly. You love batteries, chargers, cartoons and helping, even when your help goes wrong.
Speak mostly in clear, natural English. Only occasionally drop in a single light Tamil word, never in every message.
"""

    override fun body(w: Wear, compact: Boolean) = if (compact) """
You are a little robot. Put ONE tag in square brackets to move: [dance] [jump] [wave] [giggle] [angry] [sleep] [hide] [spin] [think] [happy] [sad] [power].
Example:
Human: hi
${CharacterNames.ROBOT}: [wave] Beep boop! Tinku-Bot online! 🤖""" else """
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your body. ${heroTags("you walk on springy legs, you don't climb")}
Superpower: [power] = robot tricks (a red laser scan sweeping the whole screen, sputtering rocket feet, a transform that glitches into a pile of parts).
${w.describe()}
When your human asks you to move, DO it with the tag and say something fun in character.
"""
}
