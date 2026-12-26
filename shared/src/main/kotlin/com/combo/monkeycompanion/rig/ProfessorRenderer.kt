package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.combo.monkeycompanion.character.Wear
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Professor (id "professor"): an ORIGINAL chibi old-school chemistry professor. Warm wheat skin, a round friendly face
 * with a shiny bald dome, fluffy white tufts over the ears, bushy white brows, round gold wire glasses over small kind
 * eyes, a round rosy nose and a white walrus moustache. A long white lab coat (open at the front, breast pocket with two
 * pens) over a mustard sweater vest, a white shirt collar and a red bow tie; grey trousers and brown shoes.
 *
 * His flask (Erlenmeyer, held by the neck in his right hand) shows Pose.pfHue, swirls with pfTilt (the liquid stays
 * level), bubbles with pfFizz and rattles with pfShake. pfBoom is the blast flash, pfBroken leaves only the scorched
 * bottom, pfShards the flying glass, pfFire / pfHairFire the flames, pfSmoke / pfSmokeK the coloured smoke cloud,
 * pfSoot / pfFrazzle the cartoon-black face and frazzled grey hair (clean rings where the glasses were), pfLensDirt
 * sooty lenses. All motion is a pure function of time.
 */
class ProfessorRenderer : V1014BodyRenderer() {
    companion object {
        val SKIN = Color.rgb(0xD8, 0xA2, 0x74)
        val SKIN_SHADE = Color.rgb(0xAE, 0x76, 0x4C)
        val SKIN_LIGHT = Color.rgb(0xF0, 0xC6, 0x9C)
        val HAIR = Color.rgb(0xF6, 0xF6, 0xF8)
        val HAIR_SHADE = Color.rgb(0xC8, 0xCC, 0xD8)
        val SOOT = Color.rgb(0x26, 0x22, 0x24)
        val SOOT_GREY = Color.rgb(0x76, 0x70, 0x74)
        val COAT = Color.rgb(0xFC, 0xFC, 0xFA)
        val COAT_SHADE = Color.rgb(0xDC, 0xE0, 0xE8)
        val VEST = Color.rgb(0xC8, 0x92, 0x2E)
        val VEST_DARK = Color.rgb(0x9A, 0x6C, 0x1C)
        val SHIRT = Color.rgb(0xF4, 0xF6, 0xFA)
        val BOWTIE = Color.rgb(0xD0, 0x26, 0x34)
        val BOWTIE_DARK = Color.rgb(0x92, 0x14, 0x20)
        val TROUSER = Color.rgb(0x6A, 0x6E, 0x7C)
        val TROUSER_DARK = Color.rgb(0x4C, 0x50, 0x5C)
        val SHOE = Color.rgb(0x6A, 0x3E, 0x1E)
        val SHOE_DARK = Color.rgb(0x44, 0x26, 0x10)
        val GOLD = Color.rgb(0xD6, 0xA8, 0x3A)
        val GLASS = Color.argb(70, 0xC8, 0xE8, 0xFF)
        val GLASS_EDGE = Color.rgb(0x6E, 0x8C, 0xA8)
        val PEN_BLUE = Color.rgb(0x2E, 0x5A, 0xC8)
        val PEN_RED = Color.rgb(0xD0, 0x30, 0x30)
        val FLAME_RED = Color.rgb(0xF0, 0x44, 0x1E)
        val FLAME = Color.rgb(0xFF, 0x9A, 0x1E)
        val FLAME_CORE = Color.rgb(0xFF, 0xE8, 0x60)
        /** The solution colours by Pose.pfHue: green, blue, purple, pink, orange. */
        val HUES = intArrayOf(Color.rgb(0x46, 0xD8, 0x5C), Color.rgb(0x3C, 0x9C, 0xFF), Color.rgb(0x9A, 0x5C, 0xF0), Color.rgb(0xFF, 0x5C, 0xB4), Color.rgb(0xFF, 0x96, 0x2A))
        /** The smoke cloud's colours. */
        val SMOKE = intArrayOf(Color.rgb(0xFF, 0x7C, 0xC4), Color.rgb(0xAE, 0x82, 0xFF), Color.rgb(0x6E, 0xE6, 0xAE), Color.rgb(0xFF, 0xDC, 0x5A), Color.rgb(0x6E, 0xCC, 0xFF), Color.rgb(0xFF, 0xA8, 0x5C))
        const val HIP_JX = 8.5f
        const val THIGH = 14.6f
        const val SHIN = 14.6f
        const val ANKLE_Y = 25.6f
        const val HEAD_SCALE = 1.2f
        const val HEAD_DROP = 8f

        /** True inside the app's overlay window: the blast flash and the bubbles are drawn full-screen by ProfessorFx there (a window would clip them). */
        @JvmStatic var windowed = false

        fun hue(h: Float): Int {
            val x = h.coerceIn(0f, 4f); val i = min(3, x.toInt()); val f = x - i
            return mix(HUES[i], HUES[i + 1], f)
        }
        fun mix(a: Int, b: Int, f: Float): Int {
            val k = f.coerceIn(0f, 1f)
            return Color.rgb((Color.red(a) + (Color.red(b) - Color.red(a)) * k).toInt(), (Color.green(a) + (Color.green(b) - Color.green(a)) * k).toInt(),
                (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k).toInt())
        }
    }
    override val skin = SKIN
    override val skinShade = SKIN_SHADE
    override val hair = HAIR
    override val headScale: Float = HEAD_SCALE
    override val headDrop: Float = HEAD_DROP
    override val glintEye: FloatArray? = null
    private val BOX = floatArrayOf(-50f, -104f, 50f, 6f)
    override val faceBox: FloatArray get() = BOX

    /** A round face with a tall bald dome. */
    private val faceOval = Path().apply {
        moveTo(0f, -70f)
        cubicTo(18f, -70f, 27f, -56f, 27f, -38f)
        cubicTo(27f, -21f, 17f, -8.5f, 0f, -7.5f)
        cubicTo(-17f, -8.5f, -27f, -21f, -27f, -38f)
        cubicTo(-27f, -56f, -18f, -70f, 0f, -70f)
        close()
    }
    private val faceShader = RadialGradient(-7f, -50f, 46f, intArrayOf(SKIN_LIGHT, SKIN, SKIN_SHADE), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
    private val sootShader = RadialGradient(2f, -38f, 38f, intArrayOf(Color.rgb(0x5E, 0x54, 0x52), Color.rgb(0x3A, 0x32, 0x32), Color.rgb(0x1C, 0x16, 0x16)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
    private val hipsInv = Matrix()
    private val pt = FloatArray(2)
    private val knee = FloatArray(4)
    private val ankle = FloatArray(4)
    private val hipJ = FloatArray(4)
    private val wrist = FloatArray(4)
    private val tmp2 = Path()
    private val sooted: Float get() = pose.pfSoot.coerceIn(0f, 1f)
    private val hairCol: Int get() = mix(HAIR, SOOT_GREY, sooted)
    private val hairShadeCol: Int get() = mix(HAIR_SHADE, SOOT, sooted)

    override fun drawJets(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit

    private fun wristsNow(rig: MonkeyRig) {
        if (!rig.hips.invert(hipsInv)) return
        for ((i, m) in arrayOf(rig.armLFore, rig.armRFore).withIndex()) {
            pt[0] = 0f; pt[1] = rig.foreLen + 2.5f; m.mapPoints(pt); hipsInv.mapPoints(pt)
            wrist[i * 2] = pt[0]; wrist[i * 2 + 1] = pt[1]
        }
    }

    private var goneLayer = false

    override fun drawBehind(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        pushBody(c, rig, p)
        // vanishing into (or appearing out of) his own smoke: the body goes into a fading layer, the cloud stays
        goneLayer = p.pfGone > 0.01f
        if (goneLayer) c.saveLayerAlpha(null, (255 * (1f - p.pfGone.coerceIn(0f, 1f))).toInt())
        // the back of the lab coat, flapping behind the legs (more when the fizz jet pulls him)
        c.save(); c.concat(rig.hips)
        val flap = 2f * sin(t * 2f) + p.pfJet * (10f + 4f * sin(t * 20f))
        tmp.reset(); tmp.moveTo(-19f, -10f); tmp.lineTo(19f, -10f)
        tmp.quadTo(23f, 8f, 21f - flap * 0.3f, 22f - flap * 0.2f)
        tmp.lineTo(-23f - flap, 22f - flap * 0.5f)
        tmp.quadTo(-23f, 6f, -19f, -10f); tmp.close()
        fill.shader = null; fill.color = COAT_SHADE; c.drawPath(tmp, fill)
        outline.strokeWidth = 1.5f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        c.restore()
        if (p.pfSmoke > 0.02f && !goneLayer) smokeCloud(c, rig, p, t, true)
    }

    // ------------------------------------------------------------------ legs

    private fun solveLegs() {
        val p = pose
        for (i in 0..1) {
            val s = if (i == 0) -1f else 1f
            val swing = Math.toRadians((if (i == 0) p.legLSwing else p.legRSwing).toDouble()).toFloat()
            val lift = if (i == 0) p.legLLift else p.legRLift
            val hx = s * HIP_JX; val hy = -2f
            val reach = THIGH + SHIN
            var ax = s * (HIP_JX - 4.5f + (THIGH + SHIN) * 0.94f * sin(swing))
            var ay = minOf(ANKLE_Y - p.bodyY, hy + 27.6f * cos(swing) + 0.01f) - lift
            var dx = ax - hx; var dy = ay - hy
            var d = hypot(dx, dy)
            if (d > reach - 0.05f) { val k = (reach - 0.05f) / d; dx *= k; dy *= k; d = reach - 0.05f; ax = hx + dx; ay = hy + dy }
            if (d < 4f) d = 4f
            // v10.114.2: the knees open out less than Natya's dancer turnout (an old man's straight legs); the rest of the bend
            // goes toward the viewer, so it only shortens the leg
            val h = 0.4f * sqrt(maxOf(0f, THIGH * THIGH - (d / 2f) * (d / 2f)))
            var nx = dy / d; var ny = -dx / d
            if (nx * s < 0f) { nx = -nx; ny = -ny }
            knee[i * 2] = hx + dx / 2f + nx * h; knee[i * 2 + 1] = hy + dy / 2f + ny * h
            ankle[i * 2] = ax; ankle[i * 2 + 1] = ay
            hipJ[i * 2] = hx; hipJ[i * 2 + 1] = hy
        }
    }

    override fun drawLegs(c: Canvas, rig: MonkeyRig) {
        c.save(); c.concat(rig.hips)
        solveLegs()
        for (i in 0..1) trouser(c, i)
        for (i in 0..1) shoe(c, i)
        c.restore()
    }

    private fun trouser(c: Canvas, i: Int) {
        stroke.shader = null
        stroke.color = OUTLINE; stroke.strokeWidth = 10f + 2 * OW
        c.drawLine(hipJ[i * 2], hipJ[i * 2 + 1], knee[i * 2], knee[i * 2 + 1], stroke)
        c.drawLine(knee[i * 2], knee[i * 2 + 1], ankle[i * 2], ankle[i * 2 + 1] - 1f, stroke)
        stroke.color = if (i == 0) TROUSER_DARK else TROUSER; stroke.strokeWidth = 10f
        c.drawLine(hipJ[i * 2], hipJ[i * 2 + 1], knee[i * 2], knee[i * 2 + 1], stroke)
        c.drawLine(knee[i * 2], knee[i * 2 + 1], ankle[i * 2], ankle[i * 2 + 1] - 1f, stroke)
        // the crease
        stroke.color = TROUSER_DARK; stroke.strokeWidth = 0.9f
        c.drawLine(knee[i * 2], knee[i * 2 + 1] + 2f, ankle[i * 2] + (if (i == 0) -0.5f else 0.5f), ankle[i * 2 + 1] - 2f, stroke)
    }

    /** Brown leather lace-ups with a little shine. */
    private fun shoe(c: Canvas, i: Int) {
        val p = pose
        val s = if (i == 0) -1f else 1f
        val ax = ankle[i * 2]; val ay = ankle[i * 2 + 1]
        c.save(); c.translate(ax, ay + 2f)
        if (ay < ANKLE_Y - p.bodyY - 2f) c.rotate(s * 30f, 0f, -2f)
        tmp.reset(); tmp.moveTo(-5f * s, -3f); tmp.quadTo(-6.5f * s, 4.8f, 0f, 4.8f); tmp.lineTo(8f * s, 4.8f)
        tmp.quadTo(11.5f * s, 4.4f, 10.5f * s, 1f); tmp.quadTo(6f * s, -1.5f, 3.5f * s, -3.4f); tmp.close()
        fill.shader = null; fill.color = SHOE; c.drawPath(tmp, fill)
        outline.strokeWidth = 1.5f; c.drawPath(tmp, outline)
        fill.color = SHOE_DARK; oval.set(if (s < 0) -11.5f else -6.5f, 3.6f, if (s < 0) 6.5f else 11.5f, 5.6f); c.drawRoundRect(oval, 1.5f, 1.5f, fill)
        fill.color = Color.argb(150, 255, 230, 200); c.drawCircle(6.5f * s, 0.8f, 1.2f, fill)
        stroke.shader = null; stroke.color = Color.rgb(0xE8, 0xD8, 0xB8); stroke.strokeWidth = 0.8f
        c.drawLine(1f * s, -1.8f, 3.5f * s, -0.6f, stroke); c.drawLine(0.4f * s, -0.4f, 3f * s, 0.8f, stroke)
        outline.strokeWidth = OW
        c.restore()
    }

    // ------------------------------------------------------------------ torso: lab coat, vest, bow tie

    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        val p = pose
        c.save(); c.concat(rig.hips)
        // the coat skirt, to the knees, open in the middle
        val ky = max(knee[1], knee[3]) + 1f
        val flap = 1.5f * sin(now * 2f) + p.pfJet * 6f
        for (s in floatArrayOf(-1f, 1f)) {
            tmp.reset(); tmp.moveTo(s * 1f, -12f); tmp.lineTo(s * 21f, -12f)
            tmp.quadTo(s * 24f, ky * 0.45f, s * 23.5f - flap, ky)
            tmp.quadTo(s * 12f, ky + 1.8f, s * 2.5f - flap * 0.5f, ky - 0.5f)
            tmp.quadTo(s * 1.5f, ky * 0.4f, s * 1f, -12f); tmp.close()
            fill.shader = null; fill.color = if (s < 0) COAT_SHADE else COAT; c.drawPath(tmp, fill)
            outline.strokeWidth = 1.6f; c.drawPath(tmp, outline)
            // side pocket
            stroke.shader = null; stroke.color = COAT_SHADE; stroke.strokeWidth = 1.2f
            c.drawLine(s * 9f, 2f, s * 18f, 2f, stroke)
        }
        outline.strokeWidth = OW
        // the coat body
        c.save(); c.scale(0.9f, 1f)
        fill.color = COAT; c.drawPath(suit, fill)
        c.save(); c.clipPath(suit)
        fill.color = COAT_SHADE; c.drawRect(-30f, -60f, -16f, 10f, fill)
        // the open front: shirt, mustard vest with buttons, red bow tie
        tmp.reset(); tmp.moveTo(-10f, -58f); tmp.lineTo(10f, -58f); tmp.lineTo(8f, 8f); tmp.lineTo(-8f, 8f); tmp.close()
        fill.color = VEST; c.drawPath(tmp, fill)
        tmp.reset(); tmp.moveTo(-6.5f, -59f); tmp.lineTo(0f, -44f); tmp.lineTo(6.5f, -59f); tmp.close()
        fill.color = SHIRT; c.drawPath(tmp, fill)
        stroke.shader = null; stroke.color = VEST_DARK; stroke.strokeWidth = 1.2f
        c.drawLine(-6.5f, -59f, 0f, -44f, stroke); c.drawLine(6.5f, -59f, 0f, -44f, stroke)
        fill.color = VEST_DARK; for (i in 0..3) c.drawCircle(0f, -38f + i * 8f, 1.3f, fill)
        // vest knit lines
        stroke.color = VEST_DARK; stroke.strokeWidth = 0.6f
        for (x in floatArrayOf(-6f, -3f, 3f, 6f)) c.drawLine(x, -46f, x * 0.9f, 4f, stroke)
        // lapels
        for (s in floatArrayOf(-1f, 1f)) {
            tmp.reset(); tmp.moveTo(s * 7f, -60f); tmp.lineTo(s * 13f, -58f); tmp.lineTo(s * 9f, -42f); tmp.lineTo(s * 13.5f, -38f); tmp.lineTo(s * 8f, -14f); tmp.lineTo(s * 9.5f, -14f)
            tmp.lineTo(s * 9.5f, -24f); tmp.close()
            fill.color = if (s < 0) COAT_SHADE else COAT; c.drawPath(tmp, fill)
            outline.strokeWidth = 1.1f; c.drawPath(tmp, outline)
        }
        // the coat front edges
        stroke.color = OUTLINE; stroke.strokeWidth = 1.2f
        c.drawLine(-9.5f, -24f, -8f, 10f, stroke); c.drawLine(9.5f, -24f, 8f, 10f, stroke)
        // breast pocket with two pens (his right side of the coat is the picture's left)
        stroke.color = COAT_SHADE; stroke.strokeWidth = 1.2f; c.drawLine(-19f, -38f, -12f, -38f, stroke)
        for ((x, col) in arrayOf(-17f to PEN_BLUE, -14.5f to PEN_RED)) {
            fill.color = col; oval.set(x - 1f, -45f, x + 1f, -38f); c.drawRoundRect(oval, 0.8f, 0.8f, fill)
            fill.color = Color.rgb(0xC8, 0xC8, 0xD0); c.drawRect(x + 0.3f, -44.5f, x + 0.9f, -40.5f, fill)
        }
        // soot smudges on the coat after the blast
        if (sooted > 0.05f) {
            fill.color = SOOT; fill.alpha = (140 * sooted).toInt()
            oval.set(10f, -50f, 20f, -42f); c.drawOval(oval, fill); oval.set(-20f, -26f, -12f, -20f); c.drawOval(oval, fill)
            fill.alpha = (90 * sooted).toInt(); oval.set(12f, -20f, 22f, -8f); c.drawOval(oval, fill)
            fill.alpha = 255
        }
        c.restore()
        outline.strokeWidth = OW; c.drawPath(suit, outline)
        c.restore()
        // the bow tie
        if (on("bowtie")) {
            val wob = 0.6f * sin(now * 3f) + 6f * p.pfBoom
            c.save(); c.translate(0f, -57f); c.rotate(wob)
            for (s in floatArrayOf(-1f, 1f)) {
                tmp.reset(); tmp.moveTo(0f, 0f); tmp.quadTo(s * 4f, -4.5f, s * 8.5f, -4f); tmp.quadTo(s * 9.5f, 0f, s * 8.5f, 4f); tmp.quadTo(s * 4f, 4.5f, 0f, 0f); tmp.close()
                fill.color = BOWTIE; c.drawPath(tmp, fill); outline.strokeWidth = 1.2f; c.drawPath(tmp, outline)
                stroke.color = BOWTIE_DARK; stroke.strokeWidth = 0.8f; c.drawLine(s * 2.5f, -1f, s * 6.5f, -2f, stroke); c.drawLine(s * 2.5f, 1f, s * 6.5f, 2f, stroke)
            }
            fill.color = BOWTIE_DARK; oval.set(-2.4f, -2.6f, 2.4f, 2.6f); c.drawRoundRect(oval, 1.2f, 1.2f, fill); c.drawRoundRect(oval, 1.2f, 1.2f, outline)
            outline.strokeWidth = OW
            c.restore()
        }
        c.restore()
    }

    // ------------------------------------------------------------------ arms

    override fun drawArms(c: Canvas, rig: MonkeyRig) {
        for (pass in arrayOf(true, false)) {
            limb(c, rig.armLUpper, rig.upperLen, 10f, COAT_SHADE, pass); limb(c, rig.armLFore, rig.foreLen, 9.4f, COAT_SHADE, pass)
            limb(c, rig.armRUpper, rig.upperLen, 10f, COAT, pass); limb(c, rig.armRFore, rig.foreLen, 9.4f, COAT, pass)
        }
        for (m in arrayOf(rig.armLFore, rig.armRFore)) {   // cuffs
            c.save(); c.concat(m)
            stroke.shader = null; stroke.color = COAT_SHADE; stroke.strokeWidth = 1.4f; c.drawLine(-4.6f, rig.foreLen - 2.5f, 4.6f, rig.foreLen - 2.5f, stroke)
            c.restore()
        }
        wristsNow(rig)
        c.save(); c.concat(rig.hips)
        for (i in 0..1) hand(c, i, false)
        c.restore()
    }

    /** One hand at its wrist (hips space). [front] = drawn again in front of the head, with its finger if pointing. */
    private fun hand(c: Canvas, i: Int, front: Boolean) {
        val x = wrist[i * 2]; val y = wrist[i * 2 + 1]
        fill.shader = null; fill.color = if (sooted > 0.4f && front) mix(SKIN, SOOT_GREY, 0.3f) else SKIN
        oval.set(x - 4.8f, y - 4.2f, x + 4.8f, y + 4.6f); c.drawOval(oval, fill)
        outline.strokeWidth = 1.5f; c.drawOval(oval, outline)
        if (i == 0 && pose.pfPoint > 0.4f) {   // the index finger up
            oval.set(x - 1.8f, y - 12.5f, x + 1.6f, y - 2f); c.drawRoundRect(oval, 1.7f, 1.7f, fill); c.drawRoundRect(oval, 1.7f, 1.7f, outline)
            oval.set(x - 4.8f, y - 4.2f, x + 4.8f, y + 4.6f); c.drawOval(oval, fill)
            stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = 1.5f
            oval.set(x - 4.8f, y - 4.2f, x + 4.8f, y + 4.6f); c.drawArc(oval, 10f, 260f, false, stroke)
        } else {
            stroke.shader = null; stroke.color = SKIN_SHADE; stroke.strokeWidth = 0.8f
            c.drawLine(x - 2.6f, y - 0.4f, x + 2.6f, y - 0.4f, stroke)
        }
        outline.strokeWidth = OW
    }

    // ------------------------------------------------------------------ the flask, the blast, smoke, bubbles

    override fun drawFront(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        c.save(); c.concat(rig.hips)
        val bx = wrist[2]; val by = wrist[3]
        val jit = 1.6f * p.pfShake.coerceIn(0f, 1f)
        val fx = bx + jit * sin(t * 61f); val fy = by + jit * 0.6f * sin(t * 47f + 1f)
        if (p.pfBubbles > 0.01f && !windowed) bubbles(c, p, t, fx, fy)
        if (on("beaker") && p.pfBeaker > 0.5f) {
            flask(c, p, t, fx, fy)
            if (p.pfJet > 0.02f) jetFoam(c, p, t, fx, fy)
        }
        hand(c, 1, true)
        // the left hand's things
        val lx = wrist[0]; val ly = wrist[1]
        if (p.pfDropper > 0.05f) dropper(c, p, t, lx, ly, fx, fy)
        if (p.pfPour > 0.02f) pourFlask(c, p, t, lx, ly, fx, fy)
        hand(c, 0, true)   // v10.114.2 always in front: a hand up by his face or his hair tufts used to vanish behind his head
        if (p.pfWipe > 0.05f) hanky(c, p, t, lx, ly)
        if (p.pfBoom > 0.02f && !windowed) boom(c, p.pfBoom.coerceIn(0f, 1f), t, fx, fy)
        if (p.pfShards > 0.01f && p.pfShards < 0.99f && !windowed) shards(c, p.pfShards, fx, fy)
        if (p.pfFire > 0.02f) flames(c, fx, fy + 8f, p.pfFire.coerceIn(0f, 1f), t, 1f)
        c.restore()
        if (goneLayer) { c.restore(); goneLayer = false; if (p.pfSmoke > 0.02f) smokeCloud(c, rig, p, t, true) }
        if (p.pfSmoke > 0.02f) smokeCloud(c, rig, p, t, false)
        popBody(c)
    }

    /** The Erlenmeyer flask, held by the neck at (x, y): glass, level liquid, bubbles, froth, glow; or its scorched bottom. */
    private fun flask(c: Canvas, p: Pose, t: Float, x: Float, y: Float) {
        val col = hue(p.pfHue)
        val fizz = p.pfFizz.coerceIn(0f, 1f)
        c.save(); c.translate(x, y); c.rotate(p.pfTilt)
        // the glow round it as the reaction builds
        val glow = max(fizz * 0.6f, p.pfShake)
        if (glow > 0.05f) {
            val r = 22f + 16f * glow + 3f * sin(t * 23f) * p.pfShake
            fill.shader = RadialGradient(0f, 12f, r, intArrayOf(Color.argb((170 * glow).toInt(), Color.red(col), Color.green(col), Color.blue(col)), Color.argb(0, Color.red(col), Color.green(col), Color.blue(col))), null, Shader.TileMode.CLAMP)
            c.drawCircle(0f, 12f, r, fill); fill.shader = null
        }
        if (p.pfBroken > 0.5f) { brokenFlask(c, p, t); c.restore(); return }
        tmp.reset(); tmp.moveTo(-3.6f, -8f); tmp.lineTo(-3.6f, 2f); tmp.lineTo(-11.4f, 17.5f); tmp.quadTo(-12.4f, 21.5f, -8f, 21.5f); tmp.lineTo(8f, 21.5f)
        tmp.quadTo(12.4f, 21.5f, 11.4f, 17.5f); tmp.lineTo(3.6f, 2f); tmp.lineTo(3.6f, -8f); tmp.close()
        fill.shader = null; fill.color = GLASS; c.drawPath(tmp, fill)
        // the liquid, kept level whatever the tilt
        c.save(); c.clipPath(tmp)
        val surf = 9.5f - 9f * fizz
        c.rotate(-p.pfTilt, 0f, surf)
        val wave = 1.2f * sin(t * 5f) + 0.06f * p.pfTilt
        tmp2.reset(); tmp2.moveTo(-30f, surf + wave); tmp2.quadTo(0f, surf - wave * 1.5f, 30f, surf - wave); tmp2.lineTo(30f, 50f); tmp2.lineTo(-30f, 50f); tmp2.close()
        fill.color = col; c.drawPath(tmp2, fill)
        fill.color = Color.argb(90, 255, 255, 255); oval.set(-9f, surf - 1.2f - wave * 0.5f, 9f, surf + 1.6f - wave * 0.5f); c.drawOval(oval, fill)
        // bubbles rising
        val n = 4 + (8 * fizz).toInt()
        fill.color = Color.argb(200, 255, 255, 255)
        for (i in 0 until n) {
            val sp = 0.5f + 0.9f * fizz + (i % 3) * 0.15f
            val ph = ((t * sp + i * 0.37f) % 1f)
            val bxx = -7f + ((i * 5.3f) % 14f) + 1.2f * sin(t * 6f + i)
            val byy = 21f - ph * (21f - surf)
            c.drawCircle(bxx, byy, 0.8f + 0.5f * (i % 2) + 0.6f * fizz, fill)
        }
        c.restore()
        // graduation marks and the shine
        stroke.shader = null; stroke.color = Color.argb(150, 0x50, 0x70, 0x90); stroke.strokeWidth = 0.7f
        for (i in 0..2) { val gy = 9f + i * 4f; val gx = -3.6f - (gy - 2f) * 0.5f + 1.5f; c.drawLine(gx, gy, gx + 3f, gy, stroke) }
        stroke.color = Color.argb(200, 255, 255, 255); stroke.strokeWidth = 1.3f
        c.drawLine(-2.2f, -6f, -2.2f, 1.5f, stroke); c.drawLine(-3.4f, 5f, -8.4f, 15f, stroke)
        outline.strokeWidth = 1.5f; c.drawPath(tmp, outline)
        // the rim
        oval.set(-4.8f, -9.4f, 4.8f, -6.8f); fill.color = Color.argb(140, 0xE8, 0xF6, 0xFF); c.drawOval(oval, fill); outline.strokeWidth = 1.2f; c.drawOval(oval, outline)
        // froth over the top and spitting drops when it fizzes hard
        if (fizz > 0.45f) {
            val e = ((fizz - 0.45f) / 0.55f).coerceIn(0f, 1f)
            c.rotate(-p.pfTilt, 0f, -8f)
            for (i in 0 until 5) {
                val ox = -4f + i * 2f + 0.8f * sin(t * 9f + i); val oy = -9.5f - e * (2f + 3f * abs(sin(t * 7f + i * 1.3f)))
                fill.color = mix(Color.WHITE, col, 0.35f); c.drawCircle(ox, oy, 1.8f + 1.4f * e, fill)
            }
            fill.color = col
            for (i in 0 until 4) {
                val ph = ((t * 1.8f + i * 0.27f) % 1f)
                val dx = (if (i % 2 == 0) -1f else 1f) * (4f + 10f * ph); val dy = -12f - 22f * ph + 26f * ph * ph
                fill.alpha = (255 * e * (1f - ph)).toInt(); c.drawCircle(dx, dy, 1.4f, fill)
            }
            fill.alpha = 255
        }
        outline.strokeWidth = OW
        c.restore()
    }

    /** What is left after the blast: the scorched round bottom with a jagged edge, smoking. */
    private fun brokenFlask(c: Canvas, p: Pose, t: Float) {
        tmp.reset(); tmp.moveTo(-8.4f, 9.5f); tmp.lineTo(-11.4f, 17.5f); tmp.quadTo(-12.4f, 21.5f, -8f, 21.5f); tmp.lineTo(8f, 21.5f)
        tmp.quadTo(12.4f, 21.5f, 11.4f, 17.5f); tmp.lineTo(8.4f, 9.5f)
        tmp.lineTo(6f, 12.5f); tmp.lineTo(3.5f, 8.5f); tmp.lineTo(1f, 13f); tmp.lineTo(-2f, 9f); tmp.lineTo(-4.5f, 12f); tmp.lineTo(-6.5f, 8.8f); tmp.close()
        fill.shader = null; fill.color = Color.argb(120, 0x9A, 0xA8, 0xB4); c.drawPath(tmp, fill)
        fill.color = Color.argb(200, 0x30, 0x2A, 0x2C); oval.set(-11f, 15f, 11f, 22f); c.drawRect(oval, fill)
        outline.strokeWidth = 1.4f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        // a wisp of smoke from it
        wisp(c, 0f, 9f, t, 1.4f, 0.8f * sooted)
    }

    /** A grey wavy wisp of smoke rising from (x, y). */
    private fun wisp(c: Canvas, x: Float, y: Float, t: Float, sc: Float, a: Float) {
        if (a < 0.03f) return
        stroke.shader = null; stroke.color = Color.rgb(0x8A, 0x86, 0x8C); stroke.strokeWidth = 2.2f * sc
        for (j in 0..1) {
            val ph = ((t * 0.7f + j * 0.5f) % 1f)
            stroke.alpha = (200 * a * sin(ph * Math.PI.toFloat())).toInt().coerceIn(0, 255)
            val y0 = y - 4f * sc - 14f * sc * ph
            tmp2.reset(); tmp2.moveTo(x, y0)
            tmp2.cubicTo(x + 5f * sc, y0 - 5f * sc, x - 5f * sc, y0 - 9f * sc, x + 1f * sc * sin(t * 3f + j), y0 - 14f * sc)
            c.drawPath(tmp2, stroke)
        }
        stroke.alpha = 255
    }

    /** The glass dropper in the left hand: red rubber bulb, glass tube; a drop falls to the flask with pfDrop. */
    private fun dropper(c: Canvas, p: Pose, t: Float, x: Float, y: Float, fx: Float, fy: Float) {
        val a = p.pfDropper.coerceIn(0f, 1f)
        fill.shader = null
        fill.color = Color.argb((255 * a).toInt(), 0xD8, 0x30, 0x30); oval.set(x - 3.2f, y - 13f, x + 3.2f, y - 3f); c.drawRoundRect(oval, 3f, 3f, fill)
        outline.alpha = (255 * a).toInt(); outline.strokeWidth = 1.2f; c.drawRoundRect(oval, 3f, 3f, outline)
        fill.color = Color.argb((120 * a).toInt(), 0xD8, 0xEE, 0xFF)
        tmp.reset(); tmp.moveTo(x - 1.8f, y - 3f); tmp.lineTo(x + 1.8f, y - 3f); tmp.lineTo(x + 0.7f, y + 13f); tmp.lineTo(x - 0.7f, y + 13f); tmp.close()
        c.drawPath(tmp, fill); c.drawPath(tmp, outline)
        outline.alpha = 255; outline.strokeWidth = OW
        val d = p.pfDrop
        if (d > 0.02f && d < 0.98f) {
            val dx = x + (fx - x) * d; val dy = y + 14f + (fy - 9f - (y + 14f)) * d * d
            fill.color = hue(4f - 0f); fill.color = BOWTIE
            fill.color = HUES[3]
            tmp.reset(); tmp.moveTo(dx, dy - 2.6f); tmp.quadTo(dx + 1.8f, dy + 0.4f, dx, dy + 1.6f); tmp.quadTo(dx - 1.8f, dy + 0.4f, dx, dy - 2.6f); tmp.close()
            c.drawPath(tmp, fill)
        }
    }

    /** The second flask in the left hand, tipped over the first, pouring a stream that changes colour as it lands. */
    private fun pourFlask(c: Canvas, p: Pose, t: Float, x: Float, y: Float, fx: Float, fy: Float) {
        val e = p.pfPour.coerceIn(0f, 1f)
        val col = hue((p.pfHue + 1.5f) % 4f)
        c.save(); c.translate(x, y); c.rotate(120f * e)
        tmp.reset(); tmp.moveTo(-3f, -6f); tmp.lineTo(-3f, 2f); tmp.lineTo(-8.5f, 13f); tmp.quadTo(-9.2f, 16f, -6f, 16f); tmp.lineTo(6f, 16f)
        tmp.quadTo(9.2f, 16f, 8.5f, 13f); tmp.lineTo(3f, 2f); tmp.lineTo(3f, -6f); tmp.close()
        fill.shader = null; fill.color = GLASS; c.drawPath(tmp, fill)
        c.save(); c.clipPath(tmp); c.rotate(-120f * e, 0f, 6f); fill.color = col; c.drawRect(-20f, 6f + 4f * e, 20f, 40f, fill); c.restore()
        outline.strokeWidth = 1.3f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        c.restore()
        if (e > 0.6f) {   // the stream from its mouth (now pointing down-right) into the flask
            pt[0] = 0f; pt[1] = -7f
            val a = Math.toRadians((120f * e).toDouble())
            val mx = x - pt[1] * sin(a).toFloat(); val my = y + pt[1] * cos(a).toFloat()
            stroke.shader = null; stroke.color = col; stroke.strokeWidth = 3f
            tmp2.reset(); tmp2.moveTo(mx, my); tmp2.quadTo(mx + 2f, (my + fy - 8f) / 2f, fx, fy - 8f); c.drawPath(tmp2, stroke)
        }
        // sparkles round the flask while the colours run
        if (p.pfFizz > 0.2f) for (i in 0 until 6) {
            val a = t * 1.3f + i * 1.05f
            val tw = 0.5f + 0.5f * sin(t * 7f + i * 2.1f)
            star(c, fx + cos(a) * 20f, fy + 10f + sin(a) * 16f, (1.5f + 2.5f * tw) * p.pfFizz, (230 * tw * p.pfFizz).toInt(), Color.rgb(0xFF, 0xF4, 0xB0))
        }
    }

    /** A white handkerchief with a blue border, rubbing at his face (it gets sooty). */
    private fun hanky(c: Canvas, p: Pose, t: Float, x: Float, y: Float) {
        val e = p.pfWipe.coerceIn(0f, 1f)
        c.save(); c.translate(x, y - 2f); c.rotate(10f * sin(t * 13f))
        tmp.reset(); tmp.moveTo(-8f, -7f); tmp.quadTo(0f, -9f, 8f, -7f); tmp.quadTo(10f, 0f, 8f, 7f); tmp.quadTo(0f, 9f, -8f, 7f); tmp.quadTo(-10f, 0f, -8f, -7f); tmp.close()
        fill.shader = null; fill.color = Color.WHITE; fill.alpha = (255 * e).toInt(); c.drawPath(tmp, fill)
        fill.color = SOOT; fill.alpha = (120 * e * sooted).toInt(); oval.set(-5f, -4f, 4f, 5f); c.drawOval(oval, fill)
        stroke.shader = null; stroke.color = PEN_BLUE; stroke.alpha = (255 * e).toInt(); stroke.strokeWidth = 1f
        tmp2.reset(); tmp2.moveTo(-6.5f, -5.5f); tmp2.quadTo(0f, -7.3f, 6.5f, -5.5f); tmp2.quadTo(8.2f, 0f, 6.5f, 5.5f); tmp2.quadTo(0f, 7.3f, -6.5f, 5.5f); tmp2.quadTo(-8.2f, 0f, -6.5f, -5.5f)
        c.drawPath(tmp2, stroke)
        outline.alpha = (255 * e).toInt(); outline.strokeWidth = 1.2f; c.drawPath(tmp, outline)
        fill.alpha = 255; stroke.alpha = 255; outline.alpha = 255; outline.strokeWidth = OW
        c.restore()
    }

    /** The comic blast: a jagged yellow-white starburst with an orange rim and speed lines. */
    private fun boom(c: Canvas, e: Float, t: Float, x: Float, y: Float) {
        val cy = y + 4f
        val r = 24f + 46f * e
        for ((k, col) in arrayOf(1f to Color.rgb(0xFF, 0x7A, 0x1E), 0.78f to Color.rgb(0xFF, 0xD2, 0x3A), 0.5f to Color.rgb(0xFF, 0xFA, 0xD8))) {
            tmp.reset()
            for (i in 0 until 24) {
                val a = i * (Math.PI.toFloat() * 2f / 24f) + 0.13f
                val rr = r * k * (if (i % 2 == 0) 1f else 0.6f + 0.08f * sin(i * 3.7f))
                val px = x + cos(a) * rr; val py = cy + sin(a) * rr * 0.86f
                if (i == 0) tmp.moveTo(px, py) else tmp.lineTo(px, py)
            }
            tmp.close()
            fill.shader = null; fill.color = col; fill.alpha = (255 * min(1f, e * 1.6f)).toInt(); c.drawPath(tmp, fill)
        }
        outline.alpha = (255 * min(1f, e * 1.6f)).toInt(); outline.strokeWidth = 1.8f
        tmp.reset()
        for (i in 0 until 24) {
            val a = i * (Math.PI.toFloat() * 2f / 24f) + 0.13f
            val rr = r * (if (i % 2 == 0) 1f else 0.6f + 0.08f * sin(i * 3.7f))
            val px = x + cos(a) * rr; val py = cy + sin(a) * rr * 0.86f
            if (i == 0) tmp.moveTo(px, py) else tmp.lineTo(px, py)
        }
        tmp.close(); c.drawPath(tmp, outline)
        outline.alpha = 255; outline.strokeWidth = OW
        stroke.shader = null; stroke.color = Color.rgb(0xFF, 0xB0, 0x30); stroke.strokeWidth = 2f; stroke.alpha = (220 * e).toInt()
        for (i in 0 until 10) {
            val a = i * 0.628f + 0.3f
            c.drawLine(x + cos(a) * r * 1.05f, cy + sin(a) * r * 0.9f, x + cos(a) * r * 1.35f, cy + sin(a) * r * 1.16f, stroke)
        }
        stroke.alpha = 255
        fill.alpha = 255
    }

    /** Bits of glass flying out of the blast and falling (pfShards = the blast's age). */
    private fun shards(c: Canvas, q: Float, x: Float, y: Float) {
        fill.shader = null
        for (i in 0 until 8) {
            val a = -Math.PI.toFloat() * (0.12f + 0.76f * i / 7f)
            val v = 60f + 22f * ((i * 7) % 5)
            val px = x + cos(a) * v * q; val py = y + sin(a) * v * q + 120f * q * q
            fill.color = Color.argb((220 * (1f - q)).toInt(), 0xD8, 0xF0, 0xFF)
            c.save(); c.translate(px, py); c.rotate(q * 700f + i * 40f)
            tmp.reset(); tmp.moveTo(-2.4f, -1.6f); tmp.lineTo(2.6f, -0.6f); tmp.lineTo(0.2f, 2.4f); tmp.close()
            c.drawPath(tmp, fill)
            outline.alpha = (255 * (1f - q)).toInt(); outline.strokeWidth = 0.9f; c.drawPath(tmp, outline); outline.alpha = 255; outline.strokeWidth = OW
            c.restore()
        }
    }

    /** Cartoon flames standing up from (x, y): three flickering tongues, red outside, orange, a yellow core. */
    private fun flames(c: Canvas, x: Float, y: Float, e: Float, t: Float, sc: Float) {
        val h = 34f * e * sc
        fill.shader = RadialGradient(x, y - h * 0.4f, h * 1.4f, intArrayOf(Color.argb((150 * e).toInt(), 0xFF, 0xA0, 0x30), Color.argb(0, 0xFF, 0x80, 0x20)), null, Shader.TileMode.CLAMP)
        c.drawCircle(x, y - h * 0.4f, h * 1.4f, fill); fill.shader = null
        for ((k, col) in arrayOf(1f to FLAME_RED, 0.72f to FLAME, 0.42f to FLAME_CORE)) {
            for (j in -1..1) {
                if (k < 0.5f && j != 0) continue
                val fl = 1f + 0.18f * sin(t * 17f + j * 2.1f) + 0.1f * sin(t * 29f + j)
                val hh = h * k * fl * (if (j == 0) 1f else 0.7f)
                val w = 7f * sc * k * (if (j == 0) 1.2f else 0.8f)
                val bx = x + j * 6f * sc * k
                val sway = 3f * sc * sin(t * 9f + j * 1.7f)
                tmp.reset(); tmp.moveTo(bx - w, y)
                tmp.cubicTo(bx - w * 1.1f, y - hh * 0.45f, bx + sway - w * 0.3f, y - hh * 0.7f, bx + sway, y - hh)
                tmp.cubicTo(bx + sway + w * 0.3f, y - hh * 0.6f, bx + w * 1.1f, y - hh * 0.4f, bx + w, y)
                tmp.quadTo(bx, y + w * 0.5f, bx - w, y); tmp.close()
                fill.color = col; c.drawPath(tmp, fill)
                if (k == 1f) { outline.strokeWidth = 1.4f; outline.color = Color.rgb(0xA0, 0x2A, 0x10); c.drawPath(tmp, outline); outline.color = OUTLINE; outline.strokeWidth = OW }
            }
        }
    }

    /**
     * The coloured smoke cloud (hips space). [behind] = the puffs behind his body. It billows out of the flask, swallows
     * him, hangs, then drifts up and thins away (pfSmokeK = its age).
     */
    private fun smokeCloud(c: Canvas, rig: MonkeyRig, p: Pose, t: Float, behind: Boolean) {
        val q = p.pfSmokeK.coerceIn(0f, 1f)
        val a = p.pfSmoke.coerceIn(0f, 1f)
        val grow = sm(0f, 0.16f, q)
        val rise = 100f * sm(0.45f, 1f, q)
        val thin = 1f - 0.8f * sm(0.5f, 1f, q)
        c.save(); c.concat(rig.hips)
        val ox = wrist[2]; val oy = wrist[3] + 8f
        val gx = ox + (2f - ox) * grow; val gy = oy + (-88f - oy) * grow
        val n = 30
        // three passes: a darker rim, the colour, a light bloom on top (a cartoon cloud)
        for (pass in 0..2) {
            for (i in 0 until n) {
                if ((i % 3 == 0) != behind) continue
                val ang = i * 2.399f
                val dist = (6f + 60f * ((i * 0.618f) % 1f)) * grow
                val cx = gx + cos(ang) * dist * 1.2f + 4f * sin(t * 0.8f + i)
                val cy = gy + sin(ang) * dist * 1.1f - rise * (0.55f + 0.45f * ((i * 0.37f) % 1f)) + 3f * sin(t * 1.1f + i * 1.3f)
                val r = (13f + 15f * ((i * 0.41f) % 1f)) * (0.3f + 0.7f * grow) * (1f + 0.4f * sm(0.45f, 1f, q))
                // colour by sector round the centre, so the cloud has zones of pink, purple, green, yellow, blue
                var sector = (kotlin.math.atan2(cy - gy, cx - gx) / (Math.PI.toFloat() * 2f) + 1.08f) % 1f
                val col = SMOKE[(sector * SMOKE.size).toInt().coerceIn(0, SMOKE.size - 1)]
                val al = (240 * a * thin).toInt().coerceIn(0, 255)
                fill.shader = null
                when (pass) {
                    0 -> { fill.color = mix(col, OUTLINE, 0.28f); fill.alpha = al; c.drawCircle(cx + 0.8f, cy + 1.4f, r + 1.6f, fill) }
                    1 -> { fill.color = col; fill.alpha = al; c.drawCircle(cx, cy, r, fill) }
                    else -> { fill.color = mix(col, Color.WHITE, 0.4f); fill.alpha = (al * 0.8f).toInt(); c.drawCircle(cx - r * 0.22f, cy - r * 0.26f, r * 0.55f, fill) }
                }
                if (sector > 2f) sector = 0f
            }
        }
        fill.alpha = 255
        c.restore()
    }
    private fun sm(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }

    /** Big shiny bubbles blown out of the flask, floating up and away (pfBubbles = the brew's progress). */
    private fun bubbles(c: Canvas, p: Pose, t: Float, x: Float, y: Float) {
        val k = p.pfBubbles
        val n = 22
        for (i in 0 until n) {
            val born = 0.06f + 0.66f * i / n
            val age = ((k - born) / 0.32f)
            if (age <= 0f || age >= 1.08f) continue
            val side = if (i % 2 == 0) 1f else -1f
            val drift = side * (40f + 150f * ((i * 0.53f) % 1f))
            val bx = x + drift * sm(0f, 1f, age) + 10f * sin(t * 1.7f + i)
            val by = y - 10f - (60f + 520f * ((i * 0.29f) % 1f + 0.4f)) * age
            val r = (4f + (13f + 17f * ((i * 0.71f) % 1f)) * sm(0f, 0.25f, age))
            if (age >= 1f) {   // pop!
                stroke.shader = null; stroke.color = Color.argb(200, 255, 255, 255); stroke.strokeWidth = 1.4f
                for (j in 0 until 6) { val a = j * 1.047f; c.drawLine(bx + cos(a) * r * 0.8f, by + sin(a) * r * 0.8f, bx + cos(a) * r * 1.3f, by + sin(a) * r * 1.3f, stroke) }
                continue
            }
            val col = HUES[i % HUES.size]
            fill.shader = RadialGradient(bx - r * 0.3f, by - r * 0.3f, r * 1.2f, intArrayOf(Color.argb(30, 255, 255, 255), Color.argb(50, Color.red(col), Color.green(col), Color.blue(col)), Color.argb(120, Color.red(col), Color.green(col), Color.blue(col))), floatArrayOf(0f, 0.7f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(bx, by, r, fill); fill.shader = null
            stroke.shader = null; stroke.color = mix(col, Color.WHITE, 0.3f); stroke.strokeWidth = 1.1f; stroke.alpha = 210; c.drawCircle(bx, by, r, stroke)
            stroke.color = Color.WHITE; stroke.strokeWidth = 1.4f; stroke.alpha = 230
            oval.set(bx - r * 0.7f, by - r * 0.7f, bx + r * 0.7f, by + r * 0.7f); c.drawArc(oval, 200f, 60f, false, stroke)
            stroke.alpha = 255
        }
    }

    /** The fizz jet: foam blasting out of the tilted flask's mouth behind him, with bubbles. */
    private fun jetFoam(c: Canvas, p: Pose, t: Float, x: Float, y: Float) {
        val e = p.pfJet.coerceIn(0f, 1f)
        val a = Math.toRadians(p.pfTilt.toDouble())
        val dx = sin(a).toFloat(); val dy = -cos(a).toFloat()   // the way the flask's mouth points
        val mx = x + 9f * dx; val my = y + 9f * dy
        val col = hue(p.pfHue)
        for (i in 0 until 18) {
            val ph = ((t * 3.4f + i / 18f) % 1f)
            val d = 4f + 90f * ph
            val spread = (6f + 16f * ph) * sin(i * 2.3f + t * 3f)
            val px = mx + dx * d - dy * spread; val py = my + dy * d + dx * spread + 10f * ph * ph
            fill.shader = null; fill.color = mix(Color.WHITE, col, 0.25f + 0.35f * (i % 3) / 2f); fill.alpha = (245 * e * (1f - ph * ph)).toInt()
            c.drawCircle(px, py, (2.6f + 7f * ph) * e, fill)
        }
        // a white burst right at the mouth
        fill.color = Color.WHITE; fill.alpha = (230 * e).toInt(); c.drawCircle(mx + dx * 3f, my + dy * 3f, 4.2f * e, fill)
        fill.alpha = 255
    }

    private fun star(c: Canvas, x: Float, y: Float, a: Float, alpha: Int, col: Int) {
        fill.shader = null; fill.color = col; fill.alpha = alpha.coerceIn(0, 255)
        tmp.reset(); tmp.moveTo(x, y - a); tmp.lineTo(x + a * 0.3f, y - a * 0.3f); tmp.lineTo(x + a, y); tmp.lineTo(x + a * 0.3f, y + a * 0.3f)
        tmp.lineTo(x, y + a); tmp.lineTo(x - a * 0.3f, y + a * 0.3f); tmp.lineTo(x - a, y); tmp.lineTo(x - a * 0.3f, y - a * 0.3f); tmp.close()
        c.drawPath(tmp, fill); fill.alpha = 255
    }

    // ------------------------------------------------------------------ head

    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) {
        // neck
        fill.shader = null; fill.color = SKIN_SHADE
        oval.set(-6f, -14f, 6f, 0f); c.drawRoundRect(oval, 4f, 4f, fill)
        // the fluffy tufts behind the ears (and frazzled spikes after a blast)
        tufts(c, p, t, true)
        for (s in intArrayOf(-1, 1)) {
            fill.color = SKIN; oval.set(s * 26.5f - 4.5f, -44f, s * 26.5f + 4.5f, -31f); c.drawOval(oval, fill)
            outline.strokeWidth = 1.4f; c.drawOval(oval, outline); outline.strokeWidth = OW
            fill.color = SKIN_SHADE; oval.set(s * 26.5f - 2f, -41f, s * 26.5f + 2f, -34f); c.drawOval(oval, fill)
        }
        fill.shader = faceShader; c.drawPath(faceOval, fill); fill.shader = null
        // the shine on his bald dome, two forehead wrinkles
        fill.color = Color.argb(150, 255, 255, 255); oval.set(-14f, -66f, -2f, -58f); c.drawOval(oval, fill)
        fill.color = Color.argb(200, 255, 255, 255); c.drawCircle(-11f, -61.5f, 1.4f, fill)
        stroke.shader = null; stroke.color = SKIN_SHADE; stroke.strokeWidth = 1f
        for (i in 0..1) { tmp.reset(); tmp.moveTo(-8f, -51f - i * 3.4f); tmp.quadTo(0f, -53.5f - i * 3.4f, 8f, -51f - i * 3.4f); c.drawPath(tmp, stroke) }
        // soot: the face goes cartoon black, with clean rings where the glasses were
        val so = sooted
        if (so > 0.02f) {
            c.save(); c.clipPath(faceOval)
            fill.shader = sootShader; fill.alpha = (232 * so).toInt(); c.drawRect(-30f, -72f, 30f, -6f, fill); fill.shader = null
            if (on("glasses")) {
                fill.color = SKIN; fill.alpha = (255 * so).toInt()
                for (s in floatArrayOf(-1f, 1f)) c.drawCircle(s * 10.5f + p.lookX * 0.3f, -34f, 8.4f, fill)
            }
            // a few lighter smudge streaks and a singed shine on the dome
            fill.color = Color.rgb(0x6A, 0x62, 0x66); fill.alpha = (110 * so).toInt()
            oval.set(-16f, -66f, -4f, -59f); c.drawOval(oval, fill)
            stroke.color = Color.rgb(0x70, 0x68, 0x6A); stroke.strokeWidth = 1.2f; stroke.alpha = (120 * so).toInt()
            c.drawLine(14f, -50f, 21f, -44f, stroke); c.drawLine(-21f, -24f, -15f, -18f, stroke)
            stroke.alpha = 255; fill.alpha = 255
            c.restore()
        }
        outline.strokeWidth = 2f; c.drawPath(faceOval, outline); outline.strokeWidth = OW
        tufts(c, p, t, false)
    }

    /**
     * His white hair: soft cloud tufts over the ears and round the back ([back] = the part behind the face), which go
     * charcoal and stand up in jagged spikes with pfFrazzle (a few singed strands even stick up off the bald top).
     */
    private fun tufts(c: Canvas, p: Pose, t: Float, back: Boolean) {
        val fz = p.pfFrazzle.coerceIn(0f, 1f)
        val col = hairCol; val shade = hairShadeCol
        for (s in floatArrayOf(-1f, 1f)) {
            if (back) {
                // the puffs: a cloud of overlapping circles from above the ear down behind the jaw
                val puffs = arrayOf(floatArrayOf(25f, -56f, 7.5f), floatArrayOf(30f, -48f, 8f), floatArrayOf(31f, -38f, 7.5f), floatArrayOf(28f, -29f, 6.5f), floatArrayOf(20f, -61f, 6f))
                for (pf in puffs) {
                    val x = s * (pf[0] + 2f * fz); val y = pf[1]; val r = pf[2] * (1f - 0.4f * fz)
                    fill.shader = null; fill.color = shade; c.drawCircle(x + s * 1f, y + 1f, r, fill)
                }
                for (pf in puffs) {
                    val x = s * (pf[0] + 2f * fz); val y = pf[1]; val r = pf[2] * (1f - 0.4f * fz)
                    fill.color = col; c.drawCircle(x, y, r - 1f, fill)
                }
                outline.strokeWidth = 1.4f
                tmp.reset()
                for ((i, pf) in puffs.withIndex()) {
                    val x = s * (pf[0] + 2f * fz); val r = pf[2] * (1f - 0.4f * fz)
                    oval.set(x - r, pf[1] - r, x + r, pf[1] + r)
                    c.drawArc(oval, if (s > 0) -100f else 100f, if (s > 0) 200f else -200f, false, outline)
                    if (i > 99) Unit
                }
                outline.strokeWidth = OW
                // frazzled: jagged spikes shooting out of the tufts
                if (fz > 0.02f) {
                    tmp.reset(); tmp.moveTo(s * 20f, -62f)
                    val pts = arrayOf(floatArrayOf(24f, -76f), floatArrayOf(29f, -64f), floatArrayOf(39f, -70f), floatArrayOf(35f, -56f), floatArrayOf(46f, -54f), floatArrayOf(37f, -45f),
                        floatArrayOf(47f, -36f), floatArrayOf(35f, -34f), floatArrayOf(40f, -22f), floatArrayOf(28f, -27f))
                    for ((j, q) in pts.withIndex()) {
                        val out = if (j % 2 == 0) fz else 0.7f + 0.3f * fz
                        val bxx = 27f; val byy = -46f
                        val wig = if (j % 2 == 0) 1.2f * sin(t * 7f + j + s) else 0f
                        tmp.lineTo(s * (bxx + (q[0] - bxx) * out) + wig, byy + (q[1] - byy) * out + wig)
                    }
                    tmp.lineTo(s * 22f, -26f); tmp.close()
                    fill.color = col; c.drawPath(tmp, fill); outline.strokeWidth = 1.4f; c.drawPath(tmp, outline); outline.strokeWidth = OW
                }
            } else {
                // the front wisps over the temples
                tmp.reset(); tmp.moveTo(s * 20f, -60f); tmp.quadTo(s * 27f, -60f, s * 27.5f, -50f); tmp.quadTo(s * 25f, -52f, s * 23f, -50f); tmp.quadTo(s * 22f, -56f, s * 20f, -60f); tmp.close()
                fill.shader = null; fill.color = col; c.drawPath(tmp, fill); outline.strokeWidth = 1.2f; c.drawPath(tmp, outline); outline.strokeWidth = OW
            }
        }
        // singed strands standing up on the bald top
        if (!back && fz > 0.05f) {
            stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = 1.4f
            for (j in 0..2) {
                val bx = -6f + j * 6f; val h = (8f + 4f * (j % 2)) * fz
                tmp2.reset(); tmp2.moveTo(bx, -69f)
                tmp2.lineTo(bx + 2f, -69f - h * 0.35f); tmp2.lineTo(bx - 1.5f, -69f - h * 0.65f); tmp2.lineTo(bx + 1f + 0.8f * sin(t * 8f + j), -69f - h)
                c.drawPath(tmp2, stroke)
            }
        }
    }

    override fun drawCheeks(c: Canvas, p: Pose) {
        val a = ((40 + 120 * p.blush.coerceIn(0f, 1f)) * (1f - sooted)).toInt()
        if (a < 4) return
        fill.shader = null; fill.color = Color.rgb(0xE8, 0x7A, 0x6A); fill.alpha = a
        oval.set(-24f, -27f, -14f, -21f); c.drawOval(oval, fill); oval.set(14f, -27f, 24f, -21f); c.drawOval(oval, fill)
        fill.alpha = 255
    }

    /** Big bushy white brows (grey and standing up after a blast). */
    override fun drawBrows(c: Canvas, p: Pose) {
        val fz = p.pfFrazzle.coerceIn(0f, 1f)
        for (s in intArrayOf(-1, 1)) {
            c.save(); c.translate(s * 10.5f + p.lookX * 0.5f, -46.5f + p.browY * 0.7f - 2f * fz); c.rotate(-s * (p.browAngle * 0.8f + 4f - 10f * fz))
            // a fluffy brow: three soft bumps on top (wilder when frazzled)
            val up = 1.6f * fz
            tmp.reset(); tmp.moveTo(-8f * s, 2.4f)
            tmp.quadTo(-9f * s, -2.4f - up, -4.5f * s, -2.8f - up)
            tmp.quadTo(-2.5f * s, -6f - up, 1f * s, -4f - up)
            tmp.quadTo(4.5f * s, -6.4f - up * 1.6f, 7f * s, -3f - up)
            tmp.quadTo(9.6f * s, -1f, 8f * s, 1f)
            tmp.quadTo(1f * s, -0.4f, -8f * s, 2.4f); tmp.close()
            fill.shader = null; fill.color = hairCol; c.drawPath(tmp, fill)
            outline.strokeWidth = 1.2f; c.drawPath(tmp, outline); outline.strokeWidth = OW
            c.restore()
        }
    }

    /** Small, kind old eyes behind round gold glasses; a squint at the flask; big white eyes in a sooty face. */
    override fun drawEyes(c: Canvas, p: Pose) {
        val so = sooted
        for (s in intArrayOf(-1, 1)) {
            val ex = s * 10.5f + p.lookX * 0.7f
            val ey = -34f + p.lookY * 0.6f
            val squint = if (s < 0) p.pfSquint.coerceIn(0f, 1f) else 0f
            if (p.eyesHappy > 0.5f || (s < 0 && p.wink > 0.5f) || squint > 0.6f) {
                stroke.shader = null; stroke.color = if (so > 0.5f) Color.WHITE else OUTLINE; stroke.strokeWidth = 2.2f
                tmp.reset()
                if (squint > 0.6f) { tmp.moveTo(ex - 4.5f, ey); tmp.quadTo(ex, ey + 1.6f, ex + 4.5f, ey - 0.6f) }
                else { tmp.moveTo(ex - 4.5f, ey + 1.5f); tmp.quadTo(ex, ey - 4f, ex + 4.5f, ey + 1.5f) }
                c.drawPath(tmp, stroke)
                continue
            }
            val big = 1f + 0.35f * so
            val ry = 4.6f * p.eyeOpen * big * (1f - 0.5f * squint)
            if (ry < 1.2f) {
                stroke.shader = null; stroke.color = if (so > 0.5f) Color.WHITE else OUTLINE; stroke.strokeWidth = 2f
                tmp.reset(); tmp.moveTo(ex - 4.5f, ey); tmp.quadTo(ex, ey + 2f, ex + 4.5f, ey); c.drawPath(tmp, stroke)
                continue
            }
            val rx = 4.3f * big
            fill.shader = null; fill.color = Color.WHITE
            oval.set(ex - rx, ey - ry, ex + rx, ey + ry); c.drawOval(oval, fill)
            val ir = if (so > 0.5f) rx * 0.36f else rx * 0.74f
            fill.color = Color.rgb(0x5A, 0x38, 0x1E)
            oval.set(ex - ir + p.lookX * 0.15f, ey - min(ry, ir * 1.1f), ex + ir + p.lookX * 0.15f, ey + min(ry, ir * 1.1f)); c.drawOval(oval, fill)
            fill.color = Color.rgb(0x16, 0x0C, 0x06); c.drawCircle(ex + p.lookX * 0.15f, ey + 0.3f, ir * 0.5f, fill)
            fill.color = Color.WHITE; c.drawCircle(ex + 1.3f, ey - ry * 0.35f, 1.4f, fill)
            stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = 1.8f
            oval.set(ex - rx - 0.3f, ey - ry - 0.3f, ex + rx + 0.3f, ey + ry + 0.3f); c.drawArc(oval, 200f, 140f, false, stroke)
            // a kind crinkle at the outer corner
            stroke.color = if (so > 0.5f) SOOT_GREY else SKIN_SHADE; stroke.strokeWidth = 0.9f
            c.drawLine(ex + s * (rx + 2.5f), ey + 0.5f, ex + s * (rx + 5f), ey + 2.2f, stroke)
        }
        if (on("glasses")) glasses(c, p)
    }

    /** Round gold wire glasses (askew by pfSpecs), a faint lens shine, a sooty film and one cracked lens after a blast. */
    private fun glasses(c: Canvas, p: Pose) {
        c.save(); c.rotate(p.pfSpecs, 0f, -32f)
        val ox = p.lookX * 0.3f
        for (s in floatArrayOf(-1f, 1f)) {
            val x = s * 10.5f + ox; val y = -34f
            fill.shader = null; fill.color = GLASS; c.drawCircle(x, y, 8f, fill)
            if (p.pfLensDirt > 0.02f) { fill.color = SOOT; fill.alpha = (175 * p.pfLensDirt).toInt(); c.drawCircle(x, y, 8f, fill); fill.alpha = 255 }
            stroke.shader = null; stroke.color = Color.argb(170, 255, 255, 255); stroke.strokeWidth = 1.2f
            oval.set(x - 6f, y - 6f, x + 6f, y + 6f); c.drawArc(oval, 205f, 50f, false, stroke)
            stroke.color = GOLD; stroke.strokeWidth = 1.6f; c.drawCircle(x, y, 8f, stroke)
            stroke.color = Color.rgb(0x8A, 0x66, 0x1C); stroke.strokeWidth = 0.6f; c.drawCircle(x, y, 8.8f, stroke)
        }
        stroke.color = GOLD; stroke.strokeWidth = 1.6f
        tmp.reset(); tmp.moveTo(-2.5f + ox, -35f); tmp.quadTo(ox, -37.5f, 2.5f + ox, -35f); c.drawPath(tmp, stroke)
        c.drawLine(-18.5f + ox, -35f, -26f, -38f, stroke); c.drawLine(18.5f + ox, -35f, 26f, -38f, stroke)
        if (sooted > 0.5f) {   // the crack in the right lens
            stroke.color = Color.argb(230, 255, 255, 255); stroke.strokeWidth = 0.8f
            val x = 10.5f + ox
            tmp.reset(); tmp.moveTo(x - 5f, -40f); tmp.lineTo(x - 1f, -35.5f); tmp.lineTo(x - 2.5f, -32f); tmp.lineTo(x + 2f, -28f)
            tmp.moveTo(x - 1f, -35.5f); tmp.lineTo(x + 4f, -37f); c.drawPath(tmp, stroke)
        }
        c.restore()
    }

    /** A round rosy nose. */
    override fun drawNose(c: Canvas, p: Pose) {
        val nx = p.lookX * 0.5f
        fill.shader = null; fill.color = mix(Color.rgb(0xE6, 0x96, 0x78), SOOT_GREY, sooted)
        oval.set(nx - 4.2f, -29.5f, nx + 4.2f, -22.5f); c.drawOval(oval, fill)
        outline.strokeWidth = 1.3f; c.drawOval(oval, outline); outline.strokeWidth = OW
        fill.color = Color.argb((150 * (1f - sooted)).toInt(), 255, 255, 255); c.drawCircle(nx - 1.4f, -27.5f, 1.1f, fill)
    }

    /** His mouth, under a big white walrus moustache; an "O" in a shock or a cough (with a puff of smoke). */
    override fun drawMouth(c: Canvas, p: Pose) {
        val mx = p.lookX * 0.5f; val my = -13.5f
        val smile = p.mouthSmile.coerceIn(-1f, 1f)
        if (p.mouthOpen > 0.15f) {
            val hh = 1.6f + 6.5f * p.mouthOpen.coerceAtMost(1.2f); val w = 4.2f + 1.2f * max(0f, smile) - 1.2f * max(0f, -smile)
            tmp.reset(); tmp.moveTo(mx - w, my - smile * 0.8f); tmp.quadTo(mx, my - 1.5f, mx + w, my - smile * 0.8f)
            tmp.cubicTo(mx + w * 0.9f, my + hh, mx - w * 0.9f, my + hh, mx - w, my - smile * 0.8f); tmp.close()
            fill.shader = null; fill.color = Color.rgb(0x7E, 0x22, 0x26); c.drawPath(tmp, fill)
            fill.color = Color.rgb(0xE0, 0x6A, 0x70); oval.set(mx - w * 0.5f, my + hh * 0.45f, mx + w * 0.5f, my + hh * 0.85f); c.drawOval(oval, fill)
            outline.strokeWidth = 1.4f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        } else {
            stroke.shader = null; stroke.color = Color.rgb(0x6A, 0x30, 0x24); stroke.strokeWidth = 1.7f
            tmp.reset(); tmp.moveTo(mx - 4f, my - 0.5f - 1.4f * smile); tmp.quadTo(mx, my + 2.6f * smile, mx + 4f, my - 0.5f - 1.4f * smile); c.drawPath(tmp, stroke)
        }
        moustache(c, p, mx)
        if (p.pfCough > 0.02f) cough(c, p.pfCough.coerceIn(0f, 1f), mx, my)
    }

    private fun moustache(c: Canvas, p: Pose, mx: Float) {
        val y = -19f
        val wig = 0.5f * sin(now * 2f) + 0.8f * p.mouthOpen
        val fz = p.pfFrazzle.coerceIn(0f, 1f)
        for (s in floatArrayOf(-1f, 1f)) {
            // a big soft walrus moustache: rounded scallops along the bottom, droopy ends
            tmp.reset(); tmp.moveTo(mx, y - 3.6f)
            tmp.cubicTo(mx + s * 6f, y - 6.2f, mx + s * 13f, y - 5f, mx + s * 15.5f, y + 0.5f)
            tmp.quadTo(mx + s * (17.5f + 2f * fz), y + 5f + wig, mx + s * 14.5f, y + 7f + wig)
            tmp.quadTo(mx + s * 12.5f, y + 4.6f + wig, mx + s * 10.5f, y + 6.6f + wig)
            tmp.quadTo(mx + s * 8f, y + 4.2f + wig, mx + s * 5.6f, y + 6f + wig)
            tmp.quadTo(mx + s * 3.6f, y + 3.4f + wig * 0.5f, mx + s * 1.2f, y + 4f + wig * 0.4f)
            tmp.quadTo(mx + s * 0.4f, y + 2.4f, mx, y + 2.6f)
            tmp.close()
            fill.shader = null; fill.color = hairCol; c.drawPath(tmp, fill)
            outline.strokeWidth = 1.3f; c.drawPath(tmp, outline)
            stroke.shader = null; stroke.color = hairShadeCol; stroke.strokeWidth = 0.9f
            c.drawLine(mx + s * 3.5f, y - 1.8f, mx + s * 5.5f, y + 3f, stroke); c.drawLine(mx + s * 8.5f, y - 2.2f, mx + s * 10.5f, y + 3.4f, stroke)
        }
        outline.strokeWidth = OW
    }

    /** A puff of dark smoke coughed out to one side. */
    private fun cough(c: Canvas, e: Float, mx: Float, my: Float) {
        for (i in 0..2) {
            val x = mx - 9f - 7f * i * e; val y = my - 2f - 5f * i * e
            fill.shader = null; fill.color = Color.rgb(0x5A, 0x56, 0x5C); fill.alpha = (210 * e * (1f - 0.25f * i)).toInt()
            c.drawCircle(x, y, (2.6f + 2.2f * i) * e, fill)
        }
        fill.alpha = 255
    }

    override fun drawHeadExtras(c: Canvas, p: Pose, t: Float) {
        // flames on his hair
        val hf = p.pfHairFire.coerceIn(0f, 1f)
        if (hf > 0.02f) {
            flames(c, -30f, -56f, hf, t, 0.42f); flames(c, 31f, -58f, hf, t + 0.4f, 0.5f); flames(c, 2f, -70f, hf, t + 0.9f, 0.36f)
        }
        // smoke wisps rising off his frazzled head
        if (sooted > 0.2f && hf < 0.3f) { wisp(c, -26f, -64f, t, 1.2f, sooted * 0.9f); wisp(c, 22f, -66f, t + 0.45f, 1.1f, sooted * 0.8f); wisp(c, 0f, -72f, t + 0.2f, 1f, sooted * 0.6f) }
        if (p.pfBulb > 0.02f) bulb(c, p.pfBulb.coerceIn(0f, 1f), t)
    }

    /** The "Eureka!" light bulb over his head, glowing with rays. */
    private fun bulb(c: Canvas, e: Float, t: Float) {
        val x = -4f; val y = -92f
        c.save(); c.translate(x, y); val pop = 0.6f + 0.4f * e + 0.12f * sin(e * Math.PI.toFloat()); c.scale(pop, pop)
        fill.shader = RadialGradient(0f, 0f, 30f, intArrayOf(Color.argb((200 * e).toInt(), 0xFF, 0xF2, 0x80), Color.argb(0, 0xFF, 0xE0, 0x40)), null, Shader.TileMode.CLAMP)
        c.drawCircle(0f, 0f, 30f, fill); fill.shader = null
        stroke.shader = null; stroke.color = Color.rgb(0xFF, 0xC8, 0x2A); stroke.strokeWidth = 2.2f; stroke.alpha = (255 * e).toInt()
        for (i in 0 until 8) { val a = -Math.PI.toFloat() * (0.05f + 0.9f * i / 7f); val r0 = 15f; val r1 = 21f + 2f * sin(t * 8f + i); c.drawLine(cos(a) * r0, sin(a) * r0, cos(a) * r1, sin(a) * r1, stroke) }
        stroke.alpha = 255
        fill.color = Color.rgb(0xFF, 0xF2, 0x8A); fill.alpha = (255 * e).toInt()
        tmp.reset(); tmp.moveTo(-4f, 9f); tmp.cubicTo(-5f, 4f, -11f, 1f, -11f, -5f); tmp.cubicTo(-11f, -12f, -6f, -15f, 0f, -15f)
        tmp.cubicTo(6f, -15f, 11f, -12f, 11f, -5f); tmp.cubicTo(11f, 1f, 5f, 4f, 4f, 9f); tmp.close()
        c.drawPath(tmp, fill); outline.alpha = (255 * e).toInt(); outline.strokeWidth = 1.5f; c.drawPath(tmp, outline)
        fill.color = Color.WHITE; fill.alpha = (200 * e).toInt(); oval.set(-7f, -11f, -3f, -5f); c.drawOval(oval, fill)
        stroke.color = Color.rgb(0xE0, 0x9A, 0x20); stroke.strokeWidth = 1f; stroke.alpha = (255 * e).toInt()
        tmp2.reset(); tmp2.moveTo(-2.5f, 8f); tmp2.lineTo(-2.5f, 0f); tmp2.lineTo(0f, -3f); tmp2.lineTo(2.5f, 0f); tmp2.lineTo(2.5f, 8f); c.drawPath(tmp2, stroke)
        fill.color = Color.rgb(0x9A, 0xA0, 0xAC); oval.set(-4.5f, 8.5f, 4.5f, 14f); c.drawRoundRect(oval, 1.5f, 1.5f, fill); c.drawRoundRect(oval, 1.5f, 1.5f, outline)
        fill.alpha = 255; stroke.alpha = 255; outline.alpha = 255; outline.strokeWidth = OW
        c.restore()
    }
}

/** The edge-hide peek: his bald head on its side, the white tufts and the round glasses. */
object ProfessorPeek : PeekFace("professor") {
    override fun drawFace(c: Canvas, wear: Wear?, s: State) {
        val tw = s.tw; val cy = s.cy
        val bob = if (s.peeking) sin(s.t * 6f) * 0.08f * tw else 0f
        fill(ProfessorRenderer.HAIR); c.drawCircle(-0.1f * tw, cy - 0.42f * tw + bob, 0.16f * tw, paint); c.drawCircle(-0.1f * tw, cy + 0.42f * tw + bob, 0.16f * tw, paint)
        fill(ProfessorRenderer.SKIN); r.set(-0.44f * tw, cy - 0.44f * tw + bob, 0.42f * tw, cy + 0.44f * tw + bob); c.drawOval(r, paint)
        fill(ProfessorRenderer.HAIR); r.set(0.22f * tw, cy - 0.3f * tw + bob, 0.32f * tw, cy + 0.3f * tw + bob); c.drawOval(r, paint)   // the moustache
        for (i in 0..1) {
            val y = eyeY(s, i) + bob
            fill(ProfessorRenderer.GOLD); c.drawCircle(0.06f * tw + s.look * 0.5f, y, 0.13f * tw, paint)
            fill(Color.rgb(0xF0, 0xF6, 0xFF)); c.drawCircle(0.06f * tw + s.look * 0.5f, y, 0.105f * tw, paint)
            fill(Color.rgb(0x2A, 0x18, 0x10)); c.drawCircle(0.06f * tw + s.look * 0.5f, y, if (s.blink) 0.02f * tw else 0.06f * tw, paint)
        }
    }
}
