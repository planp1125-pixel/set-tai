package com.combo.monkeycompanion.ui

import com.combo.monkeycompanion.visits.friendsHome
import com.combo.monkeycompanion.visits.rememberFriendsHome
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Build
import android.app.AlertDialog
import android.app.TimePickerDialog
import com.combo.monkeycompanion.brain.CareTools
import com.combo.monkeycompanion.agent.ToolStore
import com.combo.monkeycompanion.overlay.CompanionSize
import com.combo.monkeycompanion.wallpaper.SettaiWallpaperService
import com.combo.monkeycompanion.wallpaper.SpotsEditorActivity
import com.combo.monkeycompanion.wallpaper.WallpaperPrefs
import android.widget.Toast
import android.os.Handler
import android.os.Looper
import com.combo.monkeycompanion.fun5.PairActivity
import com.combo.monkeycompanion.smash.SmashActivity
import android.provider.Settings
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.ai.ChatHub
import com.combo.monkeycompanion.mind.MindHub
import com.combo.monkeycompanion.world.Population
import com.combo.monkeycompanion.overlay.MonkeyOverlayService
import com.combo.monkeycompanion.theme.ThemeSkin
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Android presentation only. Desktop and shared engines remain independent of Compose.
 * Routes launch existing feature activities until each screen is migrated.
 */
class SettaiDesignActivity : ComponentActivity() {
    companion object {
        /** Home-screen "Bring back" shortcut (moved here from the removed old main screen in v10.38.23). */
        const val ACTION_BRING_BACK = "com.combo.monkeycompanion.BRING_BACK"

        internal var visitHomeVisible = false
            private set
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DesignApp() }
        bringBack(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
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
    private fun wardrobe() = startActivity(Intent(this, WardrobeActivity::class.java).putExtra("character", CharacterRegistry.current.id))
    private fun setSize(size: Float) {
        CompanionSize.set(this, CharacterRegistry.current.id, size)
        if (MonkeyOverlayService.running) {
            MonkeyOverlayService.stop(this)
            Handler(mainLooper).postDelayed({ MonkeyOverlayService.start(this) }, 600L)
        }
    }
    private fun wallpaper() {
        if (MonkeyOverlayService.running) MonkeyOverlayService.stop(this)
        runCatching { startActivity(SettaiWallpaperService.chooserIntent(this)) }
            .onFailure { runCatching { startActivity(Intent(android.app.WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)) } }
    }
    private var bgPickerOpen by mutableStateOf(false)
    /** v10.46: bumped when Home comes back, so the brain card shows the brain chosen on the brain screen. */
    private var homeRev by mutableStateOf(0)
    override fun onResume() {
        super.onResume()
        visitHomeVisible = hasWindowFocus()
        homeRev++
    }

    override fun onPause() {
        visitHomeVisible = false
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        visitHomeVisible = hasFocus && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
    }
    private fun wallpaperBackground() { bgPickerOpen = true }

    @Composable
    private fun WallpaperBackgroundDialog() {
        val colors = intArrayOf(0xFF2E5E4E.toInt(), 0xFF1E2A44.toInt(), 0xFFE9D8B4.toInt(), 0xFF3A2A4A.toInt())
        val names = listOf("Soft jungle", "Deep green", "Night blue", "Warm sand", "Dusk purple", "My own image…")
        androidx.compose.material3.AlertDialog(onDismissRequest = { bgPickerOpen = false },
            title = { Text("Wallpaper background") },
            text = {
                Column {
                    names.forEachIndexed { index, n ->
                        TextButton(onClick = {
                            bgPickerOpen = false
                            when (index) {
                                0 -> WallpaperPrefs.setBackground(this@SettaiDesignActivity, WallpaperPrefs.BG_JUNGLE)
                                in 1..4 -> WallpaperPrefs.setBackground(this@SettaiDesignActivity, WallpaperPrefs.BG_COLOR, color = colors[index - 1])
                                else -> {
                                    @Suppress("DEPRECATION")
                                    startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 52)
                                }
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text(n, modifier = Modifier.fillMaxWidth()) }
                    }
                }
            },
            confirmButton = {}, dismissButton = { TextButton(onClick = { bgPickerOpen = false }) { Text("Cancel") } })
    }
    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data ?: return
        if (requestCode == 52 && resultCode == RESULT_OK) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            WallpaperPrefs.setBackground(this, WallpaperPrefs.BG_IMAGE, image = uri.toString())
        }
    }
    private fun editTool(tool: CareTools.Tool, refresh: () -> Unit) {
        val st = ToolStore.get(this, tool)
        when (tool.kind) {
            CareTools.Kind.INTERVAL -> {
                val opts = listOf(30, 60, 90, 120)
                AlertDialog.Builder(this).setTitle(tool.label).setItems(opts.map { "Every $it min" }.toTypedArray()) { _, i ->
                    ToolStore.put(this, tool, st.copy(value = opts[i], lastFiredMs = System.currentTimeMillis())); refresh()
                }.show()
            }
            CareTools.Kind.DAILY -> TimePickerDialog(this, { _, h, m ->
                ToolStore.put(this, tool, st.copy(value = h * 60 + m)); refresh()
            }, st.value / 60, st.value % 60, false).show()
            else -> Toast.makeText(this, CareTools.describe(tool, st), Toast.LENGTH_SHORT).show()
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
        var page by remember { mutableStateOf(0) }
        var selectedCharacter by remember { mutableStateOf(CharacterRegistry.current.id) }
        var crewMode by remember { mutableStateOf(Population.Mode.of(MindHub.neighbourMode)) }
        var partnerPicker by remember { mutableIntStateOf(0) }
        var partnerOne by remember { mutableStateOf(MindHub.customPartner1Id) }
        var partnerTwo by remember { mutableStateOf(MindHub.customPartner2Id) }
        var theme by remember { mutableStateOf(ThemeSkin.mode(this)) }
        var search by remember { mutableStateOf("") }
        var size by remember(selectedCharacter) { mutableFloatStateOf(CompanionSize.get(this, selectedCharacter)) }
        var toolRefresh by remember { mutableIntStateOf(0) }
        var exploreCategory by remember { mutableStateOf("All") }
        var settingsPanel by remember { mutableStateOf("main") }
        var characterDetails by remember { mutableStateOf<String?>(null) }
        var characterTab by remember { mutableIntStateOf(0) }
        var lastPage by remember { mutableIntStateOf(0) }
        BackHandler(enabled = characterDetails != null || settingsPanel != "main" || partnerPicker != 0 || page != 0) {
            when {
                characterDetails != null -> characterDetails = null
                partnerPicker != 0 -> partnerPicker = 0
                page == 4 && settingsPanel in listOf("appearance", "wallpaper") -> settingsPanel = "display"
                page == 4 && settingsPanel != "main" -> settingsPanel = "main"
                else -> { page = if (page == lastPage) 0 else lastPage; lastPage = 0; settingsPanel = "main" }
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
                    overlayRunning = MonkeyOverlayService.running
                    if (overlayRunning) { launchPending = false; launchMessage = "Companion is active" }
                    toolRefresh++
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
        var welcomeDismissed by remember {
            mutableStateOf(getSharedPreferences("settai_v3", 0).getBoolean("compose_welcome_dismissed", false))
        }
        val dark = when (theme) {
            ThemeSkin.DARK -> true
            ThemeSkin.LIGHT -> false
            else -> ThemeSkin.isDark(this)
        }
        val bg = if (dark) Color(0xFF171719) else Color(0xFFF1F1F1)
        val surface = if (dark) Color(0xFF27272A) else Color.White
        val ink = if (dark) Color(0xFFF3F3F3) else Color(0xFF282828)
        val muted = if (dark) Color(0xFFB0B0B0) else Color(0xFF777777)
        val primary = if (dark) Color(0xFFE05A64) else Color(0xFFB73540)
        LaunchedEffect(launchPending) {
            if (launchPending) {
                kotlinx.coroutines.delay(1800)
                overlayRunning = MonkeyOverlayService.running
                launchPending = false
                launchMessage = if (overlayRunning) "Companion started" else "Could not confirm startup. Check permissions."
            }
        }
        MaterialTheme(colorScheme = if (dark) darkColorScheme(primary = primary, onPrimary = Color(0xFF171719), background = bg, surface = surface, onSurface = ink) else lightColorScheme(primary = primary, onPrimary = Color.White, background = bg, surface = surface, onSurface = ink)) {
            if (bgPickerOpen) WallpaperBackgroundDialog()
            val friends = if (page == 0) rememberFriendsHome(homeRev) else null
            Scaffold(containerColor = bg, bottomBar = {
                NavigationBar(containerColor = surface) {
                    listOf("Home", "Characters", "Create", "Explore", "Settings").forEachIndexed { index, label ->
                        NavigationBarItem(selected = page == index, onClick = { lastPage = page; page = index; partnerPicker = 0; settingsPanel = "main"; characterDetails = null },
                            icon = { Icon(listOf(Icons.Filled.Home, Icons.Filled.Face, Icons.Filled.AddCircle, Icons.Filled.Search, Icons.Filled.Settings)[index], contentDescription = label) },
                            label = { Text(label) })
                    }
                }
            }) { padding ->
                LazyColumn(modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    item {
                        Text(when(page) { 0 -> "Friends"; 1 -> "Characters"; 2 -> "Create something"; 3 -> "Explore Set-Tai"; else -> "Settings" },
                            fontSize = 29.sp, fontWeight = FontWeight.Bold, color = ink)
                        if (page != 0) {
                            Spacer(Modifier.height(4.dp))
                            Text(when(page) { 1 -> "Find your perfect companion"; 2 -> "Stories, looks and characters"; 3 -> "Everything, easy to find"; else -> "Make Set-Tai yours" },
                                color = muted, fontSize = 14.sp)
                        }
                    }
                    when (page) {
                        0 -> {
                            if (friends != null) friendsHome(friends)
                            if (!welcomeDismissed) {
                                item {
                                    Panel(surface) {
                                        Text("Welcome to Set-Tai", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = ink)
                                        Spacer(Modifier.height(6.dp))
                                        Text("Choose a companion, allow it to appear over other apps, then bring it to life.", color = muted)
                                        Spacer(Modifier.height(14.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(onClick = { page = 1 }) { Text("Choose character") }
                                            TextButton(onClick = {
                                                getSharedPreferences("settai_v3", 0).edit().putBoolean("compose_welcome_dismissed", true).apply()
                                                welcomeDismissed = true
                                            }) { Text("Got it") }
                                        }
                                    }
                                }
                            }
                            item {
                                Panel(surface) {
                                    Text(if (overlayRunning) "●  ACTIVE ON YOUR SCREEN" else "✦  READY WHEN YOU ARE", color = primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(18.dp))
                                    Text(CharacterRegistry.byId(selectedCharacter)?.name ?: CharacterRegistry.current.name, color = ink, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                                    Text(if (overlayRunning) "Your companion is active on screen." else "Bring your companion onto the screen.", color = muted)
                                    Spacer(Modifier.height(8.dp))
                                    Text(if (overlayAllowed) "Overlay permission ready" else "Overlay permission needed to start", color = muted, fontSize = 12.sp)
                                    Spacer(Modifier.height(12.dp))
                                    AndroidView(
                                        factory = { ctx -> CharacterPreviewView(ctx, CharacterRegistry.current) },
                                        update = { val target = CharacterRegistry.byId(selectedCharacter) ?: CharacterRegistry.current; if (it.who.id != target.id) it.who = target },
                                        modifier = Modifier.fillMaxWidth().height(190.dp)
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    Text("Companion size", color = muted, fontSize = 13.sp)
                                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                        CompanionSize.CHOICES.forEachIndexed { index, choice ->
                                            SegmentedButton(selected = size == choice.first, onClick = { setSize(choice.first); size = choice.first },
                                                shape = SegmentedButtonDefaults.itemShape(index, 3)) { Text(choice.second) }
                                        }
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Button(onClick = {
                                        if (!overlayRunning && overlayAllowed) {
                                            launchPending = true
                                            launchMessage = "Starting companion…"
                                        }
                                        summon()
                                        overlayAllowed = Settings.canDrawOverlays(this@SettaiDesignActivity)
                                        if (overlayRunning) {
                                            overlayRunning = false
                                            launchMessage = "Companion stopped"
                                        }
                                    }, enabled = !launchPending, modifier = Modifier.fillMaxWidth()) {
                                        if (launchPending) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        else Text(if (overlayRunning) "Stop companion" else if (!overlayAllowed) "Enable overlay permission" else "Start companion")
                                    }
                                    if (launchMessage.isNotBlank()) Text(launchMessage, color = muted, fontSize = 13.sp)
                                    TextButton(onClick = { page = 1 }) { Text("Manage companions") }
                                }
                            }
                            // v10.46: "Give Tutty a brain": a big card that opens the brain screen and says which brain is in use
                            item { BrainCard(CharacterRegistry.byId(selectedCharacter)?.name ?: CharacterRegistry.current.name) { open(BrainActivity::class.java) } }
                            // v10.38.23: one swipeable row of shortcuts (add a tile for each new feature) + a small Care tools card.
                            item { Heading("Quick actions", ink) }
                            item {
                                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    val tiles = listOf<Triple<String, String, () -> Unit>>(
                                        Triple("✿", "Characters") { page = 1 },
                                        Triple("✦", "Show tricks") { v5("onboard") },
                                        Triple("▤", "What you missed") { v5("notif_card") },
                                        Triple("▶", "Make a show") { page = 2 },
                                        Triple("🧠", "Give a brain") { open(BrainActivity::class.java) },
                                        Triple("⚡", "Use a power") { usePowerNow() },
                                        Triple("🎯", "Slingshot game") { slingGame() },
                                    )
                                    items(tiles.size) { k ->
                                        val (sym, label, act) = tiles[k]
                                        Surface(onClick = act, color = surface, shape = RoundedCornerShape(22.dp), modifier = Modifier.size(width = 104.dp, height = 104.dp)) {
                                            Column(Modifier.fillMaxSize().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                                Text(sym, fontSize = 28.sp, color = MaterialTheme.colorScheme.primary)
                                                Spacer(Modifier.height(6.dp))
                                                Text(label, fontSize = 12.sp, color = ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2)
                                            }
                                        }
                                    }
                                }
                            }
                            item {
                                @Suppress("UNUSED_VARIABLE") val currentRevision = toolRefresh
                                val on = CareTools.Tool.entries.filter { ToolStore.get(this@SettaiDesignActivity, it).on }
                                Feature("Care tools", if (on.isEmpty()) "Water, tablet, eye break and more reminders. All off."
                                    else on.joinToString(" · ") { it.icon + " " + it.label } + " · ${on.size} on",
                                    "♥", surface, ink, muted) { startActivity(Intent(this@SettaiDesignActivity, CareToolsActivity::class.java)) }
                            }
                        }
                        1 -> {
                            item {
                                Text("Choose who lives on your screen. Your memories and settings stay with you.", color = muted, fontSize = 14.sp)
                            }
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
                            if (characterDetails != null) {
                                item {
                                    val selected = CharacterRegistry.allWithCustom.firstOrNull { it.id == characterDetails }
                                    if (selected != null) {
                                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            TextButton(onClick = { characterDetails = null }) { Text("‹ All characters") }
                                            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                                                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    AndroidView(factory = { ctx -> CharacterPreviewView(ctx, selected) },
                                                        modifier = Modifier.size(100.dp, 124.dp))
                                                    Spacer(Modifier.width(16.dp))
                                                    Column {
                                                        Text(selected.name, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                                        Text(selected.tagline, fontSize = 12.sp)
                                                        if (selected.id == selectedCharacter) Text(if (overlayRunning) "Main character · on screen" else "Main character", color = MaterialTheme.colorScheme.primary)
                                                    }
                                                }
                                            }
                                            val tabs = listOf("Main", "Behaviour", "Brain & AI", "Diary", "Appearance", "Skills")
                                            ScrollableTabRow(selectedTabIndex = characterTab, edgePadding = 0.dp) {
                                                tabs.forEachIndexed { index, title ->
                                                    Tab(selected = characterTab == index, onClick = { characterTab = index },
                                                        text = { Text(title) })
                                                }
                                            }
                                            when (characterTab) {
                                                0 -> {
                                                    Text("Main character", fontWeight = FontWeight.Bold, fontSize = 19.sp)
                                                    Text("The main character is the one that comes out when you tap Start companion (the leader in Duo / Trio). " +
                                                        "This doesn't start or stop it.", color = muted)
                                                    val isMain = selectedCharacter == selected.id
                                                    Button(onClick = {
                                                        ChatHub.settings.characterId = selected.id
                                                        ChatHub.settings.applyCharacter()
                                                        selectedCharacter = selected.id
                                                        syncActiveCrew()
                                                    }, enabled = !isMain, modifier = Modifier.fillMaxWidth()) { Text(if (isMain) "✓ ${selected.name} is your main character" else "Make ${selected.name} my main character") }
                                                    Text(if (overlayRunning) "Companion is on your screen now." else "Companion is stopped. Start it from Home.", color = muted, fontSize = 12.sp)
                                                }
                                                1 -> {
                                                    Text("Behaviour & personality", fontWeight = FontWeight.Bold, fontSize = 19.sp)
                                                    CharacterBehaviourPanel(characterId = selected.id)
                                                    OutlinedButton(onClick = { characterTab = 3 }, modifier = Modifier.fillMaxWidth()) { Text("View character memories") }
                                                }
                                                2 -> {
                                                    Text("Brain & AI", fontWeight = FontWeight.Bold, fontSize = 19.sp)
                                                    Text("AI provider, model and connection settings are currently shared across companions. Character-specific brain profiles are not yet implemented.", color = muted)
                                                    Button(onClick = { settings("brain") }, modifier = Modifier.fillMaxWidth()) { Text("Open shared Brain & AI settings") }
                                                }
                                                3 -> {
                                                    Text("Diary & memories", fontWeight = FontWeight.Bold, fontSize = 19.sp)
                                                    CharacterMemoryPanel(characterId = selected.id)
                                                    CharacterDiaryTimeline(characterId = selected.id)
                                                    OutlinedButton(onClick = { characterDiary(selected.id) }, modifier = Modifier.fillMaxWidth()) { Text("Add memory / rule in full diary") }
                                                }
                                                4 -> {
                                                    Text("Appearance", fontWeight = FontWeight.Bold, fontSize = 19.sp)
                                                    Text("Choose how this companion looks. Wardrobe options depend on the character.", color = muted)
                                                    Button(onClick = { startActivity(Intent(this@SettaiDesignActivity, WardrobeActivity::class.java).putExtra("character", selected.id)) }, modifier = Modifier.fillMaxWidth()) { Text("Open wardrobe") }
                                                    if (selected.id.startsWith("custom_")) OutlinedButton(onClick = {
                                                        startActivity(Intent(this@SettaiDesignActivity, CompanionStudioActivity::class.java).putExtra("character", selected.id))
                                                    }, modifier = Modifier.fillMaxWidth()) { Text("Edit ${selected.name} in Creator Studio") }
                                                    else Text("${selected.name} is a built-in character: change its look with the wardrobe. Creator Studio is for characters you make yourself.", color = muted, fontSize = 12.sp)
                                                }
                                                5 -> {
                                                    Text("Skills & powers", fontWeight = FontWeight.Bold, fontSize = 19.sp)
                                                    Text("Manage abilities and permissions. Some power settings currently apply to the whole app.", color = muted)
                                                    Button(onClick = { open(SkillsActivity::class.java) }, modifier = Modifier.fillMaxWidth()) { Text("Open skills") }
                                                    OutlinedButton(onClick = { settings("superpowers") }, modifier = Modifier.fillMaxWidth()) { Text("Shared power settings") }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                            item { Heading("Character gallery", ink) }
                            items(CharacterRegistry.allWithCustom.filter { it.id != "chittu" }, key = { it.id }) { character ->
                                Surface(
                                    onClick = {
                                        // Opening details does not activate the character.
                                        characterDetails = character.id
                                        characterTab = 0
                                    },
                                    color = if (selectedCharacter == character.id) MaterialTheme.colorScheme.primaryContainer else surface,
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                                        AndroidView(
                                            factory = { ctx -> CharacterPreviewView(ctx, character) },
                                            update = { if (it.who.id != character.id) it.who = character; it.picked = selectedCharacter == character.id },
                                            modifier = Modifier.size(width = 88.dp, height = 112.dp)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(if (character.id == "billa") "Billa & Chittu" else character.name, fontWeight = FontWeight.Bold, color = ink)
                                            Text(character.tagline, color = muted, fontSize = 12.sp)
                                        }
                                        if (selectedCharacter == character.id) Text("✓", color = MaterialTheme.colorScheme.primary, fontSize = 22.sp)
                                    }
                                }
                            }
                            if (CharacterRegistry.current.wardrobe.isNotEmpty()) {
                                item { Feature("Wardrobe", "Dress your current companion", "✿", surface, ink, muted) { wardrobe() } }
                            }
                            item { Feature("Make your own", "Create a companion in Character Studio", "✦", surface, ink, muted) { page = 2 } }
                            }
                        }
                        2 -> {
                            item { Feature("Character Studio", "Design and customise a companion", "✿", surface, ink, muted) { open(CompanionStudioActivity::class.java) } }
                            item { Feature("Shows", "Create, edit and play your stories", "▶", surface, ink, muted) { open(ShowsActivity::class.java) } }
                        }
                        3 -> {
                            item {
                                OutlinedTextField(
                                    value = search,
                                    onValueChange = { search = it },
                                    label = { Text("Search features") },
                                    placeholder = { Text("Try chat, skills or care") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(18.dp)
                                )
                            }
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                    listOf("All", "Connect", "Play & Shows", "Focus & Care", "Skills & Powers").forEach { category ->
                                        FilterChip(
                                            selected = exploreCategory == category,
                                            onClick = { exploreCategory = category },
                                            label = { Text(category) }
                                        )
                                    }
                                }
                            }
                            val activities = listOf(
                                Triple("Friend Visits", "Connect", "Send your character to a friend over the internet"),
                                Triple("Chat", "Connect", "Talk with your companion"),
                                Triple("Skills", "Skills & Powers", "Discover abilities and actions"),
                                Triple("Diary", "Focus & Care", "Moments and memories"),
                                Triple("Focus / Study Buddy", "Focus & Care", "Focus companion for study"),
                                Triple("Calm Breathing", "Focus & Care", "Breathe with your companion"),
                                Triple("Night Campfire", "Focus & Care", "A calm evening together"),
                                Triple("Screen Hug", "Focus & Care", "Glass knock and comfort hug"),
                                Triple("Cheer-up Sign", "Focus & Care", "A little encouragement"),
                                Triple("Filter Coffee", "Focus & Care", "Coffee with your companion"),
                                Triple("Mini-games", "Play & Shows", "Play together"),
                                Triple("Slingshot Game", "Play & Shows", "Sling your character at a moving friend"),
                                Triple("Screen Smash", "Play & Shows", "Smash the previous screen"),
                                Triple("Record a 5s Clip", "Play & Shows", "Capture a shareable clip"),
                                Triple("Two Phones", "Connect", "Connect companions on Wi-Fi"),
                                Triple("Shows", "Play & Shows", "Create and watch companion stories"),
                                Triple("Start a Skit", "Play & Shows", "Watch an improvised skit"),
                                Triple("Use Superpower", "Skills & Powers", "Trigger your chosen power")
                            ).filter { com.combo.monkeycompanion.brain.Distribution.screenCapture || it.first != "Screen Smash" }   // v10.52: not in the Play build
                            val matching = activities.filter { (title, category, description) ->
                                (exploreCategory == "All" || exploreCategory == category) &&
                                    (search.isBlank() || listOf(title, category, description).any { it.contains(search.trim(), ignoreCase = true) })
                            }
                            if (matching.isEmpty()) {
                                item {
                                    Panel(surface) {
                                        Text("No matching features", fontWeight = FontWeight.SemiBold, color = ink)
                                        Text("Try another keyword or choose All.", color = muted)
                                        TextButton(onClick = { search = ""; exploreCategory = "All" }) { Text("Clear filters") }
                                    }
                                }
                            }
                            items(matching, key = { it.first }) { (title, _, description) ->
                                Feature(title, description, when(title) {
                                    "Chat" -> "◉"
                                    "Skills" -> "✦"
                                    "Diary" -> "▤"
                                    "World & Care" -> "☼"
                                    "Shows" -> "▶"
                                    else -> "☷"
                                }, surface, ink, muted) {
                                    when (title) {
                                        "Friend Visits" -> open(com.combo.monkeycompanion.visits.FriendVisitsActivity::class.java)
                                        "Chat" -> open(ChatActivity::class.java)
                                        "Skills" -> open(SkillsActivity::class.java)
                                        "Shows" -> open(ShowsActivity::class.java)
                                        "Diary" -> characterDiary(selectedCharacter)
                                        "Focus / Study Buddy" -> v5("focus")
                                        "Calm Breathing" -> v5("breathe")
                                        "Night Campfire" -> v5("campfire")
                                        "Screen Hug" -> v5("comfort_hug")
                                        "Cheer-up Sign" -> v5("comfort_sign")
                                        "Filter Coffee" -> v5("comfort_coffee")
                                        "Mini-games" -> v5("games")
                                        "Slingshot Game" -> slingGame()
                                        "Screen Smash" -> screenSmash()
                                        "Record a 5s Clip" -> v5("clip")
                                        "Two Phones" -> open(PairActivity::class.java)
                                        "Start a Skit" -> v5("skit")
                                        "Use Superpower" -> usePowerNow()
                                    }
                                }
                            }
                        }
                        else -> {
                            if (settingsPanel != "main") {
                                item {
                                    TextButton(onClick = { settingsPanel = if (settingsPanel in listOf("appearance", "wallpaper")) "display" else "main" }) { Text("‹ Back") }
                                    Heading(when(settingsPanel) {
                                        "appearance" -> "Appearance"
                                        "display" -> "Display & Overlay"
                                        "about" -> "About Set-Tai"
                                        "brain" -> "Brain & AI"
                                        "touch" -> "Touch & Motion"
                                        "personality" -> "Personality & Behaviour"
                                        "personality-memory" -> "Personality & memory"
                                        "buddy" -> "Buddy & moments"
                                        "habits" -> "Daily habits"
                                        "superpowers" -> "Superpowers"
                                        "phone" -> "Phone powers"
                                        "wallpaper" -> "Wallpaper"
                                        "permissions" -> "Permissions & Battery"
                                        else -> "Settings"
                                    }, ink)
                                }
                            }
                            if (settingsPanel == "main") {
                                item { Heading("App-wide preferences", ink) }
                                item { Text("Character personality, memories and appearance are managed under Characters.", color = muted, fontSize = 13.sp) }
                                item { Feature("AI Engine & Providers", "Shared AI model, cloud connections and offline brain", "✧", surface, ink, muted) { settings("brain") } }
                                item { Feature("Chat & Voice", "Speak replies out loud, word-by-word talking, talking speed", "♪", surface, ink, muted) { settings("chat") } }
                                item { Feature("Buddy & Moments", "When your character pipes up, and phone moments", "☺", surface, ink, muted) { settings("buddy") } }
                                item { Feature("Personality & Memory", "Random quips, how much chat it remembers, clear history", "✎", surface, ink, muted) { settings("personality") } }
                                item { Feature("Habits & Extras", "Shake & tilt, friendship heart, daily hello, goodnight, festivals, weather", "★", surface, ink, muted) { settings("habits") } }
                                item { Feature("Display & Overlay", "App theme, live wallpaper and climbing spots", "◐", surface, ink, muted) { settingsPanel = "display" } }
                                item { Feature("Touch & Physics", "App-wide touch, motion and reaction defaults", "♡", surface, ink, muted) { settings("touch") } }
                                item { Feature("Performance & Battery", "Rest behaviour and battery saver", "◉", surface, ink, muted) { settings("touch") } }
                                item { Feature("Permissions & Privacy", "Overlay, notifications and phone access", "♢", surface, ink, muted) { settingsPanel = "permissions" } }
                                item { Feature("Phone integrations", "Shared phone capabilities and actions", "▤", surface, ink, muted) { settings("phone") } }
                                item { Feature("About Set-Tai", "Version and application information", "ⓘ", surface, ink, muted) { settingsPanel = "about" } }
                            }
                            if (settingsPanel == "display") {
                                item { Feature("App appearance", "Theme and display colours", "◐", surface, ink, muted) { settingsPanel = "appearance" } }
                                item { Feature("Live wallpaper", "Wallpaper and climbing spots", "☼", surface, ink, muted) { settingsPanel = "wallpaper" } }
                            }
                            if (settingsPanel == "about") {
                                item { Panel(surface) {
                                    // v10.54: the real version (it said v10.38.11 for months), the offline brain, and 7 taps for the developer switch
                                    val ctx = this@SettaiDesignActivity
                                    var taps by remember { mutableStateOf(0) }
                                    Text("Set-Tai v${com.combo.monkeycompanion.BuildConfig.VERSION_NAME}", color = ink, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable {
                                            taps++
                                            if (taps == 7) {
                                                val s = com.combo.monkeycompanion.ai.ChatHub.settings
                                                s.devChatGpt = !s.devChatGpt
                                                android.widget.Toast.makeText(ctx, if (s.devChatGpt) "Developer: Sign in with ChatGPT shown" else "Developer: Sign in with ChatGPT hidden", android.widget.Toast.LENGTH_SHORT).show()
                                                taps = 0
                                            }
                                        })
                                    Text("Build ${com.combo.monkeycompanion.BuildConfig.VERSION_CODE} · ${com.combo.monkeycompanion.BuildConfig.FLAVOR}", color = muted, fontSize = 12.sp)
                                    Text("Offline brain: " + (com.combo.monkeycompanion.mind.RustMind.version ?: "not available"), color = muted, fontSize = 12.sp)
                                    // v10.55.7: say plainly whether the ChatGPT sign-in is offered, and offer it right here (no hunting for the brain page)
                                    val hub = com.combo.monkeycompanion.ai.ChatHub
                                    val offered = taps >= 0 && hub.chatGptOffered()
                                    val signedIn = com.combo.monkeycompanion.ai.ChatGptAuth.signedIn
                                    Text("ChatGPT sign-in: " + when {
                                        signedIn -> "signed in"
                                        offered -> "shown"
                                        else -> "hidden (developer switch " + (if (runCatching { hub.settings.devChatGpt }.getOrDefault(false)) "on" else "off") + ")"
                                    }, color = muted, fontSize = 12.sp)
                                    if (offered && !signedIn) androidx.compose.material3.Button(onClick = {
                                        android.widget.Toast.makeText(ctx, "Opening ChatGPT… sign in, tap Allow, then come back.", android.widget.Toast.LENGTH_LONG).show()
                                        com.combo.monkeycompanion.ai.ChatGptAuth.signIn(ctx) { err ->
                                            ctx.runOnUiThread {
                                                if (err == null) hub.chooseBrain(com.combo.monkeycompanion.ai.ChatHub.BrainChoice.CHATGPT)
                                                android.widget.Toast.makeText(ctx, err ?: "Connected to ChatGPT", android.widget.Toast.LENGTH_LONG).show()
                                                taps = 0
                                            }
                                        }
                                    }) { Text("Sign in with ChatGPT") }
                                    Text("Living companions for your screen", color = muted)
                                    Text("Character preferences are under Characters; shared app controls are here.", color = muted, fontSize = 12.sp)
                                } }
                            }
                            if (settingsPanel == "wallpaper") {
                                item { Feature("Set as Live Wallpaper", "Move your companion into the wallpaper", "☼", surface, ink, muted) { wallpaper() } }
                                item { Feature("Edit Climbing Spots", "Where your companion climbs", "✿", surface, ink, muted) { open(SpotsEditorActivity::class.java) } }
                                item { Feature("Wallpaper Background", "Choose colours or your own picture", "◐", surface, ink, muted) { wallpaperBackground() } }
                            }
                            if (settingsPanel == "permissions") {
                                item {
                                    Panel(surface) {
                                        Heading("Display over other apps", ink)
                                        Text(if (Settings.canDrawOverlays(this@SettaiDesignActivity)) "Allowed" else "Permission required to show your companion", color = muted)
                                        Spacer(Modifier.height(12.dp))
                                        OutlinedButton(onClick = {
                                            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:$packageName")))
                                        }) { Text("Manage overlay permission") }
                                    }
                                }
                                item {
                                    Panel(surface) {
                                        Heading("Notifications", ink)
                                        Text("Manage notifications for the running companion.", color = muted)
                                        OutlinedButton(onClick = {
                                            startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
                                        }) { Text("Notification settings") }
                                    }
                                }
                                item {
                                    Panel(surface) {
                                        Heading("Notification summary access", ink)
                                        Text("Allow notification listener access for What You Missed.", color = muted)
                                        OutlinedButton(onClick = { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) { Text("Notification access") }
                                    }
                                }
                                if (Build.VERSION.SDK_INT >= 33) {
                                    item {
                                        Panel(surface) {
                                            Heading("Post notifications", ink)
                                            OutlinedButton(onClick = {
                                                if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                                                    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
                                            }) { Text("Allow notifications") }
                                        }
                                    }
                                }
                                item {
                                    Panel(surface) {
                                        Heading("Keep Set-Tai awake", ink)
                                        OutlinedButton(onClick = {
                                            runCatching { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))) }
                                                .onFailure { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                                        }) { Text("Request battery exemption") }
                                    }
                                }
                                item {
                                    Panel(surface) {
                                        Heading("Battery", ink)
                                        Text("Manage battery restrictions if the companion stops unexpectedly.", color = muted)
                                        OutlinedButton(onClick = {
                                            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$packageName")))
                                        }) { Text("App battery settings") }
                                    }
                                }
                            }
                            if (settingsPanel == "appearance") {
                            item {
                                Panel(surface) {
                                    Heading("Appearance", ink)
                                    Text("App theme", color = muted, fontSize = 13.sp)
                                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                        listOf(ThemeSkin.SYSTEM to "System", ThemeSkin.LIGHT to "Light", ThemeSkin.DARK to "Dark").forEachIndexed { index, choice ->
                                            SegmentedButton(
                                                selected = theme == choice.first,
                                                onClick = { ThemeSkin.setMode(this@SettaiDesignActivity, choice.first); theme = choice.first },
                                                shape = SegmentedButtonDefaults.itemShape(index, 3)
                                            ) { Text(choice.second) }
                                        }
                                    }
                                }
                            }
                            }
                        }
                    }
                }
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

    /** v10.46 the Home card that opens "Give <name> a brain". */
    @Composable
    private fun BrainCard(name: String, action: () -> Unit) {
        val seen = homeRev   // read so the card redraws when Home comes back
        if (seen < 0) return
        val choice = runCatching { com.combo.monkeycompanion.ai.ChatHub.init(this); com.combo.monkeycompanion.ai.ChatHub.brainChoice() }.getOrNull()
        val status = when (choice) {
            com.combo.monkeycompanion.ai.ChatHub.BrainChoice.CHATGPT -> "Thinking with your ChatGPT plan"
            com.combo.monkeycompanion.ai.ChatHub.BrainChoice.CLOUD -> "Thinking with Set-Tai Cloud (free)"
            com.combo.monkeycompanion.ai.ChatHub.BrainChoice.OFFLINE -> "Thinking on this phone"
            com.combo.monkeycompanion.ai.ChatHub.BrainChoice.OWN_KEY -> "Thinking with your own API key"
            else -> "No brain yet: tap to give one"
        }
        Surface(onClick = action, shape = RoundedCornerShape(24.dp), color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFF3A2A86), Color(0xFF7A5CFF)))).padding(20.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("🧠", fontSize = 34.sp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("Give $name a brain", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(2.dp))
                    Text(status, color = Color(0xFFE2DCFF), fontSize = 13.sp)
                }
                Text("›", color = Color.White, fontSize = 28.sp)
            }
        }
    }

    @Composable
    private fun Feature(title: String, subtitle: String, symbol: String, surface: Color, ink: Color, muted: Color, action: () -> Unit) {
        Surface(onClick = action, color = surface, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(symbol, fontSize = 27.sp, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, fontWeight = FontWeight.SemiBold, color = ink)
                    Text(subtitle, fontSize = 12.sp, color = muted)
                }
                Text("›", fontSize = 26.sp, color = muted)
            }
        }
    }
}
