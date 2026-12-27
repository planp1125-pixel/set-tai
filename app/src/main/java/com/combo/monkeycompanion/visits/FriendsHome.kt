package com.combo.monkeycompanion.visits

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.combo.monkeycompanion.agent.ForegroundAppTracker
import com.combo.monkeycompanion.ui.SSwitch

internal fun shareVisitInvite(context: Context, link: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(
        Intent.EXTRA_TEXT, "Come visit me on PopPal!\n$link")
    context.startActivity(Intent.createChooser(send, "Share PopPal invite"))
}

/** v10.115 Share PopPal: the Play Store link and your username, for a friend who doesn't have the app yet. */
internal fun sharePopPalText(username: String, packageName: String = "com.planplabs.poppal"): String =
    "Join me on PopPal! Our characters can visit each other's phones 🎉\n" +
        "Get it: ${InstallInvite.storeLink(username, packageName)}\n" +
        "Then add me: @$username"

internal fun sharePopPal(context: Context, username: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, sharePopPalText(username))
    context.startActivity(Intent.createChooser(send, "Share PopPal"))
    runCatching { Stars.sharedApp(context) }   // v10.120.6 +10 stars, once a day
}

internal fun openOverlayPermission(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

@Composable
internal fun FloatingVisitsQuickCard(client: VisitClient, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val revision by VisitClient.overlayRevision.collectAsState()
    val granted = remember(context, lifecycle) { Settings.canDrawOverlays(context) }
    val notifEnabled = remember(context, lifecycle) {
        context.getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled()
    }
    val enabled = remember(client, revision) { client.overlayEnabled }
    val active = enabled && granted
    val subtitle = when {
        !notifEnabled -> "Notifications are off · Tap Allow so friend messages reach you"
        active -> "On · Friends walk onto your screen anytime"
        enabled && !granted -> "Allow 'Display over other apps' so friends can visit"
        else -> "Off · Friends arrive as normal notifications"
    }
    Card(
        onClick = {
            if (!notifEnabled) {
                requestChatNotifications(context)
            } else if (!granted) {
                client.overlayEnabled = true
                openOverlayPermission(context)
            } else {
                client.overlayEnabled = !enabled
            }
        },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (!notifEnabled || (enabled && !granted))
                MaterialTheme.colorScheme.secondaryContainer
            else
                MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Floating friend visits", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!notifEnabled) {
                TextButton(onClick = { requestChatNotifications(context) }) { Text("Allow") }
            } else if (enabled && !granted) {
                TextButton(onClick = { openOverlayPermission(context) }) { Text("Allow") }
            }
            Switch(
                checked = active,
                onCheckedChange = { want ->
                    client.overlayEnabled = want
                    if (want && !granted) openOverlayPermission(context)
                },
            )
        }
    }
}

@Composable
internal fun FloatingVisitsControls(enabled: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val overlayGranted = remember(context, lifecycle) { Settings.canDrawOverlays(context) }
    val usageGranted = remember(context, lifecycle) { ForegroundAppTracker.hasUsageAccess(context) }

    SSwitch(
        "Floating friend visits",
        enabled && overlayGranted,
        "Friends can walk onto your screen even when your own companion is off.",
    ) { want ->
        onChange(want)
        if (want && !overlayGranted) openOverlayPermission(context)
    }
    if (enabled && !overlayGranted) {
        TextButton(onClick = { openOverlayPermission(context) }) {
            Text("Allow Display over other apps")
        }
    }
    if (enabled && !usageGranted && com.combo.monkeycompanion.brain.Distribution.usageAccess) {
        TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }) {
            Text("Allow Usage Access to detect games (optional)")
        }
    }
}

@Composable
internal fun VisitNameField(value: String, change: (String) -> Unit, enabled: Boolean) {
    val valid = validVisitName(value)
    OutlinedTextField(value, { change(it.take(32)) }, label = { Text("Display name") },
        modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = enabled,
        isError = value.isNotBlank() && !valid, supportingText = {
            Text(if (valid) "You can use this name." else "Use 2–32 characters.")
        })
}

@Composable
internal fun FriendMessageRow(
    friend: VisitPeer, safety: ((VisitProfile) -> Unit)? = null, extra: (@Composable () -> Unit)? = null, open: () -> Unit,
) {
    val profile = friend.profile
    Surface(onClick = open, color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ChatAvatar(profile, modifier = Modifier.size(52.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(profile.displayName, style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (friend.unread > 0) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(friend.preview ?: "Start a chat", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (friend.previewAt > 0) Text(chatTime(friend.previewAt), style = MaterialTheme.typography.labelSmall)
                if (friend.unread > 0) Badge { Text(friend.unread.toString()) }
            }
            extra?.invoke()
            if (safety != null) PeerOptions(profile, safety)
        }
    }
}
