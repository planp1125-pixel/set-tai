package com.combo.monkeycompanion.visits

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.combo.monkeycompanion.BuildConfig
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.ui.CharacterPreviewView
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

class FriendVisitsActivity : ComponentActivity() {
    private val client by lazy { VisitClient(this) }
    private var started by mutableStateOf(false)
    private var requestedPeer by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedPeer = intent.getStringExtra(EXTRA_PEER)
        setContent { SettaiTheme(this) { VisitsScreen() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        requestedPeer = intent.getStringExtra(EXTRA_PEER)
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
        var endpoint by remember { mutableStateOf(client.endpoint) }
        var home by remember { mutableStateOf<VisitHome?>(null) }
        var busy by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf("") }
        var showDemo by remember { mutableStateOf(false) }
        var selected by remember { mutableStateOf<VisitProfile?>(null) }
        var history by remember { mutableStateOf(VisitHistory(emptyList(), 0)) }
        var position by remember { mutableStateOf(0) }
        var shareOverlay by remember { mutableStateOf(client.overlayEnabled) }
        var remove by remember { mutableStateOf<VisitProfile?>(null) }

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

        fun applyHistory(data: VisitHistory, preferred: Long = data.firstUnread) {
            history = data
            position = data.messages.indexOfFirst { it.id == preferred }.takeIf { it >= 0 }
                ?: data.messages.lastIndex.coerceAtLeast(0)
        }

        suspend fun openVisit(peer: VisitProfile) {
            applyHistory(client.history(peer.handle))
            selected = peer
        }

        LaunchedEffect(endpoint, started) {
            if (started && endpoint.isNotEmpty()) {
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
            val peer = home?.peers?.firstOrNull { it.connected && it.profile.handle == handle }
            if (peer != null && !busy) {
                requestedPeer = null
                attempt { openVisit(peer.profile) }
            }
        }

        fun closeVisit() {
            showDemo = false
            selected = null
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
                    LaunchedEffect(peer.handle, displayed?.id, started) {
                        if (started && displayed != null && displayed.sender == peer.handle) {
                            try {
                                client.read(peer.handle, displayed.id)
                            } catch (cancel: CancellationException) {
                                throw cancel
                            } catch (_: Exception) {
                                // The server keeps the message unread until it receives an acknowledgement.
                            }
                        }
                    }
                    VisitStage(peer, displayed, position, history.messages.size,
                        previous = { if (position > 0) position-- },
                        next = { if (position < history.messages.lastIndex) position++ })
                    val pending = (account.peers.firstOrNull { it.profile.handle == peer.handle }?.latest ?: 0L) >
                        (history.messages.lastOrNull()?.id ?: 0L)
                    if (pending) SSecondary("Load more messages") {
                        attempt { applyHistory(client.history(peer.handle)) }
                    }
                    var draft by remember { mutableStateOf("") }
                    var nonce by remember { mutableStateOf(UUID.randomUUID().toString()) }
                    OutlinedTextField(draft, {
                        draft = it.take(500)
                        nonce = UUID.randomUUID().toString()
                    }, label = { Text("Reply to @${peer.handle}") }, modifier = Modifier.fillMaxWidth(), enabled = !busy)
                    if (draft.isNotBlank() && !busy) SPrimary("Send with my character") {
                        attempt {
                            val id = client.send(peer.handle, draft, nonce)
                            draft = ""
                            nonce = UUID.randomUUID().toString()
                            val updated = client.history(peer.handle)
                            applyHistory(updated, displayed?.id ?: id)
                            refresh()
                        }
                    }
                    TextButton(onClick = { remove = peer }) { Text("Disconnect @${peer.handle}") }
                }
                endpoint.isEmpty() -> {
                    SPrimary("Try a sample visit") { showDemo = true }
                    SCard("Set up online visits", "Enter the same Friend Visits server address on every phone.") {
                        var server by remember { mutableStateOf(BuildConfig.FRIEND_VISIT_SERVER) }
                        var ownHandle by remember { mutableStateOf("") }
                        OutlinedTextField(server, { server = it.take(260) }, label = { Text("HTTPS server address") },
                            singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(ownHandle, { ownHandle = it.take(25) }, label = { Text("Your handle") },
                            singleLine = true, modifier = Modifier.fillMaxWidth())
                        if (!busy && server.isNotBlank() && visitHandlePattern.matches(visitHandle(ownHandle))) {
                            SPrimary("Create account") {
                                attempt {
                                    client.register(server, visitHandle(ownHandle))
                                    endpoint = client.endpoint
                                    refresh()
                                }
                            }
                        }
                    }
                }
                account != null -> {
                    val connected = account.peers.filter { it.connected }
                    val requests = account.peers.filter { !it.connected }
                    SCard("@${account.profile.handle}", "Share your handle so friends can find you.") {
                        SSecondary("Share handle") {
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, "Add me on Settai Friend Visits: @${account.profile.handle}")
                            startActivity(Intent.createChooser(send, "Share Settai handle"))
                        }
                    }
                    SCard("Friends") {
                        if (connected.isEmpty()) SNote("Add a friend by their handle to start a visit.")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(connected, key = { it.profile.handle }) { friend ->
                                Column(Modifier.width(112.dp).clickable(enabled = !busy) {
                                    attempt { openVisit(friend.profile) }
                                }, horizontalAlignment = Alignment.CenterHorizontally) {
                                    VisitCharacter(friend.profile.character, Modifier.fillMaxWidth().height(76.dp))
                                    Text("@${friend.profile.handle}", maxLines = 1)
                                    if (friend.unread > 0) SNote("${friend.unread} new")
                                }
                            }
                        }
                    }
                    SCard("Add a friend") {
                        var query by remember { mutableStateOf("") }
                        var match by remember { mutableStateOf<VisitProfile?>(null) }
                        OutlinedTextField(query, { query = it.take(25); match = null }, label = { Text("Friend’s handle") },
                            singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
                        if (!busy && visitHandlePattern.matches(visitHandle(query))) {
                            SSecondary("Find friend") { attempt { match = client.lookup(visitHandle(query)) } }
                        }
                        match?.let { found ->
                            VisitCharacter(found.character, Modifier.fillMaxWidth().height(88.dp))
                            Text("@${found.handle}")
                            if (account.peers.none { it.profile.handle == found.handle }) {
                                SPrimary("Send friend request") {
                                    attempt { client.friend(found.handle); refresh(); match = null; query = "" }
                                }
                            }
                        }
                    }
                    if (requests.isNotEmpty()) SCard("Requests") {
                        for (request in requests) {
                            val handle = request.profile.handle
                            val incoming = request.sender != account.profile.handle
                            Text("@$handle · ${if (incoming) "Incoming" else "Waiting for approval"}")
                            Row {
                                if (incoming) TextButton(enabled = !busy, onClick = {
                                    attempt { client.friend(handle, "/accept"); refresh() }
                                }) { Text("Accept") }
                                TextButton(enabled = !busy, onClick = {
                                    attempt { client.friend(handle, "/remove"); refresh() }
                                }) { Text(if (incoming) "Decline" else "Cancel") }
                            }
                        }
                    }
                    SSwitch("Visits over other apps", shareOverlay,
                        "Show a character preview when the Settai overlay is on.") {
                        shareOverlay = it
                        client.overlayEnabled = it
                    }
                }
                else -> {
                    SSecondary("Retry connection") { attempt { refresh() } }
                    SSecondary("Change server") {
                        if (!busy) {
                            client.clearServer()
                            endpoint = ""
                            error = ""
                        }
                    }
                    SSecondary("Try a sample visit") { showDemo = true }
                }
            }
        }
        remove?.let { person ->
            AlertDialog(onDismissRequest = { remove = null }, title = { Text("Disconnect @${person.handle}?") },
                text = { Text("Their character can visit again after you reconnect.") },
                confirmButton = { TextButton(onClick = {
                    remove = null
                    attempt { client.friend(person.handle, "/remove"); closeVisit(); refresh() }
                }) { Text("Disconnect") } },
                dismissButton = { TextButton(onClick = { remove = null }) { Text("Cancel") } })
        }
    }

    companion object {
        internal const val EXTRA_PEER = "visit_peer"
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
    val lines = if (peer == billa) listOf("I passed!", "Billa did a victory lap for me.") else listOf("Can Chittu join the celebration?")
    SNote("Sample visits")
    Row {
        TextButton(onClick = { peer = billa; index = 0 }) { Text("@maya · 2") }
        TextButton(onClick = { peer = chittu; index = 0 }) { Text("@ravi · 1") }
    }
    key(peer.handle) {
        VisitStage(peer, VisitMessage(index + 1L, peer.handle, peer.character, lines[index]), index, lines.size,
            previous = { index-- }, next = { index++ })
    }
}

@Composable
private fun VisitStage(
    peer: VisitProfile, message: VisitMessage?, position: Int, count: Int,
    previous: () -> Unit, next: () -> Unit
) {
    val arrival = remember { Animatable(1f) }
    LaunchedEffect(peer.handle) { arrival.animateTo(0f, tween(600)) }
    Box(Modifier.fillMaxWidth().clipToBounds()) {
        VisitCharacter(message?.takeIf { it.sender == peer.handle }?.character ?: peer.character,
            Modifier.align(Alignment.Center).width(162.dp).height(150.dp).graphicsLayer {
                translationX = arrival.value * size.width * 2.2f
            })
    }
    if (message == null) {
        SNote("Send a message to start a visit.")
    } else {
        val title = if (message.sender == peer.handle) "@${peer.handle}" else "You sent"
        SCard(title) { Text(message.text, style = MaterialTheme.typography.bodyLarge) }
        if (count > 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = previous, enabled = position > 0) { Text("Previous") }
            SNote("${position + 1} of $count")
            TextButton(onClick = next, enabled = position + 1 < count) { Text("Next") }
        }
    }
}

@Composable
private fun VisitCharacter(character: String, modifier: Modifier) {
    val who = CharacterRegistry.all.firstOrNull { it.id == character } ?: CharacterRegistry.byId("monkey")!!
    AndroidView(factory = { CharacterPreviewView(it, who) }, update = { if (it.who != who) it.who = who },
        modifier = modifier)
}
