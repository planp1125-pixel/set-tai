package com.combo.monkeycompanion.visits

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import com.combo.monkeycompanion.BuildConfig
import com.combo.monkeycompanion.ai.AppSettings
import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.character.CustomCharacter
import com.combo.monkeycompanion.character.CustomCompanionSpec
import com.combo.monkeycompanion.overlay.MonkeyOverlayService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit

internal data class VisitProfile(
    val handle: String, val character: String, val displayName: String = handle,
    val appearance: String? = null, val wardrobe: String? = null,
    val username: String? = null, val status: VisitStatus? = null,
) {
    fun renderCharacter() = renderVisitCharacter(character, appearance)
}
internal data class VisitPeer(
    val profile: VisitProfile, val unread: Int, val latest: Long, val preview: String? = null, val previewAt: Long = 0,
    val streak: Int = 0,
)
internal data class VisitDiscovery(val username: String = "", val discoverable: Boolean = false, val hasCollege: Boolean = false)
internal data class VisitRequest(val id: Long, val incoming: Boolean, val profile: VisitProfile)
internal enum class VisitStatus(val wire: String, val label: String) {
    IN_CLASS("in_class", "In class"), EXAM("exam", "Exam mode"), FREE("free", "Free"),
    SLEEPING("sleeping", "Sleeping"), EATING("eating", "Eating");

    companion object {
        fun fromWire(value: String?) = entries.firstOrNull { it.wire == value }
    }
}
internal data class VisitHome(val profile: VisitProfile, val peers: List<VisitPeer>, val google: Boolean = false)
internal data class VisitMessage(
    val id: Long, val sender: String, val character: String, val text: String,
    val kind: VisitKind = VisitKind.TEXT, val appearance: String? = null, val wardrobe: String? = null,
    val sent: Long = 0, val recipient: String = "", val read: Boolean = false,
) {
    fun renderCharacter(): Character = renderVisitCharacter(character, appearance)
}

private fun renderVisitCharacter(character: String, appearance: String?): Character =
    appearance?.let { CustomCompanionSpec.fromJson(it) }
        ?.let { CustomCharacter(it.copy(facePortraitBase64 = "", faceGridColors = emptyList(), torsoGridColors = emptyList())) }
        ?: CharacterRegistry.all.firstOrNull { it.id == character } ?: CharacterRegistry.byId("monkey")!!

internal data class FloatingVisit(val message: VisitMessage, val senderName: String, val journey: Boolean)
internal data class VisitSendResult(val id: Long, val journey: Boolean)
internal data class VisitHistory(val messages: List<VisitMessage>, val firstUnread: Long)
internal data class VisitAppearance(val character: String, val custom: String? = null, val wardrobe: String? = null)

internal enum class VisitKind(val wire: String, val label: String, val emoji: String = "") {
    TEXT("text", ""), HEART("heart", "Heart"), SAFE("safe", "Reached safely"),
    DANCE("dance", "Dance", "💃"), CRACK("crack", "Screen crack", "⚡"),
    HUG("hug", "Hug", "🤗"), KISS("kiss", "Kiss", "💋"), PARTY("party", "Party", "🎉"),
    SPLASH("splash", "Splash", "💦"), POWER("power", "Superpower", "✨"), SLEEP("sleep", "Sleep", "💤"),
    NUDGE("nudge", "Nudge", "👋");

    val isAction get() = emoji.isNotEmpty()
    val actionLabel get() = "$emoji $label"

    companion object {
        val quick = listOf(HEART, NUDGE, SAFE)
        val actions = entries.filter { it.isAction }
        fun fromWire(value: String) = entries.firstOrNull { it.wire == value } ?: TEXT
    }
}

private val hiddenNameCharacters = Regex("[\\p{Cc}\u202A-\u202E\u2066-\u2069]")
internal fun validVisitName(value: String): Boolean = value.trim().length in 2..32 &&
    !hiddenNameCharacters.containsMatchIn(value.trim())
private val invitePattern = Regex("[a-f0-9]{64}")

internal fun visitOrigin(value: String): HttpUrl? = value.trim().toHttpUrlOrNull()?.takeIf {
    it.isHttps && it.username.isEmpty() && it.password.isEmpty() && it.encodedPath == "/" &&
        it.query == null && it.fragment == null
}

internal fun visitInviteCode(value: String): String? {
    val input = value.trim()
    if (invitePattern.matches(input)) return input
    val uri = Uri.parse(input)
    val code = when {
        uri.scheme == "settai-visit" && uri.host == "invite" && uri.pathSegments.size == 1 &&
            uri.query == null && uri.fragment == null -> uri.lastPathSegment
        uri.scheme == "https" && uri.path == "/invite" -> uri.fragment
        else -> null
    }
    return code?.takeIf(invitePattern::matches)
}

/** HTTPS protocol shared by the inbox and the overlay. Redirects cannot forward session credentials. */
internal class VisitServerException(message: String, val status: Int) : IOException(message)

internal class VisitApi(
    private val origin: HttpUrl, private val token: () -> String,
    private val http: OkHttpClient = defaultHttp,
) {
    suspend fun register(displayName: String, avatar: VisitAppearance): VisitProfile =
        call("register", avatar.toJson().put("display_name", displayName)).getJSONObject("profile").profile()

    suspend fun rename(displayName: String): VisitProfile =
        call("profile", JSONObject().put("display_name", displayName)).getJSONObject("profile").profile()

    suspend fun updateAvatar(avatar: VisitAppearance): VisitProfile =
        call("profile", avatar.toJson()).getJSONObject("profile").profile()

    private fun VisitAppearance.toJson(): JSONObject =
        JSONObject().put("character", character).put("appearance", custom).put("wardrobe", wardrobe)

    suspend fun home(): VisitHome {
        val result = call("home")
        return VisitHome(result.getJSONObject("profile").profile(), result.getJSONArray("peers").objects().map {
            VisitPeer(it.profile(), it.getInt("unread"), it.optLong("latest"), it.stringOrNull("preview"), it.optLong("preview_at"), it.optInt("streak"))
        }, result.optBoolean("google", false))
    }

    /** v10.56: link this account to the Google account behind [idToken]. */
    suspend fun linkGoogle(idToken: String): Boolean = call("google/link", JSONObject().put("id_token", idToken)).optBoolean("google")

    /** v10.56: a new phone takes over the account linked to this Google account. */
    suspend fun restoreGoogle(idToken: String): VisitProfile =
        call("google/restore", JSONObject().put("id_token", idToken)).getJSONObject("profile").profile()

    suspend fun invite(): String = call("invites", JSONObject()).getString("code").also {
        require(invitePattern.matches(it)) { "Invalid invite from the server." }
    }

    suspend fun redeem(code: String): VisitProfile =
        call("invites/redeem", JSONObject().put("code", code)).getJSONObject("profile").profile()

    suspend fun disconnect(handle: String) {
        call("friends/$handle/remove", JSONObject())
    }

    suspend fun discovery(draft: VisitDiscovery? = null, collegeCode: String? = null): VisitDiscovery {
        val body = draft?.let {
            JSONObject().put("username", it.username).put("discoverable", it.discoverable).put("college_code", collegeCode)
        }
        val result = call("discovery", body)
        return VisitDiscovery(result.stringOrNull("username").orEmpty(), result.optBoolean("discoverable"), result.optBoolean("has_college"))
    }

    suspend fun findUser(username: String): VisitProfile? =
        call("search", query = "username" to username).optJSONObject("profile")?.profile()

    suspend fun college(): List<VisitProfile> = call("college").getJSONArray("peers").objects().map { it.profile() }

    suspend fun requests(): List<VisitRequest> = call("requests").getJSONArray("requests").objects().map {
        VisitRequest(it.getLong("id"), it.getBoolean("incoming"), it.getJSONObject("profile").profile())
    }

    suspend fun requestFriend(handle: String): String {
        val result = call("requests", JSONObject().put("peer", handle))
        return when {
            result.optBoolean("connected") -> "Already friends"
            result.optBoolean("incoming") -> "They sent you a request. Check Requests."
            else -> "Request sent"
        }
    }

    suspend fun respondFriend(id: Long, accept: Boolean) {
        call("requests/respond", JSONObject().put("id", id).put("accept", accept))
    }

    suspend fun setStatus(status: VisitStatus) {
        call("status", JSONObject().put("status", status.wire))
    }

    suspend fun blocks(): List<VisitProfile> = call("blocks").getJSONArray("peers").objects().map { it.profile() }

    suspend fun block(handle: String, blocked: Boolean) {
        call("friends/$handle/${if (blocked) "block" else "unblock"}", JSONObject())
    }

    suspend fun report(handle: String, reason: String) {
        call("friends/$handle/report", JSONObject().put("reason", reason))
    }

    suspend fun history(handle: String): VisitHistory {
        val result = call("messages/$handle")
        return VisitHistory(result.getJSONArray("messages").objects().map { it.message() }, result.optLong("firstUnread"))
    }

    suspend fun messagesAfter(after: Long): List<VisitMessage> =
        call("sync", query = "after" to after.toString()).getJSONArray("messages").objects().map { it.message() }

    suspend fun actionSettings(settings: VisitActionSettings? = null): VisitActionSettings {
        val body = settings?.let { JSONObject().put("mode", it.mode).put("chosen", JSONArray(it.chosen)) }
        val response = call("action-settings", body)
        val chosen = response.getJSONArray("chosen")
        return VisitActionSettings(response.getString("mode"), List(chosen.length(), chosen::getString).toSet())
    }

    suspend fun send(
        handle: String, text: String, nonce: String, kind: VisitKind, appearance: VisitAppearance, journey: Boolean = false,
    ): VisitSendResult {
        val result = call("messages/$handle", appearance.toJson().put("text", text).put("nonce", nonce)
            .put("kind", kind.wire).put("keep_profile", true).put("journey", journey))
        return VisitSendResult(result.getLong("id"), result.optBoolean("journey"))
    }

    suspend fun floatingVisits(): List<FloatingVisit> = call("visits/incoming").getJSONArray("visits").objects().map {
        FloatingVisit(it.message(), it.getString("sender_name"), it.optInt("journey") == 1)
    }

    suspend fun pendingJourneys(ids: Collection<Long>): Set<Long> {
        val pending = call("visits/outgoing", JSONObject().put("ids", JSONArray(ids))).getJSONArray("pending")
        return List(pending.length()) { pending.getLong(it) }.toSet()
    }

    suspend fun returnVisit(id: Long) {
        call("visits/return", JSONObject().put("id", id))
    }

    suspend fun read(handle: String, id: Long) {
        call("messages/$handle/read", JSONObject().put("id", id))
    }

    private suspend fun call(route: String, body: JSONObject? = null, query: Pair<String, String>? = null): JSONObject =
        withContext(Dispatchers.IO) {
            val url = origin.newBuilder().addPathSegments("v1/$route").apply {
                query?.let { addQueryParameter(it.first, it.second) }
            }.build()
            val builder = Request.Builder().url(url).header("Authorization", "Bearer ${token()}")
            if (body != null) builder.post(body.toString().toRequestBody(jsonType))
            http.newCall(builder.build()).execute().use { response ->
                val result = try {
                    JSONObject(response.body?.string().orEmpty())
                } catch (_: org.json.JSONException) {
                    throw IOException("The server didn’t return a Friend Visits response.")
                }
                if (!response.isSuccessful) throw VisitServerException(result.optString("error", "Couldn’t reach Friend Visits."), response.code)
                result
            }
        }

    private fun JSONObject.message() = VisitMessage(getLong("id"), getString("sender"), getString("character"), getString("body"),
        VisitKind.fromWire(optString("kind")), stringOrNull("appearance"), stringOrNull("wardrobe"),
        optLong("sent"), optString("recipient"), !isNull("read_at"))

    private fun JSONObject.profile(): VisitProfile {
        val handle = getString("handle")
        return VisitProfile(handle, getString("character"), stringOrNull("display_name") ?: handle,
            stringOrNull("appearance"), stringOrNull("wardrobe"), stringOrNull("username"), VisitStatus.fromWire(stringOrNull("status")))
    }
    private fun JSONObject.stringOrNull(key: String) = if (isNull(key)) null else getString(key)
    private fun JSONArray.objects() = List(length()) { getJSONObject(it) }

    private companion object {
        val jsonType = "application/json; charset=utf-8".toMediaType()
        val defaultHttp = OkHttpClient.Builder().callTimeout(12, TimeUnit.SECONDS)
            .followRedirects(false).followSslRedirects(false).build()
    }
}

internal class VisitClient(
    context: Context,
    serverAddress: String = BuildConfig.FRIEND_VISIT_SERVER,
    apiFactory: (HttpUrl, () -> String) -> VisitApi = { origin, token -> VisitApi(origin, token) },
) {
    private val app = context.applicationContext
    private val preferences = app.getSharedPreferences("friend_visits", Context.MODE_PRIVATE)
    private val origin = visitOrigin(serverAddress)
    val configured: Boolean get() = origin != null
    private val endpoint = origin?.toString()?.trimEnd('/') ?: ""
    private val archive by lazy { VisitChatStore.open(app, endpoint) }
    val registered: Boolean get() = configured && preferences.getString("endpoint", "") == endpoint
    private val api by lazy {
        apiFactory(checkNotNull(origin) { "Friend Visits was built without a server address." }) { credentials(endpoint) }
    }

    var overlayEnabled: Boolean
        get() = preferences.getBoolean("overlay", true)
        set(value) { preferences.edit().putBoolean("overlay", value).apply() }

    // display_name is the last server-confirmed name. Older builds saved only that value.
    val savedName: String? get() = preferences.getString("local_display_name", null)
        ?: preferences.getString("display_name", null)

    val nameNeedsSync: Boolean get() = savedName?.let { name ->
        !registered || preferences.getString("display_name", null) != name
    } ?: false

    suspend fun saveNameOnDevice(value: String) = withContext(Dispatchers.IO) {
        val name = value.trim()
        require(validVisitName(name)) { "Enter a display name with 2–32 characters." }
        check(preferences.edit().putString("local_display_name", name).commit()) {
            "Couldn’t save your name on this phone. Try again."
        }
    }

    suspend fun syncName() = avatarLock.withLock {
        if (!configured) return@withLock
        val name = savedName ?: return@withLock
        if (!nameNeedsSync) return@withLock
        if (!registered) {
            val registeredProfile = api.register(name, selectedAppearance())
            val profile = if (registeredProfile.displayName == name) registeredProfile else api.rename(name)
            preferences.edit().putString("endpoint", endpoint)
                .putString("display_name", profile.displayName).apply()
            VisitNotifications.schedule(app)
            lastAvatar = null
        } else {
            val profile = api.rename(name)
            preferences.edit().putString("display_name", profile.displayName).apply()
        }
        // A newer local edit may have arrived while the request was in flight. The next sync will pick it up.
    }

    /** v10.56: true once this account is linked to Google (so it can come back on a new phone). */
    val googleLinked: Boolean get() = preferences.getBoolean("google:$endpoint", false)

    suspend fun linkGoogle(idToken: String) {
        val linked = api.linkGoogle(idToken)
        preferences.edit().putBoolean("google:$endpoint", linked).apply()
    }

    /** v10.56: sign this phone in to the account linked with Google (new phone / reinstall). */
    suspend fun restoreWithGoogle(idToken: String): VisitProfile = avatarLock.withLock {
        val profile = api.restoreGoogle(idToken)
        preferences.edit().putString("endpoint", endpoint).putString("display_name", profile.displayName)
            .putString("local_display_name", profile.displayName).putBoolean("google:$endpoint", true).apply()
        VisitNotifications.schedule(app)
        lastAvatar = null
        chatsChanged.update { it + 1 }
        profile
    }

    suspend fun home(): VisitHome = api.home().also {
        preferences.edit().putBoolean("google:$endpoint", it.google).apply()
        if (savedName == null) preferences.edit().putString("display_name", it.profile.displayName).apply()
    }

    suspend fun cachedChats(): VisitHome? = withContext(Dispatchers.IO) { archive.home() }

    suspend fun syncChats(): VisitHome = chatSyncLock.withLock {
        val account = home()
        withContext(Dispatchers.IO) { archive.saveHome(account) }
        for (page in 0 until 8) {
            val after = withContext(Dispatchers.IO) { archive.cursor() }
            val messages = api.messagesAfter(after)
            withContext(Dispatchers.IO) { archive.savePage(account.profile.handle, messages) }
            if (messages.size < 100) break
        }
        flushReadReceipts()
        chatsChanged.update { it + 1 }
        checkNotNull(cachedChats())
    }

    suspend fun cachedThread(handle: String): List<VisitMessage> = withContext(Dispatchers.IO) { archive.thread(handle) }

    suspend fun markChatRead(handle: String, through: Long) {
        withContext(Dispatchers.IO) { archive.markRead(handle, through) }
        chatsChanged.update { it + 1 }
        VisitNotifications.clear(app, handle)
        flushReadReceipts()
    }

    private suspend fun flushReadReceipts() {
        val pending = withContext(Dispatchers.IO) { archive.pendingReads() }
        for ((id, peer) in pending) {
            try {
                api.read(peer, id)
            } catch (failure: VisitServerException) {
                if (failure.status != 400 && failure.status != 403) throw failure
            }
            withContext(Dispatchers.IO) { archive.confirmRead(id) }
        }
    }

    suspend fun actionSettings(settings: VisitActionSettings? = null) = api.actionSettings(settings)

    suspend fun notifyUnread(home: VisitHome) {
        withContext(Dispatchers.IO) {
            for (peer in home.peers.filter { it.unread > 0 }) {
                val last = archive.unnotified(peer.profile.handle).lastOrNull() ?: continue
                if (VisitNotifications.post(app, peer)) archive.notified(peer.profile.handle, last)
            }
        }
    }

    fun scheduleNotifications() = VisitNotifications.schedule(app)

    /** v10.57: a phone notification for every new incoming friend request (each request once). */
    suspend fun notifyRequests() {
        if (!registered) return
        val incoming = api.requests().filter { it.incoming }
        val key = "seen_requests:$endpoint"
        val seen = preferences.getStringSet(key, emptySet()).orEmpty()
        val fresh = incoming.filter { it.id.toString() !in seen }
        val posted = fresh.filter { VisitNotifications.postRequest(app, it) }
        if (posted.isNotEmpty() || seen.size > incoming.size) {
            val keep = incoming.map { it.id.toString() }.filter { it in seen } + posted.map { it.id.toString() }
            preferences.edit().putStringSet(key, keep.toSet()).apply()
        }
    }

    private suspend fun syncAvatar() = avatarLock.withLock {
        if (!registered) return@withLock
        val avatar = selectedAppearance()
        if (lastAvatar == (endpoint to avatar)) return@withLock
        api.updateAvatar(avatar)
        lastAvatar = endpoint to avatar
    }
    suspend fun inviteLink(): String = "$endpoint/invite#${api.invite()}"
    suspend fun redeem(code: String) = api.redeem(code)
    suspend fun disconnect(handle: String) = api.disconnect(handle)
    suspend fun discovery(draft: VisitDiscovery? = null, collegeCode: String? = null) = api.discovery(draft, collegeCode)
    suspend fun findUser(username: String) = api.findUser(username)
    suspend fun college() = api.college()
    suspend fun requests() = api.requests()
    suspend fun requestFriend(handle: String) = api.requestFriend(handle)
    suspend fun respondFriend(id: Long, accept: Boolean) = api.respondFriend(id, accept)
    suspend fun report(handle: String, reason: String) = api.report(handle, reason)
    suspend fun setStatus(status: VisitStatus) = api.setStatus(status)
    suspend fun blocks() = chatSyncLock.withLock {
        api.blocks().also { accounts ->
            preferences.edit().putStringSet("blocks:$endpoint", accounts.map { it.handle }.toSet()).apply()
        }
    }

    fun locallyBlocked(): Set<String> = preferences.getStringSet("blocks:$endpoint", emptySet()).orEmpty()

    suspend fun block(handle: String, blocked: Boolean) = chatSyncLock.withLock {
        api.block(handle, blocked)
        val peers = locallyBlocked()
        preferences.edit().putStringSet("blocks:$endpoint", if (blocked) peers + handle else peers - handle).apply()
        if (blocked) {
            withContext(Dispatchers.IO) { archive.hidePeer(handle) }
            VisitNotifications.clear(app, handle)
            chatsChanged.update { it + 1 }
        }
    }

    suspend fun history(handle: String) = api.history(handle)
    suspend fun send(handle: String, text: String, nonce: String, kind: VisitKind = VisitKind.TEXT): Long {
        val avatar = selectedAppearance()
        val result = api.send(handle, text, nonce, kind, avatar,
            journey = overlayEnabled && MonkeyOverlayService.running)
        withContext(Dispatchers.IO) {
            archive.accountHandle()?.let { sender ->
                val body = when (kind) {
                    VisitKind.TEXT -> text.trim()
                    VisitKind.HEART -> "❤️"
                    else -> kind.label
                }
                archive.saveOutgoing(VisitMessage(result.id, sender, avatar.character, body, kind,
                    avatar.custom, avatar.wardrobe, System.currentTimeMillis(), handle))
            }
        }
        chatsChanged.update { it + 1 }
        if (result.journey) MonkeyOverlayService.noteOutgoingVisit(app, result.id)
        return result.id
    }
    suspend fun floatingVisits() = api.floatingVisits()
    suspend fun pendingJourneys(ids: Collection<Long>) = api.pendingJourneys(ids)
    suspend fun returnVisit(id: Long) = api.returnVisit(id)

    fun pendingReturns(): Set<Long> = preferences.getStringSet("visit_returns:$endpoint", emptySet())
        .orEmpty().mapNotNull(String::toLongOrNull).toSet()

    fun savePendingReturns(ids: Set<Long>) {
        preferences.edit().putStringSet("visit_returns:$endpoint", ids.map(Long::toString).toSet()).apply()
    }

    suspend fun read(handle: String, id: Long) = api.read(handle, id)

    private fun selectedAppearance(): VisitAppearance {
        val character = CharacterRegistry.byId(AppSettings(app).characterId) ?: CharacterRegistry.byId("monkey")!!
        val custom = (character as? CustomCharacter)?.spec?.copy(
            facePortraitBase64 = "", faceGridColors = emptyList(), torsoGridColors = emptyList(),
            analysisSummary = "", suggestionPrompt = ""
        )?.toJson()
        val wardrobe = AppSettings(app).wardrobeFor(character.id) ?: CharacterRegistry.wear(character).encode()
        return VisitAppearance(if (custom == null) character.id else "monkey", custom, wardrobe)
    }

    private fun credentials(origin: String): String = synchronized(tokenLock) {
        val scope = MessageDigest.getInstance("SHA-256").digest(origin.toByteArray())
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        val file = AtomicFile(File(app.noBackupFilesDir, "visit-$scope"))
        if (file.baseFile.exists()) return@synchronized file.readFully().decodeToString()
        val value = (UUID.randomUUID().toString() + UUID.randomUUID().toString()).replace("-", "")
        val stream = file.startWrite()
        try {
            stream.write(value.toByteArray())
            file.finishWrite(stream)
        } catch (error: IOException) {
            file.failWrite(stream)
            throw error
        }
        value
    }

    companion object {
        private val tokenLock = Any()
        private val avatarLock = Mutex()
        private val chatSyncLock = Mutex()
        val chatsChanged = MutableStateFlow(0L)
        private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private var lastAvatar: Pair<String, VisitAppearance>? = null

        fun queueAvatarSync(context: Context) {
            val client = VisitClient(context)
            if (!client.registered) return
            syncScope.launch {
                try {
                    client.syncAvatar()
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    // Home and the next character change retry when connectivity returns.
                }
            }
        }
    }
}
