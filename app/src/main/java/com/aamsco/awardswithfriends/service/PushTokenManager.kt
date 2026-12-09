package com.aamsco.awardswithfriends.service

import android.util.Log
import com.aamsco.awardswithfriends.data.source.CloudFunctionsDataSource
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps this device's FCM token attached to the signed-in account, and only while the user
 * wants notifications.
 *
 * The Profile switch is stored as FCM's auto-init flag, which FCM persists across launches.
 */
@Singleton
class PushTokenManager @Inject constructor(
    private val cloudFunctionsDataSource: CloudFunctionsDataSource,
    private val auth: FirebaseAuth
) {
    private val messaging: FirebaseMessaging
        get() = FirebaseMessaging.getInstance()

    /** Whether the user has notifications switched on for this device. */
    val isEnabled: Boolean
        get() = messaging.isAutoInitEnabled

    /** Sends the current token to the signed-in account. Does nothing if signed out or switched off. */
    suspend fun registerCurrentToken() {
        if (auth.currentUser == null || !isEnabled) return
        val token = messaging.token.await()
        cloudFunctionsDataSource.updateFcmToken(token)
    }

    /**
     * Call on sign-in. Switched on: sends the token to the account. Switched off: removes it,
     * because older app versions turned the switch off without removing the token, and an
     * off-switch made while offline leaves it behind too.
     */
    suspend fun syncWithAccount() {
        if (auth.currentUser == null) return
        if (isEnabled) {
            registerCurrentToken()
        } else {
            removeTokenFromAccount()
        }
    }

    /** Sends a new token from FCM to the signed-in account. Does nothing if signed out or switched off. */
    suspend fun registerToken(token: String) {
        if (auth.currentUser == null || !isEnabled) return
        cloudFunctionsDataSource.updateFcmToken(token)
    }

    /**
     * Removes this device's token from the signed-in account. Call while still signed in.
     * Never throws and gives up after a few seconds, so callers such as sign-out always go
     * ahead (offline, or a backend that does not have removeFcmToken yet).
     *
     * @return true if the server confirmed the removal.
     */
    suspend fun removeTokenFromAccount(): Boolean {
        if (auth.currentUser == null) return false
        val removed = withTimeoutOrNull(REMOVE_TIMEOUT_MS) {
            try {
                val token = messaging.token.await()
                cloudFunctionsDataSource.removeFcmToken(token)
                true
            } catch (e: Exception) {
                Log.w(TAG, "Failed to remove FCM token from account", e)
                false
            }
        }
        if (removed == null) {
            Log.w(TAG, "Timed out removing FCM token from account")
        }
        return removed == true
    }

    /**
     * Retires the current token. Use when removeTokenFromAccount() failed: sends to the old
     * token then start failing and the backend drops it from the account.
     */
    fun retireToken() {
        messaging.deleteToken().addOnFailureListener { e ->
            Log.w(TAG, "Failed to delete FCM token", e)
        }
    }

    /** Applies the Profile switch. */
    suspend fun setEnabled(enabled: Boolean) {
        if (enabled) {
            messaging.isAutoInitEnabled = true
            try {
                registerCurrentToken()
            } catch (e: Exception) {
                Log.w(TAG, "Failed to register FCM token", e)
            }
        } else {
            // Switch auto-init off first so FCM does not mint a replacement token.
            messaging.isAutoInitEnabled = false
            if (!removeTokenFromAccount()) {
                retireToken()
            }
        }
    }

    private companion object {
        const val TAG = "PushTokenManager"
        const val REMOVE_TIMEOUT_MS = 5_000L
    }
}
