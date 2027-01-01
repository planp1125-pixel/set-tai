package com.combo.monkeycompanion.brain

import com.combo.monkeycompanion.speech.Lines
import kotlin.random.Random

// v10.106 signature intros and exits: every character arrives in its own way (when the overlay starts and right after
// you pick it) and leaves in its own way (Quit from the overlay, or Stop in the notification). Each one is a short
// routine built mostly from the character's OWN powers: a [SignatureShow] is a Superpower whose legs borrow another
// power's pose and screen effect ([SigStep.source], optionally only part of it via [SigStep.k0]..[SigStep.k1]), plus
// a few new moves of its own ([SigStep.kind], drawn by rig.SignaturePoses) and effects ([SigStep.fx], rig.SignatureFx).
// The host flies it like any power; it never shows in the power menu and is never picked at random.

/** How a leg fades the body: [NONE] fully visible, [HIDDEN] not drawn, [IN] fades in at the start, [OUT] fades out at the end. */
object SigFade { const val NONE = 0; const val HIDDEN = 1; const val IN = 2; const val OUT = 3; const val IN_FAST = 4 }

/** New moves (no existing power has them). Drawn by rig.SignaturePoses. */
object SigPose {
    const val NONE = 0
    const val RUN = 1; const val FLOAT = 2; const val FLY = 3; const val JETS = 4; const val SKATE = 5; const val TIPTOE = 6
    const val ZIP = 7; const val GLIDE = 8; const val FLAP = 9; const val SWING = 10
    const val HELLO = 20; const val BYE = 21; const val BOW = 22; const val JUGGLE = 23; const val SALUTE = 24; const val KISS = 25
    const val SHAKA = 26; const val KNEEL = 27; const val LICK_PAW = 28; const val CHEESE = 29; const val TRUMPET = 30
    const val YAWN = 31; const val CURL_SLEEP = 32; const val ROCKET_PREP = 33; const val ROCKET_UP = 34; const val POOF = 35
    const val FOLD_HANDS = 36; const val RISE = 37; const val DIVE = 38; const val LOOK_AROUND = 39; const val SKID = 40
    const val HERO = 41; const val SNEEZE = 42; const val BOOT = 43; const val SHUTDOWN = 44; const val THUD = 45
    const val ARMS_FOLD = 46; const val POOF_IN = 47; const val WICKED_BYE = 48
    const val VANAKKAM = 60; const val NATYA_WALK = 61; const val NATYA_BOW = 62
    const val VEERA_WALK = 63; const val VEERA_SALUTE = 64; const val VEERA_WHIRL_OUT = 65
    const val APPU_DESCEND = 66; const val APPU_ASCEND = 67
    const val TARA_DROP = 68; const val TARA_LAND = 69; const val TARA_BOUNCE = 70; const val TARA_FLYUP = 71
    const val KAAVAL_GALLOP = 72; const val KAAVAL_REAR = 73; const val KAAVAL_LAND = 74; const val KAAVAL_SALUTE = 75; const val KAAVAL_MOUNT = 76
    const val PROF_POOF_IN = 77; const val PROF_GLASSES = 78; const val PROF_FIZZ = 79; const val PROF_POOF_OUT = 80
    const val ZOE_WAIT = 81; const val ZOE_STEP_OUT = 82; const val ZOE_PAINT_DOOR = 83; const val ZOE_STEP_IN = 84
    const val PAATI_WALK = 85; const val AUTO_DRIVE = 86; const val PANDA_ROLL = 87; const val FROG_HOP = 88; const val HEN_HOP = 89; const val CAMO_APPEAR = 90; const val CAMO_VANISH = 91   // v10.127
}

/** New screen effects (drawn by rig.SignatureFx in screen-effect legs: CHARGE / BLUR). */
object SigFx {
    const val NONE = 0; const val SPEED = 1; const val BEAM = 2; const val WAVE = 3; const val BUBBLES = 4; const val PETALS = 5
    const val DUST = 6; const val SPARKLE_TRAIL = 7; const val FREEZE = 8; const val CHEESE = 9; const val HOLE = 10
    const val SMOKE_TRAIL = 11; const val CHEESE_HOLE = 12; const val BELLS = 13; const val UFO_BEAM = 14
    /** v10.111 Kaaval Veeran: a midnight sky (moon and stars) and hoof dust round him. */
    const val NIGHT = 15
    /** v10.114 Zoe's painted door: paints itself on and opens / closes behind her / she paints it / she walks in. */
    const val DOOR_IN = 16; const val DOOR_SHUT = 17; const val DOOR_PAINT = 18; const val DOOR_LEAVE = 19
}

/**
 * One leg of a signature routine: a power phase for [secs] seconds. [source] lends its pose and screen effect, run over
 * its own progress [k0]..[k1]; with no source the leg's [kind] is drawn instead. [tx],[ty] move the body (screen
 * fractions, NaN = stay), [glide]/[swell] make a surfing ride. [fade] and [fx] as above.
 */
class SigStep(
    val phase: PowerPhase, val secs: Float, val source: Superpower? = null, val k0: Float = 0f, val k1: Float = 1f,
    val kind: Int = SigPose.NONE, val fade: Int = SigFade.NONE, val tx: Float = Float.NaN, val ty: Float = Float.NaN,
    val bend: Float = 0f, val fx: Int = SigFx.NONE, val glide: Float = 0f, val swell: Float = 0f,
) {
    /** The source power's progress for this leg's progress [k]. */
    fun mapK(k: Float) = k0 + (k1 - k0) * k.coerceIn(0f, 1f)
    /** Body opacity (multiplies the pose's own fade) at progress [k]. */
    fun fadeAt(k: Float): Float {
        fun s(e0: Float, e1: Float, x: Float): Float { val q = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return q * q * (3f - 2f * q) }
        return when (fade) {
            SigFade.HIDDEN -> 0f
            SigFade.IN -> s(0f, 0.35f, k)
            SigFade.IN_FAST -> s(0f, 0.12f, k)
            SigFade.OUT -> 1f - s(0.55f, 0.95f, k)
            else -> 1f
        }
    }
}

/**
 * A character's signature intro or exit. The plan is built fresh each time from where the body is ([plan] gets the
 * landing spot for an intro, the current spot for an exit) and the legs it used are kept for [stepAt].
 */
class SignatureShow(val charId: String, val exit: Boolean, private val legs: (x0: Float, y0: Float, edge: Float) -> List<SigStep>) :
    Superpower("sig_${if (exit) "out" else "in"}_$charId", if (exit) "Goodbye" else "Hello", "Signature ${if (exit) "exit" else "intro"}", emptySet()) {
    private var built: List<SigStep> = emptyList()
    override val startLines: List<String> get() = if (exit) Signatures.byeLines(charId) else Lines.HELLO
    override val landLines: List<String> get() = if (exit) Signatures.byeLines(charId) else Lines.HELLO
    override val crashChance get() = 0f
    override val randomPick get() = false

    /** The legs only (for previews and tests): [x0] the spot, arriving from / leaving to the nearer edge. */
    fun legs(x0: Float, y0: Float = 0f): List<SigStep> = legs(x0, y0, if (x0 < 0.5f) 0f else 1f)

    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random): List<PowerStep> {
        built = legs(x0, y0)
        return built.map { PowerStep(it.phase, it.secs, it.tx, it.ty, it.bend, it.glide, it.swell) }
    }

    fun stepAt(index: Int): SigStep? = built.getOrNull(index)
    /** Legs in the plan last built by [plan]. */
    val legCount: Int get() = built.size
    val totalSecs: Float get() = legs(0.5f).fold(0f) { a, s -> a + s.secs }
}

private val N = Float.NaN

object Signatures {
    /** Never longer than this (seconds), so opening and closing stay quick. */
    const val MAX_SECS = 7.6f

    private fun hide(e: Float, y: Float) = SigStep(PowerPhase.TELEPORT, 0.06f, fade = SigFade.HIDDEN, tx = e, ty = y)
    private fun hello(secs: Float = 0.8f) = SigStep(PowerPhase.POSE, secs, kind = SigPose.HELLO)
    private fun bye(secs: Float = 0.8f) = SigStep(PowerPhase.POSE, secs, kind = SigPose.BYE)

    private val INTROS: Map<String, (Float, Float, Float) -> List<SigStep>> = mapOf(
        // Pogo: swings in from the edge, lands and juggles bananas
        "monkey" to { x0, _, e -> listOf(hide(e, 0.35f), SigStep(PowerPhase.FLY, 1.3f, kind = SigPose.SWING, fade = SigFade.IN, tx = x0, ty = 0f, bend = 0.25f),
            SigStep(PowerPhase.CHARGE, 2.6f, kind = SigPose.JUGGLE, fx = SigFx.DUST), hello()) },
        // Tutty: red smoke portal, he pops out grinning, his shadow clones flash once
        "devil" to { _, _, _ -> listOf(SigStep(PowerPhase.TELEPORT, 1.5f, VanishPortalPower, 0.45f, 1f, fade = SigFade.IN_FAST),
            SigStep(PowerPhase.POSE, 1.4f, ShadowClonePower, 0.1f, 0.6f), hello(0.7f)) },
        // Angel: floats down in a beam of light, halo spins
        "angel" to { x0, _, _ -> listOf(hide(x0, 0.75f), SigStep(PowerPhase.BLUR, 1.8f, kind = SigPose.FLOAT, fade = SigFade.IN, tx = x0, ty = 0f, fx = SigFx.BEAM),
            SigStep(PowerPhase.POSE, 2.6f, HaloSpinPower), hello(0.6f)) },
        // Gajju: flies in looping with his ears, a mid-air twirl, a soft landing and a happy trumpet
        "gajju" to { x0, _, e -> listOf(hide(e, 0.6f), SigStep(PowerPhase.FLY, 2.0f, kind = SigPose.FLAP, fade = SigFade.IN, tx = x0, ty = 0f, bend = 0.32f),
            SigStep(PowerPhase.POSE, 1.2f, kind = SigPose.TRUMPET), hello(0.6f)) },
        // Zoom: swoops in, lands in the hero kneel, a heat-vision flash
        "superboy" to { x0, _, e -> listOf(hide(e, 0.85f), SigStep(PowerPhase.FLY, 1.3f, kind = SigPose.FLY, fade = SigFade.IN, tx = x0, ty = 0f, bend = 0.2f),
            SigStep(PowerPhase.CHARGE, 0.9f, kind = SigPose.KNEEL, fx = SigFx.DUST), SigStep(PowerPhase.LASER, 1.7f, HeatVisionPower),
            SigStep(PowerPhase.POSE, 0.7f, kind = SigPose.HERO)) },
        // Bolt: armour jets roar in, a hover-brake, then a confetti rocket
        "armour" to { x0, _, e -> listOf(hide(e, 0.8f), SigStep(PowerPhase.FLY, 1.4f, kind = SigPose.JETS, fade = SigFade.IN, tx = x0, ty = 0.12f, bend = 0.2f),
            SigStep(PowerPhase.DROOP, 0.5f, kind = SigPose.JETS), SigStep(PowerPhase.BLUR, 0.3f, kind = SigPose.THUD, tx = x0, ty = 0f, fx = SigFx.DUST),
            SigStep(PowerPhase.CONFETTI, 2.4f, ConfettiRocketsPower), hello(0.6f)) },
        // Masko: time freezes (the screen tints), a magician's puff and he is suddenly there, taking a bow
        "mask" to { _, _, _ -> listOf(SigStep(PowerPhase.CHARGE, 1.2f, fade = SigFade.HIDDEN, fx = SigFx.FREEZE),
            SigStep(PowerPhase.CHARGE, 0.9f, kind = SigPose.POOF_IN, fade = SigFade.IN_FAST, fx = SigFx.FREEZE),
            SigStep(PowerPhase.POSE, 1.3f, kind = SigPose.BOW), hello(0.6f)) },
        // Skye: rockets in on her Diwali rocket and lights a sky show
        "rocketgirl" to { x0, _, e -> listOf(hide(e, 0.6f), SigStep(PowerPhase.FLY, 1.4f, RocketBoostPower, fade = SigFade.IN, tx = x0, ty = 0.03f, bend = -0.25f),
            SigStep(PowerPhase.LAND, 0.4f, RocketBoostPower, tx = N, ty = 0f),
            SigStep(PowerPhase.CONFETTI, com.combo.monkeycompanion.rig.SkyShow.SHOW_SECS.coerceAtMost(3.8f), SkyBurstPower), hello(0.6f)) },
        // Billa: tiptoes in sneakily, looks around, sits and licks a paw
        "billa" to { x0, _, e -> listOf(hide(e, 0f), SigStep(PowerPhase.BLUR, 1.8f, kind = SigPose.TIPTOE, fade = SigFade.IN, tx = x0, ty = 0f),
            SigStep(PowerPhase.POSE, 1.1f, kind = SigPose.LOOK_AROUND), SigStep(PowerPhase.POSE, 1.6f, kind = SigPose.LICK_PAW)) },
        // Chittu: zips across the whole screen as a blur, skids to a stop, holds up a cheese
        "chittu" to { x0, _, e -> listOf(hide(e, 0f), SigStep(PowerPhase.BLUR, 0.7f, kind = SigPose.ZIP, fade = SigFade.IN_FAST, tx = 1f - e, ty = 0f, fx = SigFx.SPEED),
            SigStep(PowerPhase.BLUR, 0.6f, kind = SigPose.ZIP, tx = x0, ty = 0f, fx = SigFx.SPEED), SigStep(PowerPhase.CHARGE, 0.45f, kind = SigPose.SKID, fx = SigFx.DUST),
            SigStep(PowerPhase.CHARGE, 1.5f, kind = SigPose.CHEESE, fx = SigFx.CHEESE)) },
        // Parry: flies in flapping, then delivers a letter that opens into his hello
        "parrot" to { x0, _, e -> listOf(hide(e, 0.6f), SigStep(PowerPhase.FLY, 1.4f, kind = SigPose.FLAP, fade = SigFade.IN, tx = x0, ty = 0f, bend = 0.25f),
            SigStep(PowerPhase.POSE, 3.4f, LetterDeliveryPower)) },
        // Puff: flies in, lands and breathes a big fire blast across the screen
        "dragon" to { x0, _, e -> listOf(hide(e, 0.6f), SigStep(PowerPhase.FLY, 1.4f, kind = SigPose.FLAP, fade = SigFade.IN, tx = x0, ty = 0f, bend = 0.25f),
            SigStep(PowerPhase.BREATH, 2.6f, FireBreathPower, tx = x0, ty = 0f), hello(0.7f)) },
        // Minmini: the screen dims, tiny lights gather from everywhere and she glows into view
        "firefly" to { _, _, _ -> listOf(SigStep(PowerPhase.CHARGE, 1.4f, NightSwarmPower, 0f, 0.32f, fade = SigFade.HIDDEN),
            SigStep(PowerPhase.CHARGE, 1.4f, NightSwarmPower, 0.32f, 0.62f, fade = SigFade.IN), hello(0.8f)) },
        // Pei Kutti: the lights flicker, then BOO! and a giggle
        "ghost" to { _, _, _ -> listOf(SigStep(PowerPhase.CHARGE, 1.6f, GhostBooPower, 0.2f, 1f, fade = SigFade.HIDDEN),
            SigStep(PowerPhase.POSE, 1.8f, GhostBooPower, fade = SigFade.IN_FAST)) },
        // Echo: glides in out of nowhere and tips his hat
        "hollowman" to { x0, _, e -> listOf(hide(e, 0f), SigStep(PowerPhase.BLUR, 1.6f, kind = SigPose.GLIDE, fade = SigFade.IN, tx = x0, ty = 0f),
            SigStep(PowerPhase.POSE, 2.9f, HatTipPower)) },
        // Wavy: rides a wave in from the side and ends with a spray carve
        "surfer" to { x0, _, e -> listOf(hide(e, 0.03f), SigStep(PowerPhase.FLY, 2.6f, SprayCarvePower, fade = SigFade.IN, tx = x0, ty = 0.03f, glide = 1f, swell = 0.12f),
            SigStep(PowerPhase.LAND, 0.5f, SprayCarvePower, tx = N, ty = 0f), SigStep(PowerPhase.POSE, 0.9f, kind = SigPose.SHAKA)) },
        // Rollie: skates in, kickflip
        "skater" to { x0, _, e -> listOf(hide(e, 0f), SigStep(PowerPhase.BLUR, 1.4f, kind = SigPose.SKATE, fade = SigFade.IN, tx = x0, ty = 0f),
            SigStep(PowerPhase.POSE, 2.6f, KickflipShowPower), hello(0.6f)) },
        // Meenu: bubbles rise, she swims up through them, then a tail splash
        "mermaid" to { _, _, _ -> listOf(SigStep(PowerPhase.CHARGE, 0.6f, fade = SigFade.HIDDEN, fx = SigFx.BUBBLES),
            SigStep(PowerPhase.CHARGE, 1.2f, kind = SigPose.RISE, fade = SigFade.IN, fx = SigFx.BUBBLES), SigStep(PowerPhase.POSE, 2.6f, TailSplashPower)) },
        // Rangu: flowers shower down, she draws a quick kolam at her feet, then waves
        "rangoli" to { _, _, _ -> listOf(SigStep(PowerPhase.CHARGE, 1.2f, kind = SigPose.FOLD_HANDS, fade = SigFade.IN, fx = SigFx.PETALS),
            SigStep(PowerPhase.CHARGE, 3.0f, KolamBloomPower, 0f, 0.6f), hello(0.7f)) },
        // Jinu: whooshes up out of his lamp in lilac smoke, arms folded
        "genie" to { _, _, _ -> listOf(SigStep(PowerPhase.POSE, 1.8f, LampHopPower, 0.45f, 1f), SigStep(PowerPhase.POSE, 1.0f, kind = SigPose.ARMS_FOLD), hello(0.6f)) },
        // Tinku-Bot: rocket feet fly him in, a clunky landing, his screen face boots up and a laser scan line
        "robot" to { x0, _, e -> listOf(hide(e, 0.5f), SigStep(PowerPhase.FLY, 1.3f, kind = SigPose.JETS, fade = SigFade.IN, tx = x0, ty = 0.08f, bend = 0.2f),
            SigStep(PowerPhase.BLUR, 0.3f, kind = SigPose.THUD, tx = x0, ty = 0f, fx = SigFx.DUST), SigStep(PowerPhase.POSE, 1.3f, kind = SigPose.BOOT),
            SigStep(PowerPhase.CHARGE, 1.8f, LaserScanPower, 0f, 0.55f)) },
        // Skully: lies in a pile of bones that hop together into him, the skull last
        "skeleton" to { _, _, _ -> listOf(SigStep(PowerPhase.POSE, 2.2f, FallApartPower, 0.42f, 1f, fade = SigFade.IN_FAST), hello(0.7f)) },
        // Natya: walks in gracefully with her bells, then the guru vanakkam
        "natya" to { x0, _, e -> listOf(hide(e, 0f), SigStep(PowerPhase.BLUR, 1.6f, kind = SigPose.NATYA_WALK, fade = SigFade.IN, tx = x0, ty = 0f, fx = SigFx.BELLS),
            SigStep(PowerPhase.CHARGE, com.combo.monkeycompanion.character.Natya.VANAKKAM_SECS, kind = SigPose.VANAKKAM)) },
        // Zorp: descends from the top in a glowing cyan warp beam, fires a quick tractor-beam preview, and waves hello
        "alien" to { x0, _, _ -> listOf(hide(x0, 0.85f),
            SigStep(PowerPhase.BLUR, 1.5f, kind = SigPose.FLOAT, fade = SigFade.IN, tx = x0, ty = 0f, fx = SigFx.UFO_BEAM),
            SigStep(PowerPhase.CHARGE, 1.9f, TractorBeamPower, 0f, 0.45f), hello(0.75f)) },
        // Veera: walks in twirling her kambu at her side, then the silambam salute (stick across, tip to the floor, a bow)
        "veera" to { x0, _, e -> listOf(hide(e, 0f), SigStep(PowerPhase.BLUR, 1.6f, kind = SigPose.VEERA_WALK, fade = SigFade.IN, tx = x0, ty = 0f),
            SigStep(PowerPhase.POSE, 2.6f, kind = SigPose.VEERA_SALUTE)) },
        // Astro Appu: floats down from the top of the screen on soft puffs from his backpack, lands lightly and waves
        "astro" to { x0, _, e -> listOf(hide(e, 0.6f),
            SigStep(PowerPhase.BLUR, 3.0f, kind = SigPose.APPU_DESCEND, fade = SigFade.IN, tx = x0, ty = 0f, bend = 0.15f),
            hello(0.9f)) },
        // Tara: drops in from the top of the screen with a somersault, lands on her rope (it dips and bounces), wobbles, ta-da
        "tara" to { x0, _, _ -> listOf(hide(x0, 1f),
            SigStep(PowerPhase.BLUR, 0.85f, kind = SigPose.TARA_DROP, fade = SigFade.IN, tx = x0, ty = 0f),
            SigStep(PowerPhase.POSE, 2.2f, kind = SigPose.TARA_LAND)) },
        // Kaaval Veeran: midnight falls, he gallops in on Vellai, she rears up as his lantern flares, he hops down and salutes
        // Professor: POOF, a cloud of coloured smoke and he is standing in it, coughing and fanning it away; glasses up, hello
        "professor" to { x0, _, _ -> listOf(SigStep(PowerPhase.TELEPORT, 0.06f, fade = SigFade.HIDDEN, tx = x0, ty = 0f),
            SigStep(PowerPhase.POSE, 2.6f, kind = SigPose.PROF_POOF_IN), SigStep(PowerPhase.POSE, 1.3f, kind = SigPose.PROF_GLASSES), hello(0.9f)) },
        // Paati: shuffles in from the edge, then hello
        "paati" to { x0, _, e -> listOf(hide(e, 0f), SigStep(PowerPhase.BLUR, 1.6f, kind = SigPose.PAATI_WALK, fade = SigFade.IN, tx = x0, ty = 0f), hello(1.1f)) },
        // Camo: first only glass, then all his lights switch on, then hello
        "chameleon" to { _, _, _ -> listOf(SigStep(PowerPhase.POSE, 2.4f, kind = SigPose.CAMO_APPEAR, fade = SigFade.IN), hello(1.1f)) },
        // Clucky: her nest hops in from the edge, then hello
        "hen" to { x0, _, e -> listOf(hide(e, 0f), SigStep(PowerPhase.BLUR, 1.7f, kind = SigPose.HEN_HOP, fade = SigFade.IN_FAST, tx = x0, ty = 0f), hello(1.1f)) },
        // Tavvu: three big hops from the edge, then hello
        "frog" to { x0, _, e -> listOf(hide(e, 0f), SigStep(PowerPhase.BLUR, 1.5f, kind = SigPose.FROG_HOP, fade = SigFade.IN_FAST, tx = x0, ty = 0f), hello(1.1f)) },
        // Bubbu: rolls in like a ball, pops open, then hello
        "panda" to { x0, _, e -> listOf(hide(e, 0f), SigStep(PowerPhase.BLUR, 1.3f, kind = SigPose.PANDA_ROLL, fade = SigFade.IN_FAST, tx = x0, ty = 0f, fx = SigFx.DUST), hello(1.1f)) },
        // Auto Anna: drives in fast from the edge, brakes in a cloud of dust, then hello
        "auto" to { x0, _, e -> listOf(hide(e, 0f), SigStep(PowerPhase.BLUR, 1.2f, kind = SigPose.AUTO_DRIVE, fade = SigFade.IN, tx = x0, ty = 0f, fx = SigFx.DUST), hello(1.1f)) },
        // Zoe: a door sprays itself onto the wall and swings open, she steps out, it closes and the paint fades; a wave
        "zoe" to { x0, _, _ -> listOf(SigStep(PowerPhase.TELEPORT, 0.06f, fade = SigFade.HIDDEN, tx = x0, ty = 0f),
            SigStep(PowerPhase.CHARGE, 2.6f, kind = SigPose.ZOE_WAIT, fade = SigFade.HIDDEN, fx = SigFx.DOOR_IN),
            SigStep(PowerPhase.CHARGE, 1.5f, kind = SigPose.ZOE_STEP_OUT, fade = SigFade.IN_FAST, fx = SigFx.DOOR_SHUT), hello(0.9f)) },
        "kaaval" to { x0, _, e -> listOf(hide(e, 0f),
            SigStep(PowerPhase.BLUR, 2.0f, kind = SigPose.KAAVAL_GALLOP, fade = SigFade.IN_FAST, tx = x0, ty = 0f, fx = SigFx.NIGHT),
            SigStep(PowerPhase.CHARGE, 1.5f, kind = SigPose.KAAVAL_REAR, fx = SigFx.NIGHT),
            SigStep(PowerPhase.POSE, 1.8f, kind = SigPose.KAAVAL_LAND)) },
    )

    private val EXITS: Map<String, (Float, Float, Float) -> List<SigStep>> = mapOf(
        // Pogo: lights his banana rocket and blasts off the top of the screen
        "monkey" to { x0, _, _ -> listOf(SigStep(PowerPhase.CHARGE, 1.3f, kind = SigPose.ROCKET_PREP),
            SigStep(PowerPhase.BLUR, 1.5f, kind = SigPose.ROCKET_UP, fade = SigFade.OUT, tx = x0, ty = 1f, fx = SigFx.SMOKE_TRAIL)) },
        // Tutty: a wicked wave, then he drops into his red portal
        "devil" to { _, _, _ -> listOf(SigStep(PowerPhase.POSE, 0.9f, kind = SigPose.WICKED_BYE), SigStep(PowerPhase.TELEPORT, 1.3f, VanishPortalPower, 0f, 0.5f, fade = SigFade.OUT)) },
        // Angel: blows a kiss and flies up out of the top in a trail of gold sparkles
        "angel" to { x0, _, _ -> listOf(SigStep(PowerPhase.POSE, 1.0f, kind = SigPose.KISS),
            SigStep(PowerPhase.BLUR, 1.7f, kind = SigPose.FLOAT, fade = SigFade.OUT, tx = x0, ty = 1f, fx = SigFx.SPARKLE_TRAIL)) },
        // Gajju: trumpets goodbye and flies off the side flapping his ears
        "gajju" to { _, _, e -> listOf(SigStep(PowerPhase.POSE, 1.0f, kind = SigPose.TRUMPET), SigStep(PowerPhase.FLY, 1.8f, kind = SigPose.FLAP, fade = SigFade.OUT, tx = e, ty = 0.7f, bend = -0.3f)) },
        // Zoom: salutes, crouches and launches straight up in a super-speed blur
        "superboy" to { x0, _, _ -> listOf(SigStep(PowerPhase.POSE, 0.9f, kind = SigPose.SALUTE), SigStep(PowerPhase.BLUR, 1.0f, kind = SigPose.FLY, fade = SigFade.OUT, tx = x0, ty = 1f, fx = SigFx.SPEED)) },
        // Bolt: jets fire up, a wobbly hover, then he blasts off
        "armour" to { x0, _, _ -> listOf(SigStep(PowerPhase.POSE, 0.8f, kind = SigPose.SALUTE), SigStep(PowerPhase.DROOP, 0.7f, kind = SigPose.JETS),
            SigStep(PowerPhase.BLUR, 1.3f, kind = SigPose.JETS, fade = SigFade.OUT, tx = x0, ty = 1f, fx = SigFx.SMOKE_TRAIL)) },
        // Masko: a dramatic bow, then a magician's puff and he is gone
        "mask" to { _, _, _ -> listOf(SigStep(PowerPhase.POSE, 1.1f, kind = SigPose.BOW), SigStep(PowerPhase.POSE, 1.5f, kind = SigPose.POOF)) },
        // Skye: jumps on her rocket and zooms off the top
        "rocketgirl" to { x0, _, _ -> listOf(bye(0.7f), SigStep(PowerPhase.TAKEOFF, 0.35f, RocketBoostPower, tx = x0, ty = 0.18f),
            SigStep(PowerPhase.FLY, 1.1f, RocketBoostPower, fade = SigFade.OUT, tx = x0, ty = 1f, bend = 0.1f)) },
        // Billa: a big yawn and stretch, then curls up asleep and fades out
        "billa" to { _, _, _ -> listOf(SigStep(PowerPhase.POSE, 1.2f, kind = SigPose.YAWN), SigStep(PowerPhase.POSE, 1.8f, kind = SigPose.CURL_SLEEP, fade = SigFade.OUT)) },
        // Chittu: grabs his cheese and zips off into a little mouse hole at the edge
        "chittu" to { _, _, e -> listOf(SigStep(PowerPhase.CHARGE, 0.9f, kind = SigPose.CHEESE, fx = SigFx.CHEESE_HOLE),
            SigStep(PowerPhase.BLUR, 0.7f, kind = SigPose.ZIP, fade = SigFade.OUT, tx = e, ty = 0f, fx = SigFx.HOLE)) },
        // Parry: "kee-kee, bye!" and flies away
        "parrot" to { _, _, e -> listOf(bye(0.8f), SigStep(PowerPhase.FLY, 1.6f, kind = SigPose.FLAP, fade = SigFade.OUT, tx = e, ty = 0.7f, bend = 0.25f)) },
        // Puff: sneezes a tiny flame by mistake, giggles and flies off
        "dragon" to { _, _, e -> listOf(SigStep(PowerPhase.POSE, 1.2f, kind = SigPose.SNEEZE), SigStep(PowerPhase.FLY, 1.5f, kind = SigPose.FLAP, fade = SigFade.OUT, tx = e, ty = 0.75f, bend = -0.25f)) },
        // Minmini: waves, and fades away as her firefly friends drift off
        "firefly" to { _, _, _ -> listOf(bye(0.8f), SigStep(PowerPhase.CHARGE, 2.0f, NightSwarmPower, 0.62f, 1f, fade = SigFade.OUT)) },
        // Pei Kutti: waves and drifts out through the edge
        "ghost" to { _, _, e -> listOf(bye(0.8f), SigStep(PowerPhase.FLY, 1.8f, EdgeDriftPower, fade = SigFade.OUT, tx = e, ty = 0.3f, bend = 0.06f)) },
        // Echo: tips his hat and glides away, fading out
        "hollowman" to { _, _, e -> listOf(SigStep(PowerPhase.POSE, 1.6f, HatTipPower, 0f, 0.6f), SigStep(PowerPhase.BLUR, 1.3f, kind = SigPose.GLIDE, fade = SigFade.OUT, tx = e, ty = 0f)) },
        // Wavy: a wave rolls in and she surfs away on it
        "surfer" to { _, _, e -> listOf(SigStep(PowerPhase.POSE, 0.6f, kind = SigPose.SHAKA), SigStep(PowerPhase.TAKEOFF, 0.4f, BigWavePower, tx = N, ty = 0.03f),
            SigStep(PowerPhase.FLY, 2.2f, BigWavePower, fade = SigFade.OUT, tx = e, ty = 0.03f, glide = 1f, swell = 0.12f)) },
        // Rollie: pushes off and skates away
        "skater" to { _, _, e -> listOf(bye(0.6f), SigStep(PowerPhase.BLUR, 1.4f, kind = SigPose.SKATE, fade = SigFade.OUT, tx = e, ty = 0f)) },
        // Meenu: waves her tail and dives down in a burst of bubbles
        "mermaid" to { _, _, _ -> listOf(bye(0.7f), SigStep(PowerPhase.CHARGE, 1.5f, kind = SigPose.DIVE, fade = SigFade.OUT, fx = SigFx.BUBBLES)) },
        // Rangu: folds her hands ("Poyittu varen!"), twirls and vanishes in a swirl of petals
        "rangoli" to { _, _, _ -> listOf(SigStep(PowerPhase.POSE, 1.1f, kind = SigPose.FOLD_HANDS), SigStep(PowerPhase.POSE, 2.0f, ColourTwirlPower, fade = SigFade.OUT)) },
        // Jinu: a bow, then he spirals back down into his lamp
        "genie" to { _, _, _ -> listOf(SigStep(PowerPhase.POSE, 0.9f, kind = SigPose.ARMS_FOLD), SigStep(PowerPhase.POSE, 1.6f, LampHopPower, 0f, 0.48f, fade = SigFade.OUT)) },
        // Tinku-Bot: "Shutting down…", his eyes turn off, then rocket feet carry him away
        "robot" to { x0, _, _ -> listOf(SigStep(PowerPhase.POSE, 1.6f, kind = SigPose.SHUTDOWN), SigStep(PowerPhase.BLUR, 1.1f, kind = SigPose.JETS, fade = SigFade.OUT, tx = x0, ty = 1f, fx = SigFx.SMOKE_TRAIL)) },
        // Skully: waves, his jaw clacks, then he falls apart into a pile of bones that fades away
        "skeleton" to { _, _, _ -> listOf(bye(0.8f), SigStep(PowerPhase.POSE, 1.8f, FallApartPower, 0f, 0.45f, fade = SigFade.OUT)) },
        // Natya: a namaskaram bow, then a twirl as she fades out with her bells jingling
        "natya" to { _, _, _ -> listOf(SigStep(PowerPhase.POSE, 1.4f, kind = SigPose.NATYA_BOW), SigStep(PowerPhase.POSE, 1.8f, NatyaTwirlPower, fade = SigFade.OUT)) },
        // Zorp: waves goodbye and warps straight up out of the screen in a cyan UFO beam
        "alien" to { x0, _, _ -> listOf(bye(0.8f),
            SigStep(PowerPhase.BLUR, 1.55f, kind = SigPose.FLOAT, fade = SigFade.OUT, tx = x0, ty = 1f, fx = SigFx.UFO_BEAM)) },
        // Veera: a quick salute, then her two-hand whirl speeds up until she spins into a blur and is gone
        "veera" to { _, _, _ -> listOf(SigStep(PowerPhase.POSE, 1.5f, kind = SigPose.VEERA_SALUTE), SigStep(PowerPhase.POSE, 2f, kind = SigPose.VEERA_WHIRL_OUT, fade = SigFade.OUT)) },
        // Astro Appu: waves bye, then puffs up off the floor and drifts away out of the top of the screen, still waving
        "astro" to { x0, _, _ -> listOf(bye(0.8f), SigStep(PowerPhase.BLUR, 2.2f, kind = SigPose.APPU_ASCEND, fade = SigFade.OUT, tx = x0, ty = 1f)) },
        // Tara: two bounces on her rope like a trampoline, then a big one that takes her up out of the top of the screen
        "tara" to { x0, _, _ -> listOf(SigStep(PowerPhase.POSE, 1.6f, kind = SigPose.TARA_BOUNCE),
            SigStep(PowerPhase.BLUR, 1.0f, kind = SigPose.TARA_FLYUP, fade = SigFade.OUT, tx = x0, ty = 1f)) },
        // Kaaval Veeran: a salute, night falls, Vellai appears in a puff of dust and he gallops off the nearer edge
        // Professor: his flask starts to fizz and rattle, a nervous look, POOF: the cloud swallows him and drifts away
        "professor" to { _, _, _ -> listOf(SigStep(PowerPhase.POSE, 1.6f, kind = SigPose.PROF_FIZZ), SigStep(PowerPhase.POSE, 2.6f, kind = SigPose.PROF_POOF_OUT, fade = SigFade.OUT)) },
        // Paati: waves, then shuffles out; Auto Anna: waves, then drives off
        "paati" to { _, _, e -> listOf(bye(1.1f), SigStep(PowerPhase.BLUR, 1.5f, kind = SigPose.PAATI_WALK, fade = SigFade.OUT, tx = e, ty = 0f)) },
        "chameleon" to { _, _, _ -> listOf(bye(1.1f), SigStep(PowerPhase.POSE, 2.2f, kind = SigPose.CAMO_VANISH, fade = SigFade.OUT)) },
        "hen" to { _, _, e -> listOf(bye(1.1f), SigStep(PowerPhase.BLUR, 1.6f, kind = SigPose.HEN_HOP, fade = SigFade.OUT, tx = e, ty = 0f)) },
        "frog" to { _, _, e -> listOf(bye(1.1f), SigStep(PowerPhase.BLUR, 1.4f, kind = SigPose.FROG_HOP, fade = SigFade.OUT, tx = e, ty = 0f)) },
        "panda" to { _, _, e -> listOf(bye(1.1f), SigStep(PowerPhase.BLUR, 1.3f, kind = SigPose.PANDA_ROLL, fade = SigFade.OUT, tx = e, ty = 0f, fx = SigFx.DUST)) },
        "auto" to { _, _, e -> listOf(bye(1.1f), SigStep(PowerPhase.BLUR, 1.1f, kind = SigPose.AUTO_DRIVE, fade = SigFade.OUT, tx = e, ty = 0f, fx = SigFx.DUST)) },
        // Zoe: a wave, she sprays a door round herself, it swings open, she steps in, it closes and the paint fades
        "zoe" to { _, _, _ -> listOf(bye(0.8f), SigStep(PowerPhase.CHARGE, 2.2f, kind = SigPose.ZOE_PAINT_DOOR, fx = SigFx.DOOR_PAINT),
            SigStep(PowerPhase.CHARGE, 1.6f, kind = SigPose.ZOE_STEP_IN, fade = SigFade.OUT, fx = SigFx.DOOR_LEAVE)) },
        "kaaval" to { x0, _, _ -> listOf(SigStep(PowerPhase.POSE, 1.4f, kind = SigPose.KAAVAL_SALUTE),
            SigStep(PowerPhase.CHARGE, 0.6f, kind = SigPose.KAAVAL_MOUNT, fx = SigFx.NIGHT),
            SigStep(PowerPhase.BLUR, 1.9f, kind = SigPose.KAAVAL_GALLOP, fade = SigFade.OUT, tx = if (x0 < 0.5f) 0f else 1f, ty = 0f, fx = SigFx.NIGHT)) },
    )

    private val BYE: Map<String, List<String>> = mapOf(
        "monkey" to listOf("Banana rocket, GO! Bye! 🍌🚀", "Blast off! See you soon! 🚀"),
        "devil" to listOf("Bye-bye, hehe! 😈", "Poof! Don't miss me too much 😈"),
        "angel" to listOf("Bye bye! Be kind today 😇💛", "Flying home… see you soon! 😇"),
        "gajju" to listOf("Paaaawoo! Bye bye! 🐘💙", "Gajju flying home! 🐘"),
        "superboy" to listOf("Up, up and away! 🦸", "Zoom out! Call me anytime! 🦸⚡"),
        "armour" to listOf("Jets on. Bolt out! 🤖", "Battery saving mode… bye! 🔋"),
        "mask" to listOf("And now… I disappear! 🎭", "Ta-daa! Gone! 🎭"),
        "rocketgirl" to listOf("Skye out! Whoosh! 🚀✨", "To the sky! Bye! 🚀"),
        "billa" to listOf("*yaaawn* Nap time… zzz 🐱", "Purr… wake me later 😴🐾"),
        "chittu" to listOf("Squeak! Bye! 🐭🧀", "Back to my hole! 🐭"),
        "parrot" to listOf("Kee-kee, bye! 🦜", "Parry signing off! ✉️🦜"),
        "dragon" to listOf("Ah… ACHOO! Oops! Bye! 🐉🔥", "Rawr-bye! 🐉"),
        "firefly" to listOf("Bye bye! Glowing off ✨", "See you in the dark! ✨"),
        "ghost" to listOf("Boo-bye! 👻", "Floating away… hehe 👻"),
        "hollowman" to listOf("You can't see me leave 😎", "*tips hat* Later! 🎩"),
        "surfer" to listOf("Catching the next wave! 🏄‍♀️", "Hang loose! Bye! 🤙"),
        "skater" to listOf("Rolling out! 🛹", "Later, skater! 🛹"),
        "mermaid" to listOf("Bye bye! Back to the sea 🧜‍♀️", "Splash! See you! 🫧"),
        "rangoli" to listOf("Poyittu varen! 🌸", "I'll go and come back! 🌸🙏"),
        "genie" to listOf("Your wish is my command… goodbye! 🪔", "Back into the lamp! 🪔"),
        "robot" to listOf("Shutting down… beep… boop… 🤖", "Tinku-Bot offline. Bye! 🤖"),
        "skeleton" to listOf("Bye-bye! *clack clack* 💀", "Time to fall apart! 💀"),
        "natya" to listOf("Vanakkam! See you soon 🙏💃", "Bye! Practice your steps! 💃"),
        "alien" to listOf("Beam me up! Bye, Earthling! 🛸✨", "Back to space for snacks! See you! 🛸💚"),
        "veera" to listOf("Vanakkam! Keep practising! 🙏🥢", "Bye! Watch my spin… whoosh! 🌀"),
        "astro" to listOf("Bye! Floating back to space 🧑‍🚀👋", "See you on the next orbit! 🪐"),
        "tara" to listOf("Boing boing… bye! 🤸‍♀️👋", "See you on the rope tomorrow! 🎪"),
        "kaaval" to listOf("Night duty calls! Vellai, let's go! 🐴🏮", "Sleep well, I'm keeping watch 🏮👋"),
        "professor" to listOf("Class dismissed! *poof* 🧪💨", "Oh dear, it's fizzing… goodbye! 💥👋"),
        "paati" to listOf("Eat on time. Sleep on time. Bye, dear! ❤️", "Paati is going. Call me when you reach! 👋"),
        "chameleon" to listOf("I'm not leaving. I'm just glass 🫥👋", "Bye! Or am I still here? 👀"),
        "hen" to listOf("Cluck cluck, bye! Hold on, eggs! 🐔👋", "Time to sit somewhere else! 🥚💛"),
        "frog" to listOf("Hop hop, bye! 🐸👋", "I hear rain. Gotta go! ☔"),
        "panda" to listOf("Nap time! Bye-bye! 🐼💤", "Rolling home for lunch! 🎋👋"),
        "auto" to listOf("Next ride is waiting! Bye! 🛺👋", "Paam paam! See you, boss! 🛺💨"),
        "zoe" to listOf("Painting myself a door… bye! 🎨🚪", "See you on the other side of the wall! 👋🎨"),
    )

    private val introCache = HashMap<String, SignatureShow>()
    private val exitCache = HashMap<String, SignatureShow>()

    /** The character's signature intro (null for custom companions and unknown ids). */
    fun intro(charId: String): SignatureShow? = INTROS[charId]?.let { f -> introCache.getOrPut(charId) { SignatureShow(charId, false, f) } }
    /** The character's signature exit (null for custom companions and unknown ids). */
    fun exit(charId: String): SignatureShow? = EXITS[charId]?.let { f -> exitCache.getOrPut(charId) { SignatureShow(charId, true, f) } }
    fun byeLines(charId: String): List<String> = BYE[charId] ?: Lines.EXIT_POOF
    val ids: Set<String> get() = INTROS.keys
}
