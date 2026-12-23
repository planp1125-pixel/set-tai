package com.combo.monkeycompanion.visits

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.combo.monkeycompanion.ui.SCard
import com.combo.monkeycompanion.ui.SNote
import com.combo.monkeycompanion.ui.SettaiScreen
import com.combo.monkeycompanion.ui.SettaiTheme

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
    private var requestedPeer by mutableStateOf<String?>(null)
    private var requestedInvite by mutableStateOf<String?>(null)
    private var requestedSample by mutableStateOf(false)
    private var requestedSection by mutableStateOf<String?>(null)
    private var intentRevision by mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        receiveIntent(intent)
        setContent {
            SettaiTheme(this) {
                if (requestedSample) SettaiScreen("Sample visits", onBack = ::finish) { DemoVisit() }
                else key(intentRevision) {
                    FriendChats(openAi = { startActivity(Intent(this, com.combo.monkeycompanion.ui.ChatActivity::class.java)) },
                        modifier = Modifier.fillMaxSize().safeDrawingPadding().imePadding(),
                        initialPeer = requestedPeer, inviteCode = requestedInvite, close = ::finish, initialSection = requestedSection)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receiveIntent(intent)
    }

    private fun receiveIntent(intent: Intent) {
        requestedPeer = intent.getStringExtra(EXTRA_PEER)
        requestedInvite = intent.getStringExtra(EXTRA_INVITE)
        requestedSample = intent.getBooleanExtra(EXTRA_SAMPLE, false)
        requestedSection = intent.getStringExtra(EXTRA_SECTION)
        intentRevision++
    }

    override fun onResume() {
        super.onResume()
        visible = true
    }

    override fun onPause() {
        visible = false
        super.onPause()
    }

    companion object {
        internal const val EXTRA_SECTION = "visit_section"
        internal const val EXTRA_SAMPLE = "visit_sample"
        internal const val EXTRA_PEER = "visit_peer"
        internal const val EXTRA_MESSAGE = "visit_message"
        internal const val EXTRA_INVITE = "visit_invite"
        internal var visible = false
            private set
    }
}

@Composable
private fun DemoVisit() {
    val billa = VisitProfile("maya", "billa", "Maya")
    val chittu = VisitProfile("ravi", "chittu", "Ravi")
    var peer by remember { mutableStateOf(billa) }
    var index by remember { mutableStateOf(0) }
    var heart by remember { mutableStateOf(false) }
    val lines = if (peer == billa) listOf("I passed!", "Billa did a victory lap for me.") else listOf("Can Chittu join the celebration?")
    SNote("Sample visits")
    Row {
        TextButton(onClick = { peer = billa; index = 0; heart = false }) { Text("Maya · 2") }
        TextButton(onClick = { peer = chittu; index = 0; heart = false }) { Text("Ravi · 1") }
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
                VisitActorView(ctx, message, peer.displayName, allowed = { !visitAudioBusy(ctx) }, onSpoken = { currentRead() }).apply {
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
