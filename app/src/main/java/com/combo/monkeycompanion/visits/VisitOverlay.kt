package com.combo.monkeycompanion.visits

import android.app.KeyguardManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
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
import com.combo.monkeycompanion.agent.SettaiAccessibilityService
import com.combo.monkeycompanion.ui.SettaiDesignActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

/** Owned by the foreground overlay service. Unknown screen modes can only receive a silent edge knock. */
internal class VisitOverlay(
    private val context: Context,
    private val windows: WindowManager,
    inGame: () -> Boolean,
    systemBarsVisible: () -> Boolean,
    private val depart: () -> Boolean,
    private val returnHome: () -> Unit,
) {
    private val client = VisitClient(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val screen = VisitScreenProbe(context, inGame, systemBarsVisible)
    private val handledLegacy = linkedSetOf<Long>()
    private val returnReceipts = client.pendingReturns().toMutableSet()
    private val outgoing = linkedMapOf<Long, Long>()
    private var waiting: FloatingVisit? = null
    private var active: FloatingVisit? = null
    private var actor: VisitActorView? = null
    private var afterDeparture: (() -> Unit)? = null
    private var spoken = false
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
        if (!client.overlayEnabled || !client.registered) {
            if (outgoing.isNotEmpty()) {
                outgoing.clear()
                returnHome()
            }
            hide()
            return
        }
        val situation = screen.situation(checkForeground = active != null || waiting != null)
        pollIfDue(lookForVisitors = situation.unlocked && !situation.inboxOpen && active == null)
        if (!situation.unlocked || situation.inboxOpen) {
            suspendVisit()
            if (situation.inboxOpen) waiting = null
            showNothing()
            return
        }
        when (visitPresentation(active != null || waiting != null, situation)) {
            VisitPresentation.HIDDEN -> showNothing()
            VisitPresentation.KNOCK -> {
                suspendVisit()
                if (waiting != null) knock() else showNothing()
            }
            VisitPresentation.VISIT -> if (active == null) waiting?.let(::showVisitor)
        }
    }

    private fun pollIfDue(lookForVisitors: Boolean) {
        if (checking || SystemClock.uptimeMillis() < nextPollAt ||
            (!lookForVisitors && outgoing.isEmpty() && returnReceipts.isEmpty())) return
        checking = true
        scope.launch {
            try {
                flushReturns()
                refreshOutgoing()
                if (lookForVisitors && active == null) checkInbox()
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
        if (!FriendVisitsActivity.visible && client.overlayEnabled && active == null) {
            waiting = incoming.firstOrNull { it.message.id !in handledLegacy && it.message.id !in returnReceipts }
        }
    }

    private fun canDraw(): Boolean = client.overlayEnabled && client.registered &&
        visitPresentation(true, screen.situation()) == VisitPresentation.VISIT

    private fun showVisitor(delivery: FloatingVisit) {
        if (!canDraw()) return
        showNothing()
        val message = delivery.message
        val width = dp(276).coerceAtMost(context.resources.displayMetrics.widthPixels)
        val height = dp(265).coerceAtMost(context.resources.displayMetrics.heightPixels)
        val frame = FrameLayout(context)
        val visitor = VisitActorView(context, message, delivery.senderName, allowed = ::canDraw, onSpoken = {
            if (active === delivery) {
                spoken = true
                scope.launch {
                    try {
                        client.read(message.sender, message.id)
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        // An unacknowledged message stays available in the inbox.
                    }
                }
            }
        }, onDeparted = {
            if (active === delivery) finishVisit(delivery)
        })
        visitor.setActions(
            reply = {
                leaveVisit(delivery) {
                    context.startActivity(Intent(context, FriendVisitsActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        .putExtra(FriendVisitsActivity.EXTRA_PEER, message.sender)
                        .putExtra(FriendVisitsActivity.EXTRA_MESSAGE, message.id))
                }
            },
            heart = { sendHeart(delivery) },
            dismiss = { leaveVisit(delivery) }
        )
        frame.addView(visitor, FrameLayout.LayoutParams(-1, -1))
        frame.addView(TextView(context).apply {
            text = "×"
            textSize = 21f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(70, 35, 24))
            contentDescription = "Dismiss visit"
            setOnClickListener { leaveVisit(delivery) }
        }, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP or Gravity.END))
        if (attach(frame, width, height, VisitPresentation.VISIT, true)) {
            active = delivery
            actor = visitor
            waiting = null
            spoken = false
        }
    }

    private fun sendHeart(delivery: FloatingVisit) {
        if (sendingHeart) return
        sendingHeart = true
        scope.launch {
            try {
                client.send(delivery.message.sender, "", UUID.randomUUID().toString(), VisitKind.HEART)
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

    private fun leaveVisit(delivery: FloatingVisit, after: (() -> Unit)? = null) {
        if (active !== delivery) return
        if (after != null) afterDeparture = after
        actor?.sayGoodbye()
    }

    private fun finishVisit(delivery: FloatingVisit) {
        if (delivery.journey) {
            returnReceipts += delivery.message.id
            client.savePendingReturns(returnReceipts)
        } else {
            handledLegacy += delivery.message.id
            if (handledLegacy.size > 120) handledLegacy.remove(handledLegacy.first())
        }
        val after = afterDeparture
        active = null
        actor = null
        afterDeparture = null
        spoken = false
        nextPollAt = 0
        try {
            // The visible overlay still permits an explicitly requested reply to open on Android 15+.
            after?.invoke()
        } finally {
            showNothing()
        }
    }

    private fun suspendVisit() {
        val delivery = active ?: return
        if (!spoken || delivery.journey) waiting = delivery
        active = null
        actor = null
        afterDeparture = null
        spoken = false
    }

    private fun knock() {
        if (presentation == VisitPresentation.KNOCK) return
        showNothing()
        val tab = View(context).apply {
            background = GradientDrawable().apply {
                setColor(Color.rgb(200, 120, 69))
                cornerRadius = dp(8).toFloat()
            }
            alpha = 0.82f
        }
        if (attach(tab, dp(8), dp(38), VisitPresentation.KNOCK, false)) {
            tab.animate().translationX(dp(4).toFloat()).setDuration(140).withEndAction {
                tab.animate().translationX(0f).setDuration(220).start()
            }.start()
        }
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
        windows.removeViewImmediate(view)
    }

    fun hide() {
        suspendVisit()
        showNothing()
    }

    fun close() {
        scope.cancel()
        hide()
    }
}

/** Visits use a conservative foreground check so full-screen or unclassified apps only get a knock. */
private class VisitScreenProbe(
    private val context: Context,
    private val inGame: () -> Boolean,
    private val systemBarsVisible: () -> Boolean,
) {
    private var lastCheck = -1L
    private var scanFrom = 0L
    private var foregroundPackage: String? = null
    private var foregroundActivity: String? = null
    private var launcherPackage: String? = null
    private var classification = VisitForeground.UNKNOWN
    private var classificationReadyAt = 0L
    private var fullscreen = false

    fun situation(checkForeground: Boolean = true): VisitSituation {
        val unlocked = context.getSystemService(PowerManager::class.java).isInteractive &&
            !context.getSystemService(KeyguardManager::class.java).isKeyguardLocked
        val inbox = FriendVisitsActivity.visible
        val call = visitAudioBusy(context)
        val game = inGame()
        val home = SettaiDesignActivity.visitHomeVisible
        if (checkForeground && unlocked && !inbox && !call && !game && !home) scan()
        val foreground = when {
            !checkForeground -> VisitForeground.UNKNOWN
            home -> VisitForeground.SETTAI_HOME
            SystemClock.uptimeMillis() < classificationReadyAt -> VisitForeground.UNKNOWN
            else -> classification
        }
        return VisitSituation(unlocked, inbox, call = call, fullscreen = !home && fullscreen, game = game,
            foreground = foreground, systemBarsVisible = foreground == VisitForeground.APP && systemBarsVisible())
    }

    private fun scan() {
        val elapsed = SystemClock.uptimeMillis()
        if (lastCheck >= 0 && elapsed - lastCheck < 200) return
        lastCheck = elapsed
        fullscreen = SettaiAccessibilityService.instance?.fullscreen() == true
        if (!ForegroundAppTracker.hasUsageAccess(context)) {
            recordForeground(null, null, elapsed)
            scanFrom = 0
            return
        }
        if (launcherPackage == null) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            launcherPackage = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo?.packageName?.takeUnless { it == "android" }
        }
        val now = System.currentTimeMillis()
        val from = if (scanFrom in 1..now) maxOf(scanFrom - 750, now - 1_800_000) else now - 1_800_000
        scanFrom = now
        runCatching {
            val events = context.getSystemService(UsageStatsManager::class.java).queryEvents(from, now + 1)
            if (events == null) {
                recordForeground(null, null, elapsed)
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
            recordForeground(latest, activity, elapsed)
        }.onFailure {
            recordForeground(null, null, elapsed)
            scanFrom = 0
        }
    }

    private fun recordForeground(packageName: String?, activityName: String?, elapsed: Long) {
        if (foregroundPackage == packageName && foregroundActivity == activityName) return
        foregroundPackage = packageName
        foregroundActivity = activityName
        classificationReadyAt = elapsed + 350
        classification = when (packageName) {
            null, context.packageName, "android", "com.android.systemui" -> VisitForeground.UNKNOWN
            launcherPackage -> VisitForeground.LAUNCHER
            else -> classifyApp(packageName, activityName)
        }
    }

    private fun classifyApp(packageName: String, activityName: String?): VisitForeground = runCatching {
        val app = context.packageManager.getApplicationInfo(packageName, 0)
        val gameEngineActivity = activityName?.let {
            it.startsWith("com.unity3d.") || it.startsWith("com.epicgames.") || it.startsWith("org.godotengine.")
        } ?: false
        if (app.category == ApplicationInfo.CATEGORY_GAME || (app.flags and ApplicationInfo.FLAG_IS_GAME) != 0 ||
            gameEngineActivity) VisitForeground.GAME else VisitForeground.APP
    }.getOrDefault(VisitForeground.UNKNOWN)
}

internal fun visitAudioBusy(context: Context): Boolean =
    context.getSystemService(AudioManager::class.java).mode != AudioManager.MODE_NORMAL
