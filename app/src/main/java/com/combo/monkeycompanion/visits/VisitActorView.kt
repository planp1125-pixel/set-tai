package com.combo.monkeycompanion.visits

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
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
import com.combo.monkeycompanion.overlay.EdgePeek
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
    private val askFirst: Boolean = !onStage && message.kind.askBeforeShow,
    private val onAccepted: () -> Unit = {},
    private val onDeclined: (timedOut: Boolean) -> Unit = {},
    private val onRevealProgress: (active: Boolean, progress: Float) -> Unit = { _, _ -> },
    private val onQuickReply: ((VisitKind) -> Unit)? = null,
    /** v10.82: proposals answer with one of [PROPOSAL_ANSWERS] (index) instead of the ❤️ / 😊 chips. */
    private val onProposalReply: ((Int) -> Unit)? = null,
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
    private val spokenText = message.updateHint()?.takeIf { !message.kind.askBeforeShow }?.let { hint ->
        if (message.text.isBlank()) hint else "${message.text}\n$hint"
    } ?: message.text
    private val script = VisitScript(spokenText)
    private val effect = if (message.kind.isAction) VisitActionEffects(message.kind, character.id) else null
    /** v10.90.8: a real-power show runs full screen (in the effects window), so the visitor steps out of view. */
    private val powerShowMs = VisitPowerShow.durationMs(message)
    private val revealDurationMs = when {
        powerShowMs != null -> powerShowMs
        message.kind.isProposal -> PROPOSAL_REVEAL_MS
        message.kind.fullScreenFx -> VisitAskRules.REVEAL_MS
        else -> 6_200L
    }
    private var proposalAnswer = -1
    private val automaticGoodbye = if (effect != null) VisitScript.WALK_MS + revealDurationMs else script.goodbyeAt
    private var lastWords = -1
    private var lastBubbleKey = ""
    private var cloudWidth = -1
    private var started = -1L
    private var lastFrame = 0L
    private var spoken = false
    private var departed = false
    private var requestedGoodbyeAt: Long? = null
    private var askDecision = AskDecision.NONE
    private var askDecidedAt: Long? = null
    private var declineNotified = false
    private var revealActive = false
    private var quickReplied = false
    private var quickReplyLabel = ""
    private var currentPhase = VisitPhase.ARRIVING
    private var cloudTop = 0f
    private var cloudLeft = 0f
    private var scrollStartY = 0f
    private var scrollLastY = 0f
    private var cloudGesture = false
    private var scrolling = false
    private var pressedButton = -1
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    /**
     * v10.98: requests (Accept / Reject) and plain messages arrive as a peek: only the friend's own head and one hand
     * come round the screen edge, with the bubble beside the head. An accepted surprise and the action emotes
     * (dance, hug ...) still bring the whole character out to perform.
     */
    private val peekStyle = !onStage && (askFirst || effect == null)
    private val edgePeek = EdgePeek()
    private var peekDrawn = false
    /** v10.97.19: the peeking friend is their real size, the same as when they walk on (was a fixed 70dp, about 1.6x). */
    private val peekHead get() = 2f * MonkeyRig.HEAD_R * 0.64f * density * profile.drawScale
    /** v10.98: "1 of 2" while more friends' messages wait their turn (null = only this one). */
    var queueBadge: String? = null
        set(value) { field = value; invalidate() }
    private val badgeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 0x3A, 0x26, 0x18) }
    private val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textSize = 11.5f * density; isFakeBoldText = true; textAlign = Paint.Align.CENTER
    }
    private val badgeRect = RectF()

    init {
        renderer.wear = wear
        contentDescription = "Visit from $senderName"
    }

    fun setActions(reply: () -> Unit, heart: () -> Unit, dismiss: (() -> Unit)? = null) {
        setOnClickListener {
            if (!allowed()) return@setOnClickListener
            when (currentPhase) {
                VisitPhase.ASKING -> Unit
                VisitPhase.REVEAL -> sayGoodbye() // tap to skip the ~5 s reveal
                else -> reply()
            }
        }
        setOnLongClickListener {
            if (!allowed() || currentPhase == VisitPhase.ASKING) return@setOnLongClickListener true
            heart()
            true
        }
        ViewCompat.replaceAccessibilityAction(this, AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_CLICK, "Reply") { _, _ ->
            performClick()
        }
        ViewCompat.replaceAccessibilityAction(this, AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_LONG_CLICK, "Send heart") { _, _ ->
            performLongClick()
        }
        if (dismiss != null) ViewCompat.addAccessibilityAction(this, "Dismiss visit") { _, _ -> dismiss(); true }
        if (askFirst) {
            ViewCompat.addAccessibilityAction(this, "Yes, show it") { _, _ -> acceptSurprise(); true }
            ViewCompat.addAccessibilityAction(this, "No, maybe later") { _, _ -> declineSurprise(timedOut = false); true }
        }
        onDismiss = dismiss
    }

    /** v10.56: no floating × any more: swipe the visitor toward the screen edge to send it home. */
    private var onDismiss: (() -> Unit)? = null
    private var swipeStartX = 0f
    private var swiping = false

    fun acceptSurprise() {
        if (!askFirst || askDecision != AskDecision.NONE) return
        val elapsed = if (started < 0) VisitAskRules.WALK_MS else (SystemClock.uptimeMillis() - started).coerceAtLeast(VisitAskRules.WALK_MS)
        askDecision = AskDecision.ACCEPTED
        askDecidedAt = elapsed
        lastBubbleKey = ""
        onAccepted()
        invalidate()
    }

    fun declineSurprise(timedOut: Boolean = false) {
        if (!askFirst || askDecision != AskDecision.NONE) return
        val elapsed = if (started < 0) VisitAskRules.WALK_MS else (SystemClock.uptimeMillis() - started).coerceAtLeast(VisitAskRules.WALK_MS)
        askDecision = AskDecision.DECLINED
        askDecidedAt = elapsed
        lastBubbleKey = ""
        notifyDeclined(timedOut)
        invalidate()
    }

    private fun notifyDeclined(timedOut: Boolean) {
        if (declineNotified) return
        declineNotified = true
        onDeclined(timedOut)
    }

    fun sayGoodbye() {
        if (onDeparted == null) return
        val elapsed = if (started < 0) 0 else SystemClock.uptimeMillis() - started
        if (askFirst && askDecision == AskDecision.NONE) {
            declineSurprise(timedOut = false)
            return
        }
        val cap = if (askFirst) {
            (askDecidedAt ?: VisitAskRules.WALK_MS) + revealDurationMs
        } else {
            automaticGoodbye
        }
        requestedGoodbyeAt = minOf(elapsed, requestedGoodbyeAt ?: cap)
        invalidate()
    }

    override fun onDetachedFromWindow() {
        if (revealActive) {
            revealActive = false
            onRevealProgress(false, 0f)
        }
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        if (!allowed()) {
            started = -1
            lastFrame = 0
            if (revealActive) {
                revealActive = false
                onRevealProgress(false, 0f)
            }
            if (isShown) postInvalidateDelayed(200)
            return
        }
        val now = SystemClock.uptimeMillis()
        if (started < 0) started = now
        val elapsed = now - started
        val t = elapsed / 1_000f
        val goodbyeAt = if (onDeparted != null) requestedGoodbyeAt ?: automaticGoodbye else null
        val phase = when {
            onStage -> when {
                elapsed >= revealDurationMs -> VisitPhase.GONE
                message.kind.fullScreenFx -> VisitPhase.REVEAL
                else -> VisitPhase.MESSAGE
            }
            askFirst -> VisitAskRules.phaseAt(elapsed, askDecision, askDecidedAt, revealDurationMs, requestedGoodbyeAt)
            else -> script.phaseAt(elapsed, goodbyeAt)
        }
        currentPhase = phase
        if (askFirst && phase == VisitPhase.DECLINED && askDecision == AskDecision.NONE) {
            notifyDeclined(timedOut = true)
        }
        if (phase == VisitPhase.GONE) {
            if (revealActive) {
                revealActive = false
                onRevealProgress(false, 0f)
            }
            if (!departed) {
                departed = true
                post { if (isAttachedToWindow) onDeparted?.invoke() }
            }
            return
        }
        val talkingNow = phase == VisitPhase.GOODBYE || phase == VisitPhase.ASKING || phase == VisitPhase.DECLINED ||
            (effect == null && phase == VisitPhase.MESSAGE && elapsed < script.spokenAt + VisitScript.WORD_MS)
        peekDrawn = peekStyle && !(askFirst && askDecision == AskDecision.ACCEPTED)
        if (peekDrawn) {
            val out = when (phase) {
                VisitPhase.ARRIVING -> easeOut(elapsed.toFloat() / VisitScript.WALK_MS)
                VisitPhase.LEAVING -> 1f - easeOut(
                    if (askFirst) VisitAskRules.leaveProgress(elapsed, askDecision, askDecidedAt, revealDurationMs, requestedGoodbyeAt)
                    else ((elapsed - checkNotNull(goodbyeAt) - VisitScript.GOODBYE_MS).toFloat() / VisitScript.WALK_MS).coerceIn(0f, 1f)
                )
                else -> 1f
            }
            val talk = if (talkingNow) 0.2f + 0.37f * (1f + sin(t * 32f)) else 0f
            // v10.97.18: the friend stands behind the right edge like someone holding a door half open (head, the
            // near half of the body and a hand on the edge), with the question beside them, inside the screen
            val headY = (height * 0.36f).coerceAtLeast(peekHead * 0.6f)
            edgePeek.draw(canvas, character, renderer, wear, side = 1, edge = width.toFloat(), along = headY,
                head = peekHead, out = out, t = t, talk = talk, door = true)
            drawBubbles(canvas, phase, elapsed, t, goodbyeAt, revealProgress = 0f, x = 0f, y = 0f, flyingAway = false)
            if (!spoken && phase == VisitPhase.MESSAGE && (askFirst || elapsed >= script.spokenAt)) {
                spoken = true
                contentDescription = "Visit from $senderName: ${message.text}"
                post { if (isAttachedToWindow && allowed()) onSpoken() }
            }
            if (isShown) postInvalidateDelayed(if (phase == VisitPhase.ARRIVING || phase == VisitPhase.LEAVING || talkingNow) 24 else 60)
            return
        }
        val stand = width * (if (onStage) 0.5f else 0.72f)
        val edge = width + 42 * density
        val leaving = phase == VisitPhase.LEAVING
        val walking = phase == VisitPhase.ARRIVING || leaving ||
            (peekStyle && phase == VisitPhase.REVEAL && stepOutProgress(elapsed) < 1f)
        val x = when (phase) {
            VisitPhase.ARRIVING -> edge + (stand - edge) * (elapsed.toFloat() / VisitScript.WALK_MS)
            VisitPhase.LEAVING -> {
                val leaveFrac = if (askFirst) {
                    VisitAskRules.leaveProgress(elapsed, askDecision, askDecidedAt, revealDurationMs, requestedGoodbyeAt)
                } else {
                    ((elapsed - checkNotNull(goodbyeAt) - VisitScript.GOODBYE_MS).toFloat() / VisitScript.WALK_MS).coerceIn(0f, 1f)
                }
                stand + (edge - stand) * leaveFrac
            }
            // v10.98: an accepted request steps out from behind the edge, where its head was peeking.
            VisitPhase.REVEAL -> if (peekStyle) edge + (stand - edge) * easeOut(stepOutProgress(elapsed)) else stand
            else -> stand
        }
        val y = height - 6 * density
        val facing = if (leaving) 1f else -1f
        val state = when {
            walking -> MonkeyState.WALK
            phase == VisitPhase.ASKING || phase == VisitPhase.DECLINED || phase == VisitPhase.GOODBYE -> MonkeyState.WAVE
            phase == VisitPhase.REVEAL || effect != null -> effect?.state ?: MonkeyState.HAPPY_PAT
            else -> MonkeyState.IDLE
        }
        val stateTime = when (phase) {
            VisitPhase.GOODBYE -> if (askFirst) t else (elapsed - checkNotNull(goodbyeAt)) / 1_000f
            VisitPhase.LEAVING -> if (askFirst) t else (elapsed - checkNotNull(goodbyeAt) - VisitScript.GOODBYE_MS) / 1_000f
            else -> t
        }
        val revealProgress = if (phase == VisitPhase.REVEAL) {
            if (onStage) (elapsed.toFloat() / revealDurationMs.toFloat()).coerceIn(0f, 1f)
            else VisitAskRules.revealProgress(elapsed, askDecidedAt ?: VisitAskRules.WALK_MS, revealDurationMs)
        } else 0f

        character.fill(pose, state, t, stateTime, animation, wear)
        if (phase == VisitPhase.REVEAL) {
            if (message.kind.isProposal) VisitGiftProps.applyProposalPose(pose, message.kind, t, proposalAnswer)
            else VisitGiftProps.applyCharacterPose(pose, message.kind, revealProgress, t)
        }
        val talking = phase == VisitPhase.GOODBYE || phase == VisitPhase.ASKING || phase == VisitPhase.DECLINED ||
            (effect == null && phase == VisitPhase.MESSAGE && elapsed < script.spokenAt + VisitScript.WORD_MS)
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
        val flyingAway = powerShowMs != null && phase == VisitPhase.REVEAL
        if (!flyingAway) renderer.draw(canvas, rig, pose, t)

        drawBubbles(canvas, phase, elapsed, t, goodbyeAt, revealProgress, x, y, flyingAway)

        if (!spoken && (phase == VisitPhase.MESSAGE || phase == VisitPhase.REVEAL) && (askFirst || elapsed >= script.spokenAt)) {
            spoken = true
            contentDescription = "Visit from $senderName: ${message.text}"
            post { if (isAttachedToWindow && allowed()) onSpoken() }
        }
        val fastFrame = walking || talking || effect != null || phase == VisitPhase.REVEAL
        if (isShown) postInvalidateDelayed(if (fastFrame) 24 else 75)
    }

    private fun drawBubbles(canvas: Canvas, phase: VisitPhase, elapsed: Long, t: Float, goodbyeAt: Long?, revealProgress: Float,
                            x: Float, y: Float, flyingAway: Boolean) {
        when (phase) {
            VisitPhase.ASKING -> {
                if (revealActive) {
                    revealActive = false
                    onRevealProgress(false, 0f)
                }
                drawPromptCloud(
                    canvas = canvas,
                    key = "ask",
                    text = "$senderName: ${message.kind.defaultPrompt}",
                    buttons = listOf("Accept", "Reject"),
                    chips = false,
                )
            }
            VisitPhase.REVEAL -> {
                if (!flyingAway) VisitGiftProps.drawHeldProp(canvas, message.kind, rig, revealProgress, t, density, proposalAnswer)
                if (!message.kind.fullScreenFx) {
                    effect?.draw(canvas, x, y, revealProgress, density)
                }
                revealActive = true
                onRevealProgress(true, revealProgress)
                if (!onStage && message.kind.isProposal) {
                    val ask = onProposalReply != null && proposalAnswer < 0
                    val label = when (proposalAnswer) {
                        0 -> "💖 Yes! 💖"
                        1 -> "Friends forever 🌸 This flower is still yours."
                        2 -> "Okay, I'll wait 🙂"
                        else -> "$senderName: ${message.revealLine()}"
                    }
                    drawPromptCloud(
                        canvas = canvas,
                        key = "propose:$ask:$label",
                        text = label,
                        buttons = if (ask) listOf("💖 Yes!", "🌸 Friends", "⏳ Not now") else emptyList(),
                        chips = ask,
                    )
                } else if (!onStage) {
                    val showReplies = onQuickReply != null && !quickReplied
                    val label = if (quickReplied) quickReplyLabel else message.revealLine()
                    drawPromptCloud(
                        canvas = canvas,
                        key = if (quickReplied) "replied:$label" else "reveal:$showReplies:$label",
                        text = label,
                        buttons = if (showReplies) listOf("❤️", "😊") else emptyList(),
                        chips = showReplies,
                    )
                }
            }
            VisitPhase.DECLINED -> {
                if (revealActive) {
                    revealActive = false
                    onRevealProgress(false, 0f)
                }
                drawPromptCloud(canvas, key = "declined", text = "Okay, maybe later!", buttons = emptyList(), chips = false)
            }
            VisitPhase.MESSAGE -> {
                if (effect != null) {
                    effect.draw(canvas, x, y, ((elapsed - (if (onStage) 0L else VisitScript.WALK_MS)) / revealDurationMs.toFloat()).coerceIn(0f, 1f), density)
                } else {
                    drawCloud(canvas, elapsed, goodbye = false)
                }
            }
            VisitPhase.GOODBYE -> {
                if (revealActive) {
                    revealActive = false
                    onRevealProgress(false, 0f)
                }
                drawCloud(canvas, elapsed, goodbye = true)
            }
            else -> {
                if (revealActive) {
                    revealActive = false
                    onRevealProgress(false, 0f)
                }
            }
        }
        val bubbleUp = phase == VisitPhase.ASKING || phase == VisitPhase.MESSAGE || phase == VisitPhase.DECLINED ||
            (phase == VisitPhase.REVEAL && !onStage)
        if (bubbleUp && !(phase == VisitPhase.MESSAGE && effect != null)) queueBadge?.let { drawBadge(canvas, it) }
    }

    private fun drawPromptCloud(canvas: Canvas, key: String, text: String, buttons: List<String>, chips: Boolean) {
        val textWidth = (if (peekDrawn) peekTextWidth() else (width - 44 * density).toInt()).coerceAtLeast(1)
        if (key != lastBubbleKey || textWidth != cloudWidth) {
            cloud.setText(text, textWidth, buttons = buttons, chips = chips, maxViewH = 96 * density)
            lastBubbleKey = key
            lastWords = -1
            cloudWidth = textWidth
        }
        if (peekDrawn) { drawBeside(canvas); return }
        rig.headTop(head)
        val left = (head[0] - cloud.width * 0.62f).coerceIn(0f, (width - cloud.width).coerceAtLeast(0f))
        val top = (head[1] - cloud.height - 14 * density).coerceAtLeast(0f)
        cloudLeft = left
        cloudTop = top
        cloud.draw(canvas, left, top, head[0], head[1], 1f, 1f)
    }

    private fun drawCloud(canvas: Canvas, elapsed: Long, goodbye: Boolean) {
        val count = if (goodbye) -2 else script.wordsAt(elapsed)
        val textWidth = (if (peekDrawn) peekTextWidth() else (width - 48 * density).toInt()).coerceAtLeast(1)
        if (count != lastWords || textWidth != cloudWidth || lastBubbleKey.isNotEmpty()) {
            cloud.setText(if (goodbye) "Bye!" else script.revealed(count), textWidth, maxViewH = 108 * density)
            cloud.scrollBy(cloud.maxScroll)
            lastWords = count
            lastBubbleKey = ""
            cloudWidth = textWidth
        }
        if (peekDrawn) { drawBeside(canvas); return }
        rig.headTop(head)
        val left = (head[0] - cloud.width * 0.62f).coerceIn(0f, (width - cloud.width).coerceAtLeast(0f))
        val top = (head[1] - cloud.height - 16 * density).coerceAtLeast(0f)
        cloudLeft = left
        cloudTop = top
        cloud.draw(canvas, left, top, head[0], head[1], 1f, 1f)
    }

    /** v10.98: the bubble's text width when it sits to the left of the peeking head. */
    private fun peekTextWidth(): Int = (width - peekHead * 0.95f - 58 * density).toInt()

    /** v10.98: the bubble beside the peeking head (to its left, a little above the eyes), its dots pointing at the cheek. */
    private fun drawBeside(canvas: Canvas) {
        val box = edgePeek.headBox
        val right = box.left + 0.12f * peekHead
        val left = (right - cloud.width - 8 * density).coerceIn(2 * density, (width - cloud.width).coerceAtLeast(2 * density))
        val top = (edgePeek.headY - cloud.height * 0.78f).coerceIn(22 * density, (height - cloud.height - 4 * density).coerceAtLeast(0f))
        cloudLeft = left
        cloudTop = top
        cloud.draw(canvas, left, top, box.left + 0.18f * peekHead, edgePeek.headY - 0.12f * peekHead, 1f, 1f)
    }

    /** v10.98: "1 of 2" as a small pill on the bubble's top edge. */
    private fun drawBadge(canvas: Canvas, label: String) {
        val w = badgeText.measureText(label) + 16 * density
        val h = 20 * density
        val l = (cloudLeft + 12 * density).coerceAtMost((width - w - 2 * density).coerceAtLeast(0f))
        val t = (cloudTop - h * 0.55f).coerceAtLeast(1 * density)
        badgeRect.set(l, t, l + w, t + h)
        canvas.drawRoundRect(badgeRect, h / 2, h / 2, badgeFill)
        canvas.drawText(label, badgeRect.centerX(), badgeRect.centerY() - (badgeText.descent() + badgeText.ascent()) / 2, badgeText)
    }

    private fun stepOutProgress(elapsed: Long): Float =
        ((elapsed - (askDecidedAt ?: VisitAskRules.WALK_MS)).toFloat() / STEP_OUT_MS).coerceIn(0f, 1f)

    private fun easeOut(k: Float): Float { val v = k.coerceIn(0f, 1f); return 1f - (1f - v) * (1f - v) }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                scrolling = false
                pressedButton = if (cloud.hasButtons) cloud.buttonAt(event.x - cloudLeft, event.y - cloudTop) else -1
                cloudGesture = pressedButton < 0 && cloud.scrollable && cloud.inText(event.x - cloudLeft, event.y - cloudTop)
                scrollStartY = event.y
                scrollLastY = event.y
                swipeStartX = event.x
                swiping = false
                if (pressedButton >= 0) return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (pressedButton >= 0) {
                    if (abs(event.x - swipeStartX) > touchSlop || abs(event.y - scrollStartY) > touchSlop) {
                        pressedButton = -1
                    } else {
                        return true
                    }
                }
                if (!cloudGesture && onDismiss != null) {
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
            }
            MotionEvent.ACTION_UP -> {
                if (pressedButton >= 0) {
                    val hit = if (cloud.hasButtons) cloud.buttonAt(event.x - cloudLeft, event.y - cloudTop) else -1
                    val chosen = pressedButton
                    pressedButton = -1
                    if (hit == chosen && allowed()) {
                        handleBubbleButton(chosen)
                    }
                    return true
                }
                if (swiping) {
                    swiping = false
                    parent?.requestDisallowInterceptTouchEvent(false)
                    return true
                } else if (scrolling) {
                    scrolling = false
                    parent?.requestDisallowInterceptTouchEvent(false)
                    return true
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                pressedButton = -1
                if (swiping) {
                    swiping = false
                    parent?.requestDisallowInterceptTouchEvent(false)
                    return true
                } else if (scrolling) {
                    scrolling = false
                    parent?.requestDisallowInterceptTouchEvent(false)
                    return true
                }
            }
        }
        return super.onTouchEvent(event)
    }

    private fun handleBubbleButton(index: Int) {
        when (currentPhase) {
            VisitPhase.ASKING -> if (index == 0) acceptSurprise() else declineSurprise(timedOut = false)
            VisitPhase.REVEAL -> if (message.kind.isProposal) {
                if (onProposalReply != null && proposalAnswer < 0 && index in 0..2) {
                    proposalAnswer = index
                    lastBubbleKey = ""
                    onProposalReply.invoke(index)
                    if (index != 0) postDelayed({ sayGoodbye() }, 3_200L)   // a kind word, then leaves
                    invalidate()
                }
            } else if (onQuickReply != null && !quickReplied) {
                quickReplied = true
                val replyKind = if (index == 0) VisitKind.HEART else VisitKind.SMILE
                quickReplyLabel = if (index == 0) "Sent ❤️" else "Sent 😊"
                lastBubbleKey = ""
                onQuickReply.invoke(replyKind)
                invalidate()
            }
            else -> Unit
        }
    }

    private companion object {
        /** v10.98: how long an accepted request takes to step out from behind the edge. */
        const val STEP_OUT_MS = 650f
    }
}
