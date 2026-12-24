package com.combo.monkeycompanion.character

/**
 * v10.97: picks the beard style, moustache, cheek stubble and beard colour for a photo character.
 * Where the photo's beard was traced, the traced shapes say where the hair is (chin, jaw, cheeks, below the chin);
 * the upper-lip check says whether there is a moustache and how thick. Light and shadow on bare skin read too dark
 * to judge a jaw beard from brightness alone, so the traced shapes decide the style, and the quick check fixes it.
 */
internal object PhotoBeard {
    data class Reading(val chin: Float, val jaw: Float, val cheeks: Float, val lip: Float, val below: Float, val stubble: Float) {
        override fun toString() = "chin %.2f jaw %.2f cheeks %.2f lip %.2f below %.2f stubble %.2f".format(chin, jaw, cheeks, lip, below, stubble)
    }

    @Volatile var lastReading: String = ""

    fun read(look: LookShapes): Reading {
        val lipTop = look.upperLip?.points?.let { p -> (1 until p.size step 2).minOf { p[it] } } ?: 0.95f
        val lipBottom = look.lowerLip?.points?.let { p -> (1 until p.size step 2).maxOf { p[it] } } ?: 1.25f
        val outline = look.faceOutline
        val chinBottom = outline?.points?.let { p -> (1 until p.size step 2).maxOf { p[it] } } ?: (lipBottom + 0.55f)
        fun inFace(u: Float, v: Float) = outline == null || contains(outline, u, v)
        fun cover(shapes: List<ShapePath>, us: List<Float>, vs: List<Float>, faceOnly: Boolean = true): Float {
            var hit = 0; var n = 0
            for (u in us) for (v in vs) {
                if (faceOnly && !inFace(u, v)) continue
                n++
                if (shapes.any { contains(it, u, v) }) hit++
            }
            return if (n == 0) 0f else hit.toFloat() / n
        }
        val jawTop = lipBottom + 0.05f
        val jawRows = (0..2).map { jawTop + (chinBottom - 0.08f - jawTop) * it / 2f }
        val cheekRows = listOf(lipTop - 0.30f, lipTop - 0.15f, lipTop)
        val sides = listOf(-0.85f, -0.70f, -0.55f, 0.55f, 0.70f, 0.85f)
        return Reading(
            chin = cover(look.beard, listOf(-0.18f, -0.06f, 0.06f, 0.18f), listOf(lipBottom + 0.10f, lipBottom + 0.18f, lipBottom + 0.26f)),
            jaw = cover(look.beard, sides, jawRows),
            cheeks = cover(look.beard, listOf(-0.75f, -0.60f, -0.45f, 0.45f, 0.60f, 0.75f), cheekRows),
            lip = cover(look.beard + look.stubble, listOf(-0.22f, -0.11f, 0f, 0.11f, 0.22f), listOf(lipTop - 0.10f, lipTop - 0.05f)),
            below = cover(look.beard, listOf(-0.2f, 0f, 0.2f), listOf(chinBottom + 0.12f, chinBottom + 0.22f, chinBottom + 0.32f), faceOnly = false),
            stubble = cover(look.stubble, sides + listOf(-0.45f, 0.45f), jawRows + cheekRows),
        )
    }

    /** The final beard for a fitted character; women, girls and boys get none. */
    fun decide(
        spec: CustomCompanionSpec, zones: BeardZones?, modelFacial: String? = null, modelSure: Float = 0f,
        keepTraced: Boolean = true,
    ): CustomCompanionSpec {
        val man = !spec.gender.isFemale && !spec.gender.isChildDefault && spec.ageGroup != AgeGroup.CHILD_KUTTY
        if (!man) return spec.copy(beardStyle = BeardStyle.NONE, moustacheShape = MoustacheShape.NONE, cheekStubble = false)
        val look = spec.lookShapes
        val traced = look != null && look.beardTraced && (look.beard.isNotEmpty() || look.stubble.isNotEmpty())
        val modelBeard = modelFacial == "beard"
        val modelNone = modelFacial == "none" && modelSure >= 0.65f
        // v10.97.2: a grey beard the moustache check took away (chin tone just inside the bare-chin range):
        // bring it back when the trace covers the chin and the face model also says beard
        val hidden = look?.takeIf { !traced && it.removedBeard.isNotEmpty() }?.let { read(it.copy(beard = it.removedBeard, stubble = emptyList())) }
        val restore = hidden != null && modelBeard && spec.facialHair == FacialHairStyle.MOUSTACHE_CLASSIC && hidden.chin >= 0.75f
        val reading = look?.takeIf { traced }?.let(::read) ?: hidden?.takeIf { restore }
        lastReading = reading?.toString()?.let { if (restore) "restored $it" else it } ?: "no traced beard"
        // v10.97.2: the stubble preset on a face whose trace covers the chin and jaw (a white beard reads light) is a beard
        val facialHair = when {
            restore -> FacialHairStyle.SHORT_BOXED_BEARD
            spec.facialHair == FacialHairStyle.STUBBLE_3DAY && reading != null && reading.chin >= 0.5f && reading.jaw >= 0.5f &&
                (modelFacial == null || modelBeard) -> FacialHairStyle.SHORT_BOXED_BEARD
            else -> spec.facialHair
        }
        val zoneMoustache = zones?.takeIf { it.darkLip }?.moustacheShape()
        val lipClean = zones?.let { it.upperLipTone in 0.8f..1.05f && it.upperLip < 0.3f } == true
        val stubbleOnCheeks = (reading?.stubble ?: 0f) >= 0.3f && zones?.cleanShaven != true
        var moustache: MoustacheShape
        var cheeks = false
        val style = when (facialHair) {
            // v10.97.19: the first fit said clean, but the upper lip is clearly dark on a bare chin and the face model
            // sees facial hair too (the man on the phone: lip 0.68/0.56, model "moustache"): draw the moustache
            FacialHairStyle.NONE -> {
                moustache = if (zones != null && zones.moustacheOnly && (modelFacial == "moustache" || modelBeard))
                    zones.moustacheShape() else MoustacheShape.NONE
                BeardStyle.NONE
            }
            FacialHairStyle.MOUSTACHE_CLASSIC -> {
                moustache = if (spec.moustacheShape == MoustacheShape.NONE) MoustacheShape.CLASSIC else spec.moustacheShape
                cheeks = stubbleOnCheeks
                BeardStyle.NONE
            }
            FacialHairStyle.STUBBLE_3DAY -> { moustache = zoneMoustache ?: MoustacheShape.NONE; BeardStyle.STUBBLE }
            else -> {
                moustache = when {
                    zoneMoustache != null -> zoneMoustache
                    lipClean && (reading?.lip ?: 0f) < 0.3f -> MoustacheShape.NONE
                    else -> MoustacheShape.CLASSIC
                }
                val r = reading
                when {
                    r == null -> when (facialHair) {   // a preset beard (white beards, the model's beard)
                        FacialHairStyle.GOATEE_SOUL -> if (moustache != MoustacheShape.NONE) BeardStyle.CIRCLE else BeardStyle.GOATEE
                        FacialHairStyle.FULL_BEARD_MADRAS -> BeardStyle.FULL
                        else -> if (look?.silverBeard == true) BeardStyle.FULL else BeardStyle.SHORT
                    }
                    // v10.97.2: the face model is sure there is no beard and the trace is patchy: shading, not a beard
                    modelNone && r.chin < 0.75f && r.jaw < 0.75f -> if (r.stubble >= 0.5f) BeardStyle.STUBBLE else BeardStyle.NONE
                    // v10.97.8: when the face model doesn't see a beard, hair traced partly along the jaw is a chin beard
                    // with a moustache (or a goatee), not a beard over the whole jaw
                    // v10.97.11: only when the model is at least half sure: a "none" under 0.5 is a coin flip (bearded
                    // p001 and p005 read none 0.45 to 0.47, Gokul's phone photo none 0.41 and lost his jaw beard)
                    modelFacial != null && !modelBeard && (modelFacial != "none" || modelSure >= 0.5f) &&
                        r.jaw < 0.85f && r.chin >= 0.4f ->
                        if (moustache != MoustacheShape.NONE) BeardStyle.CIRCLE else BeardStyle.GOATEE
                    r.below >= 0.5f -> BeardStyle.LONG
                    r.jaw >= 0.5f && r.cheeks >= 0.4f -> BeardStyle.FULL
                    r.jaw >= 0.5f -> BeardStyle.SHORT
                    // v10.97.2: a goatee needs hair on the chin; with none traced there, it is stubble or nothing
                    r.chin >= 0.4f -> if (moustache != MoustacheShape.NONE) BeardStyle.CIRCLE else BeardStyle.GOATEE
                    // v10.97.6: the trace missed the chin, but the chin itself is clearly darker hair (a chin tuft)
                    zones != null && zones.chin >= 0.5f && zones.chinTone < 0.72f ->
                        if (moustache != MoustacheShape.NONE) BeardStyle.CIRCLE else BeardStyle.GOATEE
                    r.stubble >= 0.4f -> BeardStyle.STUBBLE
                    else -> BeardStyle.NONE
                }.also { if (it == BeardStyle.GOATEE || it == BeardStyle.CIRCLE || it == BeardStyle.SHORT) cheeks = stubbleOnCheeks }
            }
        }
        // v10.97.1: a beard as light as the skin round it is grey or white, even when the hair reads dark
        // (old black-and-white photos read the hair wrong); dark beards read well under 0.8 of the skin
        val lightBeard = zones != null && style != BeardStyle.NONE && style != BeardStyle.STUBBLE &&
            zones.chinTone >= 0.85f && zones.upperLipTone >= 0.8f
        val tone = when {
            look?.silverBeard == true && zones != null && zones.upperLipTone > 1.25f && zones.chinTone > 1.25f -> BeardTone.WHITE
            look?.silverBeard == true -> BeardTone.GREY
            lightBeard && zones!!.chinTone >= 0.9f && zones.upperLipTone >= 0.9f -> BeardTone.WHITE
            lightBeard -> BeardTone.GREY
            // v10.97.6: "Dark" now always draws dark, so a beard that followed grey or white hair is named Grey or White
            else -> spec.hairColor.let { h ->
                val r = android.graphics.Color.red(h); val g = android.graphics.Color.green(h); val b = android.graphics.Color.blue(h)
                val lum = (r * 299 + g * 587 + b * 114) / 1000
                val neutral = maxOf(r, g, b) - minOf(r, g, b) < 40
                when {
                    !neutral || lum < 110 -> BeardTone.MATCH
                    lum >= 190 -> BeardTone.WHITE
                    else -> BeardTone.GREY
                }
            }
        }
        // v10.97.6: how thick the beard is drawn: a short, sparse beard is not a solid block. Dark chin hair or a
        // sure "beard" from the face model is thick; a beard the model is unsure of, or calls stubble, is medium.
        val density = when {
            style == BeardStyle.NONE || style == BeardStyle.STUBBLE -> null
            zones != null && zones.chinTone < 0.42f -> 3
            modelBeard && modelSure >= 0.6f -> 3
            modelFacial != null -> 2
            else -> null
        }
        val lookOut = look?.let { l -> density?.let { d -> l.copy(beardDensity = d, version = maxOf(l.version, 4)) } ?: l }
        // v10.97.12: where the photo's own beard was traced and it is a real beard (on the chin or along the jaw), draw
        // that traced shape, as up to v10.86 (the website's Gokul): a picked style is only the nearest of eight, and a
        // wrong pick (Gokul's jaw beard as a chin ring) looked like someone else. The style stays the fallback for
        // beards the trace missed, and every style is still one tap away in the quick check.
        // Only for short, dark beards (goatee, joined, short): there the trace is the person's own shape. Full, boxed
        // and long beards and grey or white ones keep their style, which hangs a little below the chin like a real
        // beard (the traced grey or white beard stopped flat at the jaw, or hung under the face as a separate bib).
        val photoBeard = keepTraced && traced && reading != null && !restore &&
            (style == BeardStyle.GOATEE || style == BeardStyle.CIRCLE || style == BeardStyle.SHORT) &&
            tone == BeardTone.MATCH && look?.silverBeard != true && (reading.chin >= 0.4f || reading.jaw >= 0.5f)
        if (photoBeard) lastReading = "photo ($style) $lastReading"
        return spec.copy(beardStyle = if (photoBeard) null else style, moustacheShape = moustache, cheekStubble = cheeks, beardTone = tone,
            facialHair = style.legacy(moustache), lookShapes = lookOut)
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
}
