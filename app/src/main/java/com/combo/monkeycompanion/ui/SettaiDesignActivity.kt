package com.combo.monkeycompanion.ui

import com.combo.monkeycompanion.visits.FriendChats
import com.combo.monkeycompanion.visits.FriendVisitsActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.combo.monkeycompanion.visits.VisitClient
import com.combo.monkeycompanion.visits.VisitChatPresence
import com.combo.monkeycompanion.visits.VisitPeer
import com.combo.monkeycompanion.visits.FriendVisitBanner
import com.combo.monkeycompanion.visits.activityCount
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Info
import androidx.compose.runtime.saveable.rememberSaveable
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import com.combo.monkeycompanion.overlay.CompanionSize
import com.combo.monkeycompanion.wallpaper.SettaiWallpaperService
import android.widget.Toast
import android.os.Handler
import com.combo.monkeycompanion.fun5.PairActivity
import com.combo.monkeycompanion.smash.SmashActivity
import android.provider.Settings
import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.character.CustomCompanionStore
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
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Notifications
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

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
    private var overlayBusy by mutableStateOf(false)
    private var selectedCharacter by mutableStateOf(CharacterRegistry.current.id)
    private var pendingPermissionAction: String? = null
    private val overlayPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val request = pendingPermissionAction
        pendingPermissionAction = null
        if (request != null && Settings.canDrawOverlays(this)) launchCompanionAction(request)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // v10.70: first launch -> the welcome flow (characters wave hello, name, username, who is this)
        if (savedInstanceState == null && WelcomeActivity.needed(this)) { startActivity(Intent(this, WelcomeActivity::class.java)); finish(); return }
        pendingPermissionAction = savedInstanceState?.getString("pending_companion_action")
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

    /** v10.105: opening the app is a hello: Natya does her tiny bow on screen (the companion ignores it for everyone else). */
    override fun onResume() {
        super.onResume()
        if (MonkeyOverlayService.running) runCatching {
            startService(Intent(this, MonkeyOverlayService::class.java).setAction(MonkeyOverlayService.ACTION_HELLO))
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("pending_companion_action", pendingPermissionAction)
        super.onSaveInstanceState(outState)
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
    /** v10.57: "ChatGPT", "PopPal Cloud", "Offline (Gemma)"… for the Brain card. */
    private fun brainSummary(): String = runCatching {
        when (com.combo.monkeycompanion.ai.ChatHub.brainChoice()) {
            com.combo.monkeycompanion.ai.ChatHub.BrainChoice.CHATGPT -> "ChatGPT"
            com.combo.monkeycompanion.ai.ChatHub.BrainChoice.CLOUD -> "PopPal Cloud"
            com.combo.monkeycompanion.ai.ChatHub.BrainChoice.OWN_KEY -> "Your own API key"
            com.combo.monkeycompanion.ai.ChatHub.BrainChoice.OFFLINE -> "Offline on this phone"
            com.combo.monkeycompanion.ai.ChatHub.BrainChoice.NONE -> if (com.combo.monkeycompanion.brain.Distribution.cloudBrain) "Off: tap to give a brain" else "Built-in replies: tap to add the on-device model"
        }
    }.getOrDefault("Tap to choose")

    private fun openFriendsSection(section: String) {
        startActivity(Intent(this, FriendVisitsActivity::class.java).putExtra(FriendVisitsActivity.EXTRA_SECTION, section))
    }

    private fun launchCompanionAction(request: String) {
        if (overlayBusy || pendingPermissionAction != null) return
        if (!Settings.canDrawOverlays(this)) {
            pendingPermissionAction = request
            overlayPermission.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        overlayBusy = true
        lifecycleScope.launch {
            try {
                val kind = request.substringBefore('/')
                val option = request.substringAfter('/')
                if (kind == "character") {
                    MindHub.setCrew(this@SettaiDesignActivity, option, Population.Mode.of(MindHub.neighbourMode),
                        MindHub.customPartner1Id, MindHub.customPartner2Id)
                    selectedCharacter = CharacterRegistry.current.id
                    VisitClient.queueAvatarSync(this@SettaiDesignActivity)
                }
                val overlay = MonkeyOverlayService.startWhenAttached(this@SettaiDesignActivity)
                if (overlay == null) {
                    toast("The companion couldn’t start. Try again.")
                    return@launch
                }
                when (kind) {
                    "character" -> overlay.syncCompanionWindows()
                    "play" -> play(PlayAction.valueOf(option), overlay)
                    "care" -> overlay.playV5(option)
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: IllegalStateException) {
                toast("The companion couldn’t start. Open PopPal and try again.")
            } catch (_: SecurityException) {
                toast("Allow PopPal to display over other apps first.")
            } finally {
                overlayBusy = false
            }
        }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    private fun v5(cmd: String) = launchCompanionAction("care/$cmd")

    private fun pickPlay(action: PlayAction) {
        if (action.setup) lifecycleScope.launch { play(action, null) }
        else launchCompanionAction("play/${action.name}")
    }

    private suspend fun play(action: PlayAction, overlay: MonkeyOverlayService?) {
        try {
            launchPlay(
                action,
                prepare = {
                    (overlay?.preparePlay(action) == true).also { ready ->
                        if (!ready) toast("The companion is busy. Try again in a moment.")
                    }
                },
                background = { moveTaskToBack(true) },
                openShows = { open(ShowsActivity::class.java) },
                openTwoPhones = { open(PairActivity::class.java) },
                showGames = { checkNotNull(overlay).playV5("games") },
                startSlingshot = { com.combo.monkeycompanion.overlay.SlingGameHub.start(applicationContext)?.let(::toast) },
                startSkit = { checkNotNull(overlay).playSkit() },
                recordClip = { checkNotNull(overlay).playV5("clip") },
                usePower = { checkNotNull(overlay).playPower() },
                screenSmash = {
                    if (com.combo.monkeycompanion.brain.Distribution.screenCapture)
                        Handler(mainLooper).postDelayed({ SmashActivity.launch(applicationContext) }, 450L)
                },
            )
        } finally {
            overlay?.releaseUnusedSkitGuest()
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun DesignApp() {
        var page by rememberSaveable { mutableIntStateOf(firstPage) }
        val sizeShortcut = intent?.action == ACTION_CHARACTER_SIZE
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
        var galleryRevision by remember { mutableIntStateOf(0) }
        val (mine, builtIn) = remember(galleryRevision) {
            CustomCompanionStore.pickable(this@SettaiDesignActivity).filter { it.id != "chittu" }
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
        val overlay by MonkeyOverlayService.attachedOverlay.collectAsState()
        val lifecycleOwner = LocalLifecycleOwner.current
        val lifecycle by lifecycleOwner.lifecycle.currentStateFlow.collectAsState()
        val visits = remember { VisitClient(this) }
        var requestCount by remember { mutableIntStateOf(0) }
        var bellCount by remember { mutableIntStateOf(0) }
        var username by remember { mutableStateOf<String?>(null) }
        var banner by remember(page) { mutableStateOf<VisitPeer?>(null) }
        val bannerTab = page != 0 && page != 2
        DisposableEffect(lifecycle, bannerTab) {
            VisitChatPresence.mainBanner = lifecycle == Lifecycle.State.RESUMED && bannerTab
            onDispose { VisitChatPresence.mainBanner = false }
        }
        LaunchedEffect(lifecycle, page) {
            if (lifecycle != Lifecycle.State.RESUMED || !bannerTab) return@LaunchedEffect
            while (true) {
                if (visits.registered) {
                    try {
                        val snapshot = visits.syncChats()
                        visits.presentInApp(snapshot)?.let { banner = it }
                        if (page == 4) username = snapshot.profile.username
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        if (page == 4) username = visits.cachedChats()?.profile?.username ?: username
                    }
                }
                delay(6_000)
            }
        }
        LaunchedEffect(banner) {
            if (banner != null) {
                delay(5_000)
                banner = null
            }
        }
        LaunchedEffect(lifecycle) {
            if (lifecycle != Lifecycle.State.RESUMED) return@LaunchedEffect
            while (true) {
                try {
                    val requests = if (visits.registered) visits.requests() else emptyList()
                    requestCount = requests.count { it.incoming }
                    if (visits.registered) {
                        visits.notifyRequests(requests)
                        bellCount = activityCount(visits.cachedChats(), requestCount)
                        bellCount += visits.unseenAcceptances(visits.acceptedRequests())
                    } else bellCount = 0
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    // Keep the last count through a transient connection failure.
                }
                delay(20_000)
            }
        }
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    galleryRevision++
                    theme = ThemeSkin.mode(this@SettaiDesignActivity)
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
        MaterialTheme(colorScheme = SettaiDesignTokens.scheme(dark)) {
            val surface = MaterialTheme.colorScheme.surfaceContainerLow
            val ink = MaterialTheme.colorScheme.onSurface
            val muted = MaterialTheme.colorScheme.onSurfaceVariant
            // v10.117 stars: a short celebration when a character unlocks, ending on "Send it to a friend"
            var celebrate by remember { mutableStateOf<Pair<String, String>?>(null) }
            val starRev by com.combo.monkeycompanion.visits.Stars.changed.collectAsState()
            LaunchedEffect(starRev, lifecycle) {
                if (lifecycle == Lifecycle.State.RESUMED) runCatching { com.combo.monkeycompanion.visits.Stars.dailyCheck(this@SettaiDesignActivity) }   // v10.120.4 today's free power
                if (lifecycle == Lifecycle.State.RESUMED && celebrate == null)
                    celebrate = com.combo.monkeycompanion.visits.Stars.takeCelebration(this@SettaiDesignActivity)
            }
            // v10.119: installed from a friend's Share PopPal link: open the Friends page with their username ready, once
            LaunchedEffect(lifecycle) {
                if (lifecycle == Lifecycle.State.RESUMED && com.combo.monkeycompanion.visits.InstallInvite.takeOpen(this@SettaiDesignActivity)) {
                    page = 2; characterDetails = null; detailPanel = null
                }
            }
            celebrate?.let { (characterId, powerId) ->
                com.combo.monkeycompanion.visits.UnlockCelebration(characterId, powerId, close = { celebrate = null }) {
                    celebrate = null
                    page = 3
                    characterDetails = null
                }
            }
            Box(Modifier.fillMaxSize()) {
            Scaffold(topBar = {
                Column {
                    PopPalTopBar(page, requestCount, bellCount, selectedCharacter,
                        back = { page = 0 },
                        friends = { page = 2; characterDetails = null; detailPanel = null },
                        bell = { openFriendsSection("activity") },
                        me = { page = 4; characterDetails = null; detailPanel = null })
                    banner?.let { peer ->
                        FriendVisitBanner(peer) {
                            banner = null
                            startActivity(Intent(this@SettaiDesignActivity, FriendVisitsActivity::class.java)
                                .putExtra(FriendVisitsActivity.EXTRA_PEER, peer.profile.handle))
                        }
                    }
                }
            }, bottomBar = {
                // v10.115: Home, a big Play button in the middle, Characters (guest powers plan, step 1)
                if (characterDetails == null) PopPalNavBar(page) { destination ->
                    if (page != destination) {
                        page = destination
                        partnerPicker = 0
                        managingCrew = false
                        characterDetails = null
                        detailPanel = null
                    }
                }
            }) { padding ->
                if (page == 3) {
                    // v10.115: Play = Powers, Gifts, Actions, Proposals and Games (today's Play list)
                    com.combo.monkeycompanion.visits.PlayHub(Modifier.fillMaxSize().padding(padding).imePadding()) {
                        PlayAction.available(com.combo.monkeycompanion.brain.Distribution.screenCapture).forEach { action ->
                            Card(onClick = { pickPlay(action) }, enabled = !overlayBusy || action.setup,
                                modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    Icon(action.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(action.label, style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    }
                } else if (page == 0 || page == 2) {
                    key(page) {
                        FriendChats(openAi = { open(ChatActivity::class.java) },
                            modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
                            homeStage = page == 0, friendsOnly = page == 2, showRootHeader = false,
                            openFriendsTab = { page = 2 }, openPlayTab = { page = 3 }, changeBrain = { settings("brain") })
                    }
                } else LazyColumn(modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (page == 1) {
                        if (characterDetails == null && !managingCrew) {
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
                            item { DestinationRow("Manage companions") {
                                partnerOne = MindHub.customPartner1Id
                                partnerTwo = MindHub.customPartner2Id
                                managingCrew = true
                            } }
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
                                        val candidates = listOf(null) + CustomCompanionStore.pickable(this@SettaiDesignActivity).filter {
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
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(24.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                        ) {
                                            Column(
                                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                key(selected.id) {
                                                    AndroidView(
                                                        factory = { ctx -> CharacterPreviewView(ctx, selected) },
                                                        modifier = Modifier.fillMaxWidth().height(280.dp),
                                                    )
                                                }
                                                Text(selected.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                                Text(if (selected.id == selectedCharacter) "Main character" else selected.tagline, color = muted)
                                                // v10.119.2 stars: one power open from day one, the others open one by one
                                                val (open, all) = com.combo.monkeycompanion.visits.Stars.openCount(this@SettaiDesignActivity, selected)
                                                val goal = com.combo.monkeycompanion.visits.Stars.nextGoal(this@SettaiDesignActivity, selected)
                                                if (goal != null) Text("$open of $all powers open (" +
                                                    (com.combo.monkeycompanion.visits.Stars.freePower(selected)?.title ?: "its first") +
                                                    " is free). 🔒 " + (com.combo.monkeycompanion.visits.Stars.powersOf(selected)
                                                        .firstNotNullOfOrNull { com.combo.monkeycompanion.visits.Stars.powerLockLine(this@SettaiDesignActivity, selected, it) } ?: "") +
                                                    ". One power also opens free every day.",
                                                    color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall,
                                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                            }
                                        }
                                        when (detailPanel) {
                                            null -> {
                                                val mode = companionButtonMode(overlay != null, selectedCharacter, selected.id)
                                                var size by remember(selected.id) {
                                                    mutableFloatStateOf(CompanionSize.get(this@SettaiDesignActivity, selected.id))
                                                }
                                                if (mode == CompanionButtonMode.ACTIVE) {
                                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween) {
                                                        Text("On your screen now", style = MaterialTheme.typography.titleMedium)
                                                        OutlinedButton(onClick = { MonkeyOverlayService.stop(this@SettaiDesignActivity) },
                                                            enabled = !overlayBusy) { Text("Stop") }
                                                    }
                                                } else Button(onClick = { launchCompanionAction("character/${selected.id}") },
                                                    enabled = !overlayBusy, modifier = Modifier.fillMaxWidth()) {
                                                    Text(when {
                                                        overlayBusy -> "Getting ready…"
                                                        mode == CompanionButtonMode.SWITCH -> "Switch to ${selected.name}"
                                                        else -> "Start with ${selected.name}"
                                                    })
                                                }
                                                Text("Companion size", color = muted)
                                                Slider(value = size, onValueChange = { size = it },
                                                    onValueChangeFinished = { setSize(selected.id, size) }, valueRange = 0.8f..1.6f)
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
                                                DestinationRow("Coffee break") { v5("comfort_coffee") }
                                            }
                                            "powers" -> {
                                                if (com.combo.monkeycompanion.brain.Distribution.aiFeatures) DestinationRow("Skills") { open(SkillsActivity::class.java) }
                                                DestinationRow("Power settings") { settings("superpowers") }
                                                DestinationRow("Use superpower") { pickPlay(PlayAction.POWER) }
                                                // v10.116: the same power cards as Play, with Preview and Send, then the friend picker
                                                com.combo.monkeycompanion.visits.CharacterPowersPanel(selected)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        item {
                            val character = CharacterRegistry.current
                            val name = remember(galleryRevision) { VisitClient(this@SettaiDesignActivity).savedName }
                            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                AndroidView(factory = { CharacterPreviewView(it, character) }, update = { if (it.who.id != character.id) it.who = character }, modifier = Modifier.size(68.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(name ?: "Your profile", style = MaterialTheme.typography.titleLarge)
                                    Text(username?.let { "@$it" } ?: character.name, color = muted)
                                }
                            }
                            if (visits.googleLinked) Text("✓ Linked with Google", color = muted, fontSize = 13.sp)
                            Spacer(Modifier.height(8.dp))
                            // v10.57: the brain, visible on its own card (it was hidden inside Settings); v10.97.20: not in the Play build
                            Card(onClick = { settings("brain") }, modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("🧠", fontSize = 26.sp)
                                    Column(Modifier.weight(1f)) {
                                        Text("Brain", style = MaterialTheme.typography.titleMedium)
                                        Text(remember(galleryRevision) { brainSummary() }, color = muted, fontSize = 13.sp)
                                    }
                                    TextButton(onClick = { settings("brain") }) { Text("Change") }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            com.combo.monkeycompanion.visits.FloatingVisitsQuickCard(visits)
                            Spacer(Modifier.height(8.dp))
                            DestinationRow(if (name == null) "Set display name" else "Profile & privacy",
                                "Name, username, Google, blocked", icon = Icons.Filled.Person) { settings("profile") }
                            DestinationRow("Sign in & welcome", "Google sign-in, name, username, who is this",
                                icon = Icons.Filled.AccountCircle) { open(WelcomeActivity::class.java) }
                            DestinationRow("Friends & visits", "Actions and notifications", icon = Icons.Filled.Favorite) { settings("visits") }
                            DestinationRow("Companion", "Size, voice, sounds, tilt", icon = Icons.Filled.Face) { settings("companion") }
                            DestinationRow("Storage & data", icon = Icons.Filled.List) { settings("storage") }
                            DestinationRow("All settings", icon = Icons.Filled.Settings) { open(SettingsActivity::class.java) }
                            DestinationRow("About", icon = Icons.Filled.Info) { settings("about") }
                        }
                    }
                }
            }
            // v10.120.4 the small "+1 ⭐" popup when stars come in
            com.combo.monkeycompanion.visits.StarEarnPill(Modifier.align(Alignment.TopCenter).padding(top = 76.dp))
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
                                // v10.117 stars: a locked character shows how many stars unlock its powers
                                val goal = com.combo.monkeycompanion.visits.Stars.nextGoal(this@SettaiDesignActivity, character)
                                if (mine || isMain) Text(when {
                                    mine && isMain -> "Mine · Main"
                                    mine -> "Mine"
                                    goal != null -> "Main · 🔒 ${com.combo.monkeycompanion.visits.Stars.openCount(this@SettaiDesignActivity, character).let { "${it.first}/${it.second}" }}"
                                    else -> "Main"
                                }, style = MaterialTheme.typography.labelSmall)
                                else if (goal != null) Text("🔒 $goal★", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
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

/**
 * v10.115 top bar: the title, a back arrow on Friends and Me, and on the right the people + button (friend requests,
 * search, Share PopPal: it replaces the Friends tab), the bell, and your own face (Me moved here from the nav bar).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PopPalTopBar(
    page: Int, requestCount: Int, bellCount: Int, characterId: String,
    back: () -> Unit, friends: () -> Unit, bell: () -> Unit, me: () -> Unit,
) {
    TopAppBar(
        title = { Text(when (page) {
            1 -> "Characters"
            2 -> "Friends"
            3 -> "Play"
            4 -> "Me"
            else -> "PopPal"
        }, fontWeight = if (page == 0) FontWeight.Bold else null) },
        navigationIcon = {
            if (page == 2 || page == 4) IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        },
        actions = {
            if (page != 2) IconButton(onClick = friends) {
                BadgedBox(badge = {
                    if (requestCount > 0) Badge(containerColor = MaterialTheme.colorScheme.error) {
                        Text(requestCount.coerceAtMost(99).toString())
                    }
                }) {
                    Box(Modifier.size(34.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh,
                        androidx.compose.foundation.shape.CircleShape).semantics {
                        contentDescription = if (requestCount == 0) "Friends" else "Friends, $requestCount requests"
                    }, contentAlignment = Alignment.Center) {
                        Text("👥", fontSize = 17.sp)
                        Text("+", Modifier.align(Alignment.BottomEnd).padding(end = 2.dp), fontSize = 13.sp,
                            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            IconButton(onClick = bell) {
                BadgedBox(badge = {
                    if (bellCount > 0) Badge(containerColor = MaterialTheme.colorScheme.error) {
                        Text(if (bellCount > 99) "99+" else bellCount.toString())
                    }
                }) {
                    Icon(Icons.Filled.Notifications, if (bellCount == 0) "Notifications" else "Notifications, $bellCount new")
                }
            }
            if (page != 4) IconButton(onClick = me) {
                val who = CharacterRegistry.byId(characterId) ?: CharacterRegistry.current
                Box(Modifier.size(34.dp).background(MaterialTheme.colorScheme.secondaryContainer, androidx.compose.foundation.shape.CircleShape)
                    .semantics { contentDescription = "Me" }) {
                    AndroidView(factory = { CharacterPreviewView(it, who, animated = false) },
                        update = { if (it.who.id != who.id) it.who = who }, modifier = Modifier.fillMaxSize())
                }
            }
        },
    )
}

/**
 * v10.115 nav bar: Home, a big round Play button raised in the middle, Characters. Page numbers stay as before
 * (0 Home, 3 Play, 1 Characters); Friends (2) and Me (4) open from the top bar.
 */
@Composable
internal fun PopPalNavBar(page: Int, pick: (Int) -> Unit) {
    val bar = MaterialTheme.colorScheme.surfaceContainer
    Box(Modifier.fillMaxWidth().background(bar).windowInsetsPadding(NavigationBarDefaults.windowInsets)) {
        Row(Modifier.fillMaxWidth().height(84.dp), verticalAlignment = Alignment.CenterVertically) {
            NavSide("Home", Icons.Filled.Home, page == 0, Modifier.weight(1f)) { pick(0) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(onClick = { pick(3) }, shape = androidx.compose.foundation.shape.CircleShape,
                    color = MaterialTheme.colorScheme.primary, shadowElevation = 6.dp,
                    border = BorderStroke(3.dp, bar), modifier = Modifier.size(58.dp).semantics { contentDescription = "Play" }) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(34.dp))
                    }
                }
                Text("Play", style = MaterialTheme.typography.labelMedium, fontWeight = if (page == 3) FontWeight.Bold else FontWeight.Medium,
                    color = if (page == 3) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            NavSide("Characters", Icons.Filled.Face, page == 1, Modifier.weight(1f)) { pick(1) }
        }
    }
}

@Composable
private fun NavSide(label: String, icon: ImageVector, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.fillMaxHeight().clickable(onClick = onClick).semantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
            androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).padding(horizontal = 20.dp, vertical = 4.dp)) {
            Icon(icon, contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun DestinationRow(
    title: String, note: String? = null, expanded: Boolean? = null, icon: ImageVector? = null, action: () -> Unit,
) {
    ListItem(
        leadingContent = icon?.let { { Icon(it, contentDescription = null) } },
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
