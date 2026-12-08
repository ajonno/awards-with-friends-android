package com.aamsco.awardswithfriends

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.aamsco.awardswithfriends.data.repository.AppVersionGateRepository
import com.aamsco.awardswithfriends.service.AWFFirebaseMessagingService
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
        val channel = NotificationChannel(
            AWFFirebaseMessagingService.CHANNEL_ID,
            "Competition Updates",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifications about competition activity, winners, and voting"
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}
