package com.combo.monkeycompanion.visits

import android.app.KeyguardManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import com.combo.monkeycompanion.agent.ForegroundAppTracker
import com.combo.monkeycompanion.audio.Sfx
import com.combo.monkeycompanion.overlay.Feel
import com.combo.monkeycompanion.overlay.OverlayPassThrough
import com.combo.monkeycompanion.powers.LaunchGate
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

/** Polls and renders from the floating companion service, independently of Settai's activities. */
internal class VisitOverlay(
    private val context: Context,
    private val windows: WindowManager,
    inGame: () -> Boolean,
    isFullscreen: () -> Boolean,
    private val depart: () -> Boolean,
    private val returnHome: () -> Unit,
    private val openChat: (String?) -> Unit,
    private val openSafety: (String) -> Unit,
    private val unreadChanged: (Int) -> Unit,
    private val popupOpen: () -> Boolean,
    private val visitOnly: Boolean = false,
    private val onIdle: (() -> Unit)? = null,
) {
    private val client = VisitClient(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val screen = VisitScreenProbe(context, inGame, isFullscreen)
    private val outgoing = linkedMapOf<Long, Long>()
    private var queue = emptyList<FloatingVisit>()
    private var active: List<FloatingVisit>? = null
    private var unread = 0
    private var lastUnreadShown = -1
    private var actor: VisitActorView? = null
    private var fxWindow: VisitFullScreenFxView? = null
    private var afterDeparture: (() -> Unit)? = null
    private var window: View? = null
    private var presentation = VisitPresentation.HIDDEN
    private var declinedActive = false
    /** v10.119.1: the friend watched the surprise (Show) or did something with the visit (reply, heart, swipe away). */
    private var actedActive = false
    private var lastRequestCheck = 0L
    private var nextPollAt = 0L
    private var checking = false
    private var claiming = false
    private var sendingHeart = false
    private var completedInitialPoll = false
    private var idleSince = 0L
    /** v10.98: a poll that was already running when a visit ended must be followed by a fresh one at once. */
    private var pollAgain = false
    /** v10.98: a visit ended and no poll has started since, so the queue may be missing messages that came meanwhile. */
    private var freshPollNeeded = false
    /** v10.98: ids being claimed right now (kept out of a queue refresh that races the claim). */
    private val claimingIds = hashSetOf<Long>()
    /** v10.98: how many visits have shown in this run of back-to-back messages ("2 of 3"). */
    private var shownInRun = 0

    init {
        scope.launch {
            while (true) {
                tick()
                val interactive = context.getSystemService(PowerManager::class.java).isInteractive
                delay(when {
                    !client.registered -> 2_000L
                    !interactive -> 15_000L
                    client.overlayEnabled -> 250L
                    else -> 2_000L
                })
            }
        }
    }

    fun noteOutgoing(id: Long) {
        if (!client.overlayEnabled || id in outgoing || outgoing.size >= 30) return
        if (outgoing.isEmpty() && !depart()) return
        outgoing[id] = SystemClock.elapsedRealtime() + 120_000L
        nextPollAt = 0
    }

    fun wakeNow() {
        nextPollAt = 0
        tick()
    }

    private fun tick() {
        val wasAway = outgoing.isNotEmpty()
        outgoing.values.removeAll { it <= SystemClock.elapsedRealtime() }
        if (wasAway && outgoing.isEmpty()) returnHome()
        if (!client.registered) {
            hide()
            if (visitOnly) onIdle?.invoke()
            return
        }
        if (visitOnly && (!client.overlayEnabled || !Settings.canDrawOverlays(context))) {
            hide()
            onIdle?.invoke()
            return
        }
        if (!client.overlayEnabled && outgoing.isNotEmpty()) {
            outgoing.clear()
            returnHome()
        }
        val blocked = client.locallyBlocked()
        if (blocked.isNotEmpty()) {
            queue = queue.filterNot { it.message.sender in blocked }
            updateBadge()
            val visitor = active?.firstOrNull()?.message?.sender
            if (visitor != null && visitor in blocked) dropActiveVisit()
        }
        val situation = screen.situation(checkForInterruption = active != null || queue.isNotEmpty())
        val inbox = situation.inboxOpen || popupOpen()
        val notifications = !situation.unlocked || (!inbox && !client.overlayEnabled)
        // v10.98: keep looking while a visit is on screen, so the next message waits in the queue ("1 of 2")
        pollIfDue(lookForVisitors = !notifications && !inbox, notify = notifications)
        if (notifications || inbox) {
            suspendVisit()
            if (inbox) queue = emptyList()
            showNothing()
            return
        }
        when (visitPresentation(active != null || queue.isNotEmpty(), situation)) {
            VisitPresentation.HIDDEN -> showNothing()
            VisitPresentation.KNOCK -> {
                suspendVisit()
                showNothing()
            }
            VisitPresentation.VISIT -> if (active == null && !claiming) {
                val batch = nextVisitBatch(queue, System.currentTimeMillis())
                if (batch.isNotEmpty()) showVisitor(batch)
                else showNothing()
            }
        }
        if (active == null && !claiming && queue.isEmpty() && !freshPollNeeded) shownInRun = 0
        if (visitOnly && completedInitialPoll) {
            if (active == null && !claiming && !checking && queue.isEmpty() && !freshPollNeeded) {
                val now = SystemClock.uptimeMillis()
                if (idleSince == 0L) idleSince = now
                else if (now - idleSince >= 3_500L) onIdle?.invoke()
            } else {
                idleSince = 0L
            }
        }
    }

    private fun pollIfDue(lookForVisitors: Boolean, notify: Boolean) {
        if (checking || SystemClock.uptimeMillis() < nextPollAt) return
        checking = true
        val afterVisit = freshPollNeeded
        scope.launch {
            try {
                val home = client.syncChats()
                refreshOutgoing()
                val current = screen.situation(checkForInterruption = false)
                if (lookForVisitors && current.unlocked && !current.inboxOpen && !popupOpen()) checkInbox()
                if (!VisitChatPresence.browsing && !VisitChatPresence.mainBanner && !popupOpen() && LaunchGate.foregroundActivities > 0 &&
                    screen.situation(checkForInterruption = false).unlocked) {
                    client.presentInApp(home)?.let {
                        Toast.makeText(context, "New PopPal message from ${it.profile.displayName}", Toast.LENGTH_SHORT).show()
                    }
                }
                val connected = home.peers.mapTo(hashSetOf()) { it.profile.handle }
                queue = queue.filter { it.message.sender in connected }
                val visitor = active?.firstOrNull()?.message?.sender
                if (visitor != null && visitor !in connected) dropActiveVisit()
                val total = home.peers.sumOf { it.unread }
                unread = total
                if (total != lastUnreadShown) {
                    lastUnreadShown = total
                    unreadChanged(total)
                }
                if (notify) client.notifyUnread(home, keepForOverlay = false)
                // v10.57: friend requests also reach the phone's notifications (checked at most once a minute)
                if (SystemClock.uptimeMillis() - lastRequestCheck > 60_000L) {
                    lastRequestCheck = SystemClock.uptimeMillis()
                    runCatching { client.notifyRequests() }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                // A later poll can pick up the visit or acknowledge its return after reconnecting.
            } finally {
                checking = false
                completedInitialPoll = true
                if (afterVisit) freshPollNeeded = false
                val interactive = context.getSystemService(PowerManager::class.java).isInteractive
                nextPollAt = if (pollAgain) 0L else SystemClock.uptimeMillis() + when {
                    !interactive -> 180_000L
                    outgoing.isNotEmpty() || active != null -> 2_500L
                    else -> 5_000L
                }
                pollAgain = false
            }
        }
    }

    private suspend fun refreshOutgoing() {
        val ids = outgoing.keys.toList()
        if (ids.isEmpty()) return
        val pending = client.pendingJourneys(ids)
        val wasAway = outgoing.isNotEmpty()
        ids.filterNot(pending::contains).forEach(outgoing::remove)
        if (wasAway && outgoing.isEmpty()) returnHome()
    }

    private suspend fun checkInbox() {
        val incoming = runCatching { client.floatingVisits() }.getOrDefault(emptyList())
        if (client.overlayEnabled) {
            val pending = client.pendingOverlay(incoming)
            val showing = active?.mapTo(hashSetOf()) { it.message.id }.orEmpty()
            queue = pending.filterNot { it.message.id in showing || it.message.id in claimingIds }
            updateBadge()
        }
    }

    private fun canDraw(): Boolean = client.overlayEnabled && client.registered && !popupOpen() &&
        visitPresentation(true, screen.situation()) == VisitPresentation.VISIT

    fun canReplay(): Boolean =
        visitPresentation(true, screen.situation(ignoreInbox = true)) == VisitPresentation.VISIT

    internal fun isOtherAppFullscreenOrGame(): Boolean = screen.isOtherAppFullscreenOrGame()

    private fun showVisitor(batch: List<FloatingVisit>) {
        if (!canDraw() || batch.first().message.sender in client.locallyBlocked()) return
        claiming = true
        batch.mapTo(claimingIds) { it.message.id }
        scope.launch {
            var delivery = emptyList<FloatingVisit>()
            var attached = false
            try {
                val first = batch.first()
                val text = batch.joinToString("\n") { it.message.text }
                val timeout = if (first.message.kind.askBeforeShow) {
                    VisitAskRules.totalTimeoutMs(if (first.message.kind.isProposal) PROPOSAL_REVEAL_MS else VisitAskRules.REVEAL_MS)
                } else {
                    val end = maxOf(VisitScript(text).goodbyeAt, VisitScript.WALK_MS + 6_200)
                    end + VisitScript.GOODBYE_MS + VisitScript.WALK_MS + 5_000
                }
                withContext(NonCancellable) {
                    delivery = client.claimOverlay(batch, System.currentTimeMillis() + timeout)
                }
                val candidates = batch.mapTo(hashSetOf()) { it.message.id }
                queue = queue.filterNot { it.message.id in candidates }
                if (delivery.isNotEmpty() && canDraw()) attached = drawVisitor(delivery)
            } finally {
                if (!attached && delivery.isNotEmpty()) withContext(NonCancellable) {
                    client.finishOverlay(delivery.map { it.message.id }, missed = false, attached = false)
                }
                claiming = false
                claimingIds.clear()
            }
        }
    }

    /** v10.98: "1 of 2" on the visitor's bubble while more messages wait; nothing when it's the only one. */
    private fun updateBadge() {
        val visitor = actor ?: return
        val waiting = visitBatchCount(queue)
        val index = shownInRun.coerceAtLeast(1)
        visitor.queueBadge = if (waiting > 0 || index > 1) "$index of ${index + waiting}" else null
    }

    private fun drawVisitor(delivery: List<FloatingVisit>): Boolean {
        val first = delivery.first()
        showNothing()
        declinedActive = false
        actedActive = false
        val joined = if (delivery.size == 1) first.message else first.message.copy(
            text = delivery.joinToString("\n") { it.message.text }
        )
        // v10.82: a proposal only plays with an adult-looking visitor; otherwise it arrives as a plain flower shower
        val message = if (joined.kind.isProposal && !proposalLookAllowed(joined.character, joined.appearance))
            joined.copy(kind = VisitKind.FLOWER_SHOWER, text = "") else joined
        val askStyle = message.kind.askBeforeShow || message.kind.fullScreenFx
        val width = dp(if (askStyle) 304 else 276).coerceAtMost(context.resources.displayMetrics.widthPixels)
        val height = dp(if (askStyle) 316 else 265).coerceAtMost(context.resources.displayMetrics.heightPixels)
        val frame = FrameLayout(context)
        val visitor = VisitActorView(
            context = context,
            message = message,
            senderName = first.senderName,
            allowed = ::canDraw,
            onDeparted = { if (active === delivery) finishVisit(delivery) },
            onAccepted = {
                if (active === delivery) {
                    actedActive = true
                    playRevealFeedback(message.kind)
                    if (message.kind.fullScreenFx) attachFullScreenFx(message)
                }
            },
            onDeclined = {
                if (active === delivery) {
                    declinedActive = true
                    removeFullScreenFx()
                }
            },
            onRevealProgress = { activeReveal, progress ->
                if (active !== delivery) return@VisitActorView
                if (activeReveal && message.kind.fullScreenFx) {
                    val fx = fxWindow ?: attachFullScreenFx(message)
                    fx?.updateProgress(progress)
                } else if (!activeReveal) {
                    removeFullScreenFx()
                }
            },
            onQuickReply = if (message.kind.askBeforeShow) { replyKind -> sendQuickReply(delivery, replyKind) } else null,
            onProposalReply = if (message.kind.isProposal) { answer -> sendProposalAnswer(delivery, answer) } else null,
        )
        visitor.setActions(
            reply = { actedActive = true; leaveVisit(delivery) { openChat(message.sender) } },
            heart = { actedActive = true; sendQuickReply(delivery, VisitKind.HEART, leaveAfter = true) },
            dismiss = { actedActive = true; leaveVisit(delivery) }
        )
        frame.addView(visitor, FrameLayout.LayoutParams(-1, -1))
        // v10.56: no floating × / ⋯ beside the visitor (they looked detached): swipe it away to dismiss,
        // tap to reply (or tap to skip during a reveal), long-press for a heart.
        val gravity = if (askStyle) Gravity.END or Gravity.BOTTOM else Gravity.RIGHT or Gravity.CENTER_VERTICAL
        val yOffset = if (askStyle) dp(84) else 0
        if (attach(frame, width, height, VisitPresentation.VISIT, touchable = true, gravity = gravity, yOffset = yOffset)) {
            active = delivery
            actor = visitor
            val ids = delivery.mapTo(hashSetOf()) { it.message.id }
            queue = queue.filterNot { it.message.id in ids }
            shownInRun++
            updateBadge()
            // v10.98: a friend whose companion is Thapaal the postman parrot: the message arrives with his "kee-kee!"
            if (message.character == "parrot" && message.appearance == null && !visitAudioBusy(context))
                runCatching { Sfx.play(context, Sfx.S.KEEKEE, vol = 0.8f) }
            return true
        }
        return false
    }

    private fun playRevealFeedback(kind: VisitKind) {
        runCatching {
            Feel.playPop(context)
            val sfx = when (kind) {
                VisitKind.CAKE -> Sfx.S.TADA
                VisitKind.FIREWORKS, VisitKind.PROPOSE_FIREWORKS -> Sfx.S.FW_BOOM
                VisitKind.CRACK -> Sfx.S.CRACK
                else -> Sfx.S.POP
            }
            Sfx.play(context, sfx, vol = 0.85f)
        }
    }

    private fun attachFullScreenFx(message: VisitMessage): VisitFullScreenFxView? {
        removeFullScreenFx()
        val view = VisitFullScreenFxView(context, message)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = "Friend visit effects"
            OverlayPassThrough.applyIfNotTouchable(context, this)
            if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = 0
        }
        return try {
            windows.addView(view, params)
            fxWindow = view
            view
        } catch (_: WindowManager.BadTokenException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun removeFullScreenFx() {
        val fx = fxWindow ?: return
        fxWindow = null
        if (fx.isAttachedToWindow) runCatching { windows.removeViewImmediate(fx) }
    }

    /** v10.82: the answer goes back to the proposer as a normal chat line; "Yes!" also bursts hearts here. */
    private fun sendProposalAnswer(delivery: List<FloatingVisit>, answer: Int) {
        val text = PROPOSAL_ANSWERS.getOrNull(answer) ?: return
        if (answer == 0) {
            fxWindow?.celebrate()
            runCatching { Feel.playPop(context); Sfx.play(context, Sfx.S.TADA, vol = 0.9f) }
        }
        scope.launch {
            try {
                client.send(delivery.first().message.sender, text, UUID.randomUUID().toString(), VisitKind.TEXT)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                Toast.makeText(context, "Couldn’t send your answer", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun sendQuickReply(delivery: List<FloatingVisit>, kind: VisitKind, leaveAfter: Boolean = false) {
        if (sendingHeart) return
        sendingHeart = true
        scope.launch {
            try {
                client.send(delivery.first().message.sender, "", UUID.randomUUID().toString(), kind)
                if (leaveAfter && active === delivery) leaveVisit(delivery)
                val label = if (kind == VisitKind.SMILE) "😊 sent" else "Heart sent"
                Toast.makeText(context, label, Toast.LENGTH_SHORT).show()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                Toast.makeText(context, "Couldn’t send reply", Toast.LENGTH_SHORT).show()
            } finally {
                sendingHeart = false
            }
        }
    }

    private fun leaveVisit(delivery: List<FloatingVisit>, after: (() -> Unit)? = null) {
        if (active !== delivery) return
        if (after != null) afterDeparture = after
        actor?.sayGoodbye()
    }

    private fun finishVisit(delivery: List<FloatingVisit>) {
        val after = afterDeparture
        // v10.119.1: a visit that played to the end, or that the friend watched or answered, is seen: it no longer counts
        // as missed (that re-posted the "new message" notification after every visit, and its "Show on screen" then
        // replayed every unseen visit again, round and round). Only "Later", or an ask nobody answered, is missed, and its
        // notification comes once.
        val askStyle = delivery.first().message.kind.askBeforeShow
        val missed = declinedActive || (askStyle && !actedActive && after == null)
        val ids = delivery.map { it.message.id }
        val sender = delivery.first().message.sender
        scope.launch {
            val newlyMissed = client.finishOverlay(ids, missed = missed)
            if (missed && newlyMissed) runCatching { client.notifyMissedVisit(sender) }
            if (!missed) runCatching { client.markChatRead(sender, ids) }
        }
        active = null
        actor = null
        afterDeparture = null
        declinedActive = false
        visitEnded()
        showNothing()
        after?.invoke()
    }

    private fun dropActiveVisit() {
        suspendVisit(missed = false)
        showNothing()
    }

    private fun suspendVisit(missed: Boolean = true) {
        val delivery = active ?: return
        scope.launch { client.finishOverlay(delivery.map { it.message.id }, missed) }
        active = null
        actor = null
        afterDeparture = null
        visitEnded()
    }

    /** v10.98: look again straight away (even if a poll is running), so a message that came meanwhile shows next. */
    private fun visitEnded() {
        freshPollNeeded = true
        idleSince = 0L
        if (checking) pollAgain = true
        nextPollAt = 0
    }

    private fun attach(
        view: View,
        width: Int,
        height: Int,
        mode: VisitPresentation,
        touchable: Boolean,
        gravity: Int = Gravity.RIGHT or Gravity.CENTER_VERTICAL,
        yOffset: Int = 0,
    ): Boolean {
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        val params = WindowManager.LayoutParams(width, height, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags or if (touchable) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT).apply {
            this.gravity = gravity
            this.y = yOffset
            title = if (touchable) "Friend visit" else "Friend visit waiting"
            if (!touchable) OverlayPassThrough.applyIfNotTouchable(context, this, 0.75f)
        }
        try {
            windows.addView(view, params)
        } catch (_: WindowManager.BadTokenException) {
            return false
        } catch (_: SecurityException) {
            return false
        }
        window = view
        presentation = mode
        return true
    }

    private fun dp(value: Int) = (value * context.resources.displayMetrics.density).toInt()

    private fun showNothing() {
        removeFullScreenFx()
        val view = window ?: return
        window = null
        presentation = VisitPresentation.HIDDEN
        if (view.isAttachedToWindow) windows.removeViewImmediate(view)
    }

    fun hide() {
        suspendVisit()
        showNothing()
    }

    fun screenOff() {
        hide()
        if (client.registered) {
            nextPollAt = 0
            pollIfDue(lookForVisitors = false, notify = true)
        }
    }

    fun close() {
        scope.cancel()
        hide()
    }
}

/** Identify interruptions when possible. Usage Access only adds detection of games from other apps. */
internal class VisitScreenProbe(
    private val context: Context,
    private val inGame: () -> Boolean,
    private val isFullscreen: () -> Boolean,
) {
    private var lastCheck = -1L
    private var scanFrom = 0L
    private var foregroundPackage: String? = null
    private var foregroundActivity: String? = null
    private var foregroundGame = false
    private var fullscreen = false

    fun situation(checkForInterruption: Boolean = true, ignoreInbox: Boolean = false): VisitSituation {
        val unlocked = context.getSystemService(PowerManager::class.java).isInteractive &&
            !context.getSystemService(KeyguardManager::class.java).isKeyguardLocked
        val inbox = !ignoreInbox && (LaunchGate.foregroundActivities > 0 || FriendVisitsActivity.visible || VisitChatPresence.reading || VisitChatPresence.browsing)
        val call = visitAudioBusy(context)
        val overlayGame = inGame()
        if (checkForInterruption && unlocked && !inbox && !call && !overlayGame) scan()
        return VisitSituation(unlocked, inbox, call = call, fullscreen = fullscreen, game = overlayGame || foregroundGame)
    }

    fun isOtherAppFullscreenOrGame(): Boolean {
        val unlocked = context.getSystemService(PowerManager::class.java).isInteractive &&
            !context.getSystemService(KeyguardManager::class.java).isKeyguardLocked
        if (!unlocked || LaunchGate.foregroundActivities > 0 || inGame()) return false
        scan()
        return fullscreen || foregroundGame
    }

    private fun scan() {
        val elapsed = SystemClock.uptimeMillis()
        if (lastCheck >= 0 && elapsed - lastCheck < 200) return
        lastCheck = elapsed
        fullscreen = isFullscreen()
        if (!ForegroundAppTracker.hasUsageAccess(context)) {
            recordForeground(null, null)
            scanFrom = 0
            return
        }
        val now = System.currentTimeMillis()
        val from = if (scanFrom in 1..now) maxOf(scanFrom - 750, now - 1_800_000) else now - 1_800_000
        scanFrom = now
        runCatching {
            val events = context.getSystemService(UsageStatsManager::class.java).queryEvents(from, now + 1)
            if (events == null) {
                recordForeground(null, null)
                scanFrom = 0
                return
            }
            val event = UsageEvents.Event()
            var latest = foregroundPackage
            var activity = foregroundActivity
            while (events.getNextEvent(event)) {
                when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        latest = event.packageName
                        activity = event.className
                    }
                    UsageEvents.Event.ACTIVITY_PAUSED -> if (latest == event.packageName && activity == event.className) {
                        latest = null
                        activity = null
                    }
                }
            }
            recordForeground(latest, activity)
        }.onFailure {
            recordForeground(null, null)
            scanFrom = 0
        }
    }

    private fun recordForeground(packageName: String?, activityName: String?) {
        if (foregroundPackage == packageName && foregroundActivity == activityName) return
        foregroundPackage = packageName
        foregroundActivity = activityName
        foregroundGame = packageName != null && packageName != context.packageName && isGame(packageName, activityName)
    }

    private fun isGame(packageName: String, activityName: String?): Boolean {
        val gameEngineActivity = activityName?.let {
            it.startsWith("com.unity3d.") || it.startsWith("com.epicgames.") || it.startsWith("org.godotengine.")
        } == true
        if (gameEngineActivity) return true
        return runCatching {
            val app = context.packageManager.getApplicationInfo(packageName, 0)
            @Suppress("DEPRECATION")
            app.category == ApplicationInfo.CATEGORY_GAME || (app.flags and ApplicationInfo.FLAG_IS_GAME) != 0
        }.getOrDefault(false)
    }
}

internal fun visitAudioBusy(context: Context): Boolean =
    context.getSystemService(AudioManager::class.java).mode != AudioManager.MODE_NORMAL
