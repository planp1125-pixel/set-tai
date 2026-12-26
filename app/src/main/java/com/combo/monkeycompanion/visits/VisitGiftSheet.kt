package com.combo.monkeycompanion.visits

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * 3-tab Send Surprise picker (Gifts | Powers | Actions).
 * - When the app is open ([compact] = false): opens full-screen with the 3 tabs pinned at the top
 *   and a full-height scrollable grid so adding many gifts/powers/actions always fits cleanly.
 * - When opened from the floating character popup ([compact] = true): keeps the compact docked
 *   in-panel popup view inside FloatingChatPanel.
 */
@Composable
internal fun SendSurpriseSheet(
    friend: VisitProfile,
    enabled: Boolean,
    compact: Boolean = false,
    close: () -> Unit,
    /** v10.82.2: play a gift / proposal on your own chat stage without sending it. */
    preview: ((VisitKind, String) -> Unit)? = null,
    send: (VisitKind, String) -> Unit,
) {
    if (compact) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.35f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = close,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
            ) {
                CompactSurprisePopupContent(friend, enabled, close, send, preview)
            }
        }
    } else {
        Dialog(
            onDismissRequest = close,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.surface,
            ) {
                FullScreenSurpriseContent(friend, enabled, close, send, preview)
            }
        }
    }
}

@Composable
private fun FullScreenSurpriseContent(
    friend: VisitProfile,
    enabled: Boolean,
    close: () -> Unit,
    send: (VisitKind, String) -> Unit,
    preview: ((VisitKind, String) -> Unit)? = null,
) {
    var tab by remember { mutableIntStateOf(0) }
    var selectedGift by remember { mutableStateOf<VisitKind?>(VisitKind.gifts.firstOrNull()) }
    var note by remember { mutableStateOf("") }
    val tabs = listOf("🎁 Gifts", "⚡ Powers", "🎭 Actions", "💍 Propose")

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .imePadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = close) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    "Send to ${friend.displayName}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (tab != 2) "Your character asks “May I show?” first" else "Plays right on their screen",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        TabRow(selectedTabIndex = tab) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = tab == index,
                    onClick = { tab = index },
                    text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        }

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (tab) {
                0 -> KindGrid(
                    kinds = VisitKind.gifts,
                    selected = selectedGift,
                    enabled = enabled,
                    onPick = { picked -> selectedGift = picked },
                )
                1 -> PowersPanel(enabled, close, send, preview)
                3 -> ProposalPanel(friend, enabled, close, send, preview)
                else -> KindGrid(
                    kinds = VisitKind.emotes + listOf(VisitKind.HEART, VisitKind.SAFE),
                    selected = null,
                    enabled = enabled,
                    onPick = { picked -> send(picked, ""); close() },
                )
            }
        }

        if (tab == 0) {
            val gift = selectedGift
            if (gift != null) {
                HorizontalDivider()
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { raw ->
                            note = raw.replace('\n', ' ').replace('\r', ' ').take(GIFT_NOTE_MAX_CHARS)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = enabled,
                        label = { Text("Optional one-line note") },
                        placeholder = { Text(gift.defaultRevealLine) },
                        supportingText = { Text("${note.length}/$GIFT_NOTE_MAX_CHARS · Leave blank to send right away") },
                    )
                    Button(
                        onClick = {
                            val cleanNote = sanitizeGiftNote(note)
                            send(gift, cleanNote)
                            close()
                        },
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Send ${gift.actionLabel}")
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactSurprisePopupContent(
    friend: VisitProfile,
    enabled: Boolean,
    close: () -> Unit,
    send: (VisitKind, String) -> Unit,
    preview: ((VisitKind, String) -> Unit)? = null,
) {
    var tab by remember { mutableIntStateOf(0) }
    var selectedGift by remember { mutableStateOf<VisitKind?>(VisitKind.gifts.firstOrNull()) }
    var note by remember { mutableStateOf("") }
    val tabs = listOf("🎁 Gifts", "⚡ Powers", "🎭 Actions", "💍 Propose")

    Column(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Send to ${friend.displayName}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (tab != 2) "Your character asks “May I show?” first" else "Plays right on their screen",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = close) { Text("Close") }
        }

        TabRow(selectedTabIndex = tab) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = tab == index,
                    onClick = { tab = index },
                    text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        }

        when (tab) {
            0 -> {
                KindGrid(
                    kinds = VisitKind.gifts,
                    selected = selectedGift,
                    enabled = enabled,
                    onPick = { picked -> selectedGift = picked },
                )
                val gift = selectedGift
                if (gift != null) {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { raw ->
                            note = raw.replace('\n', ' ').replace('\r', ' ').take(GIFT_NOTE_MAX_CHARS)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = enabled,
                        label = { Text("Optional one-line note") },
                        placeholder = { Text(gift.defaultRevealLine) },
                        supportingText = { Text("${note.length}/$GIFT_NOTE_MAX_CHARS · Leave blank to send right away") },
                    )
                    Button(
                        onClick = {
                            val cleanNote = sanitizeGiftNote(note)
                            send(gift, cleanNote)
                            close()
                        },
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Send ${gift.actionLabel}")
                    }
                }
            }
            1 -> PowersPanel(enabled, close, send, preview)
            3 -> ProposalPanel(friend, enabled, close, send, preview)
            else -> {
                KindGrid(
                    kinds = VisitKind.emotes + listOf(VisitKind.HEART, VisitKind.SAFE),
                    selected = null,
                    enabled = enabled,
                    onPick = { picked -> send(picked, ""); close() },
                )
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

internal val politeProposalLines = listOf(
    "Will you be mine? 💖",
    "I really like you. Can I be your special someone? 🌹",
    "You make every day brighter. Will you be my partner? 💍",
    "Would you go on a date with me? 🥰",
)

/**
 * v10.82: the proposal tab. Pick ring / rose / bouquet / fireworks heart / balloon ring and a polite line; the
 * visitor asks "May I?" first, then kneels. One proposal per friend every 7 days (30 after "Let's stay friends"),
 * adult-looking characters only.
 */
@Composable
private fun ProposalPanel(
    friend: VisitProfile,
    enabled: Boolean,
    close: () -> Unit,
    send: (VisitKind, String) -> Unit,
    preview: ((VisitKind, String) -> Unit)? = null,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var picked by remember { mutableStateOf(VisitKind.PROPOSE_RING) }
    var line by remember { mutableStateOf("") }
    var nextAt by remember { mutableStateOf(0L) }
    androidx.compose.runtime.LaunchedEffect(friend.handle) {
        val thread = runCatching { VisitClient(context).cachedThread(friend.handle) }.getOrDefault(emptyList())
        val (sent, friendsAt) = ProposalRules.fromThread(thread, friend.handle)
        nextAt = ProposalRules.nextAllowedAt(maxOf(sent, ProposalRules.savedSentAt(context, friend.handle)), friendsAt)
    }
    val myCharacter = runCatching { com.combo.monkeycompanion.ai.ChatHub.settings.characterId }.getOrDefault("")
    val lookOk = proposalLookAllowed(myCharacter)
    val days = if (ProposalRules.ENFORCE_WAIT) ProposalRules.daysLeft(nextAt) else 0
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "Your character asks first, then kneels and proposes. ${friend.displayName} can answer " +
                "“Yes!”, “Let's stay friends” or “Not now”.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        KindGrid(kinds = VisitKind.proposals, selected = picked, enabled = enabled, onPick = { picked = it })
        Text("Say it your way", style = MaterialTheme.typography.labelLarge)
        politeProposalLines.forEach { polite ->
            Surface(
                onClick = { line = polite },
                enabled = enabled,
                shape = RoundedCornerShape(12.dp),
                color = if (line == polite) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(polite, Modifier.padding(horizontal = 12.dp, vertical = 9.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        OutlinedTextField(
            value = line,
            onValueChange = { raw -> line = raw.replace('\n', ' ').replace('\r', ' ').take(GIFT_NOTE_MAX_CHARS) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            enabled = enabled,
            label = { Text("Your words (optional)") },
            placeholder = { Text(picked.defaultRevealLine) },
            supportingText = { Text("${line.length}/$GIFT_NOTE_MAX_CHARS") },
        )
        when {
            !lookOk -> Text(
                "Proposals need an adult-looking character. Set your character's age to Adult or Senior in Character Studio.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
            )
            days > 0 -> Text(
                "You can propose to ${friend.displayName} again in $days ${if (days == 1) "day" else "days"}.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Button(
            onClick = {
                send(picked, sanitizeGiftNote(line))
                ProposalRules.markSent(context, friend.handle)
                close()
            },
            enabled = enabled && lookOk && days == 0,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Propose with ${picked.actionLabel}") }
        if (preview != null) androidx.compose.material3.OutlinedButton(
            onClick = { preview(picked, sanitizeGiftNote(line)); close() },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("👀 Preview on my screen (not sent)") }
    }
}

/**
 * v10.90.8: pick which of YOUR character's powers to send. Your friend sees that exact power, played the way
 * it plays on your phone. Screen crack stays a one-tap send.
 */
@Composable
private fun PowersPanel(
    enabled: Boolean,
    close: () -> Unit,
    send: (VisitKind, String) -> Unit,
    preview: ((VisitKind, String) -> Unit)?,
) {
    val me = com.combo.monkeycompanion.character.CharacterRegistry.current
    val powers = remember(me.id) { VisitPowerShow.sendable(me) }
    var picked by remember(me.id) { mutableStateOf(powers.firstOrNull()?.id) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        KindGrid(
            kinds = if (powers.isEmpty()) VisitKind.powers else VisitKind.powers.filter { it != VisitKind.POWER },
            selected = null,
            enabled = enabled,
            onPick = { kind -> send(kind, ""); close() },
        )
        if (powers.isNotEmpty()) {
            Text("✨ ${me.name}'s superpowers", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Pick one. Your friend sees ${me.name} do it on their screen.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            powers.forEach { pw ->
                val on = pw.id == picked
                Surface(
                    onClick = { picked = pw.id },
                    enabled = enabled,
                    shape = RoundedCornerShape(16.dp),
                    color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = if (on) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(pw.title, fontWeight = FontWeight.SemiBold)
                        Text(pw.blurb, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            // v10.113 rare powers (Kaaval Veeran's thunder scene with Karuppasamy): once a week, out of respect
            val context = androidx.compose.ui.platform.LocalContext.current
            for (pw in me.hiddenPowers) {
                val on = pw.id == picked
                val days = KaruppuThunderRules.daysLeft(KaruppuThunderRules.nextSendAt(context))
                Surface(
                    onClick = { picked = pw.id },
                    enabled = enabled && days == 0,
                    shape = RoundedCornerShape(16.dp),
                    color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = if (on) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text("🌩️ ${pw.title}", fontWeight = FontWeight.SemiBold)
                        Text(if (days == 0) "${pw.blurb}. Once a week." else "You can send it again in $days ${if (days == 1) "day" else "days"}.",
                            style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            val hiddenPick = me.hiddenPowers.firstOrNull { it.id == picked && KaruppuThunderRules.daysLeft(KaruppuThunderRules.nextSendAt(context)) == 0 }
            val chosen = hiddenPick ?: powers.firstOrNull { it.id == picked } ?: powers.first()
            Button(
                onClick = { send(VisitKind.POWER, chosen.id); if (chosen === hiddenPick) KaruppuThunderRules.markSent(context); close() },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Send ${chosen.title}") }
            if (preview != null) androidx.compose.material3.OutlinedButton(
                onClick = { preview(VisitKind.POWER, chosen.id); close() },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("👀 Preview on my screen (not sent)") }
        }
    }
}

@Composable
internal fun KindGrid(
    kinds: List<VisitKind>,
    selected: VisitKind?,
    enabled: Boolean,
    onPick: (VisitKind) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        kinds.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { kind ->
                    val isSelected = kind == selected
                    Surface(
                        onClick = { onPick(kind) },
                        enabled = enabled,
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(kind.icon, style = MaterialTheme.typography.titleLarge)
                            Text(
                                kind.label,
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
