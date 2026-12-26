package com.combo.monkeycompanion.visits

import android.content.Context
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.CharacterRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate

/**
 * v10.117 stars (guest powers plan, step 3). Every character is free as your companion; sending its powers to friends
 * needs it unlocked, with stars earned by:
 * - a friend watching a surprise you sent: 1 star, at most one per friend per day;
 * - keeping your heart streak (a day you played with your character): 1 star a day;
 * - each new Slingshot star you win on a level: 1 star, at most [SLING_DAILY_CAP] a day.
 * The total only goes up: missing a day never takes stars away or locks a character again. A starter set is open to
 * everyone, and the character you used when this build first ran stays unlocked for you. Custom characters are never
 * locked. A locked character plays one free power on your own phone; its other powers stay hidden until unlocked.
 * Kaaval Veeran's thunder scene with Karuppasamy is the last unlock.
 * The starter set, the order and the counts are placeholders for Manikandan to tune.
 */
internal object StarRules {
    const val SLING_DAILY_CAP = 3
    const val KARUPPU = "karuppu"
    /** Placeholder starter set, open to everyone from day one. */
    val STARTER = listOf("monkey", "superboy", "angel", "devil", "mermaid", "skater")
    const val FIRST_GOAL = 10
    const val STEP = 5
    const val KARUPPU_EXTRA = 10

    /** Every other built-in character with its goal (rising along a fixed order), then Karuppu last. */
    fun ladder(allIds: List<String>): List<Pair<String, Int>> {
        val rest = allIds.filter { it !in STARTER && it != "chittu" }
        val steps = rest.mapIndexed { i, id -> id to FIRST_GOAL + STEP * i }
        return steps + (KARUPPU to (steps.lastOrNull()?.second ?: FIRST_GOAL) + KARUPPU_EXTRA)
    }

    data class Ledger(val total: Int = 0, val keys: Set<String> = emptySet())

    private fun award(l: Ledger, key: String): Pair<Ledger, Int> =
        if (key in l.keys) l to 0 else Ledger(l.total + 1, l.keys + key) to 1

    /** A friend watched a surprise you sent: one star per friend per day. */
    fun friendWatched(l: Ledger, handle: String, day: LocalDate): Pair<Ledger, Int> = award(l, "w:$day:$handle")

    /** You kept your heart streak today: one star a day. */
    fun heartDay(l: Ledger, day: LocalDate): Pair<Ledger, Int> = award(l, "h:$day")

    /** [newStars] new Slingshot stars: one star each, at most [SLING_DAILY_CAP] a day. */
    fun sling(l: Ledger, newStars: Int, day: LocalDate): Pair<Ledger, Int> {
        var ledger = l
        var got = 0
        for (slot in 1..SLING_DAILY_CAP) {
            if (got >= newStars) break
            val (next, n) = award(ledger, "s:$day:$slot")
            ledger = next; got += n
        }
        return ledger to got
    }

    /** Keys older than a week are only for de-duplication, so they can go (the total stays). */
    fun pruned(l: Ledger, today: LocalDate): Ledger {
        val cutoff = today.minusDays(7)
        return l.copy(keys = l.keys.filterTo(mutableSetOf()) { key ->
            val day = key.split(':').getOrNull(1)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            day == null || !day.isBefore(cutoff)
        })
    }

    /** The goals passed when the total went from [before] to [after]. */
    fun crossed(ladder: List<Pair<String, Int>>, before: Int, after: Int): List<String> =
        ladder.filter { (_, goal) -> goal in (before + 1)..after }.map { it.first }
}

internal object Stars {
    private const val PREFS = "settai_stars"
    /** Bumped whenever the total changes, so screens can redraw. */
    val changed = MutableStateFlow(0)

    private fun p(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val builtIn: List<String> get() = CharacterRegistry.all.map { it.id }
    val ladder: List<Pair<String, Int>> get() = StarRules.ladder(builtIn)

    fun total(c: Context): Int = p(c).getInt("total", 0)

    /** Called once from App: remembers the character you use when this build first runs, and gates own-screen powers. */
    fun init(c: Context) {
        if (!p(c).contains("launch")) p(c).edit().putString("launch", CharacterRegistry.current.id).apply()
        // Unit tests drive every character's powers; the gate is for real phones only.
        if (android.os.Build.FINGERPRINT == "robolectric") return
        val app = c.applicationContext
        com.combo.monkeycompanion.brain.PowerPrefs.gate = { ch, pw -> powerPlays(app, ch, pw) }
    }

    fun launchCharacter(c: Context): String? = p(c).getString("launch", null)

    /** The stars needed for [id], or null when it is open (starter set, launch-day character, a custom one). */
    fun goal(c: Context?, id: String): Int? {
        if (id != StarRules.KARUPPU && id !in builtIn) return null
        if (id in StarRules.STARTER) return null
        if (c != null && id == launchCharacter(c)) return null
        return ladder.firstOrNull { it.first == id }?.second
    }

    fun unlocked(c: Context?, id: String): Boolean {
        val g = goal(c, id) ?: return true
        return c == null || total(c) >= g
    }

    /** "Earn 20 stars to unlock". */
    fun lockLine(c: Context?, id: String): String? = goal(c, id)?.takeIf { !unlocked(c, id) }?.let { "Earn $it stars to unlock" }

    /** The one power a locked character plays on your own phone (its first sendable one, for now). */
    fun freePower(ch: Character): Superpower? = VisitPowerShow.sendable(ch).firstOrNull() ?: ch.powers.firstOrNull()

    private fun isHidden(ch: Character, pw: Superpower) = ch.hiddenPowers.any { it.id == pw.id }

    /** May [pw] play on your own screen? Unlocked: all; locked: its free power only; Karuppu: only once unlocked. */
    fun powerPlays(c: Context?, ch: Character, pw: Superpower): Boolean {
        if (isHidden(ch, pw)) return unlocked(c, ch.id) && unlocked(c, StarRules.KARUPPU)
        return unlocked(c, ch.id) || pw.id == freePower(ch)?.id
    }

    /** May you send [pw] to friends? Only from an unlocked character (and Karuppu once he is unlocked). */
    fun powerSends(c: Context?, ch: Character, pw: Superpower): Boolean =
        unlocked(c, ch.id) && (!isHidden(ch, pw) || unlocked(c, StarRules.KARUPPU))

    /** The next goal still ahead: (id, goal). */
    fun next(c: Context): Pair<String, Int>? = ladder.firstOrNull { (id, _) -> !unlocked(c, id) }

    fun nameOf(id: String): String = if (id == StarRules.KARUPPU) "Karuppasamy" else CharacterRegistry.byId(id)?.name ?: id

    private fun ledger(c: Context) = StarRules.Ledger(total(c), p(c).getStringSet("keys", emptySet()).orEmpty())

    @Synchronized private fun apply(c: Context, change: (StarRules.Ledger) -> Pair<StarRules.Ledger, Int>): Int {
        val before = ledger(c)
        val (after0, got) = change(before)
        if (got <= 0) return 0
        val after = StarRules.pruned(after0, LocalDate.now())
        val newly = StarRules.crossed(ladder, before.total, after.total).filter { goal(c, it) != null }
        val pending = (p(c).getString("pending", "").orEmpty().split(',').filter { it.isNotBlank() } + newly).distinct()
        p(c).edit().putInt("total", after.total).putStringSet("keys", after.keys).putString("pending", pending.joinToString(",")).apply()
        changed.update { it + 1 }
        return got
    }

    fun friendWatched(c: Context, handle: String, day: LocalDate = LocalDate.now()) = apply(c) { StarRules.friendWatched(it, handle, day) }
    fun heartDay(c: Context, day: LocalDate = LocalDate.now()) = apply(c) { StarRules.heartDay(it, day) }
    fun sling(c: Context, newStars: Int, day: LocalDate = LocalDate.now()) =
        if (newStars <= 0) 0 else apply(c) { StarRules.sling(it, newStars, day) }

    /** The next character to celebrate ("You unlocked Natya!"), once. */
    fun takeCelebration(c: Context): String? {
        val list = p(c).getString("pending", "").orEmpty().split(',').filter { it.isNotBlank() }
        val first = list.firstOrNull() ?: return null
        p(c).edit().putString("pending", list.drop(1).joinToString(",")).apply()
        return first
    }
}
