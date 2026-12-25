package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v10.102 Jinu the lamp genie's fixed powers. Pure data plans; poses in Jinu.adapt(), the lamp, smoke and sparkles
// in GenieRenderer, the full-screen wish in GenieFx. No cooldowns.

/**
 * Full screen: "Your wish is my command!" A purple and gold smoke spiral pours out of his lamp and swirls up the
 * screen, bursts into sparkles, and gold coins, stars and little gifts rain down. Reuses the CHARGE phase (screen
 * layer); ScreenFx draws GenieFx for this id.
 */
object WishGrantedPower : Superpower("genie_wish", "Wish granted", "Smoke swirls out of his lamp, then gold coins and stars rain down", emptySet()) {
    override val startLines get() = listOf("Your wish is my command! ✨", "Shazoom! One wish coming up! 🪔", "Rub-a-dub-lamp! Wish granted! ✨")
    override val landLines get() = listOf("Wish granted! Two more left… just kidding 😄", "Gold for you! Don't spend it all on snacks 🪙", "Ta-daa! Genie magic! ✨")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.CHARGE, 5.0f), PowerStep(PowerPhase.POSE, 0.8f))
}

/** Whooshes down into his lamp in a smoke spiral, the lamp wobbles, then he pops back out. */
object LampHopPower : Superpower("lamp_hop", "Lamp hop", "Whooshes into his lamp in a smoke spiral and pops back out", emptySet()) {
    override val startLines get() = listOf("Back in a puff! 🪔", "Whoosh! Into the lamp! 💨")
    override val landLines get() = listOf("Ta-da! Did you miss me? 😄", "Lamp's a bit tight these days 😅")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 3.0f))
}

/** Spins round, smoke rings and sparkles whirling around him. */
object SmokeSwirlPower : Superpower("smoke_swirl", "Smoke swirl", "Spins round in a whirl of magic smoke rings and sparkles", emptySet()) {
    override val startLines get() = listOf("Genie twirl! 🌀", "Smoke rings, coming up! 💨✨")
    override val landLines get() = listOf("Phew, dizzy genie 😵‍💫", "Magic, no? ✨")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 2.8f))
}
