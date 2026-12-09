package com.aamsco.awardswithfriends.data.repository

import android.util.Log
import com.aamsco.awardswithfriends.BuildConfig
import com.aamsco.awardswithfriends.util.AppVersionComparator
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Result of comparing the running build against the admin-configured minimum version. */
sealed interface UpdateState {
    data object UpToDate : UpdateState

    /** Older than the minimum, but the admin has not ticked "Force update": show a dismissible prompt. */
    data class Optional(val minimum: String, val storeUrl: String) : UpdateState

    /** Older than the minimum and "Force update" is ticked: block the whole app. */
    data class Forced(val minimum: String, val storeUrl: String) : UpdateState
}

/**
 * Listens to `config/appVersions` for the app's whole lifetime and exposes the resulting
 * [UpdateState]. Started once from the Application so a forced update takes effect within
 * seconds, including for an app already in the foreground and before the login screen.
 *
 * The document is readable without authentication (see firestore.rules in the web repo).
 * On a listener error, or while offline, the last known state is kept.
 */
@Singleton
class AppVersionGateRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private val currentVersion: String = AppVersionComparator.stripSuffix(BuildConfig.VERSION_NAME)

    private val _state = MutableStateFlow<UpdateState>(UpdateState.UpToDate)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    /**
     * The `minimumVersion` the user tapped "Later" for during this process lifetime.
     * Lives here (not in the Activity) so it survives configuration changes and shows the
     * optional prompt at most once per launch per minimum.
     */
    private val _dismissedMinimum = MutableStateFlow<String?>(null)
    val dismissedMinimum: StateFlow<String?> = _dismissedMinimum.asStateFlow()

    private var registration: ListenerRegistration? = null
    private var authListenerAttached = false

    /**
     * Idempotent. Attaches the snapshot listener and keeps it for the life of the process.
     *
     * Firestore tears a listener down permanently after PERMISSION_DENIED, which happens on
     * builds that start before the public-read rule for this document is deployed. In that case
     * the listener is re-attached on the next auth state change (e.g. sign-in), when the
     * authenticated `config/{docId}` rule applies.
     */
    fun start() {
        if (!authListenerAttached) {
            authListenerAttached = true
            auth.addAuthStateListener { attachListener() }
        }
        attachListener()
    }

    private fun attachListener() {
        if (registration != null) return
        registration = firestore.collection("config")
            .document("appVersions")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    // Keep the last known state: never lock users out because of a transient error.
                    Log.w(TAG, "appVersions listener error; keeping last known state", error)
                    if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        // Firestore has already stopped this listener; allow a later re-attach.
                        registration?.remove()
                        registration = null
                    }
                    return@addSnapshotListener
                }
                _state.value = resolve(
                    currentVersion = currentVersion,
                    platformConfig = snapshot?.get(PLATFORM_KEY) as? Map<*, *>,
                    fallbackStoreUrl = FALLBACK_STORE_URL
                )
            }
    }

    fun dismissOptional(minimum: String) {
        _dismissedMinimum.value = minimum
    }

    companion object {
        private const val TAG = "AppVersionGate"
        private const val PLATFORM_KEY = "android"

        /** Production Play Store listing, used when the admin leaves `storeUrl` empty. */
        const val FALLBACK_STORE_URL =
            "https://play.google.com/store/apps/details?id=com.aamsco.awardswithfriends"

        /**
         * Pure mapping from the `android` map of `config/appVersions` to an [UpdateState].
         * Missing map, missing/blank `minimumVersion`, or an unparsable version => [UpdateState.UpToDate].
         */
        fun resolve(
            currentVersion: String,
            platformConfig: Map<*, *>?,
            fallbackStoreUrl: String = FALLBACK_STORE_URL
        ): UpdateState {
            val minimum = (platformConfig?.get("minimumVersion") as? String)?.trim()
            if (minimum.isNullOrEmpty()) return UpdateState.UpToDate
            if (!AppVersionComparator.isOlder(currentVersion, minimum)) return UpdateState.UpToDate

            val force = platformConfig["forceUpdate"] as? Boolean ?: false
            val storeUrl = (platformConfig["storeUrl"] as? String)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: fallbackStoreUrl

            return if (force) {
                UpdateState.Forced(minimum, storeUrl)
            } else {
                UpdateState.Optional(minimum, storeUrl)
            }
        }
    }
}
