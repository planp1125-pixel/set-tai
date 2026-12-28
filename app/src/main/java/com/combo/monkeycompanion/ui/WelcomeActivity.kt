package com.combo.monkeycompanion.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.visits.GoogleSignIn
import com.combo.monkeycompanion.visits.VisitClient
import com.combo.monkeycompanion.visits.VisitDiscovery
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * v10.70: first-launch welcome. Every character takes a turn waving hello, then: Google or no account,
 * name + @username (live "free" check) + Man / Woman / Boy / Girl, then the photo step.
 */
class WelcomeActivity : ComponentActivity() {
    private val bg = Color(0xFF1B1A20); private val card = Color(0xFF26242D); private val line = Color(0xFF3A3644)
    private val text = Color(0xFFF7F2EA); private val muted = Color(0xFFBDB6C8); private val accent = Color(0xFFE2585E)
    private val ok = Color(0xFF5FD0B4)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val client = VisitClient(this)
        setContent {
            var step by remember { mutableIntStateOf(0) }
            var pendingMakeCharacter by remember { mutableStateOf(true) }
            var googleToken by remember { mutableStateOf<String?>(null) }
            var busy by remember { mutableStateOf(false) }
            var error by remember { mutableStateOf<String?>(null) }
            // v10.121: new users sign in with Google; "start without an account" shows only if Google sign-in fails
            var googleFailed by remember { mutableStateOf(false) }
            fun finishOrAskVisits(makeCharacter: Boolean) {
                if (Settings.canDrawOverlays(this@WelcomeActivity)) {
                    done(this@WelcomeActivity, makeCharacter)
                } else {
                    pendingMakeCharacter = makeCharacter
                    step = 2
                }
            }
            Box(Modifier.fillMaxSize().background(bg).systemBarsPadding()) {
                when (step) {
                    0 -> Welcome(busy, error, googleFailed,
                        google = {
                            busy = true; error = null
                            lifecycleScope.launch {
                                val token = runCatching { GoogleSignIn.idToken(this@WelcomeActivity) }.getOrNull()
                                if (token == null) { busy = false; googleFailed = true; error = "Google sign-in didn't finish. Try again, or start without an account."; return@launch }
                                // an existing account comes straight back (new phone / reinstall)
                                if (runCatching { client.restoreWithGoogle(token) }.isSuccess && client.savedName != null) {
                                    busy = false
                                    finishOrAskVisits(false)
                                } else { googleToken = token; busy = false; step = 1 }
                            }
                        },
                        guest = { step = 1 })
                    1 -> NameStep(client, busy, error, back = { step = 0 }) { name, username, who, phone ->
                        busy = true; error = null
                        lifecycleScope.launch {
                            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("who", who).apply()
                            val result = runCatching {
                                client.saveNameOnDevice(name)
                                if (client.configured) {
                                    client.syncName()
                                    if (username.isNotEmpty()) client.discovery(VisitDiscovery(username, true))
                                    googleToken?.let { runCatching { client.linkGoogle(it) } }
                                    // v10.121: the number lets friends who saved it find you; a server without it set up skips it
                                    phone?.let { runCatching { client.savePhone(it) } }
                                }
                            }
                            busy = false
                            result.onSuccess { finishOrAskVisits(true) }
                                .onFailure { error = it.message?.takeIf { m -> "taken" in m.lowercase() }?.let { "That username is taken. Try another." }
                                    ?: "Couldn't save. Check your internet and try again." }
                        }
                    }
                    else -> ScreenVisitsStep(
                        allow = {
                            runCatching {
                                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                            }
                        },
                        proceed = { done(this@WelcomeActivity, pendingMakeCharacter) },
                    )
                }
            }
        }
    }

    @Composable private fun Welcome(busy: Boolean, error: String?, googleFailed: Boolean, google: () -> Unit, guest: () -> Unit) {
        val cast = remember { CharacterRegistry.all }
        var index by remember { mutableIntStateOf(0) }
        // v10.82: PopPal is for adults (18+); this must be ticked before going on
        val prefs = remember { getSharedPreferences("settai_v3", MODE_PRIVATE) }
        var adult by remember { mutableStateOf(prefs.getBoolean("adult_ok", false)) }
        LaunchedEffect(Unit) { while (true) { delay(2400); index = (index + 1) % cast.size } }
        Column(Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(24.dp))
            Text("PopPal", color = text, fontSize = 42.sp, fontWeight = FontWeight.ExtraBold)
            Text("Your friends, right on your screen", color = muted, fontSize = 15.sp)
            Box(Modifier.padding(top = 20.dp).size(260.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(220.dp).background(accent.copy(alpha = 0.14f), CircleShape))
                AndroidView(
                    factory = { CharacterPreviewView(it, cast[0]).apply { state = MonkeyState.WAVE } },
                    update = { v -> if (v.who.id != cast[index].id) { v.who = cast[index]; v.state = MonkeyState.WAVE } },
                    modifier = Modifier.size(240.dp))
            }
            Text("${cast[index].name} says hi!", color = text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                cast.indices.forEach { i -> Box(Modifier.size(if (i == index) 8.dp else 5.dp).background(if (i == index) accent else line, CircleShape)) }
            }
            Spacer(Modifier.height(20.dp))
            Text("Send your character to your friends", color = text, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            Text("They walk onto your friends' screens, wave, dance and bring surprises.", color = muted, fontSize = 15.sp,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.weight(1f))
            error?.let { Text(it, color = accent, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(bottom = 8.dp)) }
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = adult, onCheckedChange = { adult = it; prefs.edit().putBoolean("adult_ok", it).apply() },
                    colors = CheckboxDefaults.colors(checkedColor = accent))
                Text("I'm 18 or older", color = text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            // v10.70.2: hidden until Google sign-in is set up (client ID in the build), so nobody hits an error
            val googleReady = com.combo.monkeycompanion.BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()
            if (googleReady) Button(onClick = google, enabled = !busy && adult, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1F1F1F))) {
                Text(if (busy) "Signing in…" else "G   Continue with Google", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            }
            if (!googleReady || googleFailed || com.combo.monkeycompanion.DemoBuild.ON) OutlinedButton(onClick = guest, enabled = !busy && adult, modifier = Modifier.padding(top = 12.dp).fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(28.dp)) { Text("Start without an account", color = text, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            else Text("Signing in keeps your friends if you change phones.", color = muted, fontSize = 13.sp,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
            Text("Your photo never leaves your phone.", color = muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
        }
    }

    @Composable private fun NameStep(client: VisitClient, busy: Boolean, error: String?, back: () -> Unit,
                                     next: (String, String, String, String?) -> Unit) {
        var name by remember { mutableStateOf(client.savedName.orEmpty()) }
        var phone by remember { mutableStateOf(client.savedPhone.orEmpty()) }
        val country = remember { com.combo.monkeycompanion.visits.PhoneNumbers.country(this@WelcomeActivity) }
        val phoneE164 = com.combo.monkeycompanion.visits.PhoneNumbers.normalize(phone, country)
        var username by remember { mutableStateOf("") }
        var who by remember { mutableStateOf("man") }
        var free by remember { mutableStateOf<Boolean?>(null) }
        val clean = username.trim().removePrefix("@").lowercase()
        val validUser = clean.matches(Regex("[a-z0-9_]{3,24}"))
        LaunchedEffect(clean) {
            free = null
            if (!validUser || !client.configured) return@LaunchedEffect
            delay(450)
            free = runCatching { client.findUser(clean) == null }.getOrNull()
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            TextButton(onClick = back, enabled = !busy) { Text("‹ Back", color = muted, fontSize = 16.sp) }
            Text("What should friends call you?", color = text, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Text("Friends find you by your username, like on Instagram.", color = muted, fontSize = 15.sp)
            field("Your name", name) { name = it.take(30) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                field("Username", username, prefix = "@") { username = it.trim().removePrefix("@").lowercase().take(24) }
                val hint = when {
                    username.isEmpty() -> "3–24 letters, numbers or _" to muted
                    !validUser -> "Only letters, numbers or _ (3–24)" to accent
                    free == true -> "@$clean is free" to ok
                    free == false -> "@$clean is taken" to accent
                    else -> "Checking…" to muted
                }
                Text(hint.first, color = hint.second, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            // v10.121: mobile number, offered from the SIM; friends who saved it see you in "From your contacts"
            if (client.configured) com.combo.monkeycompanion.visits.PhoneNumberField(phone, { phone = it }, enabled = !busy,
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = text, unfocusedTextColor = text,
                    focusedBorderColor = ok, unfocusedBorderColor = line, focusedLabelColor = muted, unfocusedLabelColor = muted,
                    cursorColor = accent, focusedSupportingTextColor = muted, unfocusedSupportingTextColor = muted))
            Text("What should your character look like?", color = muted, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("man" to "Man", "woman" to "Woman", "boy" to "Boy", "girl" to "Girl").forEach { (id, label) ->
                    val on = who == id
                    Box(Modifier.weight(1f).height(46.dp).background(if (on) Color(0xFF3A2226) else card, RoundedCornerShape(14.dp))
                        .border(2.dp, if (on) accent else line, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center) {
                        TextButton(onClick = { who = id }, modifier = Modifier.fillMaxSize()) {
                            Text(label, color = if (on) text else muted, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            error?.let { Text(it, color = accent, fontSize = 13.sp) }
            Button(onClick = { next(name.trim(), if (validUser) clean else "", who, phoneE164) },
                enabled = !busy && name.trim().length >= 2 && (username.isEmpty() || (validUser && free != false)) &&
                    (phone.isBlank() || phoneE164 != null),
                modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = bg)) {
                Text(if (busy) "Saving…" else "Next: make my character", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            }
            Text("Next, pick a photo and we draw your cartoon. You can change these later in Me.", color = muted, fontSize = 13.sp,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }

    @Composable private fun ScreenVisitsStep(allow: () -> Unit, proceed: () -> Unit) {
        val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
        val granted = remember(lifecycle) { Settings.canDrawOverlays(this@WelcomeActivity) }
        LaunchedEffect(Unit) {
            if (android.os.Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 419)
            }
        }
        LaunchedEffect(granted, lifecycle) {
            if (granted && lifecycle == Lifecycle.State.RESUMED) proceed()
        }
        Column(
            Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(36.dp))
            Box(Modifier.size(160.dp).background(accent.copy(alpha = 0.14f), CircleShape), contentAlignment = Alignment.Center) {
                AndroidView(
                    factory = { CharacterPreviewView(it, CharacterRegistry.current).apply { state = MonkeyState.WAVE } },
                    modifier = Modifier.size(140.dp),
                )
            }
            Spacer(Modifier.height(28.dp))
            Text("Let friends visit your screen", color = text, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Text(
                "When a friend sends a message or gift, their character walks onto your screen — even when your own character isn't floating.",
                color = muted, fontSize = 15.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "You can switch this on or off anytime in Friends or Me.",
                color = ok, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.weight(1f))
            Button(
                onClick = allow,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = bg),
            ) {
                Text("Allow screen visits", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            }
            TextButton(
                onClick = proceed,
                modifier = Modifier.padding(top = 8.dp).fillMaxWidth().height(48.dp),
            ) {
                Text("Not now", color = muted, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }

    @Composable private fun field(label: String, value: String, prefix: String? = null, change: (String) -> Unit) {
        OutlinedTextField(value, change, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            prefix = prefix?.let { p -> { Text(p, color = muted) } }, shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = text, unfocusedTextColor = text,
                focusedBorderColor = ok, unfocusedBorderColor = line, focusedLabelColor = muted, unfocusedLabelColor = muted,
                cursorColor = accent))
    }

    companion object {
        const val PREFS = "settai_v3"
        private const val DONE = "welcome_done"
        /** First launch with no name yet (existing users with a name never see it). */
        fun needed(context: Context): Boolean = android.os.Build.FINGERPRINT != "robolectric" &&   // unit tests open the app directly
            !context.getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(DONE, false) && VisitClient(context).savedName == null

        fun done(activity: ComponentActivity, makeCharacter: Boolean) {
            activity.getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(DONE, true).apply()
            activity.startActivity(Intent(activity, SettaiDesignActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
            if (makeCharacter) activity.startActivity(Intent(activity, CompanionStudioActivity::class.java))
            activity.finish()
        }
    }
}
