package com.combo.monkeycompanion.visits

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.View
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.combo.monkeycompanion.agent.ForegroundAppTracker
import com.combo.monkeycompanion.character.Wear
import com.combo.monkeycompanion.ui.CharacterPreviewView
import com.combo.monkeycompanion.ui.SSwitch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun rememberFriendsHome(revision: Int): FriendsHome {
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val scope = rememberCoroutineScope()
    val state = remember(context, scope) { FriendsHome(context, scope) }
    LaunchedEffect(revision, lifecycle) {
        if (lifecycle.isAtLeast(Lifecycle.State.RESUMED)) {
            VisitClient.queueAvatarSync(context)
            while (true) {
                state.refresh()
                delay(6_000)
            }
        }
    }
    return state
}

internal class FriendsHome(private val context: Context, private val scope: CoroutineScope) {
    private val client = VisitClient(context)
    val configured = client.configured
    var registered by mutableStateOf(client.registered)
        private set
    var name by mutableStateOf(client.savedName)
        private set
    var namePending by mutableStateOf(client.nameNeedsSync)
        private set
    var floatingVisits by mutableStateOf(client.overlayEnabled)
        private set
    var home by mutableStateOf<VisitHome?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var request = 0L
    private var refreshFailed = false
    private var refreshing = false

    suspend fun refresh() {
        if (busy || refreshing) return
        readLocalProfile()
        if (!configured || (!registered && !namePending)) return
        val revision = ++request
        refreshing = true
        try {
            client.syncName()
            if (revision != request) return
            readLocalProfile()
            if (!registered) return
            val result = client.home()
            if (revision != request) return
            home = result
            readLocalProfile()
            if (refreshFailed) error = null
            refreshFailed = false
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            if (revision == request) {
                readLocalProfile()
                if (!namePending && (error == null || refreshFailed)) {
                    error = "Couldn’t refresh Friends. Check your connection and try again."
                    refreshFailed = true
                }
            }
        } finally {
            refreshing = false
        }
    }

    private fun readLocalProfile() {
        registered = client.registered
        name = client.savedName
        namePending = client.nameNeedsSync
        floatingVisits = client.overlayEnabled
    }

    fun setFloatingVisitsEnabled(enabled: Boolean) {
        client.overlayEnabled = enabled
        floatingVisits = enabled
    }

    fun saveName(value: String, done: () -> Unit) = act(after = ::retry) {
        client.saveNameOnDevice(value)
        readLocalProfile()
        done()
    }

    fun invite() = act {
        shareVisitInvite(context, client.inviteLink())
    }

    fun redeem(code: String, done: () -> Unit) = act {
        client.redeem(code)
        home = client.home()
        done()
    }

    fun retry() {
        scope.launch { refresh() }
    }

    fun open(peer: VisitPeer) {
        context.startActivity(Intent(context, FriendVisitsActivity::class.java)
            .putExtra(FriendVisitsActivity.EXTRA_PEER, peer.profile.handle))
    }

    fun sample() {
        context.startActivity(Intent(context, FriendVisitsActivity::class.java)
            .putExtra(FriendVisitsActivity.EXTRA_SAMPLE, true))
    }

    private fun act(after: () -> Unit = {}, block: suspend () -> Unit) {
        if (busy) return
        request++
        busy = true
        error = null
        refreshFailed = false
        scope.launch {
            try {
                block()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (failure: Exception) {
                error = if (failure is java.io.IOException && failure !is VisitServerException) {
                    "Couldn’t reach the Friends server. Check your connection and try again."
                } else failure.message ?: "Couldn’t complete that action. Try again."
                return@launch
            } finally {
                busy = false
            }
            after()
        }
    }
}

internal fun shareVisitInvite(context: Context, link: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(
        Intent.EXTRA_TEXT, "Come visit me on Settai!\n$link")
    context.startActivity(Intent.createChooser(send, "Share Settai invite"))
}

internal fun LazyListScope.friendsHome(state: FriendsHome) {
    item("friends-profile") { FriendsProfile(state) }
    items(state.home?.peers.orEmpty(), key = { "friend-${it.profile.handle}" }) { friend ->
        FriendMessageRow(friend) { state.open(friend) }
    }
}

@Composable
private fun FriendsProfile(state: FriendsHome) {
    var editName by remember { mutableStateOf(false) }
    var useInvite by remember { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.name != null || state.registered) {
                Text("Your display name", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(state.name ?: "Loading profile…", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = { editName = true }, enabled = !state.busy) { Text("Edit name") }
                }
            } else {
                Text("Set your display name so friends know who’s visiting.", style = MaterialTheme.typography.bodyMedium)
                Button(onClick = { editName = true }, enabled = !state.busy) { Text("Set my name") }
            }
            if (state.namePending && state.configured) {
                Text("Saved on this phone. Waiting to sync with Friends.", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = state::retry, enabled = !state.busy) { Text("Sync now") }
            }
            if (state.registered) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = state::invite, enabled = !state.busy) { Text("Invite a friend") }
                    TextButton(onClick = { useInvite = true }, enabled = !state.busy) { Text("Use invite") }
                }
                if (state.home?.peers?.isEmpty() == true) {
                    Text("Your friends will appear here after they connect.", style = MaterialTheme.typography.bodySmall)
                }
                FloatingVisitsControls(state.floatingVisits, state::setFloatingVisitsEnabled)
            } else {
                if (!state.configured) {
                    Text("Online Friends needs a configured server.", style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = state::sample) { Text("Try a sample visit") }
            }
            if (!editName && !useInvite) state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                if (state.registered) TextButton(onClick = state::retry, enabled = !state.busy) { Text("Refresh") }
            }
        }
    }
    if (editName) VisitNameDialog(state.name.orEmpty(), state.busy, state.error,
        dismiss = { editName = false }, save = { state.saveName(it) { editName = false } })
    if (useInvite) {
        var input by remember { mutableStateOf("") }
        val code = visitInviteCode(input)
        AlertDialog(onDismissRequest = { if (!state.busy) useInvite = false },
            title = { Text("Use a friend invite") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(input, { input = it.take(512) }, label = { Text("Invite link or code") },
                        singleLine = true, enabled = !state.busy)
                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = { code?.let { state.redeem(it) { useInvite = false } } },
                    enabled = code != null && !state.busy) { Text("Connect") }
            },
            dismissButton = { TextButton(onClick = { useInvite = false }, enabled = !state.busy) { Text("Cancel") } })
    }
}

@Composable
internal fun FloatingVisitsControls(enabled: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val usageGranted = remember(context, lifecycle) { ForegroundAppTracker.hasUsageAccess(context) }

    SSwitch("Floating friend visits", enabled, "Friends can walk in and deliver messages while your floating companion is running.", onChange)
    if (enabled && !usageGranted) {
        TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }) {
            Text("Allow Usage Access to detect games (optional)")
        }
    }
}

@Composable
internal fun VisitNameField(value: String, change: (String) -> Unit, enabled: Boolean) {
    val valid = validVisitName(value)
    OutlinedTextField(value, { change(it.take(32)) }, label = { Text("Display name") },
        modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = enabled,
        isError = value.isNotBlank() && !valid, supportingText = {
            Text(if (valid) "You can use this name." else "Use 2–32 characters.")
        })
}

@Composable
private fun VisitNameDialog(initial: String, busy: Boolean, error: String?, dismiss: () -> Unit, save: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(onDismissRequest = { if (!busy) dismiss() }, title = { Text("Your display name") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                VisitNameField(name, { name = it }, !busy)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = { save(name) }, enabled = !busy && validVisitName(name)) {
                Text(if (busy) "Saving…" else "Save name")
            }
        },
        dismissButton = { TextButton(onClick = dismiss, enabled = !busy) { Text("Cancel") } })
}

@Composable
internal fun FriendMessageRow(friend: VisitPeer, open: () -> Unit) {
    val profile = friend.profile
    Surface(onClick = open, color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant) {
                key(profile.character, profile.appearance, profile.wardrobe) {
                    AndroidView(factory = { ctx ->
                        val who = profile.renderCharacter()
                        val wear = Wear(who).apply { decode(profile.wardrobe) }
                        CharacterPreviewView(ctx, who, animated = false, wardrobeOverride = wear).apply {
                            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                        }
                    }, modifier = Modifier.size(56.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(profile.displayName, style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (friend.unread > 0) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(friend.preview ?: "Send a visit", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (friend.unread > 0) Badge { Text(friend.unread.toString()) }
        }
    }
}
