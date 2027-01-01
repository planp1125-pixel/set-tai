package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v10.127 Tavvu's fixed powers (v10.130: he does the tongue and the splat himself, at his own size). Poses in Tavvu.adapt(), the body in FrogRenderer, the full-screen parts in FunFx.

/** Leg 0: down to the floor if he was up somewhere. Leg 1: two hops to a place with room on both sides. */
private fun frogStart(x0: Float, y0: Float): List<PowerStep> { val x = x0.coerceIn(0.3f, 0.7f); return listOf(PowerStep(PowerPhase.LAND, if (y0 > 0.03f) 0.35f + 0.45f * y0 else 0.05f, x0, 0f), PowerStep(PowerPhase.FLY, if (x == x0) 0.05f else 0.9f, x, 0f)) }

/** He sits down and zaps every fly on the screen with his long tongue, the crowned one last. */
object TongueCatchPower : Superpower("tongue_catch", "Tongue catch", "He zaps flies all over the screen with his very long tongue", emptySet()) {
    override val startLines get() = listOf("Lunch is flying! 🪰😋", "Hold still, little snack… 👅", "Watch my tongue! 👅💨")
    override val landLines get() = listOf("Burp! Excuse me 😳", "Five flies. Light lunch 😌", "Tastes like… wings 🪰")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = frogStart(x0, y0) + listOf(PowerStep(PowerPhase.DROOP, 6.8f), PowerStep(PowerPhase.POSE, 1f))
    override val peekSecs: Float get() = 2.6f
}

/** He jumps up, SPLATs flat on the glass, and slides down with a squeak. */
object GlassSplatPower : Superpower("glass_splat", "Splat!", "He jumps at the screen, sticks to the glass and slides down squeaking", emptySet()) {
    override val startLines get() = listOf("Big jump! Three, two… 🐸", "Catch me! 🐸💨", "I can jump VERY far! 🐸")
    override val landLines get() = listOf("Who cleaned this glass so well? 😵", "I meant to stop earlier 😅", "Sorry about the smudges 🫧")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = frogStart(x0, y0) + listOf(
        PowerStep(PowerPhase.DROOP, 0.7f), PowerStep(PowerPhase.TAKEOFF, 0.45f, Float.NaN, 0.6f), PowerStep(PowerPhase.DROOP, 1.5f),
        PowerStep(PowerPhase.FLY, 2.4f, Float.NaN, 0.16f), PowerStep(PowerPhase.LAND, 0.45f, Float.NaN, 0f), PowerStep(PowerPhase.POSE, 1.4f))
    override val peekSecs: Float get() = 2.6f
}

/** Full screen: rain, a pond with paper boats, a frog choir, then the sun and a rainbow. */
object RainPartyPower : Superpower("rain_party", "Rain party", "Rain fills the screen, a frog choir sings, then a big rainbow", emptySet()) {
    override val startLines get() = listOf("Rain! Rain! Everybody out! 🌧️", "My friends are coming to sing! 🎶🐸", "Best weather ever! ☔")
    override val landLines get() = listOf("Encore? 🎶🐸", "Look, a rainbow! 🌈", "Splashy day! ☔💚")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 7f))
}
