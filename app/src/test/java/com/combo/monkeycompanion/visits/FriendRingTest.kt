package com.combo.monkeycompanion.visits

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.hypot

/** v10.94 "one tap, one ring": tapping a friend on Home shows five actions around them. */
class FriendRingTest {
    @Test fun ringHasHugDancePokePowerChat() {
        assertEquals(listOf("Hug", "Dance", "Poke", "Power", "Chat"), ringActions.map { it.label })
        assertEquals(listOf(VisitKind.HUG, VisitKind.DANCE, VisitKind.NUDGE, VisitKind.POWER, null), ringActions.map { it.kind })
        ringActions.forEach { assertTrue(it.label, it.glyph.isNotBlank()) }
    }

    @Test fun buttonsSitOnTheRingStartingAtTheTop() {
        val (x0, y0) = ringOffset(0, 5, 64f)
        assertEquals(0f, x0, 0.01f)
        assertEquals(-64f, y0, 0.01f)
        (0 until 5).forEach { i ->
            val (x, y) = ringOffset(i, 5, 64f)
            assertEquals(64.0, hypot(x.toDouble(), y.toDouble()), 0.01)
        }
        assertTrue("second button is to the right", ringOffset(1, 5, 64f).first > 0f)
    }

    @Test fun powerSendsMyFirstSuperpowerOthersSendNoNote() {
        assertEquals("laser", ringNote(VisitKind.POWER, "laser"))
        assertEquals("", ringNote(VisitKind.POWER, null))
        assertEquals("", ringNote(VisitKind.HUG, "laser"))
    }
}
