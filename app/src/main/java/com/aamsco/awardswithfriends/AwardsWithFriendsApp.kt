package com.aamsco.awardswithfriends

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.aamsco.awardswithfriends.data.repository.AppVersionGateRepository
import com.aamsco.awardswithfriends.util.NotificationChannels
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class AwardsWithFriendsApp : Application() {

    @Inject
    lateinit var appVersionGateRepository: AppVersionGateRepository

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        // Application-scoped so the listener outlives any Activity and a forced update
        // takes effect within seconds, even before the login screen.
        appVersionGateRepository.start()
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java)
        // The old channel was IMPORTANCE_DEFAULT, which never shows a heads-up banner, and Android
        // never raises an existing channel's importance. Replace it with a high-importance channel,
        // carrying over only a block the user set on the old one.
        val legacy = manager.getNotificationChannel(NotificationChannels.LEGACY_ID)
        val channel = NotificationChannel(
            NotificationChannels.ALERTS_ID,
            getString(R.string.notification_channel_alerts_name),
            NotificationChannels.importanceForAlerts(legacy?.importance)
        ).apply {
            description = getString(R.string.notification_channel_alerts_description)
        }
        manager.createNotificationChannel(channel)
        // Once deleted, FCM falls back to the manifest default (ALERTS_ID) for pushes that still
        // name the old channel.
        if (legacy != null) manager.deleteNotificationChannel(NotificationChannels.LEGACY_ID)
    }
}
