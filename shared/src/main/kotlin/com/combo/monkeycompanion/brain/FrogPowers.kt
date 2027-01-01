package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v10.127 Tavvu's fixed powers. Poses in Tavvu.adapt(), the body in FrogRenderer, the full-screen parts in FunFx.

/** Full screen: a giant Tavvu rises and zaps every fly with his long tongue, the crowned one last. */
object TongueCatchPower : Superpower("tongue_catch", "Tongue catch", "He grows into a giant frog and zaps flies all over the screen with his long tongue", emptySet()) {
    override val startLines get() = listOf("Lunch is flying! 🪰😋", "Hold still, little snack… 👅", "Watch my tongue! 👅💨")
    override val landLines get() = listOf("Umm… there is one on my nose 😳", "Five flies. Light lunch 😌", "Tastes like… wings 🪰")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 6.6f))
}

/** Full screen: he leaps at you, SPLATs on the glass, and slides down with a squeak. */
object GlassSplatPower : Superpower("glass_splat", "Splat!", "He jumps at the screen, sticks to the glass and slides down squeaking", emptySet()) {
    override val startLines get() = listOf("Big jump! Three, two… 🐸", "Catch me! 🐸💨", "I can jump VERY far! 🐸")
    override val landLines get() = listOf("Who cleaned this glass so well? 😵", "I meant to stop earlier 😅", "Sorry about the smudges 🫧")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 6f))
}

/** Full screen: rain, a pond with paper boats, a frog choir, then the sun and a rainbow. */
object RainPartyPower : Superpower("rain_party", "Rain party", "Rain fills the screen, a frog choir sings, then a big rainbow", emptySet()) {
    override val startLines get() = listOf("Rain! Rain! Everybody out! 🌧️", "My friends are coming to sing! 🎶🐸", "Best weather ever! ☔")
    override val landLines get() = listOf("Encore? 🎶🐸", "Look, a rainbow! 🌈", "Splashy day! ☔💚")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 7f))
}
