package com.aamsco.awardswithfriends.ui.profile

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether a sign-out is in progress on the Profile screen.
 *
 * Kept apart from [ProfileViewModel] so it can be unit-tested without Android. That ViewModel is
 * Activity-scoped (CODE_REVIEW.md C1), so it outlives a sign-out and serves the next account. The
 * flag is therefore cleared when a sign-out ends, however it ends, and again whenever auth
 * reports signed out (CODE_REVIEW.md H9).
 *
 * The ViewModel keeps a second instance for account deletion, which also ends in a sign-out (H6).
 */
class SignOutState {
    private val _isSigningOut = MutableStateFlow(false)
    val isSigningOut: StateFlow<Boolean> = _isSigningOut.asStateFlow()

    /**
     * Runs [signOut] unless a sign-out is already in progress, in which case it returns null
     * without running it (a second tap does nothing). Clears the flag when [signOut] returns,
     * throws or is cancelled.
     *
     * @return null if ignored; success, or failure with the exception [signOut] threw.
     *   Cancellation (including a timeout's) is not caught: it is rethrown after the flag is cleared.
     */
    suspend fun run(signOut: suspend () -> Unit): Result<Unit>? {
        if (!_isSigningOut.compareAndSet(expect = false, update = true)) return null
        return try {
            signOut()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            _isSigningOut.value = false
        }
    }

    /** Call on every auth state change. Signed out always ends any sign-out in progress. */
    fun onAuthStateChanged(signedIn: Boolean) {
        if (!signedIn) _isSigningOut.value = false
    }
}
