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
    val streak: Int = 0, val streakEndsAt: Long? = null, val missedVisits: Int = 0, val unreadPreview: String? = null,
)
/** v10.121 your mobile number on the friend server (kept there only as a keyed hash) and "find me by my number". */
internal data class VisitPhone(val saved: Boolean = false, val verified: Boolean = false, val findable: Boolean = true)
internal data class VisitDiscovery(val username: String = "", val discoverable: Boolean = false, val hasCollege: Boolean = false)
internal data class VisitAcceptance(val id: Long, val profile: VisitProfile, val acceptedAt: Long)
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
    val delivery: VisitDelivery = VisitDelivery.PENDING,
    val receipt: VisitReceipt = VisitReceipt.SENT,
    /** v10.90.8: for a ✨ Superpower, which of the sender's powers to play (e.g. "rocket"); null = their first one. */
    val power: String? = null,
    /** Preserved wire kind when [kind] is [VisitKind.UNKNOWN] so we can display its name and upgrade cleanly later. */
    val rawKind: String? = null,
) {
    val wireKind: String get() = rawKind?.takeIf { it.isNotBlank() } ?: kind.wire

    val hasUnknownCharacter: Boolean get() =
        appearance?.let { CustomCompanionSpec.fromJson(it) } == null &&
            CharacterRegistry.all.none { it.id == character }

    val hasUnknownEffect: Boolean get() = kind == VisitKind.UNKNOWN

    val hasUnknownPower: Boolean get() {
        if (kind != VisitKind.POWER || power.isNullOrBlank()) return false
        // v10.118 a guest star: known when this phone has that character and power
        GuestPower.decode(power)?.let { (guest, id) ->
            val ch = CharacterRegistry.all.firstOrNull { it.id == guest } ?: return true
            return ch.powers.none { it.id == id } && ch.hiddenPowers.none { it.id == id } && ch.sendOnlyPowers.none { it.id == id }
        }
        return hasUnknownCharacter || renderCharacter().let { ch ->
            ch.powers.none { it.id == power } && ch.hiddenPowers.none { it.id == power } && ch.sendOnlyPowers.none { it.id == power } }
    }

    fun renderCharacter(): Character = renderVisitCharacter(character, appearance)

    fun displayActionLabel(): String = when {
        kind != VisitKind.UNKNOWN -> kind.actionLabel
        !rawKind.isNullOrBlank() -> "✨ ${formatWireEffectTitle(rawKind)}"
        else -> kind.actionLabel
    }

    /** Friendly update prompt when the sender used a character, power, or effect newer than this app version. */
    fun updateHint(): String? {
        val charLabel = when {
            appearance?.let { CustomCompanionSpec.fromJson(it) } != null -> null
            else -> CharacterRegistry.all.firstOrNull { it.id == character }?.name ?: formatWireCharacterName(character)
        }
        return when {
            hasUnknownEffect -> {
                val effectName = rawKind?.takeIf { it.isNotBlank() }?.let(::formatWireEffectName) ?: "this effect"
                if (charLabel != null) "Update PopPal to see $charLabel's $effectName"
                else "Update PopPal to see $effectName"
            }
            hasUnknownPower && GuestPower.decode(power) != null -> "Update PopPal to see this surprise"
            hasUnknownPower -> {
                val powerName = formatWireEffectName(power!!)
                if (charLabel != null) "Update PopPal to see $charLabel's $powerName"
                else "Update PopPal to see $powerName"
            }
            hasUnknownCharacter -> "Update PopPal to see ${charLabel ?: "this character"}"
            else -> null
        }
    }

    /** Optional 1-line sender note attached to a gift, or null when using the default gift label. */
    fun giftNote(): String? = text.trim().takeIf { trimmed ->
        if (!(kind.isGift || kind == VisitKind.UNKNOWN) || trimmed.isEmpty()) return@takeIf false
        if (trimmed == kind.actionLabel || trimmed == kind.label || trimmed == displayActionLabel()) return@takeIf false
        if (kind == VisitKind.UNKNOWN && !rawKind.isNullOrBlank()) {
            val withoutLeadingSymbol = trimmed.dropWhile { !it.isLetterOrDigit() }.trim()
            if (withoutLeadingSymbol.equals(formatWireEffectName(rawKind), ignoreCase = true)) return@takeIf false
        }
        true
    }

    /** Short line shown in the visitor's cloud bubble during a gift/power reveal. */
    fun revealLine(): String {
        val hint = updateHint()
        val note = giftNote()
        if (hasUnknownEffect || hasUnknownPower) {
            return if (note != null && hint != null) "$note\n$hint" else (hint ?: note ?: kind.defaultRevealLine)
        }
        val base = note ?: kind.defaultRevealLine.ifEmpty { kind.actionLabel }
        return if (hint != null) "$base\n$hint" else base
    }
}

private val wireAcronyms = setOf("ufo", "ai", "dj", "tv", "vip")

internal fun formatWireEffectName(raw: String): String {
    val words = raw.trim().split('_', '-').filter { it.isNotEmpty() }
    if (words.isEmpty()) return "this effect"
    return words.joinToString(" ") { w ->
        val low = w.lowercase()
        if (low in wireAcronyms) low.uppercase() else low
    }
}

internal fun formatWireEffectTitle(raw: String): String {
    val text = formatWireEffectName(raw)
    return text.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
}

internal fun formatWireCharacterName(raw: String): String {
    val words = raw.trim().split('_', '-').filter { it.isNotEmpty() }
    if (words.isEmpty()) return "this character"
    return words.joinToString(" ") { w ->
        val low = w.lowercase()
        if (low in wireAcronyms) low.uppercase()
        else low.replaceFirstChar { it.titlecase() }
    }
}

/**
 * v10.123.1: friend requests, search, contacts and college lists get the sender's look from the friend server's public
 * profile, which keeps only the drawing (no name or id). The parser needs a name, so a made character came back as
 * nothing and every such sender was drawn as Pogo. A missing name and id are filled in here before parsing.
 */
internal fun visitLookJson(appearance: String): String {
    val open = appearance.indexOf('{')
    if (open < 0) return appearance
    val fill = buildString {
        if (!appearance.contains("\"name\"")) append("\"name\":\"Buddy\",")
        if (!Regex("\"id\"\\s*:").containsMatchIn(appearance)) append("\"id\":\"custom_friend\",")
    }
    if (fill.isEmpty()) return appearance
    val rest = appearance.substring(open + 1)
    return appearance.substring(0, open + 1) + (if (rest.trimStart().startsWith("}")) fill.dropLast(1) else fill) + rest
}

private fun renderVisitCharacter(character: String, appearance: String?): Character =
    appearance?.let { CustomCompanionSpec.fromJson(visitLookJson(it)) }
        ?.let { CustomCharacter(it.copy(facePortraitBase64 = "", faceGridColors = emptyList(), torsoGridColors = emptyList())) }
        ?: CharacterRegistry.all.firstOrNull { it.id == character } ?: CharacterRegistry.byId("monkey")!!

internal data class FloatingVisit(val message: VisitMessage, val senderName: String, val journey: Boolean)
internal data class VisitSendResult(val id: Long, val journey: Boolean)
internal data class VisitSyncPage(val messages: List<VisitMessage>, val receipts: List<VisitReceiptUpdate>)
internal data class VisitHistory(val messages: List<VisitMessage>, val firstUnread: Long)
internal data class VisitAppearance(val character: String, val custom: String? = null, val wardrobe: String? = null)

internal enum class VisitCategory { QUICK, GIFT, POWER, ACTION, UNKNOWN }

internal const val GIFT_NOTE_MAX_CHARS = 80

/** v10.116: every power arrives as a surprise; nothing names it (or a guest) until they watch it. */
internal const val SURPRISE_PROMPT = "I brought something for you! May I show?"

/** v10.116: a power counts as a surprise (screen crack, dragon fire, UFO beam and every character's superpowers). */
internal val VisitKind.isSurprise: Boolean get() = category == VisitCategory.POWER
internal const val PROPOSAL_PROMPT = "I have something very special to ask you… May I?"
internal const val PROPOSAL_REVEAL_MS = 10_000L
/** The three answers to a proposal, sent back to the proposer as an ordinary chat line. */
internal val PROPOSAL_ANSWERS = listOf("💖 Yes! I'd love to 💍", "🌸 Let's stay friends 🌸", "⏳ Not now, maybe later")

private val hiddenNoteCharacters = Regex("[\\p{Cc}\u202A-\u202E\u2066-\u2069]")

internal fun sanitizeGiftNote(raw: String): String {
    val cleaned = raw.replace(hiddenNoteCharacters, " ").replace(Regex("\\s+"), " ").trim()
    if (cleaned.isEmpty()) return ""
    var count = 0
    var index = 0
    while (index < cleaned.length && count < GIFT_NOTE_MAX_CHARS) {
        index += java.lang.Character.charCount(cleaned.codePointAt(index))
        count++
    }
    return cleaned.substring(0, index).trimEnd()
}

internal enum class VisitKind(
    val wire: String,
    val label: String,
    val emoji: String = "",
    val category: VisitCategory = VisitCategory.ACTION,
    val askBeforeShow: Boolean = false,
    val fullScreenFx: Boolean = false,
    val defaultPrompt: String = "I want to show you something! May I show?",
    val defaultRevealLine: String = "",
) {
    TEXT("text", "", category = VisitCategory.QUICK),
    HEART("heart", "Heart", category = VisitCategory.QUICK),
    SAFE("safe", "Reached safely", category = VisitCategory.QUICK),
    SMILE("smile", "Smile", category = VisitCategory.QUICK),
    DANCE("dance", "Dance", "💃", VisitCategory.ACTION),
    CRACK("crack", "Screen crack", "⚡", VisitCategory.POWER, askBeforeShow = true, fullScreenFx = true,
        defaultPrompt = SURPRISE_PROMPT, defaultRevealLine = "Gotcha! ⚡"),
    HUG("hug", "Hug", "🤗", VisitCategory.ACTION),
    KISS("kiss", "Kiss", "💋", VisitCategory.ACTION),
    PARTY("party", "Party", "🎉", VisitCategory.ACTION),
    SPLASH("splash", "Splash", "💦", VisitCategory.ACTION),
    POWER("power", "Superpower", "✨", VisitCategory.POWER, askBeforeShow = true, fullScreenFx = true,
        defaultPrompt = SURPRISE_PROMPT, defaultRevealLine = "Power up! ✨"),
    SLEEP("sleep", "Sleep", "💤", VisitCategory.ACTION),
    NUDGE("nudge", "Nudge", "👋", VisitCategory.ACTION),
    FLOWER_SHOWER("flower_shower", "Flower shower", "🌸", VisitCategory.GIFT, askBeforeShow = true, fullScreenFx = true,
        defaultPrompt = "I want to show you something! May I show?", defaultRevealLine = "Flower shower for you!"),
    CAKE("cake", "Surprise cake", "🎂", VisitCategory.GIFT, askBeforeShow = true, fullScreenFx = true,
        defaultPrompt = "I brought a surprise for you! May I show?", defaultRevealLine = "Make a wish!"),
    FIREWORKS("fireworks", "Fireworks", "🎆", VisitCategory.GIFT, askBeforeShow = true, fullScreenFx = true,
        defaultPrompt = "I want to show you something! May I show?", defaultRevealLine = "Celebration time!"),
    // v11.0 any character can send these (they used to be Rangu's, Minmini's and Pori's own powers)
    KOLAM("kolam", "Rangoli kolam", "🪔", VisitCategory.GIFT, askBeforeShow = true, fullScreenFx = true,
        defaultPrompt = "I made something pretty for you! May I show?", defaultRevealLine = "A kolam for you! 🌸"),
    FIREFLIES("fireflies", "Firefly lights", "🌟", VisitCategory.GIFT, askBeforeShow = true, fullScreenFx = true,
        defaultPrompt = "I brought some little lights! May I show?", defaultRevealLine = "Fireflies for you! ✨"),
    DRAGON_FIRE("dragon_fire", "Dragon fire", "🔥", VisitCategory.POWER, askBeforeShow = true, fullScreenFx = true,
        defaultPrompt = SURPRISE_PROMPT, defaultRevealLine = "Rawr! 🔥"),
    UFO_BEAM("ufo_beam", "UFO beam", "🛸", VisitCategory.POWER, askBeforeShow = true, fullScreenFx = true,
        defaultPrompt = SURPRISE_PROMPT, defaultRevealLine = "UFO beam incoming! 🛸✨"),
    // v10.82 proposals: the visitor kneels and asks politely; the friend answers Yes / Let's stay friends / Not now.
    PROPOSE_RING("propose_ring", "Ring", "💍", VisitCategory.GIFT, askBeforeShow = true, fullScreenFx = true,
        defaultPrompt = PROPOSAL_PROMPT, defaultRevealLine = "Will you be mine? 💍"),
    PROPOSE_ROSE("propose_rose", "Red rose", "🌹", VisitCategory.GIFT, askBeforeShow = true, fullScreenFx = true,
        defaultPrompt = PROPOSAL_PROMPT, defaultRevealLine = "This rose is for you… will you be mine? 🌹"),
    PROPOSE_BOUQUET("propose_bouquet", "Bouquet", "💐", VisitCategory.GIFT, askBeforeShow = true, fullScreenFx = true,
        defaultPrompt = PROPOSAL_PROMPT, defaultRevealLine = "These are for you. Can I be your special someone? 💐"),
    PROPOSE_FIREWORKS("propose_fireworks", "Fireworks heart", "🎆", VisitCategory.GIFT, askBeforeShow = true, fullScreenFx = true,
        defaultPrompt = PROPOSAL_PROMPT, defaultRevealLine = "Look up… will you be mine? 💖"),
    PROPOSE_BALLOON("propose_balloon", "Balloon ring", "🎈", VisitCategory.GIFT, askBeforeShow = true, fullScreenFx = true,
        defaultPrompt = PROPOSAL_PROMPT, defaultRevealLine = "A little balloon brought this… will you be mine? 🎈💍"),
    // v11.0 the fireflies gather into a glowing heart
    PROPOSE_FIREFLIES("propose_fireflies", "Firefly heart", "💛", VisitCategory.GIFT, askBeforeShow = true, fullScreenFx = true,
        defaultPrompt = PROPOSAL_PROMPT, defaultRevealLine = "These little lights made a heart… will you be mine? 💛"),
    // v10.113 Minmini's night-light heart: the screen goes dark, red fireflies swarm, then make one big glowing heart
    PROPOSE_NIGHT_HEART("propose_night_heart", "Night-light heart", "🌙", VisitCategory.GIFT, askBeforeShow = true, fullScreenFx = true,
        defaultPrompt = PROPOSAL_PROMPT, defaultRevealLine = "I lit up the night for you… will you be mine? 💖"),
    // v10.114 Zoe's spray-paint proposal: a big red heart, "Will you be mine?" and two boxes that both say YES
    PROPOSE_SPRAY_HEART("propose_spray_heart", "Spray-paint heart", "🎨", VisitCategory.GIFT, askBeforeShow = true, fullScreenFx = true,
        defaultPrompt = PROPOSAL_PROMPT, defaultRevealLine = "I painted this on your screen… will you be mine? 💖"),
    // Fallback for future server-accepted effects not yet shipped in this app version.
    UNKNOWN("", "New effect", "✨", VisitCategory.UNKNOWN, askBeforeShow = true, fullScreenFx = true,
        defaultPrompt = "I want to show you something new! May I show?", defaultRevealLine = "Update PopPal to see this effect! ✨");

    val isAction get() = emoji.isNotEmpty()
    val isGift get() = category == VisitCategory.GIFT
    val isProposal get() = wire.startsWith("propose_")
    val actionLabel get() = "$emoji $label"

    companion object {
        val quick = listOf(HEART, NUDGE, SAFE)
        val actions = entries.filter { it.isAction && it != UNKNOWN }
        val gifts = entries.filter { it.isGift && !it.isProposal }
        val proposals = entries.filter { it.isProposal }
        val powers = entries.filter { it.category == VisitCategory.POWER }
        val emotes = entries.filter { it.category == VisitCategory.ACTION && it.isAction }
        fun fromWire(value: String): VisitKind {
            if (value.isBlank()) return TEXT
            return entries.firstOrNull { it != UNKNOWN && it.wire == value } ?: UNKNOWN
        }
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
            VisitPeer(it.profile(), it.getInt("unread"), it.optLong("latest"), it.stringOrNull("preview"), it.optLong("preview_at"), it.optInt("streak"),
                if (it.has("streak_ends_at")) it.optLong("streak_ends_at") else null)
        }, result.optBoolean("google", false))
    }

    /** v10.56: link this account to the Google account behind [idToken]. */
    suspend fun linkGoogle(idToken: String): Boolean = call("google/link", JSONObject().put("id_token", idToken)).optBoolean("google")

    /** v10.56: a new phone takes over the account linked to this Google account. */
    suspend fun restoreGoogle(idToken: String): VisitProfile =
        call("google/restore", JSONObject().put("id_token", idToken)).getJSONObject("profile").profile()

    suspend fun registerPushToken(token: String) {
        call("push/register", JSONObject().put("token", token))
    }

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

    // v10.121 mobile number: only SHA-256 of the E.164 number is sent
    suspend fun phone(hash: String? = null, remove: Boolean = false, findable: Boolean? = null): VisitPhone {
        val body = if (hash == null && !remove && findable == null) null else JSONObject().apply {
            if (remove) put("hash", JSONObject.NULL) else if (hash != null) put("hash", hash)
            if (findable != null) put("findable", findable)
        }
        val result = call("phone", body)
        return VisitPhone(result.optBoolean("phone"), result.optBoolean("verified"), result.optBoolean("findable", true))
    }

    /** Hashed contact numbers in, the PopPal accounts they belong to out (hash to profile). */
    suspend fun matchContacts(hashes: List<String>): List<Pair<String, VisitProfile>> =
        call("contacts/match", JSONObject().put("hashes", JSONArray(hashes))).getJSONArray("matches").objects().map {
            it.getString("hash") to it.getJSONObject("profile").profile()
        }

    suspend fun findUser(username: String): VisitProfile? =
        call("search", query = listOf("username" to username)).optJSONObject("profile")?.profile()

    suspend fun college(): List<VisitProfile> = call("college").getJSONArray("peers").objects().map { it.profile() }

    suspend fun requests(): List<VisitRequest> = call("requests").getJSONArray("requests").objects().map {
        VisitRequest(it.getLong("id"), it.getBoolean("incoming"), it.getJSONObject("profile").profile())
    }

    suspend fun acceptedRequests(): List<VisitAcceptance> =
        call("activity").getJSONArray("accepted").objects().map {
            VisitAcceptance(it.getLong("id"), it.getJSONObject("profile").profile(), it.getLong("accepted_at"))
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

    /** v10.124: the server removes the account and everything it keeps about it. */
    suspend fun deleteAccount() {
        call("account/delete", JSONObject().put("confirm", "DELETE"))
    }

    suspend fun history(handle: String): VisitHistory {
        val result = call("messages/$handle")
        return VisitHistory(result.getJSONArray("messages").objects().map { it.message() }, result.optLong("firstUnread"))
    }

    suspend fun syncPage(after: Long, receiptsAfter: Long): VisitSyncPage {
        val result = call("sync", query = listOf("after" to after.toString(), "receipts_after" to receiptsAfter.toString()))
        val receipts = result.optJSONArray("receipts")?.objects().orEmpty().map {
            VisitReceiptUpdate(it.getLong("revision"), it.getLong("id"), VisitReceipt.fromWire(it.getString("receipt")))
        }
        return VisitSyncPage(result.getJSONArray("messages").objects().map { it.message() }, receipts)
    }

    suspend fun delivered(ids: List<Long>) {
        call("receipts/delivered", JSONObject().put("ids", JSONArray(ids)))
    }

    suspend fun actionSettings(settings: VisitActionSettings? = null): VisitActionSettings {
        val body = settings?.let { JSONObject().put("mode", it.mode).put("chosen", JSONArray(it.chosen)) }
        val response = call("action-settings", body)
        val chosen = response.getJSONArray("chosen")
        return VisitActionSettings(response.getString("mode"), List(chosen.length(), chosen::getString).toSet())
    }

    suspend fun send(
        handle: String, text: String, nonce: String, kind: VisitKind, appearance: VisitAppearance, journey: Boolean = false,
        power: String? = null,
    ): VisitSendResult {
        val result = call("messages/$handle", appearance.toJson().put("text", text).put("nonce", nonce)
            .put("kind", kind.wire).put("keep_profile", true).put("journey", journey).put("power", power))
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

    private suspend fun call(route: String, body: JSONObject? = null, query: List<Pair<String, String>> = emptyList()): JSONObject =
        withContext(Dispatchers.IO) {
            val url = origin.newBuilder().addPathSegments("v1/$route").apply {
                query.forEach { (name, value) -> addQueryParameter(name, value) }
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

    private fun JSONObject.message(): VisitMessage {
        val wire = optString("kind")
        val kind = VisitKind.fromWire(wire)
        return VisitMessage(getLong("id"), getString("sender"), getString("character"), getString("body"),
            kind, stringOrNull("appearance"), stringOrNull("wardrobe"),
            optLong("sent"), optString("recipient"), !isNull("read_at"),
            receipt = if (!isNull("read_at")) VisitReceipt.READ else VisitReceipt.fromWire(optString("receipt")),
            power = stringOrNull("power"),
            rawKind = wire.takeIf { kind == VisitKind.UNKNOWN && it.isNotBlank() })
    }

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
        set(value) {
            preferences.edit().putBoolean("overlay", value).apply()
            overlayRevision.update { it + 1 }
            if (!value) FriendVisitService.stop(app)
        }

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
            VisitPush.syncToken(app)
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
        preferences.edit().remove("push_synced:$endpoint").apply()
        VisitPush.syncToken(app)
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
        withContext(Dispatchers.IO) {
            archive.saveHome(account)
            // v10.119.2: one account on two phones: what the other phone already read is not shown again here
            for (peer in account.peers.filter { it.unread == 0 }) {
                if (archive.seenElsewhere(peer.profile.handle) > 0) VisitNotifications.clear(app, peer.profile.handle)
            }
        }
        for (page in 0 until 8) {
            val (after, receiptsAfter) = withContext(Dispatchers.IO) { archive.cursor() to archive.receiptCursor() }
            val result = api.syncPage(after, receiptsAfter)
            val watched = withContext(Dispatchers.IO) {
                archive.savePage(account.profile.handle, result.messages)
                archive.saveReceipts(result.receipts)
            }
            // v10.117: a friend watched your surprise: a star (one per friend per day)
            if (watched.isNotEmpty()) {
                val names = runCatching { cachedChats()?.peers?.associate { it.profile.handle to it.profile.displayName } }.getOrNull().orEmpty()
                watched.distinct().forEach { handle -> runCatching { Stars.friendWatched(app, handle, name = names[handle]) } }
            }
            if (result.messages.size < 100 && result.receipts.size < 100) break
        }
        chatsChanged.update { it + 1 }
        flushDeliveryReceipts()
        flushReadReceipts()
        tryFlushReturns()
        checkNotNull(cachedChats()).also { home ->
            // v10.108 streak reminders and milestones; the good-morning job booked again (in case the phone restarted)
            runCatching { FriendRituals.onHome(app, home); FriendRituals.schedule(app) }
        }
    }

    suspend fun cachedThread(handle: String): List<VisitMessage> = withContext(Dispatchers.IO) { archive.thread(handle) }

    suspend fun markChatRead(handle: String, ids: List<Long>) {
        presentationLock.withLock {
            withContext(Dispatchers.IO) {
                archive.markRead(handle, ids)
                lockedNotified.removeAll(ids.toSet())
                VisitNotifications.clear(app, handle)
            }
        }
        chatsChanged.update { it + 1 }
        try { flushReadReceipts() } catch (_: IOException) { /* the read stays in the outbox and goes with the next sync */ }
        tryFlushReturns()
    }

    private suspend fun flushDeliveryReceipts() {
        try {
            val pending = withContext(Dispatchers.IO) { archive.pendingDeliveries() }
            if (pending.isEmpty()) return
            api.delivered(pending)
            withContext(Dispatchers.IO) { archive.confirmDeliveries(pending) }
        } catch (_: IOException) {
            // A saved message stays in the outbox until the Worker acknowledges it.
        }
    }

    private suspend fun flushReadReceipts() = readLock.withLock {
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

    /**
     * [keepForOverlay] (screen locked, overlay on): post the notification but don't mark the messages delivered,
     * so the friend's character still walks in with them after the phone is unlocked.
     */
    suspend fun notifyUnread(home: VisitHome, keepForOverlay: Boolean = false) = presentationLock.withLock {
        if (!VisitNotifications.canPostMessages(app)) return@withLock
        withContext(Dispatchers.IO) {
            for (peer in home.peers.filter { it.unread > 0 }) {
                val ids = archive.pendingIncoming(peer.profile.handle)
                if (keepForOverlay) {
                    val fresh = ids.filterNot { it in lockedNotified }
                    if (fresh.isNotEmpty() && VisitNotifications.post(app, peer)) lockedNotified.addAll(fresh)
                    continue
                }
                if (ids.isNotEmpty() && VisitNotifications.post(app, peer)) {
                    archive.claim(ids, VisitDelivery.NOTIFICATION)
                }
            }
        }
        tryFlushReturns()
    }

    fun scheduleNotifications() = VisitNotifications.schedule(app)

    /** A stable Android tag and the shared lock keep concurrent polls from posting twice. */
    suspend fun notifyRequests(requests: List<VisitRequest>? = null) = requestLock.withLock {
        if (!registered) return@withLock
        val incoming = (requests ?: api.requests()).filter { it.incoming }
        val key = "seen_requests:$endpoint"
        val seen = preferences.getStringSet(key, emptySet()).orEmpty()
        val current = incoming.map { it.id.toString() }.toSet()
        (seen - current).mapNotNull(String::toLongOrNull).forEach { VisitNotifications.clearRequest(app, it) }
        val posted = incoming.filter { it.id.toString() !in seen && VisitNotifications.postRequest(app, it) }
        preferences.edit().putStringSet(key, (seen intersect current) + posted.map { it.id.toString() }).apply()
    }

    suspend fun acceptedRequests(): List<VisitAcceptance> = try {
        api.acceptedRequests()
    } catch (error: VisitServerException) {
        if (error.status == 404) emptyList() else throw error
    }

    private val acceptancesKey get() = "activity_seen_acceptances:$endpoint"

    fun unseenAcceptances(events: List<VisitAcceptance>): Int {
        val seen = preferences.getStringSet(acceptancesKey, emptySet()).orEmpty()
        return events.count { it.id.toString() !in seen }
    }

    fun seeAcceptances(events: List<VisitAcceptance>) {
        preferences.edit().putStringSet(acceptancesKey, events.mapTo(mutableSetOf()) { it.id.toString() }).apply()
    }

    /** Advertise a pending visit on Home or in a banner, then release the sender's round trip. */
    suspend fun presentInApp(home: VisitHome, except: String? = null, showAll: Boolean = false): VisitPeer? = presentationLock.withLock {
        withContext(Dispatchers.IO) {
            var newest: VisitPeer? = null
            for (peer in home.peers.filter { it.unread > 0 && it.profile.handle != except }) {
                val ids = archive.pendingIncoming(peer.profile.handle)
                if (archive.claim(ids, VisitDelivery.IN_APP).isNotEmpty()) {
                    if (newest == null) newest = peer
                    if (!showAll) break
                }
            }
            newest
        }
    }

    suspend fun claimStage(id: Long): Boolean = presentationLock.withLock {
        withContext(Dispatchers.IO) { archive.claim(listOf(id), VisitDelivery.STAGE).isNotEmpty() }
    }

    suspend fun pendingOverlay(incoming: List<FloatingVisit>): List<FloatingVisit> = withContext(Dispatchers.IO) {
        val merged = linkedMapOf<Long, FloatingVisit>()
        for (v in archive.pendingLocalVisits()) merged[v.message.id] = v
        for (v in incoming) {
            if (archive.delivery(v.message.id) == VisitDelivery.PENDING) merged[v.message.id] = v
        }
        merged.values.sortedBy { it.message.id }
    }

    suspend fun claimOverlay(incoming: List<FloatingVisit>, returnAfter: Long): List<FloatingVisit> = presentationLock.withLock {
        withContext(Dispatchers.IO) {
            val claimed = archive.claim(incoming.map { it.message.id }, VisitDelivery.OVERLAY, returnAfter)
            lockedNotified.removeAll(claimed)
            val result = incoming.filter { it.message.id in claimed }
            result.mapTo(hashSetOf()) { it.message.sender }.forEach { VisitNotifications.clear(app, it) }
            result
        }
    }

    fun requeueForOverlaySync(peer: String) {
        if (!registered) return
        archive.requeuePeerForOverlay(peer)
    }

    suspend fun notifyMissedVisit(peerHandle: String) = presentationLock.withLock {
        val peer = cachedChats()?.peers?.firstOrNull { it.profile.handle == peerHandle && it.unread > 0 } ?: return@withLock
        withContext(Dispatchers.IO) { VisitNotifications.post(app, peer) }
    }

    /** Returns true when a visit is missed for the first time (so its notification is posted once). */
    suspend fun finishOverlay(ids: List<Long>, missed: Boolean, attached: Boolean = true): Boolean = withContext(Dispatchers.IO) {
        archive.finishOverlay(ids, missed, attached)
    }

    private suspend fun tryFlushReturns() {
        try {
            flushReturns()
        } catch (_: IOException) {
            // The durable receipts can be retried after reconnecting.
        }
    }

    private suspend fun flushReturns() = returnLock.withLock {
        val key = "visit_returns:$endpoint"
        val legacy = preferences.getStringSet(key, emptySet()).orEmpty().mapNotNull(String::toLongOrNull)
        val pending = withContext(Dispatchers.IO) { archive.pendingReturns() }
        for (id in (legacy + pending).distinct().take(24)) {
            try {
                api.returnVisit(id)
            } catch (failure: VisitServerException) {
                if (failure.status != 404) throw failure
            }
            withContext(Dispatchers.IO) { archive.confirmReturn(id) }
            if (id in legacy) {
                val remaining = preferences.getStringSet(key, emptySet()).orEmpty() - id.toString()
                preferences.edit().putStringSet(key, remaining).apply()
            }
        }
    }

    suspend fun registerPushToken(token: String) = pushLock.withLock {
        val clean = token.trim()
        if (clean.isEmpty() || !registered) return@withLock
        val syncedKey = "push_synced:$endpoint"
        if (preferences.getString(syncedKey, null) == clean) return@withLock
        api.registerPushToken(clean)
        preferences.edit().putString(syncedKey, clean).apply()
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
    suspend fun disconnect(handle: String) = api.disconnect(handle).also { FriendRituals.forget(app, handle) }
    suspend fun discovery(draft: VisitDiscovery? = null, collegeCode: String? = null) = api.discovery(draft, collegeCode)
    suspend fun findUser(username: String) = api.findUser(username)

    // v10.121 mobile number and contacts. The number itself stays on this phone (to show it in Settings).
    // v10.122: the number is kept on the phone first, even when the server can't take it yet (for example before the
    // server update is live), and sent again later by [syncPhone]. Before, a failed save left nothing to show.
    val savedPhone: String? get() = preferences.getString("phone:$endpoint", null)
    /** True while the saved number still has to reach the server. */
    val phonePending: Boolean get() = preferences.getBoolean("phone_pending:$endpoint", false)
    suspend fun phone(): VisitPhone {
        syncPhone()
        return api.phone().also {
            if (!it.saved && !phonePending) preferences.edit().remove("phone:$endpoint").apply()
        }
    }
    suspend fun savePhone(e164: String, findable: Boolean? = null): VisitPhone {
        preferences.edit().putString("phone:$endpoint", e164).putBoolean("phone_pending:$endpoint", true).apply()
        ContactFriends.forget()
        return api.phone(hash = PhoneNumbers.hash(e164), findable = findable).also {
            preferences.edit().putBoolean("phone_pending:$endpoint", false).apply()
        }
    }
    /** Sends a number that was saved on this phone but didn't reach the server yet. Quiet if it still can't. */
    suspend fun syncPhone(): Boolean {
        val number = savedPhone ?: return false
        if (!phonePending) return true
        return runCatching { api.phone(hash = PhoneNumbers.hash(number)) }
            .onSuccess { preferences.edit().putBoolean("phone_pending:$endpoint", false).apply() }.isSuccess
    }
    suspend fun removePhone(): VisitPhone {
        // a number that never reached the server only needs to go from this phone
        if (!phonePending) api.phone(remove = true)
        preferences.edit().remove("phone:$endpoint").remove("phone_pending:$endpoint").apply()
        return VisitPhone()
    }
    suspend fun setFindableByPhone(on: Boolean): VisitPhone = api.phone(findable = on)
    /** The server takes 200 at a time. */
    suspend fun matchContacts(hashes: List<String>): List<Pair<String, VisitProfile>> =
        hashes.chunked(200).flatMap { api.matchContacts(it) }
    suspend fun college() = api.college()
    suspend fun requests() = api.requests()
    suspend fun requestFriend(handle: String): String {
        runCatching { syncAvatar() }
        return api.requestFriend(handle)
    }
    suspend fun respondFriend(id: Long, accept: Boolean) = requestLock.withLock {
        api.respondFriend(id, accept)
        VisitNotifications.clearRequest(app, id)
    }
    suspend fun report(handle: String, reason: String) = api.report(handle, reason)

    /**
     * v10.124 Settings > Delete my account. The server deletes the account first (profile, username, friends,
     * messages, requests, Google link, number, push token); only then does this phone forget its friend data:
     * chats, sign-in key and friend settings. Your character, stars and powers stay on the phone.
     * A server that doesn't know the request yet answers 404, and nothing is removed.
     */
    suspend fun deleteAccount() = avatarLock.withLock {
        if (registered) api.deleteAccount()
        withContext(Dispatchers.IO) { forgetAccountOnThisPhone() }
    }

    private fun forgetAccountOnThisPhone() {
        FriendVisitService.stop(app)
        VisitNotifications.forgetAll(app)
        VisitChatStore.forget(app, endpoint)
        synchronized(tokenLock) {
            val scope = MessageDigest.getInstance("SHA-256").digest(endpoint.toByteArray())
                .joinToString("") { "%02x".format(it.toInt() and 0xff) }
            AtomicFile(File(app.noBackupFilesDir, "visit-$scope")).delete()
        }
        preferences.edit().clear().commit()
        for (name in listOf("settai_proposals", "settai_friend_looks")) {
            app.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
        }
        lastAvatar = null
    }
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
            FriendRituals.forget(app, handle)   // v10.108 no more good-morning visits to someone you blocked
            withContext(Dispatchers.IO) { archive.hidePeer(handle) }
            VisitNotifications.clear(app, handle)
            chatsChanged.update { it + 1 }
        }
    }

    suspend fun history(handle: String) = api.history(handle)
    suspend fun send(handle: String, text: String, nonce: String, kind: VisitKind = VisitKind.TEXT): Long {
        val avatar = selectedAppearance()
        // v10.90.8: a ✨ Superpower carries the picked power's id in place of a note
        val power = if (kind == VisitKind.POWER) VisitPowerShow.cleanId(text) else null
        val payloadText = if (kind.isGift) sanitizeGiftNote(text) else if (power != null) "" else text
        val result = api.send(handle, payloadText, nonce, kind, avatar,
            journey = overlayEnabled && MonkeyOverlayService.running, power = power)
        app.getSharedPreferences("settai_v3", Context.MODE_PRIVATE).edit().putBoolean("sent_first_visit", true).apply()   // v10.72 Get started
        withContext(Dispatchers.IO) {
            archive.accountHandle()?.let { sender ->
                val body = when {
                    kind == VisitKind.TEXT -> text.trim()
                    kind == VisitKind.HEART -> "❤️"
                    kind == VisitKind.SMILE -> "😊"
                    kind.isGift && payloadText.isNotEmpty() -> payloadText
                    kind.isAction -> kind.actionLabel
                    else -> kind.label
                }
                archive.saveOutgoing(VisitMessage(result.id, sender, avatar.character, body, kind,
                    avatar.custom, avatar.wardrobe, System.currentTimeMillis(), handle, power = power))
            }
        }
        chatsChanged.update { it + 1 }
        if (result.journey) MonkeyOverlayService.noteOutgoingVisit(app, result.id)
        return result.id
    }
    suspend fun floatingVisits() = api.floatingVisits()
    suspend fun pendingJourneys(ids: Collection<Long>) = api.pendingJourneys(ids)

    suspend fun read(handle: String, id: Long) = api.read(handle, id)

    internal fun selectedAppearance(): VisitAppearance {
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
        private val presentationLock = Mutex()
        private val requestLock = Mutex()
        private val returnLock = Mutex()
        private val readLock = Mutex()
        private val pushLock = Mutex()
        val chatsChanged = MutableStateFlow(0L)
        val overlayRevision = MutableStateFlow(0L)
        private val lockedNotified = java.util.Collections.synchronizedSet(HashSet<Long>())
        private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private var lastAvatar: Pair<String, VisitAppearance>? = null

        fun queueAvatarSync(context: Context) {
            val client = VisitClient(context)
            if (!client.registered) return
            VisitPush.syncToken(context)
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
