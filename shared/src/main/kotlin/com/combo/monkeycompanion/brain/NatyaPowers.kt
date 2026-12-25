package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v10.105 Natya's fixed powers (the classical dancer girl). Pure data plans; the poses are in Natya.adapt(), the
// spotlight, notes, syllables, jingles and sparkles in NatyaRenderer. No cooldowns.

/** Her signature: a little stage show. A spotlight comes on, music notes float up and she dances her whole routine. */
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
    override val startLines get() = listOf("Wheee, twirl time! 🌀", "Round and round! 💫", "Watch the pleats fly! ✨")
    override val landLines get() = listOf("Whoa, the room is spinning 😵‍💫😆", "Ta-da! 💫", "Perfect landing! …almost 😅")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 2.8f))
}
