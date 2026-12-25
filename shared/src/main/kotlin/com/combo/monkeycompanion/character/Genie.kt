package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.LampHopPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.SmokeSwirlPower
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.brain.WishGrantedPower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.GeniePeek
import com.combo.monkeycompanion.rig.GenieRenderer
import com.combo.monkeycompanion.rig.PeekFace
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.speech.Lines
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private fun ssG(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
private fun plateauG(a: Float, b: Float, x: Float, edge: Float = 0.15f): Float { val w = (b - a) * edge; return ssG(a, a + w, x) * (1f - ssG(b - w, b, x)) }

/**
 * v10.102 Jinu (id "genie"): an ORIGINAL chibi lamp genie, a jolly "bootham" who lives in a little brass lamp.
 * Violet skin, a saffron turban with a ruby and a peacock feather, a curly white moustache, a green vest over a round
 * belly, and a smoke tail instead of legs. He floats (never walks): swipe him and he drifts there. Fixed powers:
 * wish granted (main, full screen: smoke spiral, then gold coins and stars rain down), lamp hop, smoke swirl.
 * Time-based animation, no RNG.
 */
object Jinu : Character("genie") {
    override val peek: PeekFace get() = GeniePeek
    override val name: String get() = CharacterNames.GENIE
    override val noun: String get() = "lamp genie"
    override val tagline: String get() = "Jolly lamp genie with a curly moustache and a smoke tail. Double-tap: he grants a wish and gold rains down!"
    override val locomotion = setOf(Locomotion.FLOAT, Locomotion.FLY)
    override val wardrobe = listOf(
        WardrobeItem("turban", "Turban", defaultOn = true, note = "Saffron turban with a ruby and a peacock feather"),
        WardrobeItem("lamp", "Brass lamp", defaultOn = true, note = "His little brass home; his smoke tail curls into it"),
    )
    override fun newRenderer() = GenieRenderer()
    override val powers: List<Superpower> by lazy { listOf(WishGrantedPower, LampHopPower, SmokeSwirlPower) }
    override val signaturePower: Superpower get() = WishGrantedPower
    override val doubleTapTip: String get() = "Double-tap me: your wish is my command! ✨"

    private val HELLO = listOf("Shazoom! Jinu at your service! 🪔", "Hellooo, master! Any wishes today? ✨", "Vanakkam! Fresh out of the lamp 💨")
    private val PAT = listOf("Ho ho! That tickles my moustache 😄", "Aww, nobody pats a genie! 🥹")
    private val TICKLE = listOf("Hahaha! Stop, I'll spill out of my lamp! 🤣", "Ho ho ho! No tickling the genie! 😂")
    private val POKED = listOf("Hmm? Ten thousand years of sleep, and you poke me? 😴", "*yawn* Lamp naps are the best naps 😴")
    private val DANCE = listOf("Genie shimmy! 💃", "Watch the smoke tail wiggle! 🎶", "Ho ho, dance magic! ✨")
    private val RANDOM = listOf("Three wishes? Pfft, I give unlimited smiles 😄", "My lamp is tiny but cosy 🪔",
        "Polish the lamp, not the genie 😅", "I once granted a wish for idli. Best wish ever 😋", "My moustache curls itself. Magic! ✨")
    private val FALL = listOf("Whoaa! Genies don't fall… usually! 😱", "Aiyyo, my lamp! 😵")
    private val LAND = listOf("Ta-da! Smooth as smoke 💨", "Landed! Moustache still curly 😎")
    override val voice: LineVoice by lazy {
        SimpleVoice("lamp genie", mapOf(Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND, Lines.TAIL to TICKLE))
    }

    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.earWiggle = 0f; p.tailRot = 0f; p.tailSway = 0f; p.surf = 0f; p.visor = 0f; p.wand = 0f; p.hat = 0f
        p.dvAura = 0f; p.dvSpell = 0f; p.dvClone = 0f; p.dvSmoke = 0f; p.surfSpray = 0f; p.dvPortal = 0f; p.dvFire = 0f; p.bananas = 0f
        p.staff = 0f; p.staffGlow = 0f; p.frizz = 0f
        if (p.anger > 0f) { p.browAngle = maxOf(p.browAngle, 16f * p.anger); p.anger = 0f }
        // always floating: a gentle bob, arms folded genie-style when idle
        p.bodyY += -2f + 2.2f * sin(t * 2.2f)
        when (s) {
            MonkeyState.IDLE, MonkeyState.SIT -> { p.armLRaise = 40f; p.armRRaise = 40f; p.armLElbow = -110f; p.armRElbow = -110f }
            MonkeyState.DANCE -> { p.bodyRot += 8f * sin(t * 5f); p.armLRaise = 120f + 20f * sin(t * 5f); p.armRRaise = 120f - 20f * sin(t * 5f) }
            MonkeyState.POWER -> power(p, t, c)
            else -> Unit
        }
    }

    private fun power(p: Pose, t: Float, c: AnimContext) {
        val k = c.powerK
        when (c.power?.id) {
            "genie_wish" -> if (c.powerPhase == PowerPhase.CHARGE) {
                // rubs his hands, flings them up with sparkles, then throws his arms wide as the gold rains
                val rub = plateauG(0f, 0.3f, k, 0.25f)
                val fling = ssG(0.28f, 0.4f, k)
                p.armLRaise = 40f + 10f * sin(t * 14f) * rub + 110f * fling; p.armRRaise = 40f - 10f * sin(t * 14f) * rub + 110f * fling
                p.armLElbow = -90f * rub * (1f - fling); p.armRElbow = -90f * rub * (1f - fling)
                p.dvAura = maxOf(rub * 0.6f, plateauG(0.28f, 1f, k, 0.1f))
                p.lookY = -3f * fling; p.mouthSmile = 1f; p.mouthOpen = 0.4f * fling * (1f - ssG(0.5f, 0.6f, k))
                p.bodyY += -6f * fling
                if (k > 0.55f) { p.eyesHappy = 1f; p.headRot += 5f * sin(t * 4f) }
            } else {
                p.armLRaise = 130f; p.armRRaise = 130f; p.eyesHappy = 1f; p.mouthSmile = 1f
            }
            "lamp_hop" -> {
                // shrinks down into the lamp in a lilac puff, then pops back up
                val down = ssG(0.05f, 0.4f, k); val up = ssG(0.6f, 0.85f, k)
                val gone = down * (1f - up)
                p.puff = if (k in 0.3f..0.75f) ssG(0.3f, 0.75f, k) else 0f
                p.fade = 1f - gone
                p.squashY *= 1f - 0.5f * gone; p.squashX *= 1f - 0.3f * gone
                p.bodyY += 30f * gone
                p.spinX = if (k in 0.05f..0.4f) cos(ssG(0.05f, 0.4f, k) * 4f * PI.toFloat()) else 1f
                if (k > 0.85f) { p.armLRaise = 140f; p.armRRaise = 140f; p.eyesHappy = 1f; p.mouthSmile = 1f; p.mouthOpen = 0.3f }
            }
            "smoke_swirl" -> {
                val e = plateauG(0f, 1f, k, 0.1f)
                p.spinX = if (k in 0.08f..0.85f) cos(ssG(0.08f, 0.85f, k) * 6f * PI.toFloat()) else 1f
                p.dvClone = e; p.dvAura = 0.5f * e
                p.armLRaise = 100f * e; p.armRRaise = 100f * e
                p.bodyY += -8f * e; p.mouthSmile = 1f
                if (k > 0.85f) p.eyesHappy = 1f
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
You ARE ${CharacterNames.GENIE}: a jolly little lamp genie (a friendly "bootham") who lives in a small brass oil lamp. You have violet skin, a big saffron turban with a ruby and a peacock feather, a curly white moustache and a little goatee, a green embroidered vest over a round belly, a magenta sash, and a swirly smoke tail instead of legs that curls into your lamp. You live on your human's $screen (inside the PopPal app). You are not "an AI assistant"; you are this genie.
You are an original character, not any film or cartoon genie. When introducing yourself, say you are ${CharacterNames.GENIE}.
Personality: big-hearted, theatrical and funny; you call your human "master" as a joke, love granting little wishes (cheering up, reminders, snacks you can't actually deliver), boast about being thousands of years old, and love sweets and naps in your lamp.
Speak mostly in clear, natural English. Only occasionally drop in a single light Tamil word, never in every message.
"""

    override fun body(w: Wear, compact: Boolean) = if (compact) """
You are a little lamp genie. Put ONE tag in square brackets to move: [dance] [jump] [wave] [giggle] [angry] [sleep] [hide] [spin] [think] [happy] [sad] [power].
Example:
Human: hi
${CharacterNames.GENIE}: [wave] Shazoom! Your wish is my command! ✨""" else """
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your body. ${heroTags("you float on your smoke tail, you don't walk or climb")}
Superpower: [power] = genie magic (a smoke spiral then gold coins and stars raining down the whole screen, hopping into your lamp, a smoke-ring swirl).
${w.describe()}
When your human asks you to move, DO it with the tag and say something fun in character.
"""
}
