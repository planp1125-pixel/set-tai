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
    fun countsQueuedVisitsTheWayTheyWillShow() {
        fun visit(id: Long, sender: String, sent: Long, kind: VisitKind = VisitKind.TEXT) =
            FloatingVisit(VisitMessage(id, sender, "monkey", "Message", kind, sent = sent), sender, true)
        assertEquals(0, visitBatchCount(emptyList()))
        // a quick burst from Maya is one bubble, Ravi is another, a dance stays on its own, a late line is separate
        val queued = listOf(visit(1, "maya", 10_000), visit(2, "maya", 11_000), visit(3, "ravi", 10_500),
            visit(4, "maya", 11_500, VisitKind.DANCE), visit(5, "maya", 20_000))
        assertEquals(4, visitBatchCount(queued))
        assertEquals(2, visitBatchCount(listOf(visit(7, "maya", 1_000), visit(8, "maya", 9_000))))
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

    @Test
    fun askFirstFlowWaitsForYesThenRevealsAndSupportsTapToSkip() {
        val walk = VisitAskRules.WALK_MS
        val reveal = VisitAskRules.REVEAL_MS
        val bye = VisitAskRules.GOODBYE_MS
        assertEquals(VisitPhase.ARRIVING, VisitAskRules.phaseAt(0, AskDecision.NONE, null))
        assertEquals(VisitPhase.ASKING, VisitAskRules.phaseAt(walk, AskDecision.NONE, null))
        assertEquals(VisitPhase.ASKING, VisitAskRules.phaseAt(walk + VisitAskRules.ASK_TIMEOUT_MS - 1, AskDecision.NONE, null))

        val acceptedAt = walk + 2_000L
        assertEquals(VisitPhase.REVEAL, VisitAskRules.phaseAt(acceptedAt, AskDecision.ACCEPTED, acceptedAt))
        assertEquals(0.5f, VisitAskRules.revealProgress(acceptedAt + reveal / 2, acceptedAt, reveal), 0.001f)
        assertEquals(VisitPhase.GOODBYE, VisitAskRules.phaseAt(acceptedAt + reveal, AskDecision.ACCEPTED, acceptedAt))
        assertEquals(VisitPhase.LEAVING, VisitAskRules.phaseAt(acceptedAt + reveal + bye, AskDecision.ACCEPTED, acceptedAt))
        assertEquals(VisitPhase.GONE, VisitAskRules.phaseAt(acceptedAt + reveal + bye + walk, AskDecision.ACCEPTED, acceptedAt))

        // Tap-to-skip at acceptedAt + 1_200 immediately moves into GOODBYE -> LEAVING -> GONE.
        val skipAt = acceptedAt + 1_200L
        assertEquals(VisitPhase.GOODBYE, VisitAskRules.phaseAt(skipAt, AskDecision.ACCEPTED, acceptedAt, departureAt = skipAt))
        assertEquals(VisitPhase.LEAVING, VisitAskRules.phaseAt(skipAt + bye, AskDecision.ACCEPTED, acceptedAt, departureAt = skipAt))
        assertEquals(VisitPhase.GONE, VisitAskRules.phaseAt(skipAt + bye + walk, AskDecision.ACCEPTED, acceptedAt, departureAt = skipAt))
    }

    @Test
    fun askFirstFlowDeclinesPolitelyOnNoOrTimeout() {
        val walk = VisitAskRules.WALK_MS
        val declinedAt = walk + 1_500L
        assertEquals(VisitPhase.DECLINED, VisitAskRules.phaseAt(declinedAt, AskDecision.DECLINED, declinedAt))
        assertEquals(VisitPhase.LEAVING, VisitAskRules.phaseAt(declinedAt + VisitAskRules.DECLINED_MS, AskDecision.DECLINED, declinedAt))
        assertEquals(VisitPhase.GONE, VisitAskRules.phaseAt(declinedAt + VisitAskRules.DECLINED_MS + walk, AskDecision.DECLINED, declinedAt))

        val timeoutAt = walk + VisitAskRules.ASK_TIMEOUT_MS
        assertEquals(VisitPhase.DECLINED, VisitAskRules.phaseAt(timeoutAt, AskDecision.NONE, null))
        assertEquals(VisitPhase.LEAVING, VisitAskRules.phaseAt(timeoutAt + VisitAskRules.DECLINED_MS, AskDecision.NONE, null))
        assertEquals(VisitPhase.GONE, VisitAskRules.phaseAt(timeoutAt + VisitAskRules.DECLINED_MS + walk, AskDecision.NONE, null))
    }

    @Test
    fun giftsStaySeparateFromTextBatches() {
        val gift = FloatingVisit(VisitMessage(1, "maya", "monkey", "🌸 Flower shower", VisitKind.FLOWER_SHOWER, sent = 10_000), "Maya", true)
        val text = FloatingVisit(VisitMessage(2, "maya", "monkey", "Look!", VisitKind.TEXT, sent = 10_200), "Maya", true)
        assertEquals(listOf(gift), nextVisitBatch(listOf(gift, text), 15_000))
    }
}
