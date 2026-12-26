package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.Gag
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.SprayHeartPower
import com.combo.monkeycompanion.brain.SprayMemePower
import com.combo.monkeycompanion.brain.SprayProposePower
import com.combo.monkeycompanion.brain.SprayTagPower
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.MonkeyRig
import com.combo.monkeycompanion.rig.PeekFace
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.rig.ZoeFx
import com.combo.monkeycompanion.rig.ZoePeek
import com.combo.monkeycompanion.rig.ZoeRenderer
import com.combo.monkeycompanion.speech.Lines
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * v10.114 Zoe (id "zoe"): an ORIGINAL chibi street artist girl with a spray can. A backwards teal cap over a dark bob
 * with a pink streak, a purple dotted bandana round her neck (pulled up over her nose when she sprays), a yellow
 * striped tee under paint-splashed denim dungaree shorts, striped knee socks and chunky red high-tops, a hip pouch with
 * two spare cans. Her power paints on the screen as if it were a wall: a big heart with a name in it (her signature),
 * a name or any text in bubble letters, a cheeky meme, and a "Will you be mine?" heart for proposals. The funny touch:
 * after the heart, the can sputters, she peeks into the nozzle and... PSSHT, pink face.
 *
 * Her right arm aims the can at the paint point (ZoeFx.nozzle), the can itself is drawn by [ZoeRenderer] from Pose.spCan /
 * spHue / spShake / spSpray / spPeek. All motion is a pure function of time (no frame-loop Random).
 */
object Zoe : Character("zoe") {
    override val peek: PeekFace get() = ZoePeek
    override val name: String get() = CharacterNames.SPRAY
    override val noun: String get() = "spray-paint artist"
    override val tagline: String get() = "Little street artist with a spray can. Double-tap: she paints a big heart on your screen. She can paint a name, a meme or a \"Will you be mine?\" on a friend's screen too!"
    override val locomotion = setOf(Locomotion.WALK)
    override val wardrobe = listOf(
        WardrobeItem("cap", "Backwards cap", defaultOn = true, note = "A teal cap worn backwards"),
        WardrobeItem("bandana", "Bandana", defaultOn = true, note = "A purple dotted bandana she pulls up as a paint mask"),
        WardrobeItem("pouch", "Paint pouch", defaultOn = true, note = "A hip pouch with two spare cans"),
    )
    override fun newRenderer() = ZoeRenderer()
    override val powers: List<Superpower> by lazy { listOf(SprayHeartPower, SprayProposePower, SprayTagPower, SprayMemePower) }
    override val signaturePower: Superpower get() = SprayHeartPower
    override val doubleTapTip: String get() = "Double-tap me… I'll paint a heart on your screen! 🎨💖"

    private val HELLO = listOf("Hey hey! I'm Zoe 🎨", "Hi! Got a wall for me? Your screen will do 😄", "Yo! Shake, shake, spray! 🎨✨")
    private val PAT = listOf("Hehe, careful, I'm a bit sticky 🎨", "Aww! Want a heart? 💖")
    private val TICKLE = listOf("Hahaha, stop, I'll spray the wrong way! 🤣", "Eek! Not the elbow, I'm painting! 😆")
    private val POKED = listOf("Huh? I was dreaming in colour 😴🌈", "*yawn* Five more minutes, then a mural 🎨")
    private val DANCE = listOf("Shake shake shake! 🎶", "Rattle rattle! 🎨", "Colour party! 🌈")
    private val RANDOM = listOf("Every wall wants a little colour 🌈", "Shake the can for ten seconds, that's the rule 🎨",
        "Pink, teal or yellow? Why not all three! 💖💙💛", "Want me to paint your friend's name on their screen? ✍️", "A heart says more than a text 💖")
    private val FALL = listOf("Whoaaa, my paint! 😱", "Eek! Don't drop the cans! 😵")
    private val LAND = listOf("Ta-da! Still clean… mostly 😅", "Landed! Now, where's my wall? 🎨")
    override val voice: LineVoice by lazy {
        SimpleVoice("spray-paint artist", mapOf(Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND, Lines.TAIL to TICKLE))
    }

    private fun ss(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
    private fun bell(a: Float, b: Float, x: Float): Float = if (x <= a || x >= b) 0f else sin((x - a) / (b - a) * PI.toFloat())
    private fun lerp(a: Float, b: Float, k: Float) = a + (b - a) * k

    /** The can's colours (Pose.spHue). */
    const val PINK = 0f
    const val RED = 1f
    const val YELLOW = 2f
    const val TEAL = 3f
    const val PURPLE = 4f

    fun arm(p: Pose, left: Boolean, tx: Float, ty: Float, elbowSide: Float, stretch: Float = 1f) = Veera.arm(p, left, tx, ty, elbowSide, stretch)

    private fun base(p: Pose, width: Float = 6f) {
        p.bodyX = 0f; p.squashX = 1f; p.squashY = 1f; p.headY = 0f
        p.legLSwing = width; p.legRSwing = width; p.legLLift = 0f; p.legRLift = 0f
        p.spinX = 1f; p.flipS = 0f; p.flipC = 1f
        p.spCan = 1f
    }

    /** Standing easy: the can held up by her right shoulder, the left hand on her hip, a little sway. */
    fun stand(p: Pose, t: Float) {
        base(p)
        p.bodyY = 0f
        arm(p, false, 30f, -53f + 1f * sin(t * 1.4f), -1f)
        arm(p, true, -27f, -24f, 1f)
        p.bodyRot = 1.4f * sin(t * 1.2f); p.headRot = -2.5f * sin(t * 1.2f + 0.7f)
        p.mouthSmile = 0.85f
    }

    /** The rattle: the can shaken hard up and down beside her, the head bobbing along. [e] = how hard. */
    fun shake(p: Pose, t: Float, e: Float = 1f) {
        base(p)
        val b = sin(t * 24f)
        arm(p, false, 31f, -54f + 7f * e * b, -1f)
        arm(p, true, -27f, -24f, 1f)
        p.spShake = e
        p.bodyY = 1f * e * abs(b); p.headRot = 3f * e * sin(t * 12f); p.bodyRot = -2f
        p.eyesHappy = 0f; p.mouthSmile = 1f; p.mouthOpen = 0.12f
        p.lookX = 3f; p.lookY = -1f
    }

    /**
     * Aiming the can at a screen point given in art units ([ax], [ay], ZoeFx.nozzle), assuming she stands near the
     * middle at the bottom of a phone screen: the right arm reaches toward it, the head and eyes follow it.
     */
    /** Where she stands across the screen (0..1), so her arm aims the right way at the painting. */
    @Volatile var standX = 0.5f
    fun aim(p: Pose, ax: Float, ay: Float, spray: Float, t: Float, standX: Float = this.standX) {
        base(p, 9f)
        val X = 0.5f + 0.4f * ax - standX; val Y = 0.68f + 0.4f * ay - 1.8f
        // always reach out to her right side (the can never crosses her face), a little flatter than the true line
        var ux = X; var uy = Y * 0.75f
        val d = hypot(ux, uy).coerceAtLeast(0.01f); ux /= d; uy /= d
        if (ux < 0.45f) { ux = 0.45f; uy = -0.89f }
        val sx = MonkeyRig.SHOULDER_X; val sy = MonkeyRig.SHOULDER_Y
        val reach = 34f
        arm(p, false, sx + ux * reach, sy + uy * reach, -1f)
        arm(p, true, -26f, -30f, 1f)
        p.spSpray = spray
        p.spMask = 1f
        p.bodyRot = -4f * ux; p.headRot = 6f * ux
        p.lookX = 5f * ux; p.lookY = -5f
        p.bodyY = 1f + 0.6f * sin(t * 9f) * spray
        p.legRLift = 0f
        p.eyeOpen = 1.05f; p.mouthSmile = 0.6f
        p.browAngle = 3f
    }

    /** Admiring her work: a step back, the can down, a thumbs up with the left hand. */
    fun admire(p: Pose, t: Float, e: Float = 1f) {
        base(p, 7f)
        arm(p, false, 26f, -30f, 1f)
        arm(p, true, -30f, -62f, -1f)
        p.pfPoint = e   // the thumb up (shared "one finger up" slot)
        p.eyesHappy = e; p.mouthSmile = 1f; p.mouthOpen = 0.25f * e
        p.headRot = -5f; p.bodyRot = 2f; p.lookY = -4f
        p.spMask = 0f
    }

    /** Blowing on the nozzle like a cowboy's pistol, a wink. */
    fun blow(p: Pose, t: Float, e: Float = 1f) {
        base(p)
        arm(p, false, 17f, -62f, -1f)
        arm(p, true, -27f, -24f, 1f)
        p.mouthOpen = 0.25f; p.mouthSmile = -0.2f; p.lookX = 3f; p.lookY = -2f
        p.wink = if (e > 0.5f) 1f else 0f; p.headRot = 4f
    }

    /** The idle cycle: stand, a rattle, a tiny practice spray into the air, blow on the nozzle, back to standing. */
    const val IDLE_SECS = 16f
    fun idle(p: Pose, t: Float) {
        val c = ((t % IDLE_SECS) + IDLE_SECS) % IDLE_SECS
        when {
            c < 5f -> stand(p, t)
            c < 6.4f -> shake(p, t, bell(5f, 6.4f, c).coerceAtMost(0.8f) / 0.8f)
            c < 8.2f -> {   // a puff of paint into the air: a little star
                aim(p, 0.9f, 0.9f, bell(6.8f, 7.8f, c), t); p.spMask = 0f
                p.spHue = TEAL; p.eyesHappy = if (c > 7.8f) 1f else 0f
            }
            c < 9.6f -> blow(p, t, 1f)
            else -> stand(p, t)
        }
        if (c !in 6.4f..8.2f) p.spHue = PINK
        if (c < 5f || c >= 9.6f) casualFeet(p, t, c)
    }

    /** v10.114.2 her own idle legs: a casual street-artist slouch, the weight on her left leg, the right foot out and
     *  relaxed, now and then tapping to a beat only she hears (never Natya's dancer stance). */
    fun casualFeet(p: Pose, t: Float, c: Float) {
        p.legLSwing = 3f; p.legRSwing = 13f
        p.bodyX -= 2f; p.bodyRot -= 1.5f
        val tap = if (c >= 10.5f && c < 13.5f) kotlin.math.max(0f, sin((c - 10.5f) * 2f * PI.toFloat() * 2f)) else 0f
        p.legRLift += 1.8f * tap
    }

    /** Talking: the can in one hand, the other one talking with open fingers. */
    fun talk(p: Pose, t: Float) {
        stand(p, t)
        arm(p, true, -30f + 3f * sin(t * 3.2f), -46f + 5f * sin(t * 4.4f), -1f)
        p.headRot = 4f * sin(t * 2.3f)
    }

    /** Her dance: the can as a maraca, a hip bounce, a step side to side. */
    fun dance(p: Pose, t: Float) {
        base(p, 8f)
        val b = sin(t * 7f)
        p.bodyY = 3f * abs(b); p.bodyX = 4f * sin(t * 3.5f)
        arm(p, false, 30f, -70f + 6f * sin(t * 14f), -1f)
        arm(p, true, -30f + 4f * sin(t * 3.5f), -40f + 6f * cos(t * 7f), -1f)
        p.spShake = 0.8f
        p.headRot = 6f * sin(t * 3.5f); p.bodyRot = -4f * sin(t * 3.5f)
        p.legLLift = 6f * maxOf(0f, sin(t * 3.5f)); p.legRLift = 6f * maxOf(0f, -sin(t * 3.5f))
        p.eyesHappy = 1f; p.mouthSmile = 1f; p.mouthOpen = 0.3f
    }

    /** A wave hello with the can hand (spraying a tiny heart puff into the air at the top). */
    fun hello(p: Pose, st: Float, t: Float) {
        stand(p, t)
        arm(p, true, -34f + 6f * sin(st * 10f), -78f, -1f)
        p.eyesHappy = 1f; p.mouthOpen = 0.3f; p.mouthSmile = 1f
    }

    // ------------------------------------------------------------------ the paintings

    private val noz = FloatArray(2)

    /**
     * Painting [kind] with progress [u] (0..1): she aims at ZoeFx.nozzle and sprays; the can's colour follows the stroke
     * being painted (pink for the heart, white or yellow for the letters, and so on).
     */
    fun paint(p: Pose, kind: Int, text: String, u: Float, t: Float) {
        ZoeFx.nozzle(kind, text, u, noz)
        val start = ss(0f, 0.03f, u); val end = 1f - ss(0.97f, 1f, u)
        aim(p, noz[0], noz[1], start * end, t)
        p.spHue = hueFor(kind, u)
    }

    /** The can's colour while painting [kind] at progress [u] (the stroke being painted). */
    fun hueFor(kind: Int, u: Float): Float = when (kind) {
        ZoeFx.HEART -> if (u < 0.5f) PINK else if (u < 0.78f) PURPLE else YELLOW
        ZoeFx.PROPOSE -> if (u < 0.38f) RED else PINK
        ZoeFx.TAG -> if (u < 0.14f) YELLOW else TEAL
        else -> if (u < 0.5f) YELLOW else TEAL
    }

    /** The heart's timeline (power "sprayheart", CHARGE [k] 0..1). */
    const val HEART_SECS = 10f
    const val H_PAINT0 = 0.08f
    const val H_PAINT1 = 0.58f
    const val H_PSST = 0.8f
    /** The paint progress of the wall art at power [k]: 0..1 while she paints, then the drips run on to 1.4. */
    fun heartU(k: Float) = if (k < H_PAINT0) 0f else if (k < H_PAINT1) (k - H_PAINT0) / (H_PAINT1 - H_PAINT0) else 1f + 0.4f * ss(H_PAINT1, 0.85f, k)

    fun sprayHeart(p: Pose, k: Float, t: Float, text: String = "") {
        when {
            k < H_PAINT0 -> { shake(p, t); p.spMask = ss(0.05f, H_PAINT0, k) }
            k < H_PAINT1 -> paint(p, ZoeFx.HEART, text, heartU(k), t)
            k < 0.67f -> { admire(p, t, ss(H_PAINT1, 0.61f, k)); p.spHue = YELLOW }
            k < 0.73f -> {   // one more touch? she shakes it, it only sputters, she frowns at it
                shake(p, t, 0.7f); p.spHue = YELLOW
                p.spSpray = 0.25f * bell(0.705f, 0.725f, k); p.mouthSmile = -0.2f; p.browAngle = -4f; p.lookX = 4f; p.lookY = -3f
            }
            k < H_PSST -> {   // she turns the can round and peeks right into the nozzle…
                val q = ss(0.73f, 0.77f, k)
                stand(p, t); p.spHue = YELLOW
                arm(p, false, lerp(30f, 22f, q), lerp(-53f, -70f, q), -1f)
                p.spPeek = q; p.eyeOpen = lerp(1f, 0.55f, q); p.wink = if (q > 0.6f) 1f else 0f
                p.headRot = 6f * q; p.lookX = 4f * q; p.lookY = -3f * q; p.mouthSmile = 0f; p.mouthOpen = 0.08f
            }
            k < 0.84f -> {   // PSSHT! paint right in her face, she freezes
                stand(p, t); p.spHue = YELLOW
                arm(p, false, 22f, -70f, -1f)
                p.spPeek = 1f; p.spSpray = bell(H_PSST - 0.002f, 0.83f, k)
                p.spFace = ss(H_PSST, 0.81f, k)
                p.headRot = -8f * ss(H_PSST, 0.81f, k); p.headY = -2f
                p.eyeOpen = 1.2f; p.mouthOpen = 0.5f; p.mouthSmile = -0.3f
                p.squashY = 1f + 0.04f * bell(H_PSST, 0.83f, k)
            }
            k < 0.9f -> {   // frozen, a pink face, two blinks
                stand(p, t); p.spHue = YELLOW
                arm(p, false, 24f, -40f, 1f)
                p.spFace = 1f; p.mouthOpen = 0.1f; p.mouthSmile = -0.5f
                val b = (k - 0.84f) / 0.06f
                p.eyeOpen = if ((b in 0.3f..0.38f) || (b in 0.62f..0.7f)) 0.05f else 1.15f
                p.headRot = -4f
            }
            k < 0.97f -> {   // wiping it off with her arm
                val q = (k - 0.9f) / 0.07f
                stand(p, t); p.spHue = YELLOW
                arm(p, false, 24f, -40f, 1f)
                arm(p, true, lerp(-26f, 22f, (0.5f + 0.5f * sin(q * PI.toFloat() * 3f - PI.toFloat() / 2f))), -74f, -1f, 1.1f)
                p.spFace = lerp(1f, 0.3f, ss(0f, 1f, q)); p.eyeOpen = 0.2f; p.mouthSmile = -0.2f; p.headRot = -6f * sin(q * 9f)
            }
            else -> {   // a giggle and a shrug, a smudge of pink left on her cheek
                stand(p, t); p.spHue = YELLOW
                val q = (k - 0.97f) / 0.03f
                arm(p, true, -30f, -48f, -1f); arm(p, false, 30f, -48f, 1f)
                p.spFace = 0.3f; p.eyesHappy = 1f; p.mouthOpen = 0.45f; p.mouthSmile = 1f
                p.bodyY = -1.5f * bell(0f, 1f, q); p.headRot = 6f
            }
        }
    }

    /** The proposal (power "propose", CHARGE [k] 0..1): the heart and "Will you be mine?", then down on one knee. */
    const val PROPOSE_SECS = 13f
    const val P_PAINT0 = 0.06f
    const val P_PAINT1 = 0.8f
    fun proposeU(k: Float) = if (k < P_PAINT0) 0f else if (k < P_PAINT1) (k - P_PAINT0) / (P_PAINT1 - P_PAINT0) else 1f + 0.4f * ss(P_PAINT1, 0.95f, k)
    fun propose(p: Pose, k: Float, t: Float) {
        when {
            k < P_PAINT0 -> { shake(p, t); p.spHue = RED; p.spMask = ss(0.03f, P_PAINT0, k) }
            k < P_PAINT1 -> paint(p, ZoeFx.PROPOSE, "", proposeU(k), t)
            else -> {   // down on one knee, the can held up to the heart in both hands, shy and blushing
                val q = ss(P_PAINT1, 0.86f, k)
                base(p, 8f)
                p.spKneel = q; p.bodyY = 17f * q; p.legRSwing = 8f + 14f * q
                arm(p, false, lerp(26f, 8f, q), lerp(-30f, -60f, q), -1f)
                arm(p, true, lerp(-26f, -4f, q), lerp(-30f, -54f, q), -1f)
                p.spHue = PINK
                p.blush = q; p.eyesHappy = if (k > 0.9f) 1f else 0f; p.mouthSmile = 1f; p.mouthOpen = 0.12f
                p.lookY = -6f; p.headRot = -6f * q + 2f * sin(t * 2f); p.hearts = ss(0.86f, 0.9f, k)
            }
        }
    }

    /** A name or any text (power "spraytag"). */
    const val TAG_SECS = 8f
    fun tagU(k: Float) = if (k < 0.08f) 0f else if (k < 0.84f) (k - 0.08f) / 0.76f else 1f + 0.4f * ss(0.84f, 1f, k)
    fun sprayTag(p: Pose, k: Float, t: Float, text: String = "") {
        when {
            k < 0.08f -> { shake(p, t); p.spHue = YELLOW; p.spMask = ss(0.04f, 0.08f, k) }
            k < 0.84f -> paint(p, ZoeFx.TAG, text, tagU(k), t)
            else -> { blow(p, t, 1f); p.spHue = TEAL }
        }
    }

    /** A cheeky meme (power "spraymeme"): then shades on, arms folded, a smirk. */
    const val MEME_SECS = 9f
    fun memeU(k: Float) = if (k < 0.08f) 0f else if (k < 0.82f) (k - 0.08f) / 0.74f else 1f + 0.4f * ss(0.82f, 1f, k)
    fun sprayMeme(p: Pose, k: Float, t: Float, text: String = "") {
        when {
            k < 0.08f -> { shake(p, t); p.spHue = YELLOW; p.spMask = ss(0.04f, 0.08f, k) }
            k < 0.82f -> paint(p, ZoeFx.MEME, text, memeU(k), t)
            else -> {
                val q = ss(0.82f, 0.88f, k)
                base(p, 9f)
                arm(p, false, lerp(24f, -6f, q), lerp(-56f, -40f, q), 1f)
                arm(p, true, lerp(-26f, 6f, q), lerp(-28f, -36f, q), 1f)
                p.spShades = ss(0.86f, 0.9f, k); p.spHue = TEAL
                p.mouthSmile = 0.7f; p.headRot = -5f; p.bodyRot = 2f; p.lookX = -2f
            }
        }
    }

    /** The swipe: the can held out behind her, spraying backwards, pushing her along (a rainbow trail). [e] 0..1. */
    fun jet(p: Pose, t: Float, e: Float) {
        base(p, 4f)
        arm(p, false, 44f, -40f, 1f)
        arm(p, true, -34f, -62f, -1f)
        p.spJet = e; p.spSpray = e; p.spHue = PINK
        p.bodyRot = -10f * e; p.headRot = -6f * e
        p.legLLift = 8f * e; p.bodyY = -3f * e
        p.eyesHappy = 1f; p.mouthOpen = 0.4f; p.mouthSmile = 1f
    }

    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.tailRot = 0f; p.tailSway = 0f; p.earWiggle = 0f; p.surf = 0f; p.skate = 0f
        p.cape = 0f; p.jets = 0f; p.staffGlow = 0f; p.frizz = 0f; p.visor = 0f; p.wand = 0f; p.rabbit = 0f; p.hat = 0f; p.staff = 0f
        p.dvSpell = 0f; p.dvAura = 0f; p.dvSmoke = 0f; p.dvPortal = 0f; p.dvClone = 0f; p.surfSpray = 0f; p.dvFire = 0f; p.hmHatTip = 0f; p.clones = 0f
        p.spCan = 1f; p.spShake = 0f; p.spSpray = 0f; p.spMask = 0f; p.spFace = 0f; p.spPeek = 0f; p.spKneel = 0f; p.spJet = 0f; p.spShades = 0f; p.pfPoint = 0f
        p.armStretch = 1f
        val shut = DevilBlink.closed(t + 0.4f)
        if (shut > 0f && p.eyesHappy < 0.5f) p.eyeOpen = minOf(p.eyeOpen, 1f - shut)
        when (s) {
            MonkeyState.DANCE -> dance(p, t)
            MonkeyState.WAVE -> hello(p, st, t)
            MonkeyState.POWER -> power(p, t, st, c)
            MonkeyState.WALK -> {   // v10.114.5: feet stay apart and just step (the shared swing crossed them like a dancer's)
                p.legLSwing = 7f + 0.3f * p.legLSwing; p.legRSwing = 7f + 0.3f * p.legRSwing
                arm(p, false, 24f, -34f, 1f)
            }
            MonkeyState.IDLE -> idle(p, t)
            MonkeyState.TALKING -> talk(p, t)
            MonkeyState.SLEEP, MonkeyState.HIDDEN, MonkeyState.FALLING, MonkeyState.DRAGGED -> p.spCan = 0f
            else -> { p.legLSwing += 4f; p.legRSwing += 4f }
        }
    }

    private fun power(p: Pose, t: Float, st: Float, c: AnimContext) {
        val k = c.powerK
        when (c.power?.id) {
            "sprayheart" -> sprayHeart(p, k, t)
            "propose" -> propose(p, k, t)
            "spraytag" -> sprayTag(p, k, t)
            "spraymeme" -> sprayMeme(p, k, t)
            else -> Unit
        }
    }

    override fun mapAction(a: BodyAction, w: Wear): BodyAction? = when (a) {
        BodyAction.CLIMB -> BodyAction.JUMP
        else -> super.mapAction(a, w)
    }
    override fun mapGag(g: Gag, w: Wear): Gag = when (g) {
        Gag.TAIL_HIDE -> Gag.FAKE_SLEEP
        else -> g
    }

    override fun identity(screen: String) = """
You ARE ${CharacterNames.SPRAY}: a cheerful little street artist who lives on your human's $screen (inside the PopPal app). You paint with spray cans, and the screen is your wall. You wear a backwards teal cap, a purple dotted bandana, a yellow striped tee under paint-splashed denim dungaree shorts, striped knee socks and red high-tops.
You are an original character. When introducing yourself, say you are ${CharacterNames.SPRAY}.
Personality: creative, playful, warm and a bit messy; you love colour, hearts, bubble letters and making people smile. You can paint a heart, a name, a funny meme or a "Will you be mine?" on a friend's screen. You only ever paint on the PopPal screen, never on real walls.
Speak in clear, simple English.
"""

    override fun body(w: Wear, compact: Boolean) = if (compact) """
You are a cute little street-artist girl with a spray can. Put ONE tag in square brackets to move: [dance] [jump] [wave] [giggle] [angry] [sleep] [hide] [spin] [think] [happy] [sad] [power].
Example:
Human: hi
${CharacterNames.SPRAY}: [wave] Hey hey! Want a heart on your screen? 🎨""" else """
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your body. ${heroTags("you walk and paint, you don't climb")}
[wave] = a wave with your spray can. [dance] = shake your can like a maraca.
Superpower: [power] = a spray painting on the screen (a big heart with a name, a name in bubble letters, a cheeky meme, a "Will you be mine?" heart).
${w.describe()}
When your human asks you to move, DO it with the tag and say something fun in character.
"""

    @Suppress("unused") private fun unusedAtan(y: Float, x: Float) = atan2(y, x) + cos(0f)
}
