package com.combo.monkeycompanion.visits

import android.content.Context
import com.combo.monkeycompanion.overlay.MonkeyOverlayService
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
 * then fetches messages/requests over the authenticated Friend Visits HTTPS channel.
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
        MonkeyOverlayService.wakeFriendVisits()
        val client = VisitClient(app)
        if (!client.registered) return
        VisitPush.scope.launch {
            try {
                val home = client.syncChats()
                if (VisitNotifications.canPostMessages(app)) client.notifyUnread(home)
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
