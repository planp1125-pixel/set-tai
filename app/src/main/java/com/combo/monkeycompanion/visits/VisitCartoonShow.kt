package com.combo.monkeycompanion.visits

import android.graphics.Canvas
import com.combo.monkeycompanion.brain.CartoonShowPower
import com.combo.monkeycompanion.engine.show.Episode
import com.combo.monkeycompanion.engine.show.EpisodeRenderer
import com.combo.monkeycompanion.engine.show.Episodes
import com.combo.monkeycompanion.rig.BillaRenderer
import com.combo.monkeycompanion.rig.ChittuRenderer

/**
 * v10.125 the Billa & Chittu cartoon show sent as a Superpower: once the friend says yes, a whole chase episode plays
 * across their screen (the same drama on every replay: it is picked from the message id). Drawn as a pure function of
 * time, like the home-screen show stage.
 */
internal class VisitCartoonShow private constructor(private val episode: Episode) {
    companion object {
        private const val TAIL_MS = 600L

        fun isCartoon(message: VisitMessage): Boolean =
            message.kind == VisitKind.POWER && message.showPowerId() == CartoonShowPower.id

        private fun episodeFor(message: VisitMessage): Episode = Episodes.byIndex(Math.floorMod(message.id, 2400L).toInt())

        fun durationMs(message: VisitMessage): Long? =
            if (!isCartoon(message)) null else runCatching { (episodeFor(message).total * 1000f).toLong() + TAIL_MS }.getOrNull()

        fun of(message: VisitMessage): VisitCartoonShow? =
            if (!isCartoon(message)) null else runCatching { VisitCartoonShow(episodeFor(message)) }.getOrNull()
    }

    private val stage = EpisodeRenderer(BillaRenderer(), ChittuRenderer())

    fun draw(canvas: Canvas, w: Float, h: Float, elapsedMs: Long, density: Float) {
        val t = (elapsedMs / 1000f).coerceAtMost(episode.total)
        // a frame that doesn't fit (a very narrow screen) is skipped, never a crash in the middle of a visit
        runCatching { stage.draw(canvas, episode, t, w, h, 56f * density, density) }
    }
}
