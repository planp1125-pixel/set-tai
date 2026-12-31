package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v10.103 Tinku-Bot's fixed powers. Poses in TinkuBot.adapt(), the body in RobotRenderer, the full-screen scan in RobotFx.

/** Full screen: his eyes sweep a red scanning beam down the whole screen over a glowing grid, then a silly verdict. */
object LaserScanPower : Superpower("laser_scan", "Laser scan", "Red scanning beam sweeps the whole screen, then a silly verdict", emptySet()) {
    override val startLines get() = listOf("Initiating scan… beep boop 🔴", "Scanning mode: ON! 🤖", "Hold still, human. Scanning! 🔍")
    override val landLines get() = listOf("Scan complete: 97% cuteness detected 🤖💯", "Scan complete: one (1) snack missing 🍪", "Result: you need a hug. Hugging not installed 😅")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.CHARGE, 4.6f), PowerStep(PowerPhase.POSE, 0.8f))
}

/** Rocket feet: sputtering flames, a wobbly hop up, a clunky landing. Low battery! */
object RocketFeetPower : Superpower("rocket_feet", "Rocket feet", "Flames sputter out of his feet and he wobbles up into the air", emptySet()) {
    override val startLines get() = listOf("Rocket boots: engage! 🚀", "3… 2… 1… *sputter* 🔥")
    override val landLines get() = listOf("Battery 4%. Worth it 🔋", "Landing… mostly successful 🤖")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random): List<PowerStep> {
        val far = if (x0 < 0.5f) 0.85f else 0.15f   // v10.125 flies a loop round the screen on his foot rockets
        val home = y0.coerceIn(0f, 0.8f)
        return listOf(
            PowerStep(PowerPhase.DROOP, 0.5f, x0, home),
            PowerStep(PowerPhase.FLY, 1.3f, 0.5f, 0.6f, 0.1f),
            PowerStep(PowerPhase.FLY, 1.3f, far, 0.4f, -0.1f),
            PowerStep(PowerPhase.FLY, 1.2f, x0, home, 0.05f),
            PowerStep(PowerPhase.POSE, 0.7f),
        )
    }
}

/** Tries to transform; an umbrella, a spring and a toaster pop out, he collapses into bolts and rebuilds himself. */
object TransformGlitchPower : Superpower("transform_glitch", "Transform glitch", "Tries to transform, parts pop out, he collapses and rebuilds", emptySet()) {
    override val startLines get() = listOf("Transform mode! *whirr* 🤖", "Watch me become a super car! 🚗")
    override val landLines get() = listOf("Error 404: car not found 😅", "That was… the plan. Yes 🤖", "Rebooting dignity… ✅")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 4.4f))
}
