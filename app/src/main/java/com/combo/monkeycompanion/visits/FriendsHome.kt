package com.combo.monkeycompanion.visits

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
        Intent.EXTRA_TEXT, "Come visit me on Settai!\n$link")
    context.startActivity(Intent.createChooser(send, "Share Settai invite"))
}

@Composable
internal fun FloatingVisitsControls(enabled: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val usageGranted = remember(context, lifecycle) { ForegroundAppTracker.hasUsageAccess(context) }

    SSwitch("Floating friend visits", enabled, "Friends can walk in and deliver messages while your floating companion is running.", onChange)
    if (enabled && !usageGranted) {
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
