package com.aamsco.awardswithfriends.service

import android.util.Log
import com.aamsco.awardswithfriends.data.source.CloudFunctionsDataSource
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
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
    private val auth: FirebaseAuth,
    pendingDeletionStorage: PendingDeletionPrefs
) {
    private val messaging: FirebaseMessaging
        get() = FirebaseMessaging.getInstance()

    /** For registrations nobody waits for. Lives as long as this singleton (the process). */
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Blocks sends during an account deletion or a sign-out (CODE_REVIEW.md M43, L55). */
    private val guard = TokenRegistrationGuard(pendingDeletionStorage)

    private val resolveLock = Any()
    private var resolving: Deferred<ResolveResult>? = null

    /**
     * Call on sign-in. Sends the current token to the signed-in account. Does nothing if signed
     * out, or while the account's deletion or sign-out is in progress (see [TokenRegistrationGuard]).
     *
     * A failed send is retried a few times (CODE_REVIEW.md M23), but only while the same account
     * stays signed in and unblocked. Throws the last failure if every attempt failed.
     *
     * Also turns FCM auto-init back on: the old Profile switch stored "off" there, FCM persists
     * it across launches, and that switch is gone (CODE_REVIEW.md M13).
     */
    suspend fun registerCurrentToken() {
        val uid = auth.currentUser?.uid ?: return
        if (guard.isBlocked(uid)) {
            Log.d(TAG, "FCM token not sent: a deletion or sign-out of this account is in progress")
            return
        }
        messaging.isAutoInitEnabled = true
        val sent = registerTokenGuarded(
            uid = uid,
            currentUid = { auth.currentUser?.uid },
            guard = guard,
            delaysMs = REGISTER_RETRY_DELAYS_MS,
            sleep = { delay(it) },
            fetchToken = { messaging.token.await() },
            send = { cloudFunctionsDataSource.updateFcmToken(it) }
        )
        Log.d(TAG, if (sent) "FCM token sent to the signed-in account" else "FCM token not sent: blocked or signed out")
    }

    /**
     * Starts registration without waiting for it. Failures are logged. Use where the caller must
     * not be held up by the retries, such as the end of a sign-up or MainActivity's sign-in
     * listener (whose scope must not outlive the Activity, CODE_REVIEW.md H2).
     *
     * If this account's deletion is pending, it is settled first ([resolvePendingDeletion]): the
     * token is sent only if the account turns out to still exist. Another account's pending
     * deletion blocks nothing here, so it is not waited for.
     */
    fun registerCurrentTokenInBackground() {
        backgroundScope.launch {
            try {
                val uid = auth.currentUser?.uid
                val settleFirst = uid != null && guard.pendingDeletion()?.uid == uid
                if (!settleFirst || resolvePendingDeletion() == ResolveResult.ALLOW) {
                    registerCurrentToken()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to register FCM token", e)
            }
        }
    }

    /**
     * Sends a new token from FCM to the signed-in account. Does nothing if signed out or blocked.
     * Retried like [registerCurrentToken].
     */
    suspend fun registerToken(token: String) {
        val uid = auth.currentUser?.uid ?: return
        registerTokenGuarded(
            uid = uid,
            currentUid = { auth.currentUser?.uid },
            guard = guard,
            delaysMs = REGISTER_RETRY_DELAYS_MS,
            sleep = { delay(it) },
            fetchToken = { token },
            send = { cloudFunctionsDataSource.updateFcmToken(it) }
        )
    }

    /**
     * Call just before asking the server to delete [uid]'s account. Saves a pending-deletion block
     * to disk, so no token goes to the account until the deletion is settled, even if the app is
     * killed; then waits up to a few seconds for a send already under way. Throws if the block
     * could not be saved: the deletion must not start then.
     */
    suspend fun beginAccountDeletion(uid: String) {
        guard.beginDeletion(uid, System.currentTimeMillis(), SEND_IN_PROGRESS_WAIT_MS)
    }

    /** Call once the account is known to be gone and the device is signed out. */
    fun endAccountDeletion() {
        guard.endDeletion()
    }

    /**
     * Settles a pending account deletion, if there is one, checking again for a few minutes
     * while it stays unclear (see [PendingDeletionPolicy]). If Firebase says the account is gone,
     * signs out on this device only (the token was deleted with the account). Only one check runs
     * at a time; other callers wait for its result.
     */
    suspend fun resolvePendingDeletion(): ResolveResult {
        if (guard.pendingDeletion() == null) return ResolveResult.ALLOW
        val job = synchronized(resolveLock) {
            resolving?.takeIf { it.isActive } ?: backgroundScope.async {
                PendingDeletionPolicy.resolve(
                    guard = guard,
                    currentUid = { auth.currentUser?.uid },
                    nowMillis = { System.currentTimeMillis() },
                    checkAccount = { auth.currentUser?.let { checkAccountStillExists(it) } ?: AccountCheck.UNKNOWN },
                    signOutLocally = { auth.signOut() },
                    delaysMs = PendingDeletionPolicy.RECHECK_DELAYS_MS,
                    sleep = { delay(it) },
                    log = { Log.i(TAG, it) }
                )
            }.also { resolving = it }
        }
        return job.await()
    }

    /**
     * Call at the start of a sign-out of [uid], before [removeTokenFromAccount]: no token is sent
     * to [uid] until [endSignOut], and a send already under way is waited for (up to a couple of
     * seconds), so a retry can't put the token back after it was removed.
     */
    suspend fun beginSignOut(uid: String) {
        guard.beginSignOut(uid, SIGN_OUT_SEND_WAIT_MS)
    }

    /** Call when the sign-out has finished. */
    fun endSignOut() {
        guard.endSignOut()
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

        /** Longest a deletion waits for a token send already under way. */
        const val SEND_IN_PROGRESS_WAIT_MS = 10_000L

        /** Longest a sign-out waits for a token send already under way. */
        const val SIGN_OUT_SEND_WAIT_MS = 2_000L
    }
}
