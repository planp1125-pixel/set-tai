package com.combo.monkeycompanion.v5

/**
 * v5 "share a funny clip": a ~6 s timeline, rendered offscreen from the rig (never a screen recording).
 * Pure description of every frame; [ClipStage] draws it and the app encodes it (MediaCodec + MediaMuxer, H.264 / MP4).
 * v10.120: the line, the reaction and the place come from the character's own pool ([ClipLines]), not the monkey's.
 */
object ClipScript {
    const val W = 480
    const val H = 848
    const val FPS = 24
    const val SECONDS = 6f
    const val FRAMES = 144   // FPS * SECONDS
    val frames get() = (FPS * SECONDS).toInt()
    /** The arrival (walk-in or appear) ends here; the reaction moves share the time up to [MOVES_END]. */
    const val ENTRY = 0.9f
    const val MOVES_END = 5.4f

    data class Frame(val index: Int, val t: Float, val walkX: Float, val captionAlpha: Float, val showLogo: Boolean)

    /** Frame [i]: arrival (0-0.9 s), the reaction, caption fades in at 0.5 s, logo in the last second. */
    fun frame(i: Int): Frame {
        val t = i / FPS.toFloat()
        val q = (t / ENTRY).coerceIn(0f, 1f)
        val walk = -0.4f * (1f - q * q * (3f - 2f * q))
        return Frame(i, t, walk, ((t - 0.5f) / 0.5f).coerceIn(0f, 1f), t > SECONDS - 1f)
    }

    /** The move playing at [t], how long it has played, and how long it plays (the last one holds to the end). */
    fun moveAt(line: ClipLine, entry: ClipEntry, t: Float): Triple<ClipMove, Float, Float> {
        if (t < ENTRY || line.moves.isEmpty()) return Triple(entry.move, t, ENTRY)
        val total = line.moves.sumOf { it.weight.toDouble() }.toFloat()
        var start = ENTRY
        line.moves.forEachIndexed { k, m ->
            val secs = (MOVES_END - ENTRY) * m.weight / total
            val last = k == line.moves.lastIndex
            if (t < start + secs || last) return Triple(m, t - start, if (last) maxOf(secs, SECONDS - start) else secs)
            start += secs
        }
        return Triple(line.moves.last(), 0f, 1f)
    }

    /** A line for this character (its own pool); [text] may ask for a kind ("make a sleepy clip"). */
    fun pick(text: String?, charId: String): ClipLine = ClipLines.pick(charId, text)

    fun wants(text: String): Boolean {
        val t = text.lowercase()
        return listOf("make a clip", "make clip", "record a clip", "clip venum", "make a video", "share a clip", "funny clip").any { it in t }
    }

    fun caption(line: ClipLine, characterName: String) = "${line.text}\n— $characterName"

    /** Greedy word wrap to [maxW] using [measure]; a single word longer than the line stays on its own line. */
    fun wrap(text: String, maxW: Float, measure: (String) -> Float): List<String> {
        val out = ArrayList<String>(); var cur = ""
        // an emoji (no letters or digits) never starts a line on its own: it stays with the word before it
        val words = ArrayList<String>()
        for (tok in text.split(' ').filter { it.isNotEmpty() }) {
            if (words.isNotEmpty() && tok.none { it.isLetterOrDigit() }) words[words.lastIndex] = words.last() + " " + tok else words += tok
        }
        for (word in words) {
            val next = if (cur.isEmpty()) word else "$cur $word"
            if (cur.isNotEmpty() && measure(next) > maxW) { out += cur; cur = word } else cur = next
        }
        if (cur.isNotEmpty()) out += cur
        return out
    }
}
