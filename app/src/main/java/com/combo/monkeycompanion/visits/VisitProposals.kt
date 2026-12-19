package com.combo.monkeycompanion.visits

import android.content.Context
import com.combo.monkeycompanion.character.AgeGroup
import com.combo.monkeycompanion.character.CustomCompanionRegistry
import com.combo.monkeycompanion.character.CustomCompanionSpec

/**
 * v10.82 proposals: who may send one, and how often.
 *  - Only adult-looking characters propose (a child or teen look never acts out a romantic scene).
 *  - One proposal per friend every 7 days; after "Let's stay friends", wait 30 days.
 */
internal fun proposalLookAllowed(characterId: String, appearance: String? = null): Boolean {
    if (!characterId.startsWith("custom")) return true
    val spec = appearance?.let { runCatching { CustomCompanionSpec.fromJson(it) }.getOrNull() }
        ?: CustomCompanionRegistry.specById(characterId) ?: return true
    return spec.ageGroup != AgeGroup.CHILD_KUTTY && spec.ageGroup != AgeGroup.YOUTH_TEEN
}

internal object ProposalRules {
    /**
     * TESTING: the 7-day / 30-day wait is OFF so proposals can be tried again and again.
     * RELEASE: set this to true before the Play Store release (see docs/RELEASE_CHECKLIST.md).
     */
    const val ENFORCE_WAIT = false

    const val DAY_MS = 24L * 60L * 60L * 1000L
    const val WAIT_MS = 7L * DAY_MS
    const val FRIENDS_WAIT_MS = 30L * DAY_MS

    /** The earliest time the next proposal to this friend may be sent (0 = now). */
    fun nextAllowedAt(lastSentAt: Long, friendsAnswerAt: Long): Long = maxOf(
        if (lastSentAt > 0L) lastSentAt + WAIT_MS else 0L,
        if (friendsAnswerAt > 0L) friendsAnswerAt + FRIENDS_WAIT_MS else 0L,
    )

    /** From the chat: (my last proposal time, their "Let's stay friends" time after it). */
    fun fromThread(thread: List<VisitMessage>, friend: String): Pair<Long, Long> {
        val lastProposal = thread.filter { it.sender != friend && it.kind.isProposal }.maxOfOrNull { it.sent } ?: 0L
        val friendsAt = thread.filter { it.sender == friend && it.sent >= lastProposal && it.text.trim() == PROPOSAL_ANSWERS[1] }
            .maxOfOrNull { it.sent } ?: 0L
        return lastProposal to friendsAt
    }

    private fun prefs(context: Context) = context.getSharedPreferences("settai_proposals", Context.MODE_PRIVATE)
    fun savedSentAt(context: Context, friend: String): Long = prefs(context).getLong("sent_$friend", 0L)
    fun markSent(context: Context, friend: String, now: Long = System.currentTimeMillis()) =
        prefs(context).edit().putLong("sent_$friend", now).apply()

    fun daysLeft(nextAt: Long, now: Long = System.currentTimeMillis()): Int =
        if (nextAt <= now) 0 else ((nextAt - now + DAY_MS - 1) / DAY_MS).toInt()
}
