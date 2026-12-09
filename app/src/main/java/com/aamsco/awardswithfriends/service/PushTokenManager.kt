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
 * Keeps this device's FCM token attached to the signed-in account: registered at sign-in and
 * when FCM refreshes it, removed at sign-out.
 *
 * There is no in-app on/off switch. The user turns notifications on or off with the system
 * permission (Profile's notifications row), which stops delivery without touching the token.
 */
@Singleton
class PushTokenManager @Inject constructor(
    private val cloudFunctionsDataSource: CloudFunctionsDataSource,
    private val auth: FirebaseAuth
) {
    private val messaging: FirebaseMessaging
        get() = FirebaseMessaging.getInstance()

    /**
     * Call on sign-in. Sends the current token to the signed-in account. Does nothing if signed out.
     *
     * Also turns FCM auto-init back on: the old Profile switch stored "off" there, FCM persists
     * it across launches, and that switch is gone (CODE_REVIEW.md M13).
     */
    suspend fun registerCurrentToken() {
        if (auth.currentUser == null) return
        messaging.isAutoInitEnabled = true
        val token = messaging.token.await()
        cloudFunctionsDataSource.updateFcmToken(token)
    }

    /** Sends a new token from FCM to the signed-in account. Does nothing if signed out. */
    suspend fun registerToken(token: String) {
        if (auth.currentUser == null) return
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

    private companion object {
        const val TAG = "PushTokenManager"
        const val REMOVE_TIMEOUT_MS = 5_000L
    }
}
