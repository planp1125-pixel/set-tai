package com.combo.monkeycompanion.character

import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceLandmark
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.hypot

/** The bundled model runs on the selected bitmap on this phone. */
internal object StudioFaceDetector {
    fun faces(bitmap: Bitmap): List<Rect> =
        detect(bitmap, contours = false).mapNotNull { face ->
            Rect(face.boundingBox).takeIf { it.intersect(0, 0, bitmap.width, bitmap.height) }
        }.sortedWith(compareBy<Rect> { it.centerX() }.thenBy { it.centerY() })

    fun measure(bitmap: Bitmap, selected: Rect?, parts: PersonParts? = null): StudioFaceGeometry? {
        val face = detect(bitmap, contours = true).firstOrNull() ?: return null
        if (abs(face.headEulerAngleY) > 30 || abs(face.headEulerAngleZ) > 22) return null
        if (selected != null && !selected.contains(face.boundingBox.centerX(), face.boundingBox.centerY())) return null

        val left = face.eyeContour(FaceContour.LEFT_EYE, FaceLandmark.LEFT_EYE) ?: return null
        val right = face.eyeContour(FaceContour.RIGHT_EYE, FaceLandmark.RIGHT_EYE) ?: return null
        val outline = face.getContour(FaceContour.FACE)?.points.orEmpty()
        val noseBase = face.contour(FaceContour.NOSE_BOTTOM) ?: return null
        val bridge = face.contour(FaceContour.NOSE_BRIDGE) ?: return null
        val upperLip = face.contour(FaceContour.UPPER_LIP_TOP) ?: return null
        val lowerLip = face.contour(FaceContour.LOWER_LIP_BOTTOM) ?: return null
        val height = face.boundingBox.height().toFloat()
        val width = face.boundingBox.width().toFloat()
        val eyeLine = (left.y + right.y) / 2f
        val eyeDistance = hypot(left.x - right.x, left.y - right.y)
        if (height < 48f || width < 48f || eyeDistance < 16f || outline.size < 3) return null

        val chinY = outline.maxOf { it.y }
        val jawY = eyeLine + 0.72f * (chinY - eyeLine)
        val jawEdges = outline.indices.mapNotNull { i ->
            val a = outline[i]
            val b = outline[(i + 1) % outline.size]
            if ((a.y <= jawY) == (b.y <= jawY)) null
            else a.x + (b.x - a.x) * (jawY - a.y) / (b.y - a.y)
        }
        if (jawEdges.size < 2) return null
        val centerX = (left.x + right.x) / 2f
        val measuredOutline = outline.map { (it.x - centerX) / eyeDistance to (it.y - eyeLine) / eyeDistance }
        val lipLine = face.getContour(FaceContour.UPPER_LIP_BOTTOM)?.points.orEmpty()
        val lipAtCenter = lipLine.minByOrNull { abs(it.x - (upperLip.x + lowerLip.x) / 2f) }
        val contourSmile = if (lipAtCenter != null) {
            val corners = (lipLine.minBy { it.x }.y + lipLine.maxBy { it.x }.y) / 2f
            ((lipAtCenter.y - corners) / eyeDistance * 5f).coerceIn(-0.35f, 0.85f)
        } else 0f
        val smileProbability = face.smilingProbability ?: runCatching {
            detect(bitmap, contours = false, classify = true)
                .filter { face.boundingBox.contains(it.boundingBox.centerX(), it.boundingBox.centerY()) }
                .minByOrNull { hypot(it.boundingBox.exactCenterX() - face.boundingBox.exactCenterX(),
                    it.boundingBox.exactCenterY() - face.boundingBox.exactCenterY()) }?.smilingProbability
        }.getOrNull()
        val faceShape = PhotoFaceShape(
            outline = measuredOutline,
            height = (measuredOutline.maxOf { it.second } - measuredOutline.minOf { it.second }).coerceIn(1.8f, 4.3f),
            eyeWidth = ((left.width + right.width) / 2f / eyeDistance).coerceIn(0.24f, 0.72f),
            eyeSpacing = (eyeDistance / width).coerceIn(0.30f, 0.50f),
            noseY = ((noseBase.y - eyeLine) / eyeDistance).coerceIn(0.20f, 1.10f),
            mouthY = (((upperLip.y + lowerLip.y) / 2f - eyeLine) / eyeDistance).coerceIn(0.45f, 1.65f),
            smile = photoRestingSmile(smileProbability, contourSmile),
        ).takeIf { shape ->
            shape.outline.size in 12..64 && shape.outline.all { abs(it.first) <= 2.5f && abs(it.second) <= 2.5f } &&
                shape.mouthY > shape.noseY
        }

        val units = FaceUnits(left.x to left.y, right.x to right.y)
        val nosePoints = face.getContour(FaceContour.NOSE_BOTTOM)?.points.orEmpty()
        val noseWing = noseWingLevel(nosePoints, units)
        val browTop = listOfNotNull(
            face.getContour(FaceContour.LEFT_EYEBROW_TOP)?.points,
            face.getContour(FaceContour.RIGHT_EYEBROW_TOP)?.points,
        ).flatten().map { units.project(it.x, it.y).second }.minOrNull()?.coerceIn(-0.62f, -0.25f) ?: -0.38f
        val masks = parts?.let {
            runCatching {
                LookTracer.trace(
                    bitmap, it, outline.map { point -> point.x to point.y },
                    units, noseWing,
                    RectF(minOf(upperLip.left, lowerLip.left), minOf(upperLip.top, lowerLip.top),
                        maxOf(upperLip.right, lowerLip.right), maxOf(upperLip.bottom, lowerLip.bottom)),
                    browTop = browTop,
                )
            }.getOrNull()
        }
        val lookShapes = traceFaceFeatures(face, units, masks)
        val eyewear = PortraitAppearance.eyewear(bitmap, units, lookShapes)
        val whiteReference = PortraitAppearance.neutralHighlight(bitmap, parts)
        val skin = parts?.let { runCatching { regionSamples(bitmap, it, PersonParts.FACE_SKIN, face.boundingBox)?.let(::skinColour) }.getOrNull() }
        val editableTrace = lookShapes.faceOutline?.points?.chunked(2)?.map { (x, y) -> x to y }
            ?.takeIf { it.size in 12..48 && it.all { (x, y) -> abs(x) <= 2.5f && abs(y) <= 2.5f } }

        val built = StudioFaceGeometry(
            eyeCenter = PointF(centerX, eyeLine),
            eyeDistance = eyeDistance,
            faceWidth = width,
            faceHeight = height,
            eyeAspect = (left.height / left.width + right.height / right.width) / 2f,
            noseWidth = noseBase.width,
            noseLength = (noseBase.y - bridge.top).coerceAtLeast(1f),
            noseOffset = (noseBase.x - centerX) / width,
            mouthWidth = maxOf(upperLip.width, lowerLip.width),
            mouthOffset = ((upperLip.x + lowerLip.x) / 2f - centerX) / width,
            jawWidth = jawEdges.max() - jawEdges.min(),
            chinLength = (chinY - lowerLip.bottom).coerceAtLeast(1f),
            lipHeight = (lowerLip.bottom - upperLip.top).coerceAtLeast(1f),
            photoShape = faceShape?.let { if (editableTrace != null) it.copy(outline = editableTrace) else it },   // see PhotoCaricature
            lookShapes = lookShapes,
            hair = runCatching { traceHair(bitmap, face, outline, centerX, eyeLine, eyeDistance, parts) }.getOrNull(),
            skin = skin,
            hairColour = parts?.let { runCatching { regionSamples(bitmap, it, PersonParts.HAIR, face.boundingBox)?.let { pixels -> PortraitAppearance.hairShade(pixels, whiteReference, skin) } }.getOrNull() },
            beard = parts?.let {   // v10.95.1: always, so a thick moustache the tracer missed on dark skin still counts
                runCatching { beardZones(bitmap, face, it, centerX, eyeLine, eyeDistance) }.getOrNull()
            },
            eyewear = eyewear,
            whiteReference = whiteReference,
            clothes = parts?.let { runCatching { clothesColour(bitmap, it, face.boundingBox) }.getOrNull() },
        )
        // v10.96.3: off until the recognition check shows it helps (PhotoCaricature.STRENGTH)
        return if (PhotoCaricature.STRENGTH > 0f) built.copy(photoShape = PhotoCaricature.apply(built.photoShape, built)) else built
    }

    /** v10.94: the main colour of the clothes under the face (shirt, collar, saree), from the segmentation model. */
    private fun clothesColour(bmp: Bitmap, parts: PersonParts, box: Rect): Int? {
        val y0 = (box.bottom + box.height() / 8).coerceIn(0, bmp.height)
        val x0 = (box.left - box.width() / 2).coerceAtLeast(0)
        val x1 = (box.right + box.width() / 2).coerceAtMost(bmp.width)
        val step = (box.width() / 60).coerceAtLeast(1)
        val pixels = ArrayList<Int>()
        var y = y0
        while (y < bmp.height) {
            var x = x0
            while (x < x1) {
                if (parts.at(x.toFloat(), y.toFloat()) == PersonParts.CLOTHES) pixels += bmp.getPixel(x, y)
                x += step
            }
            y += step
        }
        if (pixels.size < 60) return null
        // Largest group of similar colours, so a tie, buttons or a pattern do not muddy the shirt colour.
        val groups = pixels.groupBy {
            (android.graphics.Color.red(it) / 43) * 36 + (android.graphics.Color.green(it) / 43) * 6 + android.graphics.Color.blue(it) / 43
        }
        val main = groups.values.maxBy { it.size }
        if (main.size < pixels.size / 5) return null
        return android.graphics.Color.rgb(
            main.sumOf { android.graphics.Color.red(it) } / main.size,
            main.sumOf { android.graphics.Color.green(it) } / main.size,
            main.sumOf { android.graphics.Color.blue(it) } / main.size,
        )
    }

    /**
     * v10.59: measure the real hair outline. Rays go out from the face edge every 15° over the head; a pixel
     * counts as hair when its colour is nearer the sampled hair colour than the skin or the background.
     */
    /** v10.61: true colour of a region (skin or hair) near the face; shine and deep shadow are left out. */
    private fun regionSamples(bmp: Bitmap, parts: PersonParts, label: Int, box: Rect): List<Int>? {
        val pad = box.width() / 2
        val y0 = (box.top - pad).coerceAtLeast(0)
        val y1 = (box.bottom + pad / 2).coerceAtMost(bmp.height)
        val x0 = (box.left - pad).coerceAtLeast(0)
        val x1 = (box.right + pad).coerceAtMost(bmp.width)
        fun sample(step: Int, skipBgEdge: Boolean): ArrayList<Int> {
            val pixels = ArrayList<Int>()
            var y = y0
            while (y < y1) {
                var x = x0
                while (x < x1) {
                    val fx = x.toFloat()
                    val fy = y.toFloat()
                    if (parts.at(fx, fy) == label) {
                        val onBgEdge = skipBgEdge && (
                            parts.at(fx - 2f, fy) == PersonParts.BACKGROUND ||
                            parts.at(fx + 2f, fy) == PersonParts.BACKGROUND ||
                            parts.at(fx, fy - 2f) == PersonParts.BACKGROUND ||
                            parts.at(fx, fy + 2f) == PersonParts.BACKGROUND
                        )
                        if (!onBgEdge) pixels += bmp.getPixel(x, y)
                    }
                    x += step
                }
                y += step
            }
            return pixels
        }
        val minCount = if (label == PersonParts.HAIR) 16 else 40
        if (label == PersonParts.HAIR) {
            val interior = sample(2, skipBgEdge = true)
            if (interior.size >= 40) return interior
            val fineInterior = sample(1, skipBgEdge = true)
            if (fineInterior.size >= minCount) return fineInterior
        }
        val coarse = sample(2, skipBgEdge = false)
        val pixels = if (coarse.size >= 40) coarse else sample(1, skipBgEdge = false)
        return pixels.takeIf { it.size >= minCount }
    }

    private fun skinColour(pixels: List<Int>): Int {
        fun lum(c: Int) = (android.graphics.Color.red(c) * 3 + android.graphics.Color.green(c) * 4 + android.graphics.Color.blue(c)) / 8
        val n = pixels.size
        val pick = pixels.sortedBy(::lum).subList(n / 4, n * 85 / 100)
        val r = pick.sumOf { android.graphics.Color.red(it) } / pick.size
        val g = pick.sumOf { android.graphics.Color.green(it) } / pick.size
        val b = pick.sumOf { android.graphics.Color.blue(it) } / pick.size
        // Black-and-white / grayscale photos have near-zero chroma; map to a warm natural skin tone instead of grey.
        if (maxOf(r, g, b) - minOf(r, g, b) <= 8) {
            val l = (r * 3 + g * 4 + b) / 8f
            return android.graphics.Color.rgb(
                (l * 1.08f).toInt().coerceIn(96, 238),
                (l * 0.89f).toInt().coerceIn(72, 200),
                (l * 0.74f).toInt().coerceIn(54, 168),
            )
        }
        return android.graphics.Color.rgb(r, g, b)
    }

    /** v10.61: how much of each beard zone is hair (not face skin): upper lip, chin, jaw sides, cheeks. */
    private fun beardZones(bmp: Bitmap, face: Face, parts: PersonParts, cx: Float, eyeY: Float, eyeDist: Float): BeardZones? {
        fun lum(x: Float, y: Float): Int? {
            val ix = x.toInt(); val iy = y.toInt()
            if (ix !in 0 until bmp.width || iy !in 0 until bmp.height) return null
            val c = bmp.getPixel(ix, iy)
            return (android.graphics.Color.red(c) * 3 + android.graphics.Color.green(c) * 4 + android.graphics.Color.blue(c)) / 8
        }
        // clean skin brightness from the upper cheeks (under the eyes, beside the nose)
        val cheek = ArrayList<Int>()
        for (sign in listOf(-1f, 1f)) for (dy in -3..3) for (dx in -3..3)
            lum(cx + sign * eyeDist * 0.42f + dx * 2, eyeY + eyeDist * 0.42f + dy * 2)?.let { cheek += it }
        if (cheek.isEmpty()) return null
        cheek.sort()
        val skinLum = cheek[cheek.size / 2]
        // the model counts a beard as face skin, so skin clearly darker than the cheeks is beard too
        val beardBelow = (skinLum * 0.72f).toInt()
        val noseBottom = face.getContour(FaceContour.NOSE_BOTTOM)?.points ?: return null
        val upperLip = face.getContour(FaceContour.UPPER_LIP_TOP)?.points ?: return null
        val lowerLip = face.getContour(FaceContour.LOWER_LIP_BOTTOM)?.points ?: return null
        val outline = face.getContour(FaceContour.FACE)?.points ?: return null
        val noseY = noseBottom.maxOf { it.y }
        val lipTop = upperLip.minOf { it.y }
        val lipBottom = lowerLip.maxOf { it.y }
        val mouthL = upperLip.minOf { it.x }; val mouthR = upperLip.maxOf { it.x }
        val chinY = outline.maxOf { it.y }
        // v10.95.3: middle brightness of a zone against the cheeks; a dark moustache is far below 1, clean skin near 1,
        // grey or white hair above 1. Chin shadow under the lip barely moves it, unlike the dark-pixel share.
        fun tone(x0: Float, x1: Float, y0: Float, y1: Float): Float {
            val values = ArrayList<Int>()
            var y = y0
            while (y < y1) {
                var x = x0
                while (x < x1) {
                    when (parts.at(x, y)) {
                        PersonParts.FACE_SKIN, PersonParts.HAIR, PersonParts.OTHERS -> lum(x, y)?.let { values += it }
                        else -> {}
                    }
                    x += 1.5f
                }
                y += 1.5f
            }
            if (values.size < 6) return Float.NaN
            values.sort()
            return values[values.size / 2] / skinLum.coerceAtLeast(1).toFloat()
        }
        fun cover(x0: Float, x1: Float, y0: Float, y1: Float): Float {
            var hair = 0; var all = 0
            var y = y0
            while (y < y1) {
                var x = x0
                while (x < x1) {
                    when (parts.at(x, y)) {
                        PersonParts.FACE_SKIN -> { all++; if ((lum(x, y) ?: 255) < beardBelow) hair++ }
                        PersonParts.HAIR, PersonParts.OTHERS -> { hair++; all++ }
                    }
                    x += 1.5f
                }
                y += 1.5f
            }
            return if (all < 6) 0f else hair.toFloat() / all
        }
        val side = eyeDist * 0.22f
        return BeardZones(
            upperLip = cover(mouthL, mouthR, noseY + 1f, lipTop),
            chin = cover(cx - eyeDist * 0.3f, cx + eyeDist * 0.3f, lipBottom + 1f, chinY - 1f),
            jawSides = (cover(mouthL - side * 2f, mouthL - side * 0.4f, lipBottom, chinY - side) +
                cover(mouthR + side * 0.4f, mouthR + side * 2f, lipBottom, chinY - side)) / 2f,
            cheeks = (cover(mouthL - side * 2.4f, mouthL - side, noseY, lipTop + side) +
                cover(mouthR + side, mouthR + side * 2.4f, noseY, lipTop + side)) / 2f,
            upperLipTone = tone(mouthL, mouthR, noseY + 1f, lipTop),
            chinTone = tone(cx - eyeDist * 0.3f, cx + eyeDist * 0.3f, lipBottom + 1f, chinY - 1f),
            // v10.97.12: the moustache ends. Up: just above and outside each mouth corner, where handlebar tips curl;
            // down: beside each mouth corner, from the top of the upper lip to the middle of the lips, where a retro
            // moustache hangs. The lighter side counts, so both ends must be dark (one shadowed corner is not enough).
            upTips = maxOf(
                tone(mouthL - eyeDist * 0.24f, mouthL - eyeDist * 0.07f, lipTop - eyeDist * 0.20f, lipTop - eyeDist * 0.05f),
                tone(mouthR + eyeDist * 0.07f, mouthR + eyeDist * 0.24f, lipTop - eyeDist * 0.20f, lipTop - eyeDist * 0.05f),
            ),
            // the cheek just above each tip, lighter side not counted: handlebar tips have bare cheek above them, a full
            // beard that grows high on the cheeks does not
            aboveTips = minOf(
                tone(mouthL - eyeDist * 0.24f, mouthL - eyeDist * 0.07f, lipTop - eyeDist * 0.42f, lipTop - eyeDist * 0.26f),
                tone(mouthR + eyeDist * 0.07f, mouthR + eyeDist * 0.24f, lipTop - eyeDist * 0.42f, lipTop - eyeDist * 0.26f),
            ),
            droopTips = maxOf(
                tone(mouthL - eyeDist * 0.10f, mouthL + eyeDist * 0.01f, lipTop, (lipTop + lipBottom) / 2f),
                tone(mouthR - eyeDist * 0.01f, mouthR + eyeDist * 0.10f, lipTop, (lipTop + lipBottom) / 2f),
            ),
        )
    }

    private fun traceHair(bmp: Bitmap, face: Face, outline: List<PointF>, cx: Float, eyeY: Float, eyeDist: Float,
                          parts: PersonParts?): HairTrace? {
        val w = bmp.width; val h = bmp.height
        fun px(x: Float, y: Float): Int? {
            val ix = x.toInt(); val iy = y.toInt()
            return if (ix in 0 until w && iy in 0 until h) bmp.getPixel(ix, iy) else null
        }
        fun avg(x: Float, y: Float, r: Int): Int? {
            var rs = 0; var gs = 0; var bs = 0; var n = 0
            for (dy in -r..r) for (dx in -r..r) px(x + dx, y + dy)?.let { rs += android.graphics.Color.red(it); gs += android.graphics.Color.green(it); bs += android.graphics.Color.blue(it); n++ }
            return if (n == 0) null else android.graphics.Color.rgb(rs / n, gs / n, bs / n)
        }
        fun dist(a: Int, b: Int): Int = abs(android.graphics.Color.red(a) - android.graphics.Color.red(b)) +
            abs(android.graphics.Color.green(a) - android.graphics.Color.green(b)) + abs(android.graphics.Color.blue(a) - android.graphics.Color.blue(b))
        fun lum(c: Int) = (android.graphics.Color.red(c) * 3 + android.graphics.Color.green(c) * 4 + android.graphics.Color.blue(c)) / 8

        val skin = avg(cx - eyeDist * 0.45f, eyeY + eyeDist * 0.45f, 3) ?: return null
        val corners = listOfNotNull(avg(4f, 4f, 3), avg(w - 5f, 4f, 3))
        val bg = corners.firstOrNull() ?: return null
        val top = outline.minOf { it.y }
        // hair colour: the darker half of pixels just above the forehead that are neither skin nor background
        val samples = ArrayList<Int>()
        var y = top - eyeDist * 0.05f
        while (y > top - eyeDist * 0.45f && y > 0) {
            var x = cx - eyeDist * 0.4f
            while (x < cx + eyeDist * 0.4f) {
                px(x, y)?.let { if (dist(it, skin) > 60 && corners.all { b -> dist(it, b) > 60 }) samples += it }
                x += 2f
            }
            y -= 2f
        }
        if (parts == null && samples.size < 20) return HairTrace(List(HairTrace.POINTS) { 0f }, 0f, 0f, 0f)
        if (samples.isEmpty()) samples += skin
        samples.sortBy { lum(it) }
        val dark = samples.take(samples.size / 2 + 1)
        val hair = android.graphics.Color.rgb(dark.sumOf { android.graphics.Color.red(it) } / dark.size,
            dark.sumOf { android.graphics.Color.green(it) } / dark.size, dark.sumOf { android.graphics.Color.blue(it) } / dark.size)
        // v10.60.1: a background close to the hair colour (dark wall, dark photo edge) can't be told apart from hair:
        // don't guess, let the drawn style be used instead
        if (parts == null && corners.any { dist(it, hair) < 75 }) return null
        fun isHair(x: Float, y: Float): Boolean {
            if (parts != null) return parts.isHair(x, y) // v10.61: the segmentation model knows exactly
            val c = px(x, y) ?: return false
            val d = dist(c, hair)
            return d < 110 && d < dist(c, skin) && corners.all { d < dist(c, it) }
        }

        // face edge radius along a ray from the eye centre
        fun faceRadius(angle: Double): Float {
            val dx = kotlin.math.cos(angle).toFloat(); val dy = -kotlin.math.sin(angle).toFloat()
            return outline.maxOf { p -> val vx = p.x - cx; val vy = p.y - eyeY
                val along = vx * dx + vy * dy
                if (along <= 0f) 0f else if (abs(vx * dy - vy * dx) < eyeDist * 0.25f) along else 0f }
                .takeIf { it > 0f } ?: (eyeDist * 1.1f)
        }
        val crown = (0 until HairTrace.POINTS).map { i ->
            val a = Math.toRadians(180.0 - i * 15.0)
            val dx = kotlin.math.cos(a).toFloat(); val dy = -kotlin.math.sin(a).toFloat()
            val r0 = faceRadius(a)
            val step = maxOf(1f, r0 / 60f)
            // v10.61.1: first find where the hair starts (skin / forehead comes first), then follow it outward
            var r = r0 * 0.85f
            while (r < r0 * 1.35f && !isHair(cx + dx * r, eyeY + dy * r)) r += step
            var last = r0; var gap = 0f
            if (r < r0 * 1.35f) while (r < r0 * 2.2f && gap < r0 * 0.10f) {
                if (isHair(cx + dx * r, eyeY + dy * r)) { last = r; gap = 0f } else gap += step
                r += step
            }
            ((last - r0) / r0).coerceIn(0f, 0.45f)
        }
        // fringe: how far down the forehead the hair comes, at the left and right of centre
        val browY = listOfNotNull(face.getContour(FaceContour.LEFT_EYEBROW_TOP), face.getContour(FaceContour.RIGHT_EYEBROW_TOP))
            .flatMap { it.points }.map { it.y }.average().toFloat().takeIf { !it.isNaN() } ?: (eyeY - eyeDist * 0.35f)
        val forehead = (browY - top).coerceAtLeast(eyeDist * 0.3f)
        fun fringe(x: Float): Float {
            var yy = browY - eyeDist * 0.08f
            while (yy > top - eyeDist * 0.2f) { if (isHair(x, yy)) break; yy -= 1f }
            return (1f - (browY - yy) / forehead).coerceIn(0f, 1f)
        }
        // sides: how far hair runs down beside the face, measured from the eye line (1 = chin)
        val chin = outline.maxOf { it.y }
        fun sideLength(sign: Float): Float {
            val edge = outline.filter { abs(it.y - eyeY) < eyeDist * 0.3f }.let { pts ->
                if (pts.isEmpty()) cx + sign * eyeDist else if (sign < 0) pts.minOf { it.x } else pts.maxOf { it.x } }
            val x = edge + sign * eyeDist * 0.12f
            var yy = eyeY; var last = eyeY; var gap = 0f
            while (yy < h - 1 && gap < eyeDist * 0.25f) { if (isHair(x, yy)) { last = yy; gap = 0f } else gap += 1f; yy += 1f }
            return ((last - eyeY) / (chin - eyeY).coerceAtLeast(1f)).coerceIn(0f, 1.8f)
        }
        return HairTrace(crown, fringe(cx - eyeDist * 0.35f), fringe(cx + eyeDist * 0.35f),
            maxOf(sideLength(-1f), sideLength(1f)))
    }

    private fun detect(bitmap: Bitmap, contours: Boolean, classify: Boolean = contours): List<Face> {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setContourMode(if (contours) FaceDetectorOptions.CONTOUR_MODE_ALL else FaceDetectorOptions.CONTOUR_MODE_NONE)
            .setMinFaceSize(0.08f)
            .apply {
                if (classify) {
                    setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                    setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                }
            }
            .build()
        val detector = FaceDetection.getClient(options)
        return try {
            Tasks.await(detector.process(InputImage.fromBitmap(bitmap, 0)), 12, TimeUnit.SECONDS)
        } finally {
            detector.close()
        }
    }

    private fun Face.eyeContour(type: Int, landmark: Int): Contour? =
        contour(type) ?: getLandmark(landmark)?.position?.let { point ->
            val halfWidth = boundingBox.width() * 0.09f
            val halfHeight = halfWidth * 0.37f
            Contour(point.x - halfWidth, point.y - halfHeight, point.x + halfWidth, point.y + halfHeight)
        }

    private fun Face.contour(type: Int): Contour? =
        getContour(type)?.points?.takeIf { it.size >= 2 }?.let { points ->
            Contour(points.minOf { it.x }, points.minOf { it.y }, points.maxOf { it.x }, points.maxOf { it.y })
        }

    private data class Contour(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val width: Float get() = (right - left).coerceAtLeast(1f)
        val height: Float get() = (bottom - top).coerceAtLeast(1f)
        val x: Float get() = (left + right) / 2f
        val y: Float get() = (top + bottom) / 2f
    }
}

internal data class StudioFaceGeometry(
    val eyeCenter: PointF, val eyeDistance: Float, val faceWidth: Float, val faceHeight: Float, val eyeAspect: Float,
    val noseWidth: Float, val noseLength: Float, val noseOffset: Float, val mouthWidth: Float, val mouthOffset: Float,
    val jawWidth: Float, val chinLength: Float, val lipHeight: Float,
    val hair: HairTrace? = null,
    /** v10.61, from the segmentation model when available */
    val skin: Int? = null,
    val hairColour: Int? = null,
    val beard: BeardZones? = null,
    val photoShape: PhotoFaceShape? = null,
    val lookShapes: LookShapes? = null,
    val eyewear: PhotoEyewear? = null,
    val whiteReference: Int? = null,
    /** v10.94: main clothes colour under the face, when the segmentation model found clothes. */
    val clothes: Int? = null,
) {
    /** v10.59 cartoon rule: what makes you different from the average face is drawn a bit stronger, not averaged away. */
    private fun boost(ratio: Float, average: Float = 1f) = average + (ratio - average) * EXAGGERATE

    /** Convert measured proportions to the existing animated character's editable mesh. */
    fun fit(mesh: FaceLandmarkMesh): FaceLandmarkMesh = mesh.copy(
        eyeSpacingRatio = (eyeDistance / faceWidth).coerceIn(0.30f, 0.50f),
        eyeAspectRatio = (if (photoShape != null) eyeAspect else boost(eyeAspect, 0.36f)).coerceIn(0.25f, 0.60f),
        noseWidthRatio = boost(noseWidth / eyeDistance / 0.55f).coerceIn(0.65f, 1.55f),
        noseLengthRatio = boost(noseLength / eyeDistance / 0.65f).coerceIn(0.65f, 1.50f),
        noseXOffset = (noseOffset * 1.5f).coerceIn(-0.14f, 0.14f),
        mouthWidthRatio = boost(mouthWidth / eyeDistance / 0.86f).coerceIn(0.65f, 1.55f),
        mouthXOffset = (mouthOffset * 1.5f).coerceIn(-0.14f, 0.14f),
        jawWidthRatio = boost(jawWidth / faceWidth / 0.75f).coerceIn(0.72f, 1.30f),
        chinLengthRatio = boost(chinLength / eyeDistance / 0.46f).coerceIn(0.70f, 1.38f),
        lipFullnessRatio = boost(lipHeight / mouthWidth / 0.23f).coerceIn(0.65f, 1.55f),
        headAspectWidthToHeight = (faceWidth / faceHeight).coerceIn(0.62f, 1.02f),
        photoShape = photoShape,
    )

    companion object {
        const val EXAGGERATE = 1.6f
    }
}

/** v10.61: share of each beard zone covered by hair, 0..1. */
internal data class BeardZones(
    val upperLip: Float, val chin: Float, val jawSides: Float, val cheeks: Float,
    val upperLipTone: Float = Float.NaN, val chinTone: Float = Float.NaN,
    /** v10.97.12: tone of the darker-looking moustache ends against the cheeks: above-outside (up) and beside (down) the mouth corners */
    val upTips: Float = Float.NaN, val droopTips: Float = Float.NaN, val aboveTips: Float = Float.NaN,
) {
    /** v10.95.3: the upper lip is clearly darker than the cheeks while the chin is plain skin: a moustache, nothing else. */
    // v10.96: no jaw-side condition: on the phone, hair and shadow beside the jaw read 0.7 to 0.96 on moustache-only faces
    val darkLip: Boolean get() = upperLipTone < 0.65f && upperLip > 0.5f
    val moustacheOnly: Boolean get() = darkLip && chinTone in 0.7f..1.0f

    /** v10.96.1: a thin pencil moustache covers less of the upper lip than a thick one (0.72 against 0.86 to 0.98). */
    val thinMoustache: Boolean get() = upperLip < 0.8f

    /** v10.96.2: thin covers under 0.8 of the lip; thick is very dark (under 0.3) or covers nearly all of it and is dark. */
    fun moustacheShape(): MoustacheShape = when {
        !darkLip -> MoustacheShape.CLASSIC
        // v10.97.12: ends turned up (Kamal) or hanging down beside the lips on a bare chin (a retro moustache)
        upTips < TIP_DARK && aboveTips > 0.8f -> MoustacheShape.HANDLEBAR
        droopTips < TIP_DARK && chinTone > 0.7f -> MoustacheShape.RETRO
        // v10.97.11: a lip this dark (under 0.45 of the cheeks) is a dense moustache even where it covers under 0.8 of
        // the lip: Gokul's thick moustache read 0.39/0.70 on the phone and was drawn as a pencil line on the lip
        thinMoustache && upperLipTone >= 0.45f -> MoustacheShape.PENCIL
        thinMoustache -> MoustacheShape.CLASSIC
        upperLipTone < 0.3f || (upperLip >= 0.95f && upperLipTone < 0.45f) -> MoustacheShape.THICK
        else -> MoustacheShape.CLASSIC
    }

    private companion object {
        /** v10.97.12: a moustache end reads as hair when its zone is under this share of the cheek brightness */
        const val TIP_DARK = 0.62f
    }

    /** v10.96.1: white or grey beard: lip and chin both clearly lighter than the cheeks (1.66 and 1.75 on your photo). */
    val whiteBeard: Boolean get() = upperLipTone > 1.3f && chinTone > 1.3f

    /** v10.95.3: upper lip and chin both close to the cheek tone: clean shaven, whatever the chin shadow. */
    val cleanShaven: Boolean get() = upperLipTone in 0.75f..1.0f && chinTone in 0.75f..1.0f && upperLip < 0.5f

    fun style(): FacialHairStyle = when {
        moustacheOnly -> FacialHairStyle.MOUSTACHE_CLASSIC
        cleanShaven -> FacialHairStyle.NONE
        upperLip < 0.25f && chin < 0.25f && jawSides < 0.25f -> if (cheeks > 0.15f || chin > 0.12f) FacialHairStyle.STUBBLE_3DAY else FacialHairStyle.NONE
        chin > 0.55f && jawSides > 0.55f && cheeks > 0.45f -> FacialHairStyle.FULL_BEARD_MADRAS
        chin > 0.40f && jawSides > 0.40f -> FacialHairStyle.SHORT_BOXED_BEARD
        chin > 0.30f && upperLip > 0.25f -> FacialHairStyle.GOATEE_SOUL
        upperLip > 0.30f && chin < 0.30f -> FacialHairStyle.MOUSTACHE_CLASSIC
        else -> FacialHairStyle.STUBBLE_3DAY
    }
}

/** Keep a soft resting smile when the classifier is unavailable. */
internal fun photoRestingSmile(probability: Float?, contourSmile: Float): Float =
    probability?.takeIf { it.isFinite() && it in 0f..1f }?.let { 0.28f + 0.97f * it }
        ?: contourSmile.coerceIn(0.25f, 0.65f)
