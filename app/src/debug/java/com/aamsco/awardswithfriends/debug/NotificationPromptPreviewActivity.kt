package com.aamsco.awardswithfriends.debug

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aamsco.awardswithfriends.data.repository.NotificationPromptStore
import com.aamsco.awardswithfriends.ui.components.NotificationPermissionSheet
import com.aamsco.awardswithfriends.ui.components.NotificationSettingsRow
import com.aamsco.awardswithfriends.ui.theme.AwardsWithFriendsTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Debug-only harness for screenshots of the notification prompt.
 *
 * Launch on an emulator with:
 * `adb shell am start -n com.aamsco.awardswithfriends.dev/com.aamsco.awardswithfriends.debug.NotificationPromptPreviewActivity`
 *
 * For the Profile row:
 * `adb shell am start -n com.aamsco.awardswithfriends.dev/com.aamsco.awardswithfriends.debug.NotificationPromptPreviewActivity --es screen profile`
 *
 * The prompt screen does not touch the persisted prompt state. The profile screen
 * hosts the real NotificationSettingsRow, which reads and writes it (NotificationPromptStore),
 * exactly as the real Profile screen does. The real app shows the prompt
 * from MainActivity only when signed in.
 */
@AndroidEntryPoint
class NotificationPromptPreviewActivity : ComponentActivity() {

    companion object {
        const val EXTRA_SCREEN = "screen"
        const val SCREEN_PROMPT = "prompt"
        const val SCREEN_PROFILE = "profile"
    }

    @Inject
    lateinit var notificationPromptStore: NotificationPromptStore

    private val screen = mutableStateOf(SCREEN_PROMPT)
    private val status = mutableStateOf("Prompt showing")
    private val showPrompt = mutableStateOf(true)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        status.value = if (granted) {
            "Result: granted"
        } else {
            "Result: denied (rationale=" +
                shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) + ")"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        screen.value = intent?.getStringExtra(EXTRA_SCREEN) ?: SCREEN_PROMPT
        if (screen.value == SCREEN_PROFILE) {
            showPrompt.value = false
        }
        setContent {
            AwardsWithFriendsTheme {
                if (screen.value == SCREEN_PROFILE) {
                    ProfileRowPreviewScreen()
                } else {
                    PreviewScreen()
                }
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun PreviewScreen() {
        // Fake home background so the sheet is seen in context.
        Scaffold(
            topBar = { CenterAlignedTopAppBar(title = { Text("Competitions") }) }
        ) { innerPadding ->
            Column(
                Modifier.padding(innerPadding).padding(16.dp).fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                listOf(
                    "Office Oscars Pool" to "Academy Awards",
                    "Family Globes" to "Golden Globes",
                    "Book Club Emmys" to "Emmy Awards"
                ).forEach { (name, event) ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(
                                name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                event,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Text(
                    status.value,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.testTag("debug_status")
                )

                Button(onClick = {
                    status.value = "Prompt showing"
                    showPrompt.value = true
                }) {
                    Text("Show prompt again")
                }
            }
        }

        if (showPrompt.value) {
            NotificationPermissionSheet(
                onTurnOn = {
                    showPrompt.value = false
                    status.value = "Turn on tapped"
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        status.value = "Below API 33: nothing to request"
                    }
                },
                onNotNow = {
                    showPrompt.value = false
                    status.value = "Not now tapped"
                }
            )
        }
    }

    @Composable
    private fun ProfileRowPreviewScreen() {
        Scaffold { innerPadding ->
            Column(Modifier.padding(innerPadding).padding(16.dp).fillMaxSize()) {
                Text(
                    "Profile",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                Text(
                    "App",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
                Card(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        NotificationSettingsRow(store = notificationPromptStore)
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        FakeProfileRow("Version", "1.4.0-dev")
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        FakeProfileRow("Build", "18")
                    }
                }
                Text(
                    "Debug harness: not signed in. The row is the real component.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    @Composable
    private fun FakeProfileRow(label: String, value: String) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
