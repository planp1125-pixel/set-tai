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
import kotlinx.coroutines.Dispatchers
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
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

internal data class VisitProfile(val handle: String, val character: String)
internal data class VisitPeer(val profile: VisitProfile, val unread: Int, val latest: Long)
internal data class VisitHome(val profile: VisitProfile, val peers: List<VisitPeer>)
internal data class VisitMessage(
    val id: Long, val sender: String, val character: String, val text: String,
    val kind: VisitKind = VisitKind.TEXT, val appearance: String? = null, val wardrobe: String? = null
) {
    fun renderCharacter(): Character = appearance?.let { CustomCompanionSpec.fromJson(it) }
        ?.let { CustomCharacter(it.copy(facePortraitBase64 = "", faceGridColors = emptyList(), torsoGridColors = emptyList())) }
        ?: CharacterRegistry.all.firstOrNull { it.id == character } ?: CharacterRegistry.byId("monkey")!!
}
internal data class VisitHistory(val messages: List<VisitMessage>, val firstUnread: Long)
internal data class VisitAppearance(val character: String, val custom: String? = null, val wardrobe: String? = null)

internal enum class VisitKind(val wire: String, val label: String) {
    TEXT("text", ""), NUDGE("nudge", "Nudge"), HEART("heart", "Heart"), SAFE("safe", "Reached safely");

    companion object {
        val quick = listOf(NUDGE, HEART, SAFE)
        fun fromWire(value: String) = entries.firstOrNull { it.wire == value } ?: TEXT
    }
}

internal fun visitHandle(value: String) = value.trim().removePrefix("@").lowercase(Locale.ROOT)
internal val visitHandlePattern = Regex("[a-z0-9_]{3,24}")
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
internal class VisitApi(
    private val origin: HttpUrl, private val token: () -> String,
    private val http: OkHttpClient = defaultHttp,
) {
    suspend fun register(handle: String, character: String) {
        call("register", JSONObject().put("handle", handle).put("character", character)).getJSONObject("profile").profile()
    }

    suspend fun home(): VisitHome {
        val result = call("home")
        return VisitHome(result.getJSONObject("profile").profile(), result.getJSONArray("peers").objects().map {
            VisitPeer(it.profile(), it.getInt("unread"), it.optLong("latest"))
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
        return VisitHistory(result.getJSONArray("messages").objects().map {
            VisitMessage(it.getLong("id"), it.getString("sender"), it.getString("character"), it.getString("body"),
                VisitKind.fromWire(it.optString("kind")), it.stringOrNull("appearance"), it.stringOrNull("wardrobe"))
        }, result.optLong("firstUnread"))
    }

    suspend fun send(handle: String, text: String, nonce: String, kind: VisitKind, appearance: VisitAppearance): Long =
        call("messages/$handle", JSONObject().put("text", text).put("nonce", nonce).put("kind", kind.wire)
            .put("character", appearance.character).put("appearance", appearance.custom).put("wardrobe", appearance.wardrobe))
            .getLong("id")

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
                if (!response.isSuccessful) throw IOException(result.optString("error", "Couldn’t reach Friend Visits."))
                result
            }
        }

    private fun JSONObject.profile() = VisitProfile(getString("handle"), getString("character"))
    private fun JSONObject.stringOrNull(key: String) = if (isNull(key)) null else getString(key)
    private fun JSONArray.objects() = List(length()) { getJSONObject(it) }

    private companion object {
        val jsonType = "application/json; charset=utf-8".toMediaType()
        val defaultHttp = OkHttpClient.Builder().callTimeout(12, TimeUnit.SECONDS)
            .followRedirects(false).followSslRedirects(false).build()
    }
}

internal class VisitClient(context: Context) {
    private val app = context.applicationContext
    private val preferences = app.getSharedPreferences("friend_visits", Context.MODE_PRIVATE)
    private val origin = visitOrigin(BuildConfig.FRIEND_VISIT_SERVER)
    val configured: Boolean get() = origin != null
    private val endpoint = origin?.toString()?.trimEnd('/') ?: ""
    val registered: Boolean get() = configured && preferences.getString("endpoint", "") == endpoint
    private val api by lazy {
        VisitApi(checkNotNull(origin) { "Friend Visits was built without a server address." }, token = { credentials(endpoint) })
    }

    var overlayEnabled: Boolean
        get() = preferences.getBoolean("overlay", false)
        set(value) { preferences.edit().putBoolean("overlay", value).apply() }

    suspend fun register(handle: String) {
        api.register(handle, selectedAppearance().character)
        preferences.edit().putString("endpoint", endpoint).apply()
    }

    suspend fun home() = api.home()
    suspend fun inviteLink(): String = "$endpoint/invite#${api.invite()}"
    suspend fun redeem(code: String) = api.redeem(code)
    suspend fun disconnect(handle: String) = api.disconnect(handle)
    suspend fun history(handle: String) = api.history(handle)
    suspend fun send(handle: String, text: String, nonce: String, kind: VisitKind = VisitKind.TEXT) =
        api.send(handle, text, nonce, kind, selectedAppearance())
    suspend fun read(handle: String, id: Long) = api.read(handle, id)

    private fun selectedAppearance(): VisitAppearance {
        val character = CharacterRegistry.byId(AppSettings(app).characterId) ?: CharacterRegistry.byId("monkey")!!
        val custom = (character as? CustomCharacter)?.spec?.copy(
            facePortraitBase64 = "", faceGridColors = emptyList(), torsoGridColors = emptyList(),
            analysisSummary = "", suggestionPrompt = ""
        )?.toJson()
        return VisitAppearance(if (custom == null) character.id else "monkey", custom, CharacterRegistry.wear(character).encode())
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

    private companion object {
        val tokenLock = Any()
    }
}
