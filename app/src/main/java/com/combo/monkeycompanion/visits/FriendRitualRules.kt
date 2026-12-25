package com.combo.monkeycompanion.visits

/**
 * v10.108 friend rituals, the pure rules (no Android, unit-tested):
 *  - Streak reminders: the server already counts a streak when both friends send a message each day (pair_days) and
 *    says when it would end (streak_ends_at, set while today isn't done yet). We remind once, in the evening, and
 *    celebrate 7 / 30 / 100 / 365 days.
 *  - Good-morning visit: set once per friend; each day at the chosen time this phone sends a 🌅 message (an ordinary
 *    text visit, so it also keeps the streak going). It waits for them and greets them when they next use the phone.
 */
internal object StreakRules {
    val MILESTONES = intArrayOf(7, 30, 100, 365)
    private const val HOUR = 3_600_000L

    data class Reminder(val handle: String, val name: String, val streak: Int, val endsAt: Long, val hoursLeft: Int)

    /**
     * A reminder for this friend now, or null. Only for streaks of 2+ days that end within 12 hours, once per ending
     * ([remindedFor] = the end time already reminded about), between 9 AM and 11 PM local time, and only in the
     * evening (6 PM on) unless it ends within 4 hours.
     */
    fun reminder(handle: String, name: String, streak: Int, endsAt: Long?, now: Long, localHour: Int, remindedFor: Long): Reminder? {
        if (streak < 2 || endsAt == null || endsAt <= now || remindedFor == endsAt) return null
        val left = endsAt - now
        if (left > 12 * HOUR) return null
        if (localHour !in 9..22) return null
        if (left > 4 * HOUR && localHour < 18) return null
        val hours = ((left + HOUR / 2) / HOUR).toInt().coerceAtLeast(1)
        return Reminder(handle, name, streak, endsAt, hours)
    }

    fun reminderText(r: Reminder): String =
        "Your ${r.streak}-day streak with ${r.name} ends in about ${r.hoursLeft} hour${if (r.hoursLeft == 1) "" else "s"}. " +
            "You both need a message today to keep it 🔥"

    /** The milestone reached now that hasn't been celebrated yet ([lastCelebrated] days), or null. */
    fun milestone(streak: Int, lastCelebrated: Int): Int? = MILESTONES.lastOrNull { streak >= it && it > lastCelebrated }

    /** What to remember as celebrated after seeing [streak]: a broken streak starts counting milestones again. */
    fun celebratedAfter(streak: Int, lastCelebrated: Int): Int =
        if (streak < lastCelebrated) (MILESTONES.lastOrNull { streak >= it } ?: 0) else maxOf(lastCelebrated, milestone(streak, lastCelebrated) ?: 0)

    fun milestoneText(name: String, days: Int): String = "🎉 $days-day streak with $name! Keep it going 🔥"
}

internal data class GoodMorningPlan(
    val handle: String, val name: String, val enabled: Boolean = true,
    /** Minutes after midnight, local time. */ val minutes: Int = GoodMorningRules.DEFAULT_MINUTES,
    /** Your own line; blank = your character picks one. */ val text: String = "",
    /** The local day key (yyyy-MM-dd) it was last sent on. */ val lastSentDay: String = "",
)

internal object GoodMorningRules {
    /** 6:00, 6:30, 7:00, 7:30, 8:00. */
    val TIMES = listOf(360, 390, 420, 450, 480)
    const val DEFAULT_MINUTES = 390
    /** Never sent more than 3 hours late (the phone was off): a "good morning" at lunch would be odd. */
    const val LATE_LIMIT = 180
    val AUTO = listOf(
        "🌅 Good morning! Have a lovely day ☀️",
        "🌅 Good morning! Rise and shine ✨",
        "🌅 Good morning! Sending you a big smile 😊",
        "🌅 Good morning! Breakfast first, then take on the day 🍳",
        "🌅 Good morning! Today is going to be a good one 🌈",
    )

    fun due(plan: GoodMorningPlan, today: String, minuteOfDay: Int): Boolean =
        plan.enabled && plan.lastSentDay != today && minuteOfDay >= plan.minutes && minuteOfDay < plan.minutes + LATE_LIMIT

    /** Minutes from now until the next plan's time (today if still ahead and not sent yet, else tomorrow); null = none on. */
    fun minutesUntilNext(plans: List<GoodMorningPlan>, today: String, minuteOfDay: Int): Int? =
        plans.filter { it.enabled }.minOfOrNull { p ->
            if (p.lastSentDay != today && p.minutes > minuteOfDay) p.minutes - minuteOfDay
            else if (due(p, today, minuteOfDay)) 0
            else p.minutes + 1440 - minuteOfDay
        }

    /** The message for [today]: their own line (with the sunrise), or one picked the same way all day (safe to retry). */
    fun message(plan: GoodMorningPlan, today: String): String {
        val own = plan.text.trim()
        if (own.isNotEmpty()) return (if (own.startsWith("🌅")) own else "🌅 $own").take(500)
        return AUTO[Math.floorMod((plan.handle + today).hashCode(), AUTO.size)]
    }

    /** The same message ID all day for this friend, so a retry never sends it twice. */
    fun nonce(handle: String, today: String): String = java.util.UUID.nameUUIDFromBytes("goodmorning-$handle-$today".toByteArray()).toString()

    fun timeLabel(minutes: Int): String {
        val h = minutes / 60; val m = minutes % 60
        val h12 = if (h % 12 == 0) 12 else h % 12
        return "%d:%02d %s".format(h12, m, if (h < 12) "AM" else "PM")
    }
}
