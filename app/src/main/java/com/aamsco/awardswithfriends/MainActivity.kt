package com.aamsco.awardswithfriends

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.aamsco.awardswithfriends.data.repository.NotificationPromptStore
import com.aamsco.awardswithfriends.util.openAppNotificationSettings
import com.aamsco.awardswithfriends.data.source.CloudFunctionsDataSource
import com.aamsco.awardswithfriends.ui.components.NotificationPermissionSheet
import com.aamsco.awardswithfriends.ui.navigation.AppNavGraph
import com.aamsco.awardswithfriends.ui.theme.AwardsWithFriendsTheme
import com.aamsco.awardswithfriends.util.NotificationPromptPolicy
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var firebaseAuth: FirebaseAuth

    @Inject
    lateinit var cloudFunctionsDataSource: CloudFunctionsDataSource

    @Inject
    lateinit var notificationPromptStore: NotificationPromptStore

    private val isAuthenticated = MutableStateFlow<Boolean?>(null)
    private val showNotificationPrompt = MutableStateFlow(false)
    private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var notificationPromptJob: Job? = null

    /** shouldShowRequestPermissionRationale just before the last system request (kept across recreation). */
    private var rationaleBeforeRequest = false

    /** SystemClock.elapsedRealtime() when the last system request was launched (kept across recreation). */
    private var requestStartedAtElapsed = 0L

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            val rationaleAfter = shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
            val elapsed = SystemClock.elapsedRealtime() - requestStartedAtElapsed
            notificationPromptStore.recordDenial(
                NotificationPromptPolicy.classifyDenial(rationaleBeforeRequest, rationaleAfter, elapsed),
                System.currentTimeMillis()
            )
            // The system answered without showing its dialog, so the user's "Turn on" tap would
            // otherwise do nothing: take them to the page where they can turn it on.
            if (NotificationPromptPolicy.isSilentDenial(rationaleBeforeRequest, rationaleAfter, elapsed)) {
                openAppNotificationSettings()
            }
        }
        showNotificationPrompt.value = false
    }

    private val authStateListener = FirebaseAuth.AuthStateListener { auth ->
        val wasAuthenticated = isAuthenticated.value
        val nowAuthenticated = auth.currentUser != null
        isAuthenticated.value = nowAuthenticated

        if (nowAuthenticated && wasAuthenticated != true) {
            registerFcmToken()
            scheduleNotificationPrompt()
        } else if (!nowAuthenticated) {
            // Signed out: never leave the prompt (or a pending one) over the login screen.
            notificationPromptJob?.cancel()
            showNotificationPrompt.value = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Install splash screen before calling super.onCreate
        // Keep splash visible until auth state is determined
        installSplashScreen().setKeepOnScreenCondition { isAuthenticated.value == null }

        super.onCreate(savedInstanceState)
        rationaleBeforeRequest = savedInstanceState?.getBoolean(KEY_RATIONALE_BEFORE_REQUEST) ?: false
        requestStartedAtElapsed = savedInstanceState?.getLong(KEY_REQUEST_STARTED_AT) ?: 0L

        // Listen to auth state changes
        firebaseAuth.addAuthStateListener(authStateListener)

        enableEdgeToEdge()
        setContent {
            val authenticated by isAuthenticated.collectAsState()
            val showPrompt by showNotificationPrompt.collectAsState()

            AwardsWithFriendsTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        // Only render nav graph once auth state is known
                        authenticated?.let { isAuth ->
                            AppNavGraph(isAuthenticated = isAuth)

                            // Inside the auth `let` on purpose: never composed before auth state is known, and
                            // only for a signed-in user (the login screen never gets the prompt).
                            if (isAuth && showPrompt) {
                                NotificationPermissionSheet(
                                    onTurnOn = ::onTurnOnNotifications,
                                    onNotNow = ::onNotNowNotifications
                                )
                            }
                        }
                    }

                    if (BuildConfig.IS_DEV_ENV) {
                        DevEnvironmentBanner()
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // The system dialog can outlive a rotation; keep the snapshot for its result callback.
        outState.putBoolean(KEY_RATIONALE_BEFORE_REQUEST, rationaleBeforeRequest)
        outState.putLong(KEY_REQUEST_STARTED_AT, requestStartedAtElapsed)
    }

    override fun onResume() {
        super.onResume()
        // Only ever hides here (e.g. the user granted the permission in system Settings). It never
        // shows the prompt: the system permission dialog pauses and resumes this activity, and
        // showing on resume would re-open the prompt before the result callback has run.
        if (showNotificationPrompt.value && !shouldShowNotificationPrompt()) {
            showNotificationPrompt.value = false
        }
    }

    override fun onDestroy() {
        firebaseAuth.removeAuthStateListener(authStateListener)
        notificationPromptJob?.cancel()
        super.onDestroy()
    }

    /** Shown once per launch/sign-in, after a short delay so it doesn't fight the first screen's entrance. */
    private fun scheduleNotificationPrompt() {
        notificationPromptJob?.cancel()
        notificationPromptJob = lifecycleScope.launch {
            delay(NOTIFICATION_PROMPT_DELAY_MS)
            if (shouldShowNotificationPrompt()) showNotificationPrompt.value = true
        }
    }

    private fun shouldShowNotificationPrompt(): Boolean {
        val sdkInt = Build.VERSION.SDK_INT
        val requiresRuntimePermission = sdkInt >= Build.VERSION_CODES.TIRAMISU
        val granted = !requiresRuntimePermission ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        val rationale = requiresRuntimePermission &&
            shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
        return NotificationPromptPolicy.shouldShow(
            NotificationPromptPolicy.Input(
                sdkInt = sdkInt,
                isAuthenticated = isAuthenticated.value == true,
                isPermissionGranted = granted,
                wasPermanentlyDenied = notificationPromptStore.wasPermanentlyDenied,
                shouldShowRationale = rationale,
                lastDismissedAtMillis = notificationPromptStore.lastDismissedAtMillis,
                dismissCount = notificationPromptStore.dismissCount,
                nowMillis = System.currentTimeMillis()
            )
        )
    }

    private fun onTurnOnNotifications() {
        showNotificationPrompt.value = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Compared with the value in the result callback to tell a real denial from Back.
            rationaleBeforeRequest =
                shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
            requestStartedAtElapsed = SystemClock.elapsedRealtime()
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun onNotNowNotifications() {
        notificationPromptStore.recordDismissal(System.currentTimeMillis())
        showNotificationPrompt.value = false
    }

    private fun registerFcmToken() {
        activityScope.launch {
            try {
                // The old Profile switch could turn FCM auto-init off, and that setting persists.
                // The switch is gone (CODE_REVIEW.md M13), so restore the default here.
                FirebaseMessaging.getInstance().isAutoInitEnabled = true
                val token = FirebaseMessaging.getInstance().token.await()
                cloudFunctionsDataSource.updateFcmToken(token)
                Log.d(TAG, "FCM token registered: $token")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to register FCM token", e)
            }
        }
    }

    companion object {
        private const val TAG = "MainActivity"
        private const val NOTIFICATION_PROMPT_DELAY_MS = 1_500L
        private const val KEY_RATIONALE_BEFORE_REQUEST = "rationaleBeforeRequest"
        private const val KEY_REQUEST_STARTED_AT = "requestStartedAtElapsed"
    }
}

@Composable
private fun DevEnvironmentBanner() {
    Text(
        text = "${BuildConfig.ENVIRONMENT_LABEL} FIREBASE",
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFFFF6B00))
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        color = Color.White,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold
    )
}
