package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v10.107 Zorp's fixed powers. Poses in Zorp.adapt(), the alien & UFO in AlienRenderer, full-screen FX in AlienFx.

/** Full screen: glowing cyan-green tractor beam lifts a pizza slice, heart, and rubber duck up toward the UFO. */
object TractorBeamPower : Superpower("tractor_beam", "Tractor beam", "Glowing UFO beam lifts tiny pizzas, hearts and ducks right off your screen", emptySet()) {
    override val startLines get() = listOf("Activating tractor beam! 🛸✨", "Hold onto your snacks, Earthling! 🛸🍕", "Beaming up cool stuff… 🛸💚")
    override val landLines get() = listOf("Earth snacks acquired! Hehe 🍕🛸", "Oops, dropped the rubber ducky back 🦆", "Mission accomplished! Mostly 🛸✨")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.CHARGE, 4.6f), PowerStep(PowerPhase.POSE, 0.8f))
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
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 3.2f))
}
