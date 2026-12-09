package com.aamsco.awardswithfriends.service

/** What Firebase Auth says about the signed-in account. */
enum class AccountCheck {
    /** The account still exists. */
    EXISTS,

    /** Firebase Auth answered "user not found". */
    GONE,

    /** No clear answer: offline, a timeout, a disabled account or another error. */
    UNKNOWN
}

enum class PendingDeletionDecision {
    /** The deletion is over or not this account's: clear it and allow sending. */
    CLEAR,

    /** The account was deleted: sign out on this device only, then clear it. */
    SIGN_OUT_AND_CLEAR,

    /** Can't tell yet: keep blocking and check again later. */
    KEEP_BLOCKED
}

enum class ResolveResult {
    /** No deletion is pending for the signed-in account; sending may go ahead. */
    ALLOW,

    /** The account was gone and the device has been signed out. */
    SIGNED_OUT,

    /** Still pending; sending stays blocked until a later check. */
    STILL_PENDING
}

/** How a pending account deletion is settled (CODE_REVIEW.md M43). */
object PendingDeletionPolicy {

    /**
     * How long after it started a deletion may still be running on the server, so an account
     * that still exists is not yet proof that the deletion failed. The worst case is the guard's
     * wait for a send in progress (10 s), then the client's 70 s callable timeout, while the
     * server's `deleteAccount` runs for up to its 60 s default timeout; that is over two minutes.
     * Five minutes leaves room for a slow start and a later raised server timeout.
     */
    const val STILL_RUNNING_WINDOW_MS = 5 * 60_000L

    /**
     * Waits between checks while a deletion stays unresolved. They add up to 330 s, longer than
     * [STILL_RUNNING_WINDOW_MS], so one round can always clear a deletion that failed.
     */
    val RECHECK_DELAYS_MS = listOf(5_000L, 10_000L, 15_000L, 30_000L, 30_000L, 60_000L, 60_000L, 60_000L, 60_000L)

    /**
     * Decides what to do with [pending] when [currentUid] is signed in (or nobody is), at
     * [nowMillis], given [check] for the signed-in account. [check] is ignored unless
     * [currentUid] is the account being deleted.
     *
     * A clock that reads earlier than the start counts as inside the window, so it never clears
     * the deletion early.
     */
    fun decide(
        pending: PendingDeletion,
        currentUid: String?,
        nowMillis: Long,
        check: AccountCheck
    ): PendingDeletionDecision {
        if (currentUid == null || currentUid != pending.uid) return PendingDeletionDecision.CLEAR
        return when (check) {
            AccountCheck.GONE -> PendingDeletionDecision.SIGN_OUT_AND_CLEAR
            AccountCheck.UNKNOWN -> PendingDeletionDecision.KEEP_BLOCKED
            AccountCheck.EXISTS -> {
                val elapsed = nowMillis - pending.startedAtMillis
                if (elapsed >= STILL_RUNNING_WINDOW_MS) {
                    PendingDeletionDecision.CLEAR
                } else {
                    PendingDeletionDecision.KEEP_BLOCKED
                }
            }
        }
    }

    /**
     * One check of the pending deletion in [guard], if any.
     *
     * [checkAccount] is called only when the signed-in account is the one being deleted.
     * [signOutLocally] must only sign out on this device: it must not remove or retire the push
     * token. If the clock reads earlier than the start, the waiting time restarts from now.
     * [log] gets one line per decision.
     */
    suspend fun resolveOnce(
        guard: TokenRegistrationGuard,
        currentUid: () -> String?,
        nowMillis: () -> Long,
        checkAccount: suspend () -> AccountCheck,
        signOutLocally: () -> Unit,
        log: (String) -> Unit = {}
    ): ResolveResult {
        var pending = guard.pendingDeletion() ?: return ResolveResult.ALLOW
        val uid = currentUid()
        val now = nowMillis()
        if (uid == pending.uid && now < pending.startedAtMillis) {
            log("Pending deletion: clock is behind its start, restarting the wait")
            pending = guard.restartDeletionWindow(pending, now) ?: return ResolveResult.ALLOW
        }
        val check = if (uid != null && uid == pending.uid) checkAccount() else AccountCheck.EXISTS
        return when (decide(pending, uid, now, check)) {
            PendingDeletionDecision.CLEAR -> {
                log("Pending deletion cleared (account $check, or not the signed-in account)")
                guard.endDeletionIfUnchanged(pending)
                if (guard.pendingDeletion()?.uid == uid && uid != null) {
                    ResolveResult.STILL_PENDING
                } else {
                    ResolveResult.ALLOW
                }
            }
            PendingDeletionDecision.SIGN_OUT_AND_CLEAR -> {
                log("Pending deletion finished on the server: signing out on this device")
                signOutLocally()
                guard.endDeletionIfUnchanged(pending)
                ResolveResult.SIGNED_OUT
            }
            PendingDeletionDecision.KEEP_BLOCKED -> {
                log("Pending deletion not settled yet (account $check): sending stays blocked")
                ResolveResult.STILL_PENDING
            }
        }
    }

    /**
     * [resolveOnce], then again after each of [delaysMs] (waiting with [sleep]) while it stays
     * [ResolveResult.STILL_PENDING]. Returns the last result. Production passes [RECHECK_DELAYS_MS].
     */
    suspend fun resolve(
        guard: TokenRegistrationGuard,
        currentUid: () -> String?,
        nowMillis: () -> Long,
        checkAccount: suspend () -> AccountCheck,
        signOutLocally: () -> Unit,
        delaysMs: List<Long>,
        sleep: suspend (Long) -> Unit,
        log: (String) -> Unit = {}
    ): ResolveResult {
        var result = resolveOnce(guard, currentUid, nowMillis, checkAccount, signOutLocally, log)
        for (wait in delaysMs) {
            if (result != ResolveResult.STILL_PENDING) break
            sleep(wait)
            result = resolveOnce(guard, currentUid, nowMillis, checkAccount, signOutLocally, log)
        }
        return result
    }
}
