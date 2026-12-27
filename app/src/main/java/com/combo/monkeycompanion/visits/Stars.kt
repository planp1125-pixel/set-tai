package com.combo.monkeycompanion.visits

import android.content.Context
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.CharacterRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate

/**
 * v10.117 stars, v10.120.4 the plan Manikandan approved: stars only go up, and every 10 stars give one pick that opens
 * any character's locked power, your choice. Every character starts with its first power open (play and send).
 * Stars come from:
 * - your first play with your character each day: 1 star;
 * - a friend watching a surprise you sent: 1 star, one per friend, at most [StarRules.WATCHED_DAILY_CAP] a day;
 * - you and a friend both sending something that day: 1 star per friend;
 * - each new Slingshot star you win on a level: 1 star, at most [StarRules.SLING_DAILY_CAP] a day.
 * Custom characters are never locked. All counts live in [StarRules] so they are easy to change.
 * v10.120.4 also: one locked power opens free every day, no stars needed ("Today's new power"), one per day with no
 * catching up on missed days; the order spreads across characters ([StarRules.dailyOrder]). Stars stay the faster way.
 */
internal object StarRules {
    const val SLING_DAILY_CAP = 3
    /** v10.120.4 a friend watching your surprise earns at most this many stars a day. */
    const val WATCHED_DAILY_CAP = 5
    /** v10.120.4 every [PICK_EVERY] stars give one pick: open any character's locked power. */
    const val PICK_EVERY = 10
    /** v10.119.3 how many times a character says "I know 3 more tricks!" after a power. */
    const val TRICKS_TIMES = 3
    /** v10.119.3 every [TEASE_EVERY]th double-tap plays a one-second peek of a locked power, at most [TEASE_MAX] per character. */
    const val TEASE_EVERY = 3
    const val TEASE_MAX = 5

    /** Picks earned by [total] stars, and the stars still needed for the next one. */
    fun picksEarned(total: Int) = total / PICK_EVERY
    fun starsToNextPick(total: Int) = PICK_EVERY - total % PICK_EVERY
    fun picksLeft(total: Int, used: Int) = (picksEarned(total) - used).coerceAtLeast(0)

    /** "4 more stars to your next power", or the pick that is waiting. */
    fun lockLine(total: Int, used: Int): String =
        if (picksLeft(total, used) > 0) "You have a pick ready: tap Unlock"
        else starsToNextPick(total).let { "$it more ${if (it == 1) "star" else "stars"} to your next power" }

    fun moreTricks(left: Int, total: Int, used: Int): String =
        "I know $left more ${if (left == 1) "trick" else "tricks"}! " +
            if (picksLeft(total, used) > 0) "🎁 You have a pick ready: open PopPal to unlock one."
            else starsToNextPick(total).let { "⭐ $it more ${if (it == 1) "star" else "stars"} to your next power." }

    /**
     * The free daily order: every character's second power first (character by character), then every third, and so on,
     * so the days spread across characters; hidden powers (Karuppasamy's thunder) last. [characters] = (id, powers, hidden).
     */
    fun dailyOrder(characters: List<Triple<String, List<String>, List<String>>>): List<String> {
        val most = characters.maxOfOrNull { it.second.size } ?: 0
        val main = (1 until most).flatMap { i -> characters.mapNotNull { (id, powers, _) -> powers.getOrNull(i)?.let { "$id:$it" } } }
        val hidden = characters.flatMap { (id, _, h) -> h.map { "$id:$it" } }
        return (main + hidden).distinct()
    }

    /** The next key to open today, or null when today's was already given or nothing is left. */
    fun dailyNext(order: List<String>, open: Set<String>, lastDay: String?, today: LocalDate): String? =
        if (lastDay == today.toString()) null else order.firstOrNull { it !in open }

    fun teaseNow(taps: Int, shown: Int): Boolean = shown < TEASE_MAX && taps > 0 && taps % TEASE_EVERY == 0

    /** The floating character's line when a power is unlocked: its own, or another character's. */
    fun learnedLine(name: String, title: String, mine: Boolean): String =
        if (mine) "🎉 I learned $title! Double-tap me to see it." else "🎉 $name learned $title! Find it in Play."

    data class Ledger(val total: Int = 0, val keys: Set<String> = emptySet())

    private fun award(l: Ledger, key: String): Pair<Ledger, Int> =
        if (key in l.keys) l to 0 else Ledger(l.total + 1, l.keys + key) to 1

    /** A friend watched a surprise you sent: one star per friend per day, at most [WATCHED_DAILY_CAP] a day. */
    fun friendWatched(l: Ledger, handle: String, day: LocalDate): Pair<Ledger, Int> =
        if (l.keys.count { it.startsWith("w:$day:") } >= WATCHED_DAILY_CAP) l to 0 else award(l, "w:$day:$handle")

    /** v10.120.4 you and a friend both sent each other something today: one star per friend per day. */
    fun friendDay(l: Ledger, handle: String, day: LocalDate): Pair<Ledger, Int> = award(l, "f:$day:$handle")

    /** Plain words for what earned a star, shown in the small "+1 ⭐" popup. */
    fun watchedReason(name: String?) = if (name.isNullOrBlank()) "A friend watched your surprise" else "$name watched your surprise"
    fun friendDayReason(name: String) = "You and $name both sent something today"
    const val PLAY_REASON = "Your first play today"
    fun slingReason(n: Int) = if (n == 1) "A new Slingshot star" else "$n new Slingshot stars"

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
}

/**
 * v10.120.4 "stars only": the fire streak with each friend is no longer shown (no 🔥 count, no "ends tonight", no streak
 * reminders); a day you and a friend both send something earns a star instead. One switch, so it is easy to bring back.
 */
internal object FireStreak {
    const val SHOWN = false
}

/** One "+N ⭐" moment: how many, what earned them, and whether a new pick just became ready. */
internal data class StarEarn(val amount: Int, val reason: String, val pickReady: Boolean = false, val id: Long = System.nanoTime())

internal object Stars {
    private const val PREFS = "settai_stars"
    /** Bumped whenever the total or the picks change, so screens can redraw. */
    val changed = MutableStateFlow(0)
    /** v10.119.3 told (character id, power id) when a power is unlocked, so the floating character can say it. */
    val unlockListeners = java.util.concurrent.CopyOnWriteArraySet<(String, String) -> Unit>()
    /** v10.120.4 the last stars earned, for the small "+1 ⭐" popup in the app; the floating character listens too. */
    val lastEarn = MutableStateFlow<StarEarn?>(null)
    val earnListeners = java.util.concurrent.CopyOnWriteArraySet<(StarEarn) -> Unit>()

    private fun p(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun builtIn(id: String) = CharacterRegistry.all.any { it.id == id }

    /** v10.120.4 the short "how stars work" card shows once on Home (and again when the star strip is tapped). */
    fun howSeen(c: Context) = p(c).getBoolean("how_seen", false)
    fun markHowSeen(c: Context) { p(c).edit().putBoolean("how_seen", true).apply(); changed.update { it + 1 } }

    /** A character's powers in their order: the first is open from day one. */
    fun powersOf(ch: Character): List<Superpower> = (VisitPowerShow.sendable(ch) + ch.hiddenPowers).distinctBy { it.id }

    fun total(c: Context): Int = p(c).getInt("total", 0)

    /** The powers you unlocked with picks, as "character:power". */
    fun picked(c: Context): Set<String> = p(c).getStringSet("picked", emptySet()).orEmpty()
    /** v10.120.4 the powers opened free, one a day. */
    fun daily(c: Context): Set<String> = p(c).getStringSet("daily", emptySet()).orEmpty()
    fun isDaily(c: Context, characterId: String, powerId: String) = "$characterId:$powerId" in daily(c)

    private val dailyOrder: List<String> by lazy {
        StarRules.dailyOrder(CharacterRegistry.all.filter { it.id != "chittu" }.map { ch ->
            val all = powersOf(ch)
            Triple(ch.id, all.filter { it !in ch.hiddenPowers }.map { it.id }, ch.hiddenPowers.map { it.id })
        })
    }

    /** v10.120.4 today's free power: opens the next one in the daily order once per day. Safe to call often. */
    @Synchronized fun dailyCheck(c: Context): Boolean {
        val today = LocalDate.now()
        val key = StarRules.dailyNext(dailyOrder, picked(c) + daily(c), p(c).getString("daily_day", null), today)
        if (key == null) { if (p(c).getString("daily_day", null) != today.toString()) p(c).edit().putString("daily_day", today.toString()).apply(); return false }
        val pending = (p(c).getString("pending", "").orEmpty().split(',').filter { it.isNotBlank() } + key).distinct()
        p(c).edit().putStringSet("daily", daily(c) + key).putString("daily_day", today.toString())
            .putString("pending", pending.joinToString(",")).apply()
        changed.update { it + 1 }
        unlockListeners.forEach { l -> runCatching { l(key.substringBefore(':'), key.substringAfter(':')) } }
        return true
    }
    fun picksLeft(c: Context): Int = StarRules.picksLeft(total(c), picked(c).size)
    fun starsToNextPick(c: Context): Int = StarRules.starsToNextPick(total(c))

    /** Called once from App: gates own-screen powers on real phones. */
    fun init(c: Context) {
        if (!p(c).contains("launch")) p(c).edit().putString("launch", CharacterRegistry.current.id).apply()
        // Unit tests drive every character's powers; the gate is for real phones only.
        if (android.os.Build.FINGERPRINT == "robolectric") return
        val app = c.applicationContext
        com.combo.monkeycompanion.brain.PowerPrefs.gate = { ch, pw -> powerOpen(app, ch, pw) }
        runCatching { dailyCheck(app) }
    }

    /** Can [pw] ever be locked? Custom characters, a character's first power and event-only powers never are. */
    fun lockable(ch: Character, pw: Superpower): Boolean {
        if (!builtIn(ch.id) || ch.id == "chittu") return false
        val all = powersOf(ch)
        val i = all.indexOfFirst { it.id == pw.id }
        return i > 0
    }

    /** May [pw] play on your screen and be sent to friends? [c] null (tests) = all open. */
    fun powerOpen(c: Context?, ch: Character, pw: Superpower): Boolean =
        !lockable(ch, pw) || c == null || "${ch.id}:${pw.id}".let { it in picked(c) || it in daily(c) }

    fun powerPlays(c: Context?, ch: Character, pw: Superpower) = powerOpen(c, ch, pw)
    fun powerSends(c: Context?, ch: Character, pw: Superpower) = powerOpen(c, ch, pw)

    /** "4 more stars to your next power" (or that a pick is ready), or null when it is open. */
    fun powerLockLine(c: Context?, ch: Character, pw: Superpower): String? =
        if (c == null || powerOpen(c, ch, pw)) null else StarRules.lockLine(total(c), picked(c).size)

    /** The free power every character starts with. */
    fun freePower(ch: Character): Superpower? = powersOf(ch).firstOrNull() ?: ch.powers.firstOrNull()

    /** (open, all) powers of [ch]. */
    fun openCount(c: Context?, ch: Character): Pair<Int, Int> {
        val all = powersOf(ch)
        return all.count { powerOpen(c, ch, it) } to all.size
    }

    /** The star total of your next pick when [ch] still has locked powers, else null. */
    fun nextGoal(c: Context?, ch: Character): Int? {
        if (c == null || powersOf(ch).all { powerOpen(c, ch, it) }) return null
        val t = total(c)
        return t + StarRules.starsToNextPick(t)
    }

    /** Every locked power you could pick now, character by character. */
    fun lockedPowers(c: Context): List<Pair<Character, Superpower>> =
        CharacterRegistry.all.filter { it.id != "chittu" }.flatMap { ch -> powersOf(ch).filter { !powerOpen(c, ch, it) }.map { ch to it } }

    /** Use one pick on [ch]'s [pw]. False when no pick is left or it is already open. */
    @Synchronized fun pick(c: Context, ch: Character, pw: Superpower): Boolean {
        if (powerOpen(c, ch, pw) || picksLeft(c) <= 0) return false
        val key = "${ch.id}:${pw.id}"
        val pending = (p(c).getString("pending", "").orEmpty().split(',').filter { it.isNotBlank() } + key).distinct()
        p(c).edit().putStringSet("picked", picked(c) + key).putString("pending", pending.joinToString(",")).apply()
        changed.update { it + 1 }
        unlockListeners.forEach { l -> runCatching { l(ch.id, pw.id) } }
        return true
    }

    fun pickKey(c: Context, key: String): Boolean {
        val ch = CharacterRegistry.byId(key.substringBefore(':')) ?: return false
        val pw = powersOf(ch).firstOrNull { it.id == key.substringAfter(':') } ?: return false
        return pick(c, ch, pw)
    }

    fun nameOf(id: String): String = CharacterRegistry.byId(id)?.name ?: id

    /** "Natya’s Rain dance". */
    fun powerName(characterId: String, powerId: String): String {
        val ch = CharacterRegistry.byId(characterId) ?: return powerId
        val title = (ch.powers + ch.hiddenPowers).firstOrNull { it.id == powerId }?.title ?: powerId
        return "${ch.name}’s $title"
    }

    private fun ledger(c: Context) = StarRules.Ledger(total(c), p(c).getStringSet("keys", emptySet()).orEmpty())

    @Synchronized private fun apply(c: Context, reason: String, change: (StarRules.Ledger) -> Pair<StarRules.Ledger, Int>): Int {
        val before = ledger(c)
        val (after0, got) = change(before)
        if (got <= 0) return 0
        val after = StarRules.pruned(after0, LocalDate.now())
        p(c).edit().putInt("total", after.total).putStringSet("keys", after.keys).apply()
        changed.update { it + 1 }
        val earn = StarEarn(got, reason, pickReady = StarRules.picksEarned(after.total) > StarRules.picksEarned(before.total))
        lastEarn.value = earn
        earnListeners.forEach { l -> runCatching { l(earn) } }
        return got
    }

    fun friendWatched(c: Context, handle: String, day: LocalDate = LocalDate.now(), name: String? = null) =
        apply(c, StarRules.watchedReason(name)) { StarRules.friendWatched(it, handle, day) }
    fun friendDay(c: Context, handle: String, name: String, day: LocalDate = LocalDate.now()) =
        apply(c, StarRules.friendDayReason(name)) { StarRules.friendDay(it, handle, day) }
    fun playDay(c: Context, day: LocalDate = LocalDate.now()): Int {
        if (android.os.Build.FINGERPRINT != "robolectric") runCatching { dailyCheck(c) }
        return apply(c, StarRules.PLAY_REASON) { StarRules.playDay(it, day) }
    }
    fun sling(c: Context, newStars: Int, day: LocalDate = LocalDate.now()) =
        if (newStars <= 0) 0 else apply(c, StarRules.slingReason(newStars.coerceAtMost(StarRules.SLING_DAILY_CAP))) { StarRules.sling(it, newStars, day) }

    /**
     * v10.119.3 the line after a power, the first [StarRules.TRICKS_TIMES] times per character, while it still has
     * locked powers: "I know 3 more tricks! ⭐ 4 more stars to your next power."
     */
    fun moreTricksLine(c: Context, ch: Character): String? {
        val (open, all) = openCount(c, ch)
        if (all - open <= 0) return null
        val key = "tricks:${ch.id}"
        val n = p(c).getInt(key, 0)
        if (n >= StarRules.TRICKS_TIMES) return null
        p(c).edit().putInt(key, n + 1).apply()
        return StarRules.moreTricks(all - open, total(c), picked(c).size)
    }

    /** v10.119.3 the locked power to give a one-second peek of on this double-tap, if it is a peek's turn. */
    fun teaserFor(c: Context, ch: Character, taps: Int): Superpower? {
        if (android.os.Build.FINGERPRINT == "robolectric") return null
        val key = "tease:${ch.id}"
        if (!StarRules.teaseNow(taps, p(c).getInt(key, 0))) return null
        val pw = powersOf(ch).firstOrNull { it !in ch.hiddenPowers && !powerOpen(c, ch, it) } ?: return null
        p(c).edit().putInt(key, p(c).getInt(key, 0) + 1).apply()
        return pw
    }

    /** The next power to celebrate ("Natya learned Rain dance!"), once: (character id, power id). */
    fun takeCelebration(c: Context): Pair<String, String>? {
        val list = p(c).getString("pending", "").orEmpty().split(',').filter { it.contains(':') }
        val first = list.firstOrNull() ?: run { p(c).edit().remove("pending").apply(); return null }
        p(c).edit().putString("pending", list.drop(1).joinToString(",")).apply()
        return first.substringBefore(':') to first.substringAfter(':')
    }
}
