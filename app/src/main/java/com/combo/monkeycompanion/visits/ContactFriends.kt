package com.combo.monkeycompanion.visits

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.android.gms.auth.api.identity.GetPhoneNumberHintIntentRequest
import com.google.android.gms.auth.api.identity.Identity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.Locale

/**
 * v10.121 mobile number and friends from contacts.
 * Numbers are put in one form (E.164, like +919876543210) on the phone, so two phones that saved the same friend
 * differently ("098765 43210", "+91 98765-43210") still make the same code. Only SHA-256 of that form goes to the server.
 */
internal object PhoneNumbers {
    private val callingCodes = mapOf(
        "IN" to "91", "US" to "1", "CA" to "1", "GB" to "44", "AE" to "971", "SA" to "966", "QA" to "974", "KW" to "965",
        "OM" to "968", "BH" to "973", "SG" to "65", "MY" to "60", "LK" to "94", "NP" to "977", "BD" to "880", "AU" to "61",
        "NZ" to "64", "DE" to "49", "FR" to "33", "IE" to "353",
    )

    /** The number in E.164 form, or null when it can't be a mobile number. [countryIso] is used for numbers without a +. */
    fun normalize(raw: String, countryIso: String = "IN"): String? {
        val trimmed = raw.trim()
        var digits = trimmed.filter { it.isDigit() }
        if (digits.isEmpty()) return null
        val international = trimmed.startsWith("+") || digits.startsWith("00")
        if (!trimmed.startsWith("+") && digits.startsWith("00")) digits = digits.drop(2)
        val country = countryIso.uppercase(Locale.ROOT)
        val number = if (international) {
            digits
        } else {
            val code = callingCodes[country] ?: return null
            val national = digits.trimStart('0')
            when {
                // people often save Indian numbers as 91XXXXXXXXXX without the +
                country == "IN" && national.length == 12 && national.startsWith("91") -> national
                else -> code + national
            }
        }
        if (number.startsWith("91")) {
            val rest = number.drop(2)
            if (rest.length != 10 || rest[0] !in '6'..'9') return null   // Indian mobiles: 10 digits starting 6–9
        }
        if (number.length !in 8..15 || number[0] == '0') return null
        return "+$number"
    }

    fun hash(e164: String): String =
        MessageDigest.getInstance("SHA-256").digest(e164.toByteArray()).joinToString("") { "%02x".format(it) }

    /** The SIM's country, then the network's, then the phone's language region, then India. */
    fun country(context: Context): String {
        val telephony = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        return listOfNotNull(
            runCatching { telephony?.simCountryIso }.getOrNull(),
            runCatching { telephony?.networkCountryIso }.getOrNull(),
            Locale.getDefault().country,
        ).map { it.uppercase(Locale.ROOT) }.firstOrNull { it.length == 2 } ?: "IN"
    }

    /** How a saved number is shown back: +91 98765 43210. */
    fun pretty(e164: String): String =
        if (e164.startsWith("+91") && e164.length == 13) "+91 ${e164.substring(3, 8)} ${e164.substring(8)}" else e164
}

internal data class PhoneContact(val name: String, val number: String)
internal data class ContactMatches(val onPopPal: List<Pair<PhoneContact, VisitProfile>>, val invite: List<PhoneContact>)

internal object ContactFriends {
    private const val REFRESH_MS = 6 * 60 * 60 * 1000L
    // kept in memory only, so the Friends page doesn't send the contacts again on every visit
    private var last: Pair<Long, ContactMatches>? = null

    fun granted(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    /** Reads names and numbers from the phone's contacts. They stay on the phone. */
    fun read(context: Context, country: String = PhoneNumbers.country(context)): List<PhoneContact> {
        val seen = LinkedHashMap<String, PhoneContact>()
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
            null, null, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " COLLATE NOCASE ASC",
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(0)?.trim().orEmpty()
                val number = PhoneNumbers.normalize(cursor.getString(1).orEmpty(), country) ?: continue
                if (number !in seen) seen[number] = PhoneContact(name.ifEmpty { PhoneNumbers.pretty(number) }, number)
            }
        }
        return seen.values.toList()
    }

    suspend fun find(context: Context, client: VisitClient, force: Boolean = false): ContactMatches {
        last?.let { (at, result) -> if (!force && System.currentTimeMillis() - at < REFRESH_MS) return result }
        val own = client.savedPhone
        val contacts = withContext(Dispatchers.IO) { read(context) }.filter { it.number != own }
        val byHash = contacts.associateBy { PhoneNumbers.hash(it.number) }
        val found = client.matchContacts(byHash.keys.toList())
        val matched = found.mapNotNull { (hash, profile) -> byHash[hash]?.let { it to profile } }
        val matchedNumbers = matched.map { it.first.number }.toSet()
        return ContactMatches(matched, contacts.filter { it.number !in matchedNumbers })
            .also { last = System.currentTimeMillis() to it }
    }

    fun forget() { last = null }

    /** Opens WhatsApp to this contact with the PopPal invite; any other app if WhatsApp isn't there. */
    fun invite(context: Context, contact: PhoneContact, username: String) {
        val text = sharePopPalText(username)
        val whatsApp = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${contact.number.removePrefix("+")}?text=${Uri.encode(text)}"))
        val opened = runCatching { context.startActivity(whatsApp) }.isSuccess
        if (!opened) {
            val sms = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${contact.number}")).putExtra("sms_body", text)
            runCatching { context.startActivity(sms) }
        }
        runCatching { Stars.sharedApp(context) }
    }
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

/** Android's "pick your number" box (Phone Number Hint): no permission and no typing. It doesn't prove the number. */
@Composable
internal fun rememberPhoneHint(onNumber: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK || result.data == null) return@rememberLauncherForActivityResult
        val activity = context.activity() ?: return@rememberLauncherForActivityResult
        runCatching { Identity.getSignInClient(activity).getPhoneNumberFromIntent(result.data) }.getOrNull()
            ?.takeIf { it.isNotBlank() }?.let(onNumber)
    }
    return remember<() -> Unit>(launcher) {
        {
            context.activity()?.let { activity ->
                runCatching {
                    Identity.getSignInClient(activity)
                        .getPhoneNumberHintIntent(GetPhoneNumberHintIntentRequest.builder().build())
                        .addOnSuccessListener { pending ->
                            runCatching { launcher.launch(IntentSenderRequest.Builder(pending).build()) }
                        }
                }
            }
            Unit
        }
    }
}

internal const val PHONE_WHY = "Friends who saved your number can find you on PopPal. Use your real number so they can."

/** Mobile number box with the SIM number offered once when it opens empty. */
@Composable
internal fun PhoneNumberField(value: String, change: (String) -> Unit, enabled: Boolean = true, offerHint: Boolean = true,
                              colors: TextFieldColors = OutlinedTextFieldDefaults.colors()) {
    val context = LocalContext.current
    val country = remember { PhoneNumbers.country(context) }
    // v10.122: the SIM's number is shown the same way as a typed one (+91 98765 43210)
    val hint = rememberPhoneHint { picked -> change(PhoneNumbers.normalize(picked, country)?.let(PhoneNumbers::pretty) ?: picked) }
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (offerHint && value.isBlank() && !asked) { asked = true; hint() } }
    val bad = value.isNotBlank() && PhoneNumbers.normalize(value, country) == null
    OutlinedTextField(value, { change(it.filter { c -> c.isDigit() || c in "+ -()" }.take(20)) }, enabled = enabled,
        label = { Text("Mobile number") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp), colors = colors, isError = bad,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone),
        supportingText = {
            val number = PhoneNumbers.normalize(value, country)
            Text(when {
                bad -> "That doesn't look like a mobile number"
                number != null -> "✓ ${PhoneNumbers.pretty(number)}. $PHONE_WHY"
                else -> PHONE_WHY
            })
        },
        trailingIcon = { TextButton(onClick = hint, enabled = enabled) { Text("Use SIM") } })
}

/**
 * v10.121 Friends page: "From your contacts". Before Android asks, a short note says what is sent (Play wants this),
 * then the people already on PopPal with an Add button, and the rest with a WhatsApp invite.
 */
@Composable
internal fun ContactFriendsSection(
    client: VisitClient, myUsername: String, friends: Set<String>, pending: Set<String>, busy: Boolean,
    add: (VisitProfile) -> Unit,
) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(ContactFriends.granted(context)) }
    var explain by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ContactMatches?>(null) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    var showAll by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok; denied = !ok
    }
    LaunchedEffect(granted, tick) {
        if (!granted) return@LaunchedEffect
        loading = true; failed = null
        runCatching { client.syncPhone() }
        runCatching { ContactFriends.find(context, client, force = tick > 0) }
            .onSuccess { result = it }
            .onFailure { failed = when {
                it is VisitServerException && it.status == 503 -> "Friends from contacts start once PopPal's server update is live."
                it is VisitServerException && it.status == 429 -> it.message ?: "Try again tomorrow."
                else -> "Couldn't check your contacts. Try again."
            } }
        loading = false
    }
    if (explain) AlertDialog(onDismissRequest = { explain = false },
        title = { Text("Find friends from your contacts") },
        text = { Text("PopPal reads the phone numbers in your contacts and turns each one into a scrambled code on your phone. " +
            "Only those codes are sent, to check who already uses PopPal. Names and numbers never leave your phone, " +
            "and the codes aren't stored.") },
        confirmButton = { TextButton(onClick = { explain = false; ask.launch(Manifest.permission.READ_CONTACTS) }) { Text("Continue") } },
        dismissButton = { TextButton(onClick = { explain = false }) { Text("Not now") } })

    Text("From your contacts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    if (!granted) {
        Text(if (denied) "Contacts are off for PopPal. You can still search usernames or share PopPal."
            else "See which of your contacts are already on PopPal.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val permanentlyOff = denied && context.activity()?.shouldShowRequestPermissionRationale(Manifest.permission.READ_CONTACTS) == false
        OutlinedButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
            if (permanentlyOff) runCatching {
                context.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}")))
            } else explain = true
        }) { Text(if (permanentlyOff) "Allow contacts in Settings" else "Find friends from contacts") }
        return
    }
    if (loading && result == null) { Text("Checking your contacts…", color = MaterialTheme.colorScheme.onSurfaceVariant); return }
    failed?.let { message ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(message, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = { tick++ }) { Text("Retry") }
        }
    }
    val found = result ?: return
    val onPopPal = found.onPopPal.filter { (_, p) -> p.handle !in friends }
    if (onPopPal.isEmpty()) Text("None of your contacts are on PopPal yet. Invite them below.",
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    onPopPal.forEach { (contact, profile) ->
        ContactRow(contact.name, "On PopPal as ${profile.displayName}" + (profile.username?.let { " · @$it" } ?: ""), profile) {
            if (profile.handle in pending) Text("Requested", style = MaterialTheme.typography.labelLarge)
            else Button(enabled = !busy, contentPadding = PaddingValues(horizontal = 14.dp), onClick = { add(profile) }) { Text("Add") }
        }
    }
    if (found.invite.isNotEmpty()) {
        Text("Invite to PopPal", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 4.dp))
        val shown = if (showAll) found.invite.take(200) else found.invite.take(8)
        shown.forEach { contact ->
            ContactRow(contact.name, PhoneNumbers.pretty(contact.number), null) {
                OutlinedButton(contentPadding = PaddingValues(horizontal = 12.dp),
                    onClick = { ContactFriends.invite(context, contact, myUsername) }) { Text("Invite") }
            }
        }
        if (!showAll && found.invite.size > shown.size) TextButton(onClick = { showAll = true }) {
            Text("Show more contacts (${found.invite.size - shown.size})")
        }
    }
}

@Composable
private fun ContactRow(title: String, subtitle: String, profile: VisitProfile?, controls: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (profile != null) ChatAvatar(profile, Modifier.size(42.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            controls()
        }
    }
}

/** v10.121 Settings: your mobile number (add, change, remove) and "People who have my number can find me".
 *  v10.122: the number shows from this phone even when the server can't be reached or isn't updated yet. */
@Composable
internal fun PhoneSettings(client: VisitClient, busy: Boolean, attempt: (suspend () -> Unit) -> Unit) {
    val context = LocalContext.current
    var state by remember { mutableStateOf<VisitPhone?>(null) }
    var serverNote by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(client.savedPhone) }
    var editing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload) {
        runCatching { client.phone() }
            .onSuccess { state = it; serverNote = null }
            .onFailure { serverNote = phoneServerNote(it) }
        saved = client.savedPhone
    }
    val country = remember { PhoneNumbers.country(context) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Mobile number", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            val current = state
            val hasNumber = saved != null || current?.saved == true
            if (editing || !hasNumber) {
                PhoneNumberField(draft, { draft = it }, enabled = !busy, offerHint = editing && draft.isBlank())
                val number = PhoneNumbers.normalize(draft, country)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !busy && number != null, onClick = {
                        attempt {
                            try {
                                state = client.savePhone(number!!)
                                serverNote = null
                                note = "Number saved"
                            } catch (e: java.io.IOException) {
                                // kept on this phone; it goes to the server by itself later
                                serverNote = phoneServerNote(e)
                                note = "Number saved on this phone"
                            }
                            saved = client.savedPhone
                            editing = false; draft = ""
                        }
                    }) { Text("Save number") }
                    if (editing) TextButton(onClick = { editing = false; draft = "" }) { Text("Cancel") }
                }
            } else {
                Text(saved?.let { PhoneNumbers.pretty(it) } ?: "Saved", style = MaterialTheme.typography.bodyLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(enabled = !busy, onClick = { editing = true; draft = saved.orEmpty() }) { Text("Change") }
                    TextButton(enabled = !busy, onClick = {
                        attempt { state = client.removePhone(); saved = null; note = "Number removed" }
                    }) { Text("Remove") }
                }
                if (current != null && current.saved) Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("People who have my number can find me")
                        Text("They see you under \"From your contacts\" and can send a friend request.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = current.findable, enabled = !busy, onCheckedChange = { on ->
                        attempt { state = client.setFindableByPhone(on) }
                    })
                }
            }
            serverNote?.let { message ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { reload++ }) { Text("Retry") }
                }
            }
            note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
            Text("PopPal keeps only a scrambled code made from your number, not the number itself.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Plain words for why the number couldn't reach the server. */
internal fun phoneServerNote(error: Throwable): String =
    if (error is VisitServerException && error.status == 503)
        "Saved on this phone. Friends can find you by it once PopPal's server update is live."
    else "Couldn't reach PopPal, so your number is saved on this phone for now."

/**
 * v10.121 for people who started before sign-in was needed: one card on the Friends page to link Google (so a new phone
 * gets the same account back) and add a mobile number (so contacts can find them). It hides once both are done or closed.
 */
@Composable
internal fun SaveAccountCard(client: VisitClient, busy: Boolean, attempt: (suspend () -> Unit) -> Unit, notice: (String) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("friend_visits", Context.MODE_PRIVATE) }
    var closed by remember { mutableStateOf(prefs.getBoolean("save_account_closed", false)) }
    var google by remember { mutableStateOf(client.googleLinked) }
    var phoneSaved by remember { mutableStateOf(client.savedPhone != null) }
    var draft by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { runCatching { client.phone() }.onSuccess { phoneSaved = it.saved || client.savedPhone != null } }
    val needGoogle = GoogleSignIn.available && !google
    if (closed || (!needGoogle && phoneSaved)) return
    val country = remember { PhoneNumbers.country(context) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Save your account", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = { closed = true; prefs.edit().putBoolean("save_account_closed", true).apply() }) { Text("Later") }
            }
            if (needGoogle) {
                Text("Sign in with Google to keep your username, friends and chats if you change or reset your phone.",
                    style = MaterialTheme.typography.bodyMedium)
                Button(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
                    val activity = context.activity()
                    if (activity != null) attempt {
                        try {
                            client.linkGoogle(GoogleSignIn.idToken(activity))
                            google = client.googleLinked
                            notice("Linked with Google")
                        } catch (_: GoogleSignIn.Cancelled) { }
                    }
                }) { Text("Sign in with Google") }
            }
            if (!phoneSaved) {
                PhoneNumberField(draft, { draft = it }, enabled = !busy, offerHint = false)
                val number = PhoneNumbers.normalize(draft, country)
                Button(enabled = !busy && number != null, modifier = Modifier.fillMaxWidth(), onClick = {
                    attempt {
                        val sent = runCatching { client.savePhone(number!!) }
                        phoneSaved = true
                        notice(sent.exceptionOrNull()?.let { phoneServerNote(it) } ?: "Number saved")
                    }
                }) { Text("Save number") }
            }
        }
    }
}
