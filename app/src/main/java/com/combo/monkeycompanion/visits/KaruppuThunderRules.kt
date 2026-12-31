package com.combo.monkeycompanion.visits

import android.content.Context

/**
 * v10.113 Kaaval Veeran's rare thunder scene, where Karuppasamy rides past on a black horse. The user asked for it to be
 * very limited, out of respect: on a double-tap it comes rarely (about 1 in [CHANCE_IN] double-taps, and never twice
 * within [MIN_GAP_MS]), and it can be sent to a friend once a week. The test switch in Settings (Superpowers) plays it
 * on every double-tap and lifts the weekly limit, for trying it out.
 */
internal object KaruppuThunderRules {
    const val CHANCE_IN = 25
    const val MIN_GAP_MS = 6L * 60L * 60L * 1000L
    const val SEND_WAIT_MS = 7L * 24L * 60L * 60L * 1000L
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    /**
     * TESTING: the test switch starts ON, so every double-tap plays the scene and the weekly limit is off.
     * RELEASE: set this to false so it comes only now and then (and can be sent once a week).
     */
    const val TEST_DEFAULT = false   // v10.124: release setting (the test switch in Settings can still turn it on)

    private fun prefs(context: Context) = context.getSharedPreferences("settai_v3", Context.MODE_PRIVATE)

    fun testEveryTime(context: Context): Boolean = runCatching { prefs(context).getBoolean("karuppu_thunder_test", TEST_DEFAULT) }.getOrDefault(TEST_DEFAULT)
    fun setTestEveryTime(context: Context, on: Boolean) { runCatching { prefs(context).edit().putBoolean("karuppu_thunder_test", on).apply() } }

    /** Should this double-tap play the thunder scene? Marks it as played when it says yes. */
    fun rollOnDoubleTap(context: Context, roll: Int, now: Long = System.currentTimeMillis()): Boolean {
        if (testEveryTime(context)) return true
        val last = runCatching { prefs(context).getLong("karuppu_thunder_at", 0L) }.getOrDefault(0L)
        if (now - last < MIN_GAP_MS) return false
        if (roll % CHANCE_IN != 0) return false
        runCatching { prefs(context).edit().putLong("karuppu_thunder_at", now).apply() }
        return true
    }

    /** The earliest time it may be sent to a friend again (0 = now). */
    fun nextSendAt(context: Context): Long {
        if (testEveryTime(context)) return 0L
        val last = runCatching { prefs(context).getLong("karuppu_thunder_sent_at", 0L) }.getOrDefault(0L)
        return if (last > 0L) last + SEND_WAIT_MS else 0L
    }
    fun markSent(context: Context, now: Long = System.currentTimeMillis()) { runCatching { prefs(context).edit().putLong("karuppu_thunder_sent_at", now).apply() } }
    fun daysLeft(nextAt: Long, now: Long = System.currentTimeMillis()): Int = if (nextAt <= now) 0 else ((nextAt - now + DAY_MS - 1) / DAY_MS).toInt()
}
