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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.coroutines.launch
import java.util.UUID

internal object VisitChatPresence {
    private var readers = 0
    private var browsers = 0
    var mainBanner = false
    val reading get() = readers > 0
    /** v10.57: Home (Playground) or Friends is on screen: messages show there (cloud / chat stage), not as overlay visits. */
    val browsing get() = browsers > 0
    fun enter() { readers++ }
    fun leave() { readers = (readers - 1).coerceAtLeast(0) }
    fun enterBrowsing() { browsers++ }
    fun leaveBrowsing() { browsers = (browsers - 1).coerceAtLeast(0) }
}

@Composable
internal fun FriendChats(
    openAi: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    initialPeer: String? = null,
    inviteCode: String? = null,
    close: (() -> Unit)? = null,
    active: Boolean = true,
    canReplay: (() -> Boolean)? = null,
    homeStage: Boolean = false,
    initialSafety: Boolean = false,
    initialSection: String? = null,
    friendsOnly: Boolean = false,
    showRootHeader: Boolean = true,
    openFriendsTab: (() -> Unit)? = null,
    changeBrain: (() -> Unit)? = null,
    openPlayTab: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val visible = active && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val client = remember(context) { VisitClient(context) }
    val scope = rememberCoroutineScope()
    val revision by VisitClient.chatsChanged.collectAsState()
    var home by remember { mutableStateOf<VisitHome?>(null) }
    var selected by remember(initialPeer) { mutableStateOf(initialPeer) }
    var screen by remember(inviteCode, initialPeer, initialSafety, initialSection) {
        mutableStateOf(when {
            inviteCode != null -> "invite"
            initialSafety || initialSection == "safety" -> "safety"
            initialSection == "invite" -> "invite"
            initialSection == "requests" || initialSection == "activity" -> "activity"
            else -> ""
        })
    }
    var findReturn by remember { mutableStateOf("") }
    var safetyPeer by remember { mutableStateOf<VisitProfile?>(null) }
    var safetyReturn by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }
    var banner by remember { mutableStateOf<VisitPeer?>(null) }
    var savedName by remember { mutableStateOf(client.savedName) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    // v10.57: Home shows the Playground; a toggle switches to the plain list (remembered on this phone)
    val prefs = remember(context) { context.getSharedPreferences("settai_friend_visits", 0) }
    var listMode by remember { mutableStateOf(prefs.getBoolean("home_list", false)) }
    LaunchedEffect(listMode) { prefs.edit().putBoolean("home_list", listMode).apply() }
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
                error = if (!client.configured) "Friends aren’t switched on in this version yet." else if (failure is java.io.IOException && failure !is VisitServerException)
                    "Couldn’t reach PopPal. Try again when you’re connected." else failure.message ?: "Try again."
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
                if (client.registered) {
                    val snapshot = client.syncChats()
                    home = snapshot
                    val onPlayground = homeStage && !listMode && selected == null && screen.isEmpty()
                    val arrived = client.presentInApp(snapshot, selected.takeIf { screen.isEmpty() }, showAll = onPlayground)
                    if (!onPlayground && arrived != null) banner = arrived
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (home == null && client.registered) error = "Couldn’t refresh chats."
            }
            delay(6_000)
        }
    }

    LaunchedEffect(banner) {
        if (banner != null) { delay(5_000); banner = null }
    }

    fun openSafety(profile: VisitProfile) {
        safetyPeer = profile
        safetyReturn = screen
        notice = null
        screen = "safety"
    }

    fun socialPage(page: String) {
        notice = null
        screen = page
    }

    suspend fun registerName(name: String) {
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

    fun back() {
        error = null
        notice = null
        when {
            screen == "safety" -> { screen = safetyReturn; safetyPeer = null; safetyReturn = "" }
            screen == "find" -> screen = findReturn
            screen.isNotEmpty() -> {
                if (initialSection == screen && close != null) close() else screen = ""
            }
            selected != null -> selected = null
            else -> close?.invoke()
        }
    }

    if (!compact) BackHandler(screen.isNotEmpty() || selected != null) { back() }
    val reading = visible && friend != null && screen.isEmpty()
    val browsing = visible && !compact
    DisposableEffect(browsing) {
        if (browsing) VisitChatPresence.enterBrowsing()
        onDispose { if (browsing) VisitChatPresence.leaveBrowsing() }
    }
    DisposableEffect(reading) {
        if (reading) VisitChatPresence.enter()
        onDispose { if (reading) VisitChatPresence.leave() }
    }

    Surface(modifier, color = MaterialTheme.colorScheme.surface,
        shape = if (compact) RoundedCornerShape(22.dp) else RoundedCornerShape(0.dp),
        tonalElevation = if (compact) 6.dp else 0.dp) {
        Column(Modifier.fillMaxSize()) {
            if (showRootHeader || selected != null || screen.isNotEmpty() || close != null) Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                if (screen.isNotEmpty() || selected != null || close != null) {
                    if (screen.isEmpty() && selected == null && compact) TextButton(onClick = ::back) { Text("Close") }
                    else IconButton(onClick = ::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                }
                if (friend != null && screen.isEmpty()) ChatAvatar(friend, animated = true, modifier = Modifier.size(47.dp))
                Text(when (screen) {
                    "invite" -> "Invite a friend"
                    "disconnect" -> "Disconnect friend"
                    "find" -> "Find friends"
                    "requests" -> "Requests"
                    "activity" -> "Activity"
                    "safety" -> (safetyPeer ?: friend)?.displayName ?: "Friend options"
                    else -> friend?.displayName ?: "Chats"
                }, Modifier.weight(1f).padding(horizontal = 6.dp), style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (selected == null && screen.isEmpty() && !compact) {
                    TextButton(onClick = { socialPage("requests") }) { Text("Requests") }
                    FilledTonalButton(onClick = { screen = "invite"; notice = null }) { Text("Invite") }
                }
                if (friend != null && screen.isEmpty()) {
                    PeerOptions(friend, ::openSafety)
                }
            }
            HorizontalDivider()
            banner?.let { peer ->
                FriendVisitBanner(peer) { banner = null; screen = ""; selected = peer.profile.handle }
            }
            error?.let { Text(it, Modifier.padding(horizontal = 16.dp, vertical = 6.dp), color = MaterialTheme.colorScheme.error) }
            notice?.let { Text(it, Modifier.padding(horizontal = 16.dp, vertical = 6.dp), color = MaterialTheme.colorScheme.primary) }

            when {
                screen.isNotEmpty() -> Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                    .padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (screen) {
                        "find" -> FindFriends(client, busy, ::attempt, request = { person ->
                            attempt { notice = client.requestFriend(person.handle) }
                        }, safety = ::openSafety, privacy = {
                            context.startActivity(Intent(context, com.combo.monkeycompanion.ui.SettingsActivity::class.java)
                                .putExtra("settai_settings_section", "profile"))
                        })
                        "requests" -> FriendRequests(client, busy, ::attempt,
                            changed = { home = client.syncChats(); notice = "Friend added" }, safety = ::openSafety)
                        "activity" -> ActivityPage(client, home, busy, ::attempt,
                            changed = { home = client.syncChats(); notice = "Friend added" }, safety = ::openSafety,
                            open = { screen = ""; selected = it.handle })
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
                                    TextButton(enabled = !busy, onClick = { screen = "disconnect" }) { Text("Disconnect friend") }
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
                            if (client.registered) TextButton(enabled = !busy, onClick = {
                                findReturn = "invite"
                                screen = "find"
                                notice = null
                            }) { Text("Find friends by username or college") }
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
                        "disconnect" -> {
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
                    ChatThread(client, friend, visible, busy, ::attempt, Modifier.weight(1f), canReplay, compact)
                }
                selected != null -> Box(Modifier.fillMaxSize().padding(16.dp)) {
                    if (home != null) Text("This friend is unavailable.") else Text("Loading chat…")
                }
                homeStage && !listMode -> Column(Modifier.weight(1f)) {
                    GettingStarted(home,
                        openStudio = { context.startActivity(android.content.Intent(context, com.combo.monkeycompanion.ui.CompanionStudioActivity::class.java)) },
                        addFriend = { openFriendsTab?.invoke() ?: run { findReturn = ""; screen = "find" } },
                        openFriend = { selected = it.handle }, openPlay = openPlayTab)
                    Playground(home, client.registered, !busy, openAi = openAi, changeBrain = changeBrain,
                        open = { error = null; notice = null; selected = it.handle },
                        send = { friend, kind, note ->
                            val id = UUID.randomUUID().toString()
                            attempt { client.send(friend.handle, note, id, kind); notice = "${kind.icon} sent to ${friend.displayName}" }
                        },
                        setStatus = { status ->
                            attempt {
                                client.setStatus(status)
                                home = home?.let { it.copy(profile = it.profile.copy(status = status)) }
                                home = client.syncChats()
                            }
                        },
                        invite = { openFriendsTab?.invoke() ?: run { findReturn = ""; screen = "find" } },
                        safety = ::openSafety, showList = { listMode = true }, modifier = Modifier.fillMaxSize())
                }
                else -> LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 6.dp)) {
                    if (homeStage) item("toggle") { PlaygroundToggle(listMode) { listMode = it } }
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
                    }
                    if (friendsOnly) item("friends-top") {
                        // v10.115: the Friends page (opened from the people + button on Home): add a friend first
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FriendsTop(client, home, busy, ::attempt, savedName, register = { registerName(it) },
                                changed = { home = client.syncChats() }, safety = ::openSafety, notice = { notice = it },
                                share = { username -> sharePopPal(context, username) })
                            if (client.registered) Text("My friends (${home?.peers.orEmpty().size})",
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (!friendsOnly) item("ai") {
                        val character = CharacterRegistry.current
                        FriendMessageRow(VisitPeer(VisitProfile("ai", character.id, "${character.name} (AI)"), 0, 0, "Companion chat"), extra = { AiChatMenu(changeBrain) }, open = openAi)
                    }
                    items(home?.peers.orEmpty(), key = { it.profile.handle }) { peer ->
                        val row = if (friendsOnly) peer.copy(
                            preview = listOfNotNull(characterName(peer.profile), peer.profile.status?.label,
                                "ends tonight".takeIf { FireStreak.SHOWN && streakEndsTonight(peer) },
                                peer.streak.takeIf { FireStreak.SHOWN && it > 0 }?.let { "$it-day streak" })
                                .joinToString(" · ").ifEmpty { null },
                            previewAt = 0,
                        ) else peer
                        FriendMessageRow(row, safety = ::openSafety) { error = null; notice = null; selected = peer.profile.handle }
                    }
                    if (home?.peers.isNullOrEmpty() && (!friendsOnly || client.registered)) item {
                        Text(when {
                            compact -> "Add friends from the people button on PopPal's Home."
                            friendsOnly -> "No friends yet. Search their username above."
                            else -> "Add a friend with the people button at the top to start chatting."
                        }, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (friendsOnly && client.registered) item("invite-link") {
                        TextButton(onClick = { screen = "invite"; notice = null }, modifier = Modifier.padding(horizontal = 8.dp)) {
                            Text("Have an invite link or code? Paste it here")
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SetChatName(saved: String?, busy: Boolean, save: (String) -> Unit) {
    var draft by remember(saved) { mutableStateOf(saved.orEmpty()) }
    VisitNameField(draft, { draft = it }, !busy)
    if (draft.trim() != saved && validVisitName(draft)) {
        Button(onClick = { save(draft) }, enabled = !busy) { Text("Save name") }
    }
}

@Composable
internal fun ActionSettings(client: VisitClient, peers: List<VisitPeer>, busy: Boolean, attempt: (suspend () -> Unit) -> Unit) {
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
    attempt: (suspend () -> Unit) -> Unit, modifier: Modifier, canReplay: (() -> Boolean)?, compact: Boolean = false,
) {
    val context = LocalContext.current
    val revision by VisitClient.chatsChanged.collectAsState()
    val stageScope = rememberCoroutineScope()
    var messages by remember { mutableStateOf<List<VisitMessage>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var nonce by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var replay by remember { mutableStateOf<VisitMessage?>(null) }
    var replayProgress by remember { mutableFloatStateOf(0f) }
    var surpriseSheetOpen by remember { mutableStateOf(false) }
    var guestHint by remember { mutableStateOf<Pair<String, String>?>(null) }
    LaunchedEffect(guestHint) { if (guestHint != null) { delay(7_000); guestHint = null } }
    var goodMorningOpen by remember { mutableStateOf(false) }
    var goodMorningRev by remember { mutableIntStateOf(0) }
    val messageList = rememberLazyListState()
    var missedAction by remember(peer.handle) { mutableStateOf<VisitMessage?>(null) }
    LaunchedEffect(revision) {
        messages = client.cachedThread(peer.handle)
    }
    // v10.82.3: a new message (yours always; theirs when you're already at the bottom) scrolls into view by itself.
    // The list is keyed, so without this it kept its old place and the new line landed just below the screen.
    val newestId = messages.lastOrNull()?.id
    LaunchedEffect(newestId, messages.size) {
        val newest = messages.lastOrNull() ?: return@LaunchedEffect
        if (newest.sender != peer.handle || messageList.firstVisibleItemIndex <= 2) {
            runCatching { messageList.animateScrollToItem(0) }
        }
    }
    LaunchedEffect(visible, peer.handle, messages) {
        if (!visible) return@LaunchedEffect
        VisitNotifications.clear(context, peer.handle)
        val unread = messages.filter { it.sender == peer.handle && !it.read }
        if (unread.isEmpty()) return@LaunchedEffect
        if (missedAction == null) {
            val reversed = messages.asReversed()
            val hiddenSurprise = unread.lastOrNull { m ->
                (m.kind.isAction || m.kind.isGift) && reversed.indexOfFirst { it.id == m.id } > 2
            }
            if (hiddenSurprise != null) missedAction = hiddenSurprise
        }
        try {
            client.markChatRead(peer.handle, unread.map { it.id })
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            // The device keeps the read receipt while offline.
        }
    }
    // v10.57 comic chat: both characters stand on a stage under the messages and react to the newest one
    var friendState by remember(peer.handle) { mutableStateOf(peer.status.pose()) }
    var myState by remember(peer.handle) { mutableStateOf(com.combo.monkeycompanion.brain.MonkeyState.IDLE) }
    var lastSeen by remember(peer.handle) { mutableStateOf(-1L) }
    val probe = remember(context) { VisitScreenProbe(context, { false }, { false }) }
    val canPlay by rememberUpdatedState<() -> Boolean> {
        visible && (canReplay?.invoke() ?: (visitPresentation(true, probe.situation(ignoreInbox = true)) == VisitPresentation.VISIT))
    }
    LaunchedEffect(visible, replay?.id, messages) {
        if (!visible || replay != null) return@LaunchedEffect
        val pending = messages.filter {
            it.sender == peer.handle && it.kind.isAction && !it.kind.askBeforeShow && it.delivery.canPlayOnStage
        }
        if (pending.isEmpty()) return@LaunchedEffect
        while (!canPlay()) delay(300)
        for (action in pending) {
            if (kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                client.claimStage(action.id).also { if (it) { replayProgress = 0f; replay = action } }
            }) break
        }
    }
    LaunchedEffect(messages, visible) {
        if (!visible) return@LaunchedEffect
        val newest = messages.lastOrNull() ?: return@LaunchedEffect
        if (lastSeen == -1L) { lastSeen = newest.id; return@LaunchedEffect }   // opening the chat: no replay of history
        if (newest.id == lastSeen) return@LaunchedEffect
        lastSeen = newest.id
        val incoming = newest.sender == peer.handle
        if (incoming) {
            friendState = newest.reaction()
        } else myState = newest.reaction()
        delay(3_500)
        friendState = peer.status.pose()
        myState = com.combo.monkeycompanion.brain.MonkeyState.IDLE
    }
    // v10.82.4: a gift / proposal that fails stays in the chat as "Not sent" with the reason and a Retry button
    var failedSends by remember(peer.handle) { mutableStateOf<List<FailedSend>>(emptyList()) }
    var sendingKind by remember { mutableStateOf(false) }
    fun sendKind(kind: VisitKind, note: String = "") {
        if (kind == VisitKind.TEXT || (!kind.isGift && !kind.isAction)) {
            val actionNonce = UUID.randomUUID().toString()
            attempt { client.send(peer.handle, note, actionNonce, kind) }
            return
        }
        if (sendingKind) return
        sendingKind = true
        val actionNonce = UUID.randomUUID().toString()
        stageScope.launch {
            try {
                client.send(peer.handle, note, actionNonce, kind)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (failure: Exception) {
                val reason = sendFailureReason(failure, kind, client.configured)
                failedSends = failedSends + FailedSend(System.nanoTime(), kind, note, reason)
                android.widget.Toast.makeText(context, "Not sent: $reason", android.widget.Toast.LENGTH_LONG).show()
            } finally {
                sendingKind = false
            }
        }
    }
    Box(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxSize()) {
            missedAction?.let { missed ->
                Surface(
                    onClick = {
                        val idx = messages.asReversed().indexOfFirst { it.id == missed.id }
                        if (idx >= 0) stageScope.launch { runCatching { messageList.animateScrollToItem(idx + failedSends.size) } }
                        missedAction = null
                    },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp).align(Alignment.CenterHorizontally),
                ) {
                    Row(
                        Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            "Missed: ${missed.displayActionLabel()} · Jump ↑",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        TextButton(onClick = { missedAction = null }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                            Text("×")
                        }
                    }
                }
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = messageList, reverseLayout = true,
                contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                items(failedSends.asReversed(), key = { "failed-${it.key}" }) { failed ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Surface(Modifier.widthIn(max = 310.dp), shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.errorContainer) {
                            Column(Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) {
                                Text("⚠️ Not sent: ${failed.kind.actionLabel}", fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onErrorContainer)
                                if (failed.note.isNotBlank()) Text("“${failed.note}”", style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer)
                                Text(failed.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(enabled = !sendingKind, onClick = {
                                        failedSends = failedSends.filterNot { it.key == failed.key }
                                        sendKind(failed.kind, failed.note)
                                    }) { Text("Retry") }
                                    TextButton(onClick = { replayProgress = 0f; replay = VisitMessage(-failed.key, "me",
                                        CharacterRegistry.current.id, failed.note.ifEmpty { failed.kind.actionLabel }, failed.kind) }) { Text("Preview") }
                                    TextButton(onClick = { failedSends = failedSends.filterNot { it.key == failed.key } }) { Text("Remove") }
                                }
                            }
                        }
                    }
                }
                items(messages.asReversed(), key = { it.id }) { message ->
                    val incoming = message.sender == peer.handle
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (incoming) Arrangement.Start else Arrangement.End) {
                        if (incoming) ChatAvatar(VisitProfile(peer.handle, message.character, peer.displayName, message.appearance, message.wardrobe),
                            modifier = Modifier.padding(end = 6.dp).size(34.dp))
                        Surface(Modifier.widthIn(max = 310.dp).weight(1f, fill = false), shape = RoundedCornerShape(20.dp),
                            shadowElevation = if (incoming) 1.dp else 0.dp,
                            color = if (message.kind.isGift) MaterialTheme.colorScheme.secondaryContainer
                                else if (message.kind.isAction) MaterialTheme.colorScheme.tertiaryContainer
                                else if (incoming) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.primaryContainer) {
                            Column(Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) {
                                // v10.116: a power stays a surprise until it is watched, then says what it was ("Natya: Rain dance")
                                val unopened = message.kind.isSurprise && incoming && message.delivery.canPlayOnStage
                                Text(
                                    if (unopened) "🎁 A surprise from ${peer.displayName}"
                                    else if (message.kind.isSurprise) "${if (incoming) "" else "You sent "}${message.surpriseTitle()}"
                                    else if (message.kind.isAction) "${if (incoming) peer.displayName else "You"} sent ${message.displayActionLabel()}"
                                    else message.text,
                                    fontWeight = if (message.kind.isGift || message.kind == VisitKind.UNKNOWN) FontWeight.SemiBold else FontWeight.Normal,
                                )
                                message.giftNote()?.let { note ->
                                    Text("“$note”", style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                                message.updateHint()?.let { hint ->
                                    Text(hint, style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (message.sent > 0) Text(chatTime(message.sent), style = MaterialTheme.typography.labelSmall)
                                    if (!incoming) ReceiptMark(message.receipt)
                                    if (message.kind.isAction) TextButton(onClick = {
                                        if (incoming && message.delivery.canPlayOnStage) {
                                            stageScope.launch { runCatching { client.claimStage(message.id) } }
                                        }
                                        replayProgress = 0f
                                        replay = message
                                    }) {
                                        Text(if (message.kind.askBeforeShow && incoming && message.delivery.canPlayOnStage) "Open ✨" else "Replay")
                                    }
                                    if ((message.kind.isGift || message.kind == VisitKind.UNKNOWN) && incoming) {
                                        TextButton(enabled = !busy, contentPadding = PaddingValues(horizontal = 6.dp), onClick = { sendKind(VisitKind.HEART) }) { Text("❤️") }
                                        TextButton(enabled = !busy, contentPadding = PaddingValues(horizontal = 6.dp), onClick = { sendKind(VisitKind.SMILE) }) { Text("😊") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow).padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                val stage = if (compact) 72.dp else 104.dp
                val playing = replay
                val actsForFriend = playing?.sender == peer.handle
                val own = VisitProfile("me", CharacterRegistry.current.id, "You")
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (actingOnStage(playing, actsForFriend)) StageActor(checkNotNull(playing), peer.displayName, canPlay,
                        Modifier.fillMaxWidth().height(stage), onProgress = { activeFx, p -> replayProgress = if (activeFx) p else 0f }) {
                        // v10.118: after a guest star you don't have yet, a small card says how close you are to it
                        playing?.takeIf { it.guestId != null }?.let { m ->
                            val ch = m.showCharacter(); val pw = VisitPowerShow.powerFor(ch, m.showPowerId())
                            if (pw != null && !Stars.powerOpen(context, ch, pw)) guestHint = ch.id to pw.id
                        }
                        replayProgress = 0f; replay = null
                    }
                    else LivingCharacter(peer, friendState, Modifier.size(stage))
                    Text(peer.displayName, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (actingOnStage(playing, !actsForFriend)) StageActor(checkNotNull(playing), "You", canPlay,
                        Modifier.fillMaxWidth().height(stage), onProgress = { activeFx, p -> replayProgress = if (activeFx) p else 0f }) {
                        replayProgress = 0f; replay = null
                    }
                    else LivingCharacter(own, myState, Modifier.size(stage), me = true)
                    Text("You", style = MaterialTheme.typography.labelSmall)
                }
            }
            guestHint?.let { (id, powerId) ->
                Surface(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("That was ${Stars.powerName(id, powerId)}.", fontWeight = FontWeight.SemiBold)
                            val ch = com.combo.monkeycompanion.character.CharacterRegistry.byId(id)
                            val pw = ch?.let { c -> Stars.powersOf(c).firstOrNull { it.id == powerId } }
                            Text((if (ch != null && pw != null) Stars.powerLockLine(context, ch, pw) else null)?.let { "Locked for you: $it. One power also opens free every day." }
                                ?: "Send one back!", style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { guestHint = null; surpriseSheetOpen = true }) { Text("Send a surprise back") }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VisitKind.quick.forEach { kind ->
                        AssistChip(onClick = { sendKind(kind) }, label = { Text(kind.label) }, enabled = !busy)
                    }
                }
                FilledTonalButton(onClick = { surpriseSheetOpen = true }, enabled = !busy,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                    Text("🎁 Surprise")
                }
                // v10.108 the daily good-morning visit to this friend
                FilledTonalButton(onClick = { goodMorningOpen = true }, enabled = !busy,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                    Text(goodMorningLabel(peer.handle, goodMorningRev), maxLines = 1)
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (LocalActivityResultRegistryOwner.current != null) SpeechToText(enabled = !busy) { heard ->
                    draft = (if (draft.isBlank()) heard else "$draft $heard").take(500); nonce = UUID.randomUUID().toString()
                }
                OutlinedTextField(draft, { draft = it.take(500); nonce = UUID.randomUUID().toString() },
                    modifier = Modifier.weight(1f), placeholder = { Text("Message") }, maxLines = 3, enabled = !busy)
                TextButton(enabled = draft.isNotBlank() && !busy, onClick = {
                    val text = draft
                    val id = nonce
                    attempt { client.send(peer.handle, text, id); draft = ""; nonce = UUID.randomUUID().toString() }
                }) { Text("Send") }
            }
        }
        val activeReplay = replay
        if (activeReplay != null && activeReplay.kind.fullScreenFx && replayProgress > 0f) {
            key(activeReplay.id) {
                AndroidView(
                    factory = { ctx -> VisitFullScreenFxView(ctx, activeReplay) },
                    update = { it.updateProgress(replayProgress) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        if (goodMorningOpen) GoodMorningDialog(peer.handle, peer.displayName) { changed ->
            goodMorningOpen = false
            if (changed) goodMorningRev++
        }
        // v10.116: in the app the Surprise button opens the same tabs as Play with this friend chosen; the floating
        // popup keeps its compact sheet
        if (surpriseSheetOpen && !compact) {
            SurpriseSheet(peer, enabled = !busy, close = { surpriseSheetOpen = false }) { kind, note -> sendKind(kind, note) }
        } else if (surpriseSheetOpen) {
            SendSurpriseSheet(
                friend = peer,
                enabled = !busy,
                compact = compact,
                close = { surpriseSheetOpen = false },
                // v10.82.2: preview plays it on your own stage (the "You" side), nothing is sent
                preview = { kind, note ->
                    replayProgress = 0f
                    // v10.90.8: your own look (custom bodies too) and, for a Superpower, the power you picked
                    val look = runCatching { client.selectedAppearance() }.getOrNull()
                    val power = if (kind == VisitKind.POWER) VisitPowerShow.cleanId(note) else null
                    replay = VisitMessage(-System.currentTimeMillis(), "me", look?.character ?: CharacterRegistry.current.id,
                        if (power != null) kind.actionLabel else note.ifEmpty { kind.actionLabel }, kind,
                        appearance = look?.custom, wardrobe = look?.wardrobe, sent = System.currentTimeMillis(), power = power)
                },
                send = { kind, note -> sendKind(kind, note) },
            )
        }
    }
}

private fun actingOnStage(playing: VisitMessage?, actor: Boolean) = playing != null && actor

internal data class FailedSend(val key: Long, val kind: VisitKind, val note: String, val reason: String)

/** Plain words for why a gift / proposal didn't go. */
internal fun sendFailureReason(failure: Exception, kind: VisitKind, configured: Boolean): String = when {
    !configured -> "Friends aren't switched on in this version."
    failure is VisitServerException && failure.status == 400 && kind.isProposal ->
        "The PopPal server doesn't know proposals yet (it needs the server update)."
    failure is VisitServerException && failure.status == 403 -> failure.message ?: "Your friend has turned these off."
    failure is VisitServerException && failure.status == 429 -> "Too many surprises in a minute. Wait a moment and retry."
    failure is VisitServerException -> failure.message?.takeIf { it.isNotBlank() } ?: "The server said no."
    failure is java.io.IOException -> "Couldn't reach PopPal. Check your internet."
    else -> failure.message ?: "Something went wrong."
}

@Composable
internal fun StageActor(
    message: VisitMessage,
    name: String,
    allowed: () -> Boolean,
    modifier: Modifier,
    onProgress: (Boolean, Float) -> Unit = { _, _ -> },
    done: () -> Unit,
) {
    val currentAllowed by rememberUpdatedState(allowed)
    val onDone by rememberUpdatedState(done)
    val currentProgress by rememberUpdatedState(onProgress)
    key(message.id) {
        AndroidView(factory = { context ->
            VisitActorView(
                context = context,
                message = message,
                senderName = name,
                allowed = { currentAllowed() },
                onDeparted = { onDone() },
                onStage = true,
                onRevealProgress = { activeFx, p -> currentProgress(activeFx, p) },
            ).apply { setOnClickListener { onDone() } }
        }, modifier = modifier)
    }
}

@Composable
internal fun FriendVisitBanner(peer: VisitPeer, open: () -> Unit) {
    Surface(onClick = open, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(16.dp)) {
        ListItem(headlineContent = { Text(peer.profile.displayName) },
            supportingContent = { Text(peer.unreadPreview ?: "New PopPal message", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingContent = { ChatAvatar(peer.profile, Modifier.size(36.dp)) },
            colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent))
    }
}

@Composable
internal fun ChatAvatar(profile: VisitProfile, modifier: Modifier, animated: Boolean = false) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant, modifier = modifier) {
        key(profile.character, profile.appearance, profile.wardrobe, animated) {
            AndroidView(factory = { context ->
                val who = if (profile.handle == "ai") CharacterRegistry.current else profile.renderCharacter()
                val wear = if (profile.handle == "ai") CharacterRegistry.wear(who)
                    else Wear(who).apply { decode(profile.wardrobe) }
                CharacterPreviewView(context, who, animated = animated, wardrobeOverride = wear)
            }, modifier = Modifier.fillMaxSize())
        }
    }
}

internal fun chatTime(sent: Long): String =
    android.text.format.DateUtils.getRelativeTimeSpanString(sent, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS).toString()

internal fun requestChatNotifications(context: Context) {
    if (Build.VERSION.SDK_INT >= 33 && context is Activity &&
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
        context.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 419)
    } else {
        context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
    }
}

/** v10.57: Playground / List switch at the top of Home. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReceiptMark(receipt: VisitReceipt) {
    val color = if (receipt == VisitReceipt.READ) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurfaceVariant
    Text(if (receipt == VisitReceipt.SENT) "✓" else "✓✓", color = color,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.clearAndSetSemantics { contentDescription = receipt.label })
}

@Composable
internal fun PlaygroundToggle(list: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Your friends", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        SingleChoiceSegmentedButtonRow {
            SegmentedButton(selected = !list, onClick = { change(false) }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text("Playground") }
            SegmentedButton(selected = list, onClick = { change(true) }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text("List") }
        }
    }
}

/** v10.57: the mic turns speech into text in the box (no audio is stored or sent). */
@Composable
private fun SpeechToText(enabled: Boolean, heard: (String) -> Unit) {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            ?.takeIf { it.isNotBlank() }?.let(heard)
    }
    IconButton(enabled = enabled, onClick = {
        runCatching {
            launcher.launch(Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Say your message"))
        }
    }) { Text("🎤") }
}
