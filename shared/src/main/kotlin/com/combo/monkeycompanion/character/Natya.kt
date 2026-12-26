package com.combo.monkeycompanion.character

import com.combo.monkeycompanion.ai.BodyAction
import com.combo.monkeycompanion.brain.FilmiStarPower
import com.combo.monkeycompanion.brain.Gag
import com.combo.monkeycompanion.brain.MirrorClonesPower
import com.combo.monkeycompanion.brain.RainDancePower
import com.combo.monkeycompanion.brain.SilkPopPower
import com.combo.monkeycompanion.brain.GhungrooStompPower
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.NatyaShowPower
import com.combo.monkeycompanion.brain.NatyaTwirlPower
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.MonkeyRig
import com.combo.monkeycompanion.rig.NatyaPeek
import com.combo.monkeycompanion.rig.NatyaRenderer
import com.combo.monkeycompanion.rig.PeekFace
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.speech.Lines
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * v10.105 Natya (id "natya"): an ORIGINAL chibi classical dancer girl (Bharatanatyam style) in a peacock-teal and
 * coral silk costume with gold borders, a flower bun, a forehead jewel and ghungroo bells on her ankles. When music
 * plays on the phone she dances: half-sitting stance, stamps, mudras, eye and neck moves, a reach, a leg lift, a twirl,
 * all as one smooth eight-pose loop. When she says hello (the app opens, she comes on screen) she does a tiny bow
 * with her palms together. Fixed powers: filmi star switch (main: a flash, her costume turns into a sparkly western outfit, a crazy dance, and back), stage show, ghungroo stomp, twirl. All motion is a pure function of
 * time (no frame-loop Random).
 */
object Natya : Character("natya") {
    override val peek: PeekFace get() = NatyaPeek
    override val name: String get() = CharacterNames.DANCER
    override val noun: String get() = "dancer girl"
    override val tagline: String get() = "Little classical dancer with ankle bells. Dances when your music plays, bows hello. Double-tap: costume change and a crazy dance!"
    override val locomotion = setOf(Locomotion.WALK)
    override val wardrobe = listOf(
        WardrobeItem("bun", "Flower bun", defaultOn = true, note = "Orange and white flowers round her hair bun"),
        WardrobeItem("chutti", "Forehead jewel", defaultOn = true, note = "Gold jewel on her parting, sun and moon hair discs"),
        WardrobeItem("ghungroo", "Ankle bells", defaultOn = true, note = "Rows of tiny gold ghungroo bells on her ankles"),
    )
    override fun newRenderer() = NatyaRenderer()
    override val powers: List<Superpower> by lazy { listOf(FilmiStarPower, SilkPopPower, MirrorClonesPower, RainDancePower, NatyaShowPower, GhungrooStompPower, NatyaTwirlPower) }
    override val signaturePower: Superpower get() = FilmiStarPower
    override val doubleTapTip: String get() = "Double-tap me… watch my costume change! ✨💃"

    private val HELLO = listOf("Vanakkam! 🙏 I'm Natya 💃", "Hello hello! *tiny bow* 🙏✨", "Namaste! Shall we dance today? 💃")
    private val PAT = listOf("Hehe, careful, my bun! 🌼", "Aww! *does a happy little twirl* 💫")
    private val TICKLE = listOf("Hahaha, my bells are jingling! 🔔😆", "Stop stop, I'll lose my rhythm! 🤣")
    private val POKED = listOf("Huh? I was dreaming of a big stage 😴", "*yawn* Five more minutes, then practice 💃")
    private val DANCE = listOf("Tha ka dhi mi! 💃", "Feel the rhythm! 🎶", "Ghungroo on, let's go! 🔔")
    private val RANDOM = listOf("Play a song, I'll dance to it! 🎶", "My bells are named Chalak and Chalak. Twins 🔔",
        "Practice, practice, practice! 💃", "Did you know eyes can dance too? Watch 👀", "Every step tells a little story ✨")
    private val FALL = listOf("Whoaaa, that's not a dance move! 😱", "Eek! Wrong step! 😵")
    private val LAND = listOf("And… pose! 💃", "Landed on the beat 😎🔔")
    override val voice: LineVoice by lazy {
        SimpleVoice("dancer girl", mapOf(Lines.HELLO to HELLO, Lines.PAT to PAT, Lines.TICKLE to TICKLE, Lines.POKED_AWAKE to POKED,
            Lines.DANCE to DANCE, Lines.RANDOM to RANDOM, Lines.FALL to FALL, Lines.LAND to LAND, Lines.TAIL to TICKLE))
    }

    private fun ss(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
    private fun bell(a: Float, b: Float, x: Float): Float = if (x <= a || x >= b) 0f else sin((x - a) / (b - a) * PI.toFloat())

    /** One dance pose: wrist targets in hips space, elbow side (+1 out/up, -1 down), mudras, stance, head and eyes. */
    class Key(
        val lx: Float, val ly: Float, val rx: Float, val ry: Float, val le: Float, val re: Float,
        val ml: Float, val mr: Float, val depth: Float,
        val outL: Float = 4f, val outR: Float = 4f, val liftL: Float = 0f, val liftR: Float = 0f,
        val rot: Float = 0f, val head: Float = 0f, val lookX: Float = 0f, val lookY: Float = 0f, val happy: Float = 0f,
        val stamp: Boolean = false, val spin: Boolean = false, val attami: Boolean = false, val bx: Float = 0f,
        /** Snap into this pose (robot / popping): almost no blend. */ val snap: Boolean = false,
        /** Side glide: the body slides from +glide to -glide while the feet take turns on their toes. */ val glide: Float = 0f,
        val spins: Int = 1,
    )

    /** The eight-pose loop. */
    val ROUTINE = listOf(
        Key(-56f, -54f, 56f, -54f, -1f, -1f, 1f, 1f, 15f, stamp = true),                                                   // natyarambhe
        Key(-20f, -16f, 54f, -92f, 1f, -1f, 0f, 1f, 9f, rot = -5f, head = 7f, lookX = 4f, lookY = -3f),                    // reach up right
        Key(-54f, -92f, 20f, -16f, -1f, 1f, 1f, 0f, 9f, rot = 5f, head = -7f, lookX = -4f, lookY = -3f),                   // reach up left
        Key(-44f, -92f, 44f, -92f, -1f, -1f, 2f, 2f, 3f, happy = 1f),                                                      // lotus bloom
        Key(-56f, -54f, 56f, -54f, -1f, -1f, 1f, 1f, 15f, attami = true),                                                   // eyes + neck
        Key(-58f, -32f, 4f, -42f, -1f, 1f, 1f, 2f, 12f, outL = 22f, rot = 4f, lookX = -5f, stamp = true),                   // side lunge, pointing
        Key(-54f, -62f, 50f, -76f, -1f, -1f, 1f, 1f, 4f, outR = 12f, liftR = 13f, rot = -4f, head = -6f, lookX = 3f),       // leg lift
        Key(-52f, -60f, 52f, -60f, -1f, -1f, 2f, 2f, 2f, spin = true, happy = 1f),                                         // twirl
    )
    const val KEY_SECS = 1.05f
    const val BLEND = 0.36f
    val LOOP_SECS get() = KEY_SECS * ROUTINE.size

    /** The filmi star switch's western dance: nine fast, big moves (disco points, jazz hands, star jumps, knee pops, a hair-flip spin). */
    val WESTERN = listOf(
        Key(-20f, -16f, 54f, -96f, 1f, -1f, 0f, 1f, 2f, outL = 10f, outR = 10f, rot = -8f, head = 6f, lookX = 4f, lookY = -3f, bx = 4f),   // disco point up right
        Key(-54f, -96f, 20f, -16f, -1f, 1f, 1f, 0f, 2f, outL = 10f, outR = 10f, rot = 8f, head = -6f, lookX = -4f, lookY = -3f, bx = -4f), // disco point up left
        Key(-58f, -70f, 58f, -70f, -1f, -1f, 2f, 2f, 7f, outL = 14f, outR = 14f, happy = 1f),                                             // jazz hands
        Key(-34f, -96f, 26f, -98f, -1f, -1f, 2f, 2f, 3f, outL = 12f, outR = 12f, rot = 10f, bx = 5f),                                     // arms wave overhead
        Key(-26f, -98f, 34f, -96f, -1f, -1f, 2f, 2f, 3f, outL = 12f, outR = 12f, rot = -10f, bx = -5f),
        Key(-58f, -86f, 58f, -86f, -1f, -1f, 2f, 2f, -16f, outL = 24f, outR = 24f, happy = 1f),                                           // star jump
        Key(-30f, -60f, 34f, -44f, 1f, 1f, 0f, 0f, 4f, outL = 6f, liftL = 13f, rot = 5f, bx = -3f),                                       // knee pop left
        Key(-34f, -44f, 30f, -60f, 1f, 1f, 0f, 0f, 4f, outR = 6f, liftR = 13f, rot = -5f, bx = 3f),                                       // knee pop right
        Key(-56f, -66f, 56f, -66f, -1f, -1f, 2f, 2f, 1f, outL = 8f, outR = 8f, spin = true, happy = 1f),                                  // hair-flip spin
    )
    const val WEST_SECS = 0.45f
    const val WEST_BLEND = 0.18f

    /** The second half of the star switch, with sunglasses on: a pop street dance (side glides, a toe stand, robot pops, a double spin). */
    val POP = listOf(
        Key(-30f, -30f, 30f, -30f, 1f, 1f, 0f, 0f, 2f, outL = 6f, outR = 6f, glide = 12f, lookX = 4f),                                     // glide one way
        Key(-30f, -30f, 30f, -30f, 1f, 1f, 0f, 0f, 2f, outL = 6f, outR = 6f, glide = -12f, lookX = -4f),                                   // and back
        Key(-22f, -16f, 50f, -98f, 1f, -1f, 0f, 1f, -7f, outL = 1f, outR = 1f, head = 8f, lookY = -3f),                                    // toe stand, pointing up
        Key(-46f, -48f, 26f, -74f, 1f, 1f, 1f, 1f, 3f, outL = 8f, outR = 8f, head = -8f, snap = true),                                     // robot pops
        Key(-26f, -74f, 46f, -48f, 1f, 1f, 1f, 1f, 3f, outL = 8f, outR = 8f, head = 8f, snap = true),
        Key(-44f, -30f, 44f, -66f, 1f, 1f, 1f, 1f, 3f, outL = 8f, outR = 8f, head = 0f, lookX = 5f, snap = true),
        Key(-56f, -62f, 56f, -62f, -1f, -1f, 2f, 2f, 1f, outL = 5f, outR = 5f, spin = true, spins = 2, happy = 1f),                       // double spin
        Key(-22f, -16f, 50f, -98f, 1f, -1f, 0f, 1f, -7f, outL = 1f, outR = 1f, head = 8f, lookY = -3f, rot = -4f),                         // freeze on her toes
    )
    const val POP_SECS = 0.42f

    /** Silk pop: the same street style in her classical silk, with a lean each way and a freeze to finish. */
    val SILK_POP = listOf(
        Key(-30f, -30f, 30f, -30f, 1f, 1f, 0f, 0f, 2f, outL = 6f, outR = 6f, glide = 12f, lookX = 4f),                                     // glide one way
        Key(-30f, -30f, 30f, -30f, 1f, 1f, 0f, 0f, 2f, outL = 6f, outR = 6f, glide = -12f, lookX = -4f),                                   // and back
        Key(-22f, -16f, 50f, -98f, 1f, -1f, 0f, 1f, -7f, outL = 1f, outR = 1f, head = 8f, lookY = -3f),                                    // up on her toes, pointing up
        Key(-50f, -40f, 18f, -20f, -1f, 1f, 1f, 0f, 3f, outL = 4f, outR = 16f, rot = -14f, head = 10f, bx = -6f),                          // lean one way
        Key(-18f, -20f, 50f, -40f, 1f, -1f, 0f, 1f, 3f, outL = 16f, outR = 4f, rot = 14f, head = -10f, bx = 6f),                           // and the other
        Key(-46f, -48f, 26f, -74f, 1f, 1f, 1f, 1f, 3f, outL = 8f, outR = 8f, head = -8f, snap = true),                                     // robot pops
        Key(-26f, -74f, 46f, -48f, 1f, 1f, 1f, 1f, 3f, outL = 8f, outR = 8f, head = 8f, snap = true),
        Key(-44f, -30f, 44f, -66f, 1f, 1f, 1f, 1f, 3f, outL = 8f, outR = 8f, lookX = 5f, snap = true),
        Key(-56f, -62f, 56f, -62f, -1f, -1f, 2f, 2f, 1f, outL = 5f, outR = 5f, spin = true, spins = 2, happy = 1f),                       // quick double spin
        Key(-22f, -16f, 50f, -98f, 1f, -1f, 0f, 1f, -7f, outL = 1f, outR = 1f, head = 8f, lookY = -3f, rot = -4f, snap = true),            // freeze on her toes
    )
    const val SILK_POP_SECS = 6.2f
    /** The star switch's phases (fraction of its CHARGE): the costume flips to western at [SWAP_IN], shades go on at
     *  [SHADES_ON] (the pop street dance), and it flips back at [SWAP_OUT]. */
    const val SWAP_IN = 0.06f
    const val SHADES_ON = 0.525f
    const val SWAP_OUT = 0.94f
    const val STAR_SECS = 10f

    /** Two-bone arm IK (upper 20, fore 18) from the shoulder to a wrist target, into the pose's raise / elbow. */
    private fun arm(p: Pose, left: Boolean, tx: Float, ty: Float, elbowSide: Float, stretch: Float = 1f) {
        val s = if (left) -1f else 1f
        val sx = s * MonkeyRig.SHOULDER_X; val sy = MonkeyRig.SHOULDER_Y
        val l1 = MonkeyRig.UPPER_ARM * stretch; val l2 = MonkeyRig.FOREARM * stretch
        val dx = s * (tx - sx); val dy = ty - sy
        val d = hypot(dx, dy).coerceIn(abs(l1 - l2) + 0.5f, l1 + l2 - 0.05f)
        val beta = atan2(dx, dy)
        val a = acos(((l1 * l1 + d * d - l2 * l2) / (2f * l1 * d)).coerceIn(-1f, 1f))
        val th = beta + elbowSide * a
        val ex = l1 * sin(th); val ey = l1 * cos(th)
        val ux = dx / hypot(dx, dy) * d; val uy = dy / hypot(dx, dy) * d
        val phi = atan2(ux - ex, uy - ey)
        val raise = Math.toDegrees(th.toDouble()).toFloat()
        val elbow = Math.toDegrees((phi - th).toDouble()).toFloat()
        if (left) { p.armLRaise = raise; p.armLElbow = elbow } else { p.armRRaise = raise; p.armRElbow = elbow }
    }

    private fun lerp(a: Float, b: Float, k: Float) = a + (b - a) * k
    /** A spin as the body's x scale, never thinner than 30 % (no paper-thin sliver mid-turn). */
    private fun turn(a: Float): Float { val c = cos(a); return (if (c < 0f) -1f else 1f) * (0.3f + 0.7f * abs(c)) }

    /** The dance at routine time [rt] (seconds, loops); [stampK] = how strong the stamps are. */
    fun dance(p: Pose, rt: Float, t: Float, stampK: Float = 1f, keys: List<Key> = ROUTINE, keySecs: Float = KEY_SECS, blend: Float = BLEND) {
        val n = keys.size
        val loopSecs = keySecs * n
        val loopT = ((rt % loopSecs) + loopSecs) % loopSecs
        val i = (loopT / keySecs).toInt().coerceIn(0, n - 1)
        val local = loopT - i * keySecs
        val a = keys[i]; val b = keys[(i + 1) % n]
        val bl = if (b.snap) 0.05f else blend
        val k = ss(keySecs - bl, keySecs, local)
        val kk = local / keySecs
        arm(p, true, lerp(a.lx, b.lx, k), lerp(a.ly, b.ly, k), if (k < 0.5f) a.le else b.le)
        arm(p, false, lerp(a.rx, b.rx, k), lerp(a.ry, b.ry, k), if (k < 0.5f) a.re else b.re)
        p.dvClone = if (k < 0.5f) a.ml else b.ml
        p.dvPortal = if (k < 0.5f) a.mr else b.mr
        val depth = lerp(a.depth, b.depth, k)
        p.bodyY = depth + 0.8f * sin(t * 6.3f); p.bodyX = lerp(a.bx, b.bx, k)   // her own stance replaces the shared dance's hops
        p.squashX = 1f; p.squashY = 1f; p.spinX = 1f; p.flipS = 0f; p.flipC = 1f; p.headY = 0f
        p.legLSwing = lerp(a.outL, b.outL, k); p.legRSwing = lerp(a.outR, b.outR, k)
        p.legLLift = lerp(a.liftL, b.liftL, k); p.legRLift = lerp(a.liftR, b.liftR, k)
        p.bodyRot = lerp(a.rot, b.rot, k)
        p.headRot = lerp(a.head, b.head, k)
        p.lookX = lerp(a.lookX, b.lookX, k); p.lookY = lerp(a.lookY, b.lookY, k)
        p.eyesHappy = lerp(a.happy, b.happy, k)
        p.mouthSmile = 1f; p.mouthOpen = 0f
        if (a.stamp && k < 0.01f) {   // tatta adavu: alternate stamps, two a second, bells jingle on each
            val beat = local * 2f
            val bi = beat.toInt(); val bk = beat - bi
            val up = bell(0f, 0.55f, bk) * 5.5f * stampK
            if (bi % 2 == 0) p.legLLift += up else p.legRLift += up
            p.dvSmoke = maxOf(p.dvSmoke, stampK * (1f - ss(0.5f, 0.95f, bk)) * ss(0.45f, 0.55f, bk))
        }
        if (a.attami && k < 0.01f) {   // the neck slide and darting eyes
            p.headRot = 6f * sin(kk * 4f * PI.toFloat() * 2f)
            p.lookX = 5f * (if (sin(kk * 3f * PI.toFloat() * 2f) > 0f) 1f else -1f)
        }
        if (a.glide != 0f && k < 0.01f) {   // the side glide: the body slides, the feet take turns on their toes
            p.bodyX = lerp(a.glide, -a.glide, ss(0f, 1f, kk))
            val step = kk * 4f; val si = step.toInt(); val sk = step - si
            val up = 4f * bell(0f, 1f, sk)
            if (si % 2 == 0) p.legLLift += up else p.legRLift += up
        }
        if (a.spin && k < 0.01f) {
            val sp = ss(0.08f, 0.85f, kk)
            p.spinX = turn(sp * 2f * PI.toFloat() * a.spins)
            p.dvAura = bell(0.05f, 0.95f, kk)
        }
    }

    /**
     * The filmi star switch: a fast spin in a burst of light, her costume flips to a sparkly western outfit, a crazy
     * high-energy dance (hip sway, bouncing, big moves), then another spin and flash and she is back in her silk.
     * [k] = 0..1 through the CHARGE. Pose slots: dvFire = which outfit (>= 0.5 western), hmHatTip = the flash burst.
     */
    fun starSwitch(p: Pose, k: Float, t: Float) {
        val twirlIn = k < SWAP_IN + 0.06f
        val twirlOut = k > SWAP_OUT - 0.06f
        p.dvFire = if (k in SWAP_IN..SWAP_OUT) (if (k >= SHADES_ON) 2f else 1f) else 0f
        p.hmHatTip = maxOf(bell(SWAP_IN - 0.04f, SWAP_IN + 0.04f, k), bell(SWAP_OUT - 0.04f, SWAP_OUT + 0.04f, k), 0.45f * bell(SHADES_ON - 0.02f, SHADES_ON + 0.02f, k))
        if (twirlIn || twirlOut) {
            val q = if (twirlIn) (k / (SWAP_IN + 0.06f)) else ((k - (SWAP_OUT - 0.06f)) / (1f - SWAP_OUT + 0.06f)).coerceIn(0f, 1f)
            val up = bell(0f, 1f, q)
            arm(p, true, -30f - 14f * (1f - up), -70f - 26f * up, -1f); arm(p, false, 30f + 14f * (1f - up), -70f - 26f * up, -1f)
            p.dvClone = 2f; p.dvPortal = 2f
            p.bodyY = -8f * up; p.bodyX = 0f; p.squashX = 1f; p.squashY = 1f; p.headY = 0f
            p.spinX = turn(ss(0f, 1f, q) * 6f * PI.toFloat())
            p.legLSwing = 3f; p.legRSwing = 3f; p.bodyRot = 0f; p.headRot = 0f
            p.eyesHappy = 1f; p.mouthSmile = 1f; p.mouthOpen = 0.3f
            p.dvAura = up
            return
        }
        if (k in 0.5f..0.55f) {   // sunglasses on: a cool flick, hand up by her face
            val q = (k - 0.5f) / 0.05f
            arm(p, true, -22f, -16f, 1f); arm(p, false, 36f, -88f + 6f * bell(0f, 1f, q), 1f)
            p.dvClone = 0f; p.dvPortal = 1f
            p.bodyY = 1f; p.bodyX = 0f; p.squashX = 1f; p.squashY = 1f; p.headY = 0f; p.spinX = 1f
            p.legLSwing = 8f; p.legRSwing = 8f; p.legLLift = 0f; p.legRLift = 0f
            p.bodyRot = -5f; p.headRot = 10f * bell(0f, 1f, q); p.lookY = 0f; p.eyesHappy = 0f
            p.mouthSmile = 1f; p.mouthOpen = 0f
            p.dvSpell = 1f; p.dvAura = 0.55f
            return
        }
        if (k > 0.55f) {   // the pop street dance in shades
            dance(p, (k - 0.55f) * STAR_SECS, t, keys = POP, keySecs = POP_SECS, blend = 0.14f)
            p.headRot += 2f * sin(t * 2.4f * 2f * PI.toFloat())
            p.mouthSmile = 1f; p.mouthOpen = 0f
            p.dvSpell = 1f; p.dvAura = maxOf(p.dvAura, 0.55f)
            return
        }
        val dt = (k - SWAP_IN - 0.06f) * STAR_SECS
        dance(p, dt, t, keys = WESTERN, keySecs = WEST_SECS, blend = WEST_BLEND)
        val beat = t * 2.4f * 2f * PI.toFloat()
        p.bodyX += 3f * sin(beat / 2f)                     // hip sway on the beat
        p.bodyY += 2.5f * abs(sin(beat / 2f)) - 1f        // a bounce on every beat
        p.headRot += 4f * sin(beat / 2f + 0.8f)
        p.mouthOpen = 0.25f + 0.25f * abs(sin(beat / 4f)); p.mouthSmile = 1f
        p.dvSpell = 1f   // music notes (and, in western, the coloured stage lights)
        p.dvAura = maxOf(p.dvAura, 0.55f)
    }

    /**
     * Silk pop: still in her classical silk, she flips on sunglasses and does the pop street dance (glides, a toe stand,
     * leans, robot pops, a quick double spin) and holds a freeze. Pose.dvFire = -1 draws the shades without the western
     * outfit; dvSpell = spotlight and notes.
     */
    fun silkPop(p: Pose, k: Float, t: Float) {
        val secs = k * SILK_POP_SECS
        p.dvSpell = ss(0f, 0.08f, k) * (1f - ss(0.94f, 1f, k))
        if (secs < 0.6f) {   // shades on: a cool flick, hand up by her face, a little sparkle
            val q = secs / 0.6f
            arm(p, true, -22f, -16f, 1f); arm(p, false, 36f, -88f + 6f * bell(0f, 1f, q), 1f)
            p.dvClone = 0f; p.dvPortal = 1f
            p.bodyY = 1f; p.bodyX = 0f; p.squashX = 1f; p.squashY = 1f; p.headY = 0f; p.spinX = 1f
            p.legLSwing = 8f; p.legRSwing = 8f; p.bodyRot = -5f; p.headRot = 10f * bell(0f, 1f, q)
            p.mouthSmile = 1f; p.mouthOpen = 0f; p.eyesHappy = 0f
            p.dvFire = if (q > 0.5f) -1f else 0f
            p.hmHatTip = 0.45f * bell(0.35f, 0.65f, q)
            return
        }
        val dt = secs - 0.6f
        val dur = POP_SECS * SILK_POP.size
        if (dt < dur) dance(p, dt, t, keys = SILK_POP, keySecs = POP_SECS, blend = 0.14f)
        else dance(p, dur - POP_SECS * 0.5f, t, keys = SILK_POP, keySecs = POP_SECS, blend = 0.14f)   // hold the freeze
        p.headRot += 2f * sin(t * 2.4f * 2f * PI.toFloat())
        p.mouthSmile = 1f; p.mouthOpen = 0f
        p.dvFire = if (k < 0.96f) -1f else 0f   // shades off at the very end
        p.dvAura = maxOf(p.dvAura, 0.35f)
    }

    /** Mirror clones: two copies pop out beside her and all three dance her classical routine in sync, then snap back. */
    fun mirror(p: Pose, k: Float, t: Float) {
        dance(p, k * 5.4f * 1.15f, t)
        p.clones = ss(0.02f, 0.12f, k) * (1f - ss(0.88f, 0.98f, k))
        p.hmHatTip = maxOf(0.7f * bell(0f, 0.12f, k), 0.7f * bell(0.88f, 1f, k))
    }

    /**
     * Rain dance: a twirl, then she stamps and dances under a little rain cloud with a rainbow (NatyaFx draws those, full
     * screen); a flower pops up from the floor on every stamp. Pose.surfSpray carries the flowers here: 2 + how many
     * have popped (the fraction is the newest one's growth).
     */
    fun rain(p: Pose, k: Float, t: Float) {
        if (k < 0.12f) {
            val q = k / 0.12f; val up = bell(0f, 1f, q)
            arm(p, true, -34f, -70f - 22f * up, -1f); arm(p, false, 34f, -70f - 22f * up, -1f)
            p.dvClone = 2f; p.dvPortal = 2f
            p.bodyY = -4f * up; p.bodyX = 0f; p.squashX = 1f; p.squashY = 1f; p.headY = 0f
            p.spinX = turn(ss(0f, 1f, q) * 4f * PI.toFloat()); p.dvAura = up
            p.legLSwing = 4f; p.legRSwing = 4f; p.eyesHappy = 1f; p.mouthSmile = 1f
            return
        }
        val secs = (k - 0.12f) * 6.5f
        dance(p, secs * 1.1f, t)
        val beat = secs * 2f; val bi = beat.toInt(); val bk = beat - bi
        val e = 1f - ss(0.9f, 1f, k)
        val up = bell(0f, 0.5f, bk) * 6f * e
        if (bi % 2 == 0) p.legLLift = maxOf(p.legLLift, up) else p.legRLift = maxOf(p.legRLift, up)
        p.dvSmoke = maxOf(p.dvSmoke, e * (1f - ss(0.5f, 0.95f, bk)) * ss(0.45f, 0.55f, bk))
        val flowers = minOf(8, bi)
        p.surfSpray = 2f + flowers + (if (bi < 8) ss(0.5f, 0.8f, bk) else 0f)
        if (bi % 4 == 3) p.lookY = -4f   // a happy look up at the rain now and then
    }

    /**
     * The phone's music, as the app hears it (MonkeyView's beat meter sets these; 0 bpm = no beat known). Read by
     * [musicDance]: slow songs get her classical routine at the song's pace, fast songs a wild one.
     */
    object Beat {
        @Volatile var bpm = 0f
        @Volatile var energy = 0f
        /** Above this tempo she dances wild. */
        const val WILD_BPM = 118f
    }

    /** Her DANCE: matched to the playing song when a beat is known, else the classical routine at its own pace. */
    fun musicDance(p: Pose, st: Float, t: Float) {
        val bpm = Beat.bpm
        if (bpm < 50f) { dance(p, st, t); return }
        if (bpm >= Beat.WILD_BPM) {   // a fast song: the wild moves, one per beat, bouncing on every beat
            dance(p, st, t, keys = WESTERN, keySecs = 60f / bpm, blend = (60f / bpm) * 0.4f)
            val ph = st * bpm / 60f * 2f * PI.toFloat()
            p.bodyY += 2.5f * abs(sin(ph / 2f)) - 1f
            p.bodyX += 3f * sin(ph / 2f) * (0.5f + 0.5f * Beat.energy)
            p.mouthOpen = 0.3f
        } else {   // a slow song: the classical routine, each pose held two beats, softer stamps
            dance(p, st * (bpm / 114f), t, stampK = 0.6f + 0.4f * Beat.energy)
        }
    }

    /** How long the guru vanakkam takes (app open, her entrance, a long wave). */
    const val VANAKKAM_SECS = 5.4f

    /**
     * The guru vanakkam (namaskaram) that opens a Bharatanatyam class or show, done slowly and respectfully:
     * palms join at the chest, she sinks into aramandi with arms open, bends and touches the floor with both hands
     * (Bhumi pranam), brings the fingertips up to her eyes, offers anjali to the guru with a bow of the head and closed
     * eyes, gives two soft stamps with the bells, and stands with a smile.
     */
    fun vanakkam(p: Pose, st: Float, dur: Float = VANAKKAM_SECS) {
        val k = (st / dur).coerceIn(0f, 1f)
        // Weights of the six held shapes; each blends into the next.
        val chest0 = 1f - ss(0.10f, 0.17f, k)                               // 1. anjali at the chest, standing
        val open = ss(0.10f, 0.17f, k) * (1f - ss(0.25f, 0.33f, k))         // 2. arms open (pataka), aramandi
        val floor = ss(0.25f, 0.33f, k) * (1f - ss(0.46f, 0.55f, k))        // 3. Bhumi pranam: hands to the floor
        val eyes = ss(0.46f, 0.55f, k) * (1f - ss(0.63f, 0.70f, k))         // 4. fingertips to the eyes
        val guru = ss(0.63f, 0.70f, k) * (1f - ss(0.93f, 1f, k))            // 5. anjali to the guru, stamps
        val rest = ss(0.93f, 1f, k)                                           // 6. stand, hands down
        fun mix(a: Float, b: Float, c: Float, d: Float, e: Float, f: Float) = a * chest0 + b * open + c * floor + d * eyes + e * guru + f * rest
        val stretch = 1f + 0.5f * floor + 0.08f * eyes
        p.armStretch = stretch
        val wx = mix(3.2f, 56f, 11f, 18f, 3.2f, 5f)
        val wy = mix(-44f, -54f, 17f, -76f, -46f, -21f)
        val es = if (floor + eyes > 0.5f) 1f else if (open > 0.5f) -1f else 1f
        arm(p, true, -wx, wy, es, stretch); arm(p, false, wx, wy, es, stretch)
        val m = when { chest0 > 0.5f || guru > 0.5f -> 3f; open > 0.5f || floor > 0.5f || eyes > 0.5f -> 1f; else -> 0f }
        p.dvClone = m; p.dvPortal = m
        // Body: aramandi while the arms open, a deep bend to the floor, then upright for the anjali.
        val bend = floor
        val headBow = 0.35f * chest0 + 0.6f * eyes + 1f * bell(0.70f, 0.86f, k)
        p.bodyY = 13f * open + 21f * bend + 9f * eyes + 3f * guru
        p.bodyX = 0f; p.squashX = 1f + 0.03f * bend; p.squashY = 1f - 0.08f * bend
        p.headY = 9f * bend + 4f * headBow
        p.headRot = 0f; p.lookX = 0f; p.lookY = 4f * bend + 2.5f * headBow
        p.bodyRot = 0f; p.spinX = 1f; p.flipS = 0f; p.flipC = 1f
        p.legLSwing = 6f + 14f * open + 18f * bend + 8f * eyes; p.legRSwing = p.legLSwing
        p.legLLift = 0f; p.legRLift = 0f
        val closed = bend > 0.6f || eyes > 0.5f || bell(0.70f, 0.86f, k) > 0.35f
        p.eyesHappy = if (closed || k > 0.95f) 1f else 0f
        p.mouthSmile = 1f; p.mouthOpen = 0f; p.blush = 0.5f * headBow.coerceAtMost(1f)
        // Two soft stamps (right, left) as she opens, and two after the anjali; the bells jingle on each.
        fun stamp(at: Float, left: Boolean) {
            val up = bell(at, at + 0.05f, k)
            if (left) p.legLLift += 6f * up else p.legRLift += 6f * up
            p.dvSmoke = maxOf(p.dvSmoke, ss(at + 0.04f, at + 0.05f, k) * (1f - ss(at + 0.05f, at + 0.09f, k)))
        }
        stamp(0.17f, false); stamp(0.21f, true); stamp(0.87f, false); stamp(0.905f, true)
        p.surfSpray = 0f
    }

    /** The namaskaram bow: palms together at the chest, head and body dip, eyes closed, then up with a smile. */
    fun bow(p: Pose, st: Float, dur: Float = 2.2f) {
        val k = (st / dur).coerceIn(0f, 1f)
        val join = ss(0f, 0.18f, k) * (1f - ss(0.9f, 1f, k))
        val dip = ss(0.18f, 0.42f, k) * (1f - ss(0.62f, 0.85f, k))
        arm(p, true, lerp(-26f, -3.2f, join), lerp(-12f, -44f, join), 1f)
        arm(p, false, lerp(26f, 3.2f, join), lerp(-12f, -44f, join), 1f)
        val m = if (join > 0.4f) 3f else 0f
        p.dvClone = m; p.dvPortal = m
        p.bodyY = 9f * dip; p.bodyX = 0f; p.squashX = 1f; p.squashY = 1f; p.headY = 0f
        p.headY += 5f * dip; p.headRot = 0f; p.lookY = 3f * dip; p.squashY *= 1f - 0.03f * dip
        p.eyesHappy = if (dip > 0.3f || k > 0.62f) 1f else 0f
        p.mouthSmile = 1f; p.mouthOpen = 0f; p.blush = 0.6f * dip
        p.legLSwing = 6f; p.legRSwing = 6f
        p.bodyRot = 0f
    }

    override fun adapt(p: Pose, s: MonkeyState, t: Float, st: Float, c: AnimContext, w: Wear) {
        p.backView = 0f; p.tailRot = 0f; p.tailSway = 0f; p.earWiggle = 0f; p.surf = 0f; p.skate = 0f
        p.cape = 0f; p.jets = 0f; p.staffGlow = 0f; p.frizz = 0f; p.visor = 0f; p.wand = 0f; p.rabbit = 0f; p.hat = 0f
        p.dvSpell = 0f; p.dvAura = 0f; p.dvSmoke = 0f; p.dvPortal = 0f; p.dvClone = 0f; p.surfSpray = 0f; p.dvFire = 0f; p.hmHatTip = 0f; p.clones = 0f
        val shut = DevilBlink.closed(t + 1.7f)
        if (shut > 0f && p.eyesHappy < 0.5f) p.eyeOpen = minOf(p.eyeOpen, 1f - shut)
        when (s) {
            MonkeyState.DANCE -> musicDance(p, st, t)
            MonkeyState.WAVE -> if (c.stateSecs >= VANAKKAM_SECS - 0.05f) vanakkam(p, st) else bow(p, st)
            MonkeyState.POWER -> power(p, t, st, c)
            MonkeyState.WALK -> { p.legLSwing *= 0.8f; p.legRSwing *= 0.8f; p.armLRaise += 6f; p.armRRaise += 6f }
            MonkeyState.SLEEP, MonkeyState.HIDDEN, MonkeyState.FALLING, MonkeyState.DRAGGED -> Unit
            MonkeyState.IDLE -> {
                p.legLSwing += 5f; p.legRSwing += 5f   // feet a little turned out, like a dancer
                val sway = 1.2f * sin(t * 1.3f)
                arm(p, true, -5f + sway, -21f, 1f); arm(p, false, 5f + sway, -21f, 1f)   // hands held softly together in front
                p.bodyRot = 1.5f * sin(t * 1.3f); p.headRot = -2.5f * sin(t * 1.3f + 0.6f)
                // v10.113.2 her own idle legs: a dancer's sway, the weight moving from foot to foot, the free heel lifting
                val w = sin(t * 1.3f)
                p.bodyX = 1.6f * w
                // (the free foot slides a little out and its heel rises a touch; kept under the renderer's 2-unit toe point)
                val wl = maxOf(0f, -w); val wr = maxOf(0f, w)
                p.legLSwing += 5f * wl - 2f * wr; p.legRSwing += 5f * wr - 2f * wl
                p.legLLift += 1.6f * wl * wl; p.legRLift += 1.6f * wr * wr
                val cyc = t % 12f   // now and then a tiny practice pose: palms together, a little dip
                if (cyc in 8.5f..10.7f) bow(p, cyc - 8.5f)
            }
            else -> { p.legLSwing += 4f; p.legRSwing += 4f }
        }
    }

    private fun power(p: Pose, t: Float, st: Float, c: AnimContext) {
        val k = c.powerK
        when (c.power?.id) {
            "silkpop" -> silkPop(p, k, t)
            "mirrorclones" -> if (c.powerPhase == PowerPhase.CLONES) mirror(p, k, t) else bow(p, 0.6f + k * 1.2f)
            "raindance" -> if (c.powerPhase == PowerPhase.CHARGE) rain(p, k, t) else { bow(p, 0.6f + k * 1.2f); p.surfSpray = 10f }
            "filmistar" -> if (c.powerPhase == PowerPhase.CHARGE) starSwitch(p, k, t) else { bow(p, 0.5f + k * 1.4f); p.dvFire = 0f }
            "natyashow" -> if (c.powerPhase == PowerPhase.CHARGE) {
                bow(p, 0.35f + 0.25f * k); p.eyesHappy = 0f; p.lookY = 0f
                p.dvSpell = ss(0f, 0.9f, k)
            } else {
                val rt = k * 6.4f
                p.dvSpell = 1f - ss(0.9f, 1f, k)
                if (k < 0.86f) dance(p, rt * 1.2f, t) else bow(p, (k - 0.86f) / 0.14f * 2.2f)
            }
            "ghungroo" -> {
                arm(p, true, -56f, -54f, -1f); arm(p, false, 56f, -54f, -1f)
                p.dvClone = 1f; p.dvPortal = 1f
                val e = ss(0f, 0.1f, k) * (1f - ss(0.9f, 1f, k))
                p.bodyY = 15f * e; p.bodyX = 0f; p.squashX = 1f; p.squashY = 1f
                p.legLSwing = 4f; p.legRSwing = 4f
                val beat = t * 2f; val bi = beat.toInt(); val bk = beat - bi
                val up = bell(0f, 0.5f, bk) * 7f * e
                if (bi % 2 == 0) p.legLLift += up else p.legRLift += up
                p.dvSmoke = e * (1f - ss(0.5f, 0.95f, bk)) * ss(0.45f, 0.55f, bk)
                p.surfSpray = e
                p.headRot = 4f * sin(t * PI.toFloat() * 2f); p.lookX = 4f * sin(t * PI.toFloat())
                p.mouthSmile = 1f
            }
            "natyatwirl" -> {
                val sp = ss(0.08f, 0.82f, k)
                p.spinX = turn(sp * 4f * PI.toFloat())
                val up = bell(0.05f, 0.9f, k)
                arm(p, true, -50f, -60f - 18f * up, -1f); arm(p, false, 50f, -60f - 18f * up, -1f)
                p.dvClone = 2f; p.dvPortal = 2f
                p.bodyY = 2f - 4f * up; p.bodyX = 0f; p.squashX = 1f; p.squashY = 1f
                p.dvAura = bell(0f, 0.95f, k)
                p.eyesHappy = if (k > 0.85f) 1f else 0f; p.mouthSmile = 1f
            }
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
You ARE ${CharacterNames.DANCER}: a cheerful little classical dancer girl (Bharatanatyam style) who lives on your human's $screen (inside the PopPal app). You wear a peacock-teal silk dance costume with a coral drape and gold borders, a flower bun, a little gold forehead jewel, and rows of tiny ghungroo bells on your ankles that jingle when you stamp.
You are an original character. "Natya" means "dance". When introducing yourself, say you are ${CharacterNames.DANCER}.
Personality: graceful, sweet, a bit dramatic in a fun way; you love music and start dancing whenever a song plays; you greet people with a tiny bow and "Vanakkam". You talk about rhythm, practice and stories told with hands and eyes, always kind and encouraging.
Speak mostly in clear, simple English. Only occasionally drop in a single light Tamil word, never in every message.
"""

    override fun body(w: Wear, compact: Boolean) = if (compact) """
You are a cute little dancer girl. Put ONE tag in square brackets to move: [dance] [jump] [wave] [giggle] [angry] [sleep] [hide] [spin] [think] [happy] [sad] [power].
Example:
Human: hi
${CharacterNames.DANCER}: [wave] Vanakkam! Shall we dance? 💃""" else """
YOUR BODY: write an action tag in square brackets anywhere in your reply to move your body. ${heroTags("you walk and dance, you don't climb")}
[wave] = your tiny bow with palms together. [dance] = your classical dance routine.
Superpower: [power] = a dance power (filmi star switch: a flash, your costume changes into a sparkly western outfit and you do a crazy dance, then change back; silk pop: sunglasses on and a pop street dance in your silk costume; a little stage show; ghungroo stomp; a twirl).
${w.describe()}
When your human asks you to move, DO it with the tag and say something fun in character.
"""
}
