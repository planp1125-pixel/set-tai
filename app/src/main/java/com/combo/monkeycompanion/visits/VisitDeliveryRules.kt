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

/** v10.98: how many visits [queued] will show as, one after another (a friend's quick burst counts once). */
internal fun visitBatchCount(queued: List<FloatingVisit>): Int {
    var rest = queued.sortedBy { it.message.id }
    var count = 0
    while (rest.isNotEmpty() && count < 100) {
        val batch = nextVisitBatch(rest, Long.MAX_VALUE).ifEmpty { listOf(rest.first()) }
        val ids = batch.mapTo(hashSetOf()) { it.message.id }
        rest = rest.filterNot { it.message.id in ids }
        count++
    }
    return count
}

internal enum class VisitPhase { ARRIVING, ASKING, REVEAL, DECLINED, MESSAGE, GOODBYE, LEAVING, GONE }

internal enum class AskDecision { NONE, ACCEPTED, DECLINED }

/** Pure timing rules for the ask-first ("May I show?") surprise flow. */
internal object VisitAskRules {
    const val WALK_MS = VisitScript.WALK_MS
    const val ASK_TIMEOUT_MS = 18_000L
    const val REVEAL_MS = 5_000L
    const val DECLINED_MS = 1_300L
    const val GOODBYE_MS = VisitScript.GOODBYE_MS

    fun phaseAt(
        elapsed: Long,
        decision: AskDecision,
        decidedAt: Long?,
        revealMs: Long = REVEAL_MS,
        departureAt: Long? = null,
    ): VisitPhase {
        if (elapsed < WALK_MS) return VisitPhase.ARRIVING
        if (departureAt != null) {
            return when {
                elapsed >= departureAt + GOODBYE_MS + WALK_MS -> VisitPhase.GONE
                elapsed >= departureAt + GOODBYE_MS -> VisitPhase.LEAVING
                elapsed >= departureAt -> VisitPhase.GOODBYE
                else -> when (decision) {
                    AskDecision.ACCEPTED -> VisitPhase.REVEAL
                    AskDecision.DECLINED -> VisitPhase.DECLINED
                    AskDecision.NONE -> VisitPhase.ASKING
                }
            }
        }
        return when (decision) {
            AskDecision.NONE -> {
                val timeoutAt = WALK_MS + ASK_TIMEOUT_MS
                when {
                    elapsed < timeoutAt -> VisitPhase.ASKING
                    elapsed < timeoutAt + DECLINED_MS -> VisitPhase.DECLINED
                    elapsed < timeoutAt + DECLINED_MS + WALK_MS -> VisitPhase.LEAVING
                    else -> VisitPhase.GONE
                }
            }
            AskDecision.DECLINED -> {
                val at = (decidedAt ?: WALK_MS).coerceAtLeast(WALK_MS)
                when {
                    elapsed < at + DECLINED_MS -> VisitPhase.DECLINED
                    elapsed < at + DECLINED_MS + WALK_MS -> VisitPhase.LEAVING
                    else -> VisitPhase.GONE
                }
            }
            AskDecision.ACCEPTED -> {
                val at = (decidedAt ?: WALK_MS).coerceAtLeast(WALK_MS)
                when {
                    elapsed < at + revealMs -> VisitPhase.REVEAL
                    elapsed < at + revealMs + GOODBYE_MS -> VisitPhase.GOODBYE
                    elapsed < at + revealMs + GOODBYE_MS + WALK_MS -> VisitPhase.LEAVING
                    else -> VisitPhase.GONE
                }
            }
        }
    }

    fun revealProgress(elapsed: Long, decidedAt: Long, revealMs: Long = REVEAL_MS): Float =
        if (revealMs <= 0L) 1f else ((elapsed - decidedAt).toFloat() / revealMs.toFloat()).coerceIn(0f, 1f)

    fun leaveProgress(
        elapsed: Long,
        decision: AskDecision,
        decidedAt: Long?,
        revealMs: Long = REVEAL_MS,
        departureAt: Long? = null,
    ): Float {
        val leaveStart = when {
            departureAt != null -> departureAt + GOODBYE_MS
            decision == AskDecision.ACCEPTED -> (decidedAt ?: WALK_MS).coerceAtLeast(WALK_MS) + revealMs + GOODBYE_MS
            decision == AskDecision.DECLINED -> (decidedAt ?: WALK_MS).coerceAtLeast(WALK_MS) + DECLINED_MS
            else -> WALK_MS + ASK_TIMEOUT_MS + DECLINED_MS
        }
        return ((elapsed - leaveStart).toFloat() / WALK_MS.toFloat()).coerceIn(0f, 1f)
    }

    fun totalTimeoutMs(revealMs: Long = REVEAL_MS): Long =
        WALK_MS + ASK_TIMEOUT_MS + revealMs + GOODBYE_MS + WALK_MS + 5_000L
}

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
