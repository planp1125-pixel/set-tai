package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v11.0 Rangu the rangoli girl's fixed powers. Pure data plans; poses in Rangu.adapt(), the bowl, powder, petals and
// the colour ring in RangoliRenderer, the full-screen kolam in RangoliFx. No cooldowns.

/**
 * Full screen: she sprinkles powder and a giant kolam blooms across the screen: the dots pop in, white lines loop
 * round them, the petals fill with colour one ring at a time, four diyas light up, then it all sparkles away.
 * Reuses the CHARGE phase (screen layer); ScreenFx draws RangoliFx for this id instead of the storm tint.
 */
object KolamBloomPower : Superpower("kolam_bloom", "Kolam bloom", "Draws a giant glowing kolam across your whole screen", emptySet()) {
    override val startLines get() = listOf("Watch! A kolam just for you! 🌸", "Dots first, then the magic ✨", "Rangoli time! Hold still, screen! 🎨")
    override val landLines get() = listOf("Ta-da! Your screen is festive now 🪔", "Pretty, no? Paati taught me 🌸", "Happy colours for a happy day! ✨")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.CHARGE, 5.6f), PowerStep(PowerPhase.POSE, 0.8f))
}

/** Throws a handful of marigold, rose and jasmine petals in the air; they flutter down around her. */
object PetalShowerPower : Superpower("petal_shower", "Flower shower", "Throws marigold, rose and jasmine petals that flutter down", emptySet()) {
    override val startLines get() = listOf("Flowers for you! 🌼", "Petal rain! 🌸🌼", "Catch them if you can! 🌺")
    override val landLines get() = listOf("Smells like a temple festival 🌼", "Hehe, petals in my braid now 🌸")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 3.2f))
}

/** Twirls round and round, her pavadai flaring out, leaving a ring of coloured powder on the floor. */
object ColourTwirlPower : Superpower("colour_twirl", "Pavadai twirl", "Twirls so her pavadai flares out, leaving a ring of colours", emptySet()) {
    override val startLines get() = listOf("Twirl time! 💃", "Watch my pavadai fly! 🌀", "Round and round! 🎨")
    override val landLines get() = listOf("Whoa, dizzy… but pretty! 😵‍💫🌸", "A colour ring for you! 🌈")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 2.8f))
}
