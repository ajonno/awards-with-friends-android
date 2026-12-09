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
     * Calls [blockTokenSends], then [deleteOnServer], then [signOutLocally], then [endTokenBlock].
     *
     * [blockTokenSends] must save the pending-deletion block (CODE_REVIEW.md M43) before the
     * request goes out: the server finishes a deletion even if the app is killed or loses the
     * answer, and a token sent afterwards would re-create the deleted profile. If it throws, the
     * server is never asked.
     *
     * If [deleteOnServer] throws, the server may still have finished (for example, the client timed
     * out first). [accountIsGone] is then asked; if it returns true the deletion counts as done and
     * the app signs out. Otherwise, or if [accountIsGone] itself throws, the original error is
     * rethrown and the user stays signed in.
     *
     * The block ends only after the local sign-out. Whenever this does not finish normally
     * (an error, or cancellation, which is rethrown at once and never signs out), the block is
     * kept and [settleLater] is called, to settle it in the background.
     */
    suspend fun run(
        blockTokenSends: suspend () -> Unit,
        deleteOnServer: suspend () -> Unit,
        accountIsGone: suspend () -> Boolean,
        signOutLocally: () -> Unit,
        endTokenBlock: () -> Unit,
        settleLater: () -> Unit
    ) {
        var finished = false
        try {
            blockTokenSends()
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
            endTokenBlock()
            finished = true
        } finally {
            if (!finished) settleLater()
        }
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
