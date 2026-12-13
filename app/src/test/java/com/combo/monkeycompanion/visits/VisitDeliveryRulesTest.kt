package com.combo.monkeycompanion.visits

import org.junit.Assert.assertEquals
import org.junit.Test

class VisitDeliveryRulesTest {
    private val home = VisitSituation(unlocked = true, foreground = VisitForeground.SETTAI_HOME)

    @Test
    fun visitsSettaiHomeWithoutRequiringUsageAccessOrSystemBars() {
        assertEquals(VisitPresentation.VISIT, visitPresentation(true, home))
        assertEquals(VisitPresentation.VISIT, visitPresentation(true, home.copy(foreground = VisitForeground.LAUNCHER)))
    }

    @Test
    fun visitsRecognizedAppsWhileSystemBarsAreVisible() {
        val app = home.copy(foreground = VisitForeground.APP, systemBarsVisible = true)
        assertEquals(VisitPresentation.VISIT, visitPresentation(true, app))
        assertEquals(VisitPresentation.KNOCK, visitPresentation(true, app.copy(systemBarsVisible = false)))
    }

    @Test
    fun waitsAtTheEdgeDuringCallsFullscreenGamesAndUnknownApps() {
        val app = home.copy(foreground = VisitForeground.APP, systemBarsVisible = true)
        for (blocked in listOf(home.copy(call = true), home.copy(game = true), app.copy(fullscreen = true),
            app.copy(foreground = VisitForeground.GAME), app.copy(foreground = VisitForeground.UNKNOWN))) {
            assertEquals(VisitPresentation.KNOCK, visitPresentation(true, blocked))
        }
    }

    @Test
    fun staysHiddenWhileLockedOrWhenTheInboxIsOpen() {
        assertEquals(VisitPresentation.HIDDEN, visitPresentation(true, home.copy(unlocked = false, call = true)))
        assertEquals(VisitPresentation.HIDDEN, visitPresentation(true, home.copy(inboxOpen = true)))
        assertEquals(VisitPresentation.HIDDEN, visitPresentation(false, home.copy(game = true)))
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
