package com.combo.monkeycompanion.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.combo.monkeycompanion.character.CustomCharacter
import com.combo.monkeycompanion.character.CompanionGender
import com.combo.monkeycompanion.character.CustomCompanionSpec
import com.combo.monkeycompanion.character.FaceAttributes
import com.combo.monkeycompanion.character.PhotoDebug
import com.combo.monkeycompanion.character.PhotoCompanionAnalyzer
import com.combo.monkeycompanion.character.PhotoFaceShape
import com.combo.monkeycompanion.character.StudioFaceDetector
import com.combo.monkeycompanion.character.StudioSegmenter
import com.combo.monkeycompanion.character.applyConfirmedPhotoChoice
import com.combo.monkeycompanion.rig.ChibiHumanRenderer
import com.combo.monkeycompanion.rig.MonkeyRig
import com.combo.monkeycompanion.rig.Pose
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val STUDIO_SCORECARD_LIMIT = 9

internal fun scorecardSelection(sources: List<Uri>): List<Uri> =
    sources.distinct().take(STUDIO_SCORECARD_LIMIT)

internal fun fitStudioPhoto(
    context: Context,
    bitmap: Bitmap,
    selected: Rect?,
    base: CustomCompanionSpec,
): PhotoCompanionAnalyzer.DetectionResult? {
    val parts = StudioSegmenter.parts(context, bitmap)
    val geometry = StudioFaceDetector.measure(bitmap, selected, parts) ?: return null
    val result = PhotoCompanionAnalyzer.analyze(bitmap, base, geometry)
    // v10.95: the on-phone face model answers bald, hair colour, curls, beard, glasses and age
    val attributes = FaceAttributes.read(context, bitmap, geometry.eyeCenter.x, geometry.eyeCenter.y, geometry.eyeDistance)
    val withModel = if (attributes == null) result else withFaceAttributes(result, attributes, geometry.beard)
    // v10.97: beard style, moustache, cheek stubble and beard colour, drawn from the face outline
    val final = withModel.copy(spec = com.combo.monkeycompanion.character.PhotoBeard.decide(withModel.spec, geometry.beard, attributes?.facial, attributes?.facialSure ?: 0f))
    if (com.combo.monkeycompanion.BuildConfig.LIKENESS_DEBUG) runCatching { PhotoDebug.record(geometry, attributes, final.spec) }
    return final
}

/** v10.95: the model only changes the suggested gender when it is very sure; one clean-shaven man read as 0.86 female. */
private const val FEMALE_SURE = 0.9f

internal fun withFaceAttributes(
    result: PhotoCompanionAnalyzer.DetectionResult, attributes: FaceAttributes,
    zones: com.combo.monkeycompanion.character.BeardZones? = null,
): PhotoCompanionAnalyzer.DetectionResult {
    val gender = when {
        result.suggestedGender.isChildDefault || attributes.femaleSure < FEMALE_SURE -> result.suggestedGender
        // v10.96: a face with a clearly dark moustache stays a man (one read as a woman at 0.95)
        attributes.female && zones?.moustacheOnly == true -> result.suggestedGender
        attributes.female -> CompanionGender.FEMALE
        else -> CompanionGender.MALE
    }
    return result.copy(spec = attributes.applyTo(result.spec, zones), suggestedGender = gender)
}

private data class PhotoPair(val photo: Bitmap?, val character: Bitmap?) {
    companion object { val Failed = PhotoPair(null, null) }
}

@Composable
internal fun StudioPhotoScorecard(sources: List<Uri>, base: CustomCompanionSpec, onClose: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val recipe = remember(sources) { base }
    val results = remember(sources) { mutableStateListOf<PhotoPair?>().apply { repeat(sources.size) { add(null) } } }
    LaunchedEffect(sources) {
        sources.forEachIndexed { index, uri ->
            results[index] = withContext(Dispatchers.IO) {
                try {
                    comparePhoto(context, uri, recipe)
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    PhotoPair.Failed
                }
            }
        }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Photo scorecard", style = MaterialTheme.typography.titleLarge)
                        Text("Photo left · character right · ${results.count { it != null }}/${sources.size}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = onClose) { Text("Close") }
                }
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    val columns = if (maxWidth >= 580.dp) 3 else 2
                    val rows = (sources.size + columns - 1) / columns
                    val tileHeight = ((maxHeight - 6.dp * (rows - 1)) / rows.toFloat()).coerceIn(74.dp, 126.dp)
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        itemsIndexed(results) { index, result ->
                            Surface(
                                modifier = Modifier.height(tileHeight),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Column(Modifier.padding(horizontal = 5.dp, vertical = 3.dp)) {
                                    Text(
                                        "${index + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(
                                        Modifier.fillMaxWidth().weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        ScorecardTile(result?.photo, empty = if (result == null) "Waiting" else "Unavailable",
                                            description = "Photo ${index + 1}", modifier = Modifier.weight(1f))
                                        ScorecardTile(result?.character, empty = if (result == null) "Fitting…" else "Face not fitted",
                                            description = "Character ${index + 1}", modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScorecardTile(bitmap: Bitmap?, empty: String, description: String, modifier: Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (bitmap == null) {
            Text(empty, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val image = remember(bitmap) { bitmap.asImageBitmap() }
            Image(image, contentDescription = description, modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                contentScale = ContentScale.Fit)
        }
    }
}

private fun comparePhoto(context: Context, uri: Uri, base: CustomCompanionSpec): PhotoPair {
    val image = PhotoCompanionAnalyzer.decodeBitmapWithExif(context, uri) ?: return PhotoPair.Failed
    var photo = image
    try {
        val selected = StudioFaceDetector.faces(image).maxByOrNull { it.width() * it.height() }
        if (selected != null) {
            val size = maxOf(selected.width(), selected.height()) * 1.60f
            val center = Offset(selected.exactCenterX(), selected.exactCenterY())
            val crop = studioCropRect(image.width, image.height, center, size, aspectHeight = STUDIO_CROP_ASPECT_HEIGHT)
            photo = Bitmap.createBitmap(image, crop.left, crop.top, crop.width(), crop.height())
            val expected = Rect(selected).apply { offset(-crop.left, -crop.top) }
            val result = fitStudioPhoto(context, photo, expected, base)
            if (result != null) {
                val spec = applyConfirmedPhotoChoice(result.spec, result.suggestedGender)
                return PhotoPair(result.portraitBitmap, scorecardCharacter(spec, result.portraitBitmap.width))
            }
        }
        return PhotoPair(reducedPhoto(photo), null)
    } finally {
        if (photo !== image) photo.recycle()
        image.recycle()
    }
}

private fun reducedPhoto(photo: Bitmap): Bitmap? {
    val factor = 192f / maxOf(photo.width, photo.height)
    val scaled = Bitmap.createScaledBitmap(photo, (photo.width * factor).toInt().coerceAtLeast(1),
        (photo.height * factor).toInt().coerceAtLeast(1), true)
    return if (scaled === photo) photo.copy(Bitmap.Config.ARGB_8888, false) else scaled
}

internal fun scorecardCharacter(spec: CustomCompanionSpec, size: Int, zoom: Float = 1f): Bitmap {
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap).apply { drawColor(android.graphics.Color.rgb(23, 21, 23)) }
    val renderer = ChibiHumanRenderer(CustomCharacter(spec))
    val rig = MonkeyRig()
    val pose = Pose().apply { mouthSmile = 0f }
    // Match the eye distance and height used by the regular Studio comparison.
    val eyeGap = spec.faceMesh.eyeHalfSpacing() * 2f
    // v10.97.4: zoom above 1 frames the face alone (the quick check's preview), keeping the same centre
    val radius = size * 0.462f * zoom
    val scale = radius / (PhotoFaceShape.PORTRAIT_RADIUS * eyeGap)
    val centre = size * 0.5f
    val eyeY = centre - radius * PhotoFaceShape.PORTRAIT_CENTER_Y / PhotoFaceShape.PORTRAIT_RADIUS
    val drawn = floatArrayOf(0f, PhotoFaceShape.EYE_Y + spec.faceMesh.eyeYOffset * 42f)
    rig.layout(pose, centre, centre, scale, 1f)
    rig.head.mapPoints(drawn)
    rig.layout(pose, centre * 2f - drawn[0], centre + eyeY - drawn[1], scale, 1f)
    renderer.draw(canvas, rig, pose, 0f)
    return bitmap
}
