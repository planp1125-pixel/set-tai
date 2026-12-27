package com.combo.monkeycompanion.visits

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.ContextThemeWrapper
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.combo.monkeycompanion.R
import com.combo.monkeycompanion.overlay.MonkeyOverlayService

/**
 * Lightweight visit-only overlay service.
 * Runs ONLY while a friend's character is actively visiting when the user's own floating companion
 * is off, then shuts itself down immediately so idle battery usage is zero.
 */
class FriendVisitService : Service() {
    private var visits: VisitOverlay? = null
    private var screenReceiverOn = false
    private val handler = Handler(Looper.getMainLooper())
    private val maxLifetime = Runnable { stopSelf() }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) {
                visits?.screenOff()
                stopSelf()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        running = true
        promoteToForeground()
        if (MonkeyOverlayService.running || !Settings.canDrawOverlays(this) || !VisitClient(this).overlayEnabled) {
            stopSelf()
            return
        }
        val uiContext = ContextThemeWrapper(this, android.R.style.Theme_Material_Light_NoActionBar)
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        visits = VisitOverlay(
            context = uiContext,
            windows = wm,
            inGame = { false },
            isFullscreen = { false },
            depart = { false },
            returnHome = {},
            openChat = { peer -> openFriendChat(peer, safety = false) },
            openSafety = { peer -> openFriendChat(peer, safety = true) },
            unreadChanged = {},
            popupOpen = { false },
            visitOnly = true,
            onIdle = { stopSelf() },
        )
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        screenReceiverOn = true
        scheduleSafetyTimeout()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP ||
            MonkeyOverlayService.running ||
            !Settings.canDrawOverlays(this) ||
            !VisitClient(this).overlayEnabled
        ) {
            stopSelf()
            return START_NOT_STICKY
        }
        scheduleSafetyTimeout()
        visits?.wakeNow()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacks(maxLifetime)
        if (screenReceiverOn) {
            runCatching { unregisterReceiver(screenReceiver) }
            screenReceiverOn = false
        }
        visits?.close()
        visits = null
        super.onDestroy()
    }

    private fun scheduleSafetyTimeout() {
        handler.removeCallbacks(maxLifetime)
        handler.postDelayed(maxLifetime, MAX_LIFETIME_MS)
    }

    private fun promoteToForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Friend visits", NotificationManager.IMPORTANCE_MIN).apply {
                setShowBadge(false)
            }
        )
        val notif: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_monochrome)
            .setContentTitle("Friend visiting")
            .setContentText("A friend stopped by on your screen")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setSilent(true)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            runCatching {
                startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            }.onFailure {
                runCatching { startForeground(NOTIF_ID, notif) }
            }
        } else {
            runCatching { startForeground(NOTIF_ID, notif) }
        }
    }

    private fun openFriendChat(peer: String?, safety: Boolean) {
        val intent = Intent(this, FriendVisitsActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (peer != null) putExtra(FriendVisitsActivity.EXTRA_PEER, peer)
            if (safety) putExtra(FriendVisitsActivity.EXTRA_SECTION, "safety")
        }
        runCatching { startActivity(intent) }
        stopSelf()
    }

    companion object {
        private const val CHANNEL_ID = "settai_visit_overlay"
        private const val NOTIF_ID = 43
        private const val MAX_LIFETIME_MS = 120_000L
        private const val ACTION_WAKE = "com.combo.monkeycompanion.VISIT_WAKE"
        private const val ACTION_STOP = "com.combo.monkeycompanion.VISIT_STOP"

        @Volatile
        var running = false
            private set

        /** Starts or wakes the temporary visit-only overlay. Returns false if the OS blocked it. */
        fun wake(context: Context): Boolean {
            if (MonkeyOverlayService.running) return false
            if (!Settings.canDrawOverlays(context)) return false
            if (!VisitClient(context).overlayEnabled) return false
            val app = context.applicationContext
            val intent = Intent(app, FriendVisitService::class.java).setAction(ACTION_WAKE)
            return runCatching {
                ContextCompat.startForegroundService(app, intent)
                true
            }.getOrDefault(false)
        }

        fun stop(context: Context) {
            if (!running) return
            runCatching {
                context.applicationContext.stopService(Intent(context.applicationContext, FriendVisitService::class.java))
            }
        }
    }
}
