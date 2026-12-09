package com.aamsco.awardswithfriends.ui.profile

import android.content.Context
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
                _uiState.update { it.copy(user = user) }
            }
        }
        viewModelScope.launch {
            signOutState.isSigningOut.collect { signingOut ->
                _uiState.update { it.copy(isSigningOut = signingOut) }
            }
        }
    }

    /** Ignored while a sign-out is already running. Can take a few seconds (token removal). */
    fun signOut() {
        viewModelScope.launch {
            signOutState.run { authRepository.signOut() }
                ?.exceptionOrNull()
                ?.let { e -> _uiState.update { it.copy(error = e.message) } }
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
}
