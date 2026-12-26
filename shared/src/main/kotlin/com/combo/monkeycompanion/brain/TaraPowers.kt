package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v10.110 Tightrope Tara's powers (the rope-walking girl). Pure data plans; the poses are in Tara.adapt(), the rope's
// bounce comes from TaraRope (her push and her landing load it), the drawing in TaraRenderer / TaraRopeFx.

/**
 * Her signature, the rope show: a few steps along the rope, her kambu spun on one foot (at her side, then over her
 * head), a back flip that lands back on the rope (it dips and bounces, she wobbles and stays up), a dance on the
 * rope, and a "ta-da!" bow.
 */
object RopeShowPower : Superpower("ropeshow", "Rope show", "Walks the rope, spins her kambu on one foot, back-flips onto the rope and dances on it without falling", emptySet()) {
    override val startLines get() = listOf("Ladies and gentlemen… the rope show! 🎪✨", "Hold your breath! 🤸‍♀️", "Watch me, no falling! 🎪")
    override val landLines get() = listOf("Ta-da! 🎉🤸‍♀️", "Didn't fall even once! 😎", "Clap clap clap! 👏🎪")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(
        PowerStep(PowerPhase.CHARGE, com.combo.monkeycompanion.character.Tara.SHOW_SECS),   // walk, kambu, flip, dance
        PowerStep(PowerPhase.POSE, 1.2f),     // the bow
    )
}

/** A back flip on the rope: crouch, push (the rope dips), flip, land on the rope, wobble, steady. */
object RopeFlipPower : Superpower("ropeflip", "Rope flip", "A back flip off the rope that lands right back on it", emptySet()) {
    override val startLines get() = listOf("One… two… FLIP! 🤸‍♀️", "Up I go! ⬆️", "Watch the rope bounce! 🎪")
    override val landLines get() = listOf("Stuck the landing! 😎", "Whoa-whoa… got it! 😅", "Still on the rope! 🎉")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, com.combo.monkeycompanion.character.Tara.FLIP_SECS))
}

/** Her kambu spun on one foot, in the middle of the rope. */
object RopeSilambamPower : Superpower("ropekambu", "Kambu on the rope", "Spins her kambu on one foot in the middle of the rope", emptySet()) {
    override val startLines get() = listOf("One foot… and spin! 🌀", "Kambu on the rope! 🥢🎪", "Don't blink! 👀")
    override val landLines get() = listOf("Steady as a rock 😌", "Spin and stay up! 💪", "Easy peasy 🌀")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 3.6f))
}

/** A dance on the rope: toe points, a leg up high, a twirl on one foot, little hops. */
object RopeDancePower : Superpower("ropedance", "Rope dance", "Dances on the rope: toe points, a leg up high, a twirl on one foot, little hops", emptySet()) {
    override val startLines get() = listOf("Dance time on the rope! 💃", "La la la… 🎶", "Step, point, twirl! ✨")
    override val landLines get() = listOf("Ta-da! 💃", "The rope is my stage 🎪", "Still up here! 😄")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, com.combo.monkeycompanion.character.Tara.DANCE_SECS))
}

/** A straight hop off the rope (her swipe move and her exit's bounces): crouch, push, up with arms high, land. Not in her power list. */
object RopeHopPower : Superpower("ropehop", "Rope hop", "Bounces off the rope like a trampoline and lands back on it", emptySet()) {
    override val startLines get() = listOf("Boing! 🤸‍♀️")
    override val landLines get() = listOf("Boing boing! 😄")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 1.6f))
}
