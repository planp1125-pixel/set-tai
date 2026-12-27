package com.combo.monkeycompanion.ui

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt

internal data class StudioPhoto(val bitmap: Bitmap, val faces: List<Rect>)

internal const val STUDIO_CROP_ASPECT_HEIGHT = 1.35f

internal fun studioCropRect(
    width: Int, height: Int, center: Offset, size: Float, aspectHeight: Float = 1f,
): Rect {
    val maxW = minOf(width.toFloat(), height / aspectHeight)
    val cropW = size.coerceIn(1f, maxW).roundToInt().coerceIn(1, width)
    val cropH = (cropW * aspectHeight).roundToInt().coerceIn(1, height)
    val left = (center.x - cropW / 2f).roundToInt().coerceIn(0, width - cropW)
    val top = (center.y - cropH / 2f).roundToInt().coerceIn(0, height - cropH)
    return Rect(left, top, left + cropW, top + cropH)
}

private fun initialCenter(photo: StudioPhoto, face: Rect?): Offset = face?.let {
    Offset(it.exactCenterX(), it.exactCenterY())
} ?: Offset(photo.bitmap.width / 2f, photo.bitmap.height / 2f)

@Composable
internal fun StudioPhotoCrop(
    photo: StudioPhoto, loading: Boolean, error: String?, close: () -> Unit,
    replace: () -> Unit, accept: (Rect, Rect?) -> Unit,
) {
    var selected by remember(photo) { mutableIntStateOf(if (photo.faces.isEmpty()) -1 else 0) }
    val face = photo.faces.getOrNull(selected)
    var center by remember(photo) { mutableStateOf(initialCenter(photo, photo.faces.firstOrNull())) }
    var zoom by remember(photo) { mutableFloatStateOf(1f) }
    val bitmap = photo.bitmap
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val shortSide = minOf(bitmap.width, bitmap.height)
    val base = face?.let { max(it.width(), it.height()) * 1.60f } ?: shortSide * 0.80f
    val crop = studioCropRect(bitmap.width, bitmap.height, center, base / zoom, aspectHeight = STUDIO_CROP_ASPECT_HEIGHT)
    val highlight = MaterialTheme.colorScheme.primary
    val otherFace = MaterialTheme.colorScheme.onPrimary
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Fit your photo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(when (photo.faces.size) {
                    0 -> "Move the frame around one face, then try again. A clear, front-facing photo works best."
                    1 -> "Include the hair, eyes, chin, and full beard. Drag to move the crop."
                    else -> "Choose one face, then adjust the crop."
                }, style = MaterialTheme.typography.bodyMedium)
                if (photo.faces.size > 1) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        photo.faces.forEachIndexed { index, bounds ->
                            FilterChip(selected = selected == index, enabled = !loading,
                                onClick = { selected = index; center = initialCenter(photo, bounds); zoom = 1f },
                                label = { Text("Face ${index + 1}") })
                        }
                    }
                }
                Canvas(Modifier.fillMaxWidth().height(205.dp).semantics { contentDescription = "Photo and face crop preview" }
                    .pointerInput(bitmap, loading) {
                        if (loading) return@pointerInput
                        detectDragGestures { change, delta ->
                            change.consume()
                            val displayScale = minOf(size.width.toFloat() / bitmap.width, size.height.toFloat() / bitmap.height)
                            val next = center + delta / displayScale
                            center = Offset(next.x.coerceIn(0f, bitmap.width.toFloat()), next.y.coerceIn(0f, bitmap.height.toFloat()))
                        }
                    }) {
                    val scale = minOf(size.width / bitmap.width, size.height / bitmap.height)
                    val width = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
                    val height = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
                    val origin = IntOffset(((size.width - width) / 2f).roundToInt(), ((size.height - height) / 2f).roundToInt())
                    drawImage(image, dstOffset = origin, dstSize = IntSize(width, height))
                    fun position(rect: Rect) = Offset(origin.x + rect.left * scale, origin.y + rect.top * scale)
                    fun dimensions(rect: Rect) = Size(rect.width() * scale, rect.height() * scale)
                    photo.faces.forEach { bounds ->
                        drawRect(if (bounds == face) highlight else otherFace.copy(alpha = 0.65f), position(bounds),
                            dimensions(bounds), style = Stroke(1.5.dp.toPx()))
                    }
                    drawRect(Color.Black.copy(alpha = 0.72f), position(crop), dimensions(crop), style = Stroke(5.dp.toPx()))
                    drawRect(Color.White, position(crop), dimensions(crop), style = Stroke(2.dp.toPx()))
                }
                Text("Crop zoom", style = MaterialTheme.typography.labelMedium)
                Slider(value = zoom, onValueChange = { zoom = it }, enabled = !loading,
                    valueRange = 0.65f..1.6f, modifier = Modifier.semantics { contentDescription = "Crop zoom" })
                if (loading) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("Fitting eyes, nose, mouth and jaw", style = MaterialTheme.typography.bodySmall)
                } else if (error != null) {
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = { Button(enabled = !loading, onClick = { accept(crop, face) }) { Text("Use this crop") } },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = close) { Text("Cancel") }
                if (!loading) TextButton(onClick = replace) { Text("Change photo") }
            }
        }
    )
}
