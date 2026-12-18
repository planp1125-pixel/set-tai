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
                CompactSurprisePopupContent(friend, enabled, close, send)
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
                FullScreenSurpriseContent(friend, enabled, close, send)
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
) {
    var tab by remember { mutableIntStateOf(0) }
    var selectedGift by remember { mutableStateOf<VisitKind?>(VisitKind.gifts.firstOrNull()) }
    var note by remember { mutableStateOf("") }
    val tabs = listOf("🎁 Gifts", "⚡ Powers", "🎭 Actions")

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
                    if (tab == 0 || tab == 1) "Your character asks “May I show?” first" else "Plays right on their screen",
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
                1 -> KindGrid(
                    kinds = VisitKind.powers,
                    selected = null,
                    enabled = enabled,
                    onPick = { picked -> send(picked, ""); close() },
                )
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
) {
    var tab by remember { mutableIntStateOf(0) }
    var selectedGift by remember { mutableStateOf<VisitKind?>(VisitKind.gifts.firstOrNull()) }
    var note by remember { mutableStateOf("") }
    val tabs = listOf("🎁 Gifts", "⚡ Powers", "🎭 Actions")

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
                    if (tab == 0 || tab == 1) "Your character asks “May I show?” first" else "Plays right on their screen",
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
            1 -> {
                KindGrid(
                    kinds = VisitKind.powers,
                    selected = null,
                    enabled = enabled,
                    onPick = { picked -> send(picked, ""); close() },
                )
            }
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

@Composable
private fun KindGrid(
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
