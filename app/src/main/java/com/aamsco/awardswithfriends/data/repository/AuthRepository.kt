package com.aamsco.awardswithfriends.data.repository

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.aamsco.awardswithfriends.data.model.User
import com.aamsco.awardswithfriends.data.source.CloudFunctionsDataSource
import com.aamsco.awardswithfriends.data.source.FirestoreDataSource
import com.aamsco.awardswithfriends.service.AccountCheck
import com.aamsco.awardswithfriends.service.PushTokenManager
import com.aamsco.awardswithfriends.service.checkAccountStillExists
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val firestoreDataSource: FirestoreDataSource,
    private val cloudFunctionsDataSource: CloudFunctionsDataSource,
    private val pushTokenManager: PushTokenManager,
    @ApplicationContext private val context: Context
) {
    val currentUser: FirebaseUser?
        get() = auth.currentUser

    val isAuthenticated: Boolean
        get() = auth.currentUser != null

    val authStateFlow: Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    fun currentUserFlow(): Flow<User?> {
        val uid = currentUser?.uid ?: return callbackFlow { trySend(null); awaitClose() }
        return firestoreDataSource.userFlow(uid)
    }

    // ==================== Google Sign-In ====================

    suspend fun signInWithGoogle(activityContext: Context): FirebaseUser {
        val credentialManager = CredentialManager.create(activityContext)

        // Get your web client ID from google-services.json or Firebase console
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(getWebClientId())
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val result = credentialManager.getCredential(activityContext, request)
        val credential = result.credential

        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(
                googleIdTokenCredential.idToken,
                null
            )
            val authResult = auth.signInWithCredential(firebaseCredential).await()
            val user = authResult.user ?: throw Exception("Sign in failed")

            saveProfileThenRegisterToken(user)

            return user
        } else {
            throw Exception("Invalid credential type")
        }
    }

    // ==================== Email/Password ====================

    suspend fun signInWithEmail(email: String, password: String): FirebaseUser {
        val result = auth.signInWithEmailAndPassword(email, password).await()
        return result.user ?: throw Exception("Sign in failed")
    }

    suspend fun signUpWithEmail(email: String, password: String): FirebaseUser {
        val result = auth.createUserWithEmailAndPassword(email, password).await()
        val user = result.user ?: throw Exception("Sign up failed")

        saveProfileThenRegisterToken(user)

        return user
    }

    // ==================== Sign Out & Delete ====================

    suspend fun signOut() {
        // No token may be sent to this account from now on, and a send already under way is
        // waited for, so a registration retry can't put the token back after it is removed
        // (CODE_REVIEW.md L55).
        val uid = auth.currentUser?.uid
        if (uid != null) pushTokenManager.beginSignOut(uid)
        try {
            // Detach this device's push token while still signed in, so this account's
            // notifications stop arriving here. Never throws and gives up after a few seconds.
            val removed = pushTokenManager.removeTokenFromAccount()
            auth.signOut()
            // Only when the server could not remove it: retiring the token makes sends to it fail,
            // and the backend then drops it. A token that was removed is kept for the next account.
            if (!removed) {
                pushTokenManager.retireToken()
            }
        } finally {
            pushTokenManager.endSignOut()
        }
    }

    /**
     * Deletes the signed-in account and all its data on the server, then signs out locally
     * (CODE_REVIEW.md H6). The `deleteAccount` callable deletes the Firebase Auth user with the
     * Admin SDK, so no recent sign-in is needed. Throws if the deletion failed; the user then
     * stays signed in, with their push token. See [AccountDeletion].
     *
     * Before the request goes out, a pending-deletion block is saved to disk (CODE_REVIEW.md
     * M43). The server finishes a deletion even if the app is killed or loses the answer; without
     * the block, the next launch would send the push token and `updateFcmToken` would re-create
     * the deleted profile. If the outcome is unclear here, the block stays and is settled in the
     * background (and at the next launch): sign out if the account is gone, send the token again
     * if it still exists after the deletion could have finished.
     */
    suspend fun deleteAccount() {
        val uid = auth.currentUser?.uid ?: throw IllegalStateException("Not signed in")
        pushTokenManager.beginAccountDeletion(uid)
        var finished = false
        try {
            AccountDeletion.run(
                deleteOnServer = { cloudFunctionsDataSource.deleteAccount() },
                accountIsGone = { isCurrentAccountGone() },
                signOutLocally = {
                    auth.signOut()
                    pushTokenManager.endAccountDeletion()
                }
            )
            finished = true
        } finally {
            // Failed or cancelled: settle the pending deletion in the background (its scope
            // outlives this caller's). It sends the token again only if the account still exists.
            if (!finished) pushTokenManager.registerCurrentTokenInBackground()
        }
    }

    // ==================== Helpers ====================

    /**
     * True if the server no longer has the signed-in Auth user. Only Firebase's "user not found"
     * counts: a disabled account or a revoked or expired session may still have all its data
     * (see [AccountDeletion.isAccountGoneErrorCode]). Offline or any other unclear answer counts
     * as not gone.
     *
     * If nobody is signed in any more, the SDK has already signed the user out after an auth
     * error. That counts as gone, because the app is signed out either way and an error shown
     * then would sit on a Profile screen nobody can see.
     */
    private suspend fun isCurrentAccountGone(): Boolean {
        val user = auth.currentUser ?: return true
        return checkAccountStillExists(user) == AccountCheck.GONE
    }

    /**
     * After a sign-up or Google sign-in: fill in the profile, then send this device's push token.
     *
     * The token is sent after the profile write so that `users/{uid}` exists by then: a backend
     * whose `updateFcmToken` only updates fails on a missing document (CODE_REVIEW.md M23).
     * MainActivity's auth listener also sends it as soon as auth changes; both are safe, because the
     * profile write is a merge that never touches `fcmTokens`.
     *
     * A failed profile write does not fail the sign-in. The user is already signed in by then, and
     * the backend's `onUserCreated` and `updateFcmToken` create the document if it is missing.
     */
    private suspend fun saveProfileThenRegisterToken(user: FirebaseUser) {
        try {
            writeUserProfile(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to write user profile", e)
        }
        pushTokenManager.registerCurrentTokenInBackground()
    }

    /**
     * Fills in missing profile fields in `users/{uid}` with one merge write (CODE_REVIEW.md M12,
     * M23). It never writes `fcmTokens` and never replaces a stored display name or photo. See
     * [UserProfileFields].
     *
     * It reads from the server, then merges with no precondition. It is not a transaction: on a
     * new account the backend (`onUserCreated`, `updateFcmToken`) can create the document between
     * the read and the write, and the rules then refuse a transaction's `exists: false` write with
     * PERMISSION_DENIED, which the SDK does not retry. A plain merge passes the rules both as a
     * create and as an update that leaves `fcmTokens` alone. The read must come from the server: a
     * cached "missing" would fill in a default name over an edited one.
     *
     * The write is waited for at most [PROFILE_WRITE_TIMEOUT_MS], so a dropped connection can't
     * hold up sign-in. The SDK keeps the write and sends it once the connection is back.
     */
    private suspend fun writeUserProfile(user: FirebaseUser) {
        val userDoc = firestore.collection("users").document(user.uid)
        val snapshot = userDoc.get(Source.SERVER).await()
        val data = HashMap<String, Any>(
            UserProfileFields.fieldsToWrite(
                stored = snapshot.data,
                uid = user.uid,
                email = user.email,
                authDisplayName = user.displayName,
                photoUrl = user.photoUrl?.toString()
            )
        )
        // Server time, not the device clock. If the backend created the document between the
        // read and this write, createdAt moves by about the gap between them (a second or so).
        if (!snapshot.exists()) data["createdAt"] = FieldValue.serverTimestamp()
        data["updatedAt"] = FieldValue.serverTimestamp()
        val confirmed = withTimeoutOrNull(PROFILE_WRITE_TIMEOUT_MS) {
            userDoc.set(data, SetOptions.merge()).await()
            true
        }
        if (confirmed == null) {
            Log.w(TAG, "Profile write not confirmed in time; it will be sent when the connection is back")
        }
    }

    private fun getWebClientId(): String {
        // This should come from your google-services.json
        // You can also store it in BuildConfig or resources
        return context.getString(
            context.resources.getIdentifier(
                "default_web_client_id",
                "string",
                context.packageName
            )
        )
    }

    private companion object {
        const val TAG = "AuthRepository"
        const val PROFILE_WRITE_TIMEOUT_MS = 10_000L
    }
}
