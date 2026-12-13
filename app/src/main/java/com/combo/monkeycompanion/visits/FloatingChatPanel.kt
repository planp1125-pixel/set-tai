package com.combo.monkeycompanion.visits

import android.content.Context
import android.widget.FrameLayout
import android.view.KeyEvent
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
        addView(content, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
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

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_UP) close()
        return true
    }
}
