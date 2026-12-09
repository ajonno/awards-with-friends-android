package com.aamsco.awardswithfriends.ui.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aamsco.awardswithfriends.ui.components.NotificationSettingsRow
import coil.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var showSignOutDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var showDeleteAccountFinalDialog by remember { mutableStateOf(false) }

    // Show error snackbar
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.error) {
        uiState.error?.let { error ->
            snackbarHostState.showSnackbar(error)
            viewModel.clearError()
        }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp)
        ) {
            // Header
            item {
                Text(
                    text = "Profile",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }

            // User Info Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Avatar
                        val photoUrl = uiState.user?.photoUrl?.toString()
                        if (photoUrl != null) {
                            AsyncImage(
                                model = photoUrl,
                                contentDescription = "Profile photo",
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                modifier = Modifier.size(60.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Column {
                            Text(
                                text = uiState.user?.displayName ?: "User",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium
                            )
                            uiState.user?.email?.let { email ->
                                Text(
                                    text = email,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Account Section
            item {
                Text(
                    text = "Account",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        ProfileRow(
                            label = "Sign-in Method",
                            value = viewModel.getProviderDisplayName()
                        )

                        uiState.user?.metadata?.creationTimestamp?.let { timestamp ->
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                            ProfileRow(
                                label = "Member Since",
                                value = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
                                    .format(Date(timestamp))
                            )
                        }
                    }
                }
            }

            // App Section
            item {
                Text(
                    text = "App",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        // Reflects the system state (refreshed on resume): requests the permission
                        // or opens the app's notification settings (CODE_REVIEW.md M13, M18).
                        NotificationSettingsRow(store = viewModel.notificationPromptStore)
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        ProfileRow(
                            label = "Version",
                            value = viewModel.getAppVersion(context)
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        ProfileRow(
                            label = "Build",
                            value = viewModel.getBuildNumber(context)
                        )
                    }
                }
            }

            // Sign Out Button
            item {
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(
                    onClick = { showSignOutDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !uiState.isDeletingAccount,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out")
                }
            }

            // Delete Account (CODE_REVIEW.md H6): two confirmations, as on iOS.
            item {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { showDeleteAccountDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !uiState.isDeletingAccount && !uiState.isSigningOut,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Delete Account")
                }
                Text(
                    text = "This will permanently delete your account and all associated data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp)
                )
            }
        }
    }

    // Close the dialog when a sign-out ends. On success the app has already moved to the login
    // screen; on failure the error shows in the snackbar.
    LaunchedEffect(uiState.isSigningOut) {
        if (!uiState.isSigningOut) showSignOutDialog = false
    }

    // Sign Out Confirmation Dialog. It stays open, and cannot be dismissed, while the sign-out
    // runs (it waits up to a few seconds to remove the push token), so the old account cannot
    // keep using the app or start a second sign-out.
    if (showSignOutDialog || uiState.isSigningOut) {
        AlertDialog(
            onDismissRequest = { if (!uiState.isSigningOut) showSignOutDialog = false },
            title = { Text("Sign Out") },
            text = {
                Text(
                    if (uiState.isSigningOut) "Signing out…"
                    else "Are you sure you want to sign out?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.signOut() },
                    enabled = !uiState.isSigningOut
                ) {
                    if (uiState.isSigningOut) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp))
                    } else {
                        Text("Sign Out", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSignOutDialog = false },
                    enabled = !uiState.isSigningOut
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Close the final dialog when a deletion ends. On success the app has already moved to the
    // login screen; on failure the error shows in the snackbar and the user stays signed in.
    LaunchedEffect(uiState.isDeletingAccount) {
        if (!uiState.isDeletingAccount) showDeleteAccountFinalDialog = false
    }

    // First confirmation.
    if (showDeleteAccountDialog && !uiState.isDeletingAccount) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            title = { Text("Delete Account") },
            text = {
                Text("Are you sure you want to delete your account? This action cannot be undone.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteAccountDialog = false
                        showDeleteAccountFinalDialog = true
                    }
                ) {
                    Text("Delete Account", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Final confirmation. It stays open, and cannot be dismissed, while the deletion runs.
    if (showDeleteAccountFinalDialog || uiState.isDeletingAccount) {
        AlertDialog(
            onDismissRequest = {
                if (!uiState.isDeletingAccount) showDeleteAccountFinalDialog = false
            },
            title = { Text("Final Confirmation") },
            text = {
                Text(
                    if (uiState.isDeletingAccount) "Deleting your account…"
                    else "This permanently deletes your account and all your data: competitions " +
                        "you created (for everyone in them), your picks in competitions you " +
                        "joined, and your ceremony votes. Are you absolutely sure?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.deleteAccount() },
                    enabled = !uiState.isDeletingAccount
                ) {
                    if (uiState.isDeletingAccount) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp))
                    } else {
                        Text("Yes, Delete My Account", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteAccountFinalDialog = false },
                    enabled = !uiState.isDeletingAccount
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ProfileRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
