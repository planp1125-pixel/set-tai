package com.combo.monkeycompanion.visits

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** v10.107 the 🌅 button's label in a chat: what the good-morning visit to this friend is set to. */
@Composable
internal fun goodMorningLabel(handle: String, revision: Int): String {
    val context = LocalContext.current
    val plan = remember(handle, revision) { FriendRituals.plan(context, handle) }
    return if (plan?.enabled == true) "🌅 ${GoodMorningRules.timeLabel(plan.minutes)}" else "🌅 Good morning"
}

/**
 * v10.107 set up the daily good-morning visit to one friend: on/off, the time (6:00 to 8:00 AM, your time) and your
 * own line (blank = your character picks one). It arrives as a normal message with a 🌅, waits for them, and counts
 * for your streak.
 */
@Composable
internal fun GoodMorningDialog(handle: String, name: String, close: (changed: Boolean) -> Unit) {
    val context = LocalContext.current
    val old = remember(handle) { FriendRituals.plan(context, handle) }
    var on by remember { mutableStateOf(old?.enabled ?: true) }
    var minutes by remember { mutableIntStateOf(old?.minutes ?: GoodMorningRules.DEFAULT_MINUTES) }
    var text by remember { mutableStateOf(old?.text ?: "") }
    AlertDialog(
        onDismissRequest = { close(false) },
        title = { Text("🌅 Good morning visit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Every morning your character visits $name with a good-morning message. It waits on their phone " +
                    "until they use it, and it keeps your streak going.", style = MaterialTheme.typography.bodyMedium)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Send every morning")
                    Switch(checked = on, onCheckedChange = { on = it })
                }
                if (on) {
                    Text("Time (your time)", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GoodMorningRules.TIMES.forEach { m ->
                            FilterChip(selected = minutes == m, onClick = { minutes = m }, label = { Text(GoodMorningRules.timeLabel(m)) })
                        }
                    }
                    OutlinedTextField(text, { text = it.take(200) }, modifier = Modifier.fillMaxWidth(), maxLines = 2,
                        label = { Text("Your message (optional)") }, placeholder = { Text("Blank: your character picks one") })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { FriendRituals.setPlan(context, handle, name, on, minutes, text); close(true) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = { close(false) }) { Text("Cancel") } },
    )
}
