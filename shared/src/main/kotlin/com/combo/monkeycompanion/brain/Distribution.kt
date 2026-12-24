package com.combo.monkeycompanion.brain

/**
 * v10.39.3: which build is running. The Play Store build has no screen agent (Android's Accessibility service is
 * removed from its manifest, see app/src/play), so nothing may offer it: no menu button, chat chip, switch or AI tool.
 * The app sets [screenAgent] once at start (ChatHub.init); the full build keeps the default.
 */
object Distribution {
    @Volatile var screenAgent: Boolean = true
    /**
     * v10.97.20: the first Play release hides the AI assistant parts (brain picker, phone powers, "What can PopPal do?",
     * memory, AI feedback); the character, friends, visits and messages stay. The full build keeps them.
     */
    @Volatile var aiFeatures: Boolean = true
    /** v10.97.20: power groups whose permissions this build leaves out (CapGroup names); never offered to any brain. */
    @Volatile var offGroups: Set<String> = emptySet()
    /** v10.97.21: permissions (Perm names) this build leaves out; a power that needs one is hidden, one by one. */
    @Volatile var offPerms: Set<String> = emptySet()
    /**
     * v10.97.24: online brains (PopPal Cloud, ChatGPT, your own API key) are in this build. The Play build has only
     * the on-device model and the built-in replies, so nothing you say leaves the phone for an AI.
     */
    @Volatile var cloudBrain: Boolean = true
    /** v10.97.24: the "What you missed" notification reader is in this build (not in the Play build). */
    @Volatile var notifReader: Boolean = true
    const val NOT_IN_THIS_VERSION = "I can't do that in this version of PopPal yet. It's coming in a later update! 🙈"
    /** v10.97.20: Usage Access is declared (not in the Play build: visits then spot games by full screen only). */
    @Volatile var usageAccess: Boolean = true
    /** v10.52: screen pictures (Screen Smash, the selfie snap) need screen recording, which the Play build leaves out. */
    @Volatile var screenCapture: Boolean = true
    /** Items that need a screen picture (long-press menu ids and chips). */
    val CAPTURE_ITEMS = setOf("smash", "selfie_snap")
    /** Items that need the screen agent (long-press menu ids and chat chip ids). */
    val SCREEN_ITEMS = setOf("screen", "summarise", "reply_for_me", "roast", "worth", "cheaper", "how_long")
    const val NO_AGENT_LINE = "I can't look inside other apps in this version of PopPal. I can still chat, open apps, set timers and play! 🙈"
}
