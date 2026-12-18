package com.combo.monkeycompanion.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager

/**
 * v10.75 "body-shaped touch" while the character rests.
 * Android windows are rectangles, so while resting the drawing window is made untouchable (alpha capped at 0.8 on
 * Android 12+, the system's own pass-through rule) and a few small, invisible, touchable windows sit on the body only.
 * Taps beside the body (between legs, beside the head) reach the apps underneath. Touches on a spot are handed to
 * the character in SCREEN coordinates.
 */
internal class TouchSpots(private val wm: WindowManager, private val ctx: Context) {
    private val views = ArrayList<View>()
    private var current: List<Rect> = emptyList()
    var onTouch: ((MotionEvent) -> Boolean)? = null
    /** True while a finger that went down on a spot is still down (spots must not be removed then). */
    var gestureLive = false; private set

    val active get() = views.isNotEmpty()

    fun set(rects: List<Rect>) {
        if (rects == current && views.size == rects.size) return
        removeAll()
        for (r in rects) {
            if (r.width() <= 0 || r.height() <= 0) continue
            val left = r.left; val top = r.top
            @SuppressLint("ClickableViewAccessibility")
            val v = object : View(ctx) {
                override fun onTouchEvent(e: MotionEvent): Boolean {
                    when (e.actionMasked) {
                        MotionEvent.ACTION_DOWN -> gestureLive = true
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> gestureLive = false
                    }
                    val ev = MotionEvent.obtain(e)
                    ev.offsetLocation(left.toFloat(), top.toFloat())   // spot-local -> screen
                    runCatching { onTouch?.invoke(ev) }
                    ev.recycle()
                    return true
                }
            }
            val lp = WindowManager.LayoutParams(
                r.width(), r.height(),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = left; y = top
                title = "SettaiTouchSpot"
                if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = 0
            }
            if (runCatching { wm.addView(v, lp) }.isSuccess) views.add(v)
        }
        current = rects
    }

    fun removeAll() {
        views.forEach { v -> runCatching { if (v.isAttachedToWindow) wm.removeView(v) } }
        views.clear(); current = emptyList(); gestureLive = false
    }

    companion object {
        /** Window alpha for the resting drawing window: 1 before Android 12 (no rule), else the system's cap. */
        fun restingAlpha(ctx: Context): Float =
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) 1f else OverlayPassThrough.safeAlpha(ctx)

        /** Make [lp] untouchable + faded (resting with spots) or normal again. Returns true if it changed. */
        fun applyResting(ctx: Context, lp: WindowManager.LayoutParams, on: Boolean): Boolean {
            val f = if (on) lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                else lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            val a = if (on) restingAlpha(ctx) else 1f
            if (f == lp.flags && lp.alpha == a) return false
            lp.flags = f; lp.alpha = a
            return true
        }
    }
}
