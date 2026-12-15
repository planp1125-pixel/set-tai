package com.combo.monkeycompanion.visits

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.PowerManager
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
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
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
        val open = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        notifications.notify(handle, jobId, NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.mipmap.ic_launcher_monochrome).setContentTitle(peer.profile.displayName)
            .setContentText(if (peer.unread == 1) "New Settai message" else "${peer.unread} new Settai messages")
            .setContentIntent(open).setAutoCancel(true).setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE).build())
        return true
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
                if (VisitNotifications.canPostMessages(this@VisitMessageJob)) client.notifyUnread(home)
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
