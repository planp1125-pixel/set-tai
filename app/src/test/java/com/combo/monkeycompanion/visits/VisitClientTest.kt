package com.combo.monkeycompanion.visits

import android.graphics.Bitmap
import android.graphics.Canvas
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
    fun googleLinkAndRestoreSendTheIdTokenToPrivateRoutes() = runBlocking {
        val calls = ArrayList<Pair<Request, JSONObject>>()
        val api = api { request ->
            calls += request to (if (request.method == "POST") request.bodyJson() else JSONObject())
            when (request.url.encodedPath) {
                "/v1/google/link" -> 200 to """{"profile":{"handle":"anu","character":"monkey"},"google":true}"""
                "/v1/google/restore" -> 200 to """{"profile":{"handle":"anu","character":"monkey","display_name":"Anu"},"google":true}"""
                "/v1/home" -> 200 to """{"profile":{"handle":"anu","character":"monkey"},"peers":[],"google":true}"""
                else -> 404 to """{"error":"Unknown route"}"""
            }
        }
        assertTrue(api.linkGoogle("google.jwt.token"))
        assertEquals("Anu", api.restoreGoogle("google.jwt.token").displayName)
        assertTrue(api.home().google)
        assertTrue(calls.filter { it.first.method == "POST" }.all { it.second.getString("id_token") == "google.jwt.token" })
        assertTrue(calls.all { (request, _) -> request.header("Authorization") == "Bearer $secret" })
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
        assertEquals(VisitSendResult(42, false), api.send("maya", "", "nonce", VisitKind.SAFE, VisitAppearance("billa", wardrobe = "scarf;")))
        val history = api.history("maya")
        assertEquals(42L, history.firstUnread)
        assertEquals(VisitMessage(42, "maya", "billa", "Reached safely", VisitKind.SAFE, wardrobe = "scarf;"),
            history.messages.single())
    }

    @Test
    fun homeReadsDisplayNamesCurrentAvatarAndLatestIncomingMessage() = runBlocking {
        val api = api { request ->
            assertEquals("/v1/home", request.url.encodedPath)
            200 to """{
                "profile":{"handle":"friend_ab","character":"monkey","display_name":"Anu"},
                "peers":[{
                    "handle":"friend_cd","character":"billa","display_name":"Maya","wardrobe":"scarf;",
                    "preview":"I passed!", "unread":2, "latest":16
                }]
            }"""
        }
        val home = api.home()
        assertEquals("Anu", home.profile.displayName)
        assertEquals(VisitPeer(VisitProfile("friend_cd", "billa", "Maya", wardrobe = "scarf;"), 2, 16, "I passed!"),
            home.peers.single())
    }

    @Test
    fun profileRenameSendsDisplayNameWithoutChangingTheHandle() = runBlocking {
        val api = api { request ->
            assertEquals("/v1/profile", request.url.encodedPath)
            val body = request.bodyJson()
            assertEquals("Maya Rose", body.getString("display_name"))
            assertTrue(!body.has("handle"))
            200 to """{"profile":{"handle":"maya","character":"billa","display_name":"Maya Rose"}}"""
        }
        assertEquals(VisitProfile("maya", "billa", "Maya Rose"), api.rename("Maya Rose"))
        assertTrue(validVisitName(" Maya Rose "))
        assertTrue(!validVisitName("A"))
        assertTrue(!validVisitName("\u202eHidden"))
    }

    @Test
    fun floatingJourneyUsesSeparateDeliveryAndReturnRoutes() = runBlocking {
        val api = api { request ->
            when (request.url.encodedPath) {
                "/v1/messages/maya" -> {
                    assertTrue(request.bodyJson().getBoolean("journey"))
                    200 to """{"id":21,"journey":true}"""
                }
                "/v1/visits/incoming" -> 200 to """{"visits":[{"id":21,"sender":"maya","sender_name":"Maya","character":"billa","body":"Hi","journey":1}]}"""
                "/v1/visits/outgoing" -> {
                    assertEquals(21L, request.bodyJson().getJSONArray("ids").getLong(0))
                    200 to """{"pending":[21]}"""
                }
                "/v1/visits/return" -> {
                    assertEquals(21L, request.bodyJson().getLong("id"))
                    200 to "{}"
                }
                else -> 404 to """{"error":"Unknown route"}"""
            }
        }
        assertEquals(VisitSendResult(21, true), api.send("maya", "Hi", "nonce", VisitKind.TEXT, VisitAppearance("billa"), journey = true))
        assertEquals(FloatingVisit(VisitMessage(21, "maya", "billa", "Hi"), "Maya", true), api.floatingVisits().single())
        assertEquals(setOf(21L), api.pendingJourneys(listOf(21L)))
        api.returnVisit(21L)
    }

    @Test
    fun surfacesExpiredInvite() = runBlocking {
        val api = api { 404 to """{"error":"That invite has expired."}""" }
        val failure = runCatching { api.redeem(code) }.exceptionOrNull()
        assertTrue(failure is IOException)
        assertEquals("That invite has expired.", failure?.message)
    }

    @Test
    fun giftsUseOptionAAskFirstRulesAndSanitizeOneLineNotes() {
        // Option A: gifts, powers and full-screen actions ask first; light emotes play directly.
        assertTrue(VisitKind.FLOWER_SHOWER.askBeforeShow && VisitKind.FLOWER_SHOWER.fullScreenFx)
        assertTrue(VisitKind.CAKE.askBeforeShow && VisitKind.CAKE.fullScreenFx)
        assertTrue(VisitKind.FIREWORKS.askBeforeShow && VisitKind.FIREWORKS.fullScreenFx)
        assertTrue(VisitKind.POWER.askBeforeShow && VisitKind.CRACK.askBeforeShow)
        assertTrue(!VisitKind.DANCE.askBeforeShow && !VisitKind.HUG.askBeforeShow && !VisitKind.NUDGE.askBeforeShow)

        assertEquals(VisitKind.FLOWER_SHOWER, VisitKind.fromWire("flower_shower"))
        assertEquals(VisitKind.CAKE, VisitKind.fromWire("cake"))
        assertEquals(VisitKind.FIREWORKS, VisitKind.fromWire("fireworks"))
        assertEquals(VisitKind.SMILE, VisitKind.fromWire("smile"))
        assertEquals(VisitKind.TEXT, VisitKind.fromWire(""))
        assertEquals(VisitKind.UNKNOWN, VisitKind.fromWire("unknown_future_gift"))
        assertTrue(VisitKind.UNKNOWN.askBeforeShow && VisitKind.UNKNOWN.fullScreenFx)
        assertTrue(VisitKind.UNKNOWN !in VisitKind.actions && VisitKind.UNKNOWN !in VisitKind.gifts && VisitKind.UNKNOWN !in VisitKind.powers)

        assertEquals("Happy Birthday!", sanitizeGiftNote("  Happy\nBirthday!  "))
        assertEquals(GIFT_NOTE_MAX_CHARS, sanitizeGiftNote("a".repeat(120)).length)

        val defaultCake = VisitMessage(1, "maya", "billa", VisitKind.CAKE.actionLabel, VisitKind.CAKE)
        assertNull(defaultCake.giftNote())
        assertEquals(VisitKind.CAKE.defaultRevealLine, defaultCake.revealLine())

        val notedCake = VisitMessage(2, "maya", "billa", "Happy Birthday Maya!", VisitKind.CAKE)
        assertEquals("Happy Birthday Maya!", notedCake.giftNote())
        assertEquals("Happy Birthday Maya!", notedCake.revealLine())
    }

    @Test
    fun unknownCharacterPowerAndEffectFallBackGracefullyWithUpdateHint() = runBlocking {
        val api = api {
            200 to """{"messages":[
                {"id":10,"sender":"maya","recipient":"anu","character":"zorp","body":"🛸 UFO laser","kind":"ufo_laser","sent":1000},
                {"id":11,"sender":"maya","recipient":"anu","character":"alien","body":"✨ Superpower","kind":"power","power":"warp_drive","sent":1001},
                {"id":12,"sender":"maya","recipient":"anu","character":"jelly_slime","body":"Hello!","kind":"text","sent":1002}
            ],"firstUnread":10}"""
        }
        val messages = api.history("maya").messages
        // Unknown character + unknown effect -> falls back to default character (monkey) + sparkle + clear update hint
        val unknownEffect = messages[0]
        assertEquals(VisitKind.UNKNOWN, unknownEffect.kind)
        assertEquals("ufo_laser", unknownEffect.wireKind)
        assertEquals("monkey", unknownEffect.renderCharacter().id)
        assertEquals("Update PopPal to see Zorp's UFO laser", unknownEffect.updateHint())
        assertEquals("Update PopPal to see Zorp's UFO laser", unknownEffect.revealLine())

        // Known character (Zorp / alien) + unknown power -> falls back cleanly + clear update hint
        val unknownPower = messages[1]
        assertEquals(VisitKind.POWER, unknownPower.kind)
        assertEquals("alien", unknownPower.renderCharacter().id)
        assertTrue(unknownPower.hasUnknownPower)
        assertEquals("Update PopPal to see Zorp's warp drive", unknownPower.updateHint())
        assertEquals("Update PopPal to see Zorp's warp drive", unknownPower.revealLine())

        // Unknown character + known plain text -> falls back to default character + clear update hint
        val unknownChar = messages[2]
        assertEquals(VisitKind.TEXT, unknownChar.kind)
        assertEquals("monkey", unknownChar.renderCharacter().id)
        assertTrue(unknownChar.hasUnknownCharacter)
        assertEquals("Update PopPal to see Jelly Slime", unknownChar.updateHint())

        // Fallback sparkle full-screen and action effects draw cleanly without crashing
        val bmp = Bitmap.createBitmap(360, 640, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val fx = VisitFullScreenEffects(VisitKind.UNKNOWN, "zorp")
        fx.draw(canvas, 360f, 640f, 0.5f, 2f)
        val actionFx = VisitActionEffects(VisitKind.UNKNOWN, "zorp")
        actionFx.draw(canvas, 180f, 320f, 0.5f, 2f)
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
