package com.aamsco.awardswithfriends.data.repository

import kotlinx.coroutines.CancellationException

/**
 * The order of an in-app account deletion (CODE_REVIEW.md H6), kept apart from [AuthRepository]
 * so it can be unit-tested without Firebase.
 *
 * The `deleteAccount` callable deletes the user's data, including `users/{uid}` and its push
 * tokens, and then the Firebase Auth user itself with the Admin SDK. The app therefore never calls
 * `FirebaseUser.delete()` (which needs a recent sign-in) and never removes the push token first:
 * a deletion that fails must leave the account signed in with its token.
 */
object AccountDeletion {

    /**
     * Calls [deleteOnServer], then [signOutLocally].
     *
     * If [deleteOnServer] throws, the server may still have finished (for example, the client timed
     * out first). [accountIsGone] is then asked; if it returns true the deletion counts as done and
     * the app signs out. Otherwise, or if [accountIsGone] itself throws, the original error is
     * rethrown and the user stays signed in.
     *
     * Cancellation is rethrown at once and never signs out.
     */
    suspend fun run(
        deleteOnServer: suspend () -> Unit,
        accountIsGone: suspend () -> Boolean,
        signOutLocally: () -> Unit
    ) {
        try {
            deleteOnServer()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val gone = try {
                accountIsGone()
            } catch (check: CancellationException) {
                throw check
            } catch (_: Exception) {
                false
            }
            if (!gone) throw e
        }
        signOutLocally()
    }

    /** Firebase Auth's error code for a user that no longer exists. */
    const val USER_NOT_FOUND_ERROR_CODE = "ERROR_USER_NOT_FOUND"

    /**
     * True only for Firebase Auth's "user not found" error code, the one answer that proves the
     * account is gone. A disabled account, an expired or revoked session and every other code
     * (or none) mean the account and its data may still exist, so they must not count as a
     * finished deletion.
     */
    fun isAccountGoneErrorCode(errorCode: String?): Boolean = errorCode == USER_NOT_FOUND_ERROR_CODE
}
