package com.combo.monkeycompanion.visits

import org.junit.Assert.assertEquals
import org.junit.Test

class VisitDeliveryRulesTest {
    private val home = VisitSituation(unlocked = true, safeForeground = true)

    @Test
    fun waitsAtTheEdgeDuringCallsFullscreenGamesAndUnknownApps() {
        for (blocked in listOf(home.copy(call = true), home.copy(fullscreen = true),
            home.copy(game = true), home.copy(safeForeground = false))) {
            assertEquals(VisitPresentation.KNOCK, visitPresentation(true, blocked))
        }
        assertEquals(VisitPresentation.VISIT, visitPresentation(true, home))
    }

    @Test
    fun staysHiddenWhileLockedOrWhenTheInboxIsOpen() {
        assertEquals(VisitPresentation.HIDDEN, visitPresentation(true, home.copy(unlocked = false, call = true)))
        assertEquals(VisitPresentation.HIDDEN, visitPresentation(true, home.copy(inboxOpen = true)))
        assertEquals(VisitPresentation.HIDDEN, visitPresentation(false, home.copy(game = true)))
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
