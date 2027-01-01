package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v10.127 Bubbu's fixed powers. Poses in Bubbu.adapt(), the body in PandaRenderer, the full-screen parts in FunFx.

/** Full screen: he curls into a ball, bounces off the walls, and bowls down ten bamboo pins. STRIKE! */
object PandaBowlingPower : Superpower("panda_bowling", "Panda bowling", "He becomes the ball, bounces off the walls and knocks down every pin", emptySet()) {
    override val startLines get() = listOf("Watch this! I am the ball! 🎳🐼", "Curl… and roll! 🐼", "No diet needed. Round is good! 🎳")
    override val landLines get() = listOf("Strike! …why is the room spinning? 😵", "Exercise done for this year 😌", "Being round is a talent 😎")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 6f))
}

/** Full screen: a bamboo forest shoots up, and he eats the whole thing. */
object BambooForestPower : Superpower("bamboo_forest", "Eat the forest", "A bamboo forest covers the screen, and he eats all of it", emptySet()) {
    override val startLines get() = listOf("Just a small snack… 🎋", "I smell lunch 🎋😋", "Who planted my breakfast? 🎋")
    override val landLines get() = listOf("Excuse me 😳", "Okay. Now, what's for dinner? 😋", "I feel light. Like a full truck 🐼")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 6f))
}

/** Full screen: night falls, a giant Bubbu snores on a cloud, the alarm rings... five more minutes. */
object FiveMinutesPower : Superpower("five_minutes", "5 more minutes", "A giant sleeping Bubbu on a cloud, until the alarm rings", emptySet()) {
    override val startLines get() = listOf("Good night! It's only noon 😴", "Nap time. Do not disturb 😴", "I'll just close my eyes… 💤")
    override val landLines get() = listOf("Five more minutes… 😴", "Who invented alarms? 😤⏰", "I was awake. I was testing the cloud ☁️")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 6.4f))
}
