package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v10.100 Pei Kutti's fixed powers (the friendly ghost). Pure data plans; poses in PeiKutti.adapt(), the sheet, the
// "BOO!" and the see-through shimmer in PeiKuttiRenderer, the flickering lights in ScreenFx. No cooldowns.

/** Her signature: the lights flicker and go dark (the whole screen), then she pops up big: "BOO!", and giggles. */
object GhostBooPower : Superpower("peiboo", "Lights out… BOO!", "The lights flicker and go dark, then she pops up with a big BOO!", emptySet()) {
    override val startLines get() = listOf("Who turned off the lights? 👻", "Ooooo… spooky time 👻", "Don't be scared… 🕯️")
    override val landLines get() = listOf("Hehe, did I scare you? 😆👻", "BOO! Got you! 👻", "Sorry sorry, that was fun 🤭")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(
        PowerStep(PowerPhase.CHARGE, 2.2f),   // lights flicker and go dark, she fades into the dark
        PowerStep(PowerPhase.POSE, 1.8f),     // BOO! then a giggle
    )
}

/** Floats out through one side of the screen and drifts back in through the other side. */
object EdgeDriftPower : Superpower("edgedrift", "Through the wall", "Floats out through one edge of the screen and drifts back in from the other side", emptySet()) {
    override val startLines get() = listOf("Walls can't stop me! 👻", "Whoooosh, through the edge! 💨", "See you on the other side 👋")
    override val landLines get() = listOf("Ta-da! Other side 👻", "Walls are just suggestions 😌", "Did you miss me? 👻")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random): List<PowerStep> {
        val toRight = x0 >= 0.5f
        val out = if (toRight) 1f else 0f
        val back = 1f - out
        val y = (0.25f + rnd.nextFloat() * 0.3f)
        return listOf(
            PowerStep(PowerPhase.FLY, 1.6f, out, y, 0.06f),              // drifts to the edge, fading into it
            PowerStep(PowerPhase.TELEPORT, 0.9f, back, y),                 // gone through... and out of the other edge
            PowerStep(PowerPhase.FLY, 1.6f, (back + 0.5f) / 2f, y0.coerceIn(0f, 0.6f), -0.05f),
            PowerStep(PowerPhase.POSE, 0.6f),
        )
    }
}

/** Goes almost see-through, shimmers, and slowly comes back. */
object SeeThroughPower : Superpower("seethrough", "See-through", "Fades until she's almost see-through, shimmers, then comes back", emptySet()) {
    override val startLines get() = listOf("Now you see me… 👻", "Going invisible! Well, almost 😅", "Shhh, I'm see-through 🤫")
    override val landLines get() = listOf("…now you see me again! 👻", "Back! Did you see right through me? 😆", "Invisible mode: off ✨")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 3.4f))
}
