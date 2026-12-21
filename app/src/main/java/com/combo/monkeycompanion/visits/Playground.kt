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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.launch

/**
 * v10.57 Home = the Playground (docs/ui/settai-home-idea.png): friends as their own living characters on soft pads,
 * doing their status (sleeping, studying, dancing…), unread messages as a cloud over their head, streaks under the
 * name. Not a map: no places, just friends.
 * v10.94 "one tap, one ring": tap a friend = their character hops and a ring of 5 actions pops around them
 * (hug, dance, poke, power, chat). Long-press a friend = chat, more surprises, block or report.
 * Drag your own character (the "You" card) onto a friend = the full surprise sheet. Tap your own character = AI chat.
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
    VisitKind.DANCE, VisitKind.PARTY, VisitKind.FLOWER_SHOWER, VisitKind.FIREWORKS -> MonkeyState.DANCE
    VisitKind.SLEEP -> MonkeyState.SLEEP
    VisitKind.NUDGE, VisitKind.SAFE -> MonkeyState.WAVE
    VisitKind.CRACK, VisitKind.POWER, VisitKind.SPLASH -> MonkeyState.PLAYFUL
    VisitKind.PROPOSE_RING, VisitKind.PROPOSE_ROSE, VisitKind.PROPOSE_BOUQUET,
    VisitKind.PROPOSE_FIREWORKS, VisitKind.PROPOSE_BALLOON -> MonkeyState.HAPPY_PAT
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

/** v10.94: one action in the tap-a-friend ring. [kind] null = open the chat. */
internal data class RingAction(val glyph: String, val label: String, val kind: VisitKind?)

/** v10.94: the ring around a tapped friend, clockwise from the top. */
internal val ringActions = listOf(
    RingAction("🤗", "Hug", VisitKind.HUG),
    RingAction("💃", "Dance", VisitKind.DANCE),
    RingAction("👉", "Poke", VisitKind.NUDGE),
    RingAction("✨", "Power", VisitKind.POWER),
    RingAction("💬", "Chat", null),
)

/** Where ring button [index] of [count] sits, in dp from the friend's centre: the first at the top, then clockwise. */
internal fun ringOffset(index: Int, count: Int, radius: Float): Pair<Float, Float> {
    val angle = -Math.PI / 2 + 2 * Math.PI * index / count
    return (radius * kotlin.math.cos(angle)).toFloat() to (radius * kotlin.math.sin(angle)).toFloat()
}

/** What a ring action sends: Power uses your character's first sendable superpower (blank = the plain power show). */
internal fun ringNote(kind: VisitKind, firstPowerId: String?): String =
    if (kind == VisitKind.POWER) firstPowerId.orEmpty() else ""

private const val RING_RADIUS = 64f
private const val RING_BUTTON = 50f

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
    var ringFor by remember { mutableStateOf<String?>(null) }
    var quickAction by remember { mutableStateOf<VisitKind?>(null) }
    var dragAt by remember { mutableStateOf<Offset?>(null) }
    var overTile by remember { mutableStateOf<String?>(null) }
    var rootAt by remember { mutableStateOf(Offset.Zero) }
    var myCardAt by remember { mutableStateOf(Offset.Zero) }   // the "You" character's spot (root coordinates), for the drag
    val density = LocalDensity.current
    val pad = Color(0xFFFFFFFF).copy(alpha = 0.72f)
    val companion = CharacterRegistry.current

    Box(modifier.onGloballyPositioned { rootAt = it.positionInRoot() }) {
        Column(Modifier.fillMaxSize()) {
            // the playground itself: two friends per row, latest conversation first (v10.94: friends first, nothing above them)
            Column(Modifier.weight(1f).fillMaxWidth()
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.surfaceContainer)))
                .verticalScroll(rememberScrollState())) {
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
                    val ringInRow = row.any { it.profile.handle == ringFor }
                    Row(Modifier.fillMaxWidth().zIndex(if (ringInRow) 2f else 0f).padding(horizontal = 8.dp, vertical = 6.dp)) {
                        row.forEach { peer ->
                            val handle = peer.profile.handle
                            FriendTile(peer, pad, highlighted = overTile == handle, ringOpen = ringFor == handle, enabled = enabled,
                                modifier = Modifier.weight(1f).zIndex(if (ringFor == handle) 2f else 0f)
                                    .onGloballyPositioned { tiles[handle] = it.boundsInRoot() },
                                tap = { ringFor = if (ringFor == handle) null else handle },
                                closeRing = { if (ringFor == handle) ringFor = null },
                                pick = { action ->
                                    ringFor = null
                                    val kind = action.kind
                                    if (kind == null) open(peer.profile)
                                    else send(peer.profile, kind, ringNote(kind, VisitPowerShow.sendable(companion).firstOrNull()?.id))
                                },
                                open = { ringFor = null; open(peer.profile) },
                                more = { ringFor = null; wheelFor = peer.profile },
                                safety = { ringFor = null; safety(peer.profile) })
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // the "You" card: my character (tap me = AI chat, drag me onto a friend), status, quick sends
            Surface(Modifier.fillMaxWidth().padding(12.dp).shadow(6.dp, RoundedCornerShape(28.dp)),
                shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val me = home?.profile ?: VisitProfile("me", companion.id, "You")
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
                        }.clickable(onClickLabel = "Talk to ${companion.name} (AI)", onClick = openAi)
                            .onGloballyPositioned { myCardAt = it.positionInRoot() }) {
                            if (dragAt == null) LivingCharacter(me, MonkeyState.WAVE, Modifier.fillMaxSize(), me = true)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("You · ${companion.name}", Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                AiChatMenu(changeBrain)
                            }
                            Text(if (peers.isEmpty()) "Tap me to talk · your friends will appear above"
                                else "Tap me to talk · tap a friend to send",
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
                LivingCharacter(home?.profile ?: VisitProfile("me", companion.id, "You"),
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
private fun FriendTile(peer: VisitPeer, pad: Color, highlighted: Boolean, ringOpen: Boolean, enabled: Boolean, modifier: Modifier,
                       tap: () -> Unit, closeRing: () -> Unit, pick: (RingAction) -> Unit,
                       open: () -> Unit, more: () -> Unit, safety: () -> Unit) {
    val profile = peer.profile
    val scope = rememberCoroutineScope()
    val hop = remember { Animatable(0f) }
    var menu by remember { mutableStateOf(false) }
    Column(modifier.padding(4.dp).background(
        if (highlighted || ringOpen) MaterialTheme.colorScheme.primaryContainer else Color.Transparent, RoundedCornerShape(24.dp))
        .combinedClickable(onClickLabel = "Actions for ${profile.displayName}", onLongClickLabel = "More for ${profile.displayName}",
            onClick = {
                if (!ringOpen) scope.launch {   // the character hops when you tap it
                    hop.animateTo(-20f, tween(130))
                    hop.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium))
                }
                tap()
            },
            onLongClick = { closeRing(); menu = true })
        .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        // unread: a cloud over the head with the latest text + count (tap it = open the chat)
        Box(Modifier.height(40.dp).fillMaxWidth().padding(horizontal = 6.dp), contentAlignment = Alignment.BottomCenter) {
            if (peer.unread > 0) {
                Surface(onClick = open, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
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
            LivingCharacter(profile, if (ringOpen) MonkeyState.WAVE else profile.status.pose(),
                Modifier.size(110.dp).graphicsLayer { translationY = hop.value.dp.toPx() })
            if (ringOpen) FriendActionRing(enabled, close = closeRing, pick = pick)
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("💬 Chat") }, onClick = { menu = false; open() })
                DropdownMenuItem(text = { Text("🎁 More surprises") }, enabled = enabled, onClick = { menu = false; more() })
                DropdownMenuItem(text = { Text("🛡️ Block or report") }, onClick = { menu = false; safety() })
            }
        }
        Text(profile.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(listOfNotNull(profile.status?.label, peer.streak.takeIf { it > 0 }?.let { "🔥 $it" }).joinToString(" · ")
            .ifEmpty { " " }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** v10.94: five round buttons pop out around the tapped friend. Tap outside (or the friend again) to close. */
@Composable
private fun FriendActionRing(enabled: Boolean, close: () -> Unit, pick: (RingAction) -> Unit) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)) }
    val boxSize = (RING_RADIUS + RING_BUTTON / 2 + 6f) * 2
    Popup(alignment = Alignment.Center, onDismissRequest = close, properties = PopupProperties(focusable = true)) {
        Box(Modifier.size(boxSize.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = close),
            contentAlignment = Alignment.Center) {
            ringActions.forEachIndexed { i, action ->
                val (dx, dy) = ringOffset(i, ringActions.size, RING_RADIUS)
                val t = appear.value
                Surface(onClick = { pick(action) }, enabled = enabled || action.kind == null, shape = CircleShape,
                    color = if (action.kind == null) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                    shadowElevation = 4.dp,
                    modifier = Modifier.offset { IntOffset((dx * t).dp.roundToPx(), (dy * t).dp.roundToPx()) }
                        .graphicsLayer { val sc = t.coerceIn(0f, 1.2f); scaleX = sc; scaleY = sc }
                        .size(RING_BUTTON.dp)
                        .semantics { contentDescription = action.label }) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text(action.glyph, style = MaterialTheme.typography.titleMedium)
                        Text(action.label, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, maxLines = 1)
                    }
                }
            }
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
    // v10.94: a thin bar instead of a card, so friends stay at the top of Home
    if (made && firstFriend != null && sent) {
        if (seen) return
        val gotIt = { prefs.edit().putBoolean("unlock_seen", true).apply(); seen = true }
        ThinBar {
            Text("🎉 Games & Shows unlocked", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (openPlay != null) TextButton(onClick = { gotIt(); openPlay() }) { Text("Open") }
            TextButton(onClick = gotIt) { Text("Got it") }
        }
        return
    }
    val steps = listOf(
        StartStep("Make my character", made, "Make", openStudio),
        StartStep("Add a friend", firstFriend != null, "Add", addFriend),
        StartStep("Send a visit", sent, "Send", if (firstFriend != null) ({ openFriend(firstFriend) }) else addFriend),
    )
    val done = steps.count { it.done }
    val next = steps.firstOrNull { !it.done } ?: return
    ThinBar {
        Text("$done/${steps.size}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Get started: ${next.label}", style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            LinearProgressIndicator(progress = { done / steps.size.toFloat() }, modifier = Modifier.fillMaxWidth().height(4.dp))
        }
        TextButton(onClick = next.onClick) { Text(next.action) }
    }
}

private class StartStep(val label: String, val done: Boolean, val action: String, val onClick: () -> Unit)

@Composable
private fun ThinBar(content: @Composable RowScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer) {
        Row(Modifier.padding(start = 14.dp, end = 4.dp).heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}
