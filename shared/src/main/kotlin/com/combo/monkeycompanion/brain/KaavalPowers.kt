package com.combo.monkeycompanion.brain

import com.combo.monkeycompanion.character.KaavalVeeran
import kotlin.random.Random

// Kaaval Veeran's powers (the village night watchman). Pure data plans; the poses are in KaavalVeeran.adapt(), the
// lantern, dome and beam in KaavalRenderer, the full-screen guard dome and the beam in KaavalFx. No cooldowns.

/**
 * His signature, the guard light: he lifts the lantern, it flares, a warm golden dome spreads over the whole screen,
 * and the pranks other characters throw (a water balloon, a custard pie) bounce off it with a TING. Then a twirl of
 * the moustache and a salute. Sent to a friend, the dome stays on their screen for a while and turns pranks away.
 */
object GuardLightPower : Superpower("guardlight", "Guard light", "His lantern flares and a golden dome covers the screen: pranks bounce right off it", emptySet()) {
    override val startLines get() = listOf("Kaaval! Nobody pranks this screen tonight 🏮🛡️", "Lantern up… guard light ON! ✨", "Under my watch, you're safe 🛡️")
    override val landLines get() = listOf("Bounced right off! 😎", "Guarded, as always 🏮", "Try again tomorrow, pranksters 😄🛡️")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(
        PowerStep(PowerPhase.CHARGE, KaavalVeeran.GUARD_SECS),   // lantern up, flare, dome, two pranks bounce off, twirl
        PowerStep(PowerPhase.POSE, 1.2f),                         // the salute
    )
}

/** The night patrol: the screen goes dark and his lantern beam sweeps it from side to side. "All clear!" */
object NightPatrolPower : Superpower("patrol", "Night patrol", "The screen goes dark and his lantern beam sweeps it, looking for trouble", emptySet()) {
    override val startLines get() = listOf("Who goes there? 🔦", "Night patrol! 🏮👀", "Let me check every corner…")
    override val landLines get() = listOf("All clear! 👍", "Nothing here but sleepy apps 😴", "Safe and sound 🏮")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.CHARGE, KaavalVeeran.PATROL_SECS))
}

/** The watch whistle: three sharp blasts, rings of sound (other characters on the screen stop what they're doing). */
object WatchWhistlePower : Superpower("whistle", "Watch whistle", "Three sharp blasts on his brass whistle: everyone on the screen freezes", emptySet()) {
    override val startLines get() = listOf("PRREEET! 📯", "Everybody… freeze! ✋", "Whistle time! 😤")
    override val landLines get() = listOf("Good. Order on the screen 😌", "Hehe, they all stopped 😄", "That's how a watchman whistles 💪")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, KaavalVeeran.WHISTLE_SECS))
}

/** A night ride: Vellai gallops in place, rears up with a neigh, lantern held high. */
object NightRidePower : Superpower("nightride", "Night ride", "Vellai the white horse gallops and rears up, lantern held high", emptySet()) {
    override val startLines get() = listOf("Vellai, let's go! 🐴💨", "Hee-haa! Night ride! 🏮🐴", "Clip-clop, clip-clop! 🐴")
    override val landLines get() = listOf("Good girl, Vellai 🐴💛", "What a ride! 😎", "Back on duty 🏮")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random): List<PowerStep> {
        val far = if (x0 < 0.5f) 0.88f else 0.12f   // v10.125 Vellai gallops right across the screen
        val home = y0.coerceIn(0f, 0.8f)
        return listOf(PowerStep(PowerPhase.DROOP, 0.6f, x0, home), PowerStep(PowerPhase.FLY, 2.8f, far, home, 0f), PowerStep(PowerPhase.POSE, 1.2f))
    }
}


/**
 * v10.113 Karuppu's thunder, the rare scene: midnight, a storm, and in a flash of lightning Kaaval Veeran's white horse
 * turns black and Karuppasamy rides her for a moment, calm, blessing, then the watchman is back on Vellai. Kept out of
 * the menus and random picks (Character.hiddenPowers): it comes rarely on a double-tap, and can be sent to a friend once
 * a week.
 */
object KaruppuThunderPower : Superpower("karuppu_thunder", "Karuppu's thunder", "Rare: at midnight, in a flash of lightning, Karuppasamy rides past on a black horse", emptySet()) {
    override val startLines get() = listOf("The night is changing… 🌩️", "Hush… listen to the thunder 🌩️")
    override val landLines get() = listOf("Did you see that? 🙏", "Karuppa… 🙏", "I felt it too 🙏")
    override val crashChance get() = 0f
    override val randomPick get() = false
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(
        PowerStep(PowerPhase.CHARGE, KaavalVeeran.THUNDER_SECS),
        PowerStep(PowerPhase.POSE, 1.2f),   // the salute
    )
}
