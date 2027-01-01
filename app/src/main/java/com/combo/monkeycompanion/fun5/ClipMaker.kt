package com.combo.monkeycompanion.fun5

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import com.combo.monkeycompanion.character.Character
import com.combo.monkeycompanion.character.Wear
import com.combo.monkeycompanion.v5.ClipLine
import com.combo.monkeycompanion.v5.ClipScript
import com.combo.monkeycompanion.v5.ClipStage
import java.io.File

/**
 * v5 "share a funny clip": the character's rig is drawn offscreen (never a screen recording) in its own place with its
 * own line and reaction (v10.120 [ClipStage] / [com.combo.monkeycompanion.v5.ClipLines]), frame by frame, then encoded to
 * H.264 MP4 with MediaCodec + MediaMuxer and handed to the Android share sheet (WhatsApp status is one of the targets
 * there). Nothing is posted automatically.
 */
class ClipRenderer(character: Character, wear: Wear?, val line: ClipLine) : com.combo.monkeycompanion.v5.ClipFrames {
    private val stage = ClipStage(character, wear, line)
    override val frameCount get() = ClipScript.frames

    /** Draws frame [i] into [c] (ClipScript.W x ClipScript.H). */
    override fun draw(c: Canvas, i: Int) = stage.draw(c, i)

    fun frame(i: Int): Bitmap = Bitmap.createBitmap(ClipScript.W, ClipScript.H, Bitmap.Config.ARGB_8888).also { draw(Canvas(it), i) }
}

object ClipMaker {
    const val MIME = "video/avc"

    /** Renders and encodes the clip; returns the MP4 file (in cache/clips) or throws. Run off the main thread. */
    fun encode(ctx: Context, r: com.combo.monkeycompanion.v5.ClipFrames, onProgress: (Float) -> Unit = {}): File {
        val dir = File(ctx.cacheDir, "clips").apply { mkdirs() }
        dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 24 * 3600_000L }?.forEach { it.delete() }
        val out = File(dir, "poppal-${System.currentTimeMillis()}.mp4")
        val w = ClipScript.W; val h = ClipScript.H
        val fmt = MediaFormat.createVideoFormat(MIME, w, h).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            setInteger(MediaFormat.KEY_BIT_RATE, 2_000_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, ClipScript.FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val codec = MediaCodec.createEncoderByType(MIME)
        codec.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()
        val muxer = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var track = -1; var muxing = false
        val info = MediaCodec.BufferInfo()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val argb = IntArray(w * h)
        val n = r.frameCount
        var next = 0; var inputDone = false; var outputDone = false
        try {
            while (!outputDone) {
                if (!inputDone) {
                    val ii = codec.dequeueInputBuffer(10_000)
                    if (ii >= 0) {
                        if (next >= n) {
                            codec.queueInputBuffer(ii, 0, 0, next * 1_000_000L / ClipScript.FPS, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inputDone = true
                        } else {
                            r.draw(canvas, next)
                            bmp.getPixels(argb, 0, w, 0, 0, w, h)
                            val img = codec.getInputImage(ii) ?: error("no input image")
                            Yuv.fill(img, argb, w, h)
                            codec.queueInputBuffer(ii, 0, w * h * 3 / 2, next * 1_000_000L / ClipScript.FPS, 0)
                            next++; onProgress(next / n.toFloat())
                        }
                    }
                }
                val oi = codec.dequeueOutputBuffer(info, 10_000)
                when {
                    oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> { track = muxer.addTrack(codec.outputFormat); muxer.start(); muxing = true }
                    oi >= 0 -> {
                        val buf = codec.getOutputBuffer(oi)!!
                        if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                        if (info.size > 0 && muxing) { buf.position(info.offset); buf.limit(info.offset + info.size); muxer.writeSampleData(track, buf, info) }
                        codec.releaseOutputBuffer(oi, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                    }
                }
            }
        } finally {
            runCatching { codec.stop() }; codec.release()
            runCatching { if (muxing) muxer.stop() }; runCatching { muxer.release() }
            bmp.recycle()
        }
        return out
    }

    /** Opens the share sheet for [file] (the user picks WhatsApp status or anything else, and presses post). */
    fun share(ctx: Context, file: File, caption: String) {
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".clips", file)
        val send = Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_TEXT, caption)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(send, "Share the clip").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION))
        runCatching { com.combo.monkeycompanion.visits.Stars.sharedClip(ctx) }   // v10.120.6 +10 stars, once a day
    }
}

/** ARGB → YUV420 into a MediaCodec input Image (handles planar and semi-planar layouts via the strides). */
object Yuv {
    fun y(r: Int, g: Int, b: Int) = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16)
    fun u(r: Int, g: Int, b: Int) = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128)
    fun v(r: Int, g: Int, b: Int) = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128)

    /** Planar I420 (testable on the JVM; the encoder writes the same values through [fill]). */
    fun toI420(argb: IntArray, w: Int, h: Int, yp: ByteArray, up: ByteArray, vp: ByteArray) {
        for (j in 0 until h) for (i in 0 until w) {
            val c = argb[j * w + i]; val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255
            yp[j * w + i] = y(r, g, b).toByte()
            if (j % 2 == 0 && i % 2 == 0) { val o = (j / 2) * (w / 2) + i / 2; up[o] = u(r, g, b).toByte(); vp[o] = v(r, g, b).toByte() }
        }
    }

    /** Writes into the codec's input image, honouring its row/pixel strides (planar or semi-planar). */
    fun fill(img: android.media.Image, argb: IntArray, w: Int, h: Int) {
        val pl = img.planes
        val yb = pl[0].buffer; val yRow = pl[0].rowStride; val yPix = pl[0].pixelStride
        val ub = pl[1].buffer; val vb = pl[2].buffer; val cRow = pl[1].rowStride; val cPix = pl[1].pixelStride
        for (j in 0 until h) for (i in 0 until w) {
            val c = argb[j * w + i]; val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255
            yb.put(j * yRow + i * yPix, y(r, g, b).toByte())
            if (j % 2 == 0 && i % 2 == 0) {
                val o = (j / 2) * cRow + (i / 2) * cPix
                ub.put(o, u(r, g, b).toByte()); vb.put(o, v(r, g, b).toByte())
            }
        }
    }
}
