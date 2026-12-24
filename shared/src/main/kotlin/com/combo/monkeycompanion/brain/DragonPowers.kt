package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v10.99 Pori the baby dragon's fixed powers. The two big ones fill the screen for a few seconds through the
// shared full-screen layer (ScreenFx → DragonFx): BREATH = his fire, PEEK = his giant face. Poses in Pori.adapt().

/** Signature: a big inhale, then a fire breath that sweeps right across the screen. */
object FireBreathPower : Superpower("firebreath", "Fire breath", "A huge inhale, then a fire breath right across the screen", emptySet()) {
    override val startLines get() = listOf("Hhhhhh… 🔥🔥🔥", "Stand back! Dragon fire! 🐉🔥", "One… two… FWOOSH! 🔥")
    override val landLines get() = listOf("*cough* Little bit smoky 😅💨", "Toasty! 🔥😎", "Did I burn anything? No? Good 😇")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(
        PowerStep(PowerPhase.BREATH, 3.6f, x0, 0f),
        PowerStep(PowerPhase.POSE, 1.4f),
    )
}

/** He grows BIG: his huge face fills the screen from the edge, looks at you, roars, hiccups and shrinks back. */
object GiantDragonPower : Superpower("dragon_giant", "Grow big", "Grows giant: his huge face fills the screen and ROARS", emptySet()) {
    override val startLines get() = listOf("I'm getting BIGGER! 🐉", "Watch me grow! 😤🐉", "Giant dragon time!")
    override val landLines get() = listOf("*hic* …tiny again 😅", "Roar! …that was loud, sorry 🙈", "Big dragon, small hiccup 🐉")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(
        PowerStep(PowerPhase.PEEK, 4.8f, x0, 0f),
        PowerStep(PowerPhase.POSE, 1.2f),
    )
}

/** A loop all round the screen on his little wings, a puffy smoke trail behind him. */
object SkyLoopPower : Superpower("skyloop", "Sky loop", "Flies a loop all around the screen with a smoke trail", setOf(PowerKit.SPEED_LINES)) {
    override val startLines get() = listOf("Wheee! Loop the loop! 🐉💨", "Wings, go go go! 🪽", "Sky dragon! 🌤️🐉")
    override val landLines get() = listOf("Ta-da! 🐉✨", "Dizzy… but cool 😵‍💫😎")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random): List<PowerStep> {
        val far = if (x0 < 0.5f) 0.85f else 0.15f
        return listOf(
            PowerStep(PowerPhase.DROOP, 0.3f, x0, y0.coerceIn(0f, 0.8f)),
            PowerStep(PowerPhase.FLY, 1.0f, far, 0.75f, 0.25f),
            PowerStep(PowerPhase.FLY, 0.9f, 0.5f, 0.95f, 0.2f),
            PowerStep(PowerPhase.FLY, 0.9f, 1f - far, 0.6f, 0.25f),
            PowerStep(PowerPhase.FLY, 1.0f, x0, y0.coerceIn(0f, 0.8f), 0.2f),
            PowerStep(PowerPhase.POSE, 0.7f),
        )
    }
}
