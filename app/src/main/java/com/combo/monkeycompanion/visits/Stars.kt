package com.combo.monkeycompanion.visits

import android.content.Context
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.CharacterRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate

/**
 * v10.117 stars (guest powers plan, step 3), v10.119.2: stars are the only new counter, and they unlock powers one by
 * one. Every character starts with one power open (play it on your screen and send it to friends from day one); each
 * of its other powers opens at its own star count. Stars come from:
 * - a friend watching a surprise you sent: 1 star, at most one per friend per day;
 * - the first time you play with your character each day: 1 star;
 * - each new Slingshot star you win on a level: 1 star, at most [SLING_DAILY_CAP] a day.
 * The total only goes up. The character you used when stars first came stays fully open for you; custom characters are
 * never locked. Kaaval Veeran's thunder scene with Karuppasamy is the last power to open.
 * The order and the counts are placeholders for Manikandan to tune.
 */
internal object StarRules {
    const val SLING_DAILY_CAP = 3
    const val FIRST_GOAL = 5
    const val STEP = 3
    /** v10.119.3 how many times a character says "I know 3 more tricks!" after a power. */
    const val TRICKS_TIMES = 3
    /** v10.119.3 every [TEASE_EVERY]th double-tap plays a one-second peek of a locked power, at most [TEASE_MAX] per character. */
    const val TEASE_EVERY = 3
    const val TEASE_MAX = 5

    fun moreTricks(left: Int, goal: Int): String =
        "I know $left more ${if (left == 1) "trick" else "tricks"}! ⭐ Earn $goal stars for the next one."

    fun teaseNow(taps: Int, shown: Int): Boolean = shown < TEASE_MAX && taps > 0 && taps % TEASE_EVERY == 0

    /** The floating character's line when stars open a power: its own, or another character's. */
    fun learnedLine(name: String, title: String, mine: Boolean): String =
        if (mine) "🎉 I learned $title! Double-tap me to see it." else "🎉 $name learned $title! Find it in Play."

    /** One power that opens with stars. */
    data class Step(val characterId: String, val powerId: String, val goal: Int) {
        val key get() = "$characterId:$powerId"
    }

    /**
     * The fixed order: character by character, each one's powers after its first, rising by [STEP]; hidden powers
     * (Karuppasamy's thunder) at the very end. [characters] = (id, power ids in order, hidden power ids).
     */
    fun ladder(characters: List<Triple<String, List<String>, List<String>>>): List<Step> {
        val main = characters.flatMap { (id, powers, _) -> powers.drop(1).map { id to it } }
        val hidden = characters.flatMap { (id, _, h) -> h.map { id to it } }
        return (main + hidden).mapIndexed { i, (c, p) -> Step(c, p, FIRST_GOAL + STEP * i) }
    }

    data class Ledger(val total: Int = 0, val keys: Set<String> = emptySet())

    private fun award(l: Ledger, key: String): Pair<Ledger, Int> =
        if (key in l.keys) l to 0 else Ledger(l.total + 1, l.keys + key) to 1

    /** A friend watched a surprise you sent: one star per friend per day. */
    fun friendWatched(l: Ledger, handle: String, day: LocalDate): Pair<Ledger, Int> = award(l, "w:$day:$handle")

    /** You played with your character today: one star a day. */
    fun playDay(l: Ledger, day: LocalDate): Pair<Ledger, Int> = award(l, "h:$day")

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

    /** The powers opened when the total went from [before] to [after]. */
    fun crossed(ladder: List<Step>, before: Int, after: Int): List<Step> = ladder.filter { it.goal in (before + 1)..after }
}

internal object Stars {
    private const val PREFS = "settai_stars"
    /** Bumped whenever the total changes, so screens can redraw. */
    val changed = MutableStateFlow(0)
    /** v10.119.3 told (character id, power id) when stars open a power, so the floating character can say it. */
    val unlockListeners = java.util.concurrent.CopyOnWriteArraySet<(String, String) -> Unit>()

    private fun p(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun builtIn(id: String) = CharacterRegistry.all.any { it.id == id }

    /** A character's powers in their opening order: the first is open from day one. */
    fun powersOf(ch: Character): List<Superpower> = (VisitPowerShow.sendable(ch) + ch.hiddenPowers).distinctBy { it.id }

    val ladder: List<StarRules.Step> by lazy {
        StarRules.ladder(CharacterRegistry.all.filter { it.id != "chittu" }.map { ch ->
            Triple(ch.id, VisitPowerShow.sendable(ch).map { it.id }, ch.hiddenPowers.map { it.id })
        })
    }

    fun total(c: Context): Int = p(c).getInt("total", 0)

    /** Called once from App: remembers the character you use when stars first come, and gates own-screen powers. */
    fun init(c: Context) {
        if (!p(c).contains("launch")) p(c).edit().putString("launch", CharacterRegistry.current.id).apply()
        // Unit tests drive every character's powers; the gate is for real phones only.
        if (android.os.Build.FINGERPRINT == "robolectric") return
        val app = c.applicationContext
        com.combo.monkeycompanion.brain.PowerPrefs.gate = { ch, pw -> powerOpen(app, ch, pw) }
    }

    fun launchCharacter(c: Context): String? = p(c).getString("launch", null)

    /** The stars [pw] of [ch] needs, or null when it is open anyway (a first power, the launch character, a custom one). */
    fun powerGoal(c: Context?, ch: Character, pw: Superpower): Int? {
        if (!builtIn(ch.id)) return null
        if (c != null && ch.id == launchCharacter(c)) return null
        return ladder.firstOrNull { it.characterId == ch.id && it.powerId == pw.id }?.goal
    }

    /** May [pw] play on your screen and be sent to friends? (Event-only powers outside the ladder always play.) */
    fun powerOpen(c: Context?, ch: Character, pw: Superpower): Boolean {
        val g = powerGoal(c, ch, pw) ?: return true
        return c == null || total(c) >= g
    }

    fun powerPlays(c: Context?, ch: Character, pw: Superpower) = powerOpen(c, ch, pw)
    fun powerSends(c: Context?, ch: Character, pw: Superpower) = powerOpen(c, ch, pw)

    /** "Earn 20 stars to unlock", or null when it is open. */
    fun powerLockLine(c: Context?, ch: Character, pw: Superpower): String? =
        powerGoal(c, ch, pw)?.takeIf { !powerOpen(c, ch, pw) }?.let { "Earn $it stars to unlock" }

    /** The free power every character starts with. */
    fun freePower(ch: Character): Superpower? = powersOf(ch).firstOrNull() ?: ch.powers.firstOrNull()

    /** (open, all) powers of [ch]. */
    fun openCount(c: Context?, ch: Character): Pair<Int, Int> {
        val all = powersOf(ch)
        return all.count { powerOpen(c, ch, it) } to all.size
    }

    /** The star count of [ch]'s next power to open, or null when all are open. */
    fun nextGoal(c: Context?, ch: Character): Int? = powersOf(ch).filterNot { powerOpen(c, ch, it) }.mapNotNull { powerGoal(c, ch, it) }.minOrNull()

    /** The next power still ahead on the ladder. */
    fun next(c: Context): StarRules.Step? = ladder.firstOrNull { step ->
        val ch = CharacterRegistry.byId(step.characterId) ?: return@firstOrNull false
        val pw = powersOf(ch).firstOrNull { it.id == step.powerId } ?: return@firstOrNull false
        !powerOpen(c, ch, pw)
    }

    fun nameOf(id: String): String = CharacterRegistry.byId(id)?.name ?: id

    /** "Natya’s Rain dance". */
    fun powerName(characterId: String, powerId: String): String {
        val ch = CharacterRegistry.byId(characterId) ?: return powerId
        val title = (ch.powers + ch.hiddenPowers).firstOrNull { it.id == powerId }?.title ?: powerId
        return "${ch.name}’s $title"
    }

    private fun ledger(c: Context) = StarRules.Ledger(total(c), p(c).getStringSet("keys", emptySet()).orEmpty())

    @Synchronized private fun apply(c: Context, change: (StarRules.Ledger) -> Pair<StarRules.Ledger, Int>): Int {
        val before = ledger(c)
        val (after0, got) = change(before)
        if (got <= 0) return 0
        val after = StarRules.pruned(after0, LocalDate.now())
        val launch = launchCharacter(c)
        val newly = StarRules.crossed(ladder, before.total, after.total).filter { it.characterId != launch }.map { it.key }
        val pending = (p(c).getString("pending", "").orEmpty().split(',').filter { it.isNotBlank() } + newly).distinct()
        p(c).edit().putInt("total", after.total).putStringSet("keys", after.keys).putString("pending", pending.joinToString(",")).apply()
        changed.update { it + 1 }
        newly.forEach { key -> unlockListeners.forEach { l -> runCatching { l(key.substringBefore(':'), key.substringAfter(':')) } } }
        return got
    }

    fun friendWatched(c: Context, handle: String, day: LocalDate = LocalDate.now()) = apply(c) { StarRules.friendWatched(it, handle, day) }
    fun playDay(c: Context, day: LocalDate = LocalDate.now()) = apply(c) { StarRules.playDay(it, day) }
    fun sling(c: Context, newStars: Int, day: LocalDate = LocalDate.now()) =
        if (newStars <= 0) 0 else apply(c) { StarRules.sling(it, newStars, day) }

    /**
     * v10.119.3 the line after a power, the first [StarRules.TRICKS_TIMES] times per character, while it still has
     * locked powers: "I know 3 more tricks! ⭐ Earn 8 stars for the next one."
     */
    fun moreTricksLine(c: Context, ch: Character): String? {
        val (open, all) = openCount(c, ch)
        val goal = nextGoal(c, ch) ?: return null
        if (all - open <= 0) return null
        val key = "tricks:${ch.id}"
        val n = p(c).getInt(key, 0)
        if (n >= StarRules.TRICKS_TIMES) return null
        p(c).edit().putInt(key, n + 1).apply()
        return StarRules.moreTricks(all - open, goal)
    }

    /** v10.119.3 the locked power to give a one-second peek of on this double-tap, if it is a peek's turn. */
    fun teaserFor(c: Context, ch: Character, taps: Int): Superpower? {
        if (android.os.Build.FINGERPRINT == "robolectric") return null
        val key = "tease:${ch.id}"
        if (!StarRules.teaseNow(taps, p(c).getInt(key, 0))) return null
        val pw = powersOf(ch).filter { it !in ch.hiddenPowers && !powerOpen(c, ch, it) }
            .minByOrNull { powerGoal(c, ch, it) ?: Int.MAX_VALUE } ?: return null
        p(c).edit().putInt(key, p(c).getInt(key, 0) + 1).apply()
        return pw
    }

    /** The next power to celebrate ("You unlocked Natya’s Rain dance!"), once: (character id, power id). */
    fun takeCelebration(c: Context): Pair<String, String>? {
        val list = p(c).getString("pending", "").orEmpty().split(',').filter { it.contains(':') }
        val first = list.firstOrNull() ?: run { p(c).edit().remove("pending").apply(); return null }
        p(c).edit().putString("pending", list.drop(1).joinToString(",")).apply()
        return first.substringBefore(':') to first.substringAfter(':')
    }
}
