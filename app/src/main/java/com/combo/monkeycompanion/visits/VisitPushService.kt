package com.combo.monkeycompanion.visits

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import com.combo.monkeycompanion.overlay.MonkeyOverlayService
import com.combo.monkeycompanion.powers.LaunchGate
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * v10.86: receives private data-only FCM wake-up pings (no message text ever passes through FCM),
 * then wakes VisitOverlay (via MonkeyOverlayService or lightweight FriendVisitService on an unlocked
 * screen) or posts a private notification.
 */
class VisitPushService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        if (token.isBlank()) return
        val app = applicationContext
        VisitPush.scope.launch {
            runCatching { VisitClient(app).registerPushToken(token) }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        val app = applicationContext
        val client = VisitClient(app)
        if (!client.registered) return
        val power = app.getSystemService(PowerManager::class.java)
        val keyguard = app.getSystemService(KeyguardManager::class.java)
        val unlocked = power.isInteractive && !keyguard.isKeyguardLocked
        val companionOverlay = MonkeyOverlayService.running && client.overlayEnabled
        var visitOnlyStarted = false
        if (companionOverlay) {
            MonkeyOverlayService.wakeFriendVisits()
        } else if (client.overlayEnabled &&
            Settings.canDrawOverlays(app) &&
            unlocked &&
            LaunchGate.foregroundActivities == 0 &&
            !FriendVisitsActivity.visible &&
            !VisitChatPresence.reading
        ) {
            visitOnlyStarted = FriendVisitService.wake(app)
        }
        val overlayWillDeliver = (companionOverlay && unlocked) || visitOnlyStarted
        VisitPush.scope.launch {
            try {
                // When an overlay (full companion or visit-only) is delivering on an unlocked screen,
                // do not claim messages as NOTIFICATION or it steals the visit.
                // When locked or overlay is off, post the notification with Show on screen / Open chat
                // so the user decides whether to replay as a PopPal overlay or open in the app.
                if (!overlayWillDeliver) {
                    val home = client.syncChats()
                    if (VisitNotifications.canPostMessages(app)) {
                        client.notifyUnread(home, keepForOverlay = false)
                    }
                }
                client.notifyRequests()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                // Existing VisitOverlay polling and VisitMessageJob remain as fallback.
            }
        }
    }
}

internal object VisitPush {
    internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Safely fetches and registers the current FCM token (no-op when Firebase is not configured). */
    fun syncToken(context: Context) {
        val app = context.applicationContext
        runCatching {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                if (!token.isNullOrBlank()) {
                    scope.launch {
                        runCatching { VisitClient(app).registerPushToken(token) }
                    }
                }
            }
        }
    }
}
