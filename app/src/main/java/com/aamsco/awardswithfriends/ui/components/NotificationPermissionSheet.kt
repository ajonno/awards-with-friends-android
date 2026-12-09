package com.aamsco.awardswithfriends.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.aamsco.awardswithfriends.ui.theme.AwardsWithFriendsTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Modal bottom sheet asking the user to enable push notifications.
 *
 * Every dismissal path (the "Turn on notifications" button, the "Not now" button,
 * swipe down, scrim tap and system back) calls exactly one of [onTurnOn] or
 * [onNotNow], and only once.
 *
 * The copy lists only the three pushes the backend actually sends: a new ceremony
 * opening for picks, a player joining a competition, and voting closing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationPermissionSheet(
    onTurnOn: () -> Unit,
    onNotNow: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var handled by remember { mutableStateOf(false) }

    fun finish(action: () -> Unit) {
        if (handled) return
        handled = true
        scope.launch {
            try {
                sheetState.hide()
            } catch (e: CancellationException) {
                // Two ways the hide can be cancelled:
                // - the sheet left composition (rotation, sign-out): this coroutine is cancelled too,
                //   so rethrow and do NOT run the action against a stale Activity;
                // - the user grabbed the sheet mid-animation: only the hide was interrupted, so still
                //   run the action, otherwise `handled` would leave the sheet with dead buttons.
                if (!isActive) throw e
            }
            action()
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (!handled) {
                handled = true
                onNotNow()
            }
        },
        sheetState = sheetState,
        // With edge-to-edge the sheet's window spans the status bar; at large font scales the
        // content fills the screen and the drag handle would sit under the clock without this.
        modifier = Modifier.statusBarsPadding(),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        NotificationPermissionPromptContent(
            onTurnOn = { finish(onTurnOn) },
            onNotNow = { finish(onNotNow) }
        )
    }
}

/**
 * Body of the notification permission prompt, without the sheet chrome, so it can be
 * previewed and reused. Has no fixed heights apart from icon, disc and button minimums,
 * so it reflows at large font scales. When it does not fit (large fonts, small screens) only
 * the illustration, text and benefits scroll; the two actions stay pinned and visible.
 */
@Composable
fun NotificationPermissionPromptContent(
    onTurnOn: () -> Unit,
    onNotNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 16.dp)
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PromptHero()

            Spacer(Modifier.height(20.dp))

            Text(
                text = "Never miss a moment",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Turn on notifications and we'll let you know when it matters.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(24.dp))

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    BenefitRow(
                        icon = Icons.Filled.GroupAdd,
                        accent = MaterialTheme.colorScheme.primary,
                        title = "Friends joining",
                        subtitle = "See when someone joins your competition."
                    )
                    BenefitRow(
                        icon = Icons.Filled.EmojiEvents,
                        accent = MaterialTheme.colorScheme.tertiary,
                        title = "New award shows",
                        subtitle = "Know as soon as a show opens for picks."
                    )
                    BenefitRow(
                        icon = Icons.Filled.LockClock,
                        accent = MaterialTheme.colorScheme.secondary,
                        title = "Voting closed",
                        subtitle = "Find out when picks lock for a ceremony."
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        Button(
            onClick = onTurnOn,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Icon(
                imageVector = Icons.Filled.NotificationsActive,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Turn on notifications",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.height(4.dp))

        TextButton(
            onClick = onNotNow,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text(
                text = "Not now",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(4.dp))

        Text(
            text = "You can change this anytime in your phone's Settings.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PromptHero() {
    Box(modifier = Modifier.size(104.dp)) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .align(Alignment.Center)
                .shadow(12.dp, CircleShape, spotColor = MaterialTheme.colorScheme.tertiary)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.tertiaryContainer,
                            MaterialTheme.colorScheme.tertiary
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.EmojiEvents,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(52.dp)
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(38.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .padding(3.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun BenefitRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
        }

        Spacer(Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(name = "Light", showBackground = true)
@Composable
private fun NotificationPermissionPromptLightPreview() {
    AwardsWithFriendsTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            NotificationPermissionPromptContent(onTurnOn = {}, onNotNow = {})
        }
    }
}

@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun NotificationPermissionPromptDarkPreview() {
    AwardsWithFriendsTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            NotificationPermissionPromptContent(onTurnOn = {}, onNotNow = {})
        }
    }
}

@Preview(name = "Large font", showBackground = true, fontScale = 2f, heightDp = 640)
@Composable
private fun NotificationPermissionPromptLargeFontPreview() {
    AwardsWithFriendsTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            NotificationPermissionPromptContent(onTurnOn = {}, onNotNow = {})
        }
    }
}

@Preview(name = "Small screen", showBackground = true, widthDp = 320, heightDp = 480)
@Composable
private fun NotificationPermissionPromptSmallScreenPreview() {
    AwardsWithFriendsTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            NotificationPermissionPromptContent(onTurnOn = {}, onNotNow = {})
        }
    }
}
