package com.combo.monkeycompanion.character

/**
 * v10.96.3: the cartoonist's trick. Each face is compared with the average of the 82 test faces (in eye distances)
 * and its most unusual proportions are pushed a little further: a wide face wider, a narrow jaw narrower, a long
 * chin longer. Eyes, hairline, nose and mouth stay where the photo put them. Off in the app ([STRENGTH] 0) until the
 * recognition check shows that it helps.
 */
internal object PhotoCaricature {
    const val STRENGTH = 0f
    const val TEST_STRENGTH = 0.6f

    // averages over the 82 test faces (v10.96.2 likeness run)
    private const val ASPECT = 0.779f   // face width / face height
    private const val JAW = 0.769f      // jaw width / face width
    private const val CHIN = 0.588f     // chin length / eye distance

    fun apply(shape: PhotoFaceShape?, g: StudioFaceGeometry, k: Float = STRENGTH): PhotoFaceShape? {
        if (shape == null || k <= 0f || g.faceHeight <= 0f || g.faceWidth <= 0f || g.eyeDistance <= 0f) return shape
        val sx = (1f + k * (g.faceWidth / g.faceHeight / ASPECT - 1f)).coerceIn(0.9f, 1.1f)
        val sj = (1f + k * (g.jawWidth / g.faceWidth / JAW - 1f)).coerceIn(0.9f, 1.12f)
        val sc = (1f + k * (g.chinLength / g.eyeDistance / CHIN - 1f)).coerceIn(0.85f, 1.2f)
        val chinY = shape.outline.maxOf { it.second }
        val span = (chinY - shape.noseY).coerceAtLeast(0.1f)
        val outline = shape.outline.map { (x, y) ->
            val t = ((y - shape.noseY) / span).coerceIn(0f, 1f)        // 0 above the nose, 1 at the chin
            val nx = x * sx * (1f + (sj - 1f) * t)
            val ny = if (y > shape.mouthY) shape.mouthY + (y - shape.mouthY) * sc else y
            nx.coerceIn(-2.25f, 2.25f) to ny.coerceIn(-2.5f, 2.5f)
        }
        val height = (outline.maxOf { it.second } - outline.minOf { it.second }).coerceIn(1.8f, 4.3f)
        return shape.copy(outline = outline, height = height)
    }
}
