package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v10.127 Clucky's fixed powers. Poses in Clucky.adapt(), the body in HenRenderer, the full-screen parts in FunFx.

/** Full screen: eggs fly out of her nest and SPLAT on the glass; the last one hatches. */
object EggShooterPower : Superpower("egg_shooter", "Egg shooter", "Eggs fly out and splat on the screen, and the last one hatches", emptySet()) {
    override val startLines get() = listOf("Breakfast is flying! 🥚💨", "Ready… aim… EGG! 🥚", "Sunny side UP! 🍳")
    override val landLines get() = listOf("Oops. That one was a baby 🐣", "Who will clean this? Not me 😇", "Order up! 🍳")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 6.6f))
}

/** Full screen: she crosses a busy road, nest and all, with her chicks running behind. */
object CrossRoadPower : Superpower("cross_road", "Cross the road", "She hops across a busy road with all her chicks. But why?", emptySet()) {
    override val startLines get() = listOf("Everybody hold wings! 🐥🐥🐥", "Look left, look right… hop! 🚗", "Stay behind mama! 🐥")
    override val landLines get() = listOf("One, two, three… all here! 🐥", "The other side is the same side 🤔", "And that is why! 😄")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 7.4f))
}

/** Full screen: a giant egg drops, shakes and cracks. BOO! */
object MysteryEggPower : Superpower("mystery_egg", "Mystery egg", "A giant egg shakes and cracks. What is inside?", emptySet()) {
    override val startLines get() = listOf("I did NOT lay this one 😳🥚", "Shh… something is moving 🥚", "That is a very big egg… 👀")
    override val landLines get() = listOf("He does that to everybody 😄", "My eggs are normal size, thank you 😌", "Did you jump? I jumped 🐣")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 6.4f))
}
