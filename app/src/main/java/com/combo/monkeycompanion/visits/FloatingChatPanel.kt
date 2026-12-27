package com.combo.monkeycompanion.visits

import android.content.Context
import android.widget.FrameLayout
import android.view.KeyEvent
import android.view.MotionEvent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.GradientDrawable
import android.view.ViewOutlineProvider
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.combo.monkeycompanion.theme.ThemeSkin
import com.combo.monkeycompanion.ui.SettaiDesignTokens

internal class FloatingChatPanel(
    context: Context,
    initialPeer: String?,
    initialSafety: Boolean,
    private val close: () -> Unit,
    openAi: () -> Unit,
    canReplay: () -> Boolean,
) : FrameLayout(context), LifecycleOwner, SavedStateRegistryOwner {
    private val state = SavedStateRegistryController.create(this)
    private val life = LifecycleRegistry(this)
    override val lifecycle get() = life
    override val savedStateRegistry get() = state.savedStateRegistry
    private var peer by mutableStateOf(initialPeer)
    private var safety by mutableStateOf(initialSafety)
    private val content = ComposeView(context)
    private val dp = context.resources.displayMetrics.density
    private var cloudColor = android.graphics.Color.WHITE
    private val tailPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tail = Path()

    init {
        state.performAttach()
        state.performRestore(null)
        setViewTreeLifecycleOwner(this)
        setViewTreeSavedStateRegistryOwner(this)
        content.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        content.setContent {
            MaterialTheme(colorScheme = SettaiDesignTokens.scheme(ThemeSkin.isDark(context))) {
                FriendChats(openAi = openAi, modifier = Modifier.fillMaxSize(), compact = true, initialPeer = peer,
                    close = close, canReplay = canReplay, initialSafety = safety)
            }
        }
        // v10.56: a soft "cloud" card (big round corners, shadow) with a little tail, instead of a flat half-screen panel
        val dark = ThemeSkin.isDark(context)
        cloudColor = if (dark) android.graphics.Color.rgb(0x26, 0x22, 0x2C) else android.graphics.Color.WHITE
        val card = FrameLayout(context).apply {
            background = GradientDrawable().apply { setColor(cloudColor); cornerRadius = 28f * dp }
            outlineProvider = ViewOutlineProvider.BACKGROUND
            clipToOutline = true
            elevation = 14f * dp
            addView(content, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }
        setWillNotDraw(false)
        setPadding((6 * dp).toInt(), (6 * dp).toInt(), (6 * dp).toInt(), 0)
        addView(card, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT).apply { bottomMargin = (TAIL * dp).toInt() })
    }


    /** The cloud's little tail, pointing down toward the character. */
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val by = height - TAIL * dp
        val x = width * 0.22f
        tail.reset()
        tail.moveTo(x - 12 * dp, by - 2 * dp)
        tail.quadTo(x - 2 * dp, by + 4 * dp, x - 6 * dp, height - 1 * dp)
        tail.quadTo(x + 6 * dp, by + 6 * dp, x + 16 * dp, by - 2 * dp)
        tail.close()
        tailPaint.color = cloudColor
        tailPaint.setShadowLayer(4 * dp, 0f, 1.5f * dp, 0x33000000)
        canvas.drawPath(tail, tailPaint)
        tailPaint.clearShadowLayer()
        canvas.drawCircle(x - 14 * dp, height - 3 * dp, 2.5f * dp, tailPaint)
    }

    /** v10.56: a tap outside the cloud closes it (the window watches outside touches). */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) { close(); return true }
        return super.dispatchTouchEvent(event)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        life.currentState = Lifecycle.State.RESUMED
    }

    override fun onDetachedFromWindow() {
        life.currentState = Lifecycle.State.DESTROYED
        super.onDetachedFromWindow()
    }

    fun select(handle: String?, showSafety: Boolean) {
        peer = handle
        safety = showSafety
    }

    companion object { const val TAIL = 14f }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_UP) close()
        return true
    }
}
