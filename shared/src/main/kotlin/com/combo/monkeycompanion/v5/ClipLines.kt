package com.combo.monkeycompanion.v5

import com.combo.monkeycompanion.brain.Gag
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.SigPose
import kotlin.random.Random

/**
 * v10.120 share clips: every character has its own pool of funny, kind lines, each with its own reaction (moves from
 * that character's own move set) and a little effect, played in that character's own place (a [ClipScene]).
 * Before this, every clip used the monkey's six lines, his jungle and his banana gags, whoever was on screen.
 */
enum class ClipScene { JUNGLE, NIGHT_VILLAGE, NIGHT_SKY, STAGE, LAB, STREET, CITY, SPACE, BEACH, UNDERWATER, SKY, CIRCUS, KOLAM_YARD, SPOOKY, PARK, HOME, DESERT }

/** A small effect round the head while the line plays (drawn with shapes, so it works everywhere). */
enum class ClipFx { NONE, ZZZ, HEARTS, SPARKLES, NOTES, SWEAT, QUESTION, STARS, CONFETTI, BUBBLES, PETALS, SMOKE }

/** One move of a reaction: a signature move ([kind], a [SigPose]) or a shared state (optionally a [gag]). */
class ClipMove(val kind: Int = SigPose.NONE, val state: MonkeyState = MonkeyState.POWER, val gag: Gag? = null, val weight: Float = 1f) {
    val isSig get() = kind != SigPose.NONE
}

/** One share line: what it says, how the character reacts, and the effect. [tags] are words a chat request can ask for. */
class ClipLine(val text: String, val fx: ClipFx, val moves: List<ClipMove>, val tags: List<String> = emptyList())

/** How the character arrives: walks in from the left with [move] (a moving entry), or appears in place. */
class ClipEntry(val move: ClipMove, val walks: Boolean = true)

object ClipLines {
    private fun sig(k: Int, w: Float = 1f) = ClipMove(kind = k, weight = w)
    private fun st(s: MonkeyState, w: Float = 1f) = ClipMove(state = s, weight = w)
    private fun gag(g: Gag, w: Float = 1f) = ClipMove(state = MonkeyState.GAG, gag = g, weight = w)
    private fun line(text: String, fx: ClipFx, vararg moves: ClipMove, tags: String = "") =
        ClipLine(text, fx, moves.toList(), tags.split(' ').filter { it.isNotBlank() })

    private val WALK = ClipEntry(st(MonkeyState.WALK))

    val scenes: Map<String, ClipScene> = mapOf(
        "monkey" to ClipScene.JUNGLE, "devil" to ClipScene.SPOOKY, "angel" to ClipScene.SKY, "superboy" to ClipScene.CITY,
        "armour" to ClipScene.CITY, "mask" to ClipScene.STAGE, "billa" to ClipScene.STREET, "chittu" to ClipScene.HOME,
        "gajju" to ClipScene.SKY, "rocketgirl" to ClipScene.NIGHT_SKY, "hollowman" to ClipScene.STAGE, "surfer" to ClipScene.BEACH,
        "skater" to ClipScene.STREET, "mermaid" to ClipScene.UNDERWATER, "parrot" to ClipScene.PARK, "dragon" to ClipScene.SKY,
        "ghost" to ClipScene.SPOOKY, "firefly" to ClipScene.NIGHT_VILLAGE, "rangoli" to ClipScene.KOLAM_YARD, "genie" to ClipScene.DESERT,
        "robot" to ClipScene.LAB, "skeleton" to ClipScene.SPOOKY, "natya" to ClipScene.STAGE, "alien" to ClipScene.SPACE,
        "veera" to ClipScene.PARK, "astro" to ClipScene.SPACE, "tara" to ClipScene.CIRCUS, "kaaval" to ClipScene.NIGHT_VILLAGE,
        "professor" to ClipScene.LAB, "zoe" to ClipScene.STREET, "paati" to ClipScene.HOME, "auto" to ClipScene.STREET, "panda" to ClipScene.JUNGLE, "frog" to ClipScene.PARK, "hen" to ClipScene.PARK, "chameleon" to ClipScene.JUNGLE,
    )

    private val entries: Map<String, ClipEntry> = mapOf(
        "natya" to ClipEntry(sig(SigPose.NATYA_WALK)), "veera" to ClipEntry(sig(SigPose.VEERA_WALK)),
        "billa" to ClipEntry(sig(SigPose.TIPTOE)), "hollowman" to ClipEntry(sig(SigPose.GLIDE)), "skater" to ClipEntry(sig(SigPose.SKATE)),
        "chittu" to ClipEntry(sig(SigPose.ZIP)), "professor" to ClipEntry(sig(SigPose.PROF_POOF_IN), walks = false),
        "angel" to ClipEntry(sig(SigPose.FLOAT)), "alien" to ClipEntry(sig(SigPose.FLOAT)), "astro" to ClipEntry(sig(SigPose.FLOAT)),
        "ghost" to ClipEntry(sig(SigPose.FLOAT)), "firefly" to ClipEntry(sig(SigPose.FLOAT)), "gajju" to ClipEntry(sig(SigPose.FLAP)),
        "dragon" to ClipEntry(sig(SigPose.FLAP)), "parrot" to ClipEntry(sig(SigPose.FLAP)), "mermaid" to ClipEntry(sig(SigPose.RISE), walks = false),
        "tara" to ClipEntry(sig(SigPose.TARA_BOUNCE), walks = false),
    )

    fun scene(charId: String): ClipScene = scenes[charId] ?: ClipScene.HOME
    fun entry(charId: String): ClipEntry = entries[charId] ?: WALK

    val pools: Map<String, List<ClipLine>> = mapOf(
        "monkey" to listOf(
            line("Multitasking level: monkey 🍌🍌🍌", ClipFx.STARS, gag(Gag.JUGGLE), tags = "juggle"),
            line("Me walking into Monday 🍌", ClipFx.SWEAT, gag(Gag.SLIP), st(MonkeyState.GIGGLE, 0.5f), tags = "slip monday"),
            line("When the salary gets credited 💃", ClipFx.CONFETTI, st(MonkeyState.DANCE), tags = "dance salary"),
            line("Ilaiyaraaja on loop 🎸", ClipFx.NOTES, gag(Gag.AIR_GUITAR), tags = "guitar music song"),
            line("Achoo! Bless me 🤧", ClipFx.SWEAT, gag(Gag.SNEEZE), st(MonkeyState.GIGGLE, 0.5f), tags = "sneeze"),
            line("New DP loading… 🤳", ClipFx.SPARKLES, gag(Gag.SELFIE), tags = "selfie dp"),
            line("Bananas first, emails later 🍌", ClipFx.HEARTS, sig(SigPose.HELLO, 0.5f), st(MonkeyState.GIGGLE), tags = "funny"),
        ),
        "kaaval" to listOf(
            line("Guarding your phone all night, King 👑 Now I need a holiday 😴", ClipFx.ZZZ, sig(SigPose.KAAVAL_SALUTE), sig(SigPose.YAWN), sig(SigPose.CURL_SLEEP, 1.4f), tags = "sleep tired"),
            line("Phone at 2%, owner at 100% scrolling. Who is guarding whom? 🔦", ClipFx.QUESTION, sig(SigPose.LOOK_AROUND), sig(SigPose.ARMS_FOLD), tags = "battery"),
            line("Night duty report: zero thieves, one hundred reels 📱", ClipFx.STARS, sig(SigPose.KAAVAL_SALUTE), st(MonkeyState.TALKING), tags = "reels report"),
            line("No thieves tonight. Only your 47 open tabs 😮‍💨", ClipFx.SWEAT, sig(SigPose.LOOK_AROUND), st(MonkeyState.GIGGLE), tags = "tabs"),
            line("Seekiram thoongu da, phone-a naan paathukaren 🏮", ClipFx.SPARKLES, sig(SigPose.HELLO), sig(SigPose.KAAVAL_SALUTE), tags = "goodnight night"),
            line("Moustache on point, lantern on, battery saver off 😎", ClipFx.SPARKLES, sig(SigPose.ARMS_FOLD), sig(SigPose.HERO), tags = "moustache"),
            line("Vellai is asleep, I'm awake, you're still scrolling 🐎", ClipFx.ZZZ, sig(SigPose.LOOK_AROUND), sig(SigPose.YAWN), tags = "horse vellai"),
        ),
        "devil" to listOf(
            line("I'm not naughty, I'm limited edition 😈", ClipFx.SPARKLES, sig(SigPose.ARMS_FOLD), st(MonkeyState.GIGGLE), tags = "naughty"),
            line("Hid your charger. Just kidding… or am I? 🔌😈", ClipFx.QUESTION, sig(SigPose.LOOK_AROUND), st(MonkeyState.GIGGLE), tags = "charger prank"),
            line("Black magic? No, I just cleared your notifications ✨", ClipFx.SPARKLES, sig(SigPose.WICKED_BYE), sig(SigPose.HELLO), tags = "magic"),
            line("Angel is on leave today. You're stuck with me 😏", ClipFx.STARS, sig(SigPose.ARMS_FOLD), sig(SigPose.HELLO), tags = "angel"),
            line("Diet starts tomorrow. Tomorrow never comes 😈🍩", ClipFx.HEARTS, st(MonkeyState.GIGGLE), st(MonkeyState.DANCE), tags = "diet food"),
            line("Small horns, big plans 😈", ClipFx.STARS, sig(SigPose.HERO), sig(SigPose.WICKED_BYE), tags = "plans"),
        ),
        "angel" to listOf(
            line("Sending good vibes and zero spam 😇", ClipFx.HEARTS, sig(SigPose.HELLO), sig(SigPose.KISS), tags = "vibes love"),
            line("Halo polished. Patience still loading ⏳", ClipFx.SPARKLES, sig(SigPose.FOLD_HANDS), st(MonkeyState.THINKING), tags = "patience"),
            line("I forgive you for the 3am snacks 😇🍪", ClipFx.HEARTS, sig(SigPose.FOLD_HANDS), sig(SigPose.KISS), tags = "snacks food"),
            line("Free healing for tired thumbs ✨👍", ClipFx.SPARKLES, sig(SigPose.HELLO), sig(SigPose.FLOAT), tags = "healing"),
            line("Tutty did it. I just watched 😇", ClipFx.QUESTION, sig(SigPose.LOOK_AROUND), st(MonkeyState.GIGGLE), tags = "tutty"),
            line("My wings are tired from carrying your Monday ☁️", ClipFx.ZZZ, sig(SigPose.YAWN), sig(SigPose.CURL_SLEEP, 1.3f), tags = "sleep monday"),
        ),
        "superboy" to listOf(
            line("Saved the world before breakfast. Then saw a cockroach 😱", ClipFx.SWEAT, sig(SigPose.HERO), st(MonkeyState.STARTLED), tags = "cockroach scared"),
            line("Heat vision. Mostly used to reheat dosa 🔥", ClipFx.SPARKLES, sig(SigPose.HERO), st(MonkeyState.GIGGLE), tags = "dosa food"),
            line("Cape washed. Confidence still 200% 💪", ClipFx.STARS, sig(SigPose.HERO), sig(SigPose.ARMS_FOLD), tags = "confidence"),
            line("Faster than light. Slower than your Wi-Fi 🐢", ClipFx.SWEAT, sig(SigPose.RUN), sig(SigPose.SKID), st(MonkeyState.SAD, 0.6f), tags = "wifi fast"),
            line("Super strength, but the pickle jar won 🫙", ClipFx.SWEAT, sig(SigPose.HERO), st(MonkeyState.SAD), tags = "pickle"),
            line("Not all heroes wear capes. I do though 😎", ClipFx.STARS, sig(SigPose.HERO), sig(SigPose.SHAKA), tags = "hero cape"),
        ),
        "armour" to listOf(
            line("Armour on. Battery at 3%. Wish me luck 🔋", ClipFx.SWEAT, sig(SigPose.JETS), st(MonkeyState.SAD), tags = "battery"),
            line("Genius fix: turned it off and on again 🔧", ClipFx.SPARKLES, st(MonkeyState.THINKING), sig(SigPose.HERO), tags = "fix tech"),
            line("Built a rocket. Still can't find the TV remote 🚀", ClipFx.QUESTION, sig(SigPose.LOOK_AROUND), st(MonkeyState.SAD), tags = "remote"),
            line("Confetti rockets for no reason. You're welcome 🎉", ClipFx.CONFETTI, sig(SigPose.HELLO), st(MonkeyState.DANCE), tags = "party confetti"),
            line("Shield up. Relatives asking about marks? Blocked 🛡️", ClipFx.STARS, sig(SigPose.ARMS_FOLD), st(MonkeyState.GIGGLE), tags = "relatives"),
            line("Low power mode: me after lunch 😴", ClipFx.ZZZ, sig(SigPose.YAWN), sig(SigPose.SHUTDOWN, 1.3f), tags = "sleep lunch"),
        ),
        "mask" to listOf(
            line("My plan has no plan. That's the plan 🎭", ClipFx.CONFETTI, sig(SigPose.BOW), st(MonkeyState.DANCE), tags = "plan"),
            line("Belt full of gadgets. Used none. Danced instead 💃", ClipFx.NOTES, st(MonkeyState.DANCE), tags = "dance"),
            line("Ta-da! I fixed nothing, but with style 🎩", ClipFx.SPARKLES, sig(SigPose.POOF_IN), sig(SigPose.BOW), tags = "magic style"),
            line("Serious face loading… loading… failed 🤪", ClipFx.QUESTION, st(MonkeyState.THINKING), st(MonkeyState.GIGGLE), tags = "serious"),
            line("Applause please, I tied my own shoes 👏", ClipFx.CONFETTI, sig(SigPose.BOW), sig(SigPose.HELLO), tags = "applause"),
            line("Chaos? I call it personality ✨", ClipFx.STARS, sig(SigPose.SHAKA), st(MonkeyState.DANCE), tags = "chaos"),
        ),
        "billa" to listOf(
            line("Plan A: catch Chittu. Plan B: nap. Going with B 😴", ClipFx.ZZZ, sig(SigPose.LOOK_AROUND), sig(SigPose.CURL_SLEEP, 1.4f), tags = "sleep nap"),
            line("I knocked it off the table. For science 🐾", ClipFx.STARS, sig(SigPose.LICK_PAW), st(MonkeyState.GIGGLE), tags = "science"),
            line("Your keyboard is warm. It's mine now 🐱", ClipFx.ZZZ, sig(SigPose.CURL_SLEEP), tags = "keyboard"),
            line("Trap set. Trap backfired. Pretending it was planned 😼", ClipFx.SWEAT, st(MonkeyState.STARTLED), sig(SigPose.LICK_PAW), tags = "trap"),
            line("Ignoring you professionally since forever 💅", ClipFx.SPARKLES, sig(SigPose.ARMS_FOLD), sig(SigPose.LICK_PAW), tags = "ignore"),
            line("If I fits, I sits. Your phone screen included 📱", ClipFx.HEARTS, sig(SigPose.LICK_PAW), sig(SigPose.CURL_SLEEP), tags = "sit"),
        ),
        "chittu" to listOf(
            line("Outsmarted Billa again. Cheese is on me 🧀", ClipFx.CONFETTI, sig(SigPose.CHEESE), st(MonkeyState.DANCE), tags = "cheese billa"),
            line("Small body, big Guntur chilli energy 🌶️", ClipFx.STARS, sig(SigPose.HERO), st(MonkeyState.JUMP), tags = "chilli energy"),
            line("Billa is still planning. I'm already home 😎", ClipFx.SPARKLES, sig(SigPose.SKID), sig(SigPose.ARMS_FOLD), tags = "billa"),
            line("Running late? I'm running fast 💨", ClipFx.SWEAT, sig(SigPose.RUN), sig(SigPose.SKID), tags = "late run"),
            line("Life tip: always keep an emergency cheese 🧀", ClipFx.SPARKLES, sig(SigPose.CHEESE), sig(SigPose.HELLO), tags = "tip cheese"),
            line("Tiny feet, zero chill 🐭", ClipFx.NOTES, st(MonkeyState.DANCE), tags = "dance"),
        ),
        "gajju" to listOf(
            line("Big ears, bigger hugs 🐘💜", ClipFx.HEARTS, sig(SigPose.TRUMPET), sig(SigPose.KISS), tags = "hug love"),
            line("Flying is easy. Landing… still practising 🫣", ClipFx.SWEAT, sig(SigPose.FLAP), sig(SigPose.THUD), tags = "fly landing"),
            line("Trumpet alarm for your 6am meeting 🎺", ClipFx.NOTES, sig(SigPose.TRUMPET), st(MonkeyState.GIGGLE), tags = "alarm meeting"),
            line("I never forget. Especially your birthday cake 🎂", ClipFx.HEARTS, st(MonkeyState.THINKING), st(MonkeyState.GIGGLE), tags = "birthday cake"),
            line("Mid-air dance break, no reason needed 💃", ClipFx.NOTES, st(MonkeyState.DANCE), tags = "dance"),
            line("Too cute to be serious today 🐘", ClipFx.HEARTS, sig(SigPose.HELLO), st(MonkeyState.GIGGLE), tags = "cute"),
        ),
        "rocketgirl" to listOf(
            line("Rocket fuelled. Homework not done 🚀", ClipFx.SWEAT, sig(SigPose.HERO), st(MonkeyState.GIGGLE), tags = "homework"),
            line("Every day is Diwali if you're brave enough 🎆", ClipFx.CONFETTI, sig(SigPose.HELLO), sig(SigPose.KISS), tags = "diwali"),
            line("Traffic? Never heard of it 🚀💨", ClipFx.STARS, sig(SigPose.HERO), sig(SigPose.HELLO), tags = "traffic"),
            line("Lighting up the sky, not your family group ✨", ClipFx.SPARKLES, sig(SigPose.HELLO), sig(SigPose.KISS), tags = "sky group"),
            line("Landing was perfect. Please don't check the video 🙈", ClipFx.SWEAT, sig(SigPose.THUD), st(MonkeyState.GIGGLE), tags = "landing"),
            line("Sparkle mode: always on 🎇", ClipFx.SPARKLES, st(MonkeyState.DANCE), tags = "dance sparkle"),
        ),
        "hollowman" to listOf(
            line("Invisible at work, visible on the dance floor 🕺", ClipFx.NOTES, st(MonkeyState.DANCE), tags = "dance work"),
            line("You can't see me, but you can see my moves 😎", ClipFx.NOTES, sig(SigPose.GLIDE), st(MonkeyState.DANCE), tags = "moves"),
            line("Glided right out of my responsibilities ✨", ClipFx.STARS, sig(SigPose.GLIDE), sig(SigPose.BOW), tags = "glide"),
            line("Hat on, worries off 🎩", ClipFx.SPARKLES, sig(SigPose.BOW), sig(SigPose.HELLO), tags = "hat"),
            line("Zero body, all rhythm 🎶", ClipFx.NOTES, st(MonkeyState.DANCE), tags = "rhythm music"),
            line("Hat tip to everyone surviving Monday 🎩", ClipFx.STARS, sig(SigPose.BOW), tags = "monday"),
        ),
        "surfer" to listOf(
            line("Catching waves, not feelings 🌊", ClipFx.BUBBLES, sig(SigPose.SHAKA), st(MonkeyState.DANCE), tags = "waves"),
            line("Wiped out. Still looked cool doing it 🏄‍♀️", ClipFx.SWEAT, sig(SigPose.THUD), sig(SigPose.SHAKA), tags = "wipeout"),
            line("Salt in my hair, peace in my mind 🐚", ClipFx.SPARKLES, sig(SigPose.HELLO), sig(SigPose.SHAKA), tags = "peace"),
            line("Out of office: gone surfing 🏄‍♀️", ClipFx.STARS, sig(SigPose.HELLO), sig(SigPose.SHAKA), tags = "office leave"),
            line("Weekend loading… 99% 🌴", ClipFx.NOTES, st(MonkeyState.DANCE), tags = "weekend"),
            line("Hair is messy, mood is sunny ☀️", ClipFx.SPARKLES, st(MonkeyState.GIGGLE), sig(SigPose.SHAKA), tags = "hair"),
        ),
        "skater" to listOf(
            line("Fell 12 times. Landed once. Posting the once 🛹", ClipFx.STARS, sig(SigPose.SKATE), sig(SigPose.THUD), st(MonkeyState.GIGGLE), tags = "fell"),
            line("Kickflips over problems 🛹✨", ClipFx.SPARKLES, sig(SigPose.SKATE), sig(SigPose.HERO), tags = "kickflip"),
            line("Knee pads: 2. Bruises: also 2 😅", ClipFx.SWEAT, st(MonkeyState.GIGGLE), sig(SigPose.SHAKA), tags = "bruises"),
            line("Rolling into the weekend like 🛹", ClipFx.NOTES, sig(SigPose.SKATE), sig(SigPose.SHAKA), tags = "weekend"),
            line("Curls messy, tricks clean 😎", ClipFx.SPARKLES, sig(SigPose.HELLO), sig(SigPose.ARMS_FOLD), tags = "curls"),
            line("Gravity tried. I said no 🛹", ClipFx.STARS, st(MonkeyState.JUMP), sig(SigPose.HERO), tags = "gravity"),
        ),
        "mermaid" to listOf(
            line("Swimming through Monday like it's a pool party 🧜‍♀️", ClipFx.BUBBLES, st(MonkeyState.DANCE), tags = "monday party"),
            line("Mermaid mode: ignore messages, blow bubbles 🫧", ClipFx.BUBBLES, st(MonkeyState.GIGGLE), sig(SigPose.KISS), tags = "bubbles"),
            line("My hair took 3 hours. The sea undid it in 3 seconds 🌊", ClipFx.SWEAT, st(MonkeyState.SAD), st(MonkeyState.GIGGLE), tags = "hair"),
            line("Fins up if you love the weekend 🐚", ClipFx.HEARTS, sig(SigPose.HELLO), sig(SigPose.KISS), tags = "weekend"),
            line("Just keep swimming… to the fridge 🍦", ClipFx.BUBBLES, sig(SigPose.RISE), st(MonkeyState.GIGGLE), tags = "fridge food"),
            line("Sea you later 👋🧜‍♀️", ClipFx.HEARTS, sig(SigPose.HELLO), sig(SigPose.KISS), tags = "bye"),
        ),
        "parrot" to listOf(
            line("Good news only. Bills went to the neighbour 📬", ClipFx.STARS, sig(SigPose.HELLO), st(MonkeyState.GIGGLE), tags = "bills news"),
            line("Kee kee! You've got mail and a hug 💌", ClipFx.HEARTS, sig(SigPose.HELLO), sig(SigPose.KISS), tags = "mail hug"),
            line("Faster than email, louder than your group chat 🦜", ClipFx.NOTES, sig(SigPose.FLAP), st(MonkeyState.TALKING), tags = "email loud"),
            line("Satchel full of letters, head full of songs 🎶", ClipFx.NOTES, st(MonkeyState.DANCE), tags = "songs music"),
            line("Signed, sealed, delivered. Now give me guava 🍈", ClipFx.SPARKLES, sig(SigPose.SALUTE), st(MonkeyState.GIGGLE), tags = "guava"),
            line("Rain or sun, Parry never misses a post 🌦️", ClipFx.STARS, sig(SigPose.SALUTE), tags = "post"),
        ),
        "dragon" to listOf(
            line("Tried to blow out a candle. Toasted the cake 🎂🔥", ClipFx.SMOKE, sig(SigPose.SNEEZE), st(MonkeyState.SAD), tags = "cake birthday"),
            line("Small dragon, warm hugs (mind the smoke) 🐉", ClipFx.HEARTS, sig(SigPose.KISS), sig(SigPose.HELLO), tags = "hug love"),
            line("Breakfast? Toasted by me 🔥🍞", ClipFx.SPARKLES, sig(SigPose.HERO), st(MonkeyState.GIGGLE), tags = "breakfast food"),
            line("Achoo! Sorry about your curtains 🔥", ClipFx.SMOKE, sig(SigPose.SNEEZE), st(MonkeyState.GIGGLE), tags = "sneeze"),
            line("Flying lessons: going great, mostly 🐉", ClipFx.SWEAT, sig(SigPose.FLAP), sig(SigPose.THUD), tags = "fly"),
            line("Golden belly, golden heart ✨", ClipFx.SPARKLES, sig(SigPose.HELLO), tags = "heart"),
        ),
        "ghost" to listOf(
            line("BOO! Didn't scare you? Okay, hug then 👻", ClipFx.HEARTS, st(MonkeyState.PLAYFUL), sig(SigPose.KISS), tags = "boo hug"),
            line("Spooky outside, softie inside 👻💕", ClipFx.HEARTS, sig(SigPose.HELLO), st(MonkeyState.GIGGLE), tags = "soft"),
            line("I float through walls, still can't skip Monday 👻", ClipFx.SWEAT, sig(SigPose.FLOAT), st(MonkeyState.SAD), tags = "monday"),
            line("Ghosting is rude. Haunting is love 👻", ClipFx.HEARTS, st(MonkeyState.GIGGLE), tags = "love"),
            line("Afraid of the dark? Me too 😳", ClipFx.SWEAT, sig(SigPose.LOOK_AROUND), st(MonkeyState.STARTLED), tags = "dark scared"),
            line("Sheet ironed, BOO practised, ready to party 🎉", ClipFx.CONFETTI, st(MonkeyState.DANCE), tags = "party"),
        ),
        "firefly" to listOf(
            line("Tiny light, big vibes ✨", ClipFx.SPARKLES, sig(SigPose.HELLO), tags = "vibes"),
            line("Your night-light, free of charge 🌙", ClipFx.SPARKLES, sig(SigPose.KISS), tags = "night"),
            line("Glowing brighter than your screen at 2am 💡", ClipFx.SPARKLES, st(MonkeyState.GIGGLE), tags = "screen"),
            line("Little but lit ✨", ClipFx.SPARKLES, st(MonkeyState.DANCE), tags = "dance"),
            line("Turn off the lights. I've got this 🌟", ClipFx.STARS, sig(SigPose.ARMS_FOLD), sig(SigPose.HELLO), tags = "lights"),
            line("Sweet dreams from the smallest lamp in town 💛", ClipFx.ZZZ, sig(SigPose.KISS), sig(SigPose.CURL_SLEEP, 1.3f), tags = "sleep goodnight"),
        ),
        "rangoli" to listOf(
            line("Drew a kolam. The cat walked through it. Abstract art now 🎨", ClipFx.SWEAT, sig(SigPose.FOLD_HANDS), st(MonkeyState.GIGGLE), tags = "kolam cat"),
            line("Jasmine in my hair, colours on my hands 🌸", ClipFx.PETALS, sig(SigPose.HELLO), tags = "jasmine flowers"),
            line("Margazhi morning, kolam ready by 6 ☀️", ClipFx.SPARKLES, sig(SigPose.FOLD_HANDS), sig(SigPose.HELLO), tags = "morning margazhi"),
            line("Dots connected. Life? Still connecting 😅", ClipFx.QUESTION, st(MonkeyState.THINKING), st(MonkeyState.GIGGLE), tags = "dots life"),
            line("My kolam has more patterns than my sleep 🌀", ClipFx.ZZZ, sig(SigPose.YAWN), st(MonkeyState.GIGGLE), tags = "sleep"),
            line("Festival mode: on 🪔", ClipFx.CONFETTI, st(MonkeyState.DANCE), tags = "festival dance"),
        ),
        "genie" to listOf(
            line("Three wishes? I'm on the two-wish plan now 🧞", ClipFx.SPARKLES, sig(SigPose.ARMS_FOLD), st(MonkeyState.GIGGLE), tags = "wish"),
            line("Your wish is my… wait, let me finish my tea ☕", ClipFx.QUESTION, st(MonkeyState.THINKING), sig(SigPose.HELLO), tags = "tea"),
            line("Wish granted! Your Wi-Fi is strong now ✨", ClipFx.SPARKLES, sig(SigPose.ARMS_FOLD), sig(SigPose.HERO), tags = "wifi"),
            line("Out of the lamp, into the weekend 🪔", ClipFx.NOTES, st(MonkeyState.DANCE), tags = "weekend dance"),
            line("Moustache curled, magic ready 🧞‍♂️", ClipFx.STARS, sig(SigPose.ARMS_FOLD), sig(SigPose.HELLO), tags = "magic"),
            line("No refunds on wishes, okay? 😄", ClipFx.SPARKLES, st(MonkeyState.GIGGLE), sig(SigPose.ARMS_FOLD), tags = "refund"),
        ),
        "robot" to listOf(
            line("Scanning… you are 100% awesome 🤖", ClipFx.SPARKLES, sig(SigPose.BOOT), sig(SigPose.HELLO), tags = "scan awesome"),
            line("Error 404: motivation not found 🤖", ClipFx.QUESTION, sig(SigPose.SHUTDOWN), sig(SigPose.BOOT), tags = "error motivation"),
            line("Upgrade complete. Still can't dance 🕺", ClipFx.SWEAT, st(MonkeyState.DANCE), tags = "dance upgrade"),
            line("Beep boop. That means 'charge me please' 🔋", ClipFx.NOTES, st(MonkeyState.TALKING), sig(SigPose.HELLO), tags = "battery charge"),
            line("Running on 2% and pure confidence 💪", ClipFx.STARS, sig(SigPose.HERO), sig(SigPose.SHUTDOWN), tags = "confidence"),
            line("Rebooting… please hold my screws 🔩", ClipFx.STARS, sig(SigPose.SHUTDOWN), sig(SigPose.BOOT), tags = "reboot"),
        ),
        "skeleton" to listOf(
            line("No body to love me. Just kidding, I have you 💀💕", ClipFx.HEARTS, st(MonkeyState.GIGGLE), sig(SigPose.KISS), tags = "love"),
            line("Bones fell off again. Still dancing 💀🕺", ClipFx.NOTES, st(MonkeyState.DANCE), tags = "dance"),
            line("I'm not lazy, I'm bone tired 😴", ClipFx.ZZZ, sig(SigPose.YAWN), sig(SigPose.CURL_SLEEP, 1.3f), tags = "sleep tired"),
            line("Humerus, isn't it? 🦴", ClipFx.STARS, st(MonkeyState.GIGGLE), tags = "joke"),
            line("Calcium check: passed ✅", ClipFx.SPARKLES, sig(SigPose.HERO), sig(SigPose.HELLO), tags = "calcium"),
            line("Spine-chilling moves only 💀", ClipFx.NOTES, st(MonkeyState.DANCE), tags = "moves"),
        ),
        "natya" to listOf(
            line("Practised for 2 hours, ate for 3 💃🍛", ClipFx.HEARTS, sig(SigPose.VANAKKAM), st(MonkeyState.GIGGLE), tags = "food practice"),
            line("Ghungroo on, worries off 🔔", ClipFx.NOTES, st(MonkeyState.DANCE), tags = "dance bells"),
            line("Amma said one dance. I heard ten 💃", ClipFx.NOTES, st(MonkeyState.DANCE), sig(SigPose.NATYA_BOW), tags = "amma dance"),
            line("Grace in every step, chaos in my room 😅", ClipFx.SWEAT, sig(SigPose.NATYA_WALK), sig(SigPose.NATYA_BOW), tags = "room"),
            line("Guru vanakkam first, selfies later 🙏", ClipFx.SPARKLES, sig(SigPose.VANAKKAM), tags = "vanakkam guru"),
            line("My mudras say what my texts can't 🤌", ClipFx.HEARTS, sig(SigPose.FOLD_HANDS), st(MonkeyState.DANCE), tags = "mudra texts"),
        ),
        "alien" to listOf(
            line("Came to take over Earth. Stayed for the biryani 🛸🍛", ClipFx.HEARTS, sig(SigPose.HELLO), st(MonkeyState.GIGGLE), tags = "biryani food"),
            line("Three eyes, still can't find my keys 👽", ClipFx.QUESTION, sig(SigPose.LOOK_AROUND), tags = "keys"),
            line("Take me to your leader. Or your Wi-Fi password 📶", ClipFx.QUESTION, st(MonkeyState.TALKING), sig(SigPose.HELLO), tags = "wifi"),
            line("Earthlings are weird. I like you 👽💚", ClipFx.HEARTS, sig(SigPose.KISS), tags = "love"),
            line("Parked my UFO. Got a ticket 🛸😭", ClipFx.SWEAT, st(MonkeyState.SAD), st(MonkeyState.GIGGLE, 0.6f), tags = "ufo parking"),
            line("Disco lights on, galaxy vibes only 🪩", ClipFx.NOTES, st(MonkeyState.DANCE), tags = "disco dance"),
        ),
        "veera" to listOf(
            line("Kambu spinning, problems running away 💪", ClipFx.STARS, sig(SigPose.VEERA_SALUTE), sig(SigPose.HERO), tags = "kambu"),
            line("Relax, the only thing I hit is the snooze button 😴", ClipFx.ZZZ, st(MonkeyState.GIGGLE), sig(SigPose.YAWN), tags = "snooze"),
            line("Practice at 5am. Nap at 5:05 😴", ClipFx.ZZZ, sig(SigPose.VEERA_SALUTE), sig(SigPose.CURL_SLEEP, 1.3f), tags = "sleep practice"),
            line("Small girl, long stick, bigger heart 💛", ClipFx.HEARTS, sig(SigPose.HERO), sig(SigPose.KISS), tags = "heart"),
            line("Silambam salute to everyone who woke up today 🙏", ClipFx.SPARKLES, sig(SigPose.VEERA_SALUTE), tags = "salute"),
            line("Spun so fast I got dizzy. Worth it 🌀", ClipFx.STARS, st(MonkeyState.DANCE), sig(SigPose.THUD), tags = "dizzy spin"),
        ),
        "astro" to listOf(
            line("Zero gravity, zero worries 🚀", ClipFx.STARS, sig(SigPose.FLOAT), sig(SigPose.HELLO), tags = "gravity"),
            line("Floated to the fridge. Took 3 hours 🍫", ClipFx.SWEAT, sig(SigPose.FLOAT), st(MonkeyState.GIGGLE), tags = "fridge food"),
            line("Houston, I forgot my lunch box 🥪", ClipFx.QUESTION, st(MonkeyState.TALKING), st(MonkeyState.SAD), tags = "lunch"),
            line("My homework floated away. True story 🌌", ClipFx.QUESTION, sig(SigPose.LOOK_AROUND), st(MonkeyState.GIGGLE), tags = "homework"),
            line("One small step for me, one big nap for later 😴", ClipFx.ZZZ, sig(SigPose.HELLO), sig(SigPose.YAWN), tags = "sleep nap"),
            line("Space is cool, but Amma's dosa is cooler 🌕", ClipFx.HEARTS, sig(SigPose.FLOAT), sig(SigPose.KISS), tags = "dosa amma"),
        ),
        "tara" to listOf(
            line("Balancing life like a rope. Wobbly but winning 🎪", ClipFx.STARS, sig(SigPose.TARA_BOUNCE), sig(SigPose.HELLO), tags = "balance"),
            line("Shake the rope all you want, I'm not falling 😎", ClipFx.SPARKLES, sig(SigPose.TARA_BOUNCE), sig(SigPose.ARMS_FOLD), tags = "rope shake"),
            line("Great balance. Bank balance… loading 😅", ClipFx.SWEAT, st(MonkeyState.GIGGLE), sig(SigPose.TARA_BOUNCE), tags = "bank"),
            line("Hanging by a thread, like my Monday 🧵", ClipFx.SWEAT, sig(SigPose.TARA_BOUNCE), st(MonkeyState.SAD), tags = "monday"),
            line("Flip, wobble, ta-da 🤸‍♀️", ClipFx.CONFETTI, sig(SigPose.TARA_DROP), sig(SigPose.TARA_LAND), tags = "flip"),
            line("Circus life: no rest, all fun 🎪", ClipFx.NOTES, st(MonkeyState.DANCE), tags = "circus fun"),
        ),
        "professor" to listOf(
            line("One drop too many. Again 💥", ClipFx.SMOKE, sig(SigPose.PROF_FIZZ), st(MonkeyState.STARTLED), tags = "boom experiment"),
            line("The experiment failed. The hairstyle succeeded 🧪", ClipFx.SMOKE, sig(SigPose.PROF_GLASSES), st(MonkeyState.GIGGLE), tags = "hair"),
            line("Interesting… very interesting… no idea what happened 🤓", ClipFx.QUESTION, st(MonkeyState.THINKING), sig(SigPose.PROF_GLASSES), tags = "interesting"),
            line("Coffee is just chemistry I can drink ☕", ClipFx.SPARKLES, st(MonkeyState.TALKING), tags = "coffee"),
            line("Never trust an atom. They make up everything ⚛️", ClipFx.STARS, st(MonkeyState.TALKING), st(MonkeyState.GIGGLE), tags = "atom joke"),
            line("Eureka! Found my glasses. On my head 🤓", ClipFx.SPARKLES, sig(SigPose.PROF_GLASSES), sig(SigPose.HERO), tags = "eureka glasses"),
        ),
        "zoe" to listOf(
            line("Painted a heart. Mom says it's a tomato ❤️🍅", ClipFx.HEARTS, sig(SigPose.HELLO), st(MonkeyState.GIGGLE), tags = "heart paint"),
            line("Walls are boring. I'm not 🎨", ClipFx.CONFETTI, sig(SigPose.ARMS_FOLD), sig(SigPose.ZOE_WAIT), tags = "wall"),
            line("Spray, smile, repeat 🎨", ClipFx.CONFETTI, st(MonkeyState.DANCE), tags = "spray"),
            line("Art is my cardio 💪🎨", ClipFx.NOTES, st(MonkeyState.DANCE), tags = "art"),
            line("Wet paint. Yes, I touched it 🖐️", ClipFx.SWEAT, st(MonkeyState.GIGGLE), tags = "paint"),
            line("Making the world colourful, one wall at a time 🌈", ClipFx.CONFETTI, sig(SigPose.HELLO), sig(SigPose.KISS), tags = "colour"),
        ),
        // v10.127
        "paati" to listOf(
            line("Did you eat? No? Sit down. Now 🍛", ClipFx.HEARTS, sig(SigPose.HELLO), st(MonkeyState.TALKING), tags = "eat food"),
            line("I am not angry. But where is my slipper? 🩴", ClipFx.STARS, st(MonkeyState.ANGRY), st(MonkeyState.GIGGLE), tags = "slipper angry"),
            line("Looking for my glasses since morning 👓", ClipFx.QUESTION, st(MonkeyState.THINKING), sig(SigPose.LOOK_AROUND), tags = "glasses"),
            line("In my time, this was called dancing 💃", ClipFx.NOTES, st(MonkeyState.DANCE), tags = "dance"),
            line("Just resting my eyes. Zzz 😴", ClipFx.ZZZ, sig(SigPose.YAWN), sig(SigPose.CURL_SLEEP, 1.3f), tags = "sleep"),
            line("Call your grandma today ❤️", ClipFx.HEARTS, sig(SigPose.HELLO), sig(SigPose.KISS), tags = "call love"),
        ),
        "chameleon" to listOf(
            line("Now you see me. Now you… hello? 🫥", ClipFx.SPARKLES, sig(SigPose.LOOK_AROUND), st(MonkeyState.GIGGLE), tags = "hide see"),
            line("My mood today: all of them 🌈", ClipFx.CONFETTI, st(MonkeyState.DANCE), tags = "mood colour"),
            line("One eye on work, one eye on lunch 👀", ClipFx.QUESTION, st(MonkeyState.THINKING), tags = "work lunch eyes"),
            line("I didn't forget. I was blending in 😌", ClipFx.STARS, st(MonkeyState.TALKING), st(MonkeyState.GIGGLE), tags = "forget"),
            line("Disco skin: ON 🕺💡", ClipFx.NOTES, st(MonkeyState.DANCE), tags = "disco dance lights"),
            line("You bring out my best colours 💗", ClipFx.HEARTS, sig(SigPose.HELLO), sig(SigPose.KISS), tags = "love"),
        ),
        "hen" to listOf(
            line("I'd love to dance, but I'm sitting on something 🥚", ClipFx.NOTES, st(MonkeyState.DANCE), tags = "dance eggs"),
            line("Good morning! Yes, it was me. Every morning 🐔", ClipFx.SPARKLES, sig(SigPose.HELLO), st(MonkeyState.GIGGLE), tags = "morning"),
            line("Don't count them before they hatch. Three 🥚🥚🥚", ClipFx.STARS, st(MonkeyState.TALKING), st(MonkeyState.GIGGLE), tags = "count hatch"),
            line("You crack me up 🥚😂", ClipFx.HEARTS, st(MonkeyState.GIGGLE), tags = "funny crack"),
            line("Mama is resting. Do not disturb 😴", ClipFx.ZZZ, sig(SigPose.YAWN), tags = "sleep mama"),
            line("Sending warm hugs. I'm a professional 💛", ClipFx.HEARTS, sig(SigPose.HELLO), sig(SigPose.KISS), tags = "hug warm"),
        ),
        "frog" to listOf(
            line("Ribbit means hello. Also goodbye. Also snacks 🐸", ClipFx.HEARTS, sig(SigPose.HELLO), st(MonkeyState.GIGGLE), tags = "hello ribbit"),
            line("Rain on Monday? Best Monday ever ☔", ClipFx.NOTES, st(MonkeyState.DANCE), tags = "rain monday"),
            line("I looked before I leaped. Still hit the glass 🐸", ClipFx.STARS, st(MonkeyState.GIGGLE), tags = "jump"),
            line("There's a fly in my soup. Thank you! 🪰", ClipFx.SPARKLES, st(MonkeyState.TALKING), st(MonkeyState.GIGGLE), tags = "fly food"),
            line("Hop hop hooray! 🎉", ClipFx.CONFETTI, st(MonkeyState.DANCE), tags = "party"),
            line("Green is not a colour. It's a lifestyle 💚", ClipFx.STARS, sig(SigPose.HERO), sig(SigPose.KISS), tags = "green"),
        ),
        "panda" to listOf(
            line("Diet starts tomorrow. Today: bamboo 🎋", ClipFx.HEARTS, sig(SigPose.HELLO), st(MonkeyState.GIGGLE), tags = "diet food"),
            line("Five more minutes… please 😴", ClipFx.ZZZ, sig(SigPose.YAWN), sig(SigPose.CURL_SLEEP, 1.3f), tags = "sleep minutes"),
            line("Free hugs. One bamboo each 🤗", ClipFx.HEARTS, sig(SigPose.HELLO), sig(SigPose.KISS), tags = "hug"),
            line("Round is a shape. I'm in shape 🐼", ClipFx.STARS, st(MonkeyState.DANCE), tags = "round shape"),
            line("My cardio is walking to the fridge 🏃", ClipFx.SWEAT, st(MonkeyState.WALK), st(MonkeyState.GIGGLE), tags = "fridge gym"),
            line("Tummy wiggle time! 🎶", ClipFx.NOTES, st(MonkeyState.DANCE), tags = "dance tummy"),
        ),
        "auto" to listOf(
            line("Meter is not working. My smile is 😁🛺", ClipFx.SPARKLES, sig(SigPose.HELLO), st(MonkeyState.GIGGLE), tags = "meter"),
            line("I know a short cut. See you tomorrow 🛺💨", ClipFx.SWEAT, st(MonkeyState.WALK), st(MonkeyState.GIGGLE), tags = "shortcut short cut"),
            line("Five friends, one auto, zero space 🛺", ClipFx.STARS, st(MonkeyState.DANCE), tags = "friends"),
            line("Horn OK please! 📯", ClipFx.NOTES, st(MonkeyState.DANCE), st(MonkeyState.GIGGLE), tags = "horn honk"),
            line("Traffic is just a long tea break ☕", ClipFx.ZZZ, sig(SigPose.YAWN), tags = "traffic tea"),
            line("Free ride for my best friend ❤️🛺", ClipFx.HEARTS, sig(SigPose.HELLO), sig(SigPose.KISS), tags = "free ride"),
        ),
    )

    /** For a character made from a photo (or any body without a pool of its own). */
    val custom: List<ClipLine> = listOf(
        line("Main character energy, side character budget 😎", ClipFx.STARS, sig(SigPose.HERO), st(MonkeyState.GIGGLE), tags = "main"),
        line("Me pretending to work 💻😴", ClipFx.ZZZ, st(MonkeyState.TALKING), sig(SigPose.YAWN), tags = "work sleep"),
        line("Weekend plans: sleep, eat, repeat 😴", ClipFx.ZZZ, sig(SigPose.YAWN), sig(SigPose.CURL_SLEEP, 1.3f), tags = "weekend"),
        line("Ready for my close-up 🤳", ClipFx.SPARKLES, gag(Gag.SELFIE), tags = "selfie"),
        line("Mood: Friday on a Monday 💃", ClipFx.NOTES, st(MonkeyState.DANCE), tags = "dance monday"),
        line("Coffee first, adulting later ☕", ClipFx.SPARKLES, sig(SigPose.HELLO), st(MonkeyState.GIGGLE), tags = "coffee"),
    )

    fun pool(charId: String): List<ClipLine> = pools[charId] ?: custom

    private val recent = HashMap<String, ArrayDeque<Int>>()

    /**
     * A line for [charId]: one whose tags appear in [hint] if any (a chat "make a dance clip"), otherwise a random one
     * that hasn't played in the last few clips of this character.
     */
    @Synchronized fun pick(charId: String, hint: String? = null, rnd: Random = Random.Default): ClipLine {
        val pool = pool(charId)
        val h = hint.orEmpty().lowercase()
        val asked = if (h.isBlank()) emptyList() else pool.indices.filter { i -> pool[i].tags.any { Regex("\\b${Regex.escape(it)}\\b").containsMatchIn(h) } }
        val seen = recent.getOrPut(charId) { ArrayDeque() }
        val fresh = pool.indices.filter { it !in seen }.ifEmpty { pool.indices.toList() }
        val i = (asked.ifEmpty { fresh }).random(rnd)
        seen.addLast(i); while (seen.size > minOf(4, pool.size - 1)) seen.removeFirst()
        return pool[i]
    }
}
