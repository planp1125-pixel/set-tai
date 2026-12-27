package com.combo.monkeycompanion.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.graphics.vector.ImageVector

internal enum class PlayAction(val label: String, val icon: ImageVector, val setup: Boolean = false) {
    GAMES("Mini-games", Icons.Filled.PlayArrow),
    SLINGSHOT("Slingshot", Icons.Filled.Star),
    SHOWS("Shows", Icons.Filled.Info, setup = true),
    SKIT("Start a skit", Icons.Filled.Favorite),
    CLIP("Record a clip", Icons.Filled.Share),
    POWER("Use power now", Icons.Filled.Build),
    TWO_PHONES("Two Phones", Icons.Filled.Phone, setup = true),
    SMASH("Screen Smash", Icons.Filled.Warning);

    companion object {
        /** v10.90.4: "Two Phones" (same-Wi-Fi pairing) is hidden for the Play release - never tested end to end. */
        fun available(screenCapture: Boolean): List<PlayAction> =
            entries.filterNot { it == TWO_PHONES || (!screenCapture && it == SMASH) }
    }
}

/**
 * Open the two pickers in the app. For direct actions the companion must be ready before leaving the task.
 */
internal suspend fun launchPlay(
    action: PlayAction,
    prepare: suspend () -> Boolean,
    background: () -> Unit,
    openShows: () -> Unit,
    openTwoPhones: () -> Unit,
    showGames: () -> Unit,
    startSlingshot: () -> Unit,
    startSkit: () -> Unit,
    recordClip: () -> Unit,
    usePower: () -> Unit,
    screenSmash: () -> Unit,
) {
    if (action == PlayAction.SHOWS) { openShows(); return }
    if (action == PlayAction.TWO_PHONES) { openTwoPhones(); return }
    if (!prepare()) return
    background()
    when (action) {
        PlayAction.GAMES -> showGames()
        PlayAction.SLINGSHOT -> startSlingshot()
        PlayAction.SKIT -> startSkit()
        PlayAction.CLIP -> recordClip()
        PlayAction.POWER -> usePower()
        PlayAction.SMASH -> screenSmash()
        PlayAction.SHOWS, PlayAction.TWO_PHONES -> error("Setup actions run in the app")
    }
}

internal enum class CompanionButtonMode { START, SWITCH, ACTIVE }

internal fun companionButtonMode(running: Boolean, currentId: String, selectedId: String): CompanionButtonMode =
    when {
        !running -> CompanionButtonMode.START
        currentId != selectedId -> CompanionButtonMode.SWITCH
        else -> CompanionButtonMode.ACTIVE
    }
