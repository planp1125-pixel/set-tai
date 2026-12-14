package com.combo.monkeycompanion.visits

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.combo.monkeycompanion.character.CharacterRegistry

@Composable
internal fun HomeStage(profile: VisitProfile?, enabled: Boolean, change: (VisitStatus) -> Unit) {
    val character = CharacterRegistry.current
    val thisCompanion = VisitProfile("ai", character.id, character.name)
    var pickingStatus by remember { mutableStateOf(false) }
    Surface(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ChatAvatar(thisCompanion, Modifier.size(62.dp), animated = true)
            Text(character.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box {
                OutlinedButton(onClick = { pickingStatus = true }, enabled = enabled) {
                    Text(profile?.status?.label ?: "Set status")
                }
                DropdownMenu(expanded = pickingStatus, onDismissRequest = { pickingStatus = false }) {
                    VisitStatus.entries.forEach { status ->
                        DropdownMenuItem(text = { Text(status.label) }, onClick = {
                            pickingStatus = false
                            change(status)
                        })
                    }
                }
            }
        }
    }
}

@Composable
internal fun FriendsOnStage(peers: List<VisitPeer>, open: (VisitProfile) -> Unit, safety: (VisitProfile) -> Unit) {
    if (peers.isEmpty()) return
    Text("Friends", Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp),
        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(peers, key = { it.profile.handle }) { peer ->
            val profile = peer.profile
            Surface(Modifier.width(116.dp), color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(20.dp)) {
                Box {
                    Column(Modifier.fillMaxWidth().clickable { open(profile) }.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ChatAvatar(profile, Modifier.size(42.dp))
                        Text(profile.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(profile.status?.label ?: "No status", style = MaterialTheme.typography.bodySmall)
                        Text(if (peer.streak == 1) "1-day streak" else "${peer.streak}-day streak",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { safety(profile) }, modifier = Modifier.align(Alignment.TopEnd).size(38.dp)) {
                        Icon(Icons.Default.MoreVert, "Options for ${profile.displayName}", Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
internal fun PeerOptions(profile: VisitProfile, open: (VisitProfile) -> Unit) {
    IconButton(onClick = { open(profile) }) {
        Icon(Icons.Default.MoreVert, "Options for ${profile.displayName}")
    }
}

@Composable
internal fun DiscoverySettings(client: VisitClient, busy: Boolean, attempt: (suspend () -> Unit) -> Unit) {
    var saved by remember { mutableStateOf<VisitDiscovery?>(null) }
    var username by remember { mutableStateOf("") }
    var everyone by remember { mutableStateOf(false) }
    var college by remember { mutableStateOf("") }
    var clearCollege by remember { mutableStateOf(false) }

    fun load() = attempt {
        val data = client.discovery()
        saved = data
        username = data.username
        everyone = data.discoverable
    }

    LaunchedEffect(client) { load() }
    val current = saved
    if (current == null) {
        if (!busy) TextButton(onClick = ::load) { Text("Load discovery settings") }
        return
    }
    val validName = username.isEmpty() || username.matches(Regex("[A-Za-z0-9_]{3,24}"))
    val validCode = college.isEmpty() || college.matches(Regex("[A-Za-z0-9-]{8,32}"))
    OutlinedTextField(username, { username = it.trim().take(24) }, label = { Text("Username") },
        isError = !validName, modifier = Modifier.fillMaxWidth(), singleLine = true,
        supportingText = { Text("3–24 letters, numbers, or underscores") })
    Text("Who can find me", style = MaterialTheme.typography.titleMedium)
    for ((value, label) in listOf(true to "Everyone", false to "Only by invite link")) {
        Row(Modifier.fillMaxWidth().clickable { everyone = value }, verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = everyone == value, onClick = { everyone = value })
            Text(label)
        }
    }
    OutlinedTextField(college, { college = it.trim().take(32); clearCollege = false },
        label = { Text("College code (optional)") }, modifier = Modifier.fillMaxWidth(),
        singleLine = true, isError = !validCode, supportingText = {
            Text(if (current.hasCollege && college.isBlank() && !clearCollege) "A code is saved. Enter another to change it."
                else "Use a shared 8–32 character code. The college list is visible when discovery is set to Everyone.")
        })
    if (current.hasCollege && !clearCollege) {
        TextButton(onClick = { clearCollege = true; college = "" }) { Text("Remove college code") }
    }
    if (clearCollege) Text("College code will be removed when you save.", style = MaterialTheme.typography.bodySmall)
    Button(enabled = !busy && validName && validCode && (!everyone || username.isNotEmpty()), onClick = {
        attempt {
            val data = client.discovery(current.copy(username = username, discoverable = everyone),
                if (clearCollege) "" else college.ifBlank { null })
            saved = data
            username = data.username
            college = ""
            clearCollege = false
        }
    }) { Text("Save discovery settings") }
}

@Composable
internal fun FindFriends(
    client: VisitClient, busy: Boolean, attempt: (suspend () -> Unit) -> Unit,
    request: (VisitProfile) -> Unit, safety: (VisitProfile) -> Unit, privacy: () -> Unit,
) {
    var username by remember { mutableStateOf("") }
    var searched by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<VisitProfile?>(null) }
    var college by remember { mutableStateOf<List<VisitProfile>?>(null) }
    LaunchedEffect(client) { attempt { college = client.college() } }
    OutlinedTextField(username, { username = it.trim().take(24); searched = false; result = null },
        label = { Text("Exact username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Button(enabled = username.matches(Regex("[A-Za-z0-9_]{3,24}")) && !busy, onClick = {
        val value = username
        attempt { result = client.findUser(value); searched = true }
    }) { Text("Search") }
    result?.let { person -> DiscoveryRow(person, safety) {
        TextButton(onClick = { request(person) }, enabled = !busy) { Text("Send request") }
    } }
    if (searched && result == null) Text("No one was found with that username.")
    HorizontalDivider()
    Text("From your college", style = MaterialTheme.typography.titleLarge)
    if (college.orEmpty().isEmpty()) Text("No discoverable accounts from your college.")
    college.orEmpty().forEach { person -> DiscoveryRow(person, safety) {
        TextButton(onClick = { request(person) }, enabled = !busy) { Text("Send request") }
    } }
    TextButton(onClick = privacy) { Text("Discovery settings") }
}

@Composable
internal fun FriendRequests(
    client: VisitClient, busy: Boolean, attempt: (suspend () -> Unit) -> Unit,
    changed: suspend () -> Unit, safety: (VisitProfile) -> Unit,
) {
    var requests by remember { mutableStateOf<List<VisitRequest>?>(null) }
    fun load() = attempt { requests = client.requests() }
    LaunchedEffect(client) { load() }
    if (requests?.isEmpty() == true) Text("No pending requests.")
    for (request in requests.orEmpty()) {
        DiscoveryRow(request.profile, safety) {
            if (!request.incoming) {
                Text("Sent", style = MaterialTheme.typography.labelMedium)
            }
        }
        if (request.incoming) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = !busy, onClick = {
                attempt { client.respondFriend(request.id, true); requests = client.requests(); changed() }
            }) { Text("Accept") }
            OutlinedButton(enabled = !busy, onClick = {
                attempt { client.respondFriend(request.id, false); requests = client.requests() }
            }) { Text("Decline") }
        }
    }
    TextButton(enabled = !busy, onClick = ::load) { Text("Refresh requests") }
}

@Composable
internal fun BlockedFriends(
    client: VisitClient, busy: Boolean, attempt: (suspend () -> Unit) -> Unit, safety: (VisitProfile) -> Unit,
) {
    var blocked by remember { mutableStateOf<List<VisitProfile>?>(null) }
    LaunchedEffect(client) { attempt { blocked = client.blocks() } }
    if (blocked?.isEmpty() == true) Text("No blocked accounts.")
    blocked.orEmpty().forEach { person -> DiscoveryRow(person, safety) {
        TextButton(enabled = !busy, onClick = {
            attempt { client.block(person.handle, false); blocked = client.blocks() }
        }) { Text("Unblock") }
    } }
}

@Composable
private fun DiscoveryRow(profile: VisitProfile, safety: (VisitProfile) -> Unit, controls: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.padding(start = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ChatAvatar(profile, Modifier.size(42.dp))
            Column(Modifier.weight(1f)) {
                Text(profile.displayName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                profile.username?.let { Text("@$it", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            controls()
            PeerOptions(profile, safety)
        }
    }
}

@Composable
internal fun FriendSafety(profile: VisitProfile, alreadyBlocked: Boolean, busy: Boolean, block: () -> Unit, report: (String) -> Unit) {
    var mode by remember(profile.handle) { mutableStateOf("") }
    var reason by remember(profile.handle) { mutableStateOf("harassment") }
    when (mode) {
        "block" -> {
            Text("Blocking removes the connection and stops chat, visits, and requests between you.")
            Button(enabled = !busy, onClick = block) { Text("Block ${profile.displayName}") }
            TextButton(onClick = { mode = "" }) { Text("Cancel") }
        }
        "report" -> {
            Text("Why are you reporting this account?")
            for ((value, label) in listOf("harassment" to "Harassment", "spam" to "Spam", "other" to "Other")) {
                Row(Modifier.fillMaxWidth().clickable { reason = value }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = reason == value, onClick = { reason = value })
                    Text(label)
                }
            }
            Button(enabled = !busy, onClick = { report(reason) }) { Text("Send report") }
            TextButton(onClick = { mode = "" }) { Text("Cancel") }
        }
        else -> {
            if (!alreadyBlocked) OutlinedButton(onClick = { mode = "block" }) { Text("Block ${profile.displayName}") }
            OutlinedButton(onClick = { mode = "report" }) { Text("Report ${profile.displayName}") }
        }
    }
}

/** v10.57: friends whose streak ends soon: a streak, and nothing exchanged for about a day. */
internal fun streakEndingSoon(peer: VisitPeer, now: Long = System.currentTimeMillis()): Boolean =
    peer.streak > 0 && peer.latest > 0 && now - peer.latest > 20 * 60 * 60_000L

/** v10.57: what the bell counts: pending incoming requests + friends waiting with unread messages + streaks ending. */
internal fun activityCount(home: VisitHome?, incomingRequests: Int): Int =
    incomingRequests + (home?.peers.orEmpty().count { it.unread > 0 || streakEndingSoon(it) })

/** v10.57 the bell's page: requests to answer, friends waiting for you, streaks about to end. */
@Composable
internal fun ActivityPage(
    client: VisitClient, home: VisitHome?, busy: Boolean, attempt: (suspend () -> Unit) -> Unit,
    changed: suspend () -> Unit, safety: (VisitProfile) -> Unit, open: (VisitProfile) -> Unit,
) {
    Text("Friend requests", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    FriendRequests(client, busy, attempt, changed, safety)
    val waiting = home?.peers.orEmpty().filter { it.unread > 0 }
    if (waiting.isNotEmpty()) {
        HorizontalDivider()
        Text("Waiting for you", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        waiting.forEach { peer ->
            ListItem(headlineContent = { Text(peer.profile.displayName) },
                supportingContent = { Text(peer.preview ?: "${peer.unread} new") },
                leadingContent = { ChatAvatar(peer.profile, Modifier.size(42.dp)) },
                trailingContent = { Text(if (peer.unread > 9) "9+" else peer.unread.toString(), color = MaterialTheme.colorScheme.error) },
                modifier = Modifier.clickable { open(peer.profile) })
        }
    }
    val ending = home?.peers.orEmpty().filter { streakEndingSoon(it) }
    if (ending.isNotEmpty()) {
        HorizontalDivider()
        Text("Streaks ending soon", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        ending.forEach { peer ->
            ListItem(headlineContent = { Text("🔥 ${peer.streak} days with ${peer.profile.displayName}") },
                supportingContent = { Text("Send something today to keep it") },
                leadingContent = { ChatAvatar(peer.profile, Modifier.size(42.dp)) },
                modifier = Modifier.clickable { open(peer.profile) })
        }
    }
    if (waiting.isEmpty() && ending.isEmpty()) Text("Nothing else new.", color = MaterialTheme.colorScheme.onSurfaceVariant)
}
