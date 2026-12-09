package com.aamsco.awardswithfriends.util

import android.app.NotificationManager
import com.aamsco.awardswithfriends.service.AWFFirebaseMessagingService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Tests for the high-importance notification channel that replaces competition_updates. */
class NotificationChannelsTest {

    @Test
    fun `new install gets heads-up importance`() {
        assertEquals(NotificationManager.IMPORTANCE_HIGH, NotificationChannels.importanceForAlerts(null))
    }

    @Test
    fun `old channel left at its default moves to heads-up importance`() {
        assertEquals(
            NotificationManager.IMPORTANCE_HIGH,
            NotificationChannels.importanceForAlerts(NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    @Test
    fun `old channel the user raised stays at heads-up importance`() {
        assertEquals(
            NotificationManager.IMPORTANCE_HIGH,
            NotificationChannels.importanceForAlerts(NotificationManager.IMPORTANCE_HIGH)
        )
    }

    @Test
    fun `old channel the user blocked stays blocked`() {
        assertEquals(
            NotificationManager.IMPORTANCE_NONE,
            NotificationChannels.importanceForAlerts(NotificationManager.IMPORTANCE_NONE)
        )
    }

    @Test
    fun `old channel the user made silent stays silent`() {
        assertEquals(
            NotificationManager.IMPORTANCE_LOW,
            NotificationChannels.importanceForAlerts(NotificationManager.IMPORTANCE_LOW)
        )
        assertEquals(
            NotificationManager.IMPORTANCE_MIN,
            NotificationChannels.importanceForAlerts(NotificationManager.IMPORTANCE_MIN)
        )
    }

    @Test
    fun `new channel id differs from the legacy one`() {
        // Android never raises an existing channel's importance, so reusing the old id would
        // leave upgraded users without banners.
        assertNotEquals(NotificationChannels.LEGACY_ID, NotificationChannels.ALERTS_ID)
    }

    @Test
    fun `foreground notifications use the alerts channel`() {
        assertEquals(NotificationChannels.ALERTS_ID, AWFFirebaseMessagingService.CHANNEL_ID)
    }

    @Test
    fun `manifest FCM default channel is the alerts channel`() {
        // Unit tests run with the app module as the working directory.
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val defaultChannel = Regex(
            """android:name="com\.google\.firebase\.messaging\.default_notification_channel_id"\s+android:value="([^"]+)""""
        ).find(manifest)?.groupValues?.get(1)

        assertEquals(NotificationChannels.ALERTS_ID, defaultChannel)
        assertFalse(manifest.contains("\"${NotificationChannels.LEGACY_ID}\""))
        assertTrue(manifest.contains("android.permission.POST_NOTIFICATIONS"))
    }
}
