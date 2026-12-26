package com.combo.monkeycompanion.visits

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.ui.CharacterPreviewView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * v10.115 (guest powers plan, step 1: layout): the big Play button in the middle of the nav bar opens this screen.
 * Tabs Powers, Gifts, Actions, Proposals and Games. Everything sends exactly as from a chat's Surprises sheet today;
 * the only new step is choosing the friend, because here you pick the thing first.
 * Games is today's Play list (mini-games, Slingshot, Shows…), passed in by the activity.
 */
internal val playTabs = listOf("⚡ Powers", "🎁 Gifts", "🎭 Actions", "💍 Proposals", "🎮 Games")

/** One thing ready to go once a friend is picked. */
internal data class PendingSend(val kind: VisitKind, val note: String, val label: String)

/** One row of the Powers tab's Recent strip. */
internal data class RecentPower(val kind: VisitKind, val note: String, val label: String)

internal object PlayRecent {
    private const val KEY = "play_recent_powers"
    private fun prefs(c: Context) = c.getSharedPreferences("settai_play", Context.MODE_PRIVATE)
    fun read(c: Context): List<RecentPower> = prefs(c).getString(KEY, "").orEmpty().split('\n').mapNotNull { line ->
        val parts = line.split('\t')
        if (parts.size != 3) return@mapNotNull null
        val kind = VisitKind.fromWire(parts[0]).takeIf { it != VisitKind.UNKNOWN && it != VisitKind.TEXT } ?: return@mapNotNull null
        RecentPower(kind, parts[1], parts[2])
    }
    fun add(c: Context, p: RecentPower) {
        val list = (listOf(p) + read(c).filterNot { it.kind == p.kind && it.note == p.note }).take(4)
        prefs(c).edit().putString(KEY, list.joinToString("\n") { "${it.kind.wire}\t${it.note}\t${it.label.replace('\t', ' ')}" }).apply()
    }
}

/** A face in the Powers grid: your own character, the shared ("Everyone") powers, or a guest that comes later. */
internal sealed class PowerFace {
    data class Mine(val character: Character) : PowerFace()
    object Everyone : PowerFace()
    data class Guest(val character: Character) : PowerFace()
}

@Composable
internal fun PlayHub(
    modifier: Modifier = Modifier,
    initialTab: Int = 0,
    games: @Composable ColumnScope.() -> Unit,
) {
    val context = LocalContext.current
    val client = remember(context) { VisitClient(context) }
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    var home by remember { mutableStateOf<VisitHome?>(null) }
    var pending by remember { mutableStateOf<PendingSend?>(null) }
    var preview by remember { mutableStateOf<VisitMessage?>(null) }
    var recent by remember { mutableStateOf(PlayRecent.read(context)) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(client) {
        if (!client.registered) return@LaunchedEffect
        home = client.cachedChats() ?: home
        runCatching { client.syncChats() }.onSuccess { home = it }
    }

    fun previewOf(kind: VisitKind, note: String) {
        val look = runCatching { client.selectedAppearance() }.getOrNull()
        val power = if (kind == VisitKind.POWER) VisitPowerShow.cleanId(note) else null
        preview = VisitMessage(-System.currentTimeMillis(), "me", look?.character ?: CharacterRegistry.current.id,
            if (power != null) kind.actionLabel else note.ifEmpty { kind.actionLabel }, kind,
            appearance = look?.custom, wardrobe = look?.wardrobe, sent = System.currentTimeMillis(), power = power)
    }

    fun deliver(send: PendingSend, friend: VisitProfile) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                if (send.kind.isProposal) {
                    val thread = runCatching { client.cachedThread(friend.handle) }.getOrDefault(emptyList())
                    val (sent, friendsAt) = ProposalRules.fromThread(thread, friend.handle)
                    val days = if (ProposalRules.ENFORCE_WAIT) ProposalRules.daysLeft(ProposalRules.nextAllowedAt(
                        maxOf(sent, ProposalRules.savedSentAt(context, friend.handle)), friendsAt)) else 0
                    if (days > 0) {
                        toast(context, "You can propose to ${friend.displayName} again in $days ${if (days == 1) "day" else "days"}.")
                        return@launch
                    }
                }
                client.send(friend.handle, send.note, UUID.randomUUID().toString(), send.kind)
                if (send.kind.isProposal) ProposalRules.markSent(context, friend.handle)
                if (send.kind == VisitKind.POWER && CharacterRegistry.current.hiddenPowers.any { it.id == send.note })
                    KaruppuThunderRules.markSent(context)
                if (send.kind.category == VisitCategory.POWER) {
                    PlayRecent.add(context, RecentPower(send.kind, send.note, send.label))
                    recent = PlayRecent.read(context)
                }
                context.getSharedPreferences("settai_v3", Context.MODE_PRIVATE).edit().putBoolean("sent_first_visit", true).apply()
                toast(context, "${send.label} sent to ${friend.displayName}")
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (failure: Exception) {
                toast(context, "Not sent: " + sendFailureReason(failure, send.kind, client.configured))
            } finally {
                busy = false
            }
        }
    }

    Column(modifier) {
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 12.dp) {
            playTabs.forEachIndexed { index, title ->
                Tab(selected = tab == index, onClick = { tab = index },
                    text = { Text(title, maxLines = 1, softWrap = false) })
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (tab) {
                0 -> PlayPowersTab(CharacterRegistry.current, recent, enabled = !busy,
                    preview = ::previewOf, send = { pending = it })
                1 -> PlayGiftsTab(enabled = !busy, preview = ::previewOf, send = { pending = it })
                2 -> {
                    Hint("Tap one, then pick a friend. It plays right on their screen.")
                    KindGrid(kinds = VisitKind.emotes + listOf(VisitKind.HEART, VisitKind.SAFE), selected = null, enabled = !busy,
                        onPick = { pending = PendingSend(it, "", it.actionLabel) })
                }
                3 -> PlayProposalsTab(enabled = !busy, preview = ::previewOf, send = { pending = it })
                else -> games()
            }
        }
    }

    pending?.let { send ->
        FriendPicker(home?.peers.orEmpty(), send.label, registered = client.registered, close = { pending = null }) { friend ->
            pending = null
            deliver(send, friend)
        }
    }
    preview?.let { message -> PreviewStage(message) { preview = null } }
}

private fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The faces in the Powers grid, in order: you, the shared powers, then the guests (sendable in a later build). */
internal fun powerFaces(me: Character): List<PowerFace> =
    listOf(PowerFace.Mine(me), PowerFace.Everyone) +
        CharacterRegistry.all.filter { it.id != me.id && it.id != "chittu" }.map { PowerFace.Guest(it) }

@Composable
internal fun PlayPowersTab(
    me: Character,
    recent: List<RecentPower>,
    enabled: Boolean,
    preview: (VisitKind, String) -> Unit,
    send: (PendingSend) -> Unit,
    openFace: PowerFace? = null,
) {
    var open by remember(openFace) { mutableStateOf(openFace) }
    var guestNote by remember { mutableStateOf<Character?>(null) }
    Hint("Pick a character, then one of its powers. Your character asks “May I show?” on your friend’s phone first.")
    if (recent.isNotEmpty()) {
        Text("Recent", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            recent.forEach { r ->
                AssistChip(onClick = { send(PendingSend(r.kind, r.note, r.label)) }, enabled = enabled,
                    label = { Text(r.label, maxLines = 1) })
            }
        }
    }
    Text("Characters", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    powerFaces(me).chunked(4).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { face ->
                FaceTile(face, Modifier.weight(1f)) {
                    if (face is PowerFace.Guest) guestNote = face.character else open = face
                }
            }
            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    open?.let { face -> PowersPopup(face, enabled, close = { open = null }, preview = preview, send = { open = null; send(it) }) }
    guestNote?.let { guest ->
        AlertDialog(onDismissRequest = { guestNote = null },
            confirmButton = { TextButton(onClick = { guestNote = null }) { Text("OK") } },
            title = { Text("${guest.name} as a guest star") },
            text = { Text("Soon your character can bring ${guest.name} along and send ${guest.name}’s powers as a surprise. " +
                "For now you can send your own character’s powers and the shared ones.") })
    }
}

@Composable
private fun FaceTile(face: PowerFace, modifier: Modifier, onClick: () -> Unit) {
    val guest = face is PowerFace.Guest
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(18.dp),
        color = when (face) {
            is PowerFace.Mine -> MaterialTheme.colorScheme.primaryContainer
            PowerFace.Everyone -> MaterialTheme.colorScheme.tertiaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        }) {
        Column(Modifier.padding(vertical = 8.dp, horizontal = 4.dp).alpha(if (guest) 0.45f else 1f),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(58.dp), contentAlignment = Alignment.Center) {
                when (face) {
                    is PowerFace.Mine -> AndroidView(factory = { CharacterPreviewView(it, face.character, animated = false) },
                        update = { if (it.who.id != face.character.id) it.who = face.character }, modifier = Modifier.fillMaxSize())
                    is PowerFace.Guest -> AndroidView(factory = { CharacterPreviewView(it, face.character, animated = false) },
                        update = { if (it.who.id != face.character.id) it.who = face.character }, modifier = Modifier.fillMaxSize())
                    PowerFace.Everyone -> Text("⚡", fontSize = 34.sp)
                }
            }
            Text(when (face) {
                is PowerFace.Mine -> face.character.name
                is PowerFace.Guest -> if (face.character.id == "billa") "Billa" else face.character.name
                PowerFace.Everyone -> "Everyone"
            }, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(when (face) {
                is PowerFace.Mine -> "You"
                PowerFace.Everyone -> "Shared"
                else -> "Soon"
            }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A power card in the popup: name, one line, Preview and Send. */
internal data class PowerCard(val kind: VisitKind, val note: String, val title: String, val blurb: String,
                              val emoji: String, val lockedDays: Int = 0)

internal fun powerCards(context: Context?, face: PowerFace): List<PowerCard> = when (face) {
    is PowerFace.Mine -> {
        val me = face.character
        val days = context?.let { KaruppuThunderRules.daysLeft(KaruppuThunderRules.nextSendAt(it)) } ?: 0
        VisitPowerShow.sendable(me).map { PowerCard(VisitKind.POWER, it.id, it.title, it.blurb, "✨") } +
            me.hiddenPowers.map { PowerCard(VisitKind.POWER, it.id, it.title, "${it.blurb}. Once a week.", "🌩️", days) } +
            (if (VisitPowerShow.sendable(me).isEmpty()) listOf(PowerCard(VisitKind.POWER, "", VisitKind.POWER.label,
                "Your character’s superpower", VisitKind.POWER.emoji)) else emptyList())
    }
    PowerFace.Everyone -> VisitKind.powers.filter { it != VisitKind.POWER }.map {
        PowerCard(it, "", it.label, "Any character can send this one", it.emoji)
    }
    is PowerFace.Guest -> emptyList()
}

@Composable
private fun PowersPopup(face: PowerFace, enabled: Boolean, close: () -> Unit,
                        preview: (VisitKind, String) -> Unit, send: (PendingSend) -> Unit) {
    val context = LocalContext.current
    val cards = remember(face) { powerCards(context, face) }
    AlertDialog(onDismissRequest = close,
        confirmButton = { TextButton(onClick = close) { Text("Close") } },
        title = { Text(when (face) {
            is PowerFace.Mine -> "${face.character.name}’s powers"
            else -> "Shared powers"
        }) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(cards, key = { it.kind.wire + it.note }) { card ->
                    PowerCardRow(card, enabled,
                        preview = { close(); preview(card.kind, card.note) },
                        send = { send(PendingSend(card.kind, card.note, "${card.emoji} ${card.title}")) })
                }
            }
        })
}

@Composable
internal fun PowerCardRow(card: PowerCard, enabled: Boolean, preview: () -> Unit, send: () -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("${card.emoji} ${card.title}", fontWeight = FontWeight.SemiBold)
            Text(if (card.lockedDays > 0) "You can send it again in ${card.lockedDays} ${if (card.lockedDays == 1) "day" else "days"}."
                else card.blurb, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = preview, contentPadding = PaddingValues(horizontal = 14.dp)) { Text("👀 Preview") }
                Button(onClick = send, enabled = enabled && card.lockedDays == 0,
                    contentPadding = PaddingValues(horizontal = 18.dp)) { Text("Send") }
            }
        }
    }
}

@Composable
private fun PlayGiftsTab(enabled: Boolean, preview: (VisitKind, String) -> Unit, send: (PendingSend) -> Unit) {
    var gift by remember { mutableStateOf(VisitKind.gifts.firstOrNull()) }
    var note by remember { mutableStateOf("") }
    Hint("Pick a gift, add a line if you like, then choose who gets it.")
    KindGrid(kinds = VisitKind.gifts, selected = gift, enabled = enabled, onPick = { gift = it })
    val picked = gift ?: return
    OutlinedTextField(note, { raw -> note = raw.replace('\n', ' ').replace('\r', ' ').take(GIFT_NOTE_MAX_CHARS) },
        modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = enabled,
        label = { Text("Optional one-line note") }, placeholder = { Text(picked.defaultRevealLine) },
        supportingText = { Text("${note.length}/$GIFT_NOTE_MAX_CHARS") })
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { preview(picked, sanitizeGiftNote(note)) }) { Text("👀 Preview") }
        Button(onClick = { send(PendingSend(picked, sanitizeGiftNote(note), picked.actionLabel)) }, enabled = enabled,
            modifier = Modifier.weight(1f)) { Text("Choose a friend") }
    }
}

@Composable
private fun PlayProposalsTab(enabled: Boolean, preview: (VisitKind, String) -> Unit, send: (PendingSend) -> Unit) {
    var picked by remember { mutableStateOf(VisitKind.PROPOSE_RING) }
    var line by remember { mutableStateOf("") }
    val myCharacter = runCatching { com.combo.monkeycompanion.ai.ChatHub.settings.characterId }.getOrDefault("")
    val lookOk = proposalLookAllowed(myCharacter)
    Hint("Your character asks first, then kneels and proposes. They can answer “Yes!”, “Let's stay friends” or “Not now”.")
    KindGrid(kinds = VisitKind.proposals, selected = picked, enabled = enabled, onPick = { picked = it })
    Text("Say it your way", style = MaterialTheme.typography.labelLarge)
    politeProposalLines.forEach { polite ->
        Surface(onClick = { line = polite }, enabled = enabled, shape = RoundedCornerShape(12.dp),
            color = if (line == polite) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth()) {
            Text(polite, Modifier.padding(horizontal = 12.dp, vertical = 9.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
    OutlinedTextField(line, { raw -> line = raw.replace('\n', ' ').replace('\r', ' ').take(GIFT_NOTE_MAX_CHARS) },
        modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = enabled,
        label = { Text("Your words (optional)") }, placeholder = { Text(picked.defaultRevealLine) })
    if (!lookOk) Text("Proposals need an adult-looking character. Set your character's age to Adult or Senior in Character Studio.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { preview(picked, sanitizeGiftNote(line)) }) { Text("👀 Preview") }
        Button(onClick = { send(PendingSend(picked, sanitizeGiftNote(line), picked.actionLabel)) },
            enabled = enabled && lookOk, modifier = Modifier.weight(1f)) { Text("Choose who") }
    }
}

/** Friends for a send: whose fire streak ends soon first, then the most recent chats. */
internal fun pickerOrder(peers: List<VisitPeer>, now: Long = System.currentTimeMillis()): List<VisitPeer> =
    peers.sortedWith(compareByDescending<VisitPeer> { streakEndsTonight(it, now) }.thenByDescending { it.latest })

/** The fire streak with this friend ends within the next 12 hours (shown as "ends tonight"). */
internal fun streakEndsTonight(peer: VisitPeer, now: Long = System.currentTimeMillis()): Boolean {
    if (peer.streak <= 0) return false
    val endsAt = peer.streakEndsAt ?: return streakEndingSoon(peer, now)
    return endsAt - now in 1..(12 * 60 * 60_000L)
}

@Composable
internal fun FriendPicker(peers: List<VisitPeer>, label: String, registered: Boolean, close: () -> Unit, pick: (VisitProfile) -> Unit) {
    val ordered = remember(peers) { pickerOrder(peers) }
    AlertDialog(onDismissRequest = close,
        confirmButton = { TextButton(onClick = close) { Text("Cancel") } },
        title = { Text("Send $label to…") },
        text = {
            if (ordered.isEmpty()) Text(if (registered) "No friends yet. Tap the people button on Home to add one."
                else "Pick your username first: tap the people button on Home.")
            else LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(ordered, key = { it.profile.handle }) { peer ->
                    ListItem(headlineContent = { Text(peer.profile.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = {
                            val bits = listOfNotNull(peer.streak.takeIf { it > 0 }?.let { "🔥 $it" },
                                "ends tonight".takeIf { streakEndsTonight(peer) })
                            if (bits.isNotEmpty()) Text(bits.joinToString(" · "))
                        },
                        leadingContent = { ChatAvatar(peer.profile, Modifier.size(40.dp)) },
                        modifier = Modifier.clickable { pick(peer.profile) })
                }
            }
        })
}

/** The preview: it plays on a stage on your own phone, exactly as the chat's preview does. Nothing is sent. */
@Composable
internal fun PreviewStage(message: VisitMessage, close: () -> Unit) {
    var progress by remember(message.id) { mutableFloatStateOf(0f) }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color(0xF2121826))) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Preview (not sent)", Modifier.weight(1f), color = Color.White, style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = close) { Text("Close", color = Color.White) }
                }
                Spacer(Modifier.weight(1f))
                StageActor(message, "You", { true }, Modifier.fillMaxWidth().height(260.dp),
                    onProgress = { active, p -> progress = if (active) p else 0f }) { close() }
                Text("This is how your friend sees it", color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                Spacer(Modifier.weight(1f))
            }
            if (message.kind.fullScreenFx && progress > 0f) key(message.id) {
                AndroidView(factory = { ctx -> VisitFullScreenFxView(ctx, message) }, update = { it.updateProgress(progress) },
                    modifier = Modifier.fillMaxSize())
            }
        }
    }
}
