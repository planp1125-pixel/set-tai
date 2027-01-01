package com.combo.monkeycompanion.speech

import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.CharacterRegistry

/** v10.28: shared fallbacks must not turn every body into Settai the monkey. No RNG here. */
object CharacterHumor {
    private val monkeyWords = Regex("(?i)banana|monkey|monkeys|smart-ape|ooh ooh|🐒|🍌|🙉")
    val jokesById = mapOf(
        "monkey" to listOf("Why did I bring a banana to work? For the appeal!", "My banana budget is growing. My savings? Not so much.", "I opened a branch office. It was a tree."),
        "devil" to listOf("I hid my evil plan in a cloud. Now it's just a mist-chief!", "My horns are tiny. My prank paperwork is enormous.", "I summoned a scary shadow. It asked for a night-light."),
        "angel" to listOf("My halo slipped. Even kindness needs a little adjustment!", "I gave a cloud a hug. It felt on cloud nine.", "I tried to polish a star. It already had a glowing review."),
        "billa" to listOf("I caught the red dot! Then it filed an a-peel. Typical laser.", "I work very hard at napping. It's a full-time purr-fession.", "Chittu beat my trap again. I'm calling it modern art."),
        "chittu" to listOf("Billa set a trap. I left him a thank-you crumb.", "My cheese savings have holes. Still a solid investment!", "I'm not tiny. I'm travel-sized trouble."),
        "gajju" to listOf("I packed light. Just one trunk!", "My wings are tiny. My hugs are jumbo-sized.", "I tried tiptoeing. The floor applauded."),
        "superboy" to listOf("I rescued a sandwich. Hero work makes you hungry.", "My cape has one weakness: doors.", "Saving the day again. Does the day ever say thank you?"),
        "armour" to listOf("My suit needs an update. Apparently sarcasm has a patch.", "I ran a diagnostic. Result: spectacularly overqualified for standing here.", "The helmet's smart. The person looking for it? Wearing it."),
        "mask" to listOf("I pulled a rabbit from my hat. It charged me rent.", "My disguise was perfect. Even the mirror asked who I was.", "Secret mission: find the snack I hid from myself."),
        "rocketgirl" to listOf("Rocket parking is easy. It's the reverse gear that's exciting.", "I asked for more space. Mission control took that literally.", "My countdown got nervous. It needed a launch break."),
        "hollowman" to listOf("I won hide-and-seek. Nobody noticed.", "My ghost glide left no footprints. Very on-brand.", "The spotlight keeps asking where I am. I call that stage presence."),
        "surfer" to listOf("I waved at the ocean. It waved back. Very polite.", "My board is bored. Time to catch a wave!", "I tried surfing the web. My board got stuck in a tab."),
        "skater" to listOf("My board and I had a falling-out. Mostly falling.", "I nailed that trick! The pavement would like a word.", "Four wheels, two feet, one wildly optimistic landing."),
        "robot" to listOf("I tried to download a sense of humour. 3% complete.", "My antenna gets two channels. Both cartoons.", "I'm not lazy, I'm in power-saving mode."),
        "skeleton" to listOf("Why didn't I go to the party? No body to go with.", "I find bone puns humerus.", "I'd hug you, but my arm might fall off."),
        "genie" to listOf("I've been in a lamp for 3000 years. The Wi-Fi is terrible.", "Three wishes? I give unlimited jokes instead.", "My moustache curls itself. I just take the credit."),
        "rangoli" to listOf("I drew a kolam so big, the ants needed a map.", "My braid has its own fan club. It's the jasmine.", "Paati says dots first. I say snacks first."),
        "dragon" to listOf("I tried to blow out my birthday candles. I lit them instead.", "I'm not short, I'm fun-sized and fire-powered.", "My cave has Wi-Fi. The signal is hot."),
        "parrot" to listOf("I repeat everything twice. Everything twice.", "My job? Delivering letters. My hobby? Delivering gossip.", "I asked for a raise. They gave me a taller cap."),
        "mermaid" to listOf("I tried to walk once. It went swimmingly badly.", "Why don't fish play cards? They're scared of the net!", "My bubbles are tiny, but my drama is ocean-sized."),
        "ghost" to listOf("I tried to scare a cat. It asked if I was a pillowcase.", "Why don't ghosts lie? You can see right through them!", "I went to a party in my best sheet. Everyone said it was boo-tiful."),
        "firefly" to listOf("I'm not afraid of the dark. I bring my own light!", "My tail runs on good vibes. No charger needed.", "I blinked at a star. It blinked back. Best friends now."),
        "natya" to listOf("I practised so hard, my ankle bells asked for a holiday.", "My feet keep the rhythm. My brain is still finding the beat.", "I tried to stand still once. Lasted one beat."),
        "alien" to listOf("I flew 4 million miles just to try Earth pizza. Worth it!", "I have three eyes and still bumped into your screen edge.", "My UFO has seven disco lights and zero brakes."),
        "veera" to listOf("I spun my kambu so fast, the fan asked for tips.", "My stick and I have one rule: it always comes back.", "I practised figure-eights all day. Now I dream in eights."),
        "astro" to listOf("I tried to pour milk up here. Now it's a milk planet.", "My socks floated away. They're in orbit now.", "Gravity said hi. I didn't stop to listen."),
        "tara" to listOf("I tried to walk in a straight line on the floor. Too easy, I fell asleep.", "My rope and I have been together longer than my socks.", "You shook my rope? Cute. Try harder."),
        "kaaval" to listOf("I twirl my moustache ninety times a morning. The left side is still winning.", "Vellai is faster than me, but I have the lantern.", "A thief saw my moustache and gave up. True story."),
        "professor" to listOf("I told a chemistry joke once. No reaction.", "My experiments always work. Sometimes they work loudly.", "Forty-two beakers this year, and not one of them was my fault."),
        "paati" to listOf("I have two weapons: love and a slipper.", "Doctor said no sugar. So I changed the doctor.", "I don't snore. I dream I'm a motorbike."),
        "chameleon" to listOf("I lost at hide and seek once. My tail was blinking.", "I bought camouflage trousers. Now I can't find them.", "I told my friend to picture me. He said, which colour?"),
        "hen" to listOf("Why did I cross the road? None of your business. Cluck.", "My favourite day? Fry-day. No wait. Not that one.", "I tried yoga. I'm best at the sitting part."),
        "frog" to listOf("What's my favourite drink? Croak-a-cola.", "I'm so happy I could jump. So I did. Ow.", "Time is fun when you're having flies."),
        "panda" to listOf("I'm on a seafood diet. I see food, I eat it. Also bamboo.", "I don't need an alarm. I need a better reason.", "I'm black, white and read all over. Mostly menus."),
        "auto" to listOf("My meter works perfectly. It just doesn't like numbers.", "I never get lost. I discover new roads.", "My auto does zero to thirty. Eventually."),
        "zoe" to listOf("I painted a door once and tried to walk through it. Twice.", "My favourite colour is yes.", "Never look into the nozzle. I learned that the pink way.")
    )
    fun jokes(who: Character = CharacterRegistry.current): List<String> = jokesById[who.id]
        ?: (who as? com.combo.monkeycompanion.character.CustomCharacter)?.let { custom ->
            listOf("${custom.spec.relationship.callUser}, I dressed for adventure. Your screen was the destination!",
                "I'm ${custom.name}, your ${custom.noun}. Small screen, big personality!",
                "My ${custom.spec.outfitStyle.label.substringBefore(" (")} is ready. My dance steps? Still loading.")
        } ?: listOf("I'm ${who.name}. My big screen debut? A very small screen!", "I live rent-free on your screen. Excellent neighbourhood.", "I tried to step outside the screen. The edge had other plans.")

    fun pool(original: List<String>, replacement: List<String>?, who: Character = CharacterRegistry.current): List<String> {
        if (who.id == "monkey") return replacement ?: original
        // IDLE and BORED were not covered by the old RANDOM-only voice overrides.
        if (replacement == null && (original === Lines.IDLE || original === Lines.BORED || original === Lines.RANDOM)) return jokes(who)
        return (replacement ?: original).filterNot { monkeyWords.containsMatchIn(it) }.ifEmpty { jokes(who) }
    }
    fun safe(text: String, who: Character = CharacterRegistry.current): String =
        if (who.id != "monkey" && monkeyWords.containsMatchIn(text)) jokes(who).first() else text
    fun rest(id: String) = when (id) {
        "monkey" -> "banana break"; "devil" -> "secret prank-planning break"; "angel" -> "halo-polishing break"
        "billa" -> "catnap"; "chittu" -> "cheese break"; "gajju" -> "sugarcane break"
        "superboy" -> "quick patrol of the city"; "armour" -> "suit maintenance break"; "mask" -> "secret mission (it's a nap)"
        "rocketgirl" -> "rocket refuelling break"; "hollowman" -> "invisible dance rehearsal"; "surfer" -> "wave-watching break"; "skater" -> "board-check break"; "mermaid" -> "shell-polishing break"; "parrot" -> "letter-sorting break"; "dragon" -> "cave nap"; "rangoli" -> "kolam-powder refill break"; "genie" -> "lamp nap"; "robot" -> "charging break"; "skeleton" -> "bone-polishing break"
        "ghost" -> "sheet-fluffing break"; "firefly" -> "lamp-recharging nap"; "natya" -> "ankle-bell polishing break"; "alien" -> "UFO parking practice"; "veera" -> "stick-oiling break"; "astro" -> "floating nap"; "tara" -> "rope-hammock nap"; "kaaval" -> "daytime nap after night duty"; "professor" -> "beaker-washing break"; "zoe" -> "paint-drying break"; "paati" -> "resting-my-eyes break"; "auto" -> "tea-shop break"; "panda" -> "nap before the next nap"; "frog" -> "puddle break"; "hen" -> "egg-counting break"; "chameleon" -> "blending-in break"
        else -> "little rest"
    }
}
