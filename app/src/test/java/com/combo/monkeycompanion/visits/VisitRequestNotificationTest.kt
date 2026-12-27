package com.combo.monkeycompanion.visits

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class VisitRequestNotificationTest {
    @Test
    fun aRepeatedRequestUsesOneAlertAndOpensActivity() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = context.getSystemService(NotificationManager::class.java)
        val request = VisitRequest(84, true, VisitProfile("asha", "billa", "Asha"))
        assertTrue(VisitNotifications.postRequest(context, request))
        assertTrue(VisitNotifications.postRequest(context, request))

        val alert = checkNotNull(manager.activeNotifications.singleOrNull { it.tag == "request:84" }).notification
        assertEquals("Asha wants to be friends", alert.extras.getString(Notification.EXTRA_TITLE))
        assertTrue(alert.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)
        val target = shadowOf(alert.contentIntent).savedIntent
        assertEquals(FriendVisitsActivity::class.java.name, target.component?.className)
        assertEquals("activity", target.getStringExtra(FriendVisitsActivity.EXTRA_SECTION))

        VisitNotifications.clearRequest(context, request.id)
        assertEquals(0, manager.activeNotifications.size)
    }
}
