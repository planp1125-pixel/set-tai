package com.combo.monkeycompanion.visits

import org.junit.Assert.assertEquals
import org.junit.Test

class VisitDeliveryRulesTest {
    private val available = VisitSituation(unlocked = true)

    @Test
    fun visitsAnUnlockedScreenWithoutAnIdentifiedForegroundApp() {
        assertEquals(VisitPresentation.VISIT, visitPresentation(true, available))
    }

    @Test
    fun waitsAtTheEdgeDuringCallsFullscreenAndGames() {
        for (blocked in listOf(available.copy(call = true), available.copy(game = true), available.copy(fullscreen = true))) {
            assertEquals(VisitPresentation.KNOCK, visitPresentation(true, blocked))
        }
    }

    @Test
    fun staysHiddenWhileLockedOrWhenTheInboxIsOpen() {
        assertEquals(VisitPresentation.HIDDEN, visitPresentation(true, available.copy(unlocked = false, call = true)))
        assertEquals(VisitPresentation.HIDDEN, visitPresentation(true, available.copy(inboxOpen = true)))
        assertEquals(VisitPresentation.HIDDEN, visitPresentation(false, available.copy(game = true)))
    }

    @Test
    fun batchesCloseMessagesFromOneFriendWithoutSwallowingAnotherFriendOrAnAction() {
        fun visit(id: Long, sender: String, sent: Long, kind: VisitKind = VisitKind.TEXT) =
            FloatingVisit(VisitMessage(id, sender, "monkey", "Message", kind, sent = sent), sender, true)

        val first = visit(1, "maya", 10_000)
        val otherFriend = visit(2, "ravi", 10_500)
        val next = visit(3, "maya", 11_000)
        val dance = visit(4, "maya", 11_500, VisitKind.DANCE)
        val late = visit(5, "maya", 13_000)
        val pending = listOf(late, dance, next, otherFriend, first)
        assertEquals(emptyList<FloatingVisit>(), nextVisitBatch(pending, 11_300))
        assertEquals(listOf(first, next), nextVisitBatch(pending, 13_100))
        assertEquals(listOf(otherFriend), nextVisitBatch(listOf(otherFriend, dance, late), 13_100))
        assertEquals(listOf(dance), nextVisitBatch(listOf(dance, late), 13_100))
    }

    @Test
    fun aQueuedActionGetsOnlyTheEnvelopeDuringAnInterruption() {
        val action = FloatingVisit(VisitMessage(1, "friend", "monkey", "Party", VisitKind.PARTY), "Friend", true)
        val pending = nextVisitBatch(listOf(action), 2_000).isNotEmpty()
        assertEquals(VisitPresentation.KNOCK, visitPresentation(pending, available.copy(call = true)))
        assertEquals(VisitPresentation.KNOCK, visitPresentation(pending, available.copy(fullscreen = true)))
        assertEquals(VisitPresentation.KNOCK, visitPresentation(pending, available.copy(game = true)))
        assertEquals(VisitPresentation.VISIT, visitPresentation(pending, available))
    }

    @Test
    fun floatingVisitSaysByeBeforeWalkingOut() {
        val script = VisitScript("Hello there")
        val bye = script.goodbyeAt
        val leave = bye + VisitScript.GOODBYE_MS
        val gone = leave + VisitScript.WALK_MS
        assertEquals(VisitPhase.ARRIVING, script.phaseAt(0, bye))
        assertEquals(VisitPhase.MESSAGE, script.phaseAt(script.spokenAt, bye))
        assertEquals(VisitPhase.MESSAGE, script.phaseAt(bye - 1, bye))
        assertEquals(VisitPhase.GOODBYE, script.phaseAt(bye, bye))
        assertEquals(VisitPhase.LEAVING, script.phaseAt(leave, bye))
        assertEquals(VisitPhase.GONE, script.phaseAt(gone, bye))
        assertEquals(VisitPhase.MESSAGE, script.phaseAt(gone, null))
    }

    @Test
    fun walksFirstThenRevealsCompleteWordsAtAnEvenPace() {
        val script = VisitScript("I got\nhome. ❤️")
        val arrival = VisitScript.WALK_MS
        val word = VisitScript.WORD_MS
        assertEquals("", script.revealed(script.wordsAt(arrival - 1)))
        assertEquals("I", script.revealed(script.wordsAt(arrival)))
        assertEquals("I got", script.revealed(script.wordsAt(arrival + word)))
        assertEquals("I got\nhome.", script.revealed(script.wordsAt(script.spokenAt - 1)))
        assertEquals("I got\nhome. ❤️", script.revealed(script.wordsAt(script.spokenAt)))
        assertEquals(4, script.wordsAt(script.spokenAt + 30_000))
    }
}
