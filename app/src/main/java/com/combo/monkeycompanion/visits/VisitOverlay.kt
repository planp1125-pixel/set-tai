package com.combo.monkeycompanion.visits

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.PowerManager
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.ui.CharacterPreviewView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Owned by the existing foreground overlay service. Delivers one preview at a time. */
internal class VisitOverlay(private val context: Context, private val windows: WindowManager) {
    private val client = VisitClient(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val announced = mutableSetOf<String>()
    private var card: View? = null

    init {
        scope.launch {
            while (true) {
                if (canShow()) {
                    try {
                        checkInbox()
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        // Try again on the next poll after the phone reconnects.
                    }
                } else {
                    hide()
                }
                delay(15_000)
            }
        }
    }

    private fun canShow(): Boolean = client.overlayEnabled && client.endpoint.isNotEmpty() &&
        !FriendVisitsActivity.visible &&
        context.getSystemService(PowerManager::class.java).isInteractive &&
        !context.getSystemService(KeyguardManager::class.java).isKeyguardLocked

    private suspend fun checkInbox() {
        val unread = client.home().peers.filter { it.connected && it.unread > 0 }
        announced.retainAll(unread.map { it.profile.handle }.toSet())
        if (card != null) return
        val peer = unread.lastOrNull { it.profile.handle !in announced } ?: return
        val history = client.history(peer.profile.handle)
        val message = history.messages.firstOrNull { it.id == history.firstUnread } ?: return
        if (canShow() && show(peer, message)) announced += peer.profile.handle
    }

    private fun show(peer: VisitPeer, message: VisitMessage): Boolean {
        fun dp(value: Int) = (value * context.resources.displayMetrics.density).toInt()
        val character = CharacterRegistry.all.firstOrNull { it.id == message.character }
            ?: CharacterRegistry.byId("monkey")!!
        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(10), dp(4), dp(10), dp(6))
            background = GradientDrawable().apply {
                setColor(Color.rgb(250, 240, 219))
                cornerRadius = dp(18).toFloat()
            }
            addView(CharacterPreviewView(context, character), LinearLayout.LayoutParams(dp(102), dp(90)))
            addView(TextView(context).apply {
                text = "@${peer.profile.handle}"
                setTextColor(Color.rgb(59, 34, 23))
                textSize = 15f
            })
            addView(TextView(context).apply {
                text = message.text
                setTextColor(Color.rgb(59, 34, 23))
                textSize = 14f
                maxLines = 3
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
            addView(Button(context).apply {
                text = if (peer.unread == 1) "Open visit" else "Open visit (${peer.unread})"
                setOnClickListener {
                    hide()
                    val intent = Intent(context, FriendVisitsActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        .putExtra(FriendVisitsActivity.EXTRA_PEER, peer.profile.handle)
                    context.startActivity(intent)
                }
            })
        }
        val params = WindowManager.LayoutParams(
            dp(222), WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            x = dp(10)
            title = "Friend visit"
        }
        try {
            windows.addView(panel, params)
        } catch (_: WindowManager.BadTokenException) {
            return false
        } catch (_: SecurityException) {
            return false
        }
        card = panel
        panel.translationX = dp(240).toFloat()
        panel.animate().translationX(0f).setDuration(440).start()
        scope.launch {
            delay(8_000)
            if (card === panel) hide()
        }
        return true
    }

    fun hide() {
        val view = card ?: return
        card = null
        windows.removeView(view)
    }

    fun close() {
        scope.cancel()
        hide()
    }
}
