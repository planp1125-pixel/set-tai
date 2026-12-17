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
import android.os.PowerManager
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import com.combo.monkeycompanion.agent.ForegroundAppTracker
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
) {
    private val client = VisitClient(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val screen = VisitScreenProbe(context, inGame, isFullscreen)
    private val outgoing = linkedMapOf<Long, Long>()
    private var queue = emptyList<FloatingVisit>()
    private var active: List<FloatingVisit>? = null
    private var unread = 0
    private var lastUnreadShown = -1
    private var leftEnvelope = false
    private var actor: VisitActorView? = null
    private var afterDeparture: (() -> Unit)? = null
    private var window: View? = null
    private var presentation = VisitPresentation.HIDDEN
    private var lastRequestCheck = 0L
    private var nextPollAt = 0L
    private var checking = false
    private var claiming = false
    private var sendingHeart = false

    init {
        scope.launch {
            while (true) {
                tick()
                delay(if (client.overlayEnabled && client.registered) 250L else 2_000L)
            }
        }
    }

    fun noteOutgoing(id: Long) {
        if (!client.overlayEnabled || id in outgoing || outgoing.size >= 30) return
        if (outgoing.isEmpty() && !depart()) return
        outgoing[id] = SystemClock.elapsedRealtime() + 120_000L
        nextPollAt = 0
    }

    private fun tick() {
        val wasAway = outgoing.isNotEmpty()
        outgoing.values.removeAll { it <= SystemClock.elapsedRealtime() }
        if (wasAway && outgoing.isEmpty()) returnHome()
        if (!client.registered) {
            hide()
            return
        }
        if (!client.overlayEnabled && outgoing.isNotEmpty()) {
            outgoing.clear()
            returnHome()
        }
        val blocked = client.locallyBlocked()
        if (blocked.isNotEmpty()) {
            queue = queue.filterNot { it.message.sender in blocked }
            val visitor = active?.firstOrNull()?.message?.sender
            if (visitor != null && visitor in blocked) dropActiveVisit()
        }
        val hasEnvelope = leftEnvelope && unread > 0
        val situation = screen.situation(checkForInterruption = active != null || queue.isNotEmpty() || hasEnvelope)
        val inbox = situation.inboxOpen || popupOpen()
        val notifications = !situation.unlocked || (!inbox && !client.overlayEnabled)
        pollIfDue(lookForVisitors = !notifications && !inbox && active == null, notify = notifications)
        if (notifications || inbox) {
            suspendVisit()
            if (inbox) queue = emptyList()
            showNothing()
            return
        }
        when (visitPresentation(active != null || queue.isNotEmpty() || hasEnvelope, situation)) {
            VisitPresentation.HIDDEN -> if (leftEnvelope && unread > 0) envelope(touchable = true) else showNothing()
            VisitPresentation.KNOCK -> {
                suspendVisit()
                envelope(touchable = false)
            }
            VisitPresentation.VISIT -> if (active == null && !claiming) {
                val batch = nextVisitBatch(queue, System.currentTimeMillis())
                if (batch.isNotEmpty()) showVisitor(batch)
                else if (leftEnvelope && unread > 0) envelope(touchable = true)
                else showNothing()
            }
        }
    }

    private fun pollIfDue(lookForVisitors: Boolean, notify: Boolean) {
        if (checking || SystemClock.uptimeMillis() < nextPollAt) return
        checking = true
        scope.launch {
            try {
                val home = client.syncChats()
                refreshOutgoing()
                val current = screen.situation(checkForInterruption = false)
                if (lookForVisitors && active == null && current.unlocked && !current.inboxOpen && !popupOpen()) checkInbox()
                if (!VisitChatPresence.browsing && !VisitChatPresence.mainBanner && !popupOpen() && LaunchGate.foregroundActivities > 0 &&
                    screen.situation(checkForInterruption = false).unlocked) {
                    client.presentInApp(home)?.let {
                        Toast.makeText(context, "New Settai message from ${it.profile.displayName}", Toast.LENGTH_SHORT).show()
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
                if (notify) client.notifyUnread(home)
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
                nextPollAt = SystemClock.uptimeMillis() + if (outgoing.isNotEmpty()) 2_500L else 5_000L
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
        val incoming = client.floatingVisits()
        if (client.overlayEnabled && active == null) {
            queue = client.pendingOverlay(incoming)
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
        scope.launch {
            var delivery = emptyList<FloatingVisit>()
            var attached = false
            try {
                val text = batch.joinToString("\n") { it.message.text }
                val end = maxOf(VisitScript(text).goodbyeAt, VisitScript.WALK_MS + 6_200)
                val timeout = end + VisitScript.GOODBYE_MS + VisitScript.WALK_MS + 5_000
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
            }
        }
    }

    private fun drawVisitor(delivery: List<FloatingVisit>): Boolean {
        val first = delivery.first()
        showNothing()
        val message = if (delivery.size == 1) first.message else first.message.copy(
            text = delivery.joinToString("\n") { it.message.text }
        )
        val width = dp(if (message.kind == VisitKind.CRACK) 340 else 276).coerceAtMost(context.resources.displayMetrics.widthPixels)
        val height = dp(265).coerceAtMost(context.resources.displayMetrics.heightPixels)
        val frame = FrameLayout(context)
        val visitor = VisitActorView(context, message, first.senderName, allowed = ::canDraw, onDeparted = {
            if (active === delivery) finishVisit(delivery)
        })
        visitor.setActions(
            reply = { leaveVisit(delivery) { openChat(message.sender) } },
            heart = { sendHeart(delivery) },
            dismiss = { leaveVisit(delivery) }
        )
        frame.addView(visitor, FrameLayout.LayoutParams(-1, -1))
        // v10.56: no floating × / ⋯ beside the visitor (they looked detached): swipe it away to dismiss,
        // tap to reply, long-press for a heart; Block / Report live in the friend's ⋮ menu in the chat.
        if (attach(frame, width, height, VisitPresentation.VISIT, true)) {
            active = delivery
            actor = visitor
            val ids = delivery.mapTo(hashSetOf()) { it.message.id }
            queue = queue.filterNot { it.message.id in ids }
            return true
        }
        return false
    }

    private fun sendHeart(delivery: List<FloatingVisit>) {
        if (sendingHeart) return
        sendingHeart = true
        scope.launch {
            try {
                client.send(delivery.first().message.sender, "", UUID.randomUUID().toString(), VisitKind.HEART)
                if (active === delivery) leaveVisit(delivery)
                Toast.makeText(context, "Heart sent", Toast.LENGTH_SHORT).show()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                Toast.makeText(context, "Couldn’t send the heart", Toast.LENGTH_SHORT).show()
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
        scope.launch { client.finishOverlay(delivery.map { it.message.id }, missed = after == null) }
        active = null
        actor = null
        afterDeparture = null
        leftEnvelope = after == null
        nextPollAt = 0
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
        if (missed) leftEnvelope = true
        nextPollAt = 0
    }

    private var envelopeTouchable = false

    private fun envelope(touchable: Boolean) {
        if (presentation == VisitPresentation.KNOCK && envelopeTouchable == touchable) return
        showNothing()
        val tab = TextView(context).apply {
            text = "✉"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.rgb(126, 51, 64))
                cornerRadius = dp(12).toFloat()
            }
            contentDescription = "Unread friend messages"
            if (touchable) setOnClickListener { openChat(null) }
        }
        envelopeTouchable = touchable
        attach(tab, dp(36), dp(40), VisitPresentation.KNOCK, touchable)
    }

    private fun attach(view: View, width: Int, height: Int, mode: VisitPresentation, touchable: Boolean): Boolean {
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        val params = WindowManager.LayoutParams(width, height, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags or if (touchable) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
            title = if (touchable) "Friend visit" else "Friend visit waiting"
            if (!touchable) com.combo.monkeycompanion.overlay.OverlayPassThrough.applyIfNotTouchable(context, this, 0.75f)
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
