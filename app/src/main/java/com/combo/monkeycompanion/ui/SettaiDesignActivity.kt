package com.combo.monkeycompanion.ui

import com.combo.monkeycompanion.visits.FriendChats
import com.combo.monkeycompanion.visits.VisitClient
import androidx.compose.runtime.saveable.rememberSaveable
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.combo.monkeycompanion.overlay.CompanionSize
import com.combo.monkeycompanion.wallpaper.SettaiWallpaperService
import android.widget.Toast
import android.os.Handler
import android.os.Looper
import com.combo.monkeycompanion.fun5.PairActivity
import com.combo.monkeycompanion.smash.SmashActivity
import android.provider.Settings
import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.character.CustomCompanionStore
import com.combo.monkeycompanion.ai.ChatHub
import com.combo.monkeycompanion.mind.MindHub
import com.combo.monkeycompanion.world.Population
import com.combo.monkeycompanion.overlay.MonkeyOverlayService
import com.combo.monkeycompanion.theme.ThemeSkin
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Android presentation only. Desktop and shared engines remain independent of Compose.
 * Routes launch existing feature activities until each screen is migrated.
 */
class SettaiDesignActivity : ComponentActivity() {
    companion object {
        const val ACTION_CHARACTER_SIZE = "com.combo.monkeycompanion.CHARACTER_SIZE"

        /** Home-screen "Bring back" shortcut (moved here from the removed old main screen in v10.38.23). */
        const val ACTION_BRING_BACK = "com.combo.monkeycompanion.BRING_BACK"
    }
    private var firstPage = 0
    private var openMainDetails by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val navigation = getSharedPreferences("settai_v3", MODE_PRIVATE)
        if (!navigation.getBoolean("first_chat_launch_done", false)) {
            if (!navigation.contains("compose_welcome_dismissed") && VisitClient(this).savedName == null) firstPage = 1
            navigation.edit().putBoolean("first_chat_launch_done", true).apply()
        }
        openMainDetails = intent?.action == ACTION_CHARACTER_SIZE
        if (openMainDetails) firstPage = 1
        setContent { DesignApp() }
        bringBack(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openMainDetails = intent.action == ACTION_CHARACTER_SIZE
        setIntent(intent)
        bringBack(intent)
    }

    /** v10.38.20: the home-screen "Bring back" shortcut opens this new home and calls the companion out. */
    private fun bringBack(i: Intent?) {
        if (i?.action != ACTION_BRING_BACK || MonkeyOverlayService.running) return
        if (com.combo.monkeycompanion.wallpaper.SettaiWallpaperService.isActive(this)) return   // lives in the wallpaper: just open home
        if (Settings.canDrawOverlays(this)) MonkeyOverlayService.start(this)
        else startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:$packageName")))
    }

    private fun open(type: Class<out Activity>) = startActivity(Intent(this, type))
    private fun settings(section: String) = startActivity(Intent(this, SettingsActivity::class.java).putExtra("settai_settings_section", section))
    private fun characterDiary(id: String) = startActivity(Intent(this, DiaryActivity::class.java).putExtra("character", id))
    private fun setSize(character: String, size: Float) {
        if (CompanionSize.get(this, character) == size) return
        CompanionSize.set(this, character, size)
        if (MonkeyOverlayService.running) {
            MonkeyOverlayService.stop(this)
            Handler(mainLooper).postDelayed({ MonkeyOverlayService.start(this) }, 600L)
        }
    }
    private fun syncActiveCrew() { if (MonkeyOverlayService.running) MonkeyOverlayService.syncCrew(this) }
    /** v10.38.24: a Home shortcut that needs the companion starts it first, then does the thing. */
    private fun withCompanion(then: () -> Unit) {
        if (MonkeyOverlayService.running) { then(); return }
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Allow \"Display over other apps\" first", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:$packageName")))
            return
        }
        MonkeyOverlayService.start(this)
        Toast.makeText(this, "Starting your companion…", Toast.LENGTH_SHORT).show()
        Handler(Looper.getMainLooper()).postDelayed({ if (MonkeyOverlayService.running) then() }, 1800L)
    }
    private fun v5(cmd: String) = withCompanion {
        startService(Intent(this, MonkeyOverlayService::class.java)
            .setAction(MonkeyOverlayService.ACTION_V5).putExtra("cmd", cmd))
    }
    private fun usePowerNow() = withCompanion {
        startService(Intent(this, MonkeyOverlayService::class.java).setAction(MonkeyOverlayService.ACTION_POWER))
    }
    /** v10.40: the Slingshot game plays on top of whatever is on screen, with the selected character as the stone. */
    private fun slingGame() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Allow \"Display over other apps\" first", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:$packageName")))
            return
        }
        com.combo.monkeycompanion.overlay.SlingGameHub.start(applicationContext)?.let { Toast.makeText(this, it, Toast.LENGTH_LONG).show() }
    }
    private fun screenSmash() {
        if (!com.combo.monkeycompanion.brain.Distribution.screenCapture) return
        moveTaskToBack(true)
        Handler(Looper.getMainLooper()).postDelayed({ SmashActivity.launch(applicationContext) }, 450L)
    }
    private fun summon() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:$packageName")))
        } else if (MonkeyOverlayService.running) MonkeyOverlayService.stop(this)
        else MonkeyOverlayService.start(this)
    }

    @Composable
    private fun DesignApp() {
        var page by rememberSaveable { mutableIntStateOf(firstPage) }
        val sizeShortcut = intent?.action == ACTION_CHARACTER_SIZE
        var selectedCharacter by remember { mutableStateOf(CharacterRegistry.current.id) }
        var crewMode by remember { mutableStateOf(Population.Mode.of(MindHub.neighbourMode)) }
        var partnerPicker by remember { mutableIntStateOf(0) }
        var partnerOne by remember { mutableStateOf(MindHub.customPartner1Id) }
        var partnerTwo by remember { mutableStateOf(MindHub.customPartner2Id) }
        var theme by remember { mutableStateOf(ThemeSkin.mode(this)) }
        var characterDetails by rememberSaveable {
            mutableStateOf(CharacterRegistry.current.id.takeIf { openMainDetails })
        }
        var detailPanel by rememberSaveable { mutableStateOf<String?>(null) }
        var managingCrew by rememberSaveable { mutableStateOf(false) }
        var funExpanded by rememberSaveable { mutableStateOf(false) }
        var galleryRevision by remember { mutableIntStateOf(0) }
        val (mine, builtIn) = remember(galleryRevision) {
            CharacterRegistry.allWithCustom.filter { it.id != "chittu" }
                .partition { CustomCompanionStore.isSaved(this@SettaiDesignActivity, it.id) }
        }
        LaunchedEffect(openMainDetails) {
            if (openMainDetails) {
                page = 1
                detailPanel = null
                characterDetails = CharacterRegistry.current.id
                openMainDetails = false
            }
        }
        BackHandler(enabled = characterDetails != null || partnerPicker != 0 || managingCrew || page != 0) {
            when {
                detailPanel != null -> detailPanel = null
                characterDetails != null -> if (sizeShortcut) finish() else characterDetails = null
                partnerPicker != 0 -> partnerPicker = 0
                managingCrew -> managingCrew = false
                else -> page = 0
            }
        }
        var overlayRunning by remember { mutableStateOf(MonkeyOverlayService.running) }
        var launchPending by remember { mutableStateOf(false) }
        var launchMessage by remember { mutableStateOf("") }
        var overlayAllowed by remember { mutableStateOf(Settings.canDrawOverlays(this)) }
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    galleryRevision++
                    theme = ThemeSkin.mode(this@SettaiDesignActivity)
                    overlayRunning = MonkeyOverlayService.running
                    if (overlayRunning) { launchPending = false; launchMessage = "Companion is active" }
                    overlayAllowed = Settings.canDrawOverlays(this@SettaiDesignActivity)
                    selectedCharacter = CharacterRegistry.current.id
                    crewMode = Population.Mode.of(MindHub.neighbourMode)
                    partnerOne = MindHub.customPartner1Id
                    partnerTwo = MindHub.customPartner2Id
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
        val dark = when (theme) {
            ThemeSkin.DARK -> true
            ThemeSkin.LIGHT -> false
            else -> ThemeSkin.isDark(this)
        }
        LaunchedEffect(launchPending) {
            if (launchPending) {
                kotlinx.coroutines.delay(1800)
                overlayRunning = MonkeyOverlayService.running
                launchPending = false
                launchMessage = if (overlayRunning) "Companion started" else "Could not confirm startup. Check permissions."
            }
        }
        MaterialTheme(colorScheme = SettaiDesignTokens.scheme(dark)) {
            val surface = MaterialTheme.colorScheme.surfaceContainerLow
            val ink = MaterialTheme.colorScheme.onSurface
            val muted = MaterialTheme.colorScheme.onSurfaceVariant
            Scaffold(bottomBar = {
                if (characterDetails == null) NavigationBar {
                    listOf(
                        0 to ("Chats" to Icons.Filled.Email),
                        1 to ("Characters" to Icons.Filled.Face),
                        4 to ("Me" to Icons.Filled.Person),
                    ).forEach { (destination, tab) ->
                        val (label, icon) = tab
                        NavigationBarItem(selected = page == destination, onClick = {
                            if (page != destination) {
                                page = destination
                                partnerPicker = 0
                                managingCrew = false
                                characterDetails = null
                                detailPanel = null
                            }
                        }, icon = { Icon(icon, contentDescription = null) }, label = { Text(label) })
                    }
                }
            }) { padding ->
                if (page == 0) {
                    FriendChats(openAi = { open(ChatActivity::class.java) },
                        modifier = Modifier.fillMaxSize().padding(padding).imePadding(), homeStage = true)
                } else LazyColumn(modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (page == 1) {
                        if (characterDetails == null && !managingCrew) {
                            item { Text("Characters", style = MaterialTheme.typography.headlineMedium) }
                            item {
                                Card(onClick = {
                                    startActivity(Intent(this@SettaiDesignActivity, CompanionStudioActivity::class.java)
                                        .putExtra(CompanionStudioActivity.EXTRA_CREATE, true))
                                }, modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Icon(Icons.Filled.Add, contentDescription = null)
                                        Text("Create your own", style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                            }
                            if (mine.isNotEmpty()) {
                                item { Heading("My characters", ink) }
                                characterGrid(mine, selectedCharacter, mine = true) { characterDetails = it }
                            }
                            item { Heading("All characters", ink) }
                            characterGrid(builtIn, selectedCharacter, mine = false) { characterDetails = it }
                            item { DestinationRow("Manage companions") { managingCrew = true } }
                            item {
                                DestinationRow("Fun", "Games and shows", expanded = funExpanded) {
                                    funExpanded = !funExpanded
                                }
                            }
                            if (funExpanded) item {
                                Column {
                                    DestinationRow("Mini-games") { v5("games") }
                                    DestinationRow("Slingshot game") { slingGame() }
                                    if (com.combo.monkeycompanion.brain.Distribution.screenCapture)
                                        DestinationRow("Screen Smash") { screenSmash() }
                                    DestinationRow("Shows") { open(ShowsActivity::class.java) }
                                    DestinationRow("Start a skit") { v5("skit") }
                                    DestinationRow("Record a 5-second clip") { v5("clip") }
                                    DestinationRow("Two Phones", "Connect over Wi-Fi") { open(PairActivity::class.java) }
                                }
                            }
                        }
                        if (managingCrew) {
                            item { TextButton(onClick = { managingCrew = false; partnerPicker = 0 }) { Text("Back to Characters") } }
                            item {
                                Panel(surface) {
                                    Heading("Companions on screen", ink)
                                    Text("Select the number of active companions", color = muted)
                                    Spacer(Modifier.height(10.dp))
                                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                        Population.Mode.entries.forEachIndexed { index, mode ->
                                            SegmentedButton(
                                                selected = crewMode == mode,
                                                onClick = {
                                                    MindHub.setNeighbourMode(this@SettaiDesignActivity, mode)
                                                    syncActiveCrew()
                                                    crewMode = mode
                                                },
                                                shape = SegmentedButtonDefaults.itemShape(index, Population.Mode.entries.size)
                                            ) {
                                                Text(when (mode) {
                                                    Population.Mode.SOLO -> "Solo"
                                                    Population.Mode.DUO -> "Duo"
                                                    Population.Mode.TRIO -> "Trio"
                                                })
                                            }
                                        }
                                    }
                                    Text("Lead: " + CharacterRegistry.current.name, color = ink)
                                    if (crewMode != Population.Mode.SOLO) {
                                        Text("Choose each partner below. Auto selects from your saved characters.", color = muted, fontSize = 12.sp)
                                        OutlinedButton(onClick = { partnerPicker = 1 }, modifier = Modifier.fillMaxWidth()) {
                                            Text("Partner 1: " + (CharacterRegistry.byId(partnerOne)?.name ?: "Auto"))
                                        }
                                        if (crewMode == Population.Mode.TRIO) {
                                            OutlinedButton(onClick = { partnerPicker = 2 }, modifier = Modifier.fillMaxWidth()) {
                                                Text("Partner 2: " + (CharacterRegistry.byId(partnerTwo)?.name ?: "Auto"))
                                            }
                                        }
                                    }
                                }
                            }
                            if (partnerPicker != 0) {
                                item {
                                    Panel(surface) {
                                        Heading("Choose partner " + partnerPicker, ink)
                                        TextButton(onClick = { partnerPicker = 0 }) { Text("Cancel") }
                                        val candidates = listOf(null) + CharacterRegistry.allWithCustom.filter {
                                            it.id != selectedCharacter && (partnerPicker != 2 || it.id != partnerOne)
                                        }
                                        candidates.forEach { candidate ->
                                            TextButton(onClick = {
                                                val chosen = candidate?.id
                                                val p1 = if (partnerPicker == 1) chosen else partnerOne
                                                val p2 = (if (partnerPicker == 2) chosen else partnerTwo)?.takeIf { it != p1 }
                                                MindHub.setCrew(this@SettaiDesignActivity, selectedCharacter, crewMode, p1, p2)
                                                partnerOne = p1
                                                partnerTwo = p2
                                                syncActiveCrew()
                                                partnerPicker = 0
                                            }, modifier = Modifier.fillMaxWidth()) {
                                                Text(candidate?.name ?: "Auto", color = ink)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (characterDetails != null) {
                            item {
                                val selected = CharacterRegistry.allWithCustom.firstOrNull { it.id == characterDetails }
                                if (selected != null) {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        val backLabel = when {
                                            detailPanel != null -> selected.name
                                            sizeShortcut -> "Settings"
                                            else -> "Characters"
                                        }
                                        IconButton(onClick = {
                                            when {
                                                detailPanel != null -> detailPanel = null
                                                sizeShortcut -> finish()
                                                else -> characterDetails = null
                                            }
                                        }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to $backLabel") }
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                            key(selected.id) {
                                                AndroidView(factory = { ctx -> CharacterPreviewView(ctx, selected) },
                                                    modifier = Modifier.size(88.dp, 96.dp))
                                            }
                                            Column(Modifier.weight(1f)) {
                                                Text(selected.name, style = MaterialTheme.typography.headlineMedium)
                                                Text(if (selected.id == selectedCharacter) "Main character" else selected.tagline, color = muted)
                                            }
                                        }
                                        when (detailPanel) {
                                            null -> {
                                                val isMain = selectedCharacter == selected.id
                                                var size by remember(selected.id) {
                                                    mutableFloatStateOf(CompanionSize.get(this@SettaiDesignActivity, selected.id))
                                                }
                                                if (!isMain) OutlinedButton(onClick = {
                                                    ChatHub.settings.characterId = selected.id
                                                    ChatHub.settings.applyCharacter()
                                                    selectedCharacter = selected.id
                                                    syncActiveCrew()
                                                }, modifier = Modifier.fillMaxWidth()) {
                                                    Text("Make my main character")
                                                }
                                                Text("Companion size", color = muted)
                                                Slider(value = size, onValueChange = { size = it },
                                                    onValueChangeFinished = { setSize(selected.id, size) }, valueRange = 0.8f..1.6f)
                                                Button(onClick = {
                                                    if (!overlayRunning && overlayAllowed) {
                                                        launchPending = true
                                                        launchMessage = ""
                                                    }
                                                    summon()
                                                    if (overlayRunning) { overlayRunning = false; launchMessage = "" }
                                                }, enabled = isMain && !launchPending, modifier = Modifier.fillMaxWidth()) {
                                                    Text(if (overlayRunning) "Stop companion" else if (launchPending) "Starting…" else "Start companion")
                                                }
                                                if (isMain && !overlayAllowed) Text("Android will ask you to allow the companion over other apps.", color = muted)
                                                if (launchMessage.isNotBlank()) Text(launchMessage, color = muted, fontSize = 13.sp)
                                                DestinationRow("Outfits") {
                                                    startActivity(Intent(this@SettaiDesignActivity, WardrobeActivity::class.java)
                                                        .putExtra("character", selected.id))
                                                }
                                                if (selected.id.startsWith("custom_")) DestinationRow("Edit in Studio") {
                                                    startActivity(Intent(this@SettaiDesignActivity, CompanionStudioActivity::class.java)
                                                        .putExtra("character", selected.id))
                                                }
                                                DestinationRow("Powers") { detailPanel = "powers" }
                                                DestinationRow("Care") { detailPanel = "care" }
                                                DestinationRow("Behaviour") { detailPanel = "behaviour" }
                                                DestinationRow("Diary") { detailPanel = "diary" }
                                            }
                                            "behaviour" -> CharacterBehaviourPanel(characterId = selected.id)
                                            "diary" -> {
                                                CharacterMemoryPanel(characterId = selected.id)
                                                CharacterDiaryTimeline(characterId = selected.id)
                                                DestinationRow("Open diary") { characterDiary(selected.id) }
                                            }
                                            "care" -> {
                                                DestinationRow("Care tools") { open(CareToolsActivity::class.java) }
                                                DestinationRow("Daily routines") { open(RoutinesActivity::class.java) }
                                                DestinationRow("Focus and study") { v5("focus") }
                                                DestinationRow("Calm breathing") { v5("breathe") }
                                                DestinationRow("Night campfire") { v5("campfire") }
                                                DestinationRow("Screen hug") { v5("comfort_hug") }
                                                DestinationRow("Cheer-up sign") { v5("comfort_sign") }
                                                DestinationRow("Filter coffee") { v5("comfort_coffee") }
                                            }
                                            "powers" -> {
                                                DestinationRow("Skills") { open(SkillsActivity::class.java) }
                                                DestinationRow("Power settings") { settings("superpowers") }
                                                DestinationRow("Use superpower") { usePowerNow() }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        item { Text("Me", style = MaterialTheme.typography.headlineMedium) }
                        item {
                            val character = CharacterRegistry.current
                            val name = remember(galleryRevision) { VisitClient(this@SettaiDesignActivity).savedName }
                            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                AndroidView(factory = { CharacterPreviewView(it, character) }, update = { if (it.who.id != character.id) it.who = character }, modifier = Modifier.size(68.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(name ?: "Your profile", style = MaterialTheme.typography.titleLarge)
                                    Text(character.name, color = muted)
                                }
                            }
                            DestinationRow(if (name == null) "Set display name" else "Edit profile") { settings("profile") }
                            DestinationRow("Settings") { open(SettingsActivity::class.java) }
                            DestinationRow("About") { settings("about") }
                        }
                    }
                }
            }
        }
    }

    private fun LazyListScope.characterGrid(
        characters: List<Character>, main: String, mine: Boolean, select: (String) -> Unit,
    ) {
        items(characters.chunked(2), key = { it.first().id }) { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (character in row) {
                    val isMain = character.id == main
                    Card(onClick = { select(character.id) }, modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = if (isMain)
                            MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow)) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            AndroidView(factory = { CharacterPreviewView(it, character, animated = false) },
                                update = { it.who = character }, modifier = Modifier.size(82.dp))
                            Text(if (character.id == "billa") "Billa & Chittu" else character.name,
                                style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Box(Modifier.heightIn(min = 18.dp)) {
                                if (mine || isMain) Text(when {
                                    mine && isMain -> "Mine · Main"
                                    mine -> "Mine"
                                    else -> "Main"
                                }, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }

    @Composable
    private fun Panel(color: Color, content: @Composable ColumnScope.() -> Unit) {
        Column(modifier = Modifier.fillMaxWidth().background(color, RoundedCornerShape(24.dp)).padding(20.dp), content = content)
    }

    @Composable
    private fun Heading(value: String, color: Color) {
        Text(value, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = color)
    }

}

@Composable
internal fun DestinationRow(title: String, note: String? = null, expanded: Boolean? = null, action: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = note?.let { { Text(it) } },
        trailingContent = {
            Icon(when (expanded) {
                true -> Icons.Filled.KeyboardArrowUp
                false -> Icons.Filled.KeyboardArrowDown
                null -> Icons.AutoMirrored.Filled.KeyboardArrowRight
            }, contentDescription = null)
        },
        modifier = Modifier.clickable(onClick = action),
    )
}
