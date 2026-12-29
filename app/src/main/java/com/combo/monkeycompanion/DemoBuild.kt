package com.combo.monkeycompanion

/**
 * v10.121.1 demo build for showing PopPal to new people: every character and every power is open, and Play shows plenty
 * of stars. Nothing is saved differently, so a phone that later installs a normal build goes back to its own stars.
 * Keep this false in every normal build.
 */
object DemoBuild {
    private const val DEMO = false
    /** Off in unit tests, which check the real locks. */
    val ON: Boolean get() = DEMO && android.os.Build.FINGERPRINT != "robolectric"
    /** The star balance a demo shows. */
    const val STARS = 999
}
