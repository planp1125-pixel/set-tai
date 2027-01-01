package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v10.129 Camo's fixed powers. Poses in Camo.adapt(), the body in ChameleonRenderer, the full-screen parts in FunFx.
// v10.130 he does them himself, at his own size: every plan starts with getting his feet on the floor ([toFloor]).

/** Leg 0 of his plans: down to the floor if he was on a wall or the top edge (else no time at all). */
private fun toFloor(x0: Float, y0: Float) = PowerStep(PowerPhase.LAND, if (y0 > 0.03f) 0.35f + 0.45f * y0 else 0.05f, x0, 0f)

/** He walks a few steps, then shoots his long tongue at glowing bugs of every colour all over the screen, and turns the colour of each one. */
object BugCatchPower : Superpower("bug_catch", "Bug catcher", "His long tongue catches bugs of every colour, and he turns that colour", emptySet()) {
    override val startLines get() = listOf("Ooh, colourful snacks! 🐞", "Don't move, little lunch… 👅", "Red one first. No, yellow! 🐞")
    override val landLines get() = listOf("I can taste the rainbow 🌈", "Red is spicy. Blue is minty 😋", "You are what you eat! 🌈🦎")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(toFloor(x0, y0),
        PowerStep(PowerPhase.FLY, 1f, (if (x0 > 0.5f) x0 - 0.16f else x0 + 0.16f).coerceIn(0.12f, 0.88f), 0f),   // a few steps towards the middle, so the bugs are in front of him
        PowerStep(PowerPhase.DROOP, 8f), PowerStep(PowerPhase.POSE, 0.9f))
    override val peekSecs: Float get() = 2.6f
}

/** Full screen: the whole screen becomes a wall of box lights, ending with a beating heart. */
object LightShowPower : Superpower("light_show", "Light show", "The whole screen turns into a wall of dancing box lights", emptySet()) {
    override val startLines get() = listOf("Lights on! 🚦✨", "Plug me in! 🔌", "Ready for the show? 💡")
    override val landLines get() = listOf("My electricity bill… 😅", "That was for you ❤️", "Encore? Just tap me 💡")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(toFloor(x0, y0), PowerStep(PowerPhase.DROOP, 7.4f), PowerStep(PowerPhase.POSE, 0.9f))
}

/** Full screen: he turns to glass and is gone; only his rolling eyes pop up, until he is back in his old place and all his lights go on. */
object NowYouSeeMePower : Superpower("now_you_see_me", "Now you see me", "He turns to glass and vanishes. Only his eyes pop up around the screen", emptySet()) {
    override val startLines get() = listOf("Count to three. I'm gone 🫥", "You can't see me! 👀", "Find me if you can 🦎")
    override val landLines get() = listOf("I was there the whole time 😎", "Nobody ever finds me 🫥", "You looked right at me! 😂")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(toFloor(x0, y0), PowerStep(PowerPhase.DROOP, 6.8f), PowerStep(PowerPhase.POSE, 1f))
    override val peekSecs: Float get() = 1.6f
}

/** He races once round the screen, up the side, along the top and down again, and the boxes behind him paint the whole screen. */
object PaintScreenPower : Superpower("paint_screen", "Paint the screen", "He races round the edges and paints the whole screen in rainbow boxes", emptySet()) {
    override val startLines get() = listOf("This screen needs colour! 🎨", "One lap, one painting! 🎨💨", "Paint job, two minutes! 🖌️")
    override val landLines get() = listOf("Modern art. You're welcome 🎨", "Oops. It's washable 😅", "I signed it with my tail 🌀")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(toFloor(x0, y0),
        PowerStep(PowerPhase.FLY, 0.3f + 0.8f * (1f - x0), 1f, 0f), PowerStep(PowerPhase.FLY, 1.35f, 1f, 1f), PowerStep(PowerPhase.FLY, 1.05f, 0f, 1f),
        PowerStep(PowerPhase.FLY, 1.35f, 0f, 0f), PowerStep(PowerPhase.FLY, 0.3f + 0.8f * x0, x0.coerceIn(0.1f, 0.9f), 0f), PowerStep(PowerPhase.POSE, 2.2f))
    /** He runs the whole lap the same way round, upside down along the top. */
    override val looks: Int get() = 1
}
