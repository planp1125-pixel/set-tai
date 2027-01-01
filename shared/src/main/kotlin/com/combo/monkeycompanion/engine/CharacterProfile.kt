package com.combo.monkeycompanion.engine

import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.engine.anim.AnimTuning
import com.combo.monkeycompanion.engine.touch.BodyFeatures
import com.combo.monkeycompanion.engine.touch.ReactionEntry
import com.combo.monkeycompanion.engine.touch.ReactionLibrary

/**
 * v10 (M1): how a character moves, in one place instead of `character.id == "…"` checks in the overlay.
 * Values reproduce v9.5 exactly; later milestones tune [physics] per character.
 */
data class CharacterProfile(
    val id: String,
    val physics: PhysicsProfile = PhysicsProfile.DEFAULT,
    /** Climbs walls and ceilings with the IK profile climber (Settai). */
    val climbsWithIK: Boolean = false,
    /** v9.3 zero-gravity walk along all 4 screen edges, whatever the power setting (Billa, Chittu). */
    val walksScreenEdges: Boolean = false,
    /** v9.3 let go mid-screen: 1 s Tom & Jerry mid-air hold, then a cannonball fall (Billa, Chittu). */
    val coyoteOnMidScreenDrop: Boolean = false,
    /** Front-view comedy climb up a side edge and hang from the top (Masko; no climbing profile). */
    val clumsyClimber: Boolean = false,
    /** v9.3 can lose thrust on hitting a screen edge while flying and crash-land (Zoom, Bolt). */
    val edgeCrashOnFlight: Boolean = false,
    /** Roaming on the floor: chance to go climb a screen wall instead (null = the default for this kind of body). */
    val wallClimbChance: Float? = null,
    /** Room below the boots for hover-jet flames, in rig units. */
    val hoverJetPadRig: Float = 18f,
    /** Hovering fliers, when idle: chance to take off on a patrol flight somewhere else on the screen. */
    val airPatrolChance: Float = 0.3f,
    /** Hovering fliers, when idle: extra chance to break into a mid-air dance (after the patrol chance). */
    val airDanceChance: Float = 0f,
    /** Drawing size vs the shared rig; below 1 for wide characters so ears and wings fit the overlay window. */
    val drawScale: Float = 1f,
    /** v10.2 Gajju: a belly poke gets a trunk-full of water sprayed across the screen, then it flies off in a huff. */
    val bellySpray: Boolean = false,
    /** v10.4 Masko: juggles three balls whenever he's standing about; moving him makes him wobble and drop them. */
    val juggles: Boolean = false,
    /** v10.7 Disney-principles animation feel (squash, follow-through springs, easing). Visual only. */
    val anim: AnimTuning = AnimTuning.DEFAULT,
    /** v10.8 touch engine: which optional body bits exist (the shared reaction library only offers verbs it can do). */
    val body: BodyFeatures = BodyFeatures(),
    /** v10.8 touch engine: this character's own reaction entries on top of the shared library. */
    val reactions: List<ReactionEntry> = emptyList(),
    /** v10.8 rides a prop under the body (Skye's rocket): taps on it are the PROP body part. */
    val ridesProp: Boolean = false,
    /** v10.130 drawn from the side with real legs: on a wall or the top edge he is turned so he walks head first, feet on the edge. */
    val sideBody: Boolean = false,
    /** v10.130 his own walking speed in dp per second, the same on every edge (null = the usual speeds). */
    val walkDp: Float? = null,
) {
    /** v10.8 the full reaction table (built once per profile). */
    val reactionTable: List<ReactionEntry> by lazy { ReactionLibrary.build(body, reactions) }
}

/** Gajju: big ears + spread bird wings are ~1.6x wider than the shared rig, so it is drawn smaller to fit the window. */
const val GAJJU_DRAW_SCALE = 0.58f
/** v10.99.6 Thapaal (cap on a big hovering head) and Pori (horns, head spikes, wing tips) are taller than the shared
 *  rig, so like Gajju they are drawn a little smaller to fit the window: nothing is cut off at any size setting. */
const val PARROT_DRAW_SCALE = 0.8f
const val DRAGON_DRAW_SCALE = 0.76f
/** v11.0 Rangu: her head sits a little higher (a neck), so she is drawn a touch smaller to keep her hair inside the window. */
const val RANGOLI_DRAW_SCALE = 0.98f
/** v10.102 Jinu: his turban and feather stand tall, so he is drawn a bit smaller to fit his window. */
const val GENIE_DRAW_SCALE = 0.76f
/** v10.103 Tinku-Bot (antenna) and Skully (big skull) are drawn a bit smaller to fit their windows. */
const val ROBOT_DRAW_SCALE = 0.8f
const val SKELETON_DRAW_SCALE = 0.86f
/** v10.127 */
const val GRANDMA_DRAW_SCALE = 0.88f
const val AUTO_DRAW_SCALE = 0.8f
const val CHAMELEON_DRAW_SCALE = 0.7f
const val HEN_DRAW_SCALE = 0.84f
const val FROG_DRAW_SCALE = 0.82f
const val PANDA_DRAW_SCALE = 0.88f
/** v10.105 Natya: a big chibi head with a bun on top and arms that open wide in her dance, so she is drawn a little smaller. */
const val DANCER_DRAW_SCALE = 0.84f
/** v10.107 Zorp: wide saucer rim + glass dome + bobble antennae fit comfortably at 0.82. */
const val ALIEN_DRAW_SCALE = 0.82f
/** v10.109 Veera: her kambu spins out round her and over her head, so she is drawn a little smaller to fit her window. */
const val SILAMBAM_DRAW_SCALE = 0.78f
/** v10.109 Astro Appu: the round bubble helmet and antenna stand tall, and he hovers, so he is drawn a little smaller. */
const val ASTRO_DRAW_SCALE = 0.69f
/** v10.110 Tara: arms out wide for balance and a leg up high in her dance, so she is drawn a little smaller. */
const val TIGHTROPE_DRAW_SCALE = 0.8f
/** v10.111 Kaaval Veeran: on Vellai he is wide (her tail) and tall, so he is drawn smaller. */
const val NIGHT_GUARD_DRAW_SCALE = 0.74f
/** v10.112 Professor: a big head and his flask held out at the side. */
const val PROFESSOR_DRAW_SCALE = 0.78f
/** v10.114 Zoe: her can arm reaches up high when she paints. */
const val SPRAY_DRAW_SCALE = 0.8f

object CharacterProfiles {
    val MONKEY = CharacterProfile("monkey", climbsWithIK = true, anim = AnimTuning.MONKEY, body = BodyFeatures(tail = true, ears = true))
    val BILLA = CharacterProfile("billa", walksScreenEdges = true, coyoteOnMidScreenDrop = true, wallClimbChance = 0.55f, anim = AnimTuning.CAT,
        body = BodyFeatures(tail = true, ears = true))
    val CHITTU = CharacterProfile("chittu", walksScreenEdges = true, coyoteOnMidScreenDrop = true, wallClimbChance = 0.55f, anim = AnimTuning.MOUSE,
        body = BodyFeatures(tail = true, ears = true))
    val MASK = CharacterProfile("mask", clumsyClimber = true, juggles = true, anim = AnimTuning.MASK)
    val SUPERBOY = CharacterProfile("superboy", edgeCrashOnFlight = true, anim = AnimTuning.SUPERBOY)
    val ARMOUR = CharacterProfile("armour", edgeCrashOnFlight = true, hoverJetPadRig = 42f, anim = AnimTuning.ARMOUR)
    /** v10.1 flying elephant: loops all over the screen and dances in the air a lot. */
    val GAJJU = CharacterProfile("gajju", airPatrolChance = 0.45f, airDanceChance = 0.3f, drawScale = GAJJU_DRAW_SCALE, bellySpray = true, anim = AnimTuning.GAJJU,
        body = BodyFeatures(tail = true, ears = true, trunk = true))
    /** v10.8 Skye: rides a Diwali rocket; hovers, patrols in arcs, dances in the air now and then. */
    val ROCKETGIRL = CharacterProfile("rocketgirl", edgeCrashOnFlight = false, airPatrolChance = 0.5f, airDanceChance = 0.2f, hoverJetPadRig = 30f,
        anim = AnimTuning.ROCKET, body = BodyFeatures(prop = true), reactions = ReactionLibrary.ROCKET_GIRL, ridesProp = true)
    /** v10.14 Echo: walks the floor, dances; the fedora is the follow-through piece. */
    val HOLLOWMAN = CharacterProfile("hollowman", anim = AnimTuning.HOLLOW)
    /** v10.14 Wavy: hovers on her wave, patrols around the screen a lot, dances on the board now and then. */
    val SURFER = CharacterProfile("surfer", edgeCrashOnFlight = false, airPatrolChance = 0.6f, airDanceChance = 0.15f, hoverJetPadRig = 44f, anim = AnimTuning.SURF)
    /** v10.16 Tutty: floats and bobs, patrols the air now and then, a whippy tail (TAIL spring). */
    val DEVIL = CharacterProfile("devil", airPatrolChance = 0.35f, airDanceChance = 0.12f, anim = AnimTuning.DEVIL, body = BodyFeatures(tail = true))
    /** v10.23 Angel: floats like Tutty, patrols the air a little more (she has wings). */
    val ANGEL = CharacterProfile("angel", airPatrolChance = 0.4f, airDanceChance = 0.15f, anim = AnimTuning.DEVIL)
    /** v10.24 Rollie: a floor character who rolls on her board. */
    val SKATER = CharacterProfile("skater", anim = AnimTuning.SURF)
    /** v10.55 Meenu: swims all around her pool (the screen) and twirls in the water now and then. */
    val MERMAID = CharacterProfile("mermaid", airPatrolChance = 0.55f, airDanceChance = 0.15f, anim = AnimTuning.DEVIL)
    /** v10.98 Thapaal: a hovering bird who flutters about the screen and bobs his head. */
    val PARROT = CharacterProfile("parrot", airPatrolChance = 0.5f, airDanceChance = 0.2f, drawScale = PARROT_DRAW_SCALE, anim = AnimTuning.DEVIL)
    /** v10.99 Pori: a hovering baby dragon who flaps around the screen. */
    /** v11.0 Rangu: a little rangoli girl who walks and skips. */
    val RANGOLI = CharacterProfile("rangoli", drawScale = RANGOLI_DRAW_SCALE)
    val GENIE = CharacterProfile("genie", drawScale = GENIE_DRAW_SCALE)
    val ROBOT = CharacterProfile("robot", drawScale = ROBOT_DRAW_SCALE)
    val SKELETON = CharacterProfile("skeleton", drawScale = SKELETON_DRAW_SCALE)
    val DRAGON = CharacterProfile("dragon", airPatrolChance = 0.45f, airDanceChance = 0.2f, drawScale = DRAGON_DRAW_SCALE, anim = AnimTuning.DEVIL)
    /** v10.100 Pei Kutti: floats around the screen a lot (she drifts through the edges), a little spooky twirl now and then. */
    val GHOST = CharacterProfile("ghost", airPatrolChance = 0.55f, airDanceChance = 0.12f, drawScale = 0.9f, anim = AnimTuning.DEVIL)
    /** v10.100 Minmini: a busy little bug, flits around the screen most of the time. */
    val FIREFLY = CharacterProfile("firefly", airPatrolChance = 0.65f, airDanceChance = 0.18f, anim = AnimTuning.DEVIL)
    /** v10.105 Natya: walks the floor like the other girls and dances a lot. */
    val DANCER = CharacterProfile("natya", drawScale = DANCER_DRAW_SCALE, anim = AnimTuning.SURF)
    /** v10.107 Zorp: clumsy UFO cruiser, patrols the air and occasionally breaks into a space disco. */
    val ALIEN = CharacterProfile("alien", airPatrolChance = 0.55f, airDanceChance = 0.22f, drawScale = ALIEN_DRAW_SCALE, anim = AnimTuning.DEVIL)
    /** v10.109 Veera: walks the floor and practises her spins a lot. */
    val SILAMBAM = CharacterProfile("veera", drawScale = SILAMBAM_DRAW_SCALE, anim = AnimTuning.SURF)
    /** v10.109 Astro Appu: no gravity, so he drifts round the screen a lot and tumbles slowly now and then. */
    val ASTRO = CharacterProfile("astro", airPatrolChance = 0.6f, airDanceChance = 0.15f, drawScale = ASTRO_DRAW_SCALE, anim = AnimTuning.DEVIL)
    /** v10.110 Tara: lives on her rope (walks it, sits and sleeps on it). */
    val TIGHTROPE = CharacterProfile("tara", drawScale = TIGHTROPE_DRAW_SCALE, anim = AnimTuning.SURF)
    /** v10.111 Kaaval Veeran: drawn smaller so he and Vellai fit the window when he rides. */
    val NIGHT_GUARD = CharacterProfile("kaaval", drawScale = NIGHT_GUARD_DRAW_SCALE, anim = AnimTuning.SURF)
    /** v10.112 Professor: drawn a little smaller so his flask fits the window when he holds it up. */
    val PROFESSOR = CharacterProfile("professor", drawScale = PROFESSOR_DRAW_SCALE, anim = AnimTuning.SURF)
    /** v10.114 Zoe: walks the floor and paints on the screen. */
    val SPRAY = CharacterProfile("zoe", drawScale = SPRAY_DRAW_SCALE, anim = AnimTuning.SURF)
    /** v10.127 Paati walks the floor; Auto Anna is drawn smaller so his whole auto fits the window. */
    val GRANDMA = CharacterProfile("paati", drawScale = GRANDMA_DRAW_SCALE, anim = AnimTuning.SURF)
    /** v10.130 Camo walks slowly round all four edges of the screen on his own feet. */
    val CHAMELEON = CharacterProfile("chameleon", walksScreenEdges = true, wallClimbChance = 0.6f, drawScale = CHAMELEON_DRAW_SCALE, anim = AnimTuning.SURF,
        sideBody = true, walkDp = 34f)
    val HEN = CharacterProfile("hen", drawScale = HEN_DRAW_SCALE, anim = AnimTuning.SURF)
    val FROG = CharacterProfile("frog", drawScale = FROG_DRAW_SCALE, anim = AnimTuning.SURF)
    val PANDA = CharacterProfile("panda", drawScale = PANDA_DRAW_SCALE, anim = AnimTuning.SURF)
    val AUTO = CharacterProfile("auto", drawScale = AUTO_DRAW_SCALE, anim = AnimTuning.SURF)
    /** Custom photo look-alikes and anything new. */
    val DEFAULT = CharacterProfile("default", anim = AnimTuning.CHIBI)

    /** Cached profiles: no allocation per frame. */
    fun of(c: Character): CharacterProfile = when (c.id) {
        "monkey" -> MONKEY
        "billa" -> BILLA
        "chittu" -> CHITTU
        "mask" -> MASK
        "superboy" -> SUPERBOY
        "armour" -> ARMOUR
        "gajju" -> GAJJU
        "rocketgirl" -> ROCKETGIRL
        "hollowman" -> HOLLOWMAN
        "surfer" -> SURFER
        "devil" -> DEVIL
        "angel" -> ANGEL
        "skater" -> SKATER
        "mermaid" -> MERMAID
        "parrot" -> PARROT
        "dragon" -> DRAGON
        "ghost" -> GHOST
        "firefly" -> FIREFLY
        "rangoli" -> RANGOLI
        "genie" -> GENIE
        "robot" -> ROBOT
        "skeleton" -> SKELETON
        "natya" -> DANCER
        "alien" -> ALIEN
        "veera" -> SILAMBAM
        "astro" -> ASTRO
        "tara" -> TIGHTROPE
        "kaaval" -> NIGHT_GUARD
        "professor" -> PROFESSOR
        "zoe" -> SPRAY
        "paati" -> GRANDMA
        "auto" -> AUTO
        "panda" -> PANDA
        "frog" -> FROG
        "hen" -> HEN
        "chameleon" -> CHAMELEON
        else -> DEFAULT
    }
}
