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
import androidx.core.app.NotificationCompat
import com.combo.monkeycompanion.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime

/**
 * v10.108 friend rituals on the phone (rules in [StreakRules] / [GoodMorningRules]): streak reminders and milestone
 * celebrations after every chat sync, and the daily good-morning visit sent by [GoodMorningJob].
 */
internal object FriendRituals {
    private const val PREFS = "friend_rituals"
    private const val CHANNEL = "settai_friend_streaks"
    private const val NOTIFY_ID = 41906

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ---------------- streaks ----------------

    /** After a chat sync: an evening reminder before a streak ends, and a celebration at 7 / 30 / 100 / 365 days. */
    fun onHome(context: Context, home: VisitHome) {
        val p = prefs(context)
        val now = System.currentTimeMillis()
        val hour = LocalDateTime.now().hour
        val edit = p.edit()
        for (peer in home.peers) {
            val handle = peer.profile.handle; val name = peer.profile.displayName
            // v10.120.4 stars only: the day's exchange (the server's streak going up) earns a star; no streak notifications
            if (!FireStreak.SHOWN) {
                val before = p.getInt("fday:$handle", -1)
                if (before >= 0 && peer.streak > before) runCatching { Stars.friendDay(context, handle, name) }
                edit.putInt("fday:$handle", peer.streak)
                continue
            }
            StreakRules.reminder(handle, name, peer.streak, peer.streakEndsAt, now, hour, p.getLong("remind:$handle", 0L))?.let { r ->
                if (post(context, "streak:$handle", "🔥 Keep your streak with $name", StreakRules.reminderText(r), handle)) edit.putLong("remind:$handle", r.endsAt)
            }
            val last = p.getInt("celebrated:$handle", 0)
            StreakRules.milestone(peer.streak, last)?.let { days ->
                // the first sync after this update only catches up quietly (no 30 old celebrations at once)
                if (p.getBoolean("seen:$handle", false)) post(context, "milestone:$handle", "🎉 $days days with $name", StreakRules.milestoneText(name, days), handle)
            }
            edit.putInt("celebrated:$handle", StreakRules.celebratedAfter(peer.streak, last)).putBoolean("seen:$handle", true)
        }
        edit.apply()
    }

    private fun post(context: Context, tag: String, title: String, text: String, handle: String): Boolean {
        val notifications = context.getSystemService(NotificationManager::class.java)
        if (!notifications.areNotificationsEnabled()) return false
        notifications.createNotificationChannel(NotificationChannel(CHANNEL, "Friend streaks", NotificationManager.IMPORTANCE_DEFAULT))
        val intent = Intent(context, FriendVisitsActivity::class.java)
            .setData(android.net.Uri.fromParts("settai-chat", handle, null))
            .putExtra(FriendVisitsActivity.EXTRA_PEER, handle)
        val open = PendingIntent.getActivity(context, tag.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        notifications.notify(tag, NOTIFY_ID, NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher_monochrome).setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open).setAutoCancel(true).setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL).build())
        return true
    }

    // ---------------- good-morning visit ----------------

    fun plans(context: Context): List<GoodMorningPlan> {
        val raw = prefs(context).getString("good_morning", null) ?: return emptyList()
        return runCatching {
            val a = JSONArray(raw)
            List(a.length()) { i -> a.getJSONObject(i) }.map {
                GoodMorningPlan(it.getString("handle"), it.optString("name"), it.optBoolean("enabled", true),
                    it.optInt("minutes", GoodMorningRules.DEFAULT_MINUTES), it.optString("text"), it.optString("last"))
            }
        }.getOrDefault(emptyList())
    }

    fun plan(context: Context, handle: String): GoodMorningPlan? = plans(context).firstOrNull { it.handle == handle }

    private fun save(context: Context, plans: List<GoodMorningPlan>) {
        val a = JSONArray()
        plans.forEach { a.put(JSONObject().put("handle", it.handle).put("name", it.name).put("enabled", it.enabled)
            .put("minutes", it.minutes).put("text", it.text).put("last", it.lastSentDay)) }
        prefs(context).edit().putString("good_morning", a.toString()).apply()
    }

    /** Turn the good-morning visit to [handle] on (with its time and line) or off, and reschedule. */
    fun setPlan(context: Context, handle: String, name: String, enabled: Boolean, minutes: Int, text: String) {
        val others = plans(context).filterNot { it.handle == handle }
        val old = plan(context, handle)
        val next = if (enabled) others + GoodMorningPlan(handle, name, true, minutes, text.trim().take(200), old?.lastSentDay ?: "") else others
        save(context, next)
        schedule(context)
    }

    /** Forget a friend's plan (unfriended / blocked). */
    fun forget(context: Context, handle: String) { save(context, plans(context).filterNot { it.handle == handle }); schedule(context) }

    private fun today(): String = java.time.LocalDate.now().toString()
    private fun minuteOfDay(): Int = LocalDateTime.now().let { it.hour * 60 + it.minute }

    /** One job, at the next plan's time (Android may run it a little later in battery saving). */
    fun schedule(context: Context) {
        val jobs = context.getSystemService(JobScheduler::class.java)
        val wait = GoodMorningRules.minutesUntilNext(plans(context), today(), minuteOfDay())
        if (wait == null) { jobs.cancel(GoodMorningJob.JOB_ID); return }
        jobs.schedule(JobInfo.Builder(GoodMorningJob.JOB_ID, ComponentName(context, GoodMorningJob::class.java))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setMinimumLatency(wait * 60_000L)
            .setOverrideDeadline(wait * 60_000L + 20 * 60_000L)
            .setPersisted(true).build())
    }

    /** Sends every good-morning visit that is due now. Each friend gets one a day, whatever happens. */
    suspend fun sendDue(context: Context): Boolean {
        val client = VisitClient(context)
        if (!client.registered) return false
        val day = today(); val minute = minuteOfDay()
        var failed = false
        for (p in plans(context)) {
            if (!GoodMorningRules.due(p, day, minute)) continue
            try {
                client.send(p.handle, GoodMorningRules.message(p, day), GoodMorningRules.nonce(p.handle, day), VisitKind.TEXT)
                save(context, plans(context).map { if (it.handle == p.handle) it.copy(lastSentDay = day) else it })
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                failed = true   // offline or the friend left: try again on the next run (the same ID never sends twice)
            }
        }
        return failed
    }
}

/** Runs at the good-morning time: sends what's due, then books the next one. */
class GoodMorningJob : JobService() {
    private var pending: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        pending = CoroutineScope(Dispatchers.Main.immediate).launch {
            val retry = runCatching { FriendRituals.sendDue(this@GoodMorningJob) }.getOrDefault(true)
            if (!retry) FriendRituals.schedule(this@GoodMorningJob)
            jobFinished(params, retry)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        pending?.cancel(); pending = null
        return true
    }

    companion object { const val JOB_ID = 41905 }
}
