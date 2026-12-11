package com.combo.monkeycompanion.visits

import android.content.Context
import android.util.AtomicFile
import com.combo.monkeycompanion.character.CharacterRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
internal data class VisitPeer(
    val profile: VisitProfile,
    val sender: String,
    val connected: Boolean,
    val unread: Int,
    val latest: Long
)
internal data class VisitHome(val profile: VisitProfile, val peers: List<VisitPeer>)
internal data class VisitMessage(val id: Long, val sender: String, val character: String, val text: String)
internal data class VisitHistory(val messages: List<VisitMessage>, val firstUnread: Long)

internal fun visitHandle(value: String) = value.trim().removePrefix("@").lowercase(Locale.ROOT)
internal val visitHandlePattern = Regex("[a-z0-9_]{3,24}")

internal class VisitClient(context: Context) {
    private val app = context.applicationContext
    private val preferences = app.getSharedPreferences("friend_visits", Context.MODE_PRIVATE)
    val endpoint: String get() = preferences.getString("endpoint", "").orEmpty()
    var overlayEnabled: Boolean
        get() = preferences.getBoolean("overlay", false)
        set(value) { preferences.edit().putBoolean("overlay", value).apply() }

    fun clearServer() { preferences.edit().remove("endpoint").apply() }

    suspend fun register(server: String, handle: String) {
        val parsed = server.trim().toHttpUrlOrNull()
        require(parsed != null && parsed.isHttps && parsed.username.isEmpty() && parsed.password.isEmpty() &&
            parsed.encodedPath == "/" && parsed.query == null && parsed.fragment == null) {
            "Enter the HTTPS address of the Friend Visits server."
        }
        val origin = parsed.toString().trimEnd('/')
        call(origin, "register", JSONObject().put("handle", handle).put("character", characterId()))
            .getJSONObject("profile").profile()
        preferences.edit().putString("endpoint", origin).apply()
    }

    suspend fun home(): VisitHome {
        val result = call(endpoint, "home")
        return VisitHome(result.getJSONObject("profile").profile(), result.getJSONArray("peers").objects().map {
            VisitPeer(it.profile(), it.getString("sender"), it.getInt("accepted") == 1, it.getInt("unread"), it.optLong("latest"))
        })
    }

    suspend fun lookup(handle: String) = call(endpoint, "profiles/$handle").getJSONObject("profile").profile()
    suspend fun friend(handle: String, action: String = "") {
        call(endpoint, "friends/$handle$action", JSONObject())
    }

    suspend fun history(handle: String): VisitHistory {
        val result = call(endpoint, "messages/$handle")
        return VisitHistory(result.getJSONArray("messages").objects().map {
            VisitMessage(it.getLong("id"), it.getString("sender"), it.getString("character"), it.getString("body"))
        }, result.optLong("firstUnread"))
    }

    suspend fun send(handle: String, text: String, nonce: String): Long =
        call(endpoint, "messages/$handle", JSONObject().put("text", text).put("nonce", nonce)
            .put("character", characterId())).getLong("id")

    suspend fun read(handle: String, id: Long) {
        call(endpoint, "messages/$handle/read", JSONObject().put("id", id))
    }

    private fun characterId(): String {
        val settings = com.combo.monkeycompanion.ai.AppSettings(app)
        return CharacterRegistry.all.firstOrNull { it.id == settings.characterId }?.id ?: "monkey"
    }

    private suspend fun call(origin: String, route: String, body: JSONObject? = null): JSONObject =
        withContext(Dispatchers.IO) {
            check(origin.isNotEmpty()) { "Set up your Friend Visits account first." }
            val builder = Request.Builder().url("$origin/v1/$route")
                .header("Authorization", "Bearer ${token(origin)}")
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

    private fun token(origin: String): String = synchronized(tokenLock) {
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

    private fun JSONObject.profile() = VisitProfile(getString("handle"), getString("character"))
    private fun JSONArray.objects() = List(length()) { getJSONObject(it) }

    private companion object {
        val tokenLock = Any()
        val jsonType = "application/json; charset=utf-8".toMediaType()
        val http = OkHttpClient.Builder().callTimeout(12, TimeUnit.SECONDS)
            .followRedirects(false).followSslRedirects(false).build()
    }
}
