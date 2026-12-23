package com.combo.monkeycompanion

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.combo.monkeycompanion.character.AgeGroup
import com.combo.monkeycompanion.character.BeardStyle
import com.combo.monkeycompanion.character.BeardTone
import com.combo.monkeycompanion.character.MoustacheShape
import com.combo.monkeycompanion.character.CustomCompanionSpec
import com.combo.monkeycompanion.character.FacialHairStyle
import com.combo.monkeycompanion.character.HairStyle
import com.combo.monkeycompanion.character.LookShapes
import com.combo.monkeycompanion.character.PersonParts
import com.combo.monkeycompanion.character.PhotoCompanionAnalyzer
import com.combo.monkeycompanion.character.ShapePath
import com.combo.monkeycompanion.character.StudioFaceDetector
import com.combo.monkeycompanion.character.StudioSegmenter
import com.combo.monkeycompanion.character.applyConfirmedPhotoChoice
import com.combo.monkeycompanion.ui.STUDIO_CROP_ASPECT_HEIGHT
import com.combo.monkeycompanion.ui.scorecardCharacter
import com.combo.monkeycompanion.ui.withFaceAttributes
import com.combo.monkeycompanion.character.FaceAttributes
import com.combo.monkeycompanion.ui.studioCropRect
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Likeness score: runs the real Character Studio photo pipeline (ML Kit + MediaPipe + tracer) on labelled,
 * openly licensed photos and counts how often the drawn character gets each feature right.
 * Photos and labels are put in androidTest assets by CI (likeness/fetch_photos.py). Results go to logcat
 * (tag LIKENESS) and contact sheets to the app's files folder.
 */
@RunWith(AndroidJUnit4::class)
class LikenessScoreTest {
    private val attrs = listOf("hair", "bald", "curly", "facial", "facial_colour", "glasses", "senior", "female")

    /** One photo per call (argument "id"), so a native crash on one photo cannot stop the rest; "summary" adds them up. */
    @Test
    fun score() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val app = inst.targetContext
        val args = InstrumentationRegistry.getArguments()
        val dir = File(app.filesDir, "likeness").apply { mkdirs() }
        val assets = inst.context.assets
        val lines = assets.open("likeness/labels.tsv").bufferedReader().readLines()
        val header = lines.first().split('\t')
        val rows = lines.drop(1).filter { it.isNotBlank() }.map { l -> header.zip(l.split('\t')).toMap() }
        if (args.getString("diag") != null) { diagnose(app); return }
        if (args.getString("summary") != null) { summary(dir, rows); return }
        if (args.getString("crop") != null) {
            for (row in rows) {
                val id = row.getValue("id")
                val cropped = crop(assets, id) ?: continue
                File(dir, "${id}_crop.png").outputStream().use { cropped.first.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            return
        }
        val only = args.getString("id")
        for (row in rows) {
            val id = row.getValue("id")
            if (only != null && id != only) continue
            File(dir, "$id.txt").writeText(scoreOne(app, assets, row))
        }
    }

    /** The same face crop the Studio scorecard makes before fitting. */
    private fun crop(assets: android.content.res.AssetManager, id: String): Pair<Bitmap, Rect>? {
        val bytes = runCatching { assets.open("likeness/$id.jpg").use { it.readBytes() } }.getOrNull() ?: return null
        val image = PhotoCompanionAnalyzer.decodeBitmapWithExif(bytes) ?: return null
        val selected = StudioFaceDetector.faces(image).maxByOrNull { it.width() * it.height() } ?: return null
        val size = maxOf(selected.width(), selected.height()) * 1.60f
        val crop = studioCropRect(image.width, image.height, Offset(selected.exactCenterX(), selected.exactCenterY()), size,
            aspectHeight = STUDIO_CROP_ASPECT_HEIGHT)
        val photo = Bitmap.createBitmap(image, crop.left, crop.top, crop.width(), crop.height())
        return photo to Rect(selected).apply { offset(-crop.left, -crop.top) }
    }

    /**
     * MediaPipe's segmenter needs GLES 3.1 compute shaders, which the CI emulator lacks, so CI runs the same
     * model (selfie_multiclass_256x256) on the computer and pushes the category mask as "<id>.mask".
     */
    private fun parts(app: android.content.Context, id: String, photo: Bitmap): PersonParts? {
        val mask = File(app.filesDir, "likeness/$id.mask")
        if (mask.exists()) {
            val bytes = mask.readBytes()
            if (bytes.size == photo.width * photo.height) return PersonParts(photo.width, photo.height, bytes)
        }
        return StudioSegmenter.parts(app, photo)
    }

    private val args get() = InstrumentationRegistry.getArguments()

    private fun scoreOne(app: android.content.Context, assets: android.content.res.AssetManager, row: Map<String, String>): String {
        val id = row.getValue("id")
        val (photo, expected) = crop(assets, id) ?: return "no face"
        val parts = parts(app, id, photo)
        val segmented = parts != null
        val geometry = StudioFaceDetector.measure(photo, expected, parts) ?: return "not fitted"
        val fitted = runCatching { PhotoCompanionAnalyzer.analyze(photo, CustomCompanionSpec(), geometry) }.getOrNull() ?: return "not fitted"
        // The face model: on the device when its embedder runs here, else from the computer (<id>.emb, same crop)
        val faceCrop = FaceAttributes.crop(photo, geometry.eyeCenter.x, geometry.eyeCenter.y, geometry.eyeDistance)
        val embedding = faceCrop?.let { crop ->
            File(app.filesDir, "likeness/${id}_face.png").outputStream().use { crop.compress(Bitmap.CompressFormat.PNG, 100, it) }
            FaceAttributes.embed(app, crop)
        } ?: File(app.filesDir, "likeness/$id.emb").takeIf { it.exists() }?.readText()?.trim()?.split(',')?.map { it.toFloat() }?.toFloatArray()
        val attributes = if (args.getString("rules") == null && faceCrop != null)
            embedding?.let { FaceAttributes.fromFeatures(app, it, FaceAttributes.colourFeatures(faceCrop)) } else null
        val result0 = attributes?.let { withFaceAttributes(fitted, it, geometry.beard) } ?: fitted
        val result = result0.copy(spec = com.combo.monkeycompanion.character.PhotoBeard.decide(result0.spec, geometry.beard, attributes?.facial, attributes?.facialSure ?: 0f))
        val spec = applyConfirmedPhotoChoice(result.spec, result.suggestedGender)
        val got = describe(spec)
        val out = StringBuilder("fitted\tsegmented=$segmented\tmodel=${attributes != null}\tshirt=#%06X".format(spec.outfitColor and 0xFFFFFF))
        for (a in attrs) out.append("\t").append(a).append('=').append(got[a])
        // v10.95.3: the numbers behind the moustache, clean-shaven and glasses choices
        val z = geometry.beard
        fun f(v: Float) = if (v.isNaN()) "-" else "%.2f".format(v)
        out.append("\twhy=").append(if (z == null) "nozones" else "lip${f(z.upperLipTone)}/${f(z.upperLip)},chin${f(z.chinTone)}/${f(z.chin)},jaw${f(z.jawSides)}" +
            (if (z.moustacheOnly) ",MO" else "") + (if (z.cleanShaven) ",CL" else ""))
            .append(",rulesgl-").append(geometry.eyewear ?: "-")
            .append(",").append(com.combo.monkeycompanion.character.LookTracer.lastDebug.replace('\t', ' ').replace('=', ':'))
        attributes?.let { out.append(",fh-${it.facial}-${f(it.facialSure)},gl-${it.glasses}-${f(it.glassesSure)}") }
        out.append(",beard-${spec.beardStyle?.id}-${spec.moustacheShape.id}${if (spec.cheekStubble) "-cheeks" else ""}-${spec.beardTone.id} (${com.combo.monkeycompanion.character.PhotoBeard.lastReading})")
        // v10.96.2: face proportions in eye distances, to find each face's most unusual feature
        with(geometry) {
            val e = eyeDistance.coerceAtLeast(1f)
            out.append(",shape-fw${f(faceWidth / e)}-fh${f(faceHeight / e)}-jw${f(jawWidth / e)}-ch${f(chinLength / e)}-nw${f(noseWidth / e)}-mw${f(mouthWidth / e)}")
        }
        val character = scorecardCharacter(spec, 240)
        File(app.filesDir, "likeness/$id.jpg").outputStream().use {
            tile(result.portraitBitmap, character).compress(Bitmap.CompressFormat.JPEG, 85, it)
        }
        // v10.96.2: the character alone, for the recognition check (can an image model find its own photo?)
        File(app.filesDir, "likeness/${id}_char.png").outputStream().use { character.compress(Bitmap.CompressFormat.PNG, 100, it) }
        // v10.96.3: the same face with the cartoonist's push of its unusual proportions, to compare in the check
        runCatching {
            val pushed = geometry.copy(photoShape = com.combo.monkeycompanion.character.PhotoCaricature.apply(
                geometry.photoShape, geometry, com.combo.monkeycompanion.character.PhotoCaricature.TEST_STRENGTH))
            val fit2 = PhotoCompanionAnalyzer.analyze(photo, CustomCompanionSpec(), pushed)
            val res2a = attributes?.let { withFaceAttributes(fit2, it, pushed.beard) } ?: fit2
            val res2 = res2a.copy(spec = com.combo.monkeycompanion.character.PhotoBeard.decide(res2a.spec, pushed.beard, attributes?.facial, attributes?.facialSure ?: 0f))
            val spec2 = applyConfirmedPhotoChoice(res2.spec, res2.suggestedGender)
            File(app.filesDir, "likeness/${id}_charc.png").outputStream().use { scorecardCharacter(spec2, 240).compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return out.toString()
    }

    private fun summary(dir: File, rows: List<Map<String, String>>) {
        val right = HashMap<String, Int>()
        val total = HashMap<String, Int>()
        val tiles = ArrayList<Pair<String, Bitmap>>()
        var fitted = 0
        var segmented = 0
        var withModel = 0
        val status = HashMap<String, Int>()
        for (row in rows) {
            val id = row.getValue("id")
            val text = File(dir, "$id.txt").takeIf { it.exists() }?.readText() ?: "crashed"
            val fields = text.split('\t')
            if (fields.first() != "fitted") {
                status[fields.first()] = (status[fields.first()] ?: 0) + 1
                Log.i(TAG, "ROW\t$id\t${fields.first()}")
                continue
            }
            fitted++
            if (fields.any { it == "segmented=true" }) segmented++
            if (fields.any { it == "model=true" }) withModel++
            val got = fields.drop(1).mapNotNull { f -> f.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()
            val parts = ArrayList<String>()
            for (a in attrs) {
                val want = row[a] ?: continue
                if (want == "?" || want == "-") continue
                if (a == "facial_colour" && row["facial"] in setOf("none", "?")) continue
                if (a == "hair" && row["bald"] == "y") continue
                val have = got[a] ?: continue
                total[a] = (total[a] ?: 0) + 1
                val ok = have == want
                if (ok) right[a] = (right[a] ?: 0) + 1
                parts += "$a=${if (ok) "ok" else "$want>$have"}"
            }
            Log.i(TAG, "ROW\t$id\t${got["shirt"]}\t" + parts.joinToString(" ") + "\t" + (got["why"] ?: ""))
            val tile = File(dir, "$id.jpg").takeIf { it.exists() }?.let { android.graphics.BitmapFactory.decodeFile(it.path) }
            if (tile != null) tiles += "$id ${parts.count { !it.endsWith("=ok") }}x" to tile
        }
        var sumRight = 0
        var sumTotal = 0
        for (a in attrs) {
            val r = right[a] ?: 0
            val t = total[a] ?: 0
            sumRight += r; sumTotal += t
            Log.i(TAG, "SCORE\t$a\t$r/$t\t${if (t == 0) "-" else "%.0f%%".format(100f * r / t)}")
        }
        Log.i(TAG, "SCORE\tall\t$sumRight/$sumTotal\t${if (sumTotal == 0) "-" else "%.0f%%".format(100f * sumRight / sumTotal)}")
        Log.i(TAG, "SCORE\tfitted\t$fitted/${rows.size}\tsegmented $segmented\tmodel $withModel\t$status")
        writeSheets(dir, tiles)
    }

    /** Why the segmentation model may not run here (missing native library, model asset or delegate). */
    private fun diagnose(app: android.content.Context) {
        Log.i(TAG, "DIAG\tabis=${android.os.Build.SUPPORTED_ABIS.joinToString()} model=${app.assets.list("")?.contains(StudioSegmenter.MODEL)}")
        Log.i(TAG, "DIAG\tlibs=${File(app.applicationInfo.nativeLibraryDir).list()?.joinToString()}")
        runCatching {
            val options = com.google.mediapipe.tasks.vision.imagesegmenter.ImageSegmenter.ImageSegmenterOptions.builder()
                .setBaseOptions(com.google.mediapipe.tasks.core.BaseOptions.builder().setModelAssetPath(StudioSegmenter.MODEL).build())
                .setRunningMode(com.google.mediapipe.tasks.vision.core.RunningMode.IMAGE)
                .setOutputCategoryMask(true).setOutputConfidenceMasks(false).build()
            com.google.mediapipe.tasks.vision.imagesegmenter.ImageSegmenter.createFromOptions(app, options).close()
        }.onFailure { Log.i(TAG, "DIAG\tsegmenter failed: ${it.javaClass.name}: ${it.message?.replace('\n', ' ')?.take(1500)}") }
            .onSuccess { Log.i(TAG, "DIAG\tsegmenter ok") }
    }

    private fun describe(spec: CustomCompanionSpec): Map<String, String> {
        val look = spec.lookShapes
        val bald = spec.hairStyle == HairStyle.BALD_OR_BUZZ || look != null && !hasTopHair(look)
        val facial = facialHair(spec, look)
        val drawnBeard = when {
            spec.beardStyle != null && spec.beardTone != BeardTone.MATCH -> Color.rgb(200, 198, 194)
            look?.silverBeard == true && lum(spec.hairColor) < 125 -> Color.rgb(214, 212, 208)
            else -> spec.hairColor
        }
        return mapOf(
            "hair" to hairName(spec.hairColor),
            "bald" to if (bald) "y" else "n",
            "curly" to if (look?.curlyHair == true || spec.hairStyle == HairStyle.CURLY_WAVY_CROP || spec.hairStyle == HairStyle.CURLY_PUFF) "y" else "n",
            "facial" to facial,
            "facial_colour" to if (lum(drawnBeard) >= 120) "grey" else "dark",
            "glasses" to when { !spec.glasses -> "none"; spec.darkLenses -> "sun"; else -> "glasses" },
            "senior" to if (spec.ageGroup == AgeGroup.SENIOR_ELDER) "y" else "n",
            "female" to if (spec.gender.isFemale) "y" else "n",
        )
    }

    /** Hair is on top when a hair shape covers the middle of the head above the face. */
    private fun hasTopHair(look: LookShapes): Boolean {
        val top = look.faceOutline?.points?.let { p -> (1 until p.size step 2).minOf { p[it] } } ?: -1.2f
        val shapes = look.hair + look.hairBack
        var hits = 0
        var n = 0
        for (u in listOf(-0.2f, 0f, 0.2f)) for (k in 0..6) {
            n++
            if (shapes.any { contains(it, u, top - 0.45f + k * 0.12f) }) hits++
        }
        return hits >= n * 0.25f
    }

    private fun facialHair(spec: CustomCompanionSpec, look: LookShapes?): String {
        if (spec.gender.isFemale || spec.gender.isChildDefault || spec.ageGroup == AgeGroup.CHILD_KUTTY) return "none"
        spec.beardStyle?.let { b ->
            return when (b) {
                BeardStyle.NONE -> if (spec.moustacheShape == MoustacheShape.NONE) "none" else "moustache"
                BeardStyle.STUBBLE -> "stubble"
                else -> "beard"
            }
        }
        if (look == null || !look.beardTraced) return when (spec.facialHair) {
            FacialHairStyle.NONE -> "none"
            FacialHairStyle.MOUSTACHE_CLASSIC -> "moustache"
            FacialHairStyle.STUBBLE_3DAY -> "stubble"
            else -> "beard"
        }
        val lipTop = look.upperLip?.points?.let { p -> (1 until p.size step 2).minOf { p[it] } } ?: 0.95f
        val lipBottom = look.lowerLip?.points?.let { p -> (1 until p.size step 2).maxOf { p[it] } } ?: 1.25f
        fun cover(shapes: List<ShapePath>, us: List<Float>, vs: List<Float>): Float {
            var hit = 0
            for (u in us) for (v in vs) if (shapes.any { contains(it, u, v) }) hit++
            return hit.toFloat() / (us.size * vs.size)
        }
        val chinU = listOf(-0.18f, -0.06f, 0.06f, 0.18f)
        val chinV = listOf(lipBottom + 0.10f, lipBottom + 0.18f, lipBottom + 0.26f)
        val lipU = listOf(-0.22f, -0.11f, 0f, 0.11f, 0.22f)
        val lipV = listOf(lipTop - 0.10f, lipTop - 0.05f)
        val denseChin = cover(look.beard, chinU, chinV)
        val anyChin = cover(look.beard + look.stubble, chinU, chinV)
        val lip = cover(look.beard + look.stubble, lipU, lipV)
        return when {
            denseChin >= 0.4f -> "beard"
            anyChin >= 0.4f -> "stubble"
            lip >= 0.4f -> "moustache"
            look.beard.isNotEmpty() || look.stubble.isNotEmpty() -> "stubble"
            else -> "none"
        }
    }

    private fun contains(shape: ShapePath, x: Float, y: Float): Boolean {
        val p = shape.points
        val n = p.size / 2
        var inside = false
        var j = n - 1
        for (i in 0 until n) {
            val xi = p[i * 2]; val yi = p[i * 2 + 1]; val xj = p[j * 2]; val yj = p[j * 2 + 1]
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside
            j = i
        }
        return inside
    }

    private fun hairName(c: Int): String {
        val named = listOf("black" to Color.rgb(27, 22, 20), "black" to Color.rgb(63, 44, 35), "brown" to Color.rgb(111, 74, 50),
            "grey" to Color.rgb(142, 140, 136), "white" to Color.rgb(221, 217, 207), "blond" to Color.rgb(194, 155, 91),
            "red" to Color.rgb(133, 66, 42))
        return named.minBy { (_, n) ->
            val dr = Color.red(n) - Color.red(c); val dg = Color.green(n) - Color.green(c); val db = Color.blue(n) - Color.blue(c)
            3 * dr * dr + 4 * dg * dg + db * db
        }.first
    }

    private fun lum(c: Int) = (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000

    private fun tile(photo: Bitmap, character: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(480, 260, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.rgb(23, 21, 23))
        c.drawBitmap(photo, null, Rect(0, 20, 240, 260), null)
        c.drawBitmap(character, null, Rect(240, 20, 480, 260), null)
        return out
    }

    private fun writeSheets(dir: File, tiles: List<Pair<String, Bitmap>>) {
        dir.listFiles { f -> f.name.startsWith("sheet_") }?.forEach { it.delete() }
        val paint = Paint().apply { color = Color.WHITE; textSize = 18f; isAntiAlias = true }
        tiles.chunked(16).forEachIndexed { index, chunk ->
            val sheet = Bitmap.createBitmap(480 * 4, 260 * 4, Bitmap.Config.ARGB_8888)
            val c = Canvas(sheet)
            c.drawColor(Color.BLACK)
            chunk.forEachIndexed { i, (label, bmp) ->
                val x = (i % 4) * 480f
                val y = (i / 4) * 260f
                c.drawBitmap(bmp, x, y, null)
                c.drawText(label, x + 6f, y + 17f, paint)
            }
            File(dir, "sheet_%02d.jpg".format(index + 1)).outputStream().use { sheet.compress(Bitmap.CompressFormat.JPEG, 82, it) }
        }
    }

    companion object { const val TAG = "LIKENESS" }
}
