package com.aamsco.awardswithfriends.service

import com.aamsco.awardswithfriends.util.retryWithDelays
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * An account deletion of [uid] that was started at [startedAtMillis] (wall clock, so it means
 * something after a restart) and is not yet known to have finished.
 */
data class PendingDeletion(val uid: String, val startedAtMillis: Long)

/** Keeps the [PendingDeletion] across process deaths. */
interface PendingDeletionStorage {
    fun read(): PendingDeletion?

    /** Stores [value], or clears it when null. Returns false if it could not be saved to disk. */
    fun write(value: PendingDeletion?): Boolean
}

/**
 * Decides whether this device may send its push token to an account (CODE_REVIEW.md M43, L55).
 *
 * Sending is blocked for an account while:
 * - its deletion is pending. That is persisted, so it holds after a process death: the server
 *   can finish a deletion the app never heard back from, and a token sent then would make
 *   `updateFcmToken` re-create the deleted user's profile;
 * - it is signing out, so a retry can't put the token back after `removeFcmToken`.
 *
 * Every send runs inside one lock and cannot be cancelled once started, because cancelling would
 * not recall a request already on the wire. Starting a deletion or a sign-out therefore waits
 * (briefly) for a send in progress to finish before going on.
 */
class TokenRegistrationGuard(private val storage: PendingDeletionStorage) {

    private val sendLock = Mutex()
    private val storageLock = Any()

    @Volatile
    private var signingOutUid: String? = null

    /** True if nothing may be sent to [uid]'s account now. Other accounts are not affected. */
    fun isBlocked(uid: String): Boolean =
        signingOutUid == uid || storage.read()?.uid == uid

    /** The deletion that is pending, if any. */
    fun pendingDeletion(): PendingDeletion? = storage.read()

    /**
     * Runs [send] only if [isCurrentAccount] is true and [uid] is not blocked, holding the send
     * lock until it finishes. Once [send] starts it runs to the end even if the caller is
     * cancelled. Returns true if it ran, false if it was skipped; rethrows a failure of [send].
     */
    suspend fun sendIfAllowed(
        uid: String,
        isCurrentAccount: () -> Boolean,
        send: suspend () -> Unit
    ): Boolean = sendLock.withLock {
        if (!isCurrentAccount() || isBlocked(uid)) return@withLock false
        withContext(NonCancellable) { send() }
        true
    }

    /**
     * Blocks sending to [uid] until the deletion is resolved, saved to disk first, then waits up
     * to [maxWaitMillis] for a send that is already running. Throws [IllegalStateException] if the
     * block could not be saved; the deletion must then not start.
     */
    suspend fun beginDeletion(uid: String, nowMillis: Long, maxWaitMillis: Long) {
        val saved = synchronized(storageLock) { storage.write(PendingDeletion(uid, nowMillis)) }
        check(saved) { "Couldn't save the pending account deletion" }
        waitForSendInProgress(maxWaitMillis)
    }

    /** Clears the pending deletion, whatever it is. Use once the account is known to be gone. */
    fun endDeletion() {
        synchronized(storageLock) { storage.write(null) }
    }

    /**
     * Clears the pending deletion only if it is still [expected], so a newer deletion started in
     * the meantime stays blocked. Returns true if it was cleared.
     */
    fun endDeletionIfUnchanged(expected: PendingDeletion): Boolean = synchronized(storageLock) {
        if (storage.read() != expected) return@synchronized false
        storage.write(null)
        true
    }

    /**
     * Restarts the waiting time of [expected] from [nowMillis] (used when the clock went back), if
     * it is still the pending deletion. Returns the deletion now stored.
     */
    fun restartDeletionWindow(expected: PendingDeletion, nowMillis: Long): PendingDeletion? =
        synchronized(storageLock) {
            val current = storage.read()
            if (current != expected) return@synchronized current
            val restarted = expected.copy(startedAtMillis = nowMillis)
            storage.write(restarted)
            restarted
        }

    /**
     * Blocks sending to [uid] for a sign-out (in memory only), then waits up to [maxWaitMillis]
     * for a send that is already running.
     */
    suspend fun beginSignOut(uid: String, maxWaitMillis: Long) {
        signingOutUid = uid
        waitForSendInProgress(maxWaitMillis)
    }

    /** Ends the sign-out block. */
    fun endSignOut() {
        signingOutUid = null
    }

    private suspend fun waitForSendInProgress(maxWaitMillis: Long) {
        withTimeoutOrNull(maxWaitMillis) { sendLock.withLock { } }
    }
}

/**
 * Sends a token to [uid]'s account through [guard]. Fetches it with [fetchToken], sends it with
 * [send], and retries after each of [delaysMs] (waiting with [sleep]) while [uid] is still the
 * signed-in account ([currentUid]) and not blocked. Production passes `{ delay(it) }` as [sleep];
 * there is no default because suspend-lambda defaults crashed the compiler (see RetryWithDelays).
 *
 * Returns true once sent, or false when it was skipped: signed out, another account, or blocked
 * (before an attempt or while waiting to retry). Throws the last failure if every attempt failed.
 */
suspend fun registerTokenGuarded(
    uid: String,
    currentUid: () -> String?,
    guard: TokenRegistrationGuard,
    delaysMs: List<Long>,
    sleep: suspend (Long) -> Unit,
    fetchToken: suspend () -> String,
    send: suspend (String) -> Unit
): Boolean {
    val stillAllowed = { currentUid() == uid && !guard.isBlocked(uid) }
    if (!stillAllowed()) return false
    return retryWithDelays(delaysMs, shouldRetry = stillAllowed, sleep = sleep) {
        val token = fetchToken()
        guard.sendIfAllowed(uid, isCurrentAccount = { currentUid() == uid }) { send(token) }
    }
}
