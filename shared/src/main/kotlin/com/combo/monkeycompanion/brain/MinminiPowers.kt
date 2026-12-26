package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v10.100 Minmini's fixed powers (the little firefly). Pure data plans; poses in Minmini.adapt(), her lamp and the heart in
// MinminiRenderer, the night-light swarm across the whole screen in ScreenFx. No cooldowns.

/** Her signature: the screen dims into a night-light and a swarm of fireflies drifts all over it (bigger in dark mode). */
object NightSwarmPower : Superpower("nightswarm", "Night-light swarm", "The screen dims into a soft night-light and a swarm of fireflies glows all over it", emptySet()) {
    override val startLines get() = listOf("Friends, come out! ✨", "Night-light mode! 🌙", "Glow time, everyone! ✨")
    override val landLines get() = listOf("Pretty, right? ✨", "Goodnight, glowy friends 🌙", "Our tiny lights, just for you 💛")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(
        PowerStep(PowerPhase.CHARGE, 5.2f),   // dims, the swarm drifts in, glows and leaves again
        PowerStep(PowerPhase.POSE, 0.8f),
    )
}

/** Little lights gather into a glowing heart above her; it floats up and away, sent to someone (Friends › Superpower). */
object GlowHeartPower : Superpower("glowheart", "Glowing heart", "Little lights gather into a glowing heart that floats away to a friend", emptySet()) {
    override val startLines get() = listOf("A heart, made of light 💛", "Watch this, it's for you ✨", "Glow, glow, little heart 💛")
    override val landLines get() = listOf("Sent with love 💛", "It's flying to your friend ✨", "Did you feel it? 💛")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 3.6f))
}

/**
 * v10.113 her night-light heart: the screen dims into a night-light, her fireflies swarm all over it and then fly together
 * into one big glowing heart. Send it to someone as a Superpower visit to light up their screen too.
 */
object NightHeartPower : Superpower("nightheart", "Night-light heart", "The screen dims, her fireflies swarm, then they gather into one big glowing heart", emptySet()) {
    override val startLines get() = listOf("Lights out… watch this 🌙", "Friends, make a heart! 💖", "A night-light, just for you 🌙")
    override val landLines get() = listOf("A heart made of little lights 💖", "That one was for you 🌙", "Did it make you smile? 💛")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(
        PowerStep(PowerPhase.CHARGE, 6.5f),   // night-light, swarm, heart, scatter
        PowerStep(PowerPhase.POSE, 0.8f),
    )
}

/** Her tail lamp flashes three times, each flash a ring of light. */
object LampFlashPower : Superpower("lampflash", "Lamp flash", "Her little tail lamp flashes three times in rings of light", emptySet()) {
    override val startLines get() = listOf("Blink blink! ✨", "Lamp on! 💡", "Watch my light! ✨")
    override val landLines get() = listOf("Brightest bug in town 😎", "Hehe, I'm a tiny torch 🔦", "Blink complete ✨")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 2.6f))
}
