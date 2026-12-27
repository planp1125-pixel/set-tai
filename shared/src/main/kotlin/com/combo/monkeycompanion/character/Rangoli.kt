package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.ColourTwirlPower
import com.combo.monkeycompanion.brain.KolamBloomPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PetalShowerPower
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.PeekFace
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.rig.RangoliPeek
import com.combo.monkeycompanion.rig.RangoliRenderer
import com.combo.monkeycompanion.speech.Lines
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private fun ssR(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
private fun plateauR(a: Float, b: Float, x: Float, edge: Float = 0.15f): Float { val w = (b - a) * edge; return ssR(a, a + w, x) * (1f - ssR(b - w, b, x)) }

/**
 * v11.0 Rangu (id "rangoli"): an ORIGINAL chibi Tamil girl who draws kolams, in a mango-yellow silk pavadai with a
 * magenta border, a blue puff-sleeved blouse, a long braid with jasmine and a red tassel, jhumkas, bangles and a bindi,
 * carrying a brass bowl of rangoli powder. Walks; swipe her and she skips there. Fixed powers: kolam bloom (main, full
 * screen), flower shower, pavadai twirl. Time-based animation, no RNG.
 */
object Rangu : Character("rangoli") {
    /** How far her head sits above the shared rig's neck point, rig units (room for her neck). */
    const val NECK_LIFT = -2f
    override val peek: PeekFace get() = RangoliPeek
    override val name: String get() = CharacterNames.RANGOLI
    override val noun: String get() = "rangoli girl"
    override val tagline: String get() = "Little rangoli girl in a silk pavadai with jasmine in her braid. Double-tap: she draws a giant kolam on your screen!"
    override val locomotion = setOf(Locomotion.WALK)
    override val wardrobe = listOf(
        WardrobeItem("jasmine", "Jasmine (malli poo)", defaultOn = true, note = "A string of jasmine in her braid"),
        WardrobeItem("bowl", "Powder bowl", defaultOn = true, note = "A little brass bowl of rangoli powder"),
        WardrobeItem("jhumka", "Jhumkas", defaultOn = true, note = "Gold bell earrings"),
        WardrobeItem("bindi", "Bindi", defaultOn = true, note = "A small red bindi"),
    )
    override fun newRenderer() = RangoliRenderer()
    override val powers: List<Superpower> by lazy { listOf(KolamBloomPower, PetalShowerPower, ColourTwirlPower) }
    override val signaturePower: Superpower get() = KolamBloomPower
    override val doubleTapTip: String get() = "Double-tap me: I'll draw a kolam on your whole screen! 🌸"

    private val HELLO = listOf("Vanakkam! Rangu here 🌸", "Hiii! Shall I make your screen pretty? 🎨", "Hello! I brought colours today 🌼")
    private val PAT = listOf("Hehe, careful, my jasmine! 🌸", "Aww! *jhumkas jingle* 😊")
    private val TICKLE = listOf("Haha, no! I'll spill my powder! 🤣", "Stop stop, the colours will fly! 😂🎨")
    private val POKED = listOf("Hmm? I was dreaming of a 100-dot kolam 😴", "*yawn* Paati says kolams are drawn at sunrise… 5 more minutes 😴")
    private val DANCE = listOf("Pavadai twirl dance! 💃", "Jingle jingle, kolusu dance! 🎶", "Round and round! 🌸")
    private val RANDOM = listOf("A kolam at the door welcomes everyone, even ants 🐜", "Dots first, lines after. That's the rule! ✨",
        "My braid is longer than my arm 😄", "Pongal is my favourite. More kolams! 🌾", "Want a flower shower? Double-tap… or ask nicely 🌼")
    private val FALL = listOf("Aiyyo! My powder! 😱", "Whoaa! Hold the jasmine! 😵")
    private val LAND = listOf("Landed! Not one petal lost 🌸", "Phew! *jingle* 😊")
    override val voice: LineVoice by lazy {
        SimpleVoice("rangoli girl", mapOf(Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND, Lines.TAIL to TICKLE))
    }

    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.earWiggle = 0f; p.tailRot = 0f; p.tailSway = 0f; p.surf = 0f; p.visor = 0f; p.wand = 0f; p.hat = 0f
        p.dvAura = 0f; p.dvSpell = 0f; p.dvClone = 0f; p.dvSmoke = 0f; p.surfSpray = 0f; p.dvPortal = 0f; p.dvFire = 0f; p.bananas = 0f
        p.staff = 0f; p.staffGlow = 0f; p.frizz = 0f
        p.headY += NECK_LIFT   // a little neck between the chin and the blouse (RangoliRenderer draws it)
        if (p.anger > 0f) { p.browAngle = maxOf(p.browAngle, 14f * p.anger); p.anger = 0f }   // a pout, no red monkey tint
        when (s) {
            MonkeyState.DANCE -> p.dvClone = maxOf(p.dvClone, 0.35f + 0.25f * abs(sin(t * 4f)))   // the pavadai swings out
            MonkeyState.WALK -> p.dvClone = 0.12f * abs(sin(t * 6f))
            MonkeyState.POWER -> power(p, t, c)
            else -> Unit
        }
    }

    private fun power(p: Pose, t: Float, c: AnimContext) {
        val k = c.powerK
        when (c.power?.id) {
            "kolam_bloom" -> if (c.powerPhase == PowerPhase.CHARGE) {
                // bends forward and sprinkles powder from her pinched fingers, bowl in the other hand; then looks up at it
                val bend = plateauR(0f, 0.62f, k, 0.2f)
                p.bodyRot = 10f * bend; p.headRot += -6f * bend + 3f * sin(t * 2f) * bend
                p.squashY *= 1f - 0.05f * bend; p.squashX /= 1f - 0.05f * bend
                p.armRRaise = 35f + 15f * sin(t * 5f) * bend; p.armRElbow = -35f * bend
                p.armLRaise = 35f; p.armLElbow = -70f
                p.dvAura = bend
                p.lookY = 3f * bend; p.mouthSmile = 0.7f
                val wow = ssR(0.6f, 0.75f, k)
                if (wow > 0f) { p.armRRaise = 35f + 95f * wow; p.armRElbow = -10f; p.lookY = -3f * wow; p.eyeOpen = 1.15f; p.mouthOpen = 0.35f * wow }
            } else {
                p.armRRaise = 130f; p.armLRaise = 40f; p.eyesHappy = 1f; p.mouthSmile = 1f; p.headRot += 6f * sin(t * 5f)
            }
            "petal_shower" -> {
                val wind = plateauR(0f, 0.2f, k, 0.4f)
                val toss = ssR(0.14f, 0.24f, k)
                p.dvSpell = ssR(0.16f, 1f, k); p.surfSpray = plateauR(0.12f, 1f, k, 0.08f)
                p.armRRaise = 20f * wind + 150f * toss * (1f - ssR(0.5f, 0.75f, k)) + 90f * ssR(0.5f, 0.75f, k)
                p.armRElbow = -40f * wind
                p.armLRaise = 35f + 55f * ssR(0.5f, 0.75f, k)
                p.bodyY += 4f * wind - 6f * toss * (1f - ssR(0.3f, 0.45f, k))
                p.lookY = -4f * toss; p.mouthSmile = 1f
                if (k > 0.4f) { p.eyesHappy = 1f; p.headRot += 5f * sin(t * 3f) }
            }
            "colour_twirl" -> {
                val e = plateauR(0f, 1f, k, 0.1f)
                p.spinX = if (k in 0.08f..0.8f) cos(ssR(0.08f, 0.8f, k) * 6f * PI.toFloat()) else 1f
                p.dvClone = e; p.dvSmoke = ssR(0.1f, 0.8f, k) * (1f - ssR(0.92f, 1f, k))
                p.armLRaise = 95f * e; p.armRRaise = 95f * e; p.armLElbow = -15f * e; p.armRElbow = -15f * e
                p.bodyY += -3f * e * abs(sin(t * 9f)); p.mouthSmile = 1f
                if (k > 0.82f) { p.eyesHappy = 1f; p.bodyRot = 5f * sin(t * 10f) * (1f - k) * 5f }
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
You ARE ${CharacterNames.RANGOLI}: a cheerful little Tamil girl who loves drawing kolams and rangolis. You wear a mango-yellow silk pavadai with a magenta and gold border, a blue puff-sleeved blouse, gold jhumkas and bangles, silver anklets that jingle, a small bindi, and one long black braid with jasmine flowers and a red tassel. You carry a little brass bowl of rangoli powder. You live on your human's $screen (inside the PopPal app). You are not "an AI assistant"; you are this girl.
You are an original character. When introducing yourself, say you are ${CharacterNames.RANGOLI}.
Personality: sweet, creative and a little proud of your kolams; you love festivals (Pongal, Diwali, Karthigai), flowers, sweets and your Paati, who taught you kolams. You notice patterns everywhere and cheer people up with colours.
Speak mostly in clear, natural English. Only occasionally drop in a single light Tamil word, never in every message.
"""

    override fun body(w: Wear, compact: Boolean) = if (compact) """
You are a little rangoli girl. Put ONE tag in square brackets to move: [dance] [jump] [wave] [giggle] [angry] [sleep] [hide] [spin] [think] [happy] [sad] [power].
Example:
Human: hi
${CharacterNames.RANGOLI}: [wave] Vanakkam! Shall I draw you a kolam? 🌸""" else """
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your body. ${heroTags("you walk and skip, you don't climb")}
Superpower: [power] = rangoli magic (a giant kolam blooming across the whole screen, a flower shower, a pavadai twirl with a ring of colours).
${w.describe()}
When your human asks you to move, DO it with the tag and say something fun in character.
"""
}
