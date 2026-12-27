package com.combo.monkeycompanion.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.CharacterRegistry
import com.combo.monkeycompanion.engine.expression.Expressions
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.MonkeyRig
import com.combo.monkeycompanion.rig.Pose
import kotlin.math.sin
import android.graphics.Color as AColor

@SuppressLint("ViewConstructor")
class BrainStageView(ctx: Context) : View(ctx) {
    var who: Character = CharacterRegistry.current
        set(v) { if (v.id != field.id) { field = v; renderer = v.newRenderer().also { it.wear = CharacterRegistry.wear(v) } } }
    private var renderer = who.newRenderer().also { it.wear = CharacterRegistry.wear(who) }
    private val rig = MonkeyRig(); private val pose = Pose(); private val anim = AnimContext()
    private val t0 = SystemClock.uptimeMillis()
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = resources.displayMetrics.density

    override fun onDraw(c: Canvas) {
        val t = (SystemClock.uptimeMillis() - t0) / 1000f
        val w = width.toFloat(); val h = height.toFloat()
        // a soft spotlight
        glow.shader = android.graphics.RadialGradient(w / 2f, h * 0.48f, w * 0.55f, AColor.argb(110, 0x9C, 0x8C, 0xFF), AColor.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawCircle(w / 2f, h * 0.48f, w * 0.55f, glow)
        // vanish cycle: 4 s shown, 0.6 s out, 0.6 s in (it pops back somewhere a little different)
        val cyc = 5.2f; val k = t % cyc; val round = (t / cyc).toInt()
        val alpha = when { k < 4f -> 1f; k < 4.6f -> 1f - (k - 4f) / 0.6f; else -> (k - 4.6f) / 0.6f }
        val x = w / 2f + (if (round % 2 == 0) -1f else 1f) * w * 0.08f
        val bob = sin(t * 2.2f) * 8f * d
        val y = h * 0.78f + bob
        if (alpha < 0.99f) com.combo.monkeycompanion.engine.stagefx.StageFx.smoke(c, x, y - h * 0.22f, w * 0.18f, who.vanishStyle, 1f - alpha, t)
        who.fill(pose, MonkeyState.IDLE, t, t, anim, CharacterRegistry.wear(who))
        Expressions.apply(if (k < 2f) "happy" else "curious", pose, t, 1f)
        pose.shadow = 0f
        val scale = h * 0.55f / MonkeyRig.HEIGHT
        rig.layout(pose, x, y, scale, 1f)
        if (alpha > 0.02f) {
            val sv = c.saveLayerAlpha(null, (255 * alpha).toInt())
            renderer.draw(c, rig, pose, t)
            c.restoreToCount(sv)
        }
        postInvalidateOnAnimation()
    }
}
