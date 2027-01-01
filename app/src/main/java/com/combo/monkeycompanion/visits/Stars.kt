package com.combo.monkeycompanion.visits

import android.content.Context
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.CharacterRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate

/**
 * v10.117 stars, v10.120.4 the plan Manikandan approved: every day since install brings a gift of [StarRules.DAILY_GIFT]
 * stars, whether or not the app was opened (missed days pile up and are added on the next open). You spend
 * [StarRules.POWER_COST] stars to open any character's locked power, your choice; nothing opens by itself. Every
 * character starts with its first power open (play and send). More stars come from:
 * - your first play with your character each day: 1 star;
 * - a friend watching a surprise you sent: 1 star, one per friend, at most [StarRules.WATCHED_DAILY_CAP] a day;
 * - you and a friend both sending something that day: 1 star per friend;
 * - each new Slingshot star you win on a level: 1 star, at most [StarRules.SLING_DAILY_CAP] a day.
 * Custom characters are never locked. All counts live in [StarRules] so they are easy to change.
 * The gift uses the phone's clock; a server check would be needed to stop someone moving the clock forward.
 */
internal object StarRules {
    const val SLING_DAILY_CAP = 3
    /** v10.120.6 a Slingshot level gives at most its 3 stars, the first time each is won. */
    const val SLING_PER_LEVEL = 3
    /** v10.120.6 sharing PopPal, or sharing a video clip: this many stars, once a day each. */
    const val SHARE_STARS = 10
    /** v10.120.4 a friend watching your surprise earns at most this many stars a day. */
    const val WATCHED_DAILY_CAP = 5
    /** v10.120.4 opening a locked power costs this many stars. */
    const val POWER_COST = 10
    const val PICK_EVERY = POWER_COST
    /** v10.120.4 the daily gift: worth one power, added for every day since install. */
    const val DAILY_GIFT = 10
    /** v10.120.8 the first gift counts the days since install, but at most this many (300 stars). */
    const val CATCH_UP_MAX_DAYS = 30
    /** v10.119.3 how many times a character says "I know 3 more tricks!" after a power. */
    const val TRICKS_TIMES = 3
    /** v10.119.3 every [TEASE_EVERY]th double-tap plays a one-second peek of a locked power, at most [TEASE_MAX] per character. */
    const val TEASE_EVERY = 3
    const val TEASE_MAX = 5

    /** The stars you can spend: all earned ([total]) minus [used] powers opened. */
    fun balance(total: Int, used: Int) = (total - used * POWER_COST).coerceAtLeast(0)
    /** How many powers the balance can open now, and the stars still needed for the next one. */
    fun picksLeft(total: Int, used: Int) = balance(total, used) / POWER_COST
    fun starsToNextPick(total: Int, used: Int = 0) = POWER_COST - balance(total, used) % POWER_COST

    /** "Open it for 10 ⭐", or "4 more stars to open it". */
    fun lockLine(total: Int, used: Int): String =
        if (picksLeft(total, used) > 0) "Open it for $POWER_COST ⭐"
        else starsToNextPick(total, used).let { "$it more ${if (it == 1) "star" else "stars"} to open it" }

    /** v10.127 what your stars can do right now, in one line: on Home, Play and in the powers popup. */
    fun canOpenLine(total: Int, used: Int): String {
        val n = picksLeft(total, used)
        return if (n > 0) "Enough to open $n ${if (n == 1) "power" else "powers"}"
        else "${starsToNextPick(total, used)} more to open a power. +$DAILY_GIFT come every day"
    }

    fun moreTricks(left: Int, total: Int, used: Int): String =
        "I know $left more ${if (left == 1) "trick" else "tricks"}! " +
            if (picksLeft(total, used) > 0) "⭐ You have $POWER_COST stars: open PopPal to unlock one."
            else starsToNextPick(total, used).let { "⭐ $it more ${if (it == 1) "star" else "stars"} to open the next." }

    /** Days of gift owed: today on the first open, then every day since the last gift (none if the clock went back). */
    fun giftDays(lastDay: LocalDate?, today: LocalDate, installDay: LocalDate? = null): Int =
        if (lastDay == null) (java.time.temporal.ChronoUnit.DAYS.between(installDay ?: today, today).toInt() + 1).coerceIn(1, CATCH_UP_MAX_DAYS)
        else java.time.temporal.ChronoUnit.DAYS.between(lastDay, today).toInt().coerceAtLeast(0)

    fun giftReason(days: Int) = if (days == 1) "Your daily gift" else "Daily gifts for $days days"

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
    const val SHARE_APP_REASON = "You shared PopPal"
    const val SHARE_CLIP_REASON = "You shared a clip"

    /** You played with your character today: one star a day. */
    fun playDay(l: Ledger, day: LocalDate): Pair<Ledger, Int> = award(l, "h:$day")

    /**
     * v10.120.6 [newStars] level stars won for the first time on [level]: one star each, at most [SLING_PER_LEVEL] per
     * level (a level's stars count once, so replaying never earns again).
     */
    fun sling(l: Ledger, level: Int, newStars: Int): Pair<Ledger, Int> {
        var ledger = l
        var got = 0
        for (slot in 1..SLING_PER_LEVEL) {
            if (got >= newStars) break
            val (next, n) = award(ledger, "sl:$level:$slot")
            ledger = next; got += n
        }
        return ledger to got
    }

    /** v10.120.6 sharing PopPal or a video clip: [SHARE_STARS] stars, once a day each. */
    fun shared(l: Ledger, what: String, day: LocalDate): Pair<Ledger, Int> {
        val key = "x:$day:$what"
        return if (key in l.keys) l to 0 else Ledger(l.total + SHARE_STARS, l.keys + key) to SHARE_STARS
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
    /** The stars you can spend now. */
    fun balance(c: Context): Int =
        if (com.combo.monkeycompanion.DemoBuild.ON) com.combo.monkeycompanion.DemoBuild.STARS else StarRules.balance(total(c), picked(c).size)

    /** v10.120.4 the daily gift: [StarRules.DAILY_GIFT] stars for every day since the last gift. Safe to call often. */
    @Synchronized fun dailyCheck(c: Context, today: LocalDate = LocalDate.now(), installedAt: LocalDate? = null): Boolean {
        val last = p(c).getString("gift_day", null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        // v10.120.7 the first gift counts every day since PopPal was installed, so people already using it don't start behind
        // v10.120.8 the 30-day cap only touches this one-time first gift: stars already earned or spent, opened powers,
        // and the 10-a-day gift with missed days piling up after it never change
        val installed = installedAt ?: runCatching {
            val t = c.packageManager.getPackageInfo(c.packageName, 0).firstInstallTime
            java.time.Instant.ofEpochMilli(t).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        }.getOrNull()?.takeIf { it.year >= 2025 && !it.isAfter(today) }   // no install time (tests) or a strange one = start today
        val days = StarRules.giftDays(last, today, installed)
        if (days <= 0) return false
        p(c).edit().putString("gift_day", today.toString()).putInt("gift_amount", days * StarRules.DAILY_GIFT).apply()
        apply(c, StarRules.giftReason(days)) { l -> StarRules.Ledger(l.total + days * StarRules.DAILY_GIFT, l.keys) to days * StarRules.DAILY_GIFT }
        return true
    }
    /** v10.127 today's gift, for the small card on Home: how many stars came today, or null once it was closed. */
    fun giftCard(c: Context, today: LocalDate = LocalDate.now()): Int? =
        p(c).getInt("gift_amount", 0).takeIf { it > 0 && p(c).getString("gift_day", null) == today.toString() && p(c).getString("gift_seen", null) != today.toString() }
    fun closeGiftCard(c: Context, today: LocalDate = LocalDate.now()) { p(c).edit().putString("gift_seen", today.toString()).apply(); changed.update { it + 1 } }
    fun canOpenLine(c: Context): String = StarRules.canOpenLine(total(c), picked(c).size)
    fun picksLeft(c: Context): Int = StarRules.picksLeft(total(c), picked(c).size)
    fun starsToNextPick(c: Context): Int = StarRules.starsToNextPick(total(c), picked(c).size)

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
        com.combo.monkeycompanion.DemoBuild.ON || !lockable(ch, pw) || c == null || "${ch.id}:${pw.id}" in picked(c)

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
        val b = balance(c)
        return b + starsToNextPick(c)
    }

    /** Every locked power you could pick now, character by character. */
    fun lockedPowers(c: Context): List<Pair<Character, Superpower>> =
        CharacterRegistry.all.filter { it.id != "chittu" }.flatMap { ch -> powersOf(ch).filter { !powerOpen(c, ch, it) }.map { ch to it } }

    /** Spend [StarRules.POWER_COST] stars on [ch]'s [pw]. False when the balance is short or it is already open. */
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

    /** v10.127 open [key] from a screen that shows its own "Opened!" message, so the separate celebration stays away. */
    @Synchronized fun openHere(c: Context, key: String): Boolean {
        if (!pickKey(c, key)) return false
        val left = p(c).getString("pending", "").orEmpty().split(',').filter { it.contains(':') && it != key }
        p(c).edit().putString("pending", left.joinToString(",")).apply()
        return true
    }

    fun nameOf(id: String): String = CharacterRegistry.byId(id)?.name ?: id

    /** "Natya’s Rain dance". */
    fun powerName(characterId: String, powerId: String): String {
        val ch = CharacterRegistry.byId(characterId) ?: return powerId
        val title = (ch.powers + ch.hiddenPowers + ch.sendOnlyPowers).firstOrNull { it.id == powerId }?.title ?: powerId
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
        val used = picked(c).size
        val earn = StarEarn(got, reason, pickReady = StarRules.picksLeft(after.total, used) > StarRules.picksLeft(before.total, used))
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
    fun sling(c: Context, level: Int, newStars: Int) =
        if (newStars <= 0) 0 else apply(c, StarRules.slingReason(newStars.coerceAtMost(StarRules.SLING_PER_LEVEL))) { StarRules.sling(it, level, newStars) }
    fun sharedApp(c: Context, day: LocalDate = LocalDate.now()) = apply(c, StarRules.SHARE_APP_REASON) { StarRules.shared(it, "app", day) }
    fun sharedClip(c: Context, day: LocalDate = LocalDate.now()) = apply(c, StarRules.SHARE_CLIP_REASON) { StarRules.shared(it, "clip", day) }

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
