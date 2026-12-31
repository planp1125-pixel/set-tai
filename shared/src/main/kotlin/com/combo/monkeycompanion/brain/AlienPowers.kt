package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v10.107 Zorp's fixed powers. Poses in Zorp.adapt(), the alien & UFO in AlienRenderer, full-screen FX in AlienFx.

/** Full screen: glowing cyan-green tractor beam lifts a pizza slice, heart, and rubber duck up toward the UFO. */
object TractorBeamPower : Superpower("tractor_beam", "Tractor beam", "Glowing UFO beam lifts tiny pizzas, hearts and ducks right off your screen", emptySet()) {
    override val startLines get() = listOf("Activating tractor beam! 🛸✨", "Hold onto your snacks, Earthling! 🛸🍕", "Beaming up cool stuff… 🛸💚")
    override val landLines get() = listOf("Earth snacks acquired! Hehe 🍕🛸", "Oops, dropped the rubber ducky back 🦆", "Mission accomplished! Mostly 🛸✨")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random): List<PowerStep> {
        val bx = x0.coerceIn(0.24f, 0.76f)
        return listOf(
            PowerStep(PowerPhase.FLY, 0.70f, bx, 0.88f, 0.14f),
            PowerStep(PowerPhase.CHARGE, 4.4f, bx, 0.88f),
            PowerStep(PowerPhase.FLY, 0.70f, x0, y0.coerceIn(0f, 0.7f), -0.10f),
            PowerStep(PowerPhase.POSE, 0.7f),
        )
    }
}

/** Full screen: Zorp turns the saucer into a glowing neon disco ring with sweeping party beams (extra bright in dark mode). */
object UfoDiscoPower : Superpower("ufo_disco", "UFO disco", "Saucer lights blast neon disco beams and stars across the whole screen", emptySet()) {
    override val startLines get() = listOf("Space disco mode: ON! 🛸🪩", "Spinning up the neon lights! ✨🛸")
    override val landLines get() = listOf("Best party in the galaxy! 🪩💚", "My saucer lights are still blinking ✨🛸")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.CHARGE, 4.0f), PowerStep(PowerPhase.POSE, 0.7f))
}

/** Zorp bumps the joystick, spins out wildly with spiral dizzy eyes and orbiting stars, then plays it cool. */
object ClumsySpinPower : Superpower("clumsy_spin", "Clumsy spin", "Loses control of the joysticks, spins dizzy with stars, then plays it cool", emptySet()) {
    override val startLines get() = listOf("Watch this super cool UFO trick— WHOA! 🛸😵", "Left lever? No, RIGHT lever! 🛸💫")
    override val landLines get() = listOf("Totally meant to do that! 😎🛸", "Parking is hard on Earth 😅🛸", "Still dizzy… how many fingers am I holding up? 😵💚")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(
        // v10.125 the saucer spins out of control and bounces off all four sides of the screen
        PowerStep(PowerPhase.FLY, 0.7f, 0.92f, 0.7f, 0.05f),
        PowerStep(PowerPhase.FLY, 0.6f, 0.08f, 0.85f, -0.05f),
        PowerStep(PowerPhase.FLY, 0.6f, 0.9f, 0.3f, 0.05f),
        PowerStep(PowerPhase.FLY, 0.6f, 0.1f, 0.12f, -0.05f),
        PowerStep(PowerPhase.FLY, 0.8f, x0, y0.coerceIn(0f, 0.8f), 0.05f),
        PowerStep(PowerPhase.POSE, 1.0f),
    )
}
