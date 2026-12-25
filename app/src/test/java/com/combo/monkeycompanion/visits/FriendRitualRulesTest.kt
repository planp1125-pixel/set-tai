package com.combo.monkeycompanion.visits

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v10.108 streak reminders / milestones and the daily good-morning visit (pure rules). */
class FriendRitualRulesTest {
    private val h = 3_600_000L

    @Test fun remindsOnceInTheEveningBeforeAStreakEnds() {
        val now = 1_000_000_000_000L
        val ends = now + 8 * h
        assertNull("not in the afternoon when it ends hours later", StreakRules.reminder("ravi", "Ravi", 12, ends, now, 15, 0))
        val r = StreakRules.reminder("ravi", "Ravi", 12, ends, now, 19, 0)
        assertNotNull("evening reminder", r); r!!
        assertEquals(8, r.hoursLeft)
        assertTrue(StreakRules.reminderText(r).startsWith("Your 12-day streak with Ravi ends in about 8 hours"))
        assertNull("only once per ending", StreakRules.reminder("ravi", "Ravi", 12, ends, now, 20, ends))
        assertNull("never at night", StreakRules.reminder("ravi", "Ravi", 12, now + 2 * h, now, 2, 0))
        assertNotNull("close to the end: any daytime hour", StreakRules.reminder("ravi", "Ravi", 12, now + 3 * h, now, 10, 0))
        assertNull("no streak worth saving yet", StreakRules.reminder("ravi", "Ravi", 1, ends, now, 19, 0))
        assertNull("today is already done", StreakRules.reminder("ravi", "Ravi", 12, 0L, now, 19, 0))
        assertNull("too far off", StreakRules.reminder("ravi", "Ravi", 12, now + 20 * h, now, 19, 0))
        assertEquals("1 hour", StreakRules.reminderText(StreakRules.reminder("a", "A", 3, now + 40 * 60_000L, now, 21, 0)!!).substringAfter("about ").substringBefore("."))
    }

    @Test fun celebratesEachMilestoneOnceAndStartsAgainAfterABreak() {
        assertEquals(7, StreakRules.milestone(7, 0))
        assertNull(StreakRules.milestone(8, 7))
        assertEquals(30, StreakRules.milestone(31, 7))
        assertEquals(7, StreakRules.celebratedAfter(7, 0))
        assertEquals(0, StreakRules.celebratedAfter(2, 30))       // broken: 7 can be celebrated again
        assertEquals(7, StreakRules.celebratedAfter(9, 30))
        assertNull(StreakRules.milestone(6, 0))
    }

    @Test fun goodMorningSendsOncePerDayAtItsTime() {
        val p = GoodMorningPlan("ravi", "Ravi", minutes = 390)
        assertFalse(GoodMorningRules.due(p, "2026-12-26", 380))
        assertTrue(GoodMorningRules.due(p, "2026-12-26", 391))
        assertFalse("already sent today", GoodMorningRules.due(p.copy(lastSentDay = "2026-12-26"), "2026-12-26", 400))
        assertFalse("too late (phone was off): skip today", GoodMorningRules.due(p, "2026-12-26", 390 + 200))
        assertFalse(GoodMorningRules.due(p.copy(enabled = false), "2026-12-26", 391))
        assertEquals(10, GoodMorningRules.minutesUntilNext(listOf(p), "2026-12-26", 380))
        assertEquals(0, GoodMorningRules.minutesUntilNext(listOf(p), "2026-12-26", 395))
        assertEquals(390 + 1440 - 600, GoodMorningRules.minutesUntilNext(listOf(p.copy(lastSentDay = "2026-12-26")), "2026-12-26", 600))
        assertNull(GoodMorningRules.minutesUntilNext(listOf(p.copy(enabled = false)), "2026-12-26", 380))
    }

    @Test fun goodMorningMessageAndIdAreStableForTheDay() {
        val p = GoodMorningPlan("ravi", "Ravi")
        val m = GoodMorningRules.message(p, "2026-12-26")
        assertTrue(m.startsWith("🌅 Good morning"))
        assertEquals(m, GoodMorningRules.message(p, "2026-12-26"))
        assertEquals("🌅 Hi Ravi, have a great day", GoodMorningRules.message(p.copy(text = "Hi Ravi, have a great day"), "2026-12-26"))
        assertEquals(GoodMorningRules.nonce("ravi", "2026-12-26"), GoodMorningRules.nonce("ravi", "2026-12-26"))
        assertTrue(GoodMorningRules.nonce("ravi", "2026-12-26") != GoodMorningRules.nonce("ravi", "2026-12-27"))
        assertTrue(Regex("^[a-f0-9-]{36}$").matches(GoodMorningRules.nonce("ravi", "2026-12-26")))   // the server's message-ID rule
        assertEquals("6:30 AM", GoodMorningRules.timeLabel(390))
    }
}
