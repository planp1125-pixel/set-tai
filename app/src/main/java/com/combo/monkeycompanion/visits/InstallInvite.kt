package com.combo.monkeycompanion.visits

import android.content.Context
import android.net.Uri

/**
 * v10.119 Share PopPal (guest powers plan, step 5): the shared Play Store link carries your username in Google
 * Play's install referrer. When your friend installs PopPal from that link and opens it, the app reads the referrer
 * once and opens the Friends page with your username ready, so one tap on Add sends you a request.
 * If they install another way, they search your username as before.
 */
internal object InstallInvite {
    const val PACKAGE = "com.planplabs.poppal"
    private const val PREFS = "settai_install_invite"
    private val USERNAME = Regex("[a-z0-9_]{3,24}")

    /** The Play Store link for [username]: details?id=…&referrer=utm_source%3Dpoppal%26poppal_user%3D<username>. */
    fun storeLink(username: String, packageName: String = PACKAGE): String =
        "https://play.google.com/store/apps/details?id=$packageName&referrer=" +
            Uri.encode("utm_source=poppal&poppal_user=$username")

    /** The inviter's username from a referrer string like "utm_source=poppal&poppal_user=mani", or null. */
    fun usernameFrom(referrer: String?): String? {
        if (referrer.isNullOrBlank()) return null
        val value = referrer.split('&').firstNotNullOfOrNull { part ->
            val (k, v) = part.split('=', limit = 2).let { it.getOrNull(0) to it.getOrNull(1) }
            if (k == "poppal_user") v else null
        } ?: return null
        return Uri.decode(value).trim().removePrefix("@").lowercase().takeIf { USERNAME.matches(it) }
    }

    private fun p(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** The inviter waiting for a friend request, if any. */
    fun pending(c: Context): String? = p(c).getString("pending", null)
    fun clear(c: Context) = p(c).edit().remove("pending").putBoolean("done", true).apply()
    /** True once, the first time the app opens with a pending invite (to open the Friends page by itself). */
    fun takeOpen(c: Context): Boolean {
        if (pending(c) == null || p(c).getBoolean("opened", false)) return false
        p(c).edit().putBoolean("opened", true).apply()
        return true
    }

    /** Reads Google Play's install referrer once per install (asynchronous; [done] runs when an invite was found). */
    fun check(c: Context, done: () -> Unit = {}) {
        val prefs = p(c)
        if (prefs.getBoolean("checked", false)) return
        val app = c.applicationContext
        runCatching {
            val client = com.android.installreferrer.api.InstallReferrerClient.newBuilder(app).build()
            client.startConnection(object : com.android.installreferrer.api.InstallReferrerStateListener {
                override fun onInstallReferrerSetupFinished(code: Int) {
                    runCatching {
                        if (code == com.android.installreferrer.api.InstallReferrerClient.InstallReferrerResponse.OK) {
                            val user = usernameFrom(client.installReferrer.installReferrer)
                            prefs.edit().putBoolean("checked", true).apply()
                            if (user != null && !prefs.getBoolean("done", false)) {
                                prefs.edit().putString("pending", user).apply()
                                android.os.Handler(android.os.Looper.getMainLooper()).post(done)
                            }
                        } else if (code != com.android.installreferrer.api.InstallReferrerClient.InstallReferrerResponse.SERVICE_UNAVAILABLE) {
                            prefs.edit().putBoolean("checked", true).apply()
                        }
                    }
                    runCatching { client.endConnection() }
                }
                override fun onInstallReferrerServiceDisconnected() {}
            })
        }
    }
}
