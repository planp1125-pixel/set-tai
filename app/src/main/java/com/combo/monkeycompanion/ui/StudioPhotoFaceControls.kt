package com.combo.monkeycompanion.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.combo.monkeycompanion.character.FaceMode

/** Photo controls intentionally delegate all mutations to CompanionStudioActivity. */
@Composable
internal fun StudioPhotoFaceControls(
    selectedFaceMode: FaceMode,
    onFaceMode: (FaceMode) -> Unit, onNudge: (Float, Float) -> Unit,
    onZoom: (Float) -> Unit, onReset: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Face style", style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(FaceMode.CHIBI_TWIN to "Cartoon", FaceMode.HD_TOON_PORTRAIT to "Shaded",
                FaceMode.REAL_FACE_CUTOUT to "Photo head", FaceMode.FULL_PHOTO_PUPPET to "Photo puppet").forEach { (mode, label) ->
                FilterChip(selected = mode == selectedFaceMode, onClick = { onFaceMode(mode) }, label = { Text(label) })
            }
        }
        Text("Face position and size", style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { onNudge(-2f, 0f) }) { Text("←") }
            OutlinedButton(onClick = { onNudge(0f, -2f) }) { Text("↑") }
            OutlinedButton(onClick = { onNudge(0f, 2f) }) { Text("↓") }
            OutlinedButton(onClick = { onNudge(2f, 0f) }) { Text("→") }
            OutlinedButton(onClick = { onZoom(-0.05f) }) { Text("−") }
            OutlinedButton(onClick = { onZoom(0.05f) }) { Text("+") }
            TextButton(onClick = onReset) { Text("Reset") }
        }
    }
}
