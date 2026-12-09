package com.aamsco.awardswithfriends.ui.components

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.aamsco.awardswithfriends.data.repository.NotificationPromptStore
import com.aamsco.awardswithfriends.ui.theme.AwardsWithFriendsTheme
import com.aamsco.awardswithfriends.util.NotificationPromptPolicy
import com.aamsco.awardswithfriends.util.NotificationPromptPolicy.SettingsRowState
import com.aamsco.awardswithfriends.util.openAppNotificationSettings

/**
 * Profile notifications row. It sits in the Profile "App" card, above the Version row.
 *
 * The row shows one of three states from [NotificationPromptPolicy.settingsRowState]:
 * - [SettingsRowState.ON]: title "Notifications", value "On". A tap opens the app's notification
 *   settings.
 * - [SettingsRowState.TURN_ON]: title "Turn on notifications" and no value. A tap runs the real
 *   POST_NOTIFICATIONS request directly. This ignores the prompt sheet's snooze and dismissal
 *   limit, because the user asked for it. The result is recorded with
 *   [NotificationPromptStore.recordDenial], the same as the prompt sheet. A silent denial (the
 *   system answered without showing its dialog, see [NotificationPromptPolicy.isSilentDenial])
 *   opens the app's notification settings, because asking again would do nothing.
 * - [SettingsRowState.OFF]: title "Notifications", value "Off", and a hint line. A tap opens the
 *   app's notification settings.
 *
 * The state is re-read on every ON_RESUME and after each permission result, so it reflects
 * changes made in the system Settings app.
 */
@Composable
fun NotificationSettingsRow(
    store: NotificationPromptStore,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    var state by remember { mutableStateOf(readSettingsRowState(context, activity, store)) }
    fun refresh() {
        state = readSettingsRowState(context, activity, store)
    }

    LifecycleResumeEffect(Unit) {
        refresh()
        onPauseOrDispose { }
    }

    var rationaleBefore by rememberSaveable { mutableStateOf(false) }
    var requestStartedAt by rememberSaveable { mutableLongStateOf(0L) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            val rationaleAfter = activity?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.POST_NOTIFICATIONS)
            } ?: false
            val elapsed = SystemClock.elapsedRealtime() - requestStartedAt
            store.recordDenial(
                NotificationPromptPolicy.classifyDenial(rationaleBefore, rationaleAfter, elapsed),
                System.currentTimeMillis()
            )
            if (NotificationPromptPolicy.isSilentDenial(rationaleBefore, rationaleAfter, elapsed)) {
                context.openAppNotificationSettings()
            }
        }
        refresh()
    }

    val onClick: () -> Unit = {
        when (state) {
            SettingsRowState.TURN_ON -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    rationaleBefore = activity?.let {
                        ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.POST_NOTIFICATIONS)
                    } ?: false
                    requestStartedAt = SystemClock.elapsedRealtime()
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    context.openAppNotificationSettings()
                }
            }
            SettingsRowState.ON, SettingsRowState.OFF -> context.openAppNotificationSettings()
        }
    }

    NotificationSettingsRowContent(
        state = state,
        onClick = onClick,
        modifier = modifier
    )
}

/**
 * Stateless body of the Profile notifications row, so it can be previewed without a store.
 * No card and no outer padding: the Profile card supplies both.
 */
@Composable
fun NotificationSettingsRowContent(
    state: NotificationPromptPolicy.SettingsRowState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isTurnOn = state == SettingsRowState.TURN_ON
    val onClickLabel = if (isTurnOn) "Turn on notifications" else "Open notification settings"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isTurnOn) "Turn on notifications" else "Notifications",
                style = MaterialTheme.typography.bodyMedium,
                color = if (isTurnOn) MaterialTheme.colorScheme.primary else Color.Unspecified,
                fontWeight = if (isTurnOn) FontWeight.Medium else null,
                modifier = Modifier.weight(1f)
            )
            if (!isTurnOn) {
                Spacer(Modifier.width(16.dp))
                Text(
                    text = if (state == SettingsRowState.ON) "On" else "Off",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (state == SettingsRowState.OFF) {
            Text(
                text = "Turned off in Settings. Tap to change.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
    }
}

/** Walks the ContextWrapper chain to the hosting Activity, or returns null if there is none. */
private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun readSettingsRowState(
    context: Context,
    activity: Activity?,
    store: NotificationPromptStore
): NotificationPromptPolicy.SettingsRowState {
    val sdkInt = Build.VERSION.SDK_INT
    val granted = sdkInt < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    val rationale = sdkInt >= Build.VERSION_CODES.TIRAMISU && activity != null &&
        ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
    return NotificationPromptPolicy.settingsRowState(
        sdkInt = sdkInt,
        appNotificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled(),
        isPermissionGranted = granted,
        wasPermanentlyDenied = store.wasPermanentlyDenied,
        shouldShowRationale = rationale
    )
}

@Composable
private fun RowStatesPreview() {
    Surface {
        Column(Modifier.padding(16.dp)) {
            NotificationSettingsRowContent(state = SettingsRowState.ON, onClick = {})
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            NotificationSettingsRowContent(state = SettingsRowState.TURN_ON, onClick = {})
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            NotificationSettingsRowContent(state = SettingsRowState.OFF, onClick = {})
        }
    }
}

@Preview(name = "Row states", showBackground = true)
@Composable
private fun NotificationSettingsRowLightPreview() {
    AwardsWithFriendsTheme(darkTheme = false) {
        RowStatesPreview()
    }
}

@Preview(name = "Row states dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun NotificationSettingsRowDarkPreview() {
    AwardsWithFriendsTheme(darkTheme = true) {
        RowStatesPreview()
    }
}

@Preview(name = "Row states large font", showBackground = true, fontScale = 2f)
@Composable
private fun NotificationSettingsRowLargeFontPreview() {
    AwardsWithFriendsTheme(darkTheme = false) {
        RowStatesPreview()
    }
}
