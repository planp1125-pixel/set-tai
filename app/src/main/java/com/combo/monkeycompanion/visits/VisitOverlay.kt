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
    private val handledLegacy = linkedSetOf<Long>()
    private val returnReceipts = client.pendingReturns().toMutableSet()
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
    private var nextPollAt = 0L
    private var checking = false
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
        val notifications = !situation.unlocked || !client.overlayEnabled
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
            VisitPresentation.VISIT -> if (active == null) {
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
                flushReturns()
                refreshOutgoing()
                if (lookForVisitors && active == null) checkInbox()
                val home = client.syncChats()
                val connected = home.peers.mapTo(hashSetOf()) { it.profile.handle }
                queue = queue.filter { it.message.sender in connected }
                val visitor = active?.firstOrNull()?.message?.sender
                if (visitor != null && visitor !in connected) dropActiveVisit()
                val total = home.peers.sumOf { it.unread }
                if (total > unread && !lookForVisitors && active == null) leftEnvelope = true
                unread = total
                if (total != lastUnreadShown) {
                    lastUnreadShown = total
                    unreadChanged(total)
                }
                if (notify) client.notifyUnread(home)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                // A later poll can pick up the visit or acknowledge its return after reconnecting.
            } finally {
                checking = false
                nextPollAt = SystemClock.uptimeMillis() + if (outgoing.isNotEmpty() || returnReceipts.isNotEmpty()) 2_500L else 5_000L
            }
        }
    }

    private suspend fun flushReturns() {
        for (id in returnReceipts.take(4)) {
            try {
                client.returnVisit(id)
            } catch (failure: VisitServerException) {
                if (failure.status != 404) throw failure
            }
            returnReceipts.remove(id)
            client.savePendingReturns(returnReceipts)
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
            queue = incoming.filter { it.message.id !in handledLegacy && it.message.id !in returnReceipts }
        }
    }

    private fun canDraw(): Boolean = client.overlayEnabled && client.registered && !popupOpen() &&
        visitPresentation(true, screen.situation()) == VisitPresentation.VISIT

    fun canReplay(): Boolean =
        visitPresentation(true, screen.situation(ignoreInbox = true)) == VisitPresentation.VISIT

    private fun showVisitor(delivery: List<FloatingVisit>) {
        val first = delivery.first()
        if (!canDraw() || first.message.sender in client.locallyBlocked()) return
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
        frame.addView(TextView(context).apply {
            text = "×"
            textSize = 21f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(160, 92, 67))
            contentDescription = "Dismiss visit"
            setOnClickListener { leaveVisit(delivery) }
        }, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP or Gravity.END))
        frame.addView(TextView(context).apply {
            text = "⋯"
            textSize = 21f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(160, 92, 67))
            contentDescription = "Friend options"
            setOnClickListener { leaveVisit(delivery) { openSafety(message.sender) } }
        }, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP or Gravity.START))
        if (attach(frame, width, height, VisitPresentation.VISIT, true)) {
            active = delivery
            actor = visitor
            val ids = delivery.mapTo(hashSetOf()) { it.message.id }
            queue = queue.filterNot { it.message.id in ids }
        }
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
        for (visit in delivery) {
            returnReceipts += visit.message.id
            if (!visit.journey) handledLegacy += visit.message.id
        }
        while (handledLegacy.size > 120) handledLegacy.remove(handledLegacy.first())
        client.savePendingReturns(returnReceipts)
        val after = afterDeparture
        active = null
        actor = null
        afterDeparture = null
        leftEnvelope = after == null
        nextPollAt = 0
        showNothing()
        after?.invoke()
    }

    private fun dropActiveVisit() {
        active = null
        actor = null
        afterDeparture = null
        showNothing()
    }

    private fun suspendVisit() {
        val delivery = active ?: return
        queue = delivery + queue
        active = null
        actor = null
        afterDeparture = null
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
            if (!touchable) alpha = 0.75f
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
        val inbox = !ignoreInbox && (FriendVisitsActivity.visible || VisitChatPresence.reading)
        val call = visitAudioBusy(context)
        val overlayGame = inGame()
        if (checkForInterruption && unlocked && !inbox && !call && !overlayGame) scan()
        return VisitSituation(unlocked, inbox, call = call, fullscreen = fullscreen, game = overlayGame || foregroundGame)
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
