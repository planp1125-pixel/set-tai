package com.combo.monkeycompanion.visits

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VisitProposalTest {
    @Test
    fun proposalsAskFirstAndStayOutOfTheGiftsTab() {
        assertEquals(8, VisitKind.proposals.size)   // v11.0 + the firefly heart, v10.113 + Minmini's night-light heart, v10.114 + Zoe's spray-paint heart
        for (k in VisitKind.proposals) {
            assertTrue(k.askBeforeShow && k.fullScreenFx && k.isGift && k.isProposal)
            assertEquals(k, VisitKind.fromWire(k.wire))
            assertFalse(k in VisitKind.gifts)
        }
        assertEquals(3, PROPOSAL_ANSWERS.size)
    }

    @Test
    fun oneProposalAWeekAndAMonthAfterLetsStayFriends() {
        val day = ProposalRules.DAY_MS
        assertEquals(0L, ProposalRules.nextAllowedAt(0L, 0L))
        assertEquals(10 * day + 7 * day, ProposalRules.nextAllowedAt(10 * day, 0L))
        assertEquals(12 * day + 30 * day, ProposalRules.nextAllowedAt(10 * day, 12 * day))
        assertEquals(3, ProposalRules.daysLeft(now = 0L, nextAt = 3 * day - 1))

        val thread = listOf(
            VisitMessage(1, "me", "monkey", "Will you be mine?", VisitKind.PROPOSE_RING, sent = 5 * day),
            VisitMessage(2, "maya", "billa", PROPOSAL_ANSWERS[1], VisitKind.TEXT, sent = 6 * day),
        )
        assertEquals(5 * day to 6 * day, ProposalRules.fromThread(thread, "maya"))
    }

    @Test
    fun builtInCharactersMayPropose() {
        assertTrue(proposalLookAllowed("devil"))
        assertTrue(proposalLookAllowed("monkey"))
    }
}
