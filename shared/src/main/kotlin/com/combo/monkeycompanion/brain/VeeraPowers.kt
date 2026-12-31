package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v10.109 Veera's fixed powers (the silambam girl). Pure data plans; the poses are in Veera.adapt(), the stick, fire and
// wind in VeeraRenderer, the flying stick of the boomerang in VeeraFx (full screen). No cooldowns.

/**
 * Her signature, the kambu boomerang: a fast two-hand whirl, she throws the stick, it flies all over the screen
 * spinning (loops, a swoop past each edge, a whoosh trail and a little "TAK!" where it turns), comes back and she
 * catches it, then a spin at her side and the stick planted again.
 */
object KamburangPower : Superpower("kamburang", "Kambu boomerang", "She whirls her stick and throws it: it flies all over the screen like a boomerang and comes back to her hand", emptySet()) {
    override val startLines get() = listOf("Kambu… GO! 🪃💨", "Watch it fly! 🌀", "Here it comes back… catch! 🪃")
    override val landLines get() = listOf("Caught it! 😎🥢", "Did you see it fly round your screen?! 🪃✨", "Every time, it comes back to me 💪")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(
        PowerStep(PowerPhase.CHARGE, com.combo.monkeycompanion.character.Veera.KAMBURANG_SECS),   // whirl, throw, it flies round the screen, catch, spin
        PowerStep(PowerPhase.POSE, 0.9f),     // the stick salute
    )
}

/** The fire-ring show: the whirl gets so fast the stick becomes a blazing ring, sparks fly, then it cools down. */
object SilambamFireRingPower : Superpower("firering", "Ring of fire", "The two-hand whirl gets so fast the stick turns into a blazing ring of fire", emptySet()) {
    override val startLines get() = listOf("Faster… FASTER! 🔥", "Ring of fire! 🔥🌀", "Watch the stick burn bright! 🔥")
    override val landLines get() = listOf("Phew, it's hot! 🥵🔥", "Did you see the ring? 🔥😎", "Cooling down… 💨")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 5.2f))
}

/** Whirlwind: figure-eights over her head, faster and faster, with wind swirling round her. */
object WhirlwindPower : Superpower("whirlwind", "Whirlwind", "Figure-eights over her head, faster and faster, until a little whirlwind swirls round her", emptySet()) {
    override val startLines get() = listOf("Figure-eight time! 8️⃣🌀", "Whoosh whoosh! 💨", "Hold on to your phone! 🌪️")
    override val landLines get() = listOf("Did you count the eights? 😄", "Whew, windy! 💨", "Spin complete! 🌀")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 5.4f))
}

/** The silambam salute: the stick across her chest, the tip to the floor, a bow. */
object SilambamSalutePower : Superpower("salute", "Silambam salute", "The stick across her chest, its tip to the floor, and a respectful bow", emptySet()) {
    override val isMove get() = true   // v10.125 a cute move, not a power to send
    override val startLines get() = listOf("Vanakkam! 🙏🥢", "First, respect! 🙏", "A salute for you 🙏")
    override val landLines get() = listOf("Ready to practise! 💪", "Vanakkam 🙏😊", "Now we can begin 🥢")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 2.6f))
}
