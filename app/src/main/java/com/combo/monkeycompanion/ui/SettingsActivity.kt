package com.combo.monkeycompanion.ui

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.Toast
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import com.combo.monkeycompanion.BuildConfig
import com.combo.monkeycompanion.ai.ChatGptAuth
import com.combo.monkeycompanion.ai.ChatHub.BrainChoice
import com.combo.monkeycompanion.overlay.MonkeyOverlayService
import com.combo.monkeycompanion.visits.ActionSettings
import com.combo.monkeycompanion.visits.BlockedFriends
import com.combo.monkeycompanion.visits.DiscoverySettings
import com.combo.monkeycompanion.visits.FloatingVisitsControls
import com.combo.monkeycompanion.visits.FriendSafety
import com.combo.monkeycompanion.visits.SetChatName
import com.combo.monkeycompanion.visits.VisitClient
import com.combo.monkeycompanion.visits.VisitPeer
import com.combo.monkeycompanion.visits.VisitProfile
import com.combo.monkeycompanion.visits.VisitServerException
import com.combo.monkeycompanion.visits.requestChatNotifications
import com.combo.monkeycompanion.wallpaper.SettaiWallpaperService
import com.combo.monkeycompanion.wallpaper.SpotsEditorActivity
import com.combo.monkeycompanion.wallpaper.WallpaperPrefs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import androidx.activity.compose.setContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.combo.monkeycompanion.ai.BrainType
import com.combo.monkeycompanion.ai.ChatHub
import com.combo.monkeycompanion.ai.ModelStore
import com.combo.monkeycompanion.powers.ActionLog
import com.combo.monkeycompanion.powers.CapGroup
import com.combo.monkeycompanion.powers.Capabilities
import com.combo.monkeycompanion.ai.Provider
import java.io.File
import java.util.Locale

/** App settings, with optional shortcuts that expand a specific group on entry. */
@SuppressLint("SetTextI18n")
class SettingsActivity : androidx.activity.ComponentActivity() {
    /** v10.38.24: texts use the main character's name instead of "PopPal". */
    // v10.39.2: settings work for every character, so the screens say "your character", not one name
    private val nm: String get() = "your character"
    private val NM: String get() = "Your character"


    private val s get() = ChatHub.settings
    private val ui = Handler(Looper.getMainLooper())

    /** Bumped after any change so the screen re-reads the settings. */
    private var rev by mutableIntStateOf(0)
    private fun bump() { rev++ }

    // live texts
    private var onlineResult by mutableStateOf("")
    private var offlineResult by mutableStateOf("")
    private var dlText by mutableStateOf("")
    private var dlFrac by mutableStateOf<Float?>(null)
    private var energyText by mutableStateOf("Measuring…")
    private var clearedText by mutableStateOf("")
    private var powerBlurb by mutableStateOf("")
    private var modelChoices by mutableStateOf<Pair<Provider, List<String>>?>(null)
    private var showLog by mutableStateOf(false)
    private var signingIn by mutableStateOf(false)
    private var signInNote by mutableStateOf("")

    // own-key form
    private var shownProvider by mutableStateOf(Provider.OPENAI)
    private var keyText by mutableStateOf("")
    private var modelText by mutableStateOf("")
    private var urlText by mutableStateOf("")
    private var tokenText by mutableStateOf("")
    private var catalogPick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ChatHub.init(this)
        ChatGptAuth.init(this)
        shownProvider = s.provider
        loadOnline()
        catalogPick = ModelStore.CATALOG.indexOfFirst { File(s.offlineModelPath).name == it.file }.coerceAtLeast(0)
        val target = intent.getStringExtra("settai_settings_section")
        setContent { SettaiTheme(this) { SettingsScreen(target, rev) } }
    }

    override fun onResume() { super.onResume(); pollDownload(); energyWindow.clear(); refreshEnergy(); bump() }
    override fun onPause() { super.onPause(); ui.removeCallbacksAndMessages(null); saveOnline() }

    override fun onDestroy() {
        if (signingIn) ChatGptAuth.cancelSignIn()
        super.onDestroy()
    }

    private enum class Group(val title: String, val summary: String) {
        PROFILE("Profile & privacy", "Display name, username, discovery and blocked accounts"),
        VISITS("Friends & visits", "Floating visits, actions and notifications"),
        COMPANION("Companion", "Size, voice, behaviour and appearance"),
        BRAIN("Brain", "PopPal Cloud, ChatGPT and offline models"),
        STORAGE("Storage & data", "Chat history and AI memory"),
        ABOUT("About", "Version and help"),
    }

    @Composable
    private fun SettingsScreen(target: String?, r: Int) {
        var expanded by rememberSaveable {
            mutableStateOf(when (target) {
                "profile", "phone", "permissions" -> Group.PROFILE
                "visits" -> Group.VISITS
                "brain" -> Group.BRAIN
                "about" -> Group.ABOUT
                "storage" -> Group.STORAGE
                null -> null
                else -> Group.COMPANION
            })
        }
        val client = remember { VisitClient(this) }
        SettaiScreen(title = "Settings", onBack = { finish() }, rev = r) {
            // v10.97.24: the Play build keeps Brain, with only the on-device model (no cloud)
            Group.entries.forEach { group ->
                val summary = if (group == Group.BRAIN && !com.combo.monkeycompanion.brain.Distribution.cloudBrain)
                    "On-device model and built-in replies" else group.summary
                DestinationRow(group.title, summary, expanded = expanded == group) {
                    expanded = if (expanded == group) null else group
                }
                if (expanded == group) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (group) {
                        Group.PROFILE -> {
                            VisitSettings(client, profile = true)
                            var permissions by rememberSaveable { mutableStateOf(target == "phone" || target == "permissions") }
                            DestinationRow("Phone permissions", expanded = permissions) { permissions = !permissions }
                            if (permissions) {
                                PermissionSettings()
                                if (com.combo.monkeycompanion.brain.Distribution.aiFeatures) PhonePowersCard(r)
                            }
                        }
                        Group.VISITS -> VisitSettings(client, profile = false)
                        Group.COMPANION -> CompanionSettings(target, r)
                        Group.BRAIN -> {
                            BrainPickerCard(r)
                            when (ChatHub.brainChoice()) {
                                BrainChoice.CLOUD, BrainChoice.OWN_KEY -> OnlineCard(r)
                                BrainChoice.OFFLINE -> OfflineCard(r)
                                else -> Unit
                            }
                            BackgroundAiCard(r)
                            SCard("Built-in offline replies") { OfflineBrainTester() }
                        }
                        Group.STORAGE -> HistorySettings(r)
                        Group.ABOUT -> AboutSettings(r)
                    }
                }
                HorizontalDivider()
            }
        }
        modelChoices?.let { (pr, ids) ->
            val best = com.combo.monkeycompanion.ai.ModelList.pickDefault(ids)
            AlertDialog(onDismissRequest = { modelChoices = null }, title = { Text("Models for ${pr.label}") },
                text = {
                    Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                        ids.forEach { id ->
                            TextButton(onClick = { s.setModelFor(pr, id); modelText = id; onlineResult = "Model set: $id"; modelChoices = null; bump() },
                                modifier = Modifier.fillMaxWidth()) { Text(if (id == best) "$id  ⭐ recommended" else id, modifier = Modifier.fillMaxWidth()) }
                        }
                    }
                },
                confirmButton = {}, dismissButton = { TextButton(onClick = { modelChoices = null }) { Text("Cancel") } })
        }
        if (showLog) {
            AlertDialog(onDismissRequest = { showLog = false }, title = { Text("Recent actions") },
                text = { Text(ActionLog.format(this).ifBlank { "Nothing yet." }) },
                confirmButton = { TextButton(onClick = { showLog = false }) { Text("OK") } },
                dismissButton = { TextButton(onClick = { ActionLog.clear(this); showLog = false }) { Text("Clear") } })
        }
    }

    @Composable
    private fun VisitSettings(client: VisitClient, profile: Boolean) {
        var name by remember { mutableStateOf(client.savedName) }
        var registered by remember { mutableStateOf(client.registered) }
        var peers by remember { mutableStateOf(emptyList<VisitPeer>()) }
        var floating by remember { mutableStateOf(client.overlayEnabled) }
        var busy by remember { mutableStateOf(false) }
        var message by remember { mutableStateOf<String?>(null) }
        var error by remember { mutableStateOf(false) }
        var showBlocked by rememberSaveable { mutableStateOf(false) }
        var blockedOptions by remember { mutableStateOf<VisitProfile?>(null) }
        var google by remember { mutableStateOf(client.googleLinked) }
        var confirmDelete by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        fun attempt(task: suspend () -> Unit) {
            if (busy) return
            busy = true
            error = false
            message = null
            scope.launch {
                try {
                    task()
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: com.combo.monkeycompanion.visits.GoogleSignIn.Cancelled) {
                    // the person closed Google's sheet: nothing to report
                } catch (failure: Exception) {
                    error = true
                    message = if (failure is java.io.IOException && failure !is VisitServerException)
                        "Couldn’t reach PopPal. Try again when you’re connected."
                    else failure.message ?: "Try again."
                } finally {
                    busy = false
                }
            }
        }
        LaunchedEffect(registered, profile) {
            if (registered && !profile) {
                peers = client.cachedChats()?.peers.orEmpty()
                try {
                    peers = client.syncChats().peers
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    // Keep the cached list available while offline.
                }
            }
        }
        message?.let { Text(it, color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) }
        if (profile) {
            SetChatName(name, busy) { value ->
                attempt {
                    client.saveNameOnDevice(value)
                    name = client.savedName
                    client.syncName()
                    val needsPermission = !registered && client.registered && android.os.Build.VERSION.SDK_INT >= 33 &&
                        checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                    registered = client.registered
                    message = if (client.nameNeedsSync) "Name saved on this phone" else "Display name saved"
                    if (needsPermission) requestChatNotifications(this@SettingsActivity)
                }
            }
            // v10.56 Sign in with Google: keeps your username and friends if you change or reset your phone
            if (com.combo.monkeycompanion.visits.GoogleSignIn.available && client.configured) {
                if (registered && google) {
                    SNote("✓ Linked with Google. On a new phone, use “Restore with Google” to get your username and friends back.")
                } else if (registered) {
                    androidx.compose.material3.OutlinedButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
                        attempt {
                            client.linkGoogle(com.combo.monkeycompanion.visits.GoogleSignIn.idToken(this@SettingsActivity))
                            google = client.googleLinked
                            message = "Linked with Google"
                        }
                    }) { Text("Sign in with Google") }
                    SNote("Keeps your username and friends safe if you change or reset your phone.")
                } else {
                    androidx.compose.material3.OutlinedButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
                        attempt {
                            val restored = client.restoreWithGoogle(com.combo.monkeycompanion.visits.GoogleSignIn.idToken(this@SettingsActivity))
                            name = client.savedName
                            registered = client.registered
                            google = true
                            message = "Welcome back, ${restored.displayName}"
                        }
                    }) { Text("Restore with Google") }
                    SNote("Used PopPal on another phone? Restore your username and friends.")
                }
            }
            if (registered) {
                if (showBlocked) {
                    DestinationRow("Blocked accounts", expanded = true) { showBlocked = false; blockedOptions = null }
                    BlockedFriends(client, busy, ::attempt) { blockedOptions = it }
                    blockedOptions?.let { person ->
                        FriendSafety(person, alreadyBlocked = true, busy = busy, block = {}, report = { reason ->
                            attempt {
                                client.report(person.handle, reason)
                                blockedOptions = null
                                message = "Report sent"
                            }
                        })
                    }
                } else {
                    // v10.121 mobile number and "People who have my number can find me"
                    com.combo.monkeycompanion.visits.PhoneSettings(client, busy, ::attempt)
                    DiscoverySettings(client, busy, ::attempt)
                    DestinationRow("Blocked accounts", expanded = false) { if (!busy) showBlocked = true }
                    // v10.124 Delete my account (Play asks for this inside the app as well as on the web)
                    TextButton(enabled = !busy, onClick = { confirmDelete = true }) {
                        Text("Delete my account", color = MaterialTheme.colorScheme.error)
                    }
                }
                if (confirmDelete) AlertDialog(
                    onDismissRequest = { confirmDelete = false },
                    title = { Text("Delete your PopPal account?") },
                    text = {
                        Text("This removes your username, friends, chats, friend requests, Google link and mobile number " +
                            "from PopPal for good. Friends can't send you visits any more. It can't be undone.\n\n" +
                            "Your character, stars and powers stay on this phone.")
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            confirmDelete = false
                            attempt {
                                try {
                                    client.deleteAccount()
                                } catch (e: VisitServerException) {
                                    if (e.status == 404) throw VisitServerException(
                                        "The PopPal server isn't updated for this yet. Email planp1125@gmail.com " +
                                            "with the subject \"Delete PopPal Account\" and we'll delete it within 7 days.", 404)
                                    throw e
                                }
                                name = null; registered = false; google = false; peers = emptyList()
                                message = "Your PopPal account was deleted."
                            }
                        }) { Text("Delete forever", color = MaterialTheme.colorScheme.error) }
                    },
                    dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Keep my account") } },
                )
            } else if (name != null) {
                TextButton(enabled = !busy, onClick = {
                    attempt { client.syncName(); registered = client.registered }
                }) { Text("Retry Friends connection") }
            }
        } else {
            FloatingVisitsControls(floating) { client.overlayEnabled = it; floating = it }
            DestinationRow("Message notifications") { requestChatNotifications(this@SettingsActivity) }
            if (registered) ActionSettings(client, peers, busy, ::attempt)
            SNote("Visits wait while you’re on a call or using full-screen video or games.")
        }
    }

    @Composable
    private fun CompanionSettings(target: String?, r: Int) {
        val sections = listOf(
            "chat" to "Chat & voice", "touch" to "Touch, motion & battery", "buddy" to "Behaviour & quiet hours",
            "personality" to "Personality", "habits" to "Daily habits", "appearance" to "Appearance",
            "wallpaper" to "Live wallpaper", "superpowers" to "Superpowers",
        )
        var panel by rememberSaveable { mutableStateOf(target?.takeIf { id -> sections.any { it.first == id } }) }
        if (target == "character") CharacterCard(r)
        DestinationRow("Companion size") {
            startActivity(Intent(this, SettaiDesignActivity::class.java).setAction(SettaiDesignActivity.ACTION_CHARACTER_SIZE))
        }
        sections.forEach { (id, label) ->
            DestinationRow(label, expanded = panel == id) { panel = if (panel == id) null else id }
            if (panel == id) when (id) {
                "chat" -> ChatVoiceCard(r)
                "touch" -> RestCard(r)
                "buddy" -> BuddyCard(r)
                "personality" -> PersonalityCard(r)
                "habits" -> { EngagementCard(r); Fun5Card(r) }
                "appearance" -> AppearanceCard()
                "wallpaper" -> WallpaperSettings()
                "superpowers" -> SuperpowersCard(r)
            }
        }
    }

    @Composable
    private fun HistorySettings(@Suppress("UNUSED_PARAMETER") r: Int) {
        SCard("Friend chats", "This phone keeps up to 90 days and 1,000 messages per friend.") {}
        if (com.combo.monkeycompanion.brain.Distribution.aiFeatures) {
            DestinationRow("Remembered facts") { startActivity(Intent(this, MemoryActivity::class.java)) }
            DestinationRow("AI feedback") { startActivity(Intent(this, ReportsActivity::class.java)) }
        }
        DestinationRow("Recent actions log") { showLog = true }
        SCard("AI chat memory") {
            val turns = listOf(0, 4, 8, 15)
            SChoice("Remember conversations", turns.map { if (it == 0) "Remember nothing" else "Last $it exchanges" },
                turns.indexOf(s.memoryTurns).coerceAtLeast(2)) { s.memoryTurns = turns[it]; bump() }
            var ask by rememberSaveable { mutableStateOf(false) }
            SSecondary("Clear AI chat history") { ask = true }
            if (ask) AlertDialog(onDismissRequest = { ask = false }, title = { Text("Clear AI chat history?") },
                confirmButton = { TextButton(onClick = {
                    ChatHub.clearMemory()
                    clearedText = "AI chat history cleared."
                    ask = false
                }) { Text("Clear history") } },
                dismissButton = { TextButton(onClick = { ask = false }) { Text("Cancel") } })
            if (clearedText.isNotBlank()) SNote(clearedText)
        }
    }

    @Composable
    private fun AboutSettings(@Suppress("UNUSED_PARAMETER") r: Int) {
        var taps by remember { mutableIntStateOf(0) }
        DestinationRow("PopPal ${BuildConfig.VERSION_NAME}", "Build ${BuildConfig.VERSION_CODE} · ${BuildConfig.FLAVOR}") {
            if (BuildConfig.FLAVOR != "play" && ++taps == 7) {   // v10.90.6: no hidden switch in the Play build
                s.devChatGpt = !s.devChatGpt
                Toast.makeText(this, if (s.devChatGpt) "ChatGPT developer sign-in shown" else "ChatGPT developer sign-in hidden",
                    Toast.LENGTH_SHORT).show()
                taps = 0
                bump()
            }
        }
        SNote("Offline brain: ${com.combo.monkeycompanion.mind.RustMind.version ?: "unavailable"}")
        var help by rememberSaveable { mutableStateOf(false) }
        DestinationRow("Help", expanded = help) { help = !help }
        if (help) SNote("Invite people from Chats. To start a floating companion, open Characters, choose your main character, then tap Start companion.")
        var credits by rememberSaveable { mutableStateOf(false) }
        DestinationRow("Face model credits", expanded = credits) { credits = !credits }   // v10.95: CC BY credit for the training photos
        if (credits) SNote(remember { runCatching { assets.open("face_model_credits.txt").bufferedReader().use { it.readText() } }.getOrDefault("") })
    }

    @Composable
    private fun WallpaperSettings() {
        DestinationRow("Set as live wallpaper") {
            if (MonkeyOverlayService.running) MonkeyOverlayService.stop(this)
            runCatching { startActivity(SettaiWallpaperService.chooserIntent(this)) }
                .onFailure { startActivity(Intent(android.app.WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)) }
        }
        DestinationRow("Edit climbing spots") { startActivity(Intent(this, SpotsEditorActivity::class.java)) }
        var choose by remember { mutableStateOf(false) }
        DestinationRow("Wallpaper background") { choose = true }
        if (choose) AlertDialog(onDismissRequest = { choose = false }, title = { Text("Wallpaper background") },
            text = {
                Column {
                    val colors = listOf(
                        "Deep green" to 0xFF2E5E4E.toInt(), "Night blue" to 0xFF1E2A44.toInt(),
                        "Warm sand" to 0xFFE9D8B4.toInt(), "Dusk purple" to 0xFF3A2A4A.toInt(),
                    )
                    DestinationRow("Soft jungle") { choose = false; WallpaperPrefs.setBackground(this@SettingsActivity, WallpaperPrefs.BG_JUNGLE) }
                    for ((label, color) in colors) DestinationRow(label) {
                        choose = false
                        WallpaperPrefs.setBackground(this@SettingsActivity, WallpaperPrefs.BG_COLOR, color = color)
                    }
                    DestinationRow("My own image") {
                        choose = false
                        @Suppress("DEPRECATION")
                        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                            .setType("image/*"), REQ_WALLPAPER)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choose = false }) { Text("Close") } })
    }

    @Composable
    private fun PermissionSettings() {
        val app = Uri.parse("package:$packageName")
        DestinationRow("Display over other apps") { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, app)) }
        DestinationRow("Notifications") { requestChatNotifications(this) }
        if (com.combo.monkeycompanion.brain.Distribution.notifReader)
            DestinationRow("Notification summary access") { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        DestinationRow("Battery exemption") {
            runCatching { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, app)) }
                .onFailure { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        }
        DestinationRow("App battery settings") { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app)) }
    }

    // ---------------- brain ----------------

    private fun activate(choice: BrainChoice) {
        if (choice == BrainChoice.NONE) ChatHub.setBrainEnabled(false)
        ChatHub.chooseBrain(choice)
        if (choice == BrainChoice.OFFLINE && s.offlineModelPath.isNotBlank()) ChatHub.preloadOffline()
        bump()
    }

    @Composable
    private fun BrainPickerCard(@Suppress("UNUSED_PARAMETER") r: Int) {
        val choice = ChatHub.brainChoice()
        SCard("AI provider") {
            val cloud = com.combo.monkeycompanion.brain.Distribution.cloudBrain
            if (cloud) SRadio("PopPal Cloud", choice == BrainChoice.CLOUD,
                "40 requests per day. No sign-in needed.") { activate(BrainChoice.CLOUD) }
            if (ChatHub.chatGptOffered()) {
                SRadio("ChatGPT", choice == BrainChoice.CHATGPT,
                    if (ChatGptAuth.signedIn) "Signed in as ${ChatGptAuth.email.ifBlank { "your ChatGPT account" }}"
                    else "Connect your ChatGPT Plus or Pro account.") {
                    if (ChatGptAuth.signedIn) activate(BrainChoice.CHATGPT)
                    else if (!signingIn) {
                        signingIn = true
                        signInNote = "Waiting for ChatGPT sign-in…"
                        ChatGptAuth.signIn(this@SettingsActivity) { failure ->
                            runOnUiThread {
                                if (!isDestroyed) {
                                    signingIn = false
                                    signInNote = failure ?: "Connected to ChatGPT"
                                    if (failure == null) activate(BrainChoice.CHATGPT) else bump()
                                }
                            }
                        }
                    }
                }
                if (ChatGptAuth.signedIn) TextButton(onClick = {
                    ChatGptAuth.signOut()
                    if (choice == BrainChoice.CHATGPT) activate(BrainChoice.CLOUD) else bump()
                    signInNote = "Signed out of ChatGPT"
                }) { Text("Sign out of ChatGPT") }
                if (signInNote.isNotBlank()) SNote(signInNote)
            }
            SRadio("On-device model", choice == BrainChoice.OFFLINE,
                "Works offline after you install a model.") { activate(BrainChoice.OFFLINE) }
            if (cloud) SRadio("My own API key", choice == BrainChoice.OWN_KEY, "Use a supported provider or server.") {
                activate(BrainChoice.OWN_KEY)
            }
            if (!cloud) SNote("Everything stays on this phone: the on-device model answers without the internet.")
            SRadio(if (cloud) "Off" else "Built-in replies", choice == BrainChoice.NONE, "Built-in reactions and games stay available.") {
                activate(BrainChoice.NONE)
            }
        }
    }

    private fun loadOnline() {
        val pr = shownProvider
        keyText = ""
        modelText = s.modelFor(pr)
        urlText = s.customBaseUrl
        tokenText = ""
    }

    private fun saveOnline() {
        val pr = shownProvider
        val k = keyText.trim()
        if (k.isNotEmpty()) { s.setApiKeyFor(pr, k); keyText = "" }
        s.setModelFor(pr, modelText)
        if (pr == Provider.CUSTOM) s.customBaseUrl = urlText
    }

    @Composable
    private fun OnlineCard(@Suppress("UNUSED_PARAMETER") r: Int) {
        if (!s.useOwnApiKey) {
            SCard("PopPal Cloud", "Built in. No key or Gmail needed. 40 requests per phone per day (the count restarts at 5:30 AM India time). Local commands cost nothing. Your messages and character context go to Gemini; the gateway keeps only a daily count.") {
                ChatHub.cloudLeftToday()?.let { SNote("Left today: $it of 40") }
                SSwitch("Cloud also writes the automatic lines", s.cloudAutoLines,
                    "Touch reactions, falls, idle thoughts and quips. Off = only your own chats use the 40, and ${nm} uses built-in lines for the rest. On = more surprising lines, but the 40 can run out in a few minutes of play.") { s.cloudAutoLines = it; bump() }
                SSecondary("Test the brain") { runTest { onlineResult = it } }
                if (onlineResult.isNotBlank()) Text(onlineResult)
            }
            return
        }
        SCard("Your own API key", "Advanced. Your key is stored encrypted on this phone and used instead of PopPal Cloud.") {
            val providers = Provider.entries
            SChoice("Provider", providers.map { it.label }, providers.indexOf(shownProvider).coerceAtLeast(0)) { pos ->
                saveOnline(); shownProvider = providers[pos]; s.provider = shownProvider; loadOnline(); bump()
            }
            val saved = s.apiKeyFor(shownProvider)
            SField(keyText, { keyText = it }, "API key",
                placeholder = if (saved.isNotEmpty()) "Saved ••••${saved.takeLast(4)} (type to replace)" else "Paste API key", secret = true)
            SNote("Get a key: ${shownProvider.keyHint}")
            SField(modelText, { modelText = it }, "Model", placeholder = shownProvider.defaultModel.ifEmpty { "e.g. llama3.1" })
            if (shownProvider == Provider.CUSTOM) SField(urlText, { urlText = it }, "Server base URL", placeholder = "https://my-server/v1")
            SSecondary("Pick model from my account") { saveOnline(); pickModel(auto = false) }
            SPrimary("Save & test") { saveOnline(); s.provider = shownProvider; pickModel(auto = true); bump() }
            if (onlineResult.isNotBlank()) Text(onlineResult)
            androidx.compose.material3.TextButton(onClick = { saveOnline(); s.useOwnApiKey = false; bump() }) { Text("← Back to PopPal Cloud") }
        }
    }

    /** v10.13.2: the provider's live model list (only chat models; Gemini: those supporting generateContent). Blocking. */
    private fun fetchModels(pr: Provider): List<String> {
        val key = s.apiKeyFor(pr)
        val b = okhttp3.Request.Builder()
        when (pr) {
            Provider.GEMINI -> b.url("https://generativelanguage.googleapis.com/v1beta/models?pageSize=1000").header("x-goog-api-key", key)
            Provider.ANTHROPIC -> b.url("https://api.anthropic.com/v1/models?limit=100").header("x-api-key", key).header("anthropic-version", "2023-06-01")
            else -> {
                val base = (if (pr == Provider.CUSTOM) s.customBaseUrl else pr.baseUrl).trimEnd('/')
                b.url("$base/models"); if (key.isNotBlank()) b.header("Authorization", "Bearer $key")
            }
        }
        com.combo.monkeycompanion.ai.Http.client.newCall(b.build()).execute().use { r ->
            if (!r.isSuccessful) throw com.combo.monkeycompanion.ai.Http.fail(r)
            val body = r.body?.string().orEmpty()
            val ids = if (pr == Provider.GEMINI) com.combo.monkeycompanion.ai.ModelList.parseGemini(body) else com.combo.monkeycompanion.ai.ModelList.parseOpenAi(body)
            return com.combo.monkeycompanion.ai.ModelList.sortForChat(ids)
        }
    }

    /** Fetch the list; [auto] = keep a valid model or switch to the newest flash, then test. Otherwise let the user pick. */
    private fun pickModel(auto: Boolean) {
        val pr = shownProvider
        if (pr != Provider.CUSTOM && s.apiKeyFor(pr).isBlank()) { onlineResult = "Paste your API key first."; return }
        onlineResult = "Checking which models your key can use…"
        Thread {
            val res = runCatching { fetchModels(pr) }
            ui.post {
                val ids = res.getOrNull().orEmpty()
                if (auto) {
                    val cur = s.modelFor(pr)
                    if (ids.isNotEmpty() && cur !in ids) com.combo.monkeycompanion.ai.ModelList.pickDefault(ids)?.let { s.setModelFor(pr, it); modelText = it }
                    runTest { onlineResult = it }
                    return@post
                }
                if (ids.isEmpty()) { onlineResult = "❌ " + (res.exceptionOrNull()?.message ?: "No chat models found for this key."); return@post }
                onlineResult = "${ids.size} models available."
                modelChoices = pr to ids
            }
        }.start()
    }

    private fun runTest(out: (String) -> Unit) {
        out("Testing… (an on-device model can take 10-60 s to load the first time)")
        val b = ChatHub.brain()
        val t0 = android.os.SystemClock.elapsedRealtime()
        ChatHub.test(b) { r ->
            r.onSuccess {
                val secs = (android.os.SystemClock.elapsedRealtime() - t0) / 1000f
                val ob = b as? com.combo.monkeycompanion.ai.OfflineBrain
                val where = ob?.loadedOn?.let { " · ran on $it" } ?: ""
                val fell = if (ob != null && s.offlineUseGpu && ob.loadedOn == "CPU")
                    "\n(GPU didn't work on this phone, so it used the CPU: ${ob.gpuError ?: "unknown reason"})" else ""
                out("✅ ${b.label} says: $it\n(${"%.1f".format(secs)} s$where)$fell")
            }
            r.onFailure { out("❌ ${it.message}") }
        }
    }

    // ---------------- offline ----------------

    @Composable
    private fun OfflineCard(@Suppress("UNUSED_PARAMETER") r: Int) {
        SCard("On-device brain") {
            val path = s.offlineModelPath
            val f = File(path)
            Text(when {
                path.isBlank() -> "No model chosen yet."
                ModelStore.isDownloading(this@SettingsActivity) -> "Downloading ${f.name}…"
                f.exists() -> "Using: ${f.name} (${mb(f.length())})"
                else -> "Chosen model file is missing: ${f.name}"
            })
            SSubhead("Download a model")
            ModelStore.CATALOG.forEachIndexed { i, m ->
                val inUse = File(s.offlineModelPath).name == m.file
                SRadio(m.title + if (inUse) "  ✅ in use" else "", catalogPick == i, m.blurb) {
                    catalogPick = i
                    val inst = ModelStore.installed(this@SettingsActivity).firstOrNull { it.name == m.file }
                    if (inst != null && inst.path != s.offlineModelPath && !ModelStore.isDownloading(this@SettingsActivity)) {
                        s.offlineModelPath = inst.path; ChatHub.preloadOffline()
                    } else if (inst == null) dlText = "${m.title} isn't on this phone yet. Tap Download. Still using: ${File(s.offlineModelPath).name.ifBlank { "none" }}"
                    bump()
                }
            }
            SNote("Gated models: open the model's Hugging Face page, accept the license, then create a Read token at huggingface.co/settings/tokens.")
            val tk = s.hfToken
            SField(tokenText, { tokenText = it }, "Hugging Face token (only for gated models)",
                placeholder = if (tk.isNotEmpty()) "Saved ••••${tk.takeLast(4)} (type to replace)" else null, secret = true)
            SPrimary("Download: ${ModelStore.CATALOG[catalogPick].title.substringBefore(" (")}") { startDownload() }
            // v10.54.2: what the download is doing, right under its button (it used to sit lower and was easy to miss)
            dlFrac?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth()) }
            if (dlText.isNotBlank()) Text(dlText, style = MaterialTheme.typography.bodyMedium)
            SSecondary("Open model page on Hugging Face") {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ModelStore.CATALOG[catalogPick].pageUrl)))
            }
            if (dlFrac != null && ModelStore.isDownloading(this@SettingsActivity)) SSecondary("Cancel download") {
                ModelStore.cancelDownload(this@SettingsActivity); dlText = "Download cancelled."; dlFrac = null
            }
            SSecondary("Import a model file (.litertlm) from storage") { pickFile() }
            SSubhead("Models on this phone")
            val files = ModelStore.installed(this@SettingsActivity)
            val free = ModelStore.freeBytes(this@SettingsActivity)
            if (files.isEmpty()) SNote("None yet. Free space: ${mb(free)}")
            for (file in files) {
                val active = file.path == path
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text((if (active) "✅ " else "") + "${file.name}\n${mb(file.length())}", modifier = Modifier.weight(1f))
                    if (!active) TextButton(onClick = { s.offlineModelPath = file.path; ChatHub.preloadOffline(); bump() }) { Text("Use") }
                    TextButton(onClick = { if (active) s.offlineModelPath = ""; file.delete(); bump() }) { Text("Delete") }
                }
            }
            if (files.isNotEmpty()) SNote("Free space: ${mb(free)}")
            SSwitch("Use GPU", s.offlineUseGpu, "Faster replies, but a big model can make the whole phone lag: turn off if it does.") { s.offlineUseGpu = it; bump() }
            SSwitch("Let the on-device brain use phone powers", s.offlineTools, "Tags like [alarm 07:00].") { s.offlineTools = it; bump() }
            SSecondary("Test on-device brain") { runTest { offlineResult = it } }
            if (offlineResult.isNotBlank()) Text(offlineResult)
        }
    }

    private fun mb(b: Long) = if (b >= 1_000_000_000) String.format(Locale.US, "%.2f GB", b / 1e9) else String.format(Locale.US, "%.0f MB", b / 1e6)

    private fun startDownload() {
        val m = ModelStore.CATALOG[catalogPick]
        val typed = tokenText.trim()
        if (typed.isNotEmpty()) { s.hfToken = typed; tokenText = "" }
        val token = s.hfToken
        if (m.gated && token.isBlank()) { dlText = "This model needs a Hugging Face token: accept the license on its page, then paste a Read token above."; return }
        if (ModelStore.isDownloading(this)) { dlText = "A download is already running."; return }
        dlText = "Checking…"
        Thread {
            try {
                val probe = ModelStore.probe(m.url, token)
                val need = if (probe.sizeBytes > 0) probe.sizeBytes else m.approxMb * 1_000_000L
                val free = ModelStore.freeBytes(this)
                if (free < need + 300_000_000L) { ui.post { dlText = "Not enough space: needs ${mb(need)}, only ${mb(free)} free." }; return@Thread }
                val target = ModelStore.startDownload(this, probe, m.file, m.title)
                s.offlineModelPath = target.path
                ui.post {
                    dlText = "Download started (${mb(need)}). You can leave this screen; it continues in the background and shows in your notifications."
                    android.widget.Toast.makeText(this, "Downloading ${m.title.substringBefore(" (")}…", android.widget.Toast.LENGTH_SHORT).show()
                    pollDownload()
                }
            } catch (e: Exception) {
                ui.post {
                    dlText = "❌ ${e.message}"
                    android.widget.Toast.makeText(this, "Download didn't start: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun pollDownload() {
        val p = ModelStore.progress(this) ?: run { dlFrac = null; return }
        when (p.status) {
            DownloadManager.STATUS_SUCCESSFUL -> {
                dlFrac = null; dlText = "✅ Download complete!"
                ModelStore.clearDownloadRecord(this)
                s.brainType = BrainType.OFFLINE; ChatHub.setBrainEnabled(true)
                ChatHub.preloadOffline(); bump()
                return
            }
            DownloadManager.STATUS_FAILED -> {
                dlFrac = null
                dlText = "❌ Download failed (code ${p.reason}). Check your connection and space, then try again."
                ModelStore.clearDownloadRecord(this)
                return
            }
            else -> {
                val frac = if (p.total > 0) p.done.toDouble() / p.total else 0.0
                dlFrac = frac.toFloat()
                val state = when (p.status) {
                    DownloadManager.STATUS_PAUSED -> "Paused (waiting for network)"
                    DownloadManager.STATUS_PENDING -> "Waiting"
                    else -> "Downloading"
                }
                dlText = "$state: ${mb(p.done)} / ${if (p.total > 0) mb(p.total) else "?"} (${(frac * 100).toInt()}%)"
            }
        }
        ui.postDelayed({ pollDownload() }, 1000)
    }

    private fun pickFile() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
        @Suppress("DEPRECATION")
        startActivityForResult(i, REQ_PICK)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        if (requestCode == REQ_WALLPAPER) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            WallpaperPrefs.setBackground(this, WallpaperPrefs.BG_IMAGE, image = uri.toString())
            return
        }
        if (requestCode != REQ_PICK) return
        var name = "imported.litertlm"; var size = -1L
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                c.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { name = c.getString(it) ?: name }
                c.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 }?.let { size = c.getLong(it) }
            }
        }
        if (!name.endsWith(".litertlm")) dlText = "⚠ \"$name\" isn't a .litertlm file. This app runs LiteRT-LM models (.litertlm); it may not load."
        val free = ModelStore.freeBytes(this)
        if (size > 0 && free < size + 200_000_000L) { dlText = "Not enough space to import (${mb(size)} needed, ${mb(free)} free)."; return }
        val target = File(ModelStore.modelsDir(this), name.replace(Regex("[^A-Za-z0-9._-]"), "_"))
        dlFrac = 0f
        Thread {
            try {
                val part = File(target.path + ".part")
                contentResolver.openInputStream(uri)!!.use { inp ->
                    part.outputStream().use { out ->
                        val buf = ByteArray(1 shl 20)
                        var done = 0L; var last = 0L
                        while (true) {
                            val n = inp.read(buf); if (n < 0) break
                            out.write(buf, 0, n); done += n
                            if (done - last > 20_000_000) {
                                last = done
                                val dd = done
                                ui.post {
                                    dlText = "Importing ${mb(dd)}${if (size > 0) " / " + mb(size) else ""}…"
                                    if (size > 0) dlFrac = dd.toFloat() / size
                                }
                            }
                        }
                    }
                }
                target.delete(); part.renameTo(target)
                s.offlineModelPath = target.path
                ui.post { dlFrac = null; dlText = "✅ Imported ${target.name}"; ChatHub.preloadOffline(); bump() }
            } catch (e: Exception) {
                ui.post { dlFrac = null; dlText = "❌ Import failed: ${e.message}" }
            }
        }.start()
    }

    // ---------------- rest, battery & energy ----------------

    private val energyWindow = ArrayDeque<com.combo.monkeycompanion.overlay.EnergyMeter.Sample>()

    private fun refreshEnergy() {
        val em = com.combo.monkeycompanion.overlay.EnergyMeter
        val now = em.sample()
        energyWindow.addLast(now)
        while (energyWindow.size > 1 && now.wallMs - energyWindow.first().wallMs > 10_000L) energyWindow.removeFirst()
        val first = energyWindow.first()
        energyText = em.describe(if (now.wallMs - first.wallMs >= 1500L) first to now else null, now) +
            "\nMind CPU: " + com.combo.monkeycompanion.mind.MindHub.cpuSummary() +
            "\n(Estimate: ~200 mA per fully busy CPU core; screen and GPU compositing not included. The window includes this Settings screen.)"
        ui.postDelayed({ refreshEnergy() }, 2000L)
    }

    /** v10.17.1: System / Light / Dark app theme (the overlay character is never affected). */
    @Composable
    private fun AppearanceCard() {
        val T = com.combo.monkeycompanion.theme.ThemeSkin
        val modes = listOf(T.SYSTEM, T.LIGHT, T.DARK)
        SCard("Appearance", "App screens only. Your characters on the phone screen never change.") {
            SChoice(null, listOf("Follow phone (System)", "Light", "Dark"), modes.indexOf(T.mode(this@SettingsActivity)).coerceAtLeast(0)) {
                if (modes[it] != T.mode(this@SettingsActivity)) { T.setMode(this@SettingsActivity, modes[it]); recreate() }
            }
        }
    }

    @Composable
    private fun RestCard(@Suppress("UNUSED_PARAMETER") r: Int) {
        val secs = listOf(30, 60, 120, 300, 600, 0)
        val names = listOf("After 30 seconds", "After 1 minute", "After 2 minutes", "After 5 minutes", "After 10 minutes", "Never")
        SCard("Touch, motion & battery", "Auto-rest: if you don't play with ${nm} for a while, it hides behind the nearest edge (just a tab). Tap the tab to call it back, double-tap to chat. It also pops out for low battery, overheating and timers.") {
            SChoice("Auto-rest", names, secs.indexOf(s.restSeconds).let { if (it < 0) 2 else it }) { s.restSeconds = secs[it]; bump() }
            SSwitch("Come back out after I unlock the phone", s.comeOutOnUnlock) { s.comeOutOnUnlock = it; bump() }
            SSwitch("Battery saver", s.batterySaver, "Lower frame rate, fewer random moves and quips, rests within 1 minute.") { s.batterySaver = it; bump() }
            SSwitch("Let ${nm} roam", s.roam, "Climb the sides, hang from the top, drop down.") { s.roam = it; bump() }
            SSwitch("Random comedy bits", s.gags, "Sneezes, juggling, air guitar…") { s.gags = it; bump() }
            SSwitch("Smooth animation (beta)", s.smoothAnimation, "Squishy landings, tails, ears, hair and capes that swing and settle.") { s.smoothAnimation = it; bump() }
            SSwitch("Living reactions (beta)", s.livingReactions, "Every touch gets a fresh reaction, never the same one twice in a row.") { s.livingReactions = it; bump() }
            SSwitch("Sound effects", s.soundEffects, "Smash game, fireworks. Always quiet when your phone is on silent or vibrate.") { s.soundEffects = it; bump() }
            SChoice("Tilt vibration", listOf("Off", "Bumps only (default)", "Bumps + rolling"), s.tiltBuzz.coerceIn(0, 2)) { s.tiltBuzz = it; bump() }
            SSwitch("Touch feel", s.touchFeel, "Feel them in your hand: a bump when picked up, a rattle when shaken, a purr when petted, a heartbeat when you keep holding, slingshot clicks, landing thumps.") { s.touchFeel = it; bump() }
            SSwitch("Slingshot starts the game", s.slingGame, "Hold your character a moment, pull back and keep holding through 3, 2, 1: the Slingshot game starts with that pull. Let go before GO for a plain fling. Off = always a plain fling (the game stays in the long-press menu › Games).") { s.slingGame = it; bump() }
            SSwitch("Throw on fast flick", s.flickThrow, "A very fast flick throws the character (SPLAT, THWACK, PANCAKE). Off: any swipe makes it travel with its own power.") { s.flickThrow = it; bump() }
            SSwitch("Double-tap for power", s.doubleTapPower, "Double-tap a character and it fires one of its powers. Off: double-tap opens the chat.") { s.doubleTapPower = it; bump() }
            SSwitch("Chat buttons", s.chatButton, "Faint 💬 on the left and 🎤 on the right of each character.") { s.chatButton = it; bump() }
            SSubhead("Energy")
            SNote(energyText)
            SNote("Every change here applies to your companion right away. No need to save or restart.")
        }
    }

    // ---------------- character ----------------

    @Composable
    private fun CharacterCard(@Suppress("UNUSED_PARAMETER") r: Int) {
        val reg = com.combo.monkeycompanion.character.CharacterRegistry
        val c = reg.current
        SCard("Character", "Switching body keeps your chats, memory, routines and settings. Each character has its own personality, lines and superpowers.") {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (ch in com.combo.monkeycompanion.character.CustomCompanionStore.pickable(this@SettingsActivity)) {
                    val picked = ch.id == c.id
                    Card(
                        onClick = { if (!picked) { s.characterId = ch.id; s.applyCharacter(); bump() } },
                        colors = CardDefaults.cardColors(containerColor = if (picked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.width(96.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(6.dp)) {
                            androidx.compose.ui.viewinterop.AndroidView(factory = { ctx -> CharacterPreviewView(ctx, ch) },
                                update = { it.picked = picked }, modifier = Modifier.fillMaxWidth().height(96.dp))
                            Text(ch.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }
                }
            }
            Text("${c.name}: ${c.tagline}" + if (c.wardrobe.isNotEmpty()) "  (${c.wardrobe.size} wardrobe item${if (c.wardrobe.size == 1) "" else "s"})" else "")
            if (c.wardrobe.isNotEmpty()) SSecondary("Wardrobe") {
                startActivity(Intent(this@SettingsActivity, WardrobeActivity::class.java).putExtra("character", c.id))
            }
            SSecondary("Character Studio (create from a photo, import)") { startActivity(Intent(this@SettingsActivity, CompanionStudioActivity::class.java)) }
        }
    }

    /** v10.38.23: how often characters use their OWN powers by themselves (which powers = each character's own list). */
    @Composable
    private fun SuperpowersCard(@Suppress("UNUSED_PARAMETER") r: Int) {
        val powers = com.combo.monkeycompanion.brain.Superpowers
        val ids = listOf(powers.OFF, powers.RANDOM, powers.OFTEN)
        val sel = when (s.power) { powers.OFF -> 0; powers.OFTEN -> 2; else -> 1 }
        val who = com.combo.monkeycompanion.character.CharacterRegistry.current
        SCard("Superpowers", "Each character only ever uses its own powers. Double-tap and the long-press ⚡ menu fire one any time.") {
            SChoice("Use powers by themselves", listOf("Off", "Sometimes", "Often"), sel) { s.power = ids[it]; bump() }
            SNote(when (sel) {
                0 -> "Off: characters never use a power on their own (double-tap and the menu still work)."
                2 -> "Often: about every 12 seconds of play, never with Battery saver on or while resting."
                else -> "Sometimes: now and then while you're around, never with Battery saver on or while resting."
            })
            SNote("${who.name}'s powers: " + com.combo.monkeycompanion.brain.PowerPrefs.enabled(who).joinToString { it.title } + ".")
            if (who.id.startsWith("custom_")) SSecondary("Choose ${who.name}'s powers (Creator Studio)") {
                startActivity(Intent(this@SettingsActivity, CompanionStudioActivity::class.java).putExtra("character", who.id))
            } else if (com.combo.monkeycompanion.brain.PowerPrefs.choosable(who)) SSecondary("Choose ${who.name}'s powers") {
                startActivity(Intent(this@SettingsActivity, PowerChoiceActivity::class.java).putExtra("id", who.id))
            }
            if (who.id == "kaaval") {   // v10.113 test switch for the rare thunder scene
                val ctx = this@SettingsActivity
                SSwitch("Test: Karuppu's thunder on every double-tap", com.combo.monkeycompanion.visits.KaruppuThunderRules.testEveryTime(ctx),
                    "Normally it comes rarely and can be sent to a friend once a week. On: every double-tap plays it and the weekly limit is lifted.") { on ->
                    com.combo.monkeycompanion.visits.KaruppuThunderRules.setTestEveryTime(ctx, on); bump()
                }
            }
        }
    }

    @Composable
    private fun BackgroundAiCard(@Suppress("UNUSED_PARAMETER") r: Int) {
        val modes = listOf("off", "gentle", "fast")
        SCard("Background AI", "Optional background intelligence, independent of character animations.") {
            SChoice(null, listOf("Off: only when you interact", "Gentle: occasional background reactions", "Fast: more frequent, more battery"),
                modes.indexOf(s.backgroundAi).coerceAtLeast(0)) { s.backgroundAi = modes[it]; bump() }
        }
    }

    // ---------------- personality & memory ----------------

    @Composable
    private fun PersonalityCard(@Suppress("UNUSED_PARAMETER") r: Int) {
        SCard("Personality & memory") {
            SSlider("How independent", s.mindIndependence, 0..100) { s.mindIndependence = it; bump() }
            SNote("Controls how often ${nm} acts on its own (exploring new apps, habits, gags, powers) and how strongly its traits show. High focus (typing, calls, meetings, banking, DND, quiet hours) always overrides.")
            SSecondary("Open ${nm}'s diary") { startActivity(Intent(this@SettingsActivity, DiaryActivity::class.java)) }
            SSwitch("Random AI quips", s.quipsEnabled, "Only when a real brain is set up (uses a little data and battery).") { s.quipsEnabled = it; bump() }
            val mins = listOf(5, 10, 15, 30, 60)
            SChoice("How often", mins.map { "About every $it minutes" }, mins.indexOf(s.quipMinutes).coerceAtLeast(2)) { s.quipMinutes = mins[it]; bump() }
        }
    }

    /** v4.2: proactive buddy, quiet hours, pipe-up topics, break nudges, phone moments, bubble chat and voice. */
    @Composable
    private fun BuddyCard(@Suppress("UNUSED_PARAMETER") r: Int) {
        val PL = com.combo.monkeycompanion.agent.ProLevel
        val levels = com.combo.monkeycompanion.agent.ProLevel.entries
        val QH = com.combo.monkeycompanion.agent.QuietHours
        var qStart by remember { mutableStateOf(QH.fmt(s.quietStart)) }
        var qEnd by remember { mutableStateOf(QH.fmt(s.quietEnd)) }
        var usage by remember { mutableStateOf(s.usageApps) }
        SCard("Buddy mode", "${NM} pipes up for moments that matter (a burst of messages, someone important, a delivery, an OTP, a long scroll session, full battery, good morning). Never while you type, call, game or watch fullscreen, in Do Not Disturb or in quiet hours.") {
            SChoice("How often it pipes up", levels.map { "${it.label}" + if (it.perHour > 0) " (max ${it.perHour}/hour)" else "" }, levels.indexOf(PL.of(s.proactiveLevel))) {
                s.proactiveLevel = levels[it].name; bump()
            }
            SNote(PL.of(s.proactiveLevel).help)
            // v10.38.25: saved as you type (a time like 23:00 is used as soon as it's complete)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SField(qStart, { qStart = it; QH.parse(it, -1).takeIf { v -> v >= 0 }?.let { v -> s.quietStart = v } }, "Quiet from", "23:00", modifier = Modifier.weight(1f))
                SField(qEnd, { qEnd = it; QH.parse(it, -1).takeIf { v -> v >= 0 }?.let { v -> s.quietEnd = v } }, "to", "07:00", modifier = Modifier.weight(1f))
            }
            SSubhead("What may it pipe up about?")
            for (c in com.combo.monkeycompanion.agent.ProCat.entries) {
                SSwitch(c.label + (if (c.minLevel.ordinal > com.combo.monkeycompanion.agent.ProLevel.CHILL.ordinal) " (Buddy+)" else ""), s.proactiveCat(c)) { s.setProactiveCat(c, it); bump() }
            }
            SNote("Messages, bursts and important people need the Notification reader power; chat-list digests need the Screen agent power. OTPs are shown only to you (never spoken or sent to a brain).")
            val usageMins = listOf(15, 20, 30, 45, 60, 90)
            SChoice("Break nudge", usageMins.map { "After $it min in one go" }, usageMins.indexOf(s.usageMinutes).coerceAtLeast(2)) { s.usageMinutes = usageMins[it]; bump() }
            SField(usage, { usage = it; s.usageApps = it }, "Break-nudge apps", "com.instagram.android, com.google.android.youtube")
            val ents = listOf("off", "sometimes", "often")
            SChoice("Power entrances", listOf("Off", "Sometimes (~30% of pipe-ups)", "Often (~60%)"), ents.indexOf(s.powerEntrances).coerceAtLeast(1)) { s.powerEntrances = ents[it]; bump() }
            SNote("Message summaries fly in, important ones arrive with a power strike, jokes come in on rockets / jets. Never with battery saver or with superpowers Off.")
            SSubhead("Phone moments")
            SNote("Little reactions when your phone does something (like plugging in the charger). Never in Do Not Disturb, quiet hours, calls or fullscreen.")
            for (m in com.combo.monkeycompanion.brain.PhoneMoments.Moment.entries) {
                SSwitch(m.label, s.phoneMoment(m.id)) { s.setPhoneMoment(m.id, it); bump() }
            }
        }
    }

    /** v10.53: the offline Rust brain: status, speed, and a box to try it (it is always on as the character's personality). */
    @Composable
    private fun OfflineBrainTester() {
        val mind = com.combo.monkeycompanion.mind.RustMind
        if (!mind.available) {
            SNote("Not available on this build: " + (mind.problem ?: "library missing") + ". ChatGPT and the normal replies still work.")
            return
        }
        val speed = remember { mind.benchMicros() }
        SNote("Ready: ${mind.version}. Always on, fully offline, nothing leaves your phone. " +
            (speed?.let { "About ${if (it < 1000f) "%.0f µs".format(it) else "%.1f ms".format(it / 1000f)} per message." } ?: ""))
        var text by remember { mutableStateOf("") }
        var result by remember { mutableStateOf("") }
        androidx.compose.material3.OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true,
            label = { Text("Try it: type anything (Tamil, Tanglish, English…)") }, modifier = Modifier.fillMaxWidth())
        SSecondary("Ask the offline brain") {
            val c = com.combo.monkeycompanion.character.CharacterRegistry.current
            val a = mind.respond(c.id, c.name, "", text.ifBlank { "hi" })
            result = if (a == null) "No answer (the brain hit a problem)." else
                "${c.name}: ${a.line}\n\nRead as: ${a.reading.intent} · mood ${a.reading.mood} · act ${a.reading.act} · hands ${a.reading.gesture} · ${a.micros} µs"
        }
        if (result.isNotEmpty()) SNote(result)
        SNote("When Give Brain is off, chat uses this offline brain for replies. With ChatGPT selected, it reacts while the full answer loads.")
    }

    /** v10.51.2: chat & voice in its own card (it was hidden at the bottom of Buddy mode, which the new Settings tab doesn't open). */
    @Composable
    private fun ChatVoiceCard(@Suppress("UNUSED_PARAMETER") r: Int) {
        SCard("Chat & voice", "How replies are said: out loud, word by word, and how long the bubble chat stays open.") {
            val tos = listOf(30, 60, 120, 300, 0)
            SChoice("Close the bubble chat", listOf("After 30 s idle", "After 1 min idle", "After 2 min idle (default)", "After 5 min idle", "Never by itself"),
                tos.indexOf(s.chatTimeoutSecs).let { if (it < 0) 2 else it }) { s.chatTimeoutSecs = tos[it]; bump() }
            SSwitch("Human pace: say replies word by word", s.humanPace, "The mouth and hands follow each word, with small pauses at commas and full stops. Tap the bubble to show the rest at once.") { s.humanPace = it; bump() }
            val speeds = listOf(3f, 5f, 7f)
            SChoice("Talking speed", listOf("Calm (3 words a second)", "Normal (5, default)", "Fast (7)"),
                speeds.indexOf(s.talkSpeed).let { if (it < 0) 1 else it }) { s.talkSpeed = speeds[it]; bump() }
            SSwitch("Speak the answer when I asked by voice", s.speakVoiceReplies) { s.speakVoiceReplies = it; bump() }
            SSwitch("Use Google's voice popup for 🎤 (opens over the screen)", s.voicePopup) { s.voicePopup = it; bump() }
            SSwitch("Speak all replies out loud", s.speakReplies) { s.speakReplies = it; bump() }
            if (!s.groupEnabled(com.combo.monkeycompanion.powers.CapGroup.VOICE)) {
                SNote("The 🎤 needs the Voice power, which is off. (Speaking replies works without it.)")
                SSecondary("Turn on the Voice power") { s.setGroupEnabled(com.combo.monkeycompanion.powers.CapGroup.VOICE, true); bump() }
            }
        }
    }

    /** v10.19: daily habits (friendship heart, daily hello, streak sulking, goodnight). */
    @Composable
    private fun EngagementCard(@Suppress("UNUSED_PARAMETER") r: Int) {
        val S = com.combo.monkeycompanion.fun5.Fun5Store
        val f = com.combo.monkeycompanion.v5.Friendship
        val st = S.friendship(this); val b = S.bond(this)
        SCard("Engagement") {
            Text("Friendship ${com.combo.monkeycompanion.v5.Bond.points(st.xp)}/100 · level ${f.level(st.xp)} (${f.title(f.level(st.xp))}) · " +
                "${st.streak}-day streak · feeling ${com.combo.monkeycompanion.v5.Bond.warmthWord(b.warmth)}")
            SNote("Friendship grows when you pat, chat, play games and come back each day. The level never goes down.")
            for (ft in com.combo.monkeycompanion.fun5.Fun5Store.Feature.entries.filter { it.engagement }) SSwitch(ft.title, S.on(this@SettingsActivity, ft), ft.help) { S.set(this@SettingsActivity, ft, it); bump() }
        }
    }

    /** v5: one on/off per big feature; the characters decide the rest. */
    @Composable
    private fun Fun5Card(@Suppress("UNUSED_PARAMETER") r: Int) {
        val S = com.combo.monkeycompanion.fun5.Fun5Store
        SCard("Things ${nm} does by itself", "Games, clips and the friendship level are always there. These switches cover what ${nm} does on its own.") {
            for (ft in com.combo.monkeycompanion.fun5.Fun5Store.Feature.entries.filter { !it.engagement }) SSwitch(ft.title, S.on(this@SettingsActivity, ft), ft.help) { S.set(this@SettingsActivity, ft, it); bump() }
            SNote("Weather uses your coarse location only if you already allowed location for ${nm}, and asks Open-Meteo at most every 3 hours. Cricket scores are fetched only when you ask.")
        }
    }

    @Composable
    private fun PhonePowersCard(@Suppress("UNUSED_PARAMETER") r: Int) {
        SCard("Phone powers", "What ${nm} may do, for every brain. Anything that opens or changes something asks Yes/No first.") {
            SSecondary("${NM}'s skills (errands, senses & daily habits)") { startActivity(Intent(this@SettingsActivity, SkillsActivity::class.java)) }
            SSecondary("What can ${nm} do? (powers & permissions)") { startActivity(Intent(this@SettingsActivity, CapabilitiesActivity::class.java)) }
            for (g in CapGroup.entries.filter { it != CapGroup.SCREEN || com.combo.monkeycompanion.brain.Distribution.screenAgent }) {
                val n = Capabilities.all.count { it.group == g && it.inBuild }
                SSwitch("${g.label} ($n)", s.groupEnabled(g)) { s.setGroupEnabled(g, it); bump() }
            }
            val modes = listOf("auto", "clock", "settai")
            SChoice("Timers & alarms", listOf("Clock app when possible, else ${nm}'s own", "Always the Clock app", "Always ${nm}'s own (rings with ${nm})"),
                modes.indexOf(s.clockMode).coerceAtLeast(0)) { s.clockMode = modes[it]; bump() }
            SSecondary("Recent actions log") { showLog = true }
        }
    }

    companion object {
        private const val REQ_PICK = 31
        private const val REQ_WALLPAPER = 52
    }
}
