package com.combo.monkeycompanion.visits

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.character.Wear
import com.combo.monkeycompanion.ui.CharacterPreviewView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

internal object VisitChatPresence {
    private var readers = 0
    val reading get() = readers > 0
    fun enter() { readers++ }
    fun leave() { readers = (readers - 1).coerceAtLeast(0) }
}

@Composable
internal fun FriendChats(
    openAi: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    initialPeer: String? = null,
    inviteCode: String? = null,
    close: (() -> Unit)? = null,
    openAppSettings: (() -> Unit)? = null,
    active: Boolean = true,
    canReplay: (() -> Boolean)? = null,
    homeStage: Boolean = false,
    initialSafety: Boolean = false,
) {
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val visible = active && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val client = remember(context) { VisitClient(context) }
    val scope = rememberCoroutineScope()
    val revision by VisitClient.chatsChanged.collectAsState()
    var home by remember { mutableStateOf<VisitHome?>(null) }
    var selected by remember(initialPeer) { mutableStateOf(initialPeer) }
    var screen by remember(inviteCode, initialPeer, initialSafety) {
        mutableStateOf(when {
            inviteCode != null -> "invite"
            initialSafety -> "safety"
            else -> ""
        })
    }
    var safetyPeer by remember { mutableStateOf<VisitProfile?>(null) }
    var safetyReturn by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }
    var savedName by remember { mutableStateOf(client.savedName) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    val friend = home?.peers?.firstOrNull { it.profile.handle == selected }?.profile

    fun attempt(task: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                task()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (failure: Exception) {
                error = if (failure is java.io.IOException && failure !is VisitServerException)
                    "Couldn’t reach Settai. Try again when you’re connected." else failure.message ?: "Try again."
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(revision) { if (client.registered) home = client.cachedChats() ?: home }
    LaunchedEffect(visible, refresh) {
        if (!visible) return@LaunchedEffect
        VisitClient.queueAvatarSync(context)
        while (true) {
            try {
                client.syncName()
                if (client.registered) home = client.syncChats()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (home == null && client.registered) error = "Couldn’t refresh chats."
            }
            delay(6_000)
        }
    }

    fun openSafety(profile: VisitProfile) {
        safetyPeer = profile
        safetyReturn = screen
        notice = null
        screen = "safety"
    }

    fun socialPage(page: String) {
        notice = null
        screen = if (client.registered) page else "invite"
    }

    fun back() {
        error = null
        notice = null
        when {
            screen == "safety" -> { screen = safetyReturn; safetyPeer = null; safetyReturn = "" }
            screen in setOf("find", "requests") -> screen = ""
            screen in setOf("privacy", "blocked") -> screen = "settings"
            screen.isNotEmpty() -> screen = ""
            selected != null -> selected = null
            else -> close?.invoke()
        }
    }

    if (!compact) BackHandler(screen.isNotEmpty() || selected != null) { back() }
    val reading = visible && friend != null && screen.isEmpty()
    DisposableEffect(reading) {
        if (reading) VisitChatPresence.enter()
        onDispose { if (reading) VisitChatPresence.leave() }
    }

    Surface(modifier, color = MaterialTheme.colorScheme.surface,
        shape = if (compact) RoundedCornerShape(22.dp) else RoundedCornerShape(0.dp),
        tonalElevation = if (compact) 6.dp else 0.dp) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                if (screen.isNotEmpty() || selected != null || close != null) {
                    TextButton(onClick = ::back) { Text(if (screen.isEmpty() && selected == null && compact) "Close" else "‹ Back") }
                }
                if (friend != null && screen.isEmpty()) ChatAvatar(friend, animated = true, modifier = Modifier.size(47.dp))
                Text(when (screen) {
                    "invite" -> "Invite a friend"
                    "settings" -> "Chat settings"
                    "find" -> "Find friends"
                    "requests" -> "Requests"
                    "privacy" -> "Discovery settings"
                    "blocked" -> "Blocked accounts"
                    "safety" -> (safetyPeer ?: friend)?.displayName ?: "Friend options"
                    else -> friend?.displayName ?: "Chats"
                }, Modifier.weight(1f).padding(horizontal = 6.dp), style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (selected == null && screen.isEmpty() && !compact) {
                    TextButton(onClick = { screen = "invite" }) { Text("Invite a friend") }
                    IconButton(onClick = { screen = "settings" }) { Icon(Icons.Default.Settings, "Settings") }
                }
                if (friend != null && screen.isEmpty()) {
                    PeerOptions(friend, ::openSafety)
                }
            }
            HorizontalDivider()
            error?.let { Text(it, Modifier.padding(horizontal = 16.dp, vertical = 6.dp), color = MaterialTheme.colorScheme.error) }
            notice?.let { Text(it, Modifier.padding(horizontal = 16.dp, vertical = 6.dp), color = MaterialTheme.colorScheme.primary) }

            when {
                screen.isNotEmpty() -> Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                    .padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val profile = home?.profile
                    when (screen) {
                        "find" -> FindFriends(client, busy, ::attempt, request = { person ->
                            attempt { notice = client.requestFriend(person.handle) }
                        }, safety = ::openSafety, privacy = { screen = "privacy" })
                        "requests" -> FriendRequests(client, busy, ::attempt,
                            changed = { home = client.syncChats(); notice = "Friend added" }, safety = ::openSafety)
                        "privacy" -> DiscoverySettings(client, busy, ::attempt)
                        "blocked" -> BlockedFriends(client, busy, ::attempt, ::openSafety)
                        "safety" -> {
                            val person = safetyPeer ?: friend
                            if (person == null) Text("Loading friend options…") else {
                                FriendSafety(person, person.handle in client.locallyBlocked(), busy,
                                    block = {
                                        attempt {
                                            client.block(person.handle, true)
                                            if (selected == person.handle) selected = null
                                            home = client.cachedChats() ?: home
                                            back()
                                            notice = "Account blocked"
                                        }
                                    },
                                    report = { reason ->
                                        attempt {
                                            client.report(person.handle, reason)
                                            back()
                                            notice = "Report sent"
                                        }
                                    })
                                if (!compact && friend?.handle == person.handle) {
                                    TextButton(enabled = !busy, onClick = { screen = "settings" }) { Text("Chat settings") }
                                }
                            }
                        }
                        "invite" -> {
                            var invite by remember(inviteCode) { mutableStateOf(inviteCode.orEmpty()) }
                            if (!client.registered) SetChatName(savedName, busy) { name ->
                                attempt {
                                    val first = !client.registered
                                    client.saveNameOnDevice(name)
                                    savedName = client.savedName
                                    client.syncName()
                                    if (first && client.registered && Build.VERSION.SDK_INT >= 33 && context is Activity &&
                                        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                                        requestChatNotifications(context)
                                    }
                                    refresh++
                                }
                            }
                            Button(onClick = { attempt { shareVisitInvite(context, client.inviteLink()) } },
                                enabled = client.registered && !busy) { Text("Share invite link") }
                            OutlinedTextField(invite, { invite = it.take(512) }, label = { Text("Paste invite link or code") },
                                modifier = Modifier.fillMaxWidth(), singleLine = true)
                            val code = visitInviteCode(invite)
                            if (code != null) Button(enabled = client.registered && !busy, onClick = {
                                attempt {
                                    val newFriend = client.redeem(code)
                                    home = client.syncChats()
                                    selected = newFriend.handle
                                    screen = ""
                                }
                            }) { Text("Connect") }
                        }
                        else -> {
                            SetChatName(savedName ?: profile?.displayName, busy) { name ->
                                attempt { client.saveNameOnDevice(name); savedName = client.savedName; client.syncName(); refresh++ }
                            }
                            var floating by remember { mutableStateOf(client.overlayEnabled) }
                            FloatingVisitsControls(floating) { client.overlayEnabled = it; floating = it }
                            TextButton(onClick = { requestChatNotifications(context) }) { Text("Message notifications") }
                            if (profile != null) {
                                TextButton(onClick = { screen = "privacy" }) { Text("Username and who can find me") }
                                TextButton(onClick = { screen = "blocked" }) { Text("Blocked accounts") }
                                ActionSettings(client, home?.peers.orEmpty(), busy, ::attempt)
                            }
                            if (openAppSettings != null) TextButton(onClick = openAppSettings) { Text("All Settai settings") }
                            if (friend != null) {
                                var confirming by remember(friend.handle) { mutableStateOf(false) }
                                TextButton(onClick = { confirming = true }, enabled = !busy) { Text("Disconnect ${friend.displayName}") }
                                if (confirming) AlertDialog(onDismissRequest = { confirming = false }, title = { Text("Disconnect ${friend.displayName}?") },
                                    confirmButton = { TextButton(onClick = {
                                        confirming = false
                                        attempt { client.disconnect(friend.handle); home = client.syncChats(); selected = null; screen = "" }
                                    }) { Text("Disconnect") } },
                                    dismissButton = { TextButton(onClick = { confirming = false }) { Text("Cancel") } })
                            }
                        }
                    }
                }
                friend != null -> key(friend.handle) {
                    ChatThread(client, friend, visible, busy, ::attempt, Modifier.weight(1f), canReplay)
                }
                selected != null -> Box(Modifier.fillMaxSize().padding(16.dp)) {
                    if (home != null) Text("This friend is unavailable.") else Text("Loading chat…")
                }
                else -> LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 6.dp)) {
                    if (homeStage) {
                        item("stage") {
                            HomeStage(home?.profile, !busy) { status ->
                                if (!client.registered) screen = "invite" else attempt {
                                    client.setStatus(status)
                                    home = home?.let { it.copy(profile = it.profile.copy(status = status)) }
                                    home = client.syncChats()
                                }
                            }
                        }
                        item("friend-stage") {
                            FriendsOnStage(home?.peers.orEmpty(), open = { selected = it.handle; notice = null }, safety = ::openSafety)
                        }
                        item("social-tabs") {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { socialPage("find") }) { Text("Find friends") }
                                OutlinedButton(onClick = { socialPage("requests") }) { Text("Requests") }
                            }
                            HorizontalDivider(Modifier.padding(horizontal = 14.dp))
                        }
                    }
                    item("ai") {
                        val character = CharacterRegistry.current
                        FriendMessageRow(VisitPeer(VisitProfile("ai", character.id, "${character.name} (AI)"), 0, 0, "Companion chat"), open = openAi)
                    }
                    items(home?.peers.orEmpty(), key = { it.profile.handle }) { peer ->
                        FriendMessageRow(peer, safety = ::openSafety) { error = null; notice = null; selected = peer.profile.handle }
                    }
                    if (home?.peers.isNullOrEmpty()) item {
                        Text(if (compact) "Invite friends from Chats in Settai." else "Invite a friend to start chatting.",
                            Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun SetChatName(saved: String?, busy: Boolean, save: (String) -> Unit) {
    var draft by remember(saved) { mutableStateOf(saved.orEmpty()) }
    VisitNameField(draft, { draft = it }, !busy)
    if (draft.trim() != saved && validVisitName(draft)) {
        Button(onClick = { save(draft) }, enabled = !busy) { Text("Save name") }
    }
}

@Composable
private fun ActionSettings(client: VisitClient, peers: List<VisitPeer>, busy: Boolean, attempt: (suspend () -> Unit) -> Unit) {
    var saved by remember { mutableStateOf<VisitActionSettings?>(null) }
    var draft by remember { mutableStateOf<VisitActionSettings?>(null) }
    LaunchedEffect(client) {
        attempt { client.actionSettings().also { saved = it; draft = it } }
    }
    val current = draft ?: return
    Text("Friends can send actions", style = MaterialTheme.typography.titleMedium)
    for ((mode, label) in listOf("everyone" to "Everyone", "chosen" to "Chosen friends", "off" to "Off")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = current.mode == mode, onClick = { draft = current.copy(mode = mode) })
            Text(label)
        }
    }
    if (current.mode == "chosen") peers.forEach { peer ->
        val handle = peer.profile.handle
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(handle in current.chosen, onCheckedChange = {
                draft = current.copy(chosen = if (it) current.chosen + handle else current.chosen - handle)
            })
            Text(peer.profile.displayName)
        }
    }
    if (saved != current) Button(enabled = !busy, onClick = {
        attempt { client.actionSettings(current).also { saved = it; draft = it } }
    }) { Text("Save action settings") }
}

@Composable
private fun ChatThread(
    client: VisitClient, peer: VisitProfile, visible: Boolean, busy: Boolean,
    attempt: (suspend () -> Unit) -> Unit, modifier: Modifier, canReplay: (() -> Boolean)?,
) {
    val revision by VisitClient.chatsChanged.collectAsState()
    var messages by remember { mutableStateOf<List<VisitMessage>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var nonce by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var replay by remember { mutableStateOf<VisitMessage?>(null) }
    LaunchedEffect(revision, visible) {
        messages = client.cachedThread(peer.handle)
        val unread = messages.lastOrNull { it.sender == peer.handle && !it.read }
        if (visible && unread != null) {
            try {
                client.markChatRead(peer.handle, unread.id)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                // Local read state and the pending server receipt survive an offline reply.
            }
        }
    }
    fun sendKind(kind: VisitKind) {
        val actionNonce = UUID.randomUUID().toString()
        attempt { client.send(peer.handle, "", actionNonce, kind) }
    }
    Column(modifier.fillMaxWidth()) {
        val playing = replay
        if (playing != null) {
            key(playing.id) {
                val context = LocalContext.current
                val probe = remember(context) { VisitScreenProbe(context, { false }, { false }) }
                AndroidView(factory = { ctx ->
                    VisitActorView(ctx, playing, if (playing.sender == peer.handle) peer.displayName else "You",
                        allowed = { visible && (canReplay?.invoke() ?:
                            (visitPresentation(true, probe.situation(ignoreInbox = true)) == VisitPresentation.VISIT)) },
                        onDeparted = { replay = null }).apply { setOnClickListener { replay = null } }
                }, modifier = Modifier.fillMaxWidth().height(175.dp))
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), reverseLayout = true,
            contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            items(messages.asReversed(), key = { it.id }) { message ->
                val incoming = message.sender == peer.handle
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (incoming) Arrangement.Start else Arrangement.End) {
                    if (incoming) ChatAvatar(VisitProfile(peer.handle, message.character, peer.displayName, message.appearance, message.wardrobe),
                        modifier = Modifier.padding(end = 6.dp).size(34.dp))
                    Surface(Modifier.widthIn(max = 310.dp).weight(1f, fill = false), shape = RoundedCornerShape(14.dp),
                        color = if (incoming) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primaryContainer) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) {
                            Text(if (message.kind.isAction) "${if (incoming) peer.displayName else "You"} sent ${message.kind.actionLabel}" else message.text)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (message.sent > 0) Text(chatTime(message.sent), style = MaterialTheme.typography.labelSmall)
                                if (message.kind.isAction) TextButton(onClick = { replay = message }) { Text("Replay") }
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VisitKind.quick.forEach { kind -> AssistChip(onClick = { sendKind(kind) }, label = { Text(kind.label) }, enabled = !busy) }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VisitKind.actions.forEach { kind -> AssistChip(onClick = { sendKind(kind) }, label = { Text(kind.actionLabel) }, enabled = !busy) }
        }
        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(draft, { draft = it.take(500); nonce = UUID.randomUUID().toString() },
                modifier = Modifier.weight(1f), placeholder = { Text("Message") }, maxLines = 3, enabled = !busy)
            TextButton(enabled = draft.isNotBlank() && !busy, onClick = {
                val text = draft
                val id = nonce
                attempt { client.send(peer.handle, text, id); draft = ""; nonce = UUID.randomUUID().toString() }
            }) { Text("Send") }
        }
    }
}

@Composable
internal fun ChatAvatar(profile: VisitProfile, modifier: Modifier, animated: Boolean = false) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant, modifier = modifier) {
        key(profile.character, profile.appearance, profile.wardrobe, animated) {
            AndroidView(factory = { context ->
                val who = if (profile.handle == "ai") CharacterRegistry.current else profile.renderCharacter()
                CharacterPreviewView(context, who, animated = animated, wardrobeOverride = Wear(who).apply { decode(profile.wardrobe) })
            }, modifier = Modifier.fillMaxSize())
        }
    }
}

internal fun chatTime(sent: Long): String =
    android.text.format.DateUtils.getRelativeTimeSpanString(sent, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS).toString()

private fun requestChatNotifications(context: Context) {
    if (Build.VERSION.SDK_INT >= 33 && context is Activity &&
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
        context.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 419)
    } else {
        context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
    }
}
