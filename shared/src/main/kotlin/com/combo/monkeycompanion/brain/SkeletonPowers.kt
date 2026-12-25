package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v10.103 Skully's fixed powers. Poses in Skully.adapt(), the body in SkeletonRenderer, the full-screen party in SkeletonFx.

/** Full screen: a clacky bone dance while little bones, skulls and music notes bounce across the whole screen. */
object BoneDancePower : Superpower("bone_dance", "Bone rattle dance", "A clacky dance while bones, skulls and music notes bounce across the screen", emptySet()) {
    override val startLines get() = listOf("Clack clack, bone dance! 💀🎶", "Shake your bones! 🦴", "Rattle time! 💃💀")
    override val landLines get() = listOf("Phew! All bones still attached… I think 💀", "That was humerus! Get it? 🦴😄")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.CHARGE, 4.8f), PowerStep(PowerPhase.POSE, 0.6f))
}

/** Falls into a pile of bones, they wiggle, then hop back together (arm on his head first, oops). */
object FallApartPower : Superpower("fall_apart", "Fall apart", "Collapses into a pile of bones, then hops back together", emptySet()) {
    override val startLines get() = listOf("Uh oh… *clatter* 💀", "Whoops, my bones! 🦴")
    override val landLines get() = listOf("Back together! Wait… that's my elbow 😅", "All bones present! Mostly 💀")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 3.6f))
}

/** Throws his own skull up like a ball, catches it and pops it back on backwards, then fixes it. */
object HeadTossPower : Superpower("head_toss", "Head toss", "Tosses his own skull up, catches it and puts it on backwards", emptySet()) {
    override val startLines get() = listOf("Heads up! Literally 💀", "Watch this trick! 🤹")
    override val landLines get() = listOf("Ta-da! Wait, why is everything behind me? 😵", "Caught it! Head-ache though 💀")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 3.0f))
}
