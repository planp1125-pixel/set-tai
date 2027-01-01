package com.combo.monkeycompanion.rig

import com.combo.monkeycompanion.brain.SigPose
import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.KaavalVeeran
import com.combo.monkeycompanion.character.Professor
import com.combo.monkeycompanion.character.Natya
import com.combo.monkeycompanion.character.Veera
import com.combo.monkeycompanion.character.Tara
import com.combo.monkeycompanion.character.Appu
import com.combo.monkeycompanion.character.Zoe
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * v10.106 the new moves of the signature intros and exits (brain.Signatures): drawn on top of the body's own idle look
 * with the shared pose slots every body understands (arms, legs, head, face, puff, rocket, jets, skateboard, Zzz,
 * notes, hearts, after-images). [k] is the leg's progress 0..1, [t] the clock.
 */
object SignaturePoses {
    private const val TAU = (2 * PI).toFloat()
    private fun ss(e0: Float, e1: Float, x: Float): Float { val q = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return q * q * (3f - 2f * q) }
    private fun bell(a: Float, b: Float, x: Float): Float = if (x <= a || x >= b) 0f else sin((x - a) / (b - a) * PI.toFloat())
    private fun plateau(a: Float, b: Float, x: Float, edge: Float = 0.2f): Float {
        val w = (b - a) * edge
        return ss(a, a + w, x) * (1f - ss(b - w, b, x))
    }

    fun pose(p: Pose, ch: Character, kind: Int, k: Float, t: Float, c: AnimContext) {
        when (kind) {
            SigPose.RUN -> run(p, t, 1f)
            SigPose.FLOAT -> {
                val f = sin(t * 5f)
                p.armLRaise = 85f + 18f * f; p.armRRaise = 85f + 18f * f; p.armLElbow = 10f; p.armRElbow = 10f
                p.legLSwing = 4f; p.legRSwing = 4f; p.legLLift = 3f; p.legRLift = 1f
                p.bodyY += 2f * sin(t * 3f); p.eyesHappy = 1f; p.mouthSmile = 1f; p.shadow *= 0.5f
            }
            SigPose.FLY -> {
                p.armRRaise = 172f; p.armRElbow = 0f; p.armLRaise = 40f; p.armLElbow = -10f
                p.bodyRot = 20f; p.legLSwing = -6f; p.legRSwing = 6f; p.legLLift = 4f; p.legRLift = 8f
                p.capeWind = 1f; p.mouthSmile = 1f; p.lookX = 3f; p.shadow = 0f
            }
            SigPose.JETS -> {
                p.jets = 1f; p.armLRaise = 32f; p.armRRaise = 32f; p.armLElbow = 18f; p.armRElbow = 18f
                p.legLSwing = 3f; p.legRSwing = 3f; p.bodyY += 1.5f * sin(t * 13f); p.bodyRot = 3f * sin(t * 4f)
                p.palmGlow = 0.4f; p.shadow *= 0.4f
            }
            SigPose.PAATI_WALK -> {   // v10.127 small quick steps with a waddle
                val a = sin(t * 9f)
                p.legLLift = 6f * maxOf(0f, a); p.legRLift = 6f * maxOf(0f, -a); p.bodyRot = 4f * a; p.headRot = -2.5f * a
                p.armLRaise = 20f + 12f * a; p.armRRaise = 20f - 12f * a; p.mouthSmile = 0.8f
            }
            SigPose.CAMO_APPEAR -> com.combo.monkeycompanion.character.Camo.appear(p, k, t)   // v10.129
            SigPose.CAMO_VANISH -> com.combo.monkeycompanion.character.Camo.vanish(p, k, t)
            SigPose.HEN_HOP -> {
                val a = kotlin.math.abs(sin(k * 15.7f)); p.bodyY = -14f * a; p.squashY = 0.94f + 0.1f * a; p.squashX = 1.05f - 0.08f * a; p.shadow = 1f - 0.4f * a; p.dvAura = 0.6f * a
                p.armLRaise = 40f + 70f * a; p.armRRaise = 40f + 70f * a; p.bodyRot = 3f * sin(k * 15.7f); p.mouthOpen = 0.4f * a
            }
            SigPose.FROG_HOP -> {
                val a = kotlin.math.abs(sin(k * 9.42f)); p.bodyY = -30f * a; p.squashY = 0.88f + 0.2f * a; p.squashX = 1.1f - 0.16f * a; p.shadow = 1f - 0.5f * a
                p.legLSwing = 16f * a; p.legRSwing = 16f * a; p.armLRaise = 30f + 50f * a; p.armRRaise = 30f + 50f * a; p.dvSpell = 0f; p.mouthSmile = 1f
            }
            SigPose.PANDA_ROLL -> com.combo.monkeycompanion.character.Bubbu.roll(p, t)   // v10.127
            SigPose.AUTO_DRIVE -> {   // v10.127 wheels spinning, a honk, leaning into the brakes at the end
                p.armRRaise = 32f; p.armRElbow = 14f; p.armLRaise = 22f; p.armLElbow = -48f; p.dvAura = 1f; p.dvSmoke = 1f; p.dvFire = 1f
                p.dvSpell = if (k in 0.15f..0.3f || k in 0.4f..0.6f) 1f else 0f; p.bodyRot = -5f + 15f * bell(0.75f, 1f, k); p.mouthSmile = 1f
            }
            SigPose.SKATE -> {
                p.skate = 1f; p.bodyY += 3f; p.armLRaise = 62f; p.armRRaise = 50f; p.armLElbow = 8f; p.armRElbow = -12f
                p.legLSwing = 8f; p.legRSwing = 10f; p.bodyRot = 4f
                val push = bell(0.15f, 0.4f, k)                       // one push off the ground
                p.legRLift += 7f * push; p.mouthSmile = 1f
            }
            SigPose.TIPTOE -> {
                val st = t * 3.2f; val a = sin(st)
                p.bodyY += 4f; p.squashY = 0.97f
                p.legLLift = 6f * maxOf(0f, a); p.legRLift = 6f * maxOf(0f, -a); p.legLSwing = 8f + 6f * a; p.legRSwing = 8f - 6f * a
                p.armLRaise = 58f; p.armRRaise = 58f; p.armLElbow = -95f; p.armRElbow = -95f
                p.lookX = 4f * sin(t * 1.7f); p.eyeOpen = 0.75f; p.browAngle = 8f; p.mouthSmile = 0.2f
            }
            SigPose.ZIP -> {
                run(p, t, 2.6f); p.bodyRot = 18f; p.clones = 0.85f; p.armLRaise = -6f; p.armRRaise = -6f; p.armLElbow = 20f; p.armRElbow = 20f
                p.eyeOpen = 1.2f; p.mouthOpen = 0.3f
            }
            SigPose.GLIDE -> {
                p.legLSwing = 2f; p.legRSwing = 2f; p.legLLift = 1.5f; p.legRLift = 1.5f
                p.armLRaise = 22f; p.armRRaise = 22f; p.armLElbow = 12f; p.armRElbow = 12f; p.mouthSmile = 1f; p.bodyRot = 2f
            }
            SigPose.FLAP -> {
                val f = sin(t * 15f)
                p.armLRaise = 70f + 55f * f; p.armRRaise = 70f + 55f * f; p.armLElbow = 10f; p.armRElbow = 10f
                p.legLLift = 4f; p.legRLift = 4f; p.bodyRot = 8f; p.earWiggle = f; p.shadow = 0f; p.mouthSmile = 1f
                if (ch.id == "gajju" && k in 0.5f..0.78f) p.spinX = cos(ss(0.5f, 0.78f, k) * TAU).let { if (abs(it) < 0.3f) (if (it < 0f) -0.3f else 0.3f) else it }
            }
            SigPose.SWING -> {
                val sw = sin(k * PI.toFloat())
                p.armRRaise = 176f; p.armRElbow = 0f; p.armLRaise = 70f + 30f * sw; p.armLElbow = -10f
                p.legLSwing = 6f + 10f * sw; p.legRSwing = 2f + 10f * sw; p.legLLift = 6f; p.legRLift = 4f
                p.bodyRot = -14f + 28f * k; p.mouthOpen = 0.5f * sw; p.eyesHappy = sw; p.shadow = 0f
            }
            SigPose.HELLO -> {
                p.armRRaise = 150f; p.armRElbow = -30f + 28f * sin(t * 11f)
                p.mouthSmile = 1f; p.mouthOpen = 0.35f; p.eyesHappy = 0.6f
            }
            SigPose.BYE, SigPose.WICKED_BYE -> {
                p.armRRaise = 148f; p.armRElbow = -26f + 24f * sin(t * 9f)
                p.mouthSmile = 1f; p.mouthOpen = 0.25f; p.eyesHappy = 1f; p.blush = 0.5f; p.headRot = 5f * sin(t * 4.5f)
                if (kind == SigPose.WICKED_BYE) { p.eyesHappy = 0f; p.wink = 1f; p.browAngle = 10f; p.tailRot = 30f; p.tailSway = sin(t * 8f) }
            }
            SigPose.BOW -> {
                val b = plateau(0.08f, 0.85f, k, 0.3f)
                p.armRRaise = 14f + 26f * b; p.armRElbow = -8f - 100f * b          // hand to the chest
                p.armLRaise = 14f + 86f * b; p.armLElbow = 10f                      // the other arm swept out
                p.squashY = 1f - 0.08f * b; p.headY += 7f * b; p.lookY = 3f * b; p.bodyY += 2f * b
                p.eyesHappy = b; p.mouthSmile = 1f
                if (ch.id == "mask") p.hat = b
            }
            SigPose.JUGGLE -> {
                p.bananas = ss(0f, 0.1f, k) * (1f - ss(0.92f, 1f, k)); p.propT = t
                val a = sin(t * 9f)
                p.armLRaise = 62f + 22f * a; p.armRRaise = 62f - 22f * a; p.armLElbow = -40f; p.armRElbow = -40f
                p.lookY = -4f; p.mouthSmile = 1f; p.mouthOpen = 0.3f; p.tailSway = sin(t * 6f)
            }
            SigPose.SALUTE -> {
                val e = plateau(0f, 1f, k, 0.2f)
                p.armRRaise = 14f + 136f * e; p.armRElbow = -8f - 112f * e; p.mouthSmile = 1f; p.eyesHappy = 0.3f; p.headRot = -3f * e
            }
            SigPose.KISS -> {
                val out = ss(0.35f, 0.6f, k)
                p.armRRaise = 60f + 70f * out; p.armRElbow = -120f + 100f * out
                p.hearts = bell(0.4f, 1f, k); p.eyesHappy = 1f; p.blush = 1f; p.mouthOpen = 0.2f * (1f - out); p.mouthSmile = 1f
            }
            SigPose.SHAKA -> {
                p.armRRaise = 100f; p.armRElbow = -30f + 10f * sin(t * 12f); p.mouthSmile = 1f; p.eyesHappy = 1f; p.bodyRot = 4f
            }
            SigPose.KNEEL -> {
                val down = 1f - ss(0.7f, 1f, k)
                p.bodyY += 14f * down; p.legLSwing = -8f * down; p.legRSwing = 28f * down; p.legRLift = 4f * down
                p.armRRaise = 18f; p.armRElbow = 8f; p.armLRaise = 100f * down + 14f; p.armLElbow = -10f
                p.headRot = -5f * down; p.lookY = 2f * down; p.mouthSmile = 0.4f
            }
            SigPose.HERO -> {
                p.armLRaise = 42f; p.armRRaise = 42f; p.armLElbow = -105f; p.armRElbow = -105f
                p.legLSwing = 10f; p.legRSwing = 10f; p.mouthSmile = 1f; p.headRot = 4f; p.capeWind = 0.5f + 0.5f * sin(t * 3f)
            }
            SigPose.LICK_PAW -> {
                p.bodyY += 6f; p.squashY = 0.95f
                val lick = sin(t * 9f)
                p.armRRaise = 74f; p.armRElbow = -122f + 6f * lick; p.headRot = 9f; p.headY += 1f
                p.eyesHappy = 1f; p.mouthOpen = 0.15f + 0.1f * lick; p.tailSway = sin(t * 2.5f); p.tailRot = 20f
            }
            SigPose.CHEESE -> {
                val up = ss(0f, 0.2f, k)
                p.armRRaise = 14f + 121f * up; p.armRElbow = -8f - 22f * up; p.eyeOpen = 1.25f; p.mouthSmile = 1f; p.mouthOpen = 0.35f
                p.bodyY += -3f * bell(0.15f, 0.45f, k); p.eyesHappy = if (k > 0.5f) 1f else 0f
            }
            SigPose.TRUMPET -> {
                p.lookY = -4f; p.headY += -2f; p.headRot = -4f
                p.armLRaise = 92f; p.armRRaise = 92f; p.armLElbow = 15f; p.armRElbow = 15f
                p.mouthOpen = 0.8f * plateau(0.1f, 0.8f, k); p.eyesHappy = 1f; p.notes = bell(0.1f, 1f, k)
                p.bodyY += -3f * bell(0.05f, 0.4f, k); p.earWiggle = sin(t * 12f)
            }
            SigPose.YAWN -> {
                val e = plateau(0f, 0.85f, k, 0.3f)
                p.armLRaise = 14f + 158f * e; p.armRRaise = 14f + 158f * e; p.armLElbow = 0f; p.armRElbow = 0f
                p.mouthOpen = 1f * e; p.eyeOpen = 1f - 0.9f * e; p.squashY = 1f + 0.05f * e; p.tailRot = 40f * e
            }
            SigPose.CURL_SLEEP -> {
                val d = ss(0f, 0.35f, k)
                p.bodyY += 10f * d; p.squashY = 1f - 0.18f * d; p.squashX = 1f + 0.12f * d
                p.armLRaise = 40f; p.armRRaise = 40f; p.armLElbow = -100f * d; p.armRElbow = -100f * d
                p.eyeOpen = 1f - d; p.eyesHappy = 0f; p.headY += 6f * d; p.zzz = d; p.mouthSmile = 0.5f; p.tailRot = -20f * d
            }
            SigPose.ROCKET_PREP -> {
                p.rocket = ss(0f, 0.2f, k)
                p.armLRaise = 55f; p.armLElbow = -70f; p.armRRaise = 55f; p.armRElbow = -70f; p.legLSwing = 18f; p.legRSwing = 18f
                p.mouthSmile = 0.9f; p.lookY = 1f
                if (k > 0.4f) { p.flame = 0.18f + 0.1f * abs(sin(t * 40f)); p.bodyX += 1.5f * sin(t * 70f); p.eyeOpen = 1.4f; p.mouthOpen = 0.35f; p.lookY = 4f }
            }
            SigPose.ROCKET_UP -> {
                p.rocket = 1f; p.flame = 0.8f + 0.2f * abs(sin(t * 33f)); p.squashY = 1.06f; p.squashX = 0.95f
                p.armRRaise = 160f + 15f * sin(t * 14f); p.armRElbow = 5f; p.armLRaise = 55f; p.armLElbow = -70f
                p.legLSwing = 18f; p.legRSwing = 18f; p.eyesHappy = 1f; p.mouthOpen = 0.7f; p.mouthSmile = 1f; p.shadow = 0f
            }
            SigPose.POOF -> {
                if (k < 0.45f) {
                    p.armRRaise = 145f + 22f * sin(t * 12f); p.armRElbow = 18f * sin(t * 12f); p.eyesHappy = 1f; p.mouthSmile = 1f; p.mouthOpen = 0.4f
                    if (ch.id == "mask") { p.hat = 1f; p.wand = 1f }
                } else {
                    val q = ss(0.45f, 0.55f, k)
                    p.squashY = 1f - 0.16f * q; p.squashX = 1f + 0.1f * q; p.bodyY += 6f * q; p.eyeOpen = 0f; p.mouthSmile = 0.8f
                    p.puff = ss(0.5f, 1f, k); p.fade *= 1f - ss(0.53f, 0.66f, k)
                }
            }
            SigPose.POOF_IN -> {
                p.puff = if (k < 0.85f) 0.3f + 0.7f * k / 0.85f else 0f
                val ta = ss(0.35f, 0.7f, k)
                p.armLRaise = 14f + 130f * ta; p.armRRaise = 14f + 130f * ta; p.armLElbow = 0f; p.armRElbow = 0f
                p.eyesHappy = ta; p.mouthSmile = 1f; p.mouthOpen = 0.4f * ta
                if (ch.id == "mask") p.wand = ta
            }
            SigPose.FOLD_HANDS -> {
                val e = plateau(0f, 1f, k, 0.25f)
                p.armLRaise = 14f + 22f * e; p.armRRaise = 14f + 22f * e; p.armLElbow = -8f - 112f * e; p.armRElbow = -8f - 112f * e
                p.headY += 3f * e; p.eyesHappy = e; p.mouthSmile = 1f; p.blush = 0.4f * e
            }
            SigPose.RISE -> {
                val e = ss(0f, 0.85f, k)
                p.bodyY += 38f * (1f - e); val s = sin(t * 8f)
                p.armLRaise = 120f + 30f * s; p.armRRaise = 120f - 30f * s; p.armLElbow = -20f; p.armRElbow = -20f
                p.mouthSmile = 1f; p.eyesHappy = e; p.shadow *= e
            }
            SigPose.DIVE -> {
                val hop = bell(0f, 0.32f, k); val down = ss(0.28f, 0.8f, k)
                p.bodyY += -10f * hop + 44f * down; p.armLRaise = 170f; p.armRRaise = 170f; p.armLElbow = 0f; p.armRElbow = 0f
                p.squashY = 1f + 0.08f * down; p.squashX = 1f - 0.06f * down; p.eyesHappy = 1f; p.mouthSmile = 1f; p.shadow *= 1f - down
            }
            SigPose.LOOK_AROUND -> {
                p.bodyY += 3f; p.lookX = 5f * sin(k * TAU * 1.5f); p.headRot = 10f * sin(k * TAU * 1.5f)
                p.eyeOpen = 0.8f; p.browAngle = 8f; p.armLRaise = 50f; p.armRRaise = 50f; p.armLElbow = -95f; p.armRElbow = -95f
                p.tailRot = 35f; p.tailSway = sin(t * 4f)
            }
            SigPose.SKID -> {
                val e = 1f - ss(0.5f, 1f, k)
                p.bodyRot = -14f * e; p.legLSwing = 20f * e; p.legRSwing = 6f; p.armLRaise = 100f * e + 14f; p.armRRaise = 100f * e + 14f
                p.bodyX += 2f * sin(t * 60f) * e; p.eyeOpen = 1.3f; p.mouthOpen = 0.4f * e
            }
            SigPose.SNEEZE -> {
                val build = ss(0f, 0.4f, k); val achoo = bell(0.42f, 0.7f, k)
                p.headRot = -12f * build * (1f - ss(0.42f, 0.5f, k)) + 12f * achoo; p.eyeOpen = 1f - 0.75f * build
                p.mouthOpen = 0.35f * build + 0.6f * achoo; p.sneeze = achoo
                if (k > 0.7f) { p.armLRaise = 70f; p.armRRaise = 70f; p.armLElbow = -115f; p.armRElbow = -115f; p.eyesHappy = 1f; p.blush = 1f; p.mouthOpen = 0f }
            }
            SigPose.BOOT -> {
                val on = ss(0.55f, 0.7f, k)
                val flick = if (k in 0.3f..0.55f) (if (((k * 40f).toInt() % 2) == 0) 1f else 0.1f) else 0f
                p.eyeOpen = maxOf(0.05f, maxOf(on, flick)); p.eyesHappy = if (k > 0.85f) 1f else 0f
                p.bodyX += if (k in 0.3f..0.5f) 2f * sin(t * 80f) else 0f
                p.armLRaise = 14f + 20f * on; p.armRRaise = 14f + 136f * ss(0.72f, 0.82f, k); p.armRElbow = -30f + 25f * sin(t * 11f) * ss(0.78f, 0.85f, k)
                p.mouthSmile = on; p.headRot = -6f * (1f - on)
            }
            SigPose.SHUTDOWN -> {
                val wave = 1f - ss(0.3f, 0.4f, k); val slump = ss(0.4f, 0.9f, k)
                p.armRRaise = 14f + 134f * wave; p.armRElbow = -26f * wave + 20f * sin(t * 9f) * wave
                p.headY += 4f * slump; p.headRot = -8f * slump; p.eyeOpen = 1f - 0.95f * slump; p.squashY = 1f - 0.04f * slump
                p.armLRaise = 14f - 6f * slump; p.lowPower = slump; p.mouthSmile = 1f - 0.8f * slump
            }
            SigPose.THUD -> {
                val fall = 1f - ss(0.3f, 0.45f, k); val sq = bell(0.4f, 0.9f, k)
                p.squashY = 1f + 0.08f * fall - 0.14f * sq; p.squashX = 1f + 0.1f * sq
                p.armLRaise = 70f; p.armRRaise = 70f; p.eyeOpen = 1f + 0.3f * sq
            }
            SigPose.ARMS_FOLD -> {
                p.armLRaise = 40f; p.armRRaise = 40f; p.armLElbow = -122f; p.armRElbow = -122f
                p.headY += 3f * bell(0.2f, 0.6f, k); p.mouthSmile = 1f; p.eyesHappy = if (k > 0.5f) 1f else 0.3f
            }
            SigPose.VANAKKAM -> Natya.vanakkam(p, k * Natya.VANAKKAM_SECS)
            SigPose.NATYA_WALK -> { Natya.dance(p, t * 1.3f, t, 0.6f); p.dvSmoke = maxOf(p.dvSmoke, 0.5f * abs(sin(t * 6f))) }
            SigPose.NATYA_BOW -> Natya.bow(p, k * 1.4f, 1.4f)
            SigPose.VEERA_WALK -> {   // walking in, the kambu spinning at her side
                Veera.sideCircles(p, t, 2.2f)
                val ph = t * 9f; val a = sin(ph)
                p.legLSwing = 16f * a; p.legRSwing = -16f * a; p.legLLift = 4f * maxOf(0f, a); p.legRLift = 4f * maxOf(0f, -a)
                p.bodyY = -1.5f * abs(sin(ph)); p.bodyRot = 3f
            }
            SigPose.VEERA_SALUTE -> Veera.salute(p, k * 2.6f)
            SigPose.VEERA_WHIRL_OUT -> {   // the whirl speeds up, she spins round and round into a blur
                Veera.twoHandWhirl(p, t, 1.6f + 3f * ss(0f, 0.6f, k))
                p.kbBlur = 1f
                p.spinX = cos(ss(0.25f, 1f, k) * 5f * TAU)
                p.eyesHappy = 1f; p.mouthOpen = 0.3f
            }
            SigPose.APPU_DESCEND -> {   // drifting in from the side, tumbling slowly head over heels, then a puff to settle
                Appu.float(p, t, Appu.HOVER + 6f * (1f - ss(0.6f, 1f, k)))
                Appu.flip(p, ss(0f, 0.78f, k) * 1f)
                p.zgPuff = maxOf(bell(0.7f, 0.95f, k), 0.3f * (1f - ss(0f, 0.2f, k)))
                p.armLRaise = 70f + 20f * sin(t * 2f); p.armRRaise = 70f + 20f * sin(t * 2f + 1f)
                p.lookY = 3f; p.mouthSmile = 1f; p.mouthOpen = 0.2f
            }
            SigPose.APPU_ASCEND -> {   // puffs up and drifts away, waving
                Appu.float(p, t, Appu.HOVER + 6f * ss(0f, 0.3f, k))
                p.zgPuff = 1f
                p.armRRaise = 150f + 18f * sin(t * 6f); p.armRElbow = -20f; p.eyesHappy = 1f; p.mouthOpen = 0.25f
            }
            SigPose.TARA_DROP -> {   // falling in from the top, a somersault on the way
                Tara.flip(p, Tara.FLIP_UP + (Tara.FLIP_DOWN - Tara.FLIP_UP) * k, t, Tara.Bal())
                p.bodyY = 0f; p.shadow = 0f
            }
            SigPose.TARA_LAND -> {   // landed on the rope: knees take it, a big wobble, then ta-da
                val b = Tara.Bal().also { it.err = 26f * exp(-k * 4f) * sin(k * 15f); it.lean = it.err; it.effort = (abs(it.err) / 14f).coerceIn(0f, 1f) }
                if (k < 0.7f) Tara.flip(p, Tara.FLIP_DOWN + (1f - Tara.FLIP_DOWN) * (k / 0.7f), t, b) else Tara.taDa(p, (k - 0.7f) / 0.3f, t, b)
                p.shadow = 0f
            }
            SigPose.TARA_BOUNCE -> { Tara.hop(p, (k * 2f) % 1f, t, Tara.Bal()); p.bodyY *= 0.6f; p.shadow = 0f }
            SigPose.TARA_FLYUP -> {   // shooting up, arms high, toes pointed, waving
                Tara.hop(p, 0.5f, t, Tara.Bal()); p.bodyY = 0f; p.shadow = 0f
                com.combo.monkeycompanion.character.Veera.arm(p, false, 32f + 6f * sin(t * 11f), -100f, 1f)
            }
            // v10.111 Kaaval Veeran on Vellai
            SigPose.KAAVAL_GALLOP -> KaavalVeeran.ride(p, t, 1f, 2.4f, 0.7f)
            SigPose.KAAVAL_REAR -> {   // she slows, rears up with a neigh, the lantern held high flares
                val q = k.coerceIn(0f, 1f)
                val e = ((q - 0f) / 0.3f).coerceIn(0f, 1f)
                KaavalVeeran.ride(p, t, 0.6f * (1f - e * e * (3f - 2f * e)), 2.4f, 1f)
                p.kvRear = if (q < 0.75f) kotlin.math.sin(q / 0.75f * Math.PI.toFloat()) else 0f
                p.kvGlow = if (q > 0.4f) kotlin.math.sin((q - 0.4f) / 0.6f * Math.PI.toFloat()) else 0f
            }
            SigPose.KAAVAL_LAND -> {   // a puff of dust (Vellai trots off), then his salute
                KaavalVeeran.salute(p, (k * 1.8f - 0.25f).coerceAtLeast(0f), 1.55f, t)
                p.puff = if (k < 0.22f) 1.2f * kotlin.math.sin(k / 0.22f * Math.PI.toFloat()) else 0f
            }
            SigPose.KAAVAL_SALUTE -> KaavalVeeran.salute(p, k * 1.4f, 1.4f, t)
            // v10.112 Professor: appearing out of / vanishing into his own coloured smoke (the body fades in a layer, the cloud stays)
            SigPose.PROF_POOF_IN -> {
                Professor.stand(p, t)
                p.pfSmoke = ss(0f, 0.05f, k) * (1f - ss(0.62f, 0.95f, k)); p.pfSmokeK = (k * 0.95f).coerceIn(0f, 1f)
                p.pfGone = 1f - ss(0.2f, 0.38f, k); p.shadow *= 1f - p.pfGone
                val fan = bell(0.35f, 0.9f, k)
                Veera.arm(p, true, -30f + 10f * fan * sin(t * 14f), -40f - 40f * fan, -1f, p.armStretch)
                p.eyeOpen = if (k < 0.7f) 0.2f else 1f; p.mouthOpen = if (k in 0.42f..0.66f) 0.5f else 0.1f
                p.pfCough = bell(0.42f, 0.72f, k)
            }
            SigPose.PROF_GLASSES -> Professor.pushGlasses(p, k, t)
            SigPose.PROF_FIZZ -> {   // the flask starts to fizz and rattle, a nervous look at you
                Professor.check(p, 0.4f + 0.2f * k, t)
                p.pfFizz = ss(0f, 0.5f, k); p.pfShake = ss(0.4f, 1f, k); p.pfHue = Professor.PURPLE * ss(0f, 0.3f, k)
                if (k > 0.45f) { p.pfSquint = 0f; p.lookX = 0f; p.lookY = 0f; p.headRot = 0f; p.eyeOpen = 1.3f; p.mouthSmile = -0.2f; p.mouthOpen = 0f; p.browY = -3f; p.browAngle = -3f }
            }
            SigPose.PROF_POOF_OUT -> {
                Professor.check(p, 0.6f, t)
                p.pfFizz = 1f; p.pfShake = 1f; p.pfHue = Professor.PURPLE; p.eyeOpen = 1.3f; p.mouthSmile = -0.2f; p.browY = -3f; p.lookX = 0f; p.lookY = 0f; p.pfSquint = 0f
                p.pfSmoke = ss(0f, 0.06f, k) * (1f - ss(0.6f, 0.95f, k)); p.pfSmokeK = k
                p.pfGone = ss(0.1f, 0.28f, k); p.shadow *= 1f - p.pfGone
            }
            // v10.114 Zoe and her painted door
            SigPose.ZOE_WAIT -> Zoe.stand(p, t)
            SigPose.ZOE_STEP_OUT -> { Zoe.stand(p, t); val q = (k * 3f).coerceAtMost(1f); p.legLLift = 5f * bell(0f, 0.5f, q); p.legRLift = 5f * bell(0.4f, 0.9f, q); p.eyesHappy = if (k > 0.5f) 1f else 0f }
            SigPose.ZOE_PAINT_DOOR -> {
                val u = ss(0.05f, 0.75f, k)
                Zoe.aim(p, -0.6f + 1.2f * u, 1.9f - 1.6f * sin(u * Math.PI.toFloat()), if (k in 0.05f..0.98f) 1f else 0f, t, 0.5f)
                p.spHue = if (k < 0.75f) Zoe.YELLOW else Zoe.TEAL
            }
            SigPose.ZOE_STEP_IN -> { Zoe.stand(p, t); p.legLLift = 5f * bell(0.2f, 0.5f, k); p.legRLift = 5f * bell(0.45f, 0.75f, k); p.eyesHappy = 1f; p.mouthOpen = 0.3f }
            SigPose.KAAVAL_MOUNT -> {   // a puff of dust and he is up on Vellai
                if (k > 0.45f) KaavalVeeran.ride(p, t, 0.4f * k, 2.4f, 0.7f)
                p.puff = 1.2f * kotlin.math.sin(k.coerceIn(0f, 1f) * Math.PI.toFloat())
            }
            else -> Unit
        }
        if (ch.id == "chameleon") { if (kind == SigPose.HELLO || kind == SigPose.BYE) { p.dvAura = 1f; p.headRot = -3f }; com.combo.monkeycompanion.character.Camo.onBranch(p) }
        if (ch.id == "hen") com.combo.monkeycompanion.character.Clucky.onNest(p)
        if (ch.id == "auto") com.combo.monkeycompanion.character.AutoAnna.seat(p)   // v10.127 he never leaves his seat
    }

    /** A running cycle; [speed] 1 = brisk. */
    private fun run(p: Pose, t: Float, speed: Float) {
        val ph = t * 12f * speed; val a = sin(ph)
        p.legLSwing = 22f * a; p.legRSwing = -22f * a; p.legLLift = 5f * maxOf(0f, a); p.legRLift = 5f * maxOf(0f, -a)
        p.armLRaise = 14f - 30f * a; p.armRRaise = 14f + 30f * a; p.armLElbow = -40f; p.armRElbow = -40f
        p.bodyY += -2f * abs(sin(ph)); p.bodyRot = 5f; p.mouthSmile = 1f
    }
}
