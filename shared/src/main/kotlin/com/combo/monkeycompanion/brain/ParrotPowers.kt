package com.combo.monkeycompanion.brain

import kotlin.random.Random

// v10.98 Thapaal the postman parrot's fixed powers. Pure data plans; poses in Thapaal.adapt(), the letter,
// notes and feathers in ParrotRenderer. No cooldowns.

/** Flies up, pulls a letter out of the satchel, opens it and reads it out ("kee-kee! a letter for you!"). */
object LetterDeliveryPower : Superpower("letter", "Letter delivery", "Pulls a letter out of the satchel, opens it and reads it out", emptySet()) {
    override val startLines get() = listOf("Kee-kee! Letter for you! ✉️", "Postman Thapaal reporting! 📬", "Special delivery, kee-kee! ✉️🦜")
    override val landLines get() = listOf("Delivered! Sign here, please 😄✍️", "Thapaal never loses a letter! 📬", "Kee-kee! Reply soon! ✉️")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 3.4f))
}

/** A head-bobbing kee-kee song with music notes popping out of his beak. */
object KeeKeeSongPower : Superpower("keekee_song", "Kee-kee song", "Bobs his head and sings a kee-kee song with music notes", emptySet()) {
    override val startLines get() = listOf("Kee-kee-kee! 🎶", "Song time! Bob with me! 🦜🎵", "Kee kee, laa laa! 🎶")
    override val landLines get() = listOf("Thank you, thank you! 🦜🎤", "Encore? Kee-kee! 🎶")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 3.0f))
}

/** Spins round and round, green feathers fluttering down around him. */
object FeatherSpinPower : Superpower("feather_spin", "Feather spin", "Spins round and round as green feathers flutter down", emptySet()) {
    override val startLines get() = listOf("Feather spin! 🪶🌀", "Watch the feathers fly! 🦜🪶")
    override val landLines get() = listOf("Whoa, dizzy bird… 😵‍💫🦜", "Ta-da! Feather rain! 🪶✨")
    override val crashChance get() = 0f
    override fun plan(x0: Float, y0: Float, crash: Boolean, rnd: Random) = listOf(PowerStep(PowerPhase.POSE, 2.8f))
}
