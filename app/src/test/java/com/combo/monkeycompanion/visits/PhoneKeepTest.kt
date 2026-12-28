package com.combo.monkeycompanion.visits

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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * v10.122: a number saved while the server can't take it yet (503 before the server update) stays on the phone,
 * shows in Settings, and goes to the server by itself once the server answers.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class PhoneKeepTest {
    @Test fun aNumberSavedBeforeTheServerUpdateIsKeptAndSentLater() = runBlocking {
        var live = false
        val sent = ArrayList<String>()
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val (status, body) = if (!live) 503 to """{"error":"Phone numbers aren't set up on this server yet."}""" else {
                request.body?.let { b -> Buffer().also { b.writeTo(it) }.readUtf8() }?.let { JSONObject(it).optString("hash") }
                    ?.takeIf { it.isNotEmpty() }?.let { sent += it }
                200 to """{"phone":true,"verified":false,"findable":true}"""
            }
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(status).message("test")
                .body(body.toResponseBody("application/json".toMediaType())).build()
        }.build()
        val client = VisitClient(ApplicationProvider.getApplicationContext(), "https://visits.example") { origin, token ->
            VisitApi(origin, token, http)
        }
        val failed = runCatching { client.savePhone("+919876543210") }.exceptionOrNull()
        assertTrue(failed is VisitServerException && failed.status == 503)
        assertEquals("+919876543210", client.savedPhone)
        assertTrue(client.phonePending)
        assertFalse(client.syncPhone())

        live = true
        assertTrue(client.phone().saved)
        assertFalse(client.phonePending)
        assertEquals(listOf(PhoneNumbers.hash("+919876543210")), sent)

        client.removePhone()
        assertNull(client.savedPhone)
    }
}
