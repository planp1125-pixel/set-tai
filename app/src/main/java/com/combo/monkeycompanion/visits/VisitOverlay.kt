package com.combo.monkeycompanion.visits

import android.app.KeyguardManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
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
    private val inGame: () -> Boolean,
) {
    private data class Delivery(val peer: VisitPeer, val message: VisitMessage)

    private val client = VisitClient(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val screen = VisitScreenProbe(context, inGame)
    private val dismissedThrough = mutableMapOf<String, Long>()
    private var waiting: Delivery? = null
    private var active: Delivery? = null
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

    private fun tick() {
        if (!client.overlayEnabled || !client.registered) {
            hide()
            return
        }
        val situation = screen.situation(checkForeground = active != null || waiting != null)
        if (!situation.unlocked || situation.inboxOpen) {
            suspendVisit()
            if (situation.inboxOpen) {
                waiting = null
                nextPollAt = 0
            }
            showNothing()
            return
        }
        if (active == null && !checking && SystemClock.uptimeMillis() >= nextPollAt) {
            checking = true
            scope.launch {
                try {
                    checkInbox()
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    // A later poll can pick up the visit after the connection returns.
                } finally {
                    checking = false
                    nextPollAt = SystemClock.uptimeMillis() + 8_000
                }
            }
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

    private suspend fun checkInbox() {
        val unread = client.home().peers.filter { it.unread > 0 }
        dismissedThrough.keys.retainAll(unread.map { it.profile.handle }.toSet())
        val peer = unread.lastOrNull { it.latest > (dismissedThrough[it.profile.handle] ?: 0L) }
        val next = peer?.let {
            val history = client.history(it.profile.handle)
            history.messages.firstOrNull { message -> message.id == history.firstUnread }?.let { message ->
                Delivery(peer, message)
            }
        }
        if (!FriendVisitsActivity.visible && client.overlayEnabled) waiting = next
    }

    private fun canDraw(): Boolean = client.overlayEnabled && client.registered &&
        visitPresentation(true, screen.situation()) == VisitPresentation.VISIT

    private fun showVisitor(delivery: Delivery) {
        if (!canDraw()) return
        showNothing()
        val message = delivery.message
        val width = dp(276).coerceAtMost(context.resources.displayMetrics.widthPixels)
        val height = dp(265).coerceAtMost(context.resources.displayMetrics.heightPixels)
        val frame = FrameLayout(context)
        val actor = VisitActorView(context, message, delivery.peer.profile.displayName, allowed = ::canDraw, onSpoken = {
            if (active === delivery) {
                spoken = true
                scope.launch {
                    try {
                        client.read(delivery.peer.profile.handle, message.id)
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        // It remains unread on the server when acknowledgement fails.
                    }
                }
            }
        })
        actor.setActions(
            reply = {
                context.startActivity(Intent(context, FriendVisitsActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .putExtra(FriendVisitsActivity.EXTRA_PEER, delivery.peer.profile.handle)
                    .putExtra(FriendVisitsActivity.EXTRA_MESSAGE, message.id))
                finishVisit(delivery, skip = false)
            },
            heart = { sendHeart(delivery) },
            dismiss = { finishVisit(delivery, skip = true) }
        )
        frame.addView(actor, FrameLayout.LayoutParams(-1, -1))
        frame.addView(TextView(context).apply {
            text = "×"
            textSize = 21f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(70, 35, 24))
            contentDescription = "Dismiss visit"
            setOnClickListener { finishVisit(delivery, skip = true) }
        }, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP or Gravity.END))
        if (attach(frame, width, height, VisitPresentation.VISIT, true)) {
            active = delivery
            waiting = null
            spoken = false
        }
    }

    private fun sendHeart(delivery: Delivery) {
        if (sendingHeart) return
        sendingHeart = true
        scope.launch {
            try {
                client.send(delivery.peer.profile.handle, "", UUID.randomUUID().toString(), VisitKind.HEART)
                if (active === delivery) finishVisit(delivery, skip = false)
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

    private fun finishVisit(delivery: Delivery, skip: Boolean) {
        if (skip) dismissedThrough[delivery.peer.profile.handle] = delivery.peer.latest
        active = null
        spoken = false
        showNothing()
        nextPollAt = SystemClock.uptimeMillis() + 1_500
    }

    private fun suspendVisit() {
        val delivery = active ?: return
        if (!spoken) waiting = delivery
        active = null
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

/**
 * Other apps do not expose a reliable fullscreen/game signal to an Android overlay. Automatic
 * visitors are limited to the confirmed launcher. Calls win over that check, including VoIP.
 */
private class VisitScreenProbe(private val context: Context, private val inGame: () -> Boolean) {
    private var lastCheck = -1L
    private var scanFrom = 0L
    private var foreground: String? = null
    private var home: String? = null
    private var usageGranted = false
    private var fullscreen = false

    fun situation(checkForeground: Boolean = true): VisitSituation {
        val unlocked = context.getSystemService(PowerManager::class.java).isInteractive &&
            !context.getSystemService(KeyguardManager::class.java).isKeyguardLocked
        val call = visitAudioBusy(context)
        if (checkForeground && unlocked && !call && !FriendVisitsActivity.visible) scan()
        return VisitSituation(unlocked, FriendVisitsActivity.visible, call = call, fullscreen = fullscreen, game = inGame(),
            safeForeground = checkForeground && usageGranted && home != null && foreground == home)
    }

    private fun scan() {
        val elapsed = SystemClock.uptimeMillis()
        if (lastCheck >= 0 && elapsed - lastCheck < 200) return
        lastCheck = elapsed
        usageGranted = ForegroundAppTracker.hasUsageAccess(context)
        fullscreen = SettaiAccessibilityService.instance?.fullscreen() == true
        if (!usageGranted) {
            foreground = null
            scanFrom = 0
            return
        }
        if (home == null) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            home = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo?.packageName?.takeUnless { it == "android" }
        }
        val now = System.currentTimeMillis()
        val from = scanFrom.takeIf { it in 1..now } ?: (now - 1_800_000)
        scanFrom = now
        runCatching {
            val events = context.getSystemService(UsageStatsManager::class.java).queryEvents(from, now + 1)
            if (events == null) {
                foreground = null
                return
            }
            val event = UsageEvents.Event()
            while (events.getNextEvent(event)) {
                when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> foreground = event.packageName
                    UsageEvents.Event.ACTIVITY_PAUSED -> if (foreground == event.packageName) foreground = null
                }
            }
        }.onFailure { foreground = null; scanFrom = 0 }
    }
}

internal fun visitAudioBusy(context: Context): Boolean =
    context.getSystemService(AudioManager::class.java).mode != AudioManager.MODE_NORMAL
