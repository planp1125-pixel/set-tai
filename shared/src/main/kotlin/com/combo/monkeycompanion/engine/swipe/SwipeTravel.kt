package com.combo.monkeycompanion.engine.swipe

import com.combo.monkeycompanion.rig.Pose
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * v10.24 each character's own swipe trip: a swipe/fling sends the character to the swiped spot in its own style and it
 * lands there. Pure functions of trip progress k (0..1) and time t: NO Random (GoldenTraceTest / frame-loop RNG safe).
 * Positions are the overlay box's top-left in px; [u] = px per dp.
 */
object SwipeTravel {
    enum class Style(val secs: Float, val hovers: Boolean, val label: String) {
        SURF(3.4f, true, "surf show"),
        DIVE_POP(1.7f, false, "jump into the screen, pop out"),
        GLIDE(1.9f, false, "slide-step glide + spin"),   // v10.123 Echo (was a moonwalk)
        /** v10.26 Gajju: heavy little elephant, flies with great difficulty (frantic flaps, wobbles, a scary dip, relief). */
        EAR_FLAP(2.4f, true, "clumsy baby-elephant flight"),
        SHEET_TRICK(2.6f, false, "bedsheet magic trick"),
        POUNCE(1.3f, false, "cat pounce"),
        MOUSE_HOLE(1.9f, false, "mouse-hole dive"),
        SKATE(5.4f, false, "skate show"),
        RUN(1.3f, false, "run"),
        /** v10.25.1 Tutty (red smoke) / Angel (white-gold): vanish, reappear a hop further, 3-5 times, then land. */
        MAGIC_HOPS(2.0f, true, "smoke-puff hops"),
        /** v10.26 Angel: graceful wing flight with a golden sparkle trail. */
        WINGS(1.7f, true, "angel wing flight"),
        /** v10.108 Meenu: swims there, her body rippling up and down, with a trail of bubbles. */
        SWIM(2.0f, true, "mermaid swim"),
        /** v10.109 Veera: plants her kambu and pole-vaults there in a high arc with a flip, landing in her stance. */
        VAULT(1.5f, false, "kambu pole vault"),
        /** v10.109 Astro Appu: no gravity, so he drifts there slowly with a lazy somersault and soft backpack puffs. */
        FLOAT(2.6f, true, "zero-gravity drift"),
        /** v10.110 Tara: crouches on her rope, springs off it in a high arc with a tucked flip, and lands back on it there. */
        ROPE_HOP(1.4f, false, "rope flip-hop"),
        /** v10.111 Kaaval Veeran: a puff of dust and Vellai is under him, a gallop to the spot, a little rear, he hops down. */
        GALLOP(1.9f, false, "horse gallop"),
        /** v10.112 Professor: his flask fizzes like a rocket and shoves him there backwards, feet up, then a wobbly landing. */
        FIZZ_JET(1.8f, false, "fizz-jet ride"),
        /** v10.114 Zoe: her can sprays backwards and slides her there on her sneakers. */
        SPRAY_JET(1.6f, false, "spray-jet slide"),
    }

    /** v10.109 Astro Appu's tour: how long it lasts and how many times he bounces off the screen edges on the way. */
    const val FLOAT_TOUR_SECS = 7.5f
    const val FLOAT_BOUNCES = 4

    /** v10.26 a normal swipe up / down on a flyer is a TOUR: a big curve around the screen in its own style. */
    const val TOUR_NONE = 0
    const val TOUR_DOWN = 1
    const val TOUR_UP = 2
    /** v10.26 faster than this (dp/s) = a flick: thrown (splat / thwack / pancake) or hidden at a close edge. */
    const val FLICK_DP = 1600f

    /** null = this character keeps its old swipe (Bolt, Zoom, Skye, Tutty, Angel). */
    fun styleFor(id: String, custom: Boolean): Style? = when (id) {
        "surfer" -> Style.SURF
        "monkey" -> Style.DIVE_POP
        "hollowman" -> Style.GLIDE
        "gajju" -> Style.EAR_FLAP
        "mask" -> Style.SHEET_TRICK
        "billa" -> Style.POUNCE
        "chittu" -> Style.MOUSE_HOLE
        "skater" -> Style.SKATE
        "natya" -> Style.RUN     // v10.105 Natya runs there on her toes
        "devil" -> Style.MAGIC_HOPS
        "angel" -> Style.WINGS
        "parrot" -> Style.WINGS   // v10.98 Thapaal flies there on fast-beating wings
        "dragon" -> Style.WINGS   // v10.99 Pori flaps his little wings
        "rangoli" -> Style.RUN   // v11.0 Rangu skips there
        "genie" -> Style.MAGIC_HOPS   // v10.102 Jinu poofs there in smoke
        "robot" -> Style.RUN   // v10.103 Tinku-Bot clanks there on his springs
        "skeleton" -> Style.RUN   // v10.103 Skully clacks there
        "mermaid" -> Style.SWIM   // v10.108 Meenu swims there (it used to borrow the hero rocket flight)
        "alien" -> Style.WINGS   // v10.107 Zorp glides there in his mini UFO
        "veera" -> Style.VAULT   // v10.109 Veera pole-vaults there on her kambu
        "astro" -> Style.FLOAT   // v10.109 Astro Appu drifts there with no gravity
        "tara" -> Style.ROPE_HOP   // v10.110 Tara flip-hops along her rope
        "kaaval" -> Style.GALLOP   // v10.111 Kaaval Veeran gallops there on Vellai
        "professor" -> Style.FIZZ_JET   // v10.112 Professor is shoved there by his fizzing flask
        "paati", "auto", "panda", "frog", "hen", "chameleon" -> Style.RUN   // v10.127 Paati hurries there; Auto Anna drives; Bubbu waddles
        "zoe" -> Style.SPRAY_JET   // v10.114 Zoe slides there pushed by her spray can
        "armour", "superboy", "rocketgirl" -> null
        else -> if (custom && !com.combo.monkeycompanion.brain.Landings.canArc(id)) Style.RUN else null
    }

    /** Where a fling lands: along the swipe, inside the screen; floor styles end ON the floor (y = [ground]). */
    fun target(style: Style, x0: Float, y0: Float, fvx: Float, fvy: Float, minX: Float, maxX: Float, minY: Float, ground: Float): FloatArray {
        val x = (x0 + fvx * 0.38f).coerceIn(minX, maxX)
        val y = if (style.hovers || style == Style.SHEET_TRICK) (y0 + fvy * 0.3f).coerceIn(minY, ground) else ground
        return floatArrayOf(x, y)
    }

    fun ss(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
    fun bell(a: Float, b: Float, x: Float): Float = if (x <= a || x >= b) 0f else sin(((x - a) / (b - a)) * PI.toFloat())

    /** One frame of a trip: where the box is and how it's drawn. */
    class Frame {
        var x = 0f; var y = 0f
        var scale = 1f; var alpha = 1f; var rot = 0f
        /** Style fx progress, read by [SwipeFx]: sheet, hole at the start / end spot, curl, spray burst. */
        var sheet = 0f; var sheetFall = 0f; var holeA = 0f; var holeB = 0f; var curl = 0f; var splash = 0f; var sparkle = 0f
        /** Mouse-hole sink below the floor line (px; the view clips the body at the floor). */
        var sink = 0f
        /** v10.25.1 smoke puff 0..1 (MAGIC_HOPS). */
        var puff = 0f
        /** v10.108 bubble trail 0..1 (SWIM). */
        var bubbles = 0f
        /** true once the body is at the target side (for fx that stay at the start before the swap). */
        var atTarget = false
    }

    /**
     * [tour] = [TOUR_NONE] a direct trip; [TOUR_DOWN] / [TOUR_UP] a big curve around the screen (inside the box
     * bounds [minX]..[maxX], [minY]..[maxY]) that ends at the target.
     */
    class Trip(val style: Style, val x0: Float, val y0: Float, val x1: Float, val y1: Float, val u: Float,
               val tour: Int = TOUR_NONE, minX: Float = Float.NaN, maxX: Float = Float.NaN, minY: Float = Float.NaN, maxY: Float = Float.NaN) {
        var k = 0f; private set
        val done get() = k >= 1f
        val dir get() = if (x1 >= x0) 1f else -1f
        /** v10.26.1 tours are brisk loops like Bolt's flights (a little longer than a direct trip). */
        val secs: Float get() = if (tour == TOUR_NONE) style.secs else when (style) {
            Style.MAGIC_HOPS -> 0.42f * (wx.size - 1)          // one teleport per waypoint
            Style.EAR_FLAP -> 3.4f                               // he's heavy
            Style.SURF -> 3.6f
            Style.FLOAT -> FLOAT_TOUR_SECS                       // v10.109 Appu drifts round the screen, bouncing off the edges
            else -> 2.6f
        }
        /**
         * The tour: a loop through waypoints (Catmull-Rom, smooth). Up = first to the TOP MIDDLE of the screen, then a round
         * loop like Bolt's, and it stays up at the top. Down = up to the top middle, round the loop, then down to land.
         */
        /** v10.109 FLOAT tours: the drift's corners (start, each bounce, target) and how far along the trip each one is. */
        private val fx: FloatArray
        private val fy: FloatArray
        private val fk: FloatArray
        private val wx: FloatArray
        private val wy: FloatArray
        init {
            val hasB = !minX.isNaN() && !maxX.isNaN() && !minY.isNaN() && !maxY.isNaN()
            val lx = if (hasB) minX else minOf(x0, x1) - 300f * u; val rx = if (hasB) maxX else maxOf(x0, x1) + 300f * u
            val ty = if (hasB) minY else minOf(y0, y1) - 500f * u; val by = if (hasB) maxY else maxOf(y0, y1)
            val w = rx - lx; val h = by - ty
            val mid = (lx + rx) / 2f; val top = ty + 0.04f * h
            val r = minOf(0.3f * w, 0.18f * h)
            val side = if (x0 < mid) 1f else -1f
            fun cx(v: Float) = v.coerceIn(lx, rx)
            fun cy(v: Float) = v.coerceIn(ty, by)
            when (tour) {
                TOUR_UP -> {
                    wx = floatArrayOf(x0, cx(mid), cx(mid + side * r), cx(mid), cx(mid - side * r), x1)
                    wy = floatArrayOf(y0, cy(top), cy(top + r), cy(top + 2f * r), cy(top + r), y1)
                }
                TOUR_DOWN -> {
                    wx = floatArrayOf(x0, cx(mid), cx(mid + side * r), cx(mid), cx(mid - side * r), cx((mid + x1) / 2f), x1)
                    wy = floatArrayOf(y0, cy(top), cy(top + r), cy(top + 2f * r), cy(top + r), cy(top + 0.55f * h), y1)
                }
                else -> { wx = floatArrayOf(x0, x1); wy = floatArrayOf(y0, y1) }
            }
            // v10.109 Astro Appu's tour: a zero-gravity drift in straight lines, bouncing off the screen edges, then to the target
            if (style == Style.FLOAT && tour != TOUR_NONE) {
                val xs = ArrayList<Float>(); val ys = ArrayList<Float>()
                var px = x0.coerceIn(lx, rx); var py = y0.coerceIn(ty, by)
                xs += px; ys += py
                val a = Math.toRadians(34.0).toFloat()
                var vx = side * cos(a); var vy = -sin(a)
                for (b in 0 until FLOAT_BOUNCES) {
                    val tX = if (vx > 0f) (rx - px) / vx else if (vx < 0f) (lx - px) / vx else Float.MAX_VALUE
                    val tY = if (vy > 0f) (by - py) / vy else if (vy < 0f) (ty - py) / vy else Float.MAX_VALUE
                    val tt = minOf(tX, tY).coerceAtLeast(0f)
                    px += vx * tt; py += vy * tt
                    xs += px; ys += py
                    if (tX <= tY) vx = -vx else vy = -vy
                }
                xs += x1; ys += y1
                fx = xs.toFloatArray(); fy = ys.toFloatArray()
                val acc = FloatArray(fx.size)
                for (i in 1 until fx.size) acc[i] = acc[i - 1] + kotlin.math.hypot(fx[i] - fx[i - 1], fy[i] - fy[i - 1])
                val total = acc.last().coerceAtLeast(1f)
                fk = FloatArray(fx.size) { acc[it] / total }
            } else { fx = floatArrayOf(x0, x1); fy = floatArrayOf(y0, y1); fk = floatArrayOf(0f, 1f) }
        }
        /** Where along the drift progress [e] is: segment index and the fraction inside it. */
        private fun floatSeg(e: Float): Pair<Int, Float> {
            val q = e.coerceIn(0f, 1f)
            var i = 0
            while (i < fk.size - 2 && q > fk[i + 1]) i++
            val span = (fk[i + 1] - fk[i]).coerceAtLeast(1e-5f)
            return i to ((q - fk[i]) / span).coerceIn(0f, 1f)
        }
        fun floatX(e: Float): Float { val (i, f) = floatSeg(e); return fx[i] + (fx[i + 1] - fx[i]) * f }
        fun floatY(e: Float): Float { val (i, f) = floatSeg(e); return fy[i] + (fy[i + 1] - fy[i]) * f }
        /** 0..1 right at each bounce off an edge (squash, a "bonk" of stars), else 0. */
        fun bounceAt(e: Float): Float {
            var b = 0f
            for (i in 1 until fk.size - 1) b = maxOf(b, bell(fk[i] - 0.035f, fk[i] + 0.035f, e))
            return b
        }
        /** The slow tumble's angle (radians) at [e]: he spins one way and the spin flips each time he bounces. */
        fun floatSpin(e: Float): Float {
            val w = 2f * PI.toFloat() * 1.3f   // turns per trip on each leg's share
            var a = 0f; var dirS = 1f
            for (i in 0 until fk.size - 1) {
                val s0 = fk[i]; val s1 = fk[i + 1]
                if (e <= s0) break
                a += dirS * w * (minOf(e, s1) - s0)
                dirS = -dirS
            }
            return a
        }
        /** Progress along the drift for trip progress [k]: a soft push off, steady glide, a gentle stop. */
        fun floatE(k: Float): Float = 0.12f * ss(0f, 1f, k) + 0.88f * (if (k < 0.06f) k * k / 0.12f else if (k > 0.94f) 1f - (1f - k) * (1f - k) / 0.12f else k)
        /** Point on the way at [e] 0..1 (a straight line, or the tour loop). */
        fun pathX(e: Float): Float = if (tour == TOUR_NONE) x0 + (x1 - x0) * e else spline(wx, e)
        fun pathY(e: Float): Float = if (tour == TOUR_NONE) y0 + (y1 - y0) * e else spline(wy, e)
        /** MAGIC_HOPS on a tour: the hop points are exactly the waypoints (teleport to the top middle first). */
        fun waypoint(i: Int, ys: Boolean) = if (ys) wy[i] else wx[i]
        private fun spline(p: FloatArray, e: Float): Float {
            val n = p.size - 1
            val q = (e.coerceIn(0f, 1f) * n).coerceAtMost(n - 1e-4f); val i = q.toInt(); val t = q - i
            val a = p[maxOf(0, i - 1)]; val b = p[i]; val c = p[i + 1]; val d = p[minOf(n, i + 2)]
            val t2 = t * t; val t3 = t2 * t
            return 0.5f * (2f * b + (-a + c) * t + (2f * a - 5f * b + 4f * c - d) * t2 + (-a + 3f * b - 3f * c + d) * t3)
        }
        /** MAGIC_HOPS: 3..5 hops by distance (5..7 on a tour). */
        val hops: Int get() = if (tour != TOUR_NONE) wx.size - 1 else (kotlin.math.hypot(x1 - x0, y1 - y0) / (110f * u)).toInt().coerceIn(3, 5)
        fun step(dt: Float) { k = (k + dt / secs).coerceAtMost(1f) }
        fun seek(k: Float) { this.k = k.coerceIn(0f, 1f) }

        fun frame(f: Frame = Frame()): Frame {
            val k = k
            f.scale = 1f; f.alpha = 1f; f.rot = 0f; f.sheet = 0f; f.sheetFall = 0f; f.holeA = 0f; f.holeB = 0f; f.curl = 0f; f.splash = 0f; f.sparkle = 0f; f.sink = 0f; f.puff = 0f; f.bubbles = 0f
            fun lerpX(e: Float) = pathX(e)
            fun lerpY(e: Float) = pathY(e)
            when (style) {
                Style.SURF -> {
                    val e = ss(0f, 1f, k)
                    f.x = lerpX(e)
                    val sTurn = 16f * u * sin(k * 6f * PI.toFloat()) * (1f - ss(0.28f, 0.34f, k))          // carving S-turns
                    val air = 70f * u * bell(0.5f, 0.68f, k)                                                   // aerial off the lip
                    f.y = lerpY(e) + sTurn - air
                    f.curl = bell(0.3f, 0.5f, k)                                                               // tube ride
                    f.splash = bell(0.68f, 0.84f, k)                                                           // cutback spray
                    if (k > 0.94f) f.splash = maxOf(f.splash, bell(0.94f, 1f, k) * 0.6f)                       // landing splash
                    f.atTarget = true
                }
                Style.DIVE_POP -> {
                    val gone = k in 0.42f..0.56f
                    f.atTarget = k >= 0.5f
                    f.x = if (f.atTarget) x1 else x0; f.y = if (f.atTarget) y1 else lerpY(ss(0f, 0.3f, k))
                    f.scale = when {
                        k < 0.42f -> 1f - 0.95f * ss(0.08f, 0.42f, k) + 0.08f * bell(0f, 0.12f, k)        // hop then dive INTO the screen
                        gone -> 0.05f
                        else -> 0.05f + 1.08f * ss(0.56f, 0.82f, k) - 0.13f * ss(0.82f, 1f, k)            // pops out, overshoots, settles
                    }
                    f.rot = if (k < 0.42f) 300f * ss(0.1f, 0.42f, k) else -120f * (1f - ss(0.56f, 0.8f, k))
                    f.alpha = if (gone) 0f else 1f
                    f.sparkle = bell(0.5f, 0.75f, k)
                }
                Style.GLIDE -> { f.x = lerpX(ss(0f, 1f, k)); f.y = lerpY(ss(0f, 0.4f, k)); f.atTarget = true }
                Style.EAR_FLAP -> {   // v10.26: heavy! a slow start, wobbles, a scary dip half way, then flaps back up
                    val e = ss(0.12f, 1f, k)
                    val lift = 60f * u * sin(ss(0.1f, 1f, k) * PI.toFloat())
                    val wobble = 9f * u * sin(k * 31f) * (1f - ss(0.9f, 1f, k))
                    val dip = 55f * u * bell(0.42f, 0.62f, k)
                    f.x = lerpX(e) + 6f * u * sin(k * 17f) * (1f - ss(0.9f, 1f, k))
                    f.y = lerpY(e) - lift + wobble + dip
                    if (k >= 1f) { f.x = x1; f.y = y1 }
                    f.rot = 10f * sin(k * 23f) * (1f - ss(0.88f, 1f, k)) + 18f * bell(0.42f, 0.6f, k)
                    f.atTarget = true
                }
                Style.SWIM -> {       // v10.108: gliding through the air like water, a gentle up-and-down ripple, bubbles behind
                    val e = ss(0f, 1f, k)
                    val ripple = (1f - ss(0.85f, 1f, k)) * sin(k * 4f * PI.toFloat())
                    f.x = lerpX(e); f.y = lerpY(e) - 26f * u * sin(k * PI.toFloat()) * (if (tour == TOUR_NONE) 1f else 0.3f) + 12f * u * ripple
                    if (k >= 1f) { f.x = x1; f.y = y1 }
                    f.rot = -dir * 7f * cos(k * 4f * PI.toFloat()) * (1f - ss(0.85f, 1f, k))
                    f.bubbles = bell(0f, 1f, k).coerceAtLeast(0.6f * bell(0.8f, 1f, k))
                    f.atTarget = true
                }
                Style.WINGS -> {      // v10.26: graceful, gentle bobs with each wing beat, golden sparkles behind
                    val e = ss(0f, 1f, k)
                    f.x = lerpX(e); f.y = lerpY(e) - 34f * u * sin(k * PI.toFloat()) * (if (tour == TOUR_NONE) 1f else 0.3f) +
                        7f * u * sin(k * 18f) * (1f - ss(0.85f, 1f, k))
                    if (k >= 1f) { f.x = x1; f.y = y1 }
                    f.rot = -dir * 8f * bell(0.05f, 0.95f, k)
                    f.sparkle = 0.55f * bell(0.05f, 0.95f, k) + 0.45f * bell(0.85f, 1f, k)
                    f.atTarget = true
                }
                Style.SHEET_TRICK -> {
                    f.atTarget = k >= 0.55f
                    f.x = if (f.atTarget) x1 else x0; f.y = if (f.atTarget) y1 else y0
                    f.sheet = if (k < 0.5f) ss(0f, 0.15f, k) else 0f
                    f.sheetFall = ss(0.34f, 0.5f, k)
                    f.alpha = when { k < 0.3f -> 1f; k < 0.55f -> 0f; else -> ss(0.55f, 0.7f, k) }
                    f.scale = if (f.atTarget) 0.6f + 0.4f * ss(0.55f, 0.75f, k) + 0.08f * bell(0.7f, 0.9f, k) else 1f
                    f.sparkle = bell(0.52f, 0.85f, k)
                }
                Style.POUNCE -> {
                    val e = ss(0.25f, 0.85f, k)
                    f.x = lerpX(e); f.y = lerpY(e) - 90f * u * bell(0.25f, 0.85f, k); f.atTarget = true
                    f.rot = dir * (-14f * bell(0.25f, 0.55f, k) + 14f * bell(0.55f, 0.85f, k))
                }
                Style.MOUSE_HOLE -> {
                    f.atTarget = k >= 0.5f
                    f.x = if (f.atTarget) x1 else x0; f.y = if (f.atTarget) y1 else y0
                    f.holeA = ss(0f, 0.1f, k) * (1f - ss(0.42f, 0.5f, k))
                    f.holeB = ss(0.5f, 0.58f, k) * (1f - ss(0.88f, 1f, k))
                    // dive: drops down into the hole (box moves down, the hole clips it); pops: rises up out of the new hole
                    val sink = when { k < 0.12f -> 0f; k < 0.4f -> ss(0.12f, 0.4f, k); k < 0.6f -> 1f; else -> 1f - ss(0.6f, 0.82f, k) }
                    f.sink = sink * 46f * u
                    f.scale = 1f - 0.3f * sink
                    f.alpha = if (sink > 0.97f) 0f else 1f
                }
                Style.SKATE -> {   // v10.25 show: push, ollie, kickflip, manual, heelflip, grind, wall ride, 360, landing
                    val e = ss(0f, 1f, k)
                    f.x = lerpX(e)
                    val hop = 46f * u * bell(0.1f, 0.22f, k) + 62f * u * bell(0.24f, 0.38f, k) + 56f * u * bell(0.5f, 0.6f, k) +
                        90f * u * bell(0.7f, 0.82f, k) + 50f * u * bell(0.82f, 0.92f, k)
                    f.y = lerpY(ss(0f, 0.2f, k)) - hop
                    f.rot = -dir * 18f * bell(0.1f, 0.22f, k) - dir * 14f * bell(0.4f, 0.5f, k) + dir * 65f * bell(0.7f, 0.82f, k)
                    f.splash = bell(0.93f, 1f, k)
                    f.atTarget = true
                }
                Style.MAGIC_HOPS -> {   // each hop: fade out in a puff, jump on, fade back in out of a puff
                    val n = hops; val q = (k * n).coerceAtMost(n - 0.0001f); val i = q.toInt(); val h = q - i
                    val at = if (h < 0.45f) i.toFloat() / n else (i + 1f) / n
                    val wi = if (h < 0.45f) i else i + 1
                    f.x = if (tour != TOUR_NONE) waypoint(wi, false) else lerpX(at)
                    f.y = (if (tour != TOUR_NONE) waypoint(wi, true) else lerpY(at)) - (if (h < 0.45f) 0f else 18f * u * bell(0.45f, 1f, h))
                    f.alpha = when { h < 0.25f -> 1f; h < 0.45f -> 1f - ss(0.25f, 0.45f, h); h < 0.65f -> ss(0.45f, 0.65f, h); else -> 1f }
                    f.scale = 1f - 0.25f * bell(0.2f, 0.7f, h)
                    f.puff = maxOf(bell(0.2f, 0.55f, h), bell(0.42f, 0.8f, h))
                    if (k >= 1f) { f.x = x1; f.y = y1; f.alpha = 1f; f.scale = 1f; f.puff = 0f }
                    f.atTarget = true
                }
                Style.RUN -> { f.x = lerpX(ss(0f, 1f, k)); f.y = lerpY(ss(0f, 0.4f, k)); f.atTarget = true }
                Style.GALLOP -> {     // v10.111: a dust puff (Vellai appears), a gallop along the floor, a dust puff (he hops down)
                    f.x = lerpX(ss(0.14f, 0.84f, k)); f.y = lerpY(ss(0.14f, 0.84f, k))
                    if (k >= 1f) { f.x = x1; f.y = y1 }
                    f.puff = maxOf(bell(0f, 0.16f, k), bell(0.86f, 1f, k))
                    f.atTarget = true
                }
                Style.FIZZ_JET, Style.SPRAY_JET -> {   // v10.112: the fizz builds, a quick ride just off the floor, a wobbly stop
                    val e = ss(0.12f, 0.82f, k)
                    f.x = lerpX(e); f.y = lerpY(e) - 10f * u * bell(0.12f, 0.86f, k)
                    if (k >= 1f) { f.x = x1; f.y = y1 }
                    f.atTarget = true
                }
                Style.ROPE_HOP -> {   // v10.110: a quick dip, a high arc over to the target, landing on the rope
                    // v10.114.6: she is on her way the moment you let go (the old 0.22 s crouch on the spot read as stuck)
                    val e = ss(0.07f, 0.86f, k)
                    f.x = lerpX(0.06f * ss(0f, 0.07f, k) + 0.94f * e); f.y = lerpY(e) - 110f * u * bell(0.07f, 0.86f, k)
                    if (k >= 1f) { f.x = x1; f.y = y1 }
                    f.atTarget = true
                }
                Style.VAULT -> {      // v10.109: a short run, the stick goes down, a high arc over to the target, landing
                    val e = ss(0.12f, 0.88f, k)
                    f.x = lerpX(0.08f * ss(0f, 0.12f, k) + 0.92f * e); f.y = lerpY(e) - 120f * u * bell(0.14f, 0.88f, k)
                    if (k >= 1f) { f.x = x1; f.y = y1 }
                    f.splash = bell(0.86f, 1f, k)   // a little dust on landing
                    f.atTarget = true
                }
                Style.FLOAT -> if (tour != TOUR_NONE) {   // v10.109: drifting round the screen, bouncing off the edges
                    val e = floatE(k)
                    f.x = floatX(e) + 3f * u * sin(k * 23f) * (1f - ss(0.9f, 1f, k)); f.y = floatY(e) + 4f * u * sin(k * 17f) * (1f - ss(0.9f, 1f, k))
                    if (k >= 1f) { f.x = x1; f.y = y1 }
                    f.sparkle = bounceAt(e)    // a little bonk of stars at each edge
                    f.atTarget = true
                } else {      // v10.109: drifting slowly, a gentle rise and a soft bob, settling at the target
                    val e = ss(0.08f, 0.95f, k)
                    f.x = lerpX(e)
                    f.y = lerpY(e) - 46f * u * sin(k * PI.toFloat()) * (if (tour == TOUR_NONE) 1f else 0.3f) + 6f * u * sin(k * 9f) * (1f - ss(0.85f, 1f, k))
                    if (k >= 1f) { f.x = x1; f.y = y1 }
                    f.rot = -dir * 6f * sin(k * 5f) * (1f - ss(0.85f, 1f, k))
                    f.atTarget = true
                }
            }
            return f
        }

        /** The body pose for this moment (applied over the shared pose; facing is handled by the view). */
        fun applyPose(p: Pose, t: Float) {
            val k = k
            when (style) {
                Style.SURF -> {
                    p.surf = 1f
                    val lean = 22f * cos(k * 6f * PI.toFloat()) * (1f - ss(0.28f, 0.34f, k))
                    val crouch = 0.4f + 0.5f * bell(0.3f, 0.5f, k) + 0.4f * bell(0.66f, 0.72f, k)
                    p.bodyY += -20f + 6f * crouch; p.bodyRot = lean
                    p.legLSwing = -18f - 8f * crouch; p.legRSwing = 16f + 8f * crouch
                    p.armLRaise = 70f + lean; p.armRRaise = 55f - lean
                    if (k in 0.5f..0.68f) { val a = ss(0.52f, 0.66f, k) * 2f * PI.toFloat(); p.flipS = sin(a); p.flipC = cos(a) } else { p.flipS = 0f; p.flipC = 1f }
                    if (k in 0.68f..0.84f) { p.spinX = cos(ss(0.68f, 0.84f, k) * 2f * PI.toFloat()); p.bodyRot = -28f * bell(0.68f, 0.84f, k) }
                    p.surfSpray = 0.6f + 0.4f * maxOf(bell(0.68f, 0.84f, k), bell(0.3f, 0.5f, k))
                    p.mouthSmile = 1f; p.shadow = 0.3f
                }
                Style.DIVE_POP -> {
                    if (k < 0.42f) { p.squashY = 1f - 0.2f * bell(0f, 0.12f, k); p.squashX = 1f / p.squashY; p.armLRaise = 160f; p.armRRaise = 160f }
                    else { p.armLRaise = 150f * (1f - ss(0.8f, 1f, k)) + 20f; p.armRRaise = p.armLRaise; p.eyesHappy = if (k > 0.8f) 1f else 0f }
                    p.mouthOpen = 0.5f * bell(0.1f, 0.4f, k)
                }
                Style.GLIDE -> {   // v10.123: slides forward facing where he goes, a spin in the middle, a star-jump end
                    p.hmMoon = 0f
                    p.spinX = if (k in 0.4f..0.62f) cos(ss(0.4f, 0.62f, k) * 4f * PI.toFloat()) else 1f
                    p.legLSwing = 22f * sin(t * 11f); p.legRSwing = -22f * sin(t * 11f)
                    p.legLLift = 6f * maxOf(0f, sin(t * 11f)); p.legRLift = 6f * maxOf(0f, -sin(t * 11f))
                    p.armLRaise = 40f + 20f * sin(t * 11f); p.armRRaise = 40f - 20f * sin(t * 11f)
                    if (k > 0.9f) { p.armLRaise = 135f; p.armRRaise = 135f; p.legLSwing = 16f; p.legRSwing = -16f; p.legLLift = 0f; p.legRLift = 0f }   // star-jump freeze
                }
                Style.EAR_FLAP -> {   // straining: legs kicking, worried eyes, a gasp in the dip, a happy sigh at the end
                    p.shadow = 0f; p.dvAura = 1f - ss(0.9f, 1f, k); p.bodyRot = 10f
                    p.legLSwing = -14f + 16f * sin(t * 13f); p.legRSwing = -6f - 16f * sin(t * 13f); p.legLLift = 6f; p.legRLift = 3f
                    p.armLRaise = 70f + 30f * sin(t * 15f); p.armRRaise = 70f - 30f * sin(t * 15f)
                    val dip = bell(0.4f, 0.66f, k)
                    p.eyeOpen = 1.1f + 0.35f * dip; p.mouthOpen = 0.2f + 0.7f * dip
                    p.browAngle = -14f * (1f - ss(0.85f, 1f, k)); p.mouthSmile = if (k > 0.85f) 1f else -0.2f
                    if (k > 0.9f) p.eyesHappy = 1f
                }
                Style.SWIM -> {       // arms stroking forward, the tail kicking, happy
                    val st = sin(t * 7f)
                    p.shadow = 0f; p.bodyRot = 14f
                    p.armLRaise = 150f + 25f * st; p.armRRaise = 150f - 25f * st; p.armLElbow = -15f; p.armRElbow = -15f
                    p.legLSwing = 10f * sin(t * 9f); p.legRSwing = -10f * sin(t * 9f); p.tailSway = sin(t * 9f)
                    p.mouthSmile = 1f; if (k > 0.85f) p.eyesHappy = 1f
                }
                Style.WINGS -> {
                    p.shadow = 0f; p.dvFire = 1f - 0.7f * ss(0.85f, 1f, k); p.dvAura = 0.5f * bell(0f, 1f, k)
                    p.armLRaise = 100f; p.armRRaise = 100f; p.legLSwing = 15f; p.legRSwing = 22f
                    p.bodyRot = 10f; p.mouthSmile = 1f; if (k > 0.9f) p.eyesHappy = 1f
                }
                Style.SHEET_TRICK -> {
                    if (k < 0.3f) { p.armLRaise = 165f * ss(0f, 0.12f, k); p.armRRaise = p.armLRaise; p.armLElbow = -10f; p.armRElbow = -10f }
                    else if (k >= 0.55f) { p.armLRaise = 150f * bell(0.6f, 1f, k) + 20f; p.armRRaise = p.armLRaise; p.eyesHappy = 1f; p.mouthSmile = 1f }
                }
                Style.POUNCE -> {
                    when {
                        k < 0.25f -> { p.squashY = 0.82f; p.squashX = 1.15f; p.bodyY += 6f; p.bodyRot = 4f * sin(t * 22f) }   // butt wiggle
                        k < 0.85f -> { p.squashY = 1.12f; p.squashX = 0.92f; p.armLRaise = 120f; p.armRRaise = 120f; p.legLSwing = 40f; p.legRSwing = 40f; p.mouthOpen = 0.4f }
                        else -> { val b = bell(0.85f, 1f, k); p.squashY = 1f - 0.2f * b; p.squashX = 1f / p.squashY }
                    }
                }
                Style.MOUSE_HOLE -> {
                    if (k < 0.12f) { p.squashY = 0.85f; p.squashX = 1.15f }
                    else if (k < 0.45f) { p.armLRaise = 170f; p.armRRaise = 170f }
                    else if (k > 0.6f) { p.armLRaise = 150f * (1f - ss(0.85f, 1f, k)); p.armRRaise = p.armLRaise; p.eyesHappy = 1f }
                }
                Style.SKATE -> {
                    p.dvAura = 1f                                                                        // board on
                    p.dvSpell = if (k < 0.45f) ss(0.26f, 0.36f, k) else 1f - ss(0.51f, 0.59f, k)        // kickflip, then heelflip (rolls back)
                    p.surfSpray = bell(0.6f, 0.7f, k)                                                    // grind sparks
                    p.spinX = if (k in 0.82f..0.92f) cos(ss(0.82f, 0.92f, k) * 2f * PI.toFloat()) else 1f   // 360
                    val crouch = maxOf(bell(0.02f, 0.1f, k), bell(0.6f, 0.7f, k), bell(0.92f, 0.97f, k))
                    p.squashY = 1f - 0.14f * crouch; p.squashX = 1f / p.squashY
                    p.legLSwing = -14f; p.legRSwing = 18f + 22f * maxOf(0f, sin(t * 6f)) * bell(0f, 0.1f, k)   // pushing off
                    p.armLRaise = 70f + 60f * maxOf(bell(0.24f, 0.38f, k), bell(0.5f, 0.6f, k)); p.armRRaise = 50f + 70f * maxOf(bell(0.1f, 0.22f, k), bell(0.7f, 0.82f, k))
                    if (k in 0.4f..0.5f) { p.armLRaise = 100f; p.armRRaise = 100f }                       // manual: balance
                    if (k > 0.95f) { p.armLRaise = 160f; p.armRRaise = 160f; p.eyesHappy = 1f }         // landing pose
                    p.mouthSmile = 1f
                }
                Style.MAGIC_HOPS -> { p.armLRaise = 120f; p.armRRaise = 120f; p.mouthSmile = 1f }
                Style.RUN -> {
                    p.legLSwing = 38f * sin(t * 16f); p.legRSwing = -38f * sin(t * 16f)
                    p.armLRaise = 30f - 30f * sin(t * 16f); p.armRRaise = 30f + 30f * sin(t * 16f); p.bodyRot = 8f
                    p.bodyY += -3f * abs(sin(t * 16f))
                }
                Style.GALLOP -> {     // riding Vellai between the two puffs: gallop, then a little rear as she stops
                    if (k in 0.08f..0.93f) {
                        val gait = ss(0.08f, 0.2f, k) * (1f - 0.7f * ss(0.72f, 0.84f, k))
                        com.combo.monkeycompanion.character.KaavalVeeran.ride(p, t, gait, 2.4f, 0.7f)
                        p.kvRear = 0.6f * bell(0.76f, 0.93f, k)
                    }
                }
                Style.SPRAY_JET -> {   // v10.114 her can on the trailing side sprays pink mist backwards, she slides on her sneakers
                    val e = ss(0.04f, 0.14f, k) * (1f - ss(0.8f, 0.9f, k))
                    com.combo.monkeycompanion.character.Zoe.jet(p, t, e)
                    p.spinX = -1f
                }
                Style.FIZZ_JET -> {   // flask on the trailing side spraying foam (he faces back the way he came), then a wobble
                    val e = ss(0.04f, 0.14f, k) * (1f - ss(0.8f, 0.9f, k))
                    com.combo.monkeycompanion.character.Professor.jet(p, e, t)
                    p.spinX = -1f
                    if (k > 0.84f) { val w = bell(0.84f, 1f, k); p.bodyRot = 8f * w * sin((k - 0.84f) * 60f); p.eyeOpen = 1.2f; p.mouthOpen = 0.3f * w }
                }
                Style.ROPE_HOP -> {   // crouch, spring up with a tucked flip, land in a balance
                    p.shadow = 0f
                    when {
                        k < 0.07f -> { val c = bell(0f, 0.09f, k); p.bodyY += 8f * c; p.armLRaise = 20f; p.armRRaise = 20f }
                        k < 0.86f -> {
                            val q = (k - 0.07f) / 0.79f
                            val a = -ss(0.1f, 0.9f, q) * 2f * PI.toFloat()
                            p.flipS = sin(a); p.flipC = cos(a)
                            p.trAir = 1f; p.legLSwing = -10f; p.legRSwing = -10f; p.legLLift = 16f; p.legRLift = 16f
                            com.combo.monkeycompanion.character.Veera.arm(p, false, 15f, -22f, 1f); com.combo.monkeycompanion.character.Veera.arm(p, true, -15f, -22f, 1f)
                            p.eyesHappy = 1f; p.mouthOpen = 0.35f
                        }
                        else -> { val b = bell(0.86f, 1f, k); p.flipS = 0f; p.flipC = 1f; p.trAir = 0f; p.bodyY += 8f * b }
                    }
                    p.mouthSmile = 1f
                }
                Style.VAULT -> {      // run with the stick held forward, both hands on it in the air, a flip, land in stance
                    p.shadow = 1f - 0.7f * bell(0.14f, 0.88f, k)
                    when {
                        k < 0.14f -> {
                            p.legLSwing = 30f * sin(t * 16f); p.legRSwing = -30f * sin(t * 16f); p.bodyRot = 10f
                            com.combo.monkeycompanion.character.Veera.arm(p, false, 34f, -40f, 1f); p.kbGrip = 2f; p.kbS = sin(1.9f); p.kbC = cos(1.9f)
                        }
                        k < 0.86f -> {
                            val q = (k - 0.14f) / 0.72f
                            val a = ss(0.15f, 0.85f, q) * 2f * PI.toFloat()
                            p.flipS = sin(a); p.flipC = cos(a)
                            p.legLSwing = 24f; p.legRSwing = 24f; p.legLLift = 12f; p.legRLift = 12f
                            com.combo.monkeycompanion.character.Veera.arm(p, false, 12f, -44f, 1f); com.combo.monkeycompanion.character.Veera.arm(p, true, -12f, -44f, 1f)
                            p.kbGrip = 3f; p.kbS = 1f; p.kbC = 0f; p.kbBlur = 0f
                            p.eyesHappy = 1f; p.mouthOpen = 0.4f
                        }
                        else -> {
                            val b = bell(0.86f, 1f, k)
                            p.flipS = 0f; p.flipC = 1f; p.squashY = 1f - 0.12f * b; p.squashX = 1f / p.squashY
                            p.legLSwing = 14f; p.legRSwing = 14f
                            p.kbGrip = 1f
                        }
                    }
                    p.mouthSmile = 1f
                }
                Style.FLOAT -> if (tour != TOUR_NONE) {   // tumbling slowly as he drifts, a moonwalk in the air, bonk at each edge
                    val e = floatE(k)
                    val a = floatSpin(e) * (1f - ss(0.9f, 1f, k))   // the spin settles upright as he arrives
                    p.flipS = sin(a); p.flipC = cos(a); p.shadow = 0.2f
                    val mw = sin(t * 2.2f)   // slow-motion moonwalk strides
                    p.legLSwing = 6f + 22f * mw; p.legRSwing = 6f - 22f * mw; p.legLLift = 5f + 6f * maxOf(0f, mw); p.legRLift = 5f + 6f * maxOf(0f, -mw)
                    p.armLRaise = 60f - 25f * mw; p.armRRaise = 60f + 25f * mw; p.armLElbow = -30f; p.armRElbow = -30f
                    val b = bounceAt(e)
                    p.squashX = 1f + 0.12f * b; p.squashY = 1f - 0.1f * b; p.eyeOpen = 1f + 0.35f * b; p.mouthOpen = 0.2f + 0.4f * b
                    p.zgPuff = maxOf(bell(0f, 0.08f, k), bell(0.9f, 1f, k), 0.6f * b)
                    p.mouthSmile = 1f; if (b < 0.1f && k in 0.2f..0.8f) p.eyesHappy = if (sin(t * 0.7f) > 0.6f) 1f else 0f
                } else {      // a lazy somersault on the way, soft puffs from the backpack at the start and the end
                    p.shadow = 0.4f
                    val a = ss(0.2f, 0.8f, k) * 2f * PI.toFloat()
                    p.flipS = sin(a); p.flipC = cos(a)
                    p.armLRaise = 80f + 20f * sin(t * 2f); p.armRRaise = 80f + 20f * sin(t * 2f + 1f)
                    p.legLSwing = 12f; p.legRSwing = 18f; p.legLLift = 6f; p.legRLift = 9f
                    p.zgPuff = maxOf(bell(0f, 0.25f, k), bell(0.75f, 1f, k))
                    p.mouthSmile = 1f; p.mouthOpen = 0.25f; if (k in 0.35f..0.65f) p.eyesHappy = 1f
                }
            }
        }
    }
}
