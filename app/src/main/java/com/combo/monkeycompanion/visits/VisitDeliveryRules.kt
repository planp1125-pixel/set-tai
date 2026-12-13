package com.combo.monkeycompanion.visits

internal enum class VisitPresentation { HIDDEN, KNOCK, VISIT }

internal data class VisitSituation(
    val unlocked: Boolean,
    val inboxOpen: Boolean = false,
    val call: Boolean = false,
    val fullscreen: Boolean = false,
    val game: Boolean = false,
)

internal fun visitPresentation(pending: Boolean, situation: VisitSituation): VisitPresentation = when {
    !pending || !situation.unlocked || situation.inboxOpen -> VisitPresentation.HIDDEN
    situation.call || situation.fullscreen || situation.game -> VisitPresentation.KNOCK
    else -> VisitPresentation.VISIT
}

internal const val VISIT_BATCH_WINDOW = 2_500L

/** Keep the oldest visit first, collect only its friend's near-in-time messages, and keep actions separate. */
internal fun nextVisitBatch(queued: List<FloatingVisit>, now: Long): List<FloatingVisit> {
    val ordered = queued.sortedBy { it.message.id }
    val first = ordered.firstOrNull() ?: return emptyList()
    val message = first.message
    if (message.kind.isAction) return listOf(first)
    if (message.sent > 0 && now - message.sent in 0 until VISIT_BATCH_WINDOW) return emptyList()
    return ordered.asSequence().filter { it.message.sender == message.sender }.takeWhile {
        !it.message.kind.isAction && it.message.sent - message.sent in 0..VISIT_BATCH_WINDOW
    }.take(5).toList().ifEmpty { listOf(first) }
}

internal enum class VisitPhase { ARRIVING, MESSAGE, GOODBYE, LEAVING, GONE }

/** The renderer and overlay share the same point at which the entire message has been shown. */
internal class VisitScript(private val text: String) {
    private val wordEnds = Regex("\\S+").findAll(text).map { it.range.last + 1 }.toList()
    val spokenAt = WALK_MS + (wordEnds.size - 1).coerceAtLeast(0) * WORD_MS
    val goodbyeAt = spokenAt + 3_200L

    fun phaseAt(elapsed: Long, departureAt: Long?): VisitPhase = when {
        departureAt != null && elapsed >= departureAt + GOODBYE_MS + WALK_MS -> VisitPhase.GONE
        departureAt != null && elapsed >= departureAt + GOODBYE_MS -> VisitPhase.LEAVING
        departureAt != null && elapsed >= departureAt -> VisitPhase.GOODBYE
        elapsed < WALK_MS -> VisitPhase.ARRIVING
        else -> VisitPhase.MESSAGE
    }

    fun wordsAt(elapsed: Long): Int = if (elapsed < WALK_MS) 0 else {
        (1 + ((elapsed - WALK_MS) / WORD_MS).toInt()).coerceAtMost(wordEnds.size)
    }
    fun revealed(count: Int): String = when (count) {
        0 -> ""
        wordEnds.size -> text
        else -> text.substring(0, wordEnds[count - 1])
    }

    companion object {
        const val WALK_MS = 1_000L
        const val WORD_MS = 145L
        const val GOODBYE_MS = 1_300L
    }
}
