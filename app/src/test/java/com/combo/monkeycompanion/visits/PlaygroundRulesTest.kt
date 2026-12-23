package com.combo.monkeycompanion.visits

import com.combo.monkeycompanion.brain.MonkeyState
import org.junit.Assert.*
import org.junit.Test

/** v10.57: status poses, chat reactions, streak warnings and what the bell counts. */
class PlaygroundRulesTest {
    private fun peer(handle: String, unread: Int = 0, at: Long = 0, streak: Int = 0, endsAt: Long? = null) =
        VisitPeer(VisitProfile(handle, "monkey"), unread, 42, previewAt = at, streak = streak, streakEndsAt = endsAt)

    @Test fun statusesShowAsPoses() {
        assertEquals(MonkeyState.SLEEP, VisitStatus.SLEEPING.pose())
        assertEquals(MonkeyState.DANCE, VisitStatus.FREE.pose())
        assertEquals(MonkeyState.IDLE, (null as VisitStatus?).pose())
    }

    @Test fun charactersReactToWhatWasSent() {
        assertEquals(MonkeyState.GIGGLE, textReaction("hahaha bro"))
        assertEquals(MonkeyState.GIGGLE, textReaction("😂"))
        assertEquals(MonkeyState.STARTLED, textReaction("exam tomorrow"))
        assertEquals(MonkeyState.TALKING, textReaction("see you at 5"))
        val dance = VisitMessage(1, "anu", "monkey", "", VisitKind.DANCE)
        assertEquals(MonkeyState.DANCE, dance.reaction())
        assertEquals(MonkeyState.HAPPY_PAT, dance.copy(kind = VisitKind.HUG).reaction())
        assertEquals(MonkeyState.DANCE, dance.copy(kind = VisitKind.FLOWER_SHOWER).reaction())
        assertEquals(MonkeyState.HAPPY_PAT, dance.copy(kind = VisitKind.CAKE).reaction())
        assertEquals(MonkeyState.DANCE, dance.copy(kind = VisitKind.FIREWORKS).reaction())
        assertEquals(MonkeyState.GIGGLE, dance.copy(kind = VisitKind.SMILE).reaction())
    }

    @Test fun bellCountsRequestsWaitingFriendsAndEndingStreaks() {
        val now = System.currentTimeMillis()
        val waiting = peer("anu", unread = 2, at = now)
        val ending = peer("maya", at = now - 22 * 3_600_000L, streak = 5)
        val fine = peer("ravi", at = now - 22 * 3_600_000L, streak = 3, endsAt = 0)
        assertTrue(streakEndingSoon(ending, now))
        assertFalse(streakEndingSoon(fine, now))
        val home = VisitHome(VisitProfile("me", "mermaid"), listOf(waiting, ending, fine))
        assertEquals(4, activityCount(home, incomingRequests = 1, unseenAcceptances = 1))
        assertFalse(streakEndingSoon(ending.copy(streakEndsAt = now), now))
        assertTrue(streakEndingSoon(ending.copy(streakEndsAt = now + 3_600_000), now))
        assertEquals(0, activityCount(null, 0))
    }

    @Test fun everyKindHasAnIconForTheWheel() {
        (VisitKind.quick + VisitKind.actions).forEach { assertTrue(it.name, it.icon.isNotBlank()) }
    }
}
