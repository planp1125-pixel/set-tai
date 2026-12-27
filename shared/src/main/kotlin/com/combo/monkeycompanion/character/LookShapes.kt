package com.combo.monkeycompanion.character

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.ByteBuffer
import java.util.Base64
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Eye-aligned coordinates measured in multiples of the distance between the eyes. */
class FaceUnits(firstEye: Pair<Float, Float>, secondEye: Pair<Float, Float>) {
    private val left = if (firstEye.first <= secondEye.first) firstEye else secondEye
    private val right = if (firstEye.first <= secondEye.first) secondEye else firstEye
    val centerX = (left.first + right.first) / 2f
    val centerY = (left.second + right.second) / 2f
    private val dx = right.first - left.first
    private val dy = right.second - left.second
    val eyeGap = hypot(dx, dy)

    init {
        require(eyeGap.isFinite() && eyeGap > 0f)
    }

    fun project(x: Float, y: Float): Pair<Float, Float> {
        val px = (x - centerX) / eyeGap
        val py = (y - centerY) / eyeGap
        val cos = dx / eyeGap
        val sin = dy / eyeGap
        return (px * cos + py * sin) to (py * cos - px * sin)
    }
    fun pixel(u: Float, v: Float): Pair<Float, Float> =
        (centerX + u * dx - v * dy) to (centerY + u * dy + v * dx)

}

/** One closed path, with interleaved x/y coordinates in face units. */
data class ShapePath(val points: List<Float>) {
    init {
        require(points.size in 6..96 && points.size % 2 == 0 && points.all { it in -8f..8f })
    }
}

data class ShadeShape(val path: ShapePath, val level: Int)

/** Shapes and no image data. An unfit region is rendered using the legacy recipe. */
data class LookShapes(
    val version: Int = 1,
    val hair: List<ShapePath> = emptyList(),
    val hairBack: List<ShapePath> = emptyList(),
    val beard: List<ShapePath> = emptyList(),
    val faceOutline: ShapePath? = null,
    val browL: ShapePath? = null,
    val browR: ShapePath? = null,
    val eyeL: ShapePath? = null,
    val eyeR: ShapePath? = null,
    val upperLip: ShapePath? = null,
    val lowerLip: ShapePath? = null,
    val nose: ShapePath? = null,
    val shade: List<ShadeShape> = emptyList(),
    /** True for a reliable beard trace, including a confirmed clean-shaven result. */
    val beardTraced: Boolean = false,
    val stubble: List<ShapePath> = emptyList(),
    val curlyHair: Boolean = false,
    /** Facial hair fullness: 1 = 3-day light stubble, 2 = 1-week trimmed/medium beard, 3 = thick full beard. */
    val beardDensity: Int = 3,
    /** Small centred tuft of facial hair directly beneath the lower lip (soul patch). */
    val soulPatch: Boolean = false,
    /** Facial hair is bright white/silver even if scalp hair is dark or bald. */
    val silverBeard: Boolean = false,
    /**
     * v10.97.2: beard shapes the moustache-only check took away, kept only while the photo is fitted (never saved),
     * so a grey beard that the tone check missed can come back when the trace and the face model both say beard.
     */
    val removedBeard: List<ShapePath> = emptyList(),
) {
    fun encode(): String {
        require(version in 1..4)
        require(version >= 4 || (beardDensity == 3 && !soulPatch && !silverBeard))
        require(version >= 3 || !curlyHair)
        require(beardDensity in 1..3)
        require(stubble.size <= 2 && stubble.all { it.points.size <= 48 })
        require(version >= 2 || stubble.isEmpty())
        require(listOf(hair, hairBack, beard, shade).all { it.size <= 3 })
        require(shade.all { it.level in 1..2 })
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            fun path(value: ShapePath) {
                out.writeByte(value.points.size / 2)
                for (i in value.points.indices step 2) {
                    // Two offset 12-bit coordinates in three bytes.
                    val x = (value.points[i] * 100f).roundToInt() + 800
                    val y = (value.points[i + 1] * 100f).roundToInt() + 800
                    out.writeByte(x shr 4)
                    out.writeByte((x shl 4) or (y shr 8))
                    out.writeByte(y)
                }
            }
            out.writeByte(version)
            out.writeBoolean(beardTraced)
            for (paths in listOf(hair, hairBack, beard)) {
                out.writeByte(paths.size)
                paths.forEach(::path)
            }
            for (value in listOf(faceOutline, browL, browR, eyeL, eyeR, upperLip, lowerLip, nose)) {
                if (value == null) out.writeByte(0) else path(value)
            }
            out.writeByte(shade.size)
            shade.forEach {
                out.writeByte(it.level)
                path(it.path)
            }
            if (version >= 2) {
                out.writeByte(stubble.size)
                stubble.forEach(::path)
            }
            if (version >= 3) out.writeBoolean(curlyHair)
            if (version >= 4) out.writeByte(beardDensity or (if (soulPatch) 4 else 0) or (if (silverBeard) 8 else 0))
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray()).also {
            require(it.length < 4096)
        }
    }

    companion object {
        fun decode(value: String?): LookShapes? {
            if (value.isNullOrBlank() || value.length >= 4096) return null
            return try {
                val data = ByteBuffer.wrap(Base64.getUrlDecoder().decode(value))
                fun byte() = data.get().toInt() and 0xff
                fun path(size: Int): ShapePath {
                    require(size in 3..48 && data.remaining() >= size * 3)
                    val points = ArrayList<Float>(size * 2)
                    repeat(size) {
                        val first = byte()
                        val middle = byte()
                        val last = byte()
                        points.add(((first shl 4 or (middle shr 4)) - 800) / 100f)
                        points.add((((middle and 0xf) shl 8 or last) - 800) / 100f)
                    }
                    return ShapePath(points)
                }
                fun paths(limit: Int = 3): List<ShapePath> {
                    val size = byte()
                    require(size in 0..limit)
                    return List(size) { path(byte()) }
                }
                fun optional(): ShapePath? = byte().let { if (it == 0) null else path(it) }
                val version = byte()
                if (version !in 1..4) return null
                val beardTraced = byte().let { require(it in 0..1); it == 1 }
                val hair = paths()
                val back = paths()
                val beard = paths()
                val face = optional()
                val browL = optional()
                val browR = optional()
                val eyeL = optional()
                val eyeR = optional()
                val upperLip = optional()
                val lowerLip = optional()
                val nose = optional()
                val count = byte()
                require(count in 0..3)
                val shades = List(count) {
                    val level = byte()
                    require(level in 1..2)
                    ShadeShape(path(byte()), level)
                }
                val stubble = if (version >= 2) paths(2).also { paths ->
                    require(paths.all { it.points.size <= 48 })
                } else emptyList()
                val curlyHair = if (version >= 3) byte().let { require(it in 0..1); it == 1 } else false
                val beardMeta = if (version >= 4) byte() else 3
                val beardDensity = beardMeta and 3
                val soulPatch = (beardMeta and 4) != 0
                val silverBeard = (beardMeta and 8) != 0
                require(beardDensity in 1..3 && (beardMeta and 15.inv()) == 0)
                require(!data.hasRemaining())
                LookShapes(version = version, hair = hair, hairBack = back, beard = beard, faceOutline = face,
                    browL = browL, browR = browR, eyeL = eyeL, eyeR = eyeR, upperLip = upperLip,
                    lowerLip = lowerLip, nose = nose, shade = shades, beardTraced = beardTraced, stubble = stubble,
                    curlyHair = curlyHair, beardDensity = beardDensity, soulPatch = soulPatch, silverBeard = silverBeard)
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: java.nio.BufferUnderflowException) {
                null
            }
        }
    }
}
