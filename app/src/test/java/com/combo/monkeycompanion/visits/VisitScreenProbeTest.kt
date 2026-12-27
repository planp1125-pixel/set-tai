package com.combo.monkeycompanion.visits

import android.app.AppOpsManager
import android.content.Context
import android.os.PowerManager
import android.os.Process
import androidx.test.core.app.ApplicationProvider
import com.combo.monkeycompanion.agent.ForegroundAppTracker
import com.combo.monkeycompanion.powers.LaunchGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class VisitScreenProbeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var priorForeground = 0

    @Before
    fun unlockedPhoneWithoutUsageAccess() {
        priorForeground = LaunchGate.foregroundActivities
        LaunchGate.foregroundActivities = 0
        val appOps = context.getSystemService(AppOpsManager::class.java)
        shadowOf(appOps).setMode(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName, AppOpsManager.MODE_IGNORED,
        )
        shadowOf(context.getSystemService(PowerManager::class.java)).setIsInteractive(true)
        assertFalse(ForegroundAppTracker.hasUsageAccess(context))
        assertFalse(FriendVisitsActivity.visible)
    }

    @After
    fun restoreForegroundState() {
        LaunchGate.foregroundActivities = priorForeground
    }

    @Test
    fun floatingServiceCanDeliverWhileSettaiIsClosedAndUsageAccessIsOff() {
        val probe = VisitScreenProbe(context, inGame = { false }, isFullscreen = { false })
        assertEquals(VisitPresentation.VISIT, visitPresentation(true, probe.situation()))
    }

    @Test
    fun anInAppTabSuppressesFloatingVisitsButAllowsChatStagePlayback() {
        val probe = VisitScreenProbe(context, inGame = { false }, isFullscreen = { false })
        LaunchGate.foregroundActivities = 1
        assertEquals(VisitPresentation.HIDDEN, visitPresentation(true, probe.situation()))
        assertEquals(VisitPresentation.VISIT, visitPresentation(true, probe.situation(ignoreInbox = true)))
    }

    @Test
    fun fullscreenStillDefersTheVisitUntilItEndsWithSettaiClosed() {
        var fullscreen = true
        val probe = VisitScreenProbe(context, inGame = { false }, isFullscreen = { fullscreen })
        assertEquals(VisitPresentation.KNOCK, visitPresentation(true, probe.situation()))

        fullscreen = false
        ShadowSystemClock.advanceBy(Duration.ofMillis(250))
        assertEquals(VisitPresentation.VISIT, visitPresentation(true, probe.situation()))
    }
}
