package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v10.129 Camo's fixed powers. Poses in Camo.adapt(), the body in ChameleonRenderer, the full-screen parts in FunFx.

/** Full screen: a big Camo shoots his long tongue at glowing bugs of every colour, and turns the colour of each one. */
object BugCatchPower : Superpower("bug_catch", "Bug catcher", "His long tongue catches bugs of every colour, and he turns that colour", emptySet()) {
    override val startLines get() = listOf("Ooh, colourful snacks! 🐞", "Don't move, little lunch… 👅", "Red one first. No, yellow! 🐞")
    override val landLines get() = listOf("I can taste the rainbow 🌈", "Red is spicy. Blue is minty 😋", "You are what you eat! 🌈🦎")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 7.8f))
}

/** Full screen: the whole screen becomes a wall of box lights, ending with a beating heart. */
object LightShowPower : Superpower("light_show", "Light show", "The whole screen turns into a wall of dancing box lights", emptySet()) {
    override val startLines get() = listOf("Lights on! 🚦✨", "Plug me in! 🔌", "Ready for the show? 💡")
    override val landLines get() = listOf("My electricity bill… 😅", "That was for you ❤️", "Encore? Just tap me 💡")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 7.4f))
}

/** Full screen: he turns to glass and is gone; only his rolling eyes pop up, until he lights up big in the middle. */
object NowYouSeeMePower : Superpower("now_you_see_me", "Now you see me", "He turns to glass and vanishes. Only his eyes pop up around the screen", emptySet()) {
    override val startLines get() = listOf("Count to three. I'm gone 🫥", "You can't see me! 👀", "Find me if you can 🦎")
    override val landLines get() = listOf("I was there the whole time 😎", "Nobody ever finds me 🫥", "You looked right at me! 😂")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 6.8f))
}

/** Full screen: he races across, row after row, and leaves the screen painted in rainbow boxes. */
object PaintScreenPower : Superpower("paint_screen", "Paint the screen", "He races across and paints the whole screen in rainbow boxes", emptySet()) {
    override val startLines get() = listOf("This screen needs colour! 🎨", "Hold my branch! 🎨💨", "Paint job, two minutes! 🖌️")
    override val landLines get() = listOf("Modern art. You're welcome 🎨", "Oops. It's washable 😅", "I signed it with my tail 🌀")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 6.8f))
}
