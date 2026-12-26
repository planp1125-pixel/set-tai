package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v10.109 Astro Appu's fixed powers (the zero-gravity kid astronaut). Pure data plans; the poses are in Appu.adapt(),
// the bubble, flag, puffs and dust in AppuRenderer, the floating space things in AstroFx (full screen). No cooldowns.

/**
 * His signature, the zero-gravity bubble: he presses the big button on his chest, a bubble swells round him, a wave of
 * zero gravity ripples across the screen and little space things (planets, stars, a moon, a donut, a cookie) float up
 * and drift, while he somersaults slowly. Then it all drifts away.
 */
object ZeroGPower : Superpower("zerog", "Zero-gravity bubble", "He presses his chest button: a wave of zero gravity ripples over the screen and little space things float up while he somersaults", emptySet()) {
    override val startLines get() = listOf("Zero gravity… ON! 🫧", "Everything floats! 🪐", "Hold on to your snacks! 🍪🫧")
    override val landLines get() = listOf("Gravity back on 😄", "Did you see the donut float? 🍩", "Wheee, that was fun! 🧑‍🚀")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(
        PowerStep(PowerPhase.CHARGE, com.combo.monkeycompanion.character.Appu.ZEROG_SECS),
        PowerStep(PowerPhase.POSE, 0.9f),
    )
}

/** Plant a flag: he drifts down, plants a little star flag with a puff of moon dust, salutes, and it waves. */
object FlagPlantPower : Superpower("flagplant", "Plant a flag", "He drifts down, plants a little star flag with a puff of moon dust and salutes it", emptySet()) {
    override val startLines get() = listOf("I claim this screen! 🚩", "Flag time! ⭐", "One small step… 👣")
    override val landLines get() = listOf("Appu was here! ⭐🚩", "A flag for you 🫡", "This screen is now a planet 🪐")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 4.2f))
}

/** A slow space walk: long floaty strides in the air, a somersault halfway, and a wave. */
object SpaceWalkPower : Superpower("spacewalk", "Space walk", "Long slow strides in the air, a somersault halfway and a wave", emptySet()) {
    override val startLines get() = listOf("Space walk! 🧑‍🚀", "Slow… motion… steps 🙃", "Floating over! 🫧")
    override val landLines get() = listOf("Hello from up here! 👋", "Space is fun 🌌", "Did you see my somersault? 🙃")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 5f))
}
