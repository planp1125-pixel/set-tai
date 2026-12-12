package com.combo.monkeycompanion.visits

import android.content.Context
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.character.Wear
import com.combo.monkeycompanion.engine.CharacterProfiles
import com.combo.monkeycompanion.engine.anim.AnimEngine
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.MonkeyRig
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.speech.CloudBubble
import kotlin.math.abs
import kotlin.math.sin

/** Uses the same character body, rig, wardrobe, animation engine and cloud as the phone overlay. */
internal class VisitActorView(
    context: Context,
    private val message: VisitMessage,
    private val senderName: String,
    private val allowed: () -> Boolean = { true },
    private val onSpoken: () -> Unit = {},
) : View(context) {
    private val density = resources.displayMetrics.density
    private val character = message.renderCharacter()
    private val renderer = character.newRenderer()
    private val wear = Wear(character).also { if (message.wardrobe != null) it.decode(message.wardrobe) }
    private val profile = CharacterProfiles.of(character)
    private val rig = MonkeyRig()
    private val pose = Pose()
    private val animation = AnimContext()
    private val spring = AnimEngine().apply { setTuning(profile.anim) }
    private val cloud = CloudBubble(density, 15 * density)
    private val head = FloatArray(2)
    private val script = VisitScript(message.text)
    private var lastWords = -1
    private var cloudWidth = -1
    private var started = -1L
    private var lastFrame = 0L
    private var spoken = false
    private var cloudTop = 0f
    private var cloudLeft = 0f
    private var scrollStartY = 0f
    private var scrollLastY = 0f
    private var cloudGesture = false
    private var scrolling = false
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    init {
        renderer.wear = wear
        contentDescription = "Visit from $senderName"
    }

    fun setActions(reply: () -> Unit, heart: () -> Unit, dismiss: (() -> Unit)? = null) {
        setOnClickListener { if (allowed()) reply() }
        setOnLongClickListener { if (allowed()) heart(); true }
        ViewCompat.replaceAccessibilityAction(this, AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_CLICK, "Reply") { _, _ ->
            performClick()
        }
        ViewCompat.replaceAccessibilityAction(this, AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_LONG_CLICK, "Send heart") { _, _ ->
            performLongClick()
        }
        if (dismiss != null) ViewCompat.addAccessibilityAction(this, "Dismiss visit") { _, _ -> dismiss(); true }
    }

    override fun onDraw(canvas: Canvas) {
        if (!allowed()) {
            started = -1
            lastFrame = 0
            if (isShown) postInvalidateDelayed(200)
            return
        }
        val now = SystemClock.uptimeMillis()
        if (started < 0) started = now
        val elapsed = now - started
        val t = elapsed / 1_000f
        val walking = elapsed < VisitScript.WALK_MS
        val talking = !walking && elapsed < script.spokenAt + VisitScript.WORD_MS
        val progress = (elapsed.toFloat() / VisitScript.WALK_MS).coerceIn(0f, 1f)
        val stand = width * 0.72f
        val x = stand + (width + 42 * density - stand) * (1f - progress)
        val y = height - 6 * density
        val state = if (walking) MonkeyState.WALK else MonkeyState.IDLE
        character.fill(pose, state, t, if (walking) t else t - 1f, animation, wear)
        if (talking) pose.mouthOpen = 0.2f + 0.37f * (1f + sin(t * 32f))
        val dt = if (lastFrame == 0L) 0.016f else ((now - lastFrame) / 1000f).coerceIn(0.001f, 0.05f)
        if (profile.anim.enabled) {
            spring.step(pose, dt, x, y, density, -1f, false)
            renderer.anim = spring
            rig.squashPivot = spring.squashPivot
        }
        lastFrame = now
        rig.layout(pose, x, y, 0.64f * density * profile.drawScale, -1f)
        renderer.draw(canvas, rig, pose, t)
        if (!walking) drawCloud(canvas, elapsed)
        if (!spoken && elapsed >= script.spokenAt) {
            spoken = true
            contentDescription = "Visit from $senderName: ${message.text}"
            post { if (isAttachedToWindow && allowed()) onSpoken() }
        }
        if (isShown) postInvalidateDelayed(if (walking || talking) 24 else 75)
    }

    private fun drawCloud(canvas: Canvas, elapsed: Long) {
        val count = script.wordsAt(elapsed)
        val textWidth = (width - 48 * density).toInt().coerceAtLeast(1)
        if (count != lastWords || textWidth != cloudWidth) {
            cloud.setText(script.revealed(count), textWidth, maxViewH = 108 * density)
            cloud.scrollBy(cloud.maxScroll)
            lastWords = count
            cloudWidth = textWidth
        }
        rig.headTop(head)
        val left = (head[0] - cloud.width * 0.62f).coerceIn(0f, (width - cloud.width).coerceAtLeast(0f))
        val top = (head[1] - cloud.height - 16 * density).coerceAtLeast(0f)
        cloudLeft = left
        cloudTop = top
        cloud.draw(canvas, left, top, head[0], head[1], 1f, 1f)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                scrolling = false
                cloudGesture = cloud.scrollable && cloud.inText(event.x - cloudLeft, event.y - cloudTop)
                scrollStartY = event.y
                scrollLastY = event.y
            }
            MotionEvent.ACTION_MOVE -> if (cloudGesture) {
                if (!scrolling && abs(event.y - scrollStartY) > touchSlop) {
                    scrolling = true
                    cancelLongPress()
                    isPressed = false
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                if (scrolling) {
                    cloud.scrollBy(scrollLastY - event.y)
                    scrollLastY = event.y
                    invalidate()
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (scrolling) {
                scrolling = false
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
