package com.combo.monkeycompanion.character

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.imageembedder.ImageEmbedder
import org.json.JSONObject
import kotlin.math.exp
import kotlin.math.hypot

/**
 * v10.95: what the on-phone face model reads from a photo: bald, hair colour, curls, beard, glasses, age.
 * The photo never leaves the phone. Google's MediaPipe MobileNet-V3 image embedder (Apache 2.0) turns the face
 * crop into numbers, and small trained heads (face_attributes.json) turn those into answers. The heads were trained
 * on openly licensed Commons photos (public domain, CC0, CC BY) labelled by Google's SigLIP model (Apache 2.0).
 */
internal data class FaceAttributes(
    val hair: String, val hairSure: Float,
    val bald: Boolean, val baldSure: Float,
    val curly: Boolean, val curlySure: Float,
    val facial: String, val facialSure: Float,
    val facialGrey: Boolean, val facialColourSure: Float,
    val glasses: String, val glassesSure: Float,
    val senior: Boolean, val seniorSure: Float,
    val female: Boolean, val femaleSure: Float,
) {
    companion object {
        const val EMBEDDER = "face_embedder.tflite"
        const val HEADS = "face_attributes.json"
        const val SURE = 0.6f
        const val GLASSES_ON = 0.8f
        const val FACIAL_NONE = 0.75f
        const val FACIAL_CHANGE = 0.8f

        private class Head(val classes: List<String>, val w: Array<FloatArray>, val b: FloatArray)
        private class Model(val heads: Map<String, Head>, val use: Set<String>, val colourWeight: Float)
        @Volatile private var model: Model? = null

        private fun model(context: Context): Model? = model ?: runCatching {
            val root = JSONObject(context.assets.open(HEADS).bufferedReader().readText())
            val json = root.getJSONObject("heads")
            val heads = json.keys().asSequence().associateWith { name ->
                val h = json.getJSONObject(name)
                val classes = h.getJSONArray("classes").let { a -> List(a.length()) { a.getString(it) } }
                val w = h.getJSONArray("W").let { rows -> Array(rows.length()) { r -> rows.getJSONArray(r).let { row -> FloatArray(row.length()) { row.getDouble(it).toFloat() } } } }
                val b = h.getJSONArray("b").let { a -> FloatArray(a.length()) { a.getDouble(it).toFloat() } }
                Head(classes, w, b)
            }
            val use = root.optJSONArray("use")?.let { a -> List(a.length()) { a.getString(it) }.toSet() } ?: heads.keys
            Model(heads, use, root.optDouble("colour_weight", 0.0).toFloat())
        }.getOrNull()?.also { model = it }

        /** Hair band and chin colour of the 256 px crop: mean and darker-quarter mean, the 12 numbers training used. */
        fun colourFeatures(crop: Bitmap): FloatArray {
            val size = 256
            val px = IntArray(size * size)
            val c = if (crop.width == size && crop.height == size) crop else Bitmap.createScaledBitmap(crop, size, size, true)
            c.getPixels(px, 0, size, 0, 0, size, size)
            fun region(y0: Float, y1: Float, x0: Float, x1: Float): List<Float> {
                val pixels = ArrayList<Int>()
                for (y in (y0 * size).toInt() until (y1 * size).toInt()) for (x in (x0 * size).toInt() until (x1 * size).toInt()) pixels += px[y * size + x]
                fun mean(list: List<Int>) = listOf(list.map { Color.red(it) }.average(), list.map { Color.green(it) }.average(),
                    list.map { Color.blue(it) }.average()).map { (it / 255.0).toFloat() }
                val dark = pixels.sortedBy { Color.red(it) + Color.green(it) + Color.blue(it) }.take(maxOf(1, pixels.size / 4))
                return mean(pixels) + mean(dark)
            }
            return (region(0.04f, 0.22f, 0.30f, 0.70f) + region(0.66f, 0.80f, 0.38f, 0.62f)).toFloatArray()
        }

        /** The same square crop as training: 4.2 eye distances wide, centred a little below the eyes, 256 px. */
        fun crop(bitmap: Bitmap, eyeX: Float, eyeY: Float, eyeDistance: Float, size: Int = 256): Bitmap? {
            if (eyeDistance < 12f) return null
            val side = 4.2f * eyeDistance
            val left = eyeX - side / 2f
            val top = eyeY + 0.35f * eyeDistance - side / 2f
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val m = Matrix().apply { postTranslate(-left, -top); postScale(size / side, size / side) }
            Canvas(out).apply { drawColor(Color.BLACK); drawBitmap(bitmap, m, Paint(Paint.FILTER_BITMAP_FLAG)) }
            return out
        }

        fun embed(context: Context, crop: Bitmap): FloatArray? = runCatching {
            if (context.assets.list("")?.contains(EMBEDDER) != true) return null
            val options = ImageEmbedder.ImageEmbedderOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetPath(EMBEDDER).build())
                .setRunningMode(RunningMode.IMAGE).setL2Normalize(true).setQuantize(false).build()
            ImageEmbedder.createFromOptions(context, options).use { embedder ->
                embedder.embed(BitmapImageBuilder(crop).build()).embeddingResult().embeddings().first().floatEmbedding()
            }
        }.getOrNull()

        fun read(context: Context, bitmap: Bitmap, eyeX: Float, eyeY: Float, eyeDistance: Float): FaceAttributes? {
            val crop = crop(bitmap, eyeX, eyeY, eyeDistance) ?: return null
            val embedding = embed(context, crop) ?: return null
            return fromFeatures(context, embedding, colourFeatures(crop))
        }

        fun fromFeatures(context: Context, embedding: FloatArray, colour: FloatArray): FaceAttributes? {
            val m = model(context) ?: return null
            val heads = m.heads.filterKeys { it in m.use }
            val x = embedding + FloatArray(colour.size) { colour[it] * m.colourWeight }
            fun answer(name: String, fallback: String): Pair<String, Float> {
                val h = heads[name] ?: return fallback to 0f
                if (h.w.isEmpty() || h.w[0].size != x.size) return fallback to 0f
                val z = FloatArray(h.classes.size) { c -> h.b[c] + h.w[c].indices.sumOf { (h.w[c][it] * x[it]).toDouble() }.toFloat() }
                val max = z.max()
                val e = z.map { exp((it - max).toDouble()) }
                val best = e.indices.maxBy { e[it] }
                return h.classes[best] to (e[best] / e.sum()).toFloat()
            }
            val hair = answer("hair", "black")
            val bald = answer("bald", "n")
            val curly = answer("curly", "n")
            val facial = answer("facial", "none")
            val colour = answer("facial_colour", "dark")
            val glasses = answer("glasses", "none")
            val senior = answer("senior", "n")
            val female = answer("female", "n")
            return FaceAttributes(
                hair.first, hair.second, bald.first == "y", bald.second, curly.first == "y", curly.second,
                facial.first, facial.second, colour.first == "grey", colour.second, glasses.first, glasses.second,
                senior.first == "y", senior.second, female.first == "y", female.second,
            )
        }

        /** Hair colour for a model answer, keeping the measured shade when it is already of that colour. */
        fun hairColour(answer: String, measured: Int): Int {
            val named = mapOf(
                "black" to Color.rgb(27, 22, 20), "brown" to Color.rgb(111, 74, 50), "blond" to Color.rgb(194, 155, 91),
                "red" to Color.rgb(133, 66, 42), "grey" to Color.rgb(142, 140, 136), "white" to Color.rgb(221, 217, 207),
            )
            val darkBrown = Color.rgb(63, 44, 35)
            val nearest = named.minBy { (_, c) ->
                val dr = Color.red(c) - Color.red(measured); val dg = Color.green(c) - Color.green(measured); val db = Color.blue(c) - Color.blue(measured)
                3 * dr * dr + 4 * dg * dg + db * db
            }.key
            if (nearest == answer || (answer == "black" && measured == darkBrown)) return measured
            return named.getValue(answer)
        }
    }

    /** Apply the confident answers to a fitted character. Eyes, hairline and face shape stay as traced. */
    fun applyTo(spec: CustomCompanionSpec, zones: BeardZones? = null): CustomCompanionSpec {
        var s = spec
        var look = spec.lookShapes
        val man = !spec.gender.isFemale && !spec.gender.isChildDefault
        if (hairSure >= SURE && !(bald && baldSure >= SURE)) s = s.copy(hairColor = hairColour(hair, s.hairColor))
        if (look != null && curlySure >= SURE) look = look.copy(curlyHair = curly)
        if (look != null && bald && baldSure >= SURE && look.hair.isNotEmpty()) look = look.copy(hair = emptyList())
        // v10.95.1: adding glasses needs a surer answer than taking them away (your photos got glasses they don't wear)
        if (glassesSure >= if (glasses == "none") SURE else GLASSES_ON) s = s.copy(glasses = glasses != "none", darkLenses = glasses == "sun")
        // v10.96: when the old glasses rule and the model disagree, the model wins (your photos got glasses at model "none" 0.58)
        else if (glasses == "none" && s.glasses) s = s.copy(glasses = false, darkLenses = false)
        if (seniorSure >= SURE && s.ageGroup != AgeGroup.CHILD_KUTTY && !s.gender.isChildDefault) {
            s = s.copy(ageGroup = if (senior) AgeGroup.SENIOR_ELDER else if (s.ageGroup == AgeGroup.SENIOR_ELDER) AgeGroup.ADULT_REGULAR else s.ageGroup)
            // v10.95.1: light hair on an older person is white, not blond (warm light tints white hair yellow)
            if (senior && hairColour("blond", s.hairColor) == s.hairColor) s = s.copy(hairColor = hairColour("white", s.hairColor))
        }
        // v10.95.2: "none" clears traced stubble at the usual sureness, but a moustache or beard the rules found
        // only at 75% (moustaches were being removed)
        val hasHair = s.facialHair != FacialHairStyle.NONE && s.facialHair != FacialHairStyle.STUBBLE_3DAY
        // v10.95.3: the upper-lip check is reliable for a moustache, so the model needs 80% to overrule it
        val facialBar = when {
            // v10.95.4: on the 82 test faces the upper-lip and chin tones were right every time they fired.
            // v10.96.1: checked before the "none" bar, which let a 0.75 "none" remove a thick moustache
            zones?.moustacheOnly == true && facial != "moustache" -> FACIAL_CHANGE
            zones?.cleanShaven == true && facial != "none" -> FACIAL_CHANGE
            facial == "none" && hasHair -> FACIAL_NONE
            else -> SURE
        }
        // v10.96.2: lip and chin far lighter than the cheeks is a white beard only on an older man; on younger and fair
        // faces it is just lighting (two test faces read 1.3 to 1.7 with no beard at all)
        if (look != null && man && zones?.whiteBeard == true && senior && seniorSure >= SURE && !(female && femaleSure >= 0.5f) &&
            (s.facialHair == FacialHairStyle.NONE || s.facialHair == FacialHairStyle.STUBBLE_3DAY)) {
            look = look.copy(silverBeard = true, beardDensity = 3).let { if (it.beard.isEmpty()) it.copy(stubble = emptyList(), beardTraced = false) else it }
            s = s.copy(facialHair = FacialHairStyle.SHORT_BOXED_BEARD)
        }
        // v10.96.1: a dark upper lip over a shadowed chin (0.55 to 0.7) is a moustache unless the model sees a beard
        // (Gandhi's chin reads 0.60, a real short beard 0.69 with the model 98% sure)
        // v10.96.2: only when the model also leans to a moustache (a real short beard read 0.60 with the model at stubble)
        if (look != null && man && zones != null && zones.darkLip && zones.chinTone in 0.55f..0.7f &&
            facial == "moustache" && s.facialHair != FacialHairStyle.MOUSTACHE_CLASSIC) {
            look = look.copy(beard = emptyList(), stubble = emptyList(), beardTraced = false, soulPatch = false)
            s = s.copy(facialHair = FacialHairStyle.MOUSTACHE_CLASSIC)
        }
        if (look != null && man && facialSure >= facialBar) {
            when (facial) {
                "none" -> {
                    look = look.copy(beard = emptyList(), stubble = emptyList(), beardTraced = true, soulPatch = false)
                    s = s.copy(facialHair = FacialHairStyle.NONE)
                }
                "moustache" -> {
                    look = look.copy(beard = emptyList(), stubble = emptyList(), beardTraced = false, soulPatch = false)
                    s = s.copy(facialHair = FacialHairStyle.MOUSTACHE_CLASSIC)
                }
                "stubble" -> {
                    look = if (look.stubble.isNotEmpty() || look.beard.isNotEmpty()) look.copy(beardDensity = 1)
                    else look.copy(beardTraced = false)
                    s = s.copy(facialHair = FacialHairStyle.STUBBLE_3DAY)
                }
                "beard" -> {
                    if (look.beard.isEmpty()) {
                        look = look.copy(stubble = emptyList(), beardTraced = false)
                        s = s.copy(facialHair = FacialHairStyle.SHORT_BOXED_BEARD)
                    } else if (s.facialHair == FacialHairStyle.NONE || s.facialHair == FacialHairStyle.MOUSTACHE_CLASSIC) {
                        s = s.copy(facialHair = FacialHairStyle.SHORT_BOXED_BEARD)
                    }
                }
            }
        }
        if (look != null && man && facialColourSure >= SURE && facial != "none") look = look.copy(silverBeard = facialGrey)
        return s.copy(lookShapes = look?.let { if (it.version < 4 && (it.silverBeard || it.beardDensity != 3 || it.soulPatch)) it.copy(version = 4) else it })
    }
}
