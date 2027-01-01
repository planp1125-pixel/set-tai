package com.combo.monkeycompanion.visits

import android.graphics.Canvas
import com.combo.monkeycompanion.brain.MonkeyState
import com.combo.monkeycompanion.brain.PowerFlight
import com.combo.monkeycompanion.brain.PowerPhase
import com.combo.monkeycompanion.brain.PowerStep
import com.combo.monkeycompanion.brain.Superpower
import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.Wear
import com.combo.monkeycompanion.engine.CharacterProfiles
import com.combo.monkeycompanion.rig.AnimContext
import com.combo.monkeycompanion.rig.MonkeyRig
import com.combo.monkeycompanion.rig.Particles
import com.combo.monkeycompanion.rig.Pose
import com.combo.monkeycompanion.rig.PowerEmitter
import com.combo.monkeycompanion.rig.ScreenFx
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * v10.90.8: a "✨ Superpower" visit plays the sender's REAL power (the same flight, jets, bolts and screen
 * effects as on their own phone), full screen on the friend's phone. The power comes from the message
 * (the sender picked it); an older message without one uses the character's own first power. A body
 * with no powers keeps the old rings.
 */
internal class VisitPowerShow private constructor(
    private val character: Character,
    private val wear: Wear,
    val power: Superpower,
    private val plan: List<PowerStep>,
) {
    companion object {
        private const val START_X = 0.78f
        private const val TAIL_MS = 500L
        private val ID = Regex("^[a-z0-9_]{2,40}$")

        /** Powers the sender can pick (event-only ones like Bolt's low-battery droop are left out). */
        fun sendable(character: Character): List<Superpower> =
            character.powers.filter { it.randomPick && !it.isMove } + character.sendOnlyPowers   // v10.125 moves stay home; shows are send-only

        fun cleanId(raw: String?): String? = raw?.trim()?.takeIf { ID.matches(it) }

        fun powerFor(character: Character, id: String?): Superpower? =
            character.powers.firstOrNull { it.id == id } ?: character.hiddenPowers.firstOrNull { it.id == id }
                ?: character.sendOnlyPowers.firstOrNull { it.id == id } ?: sendable(character).firstOrNull()

        private fun planFor(power: Superpower, seed: Long): List<PowerStep> =
            power.plan(START_X, 0f, false, Random(seed))

        /** How long the reveal lasts for this message, or null when it isn't a real-power show. */
        fun durationMs(message: VisitMessage): Long? {
            if (message.kind != VisitKind.POWER) return null
            VisitCartoonShow.durationMs(message)?.let { return it }   // v10.125 the Billa & Chittu show runs the whole episode
            val pw = runCatching { powerFor(message.showCharacter(), message.showPowerId()) }.getOrNull() ?: return null
            val secs = planFor(pw, message.id).fold(0f) { a, s -> a + s.secs }
            return (secs * 1000f).toLong().coerceAtLeast(2_000L) + TAIL_MS
        }

        fun of(message: VisitMessage): VisitPowerShow? {
            if (message.kind != VisitKind.POWER) return null
            if (VisitCartoonShow.isCartoon(message)) return null   // v10.125 played by VisitCartoonShow
            return runCatching {
                // v10.118 guest stars: the sender's character steps aside and the guest plays its own power
                val guest = GuestPower.decode(message.power) != null
                val ch = message.showCharacter()
                val pw = powerFor(ch, message.showPowerId()) ?: return null
                val wear = Wear(ch).also { if (!guest && message.wardrobe != null) it.decode(message.wardrobe) }
                VisitPowerShow(ch, wear, pw, planFor(pw, message.id))
            }.getOrNull()
        }
    }

    private val renderer = character.newRenderer().also { it.wear = wear }
    private val profile = CharacterProfiles.of(character)
    private val rig = MonkeyRig()
    private val pose = Pose()
    private val anim = AnimContext()
    private val flight = PowerFlight()
    private val particles = Particles()
    private val emitter = PowerEmitter(particles)
    private val screenFx = ScreenFx()

    private fun drawFx(canvas: Canvas, w: Float, h: Float, nx: Float, ny: Float, t: Float, density: Float) {
        rig.handPoint(character.id == "kaaval", hand)   // his lantern is in his right hand (screen left)
        eye[0] = 0f; eye[1] = -41f; rig.head.mapPoints(eye)
        screenFx.powerId = power.id
        screenFx.aim(renderer, rig, pose, 0f, 0f, flight.index)
        screenFx.draw(canvas, w, h, flight.phase, flight.k, t, flight.crashed, nx, ny, hand[0], hand[1], density,
            eye[0], eye[1], if (facing < 0f) -1 else 1, dark = darkMode())
        // v10.125 Natya's five mirror clones and Kutti Satan's shadow clones use the whole screen
        if (com.combo.monkeycompanion.rig.WideClones.handles(power.id))
            com.combo.monkeycompanion.rig.WideClones.draw(canvas, renderer, rig, pose, t, power.id, w, h, nx, ny, 0f, 0f)
    }

    /** v10.100: the friend's phone is in dark mode. */
    private fun darkMode(): Boolean = (android.content.res.Resources.getSystem().configuration.uiMode and
        android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
    /**
     * v10.121.3 sounds the show asks for (volume, rate): Karuppu's thunder cracks at each lightning strike and rumbles
     * far off before the first, as on the sender's phone. The view that hosts the show plays them.
     */
    var onThunder: ((Float, Float) -> Unit)? = null
    private var thunderK = -1f
    private fun thunderSound(ph: PowerPhase?, k: Float) {
        if (power.id != com.combo.monkeycompanion.rig.KaavalFx.THUNDER || ph != PowerPhase.CHARGE) { thunderK = -1f; return }
        val play = onThunder
        if (play != null && thunderK >= 0f && k > thunderK) {
            for ((i, at) in com.combo.monkeycompanion.character.KaavalVeeran.STRIKES.withIndex())
                if (thunderK < at && k >= at) runCatching { play(if (i == 1) 1f else 0.7f, if (i == 1) 0.9f else 1.06f) }
            val far = com.combo.monkeycompanion.character.KaavalVeeran.RUMBLE
            if (thunderK < far && k >= far) runCatching { play(0.3f, 0.6f) }
        }
        thunderK = k
    }

    /** Tests: the body is drawn here too, on its own, in the same frame (to check nothing covers it). */
    internal var debugBody: Canvas? = null
    internal val debugPose: Pose get() = pose
    internal val debugFlying: Boolean get() = flying

    private val hand = FloatArray(2)
    private val eye = FloatArray(2)
    private var lastMs = -1L
    private var px = Float.NaN
    private var py = Float.NaN
    private var vx = 0f
    private var vy = 0f
    private var facing = -1f
    private var flying = false

    private fun restart() {
        flight.begin(power, plan, false, START_X, 0f)
        emitter.reset(); particles.clear()
        anim.power = power; anim.crashed = false; anim.powerK = 0f; anim.speed = 0f; anim.heading = 0f
        lastMs = 0L; vx = 0f; vy = 0f; px = Float.NaN; py = Float.NaN; facing = -1f; flying = true
    }

    /** Draw the show [elapsedMs] into the reveal on a [w] x [h] canvas (screen pixels). */
    fun draw(canvas: Canvas, w: Float, h: Float, elapsedMs: Long, density: Float) {
        if (lastMs < 0L || elapsedMs < lastMs) restart()
        var dt = ((elapsedMs - lastMs) / 1000f).coerceIn(0f, 0.25f)
        lastMs = elapsedMs
        val frameDt = max(dt, 0.001f)
        while (flying && dt > 0f) {   // small steps so a late frame doesn't skip a whole leg
            val step = min(dt, 0.05f)
            if (!flight.update(step)) flying = false
            dt -= step
        }
        val scale = 0.64f * density * profile.drawScale
        val margin = 48f * density
        val ground = h - 36f * density
        val top = h * 0.14f
        val fx = if (flying) flight.x else START_X
        val fy = if (flying) flight.y else 0f
        val nx = margin + fx * max(1f, w - 2f * margin)
        val ny = ground - fy * max(1f, ground - top)
        if (!px.isNaN()) {
            val k = min(1f, frameDt * 10f)
            vx += ((nx - px) / frameDt - vx) * k; vy += ((ny - py) / frameDt - vy) * k
        }
        px = nx; py = ny
        val t = elapsedMs / 1000f
        if (flying) {
            val ph = flight.phase
            anim.powerPhase = ph; anim.powerK = flight.k; anim.powerLeg = flight.index; anim.crashed = flight.crashed
            anim.carveLean = flight.glideLean; anim.glideSpeed = flight.glideSpeed; anim.gliding = (flight.step?.glide ?: 0f) > 0f
            anim.sinceRing = emitter.sinceRing; anim.ringLeft = emitter.leftHand
            val sp = hypot(vx, vy)
            anim.speed = (sp / (900f * density)).coerceIn(0f, 1f)
            val moving = ph == PowerPhase.FLY || ph == PowerPhase.SPUTTER || ph == PowerPhase.TAKEOFF
            if (power.looks != 0) facing = power.looks.toFloat()
            val slow = if (profile.sideBody) 0.2f else 1f   // v10.130 Camo turns round even when he only walks
            if (moving && sp > 40f * density * slow) {
                anim.heading = Math.toDegrees(atan2(abs(vx).toDouble(), (-vy).toDouble())).toFloat()
                if (power.looks == 0 && abs(vx) > 60f * density * slow) facing = if (vx > 0f) 1f else -1f
            }
            character.fill(pose, MonkeyState.POWER, t, t, anim, wear)
        } else {
            character.fill(pose, MonkeyState.IDLE, t, t, anim, wear)
        }
        rig.layout(pose, nx, ny, scale, facing)
        (renderer as? com.combo.monkeycompanion.rig.MinminiRenderer)?.night = darkMode()
        (renderer as? com.combo.monkeycompanion.rig.SkeletonRenderer)?.night = darkMode()
        (renderer as? com.combo.monkeycompanion.rig.AlienRenderer)?.night = darkMode()
        if (flying) {
            emitter.frame(rig, pose, power, flight.phase, flight.index, flight.k, vx, vy, facing, scale, frameDt)
            thunderSound(flight.phase, flight.k)
        } else if (particles.active) particles.update(frameDt)
        // v10.121.3: the layers in the same order as the sender's own home screen: particles, then the power's screen
        // effect, then the body on top. Before this only a few effects went behind the body (Pei Kutti, Minmini, Zoe,
        // Zorp), so the ones that light or darken the whole screen covered it on the friend's phone and in Play's
        // preview: Karuppu's thunder painted its white flash and near-black night over Karuppasamy, so only the
        // lightning was seen. Particles were drawn over the body too.
        particles.draw(canvas)
        if (flying && screenFx.wants(flight.phase, power)) drawFx(canvas, w, h, nx, ny, t, density)   // v10.125 strong powers too
        if (flying) drawClones(canvas, w, nx, ny, t, flight.phase, scale)
        // tests: a first body pass brings the renderer's own per-frame state (hand points it keeps from the last draw)
        // up to this frame, so the show's body and the body on its own come out the same
        debugBody?.let { renderer.draw(it, rig, pose, t); it.drawColor(android.graphics.Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR) }
        renderer.draw(canvas, rig, pose, t)
        debugBody?.let { renderer.draw(it, rig, pose, t) }
    }

    /**
     * v10.105.4: copies of the body for powers that use them (Pose.clones), like the home-screen companion draws them:
     * an after-image trail while dodging, otherwise two copies beside her and a smaller one behind (Natya's mirror
     * clones). Before this the visit and its Replay showed only the one dancer.
     */
    private fun drawClones(canvas: Canvas, w: Float, nx: Float, ny: Float, t: Float, ph: PowerPhase, scale: Float) {
        val cl = pose.clones
        if (cl <= 0.02f) return
        if (com.combo.monkeycompanion.rig.WideClones.handles(power.id)) return   // v10.125 drawn across the screen (drawFx)
        if (ph == PowerPhase.DODGE || ph == PowerPhase.BLUR) {
            for (i in 3 downTo 1) {
                canvas.saveLayerAlpha(null, (70 * cl / i).toInt())
                canvas.translate(-facing * i * 14f * scale, 0f)
                renderer.draw(canvas, rig, pose, t - i * 0.08f)
                canvas.restore()
            }
            return
        }
        val spread = minOf(120f * scale, w * 0.3f) * cl
        for (i in 0 until 3) {
            canvas.saveLayerAlpha(null, (150 * cl).toInt())
            when (i) {
                0 -> canvas.translate(-spread, 0f)
                1 -> canvas.translate(spread, 0f)
                else -> { canvas.translate(nx, ny - 26f * scale * cl); canvas.scale(0.78f, 0.78f); canvas.translate(-nx, -ny) }
            }
            renderer.draw(canvas, rig, pose, t + i * 0.05f)
            canvas.restore()
        }
    }
}

/**
 * v10.118 guest stars: a power message can name another built-in character's power, carried in the existing power
 * field as "g__natya__rain" (the server already accepts any short id), so no server change is needed. The sender's
 * own character still arrives first and asks; then the guest plays its power.
 */
internal object GuestPower {
    private val ID = Regex("^[a-z0-9_]{2,40}$")
    private const val PREFIX = "g__"
    /** The wire id for [powerId] of guest [characterId], or null when it would be too long for the field. */
    fun encode(characterId: String, powerId: String): String? =
        "$PREFIX${characterId}__$powerId".takeIf { ID.matches(it) && !characterId.contains("__") }
    /** (guest character id, power id), or null for an ordinary power id. */
    fun decode(power: String?): Pair<String, String>? {
        if (power == null || !power.startsWith(PREFIX)) return null
        val rest = power.removePrefix(PREFIX)
        val split = rest.indexOf("__")
        if (split <= 0 || split + 2 >= rest.length) return null
        return rest.substring(0, split) to rest.substring(split + 2)
    }
}

/** The guest's character id when this message brings a guest star. */
internal val VisitMessage.guestId: String? get() = if (kind == VisitKind.POWER) GuestPower.decode(power)?.first else null

/** Who performs the power: the guest star, or the sender's own character. */
internal fun VisitMessage.showCharacter(): com.combo.monkeycompanion.character.Character =
    guestId?.let { com.combo.monkeycompanion.character.CharacterRegistry.all.firstOrNull { c -> c.id == it } } ?: renderCharacter()

/** The power id to play (the guest's own power id for a guest star). */
internal fun VisitMessage.showPowerId(): String? = GuestPower.decode(power)?.second ?: power

/** v10.116: what a surprise was, once watched: "Natya: Rain dance", or the shared power's own name. */
internal fun VisitMessage.surpriseTitle(): String {
    if (kind != VisitKind.POWER) return displayActionLabel()
    return runCatching {
        val ch = showCharacter()
        val pw = VisitPowerShow.powerFor(ch, showPowerId())
        if (pw != null) "${ch.name}: ${pw.title}" else displayActionLabel()
    }.getOrDefault(displayActionLabel())
}
