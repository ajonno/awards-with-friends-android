package com.aamsco.awardswithfriends.util

import android.app.NotificationManager

/**
 * Notification channel IDs and the rule for moving users to the high-importance channel.
 *
 * Android never raises an existing channel's importance, so the old `competition_updates`
 * channel (IMPORTANCE_DEFAULT: tray only, no heads-up banner) is replaced by [ALERTS_ID] at
 * IMPORTANCE_HIGH and deleted at startup.
 */
object NotificationChannels {
    /** The channel for every push. Also the manifest's FCM default channel. */
    const val ALERTS_ID = "awards_alerts"

    /** The old IMPORTANCE_DEFAULT channel, deleted at startup. The backend may still name it. */
    const val LEGACY_ID = "competition_updates"

    /**
     * Importance to create [ALERTS_ID] with. [legacyImportance] is the old channel's current
     * importance, or null if it does not exist.
     *
     * A user who blocked or quietened the old channel (below IMPORTANCE_DEFAULT) keeps that
     * setting. Everyone else, including new installs, gets IMPORTANCE_HIGH: heads-up banners.
     *
     * Android ignores the importance when the channel already exists, so a choice the user makes
     * on the new channel is never overridden.
     */
    fun importanceForAlerts(legacyImportance: Int?): Int =
        if (legacyImportance != null && legacyImportance < NotificationManager.IMPORTANCE_DEFAULT) {
            legacyImportance
        } else {
            NotificationManager.IMPORTANCE_HIGH
        }
}
