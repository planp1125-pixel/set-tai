package com.combo.monkeycompanion.brain

import com.combo.monkeycompanion.character.Zoe
import kotlin.random.Random

// v10.114 Zoe's fixed powers (the spray-paint artist). Pure data plans; the poses are in Zoe.adapt(), the can in
// ZoeRenderer, the paintings on the screen in ZoeFx (full screen). Sent to a friend, the painting lands on their screen.

/** Her signature: a big heart with a name in it, then the can sputters, she peeks in the nozzle… PSSHT, pink face. */
object SprayHeartPower : Superpower("sprayheart", "Spray heart", "She shakes her can and paints a big heart on your screen, with a name in it. Then the can goes off the wrong way…", emptySet()) {
    override val startLines get() = listOf("Shake shake… spray! 🎨💖", "One big heart, coming up! 💖", "Hold still, wall! 🎨")
    override val landLines get() = listOf("Oops… pink suits me, right? 😅💖", "Note to self: never peek in the nozzle 🙈", "The heart's perfect. My face… less so 😂")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.CHARGE, Zoe.HEART_SECS))
}

/** The proposal: a big red heart, "Will you be mine?", two boxes that both say yes, and she goes down on one knee. */
object SprayProposePower : Superpower("propose", "Will you be mine?", "A big red heart and \"Will you be mine?\" sprayed on the screen, with two boxes that both say YES", emptySet()) {
    override val startLines get() = listOf("Okay… this one's special 💖", "Shh, I'm painting something important 🎨", "Deep breath… 💖")
    override val landLines get() = listOf("So… what do you say? 💍💖", "Both boxes say yes, just saying 😊", "Will you? 🥺💖")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.CHARGE, Zoe.PROPOSE_SECS))
}

/** A name or any text in bubble letters, with a crown and stars. */
object SprayTagPower : Superpower("spraytag", "Spray a name", "Any name or words in big bubble letters on the screen, with a crown on top", emptySet()) {
    override val startLines get() = listOf("Your name in lights! Well, in paint ✍️🎨", "Bubble letters time! 🫧", "Watch this! ✍️")
    override val landLines get() = listOf("Looks good on your wall 😎", "Fresh paint! Don't touch 😄", "Signed, sealed, sprayed 🎨")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.CHARGE, Zoe.TAG_SECS))
}

/** A cheeky smiley in shades with a caption, then she puts her own shades on. */
object SprayMemePower : Superpower("spraymeme", "Spray a meme", "A cheeky smiley in shades with a caption, sprayed on the screen", emptySet()) {
    override val startLines get() = listOf("Meme time 😏🎨", "This one's for the group chat 😂", "Hehe, watch 😎")
    override val landLines get() = listOf("Nailed it 😎", "Deal with it 🕶️", "Art. Pure art 😂")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.CHARGE, Zoe.MEME_SECS))
}
