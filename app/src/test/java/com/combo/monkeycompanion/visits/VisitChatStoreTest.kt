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
            VisitChatStore(context, path).use { archive ->
                seed(archive)
                val first = message(1, "asha", "mine")
                archive.savePage("mine", listOf(first, message(2, "asha", "mine"), message(3, "mine", "asha")))
                assertEquals(2, archive.home()!!.peers.first().unread)
                archive.markRead("asha", 1)
                archive.savePage("mine", listOf(first))
                assertEquals(1, archive.home()!!.peers.first().unread)
            }
            VisitChatStore(context, path).use { archive ->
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

    private fun usingArchive(block: (VisitChatStore) -> Unit) {
        val path = File(context.cacheDir, "test-chats.db").path
        context.deleteDatabase(path)
        try {
            VisitChatStore(context, path).use { seed(it); block(it) }
        } finally {
            context.deleteDatabase(path)
        }
    }

    private fun seed(archive: VisitChatStore) = archive.saveHome(VisitHome(account,
        listOf(VisitPeer(zoya, 0, 0), VisitPeer(asha, 0, 0))))

    private fun message(id: Long, from: String, to: String) =
        VisitMessage(id, from, "monkey", "Message $id", sent = id * 1000, recipient = to)
}
