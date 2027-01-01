package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.Gag
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.Animations
import com.combo.monkeycompanion.rig.MonkeyRenderer
import com.combo.monkeycompanion.rig.Pose

/**
 * v4.1 swappable characters ("skins"). The shared brain, powers, chat, memory, routines, battery,
 * auto-rest, edge-hide, quit and wallpaper stay the same; a [Character] brings its own drawing,
 * pose adapter (how shared actions look on this body), locomotion, superpowers, personality
 * prompt, canned lines, name and an optional [wardrobe] of toggleable parts.
 *
 * All characters share the [com.combo.monkeycompanion.rig.MonkeyRig] biped skeleton (hips, two legs,
 * two-part arms, head); each draws its own body on it.
 */
enum class Locomotion { WALK, CLIMB, HANG, FLY, FLOAT }

/** Display names in one place so they can be renamed before any public release. */
object CharacterNames {
    const val MONKEY = "Pogo"
    const val SUPERBOY = "Zoom"
    const val ARMOUR = "Bolt"
    const val MASK = "Masko"
    const val BILLA = "Billa"
    const val CHITTU = "Chittu"
    const val GAJJU = "Gajju"
    const val ROCKETGIRL = "Skye"
    const val HOLLOWMAN = "Echo"
    const val SURFER = "Wavy"
    /** v10.16 the app's own little devil mascot; v10.39.2 renamed Tutty (the app's heart). */
    const val DEVIL = "Tutty"
    const val ANGEL = "Angel"
    const val SKATER = "Rollie"
    /** v10.55 the little mermaid (from "meen", fish in Tamil). */
    const val MERMAID = "Meenu"
    /** v10.98 the postman parrot (from "thapaal", post in Tamil). */
    const val PARROT = "Parry"   // v10.103 renamed from Thapaal
    /** v10.99 the baby dragon ("pori", a little spark). */
    const val DRAGON = "Puff"   // v10.104 renamed from Pori
    /** v10.100 the friendly ghost ("little ghost" in Tamil). */
    const val GHOST = "Pei Kutti"
    /** v10.100 the little firefly ("firefly" in Tamil). */
    const val FIREFLY = "Minmini"
    const val RANGOLI = "Rangu"
    const val GENIE = "Jinu"
    const val ROBOT = "Tinku-Bot"
    const val SKELETON = "Skully"
    /** v10.105 the little classical dancer girl ("natya" = dance). */
    const val DANCER = "Natya"
    /** v10.107 the clumsy 3-eyed alien in a mini UFO. */
    const val ALIEN = "Zorp"
    /** v10.109 the little silambam girl ("veera" = brave). */
    const val SILAMBAM = "Veera"
    /** v10.109 the zero-gravity kid astronaut. */
    const val ASTRONAUT = "Astro Appu"
    /** v10.110 the rope-walking girl who lives on a springy rope across the screen. */
    const val TIGHTROPE = "Tightrope Tara"
    /** v10.111 the village night watchman on his white horse, with a glowing lantern (an original guardian, not a deity). */
    const val NIGHT_GUARD = "Kaaval Veeran"
    /** v10.112 the old-school chemistry professor with his bubbling flask (his experiments go BOOM). */
    const val PROFESSOR = "Professor"
    /** v10.114 the spray-paint artist girl who paints on the screen like a wall. */
    const val SPRAY = "Zoe"
    /** v10.127 the loving, scolding grandma ("paati" = grandma in Tamil). */
    const val PAATI = "Paati"
    /** v10.127 the auto-rickshaw driver in his tiny yellow auto ("anna" = big brother). */
    const val AUTO = "Auto Anna"
    /** v10.127 the round, sleepy baby panda. */
    const val PANDA = "Bubbu"
    /** v10.127 the little rain frog (from "thavalai" = frog). */
    const val FROG = "Tavvu"
    /** v10.127 the little golden hen on her nest. */
    const val HEN = "Clucky"
    /** v10.129 the chameleon with box lights on his skin. */
    const val CAMO = "Camo"
}

/** One toggleable part. [options] = styles to pick from (first = default). */
class WardrobeItem(val id: String, val title: String, val defaultOn: Boolean = true, val options: List<String> = emptyList(), val note: String = "")

/** Which wardrobe parts are on for one character (and the chosen style of each). */
class Wear(val character: Character) {
    private val on = HashSet<String>()
    private val choice = HashMap<String, String>()
    init { reset() }

    fun reset() {
        on.clear(); choice.clear()
        for (i in character.wardrobe) { if (i.defaultOn) on.add(i.id); if (i.options.isNotEmpty()) choice[i.id] = i.options[0] }
    }
    fun has(id: String): Boolean = id in on && character.wardrobe.any { it.id == id }
    fun set(id: String, v: Boolean) { if (character.wardrobe.any { it.id == id }) { if (v) on.add(id) else on.remove(id) } }
    fun option(id: String): String = choice[id] ?: character.wardrobe.firstOrNull { it.id == id }?.options?.firstOrNull() ?: ""
    fun setOption(id: String, v: String) { if (character.wardrobe.firstOrNull { it.id == id }?.options?.contains(v) == true) choice[id] = v }
    val enabled: List<WardrobeItem> get() = character.wardrobe.filter { it.id in on }
    fun allOff() = on.clear()
    fun allOn() { character.wardrobe.forEach { on.add(it.id) } }

    /** "mask,cape,hat;hat=lungi" (stable, for preferences). */
    fun encode(): String = character.wardrobe.filter { it.id in on }.joinToString(",") { it.id } + ";" +
        choice.entries.sortedBy { it.key }.joinToString(",") { "${it.key}=${it.value}" }
    fun decode(s: String?) {
        if (s == null) return
        val (a, b) = (s.split(';', limit = 2) + "").let { it[0] to it[1] }
        on.clear(); a.split(',').map { it.trim() }.filter { id -> character.wardrobe.any { it.id == id } }.forEach { on.add(it) }
        b.split(',').mapNotNull { kv -> kv.split('=').takeIf { it.size == 2 } }.forEach { setOption(it[0].trim(), it[1].trim()) }
    }

    /** One line for the AI: what this body is wearing / carrying right now. */
    fun describe(): String = if (character.wardrobe.isEmpty()) "" else {
        val list = enabled.joinToString(", ") { i -> if (i.options.isNotEmpty()) "${i.title.lowercase()} (${option(i.id)})" else i.title.lowercase() }
        val off = character.wardrobe.filter { it.id !in on }.joinToString(", ") { it.title.lowercase() }
        "Wearing / carrying now: ${list.ifBlank { "nothing extra" }}." + if (off.isNotBlank()) " Switched OFF by your human (don't mention having these): $off." else ""
    }
}

/** A character's canned-line voice: replacement pools for some shared pools, plus word polish. */
interface LineVoice {
    /** Replacement for a shared [com.combo.monkeycompanion.speech.Lines] pool (by identity), or null. */
    fun pool(p: List<String>): List<String>?
    fun gag(g: Gag): List<String>? = null
    /** Final touch on any picked line (e.g. "monkey" -> "superhero"). */
    fun polish(s: String): String = s
}

/** Swaps given pools; polishes "monkey" into [noun]. */
open class SimpleVoice(private val noun: String, overrides: Map<List<String>, List<String>>, private val gags: Map<Gag, List<String>> = emptyMap()) : LineVoice {
    private val map = java.util.IdentityHashMap<List<String>, List<String>>().apply { putAll(overrides) }
    override fun pool(p: List<String>): List<String>? = map[p]
    override fun gag(g: Gag): List<String>? = gags[g]
    override fun polish(s: String): String = s
        .replace(Regex("\\bmonkeys\\b"), noun + "s").replace(Regex("\\bmonkey\\b"), noun)
        .replace(Regex("\\bMonkeys\\b"), noun.replaceFirstChar { it.uppercase() } + "s").replace(Regex("\\bMonkey\\b"), noun.replaceFirstChar { it.uppercase() })
        .replace(CharacterNames.MONKEY, CharacterRegistry.current.name)
}

abstract class Character(val id: String) {
    abstract val name: String
    /** What it is, in a word ("monkey", "superhero"). */
    abstract val noun: String
    /** One line for the picker. */
    abstract val tagline: String
    abstract val locomotion: Set<Locomotion>
    fun can(l: Locomotion) = l in locomotion
    /** Heavy footsteps (thud + small shake while walking). */
    open val heavy: Boolean get() = false
    /** True when this character hovers/flies using boot & palm jet flames (like Bolt / Ironboy mode). */
    open val usesHoverJets: Boolean get() = id == "armour"
    /** True when this character flies/glides with a hero cape and speed streaks (like Zoom mode). */
    open val usesCapeFlight: Boolean get() = id == "superboy"
    /** Falling speed multiplier (an umbrella floats down). */
    open fun fallGravity(w: Wear): Float = 1f
    /** Toggleable parts (Settings > Wardrobe). */
    open val wardrobe: List<WardrobeItem> = emptyList()
    abstract fun newRenderer(): MonkeyRenderer
    /** v4.5: the face that peeks out of the edge-hide tab (rest, peeks, binoculars). */
    open val peek: com.combo.monkeycompanion.rig.PeekFace get() = com.combo.monkeycompanion.rig.MonkeyPeek
    /** Shared superpowers this body uses (random picks + Settings). */
    abstract val powers: List<Superpower>
    /** v10.10: the power this body is known for: the first double-tap always plays it, and the picker favours it. */
    open val signaturePower: Superpower? get() = powers.firstOrNull()
    /** v10.113 rare or limited powers kept out of the menus, the AI and the random double-tap pick (Kaaval Veeran's thunder scene). */
    open val hiddenPowers: List<Superpower> get() = emptyList()
    /** v10.125 powers that are only sent to friends (never played on your own home screen), e.g. Billa & Chittu's cartoon show. */
    open val sendOnlyPowers: List<Superpower> get() = emptyList()
    /** v10.10: the one-time tip the first time this body is picked (with double-tap power on). */
    open val doubleTapTip: String get() = signaturePower?.let { "Double-tap me for my ${it.title}! ⚡ Tap 💬 to chat." } ?: "Double-tap me for a power! ⚡"
    open val voice: LineVoice? get() = null
    /** v10.32: how this body vanishes in a show script (shared stage-fx puff; Satan red smoke, Angel white-gold). */
    open val vanishStyle: com.combo.monkeycompanion.engine.stagefx.VanishStyle get() = com.combo.monkeycompanion.engine.stagefx.VanishStyle.POOF

    /** Pose for a shared state: the monkey animation library first, then this body's adapter. */
    fun fill(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        val sig = if (s == MonkeyState.POWER) c.sig else null
        if (sig != null && sig.source == null) {
            // v10.106 a signature intro / exit move of its own: this body's idle look, then the move on top
            Animations.fill(p, MonkeyState.IDLE, t, st, c)
            adapt(p, MonkeyState.IDLE, t, st, c, w)
            com.combo.monkeycompanion.rig.SignaturePoses.pose(p, this, sig.kind, c.sigK, t, c)
        } else {
            Animations.fill(p, s, t, st, c)
            adapt(p, s, t, st, c, w)
        }
        if (sig != null && c.sigFade < 0.999f) { p.fade *= c.sigFade; p.shadow *= c.sigFade }
    }
    /** Re-shape a shared pose for this body (float instead of walk, cape blanket, visor...). */
    protected open fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {}

    /**
     * A shared action on this body: the same action, a fallback (e.g. no skateboard -> walk), or null
     * when there's nothing sensible (the host then just reacts with a happy hop).
     */
    open fun mapAction(a: BodyAction, w: Wear): BodyAction? = when (a) {
        BodyAction.CLIMB -> if (can(Locomotion.CLIMB)) a else BodyAction.JUMP
        BodyAction.TAIL_HIDE -> if (id == "monkey") a else BodyAction.HIDE
        BodyAction.SKATE, BodyAction.CHICKEN, BodyAction.GADGET -> null
        else -> a
    }
    /** The gag that plays for [g] on this body (default: the same one). */
    open fun mapGag(g: Gag, w: Wear): Gag = if (g == Gag.TAIL_HIDE && id != "monkey") Gag.FAKE_SLEEP else g

    /** Who the AI is (identity paragraph). [screen] = where it lives. */
    abstract fun identity(screen: String): String
    /** What the body can do (tags), honest about this body and its wardrobe. */
    abstract fun body(w: Wear, compact: Boolean): String
}

object CharacterRegistry {
    val all: List<Character> by lazy { listOf(KuttiSatan, Angel, MonkeyCharacter, Superboy, ArmourAnna, MaskMan, Billa, Chittu, Gajju, RocketGirl, HollowMan, SurferGirl, SkaterGirl, Mermaid, Thapaal, Pori, PeiKutti, Minmini, Rangu, Jinu, TinkuBot, Skully, Natya, Zorp, Veera, Appu, Tara, KaavalVeeran, Professor, Zoe, Paati, AutoAnna, Bubbu, Tavvu, Clucky, Camo) }
    val allWithCustom: List<Character> get() = all + CustomCompanionRegistry.allCharacters()
    @Volatile var current: Character = MonkeyCharacter; private set   // engine fallback; the app picks AppSettings.characterId (v10.16: Tutty on new installs)
    private val wears = HashMap<String, Wear>()

    fun byId(id: String?): Character? {
        val norm = when (id?.lowercase()?.trim()) {
            "chottu", "mouse", "eli" -> "chittu"
            "cat" -> "billa"
            "pogo", "settai" -> "monkey"
            "zoom", "superboy", "super boy" -> "superboy"
            "bolt", "armour anna", "armor anna", "anna", "armour", "armor" -> "armour"
            "masko", "mask man", "maskman", "mask" -> "mask"
            "rocket", "skye", "rocket girl", "rocketgirl", "rocketboy", "rocket boy", "rocket_boy", "broomboy", "broom boy" -> "rocketgirl"
            "hollow", "echo", "hollow man", "hollowman", "invisible", "invisible man", "dancer" -> "hollowman"
            "devil", "satan", "tutty", "kuttisatan", "kutti", "little devil", "imp" -> "devil"
            "angel", "little angel", "devathai", "dhevathai", "fairy" -> "angel"
            "skater", "rollie", "skater girl", "skate", "skategirl", "skateboard girl" -> "skater"
            "surfer", "wavy", "surf", "surfing girl", "surfgirl", "surfer girl" -> "surfer"
            "mermaid", "meenu", "little mermaid", "kadal kanni", "jalakanya", "jal pari", "jalpari" -> "mermaid"
            "parrot", "parry", "thapaal", "thapal", "kili", "postman", "postman parrot" -> "parrot"
            "dragon", "puff", "pori", "baby dragon", "little dragon" -> "dragon"
            "ghost", "pei kutti", "peikutti", "pei", "peikkutti", "pei kutty", "little ghost", "friendly ghost", "boo", "bhoot" -> "ghost"
            "firefly", "minmini", "min mini", "minmini poochi", "little firefly", "glow bug", "glowbug", "jugnu" -> "firefly"
            "rangoli", "rangu", "rangoli girl", "kolam girl", "kolam" -> "rangoli"
            "genie", "jinu", "bootham", "boodham", "lamp genie", "genie bootham" -> "genie"
            "robot", "tinku", "tinku-bot", "tinku bot", "tinkubot", "bot" -> "robot"
            "skeleton", "skully", "skelly", "elumbu", "elumbu kutty", "bones" -> "skeleton"
            "natya", "nattiya", "natyam", "natya kutti", "dancer girl", "dance girl", "little dancer", "classical dancer", "bharatanatyam", "bharatanatyam girl", "nartaki" -> "natya"
            "alien", "zorp", "ufo", "saucer", "martian", "et", "space alien" -> "alien"
            "astro", "astro appu", "appu", "astronaut", "little astronaut", "kid astronaut", "spaceman", "space boy", "space kid", "cosmonaut" -> "astro"
            "tara", "tightrope tara", "tightrope", "tightrope girl", "rope girl", "rope walker", "kayiru", "kayiru tara", "acrobat girl" -> "tara"
            "kaaval", "kaaval veeran", "kavalveeran", "kavalkaran", "kaavalkaran", "watchman", "night watchman", "night guard", "guard", "vellai" -> "kaaval"
            "professor", "prof", "the professor", "chemistry professor", "chemist", "chemistry teacher", "science teacher" -> "professor"
            "paati", "patti", "pati", "grandma", "grandmother", "granny", "old lady", "aaya", "dadi", "nani", "ajji" -> "paati"
            "chameleon", "camo", "chamaeleon", "lizard", "colour lizard" -> "chameleon"
            "hen", "clucky", "chicken", "mother hen", "little hen", "chick" -> "hen"
            "frog", "tavvu", "thavalai", "tavalai", "rain frog", "little frog", "froggy" -> "frog"
            "panda", "bubbu", "baby panda", "little panda", "panda bear" -> "panda"
            "auto", "auto anna", "autoanna", "auto driver", "auto rickshaw", "rickshaw", "auto man", "tuk tuk", "tuktuk" -> "auto"
            "zoe", "spray girl", "spray artist", "spray paint girl", "graffiti girl", "street artist", "painter girl", "painter" -> "zoe"
            "veera", "veera kutti", "silambam", "silambam girl", "stick girl", "kambu", "kambu girl", "martial arts girl", "fighter girl" -> "veera"
            else -> id
        }
        return all.firstOrNull { it.id.equals(norm, ignoreCase = true) } ?: CustomCompanionRegistry.byId(norm)
    }
    @Synchronized fun wear(c: Character = current): Wear = wears.getOrPut(c.id) { Wear(c) }

    /** Switch the body (memory, settings, chat history all stay). */
    fun select(id: String?) {
        val before = current
        current = byId(id) ?: MonkeyCharacter
        com.combo.monkeycompanion.speech.Lines.voice = current.voice
        if (before.id != current.id) runCatching { onSelect?.invoke(current) }
    }
    /** v10.31: told when the body changes (the overlay service refreshes its notification / AOD icon). */
    @Volatile var onSelect: ((Character) -> Unit)? = null
}
