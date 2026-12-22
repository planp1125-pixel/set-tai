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
    fun decide(spec: CustomCompanionSpec, zones: BeardZones?): CustomCompanionSpec {
        val man = !spec.gender.isFemale && !spec.gender.isChildDefault && spec.ageGroup != AgeGroup.CHILD_KUTTY
        if (!man) return spec.copy(beardStyle = BeardStyle.NONE, moustacheShape = MoustacheShape.NONE, cheekStubble = false)
        val look = spec.lookShapes
        val traced = look != null && look.beardTraced && (look.beard.isNotEmpty() || look.stubble.isNotEmpty())
        val reading = look?.takeIf { traced }?.let(::read)
        lastReading = reading?.toString() ?: "no traced beard"
        val zoneMoustache = zones?.takeIf { it.darkLip }?.moustacheShape()
        val lipClean = zones?.let { it.upperLipTone in 0.8f..1.05f && it.upperLip < 0.3f } == true
        val stubbleOnCheeks = (reading?.stubble ?: 0f) >= 0.3f && zones?.cleanShaven != true
        var moustache: MoustacheShape
        var cheeks = false
        val style = when (spec.facialHair) {
            FacialHairStyle.NONE -> { moustache = MoustacheShape.NONE; BeardStyle.NONE }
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
                    r == null -> when (spec.facialHair) {   // a preset beard (white beards, the model's beard)
                        FacialHairStyle.GOATEE_SOUL -> if (moustache != MoustacheShape.NONE) BeardStyle.CIRCLE else BeardStyle.GOATEE
                        FacialHairStyle.FULL_BEARD_MADRAS -> BeardStyle.FULL
                        else -> if (look?.silverBeard == true) BeardStyle.FULL else BeardStyle.SHORT
                    }
                    r.below >= 0.5f -> BeardStyle.LONG
                    r.jaw >= 0.5f && r.cheeks >= 0.4f -> BeardStyle.FULL
                    r.jaw >= 0.5f -> BeardStyle.SHORT
                    else -> if (moustache != MoustacheShape.NONE) BeardStyle.CIRCLE else BeardStyle.GOATEE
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
            else -> BeardTone.MATCH
        }
        return spec.copy(beardStyle = style, moustacheShape = moustache, cheekStubble = cheeks, beardTone = tone,
            facialHair = style.legacy(moustache))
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
