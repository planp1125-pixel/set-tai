package com.combo.monkeycompanion.visits

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class VisitChatStoreTest {
    private val now = 20_000_000_000L
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val account = VisitProfile("mine", "monkey", "My name")
    private val asha = VisitProfile("asha", "billa", "Asha")
    private val zoya = VisitProfile("zoya", "chittu", "Zoya")

    @Test
    fun newestConversationMovesToTopIncludingAnOutgoingMessage() {
        usingArchive { archive ->
            assertEquals(listOf("asha", "zoya"), archive.home()!!.peers.map { it.profile.handle })
            archive.savePage("mine", listOf(message(1, "asha", "mine"), message(2, "mine", "zoya")))
            val chats = archive.home()!!.peers
            assertEquals(listOf("zoya", "asha"), chats.map { it.profile.handle })
            assertEquals(listOf(0, 1), chats.map { it.unread })
            assertEquals("Message 2", chats.first().preview)
        }
    }

    @Test
    fun readStateAndHistorySurviveRestartAndAnEmptyServerPage() {
        val path = File(context.cacheDir, "persistent-chats.db").path
        context.deleteDatabase(path)
        try {
            VisitChatStore(context, path) { now }.use { archive ->
                seed(archive)
                val first = message(1, "asha", "mine")
                archive.savePage("mine", listOf(first, message(2, "asha", "mine"), message(3, "mine", "asha")))
                assertEquals(2, archive.home()!!.peers.first().unread)
                archive.markRead("asha", 1)
                archive.savePage("mine", listOf(first))
                assertEquals(1, archive.home()!!.peers.first().unread)
            }
            VisitChatStore(context, path) { now }.use { archive ->
                archive.savePage("mine", emptyList())
                assertEquals(listOf(1L, 2L, 3L), archive.thread("asha").map { it.id })
                assertEquals(3L, archive.cursor())
                assertEquals(listOf(1L to "asha"), archive.pendingReads())
                assertEquals(1, archive.home()!!.peers.first().unread)
                archive.markRead("asha", 3)
                archive.confirmRead(1)
                assertEquals(listOf(2L to "asha"), archive.pendingReads())
                assertEquals(0, archive.home()!!.peers.first().unread)
            }
        } finally {
            context.deleteDatabase(path)
        }
    }

    @Test
    fun keepsOnlyTheNewestThousandPerFriendAndExpiresHistoryAfterNinetyDays() = usingArchive { archive ->
        val expired = message(1, "asha", "mine").copy(sent = now - 91 * 86_400_000L)
        val retained = message(2, "zoya", "mine").copy(sent = now - 90 * 86_400_000L)
        val ashaMessages = (3L..1_007L).map { message(it, "asha", "mine") }
        archive.savePage("mine", listOf(ashaMessages.first()))
        archive.markRead("asha", ashaMessages.first().id)
        archive.savePage("mine", listOf(expired, retained) + ashaMessages)
        assertEquals((8L..1_007L).toList(), archive.thread("asha").map { it.id })
        assertEquals(listOf(2L), archive.thread("zoya").map { it.id })
        assertEquals(1_007L, archive.cursor())
        assertEquals(listOf(3L to "asha"), archive.pendingReads())
    }

    @Test
    fun notificationThenChatStagePreventsAnOverlayAndKeepsReturnsDurable() = usingArchive { archive ->
        val first = message(1, "asha", "mine").copy(kind = VisitKind.DANCE)
        val second = message(2, "asha", "mine").copy(kind = VisitKind.PARTY)
        archive.savePage("mine", listOf(first, second, message(3, "mine", "asha")))

        assertEquals(listOf(1L, 2L), archive.pendingIncoming("asha"))
        assertEquals("Message 3", archive.home()!!.peers.first().preview)
        assertEquals(VisitKind.PARTY.actionLabel, archive.home()!!.peers.first().unreadPreview)
        assertEquals(setOf(1L, 2L), archive.claim(listOf(1L, 2L), VisitDelivery.NOTIFICATION))
        assertEquals(2, archive.home()!!.peers.first().missedVisits)
        archive.markRead("asha", 2)
        assertEquals(listOf(1L, 2L), archive.thread("asha").filter { it.delivery.canPlayOnStage }.map { it.id })
        assertEquals(setOf(1L), archive.claim(listOf(1L), VisitDelivery.STAGE))
        assertEquals(emptySet<Long>(), archive.claim(listOf(1L, 2L), VisitDelivery.OVERLAY))
        assertEquals(emptySet<Long>(), archive.claim(listOf(1L), VisitDelivery.STAGE))
        assertEquals(listOf(1L, 2L), archive.pendingReturns())
        assertEquals(0, archive.home()!!.peers.first().missedVisits)
    }

    @Test
    fun unfinishedOverlayWaitsToReturnAndAWindowThatFailedCanBeRetried() = usingArchive { archive ->
        archive.savePage("mine", listOf(message(1, "asha", "mine").copy(kind = VisitKind.DANCE)))
        assertEquals(setOf(1L), archive.claim(listOf(1L), VisitDelivery.OVERLAY, due = now + 1_000))
        assertEquals(emptyList<Long>(), archive.pendingReturns())
        assertEquals(emptySet<Long>(), archive.claim(listOf(1L), VisitDelivery.STAGE))
        archive.finishOverlay(listOf(1L), missed = false, attached = false)
        assertEquals(VisitDelivery.PENDING, archive.delivery(1L))
        assertEquals(setOf(1L), archive.claim(listOf(1L), VisitDelivery.OVERLAY, due = now + 1_000))
        archive.finishOverlay(listOf(1L), missed = true, attached = true)
        assertEquals(listOf(1L), archive.pendingReturns())
        assertEquals(1, archive.home()!!.peers.first().missedVisits)
    }

    @Test
    fun readingTextInChatStopsTheFloatingVisitAndReturnsTheSender() = usingArchive { archive ->
        archive.savePage("mine", listOf(message(1, "asha", "mine")))
        archive.markRead("asha", 1)
        assertEquals(VisitDelivery.STAGE, archive.delivery(1))
        assertEquals(listOf(1L), archive.pendingReturns())
        assertEquals(emptySet<Long>(), archive.claim(listOf(1L), VisitDelivery.OVERLAY))
    }

    private fun usingArchive(block: (VisitChatStore) -> Unit) {
        val path = File(context.cacheDir, "test-chats.db").path
        context.deleteDatabase(path)
        try {
            VisitChatStore(context, path) { now }.use { seed(it); block(it) }
        } finally {
            context.deleteDatabase(path)
        }
    }

    private fun seed(archive: VisitChatStore) = archive.saveHome(VisitHome(account,
        listOf(VisitPeer(zoya, 0, 0), VisitPeer(asha, 0, 0))))

    private fun message(id: Long, from: String, to: String) =
        VisitMessage(id, from, "monkey", "Message $id", sent = now - 2_000_000 + id * 1000, recipient = to)
}
