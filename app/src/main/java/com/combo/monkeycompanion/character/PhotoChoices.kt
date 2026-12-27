package com.combo.monkeycompanion.character

import android.graphics.Color

/**
 * v10.96: the quick check in "Who is this?". The app fills each choice with its own guess from the photo, the person
 * fixes what is wrong with one tap, and their choice always wins over detection. Eyes and hairline stay as traced.
 * v10.97: beard and moustache are separate choices, with cheek stubble and beard colour.
 */
internal data class PhotoChoices(
    /** v10.97.12: null is "Like my photo", the photo's own traced beard and moustache */
    val beard: BeardStyle?,
    val moustache: MoustacheShape,
    val cheekStubble: Boolean,
    val beardTone: BeardTone,
    val glasses: Glasses,
    val hairColour: HairColour,
    val curly: Boolean,
    /** v10.96.1: bald on top; the traced sides and back stay */
    val bald: Boolean = false,
) {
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
            beard = if (hasPhotoBeard(spec)) null else spec.beardStyle ?: styleFor(spec.facialHair),
            moustache = if (spec.beardStyle == null && spec.facialHair == FacialHairStyle.NONE) MoustacheShape.NONE else spec.moustacheShape,
            cheekStubble = spec.cheekStubble,
            beardTone = spec.beardTone,
            glasses = when {
                !spec.glasses -> Glasses.NONE
                spec.darkLenses -> Glasses.SUNGLASSES
                else -> Glasses.GLASSES
            },
            hairColour = nearest(spec.hairColor),
            curly = spec.lookShapes?.curlyHair == true,
            bald = spec.lookShapes?.let { it.hair.isEmpty() } ?: (spec.hairStyle == HairStyle.BALD_OR_BUZZ),
        )

        /** v10.97.12: the character draws the photo's traced beard (no style picked, a beard traced). */
        fun hasPhotoBeard(spec: CustomCompanionSpec): Boolean = spec.beardStyle == null &&
            spec.facialHair != FacialHairStyle.NONE && spec.lookShapes?.let { it.beardTraced && it.beard.isNotEmpty() } == true

        fun styleFor(facialHair: FacialHairStyle): BeardStyle = when (facialHair) {
            FacialHairStyle.NONE, FacialHairStyle.MOUSTACHE_CLASSIC -> BeardStyle.NONE
            FacialHairStyle.STUBBLE_3DAY -> BeardStyle.STUBBLE
            FacialHairStyle.GOATEE_SOUL -> BeardStyle.CIRCLE
            FacialHairStyle.SHORT_BOXED_BEARD -> BeardStyle.SHORT
            FacialHairStyle.FULL_BEARD_MADRAS -> BeardStyle.FULL
        }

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
        if (man) {
            val untouched = cheekStubble == guessed.cheekStubble && beardTone == guessed.beardTone
            if (beard == null && untouched && hasPhotoBeard(spec)) {
                // v10.97.12: "Like my photo": the traced beard stays exactly as fitted.
                // v10.97.15: a different moustache replaces only the moustache, drawn over the photo's own beard
                s = if (moustache == guessed.moustache) s.copy(beardStyle = null)
                else s.copy(beardStyle = null, moustacheShape = moustache, ownMoustache = true)
            } else {
                // a style (or a moustache, stubble or colour change on the photo beard): drawn from the face outline;
                // "Like my photo" with a change falls back to the style the photo reads as
                val style = beard ?: styleFor(spec.facialHair)
                s = s.copy(beardStyle = style, moustacheShape = moustache, cheekStubble = cheekStubble, beardTone = beardTone, ownMoustache = false,
                    facialHair = style.legacy(moustache))
                // v10.97.6: a beard picked by hand is drawn at full thickness, not the photo's lighter reading
                if (beard != guessed.beard && look != null && look.beardDensity != 3) look = look.copy(beardDensity = 3)
            }
        }
        if (look != null && look.version < 3 && look.curlyHair) look = look.copy(version = 3)
        return s.copy(lookShapes = look)
    }
}
