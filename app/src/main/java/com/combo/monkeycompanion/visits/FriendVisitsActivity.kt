package com.combo.monkeycompanion.visits

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.combo.monkeycompanion.agent.ForegroundAppTracker
import com.combo.monkeycompanion.ui.SCard
import com.combo.monkeycompanion.ui.SNote
import com.combo.monkeycompanion.ui.SPrimary
import com.combo.monkeycompanion.ui.SSecondary
import com.combo.monkeycompanion.ui.SSwitch
import com.combo.monkeycompanion.ui.SettaiScreen
import com.combo.monkeycompanion.ui.SettaiTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

/** Only forwards a validated invite. The visits screen and its reply extras are private. */
class VisitLinkActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent.data
        val code = uri?.toString()?.let(::visitInviteCode)
        val correctHost = uri?.scheme == "settai-visit" ||
            uri?.host == visitOrigin(com.combo.monkeycompanion.BuildConfig.FRIEND_VISIT_SERVER)?.host
        if (intent.action == Intent.ACTION_VIEW && code != null && correctHost) {
            startActivity(Intent(this, FriendVisitsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(FriendVisitsActivity.EXTRA_INVITE, code))
        }
        finish()
    }
}

class FriendVisitsActivity : ComponentActivity() {
    private val client by lazy { VisitClient(this) }
    private var started by mutableStateOf(false)
    private var requestedPeer by mutableStateOf<String?>(null)
    private var requestedMessage = 0L
    private var requestedInvite by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        receiveIntent(intent)
        setContent { SettaiTheme(this) { VisitsScreen() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receiveIntent(intent)
    }

    private fun receiveIntent(intent: Intent) {
        requestedPeer = intent.getStringExtra(EXTRA_PEER)
        requestedMessage = intent.getLongExtra(EXTRA_MESSAGE, 0)
        requestedInvite = intent.getStringExtra(EXTRA_INVITE)
    }

    override fun onStart() {
        super.onStart()
        visible = true
        started = true
    }

    override fun onStop() {
        started = false
        visible = false
        super.onStop()
    }

    @Composable
    private fun VisitsScreen() {
        val scope = rememberCoroutineScope()
        var enrolled by remember { mutableStateOf(client.registered) }
        var home by remember { mutableStateOf<VisitHome?>(null) }
        var busy by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf("") }
        var showDemo by remember { mutableStateOf(false) }
        var selected by remember { mutableStateOf<VisitProfile?>(null) }
        var focusReply by remember { mutableStateOf(false) }
        var history by remember { mutableStateOf(VisitHistory(emptyList(), 0)) }
        var position by remember { mutableStateOf(0) }
        var shareOverlay by remember { mutableStateOf(client.overlayEnabled) }
        var remove by remember { mutableStateOf<VisitProfile?>(null) }
        var inviteInput by remember { mutableStateOf("") }

        suspend fun refresh() { home = client.home() }
        fun attempt(block: suspend () -> Unit) {
            if (busy) return
            busy = true
            scope.launch {
                error = ""
                try {
                    block()
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (failure: Exception) {
                    error = if (failure is java.net.UnknownHostException || failure is java.net.SocketTimeoutException) {
                        "Couldn't reach the visit server. Check your connection and try again."
                    } else failure.message ?: "The visit couldn't be completed."
                } finally {
                    busy = false
                }
            }
        }

        fun applyHistory(data: VisitHistory, preferred: Long = 0) {
            history = data
            position = data.messages.indexOfFirst { it.id == preferred }.takeIf { it >= 0 }
                ?: data.messages.indexOfFirst { it.id == data.firstUnread }.takeIf { it >= 0 }
                ?: data.messages.lastIndex.coerceAtLeast(0)
        }

        suspend fun openVisit(peer: VisitProfile, preferred: Long = 0, reply: Boolean = false) {
            applyHistory(client.history(peer.handle), preferred)
            focusReply = reply
            selected = peer
        }

        suspend fun redeem(code: String) {
            val friend = client.redeem(code)
            inviteInput = ""
            refresh()
            openVisit(friend)
        }

        LaunchedEffect(enrolled, started) {
            if (started && enrolled) {
                while (true) {
                    try {
                        if (!busy) refresh()
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        if (home == null) error = "Couldn't connect to the visit server."
                    }
                    delay(6_000)
                }
            }
        }

        LaunchedEffect(requestedPeer, home?.profile, busy) {
            val handle = requestedPeer ?: return@LaunchedEffect
            val peer = home?.peers?.firstOrNull { it.profile.handle == handle }
            if (peer != null && !busy) {
                val id = requestedMessage
                requestedPeer = null
                requestedMessage = 0
                attempt { openVisit(peer.profile, id, reply = true) }
            }
        }

        LaunchedEffect(requestedInvite, enrolled, busy) {
            val code = requestedInvite ?: return@LaunchedEffect
            if (enrolled && !busy) {
                inviteInput = code
                requestedInvite = null
                attempt { redeem(code) }
            }
        }

        fun closeVisit() {
            showDemo = false
            selected = null
            focusReply = false
        }
        BackHandler(showDemo || selected != null) { closeVisit() }

        SettaiScreen("Friend Visits", onBack = { if (showDemo || selected != null) closeVisit() else finish() }) {
            if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
            if (busy) SNote("Connecting…")
            val account = home
            val peer = selected
            when {
                showDemo -> DemoVisit()
                peer != null && account != null -> key(peer.handle) {
                    val displayed = history.messages.getOrNull(position)
                    val focus = remember { FocusRequester() }
                    val keyboard = LocalSoftwareKeyboardController.current
                    fun reply() {
                        focus.requestFocus()
                        keyboard?.show()
                    }
                    LaunchedEffect(focusReply) {
                        if (focusReply) {
                            reply()
                            focusReply = false
                        }
                    }
                    fun sendQuick(kind: VisitKind) {
                        attempt {
                            val id = client.send(peer.handle, "", UUID.randomUUID().toString(), kind)
                            applyHistory(client.history(peer.handle), id)
                            refresh()
                        }
                    }
                    VisitStage(peer, displayed, position, history.messages.size,
                        previous = { if (position > 0) position-- },
                        next = { if (position < history.messages.lastIndex) position++ },
                        reply = ::reply,
                        heart = { sendQuick(VisitKind.HEART) },
                        read = {
                            if (displayed != null) scope.launch {
                                try {
                                    client.read(peer.handle, displayed.id)
                                } catch (cancel: CancellationException) {
                                    throw cancel
                                } catch (_: Exception) {
                                    // The message remains unread if acknowledgement fails.
                                }
                            }
                        })
                    val pending = (account.peers.firstOrNull { it.profile.handle == peer.handle }?.latest ?: 0L) >
                        (history.messages.lastOrNull()?.id ?: 0L)
                    if (pending) SSecondary("Load more messages") {
                        attempt { applyHistory(client.history(peer.handle)) }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        VisitKind.quick.forEach { kind ->
                            TextButton(onClick = { sendQuick(kind) }, enabled = !busy) { Text(kind.label) }
                        }
                    }
                    var draft by remember { mutableStateOf("") }
                    var nonce by remember { mutableStateOf(UUID.randomUUID().toString()) }
                    OutlinedTextField(draft, {
                        draft = it.take(500)
                        nonce = UUID.randomUUID().toString()
                    }, label = { Text("Reply to @${peer.handle}") }, modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        enabled = !busy)
                    if (draft.isNotBlank() && !busy) SPrimary("Send with my character") {
                        attempt {
                            val id = client.send(peer.handle, draft, nonce)
                            draft = ""
                            nonce = UUID.randomUUID().toString()
                            applyHistory(client.history(peer.handle), id)
                            refresh()
                        }
                    }
                    TextButton(onClick = { remove = peer }) { Text("Disconnect @${peer.handle}") }
                }
                !enrolled -> {
                    SPrimary("Try a sample visit") { showDemo = true }
                    if (!client.configured) {
                        SNote("This build needs a configured Friend Visits server.")
                    } else {
                        SCard("Set up online visits",
                            if (requestedInvite == null) "Pick a name for friends to see when you visit."
                            else "Pick a name to connect with the friend who sent the invite.") {
                            var ownHandle by remember { mutableStateOf("") }
                            OutlinedTextField(ownHandle, { ownHandle = it.take(25) }, label = { Text("Your handle") },
                                singleLine = true, modifier = Modifier.fillMaxWidth())
                            SNote("Use 3–24 letters, numbers or underscores.")
                            if (!busy && visitHandlePattern.matches(visitHandle(ownHandle))) {
                                SPrimary("Create account") {
                                    attempt {
                                        client.register(visitHandle(ownHandle))
                                        enrolled = true
                                        refresh()
                                    }
                                }
                            }
                        }
                    }
                }
                account != null -> {
                    SCard("Friends", "Visiting as @${account.profile.handle}") {
                        if (account.peers.isEmpty()) SNote("Invite a friend to start a visit.")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(account.peers, key = { it.profile.handle }) { friend ->
                                TextButton(onClick = { attempt { openVisit(friend.profile) } }, enabled = !busy) {
                                    Text("@${friend.profile.handle}" + if (friend.unread > 0) " · ${friend.unread} new" else "")
                                }
                            }
                        }
                    }
                    SCard("Invites", "Each invite can be used by one friend within 24 hours.") {
                        if (!busy) SPrimary("Invite a friend") {
                            attempt {
                                val link = client.inviteLink()
                                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(
                                    Intent.EXTRA_TEXT, "Come visit me on Settai!\n$link")
                                startActivity(Intent.createChooser(send, "Share Settai invite"))
                            }
                        }
                        OutlinedTextField(inviteInput, { inviteInput = it.take(512) },
                            label = { Text("Paste an invite link or code") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        val code = visitInviteCode(inviteInput)
                        if (code != null && !busy) SSecondary("Use invite") { attempt { redeem(code) } }
                    }
                    SSwitch("Visits over other apps", shareOverlay,
                        "A visitor walks in on the home screen. Elsewhere, it waits at the edge.") {
                        shareOverlay = it
                        client.overlayEnabled = it
                    }
                    if (shareOverlay && !ForegroundAppTracker.hasUsageAccess(this@FriendVisitsActivity)) {
                        SSecondary("Allow usage access to recognize the home screen") {
                            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        }
                    }
                }
                else -> {
                    SSecondary("Retry connection") { attempt { refresh() } }
                    SSecondary("Try a sample visit") { showDemo = true }
                }
            }
        }
        remove?.let { person ->
            AlertDialog(onDismissRequest = { remove = null }, title = { Text("Disconnect @${person.handle}?") },
                text = { Text("Their character can visit again after you reconnect with an invite.") },
                confirmButton = { TextButton(onClick = {
                    remove = null
                    attempt { client.disconnect(person.handle); closeVisit(); refresh() }
                }) { Text("Disconnect") } },
                dismissButton = { TextButton(onClick = { remove = null }) { Text("Cancel") } })
        }
    }

    companion object {
        internal const val EXTRA_PEER = "visit_peer"
        internal const val EXTRA_MESSAGE = "visit_message"
        internal const val EXTRA_INVITE = "visit_invite"
        internal var visible = false
            private set
    }
}

@Composable
private fun DemoVisit() {
    val billa = VisitProfile("maya", "billa")
    val chittu = VisitProfile("ravi", "chittu")
    var peer by remember { mutableStateOf(billa) }
    var index by remember { mutableStateOf(0) }
    var heart by remember { mutableStateOf(false) }
    val lines = if (peer == billa) listOf("I passed!", "Billa did a victory lap for me.") else listOf("Can Chittu join the celebration?")
    SNote("Sample visits")
    Row {
        TextButton(onClick = { peer = billa; index = 0; heart = false }) { Text("@maya · 2") }
        TextButton(onClick = { peer = chittu; index = 0; heart = false }) { Text("@ravi · 1") }
    }
    key(peer.handle) {
        VisitStage(peer, VisitMessage(index + 1L, peer.handle, peer.character, lines[index]), index, lines.size,
            previous = { index-- }, next = { index++ }, heart = { heart = true })
    }
    if (heart) SNote("Heart sent in this sample")
}

@Composable
private fun VisitStage(
    peer: VisitProfile, message: VisitMessage?, position: Int, count: Int,
    previous: () -> Unit, next: () -> Unit, reply: () -> Unit = {}, heart: () -> Unit = {}, read: () -> Unit = {},
) {
    when {
        message == null -> SNote("Send a message to start a visit.")
        message.sender == peer.handle -> key(message.id) {
            val currentReply by androidx.compose.runtime.rememberUpdatedState(reply)
            val currentHeart by androidx.compose.runtime.rememberUpdatedState(heart)
            val currentRead by androidx.compose.runtime.rememberUpdatedState(read)
            AndroidView(factory = { ctx ->
                VisitActorView(ctx, message, allowed = { !visitAudioBusy(ctx) }, onSpoken = { currentRead() }).apply {
                    setActions({ currentReply() }, { currentHeart() })
                }
            }, modifier = Modifier.fillMaxWidth().height(260.dp))
        }
        else -> SCard("You sent") { Text(message.text, style = MaterialTheme.typography.bodyLarge) }
    }
    if (count > 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = previous, enabled = position > 0) { Text("Previous") }
        SNote("${position + 1} of $count")
        TextButton(onClick = next, enabled = position + 1 < count) { Text("Next") }
    }
}
