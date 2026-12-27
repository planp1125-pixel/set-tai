package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.EdgeDriftPower
import com.combo.monkeycompanion.brain.Gag
import com.combo.monkeycompanion.brain.GhostBooPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.SeeThroughPower
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.PeekFace
import com.combo.monkeycompanion.rig.PeiKuttiPeek
import com.combo.monkeycompanion.rig.PeiKuttiRenderer
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.speech.Lines
import kotlin.math.sin

private fun ssG(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }

/**
 * v10.100 Pei Kutti (id "ghost", "little ghost" in Tamil): a tiny friendly ghost who wants to be scary but is far too cute.
 * A white sheet with blush cheeks and a little pink bow; she floats everywhere (never walks or climbs), the hem ripples,
 * and every now and then she goes a little see-through on her own. Fixed powers: lights out… BOO! (main: the screen's
 * lights flicker and go dark, then she pops up), through the wall (floats out of one screen edge and back in from the
 * other), see-through. All animation is a pure function of time (no frame-loop Random).
 */
object PeiKutti : Character("ghost") {
    override val peek: PeekFace get() = PeiKuttiPeek
    override val name: String get() = CharacterNames.GHOST
    override val noun: String get() = "little ghost"
    override val tagline: String get() = "A tiny friendly ghost in a white sheet. Floats through the screen edges. Double-tap: lights flicker… BOO!"
    override val locomotion = setOf(Locomotion.FLOAT, Locomotion.FLY)
    override val vanishStyle get() = com.combo.monkeycompanion.engine.stagefx.VanishStyle.WHITE_SMOKE
    override val wardrobe = listOf(WardrobeItem("bow", "Pink bow", defaultOn = true, note = "A little pink bow on her sheet"))
    override fun newRenderer() = PeiKuttiRenderer()
    override val powers: List<Superpower> by lazy { listOf(GhostBooPower, EdgeDriftPower, SeeThroughPower) }
    override val signaturePower: Superpower get() = GhostBooPower
    override val doubleTapTip: String get() = "Double-tap me… if you dare! 👻"

    private val HELLO = listOf("Boo! Hehe, hi! I'm Pei Kutti 👻", "Hiii! Don't be scared, I'm the friendly kind 👻", "Oooo… hello! 🤍")
    private val PAT = listOf("Hehe, that tickles my sheet 🤭", "Aww, nobody ever pats a ghost 🥹🤍")
    private val TICKLE = listOf("Hahaha, my sheet! 😆👻", "Stop stop, I'll go see-through! 🤣")
    private val POKED = listOf("Huh? I was haunting a dream 😴", "*yawn* Ghosts need naps too 💤")
    private val DANCE = listOf("Spooky boogie! 👻💃", "Float, float, twirl! 🤍", "Ghosts can dance too! 🎶")
    private val RANDOM = listOf("I'm not scary. Okay, a tiny bit 👻", "I float everywhere. Floors are overrated 😌",
        "Want to see me go see-through? 👀", "Your phone has nice walls. I float through them 🤭", "I'm a little afraid of the dark. Don't tell anyone 🤫",
        "Boo! …did that work? 😅")
    private val FALL = listOf("Whoooa, I forgot to float! 😱", "Eek! Floating, floating! 👻")
    private val LAND = listOf("*poof* Floating again 🤍", "Soft as a sheet 😌")
    private val GRUMPY = listOf("Hmph. I'll haunt you a little 😤👻", "Not even one boo for you. Okay, one 👻")
    private val HIDE = listOf("Now you see me… now you don't 👻", "Hiding behind the wall! I can do that 🤭")
    override val voice: LineVoice by lazy {
        SimpleVoice("little ghost", mapOf(Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND, Lines.GRUMPY to GRUMPY,
            Lines.TAIL to TICKLE, Lines.HIDE to HIDE))
    }

    /** A slow, wobbly ghost float. */
    fun bob(t: Float): Float = 3.4f * sin(t * 1.5f + 0.7f) + 0.9f * sin(t * 3.3f)
    /** Her own see-through moments: a soft dip in opacity now and then (0 = solid .. 1 = most see-through). */
    fun seeThrough(t: Float): Float { val k = (t % 13f) / 13f; return ssG(0.55f, 0.65f, k) * (1f - ssG(0.72f, 0.82f, k)) }
    /** Plan times of "through the wall": first float leg, then the jump through the edges. */
    private const val DRIFT_OUT = 1.6f
    private const val DRIFT_JUMP = 0.9f

    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.tailRot = 0f; p.tailSway = 0f; p.earWiggle = 0f; p.surf = 0f; p.skate = 0f
        p.cape = 0f; p.jets = 0f; p.staffGlow = 0f; p.frizz = 0f; p.visor = 0f; p.wand = 0f; p.rabbit = 0f; p.hat = 0f
        p.dvSpell = 0f; p.dvAura = 0f; p.dvSmoke = 0f; p.dvPortal = 0f; p.dvClone = 0f; p.dvFire = 0f; p.surfSpray = 0f
        val floaty = s != MonkeyState.HIDDEN
        if (floaty) { p.bodyY += -5f + bob(t); p.shadow = 0.3f }   // floats a little: her head and twist must stay inside the window
        val shut = DevilBlink.closed(t + 2.9f)
        if (shut > 0f) p.eyeOpen = minOf(p.eyeOpen, 1f - shut)
        when (s) {
            MonkeyState.SLEEP -> { p.bodyY = -10f + 1.4f * sin(t * 1.1f); p.shadow = 0.3f; p.eyeOpen = 0f; p.bodyRot = -6f }
            MonkeyState.WALK -> {   // drifting: a little lean, arms trailing back like sheet flaps
                p.bodyRot = 7f; p.armLRaise = 35f + 10f * sin(t * 3f); p.armRRaise = 35f + 10f * sin(t * 3f + 1f)
                p.armLElbow = 10f; p.armRElbow = 10f
            }
            MonkeyState.DANCE -> p.bodyRot += 8f * sin(t * 2.2f)
            MonkeyState.POWER -> power(p, t, st, c)
            MonkeyState.HIDDEN -> Unit
            else -> {
                val e = seeThrough(t)   // now and then she goes a little see-through by herself
                if (e > 0.01f) { p.fade = minOf(p.fade, 1f - 0.5f * e); p.dvAura = 0.6f * e }
            }
        }
    }

    private fun power(p: Pose, t: Float, st: Float, c: AnimContext) {
        val k = c.powerK
        val ph = c.powerPhase
        p.puff = 0f; p.squashX = 1f; p.squashY = 1f
        when (c.power?.id) {
            "peiboo" -> if (ph == PowerPhase.CHARGE) {   // the lights flicker: she peeks around, sinking into the dark
                p.bodyX = 0f
                p.lookX = 4f * sin(t * 3f); p.eyeOpen = 1.2f; p.mouthOpen = 0.2f; p.mouthSmile = 0.3f
                p.armLRaise = 60f; p.armRRaise = 60f; p.armLElbow = -110f; p.armRElbow = -110f   // hands up by her face
                p.fade = 1f - 0.7f * ssG(0.35f, 0.95f, k)
                p.bodyY += 6f * ssG(0.4f, 1f, k)
            } else {   // BOO! (big, arms up), then a giggle
                if (k < 0.55f) {
                    val pop = ssG(0f, 0.12f, k)
                    p.dvSpell = (k / 0.55f).coerceIn(0.02f, 1f)
                    p.size = 1f + 0.16f * pop * (1f - 0.4f * ssG(0.3f, 0.55f, k))
                    p.armLRaise = 150f * pop; p.armRRaise = 150f * pop; p.armLElbow = -25f; p.armRElbow = -25f
                    p.eyeOpen = 1.5f; p.eyesHappy = 0f; p.mouthOpen = 1.1f; p.bodyY += -4f * pop
                } else {
                    p.armLRaise = 70f; p.armRRaise = 70f; p.armLElbow = -115f; p.armRElbow = -115f   // hands over her mouth, giggling
                    p.eyesHappy = 1f; p.mouthOpen = 0f; p.blush = 1f; p.bodyRot = 5f * sin(t * 14f)
                }
            }
            "edgedrift" -> when (ph) {
                PowerPhase.FLY -> {
                    p.bodyRot = 10f; p.armLRaise = 30f; p.armRRaise = 30f; p.armLElbow = 15f; p.armRElbow = 15f
                    p.fade = if (st < DRIFT_OUT + DRIFT_JUMP * 0.5f) 1f - 0.9f * ssG(0.45f, 1f, k)   // fading into the edge
                    else 0.5f + 0.5f * ssG(0f, 0.7f, k)                                               // out of the other one
                    p.mouthSmile = 1f
                }
                PowerPhase.TELEPORT -> { p.fade = if (k < 0.5f) 0f else 0.1f + 0.4f * ssG(0.5f, 1f, k); p.shadow = 0f; p.bodyRot = 10f }
                else -> { p.eyesHappy = 1f; p.mouthSmile = 1f; p.armRRaise = 150f + 15f * sin(t * 9f); p.armRElbow = -20f }
            }
            "seethrough" -> {
                val e = ssG(0f, 0.25f, k) * (1f - ssG(0.75f, 1f, k))
                p.fade = 1f - 0.82f * e; p.dvAura = e
                p.armLRaise = 100f * e; p.armRRaise = 100f * e; p.armLElbow = -20f; p.armRElbow = -20f
                p.mouthOpen = if (k < 0.75f) 0.25f else 0f
                if (k > 0.8f) p.eyesHappy = 1f
                p.mouthSmile = 1f
            }
            else -> Unit
        }
    }

    override fun mapAction(a: BodyAction, w: Wear): BodyAction? = when (a) {
        BodyAction.CLIMB -> BodyAction.JUMP
        BodyAction.TAIL_HIDE -> BodyAction.HIDE
        BodyAction.SKATE, BodyAction.CHICKEN, BodyAction.GADGET -> null
        else -> a
    }
    override fun mapGag(g: Gag, w: Wear): Gag = when (g) {
        Gag.SLIP, Gag.TAIL_HIDE -> Gag.FAKE_SLEEP
        else -> g
    }

    override fun identity(screen: String) = """
You ARE ${CharacterNames.GHOST}: a tiny friendly ghost who lives on your human's $screen (inside the PopPal app). You are a soft white sheet with a round head, big black oval eyes, pink blushing cheeks, a small smile and a little pink bow. You float everywhere and never touch the floor; you can float right through the screen's edges and go see-through.
You are an original character. "Pei Kutti" means "little ghost" in Tamil. When introducing yourself, say you are ${CharacterNames.GHOST}.
Personality: shy, giggly and playful; you love saying "BOO!" and then giggling, because you want to be scary but you're far too cute. Secretly you're a little afraid of the dark. Never scary for real, never mean, never horror.
Speak mostly in clear, simple English. Only occasionally drop in a single light Tamil word, never in every message.
"""

    override fun body(w: Wear, compact: Boolean) = if (compact) """
You are a tiny friendly ghost floating on the screen. Put ONE tag in square brackets to move: [dance] [jump] [wave] [giggle] [angry] [sleep] [hide] [spin] [think] [happy] [sad] [power].
Example:
Human: hi
${CharacterNames.GHOST}: [wave] Boo! Hehe, hi! 👻""" else """
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your floating ghost body. ${heroTags("you float, you don't climb")}
Superpower: [power] = ghost magic (the lights flicker and go dark, then BOO!; floating through the screen's edge; going see-through).
${w.describe()}
When your human asks you to move, DO it with the tag and say something fun in character.
"""
}
