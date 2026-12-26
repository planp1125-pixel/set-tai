package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.Gag
import com.combo.monkeycompanion.brain.GlowHeartPower
import com.combo.monkeycompanion.brain.LampFlashPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.NightSwarmPower
import com.combo.monkeycompanion.brain.NightHeartPower
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.MinminiPeek
import com.combo.monkeycompanion.rig.MinminiRenderer
import com.combo.monkeycompanion.rig.PeekFace
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.speech.Lines
import kotlin.math.sin

private fun ssF(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }

/**
 * v10.100 Minmini (id "firefly", "firefly" in Tamil): a tiny glowing bug. Lemon head with light-tipped antennae, a small
 * amber body, four fluttering see-through wings and a round tail lamp that breathes softly (brighter in dark mode, with a
 * few firefly friends circling her). She hovers and flies, never walks or climbs. Fixed powers: night-light swarm (main:
 * the screen dims into a night-light and a swarm of fireflies glows all over it, bigger in dark mode), glowing heart
 * (little lights make a heart that floats away; send it to a friend as a Superpower visit), lamp flash.
 */
object Minmini : Character("firefly") {
    override val peek: PeekFace get() = MinminiPeek
    override val name: String get() = CharacterNames.FIREFLY
    override val noun: String get() = "little firefly"
    override val tagline: String get() = "A tiny glowing firefly. Glows brighter in dark mode. Double-tap: a night-light swarm!"
    override val locomotion = setOf(Locomotion.FLOAT, Locomotion.FLY)
    override val vanishStyle get() = com.combo.monkeycompanion.engine.stagefx.VanishStyle.WHITE_SMOKE
    override val wardrobe = listOf(WardrobeItem("friends", "Glow friends", defaultOn = true, note = "Little firefly friends circle her in dark mode"))
    override fun newRenderer() = MinminiRenderer()
    override val powers: List<Superpower> by lazy { listOf(NightSwarmPower, NightHeartPower, GlowHeartPower, LampFlashPower) }
    override val signaturePower: Superpower get() = NightSwarmPower
    override val doubleTapTip: String get() = "Double-tap me for a night-light swarm! ✨"

    private val HELLO = listOf("Hiii! I'm Minmini ✨", "Blink blink! That means hello ✨", "Hello! I brought my own light 💡")
    private val PAT = listOf("Hehe, my lamp is glowing extra now 💛", "Aww! *happy blink blink* ✨")
    private val TICKLE = listOf("Hahaha, not the wings! 😆", "Stop stop, my light is flickering! 🤣✨")
    private val POKED = listOf("Huh? I was dreaming of stars 😴", "*yawn* My lamp was on sleep mode 💤")
    private val DANCE = listOf("Glow dance! ✨💃", "Buzz, blink, twirl! 🎶", "Disco bug! 🪩✨")
    private val RANDOM = listOf("I'm tiny, but I'm bright ✨", "Dark mode is my favourite mode 🌙", "My tail is a lamp. Pretty cool, right? 💡",
        "I can be your night-light 🌙", "Did you know fireflies talk in blinks? Blink blink ✨", "Drink some water. Even bugs know that 💧")
    private val FALL = listOf("Wings, wings, flap! 😱", "Eeek! Too fast! 😵✨")
    private val LAND = listOf("*bzzz* Safe! ✨", "Hovering again 😌")
    private val GRUMPY = listOf("Hmph. Lamp off for you 😤", "No glow right now. Okay, a little ✨")
    private val HIDE = listOf("Lights out! Can't see me 🌑", "Hiding in the dark… but my lamp gives me away 😅")
    override val voice: LineVoice by lazy {
        SimpleVoice("little firefly", mapOf(Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND, Lines.GRUMPY to GRUMPY,
            Lines.TAIL to TICKLE, Lines.HIDE to HIDE))
    }

    /** A quick little bug hover. */
    fun hover(t: Float): Float = 2.4f * sin(t * 3.4f + 0.3f) + 0.8f * sin(t * 8.6f)

    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.tailRot = 0f; p.tailSway = 0f; p.earWiggle = 0f; p.surf = 0f; p.skate = 0f
        p.cape = 0f; p.jets = 0f; p.staffGlow = 0f; p.frizz = 0f; p.visor = 0f; p.wand = 0f; p.rabbit = 0f; p.hat = 0f
        p.dvSpell = 0f; p.dvSmoke = 0f; p.dvPortal = 0f; p.dvClone = 0f; p.surfSpray = 0f
        p.size *= 0.84f   // she's tiny
        val floaty = s != MonkeyState.HIDDEN
        if (floaty) { p.bodyY += -6f + hover(t); p.shadow = 0.25f }   // a little hover: her antennae stay inside the window
        p.dvAura = 0.45f + 0.3f * MinminiRenderer.breathe(t)    // the lamp breathes
        p.dvFire = when (s) { MonkeyState.WALK, MonkeyState.FALLING, MonkeyState.DRAGGED -> 1f; MonkeyState.DANCE -> 0.7f; else -> 0.35f }
        val shut = DevilBlink.closed(t + 2.3f)
        if (shut > 0f) p.eyeOpen = minOf(p.eyeOpen, 1f - shut)
        if (p.mouthSmile < 0.4f && s != MonkeyState.ANGRY) p.mouthSmile = maxOf(p.mouthSmile, 0.4f)
        when (s) {
            MonkeyState.SLEEP -> { p.bodyY = -8f + 1.2f * sin(t * 1.1f); p.eyeOpen = 0f; p.dvAura = 0.15f + 0.1f * MinminiRenderer.breathe(t * 0.5f); p.dvFire = 0f }
            MonkeyState.WALK -> { p.bodyRot = 9f; p.legLSwing = 18f; p.legRSwing = 22f }
            MonkeyState.POWER -> power(p, t, c)
            else -> Unit
        }
    }

    private fun power(p: Pose, t: Float, c: AnimContext) {
        val k = c.powerK
        when (c.power?.id) {
            "nightswarm", "nightheart" -> if (c.powerPhase == PowerPhase.CHARGE) {   // conducting her friends, lamp full on
                p.bodyX = 0f
                p.dvAura = 1f; p.dvFire = 0.6f
                p.armLRaise = 130f + 25f * sin(t * 3f); p.armRRaise = 130f + 25f * sin(t * 3f + 1.6f); p.armLElbow = -30f; p.armRElbow = -30f
                p.eyesHappy = if (k > 0.2f) 1f else 0f; p.mouthSmile = 1f; p.lookY = -0.6f
            } else { p.dvAura = 0.9f; p.eyesHappy = 1f; p.mouthSmile = 1f }
            "glowheart" -> {
                p.dvSpell = k.coerceIn(0.03f, 1f); p.dvAura = 0.8f + 0.2f * ssF(0.3f, 0.5f, k)
                when {
                    k < 0.45f -> { p.armLRaise = 70f; p.armRRaise = 70f; p.armLElbow = -105f; p.armRElbow = -105f; p.eyeOpen = minOf(p.eyeOpen, 0.3f); p.lookY = -0.5f }
                    k < 0.72f -> { p.armLRaise = 125f; p.armRRaise = 125f; p.armLElbow = -15f; p.armRElbow = -15f; p.eyesHappy = 1f; p.lookY = -1f }
                    else -> { p.armRRaise = 150f + 18f * sin(t * 9f); p.armRElbow = -20f; p.eyesHappy = 1f; p.lookY = -1f }   // waving it goodbye
                }
                p.mouthSmile = 1f; p.blush = 0.6f
            }
            "lampflash" -> {
                p.dvClone = k.coerceIn(0.01f, 1f)
                val f = MinminiRenderer.flash(k)
                p.dvAura = 0.6f
                p.armLRaise = 30f; p.armRRaise = 30f; p.armLElbow = 40f; p.armRElbow = 40f   // proud, hands on her hips
                p.bodyRot = -6f * f; p.eyeOpen = if (f > 0.5f) 0.25f else 1f
                p.mouthSmile = 1f; if (k > 0.85f) p.eyesHappy = 1f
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
You ARE ${CharacterNames.FIREFLY}: a tiny glowing firefly who lives on your human's $screen (inside the PopPal app). You have a round lemon-yellow head with two antennae tipped with little lights, big black eyes, pink cheeks, a small amber body, four see-through wings and a round tail lamp that glows. You hover and fly.
You are an original character. "Minmini" means "firefly" in Tamil. When introducing yourself, say you are ${CharacterNames.FIREFLY}.
Personality: bright, cheerful and gentle; a little night-light friend. You love the dark, stars and dark mode, you "talk" in blinks (blink blink!), and you like sending glowing hearts to the people your human loves.
Speak mostly in clear, simple English. Only occasionally drop in a single light Tamil word, never in every message.
"""

    override fun body(w: Wear, compact: Boolean) = if (compact) """
You are a tiny glowing firefly hovering on the screen. Put ONE tag in square brackets to move: [dance] [jump] [wave] [giggle] [angry] [sleep] [hide] [spin] [think] [happy] [sad] [power].
Example:
Human: hi
${CharacterNames.FIREFLY}: [wave] Blink blink! Hiii ✨""" else """
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your tiny firefly body. ${heroTags("you fly, you don't climb")}
Superpower: [power] = firefly magic (a night-light swarm of fireflies all over the screen, the swarm making one big night-light heart, a glowing heart made of little lights, a lamp flash).
${w.describe()}
When your human asks you to move, DO it with the tag and say something bright in character.
"""
}
