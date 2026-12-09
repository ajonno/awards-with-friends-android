package com.aamsco.awardswithfriends.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aamsco.awardswithfriends.data.repository.UpdateState

private const val TAG = "AppUpdateGate"

/**
 * Draws the force-update / optional-update UI over the whole app.
 *
 * Place this as the last child of the root Box, above navigation and auth, so a forced
 * update covers the login screen too.
 *
 * @param dismissedMinimum the `minimumVersion` the user already tapped "Later" for this launch.
 */
@Composable
fun AppUpdateGate(
    state: UpdateState,
    dismissedMinimum: String?,
    onDismissOptional: (minimum: String) -> Unit
) {
    val context = LocalContext.current
    when (state) {
        UpdateState.UpToDate -> Unit

        is UpdateState.Optional -> {
            if (dismissedMinimum != state.minimum) {
                OptionalUpdateDialog(
                    minimumVersion = state.minimum,
                    onUpdate = {
                        onDismissOptional(state.minimum)
                        openStore(context, state.storeUrl)
                    },
                    onLater = { onDismissOptional(state.minimum) }
                )
            }
        }

        is UpdateState.Forced -> {
            ForceUpdateScreen(
                minimumVersion = state.minimum,
                onUpdate = { openStore(context, state.storeUrl) }
            )
        }
    }
}

/**
 * Full-screen, non-dismissible blocker. The Surface fills the window so touches never reach
 * the content underneath, and the BackHandler swallows back presses.
 */
@Composable
fun ForceUpdateScreen(
    minimumVersion: String,
    onUpdate: () -> Unit
) {
    BackHandler(enabled = true) { /* swallow: the only way forward is to update */ }

    // A text field behind this screen keeps its focus and keyboard when the forced state
    // arrives live: typing still reaches it and the IME's Done action can submit the form
    // (e.g. sign in from the email screen). Take focus away and hide the keyboard on entry.
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.weight(1f))

            Icon(
                imageVector = Icons.Default.SystemUpdate,
                contentDescription = null,
                modifier = Modifier.size(80.dp),
                tint = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Update required",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "This version of Awards With Friends is no longer supported. " +
                    "Please update to version $minimumVersion or newer to continue.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.weight(1f))

            Button(
                onClick = onUpdate,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "Update now",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun OptionalUpdateDialog(
    minimumVersion: String,
    onUpdate: () -> Unit,
    onLater: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onLater,
        icon = {
            Icon(
                imageVector = Icons.Default.SystemUpdate,
                contentDescription = null
            )
        },
        title = { Text("Update available") },
        text = {
            Text(
                "A newer version of Awards With Friends is available. " +
                    "Please update to version $minimumVersion or newer for the latest fixes and features."
            )
        },
        confirmButton = {
            TextButton(onClick = onUpdate) { Text("Update") }
        },
        dismissButton = {
            TextButton(onClick = onLater) { Text("Later") }
        }
    )
}

private fun openStore(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Log.e(TAG, "No activity can open store URL: $url", e)
    }
}
