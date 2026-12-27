package com.combo.monkeycompanion.character

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.ByteBufferExtractor
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.imagesegmenter.ImageSegmenter

/**
 * v10.61: which pixel of the photo is hair, face skin, body skin, clothes or background, from Google's
 * MediaPipe multi-class selfie model (Apache 2.0, runs on the phone; the model file is added by CI).
 */
internal class PersonParts(val width: Int, val height: Int, private val labels: ByteArray) {
    fun at(x: Float, y: Float): Int {
        val ix = x.toInt(); val iy = y.toInt()
        return if (ix in 0 until width && iy in 0 until height) labels[iy * width + ix].toInt() and 0xFF else BACKGROUND
    }
    fun isHair(x: Float, y: Float) = at(x, y) == HAIR
    fun isFaceSkin(x: Float, y: Float) = at(x, y) == FACE_SKIN

    companion object {
        const val BACKGROUND = 0
        const val HAIR = 1
        const val BODY_SKIN = 2
        const val FACE_SKIN = 3
        const val CLOTHES = 4
        const val OTHERS = 5
    }
}

internal object StudioSegmenter {
    const val MODEL = "selfie_multiclass_256x256.tflite"

    /** Null when the model is missing or fails: callers fall back to colour guessing. */
    fun parts(context: Context, bitmap: Bitmap): PersonParts? = runCatching {
        if (context.assets.list("")?.contains(MODEL) != true) return null
        val options = ImageSegmenter.ImageSegmenterOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(MODEL).build())
            .setRunningMode(RunningMode.IMAGE)
            .setOutputCategoryMask(true)
            .setOutputConfidenceMasks(false)
            .build()
        val segmenter = ImageSegmenter.createFromOptions(context, options)
        try {
            val argb = if (bitmap.config == Bitmap.Config.ARGB_8888) bitmap else bitmap.copy(Bitmap.Config.ARGB_8888, false)
            val result = segmenter.segment(BitmapImageBuilder(argb).build())
            val mask = result.categoryMask().orElse(null) ?: return null
            val buffer = ByteBufferExtractor.extract(mask)
            val bytes = ByteArray(buffer.remaining()).also { buffer.get(it) }
            if (bytes.size != mask.width * mask.height) return null
            // the mask may be smaller than the photo: scale lookups
            if (mask.width == bitmap.width && mask.height == bitmap.height) PersonParts(mask.width, mask.height, bytes)
            else PersonParts(bitmap.width, bitmap.height, ByteArray(bitmap.width * bitmap.height) { i ->
                val x = (i % bitmap.width) * mask.width / bitmap.width
                val y = (i / bitmap.width) * mask.height / bitmap.height
                bytes[y * mask.width + x]
            })
        } finally {
            segmenter.close()
        }
    }.getOrNull()
}
