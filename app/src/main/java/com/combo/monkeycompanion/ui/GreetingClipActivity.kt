package com.combo.monkeycompanion.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.fun5.ClipMaker
import com.combo.monkeycompanion.v5.GreetingStage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * v10.126 Record with Skye: type your own words ("HAPPY NEW YEAR", "Happy Pongal", a birthday wish…) and Skye writes
 * them in fireworks in a short video for WhatsApp status, ending on a "made with PopPal" card. Nothing is posted by
 * itself: the share sheet opens and the user picks where.
 */
class GreetingClipActivity : androidx.activity.ComponentActivity() {
    companion object {
        private const val PREFS = "greeting_clip"
        private const val KEY = "words"
        val IDEAS = listOf("HAPPY NEW YEAR", "HAPPY PONGAL", "HAPPY BIRTHDAY", "HAPPY DIWALI", "I MISS YOU", "CONGRATS!")

        fun open(ctx: Context, characterId: String, hint: String = "") {
            runCatching {
                ctx.startActivity(Intent(ctx, GreetingClipActivity::class.java).putExtra("id", characterId).putExtra("hint", hint)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val ch = CharacterRegistry.byId(intent.getStringExtra("id") ?: "rocketgirl") ?: return finish()
        val saved = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY, null)
        val start = intent.getStringExtra("hint")?.takeIf { it.isNotBlank() } ?: saved ?: GreetingStage.DEFAULT_WORDS
        setContent { SettaiTheme(this) { Screen(ch.id, start) } }
    }

    private fun previewFrame(charId: String, words: String): Bitmap? = runCatching {
        val ch = CharacterRegistry.byId(charId) ?: return null
        val stage = GreetingStage(ch, CharacterRegistry.wear(ch), words)
        val bmp = Bitmap.createBitmap(GreetingStage.W, GreetingStage.H, Bitmap.Config.ARGB_8888)
        stage.draw(Canvas(bmp), ((GreetingStage.LAUNCH + 3.2f) * GreetingStage.FPS).toInt())
        bmp
    }.getOrNull()

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Composable
    private fun Screen(charId: String, start: String) {
        val ch = remember(charId) { CharacterRegistry.byId(charId)!! }
        var words by remember { mutableStateOf(start) }
        var preview by remember { mutableStateOf<Bitmap?>(null) }
        var busy by remember { mutableStateOf(false) }
        var progress by remember { mutableStateOf(0f) }
        var message by remember { mutableStateOf<String?>(null) }
        val scope = rememberCoroutineScope()
        LaunchedEffect(words) {
            delay(450)
            val clean = GreetingStage.clean(words)
            preview = withContext(Dispatchers.Default) { previewFrame(charId, clean) }
        }
        SettaiScreen("🎆 ${ch.name}'s greeting video", onBack = { finish() },
            subtitle = "Type your words. ${ch.name} flies in and writes them in fireworks across the sky.") {
            SCard("What should the sky say?", "Up to ${GreetingStage.MAX_CHARS} letters. Big capital letters look best.") {
                OutlinedTextField(
                    value = words, onValueChange = { if (it.length <= GreetingStage.MAX_CHARS) words = it },
                    label = { Text("Your words") }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (idea in IDEAS) AssistChip(onClick = { if (!busy) words = idea }, label = { Text(idea) })
                }
            }
            preview?.let { bmp ->
                SCard("Preview") {
                    Image(bmp.asImageBitmap(), contentDescription = "A frame of your video",
                        contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(360.dp).clip(RoundedCornerShape(16.dp)))
                }
            }
            if (busy) {
                SNote("Making your video… ${(progress * 100).toInt()}%")
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            }
            message?.let { SNote(it) }
            SPrimary(if (busy) "Making…" else "🎬 Make my video") {
                if (busy) return@SPrimary
                val clean = GreetingStage.clean(words)
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY, clean).apply()
                busy = true; progress = 0f; message = null
                scope.launch {
                    val res = withContext(Dispatchers.Default) {
                        runCatching {
                            val stage = GreetingStage(ch, CharacterRegistry.wear(ch), clean)
                            stage to ClipMaker.encode(this@GreetingClipActivity, stage) { p -> progress = p }
                        }
                    }
                    busy = false
                    res.onSuccess { (stage, file) ->
                        runCatching { com.combo.monkeycompanion.visits.Stars.sharedClip(this@GreetingClipActivity) }
                        ClipMaker.share(this@GreetingClipActivity, file, stage.caption)
                        message = "Ready! Pick WhatsApp status or a friend (you press post)."
                    }.onFailure { e -> message = "The camera jammed 🎬😵 (${e.message?.take(60)}). Try again." }
                }
            }
            SSecondary("Close") { finish() }
        }
    }
}
