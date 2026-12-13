package com.combo.monkeycompanion.visits

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class VisitNamePersistenceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val preferences get() = context.getSharedPreferences("friend_visits", Context.MODE_PRIVATE)

    @Before
    fun clearProfile() {
        check(preferences.edit().clear().commit())
    }

    @Test
    fun floatingVisitsAreOnByDefaultAndAnExplicitOffStaysOff() {
        val client = VisitClient(context, serverAddress = "")
        assertTrue(client.overlayEnabled)
        client.overlayEnabled = false
        assertFalse(VisitClient(context, serverAddress = "").overlayEnabled)
    }

    @Test
    fun aFreshHomeReadsTheNameSavedWithNoServer() = runBlocking {
        val offline = VisitClient(context, serverAddress = "")
        offline.saveNameOnDevice("  Maya Rose  ")
        offline.syncName()

        val reopened = VisitClient(context, serverAddress = "")
        assertEquals("Maya Rose", reopened.savedName)
        assertEquals("Maya Rose", FriendsHome(context, this).name)
        assertTrue(reopened.nameNeedsSync)
        assertFalse(reopened.registered)
    }

    @Test
    fun failedRegistrationAndRenameStaySavedUntilTheServerReturns() = runBlocking {
        var offline = true
        val calls = mutableListOf<Pair<String, String>>()
        val transport = OkHttpClient.Builder().addInterceptor { chain ->
            if (offline) throw IOException("Offline")
            val request = chain.request()
            val buffer = Buffer()
            checkNotNull(request.body).writeTo(buffer)
            val name = JSONObject(buffer.readUtf8()).getString("display_name")
            calls += request.url.encodedPath to name
            val profile = JSONObject().put("handle", "friend_test").put("character", "monkey").put("display_name", name)
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(JSONObject().put("profile", profile).toString().toResponseBody("application/json".toMediaType()))
                .build()
        }.build()
        fun reopened() = VisitClient(context, "https://visits.example") { origin, token -> VisitApi(origin, token, transport) }

        val first = reopened()
        first.saveNameOnDevice("Mani")
        assertTrue(runCatching { first.syncName() }.exceptionOrNull() is IOException)
        assertEquals("Mani", reopened().savedName)

        offline = false
        reopened().syncName()
        assertTrue(reopened().registered)
        assertFalse(reopened().nameNeedsSync)

        offline = true
        val edit = reopened()
        edit.saveNameOnDevice("Mani Rose")
        assertTrue(runCatching { edit.syncName() }.exceptionOrNull() is IOException)
        assertEquals("Mani Rose", reopened().savedName)
        assertTrue(reopened().nameNeedsSync)

        offline = false
        reopened().syncName()
        reopened().syncName()
        assertEquals(listOf("/v1/register" to "Mani", "/v1/profile" to "Mani Rose"), calls)
        assertFalse(reopened().nameNeedsSync)
    }

    @Test
    fun aNameFromAnOlderBuildSurvivesAChangedServer() {
        check(preferences.edit().putString("display_name", "Mani")
            .putString("endpoint", "https://expired.example").commit())

        val updated = VisitClient(context, "https://new.example")
        assertEquals("Mani", updated.savedName)
        assertTrue(updated.nameNeedsSync)
        assertFalse(updated.registered)
    }
}
