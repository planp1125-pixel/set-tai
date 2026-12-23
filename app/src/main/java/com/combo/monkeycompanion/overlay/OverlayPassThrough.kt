package com.combo.monkeycompanion.overlay

import android.content.Context
import android.hardware.input.InputManager
import android.os.Build
import android.view.WindowManager

/**
 * Android 12+ (API 31+) touch pass-through opacity rule:
 * Every FLAG_NOT_TOUCHABLE overlay window must keep lp.alpha <= InputManager.getMaximumObscuringOpacityForTouch()
 * (0.8f by default), otherwise the system blocks touches to apps underneath the overlay.
 */
object OverlayPassThrough {
    const val MAX_ALPHA: Float = 0.8f

    /** Maximum safe window alpha for any FLAG_NOT_TOUCHABLE overlay window on this device. */
    fun safeAlpha(context: Context): Float {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val sysMax = runCatching {
                context.getSystemService(InputManager::class.java)?.maximumObscuringOpacityForTouch
            }.getOrNull()
            if (sysMax != null && sysMax in 0.05f..1f) {
                return minOf(MAX_ALPHA, sysMax)
            }
        }
        return MAX_ALPHA
    }

    /** Ensure [lp] obeys the Android 12+ pass-through alpha cap whenever FLAG_NOT_TOUCHABLE is set. */
    fun applyIfNotTouchable(context: Context, lp: WindowManager.LayoutParams, preferredAlpha: Float = MAX_ALPHA) {
        if ((lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0) {
            lp.alpha = minOf(preferredAlpha.coerceIn(0f, 1f), safeAlpha(context))
        }
    }
}
