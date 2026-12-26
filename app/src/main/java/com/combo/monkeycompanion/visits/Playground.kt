package com.combo.monkeycompanion.visits

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.character.Wear
import com.combo.monkeycompanion.ui.CharacterPreviewView
import kotlin.math.roundToInt

/**
 * v10.57 Home = the Playground (docs/ui/settai-home-idea.png): friends as their own living characters on soft pads,
 * doing their status (sleeping, studying, dancing…), unread messages as a cloud over their head, streaks under the
 * name. Not a map: no places, just friends. Tap a friend = chat; long-press or the small + = action wheel;
 * drag your own character (the "You" card) onto a friend = the same wheel for that friend.
 * Tiles keep the latest-conversation order (a status change never moves someone while you drag).
 */

/** The pose a friend's character shows for their status. */
internal fun VisitStatus?.pose(): MonkeyState = when (this) {
    VisitStatus.SLEEPING -> MonkeyState.SLEEP
    VisitStatus.FREE -> MonkeyState.DANCE
    VisitStatus.IN_CLASS -> MonkeyState.THINKING
    VisitStatus.EXAM -> MonkeyState.STARTLED
    VisitStatus.EATING -> MonkeyState.PLAYFUL
    null -> MonkeyState.IDLE
}

/** How a character reacts to a message (comic chat stage). */
internal fun VisitMessage.reaction(): MonkeyState = when (kind) {
    VisitKind.HEART, VisitKind.HUG, VisitKind.KISS, VisitKind.CAKE -> MonkeyState.HAPPY_PAT
    VisitKind.SMILE -> MonkeyState.GIGGLE
    VisitKind.DANCE, VisitKind.PARTY, VisitKind.FLOWER_SHOWER, VisitKind.FIREWORKS, VisitKind.KOLAM, VisitKind.FIREFLIES -> MonkeyState.DANCE
    VisitKind.SLEEP -> MonkeyState.SLEEP
    VisitKind.NUDGE, VisitKind.SAFE -> MonkeyState.WAVE
    VisitKind.CRACK, VisitKind.POWER, VisitKind.SPLASH, VisitKind.DRAGON_FIRE, VisitKind.UFO_BEAM -> MonkeyState.PLAYFUL
    VisitKind.PROPOSE_RING, VisitKind.PROPOSE_ROSE, VisitKind.PROPOSE_BOUQUET,
    VisitKind.PROPOSE_FIREWORKS, VisitKind.PROPOSE_BALLOON, VisitKind.PROPOSE_FIREFLIES, VisitKind.PROPOSE_NIGHT_HEART, VisitKind.PROPOSE_SPRAY_HEART,
    VisitKind.UNKNOWN -> MonkeyState.HAPPY_PAT
    VisitKind.TEXT -> textReaction(text)
}

internal fun textReaction(text: String): MonkeyState {
    val t = text.lowercase()
    return when {
        listOf("haha", "hehe", "lol", "lmao", "😂", "🤣", "😆").any { it in t } -> MonkeyState.GIGGLE
        listOf("love", "miss you", "❤", "💕", "😘", "🥰").any { it in t } -> MonkeyState.HAPPY_PAT
        listOf("exam", "tired", "sad", "😢", "😭", "ugh").any { it in t } -> MonkeyState.STARTLED
        listOf("angry", "😡", "🤬").any { it in t } -> MonkeyState.ANGRY
        listOf("good night", "gn", "sleep", "😴").any { it in t } -> MonkeyState.SLEEP
        else -> MonkeyState.TALKING
    }
}

/** A living character (own avatar for friends, current companion for "ai"/you), showing [state]. */
@Composable
internal fun LivingCharacter(profile: VisitProfile, state: MonkeyState, modifier: Modifier, me: Boolean = false) {
    key(profile.character, profile.appearance, profile.wardrobe, me) {
        AndroidView(factory = { context ->
            val who = if (me || profile.handle == "ai") CharacterRegistry.current else profile.renderCharacter()
            val wear = if (me || profile.handle == "ai") CharacterRegistry.wear(who) else Wear(who).apply { decode(profile.wardrobe) }
            CharacterPreviewView(context, who, animated = true, wardrobeOverride = wear).also { it.state = state }
        }, update = { it.state = state }, modifier = modifier)
    }
}

private val playgroundActions = listOf(VisitKind.HEART, VisitKind.DANCE, VisitKind.CRACK, VisitKind.NUDGE, VisitKind.SAFE)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Playground(
    home: VisitHome?,
    registered: Boolean,
    enabled: Boolean,
    openAi: () -> Unit,
    changeBrain: (() -> Unit)? = null,
    open: (VisitProfile) -> Unit,
    send: (VisitProfile, VisitKind, String) -> Unit,
    setStatus: (VisitStatus) -> Unit,
    invite: () -> Unit,
    safety: (VisitProfile) -> Unit,
    modifier: Modifier = Modifier,
) {
    val peers = home?.peers.orEmpty()
    val tiles = remember { mutableStateMapOf<String, Rect>() }
    var wheelFor by remember { mutableStateOf<VisitProfile?>(null) }
    var quickAction by remember { mutableStateOf<VisitKind?>(null) }
    var dragAt by remember { mutableStateOf<Offset?>(null) }
    var overTile by remember { mutableStateOf<String?>(null) }
    var rootAt by remember { mutableStateOf(Offset.Zero) }
    var myCardAt by remember { mutableStateOf(Offset.Zero) }   // the "You" character's spot (root coordinates), for the drag
    val density = LocalDensity.current
    val pad = Color(0xFFFFFFFF).copy(alpha = 0.72f)

    Box(modifier.onGloballyPositioned { rootAt = it.positionInRoot() }) {
        Column(Modifier.fillMaxSize()) {
            // the playground itself: two friends per row, latest conversation first
            Column(Modifier.weight(1f).fillMaxWidth()
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.surfaceContainer)))
                .verticalScroll(rememberScrollState())) {
                // your companion's own chat, pinned as a small chip (AI)
                val companion = CharacterRegistry.current
                Surface(onClick = openAi, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.padding(start = 16.dp, top = 10.dp)) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("💬", style = MaterialTheme.typography.titleSmall)
                        Text("Talk to ${companion.name} (AI)", style = MaterialTheme.typography.labelLarge)
                        AiChatMenu(changeBrain)
                    }
                }
                if (peers.isEmpty()) {
                    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(if (registered) "Your playground is empty" else "Make your playground",
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("Add friends and their characters live here. Send them hugs, dances and messages.",
                            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(onClick = invite) { Text("Add friends") }
                    }
                }
                peers.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
                        row.forEach { peer ->
                            FriendTile(peer, pad, highlighted = overTile == peer.profile.handle,
                                modifier = Modifier.weight(1f).onGloballyPositioned { tiles[peer.profile.handle] = it.boundsInRoot() },
                                open = { open(peer.profile) }, actions = { wheelFor = peer.profile }, safety = { safety(peer.profile) })
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // the "You" card: my character (drag me onto a friend), status, hint
            Surface(Modifier.fillMaxWidth().padding(12.dp).shadow(6.dp, RoundedCornerShape(28.dp)),
                shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val me = home?.profile ?: VisitProfile("me", CharacterRegistry.current.id, "You")
                        Box(Modifier.size(84.dp).pointerInput(peers) {
                            detectDragGestures(
                                onDragStart = { start -> dragAt = start },
                                onDragEnd = {
                                    val target = overTile?.let { h -> peers.firstOrNull { it.profile.handle == h }?.profile }
                                    dragAt = null; overTile = null
                                    if (target != null) wheelFor = target
                                },
                                onDragCancel = { dragAt = null; overTile = null },
                                onDrag = { change, amount ->
                                    change.consume()
                                    val now = (dragAt ?: Offset.Zero) + amount
                                    dragAt = now
                                    val inRoot = now + myCardAt
                                    overTile = tiles.entries.firstOrNull { it.value.contains(inRoot) }?.key
                                })
                        }.onGloballyPositioned { myCardAt = it.positionInRoot() }) {
                            if (dragAt == null) LivingCharacter(me, MonkeyState.WAVE, Modifier.fillMaxSize(), me = true)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("You · ${CharacterRegistry.current.name}", style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (peers.isEmpty()) "Your friends will appear above" else "Drag me onto a friend to send",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            StatusChip(home?.profile?.status, enabled && registered, setStatus)
                        }
                    }
                    if (peers.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        playgroundActions.forEach { action ->
                            IconButton(onClick = { quickAction = action }, enabled = enabled) {
                                Text(action.glyph(), modifier = Modifier.clearAndSetSemantics { contentDescription = action.label })
                            }
                        }
                    }
                }
            }
        }

        // the character being dragged follows the finger
        dragAt?.let { at ->
            val sizePx = with(density) { 84.dp.toPx() }
            val pos = at + myCardAt - rootAt - Offset(sizePx / 2, sizePx / 2)
            Box(Modifier.zIndex(5f).offset { IntOffset(pos.x.roundToInt(), pos.y.roundToInt()) }.size(84.dp)) {
                LivingCharacter(home?.profile ?: VisitProfile("me", CharacterRegistry.current.id, "You"),
                    MonkeyState.DRAGGED, Modifier.fillMaxSize(), me = true)
            }
        }
    }

    quickAction?.let { action ->
        AlertDialog(onDismissRequest = { quickAction = null }, title = { Text("Send ${action.label.lowercase()}") },
            text = {
                LazyColumn(Modifier.heightIn(max = 280.dp)) {
                    items(peers, key = { it.profile.handle }) { peer ->
                        ListItem(headlineContent = { Text(peer.profile.displayName) },
                            leadingContent = { ChatAvatar(peer.profile, Modifier.size(36.dp)) },
                            modifier = Modifier.clickable { quickAction = null; send(peer.profile, action, "") })
                    }
                }
            },
            confirmButton = { TextButton(onClick = { quickAction = null }) { Text("Cancel") } })
    }

    wheelFor?.let { friend ->
        SendSurpriseSheet(friend, enabled, compact = false, close = { wheelFor = null }) { kind, note ->
            wheelFor = null
            send(friend, kind, note)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FriendTile(peer: VisitPeer, pad: Color, highlighted: Boolean, modifier: Modifier,
                       open: () -> Unit, actions: () -> Unit, safety: () -> Unit) {
    val profile = peer.profile
    Column(modifier.padding(4.dp).background(
        if (highlighted) MaterialTheme.colorScheme.primaryContainer else Color.Transparent, RoundedCornerShape(24.dp))
        .combinedClickable(onClick = open, onLongClick = actions).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        // unread: a cloud over the head with the latest text + count
        Box(Modifier.height(40.dp).fillMaxWidth().padding(horizontal = 6.dp), contentAlignment = Alignment.BottomCenter) {
            if (peer.unread > 0) {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                    Row(Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(peer.unreadPreview ?: "New message", style = MaterialTheme.typography.bodySmall, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 104.dp))
                        Box(Modifier.size(20.dp).background(MaterialTheme.colorScheme.error, CircleShape), contentAlignment = Alignment.Center) {
                            Text(if (peer.unread > 9) "9+" else peer.unread.toString(), color = MaterialTheme.colorScheme.onError,
                                style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(118.dp).drawBehind {
            val w = size.width * 0.78f
            drawOval(pad, topLeft = Offset((size.width - w) / 2f, size.height - 26f), size = Size(w, 34f))
        }, contentAlignment = Alignment.Center) {
            LivingCharacter(profile, profile.status.pose(), Modifier.size(110.dp))
            SmallFloatingActionButton(onClick = actions, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 6.dp).size(32.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer) { Text("+", style = MaterialTheme.typography.titleMedium) }
        }
        Text(profile.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(listOfNotNull(profile.status?.label, peer.streak.takeIf { it > 0 }?.let { "🔥 $it" }).joinToString(" · ")
            .ifEmpty { " " }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = safety, contentPadding = PaddingValues(0.dp), modifier = Modifier.height(24.dp)) {
            Text("⋯", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StatusChip(status: VisitStatus?, enabled: Boolean, change: (VisitStatus) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Box {
        AssistChip(onClick = { picking = true }, enabled = enabled, label = { Text(status?.label ?: "Set my status") })
        DropdownMenu(expanded = picking, onDismissRequest = { picking = false }) {
            VisitStatus.entries.forEach { s ->
                DropdownMenuItem(text = { Text(s.label) }, onClick = { picking = false; change(s) })
            }
        }
    }
}

private fun VisitKind.glyph() = when (this) {
    VisitKind.HEART -> "❤️"
    VisitKind.SAFE -> "🏠"
    VisitKind.SMILE -> "😊"
    else -> emoji
}

@Composable
internal fun AiChatMenu(changeBrain: (() -> Unit)?) {
    if (changeBrain == null) return
    var menu by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "AI chat options") }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Change brain") }, onClick = { menu = false; changeBrain() })
        }
    }
}

/** The quick actions for one friend: hearts, dances, cracks… one tap sends it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ActionWheel(friend: VisitProfile, enabled: Boolean, close: () -> Unit, pick: (VisitKind) -> Unit) {
    AlertDialog(onDismissRequest = close, confirmButton = { TextButton(onClick = close) { Text("Cancel") } },
        title = { Text("Send to ${friend.displayName}") },
        text = {
            val kinds = playgroundActions
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                kinds.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { kind ->
                            Surface(onClick = { pick(kind) }, enabled = enabled, shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.weight(1f)) {
                                Column(Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(kind.glyph(), style = MaterialTheme.typography.titleLarge)
                                    Text(kind.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        })
}

/** An emoji for every kind (quick ones have no emoji of their own). */
internal val VisitKind.icon: String get() = when (this) {
    VisitKind.HEART -> "❤️"
    VisitKind.SAFE -> "✅"
    VisitKind.SMILE -> "😊"
    VisitKind.TEXT -> "💬"
    else -> emoji
}

/**
 * v10.72: new users see just three steps on Home: make my character → add a friend → send a visit (ticked when done).
 * After all three, a one-time "Unlocked: Games & Shows" card points to the rest.
 */
@Composable
internal fun GettingStarted(home: VisitHome?, openStudio: () -> Unit, addFriend: () -> Unit,
                            openFriend: (VisitProfile) -> Unit, openPlay: (() -> Unit)?) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("settai_v3", android.content.Context.MODE_PRIVATE) }
    var seen by remember { mutableStateOf(prefs.getBoolean("unlock_seen", false)) }
    val made = com.combo.monkeycompanion.character.CustomCompanionRegistry.allSpecs().isNotEmpty()
    val firstFriend = home?.peers?.firstOrNull()?.profile
    val sent = prefs.getBoolean("sent_first_visit", false)
    if (made && firstFriend != null && sent) {
        if (seen) return
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("🎉 Unlocked: Games & Shows", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Your characters can now play games, put on shows and use their powers.", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (openPlay != null) Button(onClick = { prefs.edit().putBoolean("unlock_seen", true).apply(); seen = true; openPlay() }) { Text("Open Play") }
                    TextButton(onClick = { prefs.edit().putBoolean("unlock_seen", true).apply(); seen = true }) { Text("Got it") }
                }
            }
        }
        return
    }
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Get started", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            StartStep(1, "Make my character", made, "Make", openStudio)
            StartStep(2, "Add a friend", firstFriend != null, "Add", addFriend)
            StartStep(3, "Send a visit", sent, "Send", if (firstFriend != null) ({ openFriend(firstFriend) }) else addFriend)
        }
    }
}

@Composable
private fun StartStep(number: Int, label: String, done: Boolean, action: String, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(30.dp).background(if (done) Color(0xFF2FA88E) else MaterialTheme.colorScheme.surfaceVariant, CircleShape),
            contentAlignment = Alignment.Center) {
            Text(if (done) "✓" else "$number", fontWeight = FontWeight.Bold, color = if (done) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
        if (!done) FilledTonalButton(onClick = onClick) { Text(action) }
    }
}
