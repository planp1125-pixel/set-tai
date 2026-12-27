package com.combo.monkeycompanion.visits

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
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
    fun outgoingReceiptsAdvanceWithoutResavingTheMessageAndDeliveryAcksSurviveRestart() {
        val path = File(context.cacheDir, "receipts.db").path
        try {
            VisitChatStore(context, path) { now }.use { archive ->
                seed(archive)
                archive.savePage("mine", listOf(message(1, "mine", "asha"), message(2, "asha", "mine")))
                assertEquals(VisitReceipt.SENT, archive.thread("asha").first().receipt)
                assertEquals(listOf(2L), archive.pendingDeliveries())
                archive.saveReceipts(listOf(VisitReceiptUpdate(7L, 1L, VisitReceipt.DELIVERED)))
                assertEquals(VisitReceipt.DELIVERED, archive.thread("asha").first().receipt)
            }
            VisitChatStore(context, path) { now }.use { archive ->
                assertEquals(listOf(2L), archive.pendingDeliveries())
                archive.confirmDeliveries(listOf(2L))
                assertEquals(emptyList<Long>(), archive.pendingDeliveries())
                assertEquals(7L, archive.receiptCursor())
                archive.saveReceipts(listOf(VisitReceiptUpdate(8L, 1L, VisitReceipt.READ)))
                archive.savePage("mine", listOf(message(1, "mine", "asha")))
                assertEquals(VisitReceipt.READ, archive.thread("asha").first().receipt)
            }
        } finally {
            context.deleteDatabase(path)
        }
    }

    @Test
    fun openingOneVisibleMessageLeavesEarlierMessagesUnread() = usingArchive { archive ->
        archive.savePage("mine", listOf(message(1, "asha", "mine"), message(2, "asha", "mine")))
        archive.markRead("asha", listOf(2L))
        assertEquals(listOf(false, true), archive.thread("asha").map { it.read })
        assertEquals(listOf(2L to "asha"), archive.pendingReads())
        assertEquals(1, archive.home()!!.peers.first().unread)
    }

    @Test
    fun aVersionThreeArchiveKeepsMessagesAndQueuesUnacknowledgedIncomingDelivery() {
        val path = File(context.cacheDir, "old-receipts.db")
        context.deleteDatabase(path.path)
        try {
            SQLiteDatabase.openOrCreateDatabase(path, null).use { db ->
                db.execSQL("CREATE TABLE snapshot (id INTEGER PRIMARY KEY, profile TEXT, peers TEXT, cursor INTEGER NOT NULL)")
                db.execSQL("INSERT INTO snapshot VALUES (1, NULL, NULL, 7)")
                db.execSQL("""CREATE TABLE messages (id INTEGER PRIMARY KEY, peer TEXT NOT NULL,
                    sender TEXT NOT NULL, recipient TEXT NOT NULL, character TEXT NOT NULL, body TEXT NOT NULL,
                    kind TEXT NOT NULL, appearance TEXT, wardrobe TEXT, sent INTEGER NOT NULL, incoming INTEGER NOT NULL,
                    seen INTEGER NOT NULL, delivery INTEGER NOT NULL, missed INTEGER NOT NULL)""")
                db.execSQL("INSERT INTO messages VALUES (7, 'asha', 'asha', 'mine', 'billa', 'Hi', 'text', NULL, NULL, ?, 1, 0, 0, 0)",
                    arrayOf(now))
                db.version = 3
            }
            VisitChatStore(context, path.path) { now }.use { archive ->
                assertEquals(7L, archive.cursor())
                assertEquals(0L, archive.receiptCursor())
                assertEquals("Hi", archive.thread("asha").single().text)
                assertEquals(listOf(7L), archive.pendingDeliveries())
            }
        } finally {
            context.deleteDatabase(path.path)
        }
    }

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
                archive.markRead("asha", listOf(1L))
                archive.savePage("mine", listOf(first))
                assertEquals(1, archive.home()!!.peers.first().unread)
            }
            VisitChatStore(context, path) { now }.use { archive ->
                archive.savePage("mine", emptyList())
                assertEquals(listOf(1L, 2L, 3L), archive.thread("asha").map { it.id })
                assertEquals(3L, archive.cursor())
                assertEquals(listOf(1L to "asha"), archive.pendingReads())
                assertEquals(1, archive.home()!!.peers.first().unread)
                archive.markRead("asha", listOf(2L))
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
        archive.markRead("asha", listOf(ashaMessages.first().id))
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
        archive.markRead("asha", listOf(1L, 2L))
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
        archive.markRead("asha", listOf(1L))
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
