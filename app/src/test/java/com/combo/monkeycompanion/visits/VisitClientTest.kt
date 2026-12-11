package com.combo.monkeycompanion.visits

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class VisitClientTest {
    private val origin = checkNotNull(visitOrigin("https://visits.example"))
    private val secret = "private-session"
    private val code = "ab".repeat(32)

    @Test
    fun inviteAndRedeemUsePrivateRoutes() = runBlocking {
        val calls = ArrayList<Pair<Request, JSONObject>>()
        val api = api { request ->
            calls += request to request.bodyJson()
            when (request.url.encodedPath) {
                "/v1/invites" -> 200 to """{"code":"$code"}"""
                "/v1/invites/redeem" -> 200 to """{"profile":{"handle":"maya","character":"billa"}}"""
                else -> 404 to """{"error":"Unknown route"}"""
            }
        }
        assertEquals(code, api.invite())
        assertEquals(VisitProfile("maya", "billa"), api.redeem(code))
        assertEquals(code, calls[1].second.getString("code"))
        assertTrue(calls.all { (request, _) -> request.method == "POST" && request.header("Authorization") == "Bearer $secret" })
        assertEquals(code, visitInviteCode("https://visits.example/invite#$code"))
        assertEquals(code, visitInviteCode("settai-visit://invite/$code"))
        assertNull(visitInviteCode("settai-visit://other/$code"))
        assertNull(visitOrigin("http://visits.example"))
        assertNull(visitOrigin("https://password@visits.example"))
    }

    @Test
    fun sendsQuickKindAndPreservesVisitorAppearance() = runBlocking {
        val api = api { request ->
            when (request.method) {
                "POST" -> {
                    assertEquals("/v1/messages/maya", request.url.encodedPath)
                    val body = request.bodyJson()
                    assertEquals("safe", body.getString("kind"))
                    assertEquals("scarf;", body.getString("wardrobe"))
                    assertEquals("nonce", body.getString("nonce"))
                    200 to """{"id":42}"""
                }
                else -> 200 to """{"firstUnread":42,"messages":[{"id":42,"sender":"maya","character":"billa","body":"Reached safely","kind":"safe","wardrobe":"scarf;"}]}"""
            }
        }
        assertEquals(42L, api.send("maya", "", "nonce", VisitKind.SAFE, VisitAppearance("billa", wardrobe = "scarf;")))
        val history = api.history("maya")
        assertEquals(42L, history.firstUnread)
        assertEquals(VisitMessage(42, "maya", "billa", "Reached safely", VisitKind.SAFE, wardrobe = "scarf;"),
            history.messages.single())
    }

    @Test
    fun surfacesExpiredInvite() = runBlocking {
        val api = api { 404 to """{"error":"That invite has expired."}""" }
        val failure = runCatching { api.redeem(code) }.exceptionOrNull()
        assertTrue(failure is IOException)
        assertEquals("That invite has expired.", failure?.message)
    }

    private fun Request.bodyJson(): JSONObject {
        val buffer = Buffer()
        checkNotNull(body).writeTo(buffer)
        return JSONObject(buffer.readUtf8())
    }

    private fun api(respond: (Request) -> Pair<Int, String>): VisitApi {
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val (status, response) = respond(request)
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(status)
                .message("test").body(response.toResponseBody("application/json".toMediaType())).build()
        }.build()
        return VisitApi(origin, { secret }, http)
    }
}
