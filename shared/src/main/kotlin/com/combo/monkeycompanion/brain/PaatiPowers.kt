package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v10.127 Paati's fixed powers. Poses in Paati.adapt(), the body in PaatiRenderer, the full-screen parts in FunFx.

/** Full screen: her slipper bounces off every wall, THWACKS the glass, and comes back to her hand. */
object FlyingSlipperPower : Superpower("flying_slipper", "Flying slipper", "Her slipper bounces off every wall, smacks the screen, and comes back", emptySet()) {
    override val startLines get() = listOf("Still on the phone? Wait… 🩴", "Where is my slipper… 😤🩴", "One… two… 🩴")
    override val landLines get() = listOf("Never misses. Now come, eat! 😄", "I love you. But sleep on time! ❤️", "Fifty years of practice 😎🩴")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 5.6f))
}

/** Full screen: a banana leaf slides in, food lands on it one by one, then it rains laddus. */
object FeastPower : Superpower("paati_feast", "Did you eat?", "A banana leaf feast fills the screen, then it rains laddus", emptySet()) {
    override val startLines get() = listOf("Did you eat? You look thin! 🍛", "Sit. Eat. Then talk 🍛", "Just one small meal… 😇")
    override val landLines get() = listOf("One more laddu. I said ONE MORE 😄", "Good child. Now I am happy ❤️", "That was only the starter 🍛")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 5.8f))
}

/** Full screen: grumpy bad eyes float about; her flame's golden ring turns every one of them into a flower. */
object BadEyesPower : Superpower("bad_eyes", "Bad eyes, go away!", "Her flame turns every grumpy eye on the screen into a flower", emptySet()) {
    override val startLines get() = listOf("Too many people looked at you today 🧿", "Stand still. Paati will remove the bad eyes 🔥", "Bad eyes, go away! 🔥")
    override val landLines get() = listOf("All gone! Nobody can touch you now ❤️", "See? You already look better 🌼", "Now nothing bad will come near 😊")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 5.4f))
}
