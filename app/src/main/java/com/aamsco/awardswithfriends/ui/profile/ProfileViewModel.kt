package com.aamsco.awardswithfriends.ui.profile

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aamsco.awardswithfriends.data.repository.AuthRepository
import com.aamsco.awardswithfriends.data.repository.NotificationPromptStore
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val user: FirebaseUser? = null,
    val isSigningOut: Boolean = false,
    val isDeletingAccount: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val auth: FirebaseAuth,
    /** Passed to the notifications row, which shares the prompt's denial tracking. */
    val notificationPromptStore: NotificationPromptStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    private val signOutState = SignOutState()

    /** A deletion ends in a sign-out, so it uses the same kind of guard, cleared the same way. */
    private val deleteAccountState = SignOutState()

    init {
        _uiState.update {
            it.copy(user = auth.currentUser)
        }
        // This ViewModel is Activity-scoped (CODE_REVIEW.md C1), so it serves the next account
        // after a sign-out. Follow auth so it shows that account and never keeps a stale
        // "signing out" flag (H9).
        viewModelScope.launch {
            authRepository.authStateFlow.collect { user ->
                signOutState.onAuthStateChanged(signedIn = user != null)
                deleteAccountState.onAuthStateChanged(signedIn = user != null)
                _uiState.update { it.copy(user = user) }
            }
        }
        viewModelScope.launch {
            signOutState.isSigningOut.collect { signingOut ->
                _uiState.update { it.copy(isSigningOut = signingOut) }
            }
        }
        viewModelScope.launch {
            deleteAccountState.isSigningOut.collect { deleting ->
                _uiState.update { it.copy(isDeletingAccount = deleting) }
            }
        }
    }

    /**
     * Ignored while a sign-out or an account deletion is already running. Can take a few seconds
     * (token removal).
     */
    fun signOut() {
        if (deleteAccountState.isSigningOut.value) return
        viewModelScope.launch {
            signOutState.run { authRepository.signOut() }
                ?.exceptionOrNull()
                ?.let { e -> _uiState.update { it.copy(error = e.message) } }
        }
    }

    /**
     * Deletes the account and all its data, then signs out (CODE_REVIEW.md H6). Ignored while a
     * sign-out or a deletion is already running. On failure the user stays signed in and
     * [ProfileUiState.error] says so.
     */
    fun deleteAccount() {
        if (signOutState.isSigningOut.value) return
        viewModelScope.launch {
            deleteAccountState.run { authRepository.deleteAccount() }
                ?.exceptionOrNull()
                ?.let { e ->
                    Log.w(TAG, "Account deletion failed", e)
                    _uiState.update { it.copy(error = DELETE_FAILED_MESSAGE) }
                }
        }
    }

    fun getProviderDisplayName(): String {
        // Skip "firebase" provider and find the actual sign-in provider
        val providerId = auth.currentUser?.providerData
            ?.map { it.providerId }
            ?.firstOrNull { it != "firebase" }
        return when (providerId) {
            "google.com" -> "Google"
            "apple.com" -> "Apple"
            "password" -> "Email"
            else -> providerId ?: "Unknown"
        }
    }

    fun getAppVersion(context: Context): String {
        return try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            packageInfo.versionName ?: "1.0"
        } catch (e: Exception) {
            "1.0"
        }
    }

    fun getBuildNumber(context: Context): String {
        return try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            @Suppress("DEPRECATION")
            packageInfo.versionCode.toString()
        } catch (e: Exception) {
            "1"
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    private companion object {
        const val TAG = "ProfileViewModel"
        const val DELETE_FAILED_MESSAGE =
            "Couldn't delete your account. Check your connection and try again."
    }
}
