package com.combo.monkeycompanion.visits

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.combo.monkeycompanion.R
import com.combo.monkeycompanion.overlay.MonkeyOverlayService
import com.combo.monkeycompanion.powers.LaunchGate
import android.app.KeyguardManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal object VisitNotifications {
    private const val channel = "settai_friend_messages"
    private const val jobId = 41903

    fun schedule(context: Context) {
        val jobs = context.getSystemService(JobScheduler::class.java)
        if (jobs.getPendingJob(jobId) != null) return
        jobs.schedule(JobInfo.Builder(jobId, ComponentName(context, VisitMessageJob::class.java))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(15 * 60_000L).setPersisted(true).build())
    }

    /** v10.124 Delete my account: stop the message check and remove every friend notification. */
    fun forgetAll(context: Context) {
        context.getSystemService(JobScheduler::class.java).cancel(jobId)
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.activeNotifications.filter { it.id == jobId }.forEach { manager.cancel(it.tag, it.id) }
    }

    fun clear(context: Context, peer: String) {
        context.getSystemService(NotificationManager::class.java).cancel(peer, jobId)
    }

    fun clearRequest(context: Context, id: Long) {
        context.getSystemService(NotificationManager::class.java).cancel("request:$id", jobId)
    }

    fun canPostMessages(context: Context): Boolean {
        val power = context.getSystemService(PowerManager::class.java)
        val unlocked = power.isInteractive && !context.getSystemService(KeyguardManager::class.java).isKeyguardLocked
        return !unlocked || (LaunchGate.foregroundActivities == 0 && !VisitChatPresence.reading)
    }

    /** v10.57: "Anu wants to be friends" — opens the Activity page to accept or decline. */
    fun postRequest(context: Context, request: VisitRequest): Boolean {
        val notifications = context.getSystemService(NotificationManager::class.java)
        if (!notifications.areNotificationsEnabled()) return false
        notifications.createNotificationChannel(NotificationChannel(channel, "Friend messages", NotificationManager.IMPORTANCE_DEFAULT))
        val intent = Intent(context, FriendVisitsActivity::class.java)
            .setData(android.net.Uri.fromParts("settai-request", request.id.toString(), null))
            .putExtra(FriendVisitsActivity.EXTRA_SECTION, "activity")
        val open = PendingIntent.getActivity(context, 1, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        notifications.notify("request:${request.id}", jobId, NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.mipmap.ic_launcher_monochrome)
            .setContentTitle("${request.profile.displayName} wants to be friends")
            .setContentText("Tap to accept or decline")
            .setContentIntent(open).setAutoCancel(true).setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL).build())
        return true
    }

    fun post(context: Context, peer: VisitPeer): Boolean {
        val notifications = context.getSystemService(NotificationManager::class.java)
        if (!notifications.areNotificationsEnabled()) return false
        notifications.createNotificationChannel(NotificationChannel(channel, "Friend messages", NotificationManager.IMPORTANCE_DEFAULT))
        val handle = peer.profile.handle
        val intent = Intent(context, FriendVisitsActivity::class.java)
            .setData(android.net.Uri.fromParts("settai-chat", handle, null))
            .putExtra(FriendVisitsActivity.EXTRA_PEER, handle)
        val open = PendingIntent.getActivity(context, handle.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.mipmap.ic_launcher_monochrome).setContentTitle(peer.profile.displayName)
            .setContentText(if (peer.unread == 1) "New PopPal message" else "${peer.unread} new PopPal messages")
            .setContentIntent(open).setAutoCancel(true).setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
        if (VisitClient(context).overlayEnabled && Settings.canDrawOverlays(context)) {
            val showIntent = Intent(context, VisitShowOnScreenActivity::class.java)
                .setData(android.net.Uri.fromParts("settai-show", handle, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                .putExtra(VisitNotificationActionReceiver.EXTRA_PEER, handle)
            val showPending = PendingIntent.getActivity(
                context,
                ("show:$handle").hashCode(),
                showIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            builder.addAction(0, "Show on screen", showPending)
        }
        builder.addAction(0, "Open chat", open)
        notifications.notify(handle, jobId, builder.build())
        return true
    }
}

/** Invisible 10ms trampoline so tapping "Show on screen" auto-closes the notification shade and unlocks if locked. */
class VisitShowOnScreenActivity : android.app.Activity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        val app = applicationContext
        val peer = intent?.getStringExtra(VisitNotificationActionReceiver.EXTRA_PEER)
        if (!peer.isNullOrBlank()) {
            runCatching { VisitClient(app).requeueForOverlaySync(peer) }
            VisitNotifications.clear(app, peer)
        }
        finish()
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            if (MonkeyOverlayService.running) {
                MonkeyOverlayService.wakeFriendVisits()
            } else {
                FriendVisitService.wake(app)
            }
        }, 250L)
    }
}

/** Handles notification action buttons without opening the full app. */
class VisitNotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SHOW_ON_SCREEN) return
        val peer = intent.getStringExtra(EXTRA_PEER)
        if (!peer.isNullOrBlank()) {
            runCatching { VisitClient(context).requeueForOverlaySync(peer) }
            VisitNotifications.clear(context, peer)
        }
        if (MonkeyOverlayService.running) {
            MonkeyOverlayService.wakeFriendVisits()
        } else {
            FriendVisitService.wake(context)
        }
    }

    companion object {
        internal const val ACTION_SHOW_ON_SCREEN = "com.combo.monkeycompanion.VISIT_SHOW_ON_SCREEN"
        internal const val EXTRA_PEER = "visit_peer"
    }
}

/** Periodic delivery when there is no overlay process polling. Android controls the schedule. */
class VisitMessageJob : JobService() {
    private var pending: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val client = VisitClient(this)
        if (!client.registered) return false
        if (MonkeyOverlayService.running && client.overlayEnabled &&
            getSystemService(PowerManager::class.java).isInteractive) return false
        pending = CoroutineScope(Dispatchers.Main.immediate).launch {
            var retry = false
            try {
                val home = client.syncChats()
                if (VisitNotifications.canPostMessages(this@VisitMessageJob)) {
                    client.notifyUnread(home, keepForOverlay = false)
                }
                client.notifyRequests()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                retry = true
            }
            jobFinished(params, retry)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        pending?.cancel()
        pending = null
        return true
    }
}
