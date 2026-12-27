package com.combo.monkeycompanion.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import com.combo.monkeycompanion.ui.ChatPanelView
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.combo.monkeycompanion.powers.LaunchGate
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.doOnAttach
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.mind.MindHub
import com.combo.monkeycompanion.ui.PlayAction
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.core.view.WindowInsetsCompat
import com.combo.monkeycompanion.R
import com.combo.monkeycompanion.visits.FloatingChatPanel
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.widget.FrameLayout
import android.widget.TextView

/**
 * Foreground service that keeps the monkey alive on top of other apps in a small
 * TYPE_APPLICATION_OVERLAY window (only monkey-sized, not focusable), so the rest
 * of the phone stays fully usable.
 */
class MonkeyOverlayService : Service(), OverlayHost {

    private lateinit var wm: WindowManager
    private lateinit var uiContext: Context
    private var smashPlaying = false
    private var friendVisits: com.combo.monkeycompanion.visits.VisitOverlay? = null
    private var screenW = 1080
    private var screenH = 2400
    private var view: MonkeyView? = null
    /** Window root: the monkey view plus the in-bubble reply text box on top of it. */
    private var root: OverlayRoot? = null
    private var params: WindowManager.LayoutParams? = null

    private inner class SecondarySlot(val charId: String, val slotIndex: Int) : OverlayHost {
        var slotView: MonkeyView? = null
        var slotRoot: OverlayRoot? = null
        var slotParams: WindowManager.LayoutParams? = null
        private var slotFxView: FxView? = null
        private var slotBubbleRoot: OverlayRoot? = null
        private var slotBubbleView: BubbleView? = null
        private var slotBubbleParams: WindowManager.LayoutParams? = null

        override fun screenWidth(): Int = screenW
        override fun screenHeight(): Int = screenH
        override fun topInset(): Int = insetTop
        override fun bottomInset(): Int = insetBottom
        override fun openChat() = this@MonkeyOverlayService.openChat()
        override fun openFriendChats() = this@MonkeyOverlayService.openFriendChats(null)
        override fun isFullscreenOrGame(): Boolean = this@MonkeyOverlayService.isFullscreenOrGame()
        override fun placeWindow(x: Int, y: Int, w: Int, h: Int) {
            val lp = slotParams ?: return
            val r = slotRoot ?: return
            if (lp.x == x && lp.y == y && lp.width == w && lp.height == h) return
            lp.x = x; lp.y = y; lp.width = w; lp.height = h
            if (r.isAttachedToWindow) runCatching { wm.updateViewLayout(r, lp) }
        }
        override fun showFx(draw: ((android.graphics.Canvas) -> Unit)?): Boolean {
            if (draw == null) {
                slotFxView?.let { v -> v.drawer = null; runCatching { if (v.isAttachedToWindow) wm.removeView(v) } }
                slotFxView = null
                return false
            }
            slotFxView?.let { it.drawer = draw; return true }
            if (!Settings.canDrawOverlays(this@MonkeyOverlayService)) return false
            val v = FxView(uiContext).apply { drawer = draw }
            val lp = newFxLayoutParams("SettaiFx_$charId")
            return runCatching { wm.addView(v, lp); slotFxView = v; true }.getOrDefault(false)
        }
        override fun invalidateFx() { slotFxView?.invalidate() }
        override fun placeBubbleWindow(
            x: Int, y: Int, w: Int, h: Int,
            focusable: Boolean,
            draw: ((android.graphics.Canvas) -> Unit)?,
            onTouch: ((android.view.MotionEvent) -> Boolean)?,
        ): Boolean {
            if (draw == null || w <= 0 || h <= 0) {
                removeBubble()
                return false
            }
            if (!Settings.canDrawOverlays(this@MonkeyOverlayService)) return false
            val existingRoot = slotBubbleRoot
            val existingView = slotBubbleView
            val existingLp = slotBubbleParams
            if (existingRoot != null && existingView != null && existingLp != null) {
                existingView.drawer = draw
                existingView.touchHandler = onTouch
                val newFlags = bubbleFlags(focusable)
                if (existingLp.x != x || existingLp.y != y || existingLp.width != w || existingLp.height != h || existingLp.flags != newFlags) {
                    existingLp.x = x; existingLp.y = y; existingLp.width = w; existingLp.height = h; existingLp.flags = newFlags
                    if (existingRoot.isAttachedToWindow) runCatching { wm.updateViewLayout(existingRoot, existingLp) }
                }
                existingView.invalidate()
                return true
            }
            val bv = BubbleView(uiContext).apply { drawer = draw; touchHandler = onTouch }
            val br = OverlayRoot(uiContext) { slotView?.onOutsideOrBack() == true }.apply {
                keepScreenOn = false
                addView(bv, android.widget.FrameLayout.LayoutParams(-1, -1))
            }
            val blp = newBubbleLayoutParams(x, y, w, h, focusable, "SettaiBubble_$charId")
            return runCatching {
                wm.addView(br, blp)
                slotBubbleRoot = br; slotBubbleView = bv; slotBubbleParams = blp
                true
            }.getOrDefault(false)
        }
        override fun invalidateBubbleWindow() { slotBubbleView?.invalidate() }
        private val spots by lazy { TouchSpots(wm, uiContext) }
        override fun setRestingSpots(spots: List<android.graphics.Rect>?, onTouch: ((android.view.MotionEvent) -> Boolean)?): Boolean =
            this@MonkeyOverlayService.applySpots(this.spots, slotRoot, slotParams, spots, onTouch)
        override fun restingSpotGesture(): Boolean = spots.gestureLive
        fun removeAuxWindows() {
            spots.removeAll()
            showFx(null)
            removeBubble()
        }
        fun removeBubble() {
            slotBubbleView?.let { it.drawer = null; it.touchHandler = null }
            slotBubbleRoot?.let { r -> runCatching { if (r.isAttachedToWindow) wm.removeView(r) } }
            slotBubbleRoot = null; slotBubbleView = null; slotBubbleParams = null
        }
    }

    private val secondarySlots = ArrayList<SecondarySlot>()
    /** Path A IME detector: 1px transparent non-touchable probe window with FLAG_ALT_FOCUSABLE_IM + ADJUST_RESIZE. */
    private var imeProbe: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_QUIT, false).apply()
        running = true
        com.combo.monkeycompanion.agent.RoutineEvents.start(this)   // v4: event routines while Settai is on screen
        // Overlays should use a window context (API 30+) so WindowManager & metrics are "visual".
        uiContext = if (Build.VERSION.SDK_INT >= 30) {
            val dm = getSystemService(DisplayManager::class.java)
            createDisplayContext(dm.getDisplay(Display.DEFAULT_DISPLAY))
                .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        } else this
        wm = uiContext.getSystemService(WindowManager::class.java)
        refreshScreenSize()
        createChannel()
        ServiceCompat.startForeground(
            this, NOTIF_ID, buildNotification(),
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        )
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        com.combo.monkeycompanion.visits.FriendVisitService.stop(this)
        // v10.31: while the mic listens, the service is also a microphone foreground service (Android 11+ only lets a
        // visible-overlay app use the mic "while in use" this way); back to special-use when the listen ends.
        com.combo.monkeycompanion.agent.Voice.listenHook = { on -> micForeground(on) }
        // v10.31: the notification (status bar + always-on display) icon follows the chosen character.
        com.combo.monkeycompanion.character.CharacterRegistry.onSelect = { android.os.Handler(mainLooper).post { sleepyNotification(false) } }
        addOverlay()
        friendVisits = com.combo.monkeycompanion.visits.VisitOverlay(uiContext, wm,
            inGame = { smashPlaying || SlingGameHub.running || view?.isPlayingOverlayGame() == true ||
                secondarySlots.any { it.slotView?.isPlayingOverlayGame() == true } },
            isFullscreen = ::visitFullscreen,
            depart = { view?.startFriendTrip() == true },
            returnHome = { view?.finishFriendTrip() },
            openChat = { openFriendChats(it) },
            openSafety = { openFriendChats(it, safety = true) },
            unreadChanged = ::updateChatBadge,
            popupOpen = { floatingChats != null })
        // v10.38.25: every setting applies the moment you change it (no Save, no restart)
        getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE).registerOnSharedPreferenceChangeListener(settingsListener)
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, screenReceiver, f, ContextCompat.RECEIVER_NOT_EXPORTED)
        screenReceiverOn = true
        com.combo.monkeycompanion.agent.Proactive.start(this)   // v4.2 proactive buddy (event-driven)
        view?.doOnAttach { activeOverlay.value = this }
    }

    private var screenReceiverOn = false
    /** v10.106 a Stop is already playing the exit. */
    private var stopping = false
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_SCREEN_OFF -> { friendVisits?.screenOff(); closeFriendChats(); closeChat(); view?.goToSleep(); secondarySlots.forEach { it.slotView?.goToSleep() }; LaunchGate.overlayVisible = false; sleepyNotification(true) }
                Intent.ACTION_SCREEN_ON -> { view?.onScreenOn(); secondarySlots.forEach { it.slotView?.onScreenOn() } }
                Intent.ACTION_USER_PRESENT -> { com.combo.monkeycompanion.agent.NotifPromptGate.unlocked(); view?.onUserPresent(); secondarySlots.forEach { it.slotView?.onUserPresent() }; LaunchGate.overlayVisible = true; sleepyNotification(false); friendVisits?.wakeNow() }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                // v10.106: the character plays its signature exit first when it's on screen (else it closes at once, as before)
                if (stopping) return START_NOT_STICKY
                stopping = true
                if (view?.stopWithExit { stopSelf() } != true) stopSelf()
                return START_NOT_STICKY
            }
            ACTION_DANCE -> { view?.controller?.dance(); secondarySlots.forEach { it.slotView?.controller?.dance() } }
            ACTION_HELLO -> { view?.helloBow(); secondarySlots.forEach { it.slotView?.helloBow() } }
            ACTION_POWER -> playPower()
            ACTION_CHAT -> openChat()
            ACTION_SYNC_CREW -> syncCompanionWindows()
            ACTION_SMASH_HIDE -> setSmashHidden(true)
            ACTION_SMASH_SHOW -> setSmashHidden(false)
            ACTION_FRIEND_TRIP -> intent.getLongExtra(EXTRA_VISIT_ID, 0).takeIf { it > 0 }?.let { friendVisits?.noteOutgoing(it) }
            ACTION_V5 -> {
                syncCompanionWindows()
                intent.getStringExtra("cmd")?.let { view?.v5Command(it) }
            }
        }
        return START_STICKY
    }

    private fun addOverlay() {
        val v = MonkeyView(uiContext, this)
        val r = OverlayRoot(uiContext) { v.onOutsideOrBack() }
        r.addView(v, android.widget.FrameLayout.LayoutParams(-1, -1))
        // Never hold the screen on from the overlay (normal screen timeout must work in every mode).
        r.keepScreenOn = false; v.keepScreenOn = false
        val edit = ReplyEditText(uiContext) { v.onOutsideOrBack() }.apply {
            background = null
            setTextColor(android.graphics.Color.rgb(0x3A, 0x22, 0x10))
            setHintTextColor(android.graphics.Color.rgb(0xA8, 0x84, 0x60))
            isSingleLine = true
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEND or android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
        }
        bubbleEdit = edit
        v.attachReplyField(edit)
        // v10.56: the friends chat icon is drawn by MonkeyView on the character (no separate view / X / badge)
        val lp = WindowManager.LayoutParams(
            v.boxW, v.boxH,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = "MonkeyCompanion"
            if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = 0
            @Suppress("DEPRECATION")
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
        }
        params = lp
        view = v
        root = r
        wm.addView(r, lp)
        attachImeProbe()
        LaunchGate.overlayVisible = true
        syncCompanionWindows()
        v.postDelayed({ if (!requestedPlay) v.controller.greet() }, 600)
    }

    /**
     * v9.3: Synchronizes live independent overlay companion windows with Solo (1), Duo (2), or Trio (3) mode!
     * - SOLO: 1 MonkeyView window on screen
     * - DUO:  2 independent MonkeyView windows on screen (e.g. Billa + Chittu chasing around all 4 screen edges!)
     * - TRIO: 3 independent MonkeyView windows on screen!
     */
    /** Kept as a field: SharedPreferences holds listeners weakly. */
    private val settingsListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        settingsHandler.removeCallbacks(applySettingsRun)
        if (key == "character" || key?.startsWith("wear_") == true) characterChanged = true
        settingsHandler.postDelayed(applySettingsRun, 150L)   // a burst of changes = one refresh
    }
    private val settingsHandler = android.os.Handler(android.os.Looper.getMainLooper())
    @Volatile private var characterChanged = false
    private val applySettingsRun = Runnable {
        if (!running) return@Runnable
        if (characterChanged) {
            characterChanged = false
            runCatching { com.combo.monkeycompanion.ai.ChatHub.settings.applyCharacter() }
            runCatching { syncCompanionWindows() }
        }
        view?.applySettingsNow()
        secondarySlots.forEach { it.slotView?.applySettingsNow() }
    }

    private var requestedPlay = false
    private var skitGuest: String? = null
    private var guestPerforming = false

    /** A user-launched activity waits for the real windows to attach and come out of their entrance. */
    internal suspend fun preparePlay(action: PlayAction): Boolean {
        val lead = view ?: return false
        requestedPlay = true
        lead.startManualPlay()
        var prepared = false
        try {
            if (action == PlayAction.SKIT && MindHub.activeCreatures().size == 1 && MindHub.skitRun == null) {
                skitGuest = if (CharacterRegistry.current.id == "monkey") "devil" else "monkey"
                syncCompanionWindows()
            }
            prepared = withTimeoutOrNull(6_000L) {
                while (activeOverlay.value == this@MonkeyOverlayService) {
                    val cast = if (action == PlayAction.SKIT) skitCastViews() else listOf(lead)
                    cast.forEach { if (!it.playReady) it.wakeForPlay() }
                    if ((action != PlayAction.SKIT || cast.size >= 2) && cast.all { it.playReady })
                        return@withTimeoutOrNull true
                    delay(50)
                }
                false
            } == true
            return prepared
        } finally {
            if (!prepared) releaseUnusedSkitGuest()
        }
    }

    private fun skitCastViews(): List<MonkeyView> = listOfNotNull(view) + secondarySlots.mapNotNull { it.slotView }

    internal fun playV5(command: String) {
        view?.v5Command(command)
    }

    internal fun playPower() {
        view?.usePower(explicit = true)
        secondarySlots.forEach { it.slotView?.usePower(explicit = true) }
    }

    internal fun playSkit() {
        val castIds = listOf(CharacterRegistry.current.id) + secondarySlots.map { it.charId }
        val reason = MindHub.trySkit(force = true, onScreenCast = castIds)
        guestPerforming = reason == null && skitGuest != null && MindHub.skitRun != null
        if (reason != null) view?.sayInfo("No skit right now: $reason", 3200L)
        releaseUnusedSkitGuest()
    }

    internal fun releaseUnusedSkitGuest() {
        if (skitGuest == null || guestPerforming) return
        skitGuest = null
        if (activeOverlay.value === this) syncCompanionWindows()
    }

    override fun onFrame() {
        if (!guestPerforming || MindHub.skitRun != null) return
        guestPerforming = false
        settingsHandler.post { releaseUnusedSkitGuest() }
    }

    fun syncCompanionWindows() {
        val primary = view ?: return
        com.combo.monkeycompanion.mind.MindHub.init(this)
        val desiredIds = com.combo.monkeycompanion.mind.MindHub.activeCreatures()
        val extraIds = (desiredIds + listOfNotNull(skitGuest)).distinct().drop(1)

        // Remove any secondary slots that are no longer in extraIds
        val toRemove = secondarySlots.filter { it.charId !in extraIds }
        for (slot in toRemove) {
            slot.removeAuxWindows()
            slot.slotRoot?.let { if (it.isAttachedToWindow) runCatching { wm.removeView(it) } }
            secondarySlots.remove(slot)
        }

        primary.updateMainCharacter()
        // Add any missing secondary slots
        for ((idx, cid) in extraIds.withIndex()) {
            if (secondarySlots.none { it.charId == cid }) {
                val slot = SecondarySlot(cid, idx + 1)
                val sv = MonkeyView(uiContext, slot).apply {
                    forcedCharacterId = cid
                    skitGuestOnly = cid == skitGuest
                    keepScreenOn = false
                }
                val sr = OverlayRoot(uiContext) { sv.onOutsideOrBack() }.apply {
                    keepScreenOn = false
                    addView(sv, android.widget.FrameLayout.LayoutParams(-1, -1))
                }
                val slp = WindowManager.LayoutParams(
                    sv.boxW, sv.boxH,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    title = "SettaiPartner_${cid}"
                    if (Build.VERSION.SDK_INT >= 28) {
                        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                    if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = 0
                }
                slot.slotView = sv
                slot.slotRoot = sr
                slot.slotParams = slp
                runCatching {
                    wm.addView(sr, slp)
                    secondarySlots.add(slot)
                    // Start partner #1 at left/right wall or opposite side so Duo/Trio spread out across the screen!
                    sv.post {
                        if (cid == "chittu" || cid == "billa") {
                            sv.debugSurf(if (idx % 2 == 0) "WALL_L" else "WALL_R", frac = 0.55f)
                            sv.controller.walkTo(sv.boxH * 1.5f, 1.2f)
                        } else {
                            sv.debugSurf("FLOOR", frac = if (idx == 0) 0.22f else 0.78f)
                        }
                    }
                }
            }
        }

        val allViews = listOf(primary) + secondarySlots.mapNotNull { it.slotView }
        for (v in allViews) {
            v.partnerViews = allViews.filter { it !== v }
        }
    }

    /** v10.5 Screen Smash: the characters step aside (invisible, frame loop paused) while the game owns the screen. */
    private fun setSmashHidden(hidden: Boolean) {
        smashPlaying = hidden
        if (hidden) friendVisits?.hide()
        val vis = if (hidden) View.INVISIBLE else View.VISIBLE
        root?.visibility = vis; view?.setPaused(hidden)
        for (s in secondarySlots) { s.slotRoot?.visibility = vis; s.slotView?.setPaused(hidden) }
        // v10.120.3: a speech bubble has its own window; left up during Slingshot it sat over the sling and took the touches
        if (hidden) { removeBubbleWindow(); for (s in secondarySlots) s.removeBubble() }
    }

    private fun attachImeProbe() {
        val dens = resources.displayMetrics.density
        val p = View(uiContext)
        val insetListener = View.OnApplyWindowInsetsListener { _, insets ->
            if (Build.VERSION.SDK_INT >= 30) {
                val vis = insets.isVisible(WindowInsets.Type.ime())
                val b = insets.getInsets(WindowInsets.Type.ime()).bottom
                if (vis && b > (60 * dens).toInt()) com.combo.monkeycompanion.fun5.Stage.reportProbeIme(true, (screenH - b).toFloat())
                else if (!vis && b == 0) com.combo.monkeycompanion.fun5.Stage.reportProbeIme(false, 0f)
            }
            insets
        }
        p.setOnApplyWindowInsetsListener(insetListener)
        root?.setOnApplyWindowInsetsListener(insetListener)
        var maxSeenH = 0
        p.viewTreeObserver.addOnGlobalLayoutListener {
            val ph = p.height
            if (ph > maxSeenH) maxSeenH = ph
            if (maxSeenH >= screenH - insetBottom - (80 * dens).toInt() && ph > (80 * dens).toInt()) {
                val shrink = maxSeenH - ph
                if (shrink > (100 * dens).toInt()) {
                    com.combo.monkeycompanion.fun5.Stage.reportProbeIme(true, ph.toFloat())
                } else if (shrink <= (40 * dens).toInt()) {
                    com.combo.monkeycompanion.fun5.Stage.reportProbeIme(false, 0f)
                }
            }
        }
        val plp = WindowManager.LayoutParams(
            1, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = "SettaiImeProbe"
            alpha = 0f
            @Suppress("DEPRECATION")
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        runCatching { wm.addView(p, plp); imeProbe = p }
    }

    private fun visitFullscreen(): Boolean {
        // A missing inset source can also occur on the launcher. Only count bars that are known to be hidden.
        if (Build.VERSION.SDK_INT >= 30) {
            val insets = wm.currentWindowMetrics.windowInsets
            return listOf(WindowInsets.Type.statusBars(), WindowInsets.Type.navigationBars()).all { type ->
                insets.getInsetsIgnoringVisibility(type) != android.graphics.Insets.NONE && !insets.isVisible(type)
            }
        }
        val probe = imeProbe ?: return false
        val insets = ViewCompat.getRootWindowInsets(probe) ?: return false
        return listOf(WindowInsetsCompat.Type.statusBars(), WindowInsetsCompat.Type.navigationBars()).all { type ->
            insets.getInsetsIgnoringVisibility(type) != androidx.core.graphics.Insets.NONE && !insets.isVisible(type)
        }
    }

    private var floatingChats: FloatingChatPanel? = null

    private fun chatDp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun updateChatBadge(unread: Int) {
        friendUnread = unread
        view?.friendUnread = unread
        view?.contentDescription = if (unread == 0) null else "Chats, $unread unread"
    }
    private var friendUnread = 0

    private fun openFriendChats(peer: String?, safety: Boolean = false) {
        if (!Settings.canDrawOverlays(this)) return
        floatingChats?.let { it.select(peer, safety); return }
        view?.endTyping()
        closeChat()
        val panel = FloatingChatPanel(uiContext, peer, safety, ::closeFriendChats, openAi = {
            closeFriendChats()
            openChat()
        }, canReplay = { friendVisits?.canReplay() == true })
        // v10.56: a cloud, not half the screen: ~90% wide, at most 55% tall, lifted off the bottom; outside tap closes it
        val lp = WindowManager.LayoutParams((screenW * 0.9f).toInt(),
            (screenH * 0.55f).toInt().coerceAtMost(chatDp(440)),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = chatDp(28)
            title = "PopPal Chats"
            @Suppress("DEPRECATION")
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = WindowInsets.Type.ime() or WindowInsets.Type.systemBars()
        }
        try {
            wm.addView(panel, lp)
            floatingChats = panel
        } catch (_: WindowManager.BadTokenException) {
            panel.removeAllViews()
        } catch (_: SecurityException) {
            panel.removeAllViews()
        }
    }

    private fun closeFriendChats() {
        val panel = floatingChats ?: return
        floatingChats = null
        if (panel.isAttachedToWindow) wm.removeViewImmediate(panel)
    }

    // ---- Floating AI chat panel ----

    private var chatPanel: ChatPanelView? = null

    /** A focusable overlay window (so the keyboard works) docked at the bottom, above the keyboard. */
    override fun openFriendChats() = openFriendChats(null)

    override fun openChat() {
        closeFriendChats()
        view?.endTyping()
        if (chatPanel != null) { chatPanel?.focusInput(); return }
        if (!Settings.canDrawOverlays(this)) return
        val panel = ChatPanelView(uiContext, floating = true, onClose = { closeChat() })
        val margin = (10 * resources.displayMetrics.density).toInt()
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM
            title = "MonkeyChat"
            horizontalMargin = 0f
            y = margin
            @Suppress("DEPRECATION")
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
            if (Build.VERSION.SDK_INT >= 30) {
                // Keep the panel above the keyboard and the navigation bar.
                fitInsetsTypes = WindowInsets.Type.ime() or WindowInsets.Type.systemBars()
            }
        }
        panel.setPadding(0, 0, 0, 0)
        val wrap = android.widget.FrameLayout(uiContext).apply {
            setPadding(margin, 0, margin, 0)
            addView(panel)
        }
        wm.addView(wrap, lp)
        chatWrap = wrap
        chatPanel = panel
        panel.focusInput()
    }

    private var chatWrap: View? = null

    fun closeChat() {
        chatWrap?.let { if (it.isAttachedToWindow) wm.removeView(it) }
        chatWrap = null; chatPanel = null
    }

    // ---- OverlayHost ----

    override fun screenWidth(): Int = screenW
    override fun screenHeight(): Int = screenH

    private var insetTop = 0
    private var insetBottom = 0
    override fun topInset(): Int = insetTop
    override fun bottomInset(): Int = insetBottom

    private fun refreshScreenSize() {
        val s = screenSize()
        screenW = s[0]; screenH = s[1]
        val dens = resources.displayMetrics.density
        if (Build.VERSION.SDK_INT >= 30) {
            val ins = wm.currentWindowMetrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            )
            insetTop = ins.top; insetBottom = ins.bottom
        } else {
            insetTop = (24 * dens).toInt(); insetBottom = (48 * dens).toInt()
        }
    }

    private fun screenSize(): IntArray {
        return if (Build.VERSION.SDK_INT >= 30) {
            val b = wm.currentWindowMetrics.bounds
            intArrayOf(b.width(), b.height())
        } else {
            val dm = android.util.DisplayMetrics()
            @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(dm)
            intArrayOf(dm.widthPixels, dm.heightPixels)
        }
    }

    override fun placeWindow(x: Int, y: Int, w: Int, h: Int) {
        val lp = params ?: return
        val r = root ?: return
        if (lp.x == x && lp.y == y && lp.width == w && lp.height == h) return
        lp.x = x; lp.y = y; lp.width = w; lp.height = h
        if (r.isAttachedToWindow) wm.updateViewLayout(r, lp)
    }

    // ---- v4 effects window (particles / screen FX / armour): full screen, untouchable, only while effects run ----
    private var fxView: FxView? = null
    private var fxParams: WindowManager.LayoutParams? = null
    // ---- Separate small touchable speech bubble window: exists ONLY while a speech bubble is showing ----
    private var bubbleRoot: OverlayRoot? = null
    private var bubbleView: BubbleView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var bubbleEdit: ReplyEditText? = null

    private class FxView(c: android.content.Context) : android.view.View(c) {
        var drawer: ((android.graphics.Canvas) -> Unit)? = null
        override fun onDraw(canvas: android.graphics.Canvas) { drawer?.invoke(canvas) }
    }

    private class BubbleView(c: android.content.Context) : android.view.View(c) {
        var drawer: ((android.graphics.Canvas) -> Unit)? = null
        var touchHandler: ((android.view.MotionEvent) -> Boolean)? = null
        override fun onDraw(canvas: android.graphics.Canvas) { drawer?.invoke(canvas) }
        @android.annotation.SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: android.view.MotionEvent): Boolean = touchHandler?.invoke(event) ?: false
    }

    private fun newFxLayoutParams(windowTitle: String): WindowManager.LayoutParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        title = windowTitle
        // Android 12+ only lets touches through an untouchable overlay at <= InputManager.maximumObscuringOpacityForTouch (0.8f).
        OverlayPassThrough.applyIfNotTouchable(this@MonkeyOverlayService, this)
        if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = 0
    }

    private fun bubbleFlags(focusable: Boolean): Int {
        val base = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        return if (focusable) base else base or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
    }

    private fun newBubbleLayoutParams(x: Int, y: Int, w: Int, h: Int, focusable: Boolean, windowTitle: String): WindowManager.LayoutParams =
        WindowManager.LayoutParams(w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, bubbleFlags(focusable), PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x; this.y = y
            title = windowTitle
            if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = 0
            @Suppress("DEPRECATION")
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
        }

    override fun showFx(draw: ((android.graphics.Canvas) -> Unit)?): Boolean {
        if (draw == null) {
            fxView?.let { v -> v.drawer = null; runCatching { if (v.isAttachedToWindow) wm.removeView(v) } }
            fxView = null
            fxParams = null
            return false
        }
        fxView?.let { it.drawer = draw; return true }
        if (!Settings.canDrawOverlays(this)) return false
        val v = FxView(uiContext).apply { drawer = draw }
        val lp = newFxLayoutParams("SettaiFx")
        return runCatching { wm.addView(v, lp); fxView = v; fxParams = lp; true }.getOrDefault(false)
    }

    override fun invalidateFx() { fxView?.invalidate() }

    private fun removeBubbleWindow() {
        bubbleView?.let { it.drawer = null; it.touchHandler = null }
        bubbleEdit?.let { e -> (e.parent as? android.view.ViewGroup)?.removeView(e) }
        bubbleRoot?.let { r -> runCatching { if (r.isAttachedToWindow) wm.removeView(r) } }
        bubbleRoot = null; bubbleView = null; bubbleParams = null
    }

    override fun placeBubbleWindow(
        x: Int, y: Int, w: Int, h: Int,
        focusable: Boolean,
        draw: ((android.graphics.Canvas) -> Unit)?,
        onTouch: ((android.view.MotionEvent) -> Boolean)?,
    ): Boolean {
        if (draw == null || w <= 0 || h <= 0) {
            removeBubbleWindow()
            return false
        }
        if (!Settings.canDrawOverlays(this)) return false
        val existingRoot = bubbleRoot
        val existingView = bubbleView
        val existingLp = bubbleParams
        if (existingRoot != null && existingView != null && existingLp != null) {
            existingView.drawer = draw
            existingView.touchHandler = onTouch
            val newFlags = bubbleFlags(focusable)
            if (existingLp.x != x || existingLp.y != y || existingLp.width != w || existingLp.height != h || existingLp.flags != newFlags) {
                existingLp.x = x; existingLp.y = y; existingLp.width = w; existingLp.height = h; existingLp.flags = newFlags
                if (existingRoot.isAttachedToWindow) runCatching { wm.updateViewLayout(existingRoot, existingLp) }
            }
            existingView.invalidate()
            return true
        }
        val bv = BubbleView(uiContext).apply { drawer = draw; touchHandler = onTouch }
        val br = OverlayRoot(uiContext) { view?.onOutsideOrBack() == true }.apply {
            keepScreenOn = false
            addView(bv, android.widget.FrameLayout.LayoutParams(-1, -1))
            bubbleEdit?.let { e ->
                (e.parent as? android.view.ViewGroup)?.removeView(e)
                addView(e, android.widget.FrameLayout.LayoutParams(1, 1))
            }
        }
        val blp = newBubbleLayoutParams(x, y, w, h, focusable, "SettaiBubble")
        return runCatching {
            wm.addView(br, blp)
            bubbleRoot = br; bubbleView = bv; bubbleParams = blp
            true
        }.getOrDefault(false)
    }

    override fun invalidateBubbleWindow() { bubbleView?.invalidate() }

    override fun isFullscreenOrGame(): Boolean {
        if (smashPlaying || LaunchGate.foregroundActivities > 0) return false
        if (visitFullscreen()) return true
        if (friendVisits?.isOtherAppFullscreenOrGame() == true) return true
        return runCatching {
            com.combo.monkeycompanion.agent.Proactive.situation().let { it.fullscreen || it.game }
        }.getOrDefault(false)
    }

    private val mainSpots by lazy { TouchSpots(wm, uiContext) }
    override fun setRestingSpots(spots: List<android.graphics.Rect>?, onTouch: ((android.view.MotionEvent) -> Boolean)?): Boolean =
        applySpots(mainSpots, root, params, spots, onTouch)
    override fun restingSpotGesture(): Boolean = mainSpots.gestureLive

    /** v10.75: switch a character window between normal and "resting with body spots". */
    internal fun applySpots(ts: TouchSpots, r: OverlayRoot?, lp: WindowManager.LayoutParams?,
                            spots: List<android.graphics.Rect>?, onTouch: ((android.view.MotionEvent) -> Boolean)?): Boolean {
        if (r == null || lp == null || !r.isAttachedToWindow) { ts.removeAll(); return false }
        if (spots.isNullOrEmpty()) {
            if (TouchSpots.applyResting(this, lp, false)) runCatching { wm.updateViewLayout(r, lp) }
            if (!ts.gestureLive) ts.removeAll()
            return true
        }
        ts.onTouch = onTouch
        ts.set(spots)
        if (!ts.active) {   // spots could not be added: stay a normal touchable window
            if (TouchSpots.applyResting(this, lp, false)) runCatching { wm.updateViewLayout(r, lp) }
            return false
        }
        if (TouchSpots.applyResting(this, lp, true)) runCatching { wm.updateViewLayout(r, lp) }
        return true
    }

    override fun setTouchThrough(on: Boolean) {
        val lp = params ?: return
        val r = root ?: return
        val f = if (on) lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        else lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        val targetAlpha = if (on) OverlayPassThrough.safeAlpha(this) else 1f
        if (f == lp.flags && lp.alpha == targetAlpha) return
        lp.flags = f
        lp.alpha = targetAlpha
        if (r.isAttachedToWindow) wm.updateViewLayout(r, lp)
    }

    override fun setWindowFocusable(on: Boolean) {
        val br = bubbleRoot
        val blp = bubbleParams
        if (br != null && blp != null && br.isAttachedToWindow) {
            val f = bubbleFlags(on)
            if (f != blp.flags) {
                blp.flags = f
                runCatching { wm.updateViewLayout(br, blp) }
            }
            // v10.84.2: typing may have started on the main window before the bubble window existed; switching
            // focus off only on the bubble left the main window focusable for good, so it kept stealing the
            // keyboard and the Back gesture from other apps. "Off" now always clears the main window too.
            if (on) return
        }
        val lp = params ?: return
        val r = root ?: return
        val f = if (on) lp.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        else lp.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        if (f == lp.flags) return
        lp.flags = f
        if (r.isAttachedToWindow) wm.updateViewLayout(r, lp)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        refreshScreenSize()
        view?.onScreenChanged()
    }

    /**
     * v3.2 "Quit PopPal" (long-press -> Yes -> exit animation): stop for good. No restart until the user
     * opens the app (Bring Settai back) or uses the launcher shortcut. Settai's own timers/alarms are
     * AlarmManager alarms handled by ClockReceiver, so they keep working without this service.
     */
    override fun quitSettai() {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_QUIT, true).apply()
        showFx(null)
        removeBubbleWindow()
        closeChat()
        imeProbe?.let { if (it.isAttachedToWindow) runCatching { wm.removeView(it) } }
        imeProbe = null
        com.combo.monkeycompanion.fun5.Stage.reportProbeIme(false, 0f)
        secondarySlots.forEach { s -> s.removeAuxWindows(); s.slotRoot?.let { if (it.isAttachedToWindow) runCatching { wm.removeView(it) } } }
        secondarySlots.clear()
        runCatching { mainSpots.removeAll() }
        root?.let { if (it.isAttachedToWindow) runCatching { wm.removeView(it) } }
        root = null; view = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        getSystemService(NotificationManager::class.java).cancel(NOTIF_ID)
        stopSelf()
    }

    override fun onDestroy() {
        if (activeOverlay.value === this) activeOverlay.value = null
        if (guestPerforming) MindHub.skitRun = null
        friendVisits?.close()
        friendVisits = null
        runCatching { getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(settingsListener) }
        com.combo.monkeycompanion.agent.Voice.listenHook = null
        com.combo.monkeycompanion.character.CharacterRegistry.onSelect = null
        com.combo.monkeycompanion.agent.RoutineEvents.stop()
        com.combo.monkeycompanion.agent.Proactive.stop()
        showFx(null)
        removeBubbleWindow()
        closeFriendChats()
        closeChat()
        if (screenReceiverOn) { unregisterReceiver(screenReceiver); screenReceiverOn = false }
        imeProbe?.let { if (it.isAttachedToWindow) runCatching { wm.removeView(it) } }
        imeProbe = null
        com.combo.monkeycompanion.fun5.Stage.reportProbeIme(false, 0f)
        secondarySlots.forEach { s -> s.removeAuxWindows(); s.slotRoot?.let { if (it.isAttachedToWindow) runCatching { wm.removeView(it) } } }
        secondarySlots.clear()
        runCatching { mainSpots.removeAll() }
        root?.let { if (it.isAttachedToWindow) wm.removeView(it) }
        view = null; root = null
        running = false
        LaunchGate.overlayVisible = false
        super.onDestroy()
    }

    // ---- Notification ----

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW).apply {
                    description = getString(R.string.channel_desc)
                    setShowBadge(false)
                }
            )
        }
    }

    /**
     * Overlays can't be drawn over the lock screen (Android hides TYPE_APPLICATION_OVERLAY windows
     * on the keyguard), so while locked the service notification shows Settai sleeping instead.
     */
    private fun sleepyNotification(asleep: Boolean) {
        runCatching {
            getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification(asleep))
        }
    }

    private fun micForeground(on: Boolean) {
        if (Build.VERSION.SDK_INT < 30) return
        val type = if (on && com.combo.monkeycompanion.powers.Perm.MIC.granted(this))
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        else ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        runCatching { ServiceCompat.startForeground(this, NOTIF_ID, buildNotification(), if (Build.VERSION.SDK_INT >= 34) type else 0) }
    }

    // v10.31: per character (was a lazy val: stuck on whoever was picked first)
    private var sleepyFor: String? = null
    private var sleepyBmp: android.graphics.Bitmap? = null
    private val sleepyPortrait: android.graphics.Bitmap? get() {
        val id = com.combo.monkeycompanion.character.CharacterRegistry.current.id
        if (sleepyFor != id || sleepyBmp == null) { sleepyBmp = runCatching { Portraits.sleeping(this, (96 * resources.displayMetrics.density).toInt()) }.getOrNull(); sleepyFor = id }
        return sleepyBmp
    }

    private fun buildNotification(asleep: Boolean = false): Notification {
        val pi = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(this, 0, Intent(this, com.combo.monkeycompanion.ui.SettaiDesignActivity::class.java), pi)
        val stop = PendingIntent.getService(this, 1, Intent(this, MonkeyOverlayService::class.java).setAction(ACTION_STOP), pi)
        val dance = PendingIntent.getService(this, 2, Intent(this, MonkeyOverlayService::class.java).setAction(ACTION_DANCE), pi)
        val chat = PendingIntent.getService(this, 3, Intent(this, MonkeyOverlayService::class.java).setAction(ACTION_CHAT), pi)
        return NotificationCompat.Builder(this, CHANNEL)
            .let { CharacterIcon.applyTo(it, this) }
            .setContentTitle(com.combo.monkeycompanion.character.CharacterRegistry.current.name.let { n -> if (asleep) "$n is asleep 💤" else if (n == com.combo.monkeycompanion.character.CharacterNames.MONKEY) getString(R.string.notif_title) else "$n is awake ✨" })
            .setContentText(if (asleep) (if (com.combo.monkeycompanion.character.CharacterRegistry.current.can(com.combo.monkeycompanion.character.Locomotion.CLIMB)) "Zzz… unlock and I'll climb back up!" else "Zzz… unlock and I'll be right back!") else getString(R.string.notif_text))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .apply { if (asleep) sleepyPortrait?.let { setLargeIcon(it) } }
            .setContentIntent(open)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, getString(R.string.action_chat), chat)
            .addAction(0, getString(R.string.action_dance), dance)
            .addAction(0, getString(R.string.action_stop), stop)
            .build()
    }

    companion object {
        const val ACTION_STOP = "com.combo.monkeycompanion.STOP"
        const val ACTION_DANCE = "com.combo.monkeycompanion.DANCE"
        /** v10.105 the app was opened: Natya does her tiny bow hello (nobody else reacts). */
        const val ACTION_HELLO = "com.combo.monkeycompanion.HELLO"
        const val ACTION_POWER = "com.combo.monkeycompanion.POWER"
        const val ACTION_CHAT = "com.combo.monkeycompanion.CHAT"
        const val ACTION_V5 = "com.combo.monkeycompanion.V5"
        const val ACTION_SYNC_CREW = "com.combo.monkeycompanion.SYNC_CREW"
        const val ACTION_SMASH_HIDE = "com.combo.monkeycompanion.SMASH_HIDE"
        const val ACTION_SMASH_SHOW = "com.combo.monkeycompanion.SMASH_SHOW"
        private const val ACTION_FRIEND_TRIP = "com.combo.monkeycompanion.FRIEND_TRIP"
        private const val EXTRA_VISIT_ID = "friend_visit_id"

        internal fun noteOutgoingVisit(context: Context, id: Long) {
            if (running) runCatching {
                context.startService(Intent(context, MonkeyOverlayService::class.java)
                    .setAction(ACTION_FRIEND_TRIP).putExtra(EXTRA_VISIT_ID, id))
            }
        }

        internal fun wakeFriendVisits() {
            val service = activeOverlay.value ?: return
            service.settingsHandler.post { service.friendVisits?.wakeNow() }
        }

        fun syncCrew(ctx: Context) {
            if (running) {
                runCatching {
                    ctx.startService(Intent(ctx, MonkeyOverlayService::class.java).setAction(ACTION_SYNC_CREW))
                }
            } else if (Settings.canDrawOverlays(ctx)) {
                start(ctx)
            }
        }
        const val PREFS = "settai_v3"
        /** [com.combo.monkeycompanion.ai.AppSettings] file. */
        const val SETTINGS_PREFS = "monkey_settings"
        /** Set when the user quit Settai with the long-press popup; cleared when it's brought back. */
        const val KEY_QUIT = "quitByUser"

        fun quitByUser(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_QUIT, false)
        private const val CHANNEL = "monkey"
        private const val NOTIF_ID = 42

        @Volatile var running = false; private set
        private val activeOverlay = MutableStateFlow<MonkeyOverlayService?>(null)
        internal val attachedOverlay = activeOverlay.asStateFlow()

        internal suspend fun startWhenAttached(context: Context): MonkeyOverlayService? {
            activeOverlay.value?.let { return it }
            start(context)
            return withTimeoutOrNull(6_000L) { activeOverlay.filterNotNull().first() }
        }

        fun start(ctx: Context) {
            ContextCompat.startForegroundService(ctx, Intent(ctx, MonkeyOverlayService::class.java))
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, MonkeyOverlayService::class.java))
        }
    }
}

/** Overlay window root: reports taps outside the window and BACK, so typing can end. */
@android.annotation.SuppressLint("ViewConstructor")
class OverlayRoot(ctx: Context, private val onOutsideOrBack: () -> Boolean) : android.widget.FrameLayout(ctx) {
    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        if (ev.actionMasked == android.view.MotionEvent.ACTION_OUTSIDE) { onOutsideOrBack(); return true }
        return super.dispatchTouchEvent(ev)
    }
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (event.keyCode == android.view.KeyEvent.KEYCODE_BACK) {
            if (event.action == android.view.KeyEvent.ACTION_UP) onOutsideOrBack()
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}

/** v10.47.1: pastes the clipboard text at the cursor (true = pasted). [oneLine] turns line breaks into spaces. */
fun pasteClip(e: android.widget.EditText, oneLine: Boolean = true): Boolean {
    val cm = e.context.getSystemService(android.content.ClipboardManager::class.java) ?: return false
    val raw = runCatching { cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(e.context)?.toString() }.getOrNull()
    val t = (if (oneLine) raw?.replace(Regex("\\s*\\n\\s*"), " ") else raw)?.takeIf { it.isNotBlank() } ?: return false
    val ed = e.text ?: return false
    val a = e.selectionStart.coerceIn(0, ed.length); val b = e.selectionEnd.coerceIn(0, ed.length)
    ed.replace(minOf(a, b), maxOf(a, b), t)
    e.setSelection((minOf(a, b) + t.length).coerceAtMost(ed.length))
    return true
}

/** The in-bubble text box; BACK (even while the keyboard is up) ends typing. */
@android.annotation.SuppressLint("ViewConstructor", "AppCompatCustomView")
class ReplyEditText(ctx: Context, private val onBack: () -> Boolean) : android.widget.EditText(ctx) {
    // v10.47.1: the copy/paste menu often can't open over other apps, so a long-press pastes straight away.
    init { setOnLongClickListener { pasteClip(this) } }

    override fun onKeyPreIme(keyCode: Int, event: android.view.KeyEvent): Boolean {
        if (keyCode == android.view.KeyEvent.KEYCODE_BACK && event.action == android.view.KeyEvent.ACTION_DOWN && onBack()) return true
        return super.onKeyPreIme(keyCode, event)
    }
}
