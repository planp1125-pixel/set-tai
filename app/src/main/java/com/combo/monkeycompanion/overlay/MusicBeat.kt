package com.combo.monkeycompanion.overlay

import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import android.os.SystemClock
import com.combo.monkeycompanion.character.Natya
import kotlin.math.sqrt

/**
 * v10.105 Natya's beat matching: listens to the loudness of the phone's own music output (Visualizer on the output
 * mix, session 0: levels only, never the microphone) and estimates the song's tempo from its loudness peaks. Writes
 * [Natya.Beat] (bpm, energy) so her dance follows the song: graceful for slow songs, wild for fast ones.
 * Needs RECORD_AUDIO (the app asks for it for voice chat); without it, or on phones that refuse the visualizer, it
 * does nothing and she dances at her own pace. Started and stopped by MonkeyView.musicTick().
 */
class MusicBeat(private val context: Context) {
    private var viz: Visualizer? = null
    private val hist = FloatArray(40)
    private var hi = 0
    private var filled = 0
    private var lastOnset = 0L
    private val onsets = LongArray(10)
    private var on = 0
    private var level = 0f

    val running: Boolean get() = viz != null

    fun start() {
        if (viz != null) return
        if (context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return
        viz = runCatching {
            Visualizer(0).apply {
                captureSize = Visualizer.getCaptureSizeRange()[0].coerceAtLeast(128)
                val rate = (Visualizer.getMaxCaptureRate() / 2).coerceAtMost(20_000)
                setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(v: Visualizer?, wave: ByteArray?, samplingRate: Int) { wave?.let { feed(it) } }
                    override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, samplingRate: Int) {}
                }, rate, true, false)
                enabled = true
            }
        }.getOrNull()
    }

    fun stop() {
        viz?.let { v -> runCatching { v.enabled = false }; runCatching { v.release() } }
        viz = null; filled = 0; on = 0; level = 0f
        Natya.Beat.bpm = 0f; Natya.Beat.energy = 0f
    }

    /** One waveform capture (8-bit unsigned PCM): loudness, a peak test against the last ~2 s, tempo from the peaks. */
    private fun feed(w: ByteArray) {
        var sum = 0.0
        for (b in w) { val x = ((b.toInt() and 0xFF) - 128) / 128.0; sum += x * x }
        val e = sqrt(sum / w.size.coerceAtLeast(1)).toFloat()
        var avg = 0f
        val n = filled.coerceAtLeast(1)
        for (i in 0 until filled) avg += hist[i]
        avg /= n
        hist[hi] = e; hi = (hi + 1) % hist.size; if (filled < hist.size) filled++
        level = level * 0.9f + e * 0.1f
        Natya.Beat.energy = (level * 3f).coerceIn(0f, 1f)
        val now = SystemClock.elapsedRealtime()
        if (filled >= 10 && e > avg * 1.3f && e > 0.04f && now - lastOnset > 280L) {
            lastOnset = now
            onsets[on % onsets.size] = now; on++
            if (on >= 5) {
                val m = minOf(on, onsets.size)
                val gaps = ArrayList<Long>(m)
                for (i in 1 until m) {
                    val a = onsets[(on - i) % onsets.size]; val b = onsets[(on - i - 1) % onsets.size]
                    gaps += a - b
                }
                gaps.sort()
                var bpm = 60_000f / gaps[gaps.size / 2].coerceAtLeast(1L)
                while (bpm < 70f) bpm *= 2f
                while (bpm > 170f) bpm /= 2f
                val old = Natya.Beat.bpm
                Natya.Beat.bpm = if (old < 50f) bpm else old * 0.7f + bpm * 0.3f
            }
        }
    }
}
