package com.aamsco.awardswithfriends

import android.Manifest
import android.content.Intent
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.aamsco.awardswithfriends.data.repository.AppVersionGateRepository
import com.aamsco.awardswithfriends.data.repository.NotificationPromptStore
import com.aamsco.awardswithfriends.data.repository.UpdateState
import com.aamsco.awardswithfriends.service.PushTokenManager
import com.aamsco.awardswithfriends.ui.components.AppUpdateGate
import com.aamsco.awardswithfriends.ui.components.NotificationPermissionSheet
import com.aamsco.awardswithfriends.util.openAppNotificationSettings
import com.aamsco.awardswithfriends.ui.navigation.AppNavGraph
import com.aamsco.awardswithfriends.ui.navigation.PushRoute
import com.aamsco.awardswithfriends.ui.theme.AwardsWithFriendsTheme
import com.aamsco.awardswithfriends.util.NotificationPromptPolicy
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var firebaseAuth: FirebaseAuth

    @Inject
    lateinit var pushTokenManager: PushTokenManager

    @Inject
    lateinit var notificationPromptStore: NotificationPromptStore

    @Inject
    lateinit var appVersionGateRepository: AppVersionGateRepository

    private val isAuthenticated = MutableStateFlow<Boolean?>(null)
    private val showNotificationPrompt = MutableStateFlow(false)
    private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var notificationPromptJob: Job? = null

    /** shouldShowRequestPermissionRationale just before the last system request (kept across recreation). */
    private var rationaleBeforeRequest = false

    /** SystemClock.elapsedRealtime() when the last system request was launched (kept across recreation). */
    private var requestStartedAtElapsed = 0L

    /** Route from a tapped notification, held until the nav graph opens it. */
    private val pendingPushRoute = MutableStateFlow<PushRoute?>(null)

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

        // Only on a fresh launch: after a rotation the same intent comes back, and its
        // notification has already been opened.
        if (savedInstanceState == null) {
            pendingPushRoute.value = PushRoute.fromExtras(intent?.extras)
        }

        // Listen to auth state changes
        firebaseAuth.addAuthStateListener(authStateListener)

        // The notification prompt never shares the screen with the update gate. While the gate is
        // up, any pending or showing prompt is dropped. When it clears, the prompt is scheduled
        // again and goes through the normal rules (delay, snooze, dismissal cap).
        lifecycleScope.launch {
            var gateWasShowing = false
            combine(appVersionGateRepository.state, appVersionGateRepository.dismissedMinimum) { _, _ ->
                isUpdateGateShowing()
            }.distinctUntilChanged().collect { gateShowing ->
                if (gateShowing) {
                    notificationPromptJob?.cancel()
                    showNotificationPrompt.value = false
                } else if (gateWasShowing && isAuthenticated.value == true) {
                    scheduleNotificationPrompt()
                }
                gateWasShowing = gateShowing
            }
        }

        enableEdgeToEdge()
        setContent {
            val authenticated by isAuthenticated.collectAsState()
            val showPrompt by showNotificationPrompt.collectAsState()
            val pushRoute by pendingPushRoute.collectAsState()
            val updateState by appVersionGateRepository.state.collectAsStateWithLifecycle()
            val dismissedMinimum by appVersionGateRepository.dismissedMinimum.collectAsStateWithLifecycle()

            val isForced = updateState is UpdateState.Forced

            AwardsWithFriendsTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        // Only render nav graph once auth state is known, and never while a forced
                        // update is showing: content left composed behind the blocker still takes
                        // focus from Tab / D-pad traversal, so typed text and the IME action reach
                        // its text fields (verified: a sign-in could be submitted behind it).
                        // When the block lifts the graph is recreated at its start destination.
                        // A notification tapped while forced stays in pendingPushRoute and is
                        // opened by the recreated graph, as long as this Activity instance
                        // survives: pendingPushRoute is not saved, so a rotation or process death
                        // while forced drops it (CODE_REVIEW.md L23).
                        authenticated?.takeUnless { isForced }?.let { isAuth ->
                            AppNavGraph(
                                isAuthenticated = isAuth,
                                pushRoute = pushRoute,
                                onPushRouteHandled = { pendingPushRoute.value = null }
                            )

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

                    // Last child so it draws above navigation, auth and the dev banner.
                    // Forced => full-screen blocker; Optional => once-per-launch dialog.
                    AppUpdateGate(
                        state = updateState,
                        dismissedMinimum = dismissedMinimum,
                        onDismissOptional = appVersionGateRepository::dismissOptional
                    )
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // A notification tapped while the app is already running (launchMode singleTop)
        PushRoute.fromExtras(intent.extras)?.let { pendingPushRoute.value = it }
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

    /** True while the forced-update blocker, or an optional-update dialog not yet dismissed, is on screen. */
    private fun isUpdateGateShowing(): Boolean = when (val state = appVersionGateRepository.state.value) {
        is UpdateState.Forced -> true
        is UpdateState.Optional -> appVersionGateRepository.dismissedMinimum.value != state.minimum
        UpdateState.UpToDate -> false
    }

    private fun shouldShowNotificationPrompt(): Boolean {
        if (isUpdateGateShowing()) return false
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
                // Also turns FCM auto-init back on: the old Profile switch could persist it as
                // off, and that switch is gone (CODE_REVIEW.md M13).
                pushTokenManager.registerCurrentToken()
                Log.d(TAG, "FCM token registered")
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
