package com.aamsco.awardswithfriends.data.repository

import android.content.Context
import androidx.core.content.edit
import com.aamsco.awardswithfriends.util.NotificationPromptPolicy.DenialOutcome
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists the state the notification prompt needs across launches, per device (not per user):
 * when it was last dismissed, how many times, and whether a system-dialog result was classified as
 * a permanent denial. The show/hide decision itself lives in util/NotificationPromptPolicy.
 * The prefs file is excluded from Auto Backup and device transfer (res/xml/backup_rules.xml and data_extraction_rules.xml), because
 * it describes this device's OS permission state.
 */
@Singleton
class NotificationPromptStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    /** Epoch millis of the last dismissal, or null if never dismissed. */
    val lastDismissedAtMillis: Long?
        get() = if (prefs.contains(KEY_LAST_DISMISSED_AT)) {
            prefs.getLong(KEY_LAST_DISMISSED_AT, 0L)
        } else {
            null
        }

    /** Number of times the prompt has been dismissed on this device. */
    val dismissCount: Int
        get() = prefs.getInt(KEY_DISMISS_COUNT, 0)

    /** True once a system-dialog result was classified as PERMANENTLY_DENIED. */
    val wasPermanentlyDenied: Boolean
        get() = prefs.getBoolean(KEY_PERMANENTLY_DENIED, false)

    /**
     * Records a "Not now" (or a non-permanent system denial): stores nowMillis and increments
     * the count, in one edit.
     */
    fun recordDismissal(nowMillis: Long) {
        prefs.edit {
            putLong(KEY_LAST_DISMISSED_AT, nowMillis)
            putInt(KEY_DISMISS_COUNT, dismissCount + 1)
        }
    }

    /** Called when NotificationPromptPolicy.classifyDenial returns PERMANENTLY_DENIED. */
    fun markPermanentlyDenied() {
        prefs.edit {
            putBoolean(KEY_PERMANENTLY_DENIED, true)
        }
    }

    /**
     * Records a classified "denied" result from the system dialog. Shared by the prompt sheet
     * (MainActivity) and the Profile notifications row, so both track denials the same way.
     */
    fun recordDenial(outcome: DenialOutcome, nowMillis: Long) {
        when (outcome) {
            // The system will not show its dialog again: stop offering a dead-end prompt.
            DenialOutcome.PERMANENTLY_DENIED -> markPermanentlyDenied()
            // First "Don't allow", or Back / tap outside the dialog: treat like "Not now".
            DenialOutcome.FIRST_DENIAL, DenialOutcome.DISMISSED -> recordDismissal(nowMillis)
        }
    }

    private companion object {
        const val PREFS_NAME = "notification_prompt"
        const val KEY_LAST_DISMISSED_AT = "lastDismissedAt"
        const val KEY_DISMISS_COUNT = "dismissCount"
        const val KEY_PERMANENTLY_DENIED = "permanentlyDenied"
    }
}
