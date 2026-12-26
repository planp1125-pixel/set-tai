package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.combo.monkeycompanion.character.Wear
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * v10.110 Tightrope Tara (id "tara"): an ORIGINAL chibi rope-walking girl, not based on any real person or character.
 * Big head with a centre parting and a little curled fringe, two bouncy braids with red ribbon bows that swing with her
 * balance, a gold hairband with a star, a red pottu, tiny gold hoops. A magenta acrobat top with puffed yellow sleeves,
 * a yellow zigzag hem and a yellow star; a teal two-tier frilly skirt; magenta-and-white striped leggings to mid-calf;
 * bare feet gripping the rope; silver anklets with tiny bells. Her kambu: a red-and-white striped stick with brass caps
 * (on her back, or spun like a silambam, or held level as a balancing pole).
 *
 * Legs are two-bone IK to the rope under her (Pose.trDy / trSlope / trCurve, feet at trFootL / trFootR along it), so
 * when the rope bounces her knees bend and when it tilts one knee bends more than the other. Sitting (trSit), lying
 * (trLie) and in the air (trAir) the legs swing free instead. With [drawLocalRope] she draws a piece of rope of her own
 * (a card or a small window); the full-screen rope is TaraRopeFx.
 */
class TaraRenderer : V1014BodyRenderer() {
    companion object {
        val SKIN = Color.rgb(0xC0, 0x84, 0x5A)
        val SKIN_SHADE = Color.rgb(0x92, 0x5C, 0x3A)
        val SKIN_LIGHT = Color.rgb(0xDE, 0xA8, 0x7E)
        val HAIR = Color.rgb(0x1E, 0x12, 0x10)
        val HAIR_SHINE = Color.rgb(0x52, 0x3C, 0x38)
        val TOP = Color.rgb(0xD8, 0x22, 0x7E)
        val TOP_DARK = Color.rgb(0xA8, 0x12, 0x5E)
        val TOP_LIGHT = Color.rgb(0xF2, 0x5C, 0xA4)
        val YELLOW = Color.rgb(0xFF, 0xCE, 0x30)
        val YELLOW_DARK = Color.rgb(0xE0, 0xA2, 0x10)
        val TEAL = Color.rgb(0x16, 0xB0, 0xAA)
        val TEAL_DARK = Color.rgb(0x0C, 0x80, 0x7C)
        val TEAL_LIGHT = Color.rgb(0x6A, 0xDA, 0xD2)
        val STRIPE_A = Color.rgb(0xF6, 0xF0, 0xF4)
        val STRIPE_B = Color.rgb(0xE0, 0x3A, 0x8E)
        val RIBBON = Color.rgb(0xE8, 0x1E, 0x2E)
        val RIBBON_DARK = Color.rgb(0xA8, 0x10, 0x1E)
        val GOLD = Color.rgb(0xF5, 0xC2, 0x30)
        val SILVER = Color.rgb(0xDA, 0xDE, 0xE6)
        val SILVER_DARK = Color.rgb(0x8A, 0x90, 0x9C)
        val POLE_RED = Color.rgb(0xE2, 0x2A, 0x2A)
        val POLE_WHITE = Color.rgb(0xFA, 0xF4, 0xEA)
        val BRASS = Color.rgb(0xE8, 0xB8, 0x2A)
        val BRASS_DARK = Color.rgb(0xA8, 0x7A, 0x10)
        val ROPE = Color.rgb(0xD9, 0xB7, 0x7E)
        val ROPE_DARK = Color.rgb(0x9C, 0x76, 0x42)
        val ROPE_LIGHT = Color.rgb(0xF2, 0xDC, 0xAE)
        const val HIP_JX = 7.5f
        const val THIGH = 16.4f
        const val SHIN = 16.4f
        /** How far her ankle sits above the rope under her sole (rig units). */
        const val ANKLE_UP = 6.5f
        const val HEAD_SCALE = 1.2f
        const val HEAD_DROP = 5f
        /** Her kambu's length in rig units. */
        const val STICK = 78f
        /** The rope's thickness (rig units). */
        const val ROPE_W = 4.4f
        /** Draws the rope in the rig's ground frame (ground x, y below the feet, slope radians, curvature). */
        fun ropeY(dy: Float, slope: Float, curve: Float, x: Float) = dy + tan(slope) * x + 0.5f * curve * x * x
    }
    override val skin = SKIN
    override val skinShade = SKIN_SHADE
    override val hair = HAIR
    override val headScale: Float = HEAD_SCALE
    override val headDrop: Float = HEAD_DROP
    override val glintEye: FloatArray? = floatArrayOf(10.5f, -34.5f, 0.9f)
    private val BOX = floatArrayOf(-50f, -100f, 50f, 6f)
    override val faceBox: FloatArray get() = BOX
    /** Draw a piece of rope of her own under her (false when the full-screen rope is drawn). */
    var drawLocalRope = true

    private val faceOval = Path().apply {
        moveTo(0f, -66f)
        cubicTo(17f, -66f, 27f, -54f, 27f, -38f)
        cubicTo(27f, -24f, 16f, -12f, 0f, -8.5f)
        cubicTo(-16f, -12f, -27f, -24f, -27f, -38f)
        cubicTo(-27f, -54f, -17f, -66f, 0f, -66f)
        close()
    }
    private val faceShader = RadialGradient(-6f, -46f, 40f, intArrayOf(SKIN_LIGHT, SKIN, SKIN_SHADE), floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP)
    private val hipsInv = Matrix()
    private val pt = FloatArray(2)
    private val knee = FloatArray(4)
    private val ankle = FloatArray(4)
    private val hipJ = FloatArray(4)
    private val wrist = FloatArray(4)
    private val rp = FloatArray(2)
    /** 0..1 how free her legs are (sitting, lying, flying) vs on the rope. */
    private val freeLegs: Float get() = maxOf(pose.trSit, pose.trLie, pose.trAir).coerceIn(0f, 1f)

    override fun drawJets(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit

    /** A rope point at ground x [rx] in hips space (the same transform as Tara.ropeInHips). */
    private fun ropeHips(p: Pose, rx: Float, out: FloatArray) {
        val gy = ropeY(p.trDy, p.trSlope, p.trCurve, rx)
        val hx = rx - p.bodyX; val hy = gy - (MonkeyRig.HIP_Y + p.bodyY)
        val r = Math.toRadians(-p.bodyRot.toDouble()).toFloat()
        out[0] = hx * cos(r) - hy * sin(r); out[1] = hx * sin(r) + hy * cos(r)
    }

    override fun drawBehind(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        if (drawLocalRope) localRope(c, rig, p, t)
        if (p.trBike > 0.5f) bike(c, rig, p)
        pushBody(c, rig, p)
        c.save(); c.concat(rig.head); c.translate(0f, HEAD_DROP); c.scale(HEAD_SCALE, HEAD_SCALE)
        fill.shader = null; fill.color = HAIR
        oval.set(-29f, -68f, 29f, -24f); c.drawOval(oval, fill)
        braids(c, p, t)
        c.restore()
        wristsNow(rig)
        if (grip == 1 || p.kbBehind > 0.5f) drawStick(c, rig, t)
    }

    /** A bike point (ground frame, before the rope's slope) in hips space (the same transform as Tara.groundInHips). */
    private fun bikeHips(p: Pose, gx0: Float, gy0: Float, out: FloatArray) {
        val a = p.trSlope
        val gx = gx0 * cos(a) - gy0 * sin(a); val gy = gx0 * sin(a) + gy0 * cos(a) + p.trDy
        val hx = gx - p.bodyX; val hy = gy - (MonkeyRig.HIP_Y + p.bodyY)
        val r = Math.toRadians(-p.bodyRot.toDouble()).toFloat()
        out[0] = hx * cos(r) - hy * sin(r); out[1] = hx * sin(r) + hy * cos(r)
    }

    /** v10.110.1 her little rope bicycle: grooved wheels riding on the rope, a magenta frame, a bell and a flower basket. */
    private fun bike(c: Canvas, rig: MonkeyRig, p: Pose) {
        val R = com.combo.monkeycompanion.character.Tara.BIKE_R; val wx = com.combo.monkeycompanion.character.Tara.BIKE_WX
        val seatY = com.combo.monkeycompanion.character.Tara.BIKE_SEAT_Y; val bbY = com.combo.monkeycompanion.character.Tara.BIKE_BB_Y
        val barX = com.combo.monkeycompanion.character.Tara.BIKE_BAR_X; val barY = com.combo.monkeycompanion.character.Tara.BIKE_BAR_Y
        val crank = com.combo.monkeycompanion.character.Tara.BIKE_CRANK
        c.save(); c.concat(rig.root); c.translate(0f, p.trDy); c.rotate(Math.toDegrees(p.trSlope.toDouble()).toFloat())
        val spin = p.trPedal * 1.6f
        // wheels: tyre with a groove for the rope, rim, turning spokes
        for (s in intArrayOf(-1, 1)) {
            val cx = s * wx; val cy = -R
            stroke.shader = null
            stroke.color = OUTLINE; stroke.strokeWidth = 5.2f; c.drawCircle(cx, cy, R - 1.5f, stroke)
            stroke.color = Color.rgb(0x3A, 0x3A, 0x44); stroke.strokeWidth = 3.4f; c.drawCircle(cx, cy, R - 1.5f, stroke)
            stroke.color = SILVER; stroke.strokeWidth = 1.2f; c.drawCircle(cx, cy, R - 4.2f, stroke)
            stroke.color = SILVER_DARK; stroke.strokeWidth = 0.8f
            for (k in 0 until 6) { val a = spin + k * (Math.PI.toFloat() / 3f); c.drawLine(cx, cy, cx + (R - 4.5f) * cos(a), cy + (R - 4.5f) * sin(a), stroke) }
            fill.shader = null; fill.color = SILVER; c.drawCircle(cx, cy, 1.8f, fill); outline.strokeWidth = 0.9f; c.drawCircle(cx, cy, 1.8f, outline); outline.strokeWidth = OW
        }
        // frame
        val seatX = -6f; val headX = barX - 7f; val headY = -47f
        fun tube(x0: Float, y0: Float, x1: Float, y1: Float, w: Float = 3.4f) {
            stroke.color = OUTLINE; stroke.strokeWidth = w + 2f; c.drawLine(x0, y0, x1, y1, stroke)
            stroke.color = TOP; stroke.strokeWidth = w; c.drawLine(x0, y0, x1, y1, stroke)
        }
        tube(-wx, -R, 0f, bbY); tube(-wx, -R, seatX, seatY + 5f); tube(0f, bbY, seatX, seatY + 5f)
        tube(seatX, seatY + 9f, headX, headY); tube(0f, bbY, headX, headY + 4f); tube(headX, headY + 4f, wx, -R, 2.2f)
        tube(headX, headY, barX - 1f, barY + 3f, 2f)
        // handlebar with white grips, and a little bell
        stroke.color = OUTLINE; stroke.strokeWidth = 4f; c.drawLine(barX - 4f, barY + 2f, barX + 5f, barY - 1f, stroke)
        stroke.color = SILVER; stroke.strokeWidth = 2.2f; c.drawLine(barX - 4f, barY + 2f, barX + 5f, barY - 1f, stroke)
        fill.color = GOLD; c.drawCircle(barX - 1f, barY - 2.2f, 2.2f, fill); outline.strokeWidth = 0.9f; c.drawCircle(barX - 1f, barY - 2.2f, 2.2f, outline)
        // a front basket with a flower
        fill.color = Color.rgb(0xC8, 0x92, 0x52)
        oval.set(headX + 3f, headY - 5f, headX + 15f, headY + 4f); c.drawRoundRect(oval, 2f, 2f, fill); c.drawRoundRect(oval, 2f, 2f, outline)
        stroke.color = Color.rgb(0x9C, 0x6A, 0x32); stroke.strokeWidth = 0.7f
        for (k in 1..3) c.drawLine(headX + 3f + k * 3f, headY - 5f, headX + 3f + k * 3f, headY + 4f, stroke)
        star(c, headX + 9f, headY - 6.5f, 3.4f, Color.rgb(0xFF, 0x7A, 0xB0), true)
        // saddle
        fill.color = Color.rgb(0x22, 0x1A, 0x22)
        tmp.reset(); tmp.moveTo(seatX - 7f, seatY + 1f); tmp.quadTo(seatX - 6f, seatY - 2.5f, seatX + 1f, seatY - 1.5f); tmp.lineTo(seatX + 6f, seatY); tmp.quadTo(seatX, seatY + 3f, seatX - 7f, seatY + 1f); tmp.close()
        c.drawPath(tmp, fill); c.drawPath(tmp, outline)
        // chainring and the far crank
        stroke.color = OUTLINE; stroke.strokeWidth = 1.6f; c.drawCircle(0f, bbY, 4.2f, stroke)
        fill.color = SILVER; c.drawCircle(0f, bbY, 3.6f, fill)
        stroke.color = SILVER_DARK; stroke.strokeWidth = 0.9f; c.drawLine(-wx, -R - 2.5f, 0f, bbY - 3.6f, stroke); c.drawLine(-wx, -R + 2.5f, 0f, bbY + 3.6f, stroke)
        outline.strokeWidth = OW
        c.restore()
    }

    /** A piece of rope of her own, in the ground frame (it bends with the rope's shape under her). */
    private fun localRope(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        c.save(); c.concat(rig.root)
        tmp.reset()
        var first = true
        var x = -170f
        while (x <= 170f) { val y = ropeY(p.trDy, p.trSlope, p.trCurve, x); if (first) tmp.moveTo(x, y) else tmp.lineTo(x, y); first = false; x += 10f }
        ropeStroke(c, tmp, ROPE_W)
        c.restore()
    }

    /** Draws [path] as a braided rope [w] thick (outline, body, twist marks, a light streak). */
    private var twist: android.graphics.PathEffect? = null
    private var twistW = -1f
    fun ropeStroke(c: Canvas, path: Path, w: Float) {
        stroke.shader = null
        stroke.color = OUTLINE; stroke.strokeWidth = w + 2.4f; c.drawPath(path, stroke)
        stroke.color = ROPE; stroke.strokeWidth = w; c.drawPath(path, stroke)
        stroke.color = ROPE_LIGHT; stroke.strokeWidth = w * 0.28f; c.save(); c.translate(0f, -w * 0.22f); c.drawPath(path, stroke); c.restore()
        stroke.color = ROPE_DARK; stroke.strokeWidth = w * 0.95f
        if (twistW != w) { twist = android.graphics.DashPathEffect(floatArrayOf(w * 0.32f, w * 0.75f), 0f); twistW = w }   // v10.114.6: made once, not every frame
        stroke.pathEffect = twist
        c.drawPath(path, stroke); stroke.pathEffect = null
    }

    private fun wristsNow(rig: MonkeyRig) {
        if (!rig.hips.invert(hipsInv)) return
        for ((i, m) in arrayOf(rig.armLFore, rig.armRFore).withIndex()) {
            pt[0] = 0f; pt[1] = rig.foreLen + 2.5f; m.mapPoints(pt); hipsInv.mapPoints(pt)
            wrist[i * 2] = pt[0]; wrist[i * 2 + 1] = pt[1]
        }
    }

    /** Two braids from behind her ears, each ending in a red ribbon bow; they hang toward the real "down" and swing. */
    private fun braids(c: Canvas, p: Pose, t: Float) {
        val down = -(p.bodyRot + p.headRot)   // keep hanging toward the world's down
        val wob = p.trWobble.coerceIn(0f, 1f)
        val spin = (1f - p.spinX).coerceIn(0f, 2f) * 0.5f
        for (s in intArrayOf(-1, 1)) {
            val sway = 7f * sin(t * 2.1f + s) + 16f * wob * sin(t * 8.5f + s * 1.3f)
            val ang = (down * 0.85f + sway - s * (8f + 50f * spin) + p.trLie * 0f).coerceIn(-100f, 100f)
            c.save(); c.translate(s * 22f, -38f); c.rotate(ang)
            // braid: overlapping lobes
            for (k in 0 until 5) {
                val y = 4f + k * 6.4f; val w = 5.6f - k * 0.45f
                val bend = s * 1.2f * k * sin(t * 2f + k * 0.6f)
                fill.shader = null; fill.color = if (k % 2 == 0) HAIR else Color.rgb(0x2A, 0x1C, 0x18)
                oval.set(bend - w, y - 4.2f, bend + w, y + 4.2f); c.drawOval(oval, fill)
                outline.strokeWidth = 1.2f; c.drawOval(oval, outline)
            }
            outline.strokeWidth = OW
            val ey = 4f + 5 * 6.4f
            if (on("ribbons")) {
                fill.color = RIBBON
                for (side in intArrayOf(-1, 1)) {
                    tmp.reset(); tmp.moveTo(0f, ey - 1f); tmp.lineTo(side * 9f, ey - 6f); tmp.lineTo(side * 9.5f, ey + 4f); tmp.close()
                    c.drawPath(tmp, fill); outline.strokeWidth = 1.2f; c.drawPath(tmp, outline)
                }
                fill.color = RIBBON_DARK; c.drawCircle(0f, ey - 1f, 2.4f, fill); c.drawCircle(0f, ey - 1f, 2.4f, outline)
                outline.strokeWidth = OW
                // tails
                stroke.shader = null; stroke.color = RIBBON; stroke.strokeWidth = 2.2f
                tmp.reset(); tmp.moveTo(-1f, ey); tmp.quadTo(-3f, ey + 5f, -1.5f + sway * 0.1f, ey + 9f); c.drawPath(tmp, stroke)
                tmp.reset(); tmp.moveTo(1f, ey); tmp.quadTo(3f, ey + 5f, 2.5f + sway * 0.1f, ey + 8f); c.drawPath(tmp, stroke)
            } else {
                fill.color = HAIR; oval.set(-3.5f, ey - 3f, 3.5f, ey + 5f); c.drawOval(oval, fill)
            }
            c.restore()
        }
    }

    // ------------------------------------------------------------------ legs

    private fun solveLegs() {
        val p = pose
        val free = freeLegs
        for (i in 0..1) {
            val s = if (i == 0) -1f else 1f
            val hx = s * HIP_JX; val hy = -2f
            val reach = THIGH + SHIN
            val lift = if (i == 0) p.legLLift else p.legRLift
            // on the rope: the ankle just above the rope point under this foot (on the bike: on its pedal)
            val px: Float; val py: Float
            if (p.trBike > 0.5f) {
                val a = p.trPedal + (if (i == 0) 0f else Math.PI.toFloat())
                bikeHips(p, com.combo.monkeycompanion.character.Tara.BIKE_CRANK * cos(a), com.combo.monkeycompanion.character.Tara.BIKE_BB_Y + com.combo.monkeycompanion.character.Tara.BIKE_CRANK * sin(a) - 4f, rp)
                px = rp[0]; py = rp[1]
            } else {
                ropeHips(p, if (i == 0) p.trFootL else p.trFootR, rp)
                px = rp[0]; py = rp[1] - ANKLE_UP - lift
            }
            // free: swinging from the hip
            val swing = Math.toRadians((if (i == 0) p.legLSwing else p.legRSwing).toDouble()).toFloat()
            val fx = hx + s * reach * sin(swing); val fy = hy + reach * cos(swing) - lift
            var ax = px + (fx - px) * free; var ay = py + (fy - py) * free
            var dx = ax - hx; var dy = ay - hy
            var d = hypot(dx, dy)
            if (d > reach - 0.05f) { val k = (reach - 0.05f) / d; dx *= k; dy *= k; d = reach - 0.05f; ax = hx + dx; ay = hy + dy }
            if (d < 4f) d = 4f
            val h = sqrt(maxOf(0f, THIGH * THIGH - (d / 2f) * (d / 2f)))
            var nx = dy / d; var ny = -dx / d
            if (nx * s < 0f) { nx = -nx; ny = -ny }
            knee[i * 2] = hx + dx / 2f + nx * h; knee[i * 2 + 1] = hy + dy / 2f + ny * h
            ankle[i * 2] = ax; ankle[i * 2 + 1] = ay
            hipJ[i * 2] = hx; hipJ[i * 2 + 1] = hy
        }
    }

    override fun drawLegs(c: Canvas, rig: MonkeyRig) {
        solveLegs()
        c.save(); c.concat(rig.hips)
        // bare legs (skin) below the leggings, then the striped leggings to mid-calf
        stroke.shader = null
        for (i in 0..1) {
            stroke.color = OUTLINE; stroke.strokeWidth = 9.4f + 2 * OW
            c.drawLine(hipJ[i * 2], hipJ[i * 2 + 1], knee[i * 2], knee[i * 2 + 1], stroke)
            stroke.strokeWidth = 8f + 2 * OW; c.drawLine(knee[i * 2], knee[i * 2 + 1], ankle[i * 2], ankle[i * 2 + 1], stroke)
        }
        for (i in 0..1) {
            val kx = knee[i * 2]; val ky = knee[i * 2 + 1]; val ax = ankle[i * 2]; val ay = ankle[i * 2 + 1]
            stroke.color = SKIN; stroke.strokeWidth = 8f; c.drawLine(kx, ky, ax, ay, stroke)
            // leggings: thigh + the top 55 % of the shin, white with magenta stripes
            val mx = kx + (ax - kx) * 0.55f; val my = ky + (ay - ky) * 0.55f
            stroke.color = STRIPE_A; stroke.strokeWidth = 9.4f; c.drawLine(hipJ[i * 2], hipJ[i * 2 + 1], kx, ky, stroke)
            stroke.strokeWidth = 8.2f; c.drawLine(kx, ky, mx, my, stroke)
            stripes(c, hipJ[i * 2], hipJ[i * 2 + 1], kx, ky, 9.4f)
            stripes(c, kx, ky, mx, my, 8.2f)
            stroke.color = STRIPE_B; stroke.strokeWidth = 2.2f
            val ux = (ax - kx); val uy = (ay - ky); val ul = hypot(ux, uy).coerceAtLeast(0.01f)
            c.drawLine(mx - uy / ul * 4.4f, my + ux / ul * 4.4f, mx + uy / ul * 4.4f, my - ux / ul * 4.4f, stroke)
        }
        for (i in 0..1) feet(c, i)
        c.restore()
    }

    /** Magenta stripes across a white legging segment. */
    private fun stripes(c: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, w: Float) {
        val len = hypot(x1 - x0, y1 - y0).coerceAtLeast(0.01f)
        val ux = (x1 - x0) / len; val uy = (y1 - y0) / len
        stroke.color = STRIPE_B; stroke.strokeWidth = 2.1f
        var d = 2.5f
        while (d < len - 1f) {
            val x = x0 + ux * d; val y = y0 + uy * d
            c.drawLine(x - uy * w * 0.5f, y + ux * w * 0.5f, x + uy * w * 0.5f, y - ux * w * 0.5f, stroke)
            d += 4.6f
        }
    }

    /** A bare foot lying along the rope (or pointing when free), a silver anklet with bells, and the rope over her arch. */
    private fun feet(c: Canvas, i: Int) {
        val p = pose
        val s = if (i == 0) -1f else 1f
        val ax = ankle[i * 2]; val ay = ankle[i * 2 + 1]
        val free = freeLegs
        val lift = if (i == 0) p.legLLift else p.legRLift
        // along the rope: its angle in hips space; free / lifted: pointed toes
        val ropeAng = Math.toDegrees(p.trSlope.toDouble()).toFloat() - p.bodyRot
        val pointed = if (p.trBike > 0.5f) 0f else maxOf(free, (lift / 8f).coerceIn(0f, 1f))
        val ang = ropeAng * (1f - pointed) + s * 40f * pointed
        c.save(); c.translate(ax, ay); c.rotate(ang)
        fill.shader = null; fill.color = SKIN
        tmp.reset(); tmp.moveTo(-3.5f * s, -2f); tmp.quadTo(-5f * s, ANKLE_UP - 0.6f, 0f, ANKLE_UP - 0.4f); tmp.lineTo(7.5f * s, ANKLE_UP - 0.6f)
        tmp.quadTo(11f * s, ANKLE_UP - 1.2f, 9.5f * s, 2f); tmp.quadTo(4f * s, -0.4f, 3.2f * s, -2.4f); tmp.close()
        c.drawPath(tmp, fill); outline.strokeWidth = 1.5f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        // toes curled round the rope
        stroke.shader = null; stroke.color = SKIN_SHADE; stroke.strokeWidth = 0.8f
        for (k in 0..2) { val x = (6f + k * 1.4f) * s; c.drawLine(x, ANKLE_UP - 3.2f, x + 0.3f * s, ANKLE_UP - 1.2f, stroke) }
        if (on("anklets")) {
            stroke.color = SILVER_DARK; stroke.strokeWidth = 2.8f; c.drawLine(-4.6f, -2.2f, 4.6f, -2.2f, stroke)
            stroke.color = SILVER; stroke.strokeWidth = 1.6f; c.drawLine(-4.4f, -2.5f, 4.4f, -2.5f, stroke)
            val jingle = p.trWobble.coerceIn(0f, 1f)
            for (k in -1..1) {
                val bx = k * 3.2f; val by = 0f + 0.8f * sin(now * 20f + k + i) * jingle
                fill.color = SILVER; c.drawCircle(bx, by, 1.5f, fill)
                outline.strokeWidth = 0.8f; c.drawCircle(bx, by, 1.5f, outline); outline.strokeWidth = OW
                if (jingle > 0.4f && sin(now * 9f + k * 2f + i) > 0.6f) { fill.color = Color.WHITE; c.drawCircle(bx - 0.5f, by - 0.6f, 0.7f, fill) }
            }
        }
        c.restore()
    }

    // ------------------------------------------------------------------ torso

    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        val p = pose
        c.save(); c.concat(rig.hips)
        // the skirt hangs toward the real down and flares out when she twirls or works hard
        val hang = (-p.bodyRot * 0.35f).coerceIn(-25f, 25f)
        val flare = 1f + 0.35f * (1f - p.spinX).coerceIn(0f, 2f) * 0.5f + 0.12f * p.trWobble
        c.save(); c.rotate(hang * (1f - p.trLie), 0f, -12f)
        for ((tier, col) in arrayOf(0 to TEAL_DARK, 1 to TEAL)) {
            val top = -14f + tier * 7f; val bot = 1f + tier * 5f
            val wTop = 17f + tier * 2f; val wBot = (24f + tier * 3f) * flare
            tmp.reset(); tmp.moveTo(-wTop, top); tmp.lineTo(wTop, top); tmp.lineTo(wBot, bot)
            // scalloped hem
            val n = 6
            for (k in n downTo 1) {
                val x0 = -wBot + 2f * wBot * k / n; val x1 = -wBot + 2f * wBot * (k - 1) / n
                tmp.quadTo((x0 + x1) / 2f, bot + 5f, x1, bot)
            }
            tmp.close()
            fill.shader = null; fill.color = col; c.drawPath(tmp, fill)
            outline.strokeWidth = 1.5f; c.drawPath(tmp, outline)
            stroke.shader = null; stroke.color = TEAL_LIGHT; stroke.strokeWidth = 1.1f
            for (k in -2..2) c.drawLine(k * wTop * 0.38f, top + 2f, k * wBot * 0.38f, bot - 1f, stroke)
        }
        outline.strokeWidth = OW
        c.restore()
        // the top: magenta bodice
        c.save(); c.scale(0.78f, 0.93f); c.translate(0f, -4f)
        fill.shader = null; fill.color = TOP; c.drawPath(suit, fill)
        c.save(); c.clipPath(suit)
        fill.color = TOP_DARK; c.drawRect(-30f, -60f, -15f, 10f, fill)
        fill.color = TOP_LIGHT; oval.set(4f, -54f, 16f, -34f); c.drawOval(oval, fill)
        // round neckline
        fill.color = SKIN; oval.set(-10f, -66f, 10f, -52f); c.drawOval(oval, fill)
        stroke.shader = null; stroke.color = YELLOW; stroke.strokeWidth = 2.2f
        oval.set(-10.5f, -66.5f, 10.5f, -51.5f); c.drawArc(oval, 0f, 180f, false, stroke)
        // yellow zigzag hem
        fill.color = YELLOW
        tmp.reset(); tmp.moveTo(-26f, -6f)
        var x = -26f; var up = true
        while (x < 26f) { x += 4f; tmp.lineTo(x, if (up) -11f else -6f); up = !up }
        tmp.lineTo(26f, 8f); tmp.lineTo(-26f, 8f); tmp.close(); c.drawPath(tmp, fill)
        c.restore()
        c.drawPath(suit, outline)
        c.restore()
        // a yellow star on her chest
        star(c, 1f, -36f, 6f, YELLOW, true)
        c.restore()
    }

    private fun star(c: Canvas, cx: Float, cy: Float, r: Float, col: Int, line: Boolean) {
        tmp.reset()
        for (k in 0 until 10) {
            val a = -Math.PI.toFloat() / 2f + k * Math.PI.toFloat() / 5f
            val rr = if (k % 2 == 0) r else r * 0.45f
            val x = cx + rr * cos(a); val y = cy + rr * sin(a)
            if (k == 0) tmp.moveTo(x, y) else tmp.lineTo(x, y)
        }
        tmp.close(); fill.shader = null; fill.color = col; c.drawPath(tmp, fill)
        if (line) { outline.strokeWidth = 1.1f; c.drawPath(tmp, outline); outline.strokeWidth = OW }
    }

    // ------------------------------------------------------------------ arms

    override fun drawArms(c: Canvas, rig: MonkeyRig) {
        val sleeve = rig.upperLen * 0.5f
        for (pass in arrayOf(true, false)) {
            limb(c, rig.armLUpper, rig.upperLen, 6.8f, SKIN, pass); limb(c, rig.armLFore, rig.foreLen, 6.4f, SKIN, pass)
            limb(c, rig.armRUpper, rig.upperLen, 6.8f, SKIN, pass); limb(c, rig.armRFore, rig.foreLen, 6.4f, SKIN, pass)
        }
        // puffed yellow sleeves
        for (m in arrayOf(rig.armLUpper, rig.armRUpper)) {
            c.save(); c.concat(m)
            fill.shader = null; fill.color = YELLOW; oval.set(-7f, -7f, 7f, sleeve + 1f); c.drawOval(oval, fill)
            outline.strokeWidth = 1.5f; c.drawOval(oval, outline); outline.strokeWidth = OW
            stroke.shader = null; stroke.color = YELLOW_DARK; stroke.strokeWidth = 1f
            c.drawLine(-3f, -2f, -2.5f, sleeve, stroke); c.drawLine(3f, -2f, 2.5f, sleeve, stroke)
            c.restore()
        }
        // gold bangles
        for (m in arrayOf(rig.armLFore, rig.armRFore)) {
            c.save(); c.concat(m)
            stroke.color = GOLD; stroke.strokeWidth = 1.8f
            c.drawLine(-3.6f, rig.foreLen - 4f, 3.6f, rig.foreLen - 4f, stroke); c.drawLine(-3.6f, rig.foreLen - 6.4f, 3.6f, rig.foreLen - 6.4f, stroke)
            c.restore()
        }
        wristsNow(rig)
        hands(c, rig, false)
    }

    private fun hands(c: Canvas, rig: MonkeyRig, gripOnly: Boolean) {
        val g = grip
        c.save(); c.concat(rig.hips)
        for (i in 0..1) {
            val holding = (i == 1 && g == 2) || g == 3
            if (gripOnly && !holding) continue
            val x = wrist[i * 2]; val y = wrist[i * 2 + 1]
            fill.shader = null; fill.color = SKIN
            oval.set(x - 4.4f, y - 4f, x + 4.4f, y + 4.2f); c.drawOval(oval, fill)
            outline.strokeWidth = 1.5f; c.drawOval(oval, outline); outline.strokeWidth = OW
        }
        c.restore()
    }

    private val grip: Int get() = if (!on("kambu")) 0 else (pose.kbGrip + 0.5f).toInt()

    // ------------------------------------------------------------------ her kambu

    private val geom = FloatArray(5)
    private fun stickGeom(out: FloatArray): Boolean {
        val p = pose
        val g = grip
        if (g == 0) return false
        val a = atan2(p.kbS, p.kbC)
        val dx = sin(a); val dy = -cos(a)
        val cx: Float; val cy: Float
        when (g) {
            1 -> { out[0] = 6f; out[1] = -40f; out[2] = sin(0.9f); out[3] = -cos(0.9f); out[4] = STICK / 2f; return true }   // across her back
            3 -> { cx = (wrist[0] + wrist[2]) / 2f; cy = (wrist[1] + wrist[3]) / 2f }
            else -> { cx = wrist[2]; cy = wrist[3] }
        }
        out[0] = cx; out[1] = cy; out[2] = dx; out[3] = dy; out[4] = STICK / 2f * p.kbLen.coerceIn(0.15f, 1f)
        return true
    }

    private fun drawStick(c: Canvas, rig: MonkeyRig, t: Float) {
        if (!stickGeom(geom)) return
        val p = pose
        val cx = geom[0]; val cy = geom[1]; val dx = geom[2]; val dy = geom[3]; val half = geom[4]
        c.save(); c.concat(rig.hips)
        val blur = p.kbBlur.coerceIn(0f, 1f)
        val a = atan2(dx, -dy)
        if (blur > 0.05f && grip != 1) {
            fill.shader = RadialGradient(cx, cy, half + 4f, intArrayOf(Color.argb((30 * blur).toInt(), 255, 220, 220), Color.argb((90 * blur).toInt(), 255, 200, 200), Color.argb(0, 255, 200, 200)),
                floatArrayOf(0f, 0.85f, 1f), Shader.TileMode.CLAMP)
            oval.set(cx - half - 4f, cy - (half + 4f) * p.kbLen.coerceIn(0.35f, 1f), cx + half + 4f, cy + (half + 4f) * p.kbLen.coerceIn(0.35f, 1f))
            c.drawOval(oval, fill); fill.shader = null
            for (k in 5 downTo 1) {
                val ga = a - k * 0.32f
                val gx = sin(ga); val gy = -cos(ga)
                stroke.shader = null; stroke.color = if (k % 2 == 0) POLE_RED else POLE_WHITE; stroke.alpha = (120 * blur * (1f - k / 6f)).toInt(); stroke.strokeWidth = 4.4f
                c.drawLine(cx - gx * half, cy - gy * half, cx + gx * half, cy + gy * half, stroke)
            }
            stroke.alpha = 255
            stroke.color = Color.WHITE; stroke.alpha = (170 * blur).toInt(); stroke.strokeWidth = 2f
            val deg = Math.toDegrees(a.toDouble()).toFloat() - 90f
            oval.set(cx - half - 3f, cy - half - 3f, cx + half + 3f, cy + half + 3f)
            c.drawArc(oval, deg - 70f, 60f, false, stroke); c.drawArc(oval, deg + 110f, 60f, false, stroke)
            stroke.alpha = 255
        }
        stickBody(c, cx - dx * half, cy - dy * half, cx + dx * half, cy + dy * half)
        c.restore()
    }

    /** Red-and-white striped stick with brass caps. */
    private fun stickBody(c: Canvas, x0: Float, y0: Float, x1: Float, y1: Float) {
        stroke.shader = null
        stroke.color = OUTLINE; stroke.strokeWidth = 4.2f + 3f; c.drawLine(x0, y0, x1, y1, stroke)
        stroke.color = POLE_WHITE; stroke.strokeWidth = 4.2f; c.drawLine(x0, y0, x1, y1, stroke)
        val len = hypot(x1 - x0, y1 - y0).coerceAtLeast(0.01f)
        val ux = (x1 - x0) / len; val uy = (y1 - y0) / len
        stroke.color = POLE_RED; stroke.strokeWidth = 4.2f
        var d = 4f
        while (d < len - 6f) { c.drawLine(x0 + ux * d, y0 + uy * d, x0 + ux * (d + 3.4f), y0 + uy * (d + 3.4f), stroke); d += 7f }
        for ((ex, ey, s) in arrayOf(Triple(x0, y0, 1f), Triple(x1, y1, -1f))) {
            stroke.color = OUTLINE; stroke.strokeWidth = 5.4f + 2.6f
            c.drawLine(ex, ey, ex + ux * s * 4.5f, ey + uy * s * 4.5f, stroke)
            stroke.color = BRASS; stroke.strokeWidth = 5.4f
            c.drawLine(ex, ey, ex + ux * s * 4.5f, ey + uy * s * 4.5f, stroke)
            stroke.color = BRASS_DARK; stroke.strokeWidth = 1f
            val mx = ex + ux * s * 3f; val my = ey + uy * s * 3f
            c.drawLine(mx - uy * 2.6f, my + ux * 2.6f, mx + uy * 2.6f, my - ux * 2.6f, stroke)
        }
    }

    // ------------------------------------------------------------------ head

    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) {
        fill.shader = null; fill.color = SKIN_SHADE
        oval.set(-5.2f, -14f, 5.2f, 5f); c.drawRoundRect(oval, 4f, 4f, fill)
        fill.color = SKIN; oval.set(-4.7f, -14f, 4.7f, 3.5f); c.drawRoundRect(oval, 4f, 4f, fill)
        for (s in intArrayOf(-1, 1)) {
            fill.color = SKIN; oval.set(s * 26.5f - 4f, -42f, s * 26.5f + 4f, -32f); c.drawOval(oval, fill)
            outline.strokeWidth = 1.4f; c.drawOval(oval, outline); outline.strokeWidth = OW
            stroke.shader = null; stroke.color = GOLD; stroke.strokeWidth = 1.2f   // tiny gold hoops
            oval.set(s * 26.8f - 2.2f, -32.5f, s * 26.8f + 2.2f, -27.5f); c.drawOval(oval, stroke)
        }
        fill.shader = faceShader; c.drawPath(faceOval, fill); fill.shader = null
        outline.strokeWidth = 2f; c.drawPath(faceOval, outline); outline.strokeWidth = OW
        // hair: a centre parting, smooth sides down to the braids, and two little curls on her forehead
        fill.color = HAIR
        for (s in floatArrayOf(-1f, 1f)) {
            tmp.reset(); tmp.moveTo(0f, -68f)
            tmp.cubicTo(s * 16f, -69f, s * 31f, -58f, s * 29f, -36f)
            tmp.quadTo(s * 27.5f, -31f, s * 24.5f, -30f)
            tmp.quadTo(s * 25f, -46f, s * 17f, -53f)
            tmp.cubicTo(s * 11f, -57f, s * 4f, -57f, 0.6f * s, -58f)
            tmp.close()
            c.drawPath(tmp, fill); outline.strokeWidth = 1.6f; c.drawPath(tmp, outline); outline.strokeWidth = OW
            // a small curl at the parting
            tmp.reset(); tmp.moveTo(s * 1f, -58.5f); tmp.quadTo(s * 9f, -59f, s * 8f, -52.5f); tmp.quadTo(s * 6f, -55f, s * 3f, -54.5f); tmp.close()
            c.drawPath(tmp, fill); outline.strokeWidth = 1.2f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        }
        stroke.shader = null; stroke.color = HAIR_SHINE; stroke.strokeWidth = 1.5f
        for (s in floatArrayOf(-1f, 1f)) { tmp.reset(); tmp.moveTo(s * 5f, -64.5f); tmp.quadTo(s * 18f, -63f, s * 24f, -50f); c.drawPath(tmp, stroke) }
        // red pottu
        fill.color = Color.rgb(0xD0, 0x14, 0x24); c.drawCircle(0f, -47f, 1.6f, fill)
    }

    /** The gold hairband with a star (behind the parting). */
    override fun drawHeadExtras(c: Canvas, p: Pose, t: Float) {
        stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = 3.8f
        oval.set(-25f, -69.5f, 25f, -47f); c.drawArc(oval, 200f, 140f, false, stroke)
        stroke.color = GOLD; stroke.strokeWidth = 2.4f; c.drawArc(oval, 200f, 140f, false, stroke)
        star(c, 13f, -66f, 5.2f, GOLD, true)
        fill.color = Color.WHITE; c.drawCircle(12f, -67.5f, 0.9f, fill)
    }
    override fun drawCheeks(c: Canvas, p: Pose) = cuteGirlCheeks(c, p)
    override fun drawBrows(c: Canvas, p: Pose) = cuteGirlBrows(c, p, HAIR)
    override fun drawNose(c: Canvas, p: Pose) = cuteGirlNose(c, p, SKIN_SHADE)
    override fun drawMouth(c: Canvas, p: Pose) = cuteGirlMouth(c, p)
    override fun drawEyes(c: Canvas, p: Pose) = cuteGirlEyes(c, p)

    // ------------------------------------------------------------------ fx

    override fun drawFront(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        if (grip != 1 && p.kbBehind <= 0.5f) drawStick(c, rig, t)
        if (grip == 2 || grip == 3) hands(c, rig, true)
        if (p.trWobble > 0.55f) effortFx(c, rig, ((p.trWobble - 0.55f) / 0.45f).coerceIn(0f, 1f), t)
        popBody(c)
        if (p.trLie > 0.6f && p.eyeOpen < 0.3f) zzz(c, rig, t)
    }

    /** Fighting for balance: a sweat drop and little wobble marks by her head. */
    private fun effortFx(c: Canvas, rig: MonkeyRig, e: Float, t: Float) {
        c.save(); c.concat(rig.head)
        fill.shader = null; fill.color = Color.rgb(0x9C, 0xD8, 0xFF); fill.alpha = (230 * e).toInt()
        tmp.reset(); tmp.moveTo(34f, -64f); tmp.quadTo(39f, -55f, 34f, -53f); tmp.quadTo(29f, -55f, 34f, -64f); tmp.close()
        c.drawPath(tmp, fill); fill.alpha = 255
        stroke.shader = null; stroke.color = OUTLINE; stroke.alpha = (200 * e).toInt(); stroke.strokeWidth = 1.6f
        for (s in intArrayOf(-1, 1)) {
            val o = 2f * sin(t * 14f + s)
            c.drawLine(s * 40f, -46f + o, s * 46f, -50f + o, stroke); c.drawLine(s * 41f, -38f + o, s * 48f, -38f + o, stroke)
        }
        stroke.alpha = 255
        c.restore()
    }

    /** Asleep: three little z's floating up from her head. */
    private fun zzz(c: Canvas, rig: MonkeyRig, t: Float) {
        pt[0] = 0f; pt[1] = -70f; rig.head.mapPoints(pt)
        val sc = rig.scale
        stroke.shader = null; stroke.color = Color.rgb(0x5A, 0x4A, 0x8A); stroke.strokeWidth = 2.2f * sc
        for (k in 0..2) {
            val ph = (t * 0.35f + k / 3f) % 1f
            val x = pt[0] + (24f + 14f * ph + 4f * sin(t * 2f + k)) * sc; val y = pt[1] - (8f + 40f * ph) * sc
            val z = (4f + 4f * ph) * sc
            stroke.alpha = (255 * (1f - ph) * minOf(1f, ph * 5f)).toInt()
            tmp.reset(); tmp.moveTo(x - z, y - z); tmp.lineTo(x + z, y - z); tmp.lineTo(x - z, y + z); tmp.lineTo(x + z, y + z)
            c.drawPath(tmp, stroke)
        }
        stroke.alpha = 255
    }
}

/** The full-screen rope: tied at both screen edges with a knot round a little peg, drawn from TaraRope's nodes. */
object TaraRopeFx {
    private val r = TaraRenderer()
    private val layer = android.graphics.RectF()
    private val path = Path()
    private val mtx = android.graphics.Matrix()
    private val fill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { style = android.graphics.Paint.Style.FILL }
    private val line = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { style = android.graphics.Paint.Style.STROKE; strokeCap = android.graphics.Paint.Cap.ROUND; strokeJoin = android.graphics.Paint.Join.ROUND }

    /**
     * Draws the rope across [w] at height [y0] (the straight line between the ties), from [rope]'s nodes; [reveal] 0..1
     * shows only the left part (it flying in), [scale] = rig units -> px for the thickness.
     */
    fun draw(c: Canvas, rope: com.combo.monkeycompanion.engine.rope.TaraRope, y0: Float, scale: Float, reveal: Float = 1f, yOf: ((Float) -> Float)? = null, alpha: Float = 1f) {
        val layered = alpha < 0.995f
        if (layered) { layer.set(-50f, -4000f, rope.width + 50f, y0 + 4000f); c.saveLayerAlpha(layer, (255 * alpha.coerceIn(0f, 1f)).toInt()) }
        path.reset()
        val n = rope.n
        val last = (n * reveal.coerceIn(0f, 1f)).toInt().coerceAtLeast(1)
        for (i in 0..last) {
            val x = i * rope.dx
            val y = y0 + (yOf?.invoke(x) ?: rope.y[i])
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        c.save(); c.scale(scale, scale)
        val inv = 1f / scale
        mtx.setScale(inv, inv)
        path.transform(mtx)
        r.ropeStroke(c, path, TaraRenderer.ROPE_W)
        c.restore()
        // pegs and knots at the ties
        for (side in 0..1) {   // v10.114.6: no new objects per frame
            if (side == 1 && reveal < 0.999f) continue
            val x = if (side == 0) 0f else rope.width
            val px = if (x == 0f) 6f * scale else x - 6f * scale
            fill.color = Color.rgb(0x8A, 0x5A, 0x2E); c.drawCircle(px, y0, 5.2f * scale, fill)
            line.color = MonkeyRenderer.OUTLINE; line.strokeWidth = 1.6f * scale; c.drawCircle(px, y0, 5.2f * scale, line)
            fill.color = Color.rgb(0xC8, 0x92, 0x52); c.drawCircle(px - 1.2f * scale, y0 - 1.2f * scale, 2f * scale, fill)
            line.color = TaraRenderer.ROPE_DARK; line.strokeWidth = 2.4f * scale
            val sd = if (x == 0f) 1f else -1f
            c.drawLine(px + sd * 3f * scale, y0 - 4f * scale, px + sd * 8f * scale, y0 + 7f * scale, line)
            c.drawLine(px + sd * 6f * scale, y0 - 4f * scale, px + sd * 3f * scale, y0 + 9f * scale, line)
        }
        if (layered) c.restore()
    }
}

/** The edge-hide peek: her face on its side, the parting, a braid with a red bow, the gold star band. */
object TaraPeek : PeekFace("tara") {
    override fun drawFace(c: Canvas, wear: Wear?, s: State) {
        val tw = s.tw; val cy = s.cy
        val bob = if (s.peeking) sin(s.t * 6f) * 0.08f * tw else 0f
        fill(TaraRenderer.HAIR); r.set(-0.5f * tw, cy - 0.52f * tw + bob, 0.1f * tw, cy + 0.52f * tw + bob); c.drawOval(r, paint)
        fill(TaraRenderer.HAIR); r.set(-0.2f * tw, cy + 0.38f * tw + bob, 0.05f * tw, cy + 0.85f * tw + bob); c.drawOval(r, paint)   // a braid
        if (wear == null || wear.has("ribbons")) { fill(TaraRenderer.RIBBON); r.set(-0.16f * tw, cy + 0.8f * tw + bob, 0.02f * tw, cy + 0.95f * tw + bob); c.drawOval(r, paint) }
        fill(TaraRenderer.SKIN); r.set(-0.4f * tw, cy - 0.46f * tw + bob, 0.44f * tw, cy + 0.44f * tw + bob); c.drawOval(r, paint)
        fill(TaraRenderer.GOLD); r.set(-0.34f * tw, cy - 0.4f * tw + bob, -0.26f * tw, cy + 0.4f * tw + bob); c.drawRect(r, paint)
        fill(TaraRenderer.HAIR); r.set(-0.3f * tw, cy - 0.05f * tw + bob, -0.16f * tw, cy + 0.05f * tw + bob); c.drawOval(r, paint)
        for (i in 0..1) {
            val y = eyeY(s, i) + bob
            fill(Color.rgb(0x2A, 0x18, 0x10)); c.drawCircle(0.25f * tw + s.look * 0.5f, y, if (s.blink) 0.02f * tw else 0.085f * tw, paint)
            if (!s.blink) { fill(Color.WHITE); c.drawCircle(0.22f * tw + s.look * 0.5f, y - 0.03f * tw, 0.025f * tw, paint) }
        }
    }
}
