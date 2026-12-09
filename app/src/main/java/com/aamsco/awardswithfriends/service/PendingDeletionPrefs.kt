package com.aamsco.awardswithfriends.service

import android.annotation.SuppressLint
import android.content.Context
import com.aamsco.awardswithfriends.data.repository.AccountDeletion
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps the pending account deletion in SharedPreferences (CODE_REVIEW.md M43). Writes use
 * `commit()`, not `apply()`, so the block is on disk before the deletion request goes out and
 * survives the app being killed straight after.
 *
 * The file is excluded from Auto Backup and device transfer (res/xml/backup_rules.xml and
 * data_extraction_rules.xml): it describes a request made from this device.
 */
@Singleton
class PendingDeletionPrefs @Inject constructor(
    @ApplicationContext private val context: Context
) : PendingDeletionStorage {

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    override fun read(): PendingDeletion? {
        val uid = prefs.getString(KEY_UID, null) ?: return null
        if (!prefs.contains(KEY_STARTED_AT)) return null
        return PendingDeletion(uid, prefs.getLong(KEY_STARTED_AT, 0L))
    }

    // Not the KTX edit { }: it doesn't return commit()'s result, which says whether it was saved.
    @SuppressLint("UseKtx")
    override fun write(value: PendingDeletion?): Boolean {
        val editor = prefs.edit()
        if (value == null) {
            editor.remove(KEY_UID).remove(KEY_STARTED_AT)
        } else {
            editor.putString(KEY_UID, value.uid).putLong(KEY_STARTED_AT, value.startedAtMillis)
        }
        return editor.commit()
    }

    private companion object {
        const val PREFS_NAME = "pending_account_deletion"
        const val KEY_UID = "uid"
        const val KEY_STARTED_AT = "startedAtMillis"
    }
}

/**
 * Asks Firebase Auth whether [user] still exists, by reloading it. Only "user not found" counts
 * as [AccountCheck.GONE] (see [AccountDeletion.isAccountGoneErrorCode]); every other failure,
 * offline included, is [AccountCheck.UNKNOWN].
 */
suspend fun checkAccountStillExists(user: FirebaseUser): AccountCheck = try {
    user.reload().await()
    AccountCheck.EXISTS
} catch (e: CancellationException) {
    throw e
} catch (e: FirebaseAuthInvalidUserException) {
    if (AccountDeletion.isAccountGoneErrorCode(e.errorCode)) AccountCheck.GONE else AccountCheck.UNKNOWN
} catch (e: Exception) {
    AccountCheck.UNKNOWN
}
