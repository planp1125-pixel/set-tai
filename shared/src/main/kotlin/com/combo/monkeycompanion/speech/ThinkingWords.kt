package com.combo.monkeycompanion.speech

import com.combo.monkeycompanion.character.Character

/**
 * v10.47 what a character shows while its brain is thinking, instead of a plain "Hmm…": short, in its own style,
 * a new one every second or so ("Scheming…", "Plotting mischief…"). Studio characters get friendly general ones.
 */
object ThinkingWords {
    private val GENERAL = listOf("Thinking…", "Cooking up an answer…", "Hmm, let me see…", "Putting words together…", "Almost got it…", "Thinking really hard…")

    private val BY_ID = mapOf(
        "devil" to listOf("Scheming…", "Plotting mischief…", "Stirring the pot…", "Sharpening my horns…", "Brewing trouble…", "Checking my naughty list…"),
        "angel" to listOf("Asking the clouds…", "Polishing my halo…", "Thinking kind thoughts…", "Consulting the stars…", "Fluffing my wings…"),
        "monkey" to listOf("Peeling the answer…", "Consulting my banana…", "Swinging through ideas…", "Scratching my head…", "Monkeying around…"),
        "superboy" to listOf("Flying to the answer…", "Scanning the city…", "Using super-brain…", "Saving the day… one sec…", "Cape flapping…"),
        "armour" to listOf("Booting up…", "Running diagnostics…", "Charging the thrusters…", "Calculating…", "Tightening bolts…"),
        "mask" to listOf("Sneaking up on it…", "Gathering clues…", "Thinking in the shadows…", "Cracking the case…"),
        "rocketgirl" to listOf("Launching thoughts…", "3… 2… 1… thinking…", "Fuelling up…", "Plotting a course…"),
        "hollowman" to listOf("Echo… echo… thinking…", "Floating through ideas…", "Haunting the answer…", "Whispering to myself…"),
        "surfer" to listOf("Riding the wave…", "Waiting for the big one…", "Catching an idea…", "Paddling out…"),
        "skater" to listOf("Rolling it around…", "Doing a kickflip of thought…", "Grinding on it…", "Picking up speed…"),
        "robot" to listOf("Processing… beep boop", "Computing… 🤖", "Loading thoughts… 42%", "Whirr… thinking…"),
        "skeleton" to listOf("Rattling my brain… oh wait 💀", "Thinking… clack clack", "Hmm, bone-storming…", "Let me skull it over…"),
        "genie" to listOf("Consulting the lamp…", "Rubbing my head for ideas… 🪔", "Shazoom… thinking…", "Hmm, wish processing…"),
        "rangoli" to listOf("Joining the dots…", "Thinking in colours… 🎨", "One more loop…", "Hmm, which colour…"),
        "dragon" to listOf("Rawr, thinking…", "Warming up my brain…", "Puffing it over… 💨", "Smoke means thinking…"),
        "parrot" to listOf("Kee-kee, thinking…", "Checking my satchel…", "Sorting the letters…", "Flapping it over…"),
        "mermaid" to listOf("Blowing thought bubbles…", "Diving for an answer…", "Asking the fishes…", "Swimming through ideas…"),
        "ghost" to listOf("Floating through ideas…", "Oooo… thinking…", "Peeking through the walls…", "Fluffing my sheet…"),
        "natya" to listOf("Counting the beats…", "Tha ka dhi mi… thinking…", "Finding the rhythm…", "Practising an answer…"),
        "firefly" to listOf("Blink blink… thinking…", "Lighting up an idea…", "Asking the stars…", "Glowing on it…"),
        "billa" to listOf("Licking my paw… thinking…", "Purring over it…", "Stalking the answer…", "Nine lives, one idea…"),
        "chittu" to listOf("Sniffing out the answer…", "Nibbling on it…", "Running in my wheel…", "Squeak… thinking…"),
        "gajju" to listOf("Thinking with my big brain…", "Remembering everything…", "Trunk-storming…", "Stomping through ideas…"),
        "veera" to listOf("Spinning it round in my head… 🌀", "Focus, footwork, answer…", "Thinking in figure-eights…", "Steady stance… thinking…"),
        "tara" to listOf("Balancing that thought… 🤸‍♀️", "Walking it through, step by step… 🎪", "Arms out, thinking…", "Hmm, wobble wobble… thinking…"),
        "paati" to listOf("Let me find my glasses… 👓", "In my time we knew this… 💭", "Wait, dear, Paati is thinking… 😌", "Stirring the thoughts… 🍲"),
        "chameleon" to listOf("Changing colours… 🌈", "Looking both ways at once… 👀", "Slowly… slowly… 🦎", "Testing my lights… 💡"),
        "hen" to listOf("Hatching an idea… 🐣", "Sitting on that thought… 🥚", "Cluck… let me think… 💭", "Pecking at the answer… 🐔"),
        "frog" to listOf("Jumping to the answer… 🐸", "Hmm… ribb… it… 💭", "Catching a thought… 👅", "Splashing around for ideas… 💦"),
        "panda" to listOf("Chewing on that thought… 🎋", "Thinking… with my tummy 🐼", "Hmm… sleepy thoughts… 💭", "One bite, then the answer… 😋"),
        "auto" to listOf("Taking a short cut to the answer… 🛺", "Stuck in thought traffic… 🚦", "Checking the meter… 🧾", "Two minutes, boss… 🛺💨"),
        "zoe" to listOf("Shaking up an idea… 🎨", "Sketching an answer… ✏️", "Mixing the colours… 🌈", "Hmm, pink or teal… 💭"),
        "professor" to listOf("Hmm, let me check my notes… 🤓", "Mixing up an answer… 🧪", "One more drop of thinking… 💭", "Calculating… carry the one… 🧮"),
        "kaaval" to listOf("Checking every corner… 🏮", "Hmm, twirling my moustache… thinking…", "Lantern up, looking for the answer… 🔦", "Asking Vellai… 🐴"),
        "astro" to listOf("Floating through ideas… 🫧", "Checking with mission control… 🧑‍🚀", "Orbiting the answer… 🪐", "Zero-gravity thinking…"),
        "alien" to listOf("Scanning Earthling logic… 🛸", "Consulting my three eyes…", "Beaming up an answer… ✨", "Beep-zorp… thinking…"),
    )

    /** Its own random numbers: never the companion frame loop's (GoldenTraceTest). */
    private val rng = java.util.Random()

    fun all(c: Character): List<String> = BY_ID[c.id] ?: GENERAL

    /** The [i]-th word for [c] (wraps around); a negative [i] picks one at random. */
    fun pick(c: Character, i: Int): String {
        val list = all(c)
        val k = if (i < 0) rng.nextInt(list.size) else i % list.size
        return list[k]
    }
}
