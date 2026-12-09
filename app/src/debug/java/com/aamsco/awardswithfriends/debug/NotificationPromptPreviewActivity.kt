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
import com.aamsco.awardswithfriends.ui.components.NotificationPermissionSheet
import com.aamsco.awardswithfriends.ui.theme.AwardsWithFriendsTheme

/**
 * Debug-only harness for screenshots of the notification prompt.
 *
 * Launch on an emulator with:
 * `adb shell am start -n com.aamsco.awardswithfriends.dev/com.aamsco.awardswithfriends.debug.NotificationPromptPreviewActivity`
 *
 * It does not touch the persisted prompt state. The real app shows the prompt
 * from MainActivity only when signed in.
 */
class NotificationPromptPreviewActivity : ComponentActivity() {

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
        setContent {
            AwardsWithFriendsTheme {
                PreviewScreen()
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
}
