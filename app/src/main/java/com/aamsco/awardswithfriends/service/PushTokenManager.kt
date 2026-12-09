package com.aamsco.awardswithfriends.service

import android.util.Log
import com.aamsco.awardswithfriends.data.source.CloudFunctionsDataSource
import com.aamsco.awardswithfriends.util.retryWithDelays
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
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

    /** For registrations nobody waits for. Lives as long as this singleton (the process). */
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Call on sign-in. Sends the current token to the signed-in account. Does nothing if signed out.
     *
     * A failed send is retried a few times (CODE_REVIEW.md M23), but only while the same account
     * stays signed in. Throws the last failure if every attempt failed.
     *
     * Also turns FCM auto-init back on: the old Profile switch stored "off" there, FCM persists
     * it across launches, and that switch is gone (CODE_REVIEW.md M13).
     */
    suspend fun registerCurrentToken() {
        val uid = auth.currentUser?.uid ?: return
        messaging.isAutoInitEnabled = true
        retryWithDelays(REGISTER_RETRY_DELAYS_MS, shouldRetry = { auth.currentUser?.uid == uid }) {
            val token = messaging.token.await()
            cloudFunctionsDataSource.updateFcmToken(token)
        }
    }

    /**
     * Starts [registerCurrentToken] without waiting for it. Failures are logged. Use where the
     * caller must not be held up by the retries, such as the end of a sign-up or MainActivity's
     * sign-in listener (whose scope must not outlive the Activity, CODE_REVIEW.md H2).
     */
    fun registerCurrentTokenInBackground() {
        backgroundScope.launch {
            try {
                registerCurrentToken()
                Log.d(TAG, "FCM token registration finished")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to register FCM token", e)
            }
        }
    }

    /**
     * Sends a new token from FCM to the signed-in account. Does nothing if signed out. Retried
     * like [registerCurrentToken].
     */
    suspend fun registerToken(token: String) {
        val uid = auth.currentUser?.uid ?: return
        retryWithDelays(REGISTER_RETRY_DELAYS_MS, shouldRetry = { auth.currentUser?.uid == uid }) {
            cloudFunctionsDataSource.updateFcmToken(token)
        }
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

        /** Waits between registration attempts: four attempts over about 22 seconds. */
        val REGISTER_RETRY_DELAYS_MS = listOf(2_000L, 5_000L, 15_000L)
    }
}
