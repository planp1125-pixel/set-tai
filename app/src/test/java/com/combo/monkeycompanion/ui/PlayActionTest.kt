package com.combo.monkeycompanion.ui

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayActionTest {
    @Test fun everyCardDispatchesItsCommand() = runBlocking {
        val expected = mapOf(
            PlayAction.GAMES to "games",
            PlayAction.SLINGSHOT to "slingshot",
            PlayAction.SHOWS to "shows",
            PlayAction.SKIT to "skit",
            PlayAction.CLIP to "clip",
            PlayAction.POWER to "power",
            PlayAction.TWO_PHONES to "pair",
            PlayAction.SMASH to "smash",
        )
        assertEquals(PlayAction.entries.toSet(), expected.keys)
        for ((action, command) in expected) {
            val order = if (action == PlayAction.SHOWS || action == PlayAction.TWO_PHONES) listOf(command)
                else listOf("ready", "background", command)
            assertEquals(action.label, order, eventsFor(action, ready = true))
        }
    }

    @Test fun anOverlayThatIsntReadyDoesntBackgroundTheAppOrRunACommand() = runBlocking {
        for (action in PlayAction.entries.filterNot { it.setup }) {
            assertEquals(action.label, listOf("ready"), eventsFor(action, ready = false))
        }
    }

    @Test fun screenSmashOnlyAppearsInTheFullBuild() {
        assertEquals(PlayAction.entries - PlayAction.SMASH - PlayAction.TWO_PHONES, PlayAction.available(screenCapture = false))
        assertEquals(PlayAction.entries - PlayAction.TWO_PHONES, PlayAction.available(screenCapture = true))
    }

    @Test fun smartCompanionButtonTracksTheSelectedCharacterAndRunningState() {
        assertEquals(CompanionButtonMode.START, companionButtonMode(false, "monkey", "angel"))
        assertEquals(CompanionButtonMode.START, companionButtonMode(false, "angel", "angel"))
        assertEquals(CompanionButtonMode.SWITCH, companionButtonMode(true, "monkey", "angel"))
        assertEquals(CompanionButtonMode.ACTIVE, companionButtonMode(true, "angel", "angel"))
    }

    private suspend fun eventsFor(action: PlayAction, ready: Boolean): List<String> {
        val events = mutableListOf<String>()
        launchPlay(
            action, prepare = { events += "ready"; ready }, background = { events += "background" },
            openShows = { events += "shows" }, openTwoPhones = { events += "pair" },
            showGames = { events += "games" }, startSlingshot = { events += "slingshot" },
            startSkit = { events += "skit" }, recordClip = { events += "clip" },
            usePower = { events += "power" }, screenSmash = { events += "smash" },
        )
        return events
    }
}
