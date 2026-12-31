package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v10.105 Natya's fixed powers (the classical dancer girl). Pure data plans; the poses are in Natya.adapt(), the
// spotlight, notes, syllables, jingles and sparkles in NatyaRenderer. No cooldowns.

/**
 * Her signature, the filmi star switch: a spin in a burst of light and her silk costume turns into a sparkly western
 * party outfit (an original design), coloured stage lights sweep the whole screen, she does a crazy high-energy dance,
 * then another flash and she is back in her classical costume with a little bow.
 */
object FilmiStarPower : Superpower("filmistar", "Filmi star switch", "A flash, her costume turns into a sparkly western outfit, a crazy dance, sunglasses on for a pop street dance, then back to classical", emptySet()) {
    override val startLines get() = listOf("Costume change… NOW! ✨💃", "Lights, camera, action! 🎬✨", "Watch this, star mode! 🌟")
    override val landLines get() = listOf("…and back to classical 🙏😄", "Did you see my costume?! 😍✨", "Phew! Filmi star for a minute 🌟")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(
        PowerStep(PowerPhase.CHARGE, 10f),    // flash into the western outfit, a crazy party dance, shades on, a pop street dance, flash back
        PowerStep(PowerPhase.POSE, 0.9f),     // a little bow in her silk again
    )
}

/** Silk pop: in her classical silk she puts on sunglasses and does a pop street dance (glides, toe stand, leans, robot pops, spins, a freeze). */
object SilkPopPower : Superpower("silkpop", "Silk pop", "Sunglasses on, and a pop street dance in her classical silk: glides, a toe stand, leans, robot pops, spins and a freeze", emptySet()) {
    override val isMove get() = true   // v10.125 a cute move, not a power to send
    override val startLines get() = listOf("Shades on 😎✨", "Classical outside, pop inside! 😎💃", "Silk and shades, let's go! 😎")
    override val landLines get() = listOf("…and freeze! 😎", "Did you see my glide?! ✨", "Bharatanatyam meets street dance 😎💃")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 6.2f))
}

/** Mirror clones: two copies of her pop out on either side, all three dance the classical routine in sync, then snap back into one. */
object MirrorClonesPower : Superpower("mirrorclones", "Mirror clones", "Two copies pop out beside her and all three dance in sync, then snap back into one", emptySet()) {
    override val startLines get() = listOf("One, two, THREE of me! 👯‍♀️✨", "Mirror mirror… dance with me! 🪞💃", "Triple Natya time! ✨")
    override val landLines get() = listOf("*snap* Just one of me again 😄", "Did you count all three? 👯‍♀️", "We were perfectly in sync! 💃")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.CLONES, 5.4f), PowerStep(PowerPhase.POSE, 0.6f))
}

/** Rain dance: she twirls, a little rain cloud with a rainbow appears over her, and a flower pops up wherever she stamps. */
object RainDancePower : Superpower("raindance", "Rain dance", "A twirl, a little rain cloud and a rainbow appear over her, and flowers pop up where she stamps", emptySet()) {
    override val startLines get() = listOf("Come, rain, come! 🌧️💃", "Rain dance time! ☔✨", "Let's make it rain… flowers! 🌸")
    override val landLines get() = listOf("Look, a whole garden! 🌸🌼🌷", "A rainbow just for you 🌈", "Rain, rainbow and flowers 🥰")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.CHARGE, 6.5f), PowerStep(PowerPhase.POSE, 0.7f))
}

/** A little stage show. A spotlight comes on, music notes float up and she dances her whole routine. */
object NatyaShowPower : Superpower("natyashow", "Stage show", "A spotlight comes on, music notes float up and she dances her little classical routine", emptySet()) {
    override val startLines get() = listOf("Lights, music… Natya time! 💃🎶", "Ready? Here comes my dance! ✨", "Ta-dum! Watch my steps 💃")
    override val landLines get() = listOf("*tiny bow* Thank you, thank you! 🙏", "Did you like it? 🥰💃", "Phew! Clap for me? 👏✨")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(
        PowerStep(PowerPhase.CHARGE, 0.9f),   // the spotlight comes on, she takes her stance (palms together)
        PowerStep(PowerPhase.POSE, 6.4f),     // the routine, then a bow
    )
}

/** Ghungroo stomp: quick rhythmic stamps, the ankle bells jingle and a dance syllable pops up on every beat. */
object GhungrooStompPower : Superpower("ghungroo", "Ghungroo stomp", "Quick rhythmic stamps: her ankle bells jingle and Tha, Ka, Dhi, Mi pop up on every beat", emptySet()) {
    override val startLines get() = listOf("Tha ka dhi mi! 👣✨", "Listen to my bells! 🔔", "Chalak chalak! 👣")
    override val landLines get() = listOf("Did you hear the bells? 🔔😄", "My feet are tingling! 👣", "Tha! …and done 💃")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 4f))
}

/** Twirl: she spins round twice, the pleated fan flares and gold sparkles circle her. */
object NatyaTwirlPower : Superpower("natyatwirl", "Twirl", "She spins round twice, the pleats flare and gold sparkles circle her", emptySet()) {
    override val isMove get() = true   // v10.125 a cute move, not a power to send
    override val startLines get() = listOf("Wheee, twirl time! 🌀", "Round and round! 💫", "Watch the pleats fly! ✨")
    override val landLines get() = listOf("Whoa, the room is spinning 😵‍💫😆", "Ta-da! 💫", "Perfect landing! …almost 😅")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 2.8f))
}
