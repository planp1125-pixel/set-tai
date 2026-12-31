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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** v10.124 Settings > Delete my account. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class DeleteAccountTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val preferences get() = context.getSharedPreferences("friend_visits", Context.MODE_PRIVATE)

    @Before fun clean() { check(preferences.edit().clear().commit()) }

    private fun client(deleteStatus: Int, calls: MutableList<String>): VisitClient {
        val transport = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val path = request.url.encodedPath
            val sent = request.body?.let { Buffer().also { b -> it.writeTo(b) }.readUtf8() }.orEmpty()
            calls += "$path $sent"
            val (code, body) = when (path) {
                "/v1/account/delete" -> if (deleteStatus == 200) 200 to JSONObject().put("deleted", true)
                    else deleteStatus to JSONObject().put("error", "Unknown route.")
                else -> 200 to JSONObject().put("profile", JSONObject().put("handle", "friend_test")
                    .put("character", "monkey").put("display_name", "Mani"))
            }
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message("x")
                .body(body.toString().toResponseBody("application/json".toMediaType())).build()
        }.build()
        return VisitClient(context, "https://visits.example") { origin, token -> VisitApi(origin, token, transport) }
    }

    @Test fun deletingAsksTheServerFirstThenForgetsTheAccountOnThisPhone() = runBlocking {
        val calls = mutableListOf<String>()
        val c = client(200, calls)
        c.saveNameOnDevice("Mani")
        c.syncName()
        assertTrue(c.registered)
        c.deleteAccount()
        assertTrue(calls.any { it.startsWith("/v1/account/delete") && it.contains("\"confirm\":\"DELETE\"") })
        val reopened = client(200, calls)
        assertFalse(reopened.registered)
        assertNull(reopened.savedName)
    }

    @Test fun anOldServerKeepsEverythingSoNothingIsHalfDeleted() = runBlocking {
        val calls = mutableListOf<String>()
        val c = client(404, calls)
        c.saveNameOnDevice("Mani")
        c.syncName()
        val failure = runCatching { c.deleteAccount() }.exceptionOrNull()
        assertTrue(failure is VisitServerException)
        assertEquals(404, (failure as VisitServerException).status)
        assertTrue(client(404, calls).registered)
        assertEquals("Mani", client(404, calls).savedName)
    }
}
