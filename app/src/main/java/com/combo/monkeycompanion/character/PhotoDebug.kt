package com.combo.monkeycompanion.character

/**
 * v10.95.3: test builds only (BuildConfig.LIKENESS_DEBUG): why the last photo got its moustache, beard and glasses,
 * drawn under the "Looks like you?" line so a screenshot shows the numbers the phone used.
 */
internal object PhotoDebug {
    @Volatile var lines: List<String> = emptyList()

    fun record(geometry: StudioFaceGeometry, attributes: FaceAttributes?, spec: CustomCompanionSpec) {
        fun f(v: Float) = if (v.isNaN()) "-" else "%.2f".format(v)
        val z = geometry.beard
        val zones = if (z == null) "zones none" else
            "lip ${f(z.upperLipTone)}/${f(z.upperLip)} chin ${f(z.chinTone)}/${f(z.chin)} jaw ${f(z.jawSides)}" +
                " tips ${f(z.upTips)}/${f(z.aboveTips)}/${f(z.droopTips)}" + (if (z.moustacheOnly) " MOUSTACHE" else "") + (if (z.cleanShaven) " CLEAN" else "")
        val model = if (attributes == null) "model off" else with(attributes) {
            "model gl $glasses ${f(glassesSure)} fh $facial ${f(facialSure)} old ${if (senior) "y" else "n"} ${f(seniorSure)} f ${if (female) "y" else "n"} ${f(femaleSure)}"
        }
        val traced = geometry.lookShapes?.let { "traced beard ${it.beard.size} stubble ${it.stubble.size}" } ?: "traced none"
        lines = listOf(
            "$model",
            "$zones · $traced",
            LookTracer.lastDebug,
            "beard ${spec.beardStyle?.id} moustache ${spec.moustacheShape.id}${if (spec.cheekStubble) " +cheeks" else ""} ${spec.beardTone.id} · ${PhotoBeard.lastReading}",
            "rules glasses ${geometry.eyewear ?: "-"} · drawn ${spec.facialHair.name.lowercase()} gl ${spec.glasses} hair #%06X".format(spec.hairColor and 0xFFFFFF),
        )
    }
}
