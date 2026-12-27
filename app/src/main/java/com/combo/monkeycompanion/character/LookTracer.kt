package com.combo.monkeycompanion.character

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import com.combo.monkeycompanion.character.PersonParts.Companion.FACE_SKIN
import com.combo.monkeycompanion.character.PersonParts.Companion.HAIR
import com.combo.monkeycompanion.character.PersonParts.Companion.OTHERS
import kotlin.math.abs
import kotlin.math.roundToInt

internal object LookTracer {
    /** v10.96.2: why the last photo got curls and a bald top, for the test build's details line and the likeness test. */
    @Volatile var lastDebug: String = ""

    fun trace(
        bitmap: Bitmap,
        parts: PersonParts,
        outline: List<Pair<Float, Float>>,
        units: FaceUnits,
        noseWingLine: Float,
        lips: RectF,
        browTop: Float = -0.30f,
    ): LookShapes? {
        if (outline.size < 3) return null
        val scale = (512f / maxOf(bitmap.width, bitmap.height)).coerceAtMost(1f)
        val width = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val height = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        val work = Bitmap.createScaledBitmap(bitmap, width, height, true)
        val colours = IntArray(width * height)
        val chroma = IntArray(width * height)
        work.getPixels(colours, 0, width, 0, 0, width, height)
        for (i in colours.indices) {
            val c = colours[i]
            val r = Color.red(c)
            val g = Color.green(c)
            val b = Color.blue(c)
            colours[i] = (3 * r + 4 * g + b) / 8
            chroma[i] = maxOf(r, g, b) - minOf(r, g, b)
        }
        if (work !== bitmap) work.recycle()

        val left = outline.minOf { it.first }
        val right = outline.maxOf { it.first }
        val faceTop = outline.minOf { it.second }
        val faceBottom = outline.maxOf { it.second }
        val faceWidth = right - left
        val minArea = faceWidth * (faceBottom - faceTop) * scale * scale * 0.015f
        val tolerance = faceWidth * scale * 0.012f
        val inside = BooleanArray(colours.size)
        val face = BooleanArray(colours.size)
        val faceSkin = BooleanArray(colours.size)
        val mouthMask = BooleanArray(colours.size)
        val hair = BooleanArray(colours.size)
        val lower = BooleanArray(colours.size)
        val beard = BooleanArray(colours.size)
        val stubble = BooleanArray(colours.size)
        val faceU = FloatArray(colours.size)
        val faceV = FloatArray(colours.size)
        val eyeGap = units.eyeGap
        // Mask out lip colour and smile corners without erasing the soul patch right under the lower lip.
        val mouth = RectF(lips.left - 0.07f * eyeGap, lips.top - 0.025f * eyeGap,
            lips.right + 0.07f * eyeGap, lips.bottom + 0.03f * eyeGap)

        // v10.97.16: ML Kit's contour is a smooth oval that cuts off full cheeks, jowls and a round chin (MGR's photo
        // came out as a small egg). Below the eyes, face skin just outside the contour (up to a contour stretched 22%
        // downward, as in v10.97.9) may join the face, but only where it matches the cheeks in brightness and colour,
        // so a dark beard (too dark), a white or grey beard (too bright, too grey) never widens the jaw or points the chin.
        val eyeLineY = units.centerY
        val stretched = outline.map { (x, y) -> if (y <= eyeLineY) x to y else x to (eyeLineY + (y - eyeLineY) * 1.22f) }
        val stretchedBottom = stretched.maxOf { it.second }
        val jawExtra = BooleanArray(colours.size)
        for (y in 0 until height) {
            val py = (y + 0.5f) / scale
            for (x in 0 until width) {
                val px = (x + 0.5f) / scale
                val i = y * width + x
                val label = parts.at(px, py)
                hair[i] = label == HAIR
                faceSkin[i] = label == FACE_SKIN
                mouthMask[i] = mouth.contains(px, py)
                if (label == FACE_SKIN && py > eyeLineY && py <= stretchedBottom &&
                    !(px in left..right && py in faceTop..faceBottom && contains(outline, px, py)) && contains(stretched, px, py)) {
                    jawExtra[i] = true
                    continue
                }
                if (px !in left..right || py !in faceTop..faceBottom || !contains(outline, px, py)) continue
                inside[i] = true
                val (u, v) = units.project(px, py)
                // Inside the ML Kit face contour, OTHERS covers glasses frames/lenses and bindis — keep face skin unbroken.
                face[i] = label == FACE_SKIN || label == OTHERS || (v >= noseWingLine && label == HAIR)
                faceU[i] = u
                faceV[i] = v
                lower[i] = face[i] && v >= noseWingLine && !mouthMask[i]
            }
        }

        val cheeks = Array(2) { mutableListOf<Int>() }
        val cheekChromas = Array(2) { mutableListOf<Int>() }
        val cheekMask = BooleanArray(colours.size)
        for (i in face.indices) {
            if (!faceSkin[i] || !inside[i] || abs(faceU[i]) !in 0.28f..0.76f ||
                faceV[i] !in 0.20f..minOf(noseWingLine - 0.045f, 0.55f)) continue
            val side = if (faceU[i] < 0f) 0 else 1
            cheeks[side] += colours[i]
            cheekChromas[side] += chroma[i]
            cheekMask[i] = true
        }
        val reference = cheeks.map { samples ->
            samples.sort()
            if (samples.size >= 8) samples[samples.size / 2] else 0
        }
        val refChroma = cheekChromas.map { samples ->
            samples.sort()
            if (samples.size >= 8) samples[samples.size / 2] else 0
        }
        val avgCheek = reference.filter { it > 0 }.let { if (it.isEmpty()) 0 else it.sum() / it.size }
        val avgChroma = refChroma.filter { it > 0 }.let { if (it.isEmpty()) 0 else it.sum() / it.size }
        // v10.97.15: the v10.97.8 chin-tip extension is gone (a white beard passed its skin check and pointed the chin).
        // v10.97.19: the extra skin is measured, not added pixel by pixel (that left bumps and steps on the cheeks).
        // On each row below the eyes: how far cheek-coloured skin runs outward from the contour on the left and on
        // the right (a thin shaded line at the contour edge may be skipped), the smaller of the two so both cheeks
        // match. Those runs are smoothed along the jaw (median, then average), and each row of the face is widened by
        // its smoothed run; under the chin the same is done downward per column. The grown outline is smooth and
        // even, and follows the real jaw (v10.97.18 used one median for the whole face and it was always zero).
        var jawMax = 0f
        var chinMax = 0f
        if (avgCheek > 0) {
            val lo = avgCheek * 0.78f
            val hi = avgCheek * 1.30f
            val minChroma = avgChroma * 0.55f
            fun skin(i: Int) = jawExtra[i] && colours[i] >= lo && colours[i] <= hi && chroma[i] >= minChroma
            val maxRun = (0.25f * eyeGap * scale).toInt().coerceAtLeast(1)
            val skip = (0.04f * eyeGap * scale).toInt().coerceAtLeast(1)
            /** Unbroken skin from [start] stepping by [step] (pixel index), allowing [skip] misses before the first hit. */
            fun run(start: Int, step: Int, limit: Int): Int {
                var n = 0; var last = 0; var miss = 0
                var i = start
                while (n < minOf(maxRun, limit)) {
                    if (skin(i)) { last = n + 1; miss = 0 } else if (last == 0 && miss < skip) miss++ else break
                    n++; i += step
                }
                return last
            }
            fun smooth(raw: IntArray, w: Int): FloatArray {
                val med = IntArray(raw.size) { i ->
                    val win = (maxOf(0, i - w)..minOf(raw.size - 1, i + w)).map { raw[it] }.sorted()
                    win[win.size / 2]
                }
                return FloatArray(raw.size) { i ->
                    val r = maxOf(0, i - w)..minOf(raw.size - 1, i + w)
                    r.sumOf { med[it] }.toFloat() / (r.last - r.first + 1)
                }
            }
            val window = (0.10f * eyeGap * scale).toInt().coerceAtLeast(2)
            val y0 = (eyeLineY * scale).toInt().coerceIn(0, height - 1)
            val y1 = (faceBottom * scale).toInt().coerceIn(0, height - 1)
            if (y1 > y0) {
                val ls = IntArray(y1 - y0 + 1) { -1 }; val rs = IntArray(y1 - y0 + 1) { -1 }
                val runs = IntArray(y1 - y0 + 1)
                for (y in y0..y1) {
                    var l = -1; var r = -1
                    for (x in 0 until width) if (inside[y * width + x]) { if (l < 0) l = x; r = x }
                    if (l < 0) continue
                    ls[y - y0] = l; rs[y - y0] = r
                    runs[y - y0] = minOf(run(y * width + l - 1, -1, l), run(y * width + r + 1, 1, width - 1 - r))
                }
                val grow = smooth(runs, window)
                for (y in y0..y1) {
                    val g = grow[y - y0].toInt()
                    val l = ls[y - y0]; val r = rs[y - y0]
                    if (g <= 0 || l < 0) continue
                    for (x in (l - g).coerceAtLeast(0) until l) if (!hair[y * width + x]) face[y * width + x] = true
                    for (x in r + 1..(r + g).coerceAtMost(width - 1)) if (!hair[y * width + x]) face[y * width + x] = true
                    jawMax = maxOf(jawMax, g / scale)
                }
            }
            // under the chin: downward runs per column near the chin, smoothed across the columns
            val chinX = (outline.maxBy { it.second }.first * scale).toInt()
            val half = (0.30f * eyeGap * scale).toInt()
            val x0 = (chinX - half).coerceAtLeast(0); val x1 = (chinX + half).coerceAtMost(width - 1)
            if (x1 > x0) {
                val bottoms = IntArray(x1 - x0 + 1) { -1 }
                val runs = IntArray(x1 - x0 + 1)
                for (x in x0..x1) {
                    var b = -1
                    for (y in height - 1 downTo 0) if (inside[y * width + x]) { b = y; break }
                    if (b < 0) continue
                    bottoms[x - x0] = b
                    runs[x - x0] = run((b + 1) * width + x, width, height - 1 - b)
                }
                val grow = smooth(runs, window)
                for (x in x0..x1) {
                    val b = bottoms[x - x0]
                    // taper to nothing at the ends of the chin span so it joins the jaw without a step
                    val taper = 1f - abs((x - chinX).toFloat() / (half + 1))
                    val g = (grow[x - x0] * taper.coerceIn(0f, 1f)).toInt()
                    if (b < 0 || g <= 0) continue
                    for (y in b + 1..(b + g).coerceAtMost(height - 1)) if (!hair[y * width + x]) face[y * width + x] = true
                    chinMax = maxOf(chinMax, g / scale)
                }
            }
        }
        chinDebug = "jaw+ %.2f chin+ %.2f".format(jawMax / eyeGap, chinMax / eyeGap)
        val insideCount = inside.count { it }
        val faceCount = face.count { it }
        val headInsideCount = inside.indices.count { inside[it] && (face[it] || hair[it]) }
        // Heavy curly bangs can cover >30% of the forehead inside the face oval; only abort when
        // MediaPipe missed the face (background/clothes inside the oval), not when hair covers the forehead.
        if (faceCount < insideCount * 0.45f || headInsideCount < insideCount * 0.70f) return null
        extendRecedingForehead(face, faceSkin, hair, width, height, scale, units)
        val faceMask = majority(face, width, height)
        var extendedFaceTop = faceTop * scale
        for (i in faceMask.indices) {
            if (faceMask[i]) {
                extendedFaceTop = (i / width).toFloat()
                break
            }
        }
        val hairOnHead = connectedHair(
            hair, width, height,
            (left - 0.30f * eyeGap) * scale,
            (right + 0.30f * eyeGap) * scale,
            extendedFaceTop - 0.55f * eyeGap * scale,
            (units.centerY + 0.15f * eyeGap) * scale,
        )
        val outerHairSamples = ArrayList<Int>()
        var greyHairCount = 0
        var midGreyHairCount = 0
        for (i in hairOnHead.indices) {
            if (!hairOnHead[i] || inside[i]) continue
            val lum = colours[i]
            outerHairSamples += lum
            if (lum >= 88 && chroma[i] <= 26) greyHairCount++
            if (lum in 88..205 && chroma[i] <= 26) midGreyHairCount++
        }
        outerHairSamples.sort()
        val darkHair = avgCheek > 0 && outerHairSamples.size >= 24 &&
            outerHairSamples[outerHairSamples.size / 2] < avgCheek * 0.65f
        val greyScalpHair = outerHairSamples.size >= 24 && (
            greyHairCount > outerHairSamples.size * 0.45f || midGreyHairCount >= outerHairSamples.size * 0.25f
        )
        val insideHairCutoff = browTop + 0.01f
        val hairFront = BooleanArray(colours.size)
        val hairBack = BooleanArray(colours.size)
        for (i in hairOnHead.indices) {
            if (!hairOnHead[i]) continue
            // Inside the face, pixels below the eyebrow top are never hair,
            // and skin-bright forehead pixels never count as dark hair.
            if (inside[i] && (faceV[i] > insideHairCutoff || (darkHair && colours[i] >= avgCheek * 0.72f))) continue
            val behindHead = i / width > (units.centerY + 0.10f * eyeGap) * scale && !inside[i]
            if (behindHead) {
                val (u, _) = units.project((i % width + 0.5f) / scale, (i / width + 0.5f) / scale)
                if (abs(u) <= 1.62f) hairBack[i] = true
            } else {
                hairFront[i] = true
            }
        }

        var frontMask = majority(hairFront, width, height)
        extendForeheadToHair(frontMask, faceMask, width, height, units.centerX * scale,
            (units.centerY * scale).toInt(), (eyeGap * scale).roundToInt())
        // On bald/receding heads (crown centre bare, only side fringes present), mirror side hair
        // symmetrically across the face axis so bright lighting on one side never creates a lopsided tuft.
        var backRaw = majority(hairBack, width, height)
        run {
            var crownCenterHair = 0
            var leftSideHair = 0
            var rightSideHair = 0
            for (i in frontMask.indices) {
                if (!frontMask[i] && !backRaw[i]) continue
                val (u, v) = units.project((i % width + 0.5f) / scale, (i / width + 0.5f) / scale)
                if (frontMask[i] && abs(u) <= 0.35f && v < browTop) crownCenterHair++
                if (u < -0.55f) leftSideHair++
                else if (u > 0.55f) rightSideHair++
            }
            val sideTotal = leftSideHair + rightSideHair
            val lopsidedBaldSides = crownCenterHair < maxOf(12, (eyeGap * scale * 0.12f).roundToInt()) &&
                sideTotal >= 16 && minOf(leftSideHair, rightSideHair) < maxOf(leftSideHair, rightSideHair) * 0.45f
            if (lopsidedBaldSides) {
                fun mirrorSide(mask: BooleanArray): BooleanArray {
                    val mirrored = mask.copyOf()
                    for (i in mask.indices) {
                        if (!mask[i]) continue
                        val (u, v) = units.project((i % width + 0.5f) / scale, (i / width + 0.5f) / scale)
                        if (abs(u) < 0.45f) continue
                        val (mxPx, myPx) = units.pixel(-u, v)
                        val mx = (mxPx * scale).roundToInt()
                        val my = (myPx * scale).roundToInt()
                        if (mx in 0 until width && my in 0 until height) {
                            val mi = my * width + mx
                            if (!inside[mi] || v < browTop || abs(u) >= 0.82f) mirrored[mi] = true
                        }
                    }
                    return mirrored
                }
                frontMask = mirrorSide(frontMask)
                backRaw = mirrorSide(backRaw)
            }
        }
        // v10.96.2: thin hair on top lets the scalp show through. Inside the crown, count the hair pixels that look like
        // skin (close to the cheek brightness and as warm as it); when half or more do, the top is bald and only the
        // sides and back are drawn. Only for grey or dark hair, so blond hair is never read as scalp.
        var crownHair = 0
        var crownScalp = 0
        for (i in frontMask.indices) {
            if (!frontMask[i] || avgCheek <= 0) continue
            val (u, v) = units.project((i % width + 0.5f) / scale, (i / width + 0.5f) / scale)
            if (abs(u) > 0.45f || v >= browTop) continue
            crownHair++
            if (abs(colours[i] - avgCheek) <= avgCheek * 0.15f && chroma[i] >= avgChroma * 0.6f) crownScalp++
        }
        val scalpShare = if (crownHair > 0) crownScalp.toFloat() / crownHair else 0f
        val baldTop = (greyScalpHair || darkHair) && crownHair >= maxOf(24, (eyeGap * scale * 0.3f).roundToInt()) && scalpShare >= BALD_SCALP
        if (baldTop) {
            for (i in frontMask.indices) {
                if (!frontMask[i]) continue
                val (u, v) = units.project((i % width + 0.5f) / scale, (i / width + 0.5f) / scale)
                if (abs(u) <= 0.62f && v < browTop) frontMask[i] = false
            }
        }
        val faceOutline = paths(faceMask, width, height, minArea, tolerance, scale, units, 1)
            .firstOrNull() ?: return null
        val curly = hasCurls(hairOnHead, hairFront, colours, width, height, eyeGap * scale, faceWidth * scale) && !baldTop
        lastDebug = "$curlDebug · crown %.2f of %d${if (baldTop) " BALD" else ""}".format(scalpShare, crownHair) + " · $chinDebug · " +
            faceLineDebug(outline, units, faceSkin, faceMask, faceOutline, width, height, scale)
        if (!curly) frontMask = open(frontMask, width, height, (eyeGap * scale * 0.032f).roundToInt().coerceIn(1, 3))
        val leveledOutline = outline.map { (x, y) -> units.project(x, y) }
        val chinBottom = leveledOutline.maxOf { it.second }
        val chinCentre = leveledOutline.filter { it.second >= chinBottom - 0.12f }
            .map { it.first }.average().toFloat()
        val lowerHeight = chinBottom - noseWingLine
        val lowerArea = inside.indices.count { inside[it] && faceV[it] >= noseWingLine }
        val chinGuard = chinBottom - maxOf(0.025f, lowerHeight * 0.025f)
        val cheekJawLine = chinBottom - lowerHeight * 0.36f
        for (i in beard.indices) {
            lower[i] = lower[i] && faceV[i] < chinGuard
            val side = if (faceU[i] < 0f) 0 else 1
            if (!lower[i] || reference[side] <= 0) continue
            // Detect white/silver facial hair even on bald or dark-haired men and under warm lighting
            // (white beards under golden/stage light retain chroma 28–55 while warm skin beside them is 85–125).
            val greyScalpSilver = greyScalpHair && refChroma[side] >= 22 &&
                chroma[i] <= minOf(46, (refChroma[side] * 0.58f).roundToInt()) &&
                (colours[i] >= reference[side] * 1.04f ||
                    (colours[i] >= reference[side] * 0.82f && chroma[i] <= minOf(28, (refChroma[side] * 0.42f).roundToInt())))
            val brightWhiteBeard = !greyScalpHair && refChroma[side] >= 24 &&
                chroma[i] <= minOf(56, (refChroma[side] * 0.55f).roundToInt()) &&
                colours[i] >= reference[side] * 1.06f
            // Curved outer upper cheeks fall into natural lighting shade; require a stronger drop there than on the jaw/chin.
            val outerCheek = abs(faceU[i] - chinCentre) > 0.62f && faceV[i] < cheekJawLine
            val stubbleRatio = if (outerCheek) 0.70f else 0.81f
            beard[i] = colours[i] < reference[side] * 0.58f || greyScalpSilver || brightWhiteBeard
            stubble[i] = colours[i] < reference[side] * stubbleRatio || greyScalpSilver || brightWhiteBeard
        }
        val radius = (eyeGap * scale * 0.025f).roundToInt().coerceIn(1, 4)
        val smoothSkin = texture(cheekMask, colours, width, radius, avgCheek)
        // Bright silver/white facial hair has a larger luminance denominator in texture(), so scale the floor gently.
        val texScale = if (greyScalpHair) 0.55f else 1f
        // Strip smooth lighting-shade zones on the outer cheeks/jaw before classifying so side-lit shadows never become beard.
        for (side in 0..1) {
            val sideUpperStubble = BooleanArray(stubble.size) { i ->
                stubble[i] && !beard[i] && (if (faceU[i] < 0f) 0 else 1) == side &&
                    abs(faceU[i] - chinCentre) > 0.48f && faceV[i] < cheekJawLine
            }
            if (sideUpperStubble.count { it } >= 16) {
                val sideTex = maxOf(
                    texture(sideUpperStubble, colours, width, radius, avgCheek),
                    texture(sideUpperStubble, colours, width, 1, avgCheek),
                )
                if (sideTex < maxOf(0.025f * texScale, smoothSkin * 1.15f + 0.002f)) {
                    for (i in sideUpperStubble.indices) if (sideUpperStubble[i]) stubble[i] = false
                }
            }
            // Deep smooth side-lighting shadow on one cheek (not rough hair strands) must also be stripped.
            val sideOuterDark = BooleanArray(beard.size) { i ->
                beard[i] && (if (faceU[i] < 0f) 0 else 1) == side &&
                    abs(faceU[i] - chinCentre) > 0.46f && colours[i] < reference[side] * 0.58f
            }
            if (sideOuterDark.count { it } >= 24) {
                val darkTex = maxOf(
                    texture(sideOuterDark, colours, width, radius, 0),
                    texture(sideOuterDark, colours, width, 1, 0),
                )
                if (darkTex < maxOf(0.022f, smoothSkin * 1.10f + 0.002f)) {
                    for (i in sideOuterDark.indices) if (sideOuterDark[i]) {
                        beard[i] = false
                        stubble[i] = false
                    }
                }
            }
        }
        var leftHair = 0
        var rightHair = 0
        var aboveJaw = false
        var denseLeft = 0
        var denseRight = 0
        var denseAboveJaw = false
        var sideStubble = 0
        var sideDense = 0
        var sideLeftStubble = 0
        var sideRightStubble = 0
        val silverMask = BooleanArray(stubble.size)
        var silverLeft = 0
        var silverRight = 0
        var silverAboveJaw = false
        for (i in stubble.indices) {
            if (!stubble[i]) continue
            val isLeft = faceU[i] < chinCentre
            val isAbove = faceV[i] <= chinBottom - lowerHeight * 0.24f
            val isOuterCheek = abs(faceU[i] - chinCentre) > 0.48f
            if (isLeft) leftHair++ else rightHair++
            if (isAbove) aboveJaw = true
            if (isOuterCheek) {
                sideStubble++
                if (isLeft) sideLeftStubble++ else sideRightStubble++
                if (beard[i]) sideDense++
            }
            if (beard[i]) {
                if (isLeft) denseLeft++ else denseRight++
                if (isAbove) denseAboveJaw = true
            }
            val side = if (faceU[i] < 0f) 0 else 1
            if (reference[side] > 0) {
                val isSilver = if (greyScalpHair) {
                    refChroma[side] >= 22 &&
                        chroma[i] <= minOf(46, (refChroma[side] * 0.58f).roundToInt()) &&
                        (colours[i] >= reference[side] * 1.04f ||
                            (colours[i] >= reference[side] * 0.82f && chroma[i] <= minOf(28, (refChroma[side] * 0.42f).roundToInt())))
                } else {
                    refChroma[side] >= 24 &&
                        colours[i] >= reference[side] * 1.06f &&
                        chroma[i] <= minOf(56, (refChroma[side] * 0.55f).roundToInt())
                }
                if (isSilver) {
                    silverMask[i] = true
                    if (isLeft) silverLeft++ else silverRight++
                    if (isAbove) silverAboveJaw = true
                }
            }
        }
        val totalHair = leftHair + rightHair
        val bilateral = minOf(leftHair, rightHair) >= maxOf(lowerArea * 0.010f, totalHair * 0.10f)
        val stubbleTex = texture(stubble, colours, width, radius, avgCheek)
        val denseTotal = denseLeft + denseRight
        val denseBilateral = minOf(denseLeft, denseRight) >= maxOf(lowerArea * 0.008f, denseTotal * 0.10f)
        // Dense jet-black beards have crushed low luminance on bright faces; measure their own local dark-hair contrast
        // (smooth flat shadows still score ~0 and stay rejected, while real black hair strands pass cleanly).
        val denseTex = maxOf(
            texture(beard, colours, width, radius, 0),
            texture(beard, colours, width, 1, 0),
        )
        val denseFullBeard = lowerArea > 0 && denseTotal >= lowerArea * 0.045f && denseBilateral && denseAboveJaw &&
            denseTex >= maxOf(0.020f * texScale, smoothSkin * 1.05f + 0.002f)
        // Sunlit bright white/silver beards on warm skin can clip near white; bilateral bright neutral hair on warm skin
        // is unmistakably a beard even when weathered cheeks have higher local contrast.
        val silverTotal = silverLeft + silverRight
        val silverBilateral = minOf(silverLeft, silverRight) >= maxOf(lowerArea * 0.008f, silverTotal * 0.10f)
        val silverTex = maxOf(
            texture(silverMask, colours, width, radius, 0),
            texture(silverMask, colours, width, 1, 0),
        )
        val silverFullBeard = lowerArea > 0 && silverTotal >= lowerArea * 0.045f &&
            silverBilateral && silverAboveJaw && silverTex >= (if (greyScalpHair) 0.008f else 0.011f)
        // A true full beard must have facial hair on the outer cheeks/side-jaw (|faceU| > 0.48),
        // not just a prominent moustache + chin goatee whose centre area exceeds 4.5-6% of the lower face.
        val hasOuterCheekBeard = lowerArea > 0 && (
            sideDense >= lowerArea * 0.025f ||
                (sideStubble >= lowerArea * 0.042f && minOf(sideLeftStubble, sideRightStubble) >= lowerArea * 0.010f)
            )
        val fullBeard = hasOuterCheekBeard && (
            (lowerArea > 0 && totalHair >= lowerArea * 0.06f && bilateral && aboveJaw &&
                stubbleTex >= maxOf(0.024f * texScale, smoothSkin * 1.12f + 0.002f)) || denseFullBeard || silverFullBeard
            )
        // A small goatee can cover less than 6% of the face. Require stronger texture and keep
        // the fallback confined to the centre below the lip, above the under-chin shadow.
        val compact = BooleanArray(stubble.size) { i ->
            stubble[i] && abs(faceU[i] - chinCentre) <= 0.43f && (i / width + 0.5f) / scale > mouth.bottom &&
                faceV[i] < chinBottom - maxOf(0.05f, lowerHeight * 0.08f)
        }
        val compactDense = BooleanArray(stubble.size) { i -> compact[i] && beard[i] }
        val compactLeft = compact.indices.count { compact[it] && faceU[it] < chinCentre }
        val compactRight = compact.count { it } - compactLeft
        val compactTex = maxOf(
            texture(compact, colours, width, radius, avgCheek),
            texture(compact, colours, width, 1, avgCheek),
            texture(compactDense, colours, width, 1, 0),
        )
        val hasCompactChin = !fullBeard && compactLeft + compactRight >= maxOf(18f, lowerArea * 0.024f) &&
            minOf(compactLeft, compactRight) >= maxOf(5f, lowerArea * 0.005f) &&
            compactTex >= maxOf(0.030f * texScale, smoothSkin * 1.22f + 0.003f)
        // A moustache band (dark or grey) sits above the upper lip.
        val moustacheBand = BooleanArray(stubble.size) { i ->
            stubble[i] && abs(faceU[i] - chinCentre) <= 0.55f &&
                (i / width + 0.5f) / scale < lips.top + 0.03f * eyeGap &&
                faceV[i] >= noseWingLine
        }
        val moustacheDense = BooleanArray(stubble.size) { i -> moustacheBand[i] && beard[i] }
        val moustacheLeft = moustacheBand.indices.count { moustacheBand[it] && faceU[it] < chinCentre }
        val moustacheRight = moustacheBand.count { it } - moustacheLeft
        val moustacheTex = maxOf(
            texture(moustacheBand, colours, width, radius, avgCheek),
            texture(moustacheBand, colours, width, 1, avgCheek),
            texture(moustacheDense, colours, width, 1, 0),
        )
        val hasMoustacheBand = !fullBeard &&
            moustacheLeft + moustacheRight >= maxOf(15f, lowerArea * 0.018f) &&
            minOf(moustacheLeft, moustacheRight) >= maxOf(5f, lowerArea * 0.005f) &&
            moustacheTex >= maxOf(0.030f * texScale, smoothSkin * 1.18f + 0.003f)
        // French beard: moustache + compact centred chin goatee down to chinGuard (with mouth-corner connectors).
        val frenchChinMask = BooleanArray(stubble.size) { i ->
            stubble[i] && abs(faceU[i] - chinCentre) <= 0.46f && (i / width + 0.5f) / scale > mouth.bottom &&
                faceV[i] < chinGuard
        }
        val frenchChinDense = BooleanArray(stubble.size) { i -> frenchChinMask[i] && beard[i] }
        val frenchLeft = frenchChinMask.indices.count { frenchChinMask[it] && faceU[it] < chinCentre }
        val frenchRight = frenchChinMask.count { it } - frenchLeft
        val frenchDenseLeft = frenchChinDense.indices.count { frenchChinDense[it] && faceU[it] < chinCentre }
        val frenchDenseRight = frenchChinDense.count { it } - frenchDenseLeft
        val frenchTex = maxOf(
            texture(frenchChinMask, colours, width, radius, avgCheek),
            texture(frenchChinMask, colours, width, 1, avgCheek),
            texture(frenchChinDense, colours, width, 1, 0),
        )
        val frenchChin = hasMoustacheBand && (
            hasCompactChin || (
                frenchLeft + frenchRight >= maxOf(10f, lowerArea * 0.010f) &&
                    minOf(frenchLeft, frenchRight) >= maxOf(3f, lowerArea * 0.0025f) &&
                    (
                        frenchTex >= maxOf(0.022f * texScale, smoothSkin * 1.12f + 0.002f) ||
                            (frenchDenseLeft + frenchDenseRight >= maxOf(8f, lowerArea * 0.007f) &&
                                minOf(frenchDenseLeft, frenchDenseRight) >= 2 &&
                                frenchTex >= maxOf(0.015f * texScale, smoothSkin * 1.05f + 0.001f))
                        )
                )
            )
        val frenchBeard = !fullBeard && hasMoustacheBand && frenchChin
        val compactBeard = !fullBeard && hasCompactChin && !frenchBeard
        val moustacheOnly = !fullBeard && hasMoustacheBand && !frenchBeard
        if (frenchBeard) {
            val sideTop = lips.top - 0.04f * eyeGap
            val sideBottom = lips.bottom + 0.30f * eyeGap
            for (i in lower.indices) {
                val py = (i / width + 0.5f) / scale
                val cornerConnector = stubble[i] && abs(faceU[i] - chinCentre) in 0.18f..0.54f && py in sideTop..sideBottom
                val keep = frenchChinMask[i] || moustacheBand[i] || cornerConnector
                lower[i] = keep
                stubble[i] = keep
                beard[i] = beard[i] && keep
            }
        } else if (compactBeard) for (i in lower.indices) {
            lower[i] = compact[i]
            stubble[i] = compact[i]
            beard[i] = beard[i] && compact[i]
        } else if (moustacheOnly) for (i in lower.indices) {
            lower[i] = moustacheBand[i]
            stubble[i] = moustacheBand[i]
            beard[i] = beard[i] && moustacheBand[i]
        }
        val enoughBeard = fullBeard || frenchBeard || compactBeard || moustacheOnly

        // Extend long beards below ML Kit's bony chin oval when connected real beard hair hangs past the chin.
        if (fullBeard && avgCheek > 0) {
            extendLongBeard(
                beard, stubble, lower, faceU, faceV, parts, colours, chroma,
                width, height, scale, units, chinCentre, chinBottom, lowerHeight, avgCheek, avgChroma, smoothSkin,
            )
        }

        // Measure actual facial-hair density and under-lip soul patch before morphological closing blurs skin gaps.
        val hairRatios = ArrayList<Float>()
        var rawStubbleCount = 0
        var rawBeardCount = 0
        var soulTotal = 0
        var soulStubble = 0
        var soulDense = 0
        val soulTopPx = mouth.bottom
        val soulBottomPx = lips.bottom + 0.25f * eyeGap
        if (enoughBeard) {
            for (i in face.indices) {
                if (!lower[i]) continue
                val side = if (faceU[i] < 0f) 0 else 1
                if (stubble[i]) {
                    rawStubbleCount++
                    if (beard[i]) rawBeardCount++
                    if (reference[side] > 0) hairRatios += colours[i].toFloat() / reference[side]
                }
                val py = (i / width + 0.5f) / scale
                if (py in soulTopPx..soulBottomPx && abs(faceU[i] - chinCentre) <= 0.11f) {
                    soulTotal++
                    if (stubble[i]) soulStubble++
                    if (beard[i]) soulDense++
                }
            }
        }
        val hasSoulPatch = enoughBeard && soulTotal >= 4 &&
            soulStubble >= soulTotal * 0.28f &&
            (soulDense >= soulTotal * 0.12f || soulStubble >= soulTotal * 0.42f)

        if (enoughBeard) {
            val baseClose = (eyeGap * scale * 0.10f).roundToInt().coerceIn(3, 14)
            val closeRadius = if (frenchBeard) minOf(baseClose, maxOf(2, (eyeGap * scale * 0.055f).roundToInt())) else baseClose
            val smoothRadius = (eyeGap * scale * 0.035f).roundToInt().coerceIn(1, 4)
            val mouthTopY = (lips.top * scale).roundToInt()
            val mouthLeftX = ((lips.left - 0.25f * eyeGap) * scale).roundToInt()
            val mouthRightX = ((lips.right + 0.25f * eyeGap) * scale).roundToInt()
            val minBeardPixels = (minArea * 0.5f).roundToInt()
            for (mask in listOf(beard, stubble)) {
                if (mask.none { it }) continue
                val closed = close(mask, width, height, closeRadius)
                for (i in mask.indices) mask[i] = closed[i] && lower[i]
                fillNonMouthHoles(mask, mouthMask, lower, width, height)
                val smoothed = smoothMajority(mask, width, height, smoothRadius)
                for (i in mask.indices) mask[i] = smoothed[i] && lower[i]
                fillNonMouthHoles(mask, mouthMask, lower, width, height)
                keepUnifiedBeard(
                    mask, width, height,
                    keepMoustache = !compactBeard && !moustacheOnly,
                    mouthTopY = mouthTopY,
                    mouthLeftX = mouthLeftX,
                    mouthRightX = mouthRightX,
                    minPixels = if (frenchBeard) maxOf(6, (minArea * 0.16f).roundToInt()) else minBeardPixels,
                )
                // Balance left/right beard & stubble symmetry on angled/side-lit photos so neither cheeks nor goatees look lopsided.
                val shouldMirror = when {
                    fullBeard -> minOf(leftHair, rightHair) >= totalHair * 0.16f
                    frenchBeard || compactBeard -> minOf(leftHair, rightHair) >= totalHair * 0.12f
                    else -> false
                }
                if (shouldMirror) {
                    val mirrored = mask.copyOf()
                    for (i in mask.indices) {
                        if (!lower[i] || mirrored[i]) continue
                        val (mxPx, myPx) = units.pixel(2f * chinCentre - faceU[i], faceV[i])
                        val mx = (mxPx * scale).roundToInt()
                        val my = (myPx * scale).roundToInt()
                        if (mx in 0 until width && my in 0 until height) {
                            val mi = my * width + mx
                            if (lower[mi] && mask[mi]) mirrored[i] = true
                        }
                    }
                    val balanced = smoothMajority(mirrored, width, height, maxOf(1, smoothRadius - 1))
                    for (i in mask.indices) mask[i] = balanced[i] && lower[i]
                }
            }
        }
        val beardMinArea = if (frenchBeard) minArea * 0.16f else minArea * 0.5f
        val beardPaths = if (enoughBeard) paths(beard, width, height, beardMinArea, tolerance * 1.20f, scale, units, 3,
            passes = 3, keepHoles = true) else emptyList()
        val stubblePaths = if (enoughBeard) paths(stubble, width, height, beardMinArea, tolerance * 1.25f, scale, units, 2,
            passes = 3, maxPoints = 24, keepHoles = true) else emptyList()
        val silverBeard = enoughBeard && (beardPaths.isNotEmpty() || stubblePaths.isNotEmpty()) &&
            (silverFullBeard || (totalHair > 0 && silverTotal >= totalHair * 0.55f))
        val beardDensity = when {
            !enoughBeard || (beardPaths.isEmpty() && stubblePaths.isEmpty()) -> 3
            beardPaths.isEmpty() -> 1
            greyScalpHair || silverBeard -> if (rawBeardCount < rawStubbleCount * 0.55f) 2 else 3
            else -> {
                hairRatios.sort()
                val medianRatio = if (hairRatios.isNotEmpty()) hairRatios[hairRatios.size / 2] else 0.50f
                val denseFrac = if (rawStubbleCount > 0) rawBeardCount.toFloat() / rawStubbleCount else 0f
                if (medianRatio >= 0.42f || denseFrac < 0.62f) 2 else 3
            }
        }
        val hairTolerance = if (curly) tolerance * 0.55f else tolerance
        val backMask = open(backRaw, width, height, (eyeGap * scale * 0.028f).roundToInt().coerceIn(1, 3))
        return LookShapes(
            version = 4,
            hair = paths(frontMask, width, height, minArea * 0.45f, hairTolerance, scale, units, 3, passes = if (curly) 2 else 3),
            hairBack = paths(backMask, width, height, minArea, tolerance, scale, units, 3, passes = 3),
            beard = beardPaths,
            stubble = stubblePaths,
            faceOutline = faceOutline,
            beardTraced = true,
            curlyHair = curly,
            beardDensity = beardDensity,
            soulPatch = hasSoulPatch,
            silverBeard = silverBeard,
        )
    }

    /** Extend a confirmed full beard below ML Kit's bony chin contour only on real hanging beard hair (never neck shadow). */
    private fun extendLongBeard(
        beard: BooleanArray, stubble: BooleanArray, lower: BooleanArray,
        faceU: FloatArray, faceV: FloatArray, parts: PersonParts, colours: IntArray, chroma: IntArray,
        width: Int, height: Int, scale: Float, units: FaceUnits,
        chinCentre: Float, chinBottom: Float, lowerHeight: Float, avgCheek: Int, avgChroma: Int, smoothSkin: Float,
    ) {
        val queue = IntArray(beard.size)
        val visited = BooleanArray(beard.size)
        var tail = 0
        val seedTop = chinBottom - lowerHeight * 0.25f
        for (i in beard.indices) {
            if (beard[i] && faceV[i] >= seedTop) {
                visited[i] = true
                queue[tail++] = i
            }
        }
        if (tail < 10) return
        val maxV = chinBottom + 0.65f
        val darkCutoff = (avgCheek * 0.48f).roundToInt()
        val hairCutoff = (avgCheek * 0.58f).roundToInt()
        val maxHairChroma = if (avgChroma >= 20) minOf(30, (avgChroma * 0.72f).roundToInt()) else 255
        val added = ArrayList<Int>()
        var hairLabeledBelow = 0
        var head = 0
        while (head < tail) {
            val i = queue[head++]
            val x = i % width
            val y = i / width
            fun visit(n: Int) {
                if (visited[n]) return
                visited[n] = true
                val px = (n % width + 0.5f) / scale
                val py = (n / width + 0.5f) / scale
                val (u, v) = units.project(px, py)
                if (v < seedTop || v > maxV) return
                // Taper naturally below the chin so a hanging beard keeps its real V/rounded silhouette and never grabs the neck.
                val drop = (v - chinBottom).coerceAtLeast(0f)
                val maxU = (0.76f - drop * 0.72f).coerceAtLeast(0.24f)
                if (abs(u - chinCentre) > maxU) return
                val label = parts.at(px, py)
                // Never flood-fill into BACKGROUND, CLOTHES, or BODY_SKIN (shadowed neck under the chin!).
                if (label == PersonParts.BACKGROUND || label == PersonParts.CLOTHES || label == PersonParts.BODY_SKIN) return
                val isRealBeard = when (label) {
                    HAIR -> colours[n] < hairCutoff || colours[n] >= avgCheek * 1.08f
                    else -> colours[n] < darkCutoff && chroma[n] <= maxHairChroma
                }
                if (!isRealBeard) return
                if (!lower[n]) {
                    faceU[n] = u
                    faceV[n] = v
                    added += n
                    if (v > chinBottom + 0.04f && label == HAIR) hairLabeledBelow++
                }
                queue[tail++] = n
            }
            if (x > 0) visit(i - 1)
            if (x < width - 1) visit(i + 1)
            if (y > 0) visit(i - width)
            if (y < height - 1) visit(i + width)
        }
        val belowChinPixels = added.filter { faceV[it] > chinBottom + 0.04f }
        if (belowChinPixels.size < 16) return
        // Unless MediaPipe explicitly segmented the hanging beard as HAIR, confirm coarse hair texture (not smooth chin shadow).
        if (hairLabeledBelow < belowChinPixels.size * 0.35f) {
            val belowMask = BooleanArray(beard.size)
            for (n in belowChinPixels) belowMask[n] = true
            val belowTex = texture(belowMask, colours, width, 1, avgCheek)
            if (belowTex < maxOf(0.022f, smoothSkin * 1.15f + 0.002f)) return
        }
        for (n in added) {
            lower[n] = true
            beard[n] = true
            stubble[n] = true
        }
    }

    /** Include connected forehead/scalp FACE_SKIN above the ML Kit contour for receding or bald heads. */
    private fun extendRecedingForehead(
        face: BooleanArray, faceSkin: BooleanArray, hair: BooleanArray, width: Int, height: Int, scale: Float, units: FaceUnits,
    ) {
        val queue = IntArray(face.size)
        var tail = 0
        for (i in face.indices) {
            if (face[i]) queue[tail++] = i
        }
        var head = 0
        while (head < tail) {
            val i = queue[head++]
            val x = i % width
            val y = i / width
            fun visit(n: Int) {
                if (face[n] || !faceSkin[n] || hair[n]) return
                val (u, v) = units.project((n % width + 0.5f) / scale, (n / width + 0.5f) / scale)
                if (abs(u) <= 1.22f && v in -1.58f..-0.45f) {
                    face[n] = true
                    queue[tail++] = n
                }
            }
            if (x > 0) visit(i - 1)
            if (x < width - 1) visit(i + 1)
            if (y > 0) visit(i - width)
            if (y < height - 1) visit(i + width)
        }
    }

    /** Local second differences remove gradual lighting changes. Sample only inside each region. */
    /** v10.63: morphological opening (erode then dilate) removes thin hair spikes, keeps the hair mass. */
    private fun open(mask: BooleanArray, width: Int, height: Int, r: Int): BooleanArray {
        fun pass(src: BooleanArray, erode: Boolean, radius: Int): BooleanArray {
            val h = BooleanArray(src.size)
            for (y in 0 until height) for (x in 0 until width) {
                var v = erode
                for (k in -radius..radius) {
                    val xx = x + k
                    val s = xx in 0 until width && src[y * width + xx]
                    if (erode && !s) { v = false; break }
                    if (!erode && s) { v = true; break }
                }
                h[y * width + x] = v
            }
            val out = BooleanArray(src.size)
            for (y in 0 until height) for (x in 0 until width) {
                var v = erode
                for (k in -radius..radius) {
                    val yy = y + k
                    val s = yy in 0 until height && h[yy * width + x]
                    if (erode && !s) { v = false; break }
                    if (!erode && s) { v = true; break }
                }
                out[y * width + x] = v
            }
            return out
        }
        val original = mask.count { it }
        val opened = pass(pass(mask, true, r), false, r)
        if (opened.count { it } >= original * 0.65f) return opened
        if (r > 1) {
            val gentle = pass(pass(mask, true, 1), false, 1)
            if (gentle.count { it } >= original * 0.65f) return gentle
        }
        // never erase thin/receding hair: keep the original then
        return mask
    }

    private fun texture(mask: BooleanArray, luminance: IntArray, width: Int, radius: Int, normRef: Int = 0): Float {
        val dy = radius * width
        var sum = 0f
        var count = 0
        for (i in dy until mask.size - dy) {
            if (!mask[i] || i % width !in radius until width - radius ||
                !mask[i - radius] || !mask[i + radius] || !mask[i - dy] || !mask[i + dy]) continue
            val centre = luminance[i]
            val detail = abs(luminance[i - radius] + luminance[i + radius] - 2 * centre) +
                abs(luminance[i - dy] + luminance[i + dy] - 2 * centre)
            val denom = if (normRef > 0) maxOf(centre, normRef) + 35f else centre + 35f
            sum += (detail / (4f * denom)).coerceAtMost(0.4f)
            count++
        }
        return if (count >= 12) sum / count else 0f
    }

    private fun hasCurls(
        hairOnHead: BooleanArray, hairFront: BooleanArray, luminance: IntArray, width: Int, height: Int,
        eyeGap: Float, faceWidthPx: Float,
    ): Boolean {
        val top = IntArray(width) { Int.MAX_VALUE }
        val bottom = IntArray(width) { Int.MIN_VALUE }
        for (i in hairFront.indices) {
            if (!hairFront[i]) continue
            val x = i % width
            val y = i / width
            top[x] = minOf(top[x], y)
            bottom[x] = maxOf(bottom[x], y)
        }
        val leftEdge = IntArray(height) { Int.MAX_VALUE }
        val rightEdge = IntArray(height) { Int.MIN_VALUE }
        var minHairX = width
        var maxHairX = -1
        var minHairY = height
        var maxHairY = -1
        for (i in hairOnHead.indices) {
            if (!hairOnHead[i]) continue
            val x = i % width
            val y = i / width
            leftEdge[y] = minOf(leftEdge[y], x)
            rightEdge[y] = maxOf(rightEdge[y], x)
            minHairX = minOf(minHairX, x)
            maxHairX = maxOf(maxHairX, x)
            minHairY = minOf(minHairY, y)
            maxHairY = maxOf(maxHairY, y)
        }
        /**
         * Count bumps AND sign-alternating ripples (peak -> valley -> peak).
         * Smooth curved head domes always bend in one direction (0 sign flips), whereas true curly outlines
         * oscillate in and out repeatedly.
         */
        fun edgeOscillation(edge: IntArray, empty: Int, step: Int, minDev: Float, maxDev: Float): Triple<Int, Int, Int> {
            var bumps = 0
            var valid = 0
            var flips = 0
            var lastSign = 0
            for (pos in step until edge.size - step step step) {
                val l = edge[pos - step]
                val m = edge[pos]
                val r = edge[pos + step]
                if (l == empty || m == empty || r == empty) {
                    lastSign = 0
                    continue
                }
                valid++
                val signed = m - (l + r) / 2f
                val deviation = abs(signed)
                if (deviation in minDev..maxDev) {
                    bumps++
                    val sign = if (signed > 0f) 1 else -1
                    if (lastSign != 0 && sign != lastSign) flips++
                    lastSign = sign
                }
            }
            return Triple(bumps, valid, flips)
        }
        val fineStep = (eyeGap * 0.065f).roundToInt().coerceAtLeast(2)
        val lobeStep = (eyeGap * 0.11f).roundToInt().coerceAtLeast(3)
        val fineMin = maxOf(1.5f, eyeGap * 0.027f)
        val lobeMin = maxOf(1.8f, eyeGap * 0.036f)
        val maxDev = eyeGap * 0.24f

        val (topB1, topV1, topF1) = edgeOscillation(top, Int.MAX_VALUE, fineStep, fineMin, maxDev)
        val (topB2, topV2, topF2) = edgeOscillation(top, Int.MAX_VALUE, lobeStep, lobeMin, maxDev)
        val (botB, botV, botF) = edgeOscillation(bottom, Int.MIN_VALUE, fineStep, fineMin, maxDev)
        val (leftB1, leftV1, leftF1) = edgeOscillation(leftEdge, Int.MAX_VALUE, fineStep, fineMin, maxDev)
        val (rightB1, rightV1, rightF1) = edgeOscillation(rightEdge, Int.MIN_VALUE, fineStep, fineMin, maxDev)
        val (leftB2, leftV2, leftF2) = edgeOscillation(leftEdge, Int.MAX_VALUE, lobeStep, lobeMin, maxDev)
        val (rightB2, rightV2, rightF2) = edgeOscillation(rightEdge, Int.MIN_VALUE, lobeStep, lobeMin, maxDev)

        val radius = (eyeGap * 0.035f).roundToInt().coerceIn(1, 4)
        val detail = texture(hairOnHead, luminance, width, radius)
        // Coil-scale contrast (even radius >= 4 cancels 1px sensor noise/checkerboards while catching real hair coils).
        val coilRadius = ((eyeGap * 0.09f).roundToInt().coerceIn(4, 12) / 2) * 2
        val coilDetail = texture(hairOnHead, luminance, width, coilRadius)

        val topCurlyFine = topV1 >= 8 && topB1 >= 5 && topF1 >= 4 && topB1 >= topV1 * 0.36f &&
            (topV1 + botV) >= 12 && (topB1 + botB) >= 6 && (topB1 + botB) >= (topV1 + botV) * 0.34f &&
            detail >= 0.048f
        val topCurlyLobes = topV2 >= 6 && topB2 >= 3 && topF2 >= 3 && topB2 >= topV2 * 0.36f &&
            detail >= 0.060f && coilDetail >= 0.078f
        // Require oscillating curls on BOTH sides (prevents a single noisy temple/ear edge on straight hair from triggering).
        val sideCurly = (leftV1 + rightV1) >= 12 && leftF1 >= 3 && rightF1 >= 3 &&
            (leftB1 + rightB1) >= (leftV1 + rightV1) * 0.38f && detail >= 0.056f
        // Full fluffy curly hair that fills the portrait crop can have its outer contour clipped by the frame,
        // but still shows genuinely wide/tall hair mass AND strong coil-scale highlight/shadow texture.
        val hairSpanW = (maxHairX - minHairX).coerceAtLeast(0).toFloat()
        val hairSpanH = (maxHairY - minHairY).coerceAtLeast(0).toFloat()
        val voluminousCoils = hairSpanW >= faceWidthPx * 1.28f && hairSpanH >= eyeGap * 1.45f &&
            detail >= 0.065f && coilDetail >= 0.092f
        // Straight bangs can have sparse jagged tips on the bottom edge; require oscillating ripples on the crown/sides,
        // voluminous coil texture, or dense scalloped curls all along the forehead edge when the crown is cropped flat.
        val fullScallopForehead = botV >= 12 && botF >= 6 && botB >= botV * 0.65f && detail >= 0.046f
        curlDebug = "curl " + listOfNotNull("top".takeIf { topCurlyFine }, "lobes".takeIf { topCurlyLobes }, "sides".takeIf { sideCurly },
            "volume".takeIf { voluminousCoils }, "fringe".takeIf { fullScallopForehead }).joinToString("+").ifEmpty { "-" } +
            " tex %.3f/%.3f".format(detail, coilDetail)
        // v10.96.2: on the 82 test faces, big hair alone ("volume") or crown lobes alone marked 14 straight-haired
        // people curly; their texture read 0.07 to 0.14, real curls 0.19 and up. Alone, each now needs strong texture.
        val lobesAlone = topCurlyLobes && detail >= 0.15f
        val volumeAlone = voluminousCoils && detail >= 0.18f
        return (topCurlyFine || sideCurly || fullScallopForehead || lobesAlone || volumeAlone) && detail >= 0.036f
    }

    private var curlDebug = ""
    private var chinDebug = ""
    /** v10.97.12: a pixel below the face contour joins the chin only when at least this bright against the cheeks. */
    private const val BALD_SCALP = 0.5f

    /** Extend skin under the measured bangs when the landmark forehead starts too low. */
    private fun extendForeheadToHair(
        hair: BooleanArray, face: BooleanArray, width: Int, height: Int, centreX: Float, eyeY: Int, eyeGap: Int,
    ) {
        val first = (centreX - eyeGap).toInt().coerceIn(0, width - 1)
        val last = (centreX + eyeGap).toInt().coerceIn(0, width - 1)
        val maxGap = maxOf(4, (eyeGap * 0.35f).roundToInt())
        for (x in first..last) {
            var lastHair = -1
            for (y in 0..eyeY.coerceIn(0, height - 1)) {
                val i = y * width + x
                if (hair[i]) lastHair = y
                if (!face[i]) continue
                if (lastHair >= 0 && y - lastHair <= maxGap) {
                    for (bridgeY in maxOf(0, lastHair - 3)..y) face[bridgeY * width + x] = true
                }
                break
            }
        }
    }

    /**
     * Analysis only (v10.97.10): where each source puts the face line, in eye gaps below the eye line, so the photo's
     * own face, ML Kit's contour and the traced outline can be compared: chin depth, and widths at the cheeks
     * (0.4), the mouth (1.0) and the jaw (1.4). "skin" is the segmenter's face skin, connected below the eyes.
     */
    private fun faceLineDebug(
        outline: List<Pair<Float, Float>>, units: FaceUnits, faceSkin: BooleanArray, faceMask: BooleanArray,
        traced: ShapePath, width: Int, height: Int, scale: Float,
    ): String = runCatching {
        val ml = outline.map { (x, y) -> units.project(x, y) }
        val tr = (traced.points.indices step 2).map { traced.points[it] to traced.points[it + 1] }
        fun polyWidth(poly: List<Pair<Float, Float>>, v: Float): Float {
            val xs = ArrayList<Float>()
            for (i in poly.indices) {
                val (ax, ay) = poly[i]; val (bx, by) = poly[(i + 1) % poly.size]
                if ((ay <= v) != (by <= v)) xs += ax + (bx - ax) * (v - ay) / (by - ay)
            }
            return if (xs.size >= 2) xs.max() - xs.min() else 0f
        }
        // the skin: per row, the widest run of face skin that touches the centre column, below the eyes
        val cx = units.centerX * scale
        val rows = HashMap<Int, Float>()
        var skinBottom = 0f
        for (y in 0 until height) {
            val (_, v) = units.project(cx / scale, (y + 0.5f) / scale)
            if (v < 0f || v > 2.6f) continue
            val c = cx.toInt().coerceIn(0, width - 1)
            if (!faceSkin[y * width + c]) continue
            var l = c; var r = c
            while (l > 0 && faceSkin[y * width + l - 1]) l--
            while (r < width - 1 && faceSkin[y * width + r + 1]) r++
            rows[(v * 10).roundToInt()] = (r - l + 1) / scale / units.eyeGap
            skinBottom = v
        }
        val maskBottom = (0 until height).lastOrNull { y -> (0 until width).any { faceMask[y * width + it] } }
            ?.let { units.project(cx / scale, (it + 0.5f) / scale).second } ?: 0f
        fun skinW(v: Float) = rows[(v * 10).roundToInt()] ?: 0f
        "line chin ml %.2f skin %.2f mask %.2f trace %.2f · w0.4 ml %.2f skin %.2f tr %.2f · w1.0 ml %.2f skin %.2f tr %.2f · w1.4 ml %.2f skin %.2f tr %.2f".format(
            ml.maxOf { it.second }, skinBottom, maskBottom, tr.maxOf { it.second },
            polyWidth(ml, 0.4f), skinW(0.4f), polyWidth(tr, 0.4f),
            polyWidth(ml, 1.0f), skinW(1.0f), polyWidth(tr, 1.0f),
            polyWidth(ml, 1.4f), skinW(1.4f), polyWidth(tr, 1.4f))
    }.getOrDefault("line -")

    private fun paths(
        mask: BooleanArray, width: Int, height: Int, area: Float, tolerance: Float,
        scale: Float, units: FaceUnits, count: Int, passes: Int = 2, maxPoints: Int = 48, keepHoles: Boolean = false,
    ): List<ShapePath> = LookContours.trace(mask, width, height, area, tolerance, count, passes, maxPoints, keepHoles)
        .mapNotNull { loop ->
            val points = loop.flatMap { (x, y) ->
                val (u, v) = units.project(x / scale, y / scale)
                listOf(u, v)
            }
            if (points.all { it in -8f..8f }) ShapePath(points) else null
        }

    private fun contains(path: List<Pair<Float, Float>>, x: Float, y: Float): Boolean {
        var inside = false
        var previous = path.last()
        for (point in path) {
            val (ax, ay) = previous
            val (bx, by) = point
            if ((ay > y) != (by > y) && x < ax + (bx - ax) * (y - ay) / (by - ay)) inside = !inside
            previous = point
        }
        return inside
    }

    private fun connectedHair(
        mask: BooleanArray, width: Int, height: Int, left: Float, right: Float, top: Float, bottom: Float,
    ): BooleanArray {
        val kept = BooleanArray(mask.size)
        val queue = IntArray(mask.size)
        var tail = 0
        fun add(i: Int) {
            if (mask[i] && !kept[i]) {
                kept[i] = true
                queue[tail++] = i
            }
        }
        val start = top.roundToInt().coerceIn(0, height - 1)
        val end = bottom.roundToInt().coerceIn(start, height - 1)
        val x0 = left.roundToInt().coerceIn(0, width - 1)
        val x1 = right.roundToInt().coerceIn(x0, width - 1)
        for (y in start..end) {
            for (x in x0..x1) {
                add(y * width + x)
            }
        }
        var head = 0
        while (head < tail) {
            val i = queue[head++]
            if (i % width > 0) add(i - 1)
            if (i % width < width - 1) add(i + 1)
            if (i >= width) add(i - width)
            if (i < mask.size - width) add(i + width)
        }
        return kept
    }

    /** Fill interior blotch holes inside the beard while leaving the mouth cutout open. */
    private fun fillNonMouthHoles(
        mask: BooleanArray, mouthMask: BooleanArray, lower: BooleanArray, width: Int, height: Int,
    ) {
        val outside = BooleanArray(mask.size)
        val queue = IntArray(mask.size)
        var tail = 0
        fun add(i: Int) {
            if (!mask[i] && !outside[i]) {
                outside[i] = true
                queue[tail++] = i
            }
        }
        for (x in 0 until width) {
            add(x)
            add((height - 1) * width + x)
        }
        for (y in 0 until height) {
            add(y * width)
            add(y * width + width - 1)
        }
        for (i in mouthMask.indices) {
            if (mouthMask[i]) add(i)
        }
        var head = 0
        while (head < tail) {
            val i = queue[head++]
            val x = i % width
            if (x > 0) add(i - 1)
            if (x < width - 1) add(i + 1)
            if (i >= width) add(i - width)
            if (i < mask.size - width) add(i + width)
        }
        for (i in mask.indices) {
            if (!outside[i] && lower[i]) mask[i] = true
        }
    }

    /** Keep one unified beard shape (plus a separate centred moustache/chin counterpart if detached by the mouth). */
    private fun keepUnifiedBeard(
        mask: BooleanArray, width: Int, height: Int,
        keepMoustache: Boolean, mouthTopY: Int, mouthLeftX: Int, mouthRightX: Int, minPixels: Int,
    ) {
        val labels = IntArray(mask.size)
        val queue = IntArray(mask.size)
        val sizes = ArrayList<Int>()
        val sumX = ArrayList<Long>()
        val sumY = ArrayList<Long>()
        var nextLabel = 0
        for (start in mask.indices) {
            if (!mask[start] || labels[start] != 0) continue
            nextLabel++
            var head = 0
            var tail = 0
            labels[start] = nextLabel
            queue[tail++] = start
            var count = 0
            var sx = 0L
            var sy = 0L
            while (head < tail) {
                val i = queue[head++]
                val x = i % width
                val y = i / width
                count++
                sx += x
                sy += y
                fun visit(n: Int) {
                    if (mask[n] && labels[n] == 0) {
                        labels[n] = nextLabel
                        queue[tail++] = n
                    }
                }
                if (x > 0) visit(i - 1)
                if (x < width - 1) visit(i + 1)
                if (i >= width) visit(i - width)
                if (i < mask.size - width) visit(i + width)
            }
            sizes += count
            sumX += sx
            sumY += sy
        }
        if (nextLabel <= 1) return
        val mainIndex = sizes.indices.maxBy { sizes[it] }
        val mainAboveMouth = (sumY[mainIndex] / sizes[mainIndex]).toInt() <= mouthTopY
        val partnerIndex = if (keepMoustache) {
            sizes.indices.filter { idx ->
                if (idx == mainIndex || sizes[idx] < minPixels) return@filter false
                val cx = (sumX[idx] / sizes[idx]).toInt()
                val cy = (sumY[idx] / sizes[idx]).toInt()
                val oppositeSideOfMouth = if (mainAboveMouth) cy > mouthTopY else cy <= mouthTopY
                oppositeSideOfMouth && cx in mouthLeftX..mouthRightX
            }.maxByOrNull { sizes[it] }
        } else null
        val mainLabel = mainIndex + 1
        val partnerLabel = partnerIndex?.plus(1) ?: -1
        for (i in mask.indices) {
            if (mask[i] && labels[i] != mainLabel && labels[i] != partnerLabel) mask[i] = false
        }
    }

    /**
     * 1-tap photo tweak: symmetrically balance the left and right sides of the user's own traced beard
     * and stubble around the mouth/chin centre without replacing it with a generic preset or causing
     * overlapping semi-transparent shapes.
     */
    fun evenBeard(look: LookShapes): LookShapes {
        if (look.beard.isEmpty() && look.stubble.isEmpty()) return look
        val lipPts = look.upperLip?.points ?: look.lowerLip?.points
        val cx = when {
            lipPts != null && lipPts.size >= 4 -> {
                val xs = (lipPts.indices step 2).map { lipPts[it] }
                (xs.min() + xs.max()) * 0.5f
            }
            look.faceOutline != null && look.faceOutline.points.size >= 6 -> {
                val pts = look.faceOutline.points
                val maxV = (1 until pts.size step 2).maxOf { pts[it] }
                val chinXs = (pts.indices step 2).filter { pts[it + 1] >= maxV - 0.14f }.map { pts[it] }
                if (chinXs.isNotEmpty()) chinXs.average().toFloat() else 0f
            }
            else -> 0f
        }
        val allPaths = look.beard + look.stubble
        val allXs = allPaths.flatMap { p -> (p.points.indices step 2).map { p.points[it] } }
        val allYs = allPaths.flatMap { p -> (1 until p.points.size step 2).map { p.points[it] } }
        if (allXs.isEmpty() || allYs.isEmpty()) return look
        val halfSpanU = maxOf(
            allXs.maxOf { abs(it - cx) } + 0.18f,
            0.95f,
        )
        val minU = cx - halfSpanU
        val maxU = cx + halfSpanU
        val minV = minOf(allYs.min() - 0.14f, 0.35f)
        val maxV = maxOf(allYs.max() + 0.14f, 1.85f)
        val gridW = 96
        val gridH = 96
        val du = (maxU - minU) / gridW
        val dv = (maxV - minV) / gridH

        fun containsShape(shapes: List<ShapePath>, u: Float, v: Float): Boolean {
            var inside = false
            for (shape in shapes) {
                val pts = shape.points
                if (pts.size < 6) continue
                var last = pts.size - 2
                for (i in pts.indices step 2) {
                    val ay = pts[last + 1]
                    val by = pts[i + 1]
                    if ((ay > v) != (by > v) && u < pts[last] + (pts[i] - pts[last]) * (v - ay) / (by - ay)) {
                        inside = !inside
                    }
                    last = i
                }
            }
            return inside
        }

        val lips = listOfNotNull(look.upperLip, look.lowerLip)
        val mouthCutout = BooleanArray(gridW * gridH) { idx ->
            if (lips.isEmpty()) false else {
                val u = minU + (idx % gridW + 0.5f) * du
                val v = minV + (idx / gridW + 0.5f) * dv
                containsShape(lips, u, v)
            }
        }

        fun mirrorShapes(shapes: List<ShapePath>, maxCount: Int, maxPoints: Int): List<ShapePath> {
            if (shapes.isEmpty()) return emptyList()
            val raw = BooleanArray(gridW * gridH) { idx ->
                val u = minU + (idx % gridW + 0.5f) * du
                val v = minV + (idx / gridW + 0.5f) * dv
                containsShape(shapes, u, v)
            }
            val mirrored = BooleanArray(gridW * gridH)
            for (gy in 0 until gridH) {
                val row = gy * gridW
                for (gx in 0 until gridW) {
                    val idx = row + gx
                    if (mouthCutout[idx]) continue
                    val mx = (gridW - 1 - gx).coerceIn(0, gridW - 1)
                    mirrored[idx] = raw[idx] || raw[row + mx]
                }
            }
            val smoothed = majority(mirrored, gridW, gridH)
            for (i in smoothed.indices) if (mouthCutout[i]) smoothed[i] = false
            return LookContours.trace(
                smoothed, gridW, gridH,
                minArea = 6f, tolerance = 0.85f, limit = maxCount, passes = 3, maxPoints = maxPoints, keepHoles = true,
            ).mapNotNull { loop ->
                val pts = loop.flatMap { (gx, gy) ->
                    listOf(minU + gx * du, minV + gy * dv)
                }
                if (pts.all { it in -8f..8f }) ShapePath(pts) else null
            }
        }

        val balancedBeard = mirrorShapes(look.beard, maxCount = 3, maxPoints = 48)
        val balancedStubble = mirrorShapes(look.stubble, maxCount = 2, maxPoints = 24)
        return look.copy(
            beard = if (balancedBeard.isNotEmpty()) balancedBeard else look.beard,
            stubble = if (balancedStubble.isNotEmpty()) balancedStubble else look.stubble,
            beardTraced = true,
        )
    }

    private fun majority(mask: BooleanArray, width: Int, height: Int): BooleanArray =
        neighbourhood(mask, width, height, radius = 1, threshold = 5)

    private fun smoothMajority(mask: BooleanArray, width: Int, height: Int, radius: Int): BooleanArray {
        if (radius <= 1) return majority(mask, width, height)
        val stride = width + 1
        val sums = integral(mask, width, height)
        val out = BooleanArray(mask.size) { i ->
            val x = i % width
            val y = i / width
            val left = (x - radius).coerceAtLeast(0)
            val right = (x + radius + 1).coerceAtMost(width)
            val top = (y - radius).coerceAtLeast(0)
            val bottom = (y + radius + 1).coerceAtMost(height)
            val area = (right - left) * (bottom - top)
            (sums[bottom * stride + right] - sums[top * stride + right] -
                sums[bottom * stride + left] + sums[top * stride + left]) * 2 > area
        }
        return if (out.count { it } < mask.count { it } * 0.60f) majority(mask, width, height) else out
    }

    private fun close(mask: BooleanArray, width: Int, height: Int, radius: Int = 2): BooleanArray {
        val expanded = neighbourhood(mask, width, height, radius = radius, threshold = 1)
        return erode(expanded, width, height, radius = radius)
    }

    private fun erode(mask: BooleanArray, width: Int, height: Int, radius: Int): BooleanArray {
        val stride = width + 1
        val sums = integral(mask, width, height)
        return BooleanArray(mask.size) { i ->
            val x = i % width
            val y = i / width
            val left = (x - radius).coerceAtLeast(0)
            val right = (x + radius + 1).coerceAtMost(width)
            val top = (y - radius).coerceAtLeast(0)
            val bottom = (y + radius + 1).coerceAtMost(height)
            val area = (right - left) * (bottom - top)
            sums[bottom * stride + right] - sums[top * stride + right] -
                sums[bottom * stride + left] + sums[top * stride + left] == area
        }
    }

    private fun integral(mask: BooleanArray, width: Int, height: Int): IntArray {
        val stride = width + 1
        val sums = IntArray(stride * (height + 1))
        for (y in 0 until height) {
            var row = 0
            for (x in 0 until width) {
                if (mask[y * width + x]) row++
                sums[(y + 1) * stride + x + 1] = row + sums[y * stride + x + 1]
            }
        }
        return sums
    }

    private fun neighbourhood(mask: BooleanArray, width: Int, height: Int, radius: Int, threshold: Int): BooleanArray {
        val stride = width + 1
        val sums = integral(mask, width, height)
        return BooleanArray(mask.size) { i ->
            val x = i % width
            val y = i / width
            val left = (x - radius).coerceAtLeast(0)
            val right = (x + radius + 1).coerceAtMost(width)
            val top = (y - radius).coerceAtLeast(0)
            val bottom = (y + radius + 1).coerceAtMost(height)
            sums[bottom * stride + right] - sums[top * stride + right] -
                sums[bottom * stride + left] + sums[top * stride + left] >= threshold
        }
    }
}
