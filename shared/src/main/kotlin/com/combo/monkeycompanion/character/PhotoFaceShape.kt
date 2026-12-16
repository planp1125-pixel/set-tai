package com.combo.monkeycompanion.character

import kotlin.math.abs
import kotlin.math.roundToInt

/** Face proportions in units of the distance between the eyes. */
data class PhotoFaceShape(
    val outline: List<Pair<Float, Float>>,
    val height: Float,
    val eyeWidth: Float,
    val eyeSpacing: Float,
    val noseY: Float,
    val mouthY: Float,
    val smile: Float,
) {
    val scale get() = 64.7f / height

    fun anchor(target: MeshFeatureTarget): Pair<Float, Float>? {
        val side = when (target) {
            MeshFeatureTarget.TEMPLE_LEFT, MeshFeatureTarget.JAW_LEFT -> -1f
            MeshFeatureTarget.TEMPLE_RIGHT, MeshFeatureTarget.JAW_RIGHT -> 1f
            MeshFeatureTarget.CHIN_BOTTOM -> return outline.maxBy { it.second }
            else -> return null
        }
        val level = if (target.isTemple) -0.48f else mouthY
        return outline.minBy { (x, y) -> abs(y - level) + (1.2f - side * x) * 0.65f }
    }

    fun moveLowerFace(target: MeshFeatureTarget, dx: Float, dy: Float): PhotoFaceShape {
        val (anchorX, anchorY) = anchor(target) ?: return this
        return copy(outline = outline.map { (x, y) ->
            val distance = (x - anchorX) * (x - anchorX) + (y - anchorY) * (y - anchorY)
            val influence = (1f - distance / 0.48f).coerceIn(0f, 1f)
            (x + dx * influence).coerceIn(-2.25f, 2.25f) to (y + dy * influence).coerceIn(-2.5f, 2.5f)
        })
    }

    fun encode(): String = (listOf(height, eyeWidth, eyeSpacing, noseY, mouthY, smile) +
        outline.flatMap { (x, y) -> listOf(x, y) })
        .joinToString(";") { (it * 1000f).roundToInt().toString() }

    companion object {
        const val EYE_Y = -39.5f
        const val PORTRAIT_RADIUS = 2.13f
        const val PORTRAIT_CENTER_Y = 0.15f

        fun decode(value: String): PhotoFaceShape? {
            val parts = value.split(';', limit = 135)
            if (parts.size !in 30..134 || parts.size % 2 != 0) return null
            val n = parts.map { (it.toIntOrNull() ?: return null) / 1000f }
            val (height, width, spacing, nose, mouth) = n
            if (height !in 1.8f..4.3f || width !in 0.24f..0.72f || spacing !in 0.30f..0.50f ||
                nose !in 0.20f..1.15f || mouth !in 0.45f..1.65f || mouth <= nose ||
                n[5] !in -0.35f..0.85f || n.drop(6).any { abs(it) > 2.5f }
            ) return null
            return PhotoFaceShape(n.drop(6).chunked(2).map { it[0] to it[1] },
                height, width, spacing, nose, mouth, n[5])
        }
    }
}
