package com.combo.monkeycompanion.character

import android.graphics.Color

/**
 * v10.96: the quick check in "Who is this?". The app fills each choice with its own guess from the photo, the person
 * fixes what is wrong with one tap, and their choice always wins over detection. Eyes and hairline stay as traced.
 */
internal data class PhotoChoices(
    val facialHair: Facial,
    val glasses: Glasses,
    val hairColour: HairColour,
    val curly: Boolean,
    /** v10.96.1: bald on top; the traced sides and back stay */
    val bald: Boolean = false,
    /** v10.96.2: pencil, classic, thick or handlebar, when the facial hair is a moustache */
    val moustache: MoustacheShape = MoustacheShape.CLASSIC,
) {
    enum class Facial(val label: String) { NONE("None"), STUBBLE("Stubble"), MOUSTACHE("Moustache"), BEARD("Beard") }
    enum class Glasses(val label: String) { NONE("None"), GLASSES("Glasses"), SUNGLASSES("Sunglasses") }
    enum class HairColour(val label: String, val color: Int) {
        BLACK("Black", Color.rgb(27, 22, 20)),
        BROWN("Brown", Color.rgb(111, 74, 50)),
        GREY("Grey", Color.rgb(142, 140, 136)),
        WHITE("White", Color.rgb(221, 217, 207)),
        BLOND("Blond", Color.rgb(194, 155, 91)),
    }

    companion object {
        /** The app's own guess, read back from the fitted character. */
        fun guess(spec: CustomCompanionSpec): PhotoChoices = PhotoChoices(
            facialHair = when (spec.facialHair) {
                FacialHairStyle.NONE -> if (spec.lookShapes?.let { it.beardTraced && it.beard.isNotEmpty() } == true) Facial.BEARD else Facial.NONE
                FacialHairStyle.STUBBLE_3DAY -> Facial.STUBBLE
                FacialHairStyle.MOUSTACHE_CLASSIC -> Facial.MOUSTACHE
                else -> Facial.BEARD
            },
            glasses = when {
                !spec.glasses -> Glasses.NONE
                spec.darkLenses -> Glasses.SUNGLASSES
                else -> Glasses.GLASSES
            },
            hairColour = nearest(spec.hairColor),
            curly = spec.lookShapes?.curlyHair == true,
            bald = spec.lookShapes?.let { it.hair.isEmpty() } ?: (spec.hairStyle == HairStyle.BALD_OR_BUZZ),
            moustache = if (spec.moustacheShape == MoustacheShape.CLASSIC && spec.facialHair == FacialHairStyle.MOUSTACHE_CLASSIC &&
                spec.lookShapes?.beardDensity == 1) MoustacheShape.PENCIL else spec.moustacheShape,
        )

        fun nearest(color: Int): HairColour = HairColour.entries.minBy { c ->
            val dr = Color.red(c.color) - Color.red(color)
            val dg = Color.green(c.color) - Color.green(color)
            val db = Color.blue(c.color) - Color.blue(color)
            3 * dr * dr + 4 * dg * dg + db * db
        }
    }

    /** Apply the person's choices; anything they left as guessed stays exactly as the photo fit made it. */
    fun applyTo(spec: CustomCompanionSpec, guessed: PhotoChoices = guess(spec)): CustomCompanionSpec {
        var s = spec
        var look = spec.lookShapes
        val man = !spec.gender.isFemale && !spec.gender.isChildDefault
        if (glasses != guessed.glasses) s = s.copy(glasses = glasses != Glasses.NONE, darkLenses = glasses == Glasses.SUNGLASSES)
        if (hairColour != guessed.hairColour) s = s.copy(hairColor = hairColour.color)
        if (look != null && curly != guessed.curly) look = look.copy(curlyHair = curly)
        if (bald && !guessed.bald) {
            if (look != null) look = look.copy(hair = emptyList(), curlyHair = false) else s = s.copy(hairStyle = HairStyle.BALD_OR_BUZZ)
        }
        if (man && facialHair != guessed.facialHair) {
            when (facialHair) {
                Facial.NONE -> {
                    look = look?.copy(beard = emptyList(), stubble = emptyList(), soulPatch = false)
                    s = s.copy(facialHair = FacialHairStyle.NONE)
                }
                Facial.STUBBLE -> {
                    look = look?.let { if (it.beardTraced && (it.stubble.isNotEmpty() || it.beard.isNotEmpty())) it.copy(beardDensity = 1) else it.copy(beardTraced = false) }
                    s = s.copy(facialHair = FacialHairStyle.STUBBLE_3DAY)
                }
                Facial.MOUSTACHE -> {
                    look = look?.copy(beard = emptyList(), stubble = emptyList(), beardTraced = false, soulPatch = false)
                    s = s.copy(facialHair = FacialHairStyle.MOUSTACHE_CLASSIC)
                }
                Facial.BEARD -> {
                    look = look?.let { if (it.beardTraced && it.beard.isNotEmpty()) it.copy(beardDensity = 3) else it.copy(stubble = emptyList(), beardTraced = false) }
                    s = s.copy(facialHair = FacialHairStyle.SHORT_BOXED_BEARD)
                }
            }
        }
        if (man && s.facialHair == FacialHairStyle.MOUSTACHE_CLASSIC && moustache != guessed.moustache) s = s.copy(moustacheShape = moustache)
        // grey or white hair chosen on a man with facial hair: his beard or moustache is grey too
        val silver = hairColour == HairColour.GREY || hairColour == HairColour.WHITE
        if (look != null && man && hairColour != guessed.hairColour && s.facialHair != FacialHairStyle.NONE) look = look.copy(silverBeard = silver)
        if (look != null && look != spec.lookShapes) {
            look = if (look.version < 4 && (look.silverBeard || look.beardDensity != 3 || look.soulPatch)) look.copy(version = 4)
            else if (look.version < 3 && look.curlyHair) look.copy(version = 3) else look
        }
        return s.copy(lookShapes = look)
    }
}
