package com.combo.monkeycompanion.rig

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.combo.monkeycompanion.character.KaavalVeeran
import com.combo.monkeycompanion.character.Wear
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Kaaval Veeran (id "kaaval"): an ORIGINAL chibi village night watchman. Warm brown skin, a round friendly face with
 * big boyish eyes, thick brows and a huge black handlebar moustache with curled tips. A cream watchman's turban with an
 * indigo stripe and a loose tail at the back. A navy watch coat with brass buttons, a stand-up collar and a brown belt,
 * a leather cross strap carrying his brass whistle, a cream half-veshti (knee length) with a green and gold border, bare
 * shins and leather sandals. His brass hurricane lantern (wire handle, cap, glass globe, warm flame) hangs from one hand.
 *
 * Vellai, his little white horse (side view, facing +x in hips space), is drawn under him when Pose.kvRide > 0.5:
 * flowing silver mane and tail, a blue saddle cloth with gold fringe and little bells, a red bridle with a gold rosette,
 * big friendly eyes. Her legs gallop from Pose.kvGallop / kvGait and reach the ground, she rears up with kvRear (the whole
 * drawing turns about her hind hooves). kvGlow = the lantern flares, kvShield = the golden guard dome, kvTwirl = the
 * moustache tips curl up, kvWhistle = whistle in his mouth with sound rings. All motion is a pure function of time.
 */
class KaavalRenderer : V1014BodyRenderer() {
    companion object {
        val SKIN = Color.rgb(0xB0, 0x74, 0x4A)
        val SKIN_SHADE = Color.rgb(0x84, 0x50, 0x30)
        val SKIN_LIGHT = Color.rgb(0xD0, 0x98, 0x6C)
        val HAIR = Color.rgb(0x14, 0x10, 0x10)
        val HAIR_SHINE = Color.rgb(0x4C, 0x40, 0x40)
        val TURBAN = Color.rgb(0xF4, 0xEC, 0xDA)
        val TURBAN_SHADE = Color.rgb(0xD6, 0xC8, 0xAA)
        val INDIGO = Color.rgb(0x3A, 0x48, 0x9A)
        val NAVY = Color.rgb(0x24, 0x34, 0x5E)
        val NAVY_DARK = Color.rgb(0x17, 0x22, 0x40)
        val NAVY_LIGHT = Color.rgb(0x3C, 0x52, 0x88)
        val CREAM = Color.rgb(0xFA, 0xF4, 0xE4)
        val CREAM_SHADE = Color.rgb(0xDE, 0xD4, 0xBC)
        val GREEN = Color.rgb(0x1E, 0x8A, 0x4C)
        val GOLD = Color.rgb(0xF2, 0xC0, 0x34)
        val BRASS = Color.rgb(0xE2, 0xB0, 0x30)
        val BRASS_DARK = Color.rgb(0x9C, 0x70, 0x14)
        val BRASS_LIGHT = Color.rgb(0xFF, 0xE2, 0x86)
        val LEATHER = Color.rgb(0x7A, 0x4A, 0x24)
        val LEATHER_DARK = Color.rgb(0x52, 0x30, 0x14)
        val FLAME = Color.rgb(0xFF, 0xB8, 0x30)
        val FLAME_CORE = Color.rgb(0xFF, 0xF6, 0xC8)
        val GLOW = Color.rgb(0xFF, 0xCC, 0x66)
        // Vellai
        val HORSE = Color.rgb(0xFB, 0xFA, 0xF6)
        val HORSE_SHADE = Color.rgb(0xD8, 0xD6, 0xE0)
        val HORSE_FAR = Color.rgb(0xC6, 0xC2, 0xCE)
        val MANE = Color.rgb(0xE4, 0xE6, 0xF0)
        val MANE_SHADE = Color.rgb(0xB4, 0xB8, 0xCC)
        val MUZZLE = Color.rgb(0xF0, 0xC8, 0xC8)
        val HOOF = Color.rgb(0x5A, 0x52, 0x5A)
        val CLOTH = Color.rgb(0x2E, 0x5F, 0xB0)
        val CLOTH_DARK = Color.rgb(0x1E, 0x42, 0x82)
        val BRIDLE = Color.rgb(0xC0, 0x2A, 0x2A)
        const val HIP_JX = 8.5f
        const val THIGH = 14.6f
        const val SHIN = 14.6f
        const val ANKLE_Y = 25.6f
        const val HEAD_SCALE = 1.18f
        const val HEAD_DROP = 5f
        /** Vellai is drawn this much bigger than her own numbers, about the saddle (hips y 4). */
        const val HS = 1.25f
        /** Vellai sits this far forward under him (her own units), so her head and tail balance in the window. */
        const val HX = 11f
        const val SADDLE_Y = 4f
    }
    override val skin = SKIN
    override val skinShade = SKIN_SHADE
    override val hair = HAIR
    override val headScale: Float = HEAD_SCALE
    override val headDrop: Float = HEAD_DROP
    override val glintEye: FloatArray? = null
    private val BOX = floatArrayOf(-50f, -104f, 50f, 6f)
    override val faceBox: FloatArray get() = BOX

    /** A round friendly face, a little broader at the jaw than the girls'. */
    private val faceOval = Path().apply {
        moveTo(0f, -66f)
        cubicTo(17f, -66f, 27.5f, -54f, 27.5f, -38f)
        cubicTo(27.5f, -22f, 18f, -9f, 0f, -7.5f)
        cubicTo(-18f, -9f, -27.5f, -22f, -27.5f, -38f)
        cubicTo(-27.5f, -54f, -17f, -66f, 0f, -66f)
        close()
    }
    private val faceShader = RadialGradient(-6f, -44f, 42f, intArrayOf(SKIN_LIGHT, SKIN, SKIN_SHADE), floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP)
    private val horseShader = RadialGradient(-6f, 12f, 40f, intArrayOf(Color.WHITE, HORSE, HORSE_SHADE), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
    private val hipsInv = Matrix()
    private val pt = FloatArray(2)
    private val knee = FloatArray(4)
    private val ankle = FloatArray(4)
    private val hipJ = FloatArray(4)
    private val wrist = FloatArray(4)
    private var reared = false
    private var grown = false

    private val riding: Boolean get() = pose.kvRide > 0.5f
    /** v10.113 the rare thunder scene: Karuppasamy on the horse (now black), drawn by his own renderer. */
    private val kmode: Boolean get() = pose.kvKaruppu > 0.5f
    /** The horse's size: in the thunder scene the black horse is bigger and stronger under Karuppasamy. */
    private val horseScale: Float get() = if (kmode) HS * 1.22f else HS
    private val karuppu by lazy { KaruppuRenderer() }
    private val blackShader = RadialGradient(-6f, 12f, 40f, intArrayOf(Color.rgb(0x4A, 0x48, 0x5C), Color.rgb(0x24, 0x22, 0x2C), Color.rgb(0x10, 0x0E, 0x14)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
    // the horse's colours this frame: Vellai (white) or, in the thunder scene, a black horse with a red and gold cloth
    private var hCoat = HORSE; private var hShade = HORSE_SHADE; private var hFar = HORSE_FAR; private var hMane = MANE; private var hManeShade = MANE_SHADE
    private var hMuzzle = MUZZLE; private var hHoof = HOOF; private var hCloth = CLOTH; private var hClothDark = CLOTH_DARK; private var hBridle = BRIDLE
    private var hShader: Shader = horseShader
    private fun palette() {
        if (kmode) {
            hCoat = Color.rgb(0x24, 0x22, 0x2C); hShade = Color.rgb(0x16, 0x14, 0x1C); hFar = Color.rgb(0x0E, 0x0C, 0x12); hMane = Color.rgb(0x10, 0x0E, 0x14)
            hManeShade = Color.rgb(0x5A, 0x5C, 0x7A); hMuzzle = Color.rgb(0x3A, 0x32, 0x40); hHoof = Color.rgb(0xA8, 0xA8, 0xB8)
            hCloth = Color.rgb(0xC0, 0x1A, 0x22); hClothDark = Color.rgb(0x86, 0x0E, 0x16); hBridle = GOLD; hShader = blackShader
        } else {
            hCoat = HORSE; hShade = HORSE_SHADE; hFar = HORSE_FAR; hMane = MANE; hManeShade = MANE_SHADE
            hMuzzle = MUZZLE; hHoof = HOOF; hCloth = CLOTH; hClothDark = CLOTH_DARK; hBridle = BRIDLE; hShader = horseShader
        }
    }
    /** The ground in hips space (where the feet / hooves stand). */
    private val groundY: Float get() = ANKLE_Y + 3f - pose.bodyY
    private val lampAt: Int get() = if (!on("lantern")) 0 else (pose.kvLamp + 0.5f).toInt()

    override fun drawJets(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) = Unit

    private fun wristsNow(rig: MonkeyRig) {
        if (!rig.hips.invert(hipsInv)) return
        for ((i, m) in arrayOf(rig.armLFore, rig.armRFore).withIndex()) {
            pt[0] = 0f; pt[1] = rig.foreLen + 2.5f; m.mapPoints(pt); hipsInv.mapPoints(pt)
            wrist[i * 2] = pt[0]; wrist[i * 2 + 1] = pt[1]
        }
    }

    override fun drawBehind(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        grown = kmode
        if (grown) { c.save(); c.scale(KaavalVeeran.KARUPPU_GROW, KaavalVeeran.KARUPPU_GROW, rig.anchorX, rig.anchorY) }   // a little bigger in the thunder scene
        reared = riding && p.kvRear > 0.01f
        if (reared) {
            c.save()
            rig.hips.invert(hipsInv)
            val ang = if (kmode) 36f else 20f   // the thunder scene's rear is the big one
            c.concat(rig.hips); c.translate((if (kmode) 44f else 34f) * p.kvRear, 0f); c.rotate(-ang * p.kvRear + 2.5f * p.kvRear * sin(t * 4.2f) * (if (kmode) 1f else 0f), (HX - 21f) * horseScale, groundY); c.concat(hipsInv)   // (shifted forward so they stay in the window; she balances a little at the top)
        }
        pushBody(c, rig, p)
        palette()
        if (riding) {
            val hs = horseScale
            c.save(); c.concat(rig.hips); c.translate(0f, SADDLE_Y); c.scale(hs, hs); c.translate(HX, -SADDLE_Y)
            if (kmode) outline.color = Color.rgb(0x9A, 0xA4, 0xC8)   // the black horse, rim-lit by the lightning
            horse(c, rig, p, t, false)
            outline.color = OUTLINE
            c.restore()
        }
        if (kmode) { karuppu.draw(c, rig, p, t); return }   // he is drawn whole by his own renderer; the watchman's parts below stay out
        // the turban's loose tail, hanging behind his head
        if (on("turban")) {
            c.save(); c.concat(rig.head); c.translate(0f, HEAD_DROP); c.scale(HEAD_SCALE, HEAD_SCALE)
            val sw = 2f * sin(t * 2.1f) + 7f * p.kvGait * sin(t * 9f) - 8f * p.kvGait
            tmp.reset(); tmp.moveTo(-20f, -72f)
            tmp.cubicTo(-30f + sw * 0.3f, -66f, -36f + sw, -54f, -34f + sw * 1.4f, -40f)
            tmp.lineTo(-27f + sw * 1.4f, -38f)
            tmp.cubicTo(-28f + sw, -52f, -24f + sw * 0.3f, -60f, -14f, -66f); tmp.close()
            fill.shader = null; fill.color = TURBAN_SHADE; c.drawPath(tmp, fill)
            outline.strokeWidth = 1.5f; c.drawPath(tmp, outline); outline.strokeWidth = OW
            stroke.shader = null; stroke.color = INDIGO; stroke.strokeWidth = 2f
            c.drawLine(-33f + sw * 1.4f, -43f, -27.5f + sw * 1.4f, -41.5f, stroke)
            c.restore()
        }
    }

    // ------------------------------------------------------------------ Vellai the horse

    private fun horse(c: Canvas, rig: MonkeyRig, p: Pose, t: Float, front: Boolean) {
        val g = SADDLE_Y + (groundY - SADDLE_Y) / horseScale
        val gait = p.kvGait.coerceIn(0f, 1f)
        val ph = p.kvGallop
        val rear = p.kvRear.coerceIn(0f, 1f)
        val cy = 19f
        // tail
        val tw = 4f * sin(t * 2.3f) * (1f - gait) + gait * 6f * sin(ph * 2f)
        tmp.reset(); tmp.moveTo(-31f, cy - 9f)
        val sg = gait * (1f - 0.6f * rear)   // the tail streams back in a gallop (less when she rears: it hangs down)
        tmp.cubicTo(-42f - 6f * sg, cy - 14f - 8f * sg + tw, -48f - 9f * sg, cy + 2f - 14f * sg + tw, -45f - 12f * sg, cy + 22f - 18f * sg + tw * 1.4f)
        tmp.cubicTo(-41f - 8f * sg, cy + 14f - 10f * sg + tw, -38f, cy + 2f, -31f, cy - 2f); tmp.close()
        fill.shader = null; fill.color = hMane; c.drawPath(tmp, fill)
        outline.strokeWidth = 1.6f; c.drawPath(tmp, outline)
        stroke.shader = null; stroke.color = hManeShade; stroke.strokeWidth = 1.2f
        tmp.reset(); tmp.moveTo(-36f, cy - 7f); tmp.quadTo(-44f - 7f * sg, cy - 2f - 10f * sg + tw, -43f - 10f * sg, cy + 14f - 14f * sg + tw); c.drawPath(tmp, stroke)
        // far legs (shaded)
        val coil = p.kvCoil.coerceIn(0f, 1f); val hit = p.kvImpact.coerceIn(0f, 1f)
        leg(c, -17f, cy + 6f, g, ph + 0.5f, gait, false, rear, hFar, t, 0f, coil, hit)
        leg(c, 21f, cy + 6f, g, ph + 2.7f, gait, true, rear, hFar, t, 3.1f, coil, hit)
        // neck and head
        val nod = 2.5f * gait * sin(ph * 2f + 0.6f) + 1.2f * (1f - gait) * sin(t * 1.2f) - 16f * rear + 7f * coil + 6f * hit
        tmp.reset(); tmp.moveTo(18f, cy - 10f)
        tmp.cubicTo(24f, cy - 22f, 30f, cy - 34f + nod, 36f, cy - 40f + nod)
        tmp.lineTo(48f, cy - 34f + nod)
        tmp.cubicTo(42f, cy - 22f, 38f, cy - 8f, 32f, cy + 4f); tmp.close()
        fill.shader = null; fill.color = hCoat; c.drawPath(tmp, fill); c.drawPath(tmp, outline)
        // body
        oval.set(-36f, cy - 15f, 36f, cy + 15f)
        fill.shader = hShader; c.drawOval(oval, fill); fill.shader = null
        outline.strokeWidth = OW; c.drawOval(oval, outline)
        if (kmode) {   // moonlight along the black horse's back and haunch, so her shape reads in the dark
            stroke.shader = null; stroke.color = Color.rgb(0x7A, 0x88, 0xC0); stroke.strokeWidth = 2.2f; stroke.alpha = 200
            oval.set(-33f, cy - 12.5f, 33f, cy + 12.5f); c.drawArc(oval, 200f, 120f, false, stroke)
            oval.set(-34f, cy - 10f, -12f, cy + 8f); c.drawArc(oval, 160f, 90f, false, stroke)
            stroke.alpha = 255
        }
        // the saddle cloth: blue with a gold border, gold fringe and two little bells
        tmp.reset(); tmp.moveTo(-15f, cy - 13.5f); tmp.quadTo(0f, cy - 16.5f, 15f, cy - 13.5f)
        tmp.lineTo(17f, cy + 8f); tmp.quadTo(0f, cy + 12f, -17f, cy + 8f); tmp.close()
        fill.color = hCloth; c.drawPath(tmp, fill); outline.strokeWidth = 1.5f; c.drawPath(tmp, outline)
        stroke.color = GOLD; stroke.strokeWidth = 1.6f
        tmp.reset(); tmp.moveTo(-14f, cy + 5f); tmp.quadTo(0f, cy + 9f, 14f, cy + 5f); c.drawPath(tmp, stroke)
        fill.color = hClothDark; for ((x, y) in arrayOf(-7f to -4f, 7f to -4f, 0f to 0f)) c.drawCircle(x, cy + y, 1.3f, fill)
        stroke.color = GOLD; stroke.strokeWidth = 1.1f
        for (i in 0..8) { val x = -15f + i * 3.75f; val yb = cy + 8f + 4f * (1f - (x / 17f) * (x / 17f)) - 0.5f; c.drawLine(x, yb, x + 0.3f * sin(t * 6f + i), yb + 3.4f, stroke) }
        for (s in floatArrayOf(-1f, 1f)) {
            val bx = s * 12f; val by = cy + 13f + 1.2f * sin(ph * 2f + s)
            fill.color = BRASS; c.drawCircle(bx, by, 2.4f, fill); outline.strokeWidth = 1f; c.drawCircle(bx, by, 2.4f, outline)
            fill.color = BRASS_DARK; c.drawCircle(bx, by + 0.9f, 0.7f, fill)
        }
        outline.strokeWidth = OW
        // mane along the neck, flowing back
        val mf = 3f * sin(t * 3f) + gait * (5f * sin(ph * 2f + 1f) + 6f)
        tmp.reset(); tmp.moveTo(36f, cy - 42f + nod)
        tmp.quadTo(30f - mf * 0.4f, cy - 36f + nod, 27f - mf, cy - 30f + nod * 0.6f)
        tmp.quadTo(24f - mf * 0.2f, cy - 26f, 22f - mf * 1.1f, cy - 20f)
        tmp.quadTo(20f - mf * 0.3f, cy - 16f, 16f - mf * 0.8f, cy - 10f)
        tmp.quadTo(20f, cy - 14f, 22f, cy - 18f)
        tmp.cubicTo(26f, cy - 26f, 32f, cy - 36f + nod, 40f, cy - 38f + nod); tmp.close()
        fill.color = hMane; c.drawPath(tmp, fill); outline.strokeWidth = 1.5f; c.drawPath(tmp, outline)
        stroke.color = hManeShade; stroke.strokeWidth = 1.1f
        tmp.reset(); tmp.moveTo(34f, cy - 38f + nod); tmp.quadTo(27f - mf * 0.6f, cy - 30f + nod * 0.6f, 21f - mf * 0.8f, cy - 18f); c.drawPath(tmp, stroke)
        outline.strokeWidth = OW
        horseHead(c, 46f, cy - 44f + nod, t, gait, rear)
        // near legs
        leg(c, -21f, cy + 7f, g, ph, gait, false, rear, hCoat, t, 1.6f, coil, hit)
        leg(c, 17f, cy + 7f, g, ph + 2.2f, gait, true, rear, hCoat, t, 0f, coil, hit)
        if (hit > 0.02f) landingDust(c, g, hit)
        // the reins up to his left hand
        if (front) Unit
    }

    /** One leg: upper and lower segment from the body down to the ground, a dark hoof. Fore legs tuck when she rears. */
    private fun leg(c: Canvas, x: Float, top: Float, g: Float, ph: Float, gait: Float, fore: Boolean, rear: Float, col: Int,
                    t: Float = 0f, paw: Float = 0f, coil: Float = 0f, hit: Float = 0f) {
        val reach = (g - top).coerceAtLeast(10f)
        val l1 = reach * 0.5f; val l2 = reach * 0.5f
        var a = gait * 0.5f * sin(ph)
        var b = gait * 1.1f * max(0f, sin(ph + 1.4f))
        if (fore) {
            // rearing: the front legs fold up and paw the air in turn; coming down they reach forward to meet the ground
            val pw = sin(t * 8.5f + paw)
            a += rear * (0.95f + 0.32f * pw)
            b = b * (1f - rear) + rear * rear * (1.55f + 0.55f * sin(t * 8.5f + paw + 1.1f))
            a += 0.18f * hit; b += 0.25f * coil
        } else {
            // the hind legs take the weight: hocks bent under her while she rears, and when she gathers herself
            a += rear * 0.3f + coil * 0.22f
            b = b * (1f - rear) - rear * 0.75f - coil * 0.5f
        }
        // lift the hoof by the bend so a straight leg always stands on the ground
        val kx = x + l1 * sin(a); val ky = top + l1 * cos(a)
        val la = a - b
        val hx = kx + l2 * sin(la); val hy = ky + l2 * cos(la)
        stroke.shader = null
        stroke.color = outline.color; stroke.strokeWidth = 9f + 1.6f * OW; c.drawLine(x, top - 2f, kx, ky, stroke)
        stroke.strokeWidth = 7.4f + 1.6f * OW; c.drawLine(kx, ky, hx, hy, stroke)
        stroke.color = col; stroke.strokeWidth = 9f; c.drawLine(x, top - 2f, kx, ky, stroke)
        stroke.strokeWidth = 7.4f; c.drawLine(kx, ky, hx, hy, stroke)
        fill.shader = null; fill.color = col; c.drawCircle(kx, ky, 4.3f, fill)
        c.save(); c.translate(hx, hy); c.rotate(-Math.toDegrees(la.toDouble()).toFloat())
        fill.color = hHoof; oval.set(-5f, -2.5f, 5f, 3.4f); c.drawRoundRect(oval, 1.6f, 1.6f, fill)
        outline.strokeWidth = 1.3f; c.drawRoundRect(oval, 1.6f, 1.6f, outline); outline.strokeWidth = OW
        c.restore()
    }

    /** A burst of dust where her front hooves hit the ground (her own units, under the body). */
    private fun landingDust(c: Canvas, g: Float, e: Float) {
        val spread = 1f - e   // e rises and falls; the cloud grows as it fades
        fill.shader = null
        for (i in 0 until 9) {
            val side = if (i % 2 == 0) 1f else -1f
            val x = 19f + side * (6f + 26f * (0.4f + 0.6f * spread) * (0.5f + 0.5f * ((i * 37) % 10) / 10f))
            val y = g - 2f - 10f * spread * ((i * 53 % 10) / 10f)
            fill.color = if (pose.kvKaruppu > 0.5f) Color.rgb(0x8A, 0x86, 0x9A) else Color.rgb(0xC8, 0xBC, 0xAC); fill.alpha = (170 * e).toInt()
            c.drawCircle(x, y, 4f + 7f * spread, fill)
        }
        fill.alpha = 255
    }

    /** Vellai's head: a chibi horse face in profile, big eye with lashes, pink muzzle, ears, forelock, red bridle. */
    private fun horseHead(c: Canvas, hx: Float, hy: Float, t: Float, gait: Float, rear: Float) {
        c.save(); c.translate(hx, hy); c.rotate(28f + 6f * gait - 26f * rear + 14f * pose.kvCoil + 10f * pose.kvImpact)
        // ears
        for ((ex, k) in arrayOf(-5f to 0f, 1f to 1f)) {
            val flick = 6f * DevilBlinkLite.flick(t + k)
            tmp.reset(); tmp.moveTo(ex - 3f, -9f); tmp.quadTo(ex - 2f - flick * 0.2f, -20f, ex + 1f - flick * 0.3f, -21f); tmp.quadTo(ex + 3f, -15f, ex + 3.5f, -8f); tmp.close()
            fill.shader = null; fill.color = if (k == 0f) hShade else hCoat; c.drawPath(tmp, fill)
            outline.strokeWidth = 1.4f; c.drawPath(tmp, outline)
        }
        // head + long muzzle
        tmp.reset(); tmp.moveTo(-10f, -6f)
        tmp.cubicTo(-10f, -14f, 4f, -15f, 8f, -9f)
        tmp.cubicTo(13f, -2f, 16f, 8f, 16f, 15f)
        tmp.cubicTo(16f, 22f, 6f, 24f, 2f, 20f)
        tmp.cubicTo(-2f, 14f, -9f, 6f, -10f, -6f); tmp.close()
        fill.color = hCoat; c.drawPath(tmp, fill); outline.strokeWidth = 1.8f; c.drawPath(tmp, outline)
        oval.set(1.5f, 10f, 16.5f, 22f); fill.color = hMuzzle; c.drawOval(oval, fill)
        fill.color = Color.rgb(0x9A, 0x6A, 0x70); c.drawCircle(11f, 15f, 1.3f, fill)   // nostril
        stroke.shader = null; stroke.color = Color.rgb(0x9A, 0x6A, 0x70); stroke.strokeWidth = 1.1f
        tmp.reset(); tmp.moveTo(5f, 19.5f); tmp.quadTo(8f, 21.5f, 11f, 20f); c.drawPath(tmp, stroke)
        // big friendly eye with lashes
        val blink = DevilBlinkLite.closed(t + 2.2f)
        if (blink > 0.5f) {
            stroke.color = OUTLINE; stroke.strokeWidth = 1.5f
            tmp.reset(); tmp.moveTo(-5f, -3f); tmp.quadTo(-1f, -1f, 3f, -3f); c.drawPath(tmp, stroke)
        } else {
            fill.color = Color.rgb(0x22, 0x16, 0x14); oval.set(-5f, -7.5f, 2.6f, 1f); c.drawOval(oval, fill)
            fill.color = Color.WHITE; c.drawCircle(-0.6f, -4.8f, 1.5f, fill); c.drawCircle(-3f, -1.2f, 0.6f, fill)
            stroke.color = OUTLINE; stroke.strokeWidth = 1.1f
            c.drawLine(-4.8f, -6.6f, -7.2f, -8.6f, stroke); c.drawLine(-3.2f, -7.6f, -4.6f, -10.2f, stroke)
        }
        // forelock
        tmp.reset(); tmp.moveTo(-6f, -11f); tmp.quadTo(-1f, -15f, 4f, -10f); tmp.quadTo(1f, -6f, 3f, -2f); tmp.quadTo(-3f, -6f, -6f, -11f); tmp.close()
        fill.color = hMane; c.drawPath(tmp, fill); outline.strokeWidth = 1.2f; c.drawPath(tmp, outline)
        // red bridle with a gold rosette
        stroke.color = hBridle; stroke.strokeWidth = 2.2f
        c.drawLine(-8f, -2f, 14f, 9f, stroke); c.drawLine(4f, -12f, 4f, 4f, stroke)
        fill.color = GOLD; c.drawCircle(4f, 4f, 2.4f, fill); outline.strokeWidth = 1f; c.drawCircle(4f, 4f, 2.4f, outline)
        outline.strokeWidth = OW
        c.restore()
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
            // v10.114.2: the knees open out less than Natya's dancer turnout (a solid man's nearly straight legs); the rest of the bend
            // goes toward the viewer, so it only shortens the leg
            val h = 0.2f * sqrt(maxOf(0f, THIGH * THIGH - (d / 2f) * (d / 2f)))   // v10.114.5 straighter still: a lifted foot no longer turns the knee out
            var nx = dy / d; var ny = -dx / d
            if (nx * s < 0f) { nx = -nx; ny = -ny }
            knee[i * 2] = hx + dx / 2f + nx * h; knee[i * 2 + 1] = hy + dy / 2f + ny * h
            ankle[i * 2] = ax; ankle[i * 2 + 1] = ay
            hipJ[i * 2] = hx; hipJ[i * 2 + 1] = hy
        }
    }

    override fun drawLegs(c: Canvas, rig: MonkeyRig) {
        if (kmode) return
        c.save(); c.concat(rig.hips)
        if (riding) {
            // seated on Vellai: the near leg over her flank, bent at the knee, sandal in a little stirrup
            hipJ[2] = 6f; hipJ[3] = 2f; knee[2] = 13f; knee[3] = 15f; ankle[2] = 11f; ankle[3] = 33f
            hipJ[0] = -6f; hipJ[1] = 2f; knee[0] = -12f; knee[1] = 14f; ankle[0] = -12f; ankle[1] = 14f
            shin(c, 1)
            sandal(c, 1, true)
            stroke.shader = null; stroke.color = LEATHER_DARK; stroke.strokeWidth = 1.4f
            c.drawLine(9f, 12f, 11f, 33f, stroke)   // the stirrup strap
            fill.shader = null; fill.color = BRASS; oval.set(5f, 33f, 17f, 36.5f); c.drawRoundRect(oval, 1.6f, 1.6f, fill)
            outline.strokeWidth = 1f; c.drawRoundRect(oval, 1.6f, 1.6f, outline); outline.strokeWidth = OW
        } else {
            solveLegs()
            for (i in 0..1) shin(c, i)
            for (i in 0..1) sandal(c, i, false)
        }
        c.restore()
    }

    /** A bare shin (the veshti covers the thigh) from the knee to the ankle. */
    private fun shin(c: Canvas, i: Int) {
        stroke.shader = null
        stroke.color = OUTLINE; stroke.strokeWidth = 8f + 2 * OW
        c.drawLine(hipJ[i * 2], hipJ[i * 2 + 1], knee[i * 2], knee[i * 2 + 1], stroke)
        c.drawLine(knee[i * 2], knee[i * 2 + 1], ankle[i * 2], ankle[i * 2 + 1] - 1f, stroke)
        stroke.color = SKIN; stroke.strokeWidth = 8f
        c.drawLine(hipJ[i * 2], hipJ[i * 2 + 1], knee[i * 2], knee[i * 2 + 1], stroke)
        c.drawLine(knee[i * 2], knee[i * 2 + 1], ankle[i * 2], ankle[i * 2 + 1] - 1f, stroke)
    }

    /** Leather sandals: a brown sole with a toe ring strap. */
    private fun sandal(c: Canvas, i: Int, side: Boolean) {
        val p = pose
        val s = if (side) 1f else if (i == 0) -1f else 1f
        val ax = ankle[i * 2]; val ay = ankle[i * 2 + 1]
        c.save(); c.translate(ax, ay + 3f)
        if (!side && ay < ANKLE_Y - p.bodyY - 2f) c.rotate(s * (if (p.legLSwing + p.legRSwing < 30f) 10f else 50f), 0f, -2f)   // v10.114.5 a step stays flat; only a big kick points the toes
        fill.shader = null; fill.color = LEATHER_DARK
        oval.set(-5f * if (s < 0) 2.2f else 1f, 2.2f, 10f * if (s < 0) 0.5f else 1f, 5f)
        oval.set(if (s < 0) -10.5f else -4.5f, 2.2f, if (s < 0) 4.5f else 10.5f, 5f); c.drawRoundRect(oval, 2f, 2f, fill)
        outline.strokeWidth = 1.3f; c.drawRoundRect(oval, 2f, 2f, outline)
        fill.color = SKIN
        tmp.reset(); tmp.moveTo(-3.5f * s, -3f); tmp.quadTo(-4.5f * s, 3f, 1f * s, 3f); tmp.lineTo(7.5f * s, 2.8f)
        tmp.quadTo(10f * s, 2.2f, 8.6f * s, -0.4f); tmp.quadTo(4f * s, -2.4f, 3f * s, -3.4f); tmp.close()
        c.drawPath(tmp, fill); c.drawPath(tmp, outline)
        stroke.shader = null; stroke.color = LEATHER; stroke.strokeWidth = 2.2f
        c.drawLine(-1f * s, -1.5f, 6.5f * s, 1f, stroke)
        outline.strokeWidth = OW
        c.restore()
    }

    // ------------------------------------------------------------------ torso

    override fun drawTorso(c: Canvas, rig: MonkeyRig) {
        if (kmode) return
        c.save(); c.concat(rig.hips)
        veshti(c)
        c.save(); c.scale(0.86f, 1f)
        fill.shader = null; fill.color = NAVY; c.drawPath(suit, fill)
        c.save(); c.clipPath(suit)
        fill.color = NAVY_DARK; c.drawRect(-30f, -60f, -15f, 10f, fill)
        // the front opening and a row of brass buttons
        stroke.shader = null; stroke.color = NAVY_DARK; stroke.strokeWidth = 1.4f; c.drawLine(1.5f, -52f, 1.5f, -12f, stroke)
        for (i in 0..3) {
            val y = -48f + i * 9f
            fill.color = BRASS; c.drawCircle(-2f, y, 2f, fill); fill.color = BRASS_LIGHT; c.drawCircle(-2.6f, y - 0.6f, 0.7f, fill)
        }
        // pockets with flaps
        for (s in floatArrayOf(-1f, 1f)) {
            fill.color = NAVY_LIGHT; oval.set(s * 12f - 5f, -42f, s * 12f + 5f, -38.5f); c.drawRoundRect(oval, 1f, 1f, fill)
            fill.color = BRASS; c.drawCircle(s * 12f, -39.5f, 0.9f, fill)
        }
        c.restore()
        c.drawPath(suit, outline)
        // the stand-up collar
        tmp.reset(); tmp.moveTo(-11f, -60f); tmp.lineTo(-10f, -54f); tmp.quadTo(0f, -51f, 10f, -54f); tmp.lineTo(11f, -60f); tmp.quadTo(0f, -57f, -11f, -60f); tmp.close()
        fill.color = NAVY_LIGHT; c.drawPath(tmp, fill); outline.strokeWidth = 1.3f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        c.restore()
        // brown belt with a brass buckle
        fill.shader = null; fill.color = LEATHER
        tmp.reset(); tmp.moveTo(-20f, -12f); tmp.quadTo(0f, -9f, 20f, -12f); tmp.lineTo(19.5f, -6f); tmp.quadTo(0f, -3f, -19.5f, -6f); tmp.close()
        c.drawPath(tmp, fill); outline.strokeWidth = 1.3f; c.drawPath(tmp, outline)
        fill.color = BRASS; oval.set(-4.5f, -11f, 4.5f, -4f); c.drawRoundRect(oval, 1.5f, 1.5f, fill); c.drawRoundRect(oval, 1.5f, 1.5f, outline)
        fill.color = LEATHER; oval.set(-2f, -9f, 2f, -6f); c.drawRect(oval, fill)
        // the leather cross strap, shoulder to hip, with the whistle on its cord
        if (on("whistle")) {
            stroke.color = OUTLINE; stroke.strokeWidth = 4.6f + 2f; c.drawLine(-14f, -56f, 17f, -11f, stroke)
            stroke.color = LEATHER_DARK; stroke.strokeWidth = 4.6f; c.drawLine(-14f, -56f, 17f, -11f, stroke)
            fill.color = BRASS; c.drawCircle(-5f, -43f, 1.6f, fill)
            if (pose.kvWhistle < 0.05f) {
                stroke.color = Color.rgb(0xC8, 0x30, 0x30); stroke.strokeWidth = 1f
                tmp.reset(); tmp.moveTo(-5f, -43f); tmp.quadTo(-4f, -36f, 2f, -33f); c.drawPath(tmp, stroke)
                c.save(); c.translate(4f, -32f); c.rotate(-20f)
                fill.color = BRASS; oval.set(-3f, -2f, 6f, 2.2f); c.drawRoundRect(oval, 1.6f, 1.6f, fill)
                outline.strokeWidth = 1f; c.drawRoundRect(oval, 1.6f, 1.6f, outline)
                fill.color = BRASS_DARK; c.drawCircle(1f, -0.2f, 1f, fill)
                c.restore()
            }
        }
        outline.strokeWidth = OW
        c.restore()
    }

    /** The cream half-veshti: from the waist to the knees (or draped over Vellai's side), green and gold border. */
    private fun veshti(c: Canvas) {
        fill.shader = null
        if (riding) {
            tmp.reset(); tmp.moveTo(-19f, -8f); tmp.lineTo(19f, -8f); tmp.quadTo(22f, 4f, 19f, 17f); tmp.quadTo(4f, 21f, -15f, 13f); tmp.quadTo(-19f, 4f, -19f, -8f); tmp.close()
        } else {
            val lx = knee[0]; val rx = knee[2]; val ky = max(knee[1], knee[3]) + 3f
            tmp.reset(); tmp.moveTo(-19.5f, -8f); tmp.lineTo(19.5f, -8f)
            tmp.quadTo(21f, ky * 0.4f, rx + 7.5f, ky)
            tmp.quadTo((lx + rx) / 2f, ky + 2.5f, lx - 7.5f, ky)
            tmp.quadTo(-21f, ky * 0.4f, -19.5f, -8f); tmp.close()
        }
        fill.color = CREAM; c.drawPath(tmp, fill)
        c.save(); c.clipPath(tmp)
        fill.color = CREAM_SHADE; c.drawRect(-30f, -10f, -12f, 40f, fill)
        // the border along the hem and the tucked front fold
        val hem = if (riding) 15f else max(knee[1], knee[3]) + 3f
        stroke.shader = null; stroke.color = GREEN; stroke.strokeWidth = 3.4f
        tmp2.reset(); tmp2.moveTo(-28f, hem - 1.5f); tmp2.lineTo(28f, hem - 1.5f); c.drawPath(tmp2, stroke)
        stroke.color = GOLD; stroke.strokeWidth = 1.2f; c.drawLine(-28f, hem - 4f, 28f, hem - 4f, stroke)
        stroke.color = CREAM_SHADE; stroke.strokeWidth = 1.2f
        c.drawLine(3f, -6f, 5f, hem - 3f, stroke); c.drawLine(7f, -6f, 9.5f, hem - 4f, stroke)
        c.restore()
        outline.strokeWidth = 1.5f; c.drawPath(tmp, outline); outline.strokeWidth = OW
    }
    private val tmp2 = Path()

    // ------------------------------------------------------------------ arms

    override fun drawArms(c: Canvas, rig: MonkeyRig) {
        if (kmode) return
        for (pass in arrayOf(true, false)) {
            limb(c, rig.armLUpper, rig.upperLen, 9f, NAVY, pass); limb(c, rig.armLFore, rig.foreLen, 8.4f, NAVY, pass)
            limb(c, rig.armRUpper, rig.upperLen, 9f, NAVY, pass); limb(c, rig.armRFore, rig.foreLen, 8.4f, NAVY, pass)
        }
        for (m in arrayOf(rig.armLFore, rig.armRFore)) {   // brass-buttoned cuffs
            c.save(); c.concat(m)
            stroke.shader = null; stroke.color = NAVY_LIGHT; stroke.strokeWidth = 3f; c.drawLine(-4.2f, rig.foreLen - 1.5f, 4.2f, rig.foreLen - 1.5f, stroke)
            fill.shader = null; fill.color = BRASS; c.drawCircle(2.6f, rig.foreLen - 1.5f, 1f, fill)
            c.restore()
        }
        wristsNow(rig)
        c.save(); c.concat(rig.hips)
        for (i in 0..1) {
            val x = wrist[i * 2]; val y = wrist[i * 2 + 1]
            fill.shader = null; fill.color = SKIN
            oval.set(x - 4.8f, y - 4.2f, x + 4.8f, y + 4.6f); c.drawOval(oval, fill)
            outline.strokeWidth = 1.5f; c.drawOval(oval, outline); outline.strokeWidth = OW
            stroke.shader = null; stroke.color = SKIN_SHADE; stroke.strokeWidth = 0.8f
            c.drawLine(x - 2.6f, y - 0.4f, x + 2.6f, y - 0.4f, stroke)
        }
        c.restore()
        // Vellai's reins, up to his left hand
        if (riding) {
            c.save(); c.concat(rig.hips)
            val g = groundY
            stroke.color = hBridle; stroke.strokeWidth = 1.4f
            val nod = 2.5f * pose.kvGait * sin(pose.kvGallop * 2f + 0.6f) - 16f * pose.kvRear + 7f * pose.kvCoil + 6f * pose.kvImpact
            val mx = (53f + HX) * horseScale; val my = SADDLE_Y + (19f - 30f + nod - SADDLE_Y) * horseScale
            tmp.reset(); tmp.moveTo(mx, my); tmp.quadTo(34f, -20f + 0f * g, wrist[2], wrist[3]); c.drawPath(tmp, stroke)
            c.restore()
        }
    }

    // ------------------------------------------------------------------ lantern, dome, whistle rings

    override fun drawFront(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        if (!kmode) {
            handsOverFace(c, rig, p)
            lantern(c, rig, p, t)
            if (p.kvShield > 0.02f) dome(c, rig, p.kvShield.coerceIn(0f, 1f), t)
        }
        if (p.kvNight > 0.02f && !kmode) nightLight(c, rig, p, p.kvNight.coerceIn(0f, 1f), t)
        if (p.kvFlash > 0.02f) flash(c, rig, p.kvFlash.coerceIn(0f, 1f), t)
        if (p.kvDark > 0.02f) darkOut(c, rig, p.kvDark.coerceIn(0f, 1f))
        popBody(c)
        if (reared) { c.restore(); reared = false }
        if (grown) { c.restore(); grown = false }
    }

    /** Where the lantern's light was this frame (hips space), for the night light. */
    private var lampLx = 0f; private var lampLy = 0f; private var lampLit = false

    /**
     * v10.114.1 the night light (Karuppu's thunder): the same deep night-light dark as the screen behind him laid softly
     * over him and Vellai, so they are seen dimly, with his lantern's warm light glowing through it.
     */
    private fun nightLight(c: Canvas, rig: MonkeyRig, p: Pose, e: Float, t: Float) {
        c.save(); c.concat(rig.hips)
        val cx = 6f; val cy = -40f; val r = 112f   // (kept inside his window)
        fill.shader = RadialGradient(cx, cy, r, intArrayOf(Color.argb((205 * e).toInt(), 0x04, 0x06, 0x10), Color.argb((190 * e).toInt(), 0x04, 0x06, 0x10), Color.argb(0, 0x04, 0x06, 0x10)), floatArrayOf(0f, 0.72f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r, fill); fill.shader = null
        if (lampLit) {
            val fl = 1f + 0.1f * sin(t * 19f) + 0.08f * sin(t * 31f) + 0.12f * (p.kvGlow - 0.5f)
            val gr = 30f * fl
            fill.shader = RadialGradient(lampLx, lampLy, gr, intArrayOf(Color.argb((150 * e).toInt(), 0xFF, 0xD8, 0x80), Color.argb((60 * e).toInt(), 0xFF, 0xB0, 0x40), Color.argb(0, 0xFF, 0xA0, 0x30)), floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(lampLx, lampLy, gr, fill); fill.shader = null
            fill.color = Color.rgb(0xFF, 0xF0, 0xC0); fill.alpha = (230 * e).toInt(); c.drawCircle(lampLx, lampLy, 2.6f * fl, fill); fill.alpha = 255
        }
        c.restore()
    }

    /** v10.114.1 the lightning goes out: for a moment a deep dark swallows him (the change back to the watchman). */
    private fun darkOut(c: Canvas, rig: MonkeyRig, e: Float) {
        c.save(); c.concat(rig.hips)
        val cx = 6f; val cy = -40f; val r = 112f
        fill.shader = RadialGradient(cx, cy, r, intArrayOf(Color.argb((250 * e).toInt(), 0x08, 0x0C, 0x20), Color.argb((235 * e).toInt(), 0x08, 0x0C, 0x20), Color.argb(0, 0x08, 0x0C, 0x20)), floatArrayOf(0f, 0.7f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r, fill); fill.shader = null
        c.restore()
    }

    /** v10.113 a lightning flash bursting over him: white-blue light and a few crackling sparks (covers the change). */
    private fun flash(c: Canvas, rig: MonkeyRig, e: Float, t: Float) {
        c.save(); c.concat(rig.hips)
        val cy = -78f; val r = 96f   // (kept inside his window)
        fill.shader = RadialGradient(0f, cy, r, intArrayOf(Color.argb((255 * e).toInt(), 0xFF, 0xFF, 0xFF), Color.argb((245 * e).toInt(), 0xEC, 0xF2, 0xFF), Color.argb(0, 0xC8, 0xD8, 0xFF)), floatArrayOf(0f, 0.72f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(0f, cy, r, fill); fill.shader = null
        stroke.shader = null; stroke.color = Color.rgb(0xE8, 0xF2, 0xFF); stroke.strokeWidth = 2.4f; stroke.alpha = (230 * e).toInt()
        for (i in 0 until 6) {
            val a = i * 1.047f + 0.4f
            var x = cos(a) * 30f; var y = cy + sin(a) * 40f
            tmp.reset(); tmp.moveTo(x, y)
            for (j in 1..3) { x += cos(a) * 11f + (if ((i + j) % 2 == 0) 6f else -6f); y += sin(a) * 14f; tmp.lineTo(x, y) }
            c.drawPath(tmp, stroke)
        }
        stroke.alpha = 255
        c.restore()
    }

    /**
     * A hand up at his face (the salute, shading his eyes, the twirl, the whistle) is drawn again in front of the head,
     * v10.114.5 with its sleeve, so it is never a loose patch on his forehead with the arm hidden behind his head.
     */
    private fun handsOverFace(c: Canvas, rig: MonkeyRig, p: Pose) {
        val fores = arrayOf(rig.armLFore, rig.armRFore)
        for (i in 0..1) {
            val x = wrist[i * 2]; val y = wrist[i * 2 + 1]
            if (y > -62f || y < -150f || kotlin.math.abs(x) > 50f) continue
            if (((lampAt == 1 && i == 0) || (lampAt == 2 && i == 1)) && p.kvTwirl < 0.3f) continue
            // the sleeve, then its cuff
            limb(c, fores[i], rig.foreLen, 8.4f, NAVY, true); limb(c, fores[i], rig.foreLen, 8.4f, NAVY, false)
            c.save(); c.concat(fores[i])
            stroke.shader = null; stroke.color = NAVY_LIGHT; stroke.strokeWidth = 3f; c.drawLine(-4.2f, rig.foreLen - 1.5f, 4.2f, rig.foreLen - 1.5f, stroke)
            fill.shader = null; fill.color = BRASS; c.drawCircle(2.6f, rig.foreLen - 1.5f, 1f, fill)
            c.restore()
            c.save(); c.concat(rig.hips)
            val flat = y < -92f   // the salute or shading his eyes: a flat hand at the turban brim
            fill.shader = null; fill.color = SKIN
            if (flat) {
                c.save(); c.translate(x, y); c.rotate(if (i == 1) -12f else 12f); if (i == 0) c.scale(-1f, 1f)
                // palm and four fingers pointing in toward his brow, the thumb tucked under
                oval.set(-15f, -4.6f, 5f, 4.6f); c.drawRoundRect(oval, 4.2f, 4.2f, fill)
                outline.strokeWidth = 1.5f; c.drawRoundRect(oval, 4.2f, 4.2f, outline)
                oval.set(-3f, 1.5f, 4.5f, 7.5f); c.drawOval(oval, fill); outline.strokeWidth = 1.3f; c.drawOval(oval, outline)
                stroke.shader = null; stroke.color = SKIN_SHADE; stroke.strokeWidth = 0.9f
                c.drawLine(-13.5f, -2.2f, -4f, -2.2f, stroke); c.drawLine(-14f, 0f, -4f, 0f, stroke); c.drawLine(-13.5f, 2.2f, -4f, 2.2f, stroke)
                c.restore()
            } else {
                oval.set(x - 4.8f, y - 4.2f, x + 4.8f, y + 4.6f); c.drawOval(oval, fill)
                outline.strokeWidth = 1.5f; c.drawOval(oval, outline)
                if (p.kvTwirl > 0.3f && i == 1) {   // finger and thumb pinching the moustache tip
                    fill.color = SKIN; oval.set(x - 4.6f, y - 8f, x - 1f, y - 1f); c.drawRoundRect(oval, 1.8f, 1.8f, fill)
                    outline.strokeWidth = 1.2f; c.drawRoundRect(oval, 1.8f, 1.8f, outline)
                }
            }
            outline.strokeWidth = OW
            c.restore()
        }
    }

    /** The brass hurricane lantern, hanging from his hand (a little pendulum) or standing on the ground. */
    private fun lantern(c: Canvas, rig: MonkeyRig, p: Pose, t: Float) {
        val at = lampAt
        lampLit = false
        if (at == 0) return
        c.save(); c.concat(rig.hips)
        val x: Float; val y: Float; var swing = 0f
        when (at) {
            1, 2 -> {
                val i = if (at == 1) 0 else 1   // his right hand is on screen left
                x = wrist[i * 2]; y = wrist[i * 2 + 1] + 2f
                swing = 7f * sin(t * 2.1f) + p.kvGait * 12f * sin(p.kvGallop * 2f) - p.bodyRot
            }
            else -> { x = -30f; y = groundY - 30f }
        }
        val lit = 0.55f + 0.45f * p.kvGlow.coerceIn(0f, 1f)
        val fl = 1f + 0.08f * sin(t * 19f) + 0.05f * sin(t * 31f)
        val sr = Math.toRadians(swing.toDouble()).toFloat()
        lampLx = x - 17f * sin(sr); lampLy = y + 17f * cos(sr); lampLit = true
        // warm glow first (so it lights his sleeve and coat)
        c.save(); c.translate(x, y); c.rotate(swing)
        val gr = (24f + 22f * p.kvGlow) * fl
        fill.shader = RadialGradient(0f, 17f, gr, intArrayOf(Color.argb((150 * lit).toInt(), 0xFF, 0xD2, 0x70), Color.argb((60 * lit).toInt(), 0xFF, 0xB0, 0x40), Color.argb(0, 0xFF, 0xA0, 0x30)), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(0f, 17f, gr, fill); fill.shader = null
        if (p.kvGlow > 0.5f) {   // light rays when it flares
            stroke.shader = null; stroke.color = Color.rgb(0xFF, 0xE8, 0xA0); stroke.strokeWidth = 2f
            stroke.alpha = (200 * (p.kvGlow - 0.5f) * 2f).toInt()
            for (i in 0 until 10) { val a = i * 0.628f + t * 0.8f; c.drawLine(cos(a) * 16f, 17f + sin(a) * 16f, cos(a) * (26f + 6f * sin(t * 6f + i)), 17f + sin(a) * (26f + 6f * sin(t * 6f + i)), stroke) }
            stroke.alpha = 255
        }
        // wire handle (bail)
        stroke.shader = null; stroke.color = BRASS_DARK; stroke.strokeWidth = 1.4f
        oval.set(-6f, -2f, 6f, 10f); c.drawArc(oval, 180f, 180f, false, stroke)
        // top cap
        fill.color = BRASS
        tmp.reset(); tmp.moveTo(-6.5f, 7f); tmp.quadTo(0f, 0.5f, 6.5f, 7f); tmp.lineTo(5f, 9f); tmp.lineTo(-5f, 9f); tmp.close()
        c.drawPath(tmp, fill); outline.strokeWidth = 1.3f; c.drawPath(tmp, outline)
        fill.color = BRASS_DARK; c.drawCircle(0f, 3.4f, 1.3f, fill)
        // glass globe with the flame
        oval.set(-6.8f, 8.5f, 6.8f, 24.5f)
        fill.color = Color.argb(255, 0xFF, 0xF0, 0xC0); c.drawOval(oval, fill)
        fill.shader = RadialGradient(0f, 17.5f, 7f, intArrayOf(Color.argb(255, 0xFF, 0xFF, 0xF0), Color.argb(230, 0xFF, 0xD8, 0x70), Color.argb(200, 0xFF, 0xB0, 0x40)), null, Shader.TileMode.CLAMP)
        c.drawOval(oval, fill); fill.shader = null
        fill.color = FLAME; oval.set(-2.4f, 13f - 3f * (fl - 1f) * 10f * 0.1f, 2.4f, 21f); c.drawOval(oval, fill)
        fill.color = FLAME_CORE; oval.set(-1.1f, 15.5f, 1.1f, 20.5f); c.drawOval(oval, fill)
        stroke.color = BRASS_DARK; stroke.strokeWidth = 1f
        c.drawLine(-4.4f, 9.5f, -4.8f, 23.5f, stroke); c.drawLine(4.4f, 9.5f, 4.8f, 23.5f, stroke)
        oval.set(-6.8f, 8.5f, 6.8f, 24.5f); outline.strokeWidth = 1.3f; c.drawOval(oval, outline)
        stroke.color = Color.WHITE; stroke.strokeWidth = 1.2f; stroke.alpha = 170
        c.drawLine(-3.6f, 12f, -3.8f, 18f, stroke); stroke.alpha = 255
        // base
        fill.color = BRASS; oval.set(-6.5f, 23.5f, 6.5f, 28.5f); c.drawRoundRect(oval, 2f, 2f, fill); c.drawRoundRect(oval, 2f, 2f, outline)
        fill.color = BRASS_LIGHT; oval.set(-4.5f, 24.3f, 1f, 25.4f); c.drawRect(oval, fill)
        outline.strokeWidth = OW
        c.restore()
        if (at == 1 || at == 2) {   // v10.114.5 his fist round the lantern's bail, drawn over it (the hand used to vanish)
            fill.shader = null; fill.color = SKIN
            oval.set(x - 4.8f, y - 4.6f, x + 4.8f, y + 4.2f); c.drawOval(oval, fill)
            outline.strokeWidth = 1.5f; c.drawOval(oval, outline); outline.strokeWidth = OW
            stroke.shader = null; stroke.color = SKIN_SHADE; stroke.strokeWidth = 0.8f
            c.drawLine(x - 2.6f, y + 0.6f, x + 2.6f, y + 0.6f, stroke)
        }
        c.restore()
    }

    /** The golden guard dome round him (cell shots; the full-screen dome is KaavalFx). */
    private fun dome(c: Canvas, rig: MonkeyRig, e: Float, t: Float) {
        c.save(); c.concat(rig.hips)
        val cx = 0f; val cy = -62f + if (riding) 10f else 0f
        val rx = (if (riding) 92f else 70f) * (0.6f + 0.4f * e); val ry = 104f * (0.6f + 0.4f * e)
        oval.set(cx - rx, cy - ry, cx + rx, cy + ry)
        fill.shader = RadialGradient(cx, cy, max(rx, ry), intArrayOf(Color.argb(0, 0xFF, 0xD8, 0x70), Color.argb((40 * e).toInt(), 0xFF, 0xD0, 0x60), Color.argb((110 * e).toInt(), 0xFF, 0xC8, 0x50)), floatArrayOf(0f, 0.75f, 1f), Shader.TileMode.CLAMP)
        c.drawOval(oval, fill); fill.shader = null
        stroke.shader = null; stroke.color = GOLD; stroke.strokeWidth = 2.6f; stroke.alpha = (230 * e).toInt(); c.drawOval(oval, stroke)
        stroke.color = Color.rgb(0xFF, 0xF2, 0xC0); stroke.strokeWidth = 1.2f; stroke.alpha = (180 * e).toInt()
        oval.set(cx - rx * 0.86f, cy - ry * 0.9f, cx + rx * 0.86f, cy + ry * 0.9f)
        c.drawArc(oval, 200f + 20f * sin(t), 60f, false, stroke)
        stroke.alpha = 255
        // sparkles running round the rim
        for (i in 0 until 8) {
            val a = t * 0.9f + i * 0.785f
            val sx = cx + cos(a) * rx; val sy = cy + sin(a) * ry
            val tw = 0.5f + 0.5f * sin(t * 5f + i * 1.7f)
            star(c, sx, sy, (2f + 2.5f * tw) * e, (220 * e * tw).toInt())
        }
        c.restore()
    }

    private fun star(c: Canvas, x: Float, y: Float, a: Float, alpha: Int) {
        fill.shader = null; fill.color = Color.rgb(0xFF, 0xF0, 0xB0); fill.alpha = alpha.coerceIn(0, 255)
        tmp.reset(); tmp.moveTo(x, y - a); tmp.lineTo(x + a * 0.3f, y - a * 0.3f); tmp.lineTo(x + a, y); tmp.lineTo(x + a * 0.3f, y + a * 0.3f)
        tmp.lineTo(x, y + a); tmp.lineTo(x - a * 0.3f, y + a * 0.3f); tmp.lineTo(x - a, y); tmp.lineTo(x - a * 0.3f, y - a * 0.3f); tmp.close()
        c.drawPath(tmp, fill); fill.alpha = 255
    }

    // ------------------------------------------------------------------ head

    override fun drawHeadBase(c: Canvas, p: Pose, t: Float) {
        if (kmode) return
        fill.shader = null; fill.color = SKIN_SHADE
        oval.set(-6f, -14f, 6f, 5f); c.drawRoundRect(oval, 4f, 4f, fill)
        fill.color = SKIN; oval.set(-5.4f, -14f, 5.4f, 3.5f); c.drawRoundRect(oval, 4f, 4f, fill)
        for (s in intArrayOf(-1, 1)) {
            fill.color = SKIN; oval.set(s * 27f - 4.5f, -43f, s * 27f + 4.5f, -31f); c.drawOval(oval, fill)
            outline.strokeWidth = 1.4f; c.drawOval(oval, outline); outline.strokeWidth = OW
            fill.color = GOLD; c.drawCircle(s * 27.4f, -30f, 1.7f, fill)   // small gold ear studs
        }
        fill.shader = faceShader; c.drawPath(faceOval, fill); fill.shader = null
        outline.strokeWidth = 2f; c.drawPath(faceOval, outline); outline.strokeWidth = OW
        // short black hair at the sides under the turban, thick sideburns
        fill.color = HAIR
        for (s in floatArrayOf(-1f, 1f)) {
            tmp.reset(); tmp.moveTo(s * 20f, -58f); tmp.quadTo(s * 28f, -54f, s * 28f, -42f); tmp.lineTo(s * 26f, -34f)
            tmp.quadTo(s * 23f, -36f, s * 22.5f, -44f); tmp.quadTo(s * 22f, -52f, s * 16f, -56f); tmp.close()
            c.drawPath(tmp, fill)
        }
        if (!on("turban")) {   // a neat side parting when the turban is off
            tmp.reset(); tmp.moveTo(-28f, -46f); tmp.cubicTo(-28f, -70f, 28f, -72f, 28f, -46f); tmp.quadTo(20f, -58f, 4f, -58f); tmp.quadTo(-14f, -58f, -28f, -46f); tmp.close()
            c.drawPath(tmp, fill); outline.strokeWidth = 1.5f; c.drawPath(tmp, outline); outline.strokeWidth = OW
        }
    }

    /** The watchman's turban: cream wraps with an indigo stripe, a knot at the front left. */
    override fun drawHeadExtras(c: Canvas, p: Pose, t: Float) {
        if (kmode) return
        if (!on("turban")) return
        tmp.reset(); tmp.moveTo(-29f, -46f)
        tmp.cubicTo(-33f, -66f, -24f, -86f, 0f, -87f)
        tmp.cubicTo(24f, -86f, 33f, -66f, 29f, -46f)
        tmp.quadTo(0f, -60f, -29f, -46f); tmp.close()
        fill.shader = null; fill.color = TURBAN; c.drawPath(tmp, fill)
        c.save(); c.clipPath(tmp)
        fill.color = TURBAN_SHADE; c.drawRect(-36f, -90f, -18f, -40f, fill)
        stroke.shader = null; stroke.color = TURBAN_SHADE; stroke.strokeWidth = 1.6f
        for (i in 0..3) { tmp2.reset(); tmp2.moveTo(-34f, -52f - i * 9f); tmp2.quadTo(0f, -68f - i * 7f, 34f, -60f - i * 9f); c.drawPath(tmp2, stroke) }
        stroke.color = INDIGO; stroke.strokeWidth = 3.4f
        tmp2.reset(); tmp2.moveTo(-34f, -62f); tmp2.quadTo(0f, -80f, 34f, -66f); c.drawPath(tmp2, stroke)
        c.restore()
        outline.strokeWidth = 2f; c.drawPath(tmp, outline)
        // the knot, front left
        fill.color = TURBAN; oval.set(-20f, -66f, -8f, -55f); c.drawOval(oval, fill); outline.strokeWidth = 1.4f; c.drawOval(oval, outline)
        stroke.color = TURBAN_SHADE; stroke.strokeWidth = 1.2f; c.drawLine(-17f, -63f, -11f, -58f, stroke)
        outline.strokeWidth = OW
    }

    override fun drawCheeks(c: Canvas, p: Pose) {
        if (kmode) return
        val a = (40 + 140 * p.blush.coerceIn(0f, 1f)).toInt()
        fill.shader = null; fill.color = Color.rgb(0xE0, 0x6A, 0x5A); fill.alpha = a
        oval.set(-23f, -28f, -13f, -22f); c.drawOval(oval, fill); oval.set(13f, -28f, 23f, -22f); c.drawOval(oval, fill)
        fill.alpha = 255
        if (p.kvWhistle > 0.3f) {   // puffed cheeks while he blows
            fill.color = SKIN_LIGHT; fill.alpha = 120
            c.drawCircle(-15f, -21f, 5f * p.kvWhistle, fill); c.drawCircle(15f, -21f, 5f * p.kvWhistle, fill)
            fill.alpha = 255
        }
    }

    /** Thick, bushy black brows. */
    override fun drawBrows(c: Canvas, p: Pose) {
        if (kmode) return
        fill.shader = null; fill.color = HAIR
        for (s in intArrayOf(-1, 1)) {
            c.save(); c.translate(s * 10.5f + p.lookX * 0.6f, -44f + p.browY * 0.7f); c.rotate(-s * (p.browAngle * 0.8f + 3f))
            tmp.reset(); tmp.moveTo(-6f * s, 1.4f); tmp.quadTo(0f, -3.4f, 6.4f * s, 0f); tmp.quadTo(1f * s, -0.6f, -6f * s, 1.4f); tmp.close()
            c.drawPath(tmp, fill)
            c.restore()
        }
    }

    /** Big, round, friendly boy's eyes: dark iris, two catch-lights, a strong upper lid, no lashes. */
    override fun drawEyes(c: Canvas, p: Pose) {
        if (kmode) return
        for (s in intArrayOf(-1, 1)) {
            val ex = s * 10.5f + p.lookX * 0.8f
            val ey = -34f + p.lookY * 0.8f
            if (p.eyesHappy > 0.5f || (s < 0 && p.wink > 0.5f)) {
                stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = 2.4f
                tmp.reset(); tmp.moveTo(ex - 5.5f, ey + 1.5f); tmp.quadTo(ex, ey - 5f, ex + 5.5f, ey + 1.5f); c.drawPath(tmp, stroke)
                continue
            }
            val ry = 6.6f * p.eyeOpen
            if (ry < 1.4f) {
                stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = 2.2f
                tmp.reset(); tmp.moveTo(ex - 5.5f, ey); tmp.quadTo(ex, ey + 2.4f, ex + 5.5f, ey); c.drawPath(tmp, stroke)
                continue
            }
            val rx = 5.4f
            fill.shader = null; fill.color = Color.WHITE
            oval.set(ex - rx, ey - ry, ex + rx, ey + ry); c.drawOval(oval, fill)
            fill.color = Color.rgb(0x4A, 0x2C, 0x18)
            val ir = rx * 0.78f
            oval.set(ex - ir, ey - ry * 0.8f, ex + ir, ey + ry * 0.9f); c.drawOval(oval, fill)
            fill.color = Color.rgb(0x12, 0x0A, 0x06); c.drawCircle(ex, ey + 0.5f, ir * 0.5f, fill)
            fill.color = Color.WHITE; c.drawCircle(ex + 1.6f, ey - ry * 0.36f, 1.9f, fill); c.drawCircle(ex - 1.5f, ey + ry * 0.4f, 0.8f, fill)
            stroke.shader = null; stroke.color = OUTLINE; stroke.strokeWidth = 2.3f
            oval.set(ex - rx - 0.3f, ey - ry - 0.3f, ex + rx + 0.3f, ey + ry + 0.3f); c.drawArc(oval, 200f, 140f, false, stroke)
        }
    }

    override fun drawNose(c: Canvas, p: Pose) {
        if (kmode) return
        stroke.shader = null; stroke.color = SKIN_SHADE; stroke.strokeWidth = 1.7f
        tmp.reset(); tmp.moveTo(p.lookX * 0.5f - 1.5f, -28f); tmp.quadTo(p.lookX * 0.5f + 2.6f, -25.5f, p.lookX * 0.5f + 0.5f, -24.2f)
        c.drawPath(tmp, stroke)
    }

    /** His mouth (a wide grin), then the big handlebar moustache over it, then the whistle when he blows. */
    override fun drawMouth(c: Canvas, p: Pose) {
        if (kmode) return
        val mx = p.lookX * 0.5f; val my = -14.5f
        val smile = p.mouthSmile.coerceIn(-1f, 1f)
        if (p.kvWhistle < 0.2f) {
            if (p.mouthOpen > 0.15f) {
                val hh = 1.5f + 6f * p.mouthOpen.coerceAtMost(1.2f); val w = 5f + 1.5f * max(0f, smile)
                tmp.reset(); tmp.moveTo(mx - w, my - smile); tmp.quadTo(mx, my + 0.6f, mx + w, my - smile)
                tmp.cubicTo(mx + w * 0.8f, my + hh, mx - w * 0.8f, my + hh, mx - w, my - smile); tmp.close()
                fill.shader = null; fill.color = Color.rgb(0x7E, 0x22, 0x26); c.drawPath(tmp, fill)
                fill.color = Color.WHITE; oval.set(mx - w * 0.7f, my - smile, mx + w * 0.7f, my - smile + 1.8f); c.drawRect(oval, fill)
                outline.strokeWidth = 1.4f; c.drawPath(tmp, outline); outline.strokeWidth = OW
            } else {
                stroke.shader = null; stroke.color = Color.rgb(0x6A, 0x30, 0x24); stroke.strokeWidth = 1.9f
                tmp.reset(); tmp.moveTo(mx - 5f, my - 1.6f * smile); tmp.quadTo(mx, my + 3.4f * smile, mx + 5f, my - 1.6f * smile); c.drawPath(tmp, stroke)
            }
        }
        moustache(c, p, mx)
        if (p.kvWhistle >= 0.2f) whistleInMouth(c, p, mx, my)
    }

    private fun moustache(c: Canvas, p: Pose, mx: Float) {
        val tw = p.kvTwirl.coerceIn(0f, 1f)
        val wig = 0.6f * sin(now * 2.4f)
        val y = -21.5f
        fill.shader = null; fill.color = HAIR
        for (s in floatArrayOf(-1f, 1f)) {
            val tipX = mx + s * (25f + 2f * tw); val tipY = y - 8f - 5f * tw + wig * s
            tmp.reset(); tmp.moveTo(mx, y - 3.2f)
            tmp.cubicTo(mx + s * 6f, y - 6.6f, mx + s * 13f, y - 6f, mx + s * 18f, y - 1.6f)
            tmp.cubicTo(mx + s * 20f, y + 1.4f, tipX + s * 1f, tipY + 6.5f, tipX, tipY)   // the curl up to the tip
            tmp.cubicTo(tipX - s * 2.6f, tipY + 1f, tipX - s * 3f, tipY + 3.5f, tipX - s * 1.6f, tipY + 5f)
            tmp.cubicTo(mx + s * 16f, y + 6f, mx + s * 7f, y + 5f, mx, y + 2.4f)
            tmp.close()
            c.drawPath(tmp, fill); outline.strokeWidth = 1.3f; c.drawPath(tmp, outline)
            // the curled tip
            stroke.shader = null; stroke.color = HAIR; stroke.strokeWidth = 2.2f
            oval.set(tipX - s * 3.6f - 2.4f, tipY - 1.2f, tipX - s * 3.6f + 2.4f, tipY + 3.6f)
            c.drawArc(oval, if (s > 0) 200f else -20f, if (s > 0) 230f else -230f, false, stroke)
            stroke.color = HAIR_SHINE; stroke.strokeWidth = 1f
            tmp.reset(); tmp.moveTo(mx + s * 3f, y - 2.4f); tmp.quadTo(mx + s * 10f, y - 3.4f, mx + s * 15f, y - 0.8f); c.drawPath(tmp, stroke)
        }
        outline.strokeWidth = OW
    }

    private fun whistleInMouth(c: Canvas, p: Pose, mx: Float, my: Float) {
        val e = p.kvWhistle.coerceIn(0f, 1f)
        c.save(); c.translate(mx + 2f, my - 0.5f); c.rotate(-8f)
        fill.shader = null; fill.color = BRASS; oval.set(-2f, -2.6f, 11f, 2.6f); c.drawRoundRect(oval, 2.2f, 2.2f, fill)
        outline.strokeWidth = 1.2f; c.drawRoundRect(oval, 2.2f, 2.2f, outline)
        fill.color = BRASS_DARK; c.drawCircle(6f, -0.6f, 1.3f, fill)
        fill.color = BRASS_LIGHT; oval.set(0f, -2f, 7f, -1f); c.drawRect(oval, fill)
        // sound rings out of the far end
        if (e > 0.55f) {
            stroke.shader = null; stroke.color = Color.rgb(0x5A, 0xA8, 0xFF); stroke.strokeWidth = 1.6f
            for (i in 0 until 3) {
                val ph = ((now * 2.4f + i / 3f) % 1f)
                val r = 5f + 18f * ph
                stroke.alpha = (230 * (1f - ph) * (e - 0.5f) * 2f).toInt().coerceIn(0, 255)
                oval.set(12f - r * 0.4f, -r, 12f + r * 1.2f, r); c.drawArc(oval, -50f, 100f, false, stroke)
            }
            stroke.alpha = 255
        }
        outline.strokeWidth = OW
        c.restore()
    }
}

/** Ear flicks and blinks for Vellai (pure functions of time, like DevilBlink). */
object DevilBlinkLite {
    fun closed(t: Float): Float { val c = ((t % 4.3f) + 4.3f) % 4.3f; return if (c < 0.14f) 1f else 0f }
    fun flick(t: Float): Float { val c = ((t % 3.1f) + 3.1f) % 3.1f; return if (c < 0.25f) sin(c / 0.25f * Math.PI.toFloat()) else 0f }
}

/** The edge-hide peek: his face on its side, the cream turban and the big moustache. */
object KaavalPeek : PeekFace("kaaval") {
    override fun drawFace(c: Canvas, wear: Wear?, s: State) {
        val tw = s.tw; val cy = s.cy
        val bob = if (s.peeking) sin(s.t * 6f) * 0.08f * tw else 0f
        fill(KaavalRenderer.SKIN); r.set(-0.4f * tw, cy - 0.46f * tw + bob, 0.44f * tw, cy + 0.44f * tw + bob); c.drawOval(r, paint)
        if (wear == null || wear.has("turban")) {
            fill(KaavalRenderer.TURBAN); r.set(-0.6f * tw, cy - 0.52f * tw + bob, -0.12f * tw, cy + 0.52f * tw + bob); c.drawOval(r, paint)
            fill(KaavalRenderer.INDIGO); r.set(-0.4f * tw, cy - 0.5f * tw + bob, -0.33f * tw, cy + 0.5f * tw + bob); c.drawRect(r, paint)
        }
        fill(KaavalRenderer.HAIR); r.set(0.2f * tw, cy - 0.34f * tw + bob, 0.3f * tw, cy + 0.34f * tw + bob); c.drawOval(r, paint)   // the moustache
        for (i in 0..1) {
            val y = eyeY(s, i) + bob
            fill(Color.rgb(0x2A, 0x18, 0x10)); c.drawCircle(0.06f * tw + s.look * 0.5f, y, if (s.blink) 0.02f * tw else 0.085f * tw, paint)
            if (!s.blink) { fill(Color.WHITE); c.drawCircle(0.03f * tw + s.look * 0.5f, y - 0.03f * tw, 0.025f * tw, paint) }
        }
    }
}
