package com.combo.monkeycompanion.visits

import android.content.Context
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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

/** v10.116: powers you have already seen (previewed or sent): they send straight away, the rest need one preview first. */
internal object PowerSeen {
    private fun prefs(c: Context) = c.getSharedPreferences("settai_play", Context.MODE_PRIVATE)
    fun key(kind: VisitKind, note: String) = "${kind.wire}:$note"
    fun all(c: Context): Set<String> = prefs(c).getStringSet("seen_powers", emptySet()).orEmpty()
    fun mark(c: Context, kind: VisitKind, note: String) {
        if (!kind.isSurprise) return
        prefs(c).edit().putStringSet("seen_powers", all(c) + key(kind, note)).apply()
    }
}

/** What a send to several friends came to, in plain words. */
internal fun sentSummary(sent: List<String>, failed: List<String>): String = when {
    sent.isEmpty() -> "Not sent"
    sent.size == 1 -> "Sent to ${sent[0]}!"
    sent.size == 2 -> "Sent to ${sent[0]} and ${sent[1]}!"
    else -> "Sent to ${sent.size} friends!"
} + if (failed.isNotEmpty() && sent.isNotEmpty()) " (not to ${failed.joinToString()})" else ""

/** v10.119.3 names in plain words: "Asha", "Asha and Ravi", "Asha, Ravi and Meena", "Asha, Ravi, Meena and 4 more". */
internal fun namesLine(names: List<String>, show: Int = 3): String = when {
    names.isEmpty() -> ""
    names.size == 1 -> names[0]
    names.size <= show -> names.dropLast(1).joinToString(", ") + " and " + names.last()
    else -> names.take(show).joinToString(", ") + " and ${names.size - show} more"
}

/**
 * v10.119.3 what the last send from Play came to, shown in a box on top of everything right after the send
 * (and while it goes), so you always see whether it went and who got it.
 */
internal data class SendNotice(
    val label: String,
    val to: List<String>,
    val sent: List<String> = emptyList(),
    val failed: List<String> = emptyList(),
    val reason: String? = null,
    val done: Boolean = false,
) {
    val ok get() = done && failed.isEmpty() && sent.isNotEmpty()
    val headline get() = when {
        !done -> if (to.size == 1) "Sending to ${to[0]}…" else "Sending to ${to.size} friends…"
        sent.isEmpty() -> "Not sent"
        failed.isEmpty() -> if (sent.size == 1) "Sent to ${sent[0]}" else "Sent to ${sent.size} friends"
        else -> "Sent to ${sent.size} of ${sent.size + failed.size}"
    }
    /** The line under the headline: who got it, then who didn't and why. */
    val details get() = listOfNotNull(
        if (done && sent.size > 1) "$label went to ${namesLine(sent, 5)}." else if (done && sent.size == 1) "$label is on its way." else null,
        if (failed.isNotEmpty()) "Not sent to ${namesLine(failed, 5)}${reason?.let { ": $it" } ?: "."}" else null,
    ).joinToString("\n")
}

/** v10.119.3 the last send, kept so Play can say "Last sent: … to Asha and Ravi". */
internal object PlayLastSent {
    private const val PREFS = "settai_play_last"
    fun save(context: Context, label: String, to: List<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("line", "$label to ${namesLine(to)}").putLong("at", System.currentTimeMillis()).apply()
    }
    fun read(context: Context): Pair<String, Long>? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val line = prefs.getString("line", null) ?: return null
        return line to prefs.getLong("at", 0L)
    }
}

/**
 * v10.116: one sender for every way in (the Play button, a character's page, the Surprise button in a chat):
 * the friend picker (several friends at once), the preview stage, the proposal wait, Recent and "Sent!" feedback.
 * With [friend] set (a chat or a friend on Home) there is no picker and [sendDirect] sends it the chat's way.
 */
internal class PlaySender(
    private val context: Context,
    private val client: VisitClient,
    private val scope: kotlinx.coroutines.CoroutineScope,
    val friend: VisitProfile?,
    private val sendDirect: ((VisitKind, String) -> Unit)?,
) {
    var home by mutableStateOf<VisitHome?>(null)
    var pending by mutableStateOf<PendingSend?>(null)
    var previewing by mutableStateOf<VisitMessage?>(null)
    var recent by mutableStateOf(PlayRecent.read(context))
    var seen by mutableStateOf(PowerSeen.all(context))
    var busy by mutableStateOf(false)
    /** The card that was just sent (its key) and the line to show on it for a moment. */
    var justSent by mutableStateOf<Pair<String, String>?>(null)
    /** v10.119.3 the box that says it is going, then whether it went and to whom. */
    var notice by mutableStateOf<SendNotice?>(null)
    var last by mutableStateOf(PlayLastSent.read(context))

    fun known(kind: VisitKind, note: String): Boolean = !kind.isSurprise || PowerSeen.key(kind, note) in seen

    fun preview(kind: VisitKind, note: String) {
        val look = runCatching { client.selectedAppearance() }.getOrNull()
        val power = if (kind == VisitKind.POWER) VisitPowerShow.cleanId(note) else null
        previewing = VisitMessage(-System.currentTimeMillis(), "me", look?.character ?: CharacterRegistry.current.id,
            if (power != null) kind.actionLabel else note.ifEmpty { kind.actionLabel }, kind,
            appearance = look?.custom, wardrobe = look?.wardrobe, sent = System.currentTimeMillis(), power = power)
        PowerSeen.mark(context, kind, note)
    }

    fun previewClosed() { previewing = null; seen = PowerSeen.all(context) }

    /** Send button: straight to the chat's friend, or open the picker. */
    fun request(send: PendingSend) {
        if (friend != null) deliver(send, listOf(friend)) else pending = send
    }

    private fun proposalDaysLeft(friend: VisitProfile, thread: List<VisitMessage>): Int {
        val (sent, friendsAt) = ProposalRules.fromThread(thread, friend.handle)
        return if (ProposalRules.ENFORCE_WAIT) ProposalRules.daysLeft(ProposalRules.nextAllowedAt(
            maxOf(sent, ProposalRules.savedSentAt(context, friend.handle)), friendsAt)) else 0
    }

    fun deliver(send: PendingSend, friends: List<VisitProfile>) {
        if (busy || friends.isEmpty()) return
        busy = true
        notice = SendNotice(send.label, friends.map { it.displayName })
        scope.launch {
            val sentTo = mutableListOf<String>()
            val failed = mutableListOf<String>()
            var reason: String? = null
            try {
                for (f in friends) {
                    if (send.kind.isProposal) {
                        val thread = runCatching { client.cachedThread(f.handle) }.getOrDefault(emptyList())
                        val days = proposalDaysLeft(f, thread)
                        if (days > 0) { failed += f.displayName; reason = "you can propose to ${f.displayName} again in $days ${if (days == 1) "day" else "days"}"; continue }
                    }
                    try {
                        if (sendDirect != null && f.handle == friend?.handle) sendDirect.invoke(send.kind, send.note)
                        else client.send(f.handle, send.note, UUID.randomUUID().toString(), send.kind)
                        sentTo += f.displayName
                        if (send.kind.isProposal) ProposalRules.markSent(context, f.handle)
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (failure: Exception) {
                        failed += f.displayName
                        reason = sendFailureReason(failure, send.kind, client.configured)
                    }
                }
                if (sentTo.isNotEmpty()) {
                    val powerId = GuestPower.decode(send.note)?.second ?: send.note
                    val by = GuestPower.decode(send.note)?.first?.let { CharacterRegistry.byId(it) } ?: CharacterRegistry.current
                    if (send.kind == VisitKind.POWER && by.hiddenPowers.any { it.id == powerId }) KaruppuThunderRules.markSent(context)
                    if (send.kind.isSurprise) {
                        PlayRecent.add(context, RecentPower(send.kind, send.note, send.label))
                        recent = PlayRecent.read(context)
                        PowerSeen.mark(context, send.kind, send.note)
                        seen = PowerSeen.all(context)
                    }
                    context.getSharedPreferences("settai_v3", Context.MODE_PRIVATE).edit().putBoolean("sent_first_visit", true).apply()
                }
                val line = sentSummary(sentTo, failed)
                justSent = PowerSeen.key(send.kind, send.note) to line
                if (sentTo.isNotEmpty()) { PlayLastSent.save(context, send.label, sentTo); last = PlayLastSent.read(context) }
                notice = SendNotice(send.label, friends.map { it.displayName }, sentTo, failed, reason ?: "try again", done = true)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (failure: Exception) {
                notice = SendNotice(send.label, friends.map { it.displayName }, sentTo,
                    friends.map { it.displayName } - sentTo.toSet(), sendFailureReason(failure, send.kind, client.configured), done = true)
            } finally {
                busy = false
            }
        }
    }
}

@Composable
internal fun rememberPlaySender(friend: VisitProfile? = null, sendDirect: ((VisitKind, String) -> Unit)? = null): PlaySender {
    val context = LocalContext.current
    val client = remember(context) { VisitClient(context) }
    val scope = rememberCoroutineScope()
    val sender = remember(friend?.handle) { PlaySender(context, client, scope, friend, sendDirect) }
    LaunchedEffect(sender) {
        if (friend != null || !client.registered) return@LaunchedEffect
        sender.home = client.cachedChats() ?: sender.home
        runCatching { client.syncChats() }.onSuccess { sender.home = it }
    }
    LaunchedEffect(sender.justSent) { if (sender.justSent != null) { kotlinx.coroutines.delay(8_000); sender.justSent = null } }
    // a send that fully went closes its box by itself; one that failed (even in part) waits for OK
    LaunchedEffect(sender.notice) { val n = sender.notice; if (n != null && n.ok) { kotlinx.coroutines.delay(4_000); if (sender.notice == n) sender.notice = null } }
    return sender
}

/** The picker and the preview stage for a [PlaySender] (draw once, after the screen). */
@Composable
internal fun PlaySenderDialogs(sender: PlaySender) {
    sender.pending?.let { send ->
        FriendPicker(sender.home?.peers.orEmpty(), send.label, registered = VisitClient(LocalContext.current).registered,
            multi = !send.kind.isProposal, close = { sender.pending = null }) { friends ->
            sender.pending = null
            sender.deliver(send, friends)
        }
    }
    sender.previewing?.let { message -> PreviewStage(message) { sender.previewClosed() } }
    sender.notice?.let { notice -> SendNoticeBox(notice) { sender.notice = null } }
}

/** v10.119.3 the box after Send: a spinner while it goes, then a tick with who got it, or what failed and why. */
@Composable
internal fun SendNoticeBox(notice: SendNotice, close: () -> Unit) {
    Dialog(onDismissRequest = { if (notice.done) close() }) { SendNoticeCard(notice, close = close) }
}

@Composable
internal fun SendNoticeCard(notice: SendNotice, spinner: Boolean = true, close: () -> Unit) {
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, tonalElevation = 6.dp) {
        Column(Modifier.padding(24.dp).widthIn(min = 260.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!notice.done) { if (spinner) CircularProgressIndicator(Modifier.size(40.dp)) else Text("⏳", fontSize = 38.sp) }
            else Text(if (notice.ok) "✅" else "⚠️", fontSize = 38.sp)
            Text(notice.headline, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(notice.label, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            if (notice.details.isNotEmpty()) Text(notice.details, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                color = if (notice.failed.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            if (notice.done) TextButton(onClick = close, modifier = Modifier.align(Alignment.End)) { Text("OK") }
        }
    }
}

@Composable
internal fun PlayHub(
    modifier: Modifier = Modifier,
    initialTab: Int = 0,
    friend: VisitProfile? = null,
    sendDirect: ((VisitKind, String) -> Unit)? = null,
    enabled: Boolean = true,
    games: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val sender = rememberPlaySender(friend, sendDirect)
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    val tabs = if (games != null) playTabs else playTabs.dropLast(1)
    val on = enabled && !sender.busy
    Column(modifier) {
        ScrollableTabRow(selectedTabIndex = tab.coerceAtMost(tabs.lastIndex), edgePadding = 12.dp) {
            tabs.forEachIndexed { index, title ->
                Tab(selected = tab == index, onClick = { tab = index }, text = { Text(title, maxLines = 1, softWrap = false) })
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            sender.last?.takeIf { friend == null }?.let { (line, at) ->
                Text("✅ Last sent: $line · ${android.text.format.DateUtils.getRelativeTimeSpanString(at, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS)}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            when (tab) {
                0 -> PlayPowersTab(CharacterRegistry.current, sender.recent, enabled = on, preview = sender::preview,
                    send = sender::request, known = sender::known, justSent = sender.justSent)
                1 -> PlayGiftsTab(enabled = on, preview = sender::preview, send = sender::request,
                    sendLabel = if (friend != null) "Send" else "Choose friends")
                2 -> {
                    Hint(if (friend != null) "Tap one. It plays right on ${friend.displayName}’s screen."
                        else "Tap one, then pick friends. It plays right on their screen.")
                    KindGrid(kinds = VisitKind.emotes + listOf(VisitKind.HEART, VisitKind.SAFE), selected = null, enabled = on,
                        onPick = { sender.request(PendingSend(it, "", it.actionLabel)) })
                }
                3 -> PlayProposalsTab(enabled = on, preview = sender::preview, send = sender::request, chooseLabel = if (friend != null) "Propose" else "Choose who")
                else -> games?.invoke(this)
            }
        }
    }
    PlaySenderDialogs(sender)
}

/**
 * v10.116 the Surprise button in a chat (and on a friend's bubble on Home): the same tabs as Play, with that
 * friend already chosen, full screen. It stays open after a send so you can send another.
 */
@Composable
internal fun SurpriseSheet(friend: VisitProfile, enabled: Boolean, close: () -> Unit, send: (VisitKind, String) -> Unit) {
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = close) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("🎁 Surprise for ${friend.displayName}", style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("They only find out what it is when they watch it", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                PlayHub(Modifier.weight(1f).fillMaxWidth(), friend = friend, sendDirect = send, enabled = enabled)
            }
        }
    }
}

/** v10.116: a character's page, Powers: the same power cards with Preview and Send, then the friend picker. */
@Composable
internal fun CharacterPowersPanel(character: Character) {
    val context = LocalContext.current
    val sender = rememberPlaySender()
    val mine = character.id == CharacterRegistry.current.id
    val custom = CharacterRegistry.all.none { it.id == character.id }
    val starRev by Stars.changed.collectAsState()
    val cards = remember(character.id, starRev) { powerCards(context, if (mine) PowerFace.Mine(character) else PowerFace.Guest(character)) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Send ${character.name}’s powers", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        val (openNow, allNow) = remember(character.id, starRev) { Stars.openCount(context, character) }
        if (!custom) Text("⭐ You have ${remember(starRev) { Stars.balance(context) }} stars", style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        if (!custom && allNow > 0) Hint(if (openNow >= allNow) "All ${allNow} powers are open."
            else "$openNow of $allNow powers open. Open any other one for ${StarRules.POWER_COST} ⭐. You get ${StarRules.DAILY_GIFT} ⭐ free every day.")
        if (!mine && custom) Hint("Start with ${character.name} to send these to friends.")
        else if (!mine) Hint("Your ${CharacterRegistry.current.name} brings ${character.name} along as a guest star.")
        cards.forEach { card ->
            PowerCardRow(card, enabled = (mine || !custom) && !sender.busy, known = sender.known(card.kind, card.note),
                justSent = sender.justSent?.takeIf { it.first == PowerSeen.key(card.kind, card.note) }?.second,
                preview = { sender.preview(card.kind, card.note) },
                send = { sender.request(PendingSend(card.kind, card.note, "${card.emoji} ${card.title}")) })
        }
    }
    PlaySenderDialogs(sender)
}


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
    known: (VisitKind, String) -> Boolean = { _, _ -> true },
    justSent: Pair<String, String>? = null,
) {
    val context = LocalContext.current
    var open by remember(openFace) { mutableStateOf(openFace) }
    val starRev by Stars.changed.collectAsState()
    val stars = remember(starRev) { Stars.balance(context) }
    // v10.120.7 the star strip lives here (and on the character page), not on Home
    val anyLocked = remember(starRev) { Stars.lockedPowers(context).isNotEmpty() }
    HeartStrip(0, stars = stars, nextUnlock = ("your next power" to stars + Stars.starsToNextPick(context)).takeIf { anyLocked })
    Hint("Pick a character, then a power. Every character has one power open; open any other for ${StarRules.POWER_COST} ⭐. Proposals, gifts, actions and games are always free.")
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
                val ch = (face as? PowerFace.Mine)?.character ?: (face as? PowerFace.Guest)?.character
                val goal = ch?.let { Stars.nextGoal(context, it) }
                val counts = ch?.let { Stars.openCount(context, it) }
                FaceTile(face, Modifier.weight(1f), goal, stars, counts) {
                    open = face
                }
            }
            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    // v10.116: the popup stays open after a send ("Sent to 3 friends!" on the card), so you can send another
    open?.let { face -> PowersPopup(face, enabled, known, justSent, close = { open = null }, preview = preview, send = send) }
}

@Composable
private fun FaceTile(face: PowerFace, modifier: Modifier, goal: Int?, stars: Int, counts: Pair<Int, Int>?, onClick: () -> Unit) {
    val guest = face is PowerFace.Guest
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(18.dp),
        color = when (face) {
            is PowerFace.Mine -> MaterialTheme.colorScheme.primaryContainer
            PowerFace.Everyone -> MaterialTheme.colorScheme.tertiaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        }) {
        Column(Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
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
            val open = counts?.let { (o, all) -> if (o < all) " · $o/$all" else "" }.orEmpty()
            Text(when (face) {
                is PowerFace.Mine -> "You$open"
                PowerFace.Everyone -> "Shared"
                else -> "Guest$open"
            }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            if (goal != null) LinearProgressIndicator(progress = { (1f - (goal - stars).toFloat() / StarRules.PICK_EVERY).coerceIn(0f, 1f) },
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp).fillMaxWidth().height(4.dp))
        }
    }
}

/** A power card in the popup: name, one line, Preview and Send. */
internal data class PowerCard(val kind: VisitKind, val note: String, val title: String, val blurb: String,
                              val emoji: String, val lockedDays: Int = 0,
                              /** v10.116 stars: why it can't be sent yet ("Earn 20 stars to unlock"), null = it can. */
                              val lockedLabel: String? = null,
                              /** A locked character's one free power can still be previewed. */
                              val canPreview: Boolean = false,
                              /** v10.120.4 "character:power" when a pick is ready to open this locked power. */
                              val unlockKey: String? = null,
                              /** v10.127 "character:power" of a character's own power, locked or open. */
                              val openKey: String? = null)

internal fun powerCards(context: Context?, face: PowerFace): List<PowerCard> = when (face) {
    is PowerFace.Mine -> characterCards(context, face.character)
    PowerFace.Everyone -> VisitKind.powers.filter { it != VisitKind.POWER }.map {
        PowerCard(it, "", it.label, "Any character can send this one", it.emoji)
    }
    is PowerFace.Guest -> characterCards(context, face.character, guest = true)
}

/**
 * v10.119.2 a character's power cards with their locks: its first power is open from day one (preview and send); each
 * other power shows "Earn N stars to unlock" until the stars reach its count. [context] null (tests) = all open.
 */
internal fun characterCards(context: Context?, ch: Character, guest: Boolean = false): List<PowerCard> {
    // v10.118 guest stars: another character's power travels as "g__natya__rain"; one that can't is left out
    fun note(id: String): String? = if (guest) GuestPower.encode(ch.id, id) else id
    val days = context?.let { KaruppuThunderRules.daysLeft(KaruppuThunderRules.nextSendAt(it)) } ?: 0
    val hidden = ch.hiddenPowers.map { it.id }.toSet()
    val powers = Stars.powersOf(ch)
    val picks = context?.let { Stars.picksLeft(it) } ?: 0
    return powers.mapNotNull { pw ->
        val id = note(pw.id) ?: return@mapNotNull null
        val lock = Stars.powerLockLine(context, ch, pw)
        val key = "${ch.id}:${pw.id}".takeIf { lock != null && picks > 0 }
        if (pw.id in hidden) PowerCard(VisitKind.POWER, id, pw.title, "${pw.blurb}. Once a week.", "🌩️", days,
            lockedLabel = lock, canPreview = lock == null, unlockKey = key, openKey = "${ch.id}:${pw.id}")
        else PowerCard(VisitKind.POWER, id, pw.title, pw.blurb, if (pw.id == powers.first().id) "🎁" else "✨",
            lockedLabel = lock, canPreview = lock == null, unlockKey = key, openKey = "${ch.id}:${pw.id}")
    } + (if (powers.isEmpty() && !guest) listOf(PowerCard(VisitKind.POWER, "", VisitKind.POWER.label,
        "Your character’s superpower", VisitKind.POWER.emoji)) else emptyList())
}

@Composable
private fun PowersPopup(face: PowerFace, enabled: Boolean, known: (VisitKind, String) -> Boolean, justSent: Pair<String, String>?,
                        close: () -> Unit, preview: (VisitKind, String) -> Unit, send: (PendingSend) -> Unit) {
    val context = LocalContext.current
    // v10.127 redrawn when stars or opened powers change: before, a power you opened here still said "Open for 10 ⭐"
    val starRev by Stars.changed.collectAsState()
    val cards = remember(face, starRev) { powerCards(context, face) }
    var openedKey by remember(face) { mutableStateOf<String?>(null) }
    val openPower: (String) -> Unit = { key -> if (Stars.openHere(context, key)) openedKey = key }
    AlertDialog(onDismissRequest = close,
        confirmButton = { TextButton(onClick = close) { Text("Close") } },
        title = { Text(when (face) {
            is PowerFace.Mine -> "${face.character.name}’s powers"
            is PowerFace.Guest -> "${face.character.name} as your guest star"
            else -> "Shared powers"
        }) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (cards.any { it.lockedLabel != null } || openedKey != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("⭐ ${remember(starRev) { Stars.balance(context) }}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Hint(remember(starRev) { Stars.canOpenLine(context) })
            }
            openedKey?.let { PowerOpenedCard(it) }
            LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (face is PowerFace.Guest) item("guest-hint") {
                    Hint("Your ${CharacterRegistry.current.name} arrives first and asks, then ${face.character.name} jumps in and does the power.")
                }
                items(cards, key = { it.kind.wire + it.note }) { card ->
                    PowerCardRow(card, enabled, known = known(card.kind, card.note),
                        justSent = justSent?.takeIf { it.first == PowerSeen.key(card.kind, card.note) }?.second,
                        justOpened = openedKey != null && card.openKey == openedKey, open = openPower,
                        preview = { preview(card.kind, card.note) },
                        send = { send(PendingSend(card.kind, card.note, "${card.emoji} ${card.title}")) })
                }
            }
            }
        })
}

/** v10.127 the answer to "did it open?": the character dances, the power's name, and the stars you have left. */
@Composable
internal fun PowerOpenedCard(key: String) {
    val context = LocalContext.current
    val ch = CharacterRegistry.byId(key.substringBefore(':')) ?: return
    val title = Stars.powersOf(ch).firstOrNull { it.id == key.substringAfter(':') }?.title ?: return
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = Color(0xFFDFF5E1)) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            androidx.compose.runtime.key(ch.id) {
                AndroidView(factory = { CharacterPreviewView(it, ch).also { v -> v.state = com.combo.monkeycompanion.brain.MonkeyState.DANCE } }, modifier = Modifier.size(72.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("🎉 $title is open!", fontWeight = FontWeight.Bold, color = Color(0xFF14532D))
                Text("${ch.name} can do it now. You have ${Stars.balance(context)} ⭐ left.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF1F5F38))
            }
        }
    }
}

/**
 * v10.116 one power card: a power you have never seen shows "New" and only Preview (the preview plays exactly as
 * your friend will see it, then Send appears); after that Send is the main button with a small Preview beside it.
 */
@Composable
internal fun PowerCardRow(card: PowerCard, enabled: Boolean, known: Boolean = true, justSent: String? = null,
                          justOpened: Boolean = false, open: ((String) -> Unit)? = null,
                          preview: () -> Unit, send: () -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = if (justOpened) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${card.emoji} ${card.title}", Modifier.weight(1f, fill = false), fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!known && card.lockedLabel == null) Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.tertiaryContainer) {
                    Text("New", Modifier.padding(horizontal = 8.dp, vertical = 1.dp), style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold)
                }
            }
            Text(when {
                justSent != null -> justSent
                justOpened -> "✅ Opened! Preview it, then send it."
                card.lockedLabel != null -> "🔒 ${card.lockedLabel}"
                card.lockedDays > 0 -> "You can send it again in ${card.lockedDays} ${if (card.lockedDays == 1) "day" else "days"}."
                else -> card.blurb
            }, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
                color = if (justSent != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (justSent != null) FontWeight.Bold else null)
            // v10.120.4 a pick is ready: open this power now
            card.unlockKey?.let { key ->
                val context = LocalContext.current
                Button(onClick = { if (open != null) open(key) else Stars.pickKey(context, key) }, contentPadding = PaddingValues(horizontal = 18.dp)) { Text("🔓 Open for ${StarRules.POWER_COST} ⭐") }
            }
            if (card.lockedLabel == null || card.canPreview) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!known || card.lockedLabel != null) {
                    Button(onClick = preview, contentPadding = PaddingValues(horizontal = 18.dp)) { Text("👀 Preview") }
                } else {
                    Button(onClick = send, enabled = enabled && card.lockedDays == 0,
                        contentPadding = PaddingValues(horizontal = 22.dp)) { Text("Send") }
                    OutlinedButton(onClick = preview, contentPadding = PaddingValues(horizontal = 14.dp)) { Text("Preview") }
                }
            }
        }
    }
}

@Composable
private fun PlayGiftsTab(enabled: Boolean, preview: (VisitKind, String) -> Unit, send: (PendingSend) -> Unit, sendLabel: String = "Choose friends") {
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
            modifier = Modifier.weight(1f)) { Text(sendLabel) }
    }
}

@Composable
private fun PlayProposalsTab(enabled: Boolean, preview: (VisitKind, String) -> Unit, send: (PendingSend) -> Unit, chooseLabel: String = "Choose who") {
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
            enabled = enabled && lookOk, modifier = Modifier.weight(1f)) { Text(chooseLabel) }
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

/** v10.116: at most this many friends in one send (the server lets one person send 60 messages a minute). */
internal const val MAX_FRIENDS_PER_SEND = 10

/**
 * The friend picker: your friends with their fire streaks, those whose streak ends soon first. With [multi] you tick
 * several (up to [MAX_FRIENDS_PER_SEND]) and send to all at once; a proposal goes to one friend.
 */
@Composable
internal fun FriendPicker(peers: List<VisitPeer>, label: String, registered: Boolean, multi: Boolean = true,
                          close: () -> Unit, pick: (List<VisitProfile>) -> Unit) {
    val ordered = remember(peers) { if (FireStreak.SHOWN) pickerOrder(peers) else peers.sortedByDescending { it.latest } }
    var ticked by remember { mutableStateOf(setOf<String>()) }
    AlertDialog(onDismissRequest = close,
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
        confirmButton = {
            if (multi && ordered.isNotEmpty()) Button(enabled = ticked.isNotEmpty(), onClick = {
                pick(ordered.map { it.profile }.filter { it.handle in ticked })
            }) { Text(if (ticked.size <= 1) "Send" else "Send to ${ticked.size}") }
        },
        title = { Text("Send $label to…") },
        text = {
            if (ordered.isEmpty()) Text(if (registered) "No friends yet. Tap the people button on Home to add one."
                else "Pick your username first: tap the people button on Home.")
            else LazyColumn(Modifier.heightIn(max = 380.dp)) {
                items(ordered, key = { it.profile.handle }) { peer ->
                    val handle = peer.profile.handle
                    val on = handle in ticked
                    ListItem(headlineContent = { Text(peer.profile.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = {
                            val bits = if (!FireStreak.SHOWN) emptyList() else listOfNotNull(peer.streak.takeIf { it > 0 }?.let { "🔥 $it" },
                                "ends tonight".takeIf { streakEndsTonight(peer) })
                            if (bits.isNotEmpty()) Text(bits.joinToString(" · "))
                        },
                        leadingContent = { ChatAvatar(peer.profile, Modifier.size(40.dp)) },
                        trailingContent = if (multi) ({ Checkbox(checked = on, onCheckedChange = null) }) else null,
                        modifier = Modifier.clickable {
                            if (!multi) pick(listOf(peer.profile))
                            else ticked = if (on) ticked - handle else if (ticked.size < MAX_FRIENDS_PER_SEND) ticked + handle else ticked
                        })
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

/**
 * v10.119.2 the unlock moment: "You unlocked Natya’s Rain dance!" with Natya dancing, ending on Send. That first send
 * needs no preview, because the celebration already showed it.
 */
@Composable
internal fun UnlockCelebration(characterId: String, powerId: String, close: () -> Unit, send: () -> Unit) {
    val context = LocalContext.current
    val ch = CharacterRegistry.byId(characterId)
    val name = Stars.powerName(characterId, powerId)
    LaunchedEffect(characterId, powerId) { PowerSeen.mark(context, VisitKind.POWER, powerId) }
    AlertDialog(onDismissRequest = close,
        confirmButton = { Button(onClick = send) { Text("Send it to a friend") } },
        dismissButton = { TextButton(onClick = close) { Text("Later") } },
        title = {
            val title = ch?.let { c -> (c.powers + c.hiddenPowers).firstOrNull { it.id == powerId }?.title }
            Text(if (ch != null && title != null) "🎉 ${ch.name} learned $title!" else "🎉 You unlocked $name!",
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (ch != null) AndroidView(factory = { CharacterPreviewView(it, ch).also { v -> v.state = com.combo.monkeycompanion.brain.MonkeyState.DANCE } },
                    modifier = Modifier.size(170.dp))
                Text(if (ch != null && ch.hiddenPowers.any { it.id == powerId }) "Yours to play and to send to friends (once a week)."
                    else "Yours now, on your screen and to send to friends.", textAlign = TextAlign.Center)
            }
        })
}
