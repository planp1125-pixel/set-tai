package com.combo.monkeycompanion.brain

import com.combo.monkeycompanion.character.Professor
import kotlin.random.Random

// Professor's powers (the old-school chemistry professor). Pure data plans; the poses are in Professor.adapt(), the
// beaker, flames, smoke and bubbles in ProfessorRenderer. No cooldowns.

/**
 * His signature, the experiment: one drop too many, the beaker rattles, BOOM. Half the time it bursts into flames (his
 * hair catches too, he pats it out), half the time a huge cloud of coloured smoke swallows him. Either way he comes out
 * cartoon-black, hair frazzled, coughs a puff of smoke, wipes his glasses clean and says "Interesting!".
 * The plan carries the variant: CHARGE = the fire, BREATH = the coloured smoke.
 */
object ExperimentPower : Superpower("experiment", "Experiment", "One drop too many… BOOM! Fire or coloured smoke, and a very sooty professor", emptySet()) {
    override val startLines get() = listOf("Now… just ONE more drop 🧪", "Observe closely, class! 🧪👀", "This time it will work, I'm sure of it 🤓")
    override val landLines get() = listOf("*cough* Interesting… very interesting 🤓💨", "Hmm. Note to self: less drops 😅", "That was… the expected result. Yes. 😳")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) =
        listOf(PowerStep(if (rnd.nextBoolean()) PowerPhase.CHARGE else PowerPhase.BREATH, Professor.BLAST_SECS))
}

/** The bubble brew: the beaker foams and blows big shiny rainbow bubbles that float up over the screen. */
object BubbleBrewPower : Superpower("bubblebrew", "Bubble brew", "His beaker foams and blows big shiny bubbles all over the screen", emptySet()) {
    override val startLines get() = listOf("A little soap, a little science 🫧", "Bubbles, class! For SCIENCE 🫧🧪", "Watch the surface tension 🤓🫧")
    override val landLines get() = listOf("Beautiful, aren't they? 🫧", "Pop! Pop! Hehe 😄", "Science is fun 🧪✨")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.CHARGE, Professor.BUBBLE_SECS))
}

/** The colour show: he pours one flask into the other and the solution runs through every colour, sparkling. */
object ColourShowPower : Superpower("colourshow", "Colour show", "He pours one flask into another and the solution turns every colour", emptySet()) {
    override val startLines get() = listOf("Green plus a pinch of magic… 🧪🌈", "Watch the colours, class! 🌈", "Chemistry is just cooking with colours 🧪")
    override val landLines get() = listOf("Ta-daa! 🌈🧪", "And THAT is a reaction 🤓", "Magnificent! 🌈")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, Professor.POUR_SECS))
}

/** Eureka!: a hop, a finger up and a light bulb pops on over his head. */
object EurekaPower : Superpower("eureka", "Eureka!", "A hop, a finger in the air and a light bulb over his head", emptySet()) {
    override val isMove get() = true   // v10.125 a cute move, not a power to send
    override val startLines get() = listOf("EUREKA! 💡", "I've got it! I've GOT it! 💡🤓", "Aha! 💡")
    override val landLines get() = listOf("Now… what was it again? 🤔", "Genius 💡😎", "Write that down, class! 📝")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, Professor.EUREKA_SECS))
}
