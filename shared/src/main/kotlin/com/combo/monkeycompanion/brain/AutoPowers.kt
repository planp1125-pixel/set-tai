package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v10.127 Auto Anna's fixed powers. Poses in AutoAnna.adapt(), the auto in AutoRenderer, the full-screen parts in FunFx.

/** Drives a mad zigzag over the whole screen, honking at every turn: never the straight road. */
object ZigzagRidePower : Superpower("zigzag_ride", "Short cut!", "A mad zigzag drive across the whole screen, honking at every turn", emptySet()) {
    override val startLines get() = listOf("I know a short cut! 🛺💨", "Hold tight! Shortcut! 🛺", "Two minutes only! 🛺💨")
    override val landLines get() = listOf("See? Only 20 minutes extra 😎", "Reached! Mostly in one piece 🛺", "That was the fast route 😅")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(
        PowerStep(PowerPhase.DROOP, 0.7f, x0, y0.coerceIn(0f, 0.8f)),
        PowerStep(PowerPhase.FLY, 0.9f, 0.08f, 0.2f, 0.05f),
        PowerStep(PowerPhase.FLY, 0.9f, 0.92f, 0.42f, -0.05f),
        PowerStep(PowerPhase.FLY, 0.9f, 0.08f, 0.62f, 0.05f),
        PowerStep(PowerPhase.FLY, 0.9f, 0.92f, 0.82f, -0.05f),
        PowerStep(PowerPhase.FLY, 1.3f, x0, y0.coerceIn(0f, 0.8f), 0.1f),
        PowerStep(PowerPhase.POSE, 1.1f),
    )
}

/** Full screen: autos pour in from both sides, get stuck, everybody honks; the light turns green and they zoom off. */
object TrafficJamPower : Superpower("traffic_jam", "Traffic jam", "Autos fill the screen and honk until the light turns green", emptySet()) {
    override val startLines get() = listOf("Oh no. Peak hour! 🚦", "Everybody honk! 📯", "Traffic ahead… 🛺🛺🛺")
    override val landLines get() = listOf("Green! Gone! 🚦💨", "Honking solves everything 📯😄", "Only three hours today. Not bad!")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 6f))
}

/** Full screen: a huge fare meter drops in and its numbers go crazy, until it bursts into FREE FOR FRIENDS. */
object CrazyMeterPower : Superpower("crazy_meter", "Crazy meter", "A giant fare meter goes mad, then: free for friends!", emptySet()) {
    override val startLines get() = listOf("Meter is working perfectly, sir 😇", "Let us see the meter… 🧾", "Only meter charge! Promise 🤞")
    override val landLines get() = listOf("For friends it's free! ❤️🛺", "Meter problem. Friendship no problem 😄", "You can pay me in tea ☕")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 5.6f))
}
