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
    val appearance: String? = null, val wardrobe: String? = null
) {
    fun renderCharacter() = renderVisitCharacter(character, appearance)
}
internal data class VisitPeer(
    val profile: VisitProfile, val unread: Int, val latest: Long, val preview: String? = null,
)
internal data class VisitHome(val profile: VisitProfile, val peers: List<VisitPeer>)
internal data class VisitMessage(
    val id: Long, val sender: String, val character: String, val text: String,
    val kind: VisitKind = VisitKind.TEXT, val appearance: String? = null, val wardrobe: String? = null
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

internal enum class VisitKind(val wire: String, val label: String) {
    TEXT("text", ""), NUDGE("nudge", "Nudge"), HEART("heart", "Heart"), SAFE("safe", "Reached safely");

    companion object {
        val quick = listOf(NUDGE, HEART, SAFE)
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
            VisitPeer(it.profile(), it.getInt("unread"), it.optLong("latest"), it.stringOrNull("preview"))
        })
    }

    suspend fun invite(): String = call("invites", JSONObject()).getString("code").also {
        require(invitePattern.matches(it)) { "Invalid invite from the server." }
    }

    suspend fun redeem(code: String): VisitProfile =
        call("invites/redeem", JSONObject().put("code", code)).getJSONObject("profile").profile()

    suspend fun disconnect(handle: String) {
        call("friends/$handle/remove", JSONObject())
    }

    suspend fun history(handle: String): VisitHistory {
        val result = call("messages/$handle")
        return VisitHistory(result.getJSONArray("messages").objects().map { it.message() }, result.optLong("firstUnread"))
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

    private suspend fun call(route: String, body: JSONObject? = null): JSONObject =
        withContext(Dispatchers.IO) {
            val url = origin.newBuilder().addPathSegments("v1/$route").build()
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
        VisitKind.fromWire(optString("kind")), stringOrNull("appearance"), stringOrNull("wardrobe"))

    private fun JSONObject.profile(): VisitProfile {
        val handle = getString("handle")
        return VisitProfile(handle, getString("character"), stringOrNull("display_name") ?: handle,
            stringOrNull("appearance"), stringOrNull("wardrobe"))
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
            lastAvatar = null
        } else {
            val profile = api.rename(name)
            preferences.edit().putString("display_name", profile.displayName).apply()
        }
        // A newer local edit may have arrived while the request was in flight. The next sync will pick it up.
    }

    suspend fun home(): VisitHome = api.home().also {
        if (savedName == null) preferences.edit().putString("display_name", it.profile.displayName).apply()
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
    suspend fun history(handle: String) = api.history(handle)
    suspend fun send(handle: String, text: String, nonce: String, kind: VisitKind = VisitKind.TEXT): Long {
        val result = api.send(handle, text, nonce, kind, selectedAppearance(),
            journey = overlayEnabled && MonkeyOverlayService.running)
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
