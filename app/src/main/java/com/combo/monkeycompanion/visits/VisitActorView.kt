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
    private val onDeparted: (() -> Unit)? = null,
    private val onStage: Boolean = false,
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
    private val effect = if (message.kind.isAction) VisitActionEffects(message.kind, character.id) else null
    private val automaticGoodbye = if (effect != null) VisitScript.WALK_MS + 6_200L else script.goodbyeAt
    private var lastWords = -1
    private var cloudWidth = -1
    private var started = -1L
    private var lastFrame = 0L
    private var spoken = false
    private var departed = false
    private var requestedGoodbyeAt: Long? = null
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
        onDismiss = dismiss
    }

    /** v10.56: no floating × any more: swipe the visitor toward the screen edge to send it home. */
    private var onDismiss: (() -> Unit)? = null
    private var swipeStartX = 0f
    private var swiping = false

    fun sayGoodbye() {
        if (onDeparted == null) return
        val elapsed = if (started < 0) 0 else SystemClock.uptimeMillis() - started
        requestedGoodbyeAt = minOf(elapsed, requestedGoodbyeAt ?: automaticGoodbye)
        invalidate()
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
        val goodbyeAt = if (onDeparted != null) requestedGoodbyeAt ?: automaticGoodbye else null
        val phase = if (onStage) {
            if (elapsed >= 6_200L) VisitPhase.GONE else VisitPhase.MESSAGE
        } else script.phaseAt(elapsed, goodbyeAt)
        if (phase == VisitPhase.GONE) {
            if (!departed) {
                departed = true
                post { if (isAttachedToWindow) onDeparted?.invoke() }
            }
            return
        }
        val stand = width * (if (onStage) 0.5f else 0.72f)
        val edge = width + 42 * density
        val leaving = phase == VisitPhase.LEAVING
        val walking = phase == VisitPhase.ARRIVING || leaving
        val x = when (phase) {
            VisitPhase.ARRIVING -> edge + (stand - edge) * (elapsed.toFloat() / VisitScript.WALK_MS)
            VisitPhase.LEAVING -> stand + (edge - stand) *
                ((elapsed - checkNotNull(goodbyeAt) - VisitScript.GOODBYE_MS).toFloat() / VisitScript.WALK_MS)
            else -> stand
        }
        val y = height - 6 * density
        val facing = if (leaving) 1f else -1f
        val state = when {
            walking -> MonkeyState.WALK
            phase == VisitPhase.GOODBYE -> MonkeyState.WAVE
            effect != null -> effect.state
            else -> MonkeyState.IDLE
        }
        val stateTime = when (phase) {
            VisitPhase.GOODBYE -> (elapsed - checkNotNull(goodbyeAt)) / 1_000f
            VisitPhase.LEAVING -> (elapsed - checkNotNull(goodbyeAt) - VisitScript.GOODBYE_MS) / 1_000f
            else -> t
        }
        character.fill(pose, state, t, stateTime, animation, wear)
        val talking = phase == VisitPhase.GOODBYE || (effect == null && phase == VisitPhase.MESSAGE && elapsed < script.spokenAt + VisitScript.WORD_MS)
        if (talking) pose.mouthOpen = 0.2f + 0.37f * (1f + sin(t * 32f))
        val dt = if (lastFrame == 0L) 0.016f else ((now - lastFrame) / 1000f).coerceIn(0.001f, 0.05f)
        if (profile.anim.enabled) {
            spring.step(pose, dt, x, y, density, facing, false)
            renderer.anim = spring
            rig.squashPivot = spring.squashPivot
        }
        lastFrame = now
        val scale = 0.64f * density * profile.drawScale
        rig.layout(pose, x, y, if (onStage) minOf(scale, y * 0.94f / MonkeyRig.HEIGHT) else scale, facing)
        renderer.draw(canvas, rig, pose, t)
        if (phase == VisitPhase.MESSAGE && effect != null) {
            effect.draw(canvas, x, y, ((elapsed - (if (onStage) 0L else VisitScript.WALK_MS)) / 6_200f).coerceIn(0f, 1f), density)
        } else if (!walking) {
            drawCloud(canvas, elapsed, phase == VisitPhase.GOODBYE)
        }
        if (!spoken && phase == VisitPhase.MESSAGE && elapsed >= script.spokenAt) {
            spoken = true
            contentDescription = "Visit from $senderName: ${message.text}"
            post { if (isAttachedToWindow && allowed()) onSpoken() }
        }
        if (isShown) postInvalidateDelayed(if (walking || talking || effect != null) 24 else 75)
    }

    private fun drawCloud(canvas: Canvas, elapsed: Long, goodbye: Boolean) {
        val count = if (goodbye) -2 else script.wordsAt(elapsed)
        val textWidth = (width - 48 * density).toInt().coerceAtLeast(1)
        if (count != lastWords || textWidth != cloudWidth) {
            cloud.setText(if (goodbye) "Bye!" else script.revealed(count), textWidth, maxViewH = 108 * density)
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
                swipeStartX = event.x
                swiping = false
            }
            MotionEvent.ACTION_MOVE -> if (!cloudGesture && onDismiss != null) {
                val dx = event.x - swipeStartX
                if (!swiping && dx > touchSlop * 2 && abs(dx) > abs(event.y - scrollStartY)) {
                    swiping = true
                    cancelLongPress()
                    isPressed = false
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                if (swiping) {
                    if (dx > 56 * density) { swiping = false; onDismiss?.invoke() }
                    return true
                }
            } else if (cloudGesture) {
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
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (swiping) {
                swiping = false
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            } else if (scrolling) {
                scrolling = false
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
