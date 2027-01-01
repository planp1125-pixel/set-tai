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
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.unit.sp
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

/** v10.115: the part of the day that paints Home's sky. */
internal enum class DayPart(val label: String) { MORNING("Morning"), AFTERNOON("Afternoon"), EVENING("Evening"), NIGHT("Night") }

internal fun dayPart(hour: Int): DayPart = when (hour) {
    in 5..10 -> DayPart.MORNING
    in 11..15 -> DayPart.AFTERNOON
    in 16..18 -> DayPart.EVENING
    else -> DayPart.NIGHT
}

/**
 * v10.115: remembers which character each friend uses, so Home can say "Priya is now Natya!" for a day after a switch.
 * The first time a friend is seen nothing is announced (that's not a switch).
 */
internal object FriendLooks {
    const val NEW_FOR_MS = 24L * 60 * 60_000L
    data class Seen(val character: String, val changedAt: Long)

    /** New memory and the friends who switched in the last day (handle -> new character id). Pure, for tests. */
    fun update(saved: Map<String, Seen>, peers: List<VisitProfile>, now: Long): Pair<Map<String, Seen>, Map<String, String>> {
        val next = saved.toMutableMap()
        val fresh = mutableMapOf<String, String>()
        for (p in peers) {
            val before = saved[p.handle]
            val seen = when {
                before == null -> Seen(p.character, 0L)
                before.character != p.character -> Seen(p.character, now)
                else -> before
            }
            next[p.handle] = seen
            if (seen.changedAt > 0 && now - seen.changedAt in 0 until NEW_FOR_MS) fresh[p.handle] = p.character
        }
        return next to fresh
    }

    fun decode(raw: String?): Map<String, Seen> = raw.orEmpty().split('\n').mapNotNull { line ->
        val parts = line.split('\t')
        if (parts.size != 3) null else parts[0] to Seen(parts[1], parts[2].toLongOrNull() ?: 0L)
    }.toMap()

    fun encode(map: Map<String, Seen>): String = map.entries.joinToString("\n") { "${it.key}\t${it.value.character}\t${it.value.changedAt}" }

    fun track(context: android.content.Context, peers: List<VisitProfile>, now: Long = System.currentTimeMillis()): Map<String, String> {
        val prefs = context.getSharedPreferences("settai_friend_looks", android.content.Context.MODE_PRIVATE)
        val (next, fresh) = update(decode(prefs.getString("seen", null)), peers, now)
        prefs.edit().putString("seen", encode(next)).apply()
        return fresh
    }
}

/** The days in a row you played with your character (the heart's streak, kept by Fun5Store); 0 when it broke. */
internal fun heartStreak(context: android.content.Context, today: java.time.LocalDate = java.time.LocalDate.now()): Int {
    val f = runCatching { com.combo.monkeycompanion.fun5.Fun5Store.friendship(context) }.getOrNull() ?: return 0
    return if (f.day == today.toString() || f.day == today.minusDays(1).toString()) f.streak else 0
}

/** A friend's character name for "Priya is now Natya!". */
internal fun characterName(profile: VisitProfile): String =
    // v10.123.1: a made character travels as "monkey" plus its look, so the look comes first (it said "Pogo")
    (if (profile.appearance != null) runCatching { profile.renderCharacter() }.getOrNull()?.takeIf { it !is com.combo.monkeycompanion.character.MonkeyCharacter }?.name else null)
        ?: CharacterRegistry.byId(profile.character)?.name ?: runCatching { profile.renderCharacter().name }.getOrDefault("a new character")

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
    showList: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val peers = home?.peers.orEmpty()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(60_000); now = System.currentTimeMillis() } }
    val switches = remember(peers.map { it.profile.handle to it.profile.character }) { FriendLooks.track(context, peers.map { it.profile }) }
    val starRev by Stars.changed.collectAsState()
    val streak = remember(now / 600_000, starRev) { heartStreak(context) }
    val stars = remember(starRev) { Stars.balance(context) }
    val toNext = remember(starRev) { Stars.starsToNextPick(context) }
    var wheelFor by remember { mutableStateOf<VisitProfile?>(null) }
    var picking by remember { mutableStateOf(false) }
    var starInfo by remember { mutableStateOf(false) }
    val gift = remember(starRev, now / 600_000) { Stars.giftCard(context) }
    HomeContent(
        peers = peers, me = home?.profile ?: VisitProfile("me", CharacterRegistry.current.id, "You"),
        heartStreak = streak, stars = stars, nextUnlock = ("your next power" to stars + toNext).takeIf { Stars.lockedPowers(context).isNotEmpty() },
        part = dayPart(java.time.LocalTime.now().hour), switches = switches, now = now,
        registered = registered, enabled = enabled, openAi = openAi, changeBrain = changeBrain, open = open,
        surprise = { wheelFor = it }, quickSend = send, setStatus = setStatus, invite = invite, safety = safety,
        showList = showList, modifier = modifier,
        gift = gift, closeGift = { Stars.closeGiftCard(context) }, openPower = { picking = true }, starInfo = { starInfo = true },
    )
    if (picking) PickPowerSheet { picking = false }
    if (starInfo) AlertDialog(onDismissRequest = { starInfo = false },
        confirmButton = {
            if (Stars.picksLeft(context) > 0 && Stars.lockedPowers(context).isNotEmpty()) Button(onClick = { starInfo = false; picking = true }) { Text("🔓 Open a power") }
            else TextButton(onClick = { starInfo = false }) { Text("OK") }
        },
        title = { Text("⭐ You have $stars ${if (stars == 1) "star" else "stars"}") },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(Stars.canOpenLine(context) + "."); StarsHowCard { starInfo = false; Stars.markHowSeen(context) } } })
    wheelFor?.let { friend ->
        SurpriseSheet(friend, enabled, close = { wheelFor = null }) { kind, note -> send(friend, kind, note) }
    }
}

/**
 * v10.115 richer Home (guest powers plan, screen 10): a top strip with your heart streak and stars, a living scene
 * whose sky follows the time of day with your friends standing in it as their chosen characters, and the "You" card.
 * Tap a friend for Chat or Surprise, long-press for block / report, drag your character onto a friend to send.
 * Pure (no network), so the preview test can draw it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeContent(
    peers: List<VisitPeer>,
    me: VisitProfile,
    heartStreak: Int,
    part: DayPart,
    switches: Map<String, String>,
    now: Long,
    registered: Boolean,
    enabled: Boolean,
    openAi: () -> Unit,
    changeBrain: (() -> Unit)?,
    open: (VisitProfile) -> Unit,
    surprise: (VisitProfile) -> Unit,
    quickSend: (VisitProfile, VisitKind, String) -> Unit,
    setStatus: (VisitStatus) -> Unit,
    invite: () -> Unit,
    safety: (VisitProfile) -> Unit,
    showList: () -> Unit,
    modifier: Modifier = Modifier,
    initialBubble: String? = null,
    stars: Int? = null,
    nextUnlock: Pair<String, Int>? = null,
    gift: Int? = null,
    closeGift: () -> Unit = {},
    openPower: () -> Unit = {},
    starInfo: () -> Unit = {},
) {
    val tiles = remember { mutableStateMapOf<String, Rect>() }
    var bubbleFor by remember { mutableStateOf(initialBubble) }
    var quickAction by remember { mutableStateOf<VisitKind?>(null) }
    var dragAt by remember { mutableStateOf<Offset?>(null) }
    var overTile by remember { mutableStateOf<String?>(null) }
    var rootAt by remember { mutableStateOf(Offset.Zero) }
    var myCardAt by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current

    Box(modifier.onGloballyPositioned { rootAt = it.positionInRoot() }) {
        Column(Modifier.fillMaxSize()) {
            // v10.127 stars are back on Home as a small button, and today's gift says what the stars are for
            Spacer(Modifier.height(6.dp))
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(28.dp))) {
                val viewport = maxHeight
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = viewport)
                    .drawBehind { drawScene(part, this) }) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(part.label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                            color = if (part == DayPart.NIGHT) Color(0xFFE8E6FF) else Color(0xFF7A4B3A))
                        if (stars != null) {
                            Surface(onClick = starInfo, shape = RoundedCornerShape(50), color = Color(0xFFFFF3C4)) {
                                Text("⭐ $stars", Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.labelLarge, color = Color(0xFF8A5A00), fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        Surface(onClick = showList, shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.92f)) {
                            Text("☰ List", Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelLarge, color = Color(0xFF5B45A8), fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (stars != null && nextUnlock != null && gift != null) TodaysGiftCard(gift, stars, openPower, closeGift)
                    if (peers.isEmpty()) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 70.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Surface(shape = RoundedCornerShape(20.dp), color = Color.White.copy(alpha = 0.92f)) {
                                Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(if (registered) "Your playground is empty" else "Make your playground",
                                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Color(0xFF1F1B2E))
                                    Text("Add friends and their characters live here. Send them hugs, dances and powers.",
                                        textAlign = TextAlign.Center, color = Color(0xFF4A4458))
                                    Button(onClick = invite) { Text("Add friends") }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    peers.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                            row.forEachIndexed { index, peer ->
                                val handle = peer.profile.handle
                                FriendInScene(peer, switchedTo = switches[handle]?.let { characterName(peer.profile) },
                                    endsTonight = FireStreak.SHOWN && streakEndsTonight(peer, now), bubble = bubbleFor == handle,
                                    highlighted = overTile == handle, night = part == DayPart.NIGHT,
                                    modifier = Modifier.weight(1f).padding(top = if (index == 1) 0.dp else 34.dp)
                                        .onGloballyPositioned { tiles[handle] = it.boundsInRoot() },
                                    tap = { bubbleFor = if (bubbleFor == handle) null else handle },
                                    longPress = { bubbleFor = null; safety(peer.profile) },
                                    chat = { bubbleFor = null; open(peer.profile) },
                                    surprise = { bubbleFor = null; surprise(peer.profile) })
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }

            // the "You" card: my character (drag me onto a friend), status, AI chat, quick sends
            Surface(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).shadow(4.dp, RoundedCornerShape(28.dp)),
                shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(72.dp).pointerInput(peers) {
                            detectDragGestures(
                                onDragStart = { start -> dragAt = start; bubbleFor = null },
                                onDragEnd = {
                                    val target = overTile?.let { h -> peers.firstOrNull { it.profile.handle == h }?.profile }
                                    dragAt = null; overTile = null
                                    if (target != null) surprise(target)
                                },
                                onDragCancel = { dragAt = null; overTile = null },
                                onDrag = { change, amount ->
                                    change.consume()
                                    val at = (dragAt ?: Offset.Zero) + amount
                                    dragAt = at
                                    val inRoot = at + myCardAt
                                    overTile = tiles.entries.firstOrNull { it.value.contains(inRoot) }?.key
                                })
                        }.background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                            .onGloballyPositioned { myCardAt = it.positionInRoot() }) {
                            if (dragAt == null) LivingCharacter(me, MonkeyState.WAVE, Modifier.fillMaxSize(), me = true)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("You · ${CharacterRegistry.current.name}", style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (peers.isEmpty()) "Your friends will appear above" else "Drag me onto a friend to send",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                StatusChip(me.status, enabled && registered, setStatus)
                                AssistChip(onClick = openAi, label = { Text("💬 Talk", maxLines = 1) })
                                AiChatMenu(changeBrain)
                            }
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
                LivingCharacter(me, MonkeyState.DRAGGED, Modifier.fillMaxSize(), me = true)
            }
        }
    }

    quickAction?.let { action ->
        AlertDialog(onDismissRequest = { quickAction = null }, title = { Text("Send ${action.label.lowercase()}") },
            text = {
                LazyColumn(Modifier.heightIn(max = 280.dp)) {
                    items(pickerOrder(peers, now), key = { it.profile.handle }) { peer ->
                        ListItem(headlineContent = { Text(peer.profile.displayName) },
                            leadingContent = { ChatAvatar(peer.profile, Modifier.size(36.dp)) },
                            modifier = Modifier.clickable { quickAction = null; quickSend(peer.profile, action, "") })
                    }
                }
            },
            confirmButton = { TextButton(onClick = { quickAction = null }) { Text("Cancel") } })
    }
}

/**
 * v10.119.2 the stars strip: stars are the only new counter (the heart is just your character's heart again).
 * Your stars, and the next power they open ("Next: Natya’s Rain dance, 3 more stars").
 */
@Composable
internal fun HeartStrip(@Suppress("UNUSED_PARAMETER") streak: Int, modifier: Modifier = Modifier, stars: Int? = null,
                        nextUnlock: Pair<String, Int>? = null) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val starRev by Stars.changed.collectAsState()
    val picks = remember(starRev) { Stars.picksLeft(context) }
    var how by remember(starRev) { mutableStateOf(!Stars.howSeen(context)) }
    var picking by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(onClick = { how = !how }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("⭐", fontSize = 30.sp)
                Column(Modifier.weight(1f)) {
                    val n = stars ?: 0
                    Text("$n ${if (n == 1) "star" else "stars"}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(if (nextUnlock == null) "Every power is open" else if (picks > 0) Stars.canOpenLine(context) else "+${StarRules.DAILY_GIFT} every day. Tap to see how", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (picks > 0 && nextUnlock != null) Button(onClick = { picking = true }, contentPadding = PaddingValues(horizontal = 14.dp)) {
                    Text("🔓 Open a power")
                } else if (nextUnlock != null) Column(Modifier.width(150.dp), horizontalAlignment = Alignment.End) {
                    val (_, goal) = nextUnlock
                    val have = stars ?: 0
                    val left = (goal - have).coerceAtLeast(0)
                    Text("Next power", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary, maxLines = 1)
                    LinearProgressIndicator(progress = { (1f - left.toFloat() / StarRules.PICK_EVERY).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).height(6.dp), color = Color(0xFFE0561B),
                        trackColor = Color(0xFFFFD9C2))
                    Text("$left more ${if (left == 1) "star" else "stars"}", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (how) StarsHowCard { how = false; Stars.markHowSeen(context) }
    }
    if (picking) PickPowerSheet { picking = false }
}

/** v10.127 once a day on Home: how many stars came, what they open, and that more come tomorrow. */
@Composable
internal fun TodaysGiftCard(gift: Int, stars: Int, openPower: () -> Unit, close: () -> Unit) {
    val n = stars / StarRules.POWER_COST
    Surface(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), shape = RoundedCornerShape(20.dp), color = Color(0xFFFFF8E1)) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("🎁 Today’s gift: +$gift ⭐", fontWeight = FontWeight.Bold, color = Color(0xFF6B4300))
            Text((if (n > 0) "You have $stars stars. That opens $n ${if (n == 1) "power" else "powers"}!" else "You have $stars stars. ${StarRules.POWER_COST} open a power.") +
                " Tomorrow you get ${StarRules.DAILY_GIFT} more.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF4A3A18))
            Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = close) { Text("Later") }
                if (n > 0) Button(onClick = { close(); openPower() }) { Text("🔓 Open a power") }
            }
        }
    }
}

/** v10.120.4 the short "how stars work" card: shown once on Home, and again when the star strip is tapped. */
@Composable
internal fun StarsHowCard(close: () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("How you earn stars", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            listOf(
                "Play with your character: +1, the first time each day",
                "A friend watches your surprise: +1, up to ${StarRules.WATCHED_DAILY_CAP} a day",
                "You and a friend both send something that day: +1 for each friend",
                "A new Slingshot level star: +1 each, up to ${StarRules.SLING_PER_LEVEL} per level, first win only",
                "Share PopPal or a video clip: +${StarRules.SHARE_STARS} each, once a day",
            ).forEach { Text("⭐ $it", style = MaterialTheme.typography.bodySmall) }
            Text("You also get a daily gift of ${StarRules.DAILY_GIFT} ⭐, even on days you don’t open PopPal. Open any locked power for ${StarRules.POWER_COST} ⭐.",
                style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = close, modifier = Modifier.align(Alignment.End)) { Text("Got it") }
        }
    }
}

/** v10.120.4 "Pick a power to unlock!": every locked power, character by character, each with Unlock. */
@Composable
internal fun PickPowerSheet(close: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val starRev by Stars.changed.collectAsState()
    val picks = remember(starRev) { Stars.picksLeft(context) }
    val locked = remember(starRev) { Stars.lockedPowers(context).groupBy { it.first } }
    LaunchedEffect(picks) { if (picks <= 0) close() }
    AlertDialog(onDismissRequest = close,
        confirmButton = { TextButton(onClick = close) { Text("Later") } },
        title = { Text("🔓 Open a power for ${StarRules.POWER_COST} ⭐") },
        text = {
            androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item { Text("You have ${Stars.balance(context)} ⭐, enough for $picks. Choose any power below.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                locked.forEach { (ch, list) ->
                    item(ch.id) { Text(ch.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 6.dp)) }
                    list.forEach { (_, pw) ->
                        item(ch.id + ":" + pw.id) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(pw.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(pw.blurb, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = { Stars.pick(context, ch, pw) }, enabled = picks > 0) { Text("Open") }
                            }
                        }
                    }
                }
            }
        })
}

/** v10.120.4 the small "+1 ⭐ what earned it" popup, for a few seconds after stars come. */
@Composable
internal fun StarEarnPill(modifier: Modifier = Modifier) {
    val earn by Stars.lastEarn.collectAsState()
    var shown by remember { mutableStateOf<StarEarn?>(null) }
    LaunchedEffect(earn) {
        val e = earn ?: return@LaunchedEffect
        if (System.nanoTime() - e.id > 60_000_000_000L) return@LaunchedEffect   // only fresh ones
        shown = e; kotlinx.coroutines.delay(3_500); if (shown == e) shown = null
    }
    shown?.let { e -> StarEarnChip(e, modifier) }
}

@Composable
internal fun StarEarnChip(e: StarEarn, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(50), color = Color(0xFFFFF3C4), shadowElevation = 4.dp) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("+${e.amount} ⭐", fontWeight = FontWeight.Bold, color = Color(0xFF8A5A00))
            Text(e.reason + if (e.pickReady) " · 🔓 Open a power!" else "", style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF3A2A00), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun skyColors(part: DayPart): List<Color> = when (part) {
    DayPart.MORNING -> listOf(Color(0xFFA9D8FF), Color(0xFFFFE1C2))
    DayPart.AFTERNOON -> listOf(Color(0xFF79C3FF), Color(0xFFD3EEFF))
    DayPart.EVENING -> listOf(Color(0xFFFFBC88), Color(0xFFD49CC8))
    DayPart.NIGHT -> listOf(Color(0xFF1B2250), Color(0xFF4A3B7C))
}

/** Sky, sun or moon, clouds or stars, and the grass the friends stand on. */
private fun drawScene(part: DayPart, scope: androidx.compose.ui.graphics.drawscope.DrawScope) = with(scope) {
    val grassTop = 168.dp.toPx().coerceAtMost(size.height * 0.6f)
    drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(skyColors(part), endY = grassTop + 40f))
    val w = size.width
    if (part == DayPart.NIGHT) {
        val star = Color(0xFFFFF7D6)
        listOf(0.12f to 0.30f, 0.30f to 0.18f, 0.46f to 0.42f, 0.62f to 0.22f, 0.22f to 0.62f, 0.55f to 0.65f, 0.9f to 0.55f)
            .forEach { (x, y) -> drawCircle(star, radius = 3.dp.toPx(), center = Offset(w * x, grassTop * y)) }
        drawCircle(Color(0xFFFFF3C4), radius = 24.dp.toPx(), center = Offset(w - 110.dp.toPx(), 96.dp.toPx()))
        drawCircle(Color(0xFF283066), radius = 20.dp.toPx(), center = Offset(w - 99.dp.toPx(), 88.dp.toPx()))
    } else {
        val sunY = when (part) { DayPart.MORNING -> 104.dp; DayPart.AFTERNOON -> 84.dp; else -> 112.dp }.toPx()
        drawCircle(Color(0xFFFFF0A0).copy(alpha = 0.95f), radius = 28.dp.toPx(), center = Offset(w - 100.dp.toPx(), sunY))
        val cloud = Color.White.copy(alpha = 0.9f)
        fun cloudAt(x: Float, y: Float, s: Float) {
            drawOval(cloud, topLeft = Offset(x, y), size = Size(64.dp.toPx() * s, 22.dp.toPx() * s))
            drawCircle(cloud, radius = 14.dp.toPx() * s, center = Offset(x + 26.dp.toPx() * s, y + 4.dp.toPx() * s))
        }
        cloudAt(w * 0.12f, 52.dp.toPx(), 1f)
        cloudAt(w * 0.46f, 88.dp.toPx(), 0.75f)
    }
    val grass = when (part) { DayPart.NIGHT -> Color(0xFF3E6B48); DayPart.EVENING -> Color(0xFF93C46F); else -> Color(0xFF9BCD78) }
    val hill = androidx.compose.ui.graphics.Path().apply {
        moveTo(0f, grassTop + 18f)
        quadraticTo(w * 0.5f, grassTop - 30f, w, grassTop + 10f)
        lineTo(w, size.height); lineTo(0f, size.height); close()
    }
    drawPath(hill, grass)
    val flower = if (part == DayPart.NIGHT) Color(0xFF8FA7FF) else Color(0xFFFFC94D)
    var y = grassTop + 90f
    var i = 0
    while (y < size.height - 20f) {
        val x = w * listOf(0.07f, 0.93f, 0.35f, 0.66f)[i % 4]
        drawCircle(flower, radius = 5.dp.toPx(), center = Offset(x, y))
        drawCircle(Color.White.copy(alpha = 0.8f), radius = 2.dp.toPx(), center = Offset(x, y))
        y += 150f; i++
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FriendInScene(
    peer: VisitPeer, switchedTo: String?, endsTonight: Boolean, bubble: Boolean, highlighted: Boolean, night: Boolean, modifier: Modifier,
    tap: () -> Unit, longPress: () -> Unit, chat: () -> Unit, surprise: () -> Unit,
) {
    val profile = peer.profile
    Column(modifier.padding(2.dp).background(if (highlighted) Color.White.copy(alpha = 0.55f) else Color.Transparent, RoundedCornerShape(22.dp))
        .combinedClickable(onClick = tap, onLongClick = longPress).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        // over the head: the Chat / Surprise bubble, else an unread cloud, else "New!", else "ends tonight"
        Box(Modifier.height(48.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            when {
                bubble -> Surface(shape = RoundedCornerShape(20.dp), color = Color.White, shadowElevation = 3.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Chat", Modifier.clickable(onClick = chat).padding(start = 10.dp, end = 7.dp, top = 9.dp, bottom = 9.dp),
                            color = Color(0xFF5B45A8), fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                            style = MaterialTheme.typography.labelMedium)
                        Box(Modifier.width(1.dp).height(20.dp).background(Color(0xFFCAC4D0)))
                        Text("Surprise", Modifier.clickable(onClick = surprise).padding(start = 7.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
                            color = Color(0xFF5B45A8), fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                            style = MaterialTheme.typography.labelMedium)
                    }
                }
                peer.unread > 0 -> Surface(shape = RoundedCornerShape(18.dp), color = Color.White, shadowElevation = 2.dp) {
                    Row(Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(peer.unreadPreview ?: "New message", style = MaterialTheme.typography.bodySmall, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 78.dp), color = Color(0xFF1F1B2E))
                        Box(Modifier.size(20.dp).background(Color(0xFFD93A3A), CircleShape), contentAlignment = Alignment.Center) {
                            Text(if (peer.unread > 9) "9+" else peer.unread.toString(), color = Color.White,
                                style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                switchedTo != null -> Surface(shape = RoundedCornerShape(16.dp), color = Color.White, shadowElevation = 2.dp) {
                    Column(Modifier.padding(horizontal = 8.dp, vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("✨ New!", style = MaterialTheme.typography.labelSmall, color = Color(0xFFE0561B), fontWeight = FontWeight.Bold)
                        Text("Now $switchedTo", style = MaterialTheme.typography.labelSmall, color = Color(0xFF1F1B2E),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                endsTonight -> Surface(shape = RoundedCornerShape(50), color = Color(0xFFFFE0B8)) {
                    Text("👋 ends tonight", Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall, color = Color(0xFFD5530F), fontWeight = FontWeight.Bold)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(104.dp).drawBehind {
            val w = size.width * 0.62f
            drawOval(Color.Black.copy(alpha = 0.10f), topLeft = Offset((size.width - w) / 2f, size.height - 16f), size = Size(w, 18f))
        }, contentAlignment = Alignment.Center) {
            LivingCharacter(profile, if (endsTonight && profile.status != VisitStatus.SLEEPING) MonkeyState.WAVE else profile.status.pose(),
                Modifier.size(100.dp))
            if (switchedTo != null) Text("✨", Modifier.align(Alignment.TopStart).padding(start = 6.dp), fontSize = 18.sp)
        }
        Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.95f), modifier = Modifier.padding(horizontal = 2.dp)) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(profile.displayName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color(0xFF1F1B2E), modifier = Modifier.widthIn(max = 70.dp))
                if (FireStreak.SHOWN && peer.streak > 0) Text("🔥${peer.streak}", style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFFE0561B), fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        if (profile.status != null) Text(profile.status.label, style = MaterialTheme.typography.labelSmall,
            color = if (night) Color(0xFFE8E6FF) else Color(0xFF2E3B22), maxLines = 1)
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
